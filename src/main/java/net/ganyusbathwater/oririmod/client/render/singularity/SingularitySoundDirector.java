package net.ganyusbathwater.oririmod.client.render.singularity;

import net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState;
import net.ganyusbathwater.oririmod.client.render.world.AnimeImpactState;
import net.ganyusbathwater.oririmod.util.SingularityTransitionTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * Plays layered vanilla Minecraft sound cues, Anime Impact flash, and camera shake
 * at exact keyframes of the 8-second Black <-> White Hole transition.
 *
 * <p>When {@code worldPos} is {@code null} (Sky Mode), sounds play globally non-attenuated;
 * when non-null (Entity Mode), sounds play in 3D world space with long attenuation range.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class SingularitySoundDirector {

    private SingularitySoundDirector() {}

    /**
     * Checks keyframe crossings between {@code prevU} and {@code currU} and fires the matching
     * vanilla sounds, camera shake, and Anime Impact flash.
     */
    public static void updateCues(int direction, float prevU, float currU, @Nullable Vec3 worldPos) {
        if (direction == SingularityTransitionTimeline.DIR_NONE || currU <= prevU) {
            return;
        }

        if (direction == SingularityTransitionTimeline.DIR_BLACK_TO_WHITE) {
            // 0.0s: Deep beacon hum + first slow heartbeat
            if (crossed(prevU, currU, 0.001f)) {
                play(SoundEvents.BEACON_AMBIENT, 0.9f, 0.5f, worldPos);
                play(SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.6f, worldPos);
                BossMagicCircleClientState.triggerCameraShake(0.35f, 1200L);
            }
            // Rising heartbeat pulses during Tension (0.8s, 1.5s, 2.05s, 2.45s)
            if (crossed(prevU, currU, 0.10f)) {
                play(SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.78f, worldPos);
            }
            if (crossed(prevU, currU, 0.19f)) {
                play(SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.96f, worldPos);
                BossMagicCircleClientState.triggerCameraShake(0.55f, 900L);
            }
            if (crossed(prevU, currU, 0.26f)) {
                play(SoundEvents.WARDEN_HEARTBEAT, 1.0f, 1.18f, worldPos);
            }
            // 2.5s: Collapse begins — Warden sonic charge + beacon deactivate
            if (crossed(prevU, currU, 0.3125f)) {
                play(SoundEvents.WARDEN_SONIC_CHARGE, 1.2f, 0.7f, worldPos);
                play(SoundEvents.BEACON_DEACTIVATE, 1.0f, 0.5f, worldPos);
                BossMagicCircleClientState.triggerCameraShake(0.95f, 2200L);
            }
            // 3.8s: Portal trigger inward suction
            if (crossed(prevU, currU, 0.475f)) {
                play(SoundEvents.PORTAL_TRIGGER, 0.85f, 0.6f, worldPos);
            }
            // 5.0s: Singularity point — near silence, only faint respawn anchor deplete
            if (crossed(prevU, currU, 0.625f)) {
                play(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.45f, 0.5f, worldPos);
            }
            // 5.5s: CLIMAX — Anime Impact flash + Warden sonic boom + Trident thunder + big shake!
            if (crossed(prevU, currU, SingularityTransitionTimeline.CLIMAX_U)) {
                AnimeImpactState.triggerImpact(450L);
                BossMagicCircleClientState.triggerCameraShake(2.6f, 1400L);
                play(SoundEvents.WARDEN_SONIC_BOOM, 1.35f, 0.6f, worldPos);
                play(SoundEvents.TRIDENT_THUNDER.value(), 1.15f, 0.7f, worldPos);
            }
            // 5.75s: Layered explosion & White Hole birth
            if (crossed(prevU, currU, 0.718f)) {
                play(SoundEvents.GENERIC_EXPLODE.value(), 1.25f, 0.5f, worldPos);
                play(SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.05f, 0.6f, worldPos);
                play(SoundEvents.END_PORTAL_SPAWN, 0.85f, 0.85f, worldPos);
            }
            // 7.4s: Bright white hole ambience settles in
            if (crossed(prevU, currU, 0.925f)) {
                play(SoundEvents.BEACON_AMBIENT, 0.8f, 1.4f, worldPos);
                play(SoundEvents.CONDUIT_AMBIENT, 0.6f, 1.1f, worldPos);
            }
        } else if (direction == SingularityTransitionTimeline.DIR_WHITE_TO_BLACK) {
            // 0.0s: Instability — conduit deactivate + flutter
            if (crossed(prevU, currU, 0.001f)) {
                play(SoundEvents.CONDUIT_DEACTIVATE, 1.05f, 0.7f, worldPos);
                BossMagicCircleClientState.triggerCameraShake(0.4f, 1200L);
            }
            // 2.5s: Matter falls back in — Warden sonic charge
            if (crossed(prevU, currU, 0.3125f)) {
                play(SoundEvents.WARDEN_SONIC_CHARGE, 1.15f, 0.65f, worldPos);
                play(SoundEvents.BEACON_DEACTIVATE, 0.95f, 0.55f, worldPos);
                BossMagicCircleClientState.triggerCameraShake(0.85f, 2000L);
            }
            // 5.5s: Horizon snaps shut!
            if (crossed(prevU, currU, SingularityTransitionTimeline.CLIMAX_U)) {
                BossMagicCircleClientState.triggerCameraShake(1.8f, 1000L);
                play(SoundEvents.END_PORTAL_SPAWN, 1.0f, 0.5f, worldPos);
                play(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.1f, 0.5f, worldPos);
            }
            // 7.2s: Deep black hole hum returns
            if (crossed(prevU, currU, 0.90f)) {
                play(SoundEvents.BEACON_AMBIENT, 0.85f, 0.5f, worldPos);
            }
        }
    }

    private static boolean crossed(float prevU, float currU, float targetU) {
        return prevU < targetU && currU >= targetU;
    }

    private static void play(SoundEvent sound, float volume, float pitch, @Nullable Vec3 worldPos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (worldPos == null) {
            // Sky Mode: global non-attenuated sound
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
        } else {
            // Entity Mode: 3D positioned sound with large range
            mc.level.playLocalSound(
                    worldPos.x, worldPos.y, worldPos.z,
                    sound, SoundSource.HOSTILE,
                    volume * 3.0f, pitch, false
            );
        }
    }
}
