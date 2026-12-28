package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ganyusbathwater.oririmod.world.GodsTrialData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pandemonia — Vertical 4-Floor Trial Chambers Pillar Boss.
 *
 * Stationary 4x4 pillar centered in the 34x39x34 vertical boss room.
 * Divided into 4 independent layers matching the 4 floors (Y offsets +0, +9, +18, +27).
 * Players can clear layers in any order:
 *   1. Destroy all 4 Eyes on a layer (melee = 100% dmg, ranged = 25% dmg).
 *   2. That layer's outer shell breaks away to expose its Crystal (25% of total Boss HP).
 *   3. Breaking the Crystal triggers a knockback blast, summons Trial mobs, and speeds up remaining layers.
 */
public class PandemoniaEntity extends Monster {

    public static final float MAX_HEALTH_VALUE = 100.0F;
    public static final float GODS_TRIAL_MAX_HEALTH = 150.0F;
    public static final int LAYER_COUNT = 4;
    public static final int EYES_PER_LAYER = 4;
    public static final int EMPTY_RESET_TICKS = 200; // 10 seconds

    public static final int STATE_SHIELDED = 0;
    public static final int STATE_EXPOSED = 1;
    public static final int STATE_DESTROYED = 2;

    // Floor heights relative to anchorY (Floor 1 = +0, Floor 2 = +9, Floor 3 = +18, Floor 4 = +27)
    // Reachable eye/crystal zone per floor is -1 to +4 above each floor; center at +1.5.
    public static final double[] LAYER_CENTER_Y_OFFSETS = {1.5D, 10.5D, 19.5D, 28.5D};
    public static final double PILLAR_HALF_WIDTH = 2.0D; // 4x4 pillar
    public static final double EYE_OUTWARD_OFFSET = 2.35D;
    public static final double ARENA_HALF_EXTENT = 17.5D; // 34x34 room

    private static final EntityDataAccessor<Boolean> DORMANT =
            SynchedEntityData.defineId(PandemoniaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> OMINOUS =
            SynchedEntityData.defineId(PandemoniaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LAYER_STATES_MASK =
            SynchedEntityData.defineId(PandemoniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PULSE_FLASH_TICKS =
            SynchedEntityData.defineId(PandemoniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EYE_DESTROYED_MASK =
            SynchedEntityData.defineId(PandemoniaEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.oririmod.pandemonia"),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_12
    );

    private BlockPos anchorPos;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private boolean hasExactAnchor = false;

    private int emptyArenaTicks = 0;
    private int knockbackPulseCooldown = 180;
    @Nullable
    private DamageSource pendingDeathSource = null;
    private boolean deferredLootDropped = false;

    private final UUID[][] eyeUuids = new UUID[LAYER_COUNT][EYES_PER_LAYER];
    private final UUID[] crystalUuids = new UUID[LAYER_COUNT];
    private final UUID[] segmentUuids = new UUID[LAYER_COUNT];
    private final List<UUID> summonedMobs = new ArrayList<>();

    public PandemoniaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.noPhysics = false;
        this.setNoGravity(true);
        this.xpReward = 80;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH_VALUE)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ARMOR, 4.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DORMANT, true);
        builder.define(OMINOUS, false);
        builder.define(LAYER_STATES_MASK, 0);
        builder.define(PULSE_FLASH_TICKS, 0);
        builder.define(EYE_DESTROYED_MASK, 0);
    }

    public boolean isDormant() {
        return this.entityData.get(DORMANT);
    }

    public void setDormant(boolean dormant) {
        this.entityData.set(DORMANT, dormant);
    }

    public boolean isOminous() {
        return this.entityData.get(OMINOUS);
    }

    public void setOminous(boolean ominous) {
        this.entityData.set(OMINOUS, ominous);
        if (ominous) {
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            this.bossEvent.setName(Component.literal("Ominous Pandemonia"));
        } else {
            this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);
            this.bossEvent.setName(this.hasCustomName() ? this.getDisplayName() : Component.translatable("entity.oririmod.pandemonia"));
        }
    }

