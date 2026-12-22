package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity;
import net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant;
import net.ganyusbathwater.oririmod.util.FastNoise;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * High-detail, zero-allocation, Iris/Complementary shader-compatible renderer
 * for all four {@link PlanetaryVariant} types.
 */
public final class PlanetaryRenderer extends EntityRenderer<PlanetaryEntity> {

    private static final ResourceLocation TEX_WHITE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_white.png");
    private static final ResourceLocation TEX_BLACK =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/misc/black.png");
    private static final ResourceLocation TEX_ACCRETION =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/misc/accretion_disk.png");
    private static final ResourceLocation TEX_STORM_CLOUDS =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_storm_clouds.png");
    private static final ResourceLocation TEX_STORM_STREAKS =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_storm_streaks.png");
    private static final ResourceLocation TEX_PACKED_ICE =
            ResourceLocation.withDefaultNamespace("textures/block/packed_ice.png");
    private static final ResourceLocation TEX_BLUE_ICE =
            ResourceLocation.withDefaultNamespace("textures/block/blue_ice.png");

    private static final RenderType SOLID_WHITE = RenderType.entitySolid(TEX_WHITE);
    private static final RenderType SOLID_BLACK = RenderType.entitySolid(TEX_BLACK);
    private static final RenderType SOLID_ICE = RenderType.entitySolid(TEX_PACKED_ICE);
    private static final RenderType TRANS_WHITE = RenderType.entityTranslucent(TEX_WHITE);
    private static final RenderType TRANS_ACCRETION = RenderType.entityTranslucent(TEX_ACCRETION);
    private static final RenderType TRANS_CLOUDS = RenderType.entityTranslucent(TEX_STORM_CLOUDS);
    private static final RenderType TRANS_STREAKS = RenderType.entityTranslucent(TEX_STORM_STREAKS);
    private static final RenderType TRANS_BLUE_ICE = RenderType.entityTranslucent(TEX_BLUE_ICE);
    private static final RenderType EYES_WHITE = RenderType.eyes(TEX_WHITE);
    private static final RenderType EYES_STREAKS = RenderType.eyes(TEX_STORM_STREAKS);

    // Multi-colored real gemstone palette for Saturn (Ruby, Emerald, Sapphire, Amethyst, Diamond, Topaz)
    private static final float[][] GEM_COLORS = {
            {1.00f, 0.16f, 0.25f}, // Ruby
            {0.16f, 0.96f, 0.45f}, // Emerald
            {0.20f, 0.55f, 1.00f}, // Sapphire
            {0.82f, 0.30f, 1.00f}, // Amethyst
            {0.80f, 0.98f, 1.00f}, // Diamond
            {1.00f, 0.82f, 0.22f}  // Topaz
    };

    // Pre-allocated scratch buffers for zero-allocation Vortex volumetric disk rendering
    private static final int DISK_GRID = 12;
    private final float[][][] diskWarps = new float[DISK_GRID + 1][DISK_GRID + 1][3];
    private final float[][] diskAlphas = new float[DISK_GRID + 1][DISK_GRID + 1];
    private final Quaternionf tmpCamRot = new Quaternionf();

