package net.ganyusbathwater.oririmod.network;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.events.world.WorldEventManager;
import net.ganyusbathwater.oririmod.events.world.WorldEventType;
import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.ganyusbathwater.oririmod.network.packet.ManaSyncPacket;
import net.ganyusbathwater.oririmod.network.packet.ManaSyncPayload;
import net.ganyusbathwater.oririmod.network.packet.SelectBossAttackPayload;
import net.ganyusbathwater.oririmod.network.packet.SpawnAoEIndicatorPayload;
import net.ganyusbathwater.oririmod.item.custom.magic.BossAttackDebugWandItem;
import net.minecraft.network.chat.Component;
import net.ganyusbathwater.oririmod.network.packet.SyncWorldEventPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class NetworkHandler {
    public static final String VERSION = "1";
    public static final ResourceLocation MANA_SYNC = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "mana_sync");
    public static final ResourceLocation SYNC_WORLD_EVENT = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "sync_world_event");
    public static final ResourceLocation SPAWN_AOE_INDICATOR = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "spawn_aoe_indicator");
    public static final ResourceLocation SELECT_BOSS_ATTACK = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "select_boss_attack");
    public static final ResourceLocation SELECT_PARTICLE_EFFECT = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "select_particle_effect");
    public static final ResourceLocation BLIZZA_SPAWN_TITLE = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "blizza_spawn_title");
    public static final ResourceLocation DEVIARTRAS_SPAWN_TITLE = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "deviartras_spawn_title");
    public static final ResourceLocation PATIENTIA_SPAWN_TITLE = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "patientia_spawn_title");
    public static final ResourceLocation HOMEWARD_CONFIRM_REQUEST = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "homeward_confirm_request");
    public static final ResourceLocation HOMEWARD_CONFIRM = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "homeward_confirm");
    public static final ResourceLocation OPEN_DUNGEON_SCREEN = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "open_dungeon_screen");
    public static final ResourceLocation DUNGEON_ACTION = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "dungeon_action");
    public static final ResourceLocation PLAY_DUNGEON_MUSIC = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "play_dungeon_music");
    public static final ResourceLocation OPEN_MARKER_SCREEN = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "open_marker_screen");
    public static final ResourceLocation SYNC_MARKER_DATA = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "sync_marker_data");
    public static final ResourceLocation OPEN_CONVERSATION = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "open_conversation");
    public static final ResourceLocation CONVERSATION_ACTION = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "conversation_action");
    public static final ResourceLocation UPDATE_TELEPORTER_ID = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "update_teleporter_id");
    public static final ResourceLocation OPEN_TELEPORTER_SCREEN = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "open_teleporter_screen");
    public static final ResourceLocation SYNC_DIALOGUES = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "sync_dialogues");
    public static final ResourceLocation OPEN_DUNGEON_DEATH_SCREEN = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "open_dungeon_death_screen");
    public static final ResourceLocation DUNGEON_DEATH_ACTION = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "dungeon_death_action");
    public static final ResourceLocation SYNC_DUNGEON_TIME = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "sync_dungeon_time");
    public static final ResourceLocation OPEN_WISH_SCREEN = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "open_wish_screen");
    public static final ResourceLocation SELECT_WISH_ATTRIBUTE = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "select_wish_attribute");
    public static final ResourceLocation SPAWN_SINGULARITY = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "spawn_singularity");
    public static final ResourceLocation CLEAR_SINGULARITY = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "clear_singularity");
    public static final ResourceLocation VISUAL_DEBUG_ACTION = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "visual_debug_action");
    public static final ResourceLocation SYNC_VISUAL_DEBUG = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "sync_visual_debug");
    public static final ResourceLocation WHITE_HOLE_BARRAGE = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "white_hole_barrage");
    public static final ResourceLocation RIFT_DEBUG = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "rift_debug");
    public static final ResourceLocation SYNC_SCARLET_INFECTION = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "sync_scarlet_infection");

    private NetworkHandler() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(OririMod.MOD_ID).versioned(VERSION);

        registrar.playToClient(
                ManaSyncPayload.TYPE,
                ManaSyncPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player != null) {
                        var pkt = payload.getPacket();
                        int max = pkt.getMaxMana();
                        if (max >= 0)
                            ModManaUtil.setMaxManaClient(player, max);
                        ModManaUtil.setManaClient(player, pkt.getMana());
                    }
                }));

        registrar.playToClient(
                SyncWorldEventPayload.TYPE,
                SyncWorldEventPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    // Direkt auf die Payload-Felder zugreifen
                    WorldEventManager.updateClientEvent(payload.eventType(), payload.ticksRemaining(),
                            payload.eventDuration());
                }));

        registrar.playToClient(
                SpawnAoEIndicatorPayload.TYPE,
                SpawnAoEIndicatorPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var pkt = payload.getPacket();
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addIndicator(
                            pkt.getCenter(), pkt.getRadius(), pkt.getDurationTicks(), pkt.getArgbColor());
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SpawnElementalCirclePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SpawnElementalCirclePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.addCircle(
                            payload.center(), payload.normal(), payload.element(), payload.mode(),
                            payload.radius(), payload.durationTicks(), payload.buildTicks(), payload.delayTicks());
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.BossImpactEffectPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.BossImpactEffectPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    if (mc.player == null) return;
                    double dist = mc.player.position().distanceTo(
                            new net.minecraft.world.phys.Vec3(payload.originX(), payload.originY(), payload.originZ()));
                    float maxR = Math.max(1.0f, payload.maxRange());
                    if (dist > maxR) return;
                    float falloff = (float) Math.max(0.0, 1.0 - (dist / maxR));
                    if (payload.impactFrameMs() > 0 && falloff > 0.15f) {
                        net.ganyusbathwater.oririmod.client.render.world.AnimeImpactState.triggerImpact(payload.impactFrameMs());
                    }
                    if (payload.shakeStrength() > 0.01f && payload.shakeDurationMs() > 0) {
                        net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.triggerCameraShake(
                                payload.shakeStrength() * falloff, payload.shakeDurationMs());
                    }
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.BlizzaSpawnTitlePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.BlizzaSpawnTitlePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.events.ClientEvents.triggerBlizzaTitle();
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.DeviartrasSpawnTitlePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.DeviartrasSpawnTitlePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.events.ClientEvents.triggerDeviartrasTitle();
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.PatientiaSpawnTitlePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.PatientiaSpawnTitlePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.events.ClientEvents.triggerPatientiaTitle();
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.BossTitlePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.BossTitlePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.events.ClientEvents.triggerBossTitle(
                            payload.title(), payload.subtitle(), payload.titleColor(), payload.subtitleColor());
                }));

        // Homeward: server → client open confirm screen
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.HomewardConfirmRequestPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.HomewardConfirmRequestPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.minecraft.client.Minecraft.getInstance()
                            .setScreen(new net.ganyusbathwater.oririmod.client.screen.HomewardConfirmScreen());
                }));

        // Homeward: client → server confirm or cancel
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.HomewardConfirmPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.HomewardConfirmPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp && payload.confirmed()) {
                        net.ganyusbathwater.oririmod.item.custom.HomewardItem.teleportHome(sp);
                    }
                }));

        // Wish Upon a Star: server -> client open attribute choice screen
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenWishScreenPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenWishScreenPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.minecraft.client.Minecraft.getInstance().setScreen(
                            new net.ganyusbathwater.oririmod.client.screen.WishUponAStarScreen(
                                    payload.dungeonId(),
                                    payload.dungeonDisplayName(),
                                    payload.currentAttributeId(),
                                    payload.offhand()
                            ));
                }));

        // Wish Upon a Star: client -> server confirm selected attribute
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.SelectWishAttributePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SelectWishAttributePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        net.ganyusbathwater.oririmod.dungeon.data.StarWishManager.handleWishSelection(
                                sp,
                                payload.dungeonId(),
                                payload.chosenAttributeId(),
                                payload.offhand()
                        );
                    }
                }));

        // Singularity Black Hole / White Hole debug spawn (creative/OP only)
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.SpawnSingularityPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SpawnSingularityPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp && (sp.isCreative() || sp.hasPermissions(2))) {
                        net.minecraft.world.phys.Vec3 eye = sp.getEyePosition();
                        net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                        net.minecraft.world.phys.Vec3 spawnPos = eye.add(look.scale(10.0)).add(0.0, 0.5, 0.0);
                        net.ganyusbathwater.oririmod.entity.custom.SingularityEntity singularity =
                                new net.ganyusbathwater.oririmod.entity.custom.SingularityEntity(
                                        sp.serverLevel(), spawnPos.x, spawnPos.y, spawnPos.z);
                        singularity.setFullLensing(payload.fullLensing());
                        singularity.setColors(payload.ringColor(), payload.innerColor(), payload.outerColor());
                        boolean allowDestruction = net.ganyusbathwater.oririmod.events.world.VisualDebugServerState.isBlockDestructionEnabled();
                        singularity.setBlockDestructionEnabled(allowDestruction);
                        if (payload.spawnAsWhiteHole()) {
                            singularity.initAsWhiteHole(7.5f, allowDestruction);
                        }
                        sp.serverLevel().addFreshEntity(singularity);
                    }
                }));

        // Singularity Black Hole debug clear (creative/OP only)
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.ClearSingularityPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.ClearSingularityPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp && (sp.isCreative() || sp.hasPermissions(2))) {
                        var entities = sp.serverLevel().getEntities(
                                net.ganyusbathwater.oririmod.entity.ModEntities.SINGULARITY.get(),
                                e -> true
                        );
                        for (var e : entities) {
                            e.discard();
                        }
                    }
                }));

        // Space-Time Rift debug spawn / close / clear (creative/OP only)
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.RiftDebugPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.RiftDebugPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer sp) || !(sp.isCreative() || sp.hasPermissions(2))) {
                        return;
                    }
                    if (payload.action() == net.ganyusbathwater.oririmod.network.packet.RiftDebugPayload.ACTION_SPAWN) {
                        var frameStyle = net.ganyusbathwater.oririmod.entity.custom.RiftFrameStyle.byId(payload.frameStyleId());
                        var interiorStyle = net.ganyusbathwater.oririmod.entity.custom.RiftInteriorStyle.byId(payload.interiorStyleId());
                        var palette = net.ganyusbathwater.oririmod.entity.custom.RiftColorPalette.byId(payload.colorPaletteId());

                        float size = net.minecraft.util.Mth.clamp(payload.size(),
                                net.ganyusbathwater.oririmod.entity.custom.RiftEntity.MIN_SIZE,
                                net.ganyusbathwater.oririmod.entity.custom.RiftEntity.MAX_SIZE);
                        float width = (frameStyle == net.ganyusbathwater.oririmod.entity.custom.RiftFrameStyle.CRACKED_GLASS)
                                ? size * 0.95f
                                : size * 0.52f;
                        float height = size;

                        net.minecraft.world.phys.Vec3 eye = sp.getEyePosition();
                        net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                        double dist = Math.max(6.5, size * 0.72);
                        net.minecraft.world.phys.Vec3 spawnPos = eye.add(look.scale(dist));

                        float yaw = sp.getYRot();
                        float pitch = payload.matchPlayerPitch() ? sp.getXRot() : 0.0f;
                        float roll = payload.rollDeg();

                        var rift = new net.ganyusbathwater.oririmod.entity.custom.RiftEntity(
                                sp.serverLevel(), spawnPos.x, spawnPos.y, spawnPos.z);
                        rift.configure(frameStyle, interiorStyle, palette, width, height, yaw, pitch, roll, -1);
                        sp.serverLevel().addFreshEntity(rift);
                    } else if (payload.action() == net.ganyusbathwater.oririmod.network.packet.RiftDebugPayload.ACTION_CLOSE_ALL) {
                        var entities = sp.serverLevel().getEntities(
                                net.ganyusbathwater.oririmod.entity.ModEntities.RIFT.get(),
                                e -> true
                        );
                        for (var r : entities) {
                            r.beginClosing();
                        }
                    } else if (payload.action() == net.ganyusbathwater.oririmod.network.packet.RiftDebugPayload.ACTION_CLEAR_ALL) {
                        var entities = sp.serverLevel().getEntities(
                                net.ganyusbathwater.oririmod.entity.ModEntities.RIFT.get(),
                                e -> true
                        );
                        for (var r : entities) {
                            r.discard();
                        }
                    }
                }));

        // Global Visual Debug Menu: client -> server action (creative/OP only)
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.VisualDebugActionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.VisualDebugActionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        net.ganyusbathwater.oririmod.events.world.VisualDebugServerState.handleAction(
                                sp, payload.actionId(), payload.param()
                        );
                    }
                }));

        // Global Visual Debug Menu: server -> all clients state sync & FX triggers
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncVisualDebugPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncVisualDebugPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        net.ganyusbathwater.oririmod.client.render.VisualDebugClientSync.applySync(payload)
                ));

        // Skybox White Hole Rain Boss Attack: far-sky streaks, impact flashes & state sync
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.WhiteHoleBarragePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.WhiteHoleBarragePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        net.ganyusbathwater.oririmod.client.render.singularity.WhiteHoleBarrageRenderer.handlePayload(payload)
                ));

        registrar.playToServer(
                SelectBossAttackPayload.TYPE,
                SelectBossAttackPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player != null) {
                        net.minecraft.world.InteractionHand foundHand = null;
                        if (player.getMainHandItem().getItem() instanceof BossAttackDebugWandItem) {
                            foundHand = net.minecraft.world.InteractionHand.MAIN_HAND;
                        } else if (player.getOffhandItem().getItem() instanceof BossAttackDebugWandItem) {
                            foundHand = net.minecraft.world.InteractionHand.OFF_HAND;
                        }

                        if (foundHand != null) {
                            var stack = player.getItemInHand(foundHand);
                            BossAttackDebugWandItem.setSelected(stack, payload.attackType());
                            player.displayClientMessage(Component.literal("Selected Attack: " + BossAttackDebugWandItem.prettyName(payload.attackType()))
                                    .withStyle(net.minecraft.ChatFormatting.YELLOW), true);
                        }
                    }
                }));

        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.ElementalChoirSweepPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.ElementalChoirSweepPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player != null && player.getMainHandItem().getItem() instanceof net.ganyusbathwater.oririmod.item.custom.ElementalChoirItem item) {
                        item.executeServerSwing(player, player.getMainHandItem());
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new net.ganyusbathwater.oririmod.network.packet.SyncChoirSwingPayload(player.getId()));
                    }
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncChoirSwingPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncChoirSwingPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player != null && player.level().isClientSide) {
                        net.minecraft.world.entity.Entity entity = player.level().getEntity(payload.playerId());
                        if (entity instanceof net.minecraft.world.entity.player.Player swingingPlayer && swingingPlayer != player) {
                            net.ganyusbathwater.oririmod.client.physics.ElementalChoirAnimationController.triggerRemoteSwing(swingingPlayer);
                        }
                    }
                }));

        // Dungeon Keeper: server → client open or update dungeon screen in place
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonScreenPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonScreenPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    if (mc.screen instanceof net.ganyusbathwater.oririmod.client.screen.DungeonKeeperScreen existing
                            && existing.isSameParty(payload.partyId())) {
                        existing.updateFromPayload(payload);
                    } else if (!payload.refreshOnly()) {
                        mc.setScreen(new net.ganyusbathwater.oririmod.client.screen.DungeonKeeperScreen(payload));
                    }
                }));

        // Dungeon Selection: server → client open selection screen
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonSelectionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonSelectionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        net.minecraft.client.Minecraft.getInstance()
                                .setScreen(new net.ganyusbathwater.oririmod.client.screen.DungeonSelectionScreen(payload))
                ));

        // Dungeon Keeper: client → server party actions
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.DungeonActionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.DungeonActionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
                    net.ganyusbathwater.oririmod.dungeon.party.DungeonPartyActionHandler.handle(sp, payload);
                }));

        // Dungeon Music: server → client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.PlayDungeonMusicPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.PlayDungeonMusicPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        net.ganyusbathwater.oririmod.client.DungeonMusicHandler.handle(payload)
                ));

        // Dungeon Run Timer & Objective: server → client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonTimePayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonTimePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.client.render.DungeonHUDOverlay.updateTime(payload);
                    net.ganyusbathwater.oririmod.client.render.DungeonHUDOverlay.updateObjective(payload);
                }));

        // Marker GUI: server -> client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenMarkerScreenPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenMarkerScreenPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        net.minecraft.client.Minecraft.getInstance()
                                .setScreen(new net.ganyusbathwater.oririmod.client.screen.DungeonMarkerScreen(payload))
                ));

        // Clocker GUI: server -> client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenClockerScreenPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenClockerScreenPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        net.minecraft.client.Minecraft.getInstance()
                                .setScreen(new net.ganyusbathwater.oririmod.client.screen.EmissiveClockerScreen(payload))
                ));

        // Clocker GUI: client -> server
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.SyncClockerDataPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncClockerDataPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                        net.minecraft.world.level.block.entity.BlockEntity be = sp.level().getBlockEntity(payload.pos());
                        if (be instanceof net.ganyusbathwater.oririmod.block.entity.EmissiveClockerBlockEntity clocker) {
                            clocker.setConfig(net.ganyusbathwater.oririmod.block.entity.EmissiveClockerBlockEntity.Mode.values()[payload.mode()], 
                                payload.delay(), payload.timeOn(), payload.timeOff(), payload.useSeconds(), payload.emitLight());
                            sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§aClocker configuration saved!"), true);
                        }
                    }
                }));

        // Clocker Grid Sync: client -> server
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.SyncClockerGridPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncClockerGridPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                        var serverLevel = sp.serverLevel();
                        if (serverLevel.isLoaded(payload.pos())
                                && serverLevel.getBlockEntity(payload.pos()) instanceof net.ganyusbathwater.oririmod.block.entity.EmissiveClockerBlockEntity) {
                            var mode = net.ganyusbathwater.oririmod.block.entity.EmissiveClockerBlockEntity.Mode.values()[
                                    net.minecraft.util.Mth.clamp(payload.mode(), 0, 2)];
                            int count = net.ganyusbathwater.oririmod.block.entity.EmissiveClockerBlockEntity.applyConfigToGrid(
                                    serverLevel, payload.pos(), mode,
                                    payload.delay(), payload.timeOn(), payload.timeOff(),
                                    payload.useSeconds(), payload.emitLight());
                            sp.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                                    "gui.oririmod.clocker.grid_synced", count), true);
                        }
                    }
                }));

        // Marker GUI: client -> server
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.SyncMarkerDataPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncMarkerDataPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                        net.minecraft.world.entity.Entity entity = sp.serverLevel().getEntity(payload.entityId());
                        if (entity instanceof net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity marker) {
                            marker.setStageId(payload.stageId());
                            marker.setStageType(payload.stageType());
                            marker.setRole(payload.role());
                            
                            net.minecraft.nbt.CompoundTag extra = marker.getExtraData();
                            extra.putString(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_ENEMY_TYPE, payload.enemyType());
                            extra.putInt(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_COUNT, payload.count());
                            extra.putString(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_SWITCH_ID, payload.switchId());
                            extra.putString(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_LOOT_TABLE, payload.lootTable());
                            extra.putString(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_BOSS_ID, payload.bossId());
                            extra.putFloat(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_SPAWN_CHANCE, payload.spawnChance());
                            extra.putString(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_TRIGGER_BEHAVIOR, payload.triggerBehavior());
                            extra.putString(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_OBJECTIVE, payload.objectiveText());

                            // Broadcast objective text to ALL markers in the same stage group
                            java.util.List<net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity> sameStageMarkers = sp.serverLevel().getEntitiesOfClass(
                                net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.class, 
                                marker.getBoundingBox().inflate(128.0), 
                                m -> payload.stageId().equals(m.getStageId())
                            );
                            for (var m : sameStageMarkers) {
                                m.getExtraData().putString(net.ganyusbathwater.oririmod.dungeon.entity.DungeonMarkerEntity.TAG_OBJECTIVE, payload.objectiveText());
                            }
                            
                            net.ganyusbathwater.oririmod.item.custom.DungeonMarkerItem.LAST_CONFIG.put(sp.getUUID(), payload);
                            
                                sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§aMarker configuration saved!"), true);
                        }
                    }
                }));

        // Sync Dungeon Lives: server -> client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonLivesPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonLivesPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.events.ClientEvents.updateDungeonLives(payload.lives());
                }));

        // Sync Dungeon Pathfinding Waypoints: server -> client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonWaypointsPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonWaypointsPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.client.render.DungeonWaypointOverlay.updateWaypoints(payload);
                }));

        // Conversation: server → client open dialogue screen
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenConversationPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenConversationPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.dialogue.DialogueTree tree =
                            net.ganyusbathwater.oririmod.dialogue.DialogueRegistry.get(payload.treeId());
                    if (tree != null) {
                        net.minecraft.client.Minecraft.getInstance()
                                .setScreen(new net.ganyusbathwater.oririmod.client.screen.ConversationScreen(
                                        tree, payload.entityId()));
                    } else {
                        OririMod.LOGGER.warn("[Dialogue] Client tried to open unknown dialogue tree: {}", payload.treeId());
                    }
                }));
                
        // Sync Dialogues: server -> client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncDialoguesPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncDialoguesPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.dialogue.DialogueRegistry.loadFromJsonSync(payload.dialoguesJson());
                }));

        // Conversation: client → server dialogue action
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.ConversationActionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.ConversationActionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
                    net.minecraft.world.entity.Entity entity = sp.serverLevel().getEntity(payload.entityId());

                    // Validate entity exists, is conversable, and is within 10 blocks
                    if (entity == null || !(entity instanceof net.ganyusbathwater.oririmod.dialogue.ConversableEntity)) {
                        return;
                    }
                    if (sp.distanceTo(entity) > 10.0) {
                        return;
                    }

                    handleConversationAction(sp, entity, payload.action());
                }));

        // Teleporter ID Update
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.UpdateTeleporterIDPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.UpdateTeleporterIDPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
                    net.minecraft.world.level.block.entity.BlockEntity be = sp.level().getBlockEntity(payload.pos());
                    if (be instanceof net.ganyusbathwater.oririmod.block.entity.TeleporterBlockEntity teleporter) {
                        // Check if in dungeon
                        boolean inDungeon = sp.level().dimension().location().getPath().startsWith("dungeon_");
                        if (inDungeon && !sp.isCreative()) {
                            sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.oririmod.teleporter.no_modify_dungeon").withStyle(net.minecraft.ChatFormatting.RED), true);
                            return;
                        }
                        
                        // Check distance
                        if (sp.blockPosition().distSqr(payload.pos()) > 64) {
                            return;
                        }
                        
                        teleporter.setTeleporterId(payload.id(), sp);
                    }
                }));

        // Open Teleporter Screen (server -> client)
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenTeleporterScreenPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenTeleporterScreenPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.minecraft.client.Minecraft.getInstance()
                            .setScreen(new net.ganyusbathwater.oririmod.client.screen.TeleporterScreen(payload));
                }));

        // Dungeon Death Screen (server -> client)
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonDeathScreenPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonDeathScreenPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.minecraft.client.Minecraft.getInstance()
                            .setScreen(new net.ganyusbathwater.oririmod.client.screen.OririDungeonDeathScreen(payload.livesRemaining()));
                }));

        // Dungeon Death Action (client -> server)
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.DungeonDeathActionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.DungeonDeathActionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
                    net.ganyusbathwater.oririmod.dungeon.event.DungeonEventHandler.handleDeathAction(sp, payload.action());
                }));

        // Dungeon Skipper Debug Screen (server -> client)
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonSkipperScreenPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.OpenDungeonSkipperScreenPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                    if (mc.screen instanceof net.ganyusbathwater.oririmod.client.screen.DungeonSkipperScreen existing) {
                        existing.updateState(payload);
                    } else {
                        mc.setScreen(new net.ganyusbathwater.oririmod.client.screen.DungeonSkipperScreen(payload));
                    }
                }));

        // Dungeon Skipper Debug Action (client -> server)
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.DungeonSkipperActionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.DungeonSkipperActionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
                    net.ganyusbathwater.oririmod.dungeon.DungeonDebugHandler.handleAction(sp, payload);
                }));

        // Dungeon 3D Debug Zones (server -> client)
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonDebugZonesPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncDungeonDebugZonesPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.client.render.DungeonDebugOverlayRenderer.updateZones(payload);
                }));

        // Snowstorm Blizzard HUD overlay sync: server -> client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncNaturalDisasterPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncNaturalDisasterPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.events.disaster.ClientDisasterState.update(
                            payload.disasterType(), payload.ticksRemaining(), payload.totalDuration());
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncBlizzardOverlayPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncBlizzardOverlayPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                    if (mc.player != null) {
                        long gameTime = mc.player.level().getGameTime();
                        if (payload.exposed()) {
                            mc.player.getPersistentData().putLong("LastBlizzardTick", gameTime);
                        }
                        if (payload.sheltered()) {
                            mc.player.getPersistentData().putLong("LastBlizzardSafeZoneTick", gameTime);
                        }
                    }
                }));

        // Chunk-attached structure fog anchors: server -> client
        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncChunkFogAnchorsPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncChunkFogAnchorsPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.world.fog.ClientFogAnchorCache.updateChunk(
                            payload.chunkX(), payload.chunkZ(), payload.anchors());
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncPartyTrueVisionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncPartyTrueVisionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.client.render.TrueVisionClientState.updatePartyHolders(payload.holders());
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncConsumedFoodsPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncConsumedFoodsPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.ganyusbathwater.oririmod.item.custom.consumable.PermanentConsumableManager.updateClientMask(payload.claimedMask());
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncScarletInfectionPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncScarletInfectionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                    if (mc.level != null) {
                        net.minecraft.world.entity.Entity entity = mc.level.getEntity(payload.entityId());
                        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                            living.setData(
                                    net.ganyusbathwater.oririmod.attachment.ModAttachments.SCARLET_INFECTION.get(),
                                    new net.ganyusbathwater.oririmod.scarlet.ScarletInfectionData(payload.infected(), payload.visualSeed())
                            );
                        }
                    }
                }));

        // Arachne 3D climbing sync (client -> server -> tracking clients)
        registrar.playToServer(
                net.ganyusbathwater.oririmod.network.packet.SyncArachneClimbToServerPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncArachneClimbToServerPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.handleServerSync(
                                sp, payload.climbing(), payload.normalX(), payload.normalY(), payload.normalZ());
                    }
                }));

        registrar.playToClient(
                net.ganyusbathwater.oririmod.network.packet.SyncArachneClimbToClientPayload.TYPE,
                net.ganyusbathwater.oririmod.network.packet.SyncArachneClimbToClientPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    if (player != null && player.level().isClientSide) {
                        net.minecraft.world.entity.Entity entity = player.level().getEntity(payload.playerId());
                        if (entity instanceof net.minecraft.world.entity.player.Player remotePlayer) {
                            net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.handleClientRemoteSync(
                                    remotePlayer, payload.climbing(), payload.normalX(), payload.normalY(), payload.normalZ());
                        }
                    }
                }));
    }
    

    public static void sendChunkFogAnchorsToPlayer(
            ServerPlayer player,
            int chunkX,
            int chunkZ,
            java.util.List<net.ganyusbathwater.oririmod.world.fog.FogAnchor.ClientView> anchors) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.SyncChunkFogAnchorsPayload(chunkX, chunkZ, anchors));
    }

    public static void sendChunkFogAnchorsToTracking(
            net.minecraft.server.level.ServerLevel level,
            net.minecraft.world.level.ChunkPos chunkPos,
            java.util.List<net.ganyusbathwater.oririmod.world.fog.FogAnchor.ClientView> anchors) {
        PacketDistributor.sendToPlayersTrackingChunk(level, chunkPos,
                new net.ganyusbathwater.oririmod.network.packet.SyncChunkFogAnchorsPayload(chunkPos.x, chunkPos.z, anchors));
    }
    

    public static void sendNaturalDisasterToAll(net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterType type, int ticksRemaining, int totalDuration) {
        net.neoforged.neoforge.network.PacketDistributor.sendToAllPlayers(new net.ganyusbathwater.oririmod.network.packet.SyncNaturalDisasterPayload(type, ticksRemaining, totalDuration));
    }

    public static void sendNaturalDisasterToPlayer(ServerPlayer player, net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterType type, int ticksRemaining, int totalDuration) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new net.ganyusbathwater.oririmod.network.packet.SyncNaturalDisasterPayload(type, ticksRemaining, totalDuration));
    }

    public static void sendBlizzardOverlayToPlayer(ServerPlayer player, boolean exposed, boolean sheltered) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new net.ganyusbathwater.oririmod.network.packet.SyncBlizzardOverlayPayload(exposed, sheltered));
    }

    public static void sendManaToPlayer(ServerPlayer player, int mana, int maxMana) {
        PacketDistributor.sendToPlayer(player, new ManaSyncPayload(new ManaSyncPacket(mana, maxMana)));
    }

    public static void sendWorldEventToAll(WorldEventType eventType, int ticksRemaining, int eventDuration) {
        // Die vereinfachte Payload direkt erstellen
        PacketDistributor.sendToAllPlayers(new SyncWorldEventPayload(eventType, ticksRemaining, eventDuration));
    }

    public static void sendWorldEventToDimension(net.minecraft.server.level.ServerLevel level, WorldEventType eventType,
            int ticksRemaining, int eventDuration) {
        PacketDistributor.sendToPlayersInDimension(level,
                new SyncWorldEventPayload(eventType, ticksRemaining, eventDuration));
    }

    public static void sendWorldEventToPlayer(ServerPlayer player, WorldEventType eventType, int ticksRemaining,
            int eventDuration) {
        // Die vereinfachte Payload direkt erstellen
        PacketDistributor.sendToPlayer(player, new SyncWorldEventPayload(eventType, ticksRemaining, eventDuration));
    }

    public static void sendAoEIndicatorToPlayersAround(net.minecraft.server.level.ServerLevel level, BlockPos center,
            float radius, int durationTicks, int argbColor) {
        net.ganyusbathwater.oririmod.network.packet.SpawnAoEIndicatorPacket pkt = new net.ganyusbathwater.oririmod.network.packet.SpawnAoEIndicatorPacket(
                center, radius, durationTicks, argbColor);
        PacketDistributor.sendToPlayersNear(
                level, null, center.getX(), center.getY(), center.getZ(), 128.0D,
                new SpawnAoEIndicatorPayload(pkt));
    }

    public static void sendElementalCircle(net.minecraft.server.level.ServerLevel level,
                                           net.minecraft.world.phys.Vec3 center,
                                           net.minecraft.world.phys.Vec3 normal,
                                           net.ganyusbathwater.oririmod.util.ElementalMagicCircleType element,
                                           net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode mode,
                                           float radius, int durationTicks, int buildTicks) {
        sendElementalCircle(level, center, normal, element, mode, radius, durationTicks, buildTicks, 0);
    }

    public static void sendElementalCircle(net.minecraft.server.level.ServerLevel level,
                                           net.minecraft.world.phys.Vec3 center,
                                           net.minecraft.world.phys.Vec3 normal,
                                           net.ganyusbathwater.oririmod.util.ElementalMagicCircleType element,
                                           net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode mode,
                                           float radius, int durationTicks, int buildTicks, int delayTicks) {
        net.minecraft.world.phys.Vec3 n = normal.lengthSqr() > 1e-6 ? normal.normalize() : new net.minecraft.world.phys.Vec3(0, 1, 0);
        double sendRange = (mode == net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SKY_GATE) ? 260.0D : 96.0D;
        PacketDistributor.sendToPlayersNear(
                level, null, center.x, center.y, center.z, sendRange,
                new net.ganyusbathwater.oririmod.network.packet.SpawnElementalCirclePayload(
                        center.x, center.y, center.z,
                        (float) n.x, (float) n.y, (float) n.z,
                        element, mode, radius, durationTicks, buildTicks, Math.max(0, delayTicks)));
    }

    public static void sendBossImpactEffect(net.minecraft.server.level.ServerLevel level,
                                            net.minecraft.world.phys.Vec3 origin,
                                            float maxRange, int impactFrameMs,
                                            float shakeStrength, int shakeDurationMs) {
        PacketDistributor.sendToPlayersNear(
                level, null, origin.x, origin.y, origin.z, Math.max(32.0D, maxRange + 8.0D),
                new net.ganyusbathwater.oririmod.network.packet.BossImpactEffectPayload(
                        origin.x, origin.y, origin.z,
                        maxRange, impactFrameMs, shakeStrength, shakeDurationMs));
    }

    public static void sendBlizzaTitleToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.BlizzaSpawnTitlePayload());
    }

    public static void sendDeviartrasTitle(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.DeviartrasSpawnTitlePayload());
    }

    public static void sendPatientiaTitle(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.PatientiaSpawnTitlePayload());
    }

    public static void sendBossTitle(ServerPlayer player, String title, String subtitle,
                                     int titleColor, int subtitleColor) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.BossTitlePayload(
                        title, subtitle, titleColor, subtitleColor));
    }

    public static void sendHomewardConfirmRequest(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.HomewardConfirmRequestPayload());
    }

    public static void sendOpenWishScreen(ServerPlayer player, String dungeonId, String dungeonDisplayName,
                                          String currentAttributeId, boolean offhand) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.OpenWishScreenPayload(
                        dungeonId, dungeonDisplayName, currentAttributeId, offhand));
    }

    public static void sendOpenTeleporterScreen(ServerPlayer player, BlockPos pos, String currentId) {
        boolean originObstructed = !net.ganyusbathwater.oririmod.block.custom.TeleporterBlock.isClear(player.level(), pos);
        boolean destObstructed = false;
        if (currentId != null && !currentId.isEmpty()) {
            net.ganyusbathwater.oririmod.world.data.TeleporterSavedData data = net.ganyusbathwater.oririmod.world.data.TeleporterSavedData.get(player.serverLevel());
            BlockPos dest = data.getDestination(currentId, pos);
            if (dest != null) {
                destObstructed = !net.ganyusbathwater.oririmod.block.custom.TeleporterBlock.isClear(player.level(), dest);
            }
        }
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.OpenTeleporterScreenPayload(pos, currentId, originObstructed, destObstructed));
    }

    /**
     * Send a conversation dialogue tree to a player.
     */
    public static void sendConversation(ServerPlayer player, int entityId, net.ganyusbathwater.oririmod.dialogue.DialogueTree tree) {
        PacketDistributor.sendToPlayer(player,
                new net.ganyusbathwater.oririmod.network.packet.OpenConversationPayload(entityId, tree.getId()));
    }

    /**
     * Handle a conversation action sent from the client.
     * Dispatches to the appropriate entity-specific handler.
     */
    private static void handleConversationAction(ServerPlayer sp, net.minecraft.world.entity.Entity entity, String actionStr) {
        if ("CLOSE".equals(actionStr)) {
            // Nothing to do server-side, client already closed the screen
            return;
        }
        
        net.ganyusbathwater.oririmod.dialogue.DialogueAction action = net.ganyusbathwater.oririmod.dialogue.DialogueRegistry.getAction(actionStr);
        if (action == null) {
            OririMod.LOGGER.warn("[Dialogue] Unknown action '{}' from player {}", actionStr, sp.getName().getString());
            return;
        }

        if (entity instanceof net.ganyusbathwater.oririmod.dialogue.ConversableEntity conversableEntity) {
            action.execute(sp, conversableEntity);
        }
    }
}
