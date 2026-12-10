package net.ganyusbathwater.oririmod.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.model.ArachneCosmeticModel;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticRenderer;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.ArachneCosmeticAnimatable;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.item.custom.cosmetic.ArachneEssenceItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.Color;
import top.theillusivec4.curios.api.CuriosApi;

public class ArachneCosmeticRenderer extends AbstractPlayerCosmeticRenderer<ArachneCosmeticAnimatable> {

    public static final ResourceLocation CLOTHES_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/rex_aranea_clothes.png");

    public ArachneCosmeticRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new ArachneCosmeticModel(), ArachneCosmeticAnimatable.INSTANCE, true);
        this.addRenderLayer(new ArachneClothesLayer(this));
    }

    public int getClothesColor() {
        if (this.currentEntity instanceof Player player) {
            return CuriosApi.getCuriosInventory(player).map(inv ->
                    inv.findFirstCurio(ModItems.ARACHNE_ESSENCE.get())
                            .map(slotResult -> ArachneEssenceItem.getColor(slotResult.stack()))
                            .orElse(ArachneEssenceItem.DEFAULT_COLOR)
            ).orElse(ArachneEssenceItem.DEFAULT_COLOR);
        }
        return ArachneEssenceItem.DEFAULT_COLOR;
    }

    @Override
    public Color getRenderColor(ArachneCosmeticAnimatable animatable, float partialTick, int packedLight) {
        // Base spider texture (rex_aranea.png) is not dyed
        return Color.WHITE;
    }

    private static class ArachneClothesLayer extends GeoRenderLayer<ArachneCosmeticAnimatable> {
        private final ArachneCosmeticRenderer cosmeticRenderer;

        public ArachneClothesLayer(ArachneCosmeticRenderer renderer) {
            super(renderer);
            this.cosmeticRenderer = renderer;
        }

        @Override
        public void render(PoseStack poseStack, ArachneCosmeticAnimatable animatable, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            int color = cosmeticRenderer.getClothesColor() | 0xFF000000;
            RenderType tintedRender = RenderType.entityCutoutNoCull(CLOTHES_TEXTURE);
            VertexConsumer tintedBuffer = bufferSource.getBuffer(tintedRender);

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable,
                    tintedRender, tintedBuffer, partialTick, packedLight, packedOverlay, color);
        }
    }
}