    public PlanetaryRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
        this.shadowStrength = 0.0f;
    }

    @Override
    public void render(PlanetaryEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        float radius = entity.getInterpolatedRadius(partialTick);
        int state = entity.getState();
        if (radius <= 0.04f && state != PlanetaryEntity.STATE_DETONATING) {
            return;
        }

        float time = entity.tickCount + partialTick;
        PlanetaryVariant variant = entity.getVariant();

        // Distance-based LOD relative to planet radius (uses ultra-smooth 5120-tri LOD_EXTREME up close!)
        Vec3 camPos = this.entityRenderDispatcher.camera.getPosition();
        double dist = camPos.distanceTo(entity.position());
        float relDist = (float) (dist / Math.max(2.0f, radius));
        int lod = relDist < 10.0f ? PlanetaryMeshCache.LOD_EXTREME
                : (relDist < 20.0f ? PlanetaryMeshCache.LOD_ULTRA
                : (relDist < 36.0f ? PlanetaryMeshCache.LOD_HIGH : PlanetaryMeshCache.LOD_MEDIUM));
        PlanetaryMeshCache.IcosphereMesh sphere = PlanetaryMeshCache.getSphere(lod);

        // Unit vector from planet center toward camera for true 3D per-vertex Fresnel lighting
        double ex = Mth.lerp(partialTick, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTick, entity.yo, entity.getY());
        double ez = Mth.lerp(partialTick, entity.zo, entity.getZ());
        float vx = (float) (camPos.x - ex);
        float vy = (float) (camPos.y - ey);
        float vz = (float) (camPos.z - ez);
        float vLen = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vLen > 1e-4f) {
            vx /= vLen; vy /= vLen; vz /= vLen;
        } else {
            vx = 0f; vy = 0f; vz = 1f;
        }

        poseStack.pushPose();

        // Charging tremor + converging energy ribbons
        if (state == PlanetaryEntity.STATE_CHARGING) {
            float amp = 0.11f + 0.05f * Mth.sin(time * 0.42f);
            float sx = Mth.sin(time * 2.5f + entity.getVisualSeed()) * amp;
            float sy = Mth.cos(time * 3.1f + entity.getVisualSeed()) * amp;
            float sz = Mth.sin(time * 2.1f - entity.getVisualSeed()) * amp;
            poseStack.translate(sx, sy, sz);
            emitInwardChargeRibbons(bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare()),
                    poseStack.last().pose(), variant, time, entity.getVisualSeed());
        }

        switch (variant) {
            case SUN -> renderSun(entity, poseStack, bufferSource, sphere, radius, time, partialTick, state, vx, vy, vz);
            case SATURN -> renderSaturn(entity, poseStack, bufferSource, sphere, radius, time, partialTick, state);
            case FROST_GIANT -> renderFrostGiant(entity, poseStack, bufferSource, sphere, radius, time, state);
            case VORTEX -> renderVortex(entity, poseStack, bufferSource, sphere, radius, time, state);
        }

        // Smooth, delicate pre-impact ground air-push effect as the planet descends toward impact
        if (state == PlanetaryEntity.STATE_TRAVELING) {
            renderPreImpactGroundAirPush(entity, poseStack, bufferSource, radius, time);
        }

        poseStack.popPose();
    }

    /**
     * Renders silky-smooth, delicate, curved ground-skimming air-displacement gusts rushing outward
     * from the impact site during the final seconds before crash (slower, weighty cadence, zero chunky rings).
     */
    private void renderPreImpactGroundAirPush(PlanetaryEntity entity, PoseStack poseStack,
                                              MultiBufferSource buffers, float radius, float time) {
        float clearance = (float) (entity.getY() - radius - entity.getGroundY());
        float maxLeadDist = Math.max(24.0f, radius * 2.2f);
        if (clearance > maxLeadDist || clearance < -radius) {
            return;
        }
        float intensity = Mth.clamp(1.0f - (clearance / maxLeadDist), 0.0f, 1.0f);
        float dx = (float) (entity.getTargetX() - entity.getX());
        float dy = (float) (entity.getGroundY() - entity.getY()) + 0.14f;
        float dz = (float) (entity.getTargetZ() - entity.getZ());

        poseStack.pushPose();
        poseStack.translate(dx, dy, dz);
        VertexConsumer vc = buffers.getBuffer(ModRenderTypes.getAdditiveFlare());
        Matrix4f mat = poseStack.last().pose();

        float maxR = Math.max(14.0f, radius * 1.85f);

        // 2 slow, razor-thin feathered pressure-wave arcs (soft gradient, never thick solid white donuts)
        for (int w = 0; w < 2; w++) {
            float cycle = ((time * (0.016f + intensity * 0.014f)) + w * 0.5f) % 1.0f;
            float eased = 1.0f - (1.0f - cycle) * (1.0f - cycle);
            float r = Mth.lerp(eased, 2.0f, maxR);
            float peakA = Mth.sin(cycle * Mth.PI) * (0.05f + 0.09f * intensity);
            if (peakA <= 0.004f) continue;

            // 3-strip feathered band: 0 -> peakA -> 0 over a delicate 0.65-block profile
            PlanetaryMeshCache.emitFlareRingXZ(vc, mat, Math.max(0.5f, r - 0.55f), r, 0.02f, 64,
                    0.85f, 0.93f, 1.0f, 0.0f, peakA);
            PlanetaryMeshCache.emitFlareRingXZ(vc, mat, r, r + 0.25f, 0.02f, 64,
                    0.92f, 0.97f, 1.0f, peakA, 0.0f);
        }

        // 24 slender, curved, curling ground wind-wisp ribbons sweeping smoothly outward away from impact
        int wisps = 24;
        int segs = 8;
        for (int i = 0; i < wisps; i++) {
            float speed = 0.018f + (i % 3) * 0.004f + intensity * 0.012f;
            float phase = ((time * speed) + (i * 0.271f)) % 1.0f;
            float wispFade = Mth.sin(phase * Mth.PI) * (0.055f + 0.095f * intensity);
            if (wispFade <= 0.005f) continue;

            float baseAngle = i * (float) (2.0 * Math.PI / wisps) + Mth.sin(i * 3.1f) * 0.14f;
            float startR = Mth.lerp(phase, 1.8f, maxR * 0.78f);
            float len = 3.2f + intensity * 2.8f + (i % 4) * 0.6f;

            float prevX = 0, prevY = 0, prevZ = 0, prevPx = 0, prevPz = 0, prevA = 0;
            for (int s = 0; s <= segs; s++) {
                float u = (float) s / (float) segs; // 0 = tail, 1 = leading tip
                float rCur = startR + u * len;
                // Gentle wind curve & upward curl at the leading tip like real air deflected off the ground
                float ang = baseAngle + u * 0.06f * ((i % 2 == 0) ? 1.0f : -1.0f);
                float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);
                float yCur = 0.08f + (i % 3) * 0.14f + u * u * (0.65f + intensity * 0.55f);

                float halfW = (0.05f + 0.08f * Mth.sin(u * Mth.PI));
                float px = -sn * halfW;
                float pz = c * halfW;
                float a = wispFade * Mth.sin(u * Mth.PI);

                float cx = c * rCur;
                float cz = sn * rCur;

                if (s > 0) {
                    vc.addVertex(mat, prevX - prevPx, prevY, prevZ - prevPz).setColor(0.88f, 0.95f, 1.0f, prevA);
                    vc.addVertex(mat, prevX + prevPx, prevY, prevZ + prevPz).setColor(0.88f, 0.95f, 1.0f, prevA);
                    vc.addVertex(mat, cx + px, yCur, cz + pz).setColor(0.92f, 0.97f, 1.0f, a);
                    vc.addVertex(mat, cx - px, yCur, cz - pz).setColor(0.92f, 0.97f, 1.0f, a);
                }
                prevX = cx; prevY = yCur; prevZ = cz;
                prevPx = px; prevPz = pz; prevA = a;
            }
        }
        poseStack.popPose();
    }

    // -------------------------------------------------------------------------
    // Charging Inward Energy Ribbons (Additive HDR Streaks)
    // -------------------------------------------------------------------------

    private void emitInwardChargeRibbons(VertexConsumer vc, Matrix4f mat,
                                         PlanetaryVariant variant, float time, int seed) {
        float r, g, b;
        switch (variant) {
            case SUN -> { r = 1.0f; g = 0.52f; b = 0.10f; }
            case SATURN -> { r = 1.0f; g = 0.78f; b = 0.28f; }
            case FROST_GIANT -> { r = 0.55f; g = 0.90f; b = 1.0f; }
            default -> { r = 0.72f; g = 0.22f; b = 1.0f; }
        }

        int count = 18;
        for (int i = 0; i < count; i++) {
            float phase = ((time * 0.065f) + (i / (float) count)) % 1.0f;
            float inv = 1.0f - phase;
            float distHead = 1.0f + inv * 16.0f;
            float distTail = distHead + 4.2f;

            float theta = i * 2.3999632f + (seed & 255) * 0.05f + time * 0.03f;
            float yDir = 1.0f - 2.0f * ((i + 0.5f) / count);
            float rPlane = (float) Math.sqrt(Math.max(0.0f, 1.0f - yDir * yDir));
            float dx = (float) Math.cos(theta) * rPlane;
            float dz = (float) Math.sin(theta) * rPlane;

            // Perpendicular width vector
            float px = -dz * 0.16f;
            float pz = dx * 0.16f;
            float alpha = Mth.sin(phase * Mth.PI) * 0.85f;

            float hx = dx * distHead, hy = yDir * distHead, hz = dz * distHead;
            float tx = dx * distTail, ty = yDir * distTail, tz = dz * distTail;

            vc.addVertex(mat, hx - px, hy, hz - pz).setColor(1.0f, 0.96f, 0.88f, alpha);
            vc.addVertex(mat, hx + px, hy, hz + pz).setColor(1.0f, 0.96f, 0.88f, alpha);
            vc.addVertex(mat, tx + px * 0.3f, ty, tz + pz * 0.3f).setColor(r, g, b, 0.0f);
            vc.addVertex(mat, tx - px * 0.3f, ty, tz - pz * 0.3f).setColor(r, g, b, 0.0f);
        }
    }

    // -------------------------------------------------------------------------
    // 1. THE SUN — Wrath-of-the-Gods 512x512 Boiling Lava + 3D Fresnel Atmosphere
    //              + Solar Prominence Arches + 14-Ring Exponential Gaussian Glow
    // -------------------------------------------------------------------------

    private void renderSun(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                           PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                           float time, float partialTick, int state,
                           float viewX, float viewY, float viewZ) {
        RenderType plasmaEmissive = ModRenderTypes.getSmoothEmissive(SolarProceduralTextures.getSolarPlasma());
        RenderType veinsAdditive = ModRenderTypes.getSmoothAdditive(SolarProceduralTextures.getSolarVeins());
        RenderType flareType = ModRenderTypes.getAdditiveFlare();

        // Lighter mesh for translucent Fresnel atmosphere shells to maintain great depth & smooth FPS
        PlanetaryMeshCache.IcosphereMesh atmoSphere = PlanetaryMeshCache.getSphere(PlanetaryMeshCache.LOD_ULTRA);

        if (state == PlanetaryEntity.STATE_DETONATING) {
            float p = entity.getInterpolatedDetonationProgress(partialTick);

            if (p <= 0.24f) {
                // Stage 1: Violent implosion while shaking intensely and turning blinding pure white
                float imp = p / 0.24f;
                float shakeAmp = 0.28f + imp * 0.72f;
                poseStack.pushPose();
                poseStack.translate(
                        Mth.sin(time * 4.7f) * shakeAmp,
                        Mth.cos(time * 5.3f) * shakeAmp,
                        Mth.sin(time * 4.1f + 1.3f) * shakeAmp);

                // Smooth 14-ring exponential Gaussian white-gold collapsing glow
                poseStack.pushPose();
                tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
                poseStack.mulPose(tmpCamRot);
                PlanetaryMeshCache.emitExponentialGaussianHalo(buffers.getBuffer(flareType), poseStack.last().pose(),
                        radius * 0.85f, radius * 3.1f, 14, 60,
                        1.0f, Mth.lerp(imp, 0.78f, 1.0f), Mth.lerp(imp, 0.35f, 0.98f),
                        1.0f, Mth.lerp(imp, 0.28f, 0.92f), Mth.lerp(imp, 0.04f, 0.80f),
                        0.55f + 0.35f * imp, 4.5f);
                poseStack.popPose();

                poseStack.mulPose(Axis.YP.rotationDegrees(time * (1.2f + imp * 5.5f)));
                PoseStack.Pose pose = poseStack.last();
                Matrix4f mat = pose.pose();

                PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(plasmaEmissive), pose, mat, sphere,
                        radius, time, 0.018f + imp * 0.025f, 1.0f, 1.0f, 1.0f, 1.0f, 2.0f, time * 0.016f, time * 0.009f);
                // Rapidly whiten to blinding pure white
                PlanetaryMeshCache.emitFlareSphere(buffers.getBuffer(flareType), mat, atmoSphere,
                        radius * 1.015f, 1.0f, 0.98f, 0.94f, Mth.clamp(imp * 1.15f, 0.0f, 0.98f));

                poseStack.popPose();
            } else {
                // Stage 2: Violent sphere explosion to full radius (0.24 -> 0.62) then smooth fade-out (0.62 -> 1.0)
                float postP = (p - 0.24f) / 0.76f;
                float fadeOut = (p > 0.62f)
                        ? Mth.clamp(1.0f - (p - 0.62f) / 0.38f, 0.0f, 1.0f)
                        : 1.0f;
                float smoothFade = fadeOut * fadeOut;
                if (smoothFade <= 0.005f) return;

                // Smooth exponential Gaussian supernova glow enveloping the expanding sphere
                poseStack.pushPose();
                tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
                poseStack.mulPose(tmpCamRot);
                PlanetaryMeshCache.emitExponentialGaussianHalo(buffers.getBuffer(flareType), poseStack.last().pose(),
                        radius * 0.85f, radius * 2.15f, 14, 60,
                        1.0f, Mth.lerp(postP, 0.98f, 0.65f), Mth.lerp(postP, 0.92f, 0.22f),
                        1.0f, Mth.lerp(postP, 0.60f, 0.18f), Mth.lerp(postP, 0.18f, 0.02f),
                        0.62f * smoothFade, 4.8f);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.0f));
                PoseStack.Pose pose = poseStack.last();
                Matrix4f mat = pose.pose();

                // Violently expanding boiling plasma sphere fading out cleanly at full radius
                PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(plasmaEmissive), pose, mat, sphere,
                        radius, time, 0.022f, 1.0f, Mth.lerp(postP, 0.98f, 0.78f), Mth.lerp(postP, 0.92f, 0.40f),
                        0.92f * smoothFade, 1.8f, time * 0.018f, -time * 0.012f);

                float whiteHeat = Mth.clamp(1.0f - postP * 1.45f, 0.0f, 1.0f);
                if (whiteHeat > 0.02f) {
                    PlanetaryMeshCache.emitFlareSphere(buffers.getBuffer(flareType), mat, atmoSphere,
                            radius * 1.012f, 1.0f, 0.98f, 0.92f, whiteHeat * 0.82f * smoothFade);
                }

                PlanetaryMeshCache.emitSphere(buffers.getBuffer(veinsAdditive), pose, mat, atmoSphere,
                        radius * 1.022f, 1.0f * smoothFade, 0.92f * smoothFade, 0.65f * smoothFade,
                        0.90f * smoothFade, 2.0f, -time * 0.022f, time * 0.014f);
                poseStack.popPose();

                // Delicate feathered shockwave rings expanding with the blast
                VertexConsumer flare = buffers.getBuffer(flareType);
                Matrix4f ringMat = poseStack.last().pose();
                float shockR = radius * 1.15f;
                PlanetaryMeshCache.emitFlareRingXZ(flare, ringMat, shockR - 2.6f, shockR, 0f, 64,
                        1.0f, 0.68f, 0.22f, 0.0f, 0.58f * smoothFade);
                PlanetaryMeshCache.emitFlareRingXZ(flare, ringMat, shockR, shockR + 0.8f, 0.03f, 64,
                        1.0f, 0.96f, 0.85f, 0.65f * smoothFade, 0.0f);
            }
            return;
        }

        // =========================================================================
        // ACTIVE / CHARGING / FALLING WRATH-OF-THE-GODS SUN
        // =========================================================================

        // 1. 14-Ring Exponential Gaussian Additive Solar Atmosphere Halo
        //    Uses RENDERTYPE_LIGHTNING_SHADER -> ZERO alpha discard, ZERO pink cutout edge!
        float glowPulse = 1.0f + 0.025f * Mth.sin(time * 0.12f);
        poseStack.pushPose();
        tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
        poseStack.mulPose(tmpCamRot);
        PlanetaryMeshCache.emitExponentialGaussianHalo(buffers.getBuffer(flareType), poseStack.last().pose(),
                radius * 0.94f, radius * 2.65f * glowPulse, 14, 64,
                1.0f, 0.84f, 0.36f,   // Inner limb: bright radiant solar gold
                1.0f, 0.22f, 0.02f,   // Outer tail: deep fiery crimson-orange fading seamlessly to 0
                0.42f, 5.2f);
        poseStack.popPose();

        // 2. Boiling 3D Self-Luminous High-Contrast Solar Magma Core (512x512 bilinear)
        float spinDeg = time * 0.42f;
        float spinRad = (float) Math.toRadians(-spinDeg);
        // Rotate view vector into sphere's spinning local space for exact 3D Fresnel alignment
        float cosS = Mth.cos(spinRad), sinS = Mth.sin(spinRad);
        float localVx = viewX * cosS - viewZ * sinS;
        float localVz = viewX * sinS + viewZ * cosS;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Pass 1: Deep volcanic-crimson to incandescent-gold boiling plasma (true non-additive emissive!)
        PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(plasmaEmissive), pose, mat, sphere,
                radius, time, 0.012f, 1.0f, 1.0f, 1.0f, 1.0f, 2.0f, time * 0.0042f, time * 0.0020f);

        // Pass 2: Counter-scrolling convection magma layer (makes lava visibly churn and roll)
        PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(plasmaEmissive), pose, mat, atmoSphere,
                radius * 1.006f, time + 12.0f, 0.012f, 1.0f, 0.92f, 0.82f, 0.42f, 2.4f, -time * 0.0058f, time * 0.0034f);

        // Pass 3: Razor-sharp pure-additive incandescent magma cracks (HDR bloom ONLY along hot fissures!)
        float veinPulse = 0.84f + 0.16f * Mth.sin(time * 0.17f);
        PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(veinsAdditive), pose, mat, atmoSphere,
                radius * 1.012f, time, 0.013f, 1.0f * veinPulse, 0.88f * veinPulse, 0.58f * veinPulse,
                0.92f, 2.2f, time * 0.0072f, -time * 0.0046f);

        // Pass 4: True 3D Per-Vertex Fresnel Limb Blaze & Nested Volumetric Chromosphere Shells
        VertexConsumer flareVc = buffers.getBuffer(flareType);
        // Inner blinding golden-white rim hugging the star's 3D curvature
        PlanetaryMeshCache.emitFresnelShell(flareVc, mat, atmoSphere,
                radius * 1.018f, localVx, viewY, localVz,
                1.0f, 0.88f, 0.45f, 0.58f, 2.6f, false);
        // Mid fiery-orange 3D chromosphere volume (smoothly fades to 0 at silhouette edge!)
        PlanetaryMeshCache.emitFresnelShell(flareVc, mat, atmoSphere,
                radius * 1.075f, localVx, viewY, localVz,
                1.0f, 0.44f, 0.06f, 0.34f, 1.6f, true);
        // Outer deep crimson-orange volumetric solar atmosphere shell
        PlanetaryMeshCache.emitFresnelShell(flareVc, mat, atmoSphere,
                radius * 1.16f, localVx, viewY, localVz,
                1.0f, 0.24f, 0.02f, 0.18f, 1.2f, true);

        // Pass 5: 12 Animated 3D Looping Solar Prominence Plasma Arches erupting from the surface!
        PlanetaryMeshCache.emitSolarProminenceArches(flareVc, mat, radius, time, entity.getVisualSeed(), 1.0f);

        poseStack.popPose();
    }

    private void emitBillboardQuad(PoseStack poseStack, VertexConsumer vc, float halfSize,
                                   float r, float g, float b, float a) {
        emitRotatedBillboardQuad(poseStack, vc, halfSize, 0.0f, r, g, b, a);
    }

    private void emitRotatedBillboardQuad(PoseStack poseStack, VertexConsumer vc, float halfSize,
                                          float rollRad, float r, float g, float b, float a) {
        poseStack.pushPose();
        tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
        poseStack.mulPose(tmpCamRot);
        if (rollRad != 0.0f) {
            poseStack.mulPose(Axis.ZP.rotation(rollRad));
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        vc.addVertex(mat, -halfSize, -halfSize, 0f).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(mat,  halfSize, -halfSize, 0f).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(mat,  halfSize,  halfSize, 0f).setColor(r, g, b, a).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(mat, -halfSize,  halfSize, 0f).setColor(r, g, b, a).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        poseStack.popPose();
    }

    // -------------------------------------------------------------------------
    // 2. THE SATURN — Banded Amber Planet + Multi-Colored Gems + Sleek Rings + Ground Blast Rings
    // -------------------------------------------------------------------------

    private void renderSaturn(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                              PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                              float time, float partialTick, int state) {
        int ringCount = Math.max(1, entity.getRingCount());

        // Ground-snapped top-down concentric alternating explosion rings during detonation
        if (state == PlanetaryEntity.STATE_DETONATING) {
            float p = entity.getInterpolatedDetonationProgress(partialTick);
            float alpha = Mth.clamp(1.0f - p * 0.85f, 0.0f, 1.0f);
            float groundLocalY = (float) (entity.getGroundY() - entity.getY()) + 0.15f;
            VertexConsumer flare = buffers.getBuffer(ModRenderTypes.getAdditiveFlare());
            Matrix4f flatMat = poseStack.last().pose();

            for (int b = 1; b <= ringCount; b++) {
                float innerR = PlanetaryEntity.getSaturnRingInner(b);
                float outerR = PlanetaryEntity.getSaturnRingOuter(b);
                float flash = 0.65f + 0.35f * Mth.sin(time * 0.75f - b * 1.4f);
                PlanetaryMeshCache.emitFlareRingXZ(flare, flatMat, innerR, outerR, groundLocalY, 56,
                        1.0f * flash, 0.68f * flash, 0.16f * flash, alpha * 0.75f, alpha * 0.75f);
                PlanetaryMeshCache.emitFlareRingXZ(flare, flatMat, outerR - 0.35f, outerR + 0.15f, groundLocalY + 0.04f, 56,
                        1.0f, 0.96f, 0.78f, alpha * 0.95f, 0.0f);
            }
        }

        if (radius <= 0.12f) {
            return;
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(24.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 1.2f));

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Pass 1: Smooth latitude-banded amber/honey/bronze gas giant core
        PlanetaryMeshCache.emitBandedSphere(buffers.getBuffer(SOLID_WHITE), pose, mat, sphere,
                radius, 0.58f, 0.32f, 0.08f, 0.96f, 0.74f, 0.30f, 11.0f, 1.0f, 1.0f, 0f, 0f);

        // Pass 2: Soft swirling atmospheric wisps
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(TRANS_CLOUDS), pose, mat, sphere,
                radius * 1.010f, 1.0f, 0.84f, 0.45f, 0.48f, 2.0f, time * 0.004f, 0.0f);

        // Pass 3: 36 Multi-colored sparkling real gemstones (Ruby, Emerald, Sapphire, Amethyst, Diamond, Topaz)
        emitMulticoloredGemShines(buffers.getBuffer(EYES_WHITE), pose, mat, radius * 1.022f, time, entity.getVisualSeed());

        // Pass 4: 1..3 Sleek multi-layered planetary rings (soft gradient band + bright glowing edge rims)
        VertexConsumer ringVc = buffers.getBuffer(TRANS_WHITE);
        VertexConsumer flareVc = buffers.getBuffer(ModRenderTypes.getAdditiveFlare());
        for (int i = 0; i < ringCount; i++) {
            float inner = radius * (1.35f + i * 0.46f);
            float outer = inner + radius * 0.28f;
            float shade = 0.94f - i * 0.10f;
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(time * (1.6f - i * 0.4f)));
            PoseStack.Pose rPose = poseStack.last();
            Matrix4f rMat = rPose.pose();

            PlanetaryMeshCache.emitGradientRingXZ(ringVc, rPose, rMat, inner, outer, 0.0f, 52,
                    0.98f * shade, 0.76f * shade, 0.36f * shade, 0.76f);
            // Crisp inner & outer glowing highlight trim
            PlanetaryMeshCache.emitFlareRingXZ(flareVc, rMat, inner, inner + radius * 0.045f, 0.01f, 52,
                    1.0f, 0.90f, 0.62f, 0.65f, 0.0f);
            PlanetaryMeshCache.emitFlareRingXZ(flareVc, rMat, outer - radius * 0.045f, outer, 0.01f, 52,
                    1.0f, 0.85f, 0.50f, 0.0f, 0.55f);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private void emitMulticoloredGemShines(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                           float radius, float time, int seed) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        int glintCount = 36;

        for (int i = 0; i < glintCount; i++) {
            float hash = ((seed * 31 + i * 197) & 0xFFFF) / 65535.0f;
            float theta = (float) (i * 2.3999632 + hash * 6.283);
            float y = 1.0f - (2.0f * (i + 0.5f) / glintCount);
            float rAtY = (float) Math.sqrt(Math.max(0.0f, 1.0f - y * y));
            float nx = (float) Math.cos(theta) * rAtY;
            float nz = (float) Math.sin(theta) * rAtY;

            float twinkle = 0.25f + 0.75f * (float) Math.pow(Math.max(0.0f, Mth.sin(time * 0.28f + i * 1.9f)), 2);
            float size = radius * (0.040f + 0.048f * twinkle);

            float tx = -nz, ty = 0f, tz = nx;
            float tLen = (float) Math.sqrt(tx * tx + tz * tz);
            if (tLen < 1e-4f) { tx = 1f; tz = 0f; } else { tx /= tLen; tz /= tLen; }
            float bx = y * tz - nz * ty;
            float by = nz * tx - nx * tz;
            float bz = nx * ty - y * tx;

            float cx = nx * radius, cy = y * radius, cz = nz * radius;

            // Pick real gemstone color deterministically per gem
            float[] col = GEM_COLORS[Math.abs(seed + i) % GEM_COLORS.length];
            float r = col[0] * (0.45f + 0.55f * twinkle);
            float g = col[1] * (0.45f + 0.55f * twinkle);
            float b = col[2] * (0.45f + 0.55f * twinkle);

            vc.addVertex(mat, cx + tx * size, cy + ty * size, cz + tz * size).setColor(r, g, b, 1f).setUv(0.5f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
            vc.addVertex(mat, cx + bx * size, cy + by * size, cz + bz * size).setColor(r, g, b, 1f).setUv(1f, 0.5f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
            vc.addVertex(mat, cx - tx * size, cy - ty * size, cz - tz * size).setColor(r, g, b, 1f).setUv(0.5f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
            vc.addVertex(mat, cx - bx * size, cy - by * size, cz - bz * size).setColor(r, g, b, 1f).setUv(0f, 0.5f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
        }
    }

    // -------------------------------------------------------------------------
    // 3. THE FROST GIANT — Pure Crystalline Ice Sphere + Arctic Halo
    // -------------------------------------------------------------------------

    private void renderFrostGiant(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                                  PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                                  float time, int state) {
        if (radius <= 0.12f) return;

        // Soft camera-facing glacial aura
        poseStack.pushPose();
        tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
        poseStack.mulPose(tmpCamRot);
        PlanetaryMeshCache.emitRadialGlow(buffers.getBuffer(ModRenderTypes.getAdditiveFlare()),
                poseStack.last().pose(), radius * 0.94f, radius * 1.42f, 44,
                0.45f, 0.86f, 1.0f, 0.45f);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 1.0f));
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 0.05f) * 8.0f));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Pass 1: Banded glacial packed-ice core
        PlanetaryMeshCache.emitBandedSphere(buffers.getBuffer(SOLID_ICE), pose, mat, sphere,
                radius, 0.58f, 0.84f, 1.0f, 0.92f, 0.98f, 1.0f, 6.0f, 1.0f, 3.0f, 0f, 0f);

        // Pass 2: Shimmering blue-ice crystalline outer shell
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(TRANS_BLUE_ICE), pose, mat, sphere,
                radius * 1.018f, 0.72f, 0.94f, 1.0f, 0.62f, 2.6f, time * 0.004f, -time * 0.003f);

        // Pass 3: Glowing arctic frost-wind ribbons
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(EYES_STREAKS), pose, mat, sphere,
                radius * 1.036f, 0.62f, 0.92f, 1.0f, 0.62f, 2.2f, -time * 0.015f, time * 0.008f);

        poseStack.popPose();
    }

    // -------------------------------------------------------------------------
    // 4. THE VORTEX — BlackHoleRenderer-Grade Volumetric Disk + Inward Suction Visuals (No Magic Circle!)
    // -------------------------------------------------------------------------

    private void renderVortex(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                              PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                              float time, int state) {
        // Pass 1: Pitch-black event horizon (opaque, zero background bleed)
        PoseStack.Pose basePose = poseStack.last();
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(SOLID_BLACK), basePose, basePose.pose(), sphere,
                radius, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 0f, 0f);

        // Pass 2: 3D Noise-Warped Volumetric Accretion Disk (matching BlackHoleRenderer!)
        drawVolumetricAccretionDisk(poseStack, buffers, time, radius);

        // Pass 3: Crisp white-violet gravitational lensing rim facing camera
        poseStack.pushPose();
        tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
        poseStack.mulPose(tmpCamRot);
        VertexConsumer flare = buffers.getBuffer(ModRenderTypes.getAdditiveFlare());
        Matrix4f billMat = poseStack.last().pose();
        PlanetaryMeshCache.emitRadialGlow(flare, billMat, radius * 1.01f, radius * 1.38f, 48,
                0.78f, 0.32f, 1.0f, 0.62f);
        PlanetaryMeshCache.emitRadialGlow(flare, billMat, radius * 1.00f, radius * 1.12f, 48,
                1.0f, 0.92f, 1.0f, 0.85f);
        poseStack.popPose();

        // Pass 4: Pull indicators (replaces magic circle!) — inward-contracting suction rings + wind streaks
        if (state == PlanetaryEntity.STATE_PERSISTING) {
            float groundLocalY = (float) (entity.getGroundY() - entity.getY()) + 0.18f;
            VertexConsumer pullVc = buffers.getBuffer(ModRenderTypes.getAdditiveFlare());
            Matrix4f mat = poseStack.last().pose();

            // 4 continuously contracting gravity-pull rings across the 26-block pull zone
            for (int rIdx = 0; rIdx < 4; rIdx++) {
                float cycle = ((time * 0.028f) + rIdx * 0.25f) % 1.0f;
                float ringR = Mth.lerp(cycle, 26.0f, Math.max(2.0f, radius * 1.1f));
                float a = Mth.sin(cycle * Mth.PI) * 0.52f;
                PlanetaryMeshCache.emitFlareRingXZ(pullVc, mat, ringR - 0.85f, ringR, groundLocalY, 52,
                        0.68f, 0.20f, 1.0f, 0.0f, a);
                PlanetaryMeshCache.emitFlareRingXZ(pullVc, mat, ringR, ringR + 0.35f, groundLocalY, 52,
                        0.95f, 0.78f, 1.0f, a, 0.0f);
            }

            // 16 inward-rushing wind suction streaks hugging the arena
            int streaks = 16;
            for (int i = 0; i < streaks; i++) {
                float phase = ((time * 0.055f) + (i / (float) streaks)) % 1.0f;
                float headR = Mth.lerp(phase, 25.0f, radius * 1.05f);
                float tailR = headR + 4.5f;
                float angle = i * (float) (2.0 * Math.PI / streaks) + time * 0.015f;
                float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
                float px = -s * 0.15f, pz = c * 0.15f;
                float yOff = groundLocalY + 0.45f + (i % 3) * 0.85f;
                float a = Mth.sin(phase * Mth.PI) * 0.65f;

                pullVc.addVertex(mat, c * headR - px, yOff, s * headR - pz).setColor(0.92f, 0.72f, 1.0f, a);
                pullVc.addVertex(mat, c * headR + px, yOff, s * headR + pz).setColor(0.92f, 0.72f, 1.0f, a);
                pullVc.addVertex(mat, c * tailR + px * 0.2f, yOff + 0.25f, s * tailR + pz * 0.2f).setColor(0.45f, 0.08f, 0.75f, 0.0f);
                pullVc.addVertex(mat, c * tailR - px * 0.2f, yOff + 0.25f, s * tailR - pz * 0.2f).setColor(0.45f, 0.08f, 0.75f, 0.0f);
            }
        }
    }

    private void drawVolumetricAccretionDisk(PoseStack poseStack, MultiBufferSource buffers,
                                             float time, float coreRadius) {
        VertexConsumer vc = buffers.getBuffer(TRANS_ACCRETION);
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        for (int pass = 0; pass < 2; pass++) {
            for (int layer = 0; layer < 2; layer++) {
                float scaleMult = (pass == 0) ? (1.65f + layer * 0.55f) : (1.12f + layer * 0.24f);
                float rotSpeed = 2.6f / scaleMult;
                if (layer % 2 == 1) rotSpeed *= -0.55f;

                float layerTime = time * rotSpeed * 1.4f;
                float halfSize = coreRadius * scaleMult * 1.45f;

                poseStack.pushPose();
                if (pass == 0) {
                    poseStack.mulPose(Axis.XP.rotationDegrees(78f));
                } else {
                    tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
                    tmpCamRot.rotateY((float) Math.PI);
                    poseStack.mulPose(tmpCamRot);
                }
                poseStack.mulPose(Axis.ZP.rotationDegrees(layerTime * 16.0f));

                PoseStack.Pose p = poseStack.last();
                Matrix4f posM = p.pose();
                float step = (halfSize * 2.0f) / DISK_GRID;
                float uvStep = 1.0f / DISK_GRID;

                for (int x = 0; x <= DISK_GRID; x++) {
                    for (int y = 0; y <= DISK_GRID; y++) {
                        float vx = -halfSize + x * step;
                        float vy = -halfSize + y * step;
                        float ns = 0.14f / Math.max(1.0f, coreRadius * 0.25f);
                        float du = (float) FastNoise.fbm3D(vx * ns, layerTime * 0.04f, vy * ns, 2) * 0.04f;
                        float dv = (float) FastNoise.fbm3D(vx * ns, layerTime * 0.04f + 80f, vy * ns, 2) * 0.04f;
                        float dz = (float) FastNoise.fbm3D(vx * ns * 0.6f, layerTime * 0.06f, vy * ns * 0.6f, 2) * coreRadius * 0.35f;
                        diskWarps[x][y][0] = du;
                        diskWarps[x][y][1] = dv;
                        diskWarps[x][y][2] = dz;

                        float d = (float) Math.sqrt(vx * vx + vy * vy);
                        float a = 0.0f;
                        if (d >= coreRadius * 1.08f) {
                            float fade = d > halfSize * 0.5f
                                    ? Math.max(0.0f, 1.0f - (float) Math.pow((d - halfSize * 0.5f) / (halfSize * 0.5f), 2))
                                    : 1.0f;
                            a = fade * (0.92f - layer * 0.18f);
                        }
                        diskAlphas[x][y] = a;
                    }
                }

                for (int x = 0; x < DISK_GRID; x++) {
                    for (int y = 0; y < DISK_GRID; y++) {
                        float vx0 = -halfSize + x * step, vy0 = -halfSize + y * step;
                        float vx1 = vx0 + step, vy1 = vy0 + step;
                        float u0 = x * uvStep, v0 = y * uvStep, u1 = u0 + uvStep, v1 = v0 + uvStep;

                        float[] w00 = diskWarps[x][y], w10 = diskWarps[x + 1][y], w11 = diskWarps[x + 1][y + 1], w01 = diskWarps[x][y + 1];
                        float a00 = diskAlphas[x][y], a10 = diskAlphas[x + 1][y], a11 = diskAlphas[x + 1][y + 1], a01 = diskAlphas[x][y + 1];
                        if (a00 <= 0.005f && a10 <= 0.005f && a11 <= 0.005f && a01 <= 0.005f) continue;

                        vc.addVertex(posM, vx0, vy0, w00[2]).setColor(0.95f, 0.72f, 1.0f, a00).setUv(u0 + w00[0], v0 + w00[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, 1);
                        vc.addVertex(posM, vx0, vy1, w01[2]).setColor(0.95f, 0.72f, 1.0f, a01).setUv(u0 + w01[0], v1 + w01[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, 1);
                        vc.addVertex(posM, vx1, vy1, w11[2]).setColor(0.95f, 0.72f, 1.0f, a11).setUv(u1 + w11[0], v1 + w11[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, 1);
                        vc.addVertex(posM, vx1, vy0, w10[2]).setColor(0.95f, 0.72f, 1.0f, a10).setUv(u1 + w10[0], v0 + w10[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, 1);

                        vc.addVertex(posM, vx1, vy0, w10[2]).setColor(0.95f, 0.72f, 1.0f, a10).setUv(u1 + w10[0], v0 + w10[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, -1);
                        vc.addVertex(posM, vx1, vy1, w11[2]).setColor(0.95f, 0.72f, 1.0f, a11).setUv(u1 + w11[0], v1 + w11[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, -1);
                        vc.addVertex(posM, vx0, vy1, w01[2]).setColor(0.95f, 0.72f, 1.0f, a01).setUv(u0 + w01[0], v1 + w01[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, -1);
                        vc.addVertex(posM, vx0, vy0, w00[2]).setColor(0.95f, 0.72f, 1.0f, a00).setUv(u0 + w00[0], v0 + w00[1]).setOverlay(overlay).setLight(light).setNormal(p, 0, 0, -1);
                    }
                }
                poseStack.popPose();
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(PlanetaryEntity entity) {
        return TEX_WHITE;
    }
}
