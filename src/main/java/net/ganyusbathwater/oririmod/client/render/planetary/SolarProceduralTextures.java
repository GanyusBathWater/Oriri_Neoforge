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
 * Lazily generates high-resolution seamless procedural textures once on client init:
 * <ul>
 *   <li>{@code SOLAR_PLASMA} (512x512): Deep Wrath-of-the-Gods boiling volcanic lava &amp; solar granulation.</li>
 *   <li>{@code SOLAR_CONVECTION} (512x512): Translucent churning molten-orange plasma wisps.</li>
 *   <li>{@code SOLAR_VEINS} (512x512): Pure-black-backed razor-sharp incandescent magma cracks for HDR bloom.</li>
 *   <li>{@code WIND_STREAK} (128x128): Feathered wispy anime air-slipstream ribbon texture (zero hard edges).</li>
 *   <li>{@code WIND_GUST} (256x256): Soft billowing turbulent wind/air-pressure cloud texture for ground push.</li>
 * </ul>
 */
public final class SolarProceduralTextures {

    private static final int SOLAR_SIZE = 512;
    private static boolean initialized = false;

    private static ResourceLocation solarPlasmaLoc;
    private static ResourceLocation solarConvectionLoc;
    private static ResourceLocation solarVeinsLoc;
    private static ResourceLocation windStreakLoc;
    private static ResourceLocation windGustLoc;

    private SolarProceduralTextures() {
    }

    public static void ensureLoaded() {
        if (initialized) return;
        initialized = true;

        TextureManager tm = Minecraft.getInstance().getTextureManager();
        solarPlasmaLoc = registerSmooth(tm, OririMod.MOD_ID + "_solar_plasma_v3", generateSolarPlasma());
        solarConvectionLoc = registerSmooth(tm, OririMod.MOD_ID + "_solar_convection_v3", generateSolarConvection());
        solarVeinsLoc = registerSmooth(tm, OririMod.MOD_ID + "_solar_veins_v3", generateSolarVeins());
        windStreakLoc = registerSmooth(tm, OririMod.MOD_ID + "_wind_streak_v3", generateWindStreak());
        windGustLoc = registerSmooth(tm, OririMod.MOD_ID + "_wind_gust_v3", generateWindGust());
    }

    private static ResourceLocation registerSmooth(TextureManager tm, String name, NativeImage image) {
        DynamicTexture tex = new DynamicTexture(image);
        tex.setFilter(true, false);
        return tm.register(name, tex);
    }

    public static ResourceLocation getSolarPlasma() { ensureLoaded(); return solarPlasmaLoc; }
    public static ResourceLocation getSolarConvection() { ensureLoaded(); return solarConvectionLoc; }
    public static ResourceLocation getSolarVeins() { ensureLoaded(); return solarVeinsLoc; }
    public static ResourceLocation getWindStreak() { ensureLoaded(); return windStreakLoc; }
    public static ResourceLocation getWindGust() { ensureLoaded(); return windGustLoc; }

