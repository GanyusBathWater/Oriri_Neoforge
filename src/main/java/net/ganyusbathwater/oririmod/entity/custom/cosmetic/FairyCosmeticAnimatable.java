package net.ganyusbathwater.oririmod.entity.custom.cosmetic;

import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticAnimatable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;

public class FairyCosmeticAnimatable extends AbstractPlayerCosmeticAnimatable {

    public static final FairyCosmeticAnimatable INSTANCE = new FairyCosmeticAnimatable();

    private static final RawAnimation FAIRY_IDLE = RawAnimation.begin().thenLoop("fairy_idle");
    private static final RawAnimation FAIRY_CHARGING = RawAnimation.begin().thenLoop("fairy_charging");

    private FairyCosmeticAnimatable() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "wing_controller", 4, state -> {
            Entity entity = state.getData(DataTickets.ENTITY);
            if (entity instanceof Player player) {
                boolean fast = player.isSprinting()
                        || player.getAbilities().flying
                        || player.isFallFlying()
                        || !player.onGround();
                state.getController().setAnimation(fast ? FAIRY_CHARGING : FAIRY_IDLE);
            } else {
                state.getController().setAnimation(FAIRY_IDLE);
            }
            return PlayState.CONTINUE;
        }));
    }
}
