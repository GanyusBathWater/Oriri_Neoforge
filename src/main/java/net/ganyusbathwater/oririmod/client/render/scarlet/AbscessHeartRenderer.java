package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.entity.custom.AbscessHeartEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Procedural giant pulsating pus-heart renderer for AbscessHeartEntity.
 * Reuses ScarletPusTextureCache.PUS_BLOB_TEXTURE (scarlet_pus_blob.png) — no extra textures required.
 */
public class AbscessHeartRenderer extends EntityRenderer<AbscessHeartEntity> {

    private record HeartLobe(
            float ox, float oy, float oz,
            float sx, float sy, float sz,
            boolean glowing,
            float phase,
            float speed
    ) {
    }

    // Multi-lobed beating biological heart silhouette built out of clustered pus blobs
    private static final HeartLobe[] LOBES = new HeartLobe[]{
            // Core heart chambers
            new HeartLobe(0.00F, 0.00F, 0.00F, 1.24F, 1.38F, 1.18F, true, 0.0F, 0.12F),
            new HeartLobe(-0.44F, 0.44F, 0.06F, 0.86F, 0.84F, 0.86F, true, 0.7F, 0.14F),
            new HeartLobe(0.44F, 0.44F, -0.06F, 0.86F, 0.84F, 0.86F, true, 1.4F, 0.14F),
            new HeartLobe(0.00F, -0.66F, 0.00F, 0.76F, 0.74F, 0.74F, false, 2.1F, 0.13F),
            new HeartLobe(0.00F, 0.78F, 0.00F, 0.56F, 0.48F, 0.56F, false, 2.9F, 0.15F),

            // Outer pulsing pustule clusters studded around the heart
            new HeartLobe(0.68F, 0.05F, 0.36F, 0.46F, 0.46F, 0.46F, true, 0.4F, 0.19F),
            new HeartLobe(-0.68F, -0.04F, -0.34F, 0.46F, 0.46F, 0.46F, true, 1.9F, 0.18F),
            new HeartLobe(0.32F, 0.08F, -0.66F, 0.44F, 0.44F, 0.44F, true, 3.3F, 0.20F),
            new HeartLobe(-0.34F, -0.10F, 0.66F, 0.48F, 0.46F, 0.46F, true, 4.7F, 0.17F),
            new HeartLobe(0.55F, -0.42F, -0.25F, 0.40F, 0.40F, 0.40F, false, 1.1F, 0.16F),
            new HeartLobe(-0.52F, -0.45F, 0.28F, 0.42F, 0.40F, 0.42F, false, 2.6F, 0.16F),
            new HeartLobe(0.24F, 0.64F, 0.48F, 0.38F, 0.38F, 0.38F, true, 3.8F, 0.21F),
            new HeartLobe(-0.26F, 0.62F, -0.46F, 0.38F, 0.38F, 0.38F, true, 5.2F, 0.21F),
            new HeartLobe(0.02F, -0.92F, 0.14F, 0.36F, 0.40F, 0.36F, true, 4.1F, 0.22F),
            new HeartLobe(-0.62F, 0.36F, 0.44F, 0.34F, 0.34F, 0.34F, false, 0.9F, 0.18F),
            new HeartLobe(0.60F, 0.34F, -0.44F, 0.34F, 0.34F, 0.34F, false, 2.3F, 0.18F)
    };

