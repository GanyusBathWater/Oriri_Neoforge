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
 * Generates high-resolution (512x512) seamless procedural solar plasma textures once on client init.
 * <p>
 * Inspired by Terraria: Wrath of the Gods — combines toroidal domain-warped FBM with cellular
 * convection granulation and sharp incandescent magma filaments so dark obsidian-crimson sunspot
 * valleys contrast dramatically against blazing molten orange, gold, and white-hot plasma crests.
 */
public final class SolarProceduralTextures {

    private static final int SIZE = 512;
    private static boolean initialized = false;

    private static ResourceLocation solarPlasmaLoc;
    private static ResourceLocation solarVeinsLoc;

    private SolarProceduralTextures() {
    }

    public static void ensureLoaded() {
        if (initialized) return;
        initialized = true;

        TextureManager tm = Minecraft.getInstance().getTextureManager();
        solarPlasmaLoc = registerSmooth(tm, OririMod.MOD_ID + "_solar_plasma_hd", generateSolarPlasma());
        solarVeinsLoc = registerSmooth(tm, OririMod.MOD_ID + "_solar_veins_hd", generateSolarVeins());
    }

    private static ResourceLocation registerSmooth(TextureManager tm, String name, NativeImage image) {
        DynamicTexture tex = new DynamicTexture(image);
        tex.setFilter(true, false); // GL_LINEAR bilinear smoothing
        return tm.register(name, tex);
    }

    public static ResourceLocation getSolarPlasma() {
        ensureLoaded();
        return solarPlasmaLoc;
    }

    public static ResourceLocation getSolarVeins() {
        ensureLoaded();
        return solarVeinsLoc;
    }

