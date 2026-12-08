package net.ganyusbathwater.oririmod.entity.ai;

import net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class PatientiaAttackGoal extends Goal {

    private final PatientiaEntity boss;
    private int timer = 0;
    private int chosenAttack = PatientiaEntity.ATTACK_NONE;
    private int attackDuration = 40;
    private boolean actionFired = false;

    // Projectile state
    private int projectileCount = 0;

    // Active Giant Sword Grid follow-up projectile pressure (forces movement out of safe grid cells!)
    private BlockPos activeGridAnchor = null;
    private boolean activeSliceIsGrid = false;
    private int gridProjectileInterval = 16;

    // Cooldown timers
    private long nextAttackTime = 0;
    private long nextHeavyAttackTime = 0;
    private static final int BASE_HEAVY_COOLDOWN = 240; // 12s base cooldown for heavy attacks (Grid & Circle)
    private static final int HEAVY_COOLDOWN_REDUCTION = 40; // Reduced by 2s when Gods' Trial is active

    public PatientiaAttackGoal(PatientiaEntity boss) {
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
        if (boss.level().getGameTime() < nextAttackTime) return false;

        LivingEntity target = boss.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        if (boss.isDefeated() || boss.getAttackType() != chosenAttack) return false;
        return timer < attackDuration;
    }

    @Override
    public void start() {
        timer = 0;
        actionFired = false;
        projectileCount = 0;
        activeGridAnchor = null;
        activeSliceIsGrid = false;
        boss.getNavigation().stop();

        boolean canUseHeavy = boss.level().getGameTime() >= nextHeavyAttackTime;

        if (canUseHeavy) {
            int r = boss.getRandom().nextInt(100);
            if (r < 25) {
                chosenAttack = PatientiaEntity.ATTACK_MAGIC_PROJECTILE;
            } else if (r < 55) {
                chosenAttack = PatientiaEntity.ATTACK_MAGIC_CIRCLES;
            } else if (r < 85) {
                chosenAttack = PatientiaEntity.ATTACK_GIANT_SLICE;
            } else {
                if (boss.getHealthFraction() <= 0.5f) {
                    chosenAttack = PatientiaEntity.ATTACK_HEAVENLY_EXEC;
                } else {
                    chosenAttack = PatientiaEntity.ATTACK_MAGIC_PROJECTILE;
                }
            }
        } else {
            if (boss.getHealthFraction() <= 0.5f) {
                chosenAttack = boss.getRandom().nextBoolean()
                        ? PatientiaEntity.ATTACK_MAGIC_PROJECTILE
                        : PatientiaEntity.ATTACK_HEAVENLY_EXEC;
            } else {
                chosenAttack = PatientiaEntity.ATTACK_MAGIC_PROJECTILE;
            }
        }

        if (chosenAttack == PatientiaEntity.ATTACK_MAGIC_CIRCLES || chosenAttack == PatientiaEntity.ATTACK_GIANT_SLICE) {
            boolean isHigherDifficulty = false;
            if (boss.level() instanceof ServerLevel sl) {
                isHigherDifficulty = net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
            }
            int heavyCooldown = isHigherDifficulty ? (BASE_HEAVY_COOLDOWN - HEAVY_COOLDOWN_REDUCTION) : BASE_HEAVY_COOLDOWN;
            nextHeavyAttackTime = boss.level().getGameTime() + heavyCooldown;
        }

        attackDuration = baseAnimDuration(chosenAttack);
        boss.setAttackType(chosenAttack);
    }

    @Override
    public void tick() {
        timer++;
        boss.getNavigation().stop();

        LivingEntity target = boss.getTarget();
        if (target != null && target.isAlive() && chosenAttack != PatientiaEntity.ATTACK_GIANT_SLICE) {
            boss.getLookControl().setLookAt(target, 45.0f, 45.0f);
        }

        switch (chosenAttack) {
            case PatientiaEntity.ATTACK_MAGIC_PROJECTILE:
                tickProjectiles(target);
                break;
            case PatientiaEntity.ATTACK_MAGIC_CIRCLES:
                tickMagicCircles(target);
                break;
            case PatientiaEntity.ATTACK_GIANT_SLICE:
                tickGiantSlice(target);
                break;
            case PatientiaEntity.ATTACK_HEAVENLY_EXEC:
                tickHeavenlyExec(target);
                break;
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
        actionFired = false;
        activeGridAnchor = null;
        activeSliceIsGrid = false;

        boss.setGlobalAttackCooldown(30); // 1.5s recovery before next attack
        nextAttackTime = boss.level().getGameTime() + boss.getRandom().nextInt(20) + 40; // 2.0 to 3.0s
    }

    // ── Attack Ticks ─────────────────────────────────────────────────────────

    private void tickProjectiles(LivingEntity target) {
        // Spawn 6 hovering swords (1 every 5 ticks from tick 5 to tick 30); each locks & fires after 40 ticks
        if (timer % 5 == 0 && projectileCount < 6) {
            projectileCount++;
            if (boss.level() instanceof ServerLevel sl && target != null) {
                net.ganyusbathwater.oririmod.entity.SwordProjectileEntity sword =
                        new net.ganyusbathwater.oririmod.entity.SwordProjectileEntity(sl, boss);

                double offsetX = (sl.random.nextDouble() - 0.5) * 6.0;
                double offsetY = 2.0 + (sl.random.nextDouble() * 3.0);
                double offsetZ = (sl.random.nextDouble() - 0.5) * 6.0;

                double sx = boss.getX() + offsetX;
                double sy = boss.getY() + offsetY;
                double sz = boss.getZ() + offsetZ;

                sword.setPos(sx, sy, sz);
                sword.setTargetId(target.getUUID());
                sword.setOwner(boss);
                sword.setNoxusOwned(true);
                sl.addFreshEntity(sword);

                // Overhead self-building LIGHT portal gate where the blade materializes
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        sl, new Vec3(sx, sy + 1.0, sz), new Vec3(0, -1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                        1.45f, 48, 12);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        sx, sy + 0.8, sz, 6, 0.35, 0.25, 0.35, 0.04);
            }
        }
    }

    private void tickMagicCircles(LivingEntity target) {
        if (!actionFired && timer == 8) {
            actionFired = true;
            if (boss.level() instanceof ServerLevel sl) {
                net.ganyusbathwater.oririmod.entity.SwordCircleEntity circle =
                        new net.ganyusbathwater.oririmod.entity.SwordCircleEntity(
                                net.ganyusbathwater.oririmod.entity.ModEntities.SWORD_CIRCLE.get(), sl);

                circle.setOwnerId(boss.getUUID());
                circle.setNoxusOwned(true);
                if (target != null) {
                    circle.setTargetId(target.getUUID());
                } else {
                    circle.setTargetId(boss.getUUID());
                }
                circle.setPos(boss.getX(), boss.getY() + 3.0, boss.getZ());
                sl.addFreshEntity(circle);

                Vec3 lookDir = (target != null)
                        ? target.position().subtract(boss.position()).multiply(1, 0, 1).normalize()
                        : boss.getLookAngle().multiply(1, 0, 1).normalize();
                if (lookDir.lengthSqr() < 1e-4) lookDir = new Vec3(0, 0, 1);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        sl, boss.position().add(0, 2.6, 0).subtract(lookDir.scale(0.8)), lookDir,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                        2.6f, 60, 14);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        boss.getX(), boss.getY() + 2.6, boss.getZ(), 12, 0.8, 0.6, 0.8, 0.05);
            }
        }
    }

    private void tickGiantSlice(LivingEntity target) {
        if (!actionFired && timer == 10) {
            actionFired = true;
            if (boss.level() instanceof ServerLevel sl) {
                BlockPos anchor = (target != null && target.isAlive()) ? target.blockPosition() : boss.blockPosition();
                boolean isGodsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
                boolean isHard = sl.getDifficulty() == net.minecraft.world.Difficulty.HARD;

                if (boss.getRandom().nextBoolean()) {
                    // GIANT SWORD SLICE GRID (faster waves + sword projectiles targeting empty cells between lines!)
                    double radius = 20.0;
                    double gap = 4.0;
                    int chargeDelay = isGodsTrial ? 22 : 28;
                    int gridInterval = isGodsTrial ? 16 : (isHard ? 20 : 24);
                    float speed = 3.0f;

                    activeSliceIsGrid = true;
                    activeGridAnchor = anchor;
                    gridProjectileInterval = isGodsTrial ? 12 : 16;
                    attackDuration = Math.max(attackDuration, 10 + gridInterval * 3 + chargeDelay + 18);

                    // Grand LIGHT ground seal beneath Patientia as she weaves the blade grid
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                            sl, boss.position().add(0, 0.12, 0), new Vec3(0, 1, 0),
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                            3.4f, attackDuration - 10, 14);

                    for (double x = -radius; x <= radius; x += gap) {
                        spawnSlice(sl, anchor.getX() + x + 0.5, anchor.getY(), anchor.getZ() + radius + 0.5,
                                0, chargeDelay, speed, 42.0f, new Vec3(0, 0, -1));
                    }
                    for (double z = -radius; z <= radius; z += gap) {
                        spawnSlice(sl, anchor.getX() - radius + 0.5, anchor.getY(), anchor.getZ() + z + 0.5,
                                gridInterval, chargeDelay, speed, 42.0f, new Vec3(1, 0, 0));
                    }
                    for (double x = -radius; x <= radius; x += gap) {
                        spawnSlice(sl, anchor.getX() + x + 0.5, anchor.getY(), anchor.getZ() - radius + 0.5,
                                gridInterval * 2, chargeDelay, speed, 42.0f, new Vec3(0, 0, 1));
                    }
                    for (double z = -radius; z <= radius; z += gap) {
                        spawnSlice(sl, anchor.getX() + radius + 0.5, anchor.getY(), anchor.getZ() + z + 0.5,
                                gridInterval * 3, chargeDelay, speed, 42.0f, new Vec3(-1, 0, 0));
                    }
                } else {
                    // REWORKED CLOCKWORK SWORD CIRCLE:
                    // Deterministic rotating star waves (1 blade per diameter -> zero overlapping duplicate lines!).
                    // Each wave clears right as the next rotated wave appears so the red ground AoE is crystal clear.
                    double radius = 18.0;
                    int diameters = (isGodsTrial || isHard) ? 4 : 3; // 3 lines (60-deg wedges) or 4 lines (45-deg wedges)
                    int waves = isGodsTrial ? 5 : 4;
                    int chargeDelay = isGodsTrial ? 22 : 28;
                    int waveInterval = isGodsTrial ? 28 : 34; // > chargeDelay so waves never tangle into spaghetti!
                    float speed = 3.0f;
                    double halfStepAngle = Math.PI / (diameters * 2.0); // Rotate halfway into previous safe wedges

                    activeSliceIsGrid = false;
                    attackDuration = Math.max(attackDuration, 10 + (waves - 1) * waveInterval + chargeDelay + 16);

                    for (int wave = 0; wave < waves; wave++) {
                        double waveOffset = wave * halfStepAngle;
                        for (int d = 0; d < diameters; d++) {
                            double angle = (Math.PI * d) / diameters + waveOffset;
                            double x = anchor.getX() + 0.5 + Math.cos(angle) * radius;
                            double z = anchor.getZ() + 0.5 + Math.sin(angle) * radius;
                            Vec3 dir = new Vec3(-Math.cos(angle), 0, -Math.sin(angle));
                            spawnSlice(sl, x, anchor.getY(), z, wave * waveInterval, chargeDelay, speed, (float) (radius * 2.0), dir);

                            // Every Clockwork Star wave etches vertical LIGHT portal gates timed to its exact delay!
                            double py = findSurfaceY(sl, BlockPos.containing(x, anchor.getY(), z), anchor.getY());
                            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                    sl, new Vec3(x, py + 1.6, z), dir,
                                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                                    2.0f, chargeDelay + 14, 10, wave * waveInterval);
                        }
                    }
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossImpactEffect(
                            sl, Vec3.atCenterOf(anchor), 34.0f, 95, 1.1f, 200);
                }
            }
        }

        // During Grid mode, drop Sword Projectiles onto empty cells between grid lines so the player must keep moving!
        if (activeSliceIsGrid && activeGridAnchor != null && timer >= 20 && timer <= attackDuration - 24) {
            if ((timer - 20) % gridProjectileInterval == 0 && boss.level() instanceof ServerLevel sl) {
                spawnGridCellProjectiles(sl, target);
            }
        }
    }

    private void spawnGridCellProjectiles(ServerLevel sl, LivingEntity target) {
        // Grid lines are at anchor + 4*k + 0.5, so empty safe cells sit centered at anchor + 4*k + 2.5
        int targetCellX = 0;
        int targetCellZ = 0;
        if (target != null && target.isAlive()) {
            targetCellX = Math.max(-4, Math.min(4, (int) Math.floor((target.getX() - activeGridAnchor.getX() - 0.5) / 4.0)));
            targetCellZ = Math.max(-4, Math.min(4, (int) Math.floor((target.getZ() - activeGridAnchor.getZ() - 0.5) / 4.0)));
        }

        // Always pressure the player's current safe cell + 1 nearby adjacent safe cell
        spawnCellSword(sl, targetCellX, targetCellZ);
        int offX = sl.random.nextInt(3) - 1;
        int offZ = sl.random.nextInt(3) - 1;
        if (offX == 0 && offZ == 0) offX = sl.random.nextBoolean() ? 1 : -1;
        int adjX = Math.max(-4, Math.min(4, targetCellX + offX));
        int adjZ = Math.max(-4, Math.min(4, targetCellZ + offZ));
        spawnCellSword(sl, adjX, adjZ);
    }

    private void spawnCellSword(ServerLevel sl, int cellIdxX, int cellIdxZ) {
        double wx = activeGridAnchor.getX() + cellIdxX * 4.0 + 2.5;
        double wz = activeGridAnchor.getZ() + cellIdxZ * 4.0 + 2.5;
        double groundY = findSurfaceY(sl, BlockPos.containing(wx, activeGridAnchor.getY(), wz), activeGridAnchor.getY());
        BlockPos groundBlock = BlockPos.containing(wx, groundY - 0.5, wz);

        net.ganyusbathwater.oririmod.entity.SwordProjectileEntity sword =
                new net.ganyusbathwater.oririmod.entity.SwordProjectileEntity(sl, boss);
        sword.setPos(wx, groundY + 10.5, wz);
        sword.setOwner(boss);
        sword.setNoxusOwned(true);
        sword.setFixedTargetPos(groundBlock, 42); // 2.1s red ground circle telegraph before visible descent
        sl.addFreshEntity(sword);

        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                sl, new Vec3(wx, groundY + 11.4, wz), new Vec3(0, -1, 0),
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                1.3f, 50, 10);
    }

    private void spawnSlice(ServerLevel sl, double x, double fallbackY, double z,
                            int delay, int chargeDelay, float speed, float travelDist, Vec3 dir) {
        double groundY = findSurfaceY(sl, BlockPos.containing(x, fallbackY, z), fallbackY);
        net.ganyusbathwater.oririmod.entity.custom.GiantSwordSliceEntity sword =
                new net.ganyusbathwater.oririmod.entity.custom.GiantSwordSliceEntity(
                        net.ganyusbathwater.oririmod.entity.ModEntities.GIANT_SWORD_SLICE.get(), sl);
        sword.setPos(x, groundY, z);
        sword.ownerId = boss.getUUID();
        sword.configureSlice(delay, chargeDelay, speed, travelDist);
        sword.setDirection(dir);
        sl.addFreshEntity(sword);
    }

    private static double findSurfaceY(ServerLevel sl, BlockPos start, double fallbackY) {
        // Scan within +/- 4 blocks vertically to hug uneven arena terrain
        for (int dy = 4; dy >= -4; dy--) {
            BlockPos check = start.offset(0, dy, 0);
            if (!sl.getBlockState(check).getCollisionShape(sl, check).isEmpty()
                    && sl.getBlockState(check.above()).getCollisionShape(sl, check.above()).isEmpty()) {
                return check.getY() + 1.0;
            }
        }
        return fallbackY;
    }

    private void tickHeavenlyExec(LivingEntity target) {
        if (!actionFired && timer == 12) {
            actionFired = true;
            if (boss.level() instanceof ServerLevel sl) {
                BlockPos targetPos = (target != null && target.isAlive()) ? target.blockPosition() : boss.blockPosition();
                net.ganyusbathwater.oririmod.entity.custom.GiantSwordEntity sword =
                        new net.ganyusbathwater.oririmod.entity.custom.GiantSwordEntity(
                                net.ganyusbathwater.oririmod.entity.ModEntities.GIANT_SWORD.get(), sl);
                sword.setPos(targetPos.getX() + 0.5, targetPos.getY() + 15.0, targetPos.getZ() + 0.5);
                sword.ownerId = boss.getUUID();
                sword.configure(60, -3.5f, 20.0f, 10.0f, 7.0f, 5.0f, 80);
                sl.addFreshEntity(sword);

                // Colossal 3D telescoping LIGHT Sky Gate + descending golden light shafts for Heavenly Execution!
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        sl, new Vec3(targetPos.getX() + 0.5, targetPos.getY() + 15.6, targetPos.getZ() + 0.5),
                        new Vec3(0, -1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SKY_GATE,
                        8.0f, 88, 18);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        targetPos.getX() + 0.5, targetPos.getY() + 15.0, targetPos.getZ() + 0.5,
                        20, 3.0, 0.5, 3.0, 0.08);
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static int baseAnimDuration(int attack) {
        return switch (attack) {
            case PatientiaEntity.ATTACK_MAGIC_PROJECTILE -> 50;  // 2.5s
            case PatientiaEntity.ATTACK_MAGIC_CIRCLES -> 58;     // 2.9s (matches 50-tick SwordCircle charge + strike)
            case PatientiaEntity.ATTACK_GIANT_SLICE -> 130;      // Dynamically expanded to match wave duration
            case PatientiaEntity.ATTACK_HEAVENLY_EXEC -> 65;     // 3.25s (gives time to dodge drop before next cast)
            default -> 20;
        };
    }
}
