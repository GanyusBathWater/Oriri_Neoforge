package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sepsis Ore Block: Netherite-tier ore exclusive to Abscess Caves.
 * Requires nearby Scarlet Pus or Blood Water to stay viable; if deprived of liquid,
 * it decays permanently into Necrotic Flesh Stone.
 */
public class SepsisOreBlock extends DropExperienceBlock {

    public SepsisOreBlock(Properties properties) {
        super(UniformInt.of(4, 8), properties);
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
