package net.ganyusbathwater.oririmod.events;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.config.OririConfig;
import net.ganyusbathwater.oririmod.events.world.WorldEventManager;
import net.ganyusbathwater.oririmod.events.world.WorldEventType;
import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.entity.ai.FleeSilentDepthsGoal;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid = OririMod.MOD_ID)
public class ServerEvents {

    private static final int NIGHT_START = 13000;
    private static final int DAY_START = 23500; // Kurz vor Tag 0

    // Erlaubte Monster, die während einer Sonnenfinsternis spawnen dürfen.
    private static final List<EntityType<? extends Monster>> ECLIPSE_MOBS = List.of(
            EntityType.ZOMBIE,
            EntityType.SKELETON,
            EntityType.SPIDER,
            EntityType.CREEPER,
            EntityType.ENDERMAN);

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide())
            return;

        int playerMax = ModManaUtil.getMaxMana(player);
        if (ModManaUtil.getMana(player) > playerMax) {
            ModManaUtil.setMana(player, playerMax);
        }

        ModManaUtil.tick(player);

        // ── Cold Aura Defrost System ──
        net.minecraft.world.effect.MobEffectInstance coldAura = player.getEffect(ModEffects.COLD_AURA_EFFECT);
        if (coldAura != null) {
            long lastBlizz = player.getPersistentData().getLong("LastBlizzardTick");
            long gameTime = player.level().getGameTime();

            // Check block light at feet and head
            int blockLightFeet = player.level().getBrightness(net.minecraft.world.level.LightLayer.BLOCK,
                    player.blockPosition());
            int blockLightHead = player.level().getBrightness(net.minecraft.world.level.LightLayer.BLOCK,
                    player.blockPosition().above());
            int maxBlockLight = Math.max(blockLightFeet, blockLightHead);
            boolean nearHeat = maxBlockLight >= 8 || player.isOnFire();

            // Defrost if safely outside blizzard exposure OR if standing near a heat
            // source!
            boolean canDefrost = (gameTime - lastBlizz > 5) || nearHeat;

            if (canDefrost) {
                int currentAmp = coldAura.getAmplifier();
                int defrostProgress = player.getPersistentData().getInt("ColdAuraDefrostProg");

                // Fast thaw near heat: ~25 ticks (1.25s) per amplifier. Natural thaw: ~80 ticks
                // (4s).
                defrostProgress += nearHeat ? 8 : 2;

                if (nearHeat && player.level() instanceof net.minecraft.server.level.ServerLevel sl
                        && player.tickCount % 6 == 0) {
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                            player.getX(), player.getY() + 0.8, player.getZ(),
                            1, 0.15, 0.25, 0.15, 0.01);
                }

                if (defrostProgress >= 200) {
                    player.getPersistentData().putInt("ColdAuraDefrostProg", 0);
                    player.getPersistentData().putInt("ColdAuraExposureTicks", 0);
                    player.removeEffect(ModEffects.COLD_AURA_EFFECT);
                    if (currentAmp > 0) {
                        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                ModEffects.COLD_AURA_EFFECT, 200, currentAmp - 1, false, true, true));
                    }
                } else {
                    player.getPersistentData().putInt("ColdAuraDefrostProg", defrostProgress);
                }
                return;
            } else {
                player.getPersistentData().putInt("ColdAuraDefrostProg", 0);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            net.ganyusbathwater.oririmod.item.custom.ArcanaItem.syncMasteryFromAdvancements(sp);
            net.ganyusbathwater.oririmod.dungeon.data.StarWishManager.reapplyAllWishes(sp);
            net.ganyusbathwater.oririmod.item.custom.consumable.PermanentConsumableManager.reapplyAndSync(sp);
            ModManaUtil.syncToClient(sp);
            // Send current world event state to the player who just logged in
            NetworkHandler.sendWorldEventToPlayer(sp, WorldEventManager.getActiveEvent(sp.level()),
                    WorldEventManager.getTicksRemaining(sp.level()), WorldEventManager.getEventDuration(sp.level()));
            ServerLevel overworld = sp.server.overworld();
            if (overworld != null) {
                net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterManager ndm = net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterManager
                        .get(overworld);
                if (net.ganyusbathwater.oririmod.events.disaster.DisasterSafetyUtil
                        .isDisasterDimension(sp.level().dimension())) {
                    NetworkHandler.sendNaturalDisasterToPlayer(sp, ndm.getActiveType(), ndm.getTicksRemaining(),
                            ndm.getDuration());
                } else {
                    NetworkHandler.sendNaturalDisasterToPlayer(sp,
                            net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterType.NONE, 0, 0);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        ModManaUtil.copyPersistentManaData(event.getOriginal(), event.getEntity());
        net.ganyusbathwater.oririmod.item.custom.consumable.PermanentConsumableManager.copyPersistentData(
                event.getOriginal(), event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            net.ganyusbathwater.oririmod.item.custom.ArcanaItem.syncMasteryFromAdvancements(sp);
            net.ganyusbathwater.oririmod.dungeon.data.StarWishManager.reapplyAllWishes(sp);
            net.ganyusbathwater.oririmod.item.custom.consumable.PermanentConsumableManager.reapplyAndSync(sp);
            if (!event.isEndConquered()) {
                sp.setHealth(sp.getMaxHealth());
            }
            ModManaUtil.syncToClient(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            net.ganyusbathwater.oririmod.item.custom.ArcanaItem.syncMasteryFromAdvancements(sp);
            net.ganyusbathwater.oririmod.dungeon.data.StarWishManager.reapplyAllWishes(sp);
            net.ganyusbathwater.oririmod.item.custom.consumable.PermanentConsumableManager.reapplyAndSync(sp);
            ModManaUtil.syncToClient(sp);
            // Sync world event state to clear/update client state for the new dimension
            NetworkHandler.sendWorldEventToPlayer(sp, WorldEventManager.getActiveEvent(sp.level()),
                    WorldEventManager.getTicksRemaining(sp.level()), WorldEventManager.getEventDuration(sp.level()));
            ServerLevel overworld = sp.server.overworld();
            if (overworld != null) {
                net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterManager ndm = net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterManager
                        .get(overworld);
                if (net.ganyusbathwater.oririmod.events.disaster.DisasterSafetyUtil
                        .isDisasterDimension(sp.level().dimension())) {
                    NetworkHandler.sendNaturalDisasterToPlayer(sp, ndm.getActiveType(), ndm.getTicksRemaining(),
                            ndm.getDuration());
                } else {
                    NetworkHandler.sendNaturalDisasterToPlayer(sp,
                            net.ganyusbathwater.oririmod.events.disaster.NaturalDisasterType.NONE, 0, 0);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onAdvancementEarn(
            net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            net.minecraft.resources.ResourceLocation id = event.getAdvancement().id();
            if (OririMod.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith("arcana/")) {
                net.ganyusbathwater.oririmod.item.custom.ArcanaItem.checkAndGrantMastery(sp, true);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null)
            return;

        WorldEventManager manager = WorldEventManager.get(level);
        WorldEventManager.tick(level);

        long timeOfDay = level.getDayTime() % 24000;

        // Trigger für Nacht-Events (Blood Moon, Green Moon)
        if (timeOfDay == NIGHT_START) {
            if (level.random.nextFloat() < OririConfig.COMMON.worldEvents.nightEventChance.get()) {
                int duration = OririConfig.COMMON.worldEvents.nightEventDuration.get();
                if (level.random.nextBoolean()) {
                    manager.startEvent(WorldEventType.BLOOD_MOON, duration, level);
                } else {
                    manager.startEvent(WorldEventType.GREEN_MOON, duration, level);
                }
            }
        }

        // Trigger für Tag-Events (Eclipse)
        if (timeOfDay == DAY_START) {
            if (level.random.nextFloat() < OririConfig.COMMON.worldEvents.eclipseChance.get()) {
                int duration = OririConfig.COMMON.worldEvents.eclipseDuration.get();
                manager.startEvent(WorldEventType.ECLIPSE, duration, level);
            }
        }
        if (WorldEventManager.isEventActive(level, WorldEventType.ECLIPSE)) {
            // alle 20 Ticks prüfen, geringe Chance pro Spieler
            if (level.getGameTime() % 20L == 0L) {
                for (ServerPlayer sp : level.players()) {
                    // Chance pro Spieler, anpassen nach Bedarf / Config
                    if (level.random.nextFloat() < 0.02F) {
                        EntityType<? extends Monster> chosen = ECLIPSE_MOBS
                                .get(level.random.nextInt(ECLIPSE_MOBS.size()));
                        Monster mob = (Monster) chosen.create(level);
                        if (mob != null) {
                            double px = sp.getX() + (level.random.nextDouble() - 0.5) * 16.0;
                            double pz = sp.getZ() + (level.random.nextDouble() - 0.5) * 16.0;
                            int py = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(px),
                                    (int) Math.floor(pz));
                            mob.moveTo(px, py, pz, level.random.nextFloat() * 360.0F, 0.0F);
                            level.addFreshEntity(mob);
                        }
                    }
                }
            }
        }
    }

    // Effekt: Erhöhte Spawnrate für Blutmond & Infused Enemies
    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Level level = event.getLevel().getLevel();
        if (level instanceof ServerLevel serverLevel && event.getEntity() instanceof Monster monster) {
            if (WorldEventManager.isEventActive(level, WorldEventType.BLOOD_MOON)) {
                // 25% Chance für einen "Infused" Gegner mit erhöhten Werten
                if (serverLevel.random.nextFloat() < 0.25F) {
                    monster.setCustomName(
                            net.minecraft.network.chat.Component.literal("Infused " + monster.getName().getString()));
                    monster.setCustomNameVisible(true);

                    var maxHealth = monster
                            .getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                    if (maxHealth != null)
                        maxHealth.setBaseValue(maxHealth.getBaseValue() * 2.0);

                    var attackDamage = monster
                            .getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (attackDamage != null)
                        attackDamage.setBaseValue(attackDamage.getBaseValue() * 1.5);

                    var speed = monster
                            .getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                    if (speed != null)
                        speed.setBaseValue(speed.getBaseValue() * 1.2);

                    monster.setHealth(monster.getMaxHealth());
                } else if (serverLevel.random.nextFloat() < 0.5F) {
                    // Verdoppelt die Chance, indem ein zweites Monster mit 50% Wahrscheinlichkeit
                    // gespawnt wird
                    Monster extraMonster = (Monster) monster.getType().create(serverLevel);
                    if (extraMonster != null) {
                        extraMonster.copyPosition(monster);
                        serverLevel.addFreshEntity(extraMonster);
                    }
                }
            }
        }
    }

    // Effekt: Erhöhter Schaden bei Sonnenfinsternis
    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        Entity sourceEntity = event.getSource().getEntity();
        if (sourceEntity instanceof Monster && sourceEntity.level() instanceof ServerLevel serverLevel) {
            if (WorldEventManager.isEventActive(serverLevel, WorldEventType.ECLIPSE)) {
                event.setNewDamage(event.getOriginalDamage() * 1.25F);
            }
        }

        // Issue #13: Boost EvokerFangs damage by +2 hearts (4.0f) if owned by Blizza
        if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.EvokerFangs fangs) {
            LivingEntity owner = fangs.getOwner();
            if (owner != null) {
                if (owner instanceof net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity) {
                    event.setNewDamage(event.getNewDamage() + 4.0f);
                }
            }
        }

        // Reduce Meteor damage to prevent it from one-shotting bosses while keeping the
        // huge explosion crater
        if (event.getSource().getDirectEntity() instanceof net.ganyusbathwater.oririmod.entity.MeteorEntity) {
            // Cap damage to 20 (10 hearts) and heavily reduce the base multiplier.
            event.setNewDamage(Math.min(event.getNewDamage() * 0.15f, 20.0f));
        }

        // Molten Armor Counter-attack
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player target
                && sourceEntity instanceof net.minecraft.world.entity.LivingEntity attacker) {
            if (!target.level().isClientSide() && target.getInventory().getArmor(0)
                    .getItem() instanceof net.ganyusbathwater.oririmod.item.custom.ModArmorItem armorItem) {
                if (armorItem.hasPlayerCorrectArmorOn(
                        net.ganyusbathwater.oririmod.item.custom.ModArmorMaterials.MOLTEN_ARMOR_MATERIAL, target)) {
                    attacker.igniteForSeconds(5.0f);
                }
            }
        }

        // Global Boss Swarm Punish Damage Multiplier
        if (event.getSource().getEntity() instanceof net.ganyusbathwater.oririmod.entity.custom.IOririBoss) {
            if (event.getEntity().getPersistentData().getBoolean("OririSummoned")) {
                event.setNewDamage(event.getNewDamage() * 2.0f);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof Player player
                && event.getSource().getDirectEntity() == player
                && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                && !player.level().isClientSide()) {
            ItemStack mainHand = player.getMainHandItem();
            if (mainHand.getItem() instanceof net.ganyusbathwater.oririmod.item.custom.JadeOathItem) {
                net.ganyusbathwater.oririmod.item.custom.JadeOathItem.registerHit(mainHand, player);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        Entity sourceEntity = event.getSource().getEntity();
        if (sourceEntity instanceof net.ganyusbathwater.oririmod.entity.custom.SilentNereidEntity nereid
                && nereid.isAlive()) {
            nereid.heal(nereid.getMaxHealth() * 0.5F);
            if (nereid.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                        nereid.getX(), nereid.getY() + 1.0D, nereid.getZ(), 6, 0.3D, 0.3D, 0.3D, 0.05D);
            }
        }
        if (sourceEntity instanceof net.minecraft.world.entity.player.Player player && !player.level().isClientSide()
                && event.getSource().getDirectEntity() == player) {
            net.minecraft.world.item.ItemStack weapon = player.getMainHandItem();
            if (weapon.getItem() instanceof net.ganyusbathwater.oririmod.item.custom.SolsEmbraceItem) {
                net.minecraft.world.entity.LivingEntity target = event.getEntity();
                net.minecraft.world.level.Level level = target.level();

                if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    // Visual explosion
                    serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                            target.getX(), target.getY() + target.getBbHeight() / 2.0, target.getZ(),
                            1, 0, 0, 0, 0);
                    level.playSound(null, target.getX(), target.getY(), target.getZ(),
                            net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                            net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
                }

                // AOE Damage
                java.util.List<net.minecraft.world.entity.LivingEntity> nearbyEntities = level.getEntitiesOfClass(
                        net.minecraft.world.entity.LivingEntity.class,
                        target.getBoundingBox().inflate(4.0D));

                for (net.minecraft.world.entity.LivingEntity e : nearbyEntities) {
                    if (e == target || e == player)
                        continue;

                    // Damage if aggressive or neutral in combat
                    boolean isHostile = e instanceof net.minecraft.world.entity.monster.Enemy;
                    boolean inCombat = e.getLastHurtByMob() != null;
                    if (e instanceof net.minecraft.world.entity.Mob mob) {
                        if (mob.getTarget() != null)
                            inCombat = true;
                    }

                    if (isHostile || inCombat) {
                        e.hurt(level.damageSources().explosion(target, player), 10.0F);
                        e.setRemainingFireTicks(100);
                    }
                }
            }
        }

        // Sepsis Armor full-set bonus: grant a random combat-helpful positive effect on
        // kill (10s, Level I)
        if (sourceEntity instanceof net.minecraft.world.entity.player.Player killer
                && !killer.level().isClientSide()
                && event.getEntity() != killer
                && net.ganyusbathwater.oririmod.item.custom.ModArmorItem.hasFullArmorSet(
                        killer, net.ganyusbathwater.oririmod.item.custom.ModArmorMaterials.SEPSIS_ARMOR_MATERIAL)) {
            java.util.List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> pool = java.util.List.of(
                    net.minecraft.world.effect.MobEffects.DAMAGE_BOOST,
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,
                    net.minecraft.world.effect.MobEffects.DIG_SPEED,
                    net.minecraft.world.effect.MobEffects.REGENERATION,
                    net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,
                    net.minecraft.world.effect.MobEffects.ABSORPTION,
                    net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,
                    net.minecraft.world.effect.MobEffects.JUMP);
            java.util.List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> inactive = new java.util.ArrayList<>();
            for (var effectHolder : pool) {
                if (!killer.hasEffect(effectHolder)) {
                    inactive.add(effectHolder);
                }
            }
            java.util.List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> candidates = inactive
                    .isEmpty()
                            ? pool
                            : inactive;
            var chosen = candidates.get(killer.getRandom().nextInt(candidates.size()));
            killer.addEffect(new net.minecraft.world.effect.MobEffectInstance(chosen, 200, 0, false, true));
        }

        // Soul Tithe: If a player dies, heal nearby bosses
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player deadPlayer
                && !deadPlayer.level().isClientSide()) {
            net.minecraft.world.level.Level level = deadPlayer.level();
            java.util.List<net.minecraft.world.entity.LivingEntity> entities = level.getEntitiesOfClass(
                    net.minecraft.world.entity.LivingEntity.class,
                    deadPlayer.getBoundingBox().inflate(64.0D));
            for (net.minecraft.world.entity.LivingEntity e : entities) {
                if (e instanceof net.ganyusbathwater.oririmod.entity.custom.IOririBoss boss) {
                    boss.healFromSoulTithe();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(
            net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (net.ganyusbathwater.oririmod.util.ModTags.Entities.isMachine(event.getEntity())) {
            var effect = event.getEffectInstance().getEffect().value();
            if (effect.getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) {
                event.setResult(
                        net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        }
        // Dragon Iron Armor full-set bonus: Anti-Heal immunity
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player player
                && event.getEffectInstance().getEffect().equals(ModEffects.ANTI_HEAL_EFFECT)
                && net.ganyusbathwater.oririmod.item.custom.ModArmorItem.hasFullArmorSet(
                        player,
                        net.ganyusbathwater.oririmod.item.custom.ModArmorMaterials.DRAGON_IRON_ARMOR_MATERIAL)) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(
            net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.EvokerFangs fangs) {
            LivingEntity owner = fangs.getOwner();
            if (owner != null) {
                boolean isOwnerNoxus = owner.getType()
                        .is(net.ganyusbathwater.oririmod.entity.custom.NoxusKnightEntity.NOXUS_MOBS)
                        || owner.getPersistentData().getBoolean("IsNoxusMob");
                Entity target = event.getEntity();
                if (isOwnerNoxus
                        && (target.getType().is(net.ganyusbathwater.oririmod.entity.custom.NoxusKnightEntity.NOXUS_MOBS)
                                || target.getPersistentData().getBoolean("IsNoxusMob") || target == owner)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();

        // Arbiter Crossbow: Bypass invulnerability frames so all 3 or 5 arrows deal
        // damage
        if (projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
            net.minecraft.world.item.ItemStack weapon = null;
            try {
                weapon = arrow.getWeaponItem();
            } catch (Throwable t) {
            }
            if (weapon == null && arrow.getOwner() instanceof LivingEntity le) {
                weapon = le.getMainHandItem();
            }
            if (weapon != null && weapon.is(net.ganyusbathwater.oririmod.item.ModItems.ARBITER_CROSSBOW.get())) {
                if (event.getRayTraceResult() instanceof EntityHitResult entityHit) {
                    Entity hitEntity = entityHit.getEntity();
                    if (hitEntity != null) {
                        hitEntity.invulnerableTime = 0;
                    }
                }
            }
        }

        // Oraphim Bow Whirlwind Ability (Only for fully charged shots)
        if (!projectile.level().isClientSide()
                && projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
            net.minecraft.world.item.ItemStack weapon = null;
            try {
                weapon = arrow.getWeaponItem();
            } catch (Throwable t) {
                // Ignore, weapon item might not be accessible
            }
            if (weapon != null && weapon.is(net.ganyusbathwater.oririmod.item.ModItems.ORAPHIM_BOW.get())
                    && arrow.isCritArrow()) {
                net.minecraft.world.level.Level level = arrow.level();
                net.minecraft.world.phys.Vec3 epicenter = arrow.position();

                int weaponLevel = 1;
                if (weapon.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) {
                    net.minecraft.nbt.CompoundTag tag = weapon
                            .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
                    if (tag.contains("oriri_level"))
                        weaponLevel = tag.getInt("oriri_level");
                }

                double effectRadius = weaponLevel >= 2 ? 7.5 : 5.0;
                double maxPullForce = weaponLevel >= 3 ? 9.0 : 6.0;

                // Spawn visually stunning server-sided math-based vortex particles
                if (level instanceof ServerLevel serverLevel) {
                    int particleCount = weaponLevel >= 2 ? 60 : 40;
                    for (int i = 0; i < particleCount; i++) {
                        double theta = serverLevel.random.nextDouble() * 2 * Math.PI;
                        double radius = serverLevel.random.nextDouble() * effectRadius; // visual radius
                        double pX = epicenter.x + radius * Math.cos(theta);
                        double pY = epicenter.y + serverLevel.random.nextDouble() * 2.0;
                        double pZ = epicenter.z + radius * Math.sin(theta);

                        // Calculate swirl velocity
                        double vX = -Math.sin(theta) * 0.5 + (epicenter.x - pX) * 0.1;
                        double vY = 0.1;
                        double vZ = Math.cos(theta) * 0.5 + (epicenter.z - pZ) * 0.1;

                        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, pX, pY, pZ, 0, vX,
                                vY, vZ, 1.0);
                        if (i % 4 == 0) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, pX, pY,
                                    pZ, 1, 0, 0, 0, 0);
                        }
                    }
                    serverLevel.playSound(null, epicenter.x, epicenter.y, epicenter.z,
                            net.minecraft.sounds.SoundEvents.WITHER_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS,
                            0.5f, 1.5f);
                }

                // Entity Suction
                java.util.List<Entity> entities = level.getEntities(arrow,
                        arrow.getBoundingBox().inflate(effectRadius));
                for (Entity entity : entities) {
                    if (entity instanceof LivingEntity living && entity != arrow.getOwner()) {
                        double distSq = epicenter.distanceToSqr(living.position());
                        if (distSq <= (effectRadius * effectRadius)) {
                            double dist = Math.sqrt(distSq);
                            double pullStrength = 1.0 - (dist / effectRadius);
                            pullStrength = Math.pow(pullStrength, 1.5);
                            double kbResist = living.getAttributeValue(
                                    net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
                            double actualPull = pullStrength * maxPullForce * (1.0 - kbResist);

                            if (actualPull > 0) {
                                net.minecraft.world.phys.Vec3 dir = epicenter.subtract(living.position()).normalize();
                                // Add a slight upward lift (0.3) so ground friction doesn't immediately cancel
                                // the pull
                                net.minecraft.world.phys.Vec3 pullVelocity = dir.scale(actualPull).add(0, 0.3, 0);
                                living.setDeltaMovement(living.getDeltaMovement().add(pullVelocity));
                                living.hasImpulse = true;
                                if (living instanceof Player player) {
                                    living.hurtMarked = true;
                                }
                            }
                        }
                    }
                }
            }
        }

        if (event.getRayTraceResult() instanceof EntityHitResult entityHit) {
            Entity hitEntity = entityHit.getEntity();

            if (hitEntity instanceof LivingEntity blocker && blocker.isBlocking()) {
                ItemStack useItem = blocker.getUseItem();
                if (useItem.is(net.ganyusbathwater.oririmod.item.ModItems.JADE_SHIELD.get())
                        && hasPaladinEnchantment(useItem, blocker.level())
                        && isReflectableProjectile(projectile)) {
                    OririMod.LOGGER.debug("Jade Shield (Paladin) reflected projectile: {}", event.getProjectile());

                    if (blocker.level().isClientSide())
                        return;

                    Vec3 currentVelocity = projectile.getDeltaMovement();
                    double speed = Math.max(currentVelocity.length(), 1.0) * 1.5;

                    Entity shooter = projectile.getOwner();
                    Vec3 dir;

                    if (shooter != null) {
                        dir = shooter.position().add(0, shooter.getEyeHeight() / 2.0, 0)
                                .subtract(projectile.position()).normalize();
                        OririMod.LOGGER.debug("Shield reflecting back to shooter: {}", shooter);
                    } else {
                        dir = blocker.getLookAngle();
                        OririMod.LOGGER.debug("Shield reflecting forward (no shooter found)");
                    }

                    projectile.shoot(dir.x, dir.y, dir.z, (float) speed, 0.1f);
                    projectile.setDeltaMovement(dir.scale(speed));
                    projectile.hasImpulse = true;

                    if (projectile instanceof AbstractHurtingProjectile hurting) {
                        try {
                            java.lang.reflect.Method m = AbstractHurtingProjectile.class
                                    .getDeclaredMethod("assignDirectionalMovement", Vec3.class, double.class);
                            m.setAccessible(true);
                            m.invoke(hurting, dir.scale(0.1), Math.min(speed, 5.0));
                            OririMod.LOGGER.debug("Updated fireball directional movement via reflection");
                        } catch (Exception e) {
                            OririMod.LOGGER.error("Failed to update fireball directional movement", e);
                        }
                    }

                    projectile.setOwner(blocker);

                    // 3x durability cost for reflecting projectiles
                    net.minecraft.world.entity.EquipmentSlot slot = blocker
                            .getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                                    ? net.minecraft.world.entity.EquipmentSlot.MAINHAND
                                    : net.minecraft.world.entity.EquipmentSlot.OFFHAND;
                    useItem.hurtAndBreak(3, blocker, slot);

                    blocker.level().playSound(null, blocker.blockPosition(), SoundEvents.ANVIL_PLACE,
                            SoundSource.PLAYERS, 0.5f, 2.0f);

                    event.setCanceled(true);
                    OririMod.LOGGER.debug("ProjectileImpactEvent canceled for reflection");
                }
            }
        }
    }

    private static boolean hasPaladinEnchantment(ItemStack stack, Level level) {
        if (stack.isEmpty())
            return false;
        var opt = level.registryAccess()
                .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .get(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.PALADIN);
        return opt.isPresent() && stack.getEnchantmentLevel(opt.get()) > 0;
    }

    private static boolean isReflectableProjectile(Projectile projectile) {
        return !(projectile instanceof net.ganyusbathwater.oririmod.entity.MeteorEntity
                || projectile instanceof net.ganyusbathwater.oririmod.entity.SwordProjectileEntity);
    }

    @SubscribeEvent
    public static void onShieldBlock(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        // Check direct melee attacker so scythes (including sweeping hits) bypass
        // shields cleanly
        net.minecraft.world.entity.Entity attackerEntity = event.getDamageSource().getDirectEntity();
        if (attackerEntity == null) {
            attackerEntity = event.getDamageSource().getEntity();
        }
        if (attackerEntity instanceof LivingEntity attacker
                && (event.getDamageSource().getDirectEntity() == null
                        || event.getDamageSource().getDirectEntity() == attacker)
                && attacker.getMainHandItem()
                        .getItem() instanceof net.ganyusbathwater.oririmod.item.custom.CustomScytheItem) {
            // NeoForge 1.21.1 LivingEntity.hurt checks event.getBlocked(), not
            // event.isCanceled()
            event.setBlocked(false);
            event.setBlockedDamage(0.0F);
            return;
        }

        LivingEntity blocker = event.getEntity();
        ItemStack shieldStack = blocker.getUseItem();
        boolean hasPaladin = hasPaladinEnchantment(shieldStack, blocker.level());

        // Boss attacks: only weak direct melee attacks can be blocked, and only with
        // Paladin (at 3x durability cost)
        net.minecraft.world.entity.Entity sourceOwner = event.getDamageSource().getEntity();
        boolean isBossAttack = (attackerEntity instanceof net.ganyusbathwater.oririmod.entity.custom.IOririBoss
                || sourceOwner instanceof net.ganyusbathwater.oririmod.entity.custom.IOririBoss
                || (attackerEntity != null
                        && attackerEntity.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES))
                || (sourceOwner != null
                        && sourceOwner.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)));

        if (isBossAttack) {
            boolean isWeakMelee = event.getDamageSource().isDirect() && event.getOriginalBlockedDamage() <= 14.0F;
            if (isWeakMelee && hasPaladin) {
                event.setBlocked(true);
                event.setShieldDamage(Math.max(1.0F, event.shieldDamage()) * 3.0F);
            } else {
                event.setBlocked(false);
                event.setBlockedDamage(0.0F);
            }
            return;
        }

        if (hasPaladin && event.getDamageSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) {
            event.setShieldDamage(Math.max(1.0F, event.shieldDamage()) * 3.0F);
        }
    }

    @SubscribeEvent
    public static void onArrowJoinLevel(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
            Entity shooter = arrow.getOwner();
            if (shooter instanceof LivingEntity livingShooter) {
                net.minecraft.world.item.ItemStack weapon = null;
                try {
                    weapon = arrow.getWeaponItem();
                } catch (Throwable t) {
                    weapon = livingShooter.getMainHandItem();
                }

                boolean isArcus = (weapon != null
                        && weapon.is(net.ganyusbathwater.oririmod.item.ModItems.ARCUS_LUCIS.get())) ||
                        livingShooter.getOffhandItem().is(net.ganyusbathwater.oririmod.item.ModItems.ARCUS_LUCIS.get());

                if (isArcus) {
                    if (arrow.getClass() == net.minecraft.world.entity.projectile.Arrow.class) {
                        event.setCanceled(true);
                        net.minecraft.world.entity.projectile.SpectralArrow spectral = new net.minecraft.world.entity.projectile.SpectralArrow(
                                arrow.level(),
                                livingShooter,
                                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SPECTRAL_ARROW),
                                weapon);
                        spectral.copyPosition(arrow);
                        spectral.setDeltaMovement(arrow.getDeltaMovement());
                        spectral.setYRot(arrow.getYRot());
                        spectral.setXRot(arrow.getXRot());
                        spectral.getPersistentData().putBoolean("ArcusLucisHoming", true);
                        arrow.level().addFreshEntity(spectral);
                        return;
                    }
                    arrow.getPersistentData().putBoolean("ArcusLucisHoming", true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onBossJoinLevel(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob
                && event.getEntity() instanceof net.ganyusbathwater.oririmod.entity.custom.IOririBoss) {
            if (!mob.level().isClientSide) {
                // Global Swarm Punish AoE (Runs concurrently without interrupting standard
                // movement)
                mob.goalSelector.addGoal(2, new net.ganyusbathwater.oririmod.entity.ai.BossSwarmPunishGoal(mob));

                // Multitasking: Target summons/random monsters (Priority 3, lower than players)
                mob.targetSelector.addGoal(3,
                        new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(mob,
                                LivingEntity.class, 0, true, false,
                                (target) -> {
                                    return false && target instanceof Monster
                                            && !target.getType().is(
                                                    net.ganyusbathwater.oririmod.entity.custom.NoxusKnightEntity.NOXUS_MOBS)
                                            && !target.getPersistentData().getBoolean("IsNoxusMob");
                                }));
            }
        }
    }

    @SubscribeEvent
    public static void onArrowTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow
                && !arrow.level().isClientSide) {
            if (arrow.getPersistentData().getBoolean("ArcusLucisHoming")) {
                if (arrow.getDeltaMovement().lengthSqr() < 0.05)
                    return; // Stop homing if it has stopped moving (e.g., stuck in ground)

                // Homing Logic
                net.minecraft.world.phys.AABB scanBox = arrow.getBoundingBox().inflate(15.0D);
                java.util.List<LivingEntity> entities = arrow.level().getEntitiesOfClass(LivingEntity.class, scanBox,
                        e -> {
                            if (e == arrow.getOwner() || !e.isAlive()
                                    || e instanceof net.minecraft.world.entity.animal.Animal)
                                return false;
                            if (e instanceof net.minecraft.world.entity.player.Player p
                                    && (p.isCreative() || p.isSpectator()))
                                return false;
                            return true;
                        });

                LivingEntity bestTarget = null;
                double bestScore = Double.MAX_VALUE;
                net.minecraft.world.phys.Vec3 arrowPos = arrow.position();
                net.minecraft.world.phys.Vec3 currentDir = arrow.getDeltaMovement().normalize();

                for (LivingEntity e : entities) {
                    net.minecraft.world.phys.Vec3 targetCenter = e.getBoundingBox().getCenter();
                    net.minecraft.world.phys.Vec3 dirToTarget = targetCenter.subtract(arrowPos).normalize();
                    double dotProduct = currentDir.dot(dirToTarget);

                    // Only target entities roughly in front of the arrow (dot > 0.4 means within
                    // ~66 degrees)
                    if (dotProduct > 0.4) {
                        // Check Line of Sight
                        net.minecraft.world.level.ClipContext context = new net.minecraft.world.level.ClipContext(
                                arrowPos, targetCenter, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                net.minecraft.world.level.ClipContext.Fluid.NONE, arrow);
                        net.minecraft.world.phys.HitResult hitResult = arrow.level().clip(context);

                        if (hitResult.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                            double dist = arrow.distanceToSqr(e);
                            // Score based on distance and how directly we are aiming at it
                            double score = dist / dotProduct;
                            if (score < bestScore) {
                                bestScore = score;
                                bestTarget = e;
                            }
                        }
                    }
                }

                if (bestTarget != null) {
                    net.minecraft.world.phys.Vec3 targetPos = bestTarget.getBoundingBox().getCenter();
                    net.minecraft.world.phys.Vec3 desiredDir = targetPos.subtract(arrowPos).normalize();

                    // Interpolate towards target (0.2 is turning speed)
                    net.minecraft.world.phys.Vec3 newDir = currentDir.scale(0.8).add(desiredDir.scale(0.2)).normalize();
                    double speed = arrow.getDeltaMovement().length();
                    if (speed < 0.1)
                        speed = 1.0;

                    arrow.setDeltaMovement(newDir.scale(speed));

                    // Update rotation for the client
                    double horizDist = newDir.horizontalDistance();
                    arrow.setYRot((float) (net.minecraft.util.Mth.atan2(newDir.x, newDir.z)
                            * (double) (180F / (float) Math.PI)));
                    arrow.setXRot((float) (net.minecraft.util.Mth.atan2(newDir.y, horizDist)
                            * (double) (180F / (float) Math.PI)));
                    arrow.yRotO = arrow.getYRot();
                    arrow.xRotO = arrow.getXRot();

                    // Force velocity sync to client to prevent visual rubberbanding!
                    arrow.hasImpulse = true;

                    // Spawn particles trail
                    if (arrow.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                                arrow.getX(), arrow.getY(), arrow.getZ(), 1, 0.0, 0.0, 0.0, 0.01);
                    }
                }
            }
        }
    }

    @SubscribeEvent

    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Monster monster))
            return;
        if (!(monster.level() instanceof ServerLevel))
            return;
        if (!WorldEventManager.isEventActive(monster.level(), WorldEventType.ECLIPSE))
            return;

        // Sonnenbrand verhindern
        if (monster.isOnFire()) {
            monster.clearFire();
        }
    }

    /**
     * Blocks all healing when the entity has the Anti-Heal effect.
     * Works for both players and mobs.
     */
    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();

        // Check if the entity has the Anti-Heal effect (Dragon Iron full set grants
        // immunity)
        if (entity.hasEffect(ModEffects.ANTI_HEAL_EFFECT)) {
            if (entity instanceof net.minecraft.world.entity.player.Player player
                    && net.ganyusbathwater.oririmod.item.custom.ModArmorItem.hasFullArmorSet(
                            player,
                            net.ganyusbathwater.oririmod.item.custom.ModArmorMaterials.DRAGON_IRON_ARMOR_MATERIAL)) {
                return;
            }
            // Cancel the healing event completely
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExperienceDrop(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (event.getEntity() != null && event.getEntity().getTags().contains("oriri_infinite_spawn")) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        ServerLevel level = (ServerLevel) entity.level();

        if (entity == null)
            return;
        if (entity.level().isClientSide())
            return;
        if (!(entity.level() instanceof ServerLevel))
            return;

        if (entity.getTags().contains("oriri_infinite_spawn")) {
            event.setCanceled(true);
            return;
        }

        // ----- Pet Revival Mechanism -----
        if (entity instanceof net.minecraft.world.entity.TamableAnimal pet) {
            if (pet.isTame() && pet.hasCustomName()) {
                ItemStack dogTag = new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.DOG_TAG.get());
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                pet.saveWithoutId(tag);

                // Save the exact entity type ID so we can recreate it later
                net.minecraft.resources.ResourceLocation entityId = net.minecraft.world.entity.EntityType
                        .getKey(pet.getType());
                tag.putString("RevivalEntityType", entityId.toString());

                tag.remove("active_effects"); // Clear mob effects so they don't persist on revival
                dogTag.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(tag));
                dogTag.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, pet.getCustomName());

                net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(
                        pet.level(), pet.getX(), pet.getY(), pet.getZ(), dogTag);
                event.getDrops().add(drop);
            }
        }
        // -----------------------------

        // ----- Arbiter Crossbow Mechanism -----
        if (entity instanceof net.minecraft.world.entity.monster.Monster) {
            net.minecraft.world.item.ItemStack weapon = null;
            LivingEntity attacker = null;

            if (event.getSource()
                    .getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                attacker = arrow.getOwner() instanceof LivingEntity ? (LivingEntity) arrow.getOwner() : null;
                try {
                    weapon = arrow.getWeaponItem();
                } catch (Throwable t) {
                }
            } else if (event.getSource().getDirectEntity() instanceof LivingEntity directAttacker) {
                attacker = directAttacker;
            }

            if (attacker != null && (weapon == null || weapon.isEmpty())) {
                weapon = attacker.getMainHandItem();
                if (weapon == null || weapon.isEmpty()
                        || !weapon.is(net.ganyusbathwater.oririmod.item.ModItems.ARBITER_CROSSBOW.get())) {
                    weapon = attacker.getOffhandItem();
                }
            }

            if (weapon != null && weapon.is(net.ganyusbathwater.oririmod.item.ModItems.ARBITER_CROSSBOW.get())) {
                net.ganyusbathwater.oririmod.OririMod.LOGGER.debug("Arbiter Crossbow loot roll triggered on {}",
                        entity.getName().getString());
                double luck = attacker != null
                        ? attacker.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.LUCK)
                        : 0;

                // 50% Double Loot
                if (level.random.nextFloat() < 0.5f) {
                    net.ganyusbathwater.oririmod.OririMod.LOGGER.debug("Arbiter Crossbow rolled DOUBLE LOOT!");
                    List<ItemEntity> originalDrops = new ArrayList<>(event.getDrops());
                    for (ItemEntity drop : originalDrops) {
                        ItemStack stack = drop.getItem().copy();
                        ItemEntity extra = new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(), stack);
                        event.getDrops().add(extra);
                    }
                }

                // Independent Rare Metal drops scaling with luck (+1% flat chance per luck
                // point)
                float ironChance = 0.02f + (float) (luck * 0.01f);
                float goldChance = 0.01f + (float) (luck * 0.01f);
                float diamondChance = 0.005f + (float) (luck * 0.01f);

                if (level.random.nextFloat() < ironChance) {
                    event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                            new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)));
                }
                if (level.random.nextFloat() < goldChance) {
                    event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                            new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT)));
                }
                if (level.random.nextFloat() < diamondChance) {
                    event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                            new ItemStack(net.minecraft.world.item.Items.DIAMOND)));
                }
            }
        }
        // --------------------------------------

        if (!WorldEventManager.isEventActive(entity.level(), WorldEventType.GREEN_MOON))
            return;

        // 33 % Chance, Loot zu verdoppeln
        if (level.random.nextFloat() < 0.5f) {

            List<ItemEntity> originalDrops = new ArrayList<>(event.getDrops());

            for (ItemEntity drop : originalDrops) {
                // If it's a dog tag we just injected, this might duplicate it, but let's
                // prevent duplicating dog tags.
                if (drop.getItem().is(net.ganyusbathwater.oririmod.item.ModItems.DOG_TAG.get()))
                    continue;

                ItemStack stack = drop.getItem().copy();
                stack.setCount(stack.getCount());
                ItemEntity extra = new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(), stack);
                event.getDrops().add(extra);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevelForAbyssFlee(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()
                && event.getLevel().dimension()
                        .equals(net.ganyusbathwater.oririmod.worldgen.ModDimensions.ELDERWOODS_LEVEL_KEY)
                && event.getEntity() instanceof net.minecraft.world.entity.PathfinderMob mob
                && !(mob instanceof net.ganyusbathwater.oririmod.entity.custom.SilentNereidEntity)
                && !(mob instanceof net.ganyusbathwater.oririmod.entity.custom.SilentClamEntity)) {
            mob.goalSelector.addGoal(1, new net.ganyusbathwater.oririmod.entity.ai.FleeSilentDepthsGoal(mob));
        }
    }

    @SubscribeEvent
    public static void onLivingTickForAbyssEscape(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide()) {
            return;
        }
        if (!living.level().dimension()
                .equals(net.ganyusbathwater.oririmod.worldgen.ModDimensions.ELDERWOODS_LEVEL_KEY)) {
            return;
        }
        if (living instanceof net.ganyusbathwater.oririmod.entity.custom.SilentNereidEntity
                || living instanceof net.ganyusbathwater.oririmod.entity.custom.SilentClamEntity
                || living instanceof Player
                || living.isDeadOrDying()) {
            return;
        }

        if (living.tickCount % 4 == 0) {
            if (net.ganyusbathwater.oririmod.entity.ai.FleeSilentDepthsGoal.isInSilentDepths(living)) {
                if (living.isInWater()) {
                    Vec3 vel = living.getDeltaMovement();
                    double upward = Math.max(vel.y + 0.08D, 0.20D);
                    living.setDeltaMovement(vel.x * 1.08D, upward, vel.z * 1.08D);
                    living.hasImpulse = true;

                    if (living.level() instanceof ServerLevel serverLevel && living.tickCount % 12 == 0) {
                        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE,
                                living.getX(), living.getY() + 0.5D, living.getZ(), 3, 0.2D, 0.2D, 0.2D, 0.05D);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onMobSpawnCheck(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG
                || event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.COMMAND) {
            return;
        }
        net.minecraft.world.level.ServerLevelAccessor level = event.getLevel();
        // Prevent any natural or chunk-generation mob spawning inside dungeon
        // dimensions regardless of biome
        if ((event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.NATURAL
                || event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION)
                && level.getLevel().dimension().location().getPath().startsWith("dungeon_")) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }
        if (!level.getLevel().dimension()
                .equals(net.ganyusbathwater.oririmod.worldgen.ModDimensions.ELDERWOODS_LEVEL_KEY)) {
            return;
        }
        if (event.getEntity() instanceof net.ganyusbathwater.oririmod.entity.custom.SilentNereidEntity
                || event.getEntity() instanceof net.ganyusbathwater.oririmod.entity.custom.SilentClamEntity) {
            return;
        }
        BlockPos pos = event.getEntity().blockPosition();
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome = level.getBiome(pos);
        if (net.ganyusbathwater.oririmod.entity.ai.FleeSilentDepthsGoal.isAbyssalBiome(biome)) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }

        // Keep photic ocean wildlife (fish, squid, glow squid, dolphins, mermaids,
        // drowned)
        // in upper sunlit waters (Y >= 42) and outside a 18-block buffer rim around the
        // abyss
        // so neighboring ocean slopes don't flood the abyssal depths or starve spawn
        // areas.
        if (biome.is(net.ganyusbathwater.oririmod.worldgen.ElderwoodsChunkGenerator.THE_SILENT_OCEANS_KEY)) {
            net.minecraft.world.entity.MobCategory cat = event.getEntity().getType().getCategory();
            if (cat == net.minecraft.world.entity.MobCategory.WATER_CREATURE
                    || cat == net.minecraft.world.entity.MobCategory.WATER_AMBIENT
                    || cat == net.minecraft.world.entity.MobCategory.UNDERGROUND_WATER_CREATURE
                    || event.getEntity().getType() == EntityType.DROWNED
                    || event.getEntity() instanceof net.ganyusbathwater.oririmod.entity.custom.MermaidEntity) {
                if (pos.getY() < 42) {
                    event.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL);
                    return;
                }
                if (event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION
                        && !(level instanceof net.minecraft.server.level.WorldGenRegion)) {
                    if (isAbyssalBiomeIfLoaded(level, pos.east(18))
                            || isAbyssalBiomeIfLoaded(level, pos.west(18))
                            || isAbyssalBiomeIfLoaded(level, pos.north(18))
                            || isAbyssalBiomeIfLoaded(level, pos.south(18))) {
                        event.setResult(
                                net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL);
                    }
                }
            }
        }
    }

    private static boolean isAbyssalBiomeIfLoaded(net.minecraft.world.level.ServerLevelAccessor level, BlockPos pos) {
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            return false;
        }
        return net.ganyusbathwater.oririmod.entity.ai.FleeSilentDepthsGoal.isAbyssalBiome(level.getBiome(pos));
    }

    private static final String TAG_WATER_PRESSURE_AIR_REM = "OririWaterPressureAirRem";
    private static final String TAG_WATER_PRESSURE_WB_REM = "OririWaterPressureWbRem";
    private static final String TAG_WATER_PRESSURE_WB_PENDING = "OririWaterPressureWbPending";

    @SubscribeEvent
    public static void onLivingBreathe(LivingBreatheEvent event) {
        LivingEntity living = event.getEntity();
        if (living.level().isClientSide) {
            return;
        }
        if (living instanceof Player player && player.getAbilities().invulnerable) {
            return;
        }
        if (!living.canDrownInFluidType(NeoForgeMod.WATER_TYPE.value())) {
            return;
        }
        if (!living.isEyeInFluidType(NeoForgeMod.WATER_TYPE.value())) {
            living.getPersistentData().remove(TAG_WATER_PRESSURE_AIR_REM);
            return;
        }

        BlockPos eyePos = BlockPos.containing(living.getX(), living.getEyeY(), living.getZ());
        if (living.level().getBlockState(eyePos).is(Blocks.BUBBLE_COLUMN)) {
            return;
        }

        Holder<Biome> biome = living.level().getBiome(eyePos);
        if (!FleeSilentDepthsGoal.isAbyssalBiome(biome)) {
            living.getPersistentData().remove(TAG_WATER_PRESSURE_AIR_REM);
            return;
        }

        // Depth scaling from 0% near Y=48 up to +100% at Y<=-80 inside Silent Depths /
        // Sunken Trenches.
        double pressure = Mth.clamp((48.0D - living.getEyeY()) / 128.0D, 0.0D, 1.0D);
        if (pressure <= 0.0D) {
            return;
        }

        CompoundTag data = living.getPersistentData();

        // Deplete Water Breathing potion duration faster (up to 3x total drain rate at
        // +100% pressure).
        MobEffectInstance wbEffect = living.getEffect(MobEffects.WATER_BREATHING);
        if (wbEffect != null && !wbEffect.isInfiniteDuration()) {
            double wbRem = data.getDouble(TAG_WATER_PRESSURE_WB_REM) + (pressure * 2.0D);
            int wbExtra = (int) Math.floor(wbRem);
            data.putDouble(TAG_WATER_PRESSURE_WB_REM, wbRem - wbExtra);

            if (wbExtra > 0) {
                int pending = data.getInt(TAG_WATER_PRESSURE_WB_PENDING) + wbExtra;
                int curDuration = wbEffect.getDuration();
                int newDuration = curDuration - pending;
                if (newDuration <= 0) {
                    data.remove(TAG_WATER_PRESSURE_WB_PENDING);
                    living.removeEffect(MobEffects.WATER_BREATHING);
                } else if (pending >= 10 || newDuration <= 15) {
                    data.putInt(TAG_WATER_PRESSURE_WB_PENDING, 0);
                    living.forceAddEffect(new MobEffectInstance(
                            wbEffect.getEffect(),
                            newDuration,
                            wbEffect.getAmplifier(),
                            wbEffect.isAmbient(),
                            wbEffect.isVisible(),
                            wbEffect.showIcon()), null);
                } else {
                    data.putInt(TAG_WATER_PRESSURE_WB_PENDING, pending);
                }
            }
        } else {
            data.remove(TAG_WATER_PRESSURE_WB_REM);
            data.remove(TAG_WATER_PRESSURE_WB_PENDING);
        }

        // Scale oxygen consumption and drowning damage cadence up to +100% (2x total
        // consumeAirAmount).
        if (!event.canBreathe()) {
            double airRem = data.getDouble(TAG_WATER_PRESSURE_AIR_REM) + (event.getConsumeAirAmount() * pressure);
            int airExtra = (int) Math.floor(airRem);
            data.putDouble(TAG_WATER_PRESSURE_AIR_REM, airRem - airExtra);
            if (airExtra > 0) {
                event.setConsumeAirAmount(event.getConsumeAirAmount() + airExtra);
            }
        } else {
            data.remove(TAG_WATER_PRESSURE_AIR_REM);
        }
    }

    @SubscribeEvent
    public static void onDryadNatureBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        net.minecraft.world.entity.player.Player player = event.getPlayer();
        if (player == null || player.isCreative() || player.isSpectator()) {
            return;
        }

        net.minecraft.world.level.block.state.BlockState state = event.getState();
        boolean isProtectedNature = state.is(net.minecraft.tags.BlockTags.LOGS)
                || state.is(net.minecraft.tags.BlockTags.LEAVES)
                || state.is(net.minecraft.tags.BlockTags.FLOWERS)
                || state.is(net.minecraft.tags.BlockTags.SAPLINGS)
                || state.is(net.minecraft.tags.BlockTags.CROPS)
                || state.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS)
                || state.is(net.minecraft.world.level.block.Blocks.TALL_GRASS)
                || state.is(net.minecraft.world.level.block.Blocks.FERN)
                || state.is(net.minecraft.world.level.block.Blocks.LARGE_FERN)
                || state.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH);
        if (!isProtectedNature) {
            return;
        }

        net.minecraft.core.BlockPos pos = event.getPos();
        net.minecraft.world.phys.AABB searchBox = new net.minecraft.world.phys.AABB(pos).inflate(20.0D);
        List<net.ganyusbathwater.oririmod.entity.custom.DryadEntity> dryads = serverLevel.getEntitiesOfClass(
                net.ganyusbathwater.oririmod.entity.custom.DryadEntity.class, searchBox);
        for (net.ganyusbathwater.oririmod.entity.custom.DryadEntity dryad : dryads) {
            if (dryad.isAlive()) {
                dryad.setPersistentAngerTarget(player.getUUID());
                dryad.startPersistentAngerTimer();
                dryad.setTarget(player);
                dryad.alertNearbyFairies(player);
            }
        }
    }

    @SubscribeEvent
    public static void onCatSilkTouchShear(
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof net.minecraft.world.entity.animal.Cat cat)) {
            return;
        }
        net.minecraft.world.entity.player.Player player = event.getEntity();
        ItemStack held = player.getItemInHand(event.getHand());
        if (!held.is(net.minecraft.world.item.Items.SHEARS)) {
            return;
        }

        var silkOpt = event.getLevel().registryAccess()
                .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .get(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH);
        if (silkOpt.isEmpty() || held.getEnchantmentLevel(silkOpt.get()) <= 0) {
            return;
        }

        if (event.getLevel().isClientSide()) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            return;
        }

        long now = event.getLevel().getGameTime();
        long cooldownUntil = cat.getPersistentData().getLong("OririFelineShearCooldownUntil");
        if (now < cooldownUntil) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("message.oririmod.cat_shear_cooldown")
                            .withStyle(net.minecraft.ChatFormatting.YELLOW),
                    true);
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            return;
        }

        cat.getPersistentData().putLong("OririFelineShearCooldownUntil", now + 36000L);
        net.minecraft.world.entity.EquipmentSlot slot = event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                ? net.minecraft.world.entity.EquipmentSlot.MAINHAND
                : net.minecraft.world.entity.EquipmentSlot.OFFHAND;
        held.hurtAndBreak(1, player, slot);

        ItemStack essence = new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.FELINE_ESSENCE.get());
        if (!player.getInventory().add(essence)) {
            player.drop(essence, false);
        }

        event.getLevel().playSound(null, cat.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.0F);
        event.getLevel().playSound(null, cat.blockPosition(), SoundEvents.CAT_AMBIENT, SoundSource.NEUTRAL, 0.9F,
                1.15F);

        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onMushroomBlockBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        net.minecraft.world.entity.player.Player player = event.getPlayer();
        if (player == null || player.isCreative()) {
            return;
        }
        net.minecraft.world.level.block.state.BlockState state = event.getState();
        if (state.is(net.minecraft.world.level.block.Blocks.RED_MUSHROOM_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM_BLOCK)) {
            if (serverLevel.random.nextInt(10000) == 0) {
                net.minecraft.world.level.block.Block.popResource(
                        serverLevel,
                        event.getPos(),
                        new ItemStack(net.ganyusbathwater.oririmod.item.ModItems.FUNGUS_ESSENCE.get()));
            }
        }
    }
}
