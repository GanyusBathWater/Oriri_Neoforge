package net.ganyusbathwater.oririmod.client.render;

import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.network.packet.SyncPartyTrueVisionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.entity.PartEntity;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Client-side state for True Vision entity illumination.
 * Ensures entities only glow on the screen of the True Vision user
 * and teammates in their active party / dungeon instance.
 */
public final class TrueVisionClientState {

    private static volatile Map<UUID, Integer> partyHolders = Collections.emptyMap();

    private TrueVisionClientState() {
    }

    public static void updatePartyHolders(List<SyncPartyTrueVisionPayload.Entry> entries) {
        if (entries == null || entries.isEmpty()) {
            partyHolders = Collections.emptyMap();
            return;
        }
        Map<UUID, Integer> next = new HashMap<>(entries.size());
        for (SyncPartyTrueVisionPayload.Entry entry : entries) {
            next.put(entry.playerUuid(), entry.radiusBlocks());
        }
        partyHolders = Collections.unmodifiableMap(next);
    }

    public static void clear() {
        partyHolders = Collections.emptyMap();
    }

    public static boolean shouldIlluminateEntity(Entity rawEntity) {
        if (rawEntity == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        Player localPlayer = mc.player;
        if (localPlayer == null || mc.level == null) {
            return false;
        }

        Entity check = (rawEntity instanceof PartEntity<?> part) ? part.getParent() : rawEntity;
        if (!(check instanceof LivingEntity living) || !living.isAlive() || living == localPlayer) {
            return false;
        }
        if (living instanceof Player p && p.isSpectator()) {
            return false;
        }

        // 1. Personal True Vision on local player
        MobEffectInstance selfTv = localPlayer.getEffect(ModEffects.TRUE_VISION_EFFECT);
        if (selfTv != null) {
            double r = 24.0 * (Math.max(0, selfTv.getAmplifier()) + 1);
            if (living.distanceToSqr(localPlayer) <= r * r) {
                return true;
            }
        }

        // 2. Shared True Vision from teammates in the same party / dungeon
        Map<UUID, Integer> holders = partyHolders;
        if (!holders.isEmpty()) {
            for (Map.Entry<UUID, Integer> entry : holders.entrySet()) {
                Player mate = mc.level.getPlayerByUUID(entry.getKey());
                if (mate != null && mate != living && mate.isAlive()) {
                    double r = entry.getValue();
                    if (living.distanceToSqr(mate) <= r * r) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
}
