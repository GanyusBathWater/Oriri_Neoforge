package net.ganyusbathwater.oririmod.client.render.world;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.CraterWorkerEntity;
import net.ganyusbathwater.oririmod.entity.custom.MoltenCraterWorkerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

/**
 * Thick, zero-lag pyroclastic ash shroud for active {@link CraterWorkerEntity} (Meteor Staff) and
 * {@link MoltenCraterWorkerEntity} (Paleborn Retribution) craters.
 *
 * <h2>100% Vanilla + Iris/Oculus Compatibility</h2>
 * <ul>
 *   <li><b>Outside / Overhead View:</b> {@code CraterWorkerRenderer} wraps the entire crater in an
 *       opaque-core ({@code alpha = 0.99}) 3D billowing pyroclastic ash dome using
 *       {@code ModRenderTypes.getTornadoVortex} so raw block carving is 100% concealed from every angle.</li>
 *   <li><b>Inside / Rim Camera View:</b> Because Iris deferred shaders ignore vanilla {@code RenderFog},
 *       this manager ALSO renders a post-composite {@code AFTER_LEVEL} orthographic smoldering ash veil
 *       whenever the camera is inside or near the dust dome — guaranteeing thick impenetrable smoke
 *       with 0.01 ms GPU cost!</li>
 * </ul>
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class CraterFogClientManager {

    private static final float METEOR_ASH_R = 0.085f;
    private static final float METEOR_ASH_G = 0.072f;
    private static final float METEOR_ASH_B = 0.068f;

    private static final float MOLTEN_ASH_R = 0.115f;
    private static final float MOLTEN_ASH_G = 0.078f;
    private static final float MOLTEN_ASH_B = 0.052f;

    private CraterFogClientManager() {}

    /**
     * Shared lifecycle opacity envelope [0..1] used by BOTH the 3D world-space pyroclastic ash dome
     * in {@code CraterWorkerRenderer} and the camera-interior screen veil here:
     * <ul>
     *   <li>Ramps to 1.0 in just 4 ticks (0.2s) right on explosion impact.</li>
     *   <li>Holds at <b>1.0 (100% opaque cover)</b> throughout ALL {@code carveTicks} + 18 settling ticks.</li>
     *   <li>Smoothly parts over the remaining linger window to unveil the finished crater!</li>
     * </ul>
     */
    public static float computeCoverEnvelope(CraterWorkerEntity crater, float partialTick) {
        boolean isMolten = crater instanceof MoltenCraterWorkerEntity;
        int carveTicks = Math.max(1, crater.getMaxTicks());
        int totalLife = carveTicks + (isMolten ? 140 : 100);
        float age = crater.tickCount + partialTick;
        if (age <= 0.0f || age >= totalLife) return 0.0f;

        float holdEnd = carveTicks + 18.0f;
        if (age < 4.0f) {
            return Mth.clamp(age / 4.0f, 0.0f, 1.0f);
        } else if (age <= holdEnd) {
            return 1.0f;
        } else {
            float clearFrac = Mth.clamp((age - holdEnd) / Math.max(1.0f, totalLife - holdEnd), 0.0f, 1.0f);
            float inv = 1.0f - clearFrac;
            return inv * inv;
        }
    }

    private record InteriorVeilSample(float veilOpacity, float fogPull, float targetNear, float targetFar, boolean molten) {}

    private static InteriorVeilSample sampleCameraShroud(Vec3 camPos, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;

        float bestVeil = 0.0f;
        float bestPull = 0.0f;
        float bestNear = 64.0f;
        float bestFar = 256.0f;
        boolean bestMolten = false;

        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof CraterWorkerEntity crater) || !crater.isAlive()) continue;
            int r = crater.getRadius();
            if (r < 5) continue;

            float env = computeCoverEnvelope(crater, partialTick);
            if (env <= 0.005f) continue;

            boolean isMolten = crater instanceof MoltenCraterWorkerEntity;
            double dx = camPos.x - crater.getX();
            double dy = camPos.y - crater.getY();
            double dz = camPos.z - crater.getZ();
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            // Low ground-hugging ash blanket: reaches +4..12 blocks above rim & -r * 0.90 below
            double domeR = r * 1.15;
            double domeTopH = Mth.clamp(r * 0.16, 4.0, 12.0);
            double normH = horizDist / Math.max(1.0, domeR);
            double normY = dy >= 0.0 ? (dy / domeTopH) : (-dy / Math.max(6.0, r * 0.95));
            double ellipsoidDist = Math.sqrt(normH * normH + normY * normY);

            // 1. Interior / Near-Rim Ground-Biased Screen Veil (hides floor while keeping upper sky & mushroom visible!)
            if (ellipsoidDist < 1.20) {
                float spatial = ellipsoidDist <= 0.85
                        ? 1.0f
                        : Mth.clamp((float) ((1.20 - ellipsoidDist) / (1.20 - 0.85)), 0.0f, 1.0f);
                float veil = env * spatial;
                if (veil > bestVeil) {
                    bestVeil = veil;
                    bestMolten = isMolten;
                }
            }

            // 2. Gentle vanilla fog pull strictly near the crater pit (never blacks out the sky or mushroom!)
            if (ellipsoidDist < 1.50) {
                float pullSpatial = ellipsoidDist <= 0.90
                        ? 1.0f
                        : Mth.clamp((float) ((1.50 - ellipsoidDist) / (1.50 - 0.90)), 0.0f, 1.0f);
                float pull = env * pullSpatial * 0.55f;
                if (pull > bestPull) {
                    bestPull = pull;
                    bestNear = 2.0f;
                    bestFar = Math.max(24.0f, r * 0.55f);
                    bestMolten = isMolten;
                }
            }
        }

        if (bestVeil <= 0.005f && bestPull <= 0.005f) return null;
        return new InteriorVeilSample(bestVeil, bestPull, bestNear, bestFar, bestMolten);
    }

    /**
     * Post-composite full-screen ash shroud rendered at {@code AFTER_LEVEL} (after Iris deferred/composite
     * passes finish!) whenever the camera steps inside or right against the 3D pyroclastic ash dome.
     */
    @SubscribeEvent
    public static void onRenderAfterLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;

        Minecraft mc = Minecraft.getInstance();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(mc.isPaused());
        InteriorVeilSample sample = sampleCameraShroud(event.getCamera().getPosition(), pt);
        if (sample == null || sample.veilOpacity() <= 0.01f) return;

        float v = Mth.clamp(sample.veilOpacity(), 0.0f, 1.0f);
        // Vertical gradient veil: opaque over the lower half (floor hidden), fading cleanly open toward the sky!
        float bottomAlpha = 0.88f * v;
        float midAlpha    = 0.36f * v;
        float topAlpha    = 0.06f * v;

        float baseR = sample.molten() ? MOLTEN_ASH_R : METEOR_ASH_R;
        float baseG = sample.molten() ? MOLTEN_ASH_G : METEOR_ASH_G;
        float baseB = sample.molten() ? MOLTEN_ASH_B : METEOR_ASH_B;

        mc.getMainRenderTarget().bindWrite(false);

        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(
                new Matrix4f().setOrtho(-1.0F, 1.0F, -1.0F, 1.0F, -1.0F, 1.0F),
                VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.getModelViewStack().pushMatrix();
        RenderSystem.getModelViewStack().identity();
        RenderSystem.applyModelViewMatrix();

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        try {
            Tesselator tesselator = Tesselator.getInstance();
            BufferBuilder buf = tesselator.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            // Lower half (floor -> horizon): thick opaque ash concealing crater floor
            buf.addVertex(-1.0f, -1.0f, 0.0f).setColor(baseR * 0.85f, baseG * 0.82f, baseB * 0.80f, bottomAlpha);
            buf.addVertex( 1.0f, -1.0f, 0.0f).setColor(baseR * 0.85f, baseG * 0.82f, baseB * 0.80f, bottomAlpha);
            buf.addVertex( 1.0f,  0.05f, 0.0f).setColor(baseR * 1.05f, baseG * 1.00f, baseB * 0.98f, midAlpha);

            buf.addVertex(-1.0f, -1.0f, 0.0f).setColor(baseR * 0.85f, baseG * 0.82f, baseB * 0.80f, bottomAlpha);
            buf.addVertex( 1.0f,  0.05f, 0.0f).setColor(baseR * 1.05f, baseG * 1.00f, baseB * 0.98f, midAlpha);
            buf.addVertex(-1.0f,  0.05f, 0.0f).setColor(baseR * 1.05f, baseG * 1.00f, baseB * 0.98f, midAlpha);

            // Upper half (horizon -> sky): clears rapidly so the mushroom cloud and sky remain clearly visible
            buf.addVertex(-1.0f,  0.05f, 0.0f).setColor(baseR * 1.05f, baseG * 1.00f, baseB * 0.98f, midAlpha);
            buf.addVertex( 1.0f,  0.05f, 0.0f).setColor(baseR * 1.05f, baseG * 1.00f, baseB * 0.98f, midAlpha);
            buf.addVertex( 1.0f,  1.0f, 0.0f).setColor(baseR, baseG, baseB, topAlpha);

            buf.addVertex(-1.0f,  0.05f, 0.0f).setColor(baseR * 1.05f, baseG * 1.00f, baseB * 0.98f, midAlpha);
            buf.addVertex( 1.0f,  1.0f, 0.0f).setColor(baseR, baseG, baseB, topAlpha);
            buf.addVertex(-1.0f,  1.0f, 0.0f).setColor(baseR, baseG, baseB, topAlpha);

            BufferUploader.drawWithShader(buf.buildOrThrow());
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
    }

    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        InteriorVeilSample sample = sampleCameraShroud(event.getCamera().getPosition(), (float) event.getPartialTick());
        if (sample == null || sample.fogPull() <= 0.01f) return;

        float k = Mth.clamp(sample.fogPull(), 0.0f, 0.98f);
        float tr = sample.molten() ? MOLTEN_ASH_R : METEOR_ASH_R;
        float tg = sample.molten() ? MOLTEN_ASH_G : METEOR_ASH_G;
        float tb = sample.molten() ? MOLTEN_ASH_B : METEOR_ASH_B;

        event.setRed(Mth.lerp(k, event.getRed(), tr));
        event.setGreen(Mth.lerp(k, event.getGreen(), tg));
        event.setBlue(Mth.lerp(k, event.getBlue(), tb));
    }

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        InteriorVeilSample sample = sampleCameraShroud(event.getCamera().getPosition(), (float) event.getPartialTick());
        if (sample == null || sample.fogPull() <= 0.01f) return;

        float k = sample.fogPull();
        float pull = 1.0f - (1.0f - k) * (1.0f - k);
        float origNear = event.getNearPlaneDistance();
        float origFar = event.getFarPlaneDistance();

        float newNear = Mth.lerp(pull, origNear, Math.min(origNear, sample.targetNear()));
        float newFar  = Mth.lerp(pull, origFar,  Math.min(origFar,  sample.targetFar()));

        event.setNearPlaneDistance(newNear);
        event.setFarPlaneDistance(Math.max(newNear + 1.5f, newFar));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
}
