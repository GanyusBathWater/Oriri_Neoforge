package net.ganyusbathwater.oririmod.client.render.singularity;

import net.ganyusbathwater.oririmod.util.SingularityTransitionTimeline;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Vector3f;

/**
 * Pure client-side state for the gigantic Sky Mode Singularity (Black Hole / White Hole +
 * 8-second cinematic bounce/collapse transition + shared debug scrub/speed/destruction settings).
 */
@OnlyIn(Dist.CLIENT)
public final class SkySingularityState {

    public static final int MODE_OFF = 0;
    public static final int MODE_BLACK = 1;
    public static final int MODE_WHITE = 2;

    private static int skyMode = MODE_OFF;
    private static boolean fullLensing = true;
    private static boolean gapProbe = false;

    // Shared debug tool settings (synced from server)
    private static float transitionSpeed = 1.0f; // 0.5x, 1.0x, 2.0x
    private static boolean scrubOverrideEnabled = false;
    private static float scrubMorphValue = 0.0f;
    private static boolean blockDestructionEnabled = true;

    // Active Sky Mode transition playback
    private static int transitionDir = SingularityTransitionTimeline.DIR_NONE;
    private static long transitionStartMs = 0L;
    private static float transitionDurationMs = SingularityTransitionTimeline.BASE_DURATION_SECONDS * 1000.0f;
    private static float lastCueU = -1.0f;

    // Default placement: opposite Earth on the horizon (elevation 0°, south-southwest)
    private static float dirX = (float) (-Math.sin(Math.toRadians(25.0)));
    private static float dirY = 0.0f;
    private static float dirZ = (float) (Math.cos(Math.toRadians(25.0)));

    // Geometry tuned for wide accretion disk + 2.0x sky visual scale
    private static float bhDistRs = 9.0f;
    private static float diskInnerRs = 2.9f;
    private static float diskOuterRs = 7.9f;
    private static float localDistortRadiusRs = 10.5f;
    private static float diskTiltRadians = (float) Math.toRadians(6.5);
    private static float sizeMultiplier = 2.0f;

    // Three customizable target RGB colors (0..1) + smoothly interpolated live colors
    private static float ringR = 1.00f, ringG = 0.88f, ringB = 0.58f;
    private static float innerR = 1.00f, innerG = 0.62f, innerB = 0.16f;
    private static float outerR = 0.74f, outerG = 0.18f, outerB = 0.03f;

    private static float smoothRingR = ringR, smoothRingG = ringG, smoothRingB = ringB;
    private static float smoothInnerR = innerR, smoothInnerG = innerG, smoothInnerB = innerB;
    private static float smoothOuterR = outerR, smoothOuterG = outerG, smoothOuterB = outerB;
    private static float skyDyeFade = 0.0f;
    private static float lastHoleMorph = 0.0f;
    private static long lastSmoothNs = 0L;

    private static boolean dirty = true;

    private SkySingularityState() {}

    public static boolean isEnabled() { return skyMode != MODE_OFF; }

    public static int getSkyMode() { return skyMode; }

    public static void setSkyMode(int mode) {
        int clamped = Mth.clamp(mode, MODE_OFF, MODE_WHITE);
        if (skyMode != clamped) {
            skyMode = clamped;
            if (skyMode == MODE_OFF) {
                transitionDir = SingularityTransitionTimeline.DIR_NONE;
            }
            dirty = true;
        }
    }

    public static void setEnabled(boolean value) {
        setSkyMode(value ? (skyMode == MODE_OFF ? MODE_BLACK : skyMode) : MODE_OFF);
    }

    public static boolean isWhiteMode() { return skyMode == MODE_WHITE; }

    public static boolean isTransitioning() {
        return transitionDir != SingularityTransitionTimeline.DIR_NONE;
    }

