package net.ganyusbathwater.oririmod.item.custom;

import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Raw Pus Sac: edible item harvested from Pus Sac Bushes.
 * Eating it raw inflicts Scarlet Sickness (escalating via ScarletInfectionManager).
 * Cooking it in a Furnace/Smoker/Campfire produces a safe Cooked Pus Sac.
 */
public class PusSacItem extends Item {

    public PusSacItem(Properties properties) {
        super(properties);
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
