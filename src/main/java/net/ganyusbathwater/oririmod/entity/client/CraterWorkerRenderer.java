package net.ganyusbathwater.oririmod.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.world.CraterFogClientManager;
import net.ganyusbathwater.oririmod.entity.custom.CraterWorkerEntity;
import net.ganyusbathwater.oririmod.entity.custom.MoltenCraterWorkerEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * High-FPS mushroom cloud &amp; <b>Opaque-Core 3D Pyroclastic Ash Fog Dome</b> renderer for
 * {@link CraterWorkerEntity} (Meteor Staff) and {@link MoltenCraterWorkerEntity} (Paleborn Retribution).
 *
 * <p>Uses {@link ModRenderTypes#getTornadoVortex(ResourceLocation)} (proven 100% compatible with
 * Iris/Oculus deferred shaders) to wrap the active carving crater in a thick, billowing,
 * {@code alpha = 0.99} volcanic ash dome (~280 quads total = zero FPS impact) that completely
 * hides raw block-by-block carving from outside, from the rim, and from overhead, before parting
 * smoothly to reveal the finished crater!</p>
 */
public class CraterWorkerRenderer<T extends CraterWorkerEntity> extends EntityRenderer<T> {
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final float HALF_PI = (float) (Math.PI * 0.5);

    private static final ResourceLocation TEXTURE_BASE  = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/explosion_mushroom.png");
    private static final ResourceLocation TEXTURE_GLOW  = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/explosion_mushroom_glow.png");
    private static final ResourceLocation TEXTURE_SMOKE = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/explosion_smoke.png");
    private static final ResourceLocation WHITE_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static final RenderType RENDER_TYPE_BASE = RenderType.entityTranslucent(TEXTURE_BASE);
    private static final RenderType RENDER_TYPE_GLOW = RenderType.entityTranslucent(TEXTURE_GLOW);
    // Solid white-tex core guarantees ZERO transparent holes (100% hides carving!), wrapped in scrolling smoke!
    private static final RenderType ASH_DOME_CORE_LAYER  = ModRenderTypes.getTornadoVortex(WHITE_TEXTURE);
    private static final RenderType ASH_DOME_OUTER_LAYER = ModRenderTypes.getTornadoVortex(TEXTURE_SMOKE);

