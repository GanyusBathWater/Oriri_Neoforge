package net.ganyusbathwater.oririmod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * MagicWaveEntity — a low, ground-skimming V-blade magical shockwave projectile.
 *
 * <h2>Performance & Hitbox Design</h2>
 * <ul>
 *   <li>Uses direct single-column ground-hugging physics instead of full {@code Entity.move()} + fluid/portal baseTick scans.</li>
 *   <li>Caches all synced properties and precomputed 2-wing OBB axes to eliminate per-tick data-map lookups and trig math.</li>
 *   <li>Uses client-side dead-reckoning so sparse network updates ({@code updateInterval(10)}) still animate smoothly.</li>
 *   <li>Collision uses two thin 45°-swept oriented rectangles (OBBs) matching ONLY the visible V-blade wings.</li>
 * </ul>
 */
public class MagicWaveEntity extends Entity {

    // ── Shared Gameplay & Renderer Constants ──────────────────────────────────
    public static final float SPEED           = 0.15f;
    public static final int   MAX_LIFETIME    = 400;
    public static final int   FADE_TICKS      = 20;

    // Shared 2-wing OBB hitbox geometry (matches MagicWaveRenderer core V-blade texture)
    public static final float WING_SPAN       = 0.82f;
    public static final float WING_HALF_THICK = 0.08f;
    public static final float WAVE_MIN_Y      = 0.0f;
    public static final float WAVE_MAX_Y      = 0.42f; // Matches opaque wave.png peak; cleanly jumpable even while slowed

    private static final double INV_SQRT_2      = 0.7071067811865476;
    private static final double WING_HALF_LEN   = WING_SPAN * INV_SQRT_2;

    // ── Synced data ────────────────────────────────────────────────────────────
    private static final EntityDataAccessor<Integer> WAVE_COLOR =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DIR_X =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DIR_Z =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> OWNER_ID =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHARGE_TICKS =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WAVE_SPEED =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MAX_LIFETIME_DATA =
            SynchedEntityData.defineId(MagicWaveEntity.class, EntityDataSerializers.INT);

    // ── Cached hot-path fields (zero entityData lookups in tick/render) ───────
    private int   cachedColor       = 0xFF_AA00FF;
    private float cachedDirX        = 0f;
    private float cachedDirZ        = 1f;
    private float cachedDamage      = 4f;
    private int   cachedOwnerId     = -1;
    private int   cachedChargeTicks = 0;
    private float cachedSpeed       = SPEED;
    private int   cachedMaxLifetime = MAX_LIFETIME;

    // Precomputed 2-wing OBB local axes & center offsets (recomputed only when direction changes)
    private double rwUx, rwUz, rwNx, rwNz, rwOffX, rwOffZ;
    private double lwUx, lwUz, lwNx, lwNz, lwOffX, lwOffZ;

    // ── Local runtime state ───────────────────────────────────────────────────
    private int ageTicks = 0;
    private int coldAuraStacks = 0;
    private boolean noxusOwned = false;
    private boolean resolvedOwnerNoxus = false;
    private boolean ownerIsNoxusCached = false;
    private double verticalVel = 0.0;

    // Client-side dead-reckoning lerp state (smooths sparse server sync packets)
    private int lerpSteps = 0;
    private double lerpTargetX, lerpTargetY, lerpTargetZ;

    // Reusable scratch objects to avoid per-tick heap allocations
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();
    private final List<LivingEntity> hitBuffer = new ArrayList<>(4);

