package net.ganyusbathwater.oririmod.client.render.rift;

import com.mojang.blaze3d.vertex.PoseStack;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.rift.frame.BruteForceFrameRenderer;
import net.ganyusbathwater.oririmod.client.render.rift.frame.CrackedGlassFrameRenderer;
import net.ganyusbathwater.oririmod.client.render.rift.frame.IRiftFrameRenderer;
import net.ganyusbathwater.oririmod.client.render.rift.interior.IRiftInteriorRenderer;
import net.ganyusbathwater.oririmod.client.render.rift.interior.StarSkyInteriorRenderer;
import net.ganyusbathwater.oririmod.client.render.rift.interior.StormInteriorRenderer;
import net.ganyusbathwater.oririmod.client.render.rift.interior.VoidEyesInteriorRenderer;
import net.ganyusbathwater.oririmod.entity.custom.RiftEntity;
import net.ganyusbathwater.oririmod.entity.custom.RiftFrameStyle;
import net.ganyusbathwater.oririmod.entity.custom.RiftInteriorStyle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;

/**
 * Orchestrates the decoupled Space-Time Rift rendering pipeline:
 * <ol>
 *     <li>Skips Iris/Complementary shadow pass immediately.</li>
 *     <li>Computes full 3D orientation (yaw, pitch, roll), double-sided camera basis, and distance LOD.</li>
 *     <li>Queries the active {@link IRiftFrameRenderer} for its cached {@link RiftApertureMesh}.</li>
 *     <li>Delegates the interior dimension to the active {@link IRiftInteriorRenderer}.</li>
 *     <li>Delegates the foreground reality break (rim, tendrils, glass shards) to {@link IRiftFrameRenderer}.</li>
 * </ol>
 */
