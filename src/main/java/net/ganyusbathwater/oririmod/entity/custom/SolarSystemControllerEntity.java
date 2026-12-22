package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the "Solar System" attack:
 * Spawns exactly one of each {@link PlanetaryVariant} at full size orbiting the caster
 * at a comfortable distance, then launches them sequentially in random order.
 * The next planet launches only after the previously launched planet finishes and disappears.
 */
public class SolarSystemControllerEntity extends Entity {

    // Wait for full spawning animation (55t charge + 16t expand + 25t orbit showcase) before first launch!
    private static final int INITIAL_ORBIT_TICKS = 96;
    private static final int BETWEEN_LAUNCH_DELAY = 15;

    @Nullable
    private UUID casterUuid;
    @Nullable
    private UUID lockedTargetUuid;

    private final List<UUID> orbitingPlanets = new ArrayList<>();
    private final List<PlanetaryVariant> launchOrder = new ArrayList<>();
    @Nullable
    private UUID activeLaunchedPlanetUuid;

    private int launchDelayTimer = INITIAL_ORBIT_TICKS;
    private boolean initialized = false;

    public SolarSystemControllerEntity(EntityType<? extends SolarSystemControllerEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public SolarSystemControllerEntity(Level level, Entity caster, @Nullable UUID lockedTargetUuid) {
        this(ModEntities.SOLAR_SYSTEM_CONTROLLER.get(), level);
        this.casterUuid = caster.getUUID();
        this.lockedTargetUuid = lockedTargetUuid;
        this.setPos(caster.getX(), caster.getY(), caster.getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        Entity caster = this.casterUuid != null ? sl.getEntity(this.casterUuid) : null;
        if (caster == null || !caster.isAlive()) {
            cleanupOrbitingPlanets(sl);
            this.discard();
            return;
        }

        this.setPos(caster.getX(), caster.getY(), caster.getZ());

        if (!this.initialized) {
            spawnOrbitingPlanets(sl, caster);
            this.initialized = true;
        }

        // Orbit parameters: full-size spheres need a generous radius & elevation around players
        // so the 15-block-radius Sun never clips into the player or obscures their immediate view.
        boolean isPlayer = caster instanceof Player;
        double orbitRadius = isPlayer ? 32.0 : 26.0;
        double orbitHeight = isPlayer ? 28.0 : 22.0;
        double baseAngle = this.tickCount * 0.045;

        // Update positions of all remaining orbiting planets
        orbitingPlanets.removeIf(uuid -> {
            Entity e = sl.getEntity(uuid);
            return e == null || !e.isAlive();
        });

        int count = orbitingPlanets.size();
        for (int i = 0; i < count; i++) {
            Entity e = sl.getEntity(orbitingPlanets.get(i));
            if (e instanceof PlanetaryEntity planet) {
                int st = planet.getState();
                // Keep all 4 planets smoothly orbiting throughout their full spawning animation AND orbit!
                if (st == PlanetaryEntity.STATE_CHARGING
                        || st == PlanetaryEntity.STATE_EXPANDING
                        || st == PlanetaryEntity.STATE_ORBITING) {
                    double angle = baseAngle + (2.0 * Math.PI * i) / Math.max(1, count);
                    double px = caster.getX() + Math.cos(angle) * orbitRadius;
                    double pz = caster.getZ() + Math.sin(angle) * orbitRadius;
                    double py = caster.getY() + orbitHeight + Math.sin(this.tickCount * 0.08 + i * 1.5) * 2.0;
                    planet.setPos(px, py, pz);
                }
            }
        }

        // Check if active launched planet has disappeared
        if (this.activeLaunchedPlanetUuid != null) {
            Entity active = sl.getEntity(this.activeLaunchedPlanetUuid);
            if (active == null || !active.isAlive()) {
                this.activeLaunchedPlanetUuid = null;
                this.launchDelayTimer = BETWEEN_LAUNCH_DELAY;
            }
            return;
        }

        // All planets launched and finished -> discard controller
        if (orbitingPlanets.isEmpty()) {
            this.discard();
            return;
        }

        // Countdown and launch the next planet (only once it has finished its spawning animation!)
        if (this.launchDelayTimer > 0) {
            this.launchDelayTimer--;
            return;
        }

        UUID peekUuid = orbitingPlanets.get(0);
        Entity peekEntity = sl.getEntity(peekUuid);
        if (peekEntity instanceof PlanetaryEntity planet && planet.getState() != PlanetaryEntity.STATE_ORBITING) {
            return;
        }

        UUID nextUuid = orbitingPlanets.remove(0);
        Entity nextEntity = sl.getEntity(nextUuid);
        if (nextEntity instanceof PlanetaryEntity planet) {
            Vec3 target = resolveTargetPosition(sl, caster);
            planet.launchToward(target);
            this.activeLaunchedPlanetUuid = nextUuid;
        }
    }

    private void spawnOrbitingPlanets(ServerLevel sl, Entity caster) {
        launchOrder.clear();
        launchOrder.add(PlanetaryVariant.SUN);
        launchOrder.add(PlanetaryVariant.SATURN);
        launchOrder.add(PlanetaryVariant.FROST_GIANT);
        launchOrder.add(PlanetaryVariant.VORTEX);
        Collections.shuffle(launchOrder);

        double orbitRadius = (caster instanceof Player) ? 32.0 : 26.0;
        double orbitHeight = (caster instanceof Player) ? 28.0 : 22.0;

        for (int i = 0; i < launchOrder.size(); i++) {
            PlanetaryVariant variant = launchOrder.get(i);
            double angle = (2.0 * Math.PI * i) / launchOrder.size();
            double px = caster.getX() + Math.cos(angle) * orbitRadius;
            double pz = caster.getZ() + Math.sin(angle) * orbitRadius;
            double py = caster.getY() + orbitHeight;

            PlanetaryEntity planet = new PlanetaryEntity(ModEntities.PLANETARY.get(), sl);
            planet.setPos(px, py, pz);
            planet.configureForOrbit(variant, caster);
            sl.addFreshEntity(planet);
            orbitingPlanets.add(planet.getUUID());
        }
    }

    private Vec3 resolveTargetPosition(ServerLevel sl, Entity caster) {
        // 1. If a boss mob, always target its current living target (or nearest player)
        if (caster instanceof Mob mob) {
            LivingEntity mobTarget = mob.getTarget();
            if (mobTarget != null && mobTarget.isAlive()) {
                return mobTarget.position();
            }
            Player nearest = sl.getNearestPlayer(mob, 96.0);
            if (nearest != null) {
                return nearest.position();
            }
        }

        // 2. If a locked target was set on the debug wand
        if (this.lockedTargetUuid != null) {
            Entity locked = sl.getEntity(this.lockedTargetUuid);
            if (locked != null && locked.isAlive()) {
                return locked.position();
            }
        }

        // 3. Player casting -> target where the player is looking
        if (caster instanceof Player player) {
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getLookAngle().scale(110.0));
            BlockHitResult hit = sl.clip(new ClipContext(
                    eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                return hit.getLocation();
            }
            return eye.add(player.getLookAngle().scale(64.0));
        }

        return caster.position().add(caster.getLookAngle().scale(40.0));
    }

    private void cleanupOrbitingPlanets(ServerLevel sl) {
        for (UUID uuid : orbitingPlanets) {
            Entity e = sl.getEntity(uuid);
            if (e != null && e.isAlive()) {
                e.discard();
            }
        }
        orbitingPlanets.clear();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Caster")) this.casterUuid = tag.getUUID("Caster");
        if (tag.hasUUID("LockedTarget")) this.lockedTargetUuid = tag.getUUID("LockedTarget");
        this.launchDelayTimer = tag.getInt("LaunchDelay");
        this.initialized = tag.getBoolean("Initialized");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.casterUuid != null) tag.putUUID("Caster", this.casterUuid);
        if (this.lockedTargetUuid != null) tag.putUUID("LockedTarget", this.lockedTargetUuid);
        tag.putInt("LaunchDelay", this.launchDelayTimer);
        tag.putBoolean("Initialized", this.initialized);
    }
}