    /**
     * 512x512 seamless toroidal solar photosphere texture (NASA SDO / Terraria Wrath-of-the-Gods style):
     * combines high-frequency solar granulation cells, sweeping fibrous magnetic plasma currents,
     * blazing white-gold active regions (plages), and crisp fiery crimson sunspot fissures.
     */
    private static NativeImage generateSolarPlasma() {
        NativeImage img = new NativeImage(SOLAR_SIZE, SOLAR_SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SOLAR_SIZE; y++) {
            double ay = ((double) y / SOLAR_SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);

            for (int x = 0; x < SOLAR_SIZE; x++) {
                double ax = ((double) x / SOLAR_SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                // Seamless 3D torus embedding
                float nx = (float) (cx * 2.0 + cy * 0.55);
                float ny = (float) (sx * 2.0 + sy * 0.55);
                float nz = (float) (sy * 2.0 - cx * 0.55);

                // 1. Magnetic curl warp for sweeping fibrous solar plasma currents
                float wx = (float) FastNoise.fbm3D(nx * 1.2f + 13.7f, ny * 1.2f + 5.1f, nz * 1.2f, 3) * 0.90f;
                float wy = (float) FastNoise.fbm3D(nx * 1.2f + 29.4f, ny * 1.2f + 17.8f, nz * 1.2f + 8.3f, 3) * 0.90f;
                float wz = (float) FastNoise.fbm3D(nx * 1.2f - 18.2f, ny * 1.2f + 24.6f, nz * 1.2f - 4.9f, 3) * 0.90f;

                float px = nx + wx;
                float py = ny + wy;
                float pz = nz + wz;

                // 2. High-frequency solar granulation (thousands of crisp boiling convection granules!)
                double g1 = 1.0 - Math.abs(FastNoise.fbm3D(px * 5.2f + 2.3f, py * 5.2f - 4.1f, pz * 5.2f, 2));
                double g2 = 1.0 - Math.abs(FastNoise.fbm3D(px * 10.5f - 7.8f, py * 10.5f + 9.4f, pz * 10.5f, 2));
                float granulation = (float) (Math.pow(Mth.clamp((float) g1, 0f, 1f), 1.8) * 0.62
                        + Math.pow(Mth.clamp((float) g2, 0f, 1f), 2.0) * 0.38);

                // 3. Sweeping fibrous magnetic plasma streams
                double stream = 1.0 - Math.abs(FastNoise.fbm3D(
                        (px + wy * 0.5f) * 2.6f, (py - wz * 0.5f) * 2.6f, (pz + wx * 0.5f) * 2.6f, 3));
                float filaments = (float) Math.pow(Mth.clamp((float) stream, 0f, 1f), 2.4);

                // 4. Broad stellar active-region field (creates bright incandescent plages & sparse scarlet rifts)
                float activeField = (float) FastNoise.fbm3D(nx * 1.05f + 41.2f, ny * 1.05f - 19.7f, nz * 1.05f, 3);
                float activeNorm = Mth.clamp(activeField * 0.65f + 0.52f, 0.0f, 1.0f);

                // Combine into refined stellar luminance: predominantly blazing solar gold-orange with crisp detail
                float val = Mth.clamp(
                        activeNorm * 0.42f + granulation * 0.36f + filaments * 0.32f - 0.06f,
                        0.0f, 1.0f);

                // Boost hottest active plages into blinding stellar white-gold
                if (activeNorm > 0.72f) {
                    val = Mth.clamp(val + (activeNorm - 0.72f) * 0.75f, 0.0f, 1.0f);
                }
                // Carve sparse, sharp, fiery scarlet sunspot/magnetic rifts (never muddy brown!)
                if (activeNorm < 0.22f) {
                    val *= Mth.lerp(activeNorm / 0.22f, 0.35f, 1.0f);
                }

                // True Stellar Blackbody Color Ramp (Fiery Crimson -> Solar Orange -> Radiant Gold -> White-Hot)
                int r, g, b;
                if (val < 0.20f) {
                    float t = val / 0.20f;
                    r = (int) Mth.lerp(t, 92, 195);
                    g = (int) Mth.lerp(t, 6, 22);
                    b = 0;
                } else if (val < 0.46f) {
                    float t = (val - 0.20f) / 0.26f;
                    r = (int) Mth.lerp(t, 195, 252);
                    g = (int) Mth.lerp(t, 22, 88);
                    b = (int) Mth.lerp(t, 0, 4);
                } else if (val < 0.72f) {
                    float t = (val - 0.46f) / 0.26f;
                    r = 255;
                    g = (int) Mth.lerp(t, 88, 182);
                    b = (int) Mth.lerp(t, 4, 24);
                } else if (val < 0.89f) {
                    float t = (val - 0.72f) / 0.17f;
                    r = 255;
                    g = (int) Mth.lerp(t, 182, 242);
                    b = (int) Mth.lerp(t, 24, 138);
                } else {
                    float t = (val - 0.89f) / 0.11f;
                    r = 255;
                    g = (int) Mth.lerp(t, 242, 255);
                    b = (int) Mth.lerp(t, 138, 248);
                }

                img.setPixelRGBA(x, y, abgr(255, r, g, b));
            }
        }
        return img;
    }

    /**
     * 512x512 fine fibrous solar plasma currents &amp; bright wisps layered over the photosphere
     * for shimmering, electric, living stellar motion.
     */
    private static NativeImage generateSolarConvection() {
        NativeImage img = new NativeImage(SOLAR_SIZE, SOLAR_SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SOLAR_SIZE; y++) {
            double ay = ((double) y / SOLAR_SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);
            for (int x = 0; x < SOLAR_SIZE; x++) {
                double ax = ((double) x / SOLAR_SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                float nx = (float) (cx * 2.6 - cy * 0.55);
                float ny = (float) (sx * 2.6 + sy * 0.55);
                float nz = (float) (sy * 2.6 + cx * 0.55);

                float w = (float) FastNoise.fbm3D(nx * 1.4f + 7.2f, ny * 1.4f - 3.9f, nz * 1.4f + 12.1f, 2) * 0.85f;
                // Crisp fibrous solar plasma tendrils instead of big blobby patches
                double ridge = 1.0 - Math.abs(FastNoise.fbm3D((nx + w) * 3.4f, (ny - w) * 3.4f, nz * 3.4f, 3));
                float fine = (float) FastNoise.fbm3D(nx * 7.5f, ny * 7.5f, nz * 7.5f, 2);
                float mask = Mth.clamp((float) Math.pow(Mth.clamp((float) ridge, 0f, 1f), 2.8) * (0.75f + fine * 0.35f), 0.0f, 1.0f);

                int r = 255;
                int g = (int) Mth.lerp(mask, 110, 238);
                int b = (int) Mth.lerp(mask, 12, 135);
                int a = (int) (mask * 210.0f);
                img.setPixelRGBA(x, y, abgr(a, r, g, b));
            }
        }
        return img;
    }

    /**
     * 512x512 pure-black-backed delicate incandescent solar flare arcs &amp; bright magnetic plages
     * for crisp HDR bloom under Iris/Complementary without washing out the sphere.
     */
    private static NativeImage generateSolarVeins() {
        NativeImage img = new NativeImage(SOLAR_SIZE, SOLAR_SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SOLAR_SIZE; y++) {
            double ay = ((double) y / SOLAR_SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);
            for (int x = 0; x < SOLAR_SIZE; x++) {
                double ax = ((double) x / SOLAR_SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                float nx = (float) (cx * 2.5 + sy * 0.55);
                float ny = (float) (sx * 2.5 - cy * 0.55);
                float nz = (float) (cy * 2.5 + cx * 0.55);

                float w1 = (float) FastNoise.fbm3D(nx * 1.3f + 4.1f, ny * 1.3f - 8.3f, nz * 1.3f + 2.7f, 3) * 0.90f;
                float w2 = (float) FastNoise.fbm3D(nx * 2.2f - 12.4f, ny * 2.2f + 6.9f, nz * 2.2f - 5.1f, 2) * 0.45f;
                double n = Math.abs(FastNoise.fbm3D((nx + w1) * 3.1f, (ny - w1) * 3.1f, (nz + w2) * 3.1f, 3));

                // Fine electric solar flare filaments
                float vein = Mth.clamp((float) (1.0 - n * 6.0), 0.0f, 1.0f);
                vein = vein * vein * vein;

                int r = (int) (vein * 255.0f);
                int g = (int) (vein * Mth.lerp(vein, 155.0f, 245.0f));
                int b = (int) (vein * Mth.lerp(vein, 35.0f, 200.0f));
                int a = (int) (vein * 255.0f);
                img.setPixelRGBA(x, y, abgr(a, r, g, b));
            }
        }
        return img;
    }

    /**
     * 128x128 feathered wispy wind-streamline texture for anime air-displacement traces.
     * Smoothly fades to 0 alpha on all 4 edges with subtle lengthwise wind-fiber variation.
     */
    private static NativeImage generateWindStreak() {
        int s = 128;
        NativeImage img = new NativeImage(s, s, true);
        for (int y = 0; y < s; y++) {
            float v = (y + 0.5f) / s; // across ribbon width (0..1)
            float cross = Mth.sin(v * Mth.PI);
            cross = cross * cross * cross; // ultra-soft feathered side edges
            for (int x = 0; x < s; x++) {
                float u = (x + 0.5f) / s; // along ribbon length (0..1)
                float along = Mth.sin(u * Mth.PI);
                along = along * along;
                float wisp = (float) (0.72 + 0.28 * FastNoise.fbm3D(u * 4.5f, v * 6.0f, 1.7f, 2));
                float alpha = Mth.clamp(cross * along * wisp, 0.0f, 1.0f);
                img.setPixelRGBA(x, y, abgr((int) (alpha * 255.0f), 240, 248, 255));
            }
        }
        return img;
    }

    /**
     * 256x256 soft billowing turbulent air-gust / wind-cloud patch for pre-impact ground wind.
     * Completely soft-edged organic wind clouds — zero drawn lines or sharp borders.
     */
    private static NativeImage generateWindGust() {
        int s = 256;
        NativeImage img = new NativeImage(s, s, true);
        float half = s * 0.5f;
        for (int y = 0; y < s; y++) {
            float dy = (y + 0.5f - half) / half;
            for (int x = 0; x < s; x++) {
                float dx = (x + 0.5f - half) / half;
                // Elongated wind-gust puff (wider along X, softer along Y)
                float dist = (float) Math.sqrt(dx * dx * 0.75f + dy * dy * 1.45f);
                if (dist >= 1.0f) {
                    img.setPixelRGBA(x, y, 0);
                    continue;
                }
                float mask = 1.0f - smoothstep(0.18f, 1.0f, dist);
                mask = mask * mask;
                float n = (float) FastNoise.fbm3D(dx * 3.4f + 5.1f, dy * 4.2f - 2.3f, 8.7f, 3);
                float cloud = Mth.clamp(0.55f + n * 0.65f, 0.0f, 1.0f);
                float alpha = Mth.clamp(mask * cloud, 0.0f, 1.0f);
                img.setPixelRGBA(x, y, abgr((int) (alpha * 255.0f), 235, 244, 252));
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
