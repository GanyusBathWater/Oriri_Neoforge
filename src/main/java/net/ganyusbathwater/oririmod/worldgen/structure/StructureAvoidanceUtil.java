package net.ganyusbathwater.oririmod.worldgen.structure;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Map;

/**
 * Shared worldgen helper for whole-tree rejection near villages so trees never
 * obstruct streets/houses and are never sliced in half by structure bounding boxes.
 */
public final class StructureAvoidanceUtil {

    private StructureAvoidanceUtil() {
    }

    public static boolean isNearVillage(WorldGenLevel level, BlockPos origin, int marginXZ) {
        int ocx = origin.getX() >> 4;
        int ocz = origin.getZ() >> 4;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = ocx + dx;
                int cz = ocz + dz;
                if (!level.hasChunk(cx, cz)) continue;
                ChunkAccess chunk = level.getChunk(cx, cz);
                Map<Structure, LongSet> refs = chunk.getAllReferences();
                if (refs.isEmpty()) continue;

                for (Map.Entry<Structure, LongSet> entry : refs.entrySet()) {
                    if (!(entry.getKey() instanceof ElderwoodsVillageStructure)) continue;

                    LongIterator it = entry.getValue().iterator();
                    while (it.hasNext()) {
                        long packed = it.nextLong();
                        int sx = ChunkPos.getX(packed);
                        int sz = ChunkPos.getZ(packed);
                        if (!level.hasChunk(sx, sz)) continue;
                        StructureStart start = level.getChunk(sx, sz).getStartForStructure(entry.getKey());
                        if (start == null || !start.isValid()) continue;

                        BoundingBox total = start.getBoundingBox();
                        if (origin.getX() < total.minX() - marginXZ || origin.getX() > total.maxX() + marginXZ
                                || origin.getZ() < total.minZ() - marginXZ || origin.getZ() > total.maxZ() + marginXZ) {
                            continue;
                        }

                        for (StructurePiece piece : start.getPieces()) {
                            BoundingBox pb = piece.getBoundingBox();
                            if (origin.getX() >= pb.minX() - marginXZ && origin.getX() <= pb.maxX() + marginXZ
                                    && origin.getZ() >= pb.minZ() - marginXZ && origin.getZ() <= pb.maxZ() + marginXZ) {
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }
}
