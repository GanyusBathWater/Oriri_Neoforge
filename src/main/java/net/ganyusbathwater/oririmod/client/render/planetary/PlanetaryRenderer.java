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

    // Multi-colored real gemstone palette for Saturn (Ruby, Emerald, Sapphire, Amethyst, Diamond, Topaz, Aquamarine)
    private static final float[][] GEM_COLORS = {
            {1.00f, 0.14f, 0.24f}, // Ruby
            {0.14f, 0.96f, 0.44f}, // Emerald
            {0.18f, 0.52f, 1.00f}, // Sapphire
            {0.82f, 0.26f, 1.00f}, // Amethyst
            {0.84f, 0.98f, 1.00f}, // Diamond
            {1.00f, 0.80f, 0.18f}, // Topaz
            {0.18f, 0.94f, 0.88f}  // Aquamarine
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

        // Charging tremor + smooth feathered converging energy ribbons (Complementary-safe!)
        if (state == PlanetaryEntity.STATE_CHARGING) {
            float amp = 0.11f + 0.05f * Mth.sin(time * 0.42f);
            float sx = Mth.sin(time * 2.5f + entity.getVisualSeed()) * amp;
            float sy = Mth.cos(time * 3.1f + entity.getVisualSeed()) * amp;
            float sz = Mth.sin(time * 2.1f - entity.getVisualSeed()) * amp;
            poseStack.translate(sx, sy, sz);
            emitInwardChargeRibbons(
                    bufferSource.getBuffer(ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindStreak())),
                    poseStack.last(), poseStack.last().pose(), variant, time, entity.getVisualSeed());
        }

        switch (variant) {
            case SUN -> renderSun(entity, poseStack, bufferSource, sphere, radius, time, partialTick, state, vx, vy, vz);
            case SATURN -> renderSaturn(entity, poseStack, bufferSource, sphere, radius, time, partialTick, state, vx, vy, vz);
            case FROST_GIANT -> renderFrostGiant(entity, poseStack, bufferSource, sphere, radius, time, partialTick, state, vx, vy, vz);
            case VORTEX -> renderVortex(entity, poseStack, bufferSource, sphere, radius, time, partialTick, state);
        }

        // Smooth, delicate pre-impact ground air-push effect as the planet descends toward impact
        if (state == PlanetaryEntity.STATE_TRAVELING) {
            renderPreImpactGroundAirPush(entity, poseStack, bufferSource, radius, time);
        }

        poseStack.popPose();
    }

    /**
     * Renders soft, billowing, semi-transparent air-gust clouds sweeping smoothly outward across
     * the ground away from the impact site during the final seconds before crash.
     * Uses feathered {@code WIND_GUST} clouds with {@code entityTranslucent} — zero harsh geometric rings or scratch marks.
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
        float dy = (float) (entity.getGroundY() - entity.getY()) + 0.16f;
        float dz = (float) (entity.getTargetZ() - entity.getZ());

        poseStack.pushPose();
        poseStack.translate(dx, dy, dz);
        VertexConsumer vc = buffers.getBuffer(
                ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust()));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        float maxR = Math.max(14.0f, radius * 1.75f);

        // 22 soft, slowly billowing outward-rushing air/wind cloud sheets (weighty, smooth, organic)
        int puffs = 22;
        for (int i = 0; i < puffs; i++) {
            // Slower, weighty cadence so gusts roll out majestically rather than frantically flashing
            float speed = 0.011f + (i % 3) * 0.0025f + intensity * 0.008f;
            float phase = ((time * speed) + (i * 0.317f)) % 1.0f;
            float eased = 1.0f - (1.0f - phase) * (1.0f - phase);

            float fade = Mth.sin(phase * Mth.PI);
            float alpha = fade * fade * (0.09f + 0.15f * intensity);
            if (alpha <= 0.006f) continue;

            float angle = i * (float) (2.0 * Math.PI / puffs) + Mth.sin(i * 2.3f) * 0.18f;
            float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
            float tx = -s, tz = c; // tangential vector

            float dist = Mth.lerp(eased, 2.5f, maxR);
            // Soft, wide, billowing patch that grows gently and lifts slightly as it rushes outward
            float radialHalf = 1.6f + eased * 2.4f;
            float tangHalf = 2.0f + eased * 3.0f;
            float baseY = 0.08f + eased * (0.55f + intensity * 0.65f) + (i % 3) * 0.15f;
            float frontLift = 0.35f + eased * 0.55f;

            float rBack = dist - radialHalf;
            float rFront = dist + radialHalf;

            float x0 = c * rBack - tx * tangHalf, z0 = s * rBack - tz * tangHalf;
            float x1 = c * rBack + tx * tangHalf, z1 = s * rBack + tz * tangHalf;
            float x2 = c * rFront + tx * tangHalf, z2 = s * rFront + tz * tangHalf;
            float x3 = c * rFront - tx * tangHalf, z3 = s * rFront - tz * tangHalf;

            vc.addVertex(mat, x0, baseY, z0).setColor(0.92f, 0.96f, 1.0f, alpha).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, x1, baseY, z1).setColor(0.92f, 0.96f, 1.0f, alpha).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, x2, baseY + frontLift, z2).setColor(0.96f, 0.98f, 1.0f, alpha).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, x3, baseY + frontLift, z3).setColor(0.96f, 0.98f, 1.0f, alpha).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        }
        poseStack.popPose();
    }

    // -------------------------------------------------------------------------
    // Charging Inward Energy Ribbons (Feathered Translucent — Complementary-safe)
    // -------------------------------------------------------------------------

    private void emitInwardChargeRibbons(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                         PlanetaryVariant variant, float time, int seed) {
        float r, g, b;
        switch (variant) {
            case SUN -> { r = 1.0f; g = 0.56f; b = 0.14f; }
            case SATURN -> { r = 1.0f; g = 0.80f; b = 0.34f; }
            case FROST_GIANT -> { r = 0.62f; g = 0.92f; b = 1.0f; }
            default -> { r = 1.0f; g = 0.64f; b = 0.22f; } // Singularity warm accretion gold-orange
        }

        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        int count = 20;
        for (int i = 0; i < count; i++) {
            float phase = ((time * 0.055f) + (i / (float) count)) % 1.0f;
            float inv = 1.0f - phase;
            float distHead = 1.0f + inv * 15.0f;
            float distTail = distHead + 4.8f;

            float theta = i * 2.3999632f + (seed & 255) * 0.05f + time * 0.03f;
            float yDir = 1.0f - 2.0f * ((i + 0.5f) / count);
            float rPlane = (float) Math.sqrt(Math.max(0.0f, 1.0f - yDir * yDir));
            float dx = (float) Math.cos(theta) * rPlane;
            float dz = (float) Math.sin(theta) * rPlane;

            float px = -dz * 0.28f;
            float pz = dx * 0.28f;
            float alpha = Mth.sin(phase * Mth.PI) * 0.55f;

            float hx = dx * distHead, hy = yDir * distHead, hz = dz * distHead;
            float tx = dx * distTail, ty = yDir * distTail, tz = dz * distTail;

            vc.addVertex(mat, hx - px, hy, hz - pz).setColor(1.0f, 0.96f, 0.88f, alpha).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, hx + px, hy, hz + pz).setColor(1.0f, 0.96f, 0.88f, alpha).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, tx + px * 0.45f, ty, tz + pz * 0.45f).setColor(r, g, b, alpha * 0.45f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, tx - px * 0.45f, ty, tz - pz * 0.45f).setColor(r, g, b, alpha * 0.45f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        }
    }

    // -------------------------------------------------------------------------
    // 1. THE SUN — Wrath-of-the-Gods 512x512 Solid Boiling Lava Core
    //              + Turbulent Flame Shell + True 3D Volumetric Translucent Corona
    //              (100% Complementary-Safe: ZERO pink circle, ZERO white washout, ZERO sorting cracks)
    // -------------------------------------------------------------------------

    private void renderSun(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                           PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                           float time, float partialTick, int state,
                           float viewX, float viewY, float viewZ) {
        RenderType plasmaSolid = ModRenderTypes.getSmoothSolid(SolarProceduralTextures.getSolarPlasma());
        RenderType plasmaTrans = ModRenderTypes.getSmoothTranslucentCulled(SolarProceduralTextures.getSolarPlasma());
        RenderType convectionTrans = ModRenderTypes.getSmoothTranslucentCulled(SolarProceduralTextures.getSolarConvection());
        RenderType veinsAdditive = ModRenderTypes.getSmoothAdditive(SolarProceduralTextures.getSolarVeins());
        RenderType coronaTrans = ModRenderTypes.getSmoothTranslucentCulled(TEX_WHITE);

        PlanetaryMeshCache.IcosphereMesh atmoSphere = PlanetaryMeshCache.getSphere(PlanetaryMeshCache.LOD_ULTRA);

        if (state == PlanetaryEntity.STATE_DETONATING) {
            float p = entity.getInterpolatedDetonationProgress(partialTick);

            if (p <= 0.24f) {
                // Stage 1: Violent implosion while shaking intensely and turning almost pure white
                float imp = p / 0.24f;
                float shakeAmp = 0.28f + imp * 0.72f;
                poseStack.pushPose();
                poseStack.translate(
                        Mth.sin(time * 4.7f) * shakeAmp,
                        Mth.cos(time * 5.3f) * shakeAmp,
                        Mth.sin(time * 4.1f + 1.3f) * shakeAmp);

                float spinDeg = time * (1.2f + imp * 5.5f);
                float spinRad = (float) Math.toRadians(-spinDeg);
                float cosS = Mth.cos(spinRad), sinS = Mth.sin(spinRad);
                float lvx = viewX * cosS - viewZ * sinS;
                float lvz = viewX * sinS + viewZ * cosS;

                poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
                PoseStack.Pose pose = poseStack.last();
                Matrix4f mat = pose.pose();

                // Solid boiling core rapidly whitening to pure blinding white
                PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(plasmaSolid), pose, mat, sphere,
                        radius, time, 0.016f + imp * 0.022f, 1.0f, 1.0f, 1.0f, 1.0f, 2.0f, time * 0.016f, time * 0.009f);
                PlanetaryMeshCache.emitSphere(buffers.getBuffer(coronaTrans), pose, mat, atmoSphere,
                        radius * 1.012f, 1.0f, 0.99f, 0.96f, Mth.clamp(imp * 1.05f, 0.0f, 0.95f), 1.0f, 0f, 0f);

                // Intensifying 3D volumetric white-gold aura collapsing inward
                VertexConsumer coronaVc = buffers.getBuffer(coronaTrans);
                PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                        radius * 1.15f, lvx, viewY, lvz, 1.0f, 0.95f, 0.78f, 0.35f + 0.35f * imp, 2.4f, 1f, 0f, 0f);
                PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                        radius * 1.35f, lvx, viewY, lvz, 1.0f, 0.72f, 0.28f, 0.22f + 0.25f * imp, 3.0f, 1f, 0f, 0f);

                poseStack.popPose();
            } else {
                // Stage 2: Violent sphere explosion to full radius (0.24 -> 0.62) then smooth fade-out (0.62 -> 1.0)
                float postP = (p - 0.24f) / 0.76f;
                float fadeOut = (p > 0.62f)
                        ? Mth.clamp(1.0f - (p - 0.62f) / 0.38f, 0.0f, 1.0f)
                        : 1.0f;
                float smoothFade = fadeOut * fadeOut;
                if (smoothFade <= 0.005f) return;

                float spinDeg = time * 1.8f;
                float spinRad = (float) Math.toRadians(-spinDeg);
                float cosS = Mth.cos(spinRad), sinS = Mth.sin(spinRad);
                float lvx = viewX * cosS - viewZ * sinS;
                float lvz = viewX * sinS + viewZ * cosS;

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
                PoseStack.Pose pose = poseStack.last();
                Matrix4f mat = pose.pose();

                // Violently expanding boiling plasma sphere that fades cleanly out of existence
                PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(plasmaTrans), pose, mat, sphere,
                        radius, time, 0.020f,
                        1.0f, Mth.lerp(postP, 0.98f, 0.72f), Mth.lerp(postP, 0.92f, 0.30f),
                        0.92f * smoothFade, 1.8f, time * 0.018f, -time * 0.012f);

                float whiteHeat = Mth.clamp(1.0f - postP * 1.45f, 0.0f, 1.0f);
                if (whiteHeat > 0.02f) {
                    PlanetaryMeshCache.emitSphere(buffers.getBuffer(coronaTrans), pose, mat, atmoSphere,
                            radius * 1.012f, 1.0f, 0.98f, 0.92f, whiteHeat * 0.85f * smoothFade, 1.0f, 0f, 0f);
                }

                // Selective incandescent veins
                PlanetaryMeshCache.emitSphere(buffers.getBuffer(veinsAdditive), pose, mat, atmoSphere,
                        radius * 1.020f, 0.75f * smoothFade, 0.62f * smoothFade, 0.42f * smoothFade,
                        0.85f * smoothFade, 2.0f, -time * 0.020f, time * 0.014f);

                // Expanding 3D volumetric golden-orange supernova atmosphere fading smoothly to 0
                VertexConsumer coronaVc = buffers.getBuffer(coronaTrans);
                PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                        radius * 1.12f, lvx, viewY, lvz, 1.0f, 0.76f, 0.32f, 0.40f * smoothFade, 2.8f, 1f, 0f, 0f);
                PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                        radius * 1.26f, lvx, viewY, lvz, 1.0f, 0.36f, 0.06f, 0.22f * smoothFade, 3.4f, 1f, 0f, 0f);

                poseStack.popPose();
            }
            return;
        }

        // =========================================================================
        // ACTIVE / CHARGING / FALLING WRATH-OF-THE-GODS SUN
        // =========================================================================
        float spinDeg = time * 0.38f;
        float spinRad = (float) Math.toRadians(-spinDeg);
        float cosS = Mth.cos(spinRad), sinS = Mth.sin(spinRad);
        float localVx = viewX * cosS - viewZ * sinS;
        float localVz = viewX * sinS + viewZ * cosS;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Pass 1: 100% Opaque Solid Depth-Writing Boiling Lava Core (512x512 bilinear, ZERO cracks/sorting bugs!)
        PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(plasmaSolid), pose, mat, sphere,
                radius, time, 0.010f, 1.0f, 1.0f, 1.0f, 1.0f, 2.0f, time * 0.0040f, time * 0.0018f);

        // Pass 2: Counter-scrolling molten convection plasma layer (COLOR_WRITE only -> zero Z-fighting!)
        PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(convectionTrans), pose, mat, atmoSphere,
                radius * 1.008f, time + 14.0f, 0.011f, 1.0f, 0.88f, 0.72f, 0.46f, 2.4f, -time * 0.0062f, time * 0.0036f);

        // Pass 3: Controlled selective HDR magma cracks (pure-black background -> dark crusts stay deep & dramatic!)
        float veinPulse = 0.85f + 0.15f * Mth.sin(time * 0.16f);
        PlanetaryMeshCache.emitBoilingSphere(buffers.getBuffer(veinsAdditive), pose, mat, atmoSphere,
                radius * 1.015f, time, 0.012f, 0.72f * veinPulse, 0.56f * veinPulse, 0.34f * veinPulse,
                0.85f, 2.2f, time * 0.0075f, -time * 0.0045f);

        // Pass 4: Organic fiery solar flames licking softly around the 3D limb (replaces ugly white wire loops!)
        PlanetaryMeshCache.emitVolumetricCoronaShell(buffers.getBuffer(convectionTrans), pose, mat, atmoSphere,
                radius * 1.038f, localVx, viewY, localVz,
                1.0f, 0.58f, 0.12f, 0.52f, 1.8f, 2.8f, time * 0.011f, -time * 0.016f);

        // Pass 5: 4 Nested True 3D Spherical Volumetric Corona Shells (entityTranslucent -> ZERO hard pink circle,
        //         ZERO flat ground cutoff, smooth spherical fade to exact 0.000 from every camera angle!)
        float breathe = 1.0f + 0.02f * Mth.sin(time * 0.12f);
        VertexConsumer coronaVc = buffers.getBuffer(coronaTrans);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.055f * breathe, localVx, viewY, localVz,
                1.0f, 0.78f, 0.28f, 0.30f, 2.6f, 1.0f, 0f, 0f);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.125f * breathe, localVx, viewY, localVz,
                1.0f, 0.46f, 0.08f, 0.22f, 3.0f, 1.0f, 0f, 0f);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.22f * breathe, localVx, viewY, localVz,
                0.98f, 0.26f, 0.03f, 0.14f, 3.5f, 1.0f, 0f, 0f);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.35f * breathe, localVx, viewY, localVz,
                0.90f, 0.16f, 0.02f, 0.07f, 4.0f, 1.0f, 0f, 0f);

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
    // 2. THE SATURN — 512x512 Cassini Banded Amber Gas Giant + 48 Multi-Colored Gem Starbursts
    //                 + Multi-Ringlet Asteroid Belts + Exact-Match Ground Ring Blasts
    // -------------------------------------------------------------------------

    private void renderSaturn(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                              PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                              float time, float partialTick, int state,
                              float viewX, float viewY, float viewZ) {
        RenderType saturnSolid = ModRenderTypes.getSmoothSolid(SaturnProceduralTextures.getSurface());
        RenderType saturnDrift = ModRenderTypes.getSmoothTranslucentCulled(SaturnProceduralTextures.getSurface());
        RenderType saturnRingType = ModRenderTypes.getSmoothTranslucentDoubleSided(SaturnProceduralTextures.getRing());
        RenderType gemSparkleType = ModRenderTypes.getSmoothAdditive(SaturnProceduralTextures.getGemSparkle());
        RenderType coronaTrans = ModRenderTypes.getSmoothTranslucentCulled(TEX_WHITE);

        PlanetaryMeshCache.IcosphereMesh atmoSphere = PlanetaryMeshCache.getSphere(PlanetaryMeshCache.LOD_ULTRA);
        int ringCount = Math.max(1, entity.getRingCount());
        int detonatedWave = entity.getDetonatedWave();

        // Central impact shockwave burst (individual staggered random rings render via SaturnRingExplosionRenderer)
        if (state == PlanetaryEntity.STATE_DETONATING) {
            float centerAge = entity.getClientWaveAge(1, partialTick);
            if (centerAge >= 0.0f && centerAge < 22.0f) {
                double ex = Mth.lerp(partialTick, entity.xo, entity.getX());
                double ey = Mth.lerp(partialTick, entity.yo, entity.getY());
                double ez = Mth.lerp(partialTick, entity.zo, entity.getZ());
                float gx = (float) (entity.getTargetX() - ex);
                float gy = (float) (entity.getGroundY() - ey) + 0.14f;
                float gz = (float) (entity.getTargetZ() - ez);

                poseStack.pushPose();
                poseStack.translate(gx, gy, gz);
                PoseStack.Pose gPose = poseStack.last();
                Matrix4f gMat = gPose.pose();
                VertexConsumer ringVc = buffers.getBuffer(saturnRingType);

                float t = centerAge / 22.0f;
                float fade = (1.0f - t) * (1.0f - t);
                PlanetaryMeshCache.emitTexturedRingXZ(ringVc, gPose, gMat,
                        0.5f, PlanetaryEntity.SATURN_CENTER_RADIUS * (0.65f + 0.35f * t),
                        0.15f + t * 2.4f, 56, 3.0f, time * 0.03f,
                        1.0f, 0.82f, 0.35f, 0.85f * fade);
                poseStack.popPose();
            }
        }

        if (radius <= 0.10f) {
            return;
        }

        float shatterP = (state == PlanetaryEntity.STATE_DETONATING)
                ? entity.getInterpolatedShatterProgress(partialTick) : 0.0f;

        // Stage B of Finale (shatterP >= 0.36): Sphere has violently shattered into 3D amber & crystal shards!
        if (shatterP >= 0.36f) {
            float burstT = Mth.clamp((shatterP - 0.36f) / 0.64f, 0.0f, 1.0f);
            renderSaturnShatterBurst(poseStack, buffers, radius, burstT, time, entity.getVisualSeed(),
                    saturnSolid, gemSparkleType);
            return;
        }

        poseStack.pushPose();
        // Subtle tremor right as each ring detonates, escalating into violent pre-shatter shaking!
        if (state == PlanetaryEntity.STATE_DETONATING) {
            float sAmp = 0.0f;
            if (shatterP > 0.0f) {
                float preT = shatterP / 0.36f;
                sAmp = 0.18f + preT * 0.55f;
            } else if (detonatedWave > 0) {
                float latestAge = entity.getClientWaveAge(detonatedWave, partialTick);
                if (latestAge >= 0.0f && latestAge < 12.0f) {
                    sAmp = (1.0f - latestAge / 12.0f) * 0.35f;
                }
            }
            if (sAmp > 0.005f) {
                poseStack.translate(
                        Mth.sin(time * 4.5f) * sAmp,
                        Mth.cos(time * 5.2f) * sAmp,
                        Mth.sin(time * 3.9f + 1.0f) * sAmp);
            }
        }

        // Iconic 24-degree axial tilt + smooth rotation
        float tiltDeg = 24.0f;
        float spinDeg = time * 0.85f;
        poseStack.mulPose(Axis.ZP.rotationDegrees(tiltDeg));
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));

        // Transform view vector into Saturn's tilted, spinning local space for exact 3D Fresnel atmosphere
        float tiltRad = (float) Math.toRadians(-tiltDeg);
        float cosT = Mth.cos(tiltRad), sinT = Mth.sin(tiltRad);
        float tvx = viewX * cosT - viewY * sinT;
        float tvy = viewX * sinT + viewY * cosT;
        float spinRad = (float) Math.toRadians(-spinDeg);
        float cosS = Mth.cos(spinRad), sinS = Mth.sin(spinRad);
        float lvx = tvx * cosS - viewZ * sinS;
        float lvz = tvx * sinS + viewZ * cosS;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Pass 1: 100% Solid 512x512 Cassini-style banded amber gas giant (zero cracks, ultra detailed!)
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(saturnSolid), pose, mat, sphere,
                radius, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 0.0f, 0.0f);

        // Pass 2: Subtle counter-drifting upper atmospheric cloud shear (gives real gas-giant flow!)
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(saturnDrift), pose, mat, atmoSphere,
                radius * 1.005f, 1.0f, 0.94f, 0.82f, 0.24f, 1.0f, time * 0.0022f, 0.0f);

        // Pass 3: 48 Multi-colored crystalline gemstone starburst shines (Ruby, Emerald, Sapphire, Amethyst, Diamond, Topaz, Aquamarine)
        emitMulticoloredGemShines(buffers.getBuffer(gemSparkleType), pose, mat, radius * 1.016f, time, entity.getVisualSeed());

        // Pass 4: Whisper-soft 3D volumetric golden-amber atmospheric haze (Complementary-safe)
        VertexConsumer coronaVc = buffers.getBuffer(coronaTrans);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.045f, lvx, tvy, lvz, 1.0f, 0.82f, 0.42f, 0.22f, 2.8f, 1f, 0f, 0f);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.11f, lvx, tvy, lvz, 0.96f, 0.62f, 0.20f, 0.11f, 3.4f, 1f, 0f, 0f);

        // Pass 5: 1..3 Detailed Cassini Multi-Ringlet Asteroid Belts — ONLY rendered BEFORE impact!
        //         After Saturn crashes into the ground, only the fractured burning sphere remains.
        if (state != PlanetaryEntity.STATE_DETONATING) {
            VertexConsumer beltVc = buffers.getBuffer(saturnRingType);
            for (int i = 0; i < ringCount; i++) {
                float inner = radius * (1.30f + i * 0.46f);
                float outer = inner + radius * 0.34f;
                float shade = 0.96f - i * 0.08f;

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(time * (1.55f - i * 0.38f)));
                PoseStack.Pose rPose = poseStack.last();
                Matrix4f rMat = rPose.pose();

                PlanetaryMeshCache.emitTexturedRingXZ(beltVc, rPose, rMat,
                        inner, outer, 0.0f, 64, 2.0f, 0.0f,
                        1.0f * shade, 0.88f * shade, 0.68f * shade, 0.84f);
                poseStack.popPose();
            }
        }

        poseStack.popPose();

        // Pass 6 (Post-Impact ONLY): World-upright burning & cracked fracture overlay hugging the
        //         bottom hemisphere where Saturn slammed into the ground — intensifying right before shatter!
        if (state == PlanetaryEntity.STATE_DETONATING) {
            RenderType cracksTrans = ModRenderTypes.getSmoothTranslucentCulled(SaturnProceduralTextures.getImpactCracks());
            RenderType embersAdd = ModRenderTypes.getSmoothAdditive(SaturnProceduralTextures.getImpactEmbers());

            float preShatter = Mth.clamp(shatterP / 0.36f, 0.0f, 1.0f);
            float heatPulse = 0.82f + 0.18f * Mth.sin(time * 0.28f) + preShatter * 0.65f;
            if (detonatedWave > 0) {
                float wAge = entity.getClientWaveAge(detonatedWave, partialTick);
                if (wAge >= 0.0f && wAge < 12.0f) {
                    heatPulse += (1.0f - wAge / 12.0f) * 0.35f;
                }
            }

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees((entity.getVisualSeed() & 255) * 1.4f));
            PoseStack.Pose upPose = poseStack.last();
            Matrix4f upMat = upPose.pose();

            PlanetaryMeshCache.emitSphere(buffers.getBuffer(cracksTrans), upPose, upMat, atmoSphere,
                    radius * 1.008f, 1.0f, 1.0f, 1.0f, 0.95f, 1.0f, 0.0f, 0.0f);
            PlanetaryMeshCache.emitSphere(buffers.getBuffer(embersAdd), upPose, upMat, atmoSphere,
                    radius * 1.014f, 0.88f * heatPulse, 0.62f * heatPulse, 0.32f * heatPulse,
                    0.95f, 1.0f, 0.0f, 0.0f);

            // During critical pre-shatter buildup, cracks erupt across the upper half too!
            if (preShatter > 0.02f) {
                poseStack.mulPose(Axis.XP.rotationDegrees(180.0f));
                PoseStack.Pose flipPose = poseStack.last();
                Matrix4f flipMat = flipPose.pose();
                PlanetaryMeshCache.emitSphere(buffers.getBuffer(cracksTrans), flipPose, flipMat, atmoSphere,
                        radius * 1.010f, 1.0f, 1.0f, 1.0f, preShatter * 0.90f, 1.0f, 0.0f, 0.0f);
                PlanetaryMeshCache.emitSphere(buffers.getBuffer(embersAdd), flipPose, flipMat, atmoSphere,
                        radius * 1.016f, preShatter * 1.15f, preShatter * 0.85f, preShatter * 0.45f,
                        preShatter, 1.0f, 0.0f, 0.0f);
            }
            poseStack.popPose();
        }
    }

    /**
     * Climactic finale for Saturn: shatters the planted planet outward into 44 tumbling 3D amber
     * rock chunks, sparkling multi-colored gemstone shards, and a billowing golden dust wave!
     */
    private void renderSaturnShatterBurst(PoseStack poseStack, MultiBufferSource buffers,
                                          float radius, float burstT, float time, int seed,
                                          RenderType saturnSolid, RenderType gemSparkleType) {
        float fade = (1.0f - burstT) * (1.0f - burstT);
        if (fade <= 0.01f) return;

        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        // 1. Expanding golden-amber shockwave dust cloud from the shattered planet core
        VertexConsumer gustVc = buffers.getBuffer(
                ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust()));
        float cloudR = radius * (0.65f + burstT * 2.4f);
        poseStack.pushPose();
        tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
        poseStack.mulPose(tmpCamRot);
        PoseStack.Pose bPose = poseStack.last();
        Matrix4f bMat = bPose.pose();
        gustVc.addVertex(bMat, -cloudR, -cloudR, 0f).setColor(1.0f, 0.76f, 0.34f, fade * 0.62f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        gustVc.addVertex(bMat,  cloudR, -cloudR, 0f).setColor(1.0f, 0.76f, 0.34f, fade * 0.62f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        gustVc.addVertex(bMat,  cloudR,  cloudR, 0f).setColor(1.0f, 0.88f, 0.56f, fade * 0.62f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        gustVc.addVertex(bMat, -cloudR,  cloudR, 0f).setColor(1.0f, 0.88f, 0.56f, fade * 0.62f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        poseStack.popPose();

        // 2. 44 Tumbling 3D faceted amber chunks & sparkling gemstone shards flying outward with gravity
        VertexConsumer chunkVc = buffers.getBuffer(
                ModRenderTypes.getSmoothTranslucentCulled(SaturnProceduralTextures.getSurface()));
        VertexConsumer gemVc = buffers.getBuffer(gemSparkleType);

        int shardCount = 44;
        float easedOut = 1.0f - (1.0f - burstT) * (1.0f - burstT);
        for (int i = 0; i < shardCount; i++) {
            int h = seed * 31 + i * 7919;
            float y = 1.0f - 2.0f * ((i + 0.5f) / shardCount);
            // Bias slightly upward so shattered chunks erupt dramatically out of the ground crater
            float ny = Mth.clamp(y * 0.75f + 0.32f, -0.35f, 1.0f);
            float rY = (float) Math.sqrt(Math.max(0.05f, 1.0f - y * y));
            float theta = i * 2.3999632f + ((h & 255) * 0.025f);
            float nx = (float) Math.cos(theta) * rY;
            float nz = (float) Math.sin(theta) * rY;

            float speedMult = 0.75f + (((h >> 8) & 15) / 15.0f) * 1.15f;
            float dist = radius * 0.65f + easedOut * radius * 2.4f * speedMult;
            float gravityDrop = burstT * burstT * 4.8f;

            float px = nx * dist;
            float py = ny * dist - gravityDrop;
            float pz = nz * dist;

            float shardScale = radius * (0.11f + (((h >> 12) & 7) / 7.0f) * 0.14f) * (1.0f - burstT * 0.72f);
            if (shardScale <= 0.04f) continue;

            poseStack.pushPose();
            poseStack.translate(px, py, pz);
            float spin = (time * (6.0f + (i % 7) * 2.2f)) + (h & 255);
            poseStack.mulPose(Axis.YP.rotationDegrees(spin));
            poseStack.mulPose(Axis.XP.rotationDegrees(spin * 0.73f));

            PoseStack.Pose sPose = poseStack.last();
            Matrix4f sMat = sPose.pose();

            // Faceted 3D amber crystal octahedron shard (zero allocation, crisp 3D depth)
            emitCrystalShard(chunkVc, sPose, sMat, shardScale, shardScale * 1.55f, fade);

            // Multi-colored gem sparkle attached to every second flying shard!
            if (i % 2 == 0) {
                float[] col = GEM_COLORS[Math.abs(seed + i) % GEM_COLORS.length];
                float gs = shardScale * 1.65f;
                poseStack.pushPose();
                tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
                poseStack.mulPose(tmpCamRot);
                PoseStack.Pose gPose = poseStack.last();
                Matrix4f gMat = gPose.pose();
                gemVc.addVertex(gMat, -gs, -gs, 0f).setColor(col[0] * fade, col[1] * fade, col[2] * fade, 1f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                gemVc.addVertex(gMat,  gs, -gs, 0f).setColor(col[0] * fade, col[1] * fade, col[2] * fade, 1f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                gemVc.addVertex(gMat,  gs,  gs, 0f).setColor(col[0] * fade, col[1] * fade, col[2] * fade, 1f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                gemVc.addVertex(gMat, -gs,  gs, 0f).setColor(col[0] * fade, col[1] * fade, col[2] * fade, 1f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                poseStack.popPose();
            }

            poseStack.popPose();
        }
    }

    private static void emitCrystalShard(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                         float w, float h, float alpha) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        // 8-faced elongated 3D crystal octahedron (top & bottom 4-sided pyramids)
        float[][] ring = {{w, 0}, {0, w}, {-w, 0}, {0, -w}};
        for (int i = 0; i < 4; i++) {
            float x0 = ring[i][0], z0 = ring[i][1];
            float x1 = ring[(i + 1) & 3][0], z1 = ring[(i + 1) & 3][1];
            float shade = (i % 2 == 0) ? 1.0f : 0.80f;
            // Upper pyramid face
            vc.addVertex(mat, 0f, h, 0f).setColor(shade, shade * 0.92f, shade * 0.78f, alpha).setUv(0.5f, 0.2f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(mat, x0, 0f, z0).setColor(shade, shade * 0.92f, shade * 0.78f, alpha).setUv(0.2f, 0.5f).setOverlay(overlay).setLight(light).setNormal(pose, x0, 0.4f, z0);
            vc.addVertex(mat, x1, 0f, z1).setColor(shade, shade * 0.92f, shade * 0.78f, alpha).setUv(0.8f, 0.5f).setOverlay(overlay).setLight(light).setNormal(pose, x1, 0.4f, z1);
            vc.addVertex(mat, 0f, h, 0f).setColor(shade, shade * 0.92f, shade * 0.78f, alpha).setUv(0.5f, 0.2f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            // Lower pyramid face
            vc.addVertex(mat, 0f, -h, 0f).setColor(shade * 0.75f, shade * 0.65f, shade * 0.50f, alpha).setUv(0.5f, 0.8f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
            vc.addVertex(mat, x1, 0f, z1).setColor(shade * 0.75f, shade * 0.65f, shade * 0.50f, alpha).setUv(0.8f, 0.5f).setOverlay(overlay).setLight(light).setNormal(pose, x1, -0.4f, z1);
            vc.addVertex(mat, x0, 0f, z0).setColor(shade * 0.75f, shade * 0.65f, shade * 0.50f, alpha).setUv(0.2f, 0.5f).setOverlay(overlay).setLight(light).setNormal(pose, x0, -0.4f, z0);
            vc.addVertex(mat, 0f, -h, 0f).setColor(shade * 0.75f, shade * 0.65f, shade * 0.50f, alpha).setUv(0.5f, 0.8f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        }
    }

    private void emitRingExplosionPlumes(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                         float innerR, float outerR, float t, float fade) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float midR = (innerR + outerR) * 0.5f;
        float bandHalf = (outerR - innerR) * 0.5f;
        int count = Math.max(18, (int) (midR * 1.4f));
        float eased = 1.0f - (1.0f - t) * (1.0f - t);

        for (int i = 0; i < count; i++) {
            float angle = (float) (2.0 * Math.PI * i / count);
            float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
            float tx = -s, tz = c;

            float cx = c * midR;
            float cz = s * midR;
            float h = 1.6f + eased * 4.2f;
            float w = bandHalf * (0.95f + eased * 0.35f);
            float a = fade * 0.68f;

            // Vertical fiery billowing cloud wall rising cleanly inside the exact donut ring
            vc.addVertex(mat, cx - tx * w, 0.05f, cz - tz * w).setColor(1.0f, 0.58f, 0.12f, a).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
            vc.addVertex(mat, cx + tx * w, 0.05f, cz + tz * w).setColor(1.0f, 0.58f, 0.12f, a).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
            vc.addVertex(mat, cx + tx * w, h, cz + tz * w).setColor(1.0f, 0.90f, 0.48f, a * 0.8f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
            vc.addVertex(mat, cx - tx * w, h, cz - tz * w).setColor(1.0f, 0.90f, 0.48f, a * 0.8f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, s);
        }
    }

    private void emitMulticoloredGemShines(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                           float radius, float time, int seed) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        int glintCount = 48;

        for (int i = 0; i < glintCount; i++) {
            float hash = ((seed * 31 + i * 197) & 0xFFFF) / 65535.0f;
            float theta = (float) (i * 2.3999632 + hash * 6.283);
            float y = 1.0f - (2.0f * (i + 0.5f) / glintCount);
            float rAtY = (float) Math.sqrt(Math.max(0.0f, 1.0f - y * y));
            float nx = (float) Math.cos(theta) * rAtY;
            float nz = (float) Math.sin(theta) * rAtY;

            // Crisp jewel-like scintillation twinkle (brief brilliant glints as facets catch light!)
            float wave = 0.5f + 0.5f * Mth.sin(time * 0.22f + i * 2.3f);
            float twinkle = 0.20f + 0.80f * (wave * wave * wave);
            float size = radius * (0.065f + 0.075f * twinkle);

            float tx = -nz, ty = 0f, tz = nx;
            float tLen = (float) Math.sqrt(tx * tx + tz * tz);
            if (tLen < 1e-4f) { tx = 1f; tz = 0f; } else { tx /= tLen; tz /= tLen; }
            float bx = y * tz - nz * ty;
            float by = nz * tx - nx * tz;
            float bz = nx * ty - y * tx;

            float cx = nx * radius, cy = y * radius, cz = nz * radius;

            float[] col = GEM_COLORS[Math.abs(seed + i) % GEM_COLORS.length];
            float intensity = 0.35f + 0.65f * twinkle;
            float r = col[0] * intensity;
            float g = col[1] * intensity;
            float b = col[2] * intensity;

            // Full quad mapped to the 128x128 crystalline 8-point starburst texture!
            vc.addVertex(mat, cx - tx * size - bx * size, cy - ty * size - by * size, cz - tz * size - bz * size)
                    .setColor(r, g, b, 1f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
            vc.addVertex(mat, cx + tx * size - bx * size, cy + ty * size - by * size, cz + tz * size - bz * size)
                    .setColor(r, g, b, 1f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
            vc.addVertex(mat, cx + tx * size + bx * size, cy + ty * size + by * size, cz + tz * size + bz * size)
                    .setColor(r, g, b, 1f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
            vc.addVertex(mat, cx - tx * size + bx * size, cy - ty * size + by * size, cz - tz * size + bz * size)
                    .setColor(r, g, b, 1f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, nx, y, nz);
        }
    }

    // -------------------------------------------------------------------------
    // 3. THE FROST GIANT — 512x512 Pure Crystalline Glacial Ice World + Frost Winds
    //                      + 3D Arctic Mist Shells + Impact Cracks + Glacial Shatter Finale
    // -------------------------------------------------------------------------

    private void renderFrostGiant(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                                  PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                                  float time, float partialTick, int state,
                                  float viewX, float viewY, float viewZ) {
        if (radius <= 0.10f) return;

        RenderType frostSolid = ModRenderTypes.getSmoothSolid(FrostProceduralTextures.getSurface());
        RenderType frostWind = ModRenderTypes.getSmoothTranslucentCulled(FrostProceduralTextures.getWind());
        RenderType frostVeins = ModRenderTypes.getSmoothAdditive(FrostProceduralTextures.getVeins());
        RenderType coronaTrans = ModRenderTypes.getSmoothTranslucentCulled(TEX_WHITE);
        PlanetaryMeshCache.IcosphereMesh atmoSphere = PlanetaryMeshCache.getSphere(PlanetaryMeshCache.LOD_ULTRA);

        float shatterP = (state == PlanetaryEntity.STATE_DETONATING)
                ? entity.getInterpolatedShatterProgress(partialTick) : 0.0f;

        // Stage B of Finale (shatterP >= 0.36): Shatters into 44 tumbling pure-ice crystal shards + freezing mist!
        if (shatterP >= 0.36f) {
            float burstT = Mth.clamp((shatterP - 0.36f) / 0.64f, 0.0f, 1.0f);
            renderFrostShatterBurst(poseStack, buffers, radius, burstT, time, entity.getVisualSeed());
            return;
        }

        int detonatedWave = entity.getDetonatedWave();
        poseStack.pushPose();

        // Tremor on each star-pattern wave launch & violent pre-shatter shaking!
        if (state == PlanetaryEntity.STATE_DETONATING) {
            float sAmp = 0.0f;
            if (shatterP > 0.0f) {
                float preT = shatterP / 0.36f;
                sAmp = 0.18f + preT * 0.58f;
            } else if (detonatedWave > 0) {
                float latestAge = entity.getClientWaveAge(detonatedWave, partialTick);
                if (latestAge >= 0.0f && latestAge < 12.0f) {
                    sAmp = (1.0f - latestAge / 12.0f) * 0.32f;
                }
            }
            if (sAmp > 0.005f) {
                poseStack.translate(
                        Mth.sin(time * 4.6f) * sAmp,
                        Mth.cos(time * 5.3f) * sAmp,
                        Mth.sin(time * 3.8f + 1.2f) * sAmp);
            }
        }

        float spinDeg = time * 0.65f;
        float spinRad = (float) Math.toRadians(-spinDeg);
        float cosS = Mth.cos(spinRad), sinS = Mth.sin(spinRad);
        float lvx = viewX * cosS - viewZ * sinS;
        float lvz = viewX * sinS + viewZ * cosS;

        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Pass 1: 100% Opaque 512x512 Pure Crystalline Glacier Core (zero cracks/Z-fighting!)
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(frostSolid), pose, mat, sphere,
                radius, 1.0f, 1.0f, 1.0f, 1.0f, 1.6f, 0.0f, 0.0f);

        // Pass 2: Counter-scrolling swirling arctic frost-wind layer around the frozen surface
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(frostWind), pose, mat, atmoSphere,
                radius * 1.008f, 0.88f, 0.97f, 1.0f, 0.56f, 1.8f, -time * 0.0075f, time * 0.0032f);

        // Pass 3: Controlled selective electric-cyan crystalline fault shimmer (HDR under Complementary)
        float shimmer = 0.80f + 0.20f * Mth.sin(time * 0.16f);
        PlanetaryMeshCache.emitSphere(buffers.getBuffer(frostVeins), pose, mat, atmoSphere,
                radius * 1.014f, 0.52f * shimmer, 0.82f * shimmer, 0.95f * shimmer,
                0.85f, 1.8f, time * 0.003f, -time * 0.002f);

        // Pass 4: 3 Nested True 3D Volumetric Arctic Mist / Chill Aura Shells (Complementary-safe!)
        float breathe = 1.0f + 0.02f * Mth.sin(time * 0.11f);
        VertexConsumer coronaVc = buffers.getBuffer(coronaTrans);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.050f * breathe, lvx, viewY, lvz, 0.78f, 0.96f, 1.0f, 0.28f, 2.6f, 1f, 0f, 0f);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.125f * breathe, lvx, viewY, lvz, 0.42f, 0.82f, 1.0f, 0.18f, 3.1f, 1f, 0f, 0f);
        PlanetaryMeshCache.emitVolumetricCoronaShell(coronaVc, pose, mat, atmoSphere,
                radius * 1.240f * breathe, lvx, viewY, lvz, 0.22f, 0.62f, 0.98f, 0.09f, 3.6f, 1f, 0f, 0f);

        poseStack.popPose();

        // Pass 5 (Post-Impact ONLY): World-upright bottom-hemisphere shattered glacial fracture overlay!
        if (state == PlanetaryEntity.STATE_DETONATING) {
            RenderType cracksTrans = ModRenderTypes.getSmoothTranslucentCulled(FrostProceduralTextures.getImpactCracks());
            RenderType glowAdd = ModRenderTypes.getSmoothAdditive(FrostProceduralTextures.getImpactGlow());

            float preShatter = Mth.clamp(shatterP / 0.36f, 0.0f, 1.0f);
            float frostPulse = 0.78f + 0.22f * Mth.sin(time * 0.25f) + preShatter * 0.65f;
            if (detonatedWave > 0) {
                float wAge = entity.getClientWaveAge(detonatedWave, partialTick);
                if (wAge >= 0.0f && wAge < 12.0f) {
                    frostPulse += (1.0f - wAge / 12.0f) * 0.35f;
                }
            }

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees((entity.getVisualSeed() & 255) * 1.4f));
            PoseStack.Pose upPose = poseStack.last();
            Matrix4f upMat = upPose.pose();

            PlanetaryMeshCache.emitSphere(buffers.getBuffer(cracksTrans), upPose, upMat, atmoSphere,
                    radius * 1.008f, 1.0f, 1.0f, 1.0f, 0.94f, 1.0f, 0.0f, 0.0f);
            PlanetaryMeshCache.emitSphere(buffers.getBuffer(glowAdd), upPose, upMat, atmoSphere,
                    radius * 1.015f, 0.50f * frostPulse, 0.85f * frostPulse, 1.0f * frostPulse,
                    0.92f, 1.0f, 0.0f, 0.0f);

            // During pre-shatter buildup, glacial fracture veins spiderweb across the upper hemisphere too!
            if (preShatter > 0.02f) {
                poseStack.mulPose(Axis.XP.rotationDegrees(180.0f));
                PoseStack.Pose flipPose = poseStack.last();
                Matrix4f flipMat = flipPose.pose();
                PlanetaryMeshCache.emitSphere(buffers.getBuffer(cracksTrans), flipPose, flipMat, atmoSphere,
                        radius * 1.010f, 1.0f, 1.0f, 1.0f, preShatter * 0.90f, 1.0f, 0.0f, 0.0f);
                PlanetaryMeshCache.emitSphere(buffers.getBuffer(glowAdd), flipPose, flipMat, atmoSphere,
                        radius * 1.017f, preShatter * 0.72f, preShatter * 0.96f, preShatter * 1.15f,
                        preShatter, 1.0f, 0.0f, 0.0f);
            }
            poseStack.popPose();
        }
    }

    /**
     * Climactic Glacial Shatter Burst for Frost Giant: shatters outward into 44 tumbling 3D pure-ice
     * crystal shards, sparkling frost glints, and an expanding freezing blizzard mist cloud!
     */
    private void renderFrostShatterBurst(PoseStack poseStack, MultiBufferSource buffers,
                                         float radius, float burstT, float time, int seed) {
        float fade = (1.0f - burstT) * (1.0f - burstT);
        if (fade <= 0.01f) return;

        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        // 1. Expanding freezing mist cloud bursting from the shattered glacier core
        VertexConsumer mistVc = buffers.getBuffer(
                ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust()));
        float cloudR = radius * (0.75f + burstT * 2.5f);
        poseStack.pushPose();
        tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
        poseStack.mulPose(tmpCamRot);
        PoseStack.Pose bPose = poseStack.last();
        Matrix4f bMat = bPose.pose();
        mistVc.addVertex(bMat, -cloudR, -cloudR, 0f).setColor(0.68f, 0.92f, 1.0f, fade * 0.60f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        mistVc.addVertex(bMat,  cloudR, -cloudR, 0f).setColor(0.68f, 0.92f, 1.0f, fade * 0.60f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        mistVc.addVertex(bMat,  cloudR,  cloudR, 0f).setColor(0.88f, 0.98f, 1.0f, fade * 0.60f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        mistVc.addVertex(bMat, -cloudR,  cloudR, 0f).setColor(0.88f, 0.98f, 1.0f, fade * 0.60f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
        poseStack.popPose();

        // 2. 44 Tumbling 3D pure-ice crystalline shards + frost sparkles flying outward with gravity
        VertexConsumer shardVc = buffers.getBuffer(
                ModRenderTypes.getSmoothTranslucentCulled(FrostProceduralTextures.getSurface()));
        VertexConsumer glintVc = buffers.getBuffer(
                ModRenderTypes.getSmoothAdditive(SaturnProceduralTextures.getGemSparkle()));

        int shardCount = 44;
        float easedOut = 1.0f - (1.0f - burstT) * (1.0f - burstT);
        for (int i = 0; i < shardCount; i++) {
            int h = seed * 37 + i * 7919;
            float y = 1.0f - 2.0f * ((i + 0.5f) / shardCount);
            float ny = Mth.clamp(y * 0.75f + 0.34f, -0.30f, 1.0f);
            float rY = (float) Math.sqrt(Math.max(0.05f, 1.0f - y * y));
            float theta = i * 2.3999632f + ((h & 255) * 0.025f);
            float nx = (float) Math.cos(theta) * rY;
            float nz = (float) Math.sin(theta) * rY;

            float speedMult = 0.75f + (((h >> 8) & 15) / 15.0f) * 1.15f;
            float dist = radius * 0.65f + easedOut * radius * 2.5f * speedMult;
            float gravityDrop = burstT * burstT * 4.8f;

            float shardScale = radius * (0.11f + (((h >> 12) & 7) / 7.0f) * 0.15f) * (1.0f - burstT * 0.70f);
            if (shardScale <= 0.04f) continue;

            poseStack.pushPose();
            poseStack.translate(nx * dist, ny * dist - gravityDrop, nz * dist);
            float spin = (time * (6.2f + (i % 7) * 2.3f)) + (h & 255);
            poseStack.mulPose(Axis.YP.rotationDegrees(spin));
            poseStack.mulPose(Axis.XP.rotationDegrees(spin * 0.71f));

            PoseStack.Pose sPose = poseStack.last();
            Matrix4f sMat = sPose.pose();
            emitCrystalShard(shardVc, sPose, sMat, shardScale * 0.85f, shardScale * 1.95f, fade);

            if (i % 2 == 0) {
                float gs = shardScale * 1.55f;
                poseStack.pushPose();
                tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
                poseStack.mulPose(tmpCamRot);
                PoseStack.Pose gPose = poseStack.last();
                Matrix4f gMat = gPose.pose();
                glintVc.addVertex(gMat, -gs, -gs, 0f).setColor(0.55f * fade, 0.92f * fade, 1.0f * fade, 1f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                glintVc.addVertex(gMat,  gs, -gs, 0f).setColor(0.55f * fade, 0.92f * fade, 1.0f * fade, 1f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                glintVc.addVertex(gMat,  gs,  gs, 0f).setColor(0.55f * fade, 0.92f * fade, 1.0f * fade, 1f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                glintVc.addVertex(gMat, -gs,  gs, 0f).setColor(0.55f * fade, 0.92f * fade, 1.0f * fade, 1f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(gPose, 0, 0, 1);
                poseStack.popPose();
            }

            poseStack.popPose();
        }
    }

    // -------------------------------------------------------------------------
    // 4. THE VORTEX — Core rendered by SingularityEntityRendererPass (Full Ray-Traced
    //                 Geodesic Gravitational-Lensing Black Hole Shader!)
    //                 Here we render ONLY the refurbished organic spiral suction air/dust vortex!
    // -------------------------------------------------------------------------

    private void renderVortex(PlanetaryEntity entity, PoseStack poseStack, MultiBufferSource buffers,
                              PlanetaryMeshCache.IcosphereMesh sphere, float radius,
                              float time, float partialTick, int state) {
        // The event horizon, gravitational lensing, photon ring, and relativistic accretion disk
        // are rendered at full native resolution by SingularityEntityRendererPass!
        if (state != PlanetaryEntity.STATE_PERSISTING) {
            return;
        }

        float groundLocalY = (float) (entity.getGroundY() - entity.getY()) + 0.20f;
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        float sp = entity.getInterpolatedShatterProgress(partialTick);

        // Stage 2 of Finale (sp >= 0.50): Relativistic Hawking Shockwave Ring & Outward Burst!
        if (sp >= 0.50f) {
            float burst = (sp - 0.50f) / 0.50f;
            float eased = 1.0f - (1.0f - burst) * (1.0f - burst);
            float fade = (1.0f - burst) * (1.0f - burst);
            if (fade <= 0.01f) return;

            // 1. Massive expanding golden-white relativistic blast ring sweeping across the tripled arena
            VertexConsumer ringVc = buffers.getBuffer(
                    ModRenderTypes.getSmoothTranslucentDoubleSided(SaturnProceduralTextures.getRing()));
            float outerR = 3.5f + eased * 72.0f;
            float innerR = Math.max(0.4f, outerR - (10.0f - burst * 3.5f));
            PlanetaryMeshCache.emitTexturedRingXZ(ringVc, pose, mat,
                    innerR, outerR, 0.0f, 64, 3.0f, time * 0.05f,
                    1.0f, 0.84f, 0.45f, 0.88f * fade);
            PlanetaryMeshCache.emitTexturedRingXZ(ringVc, pose, mat,
                    innerR * 0.9f, outerR * 1.08f, groundLocalY, 64, 3.0f, -time * 0.04f,
                    1.0f, 0.62f, 0.20f, 0.72f * fade);

            // 2. Blinding Hawking star-flash at the collapsing core
            float flashSize = (3.5f + eased * 12.0f) * (1.0f - burst * 0.4f);
            poseStack.pushPose();
            tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
            poseStack.mulPose(tmpCamRot);
            PoseStack.Pose bPose = poseStack.last();
            Matrix4f bMat = bPose.pose();
            VertexConsumer starVc = buffers.getBuffer(
                    ModRenderTypes.getSmoothAdditive(SaturnProceduralTextures.getGemSparkle()));
            starVc.addVertex(bMat, -flashSize, -flashSize, 0f).setColor(1.0f * fade, 0.88f * fade, 0.58f * fade, 1f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            starVc.addVertex(bMat,  flashSize, -flashSize, 0f).setColor(1.0f * fade, 0.88f * fade, 0.58f * fade, 1f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            starVc.addVertex(bMat,  flashSize,  flashSize, 0f).setColor(1.0f * fade, 0.88f * fade, 0.58f * fade, 1f).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            starVc.addVertex(bMat, -flashSize,  flashSize, 0f).setColor(1.0f * fade, 0.88f * fade, 0.58f * fade, 1f).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(bPose, 0, 0, 1);
            poseStack.popPose();

            // 3. Outward-expanding billowing golden-ash dust wave across the tripled arena
            VertexConsumer gustVc = buffers.getBuffer(
                    ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust()));
            int puffs = 24;
            for (int i = 0; i < puffs; i++) {
                float ang = i * (float) (2.0 * Math.PI / puffs);
                float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);
                float tx = -sn, tz = c;
                float dist = 3.0f + eased * 64.0f;
                float hw = 3.6f + eased * 4.5f;
                float y0 = groundLocalY + 0.1f;
                float y1 = groundLocalY + 1.8f + eased * 2.4f;
                float a = fade * 0.45f;
                gustVc.addVertex(mat, c * dist - tx * hw, y0, sn * dist - tz * hw).setColor(1.0f, 0.72f, 0.34f, a).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, sn);
                gustVc.addVertex(mat, c * dist + tx * hw, y0, sn * dist + tz * hw).setColor(1.0f, 0.72f, 0.34f, a).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, sn);
                gustVc.addVertex(mat, c * dist + tx * hw, y1, sn * dist + tz * hw).setColor(0.95f, 0.88f, 0.72f, a * 0.8f).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, sn);
                gustVc.addVertex(mat, c * dist - tx * hw, y1, sn * dist - tz * hw).setColor(0.95f, 0.88f, 0.72f, a * 0.8f).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, c, 0, sn);
            }
            return;
        }

        // Surge suction intensity & speed right before the collapse pop!
        float collapseSurge = (sp > 0.0f) ? (1.0f + (sp / 0.50f) * 1.15f) : 1.0f;

        // 1. 40 Curved Logarithmic-Spiral Air-Suction Streamlines whipping across the tripled 78b visual radius!
        VertexConsumer streakVc = buffers.getBuffer(
                ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindStreak()));

        int spirals = 40;
        int segs = 14;
        float maxR = 78.0f;
        float minR = Math.max(1.2f, radius * 0.55f);

        for (int s = 0; s < spirals; s++) {
            float speed = (0.017f + (s % 4) * 0.0045f) * collapseSurge;
            float phase = ((time * speed) + (s * 0.293f)) % 1.0f;
            float ribbonFade = Mth.sin(phase * Mth.PI) * (0.20f + (s % 3) * 0.06f) * Math.min(1.6f, collapseSurge);
            if (ribbonFade <= 0.008f) continue;

            float baseAngle = s * (float) (2.0 * Math.PI / spirals) + time * 0.012f;
            float startT = Mth.lerp(phase, 0.0f, 0.68f); // 0 = outer arena edge -> 1 = event horizon
            float spanT = 0.34f;
            float startY = groundLocalY + 0.15f + (s % 5) * 0.85f;
            float halfWBase = 0.18f + (s % 3) * 0.08f;

            // Alternate cool smoky-ash air wisps & warm ionized golden-amber suction streams
            boolean warm = (s % 4 == 0);
            float cr = warm ? 1.00f : 0.78f;
            float cg = warm ? 0.74f : 0.82f;
            float cb = warm ? 0.42f : 0.90f;

            float prevX = 0, prevY = 0, prevZ = 0, prevPx = 0, prevPz = 0, prevA = 0, prevU = 0;
            for (int i = 0; i <= segs; i++) {
                float u = (float) i / (float) segs;
                float t = Mth.clamp(startT + u * spanT, 0.0f, 1.0f);

                // Accelerating inward radial pull (curves dramatically faster near the black hole!)
                float rad = Mth.lerp(t * t * 0.45f + t * 0.55f, maxR, minR);
                // Logarithmic spiral twist increases sharply as matter approaches the event horizon
                float spiralTwist = 2.8f * t * t + 0.9f * t;
                float ang = baseAngle + spiralTwist;
                float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);

                // Lifts smoothly from arena floor up into the black hole core (y = 0)
                float liftT = t * t;
                float cy = Mth.lerp(liftT, startY, (s % 2 == 0 ? 0.35f : -0.35f) * (1.0f - t));
                float cx = c * rad;
                float cz = sn * rad;

                float w = halfWBase * (1.0f - t * 0.45f) * (0.4f + 0.6f * Mth.sin(u * Mth.PI));
                // Ribbon lies roughly tangent/vertical so it reads clearly from both eye-level and above
                float px = c * w * 0.45f;
                float pz = sn * w * 0.45f;
                float pyOff = w * 0.85f;
                float a = ribbonFade * Mth.sin(u * Mth.PI);

                if (i > 0) {
                    streakVc.addVertex(mat, prevX - prevPx, prevY - pyOff, prevZ - prevPz)
                            .setColor(cr, cg, cb, prevA).setUv(prevU, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    streakVc.addVertex(mat, prevX + prevPx, prevY + pyOff, prevZ + prevPz)
                            .setColor(cr, cg, cb, prevA).setUv(prevU, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    streakVc.addVertex(mat, cx + px, cy + pyOff, cz + pz)
                            .setColor(cr, cg, cb, a).setUv(u, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                    streakVc.addVertex(mat, cx - px, cy - pyOff, cz - pz)
                            .setColor(cr, cg, cb, a).setUv(u, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
                }

                prevX = cx; prevY = cy; prevZ = cz;
                prevPx = px; prevPz = pz; prevA = a; prevU = u;
            }
        }

        // 2. 32 Swirling Inward-Dragged Ground Dust & Shadow-Mist Billows skimming across the tripled arena floor
        VertexConsumer gustVc = buffers.getBuffer(
                ModRenderTypes.getSmoothTranslucentDoubleSided(SolarProceduralTextures.getWindGust()));

        int puffs = 32;
        for (int i = 0; i < puffs; i++) {
            float speed = 0.013f + (i % 3) * 0.003f;
            float phase = ((time * speed) + (i * 0.317f)) % 1.0f;
            float fade = Mth.sin(phase * Mth.PI);
            float alpha = fade * fade * 0.24f;
            if (alpha <= 0.008f) continue;

            float dist = Mth.lerp(phase * phase * 0.4f + phase * 0.6f, maxR * 0.92f, minR * 1.15f);
            float ang = i * (float) (2.0 * Math.PI / puffs) + phase * 2.1f + time * 0.01f;
            float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);
            float tx = -sn, tz = c;

            float halfRad = (2.2f - phase * 1.1f);
            float halfTan = (2.8f - phase * 1.3f);
            float yBack = Mth.lerp(phase * phase, groundLocalY + 0.12f, -0.4f);
            float yFront = Mth.lerp(Math.min(1.0f, (phase + 0.12f) * (phase + 0.12f)), groundLocalY + 0.32f, 0.1f);

            float rOuter = dist + halfRad;
            float rInner = Math.max(1.2f, dist - halfRad);

            // Smoky ash-dust dragged inward toward the singularity
            float shade = (i % 3 == 0) ? 0.52f : 0.72f;
            gustVc.addVertex(mat, c * rOuter - tx * halfTan, yBack, sn * rOuter - tz * halfTan).setColor(shade, shade * 0.95f, shade * 0.98f, alpha).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            gustVc.addVertex(mat, c * rOuter + tx * halfTan, yBack, sn * rOuter + tz * halfTan).setColor(shade, shade * 0.95f, shade * 0.98f, alpha).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            gustVc.addVertex(mat, c * rInner + tx * halfTan, yFront, sn * rInner + tz * halfTan).setColor(shade * 1.1f, shade * 0.98f, shade * 0.90f, alpha).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            gustVc.addVertex(mat, c * rInner - tx * halfTan, yFront, sn * rInner - tz * halfTan).setColor(shade * 1.1f, shade * 0.98f, shade * 0.90f, alpha).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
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
