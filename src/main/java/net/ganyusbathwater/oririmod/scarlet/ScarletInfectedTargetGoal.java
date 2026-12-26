package net.ganyusbathwater.oririmod.scarlet;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

/**
 * Targets ANY non-infected LivingEntity (including passive, neutral, hostile mobs, golems, and players).
 */
public class ScarletInfectedTargetGoal extends NearestAttackableTargetGoal<LivingEntity> {

    public ScarletInfectedTargetGoal(Mob mob) {
        super(mob, LivingEntity.class, 4, true, false,
                target -> ScarletInfectionManager.isValidAggressionTarget(mob, target));
    }

    @Override
    public boolean canUse() {
        return ScarletInfectionManager.isInfected(this.mob) && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (!ScarletInfectionManager.isInfected(this.mob)) {
            return false;
        }
        LivingEntity target = this.mob.getTarget();
        if (target != null && ScarletInfectionManager.isInfected(target)) {
            return false;
        }
        return super.canContinueToUse();
    }

    @Override
    protected double getFollowDistance() {
        return Math.max(16.0D, super.getFollowDistance());
    }
}
