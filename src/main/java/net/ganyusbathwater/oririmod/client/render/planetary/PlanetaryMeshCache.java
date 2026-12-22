package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * High-resolution cached procedural geometry for planetary spheres, boiling 3D relief,
 * per-vertex 3D Fresnel volumetric atmosphere shells, exponential Gaussian glows,
 * 3D solar prominence plasma arches, planetary rings, and erupting ice cliffs.
 */
public final class PlanetaryMeshCache {

    public static final int LOD_EXTREME = 0; // 5120 tris (subdivision 4 — razor-smooth giant stars)
    public static final int LOD_ULTRA = 1;   // 1280 tris (subdivision 3)
    public static final int LOD_HIGH = 2;    // 320 tris  (subdivision 2)
    public static final int LOD_MEDIUM = 3;  // 80 tris   (subdivision 1)

    private static final IcosphereMesh[] SPHERES = new IcosphereMesh[4];

    static {
        SPHERES[LOD_EXTREME] = buildIcosphere(4);
        SPHERES[LOD_ULTRA] = buildIcosphere(3);
        SPHERES[LOD_HIGH] = buildIcosphere(2);
        SPHERES[LOD_MEDIUM] = buildIcosphere(1);
    }

    private PlanetaryMeshCache() {
    }

    public static IcosphereMesh getSphere(int lod) {
        if (lod < 0) lod = 0;
        if (lod >= SPHERES.length) lod = SPHERES.length - 1;
        return SPHERES[lod];
    }

    /**
     * Emits the cached icosphere using degenerate quads (v0, v1, v2, v2) so it works
     * seamlessly with all vanilla & Iris QUADS RenderTypes.
     */
    public static void emitSphere(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                  IcosphereMesh mesh, float radius,
                                  float r, float g, float b, float a,
                                  float uvScale, float uvOffU, float uvOffV) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float[] px = mesh.vx;
        float[] py = mesh.vy;
        float[] pz = mesh.vz;
        float[] u = mesh.u;
        float[] v = mesh.v;
        int triCount = mesh.triCount;

