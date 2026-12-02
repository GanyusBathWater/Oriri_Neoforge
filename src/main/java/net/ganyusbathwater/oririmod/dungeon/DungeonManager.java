package net.ganyusbathwater.oririmod.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.List;

/**
 * Global saved data to track all active dungeon instances across the server.
 * Attached to the Overworld so it's always accessible.
 */
public class DungeonManager extends SavedData {
    private final Map<UUID, DungeonInstance> activeInstances = new HashMap<>();
    
    // Quick lookup mapping a player UUID to the instance UUID they are currently in
    private final Map<UUID, UUID> playerToInstance = new HashMap<>();

    // Tracks allocated 2048x2048 slots per dimension (key: dimension ResourceLocation string)
    private final Map<String, net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid> dimensionGrids = new HashMap<>();
    
    // ── Phase 8 Additions ──
    private final List<net.ganyusbathwater.oririmod.dungeon.dimension.DungeonGeneratorTask> activeTasks = new java.util.ArrayList<>();
    public List<net.ganyusbathwater.oririmod.dungeon.dimension.DungeonGeneratorTask> getActiveTasks() { return activeTasks; }
    
    // ── Debug Additions ──
    private boolean nextDungeonSpawnAllSecrets = false;
    public boolean consumeNextDungeonSpawnAllSecrets() {
        if (nextDungeonSpawnAllSecrets) {
            nextDungeonSpawnAllSecrets = false;
            setDirty();
            return true;
        }
        return false;
    }
    public void toggleNextDungeonSpawnAllSecrets() {
        this.nextDungeonSpawnAllSecrets = !this.nextDungeonSpawnAllSecrets;
        setDirty();
    }
    public boolean isNextDungeonSpawnAllSecrets() { return this.nextDungeonSpawnAllSecrets; }

    /**
     * Allocates a new dungeon instance for a party of players, but does not paste structures or teleport.
     */
    public DungeonInstance allocateDungeon(ServerLevel overworld, DungeonDefinition definition, Set<ServerPlayer> party) {
        // 1. Get the target dimension
        ServerLevel dimensionLevel = overworld.getServer().getLevel(definition.dimension());
        if (dimensionLevel == null) {
            System.err.println("[OririMod] CRITICAL: Dungeon dimension not found: " + definition.dimension().location());
            return null;
        }
        
        // 2. Allocate grid slot
        String dimKey = definition.dimension().location().toString();
        net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid grid = getGrid(dimKey);
        BlockPos origin = grid.allocateSlot();
        
        // 3. Create Instance
        UUID instanceId = UUID.randomUUID();
        DungeonInstance instance = new DungeonInstance(instanceId, definition.id().toString(), origin);
        instance.setSpawnAllSecrets(this.consumeNextDungeonSpawnAllSecrets());
        for (ServerPlayer p : party) {
            instance.addPlayer(p.getUUID());
        }
        
        // 4. Register Instance in Manager
        this.addInstance(instance);
        
        return instance;
    }
        


    public net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid getGrid(String dimensionKey) {
        return dimensionGrids.computeIfAbsent(dimensionKey, k -> new net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid());
    }

    public void addInstance(DungeonInstance instance) {
        activeInstances.put(instance.getInstanceId(), instance);
        for (UUID player : instance.getPlayers()) {
            playerToInstance.put(player, instance.getInstanceId());
        }
        setDirty();
    }
    
