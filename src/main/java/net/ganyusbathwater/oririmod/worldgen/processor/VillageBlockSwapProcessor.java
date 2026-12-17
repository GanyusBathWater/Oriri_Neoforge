package net.ganyusbathwater.oririmod.worldgen.processor;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.HashMap;
import java.util.Map;

/**
 * Swaps vanilla village blocks into biome-matched Oriri blocks inside ElderwoodsVillageStructure.afterPlace.
 */
public final class VillageBlockSwapProcessor {

    private static final Map<Block, Block> ELDERWOODS_MAP = new HashMap<>();
    private static final Map<Block, Block> ELDER_HIGHLANDS_MAP = new HashMap<>();
    private static final Map<Block, Block> GOLDEN_DESERT_MAP = new HashMap<>();
    private static final Map<Block, Block> GOLDEN_SAVANNA_MAP = new HashMap<>();
    private static final Map<Block, Block> SCARLET_RUINS_MAP = new HashMap<>();

    static {
        // 1. Elderwoods: Oak -> Elder woodset (stone untouched)
        ELDERWOODS_MAP.put(Blocks.OAK_LOG, ModBlocks.ELDER_LOG_BLOCK.get());
        ELDERWOODS_MAP.put(Blocks.OAK_WOOD, ModBlocks.ELDER_STEM_BLOCK.get());
        ELDERWOODS_MAP.put(Blocks.STRIPPED_OAK_LOG, ModBlocks.STRIPPED_ELDER_LOG_BLOCK.get());
        ELDERWOODS_MAP.put(Blocks.STRIPPED_OAK_WOOD, ModBlocks.STRIPPED_ELDER_STEM_BLOCK.get());
        ELDERWOODS_MAP.put(Blocks.OAK_PLANKS, ModBlocks.ELDER_PLANKS.get());
        ELDERWOODS_MAP.put(Blocks.OAK_STAIRS, ModBlocks.ELDER_STAIRS.get());
        ELDERWOODS_MAP.put(Blocks.OAK_SLAB, ModBlocks.ELDER_SLAB.get());
        ELDERWOODS_MAP.put(Blocks.OAK_FENCE, ModBlocks.ELDER_FENCE.get());
        ELDERWOODS_MAP.put(Blocks.OAK_FENCE_GATE, ModBlocks.ELDER_GATE.get());
        ELDERWOODS_MAP.put(Blocks.OAK_DOOR, ModBlocks.ELDER_DOOR.get());
        ELDERWOODS_MAP.put(Blocks.OAK_TRAPDOOR, ModBlocks.ELDER_TRAPDOOR.get());
        ELDERWOODS_MAP.put(Blocks.OAK_LEAVES, ModBlocks.ELDER_LEAVES.get());
        ELDERWOODS_MAP.put(Blocks.OAK_SAPLING, ModBlocks.ELDER_SAPLING.get());
        ELDERWOODS_MAP.put(Blocks.POTTED_OAK_SAPLING, ModBlocks.POTTED_ELDER_SAPLING.get());
        ELDERWOODS_MAP.put(Blocks.OAK_PRESSURE_PLATE, ModBlocks.ELDER_PRESSURE_PLATE.get());

        // 2. Elder Highlands: Spruce -> Elder Pine woodset (stone untouched)
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_LOG, ModBlocks.ELDER_PINE_LOG.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_WOOD, ModBlocks.ELDER_PINE_WOOD.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.STRIPPED_SPRUCE_LOG, ModBlocks.STRIPPED_ELDER_PINE_LOG.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.STRIPPED_SPRUCE_WOOD, ModBlocks.STRIPPED_ELDER_PINE_WOOD.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_PLANKS, ModBlocks.ELDER_PINE_PLANKS.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_STAIRS, ModBlocks.ELDER_PINE_STAIRS.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_SLAB, ModBlocks.ELDER_PINE_SLAB.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_FENCE, ModBlocks.ELDER_PINE_FENCE.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_FENCE_GATE, ModBlocks.ELDER_PINE_GATE.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_DOOR, ModBlocks.ELDER_PINE_DOOR.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_TRAPDOOR, ModBlocks.ELDER_PINE_TRAPDOOR.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_LEAVES, ModBlocks.ELDER_PINE_LEAVES.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_SAPLING, ModBlocks.ELDER_PINE_SAPLING.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.POTTED_SPRUCE_SAPLING, ModBlocks.POTTED_ELDER_PINE_SAPLING.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.SPRUCE_PRESSURE_PLATE, ModBlocks.ELDER_PINE_PRESSURE_PLATE.get());
        ELDER_HIGHLANDS_MAP.put(Blocks.OAK_PRESSURE_PLATE, ModBlocks.ELDER_PINE_PRESSURE_PLATE.get());

