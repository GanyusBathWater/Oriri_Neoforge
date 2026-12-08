package net.ganyusbathwater.oririmod.entity.ai;

import net.ganyusbathwater.oririmod.entity.custom.DeviartrasEntity;
import net.ganyusbathwater.oririmod.util.RootAttackUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/**
 * DeviartrasAttackGoal — handles ALL of Deviartras's attacks under a single goal.
 *
 * ─── Attack Roster & Durations ───────────────────────────────────────────────
 *   Melee          – only when target ≤ 4 blocks; 15 t anim, hit at tick 7
 *   Overgrowth     – 40 t anim; spawns plant_turret(s); dirt particles tick 15-20
 *   Vine Lock      – 45 t anim; placeholder mechanic (comment in tick())
 *   Spore Blossom  – 40 t anim; spawns eye_of_desolation at EXACT tick 20
 *
 * ─── Global Cooldown ─────────────────────────────────────────────────────────
 *   After any non-melee attack, a 100-tick (5 s) shared cooldown prevents the
 *   next special. Melee does NOT consume the global cooldown slot.
 *   The cooldown is ticked from DeviartrasEntity.tick() via tickGlobalCooldown()
 *   so it decrements even when this goal is idle.
 *
 * ─── Preferred Range ─────────────────────────────────────────────────────────
 *   The boss prefers ranged attacks. Melee is only selected when the target is
 *   within 4 blocks AND no special is queued.
 */
public class DeviartrasAttackGoal extends Goal {

    // ── Animation timing constants ─────────────────────────────────
    /** Duration of the Overgrowth animation (2 s). */
    private static final int OVERGROWTH_ANIM_TICKS   = 40;
    /**
     * Overgrowth particle window: dirt particles appear at the locator
     * "left_plant_mouth" from tick 15 to tick 20 (0.75 s → 1.0 s).
     */
    private static final int OVERGROWTH_PARTICLE_START = 15;
    private static final int OVERGROWTH_PARTICLE_END   = 20;

    /** Duration of the Vine Lock animation (2.25 s). */
    private static final int VINE_LOCK_ANIM_TICKS    = 45;
    /**
     * Vine Lock particle window: falling_spore_blossom particles appear at
     * the locator "right_hand" from tick 5 to tick 40 (0.25 s → 2.0 s).
     */
    private static final int VINE_LOCK_PARTICLE_START = 5;
    private static final int VINE_LOCK_PARTICLE_END   = 40;

    /** Duration of the Spore Blossom animation (2 s). */
    private static final int SPORE_BLOSSOM_ANIM_TICKS = 40;
    /**
     * Spore Blossom mob spawn fires at EXACTLY tick 20 (1 s into the animation).
     * This matches the specification requirement.
     */
    private static final int SPORE_BLOSSOM_SPAWN_TICK = 20;

    /** Global cooldown between special attacks (60t = 3s Phase 1, 45t = 2.25s Phase 2). */
    private static final int GLOBAL_CD_P1 = 60;
    private static final int GLOBAL_CD_P2 = 45;
    private static final int BURROW_ANIM_TICKS = 45;

    /** Max follow range for engaging (48 blocks²). */
    private static final double MAX_RANGE_SQ = 48.0 * 48.0;

    // ── Goal state ────────────────────────────────────────────────────────────
    private final DeviartrasEntity boss;
    /** Counts ticks since this particular attack animation started. */
    private int timer        = 0;
    /** Which attack is currently in progress (DeviartrasEntity constant). */
    private int chosenAttack = DeviartrasEntity.ATTACK_NONE;
    private int lastAttack   = DeviartrasEntity.ATTACK_NONE;
    /** Whether the primary action (hit / spawn / mechanic) has fired this cycle. */
    private boolean actionFired = false;

    // Pending Seed Mortar impacts for Overgrowth + Burrow destination + Spore Wave tracking
    private final java.util.List<PendingMortar> pendingMortars = new java.util.ArrayList<>();
    private final java.util.Set<Integer> sporeWaveHitIds = new java.util.HashSet<>();
    private net.minecraft.world.phys.Vec3 burrowDest = null;

    private record PendingMortar(net.minecraft.world.phys.Vec3 start, net.minecraft.world.phys.Vec3 pos, int startTick, int impactTick) {}

    /** Global cooldown shared by all special attacks. Ticked externally. */
    private int globalCooldown = 0;

