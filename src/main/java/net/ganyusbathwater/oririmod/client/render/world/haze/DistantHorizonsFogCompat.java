package net.ganyusbathwater.oririmod.client.render.world.haze;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.math.DhApiMat4f;
import net.ganyusbathwater.oririmod.OririMod;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;

/**
 * Soft-compatibility bridge for Distant Horizons (3.x).
 * <p>
 * Only touches {@code com.seibel.distanthorizons.api.*} inside a nested class when the
 * {@code distanthorizons} mod is loaded at runtime, so OririMod runs cleanly both with and
 * without Distant Horizons installed.
 * <p>
 * Captures Distant Horizons' projection matrix and depth texture ID each frame so our volumetric
 * fog raymarcher seamlessly tests against Distant Horizons LOD terrain beyond vanilla render distance.
 */
public final class DistantHorizonsFogCompat {

    private static boolean initAttempted = false;
    private static boolean available = false;

    private static final Matrix4f LAST_DH_PROJ = new Matrix4f();
    private static final Matrix4f LAST_DH_INV_PROJ = new Matrix4f();
    private static int lastDhDepthTexId = 0;
    private static long lastCaptureFrame = -1L;
    private static long currentFrameCounter = 0L;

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
            OririMod.LOGGER.info("[OririMod] Distant Horizons fog depth bridge initialized.");
        } catch (Throwable t) {
            available = false;
            OririMod.LOGGER.warn("[OririMod] Could not initialize Distant Horizons fog bridge: {}", t.getMessage());
        }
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

    /**
     * Isolated nested class so the JVM never resolves Distant Horizons API classes unless DH is loaded.
     */
    private static final class InnerBridge {
        private static void register() {
            DhApi.events.bind(DhApiBeforeRenderEvent.class, new DhApiBeforeRenderEvent() {
                @Override
                public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> event) {
                    try {
                        DhApiRenderParam param = event.value;
                        if (param == null || param.dhProjectionMatrix == null) {
                            return;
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
        }
    }
}
