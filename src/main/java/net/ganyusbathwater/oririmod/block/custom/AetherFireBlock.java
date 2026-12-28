package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.events.AetherDamageTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.serialization.MapCodec;

public class AetherFireBlock extends FireBlock {
    public static final MapCodec<AetherFireBlock> CODEC = simpleCodec(AetherFireBlock::new);

    private static final int DAMAGE_INTERVAL_TICKS = 40; // 2 seconds

    public AetherFireBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<FireBlock> codec() {
        return (MapCodec<FireBlock>) (Object) CODEC;
    }

    @Override
    public BlockState updateShape(BlockState state, net.minecraft.core.Direction facing, BlockState facingState, net.minecraft.world.level.LevelAccessor level, BlockPos currentPos, BlockPos facingPos) {
        if (!this.canSurvive(state, level, currentPos)) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }

        BlockState superState = super.updateShape(state, facing, facingState, level, currentPos, facingPos);
        BlockState myState = this.defaultBlockState().setValue(AGE, state.getValue(AGE));

        if (superState.is(net.minecraft.world.level.block.Blocks.FIRE)) {
            for (net.minecraft.world.level.block.state.properties.Property<?> prop : superState.getProperties()) {
                if (myState.hasProperty(prop)) {
                    myState = copyProperty(superState, myState, prop);
                }
            }
        }
        return myState;
    }

    private <T extends Comparable<T>> BlockState copyProperty(BlockState source, BlockState target, net.minecraft.world.level.block.state.properties.Property<T> property) {
        return target.setValue(property, source.getValue(property));
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        AetherDamageTracker.onAetherContact(level, entity, DAMAGE_INTERVAL_TICKS);
        super.entityInside(state, level, pos, entity);
    }
}
