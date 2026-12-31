package net.ganyusbathwater.oririmod.datagen;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.block.custom.CattailBlock;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;

public class ModBlockStateProvider extends BlockStateProvider {
        public ModBlockStateProvider(PackOutput output, ExistingFileHelper exFileHelper) {
                super(output, OririMod.MOD_ID, exFileHelper);
        }

        private String getRenderType(int renderType) {
                return switch (renderType) {
                        case 2 -> "minecraft:cutout";
                        case 3 -> "minecraft:cutout_mipped";
                        case 4 -> "minecraft:translucent";
                        case 5 -> "minecraft:tripwire";
                        default -> "minecraft:solid";
                };
        }

        @Override
        protected void registerStatesAndModels() {
                elderBushBlock();
                blockWithItem(ModBlocks.ELDER_LEAVES, 3);
                blockWithItem(ModBlocks.ELDER_LEAVES_FLOWERING, 3);

                blockWithItem(ModBlocks.MAGIC_BARRIER_BLOCK, 4);
                blockWithItem(ModBlocks.MAGIC_BARRIER_CORE_BLOCK, 4);
                blockWithItem(ModBlocks.STAR_SKY_BLOCK, 1);

                // Invisible technical Fog Source blocks (just like vanilla minecraft:light)
                simpleBlock(ModBlocks.FOG_SOURCE.get(),
                                models().getBuilder("fog_source")
                                                .texture("particle", modLoc("item/fog_source")));
                simpleBlock(ModBlocks.VOLUME_FOG_SOURCE.get(),
                                models().getBuilder("volume_fog_source")
                                                .texture("particle", modLoc("item/volume_fog_source")));
                simpleBlock(ModBlocks.DENSE_FOG_SOURCE.get(),
                                models().getBuilder("dense_fog_source")
                                                .texture("particle", modLoc("item/dense_fog_source")));

                simpleBlockWithItem(ModBlocks.SOUL_HARVESTER.get(), models().withExistingParent("soul_harvester", modLoc("block/cube_bottom_top_inner"))
                        .texture("side", modLoc("block/soul_harvester_side_inactive"))
                        .texture("bottom", modLoc("block/soul_harvester_bottom"))
                        .texture("top", modLoc("block/soul_harvester_top")).renderType("minecraft:cutout"));

                getVariantBuilder(ModBlocks.EMISSIVE_CLOCKER.get()).forAllStates(state -> {
                        boolean powered = state.getValue(net.ganyusbathwater.oririmod.block.custom.EmissiveClockerBlock.LIT);
                        String textureMain = powered ? "block/emissive_clocker_on" : "block/emissive_clocker_off";
                        String textureBack = powered ? "block/emissive_clocker_back_on" : "block/emissive_clocker_back_off";
                        net.neoforged.neoforge.client.model.generators.ConfiguredModel.Builder<?> builder = ConfiguredModel.builder().modelFile(
                                models().getBuilder(powered ? "emissive_clocker_on" : "emissive_clocker_off")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(modLoc("block/emissive_clocker_full_template")))
                                        .texture("top", modLoc(textureMain))
                                        .texture("back", modLoc(textureBack))
                                        .texture("front", modLoc(textureMain))
                                        .texture("side", modLoc(textureMain))
                                        .texture("bottom", modLoc(textureMain))
                        );

                        Direction dir = state.getValue(net.ganyusbathwater.oririmod.block.custom.EmissiveClockerBlock.FACING);
                        int rotX = dir == Direction.DOWN ? 90 : dir == Direction.UP ? 270 : 0;
                        int rotY = dir.getAxis().isVertical() ? 0 : ((int) dir.toYRot() + 180) % 360;
                        return builder.rotationX(rotX).rotationY(rotY).build();
                });
                simpleBlockItem(ModBlocks.EMISSIVE_CLOCKER.get(), new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(modLoc("block/emissive_clocker_off")));



                blockWithItem(ModBlocks.MANA_CRYSTAL_BLOCK, 1);
                clusterBlockWithItem(ModBlocks.MANA_CRYSTAL_CLUSTER, 2);

                blockWithItem(ModBlocks.FLUORITE_BLOCK, 4);
                fluoriteClusterState(ModBlocks.FLUORITE_CLUSTER);

