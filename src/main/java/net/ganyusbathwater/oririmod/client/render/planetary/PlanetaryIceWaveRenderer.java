package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.ganyusbathwater.oririmod.entity.custom.PlanetaryIceWaveEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Renders Frost Giant's ground-erupting mini ice cliffs in expanding cone/wedge star arms.
 * <p>
 * 100% Complementary-safe: uses smooth crystalline ice textures ({@code FrostProceduralTextures})
 * and billowing freezing mist puffs (zero {@code RENDERTYPE_LIGHTNING_SHADER} white artifacts).
 */
public final class PlanetaryIceWaveRenderer extends EntityRenderer<PlanetaryIceWaveEntity> {

    private static final ResourceLocation TEX_PACKED_ICE =
            ResourceLocation.withDefaultNamespace("textures/block/packed_ice.png");

    public PlanetaryIceWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(PlanetaryIceWaveEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        float eruptProgress = entity.getEruptProgress(partialTick);
        if (eruptProgress < 0.0f || eruptProgress >= 0.99f) {
            return;
        }

        float frontDist = 2.5f + eruptProgress * (PlanetaryIceWaveEntity.MAX_RANGE - 2.5f);
        float maxWidth = entity.getMaxWidth();
        int seed = entity.getVisualSeed();
        float endFade = eruptProgress > 0.85f ? Mth.clamp((1.0f - eruptProgress) / 0.15f, 0.0f, 1.0f) : 1.0f;

        RenderType solidIce = ModRenderTypes.getSmoothSolid(FrostProceduralTextures.getSurface());
        RenderType crystalShell = ModRenderTypes.getSmoothTranslucentCulled(FrostProceduralTextures.getSurface());
        RenderType frostMist = ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust());

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotation(-entity.getYawRad()));

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        VertexConsumer iceVc = bufferSource.getBuffer(solidIce);
        VertexConsumer shellVc = bufferSource.getBuffer(crystalShell);
        VertexConsumer mistVc = bufferSource.getBuffer(frostMist);
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        int rows = 24;
        for (int rIdx = 0; rIdx < rows; rIdx++) {
            float rowFrac = (float) rIdx / (float) (rows - 1);
            float dist = 2.5f + rowFrac * (PlanetaryIceWaveEntity.MAX_RANGE - 2.5f);

            float behindFront = frontDist - dist;
            if (behindFront < -0.5f || behindFront > 16.5f) {
                continue;
            }

            float rise = behindFront < 3.5f
                    ? Mth.clamp((behindFront + 0.5f) / 4.0f, 0.0f, 1.0f)
                    : Mth.clamp(1.0f - (behindFront - 9.0f) / 7.5f, 0.0f, 1.0f);
            float scaleH = easeOutCubic(rise) * endFade;
            if (scaleH <= 0.03f) continue;

            float halfWidth = 1.4f + rowFrac * (maxWidth * 0.5f - 1.4f);
            float baseCliffH = 2.8f + rowFrac * 8.5f;

            int cols = 3 + (int) (rowFrac * 6.5f);
            for (int cIdx = 0; cIdx < cols; cIdx++) {
                float colFrac = (cols == 1) ? 0.0f : (-1.0f + 2.0f * cIdx / (float) (cols - 1));
                int h = (seed ^ (rIdx * 73856093) ^ (cIdx * 19349663));
                float jitterX = ((h & 15) / 15.0f - 0.5f) * 1.1f;
                float jitterZ = (((h >> 4) & 15) / 15.0f - 0.5f) * 0.9f;
                float heightJitter = 0.72f + (((h >> 8) & 15) / 15.0f) * 0.52f;

                float ridgeProfile = 1.0f - 0.28f * (colFrac * colFrac);
                float colHeight = baseCliffH * ridgeProfile * heightJitter * scaleH;
                float colHalfW = (0.60f + rowFrac * 0.50f) * (0.85f + (((h >> 12) & 7) / 7.0f) * 0.35f);

                float cx = dist + jitterX;
                float cz = colFrac * halfWidth + jitterZ;

                // Solid high-detail glacial ice-block cliff pillar
                PlanetaryMeshCache.emitIceBlockColumn(iceVc, pose, mat,
                        cx, -0.35f, cz, colHalfW, colHeight, 0.68f,
                        0.92f, 0.97f, 1.0f, 1.0f);

                // Outer translucent sapphire-ice crystal jacket on taller spires
                if ((cIdx + rIdx) % 2 == 0) {
                    PlanetaryMeshCache.emitIceBlockColumn(shellVc, pose, mat,
                            cx, -0.25f, cz, colHalfW * 1.14f, colHeight * 1.10f, 0.48f,
                            0.72f, 0.94f, 1.0f, 0.45f * scaleH);
                }
            }

            // Soft billowing freezing frost-mist cloud rolling along the ground at the cliff base
            if (behindFront >= -0.4f && behindFront <= 3.2f) {
                float mistA = (1.0f - Math.abs(behindFront - 1.0f) / 2.4f) * 0.42f * endFade;
                if (mistA > 0.02f) {
                    float mw = halfWidth * 1.18f;
                    mistVc.addVertex(mat, dist - 2.0f, 0.35f, -mw).setColor(0.75f, 0.94f, 1.0f, mistA).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    mistVc.addVertex(mat, dist + 2.2f, 0.35f, -mw).setColor(0.85f, 0.97f, 1.0f, mistA).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    mistVc.addVertex(mat, dist + 2.2f, 1.65f,  mw).setColor(0.85f, 0.97f, 1.0f, mistA).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    mistVc.addVertex(mat, dist - 2.0f, 1.65f,  mw).setColor(0.75f, 0.94f, 1.0f, mistA).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                }
            }
        }

        poseStack.popPose();
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - Mth.clamp(t, 0.0f, 1.0f);
        return 1.0f - inv * inv * inv;
    }

    @Override
    public ResourceLocation getTextureLocation(PlanetaryIceWaveEntity entity) {
        return TEX_PACKED_ICE;
    }
}
