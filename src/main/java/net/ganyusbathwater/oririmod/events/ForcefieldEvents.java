package net.ganyusbathwater.oririmod.events;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.custom.ForcefieldEmitterBlock;
import net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

@EventBusSubscriber(modid = OririMod.MOD_ID)
public class ForcefieldEvents {

    @SubscribeEvent
    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getLevel() instanceof Level level && !level.dimension().location().getPath().startsWith("dungeon_")) {
            if (ForcefieldEmitterBlockEntity.isAttractingNearby(level, event.getEntity().blockPosition())) {
                event.setResult(MobSpawnEvent.PositionCheck.Result.SUCCEED);
            }
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player == null || player.isCreative()) return;

        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (level.getBlockState(pos).getBlock() instanceof ForcefieldEmitterBlock) {
            return;
        }
        // Prevent punching out fire / dragon eggs / starting breaks inside a full protection field
        if (ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, pos)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (player != null && !player.isCreative()) {
            Level level = player.level();
            // Allow breaking the forcefield emitter itself so players can remove/relocate it
            if (event.getState().getBlock() instanceof ForcefieldEmitterBlock) {
                return;
            }
            if (ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, event.getPos())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        Entity placer = event.getEntity();
        if (placer instanceof Player player) {
            if (player.isCreative()) return;
            BlockPos excludeSelf = (event.getPlacedBlock().getBlock() instanceof ForcefieldEmitterBlock) ? event.getPos() : null;
            if (ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, event.getPos(), excludeSelf)) {
                event.setCanceled(true);
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.inventoryMenu.sendAllDataToRemote();
                }
            }
            return;
        }

        // Non-player placements (Endermen, FallingBlocks, Snow Golems, Wither Roses, etc.) are blocked by BOTH Protection & Anti-Grief
        BlockPos excludeSelf = (event.getPlacedBlock().getBlock() instanceof ForcefieldEmitterBlock) ? event.getPos() : null;
        if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, event.getPos(), excludeSelf)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMultiBlockPlace(BlockEvent.EntityMultiPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        Entity placer = event.getEntity();
        boolean isPlayer = placer instanceof Player;
        if (placer instanceof Player player && player.isCreative()) {
            return;
        }

        for (var snapshot : event.getReplacedBlockSnapshots()) {
            boolean blocked = isPlayer
                    ? ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, snapshot.getPos())
                    : ForcefieldEmitterBlockEntity.isProtectionNearby(level, snapshot.getPos());
            if (blocked) {
                event.setCanceled(true);
                if (placer instanceof ServerPlayer serverPlayer) {
                    serverPlayer.inventoryMenu.sendAllDataToRemote();
                }
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player == null || player.isCreative()) return;

        ItemStack stack = event.getItemStack();
        Level level = event.getLevel();
        BlockPos clickedPos = event.getPos();
        BlockPos targetPos = event.getFace() != null ? clickedPos.relative(event.getFace()) : clickedPos;

        // Block BlockItem placement BEFORE BlockItem.place() runs so the item is never consumed or desynced.
        // Using setUseItem(TriState.FALSE) still lets players open chests/doors/buttons while holding blocks.
        if (stack.getItem() instanceof BlockItem blockItem) {
            BlockState clickedState = level.getBlockState(clickedPos);
            BlockPos placePos = clickedState.canBeReplaced() ? clickedPos : targetPos;
            BlockPos excludeSelf = (blockItem.getBlock() instanceof ForcefieldEmitterBlock) ? placePos : null;
            if (ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, placePos, excludeSelf)) {
                event.setUseItem(TriState.FALSE);
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.inventoryMenu.sendAllDataToRemote();
                }
                return;
            }
        }

        if (!isGriefingInteractionItem(stack)) return;

        if (ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, clickedPos)
                || ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, targetPos)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.inventoryMenu.sendAllDataToRemote();
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player == null || player.isCreative()) return;

        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BucketItem) && !(stack.getItem() instanceof SolidBucketItem) && !stack.is(Items.BUCKET)) {
            return;
        }

        Level level = event.getLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 reachEnd = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange() + 1.0));
        BlockHitResult hit = level.clip(new ClipContext(eye, reachEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            BlockPos adjPos = hitPos.relative(hit.getDirection());
            if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, hitPos)
                    || ForcefieldEmitterBlockEntity.isProtectionNearby(level, adjPos)) {
                event.setCanceled(true);
            }
        }
    }

    private static boolean isGriefingInteractionItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item instanceof BucketItem
                || item instanceof SolidBucketItem
                || stack.is(Items.BUCKET)
                || item instanceof FlintAndSteelItem
                || item instanceof FireChargeItem
                || item instanceof BoneMealItem
                || item instanceof EndCrystalItem
                || item instanceof HangingEntityItem
                || item instanceof ArmorStandItem
                || item instanceof BoatItem
                || item instanceof MinecartItem;
    }

    @SubscribeEvent
    public static void onToolModification(BlockEvent.BlockToolModificationEvent event) {
        Player player = event.getPlayer();
        if (player != null && player.isCreative()) return;
        if (event.getLevel() instanceof Level level) {
            if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, event.getPos())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getLevel() instanceof Level level) {
            if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, event.getPos())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onFluidPlaceBlock(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof Level level) {
            if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, event.getPos())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
        Level level = event.getEntity().level();
        if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityMobGriefing(EntityMobGriefingEvent event) {
        Entity entity = event.getEntity();
        if (entity == null) return;
        Level level = entity.level();
        // Covers Enderman reach, Creeper fuse, Ravager, Wither, Villager, Sheep, Silverfish, etc.
        // (Long-range projectiles originating outside this radius are ALSO blocked per-block by ExplosionEvent & LevelMixin!)
        if (ForcefieldEmitterBlockEntity.isProtectionOverlappingArea(level, entity.blockPosition(), 8.0)) {
            event.setCanGrief(false);
        }
    }

    @SubscribeEvent
    public static void onPistonPre(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof Level level)) return;

        BlockPos pistonPos = event.getPos();
        Direction dir = event.getDirection();
        if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, pistonPos)
                || ForcefieldEmitterBlockEntity.isProtectionNearby(level, pistonPos.relative(dir))) {
            event.setCanceled(true);
            return;
        }

        PistonStructureResolver resolver = event.getStructureHelper();
        if (resolver != null && resolver.resolve()) {
            for (BlockPos moved : resolver.getToPush()) {
                if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, moved)
                        || ForcefieldEmitterBlockEntity.isProtectionNearby(level, moved.relative(dir))) {
                    event.setCanceled(true);
                    return;
                }
            }
            for (BlockPos destroyed : resolver.getToDestroy()) {
                if (ForcefieldEmitterBlockEntity.isProtectionNearby(level, destroyed)) {
                    event.setCanceled(true);
                    return;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        if (level.isClientSide()) return;

        // Strip any block inside a protection forcefield from explosion block-destruction lists
        event.getAffectedBlocks().removeIf(pos -> ForcefieldEmitterBlockEntity.isProtectionNearby(level, pos));
    }
}
