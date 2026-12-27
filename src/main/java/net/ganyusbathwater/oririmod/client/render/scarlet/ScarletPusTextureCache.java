package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.platform.NativeImage;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lazily reads each mob's active texture NativeImage(s) to:
 * 1) Build an exact per-pixel AlphaMask (supporting composite multi-layer textures like Lamia scales/hair,
 *    Mermaid fins/hair, Silent Nereid scales, Fairy hair/wings, Rex Aranea clothes/hair).
 * 2) Synthesize and cache a DynamicTexture containing yellow pus staining strictly over opaque texels
 *    (zero alpha-leak onto transparent regions such as Warden tendrils or Bee wings).
 * Cleared cleanly on client resource pack reloads (F3+T).
 */
public final class ScarletPusTextureCache {

    public static final ResourceLocation PUS_BLOB_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/scarlet_pus_blob.png");

    private static final int ALPHA_THRESHOLD = 128;

    private static final Map<List<ResourceLocation>, Entry> CACHE = new ConcurrentHashMap<>();
    private static final AtomicInteger DYNAMIC_ID = new AtomicInteger(0);

    @Nullable
    private static int[] pusPaletteAbgr = null;
    private static int pusPaletteWidth = 16;
    private static int pusPaletteHeight = 16;

    private ScarletPusTextureCache() {
    }

    public record AlphaMask(int width, int height, boolean[] opaque) {
        public boolean isOpaqueUV(float u, float v) {
            if (width <= 0 || height <= 0 || opaque.length == 0) {
                return true;
            }
            float wu = u - (float) Math.floor(u);
            float wv = v - (float) Math.floor(v);
            int px = Math.min(width - 1, Math.max(0, (int) (wu * width)));
            int py = Math.min(height - 1, Math.max(0, (int) (wv * height)));
            return opaque[py * width + px];
        }
    }

    public record Entry(@Nullable ResourceLocation pusMaskTexture, @Nullable DynamicTexture dynamicTexture, @Nullable AlphaMask alphaMask) {
    }

    public static Entry getOrCreate(ResourceLocation baseTexture) {
        return getOrCreateComposite(Collections.singletonList(baseTexture));
    }

    public static Entry getOrCreateComposite(List<ResourceLocation> textures) {
        if (textures == null || textures.isEmpty()) {
            return new Entry(null, null, null);
        }
        List<ResourceLocation> key = List.copyOf(textures);
        return CACHE.computeIfAbsent(key, ScarletPusTextureCache::buildCompositeEntry);
    }

