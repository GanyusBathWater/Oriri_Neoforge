package net.ganyusbathwater.oririmod.item.custom.cosmetic;

import net.minecraft.world.item.Item;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public class EssenceOfDarknessItem extends CosmeticCurioItem {
    public EssenceOfDarknessItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
        return true;
    }
}
