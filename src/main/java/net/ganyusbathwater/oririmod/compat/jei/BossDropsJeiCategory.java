package net.ganyusbathwater.oririmod.compat.jei;

import com.mojang.blaze3d.vertex.PoseStack;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.compat.BossDropData;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BossDropsJeiCategory implements IRecipeCategory<BossDropData.BossEntry> {
    public static final RecipeType<BossDropData.BossEntry> RECIPE_TYPE =
            RecipeType.create(OririMod.MOD_ID, "boss_drops", BossDropData.BossEntry.class);

    private static final int START_SLOT_X = 52;
    private static final int SLOT_SPACING_X = 27;
    private static final int SLOT_Y = 20;

    private final IDrawable icon;
    private final Component title;

    public BossDropsJeiCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(ModItems.POWER_SOUL.get());
        this.title = Component.translatable("gui.oririmod.boss_drops.title");
    }

    @Override
    public RecipeType<BossDropData.BossEntry> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public int getWidth() {
        return 162;
    }

    @Override
    public int getHeight() {
        return 62;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public @Nullable ResourceLocation getRegistryName(BossDropData.BossEntry recipe) {
        return recipe.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BossDropData.BossEntry recipe, IFocusGroup focuses) {
        builder.addInputSlot(8, SLOT_Y)
                .setStandardSlotBackground()
                .addItemStack(new ItemStack(recipe.spawnEgg()))
                .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(
                        Component.translatable("gui.oririmod.boss_drops.boss_spawn_egg", recipe.entityType().getDescription())
                                .withStyle(ChatFormatting.GOLD)
                ));

        List<BossDropData.DropEntry> drops = recipe.drops();
        for (int i = 0; i < drops.size(); i++) {
            BossDropData.DropEntry drop = drops.get(i);
            int slotX = START_SLOT_X + i * SLOT_SPACING_X;
            builder.addOutputSlot(slotX, SLOT_Y)
                    .setStandardSlotBackground()
                    .addItemStack(new ItemStack(drop.item()))
                    .addRichTooltipCallback((slotView, tooltip) -> {
                        for (Component line : drop.buildTooltipLines()) {
                            tooltip.add(line);
                        }
                    });
        }
    }

    @Override
    public void draw(
            BossDropData.BossEntry recipe,
            IRecipeSlotsView recipeSlotsView,
            GuiGraphics graphics,
            double mouseX,
            double mouseY
    ) {
        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, recipe.entityType().getDescription(), 8, 4, 0xFFAA00, true);
        graphics.drawString(font, "→", 33, SLOT_Y + 5, 0xCCCCCC, true);

        PoseStack pose = graphics.pose();
        List<BossDropData.DropEntry> drops = recipe.drops();
        for (int i = 0; i < drops.size(); i++) {
            BossDropData.DropEntry drop = drops.get(i);
            float centerX = START_SLOT_X + i * SLOT_SPACING_X + 8.0f;

            if (drop.hasRange()) {
                drawCenteredScaled(graphics, pose, font, drop.rangeBadge(), centerX, 40.0f, 0.72f, 0x55FFFF);
                drawCenteredScaled(graphics, pose, font, drop.chanceBadge(), centerX, 49.0f, 0.72f, drop.chanceBadgeColor());
            } else {
                drawCenteredScaled(graphics, pose, font, drop.chanceBadge(), centerX, 42.0f, 0.75f, drop.chanceBadgeColor());
            }
        }
    }

    private static void drawCenteredScaled(
            GuiGraphics graphics,
            PoseStack pose,
            Font font,
            String text,
            float centerX,
            float y,
            float scale,
            int color
    ) {
        pose.pushPose();
        pose.translate(centerX, y, 0.0f);
        pose.scale(scale, scale, 1.0f);
        int textWidth = font.width(text);
        graphics.drawString(font, text, -textWidth / 2, 0, color, true);
        pose.popPose();
    }
}
