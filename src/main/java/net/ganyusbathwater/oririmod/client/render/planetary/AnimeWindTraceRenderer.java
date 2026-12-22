package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Wispy, almost-invisible anime air-displacement wind traces for NON-LIVING airborne entities.
 * <p>
 * Uses {@code ModRenderTypes.getSmoothTranslucentDoubleSided(WIND_STREAK)} instead of
 * {@code RENDERTYPE_LIGHTNING_SHADER} so Iris/Complementary shaders render true subtle wispy
 * air ribbons instead of bright white opaque spikes.
 */
public final class AnimeWindTraceRenderer {

    private static final int MAX_TRACKED_PROJECTILES = 48;
    private static final int HISTORY_LEN = 12;
    private static final double MAX_RENDER_DIST_SQ = 120.0 * 120.0;

    private static final Map<Integer, TrailBuffer> TRAILS = new HashMap<>();
    private static long lastSampleGameTime = -1L;

    private AnimeWindTraceRenderer() {
    }

    private static final class TrailBuffer {
        final double[] x = new double[HISTORY_LEN];
        final double[] y = new double[HISTORY_LEN];
        final double[] z = new double[HISTORY_LEN];
        int head = 0;
        int count = 0;
        float visualRadius = 0.35f;
        long lastSeenTick = 0L;

        void push(double px, double py, double pz, float rad, long tick) {
            if (count > 0) {
                double dx = px - x[head];
                double dy = py - y[head];
                double dz = pz - z[head];
                if (dx * dx + dy * dy + dz * dz < 1e-4) {
                    lastSeenTick = tick;
                    return;
                }
            }
            head = (head + 1) % HISTORY_LEN;
            x[head] = px;
            y[head] = py;
            z[head] = pz;
            if (count < HISTORY_LEN) count++;
            visualRadius = rad;
            lastSeenTick = tick;
        }
    }

    public static void render(PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            TRAILS.clear();
            return;
        }

        long gameTime = level.getGameTime();
        if (gameTime != lastSampleGameTime) {
            lastSampleGameTime = gameTime;
            sampleProjectiles(level, camPos, gameTime);
        }

