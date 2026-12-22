package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.ganyusbathwater.oririmod.entity.custom.PlanetaryDebrisEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Renders spinning cloned terrain blocks for Saturn and Vortex.
 * Uses Complementary-safe feathered mist + crystalline warning glint on Vortex hazard blocks
 * so players can clearly spot and dodge incoming debris (zero {@code RENDERTYPE_LIGHTNING_SHADER} artifacts).
 */
public final class PlanetaryDebrisRenderer extends EntityRenderer<PlanetaryDebrisEntity> {

    private final Quaternionf tmpCamRot = new Quaternionf();

    public PlanetaryDebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(PlanetaryDebrisEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        float time = entity.tickCount + partialTick;
        float rot = time * entity.getSpinSpeed();

        // Crisp Complementary-safe fiery-amber/crimson telegraph aura for Vortex hazard blocks
        if (entity.isHazard()) {
            boolean telegraphing = entity.tickCount < entity.getTelegraphTicks();
            float pulse = telegraphing ? (0.72f + 0.28f * Mth.sin(time * 0.85f)) : 0.45f;
            float size = telegraphing ? 1.75f : 1.15f;
            int light = LightTexture.FULL_BRIGHT;
            int overlay = OverlayTexture.NO_OVERLAY;

            poseStack.pushPose();
            tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
            poseStack.mulPose(tmpCamRot);
            PoseStack.Pose bPose = poseStack.last();
            Matrix4f bMat = bPose.pose();

            // Soft feathered dark-crimson dust haze behind block
            VertexConsumer mistVc = bufferSource.getBuffer(
                    ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust()));
            mistVc.addVertex(bMat, -size, -size, 0f).setColor(0.95f, 0.34f, 0.12f, pulse * 0.36f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            mistVc.addVertex(bMat,  size, -size, 0f).setColor(0.95f, 0.34f, 0.12f, pulse * 0.36f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            mistVc.addVertex(bMat,  size,  size, 0f).setColor(1.00f, 0.62f, 0.24f, pulse * 0.36f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            mistVc.addVertex(bMat, -size,  size, 0f).setColor(1.00f, 0.62f, 0.24f, pulse * 0.36f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);

            // Sharp starburst glint during telegraph so the rising block immediately catches the player's eye
            if (telegraphing) {
                float gs = 1.45f * pulse;
                VertexConsumer glintVc = bufferSource.getBuffer(
                        ModRenderTypes.getSmoothAdditive(SaturnProceduralTextures.getGemSparkle()));
                glintVc.addVertex(bMat, -gs, -gs, 0.02f).setColor(1.0f * pulse, 0.55f * pulse, 0.18f * pulse, 1f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
                glintVc.addVertex(bMat,  gs, -gs, 0.02f).setColor(1.0f * pulse, 0.55f * pulse, 0.18f * pulse, 1f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
                glintVc.addVertex(bMat,  gs,  gs, 0.02f).setColor(1.0f * pulse, 0.55f * pulse, 0.18f * pulse, 1f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
                glintVc.addVertex(bMat, -gs,  gs, 0.02f).setColor(1.0f * pulse, 0.55f * pulse, 0.18f * pulse, 1f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            }
            poseStack.popPose();
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(rot));
        poseStack.mulPose(Axis.XP.rotationDegrees(rot * 0.7f));
        poseStack.translate(-0.5, -0.5, -0.5);

        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        dispatcher.renderSingleBlock(entity.getBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(PlanetaryDebrisEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
