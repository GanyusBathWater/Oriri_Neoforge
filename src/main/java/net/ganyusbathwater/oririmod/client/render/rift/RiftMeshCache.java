package net.ganyusbathwater.oririmod.client.render.rift;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Bounded LRU cache for procedural rift geometry keyed by {@code (seed, styleId, lod)}.
 * Prevents per-frame trigonometric/noise mesh regeneration and eliminates render-loop GC pressure.
 */
public final class RiftMeshCache {

    private static final int MAX_ENTRIES = 128;

    private static final Map<Long, Object> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Object> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    private RiftMeshCache() {
    }

    private static long makeKey(int seed, int styleId, int lod) {
        long high = ((long) (styleId & 0xFF) << 40) | ((long) (lod & 0xFF) << 32);
        return high | (seed & 0xFFFFFFFFL);
    }

    @SuppressWarnings("unchecked")
    public static <T> T getOrBuild(int seed, int styleId, int lod, Supplier<T> builder) {
        long key = makeKey(seed, styleId, lod);
        Object existing = CACHE.get(key);
        if (existing != null) {
            return (T) existing;
        }
        T built = builder.get();
        CACHE.put(key, built);
        return built;
    }

    public static void clear() {
        CACHE.clear();
    }
}
