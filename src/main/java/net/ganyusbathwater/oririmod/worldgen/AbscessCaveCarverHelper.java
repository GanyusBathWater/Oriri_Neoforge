package net.ganyusbathwater.oririmod.worldgen;

import net.ganyusbathwater.oririmod.util.FastNoise;
import net.minecraft.util.Mth;

/**
 * Deterministic 3D pocket field and 4x4x4 coarse-grid 3D Worley (cellular) blister carver
 * for the Abscess Caves biome inside underground Scarlet territory.
 *
 * - Abscess pockets appear randomly in 3D from directly beneath the Scarlet surface (surfaceY - 12)
 *   all the way down to deep deepslate (Y = -92), smoothly tapering closed at borders.
 * - Within each pocket, 3D domain-warped Worley noise carves wide, walkable bulbous blister chambers
 *   with gently flattened floors and vaulted ceilings, connected by upper-level fistula passages.
 * - Only ~38% of blisters hold shallow, recessed Scarlet Pus pools (1-3 blocks deep in the very bottom bowl),
 *   strictly below fistula tunnel height so pools stay neatly contained and never cascade waterfalls
 *   that flood lower chambers.
 */
public final class AbscessCaveCarverHelper {

    public static final int MIN_ABSCESS_Y = -92;
    public static final int SURFACE_COVER_DEPTH = 12;

    // 3D Worley cell dimensions: wide walkable chambers with comfortable vaulted height
    private static final float CELL_XZ = 20.0F;
    private static final float CELL_Y = 14.0F;

    private AbscessCaveCarverHelper() {
    }

    /**
     * Evaluates the smooth 3D pocket field in [0..1] determining whether (x, y, z) belongs to Abscess Caves.
     */
    public static double sampleAbscessPocketStrength(int x, int y, int z, int surfaceY, long seed) {
        if (surfaceY < 58 || y >= surfaceY - SURFACE_COVER_DEPTH || y < MIN_ABSCESS_Y) {
            return 0.0;
        }

        double topFade = hermite01(((surfaceY - SURFACE_COVER_DEPTH) - y) / 10.0);
        double botFade = hermite01((y - MIN_ABSCESS_Y) / 10.0);
        double vEnv = topFade * botFade;
        if (vEnv <= 0.001) {
            return 0.0;
        }

        float ox = (float) (Math.floorMod(seed ^ 0x51A7BEEFL, 8191L) - 4096);
        float oy = (float) (Math.floorMod((seed >>> 17) ^ 0x293A1D3L, 4093L) - 2046);
        float oz = (float) (Math.floorMod((seed >>> 33) ^ 0x71C3B9EL, 8191L) - 4096);

        double raw = FastNoise.fbm3D(
                (x + ox) * 0.0115F,
                (y + oy) * 0.0155F,
                (z + oz) * 0.0115F,
                2
        ) / 0.32;

        double pocket = hermite01((raw - 0.16) / 0.24);
        return pocket * vEnv;
    }

    public static boolean isAbscessPocket(int x, int y, int z, int surfaceY, long seed) {
        return sampleAbscessPocketStrength(x, y, z, surfaceY, seed) > 0.08;
    }

    /**
     * Reusable per-chunk 4x4x4 coarse-grid sampler for Abscess Cave cellular carving.
     */
    public static final class ChunkBlisterSampler {
        private static final int GRID_XZ = 5;
        private final int chunkMinX;
        private final int chunkMinZ;
        private final int minY;
        private final int gridYCount;
        private final long seed;

        private final float[] cavityGrid;
        private final int[] pusLevelGrid;
        private final float[] radialDistGrid; // normalized XZ radial distance from nearest cell center

