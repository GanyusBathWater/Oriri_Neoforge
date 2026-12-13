package net.ganyusbathwater.oririmod.entity.custom;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Exposed crystal core for one layer of Pandemonia.
 * Damage dealt here is mirrored onto Pandemonia's main Boss Bar (25% per layer).
 */
public class PandemoniaCrystalEntity extends Mob {

    public static final float DEFAULT_MAX_HEALTH = 25.0F;

    private UUID parentUuid;
    private int layerIndex = 0;
    private double anchorX, anchorY, anchorZ;
    private boolean hasAnchor = false;

    public PandemoniaCrystalEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, DEFAULT_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    public void configure(UUID parentUuid, int layerIndex, float maxHp) {
        this.parentUuid = parentUuid;
        this.layerIndex = layerIndex;
        this.anchorX = this.getX();
        this.anchorY = this.getY();
        this.anchorZ = this.getZ();
        this.hasAnchor = true;

        AttributeInstance attr = this.getAttribute(Attributes.MAX_HEALTH);
        if (attr != null) {
            attr.setBaseValue(maxHp);
        }
        this.setHealth(maxHp);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        if (!this.hasAnchor) {
            this.anchorX = this.getX();
            this.anchorY = this.getY();
            this.anchorZ = this.getZ();
            this.hasAnchor = true;
        }

        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(this.anchorX, this.anchorY, this.anchorZ);

        ServerLevel sl = (ServerLevel) this.level();
        PandemoniaEntity parent = getParent(sl);
        if (parent == null || !parent.isAlive() || parent.isDormant()
                || parent.getLayerState(this.layerIndex) != PandemoniaEntity.STATE_EXPOSED) {
            this.discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!(this.level() instanceof ServerLevel sl)) return false;

        PandemoniaEntity parent = getParent(sl);
        if (parent == null || parent.isDormant()) return false;

        float before = this.getHealth();
        boolean result = super.hurt(source, amount);
        if (result) {
            float lost = Math.max(0.0F, before - this.getHealth());
            if (lost > 0.0F) {
                parent.onCrystalDamaged(this.layerIndex, lost, source);
            }
        }
        return result;
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                    SoundSource.HOSTILE, 1.8F, 0.75F);
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.8D, this.getZ(),
                    1, 0.5D, 0.5D, 0.5D, 0.0D);
            PandemoniaEntity parent = getParent(sl);
            if (parent != null) {
                parent.onLayerDestroyed(this.layerIndex, cause);
            }
        }
    }

    @Override
    protected void tickDeath() {
        this.discard();
    }

    private PandemoniaEntity getParent(ServerLevel level) {
        if (this.parentUuid == null) return null;
        Entity e = level.getEntity(this.parentUuid);
        return e instanceof PandemoniaEntity p ? p : null;
    }

    @Override
    public void move(MoverType type, Vec3 pos) {
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.parentUuid != null) tag.putUUID("ParentUUID", this.parentUuid);
        tag.putInt("Layer", this.layerIndex);
        tag.putDouble("AX", this.anchorX);
        tag.putDouble("AY", this.anchorY);
        tag.putDouble("AZ", this.anchorZ);
        tag.putBoolean("HasAnchor", this.hasAnchor);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("ParentUUID")) this.parentUuid = tag.getUUID("ParentUUID");
        this.layerIndex = tag.getInt("Layer");
        if (tag.getBoolean("HasAnchor")) {
            this.anchorX = tag.getDouble("AX");
            this.anchorY = tag.getDouble("AY");
            this.anchorZ = tag.getDouble("AZ");
            this.hasAnchor = true;
        }
    }
}
