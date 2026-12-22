package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.platform.NativeImage;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.util.FastNoise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Generates high-resolution (512x512) seamless procedural textures for The Frost Giant once on client init:
 * <ul>
 *   <li>{@code FROST_SURFACE}: Pure crystalline glacial ice sphere with deep sapphire ice depths,
 *       faceted crystal plates, sharp internal fracture planes, and bright snow-diamond rime ridges.</li>
 *   <li>{@code FROST_VEINS}: Pure-black-backed electric cyan-white crystalline fault lines for selective HDR shimmer.</li>
 *   <li>{@code FROST_WIND}: Translucent swirling arctic blizzard wind ribbons.</li>
 *   <li>{@code FROST_IMPACT_CRACKS} &amp; {@code FROST_IMPACT_GLOW}: Bottom-hemisphere shattered glacial
 *       impact overlay for after the Frost Giant crashes into the ground.</li>
 * </ul>
 */
public final class FrostProceduralTextures {

    private static final int SIZE = 512;
    private static boolean initialized = false;

    private static ResourceLocation surfaceLoc;
    private static ResourceLocation veinsLoc;
    private static ResourceLocation windLoc;
    private static ResourceLocation impactCracksLoc;
    private static ResourceLocation impactGlowLoc;

    private FrostProceduralTextures() {
    }

    public static void ensureLoaded() {
        if (initialized) return;
        initialized = true;

        TextureManager tm = Minecraft.getInstance().getTextureManager();
        surfaceLoc = registerSmooth(tm, OririMod.MOD_ID + "_frost_surface_hd", generateFrostSurface());
        veinsLoc = registerSmooth(tm, OririMod.MOD_ID + "_frost_veins_hd", generateFrostVeins());
        windLoc = registerSmooth(tm, OririMod.MOD_ID + "_frost_wind_hd", generateFrostWind());
        impactCracksLoc = registerSmooth(tm, OririMod.MOD_ID + "_frost_impact_cracks", generateImpactCracks(false));
        impactGlowLoc = registerSmooth(tm, OririMod.MOD_ID + "_frost_impact_glow", generateImpactCracks(true));
    }

    private static ResourceLocation registerSmooth(TextureManager tm, String name, NativeImage image) {
        DynamicTexture tex = new DynamicTexture(image);
        tex.setFilter(true, false);
        return tm.register(name, tex);
    }

    public static ResourceLocation getSurface() { ensureLoaded(); return surfaceLoc; }
    public static ResourceLocation getVeins() { ensureLoaded(); return veinsLoc; }
    public static ResourceLocation getWind() { ensureLoaded(); return windLoc; }
    public static ResourceLocation getImpactCracks() { ensureLoaded(); return impactCracksLoc; }
    public static ResourceLocation getImpactGlow() { ensureLoaded(); return impactGlowLoc; }

