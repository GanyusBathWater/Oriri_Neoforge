package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniaCrystalEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Hitbox-only renderer for PandemoniaCrystalEntity; visuals are rendered by PandemoniaRenderer.
 */
public class PandemoniaCrystalRenderer extends EntityRenderer<PandemoniaCrystalEntity> {

    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_main.png");

    public PandemoniaCrystalRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(PandemoniaCrystalEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(PandemoniaCrystalEntity entity) {
        return TEX;
    }
}
