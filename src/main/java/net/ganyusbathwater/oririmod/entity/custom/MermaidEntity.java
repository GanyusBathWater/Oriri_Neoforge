package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.combat.Element;
import net.ganyusbathwater.oririmod.combat.IElementalEntity;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.PathType;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * MermaidEntity — a hostile aquatic monster that switches between two body
 * forms
 * (water: tail fin model / land: legs model) and has a chance to charm nearby
 * players.
 *
 * Features:
 * - Dual GeckoLib model switching via DATA_IN_WATER synced boolean
 * - Per-entity randomized hair/fin color (DATA_HAIR_COLOR packed RGB, persisted
 * in NBT)
 * - Charmed effect: 2.5% chance every 20 ticks when targeting a Player (both
 * land and water)
 * - Slowness I applied on land (re-applied every 20t while not in water)
 * - WATER element (IElementalEntity)
 * - Arms controller stops cleanly when attack animation is playing
 * - Land anchor bones (left_arm_fin, right_arm_fin, left_leg_fin,
 * right_leg_fin)
 * used by the renderer to spawn dripping water particles
 */
public class MermaidEntity extends net.minecraft.world.entity.PathfinderMob implements GeoEntity, IElementalEntity {

    // ── Attack type constants ──────────────────────────────────────────────
    public static final int ATTACK_NONE = 0;
    public static final int ATTACK_MELEE = 1;

    // ── Saturated oceanic color palette for randomized hair/fins ─────────
    private static final int[] OCEANIC_PALETTE = {
            0x00CED1, // dark turquoise
            0x20B2AA, // light sea green
            0x48D1CC, // medium turquoise
            0x40E0D0, // turquoise
            0x00FA9A, // medium spring green
            0xFF6B6B, // coral red
            0xFF7F50, // coral
            0xF4A460, // sandy coral
            0x7B68EE, // medium slate blue
            0x9370DB, // medium purple
            0x8A2BE2, // blue violet
    };

    // ── Synced data ────────────────────────────────────────────────────────
    /** True while the mermaid is in water — drives renderer model switch. */
    public static final EntityDataAccessor<Boolean> DATA_IN_WATER = SynchedEntityData.defineId(MermaidEntity.class,
            EntityDataSerializers.BOOLEAN);

    /** Packed RGB color applied to hair template texture by the renderer. */
    public static final EntityDataAccessor<Integer> DATA_HAIR_COLOR = SynchedEntityData.defineId(MermaidEntity.class,
            EntityDataSerializers.INT);

    /** Packed RGB color applied to fin template texture by the renderer. */
    public static final EntityDataAccessor<Integer> DATA_FIN_COLOR = SynchedEntityData.defineId(MermaidEntity.class,
            EntityDataSerializers.INT);

    /**
     * Current attack type (0 = none, 1 = melee) synced to client for animation
     * controller.
     */
    public static final EntityDataAccessor<Integer> DATA_ATTACK_TYPE = SynchedEntityData.defineId(MermaidEntity.class,
            EntityDataSerializers.INT);

    /** True when the mermaid has a target (hunting). Synced for animation speed. */
    public static final EntityDataAccessor<Boolean> DATA_IS_HUNTING = SynchedEntityData.defineId(MermaidEntity.class,
            EntityDataSerializers.BOOLEAN);

    // ── Hunger / Eating Mechanics ─────────────────────────────────────────
    private int fishEatenCount = 0;
    private int hungerCooldown = 0;
    private boolean isAggressive = false;

    // ── Animation & State Tracking ────────────────────────────────────────
    private int outOfWaterTicks = 0;

