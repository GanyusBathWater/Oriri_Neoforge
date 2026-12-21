package net.ganyusbathwater.oririmod.client.render.rift;

import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Zero-overhead-per-frame cached bridge to Iris Shaders API.
 * Used to:
 * 1) Skip rendering rifts during Iris/Complementary shadow passes (~30-40% GPU savings).
 * 2) Know whether a shaderpack is active so subtle emissive/alpha tuning can adapt if needed.
 */
public final class IrisCompatHelper {

    private static boolean initialized = false;
    private static Object irisApiInstance = null;
    private static Method isShaderPackInUseMethod = null;
    private static Method isRenderingShadowPassMethod = null;
    private static boolean oculusLoaded = false;

    private IrisCompatHelper() {
    }

    private static void ensureInit() {
        if (initialized) return;
        initialized = true;
        oculusLoaded = ModList.get().isLoaded("oculus");
        if (ModList.get().isLoaded("iris") || oculusLoaded) {
            try {
                Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Method getInstance = apiClass.getMethod("getInstance");
                irisApiInstance = getInstance.invoke(null);
                isShaderPackInUseMethod = apiClass.getMethod("isShaderPackInUse");
                isRenderingShadowPassMethod = apiClass.getMethod("isRenderingShadowPass");
            } catch (Throwable ignored) {
                irisApiInstance = null;
                isShaderPackInUseMethod = null;
                isRenderingShadowPassMethod = null;
            }
        }
    }

    public static boolean isShaderPackActive() {
        ensureInit();
        if (irisApiInstance != null && isShaderPackInUseMethod != null) {
            try {
                return (boolean) isShaderPackInUseMethod.invoke(irisApiInstance);
            } catch (Throwable ignored) {
                return false;
            }
        }
        return oculusLoaded;
    }

    public static boolean isRenderingShadowPass() {
        ensureInit();
        if (irisApiInstance != null && isRenderingShadowPassMethod != null) {
            try {
                return (boolean) isRenderingShadowPassMethod.invoke(irisApiInstance);
            } catch (Throwable ignored) {
                return false;
            }
        }
        return false;
    }
}