                simpleBlockWithItem(ModBlocks.ELDER_STEM_BLOCK.get(),
                                models().cubeAll("elder_stem_block", modLoc("block/elder_log_block_side")));
                axisBlock(((RotatedPillarBlock) ModBlocks.CRACKED_ELDER_LOG_BLOCK.get()),
                                modLoc("block/cracked_elder_log_block_side"),
                                modLoc("block/stripped_elder_log_block_top_bottom"));
                simpleBlockItem(ModBlocks.CRACKED_ELDER_LOG_BLOCK.get(),
                                models().getExistingFile(modLoc("block/cracked_elder_log_block")));
                axisBlock(((RotatedPillarBlock) ModBlocks.STRIPPED_ELDER_LOG_BLOCK.get()),
                                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/stripped_elder_log_block_side"),
                                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/stripped_elder_log_block_top_bottom"));
                blockWithItem(ModBlocks.ELDER_PLANKS, 1);
                axisBlock(((RotatedPillarBlock) ModBlocks.ELDER_LOG_BLOCK.get()),
                                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "block/elder_log_block_side"),
                                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
                                                "block/elder_log_block_top_bottom"));
                simpleBlockWithItem(ModBlocks.STRIPPED_ELDER_STEM_BLOCK.get(),
                                models().cubeAll("stripped_elder_stem_block",
                                                modLoc("block/stripped_elder_log_block_side")));

                stairsBlock(ModBlocks.ELDER_STAIRS.get(), blockTexture(ModBlocks.ELDER_PLANKS.get()));
                slabBlock(ModBlocks.ELDER_SLAB.get(), blockTexture(ModBlocks.ELDER_PLANKS.get()),
                                blockTexture(ModBlocks.ELDER_PLANKS.get()));
                fenceBlock(ModBlocks.ELDER_FENCE.get(), blockTexture(ModBlocks.ELDER_PLANKS.get()));
                fenceGateBlock(ModBlocks.ELDER_GATE.get(), blockTexture(ModBlocks.ELDER_PLANKS.get()));

                doorBlockWithRenderType((DoorBlock) ModBlocks.ELDER_DOOR.get(), modLoc("block/elder_door_bottom"), modLoc("block/elder_door_top"), "cutout");
                trapdoorBlockWithRenderType((TrapDoorBlock) ModBlocks.ELDER_TRAPDOOR.get(), modLoc("block/elder_trapdoor"), true, "cutout");

                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.ELDER_BUTTON.get(), blockTexture(ModBlocks.ELDER_PLANKS.get()));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.ELDER_PRESSURE_PLATE.get(), blockTexture(ModBlocks.ELDER_PLANKS.get()));

                signBlock((net.minecraft.world.level.block.StandingSignBlock) ModBlocks.ELDER_SIGN.get(), (net.minecraft.world.level.block.WallSignBlock) ModBlocks.ELDER_WALL_SIGN.get(), blockTexture(ModBlocks.ELDER_PLANKS.get()));
                hangingSignBlock(ModBlocks.ELDER_HANGING_SIGN.get(), ModBlocks.ELDER_WALL_HANGING_SIGN.get(), modLoc("block/elder_log_block_side"));

                saplingBlock(ModBlocks.ELDER_SAPLING);
                saplingBlock(ModBlocks.STAR_HERB);
                saplingBlock(ModBlocks.SCARLET_PASSION_FLOWER);
                simpleBlock(ModBlocks.POTTED_SCARLET_PASSION_FLOWER.get(),
                                models().withExistingParent("potted_scarlet_passion_flower", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", modLoc("block/scarlet_passion_flower")).renderType("cutout"));

                // Scarlet Blocks
                blockWithItem(ModBlocks.SCARLET_LEAVES, 3); // Cutout Mipped

                // Logs and Wood
                axisBlock(((RotatedPillarBlock) ModBlocks.SCARLET_LOG.get()),
                                modLoc("block/scarlet_log"),
                                modLoc("block/scarlet_log_top"));
                axisBlock(((RotatedPillarBlock) ModBlocks.STRIPPED_SCARLET_LOG.get()),
                                modLoc("block/stripped_scarlet_log"),
                                modLoc("block/stripped_scarlet_log_top"));

                blockWithItem(ModBlocks.SCARLET_PLANKS, 1);
                stairsBlock(ModBlocks.SCARLET_STAIRS.get(), blockTexture(ModBlocks.SCARLET_PLANKS.get()));
                slabBlock(ModBlocks.SCARLET_SLAB.get(), blockTexture(ModBlocks.SCARLET_PLANKS.get()),
                                blockTexture(ModBlocks.SCARLET_PLANKS.get()));
                fenceBlock(ModBlocks.SCARLET_FENCE.get(), blockTexture(ModBlocks.SCARLET_PLANKS.get()));
                fenceGateBlock(ModBlocks.SCARLET_GATE.get(), blockTexture(ModBlocks.SCARLET_PLANKS.get()));

                doorBlockWithRenderType((DoorBlock) ModBlocks.SCARLET_DOOR.get(), modLoc("block/scarlet_door_bottom"), modLoc("block/scarlet_door_top"), "cutout");
                trapdoorBlockWithRenderType((TrapDoorBlock) ModBlocks.SCARLET_TRAPDOOR.get(), modLoc("block/scarlet_trapdoor"), true, "cutout");

                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.SCARLET_BUTTON.get(), blockTexture(ModBlocks.SCARLET_PLANKS.get()));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.SCARLET_PRESSURE_PLATE.get(), blockTexture(ModBlocks.SCARLET_PLANKS.get()));

                signBlock((net.minecraft.world.level.block.StandingSignBlock) ModBlocks.SCARLET_SIGN.get(), (net.minecraft.world.level.block.WallSignBlock) ModBlocks.SCARLET_WALL_SIGN.get(), blockTexture(ModBlocks.SCARLET_PLANKS.get()));
                hangingSignBlock(ModBlocks.SCARLET_HANGING_SIGN.get(), ModBlocks.SCARLET_WALL_HANGING_SIGN.get(), modLoc("block/scarlet_log"));

                // --- NEW SCARLET STONE VARIANTS DATAGEN ---
                blockWithItem(ModBlocks.SCARLET_COBBLESTONE, 1);
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.SCARLET_COBBLESTONE_STAIRS.get(), modLoc("block/scarlet_cobblestone"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.SCARLET_COBBLESTONE_SLAB.get(), modLoc("block/scarlet_cobblestone"), modLoc("block/scarlet_cobblestone"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.SCARLET_COBBLESTONE_WALL.get(), modLoc("block/scarlet_cobblestone"));

                blockWithItem(ModBlocks.MOSSY_SCARLET_COBBLESTONE, 1);
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.MOSSY_SCARLET_COBBLESTONE_STAIRS.get(), modLoc("block/mossy_scarlet_cobblestone"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.MOSSY_SCARLET_COBBLESTONE_SLAB.get(), modLoc("block/mossy_scarlet_cobblestone"), modLoc("block/mossy_scarlet_cobblestone"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.MOSSY_SCARLET_COBBLESTONE_WALL.get(), modLoc("block/mossy_scarlet_cobblestone"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.SCARLET_STONE_STAIRS.get(), modLoc("block/scarlet_stone"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.SCARLET_STONE_SLAB.get(), modLoc("block/scarlet_stone"), modLoc("block/scarlet_stone"));
                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.SCARLET_STONE_BUTTON.get(), modLoc("block/scarlet_stone"));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.SCARLET_STONE_PRESSURE_PLATE.get(), modLoc("block/scarlet_stone"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.SCARLET_STONE_BRICK_STAIRS.get(), modLoc("block/scarlet_stone_bricks"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.SCARLET_STONE_BRICK_SLAB.get(), modLoc("block/scarlet_stone_bricks"), modLoc("block/scarlet_stone_bricks"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.SCARLET_STONE_BRICK_WALL.get(), modLoc("block/scarlet_stone_bricks"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.MOSSY_SCARLET_STONE_BRICK_STAIRS.get(), modLoc("block/mossy_scarlet_stone_bricks"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.MOSSY_SCARLET_STONE_BRICK_SLAB.get(), modLoc("block/mossy_scarlet_stone_bricks"), modLoc("block/mossy_scarlet_stone_bricks"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.MOSSY_SCARLET_STONE_BRICK_WALL.get(), modLoc("block/mossy_scarlet_stone_bricks"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.COBBLED_SCARLET_DEEPSLATE_STAIRS.get(), modLoc("block/cobbled_scarlet_deepslate"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.COBBLED_SCARLET_DEEPSLATE_SLAB.get(), modLoc("block/cobbled_scarlet_deepslate"), modLoc("block/cobbled_scarlet_deepslate"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.COBBLED_SCARLET_DEEPSLATE_WALL.get(), modLoc("block/cobbled_scarlet_deepslate"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.POLISHED_SCARLET_DEEPSLATE_STAIRS.get(), modLoc("block/polished_scarlet_deepslate"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.POLISHED_SCARLET_DEEPSLATE_SLAB.get(), modLoc("block/polished_scarlet_deepslate"), modLoc("block/polished_scarlet_deepslate"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.POLISHED_SCARLET_DEEPSLATE_WALL.get(), modLoc("block/polished_scarlet_deepslate"));

                simpleBlock(ModBlocks.SMOOTH_SCARLET_STONE.get(), cubeAll(ModBlocks.SMOOTH_SCARLET_STONE.get()));
                slabBlock(ModBlocks.SMOOTH_SCARLET_STONE_SLAB.get(), modLoc("block/smooth_scarlet_stone"), modLoc("block/smooth_scarlet_stone"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.SCARLET_DEEPSLATE_STAIRS.get(),
                                modLoc("block/scarlet_deepslate"),
                                modLoc("block/scarlet_deepslate_top"),
                                modLoc("block/scarlet_deepslate_top"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.SCARLET_DEEPSLATE_SLAB.get(),
                                modLoc("block/scarlet_deepslate"),
                                modLoc("block/scarlet_deepslate"),
                                modLoc("block/scarlet_deepslate_top"),
                                modLoc("block/scarlet_deepslate_top"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.SCARLET_DEEPSLATE_WALL.get(), modLoc("block/scarlet_deepslate"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.SCARLET_DEEPSLATE_BRICK_STAIRS.get(), modLoc("block/scarlet_deepslate_bricks"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.SCARLET_DEEPSLATE_BRICK_SLAB.get(), modLoc("block/scarlet_deepslate_bricks"), modLoc("block/scarlet_deepslate_bricks"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.SCARLET_DEEPSLATE_BRICK_WALL.get(), modLoc("block/scarlet_deepslate_bricks"));

                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.SCARLET_DEEPSLATE_TILE_STAIRS.get(), modLoc("block/scarlet_deepslate_tiles"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.SCARLET_DEEPSLATE_TILE_SLAB.get(), modLoc("block/scarlet_deepslate_tiles"), modLoc("block/scarlet_deepslate_tiles"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.SCARLET_DEEPSLATE_TILE_WALL.get(), modLoc("block/scarlet_deepslate_tiles"));

                // Stems use log texture on all sides
                simpleBlockWithItem(ModBlocks.SCARLET_STEM.get(),
                                models().cubeAll("scarlet_stem", modLoc("block/scarlet_log")));
                simpleBlockWithItem(ModBlocks.STRIPPED_SCARLET_STEM.get(),
                                models().cubeAll("stripped_scarlet_stem", modLoc("block/stripped_scarlet_log")));

                simpleBlock(ModFluids.BLOOD_WATER_BLOCK.get(),
                                models().getBuilder("blood_water_block").texture("particle",
                                                modLoc("block/blood_water_still")));

                simpleBlock(ModFluids.SCARLET_PUS_BLOCK.get(),
                                models().getBuilder("scarlet_pus_block").texture("particle",
                                                modLoc("block/scarlet_pus_still")));

                // Saplings
                simpleBlockWithItem(ModBlocks.SCARLET_SAPLING.get(),
                                models().cross("scarlet_sapling", modLoc("block/scarlet_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_SCARLET_SAPLING.get(),
                                models().cross("upgraded_scarlet_sapling", modLoc("block/scarlet_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_ELDER_SAPLING.get(),
                                models().cross("upgraded_elder_sapling", modLoc("block/elder_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_OAK_SAPLING.get(),
                                models().cross("upgraded_oak_sapling", mcLoc("block/oak_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_SPRUCE_SAPLING.get(),
                                models().cross("upgraded_spruce_sapling", mcLoc("block/spruce_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_BIRCH_SAPLING.get(),
                                models().cross("upgraded_birch_sapling", mcLoc("block/birch_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_JUNGLE_SAPLING.get(),
                                models().cross("upgraded_jungle_sapling", mcLoc("block/jungle_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_ACACIA_SAPLING.get(),
                                models().cross("upgraded_acacia_sapling", mcLoc("block/acacia_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_DARK_OAK_SAPLING.get(),
                                models().cross("upgraded_dark_oak_sapling", mcLoc("block/dark_oak_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_CHERRY_SAPLING.get(),
                                models().cross("upgraded_cherry_sapling", mcLoc("block/cherry_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_AZALEA.get(), models().withExistingParent("upgraded_azalea", mcLoc("block/azalea")).renderType("cutout"));
                simpleBlockWithItem(ModBlocks.UPGRADED_FLOWERING_AZALEA.get(), models().withExistingParent("upgraded_flowering_azalea", mcLoc("block/flowering_azalea")).renderType("cutout"));
                simpleBlockWithItem(ModBlocks.UPGRADED_MANGROVE_PROPAGULE.get(),
                                models().cross("upgraded_mangrove_propagule", mcLoc("block/mangrove_propagule"))
                                                .renderType("cutout"));
                simpleBlockWithItem(ModBlocks.UPGRADED_RED_MUSHROOM.get(),
                                models().cross("upgraded_red_mushroom", mcLoc("block/red_mushroom"))
                                                .renderType("cutout"));
                simpleBlockWithItem(ModBlocks.UPGRADED_BROWN_MUSHROOM.get(),
                                models().cross("upgraded_brown_mushroom", mcLoc("block/brown_mushroom"))
                                                .renderType("cutout"));
                simpleBlockWithItem(ModBlocks.UPGRADED_CRIMSON_FUNGUS.get(),
                                models().cross("upgraded_crimson_fungus", mcLoc("block/crimson_fungus"))
                                                .renderType("cutout"));
                simpleBlockWithItem(ModBlocks.UPGRADED_WARPED_FUNGUS.get(),
                                models().cross("upgraded_warped_fungus", mcLoc("block/warped_fungus"))
                                                .renderType("cutout"));

                // Tooth Leaves - cross model
                simpleBlockWithItem(ModBlocks.SCARLET_TOOTH_LEAVES.get(),
                                models().cross("scarlet_tooth_leaves", modLoc("block/scarlet_tooth_leaves"))
                                                .renderType("cutout"));

                // Lily - flat model facing up
                simpleBlockWithItem(ModBlocks.SCARLET_LILY.get(),
                                models().getExistingFile(modLoc("block/scarlet_lily")));

                // Elderwoods Overgrowth

                simpleBlock(ModBlocks.HANGING_ELDER_MOSS.get(),
                                models().cross("hanging_elder_moss", modLoc("block/hanging_elder_moss"))
                                                .renderType("cutout"));

                simpleBlock(ModBlocks.HANGING_ELDER_MOSS_PLANT.get(),
                                models().cross("hanging_elder_moss_plant", modLoc("block/hanging_elder_moss_plant"))
                                                .renderType("cutout"));

                simpleBlock(ModBlocks.ELDER_ROPE.get(),
                                models().cross("elder_rope", modLoc("block/elder_rope"))
                                                .renderType("cutout"));

                // ===== FORCEFIELD EMITTERS =====
                directionalBlock(ModBlocks.REPELLENT_FORCEFIELD_EMITTER.get(),
                                models().getBuilder("repellent_forcefield_emitter")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", modLoc("block/forcefield_emitter")));
                directionalBlock(ModBlocks.ATTRACTING_FORCEFIELD_EMITTER.get(),
                                models().getBuilder("attracting_forcefield_emitter")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", modLoc("block/forcefield_emitter")));
                directionalBlock(ModBlocks.PROTECTION_FORCEFIELD_EMITTER.get(),
                                models().getBuilder("protection_forcefield_emitter")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", modLoc("block/forcefield_emitter")));
                directionalBlock(ModBlocks.ANTI_GRIEF_FORCEFIELD_EMITTER.get(),
                                models().getBuilder("anti_grief_forcefield_emitter")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", modLoc("block/forcefield_emitter")));
                directionalBlock(ModBlocks.MODIFIER_FORCEFIELD_EMITTER.get(),
                                models().getBuilder("modifier_forcefield_emitter")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", modLoc("block/forcefield_emitter")));

                // ===== TELEPORTER =====
                simpleBlock(ModBlocks.TELEPORTER_BLOCK.get(),
                                models().getBuilder("teleporter")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", mcLoc("block/iron_block")));

                // ===== JADE BLOCKS =====
                blockWithItem(ModBlocks.JADE_BLOCK, 1);
                blockWithItem(ModBlocks.JADE_ORE, 1);
                blockWithItem(ModBlocks.DEEPSLATE_JADE_ORE, 1);
                blockWithItem(ModBlocks.DRAGON_IRON_ORE, 1);
                blockWithItem(ModBlocks.DEEPSLATE_DRAGON_IRON_ORE, 1);
                stairsBlock(ModBlocks.JADE_STAIRS.get(), blockTexture(ModBlocks.JADE_BLOCK.get()));
                slabBlock(ModBlocks.JADE_SLAB.get(), blockTexture(ModBlocks.JADE_BLOCK.get()),
                                blockTexture(ModBlocks.JADE_BLOCK.get()));
                wallBlock(ModBlocks.JADE_WALL.get(), blockTexture(ModBlocks.JADE_BLOCK.get()));

                // ===== SCARLET DRIPSTONE =====
                // Scarlet Dripstone Block — simple cube using scarlet_stone texture
                simpleBlockWithItem(ModBlocks.SCARLET_DRIPSTONE_BLOCK.get(),
                                models().cubeAll("scarlet_dripstone_block", modLoc("block/scarlet_dripstone_block")));

                // Pointed Scarlet Dripstone — direction × thickness variants
                pointedDripstoneBlock();

                // ===== ELDER PINE =====
                axisBlock(((RotatedPillarBlock) ModBlocks.ELDER_PINE_LOG.get()),
                                modLoc("block/elder_pine_log"),
                                modLoc("block/elder_pine_log_top"));
                axisBlock(((RotatedPillarBlock) ModBlocks.STRIPPED_ELDER_PINE_LOG.get()),
                                modLoc("block/stripped_elder_pine_log"),
                                modLoc("block/stripped_elder_pine_log_top"));
                axisBlock(((RotatedPillarBlock) ModBlocks.ELDER_PINE_WOOD.get()),
                                modLoc("block/elder_pine_log"),
                                modLoc("block/elder_pine_log"));
                axisBlock(((RotatedPillarBlock) ModBlocks.STRIPPED_ELDER_PINE_WOOD.get()),
                                modLoc("block/stripped_elder_pine_log"),
                                modLoc("block/stripped_elder_pine_log"));

                blockWithItem(ModBlocks.ELDER_PINE_PLANKS, 1);
                stairsBlock(ModBlocks.ELDER_PINE_STAIRS.get(), blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()));
                slabBlock(ModBlocks.ELDER_PINE_SLAB.get(), blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()),
                                blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()));
                fenceBlock(ModBlocks.ELDER_PINE_FENCE.get(), blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()));
                fenceGateBlock(ModBlocks.ELDER_PINE_GATE.get(), blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()));

                doorBlockWithRenderType((DoorBlock) ModBlocks.ELDER_PINE_DOOR.get(), modLoc("block/elder_pine_door_bottom"), modLoc("block/elder_pine_door_top"), "cutout");
                trapdoorBlockWithRenderType((TrapDoorBlock) ModBlocks.ELDER_PINE_TRAPDOOR.get(), modLoc("block/elder_pine_trapdoor"), true, "cutout");

                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.ELDER_PINE_BUTTON.get(), blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.ELDER_PINE_PRESSURE_PLATE.get(), blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()));

                signBlock((net.minecraft.world.level.block.StandingSignBlock) ModBlocks.ELDER_PINE_SIGN.get(), (net.minecraft.world.level.block.WallSignBlock) ModBlocks.ELDER_PINE_WALL_SIGN.get(), blockTexture(ModBlocks.ELDER_PINE_PLANKS.get()));
                hangingSignBlock(ModBlocks.ELDER_PINE_HANGING_SIGN.get(), ModBlocks.ELDER_PINE_WALL_HANGING_SIGN.get(), modLoc("block/elder_pine_log"));

                blockWithItem(ModBlocks.ELDER_PINE_LEAVES, 3);
                saplingBlock(ModBlocks.ELDER_PINE_SAPLING);
                simpleBlockWithItem(ModBlocks.UPGRADED_ELDER_PINE_SAPLING.get(), models().cross("upgraded_elder_pine_sapling", modLoc("block/elder_pine_sapling")).renderType("cutout"));

                // ===== VILE PLAINS & VILE CAVES =====
                blockWithItem(ModBlocks.VILE_VINE_BLOCK, 1);
                blockWithItem(ModBlocks.STRIPPED_VILE_VINE, 1);
                blockWithItem(ModBlocks.VILE_PLANKS, 1);
                stairsBlock(ModBlocks.VILE_STAIRS.get(), blockTexture(ModBlocks.VILE_PLANKS.get()));
                slabBlock(ModBlocks.VILE_SLAB.get(), blockTexture(ModBlocks.VILE_PLANKS.get()),
                                blockTexture(ModBlocks.VILE_PLANKS.get()));
                fenceBlock(ModBlocks.VILE_FENCE.get(), blockTexture(ModBlocks.VILE_PLANKS.get()));
                fenceGateBlock(ModBlocks.VILE_GATE.get(), blockTexture(ModBlocks.VILE_PLANKS.get()));

                doorBlockWithRenderType((DoorBlock) ModBlocks.VILE_DOOR.get(), modLoc("block/vile_door_bottom"), modLoc("block/vile_door_top"), "cutout");
                trapdoorBlockWithRenderType((TrapDoorBlock) ModBlocks.VILE_TRAPDOOR.get(), modLoc("block/vile_trapdoor"), true, "cutout");

                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.VILE_BUTTON.get(), blockTexture(ModBlocks.VILE_PLANKS.get()));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.VILE_PRESSURE_PLATE.get(), blockTexture(ModBlocks.VILE_PLANKS.get()));

                signBlock((net.minecraft.world.level.block.StandingSignBlock) ModBlocks.VILE_SIGN.get(), (net.minecraft.world.level.block.WallSignBlock) ModBlocks.VILE_WALL_SIGN.get(), blockTexture(ModBlocks.VILE_PLANKS.get()));
                hangingSignBlock(ModBlocks.VILE_HANGING_SIGN.get(), ModBlocks.VILE_WALL_HANGING_SIGN.get(), modLoc("block/vile_vine_block"));

                blockWithItem(ModBlocks.VILE_LEAVES, 3);
                saplingBlock(ModBlocks.VILE_SAPLING);
                simpleBlockWithItem(ModBlocks.UPGRADED_VILE_SAPLING.get(),
                                models().cross("upgraded_vile_sapling", modLoc("block/vile_sapling")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_VILE_SAPLING.get(),
                                models().withExistingParent("potted_vile_sapling", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", modLoc("block/vile_sapling")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_UPGRADED_VILE_SAPLING.get(),
                                models().withExistingParent("potted_upgraded_vile_sapling", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", modLoc("block/vile_sapling")).renderType("cutout"));

                // ===== ELDER VALLEYS =====
                cattailBlock();

                // ===== GOLDEN SAVANNA =====
                blockWithItem(ModBlocks.CALICHE, 1);
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.CALICHE_STAIRS.get(), modLoc("block/caliche"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.CALICHE_SLAB.get(), modLoc("block/caliche"), modLoc("block/caliche"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.CALICHE_WALL.get(), modLoc("block/caliche"));

                blockWithItem(ModBlocks.POLISHED_CALICHE, 1);
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.POLISHED_CALICHE_STAIRS.get(), modLoc("block/polished_caliche"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.POLISHED_CALICHE_SLAB.get(), modLoc("block/polished_caliche"), modLoc("block/polished_caliche"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.POLISHED_CALICHE_WALL.get(), modLoc("block/polished_caliche"));

                blockWithItem(ModBlocks.CALICHE_BRICKS, 1);
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.CALICHE_BRICK_STAIRS.get(), modLoc("block/caliche_bricks"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.CALICHE_BRICK_SLAB.get(), modLoc("block/caliche_bricks"), modLoc("block/caliche_bricks"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.CALICHE_BRICK_WALL.get(), modLoc("block/caliche_bricks"));
                blockWithItem(ModBlocks.CHISELED_CALICHE, 1);

                // ===== THE SILENT DEPTHS =====
                blockWithItem(ModBlocks.ABYSS_SAND, 1);
                simpleBlockWithItem(ModBlocks.ABYSSAL_BASALT.get(), models().cubeBottomTop("abyssal_basalt", modLoc("block/abyssal_basalt_side"), modLoc("block/abyssal_basalt_top"), modLoc("block/abyssal_basalt_top")));
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.ABYSSAL_BASALT_STAIRS.get(), modLoc("block/abyssal_basalt_side"), modLoc("block/abyssal_basalt_top"), modLoc("block/abyssal_basalt_top"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.ABYSSAL_BASALT_SLAB.get(), modLoc("block/abyssal_basalt"), modLoc("block/abyssal_basalt_side"), modLoc("block/abyssal_basalt_top"), modLoc("block/abyssal_basalt_top"));

                simpleBlockWithItem(ModBlocks.POLISHED_ABYSSAL_BASALT.get(), models().cubeBottomTop("polished_abyssal_basalt", modLoc("block/polished_abyssal_basalt_side"), modLoc("block/polished_abyssal_basalt_top"), modLoc("block/polished_abyssal_basalt_top")));
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.POLISHED_ABYSSAL_BASALT_STAIRS.get(), modLoc("block/polished_abyssal_basalt_side"), modLoc("block/polished_abyssal_basalt_top"), modLoc("block/polished_abyssal_basalt_top"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB.get(), modLoc("block/polished_abyssal_basalt"), modLoc("block/polished_abyssal_basalt_side"), modLoc("block/polished_abyssal_basalt_top"), modLoc("block/polished_abyssal_basalt_top"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.POLISHED_ABYSSAL_BASALT_WALL.get(), modLoc("block/polished_abyssal_basalt_side"));

                abyssalBasaltBricksWithEmissive();
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS.get(), modLoc("block/abyssal_basalt_bricks"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get(), modLoc("block/abyssal_basalt_bricks"), modLoc("block/abyssal_basalt_bricks"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.ABYSSAL_BASALT_BRICK_WALL.get(), modLoc("block/abyssal_basalt_bricks"));

                blockWithItem(ModBlocks.BENTHIC_SPONGE, 1);
                blockWithItem(ModBlocks.WET_BENTHIC_SPONGE, 1);
                hydrothermalChimneyBlock();

                // Petrified Corals
                blockWithItem(ModBlocks.PETRIFIED_ELDER_CORAL_BLOCK, 1);
                simpleBlockWithItem(ModBlocks.PETRIFIED_ELDER_CORAL.get(), models().cross("petrified_elder_coral", modLoc("block/petrified_elder_coral")).renderType("cutout"));
                simpleBlockWithItem(ModBlocks.PETRIFIED_ELDER_CORAL_FAN.get(), models().withExistingParent("petrified_elder_coral_fan", mcLoc("block/coral_fan")).texture("fan", modLoc("block/petrified_elder_coral_fan")).renderType("cutout"));
                horizontalBlock(ModBlocks.PETRIFIED_ELDER_CORAL_WALL_FAN.get(), models().withExistingParent("petrified_elder_coral_wall_fan", mcLoc("block/coral_wall_fan")).texture("fan", modLoc("block/petrified_elder_coral_fan")).renderType("cutout"));

                blockWithItem(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_BLOCK, 1);
                simpleBlockWithItem(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN.get(), models().cross("petrified_abyssal_coral_crown", modLoc("block/petrified_abyssal_coral_crown")).renderType("cutout"));
                simpleBlockWithItem(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_FAN.get(), models().withExistingParent("petrified_abyssal_coral_crown_fan", mcLoc("block/coral_fan")).texture("fan", modLoc("block/petrified_abyssal_coral_crown_fan")).renderType("cutout"));
                horizontalBlock(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_WALL_FAN.get(), models().withExistingParent("petrified_abyssal_coral_crown_wall_fan", mcLoc("block/coral_wall_fan")).texture("fan", modLoc("block/petrified_abyssal_coral_crown_fan")).renderType("cutout"));

                // Living Corals with Emissive Layer
                blockWithItem(ModBlocks.ELDER_CORAL_BLOCK, 1);
                livingCoralCross(ModBlocks.ELDER_CORAL, "elder_coral", "elder_coral", "elder_coral_emissive");
                simpleBlockWithItem(ModBlocks.ELDER_CORAL_FAN.get(), models().withExistingParent("elder_coral_fan", mcLoc("block/coral_fan")).texture("fan", modLoc("block/elder_coral_fan")).renderType("cutout"));
                horizontalBlock(ModBlocks.ELDER_CORAL_WALL_FAN.get(), models().withExistingParent("elder_coral_wall_fan", mcLoc("block/coral_wall_fan")).texture("fan", modLoc("block/elder_coral_fan")).renderType("cutout"));

                blockWithItem(ModBlocks.ABYSSAL_CORAL_CROWN_BLOCK, 1);
                livingCoralCross(ModBlocks.ABYSSAL_CORAL_CROWN, "abyssal_coral_crown", "abyssal_coral_crown", "abyssal_coral_crown_emissive");
                simpleBlockWithItem(ModBlocks.ABYSSAL_CORAL_CROWN_FAN.get(), models().withExistingParent("abyssal_coral_crown_fan", mcLoc("block/coral_fan")).texture("fan", modLoc("block/abyssal_coral_crown_fan")).renderType("cutout"));
                horizontalBlock(ModBlocks.ABYSSAL_CORAL_CROWN_WALL_FAN.get(), models().withExistingParent("abyssal_coral_crown_wall_fan", mcLoc("block/coral_wall_fan")).texture("fan", modLoc("block/abyssal_coral_crown_fan")).renderType("cutout"));

                // ===== SOL SAND BLOCKS =====
                blockWithItem(ModBlocks.SOL_SAND, 1);
                
                simpleBlock(ModBlocks.SOL_QUICKSAND.get(),
                                models().cubeAll("sol_quicksand", modLoc("block/sol_quicksand")));

                simpleBlockWithItem(ModBlocks.SOL_SANDSTONE.get(),
                                models().cubeBottomTop("sol_sandstone", modLoc("block/sol_sandstone"),
                                                modLoc("block/sol_sandstone_bottom"),
                                                modLoc("block/sol_sandstone_top")));

                simpleBlockWithItem(ModBlocks.CUT_SOL_SANDSTONE.get(),
                                models().cubeBottomTop("cut_sol_sandstone", modLoc("block/cut_sol_sandstone"),
                                                modLoc("block/sol_sandstone_top"), modLoc("block/sol_sandstone_top")));

                simpleBlockWithItem(ModBlocks.CHISELED_SOL_SANDSTONE.get(),
                                models().cubeBottomTop("chiseled_sol_sandstone", modLoc("block/chiseled_sol_sandstone"),
                                                modLoc("block/sol_sandstone_top"), modLoc("block/sol_sandstone_top")));

                simpleBlockWithItem(ModBlocks.SMOOTH_SOL_SANDSTONE.get(),
                                models().cubeAll("smooth_sol_sandstone", modLoc("block/sol_sandstone_top")));

                blockWithItem(ModBlocks.SOL_SANDSTONE_BRICKS, 1);
                stairsBlock(ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get(), modLoc("block/sol_sandstone_bricks"));
                slabBlock(ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get(), modLoc("block/sol_sandstone_bricks"), modLoc("block/sol_sandstone_bricks"));
                wallBlock(ModBlocks.SOL_SANDSTONE_BRICK_WALL.get(), modLoc("block/sol_sandstone_bricks"));
                blockWithItem(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS, 1);
                stairsBlock(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_STAIRS.get(), modLoc("block/mossy_sol_sandstone_bricks"));
                slabBlock(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_SLAB.get(), modLoc("block/mossy_sol_sandstone_bricks"), modLoc("block/mossy_sol_sandstone_bricks"));
                wallBlock(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_WALL.get(), modLoc("block/mossy_sol_sandstone_bricks"));
                blockWithItem(ModBlocks.CRACKED_SOL_SANDSTONE_BRICKS, 1);
                blockWithItem(ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS, 1);

                // ===== SWORD BLOCKS =====
                horizontalBlock(ModBlocks.BROKEN_SWORD_BLOCK.get(),
                                models().getExistingFile(modLoc("block/broken_sword_block")));
                horizontalBlock(ModBlocks.TILTED_BROKEN_SWORD_BLOCK.get(),
                                models().getExistingFile(modLoc("block/tilted_broken_sword_block")));

                // ===== REVIVAL SHRINE =====
                horizontalBlock(ModBlocks.REVIVAL_SHRINE.get(),
                                models().getBuilder("revival_shrine")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", mcLoc("block/white_concrete")));

                // ===== GECKOLIB PLANTS =====
                simpleBlock(ModBlocks.BLOOD_CAP_BLOCK.get(),
                                models().getBuilder("blood_cap_block")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", mcLoc("block/red_concrete")));

                horizontalBlock(ModBlocks.MOONSHROOM_BLOCK.get(),
                                models().getBuilder("moonshroom_block")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", mcLoc("block/light_blue_concrete")));

                simpleBlock(ModBlocks.GLOWLINGS_BLOCK.get(),
                                models().getBuilder("glowlings_block")
                                        .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                                        .texture("particle", mcLoc("block/lime_concrete")));

                // ===== EQUINOX TABLE =====
                simpleBlockWithItem(ModBlocks.EQUINOX_TABLE.get(),
                                models().cubeBottomTop("equinox_table",
                                                modLoc("block/equinox_table_side"),
                                                modLoc("block/equinox_table_bottom"),
                                                modLoc("block/equinox_table_top")));

                // ===== BLOOD SLUDGE & PUS SLUDGE =====
                slimeBlock(ModBlocks.BLOOD_SLUDGE);
                slimeBlock(ModBlocks.PUS_SLUDGE);

                // ===== ABSCESS CAVES BLOCKS =====
                blockWithItem(ModBlocks.FLESH_STONE, 1);
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.FLESH_STONE_STAIRS.get(), modLoc("block/flesh_stone"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.FLESH_STONE_SLAB.get(), modLoc("block/flesh_stone"), modLoc("block/flesh_stone"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.FLESH_STONE_WALL.get(), modLoc("block/flesh_stone"));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.FLESH_STONE_PRESSURE_PLATE.get(), modLoc("block/flesh_stone"));
                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.FLESH_STONE_BUTTON.get(), modLoc("block/flesh_stone"));

                blockWithItem(ModBlocks.NECROTIC_FLESH_STONE, 1);
                stairsBlock((net.minecraft.world.level.block.StairBlock) ModBlocks.NECROTIC_FLESH_STONE_STAIRS.get(), modLoc("block/necrotic_flesh_stone"));
                slabBlock((net.minecraft.world.level.block.SlabBlock) ModBlocks.NECROTIC_FLESH_STONE_SLAB.get(), modLoc("block/necrotic_flesh_stone"), modLoc("block/necrotic_flesh_stone"));
                wallBlock((net.minecraft.world.level.block.WallBlock) ModBlocks.NECROTIC_FLESH_STONE_WALL.get(), modLoc("block/necrotic_flesh_stone"));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.NECROTIC_FLESH_STONE_PRESSURE_PLATE.get(), modLoc("block/necrotic_flesh_stone"));
                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.NECROTIC_FLESH_STONE_BUTTON.get(), modLoc("block/necrotic_flesh_stone"));
                blockWithItem(ModBlocks.SEPSIS_ORE_BLOCK, 1);
                blockWithItem(ModBlocks.SEPSIS_INGOT_BLOCK, 1);

                paneBlockWithRenderType(
                                ((net.minecraft.world.level.block.IronBarsBlock) ModBlocks.PURULENT_MEMBRANE.get()),
                                modLoc("block/purulent_membrane"),
                                modLoc("block/purulent_membrane"),
                                "minecraft:translucent");

                paneBlockWithRenderType(
                                ((net.minecraft.world.level.block.IronBarsBlock) ModBlocks.CORE_MEMBRANE.get()),
                                modLoc("block/purulent_membrane"),
                                modLoc("block/purulent_membrane"),
                                "minecraft:translucent");

                // Pus Veins (MultifaceBlock, Glow-Lichen-style 6-face multipart)
                net.neoforged.neoforge.client.model.generators.ModelFile pusVeinsFace = models()
                                .withExistingParent("pus_veins", mcLoc("block/block"))
                                .renderType("cutout")
                                .ao(false)
                                .texture("particle", modLoc("block/pus_veins"))
                                .texture("veins", modLoc("block/pus_veins"))
                                .element()
                                .from(0.0F, 0.0F, 0.1F)
                                .to(16.0F, 16.0F, 0.1F)
                                .face(net.minecraft.core.Direction.NORTH).uvs(16, 0, 0, 16).texture("#veins").end()
                                .face(net.minecraft.core.Direction.SOUTH).uvs(0, 0, 16, 16).texture("#veins").end()
                                .end();

                getMultipartBuilder(ModBlocks.PUS_VEINS.get())
                                .part().modelFile(pusVeinsFace).addModel()
                                .condition(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.NORTH), true).end()
                                .part().modelFile(pusVeinsFace).rotationY(90).uvLock(true).addModel()
                                .condition(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.EAST), true).end()
                                .part().modelFile(pusVeinsFace).rotationY(180).uvLock(true).addModel()
                                .condition(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.SOUTH), true).end()
                                .part().modelFile(pusVeinsFace).rotationY(270).uvLock(true).addModel()
                                .condition(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.WEST), true).end()
                                .part().modelFile(pusVeinsFace).rotationX(270).uvLock(true).addModel()
                                .condition(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.UP), true).end()
                                .part().modelFile(pusVeinsFace).rotationX(90).uvLock(true).addModel()
                                .condition(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.DOWN), true).end();

                // Pus Sac Bush (3 growth stages, cross cutout)
                getVariantBuilder(ModBlocks.PUS_SAC_BUSH.get()).forAllStates(state -> {
                        int age = state.getValue(net.ganyusbathwater.oririmod.block.custom.PusSacBushBlock.AGE);
                        String modelName = "pus_sac_bush_stage" + age;
                        return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                                        .modelFile(models().cross(modelName, modLoc("block/" + modelName)).renderType("cutout"))
                                        .build();
                });

                // ===== GLASS & PANES =====
                blockWithItem(ModBlocks.SOL_GLASS, 2); // Cutout

                paneBlockWithRenderType(
                                ((net.minecraft.world.level.block.IronBarsBlock) ModBlocks.SOL_GLASS_PANE.get()),
                                modLoc("block/sol_glass"),
                                modLoc("block/sol_glass_pane_top"), "minecraft:cutout");

                // ===== HARDENED MANASHROOM =====
                blockWithItem(ModBlocks.HARDENED_MANASHROOM, 1);

                // ===== ABYSS CROWN WOOD SET =====
                axisBlock(((RotatedPillarBlock) ModBlocks.ABYSS_CROWN_LOG.get()),
                                modLoc("block/abyss_crown_log"),
                                modLoc("block/abyss_crown_log_top"));
                axisBlock(((RotatedPillarBlock) ModBlocks.STRIPPED_ABYSS_CROWN_LOG.get()),
                                modLoc("block/stripped_abyss_crown_log"),
                                modLoc("block/stripped_abyss_crown_log_top"));

                // Stems use log texture on all sides (standard for many mods)
                simpleBlockWithItem(ModBlocks.ABYSS_CROWN_STEM.get(),
                                models().cubeAll("abyss_crown_stem", modLoc("block/abyss_crown_log")));
                simpleBlockWithItem(ModBlocks.STRIPPED_ABYSS_CROWN_STEM.get(),
                                models().cubeAll("stripped_abyss_crown_stem",
                                                modLoc("block/stripped_abyss_crown_log")));

                blockWithItem(ModBlocks.ABYSS_CROWN_PLANKS, 1);
                stairsBlock(ModBlocks.ABYSS_CROWN_STAIRS.get(), blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()));
                slabBlock(ModBlocks.ABYSS_CROWN_SLAB.get(), blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()),
                                blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()));
                fenceBlock(ModBlocks.ABYSS_CROWN_FENCE.get(), blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()));
                fenceGateBlock(ModBlocks.ABYSS_CROWN_GATE.get(), blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()));

                doorBlockWithRenderType((DoorBlock) ModBlocks.ABYSS_CROWN_DOOR.get(), modLoc("block/abyss_crown_door_bottom"), modLoc("block/abyss_crown_door_top"), "cutout");
                trapdoorBlockWithRenderType((TrapDoorBlock) ModBlocks.ABYSS_CROWN_TRAPDOOR.get(), modLoc("block/abyss_crown_trapdoor"), true, "cutout");

                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.ABYSS_CROWN_BUTTON.get(), blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.ABYSS_CROWN_PRESSURE_PLATE.get(), blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()));

                signBlock((net.minecraft.world.level.block.StandingSignBlock) ModBlocks.ABYSS_CROWN_SIGN.get(), (net.minecraft.world.level.block.WallSignBlock) ModBlocks.ABYSS_CROWN_WALL_SIGN.get(), blockTexture(ModBlocks.ABYSS_CROWN_PLANKS.get()));
                hangingSignBlock(ModBlocks.ABYSS_CROWN_HANGING_SIGN.get(), ModBlocks.ABYSS_CROWN_WALL_HANGING_SIGN.get(), modLoc("block/abyss_crown_log"));
                blockWithItem(ModBlocks.ABYSS_CROWN_LEAVES, 3);
                
                simpleBlockWithItem(ModBlocks.ABYSS_CROWN_SAPLING.get(),
                                models().cross("abyss_crown_sapling", modLoc("block/abyss_crown_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_ABYSS_CROWN_SAPLING.get(),
                                models().cross("upgraded_abyss_crown_sapling", modLoc("block/abyss_crown_sapling"))
                                                .renderType("cutout"));

                // ===== EPOCH WOOD SET =====
                axisBlock(((RotatedPillarBlock) ModBlocks.EPOCH_WOOD_LOG.get()),
                                modLoc("block/epoch_wood_log"),
                                modLoc("block/epoch_wood_top"));
                axisBlock(((RotatedPillarBlock) ModBlocks.STRIPPED_EPOCH_WOOD_LOG.get()),
                                modLoc("block/stripped_epoch_wood_log"),
                                modLoc("block/stripped_epoch_wood_log_top"));

                simpleBlockWithItem(ModBlocks.EPOCH_WOOD.get(),
                                models().cubeAll("epoch_wood", modLoc("block/epoch_wood_log")));
                simpleBlockWithItem(ModBlocks.STRIPPED_EPOCH_WOOD.get(),
                                models().cubeAll("stripped_epoch_wood",
                                                modLoc("block/stripped_epoch_wood_log")));

                blockWithItem(ModBlocks.EPOCH_WOOD_PLANKS, 1);
                stairsBlock(ModBlocks.EPOCH_STAIRS.get(), blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()));
                slabBlock(ModBlocks.EPOCH_SLAB.get(), blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()),
                                blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()));
                fenceBlock(ModBlocks.EPOCH_FENCE.get(), blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()));
                fenceGateBlock(ModBlocks.EPOCH_GATE.get(), blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()));

                doorBlockWithRenderType((DoorBlock) ModBlocks.EPOCH_DOOR.get(), modLoc("block/epoch_door_bottom"), modLoc("block/epoch_door_top"), "cutout");
                trapdoorBlockWithRenderType((TrapDoorBlock) ModBlocks.EPOCH_TRAPDOOR.get(), modLoc("block/epoch_trapdoor"), true, "cutout");

                buttonBlock((net.minecraft.world.level.block.ButtonBlock) ModBlocks.EPOCH_BUTTON.get(), blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()));
                pressurePlateBlock((net.minecraft.world.level.block.PressurePlateBlock) ModBlocks.EPOCH_PRESSURE_PLATE.get(), blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()));

                signBlock((net.minecraft.world.level.block.StandingSignBlock) ModBlocks.EPOCH_SIGN.get(), (net.minecraft.world.level.block.WallSignBlock) ModBlocks.EPOCH_WALL_SIGN.get(), blockTexture(ModBlocks.EPOCH_WOOD_PLANKS.get()));
                hangingSignBlock(ModBlocks.EPOCH_HANGING_SIGN.get(), ModBlocks.EPOCH_WALL_HANGING_SIGN.get(), modLoc("block/epoch_wood_log"));
                
                blockWithItem(ModBlocks.EPOCH_CACTUS, 1);
                
                simpleBlockWithItem(ModBlocks.EPOCH_SAPLING.get(),
                                models().cross("epoch_sapling", modLoc("block/epoch_sapling"))
                                                .renderType("cutout"));

                simpleBlockWithItem(ModBlocks.UPGRADED_EPOCH_SAPLING.get(),
                                models().cross("upgraded_epoch_sapling", modLoc("block/epoch_sapling"))
                                                .renderType("cutout"));

                simpleBlock(ModBlocks.POTTED_EPOCH_SAPLING.get(),
                                models().withExistingParent("potted_epoch_sapling", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", modLoc("block/epoch_sapling")).renderType("cutout"));

                simpleBlock(ModBlocks.POTTED_UPGRADED_EPOCH_SAPLING.get(),
                                models().withExistingParent("potted_upgraded_epoch_sapling", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", modLoc("block/epoch_sapling")).renderType("cutout"));

                simpleBlock(ModBlocks.POTTED_UPGRADED_AZALEA.get(), models().withExistingParent("potted_upgraded_azalea", mcLoc("block/potted_azalea_bush")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_UPGRADED_FLOWERING_AZALEA.get(), models().withExistingParent("potted_upgraded_flowering_azalea", mcLoc("block/potted_flowering_azalea_bush")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_UPGRADED_MANGROVE_PROPAGULE.get(),
                                models().withExistingParent("potted_upgraded_mangrove_propagule", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", mcLoc("block/mangrove_propagule")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_UPGRADED_RED_MUSHROOM.get(),
                                models().withExistingParent("potted_upgraded_red_mushroom", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", mcLoc("block/red_mushroom")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_UPGRADED_BROWN_MUSHROOM.get(),
                                models().withExistingParent("potted_upgraded_brown_mushroom", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", mcLoc("block/brown_mushroom")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_UPGRADED_CRIMSON_FUNGUS.get(),
                                models().withExistingParent("potted_upgraded_crimson_fungus", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", mcLoc("block/crimson_fungus")).renderType("cutout"));
                simpleBlock(ModBlocks.POTTED_UPGRADED_WARPED_FUNGUS.get(),
                                models().withExistingParent("potted_upgraded_warped_fungus", mcLoc("block/flower_pot_cross"))
                                                .texture("plant", mcLoc("block/warped_fungus")).renderType("cutout"));

                simpleBlock(ModBlocks.POTTED_MYRIAD_CACTUS.get(),
                                models().withExistingParent("potted_myriad_cactus", mcLoc("block/potted_cactus"))
                                                .texture("cactus", modLoc("block/myriad_cactus_side")).renderType("cutout"));

                // ===== AETHER BLOCKS =====
                simpleBlockWithItem(ModBlocks.AETHER_MAGMA_BLOCK.get(),
                                models().cubeAll("aether_magma_block", modLoc("block/aether_magma")));
                
                aetherFireBlock();

                generateScarletVineBlock();

                // ===== MYRIAD CACTUS =====
                myriadCactusBlock();

                // ===== DRAGONFRUIT PLANT =====
                directionalBlock(ModBlocks.DRAGONFRUIT_PLANT.get(),
                                models().cross("dragonfruit_plant", modLoc("block/dragonfruit_plant"))
                                                .renderType("cutout"));
        }

        private void aetherFireBlock() {
                BlockModelBuilder floor = models().withExistingParent("aether_fire_floor", mcLoc("block/template_fire_floor"))
                                .texture("fire", modLoc("block/aether_fire")).renderType("cutout");
                BlockModelBuilder side = models().withExistingParent("aether_fire_side", mcLoc("block/template_fire_side"))
                                .texture("fire", modLoc("block/aether_fire")).renderType("cutout");
                BlockModelBuilder sideAlt = models().withExistingParent("aether_fire_side_alt", mcLoc("block/template_fire_side_alt"))
                                .texture("fire", modLoc("block/aether_fire")).renderType("cutout");
                BlockModelBuilder up = models().withExistingParent("aether_fire_up", mcLoc("block/template_fire_up"))
                                .texture("fire", modLoc("block/aether_fire")).renderType("cutout");
                BlockModelBuilder upAlt = models().withExistingParent("aether_fire_up_alt", mcLoc("block/template_fire_up_alt"))
                                .texture("fire", modLoc("block/aether_fire")).renderType("cutout");

                net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder builder = getMultipartBuilder(ModBlocks.AETHER_FIRE_BLOCK.get());

                // Floor
                builder.part().modelFile(floor).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, false).end();

                // North
                builder.part().modelFile(side).nextModel().modelFile(sideAlt).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, true).end();
                builder.part().modelFile(side).nextModel().modelFile(sideAlt).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, false).end();

                // East
                builder.part().modelFile(side).rotationY(90).nextModel().modelFile(sideAlt).rotationY(90).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, true).end();
                builder.part().modelFile(side).rotationY(90).nextModel().modelFile(sideAlt).rotationY(90).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, false).end();

                // South
                builder.part().modelFile(side).rotationY(180).nextModel().modelFile(sideAlt).rotationY(180).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, true).end();
                builder.part().modelFile(side).rotationY(180).nextModel().modelFile(sideAlt).rotationY(180).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, false).end();

                // West
                builder.part().modelFile(side).rotationY(270).nextModel().modelFile(sideAlt).rotationY(270).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, true).end();
                builder.part().modelFile(side).rotationY(270).nextModel().modelFile(sideAlt).rotationY(270).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, false)
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, false).end();

                // Up
                builder.part().modelFile(up).nextModel().modelFile(upAlt).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, true).end();
        }

        private void generateScarletVineBlock() {
                ResourceLocation texture = modLoc("block/scarlet_vine");
                net.neoforged.neoforge.client.model.generators.BlockModelBuilder model = models().getBuilder("scarlet_vine")
                                .renderType("cutout")
                                .texture("particle", texture)
                                .texture("vine", texture)
                                .element()
                                .from(0, 0, 0.8f).to(16, 16, 0.8f)
                                .shade(false)
                                .face(Direction.NORTH).uvs(16, 0, 0, 16).texture("#vine").end()
                                .face(Direction.SOUTH).uvs(0, 0, 16, 16).texture("#vine").end()
                                .end();

                getMultipartBuilder(ModBlocks.SCARLET_VINE.get())
                                .part().modelFile(model).addModel().condition(BlockStateProperties.NORTH, true).end()
                                .part().modelFile(model).rotationY(90).uvLock(true).addModel().condition(BlockStateProperties.EAST, true).end()
                                .part().modelFile(model).rotationY(180).uvLock(true).addModel().condition(BlockStateProperties.SOUTH, true).end()
                                .part().modelFile(model).rotationY(270).uvLock(true).addModel().condition(BlockStateProperties.WEST, true).end()
                                .part().modelFile(model).rotationX(270).uvLock(true).addModel().condition(BlockStateProperties.UP, true).end();
                
                itemModels().singleTexture("scarlet_vine", mcLoc("item/generated"), "layer0", texture);
        }

        private void slimeBlock(DeferredBlock<?> deferredBlock) {
                String name = deferredBlock.getId().getPath();
                ResourceLocation texture = modLoc("block/" + name);

                net.neoforged.neoforge.client.model.generators.BlockModelBuilder model = models()
                                .withExistingParent(name, mcLoc("block/block"))
                                .texture("all", texture)
                                .texture("particle", texture)
                                .renderType("minecraft:translucent");

                model.element()
                                .from(0, 0, 0).to(16, 16, 16)
                                .face(Direction.DOWN).texture("#all").uvs(0, 0, 16, 16).end()
                                .face(Direction.UP).texture("#all").uvs(0, 0, 16, 16).end()
                                .face(Direction.NORTH).texture("#all").uvs(0, 0, 16, 16).end()
                                .face(Direction.SOUTH).texture("#all").uvs(0, 0, 16, 16).end()
                                .face(Direction.WEST).texture("#all").uvs(0, 0, 16, 16).end()
                                .face(Direction.EAST).texture("#all").uvs(0, 0, 16, 16).end()
                                .end();

                model.element()
                                .from(3, 3, 3).to(13, 13, 13)
                                .face(Direction.DOWN).texture("#all").uvs(3, 3, 13, 13).end()
                                .face(Direction.UP).texture("#all").uvs(3, 3, 13, 13).end()
                                .face(Direction.NORTH).texture("#all").uvs(3, 3, 13, 13).end()
                                .face(Direction.SOUTH).texture("#all").uvs(3, 3, 13, 13).end()
                                .face(Direction.WEST).texture("#all").uvs(3, 3, 13, 13).end()
                                .face(Direction.EAST).texture("#all").uvs(3, 3, 13, 13).end()
                                .end();

                simpleBlockWithItem(deferredBlock.get(), model);
        }

        private void pointedDripstoneBlock() {
                Block block = ModBlocks.POINTED_SCARLET_DRIPSTONE.get();
                getVariantBuilder(block).forAllStates(state -> {
                        Direction dir = state.getValue(BlockStateProperties.VERTICAL_DIRECTION);
                        String dirStr = dir == Direction.UP ? "up" : "down";
                        String thickness = state.getValue(BlockStateProperties.DRIPSTONE_THICKNESS).getSerializedName();
                        String modelName = "pointed_scarlet_dripstone_" + dirStr + "_" + thickness;
                        String textureName = "pointed_scarlet_stone_" + dirStr + "_" + thickness;

                        return ConfiguredModel.builder()
                                        .modelFile(models().cross(modelName, modLoc("block/" + textureName))
                                                        .renderType("cutout"))
                                        .build();
                });
        }

        private void blockWithItem(DeferredBlock<?> deferredBlock, int renderType) {
                String name = (deferredBlock.getId().getPath());
                ResourceLocation path = modLoc("block/" + name);

                BlockModelBuilder model = models().cubeAll(name, path);

                if (renderType > 1) {
                        model.texture("particle", path);
                        model.renderType(getRenderType(renderType));
                }
                simpleBlockWithItem(deferredBlock.get(), model);
        }

        public void paneBlockWithRenderType(net.minecraft.world.level.block.IronBarsBlock block, ResourceLocation pane,
                        ResourceLocation edge, String renderType) {
                String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
                net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder builder = getMultipartBuilder(
                                block);

                BlockModelBuilder post = models()
                                .withExistingParent(name + "_post", mcLoc("block/template_glass_pane_post"))
                                .texture("pane", pane).texture("edge", edge).renderType(renderType);
                BlockModelBuilder side = models()
                                .withExistingParent(name + "_side", mcLoc("block/template_glass_pane_side"))
                                .texture("pane", pane).texture("edge", edge).renderType(renderType);
                BlockModelBuilder sideAlt = models()
                                .withExistingParent(name + "_side_alt", mcLoc("block/template_glass_pane_side_alt"))
                                .texture("pane", pane).texture("edge", edge).renderType(renderType);
                BlockModelBuilder noside = models()
                                .withExistingParent(name + "_noside", mcLoc("block/template_glass_pane_noside"))
                                .texture("pane", pane).renderType(renderType);
                BlockModelBuilder nosideAlt = models()
                                .withExistingParent(name + "_noside_alt", mcLoc("block/template_glass_pane_noside_alt"))
                                .texture("pane", pane).renderType(renderType);

                builder.part().modelFile(post).addModel().end();

                builder.part().modelFile(side).addModel().condition(BlockStateProperties.NORTH, true).end();
                builder.part().modelFile(noside).addModel().condition(BlockStateProperties.NORTH, false).end();

                builder.part().modelFile(sideAlt).addModel().condition(BlockStateProperties.SOUTH, true).end();
                builder.part().modelFile(nosideAlt).rotationY(90).addModel()
                                .condition(BlockStateProperties.SOUTH, false)
                                .end();

                builder.part().modelFile(sideAlt).rotationY(90).addModel().condition(BlockStateProperties.WEST, true)
                                .end();
                builder.part().modelFile(noside).rotationY(270).addModel().condition(BlockStateProperties.WEST, false)
                                .end();

                builder.part().modelFile(side).rotationY(90).addModel().condition(BlockStateProperties.EAST, true)
                                .end();
                builder.part().modelFile(nosideAlt).addModel().condition(BlockStateProperties.EAST, false).end();
        }

        private void pillarBlockWithItem(DeferredBlock<?> deferredBlock, int renderType) {
                String name = (deferredBlock.getId().getPath());
                ResourceLocation side = modLoc("block/" + name + "_side");
                ResourceLocation top = modLoc("block/" + name + "_top_bottom");

                BlockModelBuilder model = models().cubeColumn(name, side, top);

                if (renderType > 1) {
                        model.texture("particle", side);
                        model.renderType(getRenderType(renderType));
                }

                simpleBlockWithItem(
                                deferredBlock.get(),
                                model);
        }

        private void clusterBlockWithItem(DeferredBlock<?> deferredBlock, int renderType) {
                String name = deferredBlock.getId().getPath();
                ResourceLocation texture = modLoc("block/" + name);

                BlockModelBuilder model = models().cross(name, texture);

                if (renderType > 1) {
                        model.texture("particle", texture);
                        model.renderType(getRenderType(renderType));
                } else {
                        model.renderType("cutout");
                }

                // BlockStates for all FACING variants
                getVariantBuilder(deferredBlock.get()).forAllStates(state -> {
                        Direction dir = state.getValue(BlockStateProperties.FACING);
                        int rotationX = 0;
                        int rotationY = 0;

                        switch (dir) {
                                case UP -> {
                                        rotationX = 0; // stands on the ground (vertical)
                                        rotationY = 0;
                                }
                                case DOWN -> {
                                        rotationX = 180; // hangs from the ceiling (vertical, inverted)
                                        rotationY = 0;
                                }
                                case NORTH -> {
                                        rotationX = 90; // on the north wall
                                        rotationY = 0;
                                }
                                case SOUTH -> {
                                        rotationX = 90; // on the south wall
                                        rotationY = 180;
                                }
                                case WEST -> {
                                        rotationX = 90; // on the west wall
                                        rotationY = 270;
                                }
                                case EAST -> {
                                        rotationX = 90; // on the east wall
                                        rotationY = 90;
                                }
                        }

                        return ConfiguredModel.builder()
                                        .modelFile(model)
                                        .rotationX(rotationX)
                                        .rotationY(rotationY)
                                        .build();
                });
                simpleBlockItem(deferredBlock.get(), model);
        }

        private void saplingBlock(DeferredBlock<Block> blockRegistryObject) {
                simpleBlock(blockRegistryObject.get(),
                                models().cross(BuiltInRegistries.BLOCK.getKey(blockRegistryObject.get()).getPath(),
                                                blockTexture(blockRegistryObject.get())).renderType("cutout"));
        }

        private void fluoriteClusterState(DeferredBlock<?> deferredBlock) {
                String name = deferredBlock.getId().getPath();
                ResourceLocation texture = modLoc("block/fluorite_crystal_cluster");
                net.neoforged.neoforge.client.model.generators.BlockModelBuilder model = models()
                                .cross(name, texture).renderType("cutout");

                getVariantBuilder(deferredBlock.get()).forAllStates(state -> {
                        Direction dir = state.getValue(BlockStateProperties.FACING);
                        int rotationX = 0;
                        int rotationY = 0;

                        switch (dir) {
                                case UP -> {
                                        rotationX = 0;
                                        rotationY = 0;
                                }
                                case DOWN -> {
                                        rotationX = 180;
                                        rotationY = 0;
                                }
                                case NORTH -> {
                                        rotationX = 90;
                                        rotationY = 0;
                                }
                                case SOUTH -> {
                                        rotationX = 90;
                                        rotationY = 180;
                                }
                                case WEST -> {
                                        rotationX = 90;
                                        rotationY = 270;
                                }
                                case EAST -> {
                                        rotationX = 90;
                                        rotationY = 90;
                                }
                        }

                        return ConfiguredModel.builder()
                                        .modelFile(model)
                                        .rotationX(rotationX)
                                        .rotationY(rotationY)
                                        .build();
                });
                simpleBlockItem(deferredBlock.get(), model);
        }

        private void myriadCactusBlock() {
        net.minecraft.resources.ResourceLocation side = modLoc("block/myriad_cactus_side");
        net.minecraft.resources.ResourceLocation bottom = modLoc("block/myriad_cactus_bottom");
        net.minecraft.resources.ResourceLocation top = modLoc("block/myriad_cactus_top");

        net.neoforged.neoforge.client.model.generators.BlockModelBuilder coreUp = models().getBuilder("myriad_cactus_core_up")
                .texture("side", side).texture("bottom", bottom).texture("top", top).texture("particle", side)
                .element().from(1, 0, 1).to(15, 15, 15)
                .face(Direction.DOWN).texture("#bottom").cullface(Direction.DOWN).end()
                .face(Direction.UP).texture("#top").end()
                .face(Direction.NORTH).texture("#side").uvs(1, 1, 15, 16).end()
                .face(Direction.SOUTH).texture("#side").uvs(1, 1, 15, 16).end()
                .face(Direction.WEST).texture("#side").uvs(1, 1, 15, 16).end()
                .face(Direction.EAST).texture("#side").uvs(1, 1, 15, 16).end()
                .end();

        net.neoforged.neoforge.client.model.generators.BlockModelBuilder branchUp = models().getBuilder("myriad_cactus_branch_up")
                .texture("side", side).texture("bottom", bottom).texture("top", top).texture("particle", side)
                .element().from(1, 15, 1).to(15, 16, 15)
                .face(Direction.UP).texture("#top").cullface(Direction.UP).end()
                .face(Direction.NORTH).texture("#side").uvs(1, 0, 15, 1).end()
                .face(Direction.SOUTH).texture("#side").uvs(1, 0, 15, 1).end()
                .face(Direction.WEST).texture("#side").uvs(1, 0, 15, 1).end()
                .face(Direction.EAST).texture("#side").uvs(1, 0, 15, 1).end()
                .end();

        net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder builder = getMultipartBuilder(ModBlocks.MYRIAD_CACTUS.get());

        for (Direction facing : Direction.values()) {
            int rotX = facing == Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0;
            int rotY = facing.getAxis().isVertical() ? 0 : (((int) facing.toYRot()) + 180) % 360;

            builder.part().modelFile(coreUp).rotationX(rotX).rotationY(rotY).addModel()
                    .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, facing).end();

            for (Direction branchDir : Direction.values()) {
                if (facing == branchDir.getOpposite()) continue;

                int bRotX = branchDir == Direction.DOWN ? 180 : branchDir.getAxis().isHorizontal() ? 90 : 0;
                int bRotY = branchDir.getAxis().isVertical() ? 0 : (((int) branchDir.toYRot()) + 180) % 360;
                
                net.minecraft.world.level.block.state.properties.BooleanProperty prop = net.ganyusbathwater.oririmod.block.custom.MyriadCactusBlock.getDirectionProperty(branchDir);

                builder.part().modelFile(branchUp).rotationX(bRotX).rotationY(bRotY).addModel()
                        .condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, facing)
                        .condition(prop, true).end();
            }
        }
    }


        private void hydrothermalChimneyBlock() {
                Block block = ModBlocks.HYDROTHERMAL_CHIMNEY.get();
                getVariantBuilder(block).forAllStates(state -> {
                        String thickness = state.getValue(BlockStateProperties.DRIPSTONE_THICKNESS).getSerializedName();
                        String texture = thickness.equals("tip_merge") ? "hydrothermal_chimney_tip" : ("hydrothermal_chimney_" + thickness);
                        String modelName = "hydrothermal_chimney_" + thickness;

                        return ConfiguredModel.builder()
                                        .modelFile(models().cross(modelName, modLoc("block/" + texture))
                                                        .renderType("cutout"))
                                        .build();
                });
        }

        private void cattailBlock() {
                Block block = ModBlocks.CATTAIL.get();

                BlockModelBuilder bottomModel = models().withExistingParent("cattail_bottom", mcLoc("block/block"))
                                .renderType("cutout")
                                .texture("particle", modLoc("block/cattail_bottom"))
                                .texture("texture", modLoc("block/cattail_bottom"));
                addCattailPlanes(bottomModel, "#texture", false, true);

                BlockModelBuilder topModel = models().withExistingParent("cattail_top", mcLoc("block/block"))
                                .renderType("cutout")
                                .texture("particle", modLoc("block/cattail_top"))
                                .texture("texture", modLoc("block/cattail_top"))
                                .texture("emissive", modLoc("block/cattail_top_emissive"));
                addCattailPlanes(topModel, "#texture", true, true);
                addCattailPlanes(topModel, "#emissive", true, false);

                getVariantBuilder(block).forAllStates(state -> {
                        CattailBlock.CattailPart part = state.getValue(CattailBlock.PART);
                        BlockModelBuilder model = (part == CattailBlock.CattailPart.TOP) ? topModel : bottomModel;
                        return ConfiguredModel.builder().modelFile(model).build();
                });
        }

        private void addCattailPlanes(BlockModelBuilder model, String textureKey, boolean isUpper, boolean shade) {
                // Plane 1: X = 3
                var el1 = model.element().from(3, 0, 0).to(3, 16, 16);
                if (!shade) el1.shade(false).emissivity(15, 15).ao(false);
                el1.face(Direction.WEST).uvs(0, 0, 8, 8).texture(textureKey).end()
                   .face(Direction.EAST).uvs(0, 0, 8, 8).texture(textureKey).end();

                // Plane 2: X = 13
                var el2 = model.element().from(13, 0, 0).to(13, 16, 16);
                if (!shade) el2.shade(false).emissivity(15, 15).ao(false);
                el2.face(Direction.WEST).uvs(0, 0, 8, 8).texture(textureKey).end()
                   .face(Direction.EAST).uvs(0, 0, 8, 8).texture(textureKey).end();

                // Plane 3: X = 5
                var el3 = model.element().from(5, 0, 3).to(5, 16, 13);
                if (!shade) el3.shade(false).emissivity(15, 15).ao(false);
                el3.face(Direction.WEST).uvs(0, 0, 5, 8).texture(textureKey).end()
                   .face(Direction.EAST).uvs(0, 0, 5, 8).texture(textureKey).end();

                // Plane 4: X = 11
                var el4 = model.element().from(11, 0, 3).to(11, 16, 13);
                if (!shade) el4.shade(false).emissivity(15, 15).ao(false);
                el4.face(Direction.WEST).uvs(0, 0, 5, 8).texture(textureKey).end()
                   .face(Direction.EAST).uvs(0, 0, 5, 8).texture(textureKey).end();

                // Plane 5: Z = 3
                float uvY1 = isUpper ? 0 : 8;
                float uvY2 = isUpper ? 8 : 16;
                var el5 = model.element().from(0, 0, 3).to(16, 16, 3);
                if (!shade) el5.shade(false).emissivity(15, 15).ao(false);
                el5.face(Direction.NORTH).uvs(0, uvY1, 8, uvY2).texture(textureKey).end()
                   .face(Direction.SOUTH).uvs(0, uvY1, 8, uvY2).texture(textureKey).end();

                // Plane 6: Z = 13
                var el6 = model.element().from(0, 0, 13).to(16, 16, 13);
                if (!shade) el6.shade(false).emissivity(15, 15).ao(false);
                el6.face(Direction.NORTH).uvs(0, uvY1, 8, uvY2).texture(textureKey).end()
                   .face(Direction.SOUTH).uvs(0, uvY1, 8, uvY2).texture(textureKey).end();

                // Plane 7: Z = 5
                var el7 = model.element().from(3, 0, 5).to(13, 16, 5);
                if (!shade) el7.shade(false).emissivity(15, 15).ao(false);
                el7.face(Direction.NORTH).uvs(0, 0, 5, 8).texture(textureKey).end()
                   .face(Direction.SOUTH).uvs(0, 0, 5, 8).texture(textureKey).end();

                // Plane 8: Z = 11
                var el8 = model.element().from(3, 0, 11).to(13, 16, 11);
                if (!shade) el8.shade(false).emissivity(15, 15).ao(false);
                el8.face(Direction.NORTH).uvs(0, 0, 5, 8).texture(textureKey).end()
                   .face(Direction.SOUTH).uvs(0, 0, 5, 8).texture(textureKey).end();
        }

        private void abyssalBasaltBricksWithEmissive() {
                BlockModelBuilder model = models().withExistingParent("abyssal_basalt_bricks", mcLoc("block/block"))
                                .renderType("cutout")
                                .texture("particle", modLoc("block/abyssal_basalt_bricks"))
                                .texture("all", modLoc("block/abyssal_basalt_bricks"))
                                .texture("emissive", modLoc("block/abyssal_basalt_bricks_emissive"));

                // Base cube
                model.element()
                                .from(0, 0, 0).to(16, 16, 16)
                                .face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#all").cullface(Direction.DOWN).end()
                                .face(Direction.UP).uvs(0, 0, 16, 16).texture("#all").cullface(Direction.UP).end()
                                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#all").cullface(Direction.NORTH).end()
                                .face(Direction.SOUTH).uvs(0, 0, 16, 16).texture("#all").cullface(Direction.SOUTH).end()
                                .face(Direction.WEST).uvs(0, 0, 16, 16).texture("#all").cullface(Direction.WEST).end()
                                .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#all").cullface(Direction.EAST).end();

                // Emissive overlay (shade: false, emissivity: 15)
                model.element()
                                .from(0, 0, 0).to(16, 16, 16)
                                .shade(false)
                                .emissivity(15, 15)
                                .ao(false)
                                .face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#emissive").cullface(Direction.DOWN).end()
                                .face(Direction.UP).uvs(0, 0, 16, 16).texture("#emissive").cullface(Direction.UP).end()
                                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#emissive").cullface(Direction.NORTH).end()
                                .face(Direction.SOUTH).uvs(0, 0, 16, 16).texture("#emissive").cullface(Direction.SOUTH).end()
                                .face(Direction.WEST).uvs(0, 0, 16, 16).texture("#emissive").cullface(Direction.WEST).end()
                                .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#emissive").cullface(Direction.EAST).end();

                simpleBlockWithItem(ModBlocks.ABYSSAL_BASALT_BRICKS.get(), model);
        }

        private void livingCoralCross(DeferredBlock<?> block, String name, String texture, String emissiveTexture) {
                BlockModelBuilder model = models().withExistingParent(name, mcLoc("block/block"))
                                .renderType("cutout")
                                .texture("particle", modLoc("block/" + texture))
                                .texture("cross", modLoc("block/" + texture))
                                .texture("emissive", modLoc("block/" + emissiveTexture));

                // Diffuse Cross
                model.element()
                                .from(0.8f, 0, 8).to(15.2f, 16, 8)
                                .rotation().origin(8, 8, 8).axis(Direction.Axis.Y).angle(45).rescale(true).end()
                                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#cross").end()
                                .face(Direction.SOUTH).uvs(0, 0, 16, 16).texture("#cross").end();
                model.element()
                                .from(8, 0, 0.8f).to(8, 16, 15.2f)
                                .rotation().origin(8, 8, 8).axis(Direction.Axis.Y).angle(45).rescale(true).end()
                                .face(Direction.WEST).uvs(0, 0, 16, 16).texture("#cross").end()
                                .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#cross").end();

                // Emissive Cross (shade: false, emissivity: 15)
                model.element()
                                .from(0.8f, 0, 8).to(15.2f, 16, 8)
                                .rotation().origin(8, 8, 8).axis(Direction.Axis.Y).angle(45).rescale(true).end()
                                .shade(false)
                                .emissivity(15, 15)
                                .ao(false)
                                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#emissive").end()
                                .face(Direction.SOUTH).uvs(0, 0, 16, 16).texture("#emissive").end();
                model.element()
                                .from(8, 0, 0.8f).to(8, 16, 15.2f)
                                .rotation().origin(8, 8, 8).axis(Direction.Axis.Y).angle(45).rescale(true).end()
                                .shade(false)
                                .emissivity(15, 15)
                                .ao(false)
                                .face(Direction.WEST).uvs(0, 0, 16, 16).texture("#emissive").end()
                                .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#emissive").end();

                simpleBlockWithItem(block.get(), model);
        }

        private void elderBushBlock() {
                ResourceLocation berrylessTex = modLoc("block/elderbush_block_berryless");
                ResourceLocation berryBgTex = modLoc("block/elderbush_block_berry_background");
                ResourceLocation berryOverlayTex = modLoc("block/elderbush_block_berry_overlay");

                // Berry-bearing model: biome-tinted leaves (tintindex 0) + untinted berries overlay
                BlockModelBuilder withBerriesModel = models().withExistingParent("elderbush_block", mcLoc("block/block"))
                                .renderType("minecraft:cutout_mipped")
                                .texture("particle", berrylessTex)
                                .texture("leaves", berryBgTex)
                                .texture("berries", berryOverlayTex);

                withBerriesModel.element()
                                .from(0, 0, 0).to(16, 16, 16)
                                .face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#leaves").tintindex(0).cullface(Direction.DOWN).end()
                                .face(Direction.UP).uvs(0, 0, 16, 16).texture("#leaves").tintindex(0).cullface(Direction.UP).end()
                                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#leaves").tintindex(0).cullface(Direction.NORTH).end()
                                .face(Direction.SOUTH).uvs(0, 0, 16, 16).texture("#leaves").tintindex(0).cullface(Direction.SOUTH).end()
                                .face(Direction.WEST).uvs(0, 0, 16, 16).texture("#leaves").tintindex(0).cullface(Direction.WEST).end()
                                .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#leaves").tintindex(0).cullface(Direction.EAST).end();

                withBerriesModel.element()
                                .from(0, 0, 0).to(16, 16, 16)
                                .face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#berries").cullface(Direction.DOWN).end()
                                .face(Direction.UP).uvs(0, 0, 16, 16).texture("#berries").cullface(Direction.UP).end()
                                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#berries").cullface(Direction.NORTH).end()
                                .face(Direction.SOUTH).uvs(0, 0, 16, 16).texture("#berries").cullface(Direction.SOUTH).end()
                                .face(Direction.WEST).uvs(0, 0, 16, 16).texture("#berries").cullface(Direction.WEST).end()
                                .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#berries").cullface(Direction.EAST).end();

                // Berryless model: solid greyscale leaves (minecraft:block/leaves applies tintindex 0 to all faces)
                BlockModelBuilder berrylessModel = models().withExistingParent("elderbush_block_berryless", mcLoc("block/leaves"))
                                .renderType("minecraft:cutout_mipped")
                                .texture("all", berrylessTex)
                                .texture("particle", berrylessTex);

                getVariantBuilder(ModBlocks.ELDERBUSH_BLOCK.get()).forAllStatesExcept(
                                state -> ConfiguredModel.builder()
                                                .modelFile(state.getValue(net.ganyusbathwater.oririmod.block.custom.ElderBerryBush.HAS_BERRIES)
                                                                ? withBerriesModel
                                                                : berrylessModel)
                                                .build(),
                                net.minecraft.world.level.block.LeavesBlock.DISTANCE,
                                net.minecraft.world.level.block.LeavesBlock.PERSISTENT,
                                net.minecraft.world.level.block.LeavesBlock.WATERLOGGED);

                simpleBlockItem(ModBlocks.ELDERBUSH_BLOCK.get(), withBerriesModel);
        }
}