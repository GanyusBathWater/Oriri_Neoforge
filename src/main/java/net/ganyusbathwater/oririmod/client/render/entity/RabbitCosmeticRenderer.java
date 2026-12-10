package net.ganyusbathwater.oririmod.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.model.RabbitCosmeticModel;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticRenderer;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.RabbitCosmeticAnimatable;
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

public class RabbitCosmeticRenderer extends AbstractPlayerCosmeticRenderer<RabbitCosmeticAnimatable> {

    public static final ResourceLocation PRIMARY_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/rabbit_essence_primary.png");
    public static final ResourceLocation SECONDARY_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/rabbit_essence_secondary.png");

    public RabbitCosmeticRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new RabbitCosmeticModel(), RabbitCosmeticAnimatable.INSTANCE, true);
        this.addRenderLayer(new RabbitColorLayer(this, PRIMARY_TEXTURE, true));
        this.addRenderLayer(new RabbitColorLayer(this, SECONDARY_TEXTURE, false));
    }

    public LizardTailColors getRabbitColors() {
        if (this.currentEntity instanceof Player player) {
            return CuriosApi.getCuriosInventory(player).map(inv ->
                    inv.findFirstCurio(ModItems.MAGICAL_CARROT.get()).map(slotResult -> {
                        ItemStack stack = slotResult.stack();
                        return stack.getOrDefault(ModDataComponents.LIZARD_TAIL_COLORS.get(), LizardTailColors.RABBIT_DEFAULT);
                    }).orElse(LizardTailColors.RABBIT_DEFAULT)
            ).orElse(LizardTailColors.RABBIT_DEFAULT);
        }
        return LizardTailColors.RABBIT_DEFAULT;
    }

    @Override
    public Color getRenderColor(RabbitCosmeticAnimatable animatable, float partialTick, int packedLight) {
        // Base texture (rabbit_essence_base.png) must NOT be dyed
        return Color.WHITE;
    }

    private static class RabbitColorLayer extends GeoRenderLayer<RabbitCosmeticAnimatable> {
        private final RabbitCosmeticRenderer cosmeticRenderer;
        private final ResourceLocation texture;
        private final boolean isPrimary;

        public RabbitColorLayer(RabbitCosmeticRenderer renderer, ResourceLocation texture, boolean isPrimary) {
            super(renderer);
            this.cosmeticRenderer = renderer;
            this.texture = texture;
            this.isPrimary = isPrimary;
        }

        @Override
        public void render(PoseStack poseStack, RabbitCosmeticAnimatable animatable, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            LizardTailColors colors = cosmeticRenderer.getRabbitColors();
            int rgb = isPrimary ? colors.primary() : colors.secondary();
            int color = rgb | 0xFF000000;

            RenderType tintedRender = RenderType.entityCutoutNoCull(texture);
            VertexConsumer tintedBuffer = bufferSource.getBuffer(tintedRender);

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable,
                    tintedRender, tintedBuffer, partialTick, packedLight, packedOverlay, color);
        }
    }
}
