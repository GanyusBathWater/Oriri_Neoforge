package net.ganyusbathwater.oririmod.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.Iterator;
import java.util.List;
import java.util.ArrayList;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

public class AoEIndicatorClientState {

    public static class Indicator {
        public final java.util.UUID id; // null if not updatable
        public final BlockPos center;
        public final float radius; // For legacy/rendering purposes
        public final int durationTicks;
        public final int argbColor;
        public final long startTick;
        // Pre-calculated AABBs for the blocks to render
        public final java.util.List<net.minecraft.world.phys.AABB> cachedAabbs;

        public Indicator(java.util.UUID id, BlockPos center, float radius, int durationTicks, int argbColor, long startTick,
                java.util.List<net.minecraft.world.phys.AABB> cachedAabbs) {
            this.id = id;
            this.center = center;
            this.radius = radius;
            this.durationTicks = durationTicks;
            this.argbColor = argbColor;
            this.startTick = startTick;
            this.cachedAabbs = cachedAabbs;
        }

        public boolean isExpired(long currentTick) {
            return (currentTick - startTick) > durationTicks;
        }
    }

    private static final Queue<Indicator> ACTIVE_INDICATORS = new ConcurrentLinkedQueue<>();

    public static void addIndicator(BlockPos center, float radius, int durationTicks, int argbColor) {
        addCircleIndicator(null, center, radius, durationTicks, argbColor);
    }

    public static void addCircleIndicator(java.util.UUID id, BlockPos center, float radius, int durationTicks, int argbColor) {
        int rad = (int) Math.ceil(radius);
        int radSq = rad * rad;
        addCustomIndicator(id, center, rad, durationTicks, argbColor, (pos) -> {
            int dx = pos.getX() - center.getX();
            int dz = pos.getZ() - center.getZ();
            return (dx * dx + dz * dz) <= radSq;
        });
    }

    public static void addLineIndicator(java.util.UUID id, net.minecraft.world.phys.Vec3 start, net.minecraft.world.phys.Vec3 end, float width, int durationTicks, int argbColor) {
        BlockPos center = BlockPos.containing(start.add(end).scale(0.5));
        int length = (int) Math.ceil(start.distanceTo(end) / 2.0);
        float effectiveWidth = Math.max(width, 0.6f);
        int checkRadius = length + (int) Math.ceil(effectiveWidth);
        
        addCustomIndicator(id, center, checkRadius, durationTicks, argbColor, (pos) -> {
            net.minecraft.world.phys.Vec3 p = new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            net.minecraft.world.phys.Vec3 lineDir = end.subtract(start);
            double lengthSq = lineDir.lengthSqr();
            if (lengthSq == 0) return p.distanceToSqr(start) <= effectiveWidth * effectiveWidth;
            
            double t = Math.max(0, Math.min(1, p.subtract(start).dot(lineDir) / lengthSq));
            net.minecraft.world.phys.Vec3 projection = start.add(lineDir.scale(t));
            double dx = p.x - projection.x;
            double dz = p.z - projection.z;
            return (dx * dx + dz * dz) <= (effectiveWidth * effectiveWidth);
        });
    }

    public static void addDonutIndicator(java.util.UUID id, BlockPos center, float innerRadius, float outerRadius, int durationTicks, int argbColor) {
        int rad = (int) Math.ceil(outerRadius);
        float innerSq = innerRadius * innerRadius;
        float outerSq = outerRadius * outerRadius;
        addCustomIndicator(id, center, rad, durationTicks, argbColor, (pos) -> {
            int dx = pos.getX() - center.getX();
            int dz = pos.getZ() - center.getZ();
            float distSq = dx * dx + dz * dz;
            return distSq >= innerSq && distSq <= outerSq;
        });
    }

    public static void addArcIndicator(java.util.UUID id, BlockPos center, float radius, float startAngleRad, float sweepAngleRad, int durationTicks, int argbColor) {
        int rad = (int) Math.ceil(radius);
        float radSq = radius * radius;
        float sweep = sweepAngleRad;
        float start = startAngleRad;
        if (sweep < 0) {
            start += sweep;
            sweep = -sweep;
        }
        final float finalStart = start;
        final float finalSweep = sweep;
        
        addCustomIndicator(id, center, rad, durationTicks, argbColor, (pos) -> {
            int dx = pos.getX() - center.getX();
            int dz = pos.getZ() - center.getZ();
            if (dx == 0 && dz == 0) return true;
            if (dx * dx + dz * dz > radSq) return false;
            
            double angle = Math.atan2(dz, dx);
            double normalized = angle;
            while (normalized < finalStart) normalized += 2 * Math.PI;
            while (normalized >= finalStart + 2 * Math.PI) normalized -= 2 * Math.PI;
            
            return (normalized - finalStart) <= finalSweep;
        });
    }

