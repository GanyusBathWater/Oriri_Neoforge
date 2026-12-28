package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.EyeOfTheStormEntity;
import net.ganyusbathwater.oririmod.entity.ai.BlizzaMagicAttackGoal;
import net.ganyusbathwater.oririmod.entity.ai.BlizzaMeleeAttackGoal;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * Blizza — "Choir of Frozen Waves, Blizza the Sage of Water"
 *
 * A humanoid ice-sage boss with 4 attacks, a 2-phase system, a dramatic
 * delayed death sequence, and a custom HUD boss bar.
 */
public class BlizzaEntity extends Monster implements GeoEntity, IOririBoss {

    // ── Attack type constants ──────────────────────────────────────────────
    public static final int ATTACK_NONE = 0;
    public static final int ATTACK_MELEE = 1;
    public static final int ATTACK_ICICLE = 2;
    public static final int ATTACK_STORM = 3;
    public static final int ATTACK_WAVE_CONE = 4;
    public static final int ATTACK_ILLAGER = ATTACK_WAVE_CONE; // Legacy alias
    public static final int ATTACK_WAVE_RING = 5;
    public static final int ATTACK_FROST_NOVA = 6;
    public static final int ATTACK_LAST_BREATH = 7;

    public static final float FROST_NOVA_RADIUS = 5.5F;
    public static final int FROST_NOVA_CHARGE_TICKS = 16; // 0.8s ground telegraph
    public static final int LAST_BREATH_DURATION_TICKS = 400; // 20 seconds undying finale

