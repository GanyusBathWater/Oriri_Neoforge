package net.ganyusbathwater.oririmod.worldgen.feature;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.util.FastNoise;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Crystal Urchin underground formation for the {@code crystal_caves} biome.
 * Anchors onto actual cave rock/air boundaries, builds unbroken 6-connected spike spines
 * strictly inside the 3x3 chunk write window, and runs a 6-connected BFS from the core
 * before writing blocks so no spike or fragment can ever float disconnected from the center.
 */
public class SeaUrchinFeature extends Feature<NoneFeatureConfiguration> {

    private static final int MAX_BOUNDING = 19; // Local [4..11] +/- 19 stays strictly within [-15..30] inside 3x3 chunks
    private static final int SPAN = MAX_BOUNDING * 2 + 1; // 39
    private static final int SPAN_SQ = SPAN * SPAN;
    private static final int VOLUME = SPAN * SPAN * SPAN;

    private static final byte MASK_EMPTY = 0;
    private static final byte MASK_CRYSTAL = 1;
    private static final byte MASK_CRUST = 2;

    public SeaUrchinFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    private static final class Spike {
        final Vector3f dir;
        float length;
        final float baseWidth;

        Spike(Vector3f dir, float length, float baseWidth) {
            this.dir = dir;
            this.length = length;
            this.baseWidth = baseWidth;
        }
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource rng = context.random();

        WorldGenRegion region = level instanceof WorldGenRegion r ? r : null;
        int centerCx = region != null ? region.getCenter().x : (origin.getX() >> 4);
        int centerCz = region != null ? region.getCenter().z : (origin.getZ() >> 4);

        // Bias origin into chunk interior (local 4..11) so +/- MAX_BOUNDING (19) fits
        // completely inside the 3x3 chunk write area [-16..31] with zero chunk-border clipping.
        if (region != null) {
            int clampedLocalX = Mth.clamp(origin.getX() - (centerCx << 4), 4, 11);
            int clampedLocalZ = Mth.clamp(origin.getZ() - (centerCz << 4), 4, 11);
            origin = new BlockPos((centerCx << 4) + clampedLocalX, origin.getY(), (centerCz << 4) + clampedLocalZ);
        }

        int minWorldY = level.getMinBuildHeight() + 2;

        // Snap the urchin center onto a real cave rock/air surface so the core sits visibly on
        // the cave floor/wall/ceiling rather than being buried invisibly deep inside solid stone.
        origin = findCaveSurfaceAnchor(level, origin, centerCx, centerCz, region != null, minWorldY);
        if (origin == null) {
            return false;
        }

        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();

        int centerSurfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, ox, oz);
        if (oy > centerSurfaceY - 8 || oy < minWorldY + 2) {
            return false;
        }

        // 50/50 chance between Amethyst and Mana Crystals
        boolean isMana = rng.nextBoolean();
        BlockState crystalBlock = isMana
                ? ModBlocks.MANA_CRYSTAL_BLOCK.get().defaultBlockState()
                : Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState clusterBlock = isMana
                ? ModBlocks.MANA_CRYSTAL_CLUSTER.get().defaultBlockState()
                : Blocks.AMETHYST_CLUSTER.defaultBlockState();

        int coreRadius = 4 + rng.nextInt(2); // 4 to 5 blocks core
        int numSpikes = 16 + rng.nextInt(16); // 16 to 31 spikes
        float noiseScale = 0.15f;

        // Collect all underground structure piece boxes (Mineshafts, Trial Chambers, etc.)
        BoundingBox urchinBox = new BoundingBox(
                ox - MAX_BOUNDING - 2, oy - MAX_BOUNDING - 2, oz - MAX_BOUNDING - 2,
                ox + MAX_BOUNDING + 2, oy + MAX_BOUNDING + 2, oz + MAX_BOUNDING + 2);
        List<BoundingBox> structureObstacles = collectStructureObstacles(level, region, centerCx, centerCz, urchinBox);

        if (!structureObstacles.isEmpty()) {
            BoundingBox coreBox = new BoundingBox(
                    ox - coreRadius - 2, oy - coreRadius - 2, oz - coreRadius - 2,
                    ox + coreRadius + 2, oy + coreRadius + 2, oz + coreRadius + 2);
            for (BoundingBox obstacle : structureObstacles) {
                if (obstacle.intersects(coreBox)) {
                    return false;
                }
            }
        }

