package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public class ModRenderTypes extends RenderType {

    private static final RenderType ADDITIVE_LIGHTNING_FLARE = RenderType.create(
            "oriri_additive_flare",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            2048,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setWriteMaskState(COLOR_WRITE)
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .createCompositeState(false)
    );

    public ModRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    public static RenderType getAdditiveBeam(ResourceLocation texture) {
        return RenderType.create(
                "energy_swirl",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                256,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENERGY_SWIRL_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)
        );
    }

    /**
     * Depth-writing procedural vortex render type.
     * Uses COLOR_DEPTH_WRITE with sortOnUpload=false to avoid expensive CPU quad sorting every frame
     * while still writing to depthtex0 so water, translucent terrain, and shader clouds never render in front.
     */
    public static RenderType getTornadoVortex(ResourceLocation texture) {
        return RenderType.create(
                "tornado_vortex",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                2048,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .createCompositeState(true)
        );
    }

    /**
     * Backface-culled, non-sorted depth-writing vortex render type for DisasterTornadoRenderer.
     * Halves GPU fragment overdraw and completely eliminates per-frame CPU quad sorting.
     */
    public static RenderType getTornadoVortexCulled(ResourceLocation texture) {
        return RenderType.create(
                "tornado_vortex_culled",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                2048,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .createCompositeState(true)
        );
    }

    /**
     * Shader-compatible untextured additive RenderType (backed by vanilla's lightning shader).
     * Iris/Oculus shader packs automatically recognize {@code RENDERTYPE_LIGHTNING_SHADER}
     * as high-intensity emissive geometry and apply HDR bloom to it.
     */
    public static RenderType getAdditiveFlare() {
        return ADDITIVE_LIGHTNING_FLARE;
    }

    /**
     * Smooth bilinear-filtered opaque solid RenderType (zero sorting cracks, zero Z-fighting,
     * writes depth cleanly so clouds/water/shells never bleed through).
     */
    public static RenderType getSmoothSolid(ResourceLocation texture) {
        return RenderType.create(
                "oriri_smooth_solid",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_SOLID_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                        .setTransparencyState(NO_TRANSPARENCY)
                        .setCullState(CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .createCompositeState(false)
        );
    }

    /**
     * Smooth bilinear-filtered translucent RenderType with front-face CULL and COLOR_WRITE only.
     * Ideal for 3D volumetric atmosphere/corona shells and convection layers: true 0..1 alpha fade
     * under Iris/Complementary, zero Z-fighting, zero back-face double-blending.
     */
    public static RenderType getSmoothTranslucentCulled(ResourceLocation texture) {
        return RenderType.create(
                "oriri_smooth_translucent_culled",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)
        );
    }

    /**
     * Smooth bilinear-filtered double-sided translucent RenderType (COLOR_WRITE only).
     * Ideal for delicate wispy anime wind traces and billowing ground air gusts under Complementary.
     */
    public static RenderType getSmoothTranslucentDoubleSided(ResourceLocation texture) {
        return RenderType.create(
                "oriri_smooth_translucent_double",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)
        );
    }

    /**
     * Smooth bilinear-filtered pure-additive emissive RenderType (backed by RENDERTYPE_EYES_SHADER).
     * Strictly for pure-black-backed glowing magma veins so ONLY hot filaments receive HDR bloom.
     */
    public static RenderType getSmoothAdditive(ResourceLocation texture) {
        return RenderType.create(
                "oriri_smooth_additive",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setCullState(CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)
        );
    }
}
