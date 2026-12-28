package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.damage.ModDamageTypes;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Flying block debris cloned visually from nearby terrain (zero block destruction).
 * For Vortex, rises and telegraphs cleanly for {@code telegraphTicks} before flying inward
 * at a reactable, dodgeable speed so players have time to see and avoid it.
 */
public class PlanetaryDebrisEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_BLOCK_STATE_ID =
            SynchedEntityData.defineId(PlanetaryDebrisEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TARGET_ENTITY_ID =
            SynchedEntityData.defineId(PlanetaryDebrisEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SPIN_SPEED =
            SynchedEntityData.defineId(PlanetaryDebrisEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_TELEGRAPH_TICKS =
            SynchedEntityData.defineId(PlanetaryDebrisEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_IS_HAZARD =
            SynchedEntityData.defineId(PlanetaryDebrisEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID ownerUuid;

    public PlanetaryDebrisEntity(EntityType<? extends PlanetaryDebrisEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public PlanetaryDebrisEntity(Level level, double x, double y, double z,
                                 BlockState state, int targetEntityId,
                                 boolean isHazard, int telegraphTicks, @Nullable UUID ownerUuid) {
        this(ModEntities.PLANETARY_DEBRIS.get(), level);
        this.setPos(x, y, z);
        this.setBlockState(state);
        this.entityData.set(DATA_TARGET_ENTITY_ID, targetEntityId);
        this.entityData.set(DATA_SPIN_SPEED, 3.5f + level.random.nextFloat() * 5.0f);
        this.entityData.set(DATA_IS_HAZARD, isHazard);
        this.entityData.set(DATA_TELEGRAPH_TICKS, telegraphTicks);
        this.ownerUuid = ownerUuid;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BLOCK_STATE_ID, Block.getId(Blocks.STONE.defaultBlockState()));
        builder.define(DATA_TARGET_ENTITY_ID, -1);
        builder.define(DATA_SPIN_SPEED, 5.0f);
        builder.define(DATA_TELEGRAPH_TICKS, 0);
        builder.define(DATA_IS_HAZARD, false);
    }

    @Override
    public void tick() {
        super.tick();

        int targetId = this.entityData.get(DATA_TARGET_ENTITY_ID);
        Entity target = targetId >= 0 ? this.level().getEntity(targetId) : null;

        if (target == null || !target.isAlive() || this.tickCount > 220) {
            if (!this.level().isClientSide) {
                this.discard();
            }
            return;
        }

        int telegraph = this.getTelegraphTicks();
        if (this.tickCount < telegraph) {
            // Telegraph phase: lift smoothly from groundY+0.4 up to exact player chest height (~groundY+1.15)
            // so the player clearly sees the rising block and it actually flies at body height!
            this.setPos(this.getX(), this.getY() + (0.75 / Math.max(1, telegraph)), this.getZ());
            return;
        }

        Vec3 targetCenter;
        if (this.isHazard() && target instanceof PlanetaryEntity vortex) {
            // Fly horizontally at player chest/body height straight into the Vortex core!
            targetCenter = new Vec3(vortex.getX(), vortex.getGroundY() + 1.15, vortex.getZ());
        } else {
            targetCenter = target.position();
        }

        Vec3 oldPos = this.position();
        Vec3 toTarget = targetCenter.subtract(oldPos);
        double dist = toTarget.length();
        if (dist < 1.6) {
            if (!this.level().isClientSide) {
                this.discard();
            }
            return;
        }

        int moveAge = this.tickCount - telegraph;
        // Readable, dodgeable speed (0.28 -> 0.46 b/t) so players can sidestep or jump over incoming blocks
        double speed = this.isHazard()
                ? Math.min(0.46, 0.28 + moveAge * 0.008)
                : Math.min(1.15, 0.40 + moveAge * 0.04);

        Vec3 dir = toTarget.scale(1.0 / dist);
        Vec3 newPos = oldPos.add(dir.scale(speed));
        this.setPos(newPos);

        if (!this.level().isClientSide && this.isHazard()) {
            // Generous swept collision box between oldPos and newPos so fast movement never tunnels
            net.minecraft.world.phys.AABB sweep = new net.minecraft.world.phys.AABB(oldPos, newPos).inflate(0.85);
            List<LivingEntity> hits = this.level().getEntitiesOfClass(
                    LivingEntity.class, sweep, e ->
                            e.isAlive() && !e.isSpectator()
                                    && !(e instanceof Player p && p.isCreative())
                                    && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID())));
            if (!hits.isEmpty()) {
                this.level().playSound(null, newPos.x, newPos.y, newPos.z,
                        net.minecraft.sounds.SoundEvents.STONE_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 1.4f, 0.7f);
                for (LivingEntity hit : hits) {
                    hit.hurt(ModDamageTypes.getSingularityDamage(this.level(), this), 6.0f);
                    // Apply strong inward knockback AFTER hurt() so it reliably shoves the player back toward the black hole!
                    Vec3 inward = new Vec3(target.getX() - hit.getX(), 0.0, target.getZ() - hit.getZ());
                    if (inward.lengthSqr() > 1e-4) {
                        inward = inward.normalize().scale(1.55);
                        hit.setDeltaMovement(inward.x, Math.max(0.32, hit.getDeltaMovement().y + 0.28), inward.z);
                        hit.hasImpulse = true;
                        hit.hurtMarked = true;
                    }
                }
                this.discard();
            }
        }
    }

    public BlockState getBlockState() {
        BlockState state = Block.stateById(this.entityData.get(DATA_BLOCK_STATE_ID));
        return state.isAir() ? Blocks.STONE.defaultBlockState() : state;
    }

    public void setBlockState(BlockState state) {
        this.entityData.set(DATA_BLOCK_STATE_ID, Block.getId(state));
    }

    public float getSpinSpeed() { return this.entityData.get(DATA_SPIN_SPEED); }
    public int getTelegraphTicks() { return this.entityData.get(DATA_TELEGRAPH_TICKS); }
    public boolean isHazard() { return this.entityData.get(DATA_IS_HAZARD); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_BLOCK_STATE_ID, tag.getInt("BlockStateId"));
        this.entityData.set(DATA_TARGET_ENTITY_ID, tag.getInt("TargetId"));
        this.entityData.set(DATA_IS_HAZARD, tag.getBoolean("IsHazard"));
        this.entityData.set(DATA_TELEGRAPH_TICKS, tag.getInt("Telegraph"));
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("BlockStateId", this.entityData.get(DATA_BLOCK_STATE_ID));
        tag.putInt("TargetId", this.entityData.get(DATA_TARGET_ENTITY_ID));
        tag.putBoolean("IsHazard", this.isHazard());
        tag.putInt("Telegraph", this.getTelegraphTicks());
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }
}