    // ─────────────────────────────────────────────────────────────────────────
    public MagicWaveEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true; // Custom lightweight ground-skimming physics
        this.setNoGravity(true);
        recomputeWingGeometry();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WAVE_COLOR, 0xFF_AA00FF);
        builder.define(DIR_X, 0f);
        builder.define(DIR_Z, 1f);
        builder.define(DAMAGE, 4f);
        builder.define(OWNER_ID, -1);
        builder.define(CHARGE_TICKS, 0);
        builder.define(WAVE_SPEED, SPEED);
        builder.define(MAX_LIFETIME_DATA, MAX_LIFETIME);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WAVE_COLOR.equals(key)) {
            this.cachedColor = this.entityData.get(WAVE_COLOR);
        } else if (DIR_X.equals(key) || DIR_Z.equals(key)) {
            this.cachedDirX = this.entityData.get(DIR_X);
            this.cachedDirZ = this.entityData.get(DIR_Z);
            recomputeWingGeometry();
        } else if (DAMAGE.equals(key)) {
            this.cachedDamage = this.entityData.get(DAMAGE);
        } else if (OWNER_ID.equals(key)) {
            this.cachedOwnerId = this.entityData.get(OWNER_ID);
            this.resolvedOwnerNoxus = false;
        } else if (CHARGE_TICKS.equals(key)) {
            this.cachedChargeTicks = this.entityData.get(CHARGE_TICKS);
        } else if (WAVE_SPEED.equals(key)) {
            this.cachedSpeed = this.entityData.get(WAVE_SPEED);
        } else if (MAX_LIFETIME_DATA.equals(key)) {
            this.cachedMaxLifetime = this.entityData.get(MAX_LIFETIME_DATA);
        }
    }

    private void recomputeWingGeometry() {
        double fX = this.cachedDirX;
        double fZ = this.cachedDirZ;
        double rX = -fZ;
        double rZ = fX;

        // Right wing: (0,0) -> (+r - f) * WING_SPAN
        this.rwUx   = (rX - fX) * INV_SQRT_2;
        this.rwUz   = (rZ - fZ) * INV_SQRT_2;
        this.rwNx   = -this.rwUz;
        this.rwNz   =  this.rwUx;
        this.rwOffX = this.rwUx * WING_HALF_LEN;
        this.rwOffZ = this.rwUz * WING_HALF_LEN;

        // Left wing: (0,0) -> (-r - f) * WING_SPAN
        this.lwUx   = (-rX - fX) * INV_SQRT_2;
        this.lwUz   = (-rZ - fZ) * INV_SQRT_2;
        this.lwNx   = -this.lwUz;
        this.lwNz   =  this.lwUx;
        this.lwOffX = this.lwUx * WING_HALF_LEN;
        this.lwOffZ = this.lwUz * WING_HALF_LEN;

        // Align vanilla yRot with actual travel vector so F3+B blue sightline points forward
        float yaw = (float) Math.toDegrees(Math.atan2(-fX, fZ));
        this.setYRot(yaw);
        this.yRotO = yaw;
    }

    // ── Public setters ─────────────────────────────────────────────────────────
    public void setWaveColor(int argb) {
        this.cachedColor = argb;
        this.entityData.set(WAVE_COLOR, argb);
    }

    public void setDirection(float dx, float dz) {
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len > 1e-5f) {
            dx /= len;
            dz /= len;
        }
        this.cachedDirX = dx;
        this.cachedDirZ = dz;
        this.entityData.set(DIR_X, dx);
        this.entityData.set(DIR_Z, dz);
        recomputeWingGeometry();
    }

    public void setWaveDamage(float dmg) {
        this.cachedDamage = dmg;
        this.entityData.set(DAMAGE, dmg);
    }

    public void setOwnerId(int id) {
        this.cachedOwnerId = id;
        this.resolvedOwnerNoxus = false;
        this.entityData.set(OWNER_ID, id);
    }

    public void setChargeTicks(int ticks) {
        this.cachedChargeTicks = ticks;
        this.entityData.set(CHARGE_TICKS, ticks);
    }

    public void setWaveSpeed(float speed) {
        this.cachedSpeed = speed;
        this.entityData.set(WAVE_SPEED, speed);
    }

    public void setMaxLifetime(int ticks) {
        int clamped = Math.max(20, ticks);
        this.cachedMaxLifetime = clamped;
        this.entityData.set(MAX_LIFETIME_DATA, clamped);
    }

    public void setColdAuraStacks(int stacks) { this.coldAuraStacks = stacks; }
    public void setNoxusOwned(boolean noxusOwned) {
        this.noxusOwned = noxusOwned;
        if (noxusOwned) {
            this.ownerIsNoxusCached = true;
            this.resolvedOwnerNoxus = true;
        }
    }

    // ── Public getters (hot-path cached for renderer) ─────────────────────────
    public int   getWaveColor()   { return cachedColor; }
    public float getDirX()        { return cachedDirX; }
    public float getDirZ()        { return cachedDirZ; }
    public int   getAgeTicks()    { return ageTicks; }
    public int   getChargeTicks() { return cachedChargeTicks; }
    public int   getMaxLifetime() { return cachedMaxLifetime; }

    // ── Client smooth dead-reckoning for sparse server syncs ──────────────────
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpTargetX = x;
        this.lerpTargetY = y;
        this.lerpTargetZ = z;
        this.lerpSteps = Math.max(2, Math.min(steps, 4));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Tick (fast path — skips unnecessary fluid/portal/fire/Entity.move scans)
    // ─────────────────────────────────────────────────────────────────────────
    @Override
    public void tick() {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
        this.tickCount++;
        this.firstTick = false;

        ageTicks++;

        if (this.level().isClientSide) {
            if (ageTicks < cachedChargeTicks) {
                return;
            }
            double nextX = this.getX() + cachedDirX * cachedSpeed;
            double nextY = this.getY();
            double nextZ = this.getZ() + cachedDirZ * cachedSpeed;

            if (lerpSteps > 0) {
                // Advance the server sync target along the wave velocity so dead-reckoning never lags behind
                lerpTargetX += cachedDirX * cachedSpeed;
                lerpTargetZ += cachedDirZ * cachedSpeed;
                double inv = 1.0 / lerpSteps;
                nextX += (lerpTargetX - nextX) * inv;
                nextY += (lerpTargetY - nextY) * inv;
                nextZ += (lerpTargetZ - nextZ) * inv;
                lerpSteps--;
            }
            this.setPos(nextX, nextY, nextZ);
            return;
        }

        // Server-side authoritative logic
        if (ageTicks < cachedChargeTicks) {
            return;
        }

        if (ageTicks >= cachedMaxLifetime + cachedChargeTicks || this.getY() < this.level().getMinBuildHeight() - 16) {
            this.discard();
            return;
        }

        if (!stepGroundSkimmingMove()) {
            this.discard();
            return;
        }

        // Slow waves only move ~0.26 blocks in 2 ticks (well below a 0.60-wide player),
        // so checking collision on alternating ticks halves entity-tree queries with zero tunneling.
        if (cachedSpeed > 0.20f || (ageTicks & 1) == 0) {
            applyWaveDamage();
        }
    }

    /**
     * Ultra-lightweight single-column ground-skimming step.
     * Replaces {@code Entity.move(MoverType.SELF, ...)} to eliminate VoxelShape sweeps,
     * entity-collision lookups, and checkInsideBlocks calls.
     *
     * @return {@code false} if the wave collided with a solid wall and should discard.
     */
    private boolean stepGroundSkimmingMove() {
        Level level = this.level();
        double nextX = this.getX() + cachedDirX * cachedSpeed;
        double nextZ = this.getZ() + cachedDirZ * cachedSpeed;
        double curY  = this.getY();

        int bx = Mth.floor(nextX);
        int bz = Mth.floor(nextZ);
        int baseY = Mth.floor(curY + 0.05);

        // 1. Check block at wave feet level (allow stepping up slabs / snow layers <= 0.60 blocks)
        scratchPos.set(bx, baseY, bz);
        BlockState feetState = level.getBlockState(scratchPos);
        boolean landed = false;
        double nextY = curY;

        if (!feetState.isAir()) {
            VoxelShape feetShape = feetState.getCollisionShape(level, scratchPos);
            if (!feetShape.isEmpty()) {
                double topY = baseY + feetShape.max(Direction.Axis.Y);
                if (topY - curY > 0.60) {
                    return false; // Solid wall ahead
                }
                nextY = topY;
                verticalVel = 0.0;
                landed = true;
            }
        }

        // 2. Check head clearance directly above nextY (so upper slabs / low walls stop the wave)
        int headY = Mth.floor(nextY + 0.32);
        if (headY != baseY || landed) {
            scratchPos.set(bx, headY, bz);
            BlockState headState = level.getBlockState(scratchPos);
            if (!headState.isAir()) {
                VoxelShape headShape = headState.getCollisionShape(level, scratchPos);
                if (!headShape.isEmpty()) {
                    double minSolidY = headY + headShape.min(Direction.Axis.Y);
                    if (minSolidY < nextY + 0.35) {
                        return false; // Blocked above step-up
                    }
                }
            }
        }

        // 3. Support / gravity check when not stepping onto a raised block
        if (!landed) {
            int belowY = Mth.floor(nextY - 0.06);
            scratchPos.set(bx, belowY, bz);
            BlockState belowState = level.getBlockState(scratchPos);
            double supportTopY = Double.NEGATIVE_INFINITY;
            if (!belowState.isAir()) {
                VoxelShape belowShape = belowState.getCollisionShape(level, scratchPos);
                if (!belowShape.isEmpty()) {
                    supportTopY = belowY + belowShape.max(Direction.Axis.Y);
                }
            }

            if (supportTopY >= nextY - 0.12 && supportTopY <= nextY + 0.06) {
                nextY = supportTopY;
                verticalVel = 0.0;
            } else {
                verticalVel = Math.max(verticalVel - 0.08, -0.65);
                nextY += verticalVel;
                if (supportTopY > Double.NEGATIVE_INFINITY && nextY <= supportTopY) {
                    nextY = supportTopY;
                    verticalVel = 0.0;
                }
            }
        }

        this.setPos(nextX, nextY, nextZ);
        return true;
    }

    private void applyWaveDamage() {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        if (!resolvedOwnerNoxus) {
            Entity owner = cachedOwnerId >= 0 ? serverLevel.getEntity(cachedOwnerId) : null;
            ownerIsNoxusCached = this.noxusOwned
                    || net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(owner);
            resolvedOwnerNoxus = true;
        }

        final double wx = this.getX();
        final double wy = this.getY();
        final double wz = this.getZ();

        final double rwCx = wx + rwOffX;
        final double rwCz = wz + rwOffZ;
        final double lwCx = wx + lwOffX;
        final double lwCz = wz + lwOffZ;

        final double waveMinY = wy + WAVE_MIN_Y;
        final double waveMaxY = wy + WAVE_MAX_Y;

        AABB broadSearchBox = new AABB(
                wx - 1.15, waveMinY - 0.05, wz - 1.15,
                wx + 1.15, waveMaxY + 0.05, wz + 1.15);

        hitBuffer.clear();
        serverLevel.getEntities(
                EntityTypeTest.forClass(LivingEntity.class),
                broadSearchBox,
                e -> {
                    if (!e.isAlive() || e.getId() == cachedOwnerId) return false;
                    if (ownerIsNoxusCached && net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(e)) {
                        return false;
                    }

                    AABB eb = e.getBoundingBox();
                    if (eb.minY >= waveMaxY || eb.maxY <= waveMinY) return false;

                    // Target XZ box (slightly inset by 0.04 so empty-air grazes don't clip)
                    double eCx = (eb.minX + eb.maxX) * 0.5;
                    double eCz = (eb.minZ + eb.maxZ) * 0.5;
                    double eHx = Math.max(0.05, (eb.maxX - eb.minX) * 0.5 - 0.04);
                    double eHz = Math.max(0.05, (eb.maxZ - eb.minZ) * 0.5 - 0.04);

                    return intersectsWingObb(eCx, eCz, eHx, eHz, rwCx, rwCz, rwUx, rwUz, rwNx, rwNz, WING_HALF_LEN, WING_HALF_THICK)
                            || intersectsWingObb(eCx, eCz, eHx, eHz, lwCx, lwCz, lwUx, lwUz, lwNx, lwNz, WING_HALF_LEN, WING_HALF_THICK);
                },
                hitBuffer,
                4);

        if (!hitBuffer.isEmpty()) {
            Entity owner = cachedOwnerId >= 0 ? serverLevel.getEntity(cachedOwnerId) : null;
            DamageSource src = owner != null
                    ? serverLevel.damageSources().indirectMagic(this, owner)
                    : serverLevel.damageSources().magic();
            for (int i = 0; i < hitBuffer.size(); i++) {
                LivingEntity target = hitBuffer.get(i);
                target.hurt(src, cachedDamage);
                if (coldAuraStacks > 0) {
                    net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity.applyColdAura(target, coldAuraStacks);
                    serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                            target.getX(), target.getY() + 0.9, target.getZ(), 6, 0.30, 0.30, 0.30, 0.04);
                }
            }
            hitBuffer.clear();
            this.discard();
        }
    }

    /**
     * Exact 2D Separating Axis Theorem intersection between an entity's horizontal AABB
     * and one thin oriented rectangle (OBB) representing a single V-wave wing.
     */
    private static boolean intersectsWingObb(
            double eCx, double eCz, double eHx, double eHz,
            double oCx, double oCz,
            double uX, double uZ, double nX, double nZ,
            double halfL, double halfT) {
        double dx = eCx - oCx;
        double dz = eCz - oCz;

        // World X & Z axes
        if (Math.abs(dx) > eHx + halfL * Math.abs(uX) + halfT * Math.abs(nX)) return false;
        if (Math.abs(dz) > eHz + halfL * Math.abs(uZ) + halfT * Math.abs(nZ)) return false;

        // Wing length axis (U) and thin normal axis (N)
        double projU = Math.abs(dx * uX + dz * uZ);
        if (projU > halfL + eHx * Math.abs(uX) + eHz * Math.abs(uZ)) return false;

        double projN = Math.abs(dx * nX + dz * nZ);
        return projN <= halfT + eHx * Math.abs(nX) + eHz * Math.abs(nZ);
    }

    // ── NBT ───────────────────────────────────────────────────────────────────
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("WaveColor", cachedColor);
        tag.putFloat("DirX", cachedDirX);
        tag.putFloat("DirZ", cachedDirZ);
        tag.putFloat("Damage", cachedDamage);
        tag.putInt("OwnerId", cachedOwnerId);
        tag.putInt("ChargeTicks", cachedChargeTicks);
        tag.putFloat("WaveSpeed", cachedSpeed);
        tag.putInt("MaxLifetime", cachedMaxLifetime);
        tag.putInt("ColdAuraStacks", coldAuraStacks);
        tag.putBoolean("NoxusOwned", noxusOwned);
        tag.putInt("AgeTicks", ageTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        setWaveColor(tag.getInt("WaveColor"));
        setDirection(tag.getFloat("DirX"), tag.getFloat("DirZ"));
        setWaveDamage(tag.getFloat("Damage"));
        setOwnerId(tag.getInt("OwnerId"));
        setChargeTicks(tag.getInt("ChargeTicks"));
        if (tag.contains("WaveSpeed")) {
            setWaveSpeed(tag.getFloat("WaveSpeed"));
        }
        if (tag.contains("MaxLifetime")) {
            setMaxLifetime(tag.getInt("MaxLifetime"));
        }
        coldAuraStacks = tag.getInt("ColdAuraStacks");
        setNoxusOwned(tag.getBoolean("NoxusOwned"));
        ageTicks = tag.getInt("AgeTicks");
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 56 * 56;
    }
}
