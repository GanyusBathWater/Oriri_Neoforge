package net.ganyusbathwater.oririmod.client.physics;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.cache.object.GeoBone;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * Procedural animation &amp; spring-inertia controller for the Feline Essence:
 * <ul>
 *   <li><b>11-segment cat tail</b> ({@code tail}..{@code tail11}): held low &amp; relaxed when safe,
 *       arching upward into an alert S-curve when hostile mobs are nearby.</li>
 *   <li><b>Cat ears &amp; tips</b> ({@code left_ear}/{@code left_ear_tip}, {@code right_ear}/{@code right_ear_tip}):
 *       subtle alert/crouch ear posture plus snappy randomized ear-tip twitching.</li>
 * </ul>
 */
public final class FelinePhysicsController {

    private FelinePhysicsController() {}

    public static final int NUM_SEGMENTS = 11;
    private static final String[] BONE_NAMES = new String[NUM_SEGMENTS];

    static {
        BONE_NAMES[0] = "tail";
        for (int i = 1; i < NUM_SEGMENTS; i++) {
            BONE_NAMES[i] = "tail" + (i + 1);
        }
    }

    /** Relaxed low carriage when no hostile mobs are nearby (deg per segment). */
    private static final float[] LOW_PITCH_DEG = {
            20.0F, 16.0F, 10.0F,  4.0F, -4.0F,
            -7.0F, -6.0F, -4.0F, -1.0F,  2.0F,  3.0F
    };

    /** Alert upward cat tail carriage when hostile mobs are nearby (deg per segment). */
    private static final float[] ALERT_UP_PITCH_DEG = {
            -18.0F, -18.0F, -14.0F, -8.0F,  2.0F,
              8.0F,  10.0F,   8.0F,  4.0F,  0.0F, -4.0F
    };

    /** Horizontal body alignment (swimming, crawling, elytra glide, sleeping). */
    private static final float[] HORIZONTAL_PITCH_DEG = {
            32.0F, 28.0F, 18.0F, 10.0F, 4.0F,
             0.0F,  0.0F,  0.0F,  0.0F, 0.0F, 0.0F
    };

    private static final float[] AIR_PITCH_WEIGHT = {
            0.16F, 0.14F, 0.12F, 0.10F, 0.09F,
            0.08F, 0.07F, 0.07F, 0.06F, 0.06F, 0.05F
    };

    private static final float[] CROUCH_COUNTER_WEIGHT = {
            0.48F, 0.30F, 0.15F, 0.07F
    };

    public static final class FelineState {
        public final float[] lagYaw = new float[NUM_SEGMENTS];
        public final float[] prevLagYaw = new float[NUM_SEGMENTS];
        public final float[] lagYawVel = new float[NUM_SEGMENTS];

        public float airPitch = 0.0F;
        public float prevAirPitch = 0.0F;
        public float airPitchVel = 0.0F;

        public float moveBlend = 0.0F;
        public float prevMoveBlend = 0.0F;

        public float sprintBlend = 0.0F;
        public float prevSprintBlend = 0.0F;

        public float crouchBlend = 0.0F;
        public float prevCrouchBlend = 0.0F;

        public float horizontalBlend = 0.0F;
        public float prevHorizontalBlend = 0.0F;

        public float hostileBlend = 0.0F;
        public float prevHostileBlend = 0.0F;
        public boolean hostileNearby = false;
        public int lastHostileCheckTick = -100;

        // Ear tip twitch state (0 = inactive, 1..TWITCH_LEN = active twitch)
        public int twitchTimer = 0;
        public int prevTwitchTimer = 0;
        public boolean twitchLeftEar = true;
        public int nextTwitchCooldown = 60;

        public float phase = 0.0F;
        public float prevPhase = 0.0F;

        public double lastX = 0;
        public double lastY = 0;
        public double lastZ = 0;
        public float lastBodyYaw = 0;
        public int lastSimTick = -1;
        public boolean initialized = false;

        private static final int TWITCH_LEN = 6;

