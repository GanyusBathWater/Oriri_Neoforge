package net.ganyusbathwater.oririmod.entity;

import net.ganyusbathwater.oririmod.entity.custom.PandemoniusEntity;
import net.ganyusbathwater.oririmod.world.GodsTrialData;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Sweeping dark-cyan spectral wall spawned by Pandemonius.
 * Deals 0 damage and pushes players back toward the arena entrance unless they pass through the hole.
 */
public class SpectralWallEntity extends Entity {

    private static final EntityDataAccessor<Integer> FACING_ORDINAL =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WALL_WIDTH =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WALL_HEIGHT =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOLE_X =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOLE_Y =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOLE_W =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOLE_H =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WARMUP_TICKS =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OMINOUS =
            SynchedEntityData.defineId(SpectralWallEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int MAX_WARMUP_TICKS = 35; // 1.75s telegraph before moving/pushing

    private float speed = 0.16F;
    private float maxDistance = 40.0F;
    private float traveled = 0.0F;

    public SpectralWallEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FACING_ORDINAL, Direction.NORTH.get3DDataValue());
        builder.define(WALL_WIDTH, 25);
        builder.define(WALL_HEIGHT, 11);
        builder.define(HOLE_X, 11);
        builder.define(HOLE_Y, 0);
        builder.define(HOLE_W, 3);
        builder.define(HOLE_H, 3);
        builder.define(WARMUP_TICKS, MAX_WARMUP_TICKS);
        builder.define(OMINOUS, false);
    }

    public void configure(Direction facing, int width, int height, float maxDistance,
                          float speed, Difficulty difficulty, ServerLevel level) {
        configure(facing, width, height, maxDistance, speed, difficulty, level, false);
    }

    public void configure(Direction facing, int width, int height, float maxDistance,
                          float speed, Difficulty difficulty, ServerLevel level, boolean ominous) {
        this.entityData.set(OMINOUS, ominous);
        this.entityData.set(FACING_ORDINAL, facing.get3DDataValue());
        this.entityData.set(WALL_WIDTH, width);
        this.entityData.set(WALL_HEIGHT, height);
        this.maxDistance = maxDistance;
        this.speed = speed;

        boolean godsTrial = GodsTrialData.get(level).isActive();
        int hw;
        int hh;
        if (godsTrial) {
            hw = 1;
            hh = 2;
        } else if (difficulty == Difficulty.HARD) {
            hw = 2;
            hh = 2;
        } else {
            hw = 3;
            hh = 3;
        }

        int margin = 2;
        int hx = margin + level.random.nextInt(Math.max(1, width - hw - margin * 2));
        // Rarely (25%) spawn 1 block up so the player must jump through the hole
        int hy = level.random.nextFloat() < 0.25F ? 1 : 0;

        this.entityData.set(HOLE_W, hw);
        this.entityData.set(HOLE_H, hh);
        this.entityData.set(HOLE_X, hx);
        this.entityData.set(HOLE_Y, hy);
    }

    public Direction getFacing() {
        Direction d = Direction.from3DDataValue(this.entityData.get(FACING_ORDINAL));
        return d.getAxis().isHorizontal() ? d : Direction.NORTH;
    }

    public int getWallWidth() {
        return this.entityData.get(WALL_WIDTH);
    }

    public int getWallHeight() {
        return this.entityData.get(WALL_HEIGHT);
    }

    public int getHoleX() {
        return this.entityData.get(HOLE_X);
    }

    public int getHoleY() {
        return this.entityData.get(HOLE_Y);
    }

    public int getHoleW() {
        return this.entityData.get(HOLE_W);
    }

    public int getHoleH() {
        return this.entityData.get(HOLE_H);
    }

    public int getWarmupTicks() {
        return this.entityData.get(WARMUP_TICKS);
    }

    public boolean isOminous() {
        return this.entityData.get(OMINOUS);
    }

    public float getTraveled() {
        return this.traveled;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        Direction facing = getFacing();
        if (this.level().isClientSide) {
            if (this.tickCount % 4 == 0) {
                // Must match SpectralWallRenderer's local +X axis (Axis.YP.rotationDegrees(-facing.toYRot()))
        Direction right = facing.getCounterClockWise();
                double sideOffset = (this.random.nextDouble() - 0.5D) * getWallWidth();
                double heightOffset = this.random.nextDouble() * getWallHeight();
                this.level().addParticle(
                        this.random.nextBoolean() ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX() + right.getStepX() * sideOffset,
                        this.getY() + heightOffset,
                        this.getZ() + right.getStepZ() * sideOffset,
                        0.0D, 0.025D, 0.0D);
            }
            return;
        }

        int warmup = getWarmupTicks();
        if (warmup > 0) {
            this.entityData.set(WARMUP_TICKS, warmup - 1);
            return;
        }

        double prevX = this.getX();
        double prevZ = this.getZ();

        double nextX = prevX + facing.getStepX() * this.speed;
        double nextZ = prevZ + facing.getStepZ() * this.speed;
        this.setPos(nextX, this.getY(), nextZ);
        this.traveled += this.speed;

        pushPlayersInWall(facing, prevX, prevZ, nextX, nextZ);

        if (this.traveled >= this.maxDistance) {
            this.discard();
        }
    }

    private void pushPlayersInWall(Direction facing, double prevX, double prevZ, double nextX, double nextZ) {
        if (!(this.level() instanceof ServerLevel sl)) return;

        // Must match SpectralWallRenderer's local +X axis (Axis.YP.rotationDegrees(-facing.toYRot()))
        Direction right = facing.getCounterClockWise();
        int width = getWallWidth();
        int height = getWallHeight();
        double halfW = width * 0.5D;

        // Build swept bounding box covering movement delta
        double minX = Math.min(prevX, nextX) - Math.abs(right.getStepX()) * halfW - 0.75D;
        double maxX = Math.max(prevX, nextX) + Math.abs(right.getStepX()) * halfW + 0.75D;
        double minZ = Math.min(prevZ, nextZ) - Math.abs(right.getStepZ()) * halfW - 0.75D;
        double maxZ = Math.max(prevZ, nextZ) + Math.abs(right.getStepZ()) * halfW + 0.75D;
        AABB sweepBox = new AABB(minX, this.getY() - 0.5D, minZ, maxX, this.getY() + height + 0.5D, maxZ);

        List<ServerPlayer> players = sl.getEntitiesOfClass(ServerPlayer.class, sweepBox,
                PandemoniusEntity::isValidTargetPlayer);

        int hx = getHoleX();
        int hy = getHoleY();
        int hw = getHoleW();
        int hh = getHoleH();
        double leniency = 0.15D;

        for (ServerPlayer player : players) {
            Vec3 rel = player.position().subtract(this.position());
            double forwardDist = rel.x * facing.getStepX() + rel.z * facing.getStepZ();
            if (Math.abs(forwardDist) > 0.85D) continue;

            double sidePos = (rel.x * right.getStepX() + rel.z * right.getStepZ()) + halfW;
            double bottomY = player.getY() - this.getY();
            double topY = bottomY + player.getBbHeight();

            if (sidePos < -0.3D || sidePos > width + 0.3D) continue;

            boolean fitsHorizontally = sidePos >= (hx - leniency) && sidePos <= (hx + hw + leniency);
            boolean fitsVertically = bottomY >= (hy - leniency) && topY <= (hy + hh + leniency);

            if (fitsHorizontally && fitsVertically) {
                continue; // Safely passing through the hole!
            }

            // 0 damage pushback toward the entrance
            Vec3 pushVel = new Vec3(facing.getStepX() * 0.65D, 0.14D, facing.getStepZ() * 0.65D);
            player.setDeltaMovement(pushVel);
            player.hurtMarked = true;

            if (player.tickCount % 6 == 0) {
                sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.HOSTILE, 0.7F, 0.7F);
            }
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        int halfW = getWallWidth() / 2 + 2;
        return new AABB(
                this.getX() - halfW, this.getY() - 1, this.getZ() - halfW,
                this.getX() + halfW, this.getY() + getWallHeight() + 1, this.getZ() + halfW
        );
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Facing")) this.entityData.set(FACING_ORDINAL, tag.getInt("Facing"));
        if (tag.contains("Width")) this.entityData.set(WALL_WIDTH, tag.getInt("Width"));
        if (tag.contains("Height")) this.entityData.set(WALL_HEIGHT, tag.getInt("Height"));
        if (tag.contains("HoleX")) this.entityData.set(HOLE_X, tag.getInt("HoleX"));
        if (tag.contains("HoleY")) this.entityData.set(HOLE_Y, tag.getInt("HoleY"));
        if (tag.contains("HoleW")) this.entityData.set(HOLE_W, tag.getInt("HoleW"));
        if (tag.contains("HoleH")) this.entityData.set(HOLE_H, tag.getInt("HoleH"));
        if (tag.contains("Speed")) this.speed = tag.getFloat("Speed");
        if (tag.contains("MaxDist")) this.maxDistance = tag.getFloat("MaxDist");
        if (tag.contains("Traveled")) this.traveled = tag.getFloat("Traveled");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Facing", getFacing().get3DDataValue());
        tag.putInt("Width", getWallWidth());
        tag.putInt("Height", getWallHeight());
        tag.putInt("HoleX", getHoleX());
        tag.putInt("HoleY", getHoleY());
        tag.putInt("HoleW", getHoleW());
        tag.putInt("HoleH", getHoleH());
        tag.putFloat("Speed", this.speed);
        tag.putFloat("MaxDist", this.maxDistance);
        tag.putFloat("Traveled", this.traveled);
    }
}
