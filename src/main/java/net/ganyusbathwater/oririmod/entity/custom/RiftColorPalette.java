package net.ganyusbathwater.oririmod.entity.custom;

/**
 * Preset dark-fantasy color palettes for {@link RiftEntity}.
 * Colors are tuned so that under Iris + Complementary Shaders:
 * - {@code voidBase} stays deep and dark without fog washout
 * - {@code stormPrimary}/{@code stormSecondary} stay rich and saturated on translucent passes
 * - {@code lightningCore}/{@code frameEdge} stay slightly below 1.0 luminance so Complementary's
 *   bloom creates a crisp dark-fantasy glow halo instead of blowing out to pure white.
 */
public enum RiftColorPalette {
    VOID_AMETHYST(
            "Abyssal Void",
            0x090312, // voidBase
            0x5E20A8, // stormPrimary
            0x9E47FF, // stormSecondary
            0xDFB8FF, // lightningCore
            0xB84DFF  // frameEdge
    ),
    BLOOD_ECLIPSE(
            "Blood Eclipse",
            0x120305,
            0x8F111E,
            0xD93025,
            0xFFBF9E,
            0xE02430
    ),
    ASTRAL_TEMPEST(
            "Astral Tempest",
            0x030B14,
            0x0F5D8C,
            0x27B5E8,
            0xC4F4FF,
            0x45D0FF
    ),
    SOLAR_CATACLYSM(
            "Solar Cataclysm",
            0x120A02,
            0x9E4B0A,
            0xE89B1E,
            0xFFE9AD,
            0xFFAE2B
    ),
    PLAGUE_VERDANT(
            "Blighted Maelstrom",
            0x031008,
            0x126E3F,
            0x29C76F,
            0xC8FFDB,
            0x3CE07E
    ),
    ASHEN_SOUL(
            "Ashen Soul",
            0x07090D,
            0x3D4F66,
            0x8BA6C4,
            0xE6F2FF,
            0xA8C8EB
    );

    private final String displayName;
    private final int voidBase;
    private final int stormPrimary;
    private final int stormSecondary;
    private final int lightningCore;
    private final int frameEdge;

    RiftColorPalette(String displayName, int voidBase, int stormPrimary, int stormSecondary,
                     int lightningCore, int frameEdge) {
        this.displayName = displayName;
        this.voidBase = voidBase;
        this.stormPrimary = stormPrimary;
        this.stormSecondary = stormSecondary;
        this.lightningCore = lightningCore;
        this.frameEdge = frameEdge;
    }

    public String getDisplayName() { return displayName; }
    public int getVoidBase() { return voidBase; }
    public int getStormPrimary() { return stormPrimary; }
    public int getStormSecondary() { return stormSecondary; }
    public int getLightningCore() { return lightningCore; }
    public int getFrameEdge() { return frameEdge; }

    public static float r(int rgb) { return ((rgb >> 16) & 0xFF) / 255.0f; }
    public static float g(int rgb) { return ((rgb >> 8) & 0xFF) / 255.0f; }
    public static float b(int rgb) { return (rgb & 0xFF) / 255.0f; }

    public static RiftColorPalette byId(int id) {
        RiftColorPalette[] values = values();
        return values[Math.floorMod(id, values.length)];
    }

    public RiftColorPalette next() {
        return byId(this.ordinal() + 1);
    }
}
