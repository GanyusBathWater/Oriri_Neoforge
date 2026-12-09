package net.ganyusbathwater.oririmod.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.model.FelineCosmeticModel;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticRenderer;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.FelineCosmeticAnimatable;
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

public class FelineCosmeticRenderer extends AbstractPlayerCosmeticRenderer<FelineCosmeticAnimatable> {

    public static final ResourceLocation PRIMARY_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/feline_essence_primary.png");
    public static final ResourceLocation SECONDARY_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/feline_essence_secondary.png");

    public FelineCosmeticRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new FelineCosmeticModel(), FelineCosmeticAnimatable.INSTANCE, true);
        this.addRenderLayer(new FelineColorLayer(this, PRIMARY_TEXTURE, true));
        this.addRenderLayer(new FelineColorLayer(this, SECONDARY_TEXTURE, false));
    }

    public LizardTailColors getFelineColors() {
        if (this.currentEntity instanceof Player player) {
            return CuriosApi.getCuriosInventory(player).map(inv ->
                    inv.findFirstCurio(ModItems.FELINE_ESSENCE.get()).map(slotResult -> {
                        ItemStack stack = slotResult.stack();
                        return stack.getOrDefault(ModDataComponents.LIZARD_TAIL_COLORS.get(), LizardTailColors.FELINE_DEFAULT);
                    }).orElse(LizardTailColors.FELINE_DEFAULT)
            ).orElse(LizardTailColors.FELINE_DEFAULT);
        }
        return LizardTailColors.FELINE_DEFAULT;
    }

    @Override
    public Color getRenderColor(FelineCosmeticAnimatable animatable, float partialTick, int packedLight) {
        // Base texture (feline_essence_base.png) must NOT be colored
        return Color.WHITE;
    }

    private static class FelineColorLayer extends GeoRenderLayer<FelineCosmeticAnimatable> {
        private final FelineCosmeticRenderer cosmeticRenderer;
        private final ResourceLocation texture;
        private final boolean isPrimary;

        public FelineColorLayer(FelineCosmeticRenderer renderer, ResourceLocation texture, boolean isPrimary) {
            super(renderer);
            this.cosmeticRenderer = renderer;
            this.texture = texture;
            this.isPrimary = isPrimary;
        }

        @Override
        public void render(PoseStack poseStack, FelineCosmeticAnimatable animatable, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            LizardTailColors colors = cosmeticRenderer.getFelineColors();
            int rgb = isPrimary ? colors.primary() : colors.secondary();
            int color = rgb | 0xFF000000;

            RenderType tintedRender = RenderType.entityCutoutNoCull(texture);
            VertexConsumer tintedBuffer = bufferSource.getBuffer(tintedRender);

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable,
                    tintedRender, tintedBuffer, partialTick, packedLight, packedOverlay, color);
        }
    }
}
