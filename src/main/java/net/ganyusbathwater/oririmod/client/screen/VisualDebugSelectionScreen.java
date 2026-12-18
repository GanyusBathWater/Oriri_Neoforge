package net.ganyusbathwater.oririmod.client.screen;

import net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState;
import net.ganyusbathwater.oririmod.client.render.world.AnimeImpactState;
import net.ganyusbathwater.oririmod.client.render.world.TimestopState;
import net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxState;
import net.ganyusbathwater.oririmod.network.packet.ClearSingularityPayload;
import net.ganyusbathwater.oririmod.network.packet.SpawnSingularityPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import static net.ganyusbathwater.oririmod.client.screen.DungeonGuiStyle.*;

/**
 * Programmatic Amethyst-and-Cyan Visual FX Debug Console.
 */
public class VisualDebugSelectionScreen extends Screen {

    private static final int PANEL_W = 276;
    private static final int PANEL_H = 240;

    private record ColorPreset(String name, int ring, int inner, int outer) {}

    private static final ColorPreset[] SINGULARITY_PRESETS = {
            new ColorPreset("Solar",   0xFFE094, 0xFF9E29, 0xBD2E08),
            new ColorPreset("Abyss",   0xE3B8FF, 0x9B3BFF, 0x3A0C7A),
            new ColorPreset("Crimson", 0xFFD0A8, 0xFF3A24, 0x6E0707),
            new ColorPreset("Quasar",  0xD4F6FF, 0x38B6FF, 0x0A2E8A)
    };

    private static int selectedPresetIndex = 0;

    private SanctuaryButton lunarSkyboxButton;
    private SanctuaryButton skySingularityButton;
    private SanctuaryButton lensingModeButton;
    private SanctuaryButton colorPresetButton;
    private SanctuaryButton gapProbeButton;

    public VisualDebugSelectionScreen() {
        super(Component.literal("Visual Debug Menu"));
    }