        public ChunkBlisterSampler(int chunkMinX, int chunkMinZ, int minY, int maxY, long seed) {
            this.chunkMinX = chunkMinX;
            this.chunkMinZ = chunkMinZ;
            this.minY = (minY >> 2) << 2;
            int alignedMaxY = ((maxY + 3) >> 2) << 2;
            this.gridYCount = Math.max(2, ((alignedMaxY - this.minY) >> 2) + 1);
            this.seed = seed;

            int total = GRID_XZ * GRID_XZ * this.gridYCount;
            this.cavityGrid = new float[total];
            this.pusLevelGrid = new int[total];
            this.radialDistGrid = new float[total];

            buildCoarseGrid();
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

                        // Gentle organic domain warp (small vertical warp preserves level recessed pool rims)
                        float warpX = FastNoise.fbm3D((wx + warpOffX) * 0.042F, (wy + warpOffY) * 0.042F, (wz + warpOffZ) * 0.042F, 1) * 4.4F;
                        float warpY = FastNoise.fbm3D((wx + warpOffX + 71.0F) * 0.042F, (wy + warpOffY - 37.0F) * 0.042F, (wz + warpOffZ + 19.0F) * 0.042F, 1) * 0.85F;
                        float warpZ = FastNoise.fbm3D((wx + warpOffX - 53.0F) * 0.042F, (wy + warpOffY + 83.0F) * 0.042F, (wz + warpOffZ - 29.0F) * 0.042F, 1) * 4.4F;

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
                        float nearestCenterYWorld = wy;
                        float nearestDyNorm = 0.0F;
                        float nearestHorizDist = 1.0F;

                        for (int dx = -1; dx <= 1; dx++) {
                            int ncx = cx0 + dx;
                            for (int dy = -1; dy <= 1; dy++) {
                                int ncy = cy0 + dy;
                                for (int dz = -1; dz <= 1; dz++) {
                                    int ncz = cz0 + dz;
                                    long h = hashCell(ncx, ncy, ncz, seed);
                                    float jx = 0.20F + 0.60F * hashFloat(h);
                                    float jy = 0.24F + 0.52F * hashFloat(h >>> 21);
                                    float jz = 0.20F + 0.60F * hashFloat(h >>> 42);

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
                                        nearestCenterYWorld = (ncy + jy) * CELL_Y;
                                        nearestDyNorm = sy - (ncy + jy); // negative = below center (floor), positive = above (ceiling)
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
                        float cellRadius = 0.48F + 0.10F * hashFloat(cellHash); // ~9.6 to 11.6 blocks radius

                        // ~42% of blisters get a shallow recessed Scarlet Pus tide-pool carved into the center of the flat floor
                        boolean hasPusPool = hashFloat(cellHash >>> 16) < 0.42F;
                        int pusSurfaceY = Integer.MIN_VALUE;

                        // Flat walkable floor plane at dy = -0.22; pools carve a recessed basin well below the dry rim
                        float floorYNorm = -0.22F;
                        if (hasPusPool) {
                            // Waterline sits ~1.1 blocks BELOW the outer dry floor so every pool is bounded 360° by solid rim
                            pusSurfaceY = Mth.floor(nearestCenterYWorld - 0.30F * CELL_Y);
                            if (nearestHorizDist < 0.32F) {
                                float t = 1.0F - (nearestHorizDist / 0.32F);
                                float basinShape = t * (2.0F - t); // broad shallow bowl, max ~2.2 blocks below waterline
                                floorYNorm -= basinShape * 0.24F;
                            }
                        }
                        float floorOpen = (nearestDyNorm - floorYNorm) * 1.65F;
                        float blisterOpen = Math.min(cellRadius - f1, floorOpen);

                        // Pinched fistula passages connect neighboring chambers ONLY above the walkable floor rim
                        // so upper pools NEVER leak sideways and cascade waterfalls down into lower chambers!
                        float fistulaOpen = -1.0F;
                        boolean aboveFloorRim = (pusSurfaceY == Integer.MIN_VALUE)
                                ? (nearestDyNorm > -0.20F && nearestDyNorm < 0.30F)
                                : (wy >= pusSurfaceY + 2 && nearestDyNorm > -0.20F && nearestDyNorm < 0.30F);
                        if (aboveFloorRim && membraneDist < 0.14F && f1 < 0.68F) {
                            float poreField = FastNoise.fbm3D(
                                    (wx + warpOffX + 311.0F) * 0.052F,
                                    (wy + warpOffY - 197.0F) * 0.065F,
                                    (wz + warpOffZ + 439.0F) * 0.052F,
                                    1
                            ) / 0.32F;
                            if (poreField > 0.22F) {
                                fistulaOpen = (poreField - 0.22F) * 0.42F - membraneDist * 0.45F;
                            }
                        }

                        cavityGrid[colBase + gy] = Math.max(blisterOpen, fistulaOpen);
                        pusLevelGrid[colBase + gy] = pusSurfaceY;
                        radialDistGrid[colBase + gy] = nearestHorizDist;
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

        /**
         * Returns the nearest cell's Scarlet Pus surface Y ONLY inside the recessed inner basin
         * (leaving a solid walkable rim around the outer edge of every chamber), or Integer.MIN_VALUE if dry.
         */
        public int samplePusSurfaceY(int localX, int y, int localZ) {
            int gy = Mth.clamp((y - minY + 2) >> 2, 0, gridYCount - 1);
            int gx = Mth.clamp((localX + 2) >> 2, 0, GRID_XZ - 1);
            int gz = Mth.clamp((localZ + 2) >> 2, 0, GRID_XZ - 1);
            int idx = (gx * GRID_XZ + gz) * gridYCount + gy;
            // Restrict pus strictly to the inner basin bowl (radialDist < 0.34) so outer walls/rims stay dry & leak-proof
            if (radialDistGrid[idx] > 0.34F) {
                return Integer.MIN_VALUE;
            }
            return pusLevelGrid[idx];
        }

        /**
         * Unmasked cell pus surface Y for hydrating surrounding Flesh Stone rim walls.
         */
        public int sampleRawCellPusY(int localX, int y, int localZ) {
            int gy = Mth.clamp((y - minY + 2) >> 2, 0, gridYCount - 1);
            int gx = Mth.clamp((localX + 2) >> 2, 0, GRID_XZ - 1);
            int gz = Mth.clamp((localZ + 2) >> 2, 0, GRID_XZ - 1);
            return pusLevelGrid[(gx * GRID_XZ + gz) * gridYCount + gy];
        }
    }

    private static long hashCell(int x, int y, int z, long seed) {
        long h = seed ^ (x * 374761393L) ^ (y * 668265263L) ^ (z * 2147483647L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private static float hashFloat(long h) {
        return (h & 0xFFFFFL) / (float) 0x100000;
    }

    private static double hermite01(double t) {
        double c = Mth.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }
}
