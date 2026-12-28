package net.ganyusbathwater.oririmod.client.render;

import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side state for active 3D self-building elemental magic circles, live weapon charging
 * circles, and boss camera shake. Zero server entities required.
 */
public final class BossMagicCircleClientState {

    public static final class ActiveCircle {
        public final Vec3 center;
        public final Vec3 normal;
        public final ElementalMagicCircleType element;
        public final ElementalMagicCircleType.Mode mode;
        public final float radius;
        public final long startTick;
        public final int durationTicks;
        public final int buildTicks;

        public ActiveCircle(Vec3 center, Vec3 normal, ElementalMagicCircleType element,
                            ElementalMagicCircleType.Mode mode, float radius,
                            long startTick, int durationTicks, int buildTicks) {
            this.center = center;
            this.normal = normal.lengthSqr() > 1e-6 ? normal.normalize() : new Vec3(0, 1, 0);
            this.element = element;
            this.mode = mode;
            this.radius = Math.max(0.4f, radius);
            this.startTick = startTick;
            this.durationTicks = Math.max(8, durationTicks);
            this.buildTicks = Math.max(4, Math.min(buildTicks, durationTicks / 2));
        }
    }

    /** Live-updated circle attached to an entity charging a magic weapon (auto-expires if not refreshed). */
    public static final class ChargingCircle {
        public Vec3 center;
        public Vec3 normal;
        public ElementalMagicCircleType element;
        public ElementalMagicCircleType.Mode mode;
        public float radius;
        public final long startTick;
        public long lastRefreshTick;
        public int usedTicks;
        public int requiredChargeTicks;

        public ChargingCircle(Vec3 center, Vec3 normal, ElementalMagicCircleType element,
                              ElementalMagicCircleType.Mode mode, float radius, long gameTime,
                              int usedTicks, int requiredChargeTicks) {
            this.center = center;
            this.normal = normal.lengthSqr() > 1e-6 ? normal.normalize() : new Vec3(0, 1, 0);
            this.element = element;
            this.mode = mode;
            this.radius = Math.max(0.35f, radius);
            this.startTick = gameTime;
            this.lastRefreshTick = gameTime;
            this.usedTicks = Math.max(0, usedTicks);
            this.requiredChargeTicks = Math.max(0, requiredChargeTicks);
        }
    }

    private static final int MAX_ACTIVE_CIRCLES = 220;
    private static final List<ActiveCircle> ACTIVE = new ArrayList<>();
    private static final List<ActiveCircle> DEBUG_PREVIEW = new ArrayList<>();
    private static final Map<String, ChargingCircle> CHARGING = new ConcurrentHashMap<>();
    private static boolean debugPreviewEnabled = false;

    // Subtle distance-attenuated boss camera shake state
    private static long shakeStartMs = 0L;
    private static long shakeEndMs   = 0L;
    private static float shakeStrength = 0.0f;

    private BossMagicCircleClientState() {}

    public static void addCircle(Vec3 center, Vec3 normal, ElementalMagicCircleType element,
                                 ElementalMagicCircleType.Mode mode, float radius,
                                 int durationTicks, int buildTicks) {
        addCircle(center, normal, element, mode, radius, durationTicks, buildTicks, 0);
    }

    public static void addCircle(Vec3 center, Vec3 normal, ElementalMagicCircleType element,
                                 ElementalMagicCircleType.Mode mode, float radius,
                                 int durationTicks, int buildTicks, int delayTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        long startTick = mc.level.getGameTime() + Math.max(0, delayTicks);
        synchronized (ACTIVE) {
            while (ACTIVE.size() >= MAX_ACTIVE_CIRCLES) {
                ACTIVE.remove(0);
            }
            ACTIVE.add(new ActiveCircle(center, normal, element, mode, radius,
                    startTick, durationTicks, buildTicks));
        }
    }

    public static List<ActiveCircle> getActiveCircles() {
        synchronized (ACTIVE) {
            return new ArrayList<>(ACTIVE);
        }
    }

    /** Refreshes (or starts) a live charging magic circle keyed by {@code key} (e.g. {@code entityId + ":hand"}). */
    public static void updateChargingCircle(String key, Vec3 center, Vec3 normal,
                                            ElementalMagicCircleType element,
                                            ElementalMagicCircleType.Mode mode, float radius) {
        updateChargingCircle(key, center, normal, element, mode, radius, 0, 0);
    }