    public DeviartrasAttackGoal(DeviartrasEntity boss) {
        this.boss = boss;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    // ── External cooldown tick (called from DeviartrasEntity.tick()) ───────────
    /**
     * Called every server tick by DeviartrasEntity so the global cooldown
     * decrements even while this goal is not running.
     */
    public void tickGlobalCooldown() {
        if (globalCooldown  > 0) globalCooldown--;
    }

    // ── canUse / canContinueToUse ──────────────────────────────────────────────
    @Override
    public boolean canUse() {
        if (boss.isDefeated()) return false;
        if (boss.getAttackType() != DeviartrasEntity.ATTACK_NONE) return false;

        LivingEntity target = boss.getTarget();
        if (target == null || !target.isAlive()) return false;

        double distSq = boss.distanceToSqr(target);
        if (distSq > MAX_RANGE_SQ) return false;

        // Allow special attack if global cooldown cleared
        return globalCooldown <= 0;
    }

    @Override
    public boolean canContinueToUse() {
        if (boss.isDefeated()) return false;
        return timer < animDuration(chosenAttack);
    }

    // ── start / tick / stop ───────────────────────────────────────────────────
    @Override
    public void start() {
        timer       = 0;
        actionFired = false;
        pendingMortars.clear();
        sporeWaveHitIds.clear();
        burrowDest = null;

        // Decide which special attack to use
        chosenAttack = pickSpecial();

        boss.setAttackType(chosenAttack);
        triggerAnimation(chosenAttack);
    }

    @Override
    public void tick() {
        timer++;

        // Always face the target while attacking
        LivingEntity target = boss.getTarget();
        if (target != null && target.isAlive()) {
            boss.getLookControl().setLookAt(target, 60.0f, 60.0f);
        }

        // Dispatch per-attack tick logic
        switch (chosenAttack) {
            case DeviartrasEntity.ATTACK_OVERGROWTH    -> tickOvergrowth();
            case DeviartrasEntity.ATTACK_VINE_LOCK     -> tickVineLock();
            case DeviartrasEntity.ATTACK_SPORE_BLOSSOM -> tickSporeBlossom();
            case DeviartrasEntity.ATTACK_BURROW        -> tickBurrow();
        }
    }

    @Override
    public void stop() {
        globalCooldown = boss.isPhase2() ? GLOBAL_CD_P2 : GLOBAL_CD_P1;
        lastAttack = chosenAttack;

        boss.setInvisible(false);
        boss.setInvulnerable(false);
        boss.setAttackType(DeviartrasEntity.ATTACK_NONE);
        chosenAttack = DeviartrasEntity.ATTACK_NONE;
        timer        = 0;
        actionFired  = false;
        pendingMortars.clear();
        sporeWaveHitIds.clear();
        burrowDest = null;
    }

    // ── Per-attack tick logic ──────────────────────────────────────────────────

    /**
     * Overgrowth tick.
     * Animation: deviartras_overgrowth (40 t)
     *
     * Action: summons plant_turret(s) once (before particle window).
     * Particles: minecraft:dirt spawned at the "left_plant_mouth" locator
     *            from tick 15 to tick 20. Since GeckoLib locator world positions
     *            require model-bone access (client-side only), we approximate with
     *            a slight offset above the boss's position on the server side.
     *            Refine the offset with the actual locator if bone access is wired
     *            via a network packet or data-driven locator query.
     */
    private void tickOvergrowth() {
        // Fire the summon ONCE (capped inside spawnPlantTurrets)
        if (!actionFired && timer == OVERGROWTH_PARTICLE_START - 1) {
            actionFired = true;
            boss.spawnPlantTurrets();
        }

        // Seed Mortar Volley: lob telegraphed spore mortars onto the target's predicted path
        if (boss.level() instanceof ServerLevel sl) {
            boolean isMortarTick = (timer == 14 || timer == 24 || (boss.isPhase2() && timer == 34));
            LivingEntity target = boss.getTarget();
            if (isMortarTick && target != null && target.isAlive()) {
                net.minecraft.world.phys.Vec3 vel = target.getDeltaMovement();
                double tx = target.getX() + vel.x * 10.0 + (boss.getRandom().nextDouble() - 0.5) * 2.2;
                double tz = target.getZ() + vel.z * 10.0 + (boss.getRandom().nextDouble() - 0.5) * 2.2;
                BlockPos gp = DeviartrasEntity.snapToGround(sl, BlockPos.containing(tx, target.getY() + 1.0, tz));
                net.minecraft.world.phys.Vec3 startPos = new net.minecraft.world.phys.Vec3(
                        boss.getX(), boss.getY() + 1.6, boss.getZ());
                net.minecraft.world.phys.Vec3 impact = new net.minecraft.world.phys.Vec3(tx, gp.getY() + 1.0, tz);
                pendingMortars.add(new PendingMortar(startPos, impact, timer, timer + 18));

                net.ganyusbathwater.oririmod.network.NetworkHandler.sendAoEIndicatorToPlayersAround(
                        sl, gp, 2.0F, 20, 0x8855FF44);
                sl.playSound(null, boss.getX(), boss.getY() + 1.5, boss.getZ(),
                        net.minecraft.sounds.SoundEvents.WITCH_THROW, net.minecraft.sounds.SoundSource.HOSTILE, 0.9f, 1.2f);
            }

            var seedDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.35f, 1.0f, 0.25f), 1.6f);
            var it = pendingMortars.iterator();
            while (it.hasNext()) {
                PendingMortar m = it.next();
                if (timer < m.impactTick()) {
                    float frac = (float) (timer - m.startTick()) / Math.max(1, m.impactTick() - m.startTick());
                    double px = net.minecraft.util.Mth.lerp(frac, m.start().x, m.pos().x);
                    double pz = net.minecraft.util.Mth.lerp(frac, m.start().z, m.pos().z);
                    double py = net.minecraft.util.Mth.lerp(frac, m.start().y, m.pos().y) + Math.sin(frac * Math.PI) * 4.5;
                    sl.sendParticles(seedDust, px, py, pz, 3, 0.08, 0.08, 0.08, 0.0);
                    sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, px, py, pz, 2, 0.12, 0.12, 0.12, 0.02);
                } else {
                    it.remove();
                    sl.playSound(null, m.pos().x, m.pos().y, m.pos().z,
                            net.minecraft.sounds.SoundEvents.SLIME_SQUISH, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.9f);
                    sl.sendParticles(seedDust, m.pos().x, m.pos().y + 0.3, m.pos().z,
                            16, 0.7, 0.3, 0.7, 0.05);
                    sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, m.pos().x, m.pos().y + 0.5, m.pos().z,
                            18, 0.7, 0.4, 0.7, 0.08);
                    sl.sendParticles(ParticleTypes.COMPOSTER, m.pos().x, m.pos().y + 0.2, m.pos().z,
                            14, 0.8, 0.2, 0.8, 0.08);

                    net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                            m.pos().x - 2.0, m.pos().y - 0.8, m.pos().z - 2.0,
                            m.pos().x + 2.0, m.pos().y + 2.0, m.pos().z + 2.0);
                    for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, box,
                            e -> e.isAlive() && (e instanceof Player || e.getPersistentData().getBoolean("OririSummoned")))) {
                        hit.hurt(sl.damageSources().indirectMagic(boss, boss), 5.5F);
                        hit.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, true));
                    }
                }
            }
        }

        // ── Dirt particle burst at the "left_plant_mouth" locator ─────────────
        if (timer >= OVERGROWTH_PARTICLE_START && timer <= OVERGROWTH_PARTICLE_END) {
            if (boss.level() instanceof ServerLevel serverLevel) {
                double lx = boss.getX() + 0.4;
                double ly = boss.getY() + 1.6;
                double lz = boss.getZ();
                serverLevel.sendParticles(
                        ParticleTypes.MYCELIUM,
                        lx, ly, lz,
                        5, 0.15, 0.1, 0.15, 0.0);
            }
        }
    }

    private void tickVineLock() {
        // Staggered 3-point sweeping root line along the target's movement path
        if ((timer == 1 || timer == 10 || timer == 20) && boss.level() instanceof ServerLevel serverLevel) {
            LivingEntity target = boss.getTarget();
            if (target != null && target.isAlive()) {
                double lead = (timer == 1) ? 0.0 : (timer == 10 ? 8.0 : 16.0);
                net.minecraft.world.phys.Vec3 vel = target.getDeltaMovement();
                double tx = target.getX() + vel.x * lead;
                double tz = target.getZ() + vel.z * lead;
                BlockPos groundPos = DeviartrasEntity.snapToGround(
                        serverLevel, BlockPos.containing(tx, target.getY() + 1.0, tz));
                RootAttackUtil.unleash(serverLevel, groundPos, boss.getId());
            }
        }

        if (timer >= VINE_LOCK_PARTICLE_START && timer <= VINE_LOCK_PARTICLE_END) {
            if (boss.level() instanceof ServerLevel serverLevel) {
                double rx = boss.getX() + 0.5;
                double ry = boss.getY() + 1.4;
                double rz = boss.getZ();
                serverLevel.sendParticles(
                        ParticleTypes.FALLING_SPORE_BLOSSOM,
                        rx, ry, rz,
                        3, 0.1, 0.1, 0.1, 0.0);
            }
        }
    }

    private void tickSporeBlossom() {
        if (!actionFired && timer == SPORE_BLOSSOM_SPAWN_TICK) {
            actionFired = true;
            boss.spawnSporeBlossom();

            if (boss.level() instanceof ServerLevel sl) {
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        sl, boss.position().add(0, 0.15, 0), new net.minecraft.world.phys.Vec3(0, 1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                        8.5F, 16, 4);
                sl.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
                        net.minecraft.sounds.SoundEvents.WITCH_THROW, net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 0.85f);
            }
        }

        // Expanding jumpable Spore Wave: continuous visible 3D ring every tick from 20..32
        if (timer >= 20 && timer <= 32 && boss.level() instanceof ServerLevel sl) {
            float prog = (timer - 20) / 12.0F;
            float visualR = 1.2F + prog * 7.3F;
            var waveDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.4f, 0.95f, 0.3f), 1.3f);
            int pts = 24;
            for (int k = 0; k < pts; k++) {
                double ang = (Math.PI * 2.0 * k) / pts;
                double wx = boss.getX() + Math.cos(ang) * visualR;
                double wz = boss.getZ() + Math.sin(ang) * visualR;
                sl.sendParticles(waveDust, wx, boss.getY() + 0.45, wz, 1, 0.05, 0.08, 0.05, 0.0);
                if ((k & 1) == 0) {
                    sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, wx, boss.getY() + 0.65, wz, 1, 0.08, 0.1, 0.08, 0.01);
                }
            }
        }

        // Expanding jumpable Spore Wave hit checks (rings at 3.2 -> 5.8 -> 8.5 blocks)
        if ((timer == 22 || timer == 26 || timer == 30) && boss.level() instanceof ServerLevel sl) {
            float ringR = (timer == 22) ? 3.2F : (timer == 26 ? 5.8F : 8.5F);
            float innerR = ringR - 2.4F;

            net.minecraft.world.phys.AABB box = boss.getBoundingBox().inflate(ringR, 1.4, ringR);
            for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && (e instanceof Player || e.getPersistentData().getBoolean("OririSummoned")))) {
                if (sporeWaveHitIds.contains(hit.getId())) continue;
                if (hit.getY() - boss.getY() >= 1.35) continue; // Can jump over the low spore wave!
                double dx = hit.getX() - boss.getX();
                double dz = hit.getZ() - boss.getZ();
                double distSq = dx * dx + dz * dz;
                if (distSq >= innerR * innerR && distSq <= ringR * ringR) {
                    sporeWaveHitIds.add(hit.getId());
                    hit.hurt(sl.damageSources().indirectMagic(boss, boss), 6.0F);
                    hit.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, true));
                }
            }
        }
    }

    private void tickBurrow() {
        if (!(boss.level() instanceof ServerLevel sl)) return;
        if (timer == 1) {
            sl.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
                    net.minecraft.sounds.SoundEvents.ROOTED_DIRT_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 1.4f, 0.8f);
            sl.sendParticles(ParticleTypes.COMPOSTER, boss.getX(), boss.getY() + 0.5, boss.getZ(),
                    22, 0.7, 0.4, 0.7, 0.1);
        } else if (timer == 18) {
            boss.setInvisible(true);
            boss.setInvulnerable(true);

            LivingEntity target = boss.getTarget();
            double anchorX = target != null ? target.getX() : boss.getX();
            double anchorZ = target != null ? target.getZ() : boss.getZ();
            double angle = boss.getRandom().nextDouble() * Math.PI * 2.0;
            double dist = 9.0 + boss.getRandom().nextDouble() * 3.5;
            double ex = anchorX + Math.cos(angle) * dist;
            double ez = anchorZ + Math.sin(angle) * dist;
            BlockPos gp = DeviartrasEntity.snapToGround(sl, BlockPos.containing(ex, boss.getY() + 2.0, ez));
            burrowDest = new net.minecraft.world.phys.Vec3(ex, gp.getY() + 1.0, ez);

            net.ganyusbathwater.oririmod.network.NetworkHandler.sendAoEIndicatorToPlayersAround(
                    sl, gp, 3.5F, 20, 0x8844EE55);
        } else if (timer > 18 && timer < 36 && burrowDest != null) {
            // Travelling underground root/dirt trail toward emergence point
            float frac = (timer - 18) / 18.0F;
            double tx = net.minecraft.util.Mth.lerp(frac, boss.getX(), burrowDest.x);
            double ty = net.minecraft.util.Mth.lerp(frac, boss.getY(), burrowDest.y);
            double tz = net.minecraft.util.Mth.lerp(frac, boss.getZ(), burrowDest.z);
            sl.sendParticles(ParticleTypes.MYCELIUM, tx, ty + 0.2, tz, 6, 0.35, 0.15, 0.35, 0.04);
            sl.sendParticles(ParticleTypes.COMPOSTER, tx, ty + 0.3, tz, 4, 0.3, 0.2, 0.3, 0.04);
            sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM,
                    burrowDest.x, burrowDest.y + 0.4, burrowDest.z, 5, 0.9, 0.3, 0.9, 0.03);
        } else if (timer == 36) {
            boss.setInvisible(false);
            boss.setInvulnerable(false);
            if (burrowDest != null) {
                boss.teleportTo(burrowDest.x, burrowDest.y, burrowDest.z);
                sl.playSound(null, burrowDest.x, burrowDest.y, burrowDest.z,
                        net.minecraft.sounds.SoundEvents.ROOTED_DIRT_PLACE, net.minecraft.sounds.SoundSource.HOSTILE, 1.5f, 0.9f);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        sl, burrowDest.add(0, 0.1, 0), new net.minecraft.world.phys.Vec3(0, 1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                        3.5F, 30, 8);
                sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM,
                        burrowDest.x, burrowDest.y + 0.8, burrowDest.z, 28, 1.2, 0.6, 1.2, 0.1);

                net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                        burrowDest.x - 3.5, burrowDest.y - 1.0, burrowDest.z - 3.5,
                        burrowDest.x + 3.5, burrowDest.y + 2.5, burrowDest.z + 3.5);
                for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e.isAlive() && (e instanceof Player || e.getPersistentData().getBoolean("OririSummoned")))) {
                    hit.hurt(sl.damageSources().indirectMagic(boss, boss), 7.0F);
                    hit.knockback(1.1, burrowDest.x - hit.getX(), burrowDest.z - hit.getZ());
                }
            }
            boss.triggerAnim("attack_controller", "deviartras_idle");
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Returns the total animation length for the given attack constant. */
    private static int animDuration(int attack) {
        return switch (attack) {
            case DeviartrasEntity.ATTACK_OVERGROWTH    -> OVERGROWTH_ANIM_TICKS;
            case DeviartrasEntity.ATTACK_VINE_LOCK     -> VINE_LOCK_ANIM_TICKS;
            case DeviartrasEntity.ATTACK_SPORE_BLOSSOM -> SPORE_BLOSSOM_ANIM_TICKS;
            case DeviartrasEntity.ATTACK_BURROW        -> BURROW_ANIM_TICKS;
            default -> 20;
        };
    }

    /**
     * Picks a special attack without repeating the previous one.
     * In Phase 2, allows BURROW repositioning when the player crowds Deviartras.
     */
    private int pickSpecial() {
        java.util.List<Integer> options = new java.util.ArrayList<>(4);
        options.add(DeviartrasEntity.ATTACK_OVERGROWTH);
        options.add(DeviartrasEntity.ATTACK_VINE_LOCK);
        options.add(DeviartrasEntity.ATTACK_SPORE_BLOSSOM);
        LivingEntity target = boss.getTarget();
        if (boss.isPhase2() && target != null && boss.distanceToSqr(target) <= 36.0) {
            options.add(DeviartrasEntity.ATTACK_BURROW);
        }
        options.remove(Integer.valueOf(lastAttack));
        return options.get(boss.getRandom().nextInt(options.size()));
    }

    /** Fires the correct GeckoLib triggerable animation for the given attack. */
    private void triggerAnimation(int attack) {
        String animName = switch (attack) {
            case DeviartrasEntity.ATTACK_OVERGROWTH    -> "deviartras_overgrowth";
            case DeviartrasEntity.ATTACK_VINE_LOCK     -> "deviartras_vine_lock";
            case DeviartrasEntity.ATTACK_SPORE_BLOSSOM -> "deviartras_spore_blossom";
            case DeviartrasEntity.ATTACK_BURROW        -> "deviartras_burrow";
            default -> "deviartras_idle";
        };
        boss.triggerAnim("attack_controller", animName);
    }
}
