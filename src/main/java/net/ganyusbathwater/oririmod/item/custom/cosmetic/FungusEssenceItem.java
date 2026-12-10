package net.ganyusbathwater.oririmod.item.custom.cosmetic;

import net.ganyusbathwater.oririmod.item.component.LizardTailColors;
import net.ganyusbathwater.oririmod.item.component.ModDataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import top.theillusivec4.curios.api.SlotContext;

public class FungusEssenceItem extends CosmeticCurioItem {

    public FungusEssenceItem(Properties properties) {
        super(properties);
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        LivingEntity entity = slotContext.entity();
        if (entity == null || entity.level().isClientSide() || entity.isSpectator()) {
            return;
        }
        // ~1 spore particle every 2 seconds (40 ticks)
        if (entity.level() instanceof ServerLevel sl && entity.getRandom().nextInt(40) == 0) {
            LizardTailColors colors = stack.getOrDefault(
                    ModDataComponents.LIZARD_TAIL_COLORS.get(),
                    LizardTailColors.FUNGUS_DEFAULT);
            int rgb = colors.primary();
            float r = ((rgb >> 16) & 0xFF) / 255.0F;
            float g = ((rgb >> 8) & 0xFF) / 255.0F;
            float b = (rgb & 0xFF) / 255.0F;

            double ox = (entity.getRandom().nextDouble() - 0.5) * 0.7;
            double oz = (entity.getRandom().nextDouble() - 0.5) * 0.7;
            double py = entity.getY() + entity.getBbHeight() + 0.15;

            sl.sendParticles(
                    new DustParticleOptions(new Vector3f(r, g, b), 0.9F),
                    entity.getX() + ox, py, entity.getZ() + oz,
                    1, 0.05, 0.05, 0.05, 0.01);
        }
    }
}
