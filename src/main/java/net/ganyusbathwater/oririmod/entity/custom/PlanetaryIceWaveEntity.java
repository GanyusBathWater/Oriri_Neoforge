package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState;
import net.ganyusbathwater.oririmod.damage.ModDamageTypes;
import net.minecraft.world.level.levelgen.Heightmap;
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

    /** Telegraph ticks before the ice cliff starts erupting out of the ground (1.6s clear warning). */
    public static final int TELEGRAPH_TICKS = 32;
    /** Active eruption travel ticks outward from center to MAX_RANGE. */
    public static final int ERUPT_TICKS = 30;
    /** Total entity lifetime. */
    public static final int TOTAL_LIFETIME = TELEGRAPH_TICKS + ERUPT_TICKS;
    /** Max reach in blocks from impact center (tripled radius!). */
    public static final float MAX_RANGE = 90.0f;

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
        this.entityData.set(DATA_MAX_WIDTH, Mth.clamp(maxWidth, 14.0f, 38.0f));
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
        return distance < 340.0 * 340.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (!this.clientSpawnedAoE) {
                this.clientSpawnedAoE = true;
                // Wedge AoE indicator on the ground showing exact cone path for the full telegraph duration!
                float halfAngle = (float) Math.atan2(this.getMaxWidth() * 0.5, MAX_RANGE);
                AoEIndicatorClientState.addArcIndicator(
                        this.getUUID(),
                        BlockPos.containing(this.getX(), this.getY(), this.getZ()),
                        MAX_RANGE,
                        this.getYawRad() - halfAngle,
                        halfAngle * 2.0f,
                        TELEGRAPH_TICKS + 12,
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
                this.getX() - MAX_RANGE - 3.0, this.getY() - 24.0, this.getZ() - MAX_RANGE - 3.0,
                this.getX() + MAX_RANGE + 3.0, this.getY() + 28.0, this.getZ() + MAX_RANGE + 3.0);

        List<LivingEntity> candidates = this.level().getEntitiesOfClass(LivingEntity.class, search, e ->
                e.isAlive() && !e.isSpectator()
                        && !(e instanceof Player p && p.isCreative())
                        && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID()))
                        && !this.hitEntities.contains(e.getUUID()));

        for (LivingEntity target : candidates) {
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            double along = dx * dirX + dz * dirZ;
            // Active erupting cliff band matching the full rendered ice-block ridge
            if (along < Math.max(0.5, frontDist - 15.0) || along > frontDist + 3.0) {
                continue;
            }
            // Cone width matches the visual cliff columns + target bounding-box half-width
            double frac = Mth.clamp(along / MAX_RANGE, 0.0, 1.0);
            double halfWidthAtDist = 1.2 + frac * (this.getMaxWidth() * 0.5 - 1.2)
                    + 1.05 + (target.getBbWidth() * 0.5);
            double cliffHeightAtDist = 2.6 + frac * 6.5 + 2.5;

            double perp = Math.abs(-dx * dirZ + dz * dirX);
            // Match terrain-draped AoE indicator across hills/valleys over the 90-block range
            double localGroundY = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Mth.floor(target.getX()), Mth.floor(target.getZ()));
            double dyFromLocal = target.getY() - localGroundY;
            double dyFromOrigin = target.getY() - this.getY();
            boolean verticalMatch = (dyFromLocal >= -4.5 && dyFromLocal <= cliffHeightAtDist)
                    || (dyFromOrigin >= -5.5 && dyFromOrigin <= cliffHeightAtDist);

            if (perp <= halfWidthAtDist && verticalMatch) {
                if (target.invulnerableTime <= 14) {
                    target.invulnerableTime = 0;
                }
                if (target.hurt(ModDamageTypes.getSingularityDamage(this.level(), this), 14.0f)) {
                    this.hitEntities.add(target.getUUID());
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2));
                    target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 90, target.getTicksFrozen() + 110));
                }
            }
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (this.level().isClientSide) {
            AoEIndicatorClientState.removeIndicator(this.getUUID());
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
