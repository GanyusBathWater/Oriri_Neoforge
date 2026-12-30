package net.ganyusbathwater.oririmod.item.custom;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.ganyusbathwater.oririmod.item.ModItems;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

public class ModArmorMaterials {
    public static final Holder<ArmorMaterial> CRYSTAL_ARMOR_MATERIAL = registerArmorMaterial("crystal_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                // the int is the defense value
                attribute.put(ArmorItem.Type.BOOTS, 5);
                attribute.put(ArmorItem.Type.LEGGINGS, 8);
                attribute.put(ArmorItem.Type.CHESTPLATE, 10);
                attribute.put(ArmorItem.Type.HELMET, 5);
                attribute.put(ArmorItem.Type.BODY, 4);
            }), 25, 3.5f, 0.2f, () -> Ingredient.of(ModItems.CRYSTAL_INGOT.get()));

    public static final Holder<ArmorMaterial> ANCIENT_ARMOR_MATERIAL = registerArmorMaterial("ancient_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                attribute.put(ArmorItem.Type.BOOTS, 4);
                attribute.put(ArmorItem.Type.LEGGINGS, 7);
                attribute.put(ArmorItem.Type.CHESTPLATE, 9);
                attribute.put(ArmorItem.Type.HELMET, 4);
                attribute.put(ArmorItem.Type.BODY, 4);
            }), 20, 3f, 0.15f, () -> Ingredient.of(ModItems.ANCIENT_INGOT.get()));

    public static final Holder<ArmorMaterial> BLUE_ICE_ARMOR_MATERIAL = registerArmorMaterial("blue_ice_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                attribute.put(ArmorItem.Type.BOOTS, 2);
                attribute.put(ArmorItem.Type.LEGGINGS, 6);
                attribute.put(ArmorItem.Type.CHESTPLATE, 7);
                attribute.put(ArmorItem.Type.HELMET, 3);
                attribute.put(ArmorItem.Type.BODY, 4);
            }), 12, 0f, 0f, () -> Ingredient.of(ModItems.BLUE_ICE_INGOT.get()));

    public static final Holder<ArmorMaterial> GILDED_NETHERRITE_ARMOR_MATERIAL = registerArmorMaterial(
            "gilded_netherite_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                attribute.put(ArmorItem.Type.BOOTS, 4);
                attribute.put(ArmorItem.Type.LEGGINGS, 6);
                attribute.put(ArmorItem.Type.CHESTPLATE, 8);
                attribute.put(ArmorItem.Type.HELMET, 4);
                attribute.put(ArmorItem.Type.BODY, 4);
            }), 15, 3f, 0.1f, () -> Ingredient.of(ModItems.GILDED_NETHERRITE_INGOT.get()));

    public static final Holder<ArmorMaterial> MOLTEN_ARMOR_MATERIAL = registerArmorMaterial("molten_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                attribute.put(ArmorItem.Type.BOOTS, 3);
                attribute.put(ArmorItem.Type.LEGGINGS, 6);
                attribute.put(ArmorItem.Type.CHESTPLATE, 8);
                attribute.put(ArmorItem.Type.HELMET, 3);
                attribute.put(ArmorItem.Type.BODY, 4);
            }), 15, 2f, 0f, () -> Ingredient.of(ModItems.MOLTEN_INGOT.get()));

    public static final Holder<ArmorMaterial> PRISMARINE_ARMOR_MATERIAL = registerArmorMaterial("prismarine_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                attribute.put(ArmorItem.Type.BOOTS, 3);
                attribute.put(ArmorItem.Type.LEGGINGS, 6);
                attribute.put(ArmorItem.Type.CHESTPLATE, 8);
                attribute.put(ArmorItem.Type.HELMET, 3);
                attribute.put(ArmorItem.Type.BODY, 4);
            }), 12, 1f, 0f, () -> Ingredient.of(ModItems.PRISMARINE_IRON_INGOT.get()));

    public static final Holder<ArmorMaterial> SEPSIS_ARMOR_MATERIAL = registerArmorMaterial("sepsis_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                attribute.put(ArmorItem.Type.BOOTS, 4);
                attribute.put(ArmorItem.Type.LEGGINGS, 7);
                attribute.put(ArmorItem.Type.CHESTPLATE, 9);
                attribute.put(ArmorItem.Type.HELMET, 4);
                attribute.put(ArmorItem.Type.BODY, 4);
            }), 18, 3.25f, 0.12f, () -> Ingredient.of(ModItems.SEPSIS_INGOT.get()));

    public static final Holder<ArmorMaterial> DRAGON_IRON_ARMOR_MATERIAL = registerArmorMaterial("dragon_iron_armor",
            Util.make(new EnumMap<>(ArmorItem.Type.class), attribute -> {
                attribute.put(ArmorItem.Type.BOOTS, 6);
                attribute.put(ArmorItem.Type.LEGGINGS, 10);
                attribute.put(ArmorItem.Type.CHESTPLATE, 13);
                attribute.put(ArmorItem.Type.HELMET, 6);
                attribute.put(ArmorItem.Type.BODY, 5);
            }), 31, 4.4f, 0.25f, () -> Ingredient.of(ModItems.DRAGON_IRON_INGOT.get()));

    private static Holder<ArmorMaterial> registerArmorMaterial(String name,
            EnumMap<ArmorItem.Type, Integer> typeProtection, int enchantability, float toughness,
            float knockbackResistance, Supplier<Ingredient> ingredient) {
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, name);
        Holder<SoundEvent> equipSound = SoundEvents.ARMOR_EQUIP_NETHERITE;
        List<ArmorMaterial.Layer> layers = List.of(new ArmorMaterial.Layer(location));

        EnumMap<ArmorItem.Type, Integer> typeMap = new EnumMap<>(ArmorItem.Type.class);
        for (ArmorItem.Type type : ArmorItem.Type.values()) {
            typeMap.put(type, typeProtection.get(type));
        }

        return Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, location, new ArmorMaterial(typeProtection,
                enchantability, equipSound, ingredient, layers, toughness, knockbackResistance));
    }
}