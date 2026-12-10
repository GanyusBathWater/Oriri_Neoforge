package net.ganyusbathwater.oririmod.item.custom.cosmetic;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import top.theillusivec4.curios.api.SlotContext;

public class ArachneEssenceItem extends CosmeticCurioItem {

    public static final float HEIGHT_OFFSET_BLOCKS = 2.0F / 16.0F; // +2 Blockbench units = +0.125 blocks
    public static final int DEFAULT_COLOR = 0x1D1D21; // Black default clothes color

    public ArachneEssenceItem(Properties properties) {
        super(properties);
    }

    public static int getColor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return DEFAULT_COLOR;
        DyedItemColor dyedColor = stack.get(DataComponents.DYED_COLOR);
        if (dyedColor != null) {
            return dyedColor.rgb();
        }
        return DEFAULT_COLOR;
    }

    @Override
    public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
        super.onEquip(slotContext, prevStack, stack);
        if (slotContext.entity() != null) {
            slotContext.entity().refreshDimensions();
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (slotContext.entity() != null) {
            slotContext.entity().refreshDimensions();
        }
    }
}
