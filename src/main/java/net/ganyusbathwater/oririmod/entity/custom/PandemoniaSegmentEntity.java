package net.ganyusbathwater.oririmod.entity.custom;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Solid 4x9x4 collision segment for one floor of Pandemonia's pillar.
 * Splitting collision into 4 per-floor segments ensures Minecraft's EntitySectionStorage
 * always finds the hitbox on all 4 vertical floors.
 */
public class PandemoniaSegmentEntity extends Entity {

    private UUID parentUuid;
    private int layerIndex = 0;
    private double anchorX, anchorY, anchorZ;
    private boolean hasAnchor = false;

    public PandemoniaSegmentEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    public void configure(UUID parentUuid, int layerIndex, double x, double y, double z) {
        this.parentUuid = parentUuid;
        this.layerIndex = layerIndex;
        this.anchorX = x;
        this.anchorY = y;
        this.anchorZ = z;
        this.hasAnchor = true;
        this.setPos(x, y, z);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        if (!this.hasAnchor) {
            this.anchorX = this.getX();
            this.anchorY = this.getY();
            this.anchorZ = this.getZ();
            this.hasAnchor = true;
        }

        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(this.anchorX, this.anchorY, this.anchorZ);

        if (this.level() instanceof ServerLevel sl) {
            Entity parent = this.parentUuid != null ? sl.getEntity(this.parentUuid) : null;
            if (!(parent instanceof PandemoniaEntity pandemonia)
                    || !pandemonia.isAlive()
                    || pandemonia.getLayerState(this.layerIndex) == PandemoniaEntity.STATE_DESTROYED) {
                this.discard();
            }
        }
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public void move(MoverType type, Vec3 pos) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("ParentUUID")) this.parentUuid = tag.getUUID("ParentUUID");
        this.layerIndex = tag.getInt("Layer");
        if (tag.getBoolean("HasAnchor")) {
            this.anchorX = tag.getDouble("AX");
            this.anchorY = tag.getDouble("AY");
            this.anchorZ = tag.getDouble("AZ");
            this.hasAnchor = true;
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.parentUuid != null) tag.putUUID("ParentUUID", this.parentUuid);
        tag.putInt("Layer", this.layerIndex);
        tag.putDouble("AX", this.anchorX);
        tag.putDouble("AY", this.anchorY);
        tag.putDouble("AZ", this.anchorZ);
        tag.putBoolean("HasAnchor", this.hasAnchor);
    }
}
