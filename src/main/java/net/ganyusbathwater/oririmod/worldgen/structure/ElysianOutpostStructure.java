package net.ganyusbathwater.oririmod.worldgen.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.Optional;

/**
 * Places a hanging Jigsaw outpost beneath the Elysian Abyss cave ceiling.
 * Scans the chunk's NoiseColumn for a tall open cavern (>= 26 blocks tall) inside
 * oririmod:elysian_abyss and anchors the start pool just below the ceiling.
 */
public class ElysianOutpostStructure extends Structure {

    public static final MapCodec<ElysianOutpostStructure> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    settingsCodec(instance),
                    StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
                    Codec.intRange(1, 10).fieldOf("size").forGetter(s -> s.size),
                    Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
                    Codec.intRange(1, 32).optionalFieldOf("ceiling_drop", 14).forGetter(s -> s.ceilingDrop)
            ).apply(instance, ElysianOutpostStructure::new)
    );

    private final Holder<StructureTemplatePool> startPool;
    private final int size;
    private final int maxDistanceFromCenter;
    private final int ceilingDrop;

    public ElysianOutpostStructure(
            StructureSettings settings,
            Holder<StructureTemplatePool> startPool,
            int size,
            int maxDistanceFromCenter,
            int ceilingDrop) {
        super(settings);
        this.startPool = startPool;
        this.size = size;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.ceilingDrop = ceilingDrop;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();

        int bestCeilingY = Integer.MIN_VALUE;
        int bestSpan = 0;

        if (context.chunkGenerator() instanceof ElderwoodsChunkGenerator ecg) {
            int[] bounds = new int[2];
            if (ecg.getElysianCavernBounds(x, z, context.randomState(), bounds)) {
                bestSpan = bounds[1] - bounds[0];
                bestCeilingY = bounds[1];

                // Fast 8-point clearance check around the outpost (4 cardinal @ 20, 4 diagonal @ 36)
                int proposedStartY = bestCeilingY - this.ceilingDrop;
                int[] ringBounds = new int[2];
                int[][] ringOffsets = {
                        { 20, 0 }, { -20, 0 }, { 0, 20 }, { 0, -20 },
                        { 25, 25 }, { -25, 25 }, { 25, -25 }, { -25, -25 }
                };
                for (int[] off : ringOffsets) {
                    if (!ecg.getElysianCavernBounds(x + off[0], z + off[1], context.randomState(), ringBounds)
                            || ringBounds[1] < proposedStartY + 20
                            || ringBounds[0] > proposedStartY - 10) {
                        return Optional.empty();
                    }
                }
            }
        } else {
            NoiseColumn col = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
            int minY = Math.max(context.heightAccessor().getMinBuildHeight() + 4, -96);
            int maxY = Math.min(context.heightAccessor().getMaxBuildHeight() - 8, 70);

            int currentSpan = 0;
            int currentTopAirY = Integer.MIN_VALUE;
            for (int y = maxY; y >= minY; y--) {
                BlockState st = col.getBlock(y);
                if (st.isAir()) {
                    if (currentSpan == 0) {
                        currentTopAirY = y;
                    }
                    currentSpan++;
                } else {
                    if (currentSpan > bestSpan && currentTopAirY < maxY) {
                        bestSpan = currentSpan;
                        bestCeilingY = currentTopAirY + 1;
                    }
                    currentSpan = 0;
                }
            }
        }

        if (bestSpan < 26 || bestCeilingY == Integer.MIN_VALUE) {
            return Optional.empty();
        }

        int startY = bestCeilingY - this.ceilingDrop;
        BlockPos startPos = new BlockPos(x, startY, z);

        Optional<GenerationStub> generated = JigsawPlacement.addPieces(
                context,
                this.startPool,
                Optional.empty(),
                this.size,
                startPos,
                false,
                Optional.empty(),
                this.maxDistanceFromCenter,
                PoolAliasLookup.EMPTY,
                DimensionPadding.ZERO,
                LiquidSettings.IGNORE_WATERLOGGING
        );
        if (generated.isEmpty()) {
            return Optional.empty();
        }

        if (context.chunkGenerator() instanceof ElderwoodsChunkGenerator ecg) {
            StructurePiecesBuilder builder = generated.get().getPiecesBuilder();
            PiecesContainer container = builder.build();
            int[] pieceBounds = new int[2];
            for (StructurePiece piece : container.pieces()) {
                BoundingBox box = piece.getBoundingBox();
                int cx = box.getCenter().getX();
                int cz = box.getCenter().getZ();
                int[][] pts = { { cx, cz }, { box.minX(), box.minZ() }, { box.maxX(), box.maxZ() } };
                for (int[] pt : pts) {
                    if (!ecg.getElysianCavernBounds(pt[0], pt[1], context.randomState(), pieceBounds)
                            || box.maxY() >= pieceBounds[1]
                            || box.minY() <= pieceBounds[0] + 1) {
                        return Optional.empty();
                    }
                }
            }
            return Optional.of(new Structure.GenerationStub(generated.get().position(), Either.right(builder)));
        }

        return generated;
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.ELYSIAN_OUTPOST.get();
    }
}
