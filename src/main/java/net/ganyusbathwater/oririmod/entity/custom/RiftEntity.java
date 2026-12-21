package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * A double-sided, flat-ish tear in space and time ranging from 2 blocks up to 80 blocks.
 * <p>
 * Visuals are decoupled across three independent axes:
 * <ul>
 *     <li>{@link RiftFrameStyle} — how reality is broken (Brute Force Tear, Cracked Glass, ...)</li>
 *     <li>{@link RiftInteriorStyle} — what is visible behind the break (Raging Storm, ...)</li>
 *     <li>{@link RiftColorPalette} — dark-fantasy color preset</li>
 * </ul>
 * Supports full 3D orientation (yaw, pitch, roll) and smooth open/active/close lifecycle transitions.
 */
public class RiftEntity extends Entity {

    public static final int STATE_OPENING = 0;
    public static final int STATE_ACTIVE = 1;
    public static final int STATE_CLOSING = 2;

    public static final float MIN_SIZE = 2.0f;
    public static final float MAX_SIZE = 80.0f;

    private static final float OPEN_RATE_PER_TICK = 1.0f / 18.0f;  // ~0.9s violent tear-open
    private static final float CLOSE_RATE_PER_TICK = 1.0f / 15.0f; // ~0.75s collapse

    private static final EntityDataAccessor<Integer> DATA_FRAME_STYLE =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_INTERIOR_STYLE =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLOR_PALETTE =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_WIDTH =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RIFT_YAW =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RIFT_PITCH =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RIFT_ROLL =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_VISUAL_SEED =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFECYCLE_STATE =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_OPEN_PROGRESS =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);

    private int lifetimeTicks = -1; // -1 = permanent until beginClosing() is called
    private int activeAgeTicks = 0;

    // Client-side interpolation for smooth 60-240 FPS open/close animation
    private float prevOpenProgress = 0.0f;

    public RiftEntity(EntityType<? extends RiftEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        if (!level.isClientSide) {
            this.entityData.set(DATA_VISUAL_SEED, this.random.nextInt());
        }
    }

    public RiftEntity(Level level, double x, double y, double z) {
        this(ModEntities.RIFT.get(), level);
        this.setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FRAME_STYLE, RiftFrameStyle.BRUTE_FORCE.ordinal());
        builder.define(DATA_INTERIOR_STYLE, RiftInteriorStyle.STORM.ordinal());
        builder.define(DATA_COLOR_PALETTE, RiftColorPalette.VOID_AMETHYST.ordinal());
        builder.define(DATA_WIDTH, 4.5f);
        builder.define(DATA_HEIGHT, 8.0f);
        builder.define(DATA_RIFT_YAW, 0.0f);
        builder.define(DATA_RIFT_PITCH, 0.0f);
        builder.define(DATA_RIFT_ROLL, 0.0f);
        builder.define(DATA_VISUAL_SEED, 1337);
        builder.define(DATA_LIFECYCLE_STATE, STATE_OPENING);
        builder.define(DATA_OPEN_PROGRESS, 0.0f);
    }

    @Override
    public void tick() {
        super.tick();
        this.prevOpenProgress = this.getOpenProgress();

        if (!this.level().isClientSide) {
            int state = this.getLifecycleState();
            float progress = this.getOpenProgress();

            if (state == STATE_OPENING) {
                progress = Math.min(1.0f, progress + OPEN_RATE_PER_TICK);
                this.setOpenProgress(progress);
                if (progress >= 1.0f) {
                    this.setLifecycleState(STATE_ACTIVE);
                }
            } else if (state == STATE_ACTIVE) {
                this.activeAgeTicks++;
                if (this.lifetimeTicks > 0 && this.activeAgeTicks >= this.lifetimeTicks) {
                    this.beginClosing();
                }
            } else if (state == STATE_CLOSING) {
                progress = Math.max(0.0f, progress - CLOSE_RATE_PER_TICK);
                this.setOpenProgress(progress);
                if (progress <= 0.0f) {
                    this.discard();
                }
            }
        }
    }

    public void beginClosing() {
        if (this.getLifecycleState() != STATE_CLOSING) {
            this.setLifecycleState(STATE_CLOSING);
        }
    }

    public void configure(RiftFrameStyle frameStyle, RiftInteriorStyle interiorStyle,
                          RiftColorPalette palette, float width, float height,
                          float yaw, float pitch, float roll, int lifetimeTicks) {
        this.setFrameStyle(frameStyle);
        this.setInteriorStyle(interiorStyle);
        this.setColorPalette(palette);
        this.setRiftDimensions(width, height);
        this.setRiftOrientation(yaw, pitch, roll);
        this.lifetimeTicks = lifetimeTicks;
        this.activeAgeTicks = 0;
        this.setLifecycleState(STATE_OPENING);
        this.setOpenProgress(0.0f);
        this.prevOpenProgress = 0.0f;
    }

    // --- Accessors ---

    public RiftFrameStyle getFrameStyle() {
        return RiftFrameStyle.byId(this.entityData.get(DATA_FRAME_STYLE));
    }

    public void setFrameStyle(RiftFrameStyle style) {
        this.entityData.set(DATA_FRAME_STYLE, style.ordinal());
    }

    public RiftInteriorStyle getInteriorStyle() {
        return RiftInteriorStyle.byId(this.entityData.get(DATA_INTERIOR_STYLE));
    }

    public void setInteriorStyle(RiftInteriorStyle style) {
        this.entityData.set(DATA_INTERIOR_STYLE, style.ordinal());
    }

    public RiftColorPalette getColorPalette() {
        return RiftColorPalette.byId(this.entityData.get(DATA_COLOR_PALETTE));
    }

    public void setColorPalette(RiftColorPalette palette) {
        this.entityData.set(DATA_COLOR_PALETTE, palette.ordinal());
    }

    public float getRiftWidth() {
        return this.entityData.get(DATA_WIDTH);
    }

    public float getRiftHeight() {
        return this.entityData.get(DATA_HEIGHT);
    }

    public void setRiftDimensions(float width, float height) {
        this.entityData.set(DATA_WIDTH, Mth.clamp(width, MIN_SIZE * 0.5f, MAX_SIZE));
        this.entityData.set(DATA_HEIGHT, Mth.clamp(height, MIN_SIZE, MAX_SIZE));
    }

    public float getRiftYaw() {
        return this.entityData.get(DATA_RIFT_YAW);
    }

    public float getRiftPitch() {
        return this.entityData.get(DATA_RIFT_PITCH);
    }

    public float getRiftRoll() {
        return this.entityData.get(DATA_RIFT_ROLL);
    }

    public void setRiftOrientation(float yaw, float pitch, float roll) {
        this.entityData.set(DATA_RIFT_YAW, yaw);
        this.entityData.set(DATA_RIFT_PITCH, Mth.clamp(pitch, -90.0f, 90.0f));
        this.entityData.set(DATA_RIFT_ROLL, roll);
        this.setYRot(yaw);
        this.setXRot(pitch);
    }

    public int getVisualSeed() {
        return this.entityData.get(DATA_VISUAL_SEED);
    }

    public void setVisualSeed(int seed) {
        this.entityData.set(DATA_VISUAL_SEED, seed);
    }

    public int getLifecycleState() {
        return this.entityData.get(DATA_LIFECYCLE_STATE);
    }

    public void setLifecycleState(int state) {
        this.entityData.set(DATA_LIFECYCLE_STATE, state);
    }

    public float getOpenProgress() {
        return this.entityData.get(DATA_OPEN_PROGRESS);
    }

    public void setOpenProgress(float progress) {
        this.entityData.set(DATA_OPEN_PROGRESS, Mth.clamp(progress, 0.0f, 1.0f));
    }

    public float getInterpolatedOpenProgress(float partialTick) {
        return Mth.lerp(partialTick, this.prevOpenProgress, this.getOpenProgress());
    }

    public int getLifetimeTicks() {
        return this.lifetimeTicks;
    }

    public void setLifetimeTicks(int lifetimeTicks) {
        this.lifetimeTicks = lifetimeTicks;
    }

    // --- Large-Scale Culling & Render Distance (2 to 80 blocks) ---

    @Override
    public AABB getBoundingBoxForCulling() {
        double maxExtent = Math.max(this.getRiftWidth(), this.getRiftHeight()) * 0.68 + 2.5;
        return new AABB(
                this.getX() - maxExtent, this.getY() - maxExtent, this.getZ() - maxExtent,
                this.getX() + maxExtent, this.getY() + maxExtent, this.getZ() + maxExtent
        );
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double maxDim = Math.max(this.getRiftWidth(), this.getRiftHeight());
        double maxDist = Math.max(128.0, maxDim * 4.5);
        return distanceSqr < maxDist * maxDist;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("FrameStyle")) this.setFrameStyle(RiftFrameStyle.byId(tag.getInt("FrameStyle")));
        if (tag.contains("InteriorStyle")) this.setInteriorStyle(RiftInteriorStyle.byId(tag.getInt("InteriorStyle")));
        if (tag.contains("ColorPalette")) this.setColorPalette(RiftColorPalette.byId(tag.getInt("ColorPalette")));
        if (tag.contains("RiftWidth") && tag.contains("RiftHeight")) {
            this.setRiftDimensions(tag.getFloat("RiftWidth"), tag.getFloat("RiftHeight"));
        }
        if (tag.contains("RiftYaw")) {
            this.setRiftOrientation(tag.getFloat("RiftYaw"), tag.getFloat("RiftPitch"), tag.getFloat("RiftRoll"));
        }
        if (tag.contains("VisualSeed")) this.setVisualSeed(tag.getInt("VisualSeed"));
        if (tag.contains("LifecycleState")) this.setLifecycleState(tag.getInt("LifecycleState"));
        if (tag.contains("OpenProgress")) {
            float p = tag.getFloat("OpenProgress");
            this.setOpenProgress(p);
            this.prevOpenProgress = p;
        }
        if (tag.contains("LifetimeTicks")) this.lifetimeTicks = tag.getInt("LifetimeTicks");
        if (tag.contains("ActiveAgeTicks")) this.activeAgeTicks = tag.getInt("ActiveAgeTicks");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("FrameStyle", this.getFrameStyle().ordinal());
        tag.putInt("InteriorStyle", this.getInteriorStyle().ordinal());
        tag.putInt("ColorPalette", this.getColorPalette().ordinal());
        tag.putFloat("RiftWidth", this.getRiftWidth());
        tag.putFloat("RiftHeight", this.getRiftHeight());
        tag.putFloat("RiftYaw", this.getRiftYaw());
        tag.putFloat("RiftPitch", this.getRiftPitch());
        tag.putFloat("RiftRoll", this.getRiftRoll());
        tag.putInt("VisualSeed", this.getVisualSeed());
        tag.putInt("LifecycleState", this.getLifecycleState());
        tag.putFloat("OpenProgress", this.getOpenProgress());
        tag.putInt("LifetimeTicks", this.lifetimeTicks);
        tag.putInt("ActiveAgeTicks", this.activeAgeTicks);
    }
}