        public void step(LivingEntity entity, boolean isHorizontal, boolean isCrouching) {
            double curX = entity.getX();
            double curY = entity.getY();
            double curZ = entity.getZ();

            if (!initialized) {
                lastX = curX;
                lastY = curY;
                lastZ = curZ;
                lastBodyYaw = entity.yBodyRot;
                initialized = true;
                return;
            }

            System.arraycopy(lagYaw, 0, prevLagYaw, 0, NUM_SEGMENTS);
            prevAirPitch = airPitch;
            prevMoveBlend = moveBlend;
            prevSprintBlend = sprintBlend;
            prevCrouchBlend = crouchBlend;
            prevHorizontalBlend = horizontalBlend;
            prevHostileBlend = hostileBlend;
            prevPhase = phase;
            prevTwitchTimer = twitchTimer;

            // Check nearby hostile mobs once every 10 ticks
            if (entity.tickCount - lastHostileCheckTick >= 10) {
                lastHostileCheckTick = entity.tickCount;
                hostileNearby = !entity.level().getEntitiesOfClass(
                        Mob.class,
                        entity.getBoundingBox().inflate(14.0),
                        m -> m.isAlive() && m instanceof Enemy
                ).isEmpty();
            }

            double dx = curX - lastX;
            double dy = curY - lastY;
            double dz = curZ - lastZ;
            lastX = curX;
            lastY = curY;
            lastZ = curZ;

            double horizSpeed = Math.sqrt(dx * dx + dz * dz);
            boolean isSprinting = entity.isSprinting() || horizSpeed > 0.22;
            boolean isMoving = horizSpeed > 0.015;

            float deltaBodyYaw = Mth.wrapDegrees(entity.yBodyRot - lastBodyYaw);
            lastBodyYaw = entity.yBodyRot;

            moveBlend = Mth.lerp(0.22F, moveBlend, isMoving ? 1.0F : 0.0F);
            sprintBlend = Mth.lerp(0.20F, sprintBlend, isSprinting ? 1.0F : 0.0F);
            crouchBlend = Mth.lerp(0.32F, crouchBlend, (isCrouching && !isHorizontal) ? 1.0F : 0.0F);
            horizontalBlend = Mth.lerp(0.25F, horizontalBlend, isHorizontal ? 1.0F : 0.0F);
            hostileBlend = Mth.lerp(0.14F, hostileBlend, hostileNearby ? 1.0F : 0.0F);

            // Gait phase advance
            float phaseStep = 0.075F + moveBlend * 0.14F + sprintBlend * 0.14F + hostileBlend * 0.03F;
            phase += phaseStep;

            // Spring-damped turn lag along the 11-segment tail
            float targetRootLag = Mth.clamp(-deltaBodyYaw * 0.55F, -24.0F, 24.0F);
            for (int i = 0; i < NUM_SEGMENTS; i++) {
                float target = (i == 0) ? targetRootLag : lagYaw[i - 1] * 0.86F;
                float force = (target - lagYaw[i]) * 0.34F;
                lagYawVel[i] = (lagYawVel[i] + force) * 0.62F;
                lagYaw[i] += lagYawVel[i];
            }

            // Air vertical drag
            float targetAir = entity.onGround() ? 0.0F : Mth.clamp((float) (-dy * 38.0), -28.0F, 26.0F);
            float airForce = (targetAir - airPitch) * 0.28F;
            airPitchVel = (airPitchVel + airForce) * 0.65F;
            airPitch += airPitchVel;

            // Ear tip twitch state machine
            if (twitchTimer > 0) {
                twitchTimer++;
                if (twitchTimer > TWITCH_LEN) {
                    twitchTimer = 0;
                    nextTwitchCooldown = 50 + entity.getRandom().nextInt(65);
                }
            } else {
                nextTwitchCooldown--;
                if (nextTwitchCooldown <= 0) {
                    twitchTimer = 1;
                    twitchLeftEar = entity.getRandom().nextBoolean();
                }
            }
        }
    }

    private static final Map<LivingEntity, FelineState> STATES = new WeakHashMap<>();

