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
        public static final TagKey<Block> INCORRECT_FOR_SEPSIS_TOOL = createTag("incorrect_for_sepsis_tool");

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
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> SCARLET_BOSS_OR_MINIBOSS = createTag("scarlet_boss_or_miniboss");
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> SCARLET_VARIANT_IMMUNE = createTag("scarlet_variant_immune");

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

        public static boolean isScarletBossOrMiniboss(net.minecraft.world.entity.Entity entity) {
            return entity != null && (entity.getType().is(SCARLET_BOSS_OR_MINIBOSS) || entity.getType().is(BOSSES));
        }

        public static boolean isScarletVariantImmune(net.minecraft.world.entity.Entity entity) {
            return entity != null && (entity.getType().is(SCARLET_VARIANT_IMMUNE)
                    || isScarletBossOrMiniboss(entity)
                    || isMachine(entity));
        }
    }

    public static class Biomes {
        public static final TagKey<net.minecraft.world.level.biome.Biome> IS_SCARLET_BIOME = TagKey.create(
                net.minecraft.core.registries.Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "is_scarlet_biome")
        );
    }
}
