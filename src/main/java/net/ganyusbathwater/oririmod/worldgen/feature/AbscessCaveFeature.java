package net.ganyusbathwater.oririmod.worldgen.feature;

import com.mojang.serialization.Codec;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.block.custom.FleshHydrationHelper;
import net.ganyusbathwater.oririmod.block.custom.PusSacBushBlock;
import net.ganyusbathwater.oririmod.worldgen.AbscessCaveCarverHelper;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * Chunk-level underground decorator for Abscess Caves:
 * 1) Synchronizes Flesh Stone <-> Necrotic Flesh Stone hydration around Scarlet Pus / Blood Water.
 * 2) Embeds rare Sepsis Ore Block veins strictly inside hydrated Flesh Stone (so ore starts alive & wet).
 * 3) Stretches walk-through Purulent Membrane curtains floor-to-ceiling, anchored by Pus Sludge collars.
 * 4) Places glowing multi-face Pus Veins across walls/ceilings/floors.
 * 5) Populates hydrated Flesh Stone shelves with harvestable Pus Sac Bushes.
 */
public class AbscessCaveFeature extends Feature<NoneFeatureConfiguration> {

    private static final Direction[] DIRECTIONS = Direction.values();

    public AbscessCaveFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();

        int chunkMinX = (origin.getX() >> 4) << 4;
        int chunkMinZ = (origin.getZ() >> 4) << 4;

        Block fleshStoneBlock = ModBlocks.FLESH_STONE.get();
        Block necroticStoneBlock = ModBlocks.NECROTIC_FLESH_STONE.get();
        BlockState fleshStone = fleshStoneBlock.defaultBlockState();
        BlockState necroticStone = necroticStoneBlock.defaultBlockState();
        BlockState sepsisOre = ModBlocks.SEPSIS_ORE_BLOCK.get().defaultBlockState();
        BlockState pusSludge = ModBlocks.PUS_SLUDGE.get().defaultBlockState();
        BlockState pusVeinsBase = ModBlocks.PUS_VEINS.get().defaultBlockState();
        BlockState pusBushBase = ModBlocks.PUS_SAC_BUSH.get().defaultBlockState();

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos adj = new BlockPos.MutableBlockPos();

        List<BlockPos> hydratedWallCandidates = new ArrayList<>();
        List<BlockPos> veinAirCandidates = new ArrayList<>();
        List<BlockPos> bushFloorCandidates = new ArrayList<>();
        List<int[]> curtainSpanCandidates = new ArrayList<>(); // [wx, floorY, ceilY, wz]

        int bandMinY = Math.max(AbscessCaveCarverHelper.MIN_ABSCESS_Y, origin.getY() - 24);
        int bandMaxY = origin.getY() + 24;
        boolean foundAnyAbscess = false;

