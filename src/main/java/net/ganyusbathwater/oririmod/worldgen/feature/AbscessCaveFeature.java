package net.ganyusbathwater.oririmod.worldgen.feature;

import com.mojang.serialization.Codec;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.block.custom.PusSacBushBlock;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.custom.AbscessHeartEntity;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.ganyusbathwater.oririmod.scarlet.AbscessCoreSavedData;
import net.ganyusbathwater.oririmod.worldgen.AbscessCaveCarverHelper;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Chunk-level underground decorator for Abscess Caves:
 * 1) Keeps the cave living Flesh Stone while its central Abscess Heart miniboss is alive.
 * 2) Places physically verified, flush, 100%-enclosed recessed Scarlet Pus floor pools
 *    (zero floating pools, zero leaking waterfalls).
 * 3) Embeds rare Sepsis Ore Block veins inside exposed living Flesh Stone walls.
 * 4) Stretches walk-through Purulent Membrane curtains floor-to-ceiling, anchored by Pus Sludge collars.
 * 5) Places glowing multi-face Pus Veins across walls/ceilings/floors.
 * 6) Populates living Flesh Stone floors with harvestable Pus Sac Bushes.
 * 7) Spawns the single central Abscess Heart miniboss inside the larger Heart Chamber of each pocket.
 */