    public static void addDonutArcIndicator(java.util.UUID id, BlockPos center, float innerRadius, float outerRadius, float startAngleRad, float sweepAngleRad, int durationTicks, int argbColor) {
        int rad = (int) Math.ceil(outerRadius);
        float innerSq = innerRadius * innerRadius;
        float outerSq = outerRadius * outerRadius;
        float sweep = sweepAngleRad;
        float start = startAngleRad;
        if (sweep < 0) {
            start += sweep;
            sweep = -sweep;
        }
        final float finalStart = start;
        final float finalSweep = sweep;
        
        addCustomIndicator(id, center, rad, durationTicks, argbColor, (pos) -> {
            int dx = pos.getX() - center.getX();
            int dz = pos.getZ() - center.getZ();
            float distSq = dx * dx + dz * dz;
            if (distSq < innerSq || distSq > outerSq) return false;
            
            double angle = Math.atan2(dz, dx);
            double normalized = angle;
            while (normalized < finalStart) normalized += 2 * Math.PI;
            while (normalized >= finalStart + 2 * Math.PI) normalized -= 2 * Math.PI;
            
            return (normalized - finalStart) <= finalSweep;
        });
    }

    public static void addCustomIndicator(java.util.UUID id, BlockPos center, int checkRadius, int durationTicks, int argbColor, java.util.function.Predicate<BlockPos> shapePredicate) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        
        long currentTick = mc.level.getGameTime();

        long startTickToUse = currentTick;
        int effectiveDuration = Math.max(1, durationTicks);
        if (id != null) {
            for (Indicator existing : ACTIVE_INDICATORS) {
                if (id.equals(existing.id)) {
                    if (existing.argbColor == argbColor) {
                        startTickToUse = existing.startTick; // Preserve original start time for smooth pulsing
                        // Treat durationTicks on updates as remaining ticks from now
                        effectiveDuration = Math.max(1, (int) (currentTick - startTickToUse) + durationTicks);
                    }
                    break;
                }
            }
        }

        // Pre-calculate the AABBs for the terrain (uses 2x2 merged tiles + heightmap for ultra-large radii > 36!)
        java.util.List<net.minecraft.world.phys.AABB> aabbs = new java.util.ArrayList<>();
        int step = checkRadius > 36 ? 2 : 1;
        boolean useHeightmap = checkRadius > 12;

        for (int x = -checkRadius; x <= checkRadius; x += step) {
            for (int z = -checkRadius; z <= checkRadius; z += step) {
                BlockPos colPos = center.offset(x, 0, z);

                if (!shapePredicate.test(colPos)) continue;
                if (!mc.level.hasChunk(colPos.getX() >> 4, colPos.getZ() >> 4)) continue;

                BlockPos surfacePos = null;
                net.minecraft.world.phys.shapes.VoxelShape surfaceShape = null;

                if (useHeightmap) {
                    int hmY = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                            colPos.getX(), colPos.getZ()) - 1;
                    if (Math.abs(hmY - center.getY()) <= Math.max(18, checkRadius)) {
                        BlockPos checkPos = new BlockPos(colPos.getX(), hmY, colPos.getZ());
                        BlockState state = mc.level.getBlockState(checkPos);
                        if (!state.getCollisionShape(mc.level, checkPos).isEmpty() || !state.getFluidState().isEmpty()) {
                            surfacePos = checkPos;
                            surfaceShape = state.getShape(mc.level, checkPos);
                            if (surfaceShape.isEmpty()) {
                                surfaceShape = Shapes.block();
                            }
                        }
                    }
                } else {
                    // Find highest solid block surface within +/- 4 blocks Y
                    for (int y = 4; y >= -4; y--) {
                        BlockPos checkPos = colPos.offset(0, y, 0);
                        net.minecraft.world.level.block.state.BlockState state = mc.level.getBlockState(checkPos);

                        boolean isSolid = !state.getCollisionShape(mc.level, checkPos).isEmpty();
                        boolean isFluid = !state.getFluidState().isEmpty();

                        if (isSolid || isFluid) {
                            surfacePos = checkPos;
                            surfaceShape = state.getShape(mc.level, checkPos);

                            if (surfaceShape.isEmpty()) {
                                surfaceShape = Shapes.block();
                            }
                            break;
                        }
                    }
                }

                if (surfacePos != null && surfaceShape != null) {
                    if (step == 2) {
                        double topY = surfacePos.getY() + surfaceShape.bounds().maxY;
                        aabbs.add(new AABB(
                                surfacePos.getX(), surfacePos.getY(), surfacePos.getZ(),
                                surfacePos.getX() + 2.0, topY, surfacePos.getZ() + 2.0));
                    } else {
                        aabbs.add(surfaceShape.bounds().move(surfacePos));
                    }
                }
            }
        }

        Indicator newIndicator = new Indicator(id, center, checkRadius, effectiveDuration, argbColor, startTickToUse, aabbs);

        if (id != null) {
            ACTIVE_INDICATORS.add(newIndicator);
            Iterator<Indicator> it = ACTIVE_INDICATORS.iterator();
            while (it.hasNext()) {
                Indicator existing = it.next();
                if (id.equals(existing.id) && existing != newIndicator) {
                    it.remove();
                }
            }
        } else {
            ACTIVE_INDICATORS.add(newIndicator);
        }
    }

    public static void removeIndicator(java.util.UUID id) {
        if (id == null) return;
        ACTIVE_INDICATORS.removeIf(indicator -> id.equals(indicator.id));
    }

    public static void cleanExpired(long currentTick) {
        ACTIVE_INDICATORS.removeIf(indicator -> indicator.isExpired(currentTick));
    }

    public static Iterable<Indicator> getActiveIndicators() {
        return ACTIVE_INDICATORS;
    }
}
