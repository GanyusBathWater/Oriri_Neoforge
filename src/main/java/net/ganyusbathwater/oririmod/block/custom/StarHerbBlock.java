package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.block.entity.StarHerbBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Star Herb flower: renders its base night-petal cross model in the chunk mesh (star_herb.png)
 * and pairs with StarHerbBlockEntityRenderer for a pulsing emissive starlight overlay (star_herb_emissive.png).
 */
public class StarHerbBlock extends FlowerBlock implements EntityBlock {

    public StarHerbBlock(SuspiciousStewEffects stewEffects, Properties properties) {
        super(stewEffects, properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StarHerbBlockEntity(pos, state);
    }
}
