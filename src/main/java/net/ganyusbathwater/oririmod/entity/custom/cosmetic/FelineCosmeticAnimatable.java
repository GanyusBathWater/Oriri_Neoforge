package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;

public class FelineCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final FelineCosmeticAnimatable INSTANCE = new FelineCosmeticAnimatable();

    private FelineCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Driven procedurally by FelinePhysicsController in FelineCosmeticModel#setCustomAnimations.
    }
}
