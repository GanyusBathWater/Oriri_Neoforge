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
 * High-performance, 100% Iris/Oculus shader-compatible renderer for Paleborn Retribution:
 * <ul>
 *   <li><b>Act I:</b> Small condensed star of pure light ascending exactly {@code 100.0} blocks into the dark sky.</li>
 *   <li><b>Act II:</b> Colossal <b>92-block-radius (184-block-wide) Central {@code LIGHT} Sky Gate</b> + outer astrolabe ring.</li>
 *   <li><b>Act III:</b> Triple-ring <b>215-block-radius (430-block-wide) sky shockwave</b> igniting <b>100 gigantic
 *       (17–31 block wide) satellite Light circles</b> batched in pure additive passes (zero dark disc backgrounds,
 *       zero cloud depth-clipping!).</li>
 *   <li><b>Act IV–V:</b> Ominous crimson-gold lock-on cores, 1,000-shot muzzle spikes, imploding convergence rings,
 *       100 plasma tethers, and dead-silence singularity collapse.</li>
 *   <li><b>Act VI:</b> World-ending <b>64-block-wide Judgment Beam</b> wrapped in 4 counter-rotating plasma helixes,
 *       descending shockwave surges, crackling golden lightning arcs, and a 72-block ground scouring flare!</li>
 * </ul>
 */
public class PalebornRetributionRenderer extends EntityRenderer<PalebornRetributionEntity> {

    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final float PI     = (float) Math.PI;
    private static final Vec3  DOWN   = new Vec3(0, -1, 0);

