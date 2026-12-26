package net.ganyusbathwater.oririmod.datagen;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

public class ModEntityTypeTagsProvider extends EntityTypeTagsProvider {

    public static final TagKey<EntityType<?>> CAVE_MOBS = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "cave_mobs"));

    public ModEntityTypeTagsProvider(PackOutput pOutput, CompletableFuture<HolderLookup.Provider> pProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(pOutput, pProvider, OririMod.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider pProvider) {
        this.tag(CAVE_MOBS)
                .add(EntityType.ZOMBIE)
                .add(EntityType.SKELETON)
                .add(EntityType.CREEPER)
                .add(EntityType.SPIDER)
                .add(EntityType.CAVE_SPIDER)
                .add(EntityType.SLIME);

        this.tag(EntityTypeTags.AQUATIC)
                .add(ModEntities.SILENT_CLAM.get());

        this.tag(EntityTypeTags.CAN_BREATHE_UNDER_WATER)
                .add(ModEntities.SILENT_CLAM.get())
                .add(ModEntities.MERMAID.get())
                .add(ModEntities.SILENT_NEREID.get());

        // ── OririMod Multi-Classifications ──────────────────────────────────
        this.tag(ModTags.Entities.MACHINES)
                .add(ModEntities.EYE_OF_DESOLATION.get())
                .add(ModEntities.PATIENTIA.get());

        this.tag(ModTags.Entities.DEMI_HUMANS)
                .add(ModEntities.MERMAID.get())
                .add(ModEntities.SILENT_NEREID.get())
                .add(ModEntities.LAMIA.get())
                .add(ModEntities.REX_ARANEA.get())
                .add(ModEntities.DRYAD.get())
                .add(ModEntities.FAIRY.get())
                .add(ModEntities.DEVIARTRAS.get());

        this.tag(ModTags.Entities.NOXUS_MOBS)
                .add(ModEntities.NOXUS_KNIGHT.get())
                .add(ModEntities.NOXUS_GENERAL.get())
                .add(ModEntities.NOXUS_PALADIN.get())
                .add(ModEntities.NOXUS_CULTIST.get())
                .add(ModEntities.BLIZZA.get())
                .add(ModEntities.DEVIARTRAS.get())
                .add(ModEntities.PATIENTIA.get());

        this.tag(ModTags.Entities.MONSTERS)
                .add(ModEntities.FIRE_ZOMBIE.get())
                .add(ModEntities.SPORE_ZOMBIE.get())
                .add(ModEntities.LOADED_BLAZE.get())
                .add(ModEntities.SPLINTER_SPIDER.get())
                .add(ModEntities.SPORE_BLOSSOM.get())
                .add(ModEntities.VENOMOUS_PLANT.get());

        this.tag(ModTags.Entities.BOSSES)
                .add(ModEntities.BLIZZA.get())
                .add(ModEntities.DEVIARTRAS.get())
                .add(ModEntities.PATIENTIA.get())
                .add(ModEntities.PANDEMONIUS.get())
                .add(ModEntities.PANDEMONIA.get())
                .add(ModEntities.PANDEMONIA_EYE.get())
                .add(ModEntities.PANDEMONIA_CRYSTAL.get());

        // Bosses & Minibosses: cannot reach Scarlet Sickness Level 4 (Anti-Heal) and cannot spawn as Scarlet-infected variants
        this.tag(ModTags.Entities.SCARLET_BOSS_OR_MINIBOSS)
                .addTag(ModTags.Entities.BOSSES)
                .add(EntityType.ENDER_DRAGON)
                .add(EntityType.WITHER)
                .add(EntityType.ELDER_GUARDIAN)
                .add(ModEntities.REX_ARANEA.get())
                .add(ModEntities.NOXUS_GENERAL.get())
                .add(ModEntities.NOXUS_PALADIN.get())
                .add(ModEntities.DUNGEON_KEEPER.get())
                .addOptionalTag(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES.location());

        // Immune to becoming a Scarlet-infected variant (bosses/minibosses + robots/golems + non-biological armor stands)
        this.tag(ModTags.Entities.SCARLET_VARIANT_IMMUNE)
                .addTag(ModTags.Entities.SCARLET_BOSS_OR_MINIBOSS)
                .addTag(ModTags.Entities.MACHINES)
                .add(EntityType.IRON_GOLEM)
                .add(EntityType.SNOW_GOLEM)
                .add(EntityType.ARMOR_STAND);

        // Vanilla Illager / Pillager classification for Blizza
        this.tag(EntityTypeTags.ILLAGER)
                .add(ModEntities.BLIZZA.get());
        this.tag(EntityTypeTags.ILLAGER_FRIENDS)
                .add(ModEntities.BLIZZA.get());

        // Vanilla Machine-style innate immunities
        this.tag(EntityTypeTags.IGNORES_POISON_AND_REGEN)
                .add(ModEntities.EYE_OF_DESOLATION.get())
                .add(ModEntities.PATIENTIA.get());
        this.tag(EntityTypeTags.IMMUNE_TO_OOZING)
                .add(ModEntities.EYE_OF_DESOLATION.get())
                .add(ModEntities.PATIENTIA.get());
        this.tag(EntityTypeTags.IMMUNE_TO_INFESTED)
                .add(ModEntities.EYE_OF_DESOLATION.get())
                .add(ModEntities.PATIENTIA.get());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES)
                .add(ModEntities.EYE_OF_DESOLATION.get())
                .add(ModEntities.PATIENTIA.get());
    }
}