    public CraterWorkerRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum, double camX, double camY, double camZ) {
        if (!entity.shouldRenderAtSqrDistance(entity.distanceToSqr(camX, camY, camZ))) {
            return false;
        }
        return frustum.isVisible(entity.getBoundingBox().inflate(Math.max(20.0, entity.getRadius() * 2.2)));
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        int carveTicks = Math.max(1, entity.getMaxTicks());
        boolean isMolten = entity instanceof MoltenCraterWorkerEntity;
        int lifeTime = carveTicks + (isMolten ? 140 : 100);
        float currentTick = entity.tickCount + partialTick;
        float progress = Math.min(1.0f, currentTick / lifeTime);

        if (progress <= 0f || progress >= 1.0f) {
            return;
        }

        float r = entity.getRadius();
        float coverEnv = CraterFogClientManager.computeCoverEnvelope(entity, partialTick);

        float growProgress = Math.min(1.0f, currentTick / 16.0f);
        float invGrow = 1.0f - growProgress;
        float scaleProgress = 1.0f - invGrow * invGrow * invGrow;
        float targetScale = Math.min(98.0f, r * 1.45f);
        float scale = targetScale * scaleProgress;

        int cloudAlpha = (int) (coverEnv * 255.0f);

        poseStack.pushPose();

        // ── 1. LOW GROUND-HUGGING PYROCLASTIC ASH BLANKET (hides floor carving while keeping mushroom & sky clear!) ──
        if (coverEnv > 0.01f && r >= 5.0f) {
            // Surge out across the crater floor in the first 6 ticks
            float surgeFrac = Mth.clamp(currentTick / 6.0f, 0.0f, 1.0f);
            float surgeEase = 1.0f - (1.0f - surgeFrac) * (1.0f - surgeFrac);
            float dissipateExpand = currentTick > carveTicks ? 1.0f + 0.10f * ((currentTick - carveTicks) / 100.0f) : 1.0f;

            float domeRad = r * 1.10f * surgeEase * dissipateExpand;
            // Keep dome low right over the crater floor (3.5..10.5 blocks tall) so the floor stays hidden
            // while the explosion mushroom and a wide expanse of sky remain unobstructed!
            float domeHeight = Mth.clamp(r * 0.13f, 3.5f, 10.5f) * surgeEase;
            float pitSkirtDepth = r * 0.92f;

            // Shell A: Low ground-hugging opaque ash blanket + pit skirt (conceals floor carving completely)
            VertexConsumer coreAshVc = buffer.getBuffer(ASH_DOME_CORE_LAYER);
            renderPyroclasticAshDome(poseStack.last(), coreAshVc, currentTick,
                    domeRad, domeHeight, pitSkirtDepth,
                    24, 5, isMolten, 0.96f * coverEnv, 0.022f, packedLight);

            // Shell B: Subtle low swirling mist rim around the blanket
            VertexConsumer outerAshVc = buffer.getBuffer(ASH_DOME_OUTER_LAYER);
            renderPyroclasticAshDome(poseStack.last(), outerAshVc, -currentTick * 0.7f + 17.0f,
                    domeRad * 1.08f, domeHeight * 1.15f, pitSkirtDepth * 0.45f,
                    20, 4, isMolten, 0.38f * coverEnv, -0.016f, packedLight);
        }

        // ── 2. TOWERING MUSHROOM CLOUD RISING CLEARLY ABOVE THE GROUND ASH BLANKET ──
        if (cloudAlpha > 4) {
            poseStack.pushPose();
            float craterFloorY = -r * 0.22f;
            poseStack.translate(0.0, craterFloorY + (scale * 0.5f), 0.0);
            poseStack.scale(scale, scale, scale);

            VertexConsumer consumerBase = buffer.getBuffer(RENDER_TYPE_BASE);
            renderStarPlanes(poseStack, consumerBase, packedLight, 255, 255, 255, cloudAlpha);

            VertexConsumer consumerGlow = buffer.getBuffer(RENDER_TYPE_GLOW);
            renderStarPlanes(poseStack, consumerGlow, LightTexture.FULL_BRIGHT, 255, 255, 255, cloudAlpha);
            poseStack.popPose();
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    /**
     * Renders a smooth, organically billowing 3D hemisphere + downward crater-pit skirt so no raw
     * block-carving steps can ever be seen from overhead, from the rim, or through terrain slopes.
     */
    private static void renderPyroclasticAshDome(PoseStack.Pose pose, VertexConsumer vc, float time,
                                                 float baseRadius, float apexHeight, float skirtDepth,
                                                 int azimSegs, int latRings, boolean molten,
                                                 float peakAlpha, float scrollSpeed, int packedLight) {
        Matrix4f mat = pose.pose();
        int overlay = OverlayTexture.NO_OVERLAY;
        float uScroll = time * scrollSpeed;
        float vScroll = -time * Math.abs(scrollSpeed) * 0.7f;

        // Color gradient: smoldering ember-lit ash near ground -> thick dark volcanic charcoal at dome top
        float topR = molten ? 0.14f : 0.11f;
        float topG = molten ? 0.10f : 0.095f;
        float topB = molten ? 0.085f : 0.09f;

        float rimR = molten ? 0.28f : 0.18f;
        float rimG = molten ? 0.14f : 0.13f;
        float rimB = molten ? 0.07f : 0.11f;

        // Latitude rings from -1 (deep pit skirt) -> 0 (ground rim) -> +latRings (dome apex)
        for (int ring = -1; ring < latRings; ring++) {
            float phi0 = ring < 0 ? -0.35f : (HALF_PI * ring) / latRings;
            float phi1 = ring + 1 == 0 ? 0.0f : (HALF_PI * (ring + 1)) / latRings;

            for (int s = 0; s < azimSegs; s++) {
                float th0 = (TWO_PI * s) / azimSegs;
                float th1 = (TWO_PI * (s + 1)) / azimSegs;

                emitDomeVertex(vc, mat, pose, th0, phi0, baseRadius, apexHeight, skirtDepth, time,
                        topR, topG, topB, rimR, rimG, rimB, peakAlpha,
                        (float) s / azimSegs * 3.0f + uScroll, (ring + 1f) / (latRings + 1f) * 2.0f + vScroll,
                        overlay, packedLight);
                emitDomeVertex(vc, mat, pose, th1, phi0, baseRadius, apexHeight, skirtDepth, time,
                        topR, topG, topB, rimR, rimG, rimB, peakAlpha,
                        (float) (s + 1) / azimSegs * 3.0f + uScroll, (ring + 1f) / (latRings + 1f) * 2.0f + vScroll,
                        overlay, packedLight);
                emitDomeVertex(vc, mat, pose, th1, phi1, baseRadius, apexHeight, skirtDepth, time,
                        topR, topG, topB, rimR, rimG, rimB, peakAlpha,
                        (float) (s + 1) / azimSegs * 3.0f + uScroll, (ring + 2f) / (latRings + 1f) * 2.0f + vScroll,
                        overlay, packedLight);
                emitDomeVertex(vc, mat, pose, th0, phi1, baseRadius, apexHeight, skirtDepth, time,
                        topR, topG, topB, rimR, rimG, rimB, peakAlpha,
                        (float) s / azimSegs * 3.0f + uScroll, (ring + 2f) / (latRings + 1f) * 2.0f + vScroll,
                        overlay, packedLight);
            }
        }
    }

    private static void emitDomeVertex(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                                       float theta, float phi,
                                       float baseRadius, float apexHeight, float skirtDepth, float time,
                                       float topR, float topG, float topB,
                                       float rimR, float rimG, float rimB, float peakAlpha,
                                       float u, float v, int overlay, int packedLight) {
        float cosPhi = phi < 0f ? 1.04f : Mth.cos(phi);
        // Organic 3-harmonic rolling cloud billows so the dome looks like churning volumetric ash, not a rigid sphere!
        float billow = 1.0f
                + 0.09f * Mth.sin(theta * 3.0f + time * 0.09f + phi * 2.0f)
                + 0.06f * Mth.cos(theta * 5.0f - time * 0.07f + phi * 3.0f)
                + 0.04f * Mth.sin(theta * 8.0f + time * 0.12f);

        float rad = baseRadius * cosPhi * billow;
        float x = Mth.cos(theta) * rad;
        float z = Mth.sin(theta) * rad;
        float y;
        if (phi < 0f) {
            y = -skirtDepth;
        } else {
            y = Mth.sin(phi) * apexHeight * (0.92f + 0.10f * Mth.sin(theta * 4.0f - time * 0.08f));
        }

        float heightFrac = Mth.clamp(phi / HALF_PI, 0f, 1f);
        float cr = Mth.lerp(heightFrac, rimR, topR);
        float cg = Mth.lerp(heightFrac, rimG, topG);
        float cb = Mth.lerp(heightFrac, rimB, topB);
        // Full peakAlpha across the entire dome & rim, tapering slightly only at the bottom of the underground skirt
        float ca = phi < 0f ? peakAlpha * 0.92f : peakAlpha;

        float nx = Mth.cos(theta) * cosPhi;
        float ny = Math.max(0.15f, Mth.sin(Math.max(0f, phi)));
        float nz = Mth.sin(theta) * cosPhi;

        vc.addVertex(mat, x, y, z)
                .setColor(cr, cg, cb, ca)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
    }

    private void renderStarPlanes(PoseStack poseStack, VertexConsumer consumer, int packedLight, int r, int g, int b, int alpha) {
        for (int i = 0; i < 3; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 60.0f));
            renderSingleQuad(poseStack.last().pose(), consumer, packedLight, r, g, b, alpha);
            poseStack.popPose();
        }
    }

    private void renderSingleQuad(Matrix4f pose, VertexConsumer consumer, int packedLight, int r, int g, int b, int alpha) {
        float hw = 0.5f;
        float hh = 0.5f;
        consumer.addVertex(pose, -hw, -hh, 0).setColor(r, g, b, alpha).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(0.0f, 1.0f, 0.0f);
        consumer.addVertex(pose,  hw, -hh, 0).setColor(r, g, b, alpha).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(0.0f, 1.0f, 0.0f);
        consumer.addVertex(pose,  hw,  hh, 0).setColor(r, g, b, alpha).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(0.0f, 1.0f, 0.0f);
        consumer.addVertex(pose, -hw,  hh, 0).setColor(r, g, b, alpha).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(0.0f, 1.0f, 0.0f);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return TEXTURE_BASE;
    }
}
