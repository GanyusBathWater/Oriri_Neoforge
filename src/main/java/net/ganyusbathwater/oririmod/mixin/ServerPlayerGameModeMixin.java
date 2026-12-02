package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.block.custom.ForcefieldEmitterBlock;
import net.ganyusbathwater.oririmod.util.ForcefieldProtectionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Shadow
    protected ServerLevel level;

    @Shadow
    public abstract boolean isCreative();

    @Unique
    private static final ThreadLocal<Integer> oririmod$DESTROY_AUTH_MODE = ThreadLocal.withInitial(() -> 0);

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void oririmod$onDestroyBlockHead(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (this.isCreative()) {
            ForcefieldProtectionContext.pushCreative();
            oririmod$DESTROY_AUTH_MODE.set(1);
        } else if (this.level != null && this.level.getBlockState(pos).getBlock() instanceof ForcefieldEmitterBlock) {
            ForcefieldProtectionContext.pushEmitterBreak(pos);
            oririmod$DESTROY_AUTH_MODE.set(2);
        } else {
            ForcefieldProtectionContext.pushPlayerAction();
            oririmod$DESTROY_AUTH_MODE.set(3);
        }
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void oririmod$onDestroyBlockReturn(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        int mode = oririmod$DESTROY_AUTH_MODE.get();
        oririmod$DESTROY_AUTH_MODE.remove();
        if (mode == 1) {
            ForcefieldProtectionContext.popCreative();
        } else if (mode == 2) {
            ForcefieldProtectionContext.popEmitterBreak();
        } else if (mode == 3) {
            ForcefieldProtectionContext.popPlayerAction();
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void oririmod$onUseItemOnHead(
            ServerPlayer player, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hitResult,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (player.isCreative()) {
            ForcefieldProtectionContext.pushCreative();
        } else {
            ForcefieldProtectionContext.pushPlayerAction();
        }
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void oririmod$onUseItemOnReturn(
            ServerPlayer player, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hitResult,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (player.isCreative()) {
            ForcefieldProtectionContext.popCreative();
        } else {
            ForcefieldProtectionContext.popPlayerAction();
        }
    }

    @Inject(method = "useItem", at = @At("HEAD"))
    private void oririmod$onUseItemHead(
            ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (player.isCreative()) {
            ForcefieldProtectionContext.pushCreative();
        }
    }

    @Inject(method = "useItem", at = @At("RETURN"))
    private void oririmod$onUseItemReturn(
            ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (player.isCreative()) {
            ForcefieldProtectionContext.popCreative();
        }
    }
}
