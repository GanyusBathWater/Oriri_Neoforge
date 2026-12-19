package net.ganyusbathwater.oririmod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class IcicleEntity extends Projectile {
    private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(IcicleEntity.class,
            EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLOATING_TICKS = SynchedEntityData.defineId(IcicleEntity.class,
            EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FAST_FALL = SynchedEntityData.defineId(IcicleEntity.class,
            EntityDataSerializers.BOOLEAN);

    private BlockPos impactPos = BlockPos.ZERO;
    private int maxLife = 20 * 10; // 10s failsafe
    private float damage = 12.0f;
    private int coldAuraStacks = 0;
    private boolean noxusOwned = false;
    private boolean showGroundIndicator = false;
    private static final float IMPACT_RADIUS = 1.5f;
    private static final int FREEZE_TICKS = 220;

    private static final EntityDataAccessor<Boolean> SHOW_INDICATOR = SynchedEntityData.defineId(IcicleEntity.class,
            EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> SYNCED_IMPACT_POS = SynchedEntityData.defineId(IcicleEntity.class,
            EntityDataSerializers.BLOCK_POS);

    public IcicleEntity(EntityType<? extends IcicleEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    public void configure(BlockPos impactPos) {
        this.impactPos = impactPos.immutable();
        this.entityData.set(SYNCED_IMPACT_POS, this.impactPos);
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public void setColdAuraStacks(int stacks) {
        this.coldAuraStacks = stacks;
    }

    public void setNoxusOwned(boolean noxusOwned) {
        this.noxusOwned = noxusOwned;
    }

    public void setShowGroundIndicator(boolean show) {
        this.showGroundIndicator = show;
        this.entityData.set(SHOW_INDICATOR, show);
    }

    public void setOwnerId(int id) {
        this.entityData.set(OWNER_ID, id);
    }

    public int getOwnerId() {
        return this.entityData.get(OWNER_ID);
    }

    public void setFloatingTicks(int ticks) {
        this.entityData.set(FLOATING_TICKS, ticks);
    }

    public int getFloatingTicks() {
        return this.entityData.get(FLOATING_TICKS);
    }

    public void setFastFall(boolean fastFall) {
        this.entityData.set(FAST_FALL, fastFall);
    }

    public boolean isFastFall() {
        return this.entityData.get(FAST_FALL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER_ID, 0);
        builder.define(FLOATING_TICKS, 30);
        builder.define(FAST_FALL, false);
        builder.define(SHOW_INDICATOR, false);
        builder.define(SYNCED_IMPACT_POS, BlockPos.ZERO);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.impactPos = BlockPos.of(tag.getLong("ImpactPos"));
        this.entityData.set(SYNCED_IMPACT_POS, this.impactPos);
        this.maxLife = tag.getInt("MaxLife");
        if (tag.contains("Damage")) {
            this.damage = tag.getFloat("Damage");
        }
        this.coldAuraStacks = tag.getInt("ColdAuraStacks");
        this.noxusOwned = tag.getBoolean("NoxusOwned");
        this.setShowGroundIndicator(tag.getBoolean("ShowIndicator"));
        if (tag.contains("OwnerId")) {
            this.setOwnerId(tag.getInt("OwnerId"));
        }
        if (tag.contains("FloatingTicks")) {
            this.setFloatingTicks(tag.getInt("FloatingTicks"));
        }
        if (tag.contains("FastFall")) {
            this.setFastFall(tag.getBoolean("FastFall"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("ImpactPos", this.impactPos.asLong());
        tag.putInt("MaxLife", this.maxLife);
        tag.putFloat("Damage", this.damage);
        tag.putInt("ColdAuraStacks", this.coldAuraStacks);
        tag.putBoolean("NoxusOwned", this.noxusOwned);
        tag.putBoolean("ShowIndicator", this.showGroundIndicator);
        tag.putInt("OwnerId", this.getOwnerId());
        tag.putInt("FloatingTicks", this.getFloatingTicks());
        tag.putBoolean("FastFall", this.isFastFall());
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        int floatTicks = this.getFloatingTicks();

        if (!level().isClientSide) {
            // Extend max life by the floating duration so it doesn't despawn early
            if (this.tickCount > maxLife + floatTicks || !level().hasChunkAt(blockPosition())) {
                discard();
                return;
            }
        }

        Vec3 vel = getDeltaMovement();

        if (this.tickCount < floatTicks) {
            // Floating phase: no gravity
            vel = Vec3.ZERO;
            setDeltaMovement(vel);
        } else if (this.tickCount == floatTicks) {
            // Start falling with an initial velocity
            double initialY = isFastFall() ? -0.3 : -0.2;
            vel = new Vec3(0, initialY, 0);
            setDeltaMovement(vel);
        } else {
            // Accelerate downward (gravity)
            double gravity = isFastFall() ? -0.045 : -0.03;
            vel = new Vec3(vel.x * 0.99, vel.y + gravity, vel.z * 0.99);
            setDeltaMovement(vel);
        }

        move(MoverType.SELF, vel);

        // Spawn ice particles & ground AoE indicator (Client-Side)
        if (level().isClientSide) {
            if (this.entityData.get(SHOW_INDICATOR) && this.tickCount <= floatTicks + 12) {
                if (this.tickCount == 1 || this.tickCount == floatTicks) {
                    BlockPos ground = findGroundBelowClient(BlockPos.containing(this.getX(), this.getY(), this.getZ()));
                    if (ground != null) {
                        int remaining = Math.max(4, (floatTicks - this.tickCount) + 14);
                        net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addCircleIndicator(
                                this.getUUID(), ground, 1.35f, remaining, 0x784FC3F7);
                    }
                }
            }

            // Snowflakes all the time
            for (int i = 0; i < 2; i++) {
                level().addParticle(ParticleTypes.SNOWFLAKE,
                        this.getX() + (level().random.nextDouble() - 0.5) * 0.2,
                        this.getY() + level().random.nextDouble() * 0.4,
                        this.getZ() + (level().random.nextDouble() - 0.5) * 0.2,
                        (level().random.nextDouble() - 0.5) * 0.02,
                        -0.01,
                        (level().random.nextDouble() - 0.5) * 0.02);
            }
            // Snowballs only while falling
            if (this.tickCount % 5 == 0 && this.tickCount >= floatTicks) {
                level().addParticle(ParticleTypes.ITEM_SNOWBALL,
                        this.getX() + (level().random.nextDouble() - 0.5) * 0.1,
                        this.getY() + level().random.nextDouble() * 0.2,
                        this.getZ() + (level().random.nextDouble() - 0.5) * 0.1,
                        0.0, 0.0, 0.0);
            }
        }

        boolean hitY = this.getY() <= impactPos.getY() + 0.5;
        boolean collide = this.tickCount >= floatTicks && (this.verticalCollision || this.horizontalCollision || isBlockSolidBelow());
        if (!level().isClientSide && (hitY || collide)) {
            doImpact();
        }
    }

    private BlockPos findGroundBelowClient(BlockPos start) {
        BlockPos cur = start;
        int minY = Math.max(level().getMinBuildHeight(), start.getY() - 24);
        while (cur.getY() > minY) {
            if (!level().getBlockState(cur).getCollisionShape(level(), cur).isEmpty()) {
                return cur;
            }
            cur = cur.below();
        }
        BlockPos synced = this.entityData.get(SYNCED_IMPACT_POS);
        return !synced.equals(BlockPos.ZERO) ? synced : null;
    }

    private boolean isBlockSolidBelow() {
        BlockPos below = this.blockPosition().below();
        return !level().getBlockState(below).getCollisionShape(level(), below).isEmpty();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level().isClientSide) {
            net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(this.getUUID());
        }
        super.remove(reason);
    }

    private void doImpact() {
        ServerLevel server = (ServerLevel) level();

        // Sound
        server.playSound(
                null,
                getX(), getY(), getZ(),
                SoundEvents.GLASS_BREAK,
                SoundSource.BLOCKS,
                1.2f,
                0.85f + server.random.nextFloat() * 0.35f);

        // Particles
        server.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY(), getZ(), 16, 0.7, 0.3, 0.7, 0.05);
        server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 12, 0.9, 0.4, 0.9, 0.03);

        // Damage and freeze entities in radius
        AABB area = new AABB(
                getX() - IMPACT_RADIUS, getY() - 1.0, getZ() - IMPACT_RADIUS,
                getX() + IMPACT_RADIUS, getY() + 2.0, getZ() + IMPACT_RADIUS);
        List<Entity> entities = level().getEntities(this, area);
        Entity owner = server.getEntity(getOwnerId());
        boolean isOwnerNoxus = this.noxusOwned
                || net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(owner);

        for (Entity e : entities) {
            if (e instanceof LivingEntity living) {
                if (living.getId() == getOwnerId()) continue;
                if (isOwnerNoxus && net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(living)) {
                    continue;
                }

                living.hurt(level().damageSources().freeze(), damage);
                living.setTicksFrozen(Math.max(living.getTicksFrozen(), FREEZE_TICKS));

                if (coldAuraStacks > 0) {
                    net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity.applyColdAura(living, coldAuraStacks);
                }
            }
        }

        discard();
    }
}
