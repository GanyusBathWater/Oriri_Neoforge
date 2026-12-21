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

import java.util.Arrays;
import java.util.Random;

/**
 * Renders Oriri's signature "Obsidian-Crystal Reality Fracture" (Cracked Glass frame style):
 * <ul>
 *     <li><b>Asymmetric Shattered-Pane Aperture:</b> An irregular, elongated broken-glass punch-out
 *         (zero star symmetry) with guaranteed CCW winding and seamless fracture-aligned edges.</li>
 *     <li><b>Thick-Glass Double-Edge Cracks:</b> Razor-thin white specular fracture lines paired
 *         directly beside hairline dark fault shadows, with subtle palette energy bleed near the
 *         broken hole and view-dependent anisotropic light glints as the player moves.</li>
 *     <li><b>3-Tier Line-Weight Hierarchy:</b> Dense micro-crazing right around the impact hole,
 *         crisp jagged fault lines, and ultra-fine hairline stress fractures tapering to zero.</li>
 *     <li><b>Micro-Splinters:</b> Small, razor-sharp angular obsidian-glass splinters with bright
 *         white specular bevels drifting subtly in 3D space around the shattered opening.</li>
 *     <li><b>Two-Stage Opening Choreography:</b> White glass cracks spiderweb across empty space
 *         first ({@code openProgress 0.0 -> 0.45}), then the center violently shatters open into
 *         the interior dimension ({@code 0.32 -> 1.0}).</li>
 * </ul>
 */
public final class CrackedGlassFrameRenderer implements IRiftFrameRenderer {

    private static final ResourceLocation TEX_WHITE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_white.png");

    private static final RenderType CRACK_SOLID_TRANSLUCENT = RenderType.entityTranslucent(TEX_WHITE);
    private static final RenderType RIM_GLINT_TYPE = RenderType.eyes(TEX_WHITE);

    private static final class CachedFractureGeometry {
        final RiftApertureMesh aperture;

        // Rim segments along the broken hole perimeter
        final int rimCount;
        final float[] rimX0, rimY0, rimX1, rimY1;
        final float[] rimDirX, rimDirY;

        // Crack segments (primary faults + dense inner crazing + sparse outer stress cracks + forks)
        final int crackCount;
        final float[] cX0, cY0, cX1, cY1;
        final float[] cW0, cW1;
        final float[] cA0, cA1;
        final float[] cDirX, cDirY;
        final float[] cRevealStart, cRevealEnd;
        final boolean[] cHasShadow;
        final boolean[] cNearHoleBleed;

        // Tiny razor-sharp triangular/diamond floating glass splinters
        final int splinterCount;
        final float[] spCenterX, spCenterY;
        final float[] spV0x, spV0y, spV1x, spV1y, spV2x, spV2y; // local triangle offsets
        final float[] spDirX, spDirY;
        final float[] spZOffset;
        final float[] spPhase;

        CachedFractureGeometry(
                RiftApertureMesh aperture,
                int rimCount, float[] rimX0, float[] rimY0, float[] rimX1, float[] rimY1,
                float[] rimDirX, float[] rimDirY,
                int crackCount, float[] cX0, float[] cY0, float[] cX1, float[] cY1,
                float[] cW0, float[] cW1, float[] cA0, float[] cA1,
                float[] cDirX, float[] cDirY,
                float[] cRevealStart, float[] cRevealEnd,
                boolean[] cHasShadow, boolean[] cNearHoleBleed,
                int splinterCount, float[] spCenterX, float[] spCenterY,
                float[] spV0x, float[] spV0y, float[] spV1x, float[] spV1y, float[] spV2x, float[] spV2y,
                float[] spDirX, float[] spDirY, float[] spZOffset, float[] spPhase) {
            this.aperture = aperture;
            this.rimCount = rimCount;
            this.rimX0 = rimX0; this.rimY0 = rimY0; this.rimX1 = rimX1; this.rimY1 = rimY1;
            this.rimDirX = rimDirX; this.rimDirY = rimDirY;
            this.crackCount = crackCount;
            this.cX0 = cX0; this.cY0 = cY0; this.cX1 = cX1; this.cY1 = cY1;
            this.cW0 = cW0; this.cW1 = cW1; this.cA0 = cA0; this.cA1 = cA1;
            this.cDirX = cDirX; this.cDirY = cDirY;
            this.cRevealStart = cRevealStart; this.cRevealEnd = cRevealEnd;
            this.cHasShadow = cHasShadow; this.cNearHoleBleed = cNearHoleBleed;
            this.splinterCount = splinterCount;
            this.spCenterX = spCenterX; this.spCenterY = spCenterY;
            this.spV0x = spV0x; this.spV0y = spV0y;
            this.spV1x = spV1x; this.spV1y = spV1y;
            this.spV2x = spV2x; this.spV2y = spV2y;
            this.spDirX = spDirX; this.spDirY = spDirY;
            this.spZOffset = spZOffset; this.spPhase = spPhase;
        }
    }

