package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.client.render.TrueVisionClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftTrueVisionMixin {

    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void oririmod$applyPersonalOrPartyTrueVisionGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && TrueVisionClientState.shouldIlluminateEntity(entity)) {
            cir.setReturnValue(true);
        }
    }
}
