package net.ganyusbathwater.oririmod.item.custom.consumable;

import net.ganyusbathwater.oririmod.item.ModFoods;
import net.ganyusbathwater.oririmod.util.TooltipHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class CalciumCurrant extends Item {

    public CalciumCurrant(Properties settings) {
        super(settings.food(ModFoods.CALCIUM_CURRANT));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!level.isClientSide() && user instanceof Player player) {
            PermanentConsumableManager.tryGrantOnce(player, PermanentConsumableManager.PermanentFood.CALCIUM_CURRANT);
        }
        return super.finishUsingItem(stack, level, user);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        TooltipHelper.addLore(tooltipComponents, "tooltip.oririmod.calcium_currant.lore");
        if (context.level() != null && context.level().isClientSide()) {
            boolean claimed = PermanentConsumableManager.hasClaimedOnClient(PermanentConsumableManager.PermanentFood.CALCIUM_CURRANT);
            TooltipHelper.addConsumableStatus(tooltipComponents, claimed, "tooltip.oririmod.calcium_currant.uneaten");
        }
    }
}
