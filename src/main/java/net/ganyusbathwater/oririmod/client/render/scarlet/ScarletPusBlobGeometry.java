package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Procedural 3D pus blob baker and batched pulsing cube emitter.
 * - Inspects true bone/cube geometry (ModelPart.Cube for vanilla, GeoCube for GeckoLib).
 * - Excludes flat/thin cubes (< 1.0 model pixel thickness along face normal) so they rely purely on Layer A.
 * - Insets candidate spots from face edges and verifies UV-mapped opacity against the base NativeImage.
 * - Places at most 2x2x2 (big, glowing) and 1x1x1 (small, non-glowing) pulsing pus blobs.
 * - Caches baked layouts per (bone identity, texture, seed bucket) so runtime cost is near-zero.
 */
public final class ScarletPusBlobGeometry {

    private static final int SEED_BUCKETS = 16;
    private static final float PIXEL = 1.0F / 16.0F;

    // Color tints (ARGB): big blobs glow bright pure yellow-pus, small blobs are duller non-glowing yellow
    private static final int BIG_BLOB_COLOR = 0xFFFFFFFF;
    private static final int SMALL_BLOB_COLOR = 0xFFD4C482;

    // Cached reflection handles for package-private ModelPart$Polygon / ModelPart$Vertex (Mojmap in NeoForge 1.21.1)
    private static boolean reflectionInit = false;
    private static boolean reflectionAvailable = false;
    @Nullable private static Field cubePolygonsField;
    @Nullable private static Field polygonVerticesField;
    @Nullable private static Field polygonNormalField;
    @Nullable private static Field vertexPosField;
    @Nullable private static Field vertexUField;
    @Nullable private static Field vertexVField;

    private static final Map<CacheKey, List<BakedPusBlob>> VANILLA_CACHE = new ConcurrentHashMap<>();
    private static final Map<CacheKey, List<BakedPusBlob>> GEO_CACHE = new ConcurrentHashMap<>();

    private ScarletPusBlobGeometry() {
    }

    private record CacheKey(int identityHash, ResourceLocation texture, int seedBucket) {
    }

    /**
     * All coordinates are stored in block units (model pixels / 16) in the local space of the owning bone/cube.
     */
    public record BakedPusBlob(
            float anchorX, float anchorY, float anchorZ,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            float nx, float ny, float nz,
            float sizeBlocks,
            boolean glowingBig,
            float uvOffsetU, float uvOffsetV,
            float pulsePhase,
            float pulseSpeed
    ) {
    }

    public static void clearCache() {
        VANILLA_CACHE.clear();
        GEO_CACHE.clear();
    }

    public static int seedBucket(long entitySeed) {
        return Math.floorMod(Long.hashCode(entitySeed), SEED_BUCKETS);
    }

    // -------------------------------------------------------------------------
    // Vanilla ModelPart Baking
    // -------------------------------------------------------------------------

    public static List<BakedPusBlob> getVanillaBlobs(
            ModelPart part,
            List<ModelPart.Cube> cubes,
            ResourceLocation baseTexture,
            @Nullable ScarletPusTextureCache.AlphaMask alphaMask,
            long entitySeed
    ) {
        int bucket = seedBucket(entitySeed);
        CacheKey key = new CacheKey(System.identityHashCode(part), baseTexture, bucket);
        return VANILLA_CACHE.computeIfAbsent(key, k -> bakeVanillaPart(cubes, alphaMask, k.identityHash(), bucket));
    }

