package net.ganyusbathwater.oririmod.item.custom;

import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Scarlet Vial: right-click a mob to infect it with the Scarlet virus (consumes 1 vial in Survival).
 * Bosses, minibosses, and robot/golem mobs resist full mutation and instead receive Scarlet Sickness.
 */
public class ScarletVialItem extends Item {

    public ScarletVialItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity interactionTarget, InteractionHand usedHand) {
        return applyVial(stack, player, interactionTarget);
    }

    public static InteractionResult applyVial(ItemStack stack, Player player, LivingEntity target) {
        if (target == null || !target.isAlive() || target instanceof Player) {
            return InteractionResult.PASS;
        }

        if (ScarletInfectionManager.isInfected(target)) {
            if (!player.level().isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.oririmod.scarlet_vial.already_infected")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }

        if (!player.level().isClientSide) {
            if (target instanceof Mob mob && ScarletInfectionManager.canBeScarletVariant(mob)) {
                if (ScarletInfectionManager.infectMob(mob, false)) {
                    if (player.level() instanceof ServerLevel serverLevel) {
                        ScarletInfectionManager.spawnInfectionBurst(serverLevel, mob);
                    }
                    player.level().playSound(null, mob.blockPosition(), SoundEvents.SPLASH_POTION_BREAK,
                            SoundSource.PLAYERS, 0.7F, 0.9F);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    return InteractionResult.CONSUME;
                }
            } else {
                // Bosses, minibosses, robots/golems cannot become infected variants,
                // but living targets still receive Scarlet Sickness
                ScarletInfectionManager.inflictScarletSickness(target);
                player.level().playSound(null, target.blockPosition(), SoundEvents.SPLASH_POTION_BREAK,
                        SoundSource.PLAYERS, 0.65F, 1.1F);
                player.displayClientMessage(
                        Component.translatable("message.oririmod.scarlet_vial.resisted_mutation")
                                .withStyle(ChatFormatting.GOLD),
                        true
                );
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return InteractionResult.CONSUME;
            }
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.oririmod.scarlet_vial.desc")
                .withStyle(ChatFormatting.YELLOW));
        tooltipComponents.add(Component.translatable("tooltip.oririmod.scarlet_vial.usage")
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