    public int getLayerState(int layer) {
        if (layer < 0 || layer >= LAYER_COUNT) return STATE_DESTROYED;
        return (this.entityData.get(LAYER_STATES_MASK) >> (layer * 2)) & 0x3;
    }

    public void setLayerState(int layer, int state) {
        if (layer < 0 || layer >= LAYER_COUNT) return;
        int mask = this.entityData.get(LAYER_STATES_MASK);
        mask &= ~(0x3 << (layer * 2));
        mask |= (state & 0x3) << (layer * 2);
        this.entityData.set(LAYER_STATES_MASK, mask);
    }

    public int getDestroyedLayerCount() {
        int count = 0;
        for (int i = 0; i < LAYER_COUNT; i++) {
            if (getLayerState(i) == STATE_DESTROYED) count++;
        }
        return count;
    }

    public float getSpeedMultiplier() {
        return (float) Math.pow(1.15D, getDestroyedLayerCount()) * (isOminous() ? 1.2F : 1.0F);
    }

    public int getPulseFlashTicks() {
        return this.entityData.get(PULSE_FLASH_TICKS);
    }

    public boolean isEyeDestroyed(int layer, int side) {
        if (layer < 0 || layer >= LAYER_COUNT || side < 0 || side >= EYES_PER_LAYER) return true;
        int bit = layer * EYES_PER_LAYER + side;
        return (this.entityData.get(EYE_DESTROYED_MASK) & (1 << bit)) != 0;
    }

    private void markEyeDestroyed(int layer, int side) {
        if (layer < 0 || layer >= LAYER_COUNT || side < 0 || side >= EYES_PER_LAYER) return;
        int bit = layer * EYES_PER_LAYER + side;
        this.entityData.set(EYE_DESTROYED_MASK, this.entityData.get(EYE_DESTROYED_MASK) | (1 << bit));
    }

    public void setExactAnchor(double x, double y, double z) {
        this.anchorX = x;
        this.anchorY = y;
        this.anchorZ = z;
        this.anchorPos = BlockPos.containing(x, y, z);
        this.hasExactAnchor = true;
    }

    public void setAnchorPos(BlockPos pos) {
        this.anchorPos = pos.immutable();
        this.anchorX = pos.getX() + 0.5D;
        this.anchorY = pos.getY();
        this.anchorZ = pos.getZ() + 0.5D;
        this.hasExactAnchor = true;
    }

    public double getAnchorX() {
        return this.hasExactAnchor ? this.anchorX : this.getX();
    }

    public double getAnchorY() {
        return this.hasExactAnchor ? this.anchorY : this.getY();
    }

    public double getAnchorZ() {
        return this.hasExactAnchor ? this.anchorZ : this.getZ();
    }

    public AABB getArenaBounds() {
        double cx = getAnchorX();
        double cy = getAnchorY();
        double cz = getAnchorZ();
        return new AABB(
                cx - ARENA_HALF_EXTENT, cy - 3.0D, cz - ARENA_HALF_EXTENT,
                cx + ARENA_HALF_EXTENT, cy + 37.0D, cz + ARENA_HALF_EXTENT
        );
    }

