package net.ganyusbathwater.oririmod.client.render.entity.model;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.physics.FungusPhysicsController;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticModel;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.FungusCosmeticAnimatable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;

public class FungusCosmeticModel extends AbstractPlayerCosmeticModel<FungusCosmeticAnimatable> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "geo/entity/fungus_essence.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/fungus_essence_base.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "animations/entity/lizard_tail_cosmetic.animation.json");

    @Override
    public ResourceLocation getModelResource(FungusCosmeticAnimatable object) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FungusCosmeticAnimatable object) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FungusCosmeticAnimatable object) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(FungusCosmeticAnimatable animatable, long instanceId,
                                    AnimationState<FungusCosmeticAnimatable> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        Entity entity = animationState.getData(DataTickets.ENTITY);
        if (entity instanceof LivingEntity livingEntity) {
            FungusPhysicsController.applyCapWobble(
                    livingEntity,
                    name -> getAnimationProcessor().getBone(name),
                    animationState.getPartialTick()
            );
        }
    }
}
