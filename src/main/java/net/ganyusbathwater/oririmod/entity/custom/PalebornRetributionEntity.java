package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.LightLaserProjectileEntity;
import net.ganyusbathwater.oririmod.entity.MeteorEntity;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.CataclysmChunkTicketHelper;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Orchestrator entity for the ultimate "Paleborn Retribution" cataclysm.
 *
 * <h2>Features</h2>
 * <ul>
 *   <li><b>130-Block Opening Light Herald</b> ascending into a pitch-dark cosmic eclipse.</li>
 *   <li><b>2,000 Blistering Mini-Beams (20 per circle)</b> with pure random timing, subtle fair
 *       entity-nudge aiming (never hard-locking!), <b>16-tick pre-fire ground AoE Indicator telegraphs</b>,
 *       and <b>delicate rain micro-camera-shakes</b>.</li>
 *   <li><b>Dual Concentric Judgment Beam &amp; Super-Crater AoE Indicators</b> during the convergence
 *       charge, followed by the 60-block beam, pyroclastic ash shroud, radius-80 molten caldera,
 *       and 32 ballistic falling meteors (each with predicted landing AoE Indicators).</li>
 * </ul>
 */
public class PalebornRetributionEntity extends Entity {

    // ── Monumental Scale Constants ──
    public static final int   SATELLITE_COUNT      = 100;
    public static final int   SHOTS_PER_SATELLITE  = 15;     // 1,500 fast explosive mini-beams total!
    public static final float SKY_HEIGHT           = 130.0f; // Exact 130 blocks straight up from summon point!
    public static final float CENTRAL_GATE_RADIUS  = 96.0f;  // 192-block diameter central Light Sky Gate!
    public static final float SHOCKWAVE_MAX_RADIUS = 215.0f; // 430-block diameter horizon-spanning shockwave!
    public static final int   SUPER_CRATER_RADIUS  = 80;     // 160-block diameter molten cataclysm crater!
    public static final int   ERUPTING_METEORS     = 32;
    public static final int   TELEGRAPH_LEAD_TICKS = 16;     // 0.8s pre-fire AoE indicator warning (+ ~0.45s flight)

    // ── Cinematic Multi-Act Timeline (Real Ticks @ 20 TPS) ──
    public static final int   ASCENT_END_TICK      = 90;     // 4.5s rising light particle (0 -> 130 blocks)
    public static final int   GATE_OPEN_TICK       = 118;    // After 1.4s stillness pause at Y+130
    public static final int   GATE_BUILD_TICKS     = 87;     // 4.35s slow majestic inscription (118 -> 205)
    public static final float SHOCKWAVE_START_TICK = 240.0f; // After 1.75s cathedral resonance pause
    public static final float SHOCKWAVE_DURATION   = 100.0f; // 5.0s horizon sweep (240 -> 340)
    public static final int   LOCKON_START_TICK    = 340;    // 2.0s ominous 100-circle lock-on pause (340 -> 380)
    public static final int   BARRAGE_START_TICK   = 380;    // 18.0s pure-random rain of 1,500 mini-beams (380 -> 740)
    public static final int   BARRAGE_END_TICK     = 740;
    public static final int   CHARGE_START_TICK    = 740;    // 5.5s Great Convergence + 0.9s silence (740 -> 850)
    public static final int   SILENCE_START_TICK   = 832;
    public static final int   BEAM_FIRE_TICK       = 850;    // Colossal Judgment Beam fires from Y+130!
    public static final int   BEAM_IMPACT_TICK     = 855;    // Slams 130 blocks down into the earth!
    public static final int   BEAM_END_TICK        = 948;    // 4.65s sustained world-rending beam!
    public static final int   TOTAL_LIFETIME       = 1005;   // ~50.25s total spectacle

    public static final class SatelliteCircle {
        public final float offsetX;
        public final float offsetY;
        public final float offsetZ;
        public final float radius;
        public final float radialDist;
        public final int   igniteTick;
        public final int[] shotTicks = new int[SHOTS_PER_SATELLITE];
        public final float[] aimJitterX = new float[SHOTS_PER_SATELLITE];
        public final float[] aimJitterZ = new float[SHOTS_PER_SATELLITE];

