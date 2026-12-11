package net.ganyusbathwater.oririmod.mana;

import net.ganyusbathwater.oririmod.config.OririConfig;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.ganyusbathwater.oririmod.enchantment.ModEnchantments;

public class ModManaUtil {
    private static final String NBT_KEY = "OririMana";
    private static final String NBT_MAX_KEY = "OririMaxMana";
    private static final String NBT_TICK_KEY = "OririManaTick";
    private static final String NBT_REGEN_INTERVAL_KEY = "OririRegenIntervalSeconds";
    private static final String NBT_ARCANA_MASTERY_KEY = "OririArcanaMastery";
    private static final String NBT_WISH_MANA_REGEN_KEY = "OririWishManaRegenStacks";
    private static final int DEFAULT_MANA = 100;
    public static final int ARCANA_MASTERY_MAX_MANA_BONUS = 200;
    private static final float ARCANA_MASTERY_REGEN_MULTIPLIER = 0.5f; // 2x Mana Regeneration speed

    private ModManaUtil() {
    }

    public static int getWishManaRegenStacks(Player player) {
        return Math.max(0, player.getPersistentData().getInt(NBT_WISH_MANA_REGEN_KEY));
    }

    public static void setWishManaRegenStacks(Player player, int stacks) {
        player.getPersistentData().putInt(NBT_WISH_MANA_REGEN_KEY, Math.max(0, stacks));
    }

    public static boolean hasArcanaMastery(Player player) {
        return player.getPersistentData().getBoolean(NBT_ARCANA_MASTERY_KEY);
    }

    public static void setArcanaMastery(Player player, boolean unlocked) {
        CompoundTag data = player.getPersistentData();
        data.putBoolean(NBT_ARCANA_MASTERY_KEY, unlocked);
        int max = getMaxMana(player);
        if (getMana(player) > max) {
            data.putInt(NBT_KEY, max);
        }
        if (player instanceof ServerPlayer sp) {
            syncToClient(sp);
        }
    }

    public static void copyPersistentManaData(Player oldPlayer, Player newPlayer) {
        CompoundTag oldData = oldPlayer.getPersistentData();
        CompoundTag newData = newPlayer.getPersistentData();
        if (oldData.contains(NBT_KEY)) {
            newData.putInt(NBT_KEY, oldData.getInt(NBT_KEY));
        }
        if (oldData.contains(NBT_MAX_KEY)) {
            newData.putInt(NBT_MAX_KEY, oldData.getInt(NBT_MAX_KEY));
        }
        if (oldData.contains(NBT_REGEN_INTERVAL_KEY)) {
            newData.putInt(NBT_REGEN_INTERVAL_KEY, oldData.getInt(NBT_REGEN_INTERVAL_KEY));
        }
        if (oldData.contains(NBT_ARCANA_MASTERY_KEY)) {
            newData.putBoolean(NBT_ARCANA_MASTERY_KEY, oldData.getBoolean(NBT_ARCANA_MASTERY_KEY));
        }
        if (oldData.contains(NBT_WISH_MANA_REGEN_KEY)) {
            newData.putInt(NBT_WISH_MANA_REGEN_KEY, oldData.getInt(NBT_WISH_MANA_REGEN_KEY));
        }
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : (value > max ? max : value);
    }

    public static void syncToClient(ServerPlayer sp) {
        NetworkHandler.sendManaToPlayer(sp, getMana(sp), getMaxMana(sp));
    }

