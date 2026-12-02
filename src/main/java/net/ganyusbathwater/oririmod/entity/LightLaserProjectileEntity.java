package net.ganyusbathwater.oririmod.entity;

import net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.CataclysmChunkTicketHelper;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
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
 * Blistering-velocity (12.2 blocks/tick = 244 blocks/sec) Judgment Lance projectile fired in
 * 2,000-bolt random barrages during Paleborn Retribution.
 *
 * <ul>
 *   <li>Intercepts water/lava surfaces via {@link ClipContext.Fluid#ANY} to detonate in a harmless
 *       steam/splash burst on rivers and lakes without ever carving ugly frozen air pockets in water!</li>
 *   <li>Protected against shoreline water breaches via an 8-neighbor fluid check per carved column.</li>
 *   <li>Updates each {@link EntityDataAccessor} independently in {@code onSyncedDataUpdated} so
 *       setting {@code DIR_X} never clobbers {@code DIR_Y} or {@code DIR_Z} on the server!</li>
 * </ul>
 */
public class LightLaserProjectileEntity extends Entity {

    public static final float DEFAULT_SPEED = 15.0f; // 300 blocks/sec — slightly faster orbital laser velocity!
    public static final int   MAX_LIFETIME  = 48;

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
    private float damage = 15.0f;
    private boolean showShockwave = false;
    private boolean clientImpacted = false;
    private long spawnGameTime = -1L;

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
        // CRITICAL: Read ONLY the specific key that changed! Reading DIR_Z while DIR_X is being set
        // on the server would overwrite cachedDirZ with default 0.0f and create straight East-West trenches!
        if (DIR_X.equals(key)) {
            this.cachedDirX = this.entityData.get(DIR_X);
        } else if (DIR_Y.equals(key)) {
            this.cachedDirY = this.entityData.get(DIR_Y);
        } else if (DIR_Z.equals(key)) {
            this.cachedDirZ = this.entityData.get(DIR_Z);
        } else if (BOLT_SPEED.equals(key)) {
            this.cachedSpeed = this.entityData.get(BOLT_SPEED);
        }
    }

    public void configure(Vec3 direction, float speed, float damage, int ownerId, boolean showShockwave) {
        Vec3 n = direction.lengthSqr() > 1e-6 ? direction.normalize() : new Vec3(0, -1, 0);
        final float nx = (float) n.x;
        final float ny = (float) n.y;
        final float nz = (float) n.z;

        this.damage = damage;
        this.ownerId = ownerId;
        this.showShockwave = showShockwave;
        if (!this.level().isClientSide) {
            this.spawnGameTime = this.level().getGameTime();
        }

        this.entityData.set(DIR_X, nx);
        this.entityData.set(DIR_Y, ny);
        this.entityData.set(DIR_Z, nz);
        this.entityData.set(BOLT_SPEED, speed);

        this.cachedDirX = nx;
        this.cachedDirY = ny;
        this.cachedDirZ = nz;
        this.cachedSpeed = speed;
    }

    public float getDirX() { return cachedDirX; }
    public float getDirY() { return cachedDirY; }
    public float getDirZ() { return cachedDirZ; }
    public boolean hasClientImpacted() { return clientImpacted; }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    public void tick() {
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
                        oldPos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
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

        ServerLevel sl = (ServerLevel) this.level();
        long now = sl.getGameTime();
        if (this.spawnGameTime < 0L) {
            this.spawnGameTime = now;
        } else if (now - this.spawnGameTime > MAX_LIFETIME + 25L) {
            this.discard();
            return;
        }

        if (this.tickCount > MAX_LIFETIME || nextPos.y < sl.getMinBuildHeight() - 8) {
            this.discard();
            return;
        }

        // Ensure chunks along this 12.2-block high-speed segment are loaded & ENTITY_TICKING
        int midX = Mth.floor((oldPos.x + nextPos.x) * 0.5);
        int midZ = Mth.floor((oldPos.z + nextPos.z) * 0.5);
        int endX = Mth.floor(nextPos.x);
        int endZ = Mth.floor(nextPos.z);
        CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, midX, midZ);
        CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, endX, endZ);
        sl.getChunk(midX >> 4, midZ >> 4);
        sl.getChunk(endX >> 4, endZ >> 4);

        // Raycast WITH Fluid.ANY so rivers/lakes intercept the beam cleanly at the water surface!
        BlockHitResult blockHit = sl.clip(new ClipContext(
                oldPos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = blockHit.getBlockPos();
            boolean hitFluid = !sl.getFluidState(hitPos).isEmpty()
                    || !sl.getFluidState(hitPos.above()).isEmpty();
            onImpact(sl, blockHit.getLocation(), hitPos, hitFluid);
            this.discard();
            return;
        }

        AABB sweep = new AABB(oldPos, nextPos).inflate(1.0);
        List<LivingEntity> directHits = sl.getEntitiesOfClass(LivingEntity.class, sweep,
                e -> e.isAlive() && e.getId() != ownerId);
        if (!directHits.isEmpty()) {
            LivingEntity hit = directHits.get(0);
            BlockPos hp = hit.blockPosition();
            boolean inFluid = !sl.getFluidState(hp).isEmpty();
            onImpact(sl, hit.position(), hp, inFluid);
            this.discard();
            return;
        }

        this.setPos(nextPos.x, nextPos.y, nextPos.z);
    }

    private void onImpact(ServerLevel sl, Vec3 hitVec, BlockPos hitBlock, boolean hitFluid) {
        Entity owner = ownerId >= 0 ? sl.getEntity(ownerId) : null;
        DamageSource src = owner != null
                ? sl.damageSources().indirectMagic(this, owner)
                : sl.damageSources().magic();

        double rSq = 4.5 * 4.5;
        AABB splashBox = new AABB(hitVec.x - 4.6, hitVec.y - 3.0, hitVec.z - 4.6,
                hitVec.x + 4.6, hitVec.y + 4.0, hitVec.z + 4.6);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, splashBox,
                e -> e.isAlive() && e.getId() != ownerId)) {
            if (target.position().distanceToSqr(hitVec) <= rSq) {
                target.hurt(src, this.damage);
                if (!hitFluid) {
                    target.igniteForSeconds(3);
                }
                double dx = target.getX() - hitVec.x;
                double dz = target.getZ() - hitVec.z;
                target.knockback(0.7, -dx, -dz);
            }
        }

        if (hitFluid) {
            // Water/River surface impact: steam & splash explosion WITHOUT carving blocks or breaking water!
            sl.sendParticles(ParticleTypes.EXPLOSION, hitVec.x, hitVec.y + 0.35, hitVec.z, 1, 0.25, 0.15, 0.25, 0.0);
            sl.sendParticles(ParticleTypes.CLOUD, hitVec.x, hitVec.y + 0.45, hitVec.z, 8, 0.8, 0.35, 0.8, 0.06);
            sl.sendParticles(ParticleTypes.SPLASH, hitVec.x, hitVec.y + 0.25, hitVec.z, 14, 0.9, 0.2, 0.9, 0.18);
            if ((this.getId() & 3) == 0) {
                sl.playSound(null, hitVec.x, hitVec.y, hitVec.z,
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.1f, 0.9f + sl.random.nextFloat() * 0.3f);
            }
            return;
        }

        sl.sendParticles(ParticleTypes.EXPLOSION, hitVec.x, hitVec.y + 0.5, hitVec.z, 2, 0.55, 0.30, 0.55, 0.0);
        sl.sendParticles(ParticleTypes.FLAME, hitVec.x, hitVec.y + 0.35, hitVec.z, 7, 0.75, 0.35, 0.75, 0.16);
        if ((this.getId() & 1) == 0) {
            sl.sendParticles(ParticleTypes.LAVA, hitVec.x, hitVec.y + 0.4, hitVec.z, 3, 0.45, 0.25, 0.45, 0.0);
        }

        if (showShockwave) {
            NetworkHandler.sendElementalCircle(sl, hitVec.add(0, 0.12, 0), new Vec3(0, 1, 0),
                    ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                    3.8f, 11, 4);
        }

        int mod = Math.floorMod(this.getId(), 4);
        if (mod == 0) {
            sl.playSound(null, hitVec.x, hitVec.y, hitVec.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.45f, 1.15f + sl.random.nextFloat() * 0.35f);
        } else if (mod == 2) {
            sl.playSound(null, hitVec.x, hitVec.y, hitVec.z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.80f, 1.70f + sl.random.nextFloat() * 0.25f);
        }

        if (ForcefieldEmitterBlockEntity.canDestroyBlocksInArea(sl, hitBlock, 4.0)) {
            carveOrganicBlastCrater(sl, hitBlock);
        }
    }

    /**
     * Carves an organic, irregular blast pit while strictly skipping any column that contains or
     * borders water/lava so riverbank hits NEVER breach rivers or create frozen water walls!
     */
    private static void carveOrganicBlastCrater(ServerLevel sl, BlockPos center) {
        final int flags = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_KNOWN_SHAPE;
        RandomSource rng = sl.random;
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos fluidCheck = new BlockPos.MutableBlockPos();

        float baseRadius = 2.45f + rng.nextFloat() * 1.10f;
        float maxCenterDepth = 2.0f + rng.nextFloat() * 1.15f;
        float phaseA = rng.nextFloat() * ((float) Math.PI * 2.0f);
        float phaseB = rng.nextFloat() * ((float) Math.PI * 2.0f);

        int gridBound = 4;
        for (int dx = -gridBound; dx <= gridBound; dx++) {
            for (int dz = -gridBound; dz <= gridBound; dz++) {
                double horizDist = Math.sqrt((double) (dx * dx + dz * dz));
                double theta = Math.atan2(dz, dx);

                double angularWave = 0.48 * Math.sin(3.0 * theta + phaseA)
                        + 0.34 * Math.cos(5.0 * theta + phaseB)
                        + (rng.nextDouble() - 0.5) * 0.38;
                double localR = Math.max(1.35, baseRadius + angularWave);

                if (horizDist > localR) {
                    continue;
                }

                int wx = center.getX() + dx;
                int wz = center.getZ() + dz;
                mpos.set(wx, center.getY(), wz);
                if (ForcefieldEmitterBlockEntity.isProtectionNearby(sl, mpos)) {
                    continue;
                }
                sl.getChunk(wx >> 4, wz >> 4);

                double norm = horizDist / localR;
                int colDepth = Math.max(0, (int) Math.round(maxCenterDepth * (1.0 - norm * norm) + (rng.nextDouble() - 0.35) * 0.65));
                int topY = center.getY() + (horizDist < localR * 0.75 ? 2 : 1);
                int botY = center.getY() - colDepth;

                // Riverbank & lake guard: if this column or any horizontal neighbor has fluid, leave intact!
                if (columnTouchesFluid(sl, fluidCheck, wx, wz, botY - 1, topY + 1)) {
                    continue;
                }

                int lowestCarved = Integer.MAX_VALUE;
                for (int y = topY; y >= botY; y--) {
                    mpos.set(wx, y, wz);
                    BlockState state = sl.getBlockState(mpos);
                    if (state.isAir() || !state.getFluidState().isEmpty()
                            || state.getDestroySpeed(sl, mpos) < 0
                            || state.getBlock().getExplosionResistance() >= 600f) {
                        continue;
                    }
                    sl.setBlock(mpos, Blocks.AIR.defaultBlockState(), flags);
                    if (y < lowestCarved) {
                        lowestCarved = y;
                    }
                }

                if (lowestCarved != Integer.MAX_VALUE && norm < 0.68 && rng.nextFloat() < 0.14f) {
                    mpos.set(wx, lowestCarved - 1, wz);
                    BlockState floor = sl.getBlockState(mpos);
                    if (!floor.isAir() && floor.getFluidState().isEmpty()
                            && floor.getDestroySpeed(sl, mpos) >= 0
                            && floor.getBlock().getExplosionResistance() < 600f) {
                        sl.setBlock(mpos, Blocks.MAGMA_BLOCK.defaultBlockState(), flags);
                    }
                }
            }
        }
    }

    private static boolean columnTouchesFluid(ServerLevel sl, BlockPos.MutableBlockPos pos,
                                              int wx, int wz, int minY, int maxY) {
        for (int y = minY; y <= maxY; y++) {
            pos.set(wx, y, wz);
            if (!sl.getFluidState(pos).isEmpty()) return true;
            pos.set(wx + 1, y, wz);
            if (!sl.getFluidState(pos).isEmpty()) return true;
            pos.set(wx - 1, y, wz);
            if (!sl.getFluidState(pos).isEmpty()) return true;
            pos.set(wx, y, wz + 1);
            if (!sl.getFluidState(pos).isEmpty()) return true;
            pos.set(wx, y, wz - 1);
            if (!sl.getFluidState(pos).isEmpty()) return true;
        }
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        final float nx = tag.getFloat("DirX");
        final float ny = tag.getFloat("DirY");
        final float nz = tag.getFloat("DirZ");
        final float sp = tag.contains("Speed") ? tag.getFloat("Speed") : DEFAULT_SPEED;
        this.entityData.set(DIR_X, nx);
        this.entityData.set(DIR_Y, ny);
        this.entityData.set(DIR_Z, nz);
        this.entityData.set(BOLT_SPEED, sp);
        this.cachedDirX = nx;
        this.cachedDirY = ny;
        this.cachedDirZ = nz;
        this.cachedSpeed = sp;
        this.damage = tag.getFloat("Damage");
        this.ownerId = tag.getInt("OwnerId");
        if (tag.contains("SpawnGameTime")) {
            this.spawnGameTime = tag.getLong("SpawnGameTime");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("DirX", cachedDirX);
        tag.putFloat("DirY", cachedDirY);
        tag.putFloat("DirZ", cachedDirZ);
        tag.putFloat("Speed", cachedSpeed);
        tag.putFloat("Damage", damage);
        tag.putInt("OwnerId", ownerId);
        if (this.spawnGameTime >= 0L) {
            tag.putLong("SpawnGameTime", this.spawnGameTime);
        }
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 520.0 * 520.0;
    }

    private static final class ClientFlashBridge {
        private static void triggerImpact(double x, double y, double z, int seed) {
            net.ganyusbathwater.oririmod.client.render.LightLaserProjectileRenderer.recordImpactFlash(x, y, z, seed);
        }
    }
}