    /**
     * 512x512 seamless toroidal pure crystalline glacial ice texture:
     * deep abyssal glacier sapphire -> translucent arctic azure -> faceted crystal ice plates
     * -> bright frosted rime -> dazzling snow-diamond ridges.
     */
    private static NativeImage generateFrostSurface() {
        NativeImage img = new NativeImage(SIZE, SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SIZE; y++) {
            double ay = ((double) y / SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);

            for (int x = 0; x < SIZE; x++) {
                double ax = ((double) x / SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                // Seamless 3D torus embedding
                float nx = (float) (cx * 2.1 + cy * 0.58);
                float ny = (float) (sx * 2.1 + sy * 0.58);
                float nz = (float) (sy * 2.1 - cx * 0.58);

                // Subtle crystalline facet domain warp
                float wx = (float) FastNoise.fbm3D(nx * 1.6f + 6.2f, ny * 1.6f - 3.4f, nz * 1.6f, 3) * 0.55f;
                float wy = (float) FastNoise.fbm3D(nx * 1.6f - 14.1f, ny * 1.6f + 11.7f, nz * 1.6f, 3) * 0.55f;
                float wz = (float) FastNoise.fbm3D(nx * 1.6f + 22.8f, ny * 1.6f + 5.9f, nz * 1.6f, 3) * 0.55f;

                float px = nx + wx;
                float py = ny + wy;
                float pz = nz + wz;

                // Deep glacial depth pockets (dark sapphire translucent ice interiors)
                float depth = (float) FastNoise.fbm3D(px * 1.45f, py * 1.45f, pz * 1.45f, 4) * 0.5f + 0.5f;

                // Crisp angular crystalline fracture planes (sharp bright ice facet ridges)
                double f1 = 1.0 - Math.abs(FastNoise.fbm3D(px * 3.0f + 2.1f, py * 3.0f - 7.3f, pz * 3.0f, 3));
                double f2 = 1.0 - Math.abs(FastNoise.fbm3D(px * 6.8f - 9.4f, py * 6.8f + 4.8f, pz * 6.8f, 2));
                float facets = (float) (Math.pow(Mth.clamp((float) f1, 0f, 1f), 2.6) * 0.62
                        + Math.pow(Mth.clamp((float) f2, 0f, 1f), 3.0) * 0.38);

                // Fine frosted crystal micro-sparkle grain
                float micro = (float) FastNoise.fbm3D(nx * 14.0f, ny * 14.0f, nz * 14.0f, 2) * 0.5f + 0.5f;

                float val = Mth.clamp(depth * 0.50f + facets * 0.44f + micro * 0.12f - 0.04f, 0.0f, 1.0f);

                // Pure Glacial Ice Color Ramp: Deep Sapphire -> Glacier Azure -> Crystal Cyan -> Snow Diamond
                int r, g, b;
                if (val < 0.26f) {
                    float t = val / 0.26f;
                    r = (int) Mth.lerp(t, 18, 52);
                    g = (int) Mth.lerp(t, 64, 138);
                    b = (int) Mth.lerp(t, 128, 212);
                } else if (val < 0.55f) {
                    float t = (val - 0.26f) / 0.29f;
                    r = (int) Mth.lerp(t, 52, 118);
                    g = (int) Mth.lerp(t, 138, 206);
                    b = (int) Mth.lerp(t, 212, 248);
                } else if (val < 0.82f) {
                    float t = (val - 0.55f) / 0.27f;
                    r = (int) Mth.lerp(t, 118, 204);
                    g = (int) Mth.lerp(t, 206, 242);
                    b = (int) Mth.lerp(t, 248, 255);
                } else {
                    float t = (val - 0.82f) / 0.18f;
                    r = (int) Mth.lerp(t, 204, 250);
                    g = (int) Mth.lerp(t, 242, 255);
                    b = 255;
                }

                img.setPixelRGBA(x, y, abgr(255, r, g, b));
            }
        }
        return img;
    }

    /**
     * 512x512 pure-black-backed razor-sharp glowing cyan-white internal ice crystal veins
     * for delicate selective HDR crystalline shimmer.
     */
    private static NativeImage generateFrostVeins() {
        NativeImage img = new NativeImage(SIZE, SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SIZE; y++) {
            double ay = ((double) y / SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);
            for (int x = 0; x < SIZE; x++) {
                double ax = ((double) x / SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                float nx = (float) (cx * 2.3 + sy * 0.5);
                float ny = (float) (sx * 2.3 - cy * 0.5);
                float nz = (float) (cy * 2.3 + cx * 0.5);

                float w = (float) FastNoise.fbm3D(nx * 1.4f + 3.7f, ny * 1.4f - 6.1f, nz * 1.4f, 2) * 0.55f;
                double n = Math.abs(FastNoise.fbm3D((nx + w) * 3.4f, (ny - w) * 3.4f, (nz + w) * 3.4f, 3));

                float vein = Mth.clamp((float) (1.0 - n * 6.2), 0.0f, 1.0f);
                vein = vein * vein * vein;

                int r = (int) (vein * Mth.lerp(vein, 120.0f, 245.0f));
                int g = (int) (vein * Mth.lerp(vein, 220.0f, 255.0f));
                int b = (int) (vein * 255.0f);
                int a = (int) (vein * 255.0f);
                img.setPixelRGBA(x, y, abgr(a, r, g, b));
            }
        }
        return img;
    }

    /**
     * 512x512 translucent swirling arctic frost-wind ribbons wrapping around the frozen planet.
     */
    private static NativeImage generateFrostWind() {
        NativeImage img = new NativeImage(SIZE, SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SIZE; y++) {
            double ay = ((double) y / SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);
            for (int x = 0; x < SIZE; x++) {
                double ax = ((double) x / SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                float nx = (float) (cx * 2.2 - cy * 0.45);
                float ny = (float) (sx * 2.2 + sy * 0.45);
                float nz = (float) (sy * 2.2 + cx * 0.45);

                float w = (float) FastNoise.fbm3D(nx * 1.2f + 9.4f, ny * 2.8f, nz * 1.2f - 5.2f, 2) * 0.75f;
                double ribbon = 1.0 - Math.abs(FastNoise.fbm3D((nx + w) * 2.4f, (ny - w) * 5.0f, nz * 2.4f, 3));
                float mask = Mth.clamp((float) Math.pow(Mth.clamp((float) ribbon, 0f, 1f), 3.0), 0.0f, 1.0f);

                int r = (int) Mth.lerp(mask, 165, 245);
                int g = (int) Mth.lerp(mask, 228, 255);
                int b = 255;
                int a = (int) (mask * 200.0f);
                img.setPixelRGBA(x, y, abgr(a, r, g, b));
            }
        }
        return img;
    }

    /**
     * 512x512 bottom-hemisphere shattered glacial impact overlay (applied world-upright after impact).
     */
    private static NativeImage generateImpactCracks(boolean glowOnly) {
        NativeImage img = new NativeImage(SIZE, SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SIZE; y++) {
            float v = (float) y / (float) SIZE; // 0 = top (+Y), 1 = bottom (-Y)
            float lat = (v - 0.5f) * 2.0f;

            for (int x = 0; x < SIZE; x++) {
                double lon = ((double) x / SIZE) * twoPi;
                float cx = (float) Math.cos(lon);
                float sx = (float) Math.sin(lon);
                float rLat = (float) Math.sqrt(Math.max(0.02f, 1.0f - lat * lat));
                float nx = cx * rLat;
                float ny = lat;
                float nz = sx * rLat;

                float boundaryNoise = (float) FastNoise.fbm3D(nx * 3.8f + 7.1f, ny * 3.8f, nz * 3.8f - 4.4f, 3) * 0.16f;
                float impactMask = smoothstep(0.45f + boundaryNoise, 0.72f + boundaryNoise, v);
                if (impactMask <= 0.004f) {
                    img.setPixelRGBA(x, y, 0);
                    continue;
                }

                float w = (float) FastNoise.fbm3D(nx * 3.4f - 6.3f, ny * 3.4f + 5.2f, nz * 3.4f, 2) * 0.30f;
                double c1 = Math.abs(FastNoise.fbm3D((nx + w) * 5.0f, (ny - w) * 5.0f, (nz + w) * 5.0f, 3));
                double c2 = Math.abs(FastNoise.fbm3D((nx - w) * 10.2f + 11.0f, (ny + w) * 10.2f, (nz - w) * 10.2f, 2));

                float major = Mth.clamp((float) (1.0 - c1 * 7.8), 0.0f, 1.0f);
                float minor = Mth.clamp((float) (1.0 - c2 * 9.2), 0.0f, 1.0f);
                float crack = Math.max(major * major, minor * minor * 0.75f);

                float rimeNoise = (float) FastNoise.fbm3D(nx * 6.5f + 15.0f, ny * 6.5f, nz * 6.5f, 3) * 0.5f + 0.5f;
                float rime = Mth.clamp(smoothstep(0.56f + boundaryNoise, 0.86f, v) * (0.55f + 0.45f * rimeNoise), 0.0f, 1.0f);

                if (glowOnly) {
                    float glow = Mth.clamp(crack * impactMask * (0.65f + 0.50f * rime), 0.0f, 1.0f);
                    int r = (int) (glow * Mth.lerp(glow, 85.0f, 235.0f));
                    int g = (int) (glow * Mth.lerp(glow, 210.0f, 255.0f));
                    int b = (int) (glow * 255.0f);
                    int a = (int) (glow * 255.0f);
                    img.setPixelRGBA(x, y, abgr(a, r, g, b));
                } else {
                    // Deep abyssal fractured sapphire ice crevices + bright white-cyan frost edges
                    float alpha = Mth.clamp((rime * 0.76f + crack * 0.95f) * impactMask, 0.0f, 0.96f);
                    int r = (int) Mth.lerp(crack, 14.0f, 185.0f);
                    int g = (int) Mth.lerp(crack, 42.0f, 240.0f);
                    int b = (int) Mth.lerp(crack, 96.0f, 255.0f);
                    int a = (int) (alpha * 255.0f);
                    img.setPixelRGBA(x, y, abgr(a, r, g, b));
                }
            }
        }
        return img;
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    private static int abgr(int a, int r, int g, int b) {
        return ((a & 0xFF) << 24) | ((b & 0xFF) << 16) | ((g & 0xFF) << 8) | (r & 0xFF);
    }
}
