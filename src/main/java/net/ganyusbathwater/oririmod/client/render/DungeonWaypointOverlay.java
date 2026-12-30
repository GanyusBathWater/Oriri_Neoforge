package net.ganyusbathwater.oririmod.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.network.packet.SyncDungeonWaypointsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders screen-projected pathfinding waypoint symbols for active Dungeon {@code PATHFINDING_MARKER} markers:
 * <ul>
 *   <li>Standard pathfinding waypoint: crisp glowing golden-cyan rhombus.</li>
 *   <li>Riddle / puzzle waypoint: glowing gold &amp; amethyst rhombus with a centered {@code ?}.</li>
 * </ul>
 * Visible through walls, clamps smoothly onto the screen edges with a directional pointer when off-screen
 * or behind the player, and displays distance in meters plus an optional label.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class DungeonWaypointOverlay {

    private static List<SyncDungeonWaypointsPayload.WaypointEntry> activeWaypoints = new ArrayList<>();

    private static Vec3 lastCamPos = Vec3.ZERO;
    private static final Matrix4f LAST_VIEW = new Matrix4f();
    private static final Matrix4f LAST_PROJECTION = new Matrix4f();
    private static boolean hasCameraMatrices = false;

    private DungeonWaypointOverlay() {}

    public static void updateWaypoints(SyncDungeonWaypointsPayload payload) {
        activeWaypoints = new ArrayList<>(payload.waypoints());
    }

    public static void clear() {
        activeWaypoints.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            hasCameraMatrices = false;
            return;
        }

        // Compute pristine view rotation directly from camera rotation (immune to Iris/DH/mod mutations)
        lastCamPos = event.getCamera().getPosition();
        Quaternionf camRot = event.getCamera().rotation().conjugate(new Quaternionf());
        LAST_VIEW.identity().rotation(camRot);
        LAST_PROJECTION.set(event.getProjectionMatrix());
        hasCameraMatrices = true;
    }

    public static void render(GuiGraphics gui) {
        if (activeWaypoints.isEmpty() || !hasCameraMatrices) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;

        if (!mc.level.dimension().location().getPath().startsWith("dungeon_")) {
            clear();
            return;
        }

        int screenW = gui.guiWidth();
        int screenH = gui.guiHeight();
        float halfW = screenW * 0.5f;
        float halfH = screenH * 0.5f;
        float marginX = 26.0f;
        float marginY = 26.0f;
        float clampW = Math.max(20.0f, halfW - marginX);
        float clampH = Math.max(20.0f, halfH - marginY);

        Font font = mc.font;
        Vec3 playerPos = mc.player.position();
        float timeSec = (System.currentTimeMillis() % 60_000L) / 1000.0f;
        float pulse = 0.5f + 0.5f * Mth.sin(timeSec * 3.4f);

        for (SyncDungeonWaypointsPayload.WaypointEntry wp : activeWaypoints) {
            double distToPlayer = Math.sqrt(
                    (wp.x() - playerPos.x) * (wp.x() - playerPos.x)
                    + (wp.y() - (playerPos.y + 1.0)) * (wp.y() - (playerPos.y + 1.0))
                    + (wp.z() - playerPos.z) * (wp.z() - playerPos.z));

            if (wp.hideRadius() > 0 && distToPlayer <= wp.hideRadius()) {
                continue;
            }

            // Project world position into clip space using the current frame's exact camera matrices
            Vector4f clip = new Vector4f(
                    (float) (wp.x() - lastCamPos.x),
                    (float) (wp.y() - lastCamPos.y),
                    (float) (wp.z() - lastCamPos.z),
                    1.0f);
            LAST_VIEW.transform(clip);
            LAST_PROJECTION.transform(clip);

            boolean behind = clip.w <= 0.001f;
            float ndcX;
            float ndcY;
            if (behind) {
                // Invert projected direction so behind-camera targets point accurately toward the nearest edge
                float invW = 1.0f / Math.max(0.001f, Math.abs(clip.w));
                ndcX = -clip.x * invW;
                ndcY = -clip.y * invW;
                if (Math.abs(ndcX) < 1e-4f && Math.abs(ndcY) < 1e-4f) {
                    ndcY = -1.0f;
                }
            } else {
                ndcX = clip.x / clip.w;
                ndcY = clip.y / clip.w;
            }

            float sx = (ndcX * 0.5f + 0.5f) * screenW;
            float sy = (0.5f - ndcY * 0.5f) * screenH;

            boolean offScreen = behind
                    || sx < marginX || sx > screenW - marginX
                    || sy < marginY || sy > screenH - marginY;

            float edgeAngle = 0.0f;
            if (offScreen) {
                float dx = sx - halfW;
                float dy = sy - halfH;
                if (Math.abs(dx) < 1e-4f && Math.abs(dy) < 1e-4f) {
                    dy = 1.0f;
                }
                edgeAngle = (float) Math.atan2(dy, dx);
                float scaleX = Math.abs(dx) > 1e-4f ? clampW / Math.abs(dx) : Float.MAX_VALUE;
                float scaleY = Math.abs(dy) > 1e-4f ? clampH / Math.abs(dy) : Float.MAX_VALUE;
                float t = Math.min(scaleX, scaleY);
                sx = halfW + dx * t;
                sy = halfH + dy * t;
            } else {
                // Subtle gentle vertical float when on-screen
                sy += Mth.sin(timeSec * 2.8f + (float) (wp.x() + wp.z())) * 1.6f;
            }

            String cleanLabel = wp.label();
            if (cleanLabel != null && (cleanLabel.contains(":") || cleanLabel.startsWith("#"))) {
                cleanLabel = "";
            }

            drawWaypointSymbol(gui, font, sx, sy, wp.isRiddle(), offScreen, edgeAngle, distToPlayer, cleanLabel, pulse);
        }
    }

    private static void drawWaypointSymbol(GuiGraphics gui, Font font, float cx, float cy,
                                           boolean isRiddle, boolean offScreen, float edgeAngle,
                                           double distMeters, String label, float pulse) {
        Matrix4f mat = gui.pose().last().pose();

        float outerR = isRiddle ? 11.5f : 9.5f;
        float borderR = outerR - 1.5f;
        float innerR = borderR - 2.2f;

        // Draw shapes via GuiGraphics' native RenderType.gui() (QUADS + POSITION_COLOR) for full Sodium/Iris compatibility
        VertexConsumer vc = gui.bufferSource().getBuffer(RenderType.gui());

        // 1. Soft dark drop-shadow rhombus for crisp legibility against bright or dark backgrounds
        emitFilledRhombusQuad(vc, mat, cx, cy, outerR + 1.8f, 0.02f, 0.03f, 0.06f, 0.62f);

        if (isRiddle) {
            // Riddle Rhombus: glowing gold outer frame + amethyst trim + deep obsidian interior
            float glow = 0.88f + 0.12f * pulse;
            emitFilledRhombusQuad(vc, mat, cx, cy, outerR, 1.00f * glow, 0.82f * glow, 0.25f * glow, 0.96f);
            emitFilledRhombusQuad(vc, mat, cx, cy, borderR, 0.58f, 0.26f, 0.88f, 0.92f);
            emitFilledRhombusQuad(vc, mat, cx, cy, innerR, 0.08f, 0.05f, 0.14f, 0.90f);
        } else {
            // Standard Pathfinding Rhombus: glowing cyan-gold outer frame + dark center + gleaming gold core diamond
            float glow = 0.88f + 0.12f * pulse;
            emitFilledRhombusQuad(vc, mat, cx, cy, outerR, 0.45f * glow, 0.92f * glow, 1.00f * glow, 0.95f);
            emitFilledRhombusQuad(vc, mat, cx, cy, borderR, 0.08f, 0.12f, 0.18f, 0.90f);
            float coreR = 3.8f + 0.5f * pulse;
            emitFilledRhombusQuad(vc, mat, cx, cy, coreR, 1.00f, 0.88f, 0.36f, 0.98f);
        }

        // 2. When clamped to screen edge, draw a crisp directional chevron dart facing the target
        if (offScreen) {
            float dirX = Mth.cos(edgeAngle);
            float dirY = Mth.sin(edgeAngle);
            float perpX = -dirY;
            float perpY = dirX;
            float tipDist = outerR + 7.5f;
            float baseDist = outerR + 2.5f;
            float notchDist = outerR + 4.0f;
            float wing = 4.0f;

            float tipX = cx + dirX * tipDist;
            float tipY = cy + dirY * tipDist;
            float leftX = cx + dirX * baseDist + perpX * wing;
            float leftY = cy + dirY * baseDist + perpY * wing;
            float notchX = cx + dirX * notchDist;
            float notchY = cy + dirY * notchDist;
            float rightX = cx + dirX * baseDist - perpX * wing;
            float rightY = cy + dirY * baseDist - perpY * wing;

            float pr = isRiddle ? 1.00f : 0.45f;
            float pg = isRiddle ? 0.84f : 0.94f;
            float pb = isRiddle ? 0.28f : 1.00f;
            vc.addVertex(mat, tipX, tipY, 0.0f).setColor(pr, pg, pb, 0.98f);
            vc.addVertex(mat, rightX, rightY, 0.0f).setColor(pr, pg, pb, 0.88f);
            vc.addVertex(mat, notchX, notchY, 0.0f).setColor(pr, pg, pb, 0.92f);
            vc.addVertex(mat, leftX, leftY, 0.0f).setColor(pr, pg, pb, 0.88f);
        }

        // Flush GUI quad batch before drawing font glyphs on top
        gui.flush();

        // 3. Centered '?' inside the Riddle Rhombus
        if (isRiddle) {
            String q = "?";
            int qw = font.width(q);
            gui.drawString(font, q, Math.round(cx - qw * 0.5f) + 1, Math.round(cy - 4.0f), 0xFFFFE566, true);
        }

        // 4. Distance label below the rhombus
        String distStr = Math.max(1, Math.round(distMeters)) + "m";
        int distW = font.width(distStr);
        int distColor = isRiddle ? 0xFFFFE57F : 0xFFC8F7FF;
        gui.drawString(font, distStr, Math.round(cx - distW * 0.5f), Math.round(cy + outerR + 3.0f), distColor, true);

        // 5. Optional custom label above the rhombus (when on-screen)
        if (!offScreen && label != null && !label.isBlank()) {
            int lblW = font.width(label);
            int lblColor = isRiddle ? 0xFFE6B8FF : 0xFFFFFFFF;
            gui.drawString(font, label, Math.round(cx - lblW * 0.5f), Math.round(cy - outerR - 11.0f), lblColor, true);
        }
    }

    private static void emitFilledRhombusQuad(VertexConsumer vc, Matrix4f mat,
                                              float cx, float cy, float r,
                                              float cr, float cg, float cb, float ca) {
        // CCW in screen space (+Y down): Top -> Left -> Bottom -> Right
        vc.addVertex(mat, cx, cy - r, 0.0f).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, cx - r, cy, 0.0f).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, cx, cy + r, 0.0f).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, cx + r, cy, 0.0f).setColor(cr, cg, cb, ca);
    }
}
