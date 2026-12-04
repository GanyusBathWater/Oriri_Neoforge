package net.ganyusbathwater.oririmod.item.custom;

import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.util.ModRarity;
import net.ganyusbathwater.oririmod.util.ModRarityCarrier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;

public class CustomHammerItem extends MaceItem implements ModRarityCarrier {
    private final ModRarity rarity;

    public CustomHammerItem(Properties properties, ModRarity rarity) {
        super(properties);
        this.rarity = rarity;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {

        if (attacker instanceof Player player) {
            double fallSpeed = player.getDeltaMovement().y;

                // threshold: faster than -0.6 blocks/tick down
                if (fallSpeed < -0.6D) {
                    if (!target.hasEffect(ModEffects.STUNNED_EFFECT) && !target.hasEffect(ModEffects.STUN_IMMUNITY_EFFECT)) {
                        // Add stunned effect for 5 seconds (100 ticks)
                        target.addEffect(new MobEffectInstance(ModEffects.STUNNED_EFFECT, 100, 0));
                    }
                }

        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public ModRarity getModRarity() {
        return rarity;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
        String descriptionId = this.getDescriptionId();
        net.minecraft.locale.Language language = net.minecraft.locale.Language.getInstance();
        String abilityKey = descriptionId.replace("item", "tooltip") + ".ability";
        if (language.has(abilityKey)) {
            net.ganyusbathwater.oririmod.util.TooltipHelper.addAbility(tooltipComponents, abilityKey);
        }
        String loreKey = descriptionId + ".lore";
        if (language.has(loreKey)) {
            net.ganyusbathwater.oririmod.util.TooltipHelper.addLore(tooltipComponents, loreKey);
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}