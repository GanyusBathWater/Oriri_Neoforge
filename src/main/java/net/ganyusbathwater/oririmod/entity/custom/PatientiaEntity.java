package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class PatientiaEntity extends Monster implements GeoEntity, IOririBoss {

    // ── Attack-type constants ─────────────────────────────────────────────
    public static final int ATTACK_NONE             = 0;
    public static final int ATTACK_MELEE_RIGHT      = 1;
    public static final int ATTACK_MELEE_LEFT       = 2;
    public static final int ATTACK_DEFENSIVE        = 3;
    public static final int ATTACK_MAGIC_PROJECTILE = 4;
    public static final int ATTACK_MAGIC_CIRCLES    = 5;
    public static final int ATTACK_GIANT_SLICE      = 6;
    public static final int ATTACK_HEAVENLY_EXEC    = 7;

    // ── Synced data ────────────────────────────────────────────────────────────
    public static final float MELEE_SLASH_RADIUS = 6.5F;
    public static final int MELEE_INDICATOR_DURATION_TICKS = 26;
    public static final float BUZZSAW_RADIUS = 3.5F;
    private static final int BUZZSAW_WINDUP_TICKS = 10; // 0.5s warning before buzzsaw damage starts

    public static final EntityDataAccessor<Integer> DATA_ATTACK_TYPE =
            SynchedEntityData.defineId(PatientiaEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Float> DATA_HEALTH_SYNC =
            SynchedEntityData.defineId(PatientiaEntity.class, EntityDataSerializers.FLOAT);
    public static final EntityDataAccessor<Boolean> DATA_DEFEATED =
            SynchedEntityData.defineId(PatientiaEntity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Float> DATA_MELEE_YAW =
            SynchedEntityData.defineId(PatientiaEntity.class, EntityDataSerializers.FLOAT);
    public static final EntityDataAccessor<Integer> DATA_MELEE_SEQ =
            SynchedEntityData.defineId(PatientiaEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> DATA_MELEE_COMBO_INDEX =
            SynchedEntityData.defineId(PatientiaEntity.class, EntityDataSerializers.INT);

    // ── GeckoLib ──────────────────────────────────────────────────────────────
    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    // ── State variables ───────────────────────────────────────────────────────
    private boolean isDefeated = false;
    private int defeatTicks = 0;
    private boolean lootDropped = false;

    // ── Defensive Buzzsaw State ─────────────────────────────────────────────
    private int defensiveTimer = 0;
    private int defensiveCooldown = 100; // 5s grace on spawn before first defensive proc
    private int consecutiveMeleeHits = 0;
    private int hitDecayTimer = 0;
    private int buzzsawActiveTicks = 0;

    // ── Combat AI Variables ──────────────────────────────────────────────────
    private int globalAttackCooldown = 40; // 2s pause after spawn before first attack
    private boolean halfHealthTriggered = false;
    public net.minecraft.core.BlockPos arenaCenter = null;

    // ── Client-side AoE indicator tracking ───────────────────────────────────
    private int clientLastAttackType = ATTACK_NONE;
    private int clientLastMeleeSeq = 0;
    private boolean clientBuzzsawIndicatorActive = false;
    
    // ── Constructor ───────────────────────────────────────────────────────────
    public PatientiaEntity(EntityType<? extends PatientiaEntity> type, Level level) {
        super(type, level);
        this.xpReward = 200;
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
                .add(Attributes.MAX_HEALTH,          700.0D)
                .add(Attributes.ARMOR,                15.0D)
                .add(Attributes.MOVEMENT_SPEED,        0.23D)
                .add(Attributes.FOLLOW_RANGE,          64.0D)
                .add(Attributes.ATTACK_DAMAGE,         12.5D)
                .add(Attributes.KNOCKBACK_RESISTANCE,   1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK_TYPE,       ATTACK_NONE);
        builder.define(DATA_HEALTH_SYNC,       1.0f);
        builder.define(DATA_DEFEATED,          false);
        builder.define(DATA_MELEE_YAW,         0.0f);
        builder.define(DATA_MELEE_SEQ,         0);
        builder.define(DATA_MELEE_COMBO_INDEX, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new net.ganyusbathwater.oririmod.entity.ai.PatientiaMeleeAttackGoal(this));
        this.goalSelector.addGoal(3, new net.ganyusbathwater.oririmod.entity.ai.PatientiaAttackGoal(this));
        this.goalSelector.addGoal(4, new PatientiaChaseGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0D));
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

        if (this.isDefeated()) {
            this.setYRot(this.yRotO);
            this.setXRot(this.xRotO);
            this.yBodyRot = this.yBodyRotO;
            this.yHeadRot = this.yHeadRotO;
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        } else {
            int attack = this.getAttackType();
            if (attack == ATTACK_MELEE_RIGHT || attack == ATTACK_MELEE_LEFT) {
                float lockedYaw = this.getMeleeYaw();
                this.setYRot(lockedYaw);
                this.yBodyRot = lockedYaw;
                this.yHeadRot = lockedYaw;
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            } else if (this.isBuzzsawActive()) {
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
                this.setYRot(this.yRotO);
                this.yBodyRot = this.yBodyRotO;
            }
        }

        if (this.level().isClientSide) {
            int attack = this.getAttackType();
            boolean isMelee = (attack == ATTACK_MELEE_RIGHT || attack == ATTACK_MELEE_LEFT);
            boolean wasMelee = (clientLastAttackType == ATTACK_MELEE_RIGHT || clientLastAttackType == ATTACK_MELEE_LEFT);
            boolean buzzsaw = this.isBuzzsawActive();

            if (this.isDefeated()) {
                if (wasMelee) {
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getMeleeIndicatorId());
                    clientLastAttackType = ATTACK_NONE;
                }
                if (clientBuzzsawIndicatorActive) {
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getBuzzsawIndicatorId());
                    clientBuzzsawIndicatorActive = false;
                }
            } else {
                int meleeSeq = this.getMeleeSeq();
                if (isMelee && meleeSeq != clientLastMeleeSeq) {
                    clientLastMeleeSeq = meleeSeq;
                    float startAngleRad = (float) Math.toRadians(this.getMeleeYaw());
                    int indicatorDuration = getMeleeHitTicks(this.getMeleeComboIndex());
                    // Remove previous half-circle first so follow-up combo swings get a fresh fade-in & pulse
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getMeleeIndicatorId());
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addArcIndicator(
                            getMeleeIndicatorId(),
                            this.blockPosition(),
                            MELEE_SLASH_RADIUS,
                            startAngleRad,
                            (float) Math.PI,
                            indicatorDuration,
                            0x88FF0000
                    );
                } else if (attack != clientLastAttackType && wasMelee && buzzsaw) {
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getMeleeIndicatorId());
                }
                clientLastAttackType = attack;

                if (buzzsaw) {
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addCircleIndicator(
                            getBuzzsawIndicatorId(),
                            this.blockPosition(),
                            BUZZSAW_RADIUS,
                            4,
                            0x88FF0000
                    );
                    clientBuzzsawIndicatorActive = true;
                } else if (clientBuzzsawIndicatorActive) {
                    net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getBuzzsawIndicatorId());
                    clientBuzzsawIndicatorActive = false;
                }
            }
        }

        if (!this.level().isClientSide) {
            float maxHp = (float) this.getAttributeValue(Attributes.MAX_HEALTH);
            float fraction = this.getHealth() / maxHp;
            this.entityData.set(DATA_HEALTH_SYNC, fraction);

            // Half-health awakening (unlocks chained half-circle combos + signature LIGHT impact pulse)
            if (!isDefeated && !halfHealthTriggered && fraction <= 0.5f) {
                halfHealthTriggered = true;
                if (this.level() instanceof ServerLevel sl) {
                    net.minecraft.world.phys.Vec3 pos = this.position().add(0, 0.12, 0);
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                            sl, pos, new net.minecraft.world.phys.Vec3(0, 1, 0),
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                            7.5f, 18, 4);
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                            sl, pos, new net.minecraft.world.phys.Vec3(0, 1, 0),
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                            3.6f, 55, 14);
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossImpactEffect(
                            sl, this.position(), 36.0f, 150, 2.0f, 340);
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            this.getX(), this.getY() + 1.2, this.getZ(), 24, 1.4, 0.8, 1.4, 0.12);
                }
            }

            if (globalAttackCooldown > 0) {
                globalAttackCooldown--;
            }

            // ── Defensive Buzzsaw Timers ─────────────────────────────────────────
            if (hitDecayTimer > 0) {
                hitDecayTimer--;
                if (hitDecayTimer == 0) consecutiveMeleeHits = 0;
            }

            if (defensiveCooldown > 0) {
                defensiveCooldown--;
            }

            if (defensiveTimer > 0) {
                defensiveTimer--;
                if (this.getAttackType() != ATTACK_DEFENSIVE && !isDefeated) {
                    this.setAttackType(ATTACK_DEFENSIVE);
                }
                if (defensiveTimer == 0) {
                    if (this.getAttackType() == ATTACK_DEFENSIVE) {
                        this.setAttackType(ATTACK_NONE);
                    }
                    this.setGlobalAttackCooldown(20);
                }
            }

            // ── Active Buzzsaw Damage (1:1 synced with ATTACK_DEFENSIVE & ATTACK_GIANT_SLICE) ──
            if (this.isBuzzsawActive()) {
                this.getNavigation().stop();
                buzzsawActiveTicks++;

                // 0.5s windup warning before dealing periodic buzzsaw damage every 0.5s
                if (buzzsawActiveTicks >= BUZZSAW_WINDUP_TICKS && (buzzsawActiveTicks - BUZZSAW_WINDUP_TICKS) % 10 == 0) {
                    if (this.level() instanceof ServerLevel sl) {
                        double radSq = BUZZSAW_RADIUS * BUZZSAW_RADIUS;
                        net.minecraft.world.phys.AABB sweepBox = this.getBoundingBox().inflate(BUZZSAW_RADIUS + 0.5, 2.0, BUZZSAW_RADIUS + 0.5);
                        java.util.List<LivingEntity> hitTargets = sl.getEntitiesOfClass(LivingEntity.class, sweepBox,
                                e -> e.isAlive() && e != this && !isNoxusFaction(e));
                        for (LivingEntity hit : hitTargets) {
                            double dx = hit.getX() - this.getX();
                            double dz = hit.getZ() - this.getZ();
                            if (dx * dx + dz * dz > radSq) continue;

                            hit.hurt(this.damageSources().mobAttack(this), 7.5f);
                            // Gentle outward knockback to push melee players away from the saw
                            hit.knockback(0.55D, -dx, -dz);
                            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                                    hit.getX(), hit.getY() + 1.0, hit.getZ(), 1, 0, 0, 0, 0);
                        }
                    }
                }
            } else {
                buzzsawActiveTicks = 0;
            }

            // ── Defeat sequence ───────────────────────────────────────────────
            if (isDefeated) {
                tickDefeatSequence();
            }
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (this.arenaCenter == null) {
            this.arenaCenter = this.blockPosition();
        }
        if (!this.level().isClientSide && this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            long playersCount = 0;
            for (net.minecraft.server.level.ServerPlayer player : serverLevel.players()) {
                if (this.distanceTo(player) <= 64.0f) {
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendPatientiaTitle(player);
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

    // ── Resistances & Defense Triggers ────────────────────────────────────────
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (isDefeated) {
                this.discard();
                return true;
            }
        } else {
            if (this.isDefeated() || this.isBuzzsawActive()) return false; // Invincible during defeat or buzzsaw
        }

        // Immune to own magic
        if (source.getEntity() == this || source.getDirectEntity() == this) return false;

        boolean result = super.hurt(source, amount);

        if (result && !this.level().isClientSide) {
            // Track consecutive close-range melee hits for Defensive Buzzsaw
            boolean isDirectMelee = source.getEntity() != null
                    && source.getDirectEntity() == source.getEntity()
                    && !source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                    && !source.is(DamageTypes.THORNS);
            if (isDirectMelee) {
                if (consecutiveMeleeHits == 0) {
                    hitDecayTimer = 60; // 3 seconds to land remaining hits
                }
                consecutiveMeleeHits++;

                if (consecutiveMeleeHits >= 4 && defensiveCooldown <= 0 && !this.isBuzzsawActive()) {
                    consecutiveMeleeHits = 0;
                    hitDecayTimer = 0;
                    defensiveTimer = 80; // 4 seconds invincible buzzsaw
                    defensiveCooldown = 360; // 18 seconds cooldown
                    buzzsawActiveTicks = 0;
                    this.getNavigation().stop();
                    this.triggerAnim("attack_controller", "stop");
                    this.setAttackType(ATTACK_DEFENSIVE);
                }
            }
            // Trigger hurt animation
            triggerAnim("hurt_controller", "patientia_hurt");
        }
        return result;
    }

    // ── Defeat sequence ───────────────────────────────────────────────
    @Override
    public void die(DamageSource source) {
        if (!isDefeated) {
            isDefeated = true;
            this.defensiveTimer = 0;
            this.entityData.set(DATA_DEFEATED, true);
            this.triggerAnim("attack_controller", "stop");
            this.triggerAnim("death_controller", "patientia_defeat");
            defeatTicks = 0;
            lootDropped = false;
            this.setHealth(1.0f);
            this.setAttackType(ATTACK_NONE);
        }
    }

    private void tickDefeatSequence() {
        defeatTicks++;
        // patientia_defeat animation is 2.5s (50 ticks); drop loot and discard cleanly at 60 ticks (3.0s)
        if (defeatTicks >= 60) {
            if (!lootDropped) {
                lootDropped = true;
                dropLoot();
            }
            this.discard();
        }
    }

    private void dropLoot() {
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
        drops *= playersCount; 
        
        for (int i = 0; i < drops; i++) {
            this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.CRYSTAL_INGOT.get()));
        }
        
        if (net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive()) {
            this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.ORAPHIM_BOW.get()));
        }
    }

    // ── AI States ─────────────────────────────────────────────────────────────
    public int getAttackType() { return this.entityData.get(DATA_ATTACK_TYPE); }
    public void setAttackType(int type) { this.entityData.set(DATA_ATTACK_TYPE, type); }
    public float getMeleeYaw() { return this.entityData.get(DATA_MELEE_YAW); }
    public void setMeleeYaw(float yaw) { this.entityData.set(DATA_MELEE_YAW, yaw); }
    public int getMeleeSeq() { return this.entityData.get(DATA_MELEE_SEQ); }
    public int getMeleeComboIndex() { return this.entityData.get(DATA_MELEE_COMBO_INDEX); }

    public void beginMeleeSwing(int attackType, float lockedYaw, int comboIndex) {
        this.entityData.set(DATA_MELEE_YAW, lockedYaw);
        this.entityData.set(DATA_MELEE_COMBO_INDEX, comboIndex);
        this.entityData.set(DATA_MELEE_SEQ, this.entityData.get(DATA_MELEE_SEQ) + 1);
        this.entityData.set(DATA_ATTACK_TYPE, attackType);
    }

    /** Duration scale for chained half-health melee slashes (each follow-up is 25% faster: 0.8^n). */
    public static float getMeleeTimeScale(int comboIndex) {
        return (float) Math.pow(0.8D, Math.max(0, comboIndex));
    }

    public static int getMeleeAnimTriggerTicks(int comboIndex) {
        return Math.max(4, Math.round(19.0F * getMeleeTimeScale(comboIndex)));
    }

    public static int getMeleeHitTicks(int comboIndex) {
        return Math.max(6, Math.round(26.0F * getMeleeTimeScale(comboIndex)));
    }

    public static int getMeleeChainTicks(int comboIndex) {
        return Math.max(8, Math.round(30.0F * getMeleeTimeScale(comboIndex)));
    }

    public static int getMeleeTotalTicks(int comboIndex) {
        return Math.max(10, Math.round(35.0F * getMeleeTimeScale(comboIndex)));
    }

    public float getHealthFraction() { return this.entityData.get(DATA_HEALTH_SYNC); }
    public boolean isDefeated() { return isDefeated || this.entityData.get(DATA_DEFEATED); }
    public boolean isBuzzsawActive() {
        if (this.isDefeated()) return false;
        int attack = this.getAttackType();
        return attack == ATTACK_DEFENSIVE || attack == ATTACK_GIANT_SLICE;
    }
    public int getGlobalAttackCooldown() { return globalAttackCooldown; }
    public void setGlobalAttackCooldown(int ticks) { this.globalAttackCooldown = Math.max(this.globalAttackCooldown, ticks); }

    private java.util.UUID getMeleeIndicatorId() {
        java.util.UUID id = this.getUUID();
        return new java.util.UUID(id.getMostSignificantBits() ^ 0x5041544D454C4545L, id.getLeastSignificantBits());
    }

    private java.util.UUID getBuzzsawIndicatorId() {
        java.util.UUID id = this.getUUID();
        return new java.util.UUID(id.getMostSignificantBits() ^ 0x50415442555A5A53L, id.getLeastSignificantBits());
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level().isClientSide) {
            net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getMeleeIndicatorId());
            net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getBuzzsawIndicatorId());
        }
        super.remove(reason);
    }

    @Override
    public boolean isNoAi() {
        return this.isDefeated() || super.isNoAi();
    }

    public static boolean isNoxusFaction(net.minecraft.world.entity.Entity entity) {
        if (entity == null) return false;
        return entity.getPersistentData().getBoolean("IsNoxusMob")
                || entity.getType().is(NoxusKnightEntity.NOXUS_MOBS);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (isNoxusFaction(target) || net.ganyusbathwater.oririmod.util.ModTags.Entities.isMachine(target)) {
            return false;
        }
        return super.canAttack(target);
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

    // ── Save Data ─────────────────────────────────────────────────────────────
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsDefeated", isDefeated);
        tag.putInt("DefeatTicks", defeatTicks);
        tag.putBoolean("LootDropped", lootDropped);
        tag.putInt("DefensiveTimer", defensiveTimer);
        tag.putInt("DefensiveCooldown", defensiveCooldown);
        if (arenaCenter != null) {
            tag.putLong("ArenaCenter", arenaCenter.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        isDefeated = tag.getBoolean("IsDefeated");
        this.entityData.set(DATA_DEFEATED, isDefeated);
        defeatTicks = tag.getInt("DefeatTicks");
        lootDropped = tag.getBoolean("LootDropped");
        defensiveTimer = tag.getInt("DefensiveTimer");
        defensiveCooldown = tag.getInt("DefensiveCooldown");
        if (defensiveTimer > 0 && !isDefeated) {
            this.setAttackType(ATTACK_DEFENSIVE);
        }
        if (tag.contains("ArenaCenter")) {
            arenaCenter = net.minecraft.core.BlockPos.of(tag.getLong("ArenaCenter"));
        }
    }

    // ── GeckoLib ──────────────────────────────────────────────────────────────
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Movement controller
        controllers.add(new AnimationController<>(this, "movement_controller", 5, state -> {
            if (isDefeated()) {
                state.getController().stop();
                return PlayState.STOP;
            }
            int attack = getAttackType();
            if (attack == ATTACK_MELEE_RIGHT || attack == ATTACK_MELEE_LEFT || attack == ATTACK_DEFENSIVE) {
                return PlayState.STOP;
            }
            if (state.isMoving()) {
                state.getController().setAnimation(RawAnimation.begin().thenLoop("patientia_moving"));
                return PlayState.CONTINUE;
            }
            state.getController().setAnimation(RawAnimation.begin().thenLoop("patientia_idle"));
            return PlayState.CONTINUE;
        }));

        // Attack controller (body/arms for melee slash; sword bones are driven procedurally in PatientiaModel)
        controllers.add(new AnimationController<>(this, "attack_controller", 0, state -> PlayState.STOP)
                .triggerableAnim("patientia_normal_attack_right", RawAnimation.begin().then("patientia_normal_attack_right", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("patientia_normal_attack_left", RawAnimation.begin().then("patientia_normal_attack_left", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("stop", RawAnimation.begin()));

        // State-driven defensive cocoon controller (smoothly blends in & out, immune to dropped trigger packets)
        controllers.add(new AnimationController<>(this, "defensive_controller", 4, state -> {
            if (!isDefeated() && getAttackType() == ATTACK_DEFENSIVE) {
                return state.setAndContinue(RawAnimation.begin().then("patientia_defensive", Animation.LoopType.HOLD_ON_LAST_FRAME));
            }
            return PlayState.STOP;
        }));

        // Hurt controller
        controllers.add(new AnimationController<>(this, "hurt_controller", 2, state -> PlayState.STOP)
                .triggerableAnim("patientia_hurt", RawAnimation.begin().then("patientia_hurt", Animation.LoopType.PLAY_ONCE)));

        // Death controller (also animates swords cleanly when defeated)
        controllers.add(new AnimationController<>(this, "death_controller", 0, state -> PlayState.STOP)
                .triggerableAnim("patientia_defeat", RawAnimation.begin().then("patientia_defeat", Animation.LoopType.HOLD_ON_LAST_FRAME)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    /**
     * Smoothly moves Patientia toward her target between attacks so she engages deliberately
     * instead of wandering aimlessly.
     */
    private static final class PatientiaChaseGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private final PatientiaEntity boss;
        private int recalcPathTicks = 0;

        PatientiaChaseGoal(PatientiaEntity boss) {
            this.boss = boss;
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (boss.isDefeated() || boss.getAttackType() != ATTACK_NONE) return false;
            LivingEntity target = boss.getTarget();
            return target != null && target.isAlive() && boss.distanceToSqr(target) > 25.0; // > 5 blocks
        }

        @Override
        public boolean canContinueToUse() {
            if (boss.isDefeated() || boss.getAttackType() != ATTACK_NONE) return false;
            LivingEntity target = boss.getTarget();
            return target != null && target.isAlive() && boss.distanceToSqr(target) > 16.0; // stop around 4 blocks
        }

        @Override
        public void start() {
            recalcPathTicks = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null) return;
            boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--recalcPathTicks <= 0) {
                recalcPathTicks = 10;
                boss.getNavigation().moveTo(target, 1.15D);
            }
        }

        @Override
        public void stop() {
            boss.getNavigation().stop();
        }
    }
}
