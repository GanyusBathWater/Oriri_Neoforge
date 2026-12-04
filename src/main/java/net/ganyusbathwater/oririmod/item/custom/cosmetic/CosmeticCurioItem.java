package net.ganyusbathwater.oririmod.item.custom.cosmetic;

import net.ganyusbathwater.oririmod.util.TooltipHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.List;

/**
 * Base class for cosmetic Curio items that renders their {@code <descriptionId>.lore} tooltip when present.
 */
public class CosmeticCurioItem extends Item implements ICurioItem {
    public CosmeticCurioItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String loreKey = this.getDescriptionId() + ".lore";
        if (Language.getInstance().has(loreKey)) {
            TooltipHelper.addLore(tooltipComponents, loreKey);
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
