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
 * End-Portal-inspired pseudo-3D Star Sky interior renderer.
 * <p>
 * Projects 3 distinct virtual starfield planes behind any {@link RiftApertureMesh} using
 * per-vertex perspective ray-plane intersection from the player's camera position in local
 * rift space. As the player moves, each depth layer shifts at its true optical parallax rate:
 * <ol>
 *     <li><b>Opaque Deep Cosmos Backing</b> ({@code entitySolid}): Ultra-dark palette-tinted void.</li>
 *     <li><b>Layer 1 — Far Deep Space</b> ({@code entityTranslucent}, virtual depth 14.0): Tiny dense
 *         distant stars + faint palette-tinted nebula dust.</li>
 *     <li><b>Layer 2 — Mid-Space Starfield</b> ({@code entityTranslucent}, virtual depth 6.2): Crisp
 *         medium stars rotated/offset to eliminate any repeating pattern.</li>
 *     <li><b>Layer 3 — Near Hero Stars</b> ({@code eyes}, virtual depth 2.2): Sparse 4-point diamond
 *         sparkle stars with delicate Complementary Shaders bloom twinkle.</li>
 * </ol>
 */
public final class StarSkyInteriorRenderer implements IRiftInteriorRenderer {

    private static final ResourceLocation TEX_STARS_FAR =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_stars_far.png");
    private static final ResourceLocation TEX_STARS_MID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_stars_mid.png");
    private static final ResourceLocation TEX_STARS_NEAR =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_stars_near.png");

    // ZERO entityTranslucent passes! Under Iris + Complementary Shaders, entitySolid & entityCutout
    // bypass the expensive gbuffers_translucent SSR/refraction pipeline completely!
    private static final RenderType STARS_FAR_TYPE = RenderType.entitySolid(TEX_STARS_FAR);
    private static final RenderType STARS_MID_TYPE = RenderType.entityCutout(TEX_STARS_MID);
    private static final RenderType STARS_NEAR_TYPE = RenderType.eyes(TEX_STARS_NEAR);

    // Precomputed rotation cosines/sines so the 3 star layers never align into a visible grid
    private static final float COS_MID = 0.8829476f;  // cos(28 deg)
    private static final float SIN_MID = 0.4694716f;  // sin(28 deg)
    private static final float COS_NEAR = 0.7880108f; // cos(-38 deg)
    private static final float SIN_NEAR = -0.6156615f;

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

        // Exact unnormalized camera coordinates in local rift space (in world blocks)
        float camX = ctx.camLocalPosX;
        float camY = ctx.camLocalPosY;
        // Clamp |camZ| smoothly so standing nearly edge-on never stretches UVs to infinity
        float maxDim = ctx.getMaxDimension();
        float safeCamZ = Math.max(Math.abs(ctx.camLocalPosZ), 1.4f + maxDim * 0.06f);

        // Deterministic per-rift cosmic coordinate seed so different rifts look into different parts of space
        float seedOffU = ((ctx.seed & 0xFF) / 255.0f) * 3.7f;
        float seedOffV = (((ctx.seed >>> 8) & 0xFF) / 255.0f) * 3.7f;

        // Scale-aware tile size factor so 2-block rifts have rich star density and 80-block rifts stay razor-crisp
        float scaleFactor = Mth.clamp((float) Math.sqrt(maxDim / 6.0f), 0.75f, 3.2f);

        // =====================================================================
        // LAYER 1: Opaque Deep Space Void + Nebula Dust + Distant Stars (entitySolid!)
        // Writes depth cleanly AND renders the entire far starfield in 1 ultra-fast pass.
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(STARS_FAR_TYPE);
            float twinkle = 0.88f + 0.12f * Mth.sin(time * 0.055f + seedOffU);
            float fr = Mth.lerp(0.45f, 0.92f, RiftColorPalette.r(pal.getStormPrimary())) * twinkle;
            float fg = Mth.lerp(0.45f, 0.94f, RiftColorPalette.g(pal.getStormPrimary())) * twinkle;
            float fb = Mth.lerp(0.45f, 1.00f, RiftColorPalette.b(pal.getStormPrimary())) * twinkle;

            float depth = 14.0f * scaleFactor;
            float invTile = 1.0f / (11.5f * scaleFactor);
            float driftU = seedOffU + time * 0.00055f;
            float driftV = seedOffV + time * 0.00035f;

