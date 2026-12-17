package net.ganyusbathwater.oririmod.worldgen.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsBiomeSource;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsChunkGenerator;
import net.ganyusbathwater.oririmod.worldgen.processor.VillageBlockSwapProcessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.phys.AABB;

import java.util.Optional;
import java.util.Set;

/**
 * Generates vanilla-style Jigsaw villages in Elderwoods biomes and swaps blocks
 * per biome variant in {@link #afterPlace}.
 */
public class ElderwoodsVillageStructure extends Structure {

    private static final Set<String> REMOVED_RUINS_ENTITIES = Set.of(
            "minecraft:iron_golem",
            "minecraft:cow",
            "minecraft:sheep",
            "minecraft:pig",
            "minecraft:horse",
            "minecraft:donkey",
            "minecraft:mule",
            "minecraft:llama",
            "minecraft:cat",
            "minecraft:chicken",
            "minecraft:rabbit",
            "minecraft:wolf"
    );

    public static final MapCodec<ElderwoodsVillageStructure> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    settingsCodec(instance),
                    StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
                    Codec.intRange(1, 10).fieldOf("size").forGetter(s -> s.size),
                    Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
                    Codec.STRING.fieldOf("variant").forGetter(s -> s.variant)
            ).apply(instance, ElderwoodsVillageStructure::new)
    );

    private final Holder<StructureTemplatePool> startPool;
    private final int size;
    private final int maxDistanceFromCenter;
    private final String variant;

    public ElderwoodsVillageStructure(
            StructureSettings settings,
            Holder<StructureTemplatePool> startPool,
            int size,
            int maxDistanceFromCenter,
            String variant) {
        super(settings);
        this.startPool = startPool;
        this.size = size;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.variant = variant;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();

        int centerY = context.chunkGenerator().getFirstOccupiedHeight(
                x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (centerY <= ElderwoodsChunkGenerator.BASE_HEIGHT + 1 || centerY > 135) {
            return Optional.empty();
        }

        if (context.chunkGenerator().getBiomeSource() instanceof ElderwoodsBiomeSource ebs
                && ebs.isInRiverChannel(x, z)) {
            return Optional.empty();
        }

        // Gentle terrain check around the town center
        int minH = centerY;
        int maxH = centerY;
        int[][] offsets = { { 20, 0 }, { -20, 0 }, { 0, 20 }, { 0, -20 } };
        for (int[] off : offsets) {
            int h = context.chunkGenerator().getFirstOccupiedHeight(
                    x + off[0], z + off[1], Heightmap.Types.WORLD_SURFACE_WG,
                    context.heightAccessor(), context.randomState());
            if (h <= ElderwoodsChunkGenerator.BASE_HEIGHT) {
                return Optional.empty();
            }
            if (h < minH) minH = h;
            if (h > maxH) maxH = h;
        }
        if (maxH - minH > 12) {
            return Optional.empty();
        }

        BlockPos startPos = new BlockPos(x, 0, z);
        Optional<GenerationStub> result = JigsawPlacement.addPieces(
                context,
                this.startPool,
                Optional.empty(),
                this.size,
                startPos,
                true,
                Optional.of(Heightmap.Types.WORLD_SURFACE_WG),
                this.maxDistanceFromCenter,
                PoolAliasLookup.EMPTY,
                DimensionPadding.ZERO,
                LiquidSettings.APPLY_WATERLOGGING
        );
        if (result.isEmpty()) {
            return Optional.empty();
        }
        GenerationStub stub = result.get();
        PiecesContainer container = stub.getPiecesBuilder().build();
        StructurePiecesBuilder adjusted = new StructurePiecesBuilder();
        for (StructurePiece piece : container.pieces()) {
            BlockPos center = piece.getBoundingBox().getCenter();
            int groundY = context.chunkGenerator().getBaseHeight(
                    center.getX(), center.getZ(), Heightmap.Types.OCEAN_FLOOR_WG,
                    context.heightAccessor(), context.randomState());
            if (groundY <= ElderwoodsChunkGenerator.BASE_HEIGHT) {
                continue;
            }
            // ElderwoodsChunkGenerator.getBaseHeight returns surfaceY instead of surfaceY + 1,
            // so RIGID pieces (houses/wells) sit 1 block too deep unless shifted up by +1.
            if (piece instanceof PoolElementStructurePiece pe
                    && pe.getElement().getProjection() == StructureTemplatePool.Projection.RIGID) {
                pe.move(0, 1, 0);
            }
            adjusted.addPiece(piece);
        }
        return Optional.of(new GenerationStub(stub.position(), Either.right(adjusted)));
    }

    @Override
    public void afterPlace(
            WorldGenLevel level,
            StructureManager structureManager,
            ChunkGenerator chunkGenerator,
            RandomSource random,
            BoundingBox chunkBox,
            ChunkPos chunkPos,
            PiecesContainer pieces) {
        boolean convertToZombies = "scarlet_ruins".equals(this.variant);

        for (StructurePiece piece : pieces.pieces()) {
            BoundingBox pBox = piece.getBoundingBox();

            if (!pBox.intersects(chunkBox)) continue;
            boolean isTerrainMatching = piece instanceof PoolElementStructurePiece pe
                    && pe.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING;
            int yPad = isTerrainMatching ? 16 : 0;
            BoundingBox intersect = new BoundingBox(
                    Math.max(pBox.minX(), chunkBox.minX()),
                    Math.max(pBox.minY() - yPad, chunkBox.minY()),
                    Math.max(pBox.minZ(), chunkBox.minZ()),
                    Math.min(pBox.maxX(), chunkBox.maxX()),
                    Math.min(pBox.maxY() + yPad, chunkBox.maxY()),
                    Math.min(pBox.maxZ(), chunkBox.maxZ())
            );

            VillageBlockSwapProcessor.applyToBox(level, intersect, this.variant, random);

            if (convertToZombies && level instanceof ServerLevel serverLevel) {
                for (Villager villager : serverLevel.getEntitiesOfClass(Villager.class, AABB.of(intersect))) {
                    ZombieVillager zv = villager.convertTo(EntityType.ZOMBIE_VILLAGER, false);
                    if (zv != null) {
                        zv.setPersistenceRequired();
                    }
                }
                for (IronGolem golem : serverLevel.getEntitiesOfClass(IronGolem.class, AABB.of(intersect))) {
                    golem.discard();
                }
                for (Animal animal : serverLevel.getEntitiesOfClass(Animal.class, AABB.of(intersect))) {
                    animal.discard();
                }
            }
        }

        if (convertToZombies) {
            ChunkAccess chunk = level.getChunk(chunkPos.x, chunkPos.z);
            if (chunk instanceof ProtoChunk protoChunk) {
                protoChunk.getEntities().removeIf(tag -> REMOVED_RUINS_ENTITIES.contains(tag.getString("id")));
                for (CompoundTag tag : protoChunk.getEntities()) {
                    if ("minecraft:villager".equals(tag.getString("id"))) {
                        tag.putString("id", "minecraft:zombie_villager");
                        tag.putBoolean("PersistenceRequired", true);
                        tag.remove("Brain");
                        tag.remove("Offers");
                        tag.remove("Gossips");
                    }
                }
            }
        }
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.ELDERWOODS_VILLAGE.get();
    }
}
