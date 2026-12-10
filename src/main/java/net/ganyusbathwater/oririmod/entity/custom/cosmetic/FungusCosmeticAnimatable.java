package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;

public class FungusCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final FungusCosmeticAnimatable INSTANCE = new FungusCosmeticAnimatable();

    private FungusCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Driven procedurally by FungusPhysicsController in FungusCosmeticModel#setCustomAnimations.
    }
}
