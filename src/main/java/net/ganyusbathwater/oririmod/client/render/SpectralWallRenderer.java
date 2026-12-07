package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.entity.SpectralWallEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Renders the sweeping dark-cyan spectral wall seamlessly (no internal panel seams),
 * using scrolling spectral energy UVs and a glowing cyan hole frame.
 */
public class SpectralWallRenderer extends EntityRenderer<SpectralWallEntity> {

    private static final ResourceLocation ENERGY_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

    public SpectralWallRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SpectralWallEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);

        Direction facing = entity.getFacing();
        float width = entity.getWallWidth();
        float height = entity.getWallHeight();
        float halfW = width * 0.5F;

        float hx = entity.getHoleX();
        float hy = entity.getHoleY();
        float hw = entity.getHoleW();
        float hh = entity.getHoleH();

        int warmup = entity.getWarmupTicks();
        float fade = warmup > 0
                ? 0.35F + 0.65F * (1.0F - (float) warmup / SpectralWallEntity.MAX_WARMUP_TICKS)
                : 1.0F;

        float time = entity.tickCount + partialTicks;
        float uvScroll = time * 0.018F;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));

        Matrix4f mat = poseStack.last().pose();
        float zFront = 0.20F;
        float zBack = -0.20F;

        boolean ominous = entity.isOminous();

        // 1. Base seamless translucent wall (dark cyan normally, dark crimson-purple when Ominous)
        VertexConsumer baseVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        int r = ominous ? 125 : 0;
        int g = ominous ? 15 : 115;
        int b = ominous ? 55 : 155;
        int a = Math.round(145 * fade);
        drawSeamlessPanels(baseVc, mat, halfW, height, hx, hy, hw, hh, zFront, zBack, 0f, 0f, false, r, g, b, a);

        // 2. Flowing ghostly energy overlay with uniform world-space UVs
        VertexConsumer energyVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(ENERGY_TEX));
        int er = ominous ? 255 : 60;
        int eg = ominous ? 70 : 220;
        int eb = ominous ? 110 : 255;
        int ea = Math.round(115 * fade);
        drawSeamlessPanels(energyVc, mat, halfW, height, hx, hy, hw, hh, zFront + 0.01F, zBack - 0.01F,
                uvScroll, uvScroll * 0.5F, true, er, eg, eb, ea);

        // 3. Glowing frame around the hole
        float rim = 0.16F;
        float bz0 = -0.24F, bz1 = 0.24F;
        int br = ominous ? 255 : 130;
        int bg = ominous ? 110 : 248;
        int bb = ominous ? 140 : 255;
        int ba = 235;
        drawBox(baseVc, mat, -halfW + hx - rim, hy, bz0, -halfW + hx, hy + hh, bz1, br, bg, bb, ba);
        drawBox(baseVc, mat, -halfW + hx + hw, hy, bz0, -halfW + hx + hw + rim, hy + hh, bz1, br, bg, bb, ba);
        drawBox(baseVc, mat, -halfW + hx - rim, hy + hh, bz0, -halfW + hx + hw + rim, hy + hh + rim, bz1, br, bg, bb, ba);
        if (hy > 0) {
            drawBox(baseVc, mat, -halfW + hx - rim, hy - rim, bz0, -halfW + hx + hw + rim, hy, bz1, br, bg, bb, ba);
        }

        poseStack.popPose();
    }

    private static void drawSeamlessPanels(VertexConsumer vc, Matrix4f mat,
                                           float halfW, float height,
                                           float hx, float hy, float hw, float hh,
                                           float zFront, float zBack,
                                           float uScroll, float vScroll, boolean worldSpaceUv,
                                           int r, int g, int b, int a) {
        // Left
        if (hx > 0) {
            doubleFace(vc, mat, -halfW, 0, -halfW + hx, height, zFront, zBack, uScroll, vScroll, worldSpaceUv, r, g, b, a);
        }
        // Right
        if (hx + hw < halfW * 2.0F) {
            doubleFace(vc, mat, -halfW + hx + hw, 0, halfW, height, zFront, zBack, uScroll, vScroll, worldSpaceUv, r, g, b, a);
        }
        // Below hole
        if (hy > 0) {
            doubleFace(vc, mat, -halfW + hx, 0, -halfW + hx + hw, hy, zFront, zBack, uScroll, vScroll, worldSpaceUv, r, g, b, a);
        }
        // Above hole
        if (hy + hh < height) {
            doubleFace(vc, mat, -halfW + hx, hy + hh, -halfW + hx + hw, height, zFront, zBack, uScroll, vScroll, worldSpaceUv, r, g, b, a);
        }
    }

    private static void doubleFace(VertexConsumer vc, Matrix4f mat,
                                   float x0, float y0, float x1, float y1,
                                   float zFront, float zBack,
                                   float uScroll, float vScroll, boolean worldSpaceUv,
                                   int r, int g, int b, int a) {
        float scale = 0.25F;
        float u0 = worldSpaceUv ? x0 * scale + uScroll : 0.0F;
        float u1 = worldSpaceUv ? x1 * scale + uScroll : 1.0F;
        float v0 = worldSpaceUv ? y0 * scale + vScroll : 0.0F;
        float v1 = worldSpaceUv ? y1 * scale + vScroll : 1.0F;

        // Front (+Z)
        vc.addVertex(mat, x0, y0, zFront).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y0, zFront).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y1, zFront).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        vc.addVertex(mat, x0, y1, zFront).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        // Back (-Z)
        vc.addVertex(mat, x1, y0, zBack).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, -1);
        vc.addVertex(mat, x0, y0, zBack).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, -1);
        vc.addVertex(mat, x0, y1, zBack).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, -1);
        vc.addVertex(mat, x1, y1, zBack).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, -1);
    }

    private static void drawBox(VertexConsumer vc, Matrix4f mat,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                int r, int g, int b, int a) {
        quad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, r, g, b, a);
        quad(vc, mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, r, g, b, a);
        quad(vc, mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, r, g, b, a);
        quad(vc, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, r, g, b, a);
        quad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, r, g, b, a);
        quad(vc, mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, r, g, b, a);
    }

    private static void quad(VertexConsumer vc, Matrix4f mat,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float nx, float ny, float nz,
                             int r, int g, int b, int a) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(SpectralWallEntity entity) {
        return WHITE_TEX;
    }
}
