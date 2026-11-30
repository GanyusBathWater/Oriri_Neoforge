package net.ganyusbathwater.oririmod.entity;

import net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * High-velocity, menacing Judgment Lance projectile fired in 1,000-bolt barrages by the
 * 100 sky magic circles during Paleborn Retribution.
 *
 * <p>Combines sparse network sync, client dead-reckoning with zero-packet local impact geysers,
 * and surgical neighbor-cascade-free crater carving so 1,000 explosive impacts run at 20 TPS / 60+ FPS.</p>
 */
public class LightLaserProjectileEntity extends Entity {

    public static final float DEFAULT_SPEED = 3.45f;
    public static final int   MAX_LIFETIME  = 160;

    private static final EntityDataAccessor<Float> DIR_X =
            SynchedEntityData.defineId(LightLaserProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DIR_Y =
            SynchedEntityData.defineId(LightLaserProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DIR_Z =
            SynchedEntityData.defineId(LightLaserProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BOLT_SPEED =
            SynchedEntityData.defineId(LightLaserProjectileEntity.class, EntityDataSerializers.FLOAT);

    private float cachedDirX = 0f;
    private float cachedDirY = -1f;
    private float cachedDirZ = 0f;
    private float cachedSpeed = DEFAULT_SPEED;

    private int ownerId = -1;
    private float damage = 16.0f;
    private boolean showShockwave = false;
    private boolean clientImpacted = false;

    public LightLaserProjectileEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DIR_X, 0f);
        builder.define(DIR_Y, -1f);
        builder.define(DIR_Z, 0f);
        builder.define(BOLT_SPEED, DEFAULT_SPEED);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DIR_X.equals(key) || DIR_Y.equals(key) || DIR_Z.equals(key)) {
            this.cachedDirX = this.entityData.get(DIR_X);
            this.cachedDirY = this.entityData.get(DIR_Y);
            this.cachedDirZ = this.entityData.get(DIR_Z);
        } else if (BOLT_SPEED.equals(key)) {
            this.cachedSpeed = this.entityData.get(BOLT_SPEED);
        }
    }

    public void configure(Vec3 direction, float speed, float damage, int ownerId, boolean showShockwave) {
        Vec3 n = direction.lengthSqr() > 1e-6 ? direction.normalize() : new Vec3(0, -1, 0);
        this.cachedDirX = (float) n.x;
        this.cachedDirY = (float) n.y;
        this.cachedDirZ = (float) n.z;
        this.cachedSpeed = speed;
        this.damage = damage;
        this.ownerId = ownerId;
        this.showShockwave = showShockwave;

        this.entityData.set(DIR_X, this.cachedDirX);
        this.entityData.set(DIR_Y, this.cachedDirY);
        this.entityData.set(DIR_Z, this.cachedDirZ);
        this.entityData.set(BOLT_SPEED, this.cachedSpeed);
    }

