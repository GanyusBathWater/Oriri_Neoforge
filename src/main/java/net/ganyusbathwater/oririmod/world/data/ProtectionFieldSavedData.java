package net.ganyusbathwater.oririmod.world.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Per-dimension persistent SavedData storing all active Protection Forcefield Emitter positions.
 * Ensures the 32-block protection sphere remains 100% omnipresent across server restarts
 * and even when the emitter's own chunk is unloaded.
 */
public class ProtectionFieldSavedData extends SavedData {

    private static final String DATA_NAME = "oririmod_protection_emitters";

    private final Set<BlockPos> emitters = new HashSet<>();
    private final Set<BlockPos> antiGriefEmitters = new HashSet<>();

    public ProtectionFieldSavedData() {
    }

    public static ProtectionFieldSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ProtectionFieldSavedData::new, ProtectionFieldSavedData::load),
                DATA_NAME
        );
    }

    public static ProtectionFieldSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        ProtectionFieldSavedData data = new ProtectionFieldSavedData();
        if (tag.contains("Positions")) {
            long[] raw = tag.getLongArray("Positions");
            for (long packed : raw) {
                data.emitters.add(BlockPos.of(packed).immutable());
            }
        }
        if (tag.contains("AntiGriefPositions")) {
            long[] raw = tag.getLongArray("AntiGriefPositions");
            for (long packed : raw) {
                data.antiGriefEmitters.add(BlockPos.of(packed).immutable());
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Positions", new LongArrayTag(packPositions(emitters)));
        tag.put("AntiGriefPositions", new LongArrayTag(packPositions(antiGriefEmitters)));
        return tag;
    }

    private static long[] packPositions(Set<BlockPos> set) {
        long[] packed = new long[set.size()];
        int idx = 0;
        for (BlockPos pos : set) {
            packed[idx++] = pos.asLong();
        }
        return packed;
    }

    public void addEmitter(BlockPos pos) {
        addEmitter(pos, false);
    }

    public void addEmitter(BlockPos pos, boolean antiGrief) {
        Set<BlockPos> target = antiGrief ? antiGriefEmitters : emitters;
        if (target.add(pos.immutable())) {
            setDirty();
        }
    }

    public void removeEmitter(BlockPos pos) {
        boolean removed = emitters.remove(pos);
        removed |= antiGriefEmitters.remove(pos);
        if (removed) {
            setDirty();
        }
    }

    public Set<BlockPos> getEmitters() {
        return Collections.unmodifiableSet(emitters);
    }

    public Set<BlockPos> getAntiGriefEmitters() {
        return Collections.unmodifiableSet(antiGriefEmitters);
    }

    public boolean isEmpty() {
        return emitters.isEmpty() && antiGriefEmitters.isEmpty();
    }
}
