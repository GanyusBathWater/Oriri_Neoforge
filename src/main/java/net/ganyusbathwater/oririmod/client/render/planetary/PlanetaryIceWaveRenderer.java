package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.ganyusbathwater.oririmod.entity.custom.PlanetaryIceWaveEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Renders Frost Giant's ground-erupting ice-block mini cliffs in expanding cone/wedge star arms.
 * <p>
 * Narrow and low near the impact center, widening up to 10–15 blocks and rising up to 7–8 blocks
 * tall further out as jagged clusters of ice-block columns burst straight up out of the ground,
 * then retract/vanish rapidly at max reach.
 */
public final class PlanetaryIceWaveRenderer extends EntityRenderer<PlanetaryIceWaveEntity> {

    private static final ResourceLocation TEX_PACKED_ICE =
            ResourceLocation.withDefaultNamespace("textures/block/packed_ice.png");
    private static final ResourceLocation TEX_BLUE_ICE =
            ResourceLocation.withDefaultNamespace("textures/block/blue_ice.png");

    private static final RenderType SOLID_PACKED_ICE = RenderType.entitySolid(TEX_PACKED_ICE);
    private static final RenderType TRANS_BLUE_ICE = RenderType.entityTranslucent(TEX_BLUE_ICE);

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

        // Global rapid vanish at very end of wave
        float endFade = eruptProgress > 0.85f ? Mth.clamp((1.0f - eruptProgress) / 0.15f, 0.0f, 1.0f) : 1.0f;

        poseStack.pushPose();
        // Local +X points radially outward from impact center along yawRad
        poseStack.mulPose(Axis.YP.rotation(-entity.getYawRad()));

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        VertexConsumer packedVc = bufferSource.getBuffer(SOLID_PACKED_ICE);
        VertexConsumer blueVc = bufferSource.getBuffer(TRANS_BLUE_ICE);
        VertexConsumer flareVc = bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare());

        // 11 radial rows from dist=2.5 -> MAX_RANGE=30.0
        int rows = 11;
        for (int rIdx = 0; rIdx < rows; rIdx++) {
            float rowFrac = (float) rIdx / (float) (rows - 1);
            float dist = 2.5f + rowFrac * (PlanetaryIceWaveEntity.MAX_RANGE - 2.5f);

            // Only render rows within the active surging cliff band behind the wavefront
            float behindFront = frontDist - dist;
            if (behindFront < -0.5f || behindFront > 9.5f) {
                continue;
            }

            // Smooth pop-up as wavefront arrives, brief hold, then sharp shatter/retract behind
            float rise = behindFront < 2.2f
                    ? Mth.clamp((behindFront + 0.5f) / 2.7f, 0.0f, 1.0f)
                    : Mth.clamp(1.0f - (behindFront - 5.2f) / 4.3f, 0.0f, 1.0f);
            float scaleH = easeOutCubic(rise) * endFade;
            if (scaleH <= 0.03f) continue;

            // Cone/wedge width & cliff height grow smoothly with distance from impact!
            float halfWidth = 1.1f + rowFrac * (maxWidth * 0.5f - 1.1f);
            float baseCliffH = 2.2f + rowFrac * 6.0f;

            // Number of jagged ice-block columns across this row's width (3 near center -> 7 far out)
            int cols = 3 + (int) (rowFrac * 4.2f);
            for (int cIdx = 0; cIdx < cols; cIdx++) {
                float colFrac = (cols == 1) ? 0.0f : (-1.0f + 2.0f * cIdx / (float) (cols - 1));
                int h = (seed ^ (rIdx * 73856093) ^ (cIdx * 19349663));
                float jitterX = ((h & 15) / 15.0f - 0.5f) * 1.1f;
                float jitterZ = (((h >> 4) & 15) / 15.0f - 0.5f) * 0.9f;
                float heightJitter = 0.72f + (((h >> 8) & 15) / 15.0f) * 0.52f;

                // Taller in the center of the cliff ridge, tapering slightly at outer edges
                float ridgeProfile = 1.0f - 0.30f * (colFrac * colFrac);
                float colHeight = baseCliffH * ridgeProfile * heightJitter * scaleH;
                float colHalfW = (0.58f + rowFrac * 0.48f) * (0.85f + (((h >> 12) & 7) / 7.0f) * 0.35f);

                float cx = dist + jitterX;
                float cz = colFrac * halfWidth + jitterZ;

                // Solid packed-ice cliff block pillar
                PlanetaryMeshCache.emitIceBlockColumn(packedVc, pose, mat,
                        cx, -0.35f, cz, colHalfW, colHeight, 0.72f,
                        0.86f, 0.96f, 1.0f, 1.0f);

                // Translucent blue-ice crystalline jacket on taller spires
                if ((cIdx + rIdx) % 2 == 0) {
                    PlanetaryMeshCache.emitIceBlockColumn(blueVc, pose, mat,
                            cx, -0.25f, cz, colHalfW * 1.12f, colHeight * 1.08f, 0.55f,
                            0.64f, 0.92f, 1.0f, 0.48f * scaleH);
                }
            }

            // Bright frost-shockwave crest line along the leading edge of the erupting cliff
            if (behindFront >= -0.3f && behindFront <= 2.4f) {
                float crestA = (1.0f - Math.abs(behindFront - 0.8f) / 1.8f) * 0.75f * endFade;
                if (crestA > 0.02f) {
                    flareVc.addVertex(mat, dist - 0.5f, 0.25f, -halfWidth).setColor(0.55f, 0.94f, 1.0f, 0.0f);
                    flareVc.addVertex(mat, dist + 0.7f, 0.25f, -halfWidth).setColor(0.85f, 0.98f, 1.0f, crestA);
                    flareVc.addVertex(mat, dist + 0.7f, 0.25f, halfWidth).setColor(0.85f, 0.98f, 1.0f, crestA);
                    flareVc.addVertex(mat, dist - 0.5f, 0.25f, halfWidth).setColor(0.55f, 0.94f, 1.0f, 0.0f);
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
