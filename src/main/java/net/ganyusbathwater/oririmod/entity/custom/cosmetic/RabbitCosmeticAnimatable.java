package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;

public class RabbitCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final RabbitCosmeticAnimatable INSTANCE = new RabbitCosmeticAnimatable();

    private RabbitCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Ears and tail are animated procedurally in RabbitCosmeticModel#setCustomAnimations.
    }
}
