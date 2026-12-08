package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.EnumMap;

/**
 * Infinite-resolution, 100% smooth 3D procedural vector geometry templates for all 6
 * {@link ElementalMagicCircleType} magic circles ({@code LIGHT}, {@code DARKNESS}, {@code FIRE},
 * {@code WATER}, {@code EARTH}, {@code NATURE}), faithfully recreating every ring, crown/thorn accent,
 * calligraphic rune-script band, interlaced star/lattice/wreath, alcove medallion + glyph, and
 * sculpted central emblem directly from the 6 original designs.
 *
 * <h2>Architecture &amp; Performance</h2>
 * <ul>
 *   <li>All 2D vector quads are pre-tessellated once at class initialization in normalized unit-circle
 *       coordinates {@code [-1..+1]} across three counter-rotating 3D depth layers
 *       ({@code outerBand}, {@code midLattice}, {@code centerEmblem}).</li>
 *   <li>Rendering at <b>any</b> scale (from a 0.8-block wand portal to a 200-block Sky Gate or
 *       100 sky circles at once) uses pure affine matrix/basis transforms with <b>zero bitmap textures,
 *       zero pixelation, and zero per-vertex trig calls at runtime</b>!</li>
 * </ul>
 */
public final class ProceduralMagicCircleGeometry {

    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final float PI     = (float) Math.PI;
    private static final float HALF_PI = (float) (Math.PI * 0.5);

    // Color palette tier IDs per quad
    public static final int TIER_PRIMARY   = 0;
    public static final int TIER_SECONDARY = 1;
    public static final int TIER_CORE      = 2;

    /**
     * Flat packed primitive array of 2D unit-circle quads for zero-GC, ultra-fast rendering.
     * Each quad occupies 8 floats in {@code coords} (x0,y0, x1,y1, x2,y2, x3,y3),
     * 1 float in {@code alphaMul}, and 1 byte in {@code colorTier}.
     */
    public static final class LayerMesh {
        private float[] coords = new float[1024];
        private float[] alphaMul = new float[128];
        private byte[] colorTier = new byte[128];
        private int quadCount = 0;

        void addQuad(float x0, float y0, float x1, float y1,
                     float x2, float y2, float x3, float y3,
                     int tier, float alpha) {
            if (quadCount >= alphaMul.length) {
                int newCap = alphaMul.length * 2;
                float[] nc = new float[newCap * 8];
                System.arraycopy(coords, 0, nc, 0, quadCount * 8);
                coords = nc;
                float[] na = new float[newCap];
                System.arraycopy(alphaMul, 0, na, 0, quadCount);
                alphaMul = na;
                byte[] nt = new byte[newCap];
                System.arraycopy(colorTier, 0, nt, 0, quadCount);
                colorTier = nt;
            }
            int base = quadCount * 8;
            coords[base]     = x0; coords[base + 1] = y0;
            coords[base + 2] = x1; coords[base + 3] = y1;
            coords[base + 4] = x2; coords[base + 5] = y2;
            coords[base + 6] = x3; coords[base + 7] = y3;
            alphaMul[quadCount] = alpha;
            colorTier[quadCount] = (byte) tier;
            quadCount++;
        }

        public int quadCount() {
            return quadCount;
        }
    }

    public record CircleTemplate(LayerMesh outerBand, LayerMesh midLattice, LayerMesh centerEmblem) {}

    private static final EnumMap<ElementalMagicCircleType, CircleTemplate> TEMPLATES =
            new EnumMap<>(ElementalMagicCircleType.class);
    private static final EnumMap<ElementalMagicCircleType, CircleTemplate> TEMPLATES_LOD =
            new EnumMap<>(ElementalMagicCircleType.class);
    private static boolean buildingLod = false;

    static {
        buildingLod = false;
        TEMPLATES.put(ElementalMagicCircleType.LIGHT,    buildLightTemplate());
        TEMPLATES.put(ElementalMagicCircleType.DARKNESS, buildDarknessTemplate());
        TEMPLATES.put(ElementalMagicCircleType.FIRE,     buildFireTemplate());
        TEMPLATES.put(ElementalMagicCircleType.WATER,    buildWaterTemplate());
        TEMPLATES.put(ElementalMagicCircleType.EARTH,    buildEarthTemplate());
        TEMPLATES.put(ElementalMagicCircleType.NATURE,   buildNatureTemplate());

        buildingLod = true;
        TEMPLATES_LOD.put(ElementalMagicCircleType.LIGHT,    buildLightTemplate());
        TEMPLATES_LOD.put(ElementalMagicCircleType.DARKNESS, buildDarknessTemplate());
        TEMPLATES_LOD.put(ElementalMagicCircleType.FIRE,     buildFireTemplate());
        TEMPLATES_LOD.put(ElementalMagicCircleType.WATER,    buildWaterTemplate());
        TEMPLATES_LOD.put(ElementalMagicCircleType.EARTH,    buildEarthTemplate());
        TEMPLATES_LOD.put(ElementalMagicCircleType.NATURE,   buildNatureTemplate());
        buildingLod = false;
    }

    private ProceduralMagicCircleGeometry() {}

    public static CircleTemplate getTemplate(ElementalMagicCircleType type) {
        return TEMPLATES.get(type);
    }

    public static CircleTemplate getTemplate(ElementalMagicCircleType type, boolean lod) {
        return lod ? TEMPLATES_LOD.get(type) : TEMPLATES.get(type);
    }

    /**
     * Emits up to {@code progress} [0..1] of {@code mesh} into {@code vc} on arbitrary 3D plane (center, u, v, n).
     */
    public static void emitLayer3D(VertexConsumer vc, Matrix4f mat,
                                   LayerMesh mesh,
                                   Vec3 center, Vec3 u, Vec3 v, Vec3 n,
                                   float depthOffset, float scale, float rotationRad, float progress,
                                   ElementalMagicCircleType el, float masterAlpha) {
        if (progress <= 0.002f || masterAlpha <= 0.004f || scale <= 0.005f) return;
        int limit = Math.min(mesh.quadCount, Math.max(1, (int) (mesh.quadCount * Mth.clamp(progress, 0f, 1f))));

        float cos = Mth.cos(rotationRad) * scale;
        float sin = Mth.sin(rotationRad) * scale;

        // Pre-combine rotated tangent vectors ru = (u*cos + v*sin)*scale, rv = (v*cos - u*sin)*scale
        float rux = (float) (u.x * cos + v.x * sin);
        float ruy = (float) (u.y * cos + v.y * sin);
        float ruz = (float) (u.z * cos + v.z * sin);

        float rvx = (float) (v.x * cos - u.x * sin);
        float rvy = (float) (v.y * cos - u.y * sin);
        float rvz = (float) (v.z * cos - u.z * sin);

        float cx = (float) (center.x + n.x * depthOffset);
        float cy = (float) (center.y + n.y * depthOffset);
        float cz = (float) (center.z + n.z * depthOffset);

        int pR = Math.round(el.primaryR() * 255.0f),   pG = Math.round(el.primaryG() * 255.0f),   pB = Math.round(el.primaryB() * 255.0f);
        int sR = Math.round(el.secondaryR() * 255.0f), sG = Math.round(el.secondaryG() * 255.0f), sB = Math.round(el.secondaryB() * 255.0f);
        int cR = Math.round(el.coreR() * 255.0f),      cG = Math.round(el.coreG() * 255.0f),      cB = Math.round(el.coreB() * 255.0f);

        float[] coords = mesh.coords;
        float[] alphas = mesh.alphaMul;
        byte[] tiers = mesh.colorTier;
        float alphaScale = masterAlpha * 255.0f;

        for (int i = 0; i < limit; i++) {
            int aInt = (int) (alphaScale * alphas[i]);
            if (aInt <= 1) continue;

            int r, g, b;
            int t = tiers[i];
            if (t == TIER_CORE) {
                r = cR; g = cG; b = cB;
            } else if (t == TIER_SECONDARY) {
                r = sR; g = sG; b = sB;
            } else {
                r = pR; g = pG; b = pB;
            }

            int idx = i * 8;
            float x0 = coords[idx],     y0 = coords[idx + 1];
            float x1 = coords[idx + 2], y1 = coords[idx + 3];
            float x2 = coords[idx + 4], y2 = coords[idx + 5];
            float x3 = coords[idx + 6], y3 = coords[idx + 7];

            vc.addVertex(mat, cx + rux * x0 + rvx * y0, cy + ruy * x0 + rvy * y0, cz + ruz * x0 + rvz * y0).setColor(r, g, b, aInt);
            vc.addVertex(mat, cx + rux * x1 + rvx * y1, cy + ruy * x1 + rvy * y1, cz + ruz * x1 + rvz * y1).setColor(r, g, b, aInt);
            vc.addVertex(mat, cx + rux * x2 + rvx * y2, cy + ruy * x2 + rvy * y2, cz + ruz * x2 + rvz * y2).setColor(r, g, b, aInt);
            vc.addVertex(mat, cx + rux * x3 + rvx * y3, cy + ruy * x3 + rvy * y3, cz + ruz * x3 + rvz * y3).setColor(r, g, b, aInt);
        }
    }

    /**
     * Ultra-fast horizontal XZ fast-path for batching 100 sky circles in {@code PalebornRetributionRenderer}!
     */
    public static void emitHorizontalCircleFast(VertexConsumer vc, Matrix4f mat,
                                                ElementalMagicCircleType el,
                                                float cx, float cy, float cz,
                                                float radius, float outerRot, float innerRot,
                                                float progress, float masterAlpha) {
        CircleTemplate tpl = TEMPLATES_LOD.get(el);
        emitHorizontalLayerFast(vc, mat, tpl.outerBand,    cx, cy + 0.03f, cz, radius, outerRot, progress, el, masterAlpha);
        emitHorizontalLayerFast(vc, mat, tpl.midLattice,   cx, cy,         cz, radius, innerRot, progress, el, masterAlpha);
        emitHorizontalLayerFast(vc, mat, tpl.centerEmblem, cx, cy - 0.03f, cz, radius, -outerRot * 0.5f, progress, el, masterAlpha);
    }

