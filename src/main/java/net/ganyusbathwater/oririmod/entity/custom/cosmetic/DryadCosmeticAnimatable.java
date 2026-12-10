package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

public class DryadCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final DryadCosmeticAnimatable INSTANCE = new DryadCosmeticAnimatable();

    private static final RawAnimation DRYAD_IDLE = RawAnimation.begin().thenLoop("dryad_idle");

    private DryadCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "plant_controller", 4, state -> {
            state.getController().setAnimationSpeed(0.25);
            state.getController().setAnimation(DRYAD_IDLE);
            return PlayState.CONTINUE;
        }));
    }
}