        // Pass 1: Scan local vertical band for Abscess Caves cavities, synchronize hydration, and gather feature spots
        for (int lx = 1; lx < 15; lx++) {
            int wx = chunkMinX + lx;
            for (int lz = 1; lz < 15; lz++) {
                int wz = chunkMinZ + lz;
                int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, wx, wz);
                int maxY = Math.min(bandMaxY, Math.min(level.getMaxBuildHeight() - 4, surfaceY - AbscessCaveCarverHelper.SURFACE_COVER_DEPTH));
                if (maxY <= bandMinY + 3) {
                    continue;
                }

                int airRunStart = Integer.MIN_VALUE;

                for (int y = bandMinY; y <= maxY; y++) {
                    cursor.set(wx, y, wz);
                    BlockState state = level.getBlockState(cursor);

                    boolean isFlesh = state.is(fleshStoneBlock);
                    boolean isNecrotic = state.is(necroticStoneBlock);

                    if (isFlesh || isNecrotic) {
                        foundAnyAbscess = true;

                        // Close air run if we just hit a ceiling
                        if (airRunStart != Integer.MIN_VALUE) {
                            int spanH = y - airRunStart;
                            if (spanH >= 4 && spanH <= 16 && (lx >= 3 && lx <= 12 && lz >= 3 && lz <= 12)) {
                                curtainSpanCandidates.add(new int[]{wx, airRunStart, y - 1, wz});
                            }
                            airRunStart = Integer.MIN_VALUE;
                        }

                        // Only run hydration & ore checks on blocks touching air or fluid (exposed cave shell)
                        if (isExposedToCavity(level, cursor, adj)) {
                            boolean hydrated = FleshHydrationHelper.isHydrated(level, cursor);
                            if (hydrated && isNecrotic) {
                                level.setBlock(cursor, fleshStone, 2);
                                isFlesh = true;
                            } else if (!hydrated && isFlesh) {
                                level.setBlock(cursor, necroticStone, 2);
                                isFlesh = false;
                            }

                            if (isFlesh && random.nextInt(14) == 0) {
                                hydratedWallCandidates.add(cursor.immutable());
                            }
                        }
                    } else if (state.isAir()) {
                        if (level.getBiome(cursor).is(ElderwoodsBiomeSource.ABSCESS_CAVES_KEY)) {
                            foundAnyAbscess = true;
                            if (airRunStart == Integer.MIN_VALUE) {
                                BlockState below = level.getBlockState(adj.set(wx, y - 1, wz));
                                if (below.is(fleshStoneBlock) || below.is(necroticStoneBlock)) {
                                    airRunStart = y;
                                }
                            }

                            // Candidate for Pus Sac Bush on hydrated Flesh Stone floor
                            BlockState below = level.getBlockState(adj.set(wx, y - 1, wz));
                            if (below.is(fleshStoneBlock) && random.nextInt(22) == 0) {
                                bushFloorCandidates.add(cursor.immutable());
                            }

                            // Candidate for glowing Pus Veins on adjacent flesh/necrotic walls/ceilings/floors
                            if (random.nextInt(9) == 0) {
                                veinAirCandidates.add(cursor.immutable());
                            }
                        } else {
                            airRunStart = Integer.MIN_VALUE;
                        }
                    } else {
                        // Fluid or other block resets air run, unless Scarlet Pus can anchor a curtain above it
                        if (FleshHydrationHelper.isScarletFluid(state.getFluidState())) {
                            airRunStart = Integer.MIN_VALUE;
                        } else {
                            airRunStart = Integer.MIN_VALUE;
                        }
                    }
                }
            }
        }

        if (!foundAnyAbscess) {
            return false;
        }

        // Pass 2: Rare Sepsis Ore Block veins (strictly replacing hydrated Flesh Stone!)
        int maxOreVeins = 1 + random.nextInt(3); // 1-3 small veins per Abscess chunk
        int veinsPlaced = 0;
        for (int i = 0; i < hydratedWallCandidates.size() && veinsPlaced < maxOreVeins; i++) {
            BlockPos center = hydratedWallCandidates.get(random.nextInt(hydratedWallCandidates.size()));
            if (!level.getBlockState(center).is(fleshStoneBlock) || !FleshHydrationHelper.isHydrated(level, center)) {
                continue;
            }
            int veinSize = 1 + random.nextInt(3); // 1-3 blocks per vein
            level.setBlock(center, sepsisOre, 2);
            int placedInVein = 1;

            for (int tries = 0; tries < 8 && placedInVein < veinSize; tries++) {
                Direction d = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
                BlockPos next = center.relative(d);
                if (level.getBlockState(next).is(fleshStoneBlock) && FleshHydrationHelper.isHydrated(level, next)) {
                    level.setBlock(next, sepsisOre, 2);
                    placedInVein++;
                }
            }
            veinsPlaced++;
        }

        // Pass 3: Floor-to-ceiling Purulent Membrane curtains with Pus Sludge anchor collars
        int maxCurtains = Math.min(3, 1 + random.nextInt(3));
        int curtainsPlaced = 0;
        for (int attempt = 0; attempt < 12 && curtainsPlaced < maxCurtains && !curtainSpanCandidates.isEmpty(); attempt++) {
            int[] span = curtainSpanCandidates.get(random.nextInt(curtainSpanCandidates.size()));
            if (placeMembraneCurtain(level, random, span[0], span[1], span[2], span[3],
                    fleshStoneBlock, necroticStoneBlock, pusSludge)) {
                curtainsPlaced++;
            }
        }

        // Pass 4: Glowing multi-face Pus Veins across walls, ceilings, and floors
        int maxVeins = Math.min(38, veinAirCandidates.size());
        for (int i = 0; i < maxVeins; i++) {
            BlockPos airPos = veinAirCandidates.get(i);
            if (!level.getBlockState(airPos).isAir()) {
                continue;
            }
            BlockState veinState = pusVeinsBase;
            boolean attached = false;
            for (Direction dir : DIRECTIONS) {
                BlockState neighbor = level.getBlockState(airPos.relative(dir));
                if ((neighbor.is(fleshStoneBlock) || neighbor.is(necroticStoneBlock))
                        && neighbor.isFaceSturdy(level, airPos.relative(dir), dir.getOpposite())) {
                    veinState = veinState.setValue(MultifaceBlock.getFaceProperty(dir), true);
                    attached = true;
                }
            }
            if (attached) {
                level.setBlock(airPos, veinState, 2);
            }
        }

        // Pass 5: Pus Sac Bushes on hydrated Flesh Stone shelves
        int maxBushes = Math.min(6, bushFloorCandidates.size());
        for (int i = 0; i < maxBushes; i++) {
            BlockPos bushPos = bushFloorCandidates.get(i);
            if (!level.getBlockState(bushPos).isAir()) {
                continue;
            }
            if (!level.getBlockState(bushPos.below()).is(fleshStoneBlock)) {
                continue;
            }
            int roll = random.nextInt(10);
            int age = (roll < 5) ? 2 : (roll < 8 ? 1 : 0);
            BlockState placedBush = pusBushBase.setValue(PusSacBushBlock.AGE, age);
            if (placedBush.canSurvive(level, bushPos)) {
                level.setBlock(bushPos, placedBush, 2);
            }
        }

        return true;
    }

    private static boolean placeMembraneCurtain(
            WorldGenLevel level,
            RandomSource random,
            int originX, int floorY, int ceilY, int originZ,
            Block fleshStoneBlock, Block necroticStoneBlock, BlockState pusSludge
    ) {
        boolean alongX = random.nextBoolean();
        int halfWidth = 1 + random.nextInt(3); // 3 to 7 blocks wide
        int dxStep = alongX ? 1 : 0;
        int dzStep = alongX ? 0 : 1;

        BlockState membraneBase = ModBlocks.PURULENT_MEMBRANE.get().defaultBlockState();
        List<BlockPos> placedMembranes = new ArrayList<>();
        List<BlockPos> floorAnchors = new ArrayList<>();

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int step = -halfWidth; step <= halfWidth; step++) {
            int wx = originX + step * dxStep;
            int wz = originZ + step * dzStep;

            // Find local floor and ceiling within ±3 blocks of origin span so curtain hugs curved blister domes
            int localBottom = findLocalAirBound(level, wx, floorY, wz, -1, 4);
            int localTop = findLocalAirBound(level, wx, ceilY, wz, 1, 4);
            if (localBottom == Integer.MIN_VALUE || localTop == Integer.MIN_VALUE || localTop - localBottom < 3) {
                continue;
            }

            // Slight organic raggedness on the outer edges of the membrane curtain
            boolean outerEdge = Math.abs(step) == halfWidth;
            for (int y = localBottom; y <= localTop; y++) {
                if (outerEdge && y > localBottom + 1 && y < localTop - 1 && random.nextFloat() < 0.35F) {
                    continue;
                }
                cursor.set(wx, y, wz);
                if (level.getBlockState(cursor).isAir()) {
                    placedMembranes.add(cursor.immutable());
                }
            }
            floorAnchors.add(new BlockPos(wx, localBottom - 1, wz));
        }

        if (placedMembranes.size() < 6) {
            return false;
        }

        // First place all membrane blocks
        for (BlockPos mp : placedMembranes) {
            level.setBlock(mp, membraneBase, 2);
        }

        // Update pane connection properties so adjacent membranes & walls stitch cleanly together
        for (BlockPos mp : placedMembranes) {
            BlockState updated = membraneBase
                    .setValue(IronBarsBlock.NORTH, canMembraneConnect(level, mp.north(), Direction.SOUTH))
                    .setValue(IronBarsBlock.SOUTH, canMembraneConnect(level, mp.south(), Direction.NORTH))
                    .setValue(IronBarsBlock.EAST, canMembraneConnect(level, mp.east(), Direction.WEST))
                    .setValue(IronBarsBlock.WEST, canMembraneConnect(level, mp.west(), Direction.EAST));
            level.setBlock(mp, updated, 2);
        }

        // Cluster Pus Sludge around the base/anchor blocks of the Purulent Membrane
        for (BlockPos anchor : floorAnchors) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    if (Math.abs(ox) + Math.abs(oz) > 1 && random.nextFloat() < 0.55F) {
                        continue;
                    }
                    BlockPos sludgePos = anchor.offset(ox, 0, oz);
                    BlockState existing = level.getBlockState(sludgePos);
                    if ((existing.is(fleshStoneBlock) || existing.is(necroticStoneBlock))
                            && !level.getBlockState(sludgePos.above()).isSolidRender(level, sludgePos.above())) {
                        level.setBlock(sludgePos, pusSludge, 2);
                    }
                }
            }
        }

        return true;
    }

    private static int findLocalAirBound(WorldGenLevel level, int wx, int startY, int wz, int dirY, int maxSearch) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(wx, startY, wz);
        if (!level.getBlockState(p).isAir()) {
            // Walk opposite direction briefly to enter air
            for (int i = 1; i <= 3; i++) {
                p.setY(startY - dirY * i);
                if (level.getBlockState(p).isAir()) {
                    startY = p.getY();
                    break;
                }
            }
            if (!level.getBlockState(p).isAir()) {
                return Integer.MIN_VALUE;
            }
        }
        int lastAirY = startY;
        for (int i = 1; i <= maxSearch; i++) {
            int testY = startY + dirY * i;
            p.setY(testY);
            if (level.getBlockState(p).isAir()) {
                lastAirY = testY;
            } else {
                return lastAirY;
            }
        }
        return lastAirY;
    }

    private static boolean canMembraneConnect(WorldGenLevel level, BlockPos neighborPos, Direction dirToMembrane) {
        BlockState ns = level.getBlockState(neighborPos);
        if (ns.is(ModBlocks.PURULENT_MEMBRANE.get())) {
            return true;
        }
        return !ns.isAir() && ns.isFaceSturdy(level, neighborPos, dirToMembrane);
    }

    private static boolean isExposedToCavity(WorldGenLevel level, BlockPos pos, BlockPos.MutableBlockPos adj) {
        for (Direction d : DIRECTIONS) {
            adj.setWithOffset(pos, d);
            BlockState s = level.getBlockState(adj);
            if (s.isAir() || !s.getFluidState().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
