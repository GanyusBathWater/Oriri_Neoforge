package net.ganyusbathwater.oririmod.block.entity;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.block.custom.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister
            .create(Registries.BLOCK_ENTITY_TYPE, OririMod.MOD_ID);

    public static final Supplier<BlockEntityType<EquinoxTableBlockEntity>> EQUINOX_TABLE = BLOCK_ENTITIES.register(
            "equinox_table",
            () -> BlockEntityType.Builder.of(EquinoxTableBlockEntity::new,
                    ModBlocks.EQUINOX_TABLE.get()).build(null));

    public static final Supplier<BlockEntityType<RevivalShrineBlockEntity>> REVIVAL_SHRINE = BLOCK_ENTITIES.register(
            "revival_shrine",
            () -> BlockEntityType.Builder.of(RevivalShrineBlockEntity::new,
                    ModBlocks.REVIVAL_SHRINE.get()).build(null));

    public static final Supplier<BlockEntityType<TeleporterBlockEntity>> TELEPORTER = BLOCK_ENTITIES.register(
            "teleporter",
            () -> BlockEntityType.Builder.of(TeleporterBlockEntity::new,
                    ModBlocks.TELEPORTER_BLOCK.get()).build(null));

    public static final Supplier<BlockEntityType<ForcefieldEmitterBlockEntity>> FORCEFIELD_EMITTER = BLOCK_ENTITIES.register(
            "forcefield_emitter",
            () -> BlockEntityType.Builder.of(ForcefieldEmitterBlockEntity::new,
                    ModBlocks.REPELLENT_FORCEFIELD_EMITTER.get(),
                    ModBlocks.ATTRACTING_FORCEFIELD_EMITTER.get(),
                    ModBlocks.PROTECTION_FORCEFIELD_EMITTER.get(),
                    ModBlocks.ANTI_GRIEF_FORCEFIELD_EMITTER.get(),
                    ModBlocks.MODIFIER_FORCEFIELD_EMITTER.get()).build(null));

    public static final Supplier<BlockEntityType<ModSignBlockEntity>> MOD_SIGN = BLOCK_ENTITIES.register(
            "mod_sign",
            () -> BlockEntityType.Builder.of(ModSignBlockEntity::new,
                    ModBlocks.ELDER_SIGN.get(), ModBlocks.ELDER_WALL_SIGN.get(),
                    ModBlocks.SCARLET_SIGN.get(), ModBlocks.SCARLET_WALL_SIGN.get(),
                    ModBlocks.ABYSS_CROWN_SIGN.get(), ModBlocks.ABYSS_CROWN_WALL_SIGN.get(),
                    ModBlocks.EPOCH_SIGN.get(), ModBlocks.EPOCH_WALL_SIGN.get(),
                    ModBlocks.ELDER_PINE_SIGN.get(), ModBlocks.ELDER_PINE_WALL_SIGN.get(),
                    ModBlocks.VILE_SIGN.get(), ModBlocks.VILE_WALL_SIGN.get()).build(null));

    public static final Supplier<BlockEntityType<ModHangingSignBlockEntity>> MOD_HANGING_SIGN = BLOCK_ENTITIES.register(
            "mod_hanging_sign",
            () -> BlockEntityType.Builder.of(ModHangingSignBlockEntity::new,
                    ModBlocks.ELDER_HANGING_SIGN.get(), ModBlocks.ELDER_WALL_HANGING_SIGN.get(),
                    ModBlocks.SCARLET_HANGING_SIGN.get(), ModBlocks.SCARLET_WALL_HANGING_SIGN.get(),
                    ModBlocks.ABYSS_CROWN_HANGING_SIGN.get(), ModBlocks.ABYSS_CROWN_WALL_HANGING_SIGN.get(),
                    ModBlocks.EPOCH_HANGING_SIGN.get(), ModBlocks.EPOCH_WALL_HANGING_SIGN.get(),
                    ModBlocks.ELDER_PINE_HANGING_SIGN.get(), ModBlocks.ELDER_PINE_WALL_HANGING_SIGN.get(),
                    ModBlocks.VILE_HANGING_SIGN.get(), ModBlocks.VILE_WALL_HANGING_SIGN.get()).build(null));

    public static final Supplier<BlockEntityType<BloodCapBlockEntity>> BLOOD_CAP_BE = BLOCK_ENTITIES.register(
            "blood_cap",
            () -> BlockEntityType.Builder.of(BloodCapBlockEntity::new,
                    ModBlocks.BLOOD_CAP_BLOCK.get()).build(null));

    public static final Supplier<BlockEntityType<GlowlingsBlockEntity>> GLOWLINGS_BE = BLOCK_ENTITIES.register(
            "glowlings",
            () -> BlockEntityType.Builder.of(GlowlingsBlockEntity::new,
                    ModBlocks.GLOWLINGS_BLOCK.get()).build(null));

    public static final Supplier<BlockEntityType<MoonshroomBlockEntity>> MOONSHROOM_BE = BLOCK_ENTITIES.register(
            "moonshroom",
            () -> BlockEntityType.Builder.of(MoonshroomBlockEntity::new,
                    ModBlocks.MOONSHROOM_BLOCK.get()).build(null));

    public static final Supplier<BlockEntityType<EmissiveClockerBlockEntity>> EMISSIVE_CLOCKER_BE = BLOCK_ENTITIES.register(
            "emissive_clocker",
            () -> BlockEntityType.Builder.of(EmissiveClockerBlockEntity::new,
                    ModBlocks.EMISSIVE_CLOCKER.get()).build(null));

    public static final Supplier<BlockEntityType<SoulHarvesterBlockEntity>> SOUL_HARVESTER_BE = BLOCK_ENTITIES.register(
            "soul_harvester",
            () -> BlockEntityType.Builder.of(SoulHarvesterBlockEntity::new,
                    ModBlocks.SOUL_HARVESTER.get()).build(null));

    public static final Supplier<BlockEntityType<FogSourceBlockEntity>> FOG_SOURCE_BE = BLOCK_ENTITIES.register(
            "fog_source",
            () -> BlockEntityType.Builder.of(FogSourceBlockEntity::new,
                    ModBlocks.FOG_SOURCE.get(),
                    ModBlocks.VOLUME_FOG_SOURCE.get(),
                    ModBlocks.DENSE_FOG_SOURCE.get()).build(null));

    public static final Supplier<BlockEntityType<StarSkyBlockEntity>> STAR_SKY_BE = BLOCK_ENTITIES.register(
            "star_sky_block",
            () -> BlockEntityType.Builder.of(StarSkyBlockEntity::new,
                    ModBlocks.STAR_SKY_BLOCK.get()).build(null));

    public static final Supplier<BlockEntityType<StarHerbBlockEntity>> STAR_HERB_BE = BLOCK_ENTITIES.register(
            "star_herb",
            () -> BlockEntityType.Builder.of(StarHerbBlockEntity::new,
                    ModBlocks.STAR_HERB.get(),
                    ModBlocks.POTTED_STAR_HERB.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
