package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.block.entity.StarHerbBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Potted Star Herb variant that also carries StarHerbBlockEntity for the pulsing night-sky starlight glow.
 */
public class PottedStarHerbBlock extends FlowerPotBlock implements EntityBlock {

    public PottedStarHerbBlock(@Nullable Supplier<FlowerPotBlock> emptyPot, Supplier<? extends Block> flower, Properties properties) {
        super(emptyPot, flower, properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StarHerbBlockEntity(pos, state);
    }
}
