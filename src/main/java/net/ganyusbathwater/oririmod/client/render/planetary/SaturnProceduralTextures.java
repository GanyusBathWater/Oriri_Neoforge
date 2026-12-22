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
 * Generates high-resolution seamless procedural textures for The Saturn once on client init:
 * <ul>
 *   <li>{@code SATURN_SURFACE} (512x512): Detailed Cassini-style banded amber/gold/bronze gas giant
 *       with turbulent zonal jet streams, swirling storm eddies, and subtle crystalline flecks.</li>
 *   <li>{@code SATURN_RING} (512x128): Multi-ringlet planetary asteroid belt with fine concentric
 *       dust/ice bands, translucent gaps, and soft feathered inner/outer edges.</li>
 *   <li>{@code SATURN_GEM_SPARKLE} (128x128): Crisp pure-black-backed 4-point + 8-point crystalline
 *       gemstone starburst for multi-colored jewel shines.</li>
 * </ul>
 */
public final class SaturnProceduralTextures {

    private static final int SURF_SIZE = 512;
    private static boolean initialized = false;

    private static ResourceLocation surfaceLoc;
    private static ResourceLocation ringLoc;
    private static ResourceLocation gemSparkleLoc;
    private static ResourceLocation impactCracksLoc;
    private static ResourceLocation impactEmbersLoc;

    private SaturnProceduralTextures() {
    }

    public static void ensureLoaded() {
        if (initialized) return;
        initialized = true;

        TextureManager tm = Minecraft.getInstance().getTextureManager();
        surfaceLoc = registerSmooth(tm, OririMod.MOD_ID + "_saturn_surface_hd", generateSaturnSurface());
        ringLoc = registerSmooth(tm, OririMod.MOD_ID + "_saturn_ring_hd", generateSaturnRing());
        gemSparkleLoc = registerSmooth(tm, OririMod.MOD_ID + "_saturn_gem_sparkle", generateGemSparkle());
        impactCracksLoc = registerSmooth(tm, OririMod.MOD_ID + "_saturn_impact_cracks", generateImpactCracks(false));
        impactEmbersLoc = registerSmooth(tm, OririMod.MOD_ID + "_saturn_impact_embers", generateImpactCracks(true));
    }

    private static ResourceLocation registerSmooth(TextureManager tm, String name, NativeImage image) {
        DynamicTexture tex = new DynamicTexture(image);
        tex.setFilter(true, false);
        return tm.register(name, tex);
    }

    public static ResourceLocation getSurface() { ensureLoaded(); return surfaceLoc; }
    public static ResourceLocation getRing() { ensureLoaded(); return ringLoc; }
    public static ResourceLocation getGemSparkle() { ensureLoaded(); return gemSparkleLoc; }
    public static ResourceLocation getImpactCracks() { ensureLoaded(); return impactCracksLoc; }
    public static ResourceLocation getImpactEmbers() { ensureLoaded(); return impactEmbersLoc; }

