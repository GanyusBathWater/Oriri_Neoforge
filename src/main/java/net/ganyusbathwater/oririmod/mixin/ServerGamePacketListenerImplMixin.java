package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents dedicated servers with {@code allow-flight=false} from kicking Arachne players
 * while they are clinging to walls, slopes, or ceilings.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {

    @Shadow
    public ServerPlayer player;

    @Shadow
    private boolean clientIsFloating;

    @Shadow
    private int aboveGroundTickCount;

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void oririmod$preventArachneClimbFlightKick(CallbackInfo ci) {
        if (this.player != null && ArachneClimbManager.isClimbing(this.player)) {
            this.clientIsFloating = false;
            this.aboveGroundTickCount = 0;
        }
    }
}
