package net.ganyusbathwater.oririmod.item.custom.cosmetic;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import net.ganyusbathwater.oririmod.race.PlayerRace;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.common.NeoForgeMod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.List;

public class RacialEssenceItem extends CosmeticCurioItem {

    private final PlayerRace race;

    public RacialEssenceItem(PlayerRace race, Properties properties) {
        super(properties);
        this.race = race;
    }

    public PlayerRace getRace() {
        return race;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable("tooltip.oririmod.element",
                Component.literal(race.getElement().getIcon() + " ").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(formatElementName(race.getElement().name())).withStyle(ChatFormatting.AQUA)))
                .withStyle(ChatFormatting.GRAY));
        String traitsKey = "tooltip.oririmod.race." + race.name().toLowerCase() + ".traits";
        String raw = Component.translatable(traitsKey).getString();
        if (!raw.equals(traitsKey)) {
            for (String line : raw.split("\\n")) {
                ChatFormatting color = line.startsWith("-") ? ChatFormatting.RED
                        : (line.startsWith("+") || line.startsWith("x") ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
                tooltipComponents.add(Component.literal(" " + line).withStyle(color));
            }
        }
    }

    private static String formatElementName(String name) {
        if (name.isEmpty()) return name;
        return name.charAt(0) + name.substring(1).toLowerCase();
    }

    @Override
    public List<Component> getAttributesTooltip(List<Component> tooltips, TooltipContext context, ItemStack stack) {
        // Racial pros/cons and scale are already shown cleanly in appendHoverText
        return List.of();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
        super.onEquip(slotContext, prevStack, stack);
        if (slotContext.entity() != null) {
            slotContext.entity().refreshDimensions();
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (slotContext.entity() != null) {
            slotContext.entity().refreshDimensions();
        }
    }

    @Override
    public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(SlotContext slotContext, ResourceLocation id, ItemStack stack) {
        Multimap<Holder<Attribute>, AttributeModifier> modifiers = LinkedHashMultimap.create();
        ResourceLocation modId = id;

        if (race.getScale() != 1.0F) {
            modifiers.put(Attributes.SCALE, new AttributeModifier(modId.withSuffix("_scale"), race.getScale() - 1.0, AttributeModifier.Operation.ADD_VALUE));
        }

        switch (race) {
            case ELF -> modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(modId.withSuffix("_hp"), -4.0, AttributeModifier.Operation.ADD_VALUE));
            case FELINE -> {
                modifiers.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(modId.withSuffix("_speed"), 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(modId.withSuffix("_hp"), -4.0, AttributeModifier.Operation.ADD_VALUE));
            }
            case RABBIT -> {
                modifiers.put(Attributes.JUMP_STRENGTH, new AttributeModifier(modId.withSuffix("_jump"), 0.16, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.SAFE_FALL_DISTANCE, new AttributeModifier(modId.withSuffix("_fall"), 5.0, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(modId.withSuffix("_hp"), -4.0, AttributeModifier.Operation.ADD_VALUE));
            }
            case LAMIA -> modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(modId.withSuffix("_hp"), 6.0, AttributeModifier.Operation.ADD_VALUE));
            case FAIRY -> modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(modId.withSuffix("_hp"), -8.0, AttributeModifier.Operation.ADD_VALUE));
            case DWARF -> {
                modifiers.put(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(modId.withSuffix("_toughness"), 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                modifiers.put(Attributes.LUCK, new AttributeModifier(modId.withSuffix("_luck"), 1.0, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(modId.withSuffix("_speed"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            case WARDEN -> {
                modifiers.put(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(modId.withSuffix("_entity_reach"), 2.0, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.BLOCK_INTERACTION_RANGE, new AttributeModifier(modId.withSuffix("_block_reach"), 2.0, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(modId.withSuffix("_atk"), 3.0, AttributeModifier.Operation.ADD_VALUE));
            }
            case MERMAID -> {
                modifiers.put(NeoForgeMod.SWIM_SPEED, new AttributeModifier(modId.withSuffix("_swim"), 0.75, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                modifiers.put(Attributes.WATER_MOVEMENT_EFFICIENCY, new AttributeModifier(modId.withSuffix("_water_eff"), 0.75, AttributeModifier.Operation.ADD_VALUE));
            }
            case SILENT_NEREID -> {
                modifiers.put(NeoForgeMod.SWIM_SPEED, new AttributeModifier(modId.withSuffix("_swim"), 1.50, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                modifiers.put(Attributes.WATER_MOVEMENT_EFFICIENCY, new AttributeModifier(modId.withSuffix("_water_eff"), 1.0, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.ARMOR, new AttributeModifier(modId.withSuffix("_armor"), 2.0, AttributeModifier.Operation.ADD_VALUE));
            }
            case GOBLIN -> {
                modifiers.put(Attributes.LUCK, new AttributeModifier(modId.withSuffix("_luck"), 20.0, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(modId.withSuffix("_hp"), -4.0, AttributeModifier.Operation.ADD_VALUE));
            }
            case ORC -> modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(modId.withSuffix("_hp"), 10.0, AttributeModifier.Operation.ADD_VALUE));
            case LIZARD -> modifiers.put(NeoForgeMod.SWIM_SPEED, new AttributeModifier(modId.withSuffix("_swim"), 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            default -> {}
        }

        return modifiers;
    }
}
