package net.ganyusbathwater.oririmod;

import com.mojang.logging.LogUtils;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.combat.ElementInit;
import net.ganyusbathwater.oririmod.combat.ElementalDamageHandler;
import net.ganyusbathwater.oririmod.config.ModConfig;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.enchantment.ModEnchantmentEffects;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.fluid.ModFluidTypes;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.ganyusbathwater.oririmod.item.ModItemGroups;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.particle.ModParticles;
import net.ganyusbathwater.oririmod.potion.ModPotions;
import net.ganyusbathwater.oririmod.sound.ModSounds;
import net.ganyusbathwater.oririmod.util.TooltipHandler;
import net.ganyusbathwater.oririmod.worldgen.ModFeatures;
import net.ganyusbathwater.oririmod.worldgen.ModCarvers;
import net.ganyusbathwater.oririmod.worldgen.ModChunkGenerators;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(OririMod.MOD_ID)
public class OririMod {
    // Define mod id in a common place for everything to reference
    public static final String MOD_ID = "oririmod";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    
    // Global world seed captured for custom dimension noise generation
    public static volatile long globalWorldSeed = 42069L;

    // The constructor for the mod class is the first code that is run when your mod
    // is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and
    // pass them in automatically.
    public OririMod(IEventBus modEventBus, ModContainer modContainer) {
        // Force RenderStateShard to initialize before parallel deadlock happens with Lodestone + Sodium
        try {
            Class.forName("net.minecraft.client.renderer.RenderStateShard");
            Class.forName("net.minecraft.client.renderer.RenderStateShard$OutputStateShard");
        } catch (ClassNotFoundException e) {
            // Ignored
        }

        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (ExampleMod)
        // to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in
        // this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        modEventBus.addListener(NetworkHandler::register);
        net.ganyusbathwater.oririmod.item.component.ModDataComponents.register(modEventBus);
        ModItemGroups.registerItemGroups(modEventBus);
        ModItems.registerModItems(modEventBus);
        ModBlocks.register(modEventBus);
        net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.register(modEventBus);
        net.ganyusbathwater.oririmod.block.menu.ModMenuTypes.register(modEventBus);
        net.ganyusbathwater.oririmod.recipe.ModRecipeTypes.register(modEventBus);
        net.ganyusbathwater.oririmod.recipe.ModRecipeSerializers.register(modEventBus);
        ModEffects.registerEffects(modEventBus);
        ModPotions.registerPotions(modEventBus);
        ModEnchantmentEffects.register(modEventBus);
        ModEntities.register(modEventBus);
        net.ganyusbathwater.oririmod.worldgen.ModStructureProcessors.register(modEventBus);
        net.ganyusbathwater.oririmod.worldgen.structure.ModStructureTypes.register(modEventBus);
        net.ganyusbathwater.oririmod.loot.ModLootConditionTypes.register(modEventBus);
        net.ganyusbathwater.oririmod.loot.ModLootModifiers.register(modEventBus);
        ModSounds.register(modEventBus);
        net.ganyusbathwater.oririmod.attachment.ModAttachments.ATTACHMENT_TYPES.register(modEventBus);

        // Register entity attributes (required for custom Monster subclasses)
        modEventBus.addListener(this::registerEntityAttributes);
        // Register the item to a creative tab
        modEventBus.addListener(this::addCreative);
        // Register spawn placements for natural entity spawning
        modEventBus.addListener(this::registerSpawnPlacements);

        // Register GameEvents
        NeoForge.EVENT_BUS.register(GameEvents.class);
        ModFeatures.register(modEventBus);
        ModChunkGenerators.register(modEventBus);
        ModFluids.register(modEventBus);
        ModFluidTypes.register(modEventBus);
        ModParticles.register(modEventBus);

        ModConfig.register(modContainer);
        ModCarvers.CARVERS.register(modEventBus);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
            modEventBus.addListener(net.ganyusbathwater.oririmod.util.ModItemProperties::onClientSetup);
            if (net.neoforged.fml.ModList.get().isLoaded("distanthorizons")) {
                modEventBus.addListener((final FMLClientSetupEvent event) ->
                        event.enqueueWork(() -> net.ganyusbathwater.oririmod.compat.dh.OririDhClientCompat.registerClient()));
            }
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ElementInit.init();
            ElementalDamageHandler.register();
            TooltipHandler.register();
            ModItems.registerDispenserBehaviors();
            net.ganyusbathwater.oririmod.dungeon.DungeonDefinitionRegistry.init();
            net.ganyusbathwater.oririmod.dialogue.DialogueRegistry.init();
            ModBlocks.registerPottedPlants();
            net.neoforged.neoforge.fluids.FluidInteractionRegistry.addInteraction(
                    net.neoforged.neoforge.common.NeoForgeMod.LAVA_TYPE.value(),
                    new net.neoforged.neoforge.fluids.FluidInteractionRegistry.InteractionInformation(
                            ModFluidTypes.BLOOD_WATER_TYPE.get(),
                            fluidState -> fluidState.isSource()
                                    ? net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()
                                    : ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState()));
            net.neoforged.neoforge.fluids.FluidInteractionRegistry.addInteraction(
                    net.neoforged.neoforge.common.NeoForgeMod.LAVA_TYPE.value(),
                    new net.neoforged.neoforge.fluids.FluidInteractionRegistry.InteractionInformation(
                            ModFluidTypes.SCARLET_PUS_TYPE.get(),
                            fluidState -> fluidState.isSource()
                                    ? net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()
                                    : ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState()));
            if (net.neoforged.fml.ModList.get().isLoaded("distanthorizons")) {
                net.ganyusbathwater.oririmod.compat.dh.OririDistantHorizonsCompat.registerCommon();
            }
        });
    }

    // Add the example block item to the building blocks tab
    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.FIRE_ZOMBIE_SPAWN_EGG);
            event.accept(ModItems.SPORE_ZOMBIE_SPAWN_EGG);
            event.accept(ModItems.EYE_OF_DESOLATION_SPAWN_EGG);
            event.accept(ModItems.BLIZZA_SPAWN_EGG);
            event.accept(ModItems.VENOMOUS_PLANT_SPAWN_EGG);
            event.accept(ModItems.DEVIARTRAS_SPAWN_EGG);
            event.accept(ModItems.FAIRY_SPAWN_EGG);
            event.accept(ModItems.DRYAD_SPAWN_EGG);
            event.accept(ModItems.MERMAID_SPAWN_EGG);
            event.accept(ModItems.SILENT_NEREID_SPAWN_EGG);
            event.accept(ModItems.LAMIA_SPAWN_EGG);
            event.accept(ModItems.NOXUS_KNIGHT_SPAWN_EGG);
            event.accept(ModItems.NOXUS_GENERAL_SPAWN_EGG);
            event.accept(ModItems.NOXUS_PALADIN_SPAWN_EGG);
            event.accept(ModItems.MANA_DESTABILIZER);
        }

        if (event.getTabKey().location().getNamespace().equals("minecraft")) {
            java.util.List<net.minecraft.world.item.ItemStack> toRemove = new java.util.ArrayList<>();
            
            java.lang.Iterable<net.minecraft.world.item.ItemStack> allEntries = com.google.common.collect.Iterables.concat(event.getParentEntries(), event.getSearchEntries());
            for (net.minecraft.world.item.ItemStack stack : allEntries) {
                if (stack.is(net.minecraft.world.item.Items.POTION) || stack.is(net.minecraft.world.item.Items.SPLASH_POTION) || stack.is(net.minecraft.world.item.Items.LINGERING_POTION)) {
                    net.minecraft.world.item.alchemy.PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                    if (contents != null && contents.potion().isPresent()) {
                        net.minecraft.resources.ResourceLocation potionId = contents.potion().get().unwrapKey().map(net.minecraft.resources.ResourceKey::location).orElse(null);
                        if (potionId != null && potionId.getNamespace().equals(MOD_ID)) {
                            toRemove.add(stack);
                            continue;
                        }
                    }
                }
                
                if (stack.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) {
                    net.minecraft.world.item.enchantment.ItemEnchantments enchantments = stack.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                    for (net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchKey : enchantments.keySet()) {
                        net.minecraft.resources.ResourceLocation enchId = enchKey.unwrapKey().map(net.minecraft.resources.ResourceKey::location).orElse(null);
                        if (enchId != null && enchId.getNamespace().equals(MOD_ID)) {
                            toRemove.add(stack);
                            break;
                        }
                    }
                }
            }
            
            for (net.minecraft.world.item.ItemStack stack : toRemove) {
                event.remove(stack, net.minecraft.world.item.CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }
        }
    }

    private void registerSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.MERMAID.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.ganyusbathwater.oririmod.entity.custom.MermaidEntity::checkMermaidSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.SILENT_NEREID.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.ganyusbathwater.oririmod.entity.custom.SilentNereidEntity::checkSilentNereidSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.SILENT_CLAM.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.ganyusbathwater.oririmod.entity.custom.SilentClamEntity::checkSilentClamSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.FIRE_ZOMBIE.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.ganyusbathwater.oririmod.entity.custom.FireZombieEntity::checkFireZombieSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.SPORE_ZOMBIE.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.SPORE_BLOSSOM.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.SPLINTER_SPIDER.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.LOADED_BLAZE.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.REX_ARANEA.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.ganyusbathwater.oririmod.entity.custom.RexAraneaEntity::checkRexAraneaSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.NOXUS_KNIGHT.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.NOXUS_GENERAL.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.NOXUS_PALADIN.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.DRYAD.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.minecraft.world.entity.Mob::checkMobSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
            net.ganyusbathwater.oririmod.entity.ModEntities.LAMIA.get(),
            net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            net.ganyusbathwater.oririmod.entity.custom.LamiaEntity::checkLamiaSpawnRules,
            net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
    }

    private void registerEntityAttributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(net.ganyusbathwater.oririmod.entity.ModEntities.EYE_OF_DESOLATION.get(),
                net.ganyusbathwater.oririmod.entity.custom.EyeOfDesolationEntity.createAttributes().build());
        event.put(net.ganyusbathwater.oririmod.entity.ModEntities.BLIZZA.get(),
                net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity.createAttributes().build());
        event.put(net.ganyusbathwater.oririmod.entity.ModEntities.VENOMOUS_PLANT.get(),
                net.ganyusbathwater.oririmod.entity.custom.VenomousPlantEntity.createAttributes().build());
        event.put(net.ganyusbathwater.oririmod.entity.ModEntities.DEVIARTRAS.get(),
                net.ganyusbathwater.oririmod.entity.custom.DeviartrasEntity.createAttributes().build());
        event.put(net.ganyusbathwater.oririmod.entity.ModEntities.SPORE_BLOSSOM.get(),
                net.ganyusbathwater.oririmod.entity.custom.SporeBlossomEntity.createAttributes().build());
        event.put(net.ganyusbathwater.oririmod.entity.ModEntities.DUNGEON_KEEPER.get(),
                net.ganyusbathwater.oririmod.dungeon.entity.DungeonKeeperEntity.createAttributes().build());
        event.put(net.ganyusbathwater.oririmod.entity.ModEntities.DRYAD.get(),
                net.ganyusbathwater.oririmod.entity.custom.DryadEntity.createAttributes().build());
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    // @net.neoforged.fml.common.EventBusSubscriber(modid = MOD_ID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.GAME)
    public static class GameEvents {
        
        @SubscribeEvent
        public static void onAddReloadListener(AddReloadListenerEvent event) {
            event.addListener(net.ganyusbathwater.oririmod.dialogue.DialogueRegistry.INSTANCE);
        }

        @SubscribeEvent
        public static void onDatapackSync(OnDatapackSyncEvent event) {
            String json = net.ganyusbathwater.oririmod.dialogue.DialogueRegistry.serializeAllToJson();
            net.ganyusbathwater.oririmod.network.packet.SyncDialoguesPayload payload = new net.ganyusbathwater.oririmod.network.packet.SyncDialoguesPayload(json);
            
            if (event.getPlayer() != null) {
                // Sync to a specific player joining
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(event.getPlayer(), payload);
            } else {
                // Sync to all players on /reload
                net.neoforged.neoforge.network.PacketDistributor.sendToAllPlayers(payload);
            }
        }

        @SubscribeEvent
        public static void onServerAboutToStart(ServerAboutToStartEvent event) {
            OririMod.globalWorldSeed = event.getServer().getWorldData().worldGenOptions().seed();
        }

        @SubscribeEvent
        public static void onServerStarting(ServerStartingEvent event) {
            OririMod.globalWorldSeed = event.getServer().getWorldData().worldGenOptions().seed();
            OririMod.LOGGER.info("DEBUG_SCARLET: onServerStarting called, captured world seed: " + OririMod.globalWorldSeed);
            net.minecraft.core.RegistryAccess registryAccess = event.getServer().registryAccess();
            net.minecraft.core.Registry<net.minecraft.world.level.biome.Biome> biomeRegistry = registryAccess
                    .registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
            net.minecraft.resources.ResourceLocation scarletPlainsRL = net.minecraft.resources.ResourceLocation
                    .fromNamespaceAndPath(MOD_ID, "scarlet_swamp");

            if (biomeRegistry.containsKey(scarletPlainsRL)) {
                net.minecraft.world.level.biome.Biome biome = biomeRegistry.get(scarletPlainsRL);
                OririMod.LOGGER.info("DEBUG_SCARLET: Found Scarlet Swamp biome!");

                // Inspect Carvers
                var carvers = biome.getGenerationSettings()
                        .getCarvers(net.minecraft.world.level.levelgen.GenerationStep.Carving.AIR);
                // OririMod.LOGGER.info("DEBUG_SCARLET: Air Carvers count: " + carvers.size());
                for (var carverHolder : carvers) {
                    carverHolder.unwrapKey().ifPresentOrElse(
                            key -> OririMod.LOGGER.info("DEBUG_SCARLET: Found Carver Key: " + key.location()),
                            () -> OririMod.LOGGER.info("DEBUG_SCARLET: Found Carver (Unknown Key)"));
                    if (carverHolder.value()
                            .worldCarver() instanceof net.ganyusbathwater.oririmod.worldgen.carver.ScarletCaveEntranceCarver) {
                        OririMod.LOGGER.info("DEBUG_SCARLET: SUCCESS - Carver Instance is ScarletCaveEntranceCarver!");
                    }
                }
            } else {
                OririMod.LOGGER.info("DEBUG_SCARLET: CRITICAL - Scarlet Swamp biome NOT found in registry!");
            }
        }
    }

    // @SubscribeEvent

    @SubscribeEvent
    public void onEffectRemoved(MobEffectEvent.Remove event) {
        LivingEntity entity = event.getEntity();

        if (event.getEffect() == ModEffects.STUNNED_EFFECT) {

            if (entity instanceof Mob mob) {
                mob.setNoAi(false);
            } else if (entity instanceof Player player) {
                player.getAbilities().setWalkingSpeed(0.1f);
                player.onUpdateAbilities();
            }
            
            // Apply 5 seconds of Stun Immunity
            if (!entity.level().isClientSide) {
                entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.STUN_IMMUNITY_EFFECT, 100, 0, false, false, true));
            }
        }

        if (event.getEffect() == ModEffects.TRUE_VISION_EFFECT) {
            net.minecraft.world.effect.MobEffectInstance nv = entity.getEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            if (nv != null && nv.isAmbient()) {
                entity.removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            }
        }
    }

    @SubscribeEvent
    public void onEffectExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().getEffect() == ModEffects.TRUE_VISION_EFFECT) {
            net.minecraft.world.effect.MobEffectInstance nv = event.getEntity().getEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            if (nv != null && nv.isAmbient()) {
                event.getEntity().removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            }
        }
    }

    @SubscribeEvent
    public void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEntity().hasEffect(ModEffects.TRUE_VISION_EFFECT)) {
            net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect = event.getEffectInstance().getEffect();
            if (effect.is(net.minecraft.world.effect.MobEffects.DARKNESS)
                    || effect.is(net.minecraft.world.effect.MobEffects.BLINDNESS)
                    || effect.is(net.minecraft.world.effect.MobEffects.CONFUSION)) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        }
    }

    @SubscribeEvent
    public void onEffectAdded(MobEffectEvent.Added event) {
        if (event.getEffectInstance().getEffect() == ModEffects.STUNNED_EFFECT) {
            if (event.getEntity().hasEffect(ModEffects.STUN_IMMUNITY_EFFECT)) {
                // Remove the effect immediately since we have immunity
                event.getEntity().removeEffect(ModEffects.STUNNED_EFFECT);
            }
        }

        if (event.getEntity().hasEffect(ModEffects.TRUE_VISION_EFFECT)) {
            net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect = event.getEffectInstance().getEffect();
            if (effect.is(net.minecraft.world.effect.MobEffects.DARKNESS)
                    || effect.is(net.minecraft.world.effect.MobEffects.BLINDNESS)
                    || effect.is(net.minecraft.world.effect.MobEffects.CONFUSION)) {
                event.getEntity().removeEffect(effect);
            }
        }
    }

    @SubscribeEvent
    public void onItemCrafted(net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }
        net.minecraft.world.item.ItemStack crafted = event.getCrafting();
        if (!crafted.is(net.minecraft.world.item.Items.POTION)) {
            return;
        }
        net.minecraft.world.item.alchemy.PotionContents contents = crafted.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (contents != null && contents.is(ModPotions.TRUE_VISION_POTION1)) {
            int bonusCount = Math.max(1, crafted.getCount());
            for (int i = 0; i < bonusCount; i++) {
                net.minecraft.world.item.ItemStack bonusPotion = net.minecraft.world.item.alchemy.PotionContents.createItemStack(
                        net.minecraft.world.item.Items.POTION, ModPotions.TRUE_VISION_POTION1);
                if (!player.getInventory().add(bonusPotion)) {
                    player.drop(bonusPotion, false);
                }
            }
        }
    }

    @SubscribeEvent
    public void onLivingDeathSoulCollector(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }

        String killedId = net.minecraft.world.entity.EntityType.getKey(victim.getType()).toString();
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();

        // Check main inventory + hotbar (0..35) and offhand (40); feed the first matching Soul Collector
        int[] slotsToCheck = new int[37];
        for (int i = 0; i < 36; i++) {
            slotsToCheck[i] = i;
        }
        slotsToCheck[36] = net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND;

        for (int slotIdx : slotsToCheck) {
            net.minecraft.world.item.ItemStack collector = inv.getItem(slotIdx);
            if (!collector.is(ModItems.SOUL_COLLECTOR.get())) {
                continue;
            }
            net.minecraft.world.item.ItemStack shard = net.ganyusbathwater.oririmod.item.custom.SoulCollectorItem.getStoredShard(collector);
            if (shard.isEmpty() || !net.ganyusbathwater.oririmod.item.custom.SoulShardItem.hasBoundEntity(shard)
                    || net.ganyusbathwater.oririmod.item.custom.SoulShardItem.isCompleted(shard)) {
                continue;
            }
            String boundId = net.ganyusbathwater.oririmod.item.custom.SoulShardItem.getBoundEntityId(shard);
            if (!killedId.equals(boundId)) {
                continue;
            }

            net.minecraft.world.item.ItemStack updatedShard = shard.copy();
            boolean completedNow = net.ganyusbathwater.oririmod.item.custom.SoulShardItem.addKill(updatedShard);
            net.ganyusbathwater.oririmod.item.custom.SoulCollectorItem.setStoredShard(collector, updatedShard);
            inv.setChanged();

            if (player.containerMenu instanceof net.ganyusbathwater.oririmod.block.menu.SoulCollectorMenu openMenu
                    && openMenu.getCollectorSlotIndex() == slotIdx) {
                openMenu.reloadFromCollector();
            }

            int kills = net.ganyusbathwater.oririmod.item.custom.SoulShardItem.getKills(updatedShard);
            int req = net.ganyusbathwater.oririmod.item.custom.SoulShardItem.getRequiredKills(updatedShard);
            if (completedNow) {
                player.level().playSound(null, player.blockPosition(),
                        net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 1.2F);
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("message.oririmod.soul_collector_completed",
                                victim.getType().getDescription()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE),
                        true);
            } else {
                player.level().playSound(null, player.blockPosition(),
                        net.minecraft.sounds.SoundEvents.SOUL_ESCAPE.value(),
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.4F, 1.3F);
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("message.oririmod.soul_collector_progress",
                                victim.getType().getDescription(), kills, req).withStyle(net.minecraft.ChatFormatting.AQUA),
                        true);
            }
            return; // Feed only the first matching Soul Collector
        }
    }
}
