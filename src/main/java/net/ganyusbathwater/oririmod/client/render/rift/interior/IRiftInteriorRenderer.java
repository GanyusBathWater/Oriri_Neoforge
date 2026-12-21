package net.ganyusbathwater.oririmod.client.render.rift.interior;

import net.ganyusbathwater.oririmod.client.render.rift.RiftApertureMesh;
import net.ganyusbathwater.oririmod.client.render.rift.RiftRenderContext;

/**
 * Renders whatever dimension or phenomenon lies *behind* a rift's aperture.
 * <p>
 * Implementations are completely decoupled from the rift's frame style: they receive only
 * the {@link RiftApertureMesh} provided by the active {@code IRiftFrameRenderer} and project
 * their visuals into those quads.
 */
public interface IRiftInteriorRenderer {

    void renderInterior(RiftRenderContext ctx, RiftApertureMesh aperture);
}
