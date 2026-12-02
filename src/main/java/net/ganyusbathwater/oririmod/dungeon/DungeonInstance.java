package net.ganyusbathwater.oririmod.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.ganyusbathwater.oririmod.dungeon.stage.DungeonStage;
import net.ganyusbathwater.oririmod.dungeon.stage.StageDefinition;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Represents an active run of a dungeon. Holds runtime state such as the assigned
 * slot origin in the dimension, participating players, and current stage progress.
 */
public class DungeonInstance {
    private final UUID instanceId;
    private final String dungeonId; // References DungeonDefinition.id
    private final BlockPos origin; // Slot origin in the dimension
    private final Set<UUID> players = new HashSet<>();
    private final Map<UUID, Integer> playerLives = new HashMap<>();
    private final Set<UUID> spectators = new HashSet<>();
    private final Set<UUID> hiddenPlayers = new HashSet<>();
    private String currentStage = "stage_0";
    private int ticksActive = 0;
    private String lastActiveObjectiveText = "";
    
    private boolean hasStarted = false;
    private boolean isComplete = false;
    private boolean isBossDefeated = false;
    private int ticksSinceComplete = 0;
    private boolean debugLogging = false;
    private boolean spawnAllSecrets = false;
    private boolean infiniteLives = false;
    private boolean showDebugZones = false;

    // ── Stage Block Snapshots (for reverting stage doors / area modifiers / barriers when turning back stages) ──
    private final Map<Integer, Map<BlockPos, net.minecraft.world.level.block.state.BlockState>> stageBlockSnapshots = new HashMap<>();

    public boolean hasStarted() { return hasStarted; }
    public void setStarted(boolean s) { this.hasStarted = s; }

    public boolean isSpawnAllSecrets() { return spawnAllSecrets; }
    public void setSpawnAllSecrets(boolean b) { this.spawnAllSecrets = b; }

    public boolean isInfiniteLives() { return infiniteLives; }
    public void setInfiniteLives(boolean infiniteLives) { this.infiniteLives = infiniteLives; }

    public boolean isShowDebugZones() { return showDebugZones; }
    public void setShowDebugZones(boolean showDebugZones) { this.showDebugZones = showDebugZones; }

    public void recordStageBlockChange(int stageIndex, BlockPos pos, net.minecraft.world.level.block.state.BlockState originalState) {
        stageBlockSnapshots.computeIfAbsent(stageIndex, k -> new java.util.LinkedHashMap<>())
                .putIfAbsent(pos.immutable(), originalState);
    }

