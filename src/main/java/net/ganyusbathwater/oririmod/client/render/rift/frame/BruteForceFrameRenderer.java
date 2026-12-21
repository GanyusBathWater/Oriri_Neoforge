package net.ganyusbathwater.oririmod.client.render.rift.frame;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.rift.RiftApertureMesh;
import net.ganyusbathwater.oririmod.client.render.rift.RiftMeshCache;
import net.ganyusbathwater.oririmod.client.render.rift.RiftRenderContext;
import net.ganyusbathwater.oririmod.entity.custom.RiftColorPalette;
import net.ganyusbathwater.oririmod.entity.custom.RiftFrameStyle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Renders the "Brute Force Tear" frame style:
 * an asymmetric, violently ripped spatial gash with jagged displaced edges,
 * dark inner contrast lip, pulsing glowing rim energy, and snapping outward tendrils.
 */
public final class BruteForceFrameRenderer implements IRiftFrameRenderer {

    private static final ResourceLocation TEX_RIM_GLOW =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_rim_glow.png");
    private static final ResourceLocation TEX_WHITE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_white.png");

    private static final RenderType RIM_GLOW_TYPE = RenderType.entityTranslucent(TEX_RIM_GLOW);
    private static final RenderType DARK_LIP_TYPE = RenderType.entityTranslucent(TEX_WHITE);
    private static final RenderType CORE_SPINE_TYPE = RenderType.eyes(TEX_WHITE);

    private static final class CachedTearGeometry {
        final RiftApertureMesh aperture;
        final int rings;
        final float[] spineX;
        final float[] ringY;
        final float[] leftX;
        final float[] rightX;

        // Precomputed tendril anchor indices & angles
        final int tendrilCount;
        final int[] tendrilRing;
        final float[] tendrilSide; // -1 left, +1 right
        final float[] tendrilLength;
        final float[] tendrilAngle;
        final float[] tendrilPhase;

        CachedTearGeometry(RiftApertureMesh aperture, int rings,
                           float[] spineX, float[] ringY, float[] leftX, float[] rightX,
                           int tendrilCount, int[] tendrilRing, float[] tendrilSide,
                           float[] tendrilLength, float[] tendrilAngle, float[] tendrilPhase) {
            this.aperture = aperture;
            this.rings = rings;
            this.spineX = spineX;
            this.ringY = ringY;
            this.leftX = leftX;
            this.rightX = rightX;
            this.tendrilCount = tendrilCount;
            this.tendrilRing = tendrilRing;
            this.tendrilSide = tendrilSide;
            this.tendrilLength = tendrilLength;
            this.tendrilAngle = tendrilAngle;
            this.tendrilPhase = tendrilPhase;
        }
    }

    @Override
    public RiftApertureMesh getApertureMesh(int seed, int lod) {
        return getOrBuildGeometry(seed, lod).aperture;
    }

    @Override
    public void renderFrame(RiftRenderContext ctx) {
        if (ctx.openProgress <= 0.005f) return;

        CachedTearGeometry geo = getOrBuildGeometry(ctx.seed, ctx.lod);
        PoseStack.Pose pose = ctx.poseStack.last();
        Matrix4f mat = pose.pose();
        RiftColorPalette pal = ctx.palette;
        int overlay = OverlayTexture.NO_OVERLAY;
        int light = LightTexture.FULL_BRIGHT;

        float w = ctx.width;
        float h = ctx.height;
        float side = ctx.sideSign;
        float eps = ctx.zEpsilon;
        float time = ctx.time;

        // =====================================================================
        // LAYER 1: Dark Jagged Inner Contrast Lip (makes the glowing rim pop)
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(DARK_LIP_TYPE);
            float dr = RiftColorPalette.r(pal.getVoidBase()) * 0.5f;
            float dg = RiftColorPalette.g(pal.getVoidBase()) * 0.5f;
            float db = RiftColorPalette.b(pal.getVoidBase()) * 0.5f;
            float z = side * eps * 4.0f;
            float lipExpand = 0.045f;

            emitRimStrip(vc, pose, mat, geo, w, h, z, side, -0.02f, lipExpand, time, 0.0f,
                    dr, dg, db, 0.85f, 0.0f, overlay, light);
        }

