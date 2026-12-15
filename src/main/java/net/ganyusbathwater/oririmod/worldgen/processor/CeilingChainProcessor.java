package net.ganyusbathwater.oririmod.worldgen.processor;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.worldgen.ModStructureProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Extends vertical minecraft:chain anchor blocks straight upward until they hit
 * solid cave ceiling rock (up to 48 blocks), similar to vanilla Mineshafts.
 */
public class CeilingChainProcessor extends StructureProcessor {

    public static final CeilingChainProcessor INSTANCE = new CeilingChainProcessor();
    public static final MapCodec<CeilingChainProcessor> CODEC = MapCodec.unit(INSTANCE);
    private static final int MAX_CHAIN_LENGTH = 48;

    private CeilingChainProcessor() {
    }

    @Override
    public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(
            ServerLevelAccessor level,
            BlockPos offset,
            BlockPos pos,
            List<StructureTemplate.StructureBlockInfo> originalBlockInfos,
            List<StructureTemplate.StructureBlockInfo> processedBlockInfos,
            StructurePlaceSettings settings) {

        if (processedBlockInfos.isEmpty()) {
            return processedBlockInfos;
        }

        Set<BlockPos> structurePositions = new HashSet<>(processedBlockInfos.size());
        for (StructureTemplate.StructureBlockInfo info : processedBlockInfos) {
            structurePositions.add(info.pos());
        }

        BoundingBox chunkBox = settings.getBoundingBox();
        int maxBuildY = level.getMaxBuildHeight() - 1;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (StructureTemplate.StructureBlockInfo info : processedBlockInfos) {
            BlockState state = info.state();
            if (!state.is(Blocks.CHAIN)) continue;
            if (state.hasProperty(ChainBlock.AXIS) && state.getValue(ChainBlock.AXIS) != Direction.Axis.Y) continue;

            BlockPos bp = info.pos();
            if (chunkBox != null && !chunkBox.isInside(bp)) continue;

            // Only extend from the top-most chain block of a vertical column
            if (structurePositions.contains(bp.above())) continue;

            int ceilingDist = -1;
            for (int dy = 1; dy <= MAX_CHAIN_LENGTH; dy++) {
                int y = bp.getY() + dy;
                if (y > maxBuildY) break;
                cursor.set(bp.getX(), y, bp.getZ());
                BlockState above = level.getBlockState(cursor);
                if (!above.isAir() && !above.canBeReplaced()) {
                    ceilingDist = dy;
                    break;
                }
            }

            if (ceilingDist <= 1) continue;

            BlockState chainState = Blocks.CHAIN.defaultBlockState()
                    .setValue(ChainBlock.AXIS, Direction.Axis.Y)
                    .setValue(ChainBlock.WATERLOGGED, false);

            for (int dy = 1; dy < ceilingDist; dy++) {
                cursor.set(bp.getX(), bp.getY() + dy, bp.getZ());
                BlockState existing = level.getBlockState(cursor);
                if (existing.isAir() || existing.canBeReplaced()) {
                    level.setBlock(cursor, chainState, 2);
                }
            }
        }

        return processedBlockInfos;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureProcessors.CEILING_CHAIN.get();
    }
}
