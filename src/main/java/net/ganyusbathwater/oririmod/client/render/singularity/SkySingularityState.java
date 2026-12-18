package net.ganyusbathwater.oririmod.client.render.singularity;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Vector3f;

/**
 * Pure client-side state for the gigantic Sky Mode Singularity black hole.
 *
 * <p>Default placement sits directly on the horizon at south-southwest (azimuth 25° west of south,
 * opposite the Lunar Skybox's Earth at 25° east of north), spanning roughly 1/3 of the sky (~120° disk,
 * ~36° shadow) so the glowing accretion disk aligns smoothly along the terrain horizon.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class SkySingularityState {

    private static boolean enabled = false;
    private static boolean fullLensing = true;
    private static boolean gapProbe = false;

    // Default placement: opposite Earth on the horizon (elevation 0°, south-southwest)
    private static float dirX = (float) (-Math.sin(Math.toRadians(25.0)));
    private static float dirY = 0.0f;
    private static float dirZ = (float) (Math.cos(Math.toRadians(25.0)));

    // Geometry tuned for wide accretion disk + 2.0x sky visual scale (double original size)
    private static float bhDistRs = 9.0f;
    private static float diskInnerRs = 2.9f;
    private static float diskOuterRs = 7.9f;
    private static float localDistortRadiusRs = 10.5f;
    private static float diskTiltRadians = (float) Math.toRadians(6.5);
    private static float sizeMultiplier = 2.0f;

    // Three customizable RGB colors (0..1)
    private static float ringR = 1.00f, ringG = 0.88f, ringB = 0.58f;
    private static float innerR = 1.00f, innerG = 0.62f, innerB = 0.16f;
    private static float outerR = 0.74f, outerG = 0.18f, outerB = 0.03f;

    private static boolean dirty = true;

    private SkySingularityState() {}

    public static boolean isEnabled() { return enabled; }

    public static boolean toggle() {
        enabled = !enabled;
        dirty = true;
        return enabled;
    }

    public static void setEnabled(boolean value) {
        if (enabled != value) {
            enabled = value;
            dirty = true;
        }
    }

    public static boolean isFullLensing() { return fullLensing; }

    public static boolean toggleLensingMode() {
        fullLensing = !fullLensing;
        dirty = true;
        return fullLensing;
    }

    public static void setFullLensing(boolean value) {
        if (fullLensing != value) {
            fullLensing = value;
            dirty = true;
        }
    }

    public static boolean isGapProbeEnabled() { return gapProbe; }

    public static boolean toggleGapProbe() {
        gapProbe = !gapProbe;
        dirty = true;
        return gapProbe;
    }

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

    public static float getRingR() { return ringR; }
    public static float getRingG() { return ringG; }
    public static float getRingB() { return ringB; }
    public static float getInnerR() { return innerR; }
    public static float getInnerG() { return innerG; }
    public static float getInnerB() { return innerB; }
    public static float getOuterR() { return outerR; }
    public static float getOuterG() { return outerG; }
    public static float getOuterB() { return outerB; }

    public static boolean consumeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }
}
