package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState;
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

    // Saturn ring band geometry (5.0 blocks of safe survival space between every ring!)
    public static final float SATURN_CENTER_RADIUS = 5.5f;
    public static final float SATURN_SAFE_GAP = 5.0f;
    public static final float SATURN_RING_WIDTH = 3.5f;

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

    @Nullable
    private UUID ownerUuid;
    private Vec3 targetPos = Vec3.ZERO;
    private Vec3 travelVelocity = Vec3.ZERO;

    // Frost Giant 3-wave state
    private int frostWaveIndex = 0;
    private int frostWaveCooldown = 0;

    // Saturn ring detonation state
    private int saturnRingWave = 0;
    private int saturnRingTimer = 0;

    // Vortex persistence state
    private static final int VORTEX_PERSIST_TICKS = 160;
    private static final int MAX_ACTIVE_DEBRIS = 14;

    // Client-side interpolation & AoE indicator flags
    private float prevRadius = 0.6f;
    private float prevDetonationProgress = 0.0f;
    private boolean clientSpawnedImpactAoE = false;
    private boolean clientTriggeredSupernovaFlash = false;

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
        this.setCurrentRadius(variant.fullRadius);
        this.prevRadius = variant.fullRadius;
        this.ownerUuid = owner != null ? owner.getUUID() : null;
        if (variant == PlanetaryVariant.SATURN) {
            this.setRingCount(1 + this.level().random.nextInt(3));
        } else {
            this.setRingCount(0);
        }
        this.setState(STATE_ORBITING);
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
        this.targetPos = target;
        double groundY = findGroundY(this.level(), target.x, target.y, target.z);
        this.entityData.set(DATA_TARGET_X, (float) target.x);
        this.entityData.set(DATA_TARGET_Y, (float) groundY);
        this.entityData.set(DATA_TARGET_Z, (float) target.z);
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
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float r = Math.max(this.getMaxRadius(), this.getCurrentRadius());
        float pad = Math.max(42.0f, r * 3.5f);
        return this.getBoundingBox().inflate(pad);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 320.0 * 320.0;
    }

    @Override
    public void tick() {
        super.tick();
        this.prevRadius = this.getCurrentRadius();
        this.prevDetonationProgress = this.getDetonationProgress();

        if (this.level().isClientSide) {
            tickClientAoEAndParticles();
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
            this.launchToward(this.targetPos);
        }
    }

    private void tickTraveling(int age) {
        float r = this.getCurrentRadius();
        Vec3 pos = this.position();
        Vec3 nextPos = pos.add(this.travelVelocity);

        boolean hit = false;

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
        // Snap ground Y right at actual impact spot so rings/ice cliffs sit cleanly on the ground!
        double groundY = findGroundY(this.level(), this.getX(), this.getY(), this.getZ());
        this.entityData.set(DATA_GROUND_Y, (float) groundY);

        this.setState(STATE_DETONATING);
        this.setDetonationProgress(0.0f);
        this.frostWaveIndex = 0;
        this.frostWaveCooldown = 0;
        this.saturnRingWave = 0;
        this.saturnRingTimer = 0;

        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        switch (variant) {
            case SUN -> triggerSunSupernova(sl);
            case SATURN -> triggerSaturnCentralBlast(sl, groundY);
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
                        // Explosive ease-out cubic: rockets out violently to full explosion radius (28b)
                        float inv = 1.0f - exp;
                        float easedExp = 1.0f - inv * inv * inv;
                        this.setCurrentRadius(Mth.lerp(easedExp, 1.6f, 28.0f));
                    } else {
                        // Gently drifts from 28b -> 30b while fading out of existence
                        float fade = (age - 36) / 22.0f;
                        this.setCurrentRadius(Mth.lerp(fade, 28.0f, 30.0f));
                    }
                }
                if (age >= total) {
                    this.discard();
                }
            }
            case SATURN -> {
                int belts = Math.max(1, this.getRingCount());
                int totalDuration = 18 + belts * 18 + 16;
                this.setDetonationProgress(Mth.clamp((float) age / totalDuration, 0.0f, 1.0f));
                this.setCurrentRadius(Math.max(0.05f, this.getMaxRadius() * (1.0f - Mth.clamp(age / 12.0f, 0.0f, 1.0f))));

                this.saturnRingTimer++;
                if (this.saturnRingWave < belts && this.saturnRingTimer >= 18) {
                    this.saturnRingTimer = 0;
                    this.saturnRingWave++;
                    float innerR = getSaturnRingInner(this.saturnRingWave);
                    float outerR = getSaturnRingOuter(this.saturnRingWave);
                    triggerSaturnRingExplosion(sl, innerR, outerR, this.getGroundY());
                }

                if (age >= totalDuration) {
                    this.discard();
                }
            }
            case FROST_GIANT -> {
                int waveTotal = PlanetaryIceWaveEntity.TOTAL_LIFETIME;
                if (this.frostWaveIndex == 0 && age == 2) {
                    spawnFrostStarPattern(sl, 0, this.getGroundY());
                    this.frostWaveIndex = 1;
                    this.frostWaveCooldown = waveTotal;
                } else if (this.frostWaveIndex < 3) {
                    this.frostWaveCooldown--;
                    if (this.frostWaveCooldown <= 0) {
                        spawnFrostStarPattern(sl, this.frostWaveIndex, this.getGroundY());
                        this.frostWaveIndex++;
                        this.frostWaveCooldown = waveTotal;
                    }
                } else {
                    this.frostWaveCooldown--;
                    if (this.frostWaveCooldown <= 0) {
                        this.discard();
                        return;
                    }
                }
                this.setDetonationProgress(Mth.clamp((float) age / (waveTotal * 3.0f + 4.0f), 0.0f, 1.0f));
                this.setCurrentRadius(Math.max(0.05f, this.getMaxRadius() * (1.0f - Mth.clamp(age / 14.0f, 0.0f, 1.0f))));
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
        // Only VORTEX persists
        float fadeOut = age > VORTEX_PERSIST_TICKS - 18
                ? 1.0f - ((age - (VORTEX_PERSIST_TICKS - 18)) / 18.0f)
                : 1.0f;
        this.setCurrentRadius(Math.max(0.1f, this.getMaxRadius() * Mth.clamp(fadeOut, 0.0f, 1.0f)));

        // Outrunnable pull: max horizontal pull ~0.088 b/t (player sprinting is ~0.28 b/t)
        double pullRadius = 28.0;
        List<Entity> nearby = this.level().getEntities(this, this.getBoundingBox().inflate(pullRadius));
        for (Entity e : nearby) {
            if (e == this || e instanceof PlanetaryEntity || e instanceof SolarSystemControllerEntity) continue;
            if (e instanceof PlanetaryDebrisEntity) continue;
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            if (this.ownerUuid != null && this.ownerUuid.equals(e.getUUID())) continue;

            Vec3 toCenter = this.position().subtract(e.position());
            double dist = toCenter.length();
            if (dist < 0.5 || dist > pullRadius) continue;

            double falloff = 1.0 - (dist / pullRadius);
            falloff = Math.pow(falloff, 1.15);
            double kbResist = (e instanceof LivingEntity living)
                    ? living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0.0;

            double horizPull = falloff * 0.088 * (1.0 - kbResist * 0.45);
            double vertPull = falloff * 0.025;
            Vec3 dir = toCenter.scale(1.0 / dist);

            e.setDeltaMovement(e.getDeltaMovement().add(dir.x * horizPull, dir.y * vertPull, dir.z * horizPull));
            e.hasImpulse = true;
            if (e instanceof Player) {
                e.hurtMarked = true;
            }

            if (dist < this.getCurrentRadius() * 0.95 && age % 8 == 0) {
                e.hurt(this.damageSources().magic(), 4.0f);
            }
        }

        // Spawn telegraphed, reactable debris blocks around the outer rim (NO block destruction!)
        if (age % 12 == 0) {
            spawnVisualDebris(26.0, true, 16);
        }

        if (age >= VORTEX_PERSIST_TICKS) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5f, 0.55f);
            this.discard();
        }
    }

    // -------------------------------------------------------------------------
    // Detonation Helpers (Zero Block Destruction)
    // -------------------------------------------------------------------------

    private void triggerSunSupernova(ServerLevel sl) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 4.0f, 0.55f);
    }

    private void triggerSunSupernovaDamage(ServerLevel sl) {
        float blastRadius = 24.0f;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5.0f, 0.35f);
        NetworkHandler.sendBossImpactEffect(sl, this.position(), 52.0f, 180, 3.0f, 420);

        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(blastRadius));
        for (LivingEntity victim : victims) {
            if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double dist = victim.distanceTo(this);
            if (dist <= blastRadius) {
                float falloff = 1.0f - (float) (dist / blastRadius);
                victim.hurt(this.damageSources().inFire(), 12.0f + 18.0f * falloff);
                victim.igniteForSeconds(6);
                Vec3 push = victim.position().subtract(this.position()).normalize().scale(1.9 * falloff);
                victim.setDeltaMovement(victim.getDeltaMovement().add(push.x, 0.7 * falloff, push.z));
                victim.hurtMarked = true;
            }
        }
    }

    private void triggerSaturnCentralBlast(ServerLevel sl, double groundY) {
        this.level().playSound(null, this.getX(), groundY, this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.5f, 0.7f);
        NetworkHandler.sendBossImpactEffect(sl, new Vec3(this.getX(), groundY, this.getZ()), 24.0f, 100, 1.6f, 220);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), groundY + 0.8, this.getZ(), 2, 1.5, 0.5, 1.5, 0.0);
        damageRingBand(sl, 0.0f, SATURN_CENTER_RADIUS, groundY, 10.0f);
    }

    private void triggerSaturnRingExplosion(ServerLevel sl, float innerR, float outerR, double groundY) {
        float midR = (innerR + outerR) * 0.5f;
        this.level().playSound(null, this.getX(), groundY, this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0f, 0.85f);

        int points = Math.max(20, (int) (midR * 2.4f));
        for (int i = 0; i < points; i++) {
            double angle = (2.0 * Math.PI * i) / points;
            double px = this.getX() + Math.cos(angle) * midR;
            double pz = this.getZ() + Math.sin(angle) * midR;
            sl.sendParticles(ParticleTypes.EXPLOSION, px, groundY + 0.6, pz, 1, 0.5, 0.4, 0.5, 0.0);
            sl.sendParticles(ParticleTypes.FLAME, px, groundY + 0.5, pz, 3, 0.6, 0.4, 0.6, 0.06);
        }

        damageRingBand(sl, innerR, outerR, groundY, 11.0f);
    }

    private void damageRingBand(ServerLevel sl, float innerR, float outerR, double groundY, float damage) {
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class,
                new AABB(this.getX() - outerR - 2, groundY - 4, this.getZ() - outerR - 2,
                         this.getX() + outerR + 2, groundY + 9, this.getZ() + outerR + 2));
        for (LivingEntity victim : victims) {
            if (this.ownerUuid != null && this.ownerUuid.equals(victim.getUUID())) continue;
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double dx = victim.getX() - this.getX();
            double dz = victim.getZ() - this.getZ();
            double horizDist = Math.sqrt(dx * dx + dz * dz);
            if (horizDist >= innerR && horizDist <= outerR) {
                victim.hurt(this.damageSources().explosion(this, null), damage);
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
        this.level().playSound(null, this.getX(), groundY, this.getZ(),
                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3.8f, 0.55f);
        this.level().playSound(null, this.getX(), groundY, this.getZ(),
                SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 3.2f, 0.6f);
        // No-knockback shockwave ring on the ground
        NetworkHandler.sendElementalCircle(
                sl, new Vec3(this.getX(), groundY + 0.25, this.getZ()), new Vec3(0, 1, 0),
                ElementalMagicCircleType.WATER, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                16.0f, 18, 4);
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
                22.0f + patternIndex * 4.0f, 16, 3);

        for (int i = 0; i < points; i++) {
            float yaw = angleOffset + (float) (2.0 * Math.PI * i / points);
            float maxWidth = 11.0f + this.random.nextFloat() * 4.0f; // 11..15 blocks wide at outer edge
            PlanetaryIceWaveEntity wave = new PlanetaryIceWaveEntity(
                    sl, this.getX(), groundY, this.getZ(), yaw, maxWidth, this.ownerUuid);
            sl.addFreshEntity(wave);
        }
    }

    private void triggerVortexImpact(ServerLevel sl, double groundY) {
        // NO magic circle! Clean dark explosion sound & impact shake only.
        this.level().playSound(null, this.getX(), groundY, this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.5f, 0.4f);
        NetworkHandler.sendBossImpactEffect(sl, new Vec3(this.getX(), groundY + 2.0, this.getZ()), 30.0f, 110, 1.8f, 260);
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

        // Spawn ground AoE indicators once when planet begins charging or traveling
        if (!this.clientSpawnedImpactAoE && (state == STATE_CHARGING || state == STATE_EXPANDING || state == STATE_TRAVELING)) {
            this.clientSpawnedImpactAoE = true;
            BlockPos groundTarget = BlockPos.containing(this.getTargetX(), this.getTargetY(), this.getTargetZ());

            switch (variant) {
                case SUN -> AoEIndicatorClientState.addCircleIndicator(
                        null, groundTarget, 24.0f, 180, 0x99FF4500);
                case SATURN -> {
                    // Center impact circle + 1..3 spaced concentric danger rings with 5-block safe gaps!
                    AoEIndicatorClientState.addCircleIndicator(
                            null, groundTarget, SATURN_CENTER_RADIUS, 150, 0x99FFB300);
                    int belts = Math.max(1, this.getRingCount());
                    for (int b = 1; b <= belts; b++) {
                        AoEIndicatorClientState.addDonutIndicator(
                                null, groundTarget,
                                getSaturnRingInner(b), getSaturnRingOuter(b),
                                150 + b * 18, 0x99FF6D00);
                    }
                }
                case FROST_GIANT -> AoEIndicatorClientState.addCircleIndicator(
                        null, groundTarget, 6.5f, 110, 0x994FC3F7);
                case VORTEX -> AoEIndicatorClientState.addCircleIndicator(
                        null, groundTarget, 6.5f, 110, 0x999C27B0);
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
            // Pull indicator particles streaming inward across the arena (no magic circle!)
            for (int i = 0; i < 6; i++) {
                double angle = this.random.nextDouble() * 2.0 * Math.PI;
                double dist = r + 4.0 + this.random.nextDouble() * 20.0;
                double px = this.getX() + Math.cos(angle) * dist;
                double py = this.getGroundY() + 0.4 + this.random.nextDouble() * 3.5;
                double pz = this.getZ() + Math.sin(angle) * dist;
                this.level().addParticle(
                        (i % 2 == 0) ? ParticleTypes.SMOKE : ParticleTypes.REVERSE_PORTAL,
                        px, py, pz,
                        (this.getX() - px) * 0.11, (this.getY() - py) * 0.08, (this.getZ() - pz) * 0.11);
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
