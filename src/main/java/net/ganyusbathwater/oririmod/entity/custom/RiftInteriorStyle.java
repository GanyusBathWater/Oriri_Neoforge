package net.ganyusbathwater.oririmod.entity.custom;

/**
 * Defines what dimension / visual phenomenon is drawn behind the rift's aperture.
 * Completely decoupled from {@link RiftFrameStyle} so new interior designs can be plugged
 * into any existing rift frame without changing frame geometry or culling logic.
 */
public enum RiftInteriorStyle {
    STORM("Storm"),
    VOID_EYES_SUN("Blood Sun Eyes"),
    VOID_EYES_CLOCK("Chrono Eyes"),
    STAR_SKY("Star Sky");

    private final String displayName;

    RiftInteriorStyle(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static RiftInteriorStyle byId(int id) {
        RiftInteriorStyle[] values = values();
        return values[Math.floorMod(id, values.length)];
    }

    public RiftInteriorStyle next() {
        return byId(this.ordinal() + 1);
    }
}
