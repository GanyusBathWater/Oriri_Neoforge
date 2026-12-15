package net.ganyusbathwater.oririmod.client.render.world.haze;

import net.ganyusbathwater.oririmod.block.custom.DenseFogSourceBlock;
import net.ganyusbathwater.oririmod.block.custom.FogSourceBlock;
import net.ganyusbathwater.oririmod.block.custom.VolumeFogSourceBlock;
import net.ganyusbathwater.oririmod.block.entity.FogSourceBlockEntity;
import net.ganyusbathwater.oririmod.world.fog.ClientFogAnchorCache;
import net.ganyusbathwater.oririmod.world.fog.FogAnchor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sliding-window terrain heightfield &amp; local {@link FogSourceBlock} patch cache.
 * <p>
 * Key behaviors:
 * <ul>
 *   <li>Uses client-synced {@link Heightmap.Types#MOTION_BLOCKING} with canopy/prop filtering so
 *       surface mist rests on true ground (ignoring leaves, floating branches, fences, lanterns,
 *       and non-full-block props).</li>
 *   <li>Applies edge-stopping bilateral smoothing so 45&deg; hills become smooth ramps while floor
 *       haze stays flat and hugs rising walls flush (filling tight alleyways cleanly).</li>
 *   <li>Computes a smooth distance-field {@code openEdgeFade} at open cliff rims, drop-offs, and
 *       unloaded boundaries so mist always dissolves to zero opacity before any open mesh edge.</li>
 *   <li>Tracks night-time and lingering post-rain moisture smoothly for natural biome haze.</li>
 *   <li>Discovers nearby {@link FogSourceBlockEntity} blocks via O(1) chunk BE maps and builds
 *       1-block-precision, wall-hugging, ledge-feathered BFS floor patches for structures &amp; dungeons.</li>
 * </ul>
 */
public final class GroundHazeGrid {

    public static final int CELL_STEP = 2;
    public static final int LOCAL_CELL_STEP = 1;
    public static final int FAR_CELL_STEP = 8;
    public static final int FAR_HALF_CELLS = 64;
    public static final int FAR_GRID_SIZE = FAR_HALF_CELLS * 2 + 1; // 129x129 @ 8 blocks = 1024x1024 (512-block radius!)
    public static final int FAR_CELLS = FAR_GRID_SIZE * FAR_GRID_SIZE;
    public static final int FAR_PATCH_MAX_RADIUS = 480;
    public static final float WALL_HEIGHT_THRESHOLD = 3.0F;
    public static final float INVALID_Y_CUTOFF = -90000.0F;
    // On a 1-block local grid, 45-degree stairs climb <= 1.0 block per step; >= 1.75 in 1 block is a vertical wall/obstacle
    private static final float LOCAL_STEP_CLIMB_MAX = 1.35F;
    private static final float INVALID_Y = -99999.0F;
    private static final float DEEP_DROP_Y = -88888.0F;
    private static final int LIGHT_REFRESH_SLICES = 8;

    // Sliding surface grid state
    private int gridSize = 0;
    private int halfCells = 0;
    private int originCellX = Integer.MIN_VALUE;
    private int originCellZ = Integer.MIN_VALUE;
    private int anchorCamY = Integer.MIN_VALUE;
    private ClientLevel lastLevel = null;
    private int lightSliceCursor = 0;
    private boolean hasAnyActiveSurfaceHaze = false;
    private int surfaceMeshVersion = 1;
    private int localMeshVersion = 1;
    private int volumeMeshVersion = 1;

    // Far-horizon sliding surface grid (129x129 @ 8 blocks = 512-block radius, samples vanilla + async Distant Horizons LODs!)
    private int farOriginCellX = Integer.MIN_VALUE;
    private int farOriginCellZ = Integer.MIN_VALUE;
    private int farFillCursor = FAR_GRID_SIZE;
    private int farDhScanCursor = 0;
    private int farDhCooldownTicks = 0;
    private boolean hasAnyActiveFarSurfaceHaze = false;
    private int farSurfaceMeshVersion = 1;
    private float lastSurfaceAlphaNight = -1.0F;
    private float lastSurfaceAlphaWet = -1.0F;
    private float lastFarAlphaNight = -1.0F;
    private float lastFarAlphaWet = -1.0F;
    private final DistantHorizonsFogCompat.DhAsyncBatch dhAsyncBatch = new DistantHorizonsFogCompat.DhAsyncBatch();
    private final float[] farDespikedY = new float[FAR_CELLS];

    final float[] farRawY = new float[FAR_CELLS];
    final float[] farSmoothY = new float[FAR_CELLS];
    final GroundHazeProfile[] farCellProfile = new GroundHazeProfile[FAR_CELLS];
    final float[] farRawR = new float[FAR_CELLS];
    final float[] farRawG = new float[FAR_CELLS];
    final float[] farRawB = new float[FAR_CELLS];
    final float[] farRawAlpha = new float[FAR_CELLS];
    final float[] farRawLayer2 = new float[FAR_CELLS];
    final float[] farSmoothR = new float[FAR_CELLS];
    final float[] farSmoothG = new float[FAR_CELLS];
    final float[] farSmoothB = new float[FAR_CELLS];
    final float[] farSmoothAlpha = new float[FAR_CELLS];
    final float[] farSmoothLayer2 = new float[FAR_CELLS];
    final int[] farPackedLight = new int[FAR_CELLS];

    // Per-vertex raw & smoothed buffers (size = gridSize * gridSize)
    float[] rawY = new float[0];
    float[] smoothY = new float[0];
    private float[] surfaceTmpY = new float[0];
    private float[] surfaceOpenDist = new float[0];
    float[] openEdgeFade = new float[0]; // 1.0 inside & against rising walls; smoothly 0.0 at open cliff rims & borders
    boolean[] nearSurfaceWall = new boolean[0]; // true if adjacent to a >=3-block rising wall (keeps puffs compact so they don't poke through thin walls)
    GroundHazeProfile[] cellProfile = new GroundHazeProfile[0];

    float[] rawR = new float[0];
    float[] rawG = new float[0];
    float[] rawB = new float[0];
    float[] rawAlpha = new float[0];
    float[] rawLayer1 = new float[0];
    float[] rawLayer2 = new float[0];

    float[] smoothR = new float[0];
    float[] smoothG = new float[0];
    float[] smoothB = new float[0];
    float[] smoothAlpha = new float[0];
    float[] smoothLayer1 = new float[0];
    float[] smoothLayer2 = new float[0];

    int[] packedLight = new int[0];

    // Weather & time-of-day atmospheric modulation
    private float wetness = 0.0F;
    private float smoothNight = 0.0F;
    private int tickCounter = 0;

    // Local FogSourceBlock & chunk-attached FogAnchor patches (keyed by BlockPos.asLong())
    private final Map<Long, LocalFogPatch> localPatches = new HashMap<>();
    private final List<LocalFogPatch> activeLocalPatches = new ArrayList<>();
    private final List<LocalFogPatch> activeFarLocalPatches = new ArrayList<>();
    private final Map<Long, VolumeFogPatch> volumePatches = new HashMap<>();
    private final List<VolumeFogPatch> activeVolumePatches = new ArrayList<>();
    private final List<VolumeFogPatch> activeFarVolumePatches = new ArrayList<>();
    private int farLocalVersion = 1;
    private int farVolumeVersion = 1;
    private final Set<Long> scratchSeenLocalKeys = new HashSet<>();
    private final Set<Long> scratchSeenVolumeKeys = new HashSet<>();
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();
    private long lastAnchorCacheVersion = -1L;
    private int localRefreshCursor = 0;
    private int volumeRefreshCursor = 0;
    private boolean localRenderDirty = true;
    private boolean volumeRenderDirty = true;
    private int lastLocalBakeCellX = Integer.MIN_VALUE;
    private int lastLocalBakeCellZ = Integer.MIN_VALUE;
    private int lastVolumeBakeCellX = Integer.MIN_VALUE;
    private int lastVolumeBakeCellZ = Integer.MIN_VALUE;

    // Reusable unified heightfield composite grid (radius 192 -> 385x385, extends well into Distant Horizons LOD range!)
    public static final int COMP_RADIUS = 192;
    public static final int COMP_SIZE = COMP_RADIUS * 2 + 1;
    private static final int COMP_CELLS = COMP_SIZE * COMP_SIZE;
    private final LocalCompositeGrid localCompositeGrid = new LocalCompositeGrid();
    private final VolumeCompositeGrid volumeCompositeGrid = new VolumeCompositeGrid();
    private float[] compColorW;
    private float[] compDenseMaxTopY;
    private float[] volColorW;

    /**
     * Deduplicated 1-block-precision composite grid merging all overlapping {@code FogSourceBlock}s
     * and chunk-attached {@code FogAnchor}s across a 289x289 area around the camera (144-block radius),
     * ready for direct upload into the GPU volumetric heightfield textures.
     */
    public static final class LocalCompositeGrid {
        public int originX;
        public int originZ;
        public final int size = COMP_SIZE;
        public int dirtyMinX;
        public int dirtyMaxX = -1;
        public int dirtyMinZ;
        public int dirtyMaxZ = -1;
        public boolean hasData;
        public float minFloorY;
        public float maxFogTopY;

        public final float[] smoothY = new float[COMP_CELLS];
        public final float[] fogHeight = new float[COMP_CELLS];
        public final float[] maskAlpha = new float[COMP_CELLS];
        public final float[] edgeFade = new float[COMP_CELLS];
        public final float[] denseWeight = new float[COMP_CELLS];
        public final float[] r = new float[COMP_CELLS];
        public final float[] g = new float[COMP_CELLS];
        public final float[] b = new float[COMP_CELLS];
        public final int[] packedLight = new int[COMP_CELLS];
        public final boolean[] solidWall = new boolean[COMP_CELLS];
        public final List<LocalFogPatch> overflowPatches = new ArrayList<>();

        void clear() {
            hasData = false;
            dirtyMinX = COMP_SIZE;
            dirtyMaxX = -1;
            dirtyMinZ = COMP_SIZE;
            dirtyMaxZ = -1;
            minFloorY = Float.MAX_VALUE;
            maxFogTopY = -Float.MAX_VALUE;
            overflowPatches.clear();
        }
    }

    /**
     * Deduplicated 1-block-precision 3D floating room-volume composite grid merging all nearby
     * {@link VolumeFogSourceBlock}s and volume {@link FogAnchor}s. Arrays are allocated lazily on
     * first volume emitter discovery so zero extra memory is used when no volume fog is present.
     */
    public static final class VolumeCompositeGrid {
        public int originX;
        public int originZ;
        public final int size = COMP_SIZE;
        public int dirtyMinX;
        public int dirtyMaxX = -1;
        public int dirtyMinZ;
        public int dirtyMaxZ = -1;
        public boolean hasData;
        public float minBottomY;
        public float maxTopY;

        public float[] bottomY;
        public float[] topY;
        public float[] density;
        public float[] mask;
        public float[] r;
        public float[] g;
        public float[] b;
        public int[] packedLight;
        public boolean[] solidWall;

        void ensureAllocated() {
            if (bottomY != null) return;
            bottomY = new float[COMP_CELLS];
            topY = new float[COMP_CELLS];
            density = new float[COMP_CELLS];
            mask = new float[COMP_CELLS];
            r = new float[COMP_CELLS];
            g = new float[COMP_CELLS];
            b = new float[COMP_CELLS];
            packedLight = new int[COMP_CELLS];
            solidWall = new boolean[COMP_CELLS];
        }

        void clear() {
            hasData = false;
            dirtyMinX = COMP_SIZE;
            dirtyMaxX = -1;
            dirtyMinZ = COMP_SIZE;
            dirtyMaxZ = -1;
            minBottomY = Float.MAX_VALUE;
            maxTopY = -Float.MAX_VALUE;
        }
    }

    /**
     * Wall-bounded 3D floating room-filling fog patch centered on a {@link VolumeFogSourceBlock}.
     */
    public static final class VolumeFogPatch {
        public final BlockPos sourcePos;
        public final int density;
        public final FogSourceBlock.FogColor color;
        public final float radiusXZ;
        public final float halfHeight;
        public final float baseAlpha;
        public final int gridSize;
        public final int originX;
        public final int originZ;
        public final float[] bottomY;
        public final float[] topY;
        public final float[] alphaMask;
        public final boolean[] solidWall;
        public final int[] packedLight;
        long lastSeenTick;
        int lightRefreshTick;
        int geoRefreshTick;

        VolumeFogPatch(BlockPos sourcePos, int density, FogSourceBlock.FogColor color, int gridSize, int originX, int originZ) {
            this.sourcePos = sourcePos.immutable();
            this.density = density;
            this.color = color;
            this.radiusXZ = VolumeFogSourceBlock.getVolumeRadiusXZ(density);
            this.halfHeight = VolumeFogSourceBlock.getVolumeHalfHeight(density);
            this.baseAlpha = VolumeFogSourceBlock.getVolumeAlphaForDensity(density);
            this.gridSize = gridSize;
            this.originX = originX;
            this.originZ = originZ;
            int n = gridSize * gridSize;
            this.bottomY = new float[n];
            this.topY = new float[n];
            this.alphaMask = new float[n];
            this.solidWall = new boolean[n];
            this.packedLight = new int[n];
        }
    }

    public static final class LocalFogPatch {
        public final BlockPos sourcePos;
        public final int density;
        public final FogSourceBlock.FogColor color;
        public final boolean dense;
        public final float radius;
        public final float baseAlpha;
        public final int gridSize;
        public final int originX;
        public final int originZ;
        public final float[] smoothY;
        public final float[] fluidHeight;  // non-null for dense fluid-basin fog: exact level-surface thickness per cell
        public final float[] alphaMask;    // pure emitter optical density (baseAlpha)
        public final float[] openEdgeFade; // spatial coverage mask (radial * shoreline/edge fade; 1.0 against solid walls)
        public final boolean[] solidWall;  // true for unvisited rising walls (enables flush wall hugging)
        public final byte[] wallDist;      // 1 = adjacent to solid wall, 2 = 2 blocks away, 3 = open interior
        public final boolean[] narrowAlley; // true if walls flank opposite sides (ensures dense puff fill in 1-block alleys)
        public final int[] packedLight;
        public float baseSurfaceY;         // fluid sea-level top Y for dense patches
        long lastSeenTick;
        int lightRefreshTick;
        int geoRefreshTick;

        LocalFogPatch(BlockPos sourcePos, int density, FogSourceBlock.FogColor color, boolean dense, int gridSize, int originX, int originZ) {
            this.sourcePos = sourcePos.immutable();
            this.density = density;
            this.color = color;
            this.dense = dense;
            this.radius = dense ? DenseFogSourceBlock.getDenseRadiusForDensity(density) : FogSourceBlock.getRadiusForDensity(density);
            this.baseAlpha = dense ? DenseFogSourceBlock.getDenseAlphaForDensity(density) : FogSourceBlock.getAlphaForDensity(density);
            this.gridSize = gridSize;
            this.originX = originX;
            this.originZ = originZ;
            int n = gridSize * gridSize;
            this.smoothY = new float[n];
            this.fluidHeight = dense ? new float[n] : null;
            this.alphaMask = new float[n];
            this.openEdgeFade = new float[n];
            this.solidWall = new boolean[n];
            this.wallDist = new byte[n];
            this.narrowAlley = new boolean[n];
            this.packedLight = new int[n];
        }
    }

    public void reset() {
        this.lastLevel = null;
        this.originCellX = Integer.MIN_VALUE;
        this.originCellZ = Integer.MIN_VALUE;
        this.farOriginCellX = Integer.MIN_VALUE;
        this.farOriginCellZ = Integer.MIN_VALUE;
        this.farFillCursor = FAR_GRID_SIZE;
        this.farDhScanCursor = 0;
        this.farDhCooldownTicks = 0;
        this.lastSurfaceAlphaNight = -1.0F;
        this.lastSurfaceAlphaWet = -1.0F;
        this.lastFarAlphaNight = -1.0F;
        this.lastFarAlphaWet = -1.0F;
        this.anchorCamY = Integer.MIN_VALUE;
        this.hasAnyActiveSurfaceHaze = false;
        this.hasAnyActiveFarSurfaceHaze = false;
        Arrays.fill(this.farRawY, INVALID_Y);
        Arrays.fill(this.farSmoothY, INVALID_Y);
        Arrays.fill(this.farSmoothAlpha, 0.0F);
        Arrays.fill(this.farCellProfile, GroundHazeProfile.NONE);
        DistantHorizonsFogCompat.clearTerrainCache();
        this.localPatches.clear();
        this.activeLocalPatches.clear();
        this.activeFarLocalPatches.clear();
        this.volumePatches.clear();
        this.activeVolumePatches.clear();
        this.activeFarVolumePatches.clear();
        this.localCompositeGrid.clear();
        this.volumeCompositeGrid.clear();
        this.localRenderDirty = true;
        this.volumeRenderDirty = true;
        this.lastLocalBakeCellX = Integer.MIN_VALUE;
        this.lastLocalBakeCellZ = Integer.MIN_VALUE;
        this.lastVolumeBakeCellX = Integer.MIN_VALUE;
        this.lastVolumeBakeCellZ = Integer.MIN_VALUE;
        this.lastAnchorCacheVersion = -1L;
        this.surfaceMeshVersion++;
        this.farSurfaceMeshVersion++;
        this.localMeshVersion++;
        this.volumeMeshVersion++;
        this.farLocalVersion++;
        this.farVolumeVersion++;
    }

    public LocalCompositeGrid getLocalCompositeGrid() {
        return localCompositeGrid;
    }

    public VolumeCompositeGrid getVolumeCompositeGrid() {
        return volumeCompositeGrid;
    }

    public int getSurfaceMeshVersion() {
        return surfaceMeshVersion;
    }

    public int getFarSurfaceMeshVersion() {
        return farSurfaceMeshVersion;
    }

    public int getLocalMeshVersion() {
        return localMeshVersion;
    }

    public int getVolumeMeshVersion() {
        return volumeMeshVersion;
    }

    public int getFarLocalVersion() {
        return farLocalVersion;
    }

    public int getFarVolumeVersion() {
        return farVolumeVersion;
    }

    public List<VolumeFogPatch> getActiveVolumePatches() {
        return activeVolumePatches;
    }

    public List<LocalFogPatch> getActiveFarLocalPatches() {
        return activeFarLocalPatches;
    }

    public List<VolumeFogPatch> getActiveFarVolumePatches() {
        return activeFarVolumePatches;
    }

    public int getGridSize() {
        return gridSize;
    }

    public int getOriginWorldX() {
        return originCellX * CELL_STEP;
    }

    public int getOriginWorldZ() {
        return originCellZ * CELL_STEP;
    }

    public int getFarOriginWorldX() {
        return farOriginCellX * FAR_CELL_STEP;
    }

    public int getFarOriginWorldZ() {
        return farOriginCellZ * FAR_CELL_STEP;
    }

    public boolean hasFarOrigin() {
        return farOriginCellX != Integer.MIN_VALUE;
    }

    public boolean hasActiveSurfaceHaze() {
        return hasAnyActiveSurfaceHaze;
    }

    public boolean hasActiveFarSurfaceHaze() {
        return hasAnyActiveFarSurfaceHaze;
    }

    public List<LocalFogPatch> getActiveLocalPatches() {
        return activeLocalPatches;
    }

    public float getNightFactor() {
        return smoothNight;
    }

    public float getPostRainFactor() {
        return wetness;
    }

    /**
     * Called once per client tick to advance weather/night atmosphere, shift the sliding heightfield
     * if the player moved across a 2-block boundary, retry newly loaded chunks, refresh light slices,
     * and discover nearby FogSource blocks.
     */
    public void tick(ClientLevel level, double camX, double camY, double camZ, int configRadius) {
        if (level != this.lastLevel) {
            reset();
            this.lastLevel = level;
            this.wetness = level.getRainLevel(1.0F);
            this.smoothNight = computeNightFactor(level);
        }

        tickCounter++;

        // 1. Track night & lingering post-rain atmospheric moisture
        float targetNight = computeNightFactor(level);
        this.smoothNight = Mth.lerp(0.04F, this.smoothNight, targetNight);

        float rainLevel = level.getRainLevel(1.0F);
        if (rainLevel > 0.05F) {
            this.wetness = Math.min(1.0F, this.wetness + 0.0035F * rainLevel);
        } else if (this.wetness > 0.0F) {
            this.wetness = Math.max(0.0F, this.wetness - (1.0F / 3000.0F));
        }

        // 2. Ensure near surface grid allocation matches configured radius (clamped 24..144)
        int clampedRadius = Mth.clamp(configRadius, 24, 144);
        int desiredHalfCells = (clampedRadius + CELL_STEP - 1) / CELL_STEP;
        int desiredSize = desiredHalfCells * 2 + 1;
        if (desiredSize != this.gridSize) {
            allocateSurfaceGrid(desiredSize, desiredHalfCells);
            this.originCellX = Integer.MIN_VALUE;
            this.originCellZ = Integer.MIN_VALUE;
        }

        int centerCellX = Math.floorDiv(Mth.floor(camX), CELL_STEP);
        int centerCellZ = Math.floorDiv(Mth.floor(camZ), CELL_STEP);
        int targetOriginX = centerCellX - halfCells;
        int targetOriginZ = centerCellZ - halfCells;
        int currentCamY = Mth.floor(camY);

        boolean geometryChanged = false;
        boolean bigVerticalMove = (anchorCamY == Integer.MIN_VALUE || Math.abs(currentCamY - anchorCamY) >= 8);
        if (originCellX == Integer.MIN_VALUE || bigVerticalMove
                || Math.abs(targetOriginX - originCellX) >= gridSize
                || Math.abs(targetOriginZ - originCellZ) >= gridSize) {
            originCellX = targetOriginX;
            originCellZ = targetOriginZ;
            anchorCamY = currentCamY;
            fillAllSurfaceColumns(level);
            geometryChanged = true;
        } else if (targetOriginX != originCellX || targetOriginZ != originCellZ) {
            shiftSurfaceGrid(level, targetOriginX - originCellX, targetOriginZ - originCellZ);
            originCellX = targetOriginX;
            originCellZ = targetOriginZ;
            geometryChanged = true;
        }

        // 3. Incremental lightmap refresh + retry any previously unloaded INVALID_Y cells whose chunk arrived
        if (refreshSurfaceSliceAndPendingChunks(level)) {
            geometryChanged = true;
        }

        boolean atmosphereChanged = Math.abs(smoothNight - lastSurfaceAlphaNight) > 0.004F
                || Math.abs(wetness - lastSurfaceAlphaWet) > 0.004F;
        if (geometryChanged) {
            if (atmosphereChanged) {
                refreshRawAlphaFromProfiles();
                lastSurfaceAlphaNight = smoothNight;
                lastSurfaceAlphaWet = wetness;
            }
            rebuildSurfaceSmoothingAndEdges();
            surfaceMeshVersion++;
        } else if (atmosphereChanged && (tickCounter % 10) == 0) {
            refreshRawAlphaFromProfiles();
            smoothBiomeColorsAndAlpha();
            lastSurfaceAlphaNight = smoothNight;
            lastSurfaceAlphaWet = wetness;
            surfaceMeshVersion++;
        } else if (hasAnyActiveSurfaceHaze && lightSliceCursor == 0 && (tickCounter % 40) == 0) {
            // Periodic gentle lightmap sync without spamming idle GPU texture uploads
            surfaceMeshVersion++;
        }

        // 3b. Update Far-Horizon 512-block LOD surface grid (samples vanilla chunks + Distant Horizons LOD terrain!)
        tickFarSurfaceGrid(level, camX, camZ);

        // 4. Discover & maintain local FogSourceBlock + VolumeFogSourceBlock + chunk-attached FogAnchors
        int localScanRadius = Math.max(clampedRadius + 28, COMP_RADIUS + 28);
        long anchorVer = ClientFogAnchorCache.getVersion();
        if ((tickCounter & 3) == 0 || geometryChanged || anchorVer != lastAnchorCacheVersion) {
            lastAnchorCacheVersion = anchorVer;
            updateLocalFogPatches(level, camX, camY, camZ, localScanRadius);
        } else {
            if (!activeLocalPatches.isEmpty()) {
                refreshOneStaleLocalPatch(level);
            }
            if (!activeVolumePatches.isEmpty()) {
                refreshOneStaleVolumePatch(level);
            }
        }

        // 5. Rebuild deduplicated ground & volume composite grids only when patches change or player moves >= 8 blocks
        int bakeCellX = Math.floorDiv(Mth.floor(camX), 8);
        int bakeCellZ = Math.floorDiv(Mth.floor(camZ), 8);
        if (localRenderDirty || bakeCellX != lastLocalBakeCellX || bakeCellZ != lastLocalBakeCellZ) {
            lastLocalBakeCellX = bakeCellX;
            lastLocalBakeCellZ = bakeCellZ;
            localRenderDirty = false;
            rebuildDeduplicatedLocalBuffer(Mth.floor(camX), Mth.floor(camZ));
        }
        if (volumeRenderDirty || (!activeVolumePatches.isEmpty()
                && (bakeCellX != lastVolumeBakeCellX || bakeCellZ != lastVolumeBakeCellZ))) {
            lastVolumeBakeCellX = bakeCellX;
            lastVolumeBakeCellZ = bakeCellZ;
            volumeRenderDirty = false;
            rebuildDeduplicatedVolumeGrid(Mth.floor(camX), Mth.floor(camZ));
        }
    }

    private static float computeNightFactor(ClientLevel level) {
        // getTimeOfDay: 0.0 = noon, 0.25 = sunset, 0.5 = midnight (Elderwoods fixed_time=18000), 0.75 = sunrise
        float timeOfDay = level.getTimeOfDay(1.0F);
        float sunCos = Mth.cos(timeOfDay * Mth.TWO_PI);
        float t = Mth.clamp((0.22F - sunCos) / 0.40F, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private void allocateSurfaceGrid(int size, int half) {
        this.gridSize = size;
        this.halfCells = half;
        int n = size * size;
        rawY = new float[n];
        smoothY = new float[n];
        surfaceTmpY = new float[n];
        surfaceOpenDist = new float[n];
        openEdgeFade = new float[n];
        nearSurfaceWall = new boolean[n];
        cellProfile = new GroundHazeProfile[n];
        Arrays.fill(cellProfile, GroundHazeProfile.NONE);
        rawR = new float[n];
        rawG = new float[n];
        rawB = new float[n];
        rawAlpha = new float[n];
        rawLayer1 = new float[n];
        rawLayer2 = new float[n];
        smoothR = new float[n];
        smoothG = new float[n];
        smoothB = new float[n];
        smoothAlpha = new float[n];
        smoothLayer1 = new float[n];
        smoothLayer2 = new float[n];
        packedLight = new int[n];
    }

    private void fillAllSurfaceColumns(ClientLevel level) {
        for (int gz = 0; gz < gridSize; gz++) {
            for (int gx = 0; gx < gridSize; gx++) {
                sampleSurfaceCell(level, gx, gz);
            }
        }
    }

    private void shiftSurfaceGrid(ClientLevel level, int dx, int dz) {
        int xStart = dx > 0 ? 0 : gridSize - 1;
        int xEnd = dx > 0 ? gridSize : -1;
        int xStep = dx > 0 ? 1 : -1;

        int zStart = dz > 0 ? 0 : gridSize - 1;
        int zEnd = dz > 0 ? gridSize : -1;
        int zStep = dz > 0 ? 1 : -1;

        for (int gz = zStart; gz != zEnd; gz += zStep) {
            int srcZ = gz + dz;
            for (int gx = xStart; gx != xEnd; gx += xStep) {
                int srcX = gx + dx;
                int dstIdx = gz * gridSize + gx;
                if (srcX >= 0 && srcX < gridSize && srcZ >= 0 && srcZ < gridSize) {
                    int srcIdx = srcZ * gridSize + srcX;
                    rawY[dstIdx] = rawY[srcIdx];
                    cellProfile[dstIdx] = cellProfile[srcIdx];
                    rawR[dstIdx] = rawR[srcIdx];
                    rawG[dstIdx] = rawG[srcIdx];
                    rawB[dstIdx] = rawB[srcIdx];
                    rawAlpha[dstIdx] = rawAlpha[srcIdx];
                    rawLayer1[dstIdx] = rawLayer1[srcIdx];
                    rawLayer2[dstIdx] = rawLayer2[srcIdx];
                    packedLight[dstIdx] = packedLight[srcIdx];
                }
            }
        }

        originCellX += dx;
        originCellZ += dz;

        for (int gz = 0; gz < gridSize; gz++) {
            boolean newRow = (dz > 0 && gz >= gridSize - dz) || (dz < 0 && gz < -dz);
            for (int gx = 0; gx < gridSize; gx++) {
                boolean newCol = (dx > 0 && gx >= gridSize - dx) || (dx < 0 && gx < -dx);
                if (newRow || newCol) {
                    sampleSurfaceCell(level, gx, gz);
                }
            }
        }

        originCellX -= dx;
        originCellZ -= dz;
    }

    private void sampleSurfaceCell(ClientLevel level, int gx, int gz) {
        int idx = gz * gridSize + gx;
        int wx = (originCellX + gx) * CELL_STEP;
        int wz = (originCellZ + gz) * CELL_STEP;

        if (!level.getChunkSource().hasChunk(wx >> 4, wz >> 4)) {
            rawY[idx] = INVALID_Y;
            cellProfile[idx] = GroundHazeProfile.NONE;
            rawAlpha[idx] = 0.0F;
            packedLight[idx] = LightTexture.FULL_BRIGHT;
            return;
        }

        float groundY = sampleCanopySafeSurfaceY(level, wx, wz);
        rawY[idx] = groundY;

        if (groundY <= INVALID_Y + 1.0F) {
            cellProfile[idx] = GroundHazeProfile.NONE;
            rawAlpha[idx] = 0.0F;
            return;
        }

        int sampleY = Mth.floor(groundY);
        scratchPos.set(wx, sampleY, wz);
        Holder<Biome> biome = level.getBiome(scratchPos);
        GroundHazeProfile profile = GroundHazeRegistry.getProfile(biome);

        cellProfile[idx] = profile;
        rawR[idx] = profile.r();
        rawG[idx] = profile.g();
        rawB[idx] = profile.b();
        rawLayer1[idx] = profile.layer1Height();
        rawLayer2[idx] = profile.layer2Height();
        rawAlpha[idx] = computeProfileAlpha(profile);

        scratchPos.set(wx, sampleY + 1, wz);
        packedLight[idx] = sampleSurfacePackedLight(level, scratchPos);
    }

    private void refreshRawAlphaFromProfiles() {
        int n = gridSize * gridSize;
        for (int idx = 0; idx < n; idx++) {
            if (rawY[idx] <= INVALID_Y + 1.0F) {
                rawAlpha[idx] = 0.0F;
            } else {
                rawAlpha[idx] = computeProfileAlpha(cellProfile[idx]);
            }
        }
    }

    private float computeProfileAlpha(GroundHazeProfile profile) {
        if (profile == null || profile.maxAlpha() <= 0.001F) {
            return 0.0F;
        }
        float nightDriver = smoothNight * profile.nightWeight();
        float rainDriver = wetness * profile.postRainWeight();
        float combined = Math.max(nightDriver, rainDriver);
        if (nightDriver > 0.3F && rainDriver > 0.3F) {
            combined = Math.min(1.18F, combined + 0.18F * Math.min(nightDriver, rainDriver));
        }
        float ratio = Mth.lerp(Mth.clamp(combined, 0.0F, 1.0F), profile.dryDayRatio(), 1.0F);
        if (combined > 1.0F) {
            ratio *= combined;
        }
        return profile.maxAlpha() * ratio;
    }

    private void rebuildSurfaceSmoothingAndEdges() {
        int n = gridSize * gridSize;
        // 1. Two-pass edge-stopping (bilateral) 3x3 smoothing:
        //    Keeps continuous 45-degree hills faithful while leveling out isolated 1-block bumps
        //    so small rubble/curbs sit submerged inside the fog instead of launching layered ramps.
        float[] tmpY = this.surfaceTmpY;
        bilateralSmoothSurfacePass(rawY, tmpY, 1.0F);
        bilateralSmoothSurfacePass(tmpY, smoothY, 1.0F);

        // 2. Smooth distance-field feathering at open cliff rims, deep holes, abrupt descents,
        //    and unloaded chunk borders — checked on BOTH rawY and smoothY with threshold 2.2F
        //    (strictly below MAX_QUAD_DELTA_Y = 2.6F) so NO clamped or skipped rim ever stays opaque!
        float[] openDist = this.surfaceOpenDist;
        for (int gz = 0; gz < gridSize; gz++) {
            for (int gx = 0; gx < gridSize; gx++) {
                int idx = gz * gridSize + gx;
                float cy = smoothY[idx];
                float rcy = rawY[idx];
                if (cy <= INVALID_Y + 1.0F || rcy <= INVALID_Y + 1.0F) {
                    openDist[idx] = 0.0F;
                    continue;
                }
                boolean isOpenRim = false;
                boolean touchesWall = false;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= gridSize) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= gridSize) continue;
                        int nIdx = nz * gridSize + nx;
                        float ny = smoothY[nIdx];
                        float rny = rawY[nIdx];
                        if (ny <= INVALID_Y + 1.0F || rny <= INVALID_Y + 1.0F
                                || (cy - ny) >= 2.2F || (rcy - rny) >= 2.4F) {
                            // Looking down over a cliff rim, deep hole, or abrupt descent
                            isOpenRim = true;
                        } else if ((rny - rcy) >= WALL_HEIGHT_THRESHOLD) {
                            touchesWall = true;
                        }
                    }
                }
                openDist[idx] = isOpenRim ? 0.0F : 4.0F;
                nearSurfaceWall[idx] = touchesWall;
            }
        }

        // 3 relaxation passes (~6-7 blocks of silky feathering before deep holes & cliff rims)
        for (int pass = 0; pass < 3; pass++) {
            for (int gz = 0; gz < gridSize; gz++) {
                for (int gx = 0; gx < gridSize; gx++) {
                    int idx = gz * gridSize + gx;
                    float best = openDist[idx];
                    if (best <= 0.0F) continue;
                    float cy = smoothY[idx];
                    for (int dz = -1; dz <= 1; dz++) {
                        int nz = gz + dz;
                        if (nz < 0 || nz >= gridSize) continue;
                        for (int dx = -1; dx <= 1; dx++) {
                            if (dx == 0 && dz == 0) continue;
                            int nx = gx + dx;
                            if (nx < 0 || nx >= gridSize) continue;
                            int nIdx = nz * gridSize + nx;
                            float ny = smoothY[nIdx];
                            if (ny <= INVALID_Y + 1.0F || Math.abs(ny - cy) >= 2.4F) continue;
                            float step = (dx != 0 && dz != 0) ? 1.414F : 1.0F;
                            float cand = openDist[nIdx] + step;
                            if (cand < best) best = cand;
                        }
                    }
                    openDist[idx] = best;
                }
            }
        }

        for (int i = 0; i < n; i++) {
            float t = Mth.clamp(openDist[i] / 3.4F, 0.0F, 1.0F);
            openEdgeFade[i] = t * t * (3.0F - 2.0F * t);
        }

        // 3. Smooth biome colors & alpha across biome borders
        smoothBiomeColorsAndAlpha();
    }

    private void bilateralSmoothSurfacePass(float[] srcY, float[] dstY, float centerWeight) {
        for (int gz = 0; gz < gridSize; gz++) {
            for (int gx = 0; gx < gridSize; gx++) {
                int idx = gz * gridSize + gx;
                float cy = srcY[idx];
                if (cy <= INVALID_Y + 1.0F) {
                    dstY[idx] = INVALID_Y;
                    continue;
                }

                float sumY = cy * centerWeight;
                float weight = centerWeight;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= gridSize) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= gridSize) continue;
                        float ny = srcY[nz * gridSize + nx];
                        if (ny <= INVALID_Y + 1.0F) continue;

                        boolean isDiag = (dx != 0 && dz != 0);
                        float maxStep = isDiag ? 3.2F : 2.2F;
                        if (Math.abs(ny - cy) <= maxStep) {
                            float w = isDiag ? 0.75F : 1.0F;
                            sumY += ny * w;
                            weight += w;
                        }
                    }
                }
                dstY[idx] = sumY / weight;
            }
        }
    }

    private void smoothBiomeColorsAndAlpha() {
        boolean any = false;
        for (int gz = 0; gz < gridSize; gz++) {
            for (int gx = 0; gx < gridSize; gx++) {
                int idx = gz * gridSize + gx;
                if (rawY[idx] <= INVALID_Y + 1.0F) {
                    smoothAlpha[idx] = 0.0F;
                    continue;
                }

                float sumA = 0.0F;
                float sumR = 0.0F, sumG = 0.0F, sumB = 0.0F;
                float sumL1 = 0.0F, sumL2 = 0.0F;
                float totalW = 0.0F;
                float colorW = 0.0F;

                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= gridSize) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = gx + dx;
                        if (nx < 0 || nx >= gridSize) continue;
                        int nIdx = nz * gridSize + nx;
                        if (rawY[nIdx] <= INVALID_Y + 1.0F) continue;
                        float w = (dx == 0 && dz == 0) ? 2.0F : ((dx != 0 && dz != 0) ? 0.7F : 1.0F);
                        float a = rawAlpha[nIdx];
                        sumA += a * w;
                        totalW += w;
                        if (a > 0.001F) {
                            float cw = a * w;
                            sumR += rawR[nIdx] * cw;
                            sumG += rawG[nIdx] * cw;
                            sumB += rawB[nIdx] * cw;
                            sumL1 += rawLayer1[nIdx] * cw;
                            sumL2 += rawLayer2[nIdx] * cw;
                            colorW += cw;
                        }
                    }
                }

                float avgA = totalW > 0.0F ? (sumA / totalW) : 0.0F;
                smoothAlpha[idx] = avgA;
                if (colorW > 0.0001F) {
                    smoothR[idx] = sumR / colorW;
                    smoothG[idx] = sumG / colorW;
                    smoothB[idx] = sumB / colorW;
                    smoothLayer1[idx] = sumL1 / colorW;
                    smoothLayer2[idx] = sumL2 / colorW;
                } else {
                    smoothR[idx] = rawR[idx];
                    smoothG[idx] = rawG[idx];
                    smoothB[idx] = rawB[idx];
                    smoothLayer1[idx] = rawLayer1[idx];
                    smoothLayer2[idx] = rawLayer2[idx];
                }
                if (avgA > 0.004F) {
                    any = true;
                }
            }
        }
        this.hasAnyActiveSurfaceHaze = any;
    }

    private boolean refreshSurfaceSliceAndPendingChunks(ClientLevel level) {
        if (gridSize <= 0) {
            return false;
        }
        int slice = lightSliceCursor;
        lightSliceCursor = (lightSliceCursor + 1) % LIGHT_REFRESH_SLICES;
        boolean newlyLoaded = false;

        for (int gz = slice; gz < gridSize; gz += LIGHT_REFRESH_SLICES) {
            int wz = (originCellZ + gz) * CELL_STEP;
            for (int gx = 0; gx < gridSize; gx++) {
                int idx = gz * gridSize + gx;
                int wx = (originCellX + gx) * CELL_STEP;
                if (rawY[idx] <= INVALID_Y + 1.0F) {
                    if (level.getChunkSource().hasChunk(wx >> 4, wz >> 4)) {
                        sampleSurfaceCell(level, gx, gz);
                        if (rawY[idx] > INVALID_Y + 1.0F) {
                            newlyLoaded = true;
                        }
                    }
                    continue;
                }
                if (smoothAlpha[idx] <= 0.004F) {
                    continue;
                }
                if (level.getChunkSource().hasChunk(wx >> 4, wz >> 4)) {
                    scratchPos.set(wx, Mth.floor(rawY[idx]) + 1, wz);
                    packedLight[idx] = sampleSurfacePackedLight(level, scratchPos);
                }
            }
        }
        return newlyLoaded;
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Far-Horizon 512-Block LOD Surface Grid (Vanilla + Distant Horizons Terrain Repo)
    // ─────────────────────────────────────────────────────────────────────────────

    private void tickFarSurfaceGrid(ClientLevel level, double camX, double camZ) {
        int centerCellX = Math.floorDiv(Mth.floor(camX), FAR_CELL_STEP);
        int centerCellZ = Math.floorDiv(Mth.floor(camZ), FAR_CELL_STEP);
        int targetOriginX = centerCellX - FAR_HALF_CELLS;
        int targetOriginZ = centerCellZ - FAR_HALF_CELLS;

        boolean changed = false;
        if (farOriginCellX == Integer.MIN_VALUE
                || Math.abs(targetOriginX - farOriginCellX) >= FAR_GRID_SIZE / 2
                || Math.abs(targetOriginZ - farOriginCellZ) >= FAR_GRID_SIZE / 2) {
            farOriginCellX = targetOriginX;
            farOriginCellZ = targetOriginZ;
            Arrays.fill(farRawY, INVALID_Y);
            Arrays.fill(farSmoothY, INVALID_Y);
            Arrays.fill(farSmoothAlpha, 0.0F);
            Arrays.fill(farCellProfile, GroundHazeProfile.NONE);
            farFillCursor = 0;
            farDhScanCursor = 0;
            farDhCooldownTicks = 0;
            changed = true;
        } else if (targetOriginX != farOriginCellX || targetOriginZ != farOriginCellZ) {
            shiftFarSurfaceGrid(level, targetOriginX - farOriginCellX, targetOriginZ - farOriginCellZ);
            farOriginCellX = targetOriginX;
            farOriginCellZ = targetOriginZ;
            farDhScanCursor = 0;
            farDhCooldownTicks = 0;
            changed = true;
        }

        // 1. Poll completed async Distant Horizons LOD batch from background thread (instant, zero-blocking!)
        DistantHorizonsFogCompat.DhAsyncBatch done = DistantHorizonsFogCompat.pollCompletedBatch();
        if (done != null && done.originCellX == farOriginCellX && done.originCellZ == farOriginCellZ) {
            int count = done.count;
            for (int i = 0; i < count; i++) {
                if (!done.resValid[i]) continue;
                int idx = done.reqGridIdx[i];
                if (idx < 0 || idx >= FAR_CELLS || farRawY[idx] > INVALID_Y + 1.0F) continue;
                farRawY[idx] = done.resGroundY[i];
                GroundHazeProfile profile = done.resProfile[i];
                farCellProfile[idx] = profile;
                farRawR[idx] = profile.r();
                farRawG[idx] = profile.g();
                farRawB[idx] = profile.b();
                farRawLayer2[idx] = profile.layer2Height();
                farRawAlpha[idx] = computeProfileAlpha(profile);
                farPackedLight[idx] = done.resPackedLight[i];
                changed = true;
            }
        }

        // 2. Fast main-thread fill for LOADED vanilla chunks only (pure RAM, <0.05ms/tick!)
        if (farFillCursor < FAR_GRID_SIZE) {
            int endRow = Math.min(FAR_GRID_SIZE, farFillCursor + 16);
            for (int gz = farFillCursor; gz < endRow; gz++) {
                for (int gx = 0; gx < FAR_GRID_SIZE; gx++) {
                    sampleFarSurfaceCellVanillaOnly(level, gx, gz);
                }
            }
            farFillCursor = endRow;
            changed = true;
        } else if (DistantHorizonsFogCompat.isAvailable() && DistantHorizonsFogCompat.isWorkerIdle()) {
            // 3. Dispatch unloaded cells to low-priority DH background worker (NEVER touches SQLite on main thread!)
            if (farDhCooldownTicks > 0) {
                farDhCooldownTicks--;
            } else {
                int batchCount = 0;
                int scanned = 0;
                int maxScan = 2048;
                while (batchCount < DistantHorizonsFogCompat.MAX_ASYNC_BATCH && scanned < maxScan) {
                    int idx = farDhScanCursor;
                    farDhScanCursor++;
                    scanned++;
                    if (farDhScanCursor >= FAR_CELLS) {
                        farDhScanCursor = 0;
                        // Full sweep complete: rest 60 ticks (3 seconds) before retrying still-ungenerated DH regions
                        farDhCooldownTicks = 60;
                        break;
                    }
                    if (farRawY[idx] > INVALID_Y + 1.0F) {
                        continue;
                    }
                    int gz = idx / FAR_GRID_SIZE;
                    int gx = idx - gz * FAR_GRID_SIZE;
                    int wx = (farOriginCellX + gx) * FAR_CELL_STEP + (FAR_CELL_STEP >> 1);
                    int wz = (farOriginCellZ + gz) * FAR_CELL_STEP + (FAR_CELL_STEP >> 1);
                    if (level.getChunkSource().hasChunk(wx >> 4, wz >> 4)) {
                        sampleFarSurfaceCellVanillaOnly(level, gx, gz);
                        if (farRawY[idx] > INVALID_Y + 1.0F) {
                            changed = true;
                        }
                        continue;
                    }
                    dhAsyncBatch.reqWx[batchCount] = wx;
                    dhAsyncBatch.reqWz[batchCount] = wz;
                    dhAsyncBatch.reqGridIdx[batchCount] = idx;
                    batchCount++;
                }
                if (batchCount > 0) {
                    dhAsyncBatch.count = batchCount;
                    dhAsyncBatch.anchorCamY = anchorCamY;
                    dhAsyncBatch.originCellX = farOriginCellX;
                    dhAsyncBatch.originCellZ = farOriginCellZ;
                    DistantHorizonsFogCompat.submitAsyncBatch(dhAsyncBatch);
                }
            }
        }

        boolean farAtmoChanged = Math.abs(smoothNight - lastFarAlphaNight) > 0.004F
                || Math.abs(wetness - lastFarAlphaWet) > 0.004F;
        if (changed || (farAtmoChanged && (tickCounter % 20) == 0)) {
            rebuildFarSurfaceSmoothing();
            lastFarAlphaNight = smoothNight;
            lastFarAlphaWet = wetness;
            farSurfaceMeshVersion++;
        }
    }

    private void shiftFarSurfaceGrid(ClientLevel level, int dx, int dz) {
        int xStart = dx > 0 ? 0 : FAR_GRID_SIZE - 1;
        int xEnd = dx > 0 ? FAR_GRID_SIZE : -1;
        int xStep = dx > 0 ? 1 : -1;

        int zStart = dz > 0 ? 0 : FAR_GRID_SIZE - 1;
        int zEnd = dz > 0 ? FAR_GRID_SIZE : -1;
        int zStep = dz > 0 ? 1 : -1;

        for (int gz = zStart; gz != zEnd; gz += zStep) {
            int srcZ = gz + dz;
            for (int gx = xStart; gx != xEnd; gx += xStep) {
                int srcX = gx + dx;
                int dstIdx = gz * FAR_GRID_SIZE + gx;
                if (srcX >= 0 && srcX < FAR_GRID_SIZE && srcZ >= 0 && srcZ < FAR_GRID_SIZE) {
                    int srcIdx = srcZ * FAR_GRID_SIZE + srcX;
                    farRawY[dstIdx] = farRawY[srcIdx];
                    farCellProfile[dstIdx] = farCellProfile[srcIdx];
                    farRawR[dstIdx] = farRawR[srcIdx];
                    farRawG[dstIdx] = farRawG[srcIdx];
                    farRawB[dstIdx] = farRawB[srcIdx];
                    farRawAlpha[dstIdx] = farRawAlpha[srcIdx];
                    farRawLayer2[dstIdx] = farRawLayer2[srcIdx];
                    farPackedLight[dstIdx] = farPackedLight[srcIdx];
                }
            }
        }

        farOriginCellX += dx;
        farOriginCellZ += dz;

        for (int gz = 0; gz < FAR_GRID_SIZE; gz++) {
            boolean newRow = (dz > 0 && gz >= FAR_GRID_SIZE - dz) || (dz < 0 && gz < -dz);
            for (int gx = 0; gx < FAR_GRID_SIZE; gx++) {
                boolean newCol = (dx > 0 && gx >= FAR_GRID_SIZE - dx) || (dx < 0 && gx < -dx);
                if (newRow || newCol) {
                    sampleFarSurfaceCellVanillaOnly(level, gx, gz);
                }
            }
        }

        farOriginCellX -= dx;
        farOriginCellZ -= dz;
    }

    private void sampleFarSurfaceCellVanillaOnly(ClientLevel level, int gx, int gz) {
        int idx = gz * FAR_GRID_SIZE + gx;
        int wx = (farOriginCellX + gx) * FAR_CELL_STEP + (FAR_CELL_STEP >> 1);
        int wz = (farOriginCellZ + gz) * FAR_CELL_STEP + (FAR_CELL_STEP >> 1);

        if (level.getChunkSource().hasChunk(wx >> 4, wz >> 4)) {
            float groundY = sampleCanopySafeSurfaceY(level, wx, wz);
            farRawY[idx] = groundY;
            if (groundY <= INVALID_Y + 1.0F) {
                farCellProfile[idx] = GroundHazeProfile.NONE;
                farRawAlpha[idx] = 0.0F;
                return;
            }
            int sampleY = Mth.floor(groundY);
            scratchPos.set(wx, sampleY, wz);
            Holder<Biome> biome = level.getBiome(scratchPos);
            GroundHazeProfile profile = GroundHazeRegistry.getProfile(biome);
            farCellProfile[idx] = profile;
            farRawR[idx] = profile.r();
            farRawG[idx] = profile.g();
            farRawB[idx] = profile.b();
            farRawLayer2[idx] = profile.layer2Height();
            farRawAlpha[idx] = computeProfileAlpha(profile);
            scratchPos.set(wx, sampleY + 1, wz);
            farPackedLight[idx] = sampleSurfacePackedLight(level, scratchPos);
            return;
        }

        // Unloaded chunk: leave INVALID_Y so the async DH background worker fills it off-thread!
        farRawY[idx] = INVALID_Y;
        farCellProfile[idx] = GroundHazeProfile.NONE;
        farRawAlpha[idx] = 0.0F;
        farPackedLight[idx] = LightTexture.FULL_BRIGHT;
    }

    private void rebuildFarSurfaceSmoothing() {
        // Pass 1: Reject isolated elevated spikes (trees, spires, narrow pillars/towers) so the 8-block
        // far heightfield stays glued to true terrain and never creates ghostly triangular curtains!
        float[] despikedY = this.farDespikedY;
        for (int gz = 0; gz < FAR_GRID_SIZE; gz++) {
            int row = gz * FAR_GRID_SIZE;
            for (int gx = 0; gx < FAR_GRID_SIZE; gx++) {
                int idx = row + gx;
                float cy = farRawY[idx];
                if (cy <= INVALID_Y + 1.0F) {
                    despikedY[idx] = INVALID_Y;
                    continue;
                }
                int lowerCnt = 0;
                float lowerSum = 0.0F;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= FAR_GRID_SIZE) continue;
                    int nRow = nz * FAR_GRID_SIZE;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= FAR_GRID_SIZE) continue;
                        float ny = farRawY[nRow + nx];
                        if (ny > INVALID_Y + 1.0F && (cy - ny) >= 4.0F) {
                            lowerCnt++;
                            lowerSum += ny;
                        }
                    }
                }
                despikedY[idx] = (lowerCnt >= 4) ? (lowerSum / lowerCnt) : cy;
            }
        }

        // Pass 2: Smooth terrain heights, biome colors/alpha, and suppress sheer vertical cliff faces
        // (max cardinal deltaY >= 9 blocks across 8 blocks) so bilinear height interpolation never forms curtains
        boolean any = false;
        for (int gz = 0; gz < FAR_GRID_SIZE; gz++) {
            int row = gz * FAR_GRID_SIZE;
            for (int gx = 0; gx < FAR_GRID_SIZE; gx++) {
                int idx = row + gx;
                float cy = despikedY[idx];
                if (cy <= INVALID_Y + 1.0F) {
                    farSmoothY[idx] = INVALID_Y;
                    farSmoothAlpha[idx] = 0.0F;
                    continue;
                }
                farRawAlpha[idx] = computeProfileAlpha(farCellProfile[idx]);

                float sumY = cy * 2.0F;
                float wY = 2.0F;
                float maxCardinalDelta = 0.0F;
                float sumA = 0.0F, totalW = 0.0F;
                float sumR = 0.0F, sumG = 0.0F, sumB = 0.0F, sumL2 = 0.0F, colorW = 0.0F;

                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= FAR_GRID_SIZE) continue;
                    int nRow = nz * FAR_GRID_SIZE;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = gx + dx;
                        if (nx < 0 || nx >= FAR_GRID_SIZE) continue;
                        int nIdx = nRow + nx;
                        float ny = despikedY[nIdx];
                        if (ny <= INVALID_Y + 1.0F) continue;

                        float deltaY = Math.abs(ny - cy);
                        if ((dx == 0) != (dz == 0) && deltaY > maxCardinalDelta) {
                            maxCardinalDelta = deltaY;
                        }
                        if ((dx != 0 || dz != 0) && deltaY <= 5.0F) {
                            float hw = (dx != 0 && dz != 0) ? 0.65F : 1.0F;
                            sumY += ny * hw;
                            wY += hw;
                        }

                        float w = (dx == 0 && dz == 0) ? 2.0F : ((dx != 0 && dz != 0) ? 0.65F : 1.0F);
                        float a = farRawAlpha[nIdx];
                        sumA += a * w;
                        totalW += w;
                        if (a > 0.001F) {
                            float cw = a * w;
                            sumR += farRawR[nIdx] * cw;
                            sumG += farRawG[nIdx] * cw;
                            sumB += farRawB[nIdx] * cw;
                            sumL2 += farRawLayer2[nIdx] * cw;
                            colorW += cw;
                        }
                    }
                }

                farSmoothY[idx] = sumY / wY;
                float cliffT = 1.0F - Mth.clamp((maxCardinalDelta - 4.5F) / 5.0F, 0.0F, 1.0F);
                float cliffFade = cliffT * cliffT * (3.0F - 2.0F * cliffT);
                float avgA = (totalW > 0.0F ? (sumA / totalW) : 0.0F) * cliffFade;
                farSmoothAlpha[idx] = avgA;
                if (colorW > 0.0001F) {
                    farSmoothR[idx] = sumR / colorW;
                    farSmoothG[idx] = sumG / colorW;
                    farSmoothB[idx] = sumB / colorW;
                    farSmoothLayer2[idx] = sumL2 / colorW;
                } else {
                    farSmoothR[idx] = farRawR[idx];
                    farSmoothG[idx] = farRawG[idx];
                    farSmoothB[idx] = farRawB[idx];
                    farSmoothLayer2[idx] = farRawLayer2[idx];
                }
                if (avgA > 0.004F) {
                    any = true;
                }
            }
        }
        this.hasAnyActiveFarSurfaceHaze = any;
    }

    /**
     * Finds the true floor height at (wx, wz) using client-synced {@link Heightmap.Types#MOTION_BLOCKING},
     * while ignoring blocks / floating islands / overhangs high above the player's elevation band.
     * Skips tree canopies (leaves &amp; floating branches), fences, lanterns, and narrow props,
     * while resting at the exact top of full blocks, farmland, dirt paths, mud, soul sand, slabs, stairs, and fluids.
     */
    private float sampleCanopySafeSurfaceY(ClientLevel level, int wx, int wz) {
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        // IMPORTANT: MOTION_BLOCKING is synced to ClientLevel (MOTION_BLOCKING_NO_LEAVES is server-only!)
        int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz);
        if (height <= minY) {
            return INVALID_Y;
        }
        int topY = Math.min(maxY, height - 1);

        // If there are blocks/floating islands/overhangs well above the camera, probe the open air band
        // around the camera first so high overhead structures (even 80+ blocks up) never cut out ground fog!
        if (anchorCamY != Integer.MIN_VALUE && topY > anchorCamY + 14) {
            int bandTop = Math.min(topY, anchorCamY + 16);
            int bandBottom = Math.max(minY, anchorCamY - 28);
            int airStart = Integer.MIN_VALUE;

            // Find open passable air (or tree trunk/canopy) inside the camera's vertical band
            for (int cy = bandTop; cy >= Math.max(minY, anchorCamY - 6); cy--) {
                scratchPos.set(wx, cy, wz);
                BlockState st = level.getBlockState(scratchPos);
                if (st.getFluidState().isEmpty()
                        && (getSolidFloorTopOffset(level, scratchPos, st) < 0.0F || isSurfaceTreeOrCanopyBlock(st))) {
                    airStart = cy;
                    break;
                }
            }

            if (airStart != Integer.MIN_VALUE) {
                for (int cy = airStart; cy >= bandBottom; cy--) {
                    scratchPos.set(wx, cy, wz);
                    BlockState state = level.getBlockState(scratchPos);
                    if (!state.getFluidState().isEmpty()) {
                        return cy + 0.88F;
                    }
                    float topOffset = getSolidFloorTopOffset(level, scratchPos, state);
                    if (topOffset < 0.0F) {
                        continue;
                    }
                    if (isSurfaceTreeOrCanopyBlock(state)) {
                        continue;
                    }
                    return cy + topOffset;
                }
                // Open air at camera band with no floor within 28 blocks down -> deep pit/void (open edge)
                return INVALID_Y;
            }
            // If the entire camera band is solid rock, this column is a real mountain/cliff wall -> fall through to topY
        }

        int minScan = Math.max(minY, topY - 72);
        for (int cy = topY; cy >= minScan; cy--) {
            scratchPos.set(wx, cy, wz);
            BlockState state = level.getBlockState(scratchPos);
            if (!state.getFluidState().isEmpty()) {
                return cy + 0.88F;
            }
            float topOffset = getSolidFloorTopOffset(level, scratchPos, state);
            if (topOffset < 0.0F) {
                continue;
            }
            // Skip tree trunks, branches, and giant mushroom blocks so natural biome mist stays on true ground
            if (isSurfaceTreeOrCanopyBlock(state)) {
                continue;
            }
            return cy + topOffset;
        }
        return INVALID_Y;
    }

    private static boolean isSurfaceTreeOrCanopyBlock(BlockState state) {
        return state.is(BlockTags.LOGS)
                || state.is(BlockTags.WART_BLOCKS)
                || state.is(Blocks.MUSHROOM_STEM)
                || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || state.is(Blocks.RED_MUSHROOM_BLOCK)
                || state.is(Blocks.SHROOMLIGHT);
    }

    private boolean isFloatingCanopyLog(ClientLevel level, int wx, int cy, int wz) {
        for (int step = 1; step <= 3; step++) {
            scratchPos.set(wx, cy - step, wz);
            BlockState below = level.getBlockState(scratchPos);
            if (below.isAir() || below.is(BlockTags.LEAVES)) {
                return true;
            }
            if (!below.is(BlockTags.LOGS)) {
                return false;
            }
        }
        return false;
    }

    /**
     * Scans around an indoor/dungeon seed Y to find the local room floor (works under low 2-block
     * archways, beams, overhangs, roofs &amp; caves), resting at the exact top of full blocks,
     * farmland, dirt paths, mud, soul sand, slabs, and stairs while ignoring narrow props.
     * <p>
     * Checks floor-level air ({@code seedY}) FIRST before stepping upward, so overhanging beams or
     * ceilings at {@code seedY + 1} or {@code seedY + 2} are NEVER misclassified as solid walls!
     */
    private float sampleLocalFloorY(ClientLevel level, int wx, int seedY, int wz) {
        int minY = Math.max(level.getMinBuildHeight(), seedY - 6);
        int maxY = level.getMaxBuildHeight() - 1;

        int feetY = Mth.clamp(seedY, minY, maxY);
        scratchPos.set(wx, feetY, wz);
        BlockState feetState = level.getBlockState(scratchPos);

        // Case 1: Floor-level air (or fluid) at seedY -> scan straight down (ignores any ceiling/overhang above!)
        if (!feetState.getFluidState().isEmpty()) {
            return feetY + 0.88F;
        }
        float feetTop = getSolidFloorTopOffset(level, scratchPos, feetState);
        if (feetTop < 0.0F) {
            for (int cy = feetY - 1; cy >= minY; cy--) {
                scratchPos.set(wx, cy, wz);
                BlockState state = level.getBlockState(scratchPos);
                if (!state.getFluidState().isEmpty()) {
                    return cy + 0.88F;
                }
                float topOffset = getSolidFloorTopOffset(level, scratchPos, state);
                if (topOffset >= 0.0F) {
                    return cy + topOffset;
                }
            }
            // Open air at floor level with >6-block drop below -> deep hole (NEVER a solid wall!)
            return DEEP_DROP_Y;
        }

        // Case 2: Solid block at seedY (e.g. a 1-block step/stair/curb) -> only walkable if seedY + 1 is passable!
        int headY = feetY + 1;
        if (headY <= maxY) {
            scratchPos.set(wx, headY, wz);
            BlockState headState = level.getBlockState(scratchPos);
            if (!headState.getFluidState().isEmpty()) {
                return headY + 0.88F;
            }
            if (getSolidFloorTopOffset(level, scratchPos, headState) < 0.0F) {
                return feetY + feetTop;
            }
        }

        // Both seedY and seedY + 1 are physically solid -> true wall (guaranteed to depth-clip all fog slices!)
        return INVALID_Y;
    }

    /**
     * Returns the exact top surface offset (0.35..1.0) for real floor/wall blocks — including
     * full blocks, Farmland (0.9375), Dirt Paths (0.9375), Soul Sand/Mud (0.875), Slabs (0.5/1.0),
     * and Stairs — or {@code -1.0F} for pass-through props (fences, walls, lanterns, chains, doors,
     * leaves, grass, flowers, thin snow).
     */
    private static float getSolidFloorTopOffset(ClientLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE)
                || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CLIMBABLE) || state.is(BlockTags.FENCES)
                || state.is(BlockTags.WALLS) || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.BANNERS) || state.is(BlockTags.SIGNS)) {
            return -1.0F;
        }
        if (state.is(Blocks.SNOW) && state.hasProperty(SnowLayerBlock.LAYERS)
                && state.getValue(SnowLayerBlock.LAYERS) <= 4) {
            return -1.0F;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return -1.0F;
        }
        double widthX = shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X);
        double widthZ = shape.max(Direction.Axis.Z) - shape.min(Direction.Axis.Z);
        double maxY = shape.max(Direction.Axis.Y);
        if (widthX >= 0.75D && widthZ >= 0.75D && maxY >= 0.35D) {
            return (float) maxY;
        }
        return -1.0F;
    }

    private static int sampleSurfacePackedLight(ClientLevel level, BlockPos pos) {
        int block = level.getBrightness(LightLayer.BLOCK, pos);
        int sky = level.getBrightness(LightLayer.SKY, pos);
        // Give outdoor moonlit nocturnal mist a soft ambient visibility floor so it doesn't vanish
        // in pitch-black fixed-night dimensions while keeping unlit indoor/shaded areas faithful
        if (sky >= 12 && block < 5) {
            block = 5;
        }
        return LightTexture.pack(block, sky);
    }

    private static int sampleLocalPackedLight(ClientLevel level, BlockPos pos) {
        int block = level.getBrightness(LightLayer.BLOCK, pos);
        int sky = level.getBrightness(LightLayer.SKY, pos);
        return LightTexture.pack(block, sky);
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Local FogSourceBlock discovery & wall-bounded dungeon floor patch builder
    // ─────────────────────────────────────────────────────────────────────────────

    private void updateLocalFogPatches(ClientLevel level, double camX, double camY, double camZ, int scanRadius) {
        int prevLocalCount = activeLocalPatches.size();
        long prevLocalChecksum = 0L;
        for (int i = 0; i < prevLocalCount; i++) {
            prevLocalChecksum = prevLocalChecksum * 31L + activeLocalPatches.get(i).sourcePos.asLong();
        }
        activeLocalPatches.clear();

        int prevVolCount = activeVolumePatches.size();
        long prevVolChecksum = 0L;
        for (int i = 0; i < prevVolCount; i++) {
            prevVolChecksum = prevVolChecksum * 31L + activeVolumePatches.get(i).sourcePos.asLong();
        }
        activeVolumePatches.clear();

        int minCx = (Mth.floor(camX) - scanRadius) >> 4;
        int maxCx = (Mth.floor(camX) + scanRadius) >> 4;
        int minCz = (Mth.floor(camZ) - scanRadius) >> 4;
        int maxCz = (Mth.floor(camZ) + scanRadius) >> 4;
        double maxDistSq = (double) scanRadius * scanRadius;

        scratchSeenLocalKeys.clear();
        scratchSeenVolumeKeys.clear();

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof FogSourceBlockEntity)) {
                        continue;
                    }
                    BlockPos pos = be.getBlockPos();
                    double dx = pos.getX() + 0.5 - camX;
                    double dy = pos.getY() + 0.5 - camY;
                    double dz = pos.getZ() + 0.5 - camZ;
                    if (dx * dx + dz * dz > maxDistSq || Math.abs(dy) > 220.0) {
                        continue;
                    }

                    BlockState state = be.getBlockState();
                    if (!(state.getBlock() instanceof FogSourceBlock)) {
                        continue;
                    }

                    int density = state.getValue(FogSourceBlock.DENSITY);
                    FogSourceBlock.FogColor color = state.getValue(FogSourceBlock.COLOR);
                    if (state.getBlock() instanceof VolumeFogSourceBlock) {
                        scratchSeenVolumeKeys.add(pos.asLong());
                        registerActiveVolumeEmitter(level, pos, density, color);
                    } else {
                        boolean isDense = state.getBlock() instanceof DenseFogSourceBlock;
                        scratchSeenLocalKeys.add(pos.asLong());
                        registerActiveLocalEmitter(level, pos, density, color, isDense);
                    }
                }

                // Also include chunk-attached structure FogAnchors (converted from FogSourceBlocks on worldgen)
                List<FogAnchor.ClientView> chunkAnchors = ClientFogAnchorCache.getChunkAnchors(cx, cz);
                for (int i = 0; i < chunkAnchors.size(); i++) {
                    FogAnchor.ClientView anchor = chunkAnchors.get(i);
                    BlockPos pos = anchor.origin();
                    double dx = pos.getX() + 0.5 - camX;
                    double dy = pos.getY() + 0.5 - camY;
                    double dz = pos.getZ() + 0.5 - camZ;
                    if (dx * dx + dz * dz > maxDistSq || Math.abs(dy) > 220.0) {
                        continue;
                    }
                    if (anchor.isVolume()) {
                        if (scratchSeenVolumeKeys.add(pos.asLong())) {
                            registerActiveVolumeEmitter(level, pos, anchor.density(), anchor.color());
                        }
                    } else {
                        if (scratchSeenLocalKeys.add(pos.asLong())) {
                            registerActiveLocalEmitter(level, pos, anchor.density(), anchor.color(), anchor.isDense());
                        }
                    }
                }
            }
        }

        // Distant Horizons / far-voxel persistence: retain already-built patches whose vanilla chunk unloaded
        // (chunk == null) so Normal, Dense & 3D Volume fog all keep rendering seamlessly over Distant Horizons
        // LOD terrain out to 480 blocks, while broken blocks inside loaded chunks still disappear immediately!
        int prevFarLocalCount = activeFarLocalPatches.size();
        long prevFarLocalChecksum = 0L;
        for (int i = 0; i < prevFarLocalCount; i++) {
            prevFarLocalChecksum = prevFarLocalChecksum * 31L + activeFarLocalPatches.get(i).sourcePos.asLong();
        }
        activeFarLocalPatches.clear();

        int prevFarVolCount = activeFarVolumePatches.size();
        long prevFarVolChecksum = 0L;
        for (int i = 0; i < prevFarVolCount; i++) {
            prevFarVolChecksum = prevFarVolChecksum * 31L + activeFarVolumePatches.get(i).sourcePos.asLong();
        }
        activeFarVolumePatches.clear();

        double farMaxDistSq = (double) FAR_PATCH_MAX_RADIUS * FAR_PATCH_MAX_RADIUS;
        double farInnerMinSq = 135.0 * 135.0; // patches past 135 blocks also stamp into the 512-block Far LOD map

        for (int i = 0; i < activeLocalPatches.size(); i++) {
            LocalFogPatch patch = activeLocalPatches.get(i);
            BlockPos pos = patch.sourcePos;
            double dx = pos.getX() + 0.5 - camX;
            double dz = pos.getZ() + 0.5 - camZ;
            if (dx * dx + dz * dz >= farInnerMinSq) {
                activeFarLocalPatches.add(patch);
            }
        }
        for (int i = 0; i < activeVolumePatches.size(); i++) {
            VolumeFogPatch patch = activeVolumePatches.get(i);
            BlockPos pos = patch.sourcePos;
            double dx = pos.getX() + 0.5 - camX;
            double dz = pos.getZ() + 0.5 - camZ;
            if (dx * dx + dz * dz >= farInnerMinSq) {
                activeFarVolumePatches.add(patch);
            }
        }

        for (Map.Entry<Long, LocalFogPatch> entry : localPatches.entrySet()) {
            if (scratchSeenLocalKeys.contains(entry.getKey())) {
                continue;
            }
            LocalFogPatch patch = entry.getValue();
            BlockPos pos = patch.sourcePos;
            double dx = pos.getX() + 0.5 - camX;
            double dy = pos.getY() + 0.5 - camY;
            double dz = pos.getZ() + 0.5 - camZ;
            double dSq = dx * dx + dz * dz;
            if (dSq > farMaxDistSq || Math.abs(dy) > 260.0) {
                continue;
            }
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
                patch.lastSeenTick = tickCounter;
                if (dSq <= maxDistSq) {
                    activeLocalPatches.add(patch);
                }
                if (dSq >= farInnerMinSq) {
                    activeFarLocalPatches.add(patch);
                }
            }
        }
        for (Map.Entry<Long, VolumeFogPatch> entry : volumePatches.entrySet()) {
            if (scratchSeenVolumeKeys.contains(entry.getKey())) {
                continue;
            }
            VolumeFogPatch patch = entry.getValue();
            BlockPos pos = patch.sourcePos;
            double dx = pos.getX() + 0.5 - camX;
            double dy = pos.getY() + 0.5 - camY;
            double dz = pos.getZ() + 0.5 - camZ;
            double dSq = dx * dx + dz * dz;
            if (dSq > farMaxDistSq || Math.abs(dy) > 260.0) {
                continue;
            }
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
                patch.lastSeenTick = tickCounter;
                if (dSq <= maxDistSq) {
                    activeVolumePatches.add(patch);
                }
                if (dSq >= farInnerMinSq) {
                    activeFarVolumePatches.add(patch);
                }
            }
        }

        long newFarLocalChecksum = 0L;
        for (int i = 0; i < activeFarLocalPatches.size(); i++) {
            newFarLocalChecksum = newFarLocalChecksum * 31L + activeFarLocalPatches.get(i).sourcePos.asLong();
        }
        if (activeFarLocalPatches.size() != prevFarLocalCount || newFarLocalChecksum != prevFarLocalChecksum) {
            farLocalVersion++;
        }

        long newFarVolChecksum = 0L;
        for (int i = 0; i < activeFarVolumePatches.size(); i++) {
            newFarVolChecksum = newFarVolChecksum * 31L + activeFarVolumePatches.get(i).sourcePos.asLong();
        }
        if (activeFarVolumePatches.size() != prevFarVolCount || newFarVolChecksum != prevFarVolChecksum) {
            farVolumeVersion++;
        }

        long newLocalChecksum = 0L;
        for (int i = 0; i < activeLocalPatches.size(); i++) {
            newLocalChecksum = newLocalChecksum * 31L + activeLocalPatches.get(i).sourcePos.asLong();
        }
        if (activeLocalPatches.size() != prevLocalCount || newLocalChecksum != prevLocalChecksum) {
            localRenderDirty = true;
        }

        long newVolChecksum = 0L;
        for (int i = 0; i < activeVolumePatches.size(); i++) {
            newVolChecksum = newVolChecksum * 31L + activeVolumePatches.get(i).sourcePos.asLong();
        }
        if (activeVolumePatches.size() != prevVolCount || newVolChecksum != prevVolChecksum) {
            volumeRenderDirty = true;
        }

        if (localPatches.size() > activeLocalPatches.size() + activeFarLocalPatches.size() + 64) {
            Iterator<Map.Entry<Long, LocalFogPatch>> it = localPatches.entrySet().iterator();
            while (it.hasNext()) {
                if (tickCounter - it.next().getValue().lastSeenTick > 400) {
                    it.remove();
                }
            }
        }
        if (volumePatches.size() > activeVolumePatches.size() + activeFarVolumePatches.size() + 64) {
            Iterator<Map.Entry<Long, VolumeFogPatch>> it = volumePatches.entrySet().iterator();
            while (it.hasNext()) {
                if (tickCounter - it.next().getValue().lastSeenTick > 400) {
                    it.remove();
                }
            }
        }
    }

    private void registerActiveVolumeEmitter(ClientLevel level, BlockPos pos, int density, FogSourceBlock.FogColor color) {
        long key = pos.asLong();
        VolumeFogPatch patch = volumePatches.get(key);
        if (patch == null || patch.density != density || patch.color != color) {
            patch = buildVolumeFogPatch(level, pos, density, color);
            int stagger = Math.floorMod(pos.hashCode(), 40);
            patch.lightRefreshTick = tickCounter - stagger;
            patch.geoRefreshTick = tickCounter - stagger * 3;
            volumePatches.put(key, patch);
            volumeRenderDirty = true;
        }
        patch.lastSeenTick = tickCounter;
        activeVolumePatches.add(patch);
    }

    private static boolean isPatchRegionLoaded(ClientLevel level, int originX, int originZ, int gridSize, BlockPos centerPos) {
        var src = level.getChunkSource();
        int maxX = originX + gridSize - 1;
        int maxZ = originZ + gridSize - 1;
        return src.hasChunk(centerPos.getX() >> 4, centerPos.getZ() >> 4)
                && src.hasChunk(originX >> 4, originZ >> 4)
                && src.hasChunk(maxX >> 4, originZ >> 4)
                && src.hasChunk(originX >> 4, maxZ >> 4)
                && src.hasChunk(maxX >> 4, maxZ >> 4);
    }

    private void refreshOneStaleVolumePatch(ClientLevel level) {
        int count = activeVolumePatches.size();
        if (count == 0) return;

        int checked = Math.min(count, 4);
        for (int i = 0; i < checked; i++) {
            if (volumeRefreshCursor >= count) {
                volumeRefreshCursor = 0;
            }
            VolumeFogPatch patch = activeVolumePatches.get(volumeRefreshCursor++);
            if (!isPatchRegionLoaded(level, patch.originX, patch.originZ, patch.gridSize, patch.sourcePos)) {
                continue;
            }
            if ((tickCounter - patch.geoRefreshTick) >= 240) {
                VolumeFogPatch rebuilt = buildVolumeFogPatch(level, patch.sourcePos, patch.density, patch.color);
                rebuilt.lastSeenTick = tickCounter;
                rebuilt.lightRefreshTick = tickCounter;
                rebuilt.geoRefreshTick = tickCounter;
                volumePatches.put(patch.sourcePos.asLong(), rebuilt);
                activeVolumePatches.set(volumeRefreshCursor - 1, rebuilt);
                volumeRenderDirty = true;
                return;
            }
            if ((tickCounter - patch.lightRefreshTick) >= 80) {
                refreshVolumePatchLightsOnly(level, patch);
                patch.lightRefreshTick = tickCounter;
                volumeRenderDirty = true;
                return;
            }
        }
    }

    private void refreshVolumePatchLightsOnly(ClientLevel level, VolumeFogPatch patch) {
        int size = patch.gridSize;
        for (int gz = 0; gz < size; gz++) {
            int wz = patch.originZ + gz;
            int row = gz * size;
            for (int gx = 0; gx < size; gx++) {
                int idx = row + gx;
                if (patch.alphaMask[idx] <= 0.004F) continue;
                int wx = patch.originX + gx;
                int midY = Mth.floor((patch.bottomY[idx] + patch.topY[idx]) * 0.5F);
                scratchPos.set(wx, midY, wz);
                patch.packedLight[idx] = sampleLocalPackedLight(level, scratchPos);
            }
        }
    }

    /**
     * Merges all active 3D floating room-volume patches into {@link VolumeCompositeGrid} (289x289,
     * 144-block radius), allowing simultaneous rendering alongside ground-hugging fog in the same column.
     */
    private void rebuildDeduplicatedVolumeGrid(int centerX, int centerZ) {
        VolumeCompositeGrid vol = this.volumeCompositeGrid;
        vol.clear();
        volumeMeshVersion++;
        if (activeVolumePatches.isEmpty()) {
            return;
        }

        vol.ensureAllocated();
        if (volColorW == null) {
            volColorW = new float[COMP_CELLS];
        }

        int originX = centerX - COMP_RADIUS;
        int originZ = centerZ - COMP_RADIUS;
        vol.originX = originX;
        vol.originZ = originZ;

        Arrays.fill(vol.mask, 0.0F);
        Arrays.fill(vol.density, 0.0F);
        Arrays.fill(vol.solidWall, false);

        int dirtyMinX = COMP_SIZE, dirtyMaxX = -1;
        int dirtyMinZ = COMP_SIZE, dirtyMaxZ = -1;

        for (int p = 0; p < activeVolumePatches.size(); p++) {
            VolumeFogPatch patch = activeVolumePatches.get(p);
            int pSize = patch.gridSize;
            float pr = patch.color.r;
            float pg = patch.color.g;
            float pb = patch.color.b;

            for (int gz = 0; gz < pSize; gz++) {
                int wz = patch.originZ + gz;
                int cz = wz - originZ;
                if (cz < 0 || cz >= COMP_SIZE) continue;
                int pRow = gz * pSize;
                int cRow = cz * COMP_SIZE;

                for (int gx = 0; gx < pSize; gx++) {
                    int pIdx = pRow + gx;
                    int wx = patch.originX + gx;
                    int cx = wx - originX;
                    if (cx < 0 || cx >= COMP_SIZE) continue;
                    int cIdx = cRow + cx;

                    float m = patch.alphaMask[pIdx];
                    if (m <= 0.004F) {
                        if (patch.solidWall[pIdx] && vol.mask[cIdx] <= 0.0F) {
                            vol.solidWall[cIdx] = true;
                        }
                        continue;
                    }
                    float bY = patch.bottomY[pIdx];
                    float tY = patch.topY[pIdx];
                    if (tY <= bY + 0.1F) continue;

                    float existingM = vol.mask[cIdx];
                    if (existingM <= 0.0F) {
                        vol.bottomY[cIdx] = bY;
                        vol.topY[cIdx] = tY;
                        vol.density[cIdx] = patch.baseAlpha;
                        vol.mask[cIdx] = m;
                        vol.solidWall[cIdx] = false;
                        vol.r[cIdx] = pr * m;
                        vol.g[cIdx] = pg * m;
                        vol.b[cIdx] = pb * m;
                        volColorW[cIdx] = m;
                        vol.packedLight[cIdx] = patch.packedLight[pIdx];
                        if (cx < dirtyMinX) dirtyMinX = cx;
                        if (cx > dirtyMaxX) dirtyMaxX = cx;
                        if (cz < dirtyMinZ) dirtyMinZ = cz;
                        if (cz > dirtyMaxZ) dirtyMaxZ = cz;
                    } else {
                        if (bY < vol.bottomY[cIdx]) vol.bottomY[cIdx] = bY;
                        if (tY > vol.topY[cIdx]) vol.topY[cIdx] = tY;
                        if (m > existingM) {
                            vol.mask[cIdx] = m;
                            vol.density[cIdx] = Math.max(vol.density[cIdx], patch.baseAlpha);
                            vol.packedLight[cIdx] = patch.packedLight[pIdx];
                        }
                        vol.r[cIdx] += pr * m;
                        vol.g[cIdx] += pg * m;
                        vol.b[cIdx] += pb * m;
                        volColorW[cIdx] += m;
                    }
                }
            }
        }

        if (dirtyMaxX < dirtyMinX) {
            return;
        }

        float minB = Float.MAX_VALUE;
        float maxT = -Float.MAX_VALUE;
        for (int cz = dirtyMinZ; cz <= dirtyMaxZ; cz++) {
            int cRow = cz * COMP_SIZE;
            for (int cx = dirtyMinX; cx <= dirtyMaxX; cx++) {
                int cIdx = cRow + cx;
                if (vol.mask[cIdx] <= 0.004F) continue;
                float invW = volColorW[cIdx] > 0.0001F ? (1.0F / volColorW[cIdx]) : 1.0F;
                vol.r[cIdx] *= invW;
                vol.g[cIdx] *= invW;
                vol.b[cIdx] *= invW;
                if (vol.bottomY[cIdx] < minB) minB = vol.bottomY[cIdx];
                if (vol.topY[cIdx] > maxT) maxT = vol.topY[cIdx];
            }
        }

        vol.dirtyMinX = Math.max(0, dirtyMinX - 1);
        vol.dirtyMaxX = Math.min(COMP_SIZE - 1, dirtyMaxX + 1);
        vol.dirtyMinZ = Math.max(0, dirtyMinZ - 1);
        vol.dirtyMaxZ = Math.min(COMP_SIZE - 1, dirtyMaxZ + 1);
        vol.minBottomY = minB;
        vol.maxTopY = maxT;
        vol.hasData = true;
    }

    /**
     * Builds a 3D wall-bounded, floating room-filling fog patch centered vertically &amp; horizontally
     * on {@code sourcePos}. Works both inside enclosed rooms (filling cleanly floor-to-ceiling and
     * stopping at 1-block walls) and floating mid-air (soft 3D ellipsoid cloud with feathered top/bottom).
     */
    private VolumeFogPatch buildVolumeFogPatch(ClientLevel level, BlockPos sourcePos, int density, FogSourceBlock.FogColor color) {
        float radiusXZ = VolumeFogSourceBlock.getVolumeRadiusXZ(density);
        float halfH = VolumeFogSourceBlock.getVolumeHalfHeight(density);
        int half = Mth.ceil(radiusXZ) + 1;
        int size = half * 2 + 1;
        int ox = sourcePos.getX() - half;
        int oz = sourcePos.getZ() - half;

        VolumeFogPatch patch = new VolumeFogPatch(sourcePos, density, color, size, ox, oz);
        int n = size * size;
        boolean[] visited = new boolean[n];
        int[] airMinArr = new int[n];
        int[] airMaxArr = new int[n];
        float[] rawBottom = new float[n];
        float[] rawTop = new float[n];

        int minBuild = level.getMinBuildHeight();
        int maxBuild = level.getMaxBuildHeight() - 1;
        int srcY = Mth.clamp(sourcePos.getY(), minBuild, maxBuild);
        float centerY = srcY + 0.5F;

        int[] queueX = new int[n];
        int[] queueZ = new int[n];
        int qHead = 0, qTail = 0;

        float[] spanOut = new float[4]; // [0]=bottomY, [1]=topY, [2]=airMinInt, [3]=airMaxInt
        float seedAllowMin = centerY - halfH;
        float seedAllowMax = centerY + halfH;
        if (!probeVolumeColumnSpan(level, sourcePos.getX(), sourcePos.getZ(), srcY, srcY, seedAllowMin, seedAllowMax, srcY, minBuild, maxBuild, spanOut)) {
            // Even if emitter sits in a weird state, seed a small air span right at sourcePos
            spanOut[0] = seedAllowMin;
            spanOut[1] = seedAllowMax;
            spanOut[2] = Mth.floor(seedAllowMin);
            spanOut[3] = Mth.ceil(seedAllowMax);
        }

        int centerIdx = half * size + half;
        visited[centerIdx] = true;
        rawBottom[centerIdx] = spanOut[0];
        rawTop[centerIdx] = spanOut[1];
        airMinArr[centerIdx] = (int) spanOut[2];
        airMaxArr[centerIdx] = (int) spanOut[3];
        queueX[qTail] = half;
        queueZ[qTail] = half;
        qTail++;

        final int[] dirX = { 1, -1, 0, 0 };
        final int[] dirZ = { 0, 0, 1, -1 };

        while (qHead < qTail) {
            int cx = queueX[qHead];
            int cz = queueZ[qHead];
            qHead++;
            int cIdx = cz * size + cx;
            int prevMin = airMinArr[cIdx];
            int prevMax = airMaxArr[cIdx];

            for (int d = 0; d < 4; d++) {
                int nx = cx + dirX[d];
                int nz = cz + dirZ[d];
                if (nx < 0 || nx >= size || nz < 0 || nz >= size) continue;
                int nIdx = nz * size + nx;
                if (visited[nIdx]) continue;

                int wx = ox + nx;
                int wz = oz + nz;
                float dist = Mth.sqrt((wx - sourcePos.getX()) * (wx - sourcePos.getX())
                        + (wz - sourcePos.getZ()) * (wz - sourcePos.getZ()));
                if (dist > radiusXZ) continue;

                float normR = dist / radiusXZ;
                float localHalfH = halfH * Mth.sqrt(Math.max(0.08F, 1.0F - normR * normR * 0.85F));
                float allowMin = centerY - localHalfH;
                float allowMax = centerY + localHalfH;

                if (!probeVolumeColumnSpan(level, wx, wz, prevMin, prevMax, allowMin, allowMax, srcY, minBuild, maxBuild, spanOut)) {
                    // Completely blocked by a solid wall across the overlapping vertical band -> hug flush, never leak!
                    patch.solidWall[nIdx] = true;
                    continue;
                }

                visited[nIdx] = true;
                rawBottom[nIdx] = spanOut[0];
                rawTop[nIdx] = spanOut[1];
                airMinArr[nIdx] = (int) spanOut[2];
                airMaxArr[nIdx] = (int) spanOut[3];
                queueX[qTail] = nx;
                queueZ[qTail] = nz;
                qTail++;
            }
        }

        // Mark ALL solid wall columns adjacent (8-neighbors, including diagonals & stepped walls) to visited room cells
        for (int gz = 0; gz < size; gz++) {
            int wz = oz + gz;
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (visited[idx] || patch.solidWall[idx]) continue;
                int wx = ox + gx;
                for (int dz = -1; dz <= 1 && !patch.solidWall[idx]; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) continue;
                        int nIdx = nz * size + nx;
                        if (!visited[nIdx]) continue;
                        if (!probeVolumeColumnSpan(level, wx, wz, airMinArr[nIdx], airMaxArr[nIdx],
                                rawBottom[nIdx], rawTop[nIdx], srcY, minBuild, maxBuild, spanOut)) {
                            patch.solidWall[idx] = true;
                            break;
                        }
                    }
                }
            }
        }

        // Light 1-pass smoothing on bottomY/topY across visited neighbors for silky arches & stairs,
        // plus smooth radial fade and midpoint lighting
        for (int gz = 0; gz < size; gz++) {
            int wz = oz + gz;
            int row = gz * size;
            for (int gx = 0; gx < size; gx++) {
                int idx = row + gx;
                if (!visited[idx]) continue;

                float sumB = rawBottom[idx] * 2.0F;
                float sumT = rawTop[idx] * 2.0F;
                float w = 2.0F;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) continue;
                        int nIdx = nz * size + nx;
                        if (!visited[nIdx]) continue;
                        if (Math.abs(rawBottom[nIdx] - rawBottom[idx]) <= 3.0F
                                && Math.abs(rawTop[nIdx] - rawTop[idx]) <= 3.0F) {
                            sumB += rawBottom[nIdx];
                            sumT += rawTop[nIdx];
                            w += 1.0F;
                        }
                    }
                }
                patch.bottomY[idx] = sumB / w;
                patch.topY[idx] = sumT / w;

                int wx = ox + gx;
                float dist = Mth.sqrt((wx - sourcePos.getX()) * (wx - sourcePos.getX())
                        + (wz - sourcePos.getZ()) * (wz - sourcePos.getZ()));
                float radialT = Mth.clamp(1.0F - (dist / radiusXZ), 0.0F, 1.0F);
                patch.alphaMask[idx] = radialT * radialT * (3.0F - 2.0F * radialT);

                int midY = Mth.clamp(Mth.floor((airMinArr[idx] + airMaxArr[idx]) * 0.5F), minBuild, maxBuild);
                scratchPos.set(wx, midY, wz);
                patch.packedLight[idx] = sampleLocalPackedLight(level, scratchPos);
            }
        }

        return patch;
    }

    /**
     * Finds the vertical passable air span in column {@code (wx, wz)} connected to the neighbor's
     * {@code [prevMin, prevMax]} band within {@code [allowMin, allowMax]}.
     * Solid floors/ceilings extend 1.1 blocks into the solid surface so the shader's vertical
     * feather fills enclosed rooms flush, while open mid-air bounds feather softly into empty air.
     */
    private boolean probeVolumeColumnSpan(
            ClientLevel level,
            int wx,
            int wz,
            int prevMin,
            int prevMax,
            float allowMin,
            float allowMax,
            int preferY,
            int minBuild,
            int maxBuild,
            float[] out) {
        int lo = Math.max(minBuild, Math.max(prevMin, Mth.floor(allowMin)));
        int hi = Math.min(maxBuild, Math.min(prevMax, Mth.ceil(allowMax)));
        if (lo > hi) {
            return false;
        }

        // Find a passable seed Y inside the overlap band, starting closest to emitter's center Y
        int seedY = Integer.MIN_VALUE;
        int startY = Mth.clamp(preferY, lo, hi);
        int maxOffset = Math.max(startY - lo, hi - startY);
        for (int off = 0; off <= maxOffset; off++) {
            int up = startY + off;
            if (up <= hi && isVolumePassable(level, wx, up, wz)) {
                seedY = up;
                break;
            }
            if (off > 0) {
                int dn = startY - off;
                if (dn >= lo && isVolumePassable(level, wx, dn, wz)) {
                    seedY = dn;
                    break;
                }
            }
        }
        if (seedY == Integer.MIN_VALUE) {
            return false;
        }

        int minScan = Math.max(minBuild, Mth.floor(allowMin));
        int maxScan = Math.min(maxBuild, Mth.ceil(allowMax));

        // Scan downward to floor or open mid-air bottom
        float bottomY = allowMin;
        int airMin = minScan;
        for (int cy = seedY - 1; cy >= minScan; cy--) {
            scratchPos.set(wx, cy, wz);
            BlockState st = level.getBlockState(scratchPos);
            if (!st.getFluidState().isEmpty()) {
                bottomY = (cy + 0.88F) - 1.1F;
                airMin = cy + 1;
                break;
            }
            float topOff = getSolidFloorTopOffset(level, scratchPos, st);
            if (topOff >= 0.0F) {
                bottomY = (cy + topOff) - 1.1F;
                airMin = cy + 1;
                break;
            }
        }

        // Scan upward to ceiling or open mid-air top
        float topY = allowMax;
        int airMax = maxScan;
        for (int cy = seedY + 1; cy <= maxScan; cy++) {
            scratchPos.set(wx, cy, wz);
            BlockState st = level.getBlockState(scratchPos);
            if (!isVolumePassableState(level, scratchPos, st)) {
                topY = cy + 1.1F;
                airMax = cy - 1;
                break;
            }
        }

        out[0] = bottomY;
        out[1] = topY;
        out[2] = airMin;
        out[3] = airMax;
        return true;
    }

    private boolean isVolumePassable(ClientLevel level, int wx, int wy, int wz) {
        scratchPos.set(wx, wy, wz);
        return isVolumePassableState(level, scratchPos, level.getBlockState(scratchPos));
    }

    private static boolean isVolumePassableState(ClientLevel level, BlockPos pos, BlockState state) {
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        return getSolidFloorTopOffset(level, pos, state) < 0.0F;
    }

    private void registerActiveLocalEmitter(ClientLevel level, BlockPos pos, int density, FogSourceBlock.FogColor color, boolean isDense) {
        long key = pos.asLong();
        LocalFogPatch patch = localPatches.get(key);
        if (patch == null || patch.density != density || patch.color != color || patch.dense != isDense) {
            patch = buildLocalFogPatch(level, pos, density, color, isDense);
            // Stagger initial refresh timers by position hash so large dungeons never refresh in lockstep
            int stagger = Math.floorMod(pos.hashCode(), 40);
            patch.lightRefreshTick = tickCounter - stagger;
            patch.geoRefreshTick = tickCounter - stagger * 3;
            localPatches.put(key, patch);
            localRenderDirty = true;
        }
        patch.lastSeenTick = tickCounter;
        activeLocalPatches.add(patch);
    }

    /**
     * Refreshes at most ONE stale patch per tick: fast light-only refresh every 80 ticks,
     * and full BFS geometry rebuild every 240 ticks (catches newly broken/placed blocks with zero stutter).
     */
    private void refreshOneStaleLocalPatch(ClientLevel level) {
        int count = activeLocalPatches.size();
        if (count == 0) return;

        int checked = Math.min(count, 4);
        for (int i = 0; i < checked; i++) {
            if (localRefreshCursor >= count) {
                localRefreshCursor = 0;
            }
            LocalFogPatch patch = activeLocalPatches.get(localRefreshCursor++);
            if (!isPatchRegionLoaded(level, patch.originX, patch.originZ, patch.gridSize, patch.sourcePos)) {
                continue;
            }
            if ((tickCounter - patch.geoRefreshTick) >= 240) {
                LocalFogPatch rebuilt = buildLocalFogPatch(level, patch.sourcePos, patch.density, patch.color, patch.dense);
                rebuilt.lastSeenTick = tickCounter;
                rebuilt.lightRefreshTick = tickCounter;
                rebuilt.geoRefreshTick = tickCounter;
                localPatches.put(patch.sourcePos.asLong(), rebuilt);
                activeLocalPatches.set(localRefreshCursor - 1, rebuilt);
                localRenderDirty = true;
                return;
            }
            if ((tickCounter - patch.lightRefreshTick) >= 80) {
                refreshLocalPatchLightsOnly(level, patch);
                patch.lightRefreshTick = tickCounter;
                localRenderDirty = true;
                return;
            }
        }
    }

    private void refreshLocalPatchLightsOnly(ClientLevel level, LocalFogPatch patch) {
        int size = patch.gridSize;
        for (int gz = 0; gz < size; gz++) {
            int wz = patch.originZ + gz * LOCAL_CELL_STEP;
            int row = gz * size;
            for (int gx = 0; gx < size; gx++) {
                int idx = row + gx;
                float sy = patch.smoothY[idx];
                if (sy <= INVALID_Y + 1.0F) continue;
                int wx = patch.originX + gx * LOCAL_CELL_STEP;
                scratchPos.set(wx, Mth.floor(sy) + 1, wz);
                patch.packedLight[idx] = sampleLocalPackedLight(level, scratchPos);
            }
        }
    }

    /**
     * Merges all active local fog patches into ONE deduplicated {@link LocalCompositeGrid} around the camera.
     * Overlapping {@code FogSourceBlock}s fuse seamlessly into a single non-overlapping volumetric surface
     * (1x GPU overdraw even in massive 140-block dungeons), while multi-story floors (|dy| >= 3.0) are
     * tracked in {@code overflowPatches} so tall towers and bridges above a foggy floor still render cleanly.
     */
    private void rebuildDeduplicatedLocalBuffer(int centerX, int centerZ) {
        LocalCompositeGrid comp = this.localCompositeGrid;
        comp.clear();
        localMeshVersion++;
        if (activeLocalPatches.isEmpty()) {
            return;
        }

        if (compColorW == null) {
            compColorW = new float[COMP_CELLS];
            compDenseMaxTopY = new float[COMP_CELLS];
        }

        int originX = centerX - COMP_RADIUS;
        int originZ = centerZ - COMP_RADIUS;
        comp.originX = originX;
        comp.originZ = originZ;

        Arrays.fill(comp.smoothY, INVALID_Y);
        Arrays.fill(comp.maskAlpha, 0.0F);
        Arrays.fill(comp.edgeFade, 0.0F);
        Arrays.fill(comp.denseWeight, 0.0F);
        Arrays.fill(comp.solidWall, false);
        Arrays.fill(compDenseMaxTopY, -Float.MAX_VALUE);

        int dirtyMinX = COMP_SIZE, dirtyMaxX = -1;
        int dirtyMinZ = COMP_SIZE, dirtyMaxZ = -1;

        for (int p = 0; p < activeLocalPatches.size(); p++) {
            LocalFogPatch patch = activeLocalPatches.get(p);
            int pSize = patch.gridSize;
            float pr = patch.color.r;
            float pg = patch.color.g;
            float pb = patch.color.b;
            float pHeight = patch.dense
                    ? DenseFogSourceBlock.getDenseHeightForDensity(patch.density) // 8 .. 16 blocks deep sea of clouds
                    : (2.05F + 0.10F * patch.density);                            // 2.15 .. 2.55 blocks ground mist
            boolean patchHasOverflow = false;

            for (int gz = 0; gz < pSize; gz++) {
                int wz = patch.originZ + gz * LOCAL_CELL_STEP;
                int cz = wz - originZ;
                if (cz < 0 || cz >= COMP_SIZE) continue;
                int pRow = gz * pSize;
                int cRow = cz * COMP_SIZE;

                for (int gx = 0; gx < pSize; gx++) {
                    int pIdx = pRow + gx;
                    int wx = patch.originX + gx * LOCAL_CELL_STEP;
                    int cx = wx - originX;
                    if (cx < 0 || cx >= COMP_SIZE) continue;
                    int cIdx = cRow + cx;

                    float sy = patch.smoothY[pIdx];
                    if (sy <= INVALID_Y + 1.0F) {
                        if (patch.solidWall[pIdx] && comp.maskAlpha[cIdx] <= 0.0F) {
                            comp.solidWall[cIdx] = true;
                        }
                        continue;
                    }
                    float den = patch.alphaMask[pIdx];
                    float spatialMask = patch.openEdgeFade[pIdx];
                    if (den <= 0.004F || spatialMask <= 0.004F) continue;

                    float cellHeight = (patch.dense && patch.fluidHeight != null) ? patch.fluidHeight[pIdx] : pHeight;
                    float pDenseW = patch.dense ? Mth.clamp(spatialMask * 2.5F, 0.0F, 1.0F) : 0.0F;

                    float existingM = comp.maskAlpha[cIdx];
                    float w = den * spatialMask;
                    if (existingM <= 0.0F) {
                        comp.smoothY[cIdx] = sy;
                        comp.fogHeight[cIdx] = cellHeight;
                        comp.maskAlpha[cIdx] = den;
                        comp.edgeFade[cIdx] = spatialMask;
                        comp.denseWeight[cIdx] = pDenseW;
                        comp.solidWall[cIdx] = false;
                        if (patch.dense) {
                            compDenseMaxTopY[cIdx] = patch.baseSurfaceY;
                        }
                        comp.r[cIdx] = pr * w;
                        comp.g[cIdx] = pg * w;
                        comp.b[cIdx] = pb * w;
                        compColorW[cIdx] = w;
                        comp.packedLight[cIdx] = patch.packedLight[pIdx];
                        if (cx < dirtyMinX) dirtyMinX = cx;
                        if (cx > dirtyMaxX) dirtyMaxX = cx;
                        if (cz < dirtyMinZ) dirtyMinZ = cz;
                        if (cz > dirtyMaxZ) dirtyMaxZ = cz;
                    } else if (Math.abs(sy - comp.smoothY[cIdx]) >= 3.0F) {
                        patchHasOverflow = true;
                    } else {
                        float existingW = existingM * comp.edgeFade[cIdx];
                        if (w > existingW) {
                            comp.maskAlpha[cIdx] = den;
                            comp.smoothY[cIdx] = sy;
                            comp.packedLight[cIdx] = patch.packedLight[pIdx];
                        }
                        if (patch.dense) {
                            // Fuse overlapping dense cloud seas smoothly up to the basin sea level (no valley dip!)
                            if (patch.baseSurfaceY > compDenseMaxTopY[cIdx]) {
                                compDenseMaxTopY[cIdx] = patch.baseSurfaceY;
                            }
                            float maxFluidH = Math.max(0.45F, compDenseMaxTopY[cIdx] - comp.smoothY[cIdx]);
                            float fusedH = Math.min(maxFluidH, comp.fogHeight[cIdx] + cellHeight);
                            if (fusedH > comp.fogHeight[cIdx]) {
                                comp.fogHeight[cIdx] = fusedH;
                            }
                            float fusedMask = Mth.clamp(comp.edgeFade[cIdx] + spatialMask, 0.0F, 1.0F);
                            comp.edgeFade[cIdx] = fusedMask;
                            float fusedDense = Mth.clamp(fusedMask * 2.5F, 0.0F, 1.0F);
                            if (fusedDense > comp.denseWeight[cIdx]) {
                                comp.denseWeight[cIdx] = fusedDense;
                            }
                        } else {
                            if (cellHeight > comp.fogHeight[cIdx]) {
                                comp.fogHeight[cIdx] = cellHeight;
                            }
                            if (spatialMask > comp.edgeFade[cIdx]) {
                                comp.edgeFade[cIdx] = spatialMask;
                            }
                        }
                        comp.r[cIdx] += pr * w;
                        comp.g[cIdx] += pg * w;
                        comp.b[cIdx] += pb * w;
                        compColorW[cIdx] += w;
                    }
                }
            }

            if (patchHasOverflow) {
                comp.overflowPatches.add(patch);
            }
        }

        if (dirtyMaxX < dirtyMinX) {
            return;
        }

        // Normalize accumulated color weights inside dirty bounds & track vertical Y bounds
        float minY = Float.MAX_VALUE;
        float maxTopY = -Float.MAX_VALUE;
        for (int cz = dirtyMinZ; cz <= dirtyMaxZ; cz++) {
            int cRow = cz * COMP_SIZE;
            for (int cx = dirtyMinX; cx <= dirtyMaxX; cx++) {
                int cIdx = cRow + cx;
                if (comp.maskAlpha[cIdx] <= 0.004F) continue;
                float invW = compColorW[cIdx] > 0.0001F ? (1.0F / compColorW[cIdx]) : 1.0F;
                comp.r[cIdx] *= invW;
                comp.g[cIdx] *= invW;
                comp.b[cIdx] *= invW;
                float sy = comp.smoothY[cIdx];
                // Include generous billowing crest headroom for dense cloud sea tops
                float wavePad = comp.denseWeight[cIdx] > 0.5F ? 2.4F : 0.0F;
                float topY = sy + comp.fogHeight[cIdx] + wavePad;
                if (sy < minY) minY = sy;
                if (topY > maxTopY) maxTopY = topY;
            }
        }

        // Expand dirty bounds by 1 cell so 1-texel dilation covers perimeter neighbors cleanly
        comp.dirtyMinX = Math.max(0, dirtyMinX - 1);
        comp.dirtyMaxX = Math.min(COMP_SIZE - 1, dirtyMaxX + 1);
        comp.dirtyMinZ = Math.max(0, dirtyMinZ - 1);
        comp.dirtyMaxZ = Math.min(COMP_SIZE - 1, dirtyMaxZ + 1);
        comp.minFloorY = minY;
        comp.maxFogTopY = maxTopY;
        comp.hasData = true;
    }

    private LocalFogPatch buildLocalFogPatch(ClientLevel level, BlockPos sourcePos, int density, FogSourceBlock.FogColor color, boolean dense) {
        if (dense) {
            return buildDenseFluidFogPatch(level, sourcePos, density, color);
        }
        float radius = FogSourceBlock.getRadiusForDensity(density);
        int half = Mth.ceil(radius / LOCAL_CELL_STEP) + 2;
        int size = half * 2 + 1;
        int ox = sourcePos.getX() - half * LOCAL_CELL_STEP;
        int oz = sourcePos.getZ() - half * LOCAL_CELL_STEP;

        LocalFogPatch patch = new LocalFogPatch(sourcePos, density, color, false, size, ox, oz);
        int n = size * size;
        float[] locRawY = new float[n];
        boolean[] visited = new boolean[n];
        Arrays.fill(locRawY, INVALID_Y);

        float centerFloor = sampleLocalFloorY(level, sourcePos.getX(), sourcePos.getY(), sourcePos.getZ());
        if (centerFloor <= DEEP_DROP_Y + 1.0F) {
            centerFloor = sourcePos.getY();
        }

        // 1-block-precision BFS: walks smoothly up/down 45-degree slopes (|dy| <= 1.35 per 1 block),
        // treats >=2-block sheer vertical rises (walls, log piles, pillars) as solidWall to hug flush,
        // and stops at sheer drop-offs (feathered smoothly to 0 alpha via openEdgeFade).
        int[] queueX = new int[n];
        int[] queueZ = new int[n];
        int qHead = 0, qTail = 0;

        int centerIdx = half * size + half;
        locRawY[centerIdx] = centerFloor;
        visited[centerIdx] = true;
        queueX[qTail] = half;
        queueZ[qTail] = half;
        qTail++;

        final int[] dirX = { 1, -1, 0, 0 };
        final int[] dirZ = { 0, 0, 1, -1 };

        while (qHead < qTail) {
            int cx = queueX[qHead];
            int cz = queueZ[qHead];
            qHead++;
            int cIdx = cz * size + cx;
            float cy = locRawY[cIdx];

            for (int d = 0; d < 4; d++) {
                int nx = cx + dirX[d];
                int nz = cz + dirZ[d];
                if (nx < 0 || nx >= size || nz < 0 || nz >= size) continue;
                int nIdx = nz * size + nx;
                if (visited[nIdx]) continue;

                int wx = ox + nx * LOCAL_CELL_STEP;
                int wz = oz + nz * LOCAL_CELL_STEP;
                float dist = Mth.sqrt((wx - sourcePos.getX()) * (wx - sourcePos.getX())
                        + (wz - sourcePos.getZ()) * (wz - sourcePos.getZ()));
                if (dist > radius + 1.0F) continue;

                float ny = sampleLocalFloorY(level, wx, Mth.floor(cy), wz);
                if (ny <= INVALID_Y + 1.0F || (ny > DEEP_DROP_Y + 1.0F && (ny - cy) > LOCAL_STEP_CLIMB_MAX)) {
                    // Physically solid rising wall (both floor & head solid, or >=2-block vertical step): hug flush
                    patch.solidWall[nIdx] = true;
                    continue;
                }
                if (ny <= DEEP_DROP_Y + 1.0F || (cy - ny) > LOCAL_STEP_CLIMB_MAX) {
                    // Sheer drop-off or deep (>6-block) hole: NEVER solidWall -> openEdgeFade dissolves to 0.0
                    continue;
                }

                visited[nIdx] = true;
                locRawY[nIdx] = ny;
                queueX[qTail] = nx;
                queueZ[qTail] = nz;
                qTail++;
            }
        }

        // Mark ALL physically solid wall blocks adjacent (8-neighbors, including diagonals, curved towers &
        // jagged stepped walls) to any visited floor cell so walls never trigger false open-void bald holes
        for (int gz = 0; gz < size; gz++) {
            int wz = oz + gz * LOCAL_CELL_STEP;
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (visited[idx] || patch.solidWall[idx]) continue;

                int wx = ox + gx * LOCAL_CELL_STEP;
                for (int dz = -1; dz <= 1 && !patch.solidWall[idx]; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) continue;
                        int nIdx = nz * size + nx;
                        if (!visited[nIdx]) continue;
                        float ny = sampleLocalFloorY(level, wx, Mth.floor(locRawY[nIdx]), wz);
                        if (ny <= INVALID_Y + 1.0F || (ny > DEEP_DROP_Y + 1.0F && (ny - locRawY[nIdx]) > LOCAL_STEP_CLIMB_MAX)) {
                            patch.solidWall[idx] = true;
                            break;
                        }
                    }
                }
            }
        }

        // Two-pass bilateral height smoothing
        float[] smoothPass1 = new float[n];
        Arrays.fill(smoothPass1, INVALID_Y);
        bilateralSmoothLocalPass(locRawY, smoothPass1, visited, size, 1.0F);
        bilateralSmoothLocalPass(smoothPass1, patch.smoothY, visited, size, 1.0F);

        // Distance-field openEdgeFade: 0.0 ONLY on true open drop-offs / deep holes, while staying 1.0
        // right against all solid walls (flat, 90-deg corners, diagonal & stepped rocks)!
        float[] openDist = new float[n];
        for (int gz = 0; gz < size; gz++) {
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (!visited[idx]) {
                    openDist[idx] = patch.solidWall[idx] ? 6.0F : 0.0F;
                    continue;
                }
                float cy = locRawY[idx];
                boolean touchesOpenVoid = false;
                for (int dz = -1; dz <= 1 && !touchesOpenVoid; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) {
                        touchesOpenVoid = true;
                        break;
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) {
                            touchesOpenVoid = true;
                            break;
                        }
                        int nIdx = nz * size + nx;
                        if (!visited[nIdx]) {
                            if (!patch.solidWall[nIdx]) {
                                touchesOpenVoid = true;
                                break;
                            }
                        } else if ((cy - locRawY[nIdx]) >= 2.6F) {
                            // True steep cliff drop-off -> dissolve smoothly to 0
                            touchesOpenVoid = true;
                            break;
                        }
                    }
                }
                openDist[idx] = touchesOpenVoid ? 0.0F : 6.0F;
            }
        }

        // 5 relaxation passes -> smooth ~5-block dissolution into nothingness before holes & ledges
        for (int pass = 0; pass < 5; pass++) {
            for (int gz = 0; gz < size; gz++) {
                for (int gx = 0; gx < size; gx++) {
                    int idx = gz * size + gx;
                    if (!visited[idx]) continue;
                    float best = openDist[idx];
                    if (best <= 0.0F) continue;
                    for (int dz = -1; dz <= 1; dz++) {
                        int nz = gz + dz;
                        if (nz < 0 || nz >= size) continue;
                        for (int dx = -1; dx <= 1; dx++) {
                            if (dx == 0 && dz == 0) continue;
                            int nx = gx + dx;
                            if (nx < 0 || nx >= size) continue;
                            int nIdx = nz * size + nx;
                            if (!visited[nIdx]) continue;
                            float step = (dx != 0 && dz != 0) ? 1.414F : 1.0F;
                            float cand = openDist[nIdx] + step;
                            if (cand < best) best = cand;
                        }
                    }
                    openDist[idx] = best;
                }
            }
        }

        // Radial fade + openEdgeFade + light sampling
        for (int gz = 0; gz < size; gz++) {
            int wz = oz + gz * LOCAL_CELL_STEP;
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (!visited[idx]) {
                    patch.smoothY[idx] = INVALID_Y;
                    patch.alphaMask[idx] = 0.0F;
                    patch.openEdgeFade[idx] = 0.0F;
                    continue;
                }
                float cy = locRawY[idx];
                int wx = ox + gx * LOCAL_CELL_STEP;
                float dist = Mth.sqrt((wx - sourcePos.getX()) * (wx - sourcePos.getX())
                        + (wz - sourcePos.getZ()) * (wz - sourcePos.getZ()));
                float radialT = Mth.clamp(1.0F - (dist / radius), 0.0F, 1.0F);
                float radialFade = radialT * radialT * (3.0F - 2.0F * radialT);

                float edgeT = Mth.clamp(openDist[idx] / 4.0F, 0.0F, 1.0F);
                float edgeFade = edgeT * edgeT * (3.0F - 2.0F * edgeT);

                // Keep optical density pure in alphaMask and combine spatial presence (radial + cliff fade)
                // into openEdgeFade so outer edges smoothly dissolve to zero opacity!
                patch.alphaMask[idx] = patch.baseAlpha;
                patch.openEdgeFade[idx] = radialFade * edgeFade;

                // Compute distance to nearest solid wall so puffs right beside a 1-block wall stay compact
                // (hugging the wall flush without ever poking through into an adjacent room!)
                boolean wallN = gz > 0 && patch.solidWall[(gz - 1) * size + gx];
                boolean wallS = gz < size - 1 && patch.solidWall[(gz + 1) * size + gx];
                boolean wallW = gx > 0 && patch.solidWall[gz * size + (gx - 1)];
                boolean wallE = gx < size - 1 && patch.solidWall[gz * size + (gx + 1)];
                patch.narrowAlley[idx] = (wallN && wallS) || (wallW && wallE);

                int wDist = 3;
                if (wallN || wallS || wallW || wallE) {
                    wDist = 1;
                } else {
                    outerWallCheck:
                    for (int dz = -2; dz <= 2; dz++) {
                        int nz = gz + dz;
                        if (nz < 0 || nz >= size) continue;
                        for (int dx = -2; dx <= 2; dx++) {
                            int nx = gx + dx;
                            if (nx < 0 || nx >= size) continue;
                            if (patch.solidWall[nz * size + nx]) {
                                int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                                if (cheb < wDist) wDist = cheb;
                                if (wDist == 1) break outerWallCheck;
                            }
                        }
                    }
                }
                patch.wallDist[idx] = (byte) wDist;

                scratchPos.set(wx, Mth.floor(cy) + 1, wz);
                patch.packedLight[idx] = sampleLocalPackedLight(level, scratchPos);
            }
        }

        // Spatial cleanup: cull tiny isolated 1-2 block puffs and slightly widen medium clouds
        float[] filteredFade = new float[n];
        for (int gz = 0; gz < size; gz++) {
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (!visited[idx] || patch.openEdgeFade[idx] <= 0.01F) continue;
                int activeCount = 0;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) continue;
                        int nIdx = nz * size + nx;
                        if (visited[nIdx] && patch.openEdgeFade[nIdx] > 0.14F) {
                            activeCount++;
                        }
                    }
                }
                filteredFade[idx] = (activeCount >= 4) ? patch.openEdgeFade[idx] : 0.0F;
            }
        }
        for (int gz = 0; gz < size; gz++) {
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (!visited[idx] || openDist[idx] <= 0.5F) {
                    patch.openEdgeFade[idx] = filteredFade[idx];
                    continue;
                }
                float sum = 0.0F;
                int cnt = 0;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) continue;
                        int nIdx = nz * size + nx;
                        if (visited[nIdx]) {
                            sum += filteredFade[nIdx];
                            cnt++;
                        }
                    }
                }
                float avg = (cnt > 0) ? (sum / cnt) : 0.0F;
                patch.openEdgeFade[idx] = Math.min(1.0F, Math.max(filteredFade[idx], avg * 1.15F));
            }
        }

        return patch;
    }

    /**
     * Builds a physically level, fluid-basin Sea of Clouds patch for {@link DenseFogSourceBlock}.
     * <ul>
     *   <li>Maintains a horizontal fluid surface level {@code baseSurfaceY = centerFloor + baseHeight}
     *       so dense fog NEVER climbs up terraced crater walls or forms wave-like spikes.</li>
     *   <li>Flows smoothly over floor rocks, curbs, and ledges below the surface level while stopping
     *       cleanly at 1-block-thick dungeon walls &amp; pillars (zero cross-wall bleed).</li>
     *   <li>Marks ALL 8-neighbor solid walls (flat, 90&deg; corners, diagonal &amp; jagged pillars)
     *       for 100% flush wall hugging with zero bald gaps around rough rock walls.</li>
     *   <li>Applies a smooth gravity slump across the outer 55% of radius so open fog edges slope
     *       downward toward the ground like heavy vapor instead of ending as a hard cliff wall.</li>
     * </ul>
     */
    private LocalFogPatch buildDenseFluidFogPatch(ClientLevel level, BlockPos sourcePos, int density, FogSourceBlock.FogColor color) {
        float radius = DenseFogSourceBlock.getDenseRadiusForDensity(density);
        float baseHeight = DenseFogSourceBlock.getDenseHeightForDensity(density);
        int half = Mth.ceil(radius / LOCAL_CELL_STEP) + 2;
        int size = half * 2 + 1;
        int ox = sourcePos.getX() - half * LOCAL_CELL_STEP;
        int oz = sourcePos.getZ() - half * LOCAL_CELL_STEP;

        LocalFogPatch patch = new LocalFogPatch(sourcePos, density, color, true, size, ox, oz);
        int n = size * size;
        float[] locRawY = new float[n];
        float[] locCeilY = new float[n];
        int[] airMinArr = new int[n];
        int[] airMaxArr = new int[n];
        boolean[] visited = new boolean[n];
        Arrays.fill(locRawY, INVALID_Y);

        int minBuild = level.getMinBuildHeight();
        int maxBuild = level.getMaxBuildHeight() - 1;

        float centerFloor = sampleLocalFloorY(level, sourcePos.getX(), sourcePos.getY(), sourcePos.getZ());
        if (centerFloor <= DEEP_DROP_Y + 1.0F) {
            centerFloor = sourcePos.getY();
        }
        float maxSurfaceY = centerFloor + baseHeight;
        patch.baseSurfaceY = maxSurfaceY;
        int minFloorAllow = Math.max(minBuild, Mth.floor(centerFloor) - 10);

        float[] spanOut = new float[4]; // [0]=floorY, [1]=ceilY, [2]=airMin, [3]=airMax
        int seedY = Mth.clamp(Mth.floor(centerFloor), minBuild, maxBuild);
        if (!probeDenseFluidColumn(level, sourcePos.getX(), sourcePos.getZ(),
                seedY, Math.min(maxBuild, Mth.ceil(maxSurfaceY)), minFloorAllow, maxSurfaceY, minBuild, maxBuild, spanOut)) {
            spanOut[0] = centerFloor;
            spanOut[1] = maxSurfaceY;
            spanOut[2] = seedY;
            spanOut[3] = Math.min(maxBuild, Mth.ceil(maxSurfaceY));
        }

        int[] queueX = new int[n];
        int[] queueZ = new int[n];
        int qHead = 0, qTail = 0;

        int centerIdx = half * size + half;
        visited[centerIdx] = true;
        locRawY[centerIdx] = spanOut[0];
        locCeilY[centerIdx] = spanOut[1];
        airMinArr[centerIdx] = (int) spanOut[2];
        airMaxArr[centerIdx] = (int) spanOut[3];
        queueX[qTail] = half;
        queueZ[qTail] = half;
        qTail++;

        final int[] dirX = { 1, -1, 0, 0 };
        final int[] dirZ = { 0, 0, 1, -1 };

        while (qHead < qTail) {
            int cx = queueX[qHead];
            int cz = queueZ[qHead];
            qHead++;
            int cIdx = cz * size + cx;
            int prevMin = airMinArr[cIdx];
            int prevMax = airMaxArr[cIdx];

            for (int d = 0; d < 4; d++) {
                int nx = cx + dirX[d];
                int nz = cz + dirZ[d];
                if (nx < 0 || nx >= size || nz < 0 || nz >= size) continue;
                int nIdx = nz * size + nx;
                if (visited[nIdx]) continue;

                int wx = ox + nx * LOCAL_CELL_STEP;
                int wz = oz + nz * LOCAL_CELL_STEP;
                float dist = Mth.sqrt((wx - sourcePos.getX()) * (wx - sourcePos.getX())
                        + (wz - sourcePos.getZ()) * (wz - sourcePos.getZ()));
                if (dist > radius + 0.5F) continue;

                float radialT = Mth.clamp((1.0F - (dist / radius)) / 0.55F, 0.0F, 1.0F);
                float grav = radialT * radialT * (3.0F - 2.0F * radialT);
                float localSurfaceY = centerFloor + baseHeight * (0.08F + 0.92F * (float) Math.pow(grav, 0.80));

                if (!probeDenseFluidColumn(level, wx, wz, prevMin, prevMax, minFloorAllow, localSurfaceY, minBuild, maxBuild, spanOut)) {
                    patch.solidWall[nIdx] = true;
                    continue;
                }
                if (spanOut[1] - spanOut[0] <= 0.08F) {
                    // Rising slope gently pokes out above the cloud sea -> smooth dry shoreline
                    continue;
                }

                visited[nIdx] = true;
                locRawY[nIdx] = spanOut[0];
                locCeilY[nIdx] = spanOut[1];
                airMinArr[nIdx] = (int) spanOut[2];
                airMaxArr[nIdx] = (int) spanOut[3];
                queueX[qTail] = nx;
                queueZ[qTail] = nz;
                qTail++;
            }
        }

        // Mark ALL physically solid wall blocks adjacent (8-neighbors, including diagonals, curved towers
        // and jagged stepped rock pillars) to any visited cloud-sea column for 100% flush wall hugging
        for (int gz = 0; gz < size; gz++) {
            int wz = oz + gz * LOCAL_CELL_STEP;
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (visited[idx] || patch.solidWall[idx]) continue;

                int wx = ox + gx * LOCAL_CELL_STEP;
                float dist = Mth.sqrt((wx - sourcePos.getX()) * (wx - sourcePos.getX())
                        + (wz - sourcePos.getZ()) * (wz - sourcePos.getZ()));
                if (dist > radius + 1.5F) continue;

                float radialT = Mth.clamp((1.0F - (dist / radius)) / 0.55F, 0.0F, 1.0F);
                float grav = radialT * radialT * (3.0F - 2.0F * radialT);
                float localSurfaceY = centerFloor + baseHeight * (0.08F + 0.92F * (float) Math.pow(grav, 0.80));

                for (int dz = -1; dz <= 1 && !patch.solidWall[idx]; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) continue;
                        int nIdx = nz * size + nx;
                        if (!visited[nIdx]) continue;
                        if (!probeDenseFluidColumn(level, wx, wz, airMinArr[nIdx], airMaxArr[nIdx],
                                minFloorAllow, localSurfaceY, minBuild, maxBuild, spanOut)) {
                            patch.solidWall[idx] = true;
                            break;
                        }
                    }
                }
            }
        }

        // Write exact level-surface thickness, gravity-slumped outer mask, shoreline fade & lighting
        for (int gz = 0; gz < size; gz++) {
            int wz = oz + gz * LOCAL_CELL_STEP;
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (!visited[idx]) {
                    patch.smoothY[idx] = INVALID_Y;
                    patch.fluidHeight[idx] = 0.0F;
                    patch.alphaMask[idx] = 0.0F;
                    patch.openEdgeFade[idx] = 0.0F;
                    continue;
                }

                int wx = ox + gx * LOCAL_CELL_STEP;
                float dist = Mth.sqrt((wx - sourcePos.getX()) * (wx - sourcePos.getX())
                        + (wz - sourcePos.getZ()) * (wz - sourcePos.getZ()));
                float radialT = Mth.clamp((1.0F - (dist / radius)) / 0.55F, 0.0F, 1.0F);
                float grav = radialT * radialT * (3.0F - 2.0F * radialT);
                float localSurfaceY = centerFloor + baseHeight * (0.08F + 0.92F * (float) Math.pow(grav, 0.80));

                float floorY = locRawY[idx];
                float effTopY = Math.min(locCeilY[idx], localSurfaceY);
                float thickness = effTopY - floorY;
                if (thickness <= 0.08F || grav <= 0.004F) {
                    patch.smoothY[idx] = INVALID_Y;
                    patch.fluidHeight[idx] = 0.0F;
                    patch.alphaMask[idx] = 0.0F;
                    patch.openEdgeFade[idx] = 0.0F;
                    continue;
                }

                // Soft shoreline feathering wherever rising crater slopes thin the cloud sea toward 0
                float shoreT = Mth.clamp(thickness / 2.2F, 0.0F, 1.0F);
                float shoreFade = shoreT * shoreT * (3.0F - 2.0F * shoreT);

                // Keep exact floorY so (floorY + fluidHeight == effTopY) stays mathematically flat under bilinear GPU filtering!
                patch.smoothY[idx] = floorY;
                patch.fluidHeight[idx] = Math.max(0.45F, thickness);
                patch.alphaMask[idx] = patch.baseAlpha;
                patch.openEdgeFade[idx] = grav * shoreFade;

                int sampleY = Mth.clamp(Mth.floor(floorY + Math.min(2.5F, thickness * 0.5F)), minBuild, maxBuild);
                scratchPos.set(wx, sampleY, wz);
                patch.packedLight[idx] = sampleLocalPackedLight(level, scratchPos);
            }
        }

        return patch;
    }

    private boolean probeDenseFluidColumn(
            ClientLevel level,
            int wx,
            int wz,
            int prevMin,
            int prevMax,
            int minFloorAllow,
            float maxSurfaceY,
            int minBuild,
            int maxBuild,
            float[] out) {
        int lo = Math.max(minBuild, Math.max(prevMin, minFloorAllow));
        int hi = Math.min(maxBuild, Math.min(prevMax, Mth.ceil(maxSurfaceY)));
        if (lo > hi) {
            return false;
        }

        // Search from lowest connected air upward so heavy vapor flows under bridges/arches and over
        // stepped floor rocks while NEVER climbing onto roofs or leaking through solid 1-block walls
        int seedY = Integer.MIN_VALUE;
        for (int cy = lo; cy <= hi; cy++) {
            if (isVolumePassable(level, wx, cy, wz)) {
                seedY = cy;
                break;
            }
        }
        if (seedY == Integer.MIN_VALUE) {
            return false;
        }

        int floorScanMin = Math.max(minBuild, minFloorAllow);
        float floorY = floorScanMin;
        int airMin = floorScanMin;
        for (int cy = seedY - 1; cy >= floorScanMin; cy--) {
            scratchPos.set(wx, cy, wz);
            BlockState st = level.getBlockState(scratchPos);
            if (!st.getFluidState().isEmpty()) {
                floorY = cy + 0.88F;
                airMin = cy + 1;
                break;
            }
            float topOff = getSolidFloorTopOffset(level, scratchPos, st);
            if (topOff >= 0.0F) {
                floorY = cy + topOff;
                airMin = cy + 1;
                break;
            }
        }

        int ceilScanMax = Math.min(maxBuild, Mth.ceil(maxSurfaceY));
        float ceilY = maxSurfaceY;
        int airMax = ceilScanMax;
        for (int cy = seedY + 1; cy <= ceilScanMax; cy++) {
            scratchPos.set(wx, cy, wz);
            BlockState st = level.getBlockState(scratchPos);
            if (!isVolumePassableState(level, scratchPos, st)) {
                ceilY = cy + 0.85F;
                airMax = cy - 1;
                break;
            }
        }

        out[0] = floorY;
        out[1] = ceilY;
        out[2] = airMin;
        out[3] = airMax;
        return true;
    }

    private static void bilateralSmoothLocalPass(float[] srcY, float[] dstY, boolean[] visited, int size, float centerWeight) {
        for (int gz = 0; gz < size; gz++) {
            for (int gx = 0; gx < size; gx++) {
                int idx = gz * size + gx;
                if (!visited[idx]) {
                    dstY[idx] = INVALID_Y;
                    continue;
                }
                float cy = srcY[idx];
                float sumY = cy * centerWeight;
                float weight = centerWeight;

                for (int dz = -1; dz <= 1; dz++) {
                    int nz = gz + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = gx + dx;
                        if (nx < 0 || nx >= size) continue;
                        int nIdx = nz * size + nx;
                        if (!visited[nIdx]) continue;
                        float ny = srcY[nIdx];
                        boolean isDiag = (dx != 0 && dz != 0);
                        if (Math.abs(ny - cy) <= (isDiag ? 2.1F : 1.35F)) {
                            float w = isDiag ? 0.75F : 1.0F;
                            sumY += ny * w;
                            weight += w;
                        }
                    }
                }
                dstY[idx] = sumY / weight;
            }
        }
    }
}
