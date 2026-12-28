package net.ganyusbathwater.oririmod.item.custom;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.block.custom.PusSacBushBlock;
import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/**
 * Raw Pus Sac: edible item harvested from Pus Sac Bushes.
 * - Right-clicking Flesh Stone plants a stage-0 Pus Sac Bush (just like Sweet Berries).
 * - Eating it raw inflicts Scarlet Sickness (escalating via ScarletInfectionManager).
 * - Cooking it in a Furnace/Smoker/Campfire produces a safe Cooked Pus Sac.
 */
public class PusSacItem extends Item {

    public PusSacItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        BlockPos placePos = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(context.getClickedFace());

        BlockState belowState = level.getBlockState(placePos.below());
        BlockState targetState = level.getBlockState(placePos);

        if (belowState.is(ModBlocks.FLESH_STONE.get()) && (targetState.isAir() || targetState.canBeReplaced())) {
            BlockState bushState = ModBlocks.PUS_SAC_BUSH.get().defaultBlockState().setValue(PusSacBushBlock.AGE, 0);
            if (!level.isClientSide) {
                level.setBlock(placePos, bushState, Block.UPDATE_ALL);
                level.playSound(null, placePos, SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.BLOCKS,
                        1.0F, 0.85F + level.random.nextFloat() * 0.25F);
                Player player = context.getPlayer();
                level.gameEvent(GameEvent.BLOCK_PLACE, placePos, GameEvent.Context.of(player, bushState));
                if (player == null || !player.getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        ItemStack result = super.finishUsingItem(stack, level, livingEntity);
        if (!level.isClientSide) {
            ScarletInfectionManager.inflictScarletSickness(livingEntity);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.oririmod.pus_sac.raw")
                .withStyle(ChatFormatting.YELLOW));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