    // ── GeckoLib ──────────────────────────────────────────────────────────
    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    // ── Constructor ───────────────────────────────────────────────────────
    public MermaidEntity(EntityType<? extends MermaidEntity> type, Level level) {
        super(type, level);
        this.xpReward = 12;
        // Use smooth swimming with 90-degree max turn Y to allow full vertical diving
        // without horizontal circling
        this.moveControl = new MermaidMoveControl(this);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    // ── Attributes ────────────────────────────────────────────────────────
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.ARMOR, 4.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.20D)
                .add(Attributes.ATTACK_DAMAGE, 2.5D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0D);
    }

    public static boolean checkMermaidSpawnRules(net.minecraft.world.entity.EntityType<MermaidEntity> type,
            net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.MobSpawnType spawnType,
            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
        if (net.ganyusbathwater.oririmod.entity.ai.FleeSilentDepthsGoal.isAbyssalBiome(level.getBiome(pos))) {
            return false;
        }
        return level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER);
    }

    @Override
    public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level,
            net.minecraft.world.entity.MobSpawnType spawnReason) {
        return true;
    }

    @Override
    public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) {
        // Water animals must override this so they don't abort spawning when their
        // bounding box contains liquid!
        return level.isUnobstructed(this);
    }

    // ── Synced data init ──────────────────────────────────────────────────
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_IN_WATER, false);
        builder.define(DATA_HAIR_COLOR, 0x00CED1); // default: dark turquoise
        builder.define(DATA_FIN_COLOR, 0x00CED1);
        builder.define(DATA_ATTACK_TYPE, ATTACK_NONE);
        builder.define(DATA_IS_HUNTING, false);
    }

    // ── Spawn initialization ──────────────────────────────────────────────
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        // Randomize hair and fin colors independently from the oceanic palette
        int hairColorIndex = this.random.nextInt(OCEANIC_PALETTE.length);
        int finColorIndex = this.random.nextInt(OCEANIC_PALETTE.length);
        this.entityData.set(DATA_HAIR_COLOR, OCEANIC_PALETTE[hairColorIndex]);
        this.entityData.set(DATA_FIN_COLOR, OCEANIC_PALETTE[finColorIndex]);

        if (this.random.nextFloat() < 0.10F) {
            this.isAggressive = true;
        }

        return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
    }

    // ── AI goals ──────────────────────────────────────────────────────────
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2D, true) {
            private int customAttackTime = 0;
            
            @Override
            public void tick() {
                super.tick();
                if (this.customAttackTime > 0) {
                    this.customAttackTime--;
                }
                
                net.minecraft.world.entity.LivingEntity target = this.mob.getTarget();
                if (target != null && this.customAttackTime <= 0) {
                    double dist = this.mob.distanceToSqr(target);
                    // Force attack if within 2.5 blocks distance (6.25D) and has line of sight
                    if (dist < 6.25D && this.mob.getSensing().hasLineOfSight(target)) {
                        this.customAttackTime = 20; // 1 second cooldown
                        this.mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                        this.mob.doHurtTarget(target);
                    }
                }
            }
        });
        // Use custom 3D wander goal for water, and standard stroll for land
        this.goalSelector.addGoal(4, new MermaidWanderGoal(this));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D) {
            @Override
            public boolean canUse() {
                return !MermaidEntity.this.isInWater() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !MermaidEntity.this.isInWater() && super.canUse();
            }
        });

        this.targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, AbstractFish.class, false) {
            @Override
            public boolean canUse() {
                return MermaidEntity.this.hungerCooldown <= 0 && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return MermaidEntity.this.hungerCooldown <= 0 && super.canContinueToUse();
            }
        });
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true,
                p -> p instanceof Player player && !player.isCreative() && !player.isSpectator()) {
            
            {
                this.setUnseenMemoryTicks(600); // 30 seconds memory to prevent dropping hiding players
            }

            @Override
            public boolean canUse() {
                return (MermaidEntity.this.isAggressive || MermaidEntity.this.hungerCooldown < -2400) && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return (MermaidEntity.this.isAggressive || MermaidEntity.this.hungerCooldown < -2400)
                        && super.canContinueToUse();
            }
        });
    }

    // ── Smooth Aquatic Movement ──────────────────────────────────────────
    @Override
    public void travel(net.minecraft.world.phys.Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInWater()) {
            this.moveRelative(this.getSpeed(), travelVector);
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9D));
        } else {
            super.travel(travelVector);
        }
    }

    @Override
    protected void populateDefaultEquipmentSlots(net.minecraft.util.RandomSource random,
            net.minecraft.world.DifficultyInstance difficulty) {
        super.populateDefaultEquipmentSlots(random, difficulty);

        // Drowned trident spawn logic: ~6.25% overall chance
        if (random.nextFloat() > 0.9F) {
            int chance = random.nextInt(16);
            if (chance < 10) {
                this.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TRIDENT));
            }
        }
    }

    // ── Combat & State ──────────────────────────────────────────────────────
    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide) {
            // ── Sync in-water state with debounce to prevent model flickering
            if (this.isInWater()) {
                this.outOfWaterTicks = 0;
                if (!this.entityData.get(DATA_IN_WATER)) {
                    this.entityData.set(DATA_IN_WATER, true);
                }
            } else {
                this.outOfWaterTicks++;
                if (this.outOfWaterTicks > 10 && this.entityData.get(DATA_IN_WATER)) {
                    this.entityData.set(DATA_IN_WATER, false);
                }
            }

            boolean inWaterState = this.entityData.get(DATA_IN_WATER);

            boolean isHunting = this.getTarget() != null;
            if (this.entityData.get(DATA_IS_HUNTING) != isHunting) {
                this.entityData.set(DATA_IS_HUNTING, isHunting);
            }

            if (!inWaterState && this.tickCount % 20 == 0) {
                // Land penalty: apply Slowness I while not in water
                this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false, false));
            }

            // ── Hunger Cooldown ──────────────────────────────────────────
            if (this.hungerCooldown > -24000) {
                this.hungerCooldown--;
            }
            if (this.hungerCooldown == 0 && this.getTarget() instanceof AbstractFish) {
                this.setTarget(null);
            }

            // ── Prevent drowning ─────────────────────────────────────────
            this.setAirSupply(this.getMaxAirSupply());

            // ── Charmed effect: 2.5% chance every 20 ticks when targeting ─
            if (this.tickCount % 20 == 0 && this.getTarget() instanceof Player target
                    && !target.isCreative() && !target.isSpectator()) {
                // 2.5% = 1 in 40
                if (this.random.nextInt(40) == 0) {
                    target.addEffect(new MobEffectInstance(ModEffects.CHARMED_EFFECT, 100, 0, false, true));
                    // Store this mermaid's UUID as caster so OririClient can prevent the player
                    // from hurting her
                    target.getPersistentData().putUUID("CharmCaster", this.getUUID());
                }
            }
        }
    }

    // ── Melee hit override — trigger attack animation ─────────────────────
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        return super.hurt(source, amount);
    }

    /**
     * Called by MeleeAttackGoal when the mob successfully performs a melee swing.
     * We override performAttack (via doHurtTarget) to also set the attack type
     * synced
     * data so GeckoLib can trigger the attack animation on the client.
     */
    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        if (!this.level().isClientSide) {
            setAttackType(ATTACK_MELEE);
            triggerAnim("attack_controller", "mermaid_attack");
        }

        // ── Fish eating logic: discard fish to prevent items from dropping ──
        if (target instanceof AbstractFish fish) {
            float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (damage >= fish.getHealth()) {
                fish.discard();
                this.heal(2.0f); // Heal slightly when eating a fish

                // Hunger mechanics
                this.fishEatenCount++;
                if (this.fishEatenCount >= 2 + this.random.nextInt(3)) { // 2 to 4 fish
                    this.hungerCooldown = 6000; // 5 minutes (20 ticks * 60 seconds * 5)
                    this.fishEatenCount = 0;
                    this.setTarget(null);
                } else if (this.hungerCooldown < 0) {
                    // Reset starvation timer if she ate a fish but isn't full yet
                    this.hungerCooldown = 0;
                }
                return true;
            }
        }

        return super.doHurtTarget(target);
    }

    // ── IElementalEntity ─────────────────────────────────────────────────
    @Override
    public Element getElement() {
        return Element.WATER;
    }

    // ── Getters / setters ─────────────────────────────────────────────────
    public int getAttackType() {
        return this.entityData.get(DATA_ATTACK_TYPE);
    }

    public void setAttackType(int type) {
        this.entityData.set(DATA_ATTACK_TYPE, type);
    }

    public boolean isInWaterState() {
        return this.entityData.get(DATA_IN_WATER);
    }

    public int getHairColor() {
        return this.entityData.get(DATA_HAIR_COLOR);
    }

    public int getFinColor() {
        return this.entityData.get(DATA_FIN_COLOR);
    }

    // ── NBT persistence ───────────────────────────────────────────────────
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("HairColor", this.entityData.get(DATA_HAIR_COLOR));
        tag.putInt("FinColor", this.entityData.get(DATA_FIN_COLOR));
        tag.putInt("HungerCooldown", this.hungerCooldown);
        tag.putInt("FishEatenCount", this.fishEatenCount);
        tag.putBoolean("IsAggressive", this.isAggressive);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HairColor")) {
            this.entityData.set(DATA_HAIR_COLOR, tag.getInt("HairColor"));
        }
        if (tag.contains("FinColor")) {
            this.entityData.set(DATA_FIN_COLOR, tag.getInt("FinColor"));
        }
        if (tag.contains("HungerCooldown")) {
            this.hungerCooldown = tag.getInt("HungerCooldown");
        }
        if (tag.contains("FishEatenCount")) {
            this.fishEatenCount = tag.getInt("FishEatenCount");
        }
        if (tag.contains("IsAggressive")) {
            this.isAggressive = tag.getBoolean("IsAggressive");
        }
    }

    // ── GeckoLib ──────────────────────────────────────────────────────────
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {

        // ─── Body controller — idle/swim (water) or legs (land) ─────────
        // Plays movement anims based on environment; independent of arms
        controllers.add(new AnimationController<>(this, "body_controller", 5, state -> {
            boolean inWater = isInWaterState();
            boolean isMoving = state.isMoving();

            if (inWater) {
                if (isMoving) {
                    double speed = this.entityData.get(DATA_IS_HUNTING) ? 1.5 : 1.0;
                    state.getController().setAnimationSpeed(speed);
                    state.getController().setAnimation(RawAnimation.begin().thenLoop("mermaid_swimming"));
                } else {
                    state.getController().setAnimationSpeed(0.35);
                    state.getController().setAnimation(RawAnimation.begin().thenLoop("mermaid_idle_fins"));
                }
                return PlayState.CONTINUE;
            } else {
                // On land — only play leg anim if moving
                if (isMoving) {
                    state.getController().setAnimationSpeed(1.0);
                    state.getController().setAnimation(RawAnimation.begin().thenLoop("mermaid_land_moving_legs"));
                    return PlayState.CONTINUE;
                }
                return PlayState.STOP;
            }
        }));

        // ─── Arms controller — idle arms (water) or land arms ────────────
        // STOPS cleanly when an attack is active so attack_controller has full control
        controllers.add(new AnimationController<>(this, "arms_controller", 5, state -> {
            // Cancel arm loop while attacking — lets attack_controller own the arms
            if (getAttackType() != ATTACK_NONE)
                return PlayState.STOP;

            boolean inWater = isInWaterState();
            boolean isMoving = state.isMoving();

            if (inWater) {
                state.getController().setAnimation(RawAnimation.begin().thenLoop("mermaid_idle_arms"));
                return PlayState.CONTINUE;
            } else {
                if (isMoving) {
                    state.getController().setAnimation(RawAnimation.begin().thenLoop("mermaid_land_moving_arms"));
                    return PlayState.CONTINUE;
                }
                return PlayState.STOP;
            }
        }));

        // ─── Attack controller — triggerable, shared anim name for both models
        // After PLAY_ONCE completes GeckoLib stops the controller naturally;
        // we reset DATA_ATTACK_TYPE to NONE at the end of the animation via
        // the STOP state check in arms_controller (client driven).
        controllers.add(new AnimationController<>(this, "attack_controller", 0, state -> {
            // Once the triggered animation finishes, reset attack type on client
            if (!state.getController().isPlayingTriggeredAnimation()) {
                if (getAttackType() != ATTACK_NONE) {
                    this.entityData.set(DATA_ATTACK_TYPE, ATTACK_NONE);
                }
            }
            return PlayState.STOP;
        })
                .triggerableAnim("mermaid_attack",
                        RawAnimation.begin().then("mermaid_attack", Animation.LoopType.PLAY_ONCE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    // ── Custom Move Control to Prevent Overshoot Circling ────────────────
    class MermaidMoveControl extends net.minecraft.world.entity.ai.control.MoveControl {
        public MermaidMoveControl(MermaidEntity mermaid) {
            super(mermaid);
        }

        @Override
        public void tick() {
            if (this.mob.isInWater()) {
                LivingEntity target = this.mob.getTarget();

                if (this.operation == net.minecraft.world.entity.ai.control.MoveControl.Operation.MOVE_TO) {
                    double d0 = this.wantedX - this.mob.getX();
                    double d1 = this.wantedY - this.mob.getY();
                    double d2 = this.wantedZ - this.mob.getZ();

                    double horizDistSqr = d0 * d0 + d2 * d2;
                    double distSqr = horizDistSqr + d1 * d1;

                    if (distSqr < 0.04D || (target == null && distSqr < 2.25D)) {
                        if (target == null && distSqr < 2.25D) {
                            this.operation = net.minecraft.world.entity.ai.control.MoveControl.Operation.WAIT;
                        }
                        this.mob.setSpeed(0.0F);
                        this.mob.setXxa(0.0F);
                        this.mob.setYya(0.0F);
                        this.mob.setZza(0.0F);
                        this.mob.setXRot(this.rotlerp(this.mob.getXRot(), 0.0F, 8.0F));
                        return;
                    }

                    double dist = Math.sqrt(distSqr);
                    double horizDist = Math.sqrt(horizDistSqr);
                    double horizRatio = horizDist / dist;
                    double vertRatio = d1 / dist;

                    float turnFactor;
                    if (horizDist > 0.25D) {
                        float targetYaw = (float) (net.minecraft.util.Mth.atan2(d2, d0) * net.minecraft.util.Mth.RAD_TO_DEG) - 90.0F;
                        float yawDiff = Math.abs(net.minecraft.util.Mth.wrapDegrees(targetYaw - this.mob.getYRot()));
                        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, target != null ? 28.0F : 16.0F));
                        this.mob.yBodyRot = this.mob.getYRot();
                        this.mob.yHeadRot = this.mob.getYRot();
                        // Throttle horizontal thrust while making sharp turns so we don't orbit vertical targets
                        turnFactor = net.minecraft.util.Mth.clamp(1.0F - (yawDiff / 140.0F), 0.15F, 1.0F);
                    } else {
                        // Hold yaw steady when virtually aligned horizontally so vertical climbs/dives never spin in place
                        this.mob.yBodyRot = this.mob.getYRot();
                        this.mob.yHeadRot = this.mob.getYRot();
                        turnFactor = 0.0F;
                    }

                    float targetPitch = (float) (-(net.minecraft.util.Mth.atan2(d1, horizDist) * net.minecraft.util.Mth.RAD_TO_DEG));
                    this.mob.setXRot(this.rotlerp(this.mob.getXRot(), targetPitch, 20.0F));

                    float speedMod = target != null ? 1.5F : 0.9F;
                    float f1 = (float) (speedMod * this.speedModifier * this.mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
                    // travel() passes (xxa, yya, zza) directly to moveRelative(getSpeed(), vec), so keep swim accel balanced across all 3 axes
                    float targetAccel = net.minecraft.util.Mth.clamp(f1 * 0.14F, 0.015F, 0.068F);
                    float currentAccel = Math.min(this.mob.getSpeed(), 0.075F);
                    float accel = net.minecraft.util.Mth.lerp(0.25F, currentAccel, targetAccel);

                    this.mob.setSpeed(accel);
                    this.mob.setXxa(0.0F);
                    this.mob.setYya((float) vertRatio);
                    this.mob.setZza((float) (horizRatio * turnFactor));
                } else {
                    this.mob.setSpeed(0.0F);
                    this.mob.setXxa(0.0F);
                    this.mob.setYya(0.0F);
                    this.mob.setZza(0.0F);
                    this.mob.setXRot(this.rotlerp(this.mob.getXRot(), 0.0F, 8.0F));
                }
            } else {
                // We are on land! Clear residual water vertical thrust and rely on standard MoveControl.
                this.mob.setYya(0.0F);
                this.mob.setXRot(this.rotlerp(this.mob.getXRot(), 0.0F, 15.0F));
                super.tick();
            }
        }
    }

    // ── Custom Wander Goal for Free 3D Swimming ──────────────────────────
    class MermaidWanderGoal extends Goal {
        private final MermaidEntity mermaid;

        public MermaidWanderGoal(MermaidEntity mermaid) {
            this.mermaid = mermaid;
            this.setFlags(java.util.EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.mermaid.isInWater())
                return false;
            if (this.mermaid.getTarget() != null)
                return false;
            return this.mermaid.getRandom().nextInt(40) == 0;
        }

        @Override
        public void start() {
            net.minecraft.util.RandomSource random = this.mermaid.getRandom();
            double x = this.mermaid.getX() + (random.nextDouble() * 16.0D - 8.0D);
            double y = this.mermaid.getY() + (random.nextDouble() * 10.0D - 5.0D);
            double z = this.mermaid.getZ() + (random.nextDouble() * 16.0D - 8.0D);

            // Try to keep the target within water
            if (this.mermaid.level().getFluidState(net.minecraft.core.BlockPos.containing(x, y, z)).isSource()) {
                this.mermaid.getMoveControl().setWantedPosition(x, y, z, 1.0D);
            } else {
                // Fallback to horizontal movement if y is out of water
                this.mermaid.getMoveControl().setWantedPosition(x, this.mermaid.getY(), z, 1.0D);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.mermaid.getMoveControl().hasWanted()
                    && this.mermaid.getTarget() == null
                    && this.mermaid.isInWater();
        }
    }
}
