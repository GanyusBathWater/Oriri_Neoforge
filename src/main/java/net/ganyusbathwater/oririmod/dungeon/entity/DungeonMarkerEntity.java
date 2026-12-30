package net.ganyusbathwater.oririmod.dungeon.entity;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * An invisible, non-collidable marker entity that is baked into dungeon NBT structures
 * to define stage goals, spawn points, boss triggers, switch locations, etc.
 *
 * <p>It carries a set of plain NBT string tags that the DungeonStageManager reads when
 * it scans the freshly-placed structure. All logic is data-driven:
 *
 * <pre>
 *  Tag           | Example value          | Meaning
 *  ------------- | ---------------------- | --------------------------------
 *  stage_id      | "stage_0"              | Which stage this marker belongs to
 *  stage_type    | "KILL_ALL_ENEMIES"     | Type of stage goal (see StageType)
 *  role          | "SPAWN_POINT"          | What this specific marker is for
 *  enemy_type    | "oririmod:noxus_knight"| Entity resource location (for spawn roles)
 *  count         | "5"                    | Numeric parameter (enemy count, etc.)
 *  switch_id     | "switch_a"            | Identifies a pressure-plate/button switch
 *  loot_table    | "oririmod:dungeon/..."  | Loot table path for FETCH_ITEM goals
 *  boss_id       | "blizza"               | Boss entity id for BOSS_FIGHT goals
 * </pre>
 *
 * <p>The marker is completely server-side and invisible on the client. It is removed
 * when the dungeon dimension is cleaned up after all players leave.
 */
public class DungeonMarkerEntity extends Entity {

    // -------------------------------------------------------------------------
    //  Synced data (keeps the stage_id readable on client for debug overlays)
    // -------------------------------------------------------------------------

    private static final EntityDataAccessor<String> DATA_STAGE_ID =
            SynchedEntityData.defineId(DungeonMarkerEntity.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<String> DATA_STAGE_TYPE =
            SynchedEntityData.defineId(DungeonMarkerEntity.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<String> DATA_ROLE =
            SynchedEntityData.defineId(DungeonMarkerEntity.class, EntityDataSerializers.STRING);

    // -------------------------------------------------------------------------
    //  NBT tag keys (constants so callers don't hard-code strings)
    // -------------------------------------------------------------------------

    public static final String TAG_STAGE_ID    = "stage_id";
    public static final String TAG_STAGE_TYPE  = "stage_type";
    public static final String TAG_ROLE        = "role";
    public static final String TAG_ENEMY_TYPE  = "enemy_type";
    public static final String TAG_COUNT       = "count";
    public static final String TAG_SWITCH_ID   = "switch_id";
    public static final String TAG_LOOT_TABLE  = "loot_table";
    public static final String TAG_TRIGGER_BEHAVIOR = "trigger_behavior";
    public static final String TAG_BOSS_ID     = "boss_id";
    public static final String TAG_SPAWN_CHANCE = "spawn_chance";
    public static final String TAG_OBJECTIVE   = "objective";

    // Extra arbitrary NBT payload (holds enemy_type, count, loot_table, etc.)
    private CompoundTag extraData = new CompoundTag();

    // Synchronous capture hook used by DungeonGeneratorTask during StructureTemplate.placeInWorld
    // so markers in newly-forced chunks (whose EntitySection is still Visibility.HIDDEN) are never missed.
    private static java.util.function.Consumer<DungeonMarkerEntity> spawnCaptureHook = null;

    public static void setSpawnCaptureHook(java.util.function.Consumer<DungeonMarkerEntity> hook) {
        spawnCaptureHook = hook;
    }

    // -------------------------------------------------------------------------
    //  Constructor
    // -------------------------------------------------------------------------

    public DungeonMarkerEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true; // Don't apply physics (gravity, collision)
    }

    // -------------------------------------------------------------------------
    //  EntityDataAccessor setup
    // -------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STAGE_ID,   "");
        builder.define(DATA_STAGE_TYPE, "");
        builder.define(DATA_ROLE,       "");
    }

