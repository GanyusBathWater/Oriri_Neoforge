package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.damage.ModDamageTypes;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * New Boss-Attack Singularity Black Hole Entity (completely separate from {@link BlackHoleEntity}).
 *
 * <p>Starts small (default 1/8 block shadow radius = {@code 0.125}) and grows quadratically over time:
 * {@code r(t) = startRadius + growthLinear * t + growthQuadratic * t^2}.
 * Pulls nearby living entities inward (range scales at 6x radius, escapable while small), deals
 * armor-ignoring contact damage in the accretion disk (~4/s) and heavier damage inside the shadow (~10/s),
 * and fully overtakes the client view &amp; GUI once its shadow engulfs the camera.</p>
 *
 * <p>Rendered entirely by the Iris/Vanilla-compatible ray-traced screen pass in
 * {@code SingularityEntityRendererPass} (entity renderer itself is {@code NoopRenderer}).</p>
 */
public class SingularityEntity extends Entity {

    /** Critical Schwarzschild shadow factor: b_crit / r_s = 3*sqrt(3)/2. */
    public static final float B_CRIT = 2.5980762f;

    public static final float DEFAULT_START_RADIUS = 0.125f;
    public static final float DEFAULT_GROWTH_LINEAR = 0.10f;
    public static final float DEFAULT_GROWTH_QUADRATIC = 0.28f;
    public static final int DEFAULT_MAX_LIFETIME_TICKS = 600; // Rapid quadratic expansion + blackout hold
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
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);

        if (this.level().isClientSide) {
            return;
        }

        int nextAge = getAgeTicks() + 1;
        this.entityData.set(AGE_TICKS, nextAge);

        int maxLife = getMaxLifetimeTicks();
        if (maxLife > 0 && nextAge >= maxLife) {
            this.discard();
            return;
        }

        float shadowR = getCurrentShadowRadius(0.0f);
        double pullRange = Math.min(180.0, Math.max(5.0, shadowR * 6.0));
        AABB queryBox = new AABB(
                this.getX() - pullRange, this.getY() - pullRange, this.getZ() - pullRange,
                this.getX() + pullRange, this.getY() + pullRange, this.getZ() + pullRange
        );

        List<Entity> targets = this.level().getEntities(this, queryBox,
                e -> e instanceof LivingEntity living && living.isAlive());

        if (targets.isEmpty()) {
            return;
        }

        Vec3 center = this.position();
        double rs = shadowR / B_CRIT;
        double diskOuterWorld = rs * getDiskOuterRs();
        Vector3f diskNormal = computeDiskNormal(new Vector3f());
        boolean doDamageTick = (nextAge % 10 == 0);
        DamageSource singularityDamage = doDamageTick ? ModDamageTypes.getSingularityDamage(this.level(), this) : null;

        for (Entity entity : targets) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living instanceof Player p && (p.isSpectator() || (p.isCreative() && p.getAbilities().flying))) {
                continue;
            }

            Vec3 targetCenter = living.getBoundingBox().getCenter();
            Vec3 toCenter = center.subtract(targetCenter);
            double dist = toCenter.length();
            if (dist > pullRange) continue;

            // --- 1. Gravitational Pull (scales with radius, escapable while small) ---
            if (dist > 0.15) {
                Vec3 dir = toCenter.scale(1.0 / dist);
                double falloff = Math.max(0.0, 1.0 - (dist / pullRange));
                double clampedDist = Math.max(dist, Math.max(0.8, shadowR * 0.45));
                double strength = (0.095 * shadowR * Math.pow(shadowR, 0.35)) / (clampedDist * clampedDist)
                        + 0.014 * falloff * Math.min(2.5, 0.45 + shadowR * 0.25);
                double maxAccel = Math.min(0.65, 0.055 + shadowR * 0.018);
                double accel = Math.min(strength, maxAccel) * (0.25 + 0.75 * falloff);

                living.setDeltaMovement(living.getDeltaMovement().add(dir.scale(accel)));
                living.hurtMarked = true;
                living.resetFallDistance();
            }

            // --- 2. Armor-Ignoring Contact Damage (Disk: ~4/s, Shadow: ~10/s) ---
            if (doDamageTick && singularityDamage != null) {
                if (living instanceof Player p && (p.isCreative() || p.isSpectator())) {
                    continue;
                }
                if (dist <= shadowR * 1.05) {
                    living.hurt(singularityDamage, 5.0f);
                } else if (dist <= diskOuterWorld) {
                    // Distance to the tilted accretion disk plane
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
     * Returns elapsed time in seconds, smoothly interpolated on the client via {@code partialTick}.
     */
    public float getElapsedSeconds(float partialTick) {
        return (getAgeTicks() + partialTick) / 20.0f;
    }

    /**
     * Current visual shadow radius in blocks: {@code r(t) = r0 + a*t + b*t^2}.
     */
    public float getCurrentShadowRadius(float partialTick) {
        float t = getElapsedSeconds(partialTick);
        float r = getStartRadius() + getGrowthLinear() * t + getGrowthQuadratic() * t * t;
        return Math.max(0.05f, r);
    }

    /**
     * Current Schwarzschild radius {@code r_s} in blocks ({@code shadowRadius / 2.598}).
     */
    public float getSchwarzschildRadius(float partialTick) {
        return getCurrentShadowRadius(partialTick) / B_CRIT;
    }

    /**
     * Computes the unit normal of the tilted accretion disk in world space.
     */
    public Vector3f computeDiskNormal(Vector3f dest) {
        Quaternionf q = new Quaternionf()
                .rotateX((float) Math.toRadians(getDiskTiltX()))
                .rotateZ((float) Math.toRadians(getDiskTiltZ()));
        return dest.set(0.0f, 1.0f, 0.0f).rotate(q).normalize();
    }

    /**
     * Computes the orientation quaternion of the black hole's local disk space in world space.
     */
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
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    // -------------------------------------------------------------------------
    // Getters & Setters for Boss Attacks / Configuration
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
    }
}
