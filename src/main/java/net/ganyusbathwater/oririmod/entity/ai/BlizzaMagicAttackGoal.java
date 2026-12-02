package net.ganyusbathwater.oririmod.entity.ai;

import net.ganyusbathwater.oririmod.entity.EyeOfTheStormEntity;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity;
import net.ganyusbathwater.oririmod.util.IcicleStormUtil;
import net.ganyusbathwater.oririmod.util.MagicWaveUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Overhauled Ice/Water Sage magic kit for Blizza ("Choir of Frozen Waves"):
 * <ul>
 *   <li>{@code ATTACK_WAVE_CONE} (magic_3) — Fan of Frozen Waves (staggered 2-wave in Phase 2, 3-wave in Gods' Trial)</li>
 *   <li>{@code ATTACK_WAVE_RING} (magic_2) — 360° Tidal Frost Wave Ring (counter-rotated follow-ups in Phase 2 / Gods' Trial)</li>
 *   <li>{@code ATTACK_ICICLE}    (magic_1) — Telegraphed overhead Icicle Rain with ground cyan AoE circles</li>
 *   <li>{@code ATTACK_STORM}     (magic_2) — 13s Eye of the Storm set-piece; while active Blizza fires crisp Frost Cones
 *       at players inside the eye or Icicle Rain at players camping outside</li>
 * </ul>
 */
public class BlizzaMagicAttackGoal extends Goal {

    private static final int ICE_BLUE = 0xFF_4FC3F7;

    private static final int ANIM_TICKS        = 36; // 1.8 s
    private static final int STORM_CAST_TICKS  = 20; // 1.0 s snappy cast inside Eye of the Storm
    private static final int EFFECT_FRAME      = 8;  // Brief windup before spell launches
    private static final int FOLLOWUP_DELAY    = 15; // Staggered wave cadence in Phase 2 / Gods' Trial

    private static final int CD_WAVE_CONE      = 65;
    private static final int CD_WAVE_RING      = 75;
    private static final int CD_ICICLE         = 80;
    private static final int CD_STORM_CADENCE  = 46; // Crisp rhythm while Eye of the Storm is active
    private static final int STORM_REUSE_CD    = 460; // 23s between separate Eye of the Storm casts

    private static final double MAX_RANGE_SQ   = 48.0 * 48.0;
    private static final float INTERRUPT_DAMAGE_THRESHOLD = 60.0f;

    private final BlizzaEntity blizza;
    private int timer = 0;
    private int cooldownTimer = 0;
    private int stormReuseCooldown = 160; // Don't open immediately with Eye of the Storm on tick 1
    private int chosenAttack = BlizzaEntity.ATTACK_NONE;
    private boolean castDuringStorm = false;

    private float healthAtCooldownStart = 0f;

    // Multi-wave staggered barrage state (Phase 2 & Gods' Trial)
    private int totalWaves = 1;
    private int wavesFired = 0;

    public BlizzaMagicAttackGoal(BlizzaEntity blizza) {
        this.blizza = blizza;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    // ── canUse / canContinueToUse ──────────────────────────────────────────

    @Override
    public boolean canUse() {
        if (blizza.isDefeated() || blizza.isNovaCharging()) return false;
        if (cooldownTimer > 0) return false;
        if (blizza.getGlobalAttackCooldown() > 0) return false;
        if (blizza.getAttackType() != BlizzaEntity.ATTACK_NONE) return false;

        LivingEntity target = blizza.getTarget();
        if (target == null || !target.isAlive()) return false;
        return blizza.distanceToSqr(target) <= MAX_RANGE_SQ;
    }

    @Override
    public boolean canContinueToUse() {
        if (blizza.isDefeated() || blizza.getAttackType() != chosenAttack) return false;
        int minDuration = castDuringStorm ? STORM_CAST_TICKS : ANIM_TICKS;
        int waveDuration = EFFECT_FRAME + Math.max(0, totalWaves - 1) * FOLLOWUP_DELAY + 12;
        return timer < Math.max(minDuration, waveDuration);
    }

    // ── start / tick / stop ───────────────────────────────────────────────

    @Override
    public void start() {
        timer = 0;
        wavesFired = 0;
        totalWaves = 1;
        castDuringStorm = blizza.isEyeOfStormActive();
        blizza.getNavigation().stop();

        LivingEntity target = blizza.getTarget();
        int pick;
        if (castDuringStorm) {
            // Inside the eye: Frost Cone forces strafing; outside the eye: Icicle Rain punishes camping
            boolean targetOutsideEye = (target != null && blizza.distanceToSqr(target) > 72.0);
            pick = targetOutsideEye ? BlizzaEntity.ATTACK_ICICLE : BlizzaEntity.ATTACK_WAVE_CONE;
        } else {
            pick = pickAttack(blizza.getLastAttack());
        }

        // Phase 2 & Gods' Trial multi-wave scaling for Frozen Wave attacks
        boolean godsTrial = isGodsTrial();
        if (!castDuringStorm && (pick == BlizzaEntity.ATTACK_WAVE_CONE || pick == BlizzaEntity.ATTACK_WAVE_RING)) {
            if (blizza.isPhase2()) {
                totalWaves = godsTrial ? 3 : 2;
            } else if (godsTrial) {
                totalWaves = 2;
            }
        }

        chosenAttack = pick;
        blizza.setAttackType(chosenAttack);
        triggerAnimation(chosenAttack);
    }

    @Override
    public void tick() {
        timer++;
        blizza.getNavigation().stop();

        LivingEntity target = blizza.getTarget();
        if (target != null && target.isAlive()) {
            blizza.getLookControl().setLookAt(target, 90.0F, 90.0F);
        }

        if (wavesFired < totalWaves) {
            int nextFireTick = EFFECT_FRAME + wavesFired * FOLLOWUP_DELAY;
            if (timer == nextFireTick) {
                fireEffect(chosenAttack, wavesFired);
                wavesFired++;
            }
        }
    }

    @Override
    public void stop() {
        if (blizza.getAttackType() == chosenAttack) {
            blizza.setAttackType(BlizzaEntity.ATTACK_NONE);
        }
        blizza.setLastAttack(chosenAttack);
        timer = 0;
        wavesFired = 0;
        totalWaves = 1;

        boolean godsTrial = isGodsTrial();
        int baseCd = cooldownForAttack(chosenAttack, castDuringStorm);
        if (godsTrial) {
            baseCd = Math.round(baseCd * 0.78f);
        } else if (blizza.isPhase2()) {
            baseCd = Math.round(baseCd * 0.88f);
        }
        cooldownTimer = baseCd;
        healthAtCooldownStart = blizza.getHealth();
        blizza.setGlobalAttackCooldown(castDuringStorm ? 12 : 22);

        chosenAttack = BlizzaEntity.ATTACK_NONE;
        castDuringStorm = false;
    }

    // ── Per-tick cooldown decrement (called from BlizzaEntity.tick()) ──────

    public void tickCooldown() {
        if (stormReuseCooldown > 0) stormReuseCooldown--;
        if (cooldownTimer <= 0) return;
        cooldownTimer--;

        // If Blizza takes 30+ hearts burst during cooldown, cut remaining cooldown short
        float currentHealth = blizza.getHealth();
        if (healthAtCooldownStart - currentHealth >= INTERRUPT_DAMAGE_THRESHOLD) {
            cooldownTimer = Math.min(cooldownTimer, 10);
            healthAtCooldownStart = currentHealth;
        }
    }

    // ── Internal helpers ──────────────────────────────────────────────────

    private boolean isGodsTrial() {
        return blizza.level() instanceof ServerLevel sl
                && net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
    }

    private static int cooldownForAttack(int attack, boolean duringStorm) {
        if (duringStorm) return CD_STORM_CADENCE;
        return switch (attack) {
            case BlizzaEntity.ATTACK_STORM     -> CD_STORM_CADENCE; // Immediately enters storm cadence instead of 20s lockout!
            case BlizzaEntity.ATTACK_ICICLE    -> CD_ICICLE;
            case BlizzaEntity.ATTACK_WAVE_RING -> CD_WAVE_RING;
            default                            -> CD_WAVE_CONE;
        };
    }

    private int pickAttack(int last) {
        // Eye of the Storm available once its reuse cooldown expires
        if (stormReuseCooldown <= 0 && blizza.getRandom().nextFloat() < (blizza.isPhase2() ? 0.35f : 0.25f)) {
            return BlizzaEntity.ATTACK_STORM;
        }

        LivingEntity target = blizza.getTarget();
        if (target != null && blizza.distanceToSqr(target) <= 36.0 && last != BlizzaEntity.ATTACK_WAVE_RING) {
            if (blizza.getRandom().nextFloat() < 0.38f) {
                return BlizzaEntity.ATTACK_WAVE_RING;
            }
        }

        int[] options = {
                BlizzaEntity.ATTACK_WAVE_CONE,
                BlizzaEntity.ATTACK_WAVE_RING,
                BlizzaEntity.ATTACK_ICICLE
        };
        int pick = options[blizza.getRandom().nextInt(options.length)];
        for (int i = 0; i < 6 && pick == last; i++) {
            pick = options[blizza.getRandom().nextInt(options.length)];
        }
        return pick;
    }

    private void triggerAnimation(int attack) {
        String animName = switch (attack) {
            case BlizzaEntity.ATTACK_ICICLE    -> "blizza_magic_1";
            case BlizzaEntity.ATTACK_STORM,
                 BlizzaEntity.ATTACK_WAVE_RING -> "blizza_magic_2";
            default                            -> "blizza_magic_3";
        };
        blizza.triggerAnim("attack_controller", animName);
    }

    private void fireEffect(int attack, int waveIndex) {
        if (!(blizza.level() instanceof ServerLevel serverLevel)) return;

        LivingEntity target = blizza.getTarget();
        if (target == null || !target.isAlive()) return;

        boolean godsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(serverLevel).isActive();
        Vec3 origin = blizza.position();

        switch (attack) {
            case BlizzaEntity.ATTACK_WAVE_CONE -> {
                double dx = target.getX() - blizza.getX();
                double dz = target.getZ() - blizza.getZ();
                float yaw = (float) Math.atan2(dx, dz);

                int waveCount = castDuringStorm ? 7 : 9;
                float spread = castDuringStorm ? 36.0f : 44.0f;
                int charge = (waveIndex > 0) ? 6 : (castDuringStorm ? 10 : 14);
                float speed = castDuringStorm ? 0.34f : (0.30f + 0.03f * waveIndex);

                blizza.playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.3f, 1.25f + 0.12f * waveIndex);
                MagicWaveUtil.spawnConeFrost(
                        serverLevel, origin, yaw, waveCount, spread, ICE_BLUE,
                        7.5f, speed, blizza.getId(), true, charge, 1);

                if (waveIndex == 0) {
                    Vec3 aimDir = new Vec3(Math.sin(yaw), 0, Math.cos(yaw)).normalize();
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                            serverLevel, origin.add(aimDir.scale(1.6)).add(0, 1.3, 0), aimDir,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                            1.9f, 36, 10);
                }
            }
            case BlizzaEntity.ATTACK_WAVE_RING -> {
                int count = blizza.isPhase2() ? 14 : 12;
                // Counter-rotate staggered follow-up rings so players weave cleanly through the gaps
                float angleOffset = (waveIndex % 2 == 1) ? (float) (Math.PI / count) : 0.0f;
                int charge = (waveIndex > 0) ? 6 : 14;
                float speed = 0.28f + 0.03f * waveIndex;

                blizza.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.0f + 0.15f * waveIndex);
                MagicWaveUtil.spawnCircularFrost(
                        serverLevel, origin, count, angleOffset, ICE_BLUE,
                        7.5f, speed, blizza.getId(), true, charge, 1);

                if (waveIndex == 0) {
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                            serverLevel, origin.add(0, 0.12, 0), new Vec3(0, 1, 0),
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                            2.8f, 42, 12);
                }
            }
            case BlizzaEntity.ATTACK_ICICLE -> {
                boolean fastFall = blizza.isPhase2() || godsTrial || castDuringStorm;
                int rings = castDuringStorm ? 3 : ((blizza.isPhase2() || godsTrial) ? 5 : 4);
                blizza.playSound(SoundEvents.GLASS_PLACE, 1.6f, 0.7f);
                // Casting portal in front of Blizza + overhead icicle summoning seal above target
                Vec3 lookDir = new Vec3(target.getX() - blizza.getX(), 0.0, target.getZ() - blizza.getZ());
                lookDir = (lookDir.lengthSqr() > 1e-4) ? lookDir.normalize() : new Vec3(0, 0, 1);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, blizza.position().add(lookDir.scale(1.25)).add(0, 1.45, 0), lookDir,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                        1.45f, 28, 8);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, target.position().add(0, 8.2, 0), new Vec3(0, -1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                        4.5f, 44, 10);
                IcicleStormUtil.unleashBoss(
                        serverLevel, target.blockPosition(), blizza,
                        fastFall, rings, 9.0f, 2);
            }
            case BlizzaEntity.ATTACK_STORM -> {
                stormReuseCooldown = godsTrial ? 380 : STORM_REUSE_CD;
                EyeOfTheStormEntity storm = new EyeOfTheStormEntity(
                        ModEntities.EYE_OF_THE_STORM.get(), serverLevel);
                storm.setPos(blizza.getX(), blizza.getY(), blizza.getZ());
                int stormDuration = 260; // 13s intense set-piece
                int chillInterval = godsTrial ? 15 : 20; // Faster chill under Gods' Trial
                storm.configure(stormDuration, chillInterval);
                serverLevel.addFreshEntity(storm);
                blizza.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1.8f, 0.65f);

                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, origin.add(0, 0.12, 0), new Vec3(0, 1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                        4.4f, stormDuration, 16);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, origin.add(0, 12.0, 0), new Vec3(0, -1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SKY_GATE,
                        6.5f, stormDuration, 18);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossImpactEffect(
                        serverLevel, origin, 32.0f, 0, 1.4f, 320);
            }
        }
    }
}
