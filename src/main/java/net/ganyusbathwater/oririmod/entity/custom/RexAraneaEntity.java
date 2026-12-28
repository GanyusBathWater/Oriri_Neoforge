package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.combat.Element;
import net.ganyusbathwater.oririmod.combat.IElementalEntity;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.Animation;
import net.ganyusbathwater.oririmod.entity.custom.projectile.RexAraneaWebEntity;

public class RexAraneaEntity extends net.minecraft.world.entity.PathfinderMob implements GeoEntity, IElementalEntity {

    // States for rendering/logic
    public static final EntityDataAccessor<Integer> DATA_HAIR_COLOR = SynchedEntityData.defineId(RexAraneaEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> DATA_CLOTHES_COLOR = SynchedEntityData.defineId(RexAraneaEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Boolean> DATA_IS_WALL_CLIMBING = SynchedEntityData.defineId(RexAraneaEntity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> DATA_IS_CEILING_CLINGING = SynchedEntityData.defineId(RexAraneaEntity.class, EntityDataSerializers.BOOLEAN);
    
    // Attack types: 0 = none, 1 = melee, 2 = ranged, 3 = eat (kill)
    public static final EntityDataAccessor<Integer> DATA_ATTACK_STATE = SynchedEntityData.defineId(RexAraneaEntity.class, EntityDataSerializers.INT);

    public static final int ATTACK_NONE = 0;
    public static final int ATTACK_MELEE = 1;
    public static final int ATTACK_RANGED = 2;
    public static final int ATTACK_EAT = 3;

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("rex_aranea_walk");
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("rex_aranea_idle");
    private static final RawAnimation CLIMB_ANIM = RawAnimation.begin().thenLoop("rex_aranea_climbing");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("rex_aranea_death");

    private boolean fallingFromCeiling = false;
    private int ambushPounceTicks = 0;
    private int webVibrationCooldown = 0;
    private int wallLatchTicks = 0;
    private boolean activelyClimbingAmbush = false;
    
    // Custom logic state
    public int eatTimer = 0;
    public int spiderSpawnTimer = 0;
    public int webAttackCooldown = 0;
    public int meleeAttackCooldown = 0;
    public int attackAnimTimer = 0;
    public int webShootDelay = 0;
    public boolean isEating = false;
    public int clientEatTimer = 0;
    public int wallClimbTimer = 0;

    public RexAraneaEntity(EntityType<? extends net.minecraft.world.entity.PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 15;
    }

    public static boolean checkRexAraneaSpawnRules(
            EntityType<RexAraneaEntity> type,
            net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.entity.MobSpawnType spawnType,
            BlockPos pos,
            net.minecraft.util.RandomSource random) {
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            return false;
        }
        if (!Monster.isDarkEnoughToSpawn(level, pos, random)) {
            return false;
        }
        if (!net.minecraft.world.entity.Mob.checkMobSpawnRules(type, level, spawnType, pos, random)) {
            return false;
        }
        // Heavily reduce surface spawns (~90% rejected when exposed to the sky) so it primarily hunts in caves/mineshafts
        if (spawnType == net.minecraft.world.entity.MobSpawnType.NATURAL && level.canSeeSky(pos)) {
            return random.nextFloat() >= 0.90F;
        }
        return true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D) // 25 hearts
                .add(Attributes.ARMOR, 5.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 8.0D) // 4 hearts
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HAIR_COLOR, 0x333333); 
        builder.define(DATA_CLOTHES_COLOR, 0x222222); 
        builder.define(DATA_IS_WALL_CLIMBING, false);
        builder.define(DATA_IS_CEILING_CLINGING, false);
        builder.define(DATA_ATTACK_STATE, ATTACK_NONE);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            // Client side logic: Dynamically fix animation playback speeds
            try {
                software.bernie.geckolib.animation.AnimatableManager<RexAraneaEntity> manager = this.animCache.getManagerForId(this.getId());
                if (manager != null) {
                    software.bernie.geckolib.animation.AnimationController<RexAraneaEntity> controller = manager.getAnimationControllers().get("body_controller");
                    if (controller != null && controller.getCurrentAnimation() != null) {
                        String animName = controller.getCurrentAnimation().animation().name();
                        // Slow down attack/kill animations if they exported too fast from Blockbench
                        if (animName.contains("kill") || animName.contains("attack") || animName.contains("hurt") || animName.contains("feeling")) {
                            controller.setAnimationSpeed(0.5);
                        } else {
                            controller.setAnimationSpeed(1.0); // Keep walk/idle/climb normal
                        }
                    }
                }
            } catch (Exception e) {
                // Ignore initialization race conditions
            }
            
            if (this.entityData.get(DATA_ATTACK_STATE) == ATTACK_EAT) {
                this.clientEatTimer++;
                this.getNavigation().stop();
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
                this.setYRot(this.yBodyRot);
                this.setYHeadRot(this.yBodyRot);
            } else {
                this.clientEatTimer = 0;
            }
        } else {
            // Latch wall contact for a few ticks so single-tick gaps don't drop her mid-climb
            if (this.horizontalCollision) {
                this.wallLatchTicks = 5;
            } else if (this.wallLatchTicks > 0) {
                this.wallLatchTicks--;
            }

            boolean ceilingClingNow = this.entityData.get(DATA_IS_CEILING_CLINGING);
            // Visual climbing (DATA_IS_WALL_CLIMBING) only triggers if off-ground, not already on ceiling, and moving vertically.
            if (!ceilingClingNow && (this.horizontalCollision || this.activelyClimbingAmbush) && !this.onGround() && Math.abs(this.getDeltaMovement().y) > 0.04) {
                this.wallClimbTimer++;
                if (this.wallClimbTimer > 2) {
                    this.entityData.set(DATA_IS_WALL_CLIMBING, true);
                }
            } else {
                this.wallClimbTimer = 0;
                this.entityData.set(DATA_IS_WALL_CLIMBING, false);
            }
            
            handleCustomPhysics();
            
            if (this.entityData.get(DATA_ATTACK_STATE) == ATTACK_NONE && !this.entityData.get(DATA_IS_WALL_CLIMBING) && !this.entityData.get(DATA_IS_CEILING_CLINGING) && this.getDeltaMovement().lengthSqr() < 0.01) {
                if (this.random.nextInt(60) == 0) { // Increased chance from 1/200 to 1/60 (approx every 3 seconds)
                    if (this.random.nextBoolean()) {
                        triggerAnim("leg_controller", "feel_left");
                    } else {
                        triggerAnim("leg_controller", "feel_right");
                    }
                }
            }
            
            // Timers
            if (webAttackCooldown > 0) webAttackCooldown--;
            if (meleeAttackCooldown > 0) meleeAttackCooldown--;
            if (ambushPounceTicks > 0) ambushPounceTicks--;
            if (webVibrationCooldown > 0) webVibrationCooldown--;
            if (!isEating && this.tickCount % 10 == 0) {
                senseWebVibrations();
            }
            if (attackAnimTimer > 0) {
                attackAnimTimer--;
                if (attackAnimTimer == 0 && !isEating) {
                    this.entityData.set(DATA_ATTACK_STATE, ATTACK_NONE);
                }
            }
            if (webShootDelay > 0) {
                if (webShootDelay == 12 && this.getTarget() != null && this.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    var origin = new net.minecraft.world.phys.Vec3(this.getX(), this.getEyeY(), this.getZ());
                    var dir = this.getTarget().position().add(0, this.getTarget().getBbHeight() * 0.5, 0).subtract(origin).normalize();
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                            sl, origin.add(dir.scale(0.9)), dir,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.DARKNESS,
                            net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                            1.05f, 24, 9);
                }
                webShootDelay--;
                if (webShootDelay == 0 && this.getTarget() != null) {
                    double dX = this.getTarget().getX() - this.getX();
                    double dY = this.getTarget().getY(0.5D) - this.getEyeY();
                    double dZ = this.getTarget().getZ() - this.getZ();
                    
                    RexAraneaWebEntity web = new RexAraneaWebEntity(this.level(), this, dX, dY, dZ);
                    web.setPos(this.getX(), this.getEyeY(), this.getZ());
                    this.level().addFreshEntity(web);
                }
            }

