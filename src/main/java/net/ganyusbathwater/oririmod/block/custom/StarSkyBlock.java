package net.ganyusbathwater.oririmod.block.custom;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.block.entity.StarSkyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A decorative cosmic block that displays a seamless, End-Portal-inspired 3-layer
 * pseudo-3D star sky across exposed faces.
 * <p>
 * Uses {@link RenderShape#MODEL} so the solid deep-cosmos base cube is chunk-baked
 * (handling shadows, breaking particles, inventory rendering, and distant LOD cleanly),
 * while {@link StarSkyBlockEntity} drives the lightweight 3-layer parallax overlay.
 */
public class StarSkyBlock extends BaseEntityBlock {

    public static final MapCodec<StarSkyBlock> CODEC = simpleCodec(StarSkyBlock::new);

    public StarSkyBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StarSkyBlockEntity(pos, state);
    }
}
