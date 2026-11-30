package net.ganyusbathwater.oririmod.events.disaster;

import net.ganyusbathwater.oririmod.entity.EyeOfTheStormEntity;
import net.ganyusbathwater.oririmod.entity.MeteorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;

/**
 * Tracks active natural disaster state AND spell/boss atmospheric sky overrides
 * (big Meteor Staff ember-orange sky, Blizza Eye of the Storm frost-blue atmosphere)
 * for vanilla and Iris shader sky/fog color pipelines.
 */
public final class ClientDisasterState {

    private static final Vector3f METEOR_ORANGE_SKY   = new Vector3f(0.85F, 0.22F, 0.06F);
    private static final Vector3f FROST_STORM_SKY     = new Vector3f(0.68F, 0.86F, 0.96F);
    private static final Vector3f PALEBORN_ECLIPSE_SKY = new Vector3f(0.012F, 0.010F, 0.028F);

    private static NaturalDisasterType activeType = NaturalDisasterType.NONE;
    private static NaturalDisasterType lastActiveType = NaturalDisasterType.NONE;
    private static int ticksRemaining = 0;
    private static int totalDuration = 0;
    private static float transitionProgress = 0.0f;

    // Spell & boss atmospheric sky overrides (works in all dimensions, including boss dungeons)
    private static float meteorSkyProgress = 0.0f;
    private static float frostStormSkyProgress = 0.0f;
    private static float palebornSkyProgress = 0.0f;

    private ClientDisasterState() {}

    public static void update(NaturalDisasterType type, int remaining, int duration) {
        if (type != null && type != NaturalDisasterType.NONE) {
            lastActiveType = type;
        }
        activeType = type != null ? type : NaturalDisasterType.NONE;
        ticksRemaining = remaining;
        totalDuration = duration;
    }

    public static NaturalDisasterType getActiveType() {
        return activeType;
    }

    public static NaturalDisasterType getLastActiveType() {
        return lastActiveType;
    }

    public static boolean isDisasterActive() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !DisasterSafetyUtil.isDisasterDimension(mc.level.dimension())) {
            return false;
        }
        return activeType != null && activeType != NaturalDisasterType.NONE && ticksRemaining > 0;
    }

    public static int getTicksRemaining() {
        return ticksRemaining;
    }

    public static int getTotalDuration() {
        return totalDuration;
    }

    public static float getTransitionProgress() {
        Minecraft mc = Minecraft.getInstance();
        float disasterProg = (mc.level != null && DisasterSafetyUtil.isDisasterDimension(mc.level.dimension()))
                ? transitionProgress : 0.0f;
        return Math.max(Math.max(disasterProg, palebornSkyProgress), Math.max(meteorSkyProgress, frostStormSkyProgress));
    }

    /**
     * Ticked once per client tick in OririClient.onClientTick (20 times per second).
     */
    public static void tick() {
        if (isDisasterActive()) {
            if (ticksRemaining > 0) {
                ticksRemaining--;
            }
            if (transitionProgress < 1.0f) {
                transitionProgress = Math.min(1.0f, transitionProgress + 0.04f); // ~0.5s fade in
            }
        } else {
            if (transitionProgress > 0.0f) {
                transitionProgress = Math.max(0.0f, transitionProgress - 0.04f); // ~0.5s fade out
            }
        }

        // Detect active Paleborn Retribution, big Meteor Staff meteors, or nearby Blizza Eye of the Storm
        boolean palebornActive = false;
        boolean bigMeteorActive = false;
        boolean frostStormActive = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            for (Entity ent : mc.level.entitiesForRendering()) {
                if (!ent.isAlive()) continue;
                if (ent instanceof net.ganyusbathwater.oririmod.entity.custom.PalebornRetributionEntity p) {
                    if (p.distanceToSqr(mc.player) <= 520.0 * 520.0) {
                        palebornActive = true;
                    }
                } else if (ent instanceof MeteorEntity m && m.hasVisualOverhaul()) {
                    if (m.distanceToSqr(mc.player) <= 220.0 * 220.0) {
                        bigMeteorActive = true;
                    }
                } else if (ent instanceof EyeOfTheStormEntity storm) {
                    if (storm.distanceToSqr(mc.player) <= 38.0 * 38.0) {
                        frostStormActive = true;
                    }
                }
            }
        }

        if (palebornActive) {
            // Smooth ~2.8s cinematic fade into pitch-dark cosmic eclipse as the light herald ascends
            palebornSkyProgress = Math.min(0.97f, palebornSkyProgress + 0.018f);
        } else if (palebornSkyProgress > 0.0f) {
            palebornSkyProgress = Math.max(0.0f, palebornSkyProgress - 0.016f);
        }

        if (bigMeteorActive) {
            meteorSkyProgress = Math.min(1.0f, meteorSkyProgress + 0.08f); // Fast dramatic ~0.6s ramp into ember sky
        } else if (meteorSkyProgress > 0.0f) {
            meteorSkyProgress = Math.max(0.0f, meteorSkyProgress - 0.035f); // Lingers ~1.4s after impact
        }

        if (frostStormActive) {
            frostStormSkyProgress = Math.min(0.55f, frostStormSkyProgress + 0.035f);
        } else if (frostStormSkyProgress > 0.0f) {
            frostStormSkyProgress = Math.max(0.0f, frostStormSkyProgress - 0.035f);
        }
    }

    public static float getPalebornSkyProgress() {
        return palebornSkyProgress;
    }

    public static Vector3f getSkyColor() {
        // Paleborn Retribution plunges the heavens into a deep abyssal eclipse so golden light blazes in contrast
        if (palebornSkyProgress > 0.01f) {
            return PALEBORN_ECLIPSE_SKY;
        }

        // Big Meteor Staff descent overrides sky to apocalyptic burning ember orange
        if (meteorSkyProgress > 0.01f) {
            return METEOR_ORANGE_SKY;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean inDisasterDim = mc.level != null && DisasterSafetyUtil.isDisasterDimension(mc.level.dimension());
        if (inDisasterDim && transitionProgress > 0.0f) {
            NaturalDisasterType typeToUse = isDisasterActive() ? activeType : lastActiveType;
            if (typeToUse != null && typeToUse != NaturalDisasterType.NONE) {
                return switch (typeToUse) {
                    case METEOR_SHOWER -> METEOR_ORANGE_SKY;
                    case TORNADO -> new Vector3f(0.38F, 0.32F, 0.25F);
                    case LIGHTNING_STORM -> new Vector3f(0.06F, 0.06F, 0.10F);
                    case SNOWSTORM -> new Vector3f(0.82F, 0.86F, 0.94F);
                    case EARTHQUAKE -> new Vector3f(0.42F, 0.38F, 0.34F);
                    default -> null;
                };
            }
        }

        // Blizza's Eye of the Storm subtle freezing frost-blue sky tint
        if (frostStormSkyProgress > 0.01f) {
            return FROST_STORM_SKY;
        }

        return null;
    }
}
