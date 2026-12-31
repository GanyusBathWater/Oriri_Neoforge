package net.ganyusbathwater.oririmod.scarlet;

import net.ganyusbathwater.oririmod.attachment.ModAttachments;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.effect.ScarletSicknessEffect;
import net.ganyusbathwater.oririmod.network.packet.SyncScarletInfectionPayload;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class ScarletInfectionManager {

    public static final float PLAYER_SICKNESS_CHANCE = 0.05F;
    public static final float MOB_SICKNESS_CHANCE = 0.15F;

    private static final DustParticleOptions PUS_PARTICLE =
            new DustParticleOptions(new Vector3f(0.95F, 0.85F, 0.22F), 1.15F);
    private static final DustParticleOptions SCARLET_PARTICLE =
            new DustParticleOptions(new Vector3f(0.75F, 0.10F, 0.16F), 1.0F);

    private ScarletInfectionManager() {
    }

    public static boolean isInfected(Entity entity) {
        if (entity instanceof net.ganyusbathwater.oririmod.entity.custom.AbscessHeartEntity) {
            return true;
        }
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        return living.getData(ModAttachments.SCARLET_INFECTION.get()).infected();
    }

    /**
     * Returns true if this entity should render the procedural Scarlet pus-blob overlay:
     * either an actually Scarlet-infected mob, OR a player wearing the Scarlet Heart vestige.
     */
    public static boolean shouldRenderInfectedOverlay(LivingEntity entity) {
        if (isInfected(entity)) {
            return true;
        }
        return net.ganyusbathwater.oririmod.item.custom.vestiges.ScarletHeart.getEquippedLevel(entity) >= 1;
    }

    /**
     * Returns true if an infected mob should treat {@code target} as neutral/passive because
     * {@code target} wears the Scarlet Heart vestige (Level 1+) and hasn't provoked this mob.
     * Mobs summoned during an Abscess Heart boss fight stay hostile.
     */
    public static boolean isPacifiedByScarletHeart(Mob attacker, LivingEntity target) {
        if (!(target instanceof Player player)) {
            return false;
        }
        if (net.ganyusbathwater.oririmod.item.custom.vestiges.ScarletHeart.getEquippedLevel(player) < 1) {
            return false;
        }
        if (attacker.getPersistentData().getBoolean("oriri_abscess_wave_mob")) {
            return false;
        }
        // If the player attacked this specific mob, it retaliates!
        return attacker.getLastHurtByMob() != player;
    }

    public static long getVisualSeed(LivingEntity entity) {
        ScarletInfectionData data = entity.getData(ModAttachments.SCARLET_INFECTION.get());
        if (data.visualSeed() != 0L) {
            return data.visualSeed();
        }
        long uuidBits = entity.getUUID().getLeastSignificantBits() ^ entity.getUUID().getMostSignificantBits();
        return uuidBits != 0L ? uuidBits : 0x5CA81E7L;
    }

    /**
     * Only living Mob instances that are not bosses/minibosses/robots/golems/armor stands
     * can become a Scarlet-infected variant.
     */
    public static boolean canBeScarletVariant(Entity entity) {
        if (!(entity instanceof Mob mob)) {
            return false;
        }
        if (mob.isRemoved()) {
            return false;
        }
        return !ModTags.Entities.isScarletVariantImmune(mob);
    }

    /**
     * Marks a mob as Scarlet-infected, installs universal aggression AI,
     * optionally halves its HP (for kill-reanimation copies), and syncs to clients.
     */
    public static boolean infectMob(Mob mob, boolean halfHealth) {
        if (!canBeScarletVariant(mob)) {
            return false;
        }

        long seed = mob.getUUID().getLeastSignificantBits() ^ mob.getUUID().getMostSignificantBits();
        if (seed == 0L) {
            seed = mob.getRandom().nextLong();
            if (seed == 0L) seed = 0x5CA81E7L;
        }

        mob.setData(ModAttachments.SCARLET_INFECTION.get(), new ScarletInfectionData(true, seed));

        // Infected mobs are immune to Scarlet Sickness itself
        mob.removeEffect(ModEffects.SCARLET_SICKNESS_EFFECT);

        if (halfHealth) {
            mob.setHealth(Math.max(1.0F, mob.getMaxHealth() * 0.5F));
        }

        applyInfectedAI(mob);
        syncToTracking(mob);
        return true;
    }

    public static void syncToTracking(LivingEntity entity) {
        if (entity.level().isClientSide) {
            return;
        }
        ScarletInfectionData data = entity.getData(ModAttachments.SCARLET_INFECTION.get());
        SyncScarletInfectionPayload payload = new SyncScarletInfectionPayload(entity.getId(), data.infected(), data.visualSeed());
        PacketDistributor.sendToPlayersTrackingEntity(entity, payload);
    }

    public static void syncToPlayer(LivingEntity entity, ServerPlayer player) {
        ScarletInfectionData data = entity.getData(ModAttachments.SCARLET_INFECTION.get());
        if (!data.infected()) {
            return;
        }
        PacketDistributor.sendToPlayer(
                player,
                new SyncScarletInfectionPayload(entity.getId(), true, data.visualSeed())
        );
    }

    /**
     * Injects universal aggression goals so even passive/neutral/Brain-AI mobs
     * aggressively hunt and attack every non-infected LivingEntity.
     */
    public static void applyInfectedAI(Mob mob) {
        if (mob.level().isClientSide || mob instanceof net.ganyusbathwater.oririmod.entity.custom.AbscessHeartEntity) {
            return;
        }

        // Remove fleeing / panic goals so passive mobs fight instead of running away
        // Creepers rely on vanilla SwellGoal (priority 2, Flag.MOVE) + MeleeAttackGoal (priority 4)
        // to chase targets and explode; ScarletInfectedAttackGoal at priority 2 would starve SwellGoal.
        boolean isCreeper = mob instanceof net.minecraft.world.entity.monster.Creeper;
        List<Goal> toRemove = new ArrayList<>();
        boolean hasTargetGoal = false;
        boolean hasAttackGoal = false;

        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            Goal g = wrapped.getGoal();
            if (g instanceof PanicGoal || g instanceof AvoidEntityGoal<?>) {
                toRemove.add(g);
            } else if (g instanceof ScarletInfectedAttackGoal) {
                if (isCreeper) {
                    toRemove.add(g);
                } else {
                    hasAttackGoal = true;
                }
            }
        }
        for (Goal g : toRemove) {
            mob.goalSelector.removeGoal(g);
        }

        for (WrappedGoal wrapped : mob.targetSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof ScarletInfectedTargetGoal) {
                hasTargetGoal = true;
                break;
            }
        }

        if (!hasTargetGoal) {
            mob.targetSelector.addGoal(1, new ScarletInfectedTargetGoal(mob));
        }

        if (!isCreeper && !hasAttackGoal && mob instanceof PathfinderMob pathfinder) {
            mob.goalSelector.addGoal(2, new ScarletInfectedAttackGoal(pathfinder, 1.25D));
        }
    }

    /**
     * Helper to determine whether an infected mob should attack a candidate target.
     */
    public static boolean isValidAggressionTarget(Mob attacker, LivingEntity target) {
        if (target == null || target == attacker || !target.isAlive() || target.isRemoved()) {
            return false;
        }
        if (isInfected(target)) {
            return false;
        }
        if (isPacifiedByScarletHeart(attacker, target)) {
            return false;
        }
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        if (target instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            return false;
        }
        return attacker.canAttack(target);
    }

    /**
     * Syncs the active target into Brain-AI memory modules when present (e.g. Warden, Piglin, Villager, Goat, Frog)
     * and clears friendly targets if a Brain selected another infected mob.
     */
    public static void tickInfectedBrainAssist(Mob mob) {
        if (mob instanceof net.ganyusbathwater.oririmod.entity.custom.AbscessHeartEntity) {
            return;
        }
        LivingEntity currentTarget = mob.getTarget();
        if (currentTarget != null && (!currentTarget.isAlive() || isInfected(currentTarget))) {
            mob.setTarget(null);
            currentTarget = null;
        }

        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
            brain.getMemory(MemoryModuleType.ATTACK_TARGET).ifPresent(memTarget -> {
                if (!memTarget.isAlive() || isInfected(memTarget)) {
                    brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
            });
        }

        if (currentTarget != null && brain.checkMemory(MemoryModuleType.ATTACK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED)) {
            brain.setMemory(MemoryModuleType.ATTACK_TARGET, currentTarget);
        }
    }

    /**
     * Rolls the chance to inflict Scarlet Sickness: 5% on players, 15% on mobs.
     */
    public static boolean tryInflictScarletSickness(LivingEntity target) {
        if (target == null || target.level().isClientSide || !target.isAlive() || isInfected(target)) {
            return false;
        }
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }

        float chance = (target instanceof Player) ? PLAYER_SICKNESS_CHANCE : MOB_SICKNESS_CHANCE;
        if (target.getRandom().nextFloat() < chance) {
            inflictScarletSickness(target);
            return true;
        }
        return false;
    }

    /**
     * Applies or escalates Scarlet Sickness by +1 level for 1 minute (1200 ticks).
     * Bosses and minibosses are capped at Level 3 (amplifier 2) and never get Anti-Heal.
     */
    public static void inflictScarletSickness(LivingEntity target) {
        if (target == null || target.level().isClientSide || !target.isAlive() || isInfected(target)) {
            return;
        }

        boolean bossOrMiniboss = ModTags.Entities.isScarletBossOrMiniboss(target);
        int maxAmp = bossOrMiniboss ? ScarletSicknessEffect.BOSS_MAX_AMPLIFIER : ScarletSicknessEffect.MAX_AMPLIFIER;

        MobEffectInstance existing = target.getEffect(ModEffects.SCARLET_SICKNESS_EFFECT);
        int nextAmp = existing == null ? 0 : Math.min(maxAmp, existing.getAmplifier() + 1);

        target.addEffect(new MobEffectInstance(
                ModEffects.SCARLET_SICKNESS_EFFECT,
                ScarletSicknessEffect.DURATION_TICKS,
                nextAmp,
                false,
                true,
                true
        ));

        if (nextAmp >= ScarletSicknessEffect.MAX_AMPLIFIER && !bossOrMiniboss) {
            target.addEffect(new MobEffectInstance(
                    ModEffects.ANTI_HEAL_EFFECT,
                    ScarletSicknessEffect.DURATION_TICKS,
                    0,
                    false,
                    true,
                    true
            ));
        }

        if (target.getHealth() > target.getMaxHealth()) {
            target.setHealth(target.getMaxHealth());
        }
    }

    /**
     * Spawns an exact Scarlet-infected copy of a slain mob at half of its max health.
     */
    public static void spawnInfectedCopyOnDeath(ServerLevel level, Mob victim) {
        if (!canBeScarletVariant(victim)) {
            return;
        }

        CompoundTag saved = new CompoundTag();
        victim.saveWithoutId(saved);

        // Strip dead/transient/identity tags so the copy spawns cleanly alive
        saved.remove("UUID");
        saved.remove("Health");
        saved.remove("DeathTime");
        saved.remove("HurtTime");
        saved.remove("HurtByTimestamp");
        saved.remove("FallFlying");
        saved.remove("active_effects");
        saved.remove("ActiveEffects");
        saved.remove("Passengers");
        saved.remove("leash");
        saved.remove("Leash");
        saved.remove("neoforge:attachments");

        Entity rawCopy = victim.getType().create(level);
        if (!(rawCopy instanceof Mob infectedCopy)) {
            return;
        }

        infectedCopy.load(saved);
        infectedCopy.setUUID(Mth.createInsecureUUID(level.random));
        infectedCopy.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), victim.getXRot());
        infectedCopy.setYHeadRot(victim.getYHeadRot());
        infectedCopy.setYBodyRot(victim.yBodyRot);
        infectedCopy.setDeltaMovement(0.0D, 0.12D, 0.0D);
        infectedCopy.removeAllEffects();
        infectedCopy.hurtTime = 0;
        infectedCopy.deathTime = 0;

        if (level.addFreshEntity(infectedCopy)) {
            infectMob(infectedCopy, true);
            spawnInfectionBurst(level, infectedCopy);
        }
    }

    public static void spawnInfectionBurst(ServerLevel level, LivingEntity entity) {
        double cx = entity.getX();
        double cy = entity.getY() + entity.getBbHeight() * 0.5D;
        double cz = entity.getZ();
        double spreadX = Math.max(0.25D, entity.getBbWidth() * 0.45D);
        double spreadY = Math.max(0.25D, entity.getBbHeight() * 0.35D);

        level.sendParticles(PUS_PARTICLE, cx, cy, cz, 16, spreadX, spreadY, spreadX, 0.03D);
        level.sendParticles(SCARLET_PARTICLE, cx, cy, cz, 10, spreadX, spreadY, spreadX, 0.02D);
        level.playSound(null, entity.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 0.85F, 0.75F);
    }
}
