package net.ganyusbathwater.oririmod.fluid.custom;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * Scarlet Pus - A glowing, water-viscous, non-infinite virulent liquid.
 * - Mixes with Lava identically to Blood Water (Obsidian / Cobbled Scarlet Deepslate / Scarlet Stone).
 * - Mixes with Water into Pus Sludge, and with Blood Water into Blood Sludge (via LiquidBlockMixin).
 */
public abstract class ScarletPusFlowingFluid extends BaseFlowingFluid {

    protected ScarletPusFlowingFluid(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean canConvertToSource(Level level) {
        return false;
    }

    @Override
    public void tick(Level level, BlockPos pos, FluidState state) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            if (tryScarletPusLavaMix(serverLevel, pos)) {
                return;
            }
        }
        super.tick(level, pos, state);
    }

    @Override
    protected void spreadTo(LevelAccessor level, BlockPos pos, BlockState blockState, Direction direction,
            FluidState fluidState) {
        FluidState targetFs = blockState.getFluidState();
        if (targetFs.is(FluidTags.LAVA)) {
            if (!level.isClientSide()) {
                BlockState result = targetFs.isSource()
                        ? Blocks.OBSIDIAN.defaultBlockState()
                        : ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState();
                level.setBlock(pos, EventHooks.fireFluidPlaceBlockEvent(level, pos, pos, result), 3);
                level.levelEvent(1501, pos, 0);
            }
            return;
        }
        super.spreadTo(level, pos, blockState, direction, fluidState);
    }

    private static boolean tryScarletPusLavaMix(ServerLevel level, BlockPos pusPos) {
        for (Direction dir : Direction.values()) {
            BlockPos otherPos = pusPos.relative(dir);
            FluidState otherFs = level.getFluidState(otherPos);
            if (!otherFs.is(FluidTags.LAVA)) {
                continue;
            }
            if (dir == Direction.UP) {
                BlockState result = ModBlocks.SCARLET_STONE.get().defaultBlockState();
                level.setBlock(pusPos, EventHooks.fireFluidPlaceBlockEvent(level, pusPos, otherPos, result), 3);
                level.levelEvent(1501, pusPos, 0);
                return true;
            } else {
                BlockState result = otherFs.isSource()
                        ? Blocks.OBSIDIAN.defaultBlockState()
                        : ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState();
                level.setBlock(otherPos, EventHooks.fireFluidPlaceBlockEvent(level, otherPos, pusPos, result), 3);
                level.levelEvent(1501, otherPos, 0);
                return false;
            }
        }
        return false;
    }

    public static final class Source extends ScarletPusFlowingFluid {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }
    }

    public static final class Flowing extends ScarletPusFlowingFluid {
        public Flowing(Properties properties) {
            super(properties);
            registerDefaultState(getStateDefinition().any().setValue(LEVEL, 7));
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }
    }
}
