package net.ganyusbathwater.oririmod.client.screen;

import net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState;
import net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState;
import net.ganyusbathwater.oririmod.client.render.singularity.WhiteHoleBarrageRenderer;
import net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxState;
import net.ganyusbathwater.oririmod.entity.custom.RiftColorPalette;
import net.ganyusbathwater.oririmod.entity.custom.RiftEntity;
import net.ganyusbathwater.oririmod.entity.custom.RiftFrameStyle;
import net.ganyusbathwater.oririmod.entity.custom.RiftInteriorStyle;
import net.ganyusbathwater.oririmod.network.packet.ClearSingularityPayload;
import net.ganyusbathwater.oririmod.network.packet.RiftDebugPayload;
import net.ganyusbathwater.oririmod.network.packet.SpawnSingularityPayload;
import net.ganyusbathwater.oririmod.network.packet.VisualDebugActionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import static net.ganyusbathwater.oririmod.client.screen.DungeonGuiStyle.*;

/**
 * Paged Global Visual FX Debug Console (Sky / Entity / Tools).
 * All toggles, sliders, and cinematic transitions synchronize globally across Multiplayer.
 */
public class VisualDebugSelectionScreen extends Screen {

    private static final int PANEL_W = 286;
    private static final int PANEL_H = 270;

    private static final int TAB_SKY = 0;
    private static final int TAB_ENTITY = 1;
    private static final int TAB_RIFT = 2;
    private static final int TAB_TOOLS = 3;

    private record ColorPreset(String name, int ring, int inner, int outer) {}

    private static final ColorPreset[] SINGULARITY_PRESETS = {
            new ColorPreset("Solar",   0xFFE094, 0xFF9E29, 0xBD2E08),
            new ColorPreset("Abyss",   0xE3B8FF, 0x9B3BFF, 0x3A0C7A),
            new ColorPreset("Crimson", 0xFFD0A8, 0xFF3A24, 0x6E0707),
            new ColorPreset("Quasar",  0xD4F6FF, 0x38B6FF, 0x0A2E8A)
    };

    private static final float[] RIFT_ROLL_PRESETS = { 0.0f, 30.0f, -35.0f, 90.0f };
    private static final String[] RIFT_ROLL_LABELS = { "0° (Upright)", "30° (Slash)", "-35° (Slash)", "90° (Flat)" };

    private static int selectedPresetIndex = 0;
    private static int activeTab = TAB_SKY;

    // Persistent client selections for the Rift tab
    private static RiftFrameStyle selectedRiftFrame = RiftFrameStyle.BRUTE_FORCE;
    private static RiftInteriorStyle selectedRiftInterior = RiftInteriorStyle.STORM;
    private static RiftColorPalette selectedRiftPalette = RiftColorPalette.VOID_AMETHYST;
    private static float selectedRiftSize = 10.0f;
    private static int selectedRiftRollIndex = 0;
    private static boolean selectedRiftMatchPitch = false;

    // Tab buttons
    private SanctuaryButton tabSkyButton;
    private SanctuaryButton tabEntityButton;
    private SanctuaryButton tabRiftButton;
    private SanctuaryButton tabToolsButton;

    // Rift tab widgets
    private SanctuaryButton riftFrameButton;
    private SanctuaryButton riftInteriorButton;
    private SanctuaryButton riftPaletteButton;
    private RiftSizeSlider riftSizeSlider;
    private SanctuaryButton riftRollButton;
    private SanctuaryButton riftPitchButton;

    // Sky tab widgets
    private SanctuaryButton skyHoleModeButton;
    private SanctuaryButton whiteHoleRainButton;
    private SanctuaryButton lensingModeButton;
    private SanctuaryButton colorPresetButton;
    private SanctuaryButton lunarSkyboxButton;
    private SanctuaryButton circlesButton;

    // Tools tab widgets
    private MorphScrubSlider morphScrubSlider;
    private SanctuaryButton scrubLockButton;
    private SanctuaryButton transitionSpeedButton;
    private SanctuaryButton gapProbeButton;
    private SanctuaryButton blockDestructionButton;

    public VisualDebugSelectionScreen() {
        super(Component.literal("Visual Debug Menu (Global)"));
    }

