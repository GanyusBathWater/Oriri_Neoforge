package net.ganyusbathwater.oririmod.client.render.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.custom.ForcefieldEmitterBlock;
import net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity;
import net.ganyusbathwater.oririmod.client.model.block.ForcefieldEmitterModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class ForcefieldEmitterRenderer extends GeoBlockRenderer<ForcefieldEmitterBlockEntity> {
    public ForcefieldEmitterRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(new ForcefieldEmitterModel());
        
        // Add layer for the colored crystal
        addRenderLayer(new GeoRenderLayer<ForcefieldEmitterBlockEntity>(this) {
            private final ResourceLocation CRYSTAL_TEXTURE = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/block/forcefield_emitter_crystal.png");

            @Override
            public void render(PoseStack poseStack, ForcefieldEmitterBlockEntity animatable, software.bernie.geckolib.cache.object.BakedGeoModel bakedModel, RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (!animatable.isActive() && animatable.getVariant() != net.ganyusbathwater.oririmod.block.custom.ForcefieldVariant.REPELLENT) {
                    return; // Don't render glowing crystal if inactive (unless Repellent)
                }
                
                RenderType customRenderType = RenderType.entityTranslucentEmissive(CRYSTAL_TEXTURE);
                VertexConsumer customBuffer = bufferSource.getBuffer(customRenderType);
                
                getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, customRenderType, customBuffer, partialTick, packedLight, packedOverlay, animatable.getVariant().getColor());
            }
        });
    }

    @Override
    protected Direction getFacing(ForcefieldEmitterBlockEntity block) {
        BlockState state = block.getBlockState();
        return state.hasProperty(ForcefieldEmitterBlock.FACING)
                ? state.getValue(ForcefieldEmitterBlock.FACING)
                : Direction.UP;
    }

    @Override
    protected void rotateBlock(Direction facing, PoseStack poseStack) {
        switch (facing) {
            case DOWN -> {
                poseStack.translate(0.0, 1.0, 0.0);
                poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
            }
            case NORTH -> {
                poseStack.translate(0.0, 0.5, 0.5);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            }
            case SOUTH -> {
                poseStack.translate(0.0, 0.5, -0.5);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            }
            case EAST -> {
                poseStack.translate(-0.5, 0.5, 0.0);
                poseStack.mulPose(Axis.ZP.rotationDegrees(-90.0F));
            }
            case WEST -> {
                poseStack.translate(0.5, 0.5, 0.0);
                poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
            }
            case UP -> {
                // Default floor-mounted orientation
            }
        }
    }

    @Override
    public void actuallyRender(PoseStack poseStack, ForcefieldEmitterBlockEntity animatable, software.bernie.geckolib.cache.object.BakedGeoModel model, RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }
}
