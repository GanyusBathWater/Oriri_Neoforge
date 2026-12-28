package net.ganyusbathwater.oririmod.util;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.MagicBoltEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.PriorityQueue;

@EventBusSubscriber(modid = OririMod.MOD_ID)
public final class HellStaffBurstUtil {

    private record PendingBurst(ServerLevel level, LivingEntity owner, boolean explosive,
                                Vec3 lockedOrigin, float lockedYaw, float lockedPitch, int executeTick) {
    }

    private static final PriorityQueue<PendingBurst> PENDING_BURSTS = new PriorityQueue<>(
            java.util.Comparator.comparingInt(PendingBurst::executeTick));
    private static int currentTick = 0;

    private HellStaffBurstUtil() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        currentTick++;

        synchronized (PENDING_BURSTS) {
            while (!PENDING_BURSTS.isEmpty()) {
                PendingBurst peek = PENDING_BURSTS.peek();
                if (peek != null && currentTick >= peek.executeTick()) {
                    PendingBurst burst = PENDING_BURSTS.poll();
                    if (burst != null && burst.level() != null && burst.owner() != null && burst.owner().isAlive()) {
                        spawnFireball(burst.level(), burst.owner(), burst.explosive(),
                                burst.lockedOrigin(), burst.lockedYaw(), burst.lockedPitch());
                    }
                } else {
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        synchronized (PENDING_BURSTS) {
            PENDING_BURSTS.clear();
        }
        currentTick = 0;
    }

    public static void unleash(ServerLevel level, LivingEntity owner, int weaponLevel) {
        boolean explosive = weaponLevel >= 3;
        int burstCount = weaponLevel >= 2 ? 3 : 1;

        // Lock the initial angle, direction, and portal muzzle for the entire burst
        float lockedYaw = owner.getYHeadRot();
        float lockedPitch = owner.getXRot();
        Vec3 lockedDir = Vec3.directionFromRotation(lockedPitch, lockedYaw).normalize();
        Vec3 portalCenter = owner.getEyePosition().add(lockedDir.scale(1.5));

        MagicBoltEntity firstBolt = new MagicBoltEntity(level, owner);
        firstBolt.setAbility(MagicBoltAbility.BLAZE);
        if (explosive) {
            firstBolt.setExplodesOnHit(true);
        }
        Vec3 lockedOrigin = firstBolt.computeSpawnMuzzle(owner, 1.2D);
        firstBolt.launchFromFixed(lockedOrigin, lockedYaw, lockedPitch, 2.2F);
        level.addFreshEntity(firstBolt);

        // Spawn ONLY ONE magic circle per burst (kept open long enough for all follow-up shots)
        int circleDuration = burstCount > 1 ? 28 : 18;
        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                level, portalCenter, lockedDir,
                ElementalMagicCircleType.FIRE, ElementalMagicCircleType.Mode.PORTAL_GATE,
                0.95f, circleDuration, 5);

        if (burstCount > 1) {
            synchronized (PENDING_BURSTS) {
                // Schedule remaining fireballs along the exact same initial angle and portal origin
                PENDING_BURSTS.add(new PendingBurst(level, owner, explosive, lockedOrigin, lockedYaw, lockedPitch, currentTick + 6));
                PENDING_BURSTS.add(new PendingBurst(level, owner, explosive, lockedOrigin, lockedYaw, lockedPitch, currentTick + 12));
            }
        }
    }

    private static void spawnFireball(ServerLevel level, LivingEntity owner, boolean explosive,
                                      Vec3 lockedOrigin, float lockedYaw, float lockedPitch) {
        MagicBoltEntity bolt = new MagicBoltEntity(level, owner);
        bolt.setAbility(MagicBoltAbility.BLAZE);
        if (explosive) {
            bolt.setExplodesOnHit(true);
        }
        bolt.launchFromFixed(lockedOrigin, lockedYaw, lockedPitch, 2.2F);
        level.addFreshEntity(bolt);
    }
}