        for (int t = 0; t < triCount; t++) {
            int i0 = t * 3;
            int i1 = i0 + 1;
            int i2 = i0 + 2;

            float x0 = px[i0], y0 = py[i0], z0 = pz[i0];
            float x1 = px[i1], y1 = py[i1], z1 = pz[i1];
            float x2 = px[i2], y2 = py[i2], z2 = pz[i2];

            float u0 = u[i0] * uvScale + uvOffU, v0 = v[i0] * uvScale + uvOffV;
            float u1 = u[i1] * uvScale + uvOffU, v1 = v[i1] * uvScale + uvOffV;
            float u2 = u[i2] * uvScale + uvOffU, v2 = v[i2] * uvScale + uvOffV;

            vc.addVertex(mat, x0 * radius, y0 * radius, z0 * radius)
                    .setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x0, y0, z0);
            vc.addVertex(mat, x1 * radius, y1 * radius, z1 * radius)
                    .setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x1, y1, z1);
            vc.addVertex(mat, x2 * radius, y2 * radius, z2 * radius)
                    .setColor(r, g, b, a).setUv(u2, v2).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x2, y2, z2);
            vc.addVertex(mat, x2 * radius, y2 * radius, z2 * radius)
                    .setColor(r, g, b, a).setUv(u2, v2).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x2, y2, z2);
        }
    }

    /**
     * Emits a subtly boiling 3D-displaced solar icosphere so the star's silhouette and magma
     * surface physically heave and undulate in 3D rather than looking like a rigid plastic ball.
     */
    public static void emitBoilingSphere(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                         IcosphereMesh mesh, float radius, float time, float boilAmp,
                                         float r, float g, float b, float a,
                                         float uvScale, float uvOffU, float uvOffV) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float[] px = mesh.vx;
        float[] py = mesh.vy;
        float[] pz = mesh.vz;
        float[] u = mesh.u;
        float[] v = mesh.v;
        int triCount = mesh.triCount;

        float t1 = time * 0.085f;
        float t2 = time * 0.135f;

        for (int t = 0; t < triCount; t++) {
            int i0 = t * 3;
            int i1 = i0 + 1;
            int i2 = i0 + 2;

            float x0 = px[i0], y0 = py[i0], z0 = pz[i0];
            float x1 = px[i1], y1 = py[i1], z1 = pz[i1];
            float x2 = px[i2], y2 = py[i2], z2 = pz[i2];

            float r0 = radius * (1.0f + boilAmp * boilWave(x0, y0, z0, t1, t2));
            float r1 = radius * (1.0f + boilAmp * boilWave(x1, y1, z1, t1, t2));
            float r2 = radius * (1.0f + boilAmp * boilWave(x2, y2, z2, t1, t2));

            float u0 = u[i0] * uvScale + uvOffU, v0 = v[i0] * uvScale + uvOffV;
            float u1 = u[i1] * uvScale + uvOffU, v1 = v[i1] * uvScale + uvOffV;
            float u2 = u[i2] * uvScale + uvOffU, v2 = v[i2] * uvScale + uvOffV;

            vc.addVertex(mat, x0 * r0, y0 * r0, z0 * r0)
                    .setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x0, y0, z0);
            vc.addVertex(mat, x1 * r1, y1 * r1, z1 * r1)
                    .setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x1, y1, z1);
            vc.addVertex(mat, x2 * r2, y2 * r2, z2 * r2)
                    .setColor(r, g, b, a).setUv(u2, v2).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x2, y2, z2);
            vc.addVertex(mat, x2 * r2, y2 * r2, z2 * r2)
                    .setColor(r, g, b, a).setUv(u2, v2).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x2, y2, z2);
        }
    }

    private static float boilWave(float nx, float ny, float nz, float t1, float t2) {
        float w1 = Mth.sin(nx * 5.2f + t1) * Mth.cos(ny * 4.8f - t1 * 0.8f) * Mth.sin(nz * 5.5f + t1 * 1.1f);
        float w2 = Mth.sin((nx + ny) * 8.4f - t2) * Mth.cos((nz - nx) * 7.6f + t2 * 0.7f);
        return w1 * 0.65f + w2 * 0.35f;
    }

    /**
     * Emits a true 3D volumetric translucent atmospheric corona shell using {@code NEW_ENTITY} format
     * (compatible with {@code ModRenderTypes.getSmoothTranslucentCulled}).
     * <p>
     * Alpha follows {@code maxAlpha * pow(max(0, dot(N, V)), edgePower)}, so it fades mathematically
     * to exact {@code 0.000} at the 3D silhouette edge — zero hard circle outline, zero flat ground
     * cutoff, and 100% smooth under Iris/Complementary shaders!
     */
    public static void emitVolumetricCoronaShell(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                                 IcosphereMesh mesh, float radius,
                                                 float viewX, float viewY, float viewZ,
                                                 float r, float g, float b, float maxAlpha, float edgePower,
                                                 float uvScale, float uvOffU, float uvOffV) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float[] px = mesh.vx;
        float[] py = mesh.vy;
        float[] pz = mesh.vz;
        float[] u = mesh.u;
        float[] v = mesh.v;
        int triCount = mesh.triCount;

        for (int t = 0; t < triCount; t++) {
            int i0 = t * 3;
            int i1 = i0 + 1;
            int i2 = i0 + 2;

            float x0 = px[i0], y0 = py[i0], z0 = pz[i0];
            float x1 = px[i1], y1 = py[i1], z1 = pz[i1];
            float x2 = px[i2], y2 = py[i2], z2 = pz[i2];

            float d0 = x0 * viewX + y0 * viewY + z0 * viewZ;
            float d1 = x1 * viewX + y1 * viewY + z1 * viewZ;
            float d2 = x2 * viewX + y2 * viewY + z2 * viewZ;
            if (d0 <= 0.0f && d1 <= 0.0f && d2 <= 0.0f) continue;

            float a0 = d0 > 0.0f ? maxAlpha * (float) Math.pow(Math.min(1.0f, d0), edgePower) : 0.0f;
            float a1 = d1 > 0.0f ? maxAlpha * (float) Math.pow(Math.min(1.0f, d1), edgePower) : 0.0f;
            float a2 = d2 > 0.0f ? maxAlpha * (float) Math.pow(Math.min(1.0f, d2), edgePower) : 0.0f;
            if (a0 <= 0.002f && a1 <= 0.002f && a2 <= 0.002f) continue;

            float u0 = u[i0] * uvScale + uvOffU, v0 = v[i0] * uvScale + uvOffV;
            float u1 = u[i1] * uvScale + uvOffU, v1 = v[i1] * uvScale + uvOffV;
            float u2 = u[i2] * uvScale + uvOffU, v2 = v[i2] * uvScale + uvOffV;

            vc.addVertex(mat, x0 * radius, y0 * radius, z0 * radius)
                    .setColor(r, g, b, a0).setUv(u0, v0).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x0, y0, z0);
            vc.addVertex(mat, x1 * radius, y1 * radius, z1 * radius)
                    .setColor(r, g, b, a1).setUv(u1, v1).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x1, y1, z1);
            vc.addVertex(mat, x2 * radius, y2 * radius, z2 * radius)
                    .setColor(r, g, b, a2).setUv(u2, v2).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x2, y2, z2);
            vc.addVertex(mat, x2 * radius, y2 * radius, z2 * radius)
                    .setColor(r, g, b, a2).setUv(u2, v2).setOverlay(overlay).setLight(light)
                    .setNormal(pose, x2, y2, z2);
        }
    }

    /**
     * Emits a true 3D per-vertex Fresnel volumetric shell using {@code ModRenderTypes.getAdditiveFlare()}.
     * <ul>
     *   <li>If {@code fadeAtOuterEdge == false}: classic limb-brightening rim ({@code (1 - ndotv)^power}),
     *       hugging the sphere's 3D curvature with blazing white-gold heat.</li>
     *   <li>If {@code fadeAtOuterEdge == true}: volumetric atmospheric shell that peaks softly past the
     *       sphere limb and smoothly fades to exact {@code 0.000} at the shell's silhouette — zero hard edge
     *       from any camera angle!</li>
     * </ul>
     */
    public static void emitFresnelShell(VertexConsumer vc, Matrix4f mat, IcosphereMesh mesh,
                                        float radius, float viewX, float viewY, float viewZ,
                                        float r, float g, float b, float maxAlpha,
                                        float rimPower, boolean fadeAtOuterEdge) {
        float[] px = mesh.vx;
        float[] py = mesh.vy;
        float[] pz = mesh.vz;
        int triCount = mesh.triCount;

        for (int t = 0; t < triCount; t++) {
            int i0 = t * 3;
            int i1 = i0 + 1;
            int i2 = i0 + 2;

            float a0 = fresnelAlpha(px[i0], py[i0], pz[i0], viewX, viewY, viewZ, maxAlpha, rimPower, fadeAtOuterEdge);
            float a1 = fresnelAlpha(px[i1], py[i1], pz[i1], viewX, viewY, viewZ, maxAlpha, rimPower, fadeAtOuterEdge);
            float a2 = fresnelAlpha(px[i2], py[i2], pz[i2], viewX, viewY, viewZ, maxAlpha, rimPower, fadeAtOuterEdge);
            if (a0 <= 0.002f && a1 <= 0.002f && a2 <= 0.002f) continue;

            vc.addVertex(mat, px[i0] * radius, py[i0] * radius, pz[i0] * radius).setColor(r, g, b, a0);
            vc.addVertex(mat, px[i1] * radius, py[i1] * radius, pz[i1] * radius).setColor(r, g, b, a1);
            vc.addVertex(mat, px[i2] * radius, py[i2] * radius, pz[i2] * radius).setColor(r, g, b, a2);
            vc.addVertex(mat, px[i2] * radius, py[i2] * radius, pz[i2] * radius).setColor(r, g, b, a2);
        }
    }

    private static float fresnelAlpha(float nx, float ny, float nz,
                                      float vx, float vy, float vz,
                                      float maxAlpha, float power, boolean fadeAtOuterEdge) {
        float ndotv = nx * vx + ny * vy + nz * vz;
        if (ndotv <= 0.0f) return 0.0f;
        ndotv = Math.min(1.0f, ndotv);
        if (fadeAtOuterEdge) {
            // Smooth volumetric bell: 0 at outer silhouette (ndotv=0), peaks near limb, soft in center
            float edgeSoft = (float) Math.pow(ndotv, 1.85f);
            float rimBoost = 0.28f + 0.72f * (float) Math.pow(1.0f - ndotv, power);
            return maxAlpha * edgeSoft * rimBoost;
        } else {
            // Pure limb glow hugging the surface of the star
            return maxAlpha * (float) Math.pow(1.0f - ndotv, power);
        }
    }

    /**
     * Emits a 14-ring exponential Gaussian additive halo in the XY plane using
     * {@code ModRenderTypes.getAdditiveFlare()} (RENDERTYPE_LIGHTNING_SHADER — ZERO alpha discard,
     * ZERO pixelation, ZERO hard ring edge, silky-smooth HDR atmospheric bloom!).
     */
    public static void emitExponentialGaussianHalo(VertexConsumer vc, Matrix4f mat,
                                                   float innerR, float outerR,
                                                   int rings, int segments,
                                                   float rIn, float gIn, float bIn,
                                                   float rOut, float gOut, float bOut,
                                                   float peakAlpha, float falloffK) {
        float stepA = (float) (2.0 * Math.PI / segments);
        for (int ring = 0; ring < rings; ring++) {
            float t0 = (float) ring / (float) rings;
            float t1 = (float) (ring + 1) / (float) rings;

            float rad0 = Mth.lerp(t0, innerR, outerR);
            float rad1 = Mth.lerp(t1, innerR, outerR);

            float a0 = peakAlpha * (float) Math.exp(-falloffK * t0 * t0) * (1.0f - t0) * (1.0f - t0);
            float a1 = peakAlpha * (float) Math.exp(-falloffK * t1 * t1) * (1.0f - t1) * (1.0f - t1);
            if (a0 <= 0.001f && a1 <= 0.001f) continue;

            float cr0 = Mth.lerp(t0, rIn, rOut), cg0 = Mth.lerp(t0, gIn, gOut), cb0 = Mth.lerp(t0, bIn, bOut);
            float cr1 = Mth.lerp(t1, rIn, rOut), cg1 = Mth.lerp(t1, gIn, gOut), cb1 = Mth.lerp(t1, bIn, bOut);

            for (int s = 0; s < segments; s++) {
                float ang0 = s * stepA;
                float ang1 = (s + 1) * stepA;
                float c0 = (float) Math.cos(ang0), s0 = (float) Math.sin(ang0);
                float c1 = (float) Math.cos(ang1), s1 = (float) Math.sin(ang1);

                vc.addVertex(mat, c0 * rad0, s0 * rad0, 0f).setColor(cr0, cg0, cb0, a0);
                vc.addVertex(mat, c0 * rad1, s0 * rad1, 0f).setColor(cr1, cg1, cb1, a1);
                vc.addVertex(mat, c1 * rad1, s1 * rad1, 0f).setColor(cr1, cg1, cb1, a1);
                vc.addVertex(mat, c1 * rad0, s1 * rad0, 0f).setColor(cr0, cg0, cb0, a0);
            }
        }
    }

    /**
     * Emits 3D looping magnetic solar prominence plasma arches erupting out of the Sun's
     * surface and curving back in — gives unmistakable 3D stellar depth around the silhouette!
     */
    public static void emitSolarProminenceArches(VertexConsumer vc, Matrix4f mat,
                                                 float radius, float time, int seed, float alphaMult) {
        int archCount = 12;
        int steps = 12;

        for (int a = 0; a < archCount; a++) {
            float life = ((time * 0.012f) + (a / (float) archCount) + ((seed & 63) * 0.01f)) % 1.0f;
            float archFade = Mth.sin(life * Mth.PI) * alphaMult;
            if (archFade <= 0.02f) continue;

            // Golden-angle spherical placement
            float y = 1.0f - 2.0f * ((a + 0.5f) / archCount);
            float rY = (float) Math.sqrt(Math.max(0.0f, 1.0f - y * y));
            float theta = a * 2.3999632f + (seed & 255) * 0.07f;
            float nx = (float) Math.cos(theta) * rY;
            float ny = y;
            float nz = (float) Math.sin(theta) * rY;

            // Tangent & bitangent on sphere surface
            float tx = -nz, ty = 0f, tz = nx;
            float tLen = (float) Math.sqrt(tx * tx + tz * tz);
            if (tLen < 1e-4f) { tx = 1f; tz = 0f; } else { tx /= tLen; tz /= tLen; }
            float bx = ny * tz - nz * ty;
            float by = nz * tx - nx * tz;
            float bz = nx * ty - ny * tx;

            // Rotate arch plane deterministically
            float planeAng = a * 1.37f + life * 0.35f;
            float cp = (float) Math.cos(planeAng), sp = (float) Math.sin(planeAng);
            float ax = tx * cp + bx * sp;
            float ay = ty * cp + by * sp;
            float az = tz * cp + bz * sp;
            float pxDir = -tx * sp + bx * cp;
            float pyDir = -ty * sp + by * cp;
            float pzDir = -tz * sp + bz * cp;

            float span = radius * (0.28f + 0.14f * ((a * 17) & 3) / 3.0f);
            float archHeight = radius * (0.14f + 0.13f * Mth.sin(life * Mth.PI));
            float ribbonHalfW = radius * 0.032f;

            float prevX = 0, prevY = 0, prevZ = 0, prevA = 0, prevW = 0;
            for (int i = 0; i <= steps; i++) {
                float u = (float) i / (float) steps;
                float ang = (u - 0.5f) * 2.0f; // -1 .. +1
                float lift = Mth.sin(u * Mth.PI);
                float sway = Mth.sin(u * Mth.PI * 2.0f + time * 0.08f + a) * radius * 0.025f;

                float rLocal = radius * 0.985f + archHeight * lift;
                float cx = nx * rLocal + ax * (ang * span) + pxDir * sway;
                float cy = ny * rLocal + ay * (ang * span) + pyDir * sway;
                float cz = nz * rLocal + az * (ang * span) + pzDir * sway;

                // Re-project base gently onto sphere curvature
                float cLen = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
                float targetLen = radius * 0.98f + archHeight * lift;
                cx = (cx / cLen) * targetLen;
                cy = (cy / cLen) * targetLen;
                cz = (cz / cLen) * targetLen;

                float curW = ribbonHalfW * (0.35f + 0.85f * lift);
                float curA = archFade * lift * 0.42f;

                if (i > 0) {
                    // Outer fiery orange plasma ribbon
                    vc.addVertex(mat, prevX - pxDir * prevW, prevY - pyDir * prevW, prevZ - pzDir * prevW).setColor(1.0f, 0.42f, 0.06f, prevA);
                    vc.addVertex(mat, prevX + pxDir * prevW, prevY + pyDir * prevW, prevZ + pzDir * prevW).setColor(1.0f, 0.42f, 0.06f, prevA);
                    vc.addVertex(mat, cx + pxDir * curW, cy + pyDir * curW, cz + pzDir * curW).setColor(1.0f, 0.42f, 0.06f, curA);
                    vc.addVertex(mat, cx - pxDir * curW, cy - pyDir * curW, cz - pzDir * curW).setColor(1.0f, 0.42f, 0.06f, curA);

                    // Bright white-gold core filament inside the arch
                    float cw0 = prevW * 0.38f, cw1 = curW * 0.38f;
                    vc.addVertex(mat, prevX - pxDir * cw0, prevY - pyDir * cw0, prevZ - pzDir * cw0).setColor(1.0f, 0.92f, 0.58f, prevA * 1.25f);
                    vc.addVertex(mat, prevX + pxDir * cw0, prevY + pyDir * cw0, prevZ + pzDir * cw0).setColor(1.0f, 0.92f, 0.58f, prevA * 1.25f);
                    vc.addVertex(mat, cx + pxDir * cw1, cy + pyDir * cw1, cz + pzDir * cw1).setColor(1.0f, 0.92f, 0.58f, curA * 1.25f);
                    vc.addVertex(mat, cx - pxDir * cw1, cy - pyDir * cw1, cz - pzDir * cw1).setColor(1.0f, 0.92f, 0.58f, curA * 1.25f);
                }

                prevX = cx; prevY = cy; prevZ = cz;
                prevA = curA; prevW = curW;
            }
        }
    }

    /**
     * Emits a smooth latitude-banded sphere (used for Saturn and Frost Giant).
     */
    public static void emitBandedSphere(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                        IcosphereMesh mesh, float radius,
                                        float r1, float g1, float b1,
                                        float r2, float g2, float b2,
                                        float bandFreq, float alpha,
                                        float uvScale, float uvOffU, float uvOffV) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float[] px = mesh.vx;
        float[] py = mesh.vy;
        float[] pz = mesh.vz;
        float[] u = mesh.u;
        float[] v = mesh.v;
        int triCount = mesh.triCount;

        for (int t = 0; t < triCount; t++) {
            int i0 = t * 3;
            int i1 = i0 + 1;
            int i2 = i0 + 2;

            emitBandedVert(vc, pose, mat, px[i0], py[i0], pz[i0], radius,
                    u[i0] * uvScale + uvOffU, v[i0] * uvScale + uvOffV,
                    r1, g1, b1, r2, g2, b2, bandFreq, alpha, overlay, light);
            emitBandedVert(vc, pose, mat, px[i1], py[i1], pz[i1], radius,
                    u[i1] * uvScale + uvOffU, v[i1] * uvScale + uvOffV,
                    r1, g1, b1, r2, g2, b2, bandFreq, alpha, overlay, light);
            emitBandedVert(vc, pose, mat, px[i2], py[i2], pz[i2], radius,
                    u[i2] * uvScale + uvOffU, v[i2] * uvScale + uvOffV,
                    r1, g1, b1, r2, g2, b2, bandFreq, alpha, overlay, light);
            emitBandedVert(vc, pose, mat, px[i2], py[i2], pz[i2], radius,
                    u[i2] * uvScale + uvOffU, v[i2] * uvScale + uvOffV,
                    r1, g1, b1, r2, g2, b2, bandFreq, alpha, overlay, light);
        }
    }

    private static void emitBandedVert(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                       float nx, float ny, float nz, float radius,
                                       float u, float v,
                                       float r1, float g1, float b1,
                                       float r2, float g2, float b2,
                                       float bandFreq, float alpha, int overlay, int light) {
        float mix = 0.5f + 0.5f * (float) Math.sin(ny * bandFreq);
        mix = 0.72f * mix + 0.28f * (0.5f + 0.5f * (float) Math.cos(ny * bandFreq * 2.3f + 0.6f));
        float r = r1 + (r2 - r1) * mix;
        float g = g1 + (g2 - g1) * mix;
        float b = b1 + (b2 - b1) * mix;
        vc.addVertex(mat, nx * radius, ny * radius, nz * radius)
                .setColor(r, g, b, alpha).setUv(u, v).setOverlay(overlay).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    public static void emitFlareSphere(VertexConsumer vc, Matrix4f mat,
                                       IcosphereMesh mesh, float radius,
                                       float r, float g, float b, float a) {
        float[] px = mesh.vx;
        float[] py = mesh.vy;
        float[] pz = mesh.vz;
        int triCount = mesh.triCount;

        for (int t = 0; t < triCount; t++) {
            int i0 = t * 3;
            int i1 = i0 + 1;
            int i2 = i0 + 2;

            vc.addVertex(mat, px[i0] * radius, py[i0] * radius, pz[i0] * radius).setColor(r, g, b, a);
            vc.addVertex(mat, px[i1] * radius, py[i1] * radius, pz[i1] * radius).setColor(r, g, b, a);
            vc.addVertex(mat, px[i2] * radius, py[i2] * radius, pz[i2] * radius).setColor(r, g, b, a);
            vc.addVertex(mat, px[i2] * radius, py[i2] * radius, pz[i2] * radius).setColor(r, g, b, a);
        }
    }

    public static void emitRadialGlow(VertexConsumer vc, Matrix4f mat,
                                      float innerR, float outerR, int segments,
                                      float r, float g, float b, float innerAlpha) {
        emitExponentialGaussianHalo(vc, mat, innerR, outerR, 8, segments, r, g, b, r, g, b, innerAlpha, 4.2f);
    }

    public static void emitFlareRingXZ(VertexConsumer vc, Matrix4f mat,
                                       float innerR, float outerR, float yOffset, int segments,
                                       float r, float g, float b, float innerA, float outerA) {
        float step = (float) (2.0 * Math.PI / segments);
        for (int i = 0; i < segments; i++) {
            float a0 = i * step;
            float a1 = (i + 1) * step;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            vc.addVertex(mat, c0 * innerR, yOffset, s0 * innerR).setColor(r, g, b, innerA);
            vc.addVertex(mat, c0 * outerR, yOffset, s0 * outerR).setColor(r, g, b, outerA);
            vc.addVertex(mat, c1 * outerR, yOffset, s1 * outerR).setColor(r, g, b, outerA);
            vc.addVertex(mat, c1 * innerR, yOffset, s1 * innerR).setColor(r, g, b, innerA);
        }
    }

    /**
     * Emits a smooth double-sided textured annulus ring in the XZ plane with radial UV {@code v} (0..1)
     * and tiled circumferential UV {@code u} (for Saturn's multi-ringlet planetary belts and ground blasts).
     */
    public static void emitTexturedRingXZ(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                          float innerR, float outerR, float yOffset, int segments,
                                          float uRepeats, float uOffset,
                                          float r, float g, float b, float a) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float step = (float) (2.0 * Math.PI / segments);

        for (int i = 0; i < segments; i++) {
            float a0 = i * step;
            float a1 = (i + 1) * step;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float u0 = ((float) i / segments) * uRepeats + uOffset;
            float u1 = ((float) (i + 1) / segments) * uRepeats + uOffset;

            // Top face
            vc.addVertex(mat, c0 * innerR, yOffset, s0 * innerR).setColor(r, g, b, a).setUv(u0, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, c0 * outerR, yOffset, s0 * outerR).setColor(r, g, b, a).setUv(u0, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, c1 * outerR, yOffset, s1 * outerR).setColor(r, g, b, a).setUv(u1, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, c1 * innerR, yOffset, s1 * innerR).setColor(r, g, b, a).setUv(u1, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);

            // Bottom face
            vc.addVertex(mat, c1 * innerR, yOffset, s1 * innerR).setColor(r, g, b, a).setUv(u1, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
            vc.addVertex(mat, c1 * outerR, yOffset, s1 * outerR).setColor(r, g, b, a).setUv(u1, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
            vc.addVertex(mat, c0 * outerR, yOffset, s0 * outerR).setColor(r, g, b, a).setUv(u0, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
            vc.addVertex(mat, c0 * innerR, yOffset, s0 * innerR).setColor(r, g, b, a).setUv(u0, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        }
    }

    public static void emitGradientRingXZ(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                          float innerR, float outerR, float yOffset, int segments,
                                          float r, float g, float b, float midAlpha) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float midR = (innerR + outerR) * 0.5f;
        float step = (float) (2.0 * Math.PI / segments);

        for (int i = 0; i < segments; i++) {
            float a0 = i * step;
            float a1 = (i + 1) * step;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float u0 = (float) i / segments;
            float u1 = (float) (i + 1) / segments;

            emitRingQuadBothSides(vc, pose, mat,
                    c0 * innerR, s0 * innerR, c0 * midR, s0 * midR,
                    c1 * midR, s1 * midR, c1 * innerR, s1 * innerR,
                    yOffset, u0, u1, r, g, b, midAlpha * 0.15f, midAlpha, overlay, light);

            emitRingQuadBothSides(vc, pose, mat,
                    c0 * midR, s0 * midR, c0 * outerR, s0 * outerR,
                    c1 * outerR, s1 * outerR, c1 * midR, s1 * midR,
                    yOffset, u0, u1, r, g, b, midAlpha, midAlpha * 0.15f, overlay, light);
        }
    }

    private static void emitRingQuadBothSides(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                              float x0, float z0, float x1, float z1,
                                              float x2, float z2, float x3, float z3,
                                              float y, float u0, float u1,
                                              float r, float g, float b, float aIn, float aOut,
                                              int overlay, int light) {
        vc.addVertex(mat, x0, y, z0).setColor(r, g, b, aIn).setUv(u0, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(mat, x1, y, z1).setColor(r, g, b, aOut).setUv(u0, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(mat, x2, y, z2).setColor(r, g, b, aOut).setUv(u1, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(mat, x3, y, z3).setColor(r, g, b, aIn).setUv(u1, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);

        vc.addVertex(mat, x3, y, z3).setColor(r, g, b, aIn).setUv(u1, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(mat, x2, y, z2).setColor(r, g, b, aOut).setUv(u1, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(mat, x1, y, z1).setColor(r, g, b, aOut).setUv(u0, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(mat, x0, y, z0).setColor(r, g, b, aIn).setUv(u0, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
    }

    public static void emitIceBlockColumn(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                          float cx, float baseY, float cz,
                                          float halfW, float height, float topTaper,
                                          float r, float g, float b, float a) {
        if (height <= 0.05f) return;
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float topY = baseY + height;
        float tw = halfW * topTaper;
        float vTile = Math.max(1.0f, height * 0.75f);
        float uTile = Math.max(1.0f, halfW * 1.4f);

        vc.addVertex(mat, cx - halfW, baseY, cz + halfW).setColor(r, g, b, a).setUv(0, vTile).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(mat, cx + halfW, baseY, cz + halfW).setColor(r, g, b, a).setUv(uTile, vTile).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(mat, cx + tw, topY, cz + tw).setColor(r, g, b, a).setUv(uTile, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(mat, cx - tw, topY, cz + tw).setColor(r, g, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);

        vc.addVertex(mat, cx + halfW, baseY, cz - halfW).setColor(r * 0.88f, g * 0.92f, b, a).setUv(0, vTile).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(mat, cx - halfW, baseY, cz - halfW).setColor(r * 0.88f, g * 0.92f, b, a).setUv(uTile, vTile).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(mat, cx - tw, topY, cz - tw).setColor(r * 0.88f, g * 0.92f, b, a).setUv(uTile, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(mat, cx + tw, topY, cz - tw).setColor(r * 0.88f, g * 0.92f, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);

        vc.addVertex(mat, cx + halfW, baseY, cz + halfW).setColor(r * 0.94f, g * 0.96f, b, a).setUv(0, vTile).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(mat, cx + halfW, baseY, cz - halfW).setColor(r * 0.94f, g * 0.96f, b, a).setUv(uTile, vTile).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(mat, cx + tw, topY, cz - tw).setColor(r * 0.94f, g * 0.96f, b, a).setUv(uTile, 0).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(mat, cx + tw, topY, cz + tw).setColor(r * 0.94f, g * 0.96f, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);

        vc.addVertex(mat, cx - halfW, baseY, cz - halfW).setColor(r * 0.84f, g * 0.90f, b, a).setUv(0, vTile).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(mat, cx - halfW, baseY, cz + halfW).setColor(r * 0.84f, g * 0.90f, b, a).setUv(uTile, vTile).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(mat, cx - tw, topY, cz + tw).setColor(r * 0.84f, g * 0.90f, b, a).setUv(uTile, 0).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(mat, cx - tw, topY, cz - tw).setColor(r * 0.84f, g * 0.90f, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);

        vc.addVertex(mat, cx - tw, topY, cz + tw).setColor(1.0f, 1.0f, 1.0f, a).setUv(0, uTile).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(mat, cx + tw, topY, cz + tw).setColor(1.0f, 1.0f, 1.0f, a).setUv(uTile, uTile).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(mat, cx + tw, topY, cz - tw).setColor(1.0f, 1.0f, 1.0f, a).setUv(uTile, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(mat, cx - tw, topY, cz - tw).setColor(1.0f, 1.0f, 1.0f, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
    }

    // -------------------------------------------------------------------------
    // Icosphere Builder (with seamless -PI/+PI meridian wrap correction)
    // -------------------------------------------------------------------------

    public static final class IcosphereMesh {
        public final int triCount;
        public final float[] vx, vy, vz;
        public final float[] u, v;

        IcosphereMesh(int triCount, float[] vx, float[] vy, float[] vz, float[] u, float[] v) {
            this.triCount = triCount;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.u = u;
            this.v = v;
        }
    }

    private static IcosphereMesh buildIcosphere(int subdivisions) {
        List<float[]> verts = new ArrayList<>();
        float t = (float) ((1.0 + Math.sqrt(5.0)) / 2.0);

        addNormVert(verts, -1, t, 0);  addNormVert(verts, 1, t, 0);
        addNormVert(verts, -1, -t, 0); addNormVert(verts, 1, -t, 0);
        addNormVert(verts, 0, -1, t);  addNormVert(verts, 0, 1, t);
        addNormVert(verts, 0, -1, -t); addNormVert(verts, 0, 1, -t);
        addNormVert(verts, t, 0, -1);  addNormVert(verts, t, 0, 1);
        addNormVert(verts, -t, 0, -1); addNormVert(verts, -t, 0, 1);

        List<int[]> faces = new ArrayList<>(List.of(
                new int[]{0, 11, 5}, new int[]{0, 5, 1}, new int[]{0, 1, 7}, new int[]{0, 7, 10}, new int[]{0, 10, 11},
                new int[]{1, 5, 9}, new int[]{5, 11, 4}, new int[]{11, 10, 2}, new int[]{10, 7, 6}, new int[]{7, 1, 8},
                new int[]{3, 9, 4}, new int[]{3, 4, 2}, new int[]{3, 2, 6}, new int[]{3, 6, 8}, new int[]{3, 8, 9},
                new int[]{4, 9, 5}, new int[]{2, 4, 11}, new int[]{6, 2, 10}, new int[]{8, 6, 7}, new int[]{9, 8, 1}
        ));

        Map<Long, Integer> midCache = new HashMap<>();
        for (int s = 0; s < subdivisions; s++) {
            List<int[]> nextFaces = new ArrayList<>(faces.size() * 4);
            midCache.clear();
            for (int[] f : faces) {
                int a = getMidpoint(verts, midCache, f[0], f[1]);
                int b = getMidpoint(verts, midCache, f[1], f[2]);
                int c = getMidpoint(verts, midCache, f[2], f[0]);
                nextFaces.add(new int[]{f[0], a, c});
                nextFaces.add(new int[]{f[1], b, a});
                nextFaces.add(new int[]{f[2], c, b});
                nextFaces.add(new int[]{a, b, c});
            }
            faces = nextFaces;
        }

        int triCount = faces.size();
        float[] vx = new float[triCount * 3];
        float[] vy = new float[triCount * 3];
        float[] vz = new float[triCount * 3];
        float[] u = new float[triCount * 3];
        float[] v = new float[triCount * 3];

        for (int i = 0; i < triCount; i++) {
            int[] f = faces.get(i);
            float[] tu = new float[3];
            for (int k = 0; k < 3; k++) {
                float[] p = verts.get(f[k]);
                int idx = i * 3 + k;
                vx[idx] = p[0];
                vy[idx] = p[1];
                vz[idx] = p[2];
                tu[k] = (float) (0.5 + Math.atan2(p[2], p[0]) / (2.0 * Math.PI));
                v[idx] = (float) (0.5 - Math.asin(Math.max(-1f, Math.min(1f, p[1]))) / Math.PI);
            }
            float maxU = Math.max(tu[0], Math.max(tu[1], tu[2]));
            float minU = Math.min(tu[0], Math.min(tu[1], tu[2]));
            if (maxU - minU > 0.5f) {
                for (int k = 0; k < 3; k++) {
                    if (tu[k] < 0.5f) {
                        tu[k] += 1.0f;
                    }
                }
            }
            u[i * 3] = tu[0];
            u[i * 3 + 1] = tu[1];
            u[i * 3 + 2] = tu[2];
        }
        return new IcosphereMesh(triCount, vx, vy, vz, u, v);
    }

    private static void addNormVert(List<float[]> verts, float x, float y, float z) {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        verts.add(new float[]{x / len, y / len, z / len});
    }

    private static int getMidpoint(List<float[]> verts, Map<Long, Integer> cache, int i1, int i2) {
        long key = ((long) Math.min(i1, i2) << 32) | (long) Math.max(i1, i2);
        Integer cached = cache.get(key);
        if (cached != null) return cached;
        float[] p1 = verts.get(i1);
        float[] p2 = verts.get(i2);
        addNormVert(verts, (p1[0] + p2[0]) * 0.5f, (p1[1] + p2[1]) * 0.5f, (p1[2] + p2[2]) * 0.5f);
        int idx = verts.size() - 1;
        cache.put(key, idx);
        return idx;
    }
}
