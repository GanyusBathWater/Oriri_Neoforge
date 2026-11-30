package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Shader-compatible 3D hybrid procedural elemental magic circle renderer.
 *
 * <p>Combines each element's crisp pixel-art rune texture ({@code *_ground.png}) at full clarity
 * with razor-thin, self-etching 3D procedural light geometry ({@link RenderType#lightning()})
 * that frames the texture in depth — zero overlapping duplicate medallions, unobstructed middle
 * motifs, delicate bloom-friendly ribbons, and 100% Iris/Oculus shaderpack compatibility.</p>
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class BossMagicCircleRenderer {

    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final float PI     = (float) Math.PI;
    private static final double MAX_RENDER_DIST_SQ     = 84.0 * 84.0;
    private static final double SKY_GATE_RENDER_DIST_SQ = 520.0 * 520.0;

    private BossMagicCircleRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        long gameTime = level.getGameTime();
        BossMagicCircleClientState.cleanExpired(gameTime);

        List<BossMagicCircleClientState.ActiveCircle> circles = BossMagicCircleClientState.getActiveCircles();
        var chargingCircles = BossMagicCircleClientState.getChargingCircles();
        if (circles.isEmpty() && chargingCircles.isEmpty()) return;

        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(mc.isPaused());
        PoseStack poseStack = event.getPoseStack();
        Vec3 camPos = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        for (BossMagicCircleClientState.ActiveCircle c : circles) {
            double maxDistSq = (c.mode == ElementalMagicCircleType.Mode.SKY_GATE)
                    ? SKY_GATE_RENDER_DIST_SQ : MAX_RENDER_DIST_SQ;
            if (c.center.distanceToSqr(camPos) > maxDistSq) continue;
            float elapsed = (gameTime - c.startTick) + pt;
            if (elapsed < 0f || elapsed >= c.durationTicks) continue;

            renderCircle(poseStack, buffers, c.center, c.normal, c.element, c.mode,
                    c.radius, elapsed, c.durationTicks, c.buildTicks);
        }

        for (BossMagicCircleClientState.ChargingCircle cc : chargingCircles) {
            if (cc.center.distanceToSqr(camPos) > MAX_RENDER_DIST_SQ) continue;
            float elapsed = Math.max(0f, (gameTime - cc.startTick) + pt);
            // Very large duration so charging circles stay active cleanly until released
            renderCircle(poseStack, buffers, cc.center, cc.normal, cc.element, cc.mode,
                    cc.radius, elapsed, 100000, 12);
        }

        poseStack.popPose();
    }

    /**
     * Public entry point so entity renderers (e.g. Blizza's orbiting Last Breath vortex portals)
     * can also draw live procedural elemental portals directly in their pose space.
     */
    public static void renderCircle(PoseStack poseStack, MultiBufferSource buffers,
                                    Vec3 center, Vec3 normal,
                                    ElementalMagicCircleType el, ElementalMagicCircleType.Mode mode,
                                    float radius, float elapsedTicks, int durationTicks, int buildTicks) {
        Vec3 n = normal.lengthSqr() > 1e-6 ? normal.normalize() : new Vec3(0, 1, 0);
        Vec3 upRef = Math.abs(n.y) > 0.94 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
        Vec3 u = upRef.cross(n).normalize();
        Vec3 v = n.cross(u).normalize();

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        float lifeProgress = Mth.clamp(elapsedTicks / Math.max(1f, durationTicks), 0f, 1f);

        // Shockwave mode: fast expanding glowing elemental ring
        if (mode == ElementalMagicCircleType.Mode.SHOCKWAVE_RING) {
            renderShockwaveRing(buffers.getBuffer(RenderType.lightning()), mat, center, u, v, n, el, radius, lifeProgress, elapsedTicks);
            return;
        }

        // Aiming reticle mode: hollow outer ring ONLY — completely unobstructed crosshair sightline!
        if (mode == ElementalMagicCircleType.Mode.AIM_RING) {
            renderAimRing(buffers.getBuffer(RenderType.lightning()), mat, center, u, v, n, el, radius, elapsedTicks, buildTicks);
            return;
        }

        // Lifecycle phases:
        //   buildT    [0..1] during first buildTicks
        //   dissolveT [0..1] during final 18% of duration
        float buildT = Mth.clamp(elapsedTicks / Math.max(1f, buildTicks), 0f, 1f);
        float dissolveStart = Math.max(0.75f, 1.0f - Math.min(10f, durationTicks * 0.22f) / Math.max(1f, durationTicks));
        float dissolveT = lifeProgress > dissolveStart
                ? Mth.clamp((lifeProgress - dissolveStart) / Math.max(0.01f, 1.0f - dissolveStart), 0f, 1f)
                : 0f;

        float fadeAlpha = 1.0f - dissolveT * dissolveT;
        if (fadeAlpha <= 0.01f) return;

        float outerSpin =  elapsedTicks * 0.026f;
        float texSpin   = -elapsedTicks * 0.020f;
        float polySpin  =  elapsedTicks * 0.016f;

        // 1. Crisp elemental pixel-art rune disc (owns the intricate script, medallions, and central emblem!)
        float runeInfuseT = Mth.clamp((buildT - 0.32f) / 0.52f, 0f, 1f);
        if (runeInfuseT > 0.01f) {
            float easedRune = easeOutCubic(runeInfuseT);
            float runeScale = radius * (0.76f + 0.21f * easedRune) * (1.0f - 0.14f * dissolveT);
            float runeAlpha = 0.78f * easedRune * fadeAlpha;
            // Use pure additive blending for SKY_GATE so dark pixels never tint clouds/sky or write depth!
            RenderType runeLayer = (mode == ElementalMagicCircleType.Mode.SKY_GATE)
                    ? ModRenderTypes.getAdditiveBeam(el.runeTexture)
                    : RenderType.entityTranslucentEmissive(el.runeTexture, false);
            drawRuneTextureDisc(buffers.getBuffer(runeLayer),
                    mat, pose, center, u, v, n, -0.025f, runeScale, texSpin,
                    1.0f, 1.0f, 1.0f, runeAlpha);
        }

        // 2. Razor-thin self-building 3D procedural light frame (RenderType.lightning -> refined shader bloom!)
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());

        float pR = el.primaryR(),   pG = el.primaryG(),   pB = el.primaryB();
        float sR = el.secondaryR(), sG = el.secondaryG(), sB = el.secondaryB();
        float cR = el.coreR(),      cG = el.coreG(),      cB = el.coreB();

        // Delicate ribbon width for ground/portal circles, uncapped up to 1.35 blocks for colossal SKY_GATE circles!
        float maxW = (mode == ElementalMagicCircleType.Mode.SKY_GATE) ? 1.35f : 0.048f;
        float baseW = Mth.clamp(radius * 0.0115f, 0.013f, maxW);

        // ── Stage A: Outer twin-spark etched halo (or 8 drifting arc fragments during dissolve!) ──
        if (dissolveT <= 0.001f) {
            float arcT = easeOutCubic(Mth.clamp(buildT / 0.45f, 0f, 1f));
            float sweep = PI * arcT;

            // Sleek outer rim (r = 1.00) with blazing thin inner filament core
            drawTwinSweepingRing(vc, mat, center, u, v, n, 0.015f, radius * 1.00f, baseW * 1.05f,
                    outerSpin, sweep, arcT < 0.99f, pR, pG, pB, cR, cG, cB, 0.80f * fadeAlpha);
            drawTwinSweepingRing(vc, mat, center, u, v, n, 0.022f, radius * 1.00f, baseW * 0.38f,
                    outerSpin, sweep, false, cR, cG, cB, cR, cG, cB, 0.65f * fadeAlpha);

            // Element-specific outer rim accents (thorns for Darkness, halo rays for Light, delicate dashes for others)
            float tickT = Mth.clamp((buildT - 0.18f) / 0.40f, 0f, 1f);
            if (tickT > 0.01f) {
                int tickCount = (el == ElementalMagicCircleType.DARKNESS) ? 16 : 24;
                int visibleTicks = Math.max(1, (int) (tickCount * tickT));
                for (int i = 0; i < visibleTicks; i++) {
                    float a = outerSpin + (TWO_PI * i) / tickCount;
                    if (el == ElementalMagicCircleType.DARKNESS) {
                        float aTip = a + 0.13f;
                        drawSegment(vc, mat, center, u, v, n, 0.02f,
                                Mth.cos(a) * radius * 0.99f, Mth.sin(a) * radius * 0.99f,
                                Mth.cos(aTip) * radius * 1.10f, Mth.sin(aTip) * radius * 1.10f,
                                baseW * 0.80f, pR, pG, pB, 0.78f * fadeAlpha);
                    } else if (el == ElementalMagicCircleType.LIGHT && (i % 2 == 0)) {
                        drawSegment(vc, mat, center, u, v, n, 0.02f,
                                Mth.cos(a) * radius * 1.01f, Mth.sin(a) * radius * 1.01f,
                                Mth.cos(a) * radius * 1.11f, Mth.sin(a) * radius * 1.11f,
                                baseW * 0.72f, cR, cG, cB, 0.72f * fadeAlpha);
                    } else if (i % 2 == 0) {
                        float a2 = a + 0.08f;
                        float rOut = radius * 1.045f;
                        drawSegment(vc, mat, center, u, v, n, 0.02f,
                                Mth.cos(a) * rOut, Mth.sin(a) * rOut,
                                Mth.cos(a2) * rOut, Mth.sin(a2) * rOut,
                                baseW * 0.55f, sR, sG, sB, 0.48f * fadeAlpha);
                    }
                }
            }
        } else {
            // Fragmented outro dissolve: outer ring splits into 8 spinning outward-drifting arc shards
            int shards = 8;
            float shardExpand = radius * (1.00f + 0.34f * easeOutCubic(dissolveT));
            float shardSpan = (TWO_PI / shards) * (0.70f - 0.35f * dissolveT);
            for (int i = 0; i < shards; i++) {
                float a0 = outerSpin + dissolveT * 0.75f + (TWO_PI * i) / shards;
                drawArcStrip(vc, mat, center, u, v, n, dissolveT * 0.16f, shardExpand, baseW * 0.95f,
                        a0, a0 + shardSpan, 4, pR, pG, pB, cR, cG, cB, 0.82f * fadeAlpha);
            }
        }

        // ── Stage B: Crisp hollow-center signature elemental polygon + converging vertex sparks ──
        // Sketches brightly during build-in, then softens gently to a delicate shimmer once the
        // pixel-art rune disc ignites so the resting circle stays ultra-clean!
        float geomT = Mth.clamp((buildT - 0.16f) / 0.58f, 0f, 1f);
        float polyScale = radius * (1.0f - 0.50f * dissolveT * dissolveT);
        if (geomT > 0.01f && polyScale > 0.05f) {
            float settleFade = 1.0f - 0.72f * easeOutCubic(runeInfuseT);
            float geomAlpha = fadeAlpha * settleFade * (0.90f + 0.10f * Mth.sin(elapsedTicks * 0.22f));
            switch (el) {
                case WATER    -> drawWaterFrame(vc, mat, center, u, v, n, polyScale, baseW, polySpin, geomT, pR, pG, pB, sR, sG, sB, cR, cG, cB, geomAlpha);
                case NATURE   -> drawNatureFrame(vc, mat, center, u, v, n, polyScale, baseW, polySpin, geomT, pR, pG, pB, sR, sG, sB, cR, cG, cB, geomAlpha);
                case LIGHT    -> drawLightFrame(vc, mat, center, u, v, n, polyScale, baseW, polySpin, geomT, pR, pG, pB, sR, sG, sB, cR, cG, cB, geomAlpha);
                case DARKNESS -> drawDarknessFrame(vc, mat, center, u, v, n, polyScale, baseW, polySpin, geomT, pR, pG, pB, sR, sG, sB, cR, cG, cB, geomAlpha);
                case FIRE     -> drawFireFrame(vc, mat, center, u, v, n, polyScale, baseW, polySpin, geomT, elapsedTicks, pR, pG, pB, sR, sG, sB, cR, cG, cB, geomAlpha);
                case EARTH    -> drawEarthFrame(vc, mat, center, u, v, n, polyScale, baseW, polySpin, geomT, pR, pG, pB, sR, sG, sB, cR, cG, cB, geomAlpha);
            }
            // Keep the orbiting vertex diamond sparks bright even after the sketch lines soften
            int sparkCount = switch (el) {
                case WATER, NATURE -> 4;
                case DARKNESS      -> 5;
                default            -> 6;
            };
            float sparkRatio = (el == ElementalMagicCircleType.NATURE) ? 0.96f
                    : (el == ElementalMagicCircleType.WATER ? 0.92f : 0.89f);
            drawConvergingVertexSparks(vc, mat, center, u, v, n, polyScale, baseW, polySpin,
                    sparkCount, sparkRatio, geomT, cR, cG, cB, fadeAlpha * 0.92f);
        }

        // ── Stage C: 3D Floating Outer Aperture Brackets for PORTAL_GATE & SKY_GATE ──
        // Positioned OUTSIDE the middle motif (r = 1.09) so Earth's hexagons & Water's petals stay 100% unobstructed!
        if (mode == ElementalMagicCircleType.Mode.PORTAL_GATE || mode == ElementalMagicCircleType.Mode.SKY_GATE) {
            float gateT = easeOutCubic(Mth.clamp((buildT - 0.22f) / 0.55f, 0f, 1f));
            if (gateT > 0.01f) {
                float depthOff = (mode == ElementalMagicCircleType.Mode.SKY_GATE)
                        ? -Math.min(1.0f, radius * 0.15f) * gateT
                        :  Math.min(0.36f, radius * 0.20f) * gateT;
                float frontRad = radius * 1.08f * (0.85f + 0.15f * gateT);
                float bracketSpin = -outerSpin * 1.35f;

                // 3 sleek counter-rotating hovering outer bracket arcs (classic 3D summoning gate feel)
                int brackets = 3;
                float span = (TWO_PI / brackets) * 0.56f;
                for (int i = 0; i < brackets; i++) {
                    float a0 = bracketSpin + (TWO_PI * i) / brackets;
                    drawArcStrip(vc, mat, center, u, v, n, depthOff, frontRad, baseW * 0.72f,
                            a0, a0 + span, 8, sR, sG, sB, cR, cG, cB, 0.68f * fadeAlpha);
                    // Tiny bright diamond spark anchoring each bracket tip
                    drawDiamondFlare(vc, mat, center, u, v, n, depthOff,
                            Mth.cos(a0) * frontRad, Mth.sin(a0) * frontRad,
                            baseW * 2.5f, cR, cG, cB, 0.85f * fadeAlpha);
                    drawDiamondFlare(vc, mat, center, u, v, n, depthOff,
                            Mth.cos(a0 + span) * frontRad, Mth.sin(a0 + span) * frontRad,
                            baseW * 2.5f, cR, cG, cB, 0.85f * fadeAlpha);
                }

                // Subtle thin inner-core depth ring framing ONLY the center emblem (r = 0.36)
                drawArcStrip(vc, mat, center, u, v, n, depthOff * 0.55f, radius * 0.36f * gateT, baseW * 0.45f,
                        outerSpin * 1.2f, outerSpin * 1.2f + TWO_PI, 20,
                        sR, sG, sB, cR, cG, cB, 0.32f * fadeAlpha);

                // Colossal SKY_GATE light-shaft ribbons descending toward the arena
                if (mode == ElementalMagicCircleType.Mode.SKY_GATE && radius >= 5.0f) {
                    float shaftLen = Math.min(28.0f, radius * 2.2f) * gateT;
                    float shaftW = Mth.clamp(radius * 0.025f, 0.08f, 0.45f);
                    float shaftAlpha = 0.24f * gateT * fadeAlpha;
                    for (int k = 0; k < 4; k++) {
                        float a = outerSpin * 0.6f + (TWO_PI * k) / 4f;
                        Vec3 rim = center.add(u.scale(Mth.cos(a) * radius * 0.42f))
                                .add(v.scale(Mth.sin(a) * radius * 0.42f));
                        Vec3 tip = rim.add(n.scale(shaftLen));
                        Vec3 side = u.scale(-Mth.sin(a) * shaftW).add(v.scale(Mth.cos(a) * shaftW));
                        // Vertical translucent additive shaft ribbon (double-sided)
                        vc.addVertex(mat, (float) (rim.x - side.x), (float) (rim.y - side.y), (float) (rim.z - side.z)).setColor(sR, sG, sB, shaftAlpha);
                        vc.addVertex(mat, (float) (rim.x + side.x), (float) (rim.y + side.y), (float) (rim.z + side.z)).setColor(sR, sG, sB, shaftAlpha);
                        vc.addVertex(mat, (float) (tip.x + side.x), (float) (tip.y + side.y), (float) (tip.z + side.z)).setColor(cR, cG, cB, 0.0f);
                        vc.addVertex(mat, (float) (tip.x - side.x), (float) (tip.y - side.y), (float) (tip.z - side.z)).setColor(cR, cG, cB, 0.0f);

                        vc.addVertex(mat, (float) (rim.x - side.x), (float) (rim.y - side.y), (float) (rim.z - side.z)).setColor(sR, sG, sB, shaftAlpha);
                        vc.addVertex(mat, (float) (tip.x - side.x), (float) (tip.y - side.y), (float) (tip.z - side.z)).setColor(cR, cG, cB, 0.0f);
                        vc.addVertex(mat, (float) (tip.x + side.x), (float) (tip.y + side.y), (float) (tip.z + side.z)).setColor(cR, cG, cB, 0.0f);
                        vc.addVertex(mat, (float) (rim.x + side.x), (float) (rim.y + side.y), (float) (rim.z + side.z)).setColor(sR, sG, sB, shaftAlpha);
                    }
                }
            }
        }

        // Pinpoint flash right as dissolve begins
        if (dissolveT > 0.02f && dissolveT < 0.42f) {
            float flash = Mth.sin(((dissolveT - 0.02f) / 0.40f) * PI);
            drawDiamondFlare(vc, mat, center, u, v, n, 0.05f, 0f, 0f,
                    radius * 0.20f * flash, cR, cG, cB, 0.85f * flash);
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // ELEMENTAL SIGNATURE FRAMES (Hollow Center — Never Clashes with Texture!)
    // ═════════════════════════════════════════════════════════════════════════

    /** WATER: 4 sweeping curved wave-petal arcs (r = 0.52..0.88) + 4 converging glacial diamond sparks. */
    private static void drawWaterFrame(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                       float rad, float w, float spin, float t,
                                       float pR, float pG, float pB, float sR, float sG, float sB,
                                       float cR, float cG, float cB, float alpha) {
        float petalT = Mth.clamp(t / 0.72f, 0f, 1f);
        for (int i = 0; i < 4; i++) {
            float aStart = spin + i * (PI * 0.5f) + 0.14f;
            float aEnd   = spin + (i + 1) * (PI * 0.5f) - 0.14f;
            int segs = 8;
            for (int s = 0; s < segs; s++) {
                float f0 = (float) s / segs;
                float f1 = (float) (s + 1) / segs;
                if (f0 >= petalT) break;
                float cf1 = Math.min(f1, petalT);
                float ang0 = Mth.lerp(f0, aStart, aEnd);
                float ang1 = Mth.lerp(cf1, aStart, aEnd);
                float r0 = rad * (0.54f + 0.34f * Mth.sin(f0 * PI));
                float r1 = rad * (0.54f + 0.34f * Mth.sin(cf1 * PI));
                drawSegment(vc, mat, center, u, v, n, 0.045f,
                        Mth.cos(ang0) * r0, Mth.sin(ang0) * r0,
                        Mth.cos(ang1) * r1, Mth.sin(ang1) * r1,
                        w * 0.95f, sR, sG, sB, 0.85f * alpha);
            }
        }
    }

    /** NATURE: Crisp 12-cell braided vine-lattice crown (r = 0.72..0.96). */
    private static void drawNatureFrame(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                        float rad, float w, float spin, float t,
                                        float pR, float pG, float pB, float sR, float sG, float sB,
                                        float cR, float cG, float cB, float alpha) {
        float latT = Mth.clamp(t / 0.75f, 0f, 1f);
        int cells = 12;
        int vis = Math.max(1, (int) Math.ceil(cells * latT));
        float rIn = rad * 0.72f, rOut = rad * 0.96f;
        for (int i = 0; i < vis; i++) {
            float a0 = spin + (TWO_PI * i) / cells;
            float aMid = spin + (TWO_PI * (i + 0.5f)) / cells;
            float a1 = spin + (TWO_PI * (i + 1)) / cells;
            float segProg = Mth.clamp(latT * cells - i, 0f, 1f);
            drawProgressiveSegment(vc, mat, center, u, v, n, 0.045f,
                    Mth.cos(a0) * rIn, Mth.sin(a0) * rIn,
                    Mth.cos(aMid) * rOut, Mth.sin(aMid) * rOut,
                    segProg, w * 0.82f, pR, pG, pB, cR, cG, cB, 0.82f * alpha, false);
            drawProgressiveSegment(vc, mat, center, u, v, n, 0.045f,
                    Mth.cos(aMid) * rOut, Mth.sin(aMid) * rOut,
                    Mth.cos(a1) * rIn, Mth.sin(a1) * rIn,
                    segProg, w * 0.82f, sR, sG, sB, cR, cG, cB, 0.78f * alpha, false);
        }
    }

    /** LIGHT: Razor-sharp 6-pointed celestial hexagram (r = 0.89). */
    private static void drawLightFrame(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                       float rad, float w, float spin, float t,
                                       float pR, float pG, float pB, float sR, float sG, float sB,
                                       float cR, float cG, float cB, float alpha) {
        float starT = Mth.clamp(t / 0.72f, 0f, 1f);
        drawProgressivePolygon(vc, mat, center, u, v, n, 0.045f, rad * 0.89f, 3, spin, starT,
                w * 0.95f, sR, sG, sB, cR, cG, cB, 0.88f * alpha);
        drawProgressivePolygon(vc, mat, center, u, v, n, 0.052f, rad * 0.89f, 3, spin + PI / 3f, starT,
                w * 0.95f, pR, pG, pB, cR, cG, cB, 0.88f * alpha);
    }

    /** DARKNESS: Razor-sharp 5-pointed pentagram (r = 0.89) drawn chord-by-chord. */
    private static void drawDarknessFrame(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                          float rad, float w, float spin, float t,
                                          float pR, float pG, float pB, float sR, float sG, float sB,
                                          float cR, float cG, float cB, float alpha) {
        float starT = Mth.clamp(t / 0.76f, 0f, 1f);
        float starR = rad * 0.89f;
        for (int i = 0; i < 5; i++) {
            float segT = Mth.clamp(starT * 5.0f - i, 0f, 1f);
            if (segT <= 0.001f) break;
            float a0 = spin + (TWO_PI * ((i * 2) % 5)) / 5f;
            float a1 = spin + (TWO_PI * (((i + 1) * 2) % 5)) / 5f;
            drawProgressiveSegment(vc, mat, center, u, v, n, 0.045f,
                    Mth.cos(a0) * starR, Mth.sin(a0) * starR,
                    Mth.cos(a1) * starR, Mth.sin(a1) * starR,
                    segT, w * 0.98f, sR, sG, sB, cR, cG, cB, 0.90f * alpha, segT < 0.99f);
        }
    }

    /** FIRE: Crisp 6-pointed blazing flame hexagram (r = 0.90). */
    private static void drawFireFrame(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                      float rad, float w, float spin, float t, float time,
                                      float pR, float pG, float pB, float sR, float sG, float sB,
                                      float cR, float cG, float cB, float alpha) {
        float starT = Mth.clamp(t / 0.70f, 0f, 1f);
        drawProgressivePolygon(vc, mat, center, u, v, n, 0.045f, rad * 0.90f, 3, spin, starT,
                w * 0.98f, sR, sG, sB, cR, cG, cB, 0.90f * alpha);
        drawProgressivePolygon(vc, mat, center, u, v, n, 0.052f, rad * 0.90f, 3, spin + PI / 3f, starT,
                w * 0.98f, pR, pG, pB, cR, cG, cB, 0.88f * alpha);
    }

    /** EARTH: Unmistakable counter-rotated nested hexagons (r = 0.88 & 0.76). */
    private static void drawEarthFrame(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                       float rad, float w, float spin, float t,
                                       float pR, float pG, float pB, float sR, float sG, float sB,
                                       float cR, float cG, float cB, float alpha) {
        float hexT = Mth.clamp(t / 0.72f, 0f, 1f);
        drawProgressivePolygon(vc, mat, center, u, v, n, 0.045f, rad * 0.88f, 6, spin, hexT,
                w * 1.05f, sR, sG, sB, cR, cG, cB, 0.90f * alpha);
        drawProgressivePolygon(vc, mat, center, u, v, n, 0.052f, rad * 0.76f, 6, spin + PI / 6f, hexT,
                w * 0.82f, pR, pG, pB, sR, sG, sB, 0.82f * alpha);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // HOLLOW AIM_RING MODE (Unobstructed Elemental Sightline Reticle)
    // ═════════════════════════════════════════════════════════════════════════

    private static void renderAimRing(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                      ElementalMagicCircleType el, float radius, float elapsed, int buildTicks) {
        float buildT = easeOutCubic(Mth.clamp(elapsed / Math.max(1f, buildTicks), 0f, 1f));
        if (buildT <= 0.01f) return;

        float pR = el.primaryR(),   pG = el.primaryG(),   pB = el.primaryB();
        float sR = el.secondaryR(), sG = el.secondaryG(), sB = el.secondaryB();
        float cR = el.coreR(),      cG = el.coreG(),      cB = el.coreB();

        float w = Mth.clamp(radius * 0.013f, 0.010f, 0.024f);
        float spin = elapsed * 0.032f;
        float sweep = PI * buildT;

        // 1. Sleek twin-etched hollow outer ring + blazing core filament
        drawTwinSweepingRing(vc, mat, center, u, v, n, 0.0f, radius, w,
                spin, sweep, buildT < 0.99f, pR, pG, pB, cR, cG, cB, 0.78f);
        drawTwinSweepingRing(vc, mat, center, u, v, n, 0.005f, radius, w * 0.38f,
                spin, sweep, false, cR, cG, cB, cR, cG, cB, 0.62f);

        // 2. Outer elemental rim accents (zero interior clutter!)
        int ticks = (el == ElementalMagicCircleType.DARKNESS) ? 12 : 16;
        int vis = Math.max(1, (int) (ticks * buildT));
        for (int i = 0; i < vis; i++) {
            float a = spin + (TWO_PI * i) / ticks;
            if (el == ElementalMagicCircleType.DARKNESS) {
                drawSegment(vc, mat, center, u, v, n, 0.004f,
                        Mth.cos(a) * radius * 0.99f, Mth.sin(a) * radius * 0.99f,
                        Mth.cos(a + 0.14f) * radius * 1.12f, Mth.sin(a + 0.14f) * radius * 1.12f,
                        w * 0.75f, pR, pG, pB, 0.72f);
            } else if (el == ElementalMagicCircleType.LIGHT && (i % 2 == 0)) {
                drawSegment(vc, mat, center, u, v, n, 0.004f,
                        Mth.cos(a) * radius * 1.02f, Mth.sin(a) * radius * 1.02f,
                        Mth.cos(a) * radius * 1.14f, Mth.sin(a) * radius * 1.14f,
                        w * 0.72f, cR, cG, cB, 0.72f);
            } else if (i % 2 == 0) {
                float a2 = a + 0.09f;
                drawSegment(vc, mat, center, u, v, n, 0.004f,
                        Mth.cos(a) * radius * 1.06f, Mth.sin(a) * radius * 1.06f,
                        Mth.cos(a2) * radius * 1.06f, Mth.sin(a2) * radius * 1.06f,
                        w * 0.55f, sR, sG, sB, 0.50f);
            }
        }

        // 3. Three floating counter-rotating 3D outer bracket arcs + 4 delicate cardinal sight diamonds
        if (buildT > 0.25f) {
            float bT = Mth.clamp((buildT - 0.25f) / 0.75f, 0f, 1f);
            float bRad = radius * 1.13f * (0.88f + 0.12f * bT);
            float bSpin = -spin * 1.4f;
            float span = (TWO_PI / 3f) * 0.52f;
            for (int i = 0; i < 3; i++) {
                float a0 = bSpin + (TWO_PI * i) / 3f;
                drawArcStrip(vc, mat, center, u, v, n, 0.12f * bT, bRad, w * 0.68f,
                        a0, a0 + span, 7, sR, sG, sB, cR, cG, cB, 0.65f * bT);
                drawDiamondFlare(vc, mat, center, u, v, n, 0.12f * bT,
                        Mth.cos(a0) * bRad, Mth.sin(a0) * bRad, w * 2.4f, cR, cG, cB, 0.85f * bT);
                drawDiamondFlare(vc, mat, center, u, v, n, 0.12f * bT,
                        Mth.cos(a0 + span) * bRad, Mth.sin(a0 + span) * bRad, w * 2.4f, cR, cG, cB, 0.85f * bT);
            }
            for (int c = 0; c < 4; c++) {
                float a = c * (PI * 0.5f);
                drawDiamondFlare(vc, mat, center, u, v, n, 0.01f,
                        Mth.cos(a) * radius * 0.88f, Mth.sin(a) * radius * 0.88f,
                        w * 2.0f, cR, cG, cB, 0.75f * bT);
            }
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // SHOCKWAVE RING MODE
    // ═════════════════════════════════════════════════════════════════════════

    private static void renderShockwaveRing(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                            ElementalMagicCircleType el, float maxRadius, float progress, float elapsed) {
        float eased = easeOutCubic(progress);
        float alpha = Math.max(0f, 1.0f - progress * progress);
        if (alpha <= 0.01f) return;

        float rMain = maxRadius * (0.14f + 0.86f * eased);
        float rTrail = maxRadius * (0.08f + 0.72f * eased);
        float width = Mth.clamp(maxRadius * 0.038f * (1.1f - 0.5f * progress), 0.035f, 0.22f);

        drawArcStrip(vc, mat, center, u, v, n, 0.04f, rMain, width,
                elapsed * 0.06f, elapsed * 0.06f + TWO_PI, 32,
                el.primaryR(), el.primaryG(), el.primaryB(), el.coreR(), el.coreG(), el.coreB(), 0.92f * alpha);
        drawArcStrip(vc, mat, center, u, v, n, 0.02f, rTrail, width * 0.5f,
                -elapsed * 0.08f, -elapsed * 0.08f + TWO_PI, 24,
                el.secondaryR(), el.secondaryG(), el.secondaryB(), el.coreR(), el.coreG(), el.coreB(), 0.60f * alpha);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // LOW-LEVEL 3D PROCEDURAL GEOMETRY PRIMITIVES (Iris-Safe RenderType.lightning)
    // ═════════════════════════════════════════════════════════════════════════

    private static void drawTwinSweepingRing(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                             float depth, float rad, float halfWidth, float startAngle, float sweepRad,
                                             boolean drawSparkHeads,
                                             float r, float g, float b, float cr, float cg, float cb, float alpha) {
        if (sweepRad <= 0.01f) return;
        int segs = Math.max(6, (int) Math.ceil(sweepRad * 10.0f));
        for (int arm = 0; arm < 2; arm++) {
            float a0 = startAngle + arm * PI;
            float a1 = a0 + sweepRad;
            drawArcStrip(vc, mat, center, u, v, n, depth, rad, halfWidth, a0, a1, segs, r, g, b, cr, cg, cb, alpha);
            if (drawSparkHeads) {
                drawDiamondFlare(vc, mat, center, u, v, n, depth + 0.01f,
                        Mth.cos(a1) * rad, Mth.sin(a1) * rad, halfWidth * 4.2f, cr, cg, cb, Math.min(1f, alpha * 1.25f));
            }
        }
    }

    private static void drawArcStrip(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                     float depth, float rad, float halfWidth, float a0, float a1, int segs,
                                     float r, float g, float b, float cr, float cg, float cb, float alpha) {
        float rIn = Math.max(0.01f, rad - halfWidth);
        float rOut = rad + halfWidth;
        float cx = (float) (center.x + n.x * depth);
        float cy = (float) (center.y + n.y * depth);
        float cz = (float) (center.z + n.z * depth);
        float ux = (float) u.x, uy = (float) u.y, uz = (float) u.z;
        float vx = (float) v.x, vy = (float) v.y, vz = (float) v.z;

        for (int i = 0; i < segs; i++) {
            float f0 = (float) i / segs;
            float f1 = (float) (i + 1) / segs;
            float ang0 = Mth.lerp(f0, a0, a1);
            float ang1 = Mth.lerp(f1, a0, a1);

            float tip0 = f0 * f0;
            float tip1 = f1 * f1;
            float r0 = Mth.lerp(tip0 * 0.40f, r, cr), g0 = Mth.lerp(tip0 * 0.40f, g, cg), b0 = Mth.lerp(tip0 * 0.40f, b, cb);
            float r1 = Mth.lerp(tip1 * 0.40f, r, cr), g1 = Mth.lerp(tip1 * 0.40f, g, cg), b1 = Mth.lerp(tip1 * 0.40f, b, cb);

            float c0 = Mth.cos(ang0), s0 = Mth.sin(ang0);
            float c1 = Mth.cos(ang1), s1 = Mth.sin(ang1);

            float x0i = cx + (ux * c0 + vx * s0) * rIn,  y0i = cy + (uy * c0 + vy * s0) * rIn,  z0i = cz + (uz * c0 + vz * s0) * rIn;
            float x0o = cx + (ux * c0 + vx * s0) * rOut, y0o = cy + (uy * c0 + vy * s0) * rOut, z0o = cz + (uz * c0 + vz * s0) * rOut;
            float x1o = cx + (ux * c1 + vx * s1) * rOut, y1o = cy + (uy * c1 + vy * s1) * rOut, z1o = cz + (uz * c1 + vz * s1) * rOut;
            float x1i = cx + (ux * c1 + vx * s1) * rIn,  y1i = cy + (uy * c1 + vy * s1) * rIn,  z1i = cz + (uz * c1 + vz * s1) * rIn;

            // Double-sided so vertical portals stay visible from both sides
            vc.addVertex(mat, x0i, y0i, z0i).setColor(r0, g0, b0, alpha);
            vc.addVertex(mat, x0o, y0o, z0o).setColor(r0, g0, b0, alpha);
            vc.addVertex(mat, x1o, y1o, z1o).setColor(r1, g1, b1, alpha);
            vc.addVertex(mat, x1i, y1i, z1i).setColor(r1, g1, b1, alpha);

            vc.addVertex(mat, x0i, y0i, z0i).setColor(r0, g0, b0, alpha);
            vc.addVertex(mat, x1i, y1i, z1i).setColor(r1, g1, b1, alpha);
            vc.addVertex(mat, x1o, y1o, z1o).setColor(r1, g1, b1, alpha);
            vc.addVertex(mat, x0o, y0o, z0o).setColor(r0, g0, b0, alpha);
        }
    }

    private static void drawProgressivePolygon(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                               float depth, float rad, int sides, float rot, float progress,
                                               float halfW, float r, float g, float b, float cr, float cg, float cb, float alpha) {
        if (progress <= 0.001f) return;
        for (int i = 0; i < sides; i++) {
            float segT = Mth.clamp(progress * sides - i, 0f, 1f);
            if (segT <= 0.001f) break;
            float a0 = rot + (TWO_PI * i) / sides;
            float a1 = rot + (TWO_PI * (i + 1)) / sides;
            drawProgressiveSegment(vc, mat, center, u, v, n, depth,
                    Mth.cos(a0) * rad, Mth.sin(a0) * rad,
                    Mth.cos(a1) * rad, Mth.sin(a1) * rad,
                    segT, halfW, r, g, b, cr, cg, cb, alpha, segT < 0.99f);
        }
    }

    private static void drawProgressiveSegment(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                               float depth, float x0, float y0, float x1, float y1,
                                               float prog, float halfW,
                                               float r, float g, float b, float cr, float cg, float cb,
                                               float alpha, boolean sparkTip) {
        float ex = Mth.lerp(prog, x0, x1);
        float ey = Mth.lerp(prog, y0, y1);
        drawSegment(vc, mat, center, u, v, n, depth, x0, y0, ex, ey, halfW, r, g, b, alpha);
        if (sparkTip) {
            drawDiamondFlare(vc, mat, center, u, v, n, depth + 0.01f, ex, ey, halfW * 3.8f, cr, cg, cb, Math.min(1f, alpha * 1.2f));
        }
    }

    private static void drawSegment(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                    float depth, float x0, float y0, float x1, float y1,
                                    float halfW, float r, float g, float b, float alpha) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float px = (-dy / len) * halfW;
        float py = ( dx / len) * halfW;

        float cx = (float) (center.x + n.x * depth);
        float cy = (float) (center.y + n.y * depth);
        float cz = (float) (center.z + n.z * depth);
        float ux = (float) u.x, uy = (float) u.y, uz = (float) u.z;
        float vx = (float) v.x, vy = (float) v.y, vz = (float) v.z;

        float ax = cx + ux * (x0 - px) + vx * (y0 - py), ay = cy + uy * (x0 - px) + vy * (y0 - py), az = cz + uz * (x0 - px) + vz * (y0 - py);
        float bx = cx + ux * (x0 + px) + vx * (y0 + py), by = cy + uy * (x0 + px) + vy * (y0 + py), bz = cz + uz * (x0 + px) + vz * (y0 + py);
        float dx1 = cx + ux * (x1 + px) + vx * (y1 + py), dy1 = cy + uy * (x1 + px) + vy * (y1 + py), dz1 = cz + uz * (x1 + px) + vz * (y1 + py);
        float ex = cx + ux * (x1 - px) + vx * (y1 - py), ey = cy + uy * (x1 - px) + vy * (y1 - py), ez = cz + uz * (x1 - px) + vz * (y1 - py);

        // Front-facing CCW winding (+n) AND back-facing winding (-n) so segments never cull from either side!
        vc.addVertex(mat, ax,  ay,  az ).setColor(r, g, b, alpha);
        vc.addVertex(mat, ex,  ey,  ez ).setColor(r, g, b, alpha);
        vc.addVertex(mat, dx1, dy1, dz1).setColor(r, g, b, alpha);
        vc.addVertex(mat, bx,  by,  bz ).setColor(r, g, b, alpha);

        vc.addVertex(mat, ax,  ay,  az ).setColor(r, g, b, alpha);
        vc.addVertex(mat, bx,  by,  bz ).setColor(r, g, b, alpha);
        vc.addVertex(mat, dx1, dy1, dz1).setColor(r, g, b, alpha);
        vc.addVertex(mat, ex,  ey,  ez ).setColor(r, g, b, alpha);
    }

    /** Crisp glowing diamond sparks gliding inward from outside the rim to lock onto the outer polygon vertices. */
    private static void drawConvergingVertexSparks(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                                   float rad, float w, float rot, int count,
                                                   float targetRatio, float t,
                                                   float cr, float cg, float cb, float alpha) {
        float sparkT = easeOutCubic(Mth.clamp((t - 0.25f) / 0.50f, 0f, 1f));
        if (sparkT <= 0.01f) return;

        float curR = rad * Mth.lerp(sparkT, 1.28f, targetRatio);
        float flareSize = w * 3.0f * (0.45f + 0.55f * sparkT);
        float lockFlash = (sparkT > 0.82f && sparkT < 0.99f) ? 1.35f : 1.0f;

        for (int i = 0; i < count; i++) {
            float a = rot + (TWO_PI * i) / count;
            drawDiamondFlare(vc, mat, center, u, v, n, 0.056f,
                    Mth.cos(a) * curR, Mth.sin(a) * curR,
                    flareSize, cr, cg, cb, Math.min(1f, 0.90f * alpha * sparkT * lockFlash));
        }
    }

    private static void drawDiamondFlare(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                         float depth, float px, float py, float size,
                                         float r, float g, float b, float alpha) {
        float cx = (float) (center.x + n.x * depth + u.x * px + v.x * py);
        float cy = (float) (center.y + n.y * depth + u.y * px + v.y * py);
        float cz = (float) (center.z + n.z * depth + u.z * px + v.z * py);
        float ux = (float) (u.x * size), uy = (float) (u.y * size), uz = (float) (u.z * size);
        float vx = (float) (v.x * size), vy = (float) (v.y * size), vz = (float) (v.z * size);

        vc.addVertex(mat, cx + ux, cy + uy, cz + uz).setColor(r, g, b, alpha);
        vc.addVertex(mat, cx + vx, cy + vy, cz + vz).setColor(r, g, b, alpha);
        vc.addVertex(mat, cx - ux, cy - uy, cz - uz).setColor(r, g, b, alpha);
        vc.addVertex(mat, cx - vx, cy - vy, cz - vz).setColor(r, g, b, alpha);

        vc.addVertex(mat, cx + ux, cy + uy, cz + uz).setColor(r, g, b, alpha);
        vc.addVertex(mat, cx - vx, cy - vy, cz - vz).setColor(r, g, b, alpha);
        vc.addVertex(mat, cx - ux, cy - uy, cz - uz).setColor(r, g, b, alpha);
        vc.addVertex(mat, cx + vx, cy + vy, cz + vz).setColor(r, g, b, alpha);
    }

    private static void drawRuneTextureDisc(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                                            Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                            float depth, float rad, float rot,
                                            float r, float g, float b, float alpha) {
        float cs = Mth.cos(rot), sn = Mth.sin(rot);
        Vec3 ru = u.scale(cs).add(v.scale(sn)).scale(rad);
        Vec3 rv = v.scale(cs).subtract(u.scale(sn)).scale(rad);

        float cx = (float) (center.x + n.x * depth);
        float cy = (float) (center.y + n.y * depth);
        float cz = (float) (center.z + n.z * depth);

        int overlay = OverlayTexture.NO_OVERLAY;
        int light = LightTexture.FULL_BRIGHT;
        float nx = (float) n.x, ny = (float) n.y, nz = (float) n.z;

        vc.addVertex(mat, (float) (cx - ru.x - rv.x), (float) (cy - ru.y - rv.y), (float) (cz - ru.z - rv.z))
                .setColor(r, g, b, alpha).setUv(0f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, (float) (cx + ru.x - rv.x), (float) (cy + ru.y - rv.y), (float) (cz + ru.z - rv.z))
                .setColor(r, g, b, alpha).setUv(1f, 0f).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, (float) (cx + ru.x + rv.x), (float) (cy + ru.y + rv.y), (float) (cz + ru.z + rv.z))
                .setColor(r, g, b, alpha).setUv(1f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, (float) (cx - ru.x + rv.x), (float) (cy - ru.y + rv.y), (float) (cz - ru.z + rv.z))
                .setColor(r, g, b, alpha).setUv(0f, 1f).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }
}
