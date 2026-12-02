package net.ganyusbathwater.oririmod.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.client.render.BossMagicCircleRenderer;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.entity.model.PatientiaModel;
import net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class PatientiaRenderer extends GeoEntityRenderer<PatientiaEntity> {
    public PatientiaRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new PatientiaModel());
        this.shadowRadius = 0.5f;
    }

    @Override
    public void preRender(PoseStack poseStack, PatientiaEntity animatable, BakedGeoModel model, MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int color) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, color);
        
        GeoBone head = this.getGeoModel().getAnimationProcessor().getBone("head");
        if (head != null) {
            head.setTrackingMatrices(true);
        }
    }

    @Override
    public void render(PatientiaEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        if (entity.isDefeated()) return;

        float time = entity.tickCount + partialTick;
        int attack = entity.getAttackType();

        // 1. Ground seal during Defensive Buzzsaw
        if (attack == PatientiaEntity.ATTACK_DEFENSIVE) {
            BossMagicCircleRenderer.renderCircle(
                    poseStack, bufferSource, new Vec3(0.0, 0.08, 0.0), new Vec3(0.0, 1.0, 0.0),
                    ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.GROUND_SEAL,
                    1.75f, 20.0f + (time % 200.0f), 400, 10);
        }

        // 2. 50% HP Celestial Orbiting Light Prisms
        if (entity.getHealthFraction() <= 0.5f) {
            renderHalfHealthLightPrisms(time, poseStack, bufferSource);
        }

        // 3. Heavenly Execution Ascension Pillars
        if (attack == PatientiaEntity.ATTACK_HEAVENLY_EXEC) {
            renderHeavenlyExecutionPillars(time, poseStack, bufferSource);
        }
    }

    private void renderHalfHealthLightPrisms(float time, PoseStack poseStack, MultiBufferSource bufferSource) {
        VertexConsumer vc = bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare());
        for (int i = 0; i < 6; i++) {
            float a = (float) (time * 0.052f + (Math.PI * 2.0 * i) / 6.0);
            float ox = Mth.cos(a) * 1.18f;
            float oz = Mth.sin(a) * 1.18f;
            float oy = 1.65f + 0.12f * Mth.sin(time * 0.10f + i * 1.1f);

            poseStack.pushPose();
            poseStack.translate(ox, oy, oz);
            poseStack.mulPose(Axis.YP.rotation(-a + time * 0.08f));
            poseStack.mulPose(Axis.XP.rotationDegrees(15.0f));

            Matrix4f m = poseStack.last().pose();
            float r = 0.068f;
            float h = 0.21f;
            float[] cx = { r, 0f, -r, 0f };
            float[] cz = { 0f, r, 0f, -r };
            for (int f = 0; f < 4; f++) {
                int fn = (f + 1) % 4;
                float shade = (f % 2 == 0) ? 1.0f : 0.82f;
                vc.addVertex(m, cx[f], 0f, cz[f]).setColor(1.0f * shade, 0.82f * shade, 0.25f, 0.68f);
                vc.addVertex(m, cx[fn], 0f, cz[fn]).setColor(1.0f * shade, 0.82f * shade, 0.25f, 0.68f);
                vc.addVertex(m, 0f, h, 0f).setColor(1.0f, 0.98f, 0.85f, 0.92f);
                vc.addVertex(m, 0f, h, 0f).setColor(1.0f, 0.98f, 0.85f, 0.92f);

                vc.addVertex(m, cx[fn], 0f, cz[fn]).setColor(0.95f * shade, 0.72f * shade, 0.18f, 0.58f);
                vc.addVertex(m, cx[f], 0f, cz[f]).setColor(0.95f * shade, 0.72f * shade, 0.18f, 0.58f);
                vc.addVertex(m, 0f, -h * 0.65f, 0f).setColor(1.0f, 0.95f, 0.65f, 0.80f);
                vc.addVertex(m, 0f, -h * 0.65f, 0f).setColor(1.0f, 0.95f, 0.65f, 0.80f);
            }
            poseStack.popPose();
        }
    }

    private void renderHeavenlyExecutionPillars(float time, PoseStack poseStack, MultiBufferSource bufferSource) {
        VertexConsumer vc = bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare());
        Matrix4f m = poseStack.last().pose();
        for (int i = 0; i < 4; i++) {
            float a = time * 0.042f + i * (float) (Math.PI * 0.5);
            float px = Mth.cos(a) * 1.65f;
            float pz = Mth.sin(a) * 1.65f;
            float tx = -Mth.sin(a) * 0.085f;
            float tz =  Mth.cos(a) * 0.085f;
            float h = 4.2f + 0.4f * Mth.sin(time * 0.14f + i);

            vc.addVertex(m, px - tx, 0.05f, pz - tz).setColor(1.0f, 0.82f, 0.22f, 0.62f);
            vc.addVertex(m, px + tx, 0.05f, pz + tz).setColor(1.0f, 0.82f, 0.22f, 0.62f);
            vc.addVertex(m, px + tx * 0.25f, h, pz + tz * 0.25f).setColor(1.0f, 0.99f, 0.90f, 0.06f);
            vc.addVertex(m, px - tx * 0.25f, h, pz - tz * 0.25f).setColor(1.0f, 0.99f, 0.90f, 0.06f);
        }
    }
}
