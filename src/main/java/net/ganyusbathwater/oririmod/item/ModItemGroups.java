package net.ganyusbathwater.oririmod.item;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.DyedItemColor;

public class ModItemGroups {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TAB = DeferredRegister
            .create(Registries.CREATIVE_MODE_TAB, OririMod.MOD_ID);

    public static final Supplier<CreativeModeTab> Oriri_TAB = CREATIVE_MODE_TAB.register("oriri_tab",
            () -> CreativeModeTab.builder().icon(() -> new ItemStack(ModItems.QILINS_WRATH.get()))
                    .title(Component.translatable("creative.oriri_tab"))
                    .displayItems((itemDisplayParameters, output) -> {

                        // -------------Items-------------
                        output.accept(ModItems.FIRE_CRYSTAL);
                        output.accept(ModItems.SECRET_INFORMATION);
                        output.accept(ModItems.SCARLET_VIAL);
                        output.accept(ModItems.SEPSIS_ORE);
                        output.accept(ModItems.SEPSIS_INGOT);
                        output.accept(ModItems.PUS_SAC);
                        output.accept(ModItems.COOKED_PUS_SAC);
                        output.accept(ModItems.BLOOD_BALL);
                        output.accept(ModItems.PUS_BALL);
                        output.accept(ModItems.MANA_MANIFESTATION);
                        output.accept(ModItems.FLUORITE_CRYSTAL);
                        output.accept(ModItems.JADE);
                        output.accept(ModItems.RAW_DRAGON_IRON);
                        output.accept(ModItems.DRAGON_IRON_INGOT);
                        output.accept(ModItems.MOON_STONE);
                        output.accept(ModItems.PEARL);
                        output.accept(ModItems.DAMNED_SOUL);
                        output.accept(ModItems.HOLLOW_SOUL);
                        output.accept(ModItems.POWER_SOUL);
                        output.accept(ModItems.TORTURED_SOUL);
                        output.accept(ModItems.VOID_SOUL);
                        output.accept(ModItems.IRAS_SOUL_FRAGMENT);
                        output.accept(ModItems.IRON_STICK);
                        output.accept(ModItems.PRISMARINE_IRON_INGOT);
                        output.accept(ModItems.MOLTEN_INGOT);
                        output.accept(ModItems.BLUE_ICE_INGOT);
                        output.accept(ModItems.GILDED_NETHERRITE_INGOT);
                        output.accept(ModItems.ANCIENT_INGOT);
                        output.accept(ModItems.CRYSTAL_INGOT);
                        output.accept(ModItems.MAGIC_UPGRADE_TEMPLATE);
                        output.accept(ModFluids.AETHER_BUCKET.get());
                        output.accept(ModFluids.BLOOD_WATER_BUCKET.get());
                        output.accept(ModFluids.SCARLET_PUS_BUCKET.get());
                        output.accept(ModItems.SOL_QUICKSAND_BUCKET);
                        output.accept(ModBlocks.BLOOD_SLUDGE.get());
                        output.accept(ModBlocks.PUS_SLUDGE.get());
                        output.accept(ModBlocks.FLESH_STONE.get());
                        output.accept(ModBlocks.FLESH_STONE_STAIRS.get());
                        output.accept(ModBlocks.FLESH_STONE_SLAB.get());
                        output.accept(ModBlocks.FLESH_STONE_WALL.get());
                        output.accept(ModBlocks.FLESH_STONE_PRESSURE_PLATE.get());
                        output.accept(ModBlocks.FLESH_STONE_BUTTON.get());
                        output.accept(ModBlocks.NECROTIC_FLESH_STONE.get());
                        output.accept(ModBlocks.NECROTIC_FLESH_STONE_STAIRS.get());
                        output.accept(ModBlocks.NECROTIC_FLESH_STONE_SLAB.get());
                        output.accept(ModBlocks.NECROTIC_FLESH_STONE_WALL.get());
                        output.accept(ModBlocks.NECROTIC_FLESH_STONE_PRESSURE_PLATE.get());
                        output.accept(ModBlocks.NECROTIC_FLESH_STONE_BUTTON.get());
                        output.accept(ModBlocks.SEPSIS_ORE_BLOCK.get());
                        output.accept(ModBlocks.SEPSIS_INGOT_BLOCK.get());
                        output.accept(ModBlocks.PURULENT_MEMBRANE.get());
                        output.accept(ModBlocks.PUS_VEINS.get());
                        output.accept(ModBlocks.PUS_SAC_BUSH.get());

                        // -------------Blocks------------
                        output.accept(ModBlocks.MANA_CRYSTAL_BLOCK);
                        output.accept(ModBlocks.MANA_CRYSTAL_CLUSTER);
                        output.accept(ModBlocks.FLUORITE_BLOCK);
                        output.accept(ModBlocks.FLUORITE_CLUSTER);
                        output.accept(ModBlocks.JADE_BLOCK);
                        output.accept(ModBlocks.JADE_ORE);
                        output.accept(ModBlocks.DEEPSLATE_JADE_ORE);
                        output.accept(ModBlocks.DRAGON_IRON_ORE);
                        output.accept(ModBlocks.DEEPSLATE_DRAGON_IRON_ORE);
                        output.accept(ModBlocks.JADE_STAIRS);
                        output.accept(ModBlocks.JADE_SLAB);
                        output.accept(ModBlocks.JADE_WALL);

                        output.accept(ModBlocks.AETHER_MAGMA_BLOCK);
                        output.accept(ModBlocks.ELDERBUSH_BLOCK);
                        output.accept(ModBlocks.MAGIC_BARRIER_BLOCK);
                        output.accept(ModBlocks.MAGIC_BARRIER_CORE_BLOCK);
                        output.accept(ModBlocks.TELEPORTER_BLOCK);
                        output.accept(ModBlocks.STAR_SKY_BLOCK);
                        output.accept(ModBlocks.FOG_SOURCE);
                        output.accept(ModBlocks.VOLUME_FOG_SOURCE);
                        output.accept(ModBlocks.DENSE_FOG_SOURCE);

                        // ===== ELDER PINE =====
                        output.accept(ModBlocks.ELDER_PINE_LOG);
                        output.accept(ModBlocks.STRIPPED_ELDER_PINE_LOG);
                        output.accept(ModBlocks.ELDER_PINE_WOOD);
                        output.accept(ModBlocks.STRIPPED_ELDER_PINE_WOOD);
                        output.accept(ModBlocks.ELDER_PINE_PLANKS);
                        output.accept(ModBlocks.ELDER_PINE_STAIRS);
                        output.accept(ModBlocks.ELDER_PINE_SLAB);
                        output.accept(ModBlocks.ELDER_PINE_FENCE);
                        output.accept(ModBlocks.ELDER_PINE_GATE);
                        output.accept(ModBlocks.ELDER_PINE_DOOR);
                        output.accept(ModBlocks.ELDER_PINE_TRAPDOOR);
                        output.accept(ModBlocks.ELDER_PINE_PRESSURE_PLATE);
                        output.accept(ModBlocks.ELDER_PINE_BUTTON);
                        output.accept(ModItems.ELDER_PINE_SIGN);
                        output.accept(ModItems.ELDER_PINE_HANGING_SIGN);
                        output.accept(ModBlocks.ELDER_PINE_LEAVES);
                        output.accept(ModBlocks.ELDER_PINE_SAPLING);
                        output.accept(ModBlocks.UPGRADED_ELDER_PINE_SAPLING);
                        output.accept(ModItems.ELDER_PINE_BOAT);
                        output.accept(ModItems.ELDER_PINE_CHEST_BOAT);

                        // ===== VILE PLAINS & VILE CAVES =====
                        output.accept(ModBlocks.VILE_VINE_BLOCK);
                        output.accept(ModBlocks.STRIPPED_VILE_VINE);
                        output.accept(ModBlocks.VILE_PLANKS);
                        output.accept(ModBlocks.VILE_STAIRS);
                        output.accept(ModBlocks.VILE_SLAB);
                        output.accept(ModBlocks.VILE_FENCE);
                        output.accept(ModBlocks.VILE_GATE);
                        output.accept(ModBlocks.VILE_DOOR);
                        output.accept(ModBlocks.VILE_TRAPDOOR);
                        output.accept(ModBlocks.VILE_PRESSURE_PLATE);
                        output.accept(ModBlocks.VILE_BUTTON);
                        output.accept(ModItems.VILE_SIGN);
                        output.accept(ModItems.VILE_HANGING_SIGN);
                        output.accept(ModBlocks.VILE_LEAVES);
                        output.accept(ModBlocks.VILE_SAPLING);
                        output.accept(ModBlocks.UPGRADED_VILE_SAPLING);
                        output.accept(ModItems.VILE_BOAT);
                        output.accept(ModItems.VILE_CHEST_BOAT);

                        // ===== ELDER VALLEYS =====
                        output.accept(ModBlocks.CATTAIL);

                        // ===== GOLDEN SAVANNA =====
                        output.accept(ModBlocks.CALICHE);
                        output.accept(ModBlocks.CALICHE_STAIRS);
                        output.accept(ModBlocks.CALICHE_SLAB);
                        output.accept(ModBlocks.CALICHE_WALL);
                        output.accept(ModBlocks.POLISHED_CALICHE);
                        output.accept(ModBlocks.POLISHED_CALICHE_STAIRS);
                        output.accept(ModBlocks.POLISHED_CALICHE_SLAB);
                        output.accept(ModBlocks.POLISHED_CALICHE_WALL);
                        output.accept(ModBlocks.CALICHE_BRICKS);
                        output.accept(ModBlocks.CALICHE_BRICK_STAIRS);
                        output.accept(ModBlocks.CALICHE_BRICK_SLAB);
                        output.accept(ModBlocks.CALICHE_BRICK_WALL);
                        output.accept(ModBlocks.CHISELED_CALICHE);

                        // ===== THE SILENT DEPTHS =====
                        output.accept(ModBlocks.ABYSS_SAND);
                        output.accept(ModBlocks.ABYSSAL_BASALT);
                        output.accept(ModBlocks.ABYSSAL_BASALT_STAIRS);
                        output.accept(ModBlocks.ABYSSAL_BASALT_SLAB);
                        output.accept(ModBlocks.POLISHED_ABYSSAL_BASALT);
                        output.accept(ModBlocks.POLISHED_ABYSSAL_BASALT_STAIRS);
                        output.accept(ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB);
                        output.accept(ModBlocks.POLISHED_ABYSSAL_BASALT_WALL);
                        output.accept(ModBlocks.ABYSSAL_BASALT_BRICKS);
                        output.accept(ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS);
                        output.accept(ModBlocks.ABYSSAL_BASALT_BRICK_SLAB);
                        output.accept(ModBlocks.ABYSSAL_BASALT_BRICK_WALL);
                        output.accept(ModBlocks.BENTHIC_SPONGE);
                        output.accept(ModBlocks.WET_BENTHIC_SPONGE);
                        output.accept(ModBlocks.HYDROTHERMAL_CHIMNEY);
                        output.accept(ModBlocks.PETRIFIED_ELDER_CORAL_BLOCK);
                        output.accept(ModBlocks.PETRIFIED_ELDER_CORAL);
                        output.accept(ModBlocks.PETRIFIED_ELDER_CORAL_FAN);
                        output.accept(ModBlocks.ELDER_CORAL_BLOCK);
                        output.accept(ModBlocks.ELDER_CORAL);
                        output.accept(ModBlocks.ELDER_CORAL_FAN);
                        output.accept(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_BLOCK);
                        output.accept(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN);
                        output.accept(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_FAN);
                        output.accept(ModBlocks.ABYSSAL_CORAL_CROWN_BLOCK);
                        output.accept(ModBlocks.ABYSSAL_CORAL_CROWN);
                        output.accept(ModBlocks.ABYSSAL_CORAL_CROWN_FAN);
                        
                        // New items and blocks
                        output.accept(ModBlocks.EMISSIVE_CLOCKER);
                        output.accept(ModBlocks.SOUL_HARVESTER);
                        output.accept(ModItems.SOUL_SHARD);
                        output.accept(ModItems.SOUL_COLLECTOR);
                        acceptLevels(output, ModItems.SOUL_HARVESTER_SPEED_UPGRADE, 3);
                        acceptLevels(output, ModItems.SOUL_HARVESTER_XP_UPGRADE, 1);
                        acceptLevels(output, ModItems.SOUL_HARVESTER_FIRE_ASPECT_UPGRADE, 1);
                        acceptLevels(output, ModItems.SOUL_HARVESTER_PLAYER_KILL_UPGRADE, 1);
                        acceptLevels(output, ModItems.SOUL_HARVESTER_LOOTING_UPGRADE, 5);

                        output.accept(ModBlocks.ELDER_LOG_BLOCK);
                        output.accept(ModBlocks.CRACKED_ELDER_LOG_BLOCK);
                        output.accept(ModBlocks.STRIPPED_ELDER_LOG_BLOCK);
                        output.accept(ModBlocks.ELDER_STEM_BLOCK);
                        output.accept(ModBlocks.STRIPPED_ELDER_STEM_BLOCK);
                        output.accept(ModBlocks.ELDER_PLANKS);
                        output.accept(ModBlocks.ELDER_STAIRS);
                        output.accept(ModBlocks.ELDER_SLAB);
                        output.accept(ModBlocks.ELDER_FENCE);
                        output.accept(ModBlocks.ELDER_GATE);
                        output.accept(ModBlocks.ELDER_DOOR);
                        output.accept(ModBlocks.ELDER_TRAPDOOR);
                        output.accept(ModBlocks.ELDER_BUTTON);
                        output.accept(ModBlocks.ELDER_PRESSURE_PLATE);
                        output.accept(ModItems.ELDER_SIGN);
                        output.accept(ModItems.ELDER_HANGING_SIGN);
                        output.accept(ModItems.ELDER_BOAT);
                        output.accept(ModItems.ELDER_CHEST_BOAT);
                        output.accept(ModBlocks.ELDER_LEAVES);
                        output.accept(ModBlocks.ELDER_LEAVES_FLOWERING);
                        output.accept(ModBlocks.ELDER_SAPLING);
                        output.accept(ModBlocks.UPGRADED_ELDER_SAPLING);
                        output.accept(ModBlocks.ELDER_SPORE_BLOSSOM);
                        output.accept(ModBlocks.BLOOD_CAP_BLOCK);
                        output.accept(ModBlocks.GLOWLINGS_BLOCK);
                        output.accept(ModBlocks.MOONSHROOM_BLOCK);

                        output.accept(ModBlocks.HANGING_ELDER_MOSS);
                        output.accept(ModBlocks.ELDER_ROPE);
                        // output.accept(ModBlocks.HANGING_ELDER_MOSS_PLANT); // Plant body shouldn't be
                        // in creative tab
                        output.accept(ModBlocks.ELDER_LEAVES_FLOWERING); // Ensuring order

                        // Scarlet Block Group
                        output.accept(ModBlocks.SCARLET_STONE);
                        output.accept(ModBlocks.SCARLET_STONE_STAIRS);
                        output.accept(ModBlocks.SCARLET_STONE_SLAB);
                        output.accept(ModBlocks.SCARLET_STONE_PRESSURE_PLATE);
                        output.accept(ModBlocks.SCARLET_STONE_BUTTON);

                        output.accept(ModBlocks.SCARLET_COBBLESTONE);
                        output.accept(ModBlocks.SCARLET_COBBLESTONE_STAIRS);
                        output.accept(ModBlocks.SCARLET_COBBLESTONE_SLAB);
                        output.accept(ModBlocks.SCARLET_COBBLESTONE_WALL);

                        output.accept(ModBlocks.MOSSY_SCARLET_COBBLESTONE);
                        output.accept(ModBlocks.MOSSY_SCARLET_COBBLESTONE_STAIRS);
                        output.accept(ModBlocks.MOSSY_SCARLET_COBBLESTONE_SLAB);
                        output.accept(ModBlocks.MOSSY_SCARLET_COBBLESTONE_WALL);

                        output.accept(ModBlocks.SMOOTH_SCARLET_STONE);
                        output.accept(ModBlocks.SMOOTH_SCARLET_STONE_SLAB);

                        output.accept(ModBlocks.SCARLET_STONE_BRICKS);
                        output.accept(ModBlocks.SCARLET_STONE_BRICK_STAIRS);
                        output.accept(ModBlocks.SCARLET_STONE_BRICK_SLAB);
                        output.accept(ModBlocks.SCARLET_STONE_BRICK_WALL);

                        output.accept(ModBlocks.CHISELED_SCARLET_STONE_BRICKS);
                        output.accept(ModBlocks.CRACKED_SCARLET_STONE_BRICKS);

                        output.accept(ModBlocks.MOSSY_SCARLET_STONE_BRICKS);
                        output.accept(ModBlocks.MOSSY_SCARLET_STONE_BRICK_STAIRS);
                        output.accept(ModBlocks.MOSSY_SCARLET_STONE_BRICK_SLAB);
                        output.accept(ModBlocks.MOSSY_SCARLET_STONE_BRICK_WALL);

                        output.accept(ModBlocks.SCARLET_DEEPSLATE);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_STAIRS);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_SLAB);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_WALL);

