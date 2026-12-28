package net.ganyusbathwater.oririmod.block.custom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * Purulent Membrane: slim glass-pane-like walk-through biological curtain
 * spanning floor-to-ceiling inside Abscess Caves with gentle sticky resistance.
 * Players and mobs can walk through it, while projectiles collide with and are blocked by it.
 */
public class PurulentMembraneBlock extends IronBarsBlock {

    protected static final DustParticleOptions PUS_SPLASH =
            new DustParticleOptions(new Vector3f(0.92F, 0.82F, 0.20F), 1.0F);

    public PurulentMembraneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Projectile) {
            return super.getCollisionShape(state, level, pos, context);
        }
        return Shapes.empty();
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        super.onProjectileHit(level, state, hit, projectile);
        if (!level.isClientSide) {
            Vec3 loc = hit.getLocation();
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(PUS_SPLASH, loc.x, loc.y, loc.z, 6, 0.15, 0.15, 0.15, 0.04);
            }
            level.playSound(null, hit.getBlockPos(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.7F, 1.15F);
            projectile.setDeltaMovement(Vec3.ZERO);
            if (!(projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow)) {
                projectile.discard();
            }
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof Projectile projectile) {
            if (!level.isClientSide) {
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(PUS_SPLASH, entity.getX(), entity.getY(), entity.getZ(), 5, 0.12, 0.12, 0.12, 0.03);
                }
                level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.65F, 1.15F);
                projectile.setDeltaMovement(Vec3.ZERO);
                projectile.discard();
            }
            return;
        }
        entity.makeStuckInBlock(state, new Vec3(0.78D, 0.85D, 0.78D));
    }
}
