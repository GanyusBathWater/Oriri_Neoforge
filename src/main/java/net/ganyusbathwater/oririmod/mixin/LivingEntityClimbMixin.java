package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks {@link LivingEntity#travel(Vec3)} so Arachne players seamlessly stick to and traverse
 * walls, 45-degree slopes, and ceilings using {@link ArachneClimbManager}.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityClimbMixin {

    @Shadow
    protected boolean jumping;

    @Inject(method = "travel(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
    private void oririmod$handleArachneClimbTravel(Vec3 travelVector, CallbackInfo ci) {
        if ((Object) this instanceof Player player) {
            if (ArachneClimbManager.handlePlayerTravel(player, travelVector, this.jumping)) {
                ci.cancel();
            }
        }
    }
}
