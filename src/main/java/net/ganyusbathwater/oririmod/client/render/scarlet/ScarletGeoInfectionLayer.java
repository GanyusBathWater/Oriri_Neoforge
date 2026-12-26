package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

import java.util.List;

/**
 * Universal Scarlet infection GeoRenderLayer for all GeckoLib GeoEntityRenderers.
 * Provides identical Layer A (alpha-masked 2D pus staining) and Layer B (bone-anchored pulsing 3D blobs)
 * for OririMod's custom GeckoLib mobs.
 */
public class ScarletGeoInfectionLayer<T extends Entity & GeoAnimatable> extends GeoRenderLayer<T> {

    public ScarletGeoInfectionLayer(GeoRenderer<T> entityRendererIn) {
        super(entityRendererIn);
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
        ScarletPusTextureCache.Entry texEntry = ScarletPusTextureCache.getOrCreate(baseTexture);

        // Layer A: Alpha-masked 2D pus staining re-rendered over the exact animated GeckoLib model
        if (texEntry.pusMaskTexture() != null) {
            RenderType maskRenderType = RenderType.entityCutoutNoCullZOffset(texEntry.pusMaskTexture());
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

        // Layer B: Walk animated GeoBone hierarchy and emit batched 3D pus blobs
        VertexConsumer bigGlowConsumer = bufferSource.getBuffer(
                RenderType.entityTranslucentEmissive(ScarletPusTextureCache.PUS_BLOB_TEXTURE)
        );
        VertexConsumer smallLitConsumer = bufferSource.getBuffer(
                RenderType.entityCutoutNoCull(ScarletPusTextureCache.PUS_BLOB_TEXTURE)
        );

        long entitySeed = ScarletInfectionManager.getVisualSeed(living);
        float ageInTicks = living.tickCount + partialTick;

        for (GeoBone rootBone : bakedModel.topLevelBones()) {
            renderBoneBlobs(
                    poseStack,
                    rootBone,
                    baseTexture,
                    texEntry.alphaMask(),
                    entitySeed,
                    bigGlowConsumer,
                    smallLitConsumer,
                    packedLight,
                    packedOverlay,
                    ageInTicks
            );
        }
    }

    private void renderBoneBlobs(
            PoseStack poseStack,
            GeoBone bone,
            ResourceLocation baseTexture,
            ScarletPusTextureCache.AlphaMask alphaMask,
            long entitySeed,
            VertexConsumer bigGlowConsumer,
            VertexConsumer smallLitConsumer,
            int packedLight,
            int packedOverlay,
            float ageInTicks
    ) {
        poseStack.pushPose();
        RenderUtil.prepMatrixForBone(poseStack, bone);

        if (!bone.isHidden() && !Boolean.TRUE.equals(bone.shouldNeverRender())) {
            for (GeoCube cube : bone.getCubes()) {
                List<ScarletPusBlobGeometry.BakedPusBlob> blobs = ScarletPusBlobGeometry.getGeoCubeBlobs(
                        cube,
                        baseTexture,
                        alphaMask,
                        entitySeed
                );
                if (!blobs.isEmpty()) {
                    poseStack.pushPose();
                    RenderUtil.translateToPivotPoint(poseStack, cube);
                    RenderUtil.rotateMatrixAroundCube(poseStack, cube);
                    RenderUtil.translateAwayFromPivotPoint(poseStack, cube);

                    ScarletPusBlobGeometry.emitBlobs(
                            poseStack.last(),
                            blobs,
                            bigGlowConsumer,
                            smallLitConsumer,
                            packedLight,
                            packedOverlay,
                            ageInTicks
                    );
                    poseStack.popPose();
                }
            }
        }

        if (!bone.isHidingChildren()) {
            for (GeoBone child : bone.getChildBones()) {
                renderBoneBlobs(
                        poseStack,
                        child,
                        baseTexture,
                        alphaMask,
                        entitySeed,
                        bigGlowConsumer,
                        smallLitConsumer,
                        packedLight,
                        packedOverlay,
                        ageInTicks
                );
            }
        }

        poseStack.popPose();
    }
}
