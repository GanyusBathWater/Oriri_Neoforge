package net.ganyusbathwater.oririmod.entity.custom;

/**
 * Defines the four core planetary attack variants.
 * Visual style, radius, travel speed, and detonation behavior all derive from this enum.
 */
public enum PlanetaryVariant {
    SUN(0, 15.0f, 0.24f, 55, 16),
    SATURN(1, 5.5f, 0.62f, 55, 16),
    FROST_GIANT(2, 6.0f, 0.68f, 55, 16),
    VORTEX(3, 5.0f, 0.58f, 55, 16);

    private static final PlanetaryVariant[] VALUES = values();

    public final int id;
    /** Full expanded radius in blocks. */
    public final float fullRadius;
    /** Travel speed in blocks per tick after launch. */
    public final float travelSpeed;
    /** Charge duration in ticks before explosive expansion. */
    public final int chargeTicks;
    /** Expansion duration in ticks from small core to full radius. */
    public final int expandTicks;

    PlanetaryVariant(int id, float fullRadius, float travelSpeed, int chargeTicks, int expandTicks) {
        this.id = id;
        this.fullRadius = fullRadius;
        this.travelSpeed = travelSpeed;
        this.chargeTicks = chargeTicks;
        this.expandTicks = expandTicks;
    }

    public static PlanetaryVariant byId(int id) {
        if (id < 0 || id >= VALUES.length) {
            return SUN;
        }
        return VALUES[id];
    }
}
