package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.LightLaserProjectileEntity;
import net.ganyusbathwater.oririmod.entity.MeteorEntity;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/**
 * Orchestrator entity for the ultimate "Paleborn Retribution" cataclysm (~50 seconds of multi-act cinema).
 *
 * <h2>Cinematic Timeline (20 TPS real ticks)</h2>
 * <ul>
 *   <li><b>Act I — Ascending Light Herald (Ticks 0–80, 4.0s):</b> A small condensed star of pure light rises
 *       exactly {@code 100.0} blocks into the air from the summon point while the sky plunges into a pitch-dark eclipse.</li>
 *   <li><b>Pause 1 — Apex Stillness (Ticks 80–108, 1.4s):</b> The light particle halts dead at {@code Y + 100},
 *       pulses ominously in the dark sky, and collapses to a razor pinpoint.</li>
 *   <li><b>Act II — Monumental Gate Inscription (Ticks 108–195, 4.35s):</b> The colossal <b>92-block-radius
 *       (184-block-wide) Central {@code LIGHT} Sky Gate</b> slowly etches itself across the dark heavens.</li>
 *   <li><b>Pause 2 — Cathedral Resonance (Ticks 195–230, 1.75s):</b> Ominous rotation &amp; thunderous bell toll.</li>
 *   <li><b>Act III — Horizon Shockwave &amp; 100-Gate Awakening (Ticks 230–330, 5.0s):</b> A 215-block-radius
 *       (430-block-wide) triple sky shockwave sweeps outward, igniting <b>100 huge (17–31 block wide) glowing
 *       Light magic circles</b> across the entire horizon.</li>
 *   <li><b>Pause 3 — 100-Gate Lock-On Charge (Ticks 330–370, 2.0s):</b> All 100 circles hum and charge blazing
 *       crimson-gold lock-on cores before firing a single shot.</li>
 *   <li><b>Act IV — Rain of 1,000 Judgment Lances (Ticks 370–750, 19.0s):</b> Each of the 100 circles fires
 *       <b>10 menacing 15-block laser lances</b> at irregular intervals (1,000 total impacts with geysers &amp; craters).</li>
 *   <li><b>Act V — The Great Convergence &amp; Silence (Ticks 750–860, 5.5s):</b> Firing stops. All 100 circles
 *       tether plasma into the central gate as imploding rings build a blinding solar core, ending in 0.9s of dead silence.</li>
 *   <li><b>Act VI — Colossal 64-Block Judgment Beam, Radius-80 Molten Crater &amp; 32 Erupting Meteors (Ticks 860–1000):</b>
 *       A 64-block-wide spiraling pillar of light slams into the earth, carving a <b>160-block-wide molten caldera</b>
 *       with magma veins &amp; lava pockets while <b>32 volcanic meteors</b> erupt high into the sky and rain back down.</li>
 * </ul>
 */
public class PalebornRetributionEntity extends Entity {

    // ── Monumental Scale Constants ──
    public static final int   SATELLITE_COUNT      = 100;
    public static final int   SHOTS_PER_SATELLITE  = 10;     // 1,000 menacing laser lances total!
    public static final float SKY_HEIGHT           = 100.0f; // Exact 100 blocks straight up from summon point!
    public static final float CENTRAL_GATE_RADIUS  = 92.0f;  // 184-block diameter central Light Sky Gate!
    public static final float SHOCKWAVE_MAX_RADIUS = 215.0f; // 430-block diameter horizon-spanning shockwave!
    public static final int   SUPER_CRATER_RADIUS  = 80;     // 160-block diameter molten cataclysm crater!
    public static final int   ERUPTING_METEORS     = 32;

