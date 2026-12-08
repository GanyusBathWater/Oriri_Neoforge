package net.ganyusbathwater.oririmod.util;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public class ModTags {

    public static class Blocks {
        public static final TagKey<Block> ELDERWOODS_PROTECTED_STRUCTURE_BLOCKS = createTag(
                "elderwoods_protected_structure_blocks");
        public static final TagKey<Block> ORES = createTag("ores");
        public static final TagKey<Block> SNOW_BOOTS_VALID_BLOCKS = createTag("snow_boots_valid_blocks");

        private static TagKey<Block> createTag(String name) {
            return BlockTags.create(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, name));
        }
    }

    public static class Enchantments {
        public static final TagKey<net.minecraft.world.item.enchantment.Enchantment> ELEMENTAL = createTag("elemental");

        private static TagKey<net.minecraft.world.item.enchantment.Enchantment> createTag(String name) {
            return TagKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT,
                    ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, name));
        }
    }

    public static class Items {
        public static final TagKey<Item> MANA_WEAPONS = createTag("mana_weapons");
        public static final TagKey<Item> DUNGEON_ITEMS = createTag("dungeon_items");
        public static final TagKey<Item> SHIELDS = createTag("shields");

        private static TagKey<Item> createTag(String name) {
            return ItemTags.create(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, name));
        }
    }

    public static class Entities {
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> MACHINES = createTag("machines");
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> DEMI_HUMANS = createTag("demi_humans");
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> NOXUS_MOBS = createTag("noxus_mobs");
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> MONSTERS = createTag("monsters");
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> BOSSES = createTag("bosses");

        private static TagKey<net.minecraft.world.entity.EntityType<?>> createTag(String name) {
            return net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, name)
            );
        }

        public static boolean isMachine(net.minecraft.world.entity.Entity entity) {
            return entity != null && entity.getType().is(MACHINES);
        }

        public static boolean isDemiHuman(net.minecraft.world.entity.Entity entity) {
            return entity != null && entity.getType().is(DEMI_HUMANS);
        }

        public static boolean isNoxus(net.minecraft.world.entity.Entity entity) {
            return entity != null && (entity.getType().is(NOXUS_MOBS) || entity.getPersistentData().getBoolean("IsNoxusMob"));
        }

        public static boolean isMonster(net.minecraft.world.entity.Entity entity) {
            if (entity == null) return false;
            if (entity.getType().is(MONSTERS)) return true;
            if (isMachine(entity) || isDemiHuman(entity) || isNoxus(entity)) return false;
            return entity instanceof net.minecraft.world.entity.monster.Monster;
        }
    }
}
