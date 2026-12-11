package net.ganyusbathwater.oririmod.loot;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.OririMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public class ModLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, OririMod.MOD_ID);

    public static final Supplier<MapCodec<AddLootTableModifier>> ADD_LOOT_TABLE =
            LOOT_MODIFIER_SERIALIZERS.register("add_loot_table", () -> AddLootTableModifier.CODEC);
            
    public static final Supplier<MapCodec<AddMobLootModifier>> ADD_MOB_LOOT =
            LOOT_MODIFIER_SERIALIZERS.register("add_mob_loot", () -> AddMobLootModifier.CODEC);

    public static final Supplier<MapCodec<AddPassiveMobLootModifier>> ADD_PASSIVE_MOB_LOOT =
            LOOT_MODIFIER_SERIALIZERS.register("add_passive_mob_loot", () -> AddPassiveMobLootModifier.CODEC);

    public static final Supplier<MapCodec<AddBlockTagLootModifier>> ADD_BLOCK_TAG_LOOT =
            LOOT_MODIFIER_SERIALIZERS.register("add_block_tag_loot", () -> AddBlockTagLootModifier.CODEC);

    public static final Supplier<MapCodec<DryadCropLootModifier>> DRYAD_CROP_LOOT =
            LOOT_MODIFIER_SERIALIZERS.register("dryad_crop_loot", () -> DryadCropLootModifier.CODEC);

    public static void register(IEventBus eventBus) {
        LOOT_MODIFIER_SERIALIZERS.register(eventBus);
    }
}
