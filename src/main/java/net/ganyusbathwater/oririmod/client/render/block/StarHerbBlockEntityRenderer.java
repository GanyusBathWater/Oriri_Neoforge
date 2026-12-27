package net.ganyusbathwater.oririmod.client.render.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.entity.StarHerbBlockEntity;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renders the pulsing emissive starlight overlay (star_herb_emissive.png) pixel-aligned on top of
 * Star Herb's chunk-baked base flower model (star_herb.png), smoothly breathing up and down
 * like a glowing night sky in the flower petals. Iris/Complementary shader compatible.
 */
public final class StarHerbBlockEntityRenderer implements BlockEntityRenderer<StarHerbBlockEntity> {

    private static final ResourceLocation EMISSIVE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/block/star_herb_emissive.png");

    // Solid cutout (zero translucency): background alpha=0 is discarded, painted star pixels stay 100% opaque
    // while glowing emissively up and down via full-bright packed light + RGB intensity modulation.
    private static final RenderType EMISSIVE_RENDER_TYPE =
            RenderType.entityCutoutNoCull(EMISSIVE_TEXTURE);

    // Exact vanilla minecraft:block/cross.json geometry:
    // from [0.8, 0, 8] to [15.2, 16, 8], rotated +45 deg around Y with "rescale": true (* sqrt(2))
    // => dx = dz = (7.2 / 16) * cos(45) * sqrt(2) = 7.2 / 16 = 0.45 blocks.
    private static final float CROSS_HALF_DIAG = 7.2F / 16.0F; // 0.45F
    // Exact vanilla minecraft:block/flower_pot_cross.json geometry:
    // from [2.6, 4, 8] to [13.4, 16, 8], rotated +45 deg around Y with "rescale": true
    // => dx = dz = 5.4 / 16 = 0.3375 blocks.
    private static final float POT_HALF_DIAG = 5.4F / 16.0F; // 0.3375F

    private static final float NORMAL_DIAG = 0.70710677F;
    private static final float Z_BIAS = 0.0022F;
    private static final double MAX_RENDER_DIST_SQ = 48.0D * 48.0D;

    public StarHerbBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
            StarHerbBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        BlockPos pos = blockEntity.getBlockPos();
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = camPos.x - (pos.getX() + 0.5D);
        double dy = camPos.y - (pos.getY() + 0.5D);
        double dz = camPos.z - (pos.getZ() + 0.5D);
        if (dx * dx + dy * dy + dz * dz > MAX_RENDER_DIST_SQ) {
            return;
        }

        BlockState state = blockEntity.getBlockState();
        boolean isPotted = state.getBlock() instanceof FlowerPotBlock;

        // Per-flower phase so fields of Star Herbs gently pulse & twinkle out of sync like a night sky
        float time = (level.getGameTime() % 240000L) + partialTick;
        float phase = pos.getX() * 0.73F + pos.getY() * 1.17F + pos.getZ() * 0.91F;
        float wave = 0.5F + 0.5F * Mth.sin(time * 0.065F + phase);
        float smoothBreath = wave * wave * (3.0F - 2.0F * wave);
        float twinkle = 0.5F + 0.5F * Mth.sin(time * 0.19F + phase * 2.3F);

        // Smoothly pulses emissive brightness up and down (solid opaque pixels, never transparent)
        float glow = Mth.clamp(0.30F + 0.60F * smoothBreath + 0.10F * twinkle, 0.28F, 1.0F);
        int lightLevel = Mth.clamp(Math.round(5.0F + 10.0F * ((glow - 0.28F) / 0.72F)), 5, 15);
        int emissiveLight = LightTexture.pack(lightLevel, lightLevel);

        poseStack.pushPose();
        if (!isPotted) {
            Vec3 offset = state.getOffset(level, pos);
            poseStack.translate(offset.x, offset.y, offset.z);
        }

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        VertexConsumer vc = bufferSource.getBuffer(EMISSIVE_RENDER_TYPE);

        float d = isPotted ? POT_HALF_DIAG : CROSS_HALF_DIAG;
        float yMin = isPotted ? 0.25F : 0.0F;
        float yMax = 1.0F;

        // Element 1 of vanilla cross.json: [0.8..15.2, y, 8] rotated +45 deg around Y with rescale:true
        // A = (0.5 - d, 0.5 + d), B = (0.5 + d, 0.5 - d)
        // South face (+n, +n): u 0->1 from A to B; North face (-n, -n): u 0->1 from B to A
        emitDoubleSidedPlane(
                vc, pose, mat,
                0.5F - d, 0.5F + d,
                0.5F + d, 0.5F - d,
                yMin, yMax,
                NORMAL_DIAG, NORMAL_DIAG,
                glow, emissiveLight
        );

        // Element 2 of vanilla cross.json: [8, y, 0.8..15.2] rotated +45 deg around Y with rescale:true
        // C = (0.5 - d, 0.5 - d), D = (0.5 + d, 0.5 + d)
        // West face (-n, +n): u 0->1 from C to D; East face (+n, -n): u 0->1 from D to C
        emitDoubleSidedPlane(
                vc, pose, mat,
                0.5F - d, 0.5F - d,
                0.5F + d, 0.5F + d,
                yMin, yMax,
                -NORMAL_DIAG, NORMAL_DIAG,
                glow, emissiveLight
        );

        poseStack.popPose();
    }

    private static void emitDoubleSidedPlane(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Matrix4f mat,
            float x0, float z0,
            float x1, float z1,
            float yMin, float yMax,
            float nx, float nz,
            float glow,
            int emissiveLight
    ) {
        float ox = nx * Z_BIAS;
        float oz = nz * Z_BIAS;

        // Front face (+normal bias): u = 0 at (x0, z0) -> u = 1 at (x1, z1)
        emitQuad(vc, pose, mat,
                x0 + ox, yMin, z0 + oz,
                x1 + ox, yMin, z1 + oz,
                x1 + ox, yMax, z1 + oz,
                x0 + ox, yMax, z0 + oz,
                nx, 0.0F, nz, glow, emissiveLight);

        // Back face (-normal bias): u = 0 at (x1, z1) -> u = 1 at (x0, z0)
        emitQuad(vc, pose, mat,
                x1 - ox, yMin, z1 - oz,
                x0 - ox, yMin, z0 - oz,
                x0 - ox, yMax, z0 - oz,
                x1 - ox, yMax, z1 - oz,
                -nx, 0.0F, -nz, glow, emissiveLight);
    }

    private static void emitQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            float glow,
            int emissiveLight
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(glow, glow, glow, 1.0F).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(emissiveLight).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(glow, glow, glow, 1.0F).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(emissiveLight).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(glow, glow, glow, 1.0F).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(emissiveLight).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(glow, glow, glow, 1.0F).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(emissiveLight).setNormal(pose, nx, ny, nz);
    }
}
