package net.ganyusbathwater.oririmod.events.world;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.WhiteHoleProjectileEntity;
import net.ganyusbathwater.oririmod.network.packet.SpawnAoEIndicatorPacket;
import net.ganyusbathwater.oririmod.network.packet.SpawnAoEIndicatorPayload;
import net.ganyusbathwater.oririmod.network.packet.WhiteHoleBarragePayload;
import net.ganyusbathwater.oririmod.util.SingularityTransitionTimeline;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Server-authoritative choreography for the Skybox White Hole Rain boss attack:
 * <ol>
 *     <li>Precondition: Skybox Black Hole must be active (and no barrage already running).</li>
 *     <li>Opening Phase: Full 8-second (speed-scaled) Black -> White skybox transition.</li>
 *     <li>Rain Phase (30 seconds = 600 ticks): High-density blistering diagonal bombardment shooting
 *         straight out of the White Hole into the area around the player, while clients simultaneously
 *         render hundreds of distant planetary rain streaks outside render distance.</li>
 *     <li>Closing Phase: Full 8-second White -> Black collapse back into the Skybox Black Hole.</li>
 * </ol>
 */
@EventBusSubscriber(modid = OririMod.MOD_ID)
public final class WhiteHoleBarrageManager {

    private static final int RAIN_DURATION_TICKS = 600; // Full 30 seconds of White Hole Rain!
    private static final int FAR_APPROACH_TICKS = 32;   // 1.6s blistering approach from White Hole -> handoff
    private static final int MAX_PENDING_HANDOFFS = 40;

    // Matches SkySingularityState default south-southwest horizon direction
    private static final double BH_DIR_X = -Math.sin(Math.toRadians(25.0));
    private static final double BH_DIR_Z = Math.cos(Math.toRadians(25.0));

    private static final int[][] PRESET_COLORS = {
            {0xFFE094, 0xFF9E29, 0xBD2E08}, // Solar
            {0xE3B8FF, 0x9B3BFF, 0x3A0C7A}, // Abyss
            {0xFFD0A8, 0xFF3A24, 0x6E0707}, // Crimson
            {0xD4F6FF, 0x38B6FF, 0x0A2E8A}  // Quasar
    };

    private record PendingHandoff(
            ServerLevel level,
            long handoffGameTick,
            Vec3 handoffPos,
            Vec3 handoffVel,
            int ringColor,
            int innerColor,
            int outerColor,
            float scale
    ) {}

    private enum Phase { IDLE, OPENING_TRANSITION, RAINING, CLOSING_TRANSITION }

    private static Phase phase = Phase.IDLE;
    private static ServerLevel activeLevel = null;
    private static UUID anchorPlayerId = null;
    private static int phaseTicks = 0;
    private static int openingDurationTicks = 160;
    private static int closingDurationTicks = 160;
    private static int openingClimaxTick = 110;
    private static boolean climaxBurstStarted = false;

    private static final List<PendingHandoff> PENDING_HANDOFFS = new ArrayList<>();

    private WhiteHoleBarrageManager() {}

    public static boolean isBarrageActive() {
        return phase != Phase.IDLE;
    }

    public static boolean isRaining() {
        return phase == Phase.RAINING || (phase == Phase.OPENING_TRANSITION && climaxBurstStarted);
    }

    private static int[] currentColors() {
        int presetIdx = Math.floorMod(VisualDebugServerState.getColorPresetIndex(), PRESET_COLORS.length);
        return PRESET_COLORS[presetIdx];
    }

    /**
     * Attempts to start the White Hole Rain boss attack.
     * Succeeds ONLY when Sky Hole is currently BLACK and no barrage is already running.
     */
    public static boolean tryStartBarrage(ServerPlayer triggerPlayer) {
        if (phase != Phase.IDLE) return false;
        if (VisualDebugServerState.getSkyHoleMode() != 1) return false;

        float speed = VisualDebugServerState.getTransitionSpeed();
        int transTicks = Math.max(20, Math.round((SingularityTransitionTimeline.BASE_DURATION_SECONDS / Math.max(0.25f, speed)) * 20.0f));

        activeLevel = triggerPlayer.serverLevel();
        anchorPlayerId = triggerPlayer.getUUID();
        openingDurationTicks = transTicks;
        closingDurationTicks = transTicks;
        openingClimaxTick = Math.round(transTicks * SingularityTransitionTimeline.CLIMAX_U);
        phase = Phase.OPENING_TRANSITION;
        phaseTicks = 0;
        climaxBurstStarted = false;
        PENDING_HANDOFFS.clear();

        VisualDebugServerState.triggerSkyTransitionFromManager(true);
        int[] cols = currentColors();
        PacketDistributor.sendToAllPlayers(WhiteHoleBarragePayload.barrageState(true, false, cols[0], cols[1], cols[2]));
        return true;
    }

