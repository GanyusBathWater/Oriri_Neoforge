package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniusEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders Pandemonius as a cyan End Crystal core surrounded by orbiting 3D blocks.
 * When a player is close (<= 6 blocks), the orbiting blocks cluster in front of the
 * hallway entrance direction instead of orbiting all around.
 */
public class PandemoniusRenderer extends EntityRenderer<PandemoniusEntity> {

    private static final ResourceLocation CRYSTAL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal.png");
    private static final RenderType CRYSTAL_RENDER_TYPE = RenderType.entityCutoutNoCull(CRYSTAL_TEXTURE);
    private static final float SIN_45 = (float) Math.sin(Math.PI / 4.0D);

    private static final BlockState[] SHIELD_BLOCKS = new BlockState[]{
            Blocks.TUFF_BRICKS.defaultBlockState(),
            Blocks.OXIDIZED_COPPER.defaultBlockState(),
            Blocks.CHISELED_TUFF_BRICKS.defaultBlockState(),
            Blocks.WAXED_OXIDIZED_COPPER_GRATE.defaultBlockState()
    };

    private final ModelPart cube;
    private final ModelPart glass;

    public PandemoniusRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.8F;
        ModelPart root = context.bakeLayer(ModelLayers.END_CRYSTAL);
        this.glass = root.getChild("glass");
        this.cube = root.getChild("cube");
    }

    @Override
    public void render(PandemoniusEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);

        float time = entity.tickCount + partialTicks;
        float bob = Mth.sin(time * 0.1F) * 0.15F;

        // 1. Render Cyan End Crystal core
        poseStack.pushPose();
        poseStack.translate(0.0D, 1.0D + bob, 0.0D);
        poseStack.scale(1.6F, 1.6F, 1.6F);

        VertexConsumer vc = buffer.getBuffer(CRYSTAL_RENDER_TYPE);
        float spin = time * 3.0F;
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.translate(0.0F, 0.25F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F));
        this.glass.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.scale(0.875F, 0.875F, 0.875F);
        poseStack.mulPose(Axis.XP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.glass.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.scale(0.875F, 0.875F, 0.875F);
        poseStack.mulPose(Axis.XP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.cube.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        // 2. Render Orbiting 3D Shield Blocks
        renderOrbitingBlocks(entity, time, bob, poseStack, buffer, packedLight);

        // 3. Performance-friendly 20-block expanding shockwave sphere on phase explosion
        int flash = entity.getExplosionFlashTicks();
        if (flash > 0) {
            renderShockwaveSphere(flash, partialTicks, poseStack, buffer);
        }
    }

    private void renderShockwaveSphere(int flashTicks, float partialTicks,
                                       PoseStack poseStack, MultiBufferSource buffer) {
        float progress = 1.0F - ((flashTicks - partialTicks) / 20.0F);
        progress = Mth.clamp(progress, 0.0F, 1.0F);
        float radius = 1.0F + progress * (PandemoniusEntity.PHASE_EXPLOSION_RADIUS - 1.0F);
        int alpha = (int) ((1.0F - progress) * 190.0F);
        if (alpha <= 4) return;

        poseStack.pushPose();
        poseStack.translate(0.0D, 1.0D, 0.0D);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(
                ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png")));
        org.joml.Matrix4f mat = poseStack.last().pose();

        int stacks = 10;
        int slices = 16;
        for (int i = 0; i < stacks; i++) {
            double lat0 = Math.PI * (-0.5D + (double) i / stacks);
            double lat1 = Math.PI * (-0.5D + (double) (i + 1) / stacks);
            float y0 = (float) Math.sin(lat0) * radius;
            float r0 = (float) Math.cos(lat0) * radius;
            float y1 = (float) Math.sin(lat1) * radius;
            float r1 = (float) Math.cos(lat1) * radius;

            for (int j = 0; j < slices; j++) {
                double lng0 = 2.0D * Math.PI * (double) j / slices;
                double lng1 = 2.0D * Math.PI * (double) (j + 1) / slices;
                float x00 = (float) Math.cos(lng0) * r0, z00 = (float) Math.sin(lng0) * r0;
                float x10 = (float) Math.cos(lng1) * r0, z10 = (float) Math.sin(lng1) * r0;
                float x01 = (float) Math.cos(lng0) * r1, z01 = (float) Math.sin(lng0) * r1;
                float x11 = (float) Math.cos(lng1) * r1, z11 = (float) Math.sin(lng1) * r1;

                vc.addVertex(mat, x00, y0, z00).setColor(0, 225, 255, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                vc.addVertex(mat, x10, y0, z10).setColor(0, 225, 255, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                vc.addVertex(mat, x11, y1, z11).setColor(0, 225, 255, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                vc.addVertex(mat, x01, y1, z01).setColor(0, 225, 255, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            }
        }
        poseStack.popPose();
    }

    private void renderOrbitingBlocks(PandemoniusEntity entity, float time, float bob,
                                      PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();
        boolean focusedHallway = entity.isShieldFocusedHallway();
        Direction facing = entity.getArenaFacing();
        Direction right = facing.getClockWise();

        int count = 20;
        for (int i = 0; i < count; i++) {
            BlockState state = SHIELD_BLOCKS[i % SHIELD_BLOCKS.length];
            poseStack.pushPose();

            double ox;
            double oy;
            double oz;

            if (focusedHallway) {
                // Wide, imposing 5x4 floating barrier wall facing the hallway entrance
                int col = (i % 5) - 2;
                int row = i / 5;
                double lateral = col * 1.05D + Mth.sin(time * 0.12F + i) * 0.1D;
                double forward = 2.4D + Mth.cos(time * 0.1F + i) * 0.14D;
                ox = facing.getStepX() * forward + right.getStepX() * lateral;
                oz = facing.getStepZ() * forward + right.getStepZ() * lateral;
                oy = -0.1D + row * 0.85D + Mth.sin(time * 0.15F + i) * 0.08D;
            } else {
                // Full 360-degree multi-ring orbit around the crystal
                double angle = (time * 0.055D) + (i * (Math.PI * 2.0D / count));
                double radius = 2.4D + (i % 3) * 0.35D;
                ox = Math.cos(angle) * radius;
                oz = Math.sin(angle) * radius;
                oy = 0.9D + bob + Math.sin(angle * 2.0D + i) * 0.75D;
            }

            poseStack.translate(ox, oy, oz);
            poseStack.scale(0.70F, 0.70F, 0.70F);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.5F + i * 30.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(time * 1.5F + i * 20.0F));
            poseStack.translate(-0.5D, -0.5D, -0.5D);

            blockRenderer.renderSingleBlock(state, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(PandemoniusEntity entity) {
        return CRYSTAL_TEXTURE;
    }
}
