package net.ganyusbathwater.oririmod.worldgen;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.core.Holder;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.*;

import java.util.List;

import static net.minecraft.world.level.levelgen.VerticalAnchor.aboveBottom;
import static net.minecraft.world.level.levelgen.VerticalAnchor.absolute;

public class ModPlacedFeatures {
        // How many Trees/Blocks/Ores/Structures will spawn or where they spawn

        public static final ResourceKey<PlacedFeature> OVERWORLD_MANA_GEODE_PLACED_KEY = registerKey(
                        "mana_geode_placed");

        public static final ResourceKey<PlacedFeature> ELDER_TREE_PLACED_KEY = registerKey("elder_tree_placed");
        public static final ResourceKey<PlacedFeature> ELDER_PINE_TREE_PLACED_KEY = registerKey("elder_pine_tree_placed");
        public static final ResourceKey<PlacedFeature> ELDER_PINE_DENSE_PLACED_KEY = registerKey("elder_pine_dense_placed");
        public static final ResourceKey<PlacedFeature> ELDER_PINE_SPARSE_PLACED_KEY = registerKey("elder_pine_sparse_placed");
        public static final ResourceKey<PlacedFeature> HIGHLANDS_BOULDER_PLACED_KEY = registerKey("highlands_boulder_placed");
        public static final ResourceKey<PlacedFeature> HIGHLANDS_MEADOW_FLOWERS_PLACED_KEY = registerKey("highlands_meadow_flowers_placed");
        public static final ResourceKey<PlacedFeature> HIGHLAND_SUMMIT_POWDER_SNOW_PLACED_KEY = registerKey("highland_summit_powder_snow_placed");
        public static final ResourceKey<PlacedFeature> HIGHLANDS_GRASS_PATCH_PLACED_KEY = registerKey("highlands_grass_patch_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_TREE_PLACED_KEY = registerKey("scarlet_tree_placed");
        
        // Golden Desert Features
        public static final ResourceKey<PlacedFeature> EPOCH_TREE_BARREN_PLACED_KEY = registerKey("epoch_tree_barren_placed");
        public static final ResourceKey<PlacedFeature> EPOCH_TREE_FRUITFUL_PLACED_KEY = registerKey("epoch_tree_fruitful_placed");
        public static final ResourceKey<PlacedFeature> MYRIAD_CACTUS_PLACED_KEY = registerKey("myriad_cactus_placed");
        public static final ResourceKey<PlacedFeature> OASIS_PLACED_KEY = registerKey("oasis_placed");
        public static final ResourceKey<PlacedFeature> QUICKSAND_POND_PLACED_KEY = registerKey("quicksand_pond_placed");
        public static final ResourceKey<PlacedFeature> WAR_GRAVE_PLACED_KEY = registerKey("war_grave_placed");

        // Golden Savanna & Mesa Features
        public static final ResourceKey<PlacedFeature> CALICHE_BOULDER_PLACED_KEY = registerKey("caliche_boulder_placed");
        public static final ResourceKey<PlacedFeature> GOLDEN_SAVANNA_GRASS_PATCH_PLACED_KEY = registerKey("golden_savanna_grass_patch_placed");
        public static final ResourceKey<PlacedFeature> GOLDEN_SAVANNA_TALL_GRASS_PATCH_PLACED_KEY = registerKey("golden_savanna_tall_grass_patch_placed");
        public static final ResourceKey<PlacedFeature> SAVANNA_EPOCH_TREE_PLACED_KEY = registerKey("savanna_epoch_tree_placed");
        
        public static final ResourceKey<PlacedFeature> SCARLET_BOULDER_PLACED_KEY = registerKey(
                        "scarlet_boulder_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_KARST_SPIRE_PLACED_KEY = registerKey(
                        "scarlet_karst_spire_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_KARST_POND_PLACED_KEY = registerKey(
                        "scarlet_karst_pond_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_KARST_SPRING_PLACED_KEY = registerKey(
                        "scarlet_karst_spring_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_GRASS_PATCH_PLACED_KEY = registerKey(
                        "scarlet_grass_patch_placed");
        public static final ResourceKey<PlacedFeature> ELDERWOODS_GRASS_PATCH_PLACED_KEY = registerKey(
                        "elderwoods_grass_patch_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_TOOTH_LEAVES_PATCH_PLACED_KEY = registerKey(
                        "scarlet_tooth_leaves_patch_placed");
        public static final ResourceKey<PlacedFeature> STAR_HERB_PATCH_PLACED_KEY = registerKey(
                        "star_herb_patch_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_PASSION_FLOWER_PLACED_KEY = registerKey(
                        "scarlet_passion_flower_placed");
        public static final ResourceKey<PlacedFeature> ABSCESS_CAVE_DECORATION_PLACED_KEY = registerKey(
                        "abscess_cave_decoration_placed");
        public static final ResourceKey<PlacedFeature> GROTESQUE_TREE_PLACED_KEY = registerKey(
                        "grotesque_tree_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_LILY_PATCH_PLACED_KEY = registerKey(
                        "scarlet_lily_patch_placed");


        public static final ResourceKey<PlacedFeature> FALLEN_LOGS_PLACED_KEY = registerKey("fallen_logs_placed");
        public static final ResourceKey<PlacedFeature> FALLEN_PINE_LOGS_PLACED_KEY = registerKey(
                        "fallen_pine_logs_placed");
        public static final ResourceKey<PlacedFeature> LEAF_PILE_PATCH_PLACED_KEY = registerKey("leaf_pile_patch_placed");

        public static final ResourceKey<PlacedFeature> ELDERWOODS_DRIPSTONE_CLUSTER_PLACED_KEY = registerKey(
                        "elderwoods_dripstone_cluster_placed");
        public static final ResourceKey<PlacedFeature> SCARLET_DRIPSTONE_CLUSTER_PLACED_KEY = registerKey(
                        "scarlet_dripstone_cluster_placed");
        public static final ResourceKey<PlacedFeature> JADE_ORE_PLACED_KEY = registerKey("jade_ore_placed");
        public static final ResourceKey<PlacedFeature> DRAGON_IRON_ORE_PLACED_KEY = registerKey(
                        "dragon_iron_ore_placed");

        // Elysian Abyss
        public static final ResourceKey<PlacedFeature> ELYSIAN_STONE_MUSHROOM_PLACED_KEY = registerKey(
                        "elysian_stone_mushroom_placed");
        public static final ResourceKey<PlacedFeature> BLOOD_CAP_PLACED_KEY = registerKey(
                        "blood_cap_placed");
        public static final ResourceKey<PlacedFeature> GLOWLINGS_PLACED_KEY = registerKey(
                        "glowlings_placed");
        public static final ResourceKey<PlacedFeature> ELYSIAN_ABYSS_CROWN_TREE_PLACED_KEY = registerKey(
                        "elysian_abyss_crown_tree_placed");
        public static final ResourceKey<PlacedFeature> ELYSIAN_ABYSS_PILLAR_PLACED_KEY = registerKey(
                        "elysian_abyss_pillar_placed");
        public static final ResourceKey<PlacedFeature> ELYSIAN_FLOOR_MOSS_PLACED_KEY = registerKey(
                        "elysian_floor_moss_placed");
        public static final ResourceKey<PlacedFeature> ELYSIAN_LICHEN_PLACED_KEY = registerKey("elysian_lichen_placed");
        public static final ResourceKey<PlacedFeature> ELYSIAN_FLOOR_SPIKE_PLACED_KEY = registerKey(
                        "elysian_floor_spike_placed");
        public static final ResourceKey<PlacedFeature> ELYSIAN_CEILING_SPIKE_PLACED_KEY = registerKey(
                        "elysian_ceiling_spike_placed");

        // Global
        public static final ResourceKey<PlacedFeature> GLOBAL_AETHER_RIVER_PLACED_KEY = registerKey(
                        "global_aether_river_placed");



        public static final ResourceKey<PlacedFeature> SEA_URCHIN_PLACED_KEY = registerKey("sea_urchin_placed");
        public static final ResourceKey<PlacedFeature> BENTHIC_OCEAN_PLACED_KEY = registerKey("benthic_ocean_placed");
        public static final ResourceKey<PlacedFeature> SILENT_OCEAN_FLORA_PLACED_KEY = registerKey("silent_ocean_flora_placed");
        public static final ResourceKey<PlacedFeature> BEACH_MANGROVE_PLACED_KEY = registerKey("beach_mangrove_placed");
        public static final ResourceKey<PlacedFeature> BEACH_UNDERWATER_REEF_PLACED_KEY = registerKey("beach_underwater_reef_placed");
        public static final ResourceKey<PlacedFeature> ELDER_VALLEY_PLACED_KEY = registerKey("elder_valley_placed");

        // Vile Plains & Vile Caves
        public static final ResourceKey<PlacedFeature> VILE_PLAINS_COMPLEX_PLACED_KEY = registerKey("vile_plains_complex_placed");
        public static final ResourceKey<PlacedFeature> VILE_PLAINS_GRASS_PATCH_PLACED_KEY = registerKey("vile_plains_grass_patch_placed");

        // here will be the Features be defined and later turned into json files
        public static void bootstrap(BootstrapContext<PlacedFeature> context) {
                var configuredFeatures = context.lookup(Registries.CONFIGURED_FEATURE);

                Holder.Reference<ConfiguredFeature<?, ?>> configuredGeode = context
                                .lookup(Registries.CONFIGURED_FEATURE)
                                .getOrThrow(ModConfiguredFeatures.OVERWORLD_MANA_GEODE_KEY);
                List geodeModifier = List.of(
                                RarityFilter.onAverageOnceEvery(48), // 1 in 24 chunks (like a normal geode)
                                InSquarePlacement.spread(), // "in_square" (scatters the attempts within the chunk area)
                                HeightRangePlacement.uniform(aboveBottom(6), absolute(30)) // min and max heights where
                                                                                           // the geode will
                                                                                           // generate
                );

                register(context, OVERWORLD_MANA_GEODE_PLACED_KEY, configuredGeode, geodeModifier);

                var configuredElderTree = configuredFeatures.getOrThrow(ModConfiguredFeatures.ELDER_TREE_KEY);
                List<PlacementModifier> elderTreeModifiers = List.of(
                                CountPlacement.of(2),
                                InSquarePlacement.spread(),
                                HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
                                BiomeFilter.biome());
                register(context, ELDER_TREE_PLACED_KEY, configuredElderTree, elderTreeModifiers);

                var configuredElderPineTree = configuredFeatures.getOrThrow(ModConfiguredFeatures.ELDER_PINE_TREE_KEY);
                List<PlacementModifier> elderPineModifiers = List.of(
                                CountPlacement.of(4),
                                InSquarePlacement.spread(),
                                HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
                                BiomeFilter.biome());
                register(context, ELDER_PINE_TREE_PLACED_KEY, configuredElderPineTree, elderPineModifiers);

                register(context, ELDER_PINE_DENSE_PLACED_KEY, configuredElderPineTree, List.of(
                                CountPlacement.of(3), // Balanced dense forest density: lush canopy with clear player paths
                                InSquarePlacement.spread(),
                                HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
                                BiomeFilter.biome()));

                register(context, ELDER_PINE_SPARSE_PLACED_KEY, configuredElderPineTree, List.of(
                                RarityFilter.onAverageOnceEvery(7), // Sparse solitary pines in open meadow fields
                                InSquarePlacement.spread(),
                                HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
                                BiomeFilter.biome()));

                var configuredHighlandsBoulder = configuredFeatures.getOrThrow(ModConfiguredFeatures.HIGHLANDS_BOULDER_KEY);
                register(context, HIGHLANDS_BOULDER_PLACED_KEY, configuredHighlandsBoulder, List.of(
                                CountPlacement.of(1),
                                RarityFilter.onAverageOnceEvery(10),
                                InSquarePlacement.spread(),
                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                BiomeFilter.biome()));

                var configuredMeadowFlowers = configuredFeatures.getOrThrow(ModConfiguredFeatures.HIGHLANDS_MEADOW_FLOWERS_KEY);
                register(context, HIGHLANDS_MEADOW_FLOWERS_PLACED_KEY, configuredMeadowFlowers, List.of(
                                RarityFilter.onAverageOnceEvery(2),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));

                var configuredPowderSnow = configuredFeatures.getOrThrow(ModConfiguredFeatures.HIGHLAND_SUMMIT_POWDER_SNOW_KEY);
                register(context, HIGHLAND_SUMMIT_POWDER_SNOW_PLACED_KEY, configuredPowderSnow, List.of(
                                CountPlacement.of(2),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                var configuredHighlandsGrass = configuredFeatures.getOrThrow(ModConfiguredFeatures.HIGHLANDS_GRASS_PATCH_KEY);
                register(context, HIGHLANDS_GRASS_PATCH_PLACED_KEY, configuredHighlandsGrass, List.of(
                                CountPlacement.of(7),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                var configuredFallenLogs = configuredFeatures.getOrThrow(ModConfiguredFeatures.FALLEN_LOGS_KEY);
                register(context, FALLEN_LOGS_PLACED_KEY, configuredFallenLogs, List.of(
                                RarityFilter.onAverageOnceEvery(32), // Made very rare
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                var configuredFallenPineLogs = configuredFeatures.getOrThrow(ModConfiguredFeatures.FALLEN_PINE_LOGS_KEY);
                register(context, FALLEN_PINE_LOGS_PLACED_KEY, configuredFallenPineLogs, List.of(
                                RarityFilter.onAverageOnceEvery(24),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                var configuredLeafPile = configuredFeatures.getOrThrow(ModConfiguredFeatures.LEAF_PILE_KEY);
                register(context, LEAF_PILE_PATCH_PLACED_KEY, configuredLeafPile, List.of(
                                CountPlacement.of(2), // Reduced count
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                // Scarlet tree - sparser than elder trees
                var configuredScarletTree = configuredFeatures.getOrThrow(ModConfiguredFeatures.SCARLET_TREE_KEY);
                List<PlacementModifier> scarletTreeModifiers = List.of(
                                CountPlacement.of(1), // Sparser than elder trees
                                InSquarePlacement.spread(),
                                HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
                                BiomeFilter.biome());
                register(context, SCARLET_TREE_PLACED_KEY, configuredScarletTree, scarletTreeModifiers);

                // Scarlet Boulder (Plains)
                var configuredScarletBoulder = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.SCARLET_BOULDER_KEY);
                List<PlacementModifier> scarletBoulderModifiers = List.of(
                                CountPlacement.of(1),
                                RarityFilter.onAverageOnceEvery(60), // Rare generation
                                InSquarePlacement.spread(),
                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                BiomeFilter.biome()); // Land on ground/under water
                register(context, SCARLET_BOULDER_PLACED_KEY, configuredScarletBoulder, scarletBoulderModifiers);

                // Golden Desert Feature Placements
                var configuredEpochTreeBarren = configuredFeatures.getOrThrow(ModConfiguredFeatures.EPOCH_TREE_KEY);
                register(context, EPOCH_TREE_BARREN_PLACED_KEY, configuredEpochTreeBarren, List.of(
                                RarityFilter.onAverageOnceEvery(5),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));

                var configuredEpochTreeFruitful = configuredFeatures.getOrThrow(ModConfiguredFeatures.EPOCH_TREE_FRUITFUL_KEY);
                register(context, EPOCH_TREE_FRUITFUL_PLACED_KEY, configuredEpochTreeFruitful, List.of(
                                RarityFilter.onAverageOnceEvery(30),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));

                var configuredMyriadCactus = configuredFeatures.getOrThrow(ModConfiguredFeatures.MYRIAD_CACTUS_KEY);
                register(context, MYRIAD_CACTUS_PLACED_KEY, configuredMyriadCactus, List.of(
                                RarityFilter.onAverageOnceEvery(3),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));

                var configuredOasis = configuredFeatures.getOrThrow(ModConfiguredFeatures.OASIS_KEY);
                register(context, OASIS_PLACED_KEY, configuredOasis, List.of(
                                RarityFilter.onAverageOnceEvery(20),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));

                var configuredQuicksand = configuredFeatures.getOrThrow(ModConfiguredFeatures.QUICKSAND_POND_KEY);
                register(context, QUICKSAND_POND_PLACED_KEY, configuredQuicksand, List.of(
                                RarityFilter.onAverageOnceEvery(100),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));
                                
                var configuredWarGrave = configuredFeatures.getOrThrow(ModConfiguredFeatures.WAR_GRAVE_KEY);
                register(context, WAR_GRAVE_PLACED_KEY, configuredWarGrave, List.of(
                                RarityFilter.onAverageOnceEvery(350),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));

                // Scarlet Vegetation Placements

                // Grass Patch - very common
                var configuredScarletGrass = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.SCARLET_GRASS_PATCH_KEY);
                register(context, SCARLET_GRASS_PATCH_PLACED_KEY, configuredScarletGrass, List.of(
                                CountPlacement.of(16),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                var configuredElderwoodsGrass = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.ELDERWOODS_GRASS_PATCH_KEY);
                register(context, ELDERWOODS_GRASS_PATCH_PLACED_KEY, configuredElderwoodsGrass, List.of(
                                CountPlacement.of(12),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                // Tooth Leaves Patch - scattered
                var configuredScarletToothLeaves = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.SCARLET_TOOTH_LEAVES_PATCH_KEY);
                register(context, SCARLET_TOOTH_LEAVES_PATCH_PLACED_KEY, configuredScarletToothLeaves, List.of(
                                RarityFilter.onAverageOnceEvery(4),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                // Star Herb Patch - scattered
                var configuredStarHerb = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.STAR_HERB_PATCH_KEY);
                register(context, STAR_HERB_PATCH_PLACED_KEY, configuredStarHerb, List.of(
                                RarityFilter.onAverageOnceEvery(8),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                // Scarlet Passion Flower - rare on upper high dirt/grass patches of Scarlet Karst
                var configuredScarletPassionFlower = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.SCARLET_PASSION_FLOWER_KEY);
                register(context, SCARLET_PASSION_FLOWER_PLACED_KEY, configuredScarletPassionFlower, List.of(
                                RarityFilter.onAverageOnceEvery(4),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));

                // Abscess Caves decoration (samples deep underground all the way up to surface breaches)
                var configuredAbscessDecor = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.ABSCESS_CAVE_DECORATION_KEY);
                register(context, ABSCESS_CAVE_DECORATION_PLACED_KEY, configuredAbscessDecor, List.of(
                                CountPlacement.of(4),
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(
                                                net.minecraft.world.level.levelgen.VerticalAnchor.absolute(-84),
                                                net.minecraft.world.level.levelgen.VerticalAnchor.absolute(118)),
                                BiomeFilter.biome()));

                // Grotesque Trees (~9 blocks tall: Bone Block stems, Blood Sludge leaves, Membrane/Pus Vein vines)
                // Generates strictly where Abscess Caves open directly onto the surface!
                var configuredGrotesqueTree = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.GROTESQUE_TREE_KEY);
                register(context, GROTESQUE_TREE_PLACED_KEY, configuredGrotesqueTree, List.of(
                                CountPlacement.of(5),
                                InSquarePlacement.spread(),
                                net.minecraft.world.level.levelgen.placement.HeightmapPlacement
                                                .onHeightmap(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG),
                                BiomeFilter.biome()));

                // Scarlet Lily Patch - only on water
                // Note: The configured feature uses random patch, which tries to place on
                // surface.
                // We need to ensure it only places if there is water.
                // The BlockPredicate in configured feature should handle "only when empty" but
                // for lilies we want "only when water".
                // Actually, the block itself (ScarletLilyBlock) checks for water in canSurvive.
                // But we need to place it ON the water surface.

                var configuredScarletLily = configuredFeatures.getOrThrow(ModConfiguredFeatures.SCARLET_LILY_PATCH_KEY);
                register(context, SCARLET_LILY_PATCH_PLACED_KEY, configuredScarletLily, List.of(
                                CountPlacement.of(2), // 2 attempts per chunk
                                InSquarePlacement.spread(),
                                // Place on water surface (WORLD_SURFACE_WG gives the highest non-air block,
                                // which includes water)
                                // But we want to place it *in* the water block (top of water).
                                // HEIGHTMAP_WORLD_SURFACE gives the top of water if fluid is present.
                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                BiomeFilter.biome()));



                // Dripstone Clusters (underground)
                var configuredElderwoodsDripstone = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.ELDERWOODS_DRIPSTONE_CLUSTER_KEY);
                register(context, ELDERWOODS_DRIPSTONE_CLUSTER_PLACED_KEY, configuredElderwoodsDripstone, List.of(
                                CountPlacement.of(4), // Reduced from 16 (rarer)
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(aboveBottom(12), absolute(60)),
                                BiomeFilter.biome()));

                var configuredScarletDripstone = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.SCARLET_DRIPSTONE_CLUSTER_KEY);
                register(context, SCARLET_DRIPSTONE_CLUSTER_PLACED_KEY, configuredScarletDripstone, List.of(
                                CountPlacement.of(4), // Reduced from 20 (rarer)
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(aboveBottom(12), absolute(60)),
                                BiomeFilter.biome()));

                var configuredJadeOre = configuredFeatures.getOrThrow(ModConfiguredFeatures.JADE_ORE_KEY);
                register(context, JADE_ORE_PLACED_KEY, configuredJadeOre, List.of(
                                CountPlacement.of(16),
                                InSquarePlacement.spread(),
                                HeightRangePlacement.triangle(aboveBottom(-16), absolute(112)),
                                BiomeFilter.biome()));

                var configuredDragonIronOre = configuredFeatures.getOrThrow(ModConfiguredFeatures.DRAGON_IRON_ORE_KEY);
                register(context, DRAGON_IRON_ORE_PLACED_KEY, configuredDragonIronOre, List.of(
                                CountPlacement.of(4),
                                InSquarePlacement.spread(),
                                HeightRangePlacement.triangle(aboveBottom(-64), absolute(16)),
                                BiomeFilter.biome()));

                // ── Elysian Abyss Placed Features ─────────────────────────────────────────
                var configuredStoneMushroom = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.ELYSIAN_STONE_MUSHROOM_KEY);
                register(context, ELYSIAN_STONE_MUSHROOM_PLACED_KEY, configuredStoneMushroom, List.of(
                                CountPlacement.of(2), // Increased from sparse 25% chance to 2 guaranteed attempts per
                                                      // chunk
                                InSquarePlacement.spread(),
                                // Constrained to cave volume: floor is Y=-115, ceiling starts ~Y=-55
                                HeightRangePlacement.uniform(absolute(-120), absolute(-80)),
                                BiomeFilter.biome()));

                var configuredBloodCap = configuredFeatures.getOrThrow(ModConfiguredFeatures.BLOOD_CAP_KEY);
                register(context, BLOOD_CAP_PLACED_KEY, configuredBloodCap, List.of(
                                CountPlacement.of(3),
                                InSquarePlacement.spread(),
                                PlacementUtils.HEIGHTMAP,
                                BiomeFilter.biome()));

                var configuredGlowlings = configuredFeatures.getOrThrow(ModConfiguredFeatures.GLOWLINGS_KEY);
                register(context, GLOWLINGS_PLACED_KEY, configuredGlowlings, List.of(
                                CountPlacement.of(20),
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(absolute(-64), absolute(64)),
                                EnvironmentScanPlacement.scanningFor(net.minecraft.core.Direction.DOWN, net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate.solid(), net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate.ONLY_IN_AIR_PREDICATE, 12),
                                BiomeFilter.biome()));

                var configuredPillar = configuredFeatures.getOrThrow(ModConfiguredFeatures.ELYSIAN_ABYSS_PILLAR_KEY);
                register(context, ELYSIAN_ABYSS_PILLAR_PLACED_KEY, configuredPillar, List.of(
                                RarityFilter.onAverageOnceEvery(35), // Extremely rare placement to ensure only 2-4
                                                                     // pillars per massive cavern
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(absolute(-120), absolute(-80)),
                                BiomeFilter.biome()));

                var configuredElysianTree = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.ELYSIAN_ABYSS_CROWN_TREE_KEY);
                register(context, ELYSIAN_ABYSS_CROWN_TREE_PLACED_KEY, configuredElysianTree, List.of(
                                CountPlacement.of(3),
                                InSquarePlacement.spread(),
                                // Expand range to catch all ceilings vertically (-120 to +30)
                                HeightRangePlacement.uniform(absolute(-120), absolute(30)),
                                BiomeFilter.biome()));

                // Floor moss: scattered at cave-floor elevations, no heightmap (underground)
                var configuredMoss = configuredFeatures.getOrThrow(ModConfiguredFeatures.ELYSIAN_FLOOR_MOSS_KEY);
                register(context, ELYSIAN_FLOOR_MOSS_PLACED_KEY, configuredMoss, List.of(
                                CountPlacement.of(5),
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(absolute(-120), absolute(-70)),
                                BiomeFilter.biome()));

                // Glow lichen: full cave height, multi-surface
                var configuredLichen = configuredFeatures.getOrThrow(ModConfiguredFeatures.ELYSIAN_LICHEN_KEY);
                register(context, ELYSIAN_LICHEN_PLACED_KEY, configuredLichen, List.of(
                                CountPlacement.of(3),
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(absolute(-120), absolute(-30)),
                                BiomeFilter.biome()));

                // Floor Spikes
                var configuredFloorSpike = configuredFeatures.getOrThrow(ModConfiguredFeatures.ELYSIAN_FLOOR_SPIKE_KEY);
                register(context, ELYSIAN_FLOOR_SPIKE_PLACED_KEY, configuredFloorSpike, List.of(
                                CountPlacement.of(4), // Scatter sparsely to prevent overcrowding
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(absolute(-120), absolute(30)),
                                BiomeFilter.biome()));

                // Ceiling Spikes
                var configuredCeilingSpike = configuredFeatures
                                .getOrThrow(ModConfiguredFeatures.ELYSIAN_CEILING_SPIKE_KEY);
                register(context, ELYSIAN_CEILING_SPIKE_PLACED_KEY, configuredCeilingSpike, List.of(
                                CountPlacement.of(4), // Scatter sparsely to prevent overcrowding
                                InSquarePlacement.spread(),
                                HeightRangePlacement.uniform(absolute(-120), absolute(30)),
                                BiomeFilter.biome()));

                // Global Deep Aether Rivers
                register(context, GLOBAL_AETHER_RIVER_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.GLOBAL_AETHER_RIVER_KEY),
                                List.of());

                register(context, SEA_URCHIN_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.SEA_URCHIN_KEY),
                                List.of(
                                                CountPlacement.of(2),
                                                InSquarePlacement.spread(),
                                                HeightRangePlacement.uniform(absolute(-120), absolute(40)),
                                                BiomeFilter.biome()));

                register(context, BENTHIC_OCEAN_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.BENTHIC_OCEAN_KEY),
                                List.of(
                                                CountPlacement.of(8),
                                                InSquarePlacement.spread(),
                                                HeightRangePlacement.uniform(absolute(-120), absolute(20)),
                                                BiomeFilter.biome()));

                register(context, SILENT_OCEAN_FLORA_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.SILENT_OCEAN_FLORA_KEY),
                                List.of(
                                                CountPlacement.of(10),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                                BiomeFilter.biome()));

                register(context, BEACH_MANGROVE_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.BEACH_MANGROVE_SWAMP_KEY),
                                List.of(
                                                CountPlacement.of(8),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                                BiomeFilter.biome()));

                register(context, BEACH_UNDERWATER_REEF_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.BEACH_UNDERWATER_REEF_KEY),
                                List.of(
                                                CountPlacement.of(6),
                                                InSquarePlacement.spread(),
                                                HeightRangePlacement.uniform(absolute(30), absolute(71)),
                                                BiomeFilter.biome()));

                register(context, ELDER_VALLEY_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.ELDER_VALLEY_KEY),
                                List.of(
                                                CountPlacement.of(8),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                                BiomeFilter.biome()));

                register(context, CALICHE_BOULDER_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.CALICHE_BOULDER_KEY),
                                List.of(
                                                RarityFilter.onAverageOnceEvery(3),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                                BiomeFilter.biome()));