    public AbscessHeartRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.1F;
    }

    @Override
    public ResourceLocation getTextureLocation(AbscessHeartEntity entity) {
        return ScarletPusTextureCache.PUS_BLOB_TEXTURE;
    }

    @Override
    public void render(
            AbscessHeartEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);

        float age = entity.tickCount + partialTick;
        float bob = Mth.sin(age * 0.06F) * 0.08F;

        // Crisp double-thump heartbeat synchronized with Warden heartbeat sound
        float ticksSinceBeat = Math.max(0.0F, age - entity.getLastHeartbeatAge());
        float beatPulse = 0.0F;
        if (ticksSinceBeat < 16.0F) {
            float lub = Mth.sin(Mth.clamp(ticksSinceBeat / 5.0F, 0.0F, 1.0F) * Mth.PI);
            float dub = Mth.sin(Mth.clamp((ticksSinceBeat - 5.5F) / 6.0F, 0.0F, 1.0F) * Mth.PI) * 0.72F;
            beatPulse = Math.max(lub, dub) * (entity.isShielded() ? 0.12F : 0.18F);
        }

        boolean hurtFlash = entity.hurtTime > 0;
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(hurtFlash));

        int brightColor = entity.isShielded() ? 0xFFF2DE78 : 0xFFFFFFFF;
        int shadedColor = entity.isShielded() ? 0xFFCDB965 : 0xFFE2CF78;

        VertexConsumer consumer = bufferSource.getBuffer(
                RenderType.entityCutoutNoCull(ScarletPusTextureCache.PUS_BLOB_TEXTURE));

        poseStack.pushPose();
        poseStack.translate(0.0D, 1.32D + bob, 0.0D);

        float globalScale = 1.0F + beatPulse;
        poseStack.scale(globalScale, globalScale, globalScale);

        PoseStack.Pose pose = poseStack.last();
        for (HeartLobe lobe : LOBES) {
            float localPulse = 1.0F + 0.08F * Mth.sin(age * lobe.speed() + lobe.phase());
            float hx = lobe.sx() * 0.5F * localPulse;
            float hy = lobe.sy() * 0.5F * localPulse;
            float hz = lobe.sz() * 0.5F * localPulse;

            int light = lobe.glowing() ? LightTexture.FULL_BRIGHT : packedLight;
            int color = lobe.glowing() ? brightColor : shadedColor;
            int lobeOverlay = (lobe.glowing() && !hurtFlash) ? OverlayTexture.NO_OVERLAY : overlay;

            emitTexturedBox(
                    pose, consumer,
                    lobe.ox() - hx, lobe.oy() - hy, lobe.oz() - hz,
                    lobe.ox() + hx, lobe.oy() + hy, lobe.oz() + hz,
                    color, lobeOverlay, light
            );
        }

        poseStack.popPose();

        // Render 7 organic pulsing vascular tendrils anchoring the underside of the Heart cleanly into the floor
        renderGroundTendrils(poseStack, consumer, entity, age, bob, beatPulse, packedLight, overlay, hurtFlash);
    }

    private static void renderGroundTendrils(
            PoseStack poseStack,
            VertexConsumer consumer,
            AbscessHeartEntity entity,
            float age,
            float bob,
            float beatPulse,
            int packedLight,
            int overlay,
            boolean hurtFlash
    ) {
        float groundY = -entity.getGroundOffset() - 0.12F;
        float topY = 0.68F + bob;
        if (topY - groundY < 0.25F) {
            return;
        }

        poseStack.pushPose();
        PoseStack.Pose pose = poseStack.last();

        int tendrilCount = 7;
        int segments = 6;
        // Alternate warm fleshy-crimson stalks with glowing yellow pus veins/nodules
        int stalkColor = 0xFFB83238;
        int rootColor = 0xFF8C1E26;
        int noduleColor = entity.isShielded() ? 0xFFF2DE78 : 0xFFFFFFFF;
        int noduleOverlay = hurtFlash ? overlay : OverlayTexture.NO_OVERLAY;

        for (int i = 0; i < tendrilCount; i++) {
            float angle = (Mth.TWO_PI * i / tendrilCount) + 0.35F;
            float cos = Mth.cos(angle);
            float sin = Mth.sin(angle);

            // Top attaches underneath the Heart; bottom splays outward into the ground
            float startR = (i == 0) ? 0.14F : (0.38F + (i % 2) * 0.14F);
            float endR = (i == 0) ? 0.28F : (1.15F + (i % 3) * 0.22F);

            for (int s = 0; s < segments; s++) {
                float t0 = (float) s / segments;
                float t1 = (float) (s + 1) / segments;
                float tm = (t0 + t1) * 0.5F;

                // Gentle organic outward curve + subtle sway synced with heartbeat
                float curve = tm * tm;
                float sway = Mth.sin(age * 0.08F + i * 1.1F + tm * 2.4F) * 0.05F * (1.0F - Math.abs(tm - 0.5F) * 2.0F);
                float r = Mth.lerp(curve, startR, endR) + sway;

                float cx = cos * r;
                float cz = sin * r;
                float yTop = Mth.lerp(t0, topY, groundY);
                float yBot = Mth.lerp(t1, topY, groundY);

                // Slightly thicker near Heart and splayed root foot, slimmer along stalk
                float thickness = (s == segments - 1) ? 0.15F : (0.11F - 0.025F * Mth.sin(tm * Mth.PI));
                thickness *= (1.0F + beatPulse * 0.5F);

                int segColor = (s == segments - 1) ? rootColor : stalkColor;
                emitTexturedBox(
                        pose, consumer,
                        cx - thickness, yBot - 0.03F, cz - thickness,
                        cx + thickness, yTop + 0.03F, cz + thickness,
                        segColor, overlay, packedLight
                );

                // Small glowing pus nodule pulsing along every other segment
                if ((s + i) % 3 == 1) {
                    float nodeHalf = 0.075F * (1.0F + 0.15F * Mth.sin(age * 0.20F + i * 1.7F + s));
                    float ny = (yTop + yBot) * 0.5F;
                    float nx = cx + cos * thickness;
                    float nz = cz + sin * thickness;
                    emitTexturedBox(
                            pose, consumer,
                            nx - nodeHalf, ny - nodeHalf, nz - nodeHalf,
                            nx + nodeHalf, ny + nodeHalf, nz + nodeHalf,
                            noduleColor, noduleOverlay, LightTexture.FULL_BRIGHT
                    );
                }
            }
        }

        poseStack.popPose();
    }

    static void emitTexturedBox(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int color, int overlay, int light
    ) {
        // +Y (top)
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, color, overlay, light);
        // -Y (bottom)
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, color, overlay, light);
        // +Z (south)
        quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, color, overlay, light);
        // -Z (north)
        quad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, color, overlay, light);
        // +X (east)
        quad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, color, overlay, light);
        // -X (west)
        quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, color, overlay, light);
    }

    private static void quad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            int color, int overlay, int light
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(color).setUv(0.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(color).setUv(1.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(color).setUv(1.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(color).setUv(0.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
