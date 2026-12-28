package net.ganyusbathwater.oririmod.scarlet;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Dynamic vanilla + modded mob pool for Abscess Heart wave summons.
 * Inspects BuiltInRegistries.ENTITY_TYPE once lazily, scores each eligible ground/combat mob
 * by its default MAX_HEALTH and ATTACK_DAMAGE attributes, and biases spawns toward stronger
 * mobs on higher difficulties.
 */
public final class AbscessMobPool {

    private record Entry(EntityType<?> type, double power) {
    }

    // Mobs that do not belong in an enclosed underground cave boss arena (aquatic, stationary, phasing, huge boss-tier)
    private static final Set<EntityType<?>> EXCLUDED_VANILLA = Set.of(
            EntityType.WARDEN,
            EntityType.ENDER_DRAGON,
            EntityType.WITHER,
            EntityType.ELDER_GUARDIAN,
            EntityType.GUARDIAN,
            EntityType.GHAST,
            EntityType.PHANTOM,
            EntityType.VEX,
            EntityType.SHULKER,
            EntityType.RAVAGER,
            EntityType.GIANT,
            EntityType.SLIME,
            EntityType.MAGMA_CUBE
    );

    @Nullable
    private static volatile List<Entry> cachedPool = null;
    private static double minPower = 10.0;
    private static double maxPower = 80.0;

    private AbscessMobPool() {
    }

    private static List<Entry> getPool() {
        List<Entry> pool = cachedPool;
        if (pool != null) {
            return pool;
        }
        synchronized (AbscessMobPool.class) {
            if (cachedPool != null) {
                return cachedPool;
            }
            List<Entry> built = new ArrayList<>();
            double minP = Double.MAX_VALUE;
            double maxP = 0.0;

            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                if (!isEligible(type)) {
                    continue;
                }
                double power = computePower(type);
                if (power <= 0.0) {
                    continue;
                }
                built.add(new Entry(type, power));
                if (power < minP) minP = power;
                if (power > maxP) maxP = power;
            }

            if (built.isEmpty()) {
                built.add(new Entry(EntityType.ZOMBIE, 33.5));
                built.add(new Entry(EntityType.SKELETON, 29.0));
                built.add(new Entry(EntityType.SPIDER, 25.0));
                minP = 25.0;
                maxP = 33.5;
            }

            minPower = minP;
            maxPower = Math.max(minP + 1.0, maxP);
            cachedPool = built;
            return built;
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean isEligible(EntityType<?> type) {
        if (!type.canSummon()) {
            return false;
        }
        if (EXCLUDED_VANILLA.contains(type)) {
            return false;
        }
        if (type == ModEntities.ABSCESS_HEART.get()
                || type == ModEntities.PUS_MINE.get()
                || type == ModEntities.MERMAID.get()
                || type == ModEntities.SILENT_NEREID.get()
                || type == ModEntities.SILENT_CLAM.get()
                || type == ModEntities.VENOMOUS_PLANT.get()
                || type == ModEntities.SPORE_BLOSSOM.get()) {
            return false;
        }
        if (type.is(ModTags.Entities.SCARLET_VARIANT_IMMUNE) || type.is(EntityTypeTags.AQUATIC)) {
            return false;
        }

        // Only reasonable cave-arena sizes
        if (type.getWidth() > 2.0F || type.getHeight() > 3.2F) {
            return false;
        }

        boolean isHostileOrCombat = type.getCategory() == MobCategory.MONSTER
                || type.is(ModTags.Entities.MONSTERS)
                || type.is(ModTags.Entities.DEMI_HUMANS)
                || type.is(ModTags.Entities.NOXUS_MOBS);
        if (!isHostileOrCombat) {
            return false;
        }

        return DefaultAttributes.hasSupplier((EntityType<? extends LivingEntity>) type);
    }

    @SuppressWarnings("unchecked")
    private static double computePower(EntityType<?> type) {
        try {
            AttributeSupplier supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
            double maxHp = supplier.hasAttribute(Attributes.MAX_HEALTH)
                    ? supplier.getBaseValue(Attributes.MAX_HEALTH)
                    : 20.0;
            if (maxHp < 6.0 || maxHp > 90.0) {
                return -1.0;
            }
            double atk = supplier.hasAttribute(Attributes.ATTACK_DAMAGE)
                    ? supplier.getBaseValue(Attributes.ATTACK_DAMAGE)
                    : 2.0;
            return maxHp + Math.max(0.0, atk) * 4.5;
        } catch (Throwable ignored) {
            return -1.0;
        }
    }

    /**
     * Instantiates a random vanilla or modded combat Mob weighted by world Difficulty.
     * Higher difficulty strongly increases the weight of higher-HP / higher-damage mobs.
     */
    @Nullable
    public static Mob createDifficultyWeightedMob(ServerLevel level, RandomSource random, Difficulty difficulty) {
        List<Entry> pool = getPool();
        double span = Math.max(1.0, maxPower - minPower);

        for (int attempt = 0; attempt < 6; attempt++) {
            double totalWeight = 0.0;
            double[] weights = new double[pool.size()];

            for (int i = 0; i < pool.size(); i++) {
                double norm = (pool.get(i).power() - minPower) / span; // [0..1]
                double w;
                if (difficulty == Difficulty.PEACEFUL || difficulty == Difficulty.EASY) {
                    w = Math.pow(1.15 - norm, 2.3);
                } else if (difficulty == Difficulty.NORMAL) {
                    w = 0.35 + (1.0 - Math.abs(norm - 0.48));
                } else {
                    // HARD or higher: strongly favor high-HP, high-attack-damage vanilla & modded mobs
                    w = 0.10 + Math.pow(norm + 0.15, 2.7) * 5.0;
                }
                weights[i] = Math.max(0.01, w);
                totalWeight += weights[i];
            }

            double roll = random.nextDouble() * totalWeight;
            EntityType<?> picked = pool.get(pool.size() - 1).type();
            for (int i = 0; i < pool.size(); i++) {
                roll -= weights[i];
                if (roll <= 0.0) {
                    picked = pool.get(i).type();
                    break;
                }
            }

            try {
                Entity created = picked.create(level);
                if (created instanceof Mob mob && ScarletInfectionManager.canBeScarletVariant(mob)) {
                    return mob;
                }
                if (created != null) {
                    created.discard();
                }
            } catch (Throwable ignored) {
                // Skip any external modded entity whose constructor throws outside its native environment
            }
        }

        // Guaranteed safe fallback
        return EntityType.ZOMBIE.create(level);
    }
}