    public void revertStageBlockChanges(net.minecraft.server.level.ServerLevel level, int stageIndex) {
        Map<BlockPos, net.minecraft.world.level.block.state.BlockState> snapshot = stageBlockSnapshots.remove(stageIndex);
        if (snapshot != null) {
            for (Map.Entry<BlockPos, net.minecraft.world.level.block.state.BlockState> entry : snapshot.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), 3);
            }
        }
    }

    // ── Stage runtime state (not persisted — rebuilt from markers on reload) ──
    private List<StageDefinition> stageDefinitions = new ArrayList<>();
    private int currentStageIndex = 0;
    @Nullable private DungeonStage activeStage = null;
    
    // ── Phase 7 Additions ──
    @Nullable private net.minecraft.world.level.levelgen.structure.BoundingBox structureBounds = null;
    @Nullable private BlockPos lootChestPos = null;
    @Nullable private Float lootChestYRot = null;
    @Nullable private String lootChestTable = null;
    @Nullable private BlockPos playerSpawnPos = null;
    
    // ── Secret Rooms / Areas ──
    private boolean secretsInitialized = false;
    private final Set<BlockPos> secretChestPositions = new HashSet<>();
    private final Set<BlockPos> secretButtonPositions = new HashSet<>();
    private final Set<BlockPos> pressedSecretButtons = new HashSet<>();
    @Nullable private String secretButtonLootTable = null;
    private final List<String> secretPlacementLogs = new ArrayList<>();
    private int secretPlacementIssues = 0;
    
    // ── Death Areas ──
    private final List<net.ganyusbathwater.oririmod.dungeon.stage.StageDefinition.DeathAreaEntry> globalDeathAreas = new ArrayList<>();


    public DungeonInstance(UUID instanceId, String dungeonId, BlockPos origin) {
        this.instanceId = instanceId;
        this.dungeonId = dungeonId;
        this.origin = origin;
    }

    public void addPlayer(UUID uuid) { 
        this.players.add(uuid); 
        this.hiddenPlayers.remove(uuid);
        this.playerLives.putIfAbsent(uuid, 3);
    }
    public void addHiddenPlayer(UUID uuid) {
        this.players.add(uuid);
        this.hiddenPlayers.add(uuid);
        this.spectators.remove(uuid);
        this.playerLives.remove(uuid);
    }
    public void removePlayer(UUID uuid) { 
        this.players.remove(uuid); 
        this.playerLives.remove(uuid);
        this.spectators.remove(uuid);
        this.hiddenPlayers.remove(uuid);
    }
    public boolean hasPlayer(UUID uuid) { return this.players.contains(uuid); }
    public Set<UUID> getPlayers() { return this.players; }

    public boolean isHidden(UUID uuid) { return this.hiddenPlayers.contains(uuid); }
    public Set<UUID> getHiddenPlayers() { return this.hiddenPlayers; }

    /**
     * Returns all non-hidden dungeon participants (both alive players and dead party spectators).
     * Excludes hidden admin observers so active player count & instance lifecycle ignore them.
     */
    public List<UUID> getParticipantPlayers() {
        List<UUID> participants = new ArrayList<>();
        for (UUID p : players) {
            if (!hiddenPlayers.contains(p)) {
                participants.add(p);
            }
        }
        return participants;
    }

    public int getActivePlayerCount() {
        return getParticipantPlayers().size();
    }

    public int getPlayerLives(UUID uuid) { return this.playerLives.getOrDefault(uuid, 0); }
    public void setPlayerLives(UUID uuid, int lives) { this.playerLives.put(uuid, lives); }
    
    public void addSpectator(UUID uuid) { this.spectators.add(uuid); }
    public boolean isSpectator(UUID uuid) { return this.spectators.contains(uuid); }
    public Set<UUID> getSpectators() { return this.spectators; }
    
    public List<UUID> getAlivePlayers() {
        List<UUID> alive = new ArrayList<>();
        for (UUID p : players) {
            if (!spectators.contains(p) && !hiddenPlayers.contains(p)) alive.add(p);
        }
        return alive;
    }

    public UUID getInstanceId() { return instanceId; }
    public String getDungeonId() { return dungeonId; }
    public BlockPos getOrigin() { return origin; }

    public String getCurrentStage() { return currentStage; }
    public void setCurrentStage(String stage) { this.currentStage = stage; }

    public String getLastActiveObjectiveText() { return lastActiveObjectiveText; }
    public void setLastActiveObjectiveText(String text) { this.lastActiveObjectiveText = text; }

    // Stage runtime accessors
    public List<StageDefinition> getStageDefinitions() { return stageDefinitions; }
    public void setStageDefinitions(List<StageDefinition> defs) { this.stageDefinitions = new ArrayList<>(defs); }
    public int getCurrentStageIndex() { return currentStageIndex; }
    public void setCurrentStageIndex(int idx) { this.currentStageIndex = idx; }
    @Nullable public DungeonStage getActiveStage() { return activeStage; }
    public void setActiveStage(@Nullable DungeonStage stage) { this.activeStage = stage; }
    public boolean hasMoreStages() { return currentStageIndex < stageDefinitions.size(); }

    public int getTicksActive() { return ticksActive; }
    public void tick() { 
        if (!this.isComplete && !this.isBossDefeated) {
            this.ticksActive++; 
        }
        if (this.isComplete) {
            this.ticksSinceComplete++;
        }
    }
    
    public boolean isBossDefeated() { return isBossDefeated; }
    public void setBossDefeated(boolean bossDefeated) { this.isBossDefeated = bossDefeated; }
    
    public boolean isComplete() { return isComplete; }
    public void setComplete(boolean complete) { this.isComplete = complete; }
    public int getTicksSinceComplete() { return ticksSinceComplete; }
    public void resetTicksSinceComplete() { this.ticksSinceComplete = 0; }
    
    public boolean isDebugLoggingEnabled() { return debugLogging; }
    public void setDebugLoggingEnabled(boolean debugLogging) { this.debugLogging = debugLogging; }
    
    @Nullable public net.minecraft.world.level.levelgen.structure.BoundingBox getStructureBounds() { return structureBounds; }
    public void setStructureBounds(@Nullable net.minecraft.world.level.levelgen.structure.BoundingBox bounds) { this.structureBounds = bounds; }
    
    @Nullable public BlockPos getLootChestPos() { return lootChestPos; }
    public void setLootChestPos(@Nullable BlockPos pos) { this.lootChestPos = pos; }
    
    @Nullable public Float getLootChestYRot() { return lootChestYRot; }
    public void setLootChestYRot(@Nullable Float rot) { this.lootChestYRot = rot; }
    
    @Nullable public String getLootChestTable() { return lootChestTable; }
    public void setLootChestTable(@Nullable String table) { this.lootChestTable = table; }
    
    @Nullable public BlockPos getPlayerSpawnPos() { return playerSpawnPos; }
    public void setPlayerSpawnPos(@Nullable BlockPos pos) { this.playerSpawnPos = pos; }

    public boolean isSecretsInitialized() { return secretsInitialized; }
    public void setSecretsInitialized(boolean secretsInitialized) { this.secretsInitialized = secretsInitialized; }
    public Set<BlockPos> getSecretChestPositions() { return secretChestPositions; }
    public Set<BlockPos> getSecretButtonPositions() { return secretButtonPositions; }
    public Set<BlockPos> getPressedSecretButtons() { return pressedSecretButtons; }
    public void addPressedSecretButton(BlockPos pos) { this.pressedSecretButtons.add(pos); }
    @Nullable public String getSecretButtonLootTable() { return secretButtonLootTable; }
    public void setSecretButtonLootTable(@Nullable String table) { this.secretButtonLootTable = table; }
    public List<String> getSecretPlacementLogs() { return secretPlacementLogs; }
    public void addSecretPlacementLog(String log) { this.secretPlacementLogs.add(log); }
    public int getSecretPlacementIssues() { return secretPlacementIssues; }
    public void incrementSecretPlacementIssues() { this.secretPlacementIssues++; }

    public List<net.ganyusbathwater.oririmod.dungeon.stage.StageDefinition.DeathAreaEntry> getGlobalDeathAreas() { return globalDeathAreas; }
    public void addGlobalDeathArea(net.ganyusbathwater.oririmod.dungeon.stage.StageDefinition.DeathAreaEntry entry) { this.globalDeathAreas.add(entry); }

    public CompoundTag save(CompoundTag tag) {
        tag.putUUID("InstanceId", instanceId);
        tag.putString("DungeonId", dungeonId);
        tag.putLong("Origin", origin.asLong());
        
        ListTag playersTag = new ListTag();
        for (UUID uuid : players) {
            CompoundTag pt = new CompoundTag();
            pt.putString("UUID", uuid.toString());
            pt.putInt("Lives", playerLives.getOrDefault(uuid, 3));
            pt.putBoolean("IsSpectator", spectators.contains(uuid));
            pt.putBoolean("IsHidden", hiddenPlayers.contains(uuid));
            playersTag.add(pt);
        }
        tag.put("Players", playersTag);
        
        tag.putString("CurrentStage", currentStage);
        tag.putInt("TicksActive", ticksActive);
        tag.putBoolean("HasStarted", hasStarted);
        tag.putBoolean("IsComplete", isComplete);
        tag.putInt("TicksSinceComplete", ticksSinceComplete);
        tag.putBoolean("IsBossDefeated", isBossDefeated);
        if (lastActiveObjectiveText != null && !lastActiveObjectiveText.isBlank()) {
            tag.putString("LastObjective", lastActiveObjectiveText);
        }

        if (structureBounds != null) {
            tag.putIntArray("StructureBounds", new int[]{
                structureBounds.minX(), structureBounds.minY(), structureBounds.minZ(),
                structureBounds.maxX(), structureBounds.maxY(), structureBounds.maxZ()
            });
        }
        if (lootChestPos != null) {
            tag.putLong("LootChestPos", lootChestPos.asLong());
        }
        if (lootChestYRot != null) {
            tag.putFloat("LootChestYRot", lootChestYRot);
        }
        if (lootChestTable != null && !lootChestTable.isBlank()) {
            tag.putString("LootChestTable", lootChestTable);
        }
        if (playerSpawnPos != null) {
            tag.putLong("PlayerSpawnPos", playerSpawnPos.asLong());
        }
        
        tag.putBoolean("SecretsInitialized", secretsInitialized);
        ListTag secChests = new ListTag();
        for (BlockPos p : secretChestPositions) secChests.add(net.minecraft.nbt.LongTag.valueOf(p.asLong()));
        tag.put("SecretChests", secChests);

        ListTag secButtons = new ListTag();
        for (BlockPos p : secretButtonPositions) secButtons.add(net.minecraft.nbt.LongTag.valueOf(p.asLong()));
        tag.put("SecretButtons", secButtons);
        
        ListTag pressedButtons = new ListTag();
        for (BlockPos p : pressedSecretButtons) pressedButtons.add(net.minecraft.nbt.LongTag.valueOf(p.asLong()));
        tag.put("PressedSecretButtons", pressedButtons);
        
        if (secretButtonLootTable != null) {
            tag.putString("SecretButtonLoot", secretButtonLootTable);
        }
        tag.putInt("SecretPlacementIssues", secretPlacementIssues);
        ListTag placementLogsTag = new ListTag();
        for (String log : secretPlacementLogs) placementLogsTag.add(StringTag.valueOf(log));
        tag.put("SecretPlacementLogs", placementLogsTag);
        
        tag.putBoolean("SpawnAllSecrets", spawnAllSecrets);
        tag.putBoolean("InfiniteLives", infiniteLives);
        tag.putBoolean("DebugLogging", debugLogging);

        return tag;
    }

    public static DungeonInstance load(CompoundTag tag) {
        UUID instanceId = tag.getUUID("InstanceId");
        String dungeonId = tag.getString("DungeonId");
        BlockPos origin = BlockPos.of(tag.getLong("Origin"));
        
        DungeonInstance instance = new DungeonInstance(instanceId, dungeonId, origin);
        
        ListTag playersTag = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int i = 0; i < playersTag.size(); i++) {
            CompoundTag pt = playersTag.getCompound(i);
            UUID pUuid = UUID.fromString(pt.getString("UUID"));
            if (pt.getBoolean("IsHidden")) {
                instance.addHiddenPlayer(pUuid);
            } else {
                instance.addPlayer(pUuid);
                if (pt.contains("Lives")) {
                    instance.setPlayerLives(pUuid, pt.getInt("Lives"));
                }
                if (pt.getBoolean("IsSpectator")) {
                    instance.addSpectator(pUuid);
                }
            }
        }
        
        if (tag.contains("CurrentStage")) {
            instance.setCurrentStage(tag.getString("CurrentStage"));
        }
        if (tag.contains("LastObjective")) {
            instance.setLastActiveObjectiveText(tag.getString("LastObjective"));
        }
        if (tag.contains("TicksActive")) {
            instance.ticksActive = tag.getInt("TicksActive");
        }
        if (tag.contains("IsComplete")) {
            instance.hasStarted = tag.getBoolean("HasStarted");
        instance.isComplete = tag.getBoolean("IsComplete");
        }
        if (tag.contains("TicksSinceComplete")) {
            instance.ticksSinceComplete = tag.getInt("TicksSinceComplete");
        }
        if (tag.contains("IsBossDefeated")) {
            instance.isBossDefeated = tag.getBoolean("IsBossDefeated");
        }
        if (tag.contains("StructureBounds")) {
            int[] b = tag.getIntArray("StructureBounds");
            if (b.length == 6) {
                instance.setStructureBounds(new net.minecraft.world.level.levelgen.structure.BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
            }
        }
        if (tag.contains("LootChestPos")) {
            instance.setLootChestPos(BlockPos.of(tag.getLong("LootChestPos")));
        }
        if (tag.contains("LootChestYRot")) {
            instance.setLootChestYRot(tag.getFloat("LootChestYRot"));
        }
        if (tag.contains("LootChestTable")) {
            instance.setLootChestTable(tag.getString("LootChestTable"));
        }
        if (tag.contains("PlayerSpawnPos")) {
            instance.setPlayerSpawnPos(BlockPos.of(tag.getLong("PlayerSpawnPos")));
        }
        
        if (tag.contains("SecretsInitialized")) {
            instance.setSecretsInitialized(tag.getBoolean("SecretsInitialized"));
        }
        if (tag.contains("SecretChests")) {
            ListTag list = tag.getList("SecretChests", Tag.TAG_LONG);
            for (int i=0; i<list.size(); i++) instance.getSecretChestPositions().add(BlockPos.of(((net.minecraft.nbt.LongTag)list.get(i)).getAsLong()));
        }
        if (tag.contains("SecretButtons")) {
            ListTag list = tag.getList("SecretButtons", Tag.TAG_LONG);
            for (int i=0; i<list.size(); i++) instance.getSecretButtonPositions().add(BlockPos.of(((net.minecraft.nbt.LongTag)list.get(i)).getAsLong()));
        }
        if (tag.contains("PressedSecretButtons")) {
            ListTag list = tag.getList("PressedSecretButtons", Tag.TAG_LONG);
            for (int i=0; i<list.size(); i++) instance.getPressedSecretButtons().add(BlockPos.of(((net.minecraft.nbt.LongTag)list.get(i)).getAsLong()));
        }
        if (tag.contains("SecretButtonLoot")) {
            instance.setSecretButtonLootTable(tag.getString("SecretButtonLoot"));
        }
        if (tag.contains("SecretPlacementIssues")) {
            instance.secretPlacementIssues = tag.getInt("SecretPlacementIssues");
        }
        if (tag.contains("SecretPlacementLogs")) {
            ListTag list = tag.getList("SecretPlacementLogs", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) instance.getSecretPlacementLogs().add(list.getString(i));
        }
        if (tag.contains("SpawnAllSecrets")) {
            instance.setSpawnAllSecrets(tag.getBoolean("SpawnAllSecrets"));
        }
        if (tag.contains("InfiniteLives")) {
            instance.setInfiniteLives(tag.getBoolean("InfiniteLives"));
        }
        if (tag.contains("DebugLogging")) {
            instance.setDebugLoggingEnabled(tag.getBoolean("DebugLogging"));
        }
        
        return instance;
    }
}
