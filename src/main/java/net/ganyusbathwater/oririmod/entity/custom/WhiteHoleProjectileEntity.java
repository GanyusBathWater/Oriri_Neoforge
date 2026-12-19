package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.damage.ModDamageTypes;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * High-velocity glowing projectile spat out by the Skybox White Hole during the White Hole Rain boss attack.
 *
 * <p>Spawns at handoff distance with exact velocity matching the far-sky approach streak, streaks into
 * the ground with raycast step collision (preventing tunneling at high speeds), and detonates with
 * armor-ignoring damage, radial knockback, and a visual shockwave—without destroying blocks.</p>
 */
public class WhiteHoleProjectileEntity extends Entity {

    private static final int MAX_LIFETIME_TICKS = 100;
    private static final double IMPACT_RADIUS = 6.5;

    private static final EntityDataAccessor<Integer> RING_COLOR =
            SynchedEntityData.defineId(WhiteHoleProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INNER_COLOR =
            SynchedEntityData.defineId(WhiteHoleProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OUTER_COLOR =
            SynchedEntityData.defineId(WhiteHoleProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SCALE =
            SynchedEntityData.defineId(WhiteHoleProjectileEntity.class, EntityDataSerializers.FLOAT);

    public WhiteHoleProjectileEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public WhiteHoleProjectileEntity(Level level, Vec3 pos, Vec3 velocity, int ringColor, int innerColor, int outerColor, float scale) {
        this(ModEntities.WHITE_HOLE_PROJECTILE.get(), level);
        this.setPos(pos.x, pos.y, pos.z);
        this.xo = pos.x;
        this.yo = pos.y;
        this.zo = pos.z;
        this.setDeltaMovement(velocity);
        this.setColors(ringColor, innerColor, outerColor);
        this.setScale(scale);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RING_COLOR, SingularityEntity.DEFAULT_RING_COLOR);
        builder.define(INNER_COLOR, SingularityEntity.DEFAULT_INNER_COLOR);
        builder.define(OUTER_COLOR, SingularityEntity.DEFAULT_OUTER_COLOR);
        builder.define(SCALE, 1.0f);
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 pos = this.position();
        Vec3 vel = this.getDeltaMovement();
        Vec3 nextPos = pos.add(vel);

        if (!this.level().isClientSide) {
            // Instantly discard any stale projectile if the White Hole Rain attack is no longer active
            if (!net.ganyusbathwater.oririmod.events.world.WhiteHoleBarrageManager.isBarrageActive()) {
                this.discard();
                return;
            }

            // Swept block raycast so high-velocity shards never tunnel through terrain
            BlockHitResult hit = this.level().clip(new ClipContext(
                    pos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this
            ));
            if (hit.getType() != HitResult.Type.MISS) {
                detonate(hit.getLocation());
                return;
            }

            // Direct entity hit check along the swept segment
            AABB sweepBox = this.getBoundingBox().expandTowards(vel).inflate(0.8);
            List<Entity> hitEntities = this.level().getEntities(this, sweepBox,
                    e -> e instanceof LivingEntity living && living.isAlive()
                            && !(living instanceof Player p && (p.isCreative() || p.isSpectator())));
            if (!hitEntities.isEmpty()) {
                detonate(nextPos);
                return;
            }

            if (this.tickCount >= MAX_LIFETIME_TICKS || nextPos.y < this.level().getMinBuildHeight() - 16) {
                this.discard();
                return;
            }
        }

        this.setPos(nextPos.x, nextPos.y, nextPos.z);
    }

    private void detonate(Vec3 impactPos) {
        if (!(this.level() instanceof ServerLevel sl)) {
            this.discard();
            return;
        }

        // Armor-ignoring damage + radial knockback (NO block destruction)
        AABB box = new AABB(
                impactPos.x - IMPACT_RADIUS, impactPos.y - IMPACT_RADIUS, impactPos.z - IMPACT_RADIUS,
                impactPos.x + IMPACT_RADIUS, impactPos.y + IMPACT_RADIUS, impactPos.z + IMPACT_RADIUS
        );
        List<Entity> nearby = sl.getEntities(this, box, e -> e instanceof LivingEntity living && living.isAlive());
        DamageSource dmgSource = ModDamageTypes.getSingularityDamage(sl, this);

        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity living)) continue;
            Vec3 targetCenter = living.getBoundingBox().getCenter();
            Vec3 diff = targetCenter.subtract(impactPos);
            double dist = diff.length();
            if (dist > IMPACT_RADIUS) continue;

            double falloff = 1.0 - (dist / IMPACT_RADIUS);
            Vec3 pushDir = dist > 0.05 ? diff.scale(1.0 / dist) : new Vec3(0.0, 1.0, 0.0);

            if (!(living instanceof Player p && (p.isSpectator() || (p.isCreative() && p.getAbilities().flying)))) {
                double kb = (0.55 + 0.75 * falloff);
                living.setDeltaMovement(living.getDeltaMovement().add(
                        pushDir.x * kb,
                        Math.max(0.32, pushDir.y * kb + 0.38 * falloff),
                        pushDir.z * kb
                ));
                living.hurtMarked = true;
            }

            if (!(living instanceof Player p && (p.isCreative() || p.isSpectator()))) {
                float dmg = (float) (3.0 + 6.0 * falloff);
                living.hurt(dmgSource, dmg);
            }
        }

