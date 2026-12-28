package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.events.AetherDamageTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.state.BlockState;

public class AetherMagmaBlock extends MagmaBlock {
    private static final int DAMAGE_INTERVAL_TICKS = 40; // 2 seconds

    public AetherMagmaBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        AetherDamageTracker.onAetherContact(level, entity, DAMAGE_INTERVAL_TICKS);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
    }
}
