package net.ganyusbathwater.oririmod.block.custom;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.block.entity.EmissiveClockerBlockEntity;
import net.ganyusbathwater.oririmod.block.entity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class EmissiveClockerBlock extends BaseEntityBlock {
    public static final MapCodec<EmissiveClockerBlock> CODEC = simpleCodec(EmissiveClockerBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty EMIT_LIGHT = BooleanProperty.create("emit_light");

    public EmissiveClockerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false)
                .setValue(EMIT_LIGHT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, EMIT_LIGHT);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EmissiveClockerBlockEntity(pos, state);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof EmissiveClockerBlockEntity clocker) {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, 
                        new net.ganyusbathwater.oririmod.network.packet.OpenClockerScreenPayload(
                            pos, 
                            clocker.getMode().ordinal(), 
                            clocker.getDelay(), 
                            clocker.getTimeOn(), 
                            clocker.getTimeOff(), 
                            clocker.isUseSeconds(),
                            state.getValue(EMIT_LIGHT)
                        )
                    );
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        if (!state.getValue(LIT)) {
            return 0;
        }
        // direction is from the querying neighbor toward this block, so direction == FACING
        // means the neighbor is on the input side (FACING.getOpposite()).
        return direction == state.getValue(FACING) ? 0 : 15;
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    @Override
    public boolean shouldCheckWeakPower(BlockState state, SignalGetter level, BlockPos pos, Direction side) {
        // Prevent strong power from passing straight through an unlit Emissive Clocker to the next one
        return false;
    }

    public static void updateOutputNeighbors(Level level, BlockPos pos, BlockState state) {
        Direction inputSide = state.getValue(FACING).getOpposite();
        Block block = state.getBlock();
        for (Direction dir : Direction.values()) {
            if (dir != inputSide) {
                BlockPos neighborPos = pos.relative(dir);
                // Non-conductors (dust, repeaters, lamps, other clockers) were already notified by setBlock(..., 3).
                // Only solid conductors need their own neighbors notified for strong power (getDirectSignal).
                if (level.getBlockState(neighborPos).isRedstoneConductor(level, neighborPos)) {
                    level.updateNeighborsAt(neighborPos, block);
                }
            }
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        if (!level.isClientSide) {
            Direction inputDir = state.getValue(FACING).getOpposite();
            BlockPos inputPos = pos.relative(inputDir);
            // Fast-path: ignore direct neighbor updates from the 5 output faces
            if (!fromPos.equals(inputPos) && fromPos.distManhattan(pos) == 1) {
                return;
            }
            boolean isPowered = level.getSignal(inputPos, inputDir) > 0;
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof EmissiveClockerBlockEntity clocker) {
                clocker.onNeighborUpdate(isPowered);
            }
        }
    }

    public boolean isReceivingPower(Level level, BlockPos pos, BlockState state) {
        Direction inputDirection = state.getValue(FACING).getOpposite();
        BlockPos inputPos = pos.relative(inputDirection);
        return level.getSignal(inputPos, inputDirection) > 0;
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof EmissiveClockerBlockEntity clocker) {
            clocker.onScheduledTick();
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide && state.getValue(LIT)) {
                updateOutputNeighbors(level, pos, state);
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        if (!state.is(oldState.getBlock())) {
            if (!level.isClientSide) {
                boolean isPowered = isReceivingPower(level, pos, state);
                BlockEntity entity = level.getBlockEntity(pos);
                if (entity instanceof EmissiveClockerBlockEntity clocker) {
                    clocker.onNeighborUpdate(isPowered);
                }
            }
        }
    }
}
