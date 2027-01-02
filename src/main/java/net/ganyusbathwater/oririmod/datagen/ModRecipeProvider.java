package net.ganyusbathwater.oririmod.datagen;

import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.conditions.IConditionBuilder;
import net.minecraft.tags.ItemTags;

import java.util.concurrent.CompletableFuture;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.RecipeOutput;

public class ModRecipeProvider extends RecipeProvider implements IConditionBuilder {
        private final CompletableFuture<HolderLookup.Provider> lookupProvider;

        public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
                super(output, registries);
                this.lookupProvider = registries;
        }

        @Override
        protected void buildRecipes(RecipeOutput recipeOutput) {
                /*
                 * ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.CRIT_GLOVE,1)
                 * .pattern("BAB")
                 * .pattern("AXA")
                 * .pattern("BAB")
                 * .define('B', Items.LEATHER)
                 * .define('X', ModItems.TORTURED_SOUL)
                 * .define('A', Items.RED_WOOL)
                 * .unlockedBy("has_tortured_soul",
                 * has(ModItems.TORTURED_SOUL)).save(recipeOutput);
                 * 
                 * 
                 */
                /*
                 * ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.HEART_OF_THE_TANK,1)
                 * .pattern("BBB")
                 * .pattern("BAB")
                 * .pattern("BBB")
                 * .define('B', Items.GOLDEN_APPLE)
                 * .define('A', ModItems.HOLLOW_SOUL)
                 * .unlockedBy("has_hollowed_soul",
                 * has(ModItems.HOLLOW_SOUL)).save(recipeOutput);
                 * 
                 * 
                 * 
                 * ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SNOW_BOOTS,1)
                 * .pattern("B  ")
                 * .pattern("ABS")
                 * .pattern("SSS")
                 * .define('B', Items.LEATHER)
                 * .define('A', ModItems.DAMNED_SOUL)
                 * .define('S', ModItems.IRON_STICK)
                 * .unlockedBy("has_damned_soul", has(ModItems.DAMNED_SOUL)).save(recipeOutput);
                 * 
                 * 
                 */
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.IRON_STICK, 4)
                                .pattern("A")
                                .pattern("A")
                                .define('A', Items.IRON_BARS)
                                .unlockedBy("has_iron_bars", has(Items.IRON_BARS)).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.ELDER_ROPE, 4)
                                .pattern("S")
                                .pattern("M")
                                .pattern("S")
                                .define('S', Items.STRING)
                                .define('M', ModBlocks.HANGING_ELDER_MOSS.get())
                                .unlockedBy("has_hanging_elder_moss", has(ModBlocks.HANGING_ELDER_MOSS.get()))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.FLUORITE_BLOCK, 1)
                                .pattern("AAA")
                                .pattern("AAA")
                                .pattern("AAA")
                                .define('A', ModItems.FLUORITE_CRYSTAL)
                                .unlockedBy("has_fluorite_crystal", has(ModItems.FLUORITE_CRYSTAL)).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.JADE_BLOCK, 1)
                                .pattern("AAA")
                                .pattern("AAA")
                                .pattern("AAA")
                                .define('A', ModItems.JADE)
                                .unlockedBy("has_jade", has(ModItems.JADE)).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.JADE_SHIELD.get(), 1)
                                .pattern("WJW")
                                .pattern("WWW")
                                .pattern(" W ")
                                .define('W', ModItems.GILDED_NETHERRITE_INGOT.get())
                                .define('J', ModBlocks.JADE_BLOCK.get())
                                .unlockedBy("has_jade_block", has(ModBlocks.JADE_BLOCK.get())).save(recipeOutput);

                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.JADE, 9)
                                .requires(ModBlocks.JADE_BLOCK)
                                .unlockedBy("has_jade_block", has(ModBlocks.JADE_BLOCK)).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.ANTI_GRIEF_FORCEFIELD_EMITTER.get())
                                .pattern("FJF")
                                .pattern("JPJ")
                                .pattern("FJF")
                                .define('F', ModItems.FLUORITE_CRYSTAL.get())
                                .define('J', ModItems.JADE.get())
                                .define('P', ModBlocks.PROTECTION_FORCEFIELD_EMITTER.get())
                                .unlockedBy("has_protection_forcefield_emitter", has(ModBlocks.PROTECTION_FORCEFIELD_EMITTER.get()))
                                .save(recipeOutput);

                stairBuilder(ModBlocks.JADE_STAIRS.get(), Ingredient.of(ModBlocks.JADE_BLOCK))
                                .unlockedBy("has_jade_block", has(ModBlocks.JADE_BLOCK)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.JADE_SLAB.get(),
                                ModBlocks.JADE_BLOCK.get());
                wallBuilder(RecipeCategory.BUILDING_BLOCKS, ModBlocks.JADE_WALL.get(),
                                Ingredient.of(ModBlocks.JADE_BLOCK))
                                .unlockedBy("has_jade_block", has(ModBlocks.JADE_BLOCK)).save(recipeOutput);

                stairBuilder(ModBlocks.ELDER_STAIRS.get(), Ingredient.of(ModBlocks.ELDER_PLANKS))
                                .unlockedBy("has_elder_planks", has(ModBlocks.ELDER_PLANKS)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_SLAB.get(), ModBlocks.ELDER_PLANKS);
                fenceBuilder(ModBlocks.ELDER_FENCE.get(), Ingredient.of(ModBlocks.ELDER_PLANKS))
                                .unlockedBy("has_elder_planks", has(ModBlocks.ELDER_PLANKS)).save(recipeOutput);
                fenceGateBuilder(ModBlocks.ELDER_GATE.get(), Ingredient.of(ModBlocks.ELDER_PLANKS))
                                .unlockedBy("has_elder_planks", has(ModBlocks.ELDER_PLANKS)).save(recipeOutput);

                stairBuilder(ModBlocks.SCARLET_STAIRS.get(), Ingredient.of(ModBlocks.SCARLET_PLANKS))
                                .unlockedBy("has_scarlet_planks", has(ModBlocks.SCARLET_PLANKS)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_SLAB.get(),
                                ModBlocks.SCARLET_PLANKS);
                fenceBuilder(ModBlocks.SCARLET_FENCE.get(), Ingredient.of(ModBlocks.SCARLET_PLANKS))
                                .unlockedBy("has_scarlet_planks", has(ModBlocks.SCARLET_PLANKS)).save(recipeOutput);
                fenceGateBuilder(ModBlocks.SCARLET_GATE.get(), Ingredient.of(ModBlocks.SCARLET_PLANKS))
                                .unlockedBy("has_scarlet_planks", has(ModBlocks.SCARLET_PLANKS)).save(recipeOutput);

                // Abyss Crown
                stairBuilder(ModBlocks.ABYSS_CROWN_STAIRS.get(), Ingredient.of(ModBlocks.ABYSS_CROWN_PLANKS))
                                .unlockedBy("has_abyss_crown_planks", has(ModBlocks.ABYSS_CROWN_PLANKS))
                                .save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSS_CROWN_SLAB.get(),
                                ModBlocks.ABYSS_CROWN_PLANKS);
                fenceBuilder(ModBlocks.ABYSS_CROWN_FENCE.get(), Ingredient.of(ModBlocks.ABYSS_CROWN_PLANKS))
                                .unlockedBy("has_abyss_crown_planks", has(ModBlocks.ABYSS_CROWN_PLANKS))
                                .save(recipeOutput);
                fenceGateBuilder(ModBlocks.ABYSS_CROWN_GATE.get(), Ingredient.of(ModBlocks.ABYSS_CROWN_PLANKS))
                                .unlockedBy("has_abyss_crown_planks", has(ModBlocks.ABYSS_CROWN_PLANKS))
                                .save(recipeOutput);

                // Vile Wood
                stairBuilder(ModBlocks.VILE_STAIRS.get(), Ingredient.of(ModBlocks.VILE_PLANKS))
                                .unlockedBy("has_vile_planks", has(ModBlocks.VILE_PLANKS))
                                .save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.VILE_SLAB.get(), ModBlocks.VILE_PLANKS);
                fenceBuilder(ModBlocks.VILE_FENCE.get(), Ingredient.of(ModBlocks.VILE_PLANKS))
                                .unlockedBy("has_vile_planks", has(ModBlocks.VILE_PLANKS))
                                .save(recipeOutput);
                fenceGateBuilder(ModBlocks.VILE_GATE.get(), Ingredient.of(ModBlocks.VILE_PLANKS))
                                .unlockedBy("has_vile_planks", has(ModBlocks.VILE_PLANKS))
                                .save(recipeOutput);

                makeWoodRecipes(recipeOutput, ModBlocks.ELDER_PLANKS.get(), ModBlocks.STRIPPED_ELDER_LOG_BLOCK.get(), ModBlocks.ELDER_BUTTON.get(), ModBlocks.ELDER_PRESSURE_PLATE.get(), ModBlocks.ELDER_DOOR.get(), ModBlocks.ELDER_TRAPDOOR.get(), ModItems.ELDER_SIGN.get(), ModItems.ELDER_HANGING_SIGN.get(), ModItems.ELDER_BOAT.get(), ModItems.ELDER_CHEST_BOAT.get(), "elder");
                makeWoodRecipes(recipeOutput, ModBlocks.SCARLET_PLANKS.get(), ModBlocks.STRIPPED_SCARLET_LOG.get(), ModBlocks.SCARLET_BUTTON.get(), ModBlocks.SCARLET_PRESSURE_PLATE.get(), ModBlocks.SCARLET_DOOR.get(), ModBlocks.SCARLET_TRAPDOOR.get(), ModItems.SCARLET_SIGN.get(), ModItems.SCARLET_HANGING_SIGN.get(), ModItems.SCARLET_BOAT.get(), ModItems.SCARLET_CHEST_BOAT.get(), "scarlet");
                makeWoodRecipes(recipeOutput, ModBlocks.ABYSS_CROWN_PLANKS.get(), ModBlocks.STRIPPED_ABYSS_CROWN_LOG.get(), ModBlocks.ABYSS_CROWN_BUTTON.get(), ModBlocks.ABYSS_CROWN_PRESSURE_PLATE.get(), ModBlocks.ABYSS_CROWN_DOOR.get(), ModBlocks.ABYSS_CROWN_TRAPDOOR.get(), ModItems.ABYSS_CROWN_SIGN.get(), ModItems.ABYSS_CROWN_HANGING_SIGN.get(), ModItems.ABYSS_CROWN_BOAT.get(), ModItems.ABYSS_CROWN_CHEST_BOAT.get(), "abyss_crown");
                makeWoodRecipes(recipeOutput, ModBlocks.EPOCH_WOOD_PLANKS.get(), ModBlocks.STRIPPED_EPOCH_WOOD_LOG.get(), ModBlocks.EPOCH_BUTTON.get(), ModBlocks.EPOCH_PRESSURE_PLATE.get(), ModBlocks.EPOCH_DOOR.get(), ModBlocks.EPOCH_TRAPDOOR.get(), ModItems.EPOCH_SIGN.get(), ModItems.EPOCH_HANGING_SIGN.get(), ModItems.EPOCH_BOAT.get(), ModItems.EPOCH_CHEST_BOAT.get(), "epoch");
                makeWoodRecipes(recipeOutput, ModBlocks.VILE_PLANKS.get(), ModBlocks.STRIPPED_VILE_VINE.get(), ModBlocks.VILE_BUTTON.get(), ModBlocks.VILE_PRESSURE_PLATE.get(), ModBlocks.VILE_DOOR.get(), ModBlocks.VILE_TRAPDOOR.get(), ModItems.VILE_SIGN.get(), ModItems.VILE_HANGING_SIGN.get(), ModItems.VILE_BOAT.get(), ModItems.VILE_CHEST_BOAT.get(), "vile");

                makeStoneRecipes(recipeOutput, "scarlet_cobblestone", ModBlocks.SCARLET_COBBLESTONE.get(), ModBlocks.SCARLET_COBBLESTONE_STAIRS.get(), ModBlocks.SCARLET_COBBLESTONE_SLAB.get(), ModBlocks.SCARLET_COBBLESTONE_WALL.get());
                makeStoneRecipes(recipeOutput, "mossy_scarlet_cobblestone", ModBlocks.MOSSY_SCARLET_COBBLESTONE.get(), ModBlocks.MOSSY_SCARLET_COBBLESTONE_STAIRS.get(), ModBlocks.MOSSY_SCARLET_COBBLESTONE_SLAB.get(), ModBlocks.MOSSY_SCARLET_COBBLESTONE_WALL.get());
                makeStoneRecipes(recipeOutput, "scarlet_stone_bricks", ModBlocks.SCARLET_STONE_BRICKS.get(), ModBlocks.SCARLET_STONE_BRICK_STAIRS.get(), ModBlocks.SCARLET_STONE_BRICK_SLAB.get(), ModBlocks.SCARLET_STONE_BRICK_WALL.get());
                makeStoneRecipes(recipeOutput, "mossy_scarlet_stone_bricks", ModBlocks.MOSSY_SCARLET_STONE_BRICKS.get(), ModBlocks.MOSSY_SCARLET_STONE_BRICK_STAIRS.get(), ModBlocks.MOSSY_SCARLET_STONE_BRICK_SLAB.get(), ModBlocks.MOSSY_SCARLET_STONE_BRICK_WALL.get());
                makeStoneRecipes(recipeOutput, "scarlet_deepslate", ModBlocks.SCARLET_DEEPSLATE.get(), ModBlocks.SCARLET_DEEPSLATE_STAIRS.get(), ModBlocks.SCARLET_DEEPSLATE_SLAB.get(), ModBlocks.SCARLET_DEEPSLATE_WALL.get());
                makeStoneRecipes(recipeOutput, "cobbled_scarlet_deepslate", ModBlocks.COBBLED_SCARLET_DEEPSLATE.get(), ModBlocks.COBBLED_SCARLET_DEEPSLATE_STAIRS.get(), ModBlocks.COBBLED_SCARLET_DEEPSLATE_SLAB.get(), ModBlocks.COBBLED_SCARLET_DEEPSLATE_WALL.get());
                makeStoneRecipes(recipeOutput, "polished_scarlet_deepslate", ModBlocks.POLISHED_SCARLET_DEEPSLATE.get(), ModBlocks.POLISHED_SCARLET_DEEPSLATE_STAIRS.get(), ModBlocks.POLISHED_SCARLET_DEEPSLATE_SLAB.get(), ModBlocks.POLISHED_SCARLET_DEEPSLATE_WALL.get());
                makeStoneRecipes(recipeOutput, "scarlet_deepslate_bricks", ModBlocks.SCARLET_DEEPSLATE_BRICKS.get(), ModBlocks.SCARLET_DEEPSLATE_BRICK_STAIRS.get(), ModBlocks.SCARLET_DEEPSLATE_BRICK_SLAB.get(), ModBlocks.SCARLET_DEEPSLATE_BRICK_WALL.get());
                makeStoneRecipes(recipeOutput, "scarlet_deepslate_tiles", ModBlocks.SCARLET_DEEPSLATE_TILES.get(), ModBlocks.SCARLET_DEEPSLATE_TILE_STAIRS.get(), ModBlocks.SCARLET_DEEPSLATE_TILE_SLAB.get(), ModBlocks.SCARLET_DEEPSLATE_TILE_WALL.get());

                // --- Planks from Logs/Stems ---
                // Elder
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PLANKS.get(), 4)
                                .requires(ModBlocks.ELDER_LOG_BLOCK.get())
                                .unlockedBy("has_elder_log", has(ModBlocks.ELDER_LOG_BLOCK.get()))
                                .save(recipeOutput, "oririmod:elder_planks_from_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_ELDER_LOG_BLOCK.get())
                                .unlockedBy("has_stripped_elder_log", has(ModBlocks.STRIPPED_ELDER_LOG_BLOCK.get()))
                                .save(recipeOutput, "oririmod:elder_planks_from_stripped_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PLANKS.get(), 4)
                                .requires(ModBlocks.ELDER_STEM_BLOCK.get())
                                .unlockedBy("has_elder_stem", has(ModBlocks.ELDER_STEM_BLOCK.get()))
                                .save(recipeOutput, "oririmod:elder_planks_from_stem");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_ELDER_STEM_BLOCK.get())
                                .unlockedBy("has_stripped_elder_stem", has(ModBlocks.STRIPPED_ELDER_STEM_BLOCK.get()))
                                .save(recipeOutput, "oririmod:elder_planks_from_stripped_stem");

                // Scarlet
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_PLANKS.get(), 4)
                                .requires(ModBlocks.SCARLET_LOG.get())
                                .unlockedBy("has_scarlet_log", has(ModBlocks.SCARLET_LOG.get()))
                                .save(recipeOutput, "oririmod:scarlet_planks_from_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_SCARLET_LOG.get())
                                .unlockedBy("has_stripped_scarlet_log", has(ModBlocks.STRIPPED_SCARLET_LOG.get()))
                                .save(recipeOutput, "oririmod:scarlet_planks_from_stripped_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_PLANKS.get(), 4)
                                .requires(ModBlocks.SCARLET_STEM.get())
                                .unlockedBy("has_scarlet_stem", has(ModBlocks.SCARLET_STEM.get()))
                                .save(recipeOutput, "oririmod:scarlet_planks_from_stem");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_SCARLET_STEM.get())
                                .unlockedBy("has_stripped_scarlet_stem", has(ModBlocks.STRIPPED_SCARLET_STEM.get()))
                                .save(recipeOutput, "oririmod:scarlet_planks_from_stripped_stem");

                // Abyss Crown
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSS_CROWN_PLANKS.get(), 4)
                                .requires(ModBlocks.ABYSS_CROWN_LOG.get())
                                .unlockedBy("has_abyss_crown_log", has(ModBlocks.ABYSS_CROWN_LOG.get()))
                                .save(recipeOutput, "oririmod:abyss_crown_planks_from_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSS_CROWN_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_ABYSS_CROWN_LOG.get())
                                .unlockedBy("has_stripped_abyss_crown_log",
                                                has(ModBlocks.STRIPPED_ABYSS_CROWN_LOG.get()))
                                .save(recipeOutput, "oririmod:abyss_crown_planks_from_stripped_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSS_CROWN_PLANKS.get(), 4)
                                .requires(ModBlocks.ABYSS_CROWN_STEM.get())
                                .unlockedBy("has_abyss_crown_stem", has(ModBlocks.ABYSS_CROWN_STEM.get()))
                                .save(recipeOutput, "oririmod:abyss_crown_planks_from_stem");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSS_CROWN_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_ABYSS_CROWN_STEM.get())
                                .unlockedBy("has_stripped_abyss_crown_stem",
                                                has(ModBlocks.STRIPPED_ABYSS_CROWN_STEM.get()))
                                .save(recipeOutput, "oririmod:abyss_crown_planks_from_stripped_stem");

                // Epoch Wood
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.EPOCH_WOOD_PLANKS.get(), 4)
                                .requires(ModBlocks.EPOCH_WOOD_LOG.get())
                                .unlockedBy("has_epoch_wood_log", has(ModBlocks.EPOCH_WOOD_LOG.get()))
                                .save(recipeOutput, "oririmod:epoch_wood_planks_from_log");

                // Vile Wood
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.VILE_PLANKS.get(), 4)
                                .requires(ModBlocks.VILE_VINE_BLOCK.get())
                                .unlockedBy("has_vile_vine_block", has(ModBlocks.VILE_VINE_BLOCK.get()))
                                .save(recipeOutput, "oririmod:vile_planks_from_vine");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.VILE_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_VILE_VINE.get())
                                .unlockedBy("has_stripped_vile_vine", has(ModBlocks.STRIPPED_VILE_VINE.get()))
                                .save(recipeOutput, "oririmod:vile_planks_from_stripped_vine");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.EPOCH_WOOD_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_EPOCH_WOOD_LOG.get())
                                .unlockedBy("has_stripped_epoch_wood_log", has(ModBlocks.STRIPPED_EPOCH_WOOD_LOG.get()))
                                .save(recipeOutput, "oririmod:epoch_wood_planks_from_stripped_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.EPOCH_WOOD_PLANKS.get(), 4)
                                .requires(ModBlocks.EPOCH_WOOD.get())
                                .unlockedBy("has_epoch_wood", has(ModBlocks.EPOCH_WOOD.get()))
                                .save(recipeOutput, "oririmod:epoch_wood_planks_from_wood");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.EPOCH_WOOD_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_EPOCH_WOOD.get())
                                .unlockedBy("has_stripped_epoch_wood", has(ModBlocks.STRIPPED_EPOCH_WOOD.get()))
                                .save(recipeOutput, "oririmod:epoch_wood_planks_from_stripped_wood");

                // Upgraded Epoch Sapling
                stairBuilder(ModBlocks.EPOCH_STAIRS.get(), Ingredient.of(ModBlocks.EPOCH_WOOD_PLANKS))
                                .unlockedBy("has_epoch_wood_planks", has(ModBlocks.EPOCH_WOOD_PLANKS)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.EPOCH_SLAB.get(), ModBlocks.EPOCH_WOOD_PLANKS.get());
                fenceBuilder(ModBlocks.EPOCH_FENCE.get(), Ingredient.of(ModBlocks.EPOCH_WOOD_PLANKS))
                                .unlockedBy("has_epoch_wood_planks", has(ModBlocks.EPOCH_WOOD_PLANKS)).save(recipeOutput);
                fenceGateBuilder(ModBlocks.EPOCH_GATE.get(), Ingredient.of(ModBlocks.EPOCH_WOOD_PLANKS))
                                .unlockedBy("has_epoch_wood_planks", has(ModBlocks.EPOCH_WOOD_PLANKS)).save(recipeOutput);

                // ===== ELDER PINE RECIPES =====
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PINE_PLANKS.get(), 4)
                                .requires(ModBlocks.ELDER_PINE_LOG.get())
                                .unlockedBy("has_elder_pine_log", has(ModBlocks.ELDER_PINE_LOG.get()))
                                .save(recipeOutput, "oririmod:elder_pine_planks_from_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PINE_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_ELDER_PINE_LOG.get())
                                .unlockedBy("has_stripped_elder_pine_log", has(ModBlocks.STRIPPED_ELDER_PINE_LOG.get()))
                                .save(recipeOutput, "oririmod:elder_pine_planks_from_stripped_log");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PINE_PLANKS.get(), 4)
                                .requires(ModBlocks.ELDER_PINE_WOOD.get())
                                .unlockedBy("has_elder_pine_wood", has(ModBlocks.ELDER_PINE_WOOD.get()))
                                .save(recipeOutput, "oririmod:elder_pine_planks_from_wood");
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PINE_PLANKS.get(), 4)
                                .requires(ModBlocks.STRIPPED_ELDER_PINE_WOOD.get())
                                .unlockedBy("has_stripped_elder_pine_wood", has(ModBlocks.STRIPPED_ELDER_PINE_WOOD.get()))
                                .save(recipeOutput, "oririmod:elder_pine_planks_from_stripped_wood");

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PINE_WOOD.get(), 3)
                                .define('#', ModBlocks.ELDER_PINE_LOG.get())
                                .pattern("##").pattern("##")
                                .unlockedBy("has_elder_pine_log", has(ModBlocks.ELDER_PINE_LOG.get()))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.STRIPPED_ELDER_PINE_WOOD.get(), 3)
                                .define('#', ModBlocks.STRIPPED_ELDER_PINE_LOG.get())
                                .pattern("##").pattern("##")
                                .unlockedBy("has_stripped_elder_pine_log", has(ModBlocks.STRIPPED_ELDER_PINE_LOG.get()))
                                .save(recipeOutput);

                stairBuilder(ModBlocks.ELDER_PINE_STAIRS.get(), Ingredient.of(ModBlocks.ELDER_PINE_PLANKS))
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.ELDER_PINE_SLAB.get(), ModBlocks.ELDER_PINE_PLANKS.get());
                fenceBuilder(ModBlocks.ELDER_PINE_FENCE.get(), Ingredient.of(ModBlocks.ELDER_PINE_PLANKS))
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS)).save(recipeOutput);
                fenceGateBuilder(ModBlocks.ELDER_PINE_GATE.get(), Ingredient.of(ModBlocks.ELDER_PINE_PLANKS))
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS)).save(recipeOutput);
                doorBuilder(ModBlocks.ELDER_PINE_DOOR.get(), Ingredient.of(ModBlocks.ELDER_PINE_PLANKS))
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS)).save(recipeOutput);
                trapdoorBuilder(ModBlocks.ELDER_PINE_TRAPDOOR.get(), Ingredient.of(ModBlocks.ELDER_PINE_PLANKS))
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS)).save(recipeOutput);
                buttonBuilder(ModBlocks.ELDER_PINE_BUTTON.get(), Ingredient.of(ModBlocks.ELDER_PINE_PLANKS))
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS)).save(recipeOutput);
                pressurePlate(recipeOutput, ModBlocks.ELDER_PINE_PRESSURE_PLATE.get(), ModBlocks.ELDER_PINE_PLANKS.get());

                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_SIGN.get(), 3)
                                .define('#', ModBlocks.ELDER_PINE_PLANKS.get())
                                .define('X', Items.STICK)
                                .pattern("###").pattern("###").pattern(" X ")
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS.get()))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_HANGING_SIGN.get(), 6)
                                .define('#', ModBlocks.STRIPPED_ELDER_PINE_LOG.get())
                                .define('X', Items.CHAIN)
                                .pattern("X X").pattern("###").pattern("###")
                                .unlockedBy("has_stripped_elder_pine_log", has(ModBlocks.STRIPPED_ELDER_PINE_LOG.get()))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_BOAT.get())
                                .define('#', ModBlocks.ELDER_PINE_PLANKS.get())
                                .pattern("# #").pattern("###")
                                .unlockedBy("has_elder_pine_planks", has(ModBlocks.ELDER_PINE_PLANKS.get()))
                                .save(recipeOutput);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.TRANSPORTATION, net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_CHEST_BOAT.get())
                                .requires(Blocks.CHEST)
                                .requires(net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_BOAT.get())
                                .unlockedBy("has_elder_pine_boat", has(net.ganyusbathwater.oririmod.item.ModItems.ELDER_PINE_BOAT.get()))
                                .save(recipeOutput);

                // ===== CALICHE RECIPES =====
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE.get(), 4)
                                .define('#', ModBlocks.CALICHE.get())
                                .pattern("##").pattern("##")
                                .unlockedBy("has_caliche", has(ModBlocks.CALICHE.get()))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICKS.get(), 4)
                                .define('#', ModBlocks.POLISHED_CALICHE.get())
                                .pattern("##").pattern("##")
                                .unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE.get()))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_CALICHE.get(), 1)
                                .define('#', ModBlocks.CALICHE_SLAB.get())
                                .pattern("#").pattern("#")
                                .unlockedBy("has_caliche_slab", has(ModBlocks.CALICHE_SLAB.get()))
                                .save(recipeOutput);

                stairBuilder(ModBlocks.CALICHE_STAIRS.get(), Ingredient.of(ModBlocks.CALICHE))
                                .unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_SLAB.get(), ModBlocks.CALICHE.get());
                wall(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_WALL.get(), ModBlocks.CALICHE.get());

                stairBuilder(ModBlocks.POLISHED_CALICHE_STAIRS.get(), Ingredient.of(ModBlocks.POLISHED_CALICHE))
                                .unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_SLAB.get(), ModBlocks.POLISHED_CALICHE.get());
                wall(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_WALL.get(), ModBlocks.POLISHED_CALICHE.get());

                stairBuilder(ModBlocks.CALICHE_BRICK_STAIRS.get(), Ingredient.of(ModBlocks.CALICHE_BRICKS))
                                .unlockedBy("has_caliche_bricks", has(ModBlocks.CALICHE_BRICKS)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_SLAB.get(), ModBlocks.CALICHE_BRICKS.get());
                wall(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_WALL.get(), ModBlocks.CALICHE_BRICKS.get());

                // Caliche Stonecutting
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_STAIRS.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:caliche_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_SLAB.get(), 2).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:caliche_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_WALL.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:caliche_wall_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:polished_caliche_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_STAIRS.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:polished_caliche_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_SLAB.get(), 2).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:polished_caliche_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_WALL.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:polished_caliche_wall_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICKS.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:caliche_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_STAIRS.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:caliche_brick_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_SLAB.get(), 2).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:caliche_brick_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_WALL.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:caliche_brick_wall_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_CALICHE.get()).unlockedBy("has_caliche", has(ModBlocks.CALICHE)).save(recipeOutput, "oririmod:chiseled_caliche_stonecutting");

                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_STAIRS.get()).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:polished_caliche_stairs_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_SLAB.get(), 2).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:polished_caliche_slab_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_CALICHE_WALL.get()).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:polished_caliche_wall_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICKS.get()).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:caliche_bricks_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_STAIRS.get()).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:caliche_brick_stairs_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_SLAB.get(), 2).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:caliche_brick_slab_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_WALL.get()).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:caliche_brick_wall_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_CALICHE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_CALICHE.get()).unlockedBy("has_polished_caliche", has(ModBlocks.POLISHED_CALICHE)).save(recipeOutput, "oririmod:chiseled_caliche_from_polished_stonecutting");

                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_STAIRS.get()).unlockedBy("has_caliche_bricks", has(ModBlocks.CALICHE_BRICKS)).save(recipeOutput, "oririmod:caliche_brick_stairs_from_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_SLAB.get(), 2).unlockedBy("has_caliche_bricks", has(ModBlocks.CALICHE_BRICKS)).save(recipeOutput, "oririmod:caliche_brick_slab_from_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CALICHE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CALICHE_BRICK_WALL.get()).unlockedBy("has_caliche_bricks", has(ModBlocks.CALICHE_BRICKS)).save(recipeOutput, "oririmod:caliche_brick_wall_from_bricks_stonecutting");

                // ===== ABYSS SAND RECIPES =====
                // 4 Abyss Sand -> 1 Abyssal Basalt
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT.get(), 1)
                                .define('#', ModBlocks.ABYSS_SAND.get())
                                .pattern("##")
                                .pattern("##")
                                .unlockedBy("has_abyss_sand", has(ModBlocks.ABYSS_SAND.get()))
                                .save(recipeOutput, "oririmod:abyssal_basalt_from_abyss_sand");

                // Smelting & Blasting Abyss Sand -> Tinted Glass
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.ABYSS_SAND.get()), RecipeCategory.BUILDING_BLOCKS,
                                                net.minecraft.world.level.block.Blocks.TINTED_GLASS, 0.1f, 200)
                                .unlockedBy("has_abyss_sand", has(ModBlocks.ABYSS_SAND.get()))
                                .save(recipeOutput, "oririmod:tinted_glass_from_smelting_abyss_sand");
                SimpleCookingRecipeBuilder
                                .blasting(Ingredient.of(ModBlocks.ABYSS_SAND.get()), RecipeCategory.BUILDING_BLOCKS,
                                                net.minecraft.world.level.block.Blocks.TINTED_GLASS, 0.1f, 100)
                                .unlockedBy("has_abyss_sand", has(ModBlocks.ABYSS_SAND.get()))
                                .save(recipeOutput, "oririmod:tinted_glass_from_blasting_abyss_sand");

                // ===== ABYSSAL BASALT RECIPES =====
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT.get(), 4)
                                .define('#', ModBlocks.ABYSSAL_BASALT.get())
                                .pattern("##").pattern("##")
                                .unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT.get()))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICKS.get(), 4)
                                .define('#', ModBlocks.POLISHED_ABYSSAL_BASALT.get())
                                .pattern("##").pattern("##")
                                .unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT.get()))
                                .save(recipeOutput);

                stairBuilder(ModBlocks.ABYSSAL_BASALT_STAIRS.get(), Ingredient.of(ModBlocks.ABYSSAL_BASALT))
                                .unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_SLAB.get(), ModBlocks.ABYSSAL_BASALT.get());

                stairBuilder(ModBlocks.POLISHED_ABYSSAL_BASALT_STAIRS.get(), Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT))
                                .unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB.get(), ModBlocks.POLISHED_ABYSSAL_BASALT.get());
                wall(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_WALL.get(), ModBlocks.POLISHED_ABYSSAL_BASALT.get());

                stairBuilder(ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS.get(), Ingredient.of(ModBlocks.ABYSSAL_BASALT_BRICKS))
                                .unlockedBy("has_abyssal_basalt_bricks", has(ModBlocks.ABYSSAL_BASALT_BRICKS)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get(), ModBlocks.ABYSSAL_BASALT_BRICKS.get());
                wall(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_WALL.get(), ModBlocks.ABYSSAL_BASALT_BRICKS.get());

                // Abyssal Basalt Stonecutting
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_STAIRS.get()).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_SLAB.get(), 2).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT.get()).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:polished_abyssal_basalt_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_STAIRS.get()).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:polished_abyssal_basalt_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB.get(), 2).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:polished_abyssal_basalt_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_WALL.get()).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:polished_abyssal_basalt_wall_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICKS.get()).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS.get()).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_brick_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get(), 2).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_brick_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_WALL.get()).unlockedBy("has_abyssal_basalt", has(ModBlocks.ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_brick_wall_stonecutting");

                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_STAIRS.get()).unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput, "oririmod:polished_abyssal_basalt_stairs_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_SLAB.get(), 2).unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput, "oririmod:polished_abyssal_basalt_slab_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_ABYSSAL_BASALT_WALL.get()).unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput, "oririmod:polished_abyssal_basalt_wall_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICKS.get()).unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_bricks_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS.get()).unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_brick_stairs_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get(), 2).unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_brick_slab_from_polished_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.POLISHED_ABYSSAL_BASALT), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_WALL.get()).unlockedBy("has_polished_abyssal_basalt", has(ModBlocks.POLISHED_ABYSSAL_BASALT)).save(recipeOutput, "oririmod:abyssal_basalt_brick_wall_from_polished_stonecutting");

                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_STAIRS.get()).unlockedBy("has_abyssal_basalt_bricks", has(ModBlocks.ABYSSAL_BASALT_BRICKS)).save(recipeOutput, "oririmod:abyssal_basalt_brick_stairs_from_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_SLAB.get(), 2).unlockedBy("has_abyssal_basalt_bricks", has(ModBlocks.ABYSSAL_BASALT_BRICKS)).save(recipeOutput, "oririmod:abyssal_basalt_brick_slab_from_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.ABYSSAL_BASALT_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.ABYSSAL_BASALT_BRICK_WALL.get()).unlockedBy("has_abyssal_basalt_bricks", has(ModBlocks.ABYSSAL_BASALT_BRICKS)).save(recipeOutput, "oririmod:abyssal_basalt_brick_wall_from_bricks_stonecutting");

                // ===== BENTHIC SPONGE SMELTING =====
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.WET_BENTHIC_SPONGE), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.BENTHIC_SPONGE.get(), 0.15f, 200)
                                .unlockedBy("has_wet_benthic_sponge", has(ModBlocks.WET_BENTHIC_SPONGE))
                                .save(recipeOutput, "oririmod:benthic_sponge_from_smelting");

                // --- Scarlet Stone Recipes ---
                // Scarlet Stone from Cobblestone
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SCARLET_COBBLESTONE), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.SCARLET_STONE.get(), 0.1f, 200)
                                .unlockedBy("has_scarlet_cobblestone", has(ModBlocks.SCARLET_COBBLESTONE))
                                .save(recipeOutput, "oririmod:scarlet_stone_from_smelting");

                // Scarlet Stone Bricks
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_STONE_BRICKS, 4)
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModBlocks.SCARLET_STONE)
                                .unlockedBy("has_scarlet_stone", has(ModBlocks.SCARLET_STONE)).save(recipeOutput);

                // Chiseled Scarlet Stone Bricks
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SCARLET_STONE_BRICKS, 1)
                                .pattern("B")
                                .pattern("B")
                                .define('B', ModBlocks.SCARLET_STONE_BRICKS)
                                .unlockedBy("has_scarlet_stone_bricks", has(ModBlocks.SCARLET_STONE_BRICKS))
                                .save(recipeOutput);

                // Cracked Scarlet Stone Bricks
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SCARLET_STONE_BRICKS), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.CRACKED_SCARLET_STONE_BRICKS.get(), 0.1f, 200)
                                .unlockedBy("has_scarlet_stone_bricks", has(ModBlocks.SCARLET_STONE_BRICKS))
                                .save(recipeOutput, "oririmod:cracked_scarlet_stone_bricks_from_smelting");

                // Mossy Scarlet Stone Bricks
                ShapelessRecipeBuilder
                                .shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOSSY_SCARLET_STONE_BRICKS, 1)
                                .requires(ModBlocks.SCARLET_STONE_BRICKS)
                                .requires(ModBlocks.SCARLET_VINE)
                                .unlockedBy("has_scarlet_vine", has(ModBlocks.SCARLET_VINE)).save(recipeOutput);

                // Smooth Scarlet Stone
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SCARLET_STONE), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.SMOOTH_SCARLET_STONE.get(), 0.1f, 200)
                                .unlockedBy("has_scarlet_stone", has(ModBlocks.SCARLET_STONE))
                                .save(recipeOutput, "oririmod:smooth_scarlet_stone_from_smelting");

                // Smooth Scarlet Stone Slab
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, ModBlocks.SMOOTH_SCARLET_STONE_SLAB.get(),
                                ModBlocks.SMOOTH_SCARLET_STONE.get());

                // --- Scarlet Deepslate Recipes ---
                // Scarlet Deepslate from Cobbled Scarlet Deepslate
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.COBBLED_SCARLET_DEEPSLATE), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.SCARLET_DEEPSLATE.get(), 0.1f, 200)
                                .unlockedBy("has_cobbled_scarlet_deepslate", has(ModBlocks.COBBLED_SCARLET_DEEPSLATE))
                                .save(recipeOutput, "oririmod:scarlet_deepslate_from_smelting");

                // Cobbled Scarlet Deepslate -> Polished Scarlet Deepslate
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.POLISHED_SCARLET_DEEPSLATE, 4)
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModBlocks.COBBLED_SCARLET_DEEPSLATE)
                                .unlockedBy("has_cobbled_scarlet_deepslate", has(ModBlocks.COBBLED_SCARLET_DEEPSLATE))
                                .save(recipeOutput);

                // Polished Scarlet Deepslate -> Scarlet Deepslate Bricks
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_DEEPSLATE_BRICKS, 4)
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModBlocks.POLISHED_SCARLET_DEEPSLATE)
                                .unlockedBy("has_polished_scarlet_deepslate", has(ModBlocks.POLISHED_SCARLET_DEEPSLATE))
                                .save(recipeOutput);

                // Scarlet Deepslate Bricks -> Scarlet Deepslate Tiles
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SCARLET_DEEPSLATE_TILES, 4)
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModBlocks.SCARLET_DEEPSLATE_BRICKS)
                                .unlockedBy("has_scarlet_deepslate_bricks", has(ModBlocks.SCARLET_DEEPSLATE_BRICKS))
                                .save(recipeOutput);

                // Chiseled Scarlet Deepslate
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SCARLET_DEEPSLATE, 1)
                                .pattern("B")
                                .pattern("B")
                                .define('B', ModBlocks.POLISHED_SCARLET_DEEPSLATE)
                                .unlockedBy("has_polished_scarlet_deepslate", has(ModBlocks.POLISHED_SCARLET_DEEPSLATE))
                                .save(recipeOutput);

                // Cracked Scarlet Deepslate Bricks
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SCARLET_DEEPSLATE_BRICKS),
                                                RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.CRACKED_SCARLET_DEEPSLATE_BRICKS.get(), 0.1f, 200)
                                .unlockedBy("has_scarlet_deepslate_bricks", has(ModBlocks.SCARLET_DEEPSLATE_BRICKS))
                                .save(recipeOutput, "oririmod:cracked_scarlet_deepslate_bricks_from_smelting");

                // Cracked Scarlet Deepslate Tiles
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SCARLET_DEEPSLATE_TILES),
                                                RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.CRACKED_SCARLET_DEEPSLATE_TILES.get(), 0.1f, 200)
                                .unlockedBy("has_scarlet_deepslate_tiles", has(ModBlocks.SCARLET_DEEPSLATE_TILES))
                                .save(recipeOutput, "oririmod:cracked_scarlet_deepslate_tiles_from_smelting");

                // Dragon Iron Ingot
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModItems.RAW_DRAGON_IRON), RecipeCategory.MISC,
                                                ModItems.DRAGON_IRON_INGOT.get(), 0.1f, 200)
                                .unlockedBy("has_raw_dragon_iron", has(ModItems.RAW_DRAGON_IRON))
                                .save(recipeOutput, "oririmod:dragon_iron_ingot_from_smelting");

                // --- Sol Sand Recipes ---
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SOL_SAND), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.SOL_GLASS.get(), 0.1f, 200)
                                .unlockedBy("has_sol_sand", has(ModBlocks.SOL_SAND))
                                .save(recipeOutput, "oririmod:sol_glass_from_smelting");

                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.SOL_GLASS_PANE.get(), 16)
                                .pattern("XXX")
                                .pattern("XXX")
                                .define('X', ModBlocks.SOL_GLASS)
                                .unlockedBy("has_sol_glass", has(ModBlocks.SOL_GLASS))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE, 1)
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModBlocks.SOL_SAND)
                                .unlockedBy("has_sol_sand", has(ModBlocks.SOL_SAND)).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CUT_SOL_SANDSTONE, 4)
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModBlocks.SOL_SANDSTONE)
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE)).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SOL_SANDSTONE, 1)
                                .pattern("B")
                                .pattern("B")
                                .define('B', ModBlocks.SOL_SANDSTONE)
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE)).save(recipeOutput);

                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.SMOOTH_SOL_SANDSTONE.get(), 0.1f, 200)
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:smooth_sol_sandstone_from_smelting");

                // Sol Sandstone Bricks
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICKS, 4)
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModBlocks.CUT_SOL_SANDSTONE)
                                .unlockedBy("has_cut_sol_sandstone", has(ModBlocks.CUT_SOL_SANDSTONE))
                                .save(recipeOutput);

                makeStoneRecipes(recipeOutput, "sol_sandstone_bricks",
                                ModBlocks.SOL_SANDSTONE_BRICKS.get(),
                                ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get(),
                                ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get(),
                                ModBlocks.SOL_SANDSTONE_BRICK_WALL.get());

                makeStoneRecipes(recipeOutput, "mossy_sol_sandstone_bricks",
                                ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS.get(),
                                ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_STAIRS.get(),
                                ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_SLAB.get(),
                                ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_WALL.get());

                // Chiseled Sol Sandstone Bricks (2x Sol Sandstone Brick Slabs, matching vanilla Chiseled Stone Bricks)
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS, 1)
                                .pattern("B")
                                .pattern("B")
                                .define('B', ModBlocks.SOL_SANDSTONE_BRICK_SLAB)
                                .unlockedBy("has_sol_sandstone_brick_slab", has(ModBlocks.SOL_SANDSTONE_BRICK_SLAB))
                                .save(recipeOutput);

                // Cracked Sol Sandstone Bricks (Smelting)
                SimpleCookingRecipeBuilder
                                .smelting(Ingredient.of(ModBlocks.SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS,
                                                ModBlocks.CRACKED_SOL_SANDSTONE_BRICKS.get(), 0.1f, 200)
                                .unlockedBy("has_sol_sandstone_bricks", has(ModBlocks.SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:cracked_sol_sandstone_bricks_from_smelting");

                // Mossy Sol Sandstone Bricks (Vine & Moss Block, matching vanilla Mossy Stone Bricks)
                ShapelessRecipeBuilder
                                .shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS, 1)
                                .requires(ModBlocks.SOL_SANDSTONE_BRICKS)
                                .requires(Blocks.VINE)
                                .group("mossy_sol_sandstone_bricks")
                                .unlockedBy("has_vine", has(Blocks.VINE))
                                .save(recipeOutput, "oririmod:mossy_sol_sandstone_bricks_from_vine");

                ShapelessRecipeBuilder
                                .shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS, 1)
                                .requires(ModBlocks.SOL_SANDSTONE_BRICKS)
                                .requires(Blocks.MOSS_BLOCK)
                                .group("mossy_sol_sandstone_bricks")
                                .unlockedBy("has_moss_block", has(Blocks.MOSS_BLOCK))
                                .save(recipeOutput, "oririmod:mossy_sol_sandstone_bricks_from_moss_block");

                // Sol Sandstone Bricks Stonecutting
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICKS.get())
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_bricks_from_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get())
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_stairs_from_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get(), 2)
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_slab_from_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_WALL.get())
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_wall_from_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS.get())
                                .unlockedBy("has_sol_sandstone", has(ModBlocks.SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:chiseled_sol_sandstone_bricks_from_sol_sandstone_stonecutting");

                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CUT_SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICKS.get())
                                .unlockedBy("has_cut_sol_sandstone", has(ModBlocks.CUT_SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_bricks_from_cut_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CUT_SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get())
                                .unlockedBy("has_cut_sol_sandstone", has(ModBlocks.CUT_SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_stairs_from_cut_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CUT_SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get(), 2)
                                .unlockedBy("has_cut_sol_sandstone", has(ModBlocks.CUT_SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_slab_from_cut_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CUT_SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_WALL.get())
                                .unlockedBy("has_cut_sol_sandstone", has(ModBlocks.CUT_SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_wall_from_cut_sol_sandstone_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.CUT_SOL_SANDSTONE), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS.get())
                                .unlockedBy("has_cut_sol_sandstone", has(ModBlocks.CUT_SOL_SANDSTONE))
                                .save(recipeOutput, "oririmod:chiseled_sol_sandstone_bricks_from_cut_sol_sandstone_stonecutting");

                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_STAIRS.get())
                                .unlockedBy("has_sol_sandstone_bricks", has(ModBlocks.SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_stairs_from_sol_sandstone_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_SLAB.get(), 2)
                                .unlockedBy("has_sol_sandstone_bricks", has(ModBlocks.SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_slab_from_sol_sandstone_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.SOL_SANDSTONE_BRICK_WALL.get())
                                .unlockedBy("has_sol_sandstone_bricks", has(ModBlocks.SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:sol_sandstone_brick_wall_from_sol_sandstone_bricks_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SOL_SANDSTONE_BRICKS.get())
                                .unlockedBy("has_sol_sandstone_bricks", has(ModBlocks.SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:chiseled_sol_sandstone_bricks_from_sol_sandstone_bricks_stonecutting");

                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_STAIRS.get())
                                .unlockedBy("has_mossy_sol_sandstone_bricks", has(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:mossy_sol_sandstone_brick_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_SLAB.get(), 2)
                                .unlockedBy("has_mossy_sol_sandstone_bricks", has(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:mossy_sol_sandstone_brick_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS), RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOSSY_SOL_SANDSTONE_BRICK_WALL.get())
                                .unlockedBy("has_mossy_sol_sandstone_bricks", has(ModBlocks.MOSSY_SOL_SANDSTONE_BRICKS))
                                .save(recipeOutput, "oririmod:mossy_sol_sandstone_brick_wall_stonecutting");

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.REVIVAL_SHRINE, 1)
                                .pattern("AAA")
                                .pattern("ABA")
                                .pattern("CCC")
                                .define('A', Blocks.WHITE_WOOL)
                                .define('B', ModItems.HOLLOW_SOUL)
                                .define('C', Blocks.GOLD_BLOCK)
                                .unlockedBy("has_hollow_soul", has(ModItems.HOLLOW_SOUL)).save(recipeOutput);

                // --- Sword Conversions ---
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModBlocks.TILTED_BROKEN_SWORD_BLOCK, 1)
                                .requires(ModBlocks.BROKEN_SWORD_BLOCK)
                                .unlockedBy("has_broken_sword_block", has(ModBlocks.BROKEN_SWORD_BLOCK))
                                .save(recipeOutput);

                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModBlocks.BROKEN_SWORD_BLOCK, 1)
                                .requires(ModBlocks.TILTED_BROKEN_SWORD_BLOCK)
                                .unlockedBy("has_tilted_broken_sword_block", has(ModBlocks.TILTED_BROKEN_SWORD_BLOCK))
                                .save(recipeOutput, "oririmod:broken_sword_block_from_tilted");

                // --- Blood Sludge & Pus Sludge Conversions ---
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.SLIME_BALL, 4)
                                .requires(ModBlocks.BLOOD_SLUDGE.get())
                                .unlockedBy("has_blood_sludge", has(ModBlocks.BLOOD_SLUDGE.get()))
                                .save(recipeOutput, "oririmod:slime_balls_from_blood_sludge");

                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.SLIME_BALL, 4)
                                .requires(ModBlocks.PUS_SLUDGE.get())
                                .unlockedBy("has_pus_sludge", has(ModBlocks.PUS_SLUDGE.get()))
                                .save(recipeOutput, "oririmod:slime_balls_from_pus_sludge");

                // --- Sepsis Ore, Ingot & Block Recipes ---
                SimpleCookingRecipeBuilder.smelting(
                                Ingredient.of(ModItems.SEPSIS_ORE.get()),
                                RecipeCategory.MISC, ModItems.SEPSIS_INGOT.get(), 1.2F, 200)
                                .unlockedBy("has_sepsis_ore", has(ModItems.SEPSIS_ORE.get()))
                                .save(recipeOutput, "oririmod:sepsis_ingot_from_smelting_sepsis_ore");

                SimpleCookingRecipeBuilder.blasting(
                                Ingredient.of(ModItems.SEPSIS_ORE.get()),
                                RecipeCategory.MISC, ModItems.SEPSIS_INGOT.get(), 1.2F, 100)
                                .unlockedBy("has_sepsis_ore", has(ModItems.SEPSIS_ORE.get()))
                                .save(recipeOutput, "oririmod:sepsis_ingot_from_blasting_sepsis_ore");

                SimpleCookingRecipeBuilder.smelting(
                                Ingredient.of(ModBlocks.SEPSIS_ORE_BLOCK.get()),
                                RecipeCategory.MISC, ModItems.SEPSIS_INGOT.get(), 1.2F, 200)
                                .unlockedBy("has_sepsis_ore_block", has(ModBlocks.SEPSIS_ORE_BLOCK.get()))
                                .save(recipeOutput, "oririmod:sepsis_ingot_from_smelting_sepsis_ore_block");

                SimpleCookingRecipeBuilder.blasting(
                                Ingredient.of(ModBlocks.SEPSIS_ORE_BLOCK.get()),
                                RecipeCategory.MISC, ModItems.SEPSIS_INGOT.get(), 1.2F, 100)
                                .unlockedBy("has_sepsis_ore_block", has(ModBlocks.SEPSIS_ORE_BLOCK.get()))
                                .save(recipeOutput, "oririmod:sepsis_ingot_from_blasting_sepsis_ore_block");

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.SEPSIS_INGOT_BLOCK.get())
                                .pattern("III")
                                .pattern("III")
                                .pattern("III")
                                .define('I', ModItems.SEPSIS_INGOT.get())
                                .unlockedBy("has_sepsis_ingot", has(ModItems.SEPSIS_INGOT.get()))
                                .save(recipeOutput, "oririmod:sepsis_ingot_block_from_ingots");

                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.SEPSIS_INGOT.get(), 9)
                                .requires(ModBlocks.SEPSIS_INGOT_BLOCK.get())
                                .unlockedBy("has_sepsis_ingot_block", has(ModBlocks.SEPSIS_INGOT_BLOCK.get()))
                                .save(recipeOutput, "oririmod:sepsis_ingots_from_block");

                // --- Pus Sac Cooking Recipes (Furnace, Smoker, Campfire) ---
                SimpleCookingRecipeBuilder.smelting(
                                Ingredient.of(ModItems.PUS_SAC.get()),
                                RecipeCategory.FOOD, ModItems.COOKED_PUS_SAC.get(), 0.35F, 200)
                                .unlockedBy("has_pus_sac", has(ModItems.PUS_SAC.get()))
                                .save(recipeOutput, "oririmod:cooked_pus_sac_from_smelting");

                SimpleCookingRecipeBuilder.smoking(
                                Ingredient.of(ModItems.PUS_SAC.get()),
                                RecipeCategory.FOOD, ModItems.COOKED_PUS_SAC.get(), 0.35F, 100)
                                .unlockedBy("has_pus_sac", has(ModItems.PUS_SAC.get()))
                                .save(recipeOutput, "oririmod:cooked_pus_sac_from_smoking");

                SimpleCookingRecipeBuilder.campfireCooking(
                                Ingredient.of(ModItems.PUS_SAC.get()),
                                RecipeCategory.FOOD, ModItems.COOKED_PUS_SAC.get(), 0.35F, 600)
                                .unlockedBy("has_pus_sac", has(ModItems.PUS_SAC.get()))
                                .save(recipeOutput, "oririmod:cooked_pus_sac_from_campfire");

                // --- Blood Ball & Pus Ball <-> Sludge Block (2x2 <-> 4 balls) ---
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.BLOOD_SLUDGE.get())
                                .pattern("BB")
                                .pattern("BB")
                                .define('B', ModItems.BLOOD_BALL.get())
                                .unlockedBy("has_blood_ball", has(ModItems.BLOOD_BALL.get()))
                                .save(recipeOutput, "oririmod:blood_sludge_from_blood_balls");

                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.BLOOD_BALL.get(), 4)
                                .requires(ModBlocks.BLOOD_SLUDGE.get())
                                .unlockedBy("has_blood_sludge", has(ModBlocks.BLOOD_SLUDGE.get()))
                                .save(recipeOutput, "oririmod:blood_balls_from_blood_sludge");

                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.PUS_SLUDGE.get())
                                .pattern("PP")
                                .pattern("PP")
                                .define('P', ModItems.PUS_BALL.get())
                                .unlockedBy("has_pus_ball", has(ModItems.PUS_BALL.get()))
                                .save(recipeOutput, "oririmod:pus_sludge_from_pus_balls");

                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.PUS_BALL.get(), 4)
                                .requires(ModBlocks.PUS_SLUDGE.get())
                                .unlockedBy("has_pus_sludge", has(ModBlocks.PUS_SLUDGE.get()))
                                .save(recipeOutput, "oririmod:pus_balls_from_pus_sludge");

                // --- Abscess Cave Block Recipes ---
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.FLESH_STONE.get(), 8)
                                .pattern("SSS")
                                .pattern("SBS")
                                .pattern("SSS")
                                .define('S', ModBlocks.SCARLET_STONE.get())
                                .define('B', ModBlocks.BLOOD_SLUDGE.get())
                                .unlockedBy("has_blood_sludge", has(ModBlocks.BLOOD_SLUDGE.get()))
                                .save(recipeOutput, "oririmod:flesh_stone_from_scarlet_stone");

                SimpleCookingRecipeBuilder.smelting(
                                Ingredient.of(ModBlocks.FLESH_STONE.get()),
                                RecipeCategory.BUILDING_BLOCKS, ModBlocks.NECROTIC_FLESH_STONE.get(), 0.1F, 200)
                                .unlockedBy("has_flesh_stone", has(ModBlocks.FLESH_STONE.get()))
                                .save(recipeOutput, "oririmod:necrotic_flesh_stone_from_smelting");

                // --- Flesh Stone Variants ---
                makeStoneRecipes(recipeOutput, "flesh_stone", ModBlocks.FLESH_STONE.get(),
                                ModBlocks.FLESH_STONE_STAIRS.get(), ModBlocks.FLESH_STONE_SLAB.get(),
                                ModBlocks.FLESH_STONE_WALL.get());
                ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.FLESH_STONE_PRESSURE_PLATE.get(), 1)
                                .pattern("##")
                                .define('#', ModBlocks.FLESH_STONE.get())
                                .unlockedBy("has_flesh_stone", has(ModBlocks.FLESH_STONE.get()))
                                .save(recipeOutput);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, ModBlocks.FLESH_STONE_BUTTON.get(), 1)
                                .requires(ModBlocks.FLESH_STONE.get())
                                .unlockedBy("has_flesh_stone", has(ModBlocks.FLESH_STONE.get()))
                                .save(recipeOutput);
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.FLESH_STONE.get()),
                                RecipeCategory.BUILDING_BLOCKS, ModBlocks.FLESH_STONE_STAIRS.get())
                                .unlockedBy("has_flesh_stone", has(ModBlocks.FLESH_STONE.get()))
                                .save(recipeOutput, "oririmod:flesh_stone_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.FLESH_STONE.get()),
                                RecipeCategory.BUILDING_BLOCKS, ModBlocks.FLESH_STONE_SLAB.get(), 2)
                                .unlockedBy("has_flesh_stone", has(ModBlocks.FLESH_STONE.get()))
                                .save(recipeOutput, "oririmod:flesh_stone_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.FLESH_STONE.get()),
                                RecipeCategory.BUILDING_BLOCKS, ModBlocks.FLESH_STONE_WALL.get())
                                .unlockedBy("has_flesh_stone", has(ModBlocks.FLESH_STONE.get()))
                                .save(recipeOutput, "oririmod:flesh_stone_wall_stonecutting");

                // --- Necrotic Flesh Stone Variants ---
                makeStoneRecipes(recipeOutput, "necrotic_flesh_stone", ModBlocks.NECROTIC_FLESH_STONE.get(),
                                ModBlocks.NECROTIC_FLESH_STONE_STAIRS.get(), ModBlocks.NECROTIC_FLESH_STONE_SLAB.get(),
                                ModBlocks.NECROTIC_FLESH_STONE_WALL.get());
                ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.NECROTIC_FLESH_STONE_PRESSURE_PLATE.get(), 1)
                                .pattern("##")
                                .define('#', ModBlocks.NECROTIC_FLESH_STONE.get())
                                .unlockedBy("has_necrotic_flesh_stone", has(ModBlocks.NECROTIC_FLESH_STONE.get()))
                                .save(recipeOutput);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, ModBlocks.NECROTIC_FLESH_STONE_BUTTON.get(), 1)
                                .requires(ModBlocks.NECROTIC_FLESH_STONE.get())
                                .unlockedBy("has_necrotic_flesh_stone", has(ModBlocks.NECROTIC_FLESH_STONE.get()))
                                .save(recipeOutput);
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.NECROTIC_FLESH_STONE.get()),
                                RecipeCategory.BUILDING_BLOCKS, ModBlocks.NECROTIC_FLESH_STONE_STAIRS.get())
                                .unlockedBy("has_necrotic_flesh_stone", has(ModBlocks.NECROTIC_FLESH_STONE.get()))
                                .save(recipeOutput, "oririmod:necrotic_flesh_stone_stairs_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.NECROTIC_FLESH_STONE.get()),
                                RecipeCategory.BUILDING_BLOCKS, ModBlocks.NECROTIC_FLESH_STONE_SLAB.get(), 2)
                                .unlockedBy("has_necrotic_flesh_stone", has(ModBlocks.NECROTIC_FLESH_STONE.get()))
                                .save(recipeOutput, "oririmod:necrotic_flesh_stone_slab_stonecutting");
                SingleItemRecipeBuilder.stonecutting(Ingredient.of(ModBlocks.NECROTIC_FLESH_STONE.get()),
                                RecipeCategory.BUILDING_BLOCKS, ModBlocks.NECROTIC_FLESH_STONE_WALL.get())
                                .unlockedBy("has_necrotic_flesh_stone", has(ModBlocks.NECROTIC_FLESH_STONE.get()))
                                .save(recipeOutput, "oririmod:necrotic_flesh_stone_wall_stonecutting");

                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.PURULENT_MEMBRANE.get(), 8)
                                .pattern("PBP")
                                .pattern("BPB")
                                .define('P', ModItems.PUS_BALL.get())
                                .define('B', ModItems.BLOOD_BALL.get())
                                .unlockedBy("has_pus_ball", has(ModItems.PUS_BALL.get()))
                                .save(recipeOutput, "oririmod:purulent_membrane_from_balls");

                ShapelessRecipeBuilder.shapeless(RecipeCategory.DECORATIONS, ModBlocks.PUS_VEINS.get(), 1)
                                .requires(ModBlocks.SCARLET_VINE.get())
                                .requires(ModItems.PUS_BALL.get())
                                .unlockedBy("has_pus_ball", has(ModItems.PUS_BALL.get()))
                                .save(recipeOutput, "oririmod:pus_veins_from_scarlet_vine");

                /*
                 * ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.BISMUTH.get(),
                 * 9)
                 * .requires(ModBlocks.BISMUTH_BLOCK)
                 * .unlockedBy("has_bismuth_block",
                 * has(ModBlocks.BISMUTH_BLOCK)).save(recipeOutput);
                 * 
                 * ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.BISMUTH.get(),
                 * 18)
                 * .requires(ModBlocks.MAGIC_BLOCK)
                 * .unlockedBy("has_magic_block", has(ModBlocks.MAGIC_BLOCK))
                 * .save(recipeOutput, "oririmod:bismuth_from_magic_block");
                 * 
                 */
                makeArmorRecipes(recipeOutput, ModItems.PRISMARINE_IRON_INGOT.get(), ModItems.PRISMARINE_HELMET.get(),
                                ModItems.PRISMARINE_CHESTPLATE.get(), ModItems.PRISMARINE_LEGGINGS.get(),
                                ModItems.PRISMARINE_BOOTS.get());
                makeArmorRecipes(recipeOutput, ModItems.MOLTEN_INGOT.get(), ModItems.MOLTEN_HELMET.get(),
                                ModItems.MOLTEN_CHESTPLATE.get(), ModItems.MOLTEN_LEGGINGS.get(),
                                ModItems.MOLTEN_BOOTS.get());
                makeArmorRecipes(recipeOutput, ModItems.BLUE_ICE_INGOT.get(), ModItems.BLUE_ICE_HELMET.get(),
                                ModItems.BLUE_ICE_CHESTPLATE.get(), ModItems.BLUE_ICE_LEGGINGS.get(),
                                ModItems.BLUE_ICE_BOOTS.get());
                makeArmorRecipes(recipeOutput, ModItems.GILDED_NETHERRITE_INGOT.get(),
                                ModItems.GILDED_NETHERRITE_HELMET.get(), ModItems.GILDED_NETHERRITE_CHESTPLATE.get(),
                                ModItems.GILDED_NETHERRITE_LEGGINGS.get(), ModItems.GILDED_NETHERRITE_BOOTS.get());
                makeArmorRecipes(recipeOutput, ModItems.ANCIENT_INGOT.get(), ModItems.ANCIENT_HELMET.get(),
                                ModItems.ANCIENT_CHESTPLATE.get(), ModItems.ANCIENT_LEGGINGS.get(),
                                ModItems.ANCIENT_BOOTS.get());
                makeArmorRecipes(recipeOutput, ModItems.CRYSTAL_INGOT.get(), ModItems.CRYSTAL_HELMET.get(),
                                ModItems.CRYSTAL_CHESTPLATE.get(), ModItems.CRYSTAL_LEGGINGS.get(),
                                ModItems.CRYSTAL_BOOTS.get());
                makeArmorRecipes(recipeOutput, ModItems.SEPSIS_INGOT.get(), ModItems.SEPSIS_HELMET.get(),
                                ModItems.SEPSIS_CHESTPLATE.get(), ModItems.SEPSIS_LEGGINGS.get(),
                                ModItems.SEPSIS_BOOTS.get());

                ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SEPSIS_PICKAXE.get(), 1)
                                .pattern("III")
                                .pattern(" S ")
                                .pattern(" S ")
                                .define('I', ModItems.SEPSIS_INGOT.get())
                                .define('S', ModItems.IRON_STICK.get())
                                .unlockedBy("has_sepsis_ingot", has(ModItems.SEPSIS_INGOT.get()))
                                .unlockedBy("has_iron_stick", has(ModItems.IRON_STICK.get()))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.DRAGON_IRON_HELMET.get(), 1)
                                .pattern("III")
                                .pattern("IHI")
                                .define('I', ModItems.DRAGON_IRON_INGOT.get())
                                .define('H', Items.DRAGON_HEAD)
                                .unlockedBy("has_dragon_iron_ingot", has(ModItems.DRAGON_IRON_INGOT.get()))
                                .unlockedBy("has_dragon_head", has(Items.DRAGON_HEAD))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.DRAGON_IRON_CHESTPLATE.get(), 1)
                                .pattern("IHI")
                                .pattern("III")
                                .pattern("III")
                                .define('I', ModItems.DRAGON_IRON_INGOT.get())
                                .define('H', Items.DRAGON_HEAD)
                                .unlockedBy("has_dragon_iron_ingot", has(ModItems.DRAGON_IRON_INGOT.get()))
                                .unlockedBy("has_dragon_head", has(Items.DRAGON_HEAD))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.DRAGON_IRON_LEGGINGS.get(), 1)
                                .pattern("III")
                                .pattern("IHI")
                                .pattern("I I")
                                .define('I', ModItems.DRAGON_IRON_INGOT.get())
                                .define('H', Items.DRAGON_HEAD)
                                .unlockedBy("has_dragon_iron_ingot", has(ModItems.DRAGON_IRON_INGOT.get()))
                                .unlockedBy("has_dragon_head", has(Items.DRAGON_HEAD))
                                .save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.DRAGON_IRON_BOOTS.get(), 1)
                                .pattern("IHI")
                                .pattern("I I")
                                .define('I', ModItems.DRAGON_IRON_INGOT.get())
                                .define('H', Items.DRAGON_HEAD)
                                .unlockedBy("has_dragon_iron_ingot", has(ModItems.DRAGON_IRON_INGOT.get()))
                                .unlockedBy("has_dragon_head", has(Items.DRAGON_HEAD))
                                .save(recipeOutput);

                makeSwordRecipe(recipeOutput, ModItems.PRISMARINE_IRON_INGOT.get(), ModItems.PIRATE_SABER.get());
                makeSwordRecipe(recipeOutput, ModItems.MOLTEN_INGOT.get(), ModItems.SOLS_EMBRACE.get());
                makeSwordRecipe(recipeOutput, ModItems.BLUE_ICE_INGOT.get(), ModItems.ICE_SWORD.get());
                makeSwordRecipe(recipeOutput, ModItems.ANCIENT_INGOT.get(), ModItems.PANDORAS_BLADE.get());

                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.JADE_OATH.get(), 1)
                                .pattern(" W#")
                                .pattern(" #W")
                                .pattern("/  ")
                                .define('W', Items.WIND_CHARGE)
                                .define('#', ModItems.JADE.get())
                                .define('/', ModItems.IRON_STICK.get())
                                .unlockedBy("has_jade", has(ModItems.JADE.get()))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.ORAPHIM_BOW.get(), 1)
                                .pattern(" IS")
                                .pattern("I S")
                                .pattern(" IS")
                                .define('I', ModItems.CRYSTAL_INGOT.get())
                                .define('S', Items.STRING)
                                .unlockedBy("has_crystal_ingot", has(ModItems.CRYSTAL_INGOT.get())).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.ARCUS_LUCIS.get(), 1)
                                .pattern("OMA")
                                .pattern("NIN")
                                .pattern("BMC")
                                .define('O', ModItems.ORAPHIM_BOW.get())
                                .define('M', ModItems.MOON_STONE.get())
                                .define('N', ModBlocks.MANA_CRYSTAL_BLOCK.get())
                                .define('A', ModItems.ARBITER_CROSSBOW.get())
                                .define('B', Items.BOW)
                                .define('C', Items.CROSSBOW)
                                .define('I', ModItems.IRAS_SOUL_FRAGMENT.get())
                                .unlockedBy("has_oraphim_bow", has(ModItems.ORAPHIM_BOW.get())).save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.MAGIC_UPGRADE_TEMPLATE.get(), 2)
                                .pattern("ITI")
                                .pattern("ISI")
                                .pattern("III")
                                .define('S', ModBlocks.SCARLET_STONE.get())
                                .define('I', ModItems.MANA_MANIFESTATION.get())
                                .define('T', ModItems.MAGIC_UPGRADE_TEMPLATE.get())
                                .unlockedBy("has_magic_upgrade_template", has(ModItems.MAGIC_UPGRADE_TEMPLATE.get()))
                                .save(recipeOutput);

                makeScytheRecipe(recipeOutput, Items.OAK_PLANKS, ModItems.WOOD_SCYTHE.get());
                makeScytheRecipe(recipeOutput, Items.COBBLESTONE, ModItems.STONE_SCYTHE.get());
                makeScytheRecipe(recipeOutput, Items.IRON_INGOT, ModItems.IRON_SCYTHE.get());
                makeScytheRecipe(recipeOutput, Items.GOLD_INGOT, ModItems.GOLD_SCYTHE.get());
                makeScytheRecipe(recipeOutput, Items.DIAMOND, ModItems.DIAMOND_SCYTHE.get());

                SmithingTransformRecipeBuilder.smithing(
                                Ingredient.of(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                                Ingredient.of(ModItems.DIAMOND_SCYTHE.get()),
                                Ingredient.of(Items.NETHERITE_INGOT),
                                RecipeCategory.COMBAT,
                                ModItems.NETHERITE_SCYTHE.get())
                        .unlocks("has_netherite_ingot", has(Items.NETHERITE_INGOT))
                        .save(recipeOutput, "oririmod:netherite_scythe_smithing");

                makeScytheRecipe(recipeOutput, ModItems.ANCIENT_INGOT.get(), ModItems.ANCIENT_SCYTHE.get());
                makeScytheRecipe(recipeOutput, ModItems.BLUE_ICE_INGOT.get(), ModItems.BLACK_ICE_SCYTHE.get());
                makeScytheRecipe(recipeOutput, ModItems.CRYSTAL_INGOT.get(), ModItems.CRYSTAL_SCYTHE.get());
                makeScytheRecipe(recipeOutput, ModItems.GILDED_NETHERRITE_INGOT.get(), ModItems.GILDED_NETHERITE_SCYTHE.get());
                makeScytheRecipe(recipeOutput, ModItems.MOLTEN_INGOT.get(), ModItems.MOLTEN_SCYTHE.get());
                makeScytheRecipe(recipeOutput, ModItems.PRISMARINE_IRON_INGOT.get(), ModItems.PRISMARINE_SCYTHE.get());

                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.EQUINOX_TABLE.get())
                                .pattern(" Z ")
                                .pattern("YXY")
                                .define('X', Items.ENCHANTING_TABLE)
                                .define('Y', Items.NETHERITE_INGOT)
                                .define('Z', ModItems.MANA_MANIFESTATION.get())
                                .unlockedBy("has_mana_manifestation", has(ModItems.MANA_MANIFESTATION.get()))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.THE_HARBINGER.get())
                                .pattern("AIB")
                                .pattern("CDE")
                                .pattern("FHG")
                                .define('A', ModItems.NETHERITE_SCYTHE.get())
                                .define('B', ModItems.ANCIENT_SCYTHE.get())
                                .define('C', ModItems.BLACK_ICE_SCYTHE.get())
                                .define('D', ModItems.CRYSTAL_SCYTHE.get())
                                .define('E', ModItems.GILDED_NETHERITE_SCYTHE.get())
                                .define('F', ModItems.MOLTEN_SCYTHE.get())
                                .define('G', ModItems.PRISMARINE_SCYTHE.get())
                                .define('H', ModItems.MANA_MANIFESTATION.get())
                                .define('I', ModItems.POWER_SOUL.get())
                                .unlockedBy("has_mana_manifestation", has(ModItems.MANA_MANIFESTATION.get()))
                                .save(recipeOutput);

                ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, ModItems.MANA_IGNITER.get())
                                .requires(Items.IRON_INGOT)
                                .requires(ModItems.MANA_MANIFESTATION.get())
                                .unlockedBy("has_mana_manifestation", has(ModItems.MANA_MANIFESTATION.get()))
                                .save(recipeOutput);

                makeCustomArrow(recipeOutput, Items.TNT, ModItems.TNT_ARROW.get());
                makeCustomArrow(recipeOutput, ModItems.DRAGON_IRON_INGOT.get(), ModItems.DRAGON_IRON_ARROW.get());
                makeCustomArrow(recipeOutput, ModItems.BLUE_ICE_INGOT.get(), ModItems.FROST_ARROW.get());
                makeCustomArrow(recipeOutput, Items.COPPER_INGOT, ModItems.COPPER_ARROW.get());
                makeCustomArrow(recipeOutput, Items.ECHO_SHARD, ModItems.SONIC_ARROW.get());

                ShapelessRecipeBuilder.shapeless(RecipeCategory.COMBAT, ModItems.STAFF_OF_ALMIGHTY.get())
                                .requires(ModItems.STAFF_OF_FOREST.get())
                                .requires(ModItems.STAFF_OF_EARTH.get())
                                .requires(ModItems.STAFF_OF_WISE.get())
                                .requires(ModItems.STAFF_OF_VOID.get())
                                .requires(ModItems.STAFF_OF_COSMOS.get())
                                .requires(ModItems.ONE_THOUSAND_SCREAMS.get())
                                .requires(ModItems.STAFF_OF_HELL.get())
                                .requires(ModItems.BOOK_OF_WISE.get())
                                .requires(ModItems.IRAS_SOUL_FRAGMENT.get())
                                .unlockedBy("has_iras_soul", has(ModItems.IRAS_SOUL_FRAGMENT.get()))
                                .save(recipeOutput);

                makeStaff(recipeOutput, Ingredient.of(Items.STICK), Ingredient.of(ItemTags.SAPLINGS), ModItems.STAFF_OF_FOREST.get());
                makeStaff(recipeOutput, Ingredient.of(ModItems.IRON_STICK.get()), Ingredient.of(Items.GOLD_INGOT), ModItems.STAFF_OF_EARTH.get());
                makeStaff(recipeOutput, Ingredient.of(ModItems.IRON_STICK.get()), Ingredient.of(ModItems.JADE.get()), ModItems.STAFF_OF_WISE.get());
                makeStaff(recipeOutput, Ingredient.of(ModItems.IRON_STICK.get()), Ingredient.of(Items.ENDER_PEARL), ModItems.STAFF_OF_VOID.get());
                makeStaff(recipeOutput, Ingredient.of(ModItems.IRON_STICK.get()), Ingredient.of(ModItems.MOON_STONE.get()), ModItems.STAFF_OF_COSMOS.get());
                makeStaff(recipeOutput, Ingredient.of(Items.STICK), Ingredient.of(ModItems.FIRE_CRYSTAL.get()), ModItems.STAFF_OF_HELL.get());
                
                // Harvester
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.SOUL_HARVESTER.get())
                        .pattern("DSD")
                        .pattern("SCS")
                        .pattern("GSG")
                        .define('D', Items.DIAMOND_BLOCK)
                        .define('S', ModItems.IRON_STICK.get())
                        .define('C', Items.NETHER_STAR)
                        .define('G', ModItems.GILDED_NETHERRITE_INGOT.get())
                        .unlockedBy("has_nether_star", has(Items.NETHER_STAR))
                        .save(recipeOutput);

                // Emissive Clocker
                ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.EMISSIVE_CLOCKER.get())
                        .pattern("ILI")
                        .pattern("LRL")
                        .pattern("IDI")
                        .define('I', Items.IRON_INGOT)
                        .define('L', Items.REDSTONE_LAMP)
                        .define('R', Items.REPEATER)
                        .define('D', Items.REDSTONE)
                        .unlockedBy("has_repeater", has(Items.REPEATER))
                        .save(recipeOutput);

                // Harvester Upgrades generated via code
                HolderLookup.Provider lookup = this.lookupProvider.join();
                var enchantmentRegistry = lookup.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);

                // Looting (1-5)
                var lootingHolder = enchantmentRegistry.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LOOTING);
                for (int i = 1; i <= 5; i++) {
                    net.minecraft.world.item.enchantment.ItemEnchantments.Mutable enc = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                    enc.set(lootingHolder, i);
                    
                    net.minecraft.world.item.ItemStack out = new net.minecraft.world.item.ItemStack(ModItems.SOUL_HARVESTER_LOOTING_UPGRADE.get());
                    net.minecraft.nbt.CompoundTag levelTag = new net.minecraft.nbt.CompoundTag();
                    levelTag.putInt("oriri_level", i);
                    out.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(levelTag));
                    
                    Ingredient bookIngredient = net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, enc.toImmutable(), Items.ENCHANTED_BOOK);
                    
                    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, out)
                            .pattern("ALA")
                            .pattern("BEB")
                            .pattern("ACA")
                            .define('A', ModItems.IRON_STICK.get())
                            .define('B', Items.ECHO_SHARD)
                            .define('C', ModItems.MANA_MANIFESTATION.get())
                            .define('L', Items.LEATHER)
                            .define('E', bookIngredient)
                            .unlockedBy("has_echo", has(Items.ECHO_SHARD))
                            .save(recipeOutput, "oririmod:soul_harvester_looting_upgrade_" + i);
                }

                // Speed (1-3)
                var speedHolder = enchantmentRegistry.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SOUL_SPEED);
                for (int i = 1; i <= 3; i++) {
                    net.minecraft.world.item.enchantment.ItemEnchantments.Mutable enc = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                    enc.set(speedHolder, i);
                    
                    net.minecraft.world.item.ItemStack out = new net.minecraft.world.item.ItemStack(ModItems.SOUL_HARVESTER_SPEED_UPGRADE.get());
                    net.minecraft.nbt.CompoundTag levelTag = new net.minecraft.nbt.CompoundTag();
                    levelTag.putInt("oriri_level", i);
                    out.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(levelTag));
                    
                    Ingredient bookIngredient = net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, enc.toImmutable(), Items.ENCHANTED_BOOK);

                    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, out)
                            .pattern("APA")
                            .pattern("BEB")
                            .pattern("ACA")
                            .define('A', ModItems.IRON_STICK.get())
                            .define('B', Items.ECHO_SHARD)
                            .define('C', ModItems.MANA_MANIFESTATION.get())
                            .define('P', Items.SUGAR)
                            .define('E', bookIngredient)
                            .unlockedBy("has_echo", has(Items.ECHO_SHARD))
                            .save(recipeOutput, "oririmod:soul_harvester_speed_upgrade_" + i);
                }

                // Fire Aspect
                var fireHolder = enchantmentRegistry.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT);
                {
                    net.minecraft.world.item.enchantment.ItemEnchantments.Mutable enc = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                    enc.set(fireHolder, 1);
                    
                    net.minecraft.world.item.ItemStack out = new net.minecraft.world.item.ItemStack(ModItems.SOUL_HARVESTER_FIRE_ASPECT_UPGRADE.get());
                    net.minecraft.nbt.CompoundTag levelTag = new net.minecraft.nbt.CompoundTag();
                    levelTag.putInt("oriri_level", 1);
                    out.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(levelTag));
                    
                    Ingredient bookIngredient = net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, enc.toImmutable(), Items.ENCHANTED_BOOK);

                    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, out)
                            .pattern("AFA")
                            .pattern("BEB")
                            .pattern("ACA")
                            .define('A', ModItems.IRON_STICK.get())
                            .define('B', Items.ECHO_SHARD)
                            .define('C', ModItems.MANA_MANIFESTATION.get())
                            .define('F', ModItems.FIRE_CRYSTAL.get())
                            .define('E', bookIngredient)
                            .unlockedBy("has_echo", has(Items.ECHO_SHARD))
                            .save(recipeOutput, "oririmod:soul_harvester_fire_aspect_upgrade_1");
                }

                // XP Upgrade (Teacher)
                var teacherHolder = enchantmentRegistry.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("oririmod", "teacher")));
                if (teacherHolder.isPresent()) {
                    net.minecraft.world.item.enchantment.ItemEnchantments.Mutable enc = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                    enc.set(teacherHolder.get(), 1);
                    
                    net.minecraft.world.item.ItemStack out = new net.minecraft.world.item.ItemStack(ModItems.SOUL_HARVESTER_XP_UPGRADE.get());
                    net.minecraft.nbt.CompoundTag levelTag = new net.minecraft.nbt.CompoundTag();
                    levelTag.putInt("oriri_level", 1);
                    out.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(levelTag));
                    
                    Ingredient bookIngredient = net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, enc.toImmutable(), Items.ENCHANTED_BOOK);

                    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, out)
                            .pattern("AGA")
                            .pattern("BEB")
                            .pattern("ACA")
                            .define('A', ModItems.IRON_STICK.get())
                            .define('B', Items.ECHO_SHARD)
                            .define('C', ModItems.MANA_MANIFESTATION.get())
                            .define('G', Items.GLASS_BOTTLE)
                            .define('E', bookIngredient)
                            .unlockedBy("has_echo", has(Items.ECHO_SHARD))
                            .save(recipeOutput, "oririmod:soul_harvester_xp_upgrade_1");
                } else {
                    net.ganyusbathwater.oririmod.OririMod.LOGGER.error("TEACHER ENCHANTMENT NOT FOUND DURING DATAGEN!");
                }

                // Player Kill Upgrade
                {
                    net.minecraft.world.item.ItemStack out = new net.minecraft.world.item.ItemStack(ModItems.SOUL_HARVESTER_PLAYER_KILL_UPGRADE.get());
                    net.minecraft.nbt.CompoundTag levelTag = new net.minecraft.nbt.CompoundTag();
                    levelTag.putInt("oriri_level", 1);
                    out.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(levelTag));
                    
                    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, out)
                            .pattern("ASA")
                            .pattern("BEB")
                            .pattern("ACA")
                            .define('A', ModItems.IRON_STICK.get())
                            .define('B', Items.ECHO_SHARD)
                            .define('C', ModItems.MANA_MANIFESTATION.get())
                            .define('S', Items.IRON_SWORD)
                            .define('E', ModItems.THE_EMPEROR.get())
                            .unlockedBy("has_echo", has(Items.ECHO_SHARD))
                            .save(recipeOutput, "oririmod:soul_harvester_player_kill_upgrade_1");
                }

                makeMermaidScaleDyeRecipes(recipeOutput, ModItems.MERMAID_SCALE.get(), "mermaid_scale_dye_");
                makeMermaidScaleDyeRecipes(recipeOutput, ModItems.UPGRADED_MERMAID_SCALE.get(), "upgraded_mermaid_scale_dye_");
                makeTrueVisionPotionRecipe(recipeOutput);
                net.minecraft.data.recipes.SpecialRecipeBuilder.special(net.ganyusbathwater.oririmod.recipe.KitsuneDyeRecipe::new).save(recipeOutput, "oririmod:kitsune_dye");
                net.minecraft.data.recipes.SpecialRecipeBuilder.special(net.ganyusbathwater.oririmod.recipe.SilentNereidDyeRecipe::new).save(recipeOutput, "oririmod:silent_nereid_dye");
                net.minecraft.data.recipes.SpecialRecipeBuilder.special(net.ganyusbathwater.oririmod.recipe.LamiaDyeRecipe::new).save(recipeOutput, "oririmod:lamia_dye");
                net.minecraft.data.recipes.SpecialRecipeBuilder.special(net.ganyusbathwater.oririmod.recipe.LizardScaleDyeRecipe::new).save(recipeOutput, "oririmod:lizard_scale_dye");

                makeEquinoxRaceUpgrade(recipeOutput, ModItems.ELVEN_JEWLERY.get(), ModItems.UPGRADED_ELVEN_JEWLERY.get(), "upgraded_elven_jewlery");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.FELINE_ESSENCE.get(), ModItems.UPGRADED_FELINE_ESSENCE.get(), "upgraded_feline_essence");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.MAGICAL_CARROT.get(), ModItems.UPGRADED_MAGICAL_CARROT.get(), "upgraded_magical_carrot");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.LAMIA_SCALE.get(), ModItems.UPGRADED_LAMIA_SCALE.get(), "upgraded_lamia_scale");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.ARACHNE_ESSENCE.get(), ModItems.UPGRADED_ARACHNE_ESSENCE.get(), "upgraded_arachne_essence");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.FAIRY_ESSENCE.get(), ModItems.UPGRADED_FAIRY_ESSENCE.get(), "upgraded_fairy_essence");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.DRYAD_BULB.get(), ModItems.UPGRADED_DRYAD_BULB.get(), "upgraded_dryad_bulb");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.WARDEN_CRYSTAL.get(), ModItems.UPGRADED_WARDEN_CRYSTAL.get(), "upgraded_warden_crystal");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.KITSUNE_BELL.get(), ModItems.UPGRADED_KITSUNE_BELL.get(), "upgraded_kitsune_bell");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.MERMAID_SCALE.get(), ModItems.UPGRADED_MERMAID_SCALE.get(), "upgraded_mermaid_scale");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.SILENT_NEREID_SCALE.get(), ModItems.UPGRADED_SILENT_NEREID_SCALE.get(), "upgraded_silent_nereid_scale");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.LIZARD_SCALE.get(), ModItems.UPGRADED_LIZARD_SCALE.get(), "upgraded_lizard_scale");
                makeEquinoxRaceUpgrade(recipeOutput, ModItems.FUNGUS_ESSENCE.get(), ModItems.UPGRADED_FUNGUS_ESSENCE.get(), "upgraded_fungus_essence");
        }

        private void makeEquinoxRaceUpgrade(RecipeOutput recipeOutput, Item centerCosmetic, Item resultRaceItem, String id) {
                recipeOutput.accept(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(net.ganyusbathwater.oririmod.OririMod.MOD_ID, id),
                                new net.ganyusbathwater.oririmod.recipe.EquinoxTableRecipe(
                                                Ingredient.of(ModItems.HOLLOW_SOUL.get()),
                                                Ingredient.of(ModBlocks.MANA_CRYSTAL_BLOCK.get()),
                                                Ingredient.of(centerCosmetic),
                                                Ingredient.of(ModBlocks.MANA_CRYSTAL_BLOCK.get()),
                                                Ingredient.of(ModBlocks.JADE_BLOCK.get()),
                                                Ingredient.of(ModItems.MAGIC_UPGRADE_TEMPLATE.get()),
                                                new net.minecraft.world.item.ItemStack(resultRaceItem),
                                                150),
                                null);
        }

        private void makeTrueVisionPotionRecipe(RecipeOutput recipeOutput) {
                Ingredient nightVisionPotion = net.neoforged.neoforge.common.crafting.CompoundIngredient.of(
                                net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(
                                                false,
                                                net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                                                new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.NIGHT_VISION),
                                                Items.POTION),
                                net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(
                                                false,
                                                net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                                                new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.LONG_NIGHT_VISION),
                                                Items.POTION));

                Ingredient mobSensePotion = net.neoforged.neoforge.common.crafting.CompoundIngredient.of(
                                net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(
                                                false,
                                                net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                                                new net.minecraft.world.item.alchemy.PotionContents(net.ganyusbathwater.oririmod.potion.ModPotions.MOB_SENSE_POTION1),
                                                Items.POTION),
                                net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(
                                                false,
                                                net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                                                new net.minecraft.world.item.alchemy.PotionContents(net.ganyusbathwater.oririmod.potion.ModPotions.MOB_SENSE_POTION2),
                                                Items.POTION));

                Ingredient elderCoral = Ingredient.of(
                                ModBlocks.ELDER_CORAL.get(),
                                ModBlocks.ELDER_CORAL_FAN.get(),
                                ModBlocks.ELDER_CORAL_BLOCK.get());

                Ingredient abyssalCoralCrown = Ingredient.of(
                                ModBlocks.ABYSSAL_CORAL_CROWN.get(),
                                ModBlocks.ABYSSAL_CORAL_CROWN_FAN.get(),
                                ModBlocks.ABYSSAL_CORAL_CROWN_BLOCK.get());

                net.minecraft.world.item.ItemStack result = net.minecraft.world.item.alchemy.PotionContents.createItemStack(
                                Items.POTION,
                                net.ganyusbathwater.oririmod.potion.ModPotions.TRUE_VISION_POTION1);

                ShapelessRecipeBuilder.shapeless(RecipeCategory.BREWING, result)
                                .requires(nightVisionPotion)
                                .requires(mobSensePotion)
                                .requires(elderCoral)
                                .requires(abyssalCoralCrown)
                                .unlockedBy("has_elder_coral", has(ModBlocks.ELDER_CORAL.get()))
                                .unlockedBy("has_abyssal_coral_crown", has(ModBlocks.ABYSSAL_CORAL_CROWN.get()))
                                .save(recipeOutput, "oririmod:true_vision_potion");
        }

        private void makeMermaidScaleDyeRecipes(RecipeOutput recipeOutput, Item scaleItem, String prefix) {
                for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
                        Item dyeItem = net.minecraft.world.item.DyeItem.byColor(color);
                        net.minecraft.world.item.ItemStack outputStack = new net.minecraft.world.item.ItemStack(scaleItem);
                        outputStack.set(net.minecraft.core.component.DataComponents.BASE_COLOR, color);

                        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, outputStack)
                                        .requires(scaleItem)
                                        .requires(dyeItem)
                                        .unlockedBy("has_" + prefix + "scale", has(scaleItem))
                                        .save(recipeOutput, "oririmod:" + prefix + color.getName());
                }
        }

        private void makeArmorRecipes(RecipeOutput recipeOutput, Item ingot, Item helmet, Item chestplate,
                        Item leggings, Item boots) {
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, helmet, 1)
                                .pattern("III")
                                .pattern("I I")
                                .define('I', ingot)
                                .unlockedBy("has_ingot", has(ingot)).save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, chestplate, 1)
                                .pattern("I I")
                                .pattern("III")
                                .pattern("III")
                                .define('I', ingot)
                                .unlockedBy("has_ingot", has(ingot)).save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, leggings, 1)
                                .pattern("III")
                                .pattern("I I")
                                .pattern("I I")
                                .define('I', ingot)
                                .unlockedBy("has_ingot", has(ingot)).save(recipeOutput);
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, boots, 1)
                                .pattern("I I")
                                .pattern("I I")
                                .define('I', ingot)
                                .unlockedBy("has_ingot", has(ingot)).save(recipeOutput);
        }

        private void makeSwordRecipe(RecipeOutput recipeOutput, Item ingot, Item sword) {
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, sword, 1)
                                .pattern("I")
                                .pattern("I")
                                .pattern("S")
                                .define('I', ingot)
                                .define('S', Items.STICK)
                                .unlockedBy("has_ingot", has(ingot)).save(recipeOutput);
        }

        private void makeScytheRecipe(RecipeOutput recipeOutput, Item ingot, Item scythe) {
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, scythe, 1)
                                .pattern("III")
                                .pattern("I S")
                                .pattern("  S")
                                .define('I', ingot)
                                .define('S', Items.STICK)
                                .unlockedBy("has_ingot", has(ingot)).save(recipeOutput);
        }

        private void makeWoodRecipes(RecipeOutput recipeOutput, Block planks, Block strippedLog, Block button, Block pressurePlate, Block door, Block trapdoor, Item sign, Item hangingSign, Item boat, Item chestBoat, String woodName) {
                ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, button)
                                .requires(planks)
                                .unlockedBy("has_" + woodName + "_planks", has(planks))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, pressurePlate, 1)
                                .pattern("PP")
                                .define('P', planks)
                                .unlockedBy("has_" + woodName + "_planks", has(planks))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, door, 3)
                                .pattern("PP")
                                .pattern("PP")
                                .pattern("PP")
                                .define('P', planks)
                                .unlockedBy("has_" + woodName + "_planks", has(planks))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, trapdoor, 2)
                                .pattern("PPP")
                                .pattern("PPP")
                                .define('P', planks)
                                .unlockedBy("has_" + woodName + "_planks", has(planks))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, sign, 3)
                                .pattern("PPP")
                                .pattern("PPP")
                                .pattern(" S ")
                                .define('P', planks)
                                .define('S', Items.STICK)
                                .unlockedBy("has_" + woodName + "_planks", has(planks))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, hangingSign, 6)
                                .pattern("C C")
                                .pattern("LLL")
                                .pattern("LLL")
                                .define('C', Items.CHAIN)
                                .define('L', strippedLog)
                                .unlockedBy("has_stripped_" + woodName + "_log", has(strippedLog))
                                .save(recipeOutput);

                ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, boat, 1)
                                .pattern("P P")
                                .pattern("PPP")
                                .define('P', planks)
                                .unlockedBy("has_" + woodName + "_planks", has(planks))
                                .save(recipeOutput);

                ShapelessRecipeBuilder.shapeless(RecipeCategory.TRANSPORTATION, chestBoat, 1)
                                .requires(boat)
                                .requires(Items.CHEST)
                                .unlockedBy("has_" + woodName + "_boat", has(boat))
                                .save(recipeOutput);
        }

        private void makeStoneRecipes(RecipeOutput recipeOutput, String name, Block baseBlock, Block stairs, Block slab, Block wall) {
                stairBuilder(stairs, Ingredient.of(baseBlock))
                                .unlockedBy("has_" + name, has(baseBlock)).save(recipeOutput);
                slab(recipeOutput, RecipeCategory.BUILDING_BLOCKS, slab, baseBlock);
                if (wall != null) {
                        wallBuilder(RecipeCategory.BUILDING_BLOCKS, wall, Ingredient.of(baseBlock))
                                        .unlockedBy("has_" + name, has(baseBlock)).save(recipeOutput);
                }
        }

        private void makeCustomArrow(RecipeOutput recipeOutput, net.minecraft.world.level.ItemLike tip, Item result) {
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, result, 4)
                                .pattern("F")
                                .pattern("S")
                                .pattern("E")
                                .define('F', tip)
                                .define('S', Items.STICK)
                                .define('E', Items.FEATHER)
                                .unlockedBy("has_tip", has(tip))
                                .save(recipeOutput);
        }

        private void makeStaff(RecipeOutput recipeOutput, Ingredient stick, Ingredient head, Item result) {
                ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, result, 1)
                                .pattern("  Z")
                                .pattern(" Y ")
                                .pattern("Y  ")
                                .define('Y', stick)
                                .define('Z', head)
                                .unlockedBy("has_stick", has(Items.STICK))
                                .save(recipeOutput);
        }
}
