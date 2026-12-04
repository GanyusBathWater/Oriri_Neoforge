package net.ganyusbathwater.oririmod.client.render.world.haze;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBiomeWrapper;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataCache;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.math.DhApiMat4f;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Soft-compatibility bridge for Distant Horizons (3.x).
 * <p>
 * Only touches {@code com.seibel.distanthorizons.api.*} inside a nested class when the
 * {@code distanthorizons} mod is loaded at runtime, so OririMod runs cleanly both with and
 * without Distant Horizons installed.
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Captures Distant Horizons' perspective projection matrix and depth texture ID each frame so our
 *       volumetric fog raymarcher depth-tests seamlessly against Distant Horizons LOD terrain.</li>
 *   <li>Runs all Distant Horizons {@code terrainRepo} column queries on a single low-priority background
 *       daemon thread so SQLite/LZMA LOD reads NEVER block the main Minecraft render thread or cause
 *       GC stutters.</li>
 * </ul>
 */
public final class DistantHorizonsFogCompat {

    public static final int MAX_ASYNC_BATCH = 256;

    private static boolean initAttempted = false;
    private static boolean available = false;

    private static final Matrix4f LAST_DH_PROJ = new Matrix4f();
    private static final Matrix4f LAST_DH_INV_PROJ = new Matrix4f();
    private static int lastDhDepthTexId = 0;
    private static long lastCaptureFrame = -1L;
    private static long currentFrameCounter = 0L;

    /**
     * Reusable primitive batch submitted by the main thread and filled asynchronously by the DH worker.
     */
    public static final class DhAsyncBatch {
        public int count = 0;
        public int anchorCamY = Integer.MIN_VALUE;
        public int originCellX = 0;
        public int originCellZ = 0;
        public final int[] reqWx = new int[MAX_ASYNC_BATCH];
        public final int[] reqWz = new int[MAX_ASYNC_BATCH];
        public final int[] reqGridIdx = new int[MAX_ASYNC_BATCH];

        public final boolean[] resValid = new boolean[MAX_ASYNC_BATCH];
        public final float[] resGroundY = new float[MAX_ASYNC_BATCH];
        public final GroundHazeProfile[] resProfile = new GroundHazeProfile[MAX_ASYNC_BATCH];
        public final int[] resPackedLight = new int[MAX_ASYNC_BATCH];
    }

    private DistantHorizonsFogCompat() {
    }

