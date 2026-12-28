package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState;
import net.ganyusbathwater.oririmod.damage.ModDamageTypes;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Unified Planetary VFX & Boss-Attack entity (zero block destruction in all dimensions):
 * <ul>
 *     <li>{@link PlanetaryVariant#SUN}: High-altitude boiling lava star (~15b radius) -> slow descent -> multi-stage supernova.</li>
 *     <li>{@link PlanetaryVariant#SATURN}: Banded amber planet with multicolored gems &amp; 1-3 rings -> center blast + spaced concentric ring blasts with safe zones.</li>
 *     <li>{@link PlanetaryVariant#FROST_GIANT}: Pure crystalline ice sphere -> ground crash + shockwave + 3 sequential star-pattern erupting ice-block cliffs.</li>
 *     <li>{@link PlanetaryVariant#VORTEX}: Menacing black hole (no magic circle) -> outrunnable gravity well + telegraphed reactable knockback debris.</li>
 * </ul>
 */
public class PlanetaryEntity extends Entity {

    public static final int STATE_CHARGING = 0;
    public static final int STATE_EXPANDING = 1;
    public static final int STATE_ORBITING = 2;
    public static final int STATE_TRAVELING = 3;
    public static final int STATE_DETONATING = 4;
    public static final int STATE_PERSISTING = 5;

    // Saturn ring band geometry (x1.5 scale: 7.5 blocks of safe survival space between every ring!)
    public static final float SATURN_CENTER_RADIUS = 8.25f;
    public static final float SATURN_SAFE_GAP = 7.5f;
    public static final float SATURN_RING_WIDTH = 5.25f;

    public static float getSaturnRingInner(int ringIdx1Based) {
        return SATURN_CENTER_RADIUS + SATURN_SAFE_GAP + (ringIdx1Based - 1) * (SATURN_RING_WIDTH + SATURN_SAFE_GAP);
    }

    public static float getSaturnRingOuter(int ringIdx1Based) {
        return getSaturnRingInner(ringIdx1Based) + SATURN_RING_WIDTH;
    }

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE_AGE =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_CURRENT_RADIUS =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_MAX_RADIUS =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_RING_COUNT =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_VISUAL_SEED =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DETONATION_PROGRESS =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_X =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Y =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Z =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GROUND_Y =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DETONATED_WAVE =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SHATTER_PROGRESS =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(PlanetaryEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID ownerUuid;
    private Vec3 targetPos = Vec3.ZERO;
    private Vec3 travelVelocity = Vec3.ZERO;
    private boolean orbitAfterExpand = false;

    // Frost Giant 3-wave & glacial shatter finale state
    private int frostWaveIndex = 0;
    private int frostWaveCooldown = 0;
    private int frostShatterAge = -1;
    private static final int FROST_SHATTER_TICKS = 28;

    // Saturn staggered random ring explosions & shatter finale state
    private int saturnRingsRemaining = 0;
    private int saturnSpawnTickCounter = 0;
    private int saturnLastRingDetonateTick = 0;
    private static final int SATURN_POST_LAST_HOLD = 10;
    private static final int SATURN_SHATTER_TICKS = 28; // 10t violent fracture buildup -> 18t 3D shatter burst

    // Vortex persistence state (x3.0 pull radius, +5 seconds suction duration!)
    private static final int VORTEX_PERSIST_TICKS = 280;
    private static final int MAX_ACTIVE_DEBRIS = 22;
    public static final double VORTEX_PULL_RADIUS = 96.0;

    // Client-side interpolation & AoE indicator flags
    private float prevRadius = 0.6f;
    private float prevDetonationProgress = 0.0f;
    private float prevShatterProgress = 0.0f;
    private boolean clientSpawnedImpactAoE = false;
    private boolean clientTriggeredSupernovaFlash = false;
    private int clientLastSeenWave = 0;
    // Client-side per-wave local eruption timestamps for crisp ring blast animations
    private final int[] clientWaveStartTick = new int[5];

    public PlanetaryEntity(EntityType<? extends PlanetaryEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        if (!level.isClientSide) {
            this.entityData.set(DATA_VISUAL_SEED, this.random.nextInt());
        }
    }

    public PlanetaryEntity(Level level, double x, double y, double z, PlanetaryVariant variant, @Nullable Entity owner, Vec3 targetPos) {
        this(ModEntities.PLANETARY.get(), level);
        this.setPos(x, y, z);
        this.setVariant(variant);
        this.setMaxRadius(variant.fullRadius);
        this.setCurrentRadius(0.75f);
        this.prevRadius = 0.75f;
        this.ownerUuid = owner != null ? owner.getUUID() : null;
        this.entityData.set(DATA_OWNER_ID, owner != null ? owner.getId() : -1);
        this.setTargetPosition(targetPos);
        if (variant == PlanetaryVariant.SATURN) {
            this.setRingCount(1 + level.random.nextInt(3)); // 1..3 asteroid belts
        } else {
            this.setRingCount(0);
        }
        this.setState(STATE_CHARGING);
    }

    public void configureForOrbit(PlanetaryVariant variant, @Nullable Entity owner) {
        this.setVariant(variant);
        this.setMaxRadius(variant.fullRadius);
        // Always start with the full spawning animation (CHARGING -> EXPANDING -> ORBITING)!
        this.setCurrentRadius(0.75f);
        this.prevRadius = 0.75f;
        this.ownerUuid = owner != null ? owner.getUUID() : null;
        this.entityData.set(DATA_OWNER_ID, owner != null ? owner.getId() : -1);
        if (variant == PlanetaryVariant.SATURN) {
            this.setRingCount(1 + this.level().random.nextInt(3));
        } else {
            this.setRingCount(0);
        }
        this.orbitAfterExpand = true;
        this.setState(STATE_CHARGING);
    }

    public void launchToward(Vec3 target) {
        this.setTargetPosition(target);
        Vec3 dir = target.subtract(this.position());
        if (dir.lengthSqr() < 1e-4) {
            dir = new Vec3(0, -1, 0);
        } else {
            dir = dir.normalize();
        }
        this.travelVelocity = dir.scale(this.getVariant().travelSpeed);
        this.setState(STATE_TRAVELING);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 3.5f, 0.55f);
    }

    private void setTargetPosition(Vec3 target) {
        // Align to exact block center so AoE indicators and ring explosions match 1-to-1!
        BlockPos bp = BlockPos.containing(target.x, target.y, target.z);
        double cx = bp.getX() + 0.5;
        double cz = bp.getZ() + 0.5;
        double groundY = findGroundY(this.level(), cx, target.y, cz);
        this.targetPos = new Vec3(cx, groundY, cz);
        this.entityData.set(DATA_TARGET_X, (float) cx);
        this.entityData.set(DATA_TARGET_Y, (float) groundY);
        this.entityData.set(DATA_TARGET_Z, (float) cz);
        this.entityData.set(DATA_GROUND_Y, (float) groundY);
    }

    private static double findGroundY(Level level, double x, double startY, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(startY + 2), Mth.floor(z));
        int minY = level.getMinBuildHeight();
        for (int i = 0; i < 40 && pos.getY() > minY; i++) {
            if (!level.getBlockState(pos).isAir() && level.getBlockState(pos).isSolidRender(level, pos)) {
                return pos.getY() + 1.0;
            }
            pos.move(0, -1, 0);
        }
        return startY;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_VARIANT, PlanetaryVariant.SUN.id);
        builder.define(DATA_STATE, STATE_CHARGING);
        builder.define(DATA_STATE_AGE, 0);
        builder.define(DATA_CURRENT_RADIUS, 0.75f);
        builder.define(DATA_MAX_RADIUS, 15.0f);
        builder.define(DATA_RING_COUNT, 0);
        builder.define(DATA_VISUAL_SEED, 1337);
        builder.define(DATA_DETONATION_PROGRESS, 0.0f);
        builder.define(DATA_TARGET_X, 0.0f);
        builder.define(DATA_TARGET_Y, 64.0f);
        builder.define(DATA_TARGET_Z, 0.0f);
        builder.define(DATA_GROUND_Y, 64.0f);
        builder.define(DATA_DETONATED_WAVE, 0);
        builder.define(DATA_SHATTER_PROGRESS, 0.0f);
        builder.define(DATA_OWNER_ID, -1);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float r = Math.max(this.getMaxRadius(), this.getCurrentRadius());
        float pad = Math.max(104.0f, r * 3.5f);
        return this.getBoundingBox().inflate(pad);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 380.0 * 380.0;
    }

    @Override
    public void tick() {
        super.tick();
        this.prevRadius = this.getCurrentRadius();
        this.prevDetonationProgress = this.getDetonationProgress();
        this.prevShatterProgress = this.getShatterProgress();

        if (this.level().isClientSide) {
            tickClientAoEAndParticles();
            // Run Vortex suction on client side too for buttery-smooth, rubberband-free local player movement!
            if (this.getVariant() == PlanetaryVariant.VORTEX && this.getState() == STATE_PERSISTING) {
                applyVortexSuction(false);
            }
            return;
        }

        int state = this.getState();
        int stateAge = this.getStateAge() + 1;
        this.setStateAge(stateAge);

        switch (state) {
            case STATE_CHARGING -> tickCharging(stateAge);
            case STATE_EXPANDING -> tickExpanding(stateAge);
            case STATE_ORBITING -> { /* Positioned by SolarSystemControllerEntity */ }
            case STATE_TRAVELING -> tickTraveling(stateAge);
            case STATE_DETONATING -> tickDetonating(stateAge);
            case STATE_PERSISTING -> tickPersisting(stateAge);
        }
    }

    private void tickCharging(int age) {
        PlanetaryVariant variant = this.getVariant();
        float t = Mth.clamp((float) age / variant.chargeTicks, 0.0f, 1.0f);
        this.setCurrentRadius(Mth.lerp(t, 0.75f, 1.8f));

        if (age == 1) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3.0f, 0.55f);
        }

        // Saturn visually clones & pulls nearby terrain blocks inward during charge (NO block destruction!)
        if (variant == PlanetaryVariant.SATURN && age % 3 == 0) {
            spawnVisualDebris(18.0, false, 0);
        }

        if (age >= variant.chargeTicks) {
            this.setState(STATE_EXPANDING);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0f, 0.5f);
        }
    }

    private void tickExpanding(int age) {
        PlanetaryVariant variant = this.getVariant();
        float t = Mth.clamp((float) age / variant.expandTicks, 0.0f, 1.0f);
        float eased = easeOutBack(t);
        this.setCurrentRadius(Mth.lerp(eased, 1.8f, this.getMaxRadius()));

        if (age >= variant.expandTicks) {
            this.setCurrentRadius(this.getMaxRadius());
            if (this.orbitAfterExpand) {
                this.orbitAfterExpand = false;
                this.setState(STATE_ORBITING);
            } else {
                this.launchToward(this.targetPos);
            }
        }
    }

    private void tickTraveling(int age) {
        float r = this.getCurrentRadius();
        Vec3 pos = this.position();
        Vec3 nextPos = pos.add(this.travelVelocity);
        PlanetaryVariant variant = this.getVariant();

        boolean hit = false;

        if (variant == PlanetaryVariant.SATURN || variant == PlanetaryVariant.FROST_GIANT) {
            // Saturn & Frost Giant travel cleanly to the exact target center so impact & patterns
            // match the ground AoE indicators 1-to-1 and stay planted dramatically at the epicenter!
            Vec3 landingCenter = new Vec3(this.getTargetX(), this.getGroundY() + r * 0.50, this.getTargetZ());
            double distToLanding = pos.distanceTo(landingCenter);
            double stepSpeed = variant.travelSpeed;
            if (distToLanding <= stepSpeed * 1.15 || age >= 320) {
                nextPos = landingCenter;
                hit = true;
            } else {
                Vec3 dir = landingCenter.subtract(pos).scale(1.0 / distToLanding);
                this.travelVelocity = dir.scale(stepSpeed);
                nextPos = pos.add(this.travelVelocity);
            }
            this.setPos(nextPos);
            if (hit) {
                beginDetonation();
            }
            return;
        }

        // 1. Living entity collision (excluding owner)
        AABB sweepBox = new AABB(pos, nextPos).inflate(r * 0.88);
        List<LivingEntity> entities = this.level().getEntitiesOfClass(LivingEntity.class, sweepBox, e ->
                e.isAlive() && !e.isSpectator()
                        && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID()))
                        && !(e instanceof Player p && p.isCreative()));
        for (LivingEntity living : entities) {
            if (living.getBoundingBox().inflate(r * 0.88).intersects(new AABB(pos, nextPos))) {
                hit = true;
                break;
            }
        }

        // 2. Swept solid-block collision at leading surface of sphere
        if (!hit) {
            Vec3 dir = this.travelVelocity.lengthSqr() > 1e-6 ? this.travelVelocity.normalize() : new Vec3(0, -1, 0);
            Vec3 leadStart = pos.add(dir.scale(Math.max(0.5, r * 0.65)));
            Vec3 leadEnd = nextPos.add(dir.scale(r * 0.94));
            BlockHitResult blockHit = this.level().clip(new ClipContext(
                    leadStart, leadEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                hit = true;
            }
        }

        // 3. Fallback if reached target ground or max flight time
        if (!hit && (nextPos.y - r * 0.9 <= this.getGroundY() || age >= 320)) {
            hit = true;
        }

        this.setPos(nextPos);

        if (hit) {
            beginDetonation();
        }
    }

    private void beginDetonation() {
        PlanetaryVariant variant = this.getVariant();
        double groundY;
        if (variant == PlanetaryVariant.SATURN || variant == PlanetaryVariant.FROST_GIANT) {
            // Keep Saturn & Frost Giant planted at the exact AoE center (targetX, groundY, targetZ)!
            groundY = this.getGroundY();
            this.setPos(this.getTargetX(), groundY + this.getMaxRadius() * 0.50, this.getTargetZ());
        } else {
            groundY = findGroundY(this.level(), this.getX(), this.getY(), this.getZ());
            this.entityData.set(DATA_GROUND_Y, (float) groundY);
        }

        this.setState(STATE_DETONATING);
        this.setDetonationProgress(0.0f);
        this.frostWaveIndex = 0;
        this.frostWaveCooldown = 0;
        this.frostShatterAge = -1;
        this.saturnRingsRemaining = 0;
        this.saturnSpawnTickCounter = 0;
        this.saturnLastRingDetonateTick = 0;

        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        switch (variant) {
            case SUN -> triggerSunSupernova(sl);
            case SATURN -> {
                this.setDetonatedWave(1);
                triggerSaturnCentralBlast(sl, groundY);
            }
            case FROST_GIANT -> triggerFrostImpact(sl, groundY);
            case VORTEX -> triggerVortexImpact(sl, groundY);
        }
    }

    private void tickDetonating(int age) {
        PlanetaryVariant variant = this.getVariant();
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        switch (variant) {
            case SUN -> {
                // Multi-stage supernova:
                // 0..14: Violent shrink/implosion from 15b -> 1.6b while turning pure white
                // 14: Blinding white screen flash + supernova damage
                // 14..36: Sphere violently explodes outward from 1.6b -> 28b
                // 36..58: Reaches explosion radius and smoothly fades out of existence
                int total = 58;
                float p = Mth.clamp((float) age / total, 0.0f, 1.0f);
                this.setDetonationProgress(p);
                if (age <= 14) {
                    float imp = age / 14.0f;
                    // Ease-in quadratic for violent collapse acceleration
                    float easedImp = imp * imp;
                    this.setCurrentRadius(Mth.lerp(easedImp, this.getMaxRadius(), 1.6f));
                } else {
                    if (age == 15) {
                        triggerSunSupernovaDamage(sl);
                    }
                    if (age <= 36) {
                        float exp = (age - 14) / 22.0f;
                        // Explosive ease-out cubic: rockets out violently to full doubled explosion radius (48b)
                        float inv = 1.0f - exp;
                        float easedExp = 1.0f - inv * inv * inv;
                        this.setCurrentRadius(Mth.lerp(easedExp, 1.6f, 48.0f));
                    } else {
                        // Gently drifts from 48b -> 52b while fading out of existence
                        float fade = (age - 36) / 22.0f;
                        this.setCurrentRadius(Mth.lerp(fade, 48.0f, 52.0f));
                    }
                }
                if (age >= total) {
                    this.discard();
                }
            }
            case SATURN -> {
                // Spawn random staggered ring explosions: (5..10) * Saturn's ring count,
                // random positions around impact, random radii 8..30, staggered variable fuses!
                this.setCurrentRadius(this.getMaxRadius());

                if (this.saturnRingsRemaining > 0) {
                    this.saturnSpawnTickCounter++;
                    // Spawn 1..2 rings every 2 ticks so indicators cascade cleanly across the arena
                    if (this.saturnSpawnTickCounter >= 2) {
                        this.saturnSpawnTickCounter = 0;
                        int batch = Math.min(this.saturnRingsRemaining, 1 + (this.saturnRingsRemaining > 12 ? 1 : 0));
                        for (int i = 0; i < batch; i++) {
                            int fuse = spawnRandomSaturnRingExplosion(sl);
                            int finishTick = age + fuse + SaturnRingExplosionEntity.BLAST_VISUAL_TICKS;
                            if (finishTick > this.saturnLastRingDetonateTick) {
                                this.saturnLastRingDetonateTick = finishTick;
                            }
                            this.saturnRingsRemaining--;
                        }
                    }
                }

                int shatterStart = Math.max(40, this.saturnLastRingDetonateTick + SATURN_POST_LAST_HOLD);
                int totalDuration = shatterStart + SATURN_SHATTER_TICKS;
                this.setDetonationProgress(Mth.clamp((float) age / totalDuration, 0.0f, 1.0f));

                // Stay planted at FULL SIZE until AFTER the very last random ring explosion finishes!
                if (this.saturnRingsRemaining <= 0 && age >= shatterStart) {
                    int sAge = age - shatterStart;
                    float sp = Mth.clamp((float) sAge / SATURN_SHATTER_TICKS, 0.0f, 1.0f);
                    this.setShatterProgress(sp);

                    if (sAge == 0) {
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.5f, 0.55f);
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3.5f, 0.5f);
                    } else if (sAge == 10) {
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4.5f, 0.5f);
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 4.5f, 0.65f);
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.2f, 0.85f);
                        NetworkHandler.sendBossImpactEffect(sl, this.position(), 24.0f, 80, 1.4f, 180);

                        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(), 2, 2.0, 2.0, 2.0, 0.0);
                        sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 45, 3.2, 3.2, 3.2, 0.35);
                        sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 40, 2.8, 2.8, 2.8, 0.25);
                        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY(), this.getZ(), 20, 2.5, 2.0, 2.5, 0.08);
                    }
                }

                if (this.saturnRingsRemaining <= 0 && age >= totalDuration) {
                    this.discard();
                }
            }
            case FROST_GIANT -> {
                // Stay planted at FULL SIZE at the impact site throughout all 3 star-pattern ice waves,
                // then shatter dramatically into 3D glacial crystal shards!
                this.setCurrentRadius(this.getMaxRadius());
                int waveTotal = PlanetaryIceWaveEntity.TOTAL_LIFETIME;

                if (this.frostShatterAge >= 0) {
                    float sp = Mth.clamp((float) this.frostShatterAge / FROST_SHATTER_TICKS, 0.0f, 1.0f);
                    this.setShatterProgress(sp);
                    if (this.frostShatterAge == 0) {
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.8f, 0.6f);
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3.2f, 0.5f);
                    } else if (this.frostShatterAge == 10) {
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4.8f, 0.45f);
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 4.5f, 0.7f);
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 3.8f, 0.55f);
                        NetworkHandler.sendBossImpactEffect(sl, this.position(), 24.0f, 80, 1.4f, 180);

                        sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY(), this.getZ(), 70, 3.8, 3.8, 3.8, 0.30);
                        sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 40, 3.0, 3.0, 3.0, 0.32);
                        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(), 32, 3.0, 2.5, 3.0, 0.16);
                    }
                    this.frostShatterAge++;
                    if (this.frostShatterAge >= FROST_SHATTER_TICKS) {
                        this.discard();
                        return;
                    }
                } else if (this.frostWaveIndex == 0 && age == 2) {
                    spawnFrostStarPattern(sl, 0, this.getGroundY());
                    this.setDetonatedWave(1);
                    this.frostWaveIndex = 1;
                    this.frostWaveCooldown = waveTotal;
                } else if (this.frostWaveIndex < 3) {
                    this.frostWaveCooldown--;
                    if (this.frostWaveCooldown <= 0) {
                        spawnFrostStarPattern(sl, this.frostWaveIndex, this.getGroundY());
                        this.setDetonatedWave(this.frostWaveIndex + 1);
                        this.frostWaveIndex++;
                        this.frostWaveCooldown = waveTotal;
                    }
                } else {
                    this.frostWaveCooldown--;
                    if (this.frostWaveCooldown <= 0) {
                        this.frostShatterAge = 0;
                    }
                }
                this.setDetonationProgress(Mth.clamp((float) age / (waveTotal * 3.0f + FROST_SHATTER_TICKS + 4.0f), 0.0f, 1.0f));
            }
            case VORTEX -> {
                // Smoothly anchor near ground and enter persistent pull state (NO magic circle!)
                double targetY = this.getGroundY() + 3.2;
                this.setPos(this.getX(), Mth.lerp(0.25, this.getY(), targetY), this.getZ());
                if (age >= 10) {
                    this.setState(STATE_PERSISTING);
                }
            }
        }
    }

    private void tickPersisting(int age) {
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        // Only VORTEX persists; final 30 ticks perform a dramatic Relativistic Collapse & Hawking Burst!
        int collapseStart = VORTEX_PERSIST_TICKS - 30;
        if (age < collapseStart) {
            this.setCurrentRadius(this.getMaxRadius());
            this.setShatterProgress(0.0f);
            // Authoritative server suction & core contact damage
            applyVortexSuction(true);

            // Spawn telegraphed, reactable debris blocks around the outer rim (aimed loosely across escape paths!)
            if (age % 8 == 0) {
                spawnVortexHazardDebris(sl);
            }
        } else {
            int cAge = age - collapseStart; // 0..30
            float sp = Mth.clamp((float) cAge / 30.0f, 0.0f, 1.0f);
            this.setShatterProgress(sp);

            if (cAge == 0) {
                // Critical gravitational instability charge sound
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 3.5f, 0.55f);
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 3.2f, 0.50f);
            }

            if (cAge < 15) {
                // Stage 1 (0..14): Violently compress inward while suction surges briefly
                float imp = cAge / 15.0f;
                this.setCurrentRadius(Mth.lerp(imp * imp, this.getMaxRadius(), 1.05f));
                applyVortexSuction(true);
            } else {
                // Stage 2 (15..30): Hawking flash detonation & expanding relativistic shockwave!
                if (cAge == 15) {
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.5f, 0.42f);
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.5f, 0.65f);
                    NetworkHandler.sendBossImpactEffect(sl, this.position(), 36.0f, 140, 2.2f, 300);

                    sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(), 2, 1.8, 1.8, 1.8, 0.0);
                    sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 55, 2.5, 2.5, 2.5, 0.42);
                    sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 45, 2.2, 2.2, 2.2, 0.30);
                    sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY(), this.getZ(), 24, 2.5, 1.8, 2.5, 0.14);

                    // Hawking collapse shockwave burst damage
                    double burstR = 16.0;
                    List<LivingEntity> burstVictims = sl.getEntitiesOfClass(LivingEntity.class,
                            this.getBoundingBox().inflate(burstR));
                    for (LivingEntity victim : burstVictims) {
                        if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
                        if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
                        double d = Math.hypot(victim.getX() - this.getX(), victim.getZ() - this.getZ());
                        if (d <= burstR && Math.abs(victim.getY() - this.getGroundY()) <= 12.0) {
                            victim.invulnerableTime = 0;
                            victim.hurt(ModDamageTypes.getSingularityDamage(sl, this), 12.0f);
                            Vec3 push = new Vec3(victim.getX() - this.getX(), 0.0, victim.getZ() - this.getZ());
                            if (push.lengthSqr() > 1e-4) {
                                push = push.normalize().scale(1.1);
                                victim.setDeltaMovement(victim.getDeltaMovement().add(push.x, 0.45, push.z));
                                victim.hurtMarked = true;
                            }
                        }
                    }
                }
                float evap = (cAge - 15) / 15.0f;
                this.setCurrentRadius(Math.max(0.18f, Mth.lerp(evap, 1.05f, 0.18f)));
            }
        }

        if (age >= VORTEX_PERSIST_TICKS) {
            this.discard();
        }
    }

    /**
     * Runs identically on BOTH client and server for smooth, rubberband-free gravitational pull
     * across the entire 32-block radius.
     * <p>
     * Tuned against Minecraft ground physics (sprint accel ~0.127 b/t, walk accel ~0.098 b/t):
     * pulls at {@code 0.068} b/t near the outer rim ramping up to {@code 0.112} b/t near the event horizon —
     * strong enough to visibly drag you from 30 blocks away, yet outrunnable if you sprint!
     */
    private void applyVortexSuction(boolean isServer) {
        double pullRadius = VORTEX_PULL_RADIUS;
        List<Entity> nearby = this.level().getEntities(this, this.getBoundingBox().inflate(pullRadius));
        for (Entity e : nearby) {
            if (e == this || e instanceof PlanetaryEntity || e instanceof SolarSystemControllerEntity) continue;
            if (e instanceof PlanetaryDebrisEntity) continue;
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            int syncedOwnerId = this.entityData.get(DATA_OWNER_ID);
            if (syncedOwnerId >= 0 && e.getId() == syncedOwnerId) continue;
            if (this.ownerUuid != null && this.ownerUuid.equals(e.getUUID())) continue;

            // On client, only simulate suction on the local player (server handles non-player entities)
            if (!isServer && !(e instanceof Player p && p.isLocalPlayer())) continue;

            double dx = this.getX() - e.getX();
            double dy = (this.getGroundY() + 1.4) - e.getY();
            double dz = this.getZ() - e.getZ();
            double horizDistSq = dx * dx + dz * dz;
            double dist = Math.sqrt(horizDistSq + dy * dy);
            if (dist < 0.4 || dist > pullRadius) continue;

            // Gentle curve across the full 32-block distance so suction is unmistakably felt everywhere!
            double t = 1.0 - (dist / pullRadius); // 0 at 32b -> 1 at center
            double kbResist = (e instanceof LivingEntity living)
                    ? living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0.0;

            double horizPull = Mth.lerp(Math.pow(t, 0.75), 0.065, 0.112) * (1.0 - kbResist * 0.35);
            double horizDist = Math.sqrt(horizDistSq);
            if (horizDist > 0.25) {
                double nx = dx / horizDist;
                double nz = dz / horizDist;
                double vertPull = (dist < 7.0) ? Mth.clamp(dy * 0.025, -0.02, 0.04) : 0.0;

                // On server, don't fight local player prediction with hurtMarked spam every tick
                if (!isServer || !(e instanceof Player)) {
                    e.setDeltaMovement(e.getDeltaMovement().add(nx * horizPull, vertPull, nz * horizPull));
                    e.hasImpulse = true;
                }
            }

            // Constant armor/Prot-piercing damage while trapped inside the Vortex core
            double coreDamageRadius = Math.max(this.getCurrentRadius() * 1.45, 7.2);
            if (isServer && e instanceof LivingEntity living
                    && horizDist <= coreDamageRadius
                    && Math.abs(dy) <= 8.0
                    && this.tickCount % 10 == 0) {
                living.invulnerableTime = 0;
                float coreDmg = (this.getShatterProgress() > 0.0f) ? 5.0f : 4.0f;
                living.hurt(ModDamageTypes.getSingularityDamage(this.level(), this), coreDmg);
            }
        }
    }

    /**
     * Spawns telegraphed knockback debris blocks around the Vortex's outer rim (zero block destruction).
     * 60% of the time targets the angular sector behind a nearby survival player so the player actually
     * has to watch for rising blocks and dodge them while sprinting away!
     */
    private void spawnVortexHazardDebris(ServerLevel sl) {
        int active = sl.getEntitiesOfClass(PlanetaryDebrisEntity.class,
                this.getBoundingBox().inflate(VORTEX_PULL_RADIUS + 8.0)).size();
        if (active >= MAX_ACTIVE_DEBRIS) return;

        double angle = this.random.nextDouble() * 2.0 * Math.PI;
        double dist = 18.0 + this.random.nextDouble() * 62.0;

        // Bias 65% of spawns into a dodgeable cone behind a nearby survival player so blocks cross their path
        if (this.random.nextFloat() < 0.65f) {
            List<Player> targets = sl.getEntitiesOfClass(Player.class,
                    this.getBoundingBox().inflate(VORTEX_PULL_RADIUS),
                    p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                            && (this.ownerUuid == null || !this.ownerUuid.equals(p.getUUID())));
            if (!targets.isEmpty()) {
                Player target = targets.get(this.random.nextInt(targets.size()));
                double playerAngle = Math.atan2(target.getZ() - this.getZ(), target.getX() - this.getX());
                double playerDist = Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ());
                // Spread slightly (+/- 18 degrees) so it's a fair, readable hazard behind the player
                angle = playerAngle + (this.random.nextDouble() - 0.5) * 0.62;
                dist = Mth.clamp(playerDist + 7.5 + this.random.nextDouble() * 6.5, 11.0, 90.0);
            }
        }

        double sx = this.getX() + Math.cos(angle) * dist;
        double sz = this.getZ() + Math.sin(angle) * dist;
        double groundY = findGroundY(sl, sx, this.getGroundY() + 2.0, sz);

        BlockPos samplePos = BlockPos.containing(sx, groundY - 0.5, sz);
        BlockState state = sl.getBlockState(samplePos);
        if (state.isAir() || !state.isSolidRender(sl, samplePos)) {
            state = Blocks.DEEPSLATE.defaultBlockState();
        }

        PlanetaryDebrisEntity debris = new PlanetaryDebrisEntity(
                sl, sx, groundY + 0.4, sz,
                state, this.getId(), true, 16, this.ownerUuid);
        sl.addFreshEntity(debris);
    }

    // -------------------------------------------------------------------------
    // Detonation Helpers (Zero Block Destruction)
    // -------------------------------------------------------------------------

    private void triggerSunSupernova(ServerLevel sl) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 4.0f, 0.55f);
    }

    private void triggerSunSupernovaDamage(ServerLevel sl) {
        float blastRadius = 48.0f; // Doubled supernova blast radius!
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5.0f, 0.35f);
        NetworkHandler.sendBossImpactEffect(sl, this.position(), 88.0f, 180, 3.2f, 440);

        double cx = this.getX();
        double cz = this.getZ();
        double groundY = this.getGroundY();
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class,
                new AABB(cx - blastRadius - 2, groundY - 12, cz - blastRadius - 2,
                         cx + blastRadius + 2, this.getY() + blastRadius, cz + blastRadius + 2));
        for (LivingEntity victim : victims) {
            if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            // Use horizontal distance to ground detonation center so elevated sphere height (~14b) never neuters damage
            double horizDist = Math.hypot(victim.getX() - cx, victim.getZ() - cz);
            double vertDist = Math.abs(victim.getY() - groundY);
            if (horizDist <= blastRadius && vertDist <= 38.0) {
                float falloff = Mth.clamp(1.0f - (float) (horizDist / blastRadius), 0.0f, 1.0f);
                // Very dangerous supernova explosion (40 HP at ground zero -> 14 HP at rim), piercing armor/Prot/Fire Res
                float damage = 14.0f + 26.0f * falloff;
                victim.invulnerableTime = 0;
                victim.hurt(ModDamageTypes.getSingularityDamage(sl, this), damage);
                victim.igniteForSeconds(8);
                Vec3 push = new Vec3(victim.getX() - cx, 0.0, victim.getZ() - cz);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize().scale(2.1 * Math.max(0.35f, falloff));
                    victim.setDeltaMovement(victim.getDeltaMovement().add(push.x, 0.75 * Math.max(0.35f, falloff), push.z));
                    victim.hurtMarked = true;
                }
            }
        }
    }

    private void triggerSaturnCentralBlast(ServerLevel sl, double groundY) {
        double cx = this.getTargetX();
        double cz = this.getTargetZ();
        this.level().playSound(null, cx, groundY, cz,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.8f, 0.7f);
        NetworkHandler.sendBossImpactEffect(sl, new Vec3(cx, groundY, cz), 24.0f, 100, 1.6f, 220);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx, groundY + 0.8, cz, 2, 1.5, 0.5, 1.5, 0.0);
        damageRingBand(sl, cx, cz, 0.0f, SATURN_CENTER_RADIUS, groundY, 10.0f);

        // Queue (5..10) * Saturn's ring count random staggered ring explosions!
        int belts = Math.max(1, this.getRingCount());
        int baseCount = 5 + this.random.nextInt(6); // 5..10
        this.saturnRingsRemaining = baseCount * belts;
        this.saturnSpawnTickCounter = 2; // spawn first batch immediately on next tick
        this.saturnLastRingDetonateTick = 0;
    }

    /**
     * Spawns one Saturn ring explosion at a random position around the impact arena
     * with a random outer radius in [8..30] blocks and a variable fuse in [24..90] ticks.
     */
    private int spawnRandomSaturnRingExplosion(ServerLevel sl) {
        double angle = this.random.nextDouble() * 2.0 * Math.PI;
        double offsetDist = this.random.nextDouble() * 32.0;
        double rx = this.getTargetX() + Math.cos(angle) * offsetDist;
        double rz = this.getTargetZ() + Math.sin(angle) * offsetDist;
        double groundY = findGroundY(sl, rx, this.getGroundY() + 4.0, rz);

        // Random radius strictly between 8 and 30 blocks!
        float outerR = 8.0f + this.random.nextFloat() * 22.0f;
        float ringWidth = Mth.clamp(outerR * 0.22f, 3.0f, 5.25f);
        float innerR = Math.max(2.5f, outerR - ringWidth);

        // Varying detonation timers so some blow up quickly (~1.2s) and others take much longer (~4.5s)
        int fuseTicks = 24 + this.random.nextInt(67); // 24..90 ticks

        SaturnRingExplosionEntity ring = new SaturnRingExplosionEntity(
                sl, rx, groundY, rz, innerR, outerR, fuseTicks, this.ownerUuid);
        sl.addFreshEntity(ring);
        return fuseTicks;
    }

    private void triggerSaturnRingExplosion(ServerLevel sl, float innerR, float outerR, double groundY) {
        double cx = this.getTargetX();
        double cz = this.getTargetZ();
        float midR = (innerR + outerR) * 0.5f;
        this.level().playSound(null, cx, groundY, cz,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.2f, 0.82f);

        // Dense explosions spanning the exact [innerR..outerR] band matching the AoE donut 1-to-1
        int points = Math.max(24, (int) (midR * 2.6f));
        for (int i = 0; i < points; i++) {
            double angle = (2.0 * Math.PI * i) / points;
            // Alternate inner-mid and outer-mid so the entire donut width visibly detonates
            double rad = (i % 2 == 0) ? (innerR + 0.85) : (outerR - 0.85);
            double px = cx + Math.cos(angle) * rad;
            double pz = cz + Math.sin(angle) * rad;
            sl.sendParticles(ParticleTypes.EXPLOSION, px, groundY + 0.7, pz, 1, 0.35, 0.45, 0.35, 0.0);
            sl.sendParticles(ParticleTypes.FLAME, px, groundY + 0.5, pz, 3, 0.45, 0.35, 0.45, 0.06);
            if (i % 2 == 0) {
                sl.sendParticles(ParticleTypes.END_ROD, px, groundY + 0.9, pz, 2, 0.3, 0.6, 0.3, 0.08);
            }
        }

        damageRingBand(sl, cx, cz, innerR, outerR, groundY, 11.0f);
    }

    private void damageRingBand(ServerLevel sl, double cx, double cz, float innerR, float outerR, double groundY, float damage) {
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class,
                new AABB(cx - outerR - 3, groundY - 6, cz - outerR - 3,
                         cx + outerR + 3, groundY + 12, cz + outerR + 3));
        for (LivingEntity victim : victims) {
            if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double dx = victim.getX() - cx;
            double dz = victim.getZ() - cz;
            double horizDist = Math.sqrt(dx * dx + dz * dz);
            double halfW = victim.getBbWidth() * 0.5;
            if (horizDist + halfW >= innerR && horizDist - halfW <= outerR) {
                if (victim.invulnerableTime <= 14) {
                    victim.invulnerableTime = 0;
                }
                victim.hurt(ModDamageTypes.getSingularityDamage(sl, this), damage);
                Vec3 push = new Vec3(dx, 0, dz);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize().scale(0.9);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(push.x, 0.45, push.z));
                    victim.hurtMarked = true;
                }
            }
        }
    }

    private void triggerFrostImpact(ServerLevel sl, double groundY) {
        double cx = this.getTargetX();
        double cz = this.getTargetZ();
        this.level().playSound(null, cx, groundY, cz,
                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3.8f, 0.55f);
        this.level().playSound(null, cx, groundY, cz,
                SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 3.2f, 0.6f);
        // No-knockback shockwave ring on the ground
        NetworkHandler.sendElementalCircle(
                sl, new Vec3(cx, groundY + 0.25, cz), new Vec3(0, 1, 0),
                ElementalMagicCircleType.WATER, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                16.0f, 18, 4);

        // Deal strong glacial burst damage inside the 19.5-block impact zone (zero knockback!)
        float impactRadius = 19.5f;
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class,
                new AABB(cx - impactRadius - 2, groundY - 8, cz - impactRadius - 2,
                         cx + impactRadius + 2, groundY + 14, cz + impactRadius + 2));
        for (LivingEntity victim : victims) {
            if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double dx = victim.getX() - cx;
            double dz = victim.getZ() - cz;
            if (dx * dx + dz * dz <= impactRadius * impactRadius) {
                victim.invulnerableTime = 0;
                victim.hurt(ModDamageTypes.getSingularityDamage(sl, this), 16.0f);
                victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 100, victim.getTicksFrozen() + 120));
            }
        }
    }

    private void spawnFrostStarPattern(ServerLevel sl, int patternIndex, double groundY) {
        int points = switch (patternIndex) {
            case 0 -> 5;
            case 1 -> 6;
            default -> 8;
        };
        float angleOffset = switch (patternIndex) {
            case 0 -> 0.0f;
            case 1 -> (float) (Math.PI / 6.0);
            default -> (float) (Math.PI / 8.0);
        };

        this.level().playSound(null, this.getX(), groundY, this.getZ(),
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 3.2f, 0.7f + patternIndex * 0.12f);

        NetworkHandler.sendElementalCircle(
                sl, new Vec3(this.getX(), groundY + 0.25, this.getZ()), new Vec3(0, 1, 0),
                ElementalMagicCircleType.WATER, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                42.0f + patternIndex * 12.0f, 20, 4);

        for (int i = 0; i < points; i++) {
            float yaw = angleOffset + (float) (2.0 * Math.PI * i / points);
            float maxWidth = 26.0f + this.random.nextFloat() * 10.0f; // Proportional huge ice cliff width at 90b range
            PlanetaryIceWaveEntity wave = new PlanetaryIceWaveEntity(
                    sl, this.getX(), groundY, this.getZ(), yaw, maxWidth, this.ownerUuid);
            sl.addFreshEntity(wave);
        }
    }

    private void triggerVortexImpact(ServerLevel sl, double groundY) {
        // NO magic circle! Clean dark explosion sound & impact shake + initial core impact hit.
        this.level().playSound(null, this.getX(), groundY, this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.5f, 0.4f);
        NetworkHandler.sendBossImpactEffect(sl, new Vec3(this.getX(), groundY + 2.0, this.getZ()), 30.0f, 110, 1.8f, 260);

        double impactR = 14.0;
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class,
                new AABB(this.getX() - impactR - 1, groundY - 6, this.getZ() - impactR - 1,
                         this.getX() + impactR + 1, groundY + 12, this.getZ() + impactR + 1));
        for (LivingEntity victim : victims) {
            if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double d = Math.hypot(victim.getX() - this.getX(), victim.getZ() - this.getZ());
            if (d <= impactR) {
                victim.invulnerableTime = 0;
                victim.hurt(ModDamageTypes.getSingularityDamage(sl, this), 10.0f);
            }
        }
    }

    /**
     * Clones a nearby solid ground block into a flying {@link PlanetaryDebrisEntity}
     * WITHOUT destroying any blocks in any dimension.
     */
    private void spawnVisualDebris(double maxDist, boolean knockbackPlayers, int telegraphTicks) {
        if (!(this.level() instanceof ServerLevel sl)) return;

        int active = sl.getEntitiesOfClass(PlanetaryDebrisEntity.class,
                this.getBoundingBox().inflate(maxDist + 8.0)).size();
        if (active >= MAX_ACTIVE_DEBRIS) return;

        double minDist = knockbackPlayers ? 17.0 : 6.0;
        double angle = this.random.nextDouble() * 2.0 * Math.PI;
        double dist = minDist + this.random.nextDouble() * Math.max(2.0, maxDist - minDist);
        double sx = this.getX() + Math.cos(angle) * dist;
        double sz = this.getZ() + Math.sin(angle) * dist;
        double groundY = findGroundY(sl, sx, this.getGroundY() + 2.0, sz);

        BlockPos samplePos = BlockPos.containing(sx, groundY - 0.5, sz);
        BlockState state = sl.getBlockState(samplePos);
        if (state.isAir() || !state.isSolidRender(sl, samplePos)) {
            state = Blocks.DEEPSLATE.defaultBlockState();
        }

        PlanetaryDebrisEntity debris = new PlanetaryDebrisEntity(
                sl, sx, groundY + 0.5, sz,
                state, this.getId(), knockbackPlayers, telegraphTicks, this.ownerUuid);
        sl.addFreshEntity(debris);
    }

    // -------------------------------------------------------------------------
    // Client-Side AoE Indicators & Ambient Particles
    // -------------------------------------------------------------------------

    private void tickClientAoEAndParticles() {
        int state = this.getState();
        PlanetaryVariant variant = this.getVariant();

        // Spawn ground AoE indicators once when planet begins traveling (or charging if standalone cast, not Solar System orbit)
        boolean readyForImpactAoE = (state == STATE_TRAVELING)
                || (!this.orbitAfterExpand && (state == STATE_CHARGING || state == STATE_EXPANDING)
                        && (this.getTargetX() != 0.0f || this.getTargetZ() != 0.0f));
        if (!this.clientSpawnedImpactAoE && readyForImpactAoE) {
            this.clientSpawnedImpactAoE = true;
            BlockPos groundTarget = BlockPos.containing(this.getTargetX(), this.getTargetY(), this.getTargetZ());

            switch (variant) {
                case SUN -> AoEIndicatorClientState.addCircleIndicator(
                        getAoEUuid(0), groundTarget, 48.0f, 600, 0x99FF4500);
                case SATURN -> AoEIndicatorClientState.addCircleIndicator(
                        getAoEUuid(0), groundTarget, SATURN_CENTER_RADIUS, 600, 0x99FFB300);
                case FROST_GIANT -> AoEIndicatorClientState.addCircleIndicator(
                        getAoEUuid(0), groundTarget, 19.5f, 400, 0x994FC3F7);
                case VORTEX -> AoEIndicatorClientState.addCircleIndicator(
                        getAoEUuid(0), groundTarget, 19.5f, 400, 0x999C27B0);
            }
        }

        // Remove AoE indicators on the EXACT tick each detonation fires!
        if (variant == PlanetaryVariant.SATURN) {
            int wave = this.getDetonatedWave();
            while (this.clientLastSeenWave < wave) {
                this.clientLastSeenWave++;
                if (this.clientLastSeenWave >= 1 && this.clientLastSeenWave < this.clientWaveStartTick.length) {
                    this.clientWaveStartTick[this.clientLastSeenWave] = this.tickCount;
                }
                AoEIndicatorClientState.removeIndicator(getAoEUuid(this.clientLastSeenWave - 1));
            }
        } else if (variant == PlanetaryVariant.FROST_GIANT) {
            int wave = this.getDetonatedWave();
            while (this.clientLastSeenWave < wave) {
                this.clientLastSeenWave++;
                if (this.clientLastSeenWave >= 1 && this.clientLastSeenWave < this.clientWaveStartTick.length) {
                    this.clientWaveStartTick[this.clientLastSeenWave] = this.tickCount;
                }
            }
            if (state == STATE_DETONATING) {
                AoEIndicatorClientState.removeIndicator(getAoEUuid(0));
            }
        } else if (state == STATE_DETONATING) {
            if (variant != PlanetaryVariant.SUN || this.getDetonationProgress() >= 0.24f) {
                AoEIndicatorClientState.removeIndicator(getAoEUuid(0));
            }
        }

        // Trigger blinding white screen flash on client right at Sun supernova critical collapse (p >= 0.24)
        if (variant == PlanetaryVariant.SUN && state == STATE_DETONATING
                && !this.clientTriggeredSupernovaFlash && this.getDetonationProgress() >= 0.24f) {
            this.clientTriggeredSupernovaFlash = true;
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player != null) {
                double dist = mc.player.distanceTo(this);
                float intensity = Mth.clamp((float) (1.15 - dist / 140.0), 0.25f, 0.96f);
                net.ganyusbathwater.oririmod.client.render.planetary.SupernovaFlashState.trigger(950L, intensity);
            }
        }

        // Lightweight client particles
        float r = this.getCurrentRadius();
        if (state == STATE_CHARGING) {
            int count = (variant == PlanetaryVariant.SUN || variant == PlanetaryVariant.FROST_GIANT) ? 6 : 4;
            for (int i = 0; i < count; i++) {
                double theta = this.random.nextDouble() * 2.0 * Math.PI;
                double phi = Math.acos(2.0 * this.random.nextDouble() - 1.0);
                double dist = 5.0 + this.random.nextDouble() * 9.0;
                double px = this.getX() + dist * Math.sin(phi) * Math.cos(theta);
                double py = this.getY() + dist * Math.sin(phi) * Math.sin(theta);
                double pz = this.getZ() + dist * Math.cos(phi);
                double vx = (this.getX() - px) * 0.16;
                double vy = (this.getY() - py) * 0.16;
                double vz = (this.getZ() - pz) * 0.16;

                var particle = switch (variant) {
                    case SUN -> (this.random.nextBoolean() ? ParticleTypes.FLAME : ParticleTypes.LAVA);
                    case SATURN -> ParticleTypes.END_ROD;
                    case FROST_GIANT -> ParticleTypes.SNOWFLAKE;
                    case VORTEX -> ParticleTypes.PORTAL;
                };
                this.level().addParticle(particle, px, py, pz, vx, vy, vz);
            }
        } else if (state == STATE_PERSISTING && variant == PlanetaryVariant.VORTEX) {
            // Curved orbital-spiral suction particles plunging into the Singularity across the tripled 96b radius!
            for (int i = 0; i < 12; i++) {
                double angle = this.random.nextDouble() * 2.0 * Math.PI;
                double dist = r + 4.0 + this.random.nextDouble() * 68.0;
                double c = Math.cos(angle), s = Math.sin(angle);
                double px = this.getX() + c * dist;
                double py = this.getGroundY() + 0.3 + this.random.nextDouble() * 5.5;
                double pz = this.getZ() + s * dist;
                // Combine inward pull with strong tangential swirl so particles spiral organically!
                double norm = Mth.clamp(1.0 - dist / 96.0, 0.0, 1.0);
                double inwardSpeed = 0.16 + norm * 0.22;
                double swirlSpeed = 0.14 + norm * 0.18;
                double vx = -c * inwardSpeed - s * swirlSpeed;
                double vz = -s * inwardSpeed + c * swirlSpeed;
                double vy = (this.getY() - py) * 0.09;

                var pt = switch (i % 4) {
                    case 0 -> ParticleTypes.LARGE_SMOKE;
                    case 1 -> ParticleTypes.SQUID_INK;
                    case 2 -> ParticleTypes.FLAME;
                    default -> ParticleTypes.ASH;
                };
                this.level().addParticle(pt, px, py, pz, vx, vy, vz);
            }
        } else if (state == STATE_TRAVELING && this.tickCount % 2 == 0) {
            // Subtle outward-drifting ground dust wisps pushed away right before crash
            double clearance = this.getY() - r - this.getGroundY();
            double maxLead = Math.max(24.0, r * 2.2);
            if (clearance < maxLead && clearance > -r) {
                double intensity = Mth.clamp(1.0 - (clearance / maxLead), 0.0, 1.0);
                int count = 2 + (int) (intensity * 3.0);
                for (int i = 0; i < count; i++) {
                    double angle = this.random.nextDouble() * 2.0 * Math.PI;
                    double dist = 2.0 + this.random.nextDouble() * Math.max(6.0, r * 0.75);
                    double gx = this.getTargetX() + Math.cos(angle) * dist;
                    double gz = this.getTargetZ() + Math.sin(angle) * dist;
                    double speed = 0.22 + intensity * 0.36;
                    this.level().addParticle(ParticleTypes.CLOUD,
                            gx, this.getGroundY() + 0.25, gz,
                            Math.cos(angle) * speed, 0.03 + intensity * 0.05, Math.sin(angle) * speed);
                }
            }
        }
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1.0f;
        float x = t - 1.0f;
        return 1.0f + c3 * x * x * x + c1 * x * x;
    }

    // -------------------------------------------------------------------------
    // Accessors & Persistence
    // -------------------------------------------------------------------------

    public PlanetaryVariant getVariant() { return PlanetaryVariant.byId(this.entityData.get(DATA_VARIANT)); }
    public void setVariant(PlanetaryVariant variant) { this.entityData.set(DATA_VARIANT, variant.id); }

    public int getState() { return this.entityData.get(DATA_STATE); }
    public void setState(int state) {
        this.entityData.set(DATA_STATE, state);
        this.entityData.set(DATA_STATE_AGE, 0);
    }

    public int getStateAge() { return this.entityData.get(DATA_STATE_AGE); }
    public void setStateAge(int age) { this.entityData.set(DATA_STATE_AGE, age); }

    public float getCurrentRadius() { return this.entityData.get(DATA_CURRENT_RADIUS); }
    public void setCurrentRadius(float r) { this.entityData.set(DATA_CURRENT_RADIUS, r); }
    public float getInterpolatedRadius(float partialTick) { return Mth.lerp(partialTick, this.prevRadius, this.getCurrentRadius()); }

    public float getMaxRadius() { return this.entityData.get(DATA_MAX_RADIUS); }
    public void setMaxRadius(float r) { this.entityData.set(DATA_MAX_RADIUS, r); }

    public int getRingCount() { return this.entityData.get(DATA_RING_COUNT); }
    public void setRingCount(int rings) { this.entityData.set(DATA_RING_COUNT, Mth.clamp(rings, 0, 3)); }

    public int getVisualSeed() { return this.entityData.get(DATA_VISUAL_SEED); }

    public float getDetonationProgress() { return this.entityData.get(DATA_DETONATION_PROGRESS); }
    public void setDetonationProgress(float p) { this.entityData.set(DATA_DETONATION_PROGRESS, p); }
    public float getInterpolatedDetonationProgress(float partialTick) { return Mth.lerp(partialTick, this.prevDetonationProgress, this.getDetonationProgress()); }

    public float getTargetX() { return this.entityData.get(DATA_TARGET_X); }
    public float getTargetY() { return this.entityData.get(DATA_TARGET_Y); }
    public float getTargetZ() { return this.entityData.get(DATA_TARGET_Z); }
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (this.level().isClientSide) {
            for (int i = 0; i <= 4; i++) {
                AoEIndicatorClientState.removeIndicator(getAoEUuid(i));
            }
        }
    }

    private UUID getAoEUuid(int slot) {
        UUID base = this.getUUID();
        return new UUID(base.getMostSignificantBits(), base.getLeastSignificantBits() ^ (0x9E3779B97F4A7C15L * (slot + 1)));
    }

    public int getDetonatedWave() { return this.entityData.get(DATA_DETONATED_WAVE); }
    public void setDetonatedWave(int wave) { this.entityData.set(DATA_DETONATED_WAVE, wave); }

    public float getShatterProgress() { return this.entityData.get(DATA_SHATTER_PROGRESS); }
    public void setShatterProgress(float p) { this.entityData.set(DATA_SHATTER_PROGRESS, p); }
    public float getInterpolatedShatterProgress(float partialTick) { return Mth.lerp(partialTick, this.prevShatterProgress, this.getShatterProgress()); }

    /** Client-only: returns ticks elapsed since wave {@code waveIndex} (1=center, 2..4=rings) detonated, or -1 if not yet. */
    public float getClientWaveAge(int waveIndex, float partialTick) {
        if (waveIndex < 1 || waveIndex >= this.clientWaveStartTick.length) return -1.0f;
        if (this.clientLastSeenWave < waveIndex) return -1.0f;
        return (this.tickCount - this.clientWaveStartTick[waveIndex]) + partialTick;
    }

    public float getGroundY() { return this.entityData.get(DATA_GROUND_Y); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.setVariant(PlanetaryVariant.byId(tag.getInt("Variant")));
        this.setState(tag.getInt("State"));
        this.setStateAge(tag.getInt("StateAge"));
        this.setCurrentRadius(tag.getFloat("CurRadius"));
        this.setMaxRadius(tag.getFloat("MaxRadius"));
        this.setRingCount(tag.getInt("RingCount"));
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        this.targetPos = new Vec3(tag.getDouble("Tx"), tag.getDouble("Ty"), tag.getDouble("Tz"));
        this.travelVelocity = new Vec3(tag.getDouble("Vx"), tag.getDouble("Vy"), tag.getDouble("Vz"));
        this.entityData.set(DATA_GROUND_Y, tag.getFloat("GroundY"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Variant", this.getVariant().id);
        tag.putInt("State", this.getState());
        tag.putInt("StateAge", this.getStateAge());
        tag.putFloat("CurRadius", this.getCurrentRadius());
        tag.putFloat("MaxRadius", this.getMaxRadius());
        tag.putInt("RingCount", this.getRingCount());
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        tag.putDouble("Tx", this.targetPos.x);
        tag.putDouble("Ty", this.targetPos.y);
        tag.putDouble("Tz", this.targetPos.z);
        tag.putDouble("Vx", this.travelVelocity.x);
        tag.putDouble("Vy", this.travelVelocity.y);
        tag.putDouble("Vz", this.travelVelocity.z);
        tag.putFloat("GroundY", this.getGroundY());
    }
}
