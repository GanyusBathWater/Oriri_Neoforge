package net.ganyusbathwater.oririmod.item.custom;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.util.ModRarity;
import net.ganyusbathwater.oririmod.util.ModRarityCarrier;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.ganyusbathwater.oririmod.util.TooltipHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Sepsis Pickaxe: above-Netherite mining tier with sneak-activated 3x3 block destruction
 * that consumes only 1 durability point total across all mined blocks.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID)
public class SepsisPickaxeItem extends PickaxeItem implements ModRarityCarrier {

    public static final Tier SEPSIS_TIER = new SimpleTier(
            ModTags.Blocks.INCORRECT_FOR_SEPSIS_TOOL,
            2800,   // Durability (Netherite: 2031)
            11.0F,  // Mining speed (Netherite: 9.0F)
            5.0F,   // Attack damage bonus (Netherite: 4.0F)
            18,     // Enchantability (Netherite: 15)
            () -> Ingredient.of(ModItems.SEPSIS_INGOT.get())
    );

    private static final Set<UUID> ACTIVE_MINERS = new HashSet<>();
    private static final ThreadLocal<Boolean> SUPPRESS_DURABILITY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final ModRarity rarity;

    public SepsisPickaxeItem(Properties properties, ModRarity rarity) {
        super(SEPSIS_TIER, properties);
        this.rarity = rarity;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miningEntity) {
        if (Boolean.TRUE.equals(SUPPRESS_DURABILITY.get())) {
            return true;
        }
        return super.mineBlock(stack, level, state, pos, miningEntity);
    }

    @Override
    public ModRarity getModRarity() {
        return this.rarity;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String descriptionId = this.getDescriptionId();
        Language language = Language.getInstance();
        String abilityKey = descriptionId.replace("item.", "tooltip.") + ".ability";
        if (language.has(abilityKey)) {
            TooltipHelper.addAbility(tooltipComponents, abilityKey);
        }
        String loreKey = descriptionId + ".lore";
        if (language.has(loreKey)) {
            TooltipHelper.addLore(tooltipComponents, loreKey);
        }
        tooltipComponents.addAll(buildModTooltip(stack, context, tooltipFlag));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!player.isShiftKeyDown()) {
            return;
        }

        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof SepsisPickaxeItem)) {
            return;
        }
        if (!held.isCorrectToolForDrops(event.getState())) {
            return;
        }

        UUID playerId = player.getUUID();
        if (!ACTIVE_MINERS.add(playerId)) {
            return;
        }

        try {
            BlockPos center = event.getPos();
            Direction minedFace = resolveMinedFace(player, level, center);
            List<BlockPos> neighbors = get3x3PlaneNeighbors(center, minedFace);

            SUPPRESS_DURABILITY.set(Boolean.TRUE);
            for (BlockPos targetPos : neighbors) {
                if (held.isEmpty()) {
                    break;
                }
                BlockState targetState = level.getBlockState(targetPos);
                if (targetState.isAir() || targetState.getDestroySpeed(level, targetPos) < 0.0F) {
                    continue;
                }
                if (!held.isCorrectToolForDrops(targetState)) {
                    continue;
                }
                player.gameMode.destroyBlock(targetPos);
            }
        } finally {
            SUPPRESS_DURABILITY.set(Boolean.FALSE);
            ACTIVE_MINERS.remove(playerId);
        }
    }

    private static Direction resolveMinedFace(ServerPlayer player, ServerLevel level, BlockPos center) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        double reach = player.blockInteractionRange() + 2.0D;
        BlockHitResult hit = level.clip(new ClipContext(
                eyePos,
                eyePos.add(look.scale(reach)),
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));
        if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(center)) {
            return hit.getDirection();
        }
        // Fallback to the axis most aligned with the player's look vector
        Direction[] nearest = Direction.orderedByNearest(player);
        return nearest.length > 0 ? nearest[0].getOpposite() : Direction.NORTH;
    }

    private static List<BlockPos> get3x3PlaneNeighbors(BlockPos center, Direction face) {
        List<BlockPos> positions = new ArrayList<>(8);
        Direction.Axis axis = face.getAxis();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                BlockPos pos = switch (axis) {
                    case Y -> center.offset(a, 0, b);
                    case Z -> center.offset(a, b, 0);
                    case X -> center.offset(0, a, b);
                };
                positions.add(pos);
            }
        }
        return positions;
    }
}