        // Visual shockwave ring + cosmic impact sound (no block damage)
        NetworkHandler.sendElementalCircle(
                sl,
                impactPos.add(0.0, 0.18, 0.0),
                new Vec3(0.0, 1.0, 0.0),
                ElementalMagicCircleType.LIGHT,
                ElementalMagicCircleType.Mode.SHOCKWAVE_RING,
                (float) (IMPACT_RADIUS * 0.95),
                14,
                3
        );
        sl.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE,
                1.1f, 1.15f + sl.random.nextFloat() * 0.25f);
        sl.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.HOSTILE,
                0.95f, 0.72f + sl.random.nextFloat() * 0.2f);

        // Broadcast lightweight client-side impact flash burst
        net.ganyusbathwater.oririmod.events.world.WhiteHoleBarrageManager.broadcastImpactFlash(
                impactPos, getRingColor(), getInnerColor(), getScale()
        );

        this.discard();
    }

    @Override
    public boolean shouldBeSaved() {
        // Transient attack projectile: never persist into chunk NBT across world reloads or chunk unloads
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 320.0 * 320.0;
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean fireImmune() { return true; }

    public int getRingColor() { return this.entityData.get(RING_COLOR); }
    public int getInnerColor() { return this.entityData.get(INNER_COLOR); }
    public int getOuterColor() { return this.entityData.get(OUTER_COLOR); }
    public float getScale() { return this.entityData.get(SCALE); }

    public void setColors(int ring, int inner, int outer) {
        this.entityData.set(RING_COLOR, ring & 0xFFFFFF);
        this.entityData.set(INNER_COLOR, inner & 0xFFFFFF);
        this.entityData.set(OUTER_COLOR, outer & 0xFFFFFF);
    }

    public void setScale(float s) {
        this.entityData.set(SCALE, Math.max(0.3f, Math.min(3.0f, s)));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("RingColor")) this.entityData.set(RING_COLOR, tag.getInt("RingColor"));
        if (tag.contains("InnerColor")) this.entityData.set(INNER_COLOR, tag.getInt("InnerColor"));
        if (tag.contains("OuterColor")) this.entityData.set(OUTER_COLOR, tag.getInt("OuterColor"));
        if (tag.contains("Scale")) setScale(tag.getFloat("Scale"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("RingColor", getRingColor());
        tag.putInt("InnerColor", getInnerColor());
        tag.putInt("OuterColor", getOuterColor());
        tag.putFloat("Scale", getScale());
    }
}