    public static void ensureInitialized() {
        if (initAttempted) {
            return;
        }
        initAttempted = true;
        if (!ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        try {
            InnerBridge.register();
            available = true;
            OririMod.LOGGER.info("[OririMod] Distant Horizons fog depth & async LOD terrain bridge initialized.");
        } catch (Throwable t) {
            available = false;
            OririMod.LOGGER.warn("[OririMod] Could not initialize Distant Horizons fog bridge: {}", t.getMessage());
        }
    }

    public static boolean isAvailable() {
        return available;
    }

    public static void beginFrame() {
        currentFrameCounter++;
    }

    public static boolean hasValidDhDepth() {
        return available && lastDhDepthTexId > 0 && lastCaptureFrame >= currentFrameCounter - 1L;
    }

    public static int getDhDepthTextureId() {
        return hasValidDhDepth() ? lastDhDepthTexId : 0;
    }

    public static Matrix4f getDhInvProjection() {
        return LAST_DH_INV_PROJ;
    }

    public static void clearTerrainCache() {
        if (available) {
            InnerBridge.clearCache();
        }
    }

    /**
     * Returns {@code true} if the async background worker is idle and ready to accept a new batch.
     */
    public static boolean isWorkerIdle() {
        return available && InnerBridge.isWorkerIdle();
    }

    /**
     * Submits a prepared batch to the low-priority DH background thread (non-blocking, instant).
     */
    public static boolean submitAsyncBatch(DhAsyncBatch batch) {
        if (!available || batch == null || batch.count <= 0) {
            return false;
        }
        return InnerBridge.submitBatch(batch);
    }

    /**
     * Polls a completed batch from the background thread without blocking, or returns {@code null}.
     */
    public static DhAsyncBatch pollCompletedBatch() {
        if (!available) {
            return null;
        }
        return InnerBridge.pollCompleted();
    }

    /**
     * Isolated nested class so the JVM never resolves Distant Horizons API classes unless DH is loaded.
     */
    private static final class InnerBridge {
        private static volatile IDhApiLevelWrapper activeLevelWrapper = null;
        private static volatile boolean cacheResetRequested = false;

        private static final Object WORKER_LOCK = new Object();
        private static final AtomicReference<DhAsyncBatch> PENDING_BATCH = new AtomicReference<>(null);
        private static final AtomicReference<DhAsyncBatch> COMPLETED_BATCH = new AtomicReference<>(null);
        private static volatile boolean workerBusy = false;
        private static Thread workerThread = null;

        private static void register() {
            DhApi.events.bind(DhApiBeforeRenderEvent.class, new DhApiBeforeRenderEvent() {
                @Override
                public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> event) {
                    try {
                        DhApiRenderParam param = event.value;
                        if (param == null || param.dhProjectionMatrix == null) {
                            return;
                        }
                        if (param.clientLevelWrapper != null && param.clientLevelWrapper != activeLevelWrapper) {
                            activeLevelWrapper = param.clientLevelWrapper;
                            cacheResetRequested = true;
                        }
                        if (DhApi.Delayed.renderProxy == null) {
                            return;
                        }
                        DhApiResult<Integer> depthRes = DhApi.Delayed.renderProxy.getDhDepthTextureId();
                        if (depthRes == null || !depthRes.success || depthRes.payload == null || depthRes.payload <= 0) {
                            return;
                        }

                        // DhApiMat4f is row-major (m_row_col); skip orthographic shadow passes (m33 != 0)
                        DhApiMat4f m = param.dhProjectionMatrix;
                        if (Math.abs(m.m33) > 0.1F) {
                            return;
                        }
                        // Transpose to JOML column-major (m_col_row)
                        LAST_DH_PROJ.set(
                                m.m00, m.m10, m.m20, m.m30,
                                m.m01, m.m11, m.m21, m.m31,
                                m.m02, m.m12, m.m22, m.m32,
                                m.m03, m.m13, m.m23, m.m33
                        );
                        LAST_DH_INV_PROJ.set(LAST_DH_PROJ).invert();
                        lastDhDepthTexId = depthRes.payload;
                        lastCaptureFrame = currentFrameCounter;
                    } catch (Throwable ignored) {
                        // Never interrupt DH rendering on exotic frames
                    }
                }
            });
            startWorkerIfNeeded();
        }

        private static void startWorkerIfNeeded() {
            if (workerThread != null) {
                return;
            }
            workerThread = new Thread(InnerBridge::workerLoop, "oririmod-dh-fog-sampler");
            workerThread.setDaemon(true);
            workerThread.setPriority(Thread.MIN_PRIORITY);
            workerThread.start();
        }

        private static void clearCache() {
            activeLevelWrapper = null;
            cacheResetRequested = true;
            PENDING_BATCH.set(null);
            COMPLETED_BATCH.set(null);
        }

        private static boolean isWorkerIdle() {
            return !workerBusy && PENDING_BATCH.get() == null && COMPLETED_BATCH.get() == null && activeLevelWrapper != null;
        }

        private static boolean submitBatch(DhAsyncBatch batch) {
            if (activeLevelWrapper == null || workerBusy) {
                return false;
            }
            if (!PENDING_BATCH.compareAndSet(null, batch)) {
                return false;
            }
            synchronized (WORKER_LOCK) {
                WORKER_LOCK.notify();
            }
            return true;
        }

        private static DhAsyncBatch pollCompleted() {
            return COMPLETED_BATCH.getAndSet(null);
        }

        private static void workerLoop() {
            IDhApiTerrainDataCache softCache = null;
            Map<String, Boolean> canopySerialCache = new HashMap<>(256);
            Map<String, GroundHazeProfile> biomeNameCache = new HashMap<>(64);

            while (true) {
                DhAsyncBatch batch = PENDING_BATCH.getAndSet(null);
                if (batch == null) {
                    synchronized (WORKER_LOCK) {
                        if (PENDING_BATCH.get() == null) {
                            try {
                                WORKER_LOCK.wait(250L);
                            } catch (InterruptedException ignored) {
                            }
                        }
                    }
                    continue;
                }

                workerBusy = true;
                try {
                    if (cacheResetRequested) {
                        cacheResetRequested = false;
                        if (softCache != null) {
                            try {
                                softCache.clear();
                            } catch (Throwable ignored) {
                            }
                        }
                        canopySerialCache.clear();
                        biomeNameCache.clear();
                    }

                    IDhApiLevelWrapper level = activeLevelWrapper;
                    if (level != null && DhApi.Delayed.terrainRepo != null) {
                        if (softCache == null) {
                            softCache = DhApi.Delayed.terrainRepo.createSoftCache();
                        }
                        int count = batch.count;
                        int anchorY = batch.anchorCamY;
                        for (int i = 0; i < count; i++) {
                            if (activeLevelWrapper != level) {
                                // Dimension changed mid-batch: abort cleanly
                                batch.count = i;
                                break;
                            }
                            sampleColumnIntoBatch(level, softCache, canopySerialCache, biomeNameCache, batch, i, anchorY);
                        }
                    } else {
                        for (int i = 0; i < batch.count; i++) {
                            batch.resValid[i] = false;
                        }
                    }
                } catch (Throwable ignored) {
                    for (int i = 0; i < batch.count; i++) {
                        batch.resValid[i] = false;
                    }
                } finally {
                    COMPLETED_BATCH.set(batch);
                    workerBusy = false;
                }
            }
        }

        @SuppressWarnings("unchecked")
        private static void sampleColumnIntoBatch(
                IDhApiLevelWrapper level,
                IDhApiTerrainDataCache softCache,
                Map<String, Boolean> canopySerialCache,
                Map<String, GroundHazeProfile> biomeNameCache,
                DhAsyncBatch batch,
                int slot,
                int anchorCamY) {
            batch.resValid[slot] = false;
            try {
                DhApiResult<DhApiTerrainDataPoint[]> res =
                        DhApi.Delayed.terrainRepo.getColumnDataAtBlockPos(level, batch.reqWx[slot], batch.reqWz[slot], softCache);
                if (res == null || !res.success || res.payload == null || res.payload.length == 0) {
                    return;
                }

                DhApiTerrainDataPoint[] column = res.payload;
                DhApiTerrainDataPoint bestPoint = null;
                float bestY = -Float.MAX_VALUE;
                DhApiTerrainDataPoint bandPoint = null;
                float bandY = -Float.MAX_VALUE;
                float bandCap = (anchorCamY != Integer.MIN_VALUE) ? (anchorCamY + 24.0F) : Float.MAX_VALUE;

                for (int i = 0; i < column.length; i++) {
                    DhApiTerrainDataPoint dp = column[i];
                    if (dp == null || dp.blockStateWrapper == null) {
                        continue;
                    }
                    IDhApiBlockStateWrapper bs = dp.blockStateWrapper;
                    if (bs.isAir()) {
                        continue;
                    }
                    boolean liquid = bs.isLiquid();
                    if (!liquid && isCanopyOrFoliageCached(bs, canopySerialCache)) {
                        continue;
                    }
                    float surfaceY = liquid ? (dp.topYBlockPos - 0.12F) : (float) dp.topYBlockPos;
                    if (surfaceY > bestY) {
                        bestY = surfaceY;
                        bestPoint = dp;
                    }
                    if (surfaceY <= bandCap && surfaceY > bandY) {
                        bandY = surfaceY;
                        bandPoint = dp;
                    }
                }

                DhApiTerrainDataPoint chosen = (bandPoint != null && bestPoint != null && (bestY - bandY) > 18.0F)
                        ? bandPoint : bestPoint;
                if (chosen == null) {
                    return;
                }
                float chosenY = (chosen == bandPoint) ? bandY : bestY;

                GroundHazeProfile profile = GroundHazeProfile.NONE;
                IDhApiBiomeWrapper bw = chosen.biomeWrapper;
                if (bw != null) {
                    String bName = bw.getName();
                    if (bName != null) {
                        GroundHazeProfile cached = biomeNameCache.get(bName);
                        if (cached != null) {
                            profile = cached;
                        } else {
                            Object wrapped = bw.getWrappedMcObject();
                            if (wrapped instanceof Holder<?> holder) {
                                try {
                                    profile = GroundHazeRegistry.getProfile((Holder<Biome>) holder);
                                } catch (ClassCastException ignored) {
                                    profile = GroundHazeRegistry.getProfileById(bName);
                                }
                            } else {
                                profile = GroundHazeRegistry.getProfileById(bName);
                            }
                            if (biomeNameCache.size() < 256) {
                                biomeNameCache.put(bName, profile);
                            }
                        }
                    }
                }

                int blockLight = Math.max(0, Math.min(15, chosen.blockLightLevel));
                int skyLight = Math.max(0, Math.min(15, chosen.skyLightLevel));
                if (skyLight >= 12 && blockLight < 5) {
                    blockLight = 5;
                }

                batch.resValid[slot] = true;
                batch.resGroundY[slot] = chosenY;
                batch.resProfile[slot] = profile;
                batch.resPackedLight[slot] = LightTexture.pack(blockLight, skyLight);
            } catch (Throwable ignored) {
                batch.resValid[slot] = false;
            }
        }

        private static boolean isCanopyOrFoliageCached(IDhApiBlockStateWrapper bs, Map<String, Boolean> cache) {
            String serial = bs.getSerialString();
            if (serial == null || serial.isEmpty()) {
                return false;
            }
            Boolean cached = cache.get(serial);
            if (cached != null) {
                return cached;
            }
            String s = serial.toLowerCase(Locale.ROOT);
            boolean canopy = s.contains("leaves") || s.contains("log") || s.contains("wood")
                    || s.contains("stem") || s.contains("hyphae") || s.contains("bark")
                    || s.contains("vine") || s.contains("sapling") || s.contains("wart_block")
                    || s.contains("flower") || s.contains("fern") || s.contains("tall_grass")
                    || s.contains("short_grass") || s.contains("bush") || s.contains("lantern")
                    || s.contains("fence") || s.contains("mushroom") || s.contains("shroomlight");
            if (cache.size() < 2048) {
                cache.put(serial, canopy);
            }
            return canopy;
        }
    }
}
