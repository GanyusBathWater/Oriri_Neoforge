package net.ganyusbathwater.oririmod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class MeteorEntity extends Projectile {
    private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> METEOR_SCALE = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> METEOR_GRAVITY = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> EXPLOSION_POWER = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> VISUAL_OVERHAUL = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> SYNCED_IMPACT_POS = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.BLOCK_POS);
    /** Whether the impact triggers the black &amp; white anime impact frame (only relevant with VISUAL_OVERHAUL). */
    private static final EntityDataAccessor<Boolean> IMPACT_FLASH = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.BOOLEAN);
    /** Optional hover delay in ticks so a gigantic sky magic circle can etch open before the meteor plunges. */
    private static final EntityDataAccessor<Integer> LAUNCH_DELAY_TICKS = SynchedEntityData.defineId(MeteorEntity.class,
            EntityDataSerializers.INT);

    private BlockPos impactPos = BlockPos.ZERO;
    private float explosionPower = 4.0f;
    private int fireRadius = 3;
    private int maxLife = 20 * 10; // 10s Failsafe
    private boolean destroysBlocks = true;
    private int upwardGraceTicks = 0;
    private long spawnGameTime = -1L;
    private boolean ballisticIndicatorSent = false;

    public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    /**
     * Launches this meteor upward along a ballistic arc (e.g. secondary debris erupting out of
     * Paleborn Retribution's super-crater into the sky before raining back down).
     */
    public void launchBallisticEjecta(Vec3 initialVelocity, int graceTicks) {
        this.impactPos = BlockPos.ZERO;
        this.entityData.set(SYNCED_IMPACT_POS, BlockPos.ZERO);
        this.upwardGraceTicks = Math.max(8, graceTicks);
        this.maxLife = 240;
        this.setDeltaMovement(initialVelocity);
    }

    public void configure(BlockPos impactPos, float explosionPower, int fireRadius) {
        this.impactPos = impactPos.immutable();
        this.entityData.set(SYNCED_IMPACT_POS, this.impactPos);
        this.explosionPower = explosionPower;
        this.entityData.set(EXPLOSION_POWER, explosionPower);
        this.fireRadius = Math.max(0, fireRadius);
    }

    /**
     * Positions the meteor high in the sky at a random azimuth direction and random diagonal entry angle
     * (~20 to ~38 degrees off vertical) aimed directly at {@code targetGround}.
     */
    public void spawnAtRandomAngle(BlockPos targetGround, double baseHeight) {
        double angle = this.random.nextDouble() * Math.PI * 2.0;
        double height = baseHeight + (this.random.nextDouble() - 0.5) * 20.0;
        // Random slant ratio between 0.36 and 0.78 (~20° to ~38° entry angle)
        double slantRatio = 0.36 + this.random.nextDouble() * 0.42;
        double horizDist = height * slantRatio;

        double targetX = targetGround.getX() + 0.5;
        double targetY = targetGround.getY() + 0.5;
        double targetZ = targetGround.getZ() + 0.5;

        double spawnX = targetX + Math.cos(angle) * horizDist;
        double spawnY = targetY + height;
        double spawnZ = targetZ + Math.sin(angle) * horizDist;

        this.setPos(spawnX, spawnY, spawnZ);

        Vec3 dir = new Vec3(targetX - spawnX, targetY - spawnY, targetZ - spawnZ).normalize();
        this.setDeltaMovement(dir.scale(0.05));
    }

    public BlockPos getImpactPos() {
        return this.entityData.get(SYNCED_IMPACT_POS);
    }

    public void setOwnerId(int id) {
        this.entityData.set(OWNER_ID, id);
    }

    public int getOwnerId() {
        return this.entityData.get(OWNER_ID);
    }

    public void setMeteorScale(float scale) {
        this.entityData.set(METEOR_SCALE, scale);
    }

    public float getMeteorScale() {
        return this.entityData.get(METEOR_SCALE);
    }

    public void setDestroysBlocks(boolean destroysBlocks) {
        this.destroysBlocks = destroysBlocks;
    }

    public boolean destroysBlocks() {
        return this.destroysBlocks;
    }

    public void setMeteorGravity(float gravity) {
        this.entityData.set(METEOR_GRAVITY, gravity);
    }

    public float getMeteorGravity() {
        return this.entityData.get(METEOR_GRAVITY);
    }

    /**
     * Controls whether this meteor displays the full celestial star-flare descent
     * and triggers the pure black-and-white high-contrast anime impact after-effect.
     * Enabled by default for standard meteors; disabled for special barrages like Meteor Shower.
     */
    public void setVisualOverhaul(boolean enabled) {
        this.entityData.set(VISUAL_OVERHAUL, enabled);
    }

    public boolean hasVisualOverhaul() {
        return this.entityData.get(VISUAL_OVERHAUL);
    }

    /**
     * Controls whether the impact triggers the full-screen black &amp; white anime impact frame.
     * Defaults to true (unchanged behaviour for boss meteors); the Meteor Shower disaster only
     * enables it for big meteors.
     */
    public void setImpactFlash(boolean enabled) {
        this.entityData.set(IMPACT_FLASH, enabled);
    }

    public boolean hasImpactFlash() {
        return this.entityData.get(IMPACT_FLASH);
    }

    public void setLaunchDelayTicks(int ticks) {
        this.entityData.set(LAUNCH_DELAY_TICKS, Math.max(0, ticks));
    }

    public int getLaunchDelayTicks() {
        return this.entityData.get(LAUNCH_DELAY_TICKS);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // 1.21+: Synched‑Daten über den Builder registrieren
        builder.define(OWNER_ID, 0);
        builder.define(METEOR_SCALE, 5.5f);
        builder.define(METEOR_GRAVITY, 0.12f);
        builder.define(EXPLOSION_POWER, 4.0f);
        builder.define(VISUAL_OVERHAUL, true);
        builder.define(SYNCED_IMPACT_POS, BlockPos.ZERO);
        builder.define(IMPACT_FLASH, true);
        builder.define(LAUNCH_DELAY_TICKS, 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.impactPos = BlockPos.of(tag.getLong("ImpactPos"));
        this.entityData.set(SYNCED_IMPACT_POS, this.impactPos);
        this.explosionPower = tag.getFloat("Power");
        this.entityData.set(EXPLOSION_POWER, this.explosionPower);
        this.fireRadius = tag.getInt("FireRadius");
        this.maxLife = tag.getInt("MaxLife");
        if (tag.contains("OwnerId")) {
            this.setOwnerId(tag.getInt("OwnerId"));
        }
        if (tag.contains("MeteorScale")) {
            this.setMeteorScale(tag.getFloat("MeteorScale"));
        }
        if (tag.contains("DestroysBlocks")) {
            this.destroysBlocks = tag.getBoolean("DestroysBlocks");
        }
        if (tag.contains("MeteorGravity")) {
            this.setMeteorGravity(tag.getFloat("MeteorGravity"));
        }
        if (tag.contains("VisualOverhaul")) {
            this.setVisualOverhaul(tag.getBoolean("VisualOverhaul"));
        }
        if (tag.contains("ImpactFlash")) {
            this.setImpactFlash(tag.getBoolean("ImpactFlash"));
        }
        if (tag.contains("SpawnGameTime")) {
            this.spawnGameTime = tag.getLong("SpawnGameTime");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("ImpactPos", this.impactPos.asLong());
        tag.putFloat("Power", this.explosionPower);
        tag.putInt("FireRadius", this.fireRadius);
        tag.putInt("MaxLife", this.maxLife);
        tag.putInt("OwnerId", this.getOwnerId());
        tag.putFloat("MeteorScale", this.getMeteorScale());
        tag.putBoolean("DestroysBlocks", this.destroysBlocks);
        tag.putFloat("MeteorGravity", this.getMeteorGravity());
        tag.putBoolean("VisualOverhaul", this.hasVisualOverhaul());
        tag.putBoolean("ImpactFlash", this.hasImpactFlash());
        if (this.spawnGameTime >= 0L) {
            tag.putLong("SpawnGameTime", this.spawnGameTime);
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            long now = sl.getGameTime();
            if (this.spawnGameTime < 0L) {
                this.spawnGameTime = now;
            } else if (now - this.spawnGameTime > (long) maxLife + getLaunchDelayTicks() + 60L) {
                discard();
                return;
            }
        }
        if (this.tickCount < getLaunchDelayTicks()) {
            // Hover at the sky gate while the gigantic burning circle etches itself across the heavens
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 vel = getDeltaMovement();
        BlockPos targetBlock = getImpactPos();

        if (!targetBlock.equals(BlockPos.ZERO)) {
            Vec3 toTarget = Vec3.atCenterOf(targetBlock).subtract(this.position());
            // Prevent backward slingshotting: only direct downward toward target if we are above it
            if (toTarget.y <= 0.5 && toTarget.lengthSqr() > 1e-4) {
                Vec3 dir = toTarget.normalize();
                double speed = Math.max(vel.length() * 0.995 + this.getMeteorGravity(), 0.6);
                vel = dir.scale(speed);
            } else {
                vel = new Vec3(vel.x * 0.99, vel.y - this.getMeteorGravity(), vel.z * 0.99);
            }
        } else {
            vel = new Vec3(vel.x * 0.99, vel.y - this.getMeteorGravity(), vel.z * 0.99);
        }
        setDeltaMovement(vel);

        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            long now = sl.getGameTime();
            if (this.spawnGameTime < 0L) {
                this.spawnGameTime = now;
            } else if (now - this.spawnGameTime > (long) maxLife + getLaunchDelayTicks() + 60L) {
                // Failsafe: never allow an old unloaded meteor to appear minutes after an attack ended
                discard();
                return;
            }
            if (this.tickCount > maxLife) {
                discard();
                return;
            }
            // Keep flight path chunks ENTITY_TICKING even on small simulation/render distances!
            if (this.tickCount == 1 || this.tickCount % 12 == 0) {
                net.ganyusbathwater.oririmod.util.CataclysmChunkTicketHelper.keepChunkEntityTicking(
                        sl, (int) Math.floor(getX() + vel.x * 8.0), (int) Math.floor(getZ() + vel.z * 8.0));
                net.ganyusbathwater.oririmod.util.CataclysmChunkTicketHelper.keepChunkEntityTicking(sl, blockPosition());
            }
            // Once an upward-erupting ballistic meteor passes its apex and starts falling, telegraph its landing AoE!
            if (!ballisticIndicatorSent && targetBlock.equals(BlockPos.ZERO) && vel.y < -0.05) {
                ballisticIndicatorSent = true;
                spawnPredictedBallisticAoE(sl, vel);
            }
        }

        boolean canBreakHere = this.destroysBlocks
                && net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity
                        .canDestroyBlocksInArea(level(), this.blockPosition(), explosionPower);

        if (canBreakHere) {
            net.minecraft.world.phys.AABB box = this.getBoundingBox().expandTowards(vel);
            for (BlockPos pos : BlockPos.betweenClosed(
                    net.minecraft.util.Mth.floor(box.minX), net.minecraft.util.Mth.floor(box.minY), net.minecraft.util.Mth.floor(box.minZ),
                    net.minecraft.util.Mth.floor(box.maxX), net.minecraft.util.Mth.floor(box.maxY), net.minecraft.util.Mth.floor(box.maxZ))) {
                net.minecraft.world.level.block.state.BlockState state = level().getBlockState(pos);
                if (!state.isAir() && state.getBlock().getExplosionResistance() < 3.0f) {
                    level().destroyBlock(pos, !level().isClientSide, this);
                }
            }
        }

        if (this.tickCount < upwardGraceTicks) {
            // Pure airborne upward eruption phase (do not snag on crater walls on launch)
            this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        } else {
            move(MoverType.SELF, vel);
        }

        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 6, 0.25, 0.25, 0.25, 0.02);
            server.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 4, 0.35, 0.35, 0.35, 0.01);
            if (this.hasVisualOverhaul()) {
                server.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 3, 0.3, 0.3, 0.3, 0.05);
            }
            if (tickCount % 10 == 0) {
                server.playSound(
                        null,
                        getX(), getY(), getZ(),
                        SoundEvents.FIREWORK_ROCKET_BLAST,
                        SoundSource.AMBIENT,
                        0.6f,
                        0.6f + server.random.nextFloat() * 0.2f);
            }
        }

        boolean reachedTarget = !targetBlock.equals(BlockPos.ZERO) && (
                this.getY() <= targetBlock.getY() + 1.5 ||
                this.position().distanceToSqr(Vec3.atCenterOf(targetBlock)) <= Math.max(16.0, vel.lengthSqr() * 1.5)
        );
        boolean inLaunchGrace = this.tickCount < upwardGraceTicks || (targetBlock.equals(BlockPos.ZERO) && vel.y > 0.05);
        boolean anyCollision = !inLaunchGrace && (this.verticalCollision || this.horizontalCollision || onGround() || isAnyBlockSolidBelow());

        if (!level().isClientSide) {
            if (reachedTarget || anyCollision) {
                doImpact();
                return;
            }
            // Surface failsafe: if falling downward and near ground surface, detonate
            if (!inLaunchGrace && this.tickCount > Math.max(25, upwardGraceTicks + 5) && vel.y < 0) {
                int groundY = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(getX()), (int) Math.floor(getZ()));
                if (getY() <= groundY + 1.5) {
                    doImpact();
                    return;
                }
            }
        }
    }

    private boolean isAnyBlockSolidBelow() {
        BlockPos below = this.blockPosition().below();
        net.minecraft.world.level.block.state.BlockState state = level().getBlockState(below);
        return !state.isAir();
    }

    private void doImpact() {
        ServerLevel server = (ServerLevel) level();

        server.playSound(
                null,
                getX(), getY(), getZ(),
                SoundEvents.GENERIC_EXPLODE,
                SoundSource.BLOCKS,
                4.0f,
                0.9f + server.random.nextFloat() * 0.2f);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);

        // Broadcast a custom entity event to all tracking clients.
        // This tells the clients to spawn the massive shockwave locally, bypassing server particle distance limits.
        level().broadcastEntityEvent(this, (byte) 100);

        boolean canCarve = this.destroysBlocks
                && !server.dimension().location().getPath().startsWith("dungeon_")
                && server.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)
                && !net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity
                        .isProtectionNearby(server, this.blockPosition());

        if (canCarve) {
            net.ganyusbathwater.oririmod.entity.custom.CraterWorkerEntity crater = new net.ganyusbathwater.oririmod.entity.custom.CraterWorkerEntity(net.ganyusbathwater.oririmod.entity.ModEntities.CRATER_WORKER.get(), level());
            crater.setPos(getX(), getY(), getZ());
            int durationTicks = Math.max(10, Math.min(40, (int) explosionPower));
            crater.setCraterData((int) explosionPower, durationTicks);
            level().addFreshEntity(crater);
        }

        // We ALWAYS trigger a vanilla blockless explosion to apply entity damage and knockback.
        // Offset Y slightly above the impact point so ground blocks don't occlude explosion raycasts,
        // and apply a direct AoE fallback so terrain edges never swallow meteor impact damage.
        float damagePower = Math.max(6.0f, explosionPower * 0.5f);
        double explodeY = getY() + 0.75;
        server.explode(this, getX(), explodeY, getZ(), damagePower, ExplosionInteraction.NONE);

        int ownerId = getOwnerId();
        net.minecraft.world.entity.Entity owner = ownerId > 0 ? server.getEntity(ownerId) : getOwner();
        net.minecraft.world.damagesource.DamageSource dmgSource = server.damageSources().explosion(this, owner);
        double blastRadius = Math.max(4.5, damagePower * 1.25);
        float maxBlastDamage = Math.max(12.0f, damagePower * 2.5f);
        net.minecraft.world.phys.AABB blastBox = new net.minecraft.world.phys.AABB(
                getX() - blastRadius, explodeY - blastRadius, getZ() - blastRadius,
                getX() + blastRadius, explodeY + blastRadius, getZ() + blastRadius);
        for (net.minecraft.world.entity.LivingEntity target : server.getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, blastBox,
                e -> e.isAlive() && (owner == null || e.getId() != owner.getId()))) {
            double dist = Math.sqrt(target.distanceToSqr(getX(), explodeY, getZ()));
            if (dist <= blastRadius) {
                float falloff = (float) Math.max(0.25, 1.0 - (dist / blastRadius) * 0.75);
                target.hurt(dmgSource, maxBlastDamage * falloff);
                target.igniteForSeconds(4);
            }
        }
        if (canCarve) {
            igniteAround(server, this.blockPosition(), fireRadius);
        }

        discard();
    }

    private void igniteAround(ServerLevel server, BlockPos center, int radius) {
        if (radius <= 0)
            return;
        int r = Math.max(0, radius);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r)
                    continue;
                BlockPos p = center.offset(dx, 0, dz);
                BlockPos ground = findGround(server, p, 6);
                if (ground == null)
                    continue;
                BlockPos firePos = ground.above();
                if (server.isEmptyBlock(firePos)
                        && !net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity.isProtectionNearby(server, firePos)) {
                    server.setBlockAndUpdate(firePos, Blocks.FIRE.defaultBlockState());
                }
            }
        }
    }

    private BlockPos findGround(ServerLevel server, BlockPos start, int maxDrop) {
        BlockPos p = start;
        for (int i = 0; i < maxDrop; i++) {
            if (!server.isEmptyBlock(p))
                return p;
            p = p.below();
        }
        return null;
    }

    private void spawnPredictedBallisticAoE(ServerLevel sl, Vec3 startVel) {
        double px = this.getX();
        double py = this.getY();
        double pz = this.getZ();
        double vx = startVel.x;
        double vy = startVel.y;
        double vz = startVel.z;
        float grav = this.getMeteorGravity();

        int simTicks = 0;
        for (int t = 1; t <= 90; t++) {
            vx *= 0.99;
            vy = vy - grav;
            vz *= 0.99;
            px += vx;
            py += vy;
            pz += vz;
            simTicks = t;

            int bx = net.minecraft.util.Mth.floor(px);
            int bz = net.minecraft.util.Mth.floor(pz);
            if (!sl.hasChunk(bx >> 4, bz >> 4)) continue;
            int groundY = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, bx, bz);
            if (py <= groundY + 1.0) {
                BlockPos hitGround = new BlockPos(bx, Math.max(sl.getMinBuildHeight() + 1, groundY - 1), bz);
                float aoeRad = Math.max(3.0f, this.explosionPower * 0.95f);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendAoEIndicatorToPlayersAround(
                        sl, hitGround, aoeRad, simTicks + 8, 0x78FF2200);
                break;
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 100) {
            // Client-side execution of the shockwave
            BlockPos targetBlock = getImpactPos();
            double surfaceY = Math.max(getY(), !targetBlock.equals(BlockPos.ZERO) ? targetBlock.getY() : getY());

            float power = this.entityData.get(EXPLOSION_POWER);
            // Ground-hugging shockwave smoke: keeps the floor obscured without rising up to block the mushroom or sky
            int particleCount = net.minecraft.util.Mth.clamp((int) (2.2f * power), 8, 52);
            float speedScale = Math.min(2.2f, power / 15.0f);

            for (int i = 0; i < particleCount; i++) {
                double angle = this.random.nextDouble() * 2 * Math.PI;
                double speed = (0.7 + this.random.nextDouble() * 2.4) * speedScale;
                double py = surfaceY + this.random.nextDouble() * 0.85;

                // Low ground-skimming smoke (replaces massive rising CAMPFIRE_SIGNAL_SMOKE that blocked the sky)
                if (i % 3 == 0) {
                    this.level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), py, getZ(),
                            Math.cos(angle) * speed * 0.65, 0.015, Math.sin(angle) * speed * 0.65);
                }
                // Low radial grey dust ring
                this.level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), py, getZ(),
                        Math.cos(angle) * speed * 0.85, 0.04, Math.sin(angle) * speed * 0.85);
                // Fast ground-level shockwave poof
                if (i % 2 == 0) {
                    this.level().addParticle(ParticleTypes.POOF, getX(), py, getZ(),
                            Math.cos(angle) * speed * 1.15, 0.05, Math.sin(angle) * speed * 1.15);
                }
            }

            if (this.level().isClientSide && this.hasVisualOverhaul()) {
                net.ganyusbathwater.oririmod.client.render.world.MeteorImpactClientRenderer.spawnImpact(getX(), surfaceY, getZ(), power, this.hasImpactFlash());
            }
        } else {
            super.handleEntityEvent(id);
        }
    }
}