            emitPerspectiveStarLayer(vc, pose, mat, aperture, w, h, 0.0f, side,
                    camX, camY, safeCamZ, depth, invTile,
                    1.0f, 0.0f, driftU, driftV,
                    fr, fg, fb, 1.0f, overlay, light);
        }

        // =====================================================================
        // LAYER 2: Mid-Space Crisp Starfield (entityCutout — discards ~96% empty pixels!)
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(STARS_MID_TYPE);
            float twinkle = 0.86f + 0.14f * Mth.sin(time * 0.095f + seedOffV * 2.1f);
            float mr = Mth.lerp(0.28f, 0.96f, RiftColorPalette.r(pal.getStormSecondary())) * twinkle;
            float mg = Mth.lerp(0.28f, 0.97f, RiftColorPalette.g(pal.getStormSecondary())) * twinkle;
            float mb = Mth.lerp(0.28f, 1.00f, RiftColorPalette.b(pal.getStormSecondary())) * twinkle;

            float depth = 6.2f * scaleFactor;
            float invTile = 1.0f / (7.2f * scaleFactor);
            float driftU = seedOffU * 1.7f - time * 0.0011f;
            float driftV = seedOffV * 1.3f + time * 0.0007f;

            emitPerspectiveStarLayer(vc, pose, mat, aperture, w, h, side * eps * 1.2f, side,
                    camX, camY, safeCamZ, depth, invTile,
                    COS_MID, SIN_MID, driftU, driftV,
                    mr, mg, mb, 1.0f, overlay, light);
        }

        // =====================================================================
        // LAYER 3: Near Foreground 4-Point Hero Stars (additive eyes pass, Complementary bloom)
        // =====================================================================
        if (ctx.lod <= RiftRenderContext.LOD_MEDIUM) {
            VertexConsumer vc = ctx.bufferSource.getBuffer(STARS_NEAR_TYPE);
            float twinkle = 0.78f + 0.14f * Mth.sin(time * 0.16f + seedOffU * 3.3f);
            float nr = Mth.lerp(0.22f, 0.95f, RiftColorPalette.r(pal.getLightningCore())) * twinkle;
            float ng = Mth.lerp(0.22f, 0.96f, RiftColorPalette.g(pal.getLightningCore())) * twinkle;
            float nb = Mth.lerp(0.22f, 1.00f, RiftColorPalette.b(pal.getLightningCore())) * twinkle;

            float depth = 2.2f * scaleFactor;
            float invTile = 1.0f / (5.4f * scaleFactor);
            float driftU = seedOffU * 2.4f + time * 0.0018f;
            float driftV = seedOffV * 2.1f - time * 0.0012f;

            emitPerspectiveStarLayer(vc, pose, mat, aperture, w, h, side * eps * 2.4f, side,
                    camX, camY, safeCamZ, depth, invTile,
                    COS_NEAR, SIN_NEAR, driftU, driftV,
                    nr, ng, nb, 0.94f, overlay, light);
        }
    }

    /**
     * Computes exact per-vertex perspective ray-plane intersection against a virtual star plane
     * located at {@code depth} blocks behind the rift aperture.
     */
    private static void emitPerspectiveStarLayer(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            RiftApertureMesh aperture, float w, float h, float z, float side,
            float camX, float camY, float safeCamZ, float depth, float invTile,
            float rotCos, float rotSin, float offU, float offV,
            float r, float g, float b, float maxAlpha,
            int overlay, int light) {

        float depthRatio = depth / safeCamZ;

        for (int q = 0; q < aperture.quadCount; q++) {
            int i = q * 4;

            float x0 = aperture.x[i] * w,     y0 = aperture.y[i] * h;
            float x1 = aperture.x[i + 1] * w, y1 = aperture.y[i + 1] * h;
            float x2 = aperture.x[i + 2] * w, y2 = aperture.y[i + 2] * h;
            float x3 = aperture.x[i + 3] * w, y3 = aperture.y[i + 3] * h;

            // Project ray (cam -> vertex) onto virtual star plane at z = -side * depth
            float p0x = (x0 + (x0 - camX) * depthRatio) * invTile;
            float p0y = (y0 + (y0 - camY) * depthRatio) * invTile;
            float p1x = (x1 + (x1 - camX) * depthRatio) * invTile;
            float p1y = (y1 + (y1 - camY) * depthRatio) * invTile;
            float p2x = (x2 + (x2 - camX) * depthRatio) * invTile;
            float p2y = (y2 + (y2 - camY) * depthRatio) * invTile;
            float p3x = (x3 + (x3 - camX) * depthRatio) * invTile;
            float p3y = (y3 + (y3 - camY) * depthRatio) * invTile;

            // Apply per-layer rotation + slow cosmic drift
            float u0 = p0x * rotCos - p0y * rotSin + offU;
            float v0 = p0x * rotSin + p0y * rotCos + offV;
            float u1 = p1x * rotCos - p1y * rotSin + offU;
            float v1 = p1x * rotSin + p1y * rotCos + offV;
            float u2 = p2x * rotCos - p2y * rotSin + offU;
            float v2 = p2x * rotSin + p2y * rotCos + offV;
            float u3 = p3x * rotCos - p3y * rotSin + offU;
            float v3 = p3x * rotSin + p3y * rotCos + offV;

            // Soft vignette near outer aperture boundary so stars feel recessed inside the tear
            float a0 = maxAlpha * Mth.clamp(0.35f + aperture.edgeFactor[i] * 0.65f, 0.0f, 1.0f);
            float a1 = maxAlpha * Mth.clamp(0.35f + aperture.edgeFactor[i + 1] * 0.65f, 0.0f, 1.0f);
            float a2 = maxAlpha * Mth.clamp(0.35f + aperture.edgeFactor[i + 2] * 0.65f, 0.0f, 1.0f);
            float a3 = maxAlpha * Mth.clamp(0.35f + aperture.edgeFactor[i + 3] * 0.65f, 0.0f, 1.0f);

            RiftApertureMesh.emitOrientedQuad(
                    vc, pose, mat,
                    x0, y0, u0, v0, a0,
                    x1, y1, u1, v1, a1,
                    x2, y2, u2, v2, a2,
                    x3, y3, u3, v3, a3,
                    z, side, r, g, b, overlay, light
            );
        }
    }
}