    public static void broadcastImpactFlash(Vec3 pos, int ringColor, int innerColor, float scale) {
        PacketDistributor.sendToAllPlayers(WhiteHoleBarragePayload.impactFlash(
                pos.x, pos.y, pos.z, ringColor, innerColor, scale
        ));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (phase == Phase.IDLE) return;

        if (activeLevel == null || activeLevel.getServer() == null) {
            reset();
            return;
        }

        // Process due Stage 1 -> Stage 2 projectile handoffs at exact matched position & blistering velocity
        long nowTick = activeLevel.getGameTime();
        Iterator<PendingHandoff> it = PENDING_HANDOFFS.iterator();
        while (it.hasNext()) {
            PendingHandoff h = it.next();
            if (nowTick >= h.handoffGameTick()) {
                WhiteHoleProjectileEntity proj = new WhiteHoleProjectileEntity(
                        h.level(), h.handoffPos(), h.handoffVel(),
                        h.ringColor(), h.innerColor(), h.outerColor(), h.scale()
                );
                h.level().addFreshEntity(proj);
                it.remove();
            }
        }

        phaseTicks++;

        if (phase == Phase.OPENING_TRANSITION) {
            // The moment the White Hole bursts open at 5.5s climax: enable planetary visual rain & initial volley!
            if (!climaxBurstStarted && phaseTicks >= openingClimaxTick) {
                climaxBurstStarted = true;
                int[] cols = currentColors();
                PacketDistributor.sendToAllPlayers(WhiteHoleBarragePayload.barrageState(true, true, cols[0], cols[1], cols[2]));
                spawnRealProjectiles(activeLevel, 4);
            } else if (climaxBurstStarted && phaseTicks % 4 == 0) {
                spawnRealProjectiles(activeLevel, 1);
            }

            if (phaseTicks >= openingDurationTicks) {
                phase = Phase.RAINING;
                phaseTicks = 0;
            }
        } else if (phase == Phase.RAINING) {
            // 30 full seconds of steady high-speed impacts strictly inside active simulation distance (~8-10/sec)
            // while clients render hundreds of zero-cost visual comets raining across the entire planet!
            if (phaseTicks % 2 == 0) {
                spawnRealProjectiles(activeLevel, 1);
            }

            if (phaseTicks >= RAIN_DURATION_TICKS) {
                phase = Phase.CLOSING_TRANSITION;
                phaseTicks = 0;
                int[] cols = currentColors();
                PacketDistributor.sendToAllPlayers(WhiteHoleBarragePayload.barrageState(true, false, cols[0], cols[1], cols[2]));
                VisualDebugServerState.triggerSkyTransitionFromManager(false);
            }
        } else if (phase == Phase.CLOSING_TRANSITION) {
            if (phaseTicks >= closingDurationTicks && PENDING_HANDOFFS.isEmpty()) {
                int[] cols = currentColors();
                reset();
                PacketDistributor.sendToAllPlayers(WhiteHoleBarragePayload.barrageState(false, false, cols[0], cols[1], cols[2]));
            }
        }
    }

