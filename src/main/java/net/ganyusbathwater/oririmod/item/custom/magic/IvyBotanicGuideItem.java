package net.ganyusbathwater.oririmod.item.custom.magic;

import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.entity.custom.VenomousPlantEntity;
import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.ganyusbathwater.oririmod.util.MagicIndicatorClientState;
import net.ganyusbathwater.oririmod.util.ModRarity;
import net.ganyusbathwater.oririmod.util.ModRarityCarrier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public class IvyBotanicGuideItem extends Item implements ModRarityCarrier {

    private static final String OWNER_TAG = "OririSummonerUUID";
    private static final int MANA_COST = 30;
    private static final int COOLDOWN_TICKS = 20; // 1 second cooldown
    private static final int CHARGE_DURATION_TICKS = 20; // 1 second charge

    private static final float SUMMON_MID_RADIUS = 3.0f;
    private static final float SUMMON_INNER_RADIUS = 2.0f;

    public IvyBotanicGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public ModRarity getModRarity() {
        return ModRarity.LEGENDARY;
    }

    public static int getUnlockedLevel(ItemStack stack) {
        if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) {
            CompoundTag customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
            if (customData.contains("oriri_level")) {
                return customData.getInt("oriri_level");
            }
        }
        return 1;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int unlockedLevel = Math.max(1, getUnlockedLevel(stack));
        String descriptionId = this.getDescriptionId();
        // Element
        String elementKey = descriptionId + ".element";
        // Element is handled by TooltipHandler
        // Mana Cost
        // Lore
        String loreKey = descriptionId + ".lore";
        net.ganyusbathwater.oririmod.util.TooltipHelper.addLevelInfo(tooltip, descriptionId, Math.min(3, unlockedLevel));
        net.ganyusbathwater.oririmod.util.TooltipHelper.addManaCost(tooltip, MANA_COST);
        net.ganyusbathwater.oririmod.util.TooltipHelper.addLore(tooltip, loreKey);
        tooltip.addAll(buildModTooltip(stack, context, flag));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (!level.isClientSide) return;

        BlockHitResult hit = raycastToDistance(level, living, 12.0);
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.stopChargingCirclesFor(living.getId());
            return;
        }

        BlockPos ground = hit.getBlockPos().relative(hit.getDirection());
        Vec3 groundCenter = new Vec3(ground.getX() + 0.5, ground.getY() + 0.08, ground.getZ() + 0.5);

        net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.updateChargingCircle(
                living.getId() + ":ivy", groundCenter, new Vec3(0, 1, 0),
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL, 2.2f);
        MagicIndicatorClientState.spawnChargingParticles(level, living);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide) {
            MagicIndicatorClientState.stopFor(living);
            net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.stopChargingCirclesFor(living.getId());
            return;
        }

        int usedTicks = getUseDuration(stack, living) - timeLeft;
        int castingLevel = getCastingLevel(stack, level);
        int actualCharge = CHARGE_DURATION_TICKS;
        if (castingLevel > 0) {
            actualCharge = Math.max(1, (int)(CHARGE_DURATION_TICKS * (1.0f - (castingLevel * 0.15f))));
        }

        if (usedTicks < actualCharge) {
            return;
        }

        if (!(living instanceof Player player)) {
            return;
        }

        if (!ModManaUtil.tryConsumeMana(player, MANA_COST, stack)) {
            return;
        }

        ServerLevel serverLevel = (ServerLevel) level;

        BlockHitResult hitResult = raycastToDistance(level, player, 12.0);
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            return;
        }

        BlockPos spawnPos = hitResult.getBlockPos().relative(hitResult.getDirection());

        int weaponLevel = Math.max(1, getUnlockedLevel(stack));
        int maxSummons = 1;

        // Find existing summons and enforce cap. Use an infinite range basically, or a very large one, to ensure we catch all of them.
        String playerUUID = player.getStringUUID();
        List<VenomousPlantEntity> existingPlants = serverLevel.getEntitiesOfClass(VenomousPlantEntity.class, player.getBoundingBox().inflate(128.0D), 
            entity -> entity.getPersistentData().getString(OWNER_TAG).equals(playerUUID));

        if (existingPlants.size() >= maxSummons) {
            // Sort by oldest first (highest tickCount)
            existingPlants.sort(Comparator.comparingInt((VenomousPlantEntity e) -> e.tickCount).reversed());
            
            // Remove the oldest ones to make room for the new one
            int toRemove = existingPlants.size() - maxSummons + 1;
            for (int i = 0; i < toRemove; i++) {
                existingPlants.get(i).discard();
            }
        }

        // Spawn new Venomous Plant
        VenomousPlantEntity newPlant = ModEntities.VENOMOUS_PLANT.get().create(serverLevel);
        if (newPlant != null) {
            newPlant.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, player.getYRot(), 0.0F);
            newPlant.getPersistentData().putString(OWNER_TAG, playerUUID);
            newPlant.getPersistentData().putBoolean("OririSummoned", true);
            newPlant.getPersistentData().putInt("OririSummonTicks", 600);
            newPlant.getPersistentData().putInt("WeaponLevel", weaponLevel);
            
            if (weaponLevel >= 2) {
                var damageAttr = newPlant.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                if (damageAttr != null) {
                    damageAttr.setBaseValue(damageAttr.getBaseValue() * 1.25);
                }
            }
            
            // Allow the plant to persist in the world
            newPlant.setPersistenceRequired();

            // Clear its default target goal (which targets players) and give it the summon target goal
            new java.util.ArrayList<>(newPlant.targetSelector.getAvailableGoals())
                    .forEach(g -> newPlant.targetSelector.removeGoal(g.getGoal()));
            newPlant.targetSelector.addGoal(1, new net.ganyusbathwater.oririmod.entity.ai.SummonedMobGoal(newPlant));
            
            // Glowing effect so the summoner can track the mob
            newPlant.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 600, 0, false, false));

            serverLevel.addFreshEntity(newPlant);
            Vec3 sealPos = new Vec3(spawnPos.getX() + 0.5, spawnPos.getY() + 0.08, spawnPos.getZ() + 0.5);
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    serverLevel, sealPos, new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL, 2.2f, 48, 10);
            net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                    serverLevel, sealPos.add(0, 0.05, 0), new Vec3(0, 1, 0),
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                    net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SHOCKWAVE_RING, 2.6f, 12, 4);
        }

        int actualCooldown = COOLDOWN_TICKS;
        if (castingLevel > 0) {
            actualCooldown = Math.max(1, (int)(COOLDOWN_TICKS * (1.0f - (castingLevel * 0.15f))));
        }
        player.getCooldowns().addCooldown(this, actualCooldown);
        
        InteractionHand hand = player.getItemInHand(InteractionHand.MAIN_HAND) == stack ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
    }

    private int getCastingLevel(ItemStack stack, Level level) {
        return stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)
                .getLevel(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getHolderOrThrow(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.CASTING));
    }

    private static BlockHitResult raycastToDistance(Level level, LivingEntity living, double range) {
        Vec3 eye = living.getEyePosition(1.0f);
        Vec3 look = living.getViewVector(1.0f);
        Vec3 end = eye.add(look.scale(range));
        return level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, living));
    }

    @Override
    public int getEnchantmentValue() {
        return 18; // High enchantability for magic weapons
    }
}