    @Override
    protected void init() {
        super.init();

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        int btnW = PANEL_W - 28;
        int halfW = (btnW - 6) / 2;
        int btnX = left + 14;
        int rightX = btnX + halfW + 6;
        int y = top + 36;

        boolean lunarOn = LunarSkyboxState.isEnabled();
        this.lunarSkyboxButton = new SanctuaryButton(
                btnX, y, btnW, 20,
                Component.literal("Lunar Skybox: " + (lunarOn ? "ON" : "OFF")),
                lunarOn ? ButtonTone.EMERALD : ButtonTone.NEUTRAL,
                () -> {
                    boolean newState = LunarSkyboxState.toggle();
                    this.lunarSkyboxButton.setMessage(Component.literal("Lunar Skybox: " + (newState ? "ON" : "OFF")));
                    this.lunarSkyboxButton.setTone(newState ? ButtonTone.EMERALD : ButtonTone.NEUTRAL);
                }
        );
        this.addRenderableWidget(this.lunarSkyboxButton);

        y += 23;
        this.addRenderableWidget(new SanctuaryButton(
                btnX, y, halfW, 20,
                Component.literal("Anime Impact (1s)"),
                ButtonTone.CYAN,
                () -> {
                    AnimeImpactState.triggerImpact(1000);
                    this.onClose();
                }
        ));

        this.addRenderableWidget(new SanctuaryButton(
                rightX, y, halfW, 20,
                Component.literal("Timestop (10s)"),
                ButtonTone.PRIMARY,
                () -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null) {
                        TimestopState.triggerTimestop(10000, mc.player.position());
                    }
                    this.onClose();
                }
        ));

        y += 23;
        boolean circlesOn = net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.isDebugPreviewEnabled();
        final SanctuaryButton[] circlesButtonRef = new SanctuaryButton[1];
        circlesButtonRef[0] = new SanctuaryButton(
                btnX, y, btnW, 20,
                Component.literal("Preview All 6 Circles: " + (circlesOn ? "ON" : "OFF")),
                circlesOn ? ButtonTone.EMERALD : ButtonTone.NEUTRAL,
                () -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null) {
                        boolean newState = net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.toggleDebugPreview(mc.player.position());
                        circlesButtonRef[0].setMessage(Component.literal("Preview All 6 Circles: " + (newState ? "ON" : "OFF")));
                        circlesButtonRef[0].setTone(newState ? ButtonTone.EMERALD : ButtonTone.NEUTRAL);
                    }
                }
        );
        this.addRenderableWidget(circlesButtonRef[0]);

        // --- Singularity Black Hole Controls ---
        y += 30;
        boolean skyBhOn = SkySingularityState.isEnabled();
        this.skySingularityButton = new SanctuaryButton(
                btnX, y, halfW, 20,
                Component.literal("Sky Black Hole: " + (skyBhOn ? "ON" : "OFF")),
                skyBhOn ? ButtonTone.EMERALD : ButtonTone.NEUTRAL,
                () -> {
                    boolean newState = SkySingularityState.toggle();
                    this.skySingularityButton.setMessage(Component.literal("Sky Black Hole: " + (newState ? "ON" : "OFF")));
                    this.skySingularityButton.setTone(newState ? ButtonTone.EMERALD : ButtonTone.NEUTRAL);
                }
        );
        this.addRenderableWidget(this.skySingularityButton);

        boolean fullLens = SkySingularityState.isFullLensing();
        this.lensingModeButton = new SanctuaryButton(
                rightX, y, halfW, 20,
                Component.literal("Lensing: " + (fullLens ? "FULL" : "LOCAL")),
                fullLens ? ButtonTone.CYAN : ButtonTone.PRIMARY,
                () -> {
                    boolean newState = SkySingularityState.toggleLensingMode();
                    this.lensingModeButton.setMessage(Component.literal("Lensing: " + (newState ? "FULL" : "LOCAL")));
                    this.lensingModeButton.setTone(newState ? ButtonTone.CYAN : ButtonTone.PRIMARY);
                }
        );
        this.addRenderableWidget(this.lensingModeButton);

        y += 23;
        this.addRenderableWidget(new SanctuaryButton(
                btnX, y, halfW, 20,
                Component.literal("Spawn Singularity"),
                ButtonTone.PRIMARY,
                () -> {
                    ColorPreset preset = SINGULARITY_PRESETS[selectedPresetIndex];
                    PacketDistributor.sendToServer(new SpawnSingularityPayload(
                            SkySingularityState.isFullLensing(),
                            preset.ring(),
                            preset.inner(),
                            preset.outer()
                    ));
                    this.onClose();
                }
        ));

        this.addRenderableWidget(new SanctuaryButton(
                rightX, y, halfW, 20,
                Component.literal("Clear Singularities"),
                ButtonTone.CRIMSON,
                () -> PacketDistributor.sendToServer(new ClearSingularityPayload())
        ));

        y += 23;
        ColorPreset currentPreset = SINGULARITY_PRESETS[selectedPresetIndex];
        this.colorPresetButton = new SanctuaryButton(
                btnX, y, halfW, 20,
                Component.literal("Color: " + currentPreset.name()),
                ButtonTone.NEUTRAL,
                () -> {
                    selectedPresetIndex = (selectedPresetIndex + 1) % SINGULARITY_PRESETS.length;
                    ColorPreset next = SINGULARITY_PRESETS[selectedPresetIndex];
                    SkySingularityState.setColorsRgb(next.ring(), next.inner(), next.outer());
                    this.colorPresetButton.setMessage(Component.literal("Color: " + next.name()));
                }
        );
        this.addRenderableWidget(this.colorPresetButton);

        boolean probeOn = SkySingularityState.isGapProbeEnabled();
        this.gapProbeButton = new SanctuaryButton(
                rightX, y, halfW, 20,
                Component.literal("Gap Probe: " + (probeOn ? "ON" : "OFF")),
                probeOn ? ButtonTone.CRIMSON : ButtonTone.NEUTRAL,
                () -> {
                    boolean newState = SkySingularityState.toggleGapProbe();
                    this.gapProbeButton.setMessage(Component.literal("Gap Probe: " + (newState ? "ON" : "OFF")));
                    this.gapProbeButton.setTone(newState ? ButtonTone.CRIMSON : ButtonTone.NEUTRAL);
                }
        );
        this.addRenderableWidget(this.gapProbeButton);

        this.addRenderableWidget(new SanctuaryButton(
                this.width / 2 - 44,
                top + PANEL_H - 28,
                88,
                20,
                Component.translatable("screen.oririmod.dungeon.close"),
                ButtonTone.NEUTRAL,
                this::onClose
        ));
    }

    @Override
    public void renderBackground(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderTransparentBackground(gfx);

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        drawSanctuaryPanel(gfx, left, top, PANEL_W, PANEL_H, AMETHYST, AMETHYST_DIM);
        gfx.drawCenteredString(this.font,
                this.title.copy().withStyle(ChatFormatting.BOLD),
                this.width / 2, top + 12, CYAN_LIGHT);
        drawGildedDivider(gfx, left + 14, top + 28, PANEL_W - 28, AMETHYST);
        drawGildedDivider(gfx, left + 14, top + 106, PANEL_W - 28, AMETHYST_DIM);
        drawGildedDivider(gfx, left + 14, top + PANEL_H - 35, PANEL_W - 28, AMETHYST_DIM);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
