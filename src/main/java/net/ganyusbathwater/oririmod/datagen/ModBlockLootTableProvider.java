package net.ganyusbathwater.oririmod.datagen;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import java.util.Set;

public class ModBlockLootTableProvider extends BlockLootSubProvider {
    public ModBlockLootTableProvider(HolderLookup.Provider provider) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), provider);
    }

    @Override
    protected void generate() {

        dropSelf(ModBlocks.BLOOD_SLUDGE.get());
        dropSelf(ModBlocks.PUS_SLUDGE.get());
        dropSelf(ModBlocks.FLESH_STONE.get());
        dropSelf(ModBlocks.FLESH_STONE_STAIRS.get());
        add(ModBlocks.FLESH_STONE_SLAB.get(), block -> createSlabItemTable(ModBlocks.FLESH_STONE_SLAB.get()));
        dropSelf(ModBlocks.FLESH_STONE_WALL.get());
        dropSelf(ModBlocks.FLESH_STONE_PRESSURE_PLATE.get());
        dropSelf(ModBlocks.FLESH_STONE_BUTTON.get());
        dropSelf(ModBlocks.NECROTIC_FLESH_STONE.get());
        dropSelf(ModBlocks.NECROTIC_FLESH_STONE_STAIRS.get());
        add(ModBlocks.NECROTIC_FLESH_STONE_SLAB.get(), block -> createSlabItemTable(ModBlocks.NECROTIC_FLESH_STONE_SLAB.get()));
        dropSelf(ModBlocks.NECROTIC_FLESH_STONE_WALL.get());
        dropSelf(ModBlocks.NECROTIC_FLESH_STONE_PRESSURE_PLATE.get());
        dropSelf(ModBlocks.NECROTIC_FLESH_STONE_BUTTON.get());
        dropSelf(ModBlocks.SEPSIS_INGOT_BLOCK.get());
        dropSelf(ModBlocks.PURULENT_MEMBRANE.get());
        add(ModBlocks.SEPSIS_ORE_BLOCK.get(), block -> createOreDrop(block, net.ganyusbathwater.oririmod.item.ModItems.SEPSIS_ORE.get()));
        add(ModBlocks.PUS_VEINS.get(), block -> createMultifaceBlockDrops(block, HAS_SHEARS));
        add(ModBlocks.PUS_SAC_BUSH.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable()
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(ModBlocks.PUS_SAC_BUSH.get())))
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                .hasBlockStateProperties(block)
                                .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(net.ganyusbathwater.oririmod.block.custom.PusSacBushBlock.AGE,
                                                net.ganyusbathwater.oririmod.block.custom.PusSacBushBlock.MAX_AGE)))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.ganyusbathwater.oririmod.item.ModItems.PUS_SAC.get())
                                .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
                                        .setCount(net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(1.0F, 2.0F))))));
        dropSelf(ModBlocks.STAR_SKY_BLOCK.get());
        add(ModBlocks.ELDERBUSH_BLOCK.get(), block -> createSilkTouchOrShearsDispatchTable(
                block,
                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.ganyusbathwater.oririmod.item.ModItems.ELDERBERRY.get())
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                .hasBlockStateProperties(block)
                                .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(net.ganyusbathwater.oririmod.block.custom.ElderBerryBush.HAS_BERRIES, true)))
                        .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
                                .setCount(net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(2.0F, 6.0F)))));
        dropSelf(ModBlocks.MANA_CRYSTAL_BLOCK.get());
        add(ModBlocks.MANA_CRYSTAL_CLUSTER.get(), block -> createOreDrop(ModBlocks.MANA_CRYSTAL_CLUSTER.get(), net.ganyusbathwater.oririmod.item.ModItems.MANA_MANIFESTATION.get()));
        dropSelf(ModBlocks.ELDER_LOG_BLOCK.get());
        dropSelf(ModBlocks.CRACKED_ELDER_LOG_BLOCK.get());
        dropSelf(ModBlocks.ELDER_PLANKS.get());
        dropSelf(ModBlocks.ELDER_STAIRS.get());
        add(ModBlocks.ELDER_SLAB.get(), block -> createSlabItemTable(ModBlocks.ELDER_SLAB.get()));
        dropSelf(ModBlocks.ELDER_FENCE.get());
        dropSelf(ModBlocks.ELDER_GATE.get());
        add(ModBlocks.ELDER_DOOR.get(), block -> createDoorTable(block));
        dropSelf(ModBlocks.ELDER_TRAPDOOR.get());
        dropSelf(ModBlocks.ELDER_BUTTON.get());
        dropSelf(ModBlocks.ELDER_PRESSURE_PLATE.get());
        dropOther(ModBlocks.ELDER_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_SIGN.get());
        dropOther(ModBlocks.ELDER_WALL_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_SIGN.get());
        dropOther(ModBlocks.ELDER_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_HANGING_SIGN.get());
        dropOther(ModBlocks.ELDER_WALL_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_HANGING_SIGN.get());
        dropSelf(ModBlocks.STRIPPED_ELDER_LOG_BLOCK.get());
        dropSelf(ModBlocks.ELDER_STEM_BLOCK.get());
        dropSelf(ModBlocks.STRIPPED_ELDER_STEM_BLOCK.get());
        add(ModBlocks.ELDER_LEAVES.get(), block -> createLeavesDrops(block, ModBlocks.ELDER_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        add(ModBlocks.ELDER_LEAVES_FLOWERING.get(), block -> createLeavesDrops(block, ModBlocks.ELDER_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        dropSelf(ModBlocks.ELDER_SPORE_BLOSSOM.get());
        dropSelf(ModBlocks.ELDER_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_ELDER_SAPLING.get());

        // Scarlet Blocks
        add(ModBlocks.SCARLET_STONE.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.SCARLET_COBBLESTONE.get()));
        dropSelf(ModBlocks.SCARLET_STONE_STAIRS.get());
        add(ModBlocks.SCARLET_STONE_SLAB.get(), block -> createSlabItemTable(ModBlocks.SCARLET_STONE_SLAB.get()));
        dropSelf(ModBlocks.SCARLET_STONE_PRESSURE_PLATE.get());
        dropSelf(ModBlocks.SCARLET_STONE_BUTTON.get());

        dropSelf(ModBlocks.SCARLET_COBBLESTONE.get());
        dropSelf(ModBlocks.SCARLET_COBBLESTONE_STAIRS.get());
        add(ModBlocks.SCARLET_COBBLESTONE_SLAB.get(), block -> createSlabItemTable(ModBlocks.SCARLET_COBBLESTONE_SLAB.get()));
        dropSelf(ModBlocks.SCARLET_COBBLESTONE_WALL.get());

        dropSelf(ModBlocks.MOSSY_SCARLET_COBBLESTONE.get());
        dropSelf(ModBlocks.MOSSY_SCARLET_COBBLESTONE_STAIRS.get());
        add(ModBlocks.MOSSY_SCARLET_COBBLESTONE_SLAB.get(), block -> createSlabItemTable(ModBlocks.MOSSY_SCARLET_COBBLESTONE_SLAB.get()));
        dropSelf(ModBlocks.MOSSY_SCARLET_COBBLESTONE_WALL.get());

        dropSelf(ModBlocks.SMOOTH_SCARLET_STONE.get());
        add(ModBlocks.SMOOTH_SCARLET_STONE_SLAB.get(), block -> createSlabItemTable(ModBlocks.SMOOTH_SCARLET_STONE_SLAB.get()));

        dropSelf(ModBlocks.SCARLET_STONE_BRICKS.get());
        dropSelf(ModBlocks.SCARLET_STONE_BRICK_STAIRS.get());
        add(ModBlocks.SCARLET_STONE_BRICK_SLAB.get(), block -> createSlabItemTable(ModBlocks.SCARLET_STONE_BRICK_SLAB.get()));
        dropSelf(ModBlocks.SCARLET_STONE_BRICK_WALL.get());

        dropSelf(ModBlocks.CHISELED_SCARLET_STONE_BRICKS.get());
        dropSelf(ModBlocks.CRACKED_SCARLET_STONE_BRICKS.get());

        dropSelf(ModBlocks.MOSSY_SCARLET_STONE_BRICKS.get());
        dropSelf(ModBlocks.MOSSY_SCARLET_STONE_BRICK_STAIRS.get());
        add(ModBlocks.MOSSY_SCARLET_STONE_BRICK_SLAB.get(), block -> createSlabItemTable(ModBlocks.MOSSY_SCARLET_STONE_BRICK_SLAB.get()));
        dropSelf(ModBlocks.MOSSY_SCARLET_STONE_BRICK_WALL.get());

        add(ModBlocks.SCARLET_DEEPSLATE.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.COBBLED_SCARLET_DEEPSLATE.get()));
        dropSelf(ModBlocks.SCARLET_DEEPSLATE_STAIRS.get());
        add(ModBlocks.SCARLET_DEEPSLATE_SLAB.get(), block -> createSlabItemTable(ModBlocks.SCARLET_DEEPSLATE_SLAB.get()));
        dropSelf(ModBlocks.SCARLET_DEEPSLATE_WALL.get());

        dropSelf(ModBlocks.COBBLED_SCARLET_DEEPSLATE.get());
        dropSelf(ModBlocks.COBBLED_SCARLET_DEEPSLATE_STAIRS.get());
        add(ModBlocks.COBBLED_SCARLET_DEEPSLATE_SLAB.get(), block -> createSlabItemTable(ModBlocks.COBBLED_SCARLET_DEEPSLATE_SLAB.get()));
        dropSelf(ModBlocks.COBBLED_SCARLET_DEEPSLATE_WALL.get());

        dropSelf(ModBlocks.POLISHED_SCARLET_DEEPSLATE.get());
        dropSelf(ModBlocks.POLISHED_SCARLET_DEEPSLATE_STAIRS.get());
        add(ModBlocks.POLISHED_SCARLET_DEEPSLATE_SLAB.get(), block -> createSlabItemTable(ModBlocks.POLISHED_SCARLET_DEEPSLATE_SLAB.get()));
        dropSelf(ModBlocks.POLISHED_SCARLET_DEEPSLATE_WALL.get());

        dropSelf(ModBlocks.CHISELED_SCARLET_DEEPSLATE.get());
        dropSelf(ModBlocks.SCARLET_DEEPSLATE_BRICKS.get());
        dropSelf(ModBlocks.SCARLET_DEEPSLATE_BRICK_STAIRS.get());
        add(ModBlocks.SCARLET_DEEPSLATE_BRICK_SLAB.get(), block -> createSlabItemTable(ModBlocks.SCARLET_DEEPSLATE_BRICK_SLAB.get()));
        dropSelf(ModBlocks.SCARLET_DEEPSLATE_BRICK_WALL.get());
        dropSelf(ModBlocks.CRACKED_SCARLET_DEEPSLATE_BRICKS.get());

        dropSelf(ModBlocks.SCARLET_DEEPSLATE_TILES.get());
        dropSelf(ModBlocks.SCARLET_DEEPSLATE_TILE_STAIRS.get());
        add(ModBlocks.SCARLET_DEEPSLATE_TILE_SLAB.get(), block -> createSlabItemTable(ModBlocks.SCARLET_DEEPSLATE_TILE_SLAB.get()));
        dropSelf(ModBlocks.SCARLET_DEEPSLATE_TILE_WALL.get());

        dropSelf(ModBlocks.CRACKED_SCARLET_DEEPSLATE_TILES.get());

        dropSelf(ModBlocks.SCARLET_LOG.get());
        dropSelf(ModBlocks.STRIPPED_SCARLET_LOG.get());
        dropSelf(ModBlocks.SCARLET_PLANKS.get());
        dropSelf(ModBlocks.SCARLET_STAIRS.get());
        add(ModBlocks.SCARLET_SLAB.get(), block -> createSlabItemTable(ModBlocks.SCARLET_SLAB.get()));
        dropSelf(ModBlocks.SCARLET_FENCE.get());
        dropSelf(ModBlocks.SCARLET_GATE.get());
        add(ModBlocks.SCARLET_DOOR.get(), block -> createDoorTable(block));
        dropSelf(ModBlocks.SCARLET_TRAPDOOR.get());
        dropSelf(ModBlocks.SCARLET_BUTTON.get());
        dropSelf(ModBlocks.SCARLET_PRESSURE_PLATE.get());
        dropOther(ModBlocks.SCARLET_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.SCARLET_SIGN.get());
        dropOther(ModBlocks.SCARLET_WALL_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.SCARLET_SIGN.get());
        dropOther(ModBlocks.SCARLET_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.SCARLET_HANGING_SIGN.get());
        dropOther(ModBlocks.SCARLET_WALL_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.SCARLET_HANGING_SIGN.get());
        dropSelf(ModBlocks.SCARLET_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_SCARLET_SAPLING.get());

        add(ModBlocks.SCARLET_LEAVES.get(), block -> createLeavesDrops(block, ModBlocks.SCARLET_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        dropSelf(ModBlocks.SCARLET_MOSS.get());
        add(ModBlocks.SCARLET_VINE.get(), block -> createShearsOnlyDrop(block));
        dropSelf(ModBlocks.STAR_HERB.get());
        dropSelf(ModBlocks.SCARLET_PASSION_FLOWER.get());
        dropSelf(ModBlocks.SCARLET_STEM.get());
        dropSelf(ModBlocks.STRIPPED_SCARLET_STEM.get());
        dropSelf(ModBlocks.SCARLET_TOOTH_LEAVES.get());
        this.add(ModBlocks.SCARLET_LILY.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable()
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.MatchTool.toolMatches(net.minecraft.advancements.critereon.ItemPredicate.Builder.item().of(net.minecraft.world.item.Items.SHEARS)).or(this.hasSilkTouch()))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)))
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.ganyusbathwater.oririmod.item.ModItems.BLOOD_LOTUS.get())
                                .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.02f)))));

        dropSelf(ModBlocks.FLUORITE_BLOCK.get());
        add(ModBlocks.FLUORITE_CLUSTER.get(), block -> createOreDrop(ModBlocks.FLUORITE_CLUSTER.get(), net.ganyusbathwater.oririmod.item.ModItems.FLUORITE_CRYSTAL.get()));

        dropSelf(ModBlocks.SCARLET_DRIPSTONE_BLOCK.get());
        dropSelf(ModBlocks.POINTED_SCARLET_DRIPSTONE.get());

        dropSelf(ModBlocks.SOL_SAND.get());
        dropSelf(ModBlocks.SOL_SANDSTONE.get());
        dropSelf(ModBlocks.CUT_SOL_SANDSTONE.get());
        dropSelf(ModBlocks.CHISELED_SOL_SANDSTONE.get());
        dropSelf(ModBlocks.SMOOTH_SOL_SANDSTONE.get());
        dropSelf(ModBlocks.SOL_SANDSTONE_BRICKS.get());
        dropSelf(ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get());
        add(ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get(), block -> createSlabItemTable(ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get()));
        dropSelf(ModBlocks.SOL_SANDSTONE_BRICK_WALL.get());
        dropSelf(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS.get());
        dropSelf(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_STAIRS.get());
        add(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_SLAB.get(), block -> createSlabItemTable(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_SLAB.get()));
        dropSelf(ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_WALL.get());
        dropSelf(ModBlocks.CRACKED_SOL_SANDSTONE_BRICKS.get());
        dropSelf(ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS.get());
        add(ModBlocks.SOL_QUICKSAND.get(), noDrop());

        add(ModBlocks.BROKEN_SWORD_BLOCK.get(), block -> createSilkTouchDispatchTable(block, this.applyExplosionDecay(block, net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.IRON_NUGGET).apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(0.0F, 3.0F))))));
        add(ModBlocks.TILTED_BROKEN_SWORD_BLOCK.get(), block -> createSilkTouchDispatchTable(block, this.applyExplosionDecay(block, net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.IRON_NUGGET).apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(0.0F, 3.0F))))));
        dropSelf(ModBlocks.REVIVAL_SHRINE.get());

        dropSelf(ModBlocks.SOL_GLASS.get());
        dropSelf(ModBlocks.SOL_GLASS_PANE.get());

        dropSelf(ModBlocks.JADE_BLOCK.get());
        add(ModBlocks.JADE_ORE.get(), block -> createOreDrop(ModBlocks.JADE_ORE.get(), net.ganyusbathwater.oririmod.item.ModItems.JADE.get()));
        add(ModBlocks.DEEPSLATE_JADE_ORE.get(), block -> createOreDrop(ModBlocks.DEEPSLATE_JADE_ORE.get(), net.ganyusbathwater.oririmod.item.ModItems.JADE.get()));
        add(ModBlocks.DRAGON_IRON_ORE.get(), block -> createOreDrop(ModBlocks.DRAGON_IRON_ORE.get(), net.ganyusbathwater.oririmod.item.ModItems.RAW_DRAGON_IRON.get()));
        add(ModBlocks.DEEPSLATE_DRAGON_IRON_ORE.get(), block -> createOreDrop(ModBlocks.DEEPSLATE_DRAGON_IRON_ORE.get(), net.ganyusbathwater.oririmod.item.ModItems.RAW_DRAGON_IRON.get()));
        
        dropSelf(ModBlocks.JADE_STAIRS.get());
        add(ModBlocks.JADE_SLAB.get(), block -> createSlabItemTable(ModBlocks.JADE_SLAB.get()));
        dropSelf(ModBlocks.JADE_WALL.get());


        dropSelf(ModBlocks.UPGRADED_OAK_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_SPRUCE_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_BIRCH_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_JUNGLE_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_ACACIA_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_DARK_OAK_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_CHERRY_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_AZALEA.get());
        dropSelf(ModBlocks.UPGRADED_FLOWERING_AZALEA.get());
        dropSelf(ModBlocks.UPGRADED_MANGROVE_PROPAGULE.get());
        dropSelf(ModBlocks.UPGRADED_RED_MUSHROOM.get());
        dropSelf(ModBlocks.UPGRADED_BROWN_MUSHROOM.get());
        dropSelf(ModBlocks.UPGRADED_CRIMSON_FUNGUS.get());
        dropSelf(ModBlocks.UPGRADED_WARPED_FUNGUS.get());

        dropPottedContents(ModBlocks.POTTED_ELDER_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_ELDER_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_SCARLET_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_SCARLET_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_STAR_HERB.get());
        dropPottedContents(ModBlocks.POTTED_SCARLET_TOOTH_LEAVES.get());
        dropPottedContents(ModBlocks.POTTED_SCARLET_PASSION_FLOWER.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_OAK_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_SPRUCE_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_BIRCH_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_JUNGLE_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_ACACIA_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_DARK_OAK_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_CHERRY_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_AZALEA.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_FLOWERING_AZALEA.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_MANGROVE_PROPAGULE.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_RED_MUSHROOM.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_BROWN_MUSHROOM.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_CRIMSON_FUNGUS.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_WARPED_FUNGUS.get());
        dropPottedContents(ModBlocks.POTTED_EPOCH_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_EPOCH_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_MYRIAD_CACTUS.get());
        dropPottedContents(ModBlocks.POTTED_ELDER_PINE_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_ELDER_PINE_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_VILE_SAPLING.get());
        dropPottedContents(ModBlocks.POTTED_UPGRADED_VILE_SAPLING.get());

        dropSelf(ModBlocks.EQUINOX_TABLE.get());

        dropSelf(ModBlocks.HARDENED_MANASHROOM.get());
        add(ModBlocks.REPELLENT_FORCEFIELD_EMITTER.get(), block -> createForcefieldEmitterTable(block));
        add(ModBlocks.ATTRACTING_FORCEFIELD_EMITTER.get(), block -> createForcefieldEmitterTable(block));
        add(ModBlocks.PROTECTION_FORCEFIELD_EMITTER.get(), block -> createForcefieldEmitterTable(block));
        add(ModBlocks.ANTI_GRIEF_FORCEFIELD_EMITTER.get(), block -> createForcefieldEmitterTable(block));
        add(ModBlocks.MODIFIER_FORCEFIELD_EMITTER.get(), block -> createForcefieldEmitterTable(block));
        dropSelf(ModBlocks.TELEPORTER_BLOCK.get());
        dropSelf(ModBlocks.ABYSS_CROWN_LOG.get());
        dropSelf(ModBlocks.STRIPPED_ABYSS_CROWN_LOG.get());
        dropSelf(ModBlocks.ABYSS_CROWN_STEM.get());
        dropSelf(ModBlocks.STRIPPED_ABYSS_CROWN_STEM.get());
        dropSelf(ModBlocks.ABYSS_CROWN_PLANKS.get());
        dropSelf(ModBlocks.ABYSS_CROWN_STAIRS.get());
        add(ModBlocks.ABYSS_CROWN_SLAB.get(), block -> createSlabItemTable(ModBlocks.ABYSS_CROWN_SLAB.get()));
        dropSelf(ModBlocks.ABYSS_CROWN_FENCE.get());
        dropSelf(ModBlocks.ABYSS_CROWN_GATE.get());
        add(ModBlocks.ABYSS_CROWN_DOOR.get(), block -> createDoorTable(block));
        dropSelf(ModBlocks.ABYSS_CROWN_TRAPDOOR.get());
        dropSelf(ModBlocks.ABYSS_CROWN_BUTTON.get());
        dropSelf(ModBlocks.ABYSS_CROWN_PRESSURE_PLATE.get());
        dropOther(ModBlocks.ABYSS_CROWN_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ABYSS_CROWN_SIGN.get());
        dropOther(ModBlocks.ABYSS_CROWN_WALL_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ABYSS_CROWN_SIGN.get());
        dropOther(ModBlocks.ABYSS_CROWN_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ABYSS_CROWN_HANGING_SIGN.get());
        dropOther(ModBlocks.ABYSS_CROWN_WALL_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ABYSS_CROWN_HANGING_SIGN.get());
        dropSelf(ModBlocks.ABYSS_CROWN_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_ABYSS_CROWN_SAPLING.get());
        add(ModBlocks.ABYSS_CROWN_LEAVES.get(), block -> createLeavesDrops(block, ModBlocks.ABYSS_CROWN_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));

        dropSelf(ModBlocks.EPOCH_WOOD_LOG.get());
        dropSelf(ModBlocks.STRIPPED_EPOCH_WOOD_LOG.get());
        dropSelf(ModBlocks.EPOCH_WOOD.get());
        dropSelf(ModBlocks.STRIPPED_EPOCH_WOOD.get());
        dropSelf(ModBlocks.EPOCH_WOOD_PLANKS.get());
        dropSelf(ModBlocks.EPOCH_STAIRS.get());
        add(ModBlocks.EPOCH_SLAB.get(), block -> createSlabItemTable(ModBlocks.EPOCH_SLAB.get()));
        dropSelf(ModBlocks.EPOCH_FENCE.get());
        dropSelf(ModBlocks.EPOCH_GATE.get());
        add(ModBlocks.EPOCH_DOOR.get(), block -> createDoorTable(block));
        dropSelf(ModBlocks.EPOCH_TRAPDOOR.get());
        dropSelf(ModBlocks.EPOCH_BUTTON.get());
        dropSelf(ModBlocks.EPOCH_PRESSURE_PLATE.get());
        dropOther(ModBlocks.EPOCH_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.EPOCH_SIGN.get());
        dropOther(ModBlocks.EPOCH_WALL_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.EPOCH_SIGN.get());
        dropOther(ModBlocks.EPOCH_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.EPOCH_HANGING_SIGN.get());
        dropOther(ModBlocks.EPOCH_WALL_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.EPOCH_HANGING_SIGN.get());
        dropSelf(ModBlocks.EPOCH_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_EPOCH_SAPLING.get());
        dropSelf(ModBlocks.EPOCH_CACTUS.get());
        dropSelf(ModBlocks.MYRIAD_CACTUS.get());

        this.add(ModBlocks.DRAGONFRUIT_PLANT.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable()
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.MatchTool.toolMatches(net.minecraft.advancements.critereon.ItemPredicate.Builder.item().of(net.minecraft.world.item.Items.SHEARS)).or(this.hasSilkTouch()))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)))
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.MatchTool.toolMatches(net.minecraft.advancements.critereon.ItemPredicate.Builder.item().of(net.minecraft.world.item.Items.SHEARS)).or(this.hasSilkTouch()).invert())
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.ganyusbathwater.oririmod.item.ModItems.DRAGON_FRUIT.get())
                                .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.50f))))
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.MatchTool.toolMatches(net.minecraft.advancements.critereon.ItemPredicate.Builder.item().of(net.minecraft.world.item.Items.SHEARS)).or(this.hasSilkTouch()).invert())
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.ganyusbathwater.oririmod.item.ModItems.EONIC_DRAGON_FRUIT.get())
                                .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.02f)))));

        dropSelf(ModBlocks.AETHER_MAGMA_BLOCK.get());
        dropSelf(ModBlocks.BLOOD_CAP_BLOCK.get());
        dropSelf(ModBlocks.EMISSIVE_CLOCKER.get());
        dropSelf(ModBlocks.SOUL_HARVESTER.get());
        dropSelf(ModBlocks.GLOWLINGS_BLOCK.get());
        this.add(ModBlocks.MOONSHROOM_BLOCK.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable()
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.MatchTool.toolMatches(net.minecraft.advancements.critereon.ItemPredicate.Builder.item().of(net.minecraft.world.item.Items.SHEARS)).or(this.hasSilkTouch()))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)))
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.ganyusbathwater.oririmod.item.ModItems.MAGIC_MUSHROOM.get())
                                .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.05f)))));
        

        dropSelf(ModBlocks.HANGING_ELDER_MOSS.get());
        dropOther(ModBlocks.HANGING_ELDER_MOSS_PLANT.get(), ModBlocks.HANGING_ELDER_MOSS.get());
        dropSelf(ModBlocks.ELDER_ROPE.get());

        // ===== ELDER PINE =====
        dropSelf(ModBlocks.ELDER_PINE_LOG.get());
        dropSelf(ModBlocks.STRIPPED_ELDER_PINE_LOG.get());
        dropSelf(ModBlocks.ELDER_PINE_WOOD.get());
        dropSelf(ModBlocks.STRIPPED_ELDER_PINE_WOOD.get());
        dropSelf(ModBlocks.ELDER_PINE_PLANKS.get());
        dropSelf(ModBlocks.ELDER_PINE_STAIRS.get());
        add(ModBlocks.ELDER_PINE_SLAB.get(), block -> createSlabItemTable(ModBlocks.ELDER_PINE_SLAB.get()));
        dropSelf(ModBlocks.ELDER_PINE_FENCE.get());
        dropSelf(ModBlocks.ELDER_PINE_GATE.get());
        add(ModBlocks.ELDER_PINE_DOOR.get(), block -> createDoorTable(block));
        dropSelf(ModBlocks.ELDER_PINE_TRAPDOOR.get());
        dropSelf(ModBlocks.ELDER_PINE_BUTTON.get());
        dropSelf(ModBlocks.ELDER_PINE_PRESSURE_PLATE.get());
        dropOther(ModBlocks.ELDER_PINE_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_SIGN.get());
        dropOther(ModBlocks.ELDER_PINE_WALL_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_SIGN.get());
        dropOther(ModBlocks.ELDER_PINE_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_HANGING_SIGN.get());
        dropOther(ModBlocks.ELDER_PINE_WALL_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_HANGING_SIGN.get());
        add(ModBlocks.ELDER_PINE_LEAVES.get(), block -> createLeavesDrops(block, ModBlocks.ELDER_PINE_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        dropSelf(ModBlocks.ELDER_PINE_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_ELDER_PINE_SAPLING.get());

        // ===== VILE PLAINS & VILE CAVES =====
        dropSelf(ModBlocks.VILE_VINE_BLOCK.get());
        dropSelf(ModBlocks.STRIPPED_VILE_VINE.get());
        dropSelf(ModBlocks.VILE_PLANKS.get());
        dropSelf(ModBlocks.VILE_STAIRS.get());
        add(ModBlocks.VILE_SLAB.get(), block -> createSlabItemTable(ModBlocks.VILE_SLAB.get()));
        dropSelf(ModBlocks.VILE_FENCE.get());
        dropSelf(ModBlocks.VILE_GATE.get());
        add(ModBlocks.VILE_DOOR.get(), block -> createDoorTable(block));
        dropSelf(ModBlocks.VILE_TRAPDOOR.get());
        dropSelf(ModBlocks.VILE_BUTTON.get());
        dropSelf(ModBlocks.VILE_PRESSURE_PLATE.get());
        dropOther(ModBlocks.VILE_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.VILE_SIGN.get());
        dropOther(ModBlocks.VILE_WALL_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.VILE_SIGN.get());
        dropOther(ModBlocks.VILE_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.VILE_HANGING_SIGN.get());
        dropOther(ModBlocks.VILE_WALL_HANGING_SIGN.get(), net.ganyusbathwater.oririmod.item.ModItems.VILE_HANGING_SIGN.get());
        add(ModBlocks.VILE_LEAVES.get(), block -> createLeavesDrops(block, ModBlocks.VILE_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        dropSelf(ModBlocks.VILE_SAPLING.get());
        dropSelf(ModBlocks.UPGRADED_VILE_SAPLING.get());

        // ===== ELDER VALLEYS =====
        dropSelf(ModBlocks.CATTAIL.get());

        // ===== GOLDEN SAVANNA =====
        dropSelf(ModBlocks.CALICHE.get());
        dropSelf(ModBlocks.CALICHE_STAIRS.get());
        add(ModBlocks.CALICHE_SLAB.get(), block -> createSlabItemTable(ModBlocks.CALICHE_SLAB.get()));
        dropSelf(ModBlocks.CALICHE_WALL.get());

        dropSelf(ModBlocks.POLISHED_CALICHE.get());
        dropSelf(ModBlocks.POLISHED_CALICHE_STAIRS.get());
        add(ModBlocks.POLISHED_CALICHE_SLAB.get(), block -> createSlabItemTable(ModBlocks.POLISHED_CALICHE_SLAB.get()));
        dropSelf(ModBlocks.POLISHED_CALICHE_WALL.get());

        dropSelf(ModBlocks.CALICHE_BRICKS.get());
        dropSelf(ModBlocks.CALICHE_BRICK_STAIRS.get());
        add(ModBlocks.CALICHE_BRICK_SLAB.get(), block -> createSlabItemTable(ModBlocks.CALICHE_BRICK_SLAB.get()));
        dropSelf(ModBlocks.CALICHE_BRICK_WALL.get());
        dropSelf(ModBlocks.CHISELED_CALICHE.get());

        // ===== THE SILENT DEPTHS =====
        dropSelf(ModBlocks.ABYSS_SAND.get());
        dropSelf(ModBlocks.ABYSSAL_BASALT.get());
        dropSelf(ModBlocks.ABYSSAL_BASALT_STAIRS.get());
        add(ModBlocks.ABYSSAL_BASALT_SLAB.get(), block -> createSlabItemTable(ModBlocks.ABYSSAL_BASALT_SLAB.get()));

        dropSelf(ModBlocks.POLISHED_ABYSSAL_BASALT.get());
        dropSelf(ModBlocks.POLISHED_ABYSSAL_BASALT_STAIRS.get());
        add(ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB.get(), block -> createSlabItemTable(ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB.get()));
        dropSelf(ModBlocks.POLISHED_ABYSSAL_BASALT_WALL.get());

        dropSelf(ModBlocks.ABYSSAL_BASALT_BRICKS.get());
        dropSelf(ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS.get());
        add(ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get(), block -> createSlabItemTable(ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get()));
        dropSelf(ModBlocks.ABYSSAL_BASALT_BRICK_WALL.get());

        dropSelf(ModBlocks.BENTHIC_SPONGE.get());
        dropSelf(ModBlocks.WET_BENTHIC_SPONGE.get());
        dropSelf(ModBlocks.HYDROTHERMAL_CHIMNEY.get());

        // Corals (Silk touch or drop petrified)
        add(ModBlocks.PETRIFIED_ELDER_CORAL_BLOCK.get(), block -> createSingleItemTableWithSilkTouch(block, block));
        add(ModBlocks.PETRIFIED_ELDER_CORAL.get(), block -> createSingleItemTableWithSilkTouch(block, block));
        add(ModBlocks.PETRIFIED_ELDER_CORAL_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, block));
        add(ModBlocks.PETRIFIED_ELDER_CORAL_WALL_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ELDER_CORAL_FAN.get()));

        add(ModBlocks.ELDER_CORAL_BLOCK.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ELDER_CORAL_BLOCK.get()));
        add(ModBlocks.ELDER_CORAL.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ELDER_CORAL.get()));
        add(ModBlocks.ELDER_CORAL_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ELDER_CORAL_FAN.get()));
        add(ModBlocks.ELDER_CORAL_WALL_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ELDER_CORAL_FAN.get()));

        add(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_BLOCK.get(), block -> createSingleItemTableWithSilkTouch(block, block));
        add(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN.get(), block -> createSingleItemTableWithSilkTouch(block, block));
        add(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, block));
        add(ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_WALL_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_FAN.get()));

        add(ModBlocks.ABYSSAL_CORAL_CROWN_BLOCK.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_BLOCK.get()));
        add(ModBlocks.ABYSSAL_CORAL_CROWN.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN.get()));
        add(ModBlocks.ABYSSAL_CORAL_CROWN_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_FAN.get()));
        add(ModBlocks.ABYSSAL_CORAL_CROWN_WALL_FAN.get(), block -> createSingleItemTableWithSilkTouch(block, ModBlocks.PETRIFIED_ABYSSAL_CORAL_CROWN_FAN.get()));
    }

    protected net.minecraft.world.level.storage.loot.LootTable.Builder createForcefieldEmitterTable(net.minecraft.world.level.block.Block block) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("isActive", false);

        return createSilkTouchDispatchTable(
                block,
                this.applyExplosionCondition(block,
                        net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                                .apply(net.minecraft.world.level.storage.loot.functions.SetComponentsFunction.setComponent(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag)))
                )
        );
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream()
                .map(e -> (Block)e.get())
                .filter(block -> block.getLootTable() != net.minecraft.world.level.storage.loot.BuiltInLootTables.EMPTY)::iterator;
    }
}