public class AbscessCaveFeature extends Feature<NoneFeatureConfiguration> {

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Direction[] HORIZONTAL = new Direction[]{
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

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
        long worldSeed = level.getSeed();

        AbscessCaveCarverHelper.CoreSiteValidator coreValidator = AbscessCoreSavedData.getValidator(level.getLevel());
        AbscessCaveCarverHelper.PocketInfo chunkCore = AbscessCaveCarverHelper.getCoreInChunk(
                chunkMinX, chunkMinZ, worldSeed, coreValidator);

        Block fleshStoneBlock = ModBlocks.FLESH_STONE.get();
        Block necroticStoneBlock = ModBlocks.NECROTIC_FLESH_STONE.get();
        BlockState sepsisOre = ModBlocks.SEPSIS_ORE_BLOCK.get().defaultBlockState();
        BlockState pusSludge = ModBlocks.PUS_SLUDGE.get().defaultBlockState();
        BlockState pusVeinsBase = ModBlocks.PUS_VEINS.get().defaultBlockState();
        BlockState pusBushBase = ModBlocks.PUS_SAC_BUSH.get().defaultBlockState();
        BlockState scarletPus = ModFluids.SCARLET_PUS_BLOCK.get().defaultBlockState();

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos adj = new BlockPos.MutableBlockPos();

        List<BlockPos> livingWallCandidates = new ArrayList<>();
        List<BlockPos> veinAirCandidates = new ArrayList<>();
        List<BlockPos> bushFloorCandidates = new ArrayList<>();
        List<BlockPos> naturalDipCandidates = new ArrayList<>();
        List<BlockPos> flatFloorCandidates = new ArrayList<>();
        List<int[]> curtainSpanCandidates = new ArrayList<>(); // [wx, floorY, ceilY, wz]

        int bandMinY = Math.max(AbscessCaveCarverHelper.MIN_ABSCESS_Y, origin.getY() - 24);
        int bandMaxY = origin.getY() + 24;
        boolean foundAnyAbscess = false;

        // Pass 1: Scan local vertical band for Abscess Caves cavities and gather feature spots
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

                    // Keep the immediate boss heart arena center clean of random clutter curtains/pools/bushes
                    boolean inHeartSanctum = chunkCore != null
                            && Math.abs(wx - chunkCore.coreX()) <= 8
                            && Math.abs(wz - chunkCore.coreZ()) <= 8
                            && Math.abs(y - chunkCore.coreY()) <= 9;

                    if (isFlesh || isNecrotic) {
                        foundAnyAbscess = true;

                        // Close air run if we just hit a ceiling
                        if (airRunStart != Integer.MIN_VALUE) {
                            int spanH = y - airRunStart;
                            if (!inHeartSanctum && spanH >= 4 && spanH <= 16 && (lx >= 3 && lx <= 12 && lz >= 3 && lz <= 12)) {
                                curtainSpanCandidates.add(new int[]{wx, airRunStart, y - 1, wz});
                            }
                            airRunStart = Integer.MIN_VALUE;
                        }

                        if (isFlesh && isExposedToCavity(level, cursor, adj) && random.nextInt(18) == 0) {
                            livingWallCandidates.add(cursor.immutable());
                        }
                    } else if (state.isAir()) {
                        if (level.getBiome(cursor).is(ElderwoodsBiomeSource.ABSCESS_CAVES_KEY)) {
                            foundAnyAbscess = true;
                            BlockState below = level.getBlockState(adj.set(wx, y - 1, wz));
                            boolean onSolidFlesh = below.is(fleshStoneBlock) || below.is(necroticStoneBlock);

                            if (!inHeartSanctum && airRunStart == Integer.MIN_VALUE && onSolidFlesh) {
                                airRunStart = y;
                            }

                            if (!inHeartSanctum && onSolidFlesh && lx >= 3 && lx <= 12 && lz >= 3 && lz <= 12) {
                                if (random.nextInt(16) == 0) {
                                    naturalDipCandidates.add(cursor.immutable());
                                }
                                if (random.nextInt(20) == 0) {
                                    flatFloorCandidates.add(new BlockPos(wx, y - 1, wz));
                                }
                            }

                            // Candidate for Pus Sac Bush on living Flesh Stone floor
                            if (!inHeartSanctum && below.is(fleshStoneBlock) && random.nextInt(26) == 0) {
                                bushFloorCandidates.add(cursor.immutable());
                            }

                            // Candidate for glowing Pus Veins on adjacent walls/ceilings/floors
                            if (!inHeartSanctum && random.nextInt(10) == 0) {
                                veinAirCandidates.add(cursor.immutable());
                            }
                        } else {
                            airRunStart = Integer.MIN_VALUE;
                        }
                    } else {
                        airRunStart = Integer.MIN_VALUE;
                    }
                }
            }
        }

        // Pass 1.5: ALWAYS spawn the single central Abscess Heart miniboss if its validated Core lies in this chunk!
        if (chunkCore != null) {
            BlockPos corePos = chunkCore.corePos();
            int surfAtCore = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, corePos.getX(), corePos.getZ());
            if (surfAtCore >= 58 && corePos.getY() < surfAtCore - AbscessCaveCarverHelper.SURFACE_COVER_DEPTH) {
                foundAnyAbscess = true;
                spawnCentralAbscessHeart(level, corePos, pusSludge, fleshStoneBlock);
            }
        }

        if (!foundAnyAbscess) {
            return false;
        }

        // Pass 1.8: Physically verified, 100%-enclosed contour-hugging Scarlet Pus floor pools
        // Occasionally forms one large sweeping curved lagoon bending naturally along the cave floor
        // instead of clustering many small identical puddles side-by-side.
        boolean placedAnyPool = false;
        if (!flatFloorCandidates.isEmpty()) {
            boolean wantLargeLagoon = random.nextFloat() < 0.45F;
            int minTiles = wantLargeLagoon ? 22 : 9;
            int maxTiles = wantLargeLagoon ? 62 : 20;
            for (int tries = 0; tries < 10 && !placedAnyPool; tries++) {
                BlockPos floorBlock = flatFloorCandidates.get(random.nextInt(flatFloorCandidates.size()));
                if (tryCarveContourHuggingPool(level, random, floorBlock, scarletPus,
                        fleshStoneBlock, necroticStoneBlock, minTiles, maxTiles)) {
                    placedAnyPool = true;
                }
            }
        }
        if (!placedAnyPool) {
            for (int i = 0; i < naturalDipCandidates.size(); i++) {
                BlockPos dipPos = naturalDipCandidates.get(random.nextInt(naturalDipCandidates.size()));
                if (tryFillEnclosedNaturalDip(level, dipPos, scarletPus, fleshStoneBlock, necroticStoneBlock)) {
                    break;
                }
            }
        }

        // Pass 2: Rare Sepsis Ore Block veins embedded inside living Flesh Stone
        int maxOreVeins = 1 + random.nextInt(2); // 1-2 small veins per Abscess chunk
        int veinsPlaced = 0;
        for (int i = 0; i < livingWallCandidates.size() && veinsPlaced < maxOreVeins; i++) {
            BlockPos center = livingWallCandidates.get(random.nextInt(livingWallCandidates.size()));
            if (!level.getBlockState(center).is(fleshStoneBlock)) {
                continue;
            }
            int veinSize = 1 + random.nextInt(3); // 1-3 blocks per vein
            level.setBlock(center, sepsisOre, 2);
            int placedInVein = 1;

            for (int tries = 0; tries < 8 && placedInVein < veinSize; tries++) {
                Direction d = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
                BlockPos next = center.relative(d);
                if (level.getBlockState(next).is(fleshStoneBlock)) {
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
        int maxVeins = Math.min(36, veinAirCandidates.size());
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

        // Pass 5: Pus Sac Bushes on living Flesh Stone shelves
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

    /**
     * Checks if {@code startAir} sits inside a genuinely enclosed 1-block-deep floor depression
     * (100% solid floor below every tile and 100% solid stone rim around every edge at the same Y).
     * Never floats and never spills.
     */
    private static boolean tryFillEnclosedNaturalDip(
            WorldGenLevel level,
            BlockPos startAir,
            BlockState scarletPus,
            Block fleshStoneBlock,
            Block necroticStoneBlock
    ) {
        if (!level.getBlockState(startAir).isAir()) {
            return false;
        }
        int y = startAir.getY();
        Deque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> basin = new HashSet<>();
        queue.add(startAir);
        basin.add(startAir);

        int maxRadius = 5;
        int maxTiles = 40;

        while (!queue.isEmpty()) {
            BlockPos cur = queue.removeFirst();

            // Must have solid ground directly beneath and open air directly above
            BlockState below = level.getBlockState(cur.below());
            if (!isSolidAbscessWall(below, fleshStoneBlock, necroticStoneBlock)) {
                return false;
            }
            if (!level.getBlockState(cur.above()).isAir()) {
                return false;
            }

            for (Direction dir : HORIZONTAL) {
                BlockPos next = cur.relative(dir);
                if (basin.contains(next)) {
                    continue;
                }
                BlockState ns = level.getBlockState(next);
                if (ns.isAir()) {
                    if (Math.abs(next.getX() - startAir.getX()) > maxRadius
                            || Math.abs(next.getZ() - startAir.getZ()) > maxRadius
                            || basin.size() >= maxTiles) {
                        // Basin is open/unbounded at this elevation -> abort!
                        return false;
                    }
                    basin.add(next);
                    queue.addLast(next);
                } else if (!isSolidAbscessWall(ns, fleshStoneBlock, necroticStoneBlock)) {
                    // Touching a non-solid block/fluid at the rim -> abort!
                    return false;
                }
            }
        }

        if (basin.size() < 3) {
            return false;
        }

        for (BlockPos p : basin) {
            level.setBlock(p, scarletPus, 2);
        }
        return true;
    }

    /**
     * Grows an organic, contour-hugging Scarlet Pus pool along flat Flesh Stone floor terrain so large pools
     * bend naturally around cave walls, pillars, and elevation steps instead of aborting on the first obstacle.
     * Iterative rim-pruning guarantees 100% solid Flesh Stone underneath and 100% solid rim walls at the same Y.
     */
    private static boolean tryCarveContourHuggingPool(
            WorldGenLevel level,
            RandomSource random,
            BlockPos centerFloor,
            BlockState scarletPus,
            Block fleshStoneBlock,
            Block necroticStoneBlock,
            int minTiles,
            int maxTiles
    ) {
        if (!isValidPoolFloorTile(level, centerFloor, fleshStoneBlock, necroticStoneBlock)) {
            return false;
        }

        // Biased curved drift vector makes large lagoons meander smoothly along the chamber floor
        double prefAngle = random.nextDouble() * Math.PI * 2.0D;
        double dirX = Math.cos(prefAngle);
        double dirZ = Math.sin(prefAngle);

        int targetTiles = minTiles + random.nextInt(Math.max(1, maxTiles - minTiles + 1));
        int maxHorizRadius = (targetTiles > 25) ? 10 : 6;

        Set<BlockPos> interior = new HashSet<>();
        List<BlockPos> frontier = new ArrayList<>();
        interior.add(centerFloor);
        frontier.add(centerFloor);

        int expandGuard = targetTiles * 8;
        while (interior.size() < targetTiles && !frontier.isEmpty() && expandGuard-- > 0) {
            // Bias slightly toward recent frontier tiles so large pools meander organically rather than forming stiff blobs
            int pickIdx = (frontier.size() > 3 && random.nextFloat() < 0.55F)
                    ? frontier.size() - 1 - random.nextInt(Math.min(4, frontier.size()))
                    : random.nextInt(frontier.size());
            BlockPos cur = frontier.get(pickIdx);

            // Slowly curve the preferred direction as the lagoon grows
            if (random.nextFloat() < 0.12F) {
                prefAngle += (random.nextDouble() - 0.5D) * 0.7D;
                dirX = Math.cos(prefAngle);
                dirZ = Math.sin(prefAngle);
            }

            List<BlockPos> validSteps = new ArrayList<>(4);
            for (Direction d : HORIZONTAL) {
                BlockPos next = cur.relative(d);
                if (interior.contains(next)) {
                    continue;
                }
                if (Math.abs(next.getX() - centerFloor.getX()) > maxHorizRadius
                        || Math.abs(next.getZ() - centerFloor.getZ()) > maxHorizRadius) {
                    continue;
                }
                if (isValidPoolFloorTile(level, next, fleshStoneBlock, necroticStoneBlock)) {
                    validSteps.add(next);
                }
            }

            if (validSteps.isEmpty()) {
                frontier.remove(pickIdx);
                continue;
            }

            // Pick a neighbor loosely aligned with the current meander direction
            BlockPos chosen = validSteps.get(random.nextInt(validSteps.size()));
            if (validSteps.size() > 1 && random.nextFloat() < 0.65F) {
                double bestDot = -2.0D;
                for (BlockPos step : validSteps) {
                    double dot = (step.getX() - cur.getX()) * dirX + (step.getZ() - cur.getZ()) * dirZ
                            + (random.nextDouble() - 0.5D) * 0.6D;
                    if (dot > bestDot) {
                        bestDot = dot;
                        chosen = step;
                    }
                }
            }

            interior.add(chosen);
            frontier.add(chosen);
        }

        // Iterative rim-pruning: remove any tile touching a non-solid external edge until 100% of the rim is solid stone
        boolean changed = true;
        while (changed && !interior.isEmpty()) {
            changed = false;
            List<BlockPos> toRemove = new ArrayList<>();
            for (BlockPos p : interior) {
                for (Direction d : HORIZONTAL) {
                    BlockPos rim = p.relative(d);
                    if (!interior.contains(rim) && !isSolidAbscessWall(level.getBlockState(rim), fleshStoneBlock, necroticStoneBlock)) {
                        toRemove.add(p);
                        break;
                    }
                }
            }
            if (!toRemove.isEmpty()) {
                interior.removeAll(toRemove);
                changed = true;
            }
        }

        if (interior.size() < minTiles) {
            return false;
        }

        // Gently deepen strictly inner tiles (surrounded on all 4 sides by interior) by 1 extra block when safe below
        List<BlockPos> deepTiles = new ArrayList<>();
        for (BlockPos p : interior) {
            boolean allFourInside = true;
            for (Direction d : HORIZONTAL) {
                if (!interior.contains(p.relative(d))) {
                    allFourInside = false;
                    break;
                }
            }
            if (!allFourInside) {
                continue;
            }
            BlockPos down = p.below();
            boolean safeDeep = isSolidAbscessWall(level.getBlockState(down.below()), fleshStoneBlock, necroticStoneBlock);
            if (safeDeep) {
                for (Direction d : HORIZONTAL) {
                    if (!isSolidAbscessWall(level.getBlockState(down.relative(d)), fleshStoneBlock, necroticStoneBlock)) {
                        safeDeep = false;
                        break;
                    }
                }
            }
            if (safeDeep) {
                deepTiles.add(down);
            }
        }

        for (BlockPos p : interior) {
            level.setBlock(p, scarletPus, 2);
        }
        for (BlockPos p : deepTiles) {
            level.setBlock(p, scarletPus, 2);
        }
        return true;
    }

    private static boolean isValidPoolFloorTile(
            WorldGenLevel level,
            BlockPos pos,
            Block fleshStoneBlock,
            Block necroticStoneBlock
    ) {
        if (!isSolidAbscessWall(level.getBlockState(pos), fleshStoneBlock, necroticStoneBlock)) {
            return false;
        }
        if (!level.getBlockState(pos.above()).isAir()) {
            return false;
        }
        // Must have solid stone directly beneath so pool can never breach into a lower cavern
        if (!isSolidAbscessWall(level.getBlockState(pos.below()), fleshStoneBlock, necroticStoneBlock)) {
            return false;
        }
        // Keep away from existing pools so adjacent pools stay cleanly distinct
        for (Direction d : HORIZONTAL) {
            if (!level.getFluidState(pos.relative(d)).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSolidAbscessWall(BlockState state, Block fleshStoneBlock, Block necroticStoneBlock) {
        return state.is(fleshStoneBlock) || state.is(necroticStoneBlock);
    }

    private static void spawnCentralAbscessHeart(
            WorldGenLevel level,
            BlockPos corePos,
            BlockState pusSludge,
            Block fleshStoneBlock
    ) {
        ServerLevel serverLevel = level.getLevel();
        AbscessCoreSavedData data = AbscessCoreSavedData.get(serverLevel);
        if (data.hasSpawnedHeart(corePos) || data.isPocketDefeated(corePos)) {
            return;
        }

        int floorY = corePos.getY() + AbscessCaveCarverHelper.HEART_FLOOR_OFFSET_Y;
        int spawnY = floorY + 2;
        BlockPos heartSpawnPos = new BlockPos(corePos.getX(), spawnY, corePos.getZ());

        // Clear a clean pocket around the Heart so it sits cleanly above the flat arena floor
        BlockPos.MutableBlockPos clearCursor = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 3; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    clearCursor.set(heartSpawnPos.getX() + dx, heartSpawnPos.getY() + dy, heartSpawnPos.getZ() + dz);
                    if (!level.getBlockState(clearCursor).isAir()) {
                        level.setBlock(clearCursor, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }

        // Ensure solid fleshy anchor pad directly beneath the Heart's ground tendrils
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pad = new BlockPos(corePos.getX() + dx, floorY - 1, corePos.getZ() + dz);
                if (level.getBlockState(pad).is(fleshStoneBlock) || level.getBlockState(pad).isAir()) {
                    level.setBlock(pad, (Math.abs(dx) + Math.abs(dz) <= 1) ? pusSludge : fleshStoneBlock.defaultBlockState(), 2);
                }
            }
        }

        AbscessHeartEntity heart = ModEntities.ABSCESS_HEART.get().create(serverLevel);
        if (heart != null) {
            heart.moveTo(heartSpawnPos.getX() + 0.5D, heartSpawnPos.getY(), heartSpawnPos.getZ() + 0.5D, 0.0F, 0.0F);
            heart.setHomeCorePos(corePos);
            heart.setPersistenceRequired();
            level.addFreshEntityWithPassengers(heart);
            data.markHeartSpawned(corePos);
        }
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

            int localBottom = findLocalAirBound(level, wx, floorY, wz, -1, 4);
            int localTop = findLocalAirBound(level, wx, ceilY, wz, 1, 4);
            if (localBottom == Integer.MIN_VALUE || localTop == Integer.MIN_VALUE || localTop - localBottom < 3) {
                continue;
            }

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

        for (BlockPos mp : placedMembranes) {
            level.setBlock(mp, membraneBase, 2);
        }

        for (BlockPos mp : placedMembranes) {
            BlockState updated = membraneBase
                    .setValue(IronBarsBlock.NORTH, canMembraneConnect(level, mp.north(), Direction.SOUTH))
                    .setValue(IronBarsBlock.SOUTH, canMembraneConnect(level, mp.south(), Direction.NORTH))
                    .setValue(IronBarsBlock.EAST, canMembraneConnect(level, mp.east(), Direction.WEST))
                    .setValue(IronBarsBlock.WEST, canMembraneConnect(level, mp.west(), Direction.EAST));
            level.setBlock(mp, updated, 2);
        }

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
