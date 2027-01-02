package net.ganyusbathwater.oririmod.datagen;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public class ModItemModelProvider extends ItemModelProvider {
        public ModItemModelProvider(PackOutput output, String modid, ExistingFileHelper existingFileHelper) {
                super(output, modid, existingFileHelper);
        }

        @Override
        protected void registerModels() {
                // -------------Items-------------

                basicItem(ModItems.FIRE_CRYSTAL.get());
                basicItem(ModItems.SECRET_INFORMATION.get());
                basicItem(ModItems.SCARLET_VIAL.get());
                basicItem(ModItems.SEPSIS_ORE.get());
                basicItem(ModItems.SEPSIS_INGOT.get());
                basicItem(ModItems.PUS_SAC.get());
                basicItem(ModItems.COOKED_PUS_SAC.get());
                basicItem(ModItems.BLOOD_BALL.get());
                basicItem(ModItems.PUS_BALL.get());
                basicItem(ModItems.MANA_MANIFESTATION.get());
                basicItem(ModItems.MOON_STONE.get());
                basicItem(ModItems.DAMNED_SOUL.get());
                basicItem(ModItems.HOLLOW_SOUL.get());
                basicItem(ModItems.IRAS_SOUL_FRAGMENT.get());
                basicItem(ModItems.IRON_STICK.get());
                basicItem(ModItems.POWER_SOUL.get());
                basicItem(ModItems.TORTURED_SOUL.get());
                basicItem(ModItems.VOID_SOUL.get());
                basicItem(ModItems.PRISMARINE_IRON_INGOT.get());
                basicItem(ModItems.MOLTEN_INGOT.get());
                basicItem(ModItems.BLUE_ICE_INGOT.get());
                basicItem(ModItems.GILDED_NETHERRITE_INGOT.get());
                basicItem(ModItems.ANCIENT_INGOT.get());
                basicItem(ModItems.CRYSTAL_INGOT.get());
                basicItem(ModItems.MAGIC_UPGRADE_TEMPLATE.get());
                basicItem(ModItems.FLUORITE_CRYSTAL.get());
                basicItem(ModItems.JADE.get());
                basicItem(ModItems.RAW_DRAGON_IRON.get());
                basicItem(ModItems.DRAGON_IRON_INGOT.get());
                
                // Soul Harvester Items
                withExistingParent(ModItems.SOUL_SHARD.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/soul_shard_base"))
                        .texture("layer1", modLoc("item/soul_shard_overlay"));
                basicItem(ModItems.SOUL_COLLECTOR.get());
                basicItem(ModItems.SOUL_HARVESTER_SPEED_UPGRADE.get());
                basicItem(ModItems.SOUL_HARVESTER_LOOTING_UPGRADE.get());
                basicItem(ModItems.SOUL_HARVESTER_XP_UPGRADE.get());
                basicItem(ModItems.SOUL_HARVESTER_FIRE_ASPECT_UPGRADE.get());
                basicItem(ModItems.SOUL_HARVESTER_PLAYER_KILL_UPGRADE.get());

                // -------------Blocks------------


                simpleBlockItem(ModBlocks.ELDERBUSH_BLOCK.get());
                simpleBlockItem(ModBlocks.MAGIC_BARRIER_BLOCK.get());
                simpleBlockItem(ModBlocks.MAGIC_BARRIER_CORE_BLOCK.get());
                withExistingParent(ModBlocks.FOG_SOURCE.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/fog_source"));
                withExistingParent(ModBlocks.VOLUME_FOG_SOURCE.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/volume_fog_source"));
                withExistingParent(ModBlocks.DENSE_FOG_SOURCE.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/dense_fog_source"));
                simpleBlockItem(ModBlocks.ELDER_LOG_BLOCK.get());
                simpleBlockItem(ModBlocks.STRIPPED_ELDER_LOG_BLOCK.get());
                simpleBlockItem(ModBlocks.CRACKED_ELDER_LOG_BLOCK.get());
                simpleBlockItem(ModBlocks.ELDER_PLANKS.get());
                simpleBlockItem(ModBlocks.ELDER_LEAVES.get());
                saplingItem(ModBlocks.ELDER_SAPLING);
                withExistingParent(ModBlocks.STAR_HERB.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("block/star_herb"))
                                .texture("layer1", modLoc("block/star_herb_emissive"));
                simpleBlockItem(ModBlocks.ELDER_STEM_BLOCK.get());
                simpleBlockItem(ModBlocks.STRIPPED_ELDER_STEM_BLOCK.get());
                simpleBlockItem(ModBlocks.MANA_CRYSTAL_BLOCK.get());
                saplingItem(ModBlocks.MANA_CRYSTAL_CLUSTER);
                simpleBlockItem(ModBlocks.FLUORITE_BLOCK.get());
                withExistingParent(ModBlocks.FLUORITE_CLUSTER.getId().getPath(), ResourceLocation.parse("item/generated"))
                                .texture("layer0", modLoc("block/fluorite_crystal_cluster"));
                simpleBlockItem(ModBlocks.JADE_BLOCK.get());
                simpleBlockItem(ModBlocks.JADE_ORE.get());
                simpleBlockItem(ModBlocks.DEEPSLATE_JADE_ORE.get());
                simpleBlockItem(ModBlocks.DRAGON_IRON_ORE.get());
                simpleBlockItem(ModBlocks.DEEPSLATE_DRAGON_IRON_ORE.get());
                simpleBlockItem(ModBlocks.JADE_STAIRS.get());
                simpleBlockItem(ModBlocks.JADE_SLAB.get());
                wallItem(ModBlocks.JADE_WALL, ModBlocks.JADE_BLOCK);
                simpleBlockItem(ModBlocks.ELDER_LEAVES_FLOWERING.get());
                simpleBlockItem(ModBlocks.ELDER_SPORE_BLOSSOM.get());
                simpleBlockItem(ModBlocks.ELDER_STAIRS.get());
                simpleBlockItem(ModBlocks.ELDER_SLAB.get());
                simpleBlockItem(ModBlocks.ELDER_GATE.get());
                fenceItem(ModBlocks.ELDER_FENCE, ModBlocks.ELDER_PLANKS);
                doorItem(ModBlocks.ELDER_DOOR);
                trapdoorItem(ModBlocks.ELDER_TRAPDOOR);
                buttonItem(ModBlocks.ELDER_BUTTON, ModBlocks.ELDER_PLANKS);
                withExistingParent(ModBlocks.ELDER_PRESSURE_PLATE.getId().getPath(), modLoc("block/elder_pressure_plate"));
                basicItem(ModItems.ELDER_SIGN.get());
                basicItem(ModItems.ELDER_HANGING_SIGN.get());
                basicItem(ModItems.ELDER_BOAT.get());
                basicItem(ModItems.ELDER_CHEST_BOAT.get());

                // Scarlet Blocks
                simpleBlockItem(ModBlocks.SCARLET_LOG.get());
                simpleBlockItem(ModBlocks.STRIPPED_SCARLET_LOG.get());
                simpleBlockItem(ModBlocks.SCARLET_PLANKS.get());
                simpleBlockItem(ModBlocks.SCARLET_STAIRS.get());
                simpleBlockItem(ModBlocks.SCARLET_SLAB.get());
                fenceItem(ModBlocks.SCARLET_FENCE, ModBlocks.SCARLET_PLANKS);
                simpleBlockItem(ModBlocks.SCARLET_GATE.get());
                doorItem(ModBlocks.SCARLET_DOOR);
                trapdoorItem(ModBlocks.SCARLET_TRAPDOOR);
                simpleBlockItem(ModBlocks.SCARLET_LEAVES.get());
                simpleBlockItem(ModBlocks.SCARLET_STEM.get());
                simpleBlockItem(ModBlocks.STRIPPED_SCARLET_STEM.get());
                buttonItem(ModBlocks.SCARLET_BUTTON, ModBlocks.SCARLET_PLANKS);
                withExistingParent(ModBlocks.SCARLET_PRESSURE_PLATE.getId().getPath(), modLoc("block/scarlet_pressure_plate"));
                basicItem(ModItems.SCARLET_SIGN.get());
                basicItem(ModItems.SCARLET_HANGING_SIGN.get());
                basicItem(ModItems.SCARLET_BOAT.get());
                basicItem(ModItems.SCARLET_CHEST_BOAT.get());

                simpleBlockItem(ModBlocks.SCARLET_STONE.get());
                simpleBlockItem(ModBlocks.SCARLET_STONE_STAIRS.get());
                simpleBlockItem(ModBlocks.SCARLET_STONE_SLAB.get());
                simpleBlockItem(ModBlocks.SCARLET_STONE_PRESSURE_PLATE.get());
                buttonItem(ModBlocks.SCARLET_STONE_BUTTON, ModBlocks.SCARLET_STONE);

                simpleBlockItem(ModBlocks.FLESH_STONE_STAIRS.get());
                simpleBlockItem(ModBlocks.FLESH_STONE_SLAB.get());
                wallItem(ModBlocks.FLESH_STONE_WALL, ModBlocks.FLESH_STONE);
                simpleBlockItem(ModBlocks.FLESH_STONE_PRESSURE_PLATE.get());
                buttonItem(ModBlocks.FLESH_STONE_BUTTON, ModBlocks.FLESH_STONE);

                simpleBlockItem(ModBlocks.NECROTIC_FLESH_STONE_STAIRS.get());
                simpleBlockItem(ModBlocks.NECROTIC_FLESH_STONE_SLAB.get());
                wallItem(ModBlocks.NECROTIC_FLESH_STONE_WALL, ModBlocks.NECROTIC_FLESH_STONE);
                simpleBlockItem(ModBlocks.NECROTIC_FLESH_STONE_PRESSURE_PLATE.get());
                buttonItem(ModBlocks.NECROTIC_FLESH_STONE_BUTTON, ModBlocks.NECROTIC_FLESH_STONE);

                simpleBlockItem(ModBlocks.SCARLET_COBBLESTONE.get());
                simpleBlockItem(ModBlocks.SCARLET_COBBLESTONE_STAIRS.get());
                simpleBlockItem(ModBlocks.SCARLET_COBBLESTONE_SLAB.get());
                wallItem(ModBlocks.SCARLET_COBBLESTONE_WALL, ModBlocks.SCARLET_COBBLESTONE);

                simpleBlockItem(ModBlocks.MOSSY_SCARLET_COBBLESTONE.get());
                simpleBlockItem(ModBlocks.MOSSY_SCARLET_COBBLESTONE_STAIRS.get());
                simpleBlockItem(ModBlocks.MOSSY_SCARLET_COBBLESTONE_SLAB.get());
                wallItem(ModBlocks.MOSSY_SCARLET_COBBLESTONE_WALL, ModBlocks.MOSSY_SCARLET_COBBLESTONE);

                simpleBlockItem(ModBlocks.SMOOTH_SCARLET_STONE.get());
                simpleBlockItem(ModBlocks.SMOOTH_SCARLET_STONE_SLAB.get());

                simpleBlockItem(ModBlocks.SCARLET_STONE_BRICKS.get());
                simpleBlockItem(ModBlocks.SCARLET_STONE_BRICK_STAIRS.get());
                simpleBlockItem(ModBlocks.SCARLET_STONE_BRICK_SLAB.get());
                wallItem(ModBlocks.SCARLET_STONE_BRICK_WALL, ModBlocks.SCARLET_STONE_BRICKS);

                simpleBlockItem(ModBlocks.CHISELED_SCARLET_STONE_BRICKS.get());
                simpleBlockItem(ModBlocks.CRACKED_SCARLET_STONE_BRICKS.get());

                simpleBlockItem(ModBlocks.MOSSY_SCARLET_STONE_BRICKS.get());
                simpleBlockItem(ModBlocks.MOSSY_SCARLET_STONE_BRICK_STAIRS.get());
                simpleBlockItem(ModBlocks.MOSSY_SCARLET_STONE_BRICK_SLAB.get());
                wallItem(ModBlocks.MOSSY_SCARLET_STONE_BRICK_WALL, ModBlocks.MOSSY_SCARLET_STONE_BRICKS);

                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE.get());
                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_STAIRS.get());
                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_SLAB.get());
                wallItem(ModBlocks.SCARLET_DEEPSLATE_WALL, ModBlocks.SCARLET_DEEPSLATE);

                simpleBlockItem(ModBlocks.COBBLED_SCARLET_DEEPSLATE.get());
                simpleBlockItem(ModBlocks.COBBLED_SCARLET_DEEPSLATE_STAIRS.get());
                simpleBlockItem(ModBlocks.COBBLED_SCARLET_DEEPSLATE_SLAB.get());
                wallItem(ModBlocks.COBBLED_SCARLET_DEEPSLATE_WALL, ModBlocks.COBBLED_SCARLET_DEEPSLATE);

                simpleBlockItem(ModBlocks.POLISHED_SCARLET_DEEPSLATE.get());
                simpleBlockItem(ModBlocks.POLISHED_SCARLET_DEEPSLATE_STAIRS.get());
                simpleBlockItem(ModBlocks.POLISHED_SCARLET_DEEPSLATE_SLAB.get());
                wallItem(ModBlocks.POLISHED_SCARLET_DEEPSLATE_WALL, ModBlocks.POLISHED_SCARLET_DEEPSLATE);

                simpleBlockItem(ModBlocks.CHISELED_SCARLET_DEEPSLATE.get());
                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_BRICKS.get());
                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_BRICK_STAIRS.get());
                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_BRICK_SLAB.get());
                wallItem(ModBlocks.SCARLET_DEEPSLATE_BRICK_WALL, ModBlocks.SCARLET_DEEPSLATE_BRICKS);

                simpleBlockItem(ModBlocks.CRACKED_SCARLET_DEEPSLATE_BRICKS.get());

                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_TILES.get());
                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_TILE_STAIRS.get());
                simpleBlockItem(ModBlocks.SCARLET_DEEPSLATE_TILE_SLAB.get());
                wallItem(ModBlocks.SCARLET_DEEPSLATE_TILE_WALL, ModBlocks.SCARLET_DEEPSLATE_TILES);

                simpleBlockItem(ModBlocks.CRACKED_SCARLET_DEEPSLATE_TILES.get());

                simpleBlockItem(ModBlocks.SCARLET_MOSS.get());

                // Sol Sand Blocks
                simpleBlockItem(ModBlocks.SOL_SAND.get());
                simpleBlockItem(ModBlocks.SOL_SANDSTONE.get());
                simpleBlockItem(ModBlocks.CUT_SOL_SANDSTONE.get());
                simpleBlockItem(ModBlocks.CHISELED_SOL_SANDSTONE.get());
                simpleBlockItem(ModBlocks.SMOOTH_SOL_SANDSTONE.get());
                simpleBlockItem(ModBlocks.SOL_SANDSTONE_BRICKS.get());
                simpleBlockItem(ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get());
                simpleBlockItem(ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get());
                wallItem(ModBlocks.SOL_SANDSTONE_BRICK_WALL, ModBlocks.SOL_SANDSTONE_BRICKS);
                simpleBlockItem(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS.get());
                simpleBlockItem(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_STAIRS.get());
                simpleBlockItem(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_SLAB.get());
                wallItem(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_WALL, ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS);
                simpleBlockItem(ModBlocks.CRACKED_SOL_SANDSTONE_BRICKS.get());
                simpleBlockItem(ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS.get());

                // Blood Sludge & Pus Sludge
                simpleBlockItem(ModBlocks.BLOOD_SLUDGE.get());
                simpleBlockItem(ModBlocks.PUS_SLUDGE.get());

                // Abscess Caves Block Items
                withExistingParent(ModBlocks.PURULENT_MEMBRANE.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("block/purulent_membrane"));
                withExistingParent(ModBlocks.PUS_VEINS.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("block/pus_veins"));
                withExistingParent(ModBlocks.PUS_SAC_BUSH.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("block/pus_sac_bush_stage2"));

                // Glass & Panes
                simpleBlockItem(ModBlocks.SOL_GLASS.get());
                paneItem(ModBlocks.SOL_GLASS_PANE, ModBlocks.SOL_GLASS);

                // Sword Blocks
                simpleBlockItem(ModBlocks.BROKEN_SWORD_BLOCK.get());
                simpleBlockItem(ModBlocks.TILTED_BROKEN_SWORD_BLOCK.get());

                // ===== NEW BLOCKS: Hardened Manashroom & Abyss Crown =====
                withExistingParent(ModBlocks.BLOOD_CAP_BLOCK.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/blood_cap"));
                withExistingParent(ModBlocks.GLOWLINGS_BLOCK.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/glowlings"));
                withExistingParent(ModBlocks.MOONSHROOM_BLOCK.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/moonshrooms"));

                simpleBlockItem(ModBlocks.HARDENED_MANASHROOM.get());
                simpleBlockItem(ModBlocks.ABYSS_CROWN_LOG.get());
                simpleBlockItem(ModBlocks.STRIPPED_ABYSS_CROWN_LOG.get());
                simpleBlockItem(ModBlocks.ABYSS_CROWN_STEM.get());
                simpleBlockItem(ModBlocks.STRIPPED_ABYSS_CROWN_STEM.get());
                simpleBlockItem(ModBlocks.ABYSS_CROWN_PLANKS.get());
                simpleBlockItem(ModBlocks.ABYSS_CROWN_STAIRS.get());
                simpleBlockItem(ModBlocks.ABYSS_CROWN_SLAB.get());
                simpleBlockItem(ModBlocks.ABYSS_CROWN_GATE.get());
                fenceItem(ModBlocks.ABYSS_CROWN_FENCE, ModBlocks.ABYSS_CROWN_PLANKS);
                doorItem(ModBlocks.ABYSS_CROWN_DOOR);
                trapdoorItem(ModBlocks.ABYSS_CROWN_TRAPDOOR);
                buttonItem(ModBlocks.ABYSS_CROWN_BUTTON, ModBlocks.ABYSS_CROWN_PLANKS);
                withExistingParent(ModBlocks.ABYSS_CROWN_PRESSURE_PLATE.getId().getPath(), modLoc("block/abyss_crown_pressure_plate"));
                basicItem(ModItems.ABYSS_CROWN_SIGN.get());
                basicItem(ModItems.ABYSS_CROWN_HANGING_SIGN.get());
                basicItem(ModItems.ABYSS_CROWN_BOAT.get());
                basicItem(ModItems.ABYSS_CROWN_CHEST_BOAT.get());

                // ===== ELDER PINE ITEMS =====
                simpleBlockItem(ModBlocks.ELDER_PINE_LOG.get());
                simpleBlockItem(ModBlocks.STRIPPED_ELDER_PINE_LOG.get());
                simpleBlockItem(ModBlocks.ELDER_PINE_WOOD.get());
                simpleBlockItem(ModBlocks.STRIPPED_ELDER_PINE_WOOD.get());
                simpleBlockItem(ModBlocks.ELDER_PINE_PLANKS.get());
                simpleBlockItem(ModBlocks.ELDER_PINE_STAIRS.get());
                simpleBlockItem(ModBlocks.ELDER_PINE_SLAB.get());
                simpleBlockItem(ModBlocks.ELDER_PINE_GATE.get());
                fenceItem(ModBlocks.ELDER_PINE_FENCE, ModBlocks.ELDER_PINE_PLANKS);
                doorItem(ModBlocks.ELDER_PINE_DOOR);
                trapdoorItem(ModBlocks.ELDER_PINE_TRAPDOOR);
                buttonItem(ModBlocks.ELDER_PINE_BUTTON, ModBlocks.ELDER_PINE_PLANKS);
                withExistingParent(ModBlocks.ELDER_PINE_PRESSURE_PLATE.getId().getPath(), modLoc("block/elder_pine_pressure_plate"));
                basicItem(ModItems.ELDER_PINE_SIGN.get());
                basicItem(ModItems.ELDER_PINE_HANGING_SIGN.get());
                basicItem(ModItems.ELDER_PINE_BOAT.get());
                basicItem(ModItems.ELDER_PINE_CHEST_BOAT.get());
                simpleBlockItem(ModBlocks.ELDER_PINE_LEAVES.get());
                saplingItem(ModBlocks.ELDER_PINE_SAPLING);
                withExistingParent(ModBlocks.UPGRADED_ELDER_PINE_SAPLING.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/elder_pine_sapling"));

                // ===== VILE PLAINS & VILE CAVES =====
                simpleBlockItem(ModBlocks.VILE_STAIRS.get());
                simpleBlockItem(ModBlocks.VILE_SLAB.get());
                simpleBlockItem(ModBlocks.VILE_GATE.get());
                fenceItem(ModBlocks.VILE_FENCE, ModBlocks.VILE_PLANKS);
                doorItem(ModBlocks.VILE_DOOR);
                trapdoorItem(ModBlocks.VILE_TRAPDOOR);
                buttonItem(ModBlocks.VILE_BUTTON, ModBlocks.VILE_PLANKS);
                withExistingParent(ModBlocks.VILE_PRESSURE_PLATE.getId().getPath(), modLoc("block/vile_pressure_plate"));
                basicItem(ModItems.VILE_SIGN.get());
                basicItem(ModItems.VILE_HANGING_SIGN.get());
                basicItem(ModItems.VILE_BOAT.get());
                basicItem(ModItems.VILE_CHEST_BOAT.get());
                saplingItem(ModBlocks.VILE_SAPLING);
                withExistingParent(ModBlocks.UPGRADED_VILE_SAPLING.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/vile_sapling"));

                // ===== ELDER VALLEYS =====
                withExistingParent(ModBlocks.CATTAIL.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("item/cattail"));

                // ===== GOLDEN SAVANNA =====
                simpleBlockItem(ModBlocks.CALICHE.get());
                simpleBlockItem(ModBlocks.CALICHE_STAIRS.get());
                simpleBlockItem(ModBlocks.CALICHE_SLAB.get());
                wallItem(ModBlocks.CALICHE_WALL, ModBlocks.CALICHE);

                simpleBlockItem(ModBlocks.POLISHED_CALICHE.get());
                simpleBlockItem(ModBlocks.POLISHED_CALICHE_STAIRS.get());
                simpleBlockItem(ModBlocks.POLISHED_CALICHE_SLAB.get());
                wallItem(ModBlocks.POLISHED_CALICHE_WALL, ModBlocks.POLISHED_CALICHE);

                simpleBlockItem(ModBlocks.CALICHE_BRICKS.get());
                simpleBlockItem(ModBlocks.CALICHE_BRICK_STAIRS.get());
                simpleBlockItem(ModBlocks.CALICHE_BRICK_SLAB.get());
                wallItem(ModBlocks.CALICHE_BRICK_WALL, ModBlocks.CALICHE_BRICKS);
                simpleBlockItem(ModBlocks.CHISELED_CALICHE.get());

                // ===== THE SILENT DEPTHS =====
                simpleBlockItem(ModBlocks.ABYSSAL_BASALT.get());
                simpleBlockItem(ModBlocks.ABYSSAL_BASALT_STAIRS.get());
                simpleBlockItem(ModBlocks.ABYSSAL_BASALT_SLAB.get());

                simpleBlockItem(ModBlocks.POLISHED_ABYSSAL_BASALT.get());
                simpleBlockItem(ModBlocks.POLISHED_ABYSSAL_BASALT_STAIRS.get());
                simpleBlockItem(ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB.get());
                this.withExistingParent(ModBlocks.POLISHED_ABYSSAL_BASALT_WALL.getId().getPath(), mcLoc("block/wall_inventory"))
                        .texture("wall", modLoc("block/polished_abyssal_basalt_side"));

                simpleBlockItem(ModBlocks.ABYSSAL_BASALT_BRICKS.get());
                simpleBlockItem(ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS.get());
                simpleBlockItem(ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get());
                wallItem(ModBlocks.ABYSSAL_BASALT_BRICK_WALL, ModBlocks.ABYSSAL_BASALT_BRICKS);

                simpleBlockItem(ModBlocks.BENTHIC_SPONGE.get());
                simpleBlockItem(ModBlocks.WET_BENTHIC_SPONGE.get());
                withExistingParent(ModBlocks.HYDROTHERMAL_CHIMNEY.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/hydrothermal_chimney_tip"));

                simpleBlockItem(ModBlocks.PETRIFIED_ELDER_CORAL_BLOCK.get());
                withExistingParent(ModBlocks.PETRIFIED_ELDER_CORAL.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/petrified_elder_coral"));
                withExistingParent(ModBlocks.PETRIFIED_ELDER_CORAL_FAN.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/petrified_elder_coral_fan"));

                simpleBlockItem(ModBlocks.ELDER_CORAL_BLOCK.get());
                withExistingParent(ModBlocks.ELDER_CORAL.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/elder_coral"));
                withExistingParent(ModBlocks.ELDER_CORAL_FAN.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/elder_coral_fan"));

                simpleBlockItem(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_BLOCK.get());
                withExistingParent(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/petrified_abyssal_coral_crown"));
                withExistingParent(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_FAN.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/petrified_abyssal_coral_crown_fan"));

                simpleBlockItem(ModBlocks.ABYSSAL_CORAL_CROWN_BLOCK.get());
                withExistingParent(ModBlocks.ABYSSAL_CORAL_CROWN.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/abyssal_coral_crown"));
                withExistingParent(ModBlocks.ABYSSAL_CORAL_CROWN_FAN.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("block/abyssal_coral_crown_fan"));
                simpleBlockItem(ModBlocks.ABYSS_CROWN_LEAVES.get());
                saplingItem(ModBlocks.ABYSS_CROWN_SAPLING);

                // Epoch Wood Set
                simpleBlockItem(ModBlocks.EPOCH_WOOD_LOG.get());
                simpleBlockItem(ModBlocks.STRIPPED_EPOCH_WOOD_LOG.get());
                simpleBlockItem(ModBlocks.EPOCH_WOOD.get());
                simpleBlockItem(ModBlocks.STRIPPED_EPOCH_WOOD.get());
                simpleBlockItem(ModBlocks.EPOCH_WOOD_PLANKS.get());
                simpleBlockItem(ModBlocks.EPOCH_STAIRS.get());
                simpleBlockItem(ModBlocks.EPOCH_SLAB.get());
                simpleBlockItem(ModBlocks.EPOCH_GATE.get());
                fenceItem(ModBlocks.EPOCH_FENCE, ModBlocks.EPOCH_WOOD_PLANKS);
                doorItem(ModBlocks.EPOCH_DOOR);
                trapdoorItem(ModBlocks.EPOCH_TRAPDOOR);
                buttonItem(ModBlocks.EPOCH_BUTTON, ModBlocks.EPOCH_WOOD_PLANKS);
                withExistingParent(ModBlocks.EPOCH_PRESSURE_PLATE.getId().getPath(), modLoc("block/epoch_pressure_plate"));
                basicItem(ModItems.EPOCH_SIGN.get());
                basicItem(ModItems.EPOCH_HANGING_SIGN.get());
                basicItem(ModItems.EPOCH_BOAT.get());
                basicItem(ModItems.EPOCH_CHEST_BOAT.get());
                simpleBlockItem(ModBlocks.EPOCH_CACTUS.get());
                saplingItem(ModBlocks.EPOCH_SAPLING);
                getBuilder(ModBlocks.MYRIAD_CACTUS.getId().getPath())
                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(mcLoc("block/block")))
                        .texture("top", modLoc("block/myriad_cactus_top"))
                        .texture("bottom", modLoc("block/myriad_cactus_bottom"))
                        .texture("side", modLoc("block/myriad_cactus_side"))
                        .texture("particle", modLoc("block/myriad_cactus_side"))
                        .element()
                            .from(1, 0, 1).to(15, 16, 15)
                            .face(net.minecraft.core.Direction.DOWN).texture("#bottom").cullface(net.minecraft.core.Direction.DOWN).end()
                            .face(net.minecraft.core.Direction.UP).texture("#top").end()
                            .face(net.minecraft.core.Direction.NORTH).texture("#side").end()
                            .face(net.minecraft.core.Direction.SOUTH).texture("#side").end()
                            .face(net.minecraft.core.Direction.WEST).texture("#side").end()
                            .face(net.minecraft.core.Direction.EAST).texture("#side").end()
                        .end();

                // Flat items (Generated)
                saplingItem(ModBlocks.SCARLET_SAPLING);
                withExistingParent(ModBlocks.UPGRADED_ELDER_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", modLoc("block/elder_sapling"));
                withExistingParent(ModBlocks.UPGRADED_SCARLET_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", modLoc("block/scarlet_sapling"));
                withExistingParent(ModBlocks.UPGRADED_OAK_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/oak_sapling"));
                withExistingParent(ModBlocks.UPGRADED_SPRUCE_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/spruce_sapling"));
                withExistingParent(ModBlocks.UPGRADED_BIRCH_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/birch_sapling"));
                withExistingParent(ModBlocks.UPGRADED_JUNGLE_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/jungle_sapling"));
                withExistingParent(ModBlocks.UPGRADED_ACACIA_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/acacia_sapling"));
                withExistingParent(ModBlocks.UPGRADED_DARK_OAK_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/dark_oak_sapling"));
                withExistingParent(ModBlocks.UPGRADED_CHERRY_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/cherry_sapling"));
                withExistingParent(ModBlocks.UPGRADED_AZALEA.getId().getPath(), modLoc("block/upgraded_azalea"));
                withExistingParent(ModBlocks.UPGRADED_FLOWERING_AZALEA.getId().getPath(), modLoc("block/upgraded_flowering_azalea"));
                withExistingParent(ModBlocks.UPGRADED_MANGROVE_PROPAGULE.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/mangrove_propagule"));
                withExistingParent(ModBlocks.UPGRADED_RED_MUSHROOM.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/red_mushroom"));
                withExistingParent(ModBlocks.UPGRADED_BROWN_MUSHROOM.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/brown_mushroom"));
                withExistingParent(ModBlocks.UPGRADED_CRIMSON_FUNGUS.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/crimson_fungus"));
                withExistingParent(ModBlocks.UPGRADED_WARPED_FUNGUS.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", mcLoc("block/warped_fungus"));
                withExistingParent(ModBlocks.UPGRADED_ABYSS_CROWN_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", modLoc("block/abyss_crown_sapling"));
                withExistingParent(ModBlocks.UPGRADED_EPOCH_SAPLING.getId().getPath(), ResourceLocation.parse("item/generated")).texture("layer0", modLoc("block/epoch_sapling"));
                saplingItem(ModBlocks.SCARLET_TOOTH_LEAVES);
                saplingItem(ModBlocks.SCARLET_PASSION_FLOWER);
                simpleBlockItem(ModBlocks.SCARLET_LILY.get());

                saplingItem(ModBlocks.HANGING_ELDER_MOSS);
                withExistingParent(ModBlocks.ELDER_ROPE.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/elder_rope"));

                withExistingParent(ModBlocks.POINTED_SCARLET_DRIPSTONE.getId().getPath(),
                                ResourceLocation.withDefaultNamespace("item/generated"))
                                .texture("layer0", ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/pointed_scarlet_stone_up_tip"));
                saplingItem(ModBlocks.SCARLET_VINE);
                saplingItem(ModBlocks.DRAGONFRUIT_PLANT);

                // -------------Foods-------------

                basicItem(ModItems.ELDERBERRY.get());
                basicItem(ModItems.IRON_ROOTS.get());
                basicItem(ModItems.EONIC_DRAGON_FRUIT.get());
                basicItem(ModItems.DRAGON_FRUIT.get());
                basicItem(ModItems.THE_FIRST_APPLE.get());
                basicItem(ModItems.BLOOD_LOTUS.get());
                basicItem(ModItems.MAGIC_MUSHROOM.get());
                basicItem(ModItems.FOUR_LEAF_CLOVER.get());
                basicItem(ModItems.MIRACLE_SEAWEED.get());
                basicItem(ModItems.CALCIUM_CURRANT.get());
                basicItem(ModItems.DEVIL_FRUIT.get());
                basicItem(ModItems.MANA_IGNITER.get());

                // -----------Artifacts-----------

                basicItem(ModItems.BOUND_OF_THE_CELESTIAL_SISTERS.get());
                basicItem(ModItems.CANDY_BAG.get());
                basicItem(ModItems.CRIT_GLOVE.get());
                basicItem(ModItems.DUELLANT_CORTEX.get());
                basicItem(ModItems.HEART_OF_THE_TANK.get());
                basicItem(ModItems.SCARLET_HEART.get());
                basicItem(ModItems.MINERS_LANTERN.get());
                basicItem(ModItems.MIRROR_OF_THE_VOID.get());
                basicItem(ModItems.PHOENIX_FEATHER.get());
                basicItem(ModItems.RELIC_OF_THE_PAST.get());
                basicItem(ModItems.SNOW_BOOTS.get());
                basicItem(ModItems.SOLIS_BROOCH.get());
                basicItem(ModItems.SPRING.get());
                basicItem(ModItems.STIGMA_OF_DARKNESS.get());
                basicItem(ModItems.STRANGE_ENDER_EYE.get());
                withExistingParent(ModItems.STRIDER_SCALE.getId().getPath(), mcLoc("item/generated")).texture("layer0", modLoc("item/strider_scale"));
                basicItem(ModItems.WITHER_ROSE.get());
                basicItem(ModItems.ESSENCE_OF_DARKNESS.get());
                withExistingParent(ModItems.THE_GODSEEKER.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/godseeker_inactive"))
                                .override()
                                .predicate(mcLoc("active"), 1.0F)
                                .model(withExistingParent(ModItems.THE_GODSEEKER.getId().getPath() + "_active", mcLoc("item/generated"))
                                                .texture("layer0", modLoc("item/godseeker_active")))
                                .end();

                // ------------Weapons------------

                shieldItem(ModItems.JADE_SHIELD);

                handheldItem(ModItems.PANDORAS_BLADE);
                scytheItem(ModItems.WOOD_SCYTHE);
                scytheItem(ModItems.STONE_SCYTHE);
                scytheItem(ModItems.IRON_SCYTHE);
                scytheItem(ModItems.GOLD_SCYTHE);
                scytheItem(ModItems.DIAMOND_SCYTHE);
                scytheItem(ModItems.NETHERITE_SCYTHE);
                scytheItem(ModItems.ANCIENT_SCYTHE);
                scytheItem(ModItems.BLACK_ICE_SCYTHE);
                scytheItem(ModItems.CRYSTAL_SCYTHE);
                scytheItem(ModItems.GILDED_NETHERITE_SCYTHE);
                scytheItem(ModItems.PRISMARINE_SCYTHE);
                scytheItem(ModItems.MOLTEN_SCYTHE);
                scytheItem(ModItems.THE_HARBINGER);
                bowItem(ModItems.ORAPHIM_BOW);
                bowItem(ModItems.ARCUS_LUCIS);
                handheldItem(ModItems.PIRATE_SABER);

                basicItem(ModItems.TNT_ARROW.get());
                basicItem(ModItems.EVENT_HORIZON_ARROW.get());
                basicItem(ModItems.DRAGON_IRON_ARROW.get());
                basicItem(ModItems.FROST_ARROW.get());
                basicItem(ModItems.COPPER_ARROW.get());
                basicItem(ModItems.SONIC_ARROW.get());
                basicItem(ModItems.AETHER_CHARGE.get());

                handheldItem(ModItems.ICE_SWORD);

                withExistingParent(ModItems.JADE_OATH.getId().getPath(), mcLoc("item/handheld"))
                                .texture("layer0", modLoc("item/jade_oath"))
                                .override()
                                .predicate(mcLoc("charged"), 1.0F)
                                .model(withExistingParent(ModItems.JADE_OATH.getId().getPath() + "_charged", mcLoc("item/handheld"))
                                                .texture("layer0", modLoc("item/jade_oath_charged")))
                                .end();

                handheldItem(ModItems.LAW_BREAKER);
                handheldItem(ModItems.STELLA_PERDITOR);
                handheldItem(ModItems.QILINS_WRATH);
                handheldItem(ModItems.SOLS_EMBRACE);
                handheldItem(ModItems.SEPSIS_PICKAXE);
                crossbowItem(ModItems.ARBITER_CROSSBOW);

                handheldItem(ModItems.STAFF_OF_WISE);
                handheldItem(ModItems.STAFF_OF_EARTH);
                handheldItem(ModItems.STAFF_OF_FOREST);
                handheldItem(ModItems.STAFF_OF_COSMOS);
                handheldItem(ModItems.STAFF_OF_HELL);
                handheldItem(ModItems.STAFF_OF_VOID);
                handheldItem(ModItems.STAFF_OF_ETERNAL_ICE);
                handheldItem(ModItems.STAFF_OF_SEPSIS);
                handheldItem(ModItems.DODOCO);
                handheldItem(ModItems.ONE_THOUSAND_SCREAMS);
                handheldItem(ModItems.BOOK_OF_AMATEUR);
                handheldItem(ModItems.BOOK_OF_APPRENTICE);
                handheldItem(ModItems.BOOK_OF_JOURNEYMAN);
                handheldItem(ModItems.BOOK_OF_WISE);
                handheldItem(ModItems.STAFF_OF_ALMIGHTY);
                withExistingParent(ModItems.BOSS_ATTACK_DEBUG_WAND.getId().getPath(), mcLoc("item/handheld"))
                                .texture("layer0", mcLoc("item/stick"));
                withExistingParent(ModItems.MAGIC_DEBUG_STICK.getId().getPath(), mcLoc("item/handheld"))
                                .texture("layer0", mcLoc("item/stick"));
                withExistingParent(ModItems.NATURAL_DISASTER_DEBUG_ITEM.getId().getPath(), mcLoc("item/handheld"))
                                .texture("layer0", mcLoc("item/blaze_rod"));
                withExistingParent(ModItems.VISUAL_DEBUG_ITEM.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", mcLoc("item/ender_eye"));
                handheldItem(ModItems.ZOMBIE_ENCYCLOPEDIA);
                handheldItem(ModItems.EYE_OF_DESOLATION_MANUAL);
                handheldItem(ModItems.SKELETON_ENCYCLOPEDIA);
                handheldItem(ModItems.IRON_GOLEM_MANUAL);
                handheldItem(ModItems.BLAZING_PYROMANIAC_GUIDE);
                handheldItem(ModItems.MAGMA_COOKING_BOOK);
                handheldItem(ModItems.SLIMY_COOKING_BOOK);
                handheldItem(ModItems.IVY_BOTANIC_GUIDE);
                withExistingParent(ModItems.AOE_TEST_ITEM.getId().getPath(), mcLoc("item/handheld"))
                                .texture("layer0", mcLoc("item/stick"));

                // ------------Armor---------------

                basicItem(ModItems.CRYSTAL_HELMET.get());
                basicItem(ModItems.CRYSTAL_CHESTPLATE.get());
                basicItem(ModItems.CRYSTAL_LEGGINGS.get());
                basicItem(ModItems.CRYSTAL_BOOTS.get());

                basicItem(ModItems.ANCIENT_HELMET.get());
                basicItem(ModItems.ANCIENT_CHESTPLATE.get());
                basicItem(ModItems.ANCIENT_LEGGINGS.get());
                basicItem(ModItems.ANCIENT_BOOTS.get());

                basicItem(ModItems.GILDED_NETHERRITE_HELMET.get());
                basicItem(ModItems.GILDED_NETHERRITE_CHESTPLATE.get());
                basicItem(ModItems.GILDED_NETHERRITE_LEGGINGS.get());
                basicItem(ModItems.GILDED_NETHERRITE_BOOTS.get());

                basicItem(ModItems.BLUE_ICE_HELMET.get());
                basicItem(ModItems.BLUE_ICE_CHESTPLATE.get());
                basicItem(ModItems.BLUE_ICE_LEGGINGS.get());
                basicItem(ModItems.BLUE_ICE_BOOTS.get());

                basicItem(ModItems.MOLTEN_HELMET.get());
                basicItem(ModItems.MOLTEN_CHESTPLATE.get());
                basicItem(ModItems.MOLTEN_LEGGINGS.get());
                basicItem(ModItems.MOLTEN_BOOTS.get());

                basicItem(ModItems.PRISMARINE_HELMET.get());
                basicItem(ModItems.PRISMARINE_CHESTPLATE.get());
                basicItem(ModItems.PRISMARINE_LEGGINGS.get());
                basicItem(ModItems.PRISMARINE_BOOTS.get());

                basicItem(ModItems.SEPSIS_HELMET.get());
                basicItem(ModItems.SEPSIS_CHESTPLATE.get());
                basicItem(ModItems.SEPSIS_LEGGINGS.get());
                basicItem(ModItems.SEPSIS_BOOTS.get());

                basicItem(ModItems.DRAGON_IRON_HELMET.get());
                basicItem(ModItems.DRAGON_IRON_CHESTPLATE.get());
                basicItem(ModItems.DRAGON_IRON_LEGGINGS.get());
                basicItem(ModItems.DRAGON_IRON_BOOTS.get());

                basicItem(ModFluids.BLOOD_WATER_BUCKET.get());
                basicItem(ModFluids.SCARLET_PUS_BUCKET.get());
                basicItem(ModItems.SOL_QUICKSAND_BUCKET.get());

                // -------------Arkana-------------

                basicItem(ModItems.THE_FOOL.get());
                basicItem(ModItems.THE_MAGICIAN.get());
                basicItem(ModItems.THE_HIGH_PRIESTESS.get());
                basicItem(ModItems.THE_EMPRESS.get());
                basicItem(ModItems.THE_EMPEROR.get());
                basicItem(ModItems.THE_HIEROPHANT.get());
                basicItem(ModItems.THE_LOVERS.get());
                basicItem(ModItems.THE_CHARIOT.get());
                basicItem(ModItems.STRENGTH.get());
                basicItem(ModItems.THE_HERMIT.get());
                basicItem(ModItems.WHEEL_OF_FORTUNE.get());
                basicItem(ModItems.JUSTICE.get());
                basicItem(ModItems.THE_HANGED_MAN.get());
                basicItem(ModItems.DEATH.get());
                basicItem(ModItems.TEMPERANCE.get());
                basicItem(ModItems.THE_DEVIL.get());
                basicItem(ModItems.THE_TOWER.get());
                basicItem(ModItems.THE_STAR.get());
                basicItem(ModItems.THE_MOON.get());
                basicItem(ModItems.THE_SUN.get());
                basicItem(ModItems.JUDGEMENT.get());
                basicItem(ModItems.THE_WORLD.get());
                basicItem(ModItems.WISH_UPON_A_STAR.get());

                withExistingParent(ModItems.FIRE_ZOMBIE_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.SPORE_ZOMBIE_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.EYE_OF_DESOLATION_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.BLIZZA_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.SPLINTER_SPIDER_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.SPORE_BLOSSOM_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.VENOMOUS_PLANT_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.MERMAID_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.SILENT_NEREID_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.SILENT_CLAM_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                basicItem(ModItems.PEARL.get());
                withExistingParent(ModItems.LAMIA_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.MERMAID_SCALE.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/mermaid_scale"));
                withExistingParent(ModItems.LAMIA_SCALE.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/lamia_scale"));
                withExistingParent(ModItems.ELVEN_JEWLERY.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/elven_jewlery"));
                withExistingParent(ModItems.SILENT_NEREID_SCALE.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/silent_nereid_scale"));
                withExistingParent(ModItems.KITSUNE_BELL.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/kitsune_bell_main"))
                        .texture("layer1", modLoc("item/kitsune_bell_primary"))
                        .texture("layer2", modLoc("item/kitsune_bell_secondary"));
                withExistingParent(ModItems.LIZARD_SCALE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/lizard_scale_primary"))
                        .texture("layer1", modLoc("item/lizard_scale_secondary"));
                withExistingParent(ModItems.FAIRY_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/fairy_wing_membrane_primary"))
                        .texture("layer1", modLoc("item/fairy_wing_membrane_secondary"));
                withExistingParent(ModItems.FELINE_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/cat_claw_primary"))
                        .texture("layer1", modLoc("item/cat_claw_secondary"));
                withExistingParent(ModItems.FUNGUS_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/fungus_essence_base"))
                        .texture("layer1", modLoc("item/fungus_essence_primary"))
                        .texture("layer2", modLoc("item/fungus_essence_secondary"));
                basicItem(ModItems.WARDEN_CRYSTAL.get());
                withExistingParent(ModItems.ARACHNE_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/arachnae_egg_base"))
                        .texture("layer1", modLoc("item/arachnae_egg_primary"));
                withExistingParent(ModItems.MAGICAL_CARROT.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/rabbit_essence_primary"))
                        .texture("layer1", modLoc("item/rabbit_essence_secondary"));
                withExistingParent(ModItems.DRYAD_BULB.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/dryad_essence_primary"))
                        .texture("layer1", modLoc("item/dryad_essence_secondary"));

                withExistingParent(ModItems.UPGRADED_ELVEN_JEWLERY.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/elven_jewlery"));
                withExistingParent(ModItems.UPGRADED_FELINE_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/cat_claw_primary"))
                        .texture("layer1", modLoc("item/cat_claw_secondary"));
                withExistingParent(ModItems.UPGRADED_MAGICAL_CARROT.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/rabbit_essence_primary"))
                        .texture("layer1", modLoc("item/rabbit_essence_secondary"));
                withExistingParent(ModItems.UPGRADED_LAMIA_SCALE.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/lamia_scale"));
                withExistingParent(ModItems.UPGRADED_ARACHNE_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/arachnae_egg_base"))
                        .texture("layer1", modLoc("item/arachnae_egg_primary"));
                withExistingParent(ModItems.UPGRADED_FAIRY_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/fairy_wing_membrane_primary"))
                        .texture("layer1", modLoc("item/fairy_wing_membrane_secondary"));
                withExistingParent(ModItems.UPGRADED_DRYAD_BULB.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/dryad_essence_primary"))
                        .texture("layer1", modLoc("item/dryad_essence_secondary"));
                withExistingParent(ModItems.UPGRADED_DWARF_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", mcLoc("item/raw_gold"));
                withExistingParent(ModItems.UPGRADED_WARDEN_CRYSTAL.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/warden_crystal"));
                withExistingParent(ModItems.UPGRADED_KITSUNE_BELL.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/kitsune_bell_main"))
                        .texture("layer1", modLoc("item/kitsune_bell_primary"))
                        .texture("layer2", modLoc("item/kitsune_bell_secondary"));
                withExistingParent(ModItems.UPGRADED_MERMAID_SCALE.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/mermaid_scale"));
                withExistingParent(ModItems.UPGRADED_SILENT_NEREID_SCALE.getId().getPath(), "item/generated")
                        .texture("layer0", modLoc("item/silent_nereid_scale"));
                withExistingParent(ModItems.UPGRADED_GOBLIN_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", mcLoc("item/emerald"));
                withExistingParent(ModItems.UPGRADED_ORC_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", mcLoc("item/flint"));
                withExistingParent(ModItems.UPGRADED_LIZARD_SCALE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/lizard_scale_primary"))
                        .texture("layer1", modLoc("item/lizard_scale_secondary"));
                withExistingParent(ModItems.UPGRADED_FUNGUS_ESSENCE.getId().getPath(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/fungus_essence_base"))
                        .texture("layer1", modLoc("item/fungus_essence_primary"))
                        .texture("layer2", modLoc("item/fungus_essence_secondary"));

                withExistingParent(ModItems.DEVIARTRAS_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.PATIENTIA_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.PANDEMONIUS_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.PANDEMONIA_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.LOADED_BLAZE_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.REX_ARANEA_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.FAIRY_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.DRYAD_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.NOXUS_KNIGHT_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.NOXUS_GENERAL_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.NOXUS_PALADIN_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.NOXUS_CULTIST_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.DUNGEON_KEEPER_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));
                withExistingParent(ModItems.ABSCESS_HEART_SPAWN_EGG.getId().getPath(), mcLoc("item/template_spawn_egg"));



                // ===== REVIVAL MECHANICS =====
                withExistingParent(ModItems.DOG_TAG.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", mcLoc("item/name_tag"));

                // ===== DUNGEON SYSTEM =====
                basicItem(ModItems.HOMEWARD.get());
                basicItem(ModItems.MANA_DESTABILIZER.get());

                // Maps the GeoItem Renderer explicitly to the model. We use builtin/entity to trigger it, and inject manual displays.
                applyGeoItemTransforms(ModBlocks.REPELLENT_FORCEFIELD_EMITTER.getId().getPath());
                applyGeoItemTransforms(ModBlocks.ATTRACTING_FORCEFIELD_EMITTER.getId().getPath());
                applyGeoItemTransforms(ModBlocks.PROTECTION_FORCEFIELD_EMITTER.getId().getPath());
                applyGeoItemTransforms(ModBlocks.ANTI_GRIEF_FORCEFIELD_EMITTER.getId().getPath());
                applyGeoItemTransforms(ModBlocks.MODIFIER_FORCEFIELD_EMITTER.getId().getPath());

                withExistingParent(ModBlocks.TELEPORTER_BLOCK.getId().getPath(), mcLoc("block/iron_block"));

                getBuilder(ModBlocks.REVIVAL_SHRINE.getId().getPath())
                                .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                .transforms()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.GUI)
                                                .rotation(30, 225, 0)
                                                .translation(0, 0, 0)
                                                .scale(0.625f, 0.625f, 0.625f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.GROUND)
                                                .rotation(0, 0, 0)
                                                .translation(0, 3, 0)
                                                .scale(0.25f, 0.25f, 0.25f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIXED)
                                                .rotation(0, 0, 0)
                                                .translation(0, 0, 0)
                                                .scale(0.5f, 0.5f, 0.5f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                                                .rotation(75, 45, 0)
                                                .translation(0, 2.5f, 0)
                                                .scale(0.375f, 0.375f, 0.375f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                                                .rotation(0, 45, 0)
                                                .translation(0, 0, 0)
                                                .scale(0.40f, 0.40f, 0.40f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                                                .rotation(0, 225, 0)
                                                .translation(0, 0, 0)
                                                .scale(0.40f, 0.40f, 0.40f)
                                                .end()
                                .end();

                getBuilder(ModItems.ELEMENTAL_CHOIR.getId().getPath())
                                .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:item/handheld"))
                                .texture("layer0", modLoc("item/elemental_choir_item"));
        }

        private void applyGeoItemTransforms(String path) {
                getBuilder(path)
                                .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                .transforms()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.GUI)
                                                .rotation(30, 225, 0)
                                                .translation(0, -4, 0) // Shifted down a few pixels so it doesn't clip
                                                .scale(0.625f, 0.625f, 0.625f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.GROUND)
                                                .rotation(0, 0, 0)
                                                .translation(0, 3, 0)
                                                .scale(0.25f, 0.25f, 0.25f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIXED)
                                                .rotation(0, 0, 0)
                                                .translation(0, 0, 0)
                                                .scale(0.5f, 0.5f, 0.5f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                                                .rotation(75, 45, 0)
                                                .translation(0, 2.5f, 0)
                                                .scale(0.375f, 0.375f, 0.375f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                                                .rotation(0, 45, 0)
                                                .translation(0, 0, 0)
                                                .scale(0.40f, 0.40f, 0.40f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                                                .rotation(0, 225, 0)
                                                .translation(0, 0, 0)
                                                .scale(0.40f, 0.40f, 0.40f)
                                                .end()
                                .end();
        }

        private void shieldItem(DeferredItem<?> item) {
                System.out.println("=== DUMPING AbstractHurtingProjectile ===");
                try {
                        for (java.lang.reflect.Method m : net.minecraft.world.entity.projectile.AbstractHurtingProjectile.class
                                        .getDeclaredMethods()) {
                                System.out.println("METHOD: " + m.getName() + " "
                                                + java.util.Arrays.toString(m.getParameterTypes()));
                        }
                        for (java.lang.reflect.Field f : net.minecraft.world.entity.projectile.AbstractHurtingProjectile.class
                                        .getDeclaredFields()) {
                                System.out.println("FIELD: " + f.getName() + " " + f.getType().getSimpleName());
                        }
                } catch (Exception e) {
                }

                String name = item.getId().getPath();
                getBuilder(name).parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                                "minecraft:item/shield"))
                                .texture("particle", modLoc("block/jade_block"))
                                .override()
                                .predicate(mcLoc("blocking"), 1)
                                .model(getBuilder(name + "_blocking")
                                                .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                                                                "minecraft:item/shield_blocking"))
                                                .texture("particle", modLoc("block/jade_block")))
                                .end();
        }

        private ItemModelBuilder handheldItem(DeferredItem<?> item) {
                return withExistingParent(item.getId().getPath(),
                                ResourceLocation.parse("item/handheld")).texture("layer0",
                                                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                                "item/" + item.getId().getPath()));
        }

        private ItemModelBuilder scytheItem(DeferredItem<?> item) {
                return withExistingParent(item.getId().getPath(), ResourceLocation.parse("item/handheld"))
                                .texture("layer0", ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "item/" + item.getId().getPath()))
                                .transforms()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                                                .rotation(0, -90, 55)
                                                .translation(0, 4.0f, 0.5f)
                                                .scale(1.7f, 1.7f, 1.7f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                                                .rotation(0, 90, -55)
                                                .translation(0, 4.0f, 0.5f)
                                                .scale(1.7f, 1.7f, 1.7f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                                                .rotation(0, -90, 25)
                                                .translation(1.13f, 3.2f, 1.13f)
                                                .scale(1.36f, 1.36f, 1.36f)
                                                .end()
                                        .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                                                .rotation(0, 90, -25)
                                                .translation(1.13f, 3.2f, 1.13f)
                                                .scale(1.36f, 1.36f, 1.36f)
                                                .end()
                                .end();
        }

        private void bowItem(DeferredItem<?> deferredItem) {
                String name = (deferredItem.getId().getPath());

                withExistingParent(name, mcLoc("item/bow"))
                                .texture("layer0", modLoc("item/" + name).toString())
                                .override()
                                .predicate(mcLoc("pulling"), 1.0F)
                                .model(withExistingParent(name + "_pulling_0", mcLoc("item/bow"))
                                                .texture("layer0", modLoc("item/" + name + "_pulling_0").toString()))
                                .end()
                                .override()
                                .predicate(mcLoc("pulling"), 1.0F).predicate(mcLoc("pull"), 0.65F)
                                .model(withExistingParent(name + "_pulling_1", mcLoc("item/bow"))
                                                .texture("layer0", modLoc("item/" + name + "_pulling_1").toString()))
                                .end()
                                .override()
                                .predicate(mcLoc("pulling"), 1.0F).predicate(mcLoc("pull"), 0.9F)
                                .model(withExistingParent(name + "_pulling_2", mcLoc("item/bow"))
                                                .texture("layer0", modLoc("item/" + name + "_pulling_2").toString()))
                                .end();
        }

        private void crossbowItem(DeferredItem<?> deferredItem) {
                String name = (deferredItem.getId().getPath());

                ResourceLocation base = modLoc("item/" + name + "_standby");
                ResourceLocation pulling0 = modLoc("item/" + name + "_pulling_0");
                ResourceLocation pulling1 = modLoc("item/" + name + "_pulling_1");
                ResourceLocation pulling2 = modLoc("item/" + name + "_pulling_2");
                ResourceLocation arrow = modLoc("item/" + name + "_arrow");
                ResourceLocation firework = modLoc("item/" + name + "_firework");

                withExistingParent(name, mcLoc("item/crossbow"))
                                .texture("layer0", base.toString())
                                .override().predicate(mcLoc("pulling"), 1.0F).model(
                                                withExistingParent(name + "_pulling_0", mcLoc("item/crossbow"))
                                                                .texture("layer0", pulling0.toString()))
                                .end()
                                .override().predicate(mcLoc("pulling"), 1.0F).predicate(mcLoc("pull"), 0.58F).model(
                                                withExistingParent(name + "_pulling_1", mcLoc("item/crossbow"))
                                                                .texture("layer0", pulling1.toString()))
                                .end()
                                .override().predicate(mcLoc("pulling"), 1.0F).predicate(mcLoc("pull"), 1.0F).model(
                                                withExistingParent(name + "_pulling_2", mcLoc("item/crossbow"))
                                                                .texture("layer0", pulling2.toString()))
                                .end()
                                .override().predicate(mcLoc("charged"), 1.0F).model(
                                                withExistingParent(name + "_arrow", mcLoc("item/crossbow"))
                                                                .texture("layer0", arrow.toString()))
                                .end()
                                .override().predicate(mcLoc("charged"), 1.0F).predicate(mcLoc("firework"), 1.0F).model(
                                                withExistingParent(name + "_firework", mcLoc("item/crossbow"))
                                                                .texture("layer0", firework.toString()))
                                .end();
        }

        public void buttonItem(DeferredBlock<?> block, DeferredBlock<Block> baseBlock) {
                this.withExistingParent(block.getId().getPath(), mcLoc("block/button_inventory"))
                                .texture("texture", ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/" + baseBlock.getId().getPath()));
        }

        public void fenceItem(DeferredBlock<?> block, DeferredBlock<Block> baseBlock) {
                this.withExistingParent(block.getId().getPath(), mcLoc("block/fence_inventory"))
                                .texture("texture", ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/" + baseBlock.getId().getPath()));
        }

        public void wallItem(DeferredBlock<?> block, DeferredBlock<Block> baseBlock) {
                this.withExistingParent(block.getId().getPath(), mcLoc("block/wall_inventory"))
                                .texture("wall", ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/" + baseBlock.getId().getPath()));
        }

        public void paneItem(DeferredBlock<Block> block, DeferredBlock<Block> baseBlock) {
                this.withExistingParent(block.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/" + baseBlock.getId().getPath()));
        }

        private ItemModelBuilder saplingItem(DeferredBlock<Block> item) {
                return withExistingParent(item.getId().getPath(),
                                ResourceLocation.parse("item/generated")).texture("layer0",
                                                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                                "block/" + item.getId().getPath()));
        }

        public void trapdoorItem(DeferredBlock<?> block) {
                this.withExistingParent(block.getId().getPath(), modLoc("block/" + block.getId().getPath() + "_bottom"));
        }

        public void doorItem(DeferredBlock<?> block) {
                this.withExistingParent(block.getId().getPath(), mcLoc("item/generated"))
                                .texture("layer0", modLoc("item/" + block.getId().getPath()));
        }
}
