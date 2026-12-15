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
                renderPillarShell(poseStack, buffer, blockRenderer, palette, packedLight, centerY, -1.5D, 4, layer);
            } else if (state == PandemoniaEntity.STATE_EXPOSED) {
                renderCrystalCore(poseStack, buffer, time, packedLight, ominous, godsTrial, pulseFlash, centerY);
            }

            // Render seamless 4x4 connector between floors (covers the 5 blocks between layers: 4..9, 13..18, 22..27)
            if (layer < PandemoniaEntity.LAYER_COUNT - 1) {
                double connectorStartY = centerY + 2.5D;
                renderPillarShell(poseStack, buffer, blockRenderer, palette, packedLight, connectorStartY, 0.0D, 5, layer + 10);
            } else {
                // 1-block cap on top of Layer 4
                renderPillarShell(poseStack, buffer, blockRenderer, palette, packedLight, centerY + 2.5D, 0.0D, 1, 99);
            }
        }
    }

    private void renderPillarShell(PoseStack poseStack, MultiBufferSource buffer, BlockRenderDispatcher blockRenderer,
                                   BlockState[] palette, int packedLight, double baseY, double yOffsetStart,
                                   int heightBlocks, int seedOffset) {
        for (int hy = 0; hy < heightBlocks; hy++) {
            double y = baseY + yOffsetStart + hy;
            for (int bx = -2; bx <= 1; bx++) {
                for (int bz = -2; bz <= 1; bz++) {
                    // Perimeter of 4x4 only
                    if (bx != -2 && bx != 1 && bz != -2 && bz != 1) continue;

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

    @Override
    public ResourceLocation getTextureLocation(PandemoniaEntity entity) {
        return CRYSTAL_MAIN_TEX;
    }
}