    // ── Cinematic Multi-Act Timeline (Real Ticks @ 20 TPS) ──
    public static final int   ASCENT_END_TICK      = 80;     // 4.0s rising light particle (0 -> 100 blocks)
    public static final int   GATE_OPEN_TICK       = 108;    // After 1.4s stillness pause at Y+100
    public static final int   GATE_BUILD_TICKS     = 87;     // 4.35s slow majestic inscription (108 -> 195)
    public static final float SHOCKWAVE_START_TICK = 230.0f; // After 1.75s cathedral resonance pause
    public static final float SHOCKWAVE_DURATION   = 100.0f; // 5.0s horizon sweep (230 -> 330)
    public static final int   LOCKON_START_TICK    = 330;    // 2.0s ominous 100-circle lock-on pause (330 -> 370)
    public static final int   BARRAGE_START_TICK   = 370;    // 19.0s barrage of 1,000 laser lances (370 -> 750)
    public static final int   BARRAGE_END_TICK     = 750;
    public static final int   CHARGE_START_TICK    = 750;    // 5.5s Great Convergence + 0.9s silence (750 -> 860)
    public static final int   SILENCE_START_TICK   = 842;
    public static final int   BEAM_FIRE_TICK       = 860;    // Colossal 64-block Judgment Beam fires!
    public static final int   BEAM_IMPACT_TICK     = 864;    // Slams 100 blocks down into the earth!
    public static final int   BEAM_END_TICK        = 956;    // 4.8s sustained world-rending beam!
    public static final int   TOTAL_LIFETIME       = 1010;   // ~50.5s total spectacle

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
        // Anchor entity directly at the exact 100-block apex above the summoned block!
        this.setPos(groundCenter.getX() + 0.5, groundCenter.getY() + SKY_HEIGHT, groundCenter.getZ() + 0.5);
    }

    public int getGroundY() {
        return this.entityData.get(DATA_GROUND_Y);
    }

    public int getPatternSeed() {
        return this.entityData.get(DATA_SEED);
    }

    /**
     * Smooth ease-in-out ascent fraction [0..1] representing the small light herald climbing
     * from {@code groundY} (0.0) to {@code groundY + 100.0} (1.0) over the first 80 ticks.
     */
    public static float getAscentFraction(float age) {
        float t = Mth.clamp(age / (float) ASCENT_END_TICK, 0f, 1f);
        // Smooth S-curve (accelerates from ground, glides gracefully to a halt at exactly +100.0 blocks)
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

    /**
     * Deterministically generates the 100 gigantic glowing sky circles (spanning 380 blocks across the sky)
     * and their irregular 10-shot schedules from a single integer seed.
     */
    private static SatelliteCircle[] buildSatellites(int seed) {
        Random rng = new Random(seed * 31L + 0x9E3779B9L);
        SatelliteCircle[] arr = new SatelliteCircle[SATELLITE_COUNT];
        final double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));

        for (int i = 0; i < SATELLITE_COUNT; i++) {
            // Fibonacci disc distribution across r = 18 .. 190 blocks (380-block horizon canopy!)
            double t = (i + 0.5) / SATELLITE_COUNT;
            double baseR = 18.0 + Math.sqrt(t) * 170.0;
            double jitterR = (rng.nextDouble() - 0.5) * 12.0;
            float dist = (float) Mth.clamp(baseR + jitterR, 15.0, 194.0);

            double angle = i * goldenAngle + (rng.nextDouble() - 0.5) * 0.26;
            float ox = (float) (Math.cos(angle) * dist);
            float oz = (float) (Math.sin(angle) * dist);
            // Vaulted cathedral-dome vertical staggering (+12 near center, arching gently toward horizon)
            float oy = (float) (-10.0 + (rng.nextDouble() * 22.0) - (dist / 194.0) * 11.0);
            // Huge 17 to 31 block diameter satellite circles so they look imposing even from 100+ blocks below!
            float rad = 8.5f + rng.nextFloat() * 7.0f;

            // Ignites right as the expanding 215-block sky shockwave crosses this circle's radius
            int ignite = (int) (SHOCKWAVE_START_TICK + (dist / SHOCKWAVE_MAX_RADIUS) * SHOCKWAVE_DURATION);
            SatelliteCircle sc = new SatelliteCircle(ox, oy, oz, rad, dist, ignite);

            // 10 shots at irregular intervals within [BARRAGE_START_TICK .. BARRAGE_END_TICK - 6]
            int windowStart = BARRAGE_START_TICK + rng.nextInt(26);
            int windowEnd = BARRAGE_END_TICK - 6;
            int cursor = windowStart;
            for (int s = 0; s < SHOTS_PER_SATELLITE; s++) {
                int remaining = SHOTS_PER_SATELLITE - s;
                int minSpacing = 18;
                int maxAllowed = windowEnd - (remaining - 1) * minSpacing;
                int shotTick = Math.min(maxAllowed, cursor);
                sc.shotTicks[s] = shotTick;
                sc.aimJitterX[s] = (rng.nextFloat() - 0.5f) * 26.0f;
                sc.aimJitterZ[s] = (rng.nextFloat() - 0.5f) * 26.0f;
                cursor = shotTick + minSpacing + rng.nextInt(26);
            }
            arr[i] = sc;
        }
        return arr;
    }

    @Override
    public void tick() {
        // NOTE: Level.tickNonPassenger ALREADY increments this.tickCount by 1 each tick!
        // Never increment tickCount manually here so 20 TPS timing and exact tick triggers stay 100% accurate.
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.firstTick = false;

        int age = this.tickCount;

        if (this.level().isClientSide) {
            if (age == BEAM_IMPACT_TICK) {
                ClientBridge.triggerBeamImpact(this.getX(), getGroundY() + 1.0, this.getZ());
            }
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();

        if (age > TOTAL_LIFETIME) {
            this.discard();
            return;
        }

        double gx = this.getX();
        double gy = getGroundY();
        double gz = this.getZ();

        // ── Act I: Small Light Particle ascending exactly 100 blocks into the darkening sky (Ticks 1–80) ──
        if (age == 1) {
            NetworkHandler.sendElementalCircle(sl, new Vec3(gx, gy + 0.12, gz), new Vec3(0, 1, 0),
                    ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.GROUND_SEAL,
                    3.5f, ASCENT_END_TICK + 10, 14);
            sl.playSound(null, gx, gy + 1.0, gz,
                    SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3.5f, 0.55f);
            sl.playSound(null, gx, gy + 1.0, gz,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.0f, 0.65f);
        } else if (age < ASCENT_END_TICK) {
            float frac = getAscentFraction(age);
            double orbY = gy + 0.35 + frac * (SKY_HEIGHT - 0.35);
            if (age % 2 == 0) {
                sl.sendParticles(ParticleTypes.END_ROD, gx, orbY, gz, 2, 0.08, 0.15, 0.08, 0.01);
            }
            if (age % 16 == 0) {
                float pitch = 0.65f + frac * 0.95f;
                sl.playSound(null, gx, gy + 12.0, gz,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.0f, pitch);
            }
        } else if (age == ASCENT_END_TICK) {
            // Arrived at exact +100.0 blocks! Halt in ominous stillness.
            sl.sendParticles(ParticleTypes.FLASH, gx, this.getY(), gz, 1, 0, 0, 0, 0);
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.HOSTILE, 4.5f, 0.75f);
        } else if (age == 95) {
            // Heartbeat pulse in the pitch-black eclipse before the sky gate opens
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 5.0f, 0.7f);
        }

        // ── Act II: 184-Block-Wide Central Sky Gate Inscription (Tick 108) & Cathedral Resonance (Tick 200) ──
        if (age == GATE_OPEN_TICK) {
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 5.0f, 0.85f);
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 5.0f, 0.55f);
            NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz), 220.0f, 0, 1.1f, 380);
        } else if (age == 202) {
            // Dramatic pause toll while the completed 184-block gate hangs in the dark sky
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 5.5f, 0.5f);
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 5.0f, 0.6f);
        }

        // ── Act III: Horizon-Spanning 430-Block Sky Shockwave & 100-Gate Awakening (Ticks 230–330) ──
        if (age == (int) SHOCKWAVE_START_TICK) {
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 5.5f, 0.65f);
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.5f, 0.55f);
            NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz), 260.0f, 120, 1.8f, 450);
        }

        // ── Pause 3: 100-Gate Menacing Lock-On Charge (Ticks 330–370) ──
        if (age == LOCKON_START_TICK + 6) {
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 5.0f, 1.15f);
        } else if (age == BARRAGE_START_TICK - 8) {
            sl.playSound(null, gx, gy + 25.0, gz,
                    SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 4.0f, 1.35f);
        }

        // ── Act IV: Fire the 1,000 Menacing Judgment Lances from the 100 Sky Circles (Ticks 370–750) ──
        if (age >= BARRAGE_START_TICK && age <= BARRAGE_END_TICK) {
            fireScheduledSatelliteLasers(sl, age);
        }

        // ── Act V: The Great Convergence (Ticks 750–842) & Eerie Dead Silence (Ticks 842–860) ──
        if (age == CHARGE_START_TICK) {
            sl.playSound(null, gx, gy + 20.0, gz,
                    SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 5.0f, 0.55f);
            sl.playSound(null, gx, gy + 20.0, gz,
                    SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 6.0f, 0.55f);
        } else if (age > CHARGE_START_TICK && age < SILENCE_START_TICK) {
            if (age % 12 == 0) {
                float chargeFrac = (age - CHARGE_START_TICK) / (float) (SILENCE_START_TICK - CHARGE_START_TICK);
                sl.playSound(null, gx, gy + 20.0, gz,
                        SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 4.5f, 0.55f + chargeFrac * 1.15f);
            }
            if (age % 25 == 0) {
                float chargeFrac = (age - CHARGE_START_TICK) / (float) (SILENCE_START_TICK - CHARGE_START_TICK);
                NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz),
                        260.0f, 0, 0.7f + chargeFrac * 1.3f, 360);
            }
        } else if (age == SILENCE_START_TICK) {
            // Pin-drop singularity lock right before the silence gap!
            sl.playSound(null, gx, gy + 20.0, gz,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 6.0f, 0.5f);
        }

        // ── Act VI: Colossal 64-Block Judgment Beam, Radius-80 Molten Crater, & 32 Erupting Meteors! ──
        if (age == BEAM_FIRE_TICK) {
            sl.playSound(null, gx, gy + 30.0, gz,
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 6.0f, 0.5f);
        }

        if (!cataclysmTriggered && age >= BEAM_IMPACT_TICK) {
            cataclysmTriggered = true;
            executeJudgmentCataclysm(sl);
        }

        // Sustained roaring tremor & ongoing beam AoE damage while the 64-block beam scours the crater!
        if (age > BEAM_IMPACT_TICK && age <= BEAM_END_TICK) {
            if (age % 18 == 0) {
                sl.playSound(null, gx, gy + 6.0, gz,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5.0f, 0.55f);
                NetworkHandler.sendBossImpactEffect(sl, new Vec3(gx, gy, gz), 260.0f, 0, 1.8f, 380);
            }
            if (age % 10 == 0) {
                applySustainedBeamDamage(sl);
            }
        }

        // Launch 32 blazing volcanic debris meteors HIGH into the dark sky in staggered waves!
        if (age >= BEAM_IMPACT_TICK + 6 && spawnedMeteorCount < ERUPTING_METEORS && (age - BEAM_IMPACT_TICK) % 2 == 0) {
            spawnEruptingDebrisMeteor(sl, spawnedMeteorCount++);
        }
    }

    private void fireScheduledSatelliteLasers(ServerLevel sl, int age) {
        SatelliteCircle[] sats = getSatellites();
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        double gx = this.getX();
        double gy = getGroundY();
        double gz = this.getZ();

        int firedThisTick = 0;
        for (int i = 0; i < sats.length; i++) {
            SatelliteCircle sc = sats[i];
            for (int s = 0; s < SHOTS_PER_SATELLITE; s++) {
                if (sc.shotTicks[s] == age) {
                    LightLaserProjectileEntity bolt = ModEntities.LIGHT_LASER_PROJECTILE.get().create(sl);
                    if (bolt == null) continue;

                    double sx = gx + sc.offsetX;
                    double sy = this.getY() + sc.offsetY - 0.8;
                    double sz = gz + sc.offsetZ;

                    // Menacing slightly angled spears raining across the entire 380-block judgment zone
                    double tx = gx + sc.offsetX * 0.85 + sc.aimJitterX[s];
                    double tz = gz + sc.offsetZ * 0.85 + sc.aimJitterZ[s];
                    Vec3 dir = new Vec3(tx - sx, gy - sy, tz - sz).normalize();

                    bolt.setPos(sx, sy, sz);
                    // Client handles 100% of flashy impact pillars & shockwave rings locally with zero packets!
                    bolt.configure(dir, LightLaserProjectileEntity.DEFAULT_SPEED, 16.0f, ownerId, false);
                    sl.addFreshEntity(bolt);

                    if (firedThisTick == 0 && (age % 2 == 0)) {
                        sl.playSound(null, sx, gy + 24.0, sz,
                                SoundEvents.TRIDENT_RETURN, SoundSource.HOSTILE, 2.4f, 1.45f + sl.random.nextFloat() * 0.3f);
                        sl.playSound(null, sx, gy + 24.0, sz,
                                SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.0f, 0.75f + sl.random.nextFloat() * 0.25f);
                    }
                    firedThisTick++;
                }
            }
        }
    }

    private void executeJudgmentCataclysm(ServerLevel sl) {
        Vec3 impactVec = new Vec3(this.getX(), getGroundY() + 0.5, this.getZ());

        // Earth-shattering layered divine detonation audio
        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8.0f, 0.5f);
        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 8.0f, 0.65f);
        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 7.0f, 0.55f);
        sl.playSound(null, impactVec.x, impactVec.y, impactVec.z,
                SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.HOSTILE, 7.0f, 0.6f);

        // Signature 340ms B&W Anime Impact Frame + 4.4° violent camera roar + 130-block LIGHT shockwave!
        NetworkHandler.sendBossImpactEffect(sl, impactVec, 320.0f, 340, 4.4f, 850);
        NetworkHandler.sendElementalCircle(sl, impactVec.add(0, 0.3, 0), new Vec3(0, 1, 0),
                ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                130.0f, 40, 4);

        // Spawn the Radius-80 (160-block diameter!) Molten Cataclysm Crater carver!
        MoltenCraterWorkerEntity crater = ModEntities.MOLTEN_CRATER_WORKER.get().create(sl);
        if (crater != null) {
            crater.setPos(impactVec.x, impactVec.y, impactVec.z);
            crater.setCraterData(SUPER_CRATER_RADIUS, 110); // Smooth 5.5s equal-area carving while beam roars!
            sl.addFreshEntity(crater);
        }

        // Massive initial cataclysm AoE judgment wave across the 80-block blast radius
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
                target.hurt(src, 65.0f * falloff);
                target.igniteForSeconds(8);
                double dx = target.getX() - impactVec.x;
                double dz = target.getZ() - impactVec.z;
                target.knockback(3.4 * falloff, -dx, -dz);
            }
        }

        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impactVec.x, impactVec.y + 2.0, impactVec.z,
                16, 12.0, 3.0, 12.0, 0.0);
    }

    private void applySustainedBeamDamage(ServerLevel sl) {
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        Entity owner = ownerId >= 0 ? sl.getEntity(ownerId) : null;
        DamageSource src = owner != null
                ? sl.damageSources().indirectMagic(this, owner)
                : sl.damageSources().magic();

        double beamR = 26.0; // Matches the blazing inner/mid Judgment Beam column!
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

        // Powerful volcanic ballistic fountain: arcs 55–85 blocks high into the dark sky before raining wide!
        double horizSpeed = 0.72 + sl.random.nextDouble() * 0.85;
        double vy = 1.95 + sl.random.nextDouble() * 0.85;
        Vec3 launchVel = new Vec3(Math.cos(baseAngle) * horizSpeed, vy, Math.sin(baseAngle) * horizSpeed);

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
        return distSq < 600.0 * 600.0;
    }

    private static final class ClientBridge {
        private static void triggerBeamImpact(double x, double y, double z) {
            net.ganyusbathwater.oririmod.client.render.world.MeteorImpactClientRenderer.spawnImpact(
                    x, y, z, 80.0f, false);
        }
    }
}
