package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.entity.MagicWaveEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * MagicWaveRenderer — renders a dynamic Swept-V overlapping dual-layer magical fin.
 *
 * <h2>Optimizations</h2>
 * <ul>
 *   <li>Frustum culling enabled (inflated 1.2 blocks to cover full trailing V-wings).</li>
 *   <li>No redundant back-face quads ({@code entityTranslucentEmissive} already uses {@code NO_CULL}),
 *       halving vertex count, translucent quad sorting, and GPU overdraw.</li>
 *   <li>When {@code F3+B} hitboxes are enabled, draws the exact 2 oriented wing-OBB rectangles
 *       matching {@link MagicWaveEntity}'s collision math.</li>
 * </ul>
 */
public class MagicWaveRenderer extends EntityRenderer<MagicWaveEntity> {

    private static final ResourceLocation WAVE_TEXTURE =
            ResourceLocation.parse("oririmod:textures/effect/magic_circles/wave.png");

    private static final RenderType WAVE_LAYER =
            RenderType.entityTranslucentEmissive(WAVE_TEXTURE, false);

    // Base dimensions for the V-shape geometries (low enough to jump over cleanly even while slowed)
    private static final float HALF_HEIGHT = 0.30f; // Total 0.60 blocks quad height (~0.42 opaque peak)
    private static final float HALF_WIDTH  = 0.85f; // Sleek wingspan with readable gaps

