package net.ganyusbathwater.oririmod.util.climber;

import net.ganyusbathwater.oririmod.network.packet.SyncArachneClimbToClientPayload;
import net.ganyusbathwater.oririmod.network.packet.SyncArachneClimbToServerPayload;
import net.ganyusbathwater.oririmod.race.PlayerRace;
import net.ganyusbathwater.oririmod.race.RaceHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages sticky-surface wall, slope, and ceiling climbing for {@link PlayerRace#ARACHNE} players.
 *
 * <p>Keeps the climbing hitbox width at vanilla {@code 0.60F} (never expanding horizontally into
 * walls or thin glass panes) while compacting height to {@code 0.95F} so slopes and overhangs
 * stay smooth and clip-free.</p>
 */
public final class ArachneClimbManager {

    /**
     * Exact vanilla width (0.60F) so entering climbing NEVER expands horizontally into a wall or glass pane.
     */
    public static final EntityDimensions CLIMBING_DIMENSIONS =
            EntityDimensions.scalable(0.60F, 0.95F).withEyeHeight(0.75F);

    private static final double LATCH_PROBE_RADIUS = 0.20D;
    private static final double CLING_PROBE_RADIUS = 0.58D;
    private static final int GRACE_TICKS_MAX = 4;
    private static final int DETACH_COOLDOWN_SNEAK = 8;
    private static final int DETACH_COOLDOWN_LAND = 6;
    private static final int JUMP_WALL_COOLDOWN_TICKS = 13;

    private static final Map<UUID, ClimbState> CLIENT_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, ClimbState> SERVER_STATES = new ConcurrentHashMap<>();

    private ArachneClimbManager() {}

    public static final class ClimbState {
        public boolean climbing = false;
        public Vec3 surfaceNormal = SurfaceAdhesionHelper.UP;
        public Vec3 prevSurfaceNormal = SurfaceAdhesionHelper.UP;
        public Vec3 targetNormal = SurfaceAdhesionHelper.UP;
        public Vec3 surfaceForward = new Vec3(0.0D, 0.0D, 1.0D);
        public Vec3 prevSurfaceForward = new Vec3(0.0D, 0.0D, 1.0D);
        public float climbBlend = 0.0F;
        public float prevClimbBlend = 0.0F;
        public int detachCooldown = 0;
        public int jumpWallCooldown = 0;
        public int climbTicks = 0;
        public int graceTicks = 0;
        public boolean lastSyncedClimbing = false;
        public Vec3 lastSyncedNormal = SurfaceAdhesionHelper.UP;
        public int syncCooldown = 0;
    }

    private static Map<UUID, ClimbState> mapFor(Level level) {
        return level.isClientSide ? CLIENT_STATES : SERVER_STATES;
    }

    private static ClimbState getOrCreate(Player player) {
        return mapFor(player.level()).computeIfAbsent(player.getUUID(), id -> new ClimbState());
    }

    public static boolean isClimbing(Player player) {
        if (player == null) return false;
        ClimbState state = mapFor(player.level()).get(player.getUUID());
        return state != null && state.climbing;
    }

    public static Vec3 getSurfaceNormal(Player player) {
        if (player == null) return SurfaceAdhesionHelper.UP;
        ClimbState state = mapFor(player.level()).get(player.getUUID());
        return state != null ? state.surfaceNormal : SurfaceAdhesionHelper.UP;
    }

    public static Vec3 getInterpolatedNormal(Player player, float partialTick) {
        ClimbState state = CLIENT_STATES.get(player.getUUID());
        if (state == null) return SurfaceAdhesionHelper.UP;
        return SurfaceAdhesionHelper.slerpNormal(
                state.prevSurfaceNormal, state.surfaceNormal, Mth.clamp(partialTick, 0.0F, 1.0F));
    }

    public static Vec3 getInterpolatedForward(Player player, float partialTick) {
        ClimbState state = CLIENT_STATES.get(player.getUUID());
        if (state == null) {
            return Vec3.directionFromRotation(0.0F, player.getYRot());
        }
        return SurfaceAdhesionHelper.slerpNormal(
                state.prevSurfaceForward, state.surfaceForward, Mth.clamp(partialTick, 0.0F, 1.0F));
    }

    public static float getInterpolatedClimbBlend(Player player, float partialTick) {
        ClimbState state = CLIENT_STATES.get(player.getUUID());
        if (state == null) return 0.0F;
        return Mth.lerp(Mth.clamp(partialTick, 0.0F, 1.0F), state.prevClimbBlend, state.climbBlend);
    }

    public static boolean canUseArachneClimb(Player player) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        if (player.level().dimension().location().getPath().startsWith("dungeon_")) return false;
        if (!RaceHelper.hasRace(player, PlayerRace.ARACHNE)) return false;
        if (player.getAbilities().flying || player.isFallFlying()) return false;
        if (player.isInWater() || player.isInLava() || player.isPassenger() || player.isSleeping()) return false;
        return true;
    }

    public static void onPlayerTickPost(Player player) {
        if (player.level().isClientSide) {
            ClimbState state = CLIENT_STATES.get(player.getUUID());
            if (state == null) return;
            if (!player.isLocalPlayer()) {
                state.prevSurfaceNormal = state.surfaceNormal;
                state.prevSurfaceForward = state.surfaceForward;
                state.prevClimbBlend = state.climbBlend;

                Vec3 goalNormal = state.climbing ? state.targetNormal : SurfaceAdhesionHelper.UP;
                state.surfaceNormal = SurfaceAdhesionHelper.slerpNormal(state.surfaceNormal, goalNormal, 0.35D);

                Vec3 goalForward = state.climbing
                        ? SurfaceAdhesionHelper.computeSurfaceForward(player.getLookAngle(), state.surfaceNormal, player.getYRot())
                        : Vec3.directionFromRotation(0.0F, player.yBodyRot);
                state.surfaceForward = SurfaceAdhesionHelper.slerpNormal(state.surfaceForward, goalForward, 0.35D);

                float goalBlend = state.climbing ? 1.0F : 0.0F;
                state.climbBlend = Mth.lerp(0.32F, state.climbBlend, goalBlend);
                if (state.climbBlend < 0.005F && !state.climbing) {
                    state.climbBlend = 0.0F;
                }
            }
        } else if (player instanceof ServerPlayer sp) {
            ClimbState state = SERVER_STATES.get(sp.getUUID());
            if (state != null && state.climbing) {
                if (!canUseArachneClimb(sp)) {
                    applyServerState(sp, false, SurfaceAdhesionHelper.UP);
                } else {
                    sp.resetFallDistance();
                }
            }
        }
    }

    /**
     * Intercepts {@link net.minecraft.world.entity.LivingEntity#travel(Vec3)} for local Arachne players.
     */
    public static boolean handlePlayerTravel(Player player, Vec3 travelVector, boolean jumping) {
        if (!player.level().isClientSide || !player.isLocalPlayer()) {
            if (!player.level().isClientSide && isClimbing(player)) {
                player.resetFallDistance();
            }
            return false;
        }

        ClimbState state = getOrCreate(player);
        state.prevSurfaceNormal = state.surfaceNormal;
        state.prevSurfaceForward = state.surfaceForward;
        state.prevClimbBlend = state.climbBlend;

        if (!canUseArachneClimb(player)) {
            if (state.climbing) {
                exitClimbLocal(player, state, 0);
            }
            decayVisuals(player, state);
            return false;
        }

        if (state.detachCooldown > 0) {
            state.detachCooldown--;
        }
        if (state.jumpWallCooldown > 0) {
            state.jumpWallCooldown--;
        }
        if (!state.climbing && jumping) {
            // Suppress mid-air wall latching across the full arc of a normal jump (~12 ticks)
            state.jumpWallCooldown = Math.max(state.jumpWallCooldown, JUMP_WALL_COOLDOWN_TICKS);
        }

        if (player.isShiftKeyDown()) {
            if (state.climbing) {
                exitClimbLocal(player, state, DETACH_COOLDOWN_SNEAK);
            }
            decayVisuals(player, state);
            return false;
        }

        double probeRadius = state.climbing ? CLING_PROBE_RADIUS : LATCH_PROBE_RADIUS;
        SurfaceAdhesionHelper.SurfaceContact contact = SurfaceAdhesionHelper.probeSurface(
                player.level(),
                player.getBoundingBox(),
                state.climbing ? state.surfaceNormal : SurfaceAdhesionHelper.UP,
                probeRadius,
                true
        );

        // --- NOT YET CLIMBING ---
        if (!state.climbing) {
            boolean pressingForward = travelVector.z > 0.15D;
            boolean shouldLatch = false;

            if (state.detachCooldown == 0 && contact.hasWallOrCeiling()) {
                if (player.onGround()) {
                    // Normal ground jump next to a wall: let Space jump straight up without latching.
                    // Otherwise latch smoothly when walking forward into a 2+ block wall (not 1-block curbs).
                    boolean pushingIntoTallWall = !jumping
                            && player.horizontalCollision
                            && contact.hasTallWall()
                            && pressingForward
                            && player.getXRot() < 30.0F;
                    shouldLatch = pushingIntoTallWall;
                } else {
                    // While airborne:
                    // - Always allow jumping up to grab a ceiling overhead immediately.
                    // - For walls, require the post-jump cooldown to expire (> ~0.65s fall),
                    //   a 2+ block tall wall (never single 1-block ledges), and actively holding Forward (W).
                    boolean hitCeiling = contact.hasCeiling() && (player.verticalCollision || contact.distance() <= 0.14D);
                    boolean hitWallAir = state.jumpWallCooldown == 0
                            && contact.hasTallWall()
                            && pressingForward
                            && !jumping
                            && (player.horizontalCollision || contact.distance() <= 0.10D);
                    shouldLatch = hitCeiling || hitWallAir;
                }
            }

            if (shouldLatch) {
                enterClimbLocal(player, state, contact);
            } else {
                decayVisuals(player, state);
                maybeSyncToServer(state, false);
                return false;
            }
        }

        // --- ALREADY CLIMBING ---
        state.climbTicks++;

        contact = SurfaceAdhesionHelper.probeSurface(
                player.level(),
                player.getBoundingBox(),
                state.surfaceNormal,
                CLING_PROBE_RADIUS,
                true
        );

        if (state.climbTicks > 4 && player.onGround()) {
            boolean movingAwayFromWall = travelVector.z < -0.05D
                    || (Math.abs(travelVector.z) <= 0.05D && Math.abs(travelVector.x) <= 0.05D);
            boolean lookingDown = player.getXRot() > 20.0F;
            boolean noWallOrCeiling = !contact.hasWallOrCeiling();
            if (noWallOrCeiling || lookingDown || movingAwayFromWall) {
                exitClimbLocal(player, state, DETACH_COOLDOWN_LAND);
                decayVisuals(player, state);
                return false;
            }
        }

        if (contact.hasWallOrCeiling()) {
            state.surfaceNormal = SurfaceAdhesionHelper.slerpNormal(state.surfaceNormal, contact.surfaceNormal(), 0.30D);
            state.targetNormal = state.surfaceNormal;
            state.graceTicks = GRACE_TICKS_MAX;
        } else if (state.graceTicks > 0 && !player.onGround()) {
            state.graceTicks--;
        } else {
            exitClimbLocal(player, state, DETACH_COOLDOWN_LAND);
            decayVisuals(player, state);
            return false;
        }

        // Smoothly update body forward vector on the surface plane so front stays forward on ceilings & walls
        Vec3 desiredForward = computeDesiredBodyForward(player, state.surfaceNormal);
        state.surfaceForward = SurfaceAdhesionHelper.slerpNormal(state.surfaceForward, desiredForward, 0.35D);

        state.climbBlend = Mth.lerp(0.35F, state.climbBlend, 1.0F);
        applySurfaceMovement(player, state, travelVector, contact);
        maybeSyncToServer(state, false);
        return true;
    }

    private static Vec3 computeDesiredBodyForward(Player player, Vec3 normal) {
        Vec3 look = player.getLookAngle();
        // On a vertical wall when looking mostly straight into the wall, orient chest UP the wall
        double lookIntoWall = -look.dot(normal);
        if (Math.abs(normal.y) < 0.45D && lookIntoWall > 0.65D && player.getXRot() < 25.0F) {
            Vec3 wallUp = SurfaceAdhesionHelper.projectOntoPlane(SurfaceAdhesionHelper.UP, normal);
            if (wallUp.lengthSqr() > 1.0E-4D) {
                return wallUp.normalize();
            }
        }
        return SurfaceAdhesionHelper.computeSurfaceForward(look, normal, player.getYRot());
    }

    private static void enterClimbLocal(
            Player player,
            ClimbState state,
            SurfaceAdhesionHelper.SurfaceContact contact
    ) {
        double oldHeight = player.getBbHeight();
        boolean wasOnGround = player.onGround();

        state.climbing = true;
        state.climbTicks = 0;
        state.surfaceNormal = contact.surfaceNormal().lengthSqr() > 1.0E-4D
                ? contact.surfaceNormal().normalize()
                : SurfaceAdhesionHelper.UP;
        state.targetNormal = state.surfaceNormal;
        state.surfaceForward = computeDesiredBodyForward(player, state.surfaceNormal);
        state.prevSurfaceForward = state.surfaceForward;
        state.graceTicks = GRACE_TICKS_MAX;

        player.refreshDimensions();

        if (contact.hasCeiling() && state.surfaceNormal.y < -0.30D && oldHeight > CLIMBING_DIMENSIONS.height()) {
            double shiftY = Math.max(0.0D, oldHeight - CLIMBING_DIMENSIONS.height() - 0.05D);
            AABB raised = player.getBoundingBox().move(0.0D, shiftY, 0.0D);
            if (player.level().noCollision(player, raised)) {
                player.setPos(player.getX(), player.getY() + shiftY, player.getZ());
            }
        } else if (wasOnGround && contact.hasWall()) {
            double liftY = 0.40D;
            AABB lifted = player.getBoundingBox().move(0.0D, liftY, 0.0D);
            if (player.level().noCollision(player, lifted)) {
                player.setPos(player.getX(), player.getY() + liftY, player.getZ());
            }
        }

        player.resetFallDistance();
        maybeSyncToServer(state, true);
    }

    private static void exitClimbLocal(Player player, ClimbState state, int cooldownTicks) {
        double climbingHeight = player.getBbHeight();
        state.climbing = false;
        state.climbTicks = 0;
        state.detachCooldown = Math.max(state.detachCooldown, cooldownTicks);
        state.graceTicks = 0;
        state.targetNormal = SurfaceAdhesionHelper.UP;

        player.refreshDimensions();

        // If detaching directly under a ceiling so the expanded standing box collides above,
        // nudge down smoothly if clear below so the head never clips into the ceiling.
        if (!player.onGround() && player.getBbHeight() > climbingHeight
                && !player.level().noCollision(player, player.getBoundingBox())) {
            double drop = player.getBbHeight() - climbingHeight + 0.05D;
            AABB lowered = player.getBoundingBox().move(0.0D, -drop, 0.0D);
            if (player.level().noCollision(player, lowered)) {
                player.setPos(player.getX(), player.getY() - drop, player.getZ());
            }
        }

        maybeSyncToServer(state, true);
    }

    private static void decayVisuals(Player player, ClimbState state) {
        state.surfaceNormal = SurfaceAdhesionHelper.slerpNormal(state.surfaceNormal, SurfaceAdhesionHelper.UP, 0.35D);
        Vec3 uprightFwd = Vec3.directionFromRotation(0.0F, player.yBodyRot);
        state.surfaceForward = SurfaceAdhesionHelper.slerpNormal(state.surfaceForward, uprightFwd, 0.35D);
        state.climbBlend = Mth.lerp(0.35F, state.climbBlend, 0.0F);
        if (state.climbBlend < 0.005F) {
            state.climbBlend = 0.0F;
        }
    }

    private static void applySurfaceMovement(
            Player player,
            ClimbState state,
            Vec3 travelVector,
            SurfaceAdhesionHelper.SurfaceContact contact
    ) {
        Vec3 normal = state.surfaceNormal;
        Vec3 look = player.getLookAngle();

        Vec3 forward;
        double lookIntoWall = -look.dot(normal);
        if (Math.abs(normal.y) < 0.45D && lookIntoWall > 0.55D && player.getXRot() < 25.0F) {
            Vec3 wallUp = SurfaceAdhesionHelper.projectOntoPlane(SurfaceAdhesionHelper.UP, normal);
            Vec3 projLook = SurfaceAdhesionHelper.projectOntoPlane(look, normal);
            Vec3 mixed = wallUp.normalize().scale(0.85D).add(projLook.scale(0.35D));
            forward = mixed.lengthSqr() > 1.0E-5D ? mixed.normalize() : wallUp.normalize();
        } else {
            forward = SurfaceAdhesionHelper.computeSurfaceForward(look, normal, player.getYRot());
        }

        Vec3 camLeft = SurfaceAdhesionHelper.UP.cross(look);
        if (camLeft.lengthSqr() < 0.01D) {
            Vec3 horizYaw = Vec3.directionFromRotation(0.0F, player.getYRot());
            camLeft = SurfaceAdhesionHelper.UP.cross(horizYaw);
        }
        Vec3 left = SurfaceAdhesionHelper.projectOntoPlane(camLeft, normal);
        left = left.lengthSqr() > 1.0E-6D ? left.normalize() : Vec3.ZERO;

        double fwdInput = travelVector.z;
        double leftInput = travelVector.x;
        Vec3 inputDir = forward.scale(fwdInput).add(left.scale(leftInput));
        double inputMag = inputDir.length();
        if (inputMag > 1.0D) {
            inputDir = inputDir.scale(1.0D / inputMag);
            inputMag = 1.0D;
        }

        double baseSpeed = Math.max(0.16D, player.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.95D);
        if (player.isSprinting()) {
            baseSpeed *= 1.22D;
        }

        Vec3 prevTangent = SurfaceAdhesionHelper.projectOntoPlane(player.getDeltaMovement(), normal);
        Vec3 newTangent;
        if (inputMag > 0.02D) {
            Vec3 targetVel = inputDir.scale(baseSpeed);
            newTangent = prevTangent.lerp(targetVel, 0.55D);
        } else {
            newTangent = prevTangent.scale(0.30D);
            if (newTangent.lengthSqr() < 1.0E-4D) {
                newTangent = Vec3.ZERO;
            }
        }

        // Gentle adhesion: only pull strongly when bridging a slope/corner gap, never slam into thin panes
        double adhesionStrength;
        if (!contact.hasWallOrCeiling()) {
            adhesionStrength = 0.08D;
        } else if (contact.distance() > 0.08D) {
            adhesionStrength = 0.11D;
        } else if (contact.distance() > 0.01D) {
            adhesionStrength = 0.045D;
        } else {
            adhesionStrength = 0.018D;
        }
        Vec3 adhesion = normal.scale(-adhesionStrength);

        Vec3 totalVel = newTangent.add(adhesion);
        player.setDeltaMovement(totalVel);
        player.move(MoverType.SELF, totalVel);
        player.resetFallDistance();

        Vec3 postTangent = SurfaceAdhesionHelper.projectOntoPlane(player.getDeltaMovement(), normal);
        player.setDeltaMovement(postTangent);

        player.calculateEntityAnimation(true);
    }

    private static void maybeSyncToServer(ClimbState state, boolean force) {
        if (state.syncCooldown > 0) {
            state.syncCooldown--;
        }
        boolean changedBool = state.climbing != state.lastSyncedClimbing;
        boolean changedNormal = state.climbing && state.surfaceNormal.dot(state.lastSyncedNormal) < 0.985D && state.syncCooldown == 0;
        if (force || changedBool || changedNormal) {
            state.lastSyncedClimbing = state.climbing;
            state.lastSyncedNormal = state.surfaceNormal;
            state.syncCooldown = 3;
            PacketDistributor.sendToServer(new SyncArachneClimbToServerPayload(
                    state.climbing,
                    (float) state.surfaceNormal.x,
                    (float) state.surfaceNormal.y,
                    (float) state.surfaceNormal.z
            ));
        }
    }

    public static void handleServerSync(ServerPlayer player, boolean climbing, float nx, float ny, float nz) {
        boolean allowed = climbing && canUseArachneClimb(player);
        Vec3 normal = new Vec3(nx, ny, nz);
        if (normal.lengthSqr() < 1.0E-4D || !Double.isFinite(nx) || !Double.isFinite(ny) || !Double.isFinite(nz)) {
            normal = SurfaceAdhesionHelper.UP;
        } else {
            normal = normal.normalize();
        }
        applyServerState(player, allowed, allowed ? normal : SurfaceAdhesionHelper.UP);
    }

    private static void applyServerState(ServerPlayer player, boolean climbing, Vec3 normal) {
        ClimbState state = SERVER_STATES.computeIfAbsent(player.getUUID(), id -> new ClimbState());
        boolean toggled = state.climbing != climbing;
        state.climbing = climbing;
        state.surfaceNormal = normal;
        state.targetNormal = normal;
        if (climbing) {
            player.resetFallDistance();
        }
        if (toggled) {
            player.refreshDimensions();
        }
        PacketDistributor.sendToPlayersTrackingEntity(player, new SyncArachneClimbToClientPayload(
                player.getId(), climbing, (float) normal.x, (float) normal.y, (float) normal.z
        ));
    }

    public static void handleClientRemoteSync(Player remotePlayer, boolean climbing, float nx, float ny, float nz) {
        if (remotePlayer == null || remotePlayer.isLocalPlayer()) return;
        ClimbState state = CLIENT_STATES.computeIfAbsent(remotePlayer.getUUID(), id -> new ClimbState());
        boolean toggled = state.climbing != climbing;
        state.climbing = climbing;
        Vec3 normal = new Vec3(nx, ny, nz);
        state.targetNormal = normal.lengthSqr() > 1.0E-4D ? normal.normalize() : SurfaceAdhesionHelper.UP;
        if (toggled) {
            remotePlayer.refreshDimensions();
        }
    }

    public static void clearPlayer(UUID uuid) {
        CLIENT_STATES.remove(uuid);
        SERVER_STATES.remove(uuid);
    }

    public static void clearAllServer() {
        SERVER_STATES.clear();
    }
}
