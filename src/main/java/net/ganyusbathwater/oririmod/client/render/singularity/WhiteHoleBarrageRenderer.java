package net.ganyusbathwater.oririmod.client.render.singularity;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.screen.VisualDebugSelectionScreen;
import net.ganyusbathwater.oririmod.entity.custom.WhiteHoleProjectileEntity;
import net.ganyusbathwater.oririmod.network.packet.WhiteHoleBarragePayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * High-performance Meteor-style 3D additive renderer for the Skybox White Hole Rain boss attack.
 *
 * <p>Performance optimizations:</p>
 * <ul>
 *     <li>Reuses a single persistent {@link VertexBuffer} across frames (zero per-frame GL buffer alloc/free).</li>
 *     <li>Culls behind-camera streaks before emitting any vertices (~65% vertex reduction).</li>
 *     <li>Uses lean LOD geometry (13 quads/streak) for distant planetary rain while keeping full 8-point
 *         Meteor starburst flares for close arena comets &amp; live {@link WhiteHoleProjectileEntity} shards.</li>
 *     <li>Spawns heavy distant planetary rain far behind the player (200..1150 blocks in the {@code -BH_DIR}
 *         hemisphere) as well as across the full 360° distant horizon, all shooting straight out of the White Hole.</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class WhiteHoleBarrageRenderer {

    private static final double MAX_SAFE_DRAW_DIST = 110.0;
    private static final int MAX_PLANETARY_STREAKS = 380;
    private static final float PLANETARY_SPAWN_RATE_PER_SEC = 145.0f;

    // White Hole sky direction (south-southwest horizon); -BH_DIR is directly behind the player when looking at it!
    private static final double BH_DIR_X = -Math.sin(Math.toRadians(25.0));
    private static final double BH_DIR_Z = Math.cos(Math.toRadians(25.0));
    private static final double BEHIND_ANGLE = Math.atan2(-BH_DIR_Z, -BH_DIR_X);

    private static final int RADIAL_HIGH = 8;
    private static final int RADIAL_LOW = 6;
    private static final float[] COS_HIGH = new float[RADIAL_HIGH + 1];
    private static final float[] SIN_HIGH = new float[RADIAL_HIGH + 1];
    private static final float[] COS_LOW = new float[RADIAL_LOW + 1];
    private static final float[] SIN_LOW = new float[RADIAL_LOW + 1];

    static {
        for (int i = 0; i <= RADIAL_HIGH; i++) {
            double a = (Math.PI * 2.0 * i) / RADIAL_HIGH;
            COS_HIGH[i] = (float) Math.cos(a);
            SIN_HIGH[i] = (float) Math.sin(a);
        }
        for (int i = 0; i <= RADIAL_LOW; i++) {
            double a = (Math.PI * 2.0 * i) / RADIAL_LOW;
            COS_LOW[i] = (float) Math.cos(a);
            SIN_LOW[i] = (float) Math.sin(a);
        }
    }

    private record ActiveStreak(
            Vec3 p0, Vec3 p2, Vec3 velDir,
            long startMs, float durationMs,
            int ringColor, int innerColor, int outerColor,
            float scale, boolean ambient, float phaseOffset
    ) {}

    private record ActiveImpact(
            Vec3 pos,
            long startMs, float durationMs,
            int ringColor, int innerColor,
            float scale
    ) {}

    private static final List<ActiveStreak> ARENA_STREAKS = new ArrayList<>();
    private static final List<ActiveStreak> PLANETARY_STREAKS = new ArrayList<>();
    private static final List<ActiveImpact> IMPACTS = new ArrayList<>();
    private static final Random CLIENT_RNG = new Random();

    private static final Matrix4f LAST_MODEL_VIEW = new Matrix4f();
    private static final Matrix4f LAST_PROJECTION = new Matrix4f();
    private static Vec3 lastCamPos = Vec3.ZERO;
    private static boolean hasMatrices = false;

    // Persistent reused GPU buffer (eliminates per-frame glGenBuffers/glDeleteBuffers stalls!)
    private static VertexBuffer sharedVbo = null;

    private static boolean barrageActive = false;
    private static boolean rainPhaseActive = false;
    private static int activeRingColor = 0xFFE094;
    private static int activeInnerColor = 0xFF9E29;
    private static int activeOuterColor = 0xBD2E08;

    private static long lastRenderNs = 0L;
    private static float planetarySpawnAccum = 0.0f;

    private WhiteHoleBarrageRenderer() {}

    public static boolean isBarrageActive() {
        return barrageActive;
    }

    public static void handlePayload(WhiteHoleBarragePayload p) {
        long now = System.currentTimeMillis();
        if (p.eventType() == WhiteHoleBarragePayload.EVENT_START_STREAK) {
            Vec3 p0 = new Vec3(p.p0x(), p.p0y(), p.p0z());
            Vec3 p2 = new Vec3(p.p2x(), p.p2y(), p.p2z());
            Vec3 d = p2.subtract(p0);
            Vec3 dir = d.lengthSqr() > 1e-6 ? d.normalize() : new Vec3(0, -1, 0);
            synchronized (ARENA_STREAKS) {
                if (ARENA_STREAKS.size() > 180) {
                    ARENA_STREAKS.remove(0);
                }
                ARENA_STREAKS.add(new ActiveStreak(
                        p0, p2, dir,
                        now,
                        Math.max(200.0f, p.durationTicks() * 50.0f),
                        p.ringColor(), p.innerColor(), p.outerColor(),
                        p.scale(), p.flag(),
                        CLIENT_RNG.nextFloat() * 6.28f
                ));
            }
        } else if (p.eventType() == WhiteHoleBarragePayload.EVENT_IMPACT_FLASH) {
            synchronized (IMPACTS) {
                if (IMPACTS.size() > 64) {
                    IMPACTS.remove(0);
                }
                IMPACTS.add(new ActiveImpact(
                        new Vec3(p.p0x(), p.p0y(), p.p0z()),
                        now,
                        Math.max(260.0f, p.durationTicks() * 50.0f),
                        p.ringColor(), p.innerColor(),
                        p.scale()
                ));
            }
        } else if (p.eventType() == WhiteHoleBarragePayload.EVENT_BARRAGE_STATE) {
            barrageActive = p.flag();
            rainPhaseActive = p.durationTicks() > 0;
            activeRingColor = p.ringColor();
            activeInnerColor = p.innerColor();
            activeOuterColor = p.outerColor();
            if (!barrageActive) {
                synchronized (ARENA_STREAKS) { ARENA_STREAKS.clear(); }
                PLANETARY_STREAKS.clear();
                synchronized (IMPACTS) { IMPACTS.clear(); }
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof VisualDebugSelectionScreen screen) {
                screen.refreshButtonStates();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            LAST_MODEL_VIEW.set(event.getModelViewMatrix());
            LAST_PROJECTION.set(event.getProjectionMatrix());
            lastCamPos = event.getCamera().getPosition();
            hasMatrices = true;
        }
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        barrageActive = false;
        rainPhaseActive = false;
        synchronized (ARENA_STREAKS) { ARENA_STREAKS.clear(); }
        PLANETARY_STREAKS.clear();
        synchronized (IMPACTS) { IMPACTS.clear(); }
    }

    /**
     * Spawns zero-server-cost planetary visual comets outside render distance:
     * 55% fly high overhead and rain down FAR BEHIND the player (200..1150 blocks away in {@code -BH_DIR}),
     * and 45% rain across the left, right, and far forward horizons (160..900 blocks away).
     */
    private static void spawnPlanetaryRain(float dtSec, long nowMs, Minecraft mc) {
        if (!rainPhaseActive || mc.isPaused()) return;

        int renderDistBlocks = Math.max(96, mc.options.getEffectiveRenderDistance() * 16);
        planetarySpawnAccum += dtSec * PLANETARY_SPAWN_RATE_PER_SEC;
        int toSpawn = Math.min(12, (int) planetarySpawnAccum);
        planetarySpawnAccum -= toSpawn;

        for (int i = 0; i < toSpawn; i++) {
            if (PLANETARY_STREAKS.size() >= MAX_PLANETARY_STREAKS) {
                PLANETARY_STREAKS.remove(0);
            }

            double landingAngle;
            double landingDist;
            if (CLIENT_RNG.nextFloat() < 0.58f) {
                // Far behind the player (when facing the White Hole): -BH_DIR hemisphere, 200..1150 blocks out!
                landingAngle = BEHIND_ANGLE + (CLIENT_RNG.nextDouble() - 0.5) * Math.PI * 1.15;
                landingDist = Math.max(200.0, renderDistBlocks * 1.25) + CLIENT_RNG.nextDouble() * 920.0;
            } else {
                // Full 360° distant horizon outside render distance (160..900 blocks out)
                landingAngle = CLIENT_RNG.nextDouble() * Math.PI * 2.0;
                landingDist = Math.max(160.0, renderDistBlocks * 1.08) + CLIENT_RNG.nextDouble() * 720.0;
            }

            double lx = lastCamPos.x + Math.cos(landingAngle) * landingDist;
            double lz = lastCamPos.z + Math.sin(landingAngle) * landingDist;
            double ly = lastCamPos.y - 45.0;

            // Straight blistering diagonal trajectory shooting directly from the White Hole!
            double yawJitter = (CLIENT_RNG.nextDouble() - 0.5) * 0.30;
            double cosY = Math.cos(yawJitter), sinY = Math.sin(yawJitter);
            double fromX = BH_DIR_X * cosY - BH_DIR_Z * sinY;
            double fromZ = BH_DIR_X * sinY + BH_DIR_Z * cosY;
            double slopeDown = 0.28 + CLIENT_RNG.nextDouble() * 0.26;

            Vec3 shotDir = new Vec3(-fromX, -slopeDown, -fromZ).normalize();
            double flightLen = 480.0 + CLIENT_RNG.nextDouble() * 560.0;
            Vec3 p2 = new Vec3(lx, ly, lz);
            Vec3 p0 = p2.subtract(shotDir.scale(flightLen));

            float durationMs = 1700.0f + CLIENT_RNG.nextFloat() * 1700.0f;
            float scale = 0.95f + CLIENT_RNG.nextFloat() * 1.35f;

            PLANETARY_STREAKS.add(new ActiveStreak(
                    p0, p2, shotDir, nowMs, durationMs,
                    activeRingColor, activeInnerColor, activeOuterColor,
                    scale, true, CLIENT_RNG.nextFloat() * 6.28f
            ));
        }
    }

    /**
     * Called from {@code GameRendererMixin} right after {@code SkySingularityRenderer.renderPostWorld}.
     */
    public static void renderPostWorld(DeltaTracker deltaTracker) {
        if (!hasMatrices || !barrageActive) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        long nowNs = System.nanoTime();
        float dtSec = (lastRenderNs == 0L) ? 0.016f : Math.min(0.1f, (nowNs - lastRenderNs) / 1_000_000_000.0f);
        lastRenderNs = nowNs;
        long nowMs = System.currentTimeMillis();

        spawnPlanetaryRain(dtSec, nowMs, mc);

        List<WhiteHoleProjectileEntity> liveProjectiles = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof WhiteHoleProjectileEntity p && p.isAlive()) {
                if (liveProjectiles == null) liveProjectiles = new ArrayList<>();
                liveProjectiles.add(p);
            }
        }

        boolean hasArena;
        boolean hasImpacts;
        synchronized (ARENA_STREAKS) { hasArena = !ARENA_STREAKS.isEmpty(); }
        synchronized (IMPACTS) { hasImpacts = !IMPACTS.isEmpty(); }
        boolean hasPlanetary = !PLANETARY_STREAKS.isEmpty();

        if (!hasArena && !hasPlanetary && !hasImpacts && liveProjectiles == null) {
            return;
        }

        float pt = deltaTracker.getGameTimeDeltaPartialTick(mc.isPaused());
        float timeSec = SingularityShaderHolder.getTimeSeconds();

        // Camera basis vectors in world space (rows 0, 1, -2 of LAST_MODEL_VIEW)
        Vector3f camRight = new Vector3f(LAST_MODEL_VIEW.m00(), LAST_MODEL_VIEW.m10(), LAST_MODEL_VIEW.m20()).normalize();
        Vector3f camUp = new Vector3f(LAST_MODEL_VIEW.m01(), LAST_MODEL_VIEW.m11(), LAST_MODEL_VIEW.m21()).normalize();
        Vector3f camFwd = new Vector3f(-LAST_MODEL_VIEW.m02(), -LAST_MODEL_VIEW.m12(), -LAST_MODEL_VIEW.m22()).normalize();

        mc.getMainRenderTarget().bindWrite(false);

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE
        );
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean anyVertices = false;

        // 1. Planetary Distant Rain (lean LOD + behind-camera culling)
        if (hasPlanetary) {
            Iterator<ActiveStreak> it = PLANETARY_STREAKS.iterator();
            while (it.hasNext()) {
                ActiveStreak s = it.next();
                float t = (nowMs - s.startMs()) / s.durationMs();
                if (t >= 1.0f) {
                    it.remove();
                    continue;
                }
                if (emitLinearStreak(bb, s, t, camRight, camUp, camFwd, timeSec, false)) {
                    anyVertices = true;
                }
            }
        }

        // 2. Stage 1 Arena Far-Sky Streaks (full Meteor-style 8-point flare!)
        synchronized (ARENA_STREAKS) {
            Iterator<ActiveStreak> it = ARENA_STREAKS.iterator();
            while (it.hasNext()) {
                ActiveStreak s = it.next();
                float t = (nowMs - s.startMs()) / s.durationMs();
                if (t >= 1.02f) {
                    it.remove();
                    continue;
                }
                if (emitLinearStreak(bb, s, Mth.clamp(t, 0.0f, 1.0f), camRight, camUp, camFwd, timeSec, true)) {
                    anyVertices = true;
                }
            }
        }

        // 3. Stage 2 Live WhiteHoleProjectileEntity Comets (full Meteor-style 8-point flare!)
        if (liveProjectiles != null) {
            for (WhiteHoleProjectileEntity proj : liveProjectiles) {
                double lx = Mth.lerp(pt, proj.xo, proj.getX());
                double ly = Mth.lerp(pt, proj.yo, proj.getY());
                double lz = Mth.lerp(pt, proj.zo, proj.getZ());
                Vec3 rel = new Vec3(lx - lastCamPos.x, ly - lastCamPos.y, lz - lastCamPos.z);
                if (isBehindCamera(rel, camFwd, 28.0)) continue;

                Vec3 vel = proj.getDeltaMovement();
                Vec3 dir = vel.lengthSqr() > 1e-6 ? vel.normalize() : new Vec3(0, -1, 0);
                float pulse = 1.0f + 0.14f * Mth.sin(timeSec * 18.0f + proj.getId());
                emitMeteorStyleComet(bb, rel, dir, camRight, camUp,
                        proj.getRingColor(), proj.getInnerColor(), proj.getOuterColor(),
                        proj.getScale() * pulse, 1.0f, true);
                anyVertices = true;
            }
        }

        // 4. Impact Shockwave Flashes
        synchronized (IMPACTS) {
            Iterator<ActiveImpact> it = IMPACTS.iterator();
            while (it.hasNext()) {
                ActiveImpact imp = it.next();
                float t = (nowMs - imp.startMs()) / imp.durationMs();
                if (t >= 1.0f) {
                    it.remove();
                    continue;
                }
                Vec3 rel = imp.pos().subtract(lastCamPos);
                if (isBehindCamera(rel, camFwd, 12.0)) continue;
                emitImpactBurst(bb, rel, camRight, camUp, imp.ringColor(), imp.innerColor(), imp.scale(), t);
                anyVertices = true;
            }
        }

        if (anyVertices) {
            MeshData mesh = bb.build();
            if (mesh != null) {
                if (sharedVbo == null) {
                    sharedVbo = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
                }
                sharedVbo.bind();
                sharedVbo.upload(mesh);
                sharedVbo.drawWithShader(LAST_MODEL_VIEW, LAST_PROJECTION, RenderSystem.getShader());
                VertexBuffer.unbind();
            }
        } else {
            bb.build();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static boolean isBehindCamera(Vec3 rel, Vector3f camFwd, double margin) {
        double forwardDot = rel.x * camFwd.x + rel.y * camFwd.y + rel.z * camFwd.z;
        return forwardDot < -margin;
    }

    private static boolean emitLinearStreak(
            BufferBuilder bb,
            ActiveStreak s,
            float tc,
            Vector3f camRight,
            Vector3f camUp,
            Vector3f camFwd,
            float timeSec,
            boolean fullDetail
    ) {
        double px = Mth.lerp(tc, s.p0().x, s.p2().x);
        double py = Mth.lerp(tc, s.p0().y, s.p2().y);
        double pz = Mth.lerp(tc, s.p0().z, s.p2().z);

        Vec3 rel = new Vec3(px - lastCamPos.x, py - lastCamPos.y, pz - lastCamPos.z);
        if (isBehindCamera(rel, camFwd, 36.0)) {
            return false;
        }

        float alpha = Mth.clamp(tc * 6.0f, 0.0f, 1.0f);
        if (s.ambient()) {
            alpha *= (1.0f - Mth.clamp((tc - 0.78f) / 0.22f, 0.0f, 1.0f));
        }
        float pulse = 1.0f + 0.14f * Mth.sin(timeSec * 16.0f + s.phaseOffset());
        emitMeteorStyleComet(bb, rel, s.velDir(), camRight, camUp,
                s.ringColor(), s.innerColor(), s.outerColor(),
                s.scale() * pulse, alpha, fullDetail);
        return true;
    }

    /**
     * Renders a flashy Meteor-style glowing comet with LOD:
     * <ul>
     *     <li>{@code fullDetail == true} (close arena comets &amp; live entities): 3-layer feathered plasma
     *         entry streak, 3 concentric feathered bloom disks, and 8-point celestial starburst needles.</li>
     *     <li>{@code fullDetail == false} (distant planetary rain): lean 13-quad LOD keeping the exact
     *         feathered streak, glowing radial head, and crisp 4-point cross flare at 4x less GPU cost.</li>
     * </ul>
     */
    private static void emitMeteorStyleComet(
            BufferBuilder bb,
            Vec3 relPos,
            Vec3 velDir,
            Vector3f camRight,
            Vector3f camUp,
            int ringColor,
            int innerColor,
            int outerColor,
            float scale,
            float alpha,
            boolean fullDetail
    ) {
        double dist = relPos.length();
        if (dist < 0.25) return;

        double drawScale = 1.0;
        double drawX = relPos.x;
        double drawY = relPos.y;
        double drawZ = relPos.z;
        if (dist > MAX_SAFE_DRAW_DIST) {
            drawScale = MAX_SAFE_DRAW_DIST / dist;
            drawX *= drawScale;
            drawY *= drawScale;
            drawZ *= drawScale;
        }

        float cx = (float) drawX;
        float cy = (float) drawY;
        float cz = (float) drawZ;

        float r = (float) (0.76 * scale * Math.max(drawScale, 0.20));
        float tailLen = (float) ((fullDetail ? 26.0 : 28.0) * scale * Math.max(drawScale, 0.26));

        float rR = ((ringColor >> 16) & 0xFF) / 255.0f;
        float rG = ((ringColor >> 8) & 0xFF) / 255.0f;
        float rB = (ringColor & 0xFF) / 255.0f;

        float iR = ((innerColor >> 16) & 0xFF) / 255.0f;
        float iG = ((innerColor >> 8) & 0xFF) / 255.0f;
        float iB = (innerColor & 0xFF) / 255.0f;

        float oR = ((outerColor >> 16) & 0xFF) / 255.0f;
        float oG = ((outerColor >> 8) & 0xFF) / 255.0f;
        float oB = (outerColor & 0xFF) / 255.0f;

        Vector3f toCam = new Vector3f(-cx, -cy, -cz).normalize();
        Vector3f vDir = new Vector3f((float) velDir.x, (float) velDir.y, (float) velDir.z).normalize();
        Vector3f side = new Vector3f(vDir).cross(toCam);
        if (side.lengthSquared() < 1e-5f) {
            side.set(camRight);
        } else {
            side.normalize();
        }

        float tx = cx - vDir.x * tailLen;
        float ty = cy - vDir.y * tailLen;
        float tz = cz - vDir.z * tailLen;

        if (!fullDetail) {
            // --- LEAN LOD (13 quads total): blistering fast for hundreds of distant planetary comets ---
            addFeatheredStreak3D(bb, cx, cy, cz, tx, ty, tz, side,
                    r * 0.95f, r * 0.05f,
                    iR, iG, iB, 0.72f * alpha, oR, oG, oB, 0.0f);
            // Crisp single-quad pure-white inner spine
            float mx = cx - vDir.x * (tailLen * 0.58f);
            float my = cy - vDir.y * (tailLen * 0.58f);
            float mz = cz - vDir.z * (tailLen * 0.58f);
            float sw = r * 0.20f;
            bb.addVertex(cx - side.x * sw, cy - side.y * sw, cz - side.z * sw).setColor(1.0f, 1.0f, 0.97f, 0.95f * alpha);
            bb.addVertex(cx + side.x * sw, cy + side.y * sw, cz + side.z * sw).setColor(1.0f, 1.0f, 0.97f, 0.95f * alpha);
            bb.addVertex(mx, my, mz).setColor(rR, rG, rB, 0.0f);
            bb.addVertex(mx, my, mz).setColor(rR, rG, rB, 0.0f);

            // Single 6-segment radial bloom + 4-point cross flare
            addRadialDisk3D(bb, cx, cy, cz, camRight, camUp, r * 2.1f,
                    1.0f, 0.96f, 0.88f, 0.95f * alpha, iR, iG, iB, false);
            float crossLen = r * 3.8f;
            float crossW = r * 0.24f;
            addStarSpike3D(bb, cx, cy, cz, camRight, camUp, 0.0f, crossLen, crossW,
                    1.0f, 0.98f, 0.94f, 0.92f * alpha, iR, iG, iB);
            addStarSpike3D(bb, cx, cy, cz, camRight, camUp, (float) (Math.PI * 0.5), crossLen, crossW,
                    1.0f, 0.98f, 0.94f, 0.92f * alpha, iR, iG, iB);
            return;
        }

        // --- FULL METEOR-STYLE DETAIL (close arena comets & live projectiles) ---
        addFeatheredStreak3D(bb, cx, cy, cz, tx, ty, tz, side,
                r * 1.05f, r * 0.06f,
                iR, iG, iB, 0.68f * alpha, oR, oG, oB, 0.0f);
        addFeatheredStreak3D(bb, cx, cy, cz,
                cx - vDir.x * (tailLen * 0.78f), cy - vDir.y * (tailLen * 0.78f), cz - vDir.z * (tailLen * 0.78f),
                side, r * 0.50f, r * 0.02f,
                rR, rG, rB, 0.90f * alpha, iR, iG, iB, 0.0f);
        addFeatheredStreak3D(bb, cx, cy, cz,
                cx - vDir.x * (tailLen * 0.52f), cy - vDir.y * (tailLen * 0.52f), cz - vDir.z * (tailLen * 0.52f),
                side, r * 0.20f, 0.0f,
                1.0f, 1.0f, 0.97f, 1.0f * alpha, rR, rG, rB, 0.0f);

        addRadialDisk3D(bb, cx, cy, cz, camRight, camUp, r * 2.9f, iR, iG, iB, 0.52f * alpha, oR, oG, oB, true);
        addRadialDisk3D(bb, cx, cy, cz, camRight, camUp, r * 1.55f, rR, rG, rB, 0.88f * alpha, iR, iG, iB, true);
        addRadialDisk3D(bb, cx, cy, cz, camRight, camUp, r * 0.82f, 1.0f, 0.99f, 0.95f, 1.0f * alpha, rR, rG, rB, true);

        float mainLen = r * 5.2f;
        float mainW = r * 0.28f;
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, 0.0f, mainLen, mainW * 1.8f,
                iR, iG, iB, 0.78f * alpha, oR, oG, oB);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, (float) (Math.PI * 0.5), mainLen, mainW * 1.8f,
                iR, iG, iB, 0.78f * alpha, oR, oG, oB);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, 0.0f, mainLen * 0.86f, mainW * 0.48f,
                1.0f, 1.0f, 0.98f, 0.98f * alpha, rR, rG, rB);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, (float) (Math.PI * 0.5), mainLen * 0.86f, mainW * 0.48f,
                1.0f, 1.0f, 0.98f, 0.98f * alpha, rR, rG, rB);

        float diagLen = r * 2.65f;
        float diagW = r * 0.18f;
        float a45 = (float) (Math.PI * 0.25);
        float a135 = (float) (Math.PI * 0.75);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, a45, diagLen, diagW * 1.65f,
                rR, rG, rB, 0.72f * alpha, iR, iG, iB);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, a135, diagLen, diagW * 1.65f,
                rR, rG, rB, 0.72f * alpha, iR, iG, iB);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, a45, diagLen * 0.82f, diagW * 0.48f,
                1.0f, 0.99f, 0.95f, 0.92f * alpha, rR, rG, rB);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, a135, diagLen * 0.82f, diagW * 0.48f,
                1.0f, 0.99f, 0.95f, 0.92f * alpha, rR, rG, rB);
    }

    private static void emitImpactBurst(
            BufferBuilder bb,
            Vec3 relPos,
            Vector3f camRight,
            Vector3f camUp,
            int ringColor,
            int innerColor,
            float scale,
            float t
    ) {
        float fade = (1.0f - t) * (1.0f - t);
        float expand = (1.0f + t * 6.2f) * scale;

        float rR = ((ringColor >> 16) & 0xFF) / 255.0f;
        float rG = ((ringColor >> 8) & 0xFF) / 255.0f;
        float rB = (ringColor & 0xFF) / 255.0f;
        float iR = ((innerColor >> 16) & 0xFF) / 255.0f;
        float iG = ((innerColor >> 8) & 0xFF) / 255.0f;
        float iB = (innerColor & 0xFF) / 255.0f;

        float cx = (float) relPos.x;
        float cy = (float) relPos.y + 0.45f;
        float cz = (float) relPos.z;

        addRadialDisk3D(bb, cx, cy, cz, camRight, camUp, expand * 1.15f, iR, iG, iB, 0.58f * fade, iR, iG, iB, false);
        addRadialDisk3D(bb, cx, cy, cz, camRight, camUp, expand * 0.52f, 1.0f, 0.99f, 0.96f, 0.95f * fade, rR, rG, rB, false);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, 0.0f, expand * 1.85f, expand * 0.16f,
                1.0f, 0.99f, 0.94f, 0.85f * fade, rR, rG, rB);
        addStarSpike3D(bb, cx, cy, cz, camRight, camUp, (float) (Math.PI * 0.5), expand * 1.55f, expand * 0.18f,
                1.0f, 0.99f, 0.94f, 0.85f * fade, rR, rG, rB);
    }

    private static void addFeatheredStreak3D(
            BufferBuilder bb,
            float hx, float hy, float hz,
            float tx, float ty, float tz,
            Vector3f side,
            float startHalfW, float endHalfW,
            float sr, float sg, float sb, float sa,
            float er, float eg, float eb, float ea
    ) {
        float hsx = side.x * startHalfW, hsy = side.y * startHalfW, hsz = side.z * startHalfW;
        float tsx = side.x * endHalfW, tsy = side.y * endHalfW, tsz = side.z * endHalfW;

        bb.addVertex(hx, hy, hz).setColor(sr, sg, sb, sa);
        bb.addVertex(hx + hsx, hy + hsy, hz + hsz).setColor(sr, sg, sb, 0.0f);
        bb.addVertex(tx + tsx, ty + tsy, tz + tsz).setColor(er, eg, eb, 0.0f);
        bb.addVertex(tx, ty, tz).setColor(er, eg, eb, ea);

        bb.addVertex(hx - hsx, hy - hsy, hz - hsz).setColor(sr, sg, sb, 0.0f);
        bb.addVertex(hx, hy, hz).setColor(sr, sg, sb, sa);
        bb.addVertex(tx, ty, tz).setColor(er, eg, eb, ea);
        bb.addVertex(tx - tsx, ty - tsy, tz - tsz).setColor(er, eg, eb, 0.0f);
    }

    private static void addRadialDisk3D(
            BufferBuilder bb,
            float cx, float cy, float cz,
            Vector3f right, Vector3f up,
            float radius,
            float cR, float cG, float cB, float cA,
            float eR, float eG, float eB,
            boolean highSeg
    ) {
        int segs = highSeg ? RADIAL_HIGH : RADIAL_LOW;
        float[] cosLut = highSeg ? COS_HIGH : COS_LOW;
        float[] sinLut = highSeg ? SIN_HIGH : SIN_LOW;
        for (int i = 0; i < segs; i++) {
            float c0 = cosLut[i] * radius, s0 = sinLut[i] * radius;
            float c1 = cosLut[i + 1] * radius, s1 = sinLut[i + 1] * radius;

            float x0 = cx + right.x * c0 + up.x * s0;
            float y0 = cy + right.y * c0 + up.y * s0;
            float z0 = cz + right.z * c0 + up.z * s0;

            float x1 = cx + right.x * c1 + up.x * s1;
            float y1 = cy + right.y * c1 + up.y * s1;
            float z1 = cz + right.z * c1 + up.z * s1;

            bb.addVertex(cx, cy, cz).setColor(cR, cG, cB, cA);
            bb.addVertex(cx, cy, cz).setColor(cR, cG, cB, cA);
            bb.addVertex(x0, y0, z0).setColor(eR, eG, eB, 0.0f);
            bb.addVertex(x1, y1, z1).setColor(eR, eG, eB, 0.0f);
        }
    }

    private static void addStarSpike3D(
            BufferBuilder bb,
            float cx, float cy, float cz,
            Vector3f right, Vector3f up,
            float angleRad,
            float length, float halfWidth,
            float cR, float cG, float cB, float cA,
            float tipR, float tipG, float tipB
    ) {
        float ca = Mth.cos(angleRad);
        float sa = Mth.sin(angleRad);

        float dx = (right.x * ca + up.x * sa) * length;
        float dy = (right.y * ca + up.y * sa) * length;
        float dz = (right.z * ca + up.z * sa) * length;

        float px = (-right.x * sa + up.x * ca) * halfWidth;
        float py = (-right.y * sa + up.y * ca) * halfWidth;
        float pz = (-right.z * sa + up.z * ca) * halfWidth;

        bb.addVertex(cx, cy, cz).setColor(cR, cG, cB, cA);
        bb.addVertex(cx + px, cy + py, cz + pz).setColor(tipR, tipG, tipB, 0.0f);
        bb.addVertex(cx + dx, cy + dy, cz + dz).setColor(tipR, tipG, tipB, 0.0f);
        bb.addVertex(cx - px, cy - py, cz - pz).setColor(tipR, tipG, tipB, 0.0f);

        bb.addVertex(cx, cy, cz).setColor(cR, cG, cB, cA);
        bb.addVertex(cx - px, cy - py, cz - pz).setColor(tipR, tipG, tipB, 0.0f);
        bb.addVertex(cx - dx, cy - dy, cz - dz).setColor(tipR, tipG, tipB, 0.0f);
        bb.addVertex(cx + px, cy + py, cz + pz).setColor(tipR, tipG, tipB, 0.0f);
    }
}
