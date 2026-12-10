package net.ganyusbathwater.oririmod.client.render.entity.model;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticModel;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.FairyCosmeticAnimatable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;

public class FairyCosmeticModel extends AbstractPlayerCosmeticModel<FairyCosmeticAnimatable> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "geo/entity/fairy_essence.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/fairy_wings.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "animations/entity/fairy.animation.json");

    @Override
    public ResourceLocation getModelResource(FairyCosmeticAnimatable object) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FairyCosmeticAnimatable object) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FairyCosmeticAnimatable object) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(FairyCosmeticAnimatable animatable, long instanceId,
                                    AnimationState<FairyCosmeticAnimatable> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        Entity entity = animationState.getData(DataTickets.ENTITY);
        if (entity instanceof LivingEntity livingEntity) {
            GeoBone leftWing = getAnimationProcessor().getBone("left_wing");
            GeoBone rightWing = getAnimationProcessor().getBone("right_wing");

            float time = livingEntity.tickCount + animationState.getPartialTick();
            float flap = Mth.sin(time * 0.08F) * 0.175F;

            if (leftWing != null) {
                leftWing.setRotY(leftWing.getInitialSnapshot().getRotY() + flap);
            }
            if (rightWing != null) {
                rightWing.setRotY(rightWing.getInitialSnapshot().getRotY() - flap);
            }
        }
    }
}
