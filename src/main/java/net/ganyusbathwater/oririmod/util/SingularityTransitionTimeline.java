package net.ganyusbathwater.oririmod.util;

import net.minecraft.util.Mth;

/**
 * Shared keyframed easing timeline for the 8-second Black Hole <-> White Hole cinematic transition
 * (Haggard-Rovelli quantum bounce for Black->White; Eardley instability collapse for White->Black).
 *
 * <p>Evaluated identically on both server (for explosion/debris triggers) and client (for shader
 * uniforms, Anime Impact flash, camera shake, and vanilla sound cues).</p>
 */
public final class SingularityTransitionTimeline {

    public static final float BASE_DURATION_SECONDS = 8.0f;

    /** Normalized progress where the bounce flash / snap-shut climax fires (5.5s / 8.0s). */
    public static final float CLIMAX_U = 5.5f / 8.0f; // 0.6875f

    public static final int DIR_NONE = 0;
    public static final int DIR_BLACK_TO_WHITE = 1;
    public static final int DIR_WHITE_TO_BLACK = -1;

    public record Sample(
            float holeMorph,
            float collapseScale,
            float shockwaveRadius,
            float flashBoost
    ) {}

    private SingularityTransitionTimeline() {}

    /**
     * Evaluates the continuous transition curve at normalized progress {@code u} in {@code [0..1]}.
     */
    public static Sample evaluate(int direction, float u, float timeSeconds) {
        u = Mth.clamp(u, 0.0f, 1.0f);
        if (direction == DIR_BLACK_TO_WHITE) {
            return evalBlackToWhite(u, timeSeconds);
        } else if (direction == DIR_WHITE_TO_BLACK) {
            return evalWhiteToBlack(u, timeSeconds);
        }
        return new Sample(0.0f, 1.0f, 0.0f, 0.0f);
    }

    private static Sample evalBlackToWhite(float u, float t) {
        // Phase 1: Tension (0.0s .. 2.5s -> u = 0.0 .. 0.3125)
        if (u < 0.3125f) {
            float p = u / 0.3125f;
            float tremor = 1.0f + 0.035f * (float) Math.sin(t * 16.0f) * p;
            float flash = 0.35f * p * p;
            return new Sample(0.0f, tremor, 0.0f, flash);
        }
        // Phase 2: Collapse (2.5s .. 5.0s -> u = 0.3125 .. 0.625)
        if (u < 0.625f) {
            float p = (u - 0.3125f) / 0.3125f;
            float morph = 0.14f * p * p;
            float scale = Mth.lerp(easeInCubic(p), 1.0f, 0.09f);
            float flash = Mth.lerp(p, 0.35f, 0.90f);
            return new Sample(morph, scale, 0.0f, flash);
        }
        // Phase 3: Singularity Point / Silence (5.0s .. 5.5s -> u = 0.625 .. 0.6875)
        if (u < CLIMAX_U) {
            float p = (u - 0.625f) / 0.0625f;
            float morph = Mth.lerp(p, 0.14f, 0.32f);
            float scale = Mth.lerp(p, 0.09f, 0.075f);
            float flash = Mth.lerp(p, 0.90f, 1.0f);
            return new Sample(morph, scale, 0.0f, flash);
        }
        // Phase 4: Bounce Flash + White Hole Emergence (5.5s .. 8.0s -> u = 0.6875 .. 1.0)
        float p = (u - CLIMAX_U) / (1.0f - CLIMAX_U);
        float morph = Mth.lerp(easeOutCubic(Math.min(1.0f, p * 1.45f)), 0.32f, 1.0f);
        float scale;
        if (p < 0.35f) {
            float q = p / 0.35f;
            scale = Mth.lerp(easeOutCubic(q), 0.075f, 1.18f);
        } else {
            float q = (p - 0.35f) / 0.65f;
            scale = Mth.lerp(easeInOutCubic(q), 1.18f, 1.0f);
        }
        float shockwave = Mth.lerp(easeOutQuad(p), 0.6f, 24.0f);
        float flash = Mth.lerp(easeOutQuad(p), 1.0f, 0.0f);
        return new Sample(morph, scale, shockwave, flash);
    }

    private static Sample evalWhiteToBlack(float u, float t) {
        // Phase 1: Instability (0.0s .. 2.5s -> u = 0.0 .. 0.3125)
        if (u < 0.3125f) {
            float p = u / 0.3125f;
            float flicker = 0.5f + 0.5f * (float) Math.sin(t * 24.0f);
            float morph = 1.0f - 0.10f * p * flicker;
            float scale = 1.0f - 0.04f * p;
            float flash = 0.25f * p * flicker;
            return new Sample(morph, scale, 0.0f, flash);
        }
        // Phase 2: Infall (2.5s .. 5.0s -> u = 0.3125 .. 0.625)
        if (u < 0.625f) {
            float p = (u - 0.3125f) / 0.3125f;
            float morph = Mth.lerp(easeInOutCubic(p), 0.92f, 0.16f);
            float scale = Mth.lerp(easeInCubic(p), 0.96f, 0.14f);
            float flash = Mth.lerp(p, 0.25f, 0.55f);
            return new Sample(morph, scale, 0.0f, flash);
        }
        // Phase 3: Snap Shut (5.0s .. 5.5s -> u = 0.625 .. 0.6875)
        if (u < CLIMAX_U) {
            float p = (u - 0.625f) / 0.0625f;
            float morph = Mth.lerp(p, 0.16f, 0.0f);
            float scale = Mth.lerp(p, 0.14f, 0.11f);
            float flash = Mth.lerp(p, 0.55f, 0.0f);
            return new Sample(morph, scale, 0.0f, flash);
        }
        // Phase 4: Black Hole Re-emergence (5.5s .. 8.0s -> u = 0.6875 .. 1.0)
        float p = (u - CLIMAX_U) / (1.0f - CLIMAX_U);
        float scale;
        if (p < 0.45f) {
            float q = p / 0.45f;
            scale = Mth.lerp(easeOutCubic(q), 0.11f, 1.08f);
        } else {
            float q = (p - 0.45f) / 0.55f;
            scale = Mth.lerp(easeInOutCubic(q), 1.08f, 1.0f);
        }
        float shockwave = Mth.lerp(easeOutQuad(p), 0.6f, 22.0f);
        return new Sample(0.0f, scale, shockwave, 0.0f);
    }

    private static float easeInCubic(float x) {
        return x * x * x;
    }

    private static float easeOutCubic(float x) {
        float inv = 1.0f - x;
        return 1.0f - inv * inv * inv;
    }

    private static float easeInOutCubic(float x) {
        return x < 0.5f ? 4.0f * x * x * x : 1.0f - (float) Math.pow(-2.0f * x + 2.0f, 3) * 0.5f;
    }

    private static float easeOutQuad(float x) {
        float inv = 1.0f - x;
        return 1.0f - inv * inv;
    }
}
