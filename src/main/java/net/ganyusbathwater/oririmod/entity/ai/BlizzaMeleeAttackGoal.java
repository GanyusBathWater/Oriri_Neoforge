package net.ganyusbathwater.oririmod.entity.ai;

import net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * Handles Blizza's Staff Slam melee attack.
 * Runs at true 20 TPS (requiresUpdateEveryTick = true), synced 1:1 with blizza_normal_attack (15 ticks / 0.75s).
 * Hitting a target with 6+ ColdAura stacks triggers Frost Shatter for bonus burst damage.
 */
public class BlizzaMeleeAttackGoal extends Goal {

    private static final int ANIM_TICKS        = 15; // 0.75 s (exact animation length)
    private static final int HIT_FRAME         = 7;  // 0.35 s (exact midpoint of swing)
    private static final double MELEE_RANGE_SQ = 4.5 * 4.5;

    private final BlizzaEntity blizza;
    private int timer = 0;
    private int nextAttackTick = 0;
    private boolean hitDealt = false;

    public BlizzaMeleeAttackGoal(BlizzaEntity blizza) {
        this.blizza = blizza;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (blizza.isDefeated() || blizza.isNovaCharging()) return false;
        if (blizza.getAttackType() != BlizzaEntity.ATTACK_NONE) return false;
        if (blizza.getGlobalAttackCooldown() > 0) return false;
        if (blizza.tickCount < nextAttackTick) return false;

        LivingEntity target = blizza.getTarget();
        if (target == null || !target.isAlive()) return false;

        if (blizza.distanceToSqr(target) <= MELEE_RANGE_SQ) {
            // Give magic attacks room to fire too (60% chance to melee when in range, 80% if Shatter is ready!)
            var cold = target.getEffect(net.ganyusbathwater.oririmod.effect.ModEffects.COLD_AURA_EFFECT);
            float meleeChance = (cold != null && cold.getAmplifier() >= 5) ? 0.85f : 0.60f;
            if (blizza.getRandom().nextFloat() > meleeChance) {
                nextAttackTick = blizza.tickCount + 12;
                return false;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        if (blizza.isDefeated() || blizza.getAttackType() != BlizzaEntity.ATTACK_MELEE) return false;
        return timer < ANIM_TICKS;
    }

    @Override
    public void start() {
        timer = 0;
        hitDealt = false;
        blizza.getNavigation().stop();
        blizza.setAttackType(BlizzaEntity.ATTACK_MELEE);
        blizza.triggerAnim("attack_controller", "blizza_normal_attack");
    }

    @Override
    public void tick() {
        timer++;
        blizza.getNavigation().stop();

        LivingEntity target = blizza.getTarget();
        if (target != null && target.isAlive()) {
            blizza.getLookControl().setLookAt(target, 90.0F, 90.0F);
        }

        if (!hitDealt && timer == HIT_FRAME && target != null && target.isAlive()) {
            hitDealt = true;
            blizza.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.9f);
            blizza.doMeleeHit(target);
        }
    }

    @Override
    public void stop() {
        if (blizza.getAttackType() == BlizzaEntity.ATTACK_MELEE) {
            blizza.setAttackType(BlizzaEntity.ATTACK_NONE);
        }
        blizza.setLastAttack(BlizzaEntity.ATTACK_MELEE);
        timer = 0;
        hitDealt = false;

        blizza.setGlobalAttackCooldown(15);
        nextAttackTick = blizza.tickCount + (blizza.isPhase2() ? 28 : 36);
    }
}
