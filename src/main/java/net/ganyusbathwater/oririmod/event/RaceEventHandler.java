package net.ganyusbathwater.oririmod.event;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.RexAraneaEntity;
import net.ganyusbathwater.oririmod.race.PlayerRace;
import net.ganyusbathwater.oririmod.race.RaceHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = OririMod.MOD_ID)
public class RaceEventHandler {

    private static final ResourceLocation LAMIA_COLD_SLOW_ID = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "lamia_cold_biome_slow");
    private static final ResourceLocation LAMIA_CRAWL_SPEED_ID = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "lamia_crawl_speed");
    private static final ResourceLocation LIZARD_COLD_BREAK_ID = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "lizard_cold_break");
    private static final ResourceLocation LIZARD_COLD_ATK_ID = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "lizard_cold_atk");

    private static final Set<Item> RAW_MEATS = Set.of(
            Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON,
            Items.RABBIT, Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.ROTTEN_FLESH
    );

    private static final Map<UUID, Float> LAST_EXHAUSTION = new HashMap<>();
    private static final Map<UUID, Integer> LAST_FIRE_TICKS = new HashMap<>();
    private static final Map<UUID, Integer> LAST_AIR_SUPPLY = new HashMap<>();
    private static final Map<UUID, Integer> DWARF_DROWN_ACCUM = new HashMap<>();
    private static final Map<UUID, LightPlacement> NEREID_LIGHTS = new HashMap<>();
    private static final Map<UUID, Map<MerchantOffer, Integer>> GOBLIN_TRADE_MARKUPS = new HashMap<>();

    private record LightPlacement(ServerLevel level, BlockPos pos, boolean waterlogged) {}

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        PlayerRace race = RaceHelper.getPlayerRace(player);
        if (race == PlayerRace.MERMAID || race == PlayerRace.SILENT_NEREID) {
            float speed = event.getNewSpeed();
            // Negate the submerged mining speed penalty (base 0.2 -> 1.0x) without stacking above 1.0x with Aqua Affinity
            if (player.isEyeInFluid(FluidTags.WATER)) {
                double submergedAttr = player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED);
                if (submergedAttr > 0.0D && submergedAttr < 1.0D) {
                    speed /= (float) submergedAttr;
                }
            }
            // Negate the 5x floating / not-on-ground penalty while in water
            if (player.isInWater() && !player.onGround()) {
                speed *= 5.0F;
            }
            event.setNewSpeed(speed);
        } else if (race == PlayerRace.ARACHNE
                && !player.onGround()
                && net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.isClimbing(player)) {
            // Negate the 5x not-on-ground mining speed penalty while clinging to a wall, slope, or ceiling
            event.setNewSpeed(event.getNewSpeed() * 5.0F);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Level level = player.level();
        PlayerRace race = RaceHelper.getPlayerRace(player);

        net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.onPlayerTickPost(player);

        // 1. No water downdrag (prevent passive sinking & bubble-column downdrag; allow sneaking down)
        if ((race == PlayerRace.MERMAID || race == PlayerRace.SILENT_NEREID)
                && player.isInWater() && !player.isShiftKeyDown() && !player.getAbilities().flying) {
            boolean inBubbleColumn = level.getBlockState(player.blockPosition()).is(Blocks.BUBBLE_COLUMN);
            if (!player.isVisuallySwimming() || inBubbleColumn) {
                Vec3 vel = player.getDeltaMovement();
                if (vel.y < 0.0) {
                    player.setDeltaMovement(vel.x, 0.0, vel.z);
                }
            }
        }

        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        // 2. Dynamic Attribute Modifiers
        Biome biome = level.getBiome(player.blockPosition()).value();
        float temp = biome.getBaseTemperature();

        boolean lamiaSneakOrCrawl = player.isCrouching() || (player.isVisuallySwimming() && !player.isInWater());
        updateTransientModifier(player, Attributes.MOVEMENT_SPEED, LAMIA_COLD_SLOW_ID,
                race == PlayerRace.LAMIA && temp <= 0.5F ? -0.25 : 0.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        updateTransientModifier(player, Attributes.MOVEMENT_SPEED, LAMIA_CRAWL_SPEED_ID,
                race == PlayerRace.LAMIA && lamiaSneakOrCrawl ? 0.50 : 0.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        double lizardCold = (race == PlayerRace.LIZARD && temp <= 0.5F) ? -0.15 : 0.0;
        updateTransientModifier(player, Attributes.BLOCK_BREAK_SPEED, LIZARD_COLD_BREAK_ID, lizardCold, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        updateTransientModifier(player, Attributes.ATTACK_SPEED, LIZARD_COLD_ATK_ID, lizardCold, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        // 3. Infinite Water Breathing
        if (race == PlayerRace.MERMAID || race == PlayerRace.SILENT_NEREID) {
            player.setAirSupply(player.getMaxAirSupply());
        }

        // 4. +25% Higher Saturation Consuming
        UUID uuid = player.getUUID();
        float curExh = player.getFoodData().getExhaustionLevel();
        Float prevExh = LAST_EXHAUSTION.put(uuid, curExh);
        if (prevExh != null && (race == PlayerRace.LAMIA || race == PlayerRace.ARACHNE
                || race == PlayerRace.MERMAID || race == PlayerRace.SILENT_NEREID)) {
            float delta = curExh >= prevExh ? (curExh - prevExh) : (curExh + 4.0F - prevExh);
            if (delta > 0.0F && delta < 4.0F) {
                player.getFoodData().addExhaustion(delta * 0.25F);
                LAST_EXHAUSTION.put(uuid, player.getFoodData().getExhaustionLevel());
            }
        }

        // 5. Dryad +25% Burning Time
        int curFire = player.getRemainingFireTicks();
        Integer prevFire = LAST_FIRE_TICKS.get(uuid);
        if (race == PlayerRace.DRYAD && prevFire != null && curFire > prevFire && curFire > 20) {
            int added = curFire - prevFire;
            curFire = curFire + Math.round(added * 0.25F);
            player.setRemainingFireTicks(curFire);
        }
        LAST_FIRE_TICKS.put(uuid, curFire);

        // 6. Dwarf +25% Drowning Speed
        int curAir = player.getAirSupply();
        Integer prevAir = LAST_AIR_SUPPLY.get(uuid);
        if (race == PlayerRace.DWARF && player.isUnderWater() && prevAir != null && curAir < prevAir && curAir > 0) {
            int acc = DWARF_DROWN_ACCUM.getOrDefault(uuid, 0) + (prevAir - curAir);
            if (acc >= 4) {
                curAir = Math.max(0, curAir - (acc / 4));
                acc %= 4;
                player.setAirSupply(curAir);
            }
            DWARF_DROWN_ACCUM.put(uuid, acc);
        }
        LAST_AIR_SUPPLY.put(uuid, curAir);

        // 7. Periodic Race Status Effects (every 10 ticks)
        if (player.tickCount % 10 == 0) {
            applyPeriodicEffects(player, race, temp);
        }

        // 8. Silent Nereid Faint World Light
        updateNereidLight(player, serverLevel, race == PlayerRace.SILENT_NEREID);

        // 9. Feline: Creepers cannot ignite/blow up near Feline players
        if (race == PlayerRace.FELINE) {
            for (Creeper creeper : serverLevel.getEntitiesOfClass(Creeper.class, player.getBoundingBox().inflate(8.0))) {
                if (creeper.getTarget() == null || creeper.getTarget() == player) {
                    creeper.setTarget(null);
                    creeper.setSwellDir(-1);
                }
            }
        }
    }

    private static void applyPeriodicEffects(Player player, PlayerRace race, float biomeTemp) {
        switch (race) {
            case FAIRY -> refreshEffect(player, MobEffects.SLOW_FALLING, 0);
            case DWARF -> refreshEffect(player, MobEffects.DIG_SPEED, 0);
            case MERMAID -> {
                if (!player.isInWaterOrBubble()) {
                    refreshEffect(player, MobEffects.MOVEMENT_SLOWDOWN, 1);
                }
            }
            case SILENT_NEREID -> {
                if (!player.isInWaterOrBubble()) {
                    refreshEffect(player, MobEffects.MOVEMENT_SLOWDOWN, 2);
                    refreshEffect(player, MobEffects.WEAKNESS, 0);
                }
            }
            case GOBLIN -> refreshEffect(player, MobEffects.MOVEMENT_SPEED, 0);
            case ORC -> {
                refreshEffect(player, MobEffects.MOVEMENT_SLOWDOWN, 0);
                float lost = 1.0F - (player.getHealth() / Math.max(1.0F, player.getMaxHealth()));
                if (lost >= 0.75F) {
                    refreshEffect(player, MobEffects.DAMAGE_BOOST, 2);
                } else if (lost >= 0.50F) {
                    refreshEffect(player, MobEffects.DAMAGE_BOOST, 1);
                } else if (lost >= 0.25F) {
                    refreshEffect(player, MobEffects.DAMAGE_BOOST, 0);
                }
            }
            case LIZARD -> {
                if (biomeTemp >= 1.0F) {
                    refreshEffect(player, MobEffects.REGENERATION, 0);
                }
            }
            default -> {}
        }
    }

    private static void refreshEffect(Player player, Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance existing = player.getEffect(effect);
        if (existing == null || existing.getAmplifier() != amplifier || existing.getDuration() <= 20) {
            player.addEffect(new MobEffectInstance(effect, 120, amplifier, true, false, true));
        }
    }

    private static void updateTransientModifier(Player player, Holder<Attribute> attr, ResourceLocation id,
                                                double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) return;
        if (amount == 0.0) {
            inst.removeModifier(id);
        } else {
            AttributeModifier existing = inst.getModifier(id);
            if (existing == null || existing.amount() != amount || existing.operation() != op) {
                inst.removeModifier(id);
                inst.addTransientModifier(new AttributeModifier(id, amount, op));
            }
        }
    }

    private static boolean isPlantBlock(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN) || state.is(Blocks.AZALEA)
                || state.is(Blocks.FLOWERING_AZALEA) || state.is(Blocks.VINE) || state.is(Blocks.LILY_PAD)
                || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.BAMBOO);
    }

    private static void updateNereidLight(Player player, ServerLevel level, boolean active) {
        UUID uuid = player.getUUID();
        LightPlacement old = NEREID_LIGHTS.get(uuid);
        BlockPos targetPos = active ? BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()) : null;

        if (old != null && (!active || !old.level().equals(level) || !old.pos().equals(targetPos))) {
            BlockState existing = old.level().getBlockState(old.pos());
            if (existing.is(Blocks.LIGHT)) {
                old.level().setBlock(old.pos(), old.waterlogged() ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            NEREID_LIGHTS.remove(uuid);
            old = null;
        }

        if (active && targetPos != null && old == null && !player.isSpectator()) {
            BlockState atTarget = level.getBlockState(targetPos);
            boolean isAir = atTarget.isAir();
            boolean isWaterSource = atTarget.is(Blocks.WATER) && atTarget.getFluidState().is(Fluids.WATER) && atTarget.getFluidState().isSource();
            if (isAir || isWaterSource) {
                BlockState lightState = Blocks.LIGHT.defaultBlockState()
                        .setValue(LightBlock.LEVEL, 7)
                        .setValue(LightBlock.WATERLOGGED, isWaterSource);
                level.setBlock(targetPos, lightState, 3);
                NEREID_LIGHTS.put(uuid, new LightPlacement(level, targetPos, isWaterSource));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.clearPlayer(uuid);
        LAST_EXHAUSTION.remove(uuid);
        LAST_FIRE_TICKS.remove(uuid);
        LAST_AIR_SUPPLY.remove(uuid);
        DWARF_DROWN_ACCUM.remove(uuid);
        GOBLIN_TRADE_MARKUPS.remove(uuid);
        LightPlacement old = NEREID_LIGHTS.remove(uuid);
        if (old != null && old.level().getBlockState(old.pos()).is(Blocks.LIGHT)) {
            old.level().setBlock(old.pos(), old.waterlogged() ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (LightPlacement old : NEREID_LIGHTS.values()) {
            if (old.level().getBlockState(old.pos()).is(Blocks.LIGHT)) {
                old.level().setBlock(old.pos(), old.waterlogged() ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
        }
        NEREID_LIGHTS.clear();
        net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.clearAllServer();
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        // Outgoing Elf +15% projectile damage
        if (event.getSource().getDirectEntity() instanceof Projectile
                && event.getSource().getEntity() instanceof Player attacker
                && RaceHelper.hasRace(attacker, PlayerRace.ELF)) {
            event.setAmount(event.getAmount() * 1.15F);
        }

        if (event.getEntity() instanceof Player target) {
            PlayerRace race = RaceHelper.getPlayerRace(target);
            switch (race) {
                case ARACHNE -> {
                    if (event.getSource().is(DamageTypeTags.IS_FALL)) {
                        event.setAmount(event.getAmount() * 1.15F);
                    }
                }
                case DRYAD -> {
                    if (event.getSource().is(DamageTypeTags.IS_FIRE)) {
                        event.setAmount(event.getAmount() * 1.25F);
                    }
                }
                case DWARF -> {
                    if (event.getSource().is(DamageTypeTags.IS_DROWNING)) {
                        event.setAmount(event.getAmount() * 1.25F);
                    }
                }
                case KITSUNE -> {
                    if (event.getSource().is(DamageTypeTags.WITCH_RESISTANT_TO)
                            || event.getSource().is(DamageTypes.MAGIC)
                            || event.getSource().is(DamageTypes.INDIRECT_MAGIC)) {
                        event.setAmount(event.getAmount() * 0.75F);
                    }
                }
                case LIZARD -> {
                    if (event.getSource().is(DamageTypeTags.IS_FREEZING)) {
                        event.setAmount(event.getAmount() * 1.25F);
                    }
                }
                case MUSHROOM -> {
                    if (event.getSource().getEntity() instanceof LivingEntity atk
                            && atk.getMainHandItem().getItem() instanceof AxeItem) {
                        event.setAmount(event.getAmount() * 1.50F);
                    }
                }
                default -> {}
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof Player player && RaceHelper.hasRace(player, PlayerRace.DRYAD)) {
            Level level = player.level();
            BlockPos below = BlockPos.containing(player.getX(), player.getY() - 0.1, player.getZ());
            BlockPos atFeet = player.blockPosition();
            if (isPlantBlock(level.getBlockState(below)) || isPlantBlock(level.getBlockState(atFeet))) {
                event.setAmount(event.getAmount() * 2.0F);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof Player player) {
            PlayerRace race = RaceHelper.getPlayerRace(player);
            if (race == PlayerRace.FAIRY) {
                event.setStrength(event.getStrength() * 1.5F);
            } else if (race == PlayerRace.KITSUNE) {
                event.setStrength(event.getStrength() * 1.25F);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player
                && RaceHelper.hasRace(player, PlayerRace.ELF)
                && event.getLookingEntity() instanceof Enemy) {
            event.modifyVisibility(0.75D);
        }
    }

    @SubscribeEvent
    public static void onMobTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player player) {
            PlayerRace race = RaceHelper.getPlayerRace(player);
            if (race == PlayerRace.ARACHNE
                    && event.getEntity() instanceof Spider spider
                    && !(event.getEntity() instanceof RexAraneaEntity)
                    && spider.getLastHurtByMob() != player) {
                event.setNewAboutToBeSetTarget(null);
            } else if (race == PlayerRace.FELINE && event.getEntity() instanceof Creeper) {
                event.setNewAboutToBeSetTarget(null);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Creeper creeper) {
            creeper.goalSelector.addGoal(3, new AvoidEntityGoal<>(creeper, Player.class,
                    6.0F, 1.0D, 1.2D,
                    p -> p instanceof Player pl && RaceHelper.hasRace(pl, PlayerRace.FELINE)));
        }
    }

    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player)) return;
        PlayerRace race = RaceHelper.getPlayerRace(player);
        Holder<MobEffect> effect = event.getEffectInstance().getEffect();

        if ((race == PlayerRace.LAMIA || race == PlayerRace.MUSHROOM) && effect == MobEffects.POISON) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            return;
        }

        if (race == PlayerRace.MUSHROOM && !effect.value().isBeneficial()
                && player.isUsingItem() && player.getUseItem().has(DataComponents.FOOD)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        ItemStack stack = event.getItem();
        FoodProperties food = stack.getFoodProperties(player);
        if (food == null) return;

        PlayerRace race = RaceHelper.getPlayerRace(player);
        if (race == PlayerRace.LIZARD && RAW_MEATS.contains(stack.getItem())) {
            player.getFoodData().eat(0, food.saturation());
        } else if (race == PlayerRace.MUSHROOM) {
            player.getFoodData().eat(0, food.saturation() * 0.25F);
        }
    }

    @SubscribeEvent
    public static void onXpChange(PlayerXpEvent.XpChange event) {
        if (event.getAmount() > 0 && RaceHelper.hasRace(event.getEntity(), PlayerRace.HUMAN)) {
            int boosted = Math.max(event.getAmount() + 1, Math.round(event.getAmount() * 1.10F));
            event.setAmount(boosted);
        }
    }

    @SubscribeEvent
    public static void onExplosionStart(ExplosionEvent.Start event) {
        if (event.getExplosion().getDirectSourceEntity() instanceof Creeper creeper && event.getLevel() instanceof ServerLevel level) {
            if (creeper.getTarget() instanceof Player p && RaceHelper.hasRace(p, PlayerRace.FELINE)) {
                event.setCanceled(true);
                return;
            }
            boolean hasFelineNearby = false;
            boolean hasNonFelineNearby = false;
            for (Player player : level.players()) {
                if (player.distanceToSqr(creeper) <= 64.0 && !player.isSpectator()) {
                    if (RaceHelper.hasRace(player, PlayerRace.FELINE)) {
                        hasFelineNearby = true;
                    } else {
                        hasNonFelineNearby = true;
                    }
                }
            }
            if (hasFelineNearby && !hasNonFelineNearby) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Vec3 center = event.getExplosion().center();
        double range = event.getExplosion().radius() + 5.0;
        for (Player player : level.players()) {
            if (RaceHelper.hasRace(player, PlayerRace.WARDEN) && player.position().distanceToSqr(center) <= range * range) {
                applyWardenSoundDebuff(player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlaySoundAtPosition(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel() instanceof ServerLevel level) {
            handleWardenSound(level, event.getPosition(), event.getSound().value());
        }
    }

    @SubscribeEvent
    public static void onPlaySoundAtEntity(PlayLevelSoundEvent.AtEntity event) {
        if (event.getLevel() instanceof ServerLevel level) {
            handleWardenSound(level, event.getEntity().position(), event.getSound().value());
        }
    }

    private static void handleWardenSound(ServerLevel level, Vec3 pos, SoundEvent sound) {
        boolean isLoud = sound == SoundEvents.LIGHTNING_BOLT_THUNDER
                || sound == SoundEvents.ANVIL_LAND
                || sound == SoundEvents.ANVIL_USE
                || sound == SoundEvents.ANVIL_DESTROY
                || sound == SoundEvents.WARDEN_SONIC_BOOM
                || sound.getLocation().getPath().contains("goat_horn");
        if (!isLoud) return;

        double maxDistSq = (sound == SoundEvents.LIGHTNING_BOLT_THUNDER) ? 144.0 : 64.0;
        for (Player player : level.players()) {
            if (RaceHelper.hasRace(player, PlayerRace.WARDEN) && player.position().distanceToSqr(pos) <= maxDistSq) {
                applyWardenSoundDebuff(player);
            }
        }
    }

    private static void applyWardenSoundDebuff(Player player) {
        int pick = player.getRandom().nextInt(3);
        Holder<MobEffect> effect = switch (pick) {
            case 0 -> MobEffects.CONFUSION;
            case 1 -> MobEffects.MOVEMENT_SLOWDOWN;
            default -> MobEffects.BLINDNESS;
        };
        player.addEffect(new MobEffectInstance(effect, 100, 0));
    }

    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !RaceHelper.hasRace(player, PlayerRace.GOBLIN)) return;
        if (event.getContainer() instanceof MerchantMenu menu) {
            Map<MerchantOffer, Integer> markups = new HashMap<>();
            for (MerchantOffer offer : menu.getOffers()) {
                int baseCount = offer.getBaseCostA().getCount();
                int extra = Math.max(1, Math.round(baseCount * 0.25F));
                offer.addToSpecialPriceDiff(extra);
                markups.put(offer, extra);
            }
            if (!markups.isEmpty()) {
                GOBLIN_TRADE_MARKUPS.put(player.getUUID(), markups);
            }
        }
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close event) {
        Map<MerchantOffer, Integer> markups = GOBLIN_TRADE_MARKUPS.remove(event.getEntity().getUUID());
        if (markups != null) {
            for (var entry : markups.entrySet()) {
                entry.getKey().addToSpecialPriceDiff(-entry.getValue());
            }
        }
    }
}
