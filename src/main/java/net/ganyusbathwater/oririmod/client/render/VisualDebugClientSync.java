package net.ganyusbathwater.oririmod.client.render;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState;
import net.ganyusbathwater.oririmod.client.render.world.AnimeImpactState;
import net.ganyusbathwater.oririmod.client.render.world.TimestopState;
import net.ganyusbathwater.oririmod.client.screen.VisualDebugSelectionScreen;
import net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxState;
import net.ganyusbathwater.oririmod.network.packet.SyncVisualDebugPayload;
import net.ganyusbathwater.oririmod.util.SingularityTransitionTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * Client-side handler that applies {@link SyncVisualDebugPayload} broadcasts from the server
 * so all players see Visual Debug Menu toggles, White Hole transitions, and FX triggers in real time.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class VisualDebugClientSync {

    private VisualDebugClientSync() {}

    public static void applySync(SyncVisualDebugPayload payload) {
        LunarSkyboxState.setEnabled(payload.lunarSkybox());
        SkySingularityState.setFullLensing(payload.fullLensing());
        SkySingularityState.setGapProbe(payload.gapProbe());
        SkySingularityState.setTransitionSpeed(payload.transitionSpeed());
        SkySingularityState.setScrubOverrideEnabled(payload.scrubOverride());
        SkySingularityState.setScrubMorphValue(payload.scrubMorph());
        SkySingularityState.setBlockDestructionEnabled(payload.blockDestruction());

        VisualDebugSelectionScreen.applyPresetFromServer(payload.colorPresetIndex());

        BossMagicCircleClientState.setDebugPreview(
                payload.circlesPreview(),
                new Vec3(payload.circlesX(), payload.circlesY(), payload.circlesZ())
        );

        if (payload.triggerType() == SyncVisualDebugPayload.TRIGGER_SKY_B2W) {
            SkySingularityState.startSkyTransition(
                    SingularityTransitionTimeline.DIR_BLACK_TO_WHITE,
                    payload.transitionSpeed()
            );
        } else if (payload.triggerType() == SyncVisualDebugPayload.TRIGGER_SKY_W2B) {
            SkySingularityState.startSkyTransition(
                    SingularityTransitionTimeline.DIR_WHITE_TO_BLACK,
                    payload.transitionSpeed()
            );
        } else {
            // Only snap steady sky mode when not actively kicking off a transition
            if (!SkySingularityState.isTransitioning() || payload.skyHoleMode() == SkySingularityState.MODE_OFF) {
                SkySingularityState.setSkyMode(payload.skyHoleMode());
            }
        }

        if (payload.triggerType() == SyncVisualDebugPayload.TRIGGER_ANIME_IMPACT) {
            AnimeImpactState.triggerImpact(payload.triggerDurationMs());
        } else if (payload.triggerType() == SyncVisualDebugPayload.TRIGGER_TIMESTOP) {
            TimestopState.triggerTimestop(
                    payload.triggerDurationMs(),
                    new Vec3(payload.triggerX(), payload.triggerY(), payload.triggerZ())
            );
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof VisualDebugSelectionScreen screen) {
            screen.refreshButtonStates();
        }
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        LunarSkyboxState.setEnabled(false);
        SkySingularityState.cancelTransition();
        SkySingularityState.setSkyMode(SkySingularityState.MODE_OFF);
        SkySingularityState.setFullLensing(true);
        SkySingularityState.setGapProbe(false);
        SkySingularityState.setTransitionSpeed(1.0f);
        SkySingularityState.setScrubOverrideEnabled(false);
        SkySingularityState.setScrubMorphValue(0.0f);
        SkySingularityState.setBlockDestructionEnabled(true);
        VisualDebugSelectionScreen.applyPresetFromServer(0);
        BossMagicCircleClientState.setDebugPreview(false, Vec3.ZERO);
    }
}
