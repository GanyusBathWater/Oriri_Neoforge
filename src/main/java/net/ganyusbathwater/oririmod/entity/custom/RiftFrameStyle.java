package net.ganyusbathwater.oririmod.entity.custom;

/**
 * Defines how reality itself is broken around a {@link RiftEntity}.
 * Completely decoupled from {@link RiftInteriorStyle} (what is visible through the break).
 */
public enum RiftFrameStyle {
    BRUTE_FORCE("Brute Force Tear"),
    CRACKED_GLASS("Cracked Glass");

    private final String displayName;

    RiftFrameStyle(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static RiftFrameStyle byId(int id) {
        RiftFrameStyle[] values = values();
        return values[Math.floorMod(id, values.length)];
    }

    public RiftFrameStyle next() {
        return byId(this.ordinal() + 1);
    }
}
