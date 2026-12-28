package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hydrated Flesh Stone: stays fresh while Scarlet Pus or Blood Water is nearby (4-block radius);
 * dries out into Necrotic Flesh Stone when deprived of liquid.
 */
public class FleshStoneBlock extends Block {

    public FleshStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isAreaLoaded(pos, FleshHydrationHelper.HORIZONTAL_RADIUS)) {
            return;
        }
        if (!FleshHydrationHelper.isSustained(level, pos)) {
            level.setBlock(pos, ModBlocks.NECROTIC_FLESH_STONE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