    public static int getMana(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(NBT_KEY)) {
            int init = Math.min(DEFAULT_MANA, getMaxMana(player));
            data.putInt(NBT_KEY, init);
            return init;
        }
        return data.getInt(NBT_KEY);
    }

    public static Integer getManaIfPresent(Player player) {
        CompoundTag data = player.getPersistentData();
        return data.contains(NBT_KEY) ? data.getInt(NBT_KEY) : null;
    }

    public static void setMana(Player player, int mana) {
        int clamped = clamp(mana, 0, getMaxMana(player));
        player.getPersistentData().putInt(NBT_KEY, clamped);
        if (player instanceof ServerPlayer sp)
            syncToClient(sp);
    }

    public static void resetMana(Player player) {
        int base = Math.min(DEFAULT_MANA, getMaxMana(player));
        player.getPersistentData().putInt(NBT_KEY, base);
        if (player instanceof ServerPlayer sp)
            syncToClient(sp);
    }

    public static boolean tryConsumeMana(Player player, int amount) {
        if (amount <= 0)
            return true;
        // Creative-Modus: kein Verbrauch
        if (player.isCreative())
            return true;
        if (net.ganyusbathwater.oririmod.race.RaceHelper.hasRace(player, net.ganyusbathwater.oririmod.race.PlayerRace.KITSUNE)) {
            amount = Math.max(1, Math.round(amount * 0.75f));
        }
        int current = getMana(player);
        if (current < amount) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.oririmod.not_enough_mana").withStyle(net.minecraft.ChatFormatting.RED), true);
            return false;
        }
        setMana(player, current - amount);
        return true;
    }

    public static boolean tryConsumeMana(Player player, int amount, ItemStack weaponStack) {
        if (amount <= 0)
            return true;
        if (player.isCreative())
            return true;

        var registryAccess = player.level().registryAccess();
        var manaSavingsOpt = registryAccess.lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .flatMap(reg -> reg.get(ModEnchantments.MANA_SAVINGS));

        if (manaSavingsOpt.isPresent()) {
            int level = EnchantmentHelper.getItemEnchantmentLevel(manaSavingsOpt.get(), weaponStack);
            if (level > 0) {
                // Reduces cost by 10% per level. Max 50% at level 5.
                float discount = 1.0f - (0.10f * level);
                amount = Math.max(1, Math.round(amount * discount)); // Always costs at least 1 mana unless it's 0 to
                                                                     // begin with
            }
        }
        if (net.ganyusbathwater.oririmod.race.RaceHelper.hasRace(player, net.ganyusbathwater.oririmod.race.PlayerRace.KITSUNE)) {
            amount = Math.max(1, Math.round(amount * 0.75f));
        }

        int current = getMana(player);
        if (current < amount) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.oririmod.not_enough_mana").withStyle(net.minecraft.ChatFormatting.RED), true);
            return false;
        }
        setMana(player, current - amount);
        return true;
    }

    public static int getActualManaCost(int baseManaCost, ItemStack weaponStack, net.minecraft.world.item.Item.TooltipContext context) {
        if (baseManaCost <= 0) return baseManaCost;
        if (context == null || context.registries() == null) return baseManaCost;

        var registryAccess = context.registries();
        var manaSavingsOpt = registryAccess.lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .flatMap(reg -> reg.get(ModEnchantments.MANA_SAVINGS));

        if (manaSavingsOpt.isPresent()) {
            int level = EnchantmentHelper.getItemEnchantmentLevel(manaSavingsOpt.get(), weaponStack);
            if (level > 0) {
                float discount = 1.0f - (0.10f * level);
                return Math.max(1, Math.round(baseManaCost * discount));
            }
        }
        return baseManaCost;
    }

    public static void addMana(Player player, int amount) {
        if (amount <= 0)
            return;
        setMana(player, getMana(player) + amount);
    }

    public static int getMaxMana(Player player) {
        CompoundTag data = player.getPersistentData();
        int baseMax = data.contains(NBT_MAX_KEY)
                ? data.getInt(NBT_MAX_KEY)
                : OririConfig.COMMON.mana.maxMana.get();

        var registryAccess = player.level().registryAccess();
        var capacityEnchantOpt = registryAccess.lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .flatMap(reg -> reg.get(ModEnchantments.MANA_CAPACITY));

        int bonus = 0;
        if (capacityEnchantOpt.isPresent()) {
            var capacityEnchant = capacityEnchantOpt.get();
            for (ItemStack armor : player.getArmorSlots()) {
                if (!armor.isEmpty() && EnchantmentHelper.getItemEnchantmentLevel(capacityEnchant, armor) > 0) {
                    bonus += 25;
                }
            }
        }

        int arcanaBonus = hasArcanaMastery(player) ? ARCANA_MASTERY_MAX_MANA_BONUS : 0;

        return baseMax + bonus + arcanaBonus;
    }

    public static Integer getMaxManaIfPresent(Player player) {
        CompoundTag data = player.getPersistentData();
        return data.contains(NBT_MAX_KEY) ? data.getInt(NBT_MAX_KEY) : null;
    }

    public static void setMaxMana(Player player, int maxMana) {
        int clampedMax = clamp(maxMana, 100, 100000);
        CompoundTag data = player.getPersistentData();
        data.putInt(NBT_MAX_KEY, clampedMax);
        int effectiveMax = getMaxMana(player);
        int cur = getMana(player);
        if (cur > effectiveMax) {
            data.putInt(NBT_KEY, effectiveMax);
        }
        if (player instanceof ServerPlayer sp)
            syncToClient(sp);
    }

    public static void resetMaxMana(Player player) {
        CompoundTag data = player.getPersistentData();
        data.remove(NBT_MAX_KEY);
        int max = getMaxMana(player);
        int mana = getMana(player);
        if (mana > max) {
            data.putInt(NBT_KEY, max);
        }
        if (player instanceof ServerPlayer sp)
            syncToClient(sp);
    }

    public static void incTickCounter(Player player) {
        CompoundTag data = player.getPersistentData();
        int v = data.getInt(NBT_TICK_KEY);
        data.putInt(NBT_TICK_KEY, v + 1);
    }

    public static int getTickCounter(Player player) {
        return player.getPersistentData().getInt(NBT_TICK_KEY);
    }

    public static void setTickCounter(Player player, int value) {
        player.getPersistentData().putInt(NBT_TICK_KEY, Math.max(0, value));
    }

    public static void tick(Player player) {
        if (player.level().isClientSide)
            return;
        CompoundTag data = player.getPersistentData();
        int intervalTicks = getRegenIntervalTicks(player);
        if (intervalTicks <= 0)
            return;
        int tick = data.getInt(NBT_TICK_KEY) + 1;
        if (tick >= intervalTicks) {
            tick = 0;
            int regen = OririConfig.COMMON.mana.regenAmount.get();
            int before = getMana(player);
            if (before < getMaxMana(player)) {
                setMana(player, before + regen);
            }
        }
        data.putInt(NBT_TICK_KEY, tick);
    }

    public static void setRegenIntervalSeconds(Player player, int seconds) {
        int clamped = clamp(seconds, 0, 3600);
        player.getPersistentData().putInt(NBT_REGEN_INTERVAL_KEY, clamped);
    }

    public static int getRegenIntervalSeconds(Player player) {
        return getRegenIntervalTicks(player) / 20;
    }

    public static int getRegenIntervalTicks(Player player) {
        CompoundTag data = player.getPersistentData();
        int baseInterval = data.contains(NBT_REGEN_INTERVAL_KEY)
                ? data.getInt(NBT_REGEN_INTERVAL_KEY)
                : OririConfig.COMMON.mana.regenIntervalSeconds.get();

        int baseTicks = baseInterval * 20;

        var registryAccess = player.level().registryAccess();
        var regenEnchantOpt = registryAccess.lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .flatMap(reg -> reg.get(ModEnchantments.MANA_REGENERATION));

        int enchantCount = 0;
        if (regenEnchantOpt.isPresent()) {
            var regenEnchant = regenEnchantOpt.get();
            for (ItemStack armor : player.getArmorSlots()) {
                if (!armor.isEmpty() && EnchantmentHelper.getItemEnchantmentLevel(regenEnchant, armor) > 0) {
                    enchantCount++;
                }
            }
        }

        float enchantMultiplier = 1.0f;
        if (enchantCount > 0) {
            // Speed up regen by 10% per armor piece with the enchantment:
            enchantMultiplier = Math.max(0.1f, 1.0f - (0.10f * enchantCount));
        }

        float effectMultiplier = 1.0f;
        var regenEffectInstance = player.getEffect(net.ganyusbathwater.oririmod.effect.ModEffects.MANA_REGENERATION_EFFECT);
        if (regenEffectInstance != null) {
            int amplifier = regenEffectInstance.getAmplifier();
            effectMultiplier = 1.0f / (amplifier + 2);
        }

        float arcanaMultiplier = hasArcanaMastery(player) ? ARCANA_MASTERY_REGEN_MULTIPLIER : 1.0f;
        int wishManaStacks = getWishManaRegenStacks(player);
        float wishMultiplier = wishManaStacks > 0 ? (1.0f / (1.0f + 0.5f * wishManaStacks)) : 1.0f;
        float raceMultiplier = net.ganyusbathwater.oririmod.race.RaceHelper.hasRace(player, net.ganyusbathwater.oririmod.race.PlayerRace.FAIRY)
                ? (1.0f / 3.0f) : 1.0f;

        return Math.max(1, Math.round(baseTicks * enchantMultiplier * effectMultiplier * arcanaMultiplier * wishMultiplier * raceMultiplier));
    }

    public static void resetRegenIntervalSeconds(Player player) {
        player.getPersistentData().remove(NBT_REGEN_INTERVAL_KEY);
    }

    public static void setMaxManaClient(Player player, int maxMana) {
        if (!player.level().isClientSide) {
            setMaxMana(player, maxMana);
            return;
        }
        int clampedMax = clamp(maxMana, 100, 100000);
        CompoundTag data = player.getPersistentData();
        data.putInt(NBT_MAX_KEY, clampedMax);
        int cur = data.getInt(NBT_KEY);
        if (cur > clampedMax) {
            data.putInt(NBT_KEY, clampedMax);
        }
    }

    public static void setManaClient(Player player, int mana) {
        if (!player.level().isClientSide) {
            setMana(player, mana);
            return;
        }
        int clamped = clamp(mana, 0, getMaxMana(player));
        player.getPersistentData().putInt(NBT_KEY, clamped);
    }
}