    /**
     * 512x512 seamless equirectangular-friendly banded amber gas giant texture.
     * Periodic horizontally (u = 0..1 wraps seamlessly around longitude) with rich zonal jet bands,
     * swirling eddies along band shears, and warm amber/honey/bronze/champagne color depth.
     */
    private static NativeImage generateSaturnSurface() {
        NativeImage img = new NativeImage(SURF_SIZE, SURF_SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SURF_SIZE; y++) {
            float v = (float) y / (float) SURF_SIZE; // 0 = north pole, 1 = south pole
            float lat = (v - 0.5f) * 2.0f;           // -1 .. +1
            float polarFactor = Mth.clamp(Math.abs(lat), 0.0f, 1.0f);

            for (int x = 0; x < SURF_SIZE; x++) {
                double lon = ((double) x / SURF_SIZE) * twoPi;
                float cx = (float) Math.cos(lon);
                float sx = (float) Math.sin(lon);

                // Cylindrical-spherical coordinates (100% seamless around longitude!)
                float rLat = (float) Math.sqrt(Math.max(0.02f, 1.0f - lat * lat));
                float nx = cx * rLat;
                float ny = lat;
                float nz = sx * rLat;

                // Zonal shear domain warp: pushes band boundaries into swirling Kelvin-Helmholtz waves & eddies
                float shearWarp = (float) FastNoise.fbm3D(nx * 2.8f + 4.1f, ny * 9.5f, nz * 2.8f - 2.7f, 3) * 0.095f;
                float fineCurl = (float) FastNoise.fbm3D(nx * 7.5f - 11.2f, ny * 22.0f, nz * 7.5f + 6.4f, 3) * 0.035f;
                float warpedLat = lat + shearWarp + fineCurl;

                // Multi-frequency Cassini zonal atmospheric bands
                float b1 = 0.5f + 0.5f * Mth.sin(warpedLat * 18.0f);
                float b2 = 0.5f + 0.5f * Mth.sin(warpedLat * 39.0f + 1.4f);
                float b3 = 0.5f + 0.5f * Mth.cos(warpedLat * 74.0f - 0.8f);
                float bands = b1 * 0.52f + b2 * 0.30f + b3 * 0.18f;

                // Fine longitudinal storm streaks & eddies
                float eddies = (float) FastNoise.fbm3D(nx * 4.5f + 18.0f, warpedLat * 14.0f, nz * 4.5f - 9.0f, 4);
                float microDetail = (float) FastNoise.fbm3D(nx * 14.0f, warpedLat * 32.0f, nz * 14.0f, 2);

                // Subtle oval amber storm cyclones embedded in mid-latitudes
                double stormNoise = 1.0 - Math.abs(FastNoise.fbm3D(nx * 3.4f - 5.5f, lat * 6.2f + 2.1f, nz * 3.4f, 3));
                float stormHighlight = (float) Math.pow(Mth.clamp((float) stormNoise, 0f, 1f), 4.5) * 0.28f;

                // Polar darkening (subtle deeper bronze-amber hexagonal polar hood)
                float polarShade = 1.0f - 0.32f * (float) Math.pow(polarFactor, 3.0);

                float val = Mth.clamp((bands * 0.68f + (eddies * 0.5f + 0.5f) * 0.24f + microDetail * 0.08f + stormHighlight) * polarShade, 0.0f, 1.0f);

                // Rich Jeweled Amber / Honey / Bronze / Champagne-Gold Saturn Palette
                int r, g, b;
                if (val < 0.24f) {
                    // Deep chestnut-bronze dark equatorial belt
                    float t = val / 0.24f;
                    r = (int) Mth.lerp(t, 94, 158);
                    g = (int) Mth.lerp(t, 44, 82);
                    b = (int) Mth.lerp(t, 12, 22);
                } else if (val < 0.52f) {
                    // Warm burnt-amber & caramel storm zone
                    float t = (val - 0.24f) / 0.28f;
                    r = (int) Mth.lerp(t, 158, 218);
                    g = (int) Mth.lerp(t, 82, 138);
                    b = (int) Mth.lerp(t, 22, 42);
                } else if (val < 0.80f) {
                    // Luminous honey-gold main band
                    float t = (val - 0.52f) / 0.28f;
                    r = (int) Mth.lerp(t, 218, 246);
                    g = (int) Mth.lerp(t, 138, 198);
                    b = (int) Mth.lerp(t, 42, 96);
                } else {
                    // Bright crystalline champagne-ivory cloud crests
                    float t = (val - 0.80f) / 0.20f;
                    r = (int) Mth.lerp(t, 246, 255);
                    g = (int) Mth.lerp(t, 198, 236);
                    b = (int) Mth.lerp(t, 96, 178);
                }

                img.setPixelRGBA(x, y, abgr(255, r, g, b));
            }
        }
        return img;
    }

