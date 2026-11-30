package net.ganyusbathwater.oririmod.item.custom.magic;

import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.ganyusbathwater.oririmod.util.ModRarity;
import net.ganyusbathwater.oririmod.util.ModRarityCarrier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.chat.Component;

public class MagicStaffItem extends Item implements ModRarityCarrier {

    private final ModRarity rarity;

    public enum StaffAction {
        GROW, REGEN, HASTE
    }

    private final StaffAction action;
    private final int durationTicks; // für Effekte
    private final int amplifier; // für Effekte
    private final int cooldownTicks;
    private final int manaCost;

    public MagicStaffItem(Properties properties, StaffAction action, int durationTicks, int amplifier,
            int cooldownTicks, int manaCost, ModRarity rarity) {
        super(properties);
        this.action = action;
        this.durationTicks = durationTicks;
        this.amplifier = amplifier;
        this.cooldownTicks = cooldownTicks;
        this.rarity = rarity;
        this.manaCost = manaCost;
    }

    @Override
    public ModRarity getModRarity() {
        return rarity;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int castingLevel = getCastingLevel(stack, level);
        int actualCooldown = cooldownTicks;
        if (castingLevel > 0) {
            actualCooldown = Math.max(1, (int)(cooldownTicks * (1.0f - (castingLevel * 0.15f))));
        }

        switch (action) {
            case GROW -> {
                BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    BlockPos pos = hit.getBlockPos();
                    boolean grown = false;
                    if (!level.isClientSide && level instanceof ServerLevel server) {
                        grown = tryBonemeal(server, pos) || tryBonemeal(server, pos.relative(hit.getDirection()));
                        if (grown) {
                            if (ModManaUtil.tryConsumeMana(player, manaCost, stack)) {
                                server.levelEvent(1505, pos, 0);
                                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                        server, new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 1.08, pos.getZ() + 0.5),
                                        new net.minecraft.world.phys.Vec3(0, 1, 0),
                                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.NATURE,
                                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                                        1.45f, 30, 8);
                                player.getCooldowns().addCooldown(this, Math.max(5, actualCooldown));
                                stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
                            }
                        }
                    }
                }
                return InteractionResultHolder.pass(stack);
            }
            case REGEN -> {
                if (!level.isClientSide && level instanceof ServerLevel server) {
                    if (ModManaUtil.tryConsumeMana(player, manaCost, stack)) {
                        player.addEffect(
                                new MobEffectInstance(MobEffects.REGENERATION, durationTicks, amplifier, false, true));
                        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                server, player.position().add(0, 0.10, 0),
                                new net.minecraft.world.phys.Vec3(0, 1, 0),
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                                1.85f, 36, 10);
                        player.getCooldowns().addCooldown(this, actualCooldown);
                        stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                    }
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            case HASTE -> {
                if (!level.isClientSide && level instanceof ServerLevel server) {
                    if (ModManaUtil.tryConsumeMana(player, manaCost, stack)) {
                        player.addEffect(
                                new MobEffectInstance(MobEffects.DIG_SPEED, durationTicks, amplifier, false, true));
                        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                server, player.position().add(0, 0.10, 0),
                                new net.minecraft.world.phys.Vec3(0, 1, 0),
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.EARTH,
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                                1.85f, 36, 10);
                        player.getCooldowns().addCooldown(this, actualCooldown);
                        stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                    }
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            default -> {
                return InteractionResultHolder.pass(stack);
            }
        }
    }

    private boolean tryBonemeal(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BonemealableBlock growable) {
            if (growable.isValidBonemealTarget(level, pos, state)) {
                if (growable.isBonemealSuccess(level, level.random, pos, state)) {
                    growable.performBonemeal(level, level.random, pos, state);
                }
                return true;
            }
        }
        return false;
    }

    private int getCastingLevel(ItemStack stack, Level level) {
        return stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)
                .getLevel(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getHolderOrThrow(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.CASTING));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
        String descriptionId = this.getDescriptionId();
        // Mana Cost
        int actualManaCost = ModManaUtil.getActualManaCost(this.manaCost, stack, context);
        // Lore
        String loreKey = descriptionId + ".lore";
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        net.ganyusbathwater.oririmod.util.TooltipHelper.addAbility(tooltipComponents, descriptionId.replace("item", "tooltip") + ".ability");
        net.ganyusbathwater.oririmod.util.TooltipHelper.addManaCost(tooltipComponents, actualManaCost);
        net.ganyusbathwater.oririmod.util.TooltipHelper.addLore(tooltipComponents, loreKey);
        tooltipComponents.addAll(buildModTooltip(stack, context, tooltipFlag));
    }

    @Override
    public int getEnchantmentValue() {
        return 18; // High enchantability for magic weapons
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }
}
