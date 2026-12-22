package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Ground-erupting ice-block cliff wave forming one arm of Frost Giant's star patterns.
 * <p>
 * Starts narrow near the planet impact center and expands outward in a cone/wedge shape
 * up to 10–15 blocks wide as jagged ice-block pillars burst upward out of the ground
 * like a rising mini ice cliff, then shatters/vanishes right at max reach.
 */
public class PlanetaryIceWaveEntity extends Entity {

    /** Telegraph ticks before the ice cliff starts erupting out of the ground. */
    public static final int TELEGRAPH_TICKS = 12;
    /** Active eruption travel ticks outward from center to MAX_RANGE. */
    public static final int ERUPT_TICKS = 20;
    /** Total entity lifetime. */
    public static final int TOTAL_LIFETIME = TELEGRAPH_TICKS + ERUPT_TICKS;
    /** Max reach in blocks from impact center. */
    public static final float MAX_RANGE = 30.0f;

    private static final EntityDataAccessor<Float> DATA_YAW_RAD =
            SynchedEntityData.defineId(PlanetaryIceWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_MAX_WIDTH =
            SynchedEntityData.defineId(PlanetaryIceWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(PlanetaryIceWaveEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID ownerUuid;
    private final Set<UUID> hitEntities = new HashSet<>();
    private boolean clientSpawnedAoE = false;

    public PlanetaryIceWaveEntity(EntityType<? extends PlanetaryIceWaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public PlanetaryIceWaveEntity(Level level, double x, double groundY, double z,
                                  float yawRad, float maxWidth, @Nullable UUID ownerUuid) {
        this(ModEntities.PLANETARY_ICE_WAVE.get(), level);
        this.setPos(x, groundY, z);
        this.entityData.set(DATA_YAW_RAD, yawRad);
        this.entityData.set(DATA_MAX_WIDTH, Mth.clamp(maxWidth, 10.0f, 15.0f));
        this.entityData.set(DATA_SEED, level.random.nextInt());
        this.ownerUuid = ownerUuid;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_YAW_RAD, 0.0f);
        builder.define(DATA_MAX_WIDTH, 13.0f);
        builder.define(DATA_SEED, 42);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(MAX_RANGE + 8.0, 14.0, MAX_RANGE + 8.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 240.0 * 240.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (!this.clientSpawnedAoE) {
                this.clientSpawnedAoE = true;
                // Wedge AoE indicator on the ground showing exact cone path before ice cliffs erupt
                float halfAngle = (float) Math.atan2(this.getMaxWidth() * 0.5, MAX_RANGE);
                AoEIndicatorClientState.addArcIndicator(
                        null,
                        BlockPos.containing(this.getX(), this.getY(), this.getZ()),
                        MAX_RANGE,
                        this.getYawRad() - halfAngle,
                        halfAngle * 2.0f,
                        TELEGRAPH_TICKS + 8,
                        0x884FC3F7);
            }
            return;
        }

        if (this.tickCount >= TOTAL_LIFETIME) {
            this.discard();
            return;
        }

        if (this.tickCount < TELEGRAPH_TICKS) {
            return;
        }

        // Expanding ground-erupting ice cliff wavefront
        float eruptProgress = (float) (this.tickCount - TELEGRAPH_TICKS) / (float) ERUPT_TICKS;
        float frontDist = 2.5f + eruptProgress * (MAX_RANGE - 2.5f);
        float yaw = this.getYawRad();
        double dirX = Math.cos(yaw);
        double dirZ = Math.sin(yaw);

        AABB search = new AABB(
                this.getX() - MAX_RANGE, this.getY() - 2.0, this.getZ() - MAX_RANGE,
                this.getX() + MAX_RANGE, this.getY() + 10.0, this.getZ() + MAX_RANGE);

        List<LivingEntity> candidates = this.level().getEntitiesOfClass(LivingEntity.class, search, e ->
                e.isAlive() && !e.isSpectator()
                        && !(e instanceof Player p && p.isCreative())
                        && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID()))
                        && !this.hitEntities.contains(e.getUUID()));

        for (LivingEntity target : candidates) {
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            double along = dx * dirX + dz * dirZ;
            // Active erupting cliff band: roughly 6 blocks deep behind the leading shockwave edge
            if (along < Math.max(1.5, frontDist - 6.5) || along > frontDist + 1.5) {
                continue;
            }
            // Cone width grows linearly with distance from impact: small near center -> 10-15b wide far out
            double frac = Mth.clamp(along / MAX_RANGE, 0.0, 1.0);
            double halfWidthAtDist = 1.2 + frac * (this.getMaxWidth() * 0.5 - 1.2);
            double cliffHeightAtDist = 2.2 + frac * 6.5;

            double perp = Math.abs(-dx * dirZ + dz * dirX);
            double dy = target.getY() - this.getY();
            if (perp <= halfWidthAtDist && dy >= -1.5 && dy <= cliffHeightAtDist) {
                this.hitEntities.add(target.getUUID());
                target.hurt(this.damageSources().freeze(), 10.0f);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 90, target.getTicksFrozen() + 110));
            }
        }
    }

    public float getYawRad() { return this.entityData.get(DATA_YAW_RAD); }
    public float getMaxWidth() { return this.entityData.get(DATA_MAX_WIDTH); }
    public int getVisualSeed() { return this.entityData.get(DATA_SEED); }

    /** Returns < 0 during telegraph, then 0..1 during outward cliff eruption. */
    public float getEruptProgress(float partialTick) {
        float age = this.tickCount + partialTick;
        if (age < TELEGRAPH_TICKS) {
            return -1.0f;
        }
        return Mth.clamp((age - TELEGRAPH_TICKS) / (float) ERUPT_TICKS, 0.0f, 1.0f);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_YAW_RAD, tag.getFloat("YawRad"));
        this.entityData.set(DATA_MAX_WIDTH, tag.getFloat("MaxWidth"));
        this.entityData.set(DATA_SEED, tag.getInt("Seed"));
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("YawRad", this.getYawRad());
        tag.putFloat("MaxWidth", this.getMaxWidth());
        tag.putInt("Seed", this.getVisualSeed());
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }
}