    /** Refreshes (or starts) a live charging magic circle with explicit charge progress tracking. */
    public static void updateChargingCircle(String key, Vec3 center, Vec3 normal,
                                            ElementalMagicCircleType element,
                                            ElementalMagicCircleType.Mode mode, float radius,
                                            int usedTicks, int requiredChargeTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        CHARGING.compute(key, (k, existing) -> {
            if (existing == null || existing.element != element || existing.mode != mode || (now - existing.lastRefreshTick) > 4) {
                return new ChargingCircle(center, normal, element, mode, radius, now, usedTicks, requiredChargeTicks);
            }
            existing.center = center;
            existing.normal = normal.lengthSqr() > 1e-6 ? normal.normalize() : new Vec3(0, 1, 0);
            existing.radius = Math.max(0.35f, radius);
            existing.lastRefreshTick = now;
            existing.usedTicks = Math.max(0, usedTicks);
            existing.requiredChargeTicks = Math.max(0, requiredChargeTicks);
            return existing;
        });
    }

    public static void stopChargingCirclesFor(int entityId) {
        String prefix = entityId + ":";
        CHARGING.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public static java.util.Collection<ChargingCircle> getChargingCircles() {
        return CHARGING.values();
    }

    public static void cleanExpired(long currentGameTime) {
        synchronized (ACTIVE) {
            ACTIVE.removeIf(c -> currentGameTime - c.startTick >= c.durationTicks);
        }
        if (!CHARGING.isEmpty()) {
            CHARGING.entrySet().removeIf(e -> (currentGameTime - e.getValue().lastRefreshTick) > 3);
        }
    }

    public static void clearAll() {
        synchronized (ACTIVE) {
            ACTIVE.clear();
        }
        DEBUG_PREVIEW.clear();
        debugPreviewEnabled = false;
        CHARGING.clear();
        shakeEndMs = 0L;
        shakeStrength = 0.0f;
    }

    public static boolean isDebugPreviewEnabled() {
        return debugPreviewEnabled;
    }

    public static List<ActiveCircle> getDebugPreviewCircles() {
        return DEBUG_PREVIEW;
    }

    public static boolean toggleDebugPreview(Vec3 origin) {
        setDebugPreview(!debugPreviewEnabled, origin);
        return debugPreviewEnabled;
    }

    public static void setDebugPreview(boolean enabled, Vec3 origin) {
        debugPreviewEnabled = enabled;
        DEBUG_PREVIEW.clear();
        if (debugPreviewEnabled && origin != null) {
            Minecraft mc = Minecraft.getInstance();
            long startTick = (mc.level != null) ? mc.level.getGameTime() : 0L;
            var elements = ElementalMagicCircleType.values();
            for (int i = 0; i < elements.length; i++) {
                double angle = (Math.PI * 2.0 * i) / elements.length;
                Vec3 offset = new Vec3(Math.cos(angle) * 5.2, 0.0, Math.sin(angle) * 5.2);
                Vec3 inward = offset.scale(-1.0).normalize();
                DEBUG_PREVIEW.add(new ActiveCircle(
                        origin.add(offset).add(0, 2.0, 0), inward, elements[i],
                        ElementalMagicCircleType.Mode.PORTAL_GATE, 1.65f, startTick, 1_000_000, 24));
                DEBUG_PREVIEW.add(new ActiveCircle(
                        origin.add(offset).add(0, 0.12, 0), new Vec3(0, 1, 0), elements[i],
                        ElementalMagicCircleType.Mode.GROUND_SEAL, 1.65f, startTick, 1_000_000, 24));
            }
        }
    }

    // ── Camera Shake ──────────────────────────────────────────────────────────

    public static void triggerCameraShake(float strengthDegrees, long durationMs) {
        long now = System.currentTimeMillis();
        long newEnd = now + Math.max(60L, durationMs);
        if (strengthDegrees >= shakeStrength || now >= shakeEndMs) {
            shakeStrength = Math.min(4.5f, Math.max(0.0f, strengthDegrees));
            shakeStartMs = now;
            shakeEndMs = newEnd;
        } else {
            shakeEndMs = Math.max(shakeEndMs, newEnd);
        }
    }

    public static float getCurrentShakeAmplitude() {
        long now = System.currentTimeMillis();
        if (now >= shakeEndMs || shakeStrength <= 0.001f) return 0.0f;
        float progress = (float) (now - shakeStartMs) / Math.max(1.0f, (float) (shakeEndMs - shakeStartMs));
        float decay = Math.max(0.0f, 1.0f - progress);
        return shakeStrength * decay * decay;
    }
}