    private static void spawnRealProjectiles(ServerLevel sl, int count) {
        ServerPlayer anchor = (anchorPlayerId != null) ? sl.getServer().getPlayerList().getPlayer(anchorPlayerId) : null;
        if (anchor == null || anchor.serverLevel() != sl) {
            List<ServerPlayer> players = sl.players();
            if (players.isEmpty()) return;
            anchor = players.get(sl.random.nextInt(players.size()));
        }

        int[] cols = currentColors();
        int ringCol = cols[0];
        int innerCol = cols[1];
        int outerCol = cols[2];

        if (PENDING_HANDOFFS.size() >= MAX_PENDING_HANDOFFS) return;

        // Keep real entities STRICTLY inside active entity-ticking simulation distance so chunks
        // never freeze projectiles in mid-air waiting for the player to fly over!
        int simDistChunks = Math.max(4, sl.getServer().getPlayerList().getSimulationDistance());
        double safeImpactRadius = Math.min(46.0, Math.max(20.0, (simDistChunks - 3) * 16.0));
        RandomSource rng = sl.random;
        Vec3 anchorPos = anchor.position();
        long nowTick = sl.getGameTime();

        for (int i = 0; i < count; i++) {
            double dist = 5.0 + Math.sqrt(rng.nextDouble()) * (safeImpactRadius - 5.0);
            double angle = rng.nextDouble() * Math.PI * 2.0;
            int tx = Mth.floor(anchorPos.x + Math.cos(angle) * dist);
            int tz = Mth.floor(anchorPos.z + Math.sin(angle) * dist);

            BlockPos probe = new BlockPos(tx, Mth.floor(anchorPos.y), tz);
            if (!sl.isLoaded(probe)) continue;

            int ty = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
            if (ty <= sl.getMinBuildHeight() + 1) continue;

            Vec3 impactPos = new Vec3(tx + 0.5, ty + 0.1, tz + 0.5);
            BlockPos impactBlock = BlockPos.containing(impactPos);

            // Straight blistering diagonal trajectory shooting DIRECTLY out of the White Hole!
            double yawJitter = (rng.nextDouble() - 0.5) * 0.22;
            double cosY = Math.cos(yawJitter), sinY = Math.sin(yawJitter);
            double fromX = BH_DIR_X * cosY - BH_DIR_Z * sinY;
            double fromZ = BH_DIR_X * sinY + BH_DIR_Z * cosY;
            double slopeDown = 0.44 + rng.nextDouble() * 0.24;

            Vec3 shotDir = new Vec3(-fromX, -slopeDown, -fromZ).normalize();
            double speed = 6.4 + rng.nextDouble() * 2.0; // Blistering 6.4..8.4 blocks/tick!
            Vec3 handoffVel = shotDir.scale(speed);

            // Keep handoff point P2 within ~44 blocks of impact so P2 is ALWAYS inside simulation distance!
            double handoffDist = 42.0 + rng.nextDouble() * 10.0;
            Vec3 p2 = impactPos.subtract(shotDir.scale(handoffDist));

            // Straight constant-velocity Stage 1 streak directly from the White Hole to P2 (zero slowdown!)
            Vec3 approachSpan = handoffVel.scale(FAR_APPROACH_TICKS);
            Vec3 p0 = p2.subtract(approachSpan);
            Vec3 p1 = p0.add(p2).scale(0.5);

            float scale = 0.85f + rng.nextFloat() * 0.70f;

            PacketDistributor.sendToAllPlayers(WhiteHoleBarragePayload.streak(
                    p0.x, p0.y, p0.z,
                    p1.x, p1.y, p1.z,
                    p2.x, p2.y, p2.z,
                    FAR_APPROACH_TICKS,
                    ringCol, innerCol, outerCol,
                    scale, false
            ));

            // Ground AoE warning ring tinted to active Singularity color
            int aoeArgb = 0xAA000000 | (innerCol & 0xFFFFFF);
            int warningTicks = FAR_APPROACH_TICKS + (int) Math.ceil(handoffDist / speed) + 2;
            PacketDistributor.sendToAllPlayers(new SpawnAoEIndicatorPayload(
                    new SpawnAoEIndicatorPacket(impactBlock, 4.5f, warningTicks, aoeArgb)
            ));

            PENDING_HANDOFFS.add(new PendingHandoff(
                    sl, nowTick + FAR_APPROACH_TICKS,
                    p2, handoffVel,
                    ringCol, innerCol, outerCol, scale
            ));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && isBarrageActive()) {
            int[] cols = currentColors();
            PacketDistributor.sendToPlayer(sp, WhiteHoleBarragePayload.barrageState(true, isRaining(), cols[0], cols[1], cols[2]));
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        reset();
    }

    private static void reset() {
        if (activeLevel != null) {
            var remaining = activeLevel.getEntities(
                    net.ganyusbathwater.oririmod.entity.ModEntities.WHITE_HOLE_PROJECTILE.get(),
                    e -> true
            );
            for (var e : remaining) {
                e.discard();
            }
        }
        phase = Phase.IDLE;
        activeLevel = null;
        anchorPlayerId = null;
        phaseTicks = 0;
        climaxBurstStarted = false;
        PENDING_HANDOFFS.clear();
    }
}