    private static void emitHorizontalLayerFast(VertexConsumer vc, Matrix4f mat, LayerMesh mesh,
                                                float cx, float cy, float cz,
                                                float scale, float rot, float progress,
                                                ElementalMagicCircleType el, float masterAlpha) {
        if (progress <= 0.002f || masterAlpha <= 0.004f) return;
        int limit = Math.min(mesh.quadCount, Math.max(1, (int) (mesh.quadCount * Mth.clamp(progress, 0f, 1f))));
        float cs = Mth.cos(rot) * scale;
        float sn = Mth.sin(rot) * scale;

        int pR = Math.round(el.primaryR() * 255.0f),   pG = Math.round(el.primaryG() * 255.0f),   pB = Math.round(el.primaryB() * 255.0f);
        int sR = Math.round(el.secondaryR() * 255.0f), sG = Math.round(el.secondaryG() * 255.0f), sB = Math.round(el.secondaryB() * 255.0f);
        int cR = Math.round(el.coreR() * 255.0f),      cG = Math.round(el.coreG() * 255.0f),      cB = Math.round(el.coreB() * 255.0f);

        float[] coords = mesh.coords;
        float[] alphas = mesh.alphaMul;
        byte[] tiers = mesh.colorTier;
        float alphaScale = masterAlpha * 255.0f;

        for (int i = 0; i < limit; i++) {
            int aInt = (int) (alphaScale * alphas[i]);
            if (aInt <= 1) continue;
            int r, g, b;
            int t = tiers[i];
            if (t == TIER_CORE) { r = cR; g = cG; b = cB; }
            else if (t == TIER_SECONDARY) { r = sR; g = sG; b = sB; }
            else { r = pR; g = pG; b = pB; }

            int idx = i * 8;
            float x0 = coords[idx],     y0 = coords[idx + 1];
            float x1 = coords[idx + 2], y1 = coords[idx + 3];
            float x2 = coords[idx + 4], y2 = coords[idx + 5];
            float x3 = coords[idx + 6], y3 = coords[idx + 7];

            vc.addVertex(mat, cx + x0 * cs - y0 * sn, cy, cz + x0 * sn + y0 * cs).setColor(r, g, b, aInt);
            vc.addVertex(mat, cx + x1 * cs - y1 * sn, cy, cz + x1 * sn + y1 * cs).setColor(r, g, b, aInt);
            vc.addVertex(mat, cx + x2 * cs - y2 * sn, cy, cz + x2 * sn + y2 * cs).setColor(r, g, b, aInt);
            vc.addVertex(mat, cx + x3 * cs - y3 * sn, cy, cz + x3 * sn + y3 * cs).setColor(r, g, b, aInt);
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 1. LIGHT CIRCLE (Celestial Crown, 36-Glyph Rune Band, Double Hexagram,
    //    6 Alcove Rune Medallions, and 16-Ray Sinuous Solar Emblem)
    // ═══════════════════════════════════════════════════════════════════════════
    private static CircleTemplate buildLightTemplate() {
        LayerMesh outer = new LayerMesh();
        LayerMesh mid   = new LayerMesh();
        LayerMesh core  = new LayerMesh();

        // Outer delicate celestial crown halo + starlets (r = 0.88 .. 0.99)
        addDualRing(outer, 0f, 0f, 0.985f, 0.008f, 84, 0.55f);
        for (int i = 0; i < 24; i++) {
            float a = (TWO_PI * i) / 24f;
            if (i % 2 == 0) {
                addStarlet(outer, Mth.cos(a) * 0.915f, Mth.sin(a) * 0.915f, 0.032f, 0.006f, TIER_CORE, 0.80f);
            } else {
                addRadialTick(outer, a, 0.895f, 0.945f, 0.006f, TIER_SECONDARY, 0.65f);
            }
        }

        // Main outer rune-band border (r = 0.835) + 6 inner border arcs (r = 0.685, broken cleanly at 6 hexagram tips!)
        addDualRing(outer, 0f, 0f, 0.835f, 0.013f, 84, 0.95f);
        for (int k = 0; k < 6; k++) {
            float tipAngle = HALF_PI + k * (PI / 3f);
            addDualArc(outer, 0f, 0f, 0.685f, 0.011f, tipAngle + 0.14f, tipAngle + (PI / 3f) - 0.14f, 14, 0.92f);
        }
        // 36 intricate celestial runes around r = 0.715 .. 0.805
        addRuneScriptBand(outer, 0.715f, 0.802f, 36, 101, 0.0075f, 0.92f);

        // Double-bordered interlaced Hexagram (r = 0.745) + glowing studs along bars
        for (int tri = 0; tri < 2; tri++) {
            float baseRot = HALF_PI + tri * (PI / 3f);
            addDoublePolygon(mid, 0f, 0f, 0.745f, 3, baseRot, 0.022f, 0.0085f, 0.96f);
            // Studs along each triangle edge
            for (int e = 0; e < 3; e++) {
                float a0 = baseRot + e * (TWO_PI / 3f);
                float a1 = baseRot + (e + 1) * (TWO_PI / 3f);
                float x0 = Mth.cos(a0) * 0.745f, y0 = Mth.sin(a0) * 0.745f;
                float x1 = Mth.cos(a1) * 0.745f, y1 = Mth.sin(a1) * 0.745f;
                for (int d = 1; d <= 5; d++) {
                    float f = d / 6.0f;
                    addDiamond(mid, Mth.lerp(f, x0, x1), Mth.lerp(f, y0, y1), 0.013f, TIER_CORE, 0.88f);
                }
            }
        }

        // 6 Alcove Rune Medallions (r = 0.455, radius 0.078) with 6 distinct runes inside!
        for (int m = 0; m < 6; m++) {
            float a = HALF_PI + m * (PI / 3f);
            float mx = Mth.cos(a) * 0.455f;
            float my = Mth.sin(a) * 0.455f;
            addDualRing(mid, mx, my, 0.078f, 0.009f, 28, 0.95f);
            addRing(mid, mx, my, 0.062f, 0.0045f, 20, TIER_SECONDARY, 0.65f);
            addMedallionGlyph(mid, mx, my, 0.044f, m, 0.0075f);
            // Radial compass hairline linking medallion to central sun halo
            addRadialTick(mid, a, 0.295f, 0.372f, 0.0045f, TIER_SECONDARY, 0.55f);
            // Vertex rosette at hexagram tips
            addStarlet(mid, Mth.cos(a) * 0.745f, Mth.sin(a) * 0.745f, 0.026f, 0.0045f, TIER_CORE, 0.90f);
        }

        // Central 16-Ray Blazing Sun Emblem (r = 0..0.28)
        addDualRing(core, 0f, 0f, 0.108f, 0.011f, 36, 0.98f);
        addRing(core, 0f, 0f, 0.065f, 0.007f, 24, TIER_CORE, 0.95f);
        addStarlet(core, 0f, 0f, 0.048f, 0.009f, TIER_CORE, 1.0f);
        for (int rIdx = 0; rIdx < 16; rIdx++) {
            float baseA = (TWO_PI * rIdx) / 16f;
            if ((rIdx & 1) == 0) {
                // Sinuous S-curved solar prominence flame ray (r = 0.115 -> 0.275)
                addWavyRadialRay(core, baseA, 0.112f, 0.278f, 0.024f, 0.011f, 8, 0.96f);
            } else {
                // Sharp straight tapered solar spike (r = 0.115 -> 0.215)
                addTaperedRadialSpike(core, baseA, 0.112f, 0.215f, 0.012f, TIER_CORE, 0.90f);
            }
            // Delicate secondary corona needle between main rays
            addTaperedRadialSpike(core, baseA + (PI / 16f), 0.114f, 0.158f, 0.0045f, TIER_SECONDARY, 0.65f);
        }

        return new CircleTemplate(outer, mid, core);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 2. DARKNESS CIRCLE (24-Briar Thorn Rim, Abyssal Rune Band, Double Pentagram,
    //    5 Alcove Rune Medallions, and 7-Petal Swirling Void Rose)
    // ═══════════════════════════════════════════════════════════════════════════
    private static CircleTemplate buildDarknessTemplate() {
        LayerMesh outer = new LayerMesh();
        LayerMesh mid   = new LayerMesh();
        LayerMesh core  = new LayerMesh();

        // Outer barbed briar-thorn ring (r = 0.935)
        addDualRing(outer, 0f, 0f, 0.935f, 0.013f, 84, 0.95f);
        for (int i = 0; i < 24; i++) {
            float a = (TWO_PI * i) / 24f;
            // Curved swept outer thorn + inner barb
            addCurvedThorn(outer, a, 0.935f, 1.045f, 0.13f, 0.014f, TIER_PRIMARY, 0.94f);
            if ((i & 1) == 0) {
                addCurvedThorn(outer, a + 0.06f, 0.935f, 0.875f, -0.09f, 0.009f, TIER_SECONDARY, 0.80f);
            }
        }

        // Abyssal Rune Band (outer r = 0.835, 5 inner arcs at r = 0.695 stopping cleanly at pentagram arms!)
        addDualRing(outer, 0f, 0f, 0.835f, 0.012f, 80, 0.94f);
        for (int k = 0; k < 5; k++) {
            float tipA = HALF_PI + k * (TWO_PI / 5f);
            addDualArc(outer, 0f, 0f, 0.695f, 0.011f, tipA + 0.17f, tipA + (TWO_PI / 5f) - 0.17f, 14, 0.92f);
        }
        addRuneScriptBand(outer, 0.720f, 0.805f, 40, 202, 0.0075f, 0.90f);

        // Double-line Interlaced Pentagram (r = 0.825, top tip at 90°, mitered corners) + inner eclipse ring
        addDoubleStar(mid, 0f, 0f, 0.825f, 5, 2, HALF_PI, 0.022f, 0.0085f, 0.96f);
        addRing(mid, 0f, 0f, 0.345f, 0.0045f, 44, TIER_SECONDARY, 0.48f);

        // 5 Alcove Rune Medallions (r = 0.505, radius 0.070) in the 5 pockets between pentagram points
        for (int m = 0; m < 5; m++) {
            float tipA = HALF_PI + m * (TWO_PI / 5f);
            addStarlet(mid, Mth.cos(tipA) * 0.825f, Mth.sin(tipA) * 0.825f, 0.028f, 0.0045f, TIER_CORE, 0.92f);

            float a = HALF_PI + (m + 0.5f) * (TWO_PI / 5f);
            float mx = Mth.cos(a) * 0.505f;
            float my = Mth.sin(a) * 0.505f;
            addDualRing(mid, mx, my, 0.070f, 0.009f, 26, 0.95f);
            addMedallionGlyph(mid, mx, my, 0.040f, m + 1, 0.0075f);
            addRadialTick(mid, a, 0.350f, 0.432f, 0.0045f, TIER_SECONDARY, 0.55f);
        }

        // Central Abyssal Void Cluster (faithful to darkness_element_symbole.png: central core + 8 asymmetric hooked void-clouds + magenta sparks)
        addDetailedDarknessEmblem(core);
        // Subtle antimatter splinters & fracture hairlines orbiting the shattered core
        for (int s = 0; s < 8; s++) {
            float sa = (TWO_PI * s) / 8f + 0.22f;
            addDiamond(core, Mth.cos(sa) * 0.278f, Mth.sin(sa) * 0.278f, 0.0085f, TIER_SECONDARY, 0.72f);
            if ((s & 1) == 0) {
                addRadialTick(core, sa + 0.15f, 0.255f, 0.305f, 0.0035f, TIER_SECONDARY, 0.48f);
            }
        }

        return new CircleTemplate(outer, mid, core);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 3. FIRE CIRCLE (Bold Flame-Script Band, Hexagram + Moon Inscriptions,
    //    4 Dark-Rim Cardinal/Triad Medallions, and 3-Tongue Roaring Flame Crest)
    // ═══════════════════════════════════════════════════════════════════════════
    private static CircleTemplate buildFireTemplate() {
        LayerMesh outer = new LayerMesh();
        LayerMesh mid   = new LayerMesh();
        LayerMesh core  = new LayerMesh();

        // Bold outer double rim (r = 0.965 & 0.935) + inner rune border (r = 0.785)
        addDualRing(outer, 0f, 0f, 0.965f, 0.015f, 84, 0.98f);
        addRing(outer, 0f, 0f, 0.935f, 0.006f, 72, TIER_SECONDARY, 0.70f);
        addDualRing(outer, 0f, 0f, 0.785f, 0.013f, 80, 0.96f);
        addRuneScriptBand(outer, 0.815f, 0.915f, 38, 303, 0.0085f, 0.94f);

        // Short floating rune inscriptions inside the 6 outer segments between hexagram & r = 0.785
        for (int k = 0; k < 6; k++) {
            float segCenterA = k * (PI / 3f);
            addArcRuneCluster(outer, segCenterA, 0.665f, 0.24f, 4, 400 + k, 0.0065f);
        }

        // Blazing Hexagram (r = 0.785) + inner sanctuary hairline & vertex rosettes
        addDualPolygon(mid, 0f, 0f, 0.785f, 3, HALF_PI, 0.014f, 0.98f);
        addDualPolygon(mid, 0f, 0f, 0.785f, 3, -HALF_PI, 0.014f, 0.98f);
        addRing(mid, 0f, 0f, 0.335f, 0.0045f, 48, TIER_SECONDARY, 0.45f);
        for (int h = 0; h < 6; h++) {
            float ha = HALF_PI + h * (PI / 3f);
            addStarlet(mid, Mth.cos(ha) * 0.785f, Mth.sin(ha) * 0.785f, 0.026f, 0.0045f, TIER_CORE, 0.92f);
            // Rising ember sparks in the 6 hexagram pockets
            float ea = ha + (PI / 6f);
            addDiamond(mid, Mth.cos(ea) * 0.565f, Mth.sin(ea) * 0.565f, 0.012f, TIER_CORE, 0.85f);
            addDiamond(mid, Mth.cos(ea + 0.09f) * 0.515f, Mth.sin(ea + 0.09f) * 0.515f, 0.007f, TIER_SECONDARY, 0.75f);
        }

        // 4 Prominent Rune Medallions matching fire_ground.png: (0, +0.39), (-0.34, -0.20), (+0.34, -0.20), (0, -0.45)
        float[][] fireMedallions = {
                { 0.00f,  0.39f},
                {-0.338f, -0.195f},
                { 0.338f, -0.195f},
                { 0.00f, -0.45f}
        };
        for (int m = 0; m < fireMedallions.length; m++) {
            float mx = fireMedallions[m][0], my = fireMedallions[m][1];
            addDualRing(mid, mx, my, 0.084f, 0.011f, 28, 0.98f);
            addRing(mid, mx, my, 0.068f, 0.006f, 22, TIER_SECONDARY, 0.80f);
            addMedallionGlyph(mid, mx, my, 0.048f, m + 2, 0.0085f);
        }

        // Central 3-Tongue Roaring Flame (faithful to fire_element_symbole.png: filled silhouette, hollow eye, diagonal sheen, ember tips)
        addDetailedFireEmblem(core);

        return new CircleTemplate(outer, mid, core);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 4. WATER CIRCLE (Double Concentric Aquatic Rune Bands, 4 Cardinal Medallions,
    //    4 Sweeping Crescent Wave-Blades, Inner Double Ring, Swirling Wave-Crest)
    // ═══════════════════════════════════════════════════════════════════════════
    private static CircleTemplate buildWaterTemplate() {
        LayerMesh outer = new LayerMesh();
        LayerMesh mid   = new LayerMesh();
        LayerMesh core  = new LayerMesh();

        // Double concentric aquatic rune bands (r = 0.965, 0.845, 0.725)
        addDualRing(outer, 0f, 0f, 0.965f, 0.013f, 84, 0.96f);
        addDualRing(outer, 0f, 0f, 0.840f, 0.010f, 76, 0.90f);
        addDualRing(outer, 0f, 0f, 0.720f, 0.012f, 72, 0.94f);
        addRuneScriptBand(outer, 0.865f, 0.940f, 38, 505, 0.0070f, 0.92f);
        addRuneScriptBand(outer, 0.745f, 0.818f, 30, 606, 0.0068f, 0.88f);

        // 4 Cardinal Rune Medallions (r = 0.565, radius 0.080) + 4 Sweeping Crescent Wave-Blades!
        for (int q = 0; q < 4; q++) {
            float a = q * HALF_PI;
            float mx = Mth.cos(a) * 0.565f;
            float my = Mth.sin(a) * 0.565f;
            addDualRing(mid, mx, my, 0.080f, 0.010f, 28, 0.96f);
            addRing(mid, mx, my, 0.102f, 0.0040f, 24, TIER_SECONDARY, 0.45f);
            addMedallionGlyph(mid, mx, my, 0.046f, q, 0.0075f);
            addRadialTick(mid, a, 0.370f, 0.482f, 0.0045f, TIER_SECONDARY, 0.52f);

            // Sweeping crescent wave-blade connecting medallion q to q+1 (outer + inner curved arcs meeting at tips!)
            float aStart = a + 0.18f;
            float aEnd   = a + HALF_PI - 0.18f;
            int segs = 14;
            float[] oxs = new float[segs + 1];
            float[] oys = new float[segs + 1];
            float[] ixs = new float[segs + 1];
            float[] iys = new float[segs + 1];
            for (int s = 0; s <= segs; s++) {
                float f = (float) s / segs;
                float ang = Mth.lerp(f, aStart, aEnd);
                float swell = Mth.sin(f * PI);
                float rOuter = 0.565f + 0.095f * swell;
                float rInner = 0.565f - 0.095f * swell * 0.85f;
                oxs[s] = Mth.cos(ang) * rOuter;
                oys[s] = Mth.sin(ang) * rOuter;
                ixs[s] = Mth.cos(ang) * rInner;
                iys[s] = Mth.sin(ang) * rInner;
            }
            addMiteredPolylineDual(mid, oxs, oys, segs + 1, false, 0.0105f, 0.95f);
            addMiteredPolylineDual(mid, ixs, iys, segs + 1, false, 0.0085f, 0.86f);
            // Tiny trailing droplet beads along each wave crest
            float midA = 0.5f * (aStart + aEnd);
            addDiamond(mid, Mth.cos(midA - 0.16f) * 0.675f, Mth.sin(midA - 0.16f) * 0.675f, 0.009f, TIER_CORE, 0.88f);
            addDiamond(mid, Mth.cos(midA + 0.16f) * 0.675f, Mth.sin(midA + 0.16f) * 0.675f, 0.009f, TIER_CORE, 0.88f);
        }

        // Inner Double Sanctuary Ring (r = 0.425 & 0.365)
        addDualRing(mid, 0f, 0f, 0.425f, 0.009f, 56, 0.88f);
        addDualRing(mid, 0f, 0f, 0.365f, 0.011f, 52, 0.95f);

        // Central Sculpted Crashing Wave (faithful to water_element_symbole.png: tapered wave body, forked splash, left/right curls & droplets)
        int spiralSegs = 30;
        float[] sxs = new float[spiralSegs + 1];
        float[] sys = new float[spiralSegs + 1];
        float[] sws = new float[spiralSegs + 1];
        for (int s = 0; s <= spiralSegs; s++) {
            float f = (float) s / spiralSegs;
            float ang = -PI * 0.72f + f * TWO_PI * 1.24f;
            float rad = 0.020f + 0.132f * (1.0f - 0.85f * f);
            sxs[s] = -0.010f + Mth.cos(ang) * rad;
            sys[s] = -0.060f + Mth.sin(ang) * rad;
            // Thickest at the outer wave swell, tapering cleanly to the inner spiral tip
            sws[s] = 0.0195f * (1.0f - 0.72f * f);
        }
        addMiteredPolylineVarDual(core, sxs, sys, sws, spiralSegs + 1, false, 0.98f);

        // Top forked splash crest (tapered upward water jets)
        addCubicBezierVarDual(core, -0.068f, 0.188f, -0.068f, 0.122f, -0.050f, 0.076f, -0.020f, 0.068f, 10, 0.0035f, 0.0095f, 0.0130f, 0.96f);
        addCubicBezierVarDual(core, -0.020f, 0.068f,  0.012f, 0.092f,  0.024f, 0.155f,  0.024f, 0.242f, 12, 0.0130f, 0.0105f, 0.0035f, 0.96f);

        // Left curling spray hook + detached droplet
        addCubicBezierVarDual(core, -0.072f, 0.025f, -0.105f, 0.115f, -0.195f, 0.108f, -0.185f, 0.042f, 12, 0.0130f, 0.0110f, 0.0075f, 0.95f);
        addCubicBezierVarDual(core, -0.185f, 0.042f, -0.180f, 0.010f, -0.140f, 0.015f, -0.112f, 0.028f, 8,  0.0075f, 0.0065f, 0.0035f, 0.90f);
        addDiamond(core, -0.198f, 0.072f, 0.012f, TIER_CORE, 0.95f);

        // Right sweeping S-crest & tight top-right spiral + detached bottom droplet
        addCubicBezierVarDual(core,  0.078f, -0.175f,  0.155f, -0.095f,  0.095f,  0.005f,  0.125f,  0.088f, 14, 0.0065f, 0.0145f, 0.0125f, 0.96f);
        addCubicBezierVarDual(core,  0.125f,  0.088f,  0.168f,  0.122f,  0.215f,  0.068f,  0.162f,  0.018f, 12, 0.0125f, 0.0090f, 0.0040f, 0.94f);
        addDiamond(core,  0.105f, -0.195f, 0.012f, TIER_CORE, 0.95f);

        return new CircleTemplate(outer, mid, core);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 5. EARTH CIRCLE (Heavy Chiseled Double Rim, Tectonic Rune Band, 4 Amber
    //    Medallions, Hexagon + Crystal Octagram Lattice, 3-Peak Mountain Crag)
    // ═══════════════════════════════════════════════════════════════════════════
    private static CircleTemplate buildEarthTemplate() {
        LayerMesh outer = new LayerMesh();
        LayerMesh mid   = new LayerMesh();
        LayerMesh core  = new LayerMesh();

        // Heavy double-beveled outer rim (r = 0.970 & 0.925) + segmented inner tectonic ring (r = 0.745)
        addDualRing(outer, 0f, 0f, 0.970f, 0.016f, 84, 0.98f);
        addDualRing(outer, 0f, 0f, 0.925f, 0.010f, 76, 0.88f);
        for (int seg = 0; seg < 24; seg++) {
            float a0 = (TWO_PI * seg) / 24f + 0.03f;
            float a1 = (TWO_PI * (seg + 1)) / 24f - 0.03f;
            addDualArc(outer, 0f, 0f, 0.745f, 0.010f, a0, a1, 3, 0.90f);
        }
        addRuneScriptBand(outer, 0.785f, 0.892f, 36, 707, 0.0085f, 0.94f);

        // Interlaced Hexagon + Tilted Crystal Octagram Lattice (r = 0.56) + Inner Geode Ring (r = 0.305)
        addDualPolygon(mid, 0f, 0f, 0.575f, 6, PI / 6f, 0.013f, 0.94f);
        addDualPolygon(mid, 0f, 0f, 0.525f, 4, PI / 4f, 0.012f, 0.92f);
        addDualPolygon(mid, 0f, 0f, 0.525f, 4, PI / 12f, 0.011f, 0.88f);
        addDualPolygon(mid, 0f, 0f, 0.525f, 4, -PI / 12f, 0.011f, 0.88f);
        addDualRing(mid, 0f, 0f, 0.305f, 0.013f, 48, 0.96f);
        addRing(mid, 0f, 0f, 0.275f, 0.0045f, 40, TIER_SECONDARY, 0.42f);
        // Chamfered corner-starlets & mineral-crystal cross-ties on hexagon vertices
        for (int v = 0; v < 6; v++) {
            float va = (PI / 6f) + v * (PI / 3f);
            addStarlet(mid, Mth.cos(va) * 0.575f, Mth.sin(va) * 0.575f, 0.024f, 0.0045f, TIER_CORE, 0.88f);
            addRadialTick(mid, va, 0.312f, 0.475f, 0.0045f, TIER_SECONDARY, 0.52f);
        }

        // 4 Cardinal Amber Double-Medallions (r = 0.595, radius 0.092)
        for (int q = 0; q < 4; q++) {
            float a = q * HALF_PI;
            float mx = Mth.cos(a) * 0.595f;
            float my = Mth.sin(a) * 0.595f;
            addDualRing(mid, mx, my, 0.092f, 0.012f, 28, 0.98f);
            addRing(mid, mx, my, 0.072f, 0.007f, 22, TIER_CORE, 0.88f);
            addMedallionGlyph(mid, mx, my, 0.044f, q + 2, 0.0085f);
        }

        // Central 3-Plate Cracked Earth Symbol (faithful to earth_element_symbole.png: 3 solid faceted plates + Y-fissure + glowing ore veins)
        // 1. Top Plate: tall faceted peak + vertical glowing crystal vein with 2 bottom side-spurs
        addFilledFacetPlate(core,
                new float[]{ -0.092f, -0.052f, -0.012f,  0.032f,  0.055f,  0.055f,  0.015f, -0.022f, -0.045f, -0.082f },
                new float[]{  0.065f,  0.148f,  0.238f,  0.188f,  0.115f,  0.042f,  0.020f,  0.020f,  0.045f,  0.055f },
                0.38f, 0.0075f, 0.96f);
        addLineDual(core, -0.012f, 0.058f, -0.012f, 0.190f, 0.0080f, 1.0f);
        addDiamond(core, -0.036f, 0.052f, 0.011f, TIER_CORE, 0.95f);
        addDiamond(core,  0.026f, 0.044f, 0.011f, TIER_CORE, 0.95f);

        // 2. Bottom-Left Plate: upper-left peak, curved-faceted outer rim, branched glowing crystal vein
        addFilledFacetPlate(core,
                new float[]{ -0.152f, -0.195f, -0.195f, -0.145f, -0.045f, -0.025f, -0.055f, -0.045f, -0.105f, -0.125f },
                new float[]{  0.112f,  0.038f, -0.075f, -0.175f, -0.195f, -0.115f, -0.055f, -0.005f,  0.025f,  0.095f },
                0.38f, 0.0075f, 0.96f);
        addCubicBezierDual(core, -0.148f, -0.135f, -0.128f, -0.095f, -0.115f, -0.055f, -0.110f, -0.018f, 8, 0.0075f, 1.0f);
        addLineDual(core, -0.128f, -0.005f, -0.128f, 0.055f, 0.0070f, 0.98f);
        addDiamond(core, -0.095f, 0.002f, 0.010f, TIER_CORE, 0.95f);

        // 3. Bottom-Right Plate: tall upper-right spike, curved-faceted outer rim, 2 glowing crystal veins (diagonal + L-vein)
        addFilledFacetPlate(core,
                new float[]{  0.095f,  0.122f,  0.168f,  0.202f,  0.165f,  0.088f, -0.008f,  0.015f,  0.055f,  0.078f },
                new float[]{  0.145f,  0.088f,  0.055f, -0.055f, -0.155f, -0.195f, -0.195f, -0.115f, -0.035f,  0.045f },
                0.38f, 0.0075f, 0.96f);
        addLineDual(core, 0.115f, 0.068f, 0.165f, -0.058f, 0.0075f, 1.0f);
        addLineDual(core, 0.042f, -0.128f, 0.088f, -0.128f, 0.0070f, 0.98f);
        addLineDual(core, 0.088f, -0.128f, 0.088f, -0.068f, 0.0070f, 0.98f);
        addDiamond(core, 0.092f, 0.105f, 0.010f, TIER_CORE, 0.95f);

        return new CircleTemplate(outer, mid, core);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 6. NATURE CIRCLE (Double Sylvan Rune Bands, 16-Leaf Interlaced Vine Wreath,
    //    4 Botanical Florets, Inner Sanctuary Ring, Veined World-Tree Oak Leaf)
    // ═══════════════════════════════════════════════════════════════════════════
    private static CircleTemplate buildNatureTemplate() {
        LayerMesh outer = new LayerMesh();
        LayerMesh mid   = new LayerMesh();
        LayerMesh core  = new LayerMesh();

        // Double concentric sylvan rune bands (r = 0.965, 0.825, 0.685)
        addDualRing(outer, 0f, 0f, 0.965f, 0.013f, 84, 0.96f);
        addDualRing(outer, 0f, 0f, 0.825f, 0.010f, 76, 0.90f);
        addDualRing(outer, 0f, 0f, 0.685f, 0.012f, 72, 0.94f);
        addRuneScriptBand(outer, 0.850f, 0.940f, 42, 808, 0.0068f, 0.92f);
        addRuneScriptBand(outer, 0.710f, 0.800f, 34, 909, 0.0065f, 0.88f);

        // 16-Leaf Interwoven Botanical Vine Wreath (r = 0.39 .. 0.65)
        int leaves = 16;
        for (int i = 0; i < leaves; i++) {
            float a0 = (TWO_PI * i) / leaves;
            float a1 = a0 + (TWO_PI / leaves) * 1.18f;
            float rBase = (i % 2 == 0) ? 0.41f : 0.63f;
            float rTip  = (i % 2 == 0) ? 0.63f : 0.41f;
            addBotanicalLeaf(mid,
                    Mth.cos(a0) * rBase, Mth.sin(a0) * rBase,
                    Mth.cos(a1) * rTip,  Mth.sin(a1) * rTip,
                    0.042f, 0.008f, 0.88f);
        }

        // 4 Cardinal Botanical Medallions (r = 0.535, radius 0.076) + Inner Ring (r = 0.355)
        for (int q = 0; q < 4; q++) {
            float a = q * HALF_PI;
            float mx = Mth.cos(a) * 0.535f;
            float my = Mth.sin(a) * 0.535f;
            addDualRing(mid, mx, my, 0.076f, 0.010f, 26, 0.96f);
            addStarlet(mid, mx, my, 0.044f, 0.008f, TIER_CORE, 0.94f);
            addRadialTick(mid, a, 0.360f, 0.455f, 0.0045f, TIER_SECONDARY, 0.55f);

            // 4-petal botanical blossom tucked at the 45-deg diagonal gaps outside the wreath
            float ba = a + (PI * 0.25f);
            addStarlet(mid, Mth.cos(ba) * 0.648f, Mth.sin(ba) * 0.648f, 0.026f, 0.0055f, TIER_CORE, 0.90f);
            addDiamond(mid, Mth.cos(ba) * 0.395f, Mth.sin(ba) * 0.395f, 0.010f, TIER_SECONDARY, 0.78f);
        }
        addDualRing(mid, 0f, 0f, 0.355f, 0.011f, 52, 0.95f);
        addRing(mid, 0f, 0f, 0.325f, 0.0040f, 44, TIER_SECONDARY, 0.42f);

        // Central Sculpted Veined Oak Leaf (faithful to nature_element_symbole.png: filled glowing lobes separated by negative-space stem & veins)
        addDetailedNatureOakLeaf(core);

        return new CircleTemplate(outer, mid, core);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // Smooth Vector Primitive Builders (Rings, Arcs, Runes, Stars, Sculpted Curves)
    // ═══════════════════════════════════════════════════════════════════════════

    private static void addDualRing(LayerMesh m, float cx, float cy, float rad, float halfW, int segs, float alpha) {
        if (buildingLod) {
            addRing(m, cx, cy, rad, halfW * 1.15f, Math.max(12, segs / 3), TIER_PRIMARY, alpha);
            return;
        }
        addRing(m, cx, cy, rad, halfW, segs, TIER_PRIMARY, alpha);
        addRing(m, cx, cy, rad, halfW * 0.42f, segs, TIER_CORE, Math.min(1f, alpha * 1.05f));
    }

    private static void addRing(LayerMesh m, float cx, float cy, float rad, float halfW, int segs, int tier, float alpha) {
        addArc(m, cx, cy, rad, halfW, 0f, TWO_PI, segs, tier, alpha);
    }

    private static void addDualArc(LayerMesh m, float cx, float cy, float rad, float halfW,
                                   float a0, float a1, int segs, float alpha) {
        if (buildingLod) {
            addArc(m, cx, cy, rad, halfW * 1.15f, a0, a1, Math.max(4, segs / 3), TIER_PRIMARY, alpha);
            return;
        }
        addArc(m, cx, cy, rad, halfW, a0, a1, segs, TIER_PRIMARY, alpha);
        addArc(m, cx, cy, rad, halfW * 0.42f, a0, a1, segs, TIER_CORE, Math.min(1f, alpha * 1.05f));
    }

    private static void addArc(LayerMesh m, float cx, float cy, float rad, float halfW,
                               float aStart, float aEnd, int segs, int tier, float alpha) {
        int actualSegs = buildingLod ? Math.max(4, segs / 3) : segs;
        float rIn = Math.max(0.001f, rad - halfW);
        float rOut = rad + halfW;
        for (int i = 0; i < actualSegs; i++) {
            float t0 = Mth.lerp((float) i / actualSegs, aStart, aEnd);
            float t1 = Mth.lerp((float) (i + 1) / actualSegs, aStart, aEnd);
            float c0 = Mth.cos(t0), s0 = Mth.sin(t0);
            float c1 = Mth.cos(t1), s1 = Mth.sin(t1);
            m.addQuad(
                    cx + c0 * rIn,  cy + s0 * rIn,
                    cx + c0 * rOut, cy + s0 * rOut,
                    cx + c1 * rOut, cy + s1 * rOut,
                    cx + c1 * rIn,  cy + s1 * rIn,
                    tier, alpha);
        }
    }

    private static void addLineDual(LayerMesh m, float x0, float y0, float x1, float y1, float halfW, float alpha) {
        if (buildingLod) {
            addLine(m, x0, y0, x1, y1, halfW * 1.15f, TIER_PRIMARY, alpha);
            return;
        }
        addLine(m, x0, y0, x1, y1, halfW, TIER_PRIMARY, alpha);
        addLine(m, x0, y0, x1, y1, halfW * 0.42f, TIER_CORE, Math.min(1f, alpha * 1.05f));
    }

    private static void addLine(LayerMesh m, float x0, float y0, float x1, float y1, float halfW, int tier, float alpha) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1e-5f) return;
        float px = (-dy / len) * halfW;
        float py = ( dx / len) * halfW;
        m.addQuad(
                x0 - px, y0 - py,
                x0 + px, y0 + py,
                x1 + px, y1 + py,
                x1 - px, y1 - py,
                tier, alpha);
    }

    private static void addDoublePolygon(LayerMesh m, float cx, float cy, float rad, int sides, float rot,
                                         float bandHalfGap, float strokeHalfW, float alpha) {
        // Exact miter-offset radii so both inner and outer parallel polygon bands meet cleanly at every vertex!
        float sinHalfCorner = Math.max(0.20f, Mth.sin(HALF_PI - PI / sides));
        float radialOffset = bandHalfGap / sinHalfCorner;
        addDualPolygon(m, cx, cy, rad + radialOffset, sides, rot, strokeHalfW, alpha);
        addDualPolygon(m, cx, cy, Math.max(0.01f, rad - radialOffset), sides, rot, strokeHalfW, alpha);
    }

    private static void addDoubleStar(LayerMesh m, float cx, float cy, float rad, int points, int step, float rot,
                                      float bandHalfGap, float strokeHalfW, float alpha) {
        // Interior half-angle at a {p/q} star point is PI/2 - q*PI/p
        float interiorHalfAngle = HALF_PI - (step * PI) / points;
        float sinHalfCorner = Math.max(0.20f, Mth.sin(interiorHalfAngle));
        float radialOffset = bandHalfGap / sinHalfCorner;
        addDualStar(m, cx, cy, rad + radialOffset, points, step, rot, strokeHalfW, alpha);
        addDualStar(m, cx, cy, Math.max(0.01f, rad - radialOffset), points, step, rot, strokeHalfW, alpha);
    }

    private static void addDualStar(LayerMesh m, float cx, float cy, float rad, int points, int step, float rot,
                                    float halfW, float alpha) {
        float[] xs = new float[points];
        float[] ys = new float[points];
        for (int i = 0; i < points; i++) {
            float a = rot + (TWO_PI * ((i * step) % points)) / points;
            xs[i] = cx + Mth.cos(a) * rad;
            ys[i] = cy + Mth.sin(a) * rad;
        }
        addMiteredPolylineDual(m, xs, ys, points, true, halfW, alpha);
    }

    private static void addDualPolygon(LayerMesh m, float cx, float cy, float rad, int sides, float rot,
                                       float halfW, float alpha) {
        float[] xs = new float[sides];
        float[] ys = new float[sides];
        for (int i = 0; i < sides; i++) {
            float a = rot + (TWO_PI * i) / sides;
            xs[i] = cx + Mth.cos(a) * rad;
            ys[i] = cy + Mth.sin(a) * rad;
        }
        addMiteredPolylineDual(m, xs, ys, sides, true, halfW, alpha);
    }

    private static void addMiteredPolylineDual(LayerMesh m, float[] xs, float[] ys, int count,
                                               boolean closed, float halfW, float alpha) {
        addMiteredPolyline(m, xs, ys, count, closed, halfW, TIER_PRIMARY, alpha);
        addMiteredPolyline(m, xs, ys, count, closed, halfW * 0.42f, TIER_CORE, Math.min(1f, alpha * 1.05f));
    }

    private static void addMiteredPolyline(LayerMesh m, float[] xs, float[] ys, int count,
                                           boolean closed, float halfW, int tier, float alpha) {
        if (count < 2) return;
        float[] inX = new float[count];
        float[] inY = new float[count];
        float[] outX = new float[count];
        float[] outY = new float[count];

        computeMiteredVertices(xs, ys, null, halfW, count, closed, inX, inY, outX, outY);

        int segCount = closed ? count : count - 1;
        for (int i = 0; i < segCount; i++) {
            int j = (i + 1) % count;
            m.addQuad(inX[i], inY[i], outX[i], outY[i], outX[j], outY[j], inX[j], inY[j], tier, alpha);
        }
    }

    private static void addMiteredPolylineVarDual(LayerMesh m, float[] xs, float[] ys, float[] halfWs,
                                                  int count, boolean closed, float alpha) {
        addMiteredPolylineVar(m, xs, ys, halfWs, count, closed, TIER_PRIMARY, alpha);
        float[] coreWs = new float[count];
        for (int i = 0; i < count; i++) {
            coreWs[i] = halfWs[i] * 0.42f;
        }
        addMiteredPolylineVar(m, xs, ys, coreWs, count, closed, TIER_CORE, Math.min(1f, alpha * 1.05f));
    }

    private static void addMiteredPolylineVar(LayerMesh m, float[] xs, float[] ys, float[] halfWs,
                                              int count, boolean closed, int tier, float alpha) {
        if (count < 2) return;
        float[] inX = new float[count];
        float[] inY = new float[count];
        float[] outX = new float[count];
        float[] outY = new float[count];

        computeMiteredVertices(xs, ys, halfWs, 0f, count, closed, inX, inY, outX, outY);

        int segCount = closed ? count : count - 1;
        for (int i = 0; i < segCount; i++) {
            int j = (i + 1) % count;
            m.addQuad(inX[i], inY[i], outX[i], outY[i], outX[j], outY[j], inX[j], inY[j], tier, alpha);
        }
    }

    private static void computeMiteredVertices(float[] xs, float[] ys, float[] halfWs, float fixedHalfW,
                                               int count, boolean closed,
                                               float[] inX, float[] inY, float[] outX, float[] outY) {
        for (int i = 0; i < count; i++) {
            float hw = halfWs != null ? halfWs[i] : fixedHalfW;
            boolean hasPrev = closed || i > 0;
            boolean hasNext = closed || i < count - 1;

            float d0x = 0f, d0y = 0f, d1x = 0f, d1y = 0f;
            if (hasPrev) {
                int p = (i - 1 + count) % count;
                float dx = xs[i] - xs[p], dy = ys[i] - ys[p];
                float len = Mth.sqrt(dx * dx + dy * dy);
                if (len > 1e-6f) { d0x = dx / len; d0y = dy / len; }
            }
            if (hasNext) {
                int n = (i + 1) % count;
                float dx = xs[n] - xs[i], dy = ys[n] - ys[i];
                float len = Mth.sqrt(dx * dx + dy * dy);
                if (len > 1e-6f) { d1x = dx / len; d1y = dy / len; }
            }

            float nx, ny;
            if (hasPrev && hasNext) {
                float n0x = -d0y, n0y = d0x;
                float n1x = -d1y, n1y = d1x;
                float mx = n0x + n1x, my = n0y + n1y;
                float mLen = Mth.sqrt(mx * mx + my * my);
                if (mLen > 1e-5f) {
                    mx /= mLen; my /= mLen;
                    float dot = Math.max(0.24f, mx * n0x + my * n0y);
                    float miterScale = hw / dot;
                    nx = mx * miterScale;
                    ny = my * miterScale;
                } else {
                    nx = n0x * hw;
                    ny = n0y * hw;
                }
            } else if (hasNext) {
                nx = -d1y * hw;
                ny = d1x * hw;
            } else {
                nx = -d0y * hw;
                ny = d0x * hw;
            }

            inX[i] = xs[i] - nx;
            inY[i] = ys[i] - ny;
            outX[i] = xs[i] + nx;
            outY[i] = ys[i] + ny;
        }
    }

    private static void addDiamond(LayerMesh m, float cx, float cy, float r, int tier, float alpha) {
        m.addQuad(cx, cy + r, cx + r, cy, cx, cy - r, cx - r, cy, tier, alpha);
    }

    private static void addStarlet(LayerMesh m, float cx, float cy, float arm, float halfW, int tier, float alpha) {
        m.addQuad(cx, cy + arm, cx + halfW, cy, cx, cy - arm, cx - halfW, cy, tier, alpha);
        m.addQuad(cx + arm, cy, cx, cy + halfW, cx - arm, cy, cx, cy - halfW, tier, alpha);
    }

    private static void addRadialTick(LayerMesh m, float angle, float r0, float r1, float halfW, int tier, float alpha) {
        float c = Mth.cos(angle), s = Mth.sin(angle);
        addLine(m, c * r0, s * r0, c * r1, s * r1, halfW, tier, alpha);
    }

    /**
     * Generates a rich ring of crisp calligraphic Futhark/Alchemical-inspired vector rune characters
     * oriented radially around the circle band {@code [rInner .. rOuter]}.
     */
    private static void addRuneScriptBand(LayerMesh m, float rInner, float rOuter,
                                          int count, int seed, float strokeW, float alpha) {
        float midR = 0.5f * (rInner + rOuter);
        float halfH = 0.42f * (rOuter - rInner);
        float halfCharW = halfH * 0.58f;

        // Fine astronomical degree-tick ring along outer edge of rune band
        int tickCount = buildingLod ? 24 : 72;
        for (int t = 0; t < tickCount; t++) {
            float ta = (TWO_PI * t) / tickCount;
            boolean major = (t % 6 == 0);
            float tLen = major ? (rOuter - rInner) * 0.18f : (rOuter - rInner) * 0.09f;
            addRadialTick(m, ta, rOuter - tLen, rOuter, strokeW * (major ? 0.65f : 0.40f),
                    major ? TIER_CORE : TIER_SECONDARY, alpha * (major ? 0.72f : 0.42f));
        }

        int runeStep = buildingLod ? 2 : 1;
        for (int i = 0; i < count; i += runeStep) {
            float ang = (TWO_PI * i) / count;
            // Local tangent basis at angle: radial out = (cos, sin), tangent = (-sin, cos)
            float rx = Mth.cos(ang), ry = Mth.sin(ang);
            float tx = -ry, ty = rx;
            float cx = rx * midR, cy = ry * midR;

            int glyphType = Math.floorMod(seed * 31 + i * 17 + (i / 3) * 7, 10);
            emitRuneGlyphOriented(m, cx, cy, tx * halfCharW, ty * halfCharW, rx * halfH, ry * halfH,
                    glyphType, strokeW, alpha);
            // Word-group divider dots every 4th rune
            if (i % 4 == 0) {
                float divA = ang + (PI / count);
                addDiamond(m, Mth.cos(divA) * midR, Mth.sin(divA) * midR, strokeW * 1.45f, TIER_CORE, alpha * 0.85f);
            }
        }
    }

    private static void addArcRuneCluster(LayerMesh m, float centerAng, float rMid, float spanRad,
                                          int count, int seed, float strokeW) {
        for (int i = 0; i < count; i++) {
            float f = count == 1 ? 0.5f : (float) i / (count - 1);
            float ang = centerAng + (f - 0.5f) * spanRad;
            float rx = Mth.cos(ang), ry = Mth.sin(ang);
            float tx = -ry, ty = rx;
            emitRuneGlyphOriented(m, rx * rMid, ry * rMid, tx * 0.018f, ty * 0.018f, rx * 0.028f, ry * 0.028f,
                    (seed + i * 3) & 7, strokeW, 0.88f);
        }
    }

    private static void emitRuneGlyphOriented(LayerMesh m, float cx, float cy,
                                              float ux, float uy, float vx, float vy,
                                              int glyph, float w, float alpha) {
        switch (glyph) {
            case 0 -> { // Fehu / F-rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.5f, -1.0f, -0.5f,  1.0f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.5f,  0.2f,  0.7f,  0.95f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.5f, -0.35f, 0.55f, 0.35f, w, TIER_PRIMARY, alpha);
            }
            case 1 -> { // Algiz / Trident rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f, -1.0f,  0.0f,  1.0f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f,  0.15f, -0.75f, 0.95f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f,  0.15f,  0.75f, 0.95f, w, TIER_PRIMARY, alpha);
            }
            case 2 -> { // Othala / Diamond-leg rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f,  0.95f,  0.7f,  0.2f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.7f,  0.2f,  -0.55f, -0.95f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f,  0.95f, -0.7f,  0.2f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.7f,  0.2f,   0.55f, -0.95f, w, TIER_PRIMARY, alpha);
            }
            case 3 -> { // Sowilo / Lightning S-rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.6f,  0.95f,  0.6f,  0.15f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.6f,  0.15f, -0.6f, -0.15f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.6f, -0.15f,  0.6f, -0.95f, w, TIER_CORE, alpha);
            }
            case 4 -> { // Colon separator + vertical stave
                addDiamond(m, cx + vx * 0.55f, cy + vy * 0.55f, w * 1.6f, TIER_CORE, alpha);
                addDiamond(m, cx - vx * 0.55f, cy - vy * 0.55f, w * 1.6f, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, 0.55f, -0.85f, 0.55f, 0.85f, w * 0.85f, TIER_SECONDARY, alpha);
            }
            case 5 -> { // Raido / R-rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.55f, -1.0f, -0.55f,  1.0f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.55f,  0.95f,  0.6f,  0.35f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.6f,   0.35f, -0.55f, -0.1f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.35f, -0.1f,   0.65f, -0.95f, w, TIER_CORE, alpha);
            }
            case 6 -> { // Dagaz / Hourglass rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.65f, -0.9f, -0.65f,  0.9f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.65f, -0.9f,  0.65f,  0.9f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.65f,  0.9f,  0.65f, -0.9f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.65f, -0.9f,  0.65f,  0.9f, w, TIER_CORE, alpha);
            }
            case 7 -> { // Tiwaz / Spear-up rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f, -1.0f,  0.0f, 0.95f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f,  0.95f, -0.7f, 0.25f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f,  0.95f,  0.7f, 0.25f, w, TIER_PRIMARY, alpha);
            }
            case 8 -> { // Ingwaz / Lantern-diamond rune
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f,  0.95f,  0.6f,  0.15f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.6f,  0.15f,  0.0f, -0.65f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.0f, -0.65f, -0.6f,  0.15f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.6f,  0.15f,  0.0f,  0.95f, w, TIER_CORE, alpha);
                addDiamond(m, cx - vx * 0.85f, cy - vy * 0.85f, w * 1.35f, TIER_CORE, alpha);
            }
            default -> { // Berkano / Twin-peak rune with serif
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.55f, -1.0f, -0.55f, 1.0f, w, TIER_CORE, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.55f,  1.0f,  0.55f, 0.50f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.55f,  0.50f, -0.55f, 0.0f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy, -0.55f,  0.0f,  0.55f, -0.50f, w, TIER_PRIMARY, alpha);
                addOrientedStroke(m, cx, cy, ux, uy, vx, vy,  0.55f, -0.50f, -0.55f, -1.0f, w, TIER_CORE, alpha);
            }
        }
    }

    private static void addOrientedStroke(LayerMesh m, float cx, float cy,
                                          float ux, float uy, float vx, float vy,
                                          float lx0, float ly0, float lx1, float ly1,
                                          float halfW, int tier, float alpha) {
        addLine(m,
                cx + ux * lx0 + vx * ly0, cy + uy * lx0 + vy * ly0,
                cx + ux * lx1 + vx * ly1, cy + uy * lx1 + vy * ly1,
                halfW, tier, alpha);
    }

    private static void addMedallionGlyph(LayerMesh m, float cx, float cy, float size, int variant, float w) {
        addRing(m, cx, cy, size * 1.18f, w * 0.45f, 16, TIER_SECONDARY, 0.55f);
        for (int k = 0; k < 4; k++) {
            float ka = k * HALF_PI;
            addLine(m,
                    cx + Mth.cos(ka) * (size * 1.08f), cy + Mth.sin(ka) * (size * 1.08f),
                    cx + Mth.cos(ka) * (size * 1.32f), cy + Mth.sin(ka) * (size * 1.32f),
                    w * 0.45f, TIER_CORE, 0.72f);
        }
        emitRuneGlyphOriented(m, cx, cy, size * 0.75f, 0f, 0f, size, variant % 10, w, 0.98f);
    }

    private static void addWavyRadialRay(LayerMesh m, float baseAngle, float rStart, float rEnd,
                                         float waveAmpRad, float baseHalfW, int segs, float alpha) {
        float[] xs = new float[segs + 1];
        float[] ys = new float[segs + 1];
        float[] ws = new float[segs + 1];
        xs[0] = Mth.cos(baseAngle) * rStart;
        ys[0] = Mth.sin(baseAngle) * rStart;
        ws[0] = baseHalfW;
        for (int s = 1; s <= segs; s++) {
            float f = (float) s / segs;
            float r = Mth.lerp(f, rStart, rEnd);
            float ang = baseAngle + Mth.sin(f * TWO_PI) * waveAmpRad * (1.0f - 0.3f * f);
            xs[s] = Mth.cos(ang) * r;
            ys[s] = Mth.sin(ang) * r;
            ws[s] = Math.max(0.002f, baseHalfW * (1.0f - 0.78f * f));
        }
        addMiteredPolylineVarDual(m, xs, ys, ws, segs + 1, false, alpha);
    }

    private static void addTaperedRadialSpike(LayerMesh m, float angle, float rStart, float rEnd,
                                              float baseHalfW, int tier, float alpha) {
        float c = Mth.cos(angle), s = Mth.sin(angle);
        float px = -s * baseHalfW, py = c * baseHalfW;
        float x0 = c * rStart, y0 = s * rStart;
        float x1 = c * rEnd,   y1 = s * rEnd;
        m.addQuad(x0 - px, y0 - py, x0 + px, y0 + py, x1, y1, x1, y1, tier, alpha);
    }

    private static void addCurvedThorn(LayerMesh m, float baseAngle, float rStart, float rEnd,
                                       float sweepAngle, float baseHalfW, int tier, float alpha) {
        int segs = 4;
        float[] xs = new float[segs + 1];
        float[] ys = new float[segs + 1];
        float[] ws = new float[segs + 1];
        xs[0] = Mth.cos(baseAngle) * rStart;
        ys[0] = Mth.sin(baseAngle) * rStart;
        ws[0] = baseHalfW;
        for (int s = 1; s <= segs; s++) {
            float f = (float) s / segs;
            float ang = baseAngle + f * f * sweepAngle;
            float rad = Mth.lerp(f, rStart, rEnd);
            xs[s] = Mth.cos(ang) * rad;
            ys[s] = Mth.sin(ang) * rad;
            ws[s] = Math.max(0.002f, baseHalfW * (1.0f - 0.8f * f));
        }
        addMiteredPolylineVar(m, xs, ys, ws, segs + 1, false, tier, alpha);
    }

    private static void addCubicBezierDual(LayerMesh m,
                                           float x0, float y0, float x1, float y1,
                                           float x2, float y2, float x3, float y3,
                                           int segs, float halfW, float alpha) {
        addCubicBezier(m, x0, y0, x1, y1, x2, y2, x3, y3, segs, halfW, TIER_PRIMARY, alpha);
        addCubicBezier(m, x0, y0, x1, y1, x2, y2, x3, y3, segs, halfW * 0.42f, TIER_CORE, Math.min(1f, alpha * 1.05f));
    }

    private static void addCubicBezier(LayerMesh m,
                                       float x0, float y0, float x1, float y1,
                                       float x2, float y2, float x3, float y3,
                                       int segs, float halfW, int tier, float alpha) {
        float[] xs = new float[segs + 1];
        float[] ys = new float[segs + 1];
        for (int i = 0; i <= segs; i++) {
            float t = (float) i / segs;
            float u = 1.0f - t;
            float uu = u * u, tt = t * t;
            float uuu = uu * u, ttt = tt * t;
            xs[i] = uuu * x0 + 3.0f * uu * t * x1 + 3.0f * u * tt * x2 + ttt * x3;
            ys[i] = uuu * y0 + 3.0f * uu * t * y1 + 3.0f * u * tt * y2 + ttt * y3;
        }
        addMiteredPolyline(m, xs, ys, segs + 1, false, halfW, tier, alpha);
    }

    private static void addSmoothClosedSplineDual(LayerMesh m, float[] ctrlX, float[] ctrlY,
                                                  int segsPerSpan, float halfW, float alpha) {
        int n = ctrlX.length;
        int total = n * segsPerSpan;
        float[] xs = new float[total];
        float[] ys = new float[total];
        int idx = 0;
        for (int i = 0; i < n; i++) {
            float x0 = ctrlX[(i - 1 + n) % n], y0 = ctrlY[(i - 1 + n) % n];
            float x1 = ctrlX[i],               y1 = ctrlY[i];
            float x2 = ctrlX[(i + 1) % n],     y2 = ctrlY[(i + 1) % n];
            float x3 = ctrlX[(i + 2) % n],     y3 = ctrlY[(i + 2) % n];
            for (int s = 0; s < segsPerSpan; s++) {
                float t = (float) s / segsPerSpan;
                float t2 = t * t, t3 = t2 * t;
                xs[idx] = 0.5f * ((2f * x1) + (-x0 + x2) * t + (2f * x0 - 5f * x1 + 4f * x2 - x3) * t2 + (-x0 + 3f * x1 - 3f * x2 + x3) * t3);
                ys[idx] = 0.5f * ((2f * y1) + (-y0 + y2) * t + (2f * y0 - 5f * y1 + 4f * y2 - y3) * t2 + (-y0 + 3f * y1 - 3f * y2 + y3) * t3);
                idx++;
            }
        }
        addMiteredPolylineDual(m, xs, ys, total, true, halfW, alpha);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // Concave Polygon Ear-Clipping Filler & Detailed Emblem Builders
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Fills an arbitrary simple (possibly concave) 2D polygon with non-overlapping triangles
     * using ear-clipping. Runs once at static template initialization.
     */
    private static void addFilledPolygon(LayerMesh m, float[] xs, float[] ys, int tier, float alpha) {
        int n = xs.length;
        if (n < 3) return;

        // Compute signed area to normalize winding to CCW
        float area2 = 0f;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area2 += xs[i] * ys[j] - xs[j] * ys[i];
        }
        if (Math.abs(area2) < 1e-7f) return;

        int[] idx = new int[n];
        if (area2 > 0f) {
            for (int i = 0; i < n; i++) idx[i] = i;
        } else {
            for (int i = 0; i < n; i++) idx[i] = n - 1 - i;
        }

        int rem = n;
        int guard = 0;
        int i = 0;
        while (rem > 3 && guard < rem * rem + 16) {
            guard++;
            int iPrev = (i - 1 + rem) % rem;
            int iCurr = i % rem;
            int iNext = (i + 1) % rem;

            int a = idx[iPrev], b = idx[iCurr], c = idx[iNext];
            float cross = (xs[b] - xs[a]) * (ys[c] - ys[a]) - (ys[b] - ys[a]) * (xs[c] - xs[a]);
            if (cross > 1e-7f && !anyPointInTri(xs, ys, idx, rem, a, b, c, iPrev, iCurr, iNext)) {
                m.addQuad(xs[a], ys[a], xs[b], ys[b], xs[c], ys[c], xs[c], ys[c], tier, alpha);
                for (int k = iCurr; k < rem - 1; k++) idx[k] = idx[k + 1];
                rem--;
                i = iCurr % rem;
                guard = 0;
            } else {
                i = (i + 1) % rem;
            }
        }
        if (rem == 3) {
            int a = idx[0], b = idx[1], c = idx[2];
            m.addQuad(xs[a], ys[a], xs[b], ys[b], xs[c], ys[c], xs[c], ys[c], tier, alpha);
        }
    }

    private static boolean anyPointInTri(float[] xs, float[] ys, int[] idx, int rem,
                                         int a, int b, int c, int skip0, int skip1, int skip2) {
        float ax = xs[a], ay = ys[a], bx = xs[b], by = ys[b], cx = xs[c], cy = ys[c];
        for (int k = 0; k < rem; k++) {
            if (k == skip0 || k == skip1 || k == skip2) continue;
            int p = idx[k];
            float px = xs[p], py = ys[p];
            float c1 = (bx - ax) * (py - ay) - (by - ay) * (px - ax);
            float c2 = (cx - bx) * (py - by) - (cy - by) * (px - bx);
            float c3 = (ax - cx) * (py - cy) - (ay - cy) * (px - cx);
            if (c1 >= -1e-6f && c2 >= -1e-6f && c3 >= -1e-6f) return true;
        }
        return false;
    }

    /**
     * Fills a closed spline contour (non-overlapping) and strokes its crisp dual-tier rim.
     */
    private static void addFilledSplinePlate(LayerMesh m, float[] ctrlX, float[] ctrlY,
                                             int segsPerSpan, float fillAlpha, float rimHalfW, float rimAlpha) {
        int n = ctrlX.length;
        int total = n * segsPerSpan;
        float[] xs = new float[total];
        float[] ys = new float[total];
        int idx = 0;
        for (int i = 0; i < n; i++) {
            float x0 = ctrlX[(i - 1 + n) % n], y0 = ctrlY[(i - 1 + n) % n];
            float x1 = ctrlX[i],               y1 = ctrlY[i];
            float x2 = ctrlX[(i + 1) % n],     y2 = ctrlY[(i + 1) % n];
            float x3 = ctrlX[(i + 2) % n],     y3 = ctrlY[(i + 2) % n];
            for (int s = 0; s < segsPerSpan; s++) {
                float t = (float) s / segsPerSpan;
                float t2 = t * t, t3 = t2 * t;
                xs[idx] = 0.5f * ((2f * x1) + (-x0 + x2) * t + (2f * x0 - 5f * x1 + 4f * x2 - x3) * t2 + (-x0 + 3f * x1 - 3f * x2 + x3) * t3);
                ys[idx] = 0.5f * ((2f * y1) + (-y0 + y2) * t + (2f * y0 - 5f * y1 + 4f * y2 - y3) * t2 + (-y0 + 3f * y1 - 3f * y2 + y3) * t3);
                idx++;
            }
        }
        addFilledPolygon(m, xs, ys, TIER_PRIMARY, fillAlpha);
        addMiteredPolylineDual(m, xs, ys, total, true, rimHalfW, rimAlpha);
    }

    /**
     * Fills a faceted polygon with optional curved/straight edges and strokes its dual-tier rim.
     */
    private static void addFilledFacetPlate(LayerMesh m, float[] xs, float[] ys,
                                            float fillAlpha, float rimHalfW, float rimAlpha) {
        addFilledPolygon(m, xs, ys, TIER_PRIMARY, fillAlpha);
        addMiteredPolylineDual(m, xs, ys, xs.length, true, rimHalfW, rimAlpha);
    }

    /**
     * Samples a single cubic Bezier curve into {@code outX/outY} starting at {@code offset} (excludes endpoint if {@code includeEnd} is false).
     */
    private static int sampleCubicArc(float x0, float y0, float x1, float y1,
                                      float x2, float y2, float x3, float y3,
                                      int segs, boolean includeEnd,
                                      float[] outX, float[] outY, int offset) {
        int limit = includeEnd ? segs : segs - 1;
        for (int s = 0; s <= limit; s++) {
            float t = (float) s / segs;
            float u = 1.0f - t;
            float uu = u * u, tt = t * t;
            float uuu = uu * u, ttt = tt * t;
            outX[offset] = uuu * x0 + 3f * uu * t * x1 + 3f * u * tt * x2 + ttt * x3;
            outY[offset] = uuu * y0 + 3f * uu * t * y1 + 3f * u * tt * y2 + ttt * y3;
            offset++;
        }
        return offset;
    }

    private static void addCubicBezierVarDual(LayerMesh m,
                                              float x0, float y0, float x1, float y1,
                                              float x2, float y2, float x3, float y3,
                                              int segs, float wStart, float wMid, float wEnd, float alpha) {
        float[] xs = new float[segs + 1];
        float[] ys = new float[segs + 1];
        float[] ws = new float[segs + 1];
        for (int i = 0; i <= segs; i++) {
            float t = (float) i / segs;
            float u = 1.0f - t;
            float uu = u * u, tt = t * t;
            float uuu = uu * u, ttt = tt * t;
            xs[i] = uuu * x0 + 3f * uu * t * x1 + 3f * u * tt * x2 + ttt * x3;
            ys[i] = uuu * y0 + 3f * uu * t * y1 + 3f * u * tt * y2 + ttt * y3;
            // Smooth quadratic interpolation between wStart, wMid, wEnd
            ws[i] = Math.max(0.002f, uu * wStart + 2f * u * t * wMid + tt * wEnd);
        }
        addMiteredPolylineVarDual(m, xs, ys, ws, segs + 1, false, alpha);
    }

    private static void addVoidVortexTendril(LayerMesh m, float baseAngle, float rStart, float rEnd,
                                             float sweepRad, float maxHalfW, int segs, float alpha) {
        float[] xs = new float[segs + 1];
        float[] ys = new float[segs + 1];
        float[] ws = new float[segs + 1];
        for (int s = 0; s <= segs; s++) {
            float f = (float) s / segs;
            float ang = baseAngle + f * sweepRad;
            float rad = Mth.lerp(f, rStart, rEnd);
            xs[s] = Mth.cos(ang) * rad;
            ys[s] = Mth.sin(ang) * rad;
            float profile = Mth.sin(f * PI) * (1.0f - 0.35f * f);
            ws[s] = Math.max(0.002f, maxHalfW * profile);
        }
        addMiteredPolylineVar(m, xs, ys, ws, segs + 1, false, TIER_PRIMARY, alpha);
        float[] coreWs = new float[segs + 1];
        for (int s = 0; s <= segs; s++) {
            coreWs[s] = ws[s] * 0.36f;
        }
        addMiteredPolylineVar(m, xs, ys, coreWs, segs + 1, false, TIER_CORE, Math.min(1f, alpha * 1.05f));
    }

    private static void addDetailedFireEmblem(LayerMesh core) {
        // Left & Right filled flame halves (leaving the central teardrop eye hollow!)
        int nLeft = 32;
        float[] lx = new float[nLeft];
        float[] ly = new float[nLeft];
        int li = 0;
        li = sampleCubicArc( 0.015f,  0.258f, -0.025f,  0.195f, -0.065f,  0.105f, -0.070f,  0.015f, 8, false, lx, ly, li);
        li = sampleCubicArc(-0.070f,  0.015f, -0.090f,  0.018f, -0.108f,  0.048f, -0.135f,  0.092f, 6, false, lx, ly, li);
        li = sampleCubicArc(-0.135f,  0.092f, -0.215f, -0.035f, -0.130f, -0.202f, -0.005f, -0.212f, 10, false, lx, ly, li);
        lx[li] = 0.000f; ly[li] = -0.135f; li++;
        li = sampleCubicArc( 0.000f, -0.135f, -0.048f, -0.105f, -0.048f, -0.045f,  0.000f, -0.012f, 6, true, lx, ly, li);
        addFilledPolygon(core, lx, ly, TIER_PRIMARY, 0.36f);

        int nRight = 32;
        float[] rx = new float[nRight];
        float[] ry = new float[nRight];
        int ri = 0;
        ri = sampleCubicArc( 0.000f, -0.012f,  0.048f, -0.045f,  0.048f, -0.105f,  0.000f, -0.135f, 6, false, rx, ry, ri);
        rx[ri] = -0.005f; ry[ri] = -0.212f; ri++;
        ri = sampleCubicArc(-0.005f, -0.212f,  0.130f, -0.202f,  0.205f, -0.015f,  0.138f,  0.125f, 10, false, rx, ry, ri);
        ri = sampleCubicArc( 0.138f,  0.125f,  0.120f,  0.095f,  0.095f,  0.060f,  0.068f,  0.035f, 6, false, rx, ry, ri);
        ri = sampleCubicArc( 0.068f,  0.035f,  0.042f,  0.095f,  0.015f,  0.170f,  0.015f,  0.258f, 8, true, rx, ry, ri);
        addFilledPolygon(core, rx, ry, TIER_PRIMARY, 0.36f);

        // Diagonal glowing flame-sheen bands (matching fire_element_symbole.png's bright diagonal streaks)
        addCubicBezierVarDual(core, -0.145f, -0.095f, -0.085f, -0.015f, -0.025f, 0.075f, 0.012f, 0.210f, 10, 0.004f, 0.014f, 0.005f, 0.68f);
        addCubicBezierVarDual(core,  0.045f, -0.165f,  0.095f, -0.105f,  0.125f, -0.035f, 0.132f, 0.085f, 10, 0.004f, 0.012f, 0.004f, 0.62f);

        // Crisp outer flame rim (full 3-tongue contour)
        float[] outerX = new float[48];
        float[] outerY = new float[48];
        int oi = 0;
        oi = sampleCubicArc( 0.015f,  0.258f, -0.025f,  0.195f, -0.065f,  0.105f, -0.070f,  0.015f, 8, false, outerX, outerY, oi);
        oi = sampleCubicArc(-0.070f,  0.015f, -0.090f,  0.018f, -0.108f,  0.048f, -0.135f,  0.092f, 6, false, outerX, outerY, oi);
        oi = sampleCubicArc(-0.135f,  0.092f, -0.215f, -0.035f, -0.130f, -0.202f, -0.005f, -0.212f, 10, false, outerX, outerY, oi);
        oi = sampleCubicArc(-0.005f, -0.212f,  0.130f, -0.202f,  0.205f, -0.015f,  0.138f,  0.125f, 10, false, outerX, outerY, oi);
        oi = sampleCubicArc( 0.138f,  0.125f,  0.120f,  0.095f,  0.095f,  0.060f,  0.068f,  0.035f, 6, false, outerX, outerY, oi);
        sampleCubicArc(      0.068f,  0.035f,  0.042f,  0.095f,  0.015f,  0.170f,  0.015f,  0.258f, 8, false, outerX, outerY, oi);
        addMiteredPolylineDual(core, outerX, outerY, 48, true, 0.0075f, 0.98f);

        // Bright inner eye ring around the hollow cutout + detached upper ember tips
        addSmoothClosedSplineDual(core,
                new float[]{ 0.000f,  0.046f,  0.000f, -0.046f },
                new float[]{-0.012f, -0.073f, -0.135f, -0.073f },
                6, 0.0075f, 0.98f);
        addDiamond(core, -0.152f, 0.135f, 0.012f, TIER_CORE, 0.95f);
        addDiamond(core,  0.152f, 0.158f, 0.011f, TIER_CORE, 0.95f);
    }

    private static void addDetailedNatureOakLeaf(LayerMesh core) {
        // Petiole stem at the bottom
        addLineDual(core, 0f, -0.258f, 0f, -0.202f, 0.0085f, 1.0f);

        // 4 mirrored pairs of filled oak-leaf lobe plates separated by clean negative-space stem & vein gaps
        for (int side = -1; side <= 1; side += 2) {
            float sx = side;

            // 1. Basal lobe (below horizontal cross-vein; zero duplicate consecutive vertices!)
            float[] bX = new float[12];
            float[] bY = new float[12];
            int bi = 0;
            bi = sampleCubicArc(sx * 0.012f, -0.202f, sx * 0.078f, -0.202f, sx * 0.118f, -0.168f, sx * 0.088f, -0.142f, 10, true, bX, bY, bi);
            bX[bi] = sx * 0.012f; bY[bi] = -0.142f; bi++;
            addOakLobePlate(core, bX, bY, bi, side > 0);

            // 2. Lower-mid lobe (between horizontal cross-vein and lower diagonal vein)
            float[] m1X = new float[12];
            float[] m1Y = new float[12];
            int m1i = 0;
            m1X[m1i] = sx * 0.012f; m1Y[m1i] = -0.126f; m1i++;
            m1i = sampleCubicArc(sx * 0.094f, -0.126f, sx * 0.155f, -0.095f, sx * 0.162f, -0.035f, sx * 0.115f, -0.015f, 9, true, m1X, m1Y, m1i);
            m1X[m1i] = sx * 0.012f; m1Y[m1i] = -0.078f; m1i++;
            addOakLobePlate(core, m1X, m1Y, m1i, side > 0);

            // 3. Upper-mid lobe (between lower and upper diagonal veins)
            float[] m2X = new float[12];
            float[] m2Y = new float[12];
            int m2i = 0;
            m2X[m2i] = sx * 0.012f; m2Y[m2i] = -0.060f; m2i++;
            m2i = sampleCubicArc(sx * 0.122f,  0.002f, sx * 0.158f,  0.035f, sx * 0.148f,  0.095f, sx * 0.105f,  0.118f, 9, true, m2X, m2Y, m2i);
            m2X[m2i] = sx * 0.012f; m2Y[m2i] =  0.038f; m2i++;
            addOakLobePlate(core, m2X, m2Y, m2i, side > 0);

            // 4. Apex crown lobe (above upper diagonal vein up to leaf tip)
            float[] aX = new float[14];
            float[] aY = new float[14];
            int ai = 0;
            aX[ai] = sx * 0.012f; aY[ai] = 0.056f; ai++;
            ai = sampleCubicArc(sx * 0.102f, 0.132f, sx * 0.105f, 0.178f, sx * 0.072f, 0.210f, sx * 0.048f, 0.205f, 5, false, aX, aY, ai);
            ai = sampleCubicArc(sx * 0.048f, 0.205f, sx * 0.035f, 0.235f, sx * 0.018f, 0.252f, sx * 0.005f, 0.252f, 6, true, aX, aY, ai);
            aX[ai] = sx * 0.012f; aY[ai] = 0.185f; ai++;
            addOakLobePlate(core, aX, aY, ai, side > 0);
        }
    }

    private static void addOakLobePlate(LayerMesh m, float[] rawX, float[] rawY, int count, boolean ccwOrder) {
        float[] xs = new float[count];
        float[] ys = new float[count];
        if (ccwOrder) {
            System.arraycopy(rawX, 0, xs, 0, count);
            System.arraycopy(rawY, 0, ys, 0, count);
        } else {
            for (int i = 0; i < count; i++) {
                xs[i] = rawX[count - 1 - i];
                ys[i] = rawY[count - 1 - i];
            }
        }
        addFilledPolygon(m, xs, ys, TIER_PRIMARY, 0.36f);
        addMiteredPolylineDual(m, xs, ys, count, true, 0.0052f, 0.94f);
    }

    private static void addDetailedDarknessEmblem(LayerMesh core) {
        // Shattered 8-spike antimatter core, built un-tilted and rotated 45 deg clockwise (-PI/4):
        // 1. Intact vertical middle shard (top spike -> central core -> bottom spike)
        float[] midX = {
                 0.000f,  0.030f,  0.022f,  0.056f,  0.056f,  0.022f,  0.030f,
                 0.000f, -0.030f, -0.022f, -0.056f, -0.056f, -0.022f, -0.030f
        };
        float[] midY = {
                 0.245f,  0.125f,  0.068f,  0.038f, -0.038f, -0.068f, -0.125f,
                -0.245f, -0.125f, -0.068f, -0.038f,  0.038f,  0.068f,  0.125f
        };
        addTiltedAntimatterShard(core, midX, midY, 0.44f, 0.0065f, 0.88f);

        // Bright purple shine at the absolute middle point (0, 0)
        addStarlet(core, 0f, 0f, 0.036f, 0.0065f, TIER_CORE, 0.96f);

        // 2. Detached Left & Right Horizontal Spikes (with slight bright purple shine, tilted 45 deg CW)
        for (int side = -1; side <= 1; side += 2) {
            float sx = side;
            float[] sideX = { sx * 0.088f, sx * 0.145f, sx * 0.245f, sx * 0.145f };
            float[] sideY = {      0.000f,      0.034f,      0.000f,     -0.034f };
            addTiltedAntimatterShard(core, sideX, sideY, 0.44f, 0.0065f, 0.88f);

            // Slight bright purple shine along the left & right spikes
            float c = 0.70710678f; // cos(-45 deg) = sin(45 deg)
            float x0 = sx * 0.125f * c, y0 = -sx * 0.125f * c;
            float x1 = sx * 0.205f * c, y1 = -sx * 0.205f * c;
            addLine(core, x0, y0, x1, y1, 0.0065f, TIER_CORE, 0.75f);
            addDiamond(core, sx * 0.155f * c, -sx * 0.155f * c, 0.011f, TIER_CORE, 0.85f);
        }

        // 3. Four Detached Diagonal Spikes (45, 135, 225, 315 deg before tilt -> cardinal after 45 deg CW tilt)
        float[] diagAngles = { PI * 0.25f, PI * 0.75f, PI * 1.25f, PI * 1.75f };
        for (float a : diagAngles) {
            float tiltedA = a - PI * 0.25f;
            float ca = Mth.cos(tiltedA), sa = Mth.sin(tiltedA);
            float px = -sa, py = ca;
            float[] sx = {
                    ca * 0.095f,
                    ca * 0.142f + px * 0.028f,
                    ca * 0.232f,
                    ca * 0.142f - px * 0.028f
            };
            float[] sy = {
                    sa * 0.095f,
                    sa * 0.142f + py * 0.028f,
                    sa * 0.232f,
                    sa * 0.142f - py * 0.028f
            };
            addFilledPolygon(core, sx, sy, TIER_PRIMARY, 0.42f);
            addMiteredPolyline(core, sx, sy, 4, true, 0.0060f, TIER_SECONDARY, 0.86f);
        }
    }

    private static void addTiltedAntimatterShard(LayerMesh m, float[] rawX, float[] rawY,
                                                 float fillAlpha, float rimW, float rimAlpha) {
        final float c = 0.70710678f; // -45 deg (45 deg clockwise tilt)
        final float s = -0.70710678f;
        int n = rawX.length;
        float[] tx = new float[n];
        float[] ty = new float[n];
        for (int i = 0; i < n; i++) {
            tx[i] = rawX[i] * c - rawY[i] * s;
            ty[i] = rawX[i] * s + rawY[i] * c;
        }
        addFilledPolygon(m, tx, ty, TIER_PRIMARY, fillAlpha);
        addMiteredPolyline(m, tx, ty, n, true, rimW, TIER_SECONDARY, rimAlpha);
    }

    private static void addBotanicalLeaf(LayerMesh m, float x0, float y0, float x1, float y1,
                                         float maxBulge, float strokeW, float alpha) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float nx = -dy / len, ny = dx / len;
        int segs = 14;
        int total = segs * 2;
        float[] xs = new float[total];
        float[] ys = new float[total];
        xs[0] = x0;
        ys[0] = y0;
        xs[segs] = x1;
        ys[segs] = y1;
        for (int s = 1; s < segs; s++) {
            float f = (float) s / segs;
            float cx = Mth.lerp(f, x0, x1);
            float cy = Mth.lerp(f, y0, y1);
            float w = Mth.sin(f * PI) * maxBulge;
            xs[s] = cx + nx * w;
            ys[s] = cy + ny * w;
            xs[total - s] = cx - nx * w;
            ys[total - s] = cy - ny * w;
        }
        addMiteredPolylineDual(m, xs, ys, total, true, strokeW, alpha);
    }
}
