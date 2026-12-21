package net.ganyusbathwater.oririmod.client.render.rift.interior;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.rift.RiftApertureMesh;
import net.ganyusbathwater.oririmod.client.render.rift.RiftRenderContext;
import net.ganyusbathwater.oririmod.entity.custom.RiftColorPalette;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Renders a deep, multi-layered dark-fantasy storm behind any {@link RiftApertureMesh}.
 * <p>
 * Uses Virtual Depth Parallax UV projection across Iris/Complementary-native {@link RenderType}s:
 * <ol>
 *     <li>Opaque void backing ({@code entitySolid}) — writes depth cleanly, blocks background bleed-through.</li>
 *     <li>Deep swirling storm clouds ({@code entityTranslucent}, depth 0.65) — rich saturated tempest.</li>
 *     <li>Mid-depth violent vortex streaks ({@code entityTranslucent}, depth 0.28) — counter-scrolling depth.</li>
 *     <li>Intermittent forked lightning arcs ({@code eyes}, depth 0.14) — thin selective bloom under Complementary.</li>
 * </ol>
 */
public final class StormInteriorRenderer implements IRiftInteriorRenderer {

    private static final ResourceLocation TEX_WHITE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_white.png");
    private static final ResourceLocation TEX_CLOUDS =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_storm_clouds.png");
    private static final ResourceLocation TEX_STREAKS =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_storm_streaks.png");

    private static final RenderType VOID_BACKING_TYPE = RenderType.entitySolid(TEX_WHITE);
    private static final RenderType CLOUDS_TYPE = RenderType.entityTranslucent(TEX_CLOUDS);
    private static final RenderType STREAKS_TYPE = RenderType.entityTranslucent(TEX_STREAKS);
    private static final RenderType LIGHTNING_TYPE = RenderType.eyes(TEX_WHITE);

    @Override
    public void renderInterior(RiftRenderContext ctx, RiftApertureMesh aperture) {
        if (aperture.quadCount <= 0 || ctx.openProgress <= 0.005f) {
            return;
        }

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

        // Scale-aware UV tiling so both 2-block and 80-block rifts stay crisp
        float maxDim = ctx.getMaxDimension();
        float tileScale = Mth.clamp((float) Math.sqrt(maxDim / 4.0f), 0.85f, 4.2f);
        float aspectX = (w / maxDim) * tileScale;
        float aspectY = (h / maxDim) * tileScale;

        // Parallax denominator clamped so grazing angles stay smooth without UV stretching
        float invVz = 1.0f / Math.max(Math.abs(ctx.viewLocalZ), 0.32f);
        float pDirX = ctx.viewLocalX * invVz * side;
        float pDirY = ctx.viewLocalY * invVz * side;

        // =====================================================================
        // PASS 1: Opaque Void Backing (writes depth, prevents background bleed)
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(VOID_BACKING_TYPE);
            float vr = RiftColorPalette.r(pal.getVoidBase());
            float vg = RiftColorPalette.g(pal.getVoidBase());
            float vb = RiftColorPalette.b(pal.getVoidBase());
            float z = 0.0f;

            for (int q = 0; q < aperture.quadCount; q++) {
                int i = q * 4;
                RiftApertureMesh.emitOrientedQuad(
                        vc, pose, mat,
                        aperture.x[i] * w, aperture.y[i] * h, 0.5f, 0.5f, 1.0f,
                        aperture.x[i + 1] * w, aperture.y[i + 1] * h, 0.5f, 0.5f, 1.0f,
                        aperture.x[i + 2] * w, aperture.y[i + 2] * h, 0.5f, 0.5f, 1.0f,
                        aperture.x[i + 3] * w, aperture.y[i + 3] * h, 0.5f, 0.5f, 1.0f,
                        z, side, vr, vg, vb, overlay, light
                );
            }
        }

        // =====================================================================
        // PASS 2: Deep Swirling Storm Clouds (Virtual Depth d = 0.65)
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(CLOUDS_TYPE);
            float pulse = 0.88f + 0.12f * Mth.sin(time * 0.07f + (ctx.seed & 0xFF));
            float cr = RiftColorPalette.r(pal.getStormPrimary()) * pulse;
            float cg = RiftColorPalette.g(pal.getStormPrimary()) * pulse;
            float cb = RiftColorPalette.b(pal.getStormPrimary()) * pulse;
            float z = side * eps;

            float depth = 0.65f;
            float pOffU = pDirX * depth * 0.45f;
            float pOffV = pDirY * depth * 0.45f;
            float scrollU = time * 0.0085f;
            float scrollV = time * 0.0055f;

