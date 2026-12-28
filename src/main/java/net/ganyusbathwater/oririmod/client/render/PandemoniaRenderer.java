package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniaEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders Pandemonia as a 4x4 Trial Chamber pillar spanning 4 vertical floors.
 * - SHIELDED layers show a 4x4 tuff/copper (or ominous obsidian/redstone) outer shell.
 * - EXPOSED layers shed their shell to reveal a spinning Pandemonius-style crystal.
 * - DESTROYED layers leave an open shattered gap.
 */
public class PandemoniaRenderer extends EntityRenderer<PandemoniaEntity> {

    private static final ResourceLocation CRYSTAL_BASE_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_base.png");
    private static final ResourceLocation CRYSTAL_MAIN_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_main.png");
    private static final ResourceLocation CRYSTAL_SYMBOLS_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_symbols.png");

    private static final RenderType BASE_RENDER_TYPE = RenderType.entityCutoutNoCull(CRYSTAL_BASE_TEX);
    private static final RenderType MAIN_RENDER_TYPE = RenderType.entityCutoutNoCull(CRYSTAL_MAIN_TEX);
    private static final RenderType SYMBOLS_RENDER_TYPE = RenderType.entityTranslucentEmissive(CRYSTAL_SYMBOLS_TEX);

    private static final BlockState[] SHELL_BLOCKS = new BlockState[]{
            Blocks.TUFF_BRICKS.defaultBlockState(),
            Blocks.OXIDIZED_COPPER.defaultBlockState(),
            Blocks.CHISELED_TUFF_BRICKS.defaultBlockState(),
            Blocks.WAXED_OXIDIZED_COPPER_GRATE.defaultBlockState()
    };

    private static final BlockState[] OMINOUS_SHELL_BLOCKS = new BlockState[]{
            Blocks.CRYING_OBSIDIAN.defaultBlockState(),
            Blocks.WAXED_OXIDIZED_COPPER_BULB.defaultBlockState(),
            Blocks.CHISELED_TUFF_BRICKS.defaultBlockState(),
            Blocks.REDSTONE_BLOCK.defaultBlockState()
    };

    private final ModelPart cube;
    private final ModelPart glass;

