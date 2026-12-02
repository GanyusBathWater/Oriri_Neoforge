package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.LightLaserProjectileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Renders hyper-velocity 18.5-block Solar-Crimson &amp; White-Gold Judgment Lances plus a
 * single-draw-call batched explosive impact renderer (round radial blast fireball disc,
 * 16-block vertical geyser, and expanding circular shockwave ring) on every hit!
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public class LightLaserProjectileRenderer extends EntityRenderer<LightLaserProjectileEntity> {

    private static final ResourceLocation DUMMY_TEX =
            ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static final float TWO_PI       = (float) (Math.PI * 2.0);
    private static final float BOLT_LENGTH  = 28.5f; // Long razor streak matching 15.0 b/t speed!
    private static final float OUTER_HALF_W = 0.85f;
    private static final float MID_HALF_W   = 0.44f;
    private static final float CORE_HALF_W  = 0.18f;

    // ── Zero-Packet Ring Buffer for Flashy Explosive Ground Impacts ──
    private static final int MAX_IMPACT_FLASHES = 112;
    private static final int FLASH_DURATION_TICKS = 13;
    private static final double[] FLASH_X = new double[MAX_IMPACT_FLASHES];
    private static final double[] FLASH_Y = new double[MAX_IMPACT_FLASHES];
    private static final double[] FLASH_Z = new double[MAX_IMPACT_FLASHES];
    private static final long[]   FLASH_START_TICK = new long[MAX_IMPACT_FLASHES];
    private static int flashCursor = 0;

    public static void recordImpactFlash(double x, double y, double z, int seed) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        int idx = flashCursor;
        flashCursor = (flashCursor + 1) % MAX_IMPACT_FLASHES;
        FLASH_X[idx] = x;
        FLASH_Y[idx] = y;
        FLASH_Z[idx] = z;
        FLASH_START_TICK[idx] = mc.level.getGameTime();

        // Subtle distance-attenuated micro-camera-shake when mini-beams rain down nearby!
        if (mc.player != null) {
            double distSq = mc.player.distanceToSqr(x, y, z);
            if (distSq <= 88.0 * 88.0) {
                float falloff = 1.0f - (float) (Math.sqrt(distSq) / 88.0);
                float microShake = 0.06f + 0.22f * falloff * falloff; // Delicate 0.06° .. 0.28° tremor
                BossMagicCircleClientState.triggerCameraShake(microShake, 110L);
            }
        }
    }

    public LightLaserProjectileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(LightLaserProjectileEntity entity) {
        return DUMMY_TEX;
    }

    @Override
    public boolean shouldRender(LightLaserProjectileEntity entity, Frustum frustum, double cx, double cy, double cz) {
        if (entity.hasClientImpacted()) return false;
        return frustum.isVisible(entity.getBoundingBox().inflate(19.0));
    }

    @Override
    public void render(LightLaserProjectileEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.hasClientImpacted()) return;

        Vec3 dir = new Vec3(entity.getDirX(), entity.getDirY(), entity.getDirZ());
        if (dir.lengthSqr() < 1e-6) {
            dir = new Vec3(0, -1, 0);
        } else {
            dir = dir.normalize();
        }

        Vec3 upRef = Math.abs(dir.y) > 0.94 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 axisA = dir.cross(upRef).normalize();
        Vec3 axisB = dir.cross(axisA).normalize();

        VertexConsumer vc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());
        Matrix4f mat = poseStack.last().pose();

        float tx = (float) (-dir.x * BOLT_LENGTH);
        float ty = (float) (-dir.y * BOLT_LENGTH);
        float tz = (float) (-dir.z * BOLT_LENGTH);

        // 1. Fierce crimson-amber outer danger aura
        drawBoltRibbon(vc, mat, axisA, OUTER_HALF_W, tx, ty, tz, 1.0f, 0.36f, 0.06f, 0.65f);
        drawBoltRibbon(vc, mat, axisB, OUTER_HALF_W, tx, ty, tz, 1.0f, 0.36f, 0.06f, 0.65f);

        // 2. Blazing solar-gold plasma sheath
        drawBoltRibbon(vc, mat, axisA, MID_HALF_W, tx * 0.94f, ty * 0.94f, tz * 0.94f, 1.0f, 0.82f, 0.22f, 0.88f);
        drawBoltRibbon(vc, mat, axisB, MID_HALF_W, tx * 0.94f, ty * 0.94f, tz * 0.94f, 1.0f, 0.82f, 0.22f, 0.88f);

        // 3. Blinding white-hot judgment lance core
        drawBoltRibbon(vc, mat, axisA, CORE_HALF_W, tx * 0.88f, ty * 0.88f, tz * 0.88f, 1.0f, 0.99f, 0.92f, 1.0f);
        drawBoltRibbon(vc, mat, axisB, CORE_HALF_W, tx * 0.88f, ty * 0.88f, tz * 0.88f, 1.0f, 0.99f, 0.92f, 1.0f);

        // 4. Twin corkscrewing energy ribbons spiraling around the spear!
        float spin = (entity.tickCount + partialTick) * 0.85f + entity.getId() * 1.1f;
        int helixSegs = 5;
        float helixRad = 0.58f;
        float ribW = 0.13f;
        for (int h = 0; h < 2; h++) {
            float basePhase = spin + h * (float) Math.PI;
            for (int s = 0; s < helixSegs; s++) {
                float f0 = (float) s / helixSegs;
                float f1 = (float) (s + 1) / helixSegs;
                float a0 = basePhase + f0 * TWO_PI * 1.3f;
                float a1 = basePhase + f1 * TWO_PI * 1.3f;
                float r0 = helixRad * (1.0f - f0 * 0.65f);
                float r1 = helixRad * (1.0f - f1 * 0.65f);

                float c0 = Mth.cos(a0) * r0, s0 = Mth.sin(a0) * r0;
                float c1 = Mth.cos(a1) * r1, s1 = Mth.sin(a1) * r1;

                float p0x = tx * f0 + (float) (axisA.x * c0 + axisB.x * s0);
                float p0y = ty * f0 + (float) (axisA.y * c0 + axisB.y * s0);
                float p0z = tz * f0 + (float) (axisA.z * c0 + axisB.z * s0);

                float p1x = tx * f1 + (float) (axisA.x * c1 + axisB.x * s1);
                float p1y = ty * f1 + (float) (axisA.y * c1 + axisB.y * s1);
                float p1z = tz * f1 + (float) (axisA.z * c1 + axisB.z * s1);

                float a = 0.85f * (1.0f - f1);
                vc.addVertex(mat, p0x, p0y - ribW, p0z).setColor(1.0f, 0.92f, 0.55f, a);
                vc.addVertex(mat, p0x, p0y + ribW, p0z).setColor(1.0f, 0.92f, 0.55f, a);
                vc.addVertex(mat, p1x, p1y + ribW, p1z).setColor(1.0f, 0.62f, 0.16f, a * 0.7f);
                vc.addVertex(mat, p1x, p1y - ribW, p1z).setColor(1.0f, 0.62f, 0.16f, a * 0.7f);
            }
        }

        // 5. Sharp 4-blade leading star tip
        drawTipCrossBlade(vc, mat, axisA, axisB, 1.25f, 0.16f, 1.0f, 0.76f, 0.22f, 0.92f);
        drawTipCrossBlade(vc, mat, axisA, axisB, 0.70f, 0.10f, 1.0f, 0.99f, 0.94f, 1.0f);
    }

    private static void drawTipCrossBlade(VertexConsumer vc, Matrix4f mat, Vec3 axisA, Vec3 axisB,
                                          float armLen, float halfThick,
                                          float r, float g, float b, float a) {
        float ax = (float) (axisA.x * armLen), ay = (float) (axisA.y * armLen), az = (float) (axisA.z * armLen);
        float bx = (float) (axisB.x * halfThick), by = (float) (axisB.y * halfThick), bz = (float) (axisB.z * halfThick);
        vc.addVertex(mat,  ax,  ay,  az).setColor(r, g, b, 0.0f);
        vc.addVertex(mat,  bx,  by,  bz).setColor(r, g, b, a);
        vc.addVertex(mat, -ax, -ay, -az).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, -bx, -by, -bz).setColor(r, g, b, a);

        float bxL = (float) (axisB.x * armLen), byL = (float) (axisB.y * armLen), bzL = (float) (axisB.z * armLen);
        float axT = (float) (axisA.x * halfThick), ayT = (float) (axisA.y * halfThick), azT = (float) (axisA.z * halfThick);
        vc.addVertex(mat,  bxL,  byL,  bzL).setColor(r, g, b, 0.0f);
        vc.addVertex(mat,  axT,  ayT,  azT).setColor(r, g, b, a);
        vc.addVertex(mat, -bxL, -byL, -bzL).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, -axT, -ayT, -azT).setColor(r, g, b, a);
    }

    private static void drawBoltRibbon(VertexConsumer vc, Matrix4f mat, Vec3 sideAxis, float halfW,
                                       float tx, float ty, float tz,
                                       float r, float g, float b, float headAlpha) {
        float sx = (float) (sideAxis.x * halfW);
        float sy = (float) (sideAxis.y * halfW);
        float sz = (float) (sideAxis.z * halfW);
        float tsx = sx * 0.15f, tsy = sy * 0.15f, tsz = sz * 0.15f;

        vc.addVertex(mat, -sx, -sy, -sz).setColor(r, g, b, headAlpha);
        vc.addVertex(mat,  sx,  sy,  sz).setColor(r, g, b, headAlpha);
        vc.addVertex(mat, tx + tsx, ty + tsy, tz + tsz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, tx - tsx, ty - tsy, tz - tsz).setColor(r, g, b, 0.0f);
    }

    // ── Batched Single-Draw-Call Explosive Impact Flashes (Round Fireball + Geyser + Shockwave) ──

    @SubscribeEvent
    public static void onRenderImpactFlashes(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        long gameTime = level.getGameTime();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(mc.isPaused());
        Vec3 cam = event.getCamera().getPosition();

        boolean anyActive = false;
        for (int i = 0; i < MAX_IMPACT_FLASHES; i++) {
            long start = FLASH_START_TICK[i];
            if (start > 0 && (gameTime - start) <= FLASH_DURATION_TICKS) {
                anyActive = true;
                break;
            }
        }
        if (!anyActive) return;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(ModRenderTypes.getAdditiveFlare());

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = poseStack.last().pose();

        for (int i = 0; i < MAX_IMPACT_FLASHES; i++) {
            long start = FLASH_START_TICK[i];
            if (start <= 0) continue;
            float elapsed = (gameTime - start) + pt;
            if (elapsed < 0f || elapsed > FLASH_DURATION_TICKS) continue;

            double dx = FLASH_X[i] - cam.x;
            double dy = FLASH_Y[i] - cam.y;
            double dz = FLASH_Z[i] - cam.z;
            if (dx * dx + dy * dy + dz * dz > 440.0 * 440.0) continue;

            float prog = elapsed / FLASH_DURATION_TICKS;
            float inv = 1.0f - prog;
            float easeOut = 1.0f - inv * inv * inv;
            float fade = inv * inv;

            float cx = (float) FLASH_X[i];
            float cy = (float) FLASH_Y[i] + 0.14f;
            float cz = (float) FLASH_Z[i];

            // 1. Round Radial Explosion Dome Flash (smooth 14-segment circle — never square!)
            float domeR = (1.6f + 3.2f * easeOut) * (0.55f + 0.45f * inv);
            drawRadialBlastDome(vc, mat, cx, cy, cz, domeR, 1.35f * inv, 14,
                    1.0f, 0.98f, 0.90f, 0.95f * fade,
                    1.0f, 0.48f, 0.08f);

            // 2. Towering 15-block Vertical Light Geyser Pillar
            float pillarH = 15.5f * Math.min(1.0f, elapsed / 2.0f);
            drawVerticalCrossPillar(vc, mat, cx, cy, cz, pillarH, 1.15f * inv, 1.0f, 0.45f, 0.08f, 0.68f * fade);
            drawVerticalCrossPillar(vc, mat, cx, cy, cz, pillarH * 0.90f, 0.44f * inv, 1.0f, 0.98f, 0.88f, 0.98f * fade);

            // 3. Expanding 6.5-block Circular Shockwave Ring
            float ringRad = 0.9f + 5.8f * easeOut;
            drawGroundRing(vc, mat, cx, cy + 0.06f, cz, ringRad, 0.34f * inv + 0.04f, 16,
                    1.0f, 0.80f, 0.24f, 0.88f * fade);
        }

        poseStack.popPose();
    }

    private static void drawRadialBlastDome(VertexConsumer vc, Matrix4f mat,
                                            float cx, float cy, float cz,
                                            float radius, float apexHeight, int segs,
                                            float coreR, float coreG, float coreB, float coreA,
                                            float rimR, float rimG, float rimB) {
        for (int i = 0; i < segs; i++) {
            float a0 = (TWO_PI * i) / segs;
            float a1 = (TWO_PI * (i + 1)) / segs;
            float x0 = cx + Mth.cos(a0) * radius, z0 = cz + Mth.sin(a0) * radius;
            float x1 = cx + Mth.cos(a1) * radius, z1 = cz + Mth.sin(a1) * radius;

            vc.addVertex(mat, cx, cy + apexHeight, cz).setColor(coreR, coreG, coreB, coreA);
            vc.addVertex(mat, cx, cy + apexHeight, cz).setColor(coreR, coreG, coreB, coreA);
            vc.addVertex(mat, x1, cy, z1).setColor(rimR, rimG, rimB, 0.0f);
            vc.addVertex(mat, x0, cy, z0).setColor(rimR, rimG, rimB, 0.0f);
        }
    }

    private static void drawVerticalCrossPillar(VertexConsumer vc, Matrix4f mat,
                                                float cx, float cy, float cz,
                                                float height, float halfW,
                                                float r, float g, float b, float a) {
        vc.addVertex(mat, cx - halfW, cy, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx + halfW, cy, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx + halfW * 0.2f, cy + height, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx - halfW * 0.2f, cy + height, cz).setColor(r, g, b, 0.0f);

        vc.addVertex(mat, cx, cy, cz - halfW).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy, cz + halfW).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy + height, cz + halfW * 0.2f).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy + height, cz - halfW * 0.2f).setColor(r, g, b, 0.0f);
    }

    private static void drawGroundRing(VertexConsumer vc, Matrix4f mat,
                                       float cx, float cy, float cz,
                                       float rad, float halfW, int segs,
                                       float r, float g, float b, float a) {
        float rIn = Math.max(0.02f, rad - halfW);
        float rOut = rad + halfW;
        for (int i = 0; i < segs; i++) {
            float a0 = (TWO_PI * i) / segs;
            float a1 = (TWO_PI * (i + 1)) / segs;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            vc.addVertex(mat, cx + c0 * rIn,  cy, cz + s0 * rIn).setColor(r, g, b, a);
            vc.addVertex(mat, cx + c0 * rOut, cy, cz + s0 * rOut).setColor(r, g, b, a * 0.4f);
            vc.addVertex(mat, cx + c1 * rOut, cy, cz + s1 * rOut).setColor(r, g, b, a * 0.4f);
            vc.addVertex(mat, cx + c1 * rIn,  cy, cz + s1 * rIn).setColor(r, g, b, a);
        }
    }
}