    @Override
    public RiftApertureMesh getApertureMesh(int seed, int lod) {
        return getOrBuildGeometry(seed, lod).aperture;
    }

    /**
     * Computes the Stage-2 shatter factor (0 while cracks are still spiderwebbing, 0 -> 1 as center shatters).
     */
    public static float computeShatterScale(float openProgress) {
        float t = Mth.clamp((openProgress - 0.32f) / 0.68f, 0.0f, 1.0f);
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv; // snappy cubic shatter-out
    }

    @Override
    public void renderFrame(RiftRenderContext ctx) {
        if (ctx.openProgress <= 0.005f) return;

        CachedFractureGeometry geo = getOrBuildGeometry(ctx.seed, ctx.lod);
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
        float open = ctx.openProgress;
        float shatter = computeShatterScale(open);

        float vX = ctx.viewLocalX;
        float vY = ctx.viewLocalY;

        // Palette colors for subtle energy bleed & obsidian shadow tint
        float voidR = RiftColorPalette.r(pal.getVoidBase()) * 0.45f;
        float voidG = RiftColorPalette.g(pal.getVoidBase()) * 0.45f;
        float voidB = RiftColorPalette.b(pal.getVoidBase()) * 0.45f;

        float bleedR = RiftColorPalette.r(pal.getFrameEdge());
        float bleedG = RiftColorPalette.g(pal.getFrameEdge());
        float bleedB = RiftColorPalette.b(pal.getFrameEdge());

        // =====================================================================
        // LAYER 1: Dark Obsidian Fault Shadows + Crisp White Specular Glass Cracks
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(CRACK_SOLID_TRANSLUCENT);
            float zShadow = side * eps * 4.0f;
            float zBleed = side * eps * 4.3f;
            float zWhite = side * eps * 4.6f;

            for (int c = 0; c < geo.crackCount; c++) {
                float rev = Mth.clamp((open - geo.cRevealStart[c]) / Math.max(0.01f, geo.cRevealEnd[c] - geo.cRevealStart[c]), 0.0f, 1.0f);
                if (rev <= 0.01f) continue;

                float x0 = geo.cX0[c] * w;
                float y0 = geo.cY0[c] * h;
                float x1 = Mth.lerp(rev, geo.cX0[c], geo.cX1[c]) * w;
                float y1 = Mth.lerp(rev, geo.cY0[c], geo.cY1[c]) * h;

                float dx = geo.cDirX[c];
                float dy = geo.cDirY[c];
                float px = -dy;
                float py = dx;

                float scaleMin = Math.min(w, h);
                float hw0 = geo.cW0[c] * scaleMin;
                float hw1 = Mth.lerp(rev, geo.cW0[c], geo.cW1[c]) * scaleMin;
                float a0 = geo.cA0[c];
                float a1 = Mth.lerp(rev, geo.cA0[c], geo.cA1[c]);

                // View-dependent anisotropic glass glint: cracks catch light dynamically as you strafe!
                float align = Math.abs(dx * vX + dy * vY);
                float glint = 0.62f + 0.38f * align;

                // 1a. Hairline dark fracture shadow offset slightly beside the white specular line (thick-glass illusion!)
                if (geo.cHasShadow[c]) {
                    float shOff = hw0 * 1.15f;
                    emitSegment(vc, pose, mat,
                            x0 + px * shOff, y0 + py * shOff,
                            x1 + px * shOff * 0.6f, y1 + py * shOff * 0.6f,
                            px, py, hw0 * 1.05f, hw1 * 0.95f,
                            zShadow, side, voidR, voidG, voidB, a0 * 0.72f, a1 * 0.65f, overlay, light);
                }

                // 1b. Subtle storm-color energy bleed only on the innermost faults touching the shattered hole
                if (geo.cNearHoleBleed[c] && shatter > 0.05f) {
                    emitSegment(vc, pose, mat,
                            x0, y0, x1, y1,
                            px, py, hw0 * 2.1f, hw1 * 1.5f,
                            zBleed, side, bleedR, bleedG, bleedB, a0 * 0.36f * shatter, a1 * 0.14f * shatter, overlay, light);
                }

                // 1c. Razor-thin gleaming white glass-fracture specular core
                float wr = Math.min(1.0f, 0.95f * glint + 0.05f);
                float wg = Math.min(1.0f, 0.98f * glint + 0.02f);
                float wb = 1.0f;
                emitSegment(vc, pose, mat,
                        x0, y0, x1, y1,
                        px, py, hw0, hw1,
                        zWhite, side, wr, wg, wb, a0 * glint, a1 * glint, overlay, light);
            }
        }

