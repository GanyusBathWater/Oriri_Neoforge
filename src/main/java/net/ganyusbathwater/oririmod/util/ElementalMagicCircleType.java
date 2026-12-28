package net.ganyusbathwater.oririmod.util;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.resources.ResourceLocation;

/**
 * Shared visual definition of the 6 elemental magic circles for Oriri's elemental boss roster.
 * Each element carries its primary, secondary, and blazing core RGB palette plus its rune texture.
 */
public enum ElementalMagicCircleType {
    WATER(
            0xFF_29B6F6, 0xFF_81D4FA, 0xFF_E1F5FE,
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/effect/magic_circles/water_ground.png")
    ),
    NATURE(
            0xFF_2E7D32, 0xFF_76FF03, 0xFF_DCEDC8,
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/effect/magic_circles/nature_ground.png")
    ),
    LIGHT(
            0xFF_FFC107, 0xFF_FFEE58, 0xFF_FFFDE7,
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/effect/magic_circles/light_ground.png")
    ),
    DARKNESS(
            0xFF_6A1B9A, 0xFF_BA68C8, 0xFF_F3E5F5,
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/effect/magic_circles/darkness_ground.png")
    ),
    FIRE(
            0xFF_D84315, 0xFF_FF8F00, 0xFF_FFF59D,
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/effect/magic_circles/fire_ground.png")
    ),
    EARTH(
            0xFF_A15C28, 0xFF_FFB300, 0xFF_FFE082,
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/effect/magic_circles/earth_ground.png")
    );

    public enum Mode {
        /** Flat ground summoning seal that etches itself in and dissolves into arc shards. */
        GROUND_SEAL,
        /** Oriented 3D projectile portal with a telescoping front aperture ring. */
        PORTAL_GATE,
        /** Huge overhead dual-depth sky gate for colossal descending attacks. */
        SKY_GATE,
        /** Rapidly expanding radial shockwave ring for eruptions & Phase 2 transitions. */
        SHOCKWAVE_RING,
        /** Hollow outer aiming ring with zero center texture/lines for clear crosshair sightlines. */
        AIM_RING
    }

    public final int primaryArgb;
    public final int secondaryArgb;
    public final int coreArgb;
    public final ResourceLocation runeTexture;

    ElementalMagicCircleType(int primaryArgb, int secondaryArgb, int coreArgb, ResourceLocation runeTexture) {
        this.primaryArgb = primaryArgb;
        this.secondaryArgb = secondaryArgb;
        this.coreArgb = coreArgb;
        this.runeTexture = runeTexture;
    }

    public float primaryR()   { return ((primaryArgb   >> 16) & 0xFF) / 255.0f; }
    public float primaryG()   { return ((primaryArgb   >>  8) & 0xFF) / 255.0f; }
    public float primaryB()   { return ( primaryArgb          & 0xFF) / 255.0f; }

    public float secondaryR() { return ((secondaryArgb >> 16) & 0xFF) / 255.0f; }
    public float secondaryG() { return ((secondaryArgb >>  8) & 0xFF) / 255.0f; }
    public float secondaryB() { return ( secondaryArgb        & 0xFF) / 255.0f; }

    public float coreR()      { return ((coreArgb      >> 16) & 0xFF) / 255.0f; }
    public float coreG()      { return ((coreArgb      >>  8) & 0xFF) / 255.0f; }
    public float coreB()      { return ( coreArgb             & 0xFF) / 255.0f; }

    public static ElementalMagicCircleType forAbility(MagicBoltAbility ability) {
        if (ability == null) return LIGHT;
        return switch (ability) {
            case ETERNAL_ICE -> WATER;
            case ENDER, SONIC -> DARKNESS;
            case BLAZE, EXPLOSIVE, METEOR,
                 AMATEUR_FIREBALL, APPRENTICE_FIREBALL, JOURNEYMAN_FIREBALL, WISE_FIREBALL -> FIRE;
            case NORMAL, SEPSIS -> LIGHT;
        };
    }

    public static ElementalMagicCircleType forSummonProfile(Object profile) {
        if (profile == null) return DARKNESS;
        String name = profile.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT);
        if (name.contains("blaze")) return FIRE;
        if (name.contains("eye") || name.contains("plant") || name.contains("ivy")) return NATURE;
        if (name.contains("golem")) return EARTH;
        if (name.contains("slime")) return WATER;
        return DARKNESS;
    }

    public static ElementalMagicCircleType fromCombatElement(net.ganyusbathwater.oririmod.combat.Element element) {
        if (element == null) return DARKNESS;
        return switch (element) {
            case FIRE     -> FIRE;
            case NATURE   -> NATURE;
            case EARTH    -> EARTH;
            case WATER    -> WATER;
            case LIGHT    -> LIGHT;
            case DARKNESS -> DARKNESS;
            default       -> LIGHT;
        };
    }
}
