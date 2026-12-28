package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.entity.custom.AbscessHeartEntity;
import net.ganyusbathwater.oririmod.entity.custom.PusMineEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Reinforced Core Membrane shielding the Abscess Heart miniboss between damage phases.
 * Blocks all projectiles (inherited from PurulentMembraneBlock) and repels players away
 * while letting the Abscess Heart and its launched Pus Mines pass cleanly.
 */
public class CoreMembraneBlock extends PurulentMembraneBlock {

    public CoreMembraneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ecc && ecc.getEntity() != null) {
            Entity entity = ecc.getEntity();
            if (entity instanceof AbscessHeartEntity || entity instanceof PusMineEntity) {
                return Shapes.empty();
            }
            if (entity instanceof Projectile) {
                return super.getCollisionShape(state, level, pos, context);
            }
        }
        // Keep slightly open so players contact entityInside and get forcefully pushed back
        return Shapes.empty();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof AbscessHeartEntity || entity instanceof PusMineEntity) {
            return;
        }
        if (entity instanceof Projectile) {
            super.entityInside(state, level, pos, entity);
            return;
        }
        if (entity instanceof Player player && (player.isSpectator() || player.isCreative())) {
            return;
        }

        // Push entity firmly outward away from the membrane shell
        Vec3 blockCenter = Vec3.atCenterOf(pos);
        Vec3 away = entity.position().subtract(blockCenter);
        Vec3 horiz = new Vec3(away.x, 0.0D, away.z);
        if (horiz.lengthSqr() < 1.0E-4D) {
            horiz = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            horiz = horiz.normalize();
        }

        entity.setDeltaMovement(horiz.x * 0.72D, Math.max(entity.getDeltaMovement().y, 0.24D), horiz.z * 0.72D);
        entity.hurtMarked = true;

        if (!level.isClientSide && entity.tickCount % 6 == 0) {
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(PUS_SPLASH, entity.getX(), entity.getY() + 0.8D, entity.getZ(), 8, 0.25, 0.25, 0.25, 0.06);
            }
            level.playSound(null, pos, SoundEvents.SLIME_JUMP, SoundSource.BLOCKS, 0.85F, 0.75F);
        }
    }
}
