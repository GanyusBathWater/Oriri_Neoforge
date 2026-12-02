package net.ganyusbathwater.oririmod.item.custom.consumable;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.ganyusbathwater.oririmod.network.packet.SyncConsumedFoodsPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Manages one-time permanent bonuses granted by OririMod's special consumables,
 * ensuring the items remain always eatable for hunger & saturation while
 * granting their permanent stat/slot/mana buff strictly once per player
 * (persisting across death and syncing to client tooltips).
 */
public final class PermanentConsumableManager {

    public static final ResourceLocation FIRST_APPLE_SLOT_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "vestiges_unlock_apple");
    public static final ResourceLocation DRAGON_FRUIT_SLOT_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "vestiges_unlock");
    public static final ResourceLocation DRAGON_FRUIT_MARKER_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "dragon_fruit_luck");
    public static final ResourceLocation BLOOD_LOTUS_HEALTH_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "blood_lotus_health_boost");
    public static final ResourceLocation CALCIUM_CURRANT_SAFE_FALL_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "calcium_currant_safe_fall_boost");
    public static final ResourceLocation DEVIL_FRUIT_ENTITY_RANGE_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "devil_fruit_entity_range_boost");
    public static final ResourceLocation DEVIL_FRUIT_BLOCK_RANGE_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "devil_fruit_block_range_boost");
    public static final ResourceLocation FOUR_LEAF_CLOVER_LUCK_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "four_leaf_clover_luck_boost");
    public static final ResourceLocation IRON_ROOTS_ARMOR_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "iron_roots_armor_boost");
    public static final ResourceLocation MIRACLE_SEAWEED_OXYGEN_ID =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "miracle_seaweed_oxygen_boost");

    public enum PermanentFood {
        THE_FIRST_APPLE("eaten_the_first_apple"),
        EONIC_DRAGON_FRUIT("eaten_dragon_fruit"),
        BLOOD_LOTUS("eaten_blood_lotus"),
        CALCIUM_CURRANT("eaten_calcium_currant"),
        DEVIL_FRUIT("eaten_devil_fruit"),
        FOUR_LEAF_CLOVER("eaten_four_leaf_clover"),
        IRON_ROOTS("eaten_iron_roots"),
        MAGIC_MUSHROOM("eaten_magic_mushroom"),
        MIRACLE_SEAWEED("eaten_miracle_seaweed");

        private final String nbtKey;

        PermanentFood(String nbtKey) {
            this.nbtKey = nbtKey;
        }

        public String nbtKey() {
            return nbtKey;
        }

        public int bit() {
            return 1 << ordinal();
        }
    }

    private static volatile int clientClaimedMask = 0;

    private PermanentConsumableManager() {
    }

    public static void updateClientMask(int mask) {
        clientClaimedMask = mask;
    }

    public static boolean hasClaimedOnClient(PermanentFood food) {
        return (clientClaimedMask & food.bit()) != 0;
    }

    public static boolean hasClaimed(Player player, PermanentFood food) {
        if (player == null) {
            return false;
        }
        if (player.level().isClientSide()) {
            if ((clientClaimedMask & food.bit()) != 0) {
                return true;
            }
            return hasModifierIndicator(player, food);
        }

        CompoundTag data = player.getPersistentData();
        if (data.getBoolean(food.nbtKey())) {
            return true;
        }
        // Backward compatibility for pre-existing worlds where BloodLotus only added the attribute modifier
        if (food == PermanentFood.BLOOD_LOTUS && hasModifierIndicator(player, food)) {
            data.putBoolean(food.nbtKey(), true);
            return true;
        }
        return false;
    }

    private static boolean hasModifierIndicator(Player player, PermanentFood food) {
        return switch (food) {
            case BLOOD_LOTUS -> hasAttrMod(player, Attributes.MAX_HEALTH, BLOOD_LOTUS_HEALTH_ID);
            case CALCIUM_CURRANT -> hasAttrMod(player, Attributes.SAFE_FALL_DISTANCE, CALCIUM_CURRANT_SAFE_FALL_ID);
            case DEVIL_FRUIT -> hasAttrMod(player, Attributes.ENTITY_INTERACTION_RANGE, DEVIL_FRUIT_ENTITY_RANGE_ID)
                    || hasAttrMod(player, Attributes.BLOCK_INTERACTION_RANGE, DEVIL_FRUIT_BLOCK_RANGE_ID);
            case FOUR_LEAF_CLOVER -> hasAttrMod(player, Attributes.LUCK, FOUR_LEAF_CLOVER_LUCK_ID);
            case IRON_ROOTS -> hasAttrMod(player, Attributes.ARMOR, IRON_ROOTS_ARMOR_ID);
            case MIRACLE_SEAWEED -> hasAttrMod(player, Attributes.OXYGEN_BONUS, MIRACLE_SEAWEED_OXYGEN_ID);
            case EONIC_DRAGON_FRUIT -> hasAttrMod(player, Attributes.LUCK, DRAGON_FRUIT_MARKER_ID);
            default -> false;
        };
    }

    private static boolean hasAttrMod(
            Player player,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            ResourceLocation id
    ) {
        AttributeInstance inst = player.getAttribute(attr);
        return inst != null && inst.getModifier(id) != null;
    }

    public static void tryGrantOnce(Player player, PermanentFood food) {
        if (player.level().isClientSide() || hasClaimed(player, food)) {
            return;
        }

        player.getPersistentData().putBoolean(food.nbtKey(), true);
        applyEffectForFood(player, food, true);

        if (player instanceof ServerPlayer sp) {
            syncToClient(sp);
        }
    }

    private static void applyEffectForFood(Player player, PermanentFood food, boolean firstTimeGrant) {
        switch (food) {
            case THE_FIRST_APPLE -> ensureVestigeSlotModifier(player, FIRST_APPLE_SLOT_ID);
            case EONIC_DRAGON_FRUIT -> {
                ensureVestigeSlotModifier(player, DRAGON_FRUIT_SLOT_ID);
                ensureAttrMod(player, Attributes.LUCK, DRAGON_FRUIT_MARKER_ID, 0.0, AttributeModifier.Operation.ADD_VALUE);
            }
            case BLOOD_LOTUS -> {
                boolean added = ensureAttrMod(player, Attributes.MAX_HEALTH, BLOOD_LOTUS_HEALTH_ID, 4.0, AttributeModifier.Operation.ADD_VALUE);
                if (firstTimeGrant && added) {
                    player.heal(4.0F);
                }
            }
            case CALCIUM_CURRANT -> ensureAttrMod(player, Attributes.SAFE_FALL_DISTANCE, CALCIUM_CURRANT_SAFE_FALL_ID, 3.0, AttributeModifier.Operation.ADD_VALUE);
            case DEVIL_FRUIT -> {
                ensureAttrMod(player, Attributes.ENTITY_INTERACTION_RANGE, DEVIL_FRUIT_ENTITY_RANGE_ID, 1.0, AttributeModifier.Operation.ADD_VALUE);
                ensureAttrMod(player, Attributes.BLOCK_INTERACTION_RANGE, DEVIL_FRUIT_BLOCK_RANGE_ID, 1.0, AttributeModifier.Operation.ADD_VALUE);
            }
            case FOUR_LEAF_CLOVER -> ensureAttrMod(player, Attributes.LUCK, FOUR_LEAF_CLOVER_LUCK_ID, 5.0, AttributeModifier.Operation.ADD_VALUE);
            case IRON_ROOTS -> ensureAttrMod(player, Attributes.ARMOR, IRON_ROOTS_ARMOR_ID, 2.0, AttributeModifier.Operation.ADD_VALUE);
            case MAGIC_MUSHROOM -> {
                if (firstTimeGrant) {
                    int currentMaxMana = ModManaUtil.getMaxMana(player);
                    ModManaUtil.setMaxMana(player, currentMaxMana + 25);
                }
            }
            case MIRACLE_SEAWEED -> ensureAttrMod(player, Attributes.OXYGEN_BONUS, MIRACLE_SEAWEED_OXYGEN_ID, 2.0, AttributeModifier.Operation.ADD_VALUE);
        }
    }

    private static boolean ensureAttrMod(
            Player player,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            ResourceLocation id,
            double amount,
            AttributeModifier.Operation op
    ) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst != null && inst.getModifier(id) == null) {
            inst.addPermanentModifier(new AttributeModifier(id, amount, op));
            return true;
        }
        return false;
    }

    private static void ensureVestigeSlotModifier(Player player, ResourceLocation modifierId) {
        CuriosApi.getCuriosInventory(player).ifPresent(inventory -> {
            var handlerOpt = inventory.getStacksHandler("vestiges");
            if (handlerOpt.isPresent()) {
                var modifiers = handlerOpt.get().getModifiers();
                if (!modifiers.containsKey(modifierId)) {
                    inventory.addPermanentSlotModifier("vestiges", modifierId, 1, AttributeModifier.Operation.ADD_VALUE);
                }
            } else {
                inventory.addPermanentSlotModifier("vestiges", modifierId, 1, AttributeModifier.Operation.ADD_VALUE);
            }
        });
    }

    public static void copyPersistentData(Player oldPlayer, Player newPlayer) {
        CompoundTag oldData = oldPlayer.getPersistentData();
        CompoundTag newData = newPlayer.getPersistentData();
        for (PermanentFood food : PermanentFood.values()) {
            if (oldData.getBoolean(food.nbtKey()) || hasModifierIndicator(oldPlayer, food)) {
                newData.putBoolean(food.nbtKey(), true);
            }
        }
    }

    public static void reapplyAndSync(ServerPlayer sp) {
        for (PermanentFood food : PermanentFood.values()) {
            if (hasClaimed(sp, food)) {
                applyEffectForFood(sp, food, false);
            }
        }
        syncToClient(sp);
    }

    public static void syncToClient(ServerPlayer sp) {
        int mask = 0;
        for (PermanentFood food : PermanentFood.values()) {
            if (hasClaimed(sp, food)) {
                mask |= food.bit();
            }
        }
        PacketDistributor.sendToPlayer(sp, new SyncConsumedFoodsPayload(mask));
    }
}
