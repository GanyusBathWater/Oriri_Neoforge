package net.ganyusbathwater.oririmod.item;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.item.custom.*;
import net.ganyusbathwater.oririmod.item.custom.consumable.*;
import net.ganyusbathwater.oririmod.item.custom.magic.MagicBoltItem;
import net.ganyusbathwater.oririmod.item.custom.magic.MagicStaffItem;
import net.ganyusbathwater.oririmod.item.custom.magic.OmniMagicItem;
import net.ganyusbathwater.oririmod.item.custom.magic.SummonerWeaponItem;
import net.ganyusbathwater.oririmod.item.custom.magic.IvyBotanicGuideItem;
import net.ganyusbathwater.oririmod.item.custom.vestiges.*;
import net.ganyusbathwater.oririmod.util.MagicBoltAbility;
import net.ganyusbathwater.oririmod.util.ModRarity;
import net.ganyusbathwater.oririmod.item.component.ModDataComponents;
import net.ganyusbathwater.oririmod.item.component.CosmicTooltipData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.ganyusbathwater.oririmod.entity.custom.ModBoatEntity.ModBoatType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

        public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(OririMod.MOD_ID);

        public static final DeferredItem<Item> BOSS_ATTACK_DEBUG_WAND = ITEMS.register("boss_attack_debug_wand",
                        () -> new net.ganyusbathwater.oririmod.item.custom.magic.BossAttackDebugWandItem(
                                        new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> MAGIC_DEBUG_STICK = ITEMS.register("magic_debug_stick",
                        () -> new net.ganyusbathwater.oririmod.item.custom.magic.MagicDebugStickItem(
                                        new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> VISUAL_DEBUG_ITEM = ITEMS.register("visual_debug_item",
                        () -> new net.ganyusbathwater.oririmod.item.custom.VisualDebugItem(
                                        new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> NATURAL_DISASTER_DEBUG_ITEM = ITEMS.register("natural_disaster_debug_item",
                        () -> new net.ganyusbathwater.oririmod.item.custom.NaturalDisasterDebugItem(
                                        new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> DUNGEON_SKIPPER = ITEMS.register("dungeon_skipper",
                        () -> new net.ganyusbathwater.oririmod.item.custom.DungeonSkipperItem(
                                        new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> SOL_QUICKSAND_BUCKET = ITEMS.register("sol_quicksand_bucket",
                        () -> new net.minecraft.world.item.SolidBucketItem(net.ganyusbathwater.oririmod.block.ModBlocks.SOL_QUICKSAND.get(),
                                        net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_POWDER_SNOW,
                                        new Item.Properties().stacksTo(1)));

        /**
         * Test item for the Stage 1 cosmic tooltip pipeline.
         * Give via: /give @s oririmod:cosmic_example
         * Expected: hovering shows a dark-purple tooltip background rendered by
         * CosmicTooltipComponent (identical to vanilla visually at Stage 1),
         * confirming the full data-component → surrogate → factory → render chain works.
         */
        public static final DeferredItem<CosmicExampleItem> COSMIC_EXAMPLE =
                        ITEMS.register("cosmic_example",
                                        () -> new CosmicExampleItem(
                                                        new Item.Properties()
                                                                .stacksTo(1)
                                                                .component(
                                                                        ModDataComponents.COSMIC_TOOLTIP.get(),
                                                                        new CosmicTooltipData(0, true)
                                                                )));

        // -------------------------------------Crafting
        // Items---------------------------------------------------------

        public static final DeferredItem<Item> FIRE_CRYSTAL = ITEMS.register("fire_crystal",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> SECRET_INFORMATION = ITEMS.register("secret_information",
                        () -> new Item(new Item.Properties()) {
                                @Override
                                public void appendHoverText(ItemStack stack, TooltipContext context,
                                                java.util.List<net.minecraft.network.chat.Component> tooltipComponents,
                                                TooltipFlag tooltipFlag) {
                                        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
                                        tooltipComponents.add(net.minecraft.network.chat.Component
                                                        .translatable("tooltip.oririmod.secret_information")
                                                        .withStyle(net.minecraft.ChatFormatting.GRAY));
                                }
                        });
        public static final DeferredItem<Item> SCARLET_VIAL = ITEMS.register("scarlet_vial",
                        () -> new ScarletVialItem(new Item.Properties().stacksTo(16)));
        public static final DeferredItem<Item> SEPSIS_ORE = ITEMS.register("sepsis_ore",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> SEPSIS_INGOT = ITEMS.register("sepsis_ingot",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> PUS_SAC = ITEMS.register("pus_sac",
                        () -> new PusSacItem(new Item.Properties().food(
                                        new net.minecraft.world.food.FoodProperties.Builder()
                                                        .nutrition(2)
                                                        .saturationModifier(0.2F)
                                                        .alwaysEdible()
                                                        .build())));
        public static final DeferredItem<Item> COOKED_PUS_SAC = ITEMS.register("cooked_pus_sac",
                        () -> new Item(new Item.Properties().food(
                                        new net.minecraft.world.food.FoodProperties.Builder()
                                                        .nutrition(7)
                                                        .saturationModifier(0.75F)
                                                        .build())));
        public static final DeferredItem<Item> BLOOD_BALL = ITEMS.register("blood_ball",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> PUS_BALL = ITEMS.register("pus_ball",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> MERMAID_SCALE = ITEMS.register("mermaid_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.MermaidScaleItem(new Item.Properties().stacksTo(1).component(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.CYAN)));
        public static final DeferredItem<Item> KITSUNE_BELL = ITEMS.register("kitsune_bell",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.KitsuneBellItem(new Item.Properties().stacksTo(1).component(ModDataComponents.KITSUNE_COLORS.get(), net.ganyusbathwater.oririmod.item.component.KitsuneColors.DEFAULT)));
        public static final DeferredItem<Item> LAMIA_SCALE = ITEMS.register("lamia_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.LamiaScaleItem(new Item.Properties().stacksTo(1).component(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(net.ganyusbathwater.oririmod.item.custom.cosmetic.LamiaScaleItem.DEFAULT_COLOR, false))));

        public static final DeferredItem<Item> ELVEN_JEWLERY = ITEMS.register("elven_jewlery",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.ElvenJewelryItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> SILENT_NEREID_SCALE = ITEMS.register("silent_nereid_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.SilentNereidScaleItem(new Item.Properties().stacksTo(1).component(ModDataComponents.SILENT_NEREID_COLORS.get(), net.ganyusbathwater.oririmod.item.component.SilentNereidColors.DEFAULT)));
        public static final DeferredItem<Item> LIZARD_SCALE = ITEMS.register("lizard_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.LizardScaleItem(new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.DEFAULT)));
        public static final DeferredItem<Item> FAIRY_ESSENCE = ITEMS.register("fairy_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.FairyEssenceItem(new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.FAIRY_DEFAULT)));
        public static final DeferredItem<Item> FELINE_ESSENCE = ITEMS.register("feline_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.FelineEssenceItem(new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.FELINE_DEFAULT)));
        public static final DeferredItem<Item> FUNGUS_ESSENCE = ITEMS.register("fungus_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.FungusEssenceItem(new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.FUNGUS_DEFAULT)));
        public static final DeferredItem<Item> WARDEN_CRYSTAL = ITEMS.register("warden_crystal",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.WardenCrystalItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ARACHNE_ESSENCE = ITEMS.register("arachne_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.ArachneEssenceItem(new Item.Properties().stacksTo(1).component(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(net.ganyusbathwater.oririmod.item.custom.cosmetic.ArachneEssenceItem.DEFAULT_COLOR, false))));
        public static final DeferredItem<Item> MAGICAL_CARROT = ITEMS.register("magical_carrot",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.MagicalCarrotItem(new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.RABBIT_DEFAULT)));
        public static final DeferredItem<Item> DRYAD_BULB = ITEMS.register("dryad_bulb",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.DryadBulbItem(new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.DRYAD_DEFAULT)));

        // --- Upgraded Racial Essences ---
        public static final DeferredItem<Item> UPGRADED_ELVEN_JEWLERY = ITEMS.register("upgraded_elven_jewlery",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.ELF, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> UPGRADED_FELINE_ESSENCE = ITEMS.register("upgraded_feline_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.FELINE, new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.FELINE_DEFAULT)));
        public static final DeferredItem<Item> UPGRADED_MAGICAL_CARROT = ITEMS.register("upgraded_magical_carrot",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.RABBIT, new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.RABBIT_DEFAULT)));
        public static final DeferredItem<Item> UPGRADED_LAMIA_SCALE = ITEMS.register("upgraded_lamia_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.LAMIA, new Item.Properties().stacksTo(1).component(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(net.ganyusbathwater.oririmod.item.custom.cosmetic.LamiaScaleItem.DEFAULT_COLOR, false))));
        public static final DeferredItem<Item> UPGRADED_ARACHNE_ESSENCE = ITEMS.register("upgraded_arachne_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.ARACHNE, new Item.Properties().stacksTo(1).component(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(net.ganyusbathwater.oririmod.item.custom.cosmetic.ArachneEssenceItem.DEFAULT_COLOR, false))));
        public static final DeferredItem<Item> UPGRADED_FAIRY_ESSENCE = ITEMS.register("upgraded_fairy_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.FAIRY, new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.FAIRY_DEFAULT)));
        public static final DeferredItem<Item> UPGRADED_DRYAD_BULB = ITEMS.register("upgraded_dryad_bulb",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.DRYAD, new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.DRYAD_DEFAULT)));
        public static final DeferredItem<Item> UPGRADED_DWARF_ESSENCE = ITEMS.register("upgraded_dwarf_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.DWARF, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> UPGRADED_WARDEN_CRYSTAL = ITEMS.register("upgraded_warden_crystal",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.WARDEN, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> UPGRADED_KITSUNE_BELL = ITEMS.register("upgraded_kitsune_bell",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.KITSUNE, new Item.Properties().stacksTo(1).component(ModDataComponents.KITSUNE_COLORS.get(), net.ganyusbathwater.oririmod.item.component.KitsuneColors.DEFAULT)));
        public static final DeferredItem<Item> UPGRADED_MERMAID_SCALE = ITEMS.register("upgraded_mermaid_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.MERMAID, new Item.Properties().stacksTo(1).component(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.CYAN)));
        public static final DeferredItem<Item> UPGRADED_SILENT_NEREID_SCALE = ITEMS.register("upgraded_silent_nereid_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.SILENT_NEREID, new Item.Properties().stacksTo(1).component(ModDataComponents.SILENT_NEREID_COLORS.get(), net.ganyusbathwater.oririmod.item.component.SilentNereidColors.DEFAULT)));
        public static final DeferredItem<Item> UPGRADED_GOBLIN_ESSENCE = ITEMS.register("upgraded_goblin_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.GOBLIN, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> UPGRADED_ORC_ESSENCE = ITEMS.register("upgraded_orc_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.ORC, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> UPGRADED_LIZARD_SCALE = ITEMS.register("upgraded_lizard_scale",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.LIZARD, new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.DEFAULT)));
        public static final DeferredItem<Item> UPGRADED_FUNGUS_ESSENCE = ITEMS.register("upgraded_fungus_essence",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem(net.ganyusbathwater.oririmod.race.PlayerRace.MUSHROOM, new Item.Properties().stacksTo(1).component(ModDataComponents.LIZARD_TAIL_COLORS.get(), net.ganyusbathwater.oririmod.item.component.LizardTailColors.FUNGUS_DEFAULT)));

        public static final DeferredItem<Item> MANA_MANIFESTATION = ITEMS.register("mana_manifestation",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> PEARL = ITEMS.register("pearl",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> MOON_STONE = ITEMS.register("moon_stone",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> DAMNED_SOUL = ITEMS.register("damned_soul",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> HOLLOW_SOUL = ITEMS.register("hollow_soul",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> IRAS_SOUL_FRAGMENT = ITEMS.register("iras_soul_fragment",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> IRON_STICK = ITEMS.register("iron_stick",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> POWER_SOUL = ITEMS.register("power_soul",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> TORTURED_SOUL = ITEMS.register("tortured_soul",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> VOID_SOUL = ITEMS.register("void_soul",
                        () -> new Item(new Item.Properties()));

        public static final DeferredItem<Item> PRISMARINE_IRON_INGOT = ITEMS.register("prismarine_iron_ingot",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> MOLTEN_INGOT = ITEMS.register("molten_ingot",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> BLUE_ICE_INGOT = ITEMS.register("blue_ice_ingot",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> GILDED_NETHERRITE_INGOT = ITEMS.register("gilded_netherrite_ingot",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> ANCIENT_INGOT = ITEMS.register("ancient_ingot",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> CRYSTAL_INGOT = ITEMS.register("crystal_ingot",
                        () -> new Item(new Item.Properties()));

        public static final DeferredItem<Item> RAW_DRAGON_IRON = ITEMS.register("raw_dragon_iron",
                        () -> new Item(new Item.Properties()));

        public static final DeferredItem<Item> DRAGON_IRON_INGOT = ITEMS.register("dragon_iron_ingot",
                        () -> new Item(new Item.Properties()));

        public static final DeferredItem<Item> MAGIC_UPGRADE_TEMPLATE = ITEMS.register("magic_upgrade_template",
                        () -> new Item(new Item.Properties()));

        // ---------------------------------------Soul Harvester---------------------------------------------------------
        public static final DeferredItem<Item> SOUL_SHARD = ITEMS.register("soul_shard",
                        () -> new net.ganyusbathwater.oririmod.item.custom.SoulShardItem(new Item.Properties().stacksTo(64)));
        public static final DeferredItem<Item> SOUL_COLLECTOR = ITEMS.register("soul_collector",
                        () -> new net.ganyusbathwater.oririmod.item.custom.SoulCollectorItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> SOUL_HARVESTER_SPEED_UPGRADE = ITEMS.register("soul_harvester_speed_upgrade",
                        () -> new net.ganyusbathwater.oririmod.item.custom.UpgradeItem(new Item.Properties().stacksTo(64), "speed", "tooltip.oririmod.soul_harvester_speed_upgrade"));
        public static final DeferredItem<Item> SOUL_HARVESTER_LOOTING_UPGRADE = ITEMS.register("soul_harvester_looting_upgrade",
                        () -> new net.ganyusbathwater.oririmod.item.custom.UpgradeItem(new Item.Properties().stacksTo(64), "looting", "tooltip.oririmod.soul_harvester_looting_upgrade"));
        public static final DeferredItem<Item> SOUL_HARVESTER_XP_UPGRADE = ITEMS.register("soul_harvester_xp_upgrade",
                        () -> new net.ganyusbathwater.oririmod.item.custom.UpgradeItem(new Item.Properties().stacksTo(64), "xp", "tooltip.oririmod.soul_harvester_xp_upgrade"));
        public static final DeferredItem<Item> SOUL_HARVESTER_FIRE_ASPECT_UPGRADE = ITEMS.register("soul_harvester_fire_aspect_upgrade",
                        () -> new net.ganyusbathwater.oririmod.item.custom.UpgradeItem(new Item.Properties().stacksTo(64), "fire_aspect", "tooltip.oririmod.soul_harvester_fire_aspect_upgrade"));
        public static final DeferredItem<Item> SOUL_HARVESTER_PLAYER_KILL_UPGRADE = ITEMS.register("soul_harvester_player_kill_upgrade",
                        () -> new net.ganyusbathwater.oririmod.item.custom.UpgradeItem(new Item.Properties().stacksTo(64), "player_kill", "tooltip.oririmod.soul_harvester_player_kill_upgrade"));

        // ---------------------------------------Vestiges---------------------------------------------------------

        public static final DeferredItem<VestigeItem> BOUND_OF_THE_CELESTIAL_SISTERS = ITEMS.register(
                        "bound_of_the_celestial_sisters",
                        () -> new BoundOfTheCelestialSisters(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> CANDY_BAG = ITEMS.register("candy_bag",
                        () -> new CandyBag(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> CRIT_GLOVE = ITEMS.register("crit_glove",
                        () -> new CritGlove(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> DUELLANT_CORTEX = ITEMS.register("duellant_cortex",
                        () -> new DuellantCortex(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> HEART_OF_THE_TANK = ITEMS.register("heart_of_the_tank",
                        () -> new HeartOfTheTank(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> SCARLET_HEART = ITEMS.register("scarlet_heart",
                        () -> new net.ganyusbathwater.oririmod.item.custom.vestiges.ScarletHeart(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> MINERS_LANTERN = ITEMS.register("miners_lantern",
                        () -> new MinersLantern(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> MIRROR_OF_THE_VOID = ITEMS.register("mirror_of_the_void",
                        () -> new MirrorOfTheVoid(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> PHOENIX_FEATHER = ITEMS.register("phoenix_feather",
                        () -> new PhoenixFeather(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> RELIC_OF_THE_PAST = ITEMS.register("relic_of_the_past",
                        () -> new RelicOfThePast(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> SNOW_BOOTS = ITEMS.register("snow_boots",
                        () -> new SnowBoots(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> SOLIS_BROOCH = ITEMS.register("solis_brooch",
                        () -> new SolisBrooch(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> SPRING = ITEMS.register("spring",
                        () -> new Spring(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> STIGMA_OF_DARKNESS = ITEMS.register("stigma_of_darkness",
                        () -> new StigmaOfDarkness(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ESSENCE_OF_DARKNESS = ITEMS.register("essence_of_darkness",
                        () -> new net.ganyusbathwater.oririmod.item.custom.cosmetic.EssenceOfDarknessItem(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> STRANGE_ENDER_EYE = ITEMS.register("strange_ender_eye",
                        () -> new StrangeEnderEye(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> STRIDER_SCALE = ITEMS.register("strider_scale",
                        () -> new StriderScale(new Item.Properties().stacksTo(1)));
        public static final DeferredItem<VestigeItem> WITHER_ROSE = ITEMS.register("wither_rose",
                        () -> new WitherRose(new Item.Properties().stacksTo(1)));

        // Test item for AoE block indicator
        public static final DeferredItem<Item> AOE_TEST_ITEM = ITEMS.register("aoe_test_item",
                        () -> new net.ganyusbathwater.oririmod.item.custom.magic.AoETestItem(
                                        new Item.Properties().stacksTo(1)));
                                        
        public static final DeferredItem<DogTagItem> DOG_TAG = ITEMS.register("dog_tag",
                        () -> new DogTagItem(new Item.Properties().stacksTo(1)));

        public static final DeferredItem<HomewardItem> HOMEWARD = ITEMS.register("homeward",
                        () -> new HomewardItem(new Item.Properties().stacksTo(1)));


        // ---------------------------------------Foods-----------------------------------------------------------

        public static final DeferredItem<Item> ELDERBERRY = ITEMS.register("elderberry",
                        () -> new Item(new Item.Properties().food(ModFoods.ELDERBERRY)));
        public static final DeferredItem<Item> EONIC_DRAGON_FRUIT = ITEMS.register("eonic_dragon_fruit",
                        () -> new DragonFruit(new Item.Properties().food(ModFoods.EONIC_DRAGON_FRUIT)));
        public static final DeferredItem<Item> DRAGON_FRUIT = ITEMS.register("dragon_fruit",
                        () -> new net.ganyusbathwater.oririmod.item.custom.consumable.NormalDragonFruitItem(new Item.Properties()));
        public static final DeferredItem<Item> THE_FIRST_APPLE = ITEMS.register("the_first_apple",
                        () -> new TheFirstApple(new Item.Properties().food(ModFoods.THE_FIRST_APPLE)));
        public static final DeferredItem<Item> BLOOD_LOTUS = ITEMS.register("blood_lotus",
                        () -> new BloodLotus(new Item.Properties().food(ModFoods.BLOOD_LOTUS)));
        public static final DeferredItem<Item> IRON_ROOTS = ITEMS.register("iron_roots",
                        () -> new IronRoots(new Item.Properties().food(ModFoods.IRON_ROOTS)));
        public static final DeferredItem<Item> MAGIC_MUSHROOM = ITEMS.register("magic_mushroom",
                        () -> new MagicMushroom(new Item.Properties().food(ModFoods.MAGIC_MUSHROOM)));
        public static final DeferredItem<Item> FLUORITE_CRYSTAL = ITEMS.register("fluorite_crystal",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> JADE = ITEMS.register("jade",
                        () -> new Item(new Item.Properties()));
        public static final DeferredItem<Item> FOUR_LEAF_CLOVER = ITEMS.register("four_leaf_clover",
                        () -> new FourLeafClover(new Item.Properties().food(ModFoods.FOUR_LEAF_CLOVER)));
        public static final DeferredItem<Item> MIRACLE_SEAWEED = ITEMS.register("miracle_seaweed",
                        () -> new MiracleSeaweed(new Item.Properties().food(ModFoods.MIRACLE_SEAWEED)));
        public static final DeferredItem<Item> CALCIUM_CURRANT = ITEMS.register("calcium_currant",
                        () -> new CalciumCurrant(new Item.Properties().food(ModFoods.CALCIUM_CURRANT)));
        public static final DeferredItem<Item> DEVIL_FRUIT = ITEMS.register("devil_fruit",
                        () -> new DevilFruit(new Item.Properties().food(ModFoods.DEVIL_FRUIT)));

        public static final DeferredItem<Item> MANA_IGNITER = ITEMS.register("mana_igniter",
                        () -> new ManaIgniterItem(new Item.Properties().stacksTo(1).durability(64)));

        public static final DeferredItem<Item> AETHER_CHARGE = ITEMS.register("aether_charge",
                        () -> new AetherChargeItem(new Item.Properties()));

        // ---------------------------------------Epoch Items---------------------------------------------------------

        public static final DeferredItem<Item> EPOCH_SIGN = ITEMS.register("epoch_sign",
                        () -> new SignItem(new Item.Properties().stacksTo(16), net.ganyusbathwater.oririmod.block.ModBlocks.EPOCH_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.EPOCH_WALL_SIGN.get()));
        public static final DeferredItem<Item> EPOCH_HANGING_SIGN = ITEMS.register("epoch_hanging_sign",
                        () -> new HangingSignItem(net.ganyusbathwater.oririmod.block.ModBlocks.EPOCH_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.EPOCH_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));
        
        public static final DeferredItem<Item> EPOCH_BOAT = ITEMS.register("epoch_boat",
                        () -> new net.ganyusbathwater.oririmod.item.custom.ModBoatItem(false, ModBoatType.EPOCH, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> EPOCH_CHEST_BOAT = ITEMS.register("epoch_chest_boat",
                        () -> new net.ganyusbathwater.oririmod.item.custom.ModBoatItem(true, ModBoatType.EPOCH, new Item.Properties().stacksTo(1)));


        // ---------------------------------------Weapons---------------------------------------------------------

        public static final DeferredItem<ShieldItem> JADE_SHIELD = ITEMS.register("jade_shield",
                        () -> new JadeShieldItem(new Item.Properties().durability(672), ModRarity.RARE));

        public static final DeferredItem<CustomScytheItem> WOOD_SCYTHE = ITEMS.register("wood_scythe",
                        () -> new CustomScytheItem(Tiers.WOOD,
                                        new Item.Properties()
                                                        .attributes(CustomScytheItem.createScytheAttributes(Tiers.WOOD,
                                                                        2, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.COMMON));
        public static final DeferredItem<CustomScytheItem> STONE_SCYTHE = ITEMS.register("stone_scythe",
                        () -> new CustomScytheItem(Tiers.STONE,
                                        new Item.Properties()
                                                        .attributes(CustomScytheItem.createScytheAttributes(Tiers.STONE,
                                                                        2, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.COMMON));
        public static final DeferredItem<CustomScytheItem> IRON_SCYTHE = ITEMS.register("iron_scythe",
                        () -> new CustomScytheItem(Tiers.IRON,
                                        new Item.Properties()
                                                        .attributes(CustomScytheItem.createScytheAttributes(Tiers.IRON,
                                                                        2, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.COMMON));
        public static final DeferredItem<CustomScytheItem> GOLD_SCYTHE = ITEMS.register("gold_scythe",
                        () -> new CustomScytheItem(Tiers.GOLD,
                                        new Item.Properties()
                                                        .attributes(CustomScytheItem.createScytheAttributes(Tiers.GOLD,
                                                                        2, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.COMMON));
        public static final DeferredItem<CustomScytheItem> DIAMOND_SCYTHE = ITEMS.register("diamond_scythe",
                        () -> new CustomScytheItem(Tiers.DIAMOND,
                                        new Item.Properties()
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.DIAMOND, 2, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.COMMON));
        public static final DeferredItem<CustomScytheItem> NETHERITE_SCYTHE = ITEMS.register("netherite_scythe",
                        () -> new CustomScytheItem(Tiers.NETHERITE,
                                        new Item.Properties().fireResistant()
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.NETHERITE, 2, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.UNCOMMON));

        public static final DeferredItem<AncientScytheItem> ANCIENT_SCYTHE = ITEMS.register("ancient_scythe",
                        () -> new AncientScytheItem(Tiers.DIAMOND,
                                        new Item.Properties()
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.DIAMOND, 3, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<BlackIceScytheItem> BLACK_ICE_SCYTHE = ITEMS.register("black_ice_scythe",
                        () -> new BlackIceScytheItem(Tiers.DIAMOND,
                                        new Item.Properties()
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.DIAMOND, 3, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.RARE));
        public static final DeferredItem<CrystalScytheItem> CRYSTAL_SCYTHE = ITEMS.register("crystal_scythe",
                        () -> new CrystalScytheItem(Tiers.NETHERITE,
                                        new Item.Properties().fireResistant()
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.NETHERITE, 1, -2.8F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.LEGENDARY));

        public static final DeferredItem<GildedNetheriteScytheItem> GILDED_NETHERITE_SCYTHE = ITEMS.register(
                        "gilded_netherite_scythe",
                        () -> new GildedNetheriteScytheItem(Tiers.NETHERITE,
                                        new Item.Properties().fireResistant()
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.NETHERITE, 3, -2.4F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.RARE));
        public static final DeferredItem<PrismarineScytheItem> PRISMARINE_SCYTHE = ITEMS.register("prismarine_scythe",
                        () -> new PrismarineScytheItem(Tiers.GOLD,
                                        new Item.Properties().durability(500)
                                                        .attributes(CustomScytheItem.createScytheAttributes(Tiers.GOLD,
                                                                        3, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.RARE));
        public static final DeferredItem<MoltenScytheItem> MOLTEN_SCYTHE = ITEMS.register("molten_scythe",
                        () -> new MoltenScytheItem(Tiers.DIAMOND,
                                        new Item.Properties().fireResistant()
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.DIAMOND, 2, -2.6F, 1.5F))
                                                        .stacksTo(1),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<TheGodseekerItem> THE_GODSEEKER = ITEMS.register("the_godseeker",
                        () -> new TheGodseekerItem(new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));

        public static final DeferredItem<HarbingerScytheItem> THE_HARBINGER = ITEMS.register("the_harbinger",
                        () -> new HarbingerScytheItem(Tiers.NETHERITE,
                                        new Item.Properties().fireResistant().durability(3046)
                                                        .attributes(CustomScytheItem.createScytheAttributes(
                                                                        Tiers.NETHERITE, 5, -1.9F, 2.25F))
                                                        .stacksTo(1),
                                        ModRarity.GODLY));

        public static final DeferredItem<SwordItem> PANDORAS_BLADE = ITEMS.register("pandoras_blade",
                        () -> new net.ganyusbathwater.oririmod.item.custom.PandorasBladeItem(Tiers.DIAMOND,
                                        new Item.Properties().fireResistant()
                                                        .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 4, -2.4F))
                                                        .stacksTo(1),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<PickaxeItem> SEPSIS_PICKAXE = ITEMS.register("sepsis_pickaxe",
                        () -> new net.ganyusbathwater.oririmod.item.custom.SepsisPickaxeItem(
                                        new Item.Properties().fireResistant()
                                                        .attributes(PickaxeItem.createAttributes(
                                                                        net.ganyusbathwater.oririmod.item.custom.SepsisPickaxeItem.SEPSIS_TIER,
                                                                        1.0F, -2.8F))
                                                        .stacksTo(1),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<SwordItem> PIRATE_SABER = ITEMS.register("pirate_saber",
                        () -> new CustomSwordItem(Tiers.IRON,
                                        new Item.Properties().durability(300)
                                                        .attributes(SwordItem.createAttributes(Tiers.IRON, 2, -1.0F))
                                                        .stacksTo(1),
                                        ModRarity.UNCOMMON));
        public static final DeferredItem<SwordItem> ICE_SWORD = ITEMS.register("ice_sword",
                        () -> new net.ganyusbathwater.oririmod.item.custom.IceSwordItem(Tiers.DIAMOND,
                                        new Item.Properties()
                                                        .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.8F))
                                                        .stacksTo(1),
                                        ModRarity.RARE));
        public static final DeferredItem<JadeOathItem> JADE_OATH = ITEMS.register("jade_oath",
                        () -> new JadeOathItem(Tiers.DIAMOND,
                                        new Item.Properties()
                                                        .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.6F))
                                                        .stacksTo(1),
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<MaceItem> LAW_BREAKER = ITEMS.register("law_breaker",
                        () -> new CustomHammerItem(
                                        new Item.Properties().fireResistant().durability(1000).stacksTo(1)
                                                        .attributes(MaceItem.createAttributes()),
                                        ModRarity.GODLY));
        public static final DeferredItem<SwordItem> STELLA_PERDITOR = ITEMS.register("stella_perditor",
                        () -> new CustomSwordItem(Tiers.NETHERITE,
                                        new Item.Properties().fireResistant()
                                                        .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 8,
                                                                        -1.4F))
                                                        .stacksTo(1)
                                                        .component(ModDataComponents.COSMIC_TOOLTIP.get(), new CosmicTooltipData(0, true))
                                                        .component(net.minecraft.core.component.DataComponents.UNBREAKABLE, new net.minecraft.world.item.component.Unbreakable(true)),
                                        ModRarity.UNIQUE));
        public static final DeferredItem<SwordItem> QILINS_WRATH = ITEMS.register("qilins_wrath",
                        () -> new net.ganyusbathwater.oririmod.item.custom.magic.QilinsWrathItem(Tiers.NETHERITE,
                                        new Item.Properties().fireResistant().durability(2048)
                                                        .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 6,
                                                                        -1.4F))
                                                        .stacksTo(1),
                                        ModRarity.GODLY));
        public static final DeferredItem<SwordItem> SOLS_EMBRACE = ITEMS.register("sols_embrace",
                        () -> new net.ganyusbathwater.oririmod.item.custom.SolsEmbraceItem(Tiers.DIAMOND,
                                        new Item.Properties().fireResistant()
                                                        .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4F))
                                                        .stacksTo(1),
                                        ModRarity.LEGENDARY));

        public static final DeferredItem<ElementalChoirItem> ELEMENTAL_CHOIR = ITEMS.register("elemental_choir",
                        () -> new ElementalChoirItem(new Item.Properties().stacksTo(1)));

        public static final DeferredItem<MaceItem> MJOELNIR = ITEMS.register("mjoelnir",
                        () -> new CustomHammerItem(
                                        new Item.Properties().durability(800).attributes(MaceItem.createAttributes()).stacksTo(1),
                                        ModRarity.MYTHIC));

        public static final DeferredItem<net.minecraft.world.item.CrossbowItem> ARBITER_CROSSBOW = ITEMS.register("arbiter_crossbow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.ArbiterCrossbowItem(new Item.Properties().durability(650).stacksTo(1), ModRarity.LEGENDARY));
        
        public static final DeferredItem<net.minecraft.world.item.BowItem> ORAPHIM_BOW = ITEMS.register("oraphim_bow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.OraphimBowItem(new Item.Properties().durability(650).stacksTo(1), ModRarity.LEGENDARY));

        public static final DeferredItem<net.minecraft.world.item.BowItem> ARCUS_LUCIS = ITEMS.register("arcus_lucis",
                        () -> new net.ganyusbathwater.oririmod.item.custom.ArcusLucisItem(new Item.Properties().durability(1000).stacksTo(1), ModRarity.GODLY));

        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.arrow.TntArrowItem> TNT_ARROW = ITEMS.register("tnt_arrow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.arrow.TntArrowItem(new Item.Properties()));
        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.arrow.EventHorizonArrowItem> EVENT_HORIZON_ARROW = ITEMS.register("event_horizon_arrow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.arrow.EventHorizonArrowItem(new Item.Properties()));
        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.arrow.DragonIronArrowItem> DRAGON_IRON_ARROW = ITEMS.register("dragon_iron_arrow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.arrow.DragonIronArrowItem(new Item.Properties()));
        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.arrow.FrostArrowItem> FROST_ARROW = ITEMS.register("frost_arrow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.arrow.FrostArrowItem(new Item.Properties()));
        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.arrow.CopperArrowItem> COPPER_ARROW = ITEMS.register("copper_arrow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.arrow.CopperArrowItem(new Item.Properties()));
        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.arrow.SonicArrowItem> SONIC_ARROW = ITEMS.register("sonic_arrow",
                        () -> new net.ganyusbathwater.oririmod.item.custom.arrow.SonicArrowItem(new Item.Properties()));

        public static final DeferredItem<MagicStaffItem> STAFF_OF_WISE = ITEMS.register("staff_of_wise",
                        () -> new MagicStaffItem(new Item.Properties().stacksTo(1).durability(128), MagicStaffItem.StaffAction.REGEN,
                                        400, 0, 500,
                                        20, ModRarity.MYTHIC));
        public static final DeferredItem<MagicStaffItem> STAFF_OF_EARTH = ITEMS.register("staff_of_earth",
                        () -> new MagicStaffItem(new Item.Properties().stacksTo(1).durability(128), MagicStaffItem.StaffAction.HASTE,
                                        400, 1, 600,
                                        12, ModRarity.RARE));
        public static final DeferredItem<MagicStaffItem> STAFF_OF_FOREST = ITEMS.register("staff_of_forest",
                        () -> new MagicStaffItem(new Item.Properties().stacksTo(1).durability(128), MagicStaffItem.StaffAction.GROW, 0,
                                        0, 20, 6,
                                        ModRarity.UNCOMMON));

        public static final DeferredItem<MagicBoltItem> ONE_THOUSAND_SCREAMS = ITEMS.register("one_thousand_screams",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(1000), MagicBoltAbility.SONIC, 2, 12,
                                        ModRarity.MYTHIC));
        public static final DeferredItem<MagicBoltItem> STAFF_OF_HELL = ITEMS.register("staff_of_hell",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(666), MagicBoltAbility.BLAZE, 2, 8,
                                        ModRarity.RARE));
        public static final DeferredItem<MagicBoltItem> STAFF_OF_COSMOS = ITEMS.register("staff_of_cosmos",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(128), MagicBoltAbility.METEOR, 2, 100,
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<MagicBoltItem> STAFF_OF_VOID = ITEMS.register("staff_of_void",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(126), MagicBoltAbility.ENDER, 2, 18,
                                        ModRarity.MYTHIC));
        public static final DeferredItem<MagicBoltItem> STAFF_OF_ETERNAL_ICE = ITEMS.register("staff_of_eternal_ice",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(128), MagicBoltAbility.ETERNAL_ICE, 0, 80,
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<MagicBoltItem> STAFF_OF_SEPSIS = ITEMS.register("staff_of_sepsis",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(666), MagicBoltAbility.SEPSIS, 8, 16,
                                        ModRarity.MYTHIC));
        public static final DeferredItem<MagicBoltItem> DODOCO = ITEMS.register("dodoco",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(128), MagicBoltAbility.EXPLOSIVE, 2, 20,
                                        ModRarity.RARE));
        public static final DeferredItem<MagicBoltItem> BOOK_OF_AMATEUR = ITEMS.register("book_of_amateur",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(64), MagicBoltAbility.AMATEUR_FIREBALL, 2,
                                        4,
                                        ModRarity.COMMON));
        public static final DeferredItem<MagicBoltItem> BOOK_OF_APPRENTICE = ITEMS.register("book_of_apprentice",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(128), MagicBoltAbility.APPRENTICE_FIREBALL,
                                        2, 6,
                                        ModRarity.UNCOMMON));
        public static final DeferredItem<MagicBoltItem> BOOK_OF_JOURNEYMAN = ITEMS.register("book_of_journeyman",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(196), MagicBoltAbility.JOURNEYMAN_FIREBALL,
                                        2, 10,
                                        ModRarity.RARE));
        public static final DeferredItem<MagicBoltItem> BOOK_OF_WISE = ITEMS.register("book_of_wise",
                        () -> new MagicBoltItem(new Item.Properties().stacksTo(1).durability(256), MagicBoltAbility.WISE_FIREBALL, 2,
                                        16,
                                        ModRarity.MYTHIC));
        public static final DeferredItem<OmniMagicItem> STAFF_OF_ALMIGHTY = ITEMS.register("staff_of_almighty",
                        () -> new OmniMagicItem(new Item.Properties().stacksTo(1).durability(2048), ModRarity.GODLY, 2, 500, 1));

        public static final DeferredItem<SummonerWeaponItem> ZOMBIE_ENCYCLOPEDIA = ITEMS.register("zombie_encyclopedia",
                        () -> new SummonerWeaponItem(new Item.Properties().stacksTo(1).durability(128),
                                        new net.ganyusbathwater.oririmod.item.custom.magic.summon.ZombieSummonProfile(), ModRarity.RARE, 30, 20, 600, 20));
        public static final DeferredItem<SummonerWeaponItem> SKELETON_ENCYCLOPEDIA = ITEMS.register(
                        "skeleton_encyclopedia",
                        () -> new SummonerWeaponItem(new Item.Properties().stacksTo(1).durability(128),
                                        new net.ganyusbathwater.oririmod.item.custom.magic.summon.SkeletonSummonProfile(), ModRarity.RARE, 30, 20, 600, 20));
        public static final DeferredItem<SummonerWeaponItem> IRON_GOLEM_MANUAL = ITEMS.register("iron_golem_manual",
                        () -> new SummonerWeaponItem(new Item.Properties().stacksTo(1).durability(128),
                                        new net.ganyusbathwater.oririmod.item.custom.magic.summon.IronGolemSummonProfile(), ModRarity.RARE, 30, 20, 600, 20));
        public static final DeferredItem<SummonerWeaponItem> BLAZING_PYROMANIAC_GUIDE = ITEMS.register(
                        "blazing_pyromaniac_guide",
                        () -> new SummonerWeaponItem(new Item.Properties().stacksTo(1).durability(128),
                                        new net.ganyusbathwater.oririmod.item.custom.magic.summon.BlazeSummonProfile(), ModRarity.RARE, 30, 20, 600, 20));
        public static final DeferredItem<SummonerWeaponItem> MAGMA_COOKING_BOOK = ITEMS.register("magma_cooking_book",
                        () -> new SummonerWeaponItem(new Item.Properties().stacksTo(1).durability(128),
                                        new net.ganyusbathwater.oririmod.item.custom.magic.summon.SlimeSummonProfile(EntityType.MAGMA_CUBE), ModRarity.RARE, 30, 20, 600, 20));
        public static final DeferredItem<SummonerWeaponItem> SLIMY_COOKING_BOOK = ITEMS.register("slimy_cooking_book",
                        () -> new SummonerWeaponItem(new Item.Properties().stacksTo(1).durability(128),
                                        new net.ganyusbathwater.oririmod.item.custom.magic.summon.SlimeSummonProfile(EntityType.SLIME), ModRarity.RARE, 30, 20, 600, 20));
        public static final DeferredItem<SummonerWeaponItem> EYE_OF_DESOLATION_MANUAL = ITEMS.register("eye_of_desolation_manual",
                        () -> new SummonerWeaponItem(new Item.Properties().stacksTo(1).durability(128),
                                        new net.ganyusbathwater.oririmod.item.custom.magic.summon.EyeOfDesolationSummonProfile(), ModRarity.RARE, 60, 20, 600, 20));
        public static final DeferredItem<IvyBotanicGuideItem> IVY_BOTANIC_GUIDE = ITEMS.register("ivy_botanic_guide",
                        () -> new IvyBotanicGuideItem(new Item.Properties().stacksTo(1).durability(128)));

        // ------------------------------------------Spawn Eggs---------------------------------------------------

        public static final DeferredItem<DeferredSpawnEggItem> FIRE_ZOMBIE_SPAWN_EGG = ITEMS.register(
                        "fire_zombie_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.FIRE_ZOMBIE,
                                        0xE25822, 0xFF4500, // outer: ember orange, inner: red-orange
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> SPORE_ZOMBIE_SPAWN_EGG = ITEMS.register(
                        "spore_zombie_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.SPORE_ZOMBIE,
                                        0x4A7C3F, 0x9ED96B, // outer: deep moss green, inner: lime spore green
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> EYE_OF_DESOLATION_SPAWN_EGG = ITEMS.register(
                        "eye_of_desolation_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.EYE_OF_DESOLATION,
                                        0x1A1A2E, 0xFF1E00, // outer: deep void navy, inner: crimson red
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> BLIZZA_SPAWN_EGG = ITEMS.register(
                        "blizza_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.BLIZZA,
                                        0x4FC3F7, 0xFFFFFF, // outer: ice blue, inner: crystal white
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> SPLINTER_SPIDER_SPAWN_EGG = ITEMS.register(
                        "splinter_spider_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.SPLINTER_SPIDER,
                                        0x342D27, 0x6E5C53, // outer: dark brown, inner: lighter brown
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> VENOMOUS_PLANT_SPAWN_EGG = ITEMS.register(
                        "venomous_plant_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.VENOMOUS_PLANT,
                                        0x2D5A1B, 0x9B59B6, // outer: deep forest green, inner: poison purple
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> SPORE_BLOSSOM_SPAWN_EGG = ITEMS.register(
                        "spore_blossom_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.SPORE_BLOSSOM,
                                        0x8A2BE2, 0x32CD32, // outer: purple, inner: lime green
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> DEVIARTRAS_SPAWN_EGG = ITEMS.register(
                        "deviartras_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.DEVIARTRAS,
                                        0x2C5F2E, 0xA8D5A2, // outer: deep forest green, inner: pale nature green
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> PATIENTIA_SPAWN_EGG = ITEMS.register(
                        "patientia_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.PATIENTIA,
                                        0x8A2BE2, 0xFFB6C1, // outer: purple, inner: bleak pink
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> PANDEMONIUS_SPAWN_EGG = ITEMS.register(
                        "pandemonius_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.PANDEMONIUS,
                                        0x1B4F54, 0x00E5FF, // outer: oxidized copper teal, inner: cyan crystal
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> PANDEMONIA_SPAWN_EGG = ITEMS.register(
                        "pandemonia_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.PANDEMONIA,
                                        0x2F4F4F, 0x00F0FF, // outer: tuff/teal pillar, inner: glowing cyan eye
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> SILENT_NEREID_SPAWN_EGG = ITEMS.register(
                        "silent_nereid_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.SILENT_NEREID,
                                        0x1A237E, 0x00E5FF, // outer: deep-sea indigo, inner: bioluminescent blue
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> SILENT_CLAM_SPAWN_EGG = ITEMS.register(
                        "silent_clam_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.SILENT_CLAM,
                                        0x2B7A78, 0xF4C2C2, // outer: abyssal clam teal, inner: pinkish pearl
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> MERMAID_SPAWN_EGG = ITEMS.register(
                        "mermaid_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.MERMAID,
                                        0x00CED1, 0xFF69B4, // outer: dark turquoise, inner: hot pink (Charmed effect)
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> LAMIA_SPAWN_EGG = ITEMS.register(
                        "lamia_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.LAMIA,
                                        0x2A4B3A, 0xE6C280, // outer: dark serpent green, inner: sand gold
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> REX_ARANEA_SPAWN_EGG = ITEMS.register(
                        "rex_aranea_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.REX_ARANEA,
                                        0x1A1A1A, 0x4A0000, // outer: dark grey/black, inner: dark red
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> LOADED_BLAZE_SPAWN_EGG = ITEMS.register(
                        "loaded_blaze_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.LOADED_BLAZE, 0xF6B201, 0x00A8FF,
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> FAIRY_SPAWN_EGG = ITEMS.register(
                        "fairy_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.FAIRY, 0xA8E6CF, 0xFF00FF,
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> DRYAD_SPAWN_EGG = ITEMS.register(
                        "dryad_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.DRYAD, 0x4B3A2C, 0x76B041,
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> NOXUS_KNIGHT_SPAWN_EGG = ITEMS.register(
                        "noxus_knight_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.NOXUS_KNIGHT, 0x4A4A4A, 0xFFFFFF,
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> NOXUS_CULTIST_SPAWN_EGG = ITEMS.register(
                        "noxus_cultist_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.NOXUS_CULTIST, 0x1A237E, 0xFFD700,
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> NOXUS_GENERAL_SPAWN_EGG = ITEMS.register(
                        "noxus_general_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.NOXUS_GENERAL, 0x211A16, 0xFFFFFF,
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> NOXUS_PALADIN_SPAWN_EGG = ITEMS.register(
                        "noxus_paladin_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.NOXUS_PALADIN, 0x5C4627, 0x00FF00,
                                        new Item.Properties()));

        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.DungeonMarkerItem> DUNGEON_MARKER_SPAWN_EGG = ITEMS.register(
                        "dungeon_marker_spawn_egg",
                        () -> new net.ganyusbathwater.oririmod.item.custom.DungeonMarkerItem(new Item.Properties()));

        public static final DeferredItem<net.ganyusbathwater.oririmod.item.custom.ManaDestabilizerItem> MANA_DESTABILIZER = ITEMS.register(
                        "mana_destabilizer",
                        () -> new net.ganyusbathwater.oririmod.item.custom.ManaDestabilizerItem(new Item.Properties().stacksTo(16)));

        public static final DeferredItem<DeferredSpawnEggItem> DUNGEON_KEEPER_SPAWN_EGG = ITEMS.register(
                        "dungeon_keeper_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.DUNGEON_KEEPER, 0x4A4A4A, 0xFFD700,
                                        new Item.Properties()));

        public static final DeferredItem<DeferredSpawnEggItem> ABSCESS_HEART_SPAWN_EGG = ITEMS.register(
                        "abscess_heart_spawn_egg",
                        () -> new DeferredSpawnEggItem(ModEntities.ABSCESS_HEART, 0x7A1018, 0xF2E24B,
                                        new Item.Properties()));

        // ------------------------------------------------------Armor---------------------------------------------------------

        public static final DeferredItem<ArmorItem> CRYSTAL_HELMET = ITEMS.register("crystal_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.CRYSTAL_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(45)),
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<ArmorItem> CRYSTAL_CHESTPLATE = ITEMS.register("crystal_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.CRYSTAL_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(45)),
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<ArmorItem> CRYSTAL_LEGGINGS = ITEMS.register("crystal_leggings",
                        () -> new ModArmorItem(ModArmorMaterials.CRYSTAL_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                                        new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(45)),
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<ArmorItem> CRYSTAL_BOOTS = ITEMS.register("crystal_boots",
                        () -> new ModArmorItem(ModArmorMaterials.CRYSTAL_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(45)),
                                        ModRarity.LEGENDARY));

        public static final DeferredItem<ArmorItem> ANCIENT_HELMET = ITEMS.register("ancient_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.ANCIENT_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(40)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> ANCIENT_CHESTPLATE = ITEMS.register("ancient_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.ANCIENT_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(40)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> ANCIENT_LEGGINGS = ITEMS.register("ancient_leggings",
                        () -> new ModArmorItem(ModArmorMaterials.ANCIENT_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                                        new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(40)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> ANCIENT_BOOTS = ITEMS.register("ancient_boots",
                        () -> new ModArmorItem(ModArmorMaterials.ANCIENT_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(40)),
                                        ModRarity.MYTHIC));

        public static final DeferredItem<ArmorItem> IRON_NOXUS_HELMET = ITEMS.register(
                        "iron_noxus_helmet",
                        () -> new NoxusHelmetItem(ArmorMaterials.IRON,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(15)),
                                        ModRarity.COMMON, "knight"));

        public static final DeferredItem<ArmorItem> NETHERITE_NOXUS_HELMET = ITEMS.register(
                        "netherite_noxus_helmet",
                        () -> new NoxusHelmetItem(ArmorMaterials.NETHERITE,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(37)),
                                        ModRarity.RARE, "general"));

        public static final DeferredItem<ArmorItem> GILDED_NETHERRITE_NOXUS_HELMET = ITEMS.register(
                        "gilded_netherrite_noxus_helmet",
                        () -> new NoxusHelmetItem(ModArmorMaterials.GILDED_NETHERRITE_ARMOR_MATERIAL,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(30)),
                                        ModRarity.MYTHIC, "paladin"));

        public static final DeferredItem<ArmorItem> GILDED_NETHERRITE_HELMET = ITEMS.register(
                        "gilded_netherrite_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.GILDED_NETHERRITE_ARMOR_MATERIAL,
                                        ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(30)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> GILDED_NETHERRITE_CHESTPLATE = ITEMS.register(
                        "gilded_netherrite_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.GILDED_NETHERRITE_ARMOR_MATERIAL,
                                        ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(30)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> GILDED_NETHERRITE_LEGGINGS = ITEMS
                        .register("gilded_netherrite_leggings",
                                        () -> new ModArmorItem(ModArmorMaterials.GILDED_NETHERRITE_ARMOR_MATERIAL,
                                                        ArmorItem.Type.LEGGINGS,
                                                        new Item.Properties().durability(
                                                                        ArmorItem.Type.LEGGINGS.getDurability(30)),
                                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> GILDED_NETHERRITE_BOOTS = ITEMS.register("gilded_netherrite_boots",
                        () -> new ModArmorItem(ModArmorMaterials.GILDED_NETHERRITE_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(30)),
                                        ModRarity.MYTHIC));

        public static final DeferredItem<ArmorItem> BLUE_ICE_HELMET = ITEMS.register("blue_ice_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.BLUE_ICE_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(20)),
                                        ModRarity.RARE));
        public static final DeferredItem<ArmorItem> BLUE_ICE_CHESTPLATE = ITEMS.register("blue_ice_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.BLUE_ICE_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(20)),
                                        ModRarity.RARE));
        public static final DeferredItem<ArmorItem> BLUE_ICE_LEGGINGS = ITEMS.register("blue_ice_leggings",
                        () -> new ModArmorItem(ModArmorMaterials.BLUE_ICE_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                                        new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(20)),
                                        ModRarity.RARE));
        public static final DeferredItem<ArmorItem> BLUE_ICE_BOOTS = ITEMS.register("blue_ice_boots",
                        () -> new ModArmorItem(ModArmorMaterials.BLUE_ICE_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(20)),
                                        ModRarity.RARE));

        public static final DeferredItem<ArmorItem> MOLTEN_HELMET = ITEMS.register("molten_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.MOLTEN_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(33)),
                                        ModRarity.RARE));
        public static final DeferredItem<ArmorItem> MOLTEN_CHESTPLATE = ITEMS.register("molten_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.MOLTEN_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(33)),
                                        ModRarity.RARE));
        public static final DeferredItem<ArmorItem> MOLTEN_LEGGINGS = ITEMS.register("molten_leggings",
                        () -> new ModArmorItem(ModArmorMaterials.MOLTEN_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                                        new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(33)),
                                        ModRarity.RARE));
        public static final DeferredItem<ArmorItem> MOLTEN_BOOTS = ITEMS.register("molten_boots",
                        () -> new ModArmorItem(ModArmorMaterials.MOLTEN_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(33)),
                                        ModRarity.RARE));

        public static final DeferredItem<ArmorItem> PRISMARINE_HELMET = ITEMS.register("prismarine_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.PRISMARINE_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(33)),
                                        ModRarity.UNCOMMON));
        public static final DeferredItem<ArmorItem> PRISMARINE_CHESTPLATE = ITEMS.register("prismarine_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.PRISMARINE_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(33)),
                                        ModRarity.UNCOMMON));
        public static final DeferredItem<ArmorItem> PRISMARINE_LEGGINGS = ITEMS.register("prismarine_leggings",
                        () -> new ModArmorItem(ModArmorMaterials.PRISMARINE_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                                        new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(33)),
                                        ModRarity.UNCOMMON));
        public static final DeferredItem<ArmorItem> PRISMARINE_BOOTS = ITEMS.register("prismarine_boots",
                        () -> new ModArmorItem(ModArmorMaterials.PRISMARINE_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(33)),
                                        ModRarity.UNCOMMON));

        public static final DeferredItem<ArmorItem> SEPSIS_HELMET = ITEMS.register("sepsis_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.SEPSIS_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(40)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> SEPSIS_CHESTPLATE = ITEMS.register("sepsis_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.SEPSIS_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(40)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> SEPSIS_LEGGINGS = ITEMS.register("sepsis_leggings",
                        () -> new ModArmorItem(ModArmorMaterials.SEPSIS_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                                        new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(40)),
                                        ModRarity.MYTHIC));
        public static final DeferredItem<ArmorItem> SEPSIS_BOOTS = ITEMS.register("sepsis_boots",
                        () -> new ModArmorItem(ModArmorMaterials.SEPSIS_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(40)),
                                        ModRarity.MYTHIC));

        public static final DeferredItem<ArmorItem> DRAGON_IRON_HELMET = ITEMS.register("dragon_iron_helmet",
                        () -> new ModArmorItem(ModArmorMaterials.DRAGON_IRON_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                                        new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(56)),
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<ArmorItem> DRAGON_IRON_CHESTPLATE = ITEMS.register("dragon_iron_chestplate",
                        () -> new ModArmorItem(ModArmorMaterials.DRAGON_IRON_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                                        new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(56)),
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<ArmorItem> DRAGON_IRON_LEGGINGS = ITEMS.register("dragon_iron_leggings",
                        () -> new ModArmorItem(ModArmorMaterials.DRAGON_IRON_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                                        new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(56)),
                                        ModRarity.LEGENDARY));
        public static final DeferredItem<ArmorItem> DRAGON_IRON_BOOTS = ITEMS.register("dragon_iron_boots",
                        () -> new ModArmorItem(ModArmorMaterials.DRAGON_IRON_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                                        new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(56)),
                                        ModRarity.LEGENDARY));

        // ------------------------------------------------------Arcana-----------------------------------------------------------

        public static final DeferredItem<Item> THE_FOOL = ITEMS.register("the_fool",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_FOOL));
        public static final DeferredItem<Item> THE_MAGICIAN = ITEMS.register("the_magician",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_MAGICIAN));
        public static final DeferredItem<Item> THE_HIGH_PRIESTESS = ITEMS.register("the_high_priestess",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_HIGH_PRIESTESS));
        public static final DeferredItem<Item> THE_EMPRESS = ITEMS.register("the_empress",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_EMPRESS));
        public static final DeferredItem<Item> THE_EMPEROR = ITEMS.register("the_emperor",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_EMPEROR));
        public static final DeferredItem<Item> THE_HIEROPHANT = ITEMS.register("the_hierophant",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_HIEROPHANT));
        public static final DeferredItem<Item> THE_LOVERS = ITEMS.register("the_lovers",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_LOVERS));
        public static final DeferredItem<Item> THE_CHARIOT = ITEMS.register("the_chariot",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_CHARIOT));
        public static final DeferredItem<Item> STRENGTH = ITEMS.register("strength",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.STRENGTH));
        public static final DeferredItem<Item> THE_HERMIT = ITEMS.register("the_hermit",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_HERMIT));
        public static final DeferredItem<Item> WHEEL_OF_FORTUNE = ITEMS.register("wheel_of_fortune",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.WHEEL_OF_FORTUNE));
        public static final DeferredItem<Item> JUSTICE = ITEMS.register("justice",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.JUSTICE));
        public static final DeferredItem<Item> THE_HANGED_MAN = ITEMS.register("the_hanged_man",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_HANGED_MAN));
        public static final DeferredItem<Item> DEATH = ITEMS.register("death",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.DEATH));
        public static final DeferredItem<Item> TEMPERANCE = ITEMS.register("temperance",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.TEMPERANCE));
        public static final DeferredItem<Item> THE_DEVIL = ITEMS.register("the_devil",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_DEVIL));
        public static final DeferredItem<Item> THE_TOWER = ITEMS.register("the_tower",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_TOWER));
        public static final DeferredItem<Item> THE_STAR = ITEMS.register("the_star",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_STAR));
        public static final DeferredItem<Item> THE_MOON = ITEMS.register("the_moon",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_MOON));
        public static final DeferredItem<Item> THE_SUN = ITEMS.register("the_sun",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_SUN));
        public static final DeferredItem<Item> JUDGEMENT = ITEMS.register("judgement",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.JUDGEMENT));
        public static final DeferredItem<Item> THE_WORLD = ITEMS.register("the_world",
                        () -> new ArcanaItem(new Item.Properties(), ModRarity.MAGICAL, ArcanaItem.ArcanaType.THE_WORLD));

        // --------------------------------------------------Dungeon Secrets-------------------------------------------------------

        public static final DeferredItem<Item> WISH_UPON_A_STAR = ITEMS.register("wish_upon_a_star",
                        () -> new WishUponAStarItem(new Item.Properties().stacksTo(16), ModRarity.LEGENDARY));

        public static void registerDispenserBehaviors() {
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(TNT_ARROW.get(), new net.ganyusbathwater.oririmod.item.ModArrowDispenseBehavior() {
                        @Override
                        protected net.minecraft.world.entity.projectile.AbstractArrow getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position position, net.minecraft.world.item.ItemStack stack) {
                                return new net.ganyusbathwater.oririmod.entity.custom.arrow.TntArrowEntity(level, position.x(), position.y(), position.z(), stack.copyWithCount(1), null);
                        }
                });
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(EVENT_HORIZON_ARROW.get(), new net.ganyusbathwater.oririmod.item.ModArrowDispenseBehavior() {
                        @Override
                        protected net.minecraft.world.entity.projectile.AbstractArrow getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position position, net.minecraft.world.item.ItemStack stack) {
                                return new net.ganyusbathwater.oririmod.entity.custom.arrow.EventHorizonArrowEntity(level, position.x(), position.y(), position.z(), stack.copyWithCount(1), null);
                        }
                });
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(DRAGON_IRON_ARROW.get(), new net.ganyusbathwater.oririmod.item.ModArrowDispenseBehavior() {
                        @Override
                        protected net.minecraft.world.entity.projectile.AbstractArrow getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position position, net.minecraft.world.item.ItemStack stack) {
                                return new net.ganyusbathwater.oririmod.entity.custom.arrow.DragonIronArrowEntity(level, position.x(), position.y(), position.z(), stack.copyWithCount(1), null);
                        }
                });
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(FROST_ARROW.get(), new net.ganyusbathwater.oririmod.item.ModArrowDispenseBehavior() {
                        @Override
                        protected net.minecraft.world.entity.projectile.AbstractArrow getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position position, net.minecraft.world.item.ItemStack stack) {
                                return new net.ganyusbathwater.oririmod.entity.custom.arrow.FrostArrowEntity(level, position.x(), position.y(), position.z(), stack.copyWithCount(1), null);
                        }
                });
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(COPPER_ARROW.get(), new net.ganyusbathwater.oririmod.item.ModArrowDispenseBehavior() {
                        @Override
                        protected net.minecraft.world.entity.projectile.AbstractArrow getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position position, net.minecraft.world.item.ItemStack stack) {
                                return new net.ganyusbathwater.oririmod.entity.custom.arrow.CopperArrowEntity(level, position.x(), position.y(), position.z(), stack.copyWithCount(1), null);
                        }
                });
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(SONIC_ARROW.get(), new net.ganyusbathwater.oririmod.item.ModArrowDispenseBehavior() {
                        @Override
                        protected net.minecraft.world.entity.projectile.AbstractArrow getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position position, net.minecraft.world.item.ItemStack stack) {
                                return new net.ganyusbathwater.oririmod.entity.custom.arrow.SonicArrowEntity(level, position.x(), position.y(), position.z(), stack.copyWithCount(1), null);
                        }
                });
                
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(AETHER_CHARGE.get(), new net.minecraft.core.dispenser.DefaultDispenseItemBehavior() {
                        @Override
                        public net.minecraft.world.item.ItemStack execute(net.minecraft.core.dispenser.BlockSource blockSource, net.minecraft.world.item.ItemStack itemStack) {
                                net.minecraft.core.Direction direction = blockSource.state().getValue(net.minecraft.world.level.block.DispenserBlock.FACING);
                                net.minecraft.core.Position position = net.minecraft.world.level.block.DispenserBlock.getDispensePosition(blockSource);
                                double d0 = position.x() + (double)((float)direction.getStepX() * 0.3F);
                                double d1 = position.y() + (double)((float)direction.getStepY() * 0.3F);
                                double d2 = position.z() + (double)((float)direction.getStepZ() * 0.3F);
                                net.minecraft.world.level.Level level = blockSource.level();
                                net.minecraft.util.RandomSource random = level.getRandom();
                                double d3 = random.nextGaussian() * 0.05D + (double)direction.getStepX();
                                double d4 = random.nextGaussian() * 0.05D + (double)direction.getStepY();
                                double d5 = random.nextGaussian() * 0.05D + (double)direction.getStepZ();
                                net.ganyusbathwater.oririmod.entity.custom.AetherChargeEntity aetherCharge = new net.ganyusbathwater.oririmod.entity.custom.AetherChargeEntity(level, d0, d1, d2, d3, d4, d5);
                                level.addFreshEntity(aetherCharge);
                                itemStack.shrink(1);
                                return itemStack;
                        }

                        @Override
                        protected void playSound(net.minecraft.core.dispenser.BlockSource blockSource) {
                                blockSource.level().levelEvent(1018, blockSource.pos(), 0);
                        }
                });
        }


        public static final DeferredItem<Item> ELDER_SIGN = ITEMS.register("elder_sign",
                        () -> new SignItem(new Item.Properties().stacksTo(16), net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_WALL_SIGN.get()));
        public static final DeferredItem<Item> ELDER_HANGING_SIGN = ITEMS.register("elder_hanging_sign",
                        () -> new HangingSignItem(net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));
        public static final DeferredItem<Item> SCARLET_SIGN = ITEMS.register("scarlet_sign",
                        () -> new SignItem(new Item.Properties().stacksTo(16), net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_WALL_SIGN.get()));
        public static final DeferredItem<Item> SCARLET_HANGING_SIGN = ITEMS.register("scarlet_hanging_sign",
                        () -> new HangingSignItem(net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));
        public static final DeferredItem<Item> ABYSS_CROWN_SIGN = ITEMS.register("abyss_crown_sign",
                        () -> new SignItem(new Item.Properties().stacksTo(16), net.ganyusbathwater.oririmod.block.ModBlocks.ABYSS_CROWN_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.ABYSS_CROWN_WALL_SIGN.get()));
        public static final DeferredItem<Item> ELDER_PINE_SIGN = ITEMS.register("elder_pine_sign",
                        () -> new SignItem(new Item.Properties().stacksTo(16), net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_PINE_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_PINE_WALL_SIGN.get()));
        public static final DeferredItem<Item> ELDER_PINE_HANGING_SIGN = ITEMS.register("elder_pine_hanging_sign",
                        () -> new HangingSignItem(net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_PINE_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.ELDER_PINE_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));

        public static final DeferredItem<Item> ABYSS_CROWN_HANGING_SIGN = ITEMS.register("abyss_crown_hanging_sign",
                        () -> new HangingSignItem(net.ganyusbathwater.oririmod.block.ModBlocks.ABYSS_CROWN_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.ABYSS_CROWN_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));
        public static final DeferredItem<Item> VILE_SIGN = ITEMS.register("vile_sign",
                        () -> new SignItem(new Item.Properties().stacksTo(16), net.ganyusbathwater.oririmod.block.ModBlocks.VILE_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.VILE_WALL_SIGN.get()));
        public static final DeferredItem<Item> VILE_HANGING_SIGN = ITEMS.register("vile_hanging_sign",
                        () -> new HangingSignItem(net.ganyusbathwater.oririmod.block.ModBlocks.VILE_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.block.ModBlocks.VILE_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));

        public static final DeferredItem<Item> ELDER_BOAT = ITEMS.register("elder_boat",
                        () -> new ModBoatItem(false, ModBoatType.ELDER, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ELDER_CHEST_BOAT = ITEMS.register("elder_chest_boat",
                        () -> new ModBoatItem(true, ModBoatType.ELDER, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> SCARLET_BOAT = ITEMS.register("scarlet_boat",
                        () -> new ModBoatItem(false, ModBoatType.SCARLET, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> SCARLET_CHEST_BOAT = ITEMS.register("scarlet_chest_boat",
                        () -> new ModBoatItem(true, ModBoatType.SCARLET, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ABYSS_CROWN_BOAT = ITEMS.register("abyss_crown_boat",
                        () -> new ModBoatItem(false, ModBoatType.ABYSS_CROWN, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ELDER_PINE_BOAT = ITEMS.register("elder_pine_boat",
                        () -> new ModBoatItem(false, ModBoatType.ELDER_PINE, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> ELDER_PINE_CHEST_BOAT = ITEMS.register("elder_pine_chest_boat",
                        () -> new ModBoatItem(true, ModBoatType.ELDER_PINE, new Item.Properties().stacksTo(1)));

        public static final DeferredItem<Item> ABYSS_CROWN_CHEST_BOAT = ITEMS.register("abyss_crown_chest_boat",
                        () -> new ModBoatItem(true, ModBoatType.ABYSS_CROWN, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> VILE_BOAT = ITEMS.register("vile_boat",
                        () -> new ModBoatItem(false, ModBoatType.VILE, new Item.Properties().stacksTo(1)));
        public static final DeferredItem<Item> VILE_CHEST_BOAT = ITEMS.register("vile_chest_boat",
                        () -> new ModBoatItem(true, ModBoatType.VILE, new Item.Properties().stacksTo(1)));

        private static void addItemsToIngredientTabItemGroup() {

        }

        public static void registerModItems(IEventBus eventBus) {
                ITEMS.register(eventBus);
                OririMod.LOGGER.info("Registering Mod Items for " + OririMod.MOD_ID);
        }
}
