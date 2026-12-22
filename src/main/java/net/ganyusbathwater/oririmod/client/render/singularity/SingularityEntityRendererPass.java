package net.ganyusbathwater.oririmod.client.render.singularity;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxState;
import net.ganyusbathwater.oririmod.config.OririClientConfig;
import net.ganyusbathwater.oririmod.entity.custom.SingularityEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Post-shader screen-space renderer and full-screen takeover controller for {@link SingularityEntity}.
 *
 * <p>Pipeline (100% compatible with both Vanilla and Iris/Oculus shaderpacks):</p>
 * <ol>
 *     <li>At {@link RenderLevelStageEvent.Stage#AFTER_LEVEL} (before first-person hand clears depth):
 *         captures exact camera matrices and blits the scene depth buffer into an offscreen depth texture
 *         for per-pixel block occlusion. Automatically falls back to multi-point 3D line-of-sight occlusion
 *         if an Iris shaderpack leaves the main depth buffer cleared.</li>
 *     <li>At {@link RenderHandEvent}: cancels hand rendering once the singularity's shadow engulfs the camera.</li>
 *     <li>At {@link RenderGuiEvent.Pre} (after ALL world &amp; Iris deferred/composite/final passes finish):
 *         copies the final rendered frame, ray-traces each visible singularity bounded to its screen rect
 *         (full-res adaptive geodesic in HIGH, half-res Beloborodov analytic in LOW), and completely disables
 *         the HUD with a pure black screen during full engulfment, smoothly fading back once removed.</li>
 * </ol>
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class SingularityEntityRendererPass {

    private static final float FADE_IN_RATE = 3.2f;   // seconds^-1 into pitch-black engulfment
    private static final float FADE_OUT_RATE = 0.70f; // seconds^-1 (~1.4s smooth fade back)

    private static final Matrix4f capturedWorldToView = new Matrix4f();
    private static final Matrix4f capturedViewToWorld = new Matrix4f();
    private static final Matrix4f capturedProjMat = new Matrix4f();
    private static final Quaternionf capturedCamRot = new Quaternionf();
    private static Vec3 capturedCamPos = Vec3.ZERO;
    private static boolean frameMatricesValid = false;

    // Offscreen color copy and LOW-quality half-res render target
    private static int screenCopyTex = -1;
    private static int screenCopyW = -1;
    private static int screenCopyH = -1;
    private static boolean depthCopyCaptured = false;

    // Half-resolution FBO for LOW quality mode
    private static int lowResFbo = -1;
    private static int lowResTex = -1;
    private static int lowResW = -1;
    private static int lowResH = -1;

    // Full-screen engulfment & fade state
    private static float blackoutFade = 0.0f;
    private static long lastFrameNs = 0L;

    // Debug toggle shared with Sky Mode or controllable independently
    private static boolean entityGapProbe = false;

    private static final List<SingularityEntity> ACTIVE_BUFFER = new ArrayList<>();
    private static final List<net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity> ACTIVE_VORTEX_BUFFER = new ArrayList<>();
    private static final Map<Integer, Float> ENTITY_PREV_TRANSITION_U = new HashMap<>();
    private static final Map<Integer, Integer> ENTITY_PREV_TRANSITION_DIR = new HashMap<>();

    private SingularityEntityRendererPass() {}

    public static boolean isEntityGapProbe() {
        return entityGapProbe;
    }

    public static void setEntityGapProbe(boolean enabled) {
        entityGapProbe = enabled;
    }

    public static boolean isFullyBlackedOut() {
        return blackoutFade >= 0.96f;
    }

    public static void releaseResources() {
        if (screenCopyTex != -1) { TextureUtil.releaseTextureId(screenCopyTex); screenCopyTex = -1; }
        if (lowResFbo != -1) { GL30.glDeleteFramebuffers(lowResFbo); lowResFbo = -1; }
        if (lowResTex != -1) { TextureUtil.releaseTextureId(lowResTex); lowResTex = -1; }
        screenCopyW = screenCopyH = -1;
        lowResW = lowResH = -1;
        depthCopyCaptured = false;
    }

    // =========================================================================
    // 1. Capture Camera Matrices at AFTER_LEVEL & Format-Matched Depth Post-World
    // =========================================================================
    @SubscribeEvent
    public static void onRenderLevelAfterLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            frameMatricesValid = false;
            depthCopyCaptured = false;
            blackoutFade = 0.0f;
            return;
        }

        // Quick scan: skip all GPU work when no SingularityEntity or Planetary Vortex exists in the world
        boolean anySingularity = false;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof SingularityEntity && e.isAlive()) {
                anySingularity = true;
                break;
            }
            if (e instanceof net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity p
                    && p.isAlive()
                    && p.getVariant() == net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.VORTEX) {
                anySingularity = true;
                break;
            }
        }
        if (!anySingularity) {
            frameMatricesValid = false;
            depthCopyCaptured = false;
            return;
        }

        capturedCamPos = event.getCamera().getPosition();
        capturedCamRot.set(event.getCamera().rotation());
        Quaternionf invRot = new Quaternionf(capturedCamRot).conjugate();
        capturedWorldToView.identity().rotation(invRot);
        capturedViewToWorld.identity().rotation(capturedCamRot);
        capturedProjMat.set(event.getProjectionMatrix());
        frameMatricesValid = true;
    }

    /**
     * Called from {@code GameRendererMixin} immediately after {@code LevelRenderer.renderLevel} returns
     * (after Iris {@code finalizeLevelRendering()} and before first-person hand clears depth).
     * Captures the exact format-matched 3D scene depth for per-pixel block occlusion under both
     * Vanilla and Complementary Shaders (+ Euphoria Patches).
     */
    public static void capturePostWorldDepth() {
        if (!frameMatricesValid) {
            depthCopyCaptured = false;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RenderTarget mainTarget = mc.getMainRenderTarget();
        depthCopyCaptured = SingularityShaderHolder.copyMainDepthBuffer(mainTarget);
    }

    // =========================================================================
    // 2. Cancel Hand Rendering During Full Engulfment
    // =========================================================================
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderHand(RenderHandEvent event) {
        if (blackoutFade >= 0.92f) {
            event.setCanceled(true);
        }
    }

    // =========================================================================
    // 3. Render Singularities & Full-Screen GUI Takeover at RenderGuiEvent.Pre
    // =========================================================================
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderGuiPre(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            blackoutFade = 0.0f;
            return;
        }

        // Compute real frame delta for smooth engulfment / fade-out
        long nowNs = System.nanoTime();
        float dt = (lastFrameNs == 0L) ? 0.016f : Math.min(0.1f, (nowNs - lastFrameNs) / 1_000_000_000.0f);
        lastFrameNs = nowNs;

        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(mc.isPaused());

        // Collect all active SingularityEntity and Planetary VORTEX instances
        ACTIVE_BUFFER.clear();
        ACTIVE_VORTEX_BUFFER.clear();
        boolean engulfedByAny = false;

        if (frameMatricesValid) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity p
                        && p.isAlive()
                        && p.getVariant() == net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.VORTEX) {
                    ACTIVE_VORTEX_BUFFER.add(p);
                } else if (e instanceof SingularityEntity s && s.isAlive()) {
                    ACTIVE_BUFFER.add(s);

                    Vec3 bhWorld = getInterpolatedPos(s, pt);
                    // Fire 3D vanilla sound cues & Anime Impact flash during entity Black<->White transitions
                    int tDir = s.getTransitionDir();
                    if (tDir != 0) {
                        int id = s.getId();
                        float currU = Mth.clamp((s.getTransitionTicks() + pt) / Math.max(1.0f, (float) s.getTransitionDuration()), 0.0f, 1.0f);
                        int prevDir = ENTITY_PREV_TRANSITION_DIR.getOrDefault(id, 0);
                        float prevU = (prevDir == tDir) ? ENTITY_PREV_TRANSITION_U.getOrDefault(id, -0.01f) : -0.01f;
                        SingularitySoundDirector.updateCues(tDir, prevU, currU, bhWorld);
                        ENTITY_PREV_TRANSITION_DIR.put(id, tDir);
                        ENTITY_PREV_TRANSITION_U.put(id, currU);
                    } else {
                        ENTITY_PREV_TRANSITION_DIR.remove(s.getId());
                        ENTITY_PREV_TRANSITION_U.remove(s.getId());
                    }

                    // Only Black Holes engulf the screen in pitch-black darkness (White Holes emit blazing light)
                    boolean isWhiteNow = SkySingularityState.isScrubOverrideEnabled()
                            ? (SkySingularityState.getScrubMorphValue() > 0.5f)
                            : (s.isWhiteHole() && tDir == 0);
                    if (!isWhiteNow) {
                        double camDist = bhWorld.distanceTo(capturedCamPos);
                        float shadowR = s.getCurrentShadowRadius(pt);
                        if (s.isEndHold() || camDist <= shadowR * 1.06) {
                            engulfedByAny = true;
                        }
                    }
                }
            }
        }

        // Update blackout fade state
        if (engulfedByAny) {
            blackoutFade = Math.min(1.0f, blackoutFade + dt * FADE_IN_RATE);
        } else if (blackoutFade > 0.0f) {
            blackoutFade = Math.max(0.0f, blackoutFade - dt * FADE_OUT_RATE);
        }

        if (ACTIVE_BUFFER.isEmpty() && ACTIVE_VORTEX_BUFFER.isEmpty() && blackoutFade <= 0.001f) {
            return;
        }

        // If completely overtaken, fill pure black and disable the entire HUD!
        if (blackoutFade >= 0.98f) {
            drawBlackOverlay(1.0f);
            event.setCanceled(true);
            return;
        }

        ShaderInstance shader = SingularityShaderHolder.getShader();
        int fbW = mc.getMainRenderTarget().width;
        int fbH = mc.getMainRenderTarget().height;

        if (shader != null && (!ACTIVE_BUFFER.isEmpty() || !ACTIVE_VORTEX_BUFFER.isEmpty())
                && frameMatricesValid && fbW > 0 && fbH > 0) {
            // Sort farthest to nearest so closer singularities layer cleanly on top
            ACTIVE_BUFFER.sort(Comparator.comparingDouble(
                    (SingularityEntity s) -> getInterpolatedPos(s, pt).distanceToSqr(capturedCamPos)
            ).reversed());
            ACTIVE_VORTEX_BUFFER.sort(Comparator.comparingDouble(
                    (net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity p) ->
                            getInterpolatedEntityPos(p, pt).distanceToSqr(capturedCamPos)
            ).reversed());

            boolean highQuality = OririClientConfig.isSingularityHighQuality();
            boolean lunarOn = LunarSkyboxState.isEnabled();
            int atlasTex = lunarOn
                    ? SingularityShaderHolder.ensureLunarSkyAtlas(pt)
                    : SingularityShaderHolder.getDummyTexId();

            ensureScreenCopyTexture(fbW, fbH);
            if (!highQuality) {
                ensureLowResTarget(Math.max(1, fbW / 2), Math.max(1, fbH / 2));
            }

            Matrix4f invProj = new Matrix4f(capturedProjMat).invert();
            float timeSec = SingularityShaderHolder.getTimeSeconds();

            for (SingularityEntity entity : ACTIVE_BUFFER) {
                renderSingleEntity(mc, shader, entity, pt, fbW, fbH, invProj, highQuality, lunarOn, atlasTex, timeSec);
            }
            for (net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity vortex : ACTIVE_VORTEX_BUFFER) {
                renderSingleVortex(mc, shader, vortex, pt, fbW, fbH, invProj, highQuality, lunarOn, atlasTex, timeSec);
            }
        }

        // Draw partial blackout fade transition if approaching or leaving full blackout
        if (blackoutFade > 0.001f) {
            drawBlackOverlay(blackoutFade);
            if (blackoutFade >= 0.90f) {
                event.setCanceled(true);
            }
        }
    }

    private static void renderSingleEntity(
            Minecraft mc,
            ShaderInstance shader,
            SingularityEntity entity,
            float pt,
            int fbW,
            int fbH,
            Matrix4f invProj,
            boolean highQuality,
            boolean lunarOn,
            int atlasTex,
            float timeSec
    ) {
        Vec3 bhWorld = getInterpolatedPos(entity, pt);
        Vec3 relWorld = bhWorld.subtract(capturedCamPos);
        double camDist = relWorld.length();

        float shadowR = entity.getCurrentShadowRadius(pt);
        float rs = Math.max(0.01f, shadowR / SingularityEntity.B_CRIT);
        float diskOuterRs = entity.getDiskOuterRs();
        float localDistortRs = entity.getLocalDistortRadius();
        boolean fullLensing = entity.isFullLensing();

        // Compute world-space bounding sphere radius for tight screen-rect culling
        float boundRs = fullLensing
                ? Math.max(diskOuterRs * 3.8f, 22.0f)
                : Math.max(localDistortRs * 1.15f, diskOuterRs * 1.35f);
        float boundWorld = rs * boundRs;

        // Transform BH center into view space
        Vector4f bhView = new Vector4f((float) relWorld.x, (float) relWorld.y, (float) relWorld.z, 1.0f);
        capturedWorldToView.transform(bhView);

        // Skip if completely behind the camera and camera is outside its influence sphere
        if (camDist > boundWorld && bhView.z > boundWorld) {
            return;
        }

        // Compute tight NDC quad [x0..x1] x [y0..y1] covering the bounding sphere
        float x0, y0, x1, y1;
        if (camDist <= boundWorld * 1.12) {
            x0 = -1.0f; y0 = -1.0f; x1 = 1.0f; y1 = 1.0f;
        } else {
            float[] ndcRect = projectSphereBounds(bhView.x, bhView.y, bhView.z, boundWorld, capturedProjMat);
            if (ndcRect == null) return;
            x0 = ndcRect[0]; y0 = ndcRect[1]; x1 = ndcRect[2]; y1 = ndcRect[3];
            if (x1 <= -1.0f || x0 >= 1.0f || y1 <= -1.0f || y0 >= 1.0f) {
                return;
            }
            x0 = Mth.clamp(x0, -1.0f, 1.0f);
            y0 = Mth.clamp(y0, -1.0f, 1.0f);
            x1 = Mth.clamp(x1, -1.0f, 1.0f);
            y1 = Mth.clamp(y1, -1.0f, 1.0f);
            if ((x1 - x0) < 0.002f || (y1 - y0) < 0.002f) return;
        }

        // Line-of-sight fallback visibility when depth buffer is unavailable (e.g. Iris cleared main depth)
        float visFade = 1.0f;
        if (!depthCopyCaptured && camDist > shadowR * 1.2) {
            visFade = computeLineOfSightVisibility(mc, capturedCamPos, bhWorld, shadowR * 0.75f);
            if (visFade <= 0.01f) return;
        }

        // Copy current finished framebuffer into screenCopyTex (captures vanilla OR Iris output!)
        GlStateManager._bindTexture(screenCopyTex);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, fbW, fbH);

        // Build BhFromView & ViewFromBh in r_s = 1 local disk space:
        // BhFromView = scale(1/rs) * rotate(diskQ^-1) * translate(camPos - bhPos) * rotate(camRot)
        Quaternionf diskQ = entity.computeDiskOrientation(new Quaternionf());
        Quaternionf invDiskQ = new Quaternionf(diskQ).conjugate();
        Matrix4f bhFromView = new Matrix4f()
                .scale(1.0f / rs)
                .rotate(invDiskQ)
                .translate((float) -relWorld.x, (float) -relWorld.y, (float) -relWorld.z)
                .rotate(capturedCamRot);
        Matrix4f viewFromBh = new Matrix4f(bhFromView).invert();

        // Bind samplers & uniforms
        int dummy = SingularityShaderHolder.getDummyTexId();
        boolean useDepth = depthCopyCaptured && SingularityShaderHolder.hasSharedDepth();
        shader.setSampler("SceneColor", screenCopyTex);
        shader.setSampler("SceneDepth", useDepth ? SingularityShaderHolder.getSharedDepthTexId() : dummy);
        shader.setSampler("SkyAtlas", atlasTex);
        shader.setSampler("DhDepth", dummy);

        SingularityShaderHolder.setMat4(shader, "InvProj", invProj);
        SingularityShaderHolder.setMat4(shader, "Proj", capturedProjMat);
        SingularityShaderHolder.setMat4(shader, "BhFromView", bhFromView);
        SingularityShaderHolder.setMat4(shader, "ViewFromBh", viewFromBh);
        SingularityShaderHolder.setMat4(shader, "ViewToWorld", capturedViewToWorld);

        SingularityShaderHolder.setVec4(shader, "ModeParams",
                2.0f, // Entity Mode
                highQuality ? 1.0f : 0.0f,
                lunarOn ? 1.0f : 0.0f,
                fullLensing ? 1.0f : 0.0f
        );
        SingularityShaderHolder.setVec4(shader, "DiskParams",
                2.9f,
                diskOuterRs,
                localDistortRs,
                timeSec
        );
        SingularityShaderHolder.setVec4(shader, "FxParams",
                (entityGapProbe || SkySingularityState.isGapProbeEnabled()) ? 1.0f : 0.0f,
                useDepth ? 1.0f : 0.0f,
                visFade,
                blackoutFade
        );
        SingularityShaderHolder.setVec4(shader, "PatchParams", 0.0f, 0.0f, 0.0f, 0.0f);
        SingularityShaderHolder.setVec4(shader, "SkyParams", 1.0f, 0.0f, 0.0f, 0.0f);

        var morph = SkySingularityState.isScrubOverrideEnabled()
                ? new net.ganyusbathwater.oririmod.util.SingularityTransitionTimeline.Sample(
                        SkySingularityState.getScrubMorphValue(), 1.0f, 0.0f, 0.0f)
                : entity.sampleTransition(pt, timeSec);
        SingularityShaderHolder.setVec4(shader, "MorphParams",
                morph.holeMorph(),
                1.0f, // Entity Mode already scales rs via entity.getCurrentShadowRadius(pt)
                morph.shockwaveRadius(),
                morph.flashBoost()
        );

        uploadEntityColors(shader, entity);
        uploadSkyFallbackColors(mc, shader, pt, lunarOn);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();

        if (highQuality) {
            // Direct native-resolution raymarch over the tight screen bounding rect
            SingularityShaderHolder.drawNdcQuad(shader, x0, y0, x1, y1);
        } else {
            // LOW quality: render analytic pass at half resolution, then upscale ONLY the tight rect
            int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int[] prevViewport = new int[4];
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);

            try {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, lowResFbo);
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                        GL11.GL_TEXTURE_2D, lowResTex, 0);
                GL11.glViewport(0, 0, lowResW, lowResH);
                SingularityShaderHolder.drawNdcQuad(shader, x0, y0, x1, y1);
            } finally {
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
                GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
            }

            // Blit upscaled rect back to main framebuffer with bilinear filtering
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, lowResTex);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

            int guiW = mc.getWindow().getGuiScaledWidth();
            int guiH = mc.getWindow().getGuiScaledHeight();
            float u0 = x0 * 0.5f + 0.5f;
            float u1 = x1 * 0.5f + 0.5f;
            float v0 = y0 * 0.5f + 0.5f;
            float v1 = y1 * 0.5f + 0.5f;

            float gx0 = u0 * guiW;
            float gx1 = u1 * guiW;
            float gyTop = (1.0f - v1) * guiH;
            float gyBot = (1.0f - v0) * guiH;

            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            bb.addVertex(gx0, gyBot, 0.0f).setUv(u0, v0);
            bb.addVertex(gx1, gyBot, 0.0f).setUv(u1, v0);
            bb.addVertex(gx1, gyTop, 0.0f).setUv(u1, v1);
            bb.addVertex(gx0, gyTop, 0.0f).setUv(u0, v1);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void renderSingleVortex(
            Minecraft mc,
            ShaderInstance shader,
            net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity vortex,
            float pt,
            int fbW,
            int fbH,
            Matrix4f invProj,
            boolean highQuality,
            boolean lunarOn,
            int atlasTex,
            float timeSec
    ) {
        float curRadius = vortex.getInterpolatedRadius(pt);
        if (curRadius <= 0.08f) return;

        Vec3 bhWorld = getInterpolatedEntityPos(vortex, pt);
        Vec3 relWorld = bhWorld.subtract(capturedCamPos);
        double camDist = relWorld.length();

        // Scale Schwarzschild shadow radius proportionally to the planetary radius (at 5.0 -> 3.1b event horizon,
        // with the full relativistic accretion disk sweeping out to ~9b radius!)
        float shadowR = Math.max(0.22f, curRadius * 0.62f);
        float rs = Math.max(0.01f, shadowR / SingularityEntity.B_CRIT);
        float diskOuterRs = SingularityEntity.DEFAULT_DISK_OUTER_RS;
        float localDistortRs = SingularityEntity.DEFAULT_LOCAL_DISTORT_RS;

        float boundWorld = rs * Math.max(diskOuterRs * 3.8f, 22.0f);
        Vector4f bhView = new Vector4f((float) relWorld.x, (float) relWorld.y, (float) relWorld.z, 1.0f);
        capturedWorldToView.transform(bhView);

        if (camDist > boundWorld && bhView.z > boundWorld) {
            return;
        }

        float x0, y0, x1, y1;
        if (camDist <= boundWorld * 1.12) {
            x0 = -1.0f; y0 = -1.0f; x1 = 1.0f; y1 = 1.0f;
        } else {
            float[] ndcRect = projectSphereBounds(bhView.x, bhView.y, bhView.z, boundWorld, capturedProjMat);
            if (ndcRect == null) return;
            x0 = Mth.clamp(ndcRect[0], -1.0f, 1.0f);
            y0 = Mth.clamp(ndcRect[1], -1.0f, 1.0f);
            x1 = Mth.clamp(ndcRect[2], -1.0f, 1.0f);
            y1 = Mth.clamp(ndcRect[3], -1.0f, 1.0f);
            if ((x1 - x0) < 0.002f || (y1 - y0) < 0.002f) return;
        }

        float visFade = 1.0f;
        if (!depthCopyCaptured && camDist > shadowR * 1.2) {
            visFade = computeLineOfSightVisibility(mc, capturedCamPos, bhWorld, shadowR * 0.75f);
            if (visFade <= 0.01f) return;
        }

        GlStateManager._bindTexture(screenCopyTex);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, fbW, fbH);

        // Gently precessing tilted accretion disk orientation matching SingularityEntity
        float tiltX = (float) Math.toRadians(14.0f + Mth.sin(timeSec * 0.45f) * 3.0f);
        float tiltZ = (float) Math.toRadians(8.0f + Mth.cos(timeSec * 0.35f) * 3.0f);
        Quaternionf diskQ = new Quaternionf().rotateX(tiltX).rotateZ(tiltZ);
        Quaternionf invDiskQ = new Quaternionf(diskQ).conjugate();

        Matrix4f bhFromView = new Matrix4f()
                .scale(1.0f / rs)
                .rotate(invDiskQ)
                .translate((float) -relWorld.x, (float) -relWorld.y, (float) -relWorld.z)
                .rotate(capturedCamRot);
        Matrix4f viewFromBh = new Matrix4f(bhFromView).invert();

        int dummy = SingularityShaderHolder.getDummyTexId();
        boolean useDepth = depthCopyCaptured && SingularityShaderHolder.hasSharedDepth();
        shader.setSampler("SceneColor", screenCopyTex);
        shader.setSampler("SceneDepth", useDepth ? SingularityShaderHolder.getSharedDepthTexId() : dummy);
        shader.setSampler("SkyAtlas", atlasTex);
        shader.setSampler("DhDepth", dummy);

        SingularityShaderHolder.setMat4(shader, "InvProj", invProj);
        SingularityShaderHolder.setMat4(shader, "Proj", capturedProjMat);
        SingularityShaderHolder.setMat4(shader, "BhFromView", bhFromView);
        SingularityShaderHolder.setMat4(shader, "ViewFromBh", viewFromBh);
        SingularityShaderHolder.setMat4(shader, "ViewToWorld", capturedViewToWorld);

        SingularityShaderHolder.setVec4(shader, "ModeParams",
                2.0f,
                highQuality ? 1.0f : 0.0f,
                lunarOn ? 1.0f : 0.0f,
                1.0f // Full gravitational lensing!
        );
        SingularityShaderHolder.setVec4(shader, "DiskParams",
                2.9f,
                diskOuterRs,
                localDistortRs,
                timeSec
        );
        SingularityShaderHolder.setVec4(shader, "FxParams",
                0.0f,
                useDepth ? 1.0f : 0.0f,
                visFade,
                0.0f
        );
        SingularityShaderHolder.setVec4(shader, "PatchParams", 0.0f, 0.0f, 0.0f, 0.0f);
        SingularityShaderHolder.setVec4(shader, "SkyParams", 1.0f, 0.0f, 0.0f, 0.0f);

        // Relativistic shockwave ripple on impact AND climactic Hawking collapse flash on disappearance!
        float holeMorph = 0.0f;
        float shockR = 0.0f;
        float flashBoost = 0.0f;
        if (vortex.getState() == net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity.STATE_DETONATING) {
            float detT = Mth.clamp((vortex.getStateAge() + pt) / 10.0f, 0.0f, 1.0f);
            shockR = detT * 14.0f;
            flashBoost = (1.0f - detT) * 0.55f;
        } else if (vortex.getState() == net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity.STATE_PERSISTING) {
            float sp = vortex.getInterpolatedShatterProgress(pt);
            if (sp > 0.005f) {
                if (sp < 0.50f) {
                    // Stage 1: Violent instability & Hawking brightening as singularity compresses
                    float imp = sp / 0.50f;
                    holeMorph = imp * imp * 0.78f;
                    flashBoost = imp * 0.85f;
                } else {
                    // Stage 2: Hawking flash burst & massive expanding relativistic lensing shockwave!
                    float burst = (sp - 0.50f) / 0.50f;
                    float eased = 1.0f - (1.0f - burst) * (1.0f - burst);
                    holeMorph = 1.0f;
                    shockR = eased * 28.0f;
                    flashBoost = (1.0f - burst) * 1.45f;
                }
            }
        }
        SingularityShaderHolder.setVec4(shader, "MorphParams", holeMorph, 1.0f, shockR, flashBoost);

        // Match your signature Singularity black hole accretion colors!
        int rc = SingularityEntity.DEFAULT_RING_COLOR;
        int ic = SingularityEntity.DEFAULT_INNER_COLOR;
        int oc = SingularityEntity.DEFAULT_OUTER_COLOR;
        SingularityShaderHolder.setVec3(shader, "RingColor",
                ((rc >> 16) & 0xFF) / 255.0f, ((rc >> 8) & 0xFF) / 255.0f, (rc & 0xFF) / 255.0f);
        SingularityShaderHolder.setVec3(shader, "InnerColor",
                ((ic >> 16) & 0xFF) / 255.0f, ((ic >> 8) & 0xFF) / 255.0f, (ic & 0xFF) / 255.0f);
        SingularityShaderHolder.setVec3(shader, "OuterColor",
                ((oc >> 16) & 0xFF) / 255.0f, ((oc >> 8) & 0xFF) / 255.0f, (oc & 0xFF) / 255.0f);
        uploadSkyFallbackColors(mc, shader, pt, lunarOn);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();

        if (highQuality) {
            SingularityShaderHolder.drawNdcQuad(shader, x0, y0, x1, y1);
        } else {
            int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int[] prevViewport = new int[4];
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);

            try {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, lowResFbo);
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                        GL11.GL_TEXTURE_2D, lowResTex, 0);
                GL11.glViewport(0, 0, lowResW, lowResH);
                SingularityShaderHolder.drawNdcQuad(shader, x0, y0, x1, y1);
            } finally {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevDrawFbo);
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevReadFbo);
                GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
            }

            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, lowResTex);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

            int guiW = mc.getWindow().getGuiScaledWidth();
            int guiH = mc.getWindow().getGuiScaledHeight();
            float u0 = x0 * 0.5f + 0.5f;
            float u1 = x1 * 0.5f + 0.5f;
            float v0 = y0 * 0.5f + 0.5f;
            float v1 = y1 * 0.5f + 0.5f;

            float gx0 = u0 * guiW;
            float gx1 = u1 * guiW;
            float gyTop = (1.0f - v1) * guiH;
            float gyBot = (1.0f - v0) * guiH;

            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            bb.addVertex(gx0, gyBot, 0.0f).setUv(u0, v0);
            bb.addVertex(gx1, gyBot, 0.0f).setUv(u1, v0);
            bb.addVertex(gx1, gyTop, 0.0f).setUv(u1, v1);
            bb.addVertex(gx0, gyTop, 0.0f).setUv(u0, v1);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static Vec3 getInterpolatedEntityPos(Entity e, float pt) {
        return new Vec3(
                Mth.lerp(pt, e.xo, e.getX()),
                Mth.lerp(pt, e.yo, e.getY()),
                Mth.lerp(pt, e.zo, e.getZ())
        );
    }

    // =========================================================================
    // Helpers
    // =========================================================================
    private static Vec3 getInterpolatedPos(SingularityEntity s, float pt) {
        return new Vec3(
                Mth.lerp(pt, s.xo, s.getX()),
                Mth.lerp(pt, s.yo, s.getY()),
                Mth.lerp(pt, s.zo, s.getZ())
        );
    }

    /**
     * Projects a view-space bounding sphere onto an NDC rectangle {@code [x0, y0, x1, y1]}.
     */
    private static float[] projectSphereBounds(float vx, float vy, float vz, float r, Matrix4f proj) {
        float distSq = vx * vx + vy * vy + vz * vz;
        if (distSq <= r * r * 1.05f) {
            return new float[]{-1.0f, -1.0f, 1.0f, 1.0f};
        }
        // Conservative projection of the 8 corners of the view-space AABB around the sphere
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        boolean anyInFront = false;

        Vector4f c = new Vector4f();
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dy = -1; dy <= 1; dy += 2) {
                for (int dz = -1; dz <= 1; dz += 2) {
                    float cz = Math.min(-0.08f, vz + dz * r);
                    if (vz + dz * r < -0.05f) anyInFront = true;
                    c.set(vx + dx * r, vy + dy * r, cz, 1.0f);
                    proj.transform(c);
                    if (c.w > 1e-4f) {
                        float nx = c.x / c.w;
                        float ny = c.y / c.w;
                        if (nx < minX) minX = nx;
                        if (nx > maxX) maxX = nx;
                        if (ny < minY) minY = ny;
                        if (ny > maxY) maxY = ny;
                    }
                }
            }
        }
        if (!anyInFront || minX > maxX || minY > maxY) return null;
        return new float[]{minX, minY, maxX, maxY};
    }

    /**
     * Multi-point 3D block line-of-sight check used only as fallback if Iris clears the main depth buffer.
     */
    private static float computeLineOfSightVisibility(Minecraft mc, Vec3 cam, Vec3 center, float sampleR) {
        if (mc.level == null) return 1.0f;
        Vec3[] offsets = {
                Vec3.ZERO,
                new Vec3(sampleR, 0, 0),
                new Vec3(-sampleR, 0, 0),
                new Vec3(0, sampleR, 0),
                new Vec3(0, -sampleR, 0),
                new Vec3(0, 0, sampleR),
                new Vec3(0, 0, -sampleR)
        };
        int visible = 0;
        for (Vec3 off : offsets) {
            Vec3 target = center.add(off);
            BlockHitResult hit = mc.level.clip(new ClipContext(
                    cam, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.MISS) {
                visible++;
            }
        }
        return (float) visible / offsets.length;
    }

    private static void drawBlackOverlay(float alpha) {
        Minecraft mc = Minecraft.getInstance();
        int guiW = mc.getWindow().getGuiScaledWidth();
        int guiH = mc.getWindow().getGuiScaledHeight();

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        int a = Mth.clamp((int) (alpha * 255.0f), 0, 255);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(0, guiH, 0).setColor(0, 0, 0, a);
        bb.addVertex(guiW, guiH, 0).setColor(0, 0, 0, a);
        bb.addVertex(guiW, 0, 0).setColor(0, 0, 0, a);
        bb.addVertex(0, 0, 0).setColor(0, 0, 0, a);
        BufferUploader.drawWithShader(bb.buildOrThrow());

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static void uploadEntityColors(ShaderInstance shader, SingularityEntity e) {
        int r = e.getRingColor();
        int i = e.getInnerColor();
        int o = e.getOuterColor();
        SingularityShaderHolder.setVec3(shader, "RingColor",
                ((r >> 16) & 0xFF) / 255.0f, ((r >> 8) & 0xFF) / 255.0f, (r & 0xFF) / 255.0f);
        SingularityShaderHolder.setVec3(shader, "InnerColor",
                ((i >> 16) & 0xFF) / 255.0f, ((i >> 8) & 0xFF) / 255.0f, (i & 0xFF) / 255.0f);
        SingularityShaderHolder.setVec3(shader, "OuterColor",
                ((o >> 16) & 0xFF) / 255.0f, ((o >> 8) & 0xFF) / 255.0f, (o & 0xFF) / 255.0f);
    }

    private static void uploadSkyFallbackColors(Minecraft mc, ShaderInstance shader, float pt, boolean lunarOn) {
        if (lunarOn || mc.level == null) {
            SingularityShaderHolder.setVec3(shader, "SkyTop", 0.0f, 0.0f, 0.0f);
            SingularityShaderHolder.setVec3(shader, "SkyHorizon", 0.0f, 0.0f, 0.0f);
        } else {
            Vec3 sky = mc.level.getSkyColor(capturedCamPos, pt);
            float sr = (float) sky.x, sg = (float) sky.y, sb = (float) sky.z;
            SingularityShaderHolder.setVec3(shader, "SkyTop", sr * 0.85f, sg * 0.90f, sb * 1.05f);
            SingularityShaderHolder.setVec3(shader, "SkyHorizon",
                    Math.min(1.0f, sr * 1.15f + 0.05f),
                    Math.min(1.0f, sg * 1.12f + 0.05f),
                    Math.min(1.0f, sb * 1.08f + 0.07f));
        }
    }

    private static void ensureScreenCopyTexture(int w, int h) {
        if (screenCopyTex == -1) screenCopyTex = TextureUtil.generateTextureId();
        if (screenCopyW != w || screenCopyH != h) {
            screenCopyW = w;
            screenCopyH = h;
            GlStateManager._bindTexture(screenCopyTex);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
    }

    private static void ensureLowResTarget(int w, int h) {
        if (lowResTex == -1) lowResTex = TextureUtil.generateTextureId();
        if (lowResFbo == -1) lowResFbo = GL30.glGenFramebuffers();
        if (lowResW != w || lowResH != h) {
            lowResW = w;
            lowResH = h;
            GlStateManager._bindTexture(lowResTex);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
    }
}
