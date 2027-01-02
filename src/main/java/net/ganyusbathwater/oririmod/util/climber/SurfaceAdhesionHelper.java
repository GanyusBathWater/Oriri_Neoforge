package net.ganyusbathwater.oririmod.util.climber;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Shared 3D sticky-surface adhesion and orientation math used by both the Arachne player race
 * and {@link net.ganyusbathwater.oririmod.entity.custom.RexAraneaEntity}.
 */
public final class SurfaceAdhesionHelper {

    public static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    private SurfaceAdhesionHelper() {}

    public record SurfaceContact(
            boolean hasSupport,
            Vec3 surfaceNormal,
            double distance,
            boolean hasFloor,
            boolean hasWall,
            boolean hasTallWall,
            boolean hasCeiling
    ) {
        public static final SurfaceContact NONE =
                new SurfaceContact(false, UP, Double.MAX_VALUE, false, false, false, false);

        public boolean hasWallOrCeiling() {
            return this.hasWall || this.hasCeiling;
        }
    }

    /**
     * Probes solid block shapes around {@code entityBox} within {@code probeRadius} blocks.
     *
     * <p>Classifies every sub-box geometrically into floor, wall, or ceiling/overhang and rejects
     * opposite-side normals on thin blocks (such as glass panes and iron bars) so entities cannot
     * be pulled through thin walls.</p>
     */
    public static SurfaceContact probeSurface(
            BlockGetter level,
            AABB entityBox,
            Vec3 previousNormal,
            double probeRadius,
            boolean ignoreFloorBias
    ) {
        Vec3 center = entityBox.getCenter();

        AABB searchBox = entityBox.inflate(probeRadius);
        int minX = Mth.floor(searchBox.minX);
        int minY = Mth.floor(searchBox.minY);
        int minZ = Mth.floor(searchBox.minZ);
        int maxX = Mth.floor(searchBox.maxX);
        int maxY = Mth.floor(searchBox.maxY);
        int maxZ = Mth.floor(searchBox.maxZ);

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos aboveCursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos neighborCursor = new BlockPos.MutableBlockPos();

        double nonFloorNx = 0.0D, nonFloorNy = 0.0D, nonFloorNz = 0.0D, nonFloorWeight = 0.0D;
        double floorWeight = 0.0D;

        double bestGap = Double.MAX_VALUE;
        boolean hasFloor = false;
        boolean hasWall = false;
        boolean hasTallWall = false;
        boolean hasCeiling = false;

        boolean hasPrevNonFloor = previousNormal != null && previousNormal.lengthSqr() > 1.0E-4D && previousNormal.y < 0.75D;
        Vec3 prev = (previousNormal != null && previousNormal.lengthSqr() > 1.0E-4D)
                ? previousNormal.normalize()
                : UP;

        for (int bx = minX; bx <= maxX; bx++) {
            for (int by = minY; by <= maxY; by++) {
                for (int bz = minZ; bz <= maxZ; bz++) {
                    cursor.set(bx, by, bz);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir() || state.is(Blocks.COBWEB)) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(level, cursor);
                    if (shape.isEmpty()) {
                        continue;
                    }

                    List<AABB> boxes = shape.toAabbs();
                    for (int i = 0; i < boxes.size(); i++) {
                        AABB local = boxes.get(i);
                        double bMinX = bx + local.minX;
                        double bMinY = by + local.minY;
                        double bMinZ = bz + local.minZ;
                        double bMaxX = bx + local.maxX;
                        double bMaxY = by + local.maxY;
                        double bMaxZ = bz + local.maxZ;

                        double gapX = axisGap(entityBox.minX, entityBox.maxX, bMinX, bMaxX);
                        double gapY = axisGap(entityBox.minY, entityBox.maxY, bMinY, bMaxY);
                        double gapZ = axisGap(entityBox.minZ, entityBox.maxZ, bMinZ, bMaxZ);
                        double gapSq = gapX * gapX + gapY * gapY + gapZ * gapZ;
                        if (gapSq > probeRadius * probeRadius) {
                            continue;
                        }
                        double gap = Math.sqrt(gapSq);

                        // --- Case 1: Strictly BELOW entity feet -> FLOOR only ---
                        if (bMaxY <= entityBox.minY + 0.08D) {
                            if (gapX <= 0.08D && gapZ <= 0.08D && gapY <= Math.min(0.35D, probeRadius)) {
                                hasFloor = true;
                                double w = 1.0D / ((gapY + 0.06D) * (gapY + 0.06D));
                                floorWeight += w;
                                if (gap < bestGap) {
                                    bestGap = gap;
                                }
                            }
                            continue;
                        }

                        // --- Case 2: Strictly ABOVE entity top -> CEILING or SLOPED OVERHANG ---
                        if (bMinY >= entityBox.maxY - 0.10D) {
                            hasCeiling = true;
                            double nx, ny, nz;
                            if (gapX <= 0.05D && gapZ <= 0.05D) {
                                nx = 0.0D;
                                ny = -1.0D;
                                nz = 0.0D;
                            } else {
                                double px = Mth.clamp(center.x, bMinX, bMaxX);
                                double py = Mth.clamp(center.y, bMinY, bMaxY);
                                double pz = Mth.clamp(center.z, bMinZ, bMaxZ);
                                double dx = center.x - px;
                                double dy = Math.min(-0.15D, center.y - py);
                                double dz = center.z - pz;

                                // Ignore internal faces hidden inside a continuous flat ceiling so crossing
                                // ceiling block seams never wobbles the normal (real sloped edges stay diagonal).
                                if (Math.abs(dx) > 1.0E-5D && isSolidBlock(level, neighborCursor, bx + (dx > 0 ? 1 : -1), by, bz)) {
                                    dx = 0.0D;
                                }
                                if (Math.abs(dz) > 1.0E-5D && isSolidBlock(level, neighborCursor, bx, by, bz + (dz > 0 ? 1 : -1))) {
                                    dz = 0.0D;
                                }

                                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                                if (len > 1.0E-5D) {
                                    nx = dx / len;
                                    ny = dy / len;
                                    nz = dz / len;
                                } else {
                                    nx = 0.0D; ny = -1.0D; nz = 0.0D;
                                }
                            }

                            double w = 1.0D / ((gap + 0.06D) * (gap + 0.06D));
                            double dotPrev = nx * prev.x + ny * prev.y + nz * prev.z;
                            w *= (1.0D + 0.30D * Math.max(0.0D, dotPrev));

                            nonFloorNx += nx * w;
                            nonFloorNy += ny * w;
                            nonFloorNz += nz * w;
                            nonFloorWeight += w;
                            if (gap < bestGap) {
                                bestGap = gap;
                            }
                            continue;
                        }

                        // --- Case 3: Overlaps entity's vertical span -> WALL ---
                        // Compute horizontal outward normal from the wall face toward the entity center.
                        double px = Mth.clamp(center.x, bMinX, bMaxX);
                        double pz = Mth.clamp(center.z, bMinZ, bMaxZ);
                        double dx = center.x - px;
                        double dz = center.z - pz;

                        // Suppress internal faces hidden inside a continuous flat wall!
                        // Without this, adjacent blocks along the same flat wall pull diagonally toward their
                        // seam corners, making the player/mob wobble once per block while walking along a flat wall.
                        if (Math.abs(dx) > 1.0E-5D && Math.abs(dz) > 1.0E-5D) {
                            boolean solidX = isSolidBlock(level, neighborCursor, bx + (dx > 0 ? 1 : -1), by, bz);
                            boolean solidZ = isSolidBlock(level, neighborCursor, bx, by, bz + (dz > 0 ? 1 : -1));
                            if (solidX && !solidZ) {
                                dx = 0.0D;
                            } else if (solidZ && !solidX) {
                                dz = 0.0D;
                            } else if (solidX && solidZ) {
                                // Concave inner corner: both faces meet cleanly; skip redundant hidden corner block
                                continue;
                            }
                        }

                        double hLenSq = dx * dx + dz * dz;
                        double nx, nz;
                        if (hLenSq > 1.0E-6D) {
                            double inv = 1.0D / Math.sqrt(hLenSq);
                            nx = dx * inv;
                            nz = dz * inv;
                        } else {
                            // Entity center is overlapping a thin sub-box (e.g. pane): keep previous side if valid
                            if (hasPrevNonFloor && (prev.x * prev.x + prev.z * prev.z) > 0.04D) {
                                double inv = 1.0D / Math.hypot(prev.x, prev.z);
                                nx = prev.x * inv;
                                nz = prev.z * inv;
                            } else {
                                double boxCx = (bMinX + bMaxX) * 0.5D;
                                double boxCz = (bMinZ + bMaxZ) * 0.5D;
                                double cdx = center.x - boxCx;
                                double cdz = center.z - boxCz;
                                if (Math.abs(cdx) >= Math.abs(cdz)) {
                                    nx = cdx >= 0.0D ? 1.0D : -1.0D;
                                    nz = 0.0D;
                                } else {
                                    nx = 0.0D;
                                    nz = cdz >= 0.0D ? 1.0D : -1.0D;
                                }
                            }
                        }

                        // Guard against thin walls / glass panes flipping the normal to the opposite side:
                        // If a thin sub-box produces an opposing normal relative to our active wall normal, skip it.
                        boolean isThinBox = (bMaxX - bMinX) < 0.45D || (bMaxZ - bMinZ) < 0.45D;
                        double dotPrev = nx * prev.x + nz * prev.z;
                        if (isThinBox && hasPrevNonFloor && dotPrev < -0.35D) {
                            continue;
                        }

                        hasWall = true;

                        if (bMaxY >= entityBox.minY + 1.35D) {
                            hasTallWall = true;
                        } else {
                            aboveCursor.set(bx, by + 1, bz);
                            BlockState aboveState = level.getBlockState(aboveCursor);
                            if (!aboveState.isAir() && !aboveState.is(Blocks.COBWEB)
                                    && !aboveState.getCollisionShape(level, aboveCursor).isEmpty()) {
                                hasTallWall = true;
                            }
                        }

                        double w = 1.0D / ((gap + 0.06D) * (gap + 0.06D));
                        w *= (1.0D + 0.30D * Math.max(0.0D, dotPrev));

                        nonFloorNx += nx * w;
                        nonFloorNz += nz * w;
                        nonFloorWeight += w;
                        if (gap < bestGap) {
                            bestGap = gap;
                        }
                    }
                }
            }
        }