    private static List<BakedPusBlob> bakeVanillaPart(
            List<ModelPart.Cube> cubes,
            @Nullable ScarletPusTextureCache.AlphaMask alphaMask,
            int partSalt,
            int bucket
    ) {
        initReflection();
        List<BakedPusBlob> result = new ArrayList<>();
        Random rng = new Random((long) partSalt * 31L + (long) bucket * 0x9E3779B97F4A7C15L);

        for (ModelPart.Cube cube : cubes) {
            float dx = Math.abs(cube.maxX - cube.minX);
            float dy = Math.abs(cube.maxY - cube.minY);
            float dz = Math.abs(cube.maxZ - cube.minZ);

            // Skip tiny/degenerate cubes completely
            if (Math.max(dx, Math.max(dy, dz)) < 1.25F) {
                continue;
            }

            if (reflectionAvailable) {
                try {
                    Object[] polygons = (Object[]) cubePolygonsField.get(cube);
                    if (polygons != null) {
                        for (Object poly : polygons) {
                            if (poly == null) continue;
                            Object[] verts = (Object[]) polygonVerticesField.get(poly);
                            Vector3f normal = (Vector3f) polygonNormalField.get(poly);
                            if (verts == null || verts.length < 4 || normal == null) continue;

                            Vector3f p0 = (Vector3f) vertexPosField.get(verts[0]);
                            Vector3f p1 = (Vector3f) vertexPosField.get(verts[1]);
                            Vector3f p2 = (Vector3f) vertexPosField.get(verts[2]);
                            Vector3f p3 = (Vector3f) vertexPosField.get(verts[3]);

                            float u0 = vertexUField.getFloat(verts[0]);
                            float v0 = vertexVField.getFloat(verts[0]);
                            float u1 = vertexUField.getFloat(verts[1]);
                            float v1 = vertexVField.getFloat(verts[1]);
                            float u2 = vertexUField.getFloat(verts[2]);
                            float v2 = vertexVField.getFloat(verts[2]);
                            float u3 = vertexUField.getFloat(verts[3]);
                            float v3 = vertexVField.getFloat(verts[3]);

                            // Normal thickness of this cube perpendicular to the face (in model pixels)
                            float thicknessPx = Math.abs(normal.x()) * dx + Math.abs(normal.y()) * dy + Math.abs(normal.z()) * dz;

                            sampleQuadForBlobs(
                                    result, rng, alphaMask,
                                    p0.x() * PIXEL, p0.y() * PIXEL, p0.z() * PIXEL,
                                    p1.x() * PIXEL, p1.y() * PIXEL, p1.z() * PIXEL,
                                    p2.x() * PIXEL, p2.y() * PIXEL, p2.z() * PIXEL,
                                    p3.x() * PIXEL, p3.y() * PIXEL, p3.z() * PIXEL,
                                    u0, v0, u1, v1, u2, v2, u3, v3,
                                    normal.x(), normal.y(), normal.z(),
                                    thicknessPx
                            );
                        }
                    }
                } catch (Exception e) {
                    OririMod.LOGGER.debug("[ScarletInfection] Failed reading ModelPart polygons: {}", e.getMessage());
                }
            }
        }

        return result.isEmpty() ? Collections.emptyList() : List.copyOf(result);
    }

    // -------------------------------------------------------------------------
    // GeckoLib GeoCube Baking
    // -------------------------------------------------------------------------

    public static List<BakedPusBlob> getGeoCubeBlobs(
            GeoCube cube,
            ResourceLocation baseTexture,
            @Nullable ScarletPusTextureCache.AlphaMask alphaMask,
            long entitySeed
    ) {
        int bucket = seedBucket(entitySeed);
        CacheKey key = new CacheKey(System.identityHashCode(cube), baseTexture, bucket);
        return GEO_CACHE.computeIfAbsent(key, k -> bakeGeoCube(cube, alphaMask, k.identityHash(), bucket));
    }

    private static List<BakedPusBlob> bakeGeoCube(
            GeoCube cube,
            @Nullable ScarletPusTextureCache.AlphaMask alphaMask,
            int cubeSalt,
            int bucket
    ) {
        List<BakedPusBlob> result = new ArrayList<>();
        Random rng = new Random((long) cubeSalt * 37L + (long) bucket * 0x9E3779B97F4A7C15L);

        float dx = (float) Math.abs(cube.size().x);
        float dy = (float) Math.abs(cube.size().y);
        float dz = (float) Math.abs(cube.size().z);

        if (Math.max(dx, Math.max(dy, dz)) < 1.25F) {
            return Collections.emptyList();
        }

        GeoQuad[] quads = cube.quads();
        if (quads == null) {
            return Collections.emptyList();
        }

        for (GeoQuad quad : quads) {
            if (quad == null) continue;
            GeoVertex[] verts = quad.vertices();
            Vector3f normal = quad.normal();
            if (verts == null || verts.length < 4 || normal == null) continue;

            Vector3f p0 = verts[0].position();
            Vector3f p1 = verts[1].position();
            Vector3f p2 = verts[2].position();
            Vector3f p3 = verts[3].position();

            float thicknessPx = Math.abs(normal.x()) * dx + Math.abs(normal.y()) * dy + Math.abs(normal.z()) * dz;

            // GeoVertex.position() is already in block units
            sampleQuadForBlobs(
                    result, rng, alphaMask,
                    p0.x(), p0.y(), p0.z(),
                    p1.x(), p1.y(), p1.z(),
                    p2.x(), p2.y(), p2.z(),
                    p3.x(), p3.y(), p3.z(),
                    verts[0].texU(), verts[0].texV(),
                    verts[1].texU(), verts[1].texV(),
                    verts[2].texU(), verts[2].texV(),
                    verts[3].texU(), verts[3].texV(),
                    normal.x(), normal.y(), normal.z(),
                    thicknessPx
            );
        }

        return result.isEmpty() ? Collections.emptyList() : List.copyOf(result);
    }