        // 3. Golden Desert: Sandstone -> Sol Sand variants
        GOLDEN_DESERT_MAP.put(Blocks.SAND, ModBlocks.SOL_SAND.get());
        GOLDEN_DESERT_MAP.put(Blocks.SANDSTONE, ModBlocks.SOL_SANDSTONE.get());
        GOLDEN_DESERT_MAP.put(Blocks.CUT_SANDSTONE, ModBlocks.CUT_SOL_SANDSTONE.get());
        GOLDEN_DESERT_MAP.put(Blocks.CHISELED_SANDSTONE, ModBlocks.CHISELED_SOL_SANDSTONE.get());
        GOLDEN_DESERT_MAP.put(Blocks.SMOOTH_SANDSTONE, ModBlocks.SMOOTH_SOL_SANDSTONE.get());
        GOLDEN_DESERT_MAP.put(Blocks.SANDSTONE_STAIRS, ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get());
        GOLDEN_DESERT_MAP.put(Blocks.SMOOTH_SANDSTONE_STAIRS, ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get());
        GOLDEN_DESERT_MAP.put(Blocks.SANDSTONE_SLAB, ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get());
        GOLDEN_DESERT_MAP.put(Blocks.CUT_SANDSTONE_SLAB, ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get());
        GOLDEN_DESERT_MAP.put(Blocks.SMOOTH_SANDSTONE_SLAB, ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get());
        GOLDEN_DESERT_MAP.put(Blocks.SANDSTONE_WALL, ModBlocks.SOL_SANDSTONE_BRICK_WALL.get());