            if (this.entityData.get(DATA_ATTACK_STATE) != ATTACK_NONE) {
                this.getNavigation().stop();
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            }
            
            if (this.level().isClientSide && this.entityData.get(DATA_ATTACK_STATE) == ATTACK_EAT) {
                if (this.clientEatTimer >= 20 && this.clientEatTimer <= 40 && this.clientEatTimer % 5 == 0) {
                    double yaw = Math.toRadians(this.yBodyRot);
                    double forwardX = -Math.sin(yaw);
                    double forwardZ = Math.cos(yaw);
                    
                    double mouthX = this.getX() + forwardX * 0.8;
                    double mouthY = this.getEyeY() - 0.2;
                    double mouthZ = this.getZ() + forwardZ * 0.8;
                    
                    for (int i = 0; i < 3; i++) {
                        this.level().addParticle(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BEEF)), 
                            mouthX,
                            mouthY,
                            mouthZ,
                            (this.random.nextFloat() - 0.5) * 0.15,
                            this.random.nextFloat() * 0.15 + 0.05,
                            (this.random.nextFloat() - 0.5) * 0.15);
                    }
                }
            }

            if (isEating) {
                eatTimer++;
                this.entityData.set(DATA_ATTACK_STATE, ATTACK_EAT); // Ensure state is set
                if (eatTimer >= 40) { // 2 seconds eating time approx
                    isEating = false;
                    eatTimer = 0;
                    this.heal(30.0F); // 15 hearts
                    this.spiderSpawnTimer = 200; // 10 seconds
                    this.entityData.set(DATA_ATTACK_STATE, ATTACK_NONE);
                }
            } else if (spiderSpawnTimer > 0) {
                spiderSpawnTimer--;
                if (spiderSpawnTimer == 0) {
                    spawnSpiders();
                }
            }
        }
    }
    
    private void spawnSpiders() {
        int count = 1 + this.random.nextInt(3);
        double dX = Math.sin(Math.toRadians(this.getYRot())) * 1.5;
        double dZ = -Math.cos(Math.toRadians(this.getYRot())) * 1.5;
        
        for (int i = 0; i < count; i++) {
            Monster spider;
            int type = this.random.nextInt(3);
            if (type == 0) spider = new net.minecraft.world.entity.monster.CaveSpider(EntityType.CAVE_SPIDER, this.level());
            else if (type == 1) spider = new net.minecraft.world.entity.monster.Spider(EntityType.SPIDER, this.level());
            else spider = new SplinterSpiderEntity(net.ganyusbathwater.oririmod.entity.ModEntities.SPLINTER_SPIDER.get(), this.level());
            
            spider.setPos(this.getX() + dX, this.getY() + 1.0D, this.getZ() + dZ);
            this.level().addFreshEntity(spider);
        }
        if (this.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    sl, new net.minecraft.world.phys.Vec3(this.getX() + dX, this.getY() + 0.10, this.getZ() + dZ),
                    new net.minecraft.world.phys.Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.DARKNESS,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                    1.8f, 36, 10);
        }
    }

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new net.minecraft.world.entity.ai.navigation.WallClimberNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return !this.entityData.get(DATA_IS_CEILING_CLINGING)
                && (this.horizontalCollision || this.wallLatchTicks > 0 || this.activelyClimbingAmbush);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {
        if (!state.is(Blocks.COBWEB)) {
            super.makeStuckInBlock(state, motionMultiplier);
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.entityData.get(DATA_ATTACK_STATE) != ATTACK_NONE) {
            super.travel(Vec3.ZERO);
            return;
        }
        if (this.entityData.get(DATA_IS_CEILING_CLINGING)) {
            // Move cleanly along ceiling without gravity yanking her off every tick
            this.setNoGravity(true);
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.75D, 1.0D, 0.75D));
            this.calculateEntityAnimation(false);
            return;
        }
        super.travel(travelVector);
    }

    private void senseWebVibrations() {
        net.minecraft.world.phys.AABB searchBox = this.getBoundingBox().inflate(16.0D, 8.0D, 16.0D);
        java.util.List<net.minecraft.world.entity.LivingEntity> preyList = this.level().getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, searchBox,
                e -> e.isAlive() && (e instanceof Player p && !p.isCreative() && !p.isSpectator()
                        || e instanceof Animal || e instanceof Skeleton));

        net.minecraft.world.entity.LivingEntity closestTrapped = null;
        double closestDistSq = Double.MAX_VALUE;
        for (net.minecraft.world.entity.LivingEntity prey : preyList) {
            BlockPos feet = prey.blockPosition();
            if (this.level().getBlockState(feet).is(Blocks.COBWEB)
                    || this.level().getBlockState(feet.above()).is(Blocks.COBWEB)) {
                double dSq = this.distanceToSqr(prey);
                if (dSq < closestDistSq) {
                    closestDistSq = dSq;
                    closestTrapped = prey;
                }
            }
        }

        if (closestTrapped != null) {
            if (this.getTarget() == null || this.getTarget() != closestTrapped) {
                this.setTarget(closestTrapped);
            }
            if (this.webVibrationCooldown <= 0) {
                this.webVibrationCooldown = 100; // 5s cooldown on rush burst
                this.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 60, 1, false, true));
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        net.minecraft.sounds.SoundEvents.SPIDER_AMBIENT, net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 0.75F);
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new RexAraneaCeilingMoveGoal(this));
        this.goalSelector.addGoal(2, new RexAraneaAmbushGoal(this));
        this.goalSelector.addGoal(3, new RexAraneaPredatorGoal(this));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Animal.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Skeleton.class, true));
    }

    private void handleCustomPhysics() {
        boolean wasClinging = this.entityData.get(DATA_IS_CEILING_CLINGING);
        // Use a forgiving probe when already clinging so 1-tick micro-gaps don't snap her off the ceiling
        double probeUp = wasClinging ? 0.35D : 0.22D;
        boolean blockAbove = !this.level().noCollision(this.getBoundingBox().move(0.0D, probeUp, 0.0D));

        boolean shouldCling = false;
        if (blockAbove) {
            double distanceToFloor = getDistanceToFloor();
            // Rex Aranea is 2.25 blocks tall, so in a 4-block room her feet are ~1.75 blocks above the floor when her head reaches the ceiling.
            boolean highEnough = distanceToFloor >= 1.5D;
            boolean reachingCeiling = this.horizontalCollision || this.wallLatchTicks > 0 || this.activelyClimbingAmbush || !this.onGround();
            if (wasClinging || (highEnough && reachingCeiling)) {
                shouldCling = true;
            }
        }

        // Target drop logic
        if (shouldCling && this.getTarget() != null) {
            double hDistSqr = this.distanceToSqr(this.getTarget().getX(), this.getY(), this.getTarget().getZ());
            if (hDistSqr < 9.0 && this.getY() > this.getTarget().getY()) { // Target below ceiling perch -> ambush drop!
                shouldCling = false;
                this.fallingFromCeiling = true; // Negate fall damage
                this.ambushPounceTicks = 40; // 2s window for ambush pounce bonus
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        net.minecraft.sounds.SoundEvents.SPIDER_HURT, net.minecraft.sounds.SoundSource.HOSTILE, 0.9F, 0.65F);
            }
        }

        this.entityData.set(DATA_IS_CEILING_CLINGING, shouldCling);

        if (shouldCling) {
            this.activelyClimbingAmbush = false;
            this.entityData.set(DATA_IS_WALL_CLIMBING, false);
            Vec3 motion = this.getDeltaMovement();
            // Gentle upward press to stay flush against the ceiling without jittering
            this.setDeltaMovement(motion.x, 0.04D, motion.z);
            this.setNoGravity(true);
        } else {
            this.setNoGravity(false);
        }

        // Reset fall distance if dropping safely or clinging
        if (shouldCling || fallingFromCeiling) {
            this.fallDistance = 0.0F;
        }

        if (this.onGround()) {
            this.fallingFromCeiling = false;
        }
    }

    private double getDistanceToFloor() {
        BlockPos current = this.blockPosition();
        int y = current.getY() - 1;
        int minY = Math.max(this.level().getMinBuildHeight(), current.getY() - 16);
        while (y >= minY) {
            BlockPos p = new BlockPos(current.getX(), y, current.getZ());
            if (!this.level().getBlockState(p).getCollisionShape(this.level(), p).isEmpty()) {
                return Math.max(0.0D, this.getY() - (y + 1.0D));
            }
            y--;
        }
        return 16.0D;
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        // Wait 30 ticks (1.5 seconds) for death animation before despawning
        if (this.deathTime >= 30 && !this.level().isClientSide()) {
            this.level().broadcastEntityEvent(this, (byte)60);
            this.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        // Play hurt animation, handled by controllers checking hurtTime on client?
        // Or triggerAnim
        if (!this.level().isClientSide) {
            triggerAnim("body_controller", "hurt");
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        boolean isAmbush = this.ambushPounceTicks > 0;
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof net.minecraft.world.entity.LivingEntity livingTarget) {
            if (isAmbush) {
                this.ambushPounceTicks = 0;
                // Ambush pounce from ceiling: bonus damage + guaranteed brief stun
                livingTarget.hurt(this.damageSources().mobAttack(this), 3.0F);
                livingTarget.addEffect(new MobEffectInstance(ModEffects.STUNNED_EFFECT, 80, 0));
            } else if (this.random.nextFloat() < 0.25f) {
                livingTarget.addEffect(new MobEffectInstance(ModEffects.STUNNED_EFFECT, 100, 0));
            }
        }
        return hurt;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body_controller", 3, state -> {
            if (this.isDeadOrDying()) {
                if (state.getController().getCurrentAnimation() != null && !state.getController().getCurrentAnimation().animation().name().equals("rex_aranea_death")) {
                    state.getController().forceAnimationReset();
                }
                return state.setAndContinue(DEATH_ANIM);
            }
            
            if (this.entityData.get(DATA_ATTACK_STATE) != ATTACK_NONE) {
                // Let the triggered attack/kill animation play without Walk/Idle overriding it!
                return software.bernie.geckolib.animation.PlayState.CONTINUE;
            }
            
            boolean isClimbing = this.entityData.get(DATA_IS_WALL_CLIMBING) || this.entityData.get(DATA_IS_CEILING_CLINGING);
            if (isClimbing) {
                return state.setAndContinue(CLIMB_ANIM);
            }
            
            if (state.isMoving()) {
                return state.setAndContinue(WALK_ANIM);
            }

            return state.setAndContinue(IDLE_ANIM);
        })
        .triggerableAnim("normal_attack", RawAnimation.begin().then("rex_aranea_normal_attack", Animation.LoopType.PLAY_ONCE))
        .triggerableAnim("special_attack", RawAnimation.begin().then("rex_aranea_special_attack", Animation.LoopType.PLAY_ONCE))
        .triggerableAnim("kill", RawAnimation.begin().then("rex_aranea_kill", Animation.LoopType.PLAY_ONCE))
        .triggerableAnim("hurt", RawAnimation.begin().then("rex_aranea_hurt", Animation.LoopType.PLAY_ONCE)));

        controllers.add(new AnimationController<>(this, "leg_controller", 3, state -> {
            return software.bernie.geckolib.animation.PlayState.CONTINUE;
        })
        .triggerableAnim("feel_left", RawAnimation.begin().then("rex_aranea_idle_feeling_leg_left", Animation.LoopType.PLAY_ONCE))
        .triggerableAnim("feel_right", RawAnimation.begin().then("rex_aranea_idle_feeling_leg_right", Animation.LoopType.PLAY_ONCE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    @Override
    public Element getElement() {
        return Element.DARKNESS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("HairColor", this.entityData.get(DATA_HAIR_COLOR));
        tag.putInt("ClothesColor", this.entityData.get(DATA_CLOTHES_COLOR));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HairColor")) {
            this.entityData.set(DATA_HAIR_COLOR, tag.getInt("HairColor"));
        }
        if (tag.contains("ClothesColor")) {
            this.entityData.set(DATA_CLOTHES_COLOR, tag.getInt("ClothesColor"));
        }
    }

    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType spawnType, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.SpawnGroupData spawnGroupData) {
        // Random dark colors
        int[] darkColors = {0x1a1a1a, 0x2b2b2b, 0x3d3d3d, 0x141414, 0x000000, 0x4a0000, 0x000033};
        this.entityData.set(DATA_HAIR_COLOR, darkColors[this.random.nextInt(darkColors.length)]);
        this.entityData.set(DATA_CLOTHES_COLOR, darkColors[this.random.nextInt(darkColors.length)]);
        return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
    }

    // --- INNER CLASSES (AI GOALS) ---

    /**
     * Idle ceiling-ambush AI: seeks a nearby dark overhang/ceiling and climbs up to lie in wait
     * motionless until prey walks underneath or triggers a nearby cobweb vibration.
     */
    class RexAraneaAmbushGoal extends Goal {
        private final RexAraneaEntity mob;
        private BlockPos perchAirPos;
        private net.minecraft.core.Direction wallDir;
        private int rescanCooldown;
        private int climbTicks;
        private int approachTicks;
        private double lastClimbY;
        private int stuckClimbTicks;

        public RexAraneaAmbushGoal(RexAraneaEntity mob) {
            this.mob = mob;
            this.setFlags(java.util.EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.mob.getTarget() != null || this.mob.isEating) {
                return false;
            }
            if (this.mob.entityData.get(DATA_IS_CEILING_CLINGING)) {
                return true;
            }
            if (this.rescanCooldown > 0) {
                this.rescanCooldown--;
                return false;
            }
            boolean found = findNearbyAmbushWall();
            this.rescanCooldown = found ? 80 : 60;
            return found;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.mob.getTarget() != null || this.mob.isEating) {
                return false;
            }
            if (this.mob.entityData.get(DATA_IS_CEILING_CLINGING)) {
                return true;
            }
            if (this.perchAirPos == null || this.wallDir == null) {
                return false;
            }
            if (this.climbTicks > 100 || this.approachTicks > 160 || this.stuckClimbTicks > 20) {
                return false;
            }
            double dx = this.mob.getX() - (this.perchAirPos.getX() + 0.5D);
            double dz = this.mob.getZ() - (this.perchAirPos.getZ() + 0.5D);
            return (dx * dx + dz * dz) <= 169.0D;
        }

        @Override
        public void start() {
            this.climbTicks = 0;
            this.approachTicks = 0;
            this.stuckClimbTicks = 0;
            this.lastClimbY = this.mob.getY();
            if (!this.mob.entityData.get(DATA_IS_CEILING_CLINGING) && this.perchAirPos != null) {
                this.mob.getNavigation().moveTo(
                        this.perchAirPos.getX() + 0.5D,
                        this.perchAirPos.getY(),
                        this.perchAirPos.getZ() + 0.5D,
                        1.0D);
            }
        }

        @Override
        public void tick() {
            if (this.mob.entityData.get(DATA_IS_CEILING_CLINGING)) {
                // Lie completely motionless in ambush on the ceiling
                this.mob.activelyClimbingAmbush = false;
                this.mob.getNavigation().stop();
                this.mob.setDeltaMovement(0.0D, 0.04D, 0.0D);
                return;
            }
            if (this.perchAirPos == null || this.wallDir == null) {
                return;
            }

            // Use horizontal distance to the climb column (NOT 3D distance, which previously broke as she climbed up!)
            double targetX = this.perchAirPos.getX() + 0.5D + this.wallDir.getStepX() * 0.35D;
            double targetZ = this.perchAirPos.getZ() + 0.5D + this.wallDir.getStepZ() * 0.35D;
            double dx = targetX - this.mob.getX();
            double dz = targetZ - this.mob.getZ();
            double horizDistSq = dx * dx + dz * dz;

            if (horizDistSq <= 1.8D * 1.8D || this.mob.activelyClimbingAmbush) {
                // Stop ground navigation so MoveControl/JumpControl never fights our smooth wall climb
                this.mob.getNavigation().stop();
                this.mob.activelyClimbingAmbush = true;
                this.climbTicks++;

                // Smoothly align horizontally toward the solid wall face without overshooting side-to-side
                double pressX = this.wallDir.getStepX() * 0.10D;
                double pressZ = this.wallDir.getStepZ() * 0.10D;
                // Gentle lateral centering perpendicular to the wall normal
                double perpX = (this.wallDir.getStepX() == 0) ? net.minecraft.util.Mth.clamp(dx * 0.18D, -0.08D, 0.08D) : 0.0D;
                double perpZ = (this.wallDir.getStepZ() == 0) ? net.minecraft.util.Mth.clamp(dz * 0.18D, -0.08D, 0.08D) : 0.0D;

                this.mob.setDeltaMovement(pressX + perpX, 0.22D, pressZ + perpZ);
                float faceYaw = this.wallDir.toYRot();
                this.mob.setYRot(faceYaw);
                this.mob.yBodyRot = faceYaw;

                if (this.mob.getY() > this.lastClimbY + 0.05D) {
                    this.lastClimbY = this.mob.getY();
                    this.stuckClimbTicks = 0;
                } else {
                    this.stuckClimbTicks++;
                }
            } else {
                this.approachTicks++;
                if (this.mob.getNavigation().isDone()) {
                    // Re-issue path once if stopped early, else abandon
                    if (this.approachTicks < 40) {
                        this.mob.getNavigation().moveTo(
                                this.perchAirPos.getX() + 0.5D,
                                this.perchAirPos.getY(),
                                this.perchAirPos.getZ() + 0.5D,
                                1.0D);
                    } else {
                        this.perchAirPos = null;
                        this.wallDir = null;
                    }
                }
            }
        }

        @Override
        public void stop() {
            this.mob.activelyClimbingAmbush = false;
            this.perchAirPos = null;
            this.wallDir = null;
            this.climbTicks = 0;
            this.approachTicks = 0;
            this.stuckClimbTicks = 0;
        }

        private boolean findNearbyAmbushWall() {
            BlockPos origin = this.mob.blockPosition();
            Level level = this.mob.level();
            BlockPos bestPos = null;
            net.minecraft.core.Direction bestDir = null;
            double bestDistSq = Double.MAX_VALUE;
            net.minecraft.core.Direction[] horizDirs = {
                    net.minecraft.core.Direction.NORTH,
                    net.minecraft.core.Direction.SOUTH,
                    net.minecraft.core.Direction.EAST,
                    net.minecraft.core.Direction.WEST
            };

            // Sample nearby candidates for a climbable wall with clear headroom and a solid ceiling 4-9 blocks above
            for (int attempt = 0; attempt < 20; attempt++) {
                int dx = this.mob.random.nextInt(15) - 7;
                int dz = this.mob.random.nextInt(15) - 7;
                if (dx == 0 && dz == 0) continue;
                BlockPos base = origin.offset(dx, 0, dz);
                // Must have solid floor below base and open air at base + base.above() + base.above(2)
                if (level.getBlockState(base.below()).getCollisionShape(level, base.below()).isEmpty()) continue;
                if (!level.getBlockState(base).getCollisionShape(level, base).isEmpty()) continue;
                if (!level.getBlockState(base.above()).getCollisionShape(level, base.above()).isEmpty()) continue;
                if (!level.getBlockState(base.above(2)).getCollisionShape(level, base.above(2)).isEmpty()) continue;

                // Find the lowest solid ceiling above base (must be 4..9 blocks above base)
                int ceilingDy = -1;
                for (int dy = 3; dy <= 9; dy++) {
                    BlockPos check = base.above(dy);
                    if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
                        ceilingDy = dy;
                        break;
                    }
                }
                if (ceilingDy < 4) continue;

                // Check each horizontal direction for a continuous climbable solid wall up toward the ceiling
                for (net.minecraft.core.Direction dir : horizDirs) {
                    int wallSolidCount = 0;
                    for (int wy = 0; wy < ceilingDy; wy++) {
                        BlockPos wallPos = base.above(wy).relative(dir);
                        if (!level.getBlockState(wallPos).getCollisionShape(level, wallPos).isEmpty()) {
                            wallSolidCount++;
                        }
                    }
                    // Require a continuous wall (at least ceilingDy - 1 solid blocks)
                    if (wallSolidCount < ceilingDy - 1) continue;

                    double dSq = base.distSqr(origin);
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestPos = base;
                        bestDir = dir;
                    }
                }
            }
            if (bestPos != null && bestDir != null) {
                this.perchAirPos = bestPos;
                this.wallDir = bestDir;
                return true;
            }
            return false;
        }
    }

    class RexAraneaCeilingMoveGoal extends Goal {
        private final RexAraneaEntity mob;

        public RexAraneaCeilingMoveGoal(RexAraneaEntity mob) {
            this.mob = mob;
            this.setFlags(java.util.EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.mob.entityData.get(DATA_IS_CEILING_CLINGING) && this.mob.getTarget() != null;
        }

        @Override
        public void tick() {
            net.minecraft.world.entity.LivingEntity target = this.mob.getTarget();
            if (target != null) {
                double dX = target.getX() - this.mob.getX();
                double dZ = target.getZ() - this.mob.getZ();
                double dist = Math.sqrt(dX * dX + dZ * dZ);
                
                if (dist > 1.0D) {
                    double speed = Math.min(0.22D, this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.75D);
                    double vx = (dX / dist) * speed;
                    double vz = (dZ / dist) * speed;
                    // Verify there is still a solid ceiling ahead before crawling onto it
                    boolean ceilingAhead = !this.mob.level().noCollision(
                            this.mob.getBoundingBox().move(vx * 3.0D, 0.4D, vz * 3.0D));
                    if (ceilingAhead) {
                        this.mob.setDeltaMovement(vx, 0.04D, vz);
                    } else {
                        this.mob.setDeltaMovement(0.0D, 0.04D, 0.0D);
                    }
                    
                    float yaw = (float) (Math.atan2(dZ, dX) * (180.0 / Math.PI)) - 90.0f;
                    this.mob.setYRot(yaw);
                    this.mob.yBodyRot = yaw;
                } else {
                    this.mob.setDeltaMovement(0.0D, 0.04D, 0.0D);
                }
            }
        }
    }

    class RexAraneaPredatorGoal extends Goal {
        private final RexAraneaEntity mob;

        public RexAraneaPredatorGoal(RexAraneaEntity mob) {
            this.mob = mob;
            this.setFlags(java.util.EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.mob.getTarget() != null && !this.mob.isEating;
        }

        @Override
        public void tick() {
            net.minecraft.world.entity.LivingEntity target = this.mob.getTarget();
            if (target == null) return;

            this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double distSqr = this.mob.distanceToSqr(target);
            
            // Edible check
            boolean isEdible = target instanceof Player || target instanceof Animal;

            if (distSqr < 9.0) {
                // Melee
                if (this.mob.entityData.get(DATA_ATTACK_STATE) != ATTACK_NONE) {
                    this.mob.getNavigation().stop();
                    this.mob.setDeltaMovement(0, this.mob.getDeltaMovement().y, 0);
                } else if (!this.mob.entityData.get(DATA_IS_CEILING_CLINGING)) {
                    this.mob.getNavigation().moveTo(target, 1.2D);
                }
                
                if (this.mob.meleeAttackCooldown <= 0) {
                    this.mob.entityData.set(DATA_ATTACK_STATE, ATTACK_MELEE);
                    this.mob.attackAnimTimer = 15; // 0.75s
                    this.mob.triggerAnim("body_controller", "normal_attack");
                    this.mob.doHurtTarget(target);
                    this.mob.meleeAttackCooldown = 15;
                    
                    // Kill check
                    if (target.isDeadOrDying() && isEdible) {
                        this.mob.isEating = true;
                        this.mob.attackAnimTimer = 60; // 3s
                        this.mob.entityData.set(DATA_ATTACK_STATE, ATTACK_EAT);
                        this.mob.triggerAnim("body_controller", "kill");
                        this.mob.setTarget(null);
                    }
                }
            } else {
                // Ranged
                if (this.mob.entityData.get(DATA_ATTACK_STATE) != ATTACK_NONE) {
                    this.mob.getNavigation().stop();
                    this.mob.setDeltaMovement(0, this.mob.getDeltaMovement().y, 0);
                } else if (!this.mob.entityData.get(DATA_IS_CEILING_CLINGING)) {
                    this.mob.getNavigation().moveTo(target, 1.0D);
                }
                
                if (this.mob.webAttackCooldown <= 0 && this.mob.hasLineOfSight(target)) {
                    this.mob.entityData.set(DATA_ATTACK_STATE, ATTACK_RANGED);
                    this.mob.attackAnimTimer = 30;
                    this.mob.triggerAnim("body_controller", "special_attack");
                    
                    this.mob.webShootDelay = 15;
                    this.mob.webAttackCooldown = 100; // 5s
                }
            }
        }
    }
}
