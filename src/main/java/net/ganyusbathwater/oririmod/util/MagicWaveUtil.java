package net.ganyusbathwater.oririmod.util;

import net.ganyusbathwater.oririmod.entity.LaserBeamEntity;
import net.ganyusbathwater.oririmod.entity.MagicWaveEntity;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * MagicWaveUtil — factory methods for spawning the three wave attack patterns.
 *
 * <h2>Patterns</h2>
 * <ul>
 *   <li>{@link #spawnCircular}  — 16 waves in all 360°</li>
 *   <li>{@link #spawnCone}      — 7 waves in a widening ±45° fan</li>
 *   <li>{@link #spawnPlainWave} — 3 parallel waves</li>
 * </ul>
 *
 * <p>All patterns also spawn a single spinning magic circle flat on the ground
 * under the caster using the existing LaserBeamUtil clock-orbit system.</p>
 */
public final class MagicWaveUtil {

    /** How far (blocks) each wave spawns from the caster origin. */
    private static final double SPAWN_OFFSET = 2.0;

    private MagicWaveUtil() {}

    // ─────────────────────────────────────────────────────────────────────────
    // CIRCULAR — 360° ripple outward
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Spawns {@code count} waves evenly distributed around the full 360° circle.
     * Also spawns one flat spinning magic circle at caster ground level.
     *
     * @param origin  Caster foot position (Y = ground level)
     * @param count   Number of wave projectiles (suggest 16)
     * @param color   ARGB packed color
     * @param damage  Damage per mob contact
     * @param ownerId Server entity ID of caster (immune to damage)
     */
    public static void spawnCircular(ServerLevel level, Vec3 origin,
                                     int count, int color, float damage, int ownerId, int chargeTicks) {
        spawnWaveIndicator(level, origin, (byte) 4, color, chargeTicks, 0, 0, 0); // 4 = Expanding Circle
        spawnGroundCircle(level, origin, color);

        double angleStep = (2.0 * Math.PI) / count;
        for (int i = 0; i < count; i++) {
            double angle = i * angleStep;
            float dx = (float) Math.cos(angle);
            float dz = (float) Math.sin(angle);
            spawnWave(level, origin, dx, dz, color, damage, ownerId, chargeTicks);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CONE — widening fan in the caster's facing direction
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Spawns 13 waves in a ±45° fan around the given facing direction.
     * Because all waves travel straight, the fan naturally widens with distance.
     *
     * @param origin     Caster foot position
     * @param facingYaw  Caster's yaw angle in radians (Minecraft convention: 0 = south/+Z)
     */
    public static void spawnCone(ServerLevel level, Vec3 origin, float facingYaw,
                                 int color, float damage, int ownerId, int chargeTicks) {
        spawnWaveIndicator(level, origin, (byte) 5, color, chargeTicks, facingYaw, 0, 0); // 5 = Expanding Cone
        spawnGroundCircle(level, origin, color);

        // 13 waves: every 7.5° from -45° to +45°
        float[] offsetsDeg = { 
            -45f, -37.5f, -30f, -22.5f, -15f, -7.5f, 
            0f, 
            7.5f, 15f, 22.5f, 30f, 37.5f, 45f 
        };
        for (float deg : offsetsDeg) {
            float rad = facingYaw + (float) Math.toRadians(deg);
            float dx  = (float) Math.sin(rad);
            float dz  = (float) Math.cos(rad);
            spawnWave(level, origin, dx, dz, color, damage, ownerId, chargeTicks);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PLAIN WAVE — 3 parallel waves
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Spawns 3 parallel waves in the caster's facing direction, side-by-side.
     *
     * @param facingYaw  Caster's yaw angle in radians
     */
    public static void spawnPlainWave(ServerLevel level, Vec3 origin, float facingYaw,
                                      int color, float damage, int ownerId, int chargeTicks) {
        spawnWaveIndicator(level, origin, (byte) 6, color, chargeTicks, facingYaw, 0, 0); // 6 = Expanding Plain
        spawnGroundCircle(level, origin, color);

        float dx = (float) Math.sin(facingYaw);
        float dz = (float) Math.cos(facingYaw);

        // Right-perpendicular vector for lateral spread
        float rx = -dz;
        float rz =  dx;

        // 3 waves: center, 0.75 left, 0.75 right
        float[] spreads = { 0f, 0.75f, -0.75f };
        for (float spread : spreads) {
            Vec3 lateralOrigin = origin.add(rx * spread, 0, rz * spread);
            spawnWave(level, lateralOrigin, dx, dz, color, damage, ownerId, chargeTicks);
        }
    }

    /**
     * Spawns a Blizza 360-deg Tidal Frost Wave ring with custom speed, rotation offset, ColdAura stacks,
     * and Noxus faction immunity.
     */
    public static void spawnCircularFrost(ServerLevel level, Vec3 origin, int count, float angleOffsetRad,
                                          int color, float damage, float speed, int ownerId,
                                          boolean noxusOwned, int chargeTicks, int coldAuraStacks) {
        if (chargeTicks > 0) {
            spawnWaveIndicator(level, origin, (byte) 4, color, chargeTicks, 0, 0, 0);
        }
        spawnGroundCircle(level, origin, color, 80);

        double angleStep = (2.0 * Math.PI) / count;
        for (int i = 0; i < count; i++) {
            double angle = i * angleStep + angleOffsetRad;
            float dx = (float) Math.cos(angle);
            float dz = (float) Math.sin(angle);
            spawnConfiguredWave(level, origin, dx, dz, color, damage, speed, ownerId, noxusOwned, chargeTicks, coldAuraStacks);
        }
    }

    /**
     * Spawns a Blizza Frost Wave Cone fan aimed along {@code facingYaw} with custom speed, ColdAura stacks,
     * and Noxus faction immunity.
     */
    public static void spawnConeFrost(ServerLevel level, Vec3 origin, float facingYaw, int waveCount,
                                      float halfSpreadDeg, int color, float damage, float speed, int ownerId,
                                      boolean noxusOwned, int chargeTicks, int coldAuraStacks) {
        if (chargeTicks > 0) {
            spawnWaveIndicator(level, origin, (byte) 5, color, chargeTicks, facingYaw, 0, 0);
        }
        spawnGroundCircle(level, origin, color, 70);

        int n = Math.max(1, waveCount);
        for (int i = 0; i < n; i++) {
            float t = (n == 1) ? 0.0f : ((2.0f * i / (n - 1)) - 1.0f); // -1 .. +1
            float rad = facingYaw + (float) Math.toRadians(t * halfSpreadDeg);
            float dx = (float) Math.sin(rad);
            float dz = (float) Math.cos(rad);
            spawnConfiguredWave(level, origin, dx, dz, color, damage, speed, ownerId, noxusOwned, chargeTicks, coldAuraStacks);
        }
    }

    /**
     * Spawns one rotating spiral-vortex step of slow frost waves (used by Blizza's Last Breath
     * and the holdable Wave: Vortex mode on the Boss Attack Debug Wand).
     *
     * <p>Designed to be called every tick with a small {@code angleStepDeg} (e.g. 3.2°) and
     * {@code arms = 2} so consecutive waves stay tightly linked into two continuous spiral lines
     * even after traveling far outward.</p>
     */
    public static void spawnVortexPulse(ServerLevel level, Vec3 origin, int stepIndex,
                                        int arms, float angleStepDeg, int color,
                                        float damage, float speed, int ownerId,
                                        boolean noxusOwned, int coldAuraStacks) {
        int armCount = Math.max(1, arms);
        double baseAngle = Math.toRadians(stepIndex * angleStepDeg);
        double armSpacing = (2.0 * Math.PI) / armCount;

        for (int i = 0; i < armCount; i++) {
            double angle = baseAngle + i * armSpacing;
            float dx = (float) Math.cos(angle);
            float dz = (float) Math.sin(angle);
            MagicWaveEntity wave = ModEntities.MAGIC_WAVE.get().create(level);
            if (wave == null) continue;

            wave.setPos(origin.x + dx * 1.35, origin.y, origin.z + dz * 1.35);
            wave.setDirection(dx, dz);
            wave.setWaveColor(color);
            wave.setWaveDamage(damage);
            wave.setWaveSpeed(speed);
            wave.setMaxLifetime(125); // ~16.25-block travel at 0.13 blocks/tick
            wave.setOwnerId(ownerId);
            wave.setNoxusOwned(noxusOwned);
            wave.setChargeTicks(0);
            wave.setColdAuraStacks(coldAuraStacks);
            level.addFreshEntity(wave);
        }
    }

    /**
     * Spawns a flat ground magic circle with custom lifetime (e.g. for Blizza's 20s Last Breath vortex).
     */
    public static void spawnVortexGroundCircle(ServerLevel level, Vec3 origin, int color, int lifetimeTicks) {
        spawnGroundCircle(level, origin, color, lifetimeTicks);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ILLAGER SPECIAL — Delayed Evoker Fangs Cone (tightened to avoid entity lag)
    // ─────────────────────────────────────────────────────────────────────────
    
    public static void spawnIllagerSpecial(ServerLevel level, Vec3 origin, float facingYaw, int ownerId, int chargeDelay) {
        int LIGHT_BLUE = 0xFF_4FC3F7;
        spawnWaveIndicator(level, origin, (byte) 5, LIGHT_BLUE, chargeDelay, facingYaw, 0, 0);
        
        LaserBeamUtil.LaserBeamConfig config = new LaserBeamUtil.LaserBeamConfig(
                origin, origin, 0.52f, LIGHT_BLUE, 80, 0f, 0, -1, 0, true
        );
        LaserBeamEntity beam = LaserBeamUtil.unleash(level, config);
        if (beam != null) {
            beam.setSilent(true);
            beam.setCoreHidden(true);
            beam.setUseWaveCircle(true);
        }

        float fX = (float) Math.sin(facingYaw);
        float fZ = (float) Math.cos(facingYaw);
        float rX = -fZ;
        float rZ = fX;

        // Compact 18-block cone (~66 fangs instead of 1,640) — crisp, readable, zero TPS spike
        int numRows = 18;
        float rowSpacing = 1.0f;
        net.minecraft.world.entity.LivingEntity owner = (level.getEntity(ownerId) instanceof net.minecraft.world.entity.LivingEntity le) ? le : null;

        for (int i = 0; i < numRows; i++) {
            int warmupDelay = chargeDelay + (int) (i * 2.0f);
            float distance = (i + 1) * rowSpacing;
            int fangCount = 1 + (i / 3); // 1 -> 7 fangs wide
            float space = 1.25f;
            float span = (fangCount - 1) * space;
            float startLateral = -span / 2.0f;

            for (int j = 0; j < fangCount; j++) {
                float lateralOffset = startLateral + j * space;
                double targetX = origin.x + fX * distance + rX * lateralOffset;
                double targetZ = origin.z + fZ * distance + rZ * lateralOffset;
                double targetY = findFloorY(level, targetX, origin.y, targetZ);

                net.minecraft.world.entity.projectile.EvokerFangs fang = new net.minecraft.world.entity.projectile.EvokerFangs(
                        level, targetX, targetY, targetZ, facingYaw, warmupDelay, owner
                );
                level.addFreshEntity(fang);
            }
        }
    }

    private static double findFloorY(ServerLevel level, double x, double startY, double z) {
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(x, startY + 1.0, z);
        for (int i = 0; i < 5; i++) { // Trace up to 4 blocks down
            net.minecraft.world.level.block.state.BlockState stateBelow = level.getBlockState(pos.below());
            if (stateBelow.isSolidRender(level, pos.below()) || !stateBelow.getCollisionShape(level, pos.below()).isEmpty()) {
                return pos.getY();
            }
            pos = pos.below();
        }
        return startY; // Fallback
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private static void spawnWave(ServerLevel level, Vec3 origin,
                                   float dx, float dz,
                                   int color, float damage, int ownerId, int chargeTicks) {
        spawnConfiguredWave(level, origin, dx, dz, color, damage, MagicWaveEntity.SPEED, ownerId, false, chargeTicks, 0);
    }

    private static void spawnConfiguredWave(ServerLevel level, Vec3 origin,
                                             float dx, float dz,
                                             int color, float damage, float speed, int ownerId,
                                             boolean noxusOwned, int chargeTicks, int coldAuraStacks) {
        MagicWaveEntity wave = ModEntities.MAGIC_WAVE.get().create(level);
        if (wave == null) return;

        Vec3 spawnPos = origin.add(dx * SPAWN_OFFSET, 0, dz * SPAWN_OFFSET);
        wave.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        wave.setDirection(dx, dz);
        wave.setWaveColor(color);
        wave.setWaveDamage(damage);
        wave.setWaveSpeed(speed);
        wave.setOwnerId(ownerId);
        wave.setNoxusOwned(noxusOwned);
        wave.setChargeTicks(chargeTicks);
        wave.setColdAuraStacks(coldAuraStacks);
        level.addFreshEntity(wave);
    }

    /**
     * Spawns a flat, slowly-spinning magic circle on the ground beneath the caster.
     */
    private static void spawnGroundCircle(ServerLevel level, Vec3 origin, int color) {
        spawnGroundCircle(level, origin, color, 400);
    }

    private static void spawnGroundCircle(ServerLevel level, Vec3 origin, int color, int lifetimeTicks) {
        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                level, origin.add(0, 0.10, 0), new Vec3(0, 1, 0),
                ElementalMagicCircleType.WATER, ElementalMagicCircleType.Mode.GROUND_SEAL,
                2.8f, Math.max(24, lifetimeTicks), 12);
    }

    private static void spawnWaveIndicator(ServerLevel level, Vec3 origin, byte type, int color, int chargeTicks, float p1, float p2, float p3) {
        if (chargeTicks <= 0) return;
        LaserBeamUtil.LaserBeamConfig config = new LaserBeamUtil.LaserBeamConfig(
                origin, origin,
                0f, color, chargeTicks, 0f, 0, -1, chargeTicks, true
        );
        LaserBeamEntity beam = LaserBeamUtil.unleash(level, config);
        if (beam != null) {
            beam.setIndicatorType(type, p1, p2, p3);
        }
    }
}
