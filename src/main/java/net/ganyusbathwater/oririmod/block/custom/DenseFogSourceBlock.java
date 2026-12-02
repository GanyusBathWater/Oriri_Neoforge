package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Creative invisible technical block that emits a deep, nearly opaque billowing sea-of-clouds
 * fog blanket ({@code ~92-98%} opacity, {@code 8-16} blocks tall, wide {@code 14-34} block radius)
 * ideal for submerging crater dungeon floors and deep abysses without hurting FPS.
 * <p>
 * Runs inside the exact same single-pass GPU heightfield raymarcher as normal ground fog via the
 * spare {@code Sampler3.a} channel (zero extra draw calls or texture fetches) and converts cleanly
 * into chunk-attached {@link net.ganyusbathwater.oririmod.world.fog.FogAnchor}s during worldgen.
 */
public class DenseFogSourceBlock extends FogSourceBlock {

    public DenseFogSourceBlock(Properties properties) {
        super(properties);
    }

    /**
     * Wide horizontal spread radius (blocks) for density 1..5 so large crater floors only need a handful of blocks.
     */
    public static float getDenseRadiusForDensity(int density) {
        return 9.0F + density * 5.0F; // 14 .. 34 blocks
    }

    /**
     * Deep abyssal sea-of-clouds height above the floor (blocks) for density 1..5.
     */
    public static float getDenseHeightForDensity(int density) {
        return 6.0F + density * 2.0F; // 8 .. 16 blocks tall
    }

    /**
     * High optical density weight (0..1) for density 1..5.
     */
    public static float getDenseAlphaForDensity(int density) {
        return 0.62F + density * 0.075F; // 0.695 .. 0.995
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!player.isCreative()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            FogColor nextColor = state.getValue(COLOR).next();
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(COLOR, nextColor), Block.UPDATE_CLIENTS);
                player.displayClientMessage(
                        Component.translatable("message.oririmod.fog_source.color",
                                Component.translatable("color.oririmod.fog." + nextColor.getSerializedName())
                                        .withStyle(nextColor.chatColor)),
                        true);
            }
        } else {
            int nextDensity = state.getValue(DENSITY) >= MAX_DENSITY ? MIN_DENSITY : state.getValue(DENSITY) + 1;
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(DENSITY, nextDensity), Block.UPDATE_CLIENTS);
                int radius = Math.round(getDenseRadiusForDensity(nextDensity));
                int height = Math.round(getDenseHeightForDensity(nextDensity));
                player.displayClientMessage(
                        Component.translatable("message.oririmod.dense_fog_source.density",
                                nextDensity, MAX_DENSITY, radius, height),
                        true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (context.isHoldingItem(ModBlocks.DENSE_FOG_SOURCE.asItem())
                || context.isHoldingItem(ModBlocks.FOG_SOURCE.asItem())
                || context.isHoldingItem(ModBlocks.VOLUME_FOG_SOURCE.asItem()))
                ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext useContext) {
        return !useContext.getItemInHand().is(ModBlocks.DENSE_FOG_SOURCE.asItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.oririmod.dense_fog_source.line1").withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.oririmod.dense_fog_source.line2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
