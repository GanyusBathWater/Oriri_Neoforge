package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/**
 * Pus Mine: small pulsing pus-blob proximity mine launched by either:
 * - The Abscess Heart miniboss (hostile to non-infected players/mobs), OR
 * - The Staff of Sepsis (player-fired: detonates on enemies on face-hit or proximity,
 *   scaling radius 3x at Level 2+ and damage 2x at Level 3, without hurting the caster).
 * - Explosions deal damage + knockback + Scarlet Sickness (50% normal, 100% Hard+) WITHOUT destroying blocks.
 */
public class PusMineEntity extends Entity {

    public static final int MAX_FUSE_TICKS = 14;
    private static final int BOSS_ARM_DELAY_TICKS = 18;
    private static final int PLAYER_ARM_DELAY_TICKS = 4;
    private static final int MAX_LIFETIME_TICKS = 460;
    private static final double TRIGGER_RADIUS = 2.65D;
    private static final double BLAST_RADIUS = 3.65D;

    private static final DustParticleOptions PUS_DUST =
            new DustParticleOptions(new Vector3f(0.96F, 0.88F, 0.22F), 1.25F);

    private static final EntityDataAccessor<Boolean> DATA_DETONATING =
            SynchedEntityData.defineId(PusMineEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FUSE =
            SynchedEntityData.defineId(PusMineEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_VISUAL_SCALE =
            SynchedEntityData.defineId(PusMineEntity.class, EntityDataSerializers.FLOAT);

    @Nullable
    private UUID ownerHeartUuid;
    @Nullable
    private UUID shooterUuid;
    private boolean playerFired = false;
    private float radiusMultiplier = 1.0F;
    private float damageMultiplier = 1.0F;
    private int lifeTicks = 0;

    public PusMineEntity(EntityType<? extends PusMineEntity> entityType, Level level) {
        super(entityType, level);
        this.blocksBuilding = false;
    }

    public PusMineEntity(Level level, double x, double y, double z, @Nullable UUID ownerHeartUuid) {
        this(ModEntities.PUS_MINE.get(), level);
        this.setPos(x, y, z);
        this.ownerHeartUuid = ownerHeartUuid;
    }

    /**
     * Configures this Pus Mine as launched from the Staff of Sepsis by {@code shooter}.
     */
    public void configurePlayerFired(LivingEntity shooter, float radiusMultiplier, float damageMultiplier, float visualScale) {
        this.playerFired = true;
        this.shooterUuid = shooter.getUUID();
        this.ownerHeartUuid = null;
        this.radiusMultiplier = Math.max(0.5F, radiusMultiplier);
        this.damageMultiplier = Math.max(0.5F, damageMultiplier);
        this.entityData.set(DATA_VISUAL_SCALE, Math.max(0.5F, visualScale));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_DETONATING, false);
        builder.define(DATA_FUSE, 0);
        builder.define(DATA_VISUAL_SCALE, 1.0F);
    }

    public boolean isDetonating() {
        return this.entityData.get(DATA_DETONATING);
    }

    public int getFuseTicks() {
        return this.entityData.get(DATA_FUSE);
    }

    public float getVisualScale() {
        return this.entityData.get(DATA_VISUAL_SCALE);
    }

    @Nullable
    public UUID getOwnerHeartUuid() {
        return this.ownerHeartUuid;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isRemoved() || this.level().isClientSide) {
            return true;
        }
        detonate();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        this.lifeTicks++;

        Vec3 vel = this.getDeltaMovement();
        if (!this.onGround()) {
            vel = vel.add(0.0D, -0.045D, 0.0D).scale(0.985D);
        } else {
            vel = new Vec3(vel.x * 0.55D, 0.0D, vel.z * 0.55D);
        }
        this.setDeltaMovement(vel);
        this.move(MoverType.SELF, this.getDeltaMovement());

        if (this.level().isClientSide) {
            if (this.isDetonating() || this.tickCount % 6 == 0) {
                this.level().addParticle(
                        PUS_DUST,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 0.4D,
                        this.getY() + 0.25D + this.random.nextDouble() * 0.25D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 0.4D,
                        0.0D, 0.04D, 0.0D
                );
            }
            return;
        }

        // Player-fired mines explode instantly on direct face-hit while flying!
        if (this.playerFired && !this.onGround() && this.lifeTicks >= 2 && !this.isDetonating()) {
            AABB impactBox = this.getBoundingBox().inflate(0.55D);
            List<LivingEntity> hitTargets = this.level().getEntitiesOfClass(LivingEntity.class, impactBox, this::isTriggerTarget);
            if (!hitTargets.isEmpty()) {
                detonate();
                return;
            }
        }

        if (this.isDetonating()) {
            int nextFuse = this.getFuseTicks() + 1;
            this.entityData.set(DATA_FUSE, nextFuse);
            if (nextFuse >= MAX_FUSE_TICKS) {
                detonate();
            }
            return;
        }

        if (this.lifeTicks >= MAX_LIFETIME_TICKS) {
            detonate();
            return;
        }

        int armDelay = this.playerFired ? PLAYER_ARM_DELAY_TICKS : BOSS_ARM_DELAY_TICKS;
        if (this.lifeTicks >= armDelay && this.lifeTicks % 2 == 0) {
            double trigR = this.playerFired ? Math.min(4.0D, TRIGGER_RADIUS) : TRIGGER_RADIUS;
            AABB scanBox = this.getBoundingBox().inflate(trigR);
            List<LivingEntity> nearby = this.level().getEntitiesOfClass(LivingEntity.class, scanBox, this::isTriggerTarget);
            if (!nearby.isEmpty()) {
                this.entityData.set(DATA_DETONATING, true);
                this.entityData.set(DATA_FUSE, 1);
                this.level().playSound(null, this.blockPosition(), SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 0.75F, 1.55F);
            }
        }
    }

