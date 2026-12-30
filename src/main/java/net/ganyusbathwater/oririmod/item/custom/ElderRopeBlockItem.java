package net.ganyusbathwater.oririmod.item.custom;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Custom BlockItem for Elder Rope.
 * Clicking any side (or top/bottom) of an existing Elder Rope while not sneaking
 * automatically feeds the new rope straight down to the bottom of the hanging rope column,
 * making it easy to lower a rope from high cliffs without awkward horizontal placement.
 * Sneak-clicking still allows normal side placement if desired.
 */
public class ElderRopeBlockItem extends BlockItem {

    public ElderRopeBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        if (context.isSecondaryUseActive()) {
            return context;
        }

        Level level = context.getLevel();
        BlockPos clickedPos = context.replacingClickedOnBlock()
                ? context.getClickedPos()
                : context.getClickedPos().relative(context.getClickedFace().getOpposite());

        BlockState clickedState = level.getBlockState(clickedPos);
        if (!clickedState.is(this.getBlock())) {
            return context;
        }

        // Scan straight down the rope column until we find the first non-rope block underneath
        BlockPos.MutableBlockPos scanPos = clickedPos.mutable().move(Direction.DOWN);
        while (level.isInWorldBounds(scanPos) && level.getBlockState(scanPos).is(this.getBlock())) {
            scanPos.move(Direction.DOWN);
        }

        if (level.isInWorldBounds(scanPos) && level.getBlockState(scanPos).canBeReplaced(context)) {
            return BlockPlaceContext.at(context, scanPos.immutable(), Direction.DOWN);
        }

        // Bottom of the rope already hit a solid floor: cancel placement rather than placing sideways
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable("tooltip.oririmod.elder_rope").withStyle(ChatFormatting.GRAY));
    }
}
