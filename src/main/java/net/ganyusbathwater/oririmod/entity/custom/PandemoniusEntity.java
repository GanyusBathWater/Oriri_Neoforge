package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.ArenaEscapePortalEntity;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.SpectralWallEntity;
import net.ganyusbathwater.oririmod.util.LaserBeamUtil;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pandemonius — Trial Chambers Elderwoods Miniboss.
 *
 * Stationary cyan crystal core surrounded by 3D orbiting shield blocks.
 * 3 health phases (100 -> 67 -> 34 -> 0 HP), sweeping spectral walls,
 * fast core laser beams when a player is within 6 blocks, and a
 * phase-transition 20-block explosion with an escape portal.
 */
public class PandemoniusEntity extends Monster {

    public static final float MAX_HEALTH_VALUE = 100.0F;
    public static final float PHASE_2_THRESHOLD = 67.0F;
    public static final float PHASE_3_THRESHOLD = 34.0F;
    public static final double CLOSE_RANGE = 6.0D;
    public static final float PHASE_EXPLOSION_RADIUS = 20.0F;
    public static final int EMPTY_RESET_TICKS = 200; // 10 seconds

    // Arena dimensions specified for the 59 x 19 x 29 boss room
    public static final int WALL_ZONE_LENGTH = 40;
    public static final int WALL_ZONE_HEIGHT = 11;
    public static final int WALL_ZONE_WIDTH = 25;

