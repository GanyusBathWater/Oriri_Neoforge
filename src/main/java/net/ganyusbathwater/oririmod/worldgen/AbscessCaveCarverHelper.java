package net.ganyusbathwater.oririmod.worldgen;

import net.ganyusbathwater.oririmod.util.FastNoise;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Deterministic 1-Core-Per-Pocket Abscess Cave field and 4x4x4 coarse-grid 3D Worley (cellular)
 * blister carver for the Abscess Caves biome inside underground Scarlet territory.
 *
 * - Abscess Cave pockets are placed on a deterministic 360x360 macro-grid (radius 135..170 blocks,
 *   vertical radius 38..50 blocks) so each biome pocket spans a massive multi-level subterranean network
 *   of blister chambers, all sustained by ONE central Core coordinate.
 * - A coreValidator ensures a pocket ONLY generates when its central (coreX, coreZ) sits safely inside
 *   Scarlet territory, guaranteeing 100% of Abscess Cave biomes have a central Heart Chamber and Abscess Heart.
 * - Smooth climate tapering in ElderwoodsChunkGenerator & ElderwoodsBiomeSource organically closes outer
 *   chambers into rounded Flesh Stone walls that dither naturally into Scarlet Stone (zero flat vertical walls).
 */
public final class AbscessCaveCarverHelper {

    public static final int MIN_ABSCESS_Y = -92;
    public static final int SURFACE_COVER_DEPTH = 0;

    // Large macro-pocket grid: sprawling 250..315 block wide biome pockets with ONE guaranteed central Core
    public static final int POCKET_CELL_XZ = 300;
    public static final float HEART_ROOM_RADIUS = 17.5F;
    public static final int HEART_FLOOR_OFFSET_Y = -4;

    // 3D Worley cell dimensions for sprawling multi-ring blister chambers
    private static final float CELL_XZ = 22.0F;
    private static final float CELL_Y = 14.0F;

    @FunctionalInterface
    public interface CoreSiteValidator {
        boolean isValidCoreSite(int coreX, int coreZ);
    }

    private AbscessCaveCarverHelper() {
    }

    public record PocketInfo(
            int coreX,
            int coreY,
            int coreZ,
            float radiusXZ,
            float radiusY,
            double strength
    ) {
        public BlockPos corePos() {
            return new BlockPos(coreX, coreY, coreZ);
        }
    }

    /**
     * Single source of truth for constructing a macro-cell's Abscess pocket parameters.
     * Uses independent 64-bit mixed hashes so every parameter gets full uniform 24-bit randomness.
     */
    @Nullable
    private static PocketInfo createPocketForCell(
            int px, int pz, long seed, @Nullable CoreSiteValidator validator
    ) {
        long h1 = hashCell(px, 0, pz, seed ^ 0x4B1D9E27A3C518F1L);

        // ~88% of valid Scarlet macro-cells host a sprawling Abscess Cave biome pocket
        if (hashFloat(h1) > 0.88F) {
            return null;
        }

        long h2 = mix64(h1 ^ 0x9E3779B97F4A7C15L);
        long h3 = mix64(h2 ^ 0xC2B2AE3D27D4EB4FL);

        // Inset 95 blocks from macro-cell borders so massive adjacent pockets remain distinct
        int coreX = px * POCKET_CELL_XZ + 95 + Mth.floor(hashFloat(h1 >>> 24) * (POCKET_CELL_XZ - 190));
        int coreZ = pz * POCKET_CELL_XZ + 95 + Mth.floor(hashFloat(h2) * (POCKET_CELL_XZ - 190));

        if (validator != null && !validator.isValidCoreSite(coreX, coreZ)) {
            return null;
        }

        // 50% of Abscess pockets are surface-breaching (upper chambers burst cleanly onto the Scarlet surface
        // with Grotesque Trees, while the Heart stays ~40-50 blocks underground);
        // the other 50% remain hidden deep underground.
        boolean surfaceBreacher = hashFloat(h2 >>> 24) < 0.50F;
        int coreY = surfaceBreacher
                ? (20 + Mth.floor(hashFloat(h3) * 20.0F))       // +20 .. +39 -> cleanly breaches dry Scarlet Forest & Karst!
                : (-26 + Mth.floor(hashFloat(h3) * 22.0F));     // -26 .. -5  -> stays underground

        float radiusXZ = 125.0F + 32.0F * hashFloat(h3 >>> 24); // 125..157 blocks radius (~250..314 across)
        long h4 = mix64(h3 ^ 0x165667B19E3779F9L);
        float radiusY = surfaceBreacher
                ? (60.0F + 16.0F * hashFloat(h4))               // 60..76 vertical radius -> reliably breaches dry surfaces!
                : (44.0F + 12.0F * hashFloat(h4));              // 44..56 vertical radius

        return new PocketInfo(coreX, coreY, coreZ, radiusXZ, radiusY, 1.0);
    }