        // =====================================================================
        // LAYER 2: Double-Bevel Impact Hole Rim (Front Specular + Offset 3D Back-Face Ghost)
        // =====================================================================
        if (shatter > 0.01f) {
            float scaleMin = Math.min(w, h);

            // 2a. Dark inner rim lip + faint 3D "back pane" ghost edge for thick-glass depth
            {
                VertexConsumer vc = ctx.bufferSource.getBuffer(CRACK_SOLID_TRANSLUCENT);
                float zDarkLip = side * eps * 4.8f;
                float zBackPane = side * (eps * 5.8f + scaleMin * 0.006f);
                // Parallax-shifted ghost rim mimics the front/back thickness of a shattered pane of reality
                float ghostShiftX = -vX * scaleMin * 0.008f;
                float ghostShiftY = -vY * scaleMin * 0.008f;

                for (int r = 0; r < geo.rimCount; r++) {
                    float x0 = geo.rimX0[r] * w * shatter;
                    float y0 = geo.rimY0[r] * h * shatter;
                    float x1 = geo.rimX1[r] * w * shatter;
                    float y1 = geo.rimY1[r] * h * shatter;
                    float px = -geo.rimDirY[r];
                    float py = geo.rimDirX[r];

                    // Dark inner contrast lip
                    emitSegment(vc, pose, mat, x0, y0, x1, y1, px, py,
                            scaleMin * 0.0038f, scaleMin * 0.0038f,
                            zDarkLip, side, voidR, voidG, voidB, 0.85f * shatter, 0.85f * shatter, overlay, light);

                    // Faint offset glass-thickness bevel edge
                    if (ctx.lod <= RiftRenderContext.LOD_MEDIUM) {
                        emitSegment(vc, pose, mat,
                                x0 + ghostShiftX, y0 + ghostShiftY,
                                x1 + ghostShiftX, y1 + ghostShiftY,
                                px, py, scaleMin * 0.0018f, scaleMin * 0.0018f,
                                zBackPane, side, 0.90f, 0.96f, 1.0f, 0.36f * shatter, 0.36f * shatter, overlay, light);
                    }
                }
            }

            // 2b. Razor-sharp gleaming white rim highlight (selective Complementary bloom)
            {
                VertexConsumer vc = ctx.bufferSource.getBuffer(RIM_GLINT_TYPE);
                float zRim = side * eps * 5.3f;
                float pulse = 0.78f + 0.14f * Mth.sin(time * 0.22f);
                float lr = Mth.lerp(0.20f, 0.94f, RiftColorPalette.r(pal.getLightningCore())) * pulse;
                float lg = Mth.lerp(0.20f, 0.97f, RiftColorPalette.g(pal.getLightningCore())) * pulse;
                float lb = Mth.lerp(0.20f, 1.00f, RiftColorPalette.b(pal.getLightningCore())) * pulse;

                for (int r = 0; r < geo.rimCount; r++) {
                    float x0 = geo.rimX0[r] * w * shatter;
                    float y0 = geo.rimY0[r] * h * shatter;
                    float x1 = geo.rimX1[r] * w * shatter;
                    float y1 = geo.rimY1[r] * h * shatter;
                    float px = -geo.rimDirY[r];
                    float py = geo.rimDirX[r];

                    float align = Math.abs(geo.rimDirX[r] * vX + geo.rimDirY[r] * vY);
                    float glint = 0.72f + 0.28f * align;

                    emitSegment(vc, pose, mat, x0, y0, x1, y1, px, py,
                            scaleMin * 0.0028f, scaleMin * 0.0028f,
                            zRim, side, lr * glint, lg * glint, lb * glint, 0.92f * shatter, 0.92f * shatter, overlay, light);
                }
            }
        }

