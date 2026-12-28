package net.ganyusbathwater.oririmod.effect;

import it.unimi.dsi.fastutil.ints.Int2DoubleFunction;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Scarlet Sickness:
 * - Level 1 (amp 0): -5% base max health, attack speed, movement speed, mining speed, attack damage, healing
 * - Level 2 (amp 1): -10% to all 6 stats
 * - Level 3 (amp 2): -15% to all 6 stats (maximum level for bosses & minibosses)
 * - Level 4 (amp 3): -15% to all stats + inflicts Anti-Heal (non-bosses/minibosses only)
 * Duration: 1 minute (1200 ticks); when expired at amp > 0, steps down by 1 level for another 1 minute.
 */
public class ScarletSicknessEffect extends MobEffect {

    public static final int DURATION_TICKS = 1200; // 60 seconds
    public static final int MAX_AMPLIFIER = 3;     // Level 4
    public static final int BOSS_MAX_AMPLIFIER = 2; // Level 3 (no Anti-Heal stage)

    public static double penaltyForAmplifier(int amplifier) {
        int effectiveTier = Math.min(Math.max(amplifier, 0) + 1, 3);
        return -0.05D * effectiveTier;
    }

    public ScarletSicknessEffect(MobEffectCategory category, int color) {
        super(category, color);
        Int2DoubleFunction penaltyFn = ScarletSicknessEffect::penaltyForAmplifier;

        this.addAttributeModifier(
                Attributes.MAX_HEALTH,
                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_sickness_max_health"),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                penaltyFn
        );
        this.addAttributeModifier(
                Attributes.ATTACK_SPEED,
                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_sickness_attack_speed"),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                penaltyFn
        );
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_sickness_movement_speed"),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                penaltyFn
        );
        this.addAttributeModifier(
                Attributes.BLOCK_BREAK_SPEED,
                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_sickness_mining_speed"),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                penaltyFn
        );
        this.addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_sickness_attack_damage"),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                penaltyFn
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide) {
            if (entity.getHealth() > entity.getMaxHealth()) {
                entity.setHealth(entity.getMaxHealth());
            }

            // Level 4 (amp >= 3) continuously maintains Anti-Heal on non-boss/miniboss targets
            // (or Regeneration I when wearing Scarlet Heart Vestige Level 3!)
            if (amplifier >= MAX_AMPLIFIER && !ModTags.Entities.isScarletBossOrMiniboss(entity)) {
                MobEffectInstance sickness = entity.getEffect(ModEffects.SCARLET_SICKNESS_EFFECT);
                int remaining = sickness != null ? sickness.getDuration() : 40;
                if (net.ganyusbathwater.oririmod.item.custom.vestiges.ScarletHeart.getEquippedLevel(entity) >= 3) {
                    if (entity.hasEffect(ModEffects.ANTI_HEAL_EFFECT)) {
                        entity.removeEffect(ModEffects.ANTI_HEAL_EFFECT);
                    }
                    MobEffectInstance existingRegen = entity.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
                    if (existingRegen == null || existingRegen.getDuration() < Math.min(remaining, 40)) {
                        entity.addEffect(new MobEffectInstance(
                                net.minecraft.world.effect.MobEffects.REGENERATION,
                                Math.max(40, remaining),
                                0,
                                false,
                                true,
                                true
                        ));
                    }
                } else {
                    MobEffectInstance existingAntiHeal = entity.getEffect(ModEffects.ANTI_HEAL_EFFECT);
                    if (existingAntiHeal == null || existingAntiHeal.getDuration() < Math.min(remaining, 40)) {
                        entity.addEffect(new MobEffectInstance(
                                ModEffects.ANTI_HEAL_EFFECT,
                                Math.max(40, remaining),
                                0,
                                false,
                                true,
                                true
                        ));
                    }
                }
            }
        }
        return true;
    }

    @Override
    public void onEffectStarted(LivingEntity entity, int amplifier) {
        super.onEffectStarted(entity, amplifier);
        if (!entity.level().isClientSide && entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }
}
