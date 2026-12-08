package net.ganyusbathwater.oririmod.entity.ai;

import net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity;
import net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * Overhauled melee attack for Blizza: "Glacial Slam & Frost Spike Line".
 * <p>
 * Locks facing toward the target, telegraphs the slam circle + forward spike line
 * on the ground, then slams down with an AoE frost burst (blockable ONLY with Paladin)
 * and a forward line of erupting ice spikes. In Phase 2, triggers a delayed outer
 * frost-ring detonation to punish predictable spacing.
 */
public class BlizzaMeleeAttackGoal extends Goal {

    private static final int WINDUP_TICKS         = 34; // 1.70s telegraph
    private static final int ANIM_TRIGGER_TICK    = 26; // Start 15-tick animation so midpoint lands at tick 34
    private static final int HIT_TICK             = 34;
    private static final int P1_TOTAL_TICKS       = 42;
    private static final int P2_RING_DETONATE     = 48;
    private static final int P2_TOTAL_TICKS       = 52;
    private static final float SLAM_RADIUS        = 3.8F;
    private static final float P2_OUTER_RADIUS    = 6.8F;
    private static final double MELEE_RANGE_SQ    = 5.0 * 5.0;

    private final BlizzaEntity blizza;
    private int timer = 0;
    private int nextAttackTick = 0;
    private boolean hitDealt = false;
    private boolean ringDetonated = false;
    private boolean phase2Followup = false;
    private float lockedYaw = 0.0F;
    private Vec3 slamCenter = Vec3.ZERO;
    private Vec3 lockedForward = new Vec3(0, 0, 1);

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
            var cold = target.getEffect(net.ganyusbathwater.oririmod.effect.ModEffects.COLD_AURA_EFFECT);
            float meleeChance = (cold != null && cold.getAmplifier() >= 5) ? 0.85f : 0.65f;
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
        int total = phase2Followup ? P2_TOTAL_TICKS : P1_TOTAL_TICKS;
        return timer < total;
    }

    @Override
    public void start() {
        timer = 0;
        hitDealt = false;
        ringDetonated = false;
        phase2Followup = blizza.isPhase2();
        blizza.getNavigation().stop();
        blizza.setAttackType(BlizzaEntity.ATTACK_MELEE);

        LivingEntity target = blizza.getTarget();
        if (target != null && target.isAlive()) {
            double dx = target.getX() - blizza.getX();
            double dz = target.getZ() - blizza.getZ();
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 1.0E-4) {
                lockedForward = new Vec3(dx / len, 0.0, dz / len);
                lockedYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            }
        } else {
            float rad = blizza.getYRot() * Mth.DEG_TO_RAD;
            lockedForward = new Vec3(-Mth.sin(rad), 0.0, Mth.cos(rad)).normalize();
            lockedYaw = blizza.getYRot();
        }

        blizza.setYRot(lockedYaw);
        blizza.yBodyRot = lockedYaw;
        blizza.yHeadRot = lockedYaw;

        slamCenter = new Vec3(
                blizza.getX() + lockedForward.x * 2.1,
                blizza.getY(),
                blizza.getZ() + lockedForward.z * 2.1);

        if (blizza.level() instanceof ServerLevel sl) {
            BlockPos slamGround = snapGround(sl, BlockPos.containing(slamCenter));
            slamCenter = new Vec3(slamCenter.x, slamGround.getY() + 1.0, slamCenter.z);

            // Ground telegraph for primary Glacial Slam + forward spike line
            NetworkHandler.sendAoEIndicatorToPlayersAround(sl, slamGround, SLAM_RADIUS, WINDUP_TICKS + 4, 0x8838D8FF);
            for (int i = 1; i <= 3; i++) {
                Vec3 spikePos = slamCenter.add(lockedForward.scale(2.2 + i * 1.5));
                BlockPos spikeGround = snapGround(sl, BlockPos.containing(spikePos));
                NetworkHandler.sendAoEIndicatorToPlayersAround(sl, spikeGround, 1.4F, WINDUP_TICKS + 4, 0x7055EEFF);
            }
        }
    }

    @Override
    public void tick() {
        timer++;
        blizza.getNavigation().stop();
        blizza.setYRot(lockedYaw);
        blizza.yBodyRot = lockedYaw;
        blizza.yHeadRot = lockedYaw;

        if (timer == ANIM_TRIGGER_TICK) {
            blizza.triggerAnim("attack_controller", "blizza_normal_attack");
        }

        if (blizza.level() instanceof ServerLevel sl) {
            if (timer < HIT_TICK && timer % 2 == 0) {
                var frostDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.25f, 0.85f, 1.0f), 1.25f);
                sl.sendParticles(frostDust,
                        blizza.getX() + lockedForward.x * 0.8, blizza.getY() + 1.45, blizza.getZ() + lockedForward.z * 0.8,
                        4, 0.35, 0.35, 0.35, 0.02);
                sl.sendParticles(ParticleTypes.SNOWFLAKE,
                        slamCenter.x, slamCenter.y + 0.25, slamCenter.z,
                        3, 1.2, 0.15, 1.2, 0.02);
            }

            if (!hitDealt && timer == HIT_TICK) {
                hitDealt = true;
                executeGlacialSlam(sl);

                if (phase2Followup) {
                    BlockPos ringGround = snapGround(sl, BlockPos.containing(slamCenter));
                    NetworkHandler.sendAoEIndicatorToPlayersAround(
                            sl, ringGround, P2_OUTER_RADIUS, (P2_RING_DETONATE - HIT_TICK) + 3, 0x6699F2FF);
                }
            }

            if (phase2Followup && !ringDetonated && timer == P2_RING_DETONATE) {
                ringDetonated = true;
                executePhase2OuterRing(sl);
            }
        }
    }

    private void executeGlacialSlam(ServerLevel sl) {
        sl.playSound(null, slamCenter.x, slamCenter.y, slamCenter.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.3f, 0.8f);
        sl.playSound(null, slamCenter.x, slamCenter.y, slamCenter.z,
                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2f, 0.85f);
        sl.playSound(null, slamCenter.x, slamCenter.y, slamCenter.z,
                SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 1.1f, 0.9f);

        NetworkHandler.sendElementalCircle(sl, slamCenter.add(0, 0.08, 0), new Vec3(0, 1, 0),
                ElementalMagicCircleType.WATER, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                SLAM_RADIUS, 14, 3);
        sl.sendParticles(ParticleTypes.SNOWFLAKE, slamCenter.x, slamCenter.y + 0.3, slamCenter.z,
                32, 1.8, 0.4, 1.8, 0.14);
        sl.sendParticles(ParticleTypes.CLOUD, slamCenter.x, slamCenter.y + 0.2, slamCenter.z,
                16, 1.5, 0.2, 1.5, 0.08);
        var iceDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.45f, 0.92f, 1.0f), 1.5f);
        for (int k = 0; k < 20; k++) {
            double ang = (Math.PI * 2.0 * k) / 20.0;
            sl.sendParticles(iceDust,
                    slamCenter.x + Math.cos(ang) * (SLAM_RADIUS * 0.85),
                    slamCenter.y + 0.25,
                    slamCenter.z + Math.sin(ang) * (SLAM_RADIUS * 0.85),
                    1, 0.08, 0.12, 0.08, 0.0);
        }

        // Primary Slam AoE — uses direct mobAttack (<= 14.0F) so Paladin can block it while normal shields cannot
        float slamDamage = phase2Followup ? 12.5F : 10.0F;
        AABB slamBox = new AABB(
                slamCenter.x - SLAM_RADIUS, slamCenter.y - 1.5, slamCenter.z - SLAM_RADIUS,
                slamCenter.x + SLAM_RADIUS, slamCenter.y + 3.0, slamCenter.z + SLAM_RADIUS);
        List<LivingEntity> slamTargets = sl.getEntitiesOfClass(LivingEntity.class, slamBox,
                e -> e.isAlive() && e != blizza && !PatientiaEntity.isNoxusFaction(e));

        for (LivingEntity hit : slamTargets) {
            double dx = hit.getX() - slamCenter.x;
            double dz = hit.getZ() - slamCenter.z;
            if (dx * dx + dz * dz <= SLAM_RADIUS * SLAM_RADIUS) {
                blizza.applyMeleeHitAndShatter(hit, slamDamage);
                hit.knockback(0.95, blizza.getX() - hit.getX(), blizza.getZ() - hit.getZ());
            }
        }

        // Forward Ice-Spike Line (3 erupting 3D frost spike pillars ahead of the slam)
        var spikeDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.55f, 0.95f, 1.0f), 1.4f);
        for (int i = 1; i <= 3; i++) {
            Vec3 spikePos = slamCenter.add(lockedForward.scale(2.2 + i * 1.5));
            BlockPos spikeGround = snapGround(sl, BlockPos.containing(spikePos));
            double sy = spikeGround.getY() + 1.0;

            for (double h = 0.2; h <= 2.6; h += 0.35) {
                sl.sendParticles(spikeDust, spikePos.x, sy + h, spikePos.z, 2, 0.12, 0.05, 0.12, 0.0);
            }
            sl.sendParticles(ParticleTypes.END_ROD, spikePos.x, sy + 2.7, spikePos.z, 2, 0.05, 0.1, 0.05, 0.02);
            sl.sendParticles(ParticleTypes.SNOWFLAKE, spikePos.x, sy + 0.8, spikePos.z,
                    18, 0.3, 0.9, 0.3, 0.08);
            sl.sendParticles(ParticleTypes.ITEM_SNOWBALL, spikePos.x, sy + 0.6, spikePos.z,
                    10, 0.25, 0.6, 0.25, 0.06);

            AABB spikeBox = new AABB(spikePos.x - 1.4, sy - 0.5, spikePos.z - 1.4,
                    spikePos.x + 1.4, sy + 2.8, spikePos.z + 1.4);
            for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, spikeBox,
                    e -> e.isAlive() && e != blizza && !PatientiaEntity.isNoxusFaction(e))) {
                blizza.applyMeleeHitAndShatter(hit, 8.0F);
            }
        }
    }

    private void executePhase2OuterRing(ServerLevel sl) {
        sl.playSound(null, slamCenter.x, slamCenter.y, slamCenter.z,
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.2f, 1.35f);
        NetworkHandler.sendElementalCircle(sl, slamCenter.add(0, 0.08, 0), new Vec3(0, 1, 0),
                ElementalMagicCircleType.WATER, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                P2_OUTER_RADIUS, 14, 3);
        sl.sendParticles(ParticleTypes.SNOWFLAKE, slamCenter.x, slamCenter.y + 0.4, slamCenter.z,
                40, 3.8, 0.5, 3.8, 0.16);
        var ringDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.6f, 0.96f, 1.0f), 1.5f);
        for (int k = 0; k < 28; k++) {
            double ang = (Math.PI * 2.0 * k) / 28.0;
            double rx = slamCenter.x + Math.cos(ang) * (P2_OUTER_RADIUS * 0.9);
            double rz = slamCenter.z + Math.sin(ang) * (P2_OUTER_RADIUS * 0.9);
            sl.sendParticles(ringDust, rx, slamCenter.y + 0.4, rz, 2, 0.1, 0.2, 0.1, 0.0);
            if ((k & 1) == 0) {
                sl.sendParticles(ParticleTypes.END_ROD, rx, slamCenter.y + 0.8, rz, 1, 0.05, 0.25, 0.05, 0.02);
            }
        }

        AABB ringBox = new AABB(
                slamCenter.x - P2_OUTER_RADIUS, slamCenter.y - 1.5, slamCenter.z - P2_OUTER_RADIUS,
                slamCenter.x + P2_OUTER_RADIUS, slamCenter.y + 3.0, slamCenter.z + P2_OUTER_RADIUS);
        for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, ringBox,
                e -> e.isAlive() && e != blizza && !PatientiaEntity.isNoxusFaction(e))) {
            double dx = hit.getX() - slamCenter.x;
            double dz = hit.getZ() - slamCenter.z;
            double distSq = dx * dx + dz * dz;
            if (distSq >= (SLAM_RADIUS - 0.4) * (SLAM_RADIUS - 0.4) && distSq <= P2_OUTER_RADIUS * P2_OUTER_RADIUS) {
                blizza.applyMeleeHitAndShatter(hit, 9.5F);
            }
        }
    }

    private static BlockPos snapGround(ServerLevel sl, BlockPos start) {
        BlockPos p = start;
        int steps = 0;
        while (p.getY() > sl.getMinBuildHeight() + 1 && sl.isEmptyBlock(p) && steps++ < 8) {
            p = p.below();
        }
        steps = 0;
        while (p.getY() < sl.getMaxBuildHeight() - 2 && !sl.isEmptyBlock(p.above()) && steps++ < 6) {
            p = p.above();
        }
        return p;
    }

    @Override
    public void stop() {
        if (blizza.getAttackType() == BlizzaEntity.ATTACK_MELEE) {
            blizza.setAttackType(BlizzaEntity.ATTACK_NONE);
        }
        blizza.setLastAttack(BlizzaEntity.ATTACK_MELEE);
        timer = 0;
        hitDealt = false;
        ringDetonated = false;

        blizza.setGlobalAttackCooldown(15);
        nextAttackTick = blizza.tickCount + (blizza.isPhase2() ? 28 : 36);
    }
}
