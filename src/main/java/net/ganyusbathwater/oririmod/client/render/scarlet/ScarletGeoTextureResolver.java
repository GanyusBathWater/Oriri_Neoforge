package net.ganyusbathwater.oririmod.client.render.scarlet;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Discovers secondary entity layer textures (e.g. Lamia scales/hair, Mermaid fins/hair,
 * Silent Nereid scales/hair, Fairy wings/hair, Rex Aranea clothes/hair) once per GeoRenderer class
 * so composite AlphaMasks and 2D pus stains cover the entire multi-layer model.
 */
public final class ScarletGeoTextureResolver {

    private static final Map<Class<?>, List<ResourceLocation>> EXTRA_TEXTURES_BY_RENDERER = new ConcurrentHashMap<>();

    private ScarletGeoTextureResolver() {
    }

    public static void clearCache() {
        EXTRA_TEXTURES_BY_RENDERER.clear();
    }

    public static <T extends GeoAnimatable> List<ResourceLocation> resolveEntityTextures(
            GeoRenderer<T> renderer,
            ResourceLocation baseTexture
    ) {
        List<ResourceLocation> extras = EXTRA_TEXTURES_BY_RENDERER.computeIfAbsent(
                renderer.getClass(),
                cls -> discoverExtraTextures(renderer)
        );

        if (extras.isEmpty()) {
            return List.of(baseTexture);
        }

        Set<ResourceLocation> merged = new LinkedHashSet<>();
        merged.add(baseTexture);
        merged.addAll(extras);
        return List.copyOf(merged);
    }

    private static <T extends GeoAnimatable> List<ResourceLocation> discoverExtraTextures(GeoRenderer<T> renderer) {
        Set<ResourceLocation> found = new LinkedHashSet<>();

        // 1. Scan renderer class fields (covers static constants like LamiaRenderer.SCALES_TEXTURE / HAIR_TEXTURE)
        scanObjectFields(renderer, GeoEntityRenderer.class, found);

        // 2. Scan each GeoRenderLayer attached to this renderer (covers MermaidTintLayer, FairyTintLayer, RexAraneaTintLayer, etc.)
        for (GeoRenderLayer<T> layer : renderer.getRenderLayers()) {
            if (layer == null || layer instanceof ScarletGeoInfectionLayer<?>) {
                continue;
            }
            scanObjectFields(layer, GeoRenderLayer.class, found);
        }

        return found.isEmpty() ? List.of() : new ArrayList<>(found);
    }

    private static void scanObjectFields(Object target, Class<?> stopAt, Set<ResourceLocation> out) {
        Class<?> cls = target.getClass();
        while (cls != null && cls != stopAt && cls != Object.class) {
            for (Field f : cls.getDeclaredFields()) {
                if (f.getType() != ResourceLocation.class) {
                    continue;
                }
                try {
                    f.setAccessible(true);
                    Object val = Modifier.isStatic(f.getModifiers()) ? f.get(null) : f.get(target);
                    if (val instanceof ResourceLocation rl && isValidEntityLayerTexture(rl)) {
                        out.add(rl);
                    }
                } catch (Exception ignored) {
                }
            }
            cls = cls.getSuperclass();
        }
    }

    private static boolean isValidEntityLayerTexture(ResourceLocation rl) {
        String path = rl.getPath();
        if (!path.startsWith("textures/entity/") || !path.endsWith(".png")) {
            return false;
        }
        // Skip eye-only / beam / pus textures so eyes don't get covered by 3D blobs
        return !path.contains("scarlet_pus")
                && !path.contains("_eye")
                && !path.contains("eyes")
                && !path.contains("beam");
    }
}