    /**
     * 512x512 seamless toroidal boiling solar magma / plasma surface:
     * deep dark volcanic-crimson convection valleys -> fiery scarlet -> blazing molten orange
     * -> luminous gold -> incandescent white-yellow plasma filaments.
     */
    private static NativeImage generateSolarPlasma() {
        NativeImage img = new NativeImage(SIZE, SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SIZE; y++) {
            double ay = ((double) y / SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);

            for (int x = 0; x < SIZE; x++) {
                double ax = ((double) x / SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                // Seamless 3D torus coordinates
                float nx = (float) (cx * 2.1 + cy * 0.60);
                float ny = (float) (sx * 2.1 + sy * 0.60);
                float nz = (float) (sy * 2.1 - cx * 0.60);

                // Two-stage domain warping for violent, churning solar fluid turbulence
                float wx1 = (float) FastNoise.fbm3D(nx * 1.1f + 11.3f, ny * 1.1f + 4.7f, nz * 1.1f, 3) * 0.95f;
                float wy1 = (float) FastNoise.fbm3D(nx * 1.1f + 31.1f, ny * 1.1f + 19.2f, nz * 1.1f + 7.4f, 3) * 0.95f;
                float wz1 = (float) FastNoise.fbm3D(nx * 1.1f - 15.6f, ny * 1.1f + 27.8f, nz * 1.1f - 3.1f, 3) * 0.95f;

                float px = nx + wx1;
                float py = ny + wy1;
                float pz = nz + wz1;

                // Secondary fine plasma curl warp
                float wx2 = (float) FastNoise.fbm3D(px * 2.2f + 3.1f, py * 2.2f - 6.4f, pz * 2.2f, 2) * 0.35f;
                float wy2 = (float) FastNoise.fbm3D(px * 2.2f - 9.2f, py * 2.2f + 12.1f, pz * 2.2f, 2) * 0.35f;

                // Broad convective magma cells + dark sunspot valleys
                float broad = (float) FastNoise.fbm3D((px + wx2) * 1.35f, (py + wy2) * 1.35f, pz * 1.35f, 4);
                // Sharp cellular ridge granulation (bright glowing plasma rims around dark cooling crust cells)
                double r1 = 1.0 - Math.abs(FastNoise.fbm3D((px - wy2) * 2.0f + 5.2f, (py + wx2) * 2.0f, pz * 2.0f, 3));
                double r2 = 1.0 - Math.abs(FastNoise.fbm3D((px + wx2) * 4.2f - 8.1f, (py - wy2) * 4.2f, (pz + wx1) * 4.2f, 2));
                float ridge = (float) (Math.pow(Mth.clamp((float) r1, 0f, 1f), 2.8) * 0.65
                        + Math.pow(Mth.clamp((float) r2, 0f, 1f), 3.4) * 0.35);

                // High-contrast mapping: pull dark valleys deep while keeping ridges blazing hot
                float raw = Mth.clamp(broad * 0.50f + 0.38f + ridge * 0.52f, 0.0f, 1.0f);
                // S-curve contrast boost
                float val = Mth.clamp(raw * raw * (3.0f - 2.0f * raw), 0.0f, 1.0f);

                int r, g, b;
                if (val < 0.22f) {
                    // Deep charred obsidian-crimson sunspot / cooled lava crust
                    float t = val / 0.22f;
                    r = (int) Mth.lerp(t, 26, 125);
                    g = (int) Mth.lerp(t, 1, 8);
                    b = 0;
                } else if (val < 0.48f) {
                    // Intense volcanic crimson -> deep molten red-orange
                    float t = (val - 0.22f) / 0.26f;
                    r = (int) Mth.lerp(t, 125, 248);
                    g = (int) Mth.lerp(t, 8, 56);
                    b = (int) Mth.lerp(t, 0, 3);
                } else if (val < 0.74f) {
                    // Blazing solar orange -> radiant molten gold
                    float t = (val - 0.48f) / 0.26f;
                    r = 255;
                    g = (int) Mth.lerp(t, 56, 178);
                    b = (int) Mth.lerp(t, 3, 22);
                } else if (val < 0.90f) {
                    // Radiant gold -> incandescent yellow-white
                    float t = (val - 0.74f) / 0.16f;
                    r = 255;
                    g = (int) Mth.lerp(t, 178, 240);
                    b = (int) Mth.lerp(t, 22, 130);
                } else {
                    // Blinding pure white-hot plasma filaments
                    float t = (val - 0.90f) / 0.10f;
                    r = 255;
                    g = (int) Mth.lerp(t, 240, 255);
                    b = (int) Mth.lerp(t, 130, 245);
                }

                img.setPixelRGBA(x, y, abgr(255, r, g, b));
            }
        }
        return img;
    }

    /**
     * 512x512 pure-black-backed incandescent plasma cracks for additive HDR bloom.
     * Because gaps are pure black (0,0,0), additive blending NEVER washes out the dark magma crust!
     */
    private static NativeImage generateSolarVeins() {
        NativeImage img = new NativeImage(SIZE, SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SIZE; y++) {
            double ay = ((double) y / SIZE) * twoPi;
            double cy = Math.cos(ay), sy = Math.sin(ay);
            for (int x = 0; x < SIZE; x++) {
                double ax = ((double) x / SIZE) * twoPi;
                double cx = Math.cos(ax), sx = Math.sin(ax);

                float nx = (float) (cx * 2.4 + sy * 0.55);
                float ny = (float) (sx * 2.4 - cy * 0.55);
                float nz = (float) (cy * 2.4 + cx * 0.55);

                float w1 = (float) FastNoise.fbm3D(nx + 4.1f, ny - 8.3f, nz + 2.7f, 3) * 0.80f;
                float w2 = (float) FastNoise.fbm3D(nx - 12.4f, ny + 6.9f, nz - 5.1f, 2) * 0.45f;
                double n = Math.abs(FastNoise.fbm3D((nx + w1) * 2.1f, (ny - w1) * 2.1f, (nz + w2) * 2.1f, 3));

                // Very sharp filament threshold so ONLY thin incandescent magma veins glow
                float vein = Mth.clamp((float) (1.0 - n * 4.2), 0.0f, 1.0f);
                vein = vein * vein * vein;

                int r = (int) (vein * 255.0f);
                int g = (int) (vein * Mth.lerp(vein, 115.0f, 250.0f));
                int b = (int) (vein * Mth.lerp(vein, 15.0f, 210.0f));
                int a = (int) (vein * 255.0f);
                img.setPixelRGBA(x, y, abgr(a, r, g, b));
            }
        }
        return img;
    }

    private static int abgr(int a, int r, int g, int b) {
        return ((a & 0xFF) << 24) | ((b & 0xFF) << 16) | ((g & 0xFF) << 8) | (r & 0xFF);
    }
}