    public PandemoniaRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.6F;
        ModelPart root = context.bakeLayer(ModelLayers.END_CRYSTAL);
        this.glass = root.getChild("glass");
        this.cube = root.getChild("cube");
    }

    @Override
    public void render(PandemoniaEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);

        float time = entity.tickCount + partialTicks;
        boolean ominous = entity.isOminous();
        boolean godsTrial = entity.getMaxHealth() >= 140.0F;
        int pulseFlash = entity.getPulseFlashTicks();
        BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();
        BlockState[] palette = ominous ? OMINOUS_SHELL_BLOCKS : SHELL_BLOCKS;

        for (int layer = 0; layer < PandemoniaEntity.LAYER_COUNT; layer++) {
            int state = entity.getLayerState(layer);
            double centerY = PandemoniaEntity.LAYER_CENTER_Y_OFFSETS[layer];

            if (state == PandemoniaEntity.STATE_SHIELDED) {
                renderPillarShell(poseStack, buffer, blockRenderer, palette, packedLight, centerY, -1.5D, 4, layer, false);
            } else if (state == PandemoniaEntity.STATE_EXPOSED) {
                // Keep most of the shell intact with only a few staggered 1-block-tall openings
                // (never two vertically adjacent blocks broken) so players strike the core without thinking they can jump in.
                renderCrystalCore(poseStack, buffer, time, packedLight, ominous, godsTrial, pulseFlash, centerY);
                renderPillarShell(poseStack, buffer, blockRenderer, palette, packedLight, centerY, -1.5D, 4, layer, true);
            }

            if (pulseFlash > 0 && state != PandemoniaEntity.STATE_DESTROYED) {
                renderShockwaveTelegraph(poseStack, buffer, ominous, pulseFlash, partialTicks, time, layer * 9.0D + 0.08D);
            }

            // Render seamless 4x4 connector between floors (covers the 5 blocks between layers: 4..9, 13..18, 22..27)
            if (layer < PandemoniaEntity.LAYER_COUNT - 1) {
                double connectorStartY = centerY + 2.5D;
                renderPillarShell(poseStack, buffer, blockRenderer, palette, packedLight, connectorStartY, 0.0D, 5, layer + 10, false);
            } else {
                // 1-block cap on top of Layer 4
                renderPillarShell(poseStack, buffer, blockRenderer, palette, packedLight, centerY + 2.5D, 0.0D, 1, 99, false);
            }
        }
    }

    /**
     * Determines whether a perimeter shell block at (bx, hy, bz) is broken open on an EXPOSED layer.
     * Invariant: At most 1 block is ever broken in any (bx, bz) column (strictly never two blocks stacked vertically).
     * Corners always remain solid pillars; each of the 4 faces opens 2 staggered 1-block windows at hy=1 and hy=2.
     */
    private static boolean isExposedShellOpening(int bx, int hy, int bz, int layer) {
        boolean onXEdge = (bx == -2 || bx == 1);
        boolean onZEdge = (bz == -2 || bz == 1);
        // Never break corner columns
        if (onXEdge && onZEdge) {
            return false;
        }
        boolean flip = (layer & 1) != 0;
        if (onZEdge) {
            // North/South faces: inner columns are bx = -1 and bx = 0
            int targetHy = ((bx == -1) ^ flip) ? 1 : 2;
            return hy == targetHy;
        }
        if (onXEdge) {
            // West/East faces: inner columns are bz = -1 and bz = 0
            int targetHy = ((bz == -1) ^ flip) ? 2 : 1;
            return hy == targetHy;
        }
        return false;
    }

    private void renderPillarShell(PoseStack poseStack, MultiBufferSource buffer, BlockRenderDispatcher blockRenderer,
                                   BlockState[] palette, int packedLight, double baseY, double yOffsetStart,
                                   int heightBlocks, int seedOffset, boolean exposedOpenings) {
        for (int hy = 0; hy < heightBlocks; hy++) {
            double y = baseY + yOffsetStart + hy;
            for (int bx = -2; bx <= 1; bx++) {
                for (int bz = -2; bz <= 1; bz++) {
                    // Perimeter of 4x4 only
                    if (bx != -2 && bx != 1 && bz != -2 && bz != 1) continue;
                    if (exposedOpenings && isExposedShellOpening(bx, hy, bz, seedOffset)) continue;

                    int idx = Math.abs(bx * 7 + bz * 13 + hy * 5 + seedOffset) % palette.length;
                    poseStack.pushPose();
                    poseStack.translate(bx, y, bz);
                    blockRenderer.renderSingleBlock(palette[idx], poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
                    poseStack.popPose();
                }
            }
        }
    }

    private void renderCrystalCore(PoseStack poseStack, MultiBufferSource buffer, float time, int packedLight,
                                   boolean ominous, boolean godsTrial, int pulseFlash, double centerY) {
        float bob = Mth.sin(time * 0.12F) * 0.18F;
        float pulseScale = pulseFlash > 0 ? 1.0F + 0.12F * Mth.sin(time * 0.8F) : 1.0F;
        int mainTint = ominous ? 0xFFAA1144 : (godsTrial ? 0xFF3388FF : 0xFF00E5FF);
        int symbolTint = pulseFlash > 0 ? 0xFFFFFFFF : (ominous ? 0xFFFFAA00 : (godsTrial ? 0xFFFFD700 : 0xFFB8FFFF));
        float spin = time * 3.2F;

        poseStack.pushPose();
        poseStack.translate(0.0D, centerY + bob, 0.0D);
        poseStack.scale(2.1F * pulseScale, 2.1F * pulseScale, 2.1F * pulseScale);
        renderCrystalPass(poseStack, buffer.getBuffer(BASE_RENDER_TYPE), spin, packedLight, 0xFFFFFFFF, 1.0F);
        renderCrystalPass(poseStack, buffer.getBuffer(MAIN_RENDER_TYPE), spin, packedLight, mainTint, 1.002F);
        renderCrystalPass(poseStack, buffer.getBuffer(SYMBOLS_RENDER_TYPE), spin, 0xF000F0, symbolTint, 1.006F);
        poseStack.popPose();
    }

    private void renderCrystalPass(PoseStack poseStack, VertexConsumer consumer, float spin,
                                   int packedLight, int color, float scale) {
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.glass.render(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, color);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin * 0.6F));
        poseStack.mulPose(Axis.XP.rotationDegrees(35.0F));
        this.cube.render(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, color);
        poseStack.popPose();
    }

    private void renderShockwaveTelegraph(PoseStack poseStack, MultiBufferSource buffer,
                                          boolean ominous, int pulseFlash, float partialTicks,
                                          float time, double floorOffsetY) {
        float progress = Mth.clamp(1.0F - ((pulseFlash - partialTicks) / 50.0F), 0.0F, 1.0F);
        float pulse = 0.65F + 0.35F * Mth.sin(time * 0.6F);
        int r = ominous ? 255 : 0;
        int g = ominous ? 45 : 220;
        int b = ominous ? 90 : 255;

        float outerRadius = 10.5F;
        float innerRim = outerRadius - 0.35F;
        float convergingOuter = Mth.lerp(progress, outerRadius, 1.2F);
        float convergingInner = Math.max(0.4F, convergingOuter - 0.45F);

        int fillAlpha = Math.round((35 + 45 * progress) * pulse);
        int rimAlpha = Math.round(220 * pulse);

        poseStack.pushPose();
        poseStack.translate(0.0D, floorOffsetY, 0.0D);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(
                ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png")));
        org.joml.Matrix4f mat = poseStack.last().pose();

        int segs = 36;
        for (int i = 0; i < segs; i++) {
            double a0 = (2.0D * Math.PI * i) / segs;
            double a1 = (2.0D * Math.PI * (i + 1)) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            // Translucent floor danger disc
            vc.addVertex(mat, 0f, 0f, 0f).setColor(r, g, b, fillAlpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, c0 * innerRim, 0f, s0 * innerRim).setColor(r, g, b, fillAlpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, c1 * innerRim, 0f, s1 * innerRim).setColor(r, g, b, fillAlpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, 0f, 0f, 0f).setColor(r, g, b, fillAlpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);

            // Fixed outer boundary ring
            drawRingSeg(vc, mat, c0, s0, c1, s1, innerRim, outerRadius, 0.02f, r, g, b, rimAlpha);
            // Converging timing ring (shrinks from outerRadius -> center as blast approaches)
            drawRingSeg(vc, mat, c0, s0, c1, s1, convergingInner, convergingOuter, 0.04f, 255, 255, 255, 235);
        }
        poseStack.popPose();
    }

    private static void drawRingSeg(VertexConsumer vc, org.joml.Matrix4f mat,
                                    float c0, float s0, float c1, float s1,
                                    float rIn, float rOut, float y,
                                    int r, int g, int b, int a) {
        vc.addVertex(mat, c0 * rIn, y, s0 * rIn).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat, c0 * rOut, y, s0 * rOut).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat, c1 * rOut, y, s1 * rOut).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat, c1 * rIn, y, s1 * rIn).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(PandemoniaEntity entity) {
        return CRYSTAL_MAIN_TEX;
    }
}
