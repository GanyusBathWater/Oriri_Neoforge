package net.ganyusbathwater.oririmod.entity;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Temporary escape portal spawned during Pandemonius's phase transition.
 * Teleports players from the boss pedestal back to the elevated arena entrance.
 */
public class ArenaEscapePortalEntity extends Entity {

    private static final EntityDataAccessor<Integer> FACING_ORDINAL =
            SynchedEntityData.defineId(ArenaEscapePortalEntity.class, EntityDataSerializers.INT);

    private Vec3 destination = Vec3.ZERO;

    public ArenaEscapePortalEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FACING_ORDINAL, Direction.NORTH.get3DDataValue());
    }

    public Direction getPortalFacing() {
        Direction dir = Direction.from3DDataValue(this.entityData.get(FACING_ORDINAL));
        return dir.getAxis().isHorizontal() ? dir : Direction.NORTH;
    }

    public void setPortalFacing(Direction facing) {
        if (facing.getAxis().isHorizontal()) {
            this.entityData.set(FACING_ORDINAL, facing.get3DDataValue());
        }
    }

    public void setDestination(Vec3 destination) {
        this.destination = destination;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.tickCount % 3 == 0) {
                this.level().addParticle(
                        this.random.nextBoolean() ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 1.4D,
                        this.getY() + 0.2D + this.random.nextDouble() * 2.2D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 1.4D,
                        0.0D, 0.04D, 0.0D);
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel sl)) return;
        if (this.tickCount > 220) {
            this.discard();
            return;
        }
        if (this.destination.equals(Vec3.ZERO)) return;

        List<ServerPlayer> players = sl.getEntitiesOfClass(ServerPlayer.class,
                this.getBoundingBox().inflate(0.5D),
                p -> p.isAlive() && !p.isSpectator());

        for (ServerPlayer player : players) {
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.teleportTo(sl, this.destination.x, this.destination.y, this.destination.z,
                    player.getYRot(), player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.hurtMarked = true;
            sl.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
            sl.sendParticles(ParticleTypes.PORTAL,
                    this.destination.x, this.destination.y + 1.0D, this.destination.z,
                    20, 0.4D, 0.8D, 0.4D, 0.1D);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("DestX")) {
            this.destination = new Vec3(tag.getDouble("DestX"), tag.getDouble("DestY"), tag.getDouble("DestZ"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("DestX", this.destination.x);
        tag.putDouble("DestY", this.destination.y);
        tag.putDouble("DestZ", this.destination.z);
    }
}