            emitParallaxLayer(vc, pose, mat, aperture, w, h, z, side,
                    aspectX, aspectY, pOffU + scrollU, pOffV + scrollV,
                    cr, cg, cb, 0.92f, overlay, light);
        }

        // =====================================================================
        // PASS 3: Mid-Depth Violent Tempest Streaks (Virtual Depth d = 0.28)
        // =====================================================================
        if (ctx.lod <= RiftRenderContext.LOD_MEDIUM) {
            VertexConsumer vc = ctx.bufferSource.getBuffer(STREAKS_TYPE);
            float pulse = 0.82f + 0.18f * Mth.sin(time * 0.13f + 1.7f);
            float sr = RiftColorPalette.r(pal.getStormSecondary()) * pulse;
            float sg = RiftColorPalette.g(pal.getStormSecondary()) * pulse;
            float sb = RiftColorPalette.b(pal.getStormSecondary()) * pulse;
            float z = side * eps * 2.1f;

            float depth = 0.28f;
            float pOffU = pDirX * depth * 0.45f;
            float pOffV = pDirY * depth * 0.45f;
            float scrollU = -time * 0.017f;
            float scrollV = time * 0.011f;

            emitParallaxLayer(vc, pose, mat, aperture, w, h, z, side,
                    aspectX * 1.25f, aspectY * 1.25f, pOffU + scrollU, pOffV + scrollV,
                    sr, sg, sb, 0.78f, overlay, light);
        }

        // =====================================================================
        // PASS 4: Intermittent Forked Lightning Arcs (Selective Complementary Bloom)
        // =====================================================================
        if (ctx.lod <= RiftRenderContext.LOD_MEDIUM) {
            renderStormLightning(ctx, aperture, pose, mat, w, h, side * eps * 3.2f, side,
                    pDirX * 0.055f, pDirY * 0.055f, overlay, light);
        }
    }

    private static void emitParallaxLayer(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            RiftApertureMesh aperture, float w, float h, float z, float side,
            float scaleU, float scaleV, float offU, float offV,
            float r, float g, float b, float maxAlpha,
            int overlay, int light) {

        for (int q = 0; q < aperture.quadCount; q++) {
            int i = q * 4;
            float u0 = aperture.u[i] * scaleU + offU;
            float v0 = aperture.v[i] * scaleV + offV;
            float a0 = maxAlpha * Mth.clamp(0.28f + aperture.edgeFactor[i] * 0.72f, 0.0f, 1.0f);

            float u1 = aperture.u[i + 1] * scaleU + offU;
            float v1 = aperture.v[i + 1] * scaleV + offV;
            float a1 = maxAlpha * Mth.clamp(0.28f + aperture.edgeFactor[i + 1] * 0.72f, 0.0f, 1.0f);

            float u2 = aperture.u[i + 2] * scaleU + offU;
            float v2 = aperture.v[i + 2] * scaleV + offV;
            float a2 = maxAlpha * Mth.clamp(0.28f + aperture.edgeFactor[i + 2] * 0.72f, 0.0f, 1.0f);

            float u3 = aperture.u[i + 3] * scaleU + offU;
            float v3 = aperture.v[i + 3] * scaleV + offV;
            float a3 = maxAlpha * Mth.clamp(0.28f + aperture.edgeFactor[i + 3] * 0.72f, 0.0f, 1.0f);

            RiftApertureMesh.emitOrientedQuad(
                    vc, pose, mat,
                    aperture.x[i] * w, aperture.y[i] * h, u0, v0, a0,
                    aperture.x[i + 1] * w, aperture.y[i + 1] * h, u1, v1, a1,
                    aperture.x[i + 2] * w, aperture.y[i + 2] * h, u2, v2, a2,
                    aperture.x[i + 3] * w, aperture.y[i + 3] * h, u3, v3, a3,
                    z, side, r, g, b, overlay, light
            );
        }
    }

    /**
     * Draws intermittent, jagged forked lightning flashes inside the storm aperture.
     * Anchors start/end points directly to interior quads of {@code aperture} so bolts
     * naturally conform to both Brute Force tears and Cracked Glass fissures.
     */
    private static void renderStormLightning(
            RiftRenderContext ctx, RiftApertureMesh aperture,
            PoseStack.Pose pose, Matrix4f mat,
            float w, float h, float z, float side,
            float parallaxX, float parallaxY,
            int overlay, int light) {

        // 2 independent lightning channels with staggered periods
        int channels = (ctx.lod == RiftRenderContext.LOD_HIGH) ? 2 : 1;
        VertexConsumer vc = null;

        float lr = RiftColorPalette.r(ctx.palette.getLightningCore()) * 0.88f;
        float lg = RiftColorPalette.g(ctx.palette.getLightningCore()) * 0.88f;
        float lb = RiftColorPalette.b(ctx.palette.getLightningCore()) * 0.88f;

        for (int c = 0; c < channels; c++) {
            float period = (c == 0) ? 26.0f : 37.0f;
            float phaseOffset = ((ctx.seed * (c + 1) * 31) & 0xFF) * 0.13f;
            float t = ctx.time + phaseOffset;
            int bucket = (int) Math.floor(t / period);
            float localT = t - bucket * period;

            // Flash lasts ~5.5 ticks with violent double-flicker decay
            if (localT > 5.5f) continue;

            float flicker = (localT < 1.2f) ? 1.0f
                    : (localT < 2.2f) ? 0.35f
                    : (localT < 3.4f) ? 0.92f
                    : Math.max(0.0f, 1.0f - (localT - 3.4f) / 2.1f);
            if (flicker <= 0.05f) continue;

            if (vc == null) {
                vc = ctx.bufferSource.getBuffer(LIGHTNING_TYPE);
            }

            int h1 = hashInt(ctx.seed ^ (bucket * 7919) ^ (c * 104729));
            int h2 = hashInt(h1 ^ 0x5BF03635);

            int qStart = Math.floorMod(h1, aperture.quadCount);
            int qEnd = Math.floorMod(h2, aperture.quadCount);
            if (qStart == qEnd && aperture.quadCount > 1) {
                qEnd = (qEnd + aperture.quadCount / 2) % aperture.quadCount;
            }

            // Quad midpoints (scaled slightly inward so bolts sit cleanly inside the opening)
            float sx = quadCenterX(aperture, qStart) * 0.82f + parallaxX * 0.25f;
            float sy = quadCenterY(aperture, qStart) * 0.82f + parallaxY * 0.25f;
            float ex = quadCenterX(aperture, qEnd) * 0.82f + parallaxX * 0.25f;
            float ey = quadCenterY(aperture, qEnd) * 0.82f + parallaxY * 0.25f;

            float thickness = Math.max(0.012f, Math.min(w, h) * 0.0085f);
            int segs = 5;
            float prevX = sx * w;
            float prevY = sy * h;
            float dx = (ex - sx) * w;
            float dy = (ey - sy) * h;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 0.05f) continue;
            float perpX = -dy / len;
            float perpY = dx / len;
            float jitterAmp = Math.min(len * 0.16f, Math.min(w, h) * 0.08f);

            for (int s = 1; s <= segs; s++) {
                float frac = s / (float) segs;
                float nx = sx * w + dx * frac;
                float ny = sy * h + dy * frac;
                if (s < segs) {
                    float rand = (hashFloat(h1 + s * 97) - 0.5f) * 2.0f;
                    nx += perpX * rand * jitterAmp;
                    ny += perpY * rand * jitterAmp;
                }
                emitBoltSegment(vc, pose, mat, prevX, prevY, nx, ny, thickness, z, side,
                        lr, lg, lb, flicker * 0.92f, overlay, light);

                // Small fork branch off segment 2
                if (s == 2 && ctx.lod == RiftRenderContext.LOD_HIGH) {
                    float fSign = ((h2 & 1) == 0) ? 1.0f : -1.0f;
                    float bx = nx + (dx * 0.22f + perpX * fSign * jitterAmp * 1.4f);
                    float by = ny + (dy * 0.22f + perpY * fSign * jitterAmp * 1.4f);
                    emitBoltSegment(vc, pose, mat, nx, ny, bx, by, thickness * 0.55f, z, side,
                            lr, lg, lb, flicker * 0.65f, overlay, light);
                }
                prevX = nx;
                prevY = ny;
            }
        }
    }

    private static void emitBoltSegment(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float x1, float y1,
            float halfWidth, float z, float side,
            float r, float g, float b, float alpha,
            int overlay, int light) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float px = (-dy / len) * halfWidth;
        float py = (dx / len) * halfWidth;

        RiftApertureMesh.emitOrientedQuad(
                vc, pose, mat,
                x0 - px, y0 - py, 0.5f, 0.5f, alpha,
                x0 + px, y0 + py, 0.5f, 0.5f, alpha,
                x1 + px, y1 + py, 0.5f, 0.5f, alpha,
                x1 - px, y1 - py, 0.5f, 0.5f, alpha,
                z, side, r, g, b, overlay, light
        );
    }

    private static float quadCenterX(RiftApertureMesh mesh, int q) {
        int i = q * 4;
        return (mesh.x[i] + mesh.x[i + 1] + mesh.x[i + 2] + mesh.x[i + 3]) * 0.25f;
    }

    private static float quadCenterY(RiftApertureMesh mesh, int q) {
        int i = q * 4;
        return (mesh.y[i] + mesh.y[i + 1] + mesh.y[i + 2] + mesh.y[i + 3]) * 0.25f;
    }

    private static int hashInt(int n) {
        n = (n ^ 61) ^ (n >>> 16);
        n += (n << 3);
        n ^= (n >>> 4);
        n *= 0x27d4eb2d;
        return n ^ (n >>> 15);
    }

    private static float hashFloat(int n) {
        return (hashInt(n) & 0x7FFFFFFF) / (float) 0x7FFFFFFF;
    }
}