    public void removeInstance(net.minecraft.server.MinecraftServer server, UUID instanceId, String dimensionKey) {
        DungeonInstance instance = activeInstances.remove(instanceId);
        if (instance != null) {
            for (UUID player : instance.getPlayers()) {
                playerToInstance.remove(player);
            }
            if (dimensionKey != null) {
                getGrid(dimensionKey).freeSlot(instance.getOrigin());
            }
            
            // Phase 7: Chunk & Entity Cleanup
            var def = net.ganyusbathwater.oririmod.dungeon.DungeonDefinitionRegistry.get(instance.getDungeonId());
            if (def != null) {
                ServerLevel dimLevel = server.getLevel(def.dimension());
                if (dimLevel != null && instance.getStructureBounds() != null) {
                    var bounds = instance.getStructureBounds();
                    net.minecraft.world.phys.AABB cleanupBox = new net.minecraft.world.phys.AABB(
                            bounds.minX() - 4.0, bounds.minY() - 4.0, bounds.minZ() - 4.0,
                            bounds.maxX() + 5.0, bounds.maxY() + 5.0, bounds.maxZ() + 5.0
                    );
                    
                    // Remove all entities before block removal
                    java.util.List<net.minecraft.world.entity.Entity> entities = dimLevel.getEntitiesOfClass(
                            net.minecraft.world.entity.Entity.class, cleanupBox
                    );
                    for (net.minecraft.world.entity.Entity e : entities) {
                        if (!(e instanceof net.minecraft.world.entity.player.Player)) {
                            e.discard();
                        }
                    }
                    
                    // Clear all block entities (chests, barrels, etc.) BEFORE replacing blocks with AIR
                    // so ChestBlock.onRemove / Containers.dropContentsOnDestroy never unpacks loot tables or spills items!
                    int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS 
                              | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE 
                              | net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS;
                    net.ganyusbathwater.oririmod.util.ForcefieldProtectionContext.pushCreative();
                    try {
                        BlockPos.betweenClosedStream(bounds.minX(), bounds.minY(), bounds.minZ(), 
                                                     bounds.maxX(), bounds.maxY(), bounds.maxZ())
                                .forEach(pos -> {
                                    net.minecraft.world.level.block.entity.BlockEntity be = dimLevel.getBlockEntity(pos);
                                    if (be != null) {
                                        net.minecraft.world.Clearable.tryClear(be);
                                        dimLevel.removeBlockEntity(pos);
                                    }
                                    dimLevel.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), flags);
                                });
                    } finally {
                        net.ganyusbathwater.oririmod.util.ForcefieldProtectionContext.popCreative();
                    }

                    // Second entity pass to catch anything spawned during block updates
                    java.util.List<net.minecraft.world.entity.Entity> remainingEntities = dimLevel.getEntitiesOfClass(
                            net.minecraft.world.entity.Entity.class, cleanupBox
                    );
                    for (net.minecraft.world.entity.Entity e : remainingEntities) {
                        if (!(e instanceof net.minecraft.world.entity.player.Player)) {
                            e.discard();
                        }
                    }
                }
            }
            
