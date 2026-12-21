package net.ganyusbathwater.oririmod.world.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Per-dimension persistent SavedData storing known Elderwoods Portal corners
 * and source -> destination portal links.
 *
 * Avoids scanning and synchronously generating hundreds of unvisited chunks
 * when searching for an existing portal, and guarantees multiple players
 * entering the same portal always arrive at the same linked destination portal.
 */
public class ElderwoodsPortalSavedData extends SavedData {

    private static final String DATA_NAME = "oririmod_elderwoods_portals";

    private final Set<BlockPos> portals = new HashSet<>();
    private final Map<BlockPos, BlockPos> links = new HashMap<>();

    public ElderwoodsPortalSavedData() {
    }

    public static ElderwoodsPortalSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ElderwoodsPortalSavedData::new, ElderwoodsPortalSavedData::load),
                DATA_NAME
        );
    }

    public static ElderwoodsPortalSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        ElderwoodsPortalSavedData data = new ElderwoodsPortalSavedData();
        if (tag.contains("Portals")) {
            long[] raw = tag.getLongArray("Portals");
            for (long packed : raw) {
                data.portals.add(BlockPos.of(packed).immutable());
            }
        }
        if (tag.contains("LinkSources") && tag.contains("LinkTargets")) {
            long[] sources = tag.getLongArray("LinkSources");
            long[] targets = tag.getLongArray("LinkTargets");
            int len = Math.min(sources.length, targets.length);
            for (int i = 0; i < len; i++) {
                data.links.put(BlockPos.of(sources[i]).immutable(), BlockPos.of(targets[i]).immutable());
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] portalArr = new long[portals.size()];
        int idx = 0;
        for (BlockPos pos : portals) {
            portalArr[idx++] = pos.asLong();
        }
        tag.put("Portals", new LongArrayTag(portalArr));

        long[] sources = new long[links.size()];
        long[] targets = new long[links.size()];
        int linkIdx = 0;
        for (Map.Entry<BlockPos, BlockPos> entry : links.entrySet()) {
            sources[linkIdx] = entry.getKey().asLong();
            targets[linkIdx] = entry.getValue().asLong();
            linkIdx++;
        }
        tag.put("LinkSources", new LongArrayTag(sources));
        tag.put("LinkTargets", new LongArrayTag(targets));
        return tag;
    }

    public void addPortal(BlockPos cornerPos) {
        if (portals.add(cornerPos.immutable())) {
            setDirty();
        }
    }

    public void removePortal(BlockPos cornerPos) {
        boolean changed = portals.remove(cornerPos);
        if (links.remove(cornerPos) != null) {
            changed = true;
        }
        if (changed) {
            setDirty();
        }
    }

    public Set<BlockPos> getPortals() {
        return Collections.unmodifiableSet(portals);
    }

    @Nullable
    public BlockPos getLink(BlockPos sourceCorner) {
        return links.get(sourceCorner);
    }

    public void setLink(BlockPos sourceCorner, BlockPos destCorner) {
        BlockPos src = sourceCorner.immutable();
        BlockPos dst = destCorner.immutable();
        BlockPos prev = links.put(src, dst);
        if (!dst.equals(prev)) {
            setDirty();
        }
    }

    public void removeLink(BlockPos sourceCorner) {
        if (links.remove(sourceCorner) != null) {
            setDirty();
        }
    }
}