        if (nonFloorWeight <= 1.0E-6D && floorWeight <= 1.0E-6D) {
            return SurfaceContact.NONE;
        }

        Vec3 finalNormal;
        if (nonFloorWeight > 1.0E-6D) {
            if (ignoreFloorBias || floorWeight <= 1.0E-6D) {
                Vec3 v = new Vec3(nonFloorNx, nonFloorNy, nonFloorNz);
                finalNormal = v.lengthSqr() > 1.0E-6D ? v.normalize() : prev;
            } else {
                Vec3 v = new Vec3(nonFloorNx, nonFloorNy + floorWeight * 0.35D, nonFloorNz);
                finalNormal = v.lengthSqr() > 1.0E-6D ? v.normalize() : UP;
            }
        } else {
            finalNormal = UP;
        }

        return new SurfaceContact(true, snapNearCardinal(finalNormal), bestGap, hasFloor, hasWall, hasTallWall, hasCeiling);
    }

    private static boolean isSolidBlock(BlockGetter level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        pos.set(x, y, z);
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.is(Blocks.COBWEB)) {
            return false;
        }
        return !state.getCollisionShape(level, pos).isEmpty();
    }

    private static Vec3 snapNearCardinal(Vec3 n) {
        if (Math.abs(n.x) > 0.9985D) return new Vec3(Math.signum(n.x), 0.0D, 0.0D);
        if (Math.abs(n.y) > 0.9985D) return new Vec3(0.0D, Math.signum(n.y), 0.0D);
        if (Math.abs(n.z) > 0.9985D) return new Vec3(0.0D, 0.0D, Math.signum(n.z));
        return n;
    }

    private static double axisGap(double minA, double maxA, double minB, double maxB) {
        if (maxA < minB) return minB - maxA;
        if (maxB < minA) return minA - maxB;
        return 0.0D;
    }

    /**
     * Projects vector {@code v} onto the plane whose normal is unit vector {@code normal}.
     */
    public static Vec3 projectOntoPlane(Vec3 v, Vec3 normal) {
        return v.subtract(normal.scale(v.dot(normal)));
    }

    /**
     * Computes a clean forward vector lying on the tangent plane of {@code surfaceNormal}
     * based on the entity's look direction, falling back smoothly when looking straight into a wall.
     */
    public static Vec3 computeSurfaceForward(Vec3 lookDir, Vec3 surfaceNormal, float fallbackYawDeg) {
        Vec3 n = surfaceNormal.lengthSqr() > 1.0E-6D ? surfaceNormal.normalize() : UP;
        Vec3 proj = projectOntoPlane(lookDir, n);
        if (proj.lengthSqr() > 0.04D) {
            return proj.normalize();
        }
        // Looking nearly perpendicular to the surface: climb upward on walls, or use yaw on horizontal surfaces
        Vec3 fallback = Math.abs(n.y) < 0.70D
                ? UP
                : Vec3.directionFromRotation(0.0F, fallbackYawDeg);
        Vec3 fallbackProj = projectOntoPlane(fallback, n);
        if (fallbackProj.lengthSqr() > 1.0E-5D) {
            return fallbackProj.normalize();
        }
        // Ultimate orthogonal fallback
        Vec3 ortho = Math.abs(n.x) < 0.9D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 0.0D, 1.0D);
        return n.cross(ortho).normalize();
    }

    /**
     * Smoothly interpolates between two unit vectors without collapsing near 180-degree flips.
     */
    public static Vec3 slerpNormal(Vec3 from, Vec3 to, double alpha) {
        Vec3 a = from.lengthSqr() > 1.0E-6D ? from.normalize() : UP;
        Vec3 b = to.lengthSqr() > 1.0E-6D ? to.normalize() : UP;
        double dot = Mth.clamp(a.dot(b), -1.0D, 1.0D);
        if (dot > 0.9995D) {
            return a.lerp(b, alpha).normalize();
        }
        if (dot < -0.999D) {
            Vec3 ortho = Math.abs(a.x) < 0.9D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 0.0D, 1.0D);
            Vec3 axis = a.cross(ortho).normalize();
            double angle = Math.PI * alpha;
            return rotateAroundAxis(a, axis, angle).normalize();
        }
        double theta = Math.acos(dot);
        double sinTheta = Math.sin(theta);
        double wA = Math.sin((1.0D - alpha) * theta) / sinTheta;
        double wB = Math.sin(alpha * theta) / sinTheta;
        return a.scale(wA).add(b.scale(wB)).normalize();
    }

    private static Vec3 rotateAroundAxis(Vec3 v, Vec3 axis, double rad) {
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return v.scale(cos)
                .add(axis.cross(v).scale(sin))
                .add(axis.scale(axis.dot(v) * (1.0D - cos)));
    }

    /**
     * Builds the exact world-space {@link Quaternionf} mapping an entity's default upright orientation
     * {@code (L0, UP, F0(vanillaBodyYawDeg))} to the surface-aligned orientation {@code (L1, targetUp, targetForward)}.
     *
     * <p>Unlike a simple shortest-arc UP-to-normal rotation, this guarantees that on ceilings
     * the model rolls 180 degrees around its forward axis (so the front stays in front and the spider
     * abdomen stays behind the player!), and on vertical walls the body faces along the actual climb/look direction.</p>
     */
    public static Quaternionf rotationToSurfaceBasis(Vec3 targetUp, Vec3 targetForward, float vanillaBodyYawDeg) {
        Vec3 u1 = targetUp.lengthSqr() > 1.0E-6D ? targetUp.normalize() : UP;
        Vec3 f1 = projectOntoPlane(targetForward, u1);
        if (f1.lengthSqr() < 1.0E-5D) {
            f1 = computeSurfaceForward(Vec3.directionFromRotation(0.0F, vanillaBodyYawDeg), u1, vanillaBodyYawDeg);
        } else {
            f1 = f1.normalize();
        }
        Vec3 l1 = u1.cross(f1).normalize();

        // Upright vanilla basis in world space for the current yBodyRot:
        // F0 = (-sin(yaw), 0, cos(yaw)), U0 = (0, 1, 0), L0 = U0 x F0 = (cos(yaw), 0, sin(yaw))
        float yawRad = vanillaBodyYawDeg * Mth.DEG_TO_RAD;
        float sinY = Mth.sin(yawRad);
        float cosY = Mth.cos(yawRad);

        Matrix3f m0 = new Matrix3f(
                cosY, 0.0F, sinY,     // col 0 = L0
                0.0F, 1.0F, 0.0F,     // col 1 = U0
                -sinY, 0.0F, cosY     // col 2 = F0
        );
        Matrix3f m1 = new Matrix3f(
                (float) l1.x, (float) l1.y, (float) l1.z,   // col 0 = L1
                (float) u1.x, (float) u1.y, (float) u1.z,   // col 1 = U1
                (float) f1.x, (float) f1.y, (float) f1.z    // col 2 = F1
        );

        // R = M1 * M0^T maps M0's columns exactly onto M1's columns
        Matrix3f rot = new Matrix3f(m1).mul(m0.transpose());
        return new Quaternionf().setFromNormalized(rot);
    }

    /**
     * Distance from the center of an AABB with half-extents {@code (halfW, halfH, halfW)}
     * to its boundary face along direction {@code -normal}. Placing the rotated model's feet
     * at {@code center - normal * surfaceSupportOffset} keeps the feet flush against walls and
     * ceilings without clipping inside the block.
     */
    public static float surfaceSupportOffset(Vec3 normal, float halfW, float halfH) {
        double nx = Math.abs(normal.x);
        double ny = Math.abs(normal.y);
        double nz = Math.abs(normal.z);
        double denom = Math.max(Math.max(nx / Math.max(0.05D, halfW), nz / Math.max(0.05D, halfW)),
                ny / Math.max(0.05D, halfH));
        if (denom <= 1.0E-5D) {
            return halfH;
        }
        return (float) (1.0D / denom);
    }
}