    // -------------------------------------------------------------------------
    //  Accessors for the core identifying fields
    // -------------------------------------------------------------------------

    public String getStageId()   { return this.entityData.get(DATA_STAGE_ID);   }
    public String getStageType() { return this.entityData.get(DATA_STAGE_TYPE); }
    public String getRole()      { return this.entityData.get(DATA_ROLE);        }

    public void setStageId(String id)     { this.entityData.set(DATA_STAGE_ID,   id);   }
    public void setStageType(String type) { this.entityData.set(DATA_STAGE_TYPE, type); }
    public void setRole(String role)      { this.entityData.set(DATA_ROLE,       role); }

    /**
     * Returns the full extra-data compound tag.
     * Callers can fetch any sub-tag from it, e.g. {@code getExtraData().getString("enemy_type")}.
     */
    public CompoundTag getExtraData() { return extraData; }

    // -------------------------------------------------------------------------
    //  NBT persistence
    // -------------------------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString(TAG_STAGE_ID,   getStageId());
        tag.putString(TAG_STAGE_TYPE, getStageType());
        tag.putString(TAG_ROLE,       getRole());
        tag.put("ExtraData", extraData.copy());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setStageId  (tag.getString(TAG_STAGE_ID));
        setStageType(tag.getString(TAG_STAGE_TYPE));
        setRole     (tag.getString(TAG_ROLE));
        if (tag.contains("ExtraData")) {
            extraData = tag.getCompound("ExtraData");
        }
        // Also read the individual shorthand keys for structure-baked NBT convenience:
        // Structure builders can put all keys flat in the root compound.
        if (tag.contains(TAG_ENEMY_TYPE))  extraData.putString(TAG_ENEMY_TYPE,  tag.getString(TAG_ENEMY_TYPE));
        if (tag.contains(TAG_COUNT))       extraData.putInt   (TAG_COUNT,        tag.getInt   (TAG_COUNT));
        if (tag.contains(TAG_SWITCH_ID))   extraData.putString(TAG_SWITCH_ID,   tag.getString(TAG_SWITCH_ID));
        if (tag.contains(TAG_LOOT_TABLE))  extraData.putString(TAG_LOOT_TABLE,  tag.getString(TAG_LOOT_TABLE));
        if (tag.contains(TAG_BOSS_ID))     extraData.putString(TAG_BOSS_ID,     tag.getString(TAG_BOSS_ID));
        if (tag.contains(TAG_SPAWN_CHANCE)) extraData.putFloat(TAG_SPAWN_CHANCE, tag.getFloat(TAG_SPAWN_CHANCE));
        if (tag.contains(TAG_TRIGGER_BEHAVIOR)) extraData.putString(TAG_TRIGGER_BEHAVIOR, tag.getString(TAG_TRIGGER_BEHAVIOR));
        if (tag.contains(TAG_OBJECTIVE))   extraData.putString(TAG_OBJECTIVE,   tag.getString(TAG_OBJECTIVE));
    }

    // -------------------------------------------------------------------------
    //  Entity behavior overrides — the marker does nothing
    // -------------------------------------------------------------------------

    @Override
    public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (hand == net.minecraft.world.InteractionHand.MAIN_HAND && player.isCreative()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                net.ganyusbathwater.oririmod.network.packet.OpenMarkerScreenPayload payload = 
                    new net.ganyusbathwater.oririmod.network.packet.OpenMarkerScreenPayload(
                        this.getId(),
                        this.blockPosition(),
                        this.getStageId(),
                        this.getStageType(),
                        this.getRole(),
                        this.extraData.getString(TAG_ENEMY_TYPE),
                        this.extraData.getInt(TAG_COUNT),
                        this.extraData.getString(TAG_SWITCH_ID),
                        this.extraData.getString(TAG_LOOT_TABLE),
                        this.extraData.getString(TAG_BOSS_ID),
                        buildStageSummary(),
                        this.extraData.contains(TAG_SPAWN_CHANCE) ? this.extraData.getFloat(TAG_SPAWN_CHANCE) : 1.0f,
                        this.extraData.getString(TAG_TRIGGER_BEHAVIOR),
                        getGlobalObjectiveText()
                    );
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, payload);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.interact(player, hand);
    }

    private String getGlobalObjectiveText() {
        if (this.level().isClientSide || this.getStageId().isEmpty()) return this.extraData.getString(TAG_OBJECTIVE);
        
        // Scan all markers in this stage group to see if ANY of them have an objective text configured.
        java.util.List<DungeonMarkerEntity> markers = ((net.minecraft.server.level.ServerLevel)this.level()).getEntitiesOfClass(
            DungeonMarkerEntity.class, 
            this.getBoundingBox().inflate(128.0), 
            m -> m.getStageId().equals(this.getStageId())
        );
        for (DungeonMarkerEntity m : markers) {
            String obj = m.getExtraData().getString(TAG_OBJECTIVE);
            if (!obj.isBlank()) return obj;
        }
        return this.extraData.getString(TAG_OBJECTIVE);
    }

    private String buildStageSummary() {
        if (this.level().isClientSide || this.getStageId().isEmpty()) return "No summary available.";
        java.util.List<DungeonMarkerEntity> markers = ((net.minecraft.server.level.ServerLevel)this.level()).getEntitiesOfClass(
            DungeonMarkerEntity.class, 
            this.getBoundingBox().inflate(128.0), 
            m -> m.getStageId().equals(this.getStageId())
        );
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        for (DungeonMarkerEntity m : markers) {
            counts.put(m.getRole(), counts.getOrDefault(m.getRole(), 0) + 1);
        }
        if (counts.isEmpty()) return "No other markers found.";
        StringBuilder sb = new StringBuilder();
        sb.append("Stage '").append(this.getStageId()).append("' markers:\n");
        for (java.util.Map.Entry<String, Integer> entry : counts.entrySet()) {
            sb.append("- ").append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
        }
        return sb.toString().trim();
    }

    @Override
    public boolean isPickable() {
        // Can only be punched/interacted with outside of dungeon instances
        return !level().dimension().location().getPath().startsWith("dungeon_");
    }



    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (source.getEntity() instanceof net.minecraft.world.entity.player.Player player && player.isCreative()) {
            if (!this.level().isClientSide) {
                this.discard();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean isInvulnerable() { return true; }

    @Override
    public void moveTo(double x, double y, double z, float yRot, float xRot) {
        super.moveTo(x, y, z, yRot, xRot);
        if (spawnCaptureHook != null && !this.level().isClientSide) {
            spawnCaptureHook.accept(this);
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (spawnCaptureHook != null && !this.level().isClientSide) {
            spawnCaptureHook.accept(this);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().dimension().location().getPath().startsWith("dungeon_")) {
            if (level().isClientSide) {
                this.discard();
            }
        }
    }

    // -------------------------------------------------------------------------
    //  Factory helper — creates a fully configured marker at the given position.
    // -------------------------------------------------------------------------

    /**
     * Creates and places a DungeonMarkerEntity at the given block-center position.
     *
     * @param level     the server level
     * @param x, y, z  block position
     * @param stageId   e.g. "stage_0"
     * @param stageType e.g. "KILL_ALL_ENEMIES"
     * @param role      e.g. "SPAWN_POINT"
     * @param extras    any additional tag pairs to store (enemy_type, count, …)
     * @return the spawned entity, or {@code null} if spawning failed
     */
    public static DungeonMarkerEntity create(
            Level level,
            double x, double y, double z,
            String stageId, String stageType, String role,
            CompoundTag extras) {

        DungeonMarkerEntity marker = new DungeonMarkerEntity(ModEntities.DUNGEON_MARKER.get(), level);
        marker.setPos(x + 0.5, y, z + 0.5);
        marker.setStageId(stageId);
        marker.setStageType(stageType);
        marker.setRole(role);
        if (extras != null) {
            marker.extraData = extras.copy();
        }
        level.addFreshEntity(marker);
        return marker;
    }
}
