package net.ganyusbathwater.oririmod.item.custom;

import net.ganyusbathwater.oririmod.util.ModRarity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.ChatFormatting;
import java.util.List;

public class ArcusLucisItem extends CustomBowItemClass {
    public ArcusLucisItem(Properties properties, ModRarity rarity) {
        super(properties, rarity);
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        super.onUseTick(level, living, stack, remainingUseDuration);
        if (!level.isClientSide) return;
        var look = living.getViewVector(1.0f).normalize();
        var pos = living.getEyePosition(1.0f).add(look.scale(1.5)).add(0, -0.1, 0);
        int usedTicks = this.getUseDuration(stack, living) - remainingUseDuration;
        net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.updateChargingCircle(
                living.getId() + ":arcus", pos, look,
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.AIM_RING, 0.58f,
                usedTicks, 14);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide) {
            net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.stopChargingCirclesFor(living.getId());
        } else if (level instanceof net.minecraft.server.level.ServerLevel sl) {
            int used = this.getUseDuration(stack, living) - timeLeft;
            if (used >= 14) {
                var look = living.getLookAngle().normalize();
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        sl, living.getEyePosition().add(look.scale(1.5)), look,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                        0.85f, 18, 5);
            }
        }
        super.releaseUsing(stack, level, living, timeLeft);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        net.ganyusbathwater.oririmod.util.TooltipHelper.addAbility(tooltipComponents, "tooltip.oririmod.arcus_lucis.homing");
        net.ganyusbathwater.oririmod.util.TooltipHelper.addAbility(tooltipComponents, "tooltip.oririmod.arcus_lucis.conversion");
        net.ganyusbathwater.oririmod.util.TooltipHelper.addLore(tooltipComponents, "tooltip.oririmod.arcus_lucis.lore");
    }

}