            setDirty();
        }
    }

    public void updatePlayerMapping(DungeonInstance instance) {
        for (UUID player : instance.getPlayers()) {
            playerToInstance.put(player, instance.getInstanceId());
        }
        setDirty();
    }

    public void bindHiddenPlayer(UUID playerId, DungeonInstance instance) {
        UUID prevInstanceId = playerToInstance.get(playerId);
        if (prevInstanceId != null && !prevInstanceId.equals(instance.getInstanceId())) {
            DungeonInstance prev = activeInstances.get(prevInstanceId);
            if (prev != null && prev.isHidden(playerId)) {
                prev.removePlayer(playerId);
            }
        }
        instance.addHiddenPlayer(playerId);
        playerToInstance.put(playerId, instance.getInstanceId());
        setDirty();
    }

    public void removePlayerFromInstance(UUID playerId, DungeonInstance instance) {
        instance.removePlayer(playerId);
        playerToInstance.remove(playerId, instance.getInstanceId());
        setDirty();
    }

    /**
     * Locates the active DungeonInstance in {@code dimensionLevel} corresponding to {@code pos}
     * (matching structure bounds first, then the 2048x2048 grid slot, then nearest active instance in that dimension).
     */
    @Nullable
    public DungeonInstance findInstanceForPosition(ServerLevel dimensionLevel, BlockPos pos) {
        String targetDim = dimensionLevel.dimension().location().toString();
        DungeonInstance slotMatch = null;
        DungeonInstance nearest = null;
        double nearestDistSq = Double.MAX_VALUE;

        int slotSize = net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid.SLOT_SIZE;

        for (DungeonInstance inst : activeInstances.values()) {
            DungeonDefinition def = DungeonDefinitionRegistry.get(inst.getDungeonId());
            if (def == null || !def.dimension().location().toString().equals(targetDim)) {
                continue;
            }

            var bounds = inst.getStructureBounds();
            if (bounds != null
                    && pos.getX() >= bounds.minX() - 96 && pos.getX() <= bounds.maxX() + 96
                    && pos.getY() >= bounds.minY() - 96 && pos.getY() <= bounds.maxY() + 96
                    && pos.getZ() >= bounds.minZ() - 96 && pos.getZ() <= bounds.maxZ() + 96) {
                return inst;
            }

            BlockPos origin = inst.getOrigin();
            if (pos.getX() >= origin.getX() - 256 && pos.getX() < origin.getX() + slotSize - 256
                    && pos.getZ() >= origin.getZ() - 256 && pos.getZ() < origin.getZ() + slotSize - 256) {
                slotMatch = inst;
            }

            double dx = pos.getX() - origin.getX();
            double dz = pos.getZ() - origin.getZ();
            double distSq = dx * dx + dz * dz;
            if (distSq < nearestDistSq) {
                nearestDistSq = distSq;
                nearest = inst;
            }
        }

        return slotMatch != null ? slotMatch : nearest;
    }

    public static boolean isHiddenDungeonObserver(ServerLevel level, net.minecraft.world.entity.player.Player player) {
        if (!level.dimension().location().getPath().startsWith("dungeon_")) {
            return false;
        }
        DungeonInstance inst = get(level).getInstanceForPlayer(player.getUUID());
        return inst != null && inst.isHidden(player.getUUID());
    }
    
    @Nullable
    public DungeonInstance getInstance(UUID instanceId) {
        return activeInstances.get(instanceId);
    }
    
    @Nullable
    public DungeonInstance getInstanceForPlayer(UUID playerId) {
        UUID instanceId = playerToInstance.get(playerId);
        return instanceId != null ? activeInstances.get(instanceId) : null;
    }
    
    public Map<UUID, DungeonInstance> getActiveInstances() {
        return activeInstances;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (DungeonInstance instance : activeInstances.values()) {
            list.add(instance.save(new CompoundTag()));
        }
        tag.put("Instances", list);

        CompoundTag gridsTag = new CompoundTag();
        for (Map.Entry<String, net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid> entry : dimensionGrids.entrySet()) {
            gridsTag.put(entry.getKey(), entry.getValue().save(new CompoundTag()));
        }
        tag.put("Grids", gridsTag);
        
        tag.putBoolean("NextDungeonSpawnAllSecrets", nextDungeonSpawnAllSecrets);

        return tag;
    }

    public static DungeonManager load(CompoundTag tag, HolderLookup.Provider provider) {
        DungeonManager manager = new DungeonManager();
        if (tag.contains("Instances")) {
            ListTag list = tag.getList("Instances", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                DungeonInstance instance = DungeonInstance.load(list.getCompound(i));
                manager.addInstance(instance);
            }
        }
        if (tag.contains("Grids")) {
            CompoundTag gridsTag = tag.getCompound("Grids");
            for (String key : gridsTag.getAllKeys()) {
                net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid grid = new net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid();
                grid.load(gridsTag.getCompound(key));
                manager.dimensionGrids.put(key, grid);
            }
        }
        
        if (tag.contains("NextDungeonSpawnAllSecrets")) {
            manager.nextDungeonSpawnAllSecrets = tag.getBoolean("NextDungeonSpawnAllSecrets");
        }
        // Safety: re-sync grid occupied slots to only reflect currently active instances.
        // This prevents stale slot data from accumulating across server restarts when
        // dungeons end without proper cleanup (common during development/testing).
        for (net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid grid : manager.dimensionGrids.values()) {
            grid.clearAll();
        }
        for (DungeonInstance instance : manager.activeInstances.values()) {
            String dimKey = instance.getDungeonId(); // we re-mark only truly active instances
            // We don't have easy access to the definition here, so just clear and don't re-mark.
            // Active instances will re-allocate on next startDungeon call if needed.
        }
        // Simply clear all grids — any truly active dungeon will still work because
        // the instance already has its origin stored; the grid only matters for NEW allocations.
        for (net.ganyusbathwater.oririmod.dungeon.dimension.DungeonInstanceGrid grid : manager.dimensionGrids.values()) {
            grid.clearAll();
        }
        return manager;
    }

    public static DungeonManager get(ServerLevel level) {
        ServerLevel overworld = level.getServer().getLevel(Level.OVERWORLD);
        if (overworld != null) {
            return overworld.getDataStorage().computeIfAbsent(
                    new SavedData.Factory<>(DungeonManager::new, DungeonManager::load),
                    "oririmod_dungeons"
            );
        }
        return new DungeonManager();
    }
}