    public static void startSkyTransition(int direction, float speedMultiplier) {
        if (direction != SingularityTransitionTimeline.DIR_BLACK_TO_WHITE
                && direction != SingularityTransitionTimeline.DIR_WHITE_TO_BLACK) {
            return;
        }
        // Automatically ensure the Sky Hole is visible when starting a transition
        if (skyMode == MODE_OFF) {
            skyMode = (direction == SingularityTransitionTimeline.DIR_BLACK_TO_WHITE) ? MODE_BLACK : MODE_WHITE;
        }
        transitionDir = direction;
        transitionStartMs = System.currentTimeMillis();
        transitionDurationMs = (SingularityTransitionTimeline.BASE_DURATION_SECONDS / Math.max(0.25f, speedMultiplier)) * 1000.0f;
        lastCueU = -0.01f;
        dirty = true;
    }

    public static void cancelTransition() {
        transitionDir = SingularityTransitionTimeline.DIR_NONE;
        lastCueU = -1.0f;
    }

    /**
     * Evaluates the current Sky Mode morph/collapse/shockwave/flash sample and fires vanilla
     * sound cues, Anime Impact flash, and camera shake at exact keyframes.
     */
    public static SingularityTransitionTimeline.Sample sampleTransition(float timeSeconds) {
        if (scrubOverrideEnabled) {
            lastHoleMorph = scrubMorphValue;
            return new SingularityTransitionTimeline.Sample(scrubMorphValue, 1.0f, 0.0f, 0.0f);
        }

        if (transitionDir != SingularityTransitionTimeline.DIR_NONE) {
            float elapsedMs = (float) (System.currentTimeMillis() - transitionStartMs);
            float u = Mth.clamp(elapsedMs / Math.max(100.0f, transitionDurationMs), 0.0f, 1.0f);

            SingularitySoundDirector.updateCues(transitionDir, lastCueU, u, null);
            lastCueU = u;

            SingularityTransitionTimeline.Sample sample =
                    SingularityTransitionTimeline.evaluate(transitionDir, u, timeSeconds);

            if (u >= 1.0f) {
                skyMode = (transitionDir == SingularityTransitionTimeline.DIR_BLACK_TO_WHITE) ? MODE_WHITE : MODE_BLACK;
                transitionDir = SingularityTransitionTimeline.DIR_NONE;
                dirty = true;
            }
            lastHoleMorph = sample.holeMorph();
            return sample;
        }

        float m = (skyMode == MODE_WHITE) ? 1.0f : 0.0f;
        lastHoleMorph = m;
        return new SingularityTransitionTimeline.Sample(m, 1.0f, 0.0f, 0.0f);
    }

    /**
     * Advances smooth sky-dye fade-in/out and color preset interpolation each frame.
     */
    public static void updateSmoothState() {
        long now = System.nanoTime();
        float dt = (lastSmoothNs == 0L) ? 0.016f : Math.min(0.1f, (now - lastSmoothNs) / 1_000_000_000.0f);
        lastSmoothNs = now;

        float targetFade = isEnabled() ? 1.0f : 0.0f;
        float fadeRate = 0.95f * dt;
        if (skyDyeFade < targetFade) {
            skyDyeFade = Math.min(targetFade, skyDyeFade + fadeRate);
        } else if (skyDyeFade > targetFade) {
            skyDyeFade = Math.max(targetFade, skyDyeFade - fadeRate);
        }

        float colorLerp = Math.min(1.0f, dt * 4.5f);
        smoothRingR  = Mth.lerp(colorLerp, smoothRingR,  ringR);
        smoothRingG  = Mth.lerp(colorLerp, smoothRingG,  ringG);
        smoothRingB  = Mth.lerp(colorLerp, smoothRingB,  ringB);
        smoothInnerR = Mth.lerp(colorLerp, smoothInnerR, innerR);
        smoothInnerG = Mth.lerp(colorLerp, smoothInnerG, innerG);
        smoothInnerB = Mth.lerp(colorLerp, smoothInnerB, innerB);
        smoothOuterR = Mth.lerp(colorLerp, smoothOuterR, outerR);
        smoothOuterG = Mth.lerp(colorLerp, smoothOuterG, outerG);
        smoothOuterB = Mth.lerp(colorLerp, smoothOuterB, outerB);
    }

    public static float getSkyDyeStrength() { return skyDyeFade; }
    public static float getLastHoleMorph() { return lastHoleMorph; }

