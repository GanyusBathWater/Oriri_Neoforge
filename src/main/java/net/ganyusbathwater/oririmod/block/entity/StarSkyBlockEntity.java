package net.ganyusbathwater.oririmod.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Non-ticking BlockEntity backing {@link net.ganyusbathwater.oririmod.block.custom.StarSkyBlock}.
 * Zero server/client tick overhead; exists purely to anchor the 3-layer parallax BlockEntityRenderer.
 */
public class StarSkyBlockEntity extends BlockEntity {

    public StarSkyBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STAR_SKY_BE.get(), pos, state);
    }
}
