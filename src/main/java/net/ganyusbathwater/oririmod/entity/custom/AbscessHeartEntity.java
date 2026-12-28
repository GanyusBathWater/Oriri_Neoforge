package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.scarlet.AbscessCoreSavedData;
import net.ganyusbathwater.oririmod.scarlet.AbscessMobPool;
import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * "Abscess Heart - Core of the Scarlet":
 * Central miniboss sustaining an entire Abscess Caves biome pocket.
 * - 100 HP split into 4 phases of 25 HP each (100->75, 75->50, 50->25, 25->0).
 * - Normally shielded by a shell of Core Membrane blocks that push players back and block projectiles.
 * - Every phase spawns Scarlet-infected mobs (+2 more each phase: 3 -> 5 -> 7 -> 9) from a dynamic
 *   vanilla + modded assortment weighted by difficulty. Defeating all wave mobs opens the membrane shell.
 * - Continuously lobs Pus Mine proximity blobs throughout the entire fight.
 * - Pulses with the Warden heartbeat sound.
 * - On death: marks its Abscess Cave pocket dead (triggering slow natural necrosis into Necrotic Flesh Stone),
 *   drops ~32 Sepsis Ore, and leaks a Scarlet Pus liquid source block beneath its remains.
 */
public class AbscessHeartEntity extends Monster {

    public static final float MAX_HP = 100.0F;
    public static final float HP_PER_PHASE = 25.0F;
    public static final int TOTAL_PHASES = 4;

    private static final double ACTIVATION_RANGE = 18.0D;
    private static final double BOSS_BAR_RANGE = 34.0D;
    private static final int MAX_ACTIVE_MINES = 7;
    private static final double WAVE_MOB_STRAY_RADIUS = 20.0D;
    private static final int WAVE_MOB_STRAY_TIMEOUT_TICKS = 1200; // 1 minute
    private static final int WAVE_PRUNE_INTERVAL_TICKS = 8;

    private static final DustParticleOptions PUS_PARTICLE =
            new DustParticleOptions(new Vector3f(0.95F, 0.87F, 0.20F), 1.4F);
    private static final DustParticleOptions SCARLET_PARTICLE =
            new DustParticleOptions(new Vector3f(0.76F, 0.10F, 0.15F), 1.3F);

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(AbscessHeartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHIELDED =
            SynchedEntityData.defineId(AbscessHeartEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ACTIVE =
            SynchedEntityData.defineId(AbscessHeartEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_HEARTBEAT_AGE =
            SynchedEntityData.defineId(AbscessHeartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_GROUND_OFFSET =
            SynchedEntityData.defineId(AbscessHeartEntity.class, EntityDataSerializers.FLOAT);

    // 24-column 4-connected circular ring (radius 3) so Core Membrane forms a seamless floor-to-ceiling curtain with zero corner gaps
    private static final int[][] CURTAIN_RING = new int[][]{
            {-1, -3}, {0, -3}, {1, -3},
            {1, -2}, {2, -2}, {2, -1},
            {3, -1}, {3, 0}, {3, 1},
            {2, 1}, {2, 2}, {1, 2},
            {1, 3}, {0, 3}, {-1, 3},
            {-1, 2}, {-2, 2}, {-2, 1},
            {-3, 1}, {-3, 0}, {-3, -1},
            {-2, -1}, {-2, -2}, {-1, -2}
    };

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.oririmod.abscess_heart"),
            BossEvent.BossBarColor.YELLOW,
            BossEvent.BossBarOverlay.PROGRESS
    );

    @Nullable
    private BlockPos homeCorePos;
    private final Set<UUID> activeWaveMobs = new HashSet<>();
    private final Map<UUID, Integer> waveMobStrayTicks = new HashMap<>();
    private final Set<BlockPos> shellPositions = new HashSet<>();

    private int heartbeatCooldown = 20;
    private int mineCooldown = 50;
    private int shellRefreshCooldown = 0;

    public AbscessHeartEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
        this.xpReward = 65;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HP)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ARMOR, 2.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, 1);
        builder.define(DATA_SHIELDED, true);
        builder.define(DATA_ACTIVE, false);
        builder.define(DATA_HEARTBEAT_AGE, 0);
        builder.define(DATA_GROUND_OFFSET, 2.0F);
    }

    public float getGroundOffset() {
        return this.entityData.get(DATA_GROUND_OFFSET);
    }

