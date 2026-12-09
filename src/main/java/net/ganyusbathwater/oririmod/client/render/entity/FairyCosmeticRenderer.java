package net.ganyusbathwater.oririmod.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.model.FairyCosmeticModel;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticRenderer;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.FairyCosmeticAnimatable;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.item.component.LizardTailColors;
import net.ganyusbathwater.oririmod.item.component.ModDataComponents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.Color;
import top.theillusivec4.curios.api.CuriosApi;

public class FairyCosmeticRenderer extends AbstractPlayerCosmeticRenderer<FairyCosmeticAnimatable> {

    public static final ResourceLocation SECONDARY_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/fairy_wings_essence_secondary.png");

    public FairyCosmeticRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new FairyCosmeticModel(), FairyCosmeticAnimatable.INSTANCE, true);
        this.addRenderLayer(new FairySecondaryLayer(this));
    }

    public LizardTailColors getFairyColors() {
        if (this.currentEntity instanceof Player player) {
            return CuriosApi.getCuriosInventory(player).map(inv ->
                    inv.findFirstCurio(ModItems.FAIRY_ESSENCE.get()).map(slotResult -> {
                        ItemStack stack = slotResult.stack();
                        return stack.getOrDefault(ModDataComponents.LIZARD_TAIL_COLORS.get(), LizardTailColors.FAIRY_DEFAULT);
                    }).orElse(LizardTailColors.FAIRY_DEFAULT)
            ).orElse(LizardTailColors.FAIRY_DEFAULT);
        }
        return LizardTailColors.FAIRY_DEFAULT;
    }

    @Override
    public RenderType getRenderType(FairyCosmeticAnimatable animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public Color getRenderColor(FairyCosmeticAnimatable animatable, float partialTick, int packedLight) {
        return Color.ofOpaque(getFairyColors().primary());
    }

    private static class FairySecondaryLayer extends GeoRenderLayer<FairyCosmeticAnimatable> {
        private final FairyCosmeticRenderer cosmeticRenderer;

        public FairySecondaryLayer(FairyCosmeticRenderer renderer) {
            super(renderer);
            this.cosmeticRenderer = renderer;
        }

        @Override
        public void render(PoseStack poseStack, FairyCosmeticAnimatable animatable, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            int secondary = cosmeticRenderer.getFairyColors().secondary();
            int color = secondary | 0xFF000000;

            RenderType tintedRender = RenderType.entityTranslucent(SECONDARY_TEXTURE);
            VertexConsumer tintedBuffer = bufferSource.getBuffer(tintedRender);

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable,
                    tintedRender, tintedBuffer, partialTick, packedLight, packedOverlay, color);
        }
    }
}
