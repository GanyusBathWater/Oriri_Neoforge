package net.ganyusbathwater.oririmod.events.world;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.custom.SingularityEntity;
import net.ganyusbathwater.oririmod.network.packet.SyncVisualDebugPayload;
import net.ganyusbathwater.oririmod.network.packet.VisualDebugActionPayload;
import net.ganyusbathwater.oririmod.util.SingularityTransitionTimeline;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-authoritative global state for the Visual Debug Menu (Sky, Entity &amp; Tools tabs).
 * Broadcasts all toggles, transitions, and triggers to every connected player and syncs on login/dimension change.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID)
public final class VisualDebugServerState {

    public static final int PRESET_COUNT = 4;

    private static final float[] SPEED_STEPS = {0.5f, 1.0f, 2.0f};
    private static int speedIndex = 1; // 1.0x default

    private static boolean lunarSkybox = false;
    private static int skyHoleMode = 0; // 0 = OFF, 1 = BLACK, 2 = WHITE
    private static boolean fullLensing = true;
    private static int colorPresetIndex = 0;
    private static boolean gapProbe = false;
    private static boolean scrubOverride = false;
    private static float scrubMorph = 0.0f;
    private static boolean blockDestruction = true;

    private static boolean circlesPreview = false;
    private static double circlesX = 0.0;
    private static double circlesY = 0.0;
    private static double circlesZ = 0.0;

    private VisualDebugServerState() {}

    public static float getTransitionSpeed() {
        return SPEED_STEPS[speedIndex];
    }

    public static boolean isBlockDestructionEnabled() {
        return blockDestruction;
    }

    public static int getSkyHoleMode() {
        return skyHoleMode;
    }

    public static int getColorPresetIndex() {
        return colorPresetIndex;
    }

    /**
     * Called by {@link WhiteHoleBarrageManager} to fire the opening Black->White or closing White->Black
     * sky transition globally to all players.
     */
    public static void triggerSkyTransitionFromManager(boolean blackToWhite) {
        scrubOverride = false;
        skyHoleMode = blackToWhite ? 2 : 1;
        int trigger = blackToWhite
                ? SyncVisualDebugPayload.TRIGGER_SKY_B2W
                : SyncVisualDebugPayload.TRIGGER_SKY_W2B;
        PacketDistributor.sendToAllPlayers(buildSyncPayload(trigger, 0, 0.0, 0.0, 0.0));
    }

