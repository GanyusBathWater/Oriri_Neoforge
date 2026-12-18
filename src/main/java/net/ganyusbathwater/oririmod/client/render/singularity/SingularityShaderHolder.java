package net.ganyusbathwater.oririmod.client.render.singularity;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/**
 * Shared client GPU resource manager for the Singularity black hole renderer:
 * <ul>
 *     <li>Holds the compiled {@code oririmod:singularity} {@link ShaderInstance}.</li>
 *     <li>Manages the 1x1 fallback texture so unbound samplers never read garbage.</li>
 *     <li>Captures {@link LunarSkyboxRenderer} into a 3x2 2D cubemap atlas ({@code SkyAtlas}, 768x512)
 *         once on demand, giving both Sky Mode and Entity Mode full 360-degree lensed lunar sky
 *         with zero per-frame sky capture cost and full Iris/Oculus compatibility.</li>
 *     <li>Provides safe FBO state save/restore helpers that never clobber Iris's active FBO.</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class SingularityShaderHolder {

    public static final ResourceLocation SINGULARITY_SHADER_LOC =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "singularity");

    public static final int ATLAS_FACE_SIZE = 512;
    public static final int ATLAS_WIDTH = ATLAS_FACE_SIZE * 3;
    public static final int ATLAS_HEIGHT = ATLAS_FACE_SIZE * 2;

    @Nullable
    private static ShaderInstance singularityShader = null;

    private static int dummyTexId = -1;

    // 3x2 Cubemap Atlas FBO & Texture for Lunar Skybox lensing
    private static int skyAtlasFbo = -1;
    private static int skyAtlasTex = -1;
    private static boolean skyAtlasReady = false;

    // Shared OpenGL format-matched 3D scene depth copy (used by post-world Sky Mode & Entity Mode)
    private static int sharedDepthFbo = 0;
    private static int sharedDepthTex = 0;
    private static int sharedDepthW = 0;
    private static int sharedDepthH = 0;
    private static int sharedDepthSrcId = -1;
    private static boolean sharedDepthValid = false;
    private static boolean sharedDepthCapturedThisFrame = false;

    private static final long TIME_ORIGIN = System.nanoTime();

    private SingularityShaderHolder() {}

    public static void onShaderRegistered(ShaderInstance shader) {
        singularityShader = shader;
        invalidateSkyAtlas();
        OririMod.LOGGER.info("[OririMod] singularity shader registered successfully.");
    }

    @Nullable
    public static ShaderInstance getShader() {
        return singularityShader;
    }

    public static float getTimeSeconds() {
        return (System.nanoTime() - TIME_ORIGIN) / 1_000_000_000.0f;
    }

    public static int getDummyTexId() {
        if (dummyTexId == -1) {
            dummyTexId = TextureUtil.generateTextureId();
            GlStateManager._bindTexture(dummyTexId);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            ByteBuffer px = org.lwjgl.BufferUtils.createByteBuffer(4);
            px.put((byte) 0).put((byte) 0).put((byte) 0).put((byte) 255).flip();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 1, 1, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
        }
        return dummyTexId;
    }

    public static void invalidateSkyAtlas() {
        skyAtlasReady = false;
    }

    public static boolean isSkyAtlasReady() {
        return skyAtlasReady && skyAtlasTex != -1;
    }

    public static int getSkyAtlasTexId() {
        return isSkyAtlasReady() ? skyAtlasTex : getDummyTexId();
    }

    /**
     * Ensures the 3x2 Lunar Skybox cubemap atlas is captured.
     * Safe to call from any render stage: saves and restores the currently bound FBO and viewport
     * so Iris/Oculus active targets are never disturbed.
     */
    public static int ensureLunarSkyAtlas(float partialTick) {
        if (skyAtlasReady && skyAtlasTex != -1) {
            return skyAtlasTex;
        }

        if (skyAtlasTex == -1) {
            skyAtlasTex = TextureUtil.generateTextureId();
            GlStateManager._bindTexture(skyAtlasTex);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8,
                    ATLAS_WIDTH, ATLAS_HEIGHT, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }

        if (skyAtlasFbo == -1) {
            skyAtlasFbo = GL30.glGenFramebuffers();
        }

        int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] prevViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);

        try {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, skyAtlasFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, skyAtlasTex, 0);

            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                OririMod.LOGGER.warn("[OririMod] SkyAtlas FBO incomplete: 0x{}", Integer.toHexString(status));
                return getDummyTexId();
            }

            GL11.glViewport(0, 0, ATLAS_WIDTH, ATLAS_HEIGHT);
            GL11.glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

            Matrix4f faceProj = new Matrix4f().perspective((float) (Math.PI * 0.5), 1.0f, 0.05f, 500.0f);

            // 6 cubemap faces matching sampleSkyAtlas() in singularity.fsh exactly:
            // {col, row, fx, fy, fz, ux, uy, uz}
            float[][] faces = {
                    {0, 0,  1,  0,  0,  0,  1,  0}, // Face 0: +X
                    {1, 0, -1,  0,  0,  0,  1,  0}, // Face 1: -X
                    {2, 0,  0,  1,  0,  0,  0,  1}, // Face 2: +Y
                    {0, 1,  0, -1,  0,  0,  0, -1}, // Face 3: -Y
                    {1, 1,  0,  0,  1,  0,  1,  0}, // Face 4: +Z
                    {2, 1,  0,  0, -1,  0,  1,  0}  // Face 5: -Z
            };

            PoseStack facePose = new PoseStack();
            for (float[] f : faces) {
                int col = (int) f[0];
                int row = (int) f[1];
                GL11.glViewport(col * ATLAS_FACE_SIZE, row * ATLAS_FACE_SIZE, ATLAS_FACE_SIZE, ATLAS_FACE_SIZE);

                Matrix4f look = new Matrix4f().lookAt(
                        0.0f, 0.0f, 0.0f,
                        f[2], f[3], f[4],
                        f[5], f[6], f[7]
                );
                facePose.pushPose();
                facePose.last().pose().set(look);
                LunarSkyboxRenderer.render(facePose, faceProj, partialTick);
                facePose.popPose();
            }

            skyAtlasReady = true;
        } finally {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
        }

        return skyAtlasTex;
    }

    /**
     * Draws an NDC quad spanning {@code [x0..x1] x [y0..y1]} using the currently bound singularity shader.
     */
    public static void drawNdcQuad(ShaderInstance shader, float x0, float y0, float x1, float y1) {
        RenderSystem.setShader(() -> shader);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        bb.addVertex(x0, y0, 0.0f);
        bb.addVertex(x1, y0, 0.0f);
        bb.addVertex(x1, y1, 0.0f);
        bb.addVertex(x0, y1, 0.0f);
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    // -------------------------------------------------------------------------
    // Safe uniform setter helpers
    // -------------------------------------------------------------------------
    public static void setMat4(ShaderInstance s, String name, Matrix4f m) {
        var u = s.safeGetUniform(name);
        if (u != null) u.set(m);
    }

    public static void setVec4(ShaderInstance s, String name, float x, float y, float z, float w) {
        var u = s.safeGetUniform(name);
        if (u != null) u.set(x, y, z, w);
    }

    public static void setVec3(ShaderInstance s, String name, float x, float y, float z) {
        var u = s.safeGetUniform(name);
        if (u != null) u.set(x, y, z);
    }

    /**
     * Format-matched OpenGL depth blit from {@code mainTarget} into {@code sharedDepthTex}.
     * Automatically matches {@code GL_DEPTH24_STENCIL8}, {@code GL_DEPTH32F_STENCIL8},
     * {@code GL_DEPTH_COMPONENT32F}, or {@code GL_DEPTH_COMPONENT24} so {@code glBlitFramebuffer}
     * succeeds reliably under both Vanilla and Iris/Complementary Shaders.
     */
    public static boolean copyMainDepthBuffer(RenderTarget mainTarget) {
        int srcDepthTex = mainTarget.getDepthTextureId();
        int w = mainTarget.width;
        int h = mainTarget.height;
        if (srcDepthTex <= 0 || w <= 0 || h <= 0) {
            sharedDepthCapturedThisFrame = false;
            return false;
        }

        boolean needsAlloc = (sharedDepthFbo == 0 || sharedDepthTex == 0
                || w != sharedDepthW || h != sharedDepthH || srcDepthTex != sharedDepthSrcId);

        if (needsAlloc) {
            releaseSharedDepthCopy();

            int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, srcDepthTex);
            int internalFormat = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_INTERNAL_FORMAT);
            if (internalFormat == 0) {
                internalFormat = GL14.GL_DEPTH_COMPONENT24;
            }

            int pixelFormat;
            int pixelType;
            int attachment;
            if (internalFormat == GL30.GL_DEPTH24_STENCIL8) {
                pixelFormat = GL30.GL_DEPTH_STENCIL;
                pixelType = GL30.GL_UNSIGNED_INT_24_8;
                attachment = GL30.GL_DEPTH_STENCIL_ATTACHMENT;
            } else if (internalFormat == GL30.GL_DEPTH32F_STENCIL8) {
                pixelFormat = GL30.GL_DEPTH_STENCIL;
                pixelType = GL30.GL_FLOAT_32_UNSIGNED_INT_24_8_REV;
                attachment = GL30.GL_DEPTH_STENCIL_ATTACHMENT;
            } else {
                pixelFormat = GL11.GL_DEPTH_COMPONENT;
                pixelType = (internalFormat == GL30.GL_DEPTH_COMPONENT32F) ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_INT;
                attachment = GL30.GL_DEPTH_ATTACHMENT;
            }

            sharedDepthTex = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, sharedDepthTex);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, w, h, 0, pixelFormat, pixelType, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);

            int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            sharedDepthFbo = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, sharedDepthFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, sharedDepthTex, 0);
            GL11.glDrawBuffer(GL11.GL_NONE);
            GL11.glReadBuffer(GL11.GL_NONE);
            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);

            sharedDepthW = w;
            sharedDepthH = h;
            sharedDepthSrcId = srcDepthTex;
            sharedDepthValid = (status == GL30.GL_FRAMEBUFFER_COMPLETE);
            if (!sharedDepthValid) {
                OririMod.LOGGER.warn("[OririMod] Singularity depth copy FBO incomplete (status={}, fmt={}).",
                        status, internalFormat);
                releaseSharedDepthCopy();
                sharedDepthCapturedThisFrame = false;
                return false;
            }
        }

        if (!sharedDepthValid) {
            sharedDepthCapturedThisFrame = false;
            return false;
        }

        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainTarget.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sharedDepthFbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);

        sharedDepthCapturedThisFrame = true;
        return true;
    }

    public static boolean hasSharedDepth() {
        return sharedDepthCapturedThisFrame && sharedDepthValid && sharedDepthTex != 0;
    }

    public static int getSharedDepthTexId() {
        return hasSharedDepth() ? sharedDepthTex : getDummyTexId();
    }

    public static void clearSharedDepthFlag() {
        sharedDepthCapturedThisFrame = false;
    }

    private static void releaseSharedDepthCopy() {
        if (sharedDepthFbo != 0) {
            GL30.glDeleteFramebuffers(sharedDepthFbo);
            sharedDepthFbo = 0;
        }
        if (sharedDepthTex != 0) {
            GL11.glDeleteTextures(sharedDepthTex);
            sharedDepthTex = 0;
        }
        sharedDepthW = sharedDepthH = 0;
        sharedDepthSrcId = -1;
        sharedDepthValid = false;
        sharedDepthCapturedThisFrame = false;
    }

    /**
     * Releases all offscreen GPU objects (e.g. on resource reload or shutdown).
     */
    public static void releaseResources() {
        skyAtlasReady = false;
        releaseSharedDepthCopy();
        if (skyAtlasFbo != -1) {
            GL30.glDeleteFramebuffers(skyAtlasFbo);
            skyAtlasFbo = -1;
        }
        if (skyAtlasTex != -1) {
            TextureUtil.releaseTextureId(skyAtlasTex);
            skyAtlasTex = -1;
        }
        if (dummyTexId != -1) {
            TextureUtil.releaseTextureId(dummyTexId);
            dummyTexId = -1;
        }
    }
}
