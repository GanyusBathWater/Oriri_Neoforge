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
 * Renders menacing 15.5-block Solar-Crimson &amp; White-Gold Judgment Lances wrapped in spiraling
 * plasma corkscrews, PLUS a single-draw-call batched client impact flash renderer (16-block vertical
 * light geyser + expanding shockwave ring + 4-way ground star-slash) on every ground impact!
 *
 * <p>Uses {@link ModRenderTypes#getAdditiveFlare()} ({@code COLOR_WRITE} + {@code ADDITIVE_TRANSPARENCY}
 * on {@code RENDERTYPE_LIGHTNING_SHADER}) for native Iris/Oculus HDR bloom with zero depth-clipping.</p>
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public class LightLaserProjectileRenderer extends EntityRenderer<LightLaserProjectileEntity> {

    private static final ResourceLocation DUMMY_TEX =
            ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static final float TWO_PI       = (float) (Math.PI * 2.0);
    private static final float BOLT_LENGTH  = 15.5f; // Towering 15.5-block menacing spear!
    private static final float OUTER_HALF_W = 0.90f; // 1.8-block fierce crimson-amber outer corona
    private static final float MID_HALF_W   = 0.46f; // 0.92-block solar gold plasma body
    private static final float CORE_HALF_W  = 0.19f; // 0.38-block blinding white-hot core

    // ── Zero-Packet Ring Buffer for Flashy Ground Impact Geysers & Cross-Slashes ──
    private static final int MAX_IMPACT_FLASHES = 96;
    private static final int FLASH_DURATION_TICKS = 14;
    private static final double[] FLASH_X = new double[MAX_IMPACT_FLASHES];
    private static final double[] FLASH_Y = new double[MAX_IMPACT_FLASHES];
    private static final double[] FLASH_Z = new double[MAX_IMPACT_FLASHES];
    private static final long[]   FLASH_START_TICK = new long[MAX_IMPACT_FLASHES];
    private static final float[]  FLASH_ROT = new float[MAX_IMPACT_FLASHES];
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
        FLASH_ROT[idx] = (seed * 0.6180339f) * TWO_PI;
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
        return frustum.isVisible(entity.getBoundingBox().inflate(16.0));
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

        // 1. Menacing fierce crimson-amber outer danger aura
        drawBoltRibbon(vc, mat, axisA, OUTER_HALF_W, tx, ty, tz, 1.0f, 0.36f, 0.06f, 0.65f);
        drawBoltRibbon(vc, mat, axisB, OUTER_HALF_W, tx, ty, tz, 1.0f, 0.36f, 0.06f, 0.65f);

        // 2. Blazing solar-gold plasma sheath
        drawBoltRibbon(vc, mat, axisA, MID_HALF_W, tx * 0.94f, ty * 0.94f, tz * 0.94f, 1.0f, 0.82f, 0.22f, 0.88f);
        drawBoltRibbon(vc, mat, axisB, MID_HALF_W, tx * 0.94f, ty * 0.94f, tz * 0.94f, 1.0f, 0.82f, 0.22f, 0.88f);

        // 3. Blinding white-hot judgment lance core
        drawBoltRibbon(vc, mat, axisA, CORE_HALF_W, tx * 0.88f, ty * 0.88f, tz * 0.88f, 1.0f, 0.99f, 0.92f, 1.0f);
        drawBoltRibbon(vc, mat, axisB, CORE_HALF_W, tx * 0.88f, ty * 0.88f, tz * 0.88f, 1.0f, 0.99f, 0.92f, 1.0f);

        // 4. Twin corkscrewing energy ribbons spiraling around the spear in flight!
        float spin = (entity.tickCount + partialTick) * 0.65f + entity.getId() * 1.1f;
        int helixSegs = 6;
        float helixRad = 0.62f;
        float ribW = 0.14f;
        for (int h = 0; h < 2; h++) {
            float basePhase = spin + h * (float) Math.PI;
            for (int s = 0; s < helixSegs; s++) {
                float f0 = (float) s / helixSegs;
                float f1 = (float) (s + 1) / helixSegs;
                float a0 = basePhase + f0 * TWO_PI * 1.35f;
                float a1 = basePhase + f1 * TWO_PI * 1.35f;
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

        // 5. Fierce 2.4-block 4-point cross-blade star flare at the leading tip (0,0,0)
        drawTipCrossBlade(vc, mat, axisA, axisB, 1.25f, 0.16f, 1.0f, 0.76f, 0.22f, 0.92f);
        drawTipCrossBlade(vc, mat, axisA, axisB, 0.70f, 0.10f, 1.0f, 0.99f, 0.94f, 1.0f);
    }

    private static void drawTipCrossBlade(VertexConsumer vc, Matrix4f mat, Vec3 axisA, Vec3 axisB,
                                          float armLen, float halfThick,
                                          float r, float g, float b, float a) {
        // Arm along axisA
        float ax = (float) (axisA.x * armLen), ay = (float) (axisA.y * armLen), az = (float) (axisA.z * armLen);
        float bx = (float) (axisB.x * halfThick), by = (float) (axisB.y * halfThick), bz = (float) (axisB.z * halfThick);
        vc.addVertex(mat,  ax,  ay,  az).setColor(r, g, b, 0.1f);
        vc.addVertex(mat,  bx,  by,  bz).setColor(r, g, b, a);
        vc.addVertex(mat, -ax, -ay, -az).setColor(r, g, b, 0.1f);
        vc.addVertex(mat, -bx, -by, -bz).setColor(r, g, b, a);

        // Arm along axisB
        float bxL = (float) (axisB.x * armLen), byL = (float) (axisB.y * armLen), bzL = (float) (axisB.z * armLen);
        float axT = (float) (axisA.x * halfThick), ayT = (float) (axisA.y * halfThick), azT = (float) (axisA.z * halfThick);
        vc.addVertex(mat,  bxL,  byL,  bzL).setColor(r, g, b, 0.1f);
        vc.addVertex(mat,  axT,  ayT,  azT).setColor(r, g, b, a);
        vc.addVertex(mat, -bxL, -byL, -bzL).setColor(r, g, b, 0.1f);
        vc.addVertex(mat, -axT, -ayT, -azT).setColor(r, g, b, a);
    }

    private static void drawBoltRibbon(VertexConsumer vc, Matrix4f mat, Vec3 sideAxis, float halfW,
                                       float tx, float ty, float tz,
                                       float r, float g, float b, float headAlpha) {
        float sx = (float) (sideAxis.x * halfW);
        float sy = (float) (sideAxis.y * halfW);
        float sz = (float) (sideAxis.z * halfW);
        float tsx = sx * 0.18f, tsy = sy * 0.18f, tsz = sz * 0.18f;

        vc.addVertex(mat, -sx, -sy, -sz).setColor(r, g, b, headAlpha);
        vc.addVertex(mat,  sx,  sy,  sz).setColor(r, g, b, headAlpha);
        vc.addVertex(mat, tx + tsx, ty + tsy, tz + tsz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, tx - tsx, ty - tsy, tz - tsz).setColor(r, g, b, 0.0f);
    }

    // ── Batched Single-Draw-Call World Impact Geysers, Shockwave Rings & Ground Star-Slashes ──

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
            if (dx * dx + dy * dy + dz * dz > 420.0 * 420.0) continue;

            float prog = elapsed / FLASH_DURATION_TICKS;
            float inv = 1.0f - prog;
            float easeOut = 1.0f - inv * inv * inv;
            float fade = inv * inv;

            float cx = (float) FLASH_X[i];
            float cy = (float) FLASH_Y[i] + 0.12f;
            float cz = (float) FLASH_Z[i];

            // 1. Towering 16-block Vertical Light Geyser Pillar!
            float pillarH = 16.5f * Math.min(1.0f, elapsed / 2.5f);
            float outerW = 1.25f * inv;
            float coreW  = 0.48f * inv;
            drawVerticalCrossPillar(vc, mat, cx, cy, cz, pillarH, outerW, 1.0f, 0.45f, 0.08f, 0.72f * fade);
            drawVerticalCrossPillar(vc, mat, cx, cy, cz, pillarH * 0.90f, coreW, 1.0f, 0.97f, 0.85f, 0.98f * fade);

            // 2. Expanding 6.8-block Ground Shockwave Ring
            float ringRad = 0.8f + 6.0f * easeOut;
            float ringHalfW = 0.34f * inv + 0.04f;
            drawGroundRing(vc, mat, cx, cy + 0.05f, cz, ringRad, ringHalfW, 14,
                    1.0f, 0.78f, 0.22f, 0.88f * fade);

            // 3. Flashy 4-Way Ground Star-Slash
            float slashLen = 4.6f * (0.4f + 0.6f * easeOut);
            float slashW = 0.36f * inv;
            float rot = FLASH_ROT[i];
            float c = Mth.cos(rot), s = Mth.sin(rot);
            drawGroundSlash(vc, mat, cx, cy + 0.08f, cz,  c,  s, slashLen, slashW, 1.0f, 0.95f, 0.78f, 0.92f * fade);
            drawGroundSlash(vc, mat, cx, cy + 0.08f, cz, -s,  c, slashLen, slashW, 1.0f, 0.95f, 0.78f, 0.92f * fade);
        }

        poseStack.popPose();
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

    private static void drawGroundSlash(VertexConsumer vc, Matrix4f mat,
                                        float cx, float cy, float cz,
                                        float dx, float dz, float armLen, float halfW,
                                        float r, float g, float b, float a) {
        float px = -dz * halfW, pz = dx * halfW;
        vc.addVertex(mat, cx + dx * armLen, cy, cz + dz * armLen).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx + px,          cy, cz + pz         ).setColor(r, g, b, a);
        vc.addVertex(mat, cx - dx * armLen, cy, cz - dz * armLen).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx - px,          cy, cz - pz         ).setColor(r, g, b, a);
    }
}