        // =====================================================================
        // LAYER 3: Tiny Razor-Sharp Floating Obsidian-Glass Micro-Splinters
        // =====================================================================
        if (geo.splinterCount > 0 && shatter > 0.05f && ctx.lod <= RiftRenderContext.LOD_MEDIUM) {
            VertexConsumer vc = ctx.bufferSource.getBuffer(CRACK_SOLID_TRANSLUCENT);
            float scaleMin = Math.min(w, h);
            int activeSplinters = (ctx.lod == RiftRenderContext.LOD_HIGH)
                    ? geo.splinterCount
                    : Math.min(6, geo.splinterCount);

            for (int s = 0; s < activeSplinters; s++) {
                float phase = geo.spPhase[s];
                float floatOsc = Mth.sin(time * 0.085f + phase) * 0.28f + 0.72f;
                float drift = scaleMin * 0.042f * shatter * floatOsc;
                float wobble = Mth.sin(time * 0.11f + phase * 1.3f) * 0.14f;
                float cosW = Mth.cos(wobble);
                float sinW = Mth.sin(wobble);

                float cx = geo.spCenterX[s] * w * shatter + geo.spDirX[s] * drift;
                float cy = geo.spCenterY[s] * h * shatter + geo.spDirY[s] * drift;
                float z = side * (eps * 6.0f + geo.spZOffset[s] * scaleMin * 0.022f * shatter);

                float v0x = cx + (geo.spV0x[s] * cosW - geo.spV0y[s] * sinW) * scaleMin * shatter;
                float v0y = cy + (geo.spV0x[s] * sinW + geo.spV0y[s] * cosW) * scaleMin * shatter;
                float v1x = cx + (geo.spV1x[s] * cosW - geo.spV1y[s] * sinW) * scaleMin * shatter;
                float v1y = cy + (geo.spV1x[s] * sinW + geo.spV1y[s] * cosW) * scaleMin * shatter;
                float v2x = cx + (geo.spV2x[s] * cosW - geo.spV2y[s] * sinW) * scaleMin * shatter;
                float v2y = cy + (geo.spV2x[s] * sinW + geo.spV2y[s] * cosW) * scaleMin * shatter;

                // Dark smoked-glass triangular splinter body (degenerate quad v0, v1, v2, v2)
                float bodyAlpha = 0.46f * shatter;
                RiftApertureMesh.emitOrientedQuad(
                        vc, pose, mat,
                        v0x, v0y, 0.5f, 0.5f, bodyAlpha,
                        v1x, v1y, 0.5f, 0.5f, bodyAlpha,
                        v2x, v2y, 0.5f, 0.5f, bodyAlpha,
                        v2x, v2y, 0.5f, 0.5f, bodyAlpha,
                        z, side, voidR * 1.4f, voidG * 1.4f, voidB * 1.4f, overlay, light
                );

                // Crisp bright-white specular glass edges on the splinter (makes it gleam like crystal!)
                float edgeGlint = 0.72f + 0.28f * Math.abs(Mth.cos(phase + time * 0.07f + vX * 2.5f));
                float edgeW = scaleMin * 0.0016f;
                emitSimpleEdge(vc, pose, mat, v0x, v0y, v1x, v1y, edgeW, z + side * eps * 0.3f, side,
                        0.96f * edgeGlint, 0.98f * edgeGlint, 1.0f, 0.88f * shatter, overlay, light);
                emitSimpleEdge(vc, pose, mat, v1x, v1y, v2x, v2y, edgeW, z + side * eps * 0.3f, side,
                        0.96f * edgeGlint, 0.98f * edgeGlint, 1.0f, 0.72f * shatter, overlay, light);
            }
        }
    }

    private static void emitSegment(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float x1, float y1,
            float px, float py, float hw0, float hw1,
            float z, float side,
            float r, float g, float b, float a0, float a1,
            int overlay, int light) {
        RiftApertureMesh.emitOrientedQuad(
                vc, pose, mat,
                x0 - px * hw0, y0 - py * hw0, 0.5f, 0.5f, a0,
                x0 + px * hw0, y0 + py * hw0, 0.5f, 0.5f, a0,
                x1 + px * hw1, y1 + py * hw1, 0.5f, 0.5f, a1,
                x1 - px * hw1, y1 - py * hw1, 0.5f, 0.5f, a1,
                z, side, r, g, b, overlay, light
        );
    }

    private static void emitSimpleEdge(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float x1, float y1,
            float hw, float z, float side,
            float r, float g, float b, float a,
            int overlay, int light) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float px = -dy / len;
        float py = dx / len;
        emitSegment(vc, pose, mat, x0, y0, x1, y1, px, py, hw, hw, z, side, r, g, b, a, a, overlay, light);
    }

    private static CachedFractureGeometry getOrBuildGeometry(int seed, int lod) {
        return RiftMeshCache.getOrBuild(seed, RiftFrameStyle.CRACKED_GLASS.ordinal(), lod,
                () -> buildGeometry(seed, lod));
    }

    private static CachedFractureGeometry buildGeometry(int seed, int lod) {
        int rayCount = switch (lod) {
            case RiftRenderContext.LOD_HIGH -> 13;
            case RiftRenderContext.LOD_MEDIUM -> 10;
            default -> 7;
        };
        int segsPerRay = (lod == RiftRenderContext.LOD_LOW) ? 3 : 5;

        Random rng = new Random(seed * 2685821657736338717L + 1099511628211L);
        float centerX = (rng.nextFloat() - 0.5f) * 0.04f;
        float centerY = (rng.nextFloat() - 0.5f) * 0.04f;

        // Asymmetric violent impact axis (prevents any symmetric circular/star look!)
        float impactAngle = (rng.nextFloat() - 0.5f) * 1.1f; // tilted diagonal/vertical shatter axis
        float cosA = Mth.cos(impactAngle);
        float sinA = Mth.sin(impactAngle);

        // 1. Generate irregular, clustered fracture angles around the impact center
        float[] angles = new float[rayCount];
        for (int r = 0; r < rayCount; r++) {
            float base = (r / (float) rayCount) * Mth.TWO_PI;
            angles[r] = base + (rng.nextFloat() - 0.5f) * (Mth.TWO_PI / rayCount) * 0.58f;
        }
        Arrays.sort(angles);

        // 2. Build an asymmetric shattered-pane punch-out hole (elongated + stepped angular shards)
        float[] holeX = new float[rayCount];
        float[] holeY = new float[rayCount];
        float[] holeR = new float[rayCount];

        // Pick 2 non-adjacent major shard-punchout directions along the impact axis
        int majorA = rng.nextInt(rayCount);
        int majorB = (majorA + rayCount / 2 + (rng.nextBoolean() ? 1 : -1) + rayCount) % rayCount;

        for (int r = 0; r < rayCount; r++) {
            float ang = angles[r];
            // Elongate along the impact axis (1.38x along axis, 0.72x perpendicular)
            float dirX = Mth.cos(ang);
            float dirY = Mth.sin(ang);
            float axisDot = dirX * cosA + dirY * sinA;
            float perpDot = -dirX * sinA + dirY * cosA;
            float ellipseFactor = (float) Math.sqrt((axisDot * 1.32f) * (axisDot * 1.32f) + (perpDot * 0.74f) * (perpDot * 0.74f));

            float baseRad = (0.14f + rng.nextFloat() * 0.09f) * ellipseFactor;
            // Major asymmetric punch-out shards (no regular alternating star pattern!)
            if (r == majorA || r == majorB) {
                baseRad += 0.08f + rng.nextFloat() * 0.05f;
            } else if (rng.nextFloat() < 0.22f) {
                baseRad *= 0.76f; // sharp stepped inward ledge
            }

            holeR[r] = Math.min(0.32f, baseRad);
            holeX[r] = centerX + dirX * holeR[r];
            holeY[r] = centerY + dirY * holeR[r];
        }

        // 3. Aperture Mesh (guaranteed CCW fan of angular shattered-pane wedges)
        float[] qx = new float[rayCount * 4];
        float[] qy = new float[rayCount * 4];
        float[] qu = new float[rayCount * 4];
        float[] qv = new float[rayCount * 4];
        float[] qe = new float[rayCount * 4];
        int qIdx = 0;

        float[] rimX0 = new float[rayCount];
        float[] rimY0 = new float[rayCount];
        float[] rimX1 = new float[rayCount];
        float[] rimY1 = new float[rayCount];
        float[] rimDirX = new float[rayCount];
        float[] rimDirY = new float[rayCount];

        for (int r = 0; r < rayCount; r++) {
            int next = (r + 1) % rayCount;
            qIdx = writeApertureQuadCCW(qx, qy, qu, qv, qe, qIdx,
                    centerX, centerY, 1.0f,
                    holeX[r], holeY[r], 0.12f,
                    holeX[next], holeY[next], 0.12f,
                    centerX, centerY, 1.0f);

            rimX0[r] = holeX[r];
            rimY0[r] = holeY[r];
            rimX1[r] = holeX[next];
            rimY1[r] = holeY[next];
            float dx = rimX1[r] - rimX0[r];
            float dy = rimY1[r] - rimY0[r];
            float len = Math.max(1e-4f, (float) Math.sqrt(dx * dx + dy * dy));
            rimDirX[r] = dx / len;
            rimDirY[r] = dy / len;
        }

        RiftApertureMesh aperture = new RiftApertureMesh(qIdx / 4, qx, qy, qu, qv, qe);

        // 4. Crack segment collector
        CrackBuilder cb = new CrackBuilder(rayCount * (segsPerRay + 8) + 64);
        float[][] nodeX = new float[rayCount][segsPerRay + 1];
        float[][] nodeY = new float[rayCount][segsPerRay + 1];

        for (int r = 0; r < rayCount; r++) {
            nodeX[r][0] = holeX[r];
            nodeY[r][0] = holeY[r];

            float ang = angles[r];
            boolean isLongStressFault = (r == majorA || r == majorB || rng.nextFloat() < 0.35f);
            float reach = isLongStressFault
                    ? (0.46f + rng.nextFloat() * 0.11f)
                    : (0.28f + rng.nextFloat() * 0.14f);
            float px = holeX[r];
            float py = holeY[r];
            float curAng = ang;

            for (int s = 1; s <= segsPerRay; s++) {
                float f0 = (s - 1) / (float) segsPerRay;
                float f1 = s / (float) segsPerRay;
                // Sharp angular glass kinks (not smooth curves!)
                curAng += (rng.nextFloat() - 0.5f) * 0.24f;
                float dist = Mth.lerp(f1, holeR[r], reach);
                float nx = centerX + Mth.cos(curAng) * dist;
                float ny = centerY + Mth.sin(curAng) * dist;

                nodeX[r][s] = nx;
                nodeY[r][s] = ny;

                // Razor-thin primary fault line tapering sharply to hairline tip
                float baseW = isLongStressFault ? 0.0028f : 0.0021f;
                float w0 = Mth.lerp(f0, baseW, 0.00045f);
                float w1 = (s == segsPerRay) ? 0.00018f : Mth.lerp(f1, baseW, 0.00045f);
                float a0 = Mth.lerp(f0, 0.96f, 0.35f);
                float a1 = (s == segsPerRay) ? 0.0f : Mth.lerp(f1, 0.96f, 0.35f);

                // Progressive crack propagation during openProgress 0.0 -> 0.48
                float revStart = f0 * 0.36f;
                float revEnd = Math.min(0.48f, revStart + 0.14f);

                cb.add(px, py, nx, ny, w0, w1, a0, a1, revStart, revEnd,
                        s <= 3, s == 1);

                // Sharp splinter fork shooting off mid-way
                if ((s == 1 || s == 2) && lod <= RiftRenderContext.LOD_MEDIUM && rng.nextFloat() < 0.62f) {
                    float fSign = rng.nextBoolean() ? 1.0f : -1.0f;
                    float bAng = curAng + fSign * (0.34f + rng.nextFloat() * 0.48f);
                    float bLen = 0.055f + rng.nextFloat() * 0.085f;
                    float midX = nx + Mth.cos(bAng) * (bLen * 0.55f);
                    float midY = ny + Mth.sin(bAng) * (bLen * 0.55f);
                    float endX = midX + Mth.cos(bAng + fSign * 0.22f) * (bLen * 0.45f);
                    float endY = midY + Mth.sin(bAng + fSign * 0.22f) * (bLen * 0.45f);

                    cb.add(nx, ny, midX, midY, 0.0014f, 0.0008f, 0.80f, 0.48f,
                            revEnd * 0.8f, Math.min(0.50f, revEnd + 0.12f), false, false);
                    cb.add(midX, midY, endX, endY, 0.0008f, 0.00015f, 0.48f, 0.0f,
                            revEnd, Math.min(0.55f, revEnd + 0.14f), false, false);
                }

                px = nx;
                py = ny;
            }
        }

        // 5. Dense Inner Micro-Crazing (clustered tightly around the shattered hole)
        //    + Sparse, Irregular Outer Stress Bridges (NOT uniform spiderweb rings!)
        if (lod <= RiftRenderContext.LOD_MEDIUM) {
            for (int r = 0; r < rayCount; r++) {
                int next = (r + 1) % rayCount;

                // Tight inner crazing cross-fracture right outside the broken hole (75% density)
                if (rng.nextFloat() < 0.78f) {
                    float tA = 0.35f + rng.nextFloat() * 0.55f;
                    float tB = 0.35f + rng.nextFloat() * 0.55f;
                    float ax = Mth.lerp(tA, nodeX[r][0], nodeX[r][1]);
                    float ay = Mth.lerp(tA, nodeY[r][0], nodeY[r][1]);
                    float bx = Mth.lerp(tB, nodeX[next][0], nodeX[next][1]);
                    float by = Mth.lerp(tB, nodeY[next][0], nodeY[next][1]);

                    cb.add(ax, ay, bx, by, 0.0015f, 0.0013f, 0.85f, 0.82f,
                            0.10f, 0.26f, true, false);

                    // Diagonal micro-splinter inside the inner crazing cell (creates crisp glass shards!)
                    if (lod == RiftRenderContext.LOD_HIGH && rng.nextFloat() < 0.55f) {
                        float tM = 0.25f + rng.nextFloat() * 0.5f;
                        float mx = Mth.lerp(tM, ax, bx);
                        float my = Mth.lerp(tM, ay, by);
                        float tx = rng.nextBoolean() ? nodeX[r][0] : nodeX[next][0];
                        float ty = rng.nextBoolean() ? nodeY[r][0] : nodeY[next][0];
                        cb.add(mx, my, tx, ty, 0.0011f, 0.0009f, 0.72f, 0.78f,
                                0.14f, 0.30f, false, false);
                    }
                }

                // Sparse, irregular mid-field cross-fractures (only ~40% of pairs -> natural shattered glass!)
                if (segsPerRay >= 4 && rng.nextFloat() < 0.42f) {
                    float tA = 0.25f + rng.nextFloat() * 0.65f;
                    float tB = 0.25f + rng.nextFloat() * 0.65f;
                    float ax = Mth.lerp(tA, nodeX[r][1], nodeX[r][2]);
                    float ay = Mth.lerp(tA, nodeY[r][1], nodeY[r][2]);
                    float bx = Mth.lerp(tB, nodeX[next][1], nodeX[next][2]);
                    float by = Mth.lerp(tB, nodeY[next][1], nodeY[next][2]);

                    cb.add(ax, ay, bx, by, 0.0012f, 0.0010f, 0.58f, 0.52f,
                            0.20f, 0.38f, false, false);
                }
            }
        }

        // 6. Tiny Razor-Sharp Floating Glass Micro-Splinters around the shattered hole
        int splinterCount = (lod == RiftRenderContext.LOD_LOW) ? 0 : 12;
        float[] spCX = new float[splinterCount];
        float[] spCY = new float[splinterCount];
        float[] spV0x = new float[splinterCount];
        float[] spV0y = new float[splinterCount];
        float[] spV1x = new float[splinterCount];
        float[] spV1y = new float[splinterCount];
        float[] spV2x = new float[splinterCount];
        float[] spV2y = new float[splinterCount];
        float[] spDirX = new float[splinterCount];
        float[] spDirY = new float[splinterCount];
        float[] spZOff = new float[splinterCount];
        float[] spPhase = new float[splinterCount];

        for (int s = 0; s < splinterCount; s++) {
            int r = s % rayCount;
            int next = (r + 1) % rayCount;
            float t = 0.2f + rng.nextFloat() * 0.6f;
            float baseX = Mth.lerp(t, holeX[r], holeX[next]);
            float baseY = Mth.lerp(t, holeY[r], holeY[next]);

            float dLen = Math.max(1e-4f, (float) Math.sqrt((baseX - centerX) * (baseX - centerX) + (baseY - centerY) * (baseY - centerY)));
            float outX = (baseX - centerX) / dLen;
            float outY = (baseY - centerY) / dLen;

            // Place splinter just inside/outside the jagged broken edge
            float radialOff = (rng.nextFloat() - 0.35f) * 0.08f;
            spCX[s] = baseX + outX * radialOff;
            spCY[s] = baseY + outY * radialOff;
            spDirX[s] = outX;
            spDirY[s] = outY;

            // Sharp elongated triangular glass shard (very small: 0.022 .. 0.048)
            float shardAng = (float) Math.atan2(outY, outX) + (rng.nextFloat() - 0.5f) * 1.4f;
            float longR = 0.024f + rng.nextFloat() * 0.028f;
            float shortR = longR * (0.28f + rng.nextFloat() * 0.24f);

            spV0x[s] = Mth.cos(shardAng) * longR;
            spV0y[s] = Mth.sin(shardAng) * longR;
            spV1x[s] = Mth.cos(shardAng + 2.35f) * shortR;
            spV1y[s] = Mth.sin(shardAng + 2.35f) * shortR;
            spV2x[s] = Mth.cos(shardAng - 2.35f) * (shortR * 1.15f);
            spV2y[s] = Mth.sin(shardAng - 2.35f) * (shortR * 1.15f);

            spZOff[s] = 0.25f + rng.nextFloat() * 0.95f;
            spPhase[s] = rng.nextFloat() * Mth.TWO_PI;
        }

        return new CachedFractureGeometry(
                aperture,
                rayCount, rimX0, rimY0, rimX1, rimY1, rimDirX, rimDirY,
                cb.count,
                Arrays.copyOf(cb.x0, cb.count), Arrays.copyOf(cb.y0, cb.count),
                Arrays.copyOf(cb.x1, cb.count), Arrays.copyOf(cb.y1, cb.count),
                Arrays.copyOf(cb.w0, cb.count), Arrays.copyOf(cb.w1, cb.count),
                Arrays.copyOf(cb.a0, cb.count), Arrays.copyOf(cb.a1, cb.count),
                Arrays.copyOf(cb.dirX, cb.count), Arrays.copyOf(cb.dirY, cb.count),
                Arrays.copyOf(cb.revStart, cb.count), Arrays.copyOf(cb.revEnd, cb.count),
                Arrays.copyOf(cb.hasShadow, cb.count), Arrays.copyOf(cb.nearBleed, cb.count),
                splinterCount, spCX, spCY, spV0x, spV0y, spV1x, spV1y, spV2x, spV2y,
                spDirX, spDirY, spZOff, spPhase
        );
    }

    private static final class CrackBuilder {
        int count = 0;
        float[] x0, y0, x1, y1, w0, w1, a0, a1, dirX, dirY, revStart, revEnd;
        boolean[] hasShadow, nearBleed;

        CrackBuilder(int capacity) {
            x0 = new float[capacity]; y0 = new float[capacity];
            x1 = new float[capacity]; y1 = new float[capacity];
            w0 = new float[capacity]; w1 = new float[capacity];
            a0 = new float[capacity]; a1 = new float[capacity];
            dirX = new float[capacity]; dirY = new float[capacity];
            revStart = new float[capacity]; revEnd = new float[capacity];
            hasShadow = new boolean[capacity]; nearBleed = new boolean[capacity];
        }

        void add(float ax, float ay, float bx, float by,
                 float hw0, float hw1, float alpha0, float alpha1,
                 float rStart, float rEnd, boolean shadow, boolean bleed) {
            float dx = bx - ax;
            float dy = by - ay;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 1e-4f) return;
            if (count >= x0.length) {
                int next = x0.length * 2;
                x0 = Arrays.copyOf(x0, next); y0 = Arrays.copyOf(y0, next);
                x1 = Arrays.copyOf(x1, next); y1 = Arrays.copyOf(y1, next);
                w0 = Arrays.copyOf(w0, next); w1 = Arrays.copyOf(w1, next);
                a0 = Arrays.copyOf(a0, next); a1 = Arrays.copyOf(a1, next);
                dirX = Arrays.copyOf(dirX, next); dirY = Arrays.copyOf(dirY, next);
                revStart = Arrays.copyOf(revStart, next); revEnd = Arrays.copyOf(revEnd, next);
                hasShadow = Arrays.copyOf(hasShadow, next); nearBleed = Arrays.copyOf(nearBleed, next);
            }
            x0[count] = ax; y0[count] = ay;
            x1[count] = bx; y1[count] = by;
            w0[count] = hw0; w1[count] = hw1;
            a0[count] = alpha0; a1[count] = alpha1;
            dirX[count] = dx / len; dirY[count] = dy / len;
            revStart[count] = rStart; revEnd[count] = rEnd;
            hasShadow[count] = shadow; nearBleed[count] = bleed;
            count++;
        }
    }

    /**
     * Writes an aperture quad and guarantees Counter-Clockwise (CCW) 2D winding so
     * back-face culled passes like {@code RenderType.entitySolid} never get culled.
     */
    private static int writeApertureQuadCCW(
            float[] qx, float[] qy, float[] qu, float[] qv, float[] qe, int i,
            float x0, float y0, float e0,
            float x1, float y1, float e1,
            float x2, float y2, float e2,
            float x3, float y3, float e3) {
        float cross = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0);
        if (cross < 0.0f) {
            float tx = x1, ty = y1, te = e1;
            x1 = x3; y1 = y3; e1 = e3;
            x3 = tx; y3 = ty; e3 = te;
        }
        qx[i] = x0; qy[i] = y0; qu[i] = x0 + 0.5f; qv[i] = y0 + 0.5f; qe[i] = e0;
        qx[i + 1] = x1; qy[i + 1] = y1; qu[i + 1] = x1 + 0.5f; qv[i + 1] = y1 + 0.5f; qe[i + 1] = e1;
        qx[i + 2] = x2; qy[i + 2] = y2; qu[i + 2] = x2 + 0.5f; qv[i + 2] = y2 + 0.5f; qe[i + 2] = e2;
        qx[i + 3] = x3; qy[i + 3] = y3; qu[i + 3] = x3 + 0.5f; qv[i + 3] = y3 + 0.5f; qe[i + 3] = e3;
        return i + 4;
    }
}
