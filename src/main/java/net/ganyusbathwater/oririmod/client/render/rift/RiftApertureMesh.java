package net.ganyusbathwater.oririmod.client.render.rift;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Primitive-array quad mesh representing the exact open silhouette (aperture) of a rift
 * in normalized local coordinates: {@code x in [-0.5, 0.5]}, {@code y in [-0.5, 0.5]}.
 * <p>
 * Any {@code IRiftInteriorRenderer} renders into this mesh without needing to know which
 * {@code RiftFrameStyle} produced it.
 */
public final class RiftApertureMesh {

    public final int quadCount;
    public final float[] x;
    public final float[] y;
    public final float[] u;
    public final float[] v;
    /** 0.0 at the outer edge of the tear/crack, 1.0 deep in the center of the opening. */
    public final float[] edgeFactor;

    public RiftApertureMesh(int quadCount, float[] x, float[] y, float[] u, float[] v, float[] edgeFactor) {
        this.quadCount = quadCount;
        this.x = x;
        this.y = y;
        this.u = u;
        this.v = v;
        this.edgeFactor = edgeFactor;
    }

    /**
     * Emits a single quad with winding order automatically oriented toward {@code sideSign} (+1 or -1),
     * ensuring back-face culled passes (like {@code RenderType.entitySolid}) render cleanly from both sides.
     */
    public static void emitOrientedQuad(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float u0, float v0, float a0,
            float x1, float y1, float u1, float v1, float a1,
            float x2, float y2, float u2, float v2, float a2,
            float x3, float y3, float u3, float v3, float a3,
            float z, float sideSign,
            float r, float g, float b,
            int overlay, int light) {
        float nz = sideSign;
        if (sideSign >= 0.0f) {
            vc.addVertex(mat, x0, y0, z).setColor(r, g, b, a0).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            vc.addVertex(mat, x1, y1, z).setColor(r, g, b, a1).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            vc.addVertex(mat, x2, y2, z).setColor(r, g, b, a2).setUv(u2, v2).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            vc.addVertex(mat, x3, y3, z).setColor(r, g, b, a3).setUv(u3, v3).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
        } else {
            vc.addVertex(mat, x0, y0, z).setColor(r, g, b, a0).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            vc.addVertex(mat, x3, y3, z).setColor(r, g, b, a3).setUv(u3, v3).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            vc.addVertex(mat, x2, y2, z).setColor(r, g, b, a2).setUv(u2, v2).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            vc.addVertex(mat, x1, y1, z).setColor(r, g, b, a1).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
        }
    }
}
