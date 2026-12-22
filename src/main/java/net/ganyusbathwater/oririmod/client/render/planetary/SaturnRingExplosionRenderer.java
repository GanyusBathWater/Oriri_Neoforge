package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.ganyusbathwater.oririmod.entity.custom.SaturnRingExplosionEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Renders individual staggered Saturn ring explosions strictly inside {@code [innerR, outerR]}
 * using Complementary-safe textured golden-amber shockwave rings and billowing explosion plumes.
 */
public final class SaturnRingExplosionRenderer extends EntityRenderer<SaturnRingExplosionEntity> {

    public SaturnRingExplosionRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(SaturnRingExplosionEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        float t = entity.getClientBlastProgress(partialTick);
        if (t < 0.0f || t >= 0.99f) {
            return;
        }

        float innerR = entity.getInnerRadius();
        float outerR = entity.getOuterRadius();
        float fade = (1.0f - t) * (1.0f - t);
        float eased = 1.0f - (1.0f - t) * (1.0f - t);
        float riseH = 0.20f + eased * 3.8f;
        float time = entity.tickCount + partialTick;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        VertexConsumer ringVc = bufferSource.getBuffer(
                ModRenderTypes.getSmoothTranslucentDoubleSided(SaturnProceduralTextures.getRing()));

        // Ground blast ring flash inside exact [innerR, outerR]
        PlanetaryMeshCache.emitTexturedRingXZ(ringVc, pose, mat,
                innerR, outerR, 0.14f, 56, 4.0f, time * 0.04f,
                1.0f, 0.70f, 0.20f, 0.88f * fade);
        // Rising golden explosion wave inside exact donut band
        PlanetaryMeshCache.emitTexturedRingXZ(ringVc, pose, mat,
                innerR + 0.2f, outerR - 0.2f, riseH, 56, 4.0f, -time * 0.03f,
                1.0f, 0.90f, 0.50f, 0.76f * fade);

        // Billowing golden-fiery explosion cloud plumes rising around the exact donut band
        VertexConsumer gustVc = bufferSource.getBuffer(
                ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust()));
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float midR = (innerR + outerR) * 0.5f;
        float bandHalf = (outerR - innerR) * 0.5f;
        int count = Math.max(14, Math.min(28, (int) (midR * 1.15f)));
        float h = 1.6f + eased * 4.2f;
        float w = bandHalf * (0.95f + eased * 0.35f);
        float a = fade * 0.65f;

        for (int i = 0; i < count; i++) {
            float angle = (float) (2.0 * Math.PI * i / count);
            float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
            float tx = -s, tz = c;
            float cx = c * midR;
            float cz = s * midR;

            gustVc.addVertex(mat, cx - tx * w, 0.08f, cz - tz * w).setColor(1.0f, 0.56f, 0.12f, a).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
            gustVc.addVertex(mat, cx + tx * w, 0.08f, cz + tz * w).setColor(1.0f, 0.56f, 0.12f, a).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
            gustVc.addVertex(mat, cx + tx * w, h, cz + tz * w).setColor(1.0f, 0.90f, 0.48f, a * 0.8f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
            gustVc.addVertex(mat, cx - tx * w, h, cz - tz * w).setColor(1.0f, 0.90f, 0.48f, a * 0.8f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(SaturnRingExplosionEntity entity) {
        return SaturnProceduralTextures.getRing();
    }
}