        // 3b. Golden Savanna: Acacia -> Epoch woodset
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_LOG, ModBlocks.EPOCH_WOOD_LOG.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_WOOD, ModBlocks.EPOCH_WOOD.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.STRIPPED_ACACIA_LOG, ModBlocks.STRIPPED_EPOCH_WOOD_LOG.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.STRIPPED_ACACIA_WOOD, ModBlocks.STRIPPED_EPOCH_WOOD.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_PLANKS, ModBlocks.EPOCH_WOOD_PLANKS.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_STAIRS, ModBlocks.EPOCH_STAIRS.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_SLAB, ModBlocks.EPOCH_SLAB.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_FENCE, ModBlocks.EPOCH_FENCE.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_FENCE_GATE, ModBlocks.EPOCH_GATE.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_DOOR, ModBlocks.EPOCH_DOOR.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_TRAPDOOR, ModBlocks.EPOCH_TRAPDOOR.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_PRESSURE_PLATE, ModBlocks.EPOCH_PRESSURE_PLATE.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_BUTTON, ModBlocks.EPOCH_BUTTON.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.OAK_PRESSURE_PLATE, ModBlocks.EPOCH_PRESSURE_PLATE.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.ACACIA_SAPLING, ModBlocks.EPOCH_SAPLING.get());
        GOLDEN_SAVANNA_MAP.put(Blocks.POTTED_ACACIA_SAPLING, ModBlocks.POTTED_EPOCH_SAPLING.get());

        // 4. Scarlet Ruins: Oak + Stone -> Scarlet Wood + Scarlet Stone variants
        SCARLET_RUINS_MAP.put(Blocks.OAK_LOG, ModBlocks.SCARLET_LOG.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_WOOD, ModBlocks.SCARLET_LOG.get());
        SCARLET_RUINS_MAP.put(Blocks.STRIPPED_OAK_LOG, ModBlocks.STRIPPED_SCARLET_LOG.get());
        SCARLET_RUINS_MAP.put(Blocks.STRIPPED_OAK_WOOD, ModBlocks.STRIPPED_SCARLET_LOG.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_PLANKS, ModBlocks.SCARLET_PLANKS.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_STAIRS, ModBlocks.SCARLET_STAIRS.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_SLAB, ModBlocks.SCARLET_SLAB.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_FENCE, ModBlocks.SCARLET_FENCE.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_FENCE_GATE, ModBlocks.SCARLET_GATE.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_DOOR, ModBlocks.SCARLET_DOOR.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_TRAPDOOR, ModBlocks.SCARLET_TRAPDOOR.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_SAPLING, ModBlocks.SCARLET_SAPLING.get());
        SCARLET_RUINS_MAP.put(Blocks.POTTED_OAK_SAPLING, ModBlocks.POTTED_SCARLET_SAPLING.get());
        SCARLET_RUINS_MAP.put(Blocks.OAK_PRESSURE_PLATE, ModBlocks.SCARLET_PRESSURE_PLATE.get());
        SCARLET_RUINS_MAP.put(Blocks.STONE_PRESSURE_PLATE, ModBlocks.SCARLET_STONE_PRESSURE_PLATE.get());
        SCARLET_RUINS_MAP.put(Blocks.COBBLESTONE, ModBlocks.SCARLET_STONE.get());
        SCARLET_RUINS_MAP.put(Blocks.MOSSY_COBBLESTONE, ModBlocks.MOSSY_SCARLET_STONE_BRICKS.get());
        SCARLET_RUINS_MAP.put(Blocks.STONE, ModBlocks.SCARLET_STONE.get());
        SCARLET_RUINS_MAP.put(Blocks.SMOOTH_STONE, ModBlocks.SMOOTH_SCARLET_STONE.get());
        SCARLET_RUINS_MAP.put(Blocks.SMOOTH_STONE_SLAB, ModBlocks.SMOOTH_SCARLET_STONE_SLAB.get());
        SCARLET_RUINS_MAP.put(Blocks.STONE_BRICKS, ModBlocks.SCARLET_STONE_BRICKS.get());
        SCARLET_RUINS_MAP.put(Blocks.MOSSY_STONE_BRICKS, ModBlocks.MOSSY_SCARLET_STONE_BRICKS.get());
        SCARLET_RUINS_MAP.put(Blocks.CRACKED_STONE_BRICKS, ModBlocks.CRACKED_SCARLET_STONE_BRICKS.get());
        SCARLET_RUINS_MAP.put(Blocks.CHISELED_STONE_BRICKS, ModBlocks.CHISELED_SCARLET_STONE_BRICKS.get());
        SCARLET_RUINS_MAP.put(Blocks.COBBLESTONE_STAIRS, ModBlocks.SCARLET_STONE_STAIRS.get());
        SCARLET_RUINS_MAP.put(Blocks.COBBLESTONE_SLAB, ModBlocks.SCARLET_STONE_SLAB.get());
        SCARLET_RUINS_MAP.put(Blocks.COBBLESTONE_WALL, ModBlocks.SCARLET_STONE_BRICK_WALL.get());
        SCARLET_RUINS_MAP.put(Blocks.STONE_BRICK_STAIRS, ModBlocks.SCARLET_STONE_BRICK_STAIRS.get());
        SCARLET_RUINS_MAP.put(Blocks.STONE_BRICK_SLAB, ModBlocks.SCARLET_STONE_BRICK_SLAB.get());
        SCARLET_RUINS_MAP.put(Blocks.STONE_BRICK_WALL, ModBlocks.SCARLET_STONE_BRICK_WALL.get());
        SCARLET_RUINS_MAP.put(Blocks.WATER, ModFluids.BLOOD_WATER_BLOCK.get());
    }

    private VillageBlockSwapProcessor() {
    }

    public static void applyToBox(WorldGenLevel level, BoundingBox box, String variant, RandomSource random) {
        Map<Block, Block> map = switch (variant) {
            case "elderwoods" -> ELDERWOODS_MAP;
            case "elder_highlands" -> ELDER_HIGHLANDS_MAP;
            case "golden_desert" -> GOLDEN_DESERT_MAP;
            case "golden_savanna" -> GOLDEN_SAVANNA_MAP;
            case "scarlet_ruins" -> SCARLET_RUINS_MAP;
            default -> null;
        };
        if (map == null) {
            return;
        }

        boolean isRuins = "scarlet_ruins".equals(variant);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    cursor.set(x, y, z);
                    BlockState current = level.getBlockState(cursor);
                    if (current.isAir()) continue;

                    Block mapped = map.get(current.getBlock());
                    if (mapped == null) continue;

                    if (isRuins && y > box.minY() + 1) {
                        float r = random.nextFloat();
                        if (mapped == ModBlocks.SCARLET_STONE_BRICKS.get() && r < 0.35F) {
                            mapped = (r < 0.18F) ? ModBlocks.CRACKED_SCARLET_STONE_BRICKS.get()
                                    : ModBlocks.MOSSY_SCARLET_STONE_BRICKS.get();
                        } else if ((mapped == ModBlocks.SCARLET_STAIRS.get() || mapped == ModBlocks.SCARLET_PLANKS.get())
                                && r < 0.14F) {
                            level.setBlock(cursor, (r < 0.04F) ? Blocks.COBWEB.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                            continue;
                        }
                    }

                    BlockState next = copyMatchingProperties(current, mapped);
                    level.setBlock(cursor, next, 2);
                }
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState copyMatchingProperties(BlockState source, Block targetBlock) {
        BlockState target = targetBlock.defaultBlockState();
        for (Property prop : source.getProperties()) {
            if (target.hasProperty(prop)) {
                target = target.setValue(prop, source.getValue(prop));
            }
        }
        return target;
    }
}