        // Server-locked impact coordinates (evaluated 16 ticks before firing with subtle entity bias!)
        public final float[] lockedTargetX = new float[SHOTS_PER_SATELLITE];
        public final float[] lockedTargetY = new float[SHOTS_PER_SATELLITE];
        public final float[] lockedTargetZ = new float[SHOTS_PER_SATELLITE];
        public final boolean[] hasLockedTarget = new boolean[SHOTS_PER_SATELLITE];

        SatelliteCircle(float offsetX, float offsetY, float offsetZ, float radius,
                        float radialDist, int igniteTick) {
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.offsetZ = offsetZ;
            this.radius = radius;
            this.radialDist = radialDist;
            this.igniteTick = igniteTick;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(PalebornRetributionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GROUND_Y =
            SynchedEntityData.defineId(PalebornRetributionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(PalebornRetributionEntity.class, EntityDataSerializers.INT);

    private int cachedSeed = 0;
    private SatelliteCircle[] cachedSatellites = null;
    private boolean cataclysmTriggered = false;
    private int spawnedMeteorCount = 0;

    // Cached nearby targets refreshed once every 10 ticks on the server for zero-lag subtle aiming
    private List<LivingEntity> cachedTargets = Collections.emptyList();
    private int lastTargetScanAge = -100;

    public PalebornRetributionEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SEED, 1337);
        builder.define(DATA_GROUND_Y, 64);
        builder.define(DATA_OWNER_ID, -1);
    }

    public void configure(BlockPos groundCenter, int ownerId, int seed) {
        this.entityData.set(DATA_GROUND_Y, groundCenter.getY());
        this.entityData.set(DATA_OWNER_ID, ownerId);
        this.entityData.set(DATA_SEED, seed);
        this.cachedSeed = seed;
        this.cachedSatellites = buildSatellites(seed);
        this.setPos(groundCenter.getX() + 0.5, groundCenter.getY() + SKY_HEIGHT, groundCenter.getZ() + 0.5);
    }

    public int getGroundY() {
        return this.entityData.get(DATA_GROUND_Y);
    }

    public int getPatternSeed() {
        return this.entityData.get(DATA_SEED);
    }

    public static float getAscentFraction(float age) {
        float t = Mth.clamp(age / (float) ASCENT_END_TICK, 0f, 1f);
        return t * t * (3.0f - 2.0f * t);
    }

    public SatelliteCircle[] getSatellites() {
        int seed = getPatternSeed();
        if (cachedSatellites == null || cachedSeed != seed) {
            cachedSeed = seed;
            cachedSatellites = buildSatellites(seed);
        }
        return cachedSatellites;
    }

    private static SatelliteCircle[] buildSatellites(int seed) {
        Random posRng = new Random(seed * 31L + 0x9E3779B9L);
        SatelliteCircle[] arr = new SatelliteCircle[SATELLITE_COUNT];
        final double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));

        int windowSpan = Math.max(40, (BARRAGE_END_TICK - 4) - BARRAGE_START_TICK);

