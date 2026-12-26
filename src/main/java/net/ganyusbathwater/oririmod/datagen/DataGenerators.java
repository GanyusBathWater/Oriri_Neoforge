package net.ganyusbathwater.oririmod.datagen;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = OririMod.MOD_ID)
public class DataGenerators {
        @SubscribeEvent
        public static void gatherData(GatherDataEvent event) {
                DataGenerator generator = event.getGenerator();
                PackOutput packOutput = generator.getPackOutput();
                ExistingFileHelper existingFileHelper = event.getExistingFileHelper();
                CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();

                generator.addProvider(event.includeServer(), new LootTableProvider(packOutput, Collections.emptySet(),
                                List.of(
                                        new LootTableProvider.SubProviderEntry(ModBlockLootTableProvider::new, LootContextParamSets.BLOCK),
                                        new LootTableProvider.SubProviderEntry(ModChestLootTableProvider::new, LootContextParamSets.CHEST),
                                        new LootTableProvider.SubProviderEntry(ModEntityLootTableProvider::new, LootContextParamSets.ENTITY),
                                        new LootTableProvider.SubProviderEntry(ModInjectionLootTables.Chests::new, LootContextParamSets.CHEST),
                                        new LootTableProvider.SubProviderEntry(ModInjectionLootTables.Entities::new, LootContextParamSets.ENTITY),
                                        new LootTableProvider.SubProviderEntry(ModInjectionLootTables.Blocks::new, LootContextParamSets.BLOCK)
                                ),
                                lookupProvider));
                CompletableFuture<HolderLookup.Provider> datapackProvider = generator
                                .addProvider(event.includeServer(), new ModDatapackProvider(packOutput, lookupProvider))
                                .getRegistryProvider();

                generator.addProvider(event.includeServer(), new ModGlobalLootModifiersProvider(packOutput, lookupProvider));
                generator.addProvider(event.includeServer(), new ModRecipeProvider(packOutput, datapackProvider));

                BlockTagsProvider blockTagsProvider = new ModBlockTagProvider(packOutput, lookupProvider,
                                existingFileHelper);
                generator.addProvider(event.includeServer(), blockTagsProvider);
                generator.addProvider(event.includeServer(), new ModItemTagProvider(packOutput, lookupProvider,
                                blockTagsProvider.contentsGetter(), existingFileHelper));
                generator.addProvider(event.includeServer(), new ModFluidTagsProvider(packOutput, lookupProvider, existingFileHelper));
                generator.addProvider(event.includeServer(), new ModEntityTypeTagsProvider(packOutput, lookupProvider, existingFileHelper));
                generator.addProvider(event.includeServer(), new ModBiomeTagsProvider(packOutput, datapackProvider, existingFileHelper));

                generator.addProvider(event.includeServer(),
                                new ModDamageTypeTagsProvider(packOutput, datapackProvider, existingFileHelper));
                generator.addProvider(event.includeServer(),
                                new ModEnchantmentTagsProvider(packOutput, datapackProvider, existingFileHelper));

                generator.addProvider(event.includeServer(), new ModDataMapProvider(packOutput, lookupProvider));
                generator.addProvider(event.includeServer(),
                                new ModAdvancementProvider(packOutput, lookupProvider, existingFileHelper));

                generator.addProvider(event.includeClient(), new ModBlockStateProvider(packOutput, existingFileHelper));
                generator.addProvider(event.includeClient(),
                                new ModItemModelProvider(packOutput, OririMod.MOD_ID, existingFileHelper));
        }
}
