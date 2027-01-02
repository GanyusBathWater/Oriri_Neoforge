package net.ganyusbathwater.oririmod.client.render.entity.model;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.entity.template.AbstractPlayerCosmeticModel;
import net.ganyusbathwater.oririmod.entity.custom.cosmetic.ArachneCosmeticAnimatable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;

public class ArachneCosmeticModel extends AbstractPlayerCosmeticModel<ArachneCosmeticAnimatable> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "geo/entity/rex_aranea_essence.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/rex_aranea.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "animations/entity/lizard_tail_cosmetic.animation.json");

    private enum PoseMode {
        SLEEPING,
        PASSENGER,
        ELYTRA,
        CREATIVE_FLYING,
        SWIM_SPRINT,
        SWIM_TREAD,
        CLIMBING,
        CRAWLING,
        CROUCHING,
        AIRBORNE,
        GROUND
    }

    @Override
    public ResourceLocation getModelResource(ArachneCosmeticAnimatable object) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(ArachneCosmeticAnimatable object) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ArachneCosmeticAnimatable object) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(ArachneCosmeticAnimatable animatable, long instanceId,
                                    AnimationState<ArachneCosmeticAnimatable> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        Entity entity = animationState.getData(DataTickets.ENTITY);
        if (!(entity instanceof LivingEntity living)) {
            return;
        }

        float partialTick = animationState.getPartialTick();
        float time = living.tickCount + partialTick;
        float walkPos = living.walkAnimation.position(partialTick);
        float walkSpeed = Math.min(1.0F, living.walkAnimation.speed(partialTick));

        PoseMode mode = detectPoseMode(living);
        applyLowerBodyPose(living, mode);
        applyAbdomenAnimation(mode, time, walkPos, walkSpeed);

        for (int i = 0; i < 4; i++) {
            int legNum = i + 1;
            float tetrapodRight = (i % 2 == 0) ? 0.0F : Mth.PI;
            float tetrapodLeft = (i % 2 == 0) ? Mth.PI : 0.0F;
            animateLeg("leg_" + legNum + "_right", true, i, tetrapodRight, mode, time, walkPos, walkSpeed);
            animateLeg("leg_" + legNum + "_left", false, i, tetrapodLeft, mode, time, walkPos, walkSpeed);
        }
    }

    private PoseMode detectPoseMode(LivingEntity living) {
        if (living.isSleeping()) return PoseMode.SLEEPING;
        if (living.isPassenger()) return PoseMode.PASSENGER;
        if (living.isFallFlying()) return PoseMode.ELYTRA;
        if (living instanceof Player player && player.getAbilities().flying && !living.onGround()) {
            return PoseMode.CREATIVE_FLYING;
        }
        if (living instanceof Player player && net.ganyusbathwater.oririmod.util.climber.ArachneClimbManager.isClimbing(player)) {
            return PoseMode.CLIMBING;
        }
        if (living.isVisuallySwimming()) {
            return living.isInWater() ? PoseMode.SWIM_SPRINT : PoseMode.CRAWLING;
        }
        if (living.isInWater()) return PoseMode.SWIM_TREAD;
        if (living.isCrouching()) return PoseMode.CROUCHING;
        if (!living.onGround()) return PoseMode.AIRBORNE;
        return PoseMode.GROUND;
    }

    private void applyLowerBodyPose(LivingEntity living, PoseMode mode) {
        GeoBone lowerBody = getAnimationProcessor().getBone("lower_body");
        if (lowerBody == null) return;

        float offsetY = 0.0F;
        float offsetZ = 0.0F;
        float rotX = 0.0F;

        switch (mode) {
            case CROUCHING -> {
                if (living instanceof AbstractClientPlayer clientPlayer) {
                    EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(clientPlayer);
                    if (renderer instanceof PlayerRenderer playerRenderer) {
                        PlayerModel<AbstractClientPlayer> pm = playerRenderer.getModel();
                        float waistDrop = pm.body.y - (1.0F - Mth.cos(pm.body.xRot)) * 12.0F;
                        float waistBackZ = Mth.sin(pm.body.xRot) * 12.0F;
                        offsetY = -waistDrop;
                        offsetZ = waistBackZ * 0.85F;
                        rotX = -0.18F;
                    }
                } else {
                    offsetY = -1.7F;
                    offsetZ = 4.5F;
                    rotX = -0.18F;
                }
            }
            case CRAWLING -> {
                // PlayerRenderer pitches the player 90 deg forward; counter-pitch lower_body around the waist (0, 12, 0)
                rotX = 1.30F;
                offsetY = 12.0F * (1.0F - Mth.cos(rotX));
                offsetZ = -12.0F * Mth.sin(rotX);
            }
            case SWIM_SPRINT -> {
                // Counter-pitch around the waist (0, 12, 0) so the spider trails smoothly without disconnecting
                rotX = 0.70F;
                offsetY = 12.0F * (1.0F - Mth.cos(rotX));
                offsetZ = -12.0F * Mth.sin(rotX);
            }
            case ELYTRA -> {
                rotX = 0.45F;
                offsetY = 12.0F * (1.0F - Mth.cos(rotX));
                offsetZ = -12.0F * Mth.sin(rotX);
            }
            default -> {}
        }

        lowerBody.setPosY(lowerBody.getInitialSnapshot().getOffsetY() + offsetY);
        lowerBody.setPosZ(lowerBody.getInitialSnapshot().getOffsetZ() + offsetZ);
        lowerBody.setRotX(lowerBody.getInitialSnapshot().getRotX() + rotX);
    }

    private void applyAbdomenAnimation(PoseMode mode, float time, float walkPos, float walkSpeed) {
        GeoBone abdomen = getAnimationProcessor().getBone("abdomen");
        if (abdomen == null) return;

        // Note: -rotX tilts the +Z abdomen UPWARD; +rotX tilts it DOWNWARD.
        float rotX = 0.0F;
        float rotY = 0.0F;

        switch (mode) {
            case SLEEPING -> {
                // +rotX = ~90 deg rotates +Z (abdomen) horizontally out past the foot of the bed, clearing the ground
                rotY = 0.0F;
                rotX = 1.58F;
            }
            case PASSENGER -> {
                // Tilt abdomen slightly upward (-rotX) so it clears the back of the boat/minecart
                rotY = 0.0F;
                rotX = -0.18F + Mth.sin(time * 0.07F) * 0.03F;
            }
            case ELYTRA -> {
                rotX = 0.18F + Mth.sin(time * 0.45F) * 0.08F;
            }
            case CREATIVE_FLYING -> {
                rotX = -0.15F + Mth.sin(time * 0.08F) * 0.10F;
                rotY = Mth.cos(time * 0.05F) * 0.08F;
            }
            case SWIM_SPRINT -> {
                rotX = -0.10F + Mth.sin(time * 0.22F) * 0.12F;
                rotY = Mth.cos(time * 0.22F) * 0.10F;
            }
            case SWIM_TREAD -> {
                rotX = -0.22F + Mth.sin(time * 0.10F) * 0.10F;
            }
            case CLIMBING -> {
                rotX = -0.14F + Mth.cos(walkPos * 1.5F) * 0.05F * walkSpeed;
                rotY = Mth.sin(walkPos * 0.75F) * 0.08F * walkSpeed;
            }
            case CRAWLING -> {
                rotX = 0.12F + Mth.cos(walkPos * 1.8F) * 0.08F * walkSpeed;
                rotY = Mth.sin(walkPos * 0.9F) * 0.12F * walkSpeed;
            }
            case CROUCHING -> {
                rotX = -0.12F + Mth.sin(time * 0.07F) * 0.04F + Mth.cos(walkPos * 1.4F) * 0.05F * walkSpeed;
                rotY = Mth.sin(walkPos * 0.7F) * 0.07F * walkSpeed;
            }
            case AIRBORNE, GROUND -> {
                rotX = Mth.sin(time * 0.07F) * 0.045F + Mth.cos(walkPos * 1.4F) * 0.06F * walkSpeed;
                rotY = Mth.sin(walkPos * 0.7F) * 0.08F * walkSpeed;
            }
        }

        abdomen.setRotX(abdomen.getInitialSnapshot().getRotX() + rotX);
        abdomen.setRotY(abdomen.getInitialSnapshot().getRotY() + rotY);
    }

    private void animateLeg(String baseName, boolean isRight, int legIndex, float tetrapodPhase,
                            PoseMode mode, float time, float walkPos, float walkSpeed) {
        GeoBone hip = getAnimationProcessor().getBone(baseName);
        GeoBone upper = getAnimationProcessor().getBone(baseName + "_beginning");
        GeoBone middle = getAnimationProcessor().getBone(baseName + "_middle");
        GeoBone end = getAnimationProcessor().getBone(baseName + "_end");

        float sideSign = isRight ? 1.0F : -1.0F;
        float swing = 0.0F;
        float lift = 0.0F;
        float kneeBend = 0.0F;
        float tipCurl = 0.0F;

        switch (mode) {
            case SLEEPING -> {
                // Swing all legs away from -Z (sky when lying on back) and fold tightly alongside/under the body
                float bedSwing = switch (legIndex) {
                    case 0 -> 0.95F;
                    case 1 -> 0.55F;
                    case 2 -> 0.15F;
                    default -> -0.35F;
                };
                swing = bedSwing * sideSign;
                lift = -0.95F;
                kneeBend = -1.35F;
                tipCurl = -0.55F;
            }
            case PASSENGER -> {
                // Align legs along the boat hull and fold tightly underneath lower_body
                float boatSwing = switch (legIndex) {
                    case 0 -> 0.55F;
                    case 1 -> 0.25F;
                    case 2 -> -0.15F;
                    default -> -0.55F;
                };
                swing = boatSwing * sideSign;
                lift = -0.85F;
                kneeBend = -1.35F;
                tipCurl = -0.55F;
            }
            case ELYTRA -> {
                swing = -0.65F * sideSign;
                lift = 0.25F;
                kneeBend = 0.15F;
                tipCurl = Mth.sin(time * 0.45F + legIndex * 0.9F) * 0.15F;
            }
            case CREATIVE_FLYING -> {
                float hoverPhase = time * 0.10F + legIndex * 0.85F + (isRight ? 0.0F : 0.5F);
                swing = Mth.sin(hoverPhase) * 0.18F * sideSign;
                lift = 0.22F + Mth.cos(hoverPhase) * 0.18F;
                kneeBend = 0.25F;
            }
            case SWIM_SPRINT -> {
                float wave = time * 0.30F - legIndex * 0.85F + (isRight ? 0.0F : Mth.PI);
                swing = (-0.25F + Mth.sin(wave) * 0.45F) * sideSign;
                lift = 0.12F + Mth.cos(wave) * 0.32F;
                kneeBend = 0.18F;
            }
            case SWIM_TREAD -> {
                float paddle = time * 0.16F + tetrapodPhase;
                swing = Mth.sin(paddle) * 0.45F * sideSign;
                lift = 0.10F + Mth.cos(paddle) * 0.28F;
                kneeBend = 0.15F;
            }
            case CLIMBING -> {
                // Balanced spider climbing stride matching natural ground cadence with slightly wider reach
                float cycle = walkPos * 1.55F + tetrapodPhase;
                float idleSplay = 0.18F * (legIndex - 1.5F);
                swing = (idleSplay + Mth.sin(cycle) * 0.38F * walkSpeed) * sideSign;
                lift = 0.18F + Math.max(0.0F, Mth.cos(cycle)) * 0.30F * walkSpeed;
                kneeBend = 0.28F + Math.max(0.0F, -Mth.cos(cycle)) * 0.08F * walkSpeed;
                tipCurl = -0.15F;
            }
            case CRAWLING -> {
                float cycle = walkPos * 1.8F + tetrapodPhase;
                swing = Mth.sin(cycle) * 0.45F * walkSpeed * sideSign;
                lift = 0.10F + Math.max(0.0F, Mth.cos(cycle)) * 0.32F * walkSpeed;
                kneeBend = 0.18F;
            }
            case CROUCHING -> {
                float cycle = walkPos * 1.4F + tetrapodPhase;
                swing = Mth.sin(cycle) * 0.26F * walkSpeed * sideSign;
                lift = 0.28F + Math.max(0.0F, Mth.cos(cycle)) * 0.22F * walkSpeed;
                kneeBend = 0.34F;
            }
            case AIRBORNE -> {
                float kick = Mth.sin(time * 0.16F + tetrapodPhase) * 0.10F;
                swing = kick * sideSign;
                lift = 0.32F;
                kneeBend = 0.25F;
            }
            case GROUND -> {
                float cycle = walkPos * 1.4F + tetrapodPhase;
                swing = Mth.sin(cycle) * 0.30F * walkSpeed * sideSign;
                lift = Math.max(0.0F, Mth.cos(cycle)) * 0.26F * walkSpeed;
            }
        }

        if (hip != null) {
            hip.setRotY(hip.getInitialSnapshot().getRotY() + swing);
        }
        if (upper != null) {
            upper.setRotZ(upper.getInitialSnapshot().getRotZ() + (isRight ? -lift : lift));
        }
        if (middle != null) {
            middle.setRotZ(middle.getInitialSnapshot().getRotZ() + (isRight ? kneeBend : -kneeBend));
        }
        if (end != null) {
            end.setRotZ(end.getInitialSnapshot().getRotZ() + (isRight ? tipCurl : -tipCurl));
        }
    }
}
