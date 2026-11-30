package net.ganyusbathwater.oririmod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;
import java.util.UUID;

public class SwordCircleEntity extends Entity {
    
    private static final EntityDataAccessor<Optional<UUID>> TARGET_UUID = SynchedEntityData.defineId(SwordCircleEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private UUID ownerId;
    private boolean noxusOwned = false;

    public SwordCircleEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TARGET_UUID, Optional.empty());
    }

    public void setOwnerId(UUID id) {
        this.ownerId = id;
    }

    public void setNoxusOwned(boolean noxusOwned) {
        this.noxusOwned = noxusOwned;
    }

    public void setTargetId(UUID id) {
        this.entityData.set(TARGET_UUID, Optional.ofNullable(id));
    }

    public Optional<UUID> getTargetId() {
        return this.entityData.get(TARGET_UUID);
    }

    @Override
    public void tick() {
        super.tick();

        Entity target = null;
        Optional<UUID> targetOpt = getTargetId();
        if (targetOpt.isPresent()) {
            if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
                target = serverLevel.getEntity(targetOpt.get());
            } else if (this.level().isClientSide) {
                target = this.level().getPlayerByUUID(targetOpt.get());
                if (target == null) {
                    for (Entity e : this.level().getEntities(null, this.getBoundingBox().inflate(128.0D))) {
                        if (e.getUUID().equals(targetOpt.get())) {
                            target = e;
                            break;
                        }
                    }
                }
            }
        } else {
            target = this.level().getNearestPlayer(this, 64.0D);
        }

        // Track target for the first 40 ticks, then lock in place for the final 10-tick tell phase so players can dodge out
        if (target != null) {
            if (this.tickCount < 40) {
                this.setPos(target.getX(), target.getY() + 9.0, target.getZ());
            }
        } else if (!this.level().isClientSide) {
            this.discard();
            return;
        }

        // Client dynamic indicator rendering centered below the circle's actual position
        if (this.level().isClientSide && this.tickCount < 50) {
            BlockPos groundPos = findGroundBelow(this.blockPosition());
            if (groundPos != null) {
                int remaining = Math.max(2, 52 - this.tickCount);
                net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addCircleIndicator(
                        this.getUUID(), groundPos, 5.0f, remaining, 0x88FF0000);
            }
        }

        if (!this.level().isClientSide) {
            if (this.tickCount >= 50) { // 40 ticks orbit + 10 ticks locked tell phase
                BlockPos groundPos = findGroundBelow(this.blockPosition());
                double impactY = groundPos != null ? (groundPos.getY() + 1.0) : (this.getY() - 9.0);
                Entity owner = (ownerId != null && this.level() instanceof ServerLevel sl) ? sl.getEntity(ownerId) : null;

                // Strike Phase: Spawn 8 real SwordProjectileEntities spread across the 5-block red danger circle
                int numSwords = 8;
                float spawnRadius = 4.0f;

                for (int i = 0; i < numSwords; i++) {
                    double angle = 2.0 * Math.PI * i / numSwords;
                    double spawnX = this.getX() + spawnRadius * Math.cos(angle);
                    double spawnZ = this.getZ() + spawnRadius * Math.sin(angle);
                    double spawnY = this.getY();

                    // Spread impact targets: sword 0 hits center, swords 1..7 cover the 5-block circle evenly
                    double aimRadius = (i == 0) ? 0.0 : 2.8;
                    double aimAngle = (i == 0) ? 0.0 : (2.0 * Math.PI * (i - 1) / (numSwords - 1));
                    Vec3 aimTarget = new Vec3(
                            this.getX() + aimRadius * Math.cos(aimAngle),
                            impactY,
                            this.getZ() + aimRadius * Math.sin(aimAngle));

                    SwordProjectileEntity sword = new SwordProjectileEntity(this.level(), spawnX, spawnY, spawnZ);
                    if (owner != null) {
                        sword.setOwner(owner);
                    }
                    if (this.noxusOwned || net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(owner)) {
                        sword.setNoxusOwned(true);
                    }

                    Vec3 spawnPos = new Vec3(spawnX, spawnY, spawnZ);
                    Vec3 shootVec = aimTarget.subtract(spawnPos).normalize().scale(1.5D);

                    double horizontalDistance = Math.sqrt(shootVec.x * shootVec.x + shootVec.z * shootVec.z);
                    float targetYRot = (float) (Math.atan2(shootVec.x, shootVec.z) * (180F / Math.PI));
                    float targetXRot = (float) (Math.atan2(shootVec.y, horizontalDistance) * (180F / Math.PI));
                    sword.setYRot(targetYRot);
                    sword.setXRot(targetXRot);
                    sword.yRotO = targetYRot;
                    sword.xRotO = targetXRot;

                    sword.fireInstantly(shootVec, 9.0f, 7.0f);
                    if (targetOpt.isPresent()) {
                        sword.setTargetId(targetOpt.get());
                    }

                    this.level().addFreshEntity(sword);
                }
                this.discard();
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

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("TargetUUID")) {
            this.setTargetId(tag.getUUID("TargetUUID"));
        }
        if (tag.hasUUID("OwnerUUID")) {
            this.ownerId = tag.getUUID("OwnerUUID");
        }
        this.noxusOwned = tag.getBoolean("NoxusOwned");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        getTargetId().ifPresent(uuid -> tag.putUUID("TargetUUID", uuid));
        if (this.ownerId != null) {
            tag.putUUID("OwnerUUID", this.ownerId);
        }
        tag.putBoolean("NoxusOwned", this.noxusOwned);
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
}