                        output.accept(ModBlocks.COBBLED_SCARLET_DEEPSLATE);
                        output.accept(ModBlocks.COBBLED_SCARLET_DEEPSLATE_STAIRS);
                        output.accept(ModBlocks.COBBLED_SCARLET_DEEPSLATE_SLAB);
                        output.accept(ModBlocks.COBBLED_SCARLET_DEEPSLATE_WALL);

                        output.accept(ModBlocks.POLISHED_SCARLET_DEEPSLATE);
                        output.accept(ModBlocks.POLISHED_SCARLET_DEEPSLATE_STAIRS);
                        output.accept(ModBlocks.POLISHED_SCARLET_DEEPSLATE_SLAB);
                        output.accept(ModBlocks.POLISHED_SCARLET_DEEPSLATE_WALL);

                        output.accept(ModBlocks.CHISELED_SCARLET_DEEPSLATE);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_BRICKS);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_BRICK_STAIRS);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_BRICK_SLAB);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_BRICK_WALL);
                        output.accept(ModBlocks.CRACKED_SCARLET_DEEPSLATE_BRICKS);

                        output.accept(ModBlocks.SCARLET_DEEPSLATE_TILES);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_TILE_STAIRS);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_TILE_SLAB);
                        output.accept(ModBlocks.SCARLET_DEEPSLATE_TILE_WALL);

                        output.accept(ModBlocks.CRACKED_SCARLET_DEEPSLATE_TILES);

                        output.accept(ModBlocks.SCARLET_LOG);
                        output.accept(ModBlocks.STRIPPED_SCARLET_LOG);
                        output.accept(ModBlocks.SCARLET_STEM);
                        output.accept(ModBlocks.STRIPPED_SCARLET_STEM);
                        output.accept(ModBlocks.SCARLET_PLANKS);
                        output.accept(ModBlocks.SCARLET_STAIRS);
                        output.accept(ModBlocks.SCARLET_SLAB);
                        output.accept(ModBlocks.SCARLET_FENCE);
                        output.accept(ModBlocks.SCARLET_GATE);
                        output.accept(ModBlocks.SCARLET_DOOR);
                        output.accept(ModBlocks.SCARLET_TRAPDOOR);
                        output.accept(ModBlocks.SCARLET_BUTTON);
                        output.accept(ModBlocks.SCARLET_PRESSURE_PLATE);
                        output.accept(ModItems.SCARLET_SIGN);
                        output.accept(ModItems.SCARLET_HANGING_SIGN);
                        output.accept(ModItems.SCARLET_BOAT);
                        output.accept(ModItems.SCARLET_CHEST_BOAT);
                        output.accept(ModBlocks.SCARLET_SAPLING);
                        output.accept(ModBlocks.UPGRADED_SCARLET_SAPLING);
                        output.accept(ModBlocks.SCARLET_LEAVES);
                        output.accept(ModBlocks.SCARLET_TOOTH_LEAVES);
                        output.accept(ModBlocks.SCARLET_MOSS);
                        output.accept(ModBlocks.SCARLET_VINE);
                        output.accept(ModBlocks.SCARLET_LILY);
                        output.accept(ModBlocks.SCARLET_DRIPSTONE_BLOCK);
                        output.accept(ModBlocks.POINTED_SCARLET_DRIPSTONE);

                        output.accept(ModBlocks.EQUINOX_TABLE);

                        // Sol Sand Blocks
                        output.accept(ModBlocks.SOL_SAND);
                        output.accept(ModBlocks.SOL_SANDSTONE);
                        output.accept(ModBlocks.CUT_SOL_SANDSTONE);
                        output.accept(ModBlocks.CHISELED_SOL_SANDSTONE);
                        output.accept(ModBlocks.SMOOTH_SOL_SANDSTONE);
                        output.accept(ModBlocks.SOL_SANDSTONE_BRICKS);
                        output.accept(ModBlocks.SOL_SANDSTONE_BRICK_STAIRS);
                        output.accept(ModBlocks.SOL_SANDSTONE_BRICK_SLAB);
                        output.accept(ModBlocks.SOL_SANDSTONE_BRICK_WALL);
                        output.accept(ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS);
                        output.accept(ModBlocks.CRACKED_SOL_SANDSTONE_BRICKS);
                        output.accept(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS);
                        output.accept(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_STAIRS);
                        output.accept(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_SLAB);
                        output.accept(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_WALL);
                        output.accept(ModBlocks.SOL_GLASS);
                        output.accept(ModBlocks.SOL_GLASS_PANE);

                        // ===== NEW BLOCKS: Hardened Manashroom & Abyss Crown =====
                        output.accept(ModBlocks.HARDENED_MANASHROOM);
                        output.accept(ModBlocks.ABYSS_CROWN_LOG);
                        output.accept(ModBlocks.STRIPPED_ABYSS_CROWN_LOG);
                        output.accept(ModBlocks.ABYSS_CROWN_STEM);
                        output.accept(ModBlocks.STRIPPED_ABYSS_CROWN_STEM);
                        output.accept(ModBlocks.ABYSS_CROWN_PLANKS);
                        output.accept(ModBlocks.ABYSS_CROWN_STAIRS);
                        output.accept(ModBlocks.ABYSS_CROWN_SLAB);
                        output.accept(ModBlocks.ABYSS_CROWN_FENCE);
                        output.accept(ModBlocks.ABYSS_CROWN_GATE);
                        output.accept(ModBlocks.ABYSS_CROWN_DOOR);
                        output.accept(ModBlocks.ABYSS_CROWN_TRAPDOOR);
                        output.accept(ModBlocks.ABYSS_CROWN_BUTTON);
                        output.accept(ModBlocks.ABYSS_CROWN_PRESSURE_PLATE);
                        output.accept(ModItems.ABYSS_CROWN_SIGN);
                        output.accept(ModItems.ABYSS_CROWN_HANGING_SIGN);
                        output.accept(ModItems.ABYSS_CROWN_BOAT);
                        output.accept(ModItems.ABYSS_CROWN_CHEST_BOAT);
                        output.accept(ModBlocks.ABYSS_CROWN_LEAVES);
                        output.accept(ModBlocks.ABYSS_CROWN_SAPLING);
                        output.accept(ModBlocks.UPGRADED_ABYSS_CROWN_SAPLING);

                        // Epoch Wood
                        output.accept(ModBlocks.EPOCH_WOOD_LOG);
                        output.accept(ModBlocks.STRIPPED_EPOCH_WOOD_LOG);
                        output.accept(ModBlocks.EPOCH_WOOD);
                        output.accept(ModBlocks.STRIPPED_EPOCH_WOOD);
                        output.accept(ModBlocks.EPOCH_WOOD_PLANKS);
                        output.accept(ModBlocks.EPOCH_STAIRS);
                        output.accept(ModBlocks.EPOCH_SLAB);
                        output.accept(ModBlocks.EPOCH_FENCE);
                        output.accept(ModBlocks.EPOCH_GATE);
                        output.accept(ModBlocks.EPOCH_DOOR);
                        output.accept(ModBlocks.EPOCH_TRAPDOOR);
                        output.accept(ModBlocks.EPOCH_BUTTON);
                        output.accept(ModBlocks.EPOCH_PRESSURE_PLATE);
                        output.accept(ModItems.EPOCH_SIGN);
                        output.accept(ModItems.EPOCH_HANGING_SIGN);
                        output.accept(ModItems.EPOCH_BOAT);
                        output.accept(ModItems.EPOCH_CHEST_BOAT);
                        output.accept(ModBlocks.EPOCH_CACTUS);
                        output.accept(ModBlocks.EPOCH_SAPLING);
                        output.accept(ModBlocks.UPGRADED_EPOCH_SAPLING);
                        output.accept(ModBlocks.MYRIAD_CACTUS);
                        output.accept(ModBlocks.DRAGONFRUIT_PLANT);

                        // Sword Blocks
                        output.accept(ModBlocks.BROKEN_SWORD_BLOCK);
                        output.accept(ModBlocks.TILTED_BROKEN_SWORD_BLOCK);
                        output.accept(ModBlocks.REVIVAL_SHRINE);
                        output.accept(ModItems.DOG_TAG);
                        output.accept(ModItems.HOMEWARD);

                        // Forcefield Emitters
                        output.accept(ModBlocks.REPELLENT_FORCEFIELD_EMITTER);
                        output.accept(ModBlocks.ATTRACTING_FORCEFIELD_EMITTER);
                        output.accept(ModBlocks.PROTECTION_FORCEFIELD_EMITTER);
                        output.accept(ModBlocks.ANTI_GRIEF_FORCEFIELD_EMITTER);
                        output.accept(ModBlocks.MODIFIER_FORCEFIELD_EMITTER);

                        output.accept(ModBlocks.UPGRADED_OAK_SAPLING);
                        output.accept(ModBlocks.UPGRADED_SPRUCE_SAPLING);
                        output.accept(ModBlocks.UPGRADED_BIRCH_SAPLING);
                        output.accept(ModBlocks.UPGRADED_JUNGLE_SAPLING);
                        output.accept(ModBlocks.UPGRADED_ACACIA_SAPLING);
                        output.accept(ModBlocks.UPGRADED_DARK_OAK_SAPLING);
                        output.accept(ModBlocks.UPGRADED_CHERRY_SAPLING);
                        
                        output.accept(ModBlocks.UPGRADED_AZALEA);
                        output.accept(ModBlocks.UPGRADED_FLOWERING_AZALEA);
                        output.accept(ModBlocks.UPGRADED_MANGROVE_PROPAGULE);
                        output.accept(ModBlocks.UPGRADED_RED_MUSHROOM);
                        output.accept(ModBlocks.UPGRADED_BROWN_MUSHROOM);
                        output.accept(ModBlocks.UPGRADED_CRIMSON_FUNGUS);
                        output.accept(ModBlocks.UPGRADED_WARPED_FUNGUS);

                        output.accept(ModBlocks.STAR_HERB);
                        output.accept(ModBlocks.SCARLET_PASSION_FLOWER);

                        // -------------Foods-------------
                        output.accept(ModItems.ELDERBERRY);
                        output.accept(ModItems.EONIC_DRAGON_FRUIT);
                        output.accept(ModItems.DRAGON_FRUIT);
                        output.accept(ModItems.IRON_ROOTS);
                        output.accept(ModItems.DEVIL_FRUIT);
                        output.accept(ModItems.THE_FIRST_APPLE);
                        output.accept(ModItems.BLOOD_LOTUS);
                        output.accept(ModItems.MAGIC_MUSHROOM);
                        output.accept(ModItems.FOUR_LEAF_CLOVER);
                        output.accept(ModItems.MIRACLE_SEAWEED);
                        output.accept(ModItems.CALCIUM_CURRANT);
                        output.accept(ModItems.MANA_IGNITER);
                        output.accept(ModItems.AETHER_CHARGE);

                        // Potions
                        java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion>> allPotions = java.util.List
                                .of(
                                        net.ganyusbathwater.oririmod.potion.ModPotions.STUNNED_POTION,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.BROKEN_POTION1,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.BROKEN_POTION2,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.BROKEN_POTION3,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.MOB_SENSE_POTION1,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.MOB_SENSE_POTION2,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.ANTI_HEAL_POTION1,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.ANTI_HEAL_POTION2,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.MANA_REGEN_POTION1,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.MANA_REGEN_POTION2,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.TRUE_VISION_POTION1,
                                        net.ganyusbathwater.oririmod.potion.ModPotions.TRUE_VISION_POTION2);
                        for (var potionHolder : allPotions) {
                            output.accept(net.minecraft.world.item.alchemy.PotionContents
                                    .createItemStack(net.minecraft.world.item.Items.POTION, potionHolder));
                            output.accept(net.minecraft.world.item.alchemy.PotionContents
                                    .createItemStack(net.minecraft.world.item.Items.SPLASH_POTION, potionHolder));
                            output.accept(net.minecraft.world.item.alchemy.PotionContents
                                    .createItemStack(net.minecraft.world.item.Items.LINGERING_POTION, potionHolder));
                        }

                        // Enchanted Books
                        itemDisplayParameters.holders().lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
                                .ifPresent(reg -> {
                                    java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment>, Integer> enchs = new java.util.LinkedHashMap<>();
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.SNIPER, 1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.INVINCIBLE, 1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.TEACHER, 3);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.PALADIN, 1);
                                    enchs.put(
                                            net.ganyusbathwater.oririmod.enchantment.ModEnchantments.MANA_REGENERATION,
                                            1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.MANA_CAPACITY,
                                            1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.MANA_SAVINGS, 5);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.CASTING, 5);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.ELEMENT_FIRE, 1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.ELEMENT_WATER,
                                            1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.ELEMENT_NATURE,
                                            1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.ELEMENT_EARTH,
                                            1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.ELEMENT_LIGHT,
                                            1);
                                    enchs.put(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.ELEMENT_DARKNESS,
                                            1);

                                    for (var entry : enchs.entrySet()) {
                                        reg.get(entry.getKey()).ifPresent(ench -> {
                                            for (int lvl = 1; lvl <= entry.getValue(); lvl++) {
                                                output.accept(
                                                        net.minecraft.world.item.EnchantedBookItem.createForEnchantment(
                                                                new net.minecraft.world.item.enchantment.EnchantmentInstance(
                                                                        ench, lvl)));
                                            }
                                        });
                                    }
                                });

                        // -----------Vestiges-----------
                        acceptAllLevels(output, ModItems.BOUND_OF_THE_CELESTIAL_SISTERS);
                        acceptAllLevels(output, ModItems.CANDY_BAG);
                        acceptAllLevels(output, ModItems.CRIT_GLOVE);
                        acceptAllLevels(output, ModItems.DUELLANT_CORTEX);
                        acceptAllLevels(output, ModItems.HEART_OF_THE_TANK);
                        acceptAllLevels(output, ModItems.SCARLET_HEART);
                        acceptAllLevels(output, ModItems.MINERS_LANTERN);
                        acceptAllLevels(output, ModItems.MIRROR_OF_THE_VOID);
                        acceptAllLevels(output, ModItems.PHOENIX_FEATHER);
                        acceptAllLevels(output, ModItems.RELIC_OF_THE_PAST);
                        acceptAllLevels(output, ModItems.SNOW_BOOTS);
                        acceptAllLevels(output, ModItems.SOLIS_BROOCH);
                        acceptAllLevels(output, ModItems.SPRING);
                        acceptAllLevels(output, ModItems.STIGMA_OF_DARKNESS);
                        acceptAllLevels(output, ModItems.STRANGE_ENDER_EYE);
                        acceptAllLevels(output, ModItems.STRIDER_SCALE);
                        acceptAllLevels(output, ModItems.WITHER_ROSE);
                        output.accept(ModItems.ESSENCE_OF_DARKNESS.get());
                        output.accept(ModItems.MERMAID_SCALE.get());
                        output.accept(ModItems.KITSUNE_BELL.get());
                        output.accept(ModItems.LAMIA_SCALE.get());
                        output.accept(ModItems.ELVEN_JEWLERY.get());
                        output.accept(ModItems.SILENT_NEREID_SCALE.get());
                        output.accept(ModItems.LIZARD_SCALE.get());
                        output.accept(ModItems.FAIRY_ESSENCE.get());
                        output.accept(ModItems.FELINE_ESSENCE.get());
                        output.accept(ModItems.FUNGUS_ESSENCE.get());
                        output.accept(ModItems.WARDEN_CRYSTAL.get());
                        output.accept(ModItems.ARACHNE_ESSENCE.get());
                        output.accept(ModItems.MAGICAL_CARROT.get());
                        output.accept(ModItems.DRYAD_BULB.get());
                        output.accept(ModItems.UPGRADED_ELVEN_JEWLERY.get());
                        output.accept(ModItems.UPGRADED_FELINE_ESSENCE.get());
                        output.accept(ModItems.UPGRADED_MAGICAL_CARROT.get());
                        output.accept(ModItems.UPGRADED_LAMIA_SCALE.get());
                        output.accept(ModItems.UPGRADED_ARACHNE_ESSENCE.get());
                        output.accept(ModItems.UPGRADED_FAIRY_ESSENCE.get());
                        output.accept(ModItems.UPGRADED_DRYAD_BULB.get());
                        output.accept(ModItems.UPGRADED_DWARF_ESSENCE.get());
                        output.accept(ModItems.UPGRADED_WARDEN_CRYSTAL.get());
                        output.accept(ModItems.UPGRADED_KITSUNE_BELL.get());
                        output.accept(ModItems.UPGRADED_MERMAID_SCALE.get());
                        output.accept(ModItems.UPGRADED_SILENT_NEREID_SCALE.get());
                        output.accept(ModItems.UPGRADED_GOBLIN_ESSENCE.get());
                        output.accept(ModItems.UPGRADED_ORC_ESSENCE.get());
                        output.accept(ModItems.UPGRADED_LIZARD_SCALE.get());
                        output.accept(ModItems.UPGRADED_FUNGUS_ESSENCE.get());

                        // ------------Weapons------------
                        output.accept(ModItems.JADE_SHIELD);
                        output.accept(ModItems.WOOD_SCYTHE);
                        output.accept(ModItems.STONE_SCYTHE);
                        output.accept(ModItems.IRON_SCYTHE);
                        output.accept(ModItems.GOLD_SCYTHE);
                        output.accept(ModItems.DIAMOND_SCYTHE);
                        output.accept(ModItems.NETHERITE_SCYTHE);
                        output.accept(ModItems.ANCIENT_SCYTHE);
                        output.accept(ModItems.BLACK_ICE_SCYTHE);
                        output.accept(ModItems.CRYSTAL_SCYTHE);
                        output.accept(ModItems.GILDED_NETHERITE_SCYTHE);
                        output.accept(ModItems.PRISMARINE_SCYTHE);
                        output.accept(ModItems.MOLTEN_SCYTHE);
                        output.accept(ModItems.THE_HARBINGER);
                        output.accept(ModItems.PANDORAS_BLADE);
                        output.accept(ModItems.SEPSIS_PICKAXE);
                        acceptAllLevels(output, ModItems.ORAPHIM_BOW);
                        output.accept(ModItems.ARCUS_LUCIS);
                        output.accept(ModItems.PIRATE_SABER);

                        output.accept(ModItems.ICE_SWORD);
                        acceptAllLevels(output, ModItems.JADE_OATH);

                        output.accept(ModItems.MJOELNIR);
                        output.accept(ModItems.LAW_BREAKER);
                        output.accept(ModItems.STELLA_PERDITOR);
                        output.accept(ModItems.QILINS_WRATH);
                        output.accept(ModItems.SOLS_EMBRACE);
                        acceptAllLevels(output, ModItems.ARBITER_CROSSBOW);
                        output.accept(ModItems.ELEMENTAL_CHOIR);

                        output.accept(ModItems.TNT_ARROW);
                        output.accept(ModItems.EVENT_HORIZON_ARROW);
                        output.accept(ModItems.DRAGON_IRON_ARROW);
                        output.accept(ModItems.FROST_ARROW);
                        output.accept(ModItems.COPPER_ARROW);
                        output.accept(ModItems.SONIC_ARROW);

                        output.accept(ModItems.STAFF_OF_WISE);
                        output.accept(ModItems.STAFF_OF_EARTH);
                        output.accept(ModItems.STAFF_OF_FOREST);
                        acceptAllLevels(output, ModItems.ONE_THOUSAND_SCREAMS);
                        acceptAllLevels(output, ModItems.STAFF_OF_HELL);
                        acceptAllLevels(output, ModItems.STAFF_OF_COSMOS);
                        acceptAllLevels(output, ModItems.STAFF_OF_ETERNAL_ICE);
                        acceptAllLevels(output, ModItems.STAFF_OF_SEPSIS);
                        output.accept(ModItems.AOE_TEST_ITEM);
                        output.accept(ModItems.STAFF_OF_VOID);
                        output.accept(ModItems.DODOCO);
                        output.accept(ModItems.BOOK_OF_AMATEUR);
                        output.accept(ModItems.BOOK_OF_APPRENTICE);
                        output.accept(ModItems.BOOK_OF_JOURNEYMAN);
                        output.accept(ModItems.BOOK_OF_WISE);
                        output.accept(ModItems.STAFF_OF_ALMIGHTY);
                        output.accept(ModItems.THE_GODSEEKER);
                        output.accept(ModItems.BOSS_ATTACK_DEBUG_WAND);
                        output.accept(ModItems.MAGIC_DEBUG_STICK);
                        output.accept(ModItems.VISUAL_DEBUG_ITEM);
                        output.accept(ModItems.NATURAL_DISASTER_DEBUG_ITEM);
                        output.accept(ModItems.DUNGEON_SKIPPER.get());
                        output.accept(ModItems.COSMIC_EXAMPLE); // Stage 1 tooltip test item
                        acceptAllLevels(output, ModItems.ZOMBIE_ENCYCLOPEDIA);
                        acceptAllLevels(output, ModItems.EYE_OF_DESOLATION_MANUAL);
                        acceptAllLevels(output, ModItems.SKELETON_ENCYCLOPEDIA);
                        acceptAllLevels(output, ModItems.IRON_GOLEM_MANUAL);
                        acceptAllLevels(output, ModItems.BLAZING_PYROMANIAC_GUIDE);
                        acceptAllLevels(output, ModItems.MAGMA_COOKING_BOOK);
                        acceptAllLevels(output, ModItems.SLIMY_COOKING_BOOK);
                        acceptAllLevels(output, ModItems.IVY_BOTANIC_GUIDE);
                        output.accept(ModItems.FIRE_ZOMBIE_SPAWN_EGG);
                        output.accept(ModItems.SPORE_ZOMBIE_SPAWN_EGG);
                        output.accept(ModItems.SPLINTER_SPIDER_SPAWN_EGG);
                        output.accept(ModItems.SPORE_BLOSSOM_SPAWN_EGG);
                        output.accept(ModItems.EYE_OF_DESOLATION_SPAWN_EGG);
                        output.accept(ModItems.BLIZZA_SPAWN_EGG);
                        output.accept(ModItems.VENOMOUS_PLANT_SPAWN_EGG);
                        output.accept(ModItems.MERMAID_SPAWN_EGG);
                        output.accept(ModItems.SILENT_NEREID_SPAWN_EGG);
                        output.accept(ModItems.SILENT_CLAM_SPAWN_EGG);
                        output.accept(ModItems.LAMIA_SPAWN_EGG);
                        output.accept(ModItems.DEVIARTRAS_SPAWN_EGG);
                        output.accept(ModItems.PATIENTIA_SPAWN_EGG);
                        output.accept(ModItems.PANDEMONIUS_SPAWN_EGG);
                        output.accept(ModItems.PANDEMONIA_SPAWN_EGG);
                        output.accept(ModItems.LOADED_BLAZE_SPAWN_EGG);
                        output.accept(ModItems.REX_ARANEA_SPAWN_EGG);
                        output.accept(ModItems.FAIRY_SPAWN_EGG);
                        output.accept(ModItems.DRYAD_SPAWN_EGG);
                        output.accept(ModItems.NOXUS_KNIGHT_SPAWN_EGG);
                        output.accept(ModItems.NOXUS_GENERAL_SPAWN_EGG);
                        output.accept(ModItems.NOXUS_PALADIN_SPAWN_EGG);
                        output.accept(ModItems.NOXUS_CULTIST_SPAWN_EGG);
                        output.accept(ModItems.DUNGEON_MARKER_SPAWN_EGG);
                        output.accept(ModItems.DUNGEON_KEEPER_SPAWN_EGG);
                        output.accept(ModItems.ABSCESS_HEART_SPAWN_EGG);

                        // ------------Armor---------------
                        output.accept(ModItems.CRYSTAL_HELMET);
                        output.accept(ModItems.CRYSTAL_CHESTPLATE);
                        output.accept(ModItems.CRYSTAL_LEGGINGS);
                        output.accept(ModItems.CRYSTAL_BOOTS);

                        output.accept(ModItems.IRON_NOXUS_HELMET);
                        output.accept(ModItems.NETHERITE_NOXUS_HELMET);
                        output.accept(ModItems.GILDED_NETHERRITE_NOXUS_HELMET);

                        output.accept(ModItems.ANCIENT_HELMET);
                        output.accept(ModItems.ANCIENT_CHESTPLATE);
                        output.accept(ModItems.ANCIENT_LEGGINGS);
                        output.accept(ModItems.ANCIENT_BOOTS);

                        output.accept(ModItems.GILDED_NETHERRITE_HELMET);
                        output.accept(ModItems.GILDED_NETHERRITE_CHESTPLATE);
                        output.accept(ModItems.GILDED_NETHERRITE_LEGGINGS);
                        output.accept(ModItems.GILDED_NETHERRITE_BOOTS);

                        output.accept(ModItems.BLUE_ICE_HELMET);
                        output.accept(ModItems.BLUE_ICE_CHESTPLATE);
                        output.accept(ModItems.BLUE_ICE_LEGGINGS);
                        output.accept(ModItems.BLUE_ICE_BOOTS);

                        output.accept(ModItems.MOLTEN_HELMET);
                        output.accept(ModItems.MOLTEN_CHESTPLATE);
                        output.accept(ModItems.MOLTEN_LEGGINGS);
                        output.accept(ModItems.MOLTEN_BOOTS);

                        output.accept(ModItems.PRISMARINE_HELMET);
                        output.accept(ModItems.PRISMARINE_CHESTPLATE);
                        output.accept(ModItems.PRISMARINE_LEGGINGS);
                        output.accept(ModItems.PRISMARINE_BOOTS);

                        output.accept(ModItems.SEPSIS_HELMET);
                        output.accept(ModItems.SEPSIS_CHESTPLATE);
                        output.accept(ModItems.SEPSIS_LEGGINGS);
                        output.accept(ModItems.SEPSIS_BOOTS);

                        output.accept(ModItems.DRAGON_IRON_HELMET);
                        output.accept(ModItems.DRAGON_IRON_CHESTPLATE);
                        output.accept(ModItems.DRAGON_IRON_LEGGINGS);
                        output.accept(ModItems.DRAGON_IRON_BOOTS);

                    }).build());

    public static final Supplier<CreativeModeTab> ORIRI_COLLECTIBLES_TAB = CREATIVE_MODE_TAB.register(
            "creative.oriri_tab_misc",
            () -> CreativeModeTab.builder().icon(() -> new ItemStack(ModItems.THE_FOOL.get()))
                    .withTabsBefore(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "oriri_tab"))
                    .title(Component.translatable("creative.oriri_tab_misc"))
                    .displayItems((itemDisplayParameters, output) -> {

                        // -------------Arkana-------------
                        output.accept(ModItems.THE_FOOL);
                        output.accept(ModItems.THE_MAGICIAN);
                        output.accept(ModItems.THE_HIGH_PRIESTESS);
                        output.accept(ModItems.THE_EMPRESS);
                        output.accept(ModItems.THE_EMPEROR);
                        output.accept(ModItems.THE_HIEROPHANT);
                        output.accept(ModItems.THE_LOVERS);
                        output.accept(ModItems.THE_CHARIOT);
                        output.accept(ModItems.STRENGTH);
                        output.accept(ModItems.THE_HERMIT);
                        output.accept(ModItems.WHEEL_OF_FORTUNE);
                        output.accept(ModItems.JUSTICE);
                        output.accept(ModItems.THE_HANGED_MAN);
                        output.accept(ModItems.DEATH);
                        output.accept(ModItems.TEMPERANCE);
                        output.accept(ModItems.THE_DEVIL);
                        output.accept(ModItems.THE_TOWER);
                        output.accept(ModItems.THE_STAR);
                        output.accept(ModItems.THE_MOON);
                        output.accept(ModItems.THE_SUN);
                        output.accept(ModItems.JUDGEMENT);
                        output.accept(ModItems.THE_WORLD);

                        // -------------Dungeon Secrets-------------
                        boolean addedWish = false;
                        for (net.ganyusbathwater.oririmod.dungeon.DungeonDefinition def : net.ganyusbathwater.oririmod.dungeon.DungeonDefinitionRegistry.all()) {
                            if ("tutorial_crawl".equals(def.id())) {
                                continue;
                            }
                            output.accept(net.ganyusbathwater.oririmod.item.custom.WishUponAStarItem.createForDungeon(def.id()));
                            addedWish = true;
                        }
                        if (!addedWish) {
                            output.accept(net.ganyusbathwater.oririmod.item.custom.WishUponAStarItem.createForDungeon(
                                    net.ganyusbathwater.oririmod.item.custom.WishUponAStarItem.DEFAULT_DUNGEON_ID));
                        }

                    }).build());

    private static void acceptAllLevels(CreativeModeTab.Output output,
            Supplier<? extends net.minecraft.world.item.Item> itemSupplier) {
        acceptLevels(output, itemSupplier, 3);
    }

    private static void acceptLevels(CreativeModeTab.Output output,
            Supplier<? extends net.minecraft.world.item.Item> itemSupplier, int maxLevel) {
        for (int i = 1; i <= maxLevel; i++) {
            ItemStack stack = new ItemStack(itemSupplier.get());
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            tag.putInt("oriri_level", i);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(tag));
            output.accept(stack);
        }
    }

    public static void registerItemGroups(IEventBus eventBus) {
        CREATIVE_MODE_TAB.register(eventBus);
        OririMod.LOGGER.info("Registering Item Groups for " + OririMod.MOD_ID);
    }
}