    private boolean isTriggerTarget(LivingEntity entity) {
        if (!entity.isAlive()) {
            return false;
        }
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        if (this.playerFired) {
            // Never trigger on the player who fired the Staff of Sepsis
            if (this.shooterUuid != null && this.shooterUuid.equals(entity.getUUID())) {
                return false;
            }
            return true;
        }
        if (entity instanceof AbscessHeartEntity || ScarletInfectionManager.isInfected(entity)) {
            return false;
        }
        return entity.distanceToSqr(this) <= TRIGGER_RADIUS * TRIGGER_RADIUS;
    }

    /**
     * Explodes with damage, knockback, and Scarlet Sickness (50% normal, 100% on Hard+)
     * WITHOUT destroying any blocks.
     */
    public void detonate() {
        if (this.isRemoved()) {
            return;
        }
        if (this.level() instanceof ServerLevel sl) {
            double effectiveBlastRadius = BLAST_RADIUS * this.radiusMultiplier;
            float spread = (float) Math.min(4.0D, 0.85D * this.radiusMultiplier);
            int dustCount = (int) Math.min(90, 26 * this.radiusMultiplier);

            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.3D, this.getZ(),
                    this.radiusMultiplier > 1.5F ? 3 : 1, spread * 0.35, 0.35, spread * 0.35, 0.0);
            sl.sendParticles(PUS_DUST, this.getX(), this.getY() + 0.35D, this.getZ(), dustCount, spread, 0.65, spread, 0.16);
            sl.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                    this.playerFired ? SoundSource.PLAYERS : SoundSource.HOSTILE, 0.95F, 1.30F);
            sl.playSound(null, this.blockPosition(), SoundEvents.SLIME_SQUISH,
                    this.playerFired ? SoundSource.PLAYERS : SoundSource.HOSTILE, 1.0F, 0.85F);

