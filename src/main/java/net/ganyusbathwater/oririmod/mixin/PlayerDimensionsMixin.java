package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.item.custom.cosmetic.ArachneEssenceItem;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.theillusivec4.curios.api.CuriosApi;

@Mixin(Player.class)
public abstract class PlayerDimensionsMixin {

    @Inject(method = "getDefaultDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;", at = @At("RETURN"), cancellable = true)
    private void oririmod$adjustCosmeticDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        if (pose != Pose.STANDING && pose != Pose.CROUCHING) {
            return;
        }
        Player player = (Player) (Object) this;
        boolean hasArachne = CuriosApi.getCuriosInventory(player)
                .map(inv -> inv.findFirstCurio(ModItems.ARACHNE_ESSENCE.get()).isPresent())
                .orElse(false);
        if (hasArachne) {
            EntityDimensions base = cir.getReturnValue();
            float offset = ArachneEssenceItem.HEIGHT_OFFSET_BLOCKS;
            cir.setReturnValue(EntityDimensions.scalable(base.width(), base.height() + offset)
                    .withEyeHeight(base.eyeHeight() + offset));
        }
    }
}
