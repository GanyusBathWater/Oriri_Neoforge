package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.client.render.ModRenderTypes;
import net.ganyusbathwater.oririmod.client.render.rift.IrisCompatHelper;
import net.ganyusbathwater.oririmod.entity.custom.PlanetaryDebrisEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Quaternionf;

/**
 * Renders spinning cloned terrain blocks for Saturn and Vortex.
 * Adds a crisp crimson-violet warning aura on Vortex hazard blocks so players can easily react and dodge.
 */
public final class PlanetaryDebrisRenderer extends EntityRenderer<PlanetaryDebrisEntity> {

    private final Quaternionf tmpCamRot = new Quaternionf();

    public PlanetaryDebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(PlanetaryDebrisEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        float time = entity.tickCount + partialTick;
        float rot = time * entity.getSpinSpeed();

        // High-visibility warning glow for Vortex hazard blocks (especially strong during telegraph!)
        if (entity.isHazard()) {
            boolean telegraphing = entity.tickCount < entity.getTelegraphTicks();
            float pulse = telegraphing ? (0.75f + 0.25f * Mth.sin(time * 0.9f)) : 0.55f;
            poseStack.pushPose();
            tmpCamRot.set(this.entityRenderDispatcher.camera.rotation());
            poseStack.mulPose(tmpCamRot);
            PlanetaryMeshCache.emitRadialGlow(bufferSource.getBuffer(ModRenderTypes.getAdditiveFlare()),
                    poseStack.last().pose(), 0.45f, telegraphing ? 1.85f : 1.35f, 20,
                    1.0f, 0.22f, 0.55f, pulse * 0.72f);
            poseStack.popPose();
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(rot));
        poseStack.mulPose(Axis.XP.rotationDegrees(rot * 0.7f));
        poseStack.translate(-0.5, -0.5, -0.5);

        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        dispatcher.renderSingleBlock(entity.getBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(PlanetaryDebrisEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