    // -------------------------------------------------------------------------
    // Shared Quad Sampling Logic (Thin-Bone Gate + UV-Alpha Verification)
    // -------------------------------------------------------------------------

    private static void sampleQuadForBlobs(
            List<BakedPusBlob> out,
            Random rng,
            @Nullable ScarletPusTextureCache.AlphaMask alphaMask,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3,
            float nx, float ny, float nz,
            float thicknessPx
    ) {
        // THIN-BONE GATE: bones thinner than 1.0 model pixel (Warden tendrils, Bee wings, capes)
        // never get 3D blobs; they receive only Layer A's alpha-masked 2D pus staining.
        if (thicknessPx < 1.0F) {
            return;
        }

        // Compute tangent edge vectors along the quad in block units
        float exU = x1 - x0, eyU = y1 - y0, ezU = z1 - z0;
        float exV = x3 - x0, eyV = y3 - y0, ezV = z3 - z0;

        float widthBlocks = (float) Math.sqrt(exU * exU + eyU * eyU + ezU * ezU);
        float heightBlocks = (float) Math.sqrt(exV * exV + eyV * eyV + ezV * ezV);

        float widthPx = widthBlocks * 16.0F;
        float heightPx = heightBlocks * 16.0F;

        if (widthPx < 1.25F || heightPx < 1.25F) {
            return;
        }

        // Normalize tangent & normal basis vectors
        float ux = exU / widthBlocks, uy = eyU / widthBlocks, uz = ezU / widthBlocks;
        float vx = exV / heightBlocks, vy = eyV / heightBlocks, vz = ezV / heightBlocks;
        float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen < 1.0E-4F) {
            return;
        }
        nx /= nLen;
        ny /= nLen;
        nz /= nLen;

        // Enforce a right-handed (u, v, n) tangent frame for consistent outward normals on all 6 faces
        float cx = uy * vz - uz * vy;
        float cy = uz * vx - ux * vz;
        float cz = ux * vy - uy * vx;
        float rvx = vx, rvy = vy, rvz = vz;
        if (cx * nx + cy * ny + cz * nz < 0.0F) {
            rvx = -vx;
            rvy = -vy;
            rvz = -vz;
        }

        // Number of candidate blobs scales gently with face area (capped so mobs look infected, not buried)
        float areaPx = widthPx * heightPx;
        int attempts = Math.min(4, Math.max(1, (int) (areaPx / 28.0F)));
        // Small faces still get a probabilistic chance for a single small blob
        if (areaPx < 24.0F && rng.nextFloat() > 0.42F) {
            return;
        }

        List<float[]> placedUV = new ArrayList<>(attempts);

