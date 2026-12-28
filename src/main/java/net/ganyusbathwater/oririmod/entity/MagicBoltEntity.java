package net.ganyusbathwater.oririmod.entity;

import net.ganyusbathwater.oririmod.particle.ModParticles;
import net.ganyusbathwater.oririmod.util.MagicBoltAbility;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MagicBoltEntity extends ThrowableItemProjectile {
    private static final float BASE_DAMAGE = 6.0F;
    private static final EntityDataAccessor<Integer> ABILITY = SynchedEntityData.defineId(MagicBoltEntity.class,
            EntityDataSerializers.INT);
    private int spawnGraceTicks = 0;
    private Vec3 sonicInitialTraceStart = null;

    private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(MagicBoltEntity.class,
            EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LOCKED_YAW = SynchedEntityData.defineId(MagicBoltEntity.class,
            EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LOCKED_PITCH = SynchedEntityData.defineId(MagicBoltEntity.class,
            EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> EXPLODES_ON_HIT = SynchedEntityData.defineId(MagicBoltEntity.class,
            EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> UPGRADE_LEVEL = SynchedEntityData.defineId(MagicBoltEntity.class,
            EntityDataSerializers.INT);

    public MagicBoltEntity(EntityType<? extends MagicBoltEntity> type, Level level) {
        super(type, level);
    }

    public Vec3 computeSpawnMuzzle(LivingEntity shooter, double dist) {
        Vec3 start = shooter.getEyePosition();
        Vec3 dir = shooter.getViewVector(1.0F).normalize();
        Vec3 end = start.add(dir.scale(dist));

        BlockHitResult bhr = level().clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));

        Vec3 hit = (bhr.getType() == HitResult.Type.MISS)
                ? end
                : bhr.getLocation().add(dir.scale(-0.05D));
        return hit;
    }

    private void setVelocityAndRotation(Vec3 dir, float speed) {
        Vec3 v = dir.normalize().scale(speed);
        setDeltaMovement(v);

        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        float yaw = (float) (Mth.atan2(v.x, v.z) * (180F / Math.PI));
        float pitch = (float) (Mth.atan2(v.y, h) * (180F / Math.PI));
        setYRot(yaw);
        setXRot(pitch);
        this.yRotO = yaw;
        this.xRotO = pitch;
    }

    public MagicBoltEntity(Level level, LivingEntity owner) {
        super(ModEntities.MAGIC_BOLT.get(), owner, level);
        Vec3 muzzle = computeSpawnMuzzle(owner, 1.2D);
        setPos(muzzle.x, muzzle.y, muzzle.z);
        this.spawnGraceTicks = 2;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ABILITY, MagicBoltAbility.NORMAL.ordinal());
        builder.define(SPEED, 0.0F);
        builder.define(LOCKED_YAW, 0.0F);
        builder.define(LOCKED_PITCH, 0.0F);
        builder.define(EXPLODES_ON_HIT, false);
        builder.define(UPGRADE_LEVEL, 1);
    }

    public void setExplodesOnHit(boolean explodes) {
        this.entityData.set(EXPLODES_ON_HIT, explodes);
    }

    public void setUpgradeLevel(int upgradeLevel) {
        this.entityData.set(UPGRADE_LEVEL, Math.max(1, upgradeLevel));
        this.refreshDimensions();
    }

    public int getUpgradeLevel() {
        return this.entityData.get(UPGRADE_LEVEL);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions base = super.getDimensions(pose);
        if (getAbility() == MagicBoltAbility.SONIC) {
            // Normal SONIC projectile hitbox is doubled (0.5x0.5); Level 2+ adds +50% on top (0.75x0.75).
            float scale = getUpgradeLevel() >= 2 ? 3.0F : 2.0F;
            return base.scale(scale);
        }
        return base;
    }

    private ParticleOptions getSonicParticle() {
        return getUpgradeLevel() >= 2 ? ModParticles.LARGE_SONIC_BOOM.get() : ParticleTypes.SONIC_BOOM;
    }

    public void setAbility(MagicBoltAbility ability) {
        entityData.set(ABILITY, ability.ordinal());
        if (ability == MagicBoltAbility.SONIC) {
            this.spawnGraceTicks = 0;
        }
        this.refreshDimensions();
    }

    public MagicBoltAbility getAbility() {
        return MagicBoltAbility.fromId(entityData.get(ABILITY));
    }

    public void updateGravityFlag() {
        setNoGravity(getAbility() != MagicBoltAbility.EXPLOSIVE);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.AMETHYST_SHARD;
    }

    private int lifeTime = 0;

    @Override
    public void tick() {
        if (spawnGraceTicks > 0) {
            spawnGraceTicks--;
        }

        // SONIC bolts use a doubled base hit radius (0.6F vs vanilla 0.3F) and +50% more at Level 2+ (0.9F).
        if (!level().isClientSide && spawnGraceTicks == 0 && getAbility() == MagicBoltAbility.SONIC) {
            float hitMargin = getUpgradeLevel() >= 2 ? 0.9F : 0.6F;
            Vec3 start = this.sonicInitialTraceStart != null ? this.sonicInitialTraceStart : this.position();
            this.sonicInitialTraceStart = null;
            Vec3 delta = this.getDeltaMovement();
            Vec3 end = this.position().add(delta);
            BlockHitResult blockHit = level().clip(new ClipContext(
                    start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            Vec3 entityTraceEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    level(), this, start, entityTraceEnd,
                    this.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0D + hitMargin),
                    this::canHitEntity, hitMargin);
            if (entityHit != null) {
                this.onHit(entityHit);
                if (this.isRemoved()) {
                    return;
                }
            }
        }

        super.tick();

        if (!level().isClientSide) {
            lifeTime++;
            if (lifeTime > 300) { // 15 seconds
                discard();
                return;
            }

            if (!level().hasChunkAt(blockPosition())) {
                discard();
                return;
            }
        }

        float speed = entityData.get(SPEED);
        if (this.isNoGravity() && speed > 0) {
            float yaw = entityData.get(LOCKED_YAW);
            float pitch = entityData.get(LOCKED_PITCH);

            // Force rotation to match locked values
            setYRot(yaw);
            setXRot(pitch);
            this.yRotO = yaw;
            this.xRotO = pitch;

            // Force velocity to match locked angle and speed
            Vec3 lockedVec = Vec3.directionFromRotation(pitch, yaw).scale(speed);
            this.setDeltaMovement(lockedVec);
        }

        if (level().isClientSide) {
            switch (getAbility()) {
                case BLAZE -> spawnTrail(ParticleTypes.SMALL_FLAME, 2);
                case EXPLOSIVE -> spawnTrail(ParticleTypes.CRIT, 1);
                case ENDER -> spawnTrail(ParticleTypes.PORTAL, 3);
                case SONIC -> spawnTrail(getSonicParticle(), 1, true);
                default -> {
                }
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == getOwner())
            return false;
        if (spawnGraceTicks > 0)
            return false;
        return super.canHitEntity(entity);
    }

    private void spawnTrail(net.minecraft.core.particles.ParticleOptions type, int count) {
        spawnTrail(type, count, false);
    }

    private void spawnTrail(net.minecraft.core.particles.ParticleOptions type, int count, boolean useVelocity) {
        Vec3 v = useVelocity ? getDeltaMovement().normalize() : Vec3.ZERO;
        for (int i = 0; i < count; i++) {
            level().addParticle(type, getX(), getY(), getZ(), v.x, v.y, v.z);
        }
    }

    @Override
    protected double getDefaultGravity() {
        return getAbility() == MagicBoltAbility.EXPLOSIVE ? 0.05D : 0.0D;
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level().isClientSide)
            return;

        MagicBoltAbility ability = getAbility();
        Vec3 loc = hit.getLocation();

        switch (ability) {
            case EXPLOSIVE -> {
                level().playSound(null, loc.x, loc.y, loc.z,
                        SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8F, 1.0F);
                level().explode(this, loc.x, loc.y, loc.z, 3.0F, false, Level.ExplosionInteraction.MOB);
            }
            case BLAZE -> {
                if (this.entityData.get(EXPLODES_ON_HIT)) {
                    level().playSound(null, loc.x, loc.y, loc.z,
                            SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8F, 1.0F);
                    // Ghast fireball explosion radius is 1.0 according to vanilla, but let's use 2.0 to be impactful but smaller than EXPLOSIVE (3.0)
                    level().explode(this, loc.x, loc.y, loc.z, 2.0F, false, Level.ExplosionInteraction.MOB);
                }
            }
            case ENDER -> {
                LivingEntity owner = getOwner() instanceof LivingEntity le ? le : null;
                if (owner != null && owner.level() == level()) {
                    owner.teleportTo(loc.x, loc.y, loc.z);
                    owner.resetFallDistance();
                    owner.hurt(damageSources().fall(), 5.0F);
                    level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                            SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.0F);
                }
            }
            case SONIC -> {
                level().playSound(null, loc.x, loc.y, loc.z,
                        SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 1.0F);
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(getSonicParticle(), loc.x, loc.y, loc.z, 1, 0, 0, 0, 0);
                }
            }
            default -> {
            }
        }
        discard();
    }

    public void launchStraight(LivingEntity shooter, float speed) {
        switch (getAbility()) {
            case SONIC -> speed *= 1.0F;
            case BLAZE -> speed *= 1.0F;
            case ENDER -> speed *= 0.9F;
            case NORMAL -> speed *= 1.0F;
            case EXPLOSIVE -> speed *= 0.85F;
            default -> {
            }
        }

        Vec3 view = shooter.getViewVector(1.0F).normalize();
        boolean isSonic = getAbility() == MagicBoltAbility.SONIC;
        Vec3 muzzle = computeSpawnMuzzle(shooter, isSonic ? 0.35D : 1.2D);
        setPos(muzzle.x, muzzle.y, muzzle.z);

        setVelocityAndRotation(view, speed);
        entityData.set(SPEED, speed);
        // Fix: Use shooter's rotation directly to avoid math errors/mirroring
        entityData.set(LOCKED_YAW, shooter.getYHeadRot());
        entityData.set(LOCKED_PITCH, shooter.getXRot());

        this.hasImpulse = true;
        updateGravityFlag();

        this.xo = getX();
        this.yo = getY();
        this.zo = getZ();

        if (isSonic) {
            this.spawnGraceTicks = 0;
            this.sonicInitialTraceStart = shooter.getEyePosition();
        } else {
            this.spawnGraceTicks = Math.max(this.spawnGraceTicks, 2);
        }
    }

    /**
     * Launches this bolt from a fixed world origin along a locked yaw/pitch angle
     * (used by multi-shot bursts like Staff of Hell so all projectiles share the first shot's aim).
     */
    public void launchFromFixed(Vec3 origin, float yaw, float pitch, float speed) {
        Vec3 dir = Vec3.directionFromRotation(pitch, yaw).normalize();
        setPos(origin.x, origin.y, origin.z);
        setVelocityAndRotation(dir, speed);
        entityData.set(SPEED, speed);
        entityData.set(LOCKED_YAW, yaw);
        entityData.set(LOCKED_PITCH, pitch);

        this.hasImpulse = true;
        updateGravityFlag();

        this.xo = getX();
        this.yo = getY();
        this.zo = getZ();
        this.spawnGraceTicks = Math.max(this.spawnGraceTicks, 2);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level().isClientSide)
            return;

        LivingEntity owner = getOwner() instanceof LivingEntity le ? le : null;
        LivingEntity target = hit.getEntity() instanceof LivingEntity le ? le : null;
        DamageSources sources = damageSources();

        MagicBoltAbility ability = getAbility();
        float damage = switch (ability) {
            case SONIC -> getUpgradeLevel() >= 3 ? 15.0F : 10.0F;
            case BLAZE -> BASE_DAMAGE - 1.0F;
            case NORMAL -> BASE_DAMAGE;
            case ENDER -> 0.0F;
            case EXPLOSIVE -> 0.0F;
            case METEOR -> 0.0F;
            case AMATEUR_FIREBALL -> 0.0F;
            case APPRENTICE_FIREBALL -> 0.0F;
            case JOURNEYMAN_FIREBALL -> 0.0F;
            case WISE_FIREBALL -> 0.0F;
            case ETERNAL_ICE -> 0.0F;
            case SEPSIS -> 0.0F;
        };

        if (damage > 0 && hit.getEntity().isAlive()) {
            DamageSource ds = switch (ability) {
                case SONIC -> sources.sonicBoom(this);
                default -> (owner != null ? sources.thrown(this, owner) : sources.generic());
            };
            hit.getEntity().hurt(ds, damage);
        }

        switch (ability) {
            case BLAZE -> {
                hit.getEntity().setRemainingFireTicks(40);
                level().playSound(null, getX(), getY(), getZ(),
                        SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.6F, 1.2F);
                level().addParticle(ParticleTypes.FLAME, hit.getLocation().x, hit.getLocation().y,
                        hit.getLocation().z, 0, 0, 0);
            }
            case SONIC -> {
                Vec3 push = getDeltaMovement().normalize().scale(1.2D);
                hit.getEntity().push(push.x, 0.2D, push.z);
                level().playSound(null, getX(), getY(), getZ(),
                        SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 1.0F);
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(getSonicParticle(), hit.getLocation().x, hit.getLocation().y,
                            hit.getLocation().z, 1, 0, 0, 0, 0);
                }
            }
            default -> {
            }
        }

        if (ability != MagicBoltAbility.EXPLOSIVE) {
            discard();
        }
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);

        double vx = packet.getXa() / 8000.0D;
        double vy = packet.getYa() / 8000.0D;
        double vz = packet.getZa() / 8000.0D;
        setDeltaMovement(vx, vy, vz);

        // Standard packet handling is fine now because we override everything in tick()
        // using SynchedEntityData (SPEED, LOCKED_YAW, LOCKED_PITCH).
        if ((vx * vx + vy * vy + vz * vz) > 1.0E-6D) {
            // Optional: still useful for initial render frame before first tick
            setRotFromMotion(vx, vy, vz);
        }

        // No manual storedSpeed calculation needed, handled by SynchedEntityData

        setOldPosAndRot();
        updateGravityFlag();
    }

    // FIX: Signatur ohne 'boolean teleport' und Schritte kappen
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        super.lerpTo(x, y, z, yRot, xRot, Math.min(1, steps));
    }

    private void setRotFromMotion(double vx, double vy, double vz) {
        double h = Math.sqrt(vx * vx + vz * vz);
        float yaw = (float) (Mth.atan2(vx, vz) * (180F / Math.PI));
        float pitch = (float) (Mth.atan2(vy, h) * (180F / Math.PI));
        setYRot(yaw);
        setXRot(pitch);
        this.yRotO = yaw;
        this.xRotO = pitch;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(ABILITY)) {
            updateGravityFlag();
            this.refreshDimensions();
        } else if (key.equals(UPGRADE_LEVEL)) {
            this.refreshDimensions();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Ability", getAbility().ordinal());
        tag.putFloat("StoredSpeed", entityData.get(SPEED));
        tag.putInt("LifeTime", lifeTime);
        tag.putBoolean("ExplodesOnHit", entityData.get(EXPLODES_ON_HIT));
        tag.putInt("UpgradeLevel", getUpgradeLevel());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("StoredSpeed")) {
            entityData.set(SPEED, tag.getFloat("StoredSpeed"));
        }
        if (tag.contains("LifeTime")) {
            lifeTime = tag.getInt("LifeTime");
        }
        if (tag.contains("Ability")) {
            setAbility(MagicBoltAbility.fromId(tag.getInt("Ability")));
        }
        if (tag.contains("ExplodesOnHit")) {
            entityData.set(EXPLODES_ON_HIT, tag.getBoolean("ExplodesOnHit"));
        }
        if (tag.contains("UpgradeLevel")) {
            setUpgradeLevel(tag.getInt("UpgradeLevel"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        return super.getAddEntityPacket(serverEntity);
    }
}