package net.ganyusbathwater.oririmod.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lightweight non-ticking BlockEntity driving the client-side pulsing night-sky glow
 * on Star Herb (and Potted Star Herb).
 */
public class StarHerbBlockEntity extends BlockEntity {

    public StarHerbBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STAR_HERB_BE.get(), pos, state);
    }
}