    public int getPhase() {
        return Mth.clamp(this.entityData.get(DATA_PHASE), 1, TOTAL_PHASES);
    }

    public boolean isShielded() {
        return this.entityData.get(DATA_SHIELDED);
    }

    public boolean isCombatActive() {
        return this.entityData.get(DATA_ACTIVE);
    }

    public int getLastHeartbeatAge() {
        return this.entityData.get(DATA_HEARTBEAT_AGE);
    }

    public void setHomeCorePos(@Nullable BlockPos pos) {
        this.homeCorePos = pos != null ? pos.immutable() : null;
    }

    @Nullable
    public BlockPos getHomeCorePos() {
        return this.homeCorePos;
    }

    @Override
    protected void registerGoals() {
        // Stationary pulsing miniboss heart: all combat logic runs deterministically in customServerAiStep
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
        // Immovable biological heart
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Stationary core
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        // Stay completely stationary at anchor position
        this.setDeltaMovement(Vec3.ZERO);

        // Periodically measure exact vertical distance to solid floor below so ground tendrils connect cleanly
        if (this.tickCount % 20 == 1) {
            updateGroundOffset(sl);
        }

        // Update Boss Bar visibility strictly for nearby players
        updateBossBar(sl);

        // Keep protective Core Membrane shell intact while shielded
        if (this.isShielded()) {
            if (shellRefreshCooldown-- <= 0) {
                ensureMembraneShell(sl);
                shellRefreshCooldown = 20;
            }
            repelPlayersInsideShield(sl);
        }

        // Heartbeat pulse using Warden Heartbeat sound (beats faster as phases rise or when exposed!)
        if (heartbeatCooldown-- <= 0) {
            this.entityData.set(DATA_HEARTBEAT_AGE, this.tickCount);
            float volume = this.isCombatActive() ? 1.45F : 1.10F;
            float pitch = this.isShielded() ? (0.85F + 0.06F * getPhase()) : (1.05F + 0.07F * getPhase());
            sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, volume, pitch);
            sl.sendParticles(PUS_PARTICLE, this.getX(), this.getY() + 1.25D, this.getZ(),
                    this.isShielded() ? 6 : 12, 0.85, 0.85, 0.85, 0.04);

            int baseInterval = this.isCombatActive() ? (36 - (getPhase() - 1) * 6) : 48;
            if (!this.isShielded()) {
                baseInterval = Math.max(12, baseInterval - 6);
            }
            heartbeatCooldown = baseInterval;
        }

        // Check for activation when dormant
        Player nearestPlayer = findNearestValidPlayer(sl, ACTIVATION_RANGE);
        if (!this.isCombatActive()) {
            if (nearestPlayer != null) {
                startCombat(sl);
            }
            return;
        }

        // Continuous Pus Mine launching throughout ALL active phases (both shielded & vulnerable)
        if (mineCooldown-- <= 0) {
            tryLaunchPusMine(sl);
            int phase = getPhase();
            int baseDelay = Math.max(32, 62 - (phase - 1) * 7);
            if (sl.getDifficulty().getId() >= Difficulty.HARD.getId()) {
                baseDelay = Math.max(26, baseDelay - 8);
            }
            mineCooldown = baseDelay + this.random.nextInt(18);
        }

