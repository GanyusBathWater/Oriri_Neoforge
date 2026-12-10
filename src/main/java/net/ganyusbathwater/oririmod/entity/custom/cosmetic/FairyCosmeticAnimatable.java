package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;

public class FairyCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final FairyCosmeticAnimatable INSTANCE = new FairyCosmeticAnimatable();

    private FairyCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Wing flapping is driven procedurally in FairyCosmeticModel#setCustomAnimations
        // so it remains gentle, slower, and active while jumping, running, flying, and falling.
    }
}
