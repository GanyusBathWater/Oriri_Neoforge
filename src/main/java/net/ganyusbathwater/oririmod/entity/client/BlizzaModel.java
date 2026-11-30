package net.ganyusbathwater.oririmod.entity.client;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public class BlizzaModel extends GeoModel<BlizzaEntity> {

    @Override
    public ResourceLocation getModelResource(BlizzaEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "geo/entity/blizza.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(BlizzaEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/blizza.png");
    }

    @Override
    public ResourceLocation getAnimationResource(BlizzaEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "animations/entity/blizza.animation.json");
    }

    @Override
    public void setCustomAnimations(BlizzaEntity animatable, long instanceId, AnimationState<BlizzaEntity> animationState) {
        if (animatable.isDefeated()) {
            // Let blizza_defeat control head pitch/yaw (look up -> bow down) untouched
            return;
        }
        GeoBone head = getAnimationProcessor().getBone("head");
        if (head != null) {
            EntityModelData entityData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
            if (entityData != null) {
                head.setRotX(entityData.headPitch() * Mth.DEG_TO_RAD);
                head.setRotY(entityData.netHeadYaw() * Mth.DEG_TO_RAD);
            }
        }
    }
}