    /**
     * 512x128 seamless planetary ring texture:
     * U (0..512) wraps seamlessly around circumference with asteroid dust grain;
     * V (0..128) spans inner -> outer radius with fine Cassini ringlets, gaps, and feathered edges.
     */
    private static NativeImage generateSaturnRing() {
        int w = 512;
        int h = 128;
        NativeImage img = new NativeImage(w, h, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < h; y++) {
            float v = (y + 0.5f) / (float) h; // 0 = inner ring edge, 1 = outer ring edge

            // Smooth feathered inner & outer edges (zero hard washer border!)
            float edgeFade = smoothstep(0.0f, 0.14f, v) * (1.0f - smoothstep(0.84f, 1.0f, v));

            // Realistic Cassini-like fine concentric ringlets + a clean dark translucent division near v=0.62
            float r1 = 0.5f + 0.5f * Mth.sin(v * 34.0f);
            float r2 = 0.5f + 0.5f * Mth.sin(v * 82.0f + 1.2f);
            float r3 = 0.5f + 0.5f * Mth.cos(v * 165.0f);
            float ringlet = 0.35f + 0.35f * r1 + 0.20f * r2 + 0.10f * r3;

            // Subtle Cassini division gap around v = 0.62
            float gapDist = Math.abs(v - 0.62f);
            float gapMask = smoothstep(0.015f, 0.065f, gapDist);
            float radialDensity = edgeFade * ringlet * (0.18f + 0.82f * gapMask);

            for (int x = 0; x < w; x++) {
                double ang = ((double) x / w) * twoPi;
                float cx = (float) Math.cos(ang);
                float sx = (float) Math.sin(ang);

                // Fine shimmering asteroid-dust grain streaming around the ring
                float grain = (float) FastNoise.fbm3D(cx * 8.0f, v * 36.0f, sx * 8.0f, 3);
                float sparkle = (float) FastNoise.fbm3D(cx * 24.0f + 9.0f, v * 58.0f, sx * 24.0f - 4.0f, 2);
                float localDensity = Mth.clamp(radialDensity * (0.78f + grain * 0.32f), 0.0f, 1.0f);

                float bright = Mth.clamp(r1 * 0.55f + r2 * 0.30f + Math.max(0.0f, sparkle) * 0.45f, 0.0f, 1.0f);
                int r = (int) Mth.lerp(bright, 198, 255);
                int g = (int) Mth.lerp(bright, 138, 232);
                int b = (int) Mth.lerp(bright, 58, 168);
                int a = (int) (localDensity * 235.0f);

                img.setPixelRGBA(x, y, abgr(a, r, g, b));
            }
        }
        return img;
    }

    /**
     * 128x128 pure-black-backed crisp crystalline starburst glint for Saturn's multi-colored gems.
     */
    private static NativeImage generateGemSparkle() {
        int s = 128;
        NativeImage img = new NativeImage(s, s, true);
        float half = s * 0.5f;

        for (int y = 0; y < s; y++) {
            float dy = (y + 0.5f - half) / half;
            for (int x = 0; x < s; x++) {
                float dx = (x + 0.5f - half) / half;
                float r = (float) Math.sqrt(dx * dx + dy * dy);
                if (r >= 1.0f) {
                    img.setPixelRGBA(x, y, 0);
                    continue;
                }

                // Bright faceted diamond core
                float core = (float) Math.exp(-16.0 * r * r);
                // Crisp 4-point primary star rays
                float rayH = (float) Math.exp(-26.0 * dy * dy) * (float) Math.exp(-2.8 * dx * dx);
                float rayV = (float) Math.exp(-26.0 * dx * dx) * (float) Math.exp(-2.8 * dy * dy);
                // Subtle 45-degree secondary crystal facet glint
                float d1 = (dx + dy) * 0.7071f;
                float d2 = (dx - dy) * 0.7071f;
                float diag = ((float) Math.exp(-38.0 * d1 * d1) * (float) Math.exp(-5.5 * d2 * d2)
                        + (float) Math.exp(-38.0 * d2 * d2) * (float) Math.exp(-5.5 * d1 * d1)) * 0.45f;

                float edgeZero = 1.0f - smoothstep(0.75f, 1.0f, r);
                float intensity = Mth.clamp((core * 1.15f + (rayH + rayV) * 0.85f + diag) * edgeZero, 0.0f, 1.0f);

                int c = (int) (intensity * 255.0f);
                img.setPixelRGBA(x, y, abgr(c, c, c, c));
            }
        }
        return img;
    }

