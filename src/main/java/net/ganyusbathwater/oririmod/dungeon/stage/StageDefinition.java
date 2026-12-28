package net.ganyusbathwater.oririmod.dungeon.stage;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable data snapshot parsed from DungeonMarkerEntities for one stage.
 * The DungeonStageManager builds these by scanning the level after structure placement.
 */
public final class StageDefinition {

    public enum TriggerBehavior {
        TELEPORT_PARTY, NO_TELEPORT, REQUIRE_PARTY
    }

    public record SpawnEntry(ResourceLocation entityType, boolean isTag, int count, BlockPos pos, float chance, @Nullable String keyDropItem) {}
    public record InfiniteSpawnEntry(ResourceLocation entityType, boolean isTag, int cooldownTicks, BlockPos pos, float chance, @Nullable String keyDropItem) {}
    public record SwitchEntry(String switchId, BlockPos pos) {}
    public record DoorEntry(String groupId, int requiredSwitches, BlockPos pos) {}
    public record BlockMatchEntry(net.minecraft.resources.ResourceLocation blockId, String stateData, BlockPos pos) {}
    public record AreaModifierEntry(String action, int radius, @Nullable ResourceLocation blockFilter, String extraString, BlockPos pos, float yRot) {}
    public record TriggerEntry(BlockPos pos, int radius, TriggerBehavior behavior) {}
    
    public enum DeathAreaShape { BOX, SPHERE, CYLINDER }
    public record DeathAreaEntry(BlockPos center, DeathAreaShape shape, String dimensions, String scope) {}

    public enum PathfindingSymbolType { RHOMBUS, RIDDLE }
    public enum PathfindingVisibility { WHOLE_STAGE, WHILE_PENDING, WHILE_ACTIVE }
    public record PathfindingMarkerEntry(BlockPos pos, PathfindingSymbolType symbolType,
                                         PathfindingVisibility visibility, int hideRadius, String label) {}


    private final String stageId;
    private final StageType stageType;
    private final List<SpawnEntry> spawnEntries;
    private final List<InfiniteSpawnEntry> infiniteSpawns;
    private final List<SwitchEntry> switches;
    private final List<DoorEntry> doors;
    private final List<BlockMatchEntry> blockMatches;
    private final List<AreaModifierEntry> areaModifiers;
    private final List<TriggerEntry> triggers;
    private final List<TriggerEntry> goals;
    private final List<DeathAreaEntry> deathAreas;
    private final List<PathfindingMarkerEntry> pathfindingMarkers;

    private final int timerTicks;           // For SURVIVE_TIMER stages (in ticks)
    @Nullable private final ResourceLocation bossEntityType; // For BOSS_FIGHT stages
    @Nullable private final BlockPos bossSpawnPos;
    @Nullable private final BlockPos playerSpawnPos; // Where players are positioned at stage start
    @Nullable private final String bossKeyDropItem;
    @Nullable private final String keyDropStageId; // The stage ID to assign to the dropped key
    @Nullable private final String objectiveText;

    private StageDefinition(Builder b) {
        this.stageId = b.stageId;
        this.stageType = b.stageType;
        this.spawnEntries = List.copyOf(b.spawnEntries);
        this.infiniteSpawns = List.copyOf(b.infiniteSpawns);
        this.switches = List.copyOf(b.switches);
        this.doors = List.copyOf(b.doors);
        this.blockMatches = List.copyOf(b.blockMatches);
        this.areaModifiers = List.copyOf(b.areaModifiers);
        this.triggers = List.copyOf(b.triggers);
        this.goals = List.copyOf(b.goals);
        this.deathAreas = List.copyOf(b.deathAreas);
        this.pathfindingMarkers = List.copyOf(b.pathfindingMarkers);
        this.timerTicks = b.timerTicks;
        this.bossEntityType = b.bossEntityType;
        this.bossSpawnPos = b.bossSpawnPos;
        this.playerSpawnPos = b.playerSpawnPos;
        this.bossKeyDropItem = b.bossKeyDropItem;
        this.keyDropStageId = b.keyDropStageId;
        this.objectiveText = b.objectiveText;
    }

    public String getStageId() { return stageId; }
    public StageType getStageType() { return stageType; }
    public List<SpawnEntry> getSpawnEntries() { return spawnEntries; }
    public List<InfiniteSpawnEntry> getInfiniteSpawns() { return infiniteSpawns; }
    public List<SwitchEntry> getSwitches() { return switches; }
    public List<DoorEntry> getDoors() { return doors; }
    public List<BlockMatchEntry> getBlockMatches() { return blockMatches; }
    public List<AreaModifierEntry> getAreaModifiers() { return areaModifiers; }
    public List<TriggerEntry> getTriggers() { return triggers; }
    public List<TriggerEntry> getGoals() { return goals; }
    public List<DeathAreaEntry> getDeathAreas() { return deathAreas; }
    public List<PathfindingMarkerEntry> getPathfindingMarkers() { return pathfindingMarkers; }

