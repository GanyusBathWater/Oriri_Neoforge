package net.ganyusbathwater.oririmod.client.render.entity;

import net.ganyusbathwater.oririmod.client.render.entity.model.LamiaTailModel;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticRenderer;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.LamiaTailAnimatable;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.item.custom.cosmetic.LamiaScaleItem;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.util.Color;
import top.theillusivec4.curios.api.CuriosApi;

public class LamiaTailRenderer extends AbstractPlayerCosmeticRenderer<LamiaTailAnimatable> {

    public LamiaTailRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new LamiaTailModel(), LamiaTailAnimatable.INSTANCE, true);
    }

    public int getScaleColor() {
        if (this.currentEntity instanceof Player player) {
            net.minecraft.world.item.ItemStack stack = net.ganyusbathwater.oririmod.race.RaceHelper.getCosmeticOrRaceStack(
                    player, ModItems.LAMIA_SCALE.get(), net.ganyusbathwater.oririmod.race.PlayerRace.LAMIA);
            if (!stack.isEmpty()) {
                return LamiaScaleItem.getColor(stack);
            }
            if (player.getMainHandItem().is(ModItems.LAMIA_SCALE.get()) || player.getMainHandItem().is(ModItems.UPGRADED_LAMIA_SCALE.get())) {
                return LamiaScaleItem.getColor(player.getMainHandItem());
            } else if (player.getOffhandItem().is(ModItems.LAMIA_SCALE.get()) || player.getOffhandItem().is(ModItems.UPGRADED_LAMIA_SCALE.get())) {
                return LamiaScaleItem.getColor(player.getOffhandItem());
            }
        }
        return LamiaScaleItem.DEFAULT_COLOR;
    }

    @Override
    public Color getRenderColor(LamiaTailAnimatable animatable, float partialTick, int packedLight) {
        return Color.ofOpaque(getScaleColor());
    }
}
