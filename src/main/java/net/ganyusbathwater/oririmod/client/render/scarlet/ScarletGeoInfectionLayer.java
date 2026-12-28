package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Universal Scarlet infection GeoRenderLayer for all GeckoLib GeoEntityRenderers.
 *
 * Uses GeckoLib's exact 3-phase pipeline:
 * 1) preRender(...): prepares the composite multi-layer texture mask (base + scales/hair/fins/clothes).
 * 2) renderForBone(...): invoked inside GeoEntityRenderer.renderRecursively IMMEDIATELY after renderCubesOfBone
 *    with the exact final bone PoseStack (including custom preRender, applyRotations, body yaw/tilt, swimming,
 *    ceiling flip, baby scaling, and all parent bone + procedural physics animations like Lamia tail/hair!).
 *    Captures each cube's exact world-aligned PoseStack.Pose without interrupting GeckoLib's active VertexConsumer.
 * 3) render(...): renders Layer A (composite alpha-masked 2D pus stain via reRender) and flushes all captured
 *    Layer B 3D pulsing pus blobs in two batched draw calls (glowing 2x2x2 + lit 1x1x1).
 */
public class ScarletGeoInfectionLayer<T extends Entity & GeoAnimatable> extends GeoRenderLayer<T> {

    private record RecordedGeoCube(PoseStack.Pose pose, List<ScarletPusBlobGeometry.BakedPusBlob> blobs) {
    }

    private final List<RecordedGeoCube> recordedCubes = new ArrayList<>(64);
    private boolean activeThisRender = false;
    @Nullable private ResourceLocation activeBaseTexture = null;
    @Nullable private ScarletPusTextureCache.Entry activeTexEntry = null;
    private long activeEntitySeed = 0L;

    public ScarletGeoInfectionLayer(GeoRenderer<T> entityRendererIn) {
        super(entityRendererIn);
    }

    @Override
    public void preRender(
            PoseStack poseStack,
            T animatable,
            BakedGeoModel bakedModel,
            @Nullable RenderType renderType,
            MultiBufferSource bufferSource,
            @Nullable VertexConsumer buffer,
            float partialTick,
            int packedLight,
            int packedOverlay
    ) {
        this.recordedCubes.clear();
        this.activeThisRender = false;
        this.activeBaseTexture = null;
        this.activeTexEntry = null;

        if (!(animatable instanceof LivingEntity living)) {
            return;
        }
        if (living.isInvisible() || !ScarletInfectionManager.isInfected(living)) {
            return;
        }

        ResourceLocation baseTexture = this.getTextureResource(animatable);
        if (baseTexture == null) {
            return;
        }

        List<ResourceLocation> allTextures = ScarletGeoTextureResolver.resolveEntityTextures(this.getRenderer(), baseTexture);
        this.activeBaseTexture = baseTexture;
        this.activeTexEntry = ScarletPusTextureCache.getOrCreateComposite(allTextures);
        this.activeEntitySeed = ScarletInfectionManager.getVisualSeed(living);
        this.activeThisRender = true;
    }

    @Override
    public void renderForBone(
            PoseStack poseStack,
            T animatable,
            GeoBone bone,
            RenderType renderType,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            float partialTick,
            int packedLight,
            int packedOverlay
    ) {
        if (!this.activeThisRender || this.activeBaseTexture == null || this.activeTexEntry == null) {
            return;
        }
        if (bone.isHidden() || Boolean.TRUE.equals(bone.shouldNeverRender())) {
            return;
        }

        List<GeoCube> cubes = bone.getCubes();
        if (cubes == null || cubes.isEmpty()) {
            return;
        }

        for (int i = 0, len = cubes.size(); i < len; i++) {
            GeoCube cube = cubes.get(i);
            List<ScarletPusBlobGeometry.BakedPusBlob> blobs = ScarletPusBlobGeometry.getGeoCubeBlobs(
                    cube,
                    this.activeBaseTexture,
                    this.activeTexEntry.alphaMask(),
                    this.activeEntitySeed
            );
            if (!blobs.isEmpty()) {
                poseStack.pushPose();
                RenderUtil.translateToPivotPoint(poseStack, cube);
                RenderUtil.rotateMatrixAroundCube(poseStack, cube);
                RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
                this.recordedCubes.add(new RecordedGeoCube(poseStack.last().copy(), blobs));
                poseStack.popPose();
            }
        }
    }

    @Override
    public void render(
            PoseStack poseStack,
            T animatable,
            BakedGeoModel bakedModel,
            RenderType renderType,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            float partialTick,
            int packedLight,
            int packedOverlay
    ) {
        try {
            if (!this.activeThisRender || this.activeTexEntry == null || !(animatable instanceof LivingEntity living)) {
                return;
            }

            // Layer A: Composite alpha-masked 2D pus staining re-rendered over the exact animated GeckoLib model
            if (this.activeTexEntry.pusMaskTexture() != null) {
                RenderType maskRenderType = RenderType.entityCutoutNoCullZOffset(this.activeTexEntry.pusMaskTexture());
                VertexConsumer maskBuffer = bufferSource.getBuffer(maskRenderType);
                this.getRenderer().reRender(
                        bakedModel,
                        poseStack,
                        bufferSource,
                        animatable,
                        maskRenderType,
                        maskBuffer,
                        partialTick,
                        packedLight,
                        packedOverlay,
                        0xFFFFFFFF
                );
            }

            // Layer B: Emit all bone-captured pulsing 3D pus blobs in two sequential single-buffer passes
            if (!this.recordedCubes.isEmpty()) {
                float ageInTicks = living.tickCount + partialTick;
                VertexConsumer bigGlowConsumer = bufferSource.getBuffer(
                        RenderType.entityTranslucentEmissive(ScarletPusTextureCache.PUS_BLOB_TEXTURE)
                );
                for (int i = 0, len = this.recordedCubes.size(); i < len; i++) {
                    RecordedGeoCube rec = this.recordedCubes.get(i);
                    ScarletPusBlobGeometry.emitBlobsPass(
                            rec.pose(),
                            rec.blobs(),
                            bigGlowConsumer,
                            true,
                            packedLight,
                            packedOverlay,
                            ageInTicks
                    );
                }

                VertexConsumer smallLitConsumer = bufferSource.getBuffer(
                        RenderType.entityCutoutNoCull(ScarletPusTextureCache.PUS_BLOB_TEXTURE)
                );
                for (int i = 0, len = this.recordedCubes.size(); i < len; i++) {
                    RecordedGeoCube rec = this.recordedCubes.get(i);
                    ScarletPusBlobGeometry.emitBlobsPass(
                            rec.pose(),
                            rec.blobs(),
                            smallLitConsumer,
                            false,
                            packedLight,
                            packedOverlay,
                            ageInTicks
                    );
                }
            }
        } finally {
            this.recordedCubes.clear();
            this.activeThisRender = false;
            this.activeBaseTexture = null;
            this.activeTexEntry = null;
        }
    }
}
