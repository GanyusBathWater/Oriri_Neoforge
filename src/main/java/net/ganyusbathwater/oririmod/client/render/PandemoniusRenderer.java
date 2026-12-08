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

    private static final ResourceLocation CRYSTAL_BASE_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_base.png");
    private static final ResourceLocation CRYSTAL_MAIN_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_main.png");
    private static final ResourceLocation CRYSTAL_SYMBOLS_TEX =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/pandemonius_crystal_symbols.png");

    private static final RenderType BASE_RENDER_TYPE = RenderType.entityCutoutNoCull(CRYSTAL_BASE_TEX);
    private static final RenderType MAIN_RENDER_TYPE = RenderType.entityCutoutNoCull(CRYSTAL_MAIN_TEX);
    private static final RenderType SYMBOLS_RENDER_TYPE = RenderType.entityTranslucentEmissive(CRYSTAL_SYMBOLS_TEX);

    private static final BlockState[] SHIELD_BLOCKS = new BlockState[]{
            Blocks.TUFF_BRICKS.defaultBlockState(),
            Blocks.OXIDIZED_COPPER.defaultBlockState(),
            Blocks.CHISELED_TUFF_BRICKS.defaultBlockState(),
            Blocks.WAXED_OXIDIZED_COPPER_GRATE.defaultBlockState()
    };

    private static final BlockState[] OMINOUS_SHIELD_BLOCKS = new BlockState[]{
            Blocks.CRYING_OBSIDIAN.defaultBlockState(),
            Blocks.WAXED_OXIDIZED_COPPER_BULB.defaultBlockState(),
            Blocks.CHISELED_TUFF_BRICKS.defaultBlockState(),
            Blocks.REDSTONE_BLOCK.defaultBlockState()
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

        // 1. Render 3-layer End Crystal core (base + tinted main + emissive tinted symbols)
        poseStack.pushPose();
        poseStack.translate(0.0D, 1.0D + bob, 0.0D);
        poseStack.scale(1.6F, 1.6F, 1.6F);

        boolean ominous = entity.isOminous();
        boolean godsTrial = entity.getMaxHealth() >= 140.0F;
        int mainTint = ominous ? 0xFFAA1144 : (godsTrial ? 0xFF3388FF : 0xFF00E5FF);
        int symbolTint = ominous ? 0xFFFFAA00 : (godsTrial ? 0xFFFFD700 : 0xFFB8FFFF);

        float spin = time * 3.0F;
        renderCrystalPass(poseStack, buffer.getBuffer(BASE_RENDER_TYPE), spin, packedLight, 0xFFFFFFFF, 1.0F);
        renderCrystalPass(poseStack, buffer.getBuffer(MAIN_RENDER_TYPE), spin, packedLight, mainTint, 1.002F);
        renderCrystalPass(poseStack, buffer.getBuffer(SYMBOLS_RENDER_TYPE), spin, 0xF000F0, symbolTint, 1.006F);
        poseStack.popPose();

        // 2. Render Orbiting 3D Shield Blocks
        renderOrbitingBlocks(entity, time, bob, poseStack, buffer, packedLight);

        // 3. Performance-friendly floor AOE indicator while charging explosion
        if (entity.isChargingExplosion()) {
            renderExplosionAoeIndicator(entity.isOminous(), time, poseStack, buffer);
        }

        // 4. Performance-friendly 28-block expanding shockwave sphere on phase explosion
        int flash = entity.getExplosionFlashTicks();
        if (flash > 0) {
            renderShockwaveSphere(entity.isOminous(), flash, partialTicks, poseStack, buffer);
        }
    }

    private void renderCrystalPass(PoseStack poseStack, VertexConsumer vc, float spin, int light, int color, float layerScale) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.translate(0.0F, 0.25F, 0.0F);
        poseStack.scale(layerScale, layerScale, layerScale);
        poseStack.mulPose(Axis.XP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F));
        this.glass.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, color);

        poseStack.scale(0.875F, 0.875F, 0.875F);
        poseStack.mulPose(Axis.XP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.glass.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, color);

        poseStack.scale(0.875F, 0.875F, 0.875F);
        poseStack.mulPose(Axis.XP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(60.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.cube.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, color);
        poseStack.popPose();
    }

    private void renderExplosionAoeIndicator(boolean ominous, float time,
                                             PoseStack poseStack, MultiBufferSource buffer) {
        float pulse = 0.65F + 0.35F * Mth.sin(time * 0.35F);
        int r = ominous ? 255 : 0;
        int g = ominous ? 40 : 210;
        int b = ominous ? 85 : 255;
        int fillAlpha = Math.round(55 * pulse);
        int rimAlpha = Math.round(210 * pulse);

        poseStack.pushPose();
        // Arena floor is ~3.95 blocks below pedestal top
        poseStack.translate(0.0D, -3.95D, 0.0D);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(
                ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png")));
        org.joml.Matrix4f mat = poseStack.last().pose();

        int segs = 40;
        float radius = PandemoniusEntity.PHASE_EXPLOSION_RADIUS;
        float innerRim = radius - 0.45F;

        for (int i = 0; i < segs; i++) {
            double a0 = (2.0D * Math.PI * i) / segs;
            double a1 = (2.0D * Math.PI * (i + 1)) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            // Translucent danger disc
            vc.addVertex(mat, 0f, 0f, 0f).setColor(r, g, b, fillAlpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, c0 * innerRim, 0f, s0 * innerRim).setColor(r, g, b, fillAlpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, c1 * innerRim, 0f, s1 * innerRim).setColor(r, g, b, fillAlpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, 0f, 0f, 0f).setColor(r, g, b, fillAlpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);

            // Bright outer boundary ring
            vc.addVertex(mat, c0 * innerRim, 0.02f, s0 * innerRim).setColor(r, g, b, rimAlpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, c0 * radius, 0.02f, s0 * radius).setColor(r, g, b, rimAlpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, c1 * radius, 0.02f, s1 * radius).setColor(r, g, b, rimAlpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, c1 * innerRim, 0.02f, s1 * innerRim).setColor(r, g, b, rimAlpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        }
        poseStack.popPose();
    }

    private void renderShockwaveSphere(boolean ominous, int flashTicks, float partialTicks,
                                       PoseStack poseStack, MultiBufferSource buffer) {
        float progress = 1.0F - ((flashTicks - partialTicks) / 20.0F);
        progress = Mth.clamp(progress, 0.0F, 1.0F);
        float radius = 1.0F + progress * (PandemoniusEntity.PHASE_EXPLOSION_RADIUS - 1.0F);
        int alpha = (int) ((1.0F - progress) * 190.0F);
        if (alpha <= 4) return;
        int sr = ominous ? 255 : 0;
        int sg = ominous ? 45 : 225;
        int sb = ominous ? 90 : 255;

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

                vc.addVertex(mat, x00, y0, z00).setColor(sr, sg, sb, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                vc.addVertex(mat, x10, y0, z10).setColor(sr, sg, sb, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                vc.addVertex(mat, x11, y1, z11).setColor(sr, sg, sb, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                vc.addVertex(mat, x01, y1, z01).setColor(sr, sg, sb, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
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

        BlockState[] palette = entity.isOminous() ? OMINOUS_SHIELD_BLOCKS : SHIELD_BLOCKS;
        int count = 20;
        for (int i = 0; i < count; i++) {
            BlockState state = palette[i % palette.length];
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
        return CRYSTAL_BASE_TEX;
    }
}