    public static void clear() {
        List<Entry> entries = new ArrayList<>(CACHE.values());
        CACHE.clear();
        pusPaletteAbgr = null;

        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getTextureManager() != null) {
            for (Entry entry : entries) {
                if (entry.pusMaskTexture() != null) {
                    mc.getTextureManager().release(entry.pusMaskTexture());
                }
                if (entry.dynamicTexture() != null) {
                    entry.dynamicTexture().close();
                }
            }
        }
        ScarletPusBlobGeometry.clearCache();
        ScarletGeoTextureResolver.clearCache();
    }

    private static void ensurePusPaletteLoaded() {
        if (pusPaletteAbgr != null) {
            return;
        }
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(PUS_BLOB_TEXTURE);
            if (res.isPresent()) {
                try (InputStream is = res.get().open(); NativeImage img = NativeImage.read(is)) {
                    int w = img.getWidth();
                    int h = img.getHeight();
                    int[] arr = new int[w * h];
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            arr[y * w + x] = img.getPixelRGBA(x, y);
                        }
                    }
                    pusPaletteWidth = w;
                    pusPaletteHeight = h;
                    pusPaletteAbgr = arr;
                    return;
                }
            }
        } catch (Exception e) {
            OririMod.LOGGER.warn("[ScarletInfection] Failed to load pus palette texture {}, using fallback colors.", PUS_BLOB_TEXTURE, e);
        }

        pusPaletteWidth = 4;
        pusPaletteHeight = 4;
        pusPaletteAbgr = new int[] {
                0xFF42E6F5, 0xFF3AD9EE, 0xFF5CECF8, 0xFF33C4DF,
                0xFF3BD4EC, 0xFF68F0FA, 0xFF31BDDA, 0xFF4BE2F4,
                0xFF2EAED0, 0xFF44DDF0, 0xFF5EEBF7, 0xFF38C9E5,
                0xFF3DCFE8, 0xFF2FA8C8, 0xFF4EE4F5, 0xFF36C2DC
        };
    }

    private static Entry buildCompositeEntry(List<ResourceLocation> textures) {
        ensurePusPaletteLoaded();
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getResourceManager() == null) {
            return new Entry(null, null, null);
        }

        List<NativeImage> loaded = new ArrayList<>(textures.size());
        try {
            int maxW = 0;
            int maxH = 0;
            for (ResourceLocation loc : textures) {
                if (loc == null) continue;
                Optional<Resource> resOpt = mc.getResourceManager().getResource(loc);
                if (resOpt.isEmpty()) continue;
                try (InputStream stream = resOpt.get().open()) {
                    NativeImage img = NativeImage.read(stream);
                    loaded.add(img);
                    if (img.getWidth() > maxW) maxW = img.getWidth();
                    if (img.getHeight() > maxH) maxH = img.getHeight();
                } catch (Exception ignored) {
                }
            }

            if (loaded.isEmpty() || maxW <= 0 || maxH <= 0) {
                return new Entry(null, null, null);
            }

            boolean[] opaque = new boolean[maxW * maxH];
            NativeImage maskImg = new NativeImage(NativeImage.Format.RGBA, maxW, maxH, true);
            int seed = textures.get(0).toString().hashCode();

            for (int y = 0; y < maxH; y++) {
                for (int x = 0; x < maxW; x++) {
                    boolean isOpaque = false;
                    for (int i = 0, len = loaded.size(); i < len; i++) {
                        NativeImage src = loaded.get(i);
                        int sx = (src.getWidth() == maxW) ? x : (x * src.getWidth()) / maxW;
                        int sy = (src.getHeight() == maxH) ? y : (y * src.getHeight()) / maxH;
                        int alpha = (src.getPixelRGBA(sx, sy) >>> 24) & 0xFF;
                        if (alpha >= ALPHA_THRESHOLD) {
                            isOpaque = true;
                            break;
                        }
                    }

                    opaque[y * maxW + x] = isOpaque;
                    if (!isOpaque) {
                        // STRICT INVARIANT: never dye transparent texels (e.g. Warden tendrils, Bee wings)
                        maskImg.setPixelRGBA(x, y, 0x00000000);
                        continue;
                    }

                    // Multi-scale smooth organic pus-patch field in texel space
                    float coarse = valueNoise2D(x * 0.24F, y * 0.24F, seed);
                    float fine = valueNoise2D(x * 0.62F, y * 0.62F, seed ^ 0x9E3779B9);
                    float combined = coarse * 0.72F + fine * 0.28F;

                    if (combined > 0.64F) {
                        int palColor = samplePalette(x, y);
                        float edgeFactor = combined < 0.71F ? 0.78F : 0.94F;
                        int stained = tintAndSetAlpha(palColor, edgeFactor, 255);
                        maskImg.setPixelRGBA(x, y, stained);
                    } else {
                        maskImg.setPixelRGBA(x, y, 0x00000000);
                    }
                }
            }

            DynamicTexture dynTex = new DynamicTexture(maskImg);
            ResourceLocation maskId = ResourceLocation.fromNamespaceAndPath(
                    OririMod.MOD_ID,
                    "scarlet_pus_mask/" + DYNAMIC_ID.incrementAndGet()
            );
            mc.getTextureManager().register(maskId, dynTex);

            return new Entry(maskId, dynTex, new AlphaMask(maxW, maxH, opaque));
        } catch (Exception e) {
            OririMod.LOGGER.debug("[ScarletInfection] Could not synthesize composite pus mask for {}: {}", textures, e.getMessage());
            return new Entry(null, null, null);
        } finally {
            for (NativeImage img : loaded) {
                img.close();
            }
        }
    }

    private static int samplePalette(int x, int y) {
        if (pusPaletteAbgr == null || pusPaletteAbgr.length == 0) {
            return 0xFF42E6F5;
        }
        int px = Math.floorMod(x, pusPaletteWidth);
        int py = Math.floorMod(y, pusPaletteHeight);
        return pusPaletteAbgr[py * pusPaletteWidth + px];
    }

    private static int tintAndSetAlpha(int abgr, float brightness, int alpha) {
        int r = Math.min(255, Math.max(0, (int) ((abgr & 0xFF) * brightness)));
        int g = Math.min(255, Math.max(0, (int) (((abgr >>> 8) & 0xFF) * brightness)));
        int b = Math.min(255, Math.max(0, (int) (((abgr >>> 16) & 0xFF) * brightness)));
        return ((alpha & 0xFF) << 24) | (b << 16) | (g << 8) | r;
    }

    private static float valueNoise2D(float x, float y, int seed) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        float fx = x - ix;
        float fy = y - iy;
        float ux = fx * fx * (3.0F - 2.0F * fx);
        float uy = fy * fy * (3.0F - 2.0F * fy);

        float n00 = hash01(ix, iy, seed);
        float n10 = hash01(ix + 1, iy, seed);
        float n01 = hash01(ix, iy + 1, seed);
        float n11 = hash01(ix + 1, iy + 1, seed);

        float nx0 = n00 + (n10 - n00) * ux;
        float nx1 = n01 + (n11 - n01) * ux;
        return nx0 + (nx1 - nx0) * uy;
    }

    private static float hash01(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7FFFFFFF) / (float) 0x7FFFFFFF;
    }
}