    // ── Synced data ────────────────────────────────────────────────────────
    private static final EntityDataAccessor<Integer> DATA_ATTACK_TYPE = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.INT);
    /** Health fraction synced to client for the custom HUD boss bar. */
    public static final EntityDataAccessor<Float> DATA_HEALTH_SYNC = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.FLOAT);
    /** True while an Eye of the Storm is active near Blizza. */
    public static final EntityDataAccessor<Boolean> DATA_CASTING = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> DATA_DEFEATED = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> DATA_PHASE2 = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> DATA_ICE_ARMOR = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> DATA_NOVA_CHARGING = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> DATA_LAST_BREATH = SynchedEntityData.defineId(BlizzaEntity.class,
            EntityDataSerializers.BOOLEAN);

    // ── GeckoLib ──────────────────────────────────────────────────────────
    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    // ── State ─────────────────────────────────────────────────────────────
    private boolean isPhase2 = false;
    private boolean phase2Spawned = false;
    private final java.util.List<java.util.UUID> summonedMobUuids = new java.util.ArrayList<>();
    private boolean isDefeated = false;
    private boolean lastBreathUsed = false;
    private int lastBreathTicks = 0;
    private int lastBreathStep = 0;
    private int defeatHoldTicks = 0;
    private boolean lootDropped = false;

    private int lastAttack = ATTACK_NONE;
    private int globalAttackCooldown = 30; // 1.5s spawn grace before first attack

    // Idle animation inter-play cooldown
    private int idleCooldown = 0;
    private static final int IDLE_PAUSE = 30; // 1.5 s pause between idle loops

    // Renderer particle tracking to prevent framerate-dependent spam
    public int lastParticleRenderTick = -1;

    // Defensive Frost Nova + Ice Armor state
    private int consecutiveMeleeHits = 0;
    private int hitDecayTimer = 0;
    private int novaChargeTimer = 0;
    private int novaCooldown = 80; // 4s initial grace
    private int iceArmorTimer = 0;
    private boolean clientNovaIndicatorActive = false;

    // Client-side smooth emergence animation for the defensive ice crystal cocoon
    private float iceConstructProgress = 0.0f;
    private float prevIceConstructProgress = 0.0f;

    // Reference to the magic goal so we can call tickCooldown() each tick
    private BlizzaMagicAttackGoal magicGoal;

    // ── Constructor ───────────────────────────────────────────────────────
    public BlizzaEntity(EntityType<? extends BlizzaEntity> type, Level level) {
        super(type, level);
        this.xpReward = 100;
        this.getPersistentData().putBoolean("IsNoxusMob", true);
        net.ganyusbathwater.oririmod.entity.ai.NoxusPathNavigation.applyPathfindingMalus(this);
    }

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new net.ganyusbathwater.oririmod.entity.ai.NoxusPathNavigation(this, level);
    }

    // ── Attributes ────────────────────────────────────────────────────────
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 500.0D)
                .add(Attributes.ARMOR, 15.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.ATTACK_DAMAGE, 7.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK_TYPE, ATTACK_NONE);
        builder.define(DATA_HEALTH_SYNC, 1.0f);
        builder.define(DATA_CASTING, false);
        builder.define(DATA_DEFEATED, false);
        builder.define(DATA_PHASE2, false);
        builder.define(DATA_ICE_ARMOR, false);
        builder.define(DATA_NOVA_CHARGING, false);
        builder.define(DATA_LAST_BREATH, false);
    }

    // ── AI ────────────────────────────────────────────────────────────────
    @Override
    protected void registerGoals() {
        magicGoal = new BlizzaMagicAttackGoal(this);

        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new BlizzaMeleeAttackGoal(this));
        this.goalSelector.addGoal(3, magicGoal);
        this.goalSelector.addGoal(4, new MoveTowardsTargetGoal(this, 0.9D, 32f));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        // Bosses always focus on players; summons are hit by cleaves/AoEs without
        // hijacking boss targeting
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void setTarget(@org.jetbrains.annotations.Nullable LivingEntity target) {
        if (target != null && !(target instanceof Player)) {
            return;
        }
        super.setTarget(target);
    }

    // ── Tick ──────────────────────────────────────────────────────────────
    @Override
    public void tick() {
        super.tick();

        if (this.isDefeated()) {
            this.setYRot(this.yRotO);
            this.setXRot(this.xRotO);
            this.yBodyRot = this.yBodyRotO;
            this.yHeadRot = this.yHeadRotO;
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        }

        if (this.level().isClientSide) {
            boolean novaCharging = this.isNovaCharging() && !this.isDefeated();
            if (novaCharging && !clientNovaIndicatorActive) {
                clientNovaIndicatorActive = true;
                net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addCircleIndicator(
                        getNovaIndicatorId(),
                        this.blockPosition(),
                        FROST_NOVA_RADIUS,
                        FROST_NOVA_CHARGE_TICKS,
                        0x884FC3F7);
            } else if (!novaCharging && clientNovaIndicatorActive) {
                clientNovaIndicatorActive = false;
                net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState
                        .removeIndicator(getNovaIndicatorId());
            }

            // Smooth emergence / collapse of the defensive faceted ice crystal cocoon
            prevIceConstructProgress = iceConstructProgress;
            if (isIceConstructActive()) {
                iceConstructProgress = Math.min(1.0f, iceConstructProgress + 0.16f);
            } else {
                iceConstructProgress = Math.max(0.0f, iceConstructProgress - 0.25f);
            }
        }

        if (!this.level().isClientSide) {
            // Permanent fire/frost/cold immunity
            if (this.tickCount % 20 == 0 && !isDefeated) {
                this.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, false, false));
                this.setTicksFrozen(0);
            }

            if (globalAttackCooldown > 0)
                globalAttackCooldown--;
            if (novaCooldown > 0)
                novaCooldown--;
            if (hitDecayTimer > 0) {
                hitDecayTimer--;
                if (hitDecayTimer == 0)
                    consecutiveMeleeHits = 0;
            }
            if (iceArmorTimer > 0) {
                iceArmorTimer--;
                if (iceArmorTimer == 0) {
                    this.entityData.set(DATA_ICE_ARMOR, false);
                    if (this.level() instanceof ServerLevel sl && !isLastBreathActive()) {
                        spawnIceConstructShatter(sl);
                    }
                }
            }

            // Sync health fraction every tick for HUD
            float maxHp = (float) this.getAttributeValue(Attributes.MAX_HEALTH);
            this.entityData.set(DATA_HEALTH_SYNC, this.getHealth() / maxHp);

            // Phase 2 trigger
            if (!isDefeated && !isPhase2 && this.getHealth() <= maxHp * 0.5f) {
                triggerPhase2();
            }

            // Check if an Eye of the Storm is near Blizza
            boolean stormNearby = isEyeOfStormActive();
            this.entityData.set(DATA_CASTING, stormNearby);

            // Force stationary behavior during Eye of the Storm, Frost Nova charge, or Last
            // Breath
            if (stormNearby || novaChargeTimer > 0 || lastBreathTicks > 0) {
                this.getNavigation().stop();
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            }

            // Last Breath 20-second undying vortex finale
            if (lastBreathTicks > 0 && !isDefeated) {
                tickLastBreath();
            } else {
                // Frost Nova charge countdown & eruption
                if (novaChargeTimer > 0 && !isDefeated) {
                    novaChargeTimer--;
                    if (novaChargeTimer == 0) {
                        executeFrostNova();
                    }
                }

                // Tick magic goal cooldown
                if (magicGoal != null)
                    magicGoal.tickCooldown();
            }

            // Defeat sequence
            if (isDefeated) {
                tickDefeatSequence();
            }
        }

        // Idle cooldown tick (both sides – purely cosmetic)
        if (idleCooldown > 0)
            idleCooldown--;
    }

    /**
     * Checks if an active EyeOfTheStormEntity exists within 16 blocks of Blizza.
     */
    public boolean isEyeOfStormActive() {
        AABB box = this.getBoundingBox().inflate(16.0);
        return !this.level().getEntitiesOfClass(EyeOfTheStormEntity.class, box, e -> e.isAlive()).isEmpty();
    }

    /** For the goalSelector – don't run AI goals while in defeat sequence. */
    @Override
    public boolean isNoAi() {
        return this.isDefeated() || super.isNoAi();
    }

    // ── Defensive Frost Nova + Ice Armor ──────────────────────────────────

    private void startFrostNova() {
        novaChargeTimer = FROST_NOVA_CHARGE_TICKS;
        boolean godsTrial = this.level() instanceof ServerLevel sl
                && net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
        novaCooldown = godsTrial ? 220 : 280;
        this.entityData.set(DATA_NOVA_CHARGING, true);
        this.setAttackType(ATTACK_FROST_NOVA);
        this.getNavigation().stop();
        this.triggerAnim("attack_controller", "blizza_magic_2");
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.8f, 0.7f);
        if (this.level() instanceof ServerLevel sl) {
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    sl, this.position().add(0, 0.10, 0), new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    FROST_NOVA_RADIUS, FROST_NOVA_CHARGE_TICKS + 4, 8);
        }
    }

    private void executeFrostNova() {
        this.entityData.set(DATA_NOVA_CHARGING, false);
        if (this.getAttackType() == ATTACK_FROST_NOVA) {
            this.setAttackType(ATTACK_NONE);
        }
        this.setGlobalAttackCooldown(20);

        // Activate 3.0s Ice Armor (50% damage reduction)
        this.iceArmorTimer = 60;
        this.entityData.set(DATA_ICE_ARMOR, true);

        if (!(this.level() instanceof ServerLevel sl))
            return;

        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0f, 0.65f);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 1.4f, 0.85f);

        sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1.1, this.getZ(), 45, 2.4, 0.6, 2.4, 0.14);
        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.6, this.getZ(), 20, 1.8, 0.2, 1.8, 0.08);

        // Damage, knockback, and chill all nearby non-Noxus targets inside the
        // 5.5-block nova ring
        double radSq = FROST_NOVA_RADIUS * FROST_NOVA_RADIUS;
        AABB box = this.getBoundingBox().inflate(FROST_NOVA_RADIUS + 0.5, 2.5, FROST_NOVA_RADIUS + 0.5);
        for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != this && !PatientiaEntity.isNoxusFaction(e))) {
            double dx = hit.getX() - this.getX();
            double dz = hit.getZ() - this.getZ();
            if (dx * dx + dz * dz > radSq)
                continue;

            hit.hurt(this.damageSources().freeze(), 7.5f);
            hit.knockback(1.1D, -dx, -dz);
            applyColdAura(hit, 2);
        }

        // Follow through with a 360-degree Frozen Wave ring!
        net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnCircularFrost(
                sl, this.position(), 12, 0.0f, 0xFF_4FC3F7, 7.0f, 0.28f,
                this.getId(), true, 0, 1);

        // Expanding WATER shockwave ring + crisp close-range impact flash
        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                sl, this.position().add(0, 0.12, 0), new Vec3(0, 1, 0),
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                6.0f, 14, 4);
        net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossImpactEffect(
                sl, this.position(), 18.0f, 110, 1.6f, 260);
    }

    // ── Phase 2 ───────────────────────────────────────────────────────────
    private void triggerPhase2() {
        isPhase2 = true;
        this.entityData.set(DATA_PHASE2, true);
        this.iceArmorTimer = 60; // 3s Ice Armor on transition
        this.entityData.set(DATA_ICE_ARMOR, true);

        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.1f, 1.55f);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0f, 0.55f);
            sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1.2, this.getZ(), 55, 2.6, 1.0, 2.6,
                    0.16);
            sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.8, this.getZ(), 24, 2.0, 0.4, 2.0, 0.10);

            // Signature Phase 2 WATER shockwave + impact frame + camera shake
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    sl, this.position().add(0, 0.12, 0), new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                    7.2f, 18, 4);
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    sl, this.position().add(0, 0.10, 0), new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    3.6f, 60, 14);
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossImpactEffect(
                    sl, this.position(), 36.0f, 150, 2.0f, 340);

            // Radial frost shockwave pushback on Phase 2 transition
            AABB pushBox = this.getBoundingBox().inflate(6.5, 2.5, 6.5);
            for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, pushBox,
                    e -> e.isAlive() && e != this && !PatientiaEntity.isNoxusFaction(e))) {
                double dx = hit.getX() - this.getX();
                double dz = hit.getZ() - this.getZ();
                hit.knockback(0.95D, -dx, -dz);
                applyColdAura(hit, 2);
            }

            if (!phase2Spawned) {
                phase2Spawned = true;
                spawnStrays();
            }
        }
    }

    private void spawnStrays() {
        if (!(level() instanceof ServerLevel serverLevel))
            return;
        int[][] offsets = { { 3, 0, 0 }, { -3, 0, 0 }, { 0, 0, 3 } };
        for (int[] off : offsets) {
            Stray stray = EntityType.STRAY.create(serverLevel);
            if (stray == null)
                continue;
            stray.setPos(this.getX() + off[0], this.getY() + off[1], this.getZ() + off[2]);
            stray.finalizeSpawn(serverLevel, serverLevel.getCurrentDifficultyAt(this.blockPosition()),
                    net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED, null);
            stray.getPersistentData().putBoolean("IsNoxusMob", true);
            stray.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0));
            serverLevel.addFreshEntity(stray);
            IOririBoss.trackSummonedMob(this, stray, summonedMobUuids);
            NetworkHandler.sendElementalCircle(
                    serverLevel, new Vec3(stray.getX(), stray.getY() + 0.08, stray.getZ()), new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    1.45f, 38, 10);
        }
    }

    // ── Last Breath (20s undying slow-vortex finale) ──────────────────────

    private void startLastBreath() {
        lastBreathUsed = true;
        lastBreathTicks = LAST_BREATH_DURATION_TICKS;
        lastBreathStep = 0;
        novaChargeTimer = 0;
        iceArmorTimer = 0;

        this.setHealth(1.0f);
        this.entityData.set(DATA_LAST_BREATH, true);
        this.entityData.set(DATA_NOVA_CHARGING, false);
        this.entityData.set(DATA_ICE_ARMOR, false);
        this.setAttackType(ATTACK_LAST_BREATH);
        this.getNavigation().stop();
        this.triggerAnim("attack_controller", "blizza_magic_2");

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.3f, 1.65f);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.6f, 1.2f);
            sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1.2, this.getZ(), 60, 2.5, 1.0, 2.5,
                    0.16);

            // Gentle radial push so players have space to read the opening vortex spiral
            AABB pushBox = this.getBoundingBox().inflate(5.0, 2.5, 5.0);
            for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, pushBox,
                    e -> e.isAlive() && e != this && !PatientiaEntity.isNoxusFaction(e))) {
                double dx = hit.getX() - this.getX();
                double dz = hit.getZ() - this.getZ();
                hit.knockback(1.0D, -dx, -dz);
            }

            // Grand WATER ground seal for the full 20-second finale + signature Last Breath impact frame!
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    sl, this.position().add(0, 0.12, 0), new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    3.8f, LAST_BREATH_DURATION_TICKS, 18);
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    sl, this.position().add(0, 0.14, 0), new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                    7.5f, 18, 4);
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossImpactEffect(
                    sl, this.position(), 40.0f, 180, 2.4f, 420);
        }
    }

    private void tickLastBreath() {
        if (!(this.level() instanceof ServerLevel sl))
            return;

        this.setHealth(1.0f);
        if (this.getAttackType() != ATTACK_LAST_BREATH) {
            this.setAttackType(ATTACK_LAST_BREATH);
        }

        int elapsed = LAST_BREATH_DURATION_TICKS - lastBreathTicks;

        // Re-trigger channeling gesture every 2s so he stays in dramatic casting pose
        if (elapsed > 0 && elapsed % 40 == 0) {
            this.triggerAnim("attack_controller", "blizza_magic_2");
        }

        // Brief 0.75s wind-up, then spawn 2 opposite spiral points every single tick
        // (small angle step)
        // so both arms remain continuous, unbroken lines even several seconds after
        // expanding outward!
        boolean godsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(sl).isActive();
        if (elapsed >= 15) {
            float angleStepDeg = godsTrial ? 3.8f : 3.2f;
            int color = ((lastBreathStep / 6) % 2 == 0) ? 0xFF_4FC3F7 : 0xFF_B3E5FC;
            net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnVortexPulse(
                    sl, this.position(), lastBreathStep, 2, angleStepDeg, color,
                    5.5f, 0.13f, this.getId(), true, 1);
            lastBreathStep++;

            if (lastBreathStep % 18 == 0) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.9f, 1.15f);
            }
        }

        lastBreathTicks--;
        if (lastBreathTicks <= 0) {
            this.entityData.set(DATA_LAST_BREATH, false);
            spawnIceConstructShatter(sl);
            startDefeated();
        }
    }

    /**
     * True while Blizza should be visually encased in his defensive ice crystal
     * cocoon.
     */
    public boolean isIceConstructActive() {
        return !this.isDefeated() && (this.isLastBreathActive() || this.hasIceArmor());
    }

    /**
     * Interpolated emergence factor [0..1] for rendering the ice crystal cocoon
     * smoothly.
     */
    public float getIceConstructProgress(float partialTick) {
        return net.minecraft.util.Mth.lerp(partialTick, prevIceConstructProgress, iceConstructProgress);
    }

    private void spawnIceConstructShatter(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY() + 1.2, this.getZ(),
                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5f, 0.75f);
        var iceShard = new net.minecraft.core.particles.BlockParticleOption(
                ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.BLUE_ICE.defaultBlockState());
        sl.sendParticles(iceShard, this.getX(), this.getY() + 1.4, this.getZ(), 42, 0.9, 1.1, 0.9, 0.22);
        sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1.3, this.getZ(), 24, 0.85, 0.95, 0.85,
                0.12);

        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                sl, this.position().add(0, 0.15, 0), new Vec3(0, 1, 0),
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                4.8f, 12, 4);
        net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossImpactEffect(
                sl, this.position(), 26.0f, 110, 1.5f, 240);
    }

    // ── Defeat sequence ───────────────────────────────────────────────────

    /**
     * Trigger the defeat — locks health at 1, blocks AI, plays blizza_defeat via
     * synced DATA_DEFEATED.
     */
    private void startDefeated() {
        isDefeated = true;
        lastBreathTicks = 0;
        novaChargeTimer = 0;
        iceArmorTimer = 0;
        this.entityData.set(DATA_DEFEATED, true);
        this.entityData.set(DATA_LAST_BREATH, false);
        this.entityData.set(DATA_NOVA_CHARGING, false);
        this.entityData.set(DATA_ICE_ARMOR, false);
        defeatHoldTicks = 0;
        lootDropped = false;
        this.setHealth(1.0f);
        this.setAttackType(ATTACK_NONE);
        this.getNavigation().stop();
        this.triggerAnim("attack_controller", "stop");
        this.triggerAnim("hurt_controller", "stop");
        if (this.level() instanceof ServerLevel sl) {
            IOririBoss.despawnSummonedMobs(sl, this, summonedMobUuids);
        }
    }

    private void tickDefeatSequence() {
        if (!(level() instanceof ServerLevel serverLevel))
            return;

        defeatHoldTicks++;

        // blizza_defeat animation runs 15 ticks (0.75s: kneel -> look up -> head bows
        // to ground),
        // hold briefly on bowed pose until tick 40 (2.0s), then vanish in a frost burst
        // and spawn loot.
        if (defeatHoldTicks >= 40) {
            if (!lootDropped) {
                lootDropped = true;
                serverLevel.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1.0, this.getZ(), 45, 0.8,
                        0.8, 0.8, 0.12);
                serverLevel.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.8, this.getZ(), 18, 0.6,
                        0.5, 0.6, 0.05);
                serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5f, 0.7f);
                dropBlizzaLoot(serverLevel);
            }
            IOririBoss.despawnSummonedMobs(serverLevel, this, summonedMobUuids);
            this.discard();
        }
    }

    private void dropBlizzaLoot(ServerLevel serverLevel) {
        long playersCount = serverLevel.players().stream()
                .filter(p -> !p.isSpectator()
                        && !net.ganyusbathwater.oririmod.dungeon.DungeonManager.isHiddenDungeonObserver(serverLevel, p)
                        && p.distanceTo(this) <= 64.0)
                .count();
        if (playersCount < 1)
            playersCount = 1;

        // Guaranteed 100% Power Soul drop
        this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.POWER_SOUL.get()));

        // Drop 10-32 Blue Ice Ingots per nearby player (matching Deviartras & Patientia
        // boss drops)
        int drops = (10 + this.random.nextInt(23)) * (int) playersCount;
        for (int i = 0; i < drops; i++) {
            this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.BLUE_ICE_INGOT.get()));
        }

        if (net.ganyusbathwater.oririmod.world.GodsTrialData.get(serverLevel).isActive()) {
            this.spawnAtLocation(new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.STAFF_OF_ETERNAL_ICE.get()));
        }
    }

    // ── Damage / death overrides ──────────────────────────────────────────
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (isDefeated) {
                this.discard();
                return true;
            }
        } else if (isDefeated || isLastBreathActive()) {
            // Undying during 20s Last Breath finale (play crisp frost clink feedback)
            if (isLastBreathActive() && !this.level().isClientSide) {
                this.playSound(SoundEvents.GLASS_HIT, 0.8f, 1.5f);
            }
            return false;
        }

        // Ignore own spell damage
        if (source.getEntity() == this || source.getDirectEntity() == this)
            return false;

        // Ice Armor halves incoming non-bypass damage
        float effectiveAmount = amount;
        if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && iceArmorTimer > 0) {
            effectiveAmount *= 0.5f;
            if (!this.level().isClientSide) {
                this.playSound(SoundEvents.GLASS_HIT, 1.0f, 1.3f);
            }
        }

        boolean result = super.hurt(source, effectiveAmount);
        if (result && !this.level().isClientSide && !isDefeated) {
            // Track consecutive close-range melee hits for Defensive Frost Nova
            boolean isDirectMelee = source.getEntity() != null
                    && source.getDirectEntity() == source.getEntity()
                    && !source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                    && !source.is(net.minecraft.world.damagesource.DamageTypes.THORNS);
            if (isDirectMelee) {
                if (consecutiveMeleeHits == 0) {
                    hitDecayTimer = 70; // 3.5s window
                }
                consecutiveMeleeHits++;
                if (consecutiveMeleeHits >= 4 && novaCooldown <= 0 && novaChargeTimer <= 0) {
                    consecutiveMeleeHits = 0;
                    hitDecayTimer = 0;
                    startFrostNova();
                }
            }

            triggerAnim("hurt_controller", "blizza_hurt");
        }
        return result;
    }

    @Override
    public void die(DamageSource source) {
        if (isDefeated)
            return;
        // Intercept lethal damage once to trigger his 20-second Last Breath vortex
        // finale!
        if (!lastBreathUsed && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            startLastBreath();
            return;
        }
        startDefeated();
    }

    /** Public accessor used by AI goals and client renderer. */
    public boolean isDefeated() {
        return isDefeated || this.entityData.get(DATA_DEFEATED);
    }

    /** Applies ColdAura stacks cleanly (capped at amplifier 12). */
    public static void applyColdAura(LivingEntity target, int stacksToAdd) {
        if (target == null || stacksToAdd <= 0 || PatientiaEntity.isNoxusFaction(target))
            return;
        MobEffectInstance existing = target.getEffect(ModEffects.COLD_AURA_EFFECT);
        int nextAmp = (existing == null)
                ? Math.min(12, stacksToAdd - 1)
                : Math.min(12, existing.getAmplifier() + stacksToAdd);
        target.removeEffect(ModEffects.COLD_AURA_EFFECT);
        target.addEffect(new MobEffectInstance(ModEffects.COLD_AURA_EFFECT, 200, nextAmp, false, true, true));
    }

    // ── Phase-2 damage multiplier + Frost Shatter payoff ──────────────────
    /**
     * Called by the melee goal to apply Staff Slam damage + Frost Shatter on
     * heavily chilled targets.
     */
    public void doMeleeHit(LivingEntity target) {
        float base = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float damage = isPhase2 ? base * 1.5f : base;

        net.minecraft.world.phys.AABB sweepBox = target.getBoundingBox().inflate(2.0, 0.5, 2.0)
                .minmax(this.getBoundingBox().inflate(3.2, 0.75, 3.2));
        java.util.List<LivingEntity> hitTargets = this.level().getEntitiesOfClass(LivingEntity.class, sweepBox,
                e -> e.isAlive() && e != this && !PatientiaEntity.isNoxusFaction(e));
        boolean primaryHit = false;

        for (LivingEntity hit : hitTargets) {
            if (hit == target)
                primaryHit = true;
            applyMeleeHitAndShatter(hit, damage);
        }

        if (!primaryHit && target.isAlive() && !PatientiaEntity.isNoxusFaction(target)) {
            applyMeleeHitAndShatter(target, damage);
        }
    }

    public void applyMeleeHitAndShatter(LivingEntity hit, float damage) {
        hit.hurt(this.damageSources().mobAttack(this), damage);

        MobEffectInstance existing = hit.getEffect(ModEffects.COLD_AURA_EFFECT);
        if (existing != null && existing.getAmplifier() >= 5) {
            // FROST SHATTER: consume 6+ ColdAura stacks for crisp bonus freeze burst!
            hit.removeEffect(ModEffects.COLD_AURA_EFFECT);
            hit.hurt(this.damageSources().freeze(), 6.0f);
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, hit.getX(), hit.getY(), hit.getZ(),
                        SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.8f, 0.9f);
                sl.playSound(null, hit.getX(), hit.getY(), hit.getZ(),
                        SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 1.2f, 0.8f);
                sl.sendParticles(ParticleTypes.SNOWFLAKE, hit.getX(), hit.getY() + 1.0, hit.getZ(), 22, 0.6, 0.7, 0.6,
                        0.14);
                sl.sendParticles(ParticleTypes.ITEM_SNOWBALL, hit.getX(), hit.getY() + 1.0, hit.getZ(), 14, 0.5, 0.5,
                        0.5, 0.10);
            }
        } else {
            applyColdAura(hit, 2);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, hit.getX(), hit.getY() + 1.0, hit.getZ(), 1, 0, 0, 0, 0);
            }
        }
    }

    // ── Multiplayer Boss Scaling ──────────────────────────────────────────
    @Override
    public void healFromSoulTithe() {
        if (this.isAlive() && !isDefeated) {
            this.heal(this.getMaxHealth() * 0.1f);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, this.getX(),
                        this.getY() + this.getBbHeight() / 2.0, this.getZ(), 30, 0.5, 0.5, 0.5, 0.05);
            }
        }
    }

    // ── Spawn title ───────────────────────────────────────────────────────
    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            long playersCount = 0;
            for (ServerPlayer player : serverLevel.players()) {
                if (this.distanceTo(player) <= 64.0) {
                    NetworkHandler.sendBlizzaTitleToPlayer(player);
                    playersCount++;
                }
            }
            if (playersCount > 1) {
                double baseHp = this
                        .getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                double scalar = 1.0 + (0.1 * (playersCount - 1));
                this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                        .setBaseValue(baseHp * scalar);
                this.setHealth((float) (baseHp * scalar));
            }
        }
    }

    // ── Idle cooldown helpers (issue #1) ──────────────────────────────────
    public boolean isIdlePaused() {
        return idleCooldown > 0;
    }

    public void resetIdleCooldown() {
        idleCooldown = IDLE_PAUSE;
    }

    // ── Getters / setters used by AI goals & client ────────────────────────
    public int getAttackType() {
        return this.entityData.get(DATA_ATTACK_TYPE);
    }

    public void setAttackType(int type) {
        this.entityData.set(DATA_ATTACK_TYPE, type);
    }

    public int getLastAttack() {
        return lastAttack;
    }

    public void setLastAttack(int a) {
        lastAttack = a;
    }

    public int getGlobalAttackCooldown() {
        return globalAttackCooldown;
    }

    public void setGlobalAttackCooldown(int ticks) {
        this.globalAttackCooldown = Math.max(this.globalAttackCooldown, ticks);
    }

    public boolean isPhase2() {
        return isPhase2 || this.entityData.get(DATA_PHASE2);
    }

    public boolean isCasting() {
        return this.entityData.get(DATA_CASTING);
    }

    public boolean hasIceArmor() {
        return iceArmorTimer > 0 || this.entityData.get(DATA_ICE_ARMOR);
    }

    public boolean isNovaCharging() {
        return novaChargeTimer > 0 || this.entityData.get(DATA_NOVA_CHARGING);
    }

    public boolean isLastBreathActive() {
        return lastBreathTicks > 0 || this.entityData.get(DATA_LAST_BREATH);
    }

    private java.util.UUID getNovaIndicatorId() {
        java.util.UUID id = this.getUUID();
        return new java.util.UUID(id.getMostSignificantBits() ^ 0x424C495A4E4F5641L, id.getLeastSignificantBits());
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level().isClientSide) {
            net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.removeIndicator(getNovaIndicatorId());
        }
        super.remove(reason);
    }

    /** Returns synced health fraction [0,1] – safe to call on client. */
    public float getHealthFraction() {
        return this.entityData.get(DATA_HEALTH_SYNC);
    }

    // ── Persistence ───────────────────────────────────────────────────────
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsPhase2", isPhase2);
        tag.putBoolean("Phase2Spawned", phase2Spawned);
        tag.putBoolean("IsDefeated", isDefeated);
        tag.putBoolean("LastBreathUsed", lastBreathUsed);
        tag.putInt("LastBreathTicks", lastBreathTicks);
        tag.putInt("DefeatHoldTicks", defeatHoldTicks);
        tag.putBoolean("LootDropped", lootDropped);
        tag.putInt("LastAttack", lastAttack);
        tag.putInt("NovaCooldown", novaCooldown);
        tag.putInt("IceArmorTimer", iceArmorTimer);
        IOririBoss.saveSummonedMobs(tag, summonedMobUuids);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        isPhase2 = tag.getBoolean("IsPhase2");
        phase2Spawned = tag.getBoolean("Phase2Spawned");
        isDefeated = tag.getBoolean("IsDefeated");
        lastBreathUsed = tag.getBoolean("LastBreathUsed");
        lastBreathTicks = tag.getInt("LastBreathTicks");
        defeatHoldTicks = tag.getInt("DefeatHoldTicks");
        lootDropped = tag.getBoolean("LootDropped");
        lastAttack = tag.getInt("LastAttack");
        novaCooldown = tag.getInt("NovaCooldown");
        iceArmorTimer = tag.getInt("IceArmorTimer");
        this.entityData.set(DATA_PHASE2, isPhase2);
        this.entityData.set(DATA_DEFEATED, isDefeated);
        this.entityData.set(DATA_ICE_ARMOR, iceArmorTimer > 0);
        this.entityData.set(DATA_LAST_BREATH, lastBreathTicks > 0);
        IOririBoss.loadSummonedMobs(tag, summonedMobUuids);
        if (lastBreathTicks > 0 && !isDefeated) {
            this.setAttackType(ATTACK_LAST_BREATH);
        }
    }

    // ── GeckoLib ──────────────────────────────────────────────────────────
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {

        // Idle arms with a pause between loops
        controllers.add(new AnimationController<>(this, "idle_arms_controller", 5, state -> {
            if (getAttackType() != ATTACK_NONE || isDefeated())
                return PlayState.STOP;
            if (isIdlePaused())
                return PlayState.STOP;
            if (!state.getController().isPlayingTriggeredAnimation()) {
                resetIdleCooldown();
            }
            state.getController().setAnimation(RawAnimation.begin().thenPlayAndHold("blizza_idle_arms"));
            return PlayState.CONTINUE;
        }));

        // Walk — plays while moving, stops when attacking or defeated
        controllers.add(new AnimationController<>(this, "walk_controller", 5, state -> {
            if (getAttackType() != ATTACK_NONE || isDefeated())
                return PlayState.STOP;
            if (state.isMoving()) {
                state.getController().setAnimation(RawAnimation.begin().thenLoop("blizza_walk"));
                return PlayState.CONTINUE;
            }
            return PlayState.STOP;
        }));

        // Attack — four triggerable animations with snappy storm casting speed
        controllers.add(new AnimationController<>(this, "attack_controller", 0, state -> {
            if (isDefeated()) {
                state.getController().stop();
                return PlayState.STOP;
            }
            if (this.isCasting() && state.getController().getCurrentAnimation() != null) {
                String animName = state.getController().getCurrentAnimation().animation().name();
                if (animName.equals("blizza_magic_3")) {
                    state.getController().setAnimationSpeed(2.0);
                } else {
                    state.getController().setAnimationSpeed(1.0);
                }
            } else {
                state.getController().setAnimationSpeed(1.0);
            }
            return PlayState.STOP;
        })
                .triggerableAnim("blizza_normal_attack",
                        RawAnimation.begin().then("blizza_normal_attack", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("blizza_magic_1",
                        RawAnimation.begin().then("blizza_magic_1", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("blizza_magic_2",
                        RawAnimation.begin().then("blizza_magic_2", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("blizza_magic_3",
                        RawAnimation.begin().then("blizza_magic_3", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("stop", RawAnimation.begin()));

        // Hurt — triggerable flash (stops immediately on defeat so it never fights
        // blizza_defeat)
        controllers.add(new AnimationController<>(this, "hurt_controller", 2, state -> {
            if (isDefeated()) {
                state.getController().stop();
                return PlayState.STOP;
            }
            return PlayState.STOP;
        })
                .triggerableAnim("blizza_hurt",
                        RawAnimation.begin().then("blizza_hurt", Animation.LoopType.PLAY_ONCE))
                .triggerableAnim("stop", RawAnimation.begin()));

        // Death — state-driven on synced DATA_DEFEATED so blizza_defeat always plays
        // cleanly
        controllers.add(new AnimationController<>(this, "death_controller", 0, state -> {
            if (isDefeated()) {
                return state.setAndContinue(
                        RawAnimation.begin().then("blizza_defeat", Animation.LoopType.HOLD_ON_LAST_FRAME));
            }
            return PlayState.STOP;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (PatientiaEntity.isNoxusFaction(target)) {
            return false;
        }
        return super.canAttack(target);
    }
}
