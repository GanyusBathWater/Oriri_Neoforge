package net.ganyusbathwater.oririmod.events;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.dungeon.DungeonInstance;
import net.ganyusbathwater.oririmod.dungeon.DungeonManager;
import net.ganyusbathwater.oririmod.dungeon.party.DungeonParty;
import net.ganyusbathwater.oririmod.dungeon.party.DungeonPartyManager;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.network.packet.SyncPartyTrueVisionPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks active True Vision users within dungeon instances and dungeon parties,
 * syncing holder UUIDs + radii only to party teammates when state changes.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID)
public class TrueVisionPartySyncHandler {

    private static final Map<UUID, List<SyncPartyTrueVisionPayload.Entry>> LAST_SENT = new HashMap<>();

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 0) {
            return;
        }

        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return;
        }

        DungeonManager dungeonManager = DungeonManager.get(overworld);
        DungeonPartyManager partyManager = DungeonPartyManager.get(overworld);

        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            UUID viewerId = viewer.getUUID();
            Set<UUID> candidatePartyMates = new LinkedHashSet<>();

            // 1. Same active DungeonInstance
            DungeonInstance instance = dungeonManager.getInstanceForPlayer(viewerId);
            if (instance != null) {
                boolean viewerHidden = instance.isHidden(viewerId);
                for (UUID memberId : instance.getPlayers()) {
                    if (memberId.equals(viewerId)) continue;
                    // Hidden admin's True Vision never leaks to active participants being tested
                    if (instance.isHidden(memberId) && !viewerHidden) continue;
                    candidatePartyMates.add(memberId);
                }
            }

            // 2. Same accepted DungeonParty (in overworld / pre-dungeon or general party play)
            DungeonParty party = partyManager.getPartyForPlayer(viewerId);
            if (party != null) {
                Set<UUID> accepted = party.getAcceptedMembers();
                if (accepted.contains(viewerId)) {
                    for (UUID memberId : accepted) {
                        if (!memberId.equals(viewerId)) {
                            candidatePartyMates.add(memberId);
                        }
                    }
                }
            }

            List<SyncPartyTrueVisionPayload.Entry> activeHolders = new ArrayList<>();
            for (UUID mateId : candidatePartyMates) {
                ServerPlayer mate = server.getPlayerList().getPlayer(mateId);
                if (mate != null && mate.level() == viewer.level() && mate.isAlive() && !mate.isSpectator()) {
                    MobEffectInstance tv = mate.getEffect(ModEffects.TRUE_VISION_EFFECT);
                    if (tv != null) {
                        int radius = 24 * (Math.max(0, tv.getAmplifier()) + 1);
                        activeHolders.add(new SyncPartyTrueVisionPayload.Entry(mateId, radius));
                    }
                }
            }

            List<SyncPartyTrueVisionPayload.Entry> previous = LAST_SENT.get(viewerId);
            if (previous == null) {
                if (!activeHolders.isEmpty()) {
                    LAST_SENT.put(viewerId, List.copyOf(activeHolders));
                    PacketDistributor.sendToPlayer(viewer, new SyncPartyTrueVisionPayload(activeHolders));
                } else {
                    LAST_SENT.put(viewerId, List.of());
                }
            } else if (!previous.equals(activeHolders)) {
                LAST_SENT.put(viewerId, List.copyOf(activeHolders));
                PacketDistributor.sendToPlayer(viewer, new SyncPartyTrueVisionPayload(activeHolders));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            LAST_SENT.remove(sp.getUUID());
            PacketDistributor.sendToPlayer(sp, new SyncPartyTrueVisionPayload(List.of()));
        }
    }
}
