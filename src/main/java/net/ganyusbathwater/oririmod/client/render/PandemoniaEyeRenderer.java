package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniaEyeEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders each Pandemonia Eye weak-point as a glowing floating crystal eye.
 */
public class PandemoniaEyeRenderer extends EntityRenderer<PandemoniaEyeEntity> {

    private static final ResourceLocation CRYSTAL_BASE_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_base.png");
    private static final ResourceLocation CRYSTAL_MAIN_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_main.png");
    private static final ResourceLocation CRYSTAL_SYMBOLS_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_symbols.png");

    private static final RenderType BASE_RENDER_TYPE = RenderType.entityCutoutNoCull(CRYSTAL_BASE_TEX);
    private static final RenderType MAIN_RENDER_TYPE = RenderType.entityCutoutNoCull(CRYSTAL_MAIN_TEX);
    private static final RenderType SYMBOLS_RENDER_TYPE = RenderType.entityTranslucentEmissive(CRYSTAL_SYMBOLS_TEX);

    private final ModelPart cube;
    private final ModelPart glass;

    public PandemoniaEyeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.35F;
        ModelPart root = context.bakeLayer(ModelLayers.END_CRYSTAL);
        this.glass = root.getChild("glass");
        this.cube = root.getChild("cube");
    }

    @Override
    public void render(PandemoniaEyeEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);

        float time = entity.tickCount + partialTicks;
        float bob = Mth.sin(time * 0.15F) * 0.08F;
        boolean ominous = entity.isOminous();
        int mainTint = ominous ? 0xFFFF2244 : 0xFF00F0FF;
        int symbolTint = ominous ? 0xFFFFD000 : 0xFFFFFFFF;
        float spin = time * 4.0F;

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.45D + bob, 0.0D);
        poseStack.scale(0.68F, 0.68F, 0.68F);
        renderPass(poseStack, buffer.getBuffer(BASE_RENDER_TYPE), spin, packedLight, 0xFFFFFFFF, 1.0F);
        renderPass(poseStack, buffer.getBuffer(MAIN_RENDER_TYPE), spin, packedLight, mainTint, 1.003F);
        renderPass(poseStack, buffer.getBuffer(SYMBOLS_RENDER_TYPE), spin, 0xF000F0, symbolTint, 1.008F);
        poseStack.popPose();
    }

    private void renderPass(PoseStack poseStack, VertexConsumer consumer, float spin,
                            int packedLight, int color, float scale) {
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.glass.render(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, color);
        poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
        this.cube.render(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, color);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(PandemoniaEyeEntity entity) {
        return CRYSTAL_MAIN_TEX;
    }
}