    public static void handleAction(ServerPlayer sender, int actionId, float param) {
        if (!sender.isCreative() && !sender.hasPermissions(2)) {
            return;
        }

        int triggerType = SyncVisualDebugPayload.TRIGGER_NONE;
        int triggerDurationMs = 0;
        double triggerX = 0.0;
        double triggerY = 0.0;
        double triggerZ = 0.0;

        switch (actionId) {
            case VisualDebugActionPayload.TOGGLE_LUNAR_SKYBOX -> lunarSkybox = !lunarSkybox;
            case VisualDebugActionPayload.TRIGGER_ANIME_IMPACT -> {
                triggerType = SyncVisualDebugPayload.TRIGGER_ANIME_IMPACT;
                triggerDurationMs = 1000;
            }
            case VisualDebugActionPayload.TRIGGER_TIMESTOP -> {
                Vec3 pos = sender.position();
                triggerType = SyncVisualDebugPayload.TRIGGER_TIMESTOP;
                triggerDurationMs = 10000;
                triggerX = pos.x;
                triggerY = pos.y;
                triggerZ = pos.z;
            }
            case VisualDebugActionPayload.TOGGLE_CIRCLES_PREVIEW -> {
                circlesPreview = !circlesPreview;
                if (circlesPreview) {
                    Vec3 pos = sender.position();
                    circlesX = pos.x;
                    circlesY = pos.y;
                    circlesZ = pos.z;
                }
            }
            case VisualDebugActionPayload.CYCLE_SKY_HOLE_MODE -> skyHoleMode = (skyHoleMode + 1) % 3;
            case VisualDebugActionPayload.TOGGLE_LENSING_MODE -> fullLensing = !fullLensing;
            case VisualDebugActionPayload.CYCLE_COLOR_PRESET -> colorPresetIndex = (colorPresetIndex + 1) % PRESET_COUNT;
            case VisualDebugActionPayload.TOGGLE_GAP_PROBE -> gapProbe = !gapProbe;
            case VisualDebugActionPayload.SKY_TRANSITION_B2W -> {
                skyHoleMode = 2; // Final steady state after transition completes
                scrubOverride = false;
                triggerType = SyncVisualDebugPayload.TRIGGER_SKY_B2W;
            }
            case VisualDebugActionPayload.SKY_TRANSITION_W2B -> {
                skyHoleMode = 1; // Final steady state after transition completes
                scrubOverride = false;
                triggerType = SyncVisualDebugPayload.TRIGGER_SKY_W2B;
            }
            case VisualDebugActionPayload.ENTITY_TRANSITION_B2W -> {
                scrubOverride = false;
                var entities = sender.serverLevel().getEntities(ModEntities.SINGULARITY.get(), e -> e.isAlive());
                for (SingularityEntity s : entities) {
                    s.setBlockDestructionEnabled(blockDestruction);
                    s.startTransition(SingularityTransitionTimeline.DIR_BLACK_TO_WHITE, getTransitionSpeed());
                }
            }
            case VisualDebugActionPayload.ENTITY_TRANSITION_W2B -> {
                scrubOverride = false;
                var entities = sender.serverLevel().getEntities(ModEntities.SINGULARITY.get(), e -> e.isAlive());
                for (SingularityEntity s : entities) {
                    s.startTransition(SingularityTransitionTimeline.DIR_WHITE_TO_BLACK, getTransitionSpeed());
                }
            }
            case VisualDebugActionPayload.CYCLE_TRANSITION_SPEED -> speedIndex = (speedIndex + 1) % SPEED_STEPS.length;
            case VisualDebugActionPayload.TOGGLE_SCRUB_LOCK -> scrubOverride = !scrubOverride;
            case VisualDebugActionPayload.SET_SCRUB_MORPH -> {
                scrubMorph = Mth.clamp(param, 0.0f, 1.0f);
                scrubOverride = true;
            }
            case VisualDebugActionPayload.TOGGLE_BLOCK_DESTRUCTION -> {
                blockDestruction = !blockDestruction;
                var entities = sender.serverLevel().getEntities(ModEntities.SINGULARITY.get(), e -> e.isAlive());
                for (SingularityEntity s : entities) {
                    s.setBlockDestructionEnabled(blockDestruction);
                }
            }
            case VisualDebugActionPayload.TRIGGER_WHITE_HOLE_RAIN -> {
                WhiteHoleBarrageManager.tryStartBarrage(sender);
                return;
            }
            default -> {
                return;
            }
        }

        PacketDistributor.sendToAllPlayers(buildSyncPayload(
                triggerType, triggerDurationMs, triggerX, triggerY, triggerZ
        ));
    }

    public static void syncToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, buildSyncPayload(
                SyncVisualDebugPayload.TRIGGER_NONE, 0, 0.0, 0.0, 0.0
        ));
    }

    private static SyncVisualDebugPayload buildSyncPayload(
            int triggerType, int triggerDurationMs, double tx, double ty, double tz
    ) {
        return new SyncVisualDebugPayload(
                lunarSkybox,
                skyHoleMode,
                fullLensing,
                colorPresetIndex,
                gapProbe,
                getTransitionSpeed(),
                scrubOverride,
                scrubMorph,
                blockDestruction,
                circlesPreview,
                circlesX,
                circlesY,
                circlesZ,
                triggerType,
                triggerDurationMs,
                tx,
                ty,
                tz
        );
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToPlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToPlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        lunarSkybox = false;
        skyHoleMode = 0;
        fullLensing = true;
        colorPresetIndex = 0;
        gapProbe = false;
        speedIndex = 1;
        scrubOverride = false;
        scrubMorph = 0.0f;
        blockDestruction = true;
        circlesPreview = false;
        circlesX = circlesY = circlesZ = 0.0;
    }
}
