package net.ganyusbathwater.oririmod.client.render.singularity;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.world.haze.DistantHorizonsFogCompat;
import net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxState;
import net.ganyusbathwater.oririmod.config.OririClientConfig;
import net.ganyusbathwater.oririmod.util.ShaderDetector;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/**
 * Renders the gigantic Sky Mode Singularity black hole (doubled size, horizon-aligned disk).
 *
 * <p>Architecture:</p>
 * <ul>
 *     <li><b>Vanilla + Lunar Skybox ON:</b> Captures the Lunar Skybox once into {@code SkyAtlas},
 *         bakes the ray-traced black hole + lensed lunar cosmos at ~20 Hz into a 1024x768 (HIGH) or
 *         512x384 (LOW) texture, and draws a single curved spherical-cap dome patch inside {@code renderSky}.</li>
 *     <li><b>Vanilla + Vanilla Sky:</b> Copies the just-drawn vanilla sky framebuffer in {@code renderSky}
 *         and bends the live sky directly on screen with sky-gradient fallback off-screen.</li>
 *     <li><b>Complementary Shaders (+ Euphoria Patches) / Iris:</b> Executes in {@code GameRendererMixin}
 *         immediately AFTER {@code LevelRenderer.renderLevel} returns (after Iris {@code finalizeLevelRendering()}
 *         has finished all deferred/composite/final sky &amp; cloud passes, and BEFORE {@code GroundHazeRenderer}
 *         and GUI). Copies the final shader-lit frame + format-matched 3D scene depth (plus Distant Horizons depth
 *         if present), preserves every terrain/water/entity pixel untouched ({@code depth < 0.9999}), and draws the
 *         gigantic horizon black hole onto sky pixels ({@code depth >= 0.9999})—bending Complementary/Euphoria's own
 *         sky/clouds/stars (or the Lunar Skybox atlas when Lunar Skybox is ON)!</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class SkySingularityRenderer {

    // Widened curved spherical-cap sky patch (250° horizontal x 164° vertical) to fit doubled size cleanly
    private static final float HALF_YAW_RAD = (float) Math.toRadians(125.0);
    private static final float HALF_PITCH_RAD = (float) Math.toRadians(82.0);
    private static final float PATCH_RADIUS = 88.0f; // Inside LunarSkyboxRenderer's 90.0f cosmos sphere
    private static final int PATCH_SEGMENTS_X = 24;
    private static final int PATCH_SEGMENTS_Y = 16;

    private static final int HIGH_BAKE_W = 1024;
    private static final int HIGH_BAKE_H = 768;
    private static final int LOW_BAKE_W = 512;
    private static final int LOW_BAKE_H = 384;
    private static final long BAKE_INTERVAL_NS = 50_000_000L; // 20 Hz animation refresh

    private static VertexBuffer patchBuffer = null;
    private static boolean patchBufferBuilt = false;

    private static int bakeFbo = -1;
    private static int bakeTex = -1;
    private static int bakeW = -1;
    private static int bakeH = -1;
    private static long lastBakeTimeNs = 0L;
    private static boolean lastBakeWasLunar = false;
    private static boolean lastBakeWasHigh = true;

    // Screen color copy texture for Vanilla Sky Direct Mode & Complementary/Iris Post-World Mode
    private static int skyCopyTex = -1;
    private static int skyCopyW = -1;
    private static int skyCopyH = -1;

    // Captured camera matrices from AFTER_LEVEL for Post-World Complementary/Iris pass
    private static final Matrix4f LAST_MODEL_VIEW = new Matrix4f();
    private static final Matrix4f LAST_PROJECTION = new Matrix4f();
    private static boolean hasPostWorldMatrices = false;

    private SkySingularityRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            if (SkySingularityState.isEnabled() && ShaderDetector.isShaderActive()) {
                LAST_MODEL_VIEW.set(event.getModelViewMatrix());
                LAST_PROJECTION.set(event.getProjectionMatrix());
                hasPostWorldMatrices = true;
            } else {
                hasPostWorldMatrices = false;
            }
        }
    }

    public static void invalidateBake() {
        lastBakeTimeNs = 0L;
    }

    public static void invalidatePatchMesh() {
        patchBufferBuilt = false;
        if (patchBuffer != null) {
            patchBuffer.close();
            patchBuffer = null;
        }
    }

    public static void releaseResources() {
        invalidatePatchMesh();
        if (bakeFbo != -1) {
            GL30.glDeleteFramebuffers(bakeFbo);
            bakeFbo = -1;
        }
        if (bakeTex != -1) {
            TextureUtil.releaseTextureId(bakeTex);
            bakeTex = -1;
        }
        if (skyCopyTex != -1) {
            TextureUtil.releaseTextureId(skyCopyTex);
            skyCopyTex = -1;
        }
        bakeW = bakeH = -1;
        skyCopyW = skyCopyH = -1;
        lastBakeTimeNs = 0L;
    }

    /**
     * Vanilla (non-shaderpack) Sky Mode entry point called from {@code LevelRendererMixin}.
     */
    public static void renderInSky(PoseStack poseStack, Matrix4f projectionMatrix, float partialTick) {
        if (!SkySingularityState.isEnabled()) return;
        if (ShaderDetector.isShaderActive()) return; // Handled cleanly post-world for Iris/Complementary!

        ShaderInstance shader = SingularityShaderHolder.getShader();
        if (shader == null) return;

        // Always bend the LIVE native-resolution sky (Lunar Skybox or Vanilla sky) directly on screen,
        // using the 512px SkyAtlas strictly as off-screen fallback so twinkling stars & rotating Earth stay crisp!
        boolean lunarOn = LunarSkyboxState.isEnabled();
        renderDirectSkyPass(shader, poseStack.last().pose(), projectionMatrix, partialTick, false, lunarOn);
    }

    /**
     * Iris / Complementary Shaders (+ Euphoria Patches) post-world entry point called from
     * {@code GameRendererMixin} immediately after {@code LevelRenderer.renderLevel} returns.
     *
     * <p>Runs after Complementary's deferred, composite, cloud, aurora, bloom, and final passes have
     * completed, using the exact 3D scene depth buffer so all terrain, trees, water, entities, and
     * Distant Horizons chunks occlude the gigantic horizon black hole pixel-for-pixel.</p>
     */
    public static void renderPostWorld(DeltaTracker deltaTracker) {
        if (!SkySingularityState.isEnabled()) return;
        if (!ShaderDetector.isShaderActive()) return;
        if (!hasPostWorldMatrices) return;

        ShaderInstance shader = SingularityShaderHolder.getShader();
        if (shader == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        RenderTarget mainTarget = mc.getMainRenderTarget();
        if (!SingularityShaderHolder.copyMainDepthBuffer(mainTarget)) {
            return;
        }
        mainTarget.bindWrite(false);

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        boolean lunarOn = LunarSkyboxState.isEnabled();
        renderDirectSkyPass(shader, LAST_MODEL_VIEW, LAST_PROJECTION, partialTick, true, lunarOn);
    }

    // =========================================================================
    // Path A: Baked Curved Sky Patch (Vanilla + Lunar Skybox ON)
    // =========================================================================
    private static void renderBakedPatch(
            ShaderInstance shader,
            PoseStack poseStack,
            Matrix4f projectionMatrix,
            float partialTick
    ) {
        boolean highQuality = OririClientConfig.isSingularityHighQuality();
        int targetW = highQuality ? HIGH_BAKE_W : LOW_BAKE_W;
        int targetH = highQuality ? HIGH_BAKE_H : LOW_BAKE_H;

        ensureBakeTarget(targetW, targetH);
        ensurePatchBufferBuilt();

        int atlasTex = SingularityShaderHolder.ensureLunarSkyAtlas(partialTick);

        long now = System.nanoTime();
        boolean stateChanged = SkySingularityState.consumeDirty()
                || SkySingularityState.isTransitioning()
                || !lastBakeWasLunar
                || (highQuality != lastBakeWasHigh);

        if (stateChanged || (now - lastBakeTimeNs) >= BAKE_INTERVAL_NS) {
            bakePatchTexture(shader, targetW, targetH, highQuality, atlasTex, partialTick);
            lastBakeTimeNs = now;
            lastBakeWasLunar = true;
            lastBakeWasHigh = highQuality;
        }

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, bakeTex);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        patchBuffer.bind();
        patchBuffer.drawWithShader(poseStack.last().pose(), projectionMatrix, RenderSystem.getShader());
        VertexBuffer.unbind();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void ensureBakeTarget(int w, int h) {
        if (bakeTex != -1 && bakeW == w && bakeH == h) return;

        if (bakeTex == -1) {
            bakeTex = TextureUtil.generateTextureId();
        }
        GlStateManager._bindTexture(bakeTex);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);

        if (bakeFbo == -1) {
            bakeFbo = GL30.glGenFramebuffers();
        }
        bakeW = w;
        bakeH = h;
    }

    private static void bakePatchTexture(
            ShaderInstance shader,
            int w,
            int h,
            boolean highQuality,
            int atlasTex,
            float partialTick
    ) {
        int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] prevViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);

        try {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bakeFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, bakeTex, 0);

            if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
                OririMod.LOGGER.warn("[OririMod] SkySingularity bake FBO incomplete.");
                return;
            }

            GL11.glViewport(0, 0, w, h);
            GL11.glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();

            Matrix4f patchToWorld = buildPatchToWorldMatrix();

            int dummy = SingularityShaderHolder.getDummyTexId();
            shader.setSampler("SceneColor", dummy);
            shader.setSampler("SceneDepth", dummy);
            shader.setSampler("SkyAtlas", atlasTex);
            shader.setSampler("DhDepth", dummy);

            Matrix4f identity = new Matrix4f();
            SingularityShaderHolder.setMat4(shader, "InvProj", identity);
            SingularityShaderHolder.setMat4(shader, "Proj", identity);
            SingularityShaderHolder.setMat4(shader, "BhFromView", identity);
            SingularityShaderHolder.setMat4(shader, "ViewFromBh", identity);
            SingularityShaderHolder.setMat4(shader, "ViewToWorld", patchToWorld);

            SingularityShaderHolder.setVec4(shader, "ModeParams",
                    0.0f,
                    highQuality ? 1.0f : 0.0f,
                    1.0f,
                    SkySingularityState.isFullLensing() ? 1.0f : 0.0f
            );
            float timeSec = SingularityShaderHolder.getTimeSeconds();
            var morph = SkySingularityState.sampleTransition(timeSec);

            SingularityShaderHolder.setVec4(shader, "DiskParams",
                    SkySingularityState.getDiskInnerRs(),
                    SkySingularityState.getDiskOuterRs(),
                    SkySingularityState.getLocalDistortRadiusRs(),
                    timeSec
            );
            SingularityShaderHolder.setVec4(shader, "FxParams",
                    SkySingularityState.isGapProbeEnabled() ? 1.0f : 0.0f,
                    0.0f,
                    1.0f,
                    0.0f
            );
            SingularityShaderHolder.setVec4(shader, "PatchParams",
                    HALF_YAW_RAD,
                    HALF_PITCH_RAD,
                    SkySingularityState.getBhDistRs(),
                    SkySingularityState.getDiskTiltRadians()
            );
            SingularityShaderHolder.setVec4(shader, "SkyParams",
                    SkySingularityState.getAngularScale(),
                    0.0f,
                    SkySingularityState.getSkyDyeStrength(),
                    0.0f
            );
            SingularityShaderHolder.setVec4(shader, "MorphParams",
                    morph.holeMorph(),
                    morph.collapseScale(),
                    morph.shockwaveRadius(),
                    morph.flashBoost()
            );

            uploadColorsAndSkyGradient(shader, partialTick, true);

            SingularityShaderHolder.drawNdcQuad(shader, -1.0f, -1.0f, 1.0f, 1.0f);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
        }
    }

    // =========================================================================
    // Path B: Direct Screen-Space Sky Pass (Vanilla Sky OR Post-World Complementary/Iris)
    // =========================================================================
    private static void renderDirectSkyPass(
            ShaderInstance shader,
            Matrix4f modelViewMatrix,
            Matrix4f projectionMatrix,
            float partialTick,
            boolean useSceneDepth,
            boolean useLunarAtlas
    ) {
        Minecraft mc = Minecraft.getInstance();
        int fbW = mc.getMainRenderTarget().width;
        int fbH = mc.getMainRenderTarget().height;
        if (fbW <= 0 || fbH <= 0) return;

        // Extract pure camera rotation (View <- World) and its inverse (World <- View)
        Matrix4f worldToView = new Matrix4f(modelViewMatrix);
        worldToView.setTranslation(0.0f, 0.0f, 0.0f);
        Matrix4f viewToWorld = new Matrix4f(worldToView).invert();

        // Patch space has -Z = BH_DIR, +X = right, +Y = up
        Matrix4f patchToWorld = buildPatchToWorldMatrix();
        Matrix4f worldToPatch = new Matrix4f(patchToWorld).invert();

        // BhFromView = Patch <- View, ViewFromBh = View <- Patch
        Matrix4f patchFromView = new Matrix4f(worldToPatch).mul(viewToWorld);
        Matrix4f viewFromPatch = new Matrix4f(worldToView).mul(patchToWorld);
        Matrix4f invProj = new Matrix4f(projectionMatrix).invert();

        // Copy the current finished framebuffer color (vanilla sky OR Complementary+Euphoria final frame!)
        ensureSkyCopyTexture(fbW, fbH);
        GlStateManager._bindTexture(skyCopyTex);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, fbW, fbH);

        int dummy = SingularityShaderHolder.getDummyTexId();
        int atlasTex = useLunarAtlas ? SingularityShaderHolder.ensureLunarSkyAtlas(partialTick) : dummy;
        boolean hasDepth = useSceneDepth && SingularityShaderHolder.hasSharedDepth();
        boolean hasDhDepth = hasDepth && DistantHorizonsFogCompat.hasValidDhDepth();

        shader.setSampler("SceneColor", skyCopyTex);
        shader.setSampler("SceneDepth", hasDepth ? SingularityShaderHolder.getSharedDepthTexId() : dummy);
        shader.setSampler("SkyAtlas", atlasTex);
        shader.setSampler("DhDepth", hasDhDepth ? DistantHorizonsFogCompat.getDhDepthTextureId() : dummy);

        SingularityShaderHolder.setMat4(shader, "InvProj", invProj);
        SingularityShaderHolder.setMat4(shader, "Proj", projectionMatrix);
        SingularityShaderHolder.setMat4(shader, "BhFromView", patchFromView);
        SingularityShaderHolder.setMat4(shader, "ViewFromBh", viewFromPatch);
        SingularityShaderHolder.setMat4(shader, "ViewToWorld", viewToWorld);

        boolean highQuality = OririClientConfig.isSingularityHighQuality();
        SingularityShaderHolder.setVec4(shader, "ModeParams",
                1.0f,
                highQuality ? 1.0f : 0.0f,
                useLunarAtlas ? 1.0f : 0.0f,
                SkySingularityState.isFullLensing() ? 1.0f : 0.0f
        );
        float timeSec = SingularityShaderHolder.getTimeSeconds();
        var morph = SkySingularityState.sampleTransition(timeSec);

        SingularityShaderHolder.setVec4(shader, "DiskParams",
                SkySingularityState.getDiskInnerRs(),
                SkySingularityState.getDiskOuterRs(),
                SkySingularityState.getLocalDistortRadiusRs(),
                timeSec
        );
        SingularityShaderHolder.setVec4(shader, "FxParams",
                SkySingularityState.isGapProbeEnabled() ? 1.0f : 0.0f,
                hasDepth ? 1.0f : 0.0f,
                1.0f,
                0.0f
        );
        SingularityShaderHolder.setVec4(shader, "PatchParams",
                HALF_YAW_RAD,
                HALF_PITCH_RAD,
                SkySingularityState.getBhDistRs(),
                SkySingularityState.getDiskTiltRadians()
        );
        SingularityShaderHolder.setVec4(shader, "SkyParams",
                SkySingularityState.getAngularScale(),
                hasDhDepth ? 1.0f : 0.0f,
                SkySingularityState.getSkyDyeStrength(),
                0.0f
        );
        SingularityShaderHolder.setVec4(shader, "MorphParams",
                morph.holeMorph(),
                morph.collapseScale(),
                morph.shockwaveRadius(),
                morph.flashBoost()
        );

        uploadColorsAndSkyGradient(shader, partialTick, useLunarAtlas);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();

        SingularityShaderHolder.drawNdcQuad(shader, -1.0f, -1.0f, 1.0f, 1.0f);

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    // =========================================================================
    // Geometry & Texture Helpers
    // =========================================================================
    private static Matrix4f buildPatchToWorldMatrix() {
        Vector3f forward = SkySingularityState.getDirection(new Vector3f());
        Vector3f worldUp = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f right = new Vector3f(forward).cross(worldUp).normalize();
        Vector3f up = new Vector3f(right).cross(forward).normalize();

        return new Matrix4f(
                right.x, right.y, right.z, 0.0f,
                up.x, up.y, up.z, 0.0f,
                -forward.x, -forward.y, -forward.z, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f
        );
    }

    private static void ensurePatchBufferBuilt() {
        if (patchBufferBuilt && patchBuffer != null) return;
        if (patchBuffer != null) patchBuffer.close();

        Vector3f forward = SkySingularityState.getDirection(new Vector3f());
        Vector3f worldUp = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f right = new Vector3f(forward).cross(worldUp).normalize();
        Vector3f up = new Vector3f(right).cross(forward).normalize();

        BufferBuilder bb = Tesselator.getInstance().begin(
                VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX
        );

        Vector3f p00 = new Vector3f();
        Vector3f p10 = new Vector3f();
        Vector3f p11 = new Vector3f();
        Vector3f p01 = new Vector3f();

        for (int iy = 0; iy < PATCH_SEGMENTS_Y; iy++) {
            float v0 = (float) iy / PATCH_SEGMENTS_Y;
            float v1 = (float) (iy + 1) / PATCH_SEGMENTS_Y;
            float pitch0 = (v0 * 2.0f - 1.0f) * HALF_PITCH_RAD;
            float pitch1 = (v1 * 2.0f - 1.0f) * HALF_PITCH_RAD;

            for (int ix = 0; ix < PATCH_SEGMENTS_X; ix++) {
                float u0 = (float) ix / PATCH_SEGMENTS_X;
                float u1 = (float) (ix + 1) / PATCH_SEGMENTS_X;
                float yaw0 = (u0 * 2.0f - 1.0f) * HALF_YAW_RAD;
                float yaw1 = (u1 * 2.0f - 1.0f) * HALF_YAW_RAD;

                patchPoint(forward, right, up, yaw0, pitch0, p00);
                patchPoint(forward, right, up, yaw1, pitch0, p10);
                patchPoint(forward, right, up, yaw1, pitch1, p11);
                patchPoint(forward, right, up, yaw0, pitch1, p01);

                bb.addVertex(p00.x, p00.y, p00.z).setUv(u0, v0);
                bb.addVertex(p10.x, p10.y, p10.z).setUv(u1, v0);
                bb.addVertex(p11.x, p11.y, p11.z).setUv(u1, v1);
                bb.addVertex(p01.x, p01.y, p01.z).setUv(u0, v1);
            }
        }

        patchBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        patchBuffer.bind();
        patchBuffer.upload(bb.buildOrThrow());
        VertexBuffer.unbind();
        patchBufferBuilt = true;
    }

    private static void patchPoint(
            Vector3f forward, Vector3f right, Vector3f up,
            float yaw, float pitch, Vector3f dest
    ) {
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);
        float sy = (float) Math.sin(yaw);
        float cy = (float) Math.cos(yaw);

        float rx = sy * cp;
        float ry = sp;
        float rf = cy * cp;

        dest.set(
                (right.x * rx + up.x * ry + forward.x * rf) * PATCH_RADIUS,
                (right.y * rx + up.y * ry + forward.y * rf) * PATCH_RADIUS,
                (right.z * rx + up.z * ry + forward.z * rf) * PATCH_RADIUS
        );
    }

    private static void ensureSkyCopyTexture(int w, int h) {
        if (skyCopyTex == -1) {
            skyCopyTex = TextureUtil.generateTextureId();
        }
        if (skyCopyW != w || skyCopyH != h) {
            skyCopyW = w;
            skyCopyH = h;
            GlStateManager._bindTexture(skyCopyTex);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
    }

    private static void uploadColorsAndSkyGradient(ShaderInstance shader, float partialTick, boolean lunarOn) {
        SingularityShaderHolder.setVec3(shader, "RingColor",
                SkySingularityState.getRingR(), SkySingularityState.getRingG(), SkySingularityState.getRingB());
        SingularityShaderHolder.setVec3(shader, "InnerColor",
                SkySingularityState.getInnerR(), SkySingularityState.getInnerG(), SkySingularityState.getInnerB());
        SingularityShaderHolder.setVec3(shader, "OuterColor",
                SkySingularityState.getOuterR(), SkySingularityState.getOuterG(), SkySingularityState.getOuterB());

        if (lunarOn) {
            SingularityShaderHolder.setVec3(shader, "SkyTop", 0.0f, 0.0f, 0.0f);
            SingularityShaderHolder.setVec3(shader, "SkyHorizon", 0.0f, 0.0f, 0.0f);
        } else {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.gameRenderer != null) {
                Vec3 sky = mc.level.getSkyColor(mc.gameRenderer.getMainCamera().getPosition(), partialTick);
                float sr = (float) sky.x;
                float sg = (float) sky.y;
                float sb = (float) sky.z;
                SingularityShaderHolder.setVec3(shader, "SkyTop", sr * 0.85f, sg * 0.90f, sb * 1.05f);
                SingularityShaderHolder.setVec3(shader, "SkyHorizon",
                        Math.min(1.0f, sr * 1.15f + 0.06f),
                        Math.min(1.0f, sg * 1.12f + 0.06f),
                        Math.min(1.0f, sb * 1.08f + 0.08f));
            } else {
                SingularityShaderHolder.setVec3(shader, "SkyTop", 0.05f, 0.08f, 0.16f);
                SingularityShaderHolder.setVec3(shader, "SkyHorizon", 0.18f, 0.24f, 0.36f);
            }
        }
    }
}
