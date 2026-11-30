package net.ganyusbathwater.oririmod.entity.ai;

import net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;

public class PatientiaMeleeAttackGoal extends Goal {

    private static final int MAX_COMBO_SWINGS = 4;

    private final PatientiaEntity boss;
    private int timer = 0;
    private int chosenAttack = PatientiaEntity.ATTACK_NONE;
    private int comboIndex = 0;
    private int plannedSwings = 1;
    private float currentLockedYaw = 0.0F;
    private boolean animTriggered = false;
    private boolean actionFired = false;
    private long nextMeleeTime = 0;

    public PatientiaMeleeAttackGoal(PatientiaEntity boss) {
        this.boss = boss;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (boss.isDefeated() || boss.getAttackType() != PatientiaEntity.ATTACK_NONE) return false;
        if (boss.getGlobalAttackCooldown() > 0) return false;
        if (boss.level().getGameTime() < nextMeleeTime) return false;

        LivingEntity target = boss.getTarget();
        if (target == null || !target.isAlive()) return false;

        // Melee only if target is close (7.5 blocks)
        return boss.distanceToSqr(target) <= 56.25;
    }

    @Override
    public boolean canContinueToUse() {
        if (boss.isDefeated() || boss.getAttackType() != chosenAttack) return false;
        int endTicks = (comboIndex + 1 < plannedSwings)
                ? PatientiaEntity.getMeleeChainTicks(comboIndex) + 1
                : PatientiaEntity.getMeleeTotalTicks(comboIndex);
        return timer < endTicks;
    }

    @Override
    public void start() {
        boss.getNavigation().stop();

        // Lock initial facing toward the target so the ground AoE indicator, sword sweep, and hitbox match 1:1
        float lockedYaw = boss.getYRot();
        LivingEntity target = boss.getTarget();
        if (target != null && target.isAlive()) {
            double dx = target.getX() - boss.getX();
            double dz = target.getZ() - boss.getZ();
            if (dx * dx + dz * dz > 1.0E-4) {
                lockedYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            }
        }

        chosenAttack = boss.getRandom().nextBoolean() ? PatientiaEntity.ATTACK_MELEE_RIGHT : PatientiaEntity.ATTACK_MELEE_LEFT;
        plannedSwings = rollPlannedSwings();
        comboIndex = 0;
        startSwingStep(lockedYaw, 0);
    }

    /**
     * Rolls how many consecutive half-circle slashes Patientia performs:
     * - Above 50% HP: 1 swing
     * - At/below 50% HP: 2 guaranteed swings (front half-circle, then immediately the opposite half-circle)
     * - Under Gods' Trial at/below 50% HP: +50% chance for a 3rd swing, then +25% chance for a 4th swing (max 4).
     */
    private int rollPlannedSwings() {
        if (boss.getHealthFraction() > 0.5F) {
            return 1;
        }
        int swings = 2;
        if (boss.level() instanceof ServerLevel sl && net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive()) {
            float continueChance = 0.50F;
            while (swings < MAX_COMBO_SWINGS && continueChance > 0.0F) {
                if (boss.getRandom().nextFloat() < continueChance) {
                    swings++;
                    continueChance -= 0.25F;
                } else {
                    break;
                }
            }
        }
        return swings;
    }

    private void startSwingStep(float lockedYaw, int index) {
        this.timer = 0;
        this.comboIndex = index;
        this.currentLockedYaw = lockedYaw;
        this.animTriggered = false;
        this.actionFired = false;

        boss.setYRot(lockedYaw);
        boss.yBodyRot = lockedYaw;
        boss.yHeadRot = lockedYaw;
        if (index > 0) {
            // Reset arm controller cleanly so the next follow-up arm gesture restarts from frame 0
            boss.triggerAnim("attack_controller", "stop");
        }
        boss.beginMeleeSwing(chosenAttack, lockedYaw, index);
    }

    @Override
    public void tick() {
        timer++;
        boss.getNavigation().stop();

        int animTriggerTick = PatientiaEntity.getMeleeAnimTriggerTicks(comboIndex);
        int hitTick = PatientiaEntity.getMeleeHitTicks(comboIndex);
        int chainTick = PatientiaEntity.getMeleeChainTicks(comboIndex);

        if (!animTriggered && timer == animTriggerTick) {
            animTriggered = true;
            String animName = chosenAttack == PatientiaEntity.ATTACK_MELEE_RIGHT
                    ? "patientia_normal_attack_right"
                    : "patientia_normal_attack_left";
            boss.triggerAnim("attack_controller", animName);
        }

        if (!actionFired && timer == hitTick) {
            actionFired = true;
            executeSlashHit();
        }

        // Immediately pivot 180 deg to charge the other half-circle when another combo swing is queued
        if (comboIndex + 1 < plannedSwings && timer >= chainTick) {
            float oppositeYaw = Mth.wrapDegrees(currentLockedYaw + 180.0F);
            startSwingStep(oppositeYaw, comboIndex + 1);
        }
    }

    private void executeSlashHit() {
        double radius = PatientiaEntity.MELEE_SLASH_RADIUS;
        double radiusSq = radius * radius;
        double yawRad = Math.toRadians(boss.getMeleeYaw());
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);

        // Rising pitch with each faster combo swing
        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6f, 0.75f + 0.16f * comboIndex);

        // Visual sweep particles along the frontal 180-deg slash arc
        if (boss.level() instanceof ServerLevel sl) {
            double baseAngle = Math.atan2(fwdZ, fwdX);
            for (int i = -3; i <= 3; i++) {
                double angle = baseAngle + (i * (Math.PI / 7.0));
                double px = boss.getX() + Math.cos(angle) * (radius * 0.65);
                double pz = boss.getZ() + Math.sin(angle) * (radius * 0.65);
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, px, boss.getY() + 1.2, pz, 1, 0, 0, 0, 0);
            }
        }

        // Wide 180-deg frontal sweep matching the red ground AoE indicator (never harms Noxus faction mobs)
        List<LivingEntity> hitTargets = boss.level().getEntitiesOfClass(
                LivingEntity.class,
                boss.getBoundingBox().inflate(radius + 0.5, 2.5, radius + 0.5),
                e -> e.isAlive() && e != boss && !PatientiaEntity.isNoxusFaction(e));
        for (LivingEntity hit : hitTargets) {
            double dx = hit.getX() - boss.getX();
            double dz = hit.getZ() - boss.getZ();
            double horizDistSq = dx * dx + dz * dz;
            if (horizDistSq > radiusSq) continue;

            // Must be in the 180-degree frontal semicircle (or standing right on Patientia's center tile)
            boolean inFrontArc = horizDistSq <= 1.0 || (dx * fwdX + dz * fwdZ) >= 0.0;
            if (!inFrontArc) continue;

            hit.hurt(boss.damageSources().mobAttack(boss), (float) boss.getAttributeValue(Attributes.ATTACK_DAMAGE));
            hit.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0, false, true));
        }
    }

    @Override
    public void stop() {
        if (boss.getAttackType() == chosenAttack) {
            boss.setAttackType(PatientiaEntity.ATTACK_NONE);
            boss.triggerAnim("attack_controller", "stop");
        }
        chosenAttack = PatientiaEntity.ATTACK_NONE;
        timer = 0;
        comboIndex = 0;
        plannedSwings = 1;
        animTriggered = false;
        actionFired = false;

        boss.setGlobalAttackCooldown(20); // 1.0s recovery before next attack
        nextMeleeTime = boss.level().getGameTime() + 50; // 2.5s cooldown between melee combos
    }
}
