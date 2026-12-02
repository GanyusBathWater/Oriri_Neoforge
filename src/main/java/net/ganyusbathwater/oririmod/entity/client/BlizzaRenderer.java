package net.ganyusbathwater.oririmod.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class BlizzaRenderer extends GeoEntityRenderer<BlizzaEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "textures/entity/blizza.png");

    // Vanilla frosted ice texture tinted for the crystalline defensive construct
    private static final ResourceLocation ICE_CONSTRUCT_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/ice.png");

    private static final RenderType ICE_SHELL_LAYER =
            RenderType.entityTranslucent(ICE_CONSTRUCT_TEXTURE);

    private static final RenderType ICE_GLOW_LAYER =
            RenderType.entityTranslucentEmissive(ICE_CONSTRUCT_TEXTURE, false);

    // Precomputed unit hexagon vertices (6 sides)
    private static final int HEX_SIDES = 6;
    private static final float[] HEX_COS = new float[HEX_SIDES];
    private static final float[] HEX_SIN = new float[HEX_SIDES];

    static {
        for (int i = 0; i < HEX_SIDES; i++) {
            double angle = (Math.PI * 2.0 * i) / HEX_SIDES;
            HEX_COS[i] = (float) Math.cos(angle);
            HEX_SIN[i] = (float) Math.sin(angle);
        }
    }

    public BlizzaRenderer(EntityRendererProvider.Context context) {
        super(context, new BlizzaModel());
    }

    @Override
    public ResourceLocation getTextureLocation(BlizzaEntity entity) {
        return TEXTURE;
    }

    @Override
    public void preRender(PoseStack poseStack, BlizzaEntity animatable,
                          software.bernie.geckolib.cache.object.BakedGeoModel model,
                          MultiBufferSource bufferSource,
                          com.mojang.blaze3d.vertex.VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int color) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, color);

        software.bernie.geckolib.cache.object.GeoBone rightHand = this.getGeoModel().getAnimationProcessor().getBone("right_arm_ancor");
        if (rightHand != null) rightHand.setTrackingMatrices(true);
        software.bernie.geckolib.cache.object.GeoBone leftHand = this.getGeoModel().getAnimationProcessor().getBone("left_arm_ancor");
        if (leftHand != null) leftHand.setTrackingMatrices(true);
    }

    @Override
    public void render(BlizzaEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);

        if (entity.isDefeated()) return;

        // ── Faceted Translucent Ice Crystal Cocoon (Last Breath + Ice Armor) ──
        float constructProgress = entity.getIceConstructProgress(partialTick);
        if (constructProgress > 0.01f) {
            renderIceCrystalCocoon(entity, partialTick, constructProgress, poseStack, bufferSource, packedLight);
        }

        // ── Twin Orbiting WATER Emitter Portals + Vertical Frost Pillars during Last Breath ──
        if (entity.isLastBreathActive()) {
            float time = entity.tickCount + partialTick;
            float orbitAngle = (float) Math.toRadians(time * 3.2f);
            for (int arm = 0; arm < 2; arm++) {
                float a = orbitAngle + arm * (float) Math.PI;
                float ox = Mth.cos(a) * 1.55f;
                float oz = Mth.sin(a) * 1.55f;
                net.minecraft.world.phys.Vec3 portalPos = new net.minecraft.world.phys.Vec3(ox, 0.75, oz);
                net.minecraft.world.phys.Vec3 normal = new net.minecraft.world.phys.Vec3(Mth.cos(a), 0.0, Mth.sin(a));
                net.ganyusbathwater.oririmod.client.render.BossMagicCircleRenderer.renderCircle(
                        poseStack, bufferSource, portalPos, normal,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                        0.82f, 20.0f + (time % 200.0f), 400, 12);
            }
            renderLastBreathPillars(time, poseStack, bufferSource);
        }

        // ── Phase 2 Orbiting Ice Crystal Halo ──
        if (entity.isPhase2() && !entity.isLastBreathActive()) {
            renderPhase2CrystalHalo(entity, partialTick, poseStack, bufferSource, packedLight);
        }

        // ── Melee Frost-Slash Crescent ──
        int attackType = entity.getAttackType();
        if (attackType == BlizzaEntity.ATTACK_MELEE) {
            renderMeleeSlashArc(entity, partialTick, poseStack, bufferSource);
        }
        boolean magicActive = (attackType == BlizzaEntity.ATTACK_ICICLE
                || attackType == BlizzaEntity.ATTACK_STORM
                || attackType == BlizzaEntity.ATTACK_WAVE_CONE
                || attackType == BlizzaEntity.ATTACK_WAVE_RING
                || attackType == BlizzaEntity.ATTACK_FROST_NOVA
                || attackType == BlizzaEntity.ATTACK_LAST_BREATH
                || entity.isCasting()
                || entity.isNovaCharging()
                || entity.isLastBreathActive());
        boolean armorOrPhase2 = entity.hasIceArmor() || entity.isPhase2() || entity.isLastBreathActive();

        if ((magicActive || armorOrPhase2) && entity.lastParticleRenderTick != entity.tickCount) {
            entity.lastParticleRenderTick = entity.tickCount;
            if (magicActive) {
                spawnHandParticles(entity);
                spawnAuraParticles(entity);
            }
            if (entity.hasIceArmor() || entity.isLastBreathActive()) {
                spawnIceArmorParticles(entity);
            } else if (entity.isPhase2() && entity.tickCount % 3 == 0) {
                spawnAuraParticles(entity);
            }
        }
    }

    // ── Faceted Ice Crystal Cocoon Rendering ──────────────────────────────────

    private void renderIceCrystalCocoon(BlizzaEntity entity, float partialTick, float progress,
                                        PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        boolean lastBreath = entity.isLastBreathActive();
        float time = entity.tickCount + partialTick;

        // Smooth cubic ease-out so the crystal erupts crisply upward from the ground
        float inv = 1.0f - progress;
        float eased = 1.0f - inv * inv * inv;
        float pulse = 0.5f + 0.5f * Mth.sin(time * (lastBreath ? 0.22f : 0.14f));

        poseStack.pushPose();
        // Slight slow rotation during Last Breath to evoke an active crystalline fortress
        if (lastBreath) {
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 0.65f));
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(15.0f));
        }

        float scaleXZ = 0.82f + 0.18f * eased;
        float scaleY  = Math.max(0.05f, eased);
        poseStack.scale(scaleXZ, scaleY, scaleXZ);

        // Main cocoon tier geometry (Blizza is 0.8 wide x 2.5 tall — cleanly visible inside!)
        float y0 = 0.0f,  r0 = 1.04f; // Ground anchor
        float y1 = 0.55f, r1 = 1.28f; // Lower crystalline shoulder
        float y2 = 2.32f, r2 = 1.10f; // Upper torso crown ring
        float y3 = 3.35f;             // Sharp pointed spire apex

        float shellAlpha = (lastBreath ? 0.52f : 0.42f) * eased;
        float tintR = lastBreath ? 0.58f : 0.62f;
        float tintG = lastBreath ? 0.92f : 0.88f;
        float tintB = 1.00f;
        int light = lastBreath ? LightTexture.FULL_BRIGHT : Math.max(packedLight, LightTexture.pack(10, 12));

        // 1. Primary translucent frosted ice shell
        VertexConsumer shellVc = bufferSource.getBuffer(ICE_SHELL_LAYER);
        drawHexCocoonMesh(shellVc, poseStack.last(), y0, r0, y1, r1, y2, r2, y3,
                tintR, tintG, tintB, shellAlpha, light);

        // 2. Three angled secondary crystal buttresses around the base
        drawBaseButtresses(shellVc, poseStack, tintR * 0.92f, tintG * 0.96f, tintB,
                Math.min(0.68f, shellAlpha + 0.12f), light);

        // 3. Subtle emissive crystalline sheen during Last Breath (signals full invulnerability)
        if (lastBreath) {
            poseStack.pushPose();
            poseStack.scale(1.025f, 1.015f, 1.025f);
            VertexConsumer glowVc = bufferSource.getBuffer(ICE_GLOW_LAYER);
            float glowAlpha = (0.14f + 0.10f * pulse) * eased;
            drawHexCocoonMesh(glowVc, poseStack.last(), y0, r0, y1, r1, y2, r2, y3,
                    0.50f, 0.95f, 1.0f, glowAlpha, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        }

        // 4. Crisp glowing facet ridge lines so every hexagonal edge pops visually
        VertexConsumer lineVc = bufferSource.getBuffer(RenderType.lines());
        float edgeAlpha = (lastBreath ? (0.75f + 0.25f * pulse) : 0.55f) * eased;
        drawHexCocoonEdges(lineVc, poseStack.last(), y0, r0, y1, r1, y2, r2, y3,
                0.78f, 0.97f, 1.0f, edgeAlpha);

        poseStack.popPose();
    }

    private static void drawHexCocoonMesh(VertexConsumer vc, PoseStack.Pose pose,
                                          float y0, float r0, float y1, float r1,
                                          float y2, float r2, float y3,
                                          float r, float g, float b, float a, int light) {
        Matrix4f m = pose.pose();
        int overlay = OverlayTexture.NO_OVERLAY;

        for (int i = 0; i < HEX_SIDES; i++) {
            int next = (i + 1) % HEX_SIDES;
            float c0 = HEX_COS[i],    s0 = HEX_SIN[i];
            float c1 = HEX_COS[next], s1 = HEX_SIN[next];

            // Subtle per-facet directional shading so each crystal face reads cleanly
            float shade = (i % 2 == 0) ? 1.0f : 0.86f;
            float fr = Math.min(1.0f, r * shade);
            float fg = Math.min(1.0f, g * shade);
            float fb = Math.min(1.0f, b * shade);

            float nx = (c0 + c1) * 0.5f;
            float nz = (s0 + s1) * 0.5f;

            // Lower flared base skirt (y0 -> y1)
            addFacetQuad(vc, m, pose,
                    c0 * r0, y0, s0 * r0,
                    c1 * r0, y0, s1 * r0,
                    c1 * r1, y1, s1 * r1,
                    c0 * r1, y1, s0 * r1,
                    0f, 0f, 1f, 0.35f,
                    fr * 0.92f, fg * 0.95f, fb, Math.min(1.0f, a + 0.08f), overlay, light, nx, -0.25f, nz);

            // Tall central hexagonal crystal body (y1 -> y2)
            addFacetQuad(vc, m, pose,
                    c0 * r1, y1, s0 * r1,
                    c1 * r1, y1, s1 * r1,
                    c1 * r2, y2, s1 * r2,
                    c0 * r2, y2, s0 * r2,
                    0f, 0f, 1f, 1.0f,
                    fr, fg, fb, a, overlay, light, nx, 0.1f, nz);

            // Pointed crystalline crown spire (y2 -> apex y3)
            addFacetQuad(vc, m, pose,
                    c0 * r2, y2, s0 * r2,
                    c1 * r2, y2, s1 * r2,
                    0f,      y3, 0f,
                    0f,      y3, 0f,
                    0f, 0f, 1f, 0.7f,
                    Math.min(1.0f, fr * 1.08f), Math.min(1.0f, fg * 1.05f), fb, Math.min(1.0f, a + 0.06f),
                    overlay, light, nx, 0.65f, nz);
        }
    }

    private static void drawBaseButtresses(VertexConsumer vc, PoseStack poseStack,
                                           float r, float g, float b, float a, int light) {
        int overlay = OverlayTexture.NO_OVERLAY;
        for (int k = 0; k < 3; k++) {
            float angleDeg = k * 120.0f + 30.0f;
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(angleDeg));
            poseStack.translate(1.08f, 0.0f, 0.0f);
            poseStack.mulPose(Axis.ZP.rotationDegrees(-18.0f)); // Lean slightly outward like an erupting shard

            PoseStack.Pose pose = poseStack.last();
            Matrix4f m = pose.pose();
            float br = 0.34f;
            float midY = 0.85f;
            float tipY = 1.45f;

            // 4-sided crystal shard
            float[] cx = { br, 0f, -br, 0f };
            float[] cz = { 0f, br, 0f, -br };
            for (int f = 0; f < 4; f++) {
                int fn = (f + 1) % 4;
                float shade = (f % 2 == 0) ? 1.0f : 0.85f;
                float nx = (cx[f] + cx[fn]) * 1.5f;
                float nz = (cz[f] + cz[fn]) * 1.5f;

                addFacetQuad(vc, m, pose,
                        cx[f],  0f,   cz[f],
                        cx[fn], 0f,   cz[fn],
                        cx[fn] * 0.78f, midY, cz[fn] * 0.78f,
                        cx[f]  * 0.78f, midY, cz[f]  * 0.78f,
                        0f, 0f, 0.5f, 0.6f,
                        r * shade, g * shade, b, a, overlay, light, nx, 0.15f, nz);

                addFacetQuad(vc, m, pose,
                        cx[f]  * 0.78f, midY, cz[f]  * 0.78f,
                        cx[fn] * 0.78f, midY, cz[fn] * 0.78f,
                        0f, tipY, 0f,
                        0f, tipY, 0f,
                        0f, 0f, 0.5f, 0.5f,
                        Math.min(1.0f, r * 1.08f), Math.min(1.0f, g * 1.05f), b, a,
                        overlay, light, nx, 0.6f, nz);
            }
            poseStack.popPose();
        }
    }

    private static void drawHexCocoonEdges(VertexConsumer vc, PoseStack.Pose pose,
                                           float y0, float r0, float y1, float r1,
                                           float y2, float r2, float y3,
                                           float r, float g, float b, float a) {
        Matrix4f m = pose.pose();
        for (int i = 0; i < HEX_SIDES; i++) {
            int next = (i + 1) % HEX_SIDES;
            float c0 = HEX_COS[i],    s0 = HEX_SIN[i];
            float c1 = HEX_COS[next], s1 = HEX_SIN[next];

            // Vertical crystal ribs from ground -> shoulder -> crown -> apex
            addEdgeLine(vc, m, pose, c0 * r0, y0, s0 * r0, c0 * r1, y1, s0 * r1, r, g, b, a);
            addEdgeLine(vc, m, pose, c0 * r1, y1, s0 * r1, c0 * r2, y2, s0 * r2, r, g, b, a);
            addEdgeLine(vc, m, pose, c0 * r2, y2, s0 * r2, 0f,      y3, 0f,      r, g, b, a);

            // Horizontal faceted ring edges at shoulder & crown
            addEdgeLine(vc, m, pose, c0 * r1, y1, s0 * r1, c1 * r1, y1, s1 * r1, r, g, b, a * 0.85f);
            addEdgeLine(vc, m, pose, c0 * r2, y2, s0 * r2, c1 * r2, y2, s1 * r2, r, g, b, a * 0.90f);
        }
    }

    private static void addFacetQuad(VertexConsumer vc, Matrix4f m, PoseStack.Pose pose,
                                     float x0, float y0, float z0,
                                     float x1, float y1, float z1,
                                     float x2, float y2, float z2,
                                     float x3, float y3, float z3,
                                     float u0, float v0, float u1, float v1,
                                     float r, float g, float b, float a,
                                     int overlay, int light,
                                     float nx, float ny, float nz) {
        float nLen = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen > 1e-5f) { nx /= nLen; ny /= nLen; nz /= nLen; }
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void addEdgeLine(VertexConsumer vc, Matrix4f m, PoseStack.Pose pose,
                                    float x1, float y1, float z1,
                                    float x2, float y2, float z2,
                                    float r, float g, float b, float a) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5f ? dx / len : 0f;
        float ny = len > 1e-5f ? dy / len : 1f;
        float nz = len > 1e-5f ? dz / len : 0f;
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
    }

    // ── Particle Effects ──────────────────────────────────────────────────────

    private void spawnIceArmorParticles(BlizzaEntity entity) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        double angle = (entity.tickCount * 0.45) % (Math.PI * 2.0);
        for (int i = 0; i < 3; i++) {
            double a = angle + (i * Math.PI * 2.0 / 3.0);
            double x = entity.getX() + Math.cos(a) * 1.25;
            double z = entity.getZ() + Math.sin(a) * 1.25;
            double y = entity.getY() + 0.5 + ((entity.tickCount + i * 7) % 18) * 0.12;
            level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0, 0.02, 0);
            level.addParticle(ParticleTypes.GLOW, x, y, z, 0, 0.01, 0);
        }
    }

    private void spawnHandParticles(BlizzaEntity entity) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;

        net.minecraft.world.phys.Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

        software.bernie.geckolib.cache.object.GeoBone rightHand = this.getGeoModel().getAnimationProcessor().getBone("right_arm_ancor");
        if (rightHand != null) {
            org.joml.Vector3d pos = rightHand.getWorldPosition();
            spawnSnowflakes(camPos.x + pos.x(), camPos.y + pos.y(), camPos.z + pos.z(), entity);
        }

        software.bernie.geckolib.cache.object.GeoBone leftHand = this.getGeoModel().getAnimationProcessor().getBone("left_arm_ancor");
        if (leftHand != null) {
            org.joml.Vector3d pos = leftHand.getWorldPosition();
            spawnSnowflakes(camPos.x + pos.x(), camPos.y + pos.y(), camPos.z + pos.z(), entity);
        }
    }

    private void spawnSnowflakes(double x, double y, double z, BlizzaEntity entity) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;

        RandomSource rng = entity.getRandom();
        for (int i = 0; i < 3; i++) {
            double vx = (rng.nextDouble() - 0.5) * 0.2;
            double vy = rng.nextDouble() * 0.1;
            double vz = (rng.nextDouble() - 0.5) * 0.2;
            level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, vx, vy, vz);
        }
    }

    private void spawnAuraParticles(BlizzaEntity entity) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;

        RandomSource rng = entity.getRandom();
        for (int i = 0; i < 2; i++) {
            double ox = (rng.nextDouble() - 0.5) * 2.0;
            double oy = rng.nextDouble() * 2.5;
            double oz = (rng.nextDouble() - 0.5) * 2.0;

            double vx = (rng.nextDouble() - 0.5) * 0.05;
            double vy = 0.05 + rng.nextDouble() * 0.05;
            double vz = (rng.nextDouble() - 0.5) * 0.05;

            level.addParticle(ParticleTypes.GLOW, entity.getX() + ox, entity.getY() + oy, entity.getZ() + oz, vx, vy, vz);
        }
    }

    private void renderPhase2CrystalHalo(BlizzaEntity entity, float partialTick,
                                         PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float time = entity.tickCount + partialTick;
        VertexConsumer vc = bufferSource.getBuffer(ICE_GLOW_LAYER);
        int overlay = OverlayTexture.NO_OVERLAY;
        int fullLight = LightTexture.FULL_BRIGHT;

        for (int i = 0; i < 5; i++) {
            float a = (float) (time * 0.055f + (Math.PI * 2.0 * i) / 5.0);
            float ox = Mth.cos(a) * 1.15f;
            float oz = Mth.sin(a) * 1.15f;
            float oy = 1.48f + 0.14f * Mth.sin(time * 0.10f + i * 1.3f);

            poseStack.pushPose();
            poseStack.translate(ox, oy, oz);
            poseStack.mulPose(Axis.YP.rotation(-a + time * 0.08f));
            poseStack.mulPose(Axis.XP.rotationDegrees(18.0f));

            PoseStack.Pose pose = poseStack.last();
            Matrix4f m = pose.pose();
            float r = 0.085f;
            float h = 0.24f;
            float[] cx = { r, 0f, -r, 0f };
            float[] cz = { 0f, r, 0f, -r };
            for (int f = 0; f < 4; f++) {
                int fn = (f + 1) % 4;
                float shade = (f % 2 == 0) ? 1.0f : 0.85f;
                addFacetQuad(vc, m, pose,
                        cx[f], 0f, cz[f], cx[fn], 0f, cz[fn],
                        0f, h, 0f, 0f, h, 0f,
                        0f, 0f, 0.5f, 0.5f,
                        0.45f * shade, 0.88f * shade, 1.0f, 0.62f,
                        overlay, fullLight, cx[f], 0.4f, cz[f]);
                addFacetQuad(vc, m, pose,
                        cx[fn], 0f, cz[fn], cx[f], 0f, cz[f],
                        0f, -h * 0.65f, 0f, 0f, -h * 0.65f, 0f,
                        0f, 0f, 0.5f, 0.5f,
                        0.30f * shade, 0.72f * shade, 0.98f, 0.55f,
                        overlay, fullLight, cx[f], -0.4f, cz[f]);
            }
            poseStack.popPose();
        }
    }

    private void renderMeleeSlashArc(BlizzaEntity entity, float partialTick,
                                     PoseStack poseStack, MultiBufferSource bufferSource) {
        float time = entity.tickCount + partialTick;
        float bodyYawRad = (float) Math.toRadians(-entity.getYRot());
        VertexConsumer vc = bufferSource.getBuffer(net.ganyusbathwater.oririmod.client.render.ModRenderTypes.getAdditiveFlare());

        poseStack.pushPose();
        poseStack.translate(0.0, 1.25, 0.0);
        poseStack.mulPose(Axis.YP.rotation(bodyYawRad));
        poseStack.mulPose(Axis.ZP.rotationDegrees(14.0f * Mth.sin(time * 0.35f)));

        Matrix4f m = poseStack.last().pose();
        int segs = 8;
        float arcSpan = 2.05f;
        float startA = -arcSpan * 0.5f + 0.5f * (float) Math.PI;
        for (int s = 0; s < segs; s++) {
            float f0 = (float) s / segs;
            float f1 = (float) (s + 1) / segs;
            float a0 = startA + f0 * arcSpan;
            float a1 = startA + f1 * arcSpan;

            float w0 = 0.24f * Mth.sin(f0 * (float) Math.PI);
            float w1 = 0.24f * Mth.sin(f1 * (float) Math.PI);
            float rIn0 = 1.15f - w0 * 0.4f, rOut0 = 1.15f + w0;
            float rIn1 = 1.15f - w1 * 0.4f, rOut1 = 1.15f + w1;

            float alpha = 0.72f * (0.4f + 0.6f * Mth.sin((f0 + f1) * 0.5f * (float) Math.PI));
            vc.addVertex(m, Mth.cos(a0) * rIn0,  0f, Mth.sin(a0) * rIn0).setColor(0.55f, 0.92f, 1.0f, alpha * 0.45f);
            vc.addVertex(m, Mth.cos(a0) * rOut0, 0f, Mth.sin(a0) * rOut0).setColor(0.88f, 0.98f, 1.0f, alpha);
            vc.addVertex(m, Mth.cos(a1) * rOut1, 0f, Mth.sin(a1) * rOut1).setColor(0.88f, 0.98f, 1.0f, alpha);
            vc.addVertex(m, Mth.cos(a1) * rIn1,  0f, Mth.sin(a1) * rIn1).setColor(0.55f, 0.92f, 1.0f, alpha * 0.45f);
        }
        poseStack.popPose();
    }

    private void renderLastBreathPillars(float time, PoseStack poseStack, MultiBufferSource bufferSource) {
        VertexConsumer vc = bufferSource.getBuffer(net.ganyusbathwater.oririmod.client.render.ModRenderTypes.getAdditiveFlare());
        Matrix4f m = poseStack.last().pose();
        for (int i = 0; i < 4; i++) {
            float a = -time * 0.032f + i * (float) (Math.PI * 0.5);
            float px = Mth.cos(a) * 1.78f;
            float pz = Mth.sin(a) * 1.78f;
            float tx = -Mth.sin(a) * 0.08f;
            float tz =  Mth.cos(a) * 0.08f;
            float h = 3.6f + 0.35f * Mth.sin(time * 0.12f + i);

            vc.addVertex(m, px - tx, 0.05f, pz - tz).setColor(0.45f, 0.88f, 1.0f, 0.55f);
            vc.addVertex(m, px + tx, 0.05f, pz + tz).setColor(0.45f, 0.88f, 1.0f, 0.55f);
            vc.addVertex(m, px + tx * 0.25f, h, pz + tz * 0.25f).setColor(0.88f, 0.98f, 1.0f, 0.05f);
            vc.addVertex(m, px - tx * 0.25f, h, pz - tz * 0.25f).setColor(0.88f, 0.98f, 1.0f, 0.05f);
        }
    }
}