    // Pure additive textured RenderType (COLOR_WRITE, NO_CULL) -> zero black disc tinting & zero cloud clipping!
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
        return entity.distanceToSqr(cx, cy, cz) < 600.0 * 600.0;
    }

    @Override
    public void render(PalebornRetributionEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        if (age <= 0f || age > PalebornRetributionEntity.TOTAL_LIFETIME) return;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float groundLocalY = (float) (entity.getGroundY() - entity.getY()); // -100.0f

        // ── Act I & Pause 1: Small Light Herald Ascending Exactly 100 Blocks (Ticks 0 -> 108) ──
        if (age < PalebornRetributionEntity.GATE_OPEN_TICK + 6) {
            VertexConsumer flareVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());
            renderAscendingLightHerald(flareVc, mat, age, groundLocalY);
        }

        if (age < PalebornRetributionEntity.GATE_OPEN_TICK) {
            return;
        }

        // ── Act II: Colossal 92-Block-Radius (184-Block-Wide) Central LIGHT Sky Gate ──
        float gateAge = age - PalebornRetributionEntity.GATE_OPEN_TICK;
        int gateDuration = (PalebornRetributionEntity.TOTAL_LIFETIME - PalebornRetributionEntity.GATE_OPEN_TICK) - 10;
        BossMagicCircleRenderer.renderCircle(
                poseStack, buffer, Vec3.ZERO, DOWN,
                ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.SKY_GATE,
                PalebornRetributionEntity.CENTRAL_GATE_RADIUS,
                gateAge, gateDuration, PalebornRetributionEntity.GATE_BUILD_TICKS);

        VertexConsumer bloomVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());

        // Opening burst shockwave when the ascending star ruptures open at Y + 100 (Ticks 108 -> 136)
        if (gateAge >= 0f && gateAge <= 28.0f) {
            float p = gateAge / 28.0f;
            float ease = 1.0f - (1.0f - p) * (1.0f - p) * (1.0f - p);
            drawHorizontalRing(bloomVc, mat, 0f, -0.2f, 0f, 48.0f * ease, 1.4f * (1.0f - p),
                    36, 1.0f, 0.94f, 0.68f, 0.95f * (1.0f - p));
        }

        // Majestic outer astrolabe halo ring framing the 184-block central gate (208 blocks wide!)
        float outerGateFade = age > PalebornRetributionEntity.BEAM_END_TICK
                ? Mth.clamp((PalebornRetributionEntity.TOTAL_LIFETIME - age) / 40.0f, 0f, 1f)
                : Mth.clamp(gateAge / 65.0f, 0f, 1f);
        if (outerGateFade > 0.01f) {
            drawHorizontalRing(bloomVc, mat, 0f, 0.1f, 0f,
                    PalebornRetributionEntity.CENTRAL_GATE_RADIUS * 1.12f, 0.85f,
                    48, 1.0f, 0.78f, 0.24f, 0.68f * outerGateFade);
        }

        // ── Act III: Horizon-Spanning 215-Block Triple Sky Shockwave (Ticks 230 -> 330) ──
        float swAge = age - PalebornRetributionEntity.SHOCKWAVE_START_TICK;
        if (swAge >= 0f && swAge <= PalebornRetributionEntity.SHOCKWAVE_DURATION) {
            float prog = swAge / PalebornRetributionEntity.SHOCKWAVE_DURATION;
            float inv = 1.0f - prog;
            float eased = 1.0f - inv * inv * inv;
            float swRad = PalebornRetributionEntity.SHOCKWAVE_MAX_RADIUS * eased;
            float swAlpha = Math.max(0f, 1.0f - prog * prog);

            // Leading white-hot razor front + broad golden wave + crimson-amber wake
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
            // Pass A: Pure additive rune discs (1 draw call for all 100 circles — crystal clear on dark sky!)
            VertexConsumer runeVc = buffer.getBuffer(ADDITIVE_LIGHT_RUNE_LAYER);
            for (int i = 0; i < sats.length; i++) {
                PalebornRetributionEntity.SatelliteCircle sc = sats[i];
                float localAge = age - sc.igniteTick;
                if (localAge <= 0f) continue;

                float buildT = Mth.clamp(localAge / 24.0f, 0f, 1f);
                float eased = 1.0f - (1.0f - buildT) * (1.0f - buildT);
                float r = sc.radius * (0.45f + 0.55f * eased);
                float rot = ((i & 1) == 0 ? 1f : -1f) * localAge * 0.022f + i * 0.7f;
                float alpha = 0.95f * eased * canopyFade;

                drawHorizontalRuneDisc(runeVc, mat, pose, sc.offsetX, sc.offsetY, sc.offsetZ, r, rot, alpha);
            }

            // Pass B: Batched additive bloom halos, Pause-3 lock-on cores, 10-shot muzzle spikes & Act-V tethers!
            VertexConsumer satBloomVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());

            boolean inLockOn = age >= PalebornRetributionEntity.LOCKON_START_TICK
                    && age < PalebornRetributionEntity.BARRAGE_START_TICK;
            float lockOnCharge = inLockOn
                    ? Mth.clamp((age - PalebornRetributionEntity.LOCKON_START_TICK) / 36.0f, 0f, 1f) : 0f;

            boolean supercharging = age >= PalebornRetributionEntity.CHARGE_START_TICK
                    && age <= PalebornRetributionEntity.BEAM_FIRE_TICK;
            float chargeProg = supercharging
                    ? Mth.clamp((age - PalebornRetributionEntity.CHARGE_START_TICK) / 90.0f, 0f, 1f) : 0f;

            for (int i = 0; i < sats.length; i++) {
                PalebornRetributionEntity.SatelliteCircle sc = sats[i];
                float localAge = age - sc.igniteTick;
                if (localAge <= 0f) continue;

                float buildT = Mth.clamp(localAge / 22.0f, 0f, 1f);
                float r = sc.radius * (0.50f + 0.50f * buildT);

                // Check if this circle is firing one of its 10 shots -> menacing crimson-white recoil flare + spike!
                float shotFlare = 0f;
                for (int s = 0; s < PalebornRetributionEntity.SHOTS_PER_SATELLITE; s++) {
                    float dt = Math.abs(age - sc.shotTicks[s]);
                    if (dt < 6.0f) {
                        shotFlare = Math.max(shotFlare, 1.0f - dt / 6.0f);
                    }
                }

                float haloW = Math.max(0.14f, r * 0.036f) * (1.0f + 0.9f * shotFlare + 0.35f * lockOnCharge);
                float haloAlpha = (0.78f + 0.22f * shotFlare) * buildT * canopyFade;
                drawHorizontalRing(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.08f, sc.offsetZ, r, haloW,
                        20, 1.0f, 0.80f - 0.22f * lockOnCharge + 0.18f * shotFlare,
                        0.24f + 0.65f * shotFlare, haloAlpha);

                // Pause 3 menacing glowing target-lock eye inside every circle before the barrage starts!
                if (lockOnCharge > 0.02f) {
                    float pulse = 0.85f + 0.25f * Mth.sin(age * 0.55f + i * 0.4f);
                    drawHorizontalFlare(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.15f, sc.offsetZ,
                            r * 0.38f * lockOnCharge * pulse, 1.0f, 0.45f, 0.12f, 0.85f * lockOnCharge * canopyFade);
                    drawHorizontalFlare(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.18f, sc.offsetZ,
                            r * 0.18f * lockOnCharge * pulse, 1.0f, 0.98f, 0.88f, 0.95f * lockOnCharge * canopyFade);
                }

                // Flashy downward muzzle spike & star-burst whenever this circle fires a lance!
                if (shotFlare > 0.04f) {
                    drawHorizontalFlare(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.16f, sc.offsetZ,
                            r * 0.68f * shotFlare, 1.0f, 0.92f, 0.65f, 0.95f * shotFlare * canopyFade);
                    drawMuzzleSpike(satBloomVc, mat, sc.offsetX, sc.offsetY - 0.2f, sc.offsetZ,
                            11.0f * shotFlare, 0.95f * shotFlare, 1.0f, 0.85f, 0.35f, 0.90f * shotFlare * canopyFade);
                }

                // Act V: All 100 outer circles stream golden plasma tethers into the central gate core!
                if (supercharging && (i % 2 == 0)) {
                    float silenceDim = age >= PalebornRetributionEntity.SILENCE_START_TICK
                            ? Mth.clamp((PalebornRetributionEntity.BEAM_FIRE_TICK - age) / 18.0f, 0.15f, 1.0f) : 1.0f;
                    drawEnergyTether(satBloomVc, mat, sc.offsetX, sc.offsetY, sc.offsetZ,
                            0f, -1.8f, 0f, (0.28f + 0.42f * chargeProg) * silenceDim,
                            0.65f * chargeProg * canopyFade);
                }
            }
        }

        // ── Act V & VI: Great Convergence Implosion + Colossal 64-Block-Wide Judgment Beam! ──
        VertexConsumer beamVc = buffer.getBuffer(ModRenderTypes.getAdditiveFlare());

        if (age >= PalebornRetributionEntity.CHARGE_START_TICK && age <= PalebornRetributionEntity.BEAM_END_TICK) {
            renderConvergenceSingularity(beamVc, mat, age);
        }

        if (age >= PalebornRetributionEntity.BEAM_FIRE_TICK && age <= PalebornRetributionEntity.BEAM_END_TICK) {
            float beamAge = age - PalebornRetributionEntity.BEAM_FIRE_TICK;
            float beamTotal = PalebornRetributionEntity.BEAM_END_TICK - PalebornRetributionEntity.BEAM_FIRE_TICK;
            // Slam 100 blocks down in 4 ticks, roar at full 64-block width, then taper cleanly
            float descendFrac = Mth.clamp(beamAge / 4.0f, 0f, 1f);
            float widthScale = beamAge < 6f ? (0.35f + 0.65f * (beamAge / 6f))
                    : (beamAge > beamTotal - 20f ? Math.max(0f, (beamTotal - beamAge) / 20f) : 1.0f);
            widthScale *= (0.95f + 0.07f * Mth.sin(age * 1.4f));

            float impactY = groundLocalY;
            float dropBottomY = (groundLocalY - 75.0f) * descendFrac;
            renderColossalJudgmentBeam(beamVc, mat, dropBottomY, impactY, descendFrac, widthScale, age);
        }
    }

    private static void renderAscendingLightHerald(VertexConsumer vc, Matrix4f mat, float age, float groundLocalY) {
        float frac = PalebornRetributionEntity.getAscentFraction(age);
        float orbY = Mth.lerp(frac, groundLocalY + 0.35f, 0.0f);

        // During Pause 1 (80 -> 108), pulse twice then implode tightly right before bursting at tick 108!
        float scale = 1.0f;
        if (age >= PalebornRetributionEntity.ASCENT_END_TICK) {
            float pauseAge = age - PalebornRetributionEntity.ASCENT_END_TICK;
            if (pauseAge < 20.0f) {
                scale = 1.0f + 0.45f * Mth.sin(pauseAge * 0.55f);
            } else {
                // Collapse to pinpoint right before opening the 184-block gate!
                float collapseT = Mth.clamp((pauseAge - 20.0f) / 8.0f, 0f, 1f);
                scale = 1.35f * (1.0f - 0.85f * collapseT);
            }
        } else {
            scale = 0.75f + 0.25f * Mth.sin(age * 0.45f);
        }

        // Delicate rising light wake trailing behind the ascending particle while climbing
        if (age < PalebornRetributionEntity.ASCENT_END_TICK + 8) {
            float trailFade = age < PalebornRetributionEntity.ASCENT_END_TICK ? 1.0f
                    : Math.max(0f, 1.0f - (age - PalebornRetributionEntity.ASCENT_END_TICK) / 8.0f);
            float trailLen = Math.min(16.0f, (orbY - groundLocalY)) * trailFade;
            if (trailLen > 0.2f) {
                drawMuzzleSpike(vc, mat, 0f, orbY, 0f, trailLen, 0.36f * scale, 1.0f, 0.84f, 0.32f, 0.75f * trailFade);
                drawMuzzleSpike(vc, mat, 0f, orbY, 0f, trailLen * 0.8f, 0.14f * scale, 1.0f, 0.99f, 0.92f, 0.95f * trailFade);
            }
        }

        // Small, brilliant 3D celestial star-sparkle (readable all the way up to 100 blocks!)
        float outerR = 1.35f * scale;
        float coreR  = 0.52f * scale;
        draw3DStarSpark(vc, mat, 0f, orbY, 0f, outerR, 0.22f * scale, 1.0f, 0.82f, 0.28f, 0.90f);
        draw3DStarSpark(vc, mat, 0f, orbY, 0f, coreR,  0.14f * scale, 1.0f, 1.0f, 0.95f, 1.0f);
    }

    private static void renderConvergenceSingularity(VertexConsumer vc, Matrix4f mat, float age) {
        if (age < PalebornRetributionEntity.BEAM_FIRE_TICK) {
            // 3 colossal imploding golden rings pulling energy from r = 92 inward to 0
            float chargeAge = age - PalebornRetributionEntity.CHARGE_START_TICK;
            for (int rIdx = 0; rIdx < 3; rIdx++) {
                float cycle = ((chargeAge * 0.032f) + rIdx / 3.0f) % 1.0f;
                float ringR = PalebornRetributionEntity.CENTRAL_GATE_RADIUS * (1.0f - cycle);
                float alpha = Mth.sin(cycle * PI) * 0.85f;
                drawHorizontalRing(vc, mat, 0f, -0.6f - rIdx * 0.2f, 0f, ringR, 0.9f,
                        40, 1.0f, 0.86f, 0.35f, alpha);
            }

            // Swelling solar core that violently pinches down during the 0.9s Dead-Silence window (842 -> 860)
            float grow = Mth.clamp(chargeAge / 88.0f, 0f, 1f);
            float pinch = age >= PalebornRetributionEntity.SILENCE_START_TICK
                    ? 1.0f - 0.78f * Mth.clamp((age - PalebornRetributionEntity.SILENCE_START_TICK) / 17.0f, 0f, 1f)
                    : 1.0f + 0.12f * Mth.sin(age * 0.9f);
            float flareSize = 26.0f * grow * pinch;
            drawHorizontalFlare(vc, mat, 0f, -1.2f, 0f, flareSize, 1.0f, 0.72f, 0.18f, 0.85f);
            drawHorizontalFlare(vc, mat, 0f, -1.3f, 0f, flareSize * 0.55f, 1.0f, 0.99f, 0.92f, 1.0f);
        } else {
            float fade = age > PalebornRetributionEntity.BEAM_END_TICK - 18
                    ? Mth.clamp((PalebornRetributionEntity.BEAM_END_TICK - age) / 18.0f, 0f, 1f) : 1.0f;
            float pulse = 1.0f + 0.14f * Mth.sin(age * 1.1f);
            drawHorizontalFlare(vc, mat, 0f, -1.0f, 0f, 38.0f * pulse, 1.0f, 0.76f, 0.22f, 0.88f * fade);
            drawHorizontalFlare(vc, mat, 0f, -1.1f, 0f, 20.0f * pulse, 1.0f, 0.99f, 0.94f, 1.0f * fade);
        }
    }

    private static void renderColossalJudgmentBeam(VertexConsumer vc, Matrix4f mat,
                                                   float bottomY, float groundLocalY,
                                                   float descendFrac, float widthScale, float age) {
        if (widthScale <= 0.01f) return;

        // Colossal 64-block-wide 4-layer Judgment Pillar!
        float outerR = 32.0f * widthScale;  // 64.0-block fierce crimson-gold atmospheric corona!
        float midR   = 21.0f * widthScale;  // 42.0-block blazing solar-gold plasma wall!
        float innerR = 13.0f * widthScale;  // 26.0-block incandescent amber-white sheath!
        float coreR  =  7.5f * widthScale;  // 15.0-block blinding pure-white judgment core!

        drawVerticalCylinder(vc, mat, 0f, bottomY, outerR, 32, 1.0f, 0.42f, 0.08f, 0.28f);
        drawVerticalCylinder(vc, mat, 0f, bottomY, midR,   28, 1.0f, 0.80f, 0.22f, 0.52f);
        drawVerticalCylinder(vc, mat, 0f, bottomY, innerR, 24, 1.0f, 0.94f, 0.65f, 0.76f);
        drawVerticalCylinder(vc, mat, 0f, bottomY, coreR,  20, 1.0f, 0.99f, 0.95f, 0.98f);

        // 4 Counter-Rotating Spiraling Plasma Helixes (2 wide outer + 2 tight inner)
        drawBeamHelixPair(vc, mat, bottomY, 24.5f * widthScale, 1.45f * widthScale, -age * 0.34f, 2.6f,
                1.0f, 0.78f, 0.22f, 0.78f);
        drawBeamHelixPair(vc, mat, bottomY, 15.5f * widthScale, 1.05f * widthScale,  age * 0.48f + 0.8f, 3.4f,
                1.0f, 0.98f, 0.86f, 0.90f);

        // Descending shockwave surges racing down the 100-block beam shaft!
        for (int w = 0; w < 4; w++) {
            float waveFrac = ((age * 0.085f) + w * 0.25f) % 1.0f;
            float wy = Mth.lerp(waveFrac, -2.0f, bottomY * 0.75f);
            float wr = (23.0f + 9.0f * Mth.sin(waveFrac * PI)) * widthScale;
            float wa = Mth.sin(waveFrac * PI) * 0.82f;
            drawHorizontalRing(vc, mat, 0f, wy, 0f, wr, 1.35f * widthScale, 28, 1.0f, 0.95f, 0.72f, wa);
        }

        // Crackling jagged golden-white lightning bolts arcing down the outside of the pillar!
        int boltSeed = ((int) (age * 0.7f)) * 31;
        for (int b = 0; b < 5; b++) {
            drawCracklingBeamLightning(vc, mat, bottomY * 0.72f, 26.0f * widthScale, boltSeed + b * 97, widthScale);
        }

        // Colossal 76-block Ground Scouring Flare & Shockwave Churn at impact level!
        if (descendFrac >= 0.95f) {
            float churn = 1.0f + 0.12f * Mth.sin(age * 1.9f);
            drawHorizontalFlare(vc, mat, 0f, groundLocalY + 0.8f, 0f,
                    54.0f * widthScale * churn, 1.0f, 0.65f, 0.14f, 0.75f);
            drawHorizontalFlare(vc, mat, 0f, groundLocalY + 1.2f, 0f,
                    28.0f * widthScale * churn, 1.0f, 0.99f, 0.92f, 0.98f);
            drawHorizontalRing(vc, mat, 0f, groundLocalY + 1.5f, 0f,
                    38.0f * widthScale * churn, 2.8f * widthScale, 36, 1.0f, 0.88f, 0.42f, 0.88f);
        }
    }

    private static void drawBeamHelixPair(VertexConsumer vc, Matrix4f mat, float bottomY,
                                          float helixR, float ribbonW, float basePhase, float turns,
                                          float r, float g, float b, float a) {
        int steps = 34;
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
        int segments = 12;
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
        // Vertical ray
        vc.addVertex(mat, cx, cy + arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx + thick, cy, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy - arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx - thick, cy, cz).setColor(r, g, b, a);

        vc.addVertex(mat, cx, cy + arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy, cz + thick).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy - arm * 1.4f, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy, cz - thick).setColor(r, g, b, a);

        // Horizontal X/Z rays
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

    private static void drawHorizontalFlare(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                            float size, float r, float g, float b, float a) {
        vc.addVertex(mat, cx + size, cy, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy, cz + size).setColor(r, g, b, a);
        vc.addVertex(mat, cx - size, cy, cz).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx, cy, cz - size).setColor(r, g, b, a);

        vc.addVertex(mat, cx, cy, cz + size).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx + size, cy, cz).setColor(r, g, b, a);
        vc.addVertex(mat, cx, cy, cz - size).setColor(r, g, b, 0.0f);
        vc.addVertex(mat, cx - size, cy, cz).setColor(r, g, b, a);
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
