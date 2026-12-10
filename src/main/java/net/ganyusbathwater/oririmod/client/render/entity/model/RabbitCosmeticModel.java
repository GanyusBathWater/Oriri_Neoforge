package net.ganyusbathwater.oririmod.client.render.entity.model;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticModel;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.RabbitCosmeticAnimatable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;

public class RabbitCosmeticModel extends AbstractPlayerCosmeticModel<RabbitCosmeticAnimatable> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "geo/entity/rabbit_essence.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/rabbit_essence_base.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "animations/entity/lizard_tail_cosmetic.animation.json");

    @Override
    public ResourceLocation getModelResource(RabbitCosmeticAnimatable object) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(RabbitCosmeticAnimatable object) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(RabbitCosmeticAnimatable object) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(RabbitCosmeticAnimatable animatable, long instanceId,
                                    AnimationState<RabbitCosmeticAnimatable> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        Entity entity = animationState.getData(DataTickets.ENTITY);
        if (!(entity instanceof LivingEntity living)) {
            return;
        }

        float partialTick = animationState.getPartialTick();
        float time = living.tickCount + partialTick;
        float walkPos = living.walkAnimation.position(partialTick);
        float walkSpeed = Math.min(1.0F, living.walkAnimation.speed(partialTick));

        // Tail wobble while the player moves
        GeoBone tail = getAnimationProcessor().getBone("tail");
        if (tail != null) {
            float wobbleY = Mth.sin(walkPos * 1.6F) * 0.16F * walkSpeed;
            float wobbleX = Mth.cos(walkPos * 3.2F) * 0.10F * walkSpeed;
            tail.setRotY(tail.getInitialSnapshot().getRotY() + wobbleY);
            tail.setRotX(tail.getInitialSnapshot().getRotX() + wobbleX);
        }

        // 3-segment forward-limping ear animation (-rotX tilts +Y upward ears forward toward -Z)
        float bounce = Mth.abs(Mth.sin(walkPos * 1.1F)) * walkSpeed;
        float airDroop = (!living.onGround() && living.getDeltaMovement().y < -0.05) ? -0.15F : 0.0F;

        animateEar("left_ear", time, 0.0F, bounce, airDroop);
        animateEar("right_ear", time, 0.45F, bounce, airDroop);
    }

    private void animateEar(String sidePrefix, float time, float phaseOffset, float bounce, float airDroop) {
        GeoBone lower = getAnimationProcessor().getBone(sidePrefix + "_lower");
        GeoBone lower2 = getAnimationProcessor().getBone(sidePrefix + "_lower2");
        GeoBone tip = getAnimationProcessor().getBone(sidePrefix + "_tip");

        float idleSway = Mth.sin(time * 0.07F + phaseOffset);
        float idleSwayMid = Mth.sin(time * 0.07F + phaseOffset - 0.5F);
        float idleSwayTip = Mth.sin(time * 0.07F + phaseOffset - 1.0F);

        if (lower != null) {
            float rotX = -0.25F - 0.10F * bounce + airDroop * 0.5F + idleSway * 0.03F;
            lower.setRotX(lower.getInitialSnapshot().getRotX() + rotX);
        }
        if (lower2 != null) {
            float rotX = -0.45F - 0.16F * bounce + airDroop * 0.8F + idleSwayMid * 0.04F;
            lower2.setRotX(lower2.getInitialSnapshot().getRotX() + rotX);
        }
        if (tip != null) {
            float rotX = -0.55F - 0.22F * bounce + airDroop + idleSwayTip * 0.05F;
            tip.setRotX(tip.getInitialSnapshot().getRotX() + rotX);
        }
    }
}
