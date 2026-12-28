package net.ganyusbathwater.oririmod.item.custom.vestiges;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.effect.ScarletSicknessEffect;
import net.ganyusbathwater.oririmod.effect.vestiges.VestigeContext;
import net.ganyusbathwater.oririmod.effect.vestiges.VestigeEffect;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.item.custom.VestigeItem;
import net.ganyusbathwater.oririmod.util.ModRarity;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;

/**
 * Scarlet Heart Vestige (dropped by Abscess Heart miniboss, 25% chance):
 * - Visual: While equipped at any level, player displays the procedural Scarlet infection overlay.
 * - Level 1: All Scarlet-infected mobs become passive/neutral toward the player until provoked
 *   (Abscess Heart boss fight waves still remain hostile).
 * - Level 2: Player's attacks have a 15% chance to inflict Scarlet Sickness.
 * - Level 3: Scarlet Sickness buffs stats (+5% / +10% / +15%) and healing instead of debuffing them,
 *   and Level 4 Scarlet Sickness grants Regeneration instead of Anti-Heal.
 */
public class ScarletHeart extends VestigeItem {

    private static final ResourceLocation INV_MAX_HEALTH =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_heart_inv_max_health");
    private static final ResourceLocation INV_ATTACK_SPEED =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_heart_inv_attack_speed");
    private static final ResourceLocation INV_MOVEMENT_SPEED =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_heart_inv_movement_speed");
    private static final ResourceLocation INV_MINING_SPEED =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_heart_inv_mining_speed");
    private static final ResourceLocation INV_ATTACK_DAMAGE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_heart_inv_attack_damage");

    public ScarletHeart(Properties props) {
        super(props,
                List.of(
                        List.of(), // Level 1: Neutral infected mobs (handled in ScarletInfectionManager/Events)
                        List.of(), // Level 2: 15% Scarlet Sickness on attack (handled in ScarletInfectionEvents)
                        List.of(new ScarletSicknessInversionEffect()) // Level 3: Flip debuff -> buff & Anti-Heal -> Regen
                ),
                ModRarity.MYTHIC);
    }

    /**
     * Returns the highest unlocked level (1..3) of an equipped Scarlet Heart in Curios, or 0 if not equipped.
     */
    public static int getEquippedLevel(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return 0;
        }
        var opt = CuriosApi.getCuriosInventory(player);
        if (opt.isEmpty()) {
            return 0;
        }
        int best = 0;
        var inv = opt.get();
        for (var entry : inv.getCurios().entrySet()) {
            var handler = entry.getValue();
            for (int i = 0; i < handler.getSlots(); i++) {
                ItemStack stack = handler.getStacks().getStackInSlot(i);
                if (!stack.isEmpty() && stack.is(ModItems.SCARLET_HEART.get())) {
                    int lvl = Math.max(1, VestigeItem.getUnlockedLevel(stack));
                    if (lvl > best) {
                        best = lvl;
                    }
                }
            }
        }
        return best;
    }

    /**
     * Level 3 VestigeEffect: cancels Scarlet Sickness's -5%/-10%/-15% attribute modifiers and flips them
     * into +5%/+10%/+15% buffs via a +10%/+20%/+30% counter-modifier, and converts Lv4 Anti-Heal into Regeneration.
     */
    private static final class ScarletSicknessInversionEffect implements VestigeEffect {

        @Override
        public void onEquip(VestigeContext ctx) {
            if (!ctx.isClient()) {
                syncInversion(ctx.player());
            }
        }

        @Override
        public void tick(VestigeContext ctx) {
            if (!ctx.isClient()) {
                syncInversion(ctx.player());
            }
        }

        @Override
        public void onUnequip(VestigeContext ctx) {
            if (!ctx.isClient()) {
                clearInversion(ctx.player());
            }
        }

        private static void syncInversion(Player player) {
            MobEffectInstance sickness = player.getEffect(ModEffects.SCARLET_SICKNESS_EFFECT);
            if (sickness == null) {
                clearInversion(player);
                return;
            }

            int amp = sickness.getAmplifier();
            int effectiveTier = Math.min(Math.max(amp, 0) + 1, 3);
            // Counteract -0.05*T from ScarletSicknessEffect and swing to net +0.05*T (+5% / +10% / +15%)
            double counterBonus = 0.10D * effectiveTier;

            applyOrUpdate(player, Attributes.MAX_HEALTH, INV_MAX_HEALTH, counterBonus);
            applyOrUpdate(player, Attributes.ATTACK_SPEED, INV_ATTACK_SPEED, counterBonus);
            applyOrUpdate(player, Attributes.MOVEMENT_SPEED, INV_MOVEMENT_SPEED, counterBonus);
            applyOrUpdate(player, Attributes.BLOCK_BREAK_SPEED, INV_MINING_SPEED, counterBonus);
            applyOrUpdate(player, Attributes.ATTACK_DAMAGE, INV_ATTACK_DAMAGE, counterBonus);

            // Level 4: replace Anti-Heal with Regeneration
            if (amp >= ScarletSicknessEffect.MAX_AMPLIFIER) {
                if (player.hasEffect(ModEffects.ANTI_HEAL_EFFECT)) {
                    player.removeEffect(ModEffects.ANTI_HEAL_EFFECT);
                }
                int remaining = sickness.getDuration();
                MobEffectInstance existingRegen = player.getEffect(MobEffects.REGENERATION);
                if (existingRegen == null || existingRegen.getDuration() < Math.min(remaining, 40)) {
                    player.addEffect(new MobEffectInstance(
                            MobEffects.REGENERATION,
                            Math.max(40, remaining),
                            0,
                            false,
                            true,
                            true
                    ));
                }
            }
        }

        private static void applyOrUpdate(Player player, Holder<Attribute> attr, ResourceLocation id, double amount) {
            AttributeInstance inst = player.getAttribute(attr);
            if (inst == null) {
                return;
            }
            AttributeModifier existing = inst.getModifier(id);
            if (existing != null && Math.abs(existing.amount() - amount) < 1.0E-6D) {
                return;
            }
            if (existing != null) {
                inst.removeModifier(id);
            }
            inst.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }

        private static void clearInversion(Player player) {
            removeIfPresent(player, Attributes.MAX_HEALTH, INV_MAX_HEALTH);
            removeIfPresent(player, Attributes.ATTACK_SPEED, INV_ATTACK_SPEED);
            removeIfPresent(player, Attributes.MOVEMENT_SPEED, INV_MOVEMENT_SPEED);
            removeIfPresent(player, Attributes.BLOCK_BREAK_SPEED, INV_MINING_SPEED);
            removeIfPresent(player, Attributes.ATTACK_DAMAGE, INV_ATTACK_DAMAGE);
            if (player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
        }

        private static void removeIfPresent(Player player, Holder<Attribute> attr, ResourceLocation id) {
            AttributeInstance inst = player.getAttribute(attr);
            if (inst != null && inst.getModifier(id) != null) {
                inst.removeModifier(id);
            }
        }
    }
}
