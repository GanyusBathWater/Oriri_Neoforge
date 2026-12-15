package net.ganyusbathwater.oririmod.worldgen.processor;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.worldgen.ModStructureProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Replaces glazed terracotta placeholder blocks in Elysian Outpost structures
 * with randomized ores, raw ore blocks, and metal/diamond blocks.
 */
public class ElysianOreClusterProcessor extends StructureProcessor {

    public static final ElysianOreClusterProcessor INSTANCE = new ElysianOreClusterProcessor();
    public static final MapCodec<ElysianOreClusterProcessor> CODEC = MapCodec.unit(INSTANCE);

    private ElysianOreClusterProcessor() {
    }

    @Nullable
    @Override
    public StructureTemplate.StructureBlockInfo processBlock(
            LevelReader level,
            BlockPos offset,
            BlockPos pos,
            StructureTemplate.StructureBlockInfo blockInfo,
            StructureTemplate.StructureBlockInfo relativeBlockInfo,
            StructurePlaceSettings settings) {

        BlockState state = relativeBlockInfo.state();
        BlockPos worldPos = relativeBlockInfo.pos();
        RandomSource rng = settings.getRandom(worldPos);

        if (state.is(Blocks.BLUE_GLAZED_TERRACOTTA) || state.is(Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA)) {
            boolean deepslate = worldPos.getY() < 0;
            BlockState replacement = switch (rng.nextInt(6)) {
                case 0 -> (deepslate ? Blocks.DEEPSLATE_IRON_ORE : Blocks.IRON_ORE).defaultBlockState();
                case 1 -> (deepslate ? Blocks.DEEPSLATE_COPPER_ORE : Blocks.COPPER_ORE).defaultBlockState();
                case 2 -> (deepslate ? Blocks.DEEPSLATE_GOLD_ORE : Blocks.GOLD_ORE).defaultBlockState();
                case 3 -> (deepslate ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DIAMOND_ORE).defaultBlockState();
                case 4 -> (deepslate ? Blocks.DEEPSLATE_REDSTONE_ORE : Blocks.REDSTONE_ORE).defaultBlockState();
                default -> (deepslate ? ModBlocks.DEEPSLATE_JADE_ORE : ModBlocks.JADE_ORE).get().defaultBlockState();
            };
            return new StructureTemplate.StructureBlockInfo(worldPos, replacement, null);
        }

        if (state.is(Blocks.RED_GLAZED_TERRACOTTA) || state.is(Blocks.YELLOW_GLAZED_TERRACOTTA)) {
            BlockState replacement = switch (rng.nextInt(3)) {
                case 0 -> Blocks.RAW_COPPER_BLOCK.defaultBlockState();
                case 1 -> Blocks.RAW_IRON_BLOCK.defaultBlockState();
                default -> Blocks.RAW_GOLD_BLOCK.defaultBlockState();
            };
            return new StructureTemplate.StructureBlockInfo(worldPos, replacement, null);
        }

        if (state.is(Blocks.ORANGE_GLAZED_TERRACOTTA)) {
            BlockState replacement;
            if (rng.nextFloat() < 0.10F) {
                replacement = Blocks.DIAMOND_BLOCK.defaultBlockState();
            } else {
                replacement = switch (rng.nextInt(3)) {
                    case 0 -> Blocks.COPPER_BLOCK.defaultBlockState();
                    case 1 -> Blocks.IRON_BLOCK.defaultBlockState();
                    default -> Blocks.GOLD_BLOCK.defaultBlockState();
                };
            }
            return new StructureTemplate.StructureBlockInfo(worldPos, replacement, null);
        }

        return relativeBlockInfo;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureProcessors.ELYSIAN_ORE_CLUSTER.get();
    }
}
