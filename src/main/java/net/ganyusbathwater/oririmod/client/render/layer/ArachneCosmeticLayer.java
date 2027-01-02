package net.ganyusbathwater.oririmod.client.render.layer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.ganyusbathwater.oririmod.event.CosmeticPlayerRenderEventHandler;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import top.theillusivec4.curios.api.CuriosApi;

public class ArachneCosmeticLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public ArachneCosmeticLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> pRenderer) {
        super(pRenderer);
    }

    private boolean hasCurioEquipped(Player player, Item item) {
        return CuriosApi.getCuriosInventory(player)
                .map(inv -> inv.findFirstCurio(item).isPresent())
                .orElse(false);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (player.isSpectator()) return;

        if (!net.ganyusbathwater.oririmod.race.RaceHelper.hasCosmeticOrRace(player, ModItems.ARACHNE_ESSENCE.get(), net.ganyusbathwater.oririmod.race.PlayerRace.ARACHNE)) {
            return;
        }

        if (CosmeticPlayerRenderEventHandler.ARACHNE_COSMETIC_RENDERER != null) {
            poseStack.pushPose();
            // Counteract the +0.125F world-space upper-body lift so the spider feet stay on the ground (y = 0)
            // In PlayerModel space (before scale(-1, -1, 1)), +Y points downward.
            float climbBlend = net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager
                    .getInterpolatedClimbBlend(player, partialTick);
            if (!player.isVisuallySwimming() && !player.isFallFlying()) {
                float standingCounter = (1.0F - climbBlend)
                        * net.ganyusbathwater.oririmod.item.custom.cosmetic.ArachneEssenceItem.HEIGHT_OFFSET_BLOCKS;
                if (standingCounter > 0.0005F) {
                    poseStack.translate(0.0F, standingCounter, 0.0F);
                }
            }
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.5F, 0.0F);
            CosmeticPlayerRenderEventHandler.ARACHNE_COSMETIC_RENDERER.render(
                    player, 180.0F, partialTick, poseStack, buffer, packedLight);
            poseStack.popPose();
        }
    }
}
