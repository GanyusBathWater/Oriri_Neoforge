package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.damage.ModDamageTypes;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.util.SingularityTransitionTimeline;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Boss-Attack Singularity Black Hole / White Hole Entity (separate from {@link BlackHoleEntity}).
 *
 * <ul>
 *     <li><b>Black Hole Mode:</b> Starts at 1/8 block ({@code 0.125}) and grows quadratically,
 *         pulling living entities inward, dealing armor-ignoring contact damage, and overtaking
 *         the camera/HUD once engulfed.</li>
 *     <li><b>White Hole Mode:</b> Time-reversed luminous counterpart that violently repels living
 *         entities, tears blocks across the full render distance into high-speed flying debris
 *         (respecting {@code mobGriefing}, debug block-destruction toggle, and never breaking
 *         indestructible blocks like bedrock), slowly shrinks as it expels matter, and vanishes.</li>
 *     <li><b>Cinematic Transition:</b> Smooth 8-second (speed-scalable) Haggard-Rovelli bounce
 *         (Black -> White) and Eardley instability collapse (White -> Black).</li>
 * </ul>
 */
public class SingularityEntity extends Entity {

    /** Critical Schwarzschild shadow factor: b_crit / r_s = 3*sqrt(3)/2. */
    public static final float B_CRIT = 2.5980762f;

    public static final float DEFAULT_START_RADIUS = 0.125f;
    public static final float DEFAULT_GROWTH_LINEAR = 0.10f;
    public static final float DEFAULT_GROWTH_QUADRATIC = 0.28f;
    public static final int DEFAULT_MAX_LIFETIME_TICKS = 600;
    public static final int DEFAULT_WHITE_EMIT_TICKS = 400; // 20s white hole emission & slow shrink
    public static final float DEFAULT_DISK_OUTER_RS = 7.5f;
    public static final float DEFAULT_LOCAL_DISTORT_RS = 10.5f;

    public static final int DEFAULT_RING_COLOR = 0xFFE094;
    public static final int DEFAULT_INNER_COLOR = 0xFF9E29;
    public static final int DEFAULT_OUTER_COLOR = 0xBD2E08;

