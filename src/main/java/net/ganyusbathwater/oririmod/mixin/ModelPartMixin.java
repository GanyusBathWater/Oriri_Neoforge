package net.ganyusbathwater.oririmod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.client.render.scarlet.ScarletBlobCollector;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ModelPart.class)
public abstract class ModelPartMixin {

    @Shadow
    @Final
    private List<ModelPart.Cube> cubes;

    @Inject(method = "compile", at = @At("TAIL"))
    private void oririmod$collectScarletBlobs(PoseStack.Pose pose, VertexConsumer buffer, int packedLight, int packedOverlay, int color, CallbackInfo ci) {
        if (!ScarletBlobCollector.isCollecting()) {
            return;
        }
        if (this.cubes != null && !this.cubes.isEmpty()) {
            ScarletBlobCollector.recordPart((ModelPart) (Object) this, this.cubes, pose);
        }
    }
}