        RenderType windType = ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindStreak());
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(windType);

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        float animTime = gameTime + partialTick;

        // 1. Soft, curved aerodynamic air wisps peeling off falling/traveling planets
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof PlanetaryEntity planet
                    && planet.getState() == PlanetaryEntity.STATE_TRAVELING
                    && planet.position().distanceToSqr(camPos) <= 220.0 * 220.0) {
                renderPlanetSlipstreams(vc, pose, mat, planet, camPos, partialTick, animTime);
            }
        }

        // 2. Subtle feathered twin slipstream wisps behind fast non-living projectiles
        for (Map.Entry<Integer, TrailBuffer> entry : TRAILS.entrySet()) {
            TrailBuffer tb = entry.getValue();
            if (tb.count < 3) continue;

            Entity entity = level.getEntity(entry.getKey());
            float ageFade = (entity == null || !entity.isAlive())
                    ? Mth.clamp(1.0f - (gameTime - tb.lastSeenTick) / 8.0f, 0.0f, 1.0f)
                    : 1.0f;
            if (ageFade <= 0.02f) continue;

            float width = Mth.clamp(tb.visualRadius * 0.22f, 0.055f, 0.16f);
            float alpha = 0.22f * ageFade;

            emitProjectileStrand(vc, pose, mat, tb, camPos, 0.0f, width, alpha);
            emitProjectileStrand(vc, pose, mat, tb, camPos, (float) Math.PI, width, alpha);
        }

        poseStack.popPose();
        buffers.endBatch(windType);
    }

    /**
     * Renders 10 delicate, soft-edged translucent air wisps hugging the falling sphere's sides
     * and curling gently off into its wake along {@code -velocity} (no stiff poles, no spinning).
     */
    private static void renderPlanetSlipstreams(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                                PlanetaryEntity planet, Vec3 camPos, float partialTick, float time) {
        float r = planet.getInterpolatedRadius(partialTick);
        if (r < 1.0f) return;

        double ex = Mth.lerp(partialTick, planet.xo, planet.getX());
        double ey = Mth.lerp(partialTick, planet.yo, planet.getY());
        double ez = Mth.lerp(partialTick, planet.zo, planet.getZ());

        double vx = planet.getX() - planet.xo;
        double vy = planet.getY() - planet.yo;
        double vz = planet.getZ() - planet.zo;
        double vLen = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vLen < 0.01) {
            vx = planet.getTargetX() - ex;
            vy = planet.getTargetY() - ey;
            vz = planet.getTargetZ() - ez;
            vLen = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (vLen < 1e-4) {
                vx = 0; vy = -1; vz = 0; vLen = 1;
            }
        }
        double wx = -vx / vLen;
        double wy = -vy / vLen;
        double wz = -vz / vLen;

        double upX = Math.abs(wy) > 0.92 ? 1.0 : 0.0;
        double upY = Math.abs(wy) > 0.92 ? 0.0 : 1.0;
        double rx = wy * 0.0 - wz * upY;
        double ry = wz * upX - wx * 0.0;
        double rz = wx * upY - wy * upX;
        double rLen = Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (rLen < 1e-4) return;
        rx /= rLen; ry /= rLen; rz /= rLen;

        double ux = ry * wz - rz * wy;
        double uy = rz * wx - rx * wz;
        double uz = rx * wy - ry * wx;

        int streams = 10;
        int segs = 10;
        float wakeLen = r * 0.95f; // Compact, natural aerodynamic wake (no tall awkward vertical poles!)
        float maxW = Mth.clamp(r * 0.045f, 0.14f, 0.52f);
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        for (int s = 0; s < streams; s++) {
            float speed = 0.016f + (s % 3) * 0.004f;
            float phase = ((time * speed) + (s * 0.371f)) % 1.0f;
            float strandFade = Mth.sin(phase * Mth.PI) * 0.18f; // subtle feathered translucency
            if (strandFade <= 0.008f) continue;

            double ang = (2.0 * Math.PI * s) / streams + (s % 2) * 0.18;
            double radX = rx * Math.cos(ang) + ux * Math.sin(ang);
            double radY = ry * Math.cos(ang) + uy * Math.sin(ang);
            double radZ = rz * Math.cos(ang) + uz * Math.sin(ang);

            float startT = Mth.lerp(phase, -0.58f, 0.32f);
            float spanT = 0.52f;

            boolean hasPrev = false;
            double prevX = 0, prevY = 0, prevZ = 0;
            float prevPx = 0, prevPy = 0, prevPz = 0, prevA = 0, prevU = 0;

            for (int i = 0; i <= segs; i++) {
                float u = (float) i / (float) segs;
                float t = startT + u * spanT;

                double along;
                double radial;
                if (t <= 0.0f) {
                    double theta = t * Math.PI * 0.85;
                    along = Math.sin(theta) * r * 1.12;
                    radial = Math.cos(theta) * r * 1.12;
                } else {
                    along = t * wakeLen;
                    // Gently curves inward slightly behind the sphere like real laminar wake airflow
                    radial = r * (1.12 - t * 0.08 + Math.sin(t * Math.PI) * 0.10);
                }

                double cx = ex + wx * along + radX * radial;
                double cy = ey + wy * along + radY * radial;
                double cz = ez + wz * along + radZ * radial;

                double toCamX = camPos.x - cx;
                double toCamY = camPos.y - cy;
                double toCamZ = camPos.z - cz;
                double sx = wy * toCamZ - wz * toCamY;
                double sy = wz * toCamX - wx * toCamZ;
                double sz = wx * toCamY - wy * toCamX;
                double sLen = Math.sqrt(sx * sx + sy * sy + sz * sz);
                if (sLen < 1e-4) continue;

                float w = maxW * (0.45f + 0.55f * Mth.sin(u * Mth.PI));
                float px = (float) (sx / sLen) * w;
                float py = (float) (sy / sLen) * w;
                float pz = (float) (sz / sLen) * w;
                float a = strandFade * Mth.sin(u * Mth.PI);

                if (hasPrev) {
                    vc.addVertex(mat, (float) prevX - prevPx, (float) prevY - prevPy, (float) prevZ - prevPz)
                            .setColor(0.92f, 0.96f, 1.0f, prevA).setUv(prevU, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    vc.addVertex(mat, (float) prevX + prevPx, (float) prevY + prevPy, (float) prevZ + prevPz)
                            .setColor(0.92f, 0.96f, 1.0f, prevA).setUv(prevU, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    vc.addVertex(mat, (float) cx + px, (float) cy + py, (float) cz + pz)
                            .setColor(0.88f, 0.94f, 1.0f, a).setUv(u, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    vc.addVertex(mat, (float) cx - px, (float) cy - py, (float) cz - pz)
                            .setColor(0.88f, 0.94f, 1.0f, a).setUv(u, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                }

                prevX = cx; prevY = cy; prevZ = cz;
                prevPx = px; prevPy = py; prevPz = pz;
                prevA = a; prevU = u;
                hasPrev = true;
            }
        }
    }

    private static void sampleProjectiles(ClientLevel level, Vec3 camPos, long gameTime) {
        Iterator<Map.Entry<Integer, TrailBuffer>> it = TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            if (gameTime - it.next().getValue().lastSeenTick > 10L) {
                it.remove();
            }
        }

        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity || entity instanceof PlanetaryEntity) {
                continue;
            }
            if (TRAILS.size() >= MAX_TRACKED_PROJECTILES && !TRAILS.containsKey(entity.getId())) {
                continue;
            }
            if (entity.position().distanceToSqr(camPos) > MAX_RENDER_DIST_SQ) {
                continue;
            }

            float rad = getEligibleProjectileRadius(entity);
            if (rad <= 0.0f) continue;

            TrailBuffer tb = TRAILS.computeIfAbsent(entity.getId(), id -> new TrailBuffer());
            tb.push(entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ(), rad, gameTime);
        }
    }

    private static float getEligibleProjectileRadius(Entity entity) {
        double vx = entity.getX() - entity.xo;
        double vy = entity.getY() - entity.yo;
        double vz = entity.getZ() - entity.zo;
        double speedSq = vx * vx + vy * vy + vz * vz;

        if (entity instanceof Projectile) {
            return (!entity.onGround() && speedSq > 0.08) ? Math.max(0.28f, entity.getBbWidth() * 0.65f) : 0.0f;
        }
        if (!entity.onGround() && speedSq > 0.18 && entity.getBbWidth() >= 0.25f) {
            return Math.max(0.32f, entity.getBbWidth() * 0.65f);
        }
        return 0.0f;
    }

    private static void emitProjectileStrand(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat, TrailBuffer tb,
                                             Vec3 camPos, float fixedAngle, float ribbonWidth, float maxAlpha) {
        int n = tb.count;
        float offsetRad = tb.visualRadius * 0.85f;
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        boolean hasPrev = false;
        double prevX = 0, prevY = 0, prevZ = 0;
        float prevPx = 0, prevPy = 0, prevPz = 0, prevAlpha = 0, prevU = 0;

        for (int i = 0; i < n; i++) {
            int idx = (tb.head - i + HISTORY_LEN) % HISTORY_LEN;
            float frac = (float) i / (float) (n - 1);

            double bx = tb.x[idx];
            double by = tb.y[idx];
            double bz = tb.z[idx];

            int nextIdx = (i < n - 1) ? ((tb.head - (i + 1) + HISTORY_LEN) % HISTORY_LEN) : idx;
            int prevIdx = (i > 0) ? ((tb.head - (i - 1) + HISTORY_LEN) % HISTORY_LEN) : idx;
            double tx = tb.x[prevIdx] - tb.x[nextIdx];
            double ty = tb.y[prevIdx] - tb.y[nextIdx];
            double tz = tb.z[prevIdx] - tb.z[nextIdx];
            double tLen = Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (tLen < 1e-4) continue;
            tx /= tLen; ty /= tLen; tz /= tLen;

            double upX = Math.abs(ty) > 0.92 ? 1.0 : 0.0;
            double upY = Math.abs(ty) > 0.92 ? 0.0 : 1.0;
            double rx = ty * 0.0 - tz * upY;
            double ry = tz * upX - tx * 0.0;
            double rz = tx * upY - ty * upX;
            double rLen = Math.sqrt(rx * rx + ry * ry + rz * rz);
            if (rLen < 1e-4) continue;
            rx /= rLen; ry /= rLen; rz /= rLen;

            double ux = ry * tz - rz * ty;
            double uy = rz * tx - rx * tz;
            double uz = rx * ty - ry * tx;

            float expand = offsetRad * (0.90f + frac * 0.35f);
            double cx = bx + (rx * Math.cos(fixedAngle) + ux * Math.sin(fixedAngle)) * expand;
            double cy = by + (ry * Math.cos(fixedAngle) + uy * Math.sin(fixedAngle)) * expand;
            double cz = bz + (rz * Math.cos(fixedAngle) + uz * Math.sin(fixedAngle)) * expand;

            double vx = camPos.x - cx;
            double vy = camPos.y - cy;
            double vz = camPos.z - cz;
            double sx = ty * vz - tz * vy;
            double sy = tz * vx - tx * vz;
            double sz = tx * vy - ty * vx;
            double sLen = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (sLen < 1e-4) continue;

            float w = ribbonWidth * (1.0f - frac * 0.55f);
            float px = (float) (sx / sLen) * w;
            float py = (float) (sy / sLen) * w;
            float pz = (float) (sz / sLen) * w;
            float alpha = maxAlpha * Mth.sin(frac * Mth.PI);

            if (hasPrev) {
                vc.addVertex(mat, (float) prevX - prevPx, (float) prevY - prevPy, (float) prevZ - prevPz)
                        .setColor(0.92f, 0.97f, 1.0f, prevAlpha).setUv(prevU, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                vc.addVertex(mat, (float) prevX + prevPx, (float) prevY + prevPy, (float) prevZ + prevPz)
                        .setColor(0.92f, 0.97f, 1.0f, prevAlpha).setUv(prevU, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                vc.addVertex(mat, (float) cx + px, (float) cy + py, (float) cz + pz)
                        .setColor(0.88f, 0.95f, 1.0f, alpha).setUv(frac, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                vc.addVertex(mat, (float) cx - px, (float) cy - py, (float) cz - pz)
                        .setColor(0.88f, 0.95f, 1.0f, alpha).setUv(frac, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            }

            prevX = cx; prevY = cy; prevZ = cz;
            prevPx = px; prevPy = py; prevPz = pz;
            prevAlpha = alpha; prevU = frac;
            hasPrev = true;
        }
    }
}
