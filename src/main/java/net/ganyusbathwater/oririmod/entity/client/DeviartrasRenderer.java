package net.ganyusbathwater.oririmod.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.client.render.BossMagicCircleRenderer;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.entity.custom.DeviartrasEntity;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * GeckoLib entity renderer for Deviartras.
 *
 * Key overrides:
 *  - {@link #getDeathMaxRotation} returns 0 to suppress vanilla "tip-over"
 *    rotation. All death animation is handled exclusively by the GeckoLib
 *    deviartras_defeat / deviartras_defeat_idle sequence.
 *  - On the first two ticks, the entity is scaled to 0 to hide the
 *    one-frame "pop-in" before the spawning pose is established.
 */
public class DeviartrasRenderer extends GeoEntityRenderer<DeviartrasEntity> {

    public DeviartrasRenderer(EntityRendererProvider.Context context) {
        super(context, new DeviartrasModel());
    }

    /**
     * Return 0 so vanilla never rotates Deviartras sideways on death.
     * The GeckoLib defeat animation handles the visual death pose entirely.
     */
    @Override
    protected float getDeathMaxRotation(DeviartrasEntity animatable) {
        return 0f;
    }

    /**
     * Suppress the first two render ticks to avoid a one-frame position-pop
     * before the model settles into its initial pose.
     */
    @Override
    public void render(DeviartrasEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (entity.tickCount < 2) {
            poseStack.pushPose();
            poseStack.scale(0f, 0f, 0f);
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            poseStack.popPose();
        } else {
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            if (entity.isDefeated()) return;

            float time = entity.tickCount + partialTick;

            // 1. Defensive Thorns Briar Cage + NATURE ground seal
            if (entity.isDefensiveThornsActive()) {
                renderDefensiveThornsCage(time, poseStack, bufferSource);
            }

            // 2. Nature's Apostle Invincibility Sanctuary Pillars
            if (entity.isNaturesApostleActive()) {
                renderNaturesApostlePillars(time, poseStack, bufferSource);
            } else if (entity.isPhase2()) {
                // 3. Phase 2 Orbiting Emerald-Gold Blossoms
                renderPhase2EmeraldBlossoms(time, poseStack, bufferSource);
            }

            // 4. Venomous Melee Slash Crescent
            if (entity.getAttackType() == DeviartrasEntity.ATTACK_MELEE) {
                renderVenomSlashArc(entity, time, poseStack, bufferSource);
            }
        }
    }

    private void renderDefensiveThornsCage(float time, PoseStack poseStack, MultiBufferSource bufferSource) {
        BossMagicCircleRenderer.renderCircle(
                poseStack, bufferSource, new Vec3(0.0, 0.08, 0.0), new Vec3(0.0, 1.0, 0.0),
                ElementalMagicCircleType.NATURE, ElementalMagicCircleType.Mode.GROUND_SEAL,
                1.65f, 20.0f + (time % 200.0f), 400, 10);

        VertexConsumer vc = bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare());
        Matrix4f m = poseStack.last().pose();
        int ribs = 6;
        float spin = time * 0.06f;
        for (int i = 0; i < ribs; i++) {
            float a = spin + (float) (Math.PI * 2.0 * i) / ribs;
            float aNext = a + 0.35f;
            float rx0 = Mth.cos(a) * 1.25f, rz0 = Mth.sin(a) * 1.25f;
            float rx1 = Mth.cos(aNext) * 0.95f, rz1 = Mth.sin(aNext) * 0.95f;
            float tx = -Mth.sin(a) * 0.06f, tz = Mth.cos(a) * 0.06f;

            // Angled briar rib rising around Deviartras
            vc.addVertex(m, rx0 - tx, 0.08f, rz0 - tz).setColor(0.22f, 0.85f, 0.25f, 0.72f);
            vc.addVertex(m, rx0 + tx, 0.08f, rz0 + tz).setColor(0.22f, 0.85f, 0.25f, 0.72f);
            vc.addVertex(m, rx1 + tx * 0.3f, 2.35f, rz1 + tz * 0.3f).setColor(0.68f, 1.0f, 0.35f, 0.85f);
            vc.addVertex(m, rx1 - tx * 0.3f, 2.35f, rz1 - tz * 0.3f).setColor(0.68f, 1.0f, 0.35f, 0.85f);
        }
    }

    private void renderNaturesApostlePillars(float time, PoseStack poseStack, MultiBufferSource bufferSource) {
        VertexConsumer vc = bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare());
        Matrix4f m = poseStack.last().pose();
        for (int i = 0; i < 4; i++) {
            float a = -time * 0.035f + i * (float) (Math.PI * 0.5);
            float px = Mth.cos(a) * 1.72f;
            float pz = Mth.sin(a) * 1.72f;
            float tx = -Mth.sin(a) * 0.09f;
            float tz =  Mth.cos(a) * 0.09f;
            float h = 3.7f + 0.35f * Mth.sin(time * 0.12f + i);

            vc.addVertex(m, px - tx, 0.05f, pz - tz).setColor(0.25f, 0.92f, 0.35f, 0.58f);
            vc.addVertex(m, px + tx, 0.05f, pz + tz).setColor(0.25f, 0.92f, 0.35f, 0.58f);
            vc.addVertex(m, px + tx * 0.25f, h, pz + tz * 0.25f).setColor(0.88f, 1.0f, 0.52f, 0.06f);
            vc.addVertex(m, px - tx * 0.25f, h, pz - tz * 0.25f).setColor(0.88f, 1.0f, 0.52f, 0.06f);
        }
    }

    private void renderPhase2EmeraldBlossoms(float time, PoseStack poseStack, MultiBufferSource bufferSource) {
        VertexConsumer vc = bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare());
        for (int i = 0; i < 5; i++) {
            float a = (float) (time * 0.055f + (Math.PI * 2.0 * i) / 5.0);
            float ox = Mth.cos(a) * 1.15f;
            float oz = Mth.sin(a) * 1.15f;
            float oy = 1.48f + 0.14f * Mth.sin(time * 0.10f + i * 1.3f);

            poseStack.pushPose();
            poseStack.translate(ox, oy, oz);
            poseStack.mulPose(Axis.YP.rotation(-a + time * 0.08f));
            poseStack.mulPose(Axis.XP.rotationDegrees(20.0f));

            Matrix4f m = poseStack.last().pose();
            float r = 0.075f;
            float h = 0.22f;
            float[] cx = { r, 0f, -r, 0f };
            float[] cz = { 0f, r, 0f, -r };
            for (int f = 0; f < 4; f++) {
                int fn = (f + 1) % 4;
                float shade = (f % 2 == 0) ? 1.0f : 0.80f;
                vc.addVertex(m, cx[f], 0f, cz[f]).setColor(0.20f * shade, 0.88f * shade, 0.30f, 0.65f);
                vc.addVertex(m, cx[fn], 0f, cz[fn]).setColor(0.20f * shade, 0.88f * shade, 0.30f, 0.65f);
                vc.addVertex(m, 0f, h, 0f).setColor(0.75f, 1.0f, 0.45f, 0.85f);
                vc.addVertex(m, 0f, h, 0f).setColor(0.75f, 1.0f, 0.45f, 0.85f);

                vc.addVertex(m, cx[fn], 0f, cz[fn]).setColor(0.16f * shade, 0.72f * shade, 0.25f, 0.55f);
                vc.addVertex(m, cx[f], 0f, cz[f]).setColor(0.16f * shade, 0.72f * shade, 0.25f, 0.55f);
                vc.addVertex(m, 0f, -h * 0.65f, 0f).setColor(0.55f, 0.95f, 0.35f, 0.75f);
                vc.addVertex(m, 0f, -h * 0.65f, 0f).setColor(0.55f, 0.95f, 0.35f, 0.75f);
            }
            poseStack.popPose();
        }
    }

    private void renderVenomSlashArc(DeviartrasEntity entity, float time,
                                     PoseStack poseStack, MultiBufferSource bufferSource) {
        float bodyYawRad = (float) Math.toRadians(-entity.getYRot());
        VertexConsumer vc = bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare());

        poseStack.pushPose();
        poseStack.translate(0.0, 1.25, 0.0);
        poseStack.mulPose(Axis.YP.rotation(bodyYawRad));
        poseStack.mulPose(Axis.ZP.rotationDegrees(16.0f * Mth.sin(time * 0.35f)));

        Matrix4f m = poseStack.last().pose();
        int segs = 8;
        float arcSpan = 2.05f;
        float startA = -arcSpan * 0.5f + 0.5f * (float) Math.PI;
        for (int s = 0; s < segs; s++) {
            float f0 = (float) s / segs;
            float f1 = (float) (s + 1) / segs;
            float a0 = startA + f0 * arcSpan;
            float a1 = startA + f1 * arcSpan;

            float w0 = 0.24f * Mth.sin(f0 * (float) Math.PI);
            float w1 = 0.24f * Mth.sin(f1 * (float) Math.PI);
            float rIn0 = 1.15f - w0 * 0.4f, rOut0 = 1.15f + w0;
            float rIn1 = 1.15f - w1 * 0.4f, rOut1 = 1.15f + w1;

            float alpha = 0.74f * (0.4f + 0.6f * Mth.sin((f0 + f1) * 0.5f * (float) Math.PI));
            vc.addVertex(m, Mth.cos(a0) * rIn0,  0f, Mth.sin(a0) * rIn0).setColor(0.28f, 0.88f, 0.25f, alpha * 0.45f);
            vc.addVertex(m, Mth.cos(a0) * rOut0, 0f, Mth.sin(a0) * rOut0).setColor(0.68f, 1.0f, 0.42f, alpha);
            vc.addVertex(m, Mth.cos(a1) * rOut1, 0f, Mth.sin(a1) * rOut1).setColor(0.68f, 1.0f, 0.42f, alpha);
            vc.addVertex(m, Mth.cos(a1) * rIn1,  0f, Mth.sin(a1) * rIn1).setColor(0.28f, 0.88f, 0.25f, alpha * 0.45f);
        }
        poseStack.popPose();
    }
}
