package net.ganyusbathwater.oririmod.worldgen;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.worldgen.processor.CeilingChainProcessor;
import net.ganyusbathwater.oririmod.worldgen.processor.ElysianOreClusterProcessor;
import net.ganyusbathwater.oririmod.worldgen.processor.LootTableChestProcessor;
import net.ganyusbathwater.oririmod.worldgen.processor.OutpostTerrainBlendProcessor;
import net.ganyusbathwater.oririmod.worldgen.processor.PandemoniaSpawnProcessor;
import net.ganyusbathwater.oririmod.worldgen.processor.PandemoniusSpawnProcessor;
import net.ganyusbathwater.oririmod.worldgen.processor.StructureFogProcessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModStructureProcessors {
    public static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = 
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, OririMod.MOD_ID);

    public static final Supplier<StructureProcessorType<LootTableChestProcessor>> LOOT_CHEST_PROCESSOR = 
            PROCESSORS.register("loot_chest_processor", () -> () -> LootTableChestProcessor.CODEC);

    public static final Supplier<StructureProcessorType<OutpostTerrainBlendProcessor>> OUTPOST_TERRAIN_BLEND =
            PROCESSORS.register("outpost_terrain_blend", () -> () -> OutpostTerrainBlendProcessor.CODEC);

    public static final Supplier<StructureProcessorType<StructureFogProcessor>> STRUCTURE_FOG =
            PROCESSORS.register("structure_fog", () -> () -> StructureFogProcessor.CODEC);

    public static final Supplier<StructureProcessorType<PandemoniusSpawnProcessor>> PANDEMONIUS_SPAWN =
            PROCESSORS.register("pandemonius_spawn", () -> () -> PandemoniusSpawnProcessor.CODEC);

    public static final Supplier<StructureProcessorType<PandemoniaSpawnProcessor>> PANDEMONIA_SPAWN =
            PROCESSORS.register("pandemonia_spawn", () -> () -> PandemoniaSpawnProcessor.CODEC);

    public static final Supplier<StructureProcessorType<CeilingChainProcessor>> CEILING_CHAIN =
            PROCESSORS.register("ceiling_chain", () -> () -> CeilingChainProcessor.CODEC);

    public static final Supplier<StructureProcessorType<ElysianOreClusterProcessor>> ELYSIAN_ORE_CLUSTER =
            PROCESSORS.register("elysian_ore_cluster", () -> () -> ElysianOreClusterProcessor.CODEC);

    public static void register(IEventBus eventBus) {
        PROCESSORS.register(eventBus);
    }
}