        for (int i = 0; i < SATELLITE_COUNT; i++) {
            double t = (i + 0.5) / SATELLITE_COUNT;
            double baseR = 18.0 + Math.sqrt(t) * 168.0;
            double jitterR = (posRng.nextDouble() - 0.5) * 16.0;
            float dist = (float) Mth.clamp(baseR + jitterR, 14.0, 190.0);

            double angle = i * goldenAngle + (posRng.nextDouble() - 0.5) * 0.42;
            float ox = (float) (Math.cos(angle) * dist);
            float oz = (float) (Math.sin(angle) * dist);
            float oy = (float) (-11.0 + (posRng.nextDouble() * 24.0) - (dist / 190.0) * 12.0);
            float rad = 9.0f + posRng.nextFloat() * 7.5f;

            int ignite = (int) (SHOCKWAVE_START_TICK + (dist / SHOCKWAVE_MAX_RADIUS) * SHOCKWAVE_DURATION);
            SatelliteCircle sc = new SatelliteCircle(ox, oy, oz, rad, dist, ignite);

            long circleSeed = mix64((seed * 0x9E3779B97F4A7C15L) ^ ((i + 1L) * 0xBF58476D1CE4E5B9L));
            Random shotRng = new Random(circleSeed);

            for (int s = 0; s < SHOTS_PER_SATELLITE; s++) {
                sc.shotTicks[s] = BARRAGE_START_TICK + shotRng.nextInt(windowSpan);
            }
            Arrays.sort(sc.shotTicks);
            for (int s = 1; s < SHOTS_PER_SATELLITE; s++) {
                if (sc.shotTicks[s] <= sc.shotTicks[s - 1] + 1) {
                    sc.shotTicks[s] = Math.min(BARRAGE_END_TICK - 2, sc.shotTicks[s - 1] + 2);
                }
            }

            for (int s = 0; s < SHOTS_PER_SATELLITE; s++) {
                double aimR = Math.sqrt(shotRng.nextDouble()) * 42.0;
                double aimTheta = shotRng.nextDouble() * Math.PI * 2.0;
                sc.aimJitterX[s] = (float) (Math.cos(aimTheta) * aimR);
                sc.aimJitterZ[s] = (float) (Math.sin(aimTheta) * aimR);
            }
            arr[i] = sc;
        }
        return arr;
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void tick() {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.firstTick = false;

        int age = this.tickCount;

        if (this.level().isClientSide) {
            ClientSideHooks.onClientTick(this, age);
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();

        if (age > TOTAL_LIFETIME) {
            this.discard();
            return;
        }

        if (age == 1 || age % 20 == 0) {
            CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, this.blockPosition());
        }

        double gx = this.getX();
        double gy = getGroundY();
        double gz = this.getZ();

        // ── Act I: Small Light Particle ascending exactly 130 blocks into the darkening sky (Ticks 1–90) ──
        if (age == 1) {
            NetworkHandler.sendElementalCircle(sl, new Vec3(gx, gy + 0.12, gz), new Vec3(0, 1, 0),
                    ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.GROUND_SEAL,
                    3.6f, ASCENT_END_TICK + 10, 14);
            sl.playSound(null, gx, gy + 1.0, gz,
                    SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3.5f, 0.55f);
            sl.playSound(null, gx, gy + 1.0, gz,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.0f, 0.65f);
        } else if (age < ASCENT_END_TICK) {
            float frac = getAscentFraction(age);
            double orbY = gy + 0.35 + frac * (SKY_HEIGHT - 0.35);
            if (age % 2 == 0) {
                sl.sendParticles(ParticleTypes.END_ROD, gx, orbY, gz, 2, 0.08, 0.18, 0.08, 0.01);
            }
            if (age % 18 == 0) {
                float pitch = 0.65f + frac * 0.95f;
                sl.playSound(null, gx, gy + 12.0, gz,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.0f, pitch);
            }
        } else if (age == ASCENT_END_TICK) {
            sl.sendParticles(ParticleTypes.FLASH, gx, this.getY(), gz, 1, 0, 0, 0, 0);
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.HOSTILE, 4.5f, 0.75f);
        } else if (age == 104) {
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 5.0f, 0.7f);
        }

