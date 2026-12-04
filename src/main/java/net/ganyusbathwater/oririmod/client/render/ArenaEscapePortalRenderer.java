package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.block.custom.TeleporterBlock;
import net.ganyusbathwater.oririmod.block.entity.TeleporterBlockEntity;
import net.ganyusbathwater.oririmod.entity.ArenaEscapePortalEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders the arena escape portal using the existing oririmod:teleporter GeckoLib block entity model,
 * rotated so its open side faces into the arena room.
 */
public class ArenaEscapePortalRenderer extends EntityRenderer<ArenaEscapePortalEntity> {

    private TeleporterBlockEntity cachedTeleporter;

    public ArenaEscapePortalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ArenaEscapePortalEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);

        Direction facing = entity.getPortalFacing();
        int rotation = Mth.floor((facing.toYRot() * 8.0F / 360.0F) + 0.5F) & 7;
        BlockState state = ModBlocks.TELEPORTER_BLOCK.get().defaultBlockState()
                .setValue(TeleporterBlock.ROTATION, rotation);

        if (this.cachedTeleporter == null || this.cachedTeleporter.getLevel() != entity.level()) {
            this.cachedTeleporter = new TeleporterBlockEntity(entity.blockPosition(), state);
            this.cachedTeleporter.setLevel(entity.level());
            CompoundTag tag = new CompoundTag();
            tag.putString("State", TeleporterBlockEntity.TeleporterState.IDLE.name());
            tag.putInt("BaseColor", 0x00E5FF);
            this.cachedTeleporter.loadCustomOnly(tag, entity.level().registryAccess());
        } else {
            this.cachedTeleporter.setBlockState(state);
        }

        BlockEntityRenderer<TeleporterBlockEntity> ber =
                Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(this.cachedTeleporter);
        if (ber != null) {
            poseStack.pushPose();
            poseStack.translate(-0.5D, 0.0D, -0.5D);
            ber.render(this.cachedTeleporter, partialTicks, poseStack, buffer, 0xF000F0, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ArenaEscapePortalEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
