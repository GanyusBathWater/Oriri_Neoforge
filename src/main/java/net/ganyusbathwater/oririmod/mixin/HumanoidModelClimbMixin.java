package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager;
import net.ganyusbathwater.oririmod.util.climber.SurfaceAdhesionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Re-orients the Arachne player's head (and hat layer) inside the tilted climbing body frame
 * so the head actually looks where the player's camera is aimed on walls, slopes, and ceilings.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelClimbMixin<T extends LivingEntity> {

    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart hat;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void oririmod$orientClimbingHead(T entity, float limbSwing, float limbSwingAmount,
                                             float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player)) {
            return;
        }
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float climbBlend = ArachneClimbManager.getInterpolatedClimbBlend(player, partialTick);
        if (climbBlend <= 0.005F) {
            return;
        }

        // Build the exact tilted body basis (L1, U1, F1) that CosmeticPlayerRenderEventHandler renders with
        Vec3 rawUp = ArachneClimbManager.getInterpolatedNormal(player, partialTick);
        Vec3 rawFwd = ArachneClimbManager.getInterpolatedForward(player, partialTick);
        Vec3 u1 = SurfaceAdhesionHelper.slerpNormal(SurfaceAdhesionHelper.UP, rawUp, climbBlend);
        Vec3 f1 = SurfaceAdhesionHelper.projectOntoPlane(rawFwd, u1);
        if (f1.lengthSqr() < 1.0E-5D) {
            f1 = SurfaceAdhesionHelper.computeSurfaceForward(player.getViewVector(partialTick), u1, player.getYRot());
        } else {
            f1 = f1.normalize();
        }
        Vec3 l1 = u1.cross(f1).normalize();

        // Express the player's true world look vector inside the tilted body frame
        Vec3 look = player.getViewVector(partialTick);
        double localForward = look.dot(f1);
        double localUp = look.dot(u1);
        double localLeft = look.dot(l1);

        // Positive head.yRot turns right (-L1); negative head.xRot pitches up (+U1)
        float targetHeadYaw = (float) Math.atan2(-localLeft, Math.max(0.05D, localForward));
        float targetHeadPitch = (float) -Math.asin(Mth.clamp(localUp, -1.0D, 1.0D));

        targetHeadYaw = Mth.clamp(targetHeadYaw, -1.35F, 1.35F);
        targetHeadPitch = Mth.clamp(targetHeadPitch, -1.25F, 1.25F);

        this.head.yRot = Mth.lerp(climbBlend, this.head.yRot, targetHeadYaw);
        this.head.xRot = Mth.lerp(climbBlend, this.head.xRot, targetHeadPitch);
        this.hat.copyFrom(this.head);
    }
}
