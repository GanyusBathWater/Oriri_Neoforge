package net.ganyusbathwater.oririmod.client.physics;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.cache.object.GeoBone;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * Very subtle spring-damped wobble for the Fungus Essence {@code mushroom_cap} bone
 * when the player looks around. Clamped to a tiny angle (&lt;= 2.2 deg) so it never looks exaggerated.
 */
public final class FungusPhysicsController {

    private FungusPhysicsController() {}

    private static final float MAX_WOBBLE_DEG = 2.2F;

    private static final class WobbleState {
        float wobbleX = 0.0F;
        float prevWobbleX = 0.0F;
        float velX = 0.0F;

        float wobbleZ = 0.0F;
        float prevWobbleZ = 0.0F;
        float velZ = 0.0F;

        float lastHeadYaw = 0.0F;
        float lastHeadPitch = 0.0F;
        int lastSimTick = -1;
        boolean initialized = false;

        void step(LivingEntity entity) {
            float headYaw = entity.yHeadRot;
            float headPitch = entity.getXRot();

            if (!initialized) {
                lastHeadYaw = headYaw;
                lastHeadPitch = headPitch;
                initialized = true;
                return;
            }

            prevWobbleX = wobbleX;
            prevWobbleZ = wobbleZ;

            float dYaw = Mth.wrapDegrees(headYaw - lastHeadYaw);
            float dPitch = headPitch - lastHeadPitch;
            lastHeadYaw = headYaw;
            lastHeadPitch = headPitch;

            // Gentle spring-damper driven by head look velocity
            velX += (-wobbleX * 0.32F) + Mth.clamp(-dPitch * 0.055F, -0.9F, 0.9F);
            velZ += (-wobbleZ * 0.32F) + Mth.clamp(-dYaw * 0.045F, -0.9F, 0.9F);

            velX *= 0.68F;
            velZ *= 0.68F;

            wobbleX = Mth.clamp(wobbleX + velX, -MAX_WOBBLE_DEG, MAX_WOBBLE_DEG);
            wobbleZ = Mth.clamp(wobbleZ + velZ, -MAX_WOBBLE_DEG, MAX_WOBBLE_DEG);
        }
    }

    private static final Map<LivingEntity, WobbleState> STATES = new WeakHashMap<>();

    public static void applyCapWobble(LivingEntity entity, Function<String, GeoBone> boneFinder, float partialTick) {
        if (entity == null || boneFinder == null) return;
        GeoBone cap = boneFinder.apply("mushroom_cap");
        if (cap == null) return;

        WobbleState state = STATES.computeIfAbsent(entity, e -> new WobbleState());
        if (entity.tickCount != state.lastSimTick) {
            state.step(entity);
            state.lastSimTick = entity.tickCount;
        }

        float wx = Mth.lerp(partialTick, state.prevWobbleX, state.wobbleX);
        float wz = Mth.lerp(partialTick, state.prevWobbleZ, state.wobbleZ);

        cap.setRotX(cap.getInitialSnapshot().getRotX() + wx * Mth.DEG_TO_RAD);
        cap.setRotZ(cap.getInitialSnapshot().getRotZ() + wz * Mth.DEG_TO_RAD);
    }
}