    /**
     * Deterministically finds the owning Abscess Cave pocket (and its single central Core coordinate)
     * for any 3D block position (x, y, z). When {@code validator} is provided, pockets whose central
     * Core would fall outside Scarlet territory are excluded so every generated Abscess Cave has a Heart.
     */
    @Nullable
    public static PocketInfo findOwningPocketCore(
            int x, int y, int z, long seed, @Nullable CoreSiteValidator validator
    ) {
        if (y < MIN_ABSCESS_Y || y > 144) {
            return null;
        }

        int basePx = Math.floorDiv(x, POCKET_CELL_XZ);
        int basePz = Math.floorDiv(z, POCKET_CELL_XZ);

        float ox = (float) (Math.floorMod(seed ^ 0x51A7BEEFL, 8191L) - 4096);
        float oy = (float) (Math.floorMod((seed >>> 17) ^ 0x293A1D3L, 4093L) - 2046);
        float oz = (float) (Math.floorMod((seed >>> 33) ^ 0x71C3B9EL, 8191L) - 4096);
        float edgeWarp = FastNoise.fbm3D((x + ox) * 0.011F, (y + oy) * 0.017F, (z + oz) * 0.011F, 2) * 0.22F;

        PocketInfo best = null;
        double bestStrength = 0.08;

        for (int dx = -1; dx <= 1; dx++) {
            int px = basePx + dx;
            for (int dz = -1; dz <= 1; dz++) {
                int pz = basePz + dz;
                PocketInfo candidate = createPocketForCell(px, pz, seed, validator);
                if (candidate == null) {
                    continue;
                }

                float nx = (x - candidate.coreX()) / candidate.radiusXZ();
                float ny = (y - candidate.coreY()) / candidate.radiusY();
                float nz = (z - candidate.coreZ()) / candidate.radiusXZ();

                float distSq = nx * nx + ny * ny + nz * nz;
                if (distSq > 1.50F) {
                    continue;
                }

                float normDist = (float) Math.sqrt(distSq) + edgeWarp;
                double strength = hermite01((1.05 - normDist) / 0.28);
                if (strength > bestStrength) {
                    bestStrength = strength;
                    best = new PocketInfo(
                            candidate.coreX(), candidate.coreY(), candidate.coreZ(),
                            candidate.radiusXZ(), candidate.radiusY(), strength);
                }
            }
        }

        return best;
    }

    /**
     * Evaluates the smooth 3D pocket field in [0..1] determining whether (x, y, z) belongs to Abscess Caves.
     * Reaches all the way up to surfaceY so Abscess Caves can breach and open directly onto the Scarlet surface.
     */
    public static double sampleAbscessPocketStrength(
            int x, int y, int z, int surfaceY, long seed, @Nullable CoreSiteValidator validator
    ) {
        if (surfaceY < 58 || y > surfaceY || y < MIN_ABSCESS_Y) {
            return 0.0;
        }

        double botFade = hermite01((y - MIN_ABSCESS_Y) / 12.0);
        if (botFade <= 0.001) {
            return 0.0;
        }

        PocketInfo pocket = findOwningPocketCore(x, y, z, seed, validator);
        if (pocket == null) {
            return 0.0;
        }

        return pocket.strength() * botFade;
    }

    public static boolean isAbscessPocket(
            int x, int y, int z, int surfaceY, long seed, @Nullable CoreSiteValidator validator
    ) {
        return sampleAbscessPocketStrength(x, y, z, surfaceY, seed, validator) > 0.08;
    }

