package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.ai.DeviartrasAttackGoal;
import net.ganyusbathwater.oririmod.entity.ai.DeviartrasFleeGoal;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Deviartras — Nature Boss
 *
 * ─── Stats ──────────────────────────────────────────────────────────────────
 *   HP            : 600
 *   Armor         : 10
 *   Speed         : 0.23 (standard zombie, can sprint)
 *   Knockback Res : 1.0 (immune)
 *
 * ─── Phase System ───────────────────────────────────────────────────────────
 *   Phase 2 triggers at ≤ 300 HP (50%).
 *   All mob-summon skills then spawn +1 extra unit.
 *
 * ─── Attack Roster ──────────────────────────────────────────────────────────
 *   Melee         – 10 dmg + Poison 5s  (no global CD gate)
 *   Passive Fairy   – on-hit, own 1200-t CD, spawns 1 (+1 in P2) Fairy
 *   Skill 1 – Overgrowth  : summons plant_turret(s), dirt particles ticks 15-20
 *   Skill 2 – Vine Lock   : placeholder mechanic (see vineLockMechanic())
 *   Skill 3 – Spore Blossom: summons eye_of_desolation(s) at exact tick 20
 *
 * ─── Death Sequence ─────────────────────────────────────────────────────────
 *   Step 1: Play deviartras_defeat (40 t)
 *   Step 2: Play deviartras_defeat_idle (loop)
 *   Step 3: Hold idle for 100 t
 *   Step 4: Drop 10-32 ancient_ingot, discard()
 *
 * ─── GeckoLib Controllers ───────────────────────────────────────────────────
 *   movement_controller – idle / walk
 *   attack_controller   – all attack animations (triggerable)
 *   hurt_controller     – hurt flash (triggerable)
 *   death_controller    – defeat sequence (triggerable then state-driven)
 */
public class DeviartrasEntity extends Monster implements GeoEntity, IOririBoss {

    // ── Attack-type constants (used by movement/attack controller) ─────────────
    public static final int ATTACK_NONE         = 0;
    public static final int ATTACK_MELEE        = 1;
    public static final int ATTACK_OVERGROWTH   = 2;
    public static final int ATTACK_VINE_LOCK    = 3;
    public static final int ATTACK_SPORE_BLOSSOM = 4;
    public static final int ATTACK_DEFENSIVE_THORNS = 5;
    public static final int ATTACK_BURROW       = 6;

    // ── Synced data ────────────────────────────────────────────────────────────
    /** Current attack type, synced so client-side animation controller can branch. */
    private static final EntityDataAccessor<Integer> DATA_ATTACK_TYPE =
            SynchedEntityData.defineId(DeviartrasEntity.class, EntityDataSerializers.INT);
    /** Health fraction [0,1] — synced for HUD rendering. */
    public static final EntityDataAccessor<Float> DATA_HEALTH_SYNC =
            SynchedEntityData.defineId(DeviartrasEntity.class, EntityDataSerializers.FLOAT);
    /** Bitmask for client-side VFX: 1=Phase2, 2=DefensiveThorns, 4=NaturesApostle, 8=Defeated. */
    private static final EntityDataAccessor<Integer> DATA_VISUAL_FLAGS =
            SynchedEntityData.defineId(DeviartrasEntity.class, EntityDataSerializers.INT);

    // ── GeckoLib ──────────────────────────────────────────────────────────────
    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    // ── Boss-bar ───────────────────────────────────────────────────────────────
    /**
     * ServerBossEvent drives the vanilla boss-bar HUD.
     * The two custom textures ("deviartras_progress" and "deviartrass_boss_bar")
     * are supplied via the BossEvent.BarColor / BarOverlay pairs that Forge
     * maps to the texture atlas names.  As NeoForge 1.21.1 uses the vanilla
     * boss-bar rendering pipeline, the matching bar colour is chosen by name
     * convention: PURPLE maps to the "deviartrass_boss_bar" atlas entry and
     * NOTCHED_20 overlay maps to "deviartras_progress" detail strip.
     */
    // Removed ServerBossEvent because we render it entirely on the client side like Blizza.

    // ── Phase & defeat state ───────────────────────────────────────────────────
    private boolean isPhase2      = false;
    private boolean isDefeated    = false;
    private final java.util.List<java.util.UUID> summonedMobUuids = new java.util.ArrayList<>();
    /**
     * Counts ticks since defeat was triggered.
     *
     *   0  – 40  → deviartras_defeat animation plays
     *  40  – 140 → deviartras_defeat_idle loops (100 t hold)
     *  > 140     → drop loot, discard()
     */
    private int     defeatTicks   = 0;
    private boolean lootDropped   = false;

    // ── Passive Fairy cooldown ───────────────────────────────────────────────────
    /** Independent passive cooldown – 1200 t (60 s). Does NOT share the global CD. */
    private int fairyPassiveCooldown = 0;

    // ── Natures Apostle Phase ───────────────────────────────────────────────
    private boolean naturesApostle75Triggered = false;
    private boolean naturesApostle25Triggered = false;
    private int naturesApostleTimer = 0;

    // ── Defensive Thorns State ───────────────────────────────────────────────
    private int defensiveThornsTimer = 0;
    private int defensiveThornsCooldown = 200;
    private int consecutiveMeleeHits = 0;
    private int hitDecayTimer = 0;
    private int defensiveHitCount = 0;
    private int defensiveHitDecayTimer = 0;
    private int defensiveRepulseCooldown = 0;

    // ── Hit & Run mechanic ─────────────────────────────────────────────────────
    /**
     * Counts consecutive ticks the target spends within MELEE_FLEE_RADIUS.
     * When this reaches FLEE_TRIGGER_TICKS the boss sprints away.
     */
    private int meleeProximityTicks = 0;
    private static final double MELEE_FLEE_RADIUS_SQ = 9.0;  // 3 blocks²
    private static final int    FLEE_TRIGGER_TICKS   = 100;  // 5 s

