package net.ganyusbathwater.oririmod.util;

import net.ganyusbathwater.oririmod.entity.IcicleEntity;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import java.util.Iterator;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Utility for spawning an icicle storm attack.
 * <p>
 * Designed to be called from both the Staff of the Eternal Ice and future boss
 * entities.
 * Usage: {@code IcicleStormUtil.unleash(serverLevel, targetPos, ownerEntity);}
 */
public final class IcicleStormUtil {

    private static final int SPAWN_HEIGHT = 10; // blocks above target
    private static final int DELAY_BETWEEN_WAVES = 20; // 1 second between each wave (4 seconds total for 5 waves)

    private static final double[] RING_RADII = { 0, 3, 5, 7, 9, 11 };
    private static final int[] ICICLES_PER_RING = { 1, 6, 10, 14, 18, 22 };

    // Cleaner, telegraphed boss rings (fewer overlapping entities, clear dodge lanes)
    private static final double[] BOSS_RING_RADII = { 0.0, 3.0, 5.5, 8.0, 10.5 };
    private static final int[] BOSS_ICICLES_PER_RING = { 1, 6, 9, 12, 15 };

    private IcicleStormUtil() {
    }

    public static void unleash(ServerLevel level, BlockPos target, LivingEntity owner, int levelOfWeapon) {
        int ownerId = owner != null ? owner.getId() : 0;
        int waveCount = levelOfWeapon >= 2 ? 6 : 5;
        boolean fastFall = levelOfWeapon >= 3;

        for (int wave = 0; wave < waveCount; wave++) {
            spawnWave(level, target, wave, ownerId, fastFall, RING_RADII, ICICLES_PER_RING, 12.0f, 0, false, false);
        }
    }

    /**
     * Boss-tuned Icicle Storm with ground AoE indicators, ColdAura stacks, Noxus ally immunity,
     * and readable expanding ring waves.
     */
    public static void unleashBoss(ServerLevel level, BlockPos target, LivingEntity owner,
                                   boolean fastFall, int maxRings, float damage, int coldAuraStacks) {
        int ownerId = owner != null ? owner.getId() : 0;
        int rings = Math.min(Math.max(1, maxRings), BOSS_RING_RADII.length);

        for (int wave = 0; wave < rings; wave++) {
            spawnWave(level, target, wave, ownerId, fastFall, BOSS_RING_RADII, BOSS_ICICLES_PER_RING,
                    damage, coldAuraStacks, true, true);
        }
    }

    private static void spawnWave(ServerLevel level, BlockPos target, int wave, int ownerId, boolean fastFall,
                                  double[] radii, int[] counts, float damage, int coldStacks,
                                  boolean noxusOwned, boolean showIndicator) {
        double radius = radii[wave];
        int count = counts[wave];

        if (wave == 0) {
            spawnIcicle(level, target, target.getX() + 0.5, target.getZ() + 0.5, ownerId, wave, fastFall,
                    damage, coldStacks, noxusOwned, showIndicator);
        } else {
            double phaseOffset = (wave % 2 == 1) ? (Math.PI / count) : 0.0;
            for (int i = 0; i < count; i++) {
                double angle = (2.0 * Math.PI * i) / count + phaseOffset;
                double x = target.getX() + 0.5 + Math.cos(angle) * radius;
                double z = target.getZ() + 0.5 + Math.sin(angle) * radius;
                spawnIcicle(level, target, x, z, ownerId, wave, fastFall,
                        damage, coldStacks, noxusOwned, showIndicator);
            }
        }
    }

    private static void spawnIcicle(ServerLevel level, BlockPos target, double x, double z, int ownerId,
                                    int wave, boolean fastFall, float damage, int coldStacks,
                                    boolean noxusOwned, boolean showIndicator) {
        IcicleEntity icicle = ModEntities.ICICLE.get().create(level);
        if (icicle == null)
            return;

        double spawnY = target.getY() + SPAWN_HEIGHT;
        icicle.moveTo(x, spawnY, z, 0f, 0f);
        icicle.setDeltaMovement(Vec3.ZERO);
        icicle.configure(target);
        icicle.setOwnerId(ownerId);
        icicle.setFastFall(fastFall);
        icicle.setDamage(damage);
        icicle.setColdAuraStacks(coldStacks);
        icicle.setNoxusOwned(noxusOwned);
        icicle.setShowGroundIndicator(showIndicator);

        int delay = fastFall ? 9 : 14;
        int baseFloat = fastFall ? 16 : 24;
        int floatTicks = baseFloat + (wave * delay);
        icicle.setFloatingTicks(floatTicks);

        level.addFreshEntity(icicle);

        // Every single icicle materializes out of its own individual WATER portal gate, staggered per ring!
        int portalDelay = Math.max(0, wave * delay - 2);
        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                level, new Vec3(x, spawnY + 0.65, z), new Vec3(0, -1, 0),
                ElementalMagicCircleType.WATER, ElementalMagicCircleType.Mode.PORTAL_GATE,
                0.85f, baseFloat + 12, 8, portalDelay);
    }
}
