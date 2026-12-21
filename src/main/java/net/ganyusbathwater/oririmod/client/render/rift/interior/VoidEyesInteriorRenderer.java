package net.ganyusbathwater.oririmod.client.render.rift.interior;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.rift.RiftApertureMesh;
import net.ganyusbathwater.oririmod.client.render.rift.RiftRenderContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Renders a pure pitch-black void behind any {@link RiftApertureMesh} where single violent
 * dark-fantasy eyes occasionally open, dart/glare around (locking onto the player with slit
 * pupil contraction and micro-tremor), blink, and close back into the abyss.
 * <p>
 * Guarantees zero overlap between simultaneously open eyes via spatial separation checks.
 * <p>
 * Supports two iris variants:
 * <ul>
 *     <li>{@link IrisVariant#BLOOD_SUN}: Violent blood-red eclipsed sun iris with radial shockwave
 *         pulses expanding from the inner pupil edge to the outer rim.</li>
 *     <li>{@link IrisVariant#CHRONO_CLOCK}: Multi-colored chromatic clockwork iris divided cleanly
 *         into all 6 main colors simultaneously, with bold dark-outlined, gleaming mechanically
 *         ticking hour/minute/second hands.</li>
 * </ul>
 */
public final class VoidEyesInteriorRenderer implements IRiftInteriorRenderer {

    public enum IrisVariant {
        BLOOD_SUN,
        CHRONO_CLOCK
    }

    private static final ResourceLocation TEX_WHITE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_white.png");
    private static final ResourceLocation TEX_SCLERA =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_sclera.png");
    private static final ResourceLocation TEX_IRIS_SUN =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_iris_sun.png");
    private static final ResourceLocation TEX_SUN_PULSE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_sun_pulse.png");
    private static final ResourceLocation TEX_IRIS_CLOCK =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_iris_clock.png");
    private static final ResourceLocation TEX_PUPIL =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_pupil.png");
    private static final ResourceLocation TEX_LID_MASK =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_lid_mask.png");
    private static final ResourceLocation TEX_SCLERA_HOLY =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_sclera_holy.png");
    private static final ResourceLocation TEX_LID_MASK_HOLY =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_lid_mask_holy.png");
    private static final ResourceLocation TEX_PUPIL_HOLY =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_eye_pupil_holy.png");

    private static final RenderType VOID_BLACK_TYPE = RenderType.entitySolid(TEX_WHITE);
    private static final RenderType SCLERA_TYPE = RenderType.entityTranslucent(TEX_SCLERA);
    private static final RenderType SCLERA_HOLY_TYPE = RenderType.entityTranslucent(TEX_SCLERA_HOLY);
    private static final RenderType IRIS_SUN_TYPE = RenderType.entityTranslucent(TEX_IRIS_SUN);
    private static final RenderType SUN_PULSE_TYPE = RenderType.eyes(TEX_SUN_PULSE);
    private static final RenderType IRIS_CLOCK_TYPE = RenderType.entityTranslucent(TEX_IRIS_CLOCK);
    private static final RenderType HAND_OUTLINE_TYPE = RenderType.entityTranslucent(TEX_WHITE);
    private static final RenderType HAND_CORE_TYPE = RenderType.eyes(TEX_WHITE);
    private static final RenderType PUPIL_TYPE = RenderType.entityTranslucent(TEX_PUPIL);
    private static final RenderType PUPIL_HOLY_TYPE = RenderType.entityTranslucent(TEX_PUPIL_HOLY);
    private static final RenderType LID_MASK_TYPE = RenderType.entityTranslucent(TEX_LID_MASK);
    private static final RenderType LID_MASK_HOLY_TYPE = RenderType.entityTranslucent(TEX_LID_MASK_HOLY);

    private static final int MAX_SLOTS = 6;

    private final IrisVariant variant;

    // Zero-allocation scratch arrays for spatial non-overlap enforcement
    private final float[] placedX = new float[MAX_SLOTS];
    private final float[] placedY = new float[MAX_SLOTS];
    private final float[] placedR = new float[MAX_SLOTS];

    public VoidEyesInteriorRenderer(IrisVariant variant) {
        this.variant = variant;
    }

    @Override
    public void renderInterior(RiftRenderContext ctx, RiftApertureMesh aperture) {
        if (aperture.quadCount <= 0 || ctx.openProgress <= 0.005f) {
            return;
        }

        PoseStack.Pose pose = ctx.poseStack.last();
        Matrix4f mat = pose.pose();
        int overlay = OverlayTexture.NO_OVERLAY;
        int light = LightTexture.FULL_BRIGHT;

        float w = ctx.width;
        float h = ctx.height;
        float side = ctx.sideSign;
        float eps = ctx.zEpsilon;

        // =====================================================================
        // PASS 1: Pure Pitch-Black Void Backing (writes depth, total abyss)
        // =====================================================================
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(VOID_BLACK_TYPE);
            for (int q = 0; q < aperture.quadCount; q++) {
                int i = q * 4;
                RiftApertureMesh.emitOrientedQuad(
                        vc, pose, mat,
                        aperture.x[i] * w, aperture.y[i] * h, 0.5f, 0.5f, 1.0f,
                        aperture.x[i + 1] * w, aperture.y[i + 1] * h, 0.5f, 0.5f, 1.0f,
                        aperture.x[i + 2] * w, aperture.y[i + 2] * h, 0.5f, 0.5f, 1.0f,
                        aperture.x[i + 3] * w, aperture.y[i + 3] * h, 0.5f, 0.5f, 1.0f,
                        0.0f, side, 0.0f, 0.0f, 0.0f, overlay, light
                );
            }
        }

        // =====================================================================
        // PASS 2: Occasional Violent Single Eyes (Strictly Non-Overlapping!)
        // =====================================================================
        float maxDim = ctx.getMaxDimension();
        float minDim = Math.min(w, h);
        int slotCount = (maxDim < 10.0f) ? 2 : (maxDim < 28.0f) ? 3 : 5;
        if (ctx.lod == RiftRenderContext.LOD_LOW) {
            slotCount = Math.min(slotCount, 2);
        }

        // Scale-aware eye radius
        float baseEyeRadius = Math.min(minDim * 0.20f, 0.72f + (float) Math.sqrt(minDim) * 0.40f);

        // Subtle virtual depth parallax inside the void
        float invVz = 1.0f / Math.max(Math.abs(ctx.viewLocalZ), 0.35f);
        float pDirX = Mth.clamp(ctx.viewLocalX * invVz * side, -1.2f, 1.2f);
        float pDirY = Mth.clamp(ctx.viewLocalY * invVz * side, -1.2f, 1.2f);

        int placedCount = 0;

        for (int slot = 0; slot < slotCount; slot++) {
            int slotHash = hashInt(ctx.seed ^ (slot * 0x9E3779B9) ^ 0x517CC1B7);

            // Staggered lifecycle so single eyes open occasionally
            float cycleLen = 150.0f + (slotHash & 0x3F);
            float phaseOff = (slot * 0.47f + hashFloat(slotHash + 17) * 0.35f) * cycleLen;
            float tCycle = ctx.time + phaseOff;
            int cycleIdx = (int) Math.floor(tCycle / cycleLen);
            float localNorm = (tCycle - cycleIdx * cycleLen) / cycleLen;

            // Dormant for first 36% of cycle
            if (localNorm < 0.36f) {
                continue;
            }

            float lidOpen;
            if (localNorm < 0.43f) {
                // Fast violent snap-open
                lidOpen = easeOutCubic((localNorm - 0.36f) / 0.07f);
            } else if (localNorm < 0.90f) {
                lidOpen = 1.0f;
                // Sharp quick blink mid-stare
                if (localNorm > 0.66f && localNorm < 0.695f) {
                    float bt = (localNorm - 0.66f) / 0.035f;
                    float blink = Math.abs(bt * 2.0f - 1.0f);
                    lidOpen = 0.06f + 0.94f * blink * blink;
                }
            } else {
                lidOpen = easeOutCubic(1.0f - (localNorm - 0.90f) / 0.10f);
            }

            if (lidOpen <= 0.02f) {
                continue;
            }

            int cycleHash = hashInt(slotHash ^ (cycleIdx * 7919));
            float eyeRadius = baseEyeRadius * (0.82f + hashFloat(cycleHash + 19) * 0.34f);

            // Find a guaranteed non-overlapping position inside the aperture (up to 6 attempts)
            float chosenX = 0.0f;
            float chosenY = 0.0f;
            boolean foundSpot = false;

            for (int attempt = 0; attempt < 6; attempt++) {
                int aHash = hashInt(cycleHash ^ (attempt * 104729));
                float normX;
                float normY;
                if (slot == 0 && attempt == 0) {
                    normX = (hashFloat(aHash + 3) - 0.5f) * 0.18f;
                    normY = (hashFloat(aHash + 7) - 0.5f) * 0.24f;
                } else {
                    int qPick = Math.floorMod(aHash, aperture.quadCount);
                    normX = quadCenterX(aperture, qPick) * 0.52f;
                    normY = quadCenterY(aperture, qPick) * 0.52f;
                }

                float depth = 0.05f + hashFloat(cycleHash + 11) * 0.07f;
                float candX = (normX + pDirX * depth * 0.10f) * w;
                float candY = (normY + pDirY * depth * 0.10f) * h;

                if (!overlapsAny(candX, candY, eyeRadius, placedCount)) {
                    chosenX = candX;
                    chosenY = candY;
                    foundSpot = true;
                    break;
                }
            }

            if (!foundSpot) {
                continue; // Skip cleanly rather than ever drawing an eye on top of another!
            }

            if (placedCount < MAX_SLOTS) {
                placedX[placedCount] = chosenX;
                placedY[placedCount] = chosenY;
                placedR[placedCount] = eyeRadius;
                placedCount++;
            }

            // Gaze choreography: Blood Sun snaps violently & trembles; Chrono Clock glides coldly & majestically
            boolean isHoly = (variant == IrisVariant.CHRONO_CLOCK);
            float gazePeriod = (isHoly ? 36.0f : 22.0f) + (cycleHash & 0xF);
            float gazeTime = (tCycle - cycleIdx * cycleLen) / gazePeriod;
            int gStep = (int) Math.floor(gazeTime);
            float gFrac = gazeTime - gStep;
            float gBlend = isHoly
                    ? smoothstep(0.0f, 0.42f, gFrac)   // slow, cold, omniscient glide
                    : smoothstep(0.0f, 0.14f, gFrac);  // violent snapping saccade

            boolean lockingPlayer = isLockingPlayer(cycleHash, gStep);
            float prevGX = computeGazeX(cycleHash, gStep - 1, ctx.viewLocalX, side);
            float prevGY = computeGazeY(cycleHash, gStep - 1, ctx.viewLocalY);
            float nextGX = computeGazeX(cycleHash, gStep, ctx.viewLocalX, side);
            float nextGY = computeGazeY(cycleHash, gStep, ctx.viewLocalY);

            float eyeHalfW = eyeRadius;
            float eyeHalfH = eyeRadius * lidOpen;

            // High-frequency tremor ONLY for violent Blood Sun; Chrono Clock is eerily, coldly steady
            float tremorX = 0.0f;
            float tremorY = 0.0f;
            if (!isHoly) {
                float tremorAmp = (lockingPlayer ? 0.016f : 0.007f) * eyeRadius;
                tremorX = Mth.sin(ctx.time * 1.85f + slot * 3.7f) * tremorAmp;
                tremorY = Mth.cos(ctx.time * 2.25f + slot * 5.1f) * tremorAmp;
            }

            // Keep gaze cleanly within the sclera bounds (the black eyelid mask also clips edge glances smoothly!)
            float gazeX = Mth.clamp(Mth.lerp(gBlend, prevGX, nextGX) * 0.24f, -0.24f, 0.24f) * eyeHalfW + tremorX;
            float gazeY = Mth.clamp(Mth.lerp(gBlend, prevGY, nextGY) * 0.09f, -0.09f, 0.09f) * eyeHalfH + tremorY;

            // Chrono Clock stays serenely upright; Blood Sun tilts predatorily
            float tilt = isHoly
                    ? (hashFloat(cycleHash + 23) - 0.5f) * 0.08f
                    : (hashFloat(cycleHash + 23) - 0.5f) * 0.38f;

            renderSingleEye(ctx, pose, mat, chosenX, chosenY, eyeHalfW, eyeHalfH, lidOpen,
                    gazeX, gazeY, tilt, lockingPlayer, side, eps, cycleHash, overlay, light);
        }
    }

    private boolean overlapsAny(float x, float y, float r, int count) {
        for (int i = 0; i < count; i++) {
            float dx = x - placedX[i];
            float dy = y - placedY[i];
            float minDist = (r + placedR[i]) * 1.42f;
            if (dx * dx + dy * dy < minDist * minDist) {
                return true;
            }
        }
        return false;
    }

    private void renderSingleEye(
            RiftRenderContext ctx, PoseStack.Pose pose, Matrix4f mat,
            float cx, float cy, float halfW, float halfH, float lidOpen,
            float gazeX, float gazeY, float tilt, boolean lockingPlayer,
            float side, float eps, int eyeSeed, int overlay, int light) {

        float cosT = Mth.cos(tilt);
        float sinT = Mth.sin(tilt);
        float fade = Mth.clamp(lidOpen * 2.4f, 0.0f, 1.0f);

        boolean isHoly = (variant == IrisVariant.CHRONO_CLOCK);

        // 1. Sclera (Bloodshot Predatory vs. Cold Celestial Marble)
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(isHoly ? SCLERA_HOLY_TYPE : SCLERA_TYPE);
            float z = side * eps * 1.1f;
            emitRotatedQuad(vc, pose, mat, cx, cy, halfW, halfH, cosT, sinT, z, side,
                    isHoly ? 0.96f : 0.94f, isHoly ? 0.96f : 0.90f, isHoly ? 0.98f : 0.90f,
                    0.96f * fade, overlay, light);
        }

        // Iris center & dimensions (sized to sit cleanly inside the sclera)
        float irisX = cx + gazeX * cosT - gazeY * sinT;
        float irisY = cy + gazeX * sinT + gazeY * cosT;
        float irisR = halfW * (isHoly ? 0.39f : 0.36f);
        float irisHalfH = irisR; // Keep circular; the pure-black eyelid mask cleanly clips top/bottom!

        if (!isHoly) {
            renderBloodSunIris(ctx, pose, mat, irisX, irisY, irisR, irisHalfH, fade,
                    side, eps, eyeSeed, overlay, light);
            renderPredatorPupil(ctx, pose, mat, irisX, irisY, irisR, irisHalfH,
                    gazeX, gazeY, cosT, sinT, lockingPlayer, fade, side * eps * 3.1f, side, overlay, light);
        } else {
            renderChronoClockIris(ctx, pose, mat, irisX, irisY, irisR, irisHalfH, fade,
                    side, eps, eyeSeed, overlay, light);
            // Cold, omniscient gilded-ring celestial pupil
            {
                VertexConsumer vc = ctx.bufferSource.getBuffer(PUPIL_HOLY_TYPE);
                float pR = irisR * 0.30f;
                emitRotatedQuad(vc, pose, mat, irisX, irisY, pR, pR, cosT, sinT, side * eps * 2.35f, side,
                        1.0f, 1.0f, 1.0f, 0.98f * fade, overlay, light);
            }
            // Render ornate divine ticking clock hands IN FRONT of the dial & pupil pin!
            renderChronoClockHands(ctx, pose, mat, irisX, irisY, irisR, irisHalfH, fade,
                    side, eps, eyeSeed, overlay, light);
        }

        // 4. Pure-Black Inverse Eyelid Mask (1.35x collar) — cleanly clips any edge of the iris,
        //    sun pulse, or clock hands that reaches the eyelid contour, blending invisibly into the void!
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(isHoly ? LID_MASK_HOLY_TYPE : LID_MASK_TYPE);
            float zMask = side * eps * 3.65f;
            emitRotatedQuad(vc, pose, mat, cx, cy, halfW * 1.35f, halfH * 1.35f, cosT, sinT, zMask, side,
                    0.0f, 0.0f, 0.0f, 1.0f, overlay, light);
        }
    }

    private static void renderPredatorPupil(
            RiftRenderContext ctx, PoseStack.Pose pose, Matrix4f mat,
            float irisX, float irisY, float irisR, float irisHalfH,
            float gazeX, float gazeY, float cosT, float sinT, boolean lockingPlayer,
            float fade, float z, float side, int overlay, int light) {
        VertexConsumer vc = ctx.bufferSource.getBuffer(PUPIL_TYPE);
        float pupilX = irisX + (gazeX * 0.12f) * cosT - (gazeY * 0.12f) * sinT;
        float pupilY = irisY + (gazeX * 0.12f) * sinT + (gazeY * 0.12f) * cosT;

        // Slit violently narrows like a predator locking onto prey!
        float slitWidthMult = lockingPlayer ? 0.34f : 0.48f;
        float pW = irisR * slitWidthMult;
        float pH = irisHalfH * 0.68f;
        emitRotatedQuad(vc, pose, mat, pupilX, pupilY, pW, pH, cosT, sinT, z, side,
                1.0f, 1.0f, 1.0f, 0.99f * fade, overlay, light);
    }

    /**
     * Violent Blood-Red Sun Iris with sharp inner-to-outer radial pulse waves.
     */
    private void renderBloodSunIris(
            RiftRenderContext ctx, PoseStack.Pose pose, Matrix4f mat,
            float ix, float iy, float rW, float rH, float fade,
            float side, float eps, int eyeSeed, int overlay, int light) {

        float time = ctx.time;
        float phase = hashFloat(eyeSeed + 41);

        // Base spiked blood-red solar iris
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(IRIS_SUN_TYPE);
            float z = side * eps * 1.8f;
            float spin = time * 0.022f + phase * Mth.TWO_PI;
            float breathe = 0.92f + 0.08f * Mth.sin(time * 0.18f + phase * 6.0f);
            emitRotatedQuad(vc, pose, mat, ix, iy, rW, rH, Mth.cos(spin), Mth.sin(spin), z, side,
                    breathe, breathe, breathe, 0.98f * fade, overlay, light);
        }

        // Expanding inner-to-outer blood-red solar shockwave pulses
        if (ctx.lod <= RiftRenderContext.LOD_MEDIUM) {
            VertexConsumer vc = ctx.bufferSource.getBuffer(SUN_PULSE_TYPE);
            float z = side * eps * 2.4f;
            int waves = (ctx.lod == RiftRenderContext.LOD_HIGH) ? 2 : 1;

            for (int wv = 0; wv < waves; wv++) {
                float p = (time * 0.036f + phase + wv * 0.5f) % 1.0f; // 0 (inner) -> 1 (outer)
                float scale = Mth.lerp(p, 0.30f, 1.06f);
                float waveAlpha = Mth.sin(p * Mth.PI) * 0.88f * fade;
                if (waveAlpha <= 0.02f) continue;

                float spin = -time * 0.024f + wv * 1.4f;
                emitRotatedQuad(vc, pose, mat, ix, iy, rW * scale, rH * scale,
                        Mth.cos(spin), Mth.sin(spin), z, side,
                        0.92f, 0.14f, 0.12f, waveAlpha, overlay, light);
            }
        }
    }

    /**
     * Multi-Colored Divided Chromatic Clock Iris (all 6 main colors simultaneously on the dial).
     */
    private void renderChronoClockIris(
            RiftRenderContext ctx, PoseStack.Pose pose, Matrix4f mat,
            float ix, float iy, float rW, float rH, float fade,
            float side, float eps, int eyeSeed, int overlay, int light) {

        VertexConsumer vc = ctx.bufferSource.getBuffer(IRIS_CLOCK_TYPE);
        float z = side * eps * 1.8f;
        // Keep the 6-sector chromatic dial crisp and vibrant at full true color (very slow eerie drift)
        float slowSpin = ctx.time * 0.004f + hashFloat(eyeSeed + 59) * Mth.TWO_PI;
        emitRotatedQuad(vc, pose, mat, ix, iy, rW, rH, Mth.cos(slowSpin), Mth.sin(slowSpin), z, side,
                1.0f, 1.0f, 1.0f, 0.98f * fade, overlay, light);
    }

    /**
     * Bold, unmistakable mechanically ticking clock hands (Hour, Minute, snapping Second hand)
     * with dark obsidian drop-outline + gleaming bright core, guaranteed CCW winding.
     */
    private void renderChronoClockHands(
            RiftRenderContext ctx, PoseStack.Pose pose, Matrix4f mat,
            float ix, float iy, float rW, float rH, float fade,
            float side, float eps, int eyeSeed, int overlay, int light) {

        float time = ctx.time;

        // Second hand: crisp 1-second mechanical tick (every 20 ticks) with spring recoil!
        float secRaw = time / 20.0f + (eyeSeed & 0x3F);
        int secStep = (int) Math.floor(secRaw);
        float secFrac = secRaw - secStep;
        float snapRecoil = (secFrac < 0.14f)
                ? Mth.sin((secFrac / 0.14f) * Mth.PI) * 0.09f
                : 0.0f;
        float secAngle = Mth.HALF_PI - (secStep + snapRecoil) * (Mth.TWO_PI / 60.0f);

        // Minute hand: stepped tick every 5 seconds for dramatic clockwork feel
        float minRaw = secRaw / 10.0f;
        int minStep = (int) Math.floor(minRaw);
        float minAngle = Mth.HALF_PI - minStep * (Mth.TWO_PI / 60.0f);

        // Hour hand
        float hourAngle = Mth.HALF_PI - (secRaw / 120.0f) * (Mth.TWO_PI / 12.0f);

        // Pass A: Dark obsidian drop-outline so the hands pop cleanly against ALL 6 bright colors!
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(HAND_OUTLINE_TYPE);
            float zOut = side * eps * 2.85f;
            emitClockHandCCW(vc, pose, mat, ix, iy, rW, rH, hourAngle, 0.56f, 0.088f, zOut, side,
                    0.02f, 0.02f, 0.04f, 0.95f * fade, overlay, light);
            emitClockHandCCW(vc, pose, mat, ix, iy, rW, rH, minAngle, 0.78f, 0.064f, zOut + side * eps * 0.08f, side,
                    0.02f, 0.02f, 0.04f, 0.95f * fade, overlay, light);
            emitClockHandCCW(vc, pose, mat, ix, iy, rW, rH, secAngle, 0.88f, 0.044f, zOut + side * eps * 0.16f, side,
                    0.02f, 0.02f, 0.04f, 0.95f * fade, overlay, light);
        }

        // Pass B: Razor-bright gleaming clockwork needle cores (CCW guaranteed, never culled!)
        {
            VertexConsumer vc = ctx.bufferSource.getBuffer(HAND_CORE_TYPE);
            float zCore = side * eps * 3.15f;
            // Hour hand (divine pale gold)
            emitClockHandCCW(vc, pose, mat, ix, iy, rW, rH, hourAngle, 0.54f, 0.048f, zCore, side,
                    0.96f, 0.86f, 0.56f, 0.98f * fade, overlay, light);
            // Minute hand (gleaming celestial ivory)
            emitClockHandCCW(vc, pose, mat, ix, iy, rW, rH, minAngle, 0.76f, 0.034f, zCore + side * eps * 0.10f, side,
                    0.96f, 0.96f, 1.00f, 0.98f * fade, overlay, light);
            // Second hand (razor-thin luminous opal-gold ticking needle)
            emitClockHandCCW(vc, pose, mat, ix, iy, rW, rH, secAngle, 0.86f, 0.020f, zCore + side * eps * 0.20f, side,
                    0.98f, 0.92f, 0.72f, 0.98f * fade, overlay, light);

            // Central gleaming gilded pivot pin
            float pinR = Math.min(rW, rH) * 0.072f;
            emitRotatedQuad(vc, pose, mat, ix, iy, pinR, pinR, 1.0f, 0.0f, zCore + side * eps * 0.30f, side,
                    0.98f, 0.92f, 0.72f, 0.98f * fade, overlay, light);
        }
    }

    /**
     * Emits a tapered clock hand quad with guaranteed CCW 2D winding so {@code RenderType.eyes}
     * never back-face culls it from either side of the rift.
     */
    private static void emitClockHandCCW(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float ix, float iy, float rW, float rH,
            float angle, float lengthFrac, float widthFrac,
            float z, float side,
            float r, float g, float b, float alpha,
            int overlay, int light) {
        float dirX = Mth.cos(angle);
        float dirY = Mth.sin(angle);
        float perpX = -dirY;
        float perpY = dirX;

        float x0 = ix - dirX * rW * 0.16f;
        float y0 = iy - dirY * rH * 0.16f;
        float x1 = ix + dirX * rW * lengthFrac;
        float y1 = iy + dirY * rH * lengthFrac;

        float hwBase = Math.min(rW, rH) * widthFrac;
        float hwTip = hwBase * 0.24f;

        // CCW order: (baseLeft -> baseRight -> tipRight -> tipLeft)
        float ax = x0 + perpX * hwBase, ay = y0 + perpY * hwBase;
        float bx = x0 - perpX * hwBase, by = y0 - perpY * hwBase;
        float cx = x1 - perpX * hwTip,  cy = y1 - perpY * hwTip;
        float dx = x1 + perpX * hwTip,  dy = y1 + perpY * hwTip;

        // Signed area guard guarantees CCW regardless of aspect ratio
        float cross = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        if (cross < 0.0f) {
            float tx = bx, ty = by;
            bx = dx; by = dy;
            dx = tx; dy = ty;
        }

        RiftApertureMesh.emitOrientedQuad(
                vc, pose, mat,
                ax, ay, 0.5f, 0.5f, alpha,
                bx, by, 0.5f, 0.5f, alpha,
                cx, cy, 0.5f, 0.5f, alpha,
                dx, dy, 0.5f, 0.5f, alpha,
                z, side, r, g, b, overlay, light
        );
    }

    private static void emitRotatedQuad(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float cx, float cy, float halfW, float halfH,
            float cosT, float sinT, float z, float side,
            float r, float g, float b, float alpha,
            int overlay, int light) {
        float x0 = cx + (-halfW * cosT - (-halfH) * sinT);
        float y0 = cy + (-halfW * sinT + (-halfH) * cosT);
        float x1 = cx + (halfW * cosT - (-halfH) * sinT);
        float y1 = cy + (halfW * sinT + (-halfH) * cosT);
        float x2 = cx + (halfW * cosT - halfH * sinT);
        float y2 = cy + (halfW * sinT + halfH * cosT);
        float x3 = cx + (-halfW * cosT - halfH * sinT);
        float y3 = cy + (-halfW * sinT + halfH * cosT);

        RiftApertureMesh.emitOrientedQuad(
                vc, pose, mat,
                x0, y0, 0.0f, 1.0f, alpha,
                x1, y1, 1.0f, 1.0f, alpha,
                x2, y2, 1.0f, 0.0f, alpha,
                x3, y3, 0.0f, 0.0f, alpha,
                z, side, r, g, b, overlay, light
        );
    }

    private static boolean isLockingPlayer(int seed, int step) {
        int h = hashInt(seed ^ (step * 1597334677));
        return Math.floorMod(h, 3) == 0;
    }

    private static float computeGazeX(int seed, int step, float viewLocalX, float side) {
        int h = hashInt(seed ^ (step * 1597334677));
        if (Math.floorMod(h, 3) == 0) {
            return Mth.clamp(viewLocalX * side * 1.15f, -0.9f, 0.9f);
        }
        return (hashFloat(h + 5) - 0.5f) * 1.85f;
    }

    private static float computeGazeY(int seed, int step, float viewLocalY) {
        int h = hashInt(seed ^ (step * 1597334677));
        if (Math.floorMod(h, 3) == 0) {
            return Mth.clamp(viewLocalY * 1.15f, -0.8f, 0.8f);
        }
        return (hashFloat(h + 13) - 0.5f) * 1.55f;
    }

    private static float quadCenterX(RiftApertureMesh mesh, int q) {
        int i = q * 4;
        return (mesh.x[i] + mesh.x[i + 1] + mesh.x[i + 2] + mesh.x[i + 3]) * 0.25f;
    }

    private static float quadCenterY(RiftApertureMesh mesh, int q) {
        int i = q * 4;
        return (mesh.y[i] + mesh.y[i + 1] + mesh.y[i + 2] + mesh.y[i + 3]) * 0.25f;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - Mth.clamp(t, 0.0f, 1.0f);
        return 1.0f - inv * inv * inv;
    }

    private static float smoothstep(float e0, float e1, float x) {
        float t = Mth.clamp((x - e0) / (e1 - e0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    private static int hashInt(int n) {
        n = (n ^ 61) ^ (n >>> 16);
        n += (n << 3);
        n ^= (n >>> 4);
        n *= 0x27d4eb2d;
        return n ^ (n >>> 15);
    }

    private static float hashFloat(int n) {
        return (hashInt(n) & 0x7FFFFFFF) / (float) 0x7FFFFFFF;
    }
}
