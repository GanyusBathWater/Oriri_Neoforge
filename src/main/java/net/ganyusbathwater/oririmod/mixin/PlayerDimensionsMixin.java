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
        Player player = (Player) (Object) this;
        if (net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.isClimbing(player)) {
            cir.setReturnValue(net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.CLIMBING_DIMENSIONS);
            return;
        }
        if (pose != Pose.STANDING && pose != Pose.CROUCHING) {
            return;
        }
        boolean hasArachne = net.ganyusbathwater.oririmod.race.RaceHelper.hasCosmeticOrRace(
                player, ModItems.ARACHNE_ESSENCE.get(), net.ganyusbathwater.oririmod.race.PlayerRace.ARACHNE);
        if (hasArachne) {
            EntityDimensions base = cir.getReturnValue();
            float offset = ArachneEssenceItem.HEIGHT_OFFSET_BLOCKS;
            cir.setReturnValue(EntityDimensions.scalable(base.width(), base.height() + offset)
                    .withEyeHeight(base.eyeHeight() + offset));
        }
    }

    @Inject(method = "makeStuckInBlock(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
    private void oririmod$ignoreCobwebSlowness(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.phys.Vec3 motionMultiplier, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (state.is(net.minecraft.world.level.block.Blocks.COBWEB)) {
            Player player = (Player) (Object) this;
            if (net.ganyusbathwater.oririmod.race.RaceHelper.hasRace(player, net.ganyusbathwater.oririmod.race.PlayerRace.ARACHNE)) {
                player.resetFallDistance();
                ci.cancel();
            }
        }
    }
}
