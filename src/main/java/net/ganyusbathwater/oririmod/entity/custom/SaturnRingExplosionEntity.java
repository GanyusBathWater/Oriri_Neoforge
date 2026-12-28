package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState;
import net.ganyusbathwater.oririmod.damage.ModDamageTypes;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Individual staggered ring explosion spawned across the arena after {@link PlanetaryVariant#SATURN}
 * impacts the ground.
 * <p>
 * Each ring has its own random center, random radius (8..30 blocks), and variable fuse duration so
 * rings detonate asynchronously while matching their ground AoE donut indicators 1-to-1.
 */
public class SaturnRingExplosionEntity extends Entity {

    public static final int BLAST_VISUAL_TICKS = 22;

    private static final EntityDataAccessor<Float> DATA_INNER_RADIUS =
            SynchedEntityData.defineId(SaturnRingExplosionEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_OUTER_RADIUS =
            SynchedEntityData.defineId(SaturnRingExplosionEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FUSE_TICKS =
            SynchedEntityData.defineId(SaturnRingExplosionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DETONATED =
            SynchedEntityData.defineId(SaturnRingExplosionEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID ownerUuid;
    private int blastAge = 0;

    // Client-side tracking
    private boolean clientSpawnedAoE = false;
    private boolean clientClearedAoE = false;
    private int clientBlastStartTick = -1;

    public SaturnRingExplosionEntity(EntityType<? extends SaturnRingExplosionEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public SaturnRingExplosionEntity(Level level, double x, double groundY, double z,
                                     float innerRadius, float outerRadius, int fuseTicks,
                                     @Nullable UUID ownerUuid) {
        this(ModEntities.SATURN_RING_EXPLOSION.get(), level);
        BlockPos bp = BlockPos.containing(x, groundY, z);
        this.setPos(bp.getX() + 0.5, groundY, bp.getZ() + 0.5);
        this.entityData.set(DATA_INNER_RADIUS, innerRadius);
        this.entityData.set(DATA_OUTER_RADIUS, outerRadius);
        this.entityData.set(DATA_FUSE_TICKS, Math.max(12, fuseTicks));
        this.ownerUuid = ownerUuid;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_INNER_RADIUS, 8.0f);
        builder.define(DATA_OUTER_RADIUS, 12.0f);
        builder.define(DATA_FUSE_TICKS, 40);
        builder.define(DATA_DETONATED, false);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float pad = this.getOuterRadius() + 6.0f;
        return this.getBoundingBox().inflate(pad, 10.0, pad);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 280.0 * 280.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (!this.clientSpawnedAoE && !this.isDetonated()) {
                this.clientSpawnedAoE = true;
                AoEIndicatorClientState.addDonutIndicator(
                        this.getUUID(),
                        BlockPos.containing(this.getX(), this.getY(), this.getZ()),
                        this.getInnerRadius(),
                        this.getOuterRadius(),
                        this.getFuseTicks() + 10,
                        0x99FF6D00);
            }
            if (this.isDetonated() && !this.clientClearedAoE) {
                this.clientClearedAoE = true;
                this.clientBlastStartTick = this.tickCount;
                AoEIndicatorClientState.removeIndicator(this.getUUID());
            }
            return;
        }

        if (!this.isDetonated()) {
            if (this.tickCount >= this.getFuseTicks()) {
                detonate();
            }
        } else {
            this.blastAge++;
            if (this.blastAge >= BLAST_VISUAL_TICKS) {
                this.discard();
            }
        }
    }

    private void detonate() {
        this.entityData.set(DATA_DETONATED, true);
        this.blastAge = 0;

        if (!(this.level() instanceof ServerLevel sl)) return;

        float innerR = this.getInnerRadius();
        float outerR = this.getOuterRadius();
        float midR = (innerR + outerR) * 0.5f;
        double cx = this.getX();
        double cy = this.getY();
        double cz = this.getZ();

        sl.playSound(null, cx, cy, cz,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.2f, 0.78f + this.random.nextFloat() * 0.25f);

        // Ring explosion particles strictly inside [innerR..outerR] (capped count for high FPS with up to 30 rings!)
        int points = Mth.clamp((int) (midR * 1.4f), 14, 34);
        for (int i = 0; i < points; i++) {
            double angle = (2.0 * Math.PI * i) / points;
            double rad = (i % 2 == 0) ? (innerR + (outerR - innerR) * 0.25) : (outerR - (outerR - innerR) * 0.25);
            double px = cx + Math.cos(angle) * rad;
            double pz = cz + Math.sin(angle) * rad;
            sl.sendParticles(ParticleTypes.EXPLOSION, px, cy + 0.7, pz, 1, 0.35, 0.4, 0.35, 0.0);
            sl.sendParticles(ParticleTypes.FLAME, px, cy + 0.5, pz, 2, 0.4, 0.3, 0.4, 0.06);
        }

        // Exact donut band damage & knockback (moderate piercing damage, hitbox margin, fair i-frame handling)
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class,
                new AABB(cx - outerR - 3, cy - 6, cz - outerR - 3,
                         cx + outerR + 3, cy + 12, cz + outerR + 3));
        for (LivingEntity victim : victims) {
            if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double dx = victim.getX() - cx;
            double dz = victim.getZ() - cz;
            double horizDist = Math.sqrt(dx * dx + dz * dz);
            double halfW = victim.getBbWidth() * 0.5;
            if (horizDist + halfW >= innerR && horizDist - halfW <= outerR) {
                if (victim.invulnerableTime <= 14) {
                    victim.invulnerableTime = 0;
                }
                victim.hurt(ModDamageTypes.getSingularityDamage(sl, this), 8.0f);
                Vec3 push = new Vec3(dx, 0, dz);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize().scale(0.85);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(push.x, 0.42, push.z));
                    victim.hurtMarked = true;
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

    public float getInnerRadius() { return this.entityData.get(DATA_INNER_RADIUS); }
    public float getOuterRadius() { return this.entityData.get(DATA_OUTER_RADIUS); }
    public int getFuseTicks() { return this.entityData.get(DATA_FUSE_TICKS); }
    public boolean isDetonated() { return this.entityData.get(DATA_DETONATED); }

    /** Client-only: returns [0..1] progress through the detonation blast visual, or -1 if still arming. */
    public float getClientBlastProgress(float partialTick) {
        if (!this.isDetonated() || this.clientBlastStartTick < 0) return -1.0f;
        return Mth.clamp(((this.tickCount - this.clientBlastStartTick) + partialTick) / (float) BLAST_VISUAL_TICKS, 0.0f, 1.0f);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_INNER_RADIUS, tag.getFloat("InnerR"));
        this.entityData.set(DATA_OUTER_RADIUS, tag.getFloat("OuterR"));
        this.entityData.set(DATA_FUSE_TICKS, tag.getInt("Fuse"));
        this.entityData.set(DATA_DETONATED, tag.getBoolean("Detonated"));
        this.blastAge = tag.getInt("BlastAge");
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("InnerR", this.getInnerRadius());
        tag.putFloat("OuterR", this.getOuterRadius());
        tag.putInt("Fuse", this.getFuseTicks());
        tag.putBoolean("Detonated", this.isDetonated());
        tag.putInt("BlastAge", this.blastAge);
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }
}
