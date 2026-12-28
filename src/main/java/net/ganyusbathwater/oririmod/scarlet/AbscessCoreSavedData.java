package net.ganyusbathwater.oririmod.scarlet;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.ganyusbathwater.oririmod.worldgen.AbscessCaveCarverHelper;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Per-dimension SavedData tracking Abscess Cave biome pockets:
 * - Every Abscess Cave pocket has ONE deterministic central Core (Abscess Heart miniboss).
 * - Pockets start ALIVE by default (so the entire Abscess Cave is living Flesh Stone & viable Sepsis Ore).
 * - Once a pocket's Abscess Heart is defeated, its core coordinate is recorded in defeatedCores,
 *   causing the entire biome pocket to slowly decay naturally into Necrotic Flesh Stone
 *   (except blocks locally hydrated by Scarlet Pus or Blood Water under the Hybrid rule).
 */
public class AbscessCoreSavedData extends SavedData {

    private static final String DATA_NAME = "oririmod_abscess_cores";
    private static final String TAG_DEFEATED = "DefeatedCores";
    private static final String TAG_SPAWNED = "SpawnedHearts";

    private final LongOpenHashSet defeatedCores = new LongOpenHashSet();
    private final LongOpenHashSet spawnedHearts = new LongOpenHashSet();

    public AbscessCoreSavedData() {
    }

    public static AbscessCoreSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(AbscessCoreSavedData::new, AbscessCoreSavedData::load),
                DATA_NAME
        );
    }

    public static AbscessCoreSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        AbscessCoreSavedData data = new AbscessCoreSavedData();
        for (long packed : tag.getLongArray(TAG_DEFEATED)) {
            data.defeatedCores.add(packed);
        }
        for (long packed : tag.getLongArray(TAG_SPAWNED)) {
            data.spawnedHearts.add(packed);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray(TAG_DEFEATED, defeatedCores.toLongArray());
        tag.putLongArray(TAG_SPAWNED, spawnedHearts.toLongArray());
        return tag;
    }

    public boolean isPocketDefeated(BlockPos corePos) {
        return defeatedCores.contains(corePos.asLong());
    }

    public void markPocketDefeated(BlockPos corePos) {
        if (defeatedCores.add(corePos.asLong())) {
            setDirty();
        }
    }

    public boolean hasSpawnedHeart(BlockPos corePos) {
        return spawnedHearts.contains(corePos.asLong());
    }

    public void markHeartSpawned(BlockPos corePos) {
        if (spawnedHearts.add(corePos.asLong())) {
            setDirty();
        }
    }

    @Nullable
    public static AbscessCaveCarverHelper.CoreSiteValidator getValidator(ServerLevel level) {
        if (level.getChunkSource().getGenerator().getBiomeSource() instanceof ElderwoodsBiomeSource ebs) {
            return ebs::isValidAbscessCoreSite;
        }
        return null;
    }

    /**
     * Returns true if {@code pos} lies inside an Abscess Cave pocket whose central Abscess Heart
     * has NOT been defeated yet. Uses O(1) deterministic pocket math + hash lookup (zero block scans).
     */
    public static boolean isSustainedByLivingCore(ServerLevel level, BlockPos pos) {
        AbscessCaveCarverHelper.PocketInfo pocket = AbscessCaveCarverHelper.findOwningPocketCore(
                pos.getX(), pos.getY(), pos.getZ(), level.getSeed(), getValidator(level));
        if (pocket == null) {
            return false;
        }
        AbscessCoreSavedData data = get(level);
        return !data.isPocketDefeated(pocket.corePos());
    }
}
