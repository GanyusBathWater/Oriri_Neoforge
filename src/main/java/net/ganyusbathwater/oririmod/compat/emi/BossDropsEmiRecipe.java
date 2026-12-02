package net.ganyusbathwater.oririmod.compat.emi;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.ganyusbathwater.oririmod.compat.BossDropData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class BossDropsEmiRecipe implements EmiRecipe {
    private static final int START_SLOT_X = 52;
    private static final int SLOT_SPACING_X = 27;
    private static final int SLOT_Y = 20;

    private final BossDropData.BossEntry entry;
    private final List<EmiIngredient> inputs;
    private final List<EmiStack> outputs;

    public BossDropsEmiRecipe(BossDropData.BossEntry entry) {
        this.entry = entry;
        this.inputs = List.of(EmiStack.of(entry.spawnEgg()));
        this.outputs = entry.drops().stream()
                .map(drop -> EmiStack.of(new ItemStack(drop.item())))
                .toList();
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return OririEmiPlugin.BOSS_DROPS_CATEGORY;
    }

    @Override
    public ResourceLocation getId() {
        return entry.id();
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return inputs;
    }

    @Override
    public List<EmiStack> getOutputs() {
        return outputs;
    }

    @Override
    public int getDisplayWidth() {
        return 162;
    }

    @Override
    public int getDisplayHeight() {
        return 62;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addText(entry.entityType().getDescription(), 8, 4, 0xFFAA00, true);

        SlotWidget bossSlot = widgets.addSlot(inputs.get(0), 8, SLOT_Y);
        bossSlot.appendTooltip(Component.translatable(
                "gui.oririmod.boss_drops.boss_spawn_egg",
                entry.entityType().getDescription()
        ).withStyle(ChatFormatting.GOLD));

        widgets.addText(Component.literal("→"), 33, SLOT_Y + 5, 0xCCCCCC, true);

        List<BossDropData.DropEntry> drops = entry.drops();
        for (int i = 0; i < drops.size(); i++) {
            BossDropData.DropEntry drop = drops.get(i);
            int slotX = START_SLOT_X + i * SLOT_SPACING_X;
            SlotWidget outSlot = widgets.addSlot(outputs.get(i), slotX, SLOT_Y).recipeContext(this);
            for (Component line : drop.buildTooltipLines()) {
                outSlot.appendTooltip(line);
            }
        }

        widgets.addDrawable(0, 0, getDisplayWidth(), getDisplayHeight(),
                (graphics, mouseX, mouseY, delta) -> drawDropBadges(graphics, drops));
    }

    public static void drawDropBadges(GuiGraphics graphics, List<BossDropData.DropEntry> drops) {
        Font font = Minecraft.getInstance().font;
        PoseStack pose = graphics.pose();

        for (int i = 0; i < drops.size(); i++) {
            BossDropData.DropEntry drop = drops.get(i);
            float centerX = START_SLOT_X + i * SLOT_SPACING_X + 9.0f;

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
