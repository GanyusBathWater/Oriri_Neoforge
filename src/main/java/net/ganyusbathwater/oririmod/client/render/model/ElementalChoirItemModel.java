package net.ganyusbathwater.oririmod.client.render.model;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.physics.ElementalChoirAnimationController;
import net.ganyusbathwater.oririmod.client.render.item.ElementalChoirItemRenderer;
import net.ganyusbathwater.oririmod.item.custom.ElementalChoirItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedItemGeoModel;

public class ElementalChoirItemModel extends DefaultedItemGeoModel<ElementalChoirItem> {
    public ElementalChoirItemModel() {
        super(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "elemental_choir"));
    }

    @Override
    protected String subtype() {
        return "item";
    }

    @Override
    public void handleAnimations(ElementalChoirItem animatable, long instanceId,
                                 AnimationState<ElementalChoirItem> animationState, float partialTick) {
        // Ensure baked model bones are registered, then always run procedural animations
        // without GeckoLib's same-tick early-return gate (fixes multiplayer pose bleeding,
        // multi-pass/shadow-pass skips, and tick-freeze stalls).
        this.getBakedModel(this.getModelResource(animatable));
        this.setCustomAnimations(animatable, instanceId, animationState);
    }

    @Override
    public void setCustomAnimations(ElementalChoirItem animatable, long instanceId, AnimationState<ElementalChoirItem> animationState) {
        Player player = ElementalChoirItemRenderer.currentRenderEntity;
        ElementalChoirAnimationController.applyAnimation(
                player,
                animatable,
                name -> getAnimationProcessor().getBone(name),
                animationState.getPartialTick()
        );
    }
}
