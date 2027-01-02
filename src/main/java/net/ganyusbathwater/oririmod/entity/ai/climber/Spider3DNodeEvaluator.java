package net.ganyusbathwater.oririmod.entity.ai.climber;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.Target;

/**
 * True 3D surface {@link NodeEvaluator} for wall-, slope-, and ceiling-climbing spiders
 * (built specifically for {@link net.ganyusbathwater.oririmod.entity.custom.RexAraneaEntity}).
 *
 * <p>Any passable 3D cell adjacent to a solid surface (floor, wall, ceiling, or diagonal slope/corner wrap)
 * is treated as walkable, with 26-connected neighbor expansion that navigates 45-degree cave slopes,
 * overhangs, and convex corners without squeezing through solid pinches.</p>
 */
public class Spider3DNodeEvaluator extends NodeEvaluator {

    private static final Direction[] CARDINALS = Direction.values();

    /** Edge-diagonal offsets (12 directions) used to detect convex corners and 45-degree slopes. */
    private static final int[][] EDGE_DIAGONALS = {
            { 1,  1,  0}, {-1,  1,  0}, { 0,  1,  1}, { 0,  1, -1},
            { 1, -1,  0}, {-1, -1,  0}, { 0, -1,  1}, { 0, -1, -1},
            { 1,  0,  1}, { 1,  0, -1}, {-1,  0,  1}, {-1,  0, -1}
    };

    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

    @Override
    public void prepare(PathNavigationRegion level, Mob mob) {
        super.prepare(level, mob);
    }

    @Override
    public Node getStart() {
        BlockPos center = BlockPos.containing(this.mob.getBoundingBox().getCenter());
        if (isPassable(this.currentContext, center.getX(), center.getY(), center.getZ())) {
            return this.getNode(center);
        }
        // Fallback: find the closest passable neighbor if slightly overlapping a block face
        for (Direction dir : CARDINALS) {
            int nx = center.getX() + dir.getStepX();
            int ny = center.getY() + dir.getStepY();
            int nz = center.getZ() + dir.getStepZ();
            if (isPassable(this.currentContext, nx, ny, nz)) {
                return this.getNode(nx, ny, nz);
            }
        }
        return this.getNode(Mth.floor(this.mob.getX()), Mth.floor(this.mob.getY()), Mth.floor(this.mob.getZ()));
    }

    @Override
    public Target getTarget(double x, double y, double z) {
        return this.getTargetNodeAt(x, y, z);
    }

