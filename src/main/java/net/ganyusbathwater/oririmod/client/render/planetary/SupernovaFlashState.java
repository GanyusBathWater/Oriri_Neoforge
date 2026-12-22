package net.ganyusbathwater.oririmod.client.render.planetary;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Pure-white Supernova screen flash overlay rendered in {@code RenderGuiEvent.Post}.
 * 100% compatible with Iris/Complementary shaders.
 */
public final class SupernovaFlashState {

    private static long startTimeMs = 0L;
    private static long durationMs = 0L;
    private static float peakAlpha = 0.0f;

    private SupernovaFlashState() {
    }

    /**
     * Triggers a blinding pure-white supernova screen flash scaled by distance.
     *
     * @param totalDurationMs total flash + fade duration in milliseconds (e.g. 950ms)
     * @param intensity       peak opacity [0.0 .. 1.0]
     */
    public static void trigger(long totalDurationMs, float intensity) {
        if (intensity <= 0.02f) return;
        startTimeMs = System.currentTimeMillis();
        durationMs = Math.max(150L, totalDurationMs);
        peakAlpha = Mth.clamp(intensity, 0.0f, 0.98f);
    }

    public static boolean isActive() {
        return durationMs > 0L && (System.currentTimeMillis() - startTimeMs) < durationMs;
    }

    public static void renderOverlay(GuiGraphics guiGraphics) {
        if (!isActive()) return;

        long elapsed = System.currentTimeMillis() - startTimeMs;
        float progress = Mth.clamp((float) elapsed / (float) durationMs, 0.0f, 1.0f);

        // Instant blinding ramp-in (first 6%), brief pure-white hold (6%..22%), smooth exponential fade-out
        float alpha;
        if (progress < 0.06f) {
            alpha = peakAlpha * (progress / 0.06f);
        } else if (progress < 0.22f) {
            alpha = peakAlpha;
        } else {
            float fadeT = (progress - 0.22f) / 0.78f;
            alpha = peakAlpha * (1.0f - fadeT) * (1.0f - fadeT);
        }

        int a = (int) (Mth.clamp(alpha, 0.0f, 1.0f) * 255.0f);
        if (a <= 1) return;

        Minecraft mc = Minecraft.getInstance();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Matrix4f matrix = guiGraphics.pose().last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        buf.addVertex(matrix, 0, height, 0).setColor(255, 252, 244, a);
        buf.addVertex(matrix, width, height, 0).setColor(255, 252, 244, a);
        buf.addVertex(matrix, width, 0, 0).setColor(255, 252, 244, a);
        buf.addVertex(matrix, 0, 0, 0).setColor(255, 252, 244, a);
        BufferUploader.drawWithShader(buf.buildOrThrow());

        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }
}