    public static void applyFelinePhysics(LivingEntity entity,
                                          Function<String, GeoBone> boneFinder,
                                          float partialTick) {
        if (entity == null || boneFinder == null) return;

        FelineState state = STATES.computeIfAbsent(entity, e -> new FelineState());

        boolean isHorizontal = entity.isSleeping()
                || entity.getPose() == Pose.SLEEPING
                || entity.isVisuallySwimming()
                || entity.getPose() == Pose.SWIMMING
                || entity.isFallFlying()
                || entity.getPose() == Pose.FALL_FLYING;
        if (entity instanceof Player player && player.getSwimAmount(partialTick) > 0.05F) {
            isHorizontal = true;
        }
        boolean isCrouching = entity.isCrouching() && !isHorizontal;

        if (entity.tickCount != state.lastSimTick) {
            state.step(entity, isHorizontal, isCrouching);
            state.lastSimTick = entity.tickCount;
        }

        float moveB = Mth.lerp(partialTick, state.prevMoveBlend, state.moveBlend);
        float sprintB = Mth.lerp(partialTick, state.prevSprintBlend, state.sprintBlend);
        float crouchB = Mth.lerp(partialTick, state.prevCrouchBlend, state.crouchBlend);
        float horizB = Mth.lerp(partialTick, state.prevHorizontalBlend, state.horizontalBlend);
        float hostileB = Mth.lerp(partialTick, state.prevHostileBlend, state.hostileBlend);
        float airP = Mth.lerp(partialTick, state.prevAirPitch, state.airPitch);
        float phase = Mth.lerp(partialTick, state.prevPhase, state.phase);

        // 1. Apply 11-segment cat tail animation
        for (int i = 0; i < NUM_SEGMENTS; i++) {
            GeoBone bone = boneFinder.apply(BONE_NAMES[i]);
            if (bone == null) continue;

            float basePitch = Mth.lerp(hostileB, LOW_PITCH_DEG[i], ALERT_UP_PITCH_DEG[i]);
            float pitchDeg = Mth.lerp(horizB, basePitch, HORIZONTAL_PITCH_DEG[i]);
            if (i < CROUCH_COUNTER_WEIGHT.length) {
                pitchDeg += crouchB * 22.0F * CROUCH_COUNTER_WEIGHT[i];
            }
            pitchDeg += airP * AIR_PITCH_WEIGHT[i];

            float lagY = Mth.lerp(partialTick, state.prevLagYaw[i], state.lagYaw[i]);
            // Traveling cat-tail S-sway (more expressive near the tip)
            float tipFactor = 0.25F + 0.75F * ((float) i / (NUM_SEGMENTS - 1));
            float swayAmp = (2.8F + moveB * 3.5F + sprintB * 2.5F + hostileB * 1.8F) * tipFactor;
            float swayYaw = Mth.sin(phase - i * 0.48F) * swayAmp;

            float rotX = bone.getInitialSnapshot().getRotX() + pitchDeg * Mth.DEG_TO_RAD;
            float rotY = bone.getInitialSnapshot().getRotY() + (lagY + swayYaw) * Mth.DEG_TO_RAD;
            bone.setRotX(rotX);
            bone.setRotY(rotY);
        }

        // 2. Apply cat ear base posture & snappy ear-tip twitching
        float earAlertPitch = (-4.0F * hostileB - 3.0F * sprintB + 10.0F * crouchB) * Mth.DEG_TO_RAD;
        float earCrouchFlare = (8.0F * crouchB) * Mth.DEG_TO_RAD;

        GeoBone leftEar = boneFinder.apply("left_ear");
        if (leftEar != null) {
            leftEar.setRotX(leftEar.getInitialSnapshot().getRotX() + earAlertPitch);
            leftEar.setRotZ(leftEar.getInitialSnapshot().getRotZ() - earCrouchFlare);
        }
        GeoBone rightEar = boneFinder.apply("right_ear");
        if (rightEar != null) {
            rightEar.setRotX(rightEar.getInitialSnapshot().getRotX() + earAlertPitch);
            rightEar.setRotZ(rightEar.getInitialSnapshot().getRotZ() + earCrouchFlare);
        }

        float twitchAmount = 0.0F;
        if (state.twitchTimer > 0) {
            float t = Mth.lerp(partialTick, state.prevTwitchTimer, state.twitchTimer) / FelineState.TWITCH_LEN;
            twitchAmount = Mth.sin(Mth.clamp(t, 0.0F, 1.0F) * Mth.PI);
        }

        GeoBone leftTip = boneFinder.apply("left_ear_tip");
        if (leftTip != null) {
            float amt = state.twitchLeftEar ? twitchAmount : 0.0F;
            leftTip.setRotX(leftTip.getInitialSnapshot().getRotX() - (26.0F * amt) * Mth.DEG_TO_RAD);
            leftTip.setRotZ(leftTip.getInitialSnapshot().getRotZ() - (14.0F * amt) * Mth.DEG_TO_RAD);
        }
        GeoBone rightTip = boneFinder.apply("right_ear_tip");
        if (rightTip != null) {
            float amt = !state.twitchLeftEar ? twitchAmount : 0.0F;
            rightTip.setRotX(rightTip.getInitialSnapshot().getRotX() - (26.0F * amt) * Mth.DEG_TO_RAD);
            rightTip.setRotZ(rightTip.getInitialSnapshot().getRotZ() + (14.0F * amt) * Mth.DEG_TO_RAD);
        }
    }
}