    // ── Concurrent Melee State (Briar Lash & Spore Repulse) ──────────────────
    private int meleeCooldown = 0;
    private int meleeAnimTimer = 0;
    private boolean meleeSporeRepulse = false;
    private net.minecraft.world.phys.Vec3 meleeLockedDir = new net.minecraft.world.phys.Vec3(0, 0, 1);
    private int vineGlideCooldown = 50;

    // ── References to AI goals (for coordinating cooldowns) ───────────────────
    private DeviartrasAttackGoal attackGoal;
    private DeviartrasFleeGoal   fleeGoal;

    // ── Constructor ───────────────────────────────────────────────────────────
    public DeviartrasEntity(EntityType<? extends DeviartrasEntity> type, Level level) {
        super(type, level);
        this.xpReward = 150;
        this.getPersistentData().putBoolean("IsNoxusMob", true);
        net.ganyusbathwater.oririmod.entity.ai.NoxusPathNavigation.applyPathfindingMalus(this);
    }

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new net.ganyusbathwater.oririmod.entity.ai.NoxusPathNavigation(this, level);
    }

    // ── Attributes ────────────────────────────────────────────────────────────
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH,          600.0D)
                .add(Attributes.ARMOR,                10.0D)
                .add(Attributes.MOVEMENT_SPEED,        0.23D)
                .add(Attributes.FOLLOW_RANGE,          48.0D)
                .add(Attributes.ATTACK_DAMAGE,         10.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE,   1.0D);
    }

    // ── Synced data init ───────────────────────────────────────────────────────
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK_TYPE,  ATTACK_NONE);
        builder.define(DATA_HEALTH_SYNC,  1.0f);
        builder.define(DATA_VISUAL_FLAGS, 0);
    }

    // ── AI ────────────────────────────────────────────────────────────────────
    @Override
    protected void registerGoals() {
        attackGoal = new DeviartrasAttackGoal(this);
        fleeGoal   = new DeviartrasFleeGoal(this);

        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, fleeGoal);
        this.goalSelector.addGoal(3, attackGoal);
        // Keep distance – prefers staying 8+ blocks from target for ranged attacks
        this.goalSelector.addGoal(4, new MoveTowardsTargetGoal(this, 0.9D, 32f));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 20f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        // Bosses always focus on players; summons are hit by cleaves/AoEs without hijacking boss targeting
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void setTarget(@org.jetbrains.annotations.Nullable LivingEntity target) {
        if (target != null && !(target instanceof Player)) {
            return;
        }
        super.setTarget(target);
    }


    @Override
    public void tick() {
        super.tick();

        if (this.isDefeated) {
            this.setYRot(this.yRotO);
            this.setXRot(this.xRotO);
            this.yBodyRot = this.yBodyRotO;
            this.yHeadRot = this.yHeadRotO;
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        }

        if (!this.level().isClientSide) {

            float maxHp = (float) this.getAttributeValue(Attributes.MAX_HEALTH);
            float fraction = this.getHealth() / maxHp;
            this.entityData.set(DATA_HEALTH_SYNC, fraction);

            int flags = (isPhase2 ? 1 : 0)
                    | (defensiveThornsTimer > 0 ? 2 : 0)
                    | (naturesApostleTimer > 0 ? 4 : 0)
                    | (isDefeated ? 8 : 0);
            if (this.entityData.get(DATA_VISUAL_FLAGS) != flags) {
                this.entityData.set(DATA_VISUAL_FLAGS, flags);
            }

            // ── Phase 2 trigger ───────────────────────────────────────────────
            if (!isDefeated && !isPhase2 && this.getHealth() <= 300.0f) {
                isPhase2 = true;
                if (this.level() instanceof ServerLevel sl) {
                    net.minecraft.world.phys.Vec3 pos = this.position().add(0, 0.12, 0);
                    NetworkHandler.sendElementalCircle(
                            sl, pos, new net.minecraft.world.phys.Vec3(0, 1, 0),
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                            7.2f, 18, 4);
                    NetworkHandler.sendElementalCircle(
                            sl, pos, new net.minecraft.world.phys.Vec3(0, 1, 0),
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                            3.6f, 60, 14);
                    NetworkHandler.sendBossImpactEffect(sl, this.position(), 36.0f, 150, 2.0f, 340);
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                            this.getX(), this.getY() + 1.2, this.getZ(), 24, 1.5, 0.8, 1.5, 0.1);
                }
            }

            // ── Natures Apostle Triggers ──────────────────────────────────────
            if (!isDefeated) {
                if (!naturesApostle75Triggered && this.getHealth() <= 450.0f) {
                    naturesApostle75Triggered = true;
                    naturesApostleTimer = 320; // 16 seconds
                    this.setInvisible(true);
                    if (this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
                        NetworkHandler.sendElementalCircle(
                                sl, this.position().add(0, 0.12, 0), new net.minecraft.world.phys.Vec3(0, 1, 0),
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                                3.8f, 80, 14);
                        NetworkHandler.sendBossImpactEffect(sl, this.position(), 32.0f, 110, 1.4f, 260);
                    }
                } else if (!naturesApostle25Triggered && this.getHealth() <= 150.0f) {
                    naturesApostle25Triggered = true;
                    naturesApostleTimer = 320; // 16 seconds
                    this.setInvisible(true);
                    if (this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
                        NetworkHandler.sendElementalCircle(
                                sl, this.position().add(0, 0.12, 0), new net.minecraft.world.phys.Vec3(0, 1, 0),
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                                3.8f, 80, 14);
                        NetworkHandler.sendBossImpactEffect(sl, this.position(), 32.0f, 110, 1.4f, 260);
                    }
                }
            }

            if (naturesApostleTimer > 0) {
                naturesApostleTimer--;
                
                // Quadruple the fire rate: Phase 2 is every 1 tick (20/sec), Phase 1 is every 3 ticks (6.6/sec)
                int fireRate = isPhase2 ? 1 : 3; 
                if (naturesApostleTimer % fireRate == 0 && this.level() instanceof ServerLevel sl) {
                    double angle = random.nextDouble() * Math.PI * 2;
                    double radius = random.nextDouble() * 32.0;
                    BlockPos targetPos = this.blockPosition().offset(
                        (int)(Math.cos(angle) * radius),
                        0,
                        (int)(Math.sin(angle) * radius)
                    );
                    boolean showNatureCircle = (naturesApostleTimer % 4 == 0);
                    net.ganyusbathwater.oririmod.util.RootAttackUtil.unleash(sl, targetPos, this.getId(), showNatureCircle);
                }

                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
                this.setYRot(this.yRotO); // Freeze rotation

                if (naturesApostleTimer == 0) {
                    // Pop out, restore visibility
                    this.setInvisible(false);
                    if (this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
                    }
                }
                
                // Skip other AI logic during Natures Apostle
                return;
            }

            // ── Defensive Thorns ─────────────────────────────────────────────
            if (hitDecayTimer > 0) {
                hitDecayTimer--;
                if (hitDecayTimer == 0) consecutiveMeleeHits = 0;
            }

            if (defensiveThornsCooldown > 0) {
                defensiveThornsCooldown--;
            }
            if (defensiveRepulseCooldown > 0) {
                defensiveRepulseCooldown--;
            }
            if (defensiveHitDecayTimer > 0) {
                defensiveHitDecayTimer--;
                if (defensiveHitDecayTimer == 0) {
                    defensiveHitCount = 0;
                }
            }
            if (defensiveThornsTimer > 0) {
                defensiveThornsTimer--;
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0); // Remain stationary while defending
                this.setYRot(this.yRotO);
                if (defensiveThornsTimer == 0) {
                    defensiveHitCount = 0;
                    defensiveHitDecayTimer = 0;
                    if (naturesApostleTimer <= 0) {
                        this.setAttackType(ATTACK_NONE);
                    }
                }
            }

            // ── Hit & Run mechanic ────────────────────────────────────────────
            // If target camps within 3 blocks for 100 consecutive ticks (5 s)
            // the FleeGoal receives a kick-start signal.
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && !isDefeated) {
                if (this.distanceToSqr(target) <= MELEE_FLEE_RADIUS_SQ) {
                    meleeProximityTicks++;
                    if (meleeProximityTicks >= FLEE_TRIGGER_TICKS) {
                        meleeProximityTicks = 0;
                        fleeGoal.triggerFlee(); // see DeviartrasFleeGoal
                    }
                } else {
                    if (meleeProximityTicks > 0) meleeProximityTicks--;
                }
            } else {
                meleeProximityTicks = 0;
            }

            // ── Passive Fairy cooldown tick ─────────────────────────────────────
            if (fairyPassiveCooldown > 0) fairyPassiveCooldown--;

            // ── Lateral Vine-Glide (agile caster repositioning between attacks) ──
            if (vineGlideCooldown > 0) vineGlideCooldown--;
            if (vineGlideCooldown <= 0 && target != null && target.isAlive()
                    && !isDefeated && getAttackType() == ATTACK_NONE
                    && meleeAnimTimer == 0 && !isNoAi() && this.onGround()) {
                double dSq = this.distanceToSqr(target);
                if (dSq >= 20.0 && dSq <= 576.0) {
                    double dx = target.getX() - this.getX();
                    double dz = target.getZ() - this.getZ();
                    double len = Math.sqrt(dx * dx + dz * dz);
                    if (len > 1.0E-4) {
                        double dirX = dx / len;
                        double dirZ = dz / len;
                        double sign = this.random.nextBoolean() ? 1.0 : -1.0;
                        // Lateral + slight forward/back diagonal glide
                        double glideX = (-dirZ * sign) * 0.72 + dirX * 0.22;
                        double glideZ = (dirX * sign) * 0.72 + dirZ * 0.22;
                        this.setDeltaMovement(glideX, 0.24, glideZ);
                        this.hasImpulse = true;
                        vineGlideCooldown = isPhase2() ? 55 + this.random.nextInt(20) : 70 + this.random.nextInt(25);

                        if (this.level() instanceof ServerLevel sl) {
                            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                                    SoundEvents.AZALEA_LEAVES_STEP, SoundSource.HOSTILE, 1.1f, 1.15f);
                            sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM,
                                    this.getX(), this.getY() + 0.9, this.getZ(), 14, 0.45, 0.4, 0.45, 0.06);
                            sl.sendParticles(ParticleTypes.COMPOSTER,
                                    this.getX(), this.getY() + 0.4, this.getZ(), 10, 0.4, 0.2, 0.4, 0.05);
                        }
                    }
                }
            }

            // ── Concurrent Melee Logic (Briar Lash & Spore Repulse — unblockable) ──
            if (meleeCooldown > 0) meleeCooldown--;
            if (meleeAnimTimer > 0) {
                meleeAnimTimer--;
                if (meleeAnimTimer > 8 && meleeAnimTimer % 2 == 0 && this.level() instanceof ServerLevel sl) {
                    var gatherDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.3f, 0.95f, 0.35f), 1.1f);
                    sl.sendParticles(gatherDust, this.getX(), this.getY() + 1.35, this.getZ(), 4, 0.55, 0.35, 0.55, 0.02);
                    sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, this.getX(), this.getY() + 1.5, this.getZ(), 2, 0.45, 0.3, 0.45, 0.02);
                }
                if (meleeAnimTimer == 15) {
                    // Trigger 15-tick animation so midpoint lands right at execution (meleeAnimTimer == 8)
                    triggerAnim("melee_controller", "deviartras_normal_attack");
                }
                if (meleeAnimTimer == 8 && this.level() instanceof ServerLevel sl) {
                    executeDeviartrasMelee(sl);
                }
            } else if (target != null && target.isAlive() && !isDefeated && getAttackType() == ATTACK_NONE) {
                double distSq = this.distanceToSqr(target);
                if (distSq <= 22.0 && meleeCooldown <= 0) {
                    // Spore Repulse only triggers as a defensive counter-explosion, never randomly during normal melee
                    meleeSporeRepulse = false;
                    double dx = target.getX() - this.getX();
                    double dz = target.getZ() - this.getZ();
                    double len = Math.sqrt(dx * dx + dz * dz);
                    meleeLockedDir = len > 1.0E-4
                            ? new net.minecraft.world.phys.Vec3(dx / len, 0.0, dz / len)
                            : new net.minecraft.world.phys.Vec3(0.0, 0.0, 1.0);
                    meleeAnimTimer = 40; // 32-tick (1.6s) telegraph before hit at tick 8
                    meleeCooldown = isPhase2() ? 45 : 55;

                    if (this.level() instanceof ServerLevel sl) {
                        for (int i = 1; i <= 3; i++) {
                            net.minecraft.world.phys.Vec3 p = this.position().add(meleeLockedDir.scale(i * 2.1));
                            BlockPos gp = snapDeviartrasGround(sl, BlockPos.containing(p));
                            net.ganyusbathwater.oririmod.network.NetworkHandler.sendAoEIndicatorToPlayersAround(
                                    sl, gp, 1.65F, 35, 0x8833CC55);
                        }
                    }
                }
            }

            // ── Defeat sequence ───────────────────────────────────────────────
            if (isDefeated) {
                tickDefeatSequence();
            }

            // ── Delegate attack goal cooldown tick ────────────────────────────
            if (attackGoal != null) attackGoal.tickGlobalCooldown();
        }
    }

    private void triggerDefensiveSporeRepulse(ServerLevel sl) {
        boolean isGodsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
        int poisonDur = isGodsTrial ? 120 : 80;
        float rad = 4.2F;
        float damage = isPhase2() ? 8.0F : 6.0F;

        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.3f, 0.8f);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.1f, 0.7f);
        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                sl, this.position().add(0, 0.15, 0), new net.minecraft.world.phys.Vec3(0, 1, 0),
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                rad, 14, 3);
        sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, this.getX(), this.getY() + 1.1, this.getZ(),
                32, 1.8, 0.6, 1.8, 0.08);
        sl.sendParticles(ParticleTypes.MYCELIUM, this.getX(), this.getY() + 0.4, this.getZ(),
                28, 2.0, 0.3, 2.0, 0.12);

        net.minecraft.world.phys.AABB box = this.getBoundingBox().inflate(rad, 1.5, rad);
        for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && (e instanceof Player || e.getPersistentData().getBoolean("OririSummoned")))) {
            double dx = hit.getX() - this.getX();
            double dz = hit.getZ() - this.getZ();
            if (dx * dx + dz * dz <= rad * rad) {
                hit.hurt(this.damageSources().mobAttack(this), damage);
                hit.addEffect(new MobEffectInstance(MobEffects.POISON, poisonDur, 0, false, true));
                hit.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 50, 0, false, true));
                hit.knockback(1.45, this.getX() - hit.getX(), this.getZ() - hit.getZ());
            }
        }
    }

    private void executeDeviartrasMelee(ServerLevel sl) {
        // Use indirectMagic so Deviartras's melee cannot be blocked by any shield (including Paladin)
        net.minecraft.world.damagesource.DamageSource unblockableNature = this.damageSources().indirectMagic(this, this);
        boolean isGodsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
        int poisonDur = isGodsTrial ? 120 : 80;

        if (meleeSporeRepulse) {
            // Mode A: 360° Spore Repulse + Backstep
            float rad = 4.2F;
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.3f, 0.8f);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.1f, 0.7f);
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    sl, this.position().add(0, 0.15, 0), new net.minecraft.world.phys.Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                    rad, 14, 3);
            sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, this.getX(), this.getY() + 1.1, this.getZ(),
                    32, 1.8, 0.6, 1.8, 0.08);
            sl.sendParticles(ParticleTypes.MYCELIUM, this.getX(), this.getY() + 0.4, this.getZ(),
                    28, 2.0, 0.3, 2.0, 0.12);

            net.minecraft.world.phys.AABB box = this.getBoundingBox().inflate(rad, 1.5, rad);
            for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && (e instanceof Player || e.getPersistentData().getBoolean("OririSummoned")))) {
                double dx = hit.getX() - this.getX();
                double dz = hit.getZ() - this.getZ();
                if (dx * dx + dz * dz <= rad * rad) {
                    hit.hurt(unblockableNature, isPhase2() ? 10.5F : 8.5F);
                    hit.addEffect(new MobEffectInstance(MobEffects.POISON, poisonDur, 0, false, true));
                    hit.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 50, 0, false, true));
                    hit.knockback(1.45, this.getX() - hit.getX(), this.getZ() - hit.getZ());
                }
            }

            // Backstep away from the locked target direction to reset spacing
            this.setDeltaMovement(-meleeLockedDir.x * 0.85, 0.28, -meleeLockedDir.z * 0.85);
            this.hasImpulse = true;
        } else {
            // Mode B: Briar Lash (directional 6.5-block thorny vine whip)
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.VINE_BREAK, SoundSource.HOSTILE, 1.4f, 0.85f);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2f, 1.1f);

            // Continuous 3D whipping vine arc from Deviartras out to 6.5 blocks
            var vineDust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.18f, 0.78f, 0.24f), 1.45f);
            for (int step = 1; step <= 16; step++) {
                double d = step * 0.4;
                double arcY = Math.sin((step / 16.0) * Math.PI) * 0.65;
                net.minecraft.world.phys.Vec3 vp = this.position().add(meleeLockedDir.scale(d));
                sl.sendParticles(vineDust, vp.x, this.getY() + 0.9 + arcY, vp.z, 2, 0.08, 0.08, 0.08, 0.0);
                if ((step & 1) == 0) {
                    sl.sendParticles(ParticleTypes.COMPOSTER, vp.x, this.getY() + 0.7 + arcY, vp.z, 2, 0.15, 0.15, 0.15, 0.04);
                }
            }

            java.util.Set<Integer> hitIds = new java.util.HashSet<>();
            for (int i = 1; i <= 3; i++) {
                net.minecraft.world.phys.Vec3 p = this.position().add(meleeLockedDir.scale(i * 2.1));
                BlockPos gp = snapDeviartrasGround(sl, BlockPos.containing(p));
                double py = gp.getY() + 1.05;

                sl.sendParticles(ParticleTypes.COMPOSTER, p.x, py + 0.4, p.z, 12, 0.5, 0.4, 0.5, 0.08);
                sl.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, p.x, py + 0.8, p.z, 10, 0.4, 0.4, 0.4, 0.05);

                net.minecraft.world.phys.AABB segBox = new net.minecraft.world.phys.AABB(
                        p.x - 1.65, py - 0.8, p.z - 1.65,
                        p.x + 1.65, py + 2.2, p.z + 1.65);
                for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, segBox,
                        e -> e.isAlive() && (e instanceof Player || e.getPersistentData().getBoolean("OririSummoned")))) {
                    if (hitIds.add(hit.getId())) {
                        hit.hurt(unblockableNature, isPhase2() ? 11.5F : 9.5F);
                        hit.addEffect(new MobEffectInstance(MobEffects.POISON, poisonDur + 20, 0, false, true));
                        hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, true));
                        hit.knockback(0.65, -meleeLockedDir.z, meleeLockedDir.x);
                    }
                }

                if (isPhase2()) {
                    net.minecraft.world.entity.AreaEffectCloud thornCloud = new net.minecraft.world.entity.AreaEffectCloud(sl, p.x, py, p.z);
                    thornCloud.setOwner(this);
                    thornCloud.setRadius(1.5F);
                    thornCloud.setDuration(60);
                    thornCloud.setWaitTime(5);
                    thornCloud.setParticle(ParticleTypes.FALLING_SPORE_BLOSSOM);
                    thornCloud.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
                    thornCloud.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                    sl.addFreshEntity(thornCloud);
                }
            }
        }
    }

    public static BlockPos snapToGround(ServerLevel sl, BlockPos start) {
        return snapDeviartrasGround(sl, start);
    }

    private static BlockPos snapDeviartrasGround(ServerLevel sl, BlockPos start) {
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

    // ── Boss-bar lifecycle ─────────────────────────────────────────────────────
    // Removed startSeenByPlayer and stopSeenByPlayer to prevent the vanilla boss bar from rendering.

    // ── Spawn intro title ──────────────────────────────────────────────────────
    /**
     * When Deviartras enters the world, every player within 64 blocks receives
     * the boss intro title — identical to the Blizza pattern.
     */
    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            long playersCount = 0;
            for (ServerPlayer player : serverLevel.players()) {
                if (this.distanceTo(player) <= 64.0f) {
                    NetworkHandler.sendDeviartrasTitle(player);
                    playersCount++;
                }
            }
            if (playersCount > 1) {
                double baseHp = this.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                double scalar = 1.0 + (0.1 * (playersCount - 1));
                this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(baseHp * scalar);
                this.setHealth((float)(baseHp * scalar));
            }
        }
    }

    // ── Resistances & Weaknesses ──────────────────────────────────────────────
    /**
     * Intercepts all incoming damage before it is applied.
     *
     * Immunities  : Poison, Fatal Poison, Slowness, Blindness, Weakness, Levitation
     *               → enforced via removeMobEffect() in the effect-application
     *                 callback at the bottom of this method and via the
     *                 canBeAffectedBy() override below.
     *
     * Fire weakness: 1.5× multiplier applied here.
     * Wither weakness: 1.5× multiplier applied here (damage type tag check).
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isDefeated || naturesApostleTimer > 0) return false; // Block all damage during death sequence or Natures Apostle invincibility

        if (defensiveThornsTimer > 0) {
            // 100% projectile immunity
            if (source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) {
                return false; 
            }
            
            // Melee reflection & timer reset
            if (source.getEntity() instanceof LivingEntity attacker) {
                // Thorns V logic
                int thornsLevel = 5;
                if (this.random.nextFloat() < (thornsLevel * 0.15f)) {
                    int thornsDamage = 1 + this.random.nextInt(thornsLevel);
                    attacker.hurt(this.damageSources().thorns(this), thornsDamage);
                }
                // Reset duration to punish player spam (do not reset on summon hits or AI locks forever)
                if (attacker instanceof Player) {
                    defensiveThornsTimer = 100;
                    if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
                        boolean isGodsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
                        int hitsToTrigger = isGodsTrial ? 1 : 2;
                        defensiveHitCount++;
                        defensiveHitDecayTimer = 60; // 3-second window for quick succession
                        if (defensiveHitCount >= hitsToTrigger && defensiveRepulseCooldown <= 0) {
                            defensiveHitCount = 0;
                            defensiveHitDecayTimer = 0;
                            defensiveRepulseCooldown = 25;
                            triggerDefensiveSporeRepulse(sl);
                        }
                    }
                }
                // 50% damage reduction
                amount *= 0.5f;
            }
        }

        // ── Apply weaknesses ──────────────────────────────────────────────────
        boolean isFire   = source.is(DamageTypes.ON_FIRE)
                        || source.is(DamageTypes.IN_FIRE)
                        || source.is(DamageTypes.LAVA)
                        || source.is(DamageTypes.FIREBALL);
        boolean isWither = source.is(DamageTypes.WITHER)
                        || source.is(DamageTypes.WITHER_SKULL);

        if (isFire || isWither) {
            amount *= 1.5f;
        }

        boolean result = super.hurt(source, amount);

        if (result && !this.level().isClientSide) {
            // Track consecutive player melee hits for Defensive Thorns
            if (source.getEntity() instanceof Player && !source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE) && source.getDirectEntity() == source.getEntity()) {
                consecutiveMeleeHits++;
                hitDecayTimer = 60; // 3 seconds to keep hitting
                
                if (consecutiveMeleeHits >= 4 && defensiveThornsCooldown <= 0 && defensiveThornsTimer <= 0) {
                    consecutiveMeleeHits = 0;
                    defensiveThornsTimer = 100;
                    defensiveThornsCooldown = 400;
                    if (this.level() instanceof ServerLevel sl) {
                        net.ganyusbathwater.oririmod.entity.RootVisualEntity rootVisual = net.ganyusbathwater.oririmod.entity.ModEntities.ROOT_VISUAL.get().create(sl);
                        if (rootVisual != null) {
                            rootVisual.moveTo(this.getX(), this.getY(), this.getZ(), 0, 0);
                            rootVisual.setTargetId(this.getId());
                            rootVisual.setLifespan(100);
                            sl.addFreshEntity(rootVisual);
                        }
                    }
                }
            }
            // ── Trigger hurt animation ────────────────────────────────────────
            triggerAnim("hurt_controller", "deviartras_hurt");

            // ── Passive: Fairy spawn on any hit ─────────────────────────────────
            // Independent 1200-tick cooldown (60 s), no animation required.
            if (fairyPassiveCooldown <= 0) {
                fairyPassiveCooldown = 1200;
                spawnFairy();
            }
        }
        return result;
    }

    /**
     * Prevents immune mob effects from being applied to Deviartras.
     * Overriding addEffect() is the correct NeoForge 1.21.1 hook — canBeAffectedBy
     * does not exist on LivingEntity in this mapping.
     */
    @Override
    public boolean addEffect(MobEffectInstance effectInstance, @javax.annotation.Nullable net.minecraft.world.entity.Entity entity) {
        var type = effectInstance.getEffect();
        if (type == MobEffects.POISON
         || type == MobEffects.WITHER
         || type == MobEffects.MOVEMENT_SLOWDOWN
         || type == MobEffects.BLINDNESS
         || type == MobEffects.WEAKNESS
         || type == MobEffects.LEVITATION) {
            return false; // silently reject — immunity
        }
        return super.addEffect(effectInstance, entity);
    }

    // ── Death override ────────────────────────────────────────────────────────
    @Override
    public void die(DamageSource source) {
        // Do NOT call super.die() — we intercept and run our custom sequence.
        if (!isDefeated) {
            startDefeatSequence();
        }
    }

    // ── Defeat sequence internals ─────────────────────────────────────────────

    /** Kick off the defeat sequence: freeze AI, lock HP at 1, play defeat anim. */
    private void startDefeatSequence() {
        isDefeated  = true;
        defeatTicks = 0;
        lootDropped = false;
        // Lock health at 1 so vanilla entity cleanup never fires during the sequence
        this.setHealth(1.0f);
        this.setAttackType(ATTACK_NONE);
        // Step 1: play the defeat animation (40 t)
        triggerAnim("death_controller", "deviartras_defeat");
        if (this.level() instanceof ServerLevel sl) {
            IOririBoss.despawnSummonedMobs(sl, this, summonedMobUuids);
        }
    }

    /**
     * Called every server tick while isDefeated == true.
     *
     * Timeline:
     *   tick  0 – 40  → deviartras_defeat animation (triggered in startDefeatSequence)
     *   tick 40       → switch to deviartras_defeat_idle (loop)
     *   tick 40 – 140 → hold in defeat_idle for 100 ticks (5 s)
     *   tick 140+     → drop loot and discard()
     */
    private void tickDefeatSequence() {
        defeatTicks++;

        // Step 2: at exactly tick 40, switch to the looping idle death anim
        if (defeatTicks == 40) {
            triggerAnim("death_controller", "deviartras_defeat_idle");
        }

        // Step 4: after 40 (defeat) + 100 (idle hold) = 140 ticks, drop loot & remove
        if (defeatTicks >= 140) {
            if (!lootDropped) {
                lootDropped = true;
                dropDeviartrasLoot();
            }
            if (this.level() instanceof ServerLevel sl) {
                IOririBoss.despawnSummonedMobs(sl, this, summonedMobUuids);
            }
            this.discard();
        }
    }

    /**
     * Drops between 10 and 32 stacks of oririmod:ancient_ingot at the boss's
     * position. Each stack contains a single item so the player sees a spread
     * of pickups rather than one huge pile.
     */
    private void dropDeviartrasLoot() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        
        long playersCount = sl.players().stream()
                .filter(p -> !p.isSpectator()
                        && !net.ganyusbathwater.oririmod.dungeon.DungeonManager.isHiddenDungeonObserver(sl, p)
                        && p.distanceTo(this) <= 64.0)
                .count();
        if (playersCount < 1) playersCount = 1;
        
        // Guaranteed 100% Power Soul drop
        this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.POWER_SOUL.get()));

        int drops = 10 + this.random.nextInt(23); // [10, 32]
        drops *= playersCount; // Multiply loot pool by players
        
        for (int i = 0; i < drops; i++) {
            this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.ANCIENT_INGOT.get()));
        }
        
        if (net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive()) {
            this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.IVY_BOTANIC_GUIDE.get()));
        }
    }

    // ── Mob summon helpers (used by DeviartrasAttackGoal) ─────────────────────

    /**
     * Passive skill: spawns 1 Fairy (Phase 2: 2).
     * Positions are randomised ±2 blocks around the boss.
     */
    public void spawnFairy() {
        if (!(level() instanceof ServerLevel serverLevel)) return;
        int count = isPhase2 ? 2 : 1;
        for (int i = 0; i < count; i++) {
            FairyEntity fairy = ModEntities.FAIRY.get().create(serverLevel);
            if (fairy == null) continue;
            double ox = (random.nextDouble() - 0.5) * 4.0;
            double oz = (random.nextDouble() - 0.5) * 4.0;
            fairy.setPos(this.getX() + ox, this.getY() + 1.0, this.getZ() + oz);
            fairy.finalizeSpawn(serverLevel,
                    serverLevel.getCurrentDifficultyAt(this.blockPosition()),
                    MobSpawnType.MOB_SUMMONED, null);
            fairy.setOwner(this);
            fairy.getPersistentData().putBoolean("IsNoxusMob", true);
            serverLevel.addFreshEntity(fairy);
            IOririBoss.trackSummonedMob(this, fairy, summonedMobUuids);
            NetworkHandler.sendElementalCircle(
                    serverLevel, new net.minecraft.world.phys.Vec3(fairy.getX(), this.getY() + 0.08, fairy.getZ()),
                    new net.minecraft.world.phys.Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    1.35f, 34, 10);
        }
    }

    /**
     * Skill 1 – Overgrowth: spawns plant_turret(s) within a 16-block radius.
     * The actual particle burst at ticks 15-20 is driven by DeviartrasAttackGoal.
     */
    public void spawnPlantTurrets() {
        if (!(level() instanceof ServerLevel serverLevel)) return;
        int existingTurrets = serverLevel.getEntitiesOfClass(
                VenomousPlantEntity.class, this.getBoundingBox().inflate(36.0), Entity::isAlive).size();
        int maxTurrets = 3;
        if (existingTurrets >= maxTurrets) return;

        int count = Math.min(isPhase2 ? 2 : 1, maxTurrets - existingTurrets);
        for (int i = 0; i < count; i++) {
            Entity turret = ModEntities.VENOMOUS_PLANT.get().create(serverLevel);
            if (turret == null) continue;

            // Random XZ within 4-16 block radius
            double angle  = random.nextDouble() * Math.PI * 2;
            double radius = 4.0 + random.nextDouble() * 12.0;
            double tx = this.getX() + Math.cos(angle) * radius;
            double tz = this.getZ() + Math.sin(angle) * radius;

            // ── Ground-snap: find solid surface so the plant never spawns inside a block
            // Start from the boss's Y and scan up to 16 blocks down for ground,
            // then step up past any solid blocks to land on top of them.
            BlockPos candidate = BlockPos.containing(tx, this.getY() + 1, tz);
            // Step downward until we hit something solid (or reach world bottom)
            while (candidate.getY() > serverLevel.getMinBuildHeight()
                    && serverLevel.getBlockState(candidate.below()).getCollisionShape(serverLevel, candidate.below()).isEmpty()) {
                candidate = candidate.below();
            }
            // Step upward to clear any solid blocks at the candidate position
            while (!serverLevel.getBlockState(candidate).getCollisionShape(serverLevel, candidate).isEmpty()) {
                candidate = candidate.above();
            }

            turret.setPos(candidate.getX() + 0.5, candidate.getY(), candidate.getZ() + 0.5);
            turret.getPersistentData().putBoolean("IsNoxusMob", true);
            serverLevel.addFreshEntity(turret);
            IOririBoss.trackSummonedMob(this, turret, summonedMobUuids);

            NetworkHandler.sendElementalCircle(
                    serverLevel,
                    new net.minecraft.world.phys.Vec3(candidate.getX() + 0.5, candidate.getY() + 0.08, candidate.getZ() + 0.5),
                    new net.minecraft.world.phys.Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    1.9f, 48, 12);
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    candidate.getX() + 0.5, candidate.getY() + 0.5, candidate.getZ() + 0.5, 10, 0.6, 0.4, 0.6, 0.05);
        }
    }

    /**
     * Skill 3 – Spore Blossom: spawns spore_blossom(s).
     * Called by DeviartrasAttackGoal exactly at animation tick 20.
     */
    public void spawnSporeBlossom() {
        if (!(level() instanceof ServerLevel serverLevel)) return;
        int existingBlossoms = serverLevel.getEntities(
                this, this.getBoundingBox().inflate(36.0),
                e -> e.isAlive() && e.getType() == ModEntities.SPORE_BLOSSOM.get()).size();
        int maxBlossoms = 2;
        if (existingBlossoms >= maxBlossoms) return;

        int count = Math.min(isPhase2 ? 2 : 1, maxBlossoms - existingBlossoms);
        for (int i = 0; i < count; i++) {
            Entity eye = ModEntities.SPORE_BLOSSOM.get().create(serverLevel);
            if (eye == null) continue;

            double ox = (random.nextDouble() - 0.5) * 6.0;
            double oz = (random.nextDouble() - 0.5) * 6.0;

            // ── Ground-snap: eyes spawn on the ground, never inside terrain
            BlockPos candidate = BlockPos.containing(this.getX() + ox, this.getY() + 1, this.getZ() + oz);
            while (candidate.getY() > serverLevel.getMinBuildHeight()
                    && serverLevel.getBlockState(candidate.below()).getCollisionShape(serverLevel, candidate.below()).isEmpty()) {
                candidate = candidate.below();
            }
            while (!serverLevel.getBlockState(candidate).getCollisionShape(serverLevel, candidate).isEmpty()) {
                candidate = candidate.above();
            }

            eye.setPos(candidate.getX() + 0.5, candidate.getY(), candidate.getZ() + 0.5);
            eye.getPersistentData().putBoolean("IsNoxusMob", true);
            serverLevel.addFreshEntity(eye);
            IOririBoss.trackSummonedMob(this, eye, summonedMobUuids);

            NetworkHandler.sendElementalCircle(
                    serverLevel,
                    new net.minecraft.world.phys.Vec3(candidate.getX() + 0.5, candidate.getY() + 0.08, candidate.getZ() + 0.5),
                    new net.minecraft.world.phys.Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    1.75f, 45, 12);
            NetworkHandler.sendElementalCircle(
                    serverLevel,
                    new net.minecraft.world.phys.Vec3(candidate.getX() + 0.5, candidate.getY() + 1.15, candidate.getZ() + 0.5),
                    new net.minecraft.world.phys.Vec3(this.getX() - (candidate.getX() + 0.5), 0.0, this.getZ() - (candidate.getZ() + 0.5)),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                    1.15f, 36, 10);
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR,
                    candidate.getX() + 0.5, candidate.getY() + 0.8, candidate.getZ() + 0.5, 12, 0.5, 0.5, 0.5, 0.02);
        }
    }

    // ── Helpers for AI goals ───────────────────────────────────────────────────
    public int  getAttackType()        { return this.entityData.get(DATA_ATTACK_TYPE); }
    public void setAttackType(int type){ this.entityData.set(DATA_ATTACK_TYPE, type); }
    public float getHealthFraction()   { return this.entityData.get(DATA_HEALTH_SYNC); }
    public boolean isPhase2()          { return isPhase2 || (this.entityData.get(DATA_VISUAL_FLAGS) & 1) != 0; }
    public boolean isDefensiveThornsActive() { return defensiveThornsTimer > 0 || (this.entityData.get(DATA_VISUAL_FLAGS) & 2) != 0; }
    public boolean isNaturesApostleActive()  { return naturesApostleTimer > 0 || (this.entityData.get(DATA_VISUAL_FLAGS) & 4) != 0; }
    public boolean isDefeated()        { return isDefeated || (this.entityData.get(DATA_VISUAL_FLAGS) & 8) != 0; }

    /** Suppress all AI goals while the defeat sequence is running. */
    @Override
    public boolean isNoAi() {
        return isDefeated || naturesApostleTimer > 0 || defensiveThornsTimer > 0 || super.isNoAi();
    }

    // ── Multiplayer Boss Scaling ──────────────────────────────────────────
    @Override
    public void healFromSoulTithe() {
        if (this.isAlive() && !isDefeated) {
            this.heal(this.getMaxHealth() * 0.1f);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + this.getBbHeight() / 2.0, this.getZ(), 30, 0.5, 0.5, 0.5, 0.05);
            }
        }
    }

    // ── NBT persistence ────────────────────────────────────────────────────────
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsPhase2",        isPhase2);
        tag.putBoolean("IsDefeated",      isDefeated);
        tag.putInt("DefeatTicks",         defeatTicks);
        tag.putBoolean("LootDropped",     lootDropped);
        tag.putInt("FairyPassiveCooldown",  fairyPassiveCooldown);
        tag.putInt("MeleeProximityTicks", meleeProximityTicks);
        tag.putInt("MeleeCooldown",       meleeCooldown);
        tag.putInt("MeleeAnimTimer",      meleeAnimTimer);
        tag.putBoolean("NaturesApostle75", naturesApostle75Triggered);
        tag.putBoolean("NaturesApostle25", naturesApostle25Triggered);
        tag.putInt("NaturesApostleTimer", naturesApostleTimer);
        tag.putInt("DefensiveThornsTimer", defensiveThornsTimer);
        tag.putInt("DefensiveThornsCooldown", defensiveThornsCooldown);
        IOririBoss.saveSummonedMobs(tag, summonedMobUuids);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        isPhase2           = tag.getBoolean("IsPhase2");
        isDefeated         = tag.getBoolean("IsDefeated");
        defeatTicks        = tag.getInt("DefeatTicks");
        lootDropped        = tag.getBoolean("LootDropped");
        fairyPassiveCooldown = tag.getInt("FairyPassiveCooldown");
        meleeProximityTicks = tag.getInt("MeleeProximityTicks");
        meleeCooldown      = tag.getInt("MeleeCooldown");
        meleeAnimTimer     = tag.getInt("MeleeAnimTimer");
        naturesApostle75Triggered = tag.getBoolean("NaturesApostle75");
        naturesApostle25Triggered = tag.getBoolean("NaturesApostle25");
        naturesApostleTimer       = tag.getInt("NaturesApostleTimer");
        defensiveThornsTimer      = tag.getInt("DefensiveThornsTimer");
        defensiveThornsCooldown   = tag.getInt("DefensiveThornsCooldown");
        IOririBoss.loadSummonedMobs(tag, summonedMobUuids);
    }

    // ── GeckoLib ──────────────────────────────────────────────────────────────
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {

        // ── Movement controller: idle / walk ──────────────────────────────────
        // Stops during any attack or defeat state so attack_controller can take over.
        controllers.add(new AnimationController<>(this, "movement_controller", 5, state -> {
            if (getAttackType() != ATTACK_NONE || isDefeated) return PlayState.STOP;
            if (state.isMoving()) {
                state.getController().setAnimation(
                        RawAnimation.begin().thenLoop("deviartras_walk"));
                return PlayState.CONTINUE;
            }
            state.getController().setAnimation(
                    RawAnimation.begin().thenLoop("deviartras_idle"));
            return PlayState.CONTINUE;
        }));

        // ── Melee controller (concurrent) ─────────────────────────────────────
        // This controller runs concurrently with the movement and attack controllers,
        // allowing melee swings even while casting a special.
        controllers.add(new AnimationController<>(this, "melee_controller", 0, state -> PlayState.STOP)
                .triggerableAnim("deviartras_normal_attack",
                        RawAnimation.begin().then("deviartras_normal_attack", Animation.LoopType.PLAY_ONCE)));

        // ── Attack controller (specials only) ─────────────────────────────────
        // All special attack animations are registered as triggerable animations.
        // The goal calls triggerAnim("attack_controller", animName) to start them.
        controllers.add(new AnimationController<>(this, "attack_controller", 0, state -> PlayState.STOP)
                .triggerableAnim("deviartras_overgrowth",
                        RawAnimation.begin().then("deviartras_overgrowth", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("deviartras_vine_lock",
                        RawAnimation.begin().then("deviartras_vine_lock", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("deviartras_burrow",
                        RawAnimation.begin().then("deviartras_burrow", Animation.LoopType.HOLD_ON_LAST_FRAME))
                .triggerableAnim("deviartras_spore_blossom",
                        RawAnimation.begin().then("deviartras_spore_blossom", Animation.LoopType.PLAY_ONCE)));

        // ── Hurt controller ───────────────────────────────────────────────────
        controllers.add(new AnimationController<>(this, "hurt_controller", 2, state -> PlayState.STOP)
                .triggerableAnim("deviartras_hurt",
                        RawAnimation.begin().then("deviartras_hurt", Animation.LoopType.PLAY_ONCE)));

        // ── Death / defeat controller ─────────────────────────────────────────
        // Step 1 (defeat anim) is triggered via triggerAnim from startDefeatSequence().
        // Step 2 (defeat_idle loop) is triggered via triggerAnim from tickDefeatSequence().
        controllers.add(new AnimationController<>(this, "death_controller", 0, state -> PlayState.STOP)
                // Play once, hold on last frame — boss lies frozen until idle kicks in
                .triggerableAnim("deviartras_defeat",
                        RawAnimation.begin().then("deviartras_defeat", Animation.LoopType.HOLD_ON_LAST_FRAME))
                // Loops indefinitely; the 100-tick hold is tracked in defeatTicks (server-side)
                .triggerableAnim("deviartras_defeat_idle",
                        RawAnimation.begin().then("deviartras_defeat_idle", Animation.LoopType.LOOP)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    @Override
    public boolean canAttack(net.minecraft.world.entity.LivingEntity target) {
        if (target.getType().is(net.ganyusbathwater.oririmod.entity.custom.NoxusKnightEntity.NOXUS_MOBS) || target.getPersistentData().getBoolean("IsNoxusMob")) {
            return false;
        }
        return super.canAttack(target);
    }
}
