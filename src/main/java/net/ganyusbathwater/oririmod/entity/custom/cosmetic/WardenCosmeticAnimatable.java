package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;

public class WardenCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final WardenCosmeticAnimatable INSTANCE = new WardenCosmeticAnimatable();

    private WardenCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Driven procedurally in WardenCosmeticModel#setCustomAnimations.
    }
}
