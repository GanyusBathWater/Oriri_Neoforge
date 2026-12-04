package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.block.custom.ForcefieldEmitterBlock;
import net.ganyusbathwater.oririmod.block.custom.UpgradedSaplingBlock;
import net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity;
import net.ganyusbathwater.oririmod.util.ForcefieldProtectionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelMixin {

    /**
     * Omnipresent Protection Forcefield Emitter guard on Level.destroyBlock:
     * aborts before break particles, sounds, or block loot drops can occur!
     */
    @Inject(
            method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void oririmod$protectDestroyBlock(
            BlockPos pos, boolean dropBlock, Entity entity, int recursionLeft,
            CallbackInfoReturnable<Boolean> cir
    ) {
        Level level = (Level) (Object) this;
        if (!level.isClientSide && !ForcefieldProtectionContext.isAuthorized(pos)) {
            boolean blocked = ForcefieldProtectionContext.isPlayerActionAuthorized()
                    ? ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, pos)
                    : ForcefieldEmitterBlockEntity.isProtectionNearby(level, pos);
            if (blocked) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void upgradeSaplingAndForcefieldGuard(
            BlockPos pos, BlockState state, int flags, int recursionLeft,
            CallbackInfoReturnable<Boolean> cir
    ) {
        Level level = (Level) (Object) this;

        // 1. Omnipresent Protection Forcefield Emitter lock (server-side)
        if (!level.isClientSide && !ForcefieldProtectionContext.isAuthorized(pos)) {
            // Allow placing a new ForcefieldEmitterBlock ONLY if no OTHER protection emitter already covers pos
            BlockPos excludeSelfIfNewEmitter = (state.getBlock() instanceof ForcefieldEmitterBlock) ? pos : null;
            boolean blocked = ForcefieldProtectionContext.isPlayerActionAuthorized()
                    ? ForcefieldEmitterBlockEntity.isFullProtectionNearby(level, pos, excludeSelfIfNewEmitter)
                    : ForcefieldEmitterBlockEntity.isProtectionNearby(level, pos, excludeSelfIfNewEmitter);
            if (blocked) {
                BlockState current = level.getBlockState(pos);
                // Allow fluids to flow through air and recede cleanly without destroying any blocks in their path.
                boolean isFluidSpreadingIntoAir = (state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)
                        && (current.isAir() || current.getBlock() == state.getBlock());
                boolean isFluidReceding = state.isAir()
                        && (current.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock);
                if (isFluidSpreadingIntoAir || isFluidReceding) {
                    return;
                }
                if (current.getBlock() != state.getBlock()) {
                    // Block ALL block placement, destruction, carving, fire, pistons, endermen, etc.
                    cir.setReturnValue(false);
                    return;
                }
                // Same block: allow doors/buttons/levers/redstone/furnaces, but forbid waterlogging griefing
                if (current.hasProperty(BlockStateProperties.WATERLOGGED)
                        && state.hasProperty(BlockStateProperties.WATERLOGGED)
                        && current.getValue(BlockStateProperties.WATERLOGGED) != state.getValue(BlockStateProperties.WATERLOGGED)) {
                    cir.setReturnValue(false);
                    return;
                }
            }
        }

        // 2. Upgraded Sapling tree-growth protection
        if (UpgradedSaplingBlock.IS_FORCING_GROWTH.get()) {
            BlockState current = level.getBlockState(pos);

            // Upgraded Vile Sapling is designed to burrow through everything except bedrock / unbreakable blocks
            if (state.is(net.ganyusbathwater.oririmod.block.ModBlocks.VILE_VINE_BLOCK.get())) {
                if (current.is(Blocks.BEDROCK) || current.getDestroySpeed(level, pos) < 0.0F) {
                    cir.setReturnValue(false);
                }
                return;
            }

            boolean isTargetReplaceable = current.isAir()
                    || current.is(BlockTags.REPLACEABLE_BY_TREES)
                    || current.is(BlockTags.LEAVES)
                    || current.getBlock() instanceof net.minecraft.world.level.block.SaplingBlock;

            boolean isReplacingWithDirt = state.is(BlockTags.DIRT);
            boolean isTargetDirt = current.is(BlockTags.DIRT) || current.is(Blocks.GRASS_BLOCK)
                    || current.is(Blocks.MYCELIUM) || current.is(Blocks.FARMLAND);

            if (isReplacingWithDirt && isTargetDirt) {
                isTargetReplaceable = true; // Allow podzol/dirt generation at the trunk base to replace grass/dirt
            }

            if (!isTargetReplaceable) {
                // Cancel placement of any tree feature (including logs, leaves, vines, cocoa)
                cir.setReturnValue(false);
            }
        }
    }
}