    @Override
    public int getNeighbors(Node[] outputArray, Node node) {
        int count = 0;
        int x = node.x;
        int y = node.y;
        int z = node.z;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    if (count >= outputArray.length) return count;

                    int nx = x + dx;
                    int ny = y + dy;
                    int nz = z + dz;

                    int axes = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (axes == 2) {
                        // Diagonal move (e.g. climbing a 45-degree ceiling slope or corner):
                        // Allow if at least ONE axial intermediate is passable (prevents squeezing through solid pinches
                        // while still allowing clean 45-degree traversal along sloped ceilings and walls).
                        boolean openA = (dx != 0)
                                ? isPassable(this.currentContext, x + dx, y, z)
                                : isPassable(this.currentContext, x, y + dy, z);
                        boolean openB = (dz != 0)
                                ? isPassable(this.currentContext, x, y, z + dz)
                                : isPassable(this.currentContext, x, y + dy, z);
                        if (!openA && !openB) {
                            continue;
                        }
                    } else if (axes == 3) {
                        // 3D corner move: require at least 2 of the 3 cardinal intermediates to be passable
                        int openCount = 0;
                        if (isPassable(this.currentContext, x + dx, y, z)) openCount++;
                        if (isPassable(this.currentContext, x, y + dy, z)) openCount++;
                        if (isPassable(this.currentContext, x, y, z + dz)) openCount++;
                        if (openCount < 2) {
                            continue;
                        }
                    }

                    Node candidate = evaluateSurfaceNode(nx, ny, nz);
                    if (candidate != null && !candidate.closed) {
                        outputArray[count++] = candidate;
                    }
                }
            }
        }

        return count;
    }

    private Node evaluateSurfaceNode(int x, int y, int z) {
        PathType type = getPathTypeOfMob(this.currentContext, x, y, z, this.mob);
        if (type == PathType.BLOCKED || type == PathType.LAVA || type == PathType.DAMAGE_FIRE || type == PathType.DAMAGE_OTHER) {
            return null;
        }

        float supportMalus = computeSurfaceSupportMalus(this.currentContext, x, y, z);
        if (supportMalus < 0.0F) {
            // Pure mid-air cell with no nearby climbable surface
            return null;
        }

        Node node = this.getNode(x, y, z);
        node.type = type;
        float baseMalus = this.mob.getPathfindingMalus(type);
        if (baseMalus < 0.0F) {
            return null;
        }
        node.costMalus = Math.max(node.costMalus, baseMalus + supportMalus);
        return node;
    }

    /**
     * Returns the pathfinding malus based on what kind of solid surface supports {@code (x, y, z)},
     * or {@code -1.0F} if the cell is completely unsupported mid-air.
     */
    private float computeSurfaceSupportMalus(PathfindingContext ctx, int x, int y, int z) {
        // 1. Floor support (cheapest, preferred when direct)
        if (isSolidSupport(ctx, x, y - 1, z)) {
            return 0.0F;
        }
        // 2. Vertical wall support
        if (isSolidSupport(ctx, x + 1, y, z)
                || isSolidSupport(ctx, x - 1, y, z)
                || isSolidSupport(ctx, x, y, z + 1)
                || isSolidSupport(ctx, x, y, z - 1)) {
            return 0.15F;
        }
        // 3. Ceiling support
        if (isSolidSupport(ctx, x, y + 1, z)) {
            return 0.25F;
        }
        // 4. Convex-edge / 45-degree overhang wrap support (diagonal neighbor is solid)
        for (int[] off : EDGE_DIAGONALS) {
            if (isSolidSupport(ctx, x + off[0], y + off[1], z + off[2])) {
                return 0.55F;
            }
        }
        return -1.0F;
    }

    private boolean isPassable(PathfindingContext ctx, int x, int y, int z) {
        this.scratchPos.set(x, y, z);
        BlockState state = ctx.getBlockState(this.scratchPos);
        if (state.isAir() || state.is(Blocks.COBWEB)) {
            return true;
        }
        if (isHazardous(state)) {
            return false;
        }
        return state.getCollisionShape(ctx.level(), this.scratchPos).isEmpty();
    }

    private boolean isSolidSupport(PathfindingContext ctx, int x, int y, int z) {
        this.scratchPos.set(x, y, z);
        BlockState state = ctx.getBlockState(this.scratchPos);
        if (state.isAir() || state.is(Blocks.COBWEB) || isHazardous(state)) {
            return false;
        }
        return !state.getCollisionShape(ctx.level(), this.scratchPos).isEmpty();
    }

    private boolean isHazardous(BlockState state) {
        FluidState fluid = state.getFluidState();
        if (fluid.is(FluidTags.LAVA)) {
            return true;
        }
        return isBurningBlock(state)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.WITHER_ROSE)
                || state.is(Blocks.MAGMA_BLOCK);
    }

    @Override
    public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
        return getPathType(context, x, y, z);
    }

    @Override
    public PathType getPathType(PathfindingContext context, int x, int y, int z) {
        this.scratchPos.set(x, y, z);
        BlockState state = context.getBlockState(this.scratchPos);
        if (isHazardous(state)) {
            return PathType.LAVA;
        }
        if (state.getFluidState().is(FluidTags.WATER)) {
            return PathType.WATER;
        }
        if (state.isAir() || state.is(Blocks.COBWEB) || state.getCollisionShape(context.level(), this.scratchPos).isEmpty()) {
            return PathType.OPEN;
        }
        return PathType.BLOCKED;
    }
}