                register(context, GOLDEN_SAVANNA_GRASS_PATCH_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.GOLDEN_SAVANNA_GRASS_PATCH_KEY),
                                List.of(
                                                CountPlacement.of(8),
                                                InSquarePlacement.spread(),
                                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                                BiomeFilter.biome()));

                register(context, GOLDEN_SAVANNA_TALL_GRASS_PATCH_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.GOLDEN_SAVANNA_TALL_GRASS_PATCH_KEY),
                                List.of(
                                                CountPlacement.of(3),
                                                InSquarePlacement.spread(),
                                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                                BiomeFilter.biome()));

                register(context, SAVANNA_EPOCH_TREE_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.EPOCH_TREE_KEY),
                                List.of(
                                                RarityFilter.onAverageOnceEvery(2),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
                                                BiomeFilter.biome()));

                register(context, SCARLET_KARST_SPIRE_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.SCARLET_KARST_SPIRE_KEY),
                                List.of(
                                                CountPlacement.of(2),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                                BiomeFilter.biome()));

                register(context, SCARLET_KARST_POND_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.SCARLET_KARST_POND_KEY),
                                List.of(
                                                RarityFilter.onAverageOnceEvery(6),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                                BiomeFilter.biome()));

                register(context, SCARLET_KARST_SPRING_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.SCARLET_KARST_SPRING_KEY),
                                List.of(
                                                CountPlacement.of(2),
                                                InSquarePlacement.spread(),
                                                HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR_WG),
                                                BiomeFilter.biome()));

                // Vile Plains & Vile Caves: deterministic per-chunk complex (craters, floating islands,
                // Outpost Ruins on largest islands, twisting Vile Vines & stone-only cave islands)
                register(context, VILE_PLAINS_COMPLEX_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.VILE_PLAINS_COMPLEX_KEY),
                                List.of(CountPlacement.of(1)));

                register(context, VILE_PLAINS_GRASS_PATCH_PLACED_KEY,
                                configuredFeatures.getOrThrow(ModConfiguredFeatures.VILE_PLAINS_GRASS_PATCH_KEY),
                                List.of(
                                                CountPlacement.of(7),
                                                InSquarePlacement.spread(),
                                                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                                                BiomeFilter.biome()));
        }

        private static ResourceKey<PlacedFeature> registerKey(String name) {
                return ResourceKey.create(Registries.PLACED_FEATURE,
                                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, name));
        }

        private static void register(BootstrapContext<PlacedFeature> context, ResourceKey<PlacedFeature> key,
                        Holder<ConfiguredFeature<?, ?>> configuration, List<PlacementModifier> modifiers) {
                context.register(key, new PlacedFeature(configuration, List.copyOf(modifiers)));
        }
}