    public MagicWaveRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicWaveEntity entity) {
        return WAVE_TEXTURE;
    }

    @Override
    public boolean shouldRender(MagicWaveEntity entity, Frustum frustum, double cx, double cy, double cz) {
        if (entity.getAgeTicks() < entity.getChargeTicks()) {
            return false;
        }
        return frustum.isVisible(entity.getBoundingBox().inflate(1.25, 0.5, 1.25));
    }

    @Override
    public void render(MagicWaveEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {

        int charge   = entity.getChargeTicks();
        int age      = entity.getAgeTicks() - charge;
        if (age < 0) return;

        int lifetime = entity.getMaxLifetime();
        int fade     = MagicWaveEntity.FADE_TICKS;

        // ── Alpha fade in/out ───────────────────────────────────────────────
        float totalAge = age + partialTicks;
        float alpha = 1.0f;
        if (totalAge < 8f) {
            alpha = totalAge / 8f;
        } else if (totalAge > lifetime - fade) {
            alpha = Math.max(0f, (lifetime - totalAge) / fade);
        }
        if (alpha < 0.01f) return;

        // ── Decode color ────────────────────────────────────────────────────
        int argb = entity.getWaveColor();
        float cR = ((argb >> 16) & 0xFF) / 255f;
        float cG = ((argb >>  8) & 0xFF) / 255f;
        float cB = ( argb        & 0xFF) / 255f;

        // ── Pulse / Oscillation (Sliding the two waves dynamically) ─────────
        float oscillation = (float) Math.sin(totalAge * 0.4f);

        // ── Vectors ─────────────────────────────────────────────────────────
        float fX = entity.getDirX();
        float fZ = entity.getDirZ();
        float rX = -fZ;
        float rZ =  fX;

        poseStack.pushPose();

        PoseStack.Pose pose = poseStack.last();
        Matrix4f posM       = pose.pose();
        VertexConsumer vc   = buffer.getBuffer(WAVE_LAYER);

        float coreY  = (float) Math.sin(totalAge * 1.5f) * 0.04f;
        float ghostY = (float) Math.sin(totalAge * 1.2f) * 0.03f;

        // ── First V-Shape (Ghost/Phantom trailing layer) ────────────────────
        float ghostShift = -oscillation * 0.05f - 0.10f;
        drawVShapeLayer(vc, posM, pose,
                fX, fZ, rX, rZ,
                HALF_WIDTH * 1.22f, HALF_HEIGHT, HALF_WIDTH * 1.22f,
                ghostShift, ghostY,
                cR, cG, cB, alpha * 0.36f, LightTexture.FULL_BRIGHT);

        // ── Second V-Shape (Core surging layer) ─────────────────────────────
        float coreShift = oscillation * 0.05f;
        drawVShapeLayer(vc, posM, pose,
                fX, fZ, rX, rZ,
                HALF_WIDTH, HALF_HEIGHT, HALF_WIDTH,
                coreShift, coreY,
                cR, cG, cB, alpha * 0.95f, LightTexture.FULL_BRIGHT);

        // ── Debug F3+B visualization of the EXACT 2 oriented wing hitboxes ──
        if (this.entityRenderDispatcher.shouldRenderHitBoxes() && !entity.isInvisible()) {
            VertexConsumer lineVc = buffer.getBuffer(RenderType.lines());
            drawWingObbWireframe(lineVc, posM, pose, fX, fZ, rX, rZ,  1.0f); // Right wing
            drawWingObbWireframe(lineVc, posM, pose, fX, fZ, rX, rZ, -1.0f); // Left wing
        }

        poseStack.popPose();
    }

    /**
     * Emits one double-sided V-blade layer (2 quads total; {@code entityTranslucentEmissive}
     * uses {@code NO_CULL} so separate back-face quads are completely unnecessary).
     */
    private static void drawVShapeLayer(VertexConsumer vc, Matrix4f posM, PoseStack.Pose pose,
                                        float fX, float fZ, float rX, float rZ,
                                        float hw, float hh, float sweepBack,
                                        float shiftForward, float shiftY,
                                        float r, float g, float b, float a, int light) {

        float noseX = fX * shiftForward;
        float noseZ = fZ * shiftForward;

        float rightTrailX = noseX + rX * hw - fX * sweepBack;
        float rightTrailZ = noseZ + rZ * hw - fZ * sweepBack;

        float leftTrailX  = noseX - rX * hw - fX * sweepBack;
        float leftTrailZ  = noseZ - rZ * hw - fZ * sweepBack;

        float bY = shiftY;
        float tY = (hh * 2f) + shiftY;

        int overlay = OverlayTexture.NO_OVERLAY;

        // Right wing (Nose -> Right Edge)
        vc.addVertex(posM, noseX,       bY, noseZ).setColor(r, g, b, a).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(posM, noseX,       tY, noseZ).setColor(r, g, b, a).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(posM, rightTrailX, tY, rightTrailZ).setColor(r, g, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(posM, rightTrailX, bY, rightTrailZ).setColor(r, g, b, a).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);

        // Left wing (Left Edge -> Nose)
        vc.addVertex(posM, leftTrailX,  bY, leftTrailZ).setColor(r, g, b, a).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(posM, leftTrailX,  tY, leftTrailZ).setColor(r, g, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(posM, noseX,       tY, noseZ).setColor(r, g, b, a).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(posM, noseX,       bY, noseZ).setColor(r, g, b, a).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
    }

    /**
     * Draws one 3D oriented rectangular prism wireframe matching the exact wing OBB
     * tested by {@link MagicWaveEntity}.
     */
    private static void drawWingObbWireframe(VertexConsumer vc, Matrix4f posM, PoseStack.Pose pose,
                                             float fX, float fZ, float rX, float rZ, float sideSign) {
        final float span  = MagicWaveEntity.WING_SPAN;
        final float thick = MagicWaveEntity.WING_HALF_THICK;
        final float minY  = MagicWaveEntity.WAVE_MIN_Y;
        final float maxY  = MagicWaveEntity.WAVE_MAX_Y;
        final float invSqrt2 = 0.70710678f;

        // Unit vector along wing and perpendicular normal
        float uX = (sideSign * rX - fX) * invSqrt2;
        float uZ = (sideSign * rZ - fZ) * invSqrt2;
        float nX = -uZ * thick;
        float nZ =  uX * thick;

        float endX = (sideSign * rX - fX) * span;
        float endZ = (sideSign * rZ - fZ) * span;

        // 4 base corners in XZ
        float x0 =  nX,        z0 =  nZ;
        float x1 = -nX,        z1 = -nZ;
        float x2 = endX - nX,  z2 = endZ - nZ;
        float x3 = endX + nX,  z3 = endZ + nZ;

        // Bright mint-cyan hitbox lines so they stand out cleanly against the blue frost texture
        float cr = 0.1f, cg = 1.0f, cb = 0.55f, ca = 1.0f;

        // Bottom loop
        addLine(vc, posM, pose, x0, minY, z0, x1, minY, z1, cr, cg, cb, ca);
        addLine(vc, posM, pose, x1, minY, z1, x2, minY, z2, cr, cg, cb, ca);
        addLine(vc, posM, pose, x2, minY, z2, x3, minY, z3, cr, cg, cb, ca);
        addLine(vc, posM, pose, x3, minY, z3, x0, minY, z0, cr, cg, cb, ca);

        // Top loop
        addLine(vc, posM, pose, x0, maxY, z0, x1, maxY, z1, cr, cg, cb, ca);
        addLine(vc, posM, pose, x1, maxY, z1, x2, maxY, z2, cr, cg, cb, ca);
        addLine(vc, posM, pose, x2, maxY, z2, x3, maxY, z3, cr, cg, cb, ca);
        addLine(vc, posM, pose, x3, maxY, z3, x0, maxY, z0, cr, cg, cb, ca);

        // Vertical pillars
        addLine(vc, posM, pose, x0, minY, z0, x0, maxY, z0, cr, cg, cb, ca);
        addLine(vc, posM, pose, x1, minY, z1, x1, maxY, z1, cr, cg, cb, ca);
        addLine(vc, posM, pose, x2, minY, z2, x2, maxY, z2, cr, cg, cb, ca);
        addLine(vc, posM, pose, x3, minY, z3, x3, maxY, z3, cr, cg, cb, ca);
    }

    private static void addLine(VertexConsumer vc, Matrix4f posM, PoseStack.Pose pose,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float r, float g, float b, float a) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5f ? dx / len : 0f;
        float ny = len > 1e-5f ? dy / len : 1f;
        float nz = len > 1e-5f ? dz / len : 0f;
        vc.addVertex(posM, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
        vc.addVertex(posM, x2, y2, z2).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
    }
}
