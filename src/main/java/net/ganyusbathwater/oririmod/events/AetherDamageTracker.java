package net.ganyusbathwater.oririmod.events;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Tracks escalating Aether contact damage (Aether Liquid, Aether Fire, Aether Magma) per entity.
 * - Deduplicates multi-block overlap within the same tick so touching multiple fluid cells
 *   cannot multiply damage multiple times in a single tick.
 * - Resets the entire multiplier cleanly after 40 ticks (2.0 seconds) while the entity is
 *   neither in contact with Aether nor burning.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID)
public final class AetherDamageTracker {

    public static final float BASE_DAMAGE = 4.0F;
    private static final float ESCALATION_MULTIPLIER = 1.15F;
    private static final float MAX_DAMAGE_CAP = 200.0F;
    private static final int RESET_AFTER_SAFE_TICKS = 40; // 2.0 seconds

    private static final class EntityAetherState {
        float nextDamage = BASE_DAMAGE;
        long lastContactGameTime = -1L;
        long lastHitGameTime = -1L;
        int safeTicks = 0;
    }

    private static final Map<Entity, EntityAetherState> STATES = new WeakHashMap<>();

    private AetherDamageTracker() {
    }

    public static void onAetherContact(Level level, Entity entity, int damageIntervalTicks) {
        if (level.isClientSide || !entity.isAlive()) {
            return;
        }

        long now = level.getGameTime();
        EntityAetherState state = STATES.computeIfAbsent(entity, e -> new EntityAetherState());
        state.lastContactGameTime = now;
        state.safeTicks = 0;

        // Prevent multi-block overlap (e.g., overlapping 4-8 liquid cells) from firing multiple hits in the same tick
        if (state.lastHitGameTime == now) {
            return;
        }

        if (state.lastHitGameTime < 0L || (now - state.lastHitGameTime) >= damageIntervalTicks) {
            float damage = state.nextDamage;
            boolean hurt = entity.hurt(level.damageSources().generic(), damage);
            if (hurt) {
                state.lastHitGameTime = now;
                state.nextDamage = Math.min(damage * ESCALATION_MULTIPLIER, MAX_DAMAGE_CAP);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (STATES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<Entity, EntityAetherState>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Entity, EntityAetherState> entry = it.next();
            Entity entity = entry.getKey();
            EntityAetherState state = entry.getValue();

            if (entity == null || !entity.isAlive() || entity.isRemoved()) {
                it.remove();
                continue;
            }

            long now = entity.level().getGameTime();
            boolean inContact = (now - state.lastContactGameTime) <= 1L;
            boolean burning = entity.isOnFire() || entity.getRemainingFireTicks() > 0;

            if (inContact || burning) {
                state.safeTicks = 0;
            } else {
                state.safeTicks++;
                if (state.safeTicks >= RESET_AFTER_SAFE_TICKS) {
                    // Full 2 seconds clear of Aether and fire -> reset multiplier completely
                    it.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        STATES.clear();
    }
}
