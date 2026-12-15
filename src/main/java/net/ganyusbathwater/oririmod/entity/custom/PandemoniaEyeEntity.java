package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.LaserBeamEntity;
import net.ganyusbathwater.oririmod.util.LaserBeamUtil;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Eye weak-point on one side of a Pandemonia pillar layer.
 * Takes 100% melee damage and 25% ranged/projectile damage (75% reduction).
 * Periodically fires telegraphed laser beams across its floor until destroyed.
 */
public class PandemoniaEyeEntity extends Mob {

    public static final float MAX_HEALTH_VALUE = 15.0F;

    private static final EntityDataAccessor<Integer> FACING_ORDINAL =
            SynchedEntityData.defineId(PandemoniaEyeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OMINOUS =
            SynchedEntityData.defineId(PandemoniaEyeEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID parentUuid;
    private int layerIndex = 0;
    private int sideIndex = 0;
    private double anchorX, anchorY, anchorZ;
    private boolean hasAnchor = false;
    private int laserCooldown = 60;

    public PandemoniaEyeEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH_VALUE)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACING_ORDINAL, Direction.NORTH.get3DDataValue());
        builder.define(OMINOUS, false);
    }

    public void configure(UUID parentUuid, int layerIndex, int sideIndex, Direction facing) {
        this.parentUuid = parentUuid;
        this.layerIndex = layerIndex;
        this.sideIndex = sideIndex;
        this.entityData.set(FACING_ORDINAL, facing.get3DDataValue());
        this.anchorX = this.getX();
        this.anchorY = this.getY();
        this.anchorZ = this.getZ();
        this.hasAnchor = true;
        this.laserCooldown = 40 + (layerIndex * 15) + (sideIndex * 20);
    }

    public Direction getEyeFacing() {
        Direction d = Direction.from3DDataValue(this.entityData.get(FACING_ORDINAL));
        return d.getAxis().isHorizontal() ? d : Direction.NORTH;
    }

    public boolean isOminous() {
        return this.entityData.get(OMINOUS);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.tickCount % 6 == 0) {
                this.level().addParticle(
                        this.isOminous() ? ParticleTypes.TRIAL_OMEN : ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 0.7D,
                        this.getY() + 0.45D + (this.random.nextDouble() - 0.5D) * 0.7D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 0.7D,
                        0.0D, 0.02D, 0.0D);
            }
            return;
        }

        if (!this.hasAnchor) {
            this.anchorX = this.getX();
            this.anchorY = this.getY();
            this.anchorZ = this.getZ();
            this.hasAnchor = true;
        }

        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(this.anchorX, this.anchorY, this.anchorZ);

        ServerLevel sl = (ServerLevel) this.level();
        PandemoniaEntity parent = getParent(sl);
        if (parent == null || !parent.isAlive() || parent.isDormant()
                || parent.getLayerState(this.layerIndex) != PandemoniaEntity.STATE_SHIELDED) {
            this.discard();
            return;
        }

        this.entityData.set(OMINOUS, parent.isOminous());
        tickLaser(sl, parent);
    }

    private void tickLaser(ServerLevel level, PandemoniaEntity parent) {
        this.laserCooldown--;
        if (this.laserCooldown > 0) return;

        // Target players near this floor's height and in front of this eye
        AABB scan = new AABB(
                this.getX() - 18.0D, this.getY() - 3.5D, this.getZ() - 18.0D,
                this.getX() + 18.0D, this.getY() + 4.5D, this.getZ() + 18.0D);
        List<ServerPlayer> candidates = level.getEntitiesOfClass(
                ServerPlayer.class, scan, PandemoniusEntity::isValidTargetPlayer);

        Direction facing = getEyeFacing();
        Vec3 forward = new Vec3(facing.getStepX(), 0.0D, facing.getStepZ());
        Vec3 eyeCenter = new Vec3(this.getX(), this.getY() + 0.45D, this.getZ());

        ServerPlayer target = null;
        double bestDistSq = Double.MAX_VALUE;
        for (ServerPlayer p : candidates) {
            Vec3 toP = p.position().subtract(eyeCenter);
            if (toP.x * forward.x + toP.z * forward.z <= 0.5D) continue;
            double dSq = p.distanceToSqr(this);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                target = p;
            }
        }

        if (target == null) {
            this.laserCooldown = 25;
            return;
        }

        boolean ominous = parent.isOminous();
        float speedMult = parent.getSpeedMultiplier();
        int chargeTicks = Math.max(18, Math.round(34.0F / speedMult));
        int color = ominous ? 0xFFFF2A55 : 0xFF00E5FF;
        float damage = ominous ? 8.0F : 6.0F;

        Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 dir = targetCenter.subtract(eyeCenter).normalize();
        Vec3 end = eyeCenter.add(dir.scale(18.0D));

        LaserBeamUtil.LaserBeamConfig config = new LaserBeamUtil.LaserBeamConfig(
                eyeCenter, end, 0.32F, color, 12, damage, 12,
                parent.getId(), chargeTicks, false);
        LaserBeamEntity beam = LaserBeamUtil.unleash(level, config);
        if (beam != null) {
            beam.setIndicatorType((byte) 6, 0f, 0f, 0f);
        }

        int baseCd = ominous ? 85 : 115;
        this.laserCooldown = Math.max(35, Math.round(baseCd / speedMult));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (this.level() instanceof ServerLevel sl) {
            PandemoniaEntity parent = getParent(sl);
            if (parent == null || parent.isDormant()) {
                return false;
            }
            if (source.is(DamageTypeTags.IS_PROJECTILE)) {
                amount *= 0.25F; // 75% ranged damage reduction
                sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK,
                        SoundSource.HOSTILE, 0.7F, 1.4F);
                sl.sendParticles(ParticleTypes.SCRAPE, this.getX(), this.getY() + 0.4D, this.getZ(),
                        5, 0.25D, 0.25D, 0.25D, 0.02D);
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.blockPosition(), SoundEvents.ENDER_EYE_DEATH,
                    SoundSource.HOSTILE, 1.1F, 0.9F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.4D, this.getZ(),
                    14, 0.3D, 0.3D, 0.3D, 0.05D);
            PandemoniaEntity parent = getParent(sl);
            if (parent != null) {
                parent.onEyeDestroyed(this.layerIndex, this.sideIndex);
            }
        }
    }

    @Override
    protected void tickDeath() {
        this.discard();
    }

    private PandemoniaEntity getParent(ServerLevel level) {
        if (this.parentUuid == null) return null;
        Entity e = level.getEntity(this.parentUuid);
        return e instanceof PandemoniaEntity p ? p : null;
    }

    @Override
    public void move(MoverType type, Vec3 pos) {
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.parentUuid != null) tag.putUUID("ParentUUID", this.parentUuid);
        tag.putInt("Layer", this.layerIndex);
        tag.putInt("Side", this.sideIndex);
        tag.putInt("Facing", getEyeFacing().get3DDataValue());
        tag.putDouble("AX", this.anchorX);
        tag.putDouble("AY", this.anchorY);
        tag.putDouble("AZ", this.anchorZ);
        tag.putBoolean("HasAnchor", this.hasAnchor);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("ParentUUID")) this.parentUuid = tag.getUUID("ParentUUID");
        this.layerIndex = tag.getInt("Layer");
        this.sideIndex = tag.getInt("Side");
        if (tag.contains("Facing")) this.entityData.set(FACING_ORDINAL, tag.getInt("Facing"));
        if (tag.getBoolean("HasAnchor")) {
            this.anchorX = tag.getDouble("AX");
            this.anchorY = tag.getDouble("AY");
            this.anchorZ = tag.getDouble("AZ");
            this.hasAnchor = true;
        }
    }
}