    public void syncMaxHealthForTrial(ServerLevel level, boolean healToFull) {
        double targetMax = GodsTrialData.get(level).isActive() ? GODS_TRIAL_MAX_HEALTH : MAX_HEALTH_VALUE;
        AttributeInstance attr = this.getAttribute(Attributes.MAX_HEALTH);
        if (attr != null && Math.abs(attr.getBaseValue() - targetMax) > 0.1D) {
            attr.setBaseValue(targetMax);
            if (healToFull) {
                this.setHealth((float) targetMax);
            }
        } else if (healToFull && this.getHealth() < this.getMaxHealth()) {
            this.setHealth(this.getMaxHealth());
        }
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnData);
        if (!this.hasExactAnchor) {
            setExactAnchor(this.getX(), this.getY(), this.getZ());
        }
        syncMaxHealthForTrial(level.getLevel(), true);
        return data;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            spawnAmbientParticles();
            return;
        }

        if (this.isDeadOrDying()) {
            this.bossEvent.removeAllPlayers();
            return;
        }

        if (!this.hasExactAnchor) {
            setExactAnchor(this.getX(), this.getY(), this.getZ());
        }

        ServerLevel serverLevel = (ServerLevel) this.level();

        if (this.isDormant() && this.tickCount % 20 == 0) {
            syncMaxHealthForTrial(serverLevel, true);
            ensureSegmentEntities(serverLevel);
        }

        // Deduplicate if multiple Pandemonia entities spawn at the same center
        if (this.tickCount % 5 == 0) {
            List<PandemoniaEntity> nearby = serverLevel.getEntitiesOfClass(
                    PandemoniaEntity.class, this.getBoundingBox().inflate(4.0D));
            for (PandemoniaEntity other : nearby) {
                if (other != this && other.isAlive() && other.getId() < this.getId()) {
                    clearAllParts(serverLevel);
                    this.bossEvent.removeAllPlayers();
                    this.discard();
                    return;
                }
            }
        }

        // Keep stationary on anchor
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(getAnchorX(), getAnchorY(), getAnchorZ());

        int flash = getPulseFlashTicks();
        if (flash > 0) {
            this.entityData.set(PULSE_FLASH_TICKS, flash - 1);
        }

        List<ServerPlayer> arenaPlayers = serverLevel.getEntitiesOfClass(
                ServerPlayer.class, getArenaBounds(), PandemoniusEntity::isValidTargetPlayer);

        if (arenaPlayers.isEmpty()) {
            if (!this.isDormant()) {
                this.emptyArenaTicks++;
                if (this.emptyArenaTicks >= EMPTY_RESET_TICKS) {
                    resetToDormant(serverLevel);
                }
            }
            updateBossBarPlayers(List.of());
            return;
        }

        this.emptyArenaTicks = 0;
        boolean hasOmen = arenaPlayers.stream().anyMatch(p ->
                p.hasEffect(MobEffects.TRIAL_OMEN) || p.hasEffect(MobEffects.BAD_OMEN));
        if (this.isDormant()) {
            syncMaxHealthForTrial(serverLevel, true);
            this.setOminous(hasOmen);
            this.setDormant(false);
            ensureLayerEntities(serverLevel);
            for (ServerPlayer player : arenaPlayers) {
                NetworkHandler.sendBossTitle(
                        player,
                        "Amalgamation of Envy and Sadness",
                        "Pandemonia",
                        0x44CCFF,
                        0xFFFFFF);
            }
            serverLevel.playSound(null, this.blockPosition(),
                    hasOmen ? SoundEvents.TRIAL_SPAWNER_OMINOUS_ACTIVATE : SoundEvents.ENDER_DRAGON_GROWL,
                    SoundSource.HOSTILE, 1.4F, hasOmen ? 0.85F : 1.25F);
        } else {
            if (hasOmen && !this.isOminous()) {
                this.setOminous(true);
                serverLevel.playSound(null, this.blockPosition(), SoundEvents.TRIAL_SPAWNER_OMINOUS_ACTIVATE,
                        SoundSource.HOSTILE, 1.4F, 0.85F);
            }
            if (this.tickCount % 20 == 0) {
                ensureLayerEntities(serverLevel);
            }
        }

        updateBossBarPlayers(arenaPlayers);
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());

        tickKnockbackPulse(serverLevel, arenaPlayers);
    }

    private void ensureSegmentEntities(ServerLevel level) {
        for (int layer = 0; layer < LAYER_COUNT; layer++) {
            if (getLayerState(layer) == STATE_DESTROYED) continue;
            Entity existing = this.segmentUuids[layer] != null ? level.getEntity(this.segmentUuids[layer]) : null;
            if (existing == null || !existing.isAlive()) {
                PandemoniaSegmentEntity seg = ModEntities.PANDEMONIA_SEGMENT.get().create(level);
                if (seg != null) {
                    seg.configure(this.getUUID(), layer, getAnchorX(), getAnchorY() + (layer * 9.0D), getAnchorZ());
                    level.addFreshEntity(seg);
                    this.segmentUuids[layer] = seg.getUUID();
                }
            }
        }
    }

    private void ensureLayerEntities(ServerLevel level) {
        ensureSegmentEntities(level);
        for (int layer = 0; layer < LAYER_COUNT; layer++) {
            int state = getLayerState(layer);
            double centerY = getAnchorY() + LAYER_CENTER_Y_OFFSETS[layer];

            if (state == STATE_SHIELDED) {
                for (int side = 0; side < EYES_PER_LAYER; side++) {
                    if (isEyeDestroyed(layer, side)) continue;
                    Entity existing = this.eyeUuids[layer][side] != null ? level.getEntity(this.eyeUuids[layer][side]) : null;
                    if (existing == null || !existing.isAlive()) {
                        spawnEye(level, layer, side, centerY);
                    }
                }
            } else if (state == STATE_EXPOSED) {
                Entity existing = this.crystalUuids[layer] != null ? level.getEntity(this.crystalUuids[layer]) : null;
                if (existing == null || !existing.isAlive()) {
                    spawnCrystal(level, layer, centerY);
                }
            }
        }
    }

    private void spawnEye(ServerLevel level, int layer, int side, double centerY) {
        PandemoniaEyeEntity eye = ModEntities.PANDEMONIA_EYE.get().create(level);
        if (eye == null) return;

        Direction dir = Direction.from2DDataValue(side); // S, W, N, E
        double ex = getAnchorX() + dir.getStepX() * EYE_OUTWARD_OFFSET;
        double ez = getAnchorZ() + dir.getStepZ() * EYE_OUTWARD_OFFSET;

        eye.setPos(ex, centerY - 0.4D, ez);
        eye.configure(this.getUUID(), layer, side, dir);
        eye.setPersistenceRequired();
        level.addFreshEntity(eye);
        this.eyeUuids[layer][side] = eye.getUUID();
    }

    private void spawnCrystal(ServerLevel level, int layer, double centerY) {
        PandemoniaCrystalEntity crystal = ModEntities.PANDEMONIA_CRYSTAL.get().create(level);
        if (crystal == null) return;

        crystal.setPos(getAnchorX(), centerY - 0.85D, getAnchorZ());
        crystal.configure(this.getUUID(), layer, this.getMaxHealth() / (float) LAYER_COUNT);
        crystal.setPersistenceRequired();
        level.addFreshEntity(crystal);
        this.crystalUuids[layer] = crystal.getUUID();
    }

    public void onEyeDestroyed(int layer, int side) {
        if (!(this.level() instanceof ServerLevel sl) || layer < 0 || layer >= LAYER_COUNT) return;
        this.eyeUuids[layer][side] = null;
        markEyeDestroyed(layer, side);

        if (getLayerState(layer) != STATE_SHIELDED) return;

        // Check if all 4 eyes on this layer are now destroyed
        for (int s = 0; s < EYES_PER_LAYER; s++) {
            if (!isEyeDestroyed(layer, s)) {
                return;
            }
        }

        // All eyes on this layer are destroyed -> expose the crystal!
        setLayerState(layer, STATE_EXPOSED);
        double centerY = getAnchorY() + LAYER_CENTER_Y_OFFSETS[layer];
        spawnCrystal(sl, layer, centerY);

        sl.playSound(null, BlockPos.containing(getAnchorX(), centerY, getAnchorZ()),
                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.7F);
        sl.playSound(null, BlockPos.containing(getAnchorX(), centerY, getAnchorZ()),
                SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.5F, 1.3F);
        sl.sendParticles(ParticleTypes.EXPLOSION, getAnchorX(), centerY, getAnchorZ(),
                6, 1.6D, 1.4D, 1.6D, 0.05D);
        sl.sendParticles(ParticleTypes.END_ROD, getAnchorX(), centerY, getAnchorZ(),
                24, 1.8D, 1.5D, 1.8D, 0.08D);
    }

    public void onCrystalDamaged(int layer, float damage, DamageSource source) {
        if (this.level().isClientSide || this.isDeadOrDying()) return;
        if (source.getEntity() instanceof Player player) {
            this.setLastHurtByPlayer(player);
        }
        float newHp = Math.max(0.0F, this.getHealth() - damage);
        this.setHealth(newHp);
        this.bossEvent.setProgress(newHp / this.getMaxHealth());
        if (newHp <= 0.0F) {
            this.die(source);
        }
    }

    public void onLayerDestroyed(int layer, DamageSource source) {
        if (!(this.level() instanceof ServerLevel sl) || layer < 0 || layer >= LAYER_COUNT) return;
        this.crystalUuids[layer] = null;
        if (getLayerState(layer) == STATE_DESTROYED) return;

        if (source.getEntity() instanceof Player player) {
            this.setLastHurtByPlayer(player);
        }

        setLayerState(layer, STATE_DESTROYED);

        double centerY = getAnchorY() + LAYER_CENTER_Y_OFFSETS[layer];
        Vec3 blastCenter = new Vec3(getAnchorX(), centerY, getAnchorZ());

        // 1. Knockback blast on that floor (0 damage — pure knockback)
        triggerKnockbackBlast(sl, blastCenter, 14.0D, 0.95D);

        // 2. Summon Trial Chamber mobs (Breeze / Bogged) only if layers still remain
        if (getDestroyedLayerCount() < LAYER_COUNT) {
            summonTrialMobsOnLayer(sl, centerY);
        }

        // Check if all 4 layers are destroyed -> ensure death
        if (getDestroyedLayerCount() >= LAYER_COUNT && !this.isDeadOrDying()) {
            this.setHealth(0.0F);
            this.die(source);
        }
    }

    private void tickKnockbackPulse(ServerLevel level, List<ServerPlayer> arenaPlayers) {
        this.knockbackPulseCooldown--;

        // 50-tick (2.5s) unmistakable telegraph before the knockback pulse fires
        if (this.knockbackPulseCooldown == 50) {
            this.entityData.set(PULSE_FLASH_TICKS, 50);
            level.playSound(null, this.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE,
                    SoundSource.HOSTILE, 1.8F, 1.1F);
            for (ServerPlayer player : arenaPlayers) {
                player.displayClientMessage(
                        Component.literal(this.isOminous()
                                ? "§cPandemonia is charging a shockwave! Step back!"
                                : "§bPandemonia is charging a shockwave! Step back!"),
                        true);
            }
            ElementalMagicCircleType circleType = this.isOminous()
                    ? ElementalMagicCircleType.FIRE
                    : ElementalMagicCircleType.WATER;
            Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
            for (int layer = 0; layer < LAYER_COUNT; layer++) {
                if (getLayerState(layer) == STATE_DESTROYED) continue;
                Vec3 ringCenter = new Vec3(getAnchorX(), getAnchorY() + (layer * 9.0D) + 0.12D, getAnchorZ());
                NetworkHandler.sendElementalCircle(level, ringCenter, up, circleType,
                        ElementalMagicCircleType.Mode.AIM_RING, 10.5F, 50, 10);
            }
        }
        if (this.knockbackPulseCooldown == 25 || this.knockbackPulseCooldown == 10) {
            level.playSound(null, this.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(),
                    SoundSource.HOSTILE, 1.6F, this.knockbackPulseCooldown == 10 ? 1.8F : 1.3F);
        }
        if (this.knockbackPulseCooldown > 0 && this.knockbackPulseCooldown <= 50 && this.knockbackPulseCooldown % 4 == 0) {
            for (int layer = 0; layer < LAYER_COUNT; layer++) {
                if (getLayerState(layer) == STATE_DESTROYED) continue;
                double cy = getAnchorY() + LAYER_CENTER_Y_OFFSETS[layer];
                level.sendParticles(this.isOminous() ? ParticleTypes.TRIAL_OMEN : ParticleTypes.SOUL_FIRE_FLAME,
                        getAnchorX(), cy, getAnchorZ(), 10, 2.4D, 0.8D, 2.4D, 0.06D);
            }
        }

        if (this.knockbackPulseCooldown > 0) return;

        for (int layer = 0; layer < LAYER_COUNT; layer++) {
            if (getLayerState(layer) == STATE_DESTROYED) continue;
            double centerY = getAnchorY() + LAYER_CENTER_Y_OFFSETS[layer];
            Vec3 center = new Vec3(getAnchorX(), centerY, getAnchorZ());
            triggerKnockbackBlast(level, center, 10.5D, 1.15D);
        }

        int baseCd = isOminous() ? 200 : 260;
        this.knockbackPulseCooldown = Math.max(90, Math.round(baseCd / getSpeedMultiplier()));
    }

    private void triggerKnockbackBlast(ServerLevel level, Vec3 center, double radius, double pushScale) {
        level.playSound(null, BlockPos.containing(center), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.HOSTILE, 1.8F, 0.7F);
        level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, center.x, center.y, center.z,
                2, 0.8D, 0.5D, 0.8D, 0.0D);

        AABB box = new AABB(center, center).inflate(radius, 4.5D, radius);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box, PandemoniusEntity::isValidTargetPlayer)) {
            double dist = player.position().distanceTo(center);
            if (dist <= radius) {
                Vec3 dir = player.position().subtract(center);
                Vec3 horiz = new Vec3(dir.x, 0.0D, dir.z);
                if (horiz.lengthSqr() < 1.0E-4D) {
                    horiz = new Vec3(1.0D, 0.0D, 0.0D);
                }
                Vec3 knock = horiz.normalize().scale(pushScale).add(0.0D, 0.42D, 0.0D);
                player.setDeltaMovement(knock);
                player.hurtMarked = true;
            }
        }
    }

    private void summonTrialMobsOnLayer(ServerLevel level, double centerY) {
        int count = isOminous() ? 3 : 2;
        for (int i = 0; i < count; i++) {
            EntityType<? extends Mob> mobType = (i % 2 == 0) ? EntityType.BREEZE : EntityType.BOGGED;
            Mob summon = mobType.create(level);
            if (summon == null) continue;

            double angle = (Math.PI * 2.0D / count) * i + this.random.nextDouble() * 0.5D;
            double dist = 7.5D; // Lands on inner/outer walkway area around the 4x4 pillar
            double sx = getAnchorX() + Math.cos(angle) * dist;
            double sz = getAnchorZ() + Math.sin(angle) * dist;

            summon.moveTo(sx, centerY, sz, this.random.nextFloat() * 360.0F, 0.0F);
            summon.finalizeSpawn(level, level.getCurrentDifficultyAt(summon.blockPosition()),
                    MobSpawnType.REINFORCEMENT, null);
            level.addFreshEntity(summon);
            level.sendParticles(ParticleTypes.OMINOUS_SPAWNING, sx, centerY + 0.5D, sz,
                    10, 0.3D, 0.4D, 0.3D, 0.04D);
            IOririBoss.trackSummonedMob(this, summon, this.summonedMobs);
        }
    }

    private void resetToDormant(ServerLevel level) {
        this.setDormant(true);
        this.setOminous(false);
        this.entityData.set(LAYER_STATES_MASK, 0);
        this.entityData.set(EYE_DESTROYED_MASK, 0);
        this.emptyArenaTicks = 0;
        this.knockbackPulseCooldown = 180;
        syncMaxHealthForTrial(level, true);
        clearAllParts(level);
    }

    private void clearAllParts(ServerLevel level) {
        for (int layer = 0; layer < LAYER_COUNT; layer++) {
            for (int side = 0; side < EYES_PER_LAYER; side++) {
                if (this.eyeUuids[layer][side] != null) {
                    Entity e = level.getEntity(this.eyeUuids[layer][side]);
                    if (e != null) e.discard();
                    this.eyeUuids[layer][side] = null;
                }
            }
            if (this.crystalUuids[layer] != null) {
                Entity c = level.getEntity(this.crystalUuids[layer]);
                if (c != null) c.discard();
                this.crystalUuids[layer] = null;
            }
            if (this.segmentUuids[layer] != null) {
                Entity seg = level.getEntity(this.segmentUuids[layer]);
                if (seg != null) seg.discard();
                this.segmentUuids[layer] = null;
            }
        }
        IOririBoss.despawnSummonedMobs(level, this, this.summonedMobs);
    }

    private void updateBossBarPlayers(List<ServerPlayer> arenaPlayers) {
        if (arenaPlayers.isEmpty()) {
            this.bossEvent.removeAllPlayers();
            return;
        }
        for (ServerPlayer tracked : List.copyOf(this.bossEvent.getPlayers())) {
            if (!arenaPlayers.contains(tracked)) {
                this.bossEvent.removePlayer(tracked);
            }
        }
        for (ServerPlayer player : arenaPlayers) {
            if (!this.bossEvent.getPlayers().contains(player)) {
                this.bossEvent.addPlayer(player);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        // Pandemonia cannot be hurt directly; players must break eyes and hit exposed crystals.
        return false;
    }

    private double resolveSafeLootDropY(ServerLevel level) {
        double dropX = getAnchorX();
        double dropZ = getAnchorZ();
        BlockPos start = BlockPos.containing(dropX, getAnchorY(), dropZ);
        // If anchor sits directly above solid ground, place items flush at ground level with zero drop height
        if (!level.getBlockState(start.below()).getCollisionShape(level, start.below()).isEmpty()
                && level.getBlockState(start).getCollisionShape(level, start).isEmpty()) {
            return start.getY() + 0.1D;
        }
        // Otherwise search downward for the first solid non-lava surface beneath Pandemonia's center
        for (int dy = 0; dy <= 16; dy++) {
            BlockPos below = start.below(dy + 1);
            var belowState = level.getBlockState(below);
            if (!belowState.getCollisionShape(level, below).isEmpty()) {
                return below.getY() + 1.1D;
            }
            if (!belowState.getFluidState().isEmpty()) {
                break;
            }
        }
        return getAnchorY() + 0.1D;
    }

    @Override
    public net.minecraft.world.entity.item.ItemEntity spawnAtLocation(net.minecraft.world.item.ItemStack stack, float offsetY) {
        if (stack.isEmpty() || this.level().isClientSide) {
            return null;
        }
        double dropY = (this.level() instanceof ServerLevel sl)
                ? resolveSafeLootDropY(sl)
                : getAnchorY() + 0.1D;
        net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(
                this.level(), getAnchorX(), dropY, getAnchorZ(), stack, 0.0D, 0.0D, 0.0D);
        item.setDeltaMovement(Vec3.ZERO);
        item.hasImpulse = true;
        item.setDefaultPickUpDelay();
        this.level().addFreshEntity(item);
        return item;
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource damageSource) {
        // Defer all loot drops until Pandemonia has completely disappeared in tickDeath()
        this.pendingDeathSource = damageSource;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (this.isOminous()) {
            this.spawnAtLocation(net.minecraft.world.item.Items.OMINOUS_TRIAL_KEY);
            this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                    net.ganyusbathwater.oririmod.item.ModItems.SOUL_SHARD.get(), 2));
        }
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (this.deathTime >= 20 && !this.level().isClientSide() && !this.isRemoved()) {
            ServerLevel sl = (ServerLevel) this.level();
            clearAllParts(sl);
            this.bossEvent.removeAllPlayers();
            sl.broadcastEntityEvent(this, (byte) 60);
            // Remove Pandemonia FIRST so her 4x31x4 collision box is completely gone before spawning loot
            this.remove(Entity.RemovalReason.KILLED);
            if (!this.deferredLootDropped) {
                this.deferredLootDropped = true;
                DamageSource src = this.pendingDeathSource != null ? this.pendingDeathSource : this.damageSources().generic();
                super.dropAllDeathLoot(sl, src);
            }
        }
    }

    @Override
    public void die(DamageSource cause) {
        if (this.level() instanceof ServerLevel sl) {
            clearAllParts(sl);
            this.bossEvent.removeAllPlayers();
        }
        super.die(cause);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!this.level().isClientSide) {
            this.bossEvent.removeAllPlayers();
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void move(MoverType type, Vec3 pos) {
        // Stationary
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Stationary
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return !this.isDeadOrDying();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double cx = getAnchorX();
        double cy = getAnchorY();
        double cz = getAnchorZ();
        return new AABB(cx - 3.0D, cy - 2.0D, cz - 3.0D, cx + 3.0D, cy + 34.0D, cz + 3.0D);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType spawnType) {
        return level.getDifficulty() != Difficulty.PEACEFUL;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    private void spawnAmbientParticles() {
        if (this.tickCount % 5 != 0) return;
        int layer = this.random.nextInt(LAYER_COUNT);
        if (getLayerState(layer) == STATE_DESTROYED) return;

        double cy = getAnchorY() + LAYER_CENTER_Y_OFFSETS[layer];
        this.level().addParticle(
                this.isOminous() ? ParticleTypes.TRIAL_OMEN : ParticleTypes.SOUL_FIRE_FLAME,
                getAnchorX() + (this.random.nextDouble() - 0.5D) * 4.2D,
                cy + (this.random.nextDouble() - 0.5D) * 3.0D,
                getAnchorZ() + (this.random.nextDouble() - 0.5D) * 4.2D,
                0.0D, 0.025D, 0.0D
        );
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Dormant", this.isDormant());
        tag.putBoolean("Ominous", this.isOminous());
        tag.putInt("LayerMask", this.entityData.get(LAYER_STATES_MASK));
        tag.putInt("EyeDestroyedMask", this.entityData.get(EYE_DESTROYED_MASK));
        tag.putDouble("AnchorX", getAnchorX());
        tag.putDouble("AnchorY", getAnchorY());
        tag.putDouble("AnchorZ", getAnchorZ());
        tag.putBoolean("HasExactAnchor", this.hasExactAnchor);
        IOririBoss.saveSummonedMobs(tag, this.summonedMobs);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Dormant")) this.setDormant(tag.getBoolean("Dormant"));
        if (tag.contains("Ominous")) this.setOminous(tag.getBoolean("Ominous"));
        if (tag.contains("LayerMask")) this.entityData.set(LAYER_STATES_MASK, tag.getInt("LayerMask"));
        if (tag.contains("EyeDestroyedMask")) this.entityData.set(EYE_DESTROYED_MASK, tag.getInt("EyeDestroyedMask"));
        if (tag.contains("HasExactAnchor") && tag.getBoolean("HasExactAnchor")) {
            setExactAnchor(tag.getDouble("AnchorX"), tag.getDouble("AnchorY"), tag.getDouble("AnchorZ"));
        }
        IOririBoss.loadSummonedMobs(tag, this.summonedMobs);
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }
}