            Difficulty difficulty = sl.getDifficulty();
            float baseDamage;
            if (this.playerFired) {
                baseDamage = 8.0F * this.damageMultiplier;
            } else {
                baseDamage = (switch (difficulty) {
                    case PEACEFUL -> 2.0F;
                    case EASY -> 4.5F;
                    case NORMAL -> 6.5F;
                    case HARD -> 9.0F;
                }) * this.damageMultiplier;
            }

            float sicknessChance = (difficulty.getId() >= Difficulty.HARD.getId()) ? 1.0F : 0.50F;
            Entity shooter = (this.shooterUuid != null) ? sl.getEntity(this.shooterUuid) : null;
            DamageSource dmgSource = sl.damageSources().explosion(this, shooter);

            AABB blastBox = this.getBoundingBox().inflate(effectiveBlastRadius);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, blastBox, e -> {
                if (!e.isAlive()) return false;
                if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
                if (this.playerFired) {
                    return this.shooterUuid == null || !this.shooterUuid.equals(e.getUUID());
                }
                return !(e instanceof AbscessHeartEntity) && !ScarletInfectionManager.isInfected(e);
            });

            Vec3 center = this.position().add(0.0D, 0.25D, 0.0D);
            for (LivingEntity victim : victims) {
                double dist = victim.position().distanceTo(center);
                if (dist > effectiveBlastRadius) {
                    continue;
                }
                double falloff = Math.max(0.35D, 1.0D - (dist / (effectiveBlastRadius + 0.5D)));
                victim.hurt(dmgSource, (float) (baseDamage * falloff));

                Vec3 push = victim.position().subtract(center);
                Vec3 horiz = new Vec3(push.x, 0.0D, push.z);
                if (horiz.lengthSqr() < 1.0E-4D) {
                    horiz = new Vec3(0.5D, 0.0D, 0.5D);
                } else {
                    horiz = horiz.normalize();
                }
                double kb = 0.72D * falloff;
                victim.push(horiz.x * kb, 0.34D * falloff, horiz.z * kb);
                victim.hurtMarked = true;

                if (!ScarletInfectionManager.isInfected(victim) && this.random.nextFloat() < sicknessChance) {
                    ScarletInfectionManager.inflictScarletSickness(victim);
                }
            }
        }
        this.discard();
    }

    public void dissolvePeacefully() {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(PUS_DUST, this.getX(), this.getY() + 0.25D, this.getZ(), 8, 0.25, 0.25, 0.25, 0.05);
        }
        this.discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.lifeTicks = tag.getInt("LifeTicks");
        if (tag.hasUUID("OwnerHeart")) {
            this.ownerHeartUuid = tag.getUUID("OwnerHeart");
        }
        if (tag.hasUUID("Shooter")) {
            this.shooterUuid = tag.getUUID("Shooter");
        }
        this.playerFired = tag.getBoolean("PlayerFired");
        this.radiusMultiplier = tag.contains("RadiusMult") ? tag.getFloat("RadiusMult") : 1.0F;
        this.damageMultiplier = tag.contains("DamageMult") ? tag.getFloat("DamageMult") : 1.0F;
        this.entityData.set(DATA_VISUAL_SCALE, tag.contains("VisualScale") ? tag.getFloat("VisualScale") : 1.0F);
        this.entityData.set(DATA_DETONATING, tag.getBoolean("Detonating"));
        this.entityData.set(DATA_FUSE, tag.getInt("Fuse"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("LifeTicks", this.lifeTicks);
        if (this.ownerHeartUuid != null) {
            tag.putUUID("OwnerHeart", this.ownerHeartUuid);
        }
        if (this.shooterUuid != null) {
            tag.putUUID("Shooter", this.shooterUuid);
        }
        tag.putBoolean("PlayerFired", this.playerFired);
        tag.putFloat("RadiusMult", this.radiusMultiplier);
        tag.putFloat("DamageMult", this.damageMultiplier);
        tag.putFloat("VisualScale", this.getVisualScale());
        tag.putBoolean("Detonating", this.isDetonating());
        tag.putInt("Fuse", this.getFuseTicks());
    }
}