    /**
     * 512x512 bottom-hemisphere burning &amp; fractured impact overlay for Saturn after colliding with the ground.
     * <ul>
     *   <li>{@code embersOnly == false}: Charred dark volcanic scorch &amp; jagged tectonic fracture crust
     *       hugging the bottom impact region (completely transparent on the upper half of the sphere).</li>
     *   <li>{@code embersOnly == true}: Pure-black-backed blazing molten-orange/gold ember veins inside
     *       those exact cracks for selective HDR bloom.</li>
     * </ul>
     */
    private static NativeImage generateImpactCracks(boolean embersOnly) {
        NativeImage img = new NativeImage(SURF_SIZE, SURF_SIZE, true);
        double twoPi = Math.PI * 2.0;

        for (int y = 0; y < SURF_SIZE; y++) {
            float v = (float) y / (float) SURF_SIZE; // 0 = top pole (+Y), 0.5 = equator, 1.0 = bottom pole (-Y)
            float lat = (v - 0.5f) * 2.0f;           // -1 (top) .. +1 (bottom)

            for (int x = 0; x < SURF_SIZE; x++) {
                double lon = ((double) x / SURF_SIZE) * twoPi;
                float cx = (float) Math.cos(lon);
                float sx = (float) Math.sin(lon);
                float rLat = (float) Math.sqrt(Math.max(0.02f, 1.0f - lat * lat));
                float nx = cx * rLat;
                float ny = lat;
                float nz = sx * rLat;

                // Jagged upward-reaching impact boundary around the lower half of the sphere (v ~ 0.48..1.0)
                float boundaryNoise = (float) FastNoise.fbm3D(nx * 3.8f + 5.1f, ny * 3.8f, nz * 3.8f - 2.4f, 3) * 0.16f;
                float impactMask = smoothstep(0.46f + boundaryNoise, 0.72f + boundaryNoise, v);
                if (impactMask <= 0.004f) {
                    img.setPixelRGBA(x, y, 0);
                    continue;
                }

                // Multi-scale jagged tectonic fracture cracks
                float w = (float) FastNoise.fbm3D(nx * 3.2f - 8.3f, ny * 3.2f + 4.2f, nz * 3.2f, 2) * 0.35f;
                double c1 = Math.abs(FastNoise.fbm3D((nx + w) * 4.8f, (ny - w) * 4.8f, (nz + w) * 4.8f, 3));
                double c2 = Math.abs(FastNoise.fbm3D((nx - w) * 9.6f + 13.0f, (ny + w) * 9.6f, (nz - w) * 9.6f, 2));

                float majorCrack = Mth.clamp((float) (1.0 - c1 * 7.5), 0.0f, 1.0f);
                float minorCrack = Mth.clamp((float) (1.0 - c2 * 9.0), 0.0f, 1.0f);
                float crack = Math.max(majorCrack * majorCrack, minorCrack * minorCrack * 0.75f);

                // Scorched/charred rim near the bottom ground-contact seam
                float scorchNoise = (float) FastNoise.fbm3D(nx * 6.0f + 19.0f, ny * 6.0f, nz * 6.0f, 3) * 0.5f + 0.5f;
                float scorch = Mth.clamp(smoothstep(0.56f + boundaryNoise, 0.86f, v) * (0.55f + 0.45f * scorchNoise), 0.0f, 1.0f);

                if (embersOnly) {
                    float ember = Mth.clamp(crack * impactMask * (0.65f + 0.55f * scorch), 0.0f, 1.0f);
                    int r = (int) (ember * 255.0f);
                    int g = (int) (ember * Mth.lerp(ember, 75.0f, 225.0f));
                    int b = (int) (ember * Mth.lerp(ember, 6.0f, 115.0f));
                    int a = (int) (ember * 255.0f);
                    img.setPixelRGBA(x, y, abgr(a, r, g, b));
                } else {
                    // Charred obsidian-brown scorched crust + glowing fiery crack borders
                    float crustAlpha = Mth.clamp((scorch * 0.82f + crack * 0.95f) * impactMask, 0.0f, 0.96f);
                    int r = (int) Mth.lerp(crack, 32.0f, 245.0f);
                    int g = (int) Mth.lerp(crack, 14.0f, 88.0f);
                    int b = (int) Mth.lerp(crack, 8.0f, 12.0f);
                    int a = (int) (crustAlpha * 255.0f);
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