    public float getDirX() { return cachedDirX; }
    public float getDirY() { return cachedDirY; }
    public float getDirZ() { return cachedDirZ; }
    public boolean hasClientImpacted() { return clientImpacted; }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        // Straight-line constant-velocity lance: trust local dead-reckoning for butter-smooth flight
    }

    @Override
    public void tick() {
        // NOTE: Level.tickNonPassenger ALREADY increments this.tickCount by 1 each tick!
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.firstTick = false;

        Vec3 oldPos = this.position();
        Vec3 step = new Vec3(cachedDirX * cachedSpeed, cachedDirY * cachedSpeed, cachedDirZ * cachedSpeed);
        Vec3 nextPos = oldPos.add(step);

        if (this.level().isClientSide) {
            if (!clientImpacted) {
                BlockHitResult clientHit = this.level().clip(new ClipContext(
                        oldPos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                if (clientHit.getType() == HitResult.Type.BLOCK) {
                    clientImpacted = true;
                    Vec3 loc = clientHit.getLocation();
                    this.setPos(loc.x, loc.y, loc.z);
                    ClientFlashBridge.triggerImpact(loc.x, loc.y, loc.z, this.getId());
                    return;
                }
                this.setPos(nextPos.x, nextPos.y, nextPos.z);
            }
            return;
        }

        if (this.tickCount > MAX_LIFETIME || nextPos.y < this.level().getMinBuildHeight() - 8) {
            this.discard();
            return;
        }

        // Raycast blocks along this tick's segment
        BlockHitResult blockHit = this.level().clip(new ClipContext(
                oldPos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            onImpact((ServerLevel) this.level(), blockHit.getLocation(), blockHit.getBlockPos());
            this.discard();
            return;
        }

        // Check direct entity hit along segment
        AABB sweep = new AABB(oldPos, nextPos).inflate(0.85);
        List<LivingEntity> directHits = this.level().getEntitiesOfClass(LivingEntity.class, sweep,
                e -> e.isAlive() && e.getId() != ownerId);
        if (!directHits.isEmpty()) {
            LivingEntity hit = directHits.get(0);
            onImpact((ServerLevel) this.level(), hit.position(), hit.blockPosition());
            this.discard();
            return;
        }

        this.setPos(nextPos.x, nextPos.y, nextPos.z);
    }

    private void onImpact(ServerLevel sl, Vec3 hitVec, BlockPos hitBlock) {
        Entity owner = ownerId >= 0 ? sl.getEntity(ownerId) : null;
        DamageSource src = owner != null
                ? sl.damageSources().indirectMagic(this, owner)
                : sl.damageSources().magic();

        // Splash damage, brief burn & knockback (radius 4.4)
        double rSq = 4.4 * 4.4;
        AABB splashBox = new AABB(hitVec.x - 4.6, hitVec.y - 3.0, hitVec.z - 4.6,
                hitVec.x + 4.6, hitVec.y + 4.0, hitVec.z + 4.6);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, splashBox,
                e -> e.isAlive() && e.getId() != ownerId)) {
            if (target.position().distanceToSqr(hitVec) <= rSq) {
                target.hurt(src, this.damage);
                target.igniteForSeconds(3);
                double dx = target.getX() - hitVec.x;
                double dz = target.getZ() - hitVec.z;
                target.knockback(0.65, -dx, -dz);
            }
        }

        // Fiery solar sparks on impact (batched geyser/ring visuals are rendered locally on the client!)
        sl.sendParticles(ParticleTypes.LAVA, hitVec.x, hitVec.y + 0.4, hitVec.z, 4, 0.5, 0.25, 0.5, 0.0);
        sl.sendParticles(ParticleTypes.FLAME, hitVec.x, hitVec.y + 0.35, hitVec.z, 8, 0.7, 0.35, 0.7, 0.14);

        if (showShockwave) {
            NetworkHandler.sendElementalCircle(sl, hitVec.add(0, 0.12, 0), new Vec3(0, 1, 0),
                    ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                    3.8f, 11, 4);
        }

        int mod = Math.floorMod(this.getId(), 3);
        if (mod == 0) {
            sl.playSound(null, hitVec.x, hitVec.y, hitVec.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.35f, 1.05f + sl.random.nextFloat() * 0.35f);
        } else if (mod == 1) {
            sl.playSound(null, hitVec.x, hitVec.y, hitVec.z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.85f, 1.65f + sl.random.nextFloat() * 0.25f);
        }

        // Surgical, cascade-free crater (respects mobGriefing, Protective Emitters, and dungeons!)
        if (ForcefieldEmitterBlockEntity.canDestroyBlocksInArea(sl, hitBlock, 3.6)) {
            carveScorchedCrater(sl, hitBlock);
        }
    }

    private static void carveScorchedCrater(ServerLevel sl, BlockPos center) {
        if (!sl.hasChunkAt(center)) return;
        final int flags = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_KNOWN_SHAPE;
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int r = 3;
        int lowestY = center.getY();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double distSq = dx * dx + dy * dy * 1.2 + dz * dz;
                    if (distSq > 8.6) continue;
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!sl.hasChunkAt(mpos) || ForcefieldEmitterBlockEntity.isProtectionNearby(sl, mpos)) continue;

                    BlockState state = sl.getBlockState(mpos);
                    if (state.isAir() || state.getDestroySpeed(sl, mpos) < 0
                            || state.getBlock().getExplosionResistance() >= 600f) {
                        continue;
                    }
                    sl.setBlock(mpos, Blocks.AIR.defaultBlockState(), flags);
                    if (dx == 0 && dz == 0 && mpos.getY() < lowestY) {
                        lowestY = mpos.getY();
                    }
                }
            }
        }
        // Scorched glowing magma flecks at the blast center
        if (sl.random.nextFloat() < 0.32f) {
            mpos.set(center.getX(), lowestY - 1, center.getZ());
            if (sl.hasChunkAt(mpos) && !ForcefieldEmitterBlockEntity.isProtectionNearby(sl, mpos)) {
                BlockState floor = sl.getBlockState(mpos);
                if (!floor.isAir() && floor.getDestroySpeed(sl, mpos) >= 0
                        && floor.getBlock().getExplosionResistance() < 600f) {
                    sl.setBlock(mpos, Blocks.MAGMA_BLOCK.defaultBlockState(), flags);
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.cachedDirX = tag.getFloat("DirX");
        this.cachedDirY = tag.getFloat("DirY");
        this.cachedDirZ = tag.getFloat("DirZ");
        if (tag.contains("Speed")) this.cachedSpeed = tag.getFloat("Speed");
        this.entityData.set(DIR_X, cachedDirX);
        this.entityData.set(DIR_Y, cachedDirY);
        this.entityData.set(DIR_Z, cachedDirZ);
        this.entityData.set(BOLT_SPEED, cachedSpeed);
        this.damage = tag.getFloat("Damage");
        this.ownerId = tag.getInt("OwnerId");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("DirX", cachedDirX);
        tag.putFloat("DirY", cachedDirY);
        tag.putFloat("DirZ", cachedDirZ);
        tag.putFloat("Speed", cachedSpeed);
        tag.putFloat("Damage", damage);
        tag.putInt("OwnerId", ownerId);
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 480.0 * 480.0;
    }

    private static final class ClientFlashBridge {
        private static void triggerImpact(double x, double y, double z, int seed) {
            net.ganyusbathwater.oririmod.client.render.LightLaserProjectileRenderer.recordImpactFlash(x, y, z, seed);
        }
    }
}