    /**
     * Returns the Abscess pocket core if its center lies inside the given chunk (chunkMinX..+15, chunkMinZ..+15)
     * AND passes the Scarlet core site validator, or null otherwise.
     */
    @Nullable
    public static PocketInfo getCoreInChunk(
            int chunkMinX, int chunkMinZ, long seed, @Nullable CoreSiteValidator validator
    ) {
        int px = Math.floorDiv(chunkMinX + 8, POCKET_CELL_XZ);
        int pz = Math.floorDiv(chunkMinZ + 8, POCKET_CELL_XZ);

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                PocketInfo candidate = createPocketForCell(px + dx, pz + dz, seed, validator);
                if (candidate != null
                        && candidate.coreX() >= chunkMinX && candidate.coreX() < chunkMinX + 16
                        && candidate.coreZ() >= chunkMinZ && candidate.coreZ() < chunkMinZ + 16) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /**
     * Reusable per-chunk 4x4x4 coarse-grid sampler for Abscess Cave cellular carving
     * and the larger central Heart Chamber (carves pure AIR & FLESH_STONE only).
     */
    public static final class ChunkBlisterSampler {
        private static final int GRID_XZ = 5;
        private final int chunkMinX;
        private final int chunkMinZ;
        private final int minY;
        private final int gridYCount;
        private final long seed;

        private final float[] cavityGrid;

        @Nullable
        private final PocketInfo nearbyCore;

        public ChunkBlisterSampler(
                int chunkMinX, int chunkMinZ, int minY, int maxY, long seed, @Nullable CoreSiteValidator validator
        ) {
            this.chunkMinX = chunkMinX;
            this.chunkMinZ = chunkMinZ;
            this.minY = (minY >> 2) << 2;
            int alignedMaxY = ((maxY + 3) >> 2) << 2;
            this.gridYCount = Math.max(2, ((alignedMaxY - this.minY) >> 2) + 1);
            this.seed = seed;

            this.nearbyCore = findNearestPocketCoreXZ(chunkMinX + 8, chunkMinZ + 8, seed, validator);

            int total = GRID_XZ * GRID_XZ * this.gridYCount;
            this.cavityGrid = new float[total];

            buildCoarseGrid();
        }

        @Nullable
        private static PocketInfo findNearestPocketCoreXZ(
                int cx, int cz, long seed, @Nullable CoreSiteValidator validator
        ) {
            int basePx = Math.floorDiv(cx, POCKET_CELL_XZ);
            int basePz = Math.floorDiv(cz, POCKET_CELL_XZ);
            PocketInfo best = null;
            double bestDistSq = 46.0 * 46.0;

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    PocketInfo candidate = createPocketForCell(basePx + dx, basePz + dz, seed, validator);
                    if (candidate == null) {
                        continue;
                    }
                    double ddx = candidate.coreX() - cx;
                    double ddz = candidate.coreZ() - cz;
                    double dSq = ddx * ddx + ddz * ddz;
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        best = candidate;
                    }
                }
            }
            return best;
        }

        private void buildCoarseGrid() {
            float warpOffX = (float) (Math.floorMod(seed ^ 0x1B3C5D7L, 4093L));
            float warpOffY = (float) (Math.floorMod((seed >>> 13) ^ 0x9E3779L, 4093L));
            float warpOffZ = (float) (Math.floorMod((seed >>> 29) ^ 0x6F1A4BL, 4093L));

            for (int gx = 0; gx < GRID_XZ; gx++) {
                int wx = chunkMinX + (gx << 2);
                for (int gz = 0; gz < GRID_XZ; gz++) {
                    int wz = chunkMinZ + (gz << 2);
                    int colBase = (gx * GRID_XZ + gz) * gridYCount;

                    for (int gy = 0; gy < gridYCount; gy++) {
                        int wy = minY + (gy << 2);

                        float warpX = FastNoise.fbm3D((wx + warpOffX) * 0.040F, (wy + warpOffY) * 0.040F, (wz + warpOffZ) * 0.040F, 1) * 4.6F;
                        float warpY = FastNoise.fbm3D((wx + warpOffX + 71.0F) * 0.040F, (wy + warpOffY - 37.0F) * 0.040F, (wz + warpOffZ + 19.0F) * 0.040F, 1) * 0.85F;
                        float warpZ = FastNoise.fbm3D((wx + warpOffX - 53.0F) * 0.040F, (wy + warpOffY + 83.0F) * 0.040F, (wz + warpOffZ - 29.0F) * 0.040F, 1) * 4.6F;

                        float sx = (wx + warpX) / CELL_XZ;
                        float sy = (wy + warpY) / CELL_Y;
                        float sz = (wz + warpZ) / CELL_XZ;

                        int cx0 = Mth.floor(sx);
                        int cy0 = Mth.floor(sy);
                        int cz0 = Mth.floor(sz);

                        float f1Sq = Float.MAX_VALUE;
                        float f2Sq = Float.MAX_VALUE;
                        int nearestCellX = cx0;
                        int nearestCellY = cy0;
                        int nearestCellZ = cz0;
                        float nearestDyNorm = 0.0F;
                        float nearestHorizDist = 1.0F;

                        for (int dx = -1; dx <= 1; dx++) {
                            int ncx = cx0 + dx;
                            for (int dy = -1; dy <= 1; dy++) {
                                int ncy = cy0 + dy;
                                for (int dz = -1; dz <= 1; dz++) {
                                    int ncz = cz0 + dz;
                                    long h = hashCell(ncx, ncy, ncz, seed);
                                    float jx = 0.18F + 0.64F * hashFloat(h);
                                    float jy = 0.22F + 0.56F * hashFloat(h >>> 21);
                                    float jz = 0.18F + 0.64F * hashFloat(h >>> 42);

                                    float px = (ncx + jx) - sx;
                                    float py = (ncy + jy) - sy;
                                    float pz = (ncz + jz) - sz;
                                    float distSq = px * px + py * py + pz * pz;

                                    if (distSq < f1Sq) {
                                        f2Sq = f1Sq;
                                        f1Sq = distSq;
                                        nearestCellX = ncx;
                                        nearestCellY = ncy;
                                        nearestCellZ = ncz;
                                        nearestDyNorm = sy - (ncy + jy);
                                        nearestHorizDist = (float) Math.sqrt(px * px + pz * pz);
                                    } else if (distSq < f2Sq) {
                                        f2Sq = distSq;
                                    }
                                }
                            }
                        }

                        float f1 = (float) Math.sqrt(f1Sq);
                        float f2 = (float) Math.sqrt(f2Sq);
                        float membraneDist = f2 - f1;

                        long cellHash = hashCell(nearestCellX, nearestCellY, nearestCellZ, seed ^ 0x3A5B7C9DL);
                        float cellRadius = 0.49F + 0.11F * hashFloat(cellHash);

                        float floorYNorm = -0.22F;
                        if (hashFloat(cellHash >>> 16) < 0.35F && nearestHorizDist < 0.28F) {
                            float t = 1.0F - (nearestHorizDist / 0.28F);
                            floorYNorm -= t * (2.0F - t) * 0.16F;
                        }
                        float floorOpen = (nearestDyNorm - floorYNorm) * 1.65F;
                        float blisterOpen = Math.min(cellRadius - f1, floorOpen);

                        float fistulaOpen = -1.0F;
                        if (nearestDyNorm > -0.22F && nearestDyNorm < 0.36F && membraneDist < 0.17F && f1 < 0.72F) {
                            float poreField = FastNoise.fbm3D(
                                    (wx + warpOffX + 311.0F) * 0.048F,
                                    (wy + warpOffY - 197.0F) * 0.058F,
                                    (wz + warpOffZ + 439.0F) * 0.048F,
                                    1
                            ) / 0.32F;
                            if (poreField > 0.14F) {
                                fistulaOpen = (poreField - 0.14F) * 0.46F - membraneDist * 0.42F;
                            }
                        }

                        float combinedOpen = Math.max(blisterOpen, fistulaOpen);

                        // Larger Central Heart Chamber around the pocket's single Core!
                        if (nearbyCore != null) {
                            float cdx = (wx - nearbyCore.coreX()) + warpX * 0.42F;
                            float cdz = (wz - nearbyCore.coreZ()) + warpZ * 0.42F;
                            float hd = (float) Math.sqrt(cdx * cdx + cdz * cdz);
                            float dyFromCore = wy - nearbyCore.coreY();

                            float normR = hd / HEART_ROOM_RADIUS;
                            float normUp = (dyFromCore - 1.5F) / 11.5F;
                            float domeDist = (float) Math.sqrt(normR * normR + normUp * normUp);
                            float arenaFloorY = nearbyCore.coreY() + HEART_FLOOR_OFFSET_Y;

                            float heartDomeOpen = (1.02F - domeDist) * 0.72F;
                            float heartFloorOpen = (wy - arenaFloorY) * 0.16F;
                            float heartOpen = Math.min(heartDomeOpen, heartFloorOpen);

                            float tunnelOpen = -1.0F;
                            if (hd >= 13.5F && hd <= 28.0F && dyFromCore >= -3.5F && dyFromCore <= 4.5F) {
                                float minAxisDist = Math.min(Math.abs(cdx), Math.abs(cdz));
                                if (minAxisDist < 4.2F) {
                                    tunnelOpen = (4.2F - minAxisDist) * 0.11F;
                                }
                            }

                            float bossFeatureOpen = Math.max(heartOpen, tunnelOpen);
                            if (hd <= HEART_ROOM_RADIUS + 4.0F && dyFromCore >= -7.0F && dyFromCore <= 14.5F) {
                                combinedOpen = Math.max(combinedOpen, bossFeatureOpen);
                                if (hd <= HEART_ROOM_RADIUS - 1.5F && wy < arenaFloorY) {
                                    combinedOpen = Math.min(combinedOpen, (wy - arenaFloorY) * 0.28F);
                                }
                            } else if (tunnelOpen > combinedOpen) {
                                combinedOpen = tunnelOpen;
                            }
                        }

                        cavityGrid[colBase + gy] = combinedOpen;
                    }
                }
            }
        }

        public float sampleCavityOpenness(int localX, int y, int localZ, double pocketStrength) {
            if (pocketStrength <= 0.08 || y < minY) {
                return -1.0F;
            }
            int gy = (y - minY) >> 2;
            if (gy < 0 || gy >= gridYCount - 1) {
                return -1.0F;
            }

            int gx = localX >> 2;
            int gz = localZ >> 2;
            float fx = (localX & 3) * 0.25F;
            float fy = ((y - minY) & 3) * 0.25F;
            float fz = (localZ & 3) * 0.25F;

            int i00 = (gx * GRID_XZ + gz) * gridYCount + gy;
            int i10 = ((gx + 1) * GRID_XZ + gz) * gridYCount + gy;
            int i01 = (gx * GRID_XZ + (gz + 1)) * gridYCount + gy;
            int i11 = ((gx + 1) * GRID_XZ + (gz + 1)) * gridYCount + gy;

            float c00 = Mth.lerp(fy, cavityGrid[i00], cavityGrid[i00 + 1]);
            float c10 = Mth.lerp(fy, cavityGrid[i10], cavityGrid[i10 + 1]);
            float c01 = Mth.lerp(fy, cavityGrid[i01], cavityGrid[i01 + 1]);
            float c11 = Mth.lerp(fy, cavityGrid[i11], cavityGrid[i11 + 1]);

            float cx0 = Mth.lerp(fx, c00, c10);
            float cx1 = Mth.lerp(fx, c01, c11);
            float rawOpen = Mth.lerp(fz, cx0, cx1);

            float edgePenalty = (float) ((1.0 - Mth.clamp(pocketStrength * 1.4, 0.0, 1.0)) * 0.42);
            return rawOpen - edgePenalty;
        }
    }

    private static long mix64(long h) {
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private static long hashCell(int x, int y, int z, long seed) {
        long h = seed ^ (x * 374761393L) ^ (y * 668265263L) ^ (z * 2147483647L);
        return mix64(h);
    }

    private static float hashFloat(long bits) {
        return (bits & 0xFFFFFFL) / (float) 0x1000000L;
    }

    private static double hermite01(double t) {
        if (t <= 0.0) return 0.0;
        if (t >= 1.0) return 1.0;
        return t * t * (3.0 - 2.0 * t);
    }
}
