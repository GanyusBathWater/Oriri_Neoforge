package net.ganyusbathwater.oririmod.block;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.custom.*;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.worldgen.tree.ModTreeGrowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.ganyusbathwater.oririmod.block.custom.AbyssCrownSaplingBlock;
import net.ganyusbathwater.oririmod.block.custom.TeleporterBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.ganyusbathwater.oririmod.util.ModWoodTypes;
import net.minecraft.world.level.block.IronBarsBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import java.util.function.Supplier;

public class ModBlocks {

        public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(OririMod.MOD_ID);

        public static final DeferredBlock<Block> BLOOD_SLUDGE = registerBlock("blood_sludge",
                        () -> new SlimeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SLIME_BLOCK)));

        public static final DeferredBlock<Block> PUS_SLUDGE = registerBlock("pus_sludge",
                        () -> new SlimeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SLIME_BLOCK)));

        public static final DeferredBlock<Block> ELDERBUSH_BLOCK = registerBlock("elderbush_block",
                        () -> new ElderBerryBush(BlockBehaviour.Properties.of().noOcclusion()
                                        .sound(SoundType.GRASS).isViewBlocking((s, g, p) -> false)));

        public static final DeferredBlock<Block> MAGIC_BARRIER_BLOCK = registerBlock("magic_barrier_block",
                        () -> new MagicBarrierBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion()
                                        .sound(SoundType.AMETHYST).isViewBlocking((s, g, p) -> false)));

        public static final DeferredBlock<Block> MAGIC_BARRIER_CORE_BLOCK = registerBlock("magic_barrier_core_block",
                        () -> new MagicBarrierCoreBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion()
                                        .sound(SoundType.AMETHYST).isViewBlocking((s, g, p) -> false)));

        public static final DeferredBlock<Block> MANA_CRYSTAL_CLUSTER = registerBlock("mana_crystal_cluster",
                        () -> new AmethystClusterBlock(7, 3,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER)));

        public static final DeferredBlock<Block> MANA_CRYSTAL_BLOCK = registerBlock("mana_crystal_block",
                        () -> new AmethystBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                                        .strength(1.5f, 1.5f)));

        public static final DeferredBlock<Block> ELDER_LOG_BLOCK = registerBlock("elder_log_block",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)));

        public static final DeferredBlock<Block> CRACKED_ELDER_LOG_BLOCK = registerBlock("cracked_elder_log_block",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)));

        public static final DeferredBlock<Block> ELDER_PLANKS = registerBlock("elder_planks",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));

        public static final DeferredBlock<StairBlock> ELDER_STAIRS = registerBlock("elder_stairs",
                        () -> new StairBlock(ModBlocks.ELDER_PLANKS.get().defaultBlockState(),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_STAIRS)));

        public static final DeferredBlock<SlabBlock> ELDER_SLAB = registerBlock("elder_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SLAB)));

        public static final DeferredBlock<FenceBlock> ELDER_FENCE = registerBlock("elder_fence",
                        () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE)));

        public static final DeferredBlock<FenceGateBlock> ELDER_GATE = registerBlock("elder_gate",
                        () -> new FenceGateBlock(ModWoodTypes.ELDER_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE)));

        public static final DeferredBlock<DoorBlock> ELDER_DOOR = registerBlock("elder_door",
                        () -> new DoorBlock(ModWoodTypes.ELDER_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR)));

        public static final DeferredBlock<TrapDoorBlock> ELDER_TRAPDOOR = registerBlock("elder_trapdoor",
                        () -> new TrapDoorBlock(ModWoodTypes.ELDER_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR)));

        public static final DeferredBlock<Block> STRIPPED_ELDER_LOG_BLOCK = registerBlock("stripped_elder_log_block",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_LOG)));

        public static final DeferredBlock<Block> ELDER_STEM_BLOCK = registerBlock("elder_stem_block",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WOOD)));

        public static final DeferredBlock<Block> STRIPPED_ELDER_STEM_BLOCK = registerBlock("stripped_elder_stem_block",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD)));

        public static final DeferredBlock<Block> ELDER_LEAVES_FLOWERING = registerBlock("elder_leaves_flowering",
                        () -> new ElderLeavesFloweringBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.FLOWERING_AZALEA_LEAVES)));

        public static final DeferredBlock<Block> ELDER_SPORE_BLOSSOM = registerBlock("elder_spore_blossom",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ElderSporeBlossomBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SPORE_BLOSSOM)));

        public static final DeferredBlock<Block> ELDER_LEAVES = registerBlock("elder_leaves",
                        () -> new ElderLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AZALEA_LEAVES)));

        public static final DeferredBlock<Block> ELDER_SAPLING = registerBlock("elder_sapling",
                        () -> new SaplingBlock(ModTreeGrowers.ELDER_TREE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));

        public static final DeferredBlock<Block> POTTED_ELDER_SAPLING = registerPottedBlock("potted_elder_sapling",
                        ELDER_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_ELDER_SAPLING = registerBlock("upgraded_elder_sapling",
                        () -> new UpgradedSaplingBlock(ModTreeGrowers.ELDER_TREE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));

        public static final DeferredBlock<Block> POTTED_UPGRADED_ELDER_SAPLING = registerPottedBlock(
                        "potted_upgraded_elder_sapling", UPGRADED_ELDER_SAPLING);

        // ===== SCARLET STONE VARIANTS =====
        public static final DeferredBlock<Block> SCARLET_STONE = registerBlock("scarlet_stone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));

        public static final DeferredBlock<Block> COBBLED_SCARLET_DEEPSLATE = registerBlock("cobbled_scarlet_deepslate",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLED_DEEPSLATE)));

        public static final DeferredBlock<Block> SMOOTH_SCARLET_STONE = registerBlock("smooth_scarlet_stone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.SMOOTH_STONE)));

        public static final DeferredBlock<SlabBlock> SMOOTH_SCARLET_STONE_SLAB = registerBlock(
                        "smooth_scarlet_stone_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SMOOTH_STONE_SLAB)));

        public static final DeferredBlock<Block> SCARLET_STONE_BRICKS = registerBlock("scarlet_stone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICKS)));

        public static final DeferredBlock<Block> CHISELED_SCARLET_STONE_BRICKS = registerBlock(
                        "chiseled_scarlet_stone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_STONE_BRICKS)));

        public static final DeferredBlock<Block> CRACKED_SCARLET_STONE_BRICKS = registerBlock(
                        "cracked_scarlet_stone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CRACKED_STONE_BRICKS)));

        public static final DeferredBlock<Block> MOSSY_SCARLET_STONE_BRICKS = registerBlock(
                        "mossy_scarlet_stone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICKS)));

        // ===== SCARLET DEEPSLATE VARIANTS =====
        public static final DeferredBlock<Block> SCARLET_DEEPSLATE = registerBlock("scarlet_deepslate",
                        () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)));

        public static final DeferredBlock<Block> POLISHED_SCARLET_DEEPSLATE = registerBlock(
                        "polished_scarlet_deepslate",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_DEEPSLATE)));

        public static final DeferredBlock<Block> CHISELED_SCARLET_DEEPSLATE = registerBlock(
                        "chiseled_scarlet_deepslate",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_DEEPSLATE)));

        public static final DeferredBlock<Block> SCARLET_DEEPSLATE_BRICKS = registerBlock("scarlet_deepslate_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICKS)));

        public static final DeferredBlock<Block> CRACKED_SCARLET_DEEPSLATE_BRICKS = registerBlock(
                        "cracked_scarlet_deepslate_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CRACKED_DEEPSLATE_BRICKS)));

        public static final DeferredBlock<Block> SCARLET_DEEPSLATE_TILES = registerBlock("scarlet_deepslate_tiles",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILES)));

        public static final DeferredBlock<Block> CRACKED_SCARLET_DEEPSLATE_TILES = registerBlock(
                        "cracked_scarlet_deepslate_tiles",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CRACKED_DEEPSLATE_TILES)));

        // ===== NEW SCARLET STONE VARIANTS =====
        public static final DeferredBlock<Block> SCARLET_COBBLESTONE = registerBlock("scarlet_cobblestone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE)));
        public static final DeferredBlock<StairBlock> SCARLET_COBBLESTONE_STAIRS = registerBlock("scarlet_cobblestone_stairs",
                        () -> new StairBlock(ModBlocks.SCARLET_COBBLESTONE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE_STAIRS)));
        public static final DeferredBlock<SlabBlock> SCARLET_COBBLESTONE_SLAB = registerBlock("scarlet_cobblestone_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE_SLAB)));
        public static final DeferredBlock<WallBlock> SCARLET_COBBLESTONE_WALL = registerBlock("scarlet_cobblestone_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE_WALL)));

        public static final DeferredBlock<Block> MOSSY_SCARLET_COBBLESTONE = registerBlock("mossy_scarlet_cobblestone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_COBBLESTONE)));
        public static final DeferredBlock<StairBlock> MOSSY_SCARLET_COBBLESTONE_STAIRS = registerBlock("mossy_scarlet_cobblestone_stairs",
                        () -> new StairBlock(ModBlocks.MOSSY_SCARLET_COBBLESTONE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_COBBLESTONE_STAIRS)));
        public static final DeferredBlock<SlabBlock> MOSSY_SCARLET_COBBLESTONE_SLAB = registerBlock("mossy_scarlet_cobblestone_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_COBBLESTONE_SLAB)));
        public static final DeferredBlock<WallBlock> MOSSY_SCARLET_COBBLESTONE_WALL = registerBlock("mossy_scarlet_cobblestone_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_COBBLESTONE_WALL)));

        public static final DeferredBlock<StairBlock> SCARLET_STONE_STAIRS = registerBlock("scarlet_stone_stairs",
                        () -> new StairBlock(ModBlocks.SCARLET_STONE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_STAIRS)));
        public static final DeferredBlock<SlabBlock> SCARLET_STONE_SLAB = registerBlock("scarlet_stone_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_SLAB)));
        public static final DeferredBlock<PressurePlateBlock> SCARLET_STONE_PRESSURE_PLATE = registerBlock("scarlet_stone_pressure_plate",
                        () -> new PressurePlateBlock(BlockSetType.STONE, BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_PRESSURE_PLATE)));
        public static final DeferredBlock<ButtonBlock> SCARLET_STONE_BUTTON = registerBlock("scarlet_stone_button",
                        () -> new ButtonBlock(BlockSetType.STONE, 20, BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BUTTON)));

        public static final DeferredBlock<StairBlock> SCARLET_STONE_BRICK_STAIRS = registerBlock("scarlet_stone_brick_stairs",
                        () -> new StairBlock(ModBlocks.SCARLET_STONE_BRICKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_STAIRS)));
        public static final DeferredBlock<SlabBlock> SCARLET_STONE_BRICK_SLAB = registerBlock("scarlet_stone_brick_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_SLAB)));
        public static final DeferredBlock<WallBlock> SCARLET_STONE_BRICK_WALL = registerBlock("scarlet_stone_brick_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_WALL)));

        public static final DeferredBlock<StairBlock> MOSSY_SCARLET_STONE_BRICK_STAIRS = registerBlock("mossy_scarlet_stone_brick_stairs",
                        () -> new StairBlock(ModBlocks.MOSSY_SCARLET_STONE_BRICKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICK_STAIRS)));
        public static final DeferredBlock<SlabBlock> MOSSY_SCARLET_STONE_BRICK_SLAB = registerBlock("mossy_scarlet_stone_brick_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICK_SLAB)));
        public static final DeferredBlock<WallBlock> MOSSY_SCARLET_STONE_BRICK_WALL = registerBlock("mossy_scarlet_stone_brick_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICK_WALL)));

        public static final DeferredBlock<StairBlock> COBBLED_SCARLET_DEEPSLATE_STAIRS = registerBlock("cobbled_scarlet_deepslate_stairs",
                        () -> new StairBlock(ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLED_DEEPSLATE_STAIRS)));
        public static final DeferredBlock<SlabBlock> COBBLED_SCARLET_DEEPSLATE_SLAB = registerBlock("cobbled_scarlet_deepslate_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLED_DEEPSLATE_SLAB)));
        public static final DeferredBlock<WallBlock> COBBLED_SCARLET_DEEPSLATE_WALL = registerBlock("cobbled_scarlet_deepslate_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLED_DEEPSLATE_WALL)));

        public static final DeferredBlock<StairBlock> POLISHED_SCARLET_DEEPSLATE_STAIRS = registerBlock("polished_scarlet_deepslate_stairs",
                        () -> new StairBlock(ModBlocks.POLISHED_SCARLET_DEEPSLATE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_DEEPSLATE_STAIRS)));
        public static final DeferredBlock<SlabBlock> POLISHED_SCARLET_DEEPSLATE_SLAB = registerBlock("polished_scarlet_deepslate_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_DEEPSLATE_SLAB)));
        public static final DeferredBlock<WallBlock> POLISHED_SCARLET_DEEPSLATE_WALL = registerBlock("polished_scarlet_deepslate_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_DEEPSLATE_WALL)));

        public static final DeferredBlock<StairBlock> SCARLET_DEEPSLATE_STAIRS = registerBlock("scarlet_deepslate_stairs",
                        () -> new StairBlock(ModBlocks.SCARLET_DEEPSLATE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)));
        public static final DeferredBlock<SlabBlock> SCARLET_DEEPSLATE_SLAB = registerBlock("scarlet_deepslate_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)));
        public static final DeferredBlock<WallBlock> SCARLET_DEEPSLATE_WALL = registerBlock("scarlet_deepslate_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)));

        public static final DeferredBlock<StairBlock> SCARLET_DEEPSLATE_BRICK_STAIRS = registerBlock("scarlet_deepslate_brick_stairs",
                        () -> new StairBlock(ModBlocks.SCARLET_DEEPSLATE_BRICKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICK_STAIRS)));
        public static final DeferredBlock<SlabBlock> SCARLET_DEEPSLATE_BRICK_SLAB = registerBlock("scarlet_deepslate_brick_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICK_SLAB)));
        public static final DeferredBlock<WallBlock> SCARLET_DEEPSLATE_BRICK_WALL = registerBlock("scarlet_deepslate_brick_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICK_WALL)));

        public static final DeferredBlock<StairBlock> SCARLET_DEEPSLATE_TILE_STAIRS = registerBlock("scarlet_deepslate_tile_stairs",
                        () -> new StairBlock(ModBlocks.SCARLET_DEEPSLATE_TILES.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILE_STAIRS)));
        public static final DeferredBlock<SlabBlock> SCARLET_DEEPSLATE_TILE_SLAB = registerBlock("scarlet_deepslate_tile_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILE_SLAB)));
        public static final DeferredBlock<WallBlock> SCARLET_DEEPSLATE_TILE_WALL = registerBlock("scarlet_deepslate_tile_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILE_WALL)));

        // ===== SCARLET WOOD TYPES =====
        public static final DeferredBlock<Block> SCARLET_LOG = registerBlock("scarlet_log",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)));

        public static final DeferredBlock<Block> STRIPPED_SCARLET_LOG = registerBlock("stripped_scarlet_log",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_LOG)));

        public static final DeferredBlock<Block> SCARLET_PLANKS = registerBlock("scarlet_planks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));

        public static final DeferredBlock<StairBlock> SCARLET_STAIRS = registerBlock("scarlet_stairs",
                        () -> new StairBlock(ModBlocks.SCARLET_PLANKS.get().defaultBlockState(),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_STAIRS)));

        public static final DeferredBlock<SlabBlock> SCARLET_SLAB = registerBlock("scarlet_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SLAB)));

        public static final DeferredBlock<FenceBlock> SCARLET_FENCE = registerBlock("scarlet_fence",
                        () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE)));

        public static final DeferredBlock<FenceGateBlock> SCARLET_GATE = registerBlock("scarlet_gate",
                        () -> new FenceGateBlock(ModWoodTypes.SCARLET_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE)));

        public static final DeferredBlock<DoorBlock> SCARLET_DOOR = registerBlock("scarlet_door",
                        () -> new DoorBlock(ModWoodTypes.SCARLET_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR)));

        public static final DeferredBlock<TrapDoorBlock> SCARLET_TRAPDOOR = registerBlock("scarlet_trapdoor",
                        () -> new TrapDoorBlock(ModWoodTypes.SCARLET_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR)));

        public static final DeferredBlock<Block> SCARLET_SAPLING = registerBlock("scarlet_sapling",
                        () -> new SaplingBlock(ModTreeGrowers.SCARLET_TREE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));

        public static final DeferredBlock<Block> POTTED_SCARLET_SAPLING = registerPottedBlock("potted_scarlet_sapling",
                        SCARLET_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_SCARLET_SAPLING = registerBlock("upgraded_scarlet_sapling",
                        () -> new UpgradedSaplingBlock(ModTreeGrowers.SCARLET_TREE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));

        public static final DeferredBlock<Block> POTTED_UPGRADED_SCARLET_SAPLING = registerPottedBlock(
                        "potted_upgraded_scarlet_sapling", UPGRADED_SCARLET_SAPLING);

        // ===== SCARLET VEGETATION =====
        public static final DeferredBlock<Block> SCARLET_LEAVES = registerBlock("scarlet_leaves",
                        () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)));

        public static final DeferredBlock<Block> SCARLET_MOSS = registerBlock("scarlet_moss",
                        () -> new MossBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSS_BLOCK)));

        public static final DeferredBlock<Block> SCARLET_VINE = registerBlock("scarlet_vine",
                        () -> new VineBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.VINE)));

        public static final DeferredBlock<Block> STAR_HERB = registerBlock("star_herb",
                        () -> new StarHerbBlock(SuspiciousStewEffects.EMPTY,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.DANDELION).lightLevel(state -> 7)));

        public static final DeferredBlock<Block> BLOOD_CAP_BLOCK = registerBlock("blood_cap",
                        () -> new BloodCapBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BROWN_MUSHROOM).noCollission().instabreak()));

        public static final DeferredBlock<Block> POTTED_STAR_HERB = BLOCKS.register("potted_star_herb",
                        () -> new PottedStarHerbBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, STAR_HERB,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.POTTED_DANDELION).noOcclusion().lightLevel(state -> 7)));

        // ===== NEW SCARLET BLOCKS =====
        public static final DeferredBlock<Block> SCARLET_STEM = registerBlock("scarlet_stem",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WOOD)));

        public static final DeferredBlock<Block> STRIPPED_SCARLET_STEM = registerBlock("stripped_scarlet_stem",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD)));

        public static final DeferredBlock<Block> SCARLET_TOOTH_LEAVES = registerBlock("scarlet_tooth_leaves",
                        () -> new ScarletToothLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SWEET_BERRY_BUSH)
                                        .noCollission().instabreak()));

        public static final DeferredBlock<Block> POTTED_SCARLET_TOOTH_LEAVES = registerPottedBlock(
                        "potted_scarlet_tooth_leaves", SCARLET_TOOTH_LEAVES);

        public static final DeferredBlock<Block> SCARLET_PASSION_FLOWER = registerBlock("scarlet_passion_flower",
                        () -> new FlowerBlock(SuspiciousStewEffects.EMPTY,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.DANDELION)));

        public static final DeferredBlock<Block> POTTED_SCARLET_PASSION_FLOWER = registerPottedBlock(
                        "potted_scarlet_passion_flower", SCARLET_PASSION_FLOWER);

        // ===== ABSCESS CAVES BLOCKS =====
        public static final DeferredBlock<Block> FLESH_STONE = registerBlock("flesh_stone",
                        () -> new FleshStoneBlock(BlockBehaviour.Properties.of()
                                        .strength(2.2F, 4.5F)
                                        .sound(SoundType.NYLIUM)
                                        .requiresCorrectToolForDrops()
                                        .randomTicks()));
        public static final DeferredBlock<StairBlock> FLESH_STONE_STAIRS = registerBlock("flesh_stone_stairs",
                        () -> new StairBlock(FLESH_STONE.get().defaultBlockState(), BlockBehaviour.Properties.of()
                                        .strength(2.2F, 4.5F)
                                        .sound(SoundType.NYLIUM)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<SlabBlock> FLESH_STONE_SLAB = registerBlock("flesh_stone_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.of()
                                        .strength(2.2F, 4.5F)
                                        .sound(SoundType.NYLIUM)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<WallBlock> FLESH_STONE_WALL = registerBlock("flesh_stone_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.of()
                                        .strength(2.2F, 4.5F)
                                        .sound(SoundType.NYLIUM)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<PressurePlateBlock> FLESH_STONE_PRESSURE_PLATE = registerBlock("flesh_stone_pressure_plate",
                        () -> new PressurePlateBlock(BlockSetType.STONE, BlockBehaviour.Properties.of()
                                        .noCollission()
                                        .strength(0.5F)
                                        .sound(SoundType.NYLIUM)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<ButtonBlock> FLESH_STONE_BUTTON = registerBlock("flesh_stone_button",
                        () -> new ButtonBlock(BlockSetType.STONE, 20, BlockBehaviour.Properties.of()
                                        .noCollission()
                                        .strength(0.5F)
                                        .sound(SoundType.NYLIUM)));

        public static final DeferredBlock<Block> NECROTIC_FLESH_STONE = registerBlock("necrotic_flesh_stone",
                        () -> new NecroticFleshStoneBlock(BlockBehaviour.Properties.of()
                                        .strength(2.6F, 5.0F)
                                        .sound(SoundType.STONE)
                                        .requiresCorrectToolForDrops()
                                        .randomTicks()));
        public static final DeferredBlock<StairBlock> NECROTIC_FLESH_STONE_STAIRS = registerBlock("necrotic_flesh_stone_stairs",
                        () -> new StairBlock(NECROTIC_FLESH_STONE.get().defaultBlockState(), BlockBehaviour.Properties.of()
                                        .strength(2.6F, 5.0F)
                                        .sound(SoundType.STONE)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<SlabBlock> NECROTIC_FLESH_STONE_SLAB = registerBlock("necrotic_flesh_stone_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.of()
                                        .strength(2.6F, 5.0F)
                                        .sound(SoundType.STONE)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<WallBlock> NECROTIC_FLESH_STONE_WALL = registerBlock("necrotic_flesh_stone_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.of()
                                        .strength(2.6F, 5.0F)
                                        .sound(SoundType.STONE)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<PressurePlateBlock> NECROTIC_FLESH_STONE_PRESSURE_PLATE = registerBlock("necrotic_flesh_stone_pressure_plate",
                        () -> new PressurePlateBlock(BlockSetType.STONE, BlockBehaviour.Properties.of()
                                        .noCollission()
                                        .strength(0.5F)
                                        .sound(SoundType.STONE)
                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<ButtonBlock> NECROTIC_FLESH_STONE_BUTTON = registerBlock("necrotic_flesh_stone_button",
                        () -> new ButtonBlock(BlockSetType.STONE, 20, BlockBehaviour.Properties.of()
                                        .noCollission()
                                        .strength(0.5F)
                                        .sound(SoundType.STONE)));

        public static final DeferredBlock<Block> SEPSIS_ORE_BLOCK = registerBlock("sepsis_ore_block",
                        () -> new SepsisOreBlock(BlockBehaviour.Properties.of()
                                        .strength(5.5F, 8.0F)
                                        .sound(SoundType.DEEPSLATE)
                                        .requiresCorrectToolForDrops()
                                        .randomTicks()));

        public static final DeferredBlock<Block> SEPSIS_INGOT_BLOCK = registerBlock("sepsis_ingot_block",
                        () -> new Block(BlockBehaviour.Properties.of()
                                        .strength(6.0F, 9.0F)
                                        .sound(SoundType.METAL)
                                        .requiresCorrectToolForDrops()));

        public static final DeferredBlock<Block> PURULENT_MEMBRANE = registerBlock("purulent_membrane",
                        () -> new PurulentMembraneBlock(BlockBehaviour.Properties.of()
                                        .strength(0.6F, 1.0F)
                                        .sound(SoundType.SLIME_BLOCK)
                                        .noOcclusion()
                                        .isViewBlocking((s, g, p) -> false)));

        public static final DeferredBlock<Block> CORE_MEMBRANE = BLOCKS.register("core_membrane",
                        () -> new net.ganyusbathwater.oririmod.block.custom.CoreMembraneBlock(BlockBehaviour.Properties.of()
                                        .strength(-1.0F, 3600000.0F)
                                        .sound(SoundType.SLIME_BLOCK)
                                        .noOcclusion()
                                        .noLootTable()
                                        .isViewBlocking((s, g, p) -> false)));

        public static final DeferredBlock<Block> PUS_VEINS = registerBlock("pus_veins",
                        () -> new PusVeinsBlock(BlockBehaviour.Properties.of()
                                        .strength(0.2F)
                                        .sound(SoundType.GLOW_LICHEN)
                                        .noCollission()
                                        .replaceable()
                                        .lightLevel(state -> 6)));

        public static final DeferredBlock<Block> PUS_SAC_BUSH = registerBlock("pus_sac_bush",
                        () -> new PusSacBushBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SWEET_BERRY_BUSH)
                                        .lightLevel(state -> state.getValue(PusSacBushBlock.AGE) == PusSacBushBlock.MAX_AGE ? 7 : 0)
                                        .randomTicks()));

        public static final DeferredBlock<Block> SCARLET_LILY = registerBlock("scarlet_lily",
                        () -> new ScarletLilyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LILY_PAD)));

        // ===== FLUORITE BLOCKS =====
        public static final DeferredBlock<Block> FLUORITE_BLOCK = registerBlock("fluorite_block",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                                        .strength(1.5f, 1.5f).lightLevel((state) -> 5).noOcclusion()));

        public static final DeferredBlock<Block> FLUORITE_CLUSTER = registerBlock("fluorite_cluster",
                        () -> new AmethystClusterBlock(7, 3,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER)
                                                        .lightLevel((state) -> 5).noOcclusion()));

        public static final DeferredBlock<Block> GLOWLINGS_BLOCK = registerBlock("glowling",
                        () -> new GlowlingsBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BROWN_MUSHROOM)
                                        .noCollission().instabreak().lightLevel((state) -> 5)));

        // ===== SCARLET DRIPSTONE =====
        public static final DeferredBlock<Block> SCARLET_DRIPSTONE_BLOCK = registerBlock("scarlet_dripstone_block",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DRIPSTONE_BLOCK)));

        public static final DeferredBlock<Block> POINTED_SCARLET_DRIPSTONE = registerBlock("pointed_scarlet_dripstone",
                        () -> new ScarletPointedDripstoneBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.POINTED_DRIPSTONE)));

        // ===== SOL SAND & SANDSTONES =====
        public static final DeferredBlock<Block> SOL_SAND = registerBlock("sol_sand",
                        () -> new ColoredFallingBlock(new net.minecraft.util.ColorRGBA(0xFFDED6A3),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));

        public static final DeferredBlock<Block> SOL_SANDSTONE = registerBlock("sol_sandstone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.SANDSTONE)));

        public static final DeferredBlock<Block> CUT_SOL_SANDSTONE = registerBlock("cut_sol_sandstone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CUT_SANDSTONE)));

        public static final DeferredBlock<Block> CHISELED_SOL_SANDSTONE = registerBlock("chiseled_sol_sandstone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_SANDSTONE)));

        public static final DeferredBlock<Block> SMOOTH_SOL_SANDSTONE = registerBlock("smooth_sol_sandstone",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.SMOOTH_SANDSTONE)));

        public static final DeferredBlock<Block> SOL_SANDSTONE_BRICKS = registerBlock("sol_sandstone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICKS)));

        public static final DeferredBlock<StairBlock> SOL_SANDSTONE_BRICK_STAIRS = registerBlock(
                        "sol_sandstone_brick_stairs",
                        () -> new StairBlock(ModBlocks.SOL_SANDSTONE_BRICKS.get().defaultBlockState(),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_STAIRS)));

        public static final DeferredBlock<SlabBlock> SOL_SANDSTONE_BRICK_SLAB = registerBlock(
                        "sol_sandstone_brick_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_SLAB)));

        public static final DeferredBlock<WallBlock> SOL_SANDSTONE_BRICK_WALL = registerBlock(
                        "sol_sandstone_brick_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_WALL)));

        public static final DeferredBlock<Block> MOSSY_SOL_SANDSTONE_BRICKS = registerBlock(
                        "mossy_sol_sandstone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICKS)));

        public static final DeferredBlock<StairBlock> MOSSY_SOL_SANDSTONE_BRICK_STAIRS = registerBlock(
                        "mossy_sol_sandstone_brick_stairs",
                        () -> new StairBlock(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS.get().defaultBlockState(),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICK_STAIRS)));

        public static final DeferredBlock<SlabBlock> MOSSY_SOL_SANDSTONE_BRICK_SLAB = registerBlock(
                        "mossy_sol_sandstone_brick_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICK_SLAB)));

        public static final DeferredBlock<WallBlock> MOSSY_SOL_SANDSTONE_BRICK_WALL = registerBlock(
                        "mossy_sol_sandstone_brick_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICK_WALL)));

        public static final DeferredBlock<Block> CRACKED_SOL_SANDSTONE_BRICKS = registerBlock(
                        "cracked_sol_sandstone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CRACKED_STONE_BRICKS)));

        public static final DeferredBlock<Block> CHISELED_SOL_SANDSTONE_BRICKS = registerBlock(
                        "chiseled_sol_sandstone_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_STONE_BRICKS)));

        public static final DeferredBlock<Block> SOL_QUICKSAND = BLOCKS.register("sol_quicksand",
                        () -> new SolQuicksandBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POWDER_SNOW).sound(SoundType.SAND)));

        // ===== BROKEN SWORDS =====
        public static final DeferredBlock<Block> BROKEN_SWORD_BLOCK = registerBlock("broken_sword_block",
                        () -> new BrokenSwordBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()
                                        .strength(3.0f, 3.0f)));

        public static final DeferredBlock<Block> TILTED_BROKEN_SWORD_BLOCK = registerBlock("tilted_broken_sword_block",
                        () -> new TiltedBrokenSwordBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                                        .noOcclusion().strength(3.0f, 3.0f)));

        // ===== GLASS & PANES =====
        public static final DeferredBlock<Block> SOL_GLASS = registerBlock("sol_glass",
                        () -> new TransparentBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)
                                        .lightLevel((state) -> 5)));

        public static final DeferredBlock<Block> SOL_GLASS_PANE = registerBlock("sol_glass_pane",
                        () -> new IronBarsBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS_PANE)
                                        .lightLevel((state) -> 5)));

        // ===== JADE BLOCKS =====
        public static final DeferredBlock<Block> JADE_BLOCK = registerBlock("jade_block",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.EMERALD_BLOCK)));

        public static final DeferredBlock<Block> JADE_ORE = registerBlock("jade_ore",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.EMERALD_ORE)));

        public static final DeferredBlock<Block> DEEPSLATE_JADE_ORE = registerBlock("deepslate_jade_ore",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_EMERALD_ORE)));

        public static final DeferredBlock<Block> DRAGON_IRON_ORE = registerBlock("dragon_iron_ore",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_ORE)));

        public static final DeferredBlock<Block> DEEPSLATE_DRAGON_IRON_ORE = registerBlock("deepslate_dragon_iron_ore",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));

        public static final DeferredBlock<StairBlock> JADE_STAIRS = registerBlock("jade_stairs",
                        () -> new StairBlock(ModBlocks.JADE_BLOCK.get().defaultBlockState(),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.EMERALD_BLOCK)));

        public static final DeferredBlock<SlabBlock> JADE_SLAB = registerBlock("jade_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.EMERALD_BLOCK)));

        public static final DeferredBlock<WallBlock> JADE_WALL = registerBlock("jade_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.EMERALD_BLOCK)));

        public static final DeferredBlock<Block> ELDERWOODS_PORTAL_BLOCK = registerBlock("elderwoods_portal_block",
                        () -> new ElderwoodsPortalBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_PORTAL)
                                        .noCollission().noLootTable()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

        public static final DeferredBlock<Block> MOONSHROOM_BLOCK = registerBlock("moonshroom",
                        () -> new MoonshroomBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BROWN_MUSHROOM)
                                        .noCollission().instabreak().lightLevel((state) -> 3)));

        // ===== UPGRADED VANILLA SAPLINGS =====
        public static final DeferredBlock<Block> UPGRADED_OAK_SAPLING = registerBlock("upgraded_oak_sapling",
                        () -> new UpgradedSaplingBlock(TreeGrower.OAK,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_OAK_SAPLING = registerPottedBlock(
                        "potted_upgraded_oak_sapling", UPGRADED_OAK_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_SPRUCE_SAPLING = registerBlock("upgraded_spruce_sapling",
                        () -> new UpgradedSaplingBlock(TreeGrower.SPRUCE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.SPRUCE_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_SPRUCE_SAPLING = registerPottedBlock(
                        "potted_upgraded_spruce_sapling", UPGRADED_SPRUCE_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_BIRCH_SAPLING = registerBlock("upgraded_birch_sapling",
                        () -> new UpgradedSaplingBlock(TreeGrower.BIRCH,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_BIRCH_SAPLING = registerPottedBlock(
                        "potted_upgraded_birch_sapling", UPGRADED_BIRCH_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_JUNGLE_SAPLING = registerBlock("upgraded_jungle_sapling",
                        () -> new UpgradedSaplingBlock(TreeGrower.JUNGLE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_JUNGLE_SAPLING = registerPottedBlock(
                        "potted_upgraded_jungle_sapling", UPGRADED_JUNGLE_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_ACACIA_SAPLING = registerBlock("upgraded_acacia_sapling",
                        () -> new UpgradedSaplingBlock(TreeGrower.ACACIA,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.ACACIA_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_ACACIA_SAPLING = registerPottedBlock(
                        "potted_upgraded_acacia_sapling", UPGRADED_ACACIA_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_DARK_OAK_SAPLING = registerBlock("upgraded_dark_oak_sapling",
                        () -> new UpgradedSaplingBlock(TreeGrower.DARK_OAK,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_DARK_OAK_SAPLING = registerPottedBlock(
                        "potted_upgraded_dark_oak_sapling", UPGRADED_DARK_OAK_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_CHERRY_SAPLING = registerBlock("upgraded_cherry_sapling",
                        () -> new UpgradedSaplingBlock(TreeGrower.CHERRY,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_CHERRY_SAPLING = registerPottedBlock(
                        "potted_upgraded_cherry_sapling", UPGRADED_CHERRY_SAPLING);

        public static final DeferredBlock<Block> UPGRADED_AZALEA = registerBlock("upgraded_azalea",
                        () -> new UpgradedSaplingBlock(TreeGrower.AZALEA, BlockBehaviour.Properties.ofFullCopy(Blocks.AZALEA)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_AZALEA = registerPottedBlock("potted_upgraded_azalea", UPGRADED_AZALEA);

        public static final DeferredBlock<Block> UPGRADED_FLOWERING_AZALEA = registerBlock("upgraded_flowering_azalea",
                        () -> new UpgradedSaplingBlock(TreeGrower.AZALEA, BlockBehaviour.Properties.ofFullCopy(Blocks.FLOWERING_AZALEA)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_FLOWERING_AZALEA = registerPottedBlock("potted_upgraded_flowering_azalea", UPGRADED_FLOWERING_AZALEA);

        public static final DeferredBlock<Block> UPGRADED_MANGROVE_PROPAGULE = registerBlock("upgraded_mangrove_propagule",
                        () -> new UpgradedSaplingBlock(TreeGrower.MANGROVE, BlockBehaviour.Properties.ofFullCopy(Blocks.MANGROVE_PROPAGULE)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_MANGROVE_PROPAGULE = registerPottedBlock("potted_upgraded_mangrove_propagule", UPGRADED_MANGROVE_PROPAGULE);

        public static final DeferredBlock<Block> UPGRADED_RED_MUSHROOM = registerBlock("upgraded_red_mushroom",
                        () -> new UpgradedSaplingBlock(net.ganyusbathwater.oririmod.worldgen.tree.ModTreeGrowers.HUGE_RED_MUSHROOM, BlockBehaviour.Properties.ofFullCopy(Blocks.RED_MUSHROOM)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_RED_MUSHROOM = registerPottedBlock("potted_upgraded_red_mushroom", UPGRADED_RED_MUSHROOM);

        public static final DeferredBlock<Block> UPGRADED_BROWN_MUSHROOM = registerBlock("upgraded_brown_mushroom",
                        () -> new UpgradedSaplingBlock(net.ganyusbathwater.oririmod.worldgen.tree.ModTreeGrowers.HUGE_BROWN_MUSHROOM, BlockBehaviour.Properties.ofFullCopy(Blocks.BROWN_MUSHROOM)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_BROWN_MUSHROOM = registerPottedBlock("potted_upgraded_brown_mushroom", UPGRADED_BROWN_MUSHROOM);

        public static final DeferredBlock<Block> UPGRADED_CRIMSON_FUNGUS = registerBlock("upgraded_crimson_fungus",
                        () -> new UpgradedSaplingBlock(net.ganyusbathwater.oririmod.worldgen.tree.ModTreeGrowers.HUGE_CRIMSON_FUNGUS, BlockBehaviour.Properties.ofFullCopy(Blocks.CRIMSON_FUNGUS)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_CRIMSON_FUNGUS = registerPottedBlock("potted_upgraded_crimson_fungus", UPGRADED_CRIMSON_FUNGUS);

        public static final DeferredBlock<Block> UPGRADED_WARPED_FUNGUS = registerBlock("upgraded_warped_fungus",
                        () -> new UpgradedSaplingBlock(net.ganyusbathwater.oririmod.worldgen.tree.ModTreeGrowers.HUGE_WARPED_FUNGUS, BlockBehaviour.Properties.ofFullCopy(Blocks.WARPED_FUNGUS)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_WARPED_FUNGUS = registerPottedBlock("potted_upgraded_warped_fungus", UPGRADED_WARPED_FUNGUS);

        // ===== EQUINOX TABLE =====
        public static final DeferredBlock<Block> EQUINOX_TABLE = registerBlock("equinox_table",
                        () -> new EquinoxTableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE)
                                        .strength(5.0f, 6.0f).requiresCorrectToolForDrops()));

        // ===== REDSTONE BLOCKS =====
        public static final DeferredBlock<Block> EMISSIVE_CLOCKER = registerBlock("emissive_clocker",
                        () -> new EmissiveClockerBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.REPEATER)
                                        .strength(0.5f).requiresCorrectToolForDrops()
                                        .lightLevel(state -> state.getValue(EmissiveClockerBlock.LIT) && state.getValue(EmissiveClockerBlock.EMIT_LIGHT) ? 15 : 0)));

        // ===== FUNCTIONAL BLOCKS =====
        public static final DeferredBlock<Block> SOUL_HARVESTER = registerBlock("soul_harvester",
                        () -> new SoulHarvesterBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                                        .strength(5.0f, 6.0f).requiresCorrectToolForDrops().noOcclusion()));

        public static final DeferredBlock<Block> STAR_SKY_BLOCK = registerBlock("star_sky_block",
                        () -> new StarSkyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.TERRACOTTA)
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)));

        // ===== NEW BLOCKS: Hardened Manashroom & Abyss Crown =====
        public static final DeferredBlock<Block> HARDENED_MANASHROOM = registerBlock("hardened_manashroom",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN)));

        public static final DeferredBlock<Block> ABYSS_CROWN_LOG = registerBlock("abyss_crown_log",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)));

        public static final DeferredBlock<Block> STRIPPED_ABYSS_CROWN_LOG = registerBlock("stripped_abyss_crown_log",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_LOG)));

        public static final DeferredBlock<Block> ABYSS_CROWN_STEM = registerBlock("abyss_crown_stem",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WOOD)));

        public static final DeferredBlock<Block> STRIPPED_ABYSS_CROWN_STEM = registerBlock("stripped_abyss_crown_stem",
                        () -> new ModFlammableRotatedPillarBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD)));

        public static final DeferredBlock<Block> ABYSS_CROWN_PLANKS = registerBlock("abyss_crown_planks",
                        () -> new ModFlammableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));

        public static final DeferredBlock<StairBlock> ABYSS_CROWN_STAIRS = registerBlock("abyss_crown_stairs",
                        () -> new StairBlock(ModBlocks.ABYSS_CROWN_PLANKS.get().defaultBlockState(),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_STAIRS)) {
                                @Override
                                public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return true;
                                }

                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 20;
                                }

                                @Override
                                public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 5;
                                }
                        });

        public static final DeferredBlock<SlabBlock> ABYSS_CROWN_SLAB = registerBlock("abyss_crown_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SLAB)) {
                                @Override
                                public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return true;
                                }

                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 20;
                                }

                                @Override
                                public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 5;
                                }
                        });

        public static final DeferredBlock<FenceBlock> ABYSS_CROWN_FENCE = registerBlock("abyss_crown_fence",
                        () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE)) {
                                @Override
                                public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return true;
                                }

                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 20;
                                }

                                @Override
                                public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 5;
                                }
                        });

        public static final DeferredBlock<FenceGateBlock> ABYSS_CROWN_GATE = registerBlock("abyss_crown_gate",
                        () -> new FenceGateBlock(ModWoodTypes.ABYSS_CROWN_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE)) {
                                @Override
                                public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return true;
                                }

                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 20;
                                }

                                @Override
                                public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 5;
                                }
                        });

        public static final DeferredBlock<DoorBlock> ABYSS_CROWN_DOOR = registerBlock("abyss_crown_door",
                        () -> new DoorBlock(ModWoodTypes.ABYSS_CROWN_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR)) {
                                @Override
                                public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return true;
                                }

                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 20;
                                }

                                @Override
                                public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 5;
                                }
                        });

        public static final DeferredBlock<TrapDoorBlock> ABYSS_CROWN_TRAPDOOR = registerBlock("abyss_crown_trapdoor",
                        () -> new TrapDoorBlock(ModWoodTypes.ABYSS_CROWN_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR)) {
                                @Override
                                public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return true;
                                }

                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 20;
                                }

                                @Override
                                public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                                Direction direction) {
                                        return 5;
                                }
                        });

        public static final DeferredBlock<Block> ABYSS_CROWN_LEAVES = registerBlock("abyss_crown_leaves",
                        () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)));

        public static final DeferredBlock<Block> ABYSS_CROWN_SAPLING = registerBlock("abyss_crown_sapling",
                        () -> new AbyssCrownSaplingBlock(ModTreeGrowers.ABYSS_CROWN_TREE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING), false));

        public static final DeferredBlock<Block> UPGRADED_ABYSS_CROWN_SAPLING = registerBlock(
                        "upgraded_abyss_crown_sapling",
                        () -> new AbyssCrownSaplingBlock(ModTreeGrowers.ABYSS_CROWN_TREE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING), true));

        public static final DeferredBlock<Block> REVIVAL_SHRINE = registerBlock("revival_shrine",
                        () -> new RevivalShrineBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).noOcclusion()));

        public static final DeferredBlock<Block> AETHER_MAGMA_BLOCK = registerBlock("aether_magma_block",
                        () -> new AetherMagmaBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MAGMA_BLOCK)
                                        .lightLevel(state -> 3)));


        public static final DeferredBlock<Block> AETHER_FIRE_BLOCK = BLOCKS.register("aether_fire_block",
                        () -> new AetherFireBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.FIRE)
                                        .noCollission().instabreak().lightLevel(state -> 15).noLootTable()));

        // ===== BUTTONS & PRESSURE PLATES =====
        public static final DeferredBlock<ButtonBlock> ELDER_BUTTON = registerBlock("elder_button",
                        () -> new ButtonBlock(ModWoodTypes.ELDER_BLOCK_SET_TYPE, 30,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_BUTTON)));
        public static final DeferredBlock<ButtonBlock> SCARLET_BUTTON = registerBlock("scarlet_button",
                        () -> new ButtonBlock(ModWoodTypes.SCARLET_BLOCK_SET_TYPE, 30,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_BUTTON)));
        public static final DeferredBlock<ButtonBlock> ABYSS_CROWN_BUTTON = registerBlock("abyss_crown_button",
                        () -> new ButtonBlock(ModWoodTypes.ABYSS_CROWN_BLOCK_SET_TYPE, 30,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_BUTTON)));

        public static final DeferredBlock<PressurePlateBlock> ELDER_PRESSURE_PLATE = registerBlock(
                        "elder_pressure_plate", () -> new PressurePlateBlock(ModWoodTypes.ELDER_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE)));
        public static final DeferredBlock<PressurePlateBlock> SCARLET_PRESSURE_PLATE = registerBlock(
                        "scarlet_pressure_plate", () -> new PressurePlateBlock(ModWoodTypes.SCARLET_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE)));
        public static final DeferredBlock<PressurePlateBlock> ABYSS_CROWN_PRESSURE_PLATE = registerBlock(
                        "abyss_crown_pressure_plate",
                        () -> new PressurePlateBlock(ModWoodTypes.ABYSS_CROWN_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE)));

        // ===== SIGNS & HANGING SIGNS =====
        public static final DeferredBlock<StandingSignBlock> ELDER_SIGN = BLOCKS.register("elder_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModStandingSignBlock(
                                        ModWoodTypes.ELDER_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SIGN)));
        public static final DeferredBlock<WallSignBlock> ELDER_WALL_SIGN = BLOCKS.register("elder_wall_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallSignBlock(
                                        ModWoodTypes.ELDER_WOOD_TYPE, BlockBehaviour.Properties
                                                        .ofFullCopy(Blocks.OAK_WALL_SIGN).lootFrom(ELDER_SIGN)));
        public static final DeferredBlock<CeilingHangingSignBlock> ELDER_HANGING_SIGN = BLOCKS.register(
                        "elder_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCeilingHangingSignBlock(
                                        ModWoodTypes.ELDER_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_HANGING_SIGN)));
        public static final DeferredBlock<WallHangingSignBlock> ELDER_WALL_HANGING_SIGN = BLOCKS
                        .register("elder_wall_hanging_sign",
                                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallHangingSignBlock(
                                                        ModWoodTypes.ELDER_WOOD_TYPE,
                                                        BlockBehaviour.Properties
                                                                        .ofFullCopy(Blocks.OAK_WALL_HANGING_SIGN)
                                                                        .lootFrom(ELDER_HANGING_SIGN)));

        public static final DeferredBlock<StandingSignBlock> SCARLET_SIGN = BLOCKS.register("scarlet_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModStandingSignBlock(
                                        ModWoodTypes.SCARLET_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SIGN)));
        public static final DeferredBlock<WallSignBlock> SCARLET_WALL_SIGN = BLOCKS.register("scarlet_wall_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallSignBlock(
                                        ModWoodTypes.SCARLET_WOOD_TYPE, BlockBehaviour.Properties
                                                        .ofFullCopy(Blocks.OAK_WALL_SIGN).lootFrom(SCARLET_SIGN)));
        public static final DeferredBlock<CeilingHangingSignBlock> SCARLET_HANGING_SIGN = BLOCKS.register(
                        "scarlet_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCeilingHangingSignBlock(
                                        ModWoodTypes.SCARLET_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_HANGING_SIGN)));
        public static final DeferredBlock<WallHangingSignBlock> SCARLET_WALL_HANGING_SIGN = BLOCKS
                        .register("scarlet_wall_hanging_sign",
                                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallHangingSignBlock(
                                                        ModWoodTypes.SCARLET_WOOD_TYPE,
                                                        BlockBehaviour.Properties
                                                                        .ofFullCopy(Blocks.OAK_WALL_HANGING_SIGN)
                                                                        .lootFrom(SCARLET_HANGING_SIGN)));

        public static final DeferredBlock<StandingSignBlock> ABYSS_CROWN_SIGN = BLOCKS.register("abyss_crown_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModStandingSignBlock(
                                        ModWoodTypes.ABYSS_CROWN_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SIGN)));
        public static final DeferredBlock<WallSignBlock> ABYSS_CROWN_WALL_SIGN = BLOCKS.register(
                        "abyss_crown_wall_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallSignBlock(
                                        ModWoodTypes.ABYSS_CROWN_WOOD_TYPE, BlockBehaviour.Properties
                                                        .ofFullCopy(Blocks.OAK_WALL_SIGN).lootFrom(ABYSS_CROWN_SIGN)));
        public static final DeferredBlock<CeilingHangingSignBlock> ABYSS_CROWN_HANGING_SIGN = BLOCKS.register(
                        "abyss_crown_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCeilingHangingSignBlock(
                                        ModWoodTypes.ABYSS_CROWN_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_HANGING_SIGN)));
        public static final DeferredBlock<WallHangingSignBlock> ABYSS_CROWN_WALL_HANGING_SIGN = BLOCKS
                        .register("abyss_crown_wall_hanging_sign",
                                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallHangingSignBlock(
                                                        ModWoodTypes.ABYSS_CROWN_WOOD_TYPE,
                                                        BlockBehaviour.Properties
                                                                        .ofFullCopy(Blocks.OAK_WALL_HANGING_SIGN)
                                                                        .lootFrom(ABYSS_CROWN_HANGING_SIGN)));

        // ===== FORCEFIELD EMITTERS =====
        public static final DeferredBlock<Block> REPELLENT_FORCEFIELD_EMITTER = registerBlock(
                        "repellent_forcefield_emitter",
                        () -> new ForcefieldEmitterBlock(
                                        net.ganyusbathwater.oririmod.block.custom.ForcefieldVariant.REPELLENT,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));
        public static final DeferredBlock<Block> ATTRACTING_FORCEFIELD_EMITTER = registerBlock(
                        "attracting_forcefield_emitter",
                        () -> new ForcefieldEmitterBlock(
                                        net.ganyusbathwater.oririmod.block.custom.ForcefieldVariant.ATTRACTING,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));
        public static final DeferredBlock<Block> PROTECTION_FORCEFIELD_EMITTER = registerBlock(
                        "protection_forcefield_emitter",
                        () -> new ForcefieldEmitterBlock(
                                        net.ganyusbathwater.oririmod.block.custom.ForcefieldVariant.PROTECTION,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));
        public static final DeferredBlock<Block> ANTI_GRIEF_FORCEFIELD_EMITTER = registerBlock(
                        "anti_grief_forcefield_emitter",
                        () -> new ForcefieldEmitterBlock(
                                        net.ganyusbathwater.oririmod.block.custom.ForcefieldVariant.ANTI_GRIEF,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));
        public static final DeferredBlock<Block> MODIFIER_FORCEFIELD_EMITTER = registerBlock(
                        "modifier_forcefield_emitter",
                        () -> new ForcefieldEmitterBlock(
                                        net.ganyusbathwater.oririmod.block.custom.ForcefieldVariant.MODIFIER,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));

        // ===== EPOCH WOOD =====
        public static final DeferredBlock<Block> EPOCH_WOOD_LOG = registerBlock("epoch_wood_log",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)));
        public static final DeferredBlock<Block> STRIPPED_EPOCH_WOOD_LOG = registerBlock("stripped_epoch_wood_log",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_LOG)));
        public static final DeferredBlock<Block> EPOCH_WOOD = registerBlock("epoch_wood",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WOOD)));
        public static final DeferredBlock<Block> STRIPPED_EPOCH_WOOD = registerBlock("stripped_epoch_wood",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD)));
        public static final DeferredBlock<Block> EPOCH_WOOD_PLANKS = registerBlock("epoch_wood_planks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));
        public static final DeferredBlock<StairBlock> EPOCH_STAIRS = registerBlock("epoch_stairs",
                        () -> new StairBlock(ModBlocks.EPOCH_WOOD_PLANKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_STAIRS)));
        public static final DeferredBlock<SlabBlock> EPOCH_SLAB = registerBlock("epoch_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SLAB)));
        public static final DeferredBlock<FenceBlock> EPOCH_FENCE = registerBlock("epoch_fence",
                        () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE)));
        public static final DeferredBlock<FenceGateBlock> EPOCH_GATE = registerBlock("epoch_gate",
                        () -> new FenceGateBlock(ModWoodTypes.EPOCH_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE)));
        public static final DeferredBlock<DoorBlock> EPOCH_DOOR = registerBlock("epoch_door",
                        () -> new DoorBlock(ModWoodTypes.EPOCH_BLOCK_SET_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR)));
        public static final DeferredBlock<TrapDoorBlock> EPOCH_TRAPDOOR = registerBlock("epoch_trapdoor",
                        () -> new TrapDoorBlock(ModWoodTypes.EPOCH_BLOCK_SET_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR)));
        public static final DeferredBlock<PressurePlateBlock> EPOCH_PRESSURE_PLATE = registerBlock("epoch_pressure_plate",
                        () -> new PressurePlateBlock(ModWoodTypes.EPOCH_BLOCK_SET_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE)));
        public static final DeferredBlock<ButtonBlock> EPOCH_BUTTON = registerBlock("epoch_button",
                        () -> new ButtonBlock(ModWoodTypes.EPOCH_BLOCK_SET_TYPE, 30, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_BUTTON)));
        
        public static final DeferredBlock<StandingSignBlock> EPOCH_SIGN = BLOCKS.register("epoch_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModStandingSignBlock(ModWoodTypes.EPOCH_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SIGN)));
        public static final DeferredBlock<WallSignBlock> EPOCH_WALL_SIGN = BLOCKS.register("epoch_wall_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallSignBlock(ModWoodTypes.EPOCH_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WALL_SIGN).lootFrom(EPOCH_SIGN)));
        public static final DeferredBlock<CeilingHangingSignBlock> EPOCH_HANGING_SIGN = BLOCKS.register("epoch_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCeilingHangingSignBlock(ModWoodTypes.EPOCH_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_HANGING_SIGN)));
        public static final DeferredBlock<WallHangingSignBlock> EPOCH_WALL_HANGING_SIGN = BLOCKS.register("epoch_wall_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallHangingSignBlock(ModWoodTypes.EPOCH_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WALL_HANGING_SIGN).lootFrom(EPOCH_HANGING_SIGN)));

        public static final DeferredBlock<Block> EPOCH_SAPLING = registerBlock("epoch_sapling",
                        () -> new SaplingBlock(ModTreeGrowers.EPOCH_TREE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_EPOCH_SAPLING = registerPottedBlock("potted_epoch_sapling", EPOCH_SAPLING);
        
        public static final DeferredBlock<Block> UPGRADED_EPOCH_SAPLING = registerBlock("upgraded_epoch_sapling",
                        () -> new UpgradedSaplingBlock(ModTreeGrowers.EPOCH_TREE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_EPOCH_SAPLING = registerPottedBlock("potted_upgraded_epoch_sapling", UPGRADED_EPOCH_SAPLING);

        public static final DeferredBlock<Block> EPOCH_CACTUS = registerBlock("epoch_cactus",
                        () -> new net.ganyusbathwater.oririmod.block.custom.EpochCactusLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CACTUS)));

        // ===== NEW CACTI AND PLANTS =====
        public static final DeferredBlock<Block> MYRIAD_CACTUS = registerBlock("myriad_cactus",
                        () -> new net.ganyusbathwater.oririmod.block.custom.MyriadCactusBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CACTUS).noOcclusion()));
        public static final DeferredBlock<Block> POTTED_MYRIAD_CACTUS = registerPottedBlock("potted_myriad_cactus", MYRIAD_CACTUS);
        public static final DeferredBlock<Block> DRAGONFRUIT_PLANT = registerBlock("dragonfruit_plant",
                        () -> new net.ganyusbathwater.oririmod.block.custom.DragonfruitPlantBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CACTUS).noCollission().instabreak()));

        // ===== ELDERWOODS OVERGROWTH =====


        public static final DeferredBlock<Block> HANGING_ELDER_MOSS = registerBlock("hanging_elder_moss",
                        () -> new net.ganyusbathwater.oririmod.block.custom.HangingElderMossBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.WEEPING_VINES)));

        public static final DeferredBlock<Block> HANGING_ELDER_MOSS_PLANT = BLOCKS.register("hanging_elder_moss_plant",
                        () -> new net.ganyusbathwater.oririmod.block.custom.HangingElderMossPlantBlock(
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.WEEPING_VINES_PLANT)));

        public static final DeferredBlock<Block> ELDER_ROPE = registerBlock("elder_rope",
                        () -> new ElderRopeBlock(BlockBehaviour.Properties.of()
                                        .sound(SoundType.WOOL)
                                        .strength(0.4F)
                                        .noCollission()
                                        .noOcclusion()
                                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));


        // ===== ELDER PINE WOODSET =====
        public static final DeferredBlock<Block> ELDER_PINE_LOG = registerBlock("elder_pine_log",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)));
        public static final DeferredBlock<Block> STRIPPED_ELDER_PINE_LOG = registerBlock("stripped_elder_pine_log",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_LOG)));
        public static final DeferredBlock<Block> ELDER_PINE_WOOD = registerBlock("elder_pine_wood",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WOOD)));
        public static final DeferredBlock<Block> STRIPPED_ELDER_PINE_WOOD = registerBlock("stripped_elder_pine_wood",
                        () -> new ModFlammableRotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD)));
        public static final DeferredBlock<Block> ELDER_PINE_PLANKS = registerBlock("elder_pine_planks",
                        () -> new ModFlammableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));
        public static final DeferredBlock<StairBlock> ELDER_PINE_STAIRS = registerBlock("elder_pine_stairs",
                        () -> new StairBlock(ModBlocks.ELDER_PINE_PLANKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_STAIRS)));
        public static final DeferredBlock<SlabBlock> ELDER_PINE_SLAB = registerBlock("elder_pine_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SLAB)));
        public static final DeferredBlock<FenceBlock> ELDER_PINE_FENCE = registerBlock("elder_pine_fence",
                        () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE)));
        public static final DeferredBlock<FenceGateBlock> ELDER_PINE_GATE = registerBlock("elder_pine_gate",
                        () -> new FenceGateBlock(ModWoodTypes.ELDER_PINE_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE)));
        public static final DeferredBlock<DoorBlock> ELDER_PINE_DOOR = registerBlock("elder_pine_door",
                        () -> new DoorBlock(ModWoodTypes.ELDER_PINE_BLOCK_SET_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR)));
        public static final DeferredBlock<TrapDoorBlock> ELDER_PINE_TRAPDOOR = registerBlock("elder_pine_trapdoor",
                        () -> new TrapDoorBlock(ModWoodTypes.ELDER_PINE_BLOCK_SET_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR)));
        public static final DeferredBlock<PressurePlateBlock> ELDER_PINE_PRESSURE_PLATE = registerBlock("elder_pine_pressure_plate",
                        () -> new PressurePlateBlock(ModWoodTypes.ELDER_PINE_BLOCK_SET_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE)));
        public static final DeferredBlock<ButtonBlock> ELDER_PINE_BUTTON = registerBlock("elder_pine_button",
                        () -> new ButtonBlock(ModWoodTypes.ELDER_PINE_BLOCK_SET_TYPE, 30, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_BUTTON)));

        public static final DeferredBlock<StandingSignBlock> ELDER_PINE_SIGN = BLOCKS.register("elder_pine_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModStandingSignBlock(ModWoodTypes.ELDER_PINE_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SIGN)));
        public static final DeferredBlock<WallSignBlock> ELDER_PINE_WALL_SIGN = BLOCKS.register("elder_pine_wall_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallSignBlock(ModWoodTypes.ELDER_PINE_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WALL_SIGN).lootFrom(ELDER_PINE_SIGN)));
        public static final DeferredBlock<CeilingHangingSignBlock> ELDER_PINE_HANGING_SIGN = BLOCKS.register("elder_pine_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCeilingHangingSignBlock(ModWoodTypes.ELDER_PINE_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_HANGING_SIGN)));
        public static final DeferredBlock<WallHangingSignBlock> ELDER_PINE_WALL_HANGING_SIGN = BLOCKS.register("elder_pine_wall_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallHangingSignBlock(ModWoodTypes.ELDER_PINE_WOOD_TYPE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WALL_HANGING_SIGN).lootFrom(ELDER_PINE_HANGING_SIGN)));

        public static final DeferredBlock<Block> ELDER_PINE_LEAVES = registerBlock("elder_pine_leaves",
                        () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)));
        public static final DeferredBlock<Block> ELDER_PINE_SAPLING = registerBlock("elder_pine_sapling",
                        () -> new SaplingBlock(ModTreeGrowers.ELDER_PINE_TREE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_ELDER_PINE_SAPLING = registerPottedBlock("potted_elder_pine_sapling", ELDER_PINE_SAPLING);
        public static final DeferredBlock<Block> UPGRADED_ELDER_PINE_SAPLING = registerBlock("upgraded_elder_pine_sapling",
                        () -> new UpgradedSaplingBlock(ModTreeGrowers.ELDER_PINE_TREE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_ELDER_PINE_SAPLING = registerPottedBlock("potted_upgraded_elder_pine_sapling", UPGRADED_ELDER_PINE_SAPLING);

        // ===== VILE PLAINS & VILE CAVES =====
        public static final DeferredBlock<Block> VILE_VINE_BLOCK = registerBlock("vile_vine_block",
                        () -> new ModFlammableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)) {
                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
                                        return 5;
                                }

                                @Override
                                public @org.jetbrains.annotations.Nullable BlockState getToolModifiedState(
                                                BlockState state,
                                                net.minecraft.world.item.context.UseOnContext context,
                                                net.neoforged.neoforge.common.ItemAbility itemAbility,
                                                boolean simulate) {
                                        if (itemAbility == net.neoforged.neoforge.common.ItemAbilities.AXE_STRIP) {
                                                return ModBlocks.STRIPPED_VILE_VINE.get().defaultBlockState();
                                        }
                                        return super.getToolModifiedState(state, context, itemAbility, simulate);
                                }
                        });
        public static final DeferredBlock<Block> STRIPPED_VILE_VINE = registerBlock("stripped_vile_vine",
                        () -> new ModFlammableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_OAK_LOG)
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)) {
                                @Override
                                public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
                                        return 5;
                                }
                        });
        public static final DeferredBlock<Block> VILE_PLANKS = registerBlock("vile_planks",
                        () -> new ModFlammableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<StairBlock> VILE_STAIRS = registerBlock("vile_stairs",
                        () -> new StairBlock(ModBlocks.VILE_PLANKS.get().defaultBlockState(),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_STAIRS)
                                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<SlabBlock> VILE_SLAB = registerBlock("vile_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SLAB)
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<FenceBlock> VILE_FENCE = registerBlock("vile_fence",
                        () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE)
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<FenceGateBlock> VILE_GATE = registerBlock("vile_gate",
                        () -> new FenceGateBlock(ModWoodTypes.VILE_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE)
                                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<DoorBlock> VILE_DOOR = registerBlock("vile_door",
                        () -> new DoorBlock(ModWoodTypes.VILE_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR)
                                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<TrapDoorBlock> VILE_TRAPDOOR = registerBlock("vile_trapdoor",
                        () -> new TrapDoorBlock(ModWoodTypes.VILE_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR)
                                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<PressurePlateBlock> VILE_PRESSURE_PLATE = registerBlock("vile_pressure_plate",
                        () -> new PressurePlateBlock(ModWoodTypes.VILE_BLOCK_SET_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE)
                                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<ButtonBlock> VILE_BUTTON = registerBlock("vile_button",
                        () -> new ButtonBlock(ModWoodTypes.VILE_BLOCK_SET_TYPE, 30,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_BUTTON)));

        public static final DeferredBlock<StandingSignBlock> VILE_SIGN = BLOCKS.register("vile_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModStandingSignBlock(ModWoodTypes.VILE_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SIGN)));
        public static final DeferredBlock<WallSignBlock> VILE_WALL_SIGN = BLOCKS.register("vile_wall_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallSignBlock(ModWoodTypes.VILE_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WALL_SIGN).lootFrom(VILE_SIGN)));
        public static final DeferredBlock<CeilingHangingSignBlock> VILE_HANGING_SIGN = BLOCKS.register("vile_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCeilingHangingSignBlock(ModWoodTypes.VILE_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_HANGING_SIGN)));
        public static final DeferredBlock<WallHangingSignBlock> VILE_WALL_HANGING_SIGN = BLOCKS.register("vile_wall_hanging_sign",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModWallHangingSignBlock(ModWoodTypes.VILE_WOOD_TYPE,
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WALL_HANGING_SIGN).lootFrom(VILE_HANGING_SIGN)));

        public static final DeferredBlock<Block> VILE_LEAVES = registerBlock("vile_leaves",
                        () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)
                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
        public static final DeferredBlock<Block> VILE_SAPLING = registerBlock("vile_sapling",
                        () -> new SaplingBlock(ModTreeGrowers.VILE_VINE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_VILE_SAPLING = registerPottedBlock("potted_vile_sapling", VILE_SAPLING);
        public static final DeferredBlock<Block> UPGRADED_VILE_SAPLING = registerBlock("upgraded_vile_sapling",
                        () -> new UpgradedSaplingBlock(ModTreeGrowers.VILE_VINE, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));
        public static final DeferredBlock<Block> POTTED_UPGRADED_VILE_SAPLING = registerPottedBlock("potted_upgraded_vile_sapling", UPGRADED_VILE_SAPLING);

        // ===== ELDER VALLEYS VEGETATION =====
        public static final DeferredBlock<Block> CATTAIL = registerBlock("cattail",
                        () -> new net.ganyusbathwater.oririmod.block.custom.CattailBlock(BlockBehaviour.Properties.of()
                                        .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                                        .noCollission()
                                        .instabreak()
                                        .sound(SoundType.GRASS)
                                        .offsetType(BlockBehaviour.OffsetType.NONE)
                                        .noOcclusion()
                                        .randomTicks()
                                        .lightLevel(state -> state.getValue(net.ganyusbathwater.oririmod.block.custom.CattailBlock.PART) == net.ganyusbathwater.oririmod.block.custom.CattailBlock.CattailPart.TOP ? 6 : 0)));

        // ===== GOLDEN SAVANNA & MESAS =====
        public static final DeferredBlock<Block> CALICHE = registerBlock("caliche",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
        public static final DeferredBlock<StairBlock> CALICHE_STAIRS = registerBlock("caliche_stairs",
                        () -> new StairBlock(CALICHE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_STAIRS)));
        public static final DeferredBlock<SlabBlock> CALICHE_SLAB = registerBlock("caliche_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_SLAB)));
        public static final DeferredBlock<WallBlock> CALICHE_WALL = registerBlock("caliche_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE_WALL)));

        public static final DeferredBlock<Block> POLISHED_CALICHE = registerBlock("polished_caliche",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_ANDESITE)));
        public static final DeferredBlock<StairBlock> POLISHED_CALICHE_STAIRS = registerBlock("polished_caliche_stairs",
                        () -> new StairBlock(POLISHED_CALICHE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_ANDESITE_STAIRS)));
        public static final DeferredBlock<SlabBlock> POLISHED_CALICHE_SLAB = registerBlock("polished_caliche_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_ANDESITE_SLAB)));
        public static final DeferredBlock<WallBlock> POLISHED_CALICHE_WALL = registerBlock("polished_caliche_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE_WALL)));

        public static final DeferredBlock<Block> CALICHE_BRICKS = registerBlock("caliche_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICKS)));
        public static final DeferredBlock<StairBlock> CALICHE_BRICK_STAIRS = registerBlock("caliche_brick_stairs",
                        () -> new StairBlock(CALICHE_BRICKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_STAIRS)));
        public static final DeferredBlock<SlabBlock> CALICHE_BRICK_SLAB = registerBlock("caliche_brick_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_SLAB)));
        public static final DeferredBlock<WallBlock> CALICHE_BRICK_WALL = registerBlock("caliche_brick_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICK_WALL)));
        public static final DeferredBlock<Block> CHISELED_CALICHE = registerBlock("chiseled_caliche",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_STONE_BRICKS)));

        // ===== THE SILENT DEPTHS (DEEP OCEANS) =====
        public static final DeferredBlock<Block> ABYSS_SAND = registerBlock("abyss_sand",
                        () -> new ColoredFallingBlock(new net.minecraft.util.ColorRGBA(0xFF0B0B1C),
                                        BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)
                                                        .mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                                                        .strength(1.2F, 1.2F)
                                                        .sound(SoundType.SAND)
                                                        .requiresCorrectToolForDrops()));
        public static final DeferredBlock<Block> ABYSSAL_BASALT = registerBlock("abyssal_basalt",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.BASALT).strength(3.0F, 8.0F)));
        public static final DeferredBlock<StairBlock> ABYSSAL_BASALT_STAIRS = registerBlock("abyssal_basalt_stairs",
                        () -> new StairBlock(ABYSSAL_BASALT.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_STAIRS)));
        public static final DeferredBlock<SlabBlock> ABYSSAL_BASALT_SLAB = registerBlock("abyssal_basalt_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_SLAB)));

        public static final DeferredBlock<Block> POLISHED_ABYSSAL_BASALT = registerBlock("polished_abyssal_basalt",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BASALT).strength(3.0F, 8.0F)));
        public static final DeferredBlock<StairBlock> POLISHED_ABYSSAL_BASALT_STAIRS = registerBlock("polished_abyssal_basalt_stairs",
                        () -> new StairBlock(POLISHED_ABYSSAL_BASALT.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_STAIRS)));
        public static final DeferredBlock<SlabBlock> POLISHED_ABYSSAL_BASALT_SLAB = registerBlock("polished_abyssal_basalt_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_SLAB)));
        public static final DeferredBlock<WallBlock> POLISHED_ABYSSAL_BASALT_WALL = registerBlock("polished_abyssal_basalt_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_WALL)));

        public static final DeferredBlock<Block> ABYSSAL_BASALT_BRICKS = registerBlock("abyssal_basalt_bricks",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_BRICKS).strength(3.5F, 9.0F).lightLevel(state -> 5)));
        public static final DeferredBlock<StairBlock> ABYSSAL_BASALT_BRICK_STAIRS = registerBlock("abyssal_basalt_brick_stairs",
                        () -> new StairBlock(ABYSSAL_BASALT_BRICKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS)));
        public static final DeferredBlock<SlabBlock> ABYSSAL_BASALT_BRICK_SLAB = registerBlock("abyssal_basalt_brick_slab",
                        () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB)));
        public static final DeferredBlock<WallBlock> ABYSSAL_BASALT_BRICK_WALL = registerBlock("abyssal_basalt_brick_wall",
                        () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE_BRICK_WALL)));

        public static final DeferredBlock<Block> BENTHIC_SPONGE = registerBlock("benthic_sponge",
                        () -> new net.ganyusbathwater.oririmod.block.custom.BenthicSpongeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SPONGE).lightLevel(state -> 7)));
        public static final DeferredBlock<Block> WET_BENTHIC_SPONGE = registerBlock("wet_benthic_sponge",
                        () -> new net.ganyusbathwater.oririmod.block.custom.WetBenthicSpongeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.WET_SPONGE).lightLevel(state -> 5)));

        public static final DeferredBlock<Block> HYDROTHERMAL_CHIMNEY = registerBlock("hydrothermal_chimney",
                        () -> new net.ganyusbathwater.oririmod.block.custom.HydrothermalChimneyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.POINTED_DRIPSTONE).lightLevel(state -> 6).noOcclusion()));

        // --- CORALS: ELDER CORAL & PETRIFIED ELDER CORAL ---
        public static final DeferredBlock<Block> PETRIFIED_ELDER_CORAL_BLOCK = registerBlock("petrified_elder_coral_block",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_TUBE_CORAL_BLOCK)));
        public static final DeferredBlock<Block> PETRIFIED_ELDER_CORAL = registerBlock("petrified_elder_coral",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralPlantBlock(null, BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_TUBE_CORAL).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> PETRIFIED_ELDER_CORAL_FAN = registerBlock("petrified_elder_coral_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralFanBlock(null, BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_TUBE_CORAL_FAN).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> PETRIFIED_ELDER_CORAL_WALL_FAN = BLOCKS.register("petrified_elder_coral_wall_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralWallFanBlock(null, BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_TUBE_CORAL_WALL_FAN).noOcclusion().noCollission()));

        public static final DeferredBlock<Block> ELDER_CORAL_BLOCK = registerBlock("elder_coral_block",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralBlock(PETRIFIED_ELDER_CORAL_BLOCK, BlockBehaviour.Properties.ofFullCopy(Blocks.TUBE_CORAL_BLOCK).lightLevel(state -> 6)));
        public static final DeferredBlock<Block> ELDER_CORAL = registerBlock("elder_coral",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralPlantBlock(PETRIFIED_ELDER_CORAL, BlockBehaviour.Properties.ofFullCopy(Blocks.TUBE_CORAL).lightLevel(state -> 8).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> ELDER_CORAL_FAN = registerBlock("elder_coral_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralFanBlock(PETRIFIED_ELDER_CORAL_FAN, BlockBehaviour.Properties.ofFullCopy(Blocks.TUBE_CORAL_FAN).lightLevel(state -> 8).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> ELDER_CORAL_WALL_FAN = BLOCKS.register("elder_coral_wall_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralWallFanBlock(PETRIFIED_ELDER_CORAL_WALL_FAN, BlockBehaviour.Properties.ofFullCopy(Blocks.TUBE_CORAL_WALL_FAN).lightLevel(state -> 8).noOcclusion().noCollission()));

        // --- CORALS: ABYSSAL CORAL CROWN & PETRIFIED ABYSSAL CORAL CROWN ---
        public static final DeferredBlock<Block> PETRIFIED_ABYSSAL_CORAL_CROWN_BLOCK = registerBlock("petrified_abyssal_coral_crown_block",
                        () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_BRAIN_CORAL_BLOCK)));
        public static final DeferredBlock<Block> PETRIFIED_ABYSSAL_CORAL_CROWN = registerBlock("petrified_abyssal_coral_crown",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralPlantBlock(null, BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_BRAIN_CORAL).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> PETRIFIED_ABYSSAL_CORAL_CROWN_FAN = registerBlock("petrified_abyssal_coral_crown_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralFanBlock(null, BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_BRAIN_CORAL_FAN).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> PETRIFIED_ABYSSAL_CORAL_CROWN_WALL_FAN = BLOCKS.register("petrified_abyssal_coral_crown_wall_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralWallFanBlock(null, BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_BRAIN_CORAL_WALL_FAN).noOcclusion().noCollission()));

        public static final DeferredBlock<Block> ABYSSAL_CORAL_CROWN_BLOCK = registerBlock("abyssal_coral_crown_block",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralBlock(PETRIFIED_ABYSSAL_CORAL_CROWN_BLOCK, BlockBehaviour.Properties.ofFullCopy(Blocks.BRAIN_CORAL_BLOCK).lightLevel(state -> 6)));
        public static final DeferredBlock<Block> ABYSSAL_CORAL_CROWN = registerBlock("abyssal_coral_crown",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralPlantBlock(PETRIFIED_ABYSSAL_CORAL_CROWN, BlockBehaviour.Properties.ofFullCopy(Blocks.BRAIN_CORAL).lightLevel(state -> 8).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> ABYSSAL_CORAL_CROWN_FAN = registerBlock("abyssal_coral_crown_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralFanBlock(PETRIFIED_ABYSSAL_CORAL_CROWN_FAN, BlockBehaviour.Properties.ofFullCopy(Blocks.BRAIN_CORAL_FAN).lightLevel(state -> 8).noOcclusion().noCollission()));
        public static final DeferredBlock<Block> ABYSSAL_CORAL_CROWN_WALL_FAN = BLOCKS.register("abyssal_coral_crown_wall_fan",
                        () -> new net.ganyusbathwater.oririmod.block.custom.ModCoralWallFanBlock(PETRIFIED_ABYSSAL_CORAL_CROWN_WALL_FAN, BlockBehaviour.Properties.ofFullCopy(Blocks.BRAIN_CORAL_WALL_FAN).lightLevel(state -> 8).noOcclusion().noCollission()));

        public static final DeferredBlock<Block> TELEPORTER_BLOCK = registerBlock("teleporter",
                        () -> new TeleporterBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().noCollission().strength(5.0f, 6.0f).requiresCorrectToolForDrops()));

        public static final DeferredBlock<Block> FOG_SOURCE = registerBlock("fog_source",
                        () -> new net.ganyusbathwater.oririmod.block.custom.FogSourceBlock(
                                        BlockBehaviour.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.NONE)
                                                        .strength(-1.0F, 3600000.8F)
                                                        .noLootTable()
                                                        .noOcclusion()
                                                        .noCollission()
                                                        .replaceable()));

        public static final DeferredBlock<Block> VOLUME_FOG_SOURCE = registerBlock("volume_fog_source",
                        () -> new net.ganyusbathwater.oririmod.block.custom.VolumeFogSourceBlock(
                                        BlockBehaviour.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.NONE)
                                                        .strength(-1.0F, 3600000.8F)
                                                        .noLootTable()
                                                        .noOcclusion()
                                                        .noCollission()
                                                        .replaceable()));

        public static final DeferredBlock<Block> DENSE_FOG_SOURCE = registerBlock("dense_fog_source",
                        () -> new net.ganyusbathwater.oririmod.block.custom.DenseFogSourceBlock(
                                        BlockBehaviour.Properties.of()
                                                        .mapColor(net.minecraft.world.level.material.MapColor.NONE)
                                                        .strength(-1.0F, 3600000.8F)
                                                        .noLootTable()
                                                        .noOcclusion()
                                                        .noCollission()
                                                        .replaceable()));

        private static <T extends Block> DeferredBlock<T> registerBlock(String name, Supplier<T> block) {
                DeferredBlock<T> toReturn = BLOCKS.register(name, block);
                registerBlockItem(name, toReturn);
                return toReturn;
        }

        private static DeferredBlock<Block> registerPottedBlock(String name, DeferredBlock<Block> plant) {
                return BLOCKS.register(name, () -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, plant,
                                BlockBehaviour.Properties.ofFullCopy(Blocks.POTTED_OAK_SAPLING)));
        }

        private static <T extends Block> void registerBlockItem(String name, DeferredBlock<T> block) {
                if (name.equals("scarlet_lily")) {
                        ModItems.ITEMS.register(name,
                                        () -> new net.minecraft.world.item.PlaceOnWaterBlockItem(block.get(),
                                                        new Item.Properties()));
                } else if (name.startsWith("upgraded_")) {
                        ModItems.ITEMS.register(name,
                                        () -> new net.ganyusbathwater.oririmod.item.custom.UpgradedSaplingItem(
                                                        block.get(), new Item.Properties()));
                } else if (name.equals("revival_shrine")) {
                        ModItems.ITEMS.register(name,
                                        () -> new net.ganyusbathwater.oririmod.item.custom.RevivalShrineBlockItem(
                                                        block.get(), new Item.Properties()));
                } else if (name.contains("forcefield_emitter")) {
                        ModItems.ITEMS.register(name,
                                        () -> new net.ganyusbathwater.oririmod.item.custom.ForcefieldEmitterBlockItem(
                                                        block.get(), new Item.Properties()));
                } else if (name.equals("fog_source") || name.equals("volume_fog_source") || name.equals("dense_fog_source")) {
                        ModItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()) {
                                @Override
                                public boolean doesSneakBypassUse(net.minecraft.world.item.ItemStack stack,
                                                net.minecraft.world.level.LevelReader level,
                                                net.minecraft.core.BlockPos pos,
                                                net.minecraft.world.entity.player.Player player) {
                                        return level.getBlockState(pos).getBlock() instanceof net.ganyusbathwater.oririmod.block.custom.FogSourceBlock;
                                }
                        });
                } else if (name.equals("elder_rope")) {
                        ModItems.ITEMS.register(name,
                                        () -> new net.ganyusbathwater.oririmod.item.custom.ElderRopeBlockItem(
                                                        block.get(), new Item.Properties()));
                } else {
                        ModItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
                }
        }

        public static void register(IEventBus eventBus) {
                BLOCKS.register(eventBus);
        }

        public static void registerPottedPlants() {
                FlowerPotBlock pot = (FlowerPotBlock) Blocks.FLOWER_POT;
                pot.addPlant(ELDER_SAPLING.getId(), POTTED_ELDER_SAPLING);
                pot.addPlant(UPGRADED_ELDER_SAPLING.getId(), POTTED_UPGRADED_ELDER_SAPLING);
                pot.addPlant(SCARLET_SAPLING.getId(), POTTED_SCARLET_SAPLING);
                pot.addPlant(UPGRADED_SCARLET_SAPLING.getId(), POTTED_UPGRADED_SCARLET_SAPLING);
                pot.addPlant(STAR_HERB.getId(), POTTED_STAR_HERB);
                pot.addPlant(SCARLET_TOOTH_LEAVES.getId(), POTTED_SCARLET_TOOTH_LEAVES);
                pot.addPlant(SCARLET_PASSION_FLOWER.getId(), POTTED_SCARLET_PASSION_FLOWER);
                pot.addPlant(UPGRADED_OAK_SAPLING.getId(), POTTED_UPGRADED_OAK_SAPLING);
                pot.addPlant(UPGRADED_SPRUCE_SAPLING.getId(), POTTED_UPGRADED_SPRUCE_SAPLING);
                pot.addPlant(UPGRADED_BIRCH_SAPLING.getId(), POTTED_UPGRADED_BIRCH_SAPLING);
                pot.addPlant(UPGRADED_JUNGLE_SAPLING.getId(), POTTED_UPGRADED_JUNGLE_SAPLING);
                pot.addPlant(UPGRADED_ACACIA_SAPLING.getId(), POTTED_UPGRADED_ACACIA_SAPLING);
                pot.addPlant(UPGRADED_DARK_OAK_SAPLING.getId(), POTTED_UPGRADED_DARK_OAK_SAPLING);
                pot.addPlant(UPGRADED_CHERRY_SAPLING.getId(), POTTED_UPGRADED_CHERRY_SAPLING);
                pot.addPlant(EPOCH_SAPLING.getId(), POTTED_EPOCH_SAPLING);
                pot.addPlant(UPGRADED_EPOCH_SAPLING.getId(), POTTED_UPGRADED_EPOCH_SAPLING);
                pot.addPlant(MYRIAD_CACTUS.getId(), POTTED_MYRIAD_CACTUS);
                
                pot.addPlant(UPGRADED_AZALEA.getId(), POTTED_UPGRADED_AZALEA);
                pot.addPlant(UPGRADED_FLOWERING_AZALEA.getId(), POTTED_UPGRADED_FLOWERING_AZALEA);
                pot.addPlant(UPGRADED_MANGROVE_PROPAGULE.getId(), POTTED_UPGRADED_MANGROVE_PROPAGULE);
                pot.addPlant(UPGRADED_RED_MUSHROOM.getId(), POTTED_UPGRADED_RED_MUSHROOM);
                pot.addPlant(UPGRADED_BROWN_MUSHROOM.getId(), POTTED_UPGRADED_BROWN_MUSHROOM);
                pot.addPlant(UPGRADED_CRIMSON_FUNGUS.getId(), POTTED_UPGRADED_CRIMSON_FUNGUS);
                pot.addPlant(UPGRADED_WARPED_FUNGUS.getId(), POTTED_UPGRADED_WARPED_FUNGUS);
                pot.addPlant(ELDER_PINE_SAPLING.getId(), POTTED_ELDER_PINE_SAPLING);
                pot.addPlant(UPGRADED_ELDER_PINE_SAPLING.getId(), POTTED_UPGRADED_ELDER_PINE_SAPLING);
                pot.addPlant(VILE_SAPLING.getId(), POTTED_VILE_SAPLING);
                pot.addPlant(UPGRADED_VILE_SAPLING.getId(), POTTED_UPGRADED_VILE_SAPLING);
        }
}