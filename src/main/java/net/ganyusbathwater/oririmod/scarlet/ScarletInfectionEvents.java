package net.ganyusbathwater.oririmod.scarlet;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.effect.ScarletSicknessEffect;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.item.custom.ScarletVialItem;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = OririMod.MOD_ID)
public final class ScarletInfectionEvents {

    private ScarletInfectionEvents() {
    }

    /**
     * Naturally spawned mobs inside any Scarlet biome spawn already Scarlet-infected.
     */
    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (mob.level().isClientSide) {
            return;
        }
        MobSpawnType spawnType = event.getSpawnType();
        if (spawnType != MobSpawnType.NATURAL
                && spawnType != MobSpawnType.CHUNK_GENERATION
                && spawnType != MobSpawnType.PATROL
                && spawnType != MobSpawnType.REINFORCEMENT) {
            return;
        }
        if (!ScarletInfectionManager.canBeScarletVariant(mob)) {
            return;
        }

        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (event.getLevel().getBiome(pos).is(ModTags.Biomes.IS_SCARLET_BIOME)) {
            ScarletInfectionManager.infectMob(mob, false);
        }
    }

    /**
     * Re-applies Scarlet aggression AI when infected mobs load from disk or join a ServerLevel.
     */
    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        if (event.getEntity() instanceof Mob mob && ScarletInfectionManager.isInfected(mob)) {
            ScarletInfectionManager.applyInfectedAI(mob);
        }
    }

    /**
     * Syncs Scarlet infection status to players as soon as they start tracking an infected entity.
     */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer
                && event.getTarget() instanceof LivingEntity living) {
            ScarletInfectionManager.syncToPlayer(living, serverPlayer);
        }
    }

    /**
     * Prevents Scarlet-infected mobs from targeting each other, and keeps them passive toward
     * players wearing the Scarlet Heart vestige (Lv 1+) unless provoked.
     */
    @SubscribeEvent
    public static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity attacker = event.getEntity();
        LivingEntity newTarget = event.getNewAboutToBeSetTarget();
        if (newTarget == null || !ScarletInfectionManager.isInfected(attacker)) {
            return;
        }
        if (ScarletInfectionManager.isInfected(newTarget)) {
            event.setNewAboutToBeSetTarget(null);
            return;
        }
        if (attacker instanceof Mob mob && ScarletInfectionManager.isPacifiedByScarletHeart(mob, newTarget)) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    /**
     * Periodic Brain-AI assist for infected mobs so Villagers, Wardens, Piglins, Goats, etc.
     * honor Scarlet aggression targets and never target other infected mobs.
     */
    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide) {
            return;
        }
        if (entity instanceof Mob mob
                && (mob.tickCount + mob.getId()) % 10 == 0
                && ScarletInfectionManager.isInfected(mob)) {
            ScarletInfectionManager.tickInfectedBrainAssist(mob);
        }
    }

    /**
     * Intercepts right-click with Scarlet Vial BEFORE mob-specific interactions (Villager trading, Horse riding, Wolf sitting).
     */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.SCARLET_VIAL.get())) {
            return;
        }
        if (event.getTarget() instanceof LivingEntity target) {
            InteractionResult result = ScarletVialItem.applyVial(stack, event.getEntity(), target);
            if (result.consumesAction()) {
                event.setCanceled(true);
                event.setCancellationResult(result);
            }
        }
    }

    /**
     * Intercepts right-clicking Scarlet Pus with an empty Glass Bottle BEFORE vanilla BottleItem turns it into water.
     * Consumes the Scarlet Pus source block and 1 Glass Bottle, giving the player a Scarlet Vial.
     */
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.GLASS_BOTTLE)) {
            return;
        }

        Player player = event.getEntity();
        Level level = event.getLevel();
        Vec3 eyePos = player.getEyePosition();
        Vec3 endPos = eyePos.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
        BlockHitResult hit = level.clip(new ClipContext(
                eyePos, endPos, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player
        ));

        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos)) {
            return;
        }

        FluidState fluidState = level.getFluidState(pos);
        if (fluidState.getType() != ModFluids.SCARLET_PUS_SOURCE.get()) {
            return;
        }

        if (!level.isClientSide) {
            // Consume the Scarlet Pus source block
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 0.85F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
            player.awardStat(Stats.ITEM_USED.get(Items.GLASS_BOTTLE));

            ItemStack result = ItemUtils.createFilledResult(
                    stack,
                    player,
                    new ItemStack(ModItems.SCARLET_VIAL.get())
            );
            player.setItemInHand(event.getHand(), result);
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    /**
     * Every attack by a Scarlet-infected mob rolls to inflict Scarlet Sickness:
     * 5% chance on players, 15% chance on mobs.
     * Also handles Scarlet Heart Vestige Lv 2+: 15% chance on player attacks to inflict Scarlet Sickness.
     */
    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getNewDamage() <= 0.0F) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (attacker != null && ScarletInfectionManager.isInfected(attacker)) {
            ScarletInfectionManager.tryInflictScarletSickness(victim);
        }
        if (attacker instanceof Player player
                && victim != player
                && !ScarletInfectionManager.isInfected(victim)
                && net.ganyusbathwater.oririmod.item.custom.vestiges.ScarletHeart.getEquippedLevel(player) >= 2
                && player.getRandom().nextFloat() < 0.15F) {
            ScarletInfectionManager.inflictScarletSickness(victim);
        }
    }

    /**
     * When a non-infected mob afflicted with Scarlet Sickness is killed by a Scarlet-infected mob,
     * spawn an exact Scarlet-infected copy of it at half max health.
     */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(victim instanceof Mob victimMob)) {
            return;
        }
        if (ScarletInfectionManager.isInfected(victimMob)) {
            // 1 in 1000 drop chance for Staff of Sepsis from any Scarlet-infected mob (Abscess Heart uses its own 1 in 20 drop)
            if (!(victimMob instanceof net.ganyusbathwater.oririmod.entity.custom.AbscessHeartEntity)
                    && victimMob.getRandom().nextInt(1000) == 0) {
                net.minecraft.world.item.ItemStack staffStack = new net.minecraft.world.item.ItemStack(ModItems.STAFF_OF_SEPSIS.get());
                net.minecraft.nbt.CompoundTag lvlTag = new net.minecraft.nbt.CompoundTag();
                lvlTag.putInt("oriri_level", 1);
                staffStack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(lvlTag));
                victimMob.spawnAtLocation(staffStack);
            }
            return;
        }
        if (!victimMob.hasEffect(ModEffects.SCARLET_SICKNESS_EFFECT)) {
            return;
        }

        Entity directKiller = event.getSource().getEntity();
        LivingEntity lastHurtBy = victimMob.getLastHurtByMob();
        boolean killedByScarlet = (directKiller != null && ScarletInfectionManager.isInfected(directKiller))
                || (lastHurtBy != null && ScarletInfectionManager.isInfected(lastHurtBy));

        if (killedByScarlet) {
            ScarletInfectionManager.spawnInfectedCopyOnDeath(serverLevel, victimMob);
        }
    }

    /**
     * Scarlet Sickness healing reduction: -5% (Lv1), -10% (Lv2), -15% (Lv3),
     * and full cancel at Lv4 on non-boss/miniboss targets.
     * With Scarlet Heart Vestige Level 3 equipped, this flips into +5% / +10% / +15% bonus healing!
     */
    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        MobEffectInstance sickness = entity.getEffect(ModEffects.SCARLET_SICKNESS_EFFECT);
        if (sickness == null) {
            return;
        }
        int amp = sickness.getAmplifier();
        float magnitude = (float) Math.abs(ScarletSicknessEffect.penaltyForAmplifier(amp));

        if (net.ganyusbathwater.oririmod.item.custom.vestiges.ScarletHeart.getEquippedLevel(entity) >= 3) {
            event.setAmount(event.getAmount() * (1.0F + magnitude));
            return;
        }

        if (amp >= ScarletSicknessEffect.MAX_AMPLIFIER && !ModTags.Entities.isScarletBossOrMiniboss(entity)) {
            event.setCanceled(true);
            return;
        }
        float newAmount = event.getAmount() * Math.max(0.0F, 1.0F - magnitude);
        if (newAmount <= 0.0F) {
            event.setCanceled(true);
        } else {
            event.setAmount(newAmount);
        }
    }

    /**
     * Enforces boss/miniboss Level 3 cap even when Scarlet Sickness is applied via /effect or potions,
     * and syncs Anti-Heal immediately when Level 4 is applied to a non-boss.
     */
    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) {
            return;
        }
        MobEffectInstance added = event.getEffectInstance();
        if (added.getEffect() != ModEffects.SCARLET_SICKNESS_EFFECT) {
            return;
        }

        // Infected mobs cannot carry Scarlet Sickness
        if (ScarletInfectionManager.isInfected(entity)) {
            if (entity.level() instanceof ServerLevel sl) {
                sl.getServer().execute(() -> {
                    if (entity.isAlive() && !entity.isRemoved()) {
                        entity.removeEffect(ModEffects.SCARLET_SICKNESS_EFFECT);
                    }
                });
            }
            return;
        }

        boolean bossOrMiniboss = ModTags.Entities.isScarletBossOrMiniboss(entity);
        if (bossOrMiniboss && added.getAmplifier() > ScarletSicknessEffect.BOSS_MAX_AMPLIFIER) {
            int duration = added.getDuration();
            if (entity.level() instanceof ServerLevel sl) {
                sl.getServer().execute(() -> {
                    if (entity.isAlive() && !entity.isRemoved()) {
                        entity.removeEffect(ModEffects.SCARLET_SICKNESS_EFFECT);
                        entity.addEffect(new MobEffectInstance(
                                ModEffects.SCARLET_SICKNESS_EFFECT,
                                duration,
                                ScarletSicknessEffect.BOSS_MAX_AMPLIFIER,
                                false,
                                true,
                                true
                        ));
                    }
                });
            }
            return;
        }

        if (!bossOrMiniboss && added.getAmplifier() >= ScarletSicknessEffect.MAX_AMPLIFIER) {
            int duration = added.getDuration();
            if (entity.level() instanceof ServerLevel sl) {
                sl.getServer().execute(() -> {
                    if (entity.isAlive() && !entity.isRemoved()
                            && entity.hasEffect(ModEffects.SCARLET_SICKNESS_EFFECT)) {
                        if (net.ganyusbathwater.oririmod.item.custom.vestiges.ScarletHeart.getEquippedLevel(entity) >= 3) {
                            entity.removeEffect(ModEffects.ANTI_HEAL_EFFECT);
                            entity.addEffect(new MobEffectInstance(
                                    net.minecraft.world.effect.MobEffects.REGENERATION,
                                    duration,
                                    0,
                                    false,
                                    true,
                                    true
                            ));
                        } else {
                            entity.addEffect(new MobEffectInstance(
                                    ModEffects.ANTI_HEAL_EFFECT,
                                    duration,
                                    0,
                                    false,
                                    true,
                                    true
                            ));
                        }
                    }
                });
            }
        }
    }

    /**
     * When Scarlet Sickness expires at Level 2+ (amp > 0), step down by 1 tier
     * and restart with 1 minute (1200 ticks).
     */
    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        MobEffectInstance expired = event.getEffectInstance();
        if (expired == null || expired.getEffect() != ModEffects.SCARLET_SICKNESS_EFFECT) {
            return;
        }

        int oldAmp = expired.getAmplifier();
        if (oldAmp <= 0) {
            return;
        }

        int nextAmp = oldAmp - 1;
        // Defer outside LivingEntity.tickEffects() iterator to avoid ConcurrentModificationException
        serverLevel.getServer().execute(() -> {
            if (!entity.isAlive() || entity.isRemoved() || ScarletInfectionManager.isInfected(entity)) {
                return;
            }
            if (oldAmp >= ScarletSicknessEffect.MAX_AMPLIFIER) {
                MobEffectInstance antiHeal = entity.getEffect(ModEffects.ANTI_HEAL_EFFECT);
                if (antiHeal != null && antiHeal.getDuration() <= ScarletSicknessEffect.DURATION_TICKS + 5) {
                    entity.removeEffect(ModEffects.ANTI_HEAL_EFFECT);
                }
            }
            if (!entity.hasEffect(ModEffects.SCARLET_SICKNESS_EFFECT)) {
                entity.addEffect(new MobEffectInstance(
                        ModEffects.SCARLET_SICKNESS_EFFECT,
                        ScarletSicknessEffect.DURATION_TICKS,
                        nextAmp,
                        false,
                        true,
                        true
                ));
            }
        });
    }

    /**
     * If Scarlet Sickness Level 4 is cured/removed (e.g., milk), also clear Scarlet-sourced Anti-Heal.
     */
    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) {
            return;
        }
        if (event.getEffect() == ModEffects.SCARLET_SICKNESS_EFFECT
                && event.getEffectInstance() != null
                && event.getEffectInstance().getAmplifier() >= ScarletSicknessEffect.MAX_AMPLIFIER) {
            MobEffectInstance antiHeal = entity.getEffect(ModEffects.ANTI_HEAL_EFFECT);
            if (antiHeal != null && antiHeal.getDuration() <= ScarletSicknessEffect.DURATION_TICKS + 5) {
                entity.removeEffect(ModEffects.ANTI_HEAL_EFFECT);
            }
        }
    }
}
