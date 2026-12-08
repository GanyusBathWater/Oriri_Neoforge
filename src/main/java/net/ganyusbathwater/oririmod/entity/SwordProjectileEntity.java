package net.ganyusbathwater.oririmod.entity;

import net.ganyusbathwater.oririmod.network.packet.SpawnAoEIndicatorPacket;
import net.ganyusbathwater.oririmod.network.packet.SpawnAoEIndicatorPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

public class SwordProjectileEntity extends ThrowableItemProjectile {

    private static final EntityDataAccessor<Boolean> HAS_LOCKED = SynchedEntityData
            .defineId(SwordProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> RANDOM_ROLL = SynchedEntityData
            .defineId(SwordProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> IS_DEAD = SynchedEntityData
            .defineId(SwordProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<java.util.Optional<UUID>> TARGET_UUID = SynchedEntityData
            .defineId(SwordProjectileEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> HAS_FIXED_TARGET = SynchedEntityData
            .defineId(SwordProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> FIXED_TARGET_POS = SynchedEntityData
            .defineId(SwordProjectileEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> HOVER_TICKS = SynchedEntityData
            .defineId(SwordProjectileEntity.class, EntityDataSerializers.INT);

    private int deadTimer = 0;
    public float damageAmount = 8.0F;
    public float splashDamage = 6.5F;
    private boolean noxusOwned = false;

    public SwordProjectileEntity(EntityType<? extends ThrowableItemProjectile> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
    }

    public SwordProjectileEntity(Level level, LivingEntity owner) {
        super(ModEntities.SWORD_PROJECTILE.get(), owner, level);
        this.setItem(new ItemStack(Items.NETHERITE_SWORD));
        this.setNoGravity(true);
        if (net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(owner)) {
            this.noxusOwned = true;
        }
        if (!level.isClientSide) {
            this.entityData.set(RANDOM_ROLL, level.random.nextFloat() * 360.0F);
        }
    }

    public SwordProjectileEntity(Level level, double x, double y, double z) {
        super(ModEntities.SWORD_PROJECTILE.get(), x, y, z, level);
        this.setItem(new ItemStack(Items.NETHERITE_SWORD));
        this.setNoGravity(true);
        if (!level.isClientSide) {
            this.entityData.set(RANDOM_ROLL, level.random.nextFloat() * 360.0F);
        }
    }

    @Override
    protected Item getDefaultItem() {
        return Items.NETHERITE_SWORD;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HAS_LOCKED, false);
        builder.define(RANDOM_ROLL, 0.0F);
        builder.define(IS_DEAD, false);
        builder.define(TARGET_UUID, java.util.Optional.empty());
        builder.define(HAS_FIXED_TARGET, false);
        builder.define(FIXED_TARGET_POS, BlockPos.ZERO);
        builder.define(HOVER_TICKS, 40);
    }

    public float getRandomRoll() {
        return this.entityData.get(RANDOM_ROLL);
    }

    public boolean isDeadState() {
        return this.entityData.get(IS_DEAD);
    }

    public boolean hasLocked() {
        return this.entityData.get(HAS_LOCKED);
    }

    public boolean hasFixedTarget() {
        return this.entityData.get(HAS_FIXED_TARGET);
    }

    public void initializeRotationDown() {
        // Will rely on the renderer reading tick data instead of forcing protected
        // fields
    }

    public void setTargetId(UUID id) {
        this.entityData.set(TARGET_UUID, java.util.Optional.ofNullable(id));
    }

    /** Locks this sword projectile onto a fixed ground square (used to pressure empty grid cells). */
    public void setFixedTargetPos(BlockPos groundPos, int hoverTicks) {
        this.entityData.set(FIXED_TARGET_POS, groundPos.immutable());
        this.entityData.set(HAS_FIXED_TARGET, true);
        this.entityData.set(HOVER_TICKS, Math.max(10, hoverTicks));
    }

    public void setNoxusOwned(boolean noxusOwned) {
        this.noxusOwned = noxusOwned;
    }

    public void fireInstantly(Vec3 shootVec, float damage) {
        fireInstantly(shootVec, damage, damage * 0.8F);
    }

    public void fireInstantly(Vec3 shootVec, float directDamage, float splashDamage) {
        this.damageAmount = directDamage;
        this.splashDamage = splashDamage;
        this.setDeltaMovement(shootVec);
        this.entityData.set(HAS_LOCKED, true);
        this.tickCount = 40; // Skip hover phase
    }

    @Override
    protected void updateRotation() {
        if (this.entityData.get(IS_DEAD) || !this.entityData.get(HAS_LOCKED)) {
            return;
        }
        super.updateRotation();
    }

    @Override
    public void tick() {
        super.tick();

        if (this.entityData.get(IS_DEAD)) {
            this.setDeltaMovement(Vec3.ZERO);
            this.setNoGravity(true);
            if (this.level().isClientSide) {
                net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(this.getUUID());
            } else {
                this.deadTimer++;
                if (this.deadTimer > 60) { // Stay in ground for 3 seconds
                    this.discard();
                }
            }
            return; // Completely freeze rotation and movement logic
        }

        int hoverTicks = this.entityData.get(HOVER_TICKS);

        if (!this.entityData.get(HAS_LOCKED)) {
            if (this.entityData.get(HAS_FIXED_TARGET) && this.tickCount >= Math.max(1, hoverTicks - 10) && this.tickCount < hoverTicks) {
                // Upward thrust wind-up before plunging down
                this.setDeltaMovement(new Vec3(0.0, 0.14, 0.0));
            } else {
                // Hovering phase: JUST POINT DOWN. No spinning, no tweaking.
                this.setDeltaMovement(Vec3.ZERO);
            }
        } else {
            // Flying phase: Calculate rotation naturally from deltaMovement exactly like an
            // arrow
            Vec3 shootVec = this.getDeltaMovement();
            if (shootVec.lengthSqr() > 0.001D) {
                double horizontalDistance = Math.sqrt(shootVec.x * shootVec.x + shootVec.z * shootVec.z);
                this.setYRot((float) (Math.atan2(shootVec.x, shootVec.z) * (double) (180F / (float) Math.PI)));
                this.setXRot(
                        (float) (Math.atan2(shootVec.y, horizontalDistance) * (double) (180F / (float) Math.PI)));
            }

            if (this.level().isClientSide) {
                // Client-side flight particles
                this.level().addParticle(net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT, this.getX(),
                        this.getY(), this.getZ(), 0, 0, 0);
            }
        }

        // Client dynamic indicator rendering during charge up
        if (this.level().isClientSide && !this.entityData.get(HAS_LOCKED) && this.tickCount < hoverTicks) {
            if (this.entityData.get(HAS_FIXED_TARGET)) {
                BlockPos fixedGround = this.entityData.get(FIXED_TARGET_POS);
                int remaining = Math.max(4, hoverTicks - this.tickCount + 8);
                net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addCircleIndicator(
                        this.getUUID(), fixedGround, 1.8f, remaining, 0x88FF0000);
            } else {
                java.util.Optional<UUID> targetOpt = this.entityData.get(TARGET_UUID);
                Entity target = null;
                if (targetOpt.isPresent()) {
                    target = this.level().getPlayerByUUID(targetOpt.get());
                    if (target == null) {
                        for (Entity e : this.level().getEntities(null, this.getBoundingBox().inflate(100.0D))) {
                            if (e.getUUID().equals(targetOpt.get())) {
                                target = e;
                                break;
                            }
                        }
                    }
                }
                if (target == null) {
                    target = this.level().getNearestPlayer(this, 64.0D);
                }
                if (target != null) {
                    BlockPos groundPos = findGroundBelow(target.blockPosition());
                    if (groundPos != null) {
                        int remaining = Math.max(4, hoverTicks - this.tickCount + 8);
                        net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addCircleIndicator(
                                this.getUUID(), groundPos, 1.5f, remaining, 0x88FF0000);
                    }
                }
            }
        }

        // Server only logic
        if (!this.level().isClientSide && !this.entityData.get(HAS_LOCKED)) {
            if (this.tickCount >= hoverTicks) {
                if (this.entityData.get(HAS_FIXED_TARGET)) {
                    BlockPos fixedGround = this.entityData.get(FIXED_TARGET_POS);
                    Vec3 targetVec = new Vec3(fixedGround.getX() + 0.5, fixedGround.getY() + 0.8, fixedGround.getZ() + 0.5);
                    Vec3 shootVec = targetVec.subtract(this.position()).normalize().scale(0.65D);
                    this.setDeltaMovement(shootVec);
                    this.entityData.set(HAS_LOCKED, true);
                } else {
                    LivingEntity target = null;
                    java.util.Optional<UUID> targetOpt = this.entityData.get(TARGET_UUID);
                    if (targetOpt.isPresent() && this.level() instanceof ServerLevel serverLevel) {
                        Entity e = serverLevel.getEntity(targetOpt.get());
                        if (e instanceof LivingEntity le) {
                            target = le;
                        }
                    }

                    if (target == null) {
                        target = this.level().getNearestPlayer(this, 64.0D);
                    }

                    if (target != null) {
                        BlockPos groundPos = findGroundBelow(target.blockPosition());
                        if (groundPos != null) {
                            Vec3 targetVec = new Vec3(groundPos.getX() + 0.5, groundPos.getY() + 1.0,
                                    groundPos.getZ() + 0.5);
                            Vec3 shootVec = targetVec.subtract(this.position()).normalize().scale(1.5D);
                            this.setDeltaMovement(shootVec);
                            this.entityData.set(HAS_LOCKED, true);
                        } else {
                            this.discard();
                        }
                    } else {
                        this.discard();
                    }
                }
            }
        }

        if (!this.level().isClientSide && this.tickCount > 200) {
            this.discard();
        }
    }

    private boolean isAlliedTarget(Entity candidate) {
        Entity owner = this.getOwner();
        if (candidate == owner) return true;
        boolean ownerIsNoxus = this.noxusOwned
                || net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(owner);
        if (ownerIsNoxus && net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(candidate)) {
            return true;
        }
        return false;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!this.entityData.get(IS_DEAD)) {
            if (isAlliedTarget(result.getEntity())) return;
            if (!this.level().isClientSide) {
                result.getEntity().hurt(
                        this.getOwner() != null
                                ? this.damageSources().indirectMagic(this, this.getOwner())
                                : this.damageSources().magic(),
                        damageAmount);
                this.discard(); // Despawn instantly upon hitting an entity
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (!this.entityData.get(IS_DEAD)) {
            this.level().playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_LAND,
                    net.minecraft.sounds.SoundSource.NEUTRAL, 0.9F, 1.1F);
            this.entityData.set(IS_DEAD, true);

            // Match the 1.5-block red AoE indicator with a real ground-impact splash
            if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
                double splashRadius = 1.65D;
                double splashRadSq = splashRadius * splashRadius;
                Vec3 hitPos = result.getLocation();
                sl.sendParticles(ParticleTypes.ENCHANTED_HIT, hitPos.x, hitPos.y + 0.25, hitPos.z, 10, 0.6, 0.2, 0.6, 0.08);

                for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class,
                        this.getBoundingBox().inflate(splashRadius, 2.0, splashRadius),
                        e -> e.isAlive() && !isAlliedTarget(e))) {
                    double dx = target.getX() - hitPos.x;
                    double dz = target.getZ() - hitPos.z;
                    if (dx * dx + dz * dz <= splashRadSq) {
                        target.hurt(
                                this.getOwner() != null
                                        ? this.damageSources().indirectMagic(this, this.getOwner())
                                        : this.damageSources().magic(),
                                splashDamage);
                    }
                }
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level().isClientSide) {
            net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(this.getUUID());
        }
        super.remove(reason);
    }

    private BlockPos findGroundBelow(BlockPos pos) {
        BlockPos current = pos;
        while (current.getY() > this.level().getMinBuildHeight()) {
            if (!this.level().isEmptyBlock(current.below())) {
                return current.below();
            }
            current = current.below();
        }
        return null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("HasLocked", this.entityData.get(HAS_LOCKED));
        tag.putBoolean("IsDead", this.entityData.get(IS_DEAD));
        tag.putFloat("RandomRoll", this.entityData.get(RANDOM_ROLL));
        tag.putFloat("DamageAmount", this.damageAmount);
        tag.putFloat("SplashDamage", this.splashDamage);
        tag.putBoolean("NoxusOwned", this.noxusOwned);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(HAS_LOCKED, tag.getBoolean("HasLocked"));
        this.entityData.set(IS_DEAD, tag.getBoolean("IsDead"));
        this.entityData.set(RANDOM_ROLL, tag.getFloat("RandomRoll"));
        if (tag.contains("DamageAmount")) {
            this.damageAmount = tag.getFloat("DamageAmount");
        }
        if (tag.contains("SplashDamage")) {
            this.splashDamage = tag.getFloat("SplashDamage");
        }
        this.noxusOwned = tag.getBoolean("NoxusOwned");
    }
}
