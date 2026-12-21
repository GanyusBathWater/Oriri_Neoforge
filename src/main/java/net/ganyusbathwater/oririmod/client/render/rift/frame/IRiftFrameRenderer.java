package net.ganyusbathwater.oririmod.client.render.rift.frame;

import net.ganyusbathwater.oririmod.client.render.rift.RiftApertureMesh;
import net.ganyusbathwater.oririmod.client.render.rift.RiftRenderContext;

/**
 * Defines how reality itself is broken around a rift.
 * <p>
 * Responsibilities:
 * <ol>
 *     <li>Provide the cached {@link RiftApertureMesh} describing the open hole/fissures.</li>
 *     <li>Render the foreground reality-break effects (ripped edges, tendrils, glass shards, rim glow)
 *         after the active {@code IRiftInteriorRenderer} has painted what lies behind the break.</li>
 * </ol>
 */
public interface IRiftFrameRenderer {

    RiftApertureMesh getApertureMesh(int seed, int lod);

    void renderFrame(RiftRenderContext ctx);
}
