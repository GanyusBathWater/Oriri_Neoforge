package net.ganyusbathwater.oririmod.datagen;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

public class ModBiomeTagsProvider extends BiomeTagsProvider {

    public ModBiomeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> provider, @Nullable ExistingFileHelper existingFileHelper) {
        super(output, provider, OririMod.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        this.tag(ModTags.Biomes.IS_SCARLET_BIOME)
                .addOptional(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_swamp"))
                .addOptional(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_forest"))
                .addOptional(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_karst"))
                .addOptional(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_caves"))
                .addOptional(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "abscess_caves"));
    }
}
