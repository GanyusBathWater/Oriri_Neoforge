package net.ganyusbathwater.oririmod.client.render.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.block.entity.StarSkyBlockEntity;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * High-performance, Complementary-Shaders-compatible BlockEntityRenderer for {@link StarSkyBlockEntity}.
 * <p>
 * Renders 3 distinct End-Portal-inspired pseudo-3D starfield layers over exposed faces using
 * world-space perspective ray-plane projection so adjacent blocks seamlessly stitch into one
 * continuous infinite star sky.
 * <p>
 * Performance safeguards for large rooms / walls:
 * <ul>
 *     <li>Skips Iris/Complementary shadow pass completely (solid chunk model handles shadows).</li>
 *     <li>Aggressively culls faces hidden by solid or neighboring {@code StarSkyBlock}s.</li>
 *     <li>CPU back-face culls faces turned away from the camera before touching vertex buffers.</li>
 *     <li>3-tier distance LOD (3 layers &lt; 24m, 2 layers &lt; 48m, 1 layer beyond).</li>
 *     <li>Zero per-frame heap allocations.</li>
 * </ul>
 */
public final class StarSkyBlockEntityRenderer implements BlockEntityRenderer<StarSkyBlockEntity> {

    private static final ResourceLocation TEX_STARS_FAR =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_stars_far.png");
    private static final ResourceLocation TEX_STARS_MID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_stars_mid.png");
    private static final ResourceLocation TEX_STARS_NEAR =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_stars_near.png");

    // ZERO entityTranslucent passes! Under Iris + Complementary Shaders, entitySolid & entityCutout
    // completely bypass gbuffers_translucent SSR/refraction/sorting for massive FPS gains!
    private static final RenderType STARS_FAR_TYPE = RenderType.entitySolid(TEX_STARS_FAR);
    private static final RenderType STARS_MID_TYPE = RenderType.entityCutout(TEX_STARS_MID);
    private static final RenderType STARS_NEAR_TYPE = RenderType.eyes(TEX_STARS_NEAR);

    private static final float COS_MID = 0.8829476f;   // cos(28 deg)
    private static final float SIN_MID = 0.4694716f;   // sin(28 deg)
    private static final float COS_NEAR = 0.7880108f;  // cos(-38 deg)
    private static final float SIN_NEAR = -0.6156615f;

    private static final Direction[] DIRECTIONS = Direction.values();

    // Reusable mutable BlockPos (zero allocations in render())
    private final BlockPos.MutableBlockPos tmpNeighborPos = new BlockPos.MutableBlockPos();

    public StarSkyBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(StarSkyBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        // Skip shadow pass under Iris/Complementary (the chunk-baked base model casts normal shadows)
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        BlockPos pos = blockEntity.getBlockPos();
        double bx = pos.getX();
        double by = pos.getY();
        double bz = pos.getZ();

        double dx = camPos.x - (bx + 0.5);
        double dy = camPos.y - (by + 0.5);
        double dz = camPos.z - (bz + 0.5);
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq > 64.0 * 64.0) {
            return; // Chunk-baked star_sky_block.png handles distant LOD at zero cost
        }

        // Tight 3-tier distance LOD for smooth FPS even in massive rooms
        int maxLayers = (distSq < 18.0 * 18.0) ? 3 : (distSq < 36.0 * 36.0) ? 2 : 1;

        float time = (level.getGameTime() % 240000L) + partialTick;
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Distance-scaled tiny face bias so layers never Z-fight with the solid base cube
        float baseEps = Mth.clamp(0.0018f + (float) Math.sqrt(distSq) * 0.00012f, 0.0018f, 0.012f);

        // Fetch VertexConsumers lazily at most ONCE per block (not per face!)
        VertexConsumer vcFar = null;
        VertexConsumer vcMid = null;
        VertexConsumer vcNear = null;

