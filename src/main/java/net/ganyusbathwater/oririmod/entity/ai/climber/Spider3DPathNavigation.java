package net.ganyusbathwater.oririmod.entity.ai.climber;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.Vec3;

/**
 * Full 3D surface {@link PathNavigation} built around {@link Spider3DNodeEvaluator}.
 *
 * <p>Uses 3D Euclidean waypoint checks (instead of vanilla's horizontal-only XZ check)
 * and allows repathing while clinging to walls, slopes, and ceilings.</p>
 */
public class Spider3DPathNavigation extends PathNavigation {

    public Spider3DPathNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new Spider3DNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        // Cap slightly above default so 3D cave routes resolve reliably without lag spikes
        int budget = Math.max(maxVisitedNodes, 280);
        return new PathFinder(this.nodeEvaluator, budget);
    }

    @Override
    protected Vec3 getTempMobPos() {
        return this.mob.getBoundingBox().getCenter();
    }

    @Override
    protected boolean canUpdatePath() {
        // Must allow repathing while on walls/ceilings (not only when mob.onGround() is true)
        return this.mob.isAlive();
    }

    @Override
    public void tick() {
        this.tick++;
        if (this.hasDelayedRecomputation) {
            this.recomputePath();
        }
        if (this.isDone()) {
            return;
        }

        if (this.canUpdatePath()) {
            this.followThePath();
        } else if (this.path != null && !this.path.isDone()) {
            Vec3 next = getWaypointCenter(this.path.getNextNodePos());
            this.mob.getMoveControl().setWantedPosition(next.x, next.y, next.z, this.speedModifier);
        }

        if (!this.isDone() && this.path != null && !this.path.isDone()) {
            Vec3 target = getWaypointCenter(this.path.getNextNodePos());
            this.mob.getMoveControl().setWantedPosition(target.x, target.y, target.z, this.speedModifier);
        }
    }

    @Override
    protected void followThePath() {
        if (this.path == null || this.path.isDone()) {
            return;
        }

        Vec3 mobCenter = this.getTempMobPos();
        this.maxDistanceToWaypoint = Math.max(0.85F, this.mob.getBbWidth() * 0.72F);

        // Advance smoothly across reached waypoints (and allow skipping slightly behind waypoints)
        int safety = 0;
        while (!this.path.isDone() && safety++ < 4) {
            Vec3i nextNode = this.path.getNextNodePos();
            Vec3 nextCenter = getWaypointCenter(nextNode);
            double distSq = mobCenter.distanceToSqr(nextCenter);

            if (distSq <= (double) (this.maxDistanceToWaypoint * this.maxDistanceToWaypoint)) {
                this.path.advance();
                continue;
            }

            // If we are already closer to the node *after* the current one (common on 45-degree slopes), advance
            int nextIdx = this.path.getNextNodeIndex() + 1;
            if (nextIdx < this.path.getNodeCount()) {
                Vec3 afterCenter = getWaypointCenter(this.path.getNodePos(nextIdx));
                if (mobCenter.distanceToSqr(afterCenter) < distSq * 0.75D
                        && mobCenter.distanceToSqr(afterCenter) < 3.2D) {
                    this.path.advance();
                    continue;
                }
            }
            break;
        }

        this.doStuckDetection(mobCenter);
    }

    private static Vec3 getWaypointCenter(Vec3i nodePos) {
        return new Vec3(nodePos.getX() + 0.5D, nodePos.getY() + 0.5D, nodePos.getZ() + 0.5D);
    }

    @Override
    public boolean isStableDestination(BlockPos pos) {
        // Any non-solid cell with a nearby solid face (floor, wall, or ceiling) is a valid destination
        if (!this.level.getBlockState(pos).getCollisionShape(this.level, pos).isEmpty()) {
            return false;
        }
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            BlockPos adj = pos.relative(dir);
            if (!this.level.getBlockState(adj).getCollisionShape(this.level, adj).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
