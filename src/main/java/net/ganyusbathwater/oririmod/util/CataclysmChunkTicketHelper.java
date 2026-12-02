package net.ganyusbathwater.oririmod.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

import java.util.Comparator;

/**
 * Self-expiring {@code ENTITY_TICKING} chunk ticket helper for boss cataclysms, meteors, and craters.
 *
 * <p>On low client render / simulation distances (e.g. 5–8 chunks), projectiles or crater workers
 * spawned 100–190 blocks away would otherwise enter non-entity-ticking chunks, freeze in entity
 * storage without ticking, and suddenly fall minutes later when a player walks near — or fail to
 * carve outer crater rims consistently.</p>
 *
 * <p>Using {@link ServerLevel#getChunkSource()}'s {@code addRegionTicket} with radius {@code 2}
 * promotes the target chunk to ticket level {@code 31} ({@code ENTITY_TICKING}) for {@code 60} ticks
 * (3 seconds) and <b>automatically expires</b> in vanilla's {@code DistanceManager} with zero risk
 * of permanently force-loaded chunks even across server crashes or restarts.</p>
 */
public final class CataclysmChunkTicketHelper {

    /**
     * Auto-expires after 60 ticks (3.0 seconds) unless refreshed.
     * Radius 2 in {@code addRegionTicket} yields ticket level {@code 33 - 2 = 31} (ENTITY_TICKING).
     */
    public static final TicketType<ChunkPos> CATACLYSM_ENTITY_TICKET =
            TicketType.create("oriri_cataclysm", Comparator.comparingLong(ChunkPos::toLong), 60);

    private CataclysmChunkTicketHelper() {}

    /**
     * Ensures the chunk containing {@code pos} stays {@code ENTITY_TICKING} for the next 60 ticks.
     */
    public static void keepChunkEntityTicking(ServerLevel level, BlockPos pos) {
        ChunkPos cp = new ChunkPos(pos);
        level.getChunkSource().addRegionTicket(CATACLYSM_ENTITY_TICKET, cp, 2, cp);
    }

    /**
     * Ensures the chunk at {@code (blockX, blockZ)} stays {@code ENTITY_TICKING} for the next 60 ticks.
     */
    public static void keepChunkEntityTicking(ServerLevel level, int blockX, int blockZ) {
        ChunkPos cp = new ChunkPos(blockX >> 4, blockZ >> 4);
        level.getChunkSource().addRegionTicket(CATACLYSM_ENTITY_TICKET, cp, 2, cp);
    }

    /**
     * Tickets all chunks overlapping a circular ring {@code [minRadius .. maxRadius]} around {@code center}
     * so large crater workers carve 100% consistently even outside low simulation distances.
     */
    public static void keepCraterShellEntityTicking(ServerLevel level, BlockPos center, double minRadius, double maxRadius) {
        int rOuter = (int) Math.ceil(maxRadius) + 8;
        int minChunkX = (center.getX() - rOuter) >> 4;
        int maxChunkX = (center.getX() + rOuter) >> 4;
        int minChunkZ = (center.getZ() - rOuter) >> 4;
        int maxChunkZ = (center.getZ() + rOuter) >> 4;

        double innerCheck = Math.max(0.0, minRadius - 24.0);
        double innerSq = innerCheck * innerCheck;
        double outerCheck = maxRadius + 24.0;
        double outerSq = outerCheck * outerCheck;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                double dx = (cx * 16 + 8) - center.getX();
                double dz = (cz * 16 + 8) - center.getZ();
                double distSq = dx * dx + dz * dz;
                if (distSq >= innerSq && distSq <= outerSq) {
                    ChunkPos cp = new ChunkPos(cx, cz);
                    level.getChunkSource().addRegionTicket(CATACLYSM_ENTITY_TICKET, cp, 2, cp);
                }
            }
        }
    }
}
