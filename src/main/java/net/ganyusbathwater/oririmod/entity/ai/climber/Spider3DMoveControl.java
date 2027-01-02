package net.ganyusbathwater.oririmod.entity.ai.climber;

import net.ganyusbathwater.oririmod.util.climber.SurfaceAdhesionHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/**
 * 3D surface steering {@link MoveControl} paired with {@link Spider3DPathNavigation}.
 *
 * <p>Computes the desired 3D velocity toward the current path waypoint, projects it onto the
 * mob's sticky surface tangent plane (with a gentle corner-wrap blend toward the waypoint),
 * and smoothly aligns yaw so the mob climbs walls, 45-degree slopes, overhangs, and ceilings seamlessly.</p>
 */
public class Spider3DMoveControl extends MoveControl {

    private Vec3 desiredMoveDir = Vec3.ZERO;
    private double desiredSpeed = 0.0D;
    private boolean activelySteering = false;

    public Spider3DMoveControl(Mob mob) {
        super(mob);
    }

    public boolean isActivelySteering() {
        return this.activelySteering;
    }

    public Vec3 getDesiredMoveDir() {
        return this.desiredMoveDir;
    }

    public double getDesiredSpeed() {
        return this.desiredSpeed;
    }

    @Override
    public void tick() {
        if (this.operation != Operation.MOVE_TO) {
            this.activelySteering = false;
            this.desiredMoveDir = Vec3.ZERO;
            this.desiredSpeed = 0.0D;
            this.mob.setZza(0.0F);
            this.mob.setYya(0.0F);
            return;
        }

        this.operation = Operation.WAIT;

        Vec3 center = this.mob.getBoundingBox().getCenter();
        Vec3 delta = new Vec3(this.wantedX - center.x, this.wantedY - center.y, this.wantedZ - center.z);
        double distSq = delta.lengthSqr();
        if (distSq < 0.04D) {
            this.activelySteering = false;
            this.desiredMoveDir = Vec3.ZERO;
            this.desiredSpeed = 0.0D;
            this.mob.setZza(0.0F);
            return;
        }

        double dist = Math.sqrt(distSq);
        this.desiredMoveDir = delta.scale(1.0D / dist);
        this.desiredSpeed = Math.min(0.38D, this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.92D);
        this.activelySteering = true;

        // Smoothly rotate yaw toward horizontal movement when moving noticeably horizontally
        double horizLenSq = delta.x * delta.x + delta.z * delta.z;
        if (horizLenSq > 0.02D) {
            float targetYaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, 35.0F));
            this.mob.yBodyRot = this.mob.getYRot();
        }
    }

    /**
     * Computes a 3D velocity vector aligned to {@code surfaceNormal} that drives the mob
     * along walls, slopes, and ceilings while hugging corners without detaching.
     */
    public Vec3 computeSurfaceVelocity(Vec3 surfaceNormal, SurfaceAdhesionHelper.SurfaceContact contact) {
        if (!this.activelySteering || this.desiredMoveDir.lengthSqr() < 1.0E-5D) {
            return Vec3.ZERO;
        }

        // Blend tangent-projected steering with direct 3D direction so convex corners and
        // 45-degree slopes pull the mob smoothly onto the next face.
        Vec3 tangent = SurfaceAdhesionHelper.projectOntoPlane(this.desiredMoveDir, surfaceNormal);
        Vec3 steerDir;
        if (tangent.lengthSqr() > 0.04D) {
            steerDir = tangent.normalize().scale(0.80D).add(this.desiredMoveDir.scale(0.20D)).normalize();
        } else {
            steerDir = this.desiredMoveDir;
        }

        // If moving away from the surface over a convex corner, add a slight inward bias
        double normalDot = steerDir.dot(surfaceNormal);
        if (normalDot > 0.25D && contact.hasSupport()) {
            steerDir = steerDir.subtract(surfaceNormal.scale(normalDot * 0.55D));
            if (steerDir.lengthSqr() > 1.0E-5D) {
                steerDir = steerDir.normalize();
            }
        }

        return steerDir.scale(this.desiredSpeed);
    }
}
