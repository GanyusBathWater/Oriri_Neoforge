package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.entity.custom.PusMineEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Procedural pulsing pus-blob proximity mine renderer for PusMineEntity.
 * Uses ScarletPusTextureCache.PUS_BLOB_TEXTURE and swells/flashes rapidly right before detonation.
 */
public class PusMineRenderer extends EntityRenderer<PusMineEntity> {

    public PusMineRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.30F;
    }

    @Override
    public ResourceLocation getTextureLocation(PusMineEntity entity) {
        return ScarletPusTextureCache.PUS_BLOB_TEXTURE;
    }

    @Override
    public void render(
            PusMineEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);

        float age = entity.tickCount + partialTick;
        float baseScale = entity.getVisualScale();
        float scale = baseScale * (1.0F + 0.09F * Mth.sin(age * 0.24F));
        boolean flashWhite = false;

        if (entity.isDetonating()) {
            float progress = Mth.clamp((entity.getFuseTicks() + partialTick) / (float) PusMineEntity.MAX_FUSE_TICKS, 0.0F, 1.0F);
            scale = baseScale * (1.0F + progress * 0.58F + 0.10F * Mth.sin(age * 1.4F));
            flashWhite = ((entity.getFuseTicks() / 2) % 2) == 0;
        }

        int overlay = OverlayTexture.pack(OverlayTexture.u(flashWhite ? 1.0F : 0.0F), OverlayTexture.v(false));
        VertexConsumer vc = bufferSource.getBuffer(
                RenderType.entityCutoutNoCull(ScarletPusTextureCache.PUS_BLOB_TEXTURE));

        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        PoseStack.Pose pose = poseStack.last();

        // Main squashed glowing pus sac
        AbscessHeartRenderer.emitTexturedBox(
                pose, vc,
                -0.23F, 0.00F, -0.23F,
                0.23F, 0.34F, 0.23F,
                0xFFFFFFFF, overlay, LightTexture.FULL_BRIGHT
        );
        // Top glowing pustule
        AbscessHeartRenderer.emitTexturedBox(
                pose, vc,
                -0.11F, 0.31F, -0.11F,
                0.11F, 0.47F, 0.11F,
                0xFFFFFFFF, overlay, LightTexture.FULL_BRIGHT
        );
        // 4 small side pus bumps
        AbscessHeartRenderer.emitTexturedBox(
                pose, vc,
                0.18F, 0.04F, -0.09F,
                0.31F, 0.20F, 0.09F,
                0xFFE5D47A, overlay, packedLight
        );
        AbscessHeartRenderer.emitTexturedBox(
                pose, vc,
                -0.31F, 0.04F, -0.09F,
                -0.18F, 0.20F, 0.09F,
                0xFFE5D47A, overlay, packedLight
        );
        AbscessHeartRenderer.emitTexturedBox(
                pose, vc,
                -0.09F, 0.04F, 0.18F,
                0.09F, 0.20F, 0.31F,
                0xFFE5D47A, overlay, packedLight
        );
        AbscessHeartRenderer.emitTexturedBox(
                pose, vc,
                -0.09F, 0.04F, -0.31F,
                0.09F, 0.20F, -0.18F,
                0xFFE5D47A, overlay, packedLight
        );

        poseStack.popPose();
    }
}
