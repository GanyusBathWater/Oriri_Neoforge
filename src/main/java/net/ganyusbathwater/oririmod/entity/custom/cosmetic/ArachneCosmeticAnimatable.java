package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;

public class ArachneCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final ArachneCosmeticAnimatable INSTANCE = new ArachneCosmeticAnimatable();

    private ArachneCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // All spider leg and abdomen animations are driven procedurally per player state
        // in ArachneCosmeticModel#setCustomAnimations.
    }
}