        for (Direction dir : DIRECTIONS) {
            // 1. Back-face cull against camera before any neighbor lookup
            float nx = dir.getStepX();
            float ny = dir.getStepY();
            float nz = dir.getStepZ();

            double faceCenterX = bx + 0.5 + nx * 0.5;
            double faceCenterY = by + 0.5 + ny * 0.5;
            double faceCenterZ = bz + 0.5 + nz * 0.5;
            double camDistToPlane = (camPos.x - faceCenterX) * nx
                    + (camPos.y - faceCenterY) * ny
                    + (camPos.z - faceCenterZ) * nz;
            if (camDistToPlane <= 0.001) {
                continue;
            }

            // 2. Neighbor occlusion cull (skip faces touching solid blocks or adjacent StarSkyBlocks)
            tmpNeighborPos.set(pos.getX() + dir.getStepX(), pos.getY() + dir.getStepY(), pos.getZ() + dir.getStepZ());
            BlockState neighbor = level.getBlockState(tmpNeighborPos);
            if (neighbor.is(ModBlocks.STAR_SKY_BLOCK.get()) || neighbor.isSolidRender(level, tmpNeighborPos)) {
                continue;
            }

            if (vcFar == null) {
                vcFar = bufferSource.getBuffer(STARS_FAR_TYPE);
                if (maxLayers >= 2) vcMid = bufferSource.getBuffer(STARS_MID_TYPE);
                if (maxLayers >= 3) vcNear = bufferSource.getBuffer(STARS_NEAR_TYPE);
            }

            float safeCamDist = (float) Math.max(camDistToPlane, 0.85);
            renderFace(dir, pose, mat, vcFar, vcMid, vcNear, bx, by, bz,
                    (float) camPos.x, (float) camPos.y, (float) camPos.z,
                    safeCamDist, baseEps, time);
        }
    }

    private static void renderFace(
            Direction dir, PoseStack.Pose pose, Matrix4f mat,
            VertexConsumer vcFar, VertexConsumer vcMid, VertexConsumer vcNear,
            double bx, double by, double bz,
            float camX, float camY, float camZ,
            float safeCamDist, float baseEps, float time) {

        // Define local CCW quad corners [0..3] on the unit cube and world-space tangent axes (ux,uy,uz), (vx,vy,vz)
        float x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3;
        float ux, uy, uz, vx, vy, vz;
        float nx = dir.getStepX(), ny = dir.getStepY(), nz = dir.getStepZ();

        switch (dir) {
            case UP -> {
                x0 = 0; y0 = 1; z0 = 1;
                x1 = 1; y1 = 1; z1 = 1;
                x2 = 1; y2 = 1; z2 = 0;
                x3 = 0; y3 = 1; z3 = 0;
                ux = 1; uy = 0; uz = 0;
                vx = 0; vy = 0; vz = 1;
            }
            case DOWN -> {
                x0 = 0; y0 = 0; z0 = 0;
                x1 = 1; y1 = 0; z1 = 0;
                x2 = 1; y2 = 0; z2 = 1;
                x3 = 0; y3 = 0; z3 = 1;
                ux = 1; uy = 0; uz = 0;
                vx = 0; vy = 0; vz = -1;
            }
            case NORTH -> {
                x0 = 1; y0 = 0; z0 = 0;
                x1 = 0; y1 = 0; z1 = 0;
                x2 = 0; y2 = 1; z2 = 0;
                x3 = 1; y3 = 1; z3 = 0;
                ux = -1; uy = 0; uz = 0;
                vx = 0; vy = 1; vz = 0;
            }
            case SOUTH -> {
                x0 = 0; y0 = 0; z0 = 1;
                x1 = 1; y1 = 0; z1 = 1;
                x2 = 1; y2 = 1; z2 = 1;
                x3 = 0; y3 = 1; z3 = 1;
                ux = 1; uy = 0; uz = 0;
                vx = 0; vy = 1; vz = 0;
            }
            case WEST -> {
                x0 = 0; y0 = 0; z0 = 0;
                x1 = 0; y1 = 0; z1 = 1;
                x2 = 0; y2 = 1; z2 = 1;
                x3 = 0; y3 = 1; z3 = 0;
                ux = 0; uy = 0; uz = 1;
                vx = 0; vy = 1; vz = 0;
            }
            default -> { // EAST
                x0 = 1; y0 = 0; z0 = 1;
                x1 = 1; y1 = 0; z1 = 0;
                x2 = 1; y2 = 1; z2 = 0;
                x3 = 1; y3 = 1; z3 = 1;
                ux = 0; uy = 0; uz = -1;
                vx = 0; vy = 1; vz = 0;
            }
        }

        // Layer 1: Opaque Far Deep Space + faint cosmic indigo nebula (entitySolid — ultra-fast!)
        {
            float twinkle = 0.88f + 0.12f * Mth.sin(time * 0.045f);
            emitParallaxFace(vcFar, pose, mat,
                    x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                    nx, ny, nz, ux, uy, uz, vx, vy, vz,
                    bx, by, bz, camX, camY, camZ, safeCamDist,
                    baseEps, 13.0f, 1.0f / 10.5f,
                    1.0f, 0.0f, time * 0.00045f, time * 0.00028f,
                    0.76f * twinkle, 0.80f * twinkle, 1.00f * twinkle, 1.0f);
        }

        // Layer 2: Mid-Depth Starfield (entityCutout — discards ~96% empty pixels!)
        if (vcMid != null) {
            float twinkle = 0.86f + 0.14f * Mth.sin(time * 0.085f + 1.3f);
            emitParallaxFace(vcMid, pose, mat,
                    x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                    nx, ny, nz, ux, uy, uz, vx, vy, vz,
                    bx, by, bz, camX, camY, camZ, safeCamDist,
                    baseEps * 2.0f, 5.6f, 1.0f / 6.8f,
                    COS_MID, SIN_MID, -time * 0.0009f, time * 0.00055f,
                    0.92f * twinkle, 0.94f * twinkle, 1.00f * twinkle, 1.0f);
        }

        // Layer 3: Near Foreground 4-Point Hero Stars (additive eyes pass, delicate Complementary bloom)
        if (vcNear != null) {
            float twinkle = 0.78f + 0.14f * Mth.sin(time * 0.14f + 2.7f);
            emitParallaxFace(vcNear, pose, mat,
                    x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                    nx, ny, nz, ux, uy, uz, vx, vy, vz,
                    bx, by, bz, camX, camY, camZ, safeCamDist,
                    baseEps * 3.0f, 2.0f, 1.0f / 5.2f,
                    COS_NEAR, SIN_NEAR, time * 0.0014f, -time * 0.0009f,
                    0.90f * twinkle, 0.93f * twinkle, 1.00f * twinkle, 0.94f);
        }
    }

    private static void emitParallaxFace(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            double bx, double by, double bz,
            float camX, float camY, float camZ,
            float safeCamDist, float eps, float depth, float invTile,
            float rotCos, float rotSin, float offU, float offV,
            float r, float g, float b, float a) {

        float depthRatio = depth / safeCamDist;
        float ox = nx * eps;
        float oy = ny * eps;
        float oz = nz * eps;

        emitVertex(vc, pose, mat, x0 + ox, y0 + oy, z0 + oz, bx + x0, by + y0, bz + z0,
                camX, camY, camZ, depthRatio, ux, uy, uz, vx, vy, vz, invTile, rotCos, rotSin, offU, offV,
                nx, ny, nz, r, g, b, a);
        emitVertex(vc, pose, mat, x1 + ox, y1 + oy, z1 + oz, bx + x1, by + y1, bz + z1,
                camX, camY, camZ, depthRatio, ux, uy, uz, vx, vy, vz, invTile, rotCos, rotSin, offU, offV,
                nx, ny, nz, r, g, b, a);
        emitVertex(vc, pose, mat, x2 + ox, y2 + oy, z2 + oz, bx + x2, by + y2, bz + z2,
                camX, camY, camZ, depthRatio, ux, uy, uz, vx, vy, vz, invTile, rotCos, rotSin, offU, offV,
                nx, ny, nz, r, g, b, a);
        emitVertex(vc, pose, mat, x3 + ox, y3 + oy, z3 + oz, bx + x3, by + y3, bz + z3,
                camX, camY, camZ, depthRatio, ux, uy, uz, vx, vy, vz, invTile, rotCos, rotSin, offU, offV,
                nx, ny, nz, r, g, b, a);
    }

    private static void emitVertex(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float lx, float ly, float lz,
            double wx, double wy, double wz,
            float camX, float camY, float camZ,
            float depthRatio,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            float invTile, float rotCos, float rotSin, float offU, float offV,
            float nx, float ny, float nz,
            float r, float g, float b, float a) {

        // Project camera -> world vertex ray onto virtual star plane at distance `depth` behind this face
        float px = (float) wx + ((float) wx - camX) * depthRatio;
        float py = (float) wy + ((float) wy - camY) * depthRatio;
        float pz = (float) wz + ((float) wz - camZ) * depthRatio;

        float su = (px * ux + py * uy + pz * uz) * invTile;
        float sv = (px * vx + py * vy + pz * vz) * invTile;

        float u = su * rotCos - sv * rotSin + offU;
        float v = su * rotSin + sv * rotCos + offV;

        vc.addVertex(mat, lx, ly, lz)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }
}
