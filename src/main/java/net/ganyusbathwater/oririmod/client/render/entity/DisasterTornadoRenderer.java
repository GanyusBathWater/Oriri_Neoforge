package net.ganyusbathwater.oririmod.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.entity.custom.DisasterTornadoEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * High-FPS procedural shader-compatible renderer for the Natural Disaster Tornado.
 *
 * <p>Optimizations:
 * <ul>
 *   <li>Frustum &amp; distance culling (no rendering behind camera or beyond 220 blocks).</li>
 *   <li>Backface-culled, non-sorted {@link ModRenderTypes#getTornadoVortexCulled} (eliminates CPU quad sort and halves overdraw).</li>
 *   <li>Distance-based cylinder &amp; orbiting-debris LOD + precomputed per-ring sin/cos tables (zero inner-loop trig).</li>
 *   <li>Per-entity cached biome color lookup (updated every 20 ticks instead of every frame).</li>
 * </ul>
 */
public class DisasterTornadoRenderer extends EntityRenderer<DisasterTornadoEntity> {

    private static final ResourceLocation BEAM_NOISE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/effect/beam_noise.png");
    private static final ResourceLocation SMOKE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/explosion_smoke.png");

    private static final RenderType VORTEX_SHEATH_LAYER = ModRenderTypes.getTornadoVortexCulled(BEAM_NOISE_TEXTURE);
    private static final RenderType DUST_CORE_LAYER = ModRenderTypes.getTornadoVortexCulled(SMOKE_TEXTURE);

    private static final double MAX_RENDER_DIST_SQ = 220.0 * 220.0;

    private static final class CachedColorState {
        final float[] current = new float[6];
        final float[] target = new float[6];
        int lastBiomeCheckBucket = Integer.MIN_VALUE;
    }

    private static final Map<DisasterTornadoEntity, CachedColorState> COLOR_CACHE = new WeakHashMap<>();

    // Reusable scratch buffers (render thread only) to avoid per-frame allocations
    private final float[] ringCos = new float[20];
    private final float[] ringSin = new float[20];

    public DisasterTornadoRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(DisasterTornadoEntity entity, Frustum camera, double camX, double camY, double camZ) {
        double dx = entity.getX() - camX;
        double dz = entity.getZ() - camZ;
        if (dx * dx + dz * dz > MAX_RENDER_DIST_SQ) {
            return false;
        }
        float topR = Math.max(16.0f, entity.getTopRadius() * 1.35f + 20.0f);
        float height = Math.max(20.0f, entity.getFunnelHeight() + 8.0f);
        float skirt = Math.max(6.0f, entity.getGroundSkirtDepth());
        AABB cullBox = new AABB(
                entity.getX() - topR, entity.getY() - skirt, entity.getZ() - topR,
                entity.getX() + topR, entity.getY() + height, entity.getZ() + topR);
        return camera.isVisible(cullBox);
    }

    @Override
    public void render(DisasterTornadoEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float totalHeight = entity.getFunnelHeight();
        float baseRadius = entity.getBaseRadius();
        float topRadius = entity.getTopRadius();
        float skirtDepth = Math.max(6.0f, entity.getGroundSkirtDepth());

        if (totalHeight <= 0.5f || baseRadius <= 0.1f) {
            return;
        }

        float time = entity.tickCount + partialTick;

        // Cache biome palette lookup every 20 ticks instead of every frame
        CachedColorState colorState = COLOR_CACHE.get(entity);
        int bucket = entity.tickCount / 20;
        if (colorState == null) {
            colorState = new CachedColorState();
            resolveBiomeColors(entity, colorState.target);
            System.arraycopy(colorState.target, 0, colorState.current, 0, 6);
            colorState.lastBiomeCheckBucket = bucket;
            COLOR_CACHE.put(entity, colorState);
        } else if (colorState.lastBiomeCheckBucket != bucket) {
            resolveBiomeColors(entity, colorState.target);
            colorState.lastBiomeCheckBucket = bucket;
        }

        float lerpSpeed = 0.035f;
        float[] currentColors = colorState.current;
        float[] targetColors = colorState.target;
        for (int c = 0; c < 6; c++) {
            currentColors[c] = Mth.lerp(lerpSpeed, currentColors[c], targetColors[c]);
        }

        // Distance-based LOD for cylinder tessellation and orbiting debris
        double distSq = this.entityRenderDispatcher.distanceToSqr(entity);
        boolean farLod = distSq > 85.0 * 85.0;
        int coreSlices = farLod ? 11 : 18;
        int coreSegs = farLod ? 10 : 14;
        int sheathSlices = farLod ? 12 : 20;
        int sheathSegs = farLod ? 12 : 16;

        poseStack.pushPose();

        // 1. Render Inner Dust Core Cylinder (backface-culled, non-sorted, precomputed sin/cos)
        VertexConsumer coreConsumer = buffer.getBuffer(DUST_CORE_LAYER);
        renderVortexCylinder(poseStack, coreConsumer, time, totalHeight, skirtDepth,
                baseRadius * 0.85f, topRadius * 0.82f, coreSlices, coreSegs,
                currentColors[0], currentColors[1], currentColors[2], 0.86f, 0.06f, 0.035f, packedLight);

        // 2. Render Outer Swirling Wind Ribbons
        VertexConsumer sheathConsumer = buffer.getBuffer(VORTEX_SHEATH_LAYER);
        renderVortexCylinder(poseStack, sheathConsumer, time, totalHeight, skirtDepth,
                baseRadius * 1.15f, topRadius * 1.05f, sheathSlices, sheathSegs,
                currentColors[3], currentColors[4], currentColors[5], 0.68f, -0.09f, 0.055f, LightTexture.FULL_BRIGHT);

        // 3. Render Orbiting 3D Debris Blocks (distance-culled & LOD-capped to prevent draw-call explosion)
        int debrisCount = distSq < 64.0 * 64.0 ? 12 : (distSq < 115.0 * 115.0 ? 6 : 0);
        if (debrisCount > 0) {
            renderOrbitingDebris(entity, poseStack, buffer, time, totalHeight, baseRadius, topRadius, packedLight, debrisCount);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void resolveBiomeColors(DisasterTornadoEntity entity, float[] out) {
        Holder<Biome> biome = entity.level().getBiome(entity.blockPosition());
        String path = biome.unwrapKey()
                .map(ResourceKey::location)
                .map(ResourceLocation::getPath)
                .orElse("");

        if (path.contains("scarlet") || path.contains("crimson")) {
            setColors(out, 0.56f, 0.10f, 0.12f, 0.95f, 0.24f, 0.26f);
        } else if (path.contains("vile") || path.contains("end_") || path.equals("the_end")) {
            setColors(out, 0.38f, 0.15f, 0.54f, 0.78f, 0.40f, 0.98f);
        } else if (path.contains("desert") || path.contains("beach") || biome.is(BiomeTags.IS_BEACH)) {
            setColors(out, 0.78f, 0.64f, 0.26f, 0.98f, 0.88f, 0.44f);
        } else if (path.contains("mesa") || path.contains("savanna") || biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_SAVANNA)) {
            setColors(out, 0.72f, 0.46f, 0.22f, 0.96f, 0.72f, 0.38f);
        } else if (path.contains("snow") || path.contains("ice") || path.contains("frozen")
                || path.contains("glacier") || path.contains("summit") || biome.value().getBaseTemperature() <= 0.15f) {
            setColors(out, 0.72f, 0.84f, 0.92f, 0.95f, 0.98f, 1.00f);
        } else if (path.contains("silent_") || path.contains("lagoon") || path.contains("valley")
                || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER)) {
            setColors(out, 0.16f, 0.40f, 0.54f, 0.56f, 0.86f, 0.98f);
        } else if (path.contains("elder")) {
            setColors(out, 0.18f, 0.36f, 0.44f, 0.58f, 0.86f, 0.94f);
        } else if (path.contains("swamp") || path.contains("mangrove") || biome.is(BiomeTags.IS_JUNGLE)) {
            setColors(out, 0.24f, 0.36f, 0.20f, 0.62f, 0.80f, 0.54f);
        } else if (path.contains("cherry")) {
            setColors(out, 0.56f, 0.36f, 0.44f, 0.96f, 0.74f, 0.82f);
        } else {
            setColors(out, 0.24f, 0.22f, 0.20f, 0.88f, 0.88f, 0.92f);
        }
    }

    private static void setColors(float[] out, float cR, float cG, float cB, float sR, float sG, float sB) {
        out[0] = cR; out[1] = cG; out[2] = cB;
        out[3] = sR; out[4] = sG; out[5] = sB;
    }

    private void renderVortexCylinder(PoseStack poseStack, VertexConsumer consumer, float time,
                                      float height, float skirtDepth, float rBase, float rTop, int verticalSlices,
                                      int radialSegments, float r, float g, float b, float alpha,
                                      float rotSpeed, float vSpeed, int light) {
        Matrix4f mat = poseStack.last().pose();
        int skirtSlices = Math.min(4, Math.max(2, Mth.ceil(skirtDepth / 6.0f)));
        int totalSlices = skirtSlices + verticalSlices;
        float invSegs = 1.0f / radialSegments;
        float invHeight = 1.0f / height;
        float invSkirt = 1.0f / Math.max(1.0f, skirtDepth);

        // Precompute cos/sin for each radial angle ONCE per cylinder (instead of 4x per quad!)
        float baseAngle = time * rotSpeed;
        float angleStep = ((float) Math.PI * 2.0f) * invSegs;
        for (int j = 0; j <= radialSegments; j++) {
            float ang = j * angleStep + baseAngle;
            ringCos[j] = Mth.cos(ang);
            ringSin[j] = Mth.sin(ang);
        }

        // Compute initial ring 0 values and carry forward slice-to-slice (halves pow & spine evaluations)
        float y0 = -skirtDepth;
        float t0 = y0 * invHeight;
        float rad0 = rBase * 1.06f;
        float offX0 = 0.0f;
        float offZ0 = 0.0f;
        float v0 = -(time * vSpeed + t0 * 3.0f);

        for (int i = 0; i < totalSlices; i++) {
            float y1 = (i + 1 <= skirtSlices)
                    ? -skirtDepth + ((i + 1) / (float) skirtSlices) * skirtDepth
                    : (((i + 1) - skirtSlices) / (float) verticalSlices) * height;
            float t1 = y1 * invHeight;
            float rad1 = y1 >= 0.0f
                    ? rBase + (rTop - rBase) * (float) Math.pow(t1, 1.55)
                    : rBase * (1.0f + 0.06f * Mth.clamp(-y1 * invSkirt, 0.0f, 1.0f));
            float offX1 = getSpineOffsetX(time, y1);
            float offZ1 = getSpineOffsetZ(time, y1);
            float v1 = -(time * vSpeed + t1 * 3.0f);

            for (int j = 0; j < radialSegments; j++) {
                float c0 = ringCos[j], s0 = ringSin[j];
                float c1 = ringCos[j + 1], s1 = ringSin[j + 1];
                float u0 = j * invSegs;
                float u1 = (j + 1) * invSegs;

                float x00 = offX0 + c0 * rad0;
                float z00 = offZ0 + s0 * rad0;
                float x10 = offX0 + c1 * rad0;
                float z10 = offZ0 + s1 * rad0;
                float x01 = offX1 + c0 * rad1;
                float z01 = offZ1 + s0 * rad1;
                float x11 = offX1 + c1 * rad1;
                float z11 = offZ1 + s1 * rad1;

                // Counter-clockwise outward-facing winding so CULL properly culls hidden backfaces
                consumer.addVertex(mat, x00, y0, z00).setColor(r, g, b, alpha).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(c0, 0.15f, s0);
                consumer.addVertex(mat, x01, y1, z01).setColor(r, g, b, alpha).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(c0, 0.15f, s0);
                consumer.addVertex(mat, x11, y1, z11).setColor(r, g, b, alpha).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(c1, 0.15f, s1);
                consumer.addVertex(mat, x10, y0, z10).setColor(r, g, b, alpha).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(c1, 0.15f, s1);
            }

            y0 = y1;
            rad0 = rad1;
            offX0 = offX1;
            offZ0 = offZ1;
            v0 = v1;
        }
    }

    private void renderOrbitingDebris(DisasterTornadoEntity entity, PoseStack poseStack, MultiBufferSource buffer,
                                      float time, float totalHeight, float baseRadius, float topRadius,
                                      int packedLight, int debrisCount) {
        Minecraft mc = Minecraft.getInstance();
        float angleStride = ((float) Math.PI * 2.0f) / debrisCount;

        for (int i = 0; i < debrisCount; i++) {
            float heightRatio = ((i * 0.085f + (time * 0.008f)) % 0.85f) + 0.05f;
            float debY = heightRatio * totalHeight;
            float debRad = (baseRadius + (topRadius - baseRadius) * (float) Math.pow(heightRatio, 1.55)) * 0.96f;
            float debAngle = (time * 0.12f) + (i * angleStride);

            float debX = getSpineOffsetX(time, debY) + Mth.cos(debAngle) * debRad;
            float debZ = getSpineOffsetZ(time, debY) + Mth.sin(debAngle) * debRad;

            BlockState debrisState = entity.getDebrisState(i);

            poseStack.pushPose();
            poseStack.translate(debX, debY, debZ);
            poseStack.mulPose(Axis.XP.rotationDegrees(time * 6.0f + i * 45.0f));
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 8.0f + i * 30.0f));
            poseStack.scale(0.62f, 0.62f, 0.62f);

            mc.getBlockRenderer().renderSingleBlock(debrisState, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    private static float getSpineOffsetX(float time, float y) {
        if (y <= 0.0f) return 0.0f;
        return Mth.sin(time * 0.04f + y * 0.08f) * (y * 0.14f) + Mth.cos(time * 0.02f + y * 0.05f) * (y * 0.1f);
    }

    private static float getSpineOffsetZ(float time, float y) {
        if (y <= 0.0f) return 0.0f;
        return Mth.cos(time * 0.035f + y * 0.07f) * (y * 0.14f) - Mth.sin(time * 0.02f + y * 0.04f) * (y * 0.1f);
    }

    @Override
    public ResourceLocation getTextureLocation(DisasterTornadoEntity entity) {
        return BEAM_NOISE_TEXTURE;
    }
}
