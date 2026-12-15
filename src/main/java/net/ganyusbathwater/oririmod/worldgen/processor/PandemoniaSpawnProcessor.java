package net.ganyusbathwater.oririmod.worldgen.processor;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniaEntity;
import net.ganyusbathwater.oririmod.worldgen.ModStructureProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects the 2x2 WAXED_OXIDIZED_COPPER_GRATE formation in trial_chamber_bossroom_2_0_0
 * and spawns Pandemonia centered on top of it.
 */
public class PandemoniaSpawnProcessor extends StructureProcessor {

    public static final PandemoniaSpawnProcessor INSTANCE = new PandemoniaSpawnProcessor();
    public static final MapCodec<PandemoniaSpawnProcessor> CODEC = MapCodec.unit(INSTANCE);

    private PandemoniaSpawnProcessor() {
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

        List<BlockPos> grates = new ArrayList<>();
        for (StructureTemplate.StructureBlockInfo info : processedBlockInfos) {
            if (info.state().is(Blocks.WAXED_OXIDIZED_COPPER_GRATE)) {
                grates.add(info.pos());
            }
        }

        if (!grates.isEmpty()) {
            BlockPos anchorRef = grates.get(0);
            BoundingBox chunkBox = settings.getBoundingBox();
            if (chunkBox != null && !chunkBox.isInside(anchorRef)) {
                return processedBlockInfos;
            }

            double sumX = 0.0D;
            double sumZ = 0.0D;
            int maxY = Integer.MIN_VALUE;
            for (BlockPos g : grates) {
                sumX += g.getX() + 0.5D;
                sumZ += g.getZ() + 0.5D;
                if (g.getY() > maxY) {
                    maxY = g.getY();
                }
            }

            double centerX = sumX / grates.size();
            double spawnY = maxY + 1.0D;
            double centerZ = sumZ / grates.size();

            if (!level.getEntitiesOfClass(PandemoniaEntity.class,
                    new AABB(centerX - 3.0D, spawnY - 2.0D, centerZ - 3.0D,
                             centerX + 3.0D, spawnY + 4.0D, centerZ + 3.0D)).isEmpty()) {
                return processedBlockInfos;
            }

            PandemoniaEntity boss = ModEntities.PANDEMONIA.get().create(level.getLevel());
            if (boss != null) {
                boss.moveTo(centerX, spawnY, centerZ, 0.0F, 0.0F);
                boss.setExactAnchor(centerX, spawnY, centerZ);
                boss.setPersistenceRequired();
                boss.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(centerX, spawnY, centerZ)),
                        MobSpawnType.STRUCTURE, null);
                level.addFreshEntity(boss);
            }
        }

        return processedBlockInfos;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureProcessors.PANDEMONIA_SPAWN.get();
    }
}