        // ── Act II: 192-Block-Wide Central Sky Gate Inscription (Tick 118) & Cathedral Resonance (Tick 212) ──
        if (age == GATE_OPEN_TICK) {
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 5.0f, 0.85f);
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 5.0f, 0.55f);
            NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz), 240.0f, 0, 1.1f, 380);
        } else if (age == 212) {
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 5.5f, 0.5f);
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 5.0f, 0.6f);
        }

        // ── Act III: Horizon-Spanning 430-Block Sky Shockwave & 100-Gate Awakening (Ticks 240–340) ──
        if (age == (int) SHOCKWAVE_START_TICK) {
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 5.5f, 0.65f);
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.5f, 0.55f);
            NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz), 280.0f, 110, 1.8f, 450);
        }

        // ── Pause 3: 100-Gate Menacing Lock-On Charge (Ticks 340–380) ──
        if (age == LOCKON_START_TICK + 6) {
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 5.0f, 1.15f);
        } else if (age == BARRAGE_START_TICK - 8) {
            sl.playSound(null, gx, gy + 28.0, gz,
                    SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 4.0f, 1.35f);
        }

        // ── Act IV: Pre-Fire AoE Telegraphs (16 ticks ahead) + 2,000 Slightly-Tracking Mini-Beams ──
        if (age >= BARRAGE_START_TICK - TELEGRAPH_LEAD_TICKS && age <= BARRAGE_END_TICK) {
            refreshNearbyTargetsIfNeeded(sl, age);
            telegraphAndFireSatelliteLasers(sl, age);
        }

        // ── Act V: The Great Convergence (Ticks 820–912) & Eerie Dead Silence (Ticks 912–930) ──
        if (age == CHARGE_START_TICK) {
            sl.playSound(null, gx, gy + 22.0, gz,
                    SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 5.0f, 0.55f);
            sl.playSound(null, gx, gy + 22.0, gz,
                    SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 6.0f, 0.55f);
        } else if (age > CHARGE_START_TICK && age < SILENCE_START_TICK) {
            if (age % 12 == 0) {
                float chargeFrac = (age - CHARGE_START_TICK) / (float) (SILENCE_START_TICK - CHARGE_START_TICK);
                sl.playSound(null, gx, gy + 22.0, gz,
                        SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 4.5f, 0.55f + chargeFrac * 1.15f);
            }
            if (age % 25 == 0) {
                float chargeFrac = (age - CHARGE_START_TICK) / (float) (SILENCE_START_TICK - CHARGE_START_TICK);
                NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz),
                        280.0f, 0, 0.7f + chargeFrac * 1.3f, 360);
            }
        } else if (age == SILENCE_START_TICK) {
            sl.playSound(null, gx, gy + 22.0, gz,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 6.0f, 0.5f);
        }

        // ── Act VI: Colossal 60-Block Judgment Beam, Ash Fog, Radius-80 Crater & 32 Erupting Meteors! ──
        if (age == BEAM_FIRE_TICK) {
            sl.playSound(null, gx, gy + 30.0, gz,
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 6.0f, 0.5f);
        }

        if (!cataclysmTriggered && age >= BEAM_IMPACT_TICK) {
            cataclysmTriggered = true;
            executeJudgmentCataclysm(sl);
        }

        if (age > BEAM_IMPACT_TICK && age <= BEAM_END_TICK) {
            if (age % 18 == 0) {
                sl.playSound(null, gx, gy + 6.0, gz,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5.0f, 0.55f);
                NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz), 280.0f, 0, 1.8f, 380);
            }
            if (age % 10 == 0) {
                applySustainedBeamDamage(sl);
            }
        }

        if (age >= BEAM_IMPACT_TICK + 6 && spawnedMeteorCount < ERUPTING_METEORS && (age - BEAM_IMPACT_TICK) % 2 == 0) {
            spawnEruptingDebrisMeteor(sl, spawnedMeteorCount++);
        }
    }

    private void refreshNearbyTargetsIfNeeded(ServerLevel sl, int age) {
        if (age - lastTargetScanAge < 10) return;
        lastTargetScanAge = age;
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        double gx = this.getX();
        double gy = getGroundY();
        double gz = this.getZ();
        AABB scanBox = new AABB(gx - 200.0, gy - 45.0, gz - 200.0, gx + 200.0, gy + 65.0, gz + 200.0);
        this.cachedTargets = sl.getEntitiesOfClass(LivingEntity.class, scanBox,
                e -> e.isAlive() && !e.isSpectator() && e.getId() != ownerId);
    }

    /**
     * Evaluates slight entity tracking &amp; sends a {@code 4.2f}-radius AoE Indicator {@code 16} ticks
     * before each mini-beam fires, then launches the {@code 12.2} b/t bolt squarely into that telegraphed zone!
     */
    private void telegraphAndFireSatelliteLasers(ServerLevel sl, int age) {
        SatelliteCircle[] sats = getSatellites();
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        double gx = this.getX();
        double gy = getGroundY();
        double gz = this.getZ();

        int telegraphTargetTick = age + TELEGRAPH_LEAD_TICKS;
        int firedThisTick = 0;

        for (int i = 0; i < sats.length; i++) {
            SatelliteCircle sc = sats[i];

            // 1. Pre-fire Telegraph + Slight Entity Tracking (16 ticks ahead of shotTick!)
            int ts = Arrays.binarySearch(sc.shotTicks, telegraphTargetTick);
            if (ts >= 0 && !sc.hasLockedTarget[ts]) {
                lockAimAndSendTelegraph(sl, sc, i, ts, gx, gy, gz);
            }

            // 2. Fire the fast mini-beam right on shotTick aimed at its locked AoE indicator!
            int fs = Arrays.binarySearch(sc.shotTicks, age);
            if (fs < 0) continue;

            if (!sc.hasLockedTarget[fs]) {
                lockAimAndSendTelegraph(sl, sc, i, fs, gx, gy, gz);
            }

            LightLaserProjectileEntity bolt = ModEntities.LIGHT_LASER_PROJECTILE.get().create(sl);
            if (bolt == null) continue;

            double sx = gx + sc.offsetX;
            double sy = this.getY() + sc.offsetY - 0.8;
            double sz = gz + sc.offsetZ;

            double tx = sc.lockedTargetX[fs];
            double ty = sc.lockedTargetY[fs];
            double tz = sc.lockedTargetZ[fs];
            Vec3 dir = new Vec3(tx - sx, ty - sy, tz - sz).normalize();

            CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, Mth.floor(sx), Mth.floor(sz));
            CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, Mth.floor(tx), Mth.floor(tz));

            bolt.setPos(sx, sy, sz);
            bolt.configure(dir, LightLaserProjectileEntity.DEFAULT_SPEED, 15.0f, ownerId, false);
            sl.addFreshEntity(bolt);

            if (firedThisTick == 0 && (age % 2 == 0)) {
                sl.playSound(null, sx, gy + 28.0, sz,
                        SoundEvents.TRIDENT_RETURN, SoundSource.HOSTILE, 2.2f, 1.55f + sl.random.nextFloat() * 0.3f);
                sl.playSound(null, sx, gy + 28.0, sz,
                        SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.8f, 0.85f + sl.random.nextFloat() * 0.25f);
            }
            firedThisTick++;
        }
    }

    /**
     * Applies a subtle, fair magnetic nudge toward a nearby living entity (never hard-locking:
     * keeps generous circular scatter + caps max horizontal shift to 22 blocks) and spawns the
     * ground AoE Indicator warning circle!
     */
    private void lockAimAndSendTelegraph(ServerLevel sl, SatelliteCircle sc, int circleIdx, int shotIdx,
                                         double gx, double gy, double gz) {
        double tx = gx + sc.offsetX * 0.86 + sc.aimJitterX[shotIdx];
        double tz = gz + sc.offsetZ * 0.86 + sc.aimJitterZ[shotIdx];

        // ~38% of shots gently lean toward a nearby living entity within 58 blocks (soft pressure, zero aimbot!)
        if (!cachedTargets.isEmpty() && ((circleIdx * 37 + shotIdx * 19) % 100) < 38) {
            LivingEntity nearest = null;
            double bestDistSq = 58.0 * 58.0;
            for (LivingEntity cand : cachedTargets) {
                double dx = cand.getX() - tx;
                double dz = cand.getZ() - tz;
                double dSq = dx * dx + dz * dz;
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    nearest = cand;
                }
            }
            if (nearest != null) {
                // Keep a 3.0..9.5 block organic miss/dodge scatter around the entity + only pull 36% of the way!
                double fuzzR = 3.0 + sl.random.nextDouble() * 6.5;
                double fuzzAng = sl.random.nextDouble() * Math.PI * 2.0;
                double desiredX = nearest.getX() + nearest.getDeltaMovement().x * 6.0 + Math.cos(fuzzAng) * fuzzR;
                double desiredZ = nearest.getZ() + nearest.getDeltaMovement().z * 6.0 + Math.sin(fuzzAng) * fuzzR;

                double pullX = (desiredX - tx) * 0.36;
                double pullZ = (desiredZ - tz) * 0.36;
                double pullLen = Math.sqrt(pullX * pullX + pullZ * pullZ);
                if (pullLen > 22.0) {
                    pullX = (pullX / pullLen) * 22.0;
                    pullZ = (pullZ / pullLen) * 22.0;
                }
                tx += pullX;
                tz += pullZ;
            }
        }

        int bx = Mth.floor(tx);
        int bz = Mth.floor(tz);
        CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, bx, bz);
        sl.getChunk(bx >> 4, bz >> 4);

        int surfaceY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        if (surfaceY <= sl.getMinBuildHeight() + 1) {
            surfaceY = (int) Math.round(gy);
        }

        sc.lockedTargetX[shotIdx] = (float) tx;
        sc.lockedTargetY[shotIdx] = (float) (surfaceY + 0.2);
        sc.lockedTargetZ[shotIdx] = (float) tz;
        sc.hasLockedTarget[shotIdx] = true;

        // Send 4.2-block AoE Indicator to players within 128 blocks (~26 ticks = covers 16-tick lead + ~9-tick flight!)
        BlockPos indicatorCenter = new BlockPos(bx, surfaceY - 1, bz);
        NetworkHandler.sendAoEIndicatorToPlayersAround(sl, indicatorCenter, 4.2f,
                TELEGRAPH_LEAD_TICKS + 10, 0x74FF2A00);
    }

    private void executeJudgmentCataclysm(ServerLevel sl) {
        Vec3 impactVec = new Vec3(this.getX(), getGroundY() + 0.5, this.getZ());

        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8.0f, 0.5f);
        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 8.0f, 0.65f);
        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 7.0f, 0.55f);
        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.HOSTILE, 7.0f, 0.6f);

        NetworkHandler.sendBossImpactEffect(sl, impactVec, 340.0f, 210, 4.4f, 850);
        NetworkHandler.sendElementalCircle(sl, impactVec.add(0, 0.3, 0), new Vec3(0, 1, 0),
                ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                135.0f, 40, 4);

        CataclysmChunkTicketHelper.keepCraterShellEntityTicking(sl, BlockPos.containing(impactVec), 0.0, 24.0);
        MoltenCraterWorkerEntity crater = ModEntities.MOLTEN_CRATER_WORKER.get().create(sl);
        if (crater != null) {
            crater.setPos(impactVec.x, impactVec.y, impactVec.z);
            crater.setCraterData(SUPER_CRATER_RADIUS, 108);
            sl.addFreshEntity(crater);
        }

        int ownerId = this.entityData.get(DATA_OWNER_ID);
        Entity owner = ownerId >= 0 ? sl.getEntity(ownerId) : null;
        DamageSource src = owner != null
                ? sl.damageSources().indirectMagic(this, owner)
                : sl.damageSources().magic();

        double blastRad = SUPER_CRATER_RADIUS;
        AABB blastBox = new AABB(
                impactVec.x - blastRad, impactVec.y - 45, impactVec.z - blastRad,
                impactVec.x + blastRad, impactVec.y + 65, impactVec.z + blastRad);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, blastBox,
                e -> e.isAlive() && e.getId() != ownerId)) {
            double dist = Math.sqrt(target.distanceToSqr(impactVec));
            if (dist <= blastRad) {
                float falloff = (float) Math.max(0.30, 1.0 - (dist / blastRad) * 0.70);
                target.invulnerableTime = 0;
                target.hurt(src, 65.0f * falloff);
                target.igniteForSeconds(8);
                double dx = target.getX() - impactVec.x;
                double dz = target.getZ() - impactVec.z;
                target.knockback(3.4 * falloff, -dx, -dz);
            }
        }

        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impactVec.x, impactVec.y + 2.0, impactVec.z,
                2, 4.0, 1.5, 4.0, 0.0);
    }

    private void applySustainedBeamDamage(ServerLevel sl) {
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        Entity owner = ownerId >= 0 ? sl.getEntity(ownerId) : null;
        DamageSource src = owner != null
                ? sl.damageSources().indirectMagic(this, owner)
                : sl.damageSources().magic();

        double beamR = 25.0;
        AABB colBox = new AABB(
                this.getX() - beamR, getGroundY() - 55, this.getZ() - beamR,
                this.getX() + beamR, this.getY(), this.getZ() + beamR);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, colBox,
                e -> e.isAlive() && e.getId() != ownerId)) {
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            if (dx * dx + dz * dz <= beamR * beamR) {
                target.hurt(src, 18.0f);
                target.igniteForSeconds(5);
            }
        }
    }

    private void spawnEruptingDebrisMeteor(ServerLevel sl, int index) {
        MeteorEntity meteor = ModEntities.METEOR.get().create(sl);
        if (meteor == null) return;

        int ownerId = this.entityData.get(DATA_OWNER_ID);
        double baseAngle = (Math.PI * 2.0 * index) / ERUPTING_METEORS + (sl.random.nextDouble() - 0.5) * 0.25;
        double spawnRadius = 6.0 + sl.random.nextDouble() * 22.0;

        double sx = this.getX() + Math.cos(baseAngle) * spawnRadius;
        double sy = getGroundY() + 3.0;
        double sz = this.getZ() + Math.sin(baseAngle) * spawnRadius;

        double horizSpeed = 0.72 + sl.random.nextDouble() * 0.85;
        double vy = 1.95 + sl.random.nextDouble() * 0.85;
        Vec3 launchVel = new Vec3(Math.cos(baseAngle) * horizSpeed, vy, Math.sin(baseAngle) * horizSpeed);

        CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, Mth.floor(sx), Mth.floor(sz));

        float scale = 2.4f + sl.random.nextFloat() * 1.8f;
        meteor.setPos(sx, sy, sz);
        meteor.configure(BlockPos.ZERO, 6.8f, 4);
        meteor.setMeteorScale(scale);
        meteor.setMeteorGravity(0.052f);
        meteor.setVisualOverhaul(false);
        meteor.setImpactFlash(false);
        meteor.setDestroysBlocks(true);
        if (ownerId >= 0) {
            meteor.setOwnerId(ownerId);
        }
        meteor.launchBallisticEjecta(launchVel, 22);
        sl.addFreshEntity(meteor);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Seed")) this.entityData.set(DATA_SEED, tag.getInt("Seed"));
        if (tag.contains("GroundY")) this.entityData.set(DATA_GROUND_Y, tag.getInt("GroundY"));
        if (tag.contains("OwnerId")) this.entityData.set(DATA_OWNER_ID, tag.getInt("OwnerId"));
        this.tickCount = tag.getInt("AgeTicks");
        this.cataclysmTriggered = tag.getBoolean("CataclysmTriggered");
        this.spawnedMeteorCount = tag.getInt("SpawnedMeteors");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Seed", getPatternSeed());
        tag.putInt("GroundY", getGroundY());
        tag.putInt("OwnerId", this.entityData.get(DATA_OWNER_ID));
        tag.putInt("AgeTicks", this.tickCount);
        tag.putBoolean("CataclysmTriggered", this.cataclysmTriggered);
        tag.putInt("SpawnedMeteors", this.spawnedMeteorCount);
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 640.0 * 640.0;
    }

    /**
     * Dedicated-server-safe client hooks for subtle mini-beam rain camera tremors and the
     * dual concentric Judgment Beam + Super-Crater AoE Indicators!
     */
    private static final class ClientSideHooks {
        private static void onClientTick(PalebornRetributionEntity entity, int age) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null) return;

            double distSq = mc.player.distanceToSqr(entity.getX(), entity.getGroundY(), entity.getZ());

            // 1. Really small camera tremor right as the mini-beam rain begins + gentle ambient sky rumble
            if (age == BARRAGE_START_TICK && distSq <= 260.0 * 260.0) {
                float falloff = 1.0f - (float) (Math.sqrt(distSq) / 260.0);
                net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.triggerCameraShake(
                        0.08f + 0.18f * falloff, 260L);
            } else if (age > BARRAGE_START_TICK && age < BARRAGE_END_TICK && age % 16 == 0 && distSq <= 220.0 * 220.0) {
                float falloff = 1.0f - (float) (Math.sqrt(distSq) / 220.0);
                net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.triggerCameraShake(
                        0.05f + 0.09f * falloff, 140L);
            }

            // 2. Dual Concentric AoE Indicators for the Colossal Judgment Beam & Radius-80 Super-Crater
            //    Added ONCE at CHARGE_START_TICK (zero per-tick rebuild cost!)
            if (age == CHARGE_START_TICK && distSq <= 320.0 * 320.0) {
                BlockPos groundCenter = BlockPos.containing(entity.getX(), entity.getGroundY(), entity.getZ());
                int warningTicks = (BEAM_IMPACT_TICK - CHARGE_START_TICK) + 6;
                UUID outerId = new UUID(entity.getUUID().getMostSignificantBits() ^ 0xA0E1L,
                        entity.getUUID().getLeastSignificantBits() ^ 0xCC01L);
                UUID innerId = new UUID(entity.getUUID().getMostSignificantBits() ^ 0xA0E2L,
                        entity.getUUID().getLeastSignificantBits() ^ 0xCC02L);

                // Outer 26..80-block Super-Crater Blast Donut (warm fiery orange-red, no overlap on core!)
                net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addDonutIndicator(
                        outerId, groundCenter, 26.0f, SUPER_CRATER_RADIUS, warningTicks, 0x58FF4400);
                // Inner 26-block Direct Judgment Beam Core (intense crimson danger bullseye)
                net.ganyusbathwater.oririmod.client.render.AoEIndicatorClientState.addCircleIndicator(
                        innerId, groundCenter, 26.0f, warningTicks, 0x8CFF0000);
            }
        }
    }
}