        // Cache surface Y cutoff per (x, z) column inside the bounding box so Phase 1a and 1b agree exactly
        int[] columnMaxY = new int[SPAN_SQ];
        for (int x = -MAX_BOUNDING; x <= MAX_BOUNDING; x++) {
            int wx = ox + x;
            boolean xInChunkWindow = (region == null) || Math.abs((wx >> 4) - centerCx) <= 1;
            for (int z = -MAX_BOUNDING; z <= MAX_BOUNDING; z++) {
                int colIdx = (x + MAX_BOUNDING) * SPAN + (z + MAX_BOUNDING);
                int wz = oz + z;
                if (!xInChunkWindow || (region != null && Math.abs((wz >> 4) - centerCz) > 1)) {
                    columnMaxY[colIdx] = Integer.MIN_VALUE;
                } else {
                    int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, wx, wz);
                    columnMaxY[colIdx] = surfaceY - 5;
                }
            }
        }

        byte[] mask = new byte[VOLUME];
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();

        // Step 1a: Generate spikes and rasterize an explicit 6-connected spine from (0,0,0) to each tip.
        // If a spine hits any unreplaceable block, structure obstacle, Aether River, or vertical limit,
        // the spike terminates cleanly right before the obstacle so nothing ever floats past it.
        List<Spike> spikes = new ArrayList<>(numSpikes);
        for (int i = 0; i < numSpikes; i++) {
            float theta = rng.nextFloat() * 2.0f * (float) Math.PI;
            float phi = (float) Math.acos(2.0f * rng.nextFloat() - 1.0f);

            float dx = (float) (Math.sin(phi) * Math.cos(theta));
            float dy = (float) (Math.cos(phi));
            float dz = (float) (Math.sin(phi) * Math.sin(theta));
            Vector3f direction = new Vector3f(dx, dy, dz).normalize();

            float targetLength = 9.0f + rng.nextFloat() * 9.0f; // 9 to 18 blocks (<= MAX_BOUNDING)
            float width = 2.4f + rng.nextFloat() * 1.8f;        // 2.4 to 4.2 blocks base width

            float validLength = traceAndMarkConnectedSpine(
                    level, ox, oy, oz, minWorldY, columnMaxY, structureObstacles,
                    direction, targetLength, width, mask, mPos);

            if (validLength >= coreRadius + 2.0f) {
                spikes.add(new Spike(direction, validLength, width));
            }
        }
        int activeSpikes = spikes.size();

        // Step 1b: Rasterize the core and tapered spike volumes around the 6-connected spines.
        double maxPossibleCoreRadius = coreRadius + 1.5;
        for (int x = -MAX_BOUNDING; x <= MAX_BOUNDING; x++) {
            int wx = ox + x;
            for (int z = -MAX_BOUNDING; z <= MAX_BOUNDING; z++) {
                int xzSq = x * x + z * z;
                if (xzSq > MAX_BOUNDING * MAX_BOUNDING) {
                    continue;
                }
                int colIdx = (x + MAX_BOUNDING) * SPAN + (z + MAX_BOUNDING);
                int colTopY = columnMaxY[colIdx];
                if (colTopY == Integer.MIN_VALUE) {
                    continue;
                }

                int wz = oz + z;
                int sphereMaxY = (int) Math.sqrt(MAX_BOUNDING * MAX_BOUNDING - xzSq);
                int minY = Math.max(-sphereMaxY, minWorldY - oy);
                int maxY = Math.min(sphereMaxY, colTopY - oy);
                if (minY > maxY) {
                    continue;
                }

                for (int y = minY; y <= maxY; y++) {
                    int idx = toIndex(x, y, z);
                    if (mask[idx] == MASK_CRYSTAL) {
                        // Already marked as part of an unbroken spike spine
                        continue;
                    }

                    double distSq = xzSq + y * y;
                    double dist = Math.sqrt(distSq);

                    boolean possibleCore = dist < maxPossibleCoreRadius;
                    boolean possibleSpike = false;
                    if (!possibleCore) {
                        for (int si = 0; si < activeSpikes; si++) {
                            Spike s = spikes.get(si);
                            double dot = x * s.dir.x() + y * s.dir.y() + z * s.dir.z();
                            if (dot >= -1.0 && dot < s.length) {
                                double distToAxisSq = Math.max(0.0, distSq - dot * dot);
                                double taper = 1.0 - (Math.max(0.0, dot) / s.length);
                                double maxThick = (s.baseWidth + 1.0) * taper + 0.35;
                                if (distToAxisSq < maxThick * maxThick) {
                                    possibleSpike = true;
                                    break;
                                }
                            }
                        }
                    }
                    if (!possibleCore && !possibleSpike) {
                        continue;
                    }

                    int wy = oy + y;
                    if (!structureObstacles.isEmpty() && isInsideAnyBox(structureObstacles, wx, wy, wz)) {
                        continue;
                    }
                    if (wy <= -78 && ElderwoodsChunkGenerator.getRiverIntensity(wx, wz) > 0.005) {
                        continue;
                    }

                    mPos.set(wx, wy, wz);
                    BlockState currentState = level.getBlockState(mPos);
                    if (!isReplaceable(currentState)) {
                        continue;
                    }

                    double noise = FastNoise.fbm3D(wx * noiseScale, wy * noiseScale, wz * noiseScale, 2);
                    double distortedCoreRadius = Math.max(coreRadius - 0.8, coreRadius + (noise * 1.4));
                    boolean inCore = dist < distortedCoreRadius;
                    boolean inSpike = false;

                    if (possibleSpike || inCore) {
                        for (int si = 0; si < activeSpikes; si++) {
                            Spike s = spikes.get(si);
                            double dot = x * s.dir.x() + y * s.dir.y() + z * s.dir.z();
                            if (dot >= -0.5 && dot < s.length) {
                                double distToAxis = Math.sqrt(Math.max(0.0, distSq - dot * dot));
                                double taper = 1.0 - (Math.max(0.0, dot) / s.length);
                                // Keep spike cone solidly connected down to the final ~1.5 blocks where the 6-connected spine forms the sharp tip
                                double minThick = (dot < s.length - 1.5)
                                        ? Math.max(0.95, s.baseWidth * 0.55 * taper)
                                        : Math.max(0.0, s.baseWidth * 0.55 * taper);
                                double distortedThickness = Math.max(minThick, (s.baseWidth + noise * 0.9) * taper);
                                if (distToAxis < distortedThickness) {
                                    inSpike = true;
                                    break;
                                }
                            }
                        }
                    }

                    if (inSpike) {
                        // Spikes always stay pure crystal so geode crust never severs a spike base
                        mask[idx] = MASK_CRYSTAL;
                    } else if (inCore) {
                        boolean wasSolid = currentState.isSolid();
                        if (wasSolid && dist > distortedCoreRadius - 1.4) {
                            mask[idx] = MASK_CRUST;
                        } else {
                            mask[idx] = MASK_CRYSTAL;
                        }
                    }
                }
            }
        }

        // Step 1c: 6-connected BFS flood-fill starting from the core center (0, 0, 0).
        // Any voxel not reachable face-to-face from the core is discarded — guaranteeing 0% floating blocks.
        BitSet connected = new BitSet(VOLUME);
        int[] queue = new int[4096];
        int qHead = 0;
        int qTail = 0;

        int centerIdx = toIndex(0, 0, 0);
        if (mask[centerIdx] != MASK_EMPTY) {
            connected.set(centerIdx);
            queue[qTail++] = centerIdx;
        } else {
            // Fallback seed within 1 block of center if the exact center voxel was unreplaceable
            for (int sx = -1; sx <= 1; sx++) {
                for (int sy = -1; sy <= 1; sy++) {
                    for (int sz = -1; sz <= 1; sz++) {
                        int sIdx = toIndex(sx, sy, sz);
                        if (mask[sIdx] != MASK_EMPTY && !connected.get(sIdx)) {
                            connected.set(sIdx);
                            queue[qTail++] = sIdx;
                        }
                    }
                }
            }
        }

        if (qTail == 0) {
            return false;
        }

        final int[] nOffsets = { SPAN_SQ, -SPAN_SQ, SPAN, -SPAN, 1, -1 };
        while (qHead < qTail) {
            int cur = queue[qHead++];
            int cxIdx = cur / SPAN_SQ;
            int rem = cur % SPAN_SQ;
            int cyIdx = rem / SPAN;
            int czIdx = rem % SPAN;

            for (int d = 0; d < 6; d++) {
                if (d == 0 && cxIdx >= SPAN - 1) continue;
                if (d == 1 && cxIdx <= 0) continue;
                if (d == 2 && cyIdx >= SPAN - 1) continue;
                if (d == 3 && cyIdx <= 0) continue;
                if (d == 4 && czIdx >= SPAN - 1) continue;
                if (d == 5 && czIdx <= 0) continue;

                int nIdx = cur + nOffsets[d];
                if (mask[nIdx] != MASK_EMPTY && !connected.get(nIdx)) {
                    connected.set(nIdx);
                    if (qTail == queue.length) {
                        queue = java.util.Arrays.copyOf(queue, queue.length * 2);
                    }
                    queue[qTail++] = nIdx;
                }
            }
        }

        // Phase 2: Write only BFS-connected voxels to the world and record crystal positions for cluster decoration
        BlockState calcite = Blocks.CALCITE.defaultBlockState();
        BlockState smoothBasalt = Blocks.SMOOTH_BASALT.defaultBlockState();
        int[] placedCrystalIndices = new int[qTail];
        int placedCrystalCount = 0;

        for (int i = 0; i < qTail; i++) {
            int idx = queue[i];
            int rx = (idx / SPAN_SQ) - MAX_BOUNDING;
            int rem = idx % SPAN_SQ;
            int ry = (rem / SPAN) - MAX_BOUNDING;
            int rz = (rem % SPAN) - MAX_BOUNDING;

            mPos.set(ox + rx, oy + ry, oz + rz);
            if (mask[idx] == MASK_CRUST) {
                float r = rng.nextFloat();
                if (r < 0.2f) {
                    level.setBlock(mPos, calcite, 2);
                    continue;
                } else if (r < 0.3f) {
                    level.setBlock(mPos, smoothBasalt, 2);
                    continue;
                }
            }

            level.setBlock(mPos, crystalBlock, 2);
            placedCrystalIndices[placedCrystalCount++] = idx;
        }

        // Phase 3: Place crystal clusters on exposed air/water faces adjacent to placed crystal blocks
        BitSet visitedAir = new BitSet((SPAN + 2) * (SPAN + 2) * (SPAN + 2));
        int vSpan = SPAN + 2;
        Block crystalBlockType = crystalBlock.getBlock();
        Direction[] directions = Direction.values();
        BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();

        for (int i = 0; i < placedCrystalCount; i++) {
            int idx = placedCrystalIndices[i];
            int px = (idx / SPAN_SQ) - MAX_BOUNDING;
            int rem = idx % SPAN_SQ;
            int py = (rem / SPAN) - MAX_BOUNDING;
            int pz = (rem % SPAN) - MAX_BOUNDING;

            for (Direction d : directions) {
                int ax = px + d.getStepX();
                int ay = py + d.getStepY();
                int az = pz + d.getStepZ();
                int vx = ax + MAX_BOUNDING + 1;
                int vy = ay + MAX_BOUNDING + 1;
                int vz = az + MAX_BOUNDING + 1;
                int vIdx = (vx * vSpan + vy) * vSpan + vz;
                if (visitedAir.get(vIdx)) {
                    continue;
                }
                visitedAir.set(vIdx);

                int awx = ox + ax;
                int awy = oy + ay;
                int awz = oz + az;
                if (awy < minWorldY) {
                    continue;
                }
                if (region != null && (Math.abs((awx >> 4) - centerCx) > 1 || Math.abs((awz >> 4) - centerCz) > 1)) {
                    continue;
                }

                mPos.set(awx, awy, awz);
                BlockState airState = level.getBlockState(mPos);
                boolean isWater = airState.getFluidState().is(FluidTags.WATER);
                if (airState.isAir() || isWater) {
                    Direction attachedFace = null;
                    for (Direction nd : directions) {
                        neighborPos.set(awx + nd.getStepX(), awy + nd.getStepY(), awz + nd.getStepZ());
                        if (level.getBlockState(neighborPos).is(crystalBlockType)) {
                            attachedFace = nd;
                            break;
                        }
                    }
                    if (attachedFace != null && rng.nextFloat() < 0.045f) {
                        BlockState placedCluster = clusterBlock.setValue(
                                BlockStateProperties.FACING, attachedFace.getOpposite());
                        if (placedCluster.hasProperty(BlockStateProperties.WATERLOGGED)) {
                            placedCluster = placedCluster.setValue(BlockStateProperties.WATERLOGGED, isWater);
                        }
                        level.setBlock(mPos, placedCluster, 2);
                    }
                }
            }
        }

        return true;
    }

    /**
     * Traces a single spike from (0,0,0) outward along {@code dir}, marking a guaranteed 6-connected
     * centerline spine in {@code mask}. Stops cleanly before any unreplaceable block, structure box,
     * deep Aether River, or chunk/surface bound so the spike never breaks or floats past an obstacle.
     */
    private static float traceAndMarkConnectedSpine(
            WorldGenLevel level, int ox, int oy, int oz, int minWorldY,
            int[] columnMaxY, List<BoundingBox> structureObstacles,
            Vector3f dir, float targetLength, float baseWidth,
            byte[] mask, BlockPos.MutableBlockPos mPos) {

        int prevX = 0;
        int prevY = 0;
        int prevZ = 0;
        float reached = 0.0f;

        // First mark center if valid
        if (!canPlaceSpineVoxel(level, ox, oy, oz, 0, 0, 0, minWorldY, columnMaxY, structureObstacles, mPos)) {
            return 0.0f;
        }
        mask[toIndex(0, 0, 0)] = MASK_CRYSTAL;

        for (float t = 0.35f; t <= targetLength; t += 0.35f) {
            int tx = Math.round(dir.x() * t);
            int ty = Math.round(dir.y() * t);
            int tz = Math.round(dir.z() * t);

            if (Math.abs(tx) > MAX_BOUNDING || Math.abs(ty) > MAX_BOUNDING || Math.abs(tz) > MAX_BOUNDING) {
                break;
            }
            if (tx * tx + ty * ty + tz * tz > MAX_BOUNDING * MAX_BOUNDING) {
                break;
            }

            // Check padded obstacle clearance ahead so the cone doesn't graze into structure corridors
            if (!structureObstacles.isEmpty()) {
                int pad = Math.max(1, (int) Math.ceil(baseWidth * Math.max(0.0f, 1.0f - t / targetLength)));
                int wx = ox + tx;
                int wy = oy + ty;
                int wz = oz + tz;
                for (BoundingBox box : structureObstacles) {
                    if (wx >= box.minX() - pad && wx <= box.maxX() + pad
                            && wy >= box.minY() - pad && wy <= box.maxY() + pad
                            && wz >= box.minZ() - pad && wz <= box.maxZ() + pad) {
                        return Math.max(0.0f, reached - 1.0f);
                    }
                }
            }

            // Step 1 axis at a time from (prevX, prevY, prevZ) to (tx, ty, tz) to guarantee 6-connectivity
            int cx = prevX;
            int cy = prevY;
            int cz = prevZ;
            while (cx != tx || cy != ty || cz != tz) {
                if (cx != tx) {
                    cx += Integer.signum(tx - cx);
                } else if (cy != ty) {
                    cy += Integer.signum(ty - cy);
                } else {
                    cz += Integer.signum(tz - cz);
                }

                if (!canPlaceSpineVoxel(level, ox, oy, oz, cx, cy, cz, minWorldY, columnMaxY, structureObstacles, mPos)) {
                    return reached;
                }
                mask[toIndex(cx, cy, cz)] = MASK_CRYSTAL;
            }

            prevX = tx;
            prevY = ty;
            prevZ = tz;
            reached = t;
        }
        return reached;
    }

    private static boolean canPlaceSpineVoxel(
            WorldGenLevel level, int ox, int oy, int oz, int rx, int ry, int rz,
            int minWorldY, int[] columnMaxY, List<BoundingBox> structureObstacles,
            BlockPos.MutableBlockPos mPos) {
        if (Math.abs(rx) > MAX_BOUNDING || Math.abs(ry) > MAX_BOUNDING || Math.abs(rz) > MAX_BOUNDING) {
            return false;
        }
        int colIdx = (rx + MAX_BOUNDING) * SPAN + (rz + MAX_BOUNDING);
        int colTopY = columnMaxY[colIdx];
        int wy = oy + ry;
        if (colTopY == Integer.MIN_VALUE || wy < minWorldY || wy > colTopY) {
            return false;
        }
        int wx = ox + rx;
        int wz = oz + rz;
        if (wy <= -78 && ElderwoodsChunkGenerator.getRiverIntensity(wx, wz) > 0.005) {
            return false;
        }
        if (!structureObstacles.isEmpty() && isInsideAnyBox(structureObstacles, wx, wy, wz)) {
            return false;
        }
        mPos.set(wx, wy, wz);
        return isReplaceable(level.getBlockState(mPos));
    }

    /**
     * Finds a rock/air cave surface anchor near {@code start} so the urchin's core sits visibly
     * embedded in a cave floor, wall, or ceiling instead of buried deep inside solid stone.
     */
    private static BlockPos findCaveSurfaceAnchor(
            WorldGenLevel level, BlockPos start, int centerCx, int centerCz, boolean clampToChunk, int minWorldY) {
        BlockState startState = level.getBlockState(start);
        boolean startOpen = isOpenCaveSpace(startState);
        BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos();

        if (startOpen) {
            // Started inside cave air/water: scan down, up, and horizontally for the nearest solid cave surface
            int bestDist = Integer.MAX_VALUE;
            BlockPos best = null;

            for (int dy = 1; dy <= 18; dy++) {
                int y = start.getY() - dy;
                if (y <= minWorldY) break;
                scan.set(start.getX(), y, start.getZ());
                BlockState st = level.getBlockState(scan);
                if (isSolidAnchorRock(st)) {
                    best = scan.immutable();
                    bestDist = dy;
                    break;
                }
            }
            for (int dy = 1; dy <= Math.min(18, bestDist - 1); dy++) {
                scan.set(start.getX(), start.getY() + dy, start.getZ());
                BlockState st = level.getBlockState(scan);
                if (isSolidAnchorRock(st)) {
                    best = scan.immutable();
                    bestDist = dy;
                    break;
                }
            }
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                for (int step = 1; step <= Math.min(6, bestDist - 1); step++) {
                    int nx = start.getX() + d[0] * step;
                    int nz = start.getZ() + d[1] * step;
                    if (clampToChunk && !isInsideSafeLocalBounds(nx, nz, centerCx, centerCz)) {
                        break;
                    }
                    scan.set(nx, start.getY(), nz);
                    if (isSolidAnchorRock(level.getBlockState(scan))) {
                        best = scan.immutable();
                        bestDist = step;
                        break;
                    }
                }
            }
            return best;
        } else {
            // Started inside solid stone: find the nearest cave opening so the urchin core isn't buried invisibly
            if (!isSolidAnchorRock(startState)) {
                return null;
            }
            int bestDist = Integer.MAX_VALUE;
            BlockPos best = null;

            for (int dy = 1; dy <= 18; dy++) {
                scan.set(start.getX(), start.getY() + dy, start.getZ());
                if (isOpenCaveSpace(level.getBlockState(scan))) {
                    BlockPos candidate = scan.below().immutable();
                    if (isSolidAnchorRock(level.getBlockState(candidate))) {
                        best = candidate;
                        bestDist = dy;
                    }
                    break;
                }
            }
            for (int dy = 1; dy <= Math.min(18, bestDist - 1); dy++) {
                int y = start.getY() - dy;
                if (y <= minWorldY) break;
                scan.set(start.getX(), y, start.getZ());
                if (isOpenCaveSpace(level.getBlockState(scan))) {
                    BlockPos candidate = scan.above().immutable();
                    if (isSolidAnchorRock(level.getBlockState(candidate))) {
                        best = candidate;
                        bestDist = dy;
                    }
                    break;
                }
            }
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                for (int step = 1; step <= Math.min(6, bestDist - 1); step++) {
                    int nx = start.getX() + d[0] * step;
                    int nz = start.getZ() + d[1] * step;
                    if (clampToChunk && !isInsideSafeLocalBounds(nx, nz, centerCx, centerCz)) {
                        break;
                    }
                    scan.set(nx, start.getY(), nz);
                    if (isOpenCaveSpace(level.getBlockState(scan))) {
                        BlockPos candidate = new BlockPos(nx - d[0], start.getY(), nz - d[1]);
                        if (isSolidAnchorRock(level.getBlockState(candidate))) {
                            best = candidate;
                            bestDist = step;
                        }
                        break;
                    }
                }
            }
            return best;
        }
    }

    private static boolean isInsideSafeLocalBounds(int wx, int wz, int centerCx, int centerCz) {
        int lx = wx - (centerCx << 4);
        int lz = wz - (centerCz << 4);
        return lx >= 4 && lx <= 11 && lz >= 4 && lz <= 11;
    }

    private static boolean isOpenCaveSpace(BlockState state) {
        return state.isAir() || state.is(Blocks.WATER);
    }

    private static boolean isSolidAnchorRock(BlockState state) {
        return state.isSolid()
                && !state.is(Blocks.BEDROCK)
                && !state.is(BlockTags.FEATURES_CANNOT_REPLACE)
                && !state.hasBlockEntity();
    }

    private static boolean isReplaceable(BlockState state) {
        if (state.is(Blocks.BEDROCK)
                || state.is(BlockTags.FEATURES_CANNOT_REPLACE)
                || state.hasBlockEntity()
                || state.is(Blocks.LAVA)) {
            return false;
        }
        return state.isSolid() || state.isAir() || state.is(Blocks.WATER) || state.canBeReplaced();
    }

    private static int toIndex(int rx, int ry, int rz) {
        return ((rx + MAX_BOUNDING) * SPAN + (ry + MAX_BOUNDING)) * SPAN + (rz + MAX_BOUNDING);
    }

    private static List<BoundingBox> collectStructureObstacles(
            WorldGenLevel level, WorldGenRegion region, int centerCx, int centerCz, BoundingBox urchinBox) {
        LongSet startChunks = new LongOpenHashSet();
        for (int cx = centerCx - 1; cx <= centerCx + 1; cx++) {
            for (int cz = centerCz - 1; cz <= centerCz + 1; cz++) {
                if (region != null && !region.hasChunk(cx, cz)) {
                    continue;
                }
                startChunks.add(ChunkPos.asLong(cx, cz));
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.STRUCTURE_REFERENCES, false);
                if (chunk == null) {
                    continue;
                }
                for (LongSet refs : chunk.getAllReferences().values()) {
                    startChunks.addAll(refs);
                }
            }
        }

        List<BoundingBox> obstacles = List.of();
        for (long packed : startChunks) {
            int scx = ChunkPos.getX(packed);
            int scz = ChunkPos.getZ(packed);
            if (region != null && !region.hasChunk(scx, scz)) {
                continue;
            }
            ChunkAccess startChunk = level.getChunk(scx, scz, ChunkStatus.STRUCTURE_STARTS, false);
            if (startChunk == null) {
                continue;
            }
            for (StructureStart start : startChunk.getAllStarts().values()) {
                if (!start.isValid() || !start.getBoundingBox().intersects(urchinBox)) {
                    continue;
                }
                for (StructurePiece piece : start.getPieces()) {
                    BoundingBox pb = piece.getBoundingBox();
                    BoundingBox padded = new BoundingBox(
                            pb.minX() - 2, pb.minY() - 2, pb.minZ() - 2,
                            pb.maxX() + 2, pb.maxY() + 2, pb.maxZ() + 2);
                    if (padded.intersects(urchinBox)) {
                        if (obstacles.isEmpty()) {
                            obstacles = new ArrayList<>();
                        }
                        obstacles.add(padded);
                    }
                }
            }
        }
        return obstacles;
    }

    private static boolean isInsideAnyBox(List<BoundingBox> boxes, int x, int y, int z) {
        for (BoundingBox box : boxes) {
            if (box.isInside(x, y, z)) {
                return true;
            }
        }
        return false;
    }
}
