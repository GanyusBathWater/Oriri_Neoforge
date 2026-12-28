package net.ganyusbathwater.oririmod.entity.ai;

import net.ganyusbathwater.oririmod.block.custom.AetherFireBlock;
import net.ganyusbathwater.oririmod.block.custom.AetherLiquidBlock;
import net.ganyusbathwater.oririmod.block.custom.AetherMagmaBlock;
import net.ganyusbathwater.oririmod.block.custom.PurulentMembraneBlock;
import net.ganyusbathwater.oririmod.block.custom.ScarletToothLeavesBlock;
import net.ganyusbathwater.oririmod.block.custom.SolQuicksandBlock;
import net.ganyusbathwater.oririmod.fluid.custom.ScarletPusBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * Custom ground path navigation for all Noxus mobs and bosses.
 * Strongly penalizes water, fluids, and any vanilla/modded slowing or hazardous blocks
 * so Noxus entities route around obstacles along the fastest dry walkable path instead
 * of blindly walking straight into water, cobwebs, soul sand, mud, quicksand, etc.
 */
public class NoxusPathNavigation extends GroundPathNavigation {

    public NoxusPathNavigation(Mob mob, Level level) {
        super(mob, level);
        this.setCanFloat(true);
    }

    /**
     * Configures high pathfinding malus values so the mob strongly prefers dry,
     * unobstructed walkable paths, while still allowing it to escape if pushed into water
     * or surrounded on all sides.
     */
    public static void applyPathfindingMalus(Mob mob) {
        mob.setPathfindingMalus(PathType.WATER, 32.0F);
        mob.setPathfindingMalus(PathType.WATER_BORDER, 16.0F);
        mob.setPathfindingMalus(PathType.STICKY_HONEY, 28.0F);
        mob.setPathfindingMalus(PathType.DANGER_POWDER_SNOW, 28.0F);
        mob.setPathfindingMalus(PathType.POWDER_SNOW, 28.0F);
        mob.setPathfindingMalus(PathType.DANGER_OTHER, 32.0F);
        mob.setPathfindingMalus(PathType.DAMAGE_OTHER, 48.0F);
        mob.setPathfindingMalus(PathType.DANGER_FIRE, 24.0F);
        mob.setPathfindingMalus(PathType.DAMAGE_FIRE, 48.0F);
        mob.setPathfindingMalus(PathType.LAVA, -1.0F);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new NoxusWalkNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    public static class NoxusWalkNodeEvaluator extends WalkNodeEvaluator {

        @Override
        public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            PathType baseType = super.getPathType(context, x, y, z);
            if (baseType == PathType.BLOCKED || baseType == PathType.LAVA || baseType == PathType.UNPASSABLE_RAIL) {
                return baseType;
            }

            BlockPos pos = new BlockPos(x, y, z);
            BlockState atState = context.getBlockState(pos);
            PathType insideOverride = classifyBodyBlock(atState);
            if (insideOverride != null) {
                return insideOverride;
            }

            // Also inspect the block directly underfoot for slowing/damaging floors
            BlockState belowState = context.getBlockState(pos.below());
            PathType floorOverride = classifyFloorBlock(belowState);
            if (floorOverride != null) {
                return floorOverride;
            }

            return baseType;
        }

        private static PathType classifyBodyBlock(BlockState state) {
            Block block = state.getBlock();
            if (block instanceof AetherLiquidBlock || block instanceof AetherFireBlock || block instanceof ScarletPusBlock) {
                return PathType.DAMAGE_OTHER;
            }
            if (state.is(Blocks.COBWEB)
                    || state.is(Blocks.SWEET_BERRY_BUSH)
                    || state.is(Blocks.POWDER_SNOW)
                    || block instanceof SolQuicksandBlock
                    || block instanceof PurulentMembraneBlock
                    || block instanceof ScarletToothLeavesBlock) {
                return PathType.STICKY_HONEY;
            }
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty()) {
                return PathType.WATER;
            }
            return null;
        }

        private static PathType classifyFloorBlock(BlockState state) {
            Block block = state.getBlock();
            if (block instanceof AetherMagmaBlock || block instanceof AetherLiquidBlock || block instanceof ScarletPusBlock) {
                return PathType.DAMAGE_OTHER;
            }
            if (state.is(Blocks.SOUL_SAND)
                    || state.is(Blocks.HONEY_BLOCK)
                    || state.is(Blocks.MUD)
                    || block instanceof SolQuicksandBlock) {
                return PathType.STICKY_HONEY;
            }
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty()) {
                return PathType.WATER;
            }
            return null;
        }
    }
}
