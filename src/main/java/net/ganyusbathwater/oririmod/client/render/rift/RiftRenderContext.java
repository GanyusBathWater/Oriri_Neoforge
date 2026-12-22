package net.ganyusbathwater.oririmod.client.render.rift;

import com.mojang.blaze3d.vertex.PoseStack;
import net.ganyusbathwater.oririmod.entity.custom.RiftColorPalette;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Reusable per-frame render context passed to both {@code IRiftInteriorRenderer} and
 * {@code IRiftFrameRenderer}. Mutated in-place by {@link RiftRenderer} to avoid per-frame allocations.
 */
public final class RiftRenderContext {

    public static final int LOD_HIGH = 0;
    public static final int LOD_MEDIUM = 1;
    public static final int LOD_LOW = 2;

    public PoseStack poseStack;
    public MultiBufferSource bufferSource;
    public RiftColorPalette palette;

    public float width;
    public float height;
    public float openProgress;
    public float time;
    public int seed;
    public int lod;

    /** +1.0f when camera is on the rift's +Z side, -1.0f when on the -Z side. */
    public float sideSign;

    /** Normalized camera-to-rift direction expressed in the rift's local plane space. */
    public float viewLocalX;
    public float viewLocalY;
    public float viewLocalZ;

    /** Exact unnormalized camera position in the rift's local space (blocks), for perspective-correct 3D parallax. */
    public float camLocalPosX;
    public float camLocalPosY;
    public float camLocalPosZ;

    /** Distance-scaled tiny Z-layer separation to eliminate Z-fighting at 2..80 block scales. */
    public float zEpsilon;

    public boolean shadersActive;

    public float getMaxDimension() {
        return Math.max(width, height);
    }
}