        for (int i = 0; i < attempts; i++) {
            // Decide big glowing (2x2x2 px) vs small non-glowing (1x1x1 px)
            boolean canPlaceBig = widthPx >= 2.6F && heightPx >= 2.6F && thicknessPx >= 2.0F;
            boolean isBig = canPlaceBig && rng.nextFloat() < 0.34F;
            float sizePx = isBig ? 2.0F : 1.0F;

            // Margin inset so blobs never overhang off the edge of a thin bone
            float marginS = (sizePx * 0.5F + 0.15F) / widthPx;
            float marginT = (sizePx * 0.5F + 0.15F) / heightPx;
            if (marginS >= 0.48F || marginT >= 0.48F) {
                continue;
            }

            float s = marginS + rng.nextFloat() * (1.0F - 2.0F * marginS);
            float t = marginT + rng.nextFloat() * (1.0F - 2.0F * marginT);

            // Prevent overlapping blobs on the same face
            float minDistPx = sizePx + 0.75F;
            boolean overlaps = false;
            for (float[] prev : placedUV) {
                float dpxU = (s - prev[0]) * widthPx;
                float dpxV = (t - prev[1]) * heightPx;
                if (dpxU * dpxU + dpxV * dpxV < minDistPx * minDistPx) {
                    overlaps = true;
                    break;
                }
            }
            if (overlaps) {
                continue;
            }

            // UV-ALPHA VERIFICATION: verify center + 4 corners of the blob's UV footprint are opaque
            if (alphaMask != null) {
                float halfS = (sizePx * 0.45F) / widthPx;
                float halfT = (sizePx * 0.45F) / heightPx;
                if (!isFootprintOpaque(alphaMask, u0, v0, u1, v1, u2, v2, u3, v3, s, t, halfS, halfT)) {
                    continue;
                }
            }

            // Bilinear 3D anchor position on the face
            float ax = bilerp(x0, x1, x2, x3, s, t);
            float ay = bilerp(y0, y1, y2, y3, s, t);
            float az = bilerp(z0, z1, z2, z3, s, t);

            float uvOffU = rng.nextInt(14) * PIXEL;
            float uvOffV = rng.nextInt(14) * PIXEL;
            float phase = rng.nextFloat() * Mth.TWO_PI;
            float speed = 0.12F + rng.nextFloat() * 0.08F;

            out.add(new BakedPusBlob(
                    ax, ay, az,
                    ux, uy, uz,
                    rvx, rvy, rvz,
                    nx, ny, nz,
                    sizePx * PIXEL,
                    isBig,
                    uvOffU, uvOffV,
                    phase, speed
            ));
            placedUV.add(new float[]{s, t});
        }
    }

    private static boolean isFootprintOpaque(
            ScarletPusTextureCache.AlphaMask mask,
            float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3,
            float s, float t, float halfS, float halfT
    ) {
        if (!mask.isOpaqueUV(bilerp(u0, u1, u2, u3, s, t), bilerp(v0, v1, v2, v3, s, t))) return false;
        if (!mask.isOpaqueUV(bilerp(u0, u1, u2, u3, s - halfS, t - halfT), bilerp(v0, v1, v2, v3, s - halfS, t - halfT))) return false;
        if (!mask.isOpaqueUV(bilerp(u0, u1, u2, u3, s + halfS, t - halfT), bilerp(v0, v1, v2, v3, s + halfS, t - halfT))) return false;
        if (!mask.isOpaqueUV(bilerp(u0, u1, u2, u3, s + halfS, t + halfT), bilerp(v0, v1, v2, v3, s + halfS, t + halfT))) return false;
        if (!mask.isOpaqueUV(bilerp(u0, u1, u2, u3, s - halfS, t + halfT), bilerp(v0, v1, v2, v3, s - halfS, t + halfT))) return false;
        return true;
    }

    private static float bilerp(float c0, float c1, float c2, float c3, float s, float t) {
        float top = c0 + (c1 - c0) * s;
        float bottom = c3 + (c2 - c3) * s;
        return top + (bottom - top) * t;
    }

    // -------------------------------------------------------------------------
    // Batched Pulsing 3D Blob Emitter
    // -------------------------------------------------------------------------

    /**
     * Emits blobs for a bone into a single VertexConsumer, filtered by {@code glowingBigPass}.
     * Splitting big-glow and small-lit into two sequential passes ensures compatibility with vanilla
     * MultiBufferSource.BufferSource (e.g. Inventory/Curios GUI rendering) where only one non-fixed
     * shared BufferBuilder can be active at a time.
     */
    public static void emitBlobsPass(
            PoseStack.Pose pose,
            List<BakedPusBlob> blobs,
            VertexConsumer consumer,
            boolean glowingBigPass,
            int entityPackedLight,
            int packedOverlay,
            float ageInTicks
    ) {
        int light = glowingBigPass ? LightTexture.FULL_BRIGHT : entityPackedLight;
        int overlay = glowingBigPass ? OverlayTexture.NO_OVERLAY : packedOverlay;
        int color = glowingBigPass ? BIG_BLOB_COLOR : SMALL_BLOB_COLOR;

        for (int i = 0, len = blobs.size(); i < len; i++) {
            BakedPusBlob blob = blobs.get(i);
            if (blob.glowingBig() != glowingBigPass) {
                continue;
            }

            // Gentle organic pulse
            float pulse = 1.0F + 0.10F * Mth.sin(ageInTicks * blob.pulseSpeed() + blob.pulsePhase());
            float halfW = blob.sizeBlocks() * 0.5F * pulse;
            float embedIn = blob.sizeBlocks() * 0.35F;
            float protrudeOut = blob.sizeBlocks() * 0.65F * pulse;

            emitOrientedBox(pose, consumer, blob, halfW, embedIn, protrudeOut, color, overlay, light);
        }
    }

    private static void emitOrientedBox(
            PoseStack.Pose pose,
            VertexConsumer vc,
            BakedPusBlob b,
            float halfW,
            float embedIn,
            float protrudeOut,
            int color,
            int overlay,
            int light
    ) {
        float ux = b.ux() * halfW, uy = b.uy() * halfW, uz = b.uz() * halfW;
        float vx = b.vx() * halfW, vy = b.vy() * halfW, vz = b.vz() * halfW;

        // Inner base (embedded into skin) and outer cap (protruding along normal)
        float bx = b.anchorX() - b.nx() * embedIn;
        float by = b.anchorY() - b.ny() * embedIn;
        float bz = b.anchorZ() - b.nz() * embedIn;

        float tx = b.anchorX() + b.nx() * protrudeOut;
        float ty = b.anchorY() + b.ny() * protrudeOut;
        float tz = b.anchorZ() + b.nz() * protrudeOut;

        // 8 corners: 0..3 bottom, 4..7 top
        float b0x = bx - ux - vx, b0y = by - uy - vy, b0z = bz - uz - vz;
        float b1x = bx + ux - vx, b1y = by + uy - vy, b1z = bz + uz - vz;
        float b2x = bx + ux + vx, b2y = by + uy + vy, b2z = bz + uz + vz;
        float b3x = bx - ux + vx, b3y = by - uy + vy, b3z = bz - uz + vz;

        float t0x = tx - ux - vx, t0y = ty - uy - vy, t0z = tz - uz - vz;
        float t1x = tx + ux - vx, t1y = ty + uy - vy, t1z = tz + uz - vz;
        float t2x = tx + ux + vx, t2y = ty + uy + vy, t2z = tz + uz + vz;
        float t3x = tx - ux + vx, t3y = ty - uy + vy, t3z = tz - uz + vz;

        float uMin = b.uvOffsetU();
        float vMin = b.uvOffsetV();
        float uvSpan = b.glowingBig() ? (2.0F * PIXEL) : PIXEL;
        float uMax = Math.min(1.0F, uMin + uvSpan);
        float vMax = Math.min(1.0F, vMin + uvSpan);

        // Top (outer cap facing +N)
        emitQuad(pose, vc, t0x, t0y, t0z, t1x, t1y, t1z, t2x, t2y, t2z, t3x, t3y, t3z,
                b.nx(), b.ny(), b.nz(), uMin, vMin, uMax, vMax, color, overlay, light);

        // 4 side faces (+U, -U, +V, -V)
        emitQuad(pose, vc, b1x, b1y, b1z, b2x, b2y, b2z, t2x, t2y, t2z, t1x, t1y, t1z,
                b.ux(), b.uy(), b.uz(), uMin, vMin, uMax, vMax, color, overlay, light);
        emitQuad(pose, vc, b3x, b3y, b3z, b0x, b0y, b0z, t0x, t0y, t0z, t3x, t3y, t3z,
                -b.ux(), -b.uy(), -b.uz(), uMin, vMin, uMax, vMax, color, overlay, light);
        emitQuad(pose, vc, b2x, b2y, b2z, b3x, b3y, b3z, t3x, t3y, t3z, t2x, t2y, t2z,
                b.vx(), b.vy(), b.vz(), uMin, vMin, uMax, vMax, color, overlay, light);
        emitQuad(pose, vc, b0x, b0y, b0z, b1x, b1y, b1z, t1x, t1y, t1z, t0x, t0y, t0z,
                -b.vx(), -b.vy(), -b.vz(), uMin, vMin, uMax, vMax, color, overlay, light);
    }

    private static void emitQuad(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            float uMin, float vMin, float uMax, float vMax,
            int color, int overlay, int light
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(color).setUv(uMin, vMin).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(color).setUv(uMax, vMin).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(color).setUv(uMax, vMax).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(color).setUv(uMin, vMax).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void initReflection() {
        if (reflectionInit) {
            return;
        }
        reflectionInit = true;
        try {
            cubePolygonsField = ModelPart.Cube.class.getDeclaredField("polygons");
            cubePolygonsField.setAccessible(true);

            Class<?> polygonClass = Class.forName("net.minecraft.client.model.geom.ModelPart$Polygon");
            polygonVerticesField = polygonClass.getDeclaredField("vertices");
            polygonVerticesField.setAccessible(true);
            polygonNormalField = polygonClass.getDeclaredField("normal");
            polygonNormalField.setAccessible(true);

            Class<?> vertexClass = Class.forName("net.minecraft.client.model.geom.ModelPart$Vertex");
            vertexPosField = vertexClass.getDeclaredField("pos");
            vertexPosField.setAccessible(true);
            vertexUField = vertexClass.getDeclaredField("u");
            vertexUField.setAccessible(true);
            vertexVField = vertexClass.getDeclaredField("v");
            vertexVField.setAccessible(true);

            reflectionAvailable = true;
        } catch (Exception e) {
            OririMod.LOGGER.warn("[ScarletInfection] Could not access ModelPart$Polygon fields for vanilla 3D pus blobs: {}", e.getMessage());
            reflectionAvailable = false;
        }
    }
}