    // -------------------------------------------------------------------------
    // Shared Debug Tool Settings
    // -------------------------------------------------------------------------
    public static float getTransitionSpeed() { return transitionSpeed; }
    public static void setTransitionSpeed(float speed) {
        transitionSpeed = Mth.clamp(speed, 0.25f, 4.0f);
    }

    public static boolean isScrubOverrideEnabled() { return scrubOverrideEnabled; }
    public static void setScrubOverrideEnabled(boolean enabled) {
        if (scrubOverrideEnabled != enabled) {
            scrubOverrideEnabled = enabled;
            dirty = true;
        }
    }

    public static float getScrubMorphValue() { return scrubMorphValue; }
    public static void setScrubMorphValue(float val) {
        float clamped = Mth.clamp(val, 0.0f, 1.0f);
        if (Math.abs(scrubMorphValue - clamped) > 1e-4f) {
            scrubMorphValue = clamped;
            dirty = true;
        }
    }

    public static boolean isBlockDestructionEnabled() { return blockDestructionEnabled; }
    public static void setBlockDestructionEnabled(boolean enabled) {
        blockDestructionEnabled = enabled;
    }

    public static boolean isFullLensing() { return fullLensing; }
    public static void setFullLensing(boolean value) {
        if (fullLensing != value) {
            fullLensing = value;
            dirty = true;
        }
    }

    public static boolean isGapProbeEnabled() { return gapProbe; }
    public static void setGapProbe(boolean value) {
        if (gapProbe != value) {
            gapProbe = value;
            dirty = true;
        }
    }

    public static void setColors(
            float rR, float rG, float rB,
            float iR, float iG, float iB,
            float oR, float oG, float oB
    ) {
        ringR = rR; ringG = rG; ringB = rB;
        innerR = iR; innerG = iG; innerB = iB;
        outerR = oR; outerG = oG; outerB = oB;
        dirty = true;
    }

    public static void setColorsRgb(int ringRgb, int innerRgb, int outerRgb) {
        setColors(
                ((ringRgb >> 16) & 0xFF) / 255.0f, ((ringRgb >> 8) & 0xFF) / 255.0f, (ringRgb & 0xFF) / 255.0f,
                ((innerRgb >> 16) & 0xFF) / 255.0f, ((innerRgb >> 8) & 0xFF) / 255.0f, (innerRgb & 0xFF) / 255.0f,
                ((outerRgb >> 16) & 0xFF) / 255.0f, ((outerRgb >> 8) & 0xFF) / 255.0f, (outerRgb & 0xFF) / 255.0f
        );
    }

    public static void setDirection(float x, float y, float z) {
        Vector3f v = new Vector3f(x, y, z);
        if (v.lengthSquared() < 1e-6f) return;
        v.normalize();
        dirX = v.x;
        dirY = v.y;
        dirZ = v.z;
        dirty = true;
        SkySingularityRenderer.invalidatePatchMesh();
    }

    public static Vector3f getDirection(Vector3f dest) {
        return dest.set(dirX, dirY, dirZ).normalize();
    }

    public static float getBhDistRs() { return bhDistRs; }
    public static float getDiskInnerRs() { return diskInnerRs; }
    public static float getDiskOuterRs() { return diskOuterRs; }
    public static float getLocalDistortRadiusRs() { return localDistortRadiusRs; }
    public static float getDiskTiltRadians() { return diskTiltRadians; }
    public static float getSizeMultiplier() { return sizeMultiplier; }
    public static float getAngularScale() { return 1.0f / Math.max(0.25f, sizeMultiplier); }

    public static void setSizeMultiplier(float multiplier) {
        sizeMultiplier = Math.max(0.25f, Math.min(4.0f, multiplier));
        dirty = true;
    }

    public static float getRingR() { return smoothRingR; }
    public static float getRingG() { return smoothRingG; }
    public static float getRingB() { return smoothRingB; }
    public static float getInnerR() { return smoothInnerR; }
    public static float getInnerG() { return smoothInnerG; }
    public static float getInnerB() { return smoothInnerB; }
    public static float getOuterR() { return smoothOuterR; }
    public static float getOuterG() { return smoothOuterG; }
    public static float getOuterB() { return smoothOuterB; }

    public static boolean consumeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }
}
