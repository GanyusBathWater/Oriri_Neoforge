package net.ganyusbathwater.oririmod.client.render.entity;

import net.ganyusbathwater.oririmod.client.render.entity.model.WardenCosmeticModel;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticRenderer;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.WardenCosmeticAnimatable;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.util.Color;

public class WardenCosmeticRenderer extends AbstractPlayerCosmeticRenderer<WardenCosmeticAnimatable> {

    public WardenCosmeticRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new WardenCosmeticModel(), WardenCosmeticAnimatable.INSTANCE, true);
    }

    @Override
    public Color getRenderColor(WardenCosmeticAnimatable animatable, float partialTick, int packedLight) {
        return Color.WHITE;
    }
}
