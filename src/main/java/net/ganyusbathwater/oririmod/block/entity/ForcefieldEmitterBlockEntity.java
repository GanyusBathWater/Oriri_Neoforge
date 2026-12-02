package net.ganyusbathwater.oririmod.block.entity;

import net.ganyusbathwater.oririmod.block.custom.ForcefieldEmitterBlock;
import net.ganyusbathwater.oririmod.block.custom.ForcefieldVariant;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.entity.ai.FleeBlockGoal;
import net.ganyusbathwater.oririmod.world.data.ProtectionFieldSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.*;

public class ForcefieldEmitterBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int PROTECTION_RADIUS = 32;
    public static final double PROTECTION_RADIUS_SQ = PROTECTION_RADIUS * PROTECTION_RADIUS;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private boolean isActive = true;

    // Loaded-chunk attracting emitters (server) + client-side protection mirror for smooth client prediction
    private static final Map<Level, Set<BlockPos>> ATTRACTING_EMITTERS = new WeakHashMap<>();
    private static final Map<Level, Set<BlockPos>> CLIENT_PROTECTION_EMITTERS = new WeakHashMap<>();
    private static final Map<Level, Set<BlockPos>> CLIENT_ANTI_GRIEF_EMITTERS = new WeakHashMap<>();

    public ForcefieldEmitterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FORCEFIELD_EMITTER.get(), pos, state);
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        this.isActive = active;
        if (level != null) {
            if (!level.isClientSide) {
                syncServerRegistration();
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            } else {
                syncClientRegistration();
            }
        }
        setChanged();
    }

    public ForcefieldVariant getVariant() {
        if (getBlockState().getBlock() instanceof ForcefieldEmitterBlock emitter) {
            return emitter.getVariant();
        }
        return ForcefieldVariant.REPELLENT;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) {
            if (!level.isClientSide) {
                syncServerRegistration();
            } else {
                syncClientRegistration();
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) {
            if (!level.isClientSide) {
                // Note: Chunk unload calls setRemoved()! We ONLY remove ATTRACTING from the loaded-chunk map here.
                // PROTECTION emitters stay persisted in ProtectionFieldSavedData until ForcefieldEmitterBlock.onRemove
                // or setActive(false), guaranteeing 100% omnipresent protection even when chunks unload!
                if (getVariant() == ForcefieldVariant.ATTRACTING) {
                    Set<BlockPos> set = ATTRACTING_EMITTERS.get(level);
                    if (set != null) set.remove(getBlockPos());
                }
            } else {
                Set<BlockPos> clientSet = CLIENT_PROTECTION_EMITTERS.get(level);
                if (clientSet != null) clientSet.remove(getBlockPos());
                Set<BlockPos> clientAntiGrief = CLIENT_ANTI_GRIEF_EMITTERS.get(level);
                if (clientAntiGrief != null) clientAntiGrief.remove(getBlockPos());
            }
        }
    }

    private void syncServerRegistration() {
        if (!(level instanceof ServerLevel serverLevel)) return;

        if (getVariant() == ForcefieldVariant.ATTRACTING) {
            Set<BlockPos> set = ATTRACTING_EMITTERS.computeIfAbsent(level, k -> new HashSet<>());
            if (isActive()) {
                set.add(getBlockPos().immutable());
            } else {
                set.remove(getBlockPos());
            }
        } else if (getVariant() == ForcefieldVariant.PROTECTION || getVariant() == ForcefieldVariant.ANTI_GRIEF) {
            ProtectionFieldSavedData data = ProtectionFieldSavedData.get(serverLevel);
            boolean antiGrief = getVariant() == ForcefieldVariant.ANTI_GRIEF;
            if (isActive()) {
                data.addEmitter(getBlockPos(), antiGrief);
            } else {
                data.removeEmitter(getBlockPos());
            }
        }
    }

    private void syncClientRegistration() {
        if (level == null || !level.isClientSide) return;
        if (getVariant() == ForcefieldVariant.PROTECTION || getVariant() == ForcefieldVariant.ANTI_GRIEF) {
            Map<Level, Set<BlockPos>> map = (getVariant() == ForcefieldVariant.ANTI_GRIEF)
                    ? CLIENT_ANTI_GRIEF_EMITTERS : CLIENT_PROTECTION_EMITTERS;
            Set<BlockPos> set = map.computeIfAbsent(level, k -> new HashSet<>());
            if (isActive()) {
                set.add(getBlockPos().immutable());
            } else {
                set.remove(getBlockPos());
            }
        }
    }

    public static boolean isAttractingNearby(Level level, BlockPos targetPos) {
        Set<BlockPos> set = ATTRACTING_EMITTERS.get(level);
        if (set == null || set.isEmpty()) return false;
        for (BlockPos pos : set) {
            if (pos.distSqr(targetPos) <= PROTECTION_RADIUS_SQ) return true;
        }
        return false;
    }

    /** Returns true if any Protection OR Anti-Grief emitter covers {@code targetPos} (used for mobs, meteors, explosions, etc.). */
    public static boolean isProtectionNearby(Level level, BlockPos targetPos) {
        return isProtectionNearby(level, targetPos, null);
    }

    /** Returns true if any Protection OR Anti-Grief emitter (excluding {@code excludePos}) covers {@code targetPos}. */
    public static boolean isProtectionNearby(Level level, BlockPos targetPos, @Nullable BlockPos excludePos) {
        return isEmitterNearby(level, targetPos, excludePos, true);
    }

    /** Returns true ONLY if a full Protection emitter covers {@code targetPos} (Anti-Grief emitters allow player actions). */
    public static boolean isFullProtectionNearby(Level level, BlockPos targetPos) {
        return isFullProtectionNearby(level, targetPos, null);
    }

    /** Returns true ONLY if a full Protection emitter (excluding {@code excludePos}) covers {@code targetPos}. */
    public static boolean isFullProtectionNearby(Level level, BlockPos targetPos, @Nullable BlockPos excludePos) {
        return isEmitterNearby(level, targetPos, excludePos, false);
    }

    private static boolean isEmitterNearby(Level level, BlockPos targetPos, @Nullable BlockPos excludePos, boolean includeAntiGrief) {
        if (level == null || targetPos == null) return false;

        if (level instanceof ServerLevel serverLevel) {
            ProtectionFieldSavedData data = ProtectionFieldSavedData.get(serverLevel);
            if (data.isEmpty()) return false;

            if (checkServerEmitterSet(serverLevel, data, data.getEmitters(), ForcefieldVariant.PROTECTION, targetPos, excludePos)) {
                return true;
            }
            return includeAntiGrief && checkServerEmitterSet(
                    serverLevel, data, data.getAntiGriefEmitters(), ForcefieldVariant.ANTI_GRIEF, targetPos, excludePos);
        } else {
            if (checkClientSet(CLIENT_PROTECTION_EMITTERS.get(level), targetPos, excludePos)) {
                return true;
            }
            return includeAntiGrief && checkClientSet(CLIENT_ANTI_GRIEF_EMITTERS.get(level), targetPos, excludePos);
        }
    }

    private static boolean checkServerEmitterSet(ServerLevel serverLevel, ProtectionFieldSavedData data,
                                                 Set<BlockPos> positions, ForcefieldVariant expectedVariant,
                                                 BlockPos targetPos, @Nullable BlockPos excludePos) {
        if (positions.isEmpty()) return false;
        List<BlockPos> stale = null;
        boolean found = false;
        for (BlockPos pos : positions) {
            if (pos.equals(excludePos)) continue;
            if (pos.distSqr(targetPos) <= PROTECTION_RADIUS_SQ) {
                if (serverLevel.isLoaded(pos)) {
                    BlockState st = serverLevel.getBlockState(pos);
                    if (!(st.getBlock() instanceof ForcefieldEmitterBlock fb) || fb.getVariant() != expectedVariant) {
                        if (stale == null) stale = new ArrayList<>();
                        stale.add(pos);
                        continue;
                    }
                    if (serverLevel.getBlockEntity(pos) instanceof ForcefieldEmitterBlockEntity be && !be.isActive()) {
                        if (stale == null) stale = new ArrayList<>();
                        stale.add(pos);
                        continue;
                    }
                }
                found = true;
                break;
            }
        }
        if (stale != null) {
            for (BlockPos s : stale) {
                data.removeEmitter(s);
            }
        }
        return found;
    }

    private static boolean checkClientSet(@Nullable Set<BlockPos> set, BlockPos targetPos, @Nullable BlockPos excludePos) {
        if (set == null || set.isEmpty()) return false;
        for (BlockPos pos : set) {
            if (pos.equals(excludePos)) continue;
            if (pos.distSqr(targetPos) <= PROTECTION_RADIUS_SQ) return true;
        }
        return false;
    }

    /**
     * Returns true if any active Protective or Anti-Grief Forcefield Emitter's 32-block shield overlaps
     * the sphere of radius {@code areaRadius} around {@code center}.
     */
    public static boolean isProtectionOverlappingArea(Level level, BlockPos center, double areaRadius) {
        if (level == null || center == null) return false;
        double combined = PROTECTION_RADIUS + Math.max(0.0, areaRadius);
        double combinedSq = combined * combined;

        if (level instanceof ServerLevel serverLevel) {
            ProtectionFieldSavedData data = ProtectionFieldSavedData.get(serverLevel);
            if (data.isEmpty()) return false;
            for (BlockPos pos : data.getEmitters()) {
                if (pos.distSqr(center) <= combinedSq) return true;
            }
            for (BlockPos pos : data.getAntiGriefEmitters()) {
                if (pos.distSqr(center) <= combinedSq) return true;
            }
            return false;
        } else {
            Set<BlockPos> set = CLIENT_PROTECTION_EMITTERS.get(level);
            if (set != null) {
                for (BlockPos pos : set) {
                    if (pos.distSqr(center) <= combinedSq) return true;
                }
            }
            Set<BlockPos> antiGrief = CLIENT_ANTI_GRIEF_EMITTERS.get(level);
            if (antiGrief != null) {
                for (BlockPos pos : antiGrief) {
                    if (pos.distSqr(center) <= combinedSq) return true;
                }
            }
            return false;
        }
    }

    /**
     * Unified block-destruction permission check for boss/cataclysm explosions:
     * requires non-dungeon dimension, {@code mobGriefing == true}, and no overlapping Protective Emitter.
     */
    public static boolean canDestroyBlocksInArea(Level level, BlockPos explosionCenter, double explosionRadius) {
        if (level.dimension().location().getPath().startsWith("dungeon_")) {
            return false;
        }
        if (!level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        return !isProtectionOverlappingArea(level, explosionCenter, explosionRadius);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("IsActive", isActive);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        isActive = !tag.contains("IsActive") || tag.getBoolean("IsActive");
        if (level != null) {
            if (!level.isClientSide) {
                syncServerRegistration();
            } else {
                syncClientRegistration();
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("IsActive", isActive);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ForcefieldEmitterBlockEntity pEntity) {
        if (level.isClientSide) return;

        ForcefieldVariant variant = pEntity.getVariant();
        // Only Repellent works when inactive
        if (!pEntity.isActive() && variant != ForcefieldVariant.REPELLENT) return;

        // Every 20 ticks
        if (level.getGameTime() % 20 == 0) {
            if (variant == ForcefieldVariant.REPELLENT) {
                pEntity.tickRepellent();
            } else if (variant == ForcefieldVariant.MODIFIER) {
                pEntity.tickModifier();
            }
        }
    }

    private void tickRepellent() {
        AABB bounds = new AABB(worldPosition).inflate(24);
        List<net.minecraft.world.entity.PathfinderMob> candidates = level.getEntitiesOfClass(
                net.minecraft.world.entity.PathfinderMob.class, bounds,
                net.ganyusbathwater.oririmod.util.ModTags.Entities::isMonster);
        for (net.minecraft.world.entity.PathfinderMob monster : candidates) {
            boolean hasFlee = false;
            for (net.minecraft.world.entity.ai.goal.WrappedGoal goal : monster.goalSelector.getAvailableGoals()) {
                if (goal.getGoal() instanceof FleeBlockGoal flee && flee.getTargetPos().equals(worldPosition)) {
                    hasFlee = true;
                    break;
                }
            }
            if (!hasFlee) {
                monster.goalSelector.addGoal(1, new FleeBlockGoal(monster, worldPosition, 24.0f, 1.0, 1.2));
            }
        }
    }

    private void tickModifier() {
        AABB bounds = new AABB(worldPosition).inflate(32);
        List<Player> players = level.getEntitiesOfClass(Player.class, bounds);
        if (players.isEmpty()) return;

        net.minecraft.world.Difficulty difficulty = level.getDifficulty();
        if (difficulty == net.minecraft.world.Difficulty.PEACEFUL) return;

        int numEffects = 0;
        int amplifier = 0;

        switch (difficulty) {
            case EASY -> { numEffects = 1 + level.random.nextInt(2); amplifier = 0; } // 1-2 effects, 10%
            case NORMAL -> { numEffects = 2 + level.random.nextInt(3); amplifier = 1; } // 2-4 effects, 15%
            case HARD -> { numEffects = 3 + level.random.nextInt(5); amplifier = 2; } // 3-7 effects, 20%
        }

        if (level.getLevelData().isHardcore()) {
            numEffects = 7;
            amplifier = 3; // 25%
        }

        List<Holder<MobEffect>> allEffects = List.of(
                ModEffects.FORCEFIELD_PENALTY_HEALTH,
                ModEffects.FORCEFIELD_PENALTY_ARMOR,
                ModEffects.FORCEFIELD_PENALTY_ARMOR_TOUGHNESS,
                ModEffects.FORCEFIELD_PENALTY_ATTACK_DAMAGE,
                ModEffects.FORCEFIELD_PENALTY_ATTACK_SPEED,
                ModEffects.FORCEFIELD_PENALTY_BURNING_TIME,
                ModEffects.FORCEFIELD_PENALTY_FALL_DAMAGE
        );

        for (Player player : players) {
            long seed = worldPosition.asLong() ^ player.getUUID().getMostSignificantBits();
            Random random = new Random(seed);

            List<Holder<MobEffect>> shuffled = new ArrayList<>(allEffects);
            Collections.shuffle(shuffled, random);

            int toApply = Math.min(numEffects, shuffled.size());
            for (int i = 0; i < toApply; i++) {
                // 200 ticks (10 seconds), false for ambient, false for visible, true for showIcon
                player.addEffect(new MobEffectInstance(shuffled.get(i), 200, amplifier, false, false, true));
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 0, event -> {
            event.getController().setAnimation(RawAnimation.begin().thenLoop("forcefield_emitter_idle"));
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
