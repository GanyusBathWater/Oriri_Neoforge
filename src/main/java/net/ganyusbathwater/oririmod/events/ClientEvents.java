package net.ganyusbathwater.oririmod.events;

import com.mojang.blaze3d.systems.RenderSystem;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.BlizzaEntity;
import net.ganyusbathwater.oririmod.entity.custom.DeviartrasEntity;
import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL14;
import net.minecraft.client.renderer.GameRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.ganyusbathwater.oririmod.client.render.world.AnimeImpactState;
import net.ganyusbathwater.oririmod.client.render.world.TimestopState;
import net.ganyusbathwater.oririmod.client.render.world.TimestopWaveRenderer;

@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public class ClientEvents {

    private static final ResourceLocation TEX_0 = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/mana_0.png");
    private static final ResourceLocation TEX_25 = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/mana_25.png");
    private static final ResourceLocation TEX_50 = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/mana_50.png");
    private static final ResourceLocation TEX_75 = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/mana_75.png");
    private static final ResourceLocation TEX_100 = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/mana_100.png");

    // ── Blizza boss bar textures ──────────────────────────────────────────
    private static final ResourceLocation BLIZZA_BAR = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/blizza_boss_bar.png");
    private static final ResourceLocation BLIZZA_PROGRESS = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/blizza_progress.png");

    // ── Deviartras boss bar textures ──────────────────────────────────────
    private static final ResourceLocation DEVIARTRAS_BAR = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/deviartras_boss_bar.png");
    private static final ResourceLocation DEVIARTRAS_PROGRESS = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/deviartras_progress.png");

    // ── Patientia boss bar textures ──────────────────────────────────────
    private static final ResourceLocation PATIENTIA_BAR = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/patientia_boss_bar.png");
    private static final ResourceLocation PATIENTIA_PROGRESS = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/patientia_progress.png");

    // Boss bar dimensions (blizza_boss_bar.png is 200x20)
    private static final int BAR_W  = 200;
    private static final int BAR_H  = 20;
    // Progress bar dimensions (blizza_progress.png fits inside the custom bar)
    private static final int PROG_W = 182;
    private static final int PROG_H = 5;

    // ── Spawn title state ─────────────────────────────────────────────────
    /** Stores the end time (ms) for the Blizza title. Set externally by the network packet handler. */
    public static long blizzaTitleEndTime = 0;
    /** Stores the end time (ms) for the Deviartras title. */
    public static long deviartrasTitleEndTime = 0;
    /** Stores the end time (ms) for the Patientia title. */
    public static long patientiaTitleEndTime = 0;
    /** Generic boss/miniboss intro title overlay state (Pandemonius, Pandemonia, Abscess Heart, etc.). */
    public static long customBossTitleEndTime = 0;
    private static String customBossTitleLine1 = "";
    private static String customBossTitleLine2 = "";
    private static int customBossTitleColor1 = 0xFFD700;
    private static int customBossTitleColor2 = 0xFFFFFF;
    private static final long TITLE_TOTAL_MS = 4000;
    private static final long TITLE_FADE_MS  = 500;
    
    // ── Dungeon Lives state ───────────────────────────────────────────────
    public static int clientDungeonLives = -1;
    private static final ResourceLocation DUNGEON_HEART_TEX = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/gui/dungeon/dungeon_heart.png");
            
    public static void updateDungeonLives(int lives) {
        clientDungeonLives = lives;
    }

    /** Called on the client thread by the BlizzaSpawnTitlePayload handler. */
    public static void triggerBlizzaTitle() {
        blizzaTitleEndTime = System.currentTimeMillis() + TITLE_TOTAL_MS;
    }

    /** Called on the client thread by the DeviartrasSpawnTitlePayload handler. */
    public static void triggerDeviartrasTitle() {
        deviartrasTitleEndTime = System.currentTimeMillis() + TITLE_TOTAL_MS;
    }

    /** Called on the client thread by the PatientiaSpawnTitlePayload handler. */
    public static void triggerPatientiaTitle() {
        patientiaTitleEndTime = System.currentTimeMillis() + TITLE_TOTAL_MS;
    }

    /** Called on the client thread by the generic BossTitlePayload handler. */
    public static void triggerBossTitle(String title, String subtitle, int titleColor, int subtitleColor) {
        customBossTitleLine1 = title != null ? title : "";
        customBossTitleLine2 = subtitle != null ? subtitle : "";
        customBossTitleColor1 = titleColor & 0xFFFFFF;
        customBossTitleColor2 = subtitleColor & 0xFFFFFF;
        customBossTitleEndTime = System.currentTimeMillis() + TITLE_TOTAL_MS;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Pre event) {
        GuiGraphics gui = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null)
            return;

        if (mc.options.hideGui)
            return;

        Integer manaOpt = ModManaUtil.getManaIfPresent(player);
        Integer maxOpt = ModManaUtil.getMaxManaIfPresent(player);

        String manaText;
        int percentForTexture;
        if (manaOpt == null || maxOpt == null) {
            manaText = "syncing...";
            percentForTexture = 100;
        } else {
            int mana = manaOpt;
            int max = Math.max(1, maxOpt);
            manaText = mana + " / " + max;
            percentForTexture = (int) Math.round((mana * 100.0) / max);
        }
        ResourceLocation tex = selectTextureByPercent(percentForTexture);

        int x = 10;
        int y = mc.getWindow().getGuiScaledHeight() - 38;
        int size = 32;

        RenderSystem.enableBlend();
        gui.blit(tex, x, y, 0, 0, size, size, size, size);
        RenderSystem.disableBlend();

        int textX = x + size + 6;
        int textY = y + (size / 2) - 4;
        gui.drawString(mc.font, Component.literal(manaText), textX, textY, 0xFFFFFF, true);

        // ── Cold Aura & Eye of the Storm Frost Vignette + Blizzard Overlay ──
        var coldAuraInst = player.getEffect(net.ganyusbathwater.oririmod.effect.ModEffects.COLD_AURA_EFFECT);
        float coldAuraAlpha = 0.0f;
        if (coldAuraInst != null) {
            int stacks = coldAuraInst.getAmplifier() + 1; // 1..13 (amp 0..12)
            coldAuraAlpha = Math.min(0.92f, 0.08f + stacks * 0.07f);
            if (stacks >= 10) {
                coldAuraAlpha = Math.min(0.95f, coldAuraAlpha + (float) (Math.sin(player.level().getGameTime() * 0.15) * 0.05f));
            }
        }

        long lastBlizz = player.getPersistentData().getLong("LastBlizzardTick");
        long lastSafeZn = player.getPersistentData().getLong("LastBlizzardSafeZoneTick");
        long gameTime = player.level().getGameTime();
        
        boolean isSafe = (gameTime - lastSafeZn <= 2);
        boolean isExp = (gameTime - lastBlizz <= 2);

        if (isExp || isSafe || coldAuraAlpha > 0.01f) {
            int width = mc.getWindow().getGuiScaledWidth();
            int height = mc.getWindow().getGuiScaledHeight();

            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();

            // 1. Dynamic Frost Vignette along screen borders (Powder Snow Outline)
            net.minecraft.resources.ResourceLocation FROST_OUTLINE = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");
            float blizzFrostAlpha = isExp ? 0.85f : (isSafe ? 0.20f : 0.0f);
            float frostAlpha = Math.max(blizzFrostAlpha, coldAuraAlpha);
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, frostAlpha);
            gui.blit(FROST_OUTLINE, 0, 0, 0, 0, width, height, width, height);

            // 2. Peripheral Blizzard Fog Vignette (Soft gradients around borders, leaving center visibility)
            if (isExp) {
                float pulse = (float) (Math.sin(gameTime * 0.08) * 0.05 + 0.12);
                int edgeAlpha = (int) (pulse * 255.0f);
                int edgeColor = (edgeAlpha << 24) | 0x00EAF4FC;
                int clearColor = 0x00EAF4FC;

                int borderSize = Math.min(width, height) / 4;
                gui.fillGradient(0, 0, width, borderSize, edgeColor, clearColor);
                gui.fillGradient(0, height - borderSize, width, height, clearColor, edgeColor);
            }

            // 3. Dual-Layer Parallax Howling Blizzard Flurries
            if (isExp || isSafe) {
                net.minecraft.resources.ResourceLocation SNOW_TEX = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/environment/snow.png");
                int texSize = 512;

                // Layer 1: Fast Whipping Diagonal Blizzard Streaks
                float windAlpha = isExp ? 0.70f : 0.15f;
                com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, windAlpha);
                int speedH1 = isExp ? 28 : 6;
                int speedV1 = isExp ? 22 : 8;
                int uOffset1 = (int) ((gameTime * speedH1) % texSize);
                int vOffset1 = (int) ((gameTime * speedV1) % texSize);

                for (int sx = -texSize; sx < width + texSize; sx += texSize) {
                    for (int sy = -texSize; sy < height + texSize; sy += texSize) {
                        gui.blit(SNOW_TEX, sx + (uOffset1 % texSize), sy + (vOffset1 % texSize), 0, 0, texSize, texSize, texSize, texSize);
                    }
                }

                // Layer 2: Swirling Depth Flurry with opposite lateral drift
                if (isExp) {
                    com.mojang.blaze3d.systems.RenderSystem.setShaderColor(0.9f, 0.95f, 1.0f, 0.40f);
                    int speedH2 = -16;
                    int speedV2 = 30;
                    int uOffset2 = (int) ((gameTime * speedH2) % texSize);
                    int vOffset2 = (int) ((gameTime * speedV2) % texSize);

                    for (int sx = -texSize; sx < width + texSize; sx += texSize) {
                        for (int sy = -texSize; sy < height + texSize; sy += texSize) {
                            gui.blit(SNOW_TEX, sx + (uOffset2 % texSize), sy + (vOffset2 % texSize), 0, 0, texSize, texSize, texSize, texSize);
                        }
                    }
                }
            }

            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f); // Reset
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }

        // ── Custom boss bars ──────────────────────────────────────────────
        int nextY = 8;
        nextY = renderBlizzaBossBar(gui, mc, player, nextY);
        nextY = renderDeviartrasBossBar(gui, mc, player, nextY);
        nextY = renderPatientiaBossBar(gui, mc, player, nextY);

        // ── Dungeon Lives Overlay ─────────────────────────────────────────
        if (player.level().dimension().location().getPath().startsWith("dungeon_") && clientDungeonLives >= 0 && !player.isSpectator()) {
            int screenW = mc.getWindow().getGuiScaledWidth();
            int screenH = mc.getWindow().getGuiScaledHeight();
            
            int heartSize = 16;
            // The food bar is at the bottom right of the crosshair (right edge is at screenW/2 + 91)
            // It is drawn at Y = screenH - 39. We want it above that, so Y = screenH - 55.
            int startX = (screenW / 2) + 91 - (clientDungeonLives * heartSize);
            int heartY = screenH - 55;
            
            // Dynamic adjustment: shift up if air bubbles are rendering
            if (player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply()) {
                heartY -= 10;
            }
            
            RenderSystem.enableBlend();
            for (int i = 0; i < clientDungeonLives; i++) {
                gui.blit(DUNGEON_HEART_TEX, startX + (i * heartSize), heartY, 0, 0, heartSize, heartSize, heartSize, heartSize);
            }
            RenderSystem.disableBlend();
        }

        // ── Dungeon Run Timer Overlay ─────────────────────────────────────
        net.ganyusbathwater.oririmod.client.render.DungeonHUDOverlay.render(gui);

        // ── Dungeon Pathfinding Waypoints Overlay ─────────────────────────
        net.ganyusbathwater.oririmod.client.render.DungeonWaypointOverlay.render(gui);

        // ── Blizza spawn title overlay ────────────────────────────────────
        renderBlizzaTitle(gui, mc);

        // ── Deviartras spawn title overlay ────────────────────────────
        renderDeviartrasTitle(gui, mc);

        // ── Patientia spawn title overlay ─────────────────────────────
        renderPatientiaTitle(gui, mc);

        // ── Generic boss/miniboss title overlay (Pandemonius, Pandemonia, Abscess Heart) ──
        renderCustomBossTitle(gui, mc);
    }

    // ── Boss bar renderer ─────────────────────────────────────────────────
    private static int renderBlizzaBossBar(GuiGraphics gui, Minecraft mc, Player player, int startY) {
        BlizzaEntity blizza = null;
        double closestDist = 200.0 * 200.0;
        net.minecraft.world.phys.AABB searchBox = player.getBoundingBox().inflate(200.0);
        for (BlizzaEntity b : player.level().getEntitiesOfClass(BlizzaEntity.class, searchBox, e -> e.isAlive())) {
            double d = player.distanceToSqr(b);
            if (d < closestDist) {
                closestDist = d;
                blizza = b;
            }
        }
        if (blizza == null) return startY;

        float healthFraction = Math.max(0f, Math.min(1f, blizza.getHealthFraction()));
        int screenW = mc.getWindow().getGuiScaledWidth();
        int barX = (screenW - BAR_W) / 2;
        int barY = startY;
        int progOffX = (BAR_W - PROG_W) / 2;
        int progOffY = ((BAR_H - PROG_H) / 2) + 1; // shifted 1 pixel down as requested
        int filledW = (int) (PROG_W * healthFraction);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Layer 1: background
        gui.blit(BLIZZA_BAR, barX, barY, 0, 0, BAR_W, BAR_H, BAR_W, BAR_H);
        // Layer 2: health fill (clipped)
        if (filledW > 0) {
            gui.blit(BLIZZA_PROGRESS, barX + progOffX, barY + progOffY, 0, 0, filledW, PROG_H, PROG_W, PROG_H);
        }
        // Layer 3: frame on top
        gui.blit(BLIZZA_BAR, barX, barY, 0, 0, BAR_W, BAR_H, BAR_W, BAR_H);

        RenderSystem.disableBlend();

        String bossName = blizza.getDisplayName().getString();
        int nameW = mc.font.width(bossName);
        gui.drawString(mc.font, Component.literal(bossName), (screenW - nameW) / 2, barY + BAR_H + 2, 0xFFFFFF, true);
        
        return startY + BAR_H + mc.font.lineHeight + 6;
    }

    private static int renderDeviartrasBossBar(GuiGraphics gui, Minecraft mc, Player player, int startY) {
        DeviartrasEntity deviartras = null;
        double closestDist = 200.0 * 200.0;
        net.minecraft.world.phys.AABB searchBox = player.getBoundingBox().inflate(200.0);
        for (DeviartrasEntity b : player.level().getEntitiesOfClass(DeviartrasEntity.class, searchBox, e -> e.isAlive())) {
            double d = player.distanceToSqr(b);
            if (d < closestDist) {
                closestDist = d;
                deviartras = b;
            }
        }
        if (deviartras == null) return startY;

        float healthFraction = Math.max(0f, Math.min(1f, deviartras.getHealthFraction()));
        int screenW = mc.getWindow().getGuiScaledWidth();
        int barX = (screenW - BAR_W) / 2;
        int barY = startY; 
        int progOffX = (BAR_W - PROG_W) / 2;
        int progOffY = ((BAR_H - PROG_H) / 2) + 1; // shifted 1 pixel down as requested
        int filledW = (int) (PROG_W * healthFraction);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Layer 1: background
        gui.blit(DEVIARTRAS_BAR, barX, barY, 0, 0, BAR_W, BAR_H, BAR_W, BAR_H);
        // Layer 2: health fill (clipped)
        if (filledW > 0) {
            gui.blit(DEVIARTRAS_PROGRESS, barX + progOffX, barY + progOffY, 0, 0, filledW, PROG_H, PROG_W, PROG_H);
        }
        // Layer 3: frame on top
        gui.blit(DEVIARTRAS_BAR, barX, barY, 0, 0, BAR_W, BAR_H, BAR_W, BAR_H);

        RenderSystem.disableBlend();

        String bossName = deviartras.getDisplayName().getString();
        int nameW = mc.font.width(bossName);
        gui.drawString(mc.font, Component.literal(bossName), (screenW - nameW) / 2, barY + BAR_H + 2, 0xFFFFFF, true);
        
        return startY + BAR_H + mc.font.lineHeight + 6;
    }

    private static int renderPatientiaBossBar(GuiGraphics gui, Minecraft mc, Player player, int startY) {
        net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity patientia = null;
        double closestDist = 200.0 * 200.0;
        net.minecraft.world.phys.AABB searchBox = player.getBoundingBox().inflate(200.0);
        for (net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity b : player.level().getEntitiesOfClass(net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity.class, searchBox, e -> e.isAlive())) {
            double d = player.distanceToSqr(b);
            if (d < closestDist) {
                closestDist = d;
                patientia = b;
            }
        }
        if (patientia == null) return startY;

        float healthFraction = Math.max(0f, Math.min(1f, patientia.getHealthFraction()));
        int screenW = mc.getWindow().getGuiScaledWidth();
        int barX = (screenW - BAR_W) / 2;
        int barY = startY; 
        int progOffX = (BAR_W - PROG_W) / 2;
        int progOffY = ((BAR_H - PROG_H) / 2) + 1; // shifted 1 pixel down as requested
        int filledW = (int) (PROG_W * healthFraction);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Layer 1: background
        gui.blit(PATIENTIA_BAR, barX, barY, 0, 0, BAR_W, BAR_H, BAR_W, BAR_H);
        // Layer 2: health fill (clipped)
        if (filledW > 0) {
            gui.blit(PATIENTIA_PROGRESS, barX + progOffX, barY + progOffY, 0, 0, filledW, PROG_H, PROG_W, PROG_H);
        }
        // Layer 3: frame on top
        gui.blit(PATIENTIA_BAR, barX, barY, 0, 0, BAR_W, BAR_H, BAR_W, BAR_H);

        RenderSystem.disableBlend();

        String bossName = patientia.getDisplayName().getString();
        int nameW = mc.font.width(bossName);
        gui.drawString(mc.font, Component.literal(bossName), (screenW - nameW) / 2, barY + BAR_H + 2, 0xFFFFFF, true);
        
        return startY + BAR_H + mc.font.lineHeight + 6;
    }

    // ── Spawn title renderer ──────────────────────────────────────────────
    private static void renderBlizzaTitle(GuiGraphics gui, Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now > blizzaTitleEndTime) return;

        long remaining = blizzaTitleEndTime - now;
        float alpha;
        if (remaining > TITLE_TOTAL_MS - TITLE_FADE_MS) {
            alpha = 1f - ((remaining - (TITLE_TOTAL_MS - TITLE_FADE_MS)) / (float) TITLE_FADE_MS);
        } else if (remaining < TITLE_FADE_MS) {
            alpha = remaining / (float) TITLE_FADE_MS;
        } else {
            alpha = 1f;
        }

        int screenW  = mc.getWindow().getGuiScaledWidth();
        int screenH  = mc.getWindow().getGuiScaledHeight();
        int alphaInt = (int) (alpha * 255) << 24;

        String line1 = "Choir of Frozen Waves";
        String line2 = "Blizza the Sage of Water";
        int line1W   = mc.font.width(line1) * 2;
        int line2W   = mc.font.width(line2);
        int centerY  = screenH / 3;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        gui.pose().pushPose();
        gui.pose().translate((screenW - line1W) / 2f, centerY - 10f, 0f);
        gui.pose().scale(2f, 2f, 1f);
        gui.drawString(mc.font, line1, 0, 0, 0xFFD700 | alphaInt, true);
        gui.pose().popPose();

        gui.drawString(mc.font, line2, (screenW - line2W) / 2, centerY + 16, 0xFFFFFF | alphaInt, true);

        RenderSystem.disableBlend();
    }

    // ── Deviartras spawn title renderer ────────────────────────────────
    private static void renderDeviartrasTitle(GuiGraphics gui, Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now > deviartrasTitleEndTime) return;

        long remaining = deviartrasTitleEndTime - now;
        float alpha;
        if (remaining > TITLE_TOTAL_MS - TITLE_FADE_MS) {
            alpha = 1f - ((remaining - (TITLE_TOTAL_MS - TITLE_FADE_MS)) / (float) TITLE_FADE_MS);
        } else if (remaining < TITLE_FADE_MS) {
            alpha = remaining / (float) TITLE_FADE_MS;
        } else {
            alpha = 1f;
        }

        int screenW  = mc.getWindow().getGuiScaledWidth();
        int screenH  = mc.getWindow().getGuiScaledHeight();
        int alphaInt = (int) (alpha * 255) << 24;

        String line1 = "Hatebound Dryad";
        String line2 = "Deviartras the Sage of Nature";
        int line1W   = mc.font.width(line1) * 2;
        int line2W   = mc.font.width(line2);
        int centerY  = screenH / 3;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Large title line in green
        gui.pose().pushPose();
        gui.pose().translate((screenW - line1W) / 2f, centerY - 10f, 0f);
        gui.pose().scale(2f, 2f, 1f);
        gui.drawString(mc.font, line1, 0, 0, 0x55FF55 | alphaInt, true);
        gui.pose().popPose();

        // Subtitle in gold
        gui.drawString(mc.font, line2, (screenW - line2W) / 2, centerY + 16, 0xFFD700 | alphaInt, true);

        RenderSystem.disableBlend();
    }

    // ── Patientia spawn title renderer ────────────────────────────────
    private static void renderPatientiaTitle(GuiGraphics gui, Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now > patientiaTitleEndTime) return;

        long remaining = patientiaTitleEndTime - now;
        float alpha;
        if (remaining > TITLE_TOTAL_MS - TITLE_FADE_MS) {
            alpha = 1f - ((remaining - (TITLE_TOTAL_MS - TITLE_FADE_MS)) / (float) TITLE_FADE_MS);
        } else if (remaining < TITLE_FADE_MS) {
            alpha = remaining / (float) TITLE_FADE_MS;
        } else {
            alpha = 1f;
        }

        int screenW  = mc.getWindow().getGuiScaledWidth();
        int screenH  = mc.getWindow().getGuiScaledHeight();
        int alphaInt = (int) (alpha * 255) << 24;

        String line1 = "Commandment of Patience";
        String line2 = "Patientia the Sage of Light";
        int line1W   = mc.font.width(line1) * 2;
        int line2W   = mc.font.width(line2);
        int centerY  = screenH / 3;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Large title line in gold
        gui.pose().pushPose();
        gui.pose().translate((screenW - line1W) / 2f, centerY - 10f, 0f);
        gui.pose().scale(2f, 2f, 1f);
        gui.drawString(mc.font, line1, 0, 0, 0xFFD700 | alphaInt, true);
        gui.pose().popPose();

        // Subtitle in white
        gui.drawString(mc.font, line2, (screenW - line2W) / 2, centerY + 16, 0xFFFFFF | alphaInt, true);

        RenderSystem.disableBlend();
    }

    // ── Generic boss/miniboss title renderer ──────────────────────────
    private static void renderCustomBossTitle(GuiGraphics gui, Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now > customBossTitleEndTime || customBossTitleLine1.isEmpty()) return;

        long remaining = customBossTitleEndTime - now;
        float alpha;
        if (remaining > TITLE_TOTAL_MS - TITLE_FADE_MS) {
            alpha = 1f - ((remaining - (TITLE_TOTAL_MS - TITLE_FADE_MS)) / (float) TITLE_FADE_MS);
        } else if (remaining < TITLE_FADE_MS) {
            alpha = remaining / (float) TITLE_FADE_MS;
        } else {
            alpha = 1f;
        }

        int screenW  = mc.getWindow().getGuiScaledWidth();
        int screenH  = mc.getWindow().getGuiScaledHeight();
        int alphaInt = (int) (alpha * 255) << 24;

        String line1 = customBossTitleLine1;
        String line2 = customBossTitleLine2;
        int rawW1    = Math.max(1, mc.font.width(line1));
        float scale1 = Math.min(2.0f, Math.max(80.0f, screenW - 24.0f) / rawW1);
        float line1W = rawW1 * scale1;
        int line2W   = mc.font.width(line2);
        int centerY  = screenH / 3;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        gui.pose().pushPose();
        gui.pose().translate((screenW - line1W) / 2f, centerY - 10f, 0f);
        gui.pose().scale(scale1, scale1, 1f);
        gui.drawString(mc.font, line1, 0, 0, customBossTitleColor1 | alphaInt, true);
        gui.pose().popPose();

        if (!line2.isEmpty()) {
            gui.drawString(mc.font, line2, (screenW - line2W) / 2, centerY + 16, customBossTitleColor2 | alphaInt, true);
        }

        RenderSystem.disableBlend();
    }

    private static ResourceLocation selectTextureByPercent(int percent) {
        if (percent <= 0)
            return TEX_0;
        if (percent <= 25)
            return TEX_25;
        if (percent <= 50)
            return TEX_50;
        if (percent <= 75)
            return TEX_75;
        return TEX_100;
    }

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        if (AnimeImpactState.isActive()) {
            AnimeImpactState.renderOverlay(event.getGuiGraphics());
        }
        if (net.ganyusbathwater.oririmod.client.render.planetary.SupernovaFlashState.isActive()) {
            net.ganyusbathwater.oririmod.client.render.planetary.SupernovaFlashState.renderOverlay(event.getGuiGraphics());
        }

        if (TimestopState.isActive()) {
            Minecraft mc = Minecraft.getInstance();
            int width = mc.getWindow().getGuiScaledWidth();
            int height = mc.getWindow().getGuiScaledHeight();

            RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();

            // Dark purple/sepia overlay to wash out colors
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
            RenderSystem.defaultBlendFunc();
            
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            com.mojang.blaze3d.vertex.Tesselator tesselator = com.mojang.blaze3d.vertex.Tesselator.getInstance();
            com.mojang.blaze3d.vertex.BufferBuilder bufferbuilder = tesselator.begin(
                    com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                    com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR
            );

            org.joml.Matrix4f matrix = event.getGuiGraphics().pose().last().pose();

            int r = 30;
            int g = 10;
            int b = 50;
            int a = 160; // ~60% opacity

            bufferbuilder.addVertex(matrix, 0, height, 0).setColor(r, g, b, a);
            bufferbuilder.addVertex(matrix, width, height, 0).setColor(r, g, b, a);
            bufferbuilder.addVertex(matrix, width, 0, 0).setColor(r, g, b, a);
            bufferbuilder.addVertex(matrix, 0, 0, 0).setColor(r, g, b, a);

            com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(bufferbuilder.buildOrThrow());

            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            net.ganyusbathwater.oririmod.client.render.world.AbyssalDarknessManager
                    .renderShaderAbyssOverlay(event.getPartialTick().getGameTimeDeltaPartialTick(false));
            return;
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            net.ganyusbathwater.oririmod.client.render.planetary.AnimeWindTraceRenderer.render(
                    event.getPoseStack(),
                    event.getCamera().getPosition(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            return;
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            if (TimestopState.isActive()) {
                TimestopWaveRenderer.render(event.getPoseStack(), event.getProjectionMatrix(), event.getCamera());
            }
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        float amp = net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.getCurrentShakeAmplitude();
        if (amp > 0.001f) {
            double t = (System.currentTimeMillis() % 10000L) * 0.065;
            event.setYaw(event.getYaw() + (float) (Math.sin(t * 1.7) * amp));
            event.setPitch(event.getPitch() + (float) (Math.cos(t * 2.3) * amp * 0.85));
            event.setRoll(event.getRoll() + (float) (Math.sin(t * 2.9) * amp * 1.15));
        }
    }

    @SubscribeEvent
    public static void onRegisterIClientItemExtensions(
            net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new net.ganyusbathwater.oririmod.client.render.item.JadeShieldRenderer();
                }
                return this.renderer;
            }
        }, net.ganyusbathwater.oririmod.item.ModItems.JADE_SHIELD.get());
    }
}