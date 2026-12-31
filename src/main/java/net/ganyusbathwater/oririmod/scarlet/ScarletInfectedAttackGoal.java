package net.ganyusbathwater.oririmod.scarlet;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;

/**
 * Universal melee attack goal for Scarlet-infected PathfinderMobs.
 * Safely handles passive/neutral mobs that lack an ATTACK_DAMAGE attribute.
 */
public class ScarletInfectedAttackGoal extends Goal {

    private final PathfinderMob mob;
    private final double speedModifier;
    private int ticksUntilNextPathRecalc;
    private int ticksUntilNextAttack;

    public ScarletInfectedAttackGoal(PathfinderMob mob, double speedModifier) {
        this.mob = mob;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.mob instanceof net.minecraft.world.entity.monster.Creeper || !ScarletInfectionManager.isInfected(this.mob)) {
            return false;
        }
        LivingEntity target = this.mob.getTarget();
        return ScarletInfectionManager.isValidAggressionTarget(this.mob, target);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.mob instanceof net.minecraft.world.entity.monster.Creeper || !ScarletInfectionManager.isInfected(this.mob)) {
            return false;
        }
        LivingEntity target = this.mob.getTarget();
        if (!ScarletInfectionManager.isValidAggressionTarget(this.mob, target)) {
            return false;
        }
        return this.mob.distanceToSqr(target) < 40.0D * 40.0D;
    }

    @Override
    public void start() {
        this.mob.setAggressive(true);
        this.ticksUntilNextPathRecalc = 0;
        this.ticksUntilNextAttack = 0;
    }

    @Override
    public void stop() {
        LivingEntity target = this.mob.getTarget();
        if (target != null && !ScarletInfectionManager.isValidAggressionTarget(this.mob, target)) {
            this.mob.setTarget(null);
        }
        this.mob.setAggressive(false);
        this.mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null) {
            return;
        }

        this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distSqr = this.mob.distanceToSqr(target);

        if (--this.ticksUntilNextPathRecalc <= 0) {
            this.ticksUntilNextPathRecalc = 4 + this.mob.getRandom().nextInt(6);
            if (distSqr > 256.0D) {
                this.ticksUntilNextPathRecalc += 10;
            }
            this.mob.getNavigation().moveTo(target, this.speedModifier);
        }

        this.ticksUntilNextAttack = Math.max(this.ticksUntilNextAttack - 1, 0);

        if (this.ticksUntilNextAttack <= 0 && isWithinMeleeReach(target)) {
            this.ticksUntilNextAttack = 20;
            this.mob.swing(InteractionHand.MAIN_HAND);
            performAttack(target);
        }
    }

    private boolean isWithinMeleeReach(LivingEntity target) {
        AABB mobBox = this.mob.getBoundingBox().inflate(0.85D, 0.5D, 0.85D);
        return mobBox.intersects(target.getBoundingBox());
    }

    private void performAttack(LivingEntity target) {
        if (this.mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) {
            this.mob.doHurtTarget(target);
        } else {
            // Safe fallback for passive mobs (cow, pig, sheep, chicken, villager, etc.)
            float volumeScale = Math.min(2.5F, Math.max(0.6F, this.mob.getBbWidth() * this.mob.getBbHeight()));
            float damage = 2.0F + volumeScale * 1.5F;
            boolean hurt = target.hurt(this.mob.damageSources().mobAttack(this.mob), damage);
            if (hurt) {
                double dx = this.mob.getX() - target.getX();
                double dz = this.mob.getZ() - target.getZ();
                target.knockback(0.35D, dx, dz);
                this.mob.setLastHurtMob(target);
            }
        }
    }
}
