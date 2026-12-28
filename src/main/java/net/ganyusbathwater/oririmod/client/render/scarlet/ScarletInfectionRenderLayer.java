package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * Universal Scarlet infection overlay RenderLayer for all vanilla/modded LivingEntityRenderers.
 * - Layer A: Alpha-masked 2D yellow pus staining over all opaque texels (zero Z-fighting, Iris-safe, covers thin bones cleanly).
 * - Layer B: Bone-anchored, UV-alpha-verified 3D pulsing pus blobs (big 2x2x2 glowing emissive, small 1x1x1 normally lit).
 */
public class ScarletInfectionRenderLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public ScarletInfectionRenderLayer(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (entity.isInvisible() || !ScarletInfectionManager.shouldRenderInfectedOverlay(entity)) {
            return;
        }

        ResourceLocation baseTexture = this.getTextureLocation(entity);
        ScarletPusTextureCache.Entry texEntry = ScarletPusTextureCache.getOrCreate(baseTexture);
        int packedOverlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        long entitySeed = ScarletInfectionManager.getVisualSeed(entity);

        // Pass 1 (Layer A): Render alpha-masked 2D pus staining while ModelPartMixin captures every bone's animated pose
        ScarletBlobCollector.begin();
        try {
            if (texEntry.pusMaskTexture() != null) {
                VertexConsumer maskConsumer = bufferSource.getBuffer(
                        RenderType.entityCutoutNoCullZOffset(texEntry.pusMaskTexture())
                );
                this.getParentModel().renderToBuffer(poseStack, maskConsumer, packedLight, packedOverlay);
            } else {
                // Even if base texture couldn't be read, run a no-op pass to capture animated bone poses for 3D blobs
                this.getParentModel().renderToBuffer(poseStack, NOOP_CONSUMER, packedLight, packedOverlay);
            }
        } finally {
            List<ScarletBlobCollector.RecordedPart> parts = ScarletBlobCollector.end();
            if (!parts.isEmpty()) {
                // Collect baked blob lists once, then emit in TWO sequential single-buffer passes
                // (required for vanilla BufferSource / GUI inventory rendering!)
                int partCount = parts.size();
                @SuppressWarnings("unchecked")
                List<ScarletPusBlobGeometry.BakedPusBlob>[] bakedPerPart = new List[partCount];
                boolean anyBlobs = false;
                for (int i = 0; i < partCount; i++) {
                    ScarletBlobCollector.RecordedPart rec = parts.get(i);
                    List<ScarletPusBlobGeometry.BakedPusBlob> blobs = ScarletPusBlobGeometry.getVanillaBlobs(
                            rec.part(),
                            rec.cubes(),
                            baseTexture,
                            texEntry.alphaMask(),
                            entitySeed
                    );
                    bakedPerPart[i] = blobs;
                    if (!blobs.isEmpty()) {
                        anyBlobs = true;
                    }
                }

                if (anyBlobs) {
                    // Pass 2A: Glowing 2x2x2 blobs
                    VertexConsumer bigGlowConsumer = bufferSource.getBuffer(
                            RenderType.entityTranslucentEmissive(ScarletPusTextureCache.PUS_BLOB_TEXTURE)
                    );
                    for (int i = 0; i < partCount; i++) {
                        if (!bakedPerPart[i].isEmpty()) {
                            ScarletPusBlobGeometry.emitBlobsPass(
                                    parts.get(i).pose(),
                                    bakedPerPart[i],
                                    bigGlowConsumer,
                                    true,
                                    packedLight,
                                    packedOverlay,
                                    ageInTicks
                            );
                        }
                    }

                    // Pass 2B: Normally lit 1x1x1 blobs
                    VertexConsumer smallLitConsumer = bufferSource.getBuffer(
                            RenderType.entityCutoutNoCull(ScarletPusTextureCache.PUS_BLOB_TEXTURE)
                    );
                    for (int i = 0; i < partCount; i++) {
                        if (!bakedPerPart[i].isEmpty()) {
                            ScarletPusBlobGeometry.emitBlobsPass(
                                    parts.get(i).pose(),
                                    bakedPerPart[i],
                                    smallLitConsumer,
                                    false,
                                    packedLight,
                                    packedOverlay,
                                    ageInTicks
                            );
                        }
                    }
                }
            }
        }
    }

    private static final VertexConsumer NOOP_CONSUMER = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };
}