    public static void applyPresetFromServer(int index) {
        int clamped = Math.floorMod(index, SINGULARITY_PRESETS.length);
        selectedPresetIndex = clamped;
        ColorPreset p = SINGULARITY_PRESETS[clamped];
        SkySingularityState.setColorsRgb(p.ring(), p.inner(), p.outer());
    }

    private void switchTab(int newTab) {
        if (activeTab != newTab) {
            activeTab = newTab;
            this.rebuildWidgets();
        }
    }

    @Override
    protected void init() {
        super.init();

        // Clear stale widget refs when rebuilding for another tab
        skyHoleModeButton = null;
        whiteHoleRainButton = null;
        lensingModeButton = null;
        colorPresetButton = null;
        lunarSkyboxButton = null;
        circlesButton = null;
        morphScrubSlider = null;
        scrubLockButton = null;
        transitionSpeedButton = null;
        gapProbeButton = null;
        blockDestructionButton = null;
        riftFrameButton = null;
        riftInteriorButton = null;
        riftPaletteButton = null;
        riftSizeSlider = null;
        riftRollButton = null;
        riftPitchButton = null;

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        int innerW = PANEL_W - 28;
        int btnX = left + 14;
        int halfW = (innerW - 6) / 2;
        int rightX = btnX + halfW + 6;

        // --- Top Tab Row (Sky / Entity / Rift / Tools) ---
        int tabW = (innerW - 12) / 4;
        int tabY = top + 34;
        this.tabSkyButton = new SanctuaryButton(
                btnX, tabY, tabW, 18,
                Component.literal("Sky"),
                activeTab == TAB_SKY ? ButtonTone.CYAN : ButtonTone.NEUTRAL,
                () -> switchTab(TAB_SKY)
        );
        this.tabEntityButton = new SanctuaryButton(
                btnX + tabW + 4, tabY, tabW, 18,
                Component.literal("Entity"),
                activeTab == TAB_ENTITY ? ButtonTone.CYAN : ButtonTone.NEUTRAL,
                () -> switchTab(TAB_ENTITY)
        );
        this.tabRiftButton = new SanctuaryButton(
                btnX + (tabW + 4) * 2, tabY, tabW, 18,
                Component.literal("Rift"),
                activeTab == TAB_RIFT ? ButtonTone.CYAN : ButtonTone.NEUTRAL,
                () -> switchTab(TAB_RIFT)
        );
        this.tabToolsButton = new SanctuaryButton(
                btnX + (tabW + 4) * 3, tabY, innerW - (tabW + 4) * 3, 18,
                Component.literal("Tools"),
                activeTab == TAB_TOOLS ? ButtonTone.CYAN : ButtonTone.NEUTRAL,
                () -> switchTab(TAB_TOOLS)
        );
        this.addRenderableWidget(this.tabSkyButton);
        this.addRenderableWidget(this.tabEntityButton);
        this.addRenderableWidget(this.tabRiftButton);
        this.addRenderableWidget(this.tabToolsButton);

        int y = top + 62;

        if (activeTab == TAB_SKY) {
            // Row 1: Sky Hole OFF / BLACK / WHITE
            this.skyHoleModeButton = new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.CYCLE_SKY_HOLE_MODE))
            );
            this.addRenderableWidget(this.skyHoleModeButton);

            // Row 2: Sky Black -> White | White -> Black (8s cinematic transitions)
            y += 23;
            this.addRenderableWidget(new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.literal("Sky: Black -> White"),
                    ButtonTone.CYAN,
                    () -> {
                        PacketDistributor.sendToServer(new VisualDebugActionPayload(
                                VisualDebugActionPayload.SKY_TRANSITION_B2W));
                        this.onClose();
                    }
            ));
            this.addRenderableWidget(new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.literal("Sky: White -> Black"),
                    ButtonTone.PRIMARY,
                    () -> {
                        PacketDistributor.sendToServer(new VisualDebugActionPayload(
                                VisualDebugActionPayload.SKY_TRANSITION_W2B));
                        this.onClose();
                    }
            ));

            // Row 3: Boss Attack — White Hole Rain (20s), enabled ONLY when Sky Black Hole is active!
            y += 23;
            this.whiteHoleRainButton = new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.empty(), ButtonTone.CRIMSON,
                    () -> {
                        PacketDistributor.sendToServer(new VisualDebugActionPayload(
                                VisualDebugActionPayload.TRIGGER_WHITE_HOLE_RAIN));
                        this.onClose();
                    }
            );
            this.addRenderableWidget(this.whiteHoleRainButton);

            // Row 3: Lensing FULL/LOCAL | Color Preset
            y += 23;
            this.lensingModeButton = new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.empty(), ButtonTone.CYAN,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.TOGGLE_LENSING_MODE))
            );
            this.addRenderableWidget(this.lensingModeButton);

            this.colorPresetButton = new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.CYCLE_COLOR_PRESET))
            );
            this.addRenderableWidget(this.colorPresetButton);

            // Row 4: Lunar Skybox ON/OFF
            y += 26;
            this.lunarSkyboxButton = new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.TOGGLE_LUNAR_SKYBOX))
            );
            this.addRenderableWidget(this.lunarSkyboxButton);

            // Row 5: Anime Impact | Timestop
            y += 23;
            this.addRenderableWidget(new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.literal("Anime Impact (1s)"),
                    ButtonTone.CYAN,
                    () -> {
                        PacketDistributor.sendToServer(new VisualDebugActionPayload(
                                VisualDebugActionPayload.TRIGGER_ANIME_IMPACT));
                        this.onClose();
                    }
            ));
            this.addRenderableWidget(new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.literal("Timestop (10s)"),
                    ButtonTone.PRIMARY,
                    () -> {
                        PacketDistributor.sendToServer(new VisualDebugActionPayload(
                                VisualDebugActionPayload.TRIGGER_TIMESTOP));
                        this.onClose();
                    }
            ));

            // Row 6: Preview All 6 Circles
            y += 23;
            this.circlesButton = new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.TOGGLE_CIRCLES_PREVIEW))
            );
            this.addRenderableWidget(this.circlesButton);

        } else if (activeTab == TAB_ENTITY) {
            // Row 1: Spawn Black Hole | Spawn White Hole
            this.addRenderableWidget(new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.literal("Spawn Black Hole"),
                    ButtonTone.PRIMARY,
                    () -> {
                        ColorPreset preset = SINGULARITY_PRESETS[selectedPresetIndex];
                        PacketDistributor.sendToServer(new SpawnSingularityPayload(
                                SkySingularityState.isFullLensing(),
                                preset.ring(), preset.inner(), preset.outer(),
                                false
                        ));
                        this.onClose();
                    }
            ));
            this.addRenderableWidget(new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.literal("Spawn White Hole"),
                    ButtonTone.CYAN,
                    () -> {
                        ColorPreset preset = SINGULARITY_PRESETS[selectedPresetIndex];
                        PacketDistributor.sendToServer(new SpawnSingularityPayload(
                                SkySingularityState.isFullLensing(),
                                preset.ring(), preset.inner(), preset.outer(),
                                true
                        ));
                        this.onClose();
                    }
            ));

            // Row 2: All Entities Black -> White | White -> Black
            y += 26;
            this.addRenderableWidget(new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.literal("All: Black -> White"),
                    ButtonTone.CYAN,
                    () -> {
                        PacketDistributor.sendToServer(new VisualDebugActionPayload(
                                VisualDebugActionPayload.ENTITY_TRANSITION_B2W));
                        this.onClose();
                    }
            ));
            this.addRenderableWidget(new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.literal("All: White -> Black"),
                    ButtonTone.PRIMARY,
                    () -> {
                        PacketDistributor.sendToServer(new VisualDebugActionPayload(
                                VisualDebugActionPayload.ENTITY_TRANSITION_W2B));
                        this.onClose();
                    }
            ));

            // Row 3: Lensing FULL/LOCAL | Color Preset (convenience mirror for spawning)
            y += 26;
            this.lensingModeButton = new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.empty(), ButtonTone.CYAN,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.TOGGLE_LENSING_MODE))
            );
            this.addRenderableWidget(this.lensingModeButton);

            this.colorPresetButton = new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.CYCLE_COLOR_PRESET))
            );
            this.addRenderableWidget(this.colorPresetButton);

            // Row 4: Clear All Singularities
            y += 30;
            this.addRenderableWidget(new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.literal("Clear All Singularities"),
                    ButtonTone.CRIMSON,
                    () -> PacketDistributor.sendToServer(new ClearSingularityPayload())
            ));

        } else if (activeTab == TAB_RIFT) {
            // --- RIFT TAB ---
            // Row 1: Frame Style | Interior Style
            this.riftFrameButton = new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.empty(), ButtonTone.CYAN,
                    () -> {
                        selectedRiftFrame = selectedRiftFrame.next();
                        refreshButtonStates();
                    }
            );
            this.addRenderableWidget(this.riftFrameButton);

            this.riftInteriorButton = new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.empty(), ButtonTone.PRIMARY,
                    () -> {
                        selectedRiftInterior = selectedRiftInterior.next();
                        refreshButtonStates();
                    }
            );
            this.addRenderableWidget(this.riftInteriorButton);

            // Row 2: Color Palette Preset
            y += 24;
            this.riftPaletteButton = new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> {
                        selectedRiftPalette = selectedRiftPalette.next();
                        refreshButtonStates();
                    }
            );
            this.addRenderableWidget(this.riftPaletteButton);

            // Row 3: Size Slider (2 .. 80 blocks)
            y += 24;
            this.riftSizeSlider = new RiftSizeSlider(btnX, y, innerW, 20, selectedRiftSize);
            this.addRenderableWidget(this.riftSizeSlider);

            // Row 4: Roll Preset | Pitch Mode
            y += 24;
            this.riftRollButton = new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> {
                        selectedRiftRollIndex = (selectedRiftRollIndex + 1) % RIFT_ROLL_PRESETS.length;
                        refreshButtonStates();
                    }
            );
            this.addRenderableWidget(this.riftRollButton);

            this.riftPitchButton = new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> {
                        selectedRiftMatchPitch = !selectedRiftMatchPitch;
                        refreshButtonStates();
                    }
            );
            this.addRenderableWidget(this.riftPitchButton);

            // Row 5: Spawn Rift | Close All Rifts (animated)
            y += 28;
            this.addRenderableWidget(new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.literal("Spawn Rift"),
                    ButtonTone.EMERALD,
                    () -> {
                        PacketDistributor.sendToServer(RiftDebugPayload.spawn(
                                selectedRiftFrame.ordinal(),
                                selectedRiftInterior.ordinal(),
                                selectedRiftPalette.ordinal(),
                                selectedRiftSize,
                                RIFT_ROLL_PRESETS[selectedRiftRollIndex],
                                selectedRiftMatchPitch
                        ));
                        this.onClose();
                    }
            ));
            this.addRenderableWidget(new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.literal("Close All Rifts"),
                    ButtonTone.PRIMARY,
                    () -> PacketDistributor.sendToServer(RiftDebugPayload.closeAll())
            ));

            // Row 6: Clear All Rifts (instant)
            y += 24;
            this.addRenderableWidget(new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.literal("Clear All Rifts (Instant)"),
                    ButtonTone.CRIMSON,
                    () -> PacketDistributor.sendToServer(RiftDebugPayload.clearAll())
            ));

        } else {
            // --- TOOLS TAB ---
            // Row 1: Morph Scrub Slider (0.00 .. 1.00)
            this.morphScrubSlider = new MorphScrubSlider(
                    btnX, y, innerW, 20, SkySingularityState.getScrubMorphValue()
            );
            this.addRenderableWidget(this.morphScrubSlider);

            // Row 2: Scrub Lock ON/OFF (freeze/unfreeze HoleMorph at slider)
            y += 24;
            this.scrubLockButton = new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.TOGGLE_SCRUB_LOCK))
            );
            this.addRenderableWidget(this.scrubLockButton);

            // Row 3: Transition Speed (0.5x / 1x / 2x)
            y += 26;
            this.transitionSpeedButton = new SanctuaryButton(
                    btnX, y, innerW, 20,
                    Component.empty(), ButtonTone.CYAN,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.CYCLE_TRANSITION_SPEED))
            );
            this.addRenderableWidget(this.transitionSpeedButton);

            // Row 4: Block Destruction ON/OFF | Gap Probe ON/OFF
            y += 26;
            this.blockDestructionButton = new SanctuaryButton(
                    btnX, y, halfW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.TOGGLE_BLOCK_DESTRUCTION))
            );
            this.addRenderableWidget(this.blockDestructionButton);

            this.gapProbeButton = new SanctuaryButton(
                    rightX, y, halfW, 20,
                    Component.empty(), ButtonTone.NEUTRAL,
                    () -> PacketDistributor.sendToServer(new VisualDebugActionPayload(
                            VisualDebugActionPayload.TOGGLE_GAP_PROBE))
            );
            this.addRenderableWidget(this.gapProbeButton);
        }

        // Bottom Close Button
        this.addRenderableWidget(new SanctuaryButton(
                this.width / 2 - 44,
                top + PANEL_H - 28,
                88,
                20,
                Component.translatable("screen.oririmod.dungeon.close"),
                ButtonTone.NEUTRAL,
                this::onClose
        ));

        refreshButtonStates();
    }

    /**
     * Updates all active tab button labels and tones from the latest server-synced client states.
     */
    public void refreshButtonStates() {
        if (this.skyHoleModeButton != null) {
            int mode = SkySingularityState.getSkyMode();
            String label = switch (mode) {
                case SkySingularityState.MODE_BLACK -> "Sky Hole: BLACK";
                case SkySingularityState.MODE_WHITE -> "Sky Hole: WHITE";
                default -> "Sky Hole: OFF";
            };
            ButtonTone tone = switch (mode) {
                case SkySingularityState.MODE_BLACK -> ButtonTone.PRIMARY;
                case SkySingularityState.MODE_WHITE -> ButtonTone.CYAN;
                default -> ButtonTone.NEUTRAL;
            };
            this.skyHoleModeButton.setMessage(Component.literal(label));
            this.skyHoleModeButton.setTone(tone);
        }
        if (this.whiteHoleRainButton != null) {
            boolean isBlackActive = SkySingularityState.getSkyMode() == SkySingularityState.MODE_BLACK
                    && !SkySingularityState.isTransitioning();
            boolean running = WhiteHoleBarrageRenderer.isBarrageActive();
            this.whiteHoleRainButton.active = isBlackActive && !running;
            if (running) {
                this.whiteHoleRainButton.setMessage(Component.literal("White Hole Rain: ACTIVE..."));
                this.whiteHoleRainButton.setTone(ButtonTone.NEUTRAL);
            } else if (isBlackActive) {
                this.whiteHoleRainButton.setMessage(Component.literal("Boss Attack: White Hole Rain (30s)"));
                this.whiteHoleRainButton.setTone(ButtonTone.CRIMSON);
            } else {
                this.whiteHoleRainButton.setMessage(Component.literal("White Hole Rain (Requires Sky Black Hole)"));
                this.whiteHoleRainButton.setTone(ButtonTone.NEUTRAL);
            }
        }
        if (this.lunarSkyboxButton != null) {
            boolean on = LunarSkyboxState.isEnabled();
            this.lunarSkyboxButton.setMessage(Component.literal("Lunar Skybox: " + (on ? "ON" : "OFF")));
            this.lunarSkyboxButton.setTone(on ? ButtonTone.EMERALD : ButtonTone.NEUTRAL);
        }
        if (this.circlesButton != null) {
            boolean on = BossMagicCircleClientState.isDebugPreviewEnabled();
            this.circlesButton.setMessage(Component.literal("Preview All 6 Circles: " + (on ? "ON" : "OFF")));
            this.circlesButton.setTone(on ? ButtonTone.EMERALD : ButtonTone.NEUTRAL);
        }
        if (this.lensingModeButton != null) {
            boolean full = SkySingularityState.isFullLensing();
            this.lensingModeButton.setMessage(Component.literal("Lensing: " + (full ? "FULL" : "LOCAL")));
            this.lensingModeButton.setTone(full ? ButtonTone.CYAN : ButtonTone.PRIMARY);
        }
        if (this.colorPresetButton != null) {
            ColorPreset current = SINGULARITY_PRESETS[selectedPresetIndex];
            this.colorPresetButton.setMessage(Component.literal("Color: " + current.name()));
        }
        if (this.scrubLockButton != null) {
            boolean locked = SkySingularityState.isScrubOverrideEnabled();
            this.scrubLockButton.setMessage(Component.literal("Scrub Freeze: " + (locked ? "ON (Frozen)" : "OFF (Live)")));
            this.scrubLockButton.setTone(locked ? ButtonTone.EMERALD : ButtonTone.NEUTRAL);
        }
        if (this.transitionSpeedButton != null) {
            float spd = SkySingularityState.getTransitionSpeed();
            String spdStr = (Math.abs(spd - 0.5f) < 0.05f) ? "0.5x (16s)"
                    : (Math.abs(spd - 2.0f) < 0.05f) ? "2.0x (4s)" : "1.0x (8s)";
            this.transitionSpeedButton.setMessage(Component.literal("Transition Speed: " + spdStr));
        }
        if (this.blockDestructionButton != null) {
            boolean on = SkySingularityState.isBlockDestructionEnabled();
            this.blockDestructionButton.setMessage(Component.literal("Debris: " + (on ? "ON" : "OFF")));
            this.blockDestructionButton.setTone(on ? ButtonTone.CRIMSON : ButtonTone.NEUTRAL);
        }
        if (this.gapProbeButton != null) {
            boolean on = SkySingularityState.isGapProbeEnabled();
            this.gapProbeButton.setMessage(Component.literal("Gap Probe: " + (on ? "ON" : "OFF")));
            this.gapProbeButton.setTone(on ? ButtonTone.CRIMSON : ButtonTone.NEUTRAL);
        }
        if (this.riftFrameButton != null) {
            String shortName = (selectedRiftFrame == RiftFrameStyle.BRUTE_FORCE) ? "Brute Force" : "Cracked Glass";
            this.riftFrameButton.setMessage(Component.literal("Frame: " + shortName));
        }
        if (this.riftInteriorButton != null) {
            this.riftInteriorButton.setMessage(Component.literal("Inside: " + selectedRiftInterior.getDisplayName()));
        }
        if (this.riftPaletteButton != null) {
            this.riftPaletteButton.setMessage(Component.literal("Palette: " + selectedRiftPalette.getDisplayName()));
        }
        if (this.riftRollButton != null) {
            this.riftRollButton.setMessage(Component.literal("Roll: " + RIFT_ROLL_LABELS[selectedRiftRollIndex]));
        }
        if (this.riftPitchButton != null) {
            this.riftPitchButton.setMessage(Component.literal("Pitch: " + (selectedRiftMatchPitch ? "Match Look" : "Vertical")));
            this.riftPitchButton.setTone(selectedRiftMatchPitch ? ButtonTone.CYAN : ButtonTone.NEUTRAL);
        }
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
        drawGildedDivider(gfx, left + 14, top + 56, PANEL_W - 28, AMETHYST_DIM);
        drawGildedDivider(gfx, left + 14, top + PANEL_H - 35, PANEL_W - 28, AMETHYST_DIM);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /**
     * Frame-by-frame Morph Scrub slider (0.00 = Black Hole .. 1.00 = White Hole).
     */
    private static final class MorphScrubSlider extends AbstractSliderButton {

        MorphScrubSlider(int x, int y, int width, int height, float initialValue) {
            super(x, y, width, height, Component.empty(), initialValue);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            int pct = (int) Math.round(this.value * 100.0);
            this.setMessage(Component.literal(String.format("HoleMorph Scrub: %.2f (%d%% White)", this.value, pct)));
        }

        @Override
        protected void applyValue() {
            float v = (float) this.value;
            SkySingularityState.setScrubOverrideEnabled(true);
            SkySingularityState.setScrubMorphValue(v);
            PacketDistributor.sendToServer(new VisualDebugActionPayload(
                    VisualDebugActionPayload.SET_SCRUB_MORPH, v
            ));
        }
    }

    /**
     * Rift size slider (2 .. 80 blocks).
     */
    private static final class RiftSizeSlider extends AbstractSliderButton {

        RiftSizeSlider(int x, int y, int width, int height, float initialSize) {
            super(x, y, width, height, Component.empty(),
                    (initialSize - RiftEntity.MIN_SIZE) / (RiftEntity.MAX_SIZE - RiftEntity.MIN_SIZE));
            updateMessage();
        }

        private float currentSize() {
            return Math.round(RiftEntity.MIN_SIZE + (float) this.value * (RiftEntity.MAX_SIZE - RiftEntity.MIN_SIZE));
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(String.format("Rift Size: %.0f blocks", currentSize())));
        }

        @Override
        protected void applyValue() {
            selectedRiftSize = currentSize();
        }
    }
}