    private static final EntityDataAccessor<Float> START_RADIUS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GROWTH_LINEAR =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GROWTH_QUADRATIC =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MAX_LIFETIME_TICKS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE_TICKS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FULL_LENSING =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> LOCAL_DISTORT_RADIUS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DISK_OUTER_RS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> RING_COLOR =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INNER_COLOR =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OUTER_COLOR =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DISK_TILT_X =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DISK_TILT_Z =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> END_HOLD =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.BOOLEAN);

    // White Hole & Cinematic Transition synced state
    private static final EntityDataAccessor<Boolean> IS_WHITE_HOLE =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> TRANSITION_DIR =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRANSITION_TICKS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRANSITION_DURATION =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FROZEN_RADIUS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WHITE_PEAK_RADIUS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> WHITE_EMIT_TICKS =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BLOCK_DESTRUCTION =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.BOOLEAN);

    // Server-side transient flag so the climax burst fires once per Black->White bounce
    private boolean climaxBurstFired = false;

    public SingularityEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public SingularityEntity(Level level, double x, double y, double z) {
        this(ModEntities.SINGULARITY.get(), level);
        this.setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(START_RADIUS, DEFAULT_START_RADIUS);
        builder.define(GROWTH_LINEAR, DEFAULT_GROWTH_LINEAR);
        builder.define(GROWTH_QUADRATIC, DEFAULT_GROWTH_QUADRATIC);
        builder.define(MAX_LIFETIME_TICKS, DEFAULT_MAX_LIFETIME_TICKS);
        builder.define(AGE_TICKS, 0);
        builder.define(FULL_LENSING, true);
        builder.define(LOCAL_DISTORT_RADIUS, DEFAULT_LOCAL_DISTORT_RS);
        builder.define(DISK_OUTER_RS, DEFAULT_DISK_OUTER_RS);
        builder.define(RING_COLOR, DEFAULT_RING_COLOR);
        builder.define(INNER_COLOR, DEFAULT_INNER_COLOR);
        builder.define(OUTER_COLOR, DEFAULT_OUTER_COLOR);
        builder.define(DISK_TILT_X, 14.0f);
        builder.define(DISK_TILT_Z, 8.0f);
        builder.define(END_HOLD, false);

        builder.define(IS_WHITE_HOLE, false);
        builder.define(TRANSITION_DIR, SingularityTransitionTimeline.DIR_NONE);
        builder.define(TRANSITION_TICKS, 0);
        builder.define(TRANSITION_DURATION, 160);
        builder.define(FROZEN_RADIUS, -1.0f);
        builder.define(WHITE_PEAK_RADIUS, 8.0f);
        builder.define(WHITE_EMIT_TICKS, 0);
        builder.define(BLOCK_DESTRUCTION, true);
    }

    /**
     * Initializes this entity directly as an active White Hole (e.g. from the Visual Debug menu).
     */
    public void initAsWhiteHole(float peakRadius, boolean allowBlockDestruction) {
        this.entityData.set(IS_WHITE_HOLE, true);
        this.entityData.set(TRANSITION_DIR, SingularityTransitionTimeline.DIR_NONE);
        this.entityData.set(TRANSITION_TICKS, 0);
        this.entityData.set(WHITE_PEAK_RADIUS, Math.max(1.5f, peakRadius));
        this.entityData.set(WHITE_EMIT_TICKS, 0);
        this.entityData.set(FROZEN_RADIUS, -1.0f);
        this.entityData.set(BLOCK_DESTRUCTION, allowBlockDestruction);
    }

    /**
     * Starts an 8-second (speed-scaled) cinematic transition between Black Hole and White Hole.
     *
     * @param direction       {@link SingularityTransitionTimeline#DIR_BLACK_TO_WHITE} or {@code DIR_WHITE_TO_BLACK}
     * @param speedMultiplier 0.5f, 1.0f, or 2.0f
     */
    public void startTransition(int direction, float speedMultiplier) {
        if (direction != SingularityTransitionTimeline.DIR_BLACK_TO_WHITE
                && direction != SingularityTransitionTimeline.DIR_WHITE_TO_BLACK) {
            return;
        }
        float currentR = getBaseShadowRadius(0.0f);
        int durationTicks = Math.max(20, Math.round((SingularityTransitionTimeline.BASE_DURATION_SECONDS / Math.max(0.25f, speedMultiplier)) * 20.0f));
        this.entityData.set(FROZEN_RADIUS, Math.max(1.5f, currentR));
        this.entityData.set(TRANSITION_DIR, direction);
        this.entityData.set(TRANSITION_TICKS, 0);
        this.entityData.set(TRANSITION_DURATION, durationTicks);
        this.climaxBurstFired = false;
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);

        if (this.level().isClientSide) {
            return;
        }

        int transDir = getTransitionDir();
        if (transDir != SingularityTransitionTimeline.DIR_NONE) {
            tickTransition(transDir);
            return;
        }

        if (isWhiteHole()) {
            tickWhiteHole();
        } else {
            tickBlackHole();
        }
    }

    private void tickTransition(int transDir) {
        int nextTicks = getTransitionTicks() + 1;
        int duration = Math.max(1, getTransitionDuration());
        this.entityData.set(TRANSITION_TICKS, nextTicks);

        float u = (float) nextTicks / (float) duration;

        // At 5.5s climax of Black -> White bounce: massive outward repulsion impulse & initial debris burst!
        if (transDir == SingularityTransitionTimeline.DIR_BLACK_TO_WHITE
                && !climaxBurstFired
                && u >= SingularityTransitionTimeline.CLIMAX_U) {
            climaxBurstFired = true;
            float baseR = Math.max(4.0f, getFrozenRadius());
            applyRadialForceAndDamage(baseR, true, true, 3.2);
            if (this.level() instanceof ServerLevel sl) {
                launchWhiteHoleDebris(sl, 28, 18);
            }
        }

        // Ongoing debris emission during the explosive emergence phase (5.5s .. 8.0s)
        if (transDir == SingularityTransitionTimeline.DIR_BLACK_TO_WHITE
                && u >= SingularityTransitionTimeline.CLIMAX_U
                && this.level() instanceof ServerLevel sl) {
            launchWhiteHoleDebris(sl, 18, 10);
        }

        if (nextTicks >= duration) {
            float frozenR = Math.max(2.0f, getFrozenRadius());
            this.entityData.set(TRANSITION_DIR, SingularityTransitionTimeline.DIR_NONE);
            this.entityData.set(TRANSITION_TICKS, 0);
            this.entityData.set(FROZEN_RADIUS, -1.0f);

            if (transDir == SingularityTransitionTimeline.DIR_BLACK_TO_WHITE) {
                this.entityData.set(IS_WHITE_HOLE, true);
                this.entityData.set(WHITE_PEAK_RADIUS, Math.max(5.0f, frozenR));
                this.entityData.set(WHITE_EMIT_TICKS, 0);
            } else {
                this.entityData.set(IS_WHITE_HOLE, false);
                this.entityData.set(START_RADIUS, Math.max(DEFAULT_START_RADIUS, Math.min(frozenR, 8.0f)));
                this.entityData.set(AGE_TICKS, 0);
            }
        }
    }

    private void tickBlackHole() {
        int nextAge = getAgeTicks() + 1;
        this.entityData.set(AGE_TICKS, nextAge);

        int maxLife = getMaxLifetimeTicks();
        if (maxLife > 0 && nextAge >= maxLife) {
            this.discard();
            return;
        }

        float shadowR = getBaseShadowRadius(0.0f);
        applyRadialForceAndDamage(shadowR, false, (nextAge % 10 == 0), 1.0);
    }

    private void tickWhiteHole() {
        int emitTicks = getWhiteEmitTicks() + 1;
        this.entityData.set(WHITE_EMIT_TICKS, emitTicks);

        if (emitTicks >= DEFAULT_WHITE_EMIT_TICKS) {
            this.discard();
            return;
        }

        float shadowR = getBaseShadowRadius(0.0f);
        applyRadialForceAndDamage(shadowR, true, (emitTicks % 10 == 0), 1.0);

        if (this.level() instanceof ServerLevel sl) {
            launchWhiteHoleDebris(sl, 24, 10);
        }
    }

    private void applyRadialForceAndDamage(float shadowR, boolean repel, boolean doDamageTick, double forceMultiplier) {
        double range = Math.min(180.0, Math.max(8.0, shadowR * 6.5));
        AABB queryBox = new AABB(
                this.getX() - range, this.getY() - range, this.getZ() - range,
                this.getX() + range, this.getY() + range, this.getZ() + range
        );

        List<Entity> targets = this.level().getEntities(this, queryBox,
                e -> e instanceof LivingEntity living && living.isAlive());
        if (targets.isEmpty()) return;

        Vec3 center = this.position();
        double rs = shadowR / B_CRIT;
        double diskOuterWorld = rs * getDiskOuterRs();
        Vector3f diskNormal = computeDiskNormal(new Vector3f());
        DamageSource singularityDamage = doDamageTick ? ModDamageTypes.getSingularityDamage(this.level(), this) : null;

        for (Entity entity : targets) {
            if (!(entity instanceof LivingEntity living)) continue;
            // Same rule for both Black Hole & White Hole: push affects non-flying creative players; skip spectator & flying creative
            if (living instanceof Player p && (p.isSpectator() || (p.isCreative() && p.getAbilities().flying))) {
                continue;
            }

            Vec3 targetCenter = living.getBoundingBox().getCenter();
            Vec3 toCenter = center.subtract(targetCenter);
            double dist = toCenter.length();
            if (dist > range) continue;

            if (dist > 0.15) {
                Vec3 dir = toCenter.scale(1.0 / dist);
                if (repel) {
                    dir = dir.scale(-1.0);
                }
                double falloff = Math.max(0.0, 1.0 - (dist / range));
                double clampedDist = Math.max(dist, Math.max(0.8, shadowR * 0.45));
                double strength = (0.095 * shadowR * Math.pow(shadowR, 0.35)) / (clampedDist * clampedDist)
                        + 0.014 * falloff * Math.min(2.5, 0.45 + shadowR * 0.25);
                double maxAccel = Math.min(0.65, 0.055 + shadowR * 0.018);
                double accel = Math.min(strength, maxAccel) * (0.25 + 0.75 * falloff) * forceMultiplier;

                Vec3 pushVec = dir.scale(accel);
                if (repel) {
                    // Add slight upward lift so repelled targets get hurled dramatically
                    pushVec = pushVec.add(0.0, Math.min(0.35, accel * 0.45), 0.0);
                }
                living.setDeltaMovement(living.getDeltaMovement().add(pushVec));
                living.hurtMarked = true;
                living.resetFallDistance();
            }

            if (doDamageTick && singularityDamage != null) {
                if (living instanceof Player p && (p.isCreative() || p.isSpectator())) {
                    continue;
                }
                if (dist <= shadowR * 1.05) {
                    living.hurt(singularityDamage, 5.0f);
                } else if (dist <= diskOuterWorld) {
                    double planeDist = Math.abs(
                            (targetCenter.x - center.x) * diskNormal.x
                                    + (targetCenter.y - center.y) * diskNormal.y
                                    + (targetCenter.z - center.z) * diskNormal.z
                    );
                    double slabHalf = Math.max(1.0, shadowR * 0.45);
                    if (planeDist <= slabHalf || dist <= shadowR * 1.45) {
                        living.hurt(singularityDamage, 2.0f);
                    }
                }
            }
        }
    }

    /**
     * Tears destructible blocks across the full server render distance and launches them outward
     * as high-speed {@link FallingBlockEntity} debris (no item drops, never breaks indestructible
     * blocks like bedrock, respects {@code mobGriefing} and the debug block-destruction toggle).
     */
    private void launchWhiteHoleDebris(ServerLevel sl, int sampleAttempts, int maxFallingEntities) {
        if (!isBlockDestructionEnabled()) return;
        if (!sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;

        int viewDistChunks = Math.max(4, sl.getServer().getPlayerList().getViewDistance());
        double maxRadius = viewDistChunks * 16.0;

        RandomSource rng = sl.random;
        Vec3 center = this.position();
        int spawnedEntities = 0;
        boolean playedBreakSound = false;

        for (int i = 0; i < sampleAttempts; i++) {
            // Bias slightly toward near-to-mid distances while still reaching the full render distance
            double frac = rng.nextDouble();
            double dist = 3.0 + (frac * frac) * (maxRadius - 3.0);
            double angle = rng.nextDouble() * Math.PI * 2.0;

            int bx = Mth.floor(center.x + Math.cos(angle) * dist);
            int bz = Mth.floor(center.z + Math.sin(angle) * dist);

            BlockPos probe = new BlockPos(bx, Mth.floor(center.y), bz);
            if (!sl.isLoaded(probe)) continue;

            // Grab the top exposed surface block so terrain visibly tears apart across the landscape
            int surfaceY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1;
            if (surfaceY <= sl.getMinBuildHeight()) continue;

            // Occasionally dig 1-2 blocks deeper to carve dramatic craters
            int targetY = surfaceY - rng.nextInt(3);
            BlockPos targetPos = new BlockPos(bx, Math.max(sl.getMinBuildHeight() + 1, targetY), bz);
            BlockState state = sl.getBlockState(targetPos);

            if (state.isAir() || !state.getFluidState().isEmpty()) continue;
            // Never destroy bedrock or any indestructible block (destroySpeed < 0)
            if (state.getDestroySpeed(sl, targetPos) < 0.0f) continue;

            if (spawnedEntities < maxFallingEntities) {
                // FallingBlockEntity.fall removes the source block and spawns the flying block entity
                FallingBlockEntity debris = FallingBlockEntity.fall(sl, targetPos, state);
                debris.dropItem = false;

                Vec3 fromHole = Vec3.atCenterOf(targetPos).subtract(center);
                Vec3 outDir = fromHole.lengthSqr() > 1e-4
                        ? fromHole.normalize()
                        : new Vec3(Math.cos(angle), 0.35, Math.sin(angle)).normalize();
                double speed = 1.25 + rng.nextDouble() * 1.45;
                double upBoost = 0.40 + rng.nextDouble() * 0.65;
                debris.setDeltaMovement(outDir.x * speed, Math.max(upBoost, outDir.y * speed + upBoost), outDir.z * speed);
                debris.setHurtsEntities(4.0f, 20);
                spawnedEntities++;
            } else {
                // Tear out additional surrounding blocks cleanly with zero item drops
                sl.setBlock(targetPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }

            if (!playedBreakSound && (this.tickCount % 8 == 0)) {
                playedBreakSound = true;
                sl.playSound(null, targetPos, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.HOSTILE, 0.85f, 0.7f + rng.nextFloat() * 0.3f);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Radius & Cinematic Transition Evaluation
    // -------------------------------------------------------------------------
    public float getElapsedSeconds(float partialTick) {
        return (getAgeTicks() + partialTick) / 20.0f;
    }

    /**
     * Base shadow radius BEFORE cinematic transition collapse scaling.
     */
    public float getBaseShadowRadius(float partialTick) {
        int transDir = getTransitionDir();
        if (transDir != SingularityTransitionTimeline.DIR_NONE) {
            float frozen = getFrozenRadius();
            if (frozen > 0.0f) return frozen;
        }
        if (isWhiteHole()) {
            // White hole slowly shrinks as it expels matter until it vanishes
            float progress = Mth.clamp((getWhiteEmitTicks() + partialTick) / (float) DEFAULT_WHITE_EMIT_TICKS, 0.0f, 1.0f);
            float shrinkCurve = 1.0f - (progress * progress * 0.75f + progress * 0.25f);
            return Math.max(0.05f, getWhitePeakRadius() * shrinkCurve);
        }
        float t = getElapsedSeconds(partialTick);
        float r = getStartRadius() + getGrowthLinear() * t + getGrowthQuadratic() * t * t;
        return Math.max(0.05f, r);
    }

    /**
     * Evaluates the current shader morph/collapse/shockwave/flash sample for this entity.
     */
    public SingularityTransitionTimeline.Sample sampleTransition(float partialTick, float timeSeconds) {
        int dir = getTransitionDir();
        if (dir == SingularityTransitionTimeline.DIR_NONE) {
            return new SingularityTransitionTimeline.Sample(isWhiteHole() ? 1.0f : 0.0f, 1.0f, 0.0f, 0.0f);
        }
        float u = Mth.clamp((getTransitionTicks() + partialTick) / Math.max(1.0f, (float) getTransitionDuration()), 0.0f, 1.0f);
        return SingularityTransitionTimeline.evaluate(dir, u, timeSeconds);
    }

    /**
     * Current visual shadow radius in blocks (including cinematic collapse/rebound scale).
     */
    public float getCurrentShadowRadius(float partialTick) {
        float baseR = getBaseShadowRadius(partialTick);
        int dir = getTransitionDir();
        if (dir == SingularityTransitionTimeline.DIR_NONE) {
            return baseR;
        }
        float u = Mth.clamp((getTransitionTicks() + partialTick) / Math.max(1.0f, (float) getTransitionDuration()), 0.0f, 1.0f);
        float scale = SingularityTransitionTimeline.evaluate(dir, u, (getTransitionTicks() + partialTick) / 20.0f).collapseScale();
        return Math.max(0.04f, baseR * scale);
    }

    public float getSchwarzschildRadius(float partialTick) {
        return getCurrentShadowRadius(partialTick) / B_CRIT;
    }

    public Vector3f computeDiskNormal(Vector3f dest) {
        Quaternionf q = new Quaternionf()
                .rotateX((float) Math.toRadians(getDiskTiltX()))
                .rotateZ((float) Math.toRadians(getDiskTiltZ()));
        return dest.set(0.0f, 1.0f, 0.0f).rotate(q).normalize();
    }

    public Quaternionf computeDiskOrientation(Quaternionf dest) {
        return dest.identity()
                .rotateX((float) Math.toRadians(getDiskTiltX()))
                .rotateZ((float) Math.toRadians(getDiskTiltZ()));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0 * 512.0;
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean fireImmune() { return true; }

    // -------------------------------------------------------------------------
    // Getters & Setters
    // -------------------------------------------------------------------------
    public float getStartRadius() { return this.entityData.get(START_RADIUS); }
    public void setStartRadius(float v) { this.entityData.set(START_RADIUS, Math.max(0.05f, v)); }

    public float getGrowthLinear() { return this.entityData.get(GROWTH_LINEAR); }
    public void setGrowthLinear(float v) { this.entityData.set(GROWTH_LINEAR, Math.max(0.0f, v)); }

    public float getGrowthQuadratic() { return this.entityData.get(GROWTH_QUADRATIC); }
    public void setGrowthQuadratic(float v) { this.entityData.set(GROWTH_QUADRATIC, Math.max(0.0f, v)); }

    public int getMaxLifetimeTicks() { return this.entityData.get(MAX_LIFETIME_TICKS); }
    public void setMaxLifetimeTicks(int ticks) { this.entityData.set(MAX_LIFETIME_TICKS, ticks); }

    public int getAgeTicks() { return this.entityData.get(AGE_TICKS); }
    public void setAgeTicks(int ticks) { this.entityData.set(AGE_TICKS, Math.max(0, ticks)); }

    public boolean isFullLensing() { return this.entityData.get(FULL_LENSING); }
    public void setFullLensing(boolean full) { this.entityData.set(FULL_LENSING, full); }

    public float getLocalDistortRadius() { return this.entityData.get(LOCAL_DISTORT_RADIUS); }
    public void setLocalDistortRadius(float rs) { this.entityData.set(LOCAL_DISTORT_RADIUS, Math.max(4.0f, rs)); }

    public float getDiskOuterRs() { return this.entityData.get(DISK_OUTER_RS); }
    public void setDiskOuterRs(float rs) { this.entityData.set(DISK_OUTER_RS, Math.max(4.0f, rs)); }

    public int getRingColor() { return this.entityData.get(RING_COLOR); }
    public void setRingColor(int rgb) { this.entityData.set(RING_COLOR, rgb & 0xFFFFFF); }

    public int getInnerColor() { return this.entityData.get(INNER_COLOR); }
    public void setInnerColor(int rgb) { this.entityData.set(INNER_COLOR, rgb & 0xFFFFFF); }

    public int getOuterColor() { return this.entityData.get(OUTER_COLOR); }
    public void setOuterColor(int rgb) { this.entityData.set(OUTER_COLOR, rgb & 0xFFFFFF); }

    public void setColors(int ringRgb, int innerRgb, int outerRgb) {
        setRingColor(ringRgb);
        setInnerColor(innerRgb);
        setOuterColor(outerRgb);
    }

    public float getDiskTiltX() { return this.entityData.get(DISK_TILT_X); }
    public void setDiskTiltX(float deg) { this.entityData.set(DISK_TILT_X, deg); }

    public float getDiskTiltZ() { return this.entityData.get(DISK_TILT_Z); }
    public void setDiskTiltZ(float deg) { this.entityData.set(DISK_TILT_Z, deg); }

    public boolean isEndHold() { return this.entityData.get(END_HOLD); }
    public void setEndHold(boolean hold) { this.entityData.set(END_HOLD, hold); }

    public boolean isWhiteHole() { return this.entityData.get(IS_WHITE_HOLE); }
    public int getTransitionDir() { return this.entityData.get(TRANSITION_DIR); }
    public int getTransitionTicks() { return this.entityData.get(TRANSITION_TICKS); }
    public int getTransitionDuration() { return this.entityData.get(TRANSITION_DURATION); }
    public float getFrozenRadius() { return this.entityData.get(FROZEN_RADIUS); }
    public float getWhitePeakRadius() { return this.entityData.get(WHITE_PEAK_RADIUS); }
    public int getWhiteEmitTicks() { return this.entityData.get(WHITE_EMIT_TICKS); }
    public boolean isBlockDestructionEnabled() { return this.entityData.get(BLOCK_DESTRUCTION); }
    public void setBlockDestructionEnabled(boolean enabled) { this.entityData.set(BLOCK_DESTRUCTION, enabled); }

    // -------------------------------------------------------------------------
    // NBT Persistence
    // -------------------------------------------------------------------------
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("StartRadius")) setStartRadius(tag.getFloat("StartRadius"));
        if (tag.contains("GrowthLinear")) setGrowthLinear(tag.getFloat("GrowthLinear"));
        if (tag.contains("GrowthQuadratic")) setGrowthQuadratic(tag.getFloat("GrowthQuadratic"));
        if (tag.contains("MaxLifetimeTicks")) setMaxLifetimeTicks(tag.getInt("MaxLifetimeTicks"));
        if (tag.contains("AgeTicks")) setAgeTicks(tag.getInt("AgeTicks"));
        if (tag.contains("FullLensing")) setFullLensing(tag.getBoolean("FullLensing"));
        if (tag.contains("LocalDistortRadius")) setLocalDistortRadius(tag.getFloat("LocalDistortRadius"));
        if (tag.contains("DiskOuterRs")) setDiskOuterRs(tag.getFloat("DiskOuterRs"));
        if (tag.contains("RingColor")) setRingColor(tag.getInt("RingColor"));
        if (tag.contains("InnerColor")) setInnerColor(tag.getInt("InnerColor"));
        if (tag.contains("OuterColor")) setOuterColor(tag.getInt("OuterColor"));
        if (tag.contains("DiskTiltX")) setDiskTiltX(tag.getFloat("DiskTiltX"));
        if (tag.contains("DiskTiltZ")) setDiskTiltZ(tag.getFloat("DiskTiltZ"));
        if (tag.contains("EndHold")) setEndHold(tag.getBoolean("EndHold"));
        if (tag.contains("IsWhiteHole")) this.entityData.set(IS_WHITE_HOLE, tag.getBoolean("IsWhiteHole"));
        if (tag.contains("TransitionDir")) this.entityData.set(TRANSITION_DIR, tag.getInt("TransitionDir"));
        if (tag.contains("TransitionTicks")) this.entityData.set(TRANSITION_TICKS, tag.getInt("TransitionTicks"));
        if (tag.contains("TransitionDuration")) this.entityData.set(TRANSITION_DURATION, tag.getInt("TransitionDuration"));
        if (tag.contains("FrozenRadius")) this.entityData.set(FROZEN_RADIUS, tag.getFloat("FrozenRadius"));
        if (tag.contains("WhitePeakRadius")) this.entityData.set(WHITE_PEAK_RADIUS, tag.getFloat("WhitePeakRadius"));
        if (tag.contains("WhiteEmitTicks")) this.entityData.set(WHITE_EMIT_TICKS, tag.getInt("WhiteEmitTicks"));
        if (tag.contains("BlockDestruction")) setBlockDestructionEnabled(tag.getBoolean("BlockDestruction"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("StartRadius", getStartRadius());
        tag.putFloat("GrowthLinear", getGrowthLinear());
        tag.putFloat("GrowthQuadratic", getGrowthQuadratic());
        tag.putInt("MaxLifetimeTicks", getMaxLifetimeTicks());
        tag.putInt("AgeTicks", getAgeTicks());
        tag.putBoolean("FullLensing", isFullLensing());
        tag.putFloat("LocalDistortRadius", getLocalDistortRadius());
        tag.putFloat("DiskOuterRs", getDiskOuterRs());
        tag.putInt("RingColor", getRingColor());
        tag.putInt("InnerColor", getInnerColor());
        tag.putInt("OuterColor", getOuterColor());
        tag.putFloat("DiskTiltX", getDiskTiltX());
        tag.putFloat("DiskTiltZ", getDiskTiltZ());
        tag.putBoolean("EndHold", isEndHold());
        tag.putBoolean("IsWhiteHole", isWhiteHole());
        tag.putInt("TransitionDir", getTransitionDir());
        tag.putInt("TransitionTicks", getTransitionTicks());
        tag.putInt("TransitionDuration", getTransitionDuration());
        tag.putFloat("FrozenRadius", getFrozenRadius());
        tag.putFloat("WhitePeakRadius", getWhitePeakRadius());
        tag.putInt("WhiteEmitTicks", getWhiteEmitTicks());
        tag.putBoolean("BlockDestruction", isBlockDestructionEnabled());
    }
}
