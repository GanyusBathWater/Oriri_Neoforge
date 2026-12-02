package net.ganyusbathwater.oririmod.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * True Vision: The ultimate perceptive state.
 *
 * Capabilities:
 * 1. Built-in Night Vision (automatically maintains ambient night vision lightmap).
 * 2. Client-scoped Mob & Entity Sense (illuminates nearby entities within a 24m * (amp + 1) sphere
 *    only for the user and teammates in the same party/dungeon — never globally via server Glowing).
 * 3. Complete immunity and active purging of vision debuffs: Darkness, Blindness, and Nausea.
 * 4. Disables atmospheric / deep-sea fog and negates Abyssal Darkness.
 */
public class TrueVisionEffect extends MobEffect {

    public TrueVisionEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true; // tick every tick to ensure continuous debuff purging and perception
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        // 1. Actively purge vision impairing debuffs: Darkness, Blindness, and Nausea (Confusion)
        if (entity.hasEffect(MobEffects.DARKNESS)) {
            entity.removeEffect(MobEffects.DARKNESS);
        }
        if (entity.hasEffect(MobEffects.BLINDNESS)) {
            entity.removeEffect(MobEffects.BLINDNESS);
        }
        if (entity.hasEffect(MobEffects.CONFUSION)) {
            entity.removeEffect(MobEffects.CONFUSION);
        }

        // 2. Built-in Night Vision: Maintain hidden ambient night vision for this entity only
        MobEffectInstance nightVision = entity.getEffect(MobEffects.NIGHT_VISION);
        if (nightVision == null || (nightVision.isAmbient() && nightVision.getDuration() <= 300)) {
            entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, true, false, false));
        }

        return true;
    }
}