    private static final EntityDataAccessor<Boolean> DORMANT =
            SynchedEntityData.defineId(PandemoniusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(PandemoniusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHIELD_FOCUSED_HALLWAY =
            SynchedEntityData.defineId(PandemoniusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGING_EXPLOSION =
            SynchedEntityData.defineId(PandemoniusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ARENA_FACING_ORDINAL =
            SynchedEntityData.defineId(PandemoniusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EXPLOSION_FLASH_TICKS =
            SynchedEntityData.defineId(PandemoniusEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.oririmod.pandemonius"),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_6
    );
    private final ServerBossEvent chargeBossEvent = new ServerBossEvent(
            Component.literal("Eruption in 10s"),
            BossEvent.BossBarColor.YELLOW,
            BossEvent.BossBarOverlay.NOTCHED_10
    );

    private BlockPos anchorPos;
    private int emptyArenaTicks = 0;
    private int postPhaseGraceTicks = 0;
    private int wallCooldownTicks = 40;
    private int laserCooldownTicks = 30;
    private int explosionChargeTicks = 0;
    private int pendingNextPhase = 1;

    private final List<UUID> activeWalls = new ArrayList<>();
    private UUID activePortalUuid = null;

    public PandemoniusEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.noPhysics = false;
        this.setNoGravity(true);
        this.xpReward = 50;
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
        builder.define(PHASE, 1);
        builder.define(SHIELD_FOCUSED_HALLWAY, false);
        builder.define(CHARGING_EXPLOSION, false);
        builder.define(ARENA_FACING_ORDINAL, Direction.NORTH.get3DDataValue());
        builder.define(EXPLOSION_FLASH_TICKS, 0);
    }

    public boolean isDormant() {
        return this.entityData.get(DORMANT);
    }

    public void setDormant(boolean dormant) {
        this.entityData.set(DORMANT, dormant);
    }

    public int getPhase() {
        return this.entityData.get(PHASE);
    }

    public void setPhase(int phase) {
        this.entityData.set(PHASE, Math.max(1, Math.min(3, phase)));
    }

    public boolean isShieldFocusedHallway() {
        return this.entityData.get(SHIELD_FOCUSED_HALLWAY);
    }

    public boolean isChargingExplosion() {
        return this.entityData.get(CHARGING_EXPLOSION);
    }

    public int getExplosionFlashTicks() {
        return this.entityData.get(EXPLOSION_FLASH_TICKS);
    }

    /**
     * Cardinal direction pointing from the boss pedestal toward the arena entrance.
     */
    public Direction getArenaFacing() {
        Direction dir = Direction.from3DDataValue(this.entityData.get(ARENA_FACING_ORDINAL));
        return dir.getAxis().isHorizontal() ? dir : Direction.NORTH;
    }

    public void setArenaFacing(Direction facing) {
        if (facing.getAxis().isHorizontal()) {
            this.entityData.set(ARENA_FACING_ORDINAL, facing.get3DDataValue());
            this.setYRot(facing.toYRot());
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
        }
    }

    public void setAnchorPos(BlockPos pos) {
        this.anchorPos = pos.immutable();
    }

    public BlockPos getAnchorPos() {
        return this.anchorPos != null ? this.anchorPos : this.blockPosition();
    }

    public float getPhaseSpeedMultiplier() {
        return (float) Math.pow(1.15D, this.getPhase() - 1);
    }

    /**
     * Lower arena bounds (40x11x25 wall zone + boss end, excluding the elevated entrance ledge).
     */
    public AABB getArenaBounds() {
        BlockPos base = getAnchorPos();
        Direction facing = getArenaFacing();
        Direction right = facing.getClockWise();

        // Boss stands at the end section (~5 blocks from back wall).
        // Arena extends from 5 blocks behind anchor to 45 blocks toward the entrance.
        double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;

        double[] forwardOffsets = {-5.0D, 45.0D};
        double[] sideOffsets = {-12.5D, 12.5D};
        double cx = base.getX() + 0.5D;
        double cz = base.getZ() + 0.5D;

        for (double f : forwardOffsets) {
            for (double s : sideOffsets) {
                double wx = cx + facing.getStepX() * f + right.getStepX() * s;
                double wz = cz + facing.getStepZ() * f + right.getStepZ() * s;
                minX = Math.min(minX, wx);
                maxX = Math.max(maxX, wx);
                minZ = Math.min(minZ, wz);
                maxZ = Math.max(maxZ, wz);
            }
        }

        return new AABB(minX, base.getY() - 4.0D, minZ, maxX, base.getY() + WALL_ZONE_HEIGHT, maxZ);
    }

    /**
     * Elevated entrance destination for the escape portal.
     */
    public Vec3 getEntranceEscapePos() {
        BlockPos base = getAnchorPos();
        Direction facing = getArenaFacing();
        return new Vec3(
                base.getX() + 0.5D + facing.getStepX() * 48.0D,
                base.getY() + 1.0D,
                base.getZ() + 0.5D + facing.getStepZ() * 48.0D
        );
    }

    public static boolean isValidTargetPlayer(Player player) {
        return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            spawnAmbientParticles();
            return;
        }

        if (this.anchorPos == null) {
            this.anchorPos = this.blockPosition();
        }

        // Deduplicate if multiple Pandemonius entities ever spawned on the same pedestal
        if (this.tickCount % 5 == 0) {
            List<PandemoniusEntity> nearby = this.level().getEntitiesOfClass(
                    PandemoniusEntity.class, this.getBoundingBox().inflate(4.0D));
            for (PandemoniusEntity other : nearby) {
                if (other != this && other.isAlive() && other.getId() < this.getId()) {
                    clearSpawnedHelpers((ServerLevel) this.level());
                    this.bossEvent.removeAllPlayers();
                    this.discard();
                    return;
                }
            }
        }

        // Keep completely stationary on its pedestal
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(this.anchorPos.getX() + 0.5D, this.anchorPos.getY(), this.anchorPos.getZ() + 0.5D);

        ServerLevel serverLevel = (ServerLevel) this.level();
        int flash = getExplosionFlashTicks();
        if (flash > 0) {
            this.entityData.set(EXPLOSION_FLASH_TICKS, flash - 1);
        }

        if (this.postPhaseGraceTicks > 0) {
            this.postPhaseGraceTicks--;
        }

        AABB arenaBox = getArenaBounds();
        List<ServerPlayer> arenaPlayers = serverLevel.getEntitiesOfClass(
                ServerPlayer.class, arenaBox, PandemoniusEntity::isValidTargetPlayer);

        // During phase charge-up or 10s post-phase grace, Pandemonius cannot go dormant
        if (arenaPlayers.isEmpty()) {
            if (!this.isDormant() && !this.isChargingExplosion() && this.postPhaseGraceTicks <= 0) {
                this.emptyArenaTicks++;
                if (this.emptyArenaTicks >= EMPTY_RESET_TICKS) {
                    resetToDormant(serverLevel);
                }
            }
            if (this.isChargingExplosion()) {
                tickExplosionTransition(serverLevel);
            } else {
                updateBossBarPlayers(List.of());
                updateChargeBarPlayers(serverLevel, false);
            }
            return;
        }

        // At least one valid Survival/Adventure player is in the lower arena
        this.emptyArenaTicks = 0;
        if (this.isDormant()) {
            this.setDormant(false);
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL,
                    SoundSource.HOSTILE, 1.2F, 1.4F);
        }
        updateBossBarPlayers(arenaPlayers);
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());

        // Check if any valid player is within 6 blocks
        boolean anyClose = arenaPlayers.stream()
                .anyMatch(p -> p.distanceToSqr(this) <= CLOSE_RANGE * CLOSE_RANGE);
        this.entityData.set(SHIELD_FOCUSED_HALLWAY, anyClose);

        // Handle phase-transition explosion charge-up
        if (this.isChargingExplosion()) {
            tickExplosionTransition(serverLevel);
            return;
        }

        updateChargeBarPlayers(serverLevel, false);

        // Active combat: walls + laser (fast close-range, occasional ranged while approaching)
        tickWallSpawning(serverLevel);
        tickLaserAttack(serverLevel, arenaPlayers, anyClose);
    }

    private void tickExplosionTransition(ServerLevel level) {
        this.explosionChargeTicks--;

        int secsLeft = Math.max(0, (int) Math.ceil(this.explosionChargeTicks / 20.0D));
        this.chargeBossEvent.setName(Component.literal("Eruption in " + secsLeft + "s"));
        this.chargeBossEvent.setProgress(Math.max(0.0F, this.explosionChargeTicks / 200.0F));
        updateChargeBarPlayers(level, true);

        if (this.explosionChargeTicks % 4 == 0) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 1.0D, this.getZ(),
                    3, 0.8D, 0.8D, 0.8D, 0.04D);
        }

