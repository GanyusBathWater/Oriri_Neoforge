package net.ganyusbathwater.oririmod.worldgen.feature;

import com.mojang.serialization.Codec;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates rare clusters (1-3 flowers) of Scarlet Passion Flower strictly on the
 * upper high dirt/grass patches (karst tower crowns & high ledges, Y >= 92) of Scarlet Karst.
 */
public class ScarletPassionFlowerFeature extends Feature<NoneFeatureConfiguration> {

    private static final int MIN_UPPER_KARST_Y = 92;

    public ScarletPassionFlowerFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        if (origin.getY() < MIN_UPPER_KARST_Y) {
            return false;
        }

        BlockState flowerState = ModBlocks.SCARLET_PASSION_FLOWER.get().defaultBlockState();
        int maxToPlace = 1 + random.nextInt(3); // 1 to 3 flowers per rare cluster
        int placed = 0;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 16 && placed < maxToPlace; attempt++) {
            int dx = random.nextInt(7) - 3;
            int dz = random.nextInt(7) - 3;
            int wx = origin.getX() + dx;
            int wz = origin.getZ() + dz;
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, wx, wz);

            if (surfaceY < MIN_UPPER_KARST_Y) {
                continue;
            }

            cursor.set(wx, surfaceY, wz);
            if (!level.isEmptyBlock(cursor)) {
                continue;
            }

            BlockState ground = level.getBlockState(cursor.below());
            if (!isUpperDirtOrGrass(ground)) {
                continue;
            }

            if (flowerState.canSurvive(level, cursor)) {
                level.setBlock(cursor, flowerState, 2);
                placed++;
            }
        }

        return placed > 0;
    }

    private static boolean isUpperDirtOrGrass(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT);
    }
}
