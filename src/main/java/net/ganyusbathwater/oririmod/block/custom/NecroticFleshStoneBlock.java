package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Dried Necrotic Flesh Stone: re-hydrates back into fresh Flesh Stone if Scarlet Pus
 * or Blood Water is present within the hydration radius.
 */
public class NecroticFleshStoneBlock extends Block {

    public NecroticFleshStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isAreaLoaded(pos, FleshHydrationHelper.HORIZONTAL_RADIUS)) {
            return;
        }
        if (FleshHydrationHelper.isHydrated(level, pos)) {
            level.setBlock(pos, ModBlocks.FLESH_STONE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
