package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.entity.custom.PalebornRetributionEntity;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * High-FPS, 100% Iris/Oculus shader-compatible renderer for Paleborn Retribution:
 * <ul>
 *   <li><b>Act I:</b> Small condensed star of pure light ascending {@code 130.0} blocks into the dark eclipse sky.</li>
 *   <li><b>Act II:</b> Colossal <b>96-block-radius (192-block-wide) Central {@code LIGHT} Sky Gate</b>.</li>
 *   <li><b>Act III–IV:</b> 215-block sky shockwave + <b>100 gigantic satellite Light circles</b> firing 2,000 bolts.</li>
 *   <li><b>Act V:</b> Smooth <b>28-segment circular radial solar glow</b> (zero square quads!) + imploding rings &amp; tethers.</li>
 *   <li><b>Act VI:</b> Low-overdraw <b>60-block-wide 3-layer Judgment Beam</b> spanning 130+ blocks to the crater floor.</li>
 * </ul>
 */
public class PalebornRetributionRenderer extends EntityRenderer<PalebornRetributionEntity> {

    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final float PI     = (float) Math.PI;
    private static final Vec3  DOWN   = new Vec3(0, -1, 0);

    private static final RenderType ADDITIVE_LIGHT_RUNE_LAYER =
            ModRenderTypes.getAdditiveBeam(ElementalMagicCircleType.LIGHT.runeTexture);

    public PalebornRetributionRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(PalebornRetributionEntity entity) {
        return ElementalMagicCircleType.LIGHT.runeTexture;
    }

    @Override
    public boolean shouldRender(PalebornRetributionEntity entity, Frustum frustum, double cx, double cy, double cz) {
        return entity.distanceToSqr(cx, cy, cz) < 640.0 * 640.0;
    }

    @Override
    public void render(PalebornRetributionEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        if (age <= 0f || age > PalebornRetributionEntity.TOTAL_LIFETIME) return;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float groundLocalY = (float) (entity.getGroundY() - entity.getY()); // -130.0f

        // ── Act I & Pause 1: Small Light Herald Ascending 130 Blocks (Ticks 0 -> 118) ──
        if (age < PalebornRetributionEntity.GATE_OPEN_TICK + 6) {
            VertexConsumer flareVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());
            renderAscendingLightHerald(flareVc, mat, age, groundLocalY);
        }

        if (age < PalebornRetributionEntity.GATE_OPEN_TICK) {
            return;
        }

        // ── Act II: Colossal 96-Block-Radius (192-Block-Wide) Central LIGHT Sky Gate ──
        float gateAge = age - PalebornRetributionEntity.GATE_OPEN_TICK;
        int gateDuration = (PalebornRetributionEntity.TOTAL_LIFETIME - PalebornRetributionEntity.GATE_OPEN_TICK) - 10;
        BossMagicCircleRenderer.renderCircle(
                poseStack, buffer, Vec3.ZERO, DOWN,
                ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.SKY_GATE,
                PalebornRetributionEntity.CENTRAL_GATE_RADIUS,
                gateAge, gateDuration, PalebornRetributionEntity.GATE_BUILD_TICKS);