public final class RiftRenderer extends EntityRenderer<RiftEntity> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/vfx/rift/rift_white.png");

    private final Map<RiftFrameStyle, IRiftFrameRenderer> frameRenderers = new EnumMap<>(RiftFrameStyle.class);
    private final Map<RiftInteriorStyle, IRiftInteriorRenderer> interiorRenderers = new EnumMap<>(RiftInteriorStyle.class);

    // Reusable per-frame scratch objects (zero heap allocations in render())
    private final RiftRenderContext ctx = new RiftRenderContext();
    private final Quaternionf tmpRot = new Quaternionf();
    private final Quaternionf tmpInvRot = new Quaternionf();
    private final Vector3f tmpCamLocal = new Vector3f();

    public RiftRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
        this.shadowStrength = 0.0f;

        // Register decoupled frame styles
        frameRenderers.put(RiftFrameStyle.BRUTE_FORCE, new BruteForceFrameRenderer());
        frameRenderers.put(RiftFrameStyle.CRACKED_GLASS, new CrackedGlassFrameRenderer());

        // Register decoupled interior styles (plug new dimensions here!)
        interiorRenderers.put(RiftInteriorStyle.STORM, new StormInteriorRenderer());
        interiorRenderers.put(RiftInteriorStyle.VOID_EYES_SUN,
                new VoidEyesInteriorRenderer(VoidEyesInteriorRenderer.IrisVariant.BLOOD_SUN));
        interiorRenderers.put(RiftInteriorStyle.VOID_EYES_CLOCK,
                new VoidEyesInteriorRenderer(VoidEyesInteriorRenderer.IrisVariant.CHRONO_CLOCK));
        interiorRenderers.put(RiftInteriorStyle.STAR_SKY, new StarSkyInteriorRenderer());
    }

    @Override
    public void render(RiftEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        // Skip shadow map pass under Iris/Complementary (~30-40% GPU savings, no ugly shadow artifacts)
        if (IrisCompatHelper.isRenderingShadowPass()) {
            return;
        }

        float openRaw = entity.getInterpolatedOpenProgress(partialTick);
        if (openRaw <= 0.002f) {
            return;
        }

        RiftFrameStyle frameStyle = entity.getFrameStyle();
        RiftInteriorStyle interiorStyle = entity.getInteriorStyle();
        IRiftFrameRenderer frameRenderer = frameRenderers.get(frameStyle);
        IRiftInteriorRenderer interiorRenderer = interiorRenderers.get(interiorStyle);
        if (frameRenderer == null || interiorRenderer == null) {
            return;
        }

        // Interpolated world position for smooth camera-relative parallax
        double ex = Mth.lerp(partialTick, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTick, entity.yo, entity.getY());
        double ez = Mth.lerp(partialTick, entity.zo, entity.getZ());

        Vec3 camPos = this.entityRenderDispatcher.camera.getPosition();
        float camDx = (float) (camPos.x - ex);
        float camDy = (float) (camPos.y - ey);
        float camDz = (float) (camPos.z - ez);
        float camDist = (float) Math.sqrt(camDx * camDx + camDy * camDy + camDz * camDz);

        // Build full 3D orientation quaternion (yaw, pitch, roll)
        float yawRad = (float) Math.toRadians(-entity.getRiftYaw());
        float pitchRad = (float) Math.toRadians(entity.getRiftPitch());
        float rollRad = (float) Math.toRadians(entity.getRiftRoll());
        tmpRot.identity().rotateY(yawRad).rotateX(pitchRad).rotateZ(rollRad);

        // Transform camera offset into rift's local space for double-sided parallax
        tmpRot.conjugate(tmpInvRot);
        tmpCamLocal.set(camDx, camDy, camDz);
        tmpInvRot.transform(tmpCamLocal);
        // Save exact unnormalized local camera coordinates (blocks) for perspective-correct 3D projection
        float camLocalPosX = tmpCamLocal.x;
        float camLocalPosY = tmpCamLocal.y;
        float camLocalPosZ = tmpCamLocal.z;
        float len = tmpCamLocal.length();
        if (len > 1e-4f) {
            tmpCamLocal.div(len);
        } else {
            tmpCamLocal.set(0.0f, 0.0f, 1.0f);
        }

        // Scale-aware open/close easing
        float baseW = entity.getRiftWidth();
        float baseH = entity.getRiftHeight();
        float curW;
        float curH;
        float interiorScale = 1.0f;
        if (frameStyle == RiftFrameStyle.BRUTE_FORCE) {
            float easedH = easeOutCubic(openRaw);
            float easedW = (entity.getLifecycleState() == RiftEntity.STATE_OPENING)
                    ? easeOutBack(openRaw)
                    : easeOutCubic(openRaw);
            curW = Math.max(0.05f, baseW * easedW);
            curH = Math.max(0.05f, baseH * easedH);
        } else {
            // Cracked Glass uses two-stage choreography:
            // cracks propagate across the full plane first, then the center shatters open into the interior!
            curW = Math.max(0.05f, baseW);
            curH = Math.max(0.05f, baseH);
            interiorScale = CrackedGlassFrameRenderer.computeShatterScale(openRaw);
        }
        float maxDim = Math.max(curW, curH);

        // 3-tier distance LOD relative to rift scale (so an 80-block rift stays detailed from far away)
        float relDist = camDist / Math.max(4.0f, maxDim);
        int lod = (relDist < 4.5f) ? RiftRenderContext.LOD_HIGH
                : (relDist < 10.0f) ? RiftRenderContext.LOD_MEDIUM
                : RiftRenderContext.LOD_LOW;

        // Populate zero-allocation render context
        ctx.poseStack = poseStack;
        ctx.bufferSource = bufferSource;
        ctx.palette = entity.getColorPalette();
        ctx.width = curW;
        ctx.height = curH;
        ctx.openProgress = openRaw;
        ctx.time = entity.tickCount + partialTick;
        ctx.seed = entity.getVisualSeed();
        ctx.lod = lod;
        ctx.sideSign = (tmpCamLocal.z >= 0.0f) ? 1.0f : -1.0f;
        ctx.viewLocalX = tmpCamLocal.x;
        ctx.viewLocalY = tmpCamLocal.y;
        ctx.viewLocalZ = tmpCamLocal.z;
        ctx.camLocalPosX = camLocalPosX;
        ctx.camLocalPosY = camLocalPosY;
        ctx.camLocalPosZ = camLocalPosZ;
        // Scale layer separation gently with distance so 80-block rifts never Z-fight at long range
        ctx.zEpsilon = Mth.clamp(0.0025f + camDist * 0.00018f, 0.0025f, 0.035f);
        ctx.shadersActive = IrisCompatHelper.isShaderPackActive();

        poseStack.pushPose();
        poseStack.mulPose(tmpRot);

        // 1. Fetch cached aperture silhouette from the frame style
        RiftApertureMesh aperture = frameRenderer.getApertureMesh(ctx.seed, lod);

        // 2. Render what lies behind the break (completely decoupled from frame style)
        if (interiorScale > 0.008f) {
            if (interiorScale < 0.999f) {
                poseStack.pushPose();
                poseStack.scale(interiorScale, interiorScale, 1.0f);
                interiorRenderer.renderInterior(ctx, aperture);
                poseStack.popPose();
            } else {
                interiorRenderer.renderInterior(ctx, aperture);
            }
        }

        // 3. Render the foreground break in reality (rim, tendrils, or obsidian-crystal fractures)
        frameRenderer.renderFrame(ctx);

        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(RiftEntity entity) {
        return FALLBACK_TEXTURE;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - Mth.clamp(t, 0.0f, 1.0f);
        return 1.0f - inv * inv * inv;
    }

    private static float easeOutBack(float t) {
        float c1 = 1.15f; // subtle violent overshoot snap
        float c3 = c1 + 1.0f;
        float x = Mth.clamp(t, 0.0f, 1.0f) - 1.0f;
        return 1.0f + c3 * x * x * x + c1 * x * x;
    }
}
