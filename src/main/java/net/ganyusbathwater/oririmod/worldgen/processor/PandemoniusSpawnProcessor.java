package net.ganyusbathwater.oririmod.worldgen.processor;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniusEntity;
import net.ganyusbathwater.oririmod.worldgen.ModStructureProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

/**
 * Detects the single WAXED_OXIDIZED_COPPER_GRATE pedestal inside trial_chambers_bossroom_1
 * and spawns Pandemonius on top of it, automatically oriented toward the arena entrance.
 */
public class PandemoniusSpawnProcessor extends StructureProcessor {

    public static final PandemoniusSpawnProcessor INSTANCE = new PandemoniusSpawnProcessor();
    public static final MapCodec<PandemoniusSpawnProcessor> CODEC = MapCodec.unit(INSTANCE);

    private PandemoniusSpawnProcessor() {
    }

    @Override
    public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(
            ServerLevelAccessor level,
            BlockPos offset,
            BlockPos pos,
            List<StructureTemplate.StructureBlockInfo> originalBlockInfos,
            List<StructureTemplate.StructureBlockInfo> processedBlockInfos,
            StructurePlaceSettings settings) {

        if (processedBlockInfos.isEmpty()) {
            return processedBlockInfos;
        }

        BlockPos gratePos = null;
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

        for (StructureTemplate.StructureBlockInfo info : processedBlockInfos) {
            BlockPos bp = info.pos();
            if (bp.getX() < minX) minX = bp.getX();
            if (bp.getX() > maxX) maxX = bp.getX();
            if (bp.getZ() < minZ) minZ = bp.getZ();
            if (bp.getZ() > maxZ) maxZ = bp.getZ();

            if (gratePos == null && info.state().is(Blocks.WAXED_OXIDIZED_COPPER_GRATE)) {
                gratePos = bp;
            }
        }

        if (gratePos != null) {
            // finalizeProcessing runs once per overlapping chunk; only spawn in the chunk that owns gratePos
            net.minecraft.world.level.levelgen.structure.BoundingBox chunkBox = settings.getBoundingBox();
            if (chunkBox != null && !chunkBox.isInside(gratePos)) {
                return processedBlockInfos;
            }

            BlockPos spawnPos = gratePos.above();
            if (!level.getEntitiesOfClass(PandemoniusEntity.class,
                    new net.minecraft.world.phys.AABB(spawnPos).inflate(2.0D)).isEmpty()) {
                return processedBlockInfos;
            }

            double centerX = (minX + maxX) * 0.5D;
            double centerZ = (minZ + maxZ) * 0.5D;
            double dx = centerX - gratePos.getX();
            double dz = centerZ - gratePos.getZ();

            Direction facing = Direction.getNearest(dx, 0.0D, dz);
            if (!facing.getAxis().isHorizontal()) {
                facing = Direction.NORTH;
            }

            PandemoniusEntity boss = ModEntities.PANDEMONIUS.get().create(level.getLevel());
            if (boss != null) {
                boss.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                        facing.toYRot(), 0.0F);
                boss.setAnchorPos(spawnPos);
                boss.setArenaFacing(facing);
                boss.setPersistenceRequired();
                boss.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos),
                        MobSpawnType.STRUCTURE, null);
                level.addFreshEntity(boss);
            }
        }

        return processedBlockInfos;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureProcessors.PANDEMONIUS_SPAWN.get();
    }
}