        VertexConsumer bloomVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());

        if (gateAge >= 0f && gateAge <= 28.0f) {
            float p = gateAge / 28.0f;
            float ease = 1.0f - (1.0f - p) * (1.0f - p) * (1.0f - p);
            drawHorizontalRing(bloomVc, mat, 0f, -0.2f, 0f, 52.0f * ease, 1.5f * (1.0f - p),
                    36, 1.0f, 0.94f, 0.68f, 0.95f * (1.0f - p));
        }

        float outerGateFade = age > PalebornRetributionEntity.BEAM_END_TICK
                ? Mth.clamp((PalebornRetributionEntity.TOTAL_LIFETIME - age) / 40.0f, 0f, 1f)
                : Mth.clamp(gateAge / 65.0f, 0f, 1f);
        if (outerGateFade > 0.01f) {
            drawHorizontalRing(bloomVc, mat, 0f, 0.1f, 0f,
                    PalebornRetributionEntity.CENTRAL_GATE_RADIUS * 1.12f, 0.90f,
                    48, 1.0f, 0.78f, 0.24f, 0.68f * outerGateFade);
        }

        // ── Act III: Horizon-Spanning 215-Block Triple Sky Shockwave (Ticks 240 -> 340) ──
        float swAge = age - PalebornRetributionEntity.SHOCKWAVE_START_TICK;
        if (swAge >= 0f && swAge <= PalebornRetributionEntity.SHOCKWAVE_DURATION) {
            float prog = swAge / PalebornRetributionEntity.SHOCKWAVE_DURATION;
            float inv = 1.0f - prog;
            float eased = 1.0f - inv * inv * inv;
            float swRad = PalebornRetributionEntity.SHOCKWAVE_MAX_RADIUS * eased;
            float swAlpha = Math.max(0f, 1.0f - prog * prog);

            drawHorizontalRing(bloomVc, mat, 0f, -0.45f, 0f, swRad, 2.8f * (1.1f - 0.4f * prog),
                    56, 1.0f, 0.78f, 0.20f, 0.88f * swAlpha);
            drawHorizontalRing(bloomVc, mat, 0f, -0.40f, 0f, swRad, 0.95f,
                    56, 1.0f, 0.99f, 0.90f, 0.96f * swAlpha);
            if (swRad > 14.0f) {
                drawHorizontalRing(bloomVc, mat, 0f, -0.50f, 0f, swRad * 0.88f, 1.6f * inv,
                        48, 1.0f, 0.42f, 0.08f, 0.55f * swAlpha);
            }
        }

        // ── Act III–V: Batched 100 Gigantic Glowing Satellite LIGHT Sky Circles ──
        PalebornRetributionEntity.SatelliteCircle[] sats = entity.getSatellites();
        float canopyFade = 1.0f;
        if (age > PalebornRetributionEntity.BEAM_FIRE_TICK + 10) {
            canopyFade = Math.max(0f, 1.0f - (age - (PalebornRetributionEntity.BEAM_FIRE_TICK + 10)) / 45.0f);
        }

        if (canopyFade > 0.01f && age >= PalebornRetributionEntity.SHOCKWAVE_START_TICK) {
            VertexConsumer satBloomVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());

            boolean inLockOn = age >= PalebornRetributionEntity.LOCKON_START_TICK
                    && age < PalebornRetributionEntity.BARRAGE_START_TICK;
            float lockOnCharge = inLockOn
                    ? Mth.clamp((age - PalebornRetributionEntity.LOCKON_START_TICK) / 36.0f, 0f, 1f) : 0f;

            boolean supercharging = age >= PalebornRetributionEntity.CHARGE_START_TICK
                    && age <= PalebornRetributionEntity.BEAM_FIRE_TICK;
            float chargeProg = supercharging
                    ? Mth.clamp((age - PalebornRetributionEntity.CHARGE_START_TICK) / 90.0f, 0f, 1f) : 0f;

            var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
            net.minecraft.world.phys.Vec3 camPos = cam.getPosition();
            org.joml.Vector3f camLook = cam.getLookVector();
            double entX = entity.getX();
            double entY = entity.getY();
            double entZ = entity.getZ();

            for (int i = 0; i < sats.length; i++) {
                PalebornRetributionEntity.SatelliteCircle sc = sats[i];
                float localAge = age - sc.igniteTick;
                if (localAge <= 0f) continue;

                float buildT = Mth.clamp(localAge / 24.0f, 0f, 1f);
                float eased = 1.0f - (1.0f - buildT) * (1.0f - buildT);
                float r = sc.radius * (0.50f + 0.50f * eased);

                // Camera behind-plane culling for off-screen sky circles
                double dx = (entX + sc.offsetX) - camPos.x;
                double dy = (entY + sc.offsetY) - camPos.y;
                double dz = (entZ + sc.offsetZ) - camPos.z;
                if (dx * camLook.x + dy * camLook.y + dz * camLook.z < -r * 1.35) {
                    continue;
                }
                float outerRot = ((i & 1) == 0 ? 1f : -1f) * localAge * 0.020f + i * 0.7f;
                float innerRot = -outerRot * 0.75f;

                float shotFlare = 0f;
                for (int s = 0; s < PalebornRetributionEntity.SHOTS_PER_SATELLITE; s++) {
                    float dt = Math.abs(age - sc.shotTicks[s]);
                    if (dt < 4.5f) {
                        shotFlare = Math.max(shotFlare, 1.0f - dt / 4.5f);
                    }
                }

                // 100% smooth infinite-resolution 3D vector LIGHT circle (zero PNG pixelation at 18–33 block scale!)
                float circleAlpha = (0.86f + 0.14f * shotFlare) * eased * canopyFade;
                ProceduralMagicCircleGeometry.emitHorizontalCircleFast(
                        satBloomVc, mat, ElementalMagicCircleType.LIGHT,
                        sc.offsetX, sc.offsetY, sc.offsetZ,
                        r, outerRot, innerRot, eased, circleAlpha);

                // Smooth ROUND radial lock-on glow inside every circle (never a square!)
                if (lockOnCharge > 0.02f) {
                    float pulse = 0.85f + 0.25f * Mth.sin(age * 0.55f + i * 0.4f);
                    drawCircularRadialGlow(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.15f, sc.offsetZ,
                            r * 0.42f * lockOnCharge * pulse, 12,
                            1.0f, 0.98f, 0.88f, 0.95f * lockOnCharge * canopyFade,
                            1.0f, 0.42f, 0.08f);
                }

                // Smooth ROUND radial muzzle flash + downward spike when firing!
                if (shotFlare > 0.04f) {
                    drawCircularRadialGlow(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.16f, sc.offsetZ,
                            r * 0.62f * shotFlare, 12,
                            1.0f, 0.99f, 0.90f, 0.95f * shotFlare * canopyFade,
                            1.0f, 0.72f, 0.18f);
                    drawMuzzleSpike(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.2f, sc.offsetZ,
                            12.0f * shotFlare, 0.95f * shotFlare, 1.0f, 0.85f, 0.35f, 0.90f * shotFlare * canopyFade);
                }

                if (supercharging && (i % 2 == 0)) {
                    float silenceDim = age >= PalebornRetributionEntity.SILENCE_START_TICK
                            ? Mth.clamp((PalebornRetributionEntity.BEAM_FIRE_TICK - age) / 18.0f, 0.15f, 1.0f) : 1.0f;
                    drawEnergyTether(satBloomVc, mat, sc.offsetX, sc.offsetY, sc.offsetZ,
                            0f, -1.8f, 0f, (0.28f + 0.42f * chargeProg) * silenceDim,
                            0.65f * chargeProg * canopyFade);
                }
            }
        }

        // ── Act V & VI: Circular Solar Convergence + Low-Overdraw 60-Block Judgment Beam! ──
        VertexConsumer beamVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());

        if (age >= PalebornRetributionEntity.CHARGE_START_TICK && age <= PalebornRetributionEntity.BEAM_END_TICK) {
            renderConvergenceSingularity(beamVc, mat, age);
        }

        if (age >= PalebornRetributionEntity.BEAM_FIRE_TICK && age <= PalebornRetributionEntity.BEAM_END_TICK) {
            float beamAge = age - PalebornRetributionEntity.BEAM_FIRE_TICK;
            float beamTotal = PalebornRetributionEntity.BEAM_END_TICK - PalebornRetributionEntity.BEAM_FIRE_TICK;
            float descendFrac = Mth.clamp(beamAge / 5.0f, 0f, 1f);
            float widthScale = beamAge < 6f ? (0.35f + 0.65f * (beamAge / 6f))
                    : (beamAge > beamTotal - 20f ? Math.max(0f, (beamTotal - beamAge) / 20f) : 1.0f);
            widthScale *= (0.95f + 0.07f * Mth.sin(age * 1.4f));

            float dropBottomY = (groundLocalY - 58.0f) * descendFrac;
            renderColossalJudgmentBeam(beamVc, mat, dropBottomY, groundLocalY, descendFrac, widthScale, age);
        }
    }

    private static void renderAscendingLightHerald(VertexConsumer vc, Matrix4f mat, float age, float groundLocalY) {
        float frac = PalebornRetributionEntity.getAscentFraction(age);
        float orbY = Mth.lerp(frac, groundLocalY + 0.35f, 0.0f);

        float scale;
        if (age >= PalebornRetributionEntity.ASCENT_END_TICK) {
            float pauseAge = age - PalebornRetributionEntity.ASCENT_END_TICK;
            if (pauseAge < 20.0f) {
                scale = 1.0f + 0.45f * Mth.sin(pauseAge * 0.55f);
            } else {
                float collapseT = Mth.clamp((pauseAge - 20.0f) / 8.0f, 0f, 1f);
                scale = 1.35f * (1.0f - 0.85f * collapseT);
            }
        } else {
            scale = 0.80f + 0.25f * Mth.sin(age * 0.45f);
        }

        if (age < PalebornRetributionEntity.ASCENT_END_TICK + 8) {
            float trailFade = age < PalebornRetributionEntity.ASCENT_END_TICK ? 1.0f
                    : Math.max(0f, 1.0f - (age - PalebornRetributionEntity.ASCENT_END_TICK) / 8.0f);
            float trailLen = Math.min(18.0f, (orbY - groundLocalY)) * trailFade;
            if (trailLen > 0.2f) {
                drawMuzzleSpike(vc, mat, 0f, orbY, 0f, trailLen, 0.40f * scale, 1.0f, 0.84f, 0.32f, 0.75f * trailFade);
                drawMuzzleSpike(vc, mat, 0f, orbY, 0f, trailLen * 0.8f, 0.16f * scale, 1.0f, 0.99f, 0.92f, 0.95f * trailFade);
            }
        }

        float outerR = 1.50f * scale;
        float coreR  = 0.58f * scale;
        draw3DStarSpark(vc, mat, 0f, orbY, 0f, outerR, 0.24f * scale, 1.0f, 0.82f, 0.28f, 0.90f);
        draw3DStarSpark(vc, mat, 0f, orbY, 0f, coreR,  0.15f * scale, 1.0f, 1.0f, 0.95f, 1.0f);
    }

    /**
     * Smooth 28-segment circular radial solar singularity + delicate rotating celestial rays
     * (100% round — replaces the old square quad flare!).
     */
    private static void renderConvergenceSingularity(VertexConsumer vc, Matrix4f mat, float age) {
        if (age < PalebornRetributionEntity.BEAM_FIRE_TICK) {
            float chargeAge = age - PalebornRetributionEntity.CHARGE_START_TICK;
            for (int rIdx = 0; rIdx < 3; rIdx++) {
                float cycle = ((chargeAge * 0.030f) + rIdx / 3.0f) % 1.0f;
                float ringR = PalebornRetributionEntity.CENTRAL_GATE_RADIUS * (1.0f - cycle);
                float alpha = Mth.sin(cycle * PI) * 0.85f;
                drawHorizontalRing(vc, mat, 0f, -0.6f - rIdx * 0.2f, 0f, ringR, 0.95f,
                        40, 1.0f, 0.86f, 0.35f, alpha);
            }

            float grow = Mth.clamp(chargeAge / 88.0f, 0f, 1f);
            float pinch = age >= PalebornRetributionEntity.SILENCE_START_TICK
                    ? 1.0f - 0.82f * Mth.clamp((age - PalebornRetributionEntity.SILENCE_START_TICK) / 17.0f, 0f, 1f)
                    : 1.0f + 0.10f * Mth.sin(age * 0.85f);

            float sunRadius = 30.0f * grow * pinch;
            if (sunRadius > 0.3f) {
                // Soft circular outer solar corona
                drawCircularRadialGlow(vc, mat, 0f, -1.2f, 0f, sunRadius, 28,
                        1.0f, 0.85f, 0.32f, 0.78f,
                        1.0f, 0.42f, 0.06f);
                // Blinding round white-hot inner solar disc
                drawCircularRadialGlow(vc, mat, 0f, -1.35f, 0f, sunRadius * 0.48f, 24,
                        1.0f, 1.0f, 0.96f, 1.0f,
                        1.0f, 0.88f, 0.42f);
                // Delicate 8-point celestial starburst spokes rotating slowly
                drawRotatingStarSpokes(vc, mat, 0f, -1.4f, 0f, sunRadius * 1.25f, sunRadius * 0.055f,
                        8, age * 0.03f, 1.0f, 0.96f, 0.78f, 0.72f * grow);
            }
        } else {
            float fade = age > PalebornRetributionEntity.BEAM_END_TICK - 18
                    ? Mth.clamp((PalebornRetributionEntity.BEAM_END_TICK - age) / 18.0f, 0f, 1f) : 1.0f;
            float pulse = 1.0f + 0.10f * Mth.sin(age * 1.1f);
            drawCircularRadialGlow(vc, mat, 0f, -1.0f, 0f, 40.0f * pulse, 28,
                    1.0f, 0.85f, 0.30f, 0.82f * fade,
                    1.0f, 0.42f, 0.08f);
            drawCircularRadialGlow(vc, mat, 0f, -1.15f, 0f, 19.0f * pulse, 24,
                    1.0f, 1.0f, 0.96f, 1.0f * fade,
                    1.0f, 0.90f, 0.48f);
        }
    }

    private static void renderColossalJudgmentBeam(VertexConsumer vc, Matrix4f mat,
                                                   float bottomY, float groundLocalY,
                                                   float descendFrac, float widthScale, float age) {
        if (widthScale <= 0.01f) return;

        // 3 optimized concentric layers (cuts full-screen shader pixel overdraw while spanning 60 blocks wide!)
        float outerR = 30.0f * widthScale;  // 60.0-block fierce crimson-gold corona
        float midR   = 18.5f * widthScale;  // 37.0-block blazing solar-gold plasma wall
        float coreR  =  8.5f * widthScale;  // 17.0-block blinding pure-white judgment core

        drawVerticalCylinder(vc, mat, 0f, bottomY, outerR, 26, 1.0f, 0.44f, 0.08f, 0.30f);
        drawVerticalCylinder(vc, mat, 0f, bottomY, midR,   24, 1.0f, 0.84f, 0.28f, 0.62f);
        drawVerticalCylinder(vc, mat, 0f, bottomY, coreR,  20, 1.0f, 0.99f, 0.95f, 0.98f);

        // 4 Counter-Rotating Spiraling Plasma Helixes
        drawBeamHelixPair(vc, mat, bottomY, 23.0f * widthScale, 1.45f * widthScale, -age * 0.34f, 2.8f,
                1.0f, 0.78f, 0.22f, 0.78f);
        drawBeamHelixPair(vc, mat, bottomY, 14.0f * widthScale, 1.05f * widthScale,  age * 0.48f + 0.8f, 3.6f,
                1.0f, 0.98f, 0.86f, 0.90f);

        // Descending shockwave surges racing down the 130-block beam shaft!
        for (int w = 0; w < 4; w++) {
            float waveFrac = ((age * 0.085f) + w * 0.25f) % 1.0f;
            float wy = Mth.lerp(waveFrac, -2.0f, bottomY * 0.76f);
            float wr = (22.0f + 8.5f * Mth.sin(waveFrac * PI)) * widthScale;
            float wa = Mth.sin(waveFrac * PI) * 0.80f;
            drawHorizontalRing(vc, mat, 0f, wy, 0f, wr, 1.35f * widthScale, 24, 1.0f, 0.95f, 0.72f, wa);
        }

        // Crackling golden-white lightning arcs
        int boltSeed = ((int) (age * 0.7f)) * 31;
        for (int b = 0; b < 4; b++) {
            drawCracklingBeamLightning(vc, mat, bottomY * 0.74f, 24.5f * widthScale, boltSeed + b * 97, widthScale);
        }

        // Circular ground scouring glow & shockwave ring at impact level!
        if (descendFrac >= 0.95f) {
            float churn = 1.0f + 0.10f * Mth.sin(age * 1.9f);
            drawCircularRadialGlow(vc, mat, 0f, groundLocalY + 1.0f, 0f,
                    52.0f * widthScale * churn, 28,
                    1.0f, 0.98f, 0.90f, 0.92f,
                    1.0f, 0.55f, 0.10f);
            drawHorizontalRing(vc, mat, 0f, groundLocalY + 1.5f, 0f,
                    38.0f * widthScale * churn, 2.6f * widthScale, 32, 1.0f, 0.88f, 0.42f, 0.88f);
        }
    }

    /**
     * True circular radial glow disc (triangle-strip-as-quads fan with center at coreAlpha
     * feathering smoothly to 0.0 alpha around a multi-segment circle — zero square corners!).
     */
    private static void drawCircularRadialGlow(VertexConsumer vc, Matrix4f mat,
                                               float cx, float cy, float cz,
                                               float radius, int segs,
                                               float coreR, float coreG, float coreB, float coreA,
                                               float rimR, float rimG, float rimB) {
        if (radius <= 0.02f || coreA <= 0.005f) return;
        for (int i = 0; i < segs; i++) {
            float a0 = (TWO_PI * i) / segs;
            float a1 = (TWO_PI * (i + 1)) / segs;
            float x0 = cx + Mth.cos(a0) * radius, z0 = cz + Mth.sin(a0) * radius;
            float x1 = cx + Mth.cos(a1) * radius, z1 = cz + Mth.sin(a1) * radius;

            vc.addVertex(mat, cx, cy, cz).setColor(coreR, coreG, coreB, coreA);
            vc.addVertex(mat, cx, cy, cz).setColor(coreR, coreG, coreB, coreA);
            vc.addVertex(mat, x1, cy, z1).setColor(rimR, rimG, rimB, 0.0f);
            vc.addVertex(mat, x0, cy, z0).setColor(rimR, rimG, rimB, 0.0f);
        }
    }

    private static void drawRotatingStarSpokes(VertexConsumer vc, Matrix4f mat,
                                               float cx, float cy, float cz,
                                               float rayLen, float halfW, int spokePairs, float baseRot,
                                               float r, float g, float b, float a) {
        for (int i = 0; i < spokePairs; i++) {
            float ang = baseRot + (PI * i) / spokePairs;
            float dx = Mth.cos(ang), dz = Mth.sin(ang);
            float px = -dz * halfW, pz = dx * halfW;

            vc.addVertex(mat, cx + dx * rayLen, cy, cz + dz * rayLen).setColor(r, g, b, 0.0f);
            vc.addVertex(mat, cx + px,          cy, cz + pz         ).setColor(r, g, b, a);
            vc.addVertex(mat, cx - dx * rayLen, cy, cz - dz * rayLen).setColor(r, g, b, 0.0f);
            vc.addVertex(mat, cx - px,          cy, cz - pz         ).setColor(r, g, b, a);
        }
    }

    private static void drawBeamHelixPair(VertexConsumer vc, Matrix4f mat, float bottomY,
                                          float helixR, float ribbonW, float basePhase, float turns,
                                          float r, float g, float b, float a) {
        int steps = 32;
        for (int h = 0; h < 2; h++) {
            float phase = basePhase + h * PI;
            for (int s = 0; s < steps; s++) {
                float f0 = (float) s / steps;
                float f1 = (float) (s + 1) / steps;
                float y0 = Mth.lerp(f0, 0f, bottomY);
                float y1 = Mth.lerp(f1, 0f, bottomY);
                float a0 = phase + f0 * TWO_PI * turns;
                float a1 = phase + f1 * TWO_PI * turns;

                float x0 = Mth.cos(a0) * helixR, z0 = Mth.sin(a0) * helixR;
                float x1 = Mth.cos(a1) * helixR, z1 = Mth.sin(a1) * helixR;

                vc.addVertex(mat, x0, y0 - ribbonW, z0).setColor(r, g, b, a);
                vc.addVertex(mat, x0, y0 + ribbonW, z0).setColor(r, g, b, a);
                vc.addVertex(mat, x1, y1 + ribbonW, z1).setColor(r, g, b, a);
                vc.addVertex(mat, x1, y1 - ribbonW, z1).setColor(r, g, b, a);
            }
        }
    }

    private static void drawCracklingBeamLightning(VertexConsumer vc, Matrix4f mat, float bottomY,
                                                   float baseRadius, int seed, float widthScale) {
        int segments = 10;
        float baseAngle = (seed * 0.6180339f) * TWO_PI;
        float prevX = Mth.cos(baseAngle) * baseRadius;
        float prevY = 0f;
        float prevZ = Mth.sin(baseAngle) * baseRadius;
        float halfW = 0.55f * widthScale;

        for (int s = 1; s <= segments; s++) {
            float f = (float) s / segments;
            int h = seed * 37 + s * 131;
            float jitterA = (((h & 255) / 255.0f) - 0.5f) * 0.55f;
            float jitterR = ((((h >> 8) & 255) / 255.0f) - 0.5f) * 7.5f * widthScale;
            float ang = baseAngle + jitterA;
            float rad = baseRadius + jitterR;

            float nx = Mth.cos(ang) * rad;
            float ny = Mth.lerp(f, 0f, bottomY);
            float nz = Mth.sin(ang) * rad;

            vc.addVertex(mat, prevX - halfW, prevY, prevZ).setColor(1.0f, 0.96f, 0.78f, 0.92f);
            vc.addVertex(mat, prevX + halfW, prevY, prevZ).setColor(1.0f, 0.96f, 0.78f, 0.92f);
            vc.addVertex(mat, nx + halfW, ny, nz).setColor(1.0f, 0.82f, 0.28f, 0.92f);
            vc.addVertex(mat, nx - halfW, ny, nz).setColor(1.0f, 0.82f, 0.28f, 0.92f);

            prevX = nx;
            prevY = ny;
            prevZ = nz;
        }
    }

    private static void draw3DStarSpark(VertexConsumer vc, Matrix4f mat,
                                        float cx, float cy, float cz, float arm, float thick,
                                        float r, float g, float b, float a) {
        vc.addVertex(mat, cx, cy + arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx + thick, cy, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy - arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx - thick, cy, cz).setColor(r, g, b, a);

        vc.addVertex(mat, cx, cy + arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy, cz + thick).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy - arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy, cz - thick).setColor(r, g, b, a);

        vc.addVertex(mat, cx + arm, cy, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy + thick, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx - arm, cy, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy - thick, cz).setColor(r, g, b, a);

        vc.addVertex(mat, cx, cy, cz + arm).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy + thick, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy, cz - arm).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy - thick, cz).setColor(r, g, b, a);
    }

    private static void drawMuzzleSpike(VertexConsumer vc, Matrix4f mat,
                                        float cx, float topY, float cz,
                                        float length, float halfW,
                                        float r, float g, float b, float a) {
        vc.addVertex(mat, cx - halfW, topY, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx + halfW, topY, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx, topY - length, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, topY - length, cz).setColor(r, g, b, 0.0f);

        vc.addVertex(mat, cx, topY, cz - halfW).setColor(r, g, b, a);
        vc.addVertex(mat, cx, topY, cz + halfW).setColor(r, g, b, a);
        vc.addVertex(mat, cx, topY - length, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, topY - length, cz).setColor(r, g, b, 0.0f);
    }

    private static void drawVerticalCylinder(VertexConsumer vc, Matrix4f mat, float topY, float botY,
                                             float radius, int sides,
                                             float r, float g, float b, float a) {
        for (int i = 0; i < sides; i++) {
            float a0 = (TWO_PI * i) / sides;
            float a1 = (TWO_PI * (i + 1)) / sides;
            float x0 = Mth.cos(a0) * radius, z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius, z1 = Mth.sin(a1) * radius;

            vc.addVertex(mat, x0, topY, z0).setColor(r, g, b, a);
            vc.addVertex(mat, x1, topY, z1).setColor(r, g, b, a);
            vc.addVertex(mat, x1, botY, z1).setColor(r, g, b, a);
            vc.addVertex(mat, x0, botY, z0).setColor(r, g, b, a);
        }
    }

    private static void drawHorizontalRuneDisc(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                                               float cx, float cy, float cz, float rad, float rot, float alpha) {
        float cs = Mth.cos(rot) * rad;
        float sn = Mth.sin(rot) * rad;
        int overlay = OverlayTexture.NO_OVERLAY;
        int light = LightTexture.FULL_BRIGHT;

        vc.addVertex(mat, cx - cs + sn, cy, cz - sn - cs).setColor(1f, 0.95f, 0.78f, alpha).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0f, -1f, 0f);
        vc.addVertex(mat, cx + cs + sn, cy, cz + sn - cs).setColor(1f, 0.95f, 0.78f, alpha).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, 0f, -1f, 0f);
        vc.addVertex(mat, cx + cs - sn, cy, cz + sn + cs).setColor(1f, 0.95f, 0.78f, alpha).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0f, -1f, 0f);
        vc.addVertex(mat, cx - cs - sn, cy, cz - sn + cs).setColor(1f, 0.95f, 0.78f, alpha).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, 0f, -1f, 0f);
    }

    private static void drawHorizontalRing(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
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
            vc.addVertex(mat, cx + c0 * rOut, cy, cz + s0 * rOut).setColor(r, g, b, a * 0.45f);
            vc.addVertex(mat, cx + c1 * rOut, cy, cz + s1 * rOut).setColor(r, g, b, a * 0.45f);
            vc.addVertex(mat, cx + c1 * rIn,  cy, cz + s1 * rIn).setColor(r, g, b, a);
        }
    }

    private static void drawEnergyTether(VertexConsumer vc, Matrix4f mat,
                                         float x0, float y0, float z0,
                                         float x1, float y1, float z1,
                                         float halfW, float alpha) {
        vc.addVertex(mat, x0, y0 - halfW, z0).setColor(1.0f, 0.72f, 0.20f, alpha * 0.45f);
        vc.addVertex(mat, x0, y0 + halfW, z0).setColor(1.0f, 0.72f, 0.20f, alpha * 0.45f);
        vc.addVertex(mat, x1, y1 + halfW, z1).setColor(1.0f, 0.98f, 0.88f, alpha);
        vc.addVertex(mat, x1, y1 - halfW, z1).setColor(1.0f, 0.98f, 0.88f, alpha);
    }
}