    public int getTimerTicks() { return timerTicks; }
    @Nullable public ResourceLocation getBossEntityType() { return bossEntityType; }
    @Nullable public BlockPos getBossSpawnPos() { return bossSpawnPos; }
    @Nullable public BlockPos getPlayerSpawnPos() { return playerSpawnPos; }
    @Nullable public String getBossKeyDropItem() { return bossKeyDropItem; }
    @Nullable public String getKeyDropStageId() { return keyDropStageId; }
    @Nullable public String getObjectiveText() { return objectiveText; }

    // -------------------------------------------------------------------------
    //  Builder
    // -------------------------------------------------------------------------

    public static Builder builder(String stageId, StageType stageType) {
        return new Builder(stageId, stageType);
    }

    public static final class Builder {
        private final String stageId;
        private final StageType stageType;
        private final List<SpawnEntry> spawnEntries = new ArrayList<>();
        private final List<InfiniteSpawnEntry> infiniteSpawns = new ArrayList<>();
        private final List<SwitchEntry> switches = new ArrayList<>();
        private final List<DoorEntry> doors = new ArrayList<>();
        private final List<BlockMatchEntry> blockMatches = new ArrayList<>();
        private final List<AreaModifierEntry> areaModifiers = new ArrayList<>();
        private final List<TriggerEntry> triggers = new ArrayList<>();
        private final List<TriggerEntry> goals = new ArrayList<>();
        private final List<DeathAreaEntry> deathAreas = new ArrayList<>();
        private final List<PathfindingMarkerEntry> pathfindingMarkers = new ArrayList<>();
        private int timerTicks = 0;
        @Nullable private ResourceLocation bossEntityType;
        @Nullable private BlockPos bossSpawnPos;
        @Nullable private BlockPos playerSpawnPos;
        @Nullable private String bossKeyDropItem;
        @Nullable private String keyDropStageId;
        @Nullable private String objectiveText;

        private Builder(String stageId, StageType stageType) {
            this.stageId = stageId;
            this.stageType = stageType;
        }

        public Builder addSpawn(ResourceLocation entityType, boolean isTag, int count, BlockPos pos, float chance, @Nullable String keyDropItem) {
            spawnEntries.add(new SpawnEntry(entityType, isTag, count, pos, chance, keyDropItem));
            return this;
        }

        public Builder addInfiniteSpawn(ResourceLocation entityType, boolean isTag, int cooldownTicks, BlockPos pos, float chance, @Nullable String keyDropItem) {
            infiniteSpawns.add(new InfiniteSpawnEntry(entityType, isTag, cooldownTicks, pos, chance, keyDropItem));
            return this;
        }

        public Builder addSwitch(String switchId, BlockPos pos) {
            switches.add(new SwitchEntry(switchId, pos));
            return this;
        }

        public Builder addDoor(String groupId, int required, BlockPos pos) {
            doors.add(new DoorEntry(groupId, required, pos));
            return this;
        }

        public Builder addBlockMatch(net.minecraft.resources.ResourceLocation blockId, String stateData, BlockPos pos) {
            blockMatches.add(new BlockMatchEntry(blockId, stateData, pos));
            return this;
        }

        public Builder addAreaModifier(String action, int radius, @Nullable ResourceLocation blockFilter, String extraString, BlockPos pos, float yRot) {
            areaModifiers.add(new AreaModifierEntry(action, radius, blockFilter, extraString, pos, yRot));
            return this;
        }

        public Builder addTrigger(BlockPos pos, int radius, TriggerBehavior behavior) {
            triggers.add(new TriggerEntry(pos, radius, behavior));
            return this;
        }

        public Builder addGoal(BlockPos pos, int radius) {
            goals.add(new TriggerEntry(pos, radius, TriggerBehavior.TELEPORT_PARTY));
            return this;
        }

        public Builder addDeathArea(BlockPos pos, DeathAreaShape shape, String dimensions, String scope) {
            deathAreas.add(new DeathAreaEntry(pos, shape, dimensions, scope));
            return this;
        }

        public Builder addPathfindingMarker(BlockPos pos, PathfindingSymbolType symbolType,
                                            PathfindingVisibility visibility, int hideRadius, String label) {
            pathfindingMarkers.add(new PathfindingMarkerEntry(pos, symbolType, visibility, Math.max(0, hideRadius), label != null ? label : ""));
            return this;
        }

        public Builder timerTicks(int ticks) { this.timerTicks = ticks; return this; }
        public Builder boss(ResourceLocation type, BlockPos spawnPos, @Nullable String keyDropItem) {
            this.bossEntityType = type;
            this.bossSpawnPos = spawnPos;
            this.bossKeyDropItem = keyDropItem;
            return this;
        }
        public Builder playerSpawn(BlockPos pos) { this.playerSpawnPos = pos; return this; }
        public Builder keyDropStageId(String id) { this.keyDropStageId = id; return this; }
        public Builder objective(String text) { this.objectiveText = text; return this; }

        public StageDefinition build() { return new StageDefinition(this); }
    }
}
