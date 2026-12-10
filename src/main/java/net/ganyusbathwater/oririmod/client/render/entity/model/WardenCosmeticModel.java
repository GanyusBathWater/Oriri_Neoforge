package net.ganyusbathwater.oririmod.client.render.entity.model;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticModel;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.WardenCosmeticAnimatable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;

public class WardenCosmeticModel extends AbstractPlayerCosmeticModel<WardenCosmeticAnimatable> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "geo/entity/warden_essence.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/warden_essence.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "animations/entity/lizard_tail_cosmetic.animation.json");

    @Override
    public ResourceLocation getModelResource(WardenCosmeticAnimatable object) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(WardenCosmeticAnimatable object) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(WardenCosmeticAnimatable object) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(WardenCosmeticAnimatable animatable, long instanceId,
                                    AnimationState<WardenCosmeticAnimatable> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        Entity entity = animationState.getData(DataTickets.ENTITY);
        if (entity instanceof LivingEntity livingEntity) {
            GeoBone leftTendril = getAnimationProcessor().getBone("left_tendril");
            GeoBone rightTendril = getAnimationProcessor().getBone("right_tendril");

            float time = livingEntity.tickCount + animationState.getPartialTick();
            float angle = Mth.sin(time * 0.08F) * 0.10F;

            if (leftTendril != null) {
                leftTendril.setRotZ(leftTendril.getInitialSnapshot().getRotZ() + angle);
            }
            if (rightTendril != null) {
                rightTendril.setRotZ(rightTendril.getInitialSnapshot().getRotZ() - angle);
            }
        }
    }
}