        // =====================================================================
        // LAYER 2: Violent Glowing Torn-Energy Rim Aura
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(RIM_GLOW_TYPE);
            float pulse = 0.86f + 0.14f * Mth.sin(time * 0.19f);
            float er = RiftColorPalette.r(pal.getFrameEdge()) * pulse;
            float eg = RiftColorPalette.g(pal.getFrameEdge()) * pulse;
            float eb = RiftColorPalette.b(pal.getFrameEdge()) * pulse;
            float z = side * eps * 4.8f;

            float rimWidth = 0.13f;
            float jitterAmp = (ctx.lod == RiftRenderContext.LOD_LOW) ? 0.0f : 0.012f;
            emitRimStrip(vc, pose, mat, geo, w, h, z, side, -0.015f, rimWidth, time, jitterAmp,
                    er, eg, eb, 0.92f, 0.88f, overlay, light);
        }

        // =====================================================================
        // LAYER 3: Razor-Sharp Emissive Core Seam (Complementary Bloom Accent)
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(CORE_SPINE_TYPE);
            float pulse = 0.78f + 0.14f * Mth.sin(time * 0.31f + 0.9f);
            float lr = RiftColorPalette.r(pal.getLightningCore()) * pulse;
            float lg = RiftColorPalette.g(pal.getLightningCore()) * pulse;
            float lb = RiftColorPalette.b(pal.getLightningCore()) * pulse;
            float z = side * eps * 5.6f;

            float coreWidth = 0.026f;
            float jitterAmp = (ctx.lod == RiftRenderContext.LOD_LOW) ? 0.0f : 0.008f;
            emitRimStrip(vc, pose, mat, geo, w, h, z, side, -0.008f, coreWidth, time, jitterAmp,
                    lr, lg, lb, 0.90f, 0.0f, overlay, light);
        }

        // =====================================================================
        // LAYER 4: Snapping Outward Dark-Energy Tendrils
        // =====================================================================
        if (geo.tendrilCount > 0 && ctx.lod <= RiftRenderContext.LOD_MEDIUM) {
            VertexConsumer vc = ctx.bufferSource.getBuffer(RIM_GLOW_TYPE);
            float er = RiftColorPalette.r(pal.getFrameEdge());
            float eg = RiftColorPalette.g(pal.getFrameEdge());
            float eb = RiftColorPalette.b(pal.getFrameEdge());
            float z = side * eps * 5.2f;

            int activeTendrils = (ctx.lod == RiftRenderContext.LOD_HIGH)
                    ? geo.tendrilCount
                    : Math.min(3, geo.tendrilCount);

            for (int t = 0; t < activeTendrils; t++) {
                int ring = geo.tendrilRing[t];
                float tSide = geo.tendrilSide[t];
                float baseX = ((tSide < 0.0f) ? geo.leftX[ring] : geo.rightX[ring]) * w;
                float baseY = geo.ringY[ring] * h;

                float len = geo.tendrilLength[t] * Math.min(w, h) * ctx.openProgress;
                float baseAngle = geo.tendrilAngle[t];
                float phase = geo.tendrilPhase[t];

                // 3-segment whipping tendril ribbon
                int segs = 3;
                float px = baseX;
                float py = baseY;
                float segLen = len / segs;
                float baseHalfW = Math.max(0.03f, Math.min(w, h) * 0.028f);

                for (int s = 1; s <= segs; s++) {
                    float frac = s / (float) segs;
                    float whip = Mth.sin(time * 0.24f + phase - frac * 2.1f) * 0.35f * frac;
                    float ang = baseAngle + whip;
                    float nx = px + Mth.cos(ang) * segLen * tSide;
                    float ny = py + Mth.sin(ang) * segLen;

                    float dx = nx - px;
                    float dy = ny - py;
                    float dLen = (float) Math.sqrt(dx * dx + dy * dy);
                    if (dLen < 1e-4f) break;

                    float perpX = -dy / dLen;
                    float perpY = dx / dLen;
                    float hw0 = baseHalfW * (1.0f - (s - 1) / (float) segs * 0.85f);
                    float hw1 = baseHalfW * (1.0f - frac * 0.92f);
                    float a0 = 0.80f * (1.0f - (s - 1) / (float) segs * 0.7f);
                    float a1 = 0.80f * (1.0f - frac);

                    RiftApertureMesh.emitOrientedQuad(
                            vc, pose, mat,
                            px - perpX * hw0, py - perpY * hw0, 0.0f, 0.2f, a0,
                            px + perpX * hw0, py + perpY * hw0, 1.0f, 0.2f, a0,
                            nx + perpX * hw1, ny + perpY * hw1, 1.0f, 0.9f, a1,
                            nx - perpX * hw1, ny - perpY * hw1, 0.0f, 0.9f, a1,
                            z, side, er, eg, eb, overlay, light
                    );

                    px = nx;
                    py = ny;
                }
            }
        }
    }

    private static void emitRimStrip(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            CachedTearGeometry geo, float w, float h, float z, float side,
            float innerOffset, float outerOffset, float time, float jitterAmp,
            float r, float g, float b, float innerAlpha, float outerAlpha,
            int overlay, int light) {

        int rings = geo.rings;
        for (int s = 0; s < rings - 1; s++) {
            float y0 = geo.ringY[s] * h;
            float y1 = geo.ringY[s + 1] * h;
            float u0 = s / (float) (rings - 1);
            float u1 = (s + 1) / (float) (rings - 1);

            float j0 = (jitterAmp > 0.0f) ? Mth.sin(time * 0.65f + s * 2.3f) * jitterAmp : 0.0f;
            float j1 = (jitterAmp > 0.0f) ? Mth.sin(time * 0.65f + (s + 1) * 2.3f) * jitterAmp : 0.0f;

            // Left torn lip
            float lx0In = (geo.leftX[s] - innerOffset + j0) * w;
            float lx0Out = (geo.leftX[s] - outerOffset + j0) * w;
            float lx1In = (geo.leftX[s + 1] - innerOffset + j1) * w;
            float lx1Out = (geo.leftX[s + 1] - outerOffset + j1) * w;

            RiftApertureMesh.emitOrientedQuad(
                    vc, pose, mat,
                    lx0Out, y0, u0, 1.0f, outerAlpha,
                    lx0In, y0, u0, 0.0f, innerAlpha,
                    lx1In, y1, u1, 0.0f, innerAlpha,
                    lx1Out, y1, u1, 1.0f, outerAlpha,
                    z, side, r, g, b, overlay, light
            );

            // Right torn lip
            float rx0In = (geo.rightX[s] + innerOffset - j0) * w;
            float rx0Out = (geo.rightX[s] + outerOffset - j0) * w;
            float rx1In = (geo.rightX[s + 1] + innerOffset - j1) * w;
            float rx1Out = (geo.rightX[s + 1] + outerOffset - j1) * w;

            RiftApertureMesh.emitOrientedQuad(
                    vc, pose, mat,
                    rx0In, y0, u0, 0.0f, innerAlpha,
                    rx0Out, y0, u0, 1.0f, outerAlpha,
                    rx1Out, y1, u1, 1.0f, outerAlpha,
                    rx1In, y1, u1, 0.0f, innerAlpha,
                    z, side, r, g, b, overlay, light
            );
        }
    }

    private static CachedTearGeometry getOrBuildGeometry(int seed, int lod) {
        return RiftMeshCache.getOrBuild(seed, RiftFrameStyle.BRUTE_FORCE.ordinal(), lod,
                () -> buildGeometry(seed, lod));
    }

    private static CachedTearGeometry buildGeometry(int seed, int lod) {
        int rings = switch (lod) {
            case RiftRenderContext.LOD_HIGH -> 25;
            case RiftRenderContext.LOD_MEDIUM -> 17;
            default -> 11;
        };

        Random rng = new Random(seed * 341873128712L + 132897987541L);
        float[] spineX = new float[rings];
        float[] ringY = new float[rings];
        float[] leftX = new float[rings];
        float[] rightX = new float[rings];

        // Asymmetric violent kink parameters
        float sCurveAmp = 0.05f + rng.nextFloat() * 0.07f;
        float sCurveSign = rng.nextBoolean() ? 1.0f : -1.0f;
        float midBias = (rng.nextFloat() - 0.5f) * 0.14f;

        for (int i = 0; i < rings; i++) {
            float t = i / (float) (rings - 1); // 0 bottom -> 1 top
            ringY[i] = t - 0.5f;

            // Pinched razor tips at t=0 and t=1, wide violent belly in the middle
            float envelope = (float) Math.pow(Math.sin(t * Math.PI), 0.78);
            float kink = Mth.sin(t * Mth.TWO_PI) * sCurveAmp * sCurveSign * envelope
                    + midBias * envelope;
            float spineJitter = (i == 0 || i == rings - 1) ? 0.0f : (rng.nextFloat() - 0.5f) * 0.045f * envelope;
            spineX[i] = kink + spineJitter;

            // Jagged teeth along left and right torn lips
            float baseHalfW = 0.44f * envelope;
            float toothL = (i == 0 || i == rings - 1) ? 0.0f : (rng.nextFloat() - 0.42f) * 0.14f * envelope;
            float toothR = (i == 0 || i == rings - 1) ? 0.0f : (rng.nextFloat() - 0.42f) * 0.14f * envelope;

            leftX[i] = spineX[i] - Math.max(0.0f, baseHalfW + toothL);
            rightX[i] = spineX[i] + Math.max(0.0f, baseHalfW + toothR);
        }

        // Build Aperture Mesh: 2 quads per vertical strip (left half + right half)
        int quadCount = (rings - 1) * 2;
        float[] qx = new float[quadCount * 4];
        float[] qy = new float[quadCount * 4];
        float[] qu = new float[quadCount * 4];
        float[] qv = new float[quadCount * 4];
        float[] qe = new float[quadCount * 4];

        int idx = 0;
        for (int s = 0; s < rings - 1; s++) {
            float y0 = ringY[s];
            float y1 = ringY[s + 1];

            // Left half quad: (left0, spine0, spine1, left1)
            idx = writeQuad(qx, qy, qu, qv, qe, idx,
                    leftX[s], y0, 0.0f,
                    spineX[s], y0, 1.0f,
                    spineX[s + 1], y1, 1.0f,
                    leftX[s + 1], y1, 0.0f);

            // Right half quad: (spine0, right0, right1, spine1)
            idx = writeQuad(qx, qy, qu, qv, qe, idx,
                    spineX[s], y0, 1.0f,
                    rightX[s], y0, 0.0f,
                    rightX[s + 1], y1, 0.0f,
                    spineX[s + 1], y1, 1.0f);
        }

        RiftApertureMesh aperture = new RiftApertureMesh(quadCount, qx, qy, qu, qv, qe);

        // Precompute snapping tendrils around the widest mid-section
        int tendrilCount = (lod == RiftRenderContext.LOD_LOW) ? 0 : 8;
        int[] tRing = new int[tendrilCount];
        float[] tSide = new float[tendrilCount];
        float[] tLen = new float[tendrilCount];
        float[] tAng = new float[tendrilCount];
        float[] tPhase = new float[tendrilCount];

        for (int t = 0; t < tendrilCount; t++) {
            float frac = 0.22f + (t / (float) Math.max(1, tendrilCount - 1)) * 0.56f;
            tRing[t] = Mth.clamp((int) (frac * (rings - 1)), 2, rings - 3);
            tSide[t] = (t % 2 == 0) ? -1.0f : 1.0f;
            tLen[t] = 0.22f + rng.nextFloat() * 0.26f;
            tAng[t] = (rng.nextFloat() - 0.5f) * 1.15f;
            tPhase[t] = rng.nextFloat() * Mth.TWO_PI;
        }

        return new CachedTearGeometry(aperture, rings, spineX, ringY, leftX, rightX,
                tendrilCount, tRing, tSide, tLen, tAng, tPhase);
    }

    private static int writeQuad(
            float[] qx, float[] qy, float[] qu, float[] qv, float[] qe, int i,
            float x0, float y0, float e0,
            float x1, float y1, float e1,
            float x2, float y2, float e2,
            float x3, float y3, float e3) {
        qx[i] = x0; qy[i] = y0; qu[i] = x0 + 0.5f; qv[i] = y0 + 0.5f; qe[i] = e0;
        qx[i + 1] = x1; qy[i + 1] = y1; qu[i + 1] = x1 + 0.5f; qv[i + 1] = y1 + 0.5f; qe[i + 1] = e1;
        qx[i + 2] = x2; qy[i + 2] = y2; qu[i + 2] = x2 + 0.5f; qv[i + 2] = y2 + 0.5f; qe[i + 2] = e2;
        qx[i + 3] = x3; qy[i + 3] = y3; qu[i + 3] = x3 + 0.5f; qv[i + 3] = y3 + 0.5f; qe[i + 3] = e3;
        return i + 4;
    }
}
