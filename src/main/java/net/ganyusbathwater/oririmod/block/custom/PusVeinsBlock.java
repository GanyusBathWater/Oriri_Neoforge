package net.ganyusbathwater.oririmod.block.custom;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;

/**
 * Pus Veins: glowing root-like multi-face block clinging to Abscess Cave walls, ceilings, and floors.
 */
public class PusVeinsBlock extends MultifaceBlock {

    public static final MapCodec<PusVeinsBlock> CODEC = simpleCodec(PusVeinsBlock::new);
    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public PusVeinsBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MultifaceBlock> codec() {
        return CODEC;
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return this.spreader;
    }
}
