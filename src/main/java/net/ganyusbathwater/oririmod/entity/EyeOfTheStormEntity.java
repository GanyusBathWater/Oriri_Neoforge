package net.ganyusbathwater.oririmod.entity;

import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.util.LaserBeamUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class EyeOfTheStormEntity extends Entity {
    private static final int DEFAULT_DURATION = 260; // 13s punchy set-piece
    private int durationTicks = DEFAULT_DURATION;
    private int stackIntervalTicks = 20; // 1 stack/sec (15 ticks under Gods' Trial)
    private LaserBeamEntity visualCircle;

    public EyeOfTheStormEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void configure(int durationTicks, int stackIntervalTicks) {
        this.durationTicks = Math.max(60, durationTicks);
        this.stackIntervalTicks = Math.max(8, stackIntervalTicks);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("DurationTicks")) durationTicks = tag.getInt("DurationTicks");
        if (tag.contains("StackInterval")) stackIntervalTicks = tag.getInt("StackInterval");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("DurationTicks", durationTicks);
        tag.putInt("StackInterval", stackIntervalTicks);
    }

    @Override
    public void tick() {
        super.tick();

        // Target duration tracking explicitly server-side
        if (tickCount > durationTicks && !this.level().isClientSide) {
            this.discard();
            return;
        }

        if (this.level().isClientSide) {
            // Spawn an ultra-dense rotating physical wall of snow exactly at the Safe Region Boundary!
            for (int i = 0; i < 30; i++) {
                double t = this.random.nextDouble() * Math.PI * 2.0;
                double r = 8.0 + this.random.nextDouble() * 0.5; // strictly adhering to the 8-block wall
                double px = this.getX() + r * Math.cos(t);
                double pz = this.getZ() + r * Math.sin(t);
                double py = this.getY() + this.random.nextDouble() * 12.0; // 0 to 12 blocks high wall
                
                double vx = -0.5 * Math.sin(t); // tangental spin velocity sweeping
                double vz = 0.5 * Math.cos(t);
                
                this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, px, py, pz, vx, -0.1, vz);
                if (i % 2 == 0) {
                    this.level().addParticle(net.minecraft.core.particles.ParticleTypes.WHITE_ASH, px, py, pz, vx, 0.05, vz);
                }
            }
        }

        // Spawn magic circle on ground beneath us strictly on Tick 1 (Server only)
        if (tickCount == 1 && !this.level().isClientSide) {
            LaserBeamUtil.LaserBeamConfig config = new LaserBeamUtil.LaserBeamConfig(
                    this.position(), this.position(), 2.105f, 0xFF_FFFFFF, durationTicks, 0f, 0, -1, 0, true
            );
            this.visualCircle = LaserBeamUtil.unleash((net.minecraft.server.level.ServerLevel) this.level(), config);
            if (this.visualCircle != null) {
                this.visualCircle.setSilent(true);
                this.visualCircle.setCoreHidden(true);
                this.visualCircle.setUseWaterCircle(true); 
            }
        }

        double maxRadius = 64.0;
        double safeRadius = 8.0;

        AABB stormBox = this.getBoundingBox().inflate(maxRadius);
        List<net.minecraft.world.entity.LivingEntity> exposedEntities = this.level().getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, stormBox,
                e -> !(e instanceof Player p && (p.isSpectator() || p.isCreative()))
                        && e.isAlive()
                        && !net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.isNoxusFaction(e)
        );

        for (net.minecraft.world.entity.LivingEntity e : exposedEntities) {
            double dx = e.getX() - this.getX();
            double dz = e.getZ() - this.getZ();
            double distSq = dx * dx + dz * dz;
            
            if (distSq > (safeRadius * safeRadius) && distSq <= (maxRadius * maxRadius)) {
                e.getPersistentData().putLong("LastBlizzardTick", e.level().getGameTime());

                if (!this.level().isClientSide) {
                    int blizzTicks = e.getPersistentData().getInt("ColdAuraExposureTicks");
                    blizzTicks++;
                    
                    if (blizzTicks >= stackIntervalTicks) {
                        blizzTicks = 0;
                        net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity.applyColdAura(e, 1);
                    }
                    
                    e.getPersistentData().putInt("ColdAuraExposureTicks", blizzTicks);
                }
            } else if (distSq <= (safeRadius * safeRadius)) {
                e.getPersistentData().putLong("LastBlizzardSafeZoneTick", e.level().getGameTime());

                if (!this.level().isClientSide) {
                    e.getPersistentData().putInt("ColdAuraExposureTicks", 0);
                }
            }
        }
    }
    
    @Override
    public void remove(RemovalReason reason) {
        if (this.visualCircle != null && !this.visualCircle.isRemoved()) {
            this.visualCircle.discard();
        }
        super.remove(reason);
    }
}