        // If shielded in active combat, monitor summoned wave mobs; once all are defeated, open the Heart!
        if (this.isShielded() && this.tickCount % WAVE_PRUNE_INTERVAL_TICKS == 0) {
            pruneWaveMobs(sl);
            if (activeWaveMobs.isEmpty()) {
                openMembraneShell(sl);
            } else {
                // Keep wave mobs locked onto nearby players so they stay engaged
                Player targetPlayer = findNearestValidPlayer(sl, BOSS_BAR_RANGE);
                if (targetPlayer != null) {
                    for (UUID mobId : activeWaveMobs) {
                        Entity e = sl.getEntity(mobId);
                        if (e instanceof Mob mob && mob.getTarget() == null) {
                            mob.setTarget(targetPlayer);
                        }
                    }
                }
            }
        }
    }

    private void startCombat(ServerLevel sl) {
        this.entityData.set(DATA_ACTIVE, true);
        this.entityData.set(DATA_PHASE, 1);
        this.entityData.set(DATA_SHIELDED, true);
        ensureMembraneShell(sl);
        spawnWaveForPhase(sl, 1);
        this.mineCooldown = 35;

        double rangeSq = BOSS_BAR_RANGE * BOSS_BAR_RANGE;
        for (ServerPlayer player : sl.players()) {
            if (player.isAlive() && !player.isSpectator() && player.distanceToSqr(this) <= rangeSq) {
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendBossTitle(
                        player,
                        "Core of the Scarlet",
                        "Abscess Heart",
                        0xE52B38,
                        0xF2E24B);
            }
        }
    }

    private void updateBossBar(ServerLevel sl) {
        this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
        this.bossEvent.setColor(this.isShielded() ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);

        double rangeSq = BOSS_BAR_RANGE * BOSS_BAR_RANGE;
        for (ServerPlayer player : sl.players()) {
            boolean inRange = player.isAlive() && !player.isSpectator() && player.distanceToSqr(this) <= rangeSq;
            if (inRange) {
                this.bossEvent.addPlayer(player);
            } else {
                this.bossEvent.removePlayer(player);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }

        ServerLevel sl = (ServerLevel) this.level();

        // Trigger combat if attacked while dormant
        if (!this.isCombatActive()) {
            startCombat(sl);
        }

        // Invulnerable while shielded by Core Membrane!
        if (this.isShielded()) {
            sl.playSound(null, this.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.9F, 0.7F);
            Entity attacker = source.getEntity();
            if (attacker != null && attacker.distanceToSqr(this) < 25.0D) {
                pushEntityAway(attacker, 0.85D);
            }
            return false;
        }

        // Clamp damage strictly to the current 25 HP phase threshold so phases 1-3 cannot be skipped
        int phase = getPhase();
        float phaseFloor = Math.max(0.0F, MAX_HP - phase * HP_PER_PHASE);
        float effectiveAmount = amount;
        if (phase < TOTAL_PHASES) {
            float maxDamageThisPhase = Math.max(0.0F, this.getHealth() - phaseFloor);
            if (effectiveAmount > maxDamageThisPhase) {
                effectiveAmount = maxDamageThisPhase;
            }
        }

        boolean hurt = super.hurt(source, effectiveAmount);
        if (hurt) {
            sl.sendParticles(SCARLET_PARTICLE, this.getX(), this.getY() + 1.2D, this.getZ(), 14, 0.8, 0.8, 0.8, 0.08);
            if (phase < TOTAL_PHASES && this.getHealth() <= phaseFloor + 0.01F) {
                this.setHealth(phaseFloor);
                advanceToNextPhase(sl, phase + 1);
            }
        }
        return hurt;
    }

    private void advanceToNextPhase(ServerLevel sl, int nextPhase) {
        this.entityData.set(DATA_PHASE, nextPhase);
        this.entityData.set(DATA_SHIELDED, true);
        ensureMembraneShell(sl);
        repelPlayersInsideShield(sl);

        sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.8F, 0.75F);
        sl.playSound(null, this.blockPosition(), SoundEvents.HONEY_BLOCK_PLACE, SoundSource.HOSTILE, 1.2F, 0.7F);
        sl.sendParticles(PUS_PARTICLE, this.getX(), this.getY() + 1.2D, this.getZ(), 28, 1.6, 1.3, 1.6, 0.12);

        spawnWaveForPhase(sl, nextPhase);
    }

    /**
     * Spawns Scarlet-infected mobs from vanilla + modded assortment (+2 more mobs each phase: 3, 5, 7, 9).
     */
    private void spawnWaveForPhase(ServerLevel sl, int phase) {
        activeWaveMobs.clear();
        waveMobStrayTicks.clear();
        int waveCount = 1 + phase * 2; // Phase 1: 3, Phase 2: 5, Phase 3: 7, Phase 4: 9
        Difficulty difficulty = sl.getDifficulty();
        Player targetPlayer = findNearestValidPlayer(sl, BOSS_BAR_RANGE);

        for (int i = 0; i < waveCount; i++) {
            Mob mob = AbscessMobPool.createDifficultyWeightedMob(sl, this.random, difficulty);
            if (mob == null) {
                continue;
            }
            BlockPos spawnPos = findWaveSpawnPos(sl);
            mob.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                    this.random.nextFloat() * 360.0F, 0.0F);
            try {
                mob.finalizeSpawn(sl, sl.getCurrentDifficultyAt(spawnPos), MobSpawnType.REINFORCEMENT, null);
            } catch (Throwable ignored) {
                // Some external modded mobs throw if finalizeSpawn expects structure context
            }

            mob.getPersistentData().putBoolean("oriri_abscess_wave_mob", true);
            sl.addFreshEntity(mob);
            ScarletInfectionManager.infectMob(mob, false);
            ScarletInfectionManager.spawnInfectionBurst(sl, mob);
            if (targetPlayer != null) {
                mob.setTarget(targetPlayer);
            }
            activeWaveMobs.add(mob.getUUID());
        }
    }

    private BlockPos findWaveSpawnPos(ServerLevel sl) {
        BlockPos center = this.blockPosition();
        for (int tries = 0; tries < 24; tries++) {
            double angle = this.random.nextDouble() * Mth.TWO_PI;
            double dist = 4.5D + this.random.nextDouble() * 6.5D;
            int sx = Mth.floor(center.getX() + Math.cos(angle) * dist);
            int sz = Mth.floor(center.getZ() + Math.sin(angle) * dist);

            for (int dy = 3; dy >= -5; dy--) {
                BlockPos p = new BlockPos(sx, center.getY() + dy, sz);
                BlockState floor = sl.getBlockState(p.below());
                if (floor.isFaceSturdy(sl, p.below(), Direction.UP)
                        && sl.getBlockState(p).isAir()
                        && sl.getBlockState(p.above()).isAir()) {
                    return p;
                }
            }
        }
        // Fallback: safe ring spot at heart's floor level
        return center.offset(4, -1, 0);
    }

    private void pruneWaveMobs(ServerLevel sl) {
        double maxDistSq = WAVE_MOB_STRAY_RADIUS * WAVE_MOB_STRAY_RADIUS;
        Iterator<UUID> it = activeWaveMobs.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            Entity e = sl.getEntity(id);
            if (e == null || !e.isAlive() || e.isRemoved()) {
                it.remove();
                waveMobStrayTicks.remove(id);
                continue;
            }
            if (e.distanceToSqr(this) > maxDistSq) {
                int strayTicks = waveMobStrayTicks.getOrDefault(id, 0) + WAVE_PRUNE_INTERVAL_TICKS;
                if (strayTicks >= WAVE_MOB_STRAY_TIMEOUT_TICKS) {
                    sl.sendParticles(PUS_PARTICLE, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(),
                            10, 0.35, 0.35, 0.35, 0.05);
                    e.discard();
                    it.remove();
                    waveMobStrayTicks.remove(id);
                } else {
                    waveMobStrayTicks.put(id, strayTicks);
                }
            } else {
                waveMobStrayTicks.remove(id);
            }
        }
    }

    private void tryLaunchPusMine(ServerLevel sl) {
        AABB arenaBox = this.getBoundingBox().inflate(22.0D);
        List<PusMineEntity> existingMines = sl.getEntitiesOfClass(PusMineEntity.class, arenaBox,
                m -> m.isAlive() && this.getUUID().equals(m.getOwnerHeartUuid()));
        if (existingMines.size() >= MAX_ACTIVE_MINES) {
            return;
        }

        double angle;
        Player target = findNearestValidPlayer(sl, 18.0D);
        if (target != null && this.random.nextFloat() < 0.55F) {
            // Bias slightly toward player's general sector with scatter
            angle = Math.atan2(target.getZ() - this.getZ(), target.getX() - this.getX())
                    + (this.random.nextDouble() - 0.5D) * 1.1D;
        } else {
            angle = this.random.nextDouble() * Mth.TWO_PI;
        }

        double speed = 0.24D + this.random.nextDouble() * 0.24D;
        double vx = Math.cos(angle) * speed;
        double vz = Math.sin(angle) * speed;
        double vy = 0.22D + this.random.nextDouble() * 0.14D;

        PusMineEntity mine = new PusMineEntity(
                sl,
                this.getX() + Math.cos(angle) * 1.4D,
                this.getY() + 1.3D,
                this.getZ() + Math.sin(angle) * 1.4D,
                this.getUUID()
        );
        mine.setDeltaMovement(vx, vy, vz);
        sl.addFreshEntity(mine);
        sl.playSound(null, this.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.HOSTILE, 0.85F, 1.25F);
    }

    private void updateGroundOffset(ServerLevel sl) {
        BlockPos start = this.blockPosition();
        for (int dy = 0; dy <= 7; dy++) {
            BlockPos below = start.below(dy + 1);
            BlockState bs = sl.getBlockState(below);
            if (!bs.isAir() && bs.isFaceSturdy(sl, below, Direction.UP)) {
                float dist = (float) Math.max(0.0D, this.getY() - (below.getY() + 1.0D));
                this.entityData.set(DATA_GROUND_OFFSET, Mth.clamp(dist, 0.0F, 6.5F));
                return;
            }
        }
        this.entityData.set(DATA_GROUND_OFFSET, 2.2F);
    }

    private void ensureMembraneShell(ServerLevel sl) {
        Block coreMembraneBlock = ModBlocks.CORE_MEMBRANE.get();
        BlockState baseState = coreMembraneBlock.defaultBlockState();
        BlockPos center = this.blockPosition();

        List<BlockPos> placed = new ArrayList<>();
        // Seamless 4-connected circular floor-to-ceiling curtain around the Heart
        for (int[] offset : CURTAIN_RING) {
            int wx = center.getX() + offset[0];
            int wz = center.getZ() + offset[1];

            // Find solid floor beneath this curtain column (up to 12 blocks down)
            int floorY = center.getY() - 2;
            for (int dy = 0; dy <= 12; dy++) {
                BlockPos test = new BlockPos(wx, center.getY() - dy, wz);
                BlockState st = sl.getBlockState(test);
                if (!st.isAir() && !st.is(coreMembraneBlock) && st.isFaceSturdy(sl, test, Direction.UP)) {
                    floorY = test.getY() + 1;
                    break;
                }
            }

            // Find solid vaulted ceiling above this curtain column (up to 36 blocks up underground;
            // only apply +8 cap when actually under open sky outdoors!)
            int ceilY = sl.canSeeSky(new BlockPos(wx, center.getY() + 1, wz))
                    ? center.getY() + 8
                    : center.getY() + 18;
            for (int dy = 1; dy <= 36; dy++) {
                BlockPos test = new BlockPos(wx, center.getY() + dy, wz);
                BlockState st = sl.getBlockState(test);
                if (!st.isAir() && !st.is(coreMembraneBlock) && st.isFaceSturdy(sl, test, Direction.DOWN)) {
                    ceilY = test.getY() - 1;
                    break;
                }
            }

            if (ceilY < floorY) {
                continue;
            }

            for (int y = floorY; y <= ceilY; y++) {
                BlockPos p = new BlockPos(wx, y, wz);
                BlockState existing = sl.getBlockState(p);
                if (existing.isAir() || existing.is(coreMembraneBlock)) {
                    if (!existing.is(coreMembraneBlock)) {
                        sl.setBlock(p, baseState, Block.UPDATE_CLIENTS);
                    }
                    shellPositions.add(p.immutable());
                    placed.add(p.immutable());
                }
            }
        }

        // Stitch pane connections cleanly around all 24 cardinal-connected columns
        for (BlockPos p : placed) {
            BlockState current = sl.getBlockState(p);
            if (!current.is(coreMembraneBlock)) {
                continue;
            }
            BlockState connected = baseState
                    .setValue(IronBarsBlock.NORTH, canShellConnect(sl, p.north(), Direction.SOUTH))
                    .setValue(IronBarsBlock.SOUTH, canShellConnect(sl, p.south(), Direction.NORTH))
                    .setValue(IronBarsBlock.EAST, canShellConnect(sl, p.east(), Direction.WEST))
                    .setValue(IronBarsBlock.WEST, canShellConnect(sl, p.west(), Direction.EAST));
            if (!connected.equals(current)) {
                sl.setBlock(p, connected, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static boolean canShellConnect(ServerLevel sl, BlockPos neighbor, Direction dirToPane) {
        BlockState ns = sl.getBlockState(neighbor);
        if (ns.is(ModBlocks.CORE_MEMBRANE.get()) || ns.is(ModBlocks.PURULENT_MEMBRANE.get())) {
            return true;
        }
        return !ns.isAir() && ns.isFaceSturdy(sl, neighbor, dirToPane);
    }

    private void openMembraneShell(ServerLevel sl) {
        this.entityData.set(DATA_SHIELDED, false);
        clearMembraneShell(sl, true);
        sl.playSound(null, this.blockPosition(), SoundEvents.HONEY_BLOCK_BREAK, SoundSource.HOSTILE, 1.35F, 0.75F);
        sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.7F, 1.25F);
    }

    private void clearMembraneShell(ServerLevel sl, boolean spawnParticles) {
        Block coreMembraneBlock = ModBlocks.CORE_MEMBRANE.get();
        for (BlockPos p : shellPositions) {
            if (sl.getBlockState(p).is(coreMembraneBlock)) {
                sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                if (spawnParticles && this.random.nextInt(4) == 0) {
                    sl.sendParticles(PUS_PARTICLE, p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D,
                            3, 0.25, 0.25, 0.25, 0.05);
                }
            }
        }
        shellPositions.clear();

        // Also sweep curtain footprint in case chunk reload left any stale Core Membrane behind
        BlockPos center = this.blockPosition();
        for (int[] offset : CURTAIN_RING) {
            for (int dy = -12; dy <= 36; dy++) {
                BlockPos p = center.offset(offset[0], dy, offset[1]);
                if (sl.getBlockState(p).is(coreMembraneBlock)) {
                    sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private void repelPlayersInsideShield(ServerLevel sl) {
        AABB innerBox = this.getBoundingBox().inflate(2.7D);
        List<Player> intruding = sl.getEntitiesOfClass(Player.class, innerBox,
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
        for (Player p : intruding) {
            pushEntityAway(p, 0.90D);
        }
    }

    private void pushEntityAway(Entity entity, double strength) {
        Vec3 away = entity.position().subtract(this.position());
        Vec3 horiz = new Vec3(away.x, 0.0D, away.z);
        if (horiz.lengthSqr() < 1.0E-4D) {
            horiz = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            horiz = horiz.normalize();
        }
        entity.setDeltaMovement(horiz.x * strength, 0.32D, horiz.z * strength);
        entity.hurtMarked = true;
    }

    @Nullable
    private Player findNearestValidPlayer(ServerLevel sl, double radius) {
        double bestDistSq = radius * radius;
        Player best = null;
        for (ServerPlayer p : sl.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) {
                continue;
            }
            double dSq = p.distanceToSqr(this);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = p;
            }
        }
        return best;
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel sl) {
            clearMembraneShell(sl, true);
            this.bossEvent.removeAllPlayers();

            // Dissolve remaining pus mines peacefully
            AABB arenaBox = this.getBoundingBox().inflate(28.0D);
            for (PusMineEntity mine : sl.getEntitiesOfClass(PusMineEntity.class, arenaBox,
                    m -> this.getUUID().equals(m.getOwnerHeartUuid()))) {
                mine.dissolvePeacefully();
            }

            // Mark the owning Abscess Cave biome pocket defeated so slow natural necrosis begins!
            // If spawned manually via Spawn Egg inside an Abscess Cave, bind to that pocket automatically.
            BlockPos defeatedCore = this.homeCorePos;
            if (defeatedCore == null) {
                var pocket = net.ganyusbathwater.oririmod.worldgen.AbscessCaveCarverHelper.findOwningPocketCore(
                        this.blockPosition().getX(), this.blockPosition().getY(), this.blockPosition().getZ(),
                        sl.getSeed(), AbscessCoreSavedData.getValidator(sl));
                if (pocket != null) {
                    defeatedCore = pocket.corePos();
                }
            }
            if (defeatedCore != null) {
                AbscessCoreSavedData.get(sl).markPocketDefeated(defeatedCore);
            }

            // Visible initial onset of necrosis right around the dying Heart (while the rest decays naturally via randomTick)
            triggerInitialLocalNecrosis(sl);

            // Burst particles & death sound
            sl.sendParticles(PUS_PARTICLE, this.getX(), this.getY() + 1.2D, this.getZ(), 50, 1.5, 1.5, 1.5, 0.16);
            sl.sendParticles(SCARLET_PARTICLE, this.getX(), this.getY() + 1.2D, this.getZ(), 35, 1.4, 1.4, 1.4, 0.14);
            sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 1.1F, 0.85F);

            // Drop ~32 Sepsis Ore (30-34)
            int oreCount = 30 + this.random.nextInt(5);
            this.spawnAtLocation(new ItemStack(ModItems.SEPSIS_ORE.get(), oreCount));

            // 25% chance to drop the Scarlet Heart Vestige (Level 1)
            if (this.random.nextFloat() < 0.25F) {
                ItemStack heartStack = new ItemStack(ModItems.SCARLET_HEART.get());
                CompoundTag lvlTag = new CompoundTag();
                lvlTag.putInt("oriri_level", 1);
                heartStack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(lvlTag));
                this.spawnAtLocation(heartStack);
            }

            // 1 in 20 (5%) chance to drop the Staff of Sepsis (Level 1)
            if (this.random.nextInt(20) == 0) {
                ItemStack staffStack = new ItemStack(ModItems.STAFF_OF_SEPSIS.get());
                CompoundTag lvlTag = new CompoundTag();
                lvlTag.putInt("oriri_level", 1);
                staffStack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(lvlTag));
                this.spawnAtLocation(staffStack);
            }

            // Place a Scarlet Pus liquid source block beneath its remains to simulate pus leaking out!
            placeLeakingPusRemains(sl);
        }
    }

    private void triggerInitialLocalNecrosis(ServerLevel sl) {
        Block fleshStone = ModBlocks.FLESH_STONE.get();
        BlockState necrotic = ModBlocks.NECROTIC_FLESH_STONE.get().defaultBlockState();
        BlockPos center = this.blockPosition();
        int converted = 0;
        for (int tries = 0; tries < 220 && converted < 36; tries++) {
            int dx = this.random.nextInt(25) - 12;
            int dy = this.random.nextInt(13) - 6;
            int dz = this.random.nextInt(25) - 12;
            BlockPos p = center.offset(dx, dy, dz);
            if (sl.getBlockState(p).is(fleshStone)
                    && !net.ganyusbathwater.oririmod.block.custom.FleshHydrationHelper.isHydrated(sl, p)) {
                sl.setBlock(p, necrotic, Block.UPDATE_CLIENTS);
                converted++;
            }
        }
    }

    private void placeLeakingPusRemains(ServerLevel sl) {
        BlockPos start = this.blockPosition();
        BlockPos placePos = start;
        for (int dy = 0; dy >= -5; dy--) {
            BlockPos candidate = start.offset(0, dy, 0);
            BlockState below = sl.getBlockState(candidate.below());
            if ((sl.getBlockState(candidate).isAir() || sl.getBlockState(candidate).canBeReplaced())
                    && below.isFaceSturdy(sl, candidate.below(), Direction.UP)) {
                placePos = candidate;
                break;
            }
        }
        if (sl.getBlockState(placePos).isAir() || sl.getBlockState(placePos).canBeReplaced()) {
            sl.setBlock(placePos, ModFluids.SCARLET_PUS_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel sl) {
            this.bossEvent.removeAllPlayers();
            if (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED) {
                clearMembraneShell(sl, false);
            }
        }
        super.remove(reason);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", this.getPhase());
        tag.putBoolean("Shielded", this.isShielded());
        tag.putBoolean("CombatActive", this.isCombatActive());
        if (this.homeCorePos != null) {
            tag.putLong("HomeCorePos", this.homeCorePos.asLong());
        }
        ListTag waveList = new ListTag();
        for (UUID id : activeWaveMobs) {
            waveList.add(NbtUtils.createUUID(id));
        }
        tag.put("WaveMobs", waveList);

        long[] shellArr = new long[shellPositions.size()];
        int idx = 0;
        for (BlockPos p : shellPositions) {
            shellArr[idx++] = p.asLong();
        }
        tag.putLongArray("ShellBlocks", shellArr);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Phase")) {
            this.entityData.set(DATA_PHASE, Mth.clamp(tag.getInt("Phase"), 1, TOTAL_PHASES));
        }
        if (tag.contains("Shielded")) {
            this.entityData.set(DATA_SHIELDED, tag.getBoolean("Shielded"));
        }
        if (tag.contains("CombatActive")) {
            this.entityData.set(DATA_ACTIVE, tag.getBoolean("CombatActive"));
        }
        if (tag.contains("HomeCorePos")) {
            this.homeCorePos = BlockPos.of(tag.getLong("HomeCorePos"));
        }
        activeWaveMobs.clear();
        ListTag waveList = tag.getList("WaveMobs", Tag.TAG_INT_ARRAY);
        for (Tag t : waveList) {
            activeWaveMobs.add(NbtUtils.loadUUID(t));
        }
        shellPositions.clear();
        for (long packed : tag.getLongArray("ShellBlocks")) {
            shellPositions.add(BlockPos.of(packed));
        }
    }
}