        // Portal disappears 1 second (20 ticks) before the explosion
        if (this.explosionChargeTicks == 20 && this.activePortalUuid != null) {
            Entity portal = level.getEntity(this.activePortalUuid);
            if (portal != null) {
                level.sendParticles(ParticleTypes.PORTAL,
                        portal.getX(), portal.getY() + 1.0D, portal.getZ(),
                        15, 0.5D, 0.8D, 0.5D, 0.1D);
                portal.discard();
            }
            this.activePortalUuid = null;
            level.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.HOSTILE, 1.4F, 0.6F);
        }

        if (this.explosionChargeTicks <= 0) {
            triggerPhaseExplosion(level);
            this.entityData.set(CHARGING_EXPLOSION, false);
            this.setPhase(this.pendingNextPhase);
            this.postPhaseGraceTicks = EMPTY_RESET_TICKS; // 10s grace after phase switch
            this.emptyArenaTicks = 0;
            this.wallCooldownTicks = 20;
            this.laserCooldownTicks = 20;
            updateChargeBarPlayers(level, false);
        }
    }

    private void triggerPhaseExplosion(ServerLevel level) {
        level.explode(this, this.getX(), this.getY() + 1.0D, this.getZ(),
                PHASE_EXPLOSION_RADIUS, Level.ExplosionInteraction.NONE);
        this.entityData.set(EXPLOSION_FLASH_TICKS, 20);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                this.getX(), this.getY() + 1.0D, this.getZ(),
                2, 1.5D, 1.0D, 1.5D, 0.0D);
    }

    private void tickWallSpawning(ServerLevel level) {
        this.activeWalls.removeIf(uuid -> {
            Entity e = level.getEntity(uuid);
            return e == null || !e.isAlive();
        });

        // Only allow 1 wall in the arena at a time so another wall never blocks the hole view
        if (!this.activeWalls.isEmpty()) {
            return;
        }

        this.wallCooldownTicks--;
        if (this.wallCooldownTicks <= 0) {
            spawnSweepingWall(level);
            double phaseFactor = Math.pow(0.9D, this.getPhase() - 1);
            int diffSteps = switch (level.getDifficulty()) {
                case HARD -> 2;
                case NORMAL -> 1;
                default -> 0;
            };
            if (net.ganyusbathwater.oririmod.world.GodsTrialData.get(level).isActive()) {
                diffSteps++;
            }
            double diffFactor = Math.pow(0.9D, diffSteps);
            this.wallCooldownTicks = Math.max(6, (int) Math.round(30.0D * phaseFactor * diffFactor));
        }
    }

    private void spawnSweepingWall(ServerLevel level) {
        Direction facing = getArenaFacing();
        BlockPos base = getAnchorPos();

        // Spawn at the boss side of the 40-block wall zone (5 blocks in front of pedestal)
        // at arena floor height (4 blocks below the pedestal top) and sweep toward the entrance.
        double startDist = 5.0D;
        double spawnX = base.getX() + 0.5D + facing.getStepX() * startDist;
        double spawnY = base.getY() - 4.0D;
        double spawnZ = base.getZ() + 0.5D + facing.getStepZ() * startDist;

        SpectralWallEntity wall = ModEntities.SPECTRAL_WALL.get().create(level);
        if (wall == null) return;

        wall.setPos(spawnX, spawnY, spawnZ);
        wall.configure(facing, WALL_ZONE_WIDTH, WALL_ZONE_HEIGHT, WALL_ZONE_LENGTH,
                0.28F * getPhaseSpeedMultiplier(), level.getDifficulty(), level);
        level.addFreshEntity(wall);
        this.activeWalls.add(wall.getUUID());
    }

    private void tickLaserAttack(ServerLevel level, List<ServerPlayer> arenaPlayers, boolean anyClose) {
        this.laserCooldownTicks--;
        if (this.laserCooldownTicks > 0) return;

        ServerPlayer target = null;
        double bestDistSq = Double.MAX_VALUE;
        for (ServerPlayer p : arenaPlayers) {
            double dSq = p.distanceToSqr(this);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                target = p;
            }
        }
        if (target == null) return;

        float mult = getPhaseSpeedMultiplier();
        int chargeTicks = Math.max(14, Math.round((anyClose ? 28.0F : 36.0F) / mult));
        int durationTicks = 14; // < 1 second active beam as requested

        Vec3 start = new Vec3(this.getX(), this.getY() + 1.1D, this.getZ());
        Vec3 targetPos = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 dir = targetPos.subtract(start).normalize();
        double beamLength = Math.max(14.0D, Math.sqrt(bestDistSq) + 4.0D);
        Vec3 end = start.add(dir.scale(beamLength));

        LaserBeamUtil.LaserBeamConfig config = new LaserBeamUtil.LaserBeamConfig(
                start,
                end,
                0.35F,
                0xFF00E5FF,
                durationTicks,
                8.0F,
                durationTicks,
                this.getId(),
                chargeTicks,
                false
        );
        net.ganyusbathwater.oririmod.entity.LaserBeamEntity beam = LaserBeamUtil.unleash(level, config);
        if (beam != null) {
            beam.setIndicatorType((byte) 6, 0f, 0f, 0f);
        }

        int baseCooldown = anyClose ? 60 : 115;
        this.laserCooldownTicks = Math.max(25, Math.round(baseCooldown / mult));
    }

    private void startPhaseTransition(int nextPhase) {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        this.entityData.set(CHARGING_EXPLOSION, true);
        this.explosionChargeTicks = 200; // 10 seconds total; portal closes at 20 ticks (1s left)
        this.pendingNextPhase = nextPhase;

        serverLevel.playSound(null, this.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE,
                SoundSource.HOSTILE, 1.5F, 0.8F);

        for (ServerPlayer player : this.bossEvent.getPlayers()) {
            player.displayClientMessage(
                    Component.literal("§bPandemonius is charging an eruption! Enter the portal to escape!"),
                    true
            );
        }

        // Remove any leftover portal before spawning the new one
        clearPortals(serverLevel);

        // Spawn escape portal at the far backside of the end wall behind the pedestal, snapped to the floor
        Direction facing = getArenaFacing();
        Direction back = facing.getOpposite();
        BlockPos base = getAnchorPos();
        ArenaEscapePortalEntity portal = ModEntities.ARENA_ESCAPE_PORTAL.get().create(serverLevel);
        if (portal != null) {
            double px = base.getX() + 0.5D + back.getStepX() * 3.5D;
            double pz = base.getZ() + 0.5D + back.getStepZ() * 3.5D;
            BlockPos floorScan = BlockPos.containing(px, base.getY() + 2.0D, pz);
            for (int i = 0; i < 12 && floorScan.getY() > serverLevel.getMinBuildHeight(); i++) {
                if (!serverLevel.getBlockState(floorScan).getCollisionShape(serverLevel, floorScan).isEmpty()) {
                    break;
                }
                floorScan = floorScan.below();
            }
            portal.setPos(px, floorScan.getY() + 1.0D, pz);
            portal.setPortalFacing(facing);
            portal.setDestination(getEntranceEscapePos());
            serverLevel.addFreshEntity(portal);
            this.activePortalUuid = portal.getUUID();
        }
    }

    private void resetToDormant(ServerLevel level) {
        this.setDormant(true);
        this.setHealth(this.getMaxHealth());
        this.setPhase(1);
        this.emptyArenaTicks = 0;
        this.postPhaseGraceTicks = 0;
        this.entityData.set(CHARGING_EXPLOSION, false);
        this.entityData.set(SHIELD_FOCUSED_HALLWAY, false);
        this.explosionChargeTicks = 0;
        clearSpawnedHelpers(level);
        updateChargeBarPlayers(level, false);
    }

    private void clearSpawnedHelpers(ServerLevel level) {
        for (UUID uuid : this.activeWalls) {
            Entity e = level.getEntity(uuid);
            if (e != null) e.discard();
        }
        this.activeWalls.clear();

        clearPortals(level);
    }

    private void clearPortals(ServerLevel level) {
        if (this.activePortalUuid != null) {
            Entity p = level.getEntity(this.activePortalUuid);
            if (p != null) p.discard();
            this.activePortalUuid = null;
        }
        for (ArenaEscapePortalEntity portal : level.getEntitiesOfClass(
                ArenaEscapePortalEntity.class, getArenaBounds().inflate(12.0D))) {
            portal.discard();
        }
    }

    private void updateBossBarPlayers(List<ServerPlayer> arenaPlayers) {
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

    private void updateChargeBarPlayers(ServerLevel level, boolean show) {
        if (!show) {
            this.chargeBossEvent.removeAllPlayers();
            return;
        }
        List<ServerPlayer> nearby = level.getEntitiesOfClass(ServerPlayer.class,
                this.getBoundingBox().inflate(72.0D), PandemoniusEntity::isValidTargetPlayer);
        for (ServerPlayer tracked : List.copyOf(this.chargeBossEvent.getPlayers())) {
            if (!nearby.contains(tracked)) {
                this.chargeBossEvent.removePlayer(tracked);
            }
        }
        for (ServerPlayer player : nearby) {
            if (!this.chargeBossEvent.getPlayers().contains(player)) {
                this.chargeBossEvent.addPlayer(player);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isDormant() || this.isChargingExplosion()) {
            return false;
        }

        if (source.is(DamageTypeTags.IS_PROJECTILE) && isProjectileBlockedByShield(source)) {
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK,
                        SoundSource.HOSTILE, 1.0F, 1.3F);
                sl.sendParticles(ParticleTypes.SCRAPE,
                        this.getX(), this.getY() + 1.0D, this.getZ(),
                        10, 0.9D, 0.9D, 0.9D, 0.05D);
            }
            return false;
        }

        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide) {
            int phase = this.getPhase();
            if (phase == 1 && this.getHealth() <= PHASE_2_THRESHOLD) {
                this.setHealth(PHASE_2_THRESHOLD);
                startPhaseTransition(2);
            } else if (phase == 2 && this.getHealth() <= PHASE_3_THRESHOLD) {
                this.setHealth(PHASE_3_THRESHOLD);
                startPhaseTransition(3);
            }
            this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        }
        return result;
    }

    /**
     * Checks whether an incoming projectile is deflected by Pandemonius's floating block shield.
     * - When no player is within 6 blocks: full 360-degree shield.
     * - When a player is within 6 blocks: shield focuses on the hallway entrance direction,
     *   blocking projectiles coming from the hallway side.
     */
    public boolean isProjectileBlockedByShield(DamageSource source) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();

        // If the attacker is within melee/close range (<= 6 blocks), allow damage
        if (attacker != null && attacker.distanceToSqr(this) <= CLOSE_RANGE * CLOSE_RANGE) {
            return false;
        }

        if (!this.isShieldFocusedHallway()) {
            return true;
        }

        // Hallway-focused directional shield: block projectiles arriving from the hallway side
        Vec3 incomingPos = direct != null ? direct.position()
                : (attacker != null ? attacker.position() : null);
        if (incomingPos == null) return true;

        Vec3 toSource = incomingPos.subtract(this.position()).multiply(1.0D, 0.0D, 1.0D);
        if (toSource.lengthSqr() < 1.0E-4D) return false;

        Direction facing = getArenaFacing();
        Vec3 hallwayDir = new Vec3(facing.getStepX(), 0.0D, facing.getStepZ());
        double dot = toSource.normalize().dot(hallwayDir);
        return dot > 0.2D;
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel sl) {
            clearSpawnedHelpers(sl);
            updateBossBarPlayers(List.of());
            this.chargeBossEvent.removeAllPlayers();
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
        this.chargeBossEvent.removePlayer(player);
    }

    @Override
    public void move(MoverType type, Vec3 pos) {
        // Stationary boss
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Stationary boss
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level, net.minecraft.world.entity.MobSpawnType spawnType) {
        return level.getDifficulty() != Difficulty.PEACEFUL;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    private void spawnAmbientParticles() {
        if (this.tickCount % 4 != 0) return;

        boolean useSoul = this.random.nextBoolean();
        this.level().addParticle(
                useSoul ? ParticleTypes.SOUL : (this.isDormant() ? ParticleTypes.END_ROD : ParticleTypes.SOUL_FIRE_FLAME),
                this.getX() + (this.random.nextDouble() - 0.5D) * 2.2D,
                this.getY() + 0.3D + this.random.nextDouble() * 1.6D,
                this.getZ() + (this.random.nextDouble() - 0.5D) * 2.2D,
                0.0D, 0.025D, 0.0D
        );
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Dormant", this.isDormant());
        tag.putInt("Phase", this.getPhase());
        tag.putInt("ArenaFacing", this.getArenaFacing().get3DDataValue());
        if (this.anchorPos != null) {
            tag.putInt("AnchorX", this.anchorPos.getX());
            tag.putInt("AnchorY", this.anchorPos.getY());
            tag.putInt("AnchorZ", this.anchorPos.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Dormant")) this.setDormant(tag.getBoolean("Dormant"));
        if (tag.contains("Phase")) this.setPhase(tag.getInt("Phase"));
        if (tag.contains("ArenaFacing")) {
            this.setArenaFacing(Direction.from3DDataValue(tag.getInt("ArenaFacing")));
        }
        if (tag.contains("AnchorX") && tag.contains("AnchorY") && tag.contains("AnchorZ")) {
            this.anchorPos = new BlockPos(tag.getInt("AnchorX"), tag.getInt("AnchorY"), tag.getInt("AnchorZ"));
        }
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }
}
