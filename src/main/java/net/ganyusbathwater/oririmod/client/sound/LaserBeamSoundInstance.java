package net.ganyusbathwater.oririmod.client.sound;

import net.ganyusbathwater.oririmod.entity.LaserBeamEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public class LaserBeamSoundInstance extends AbstractTickableSoundInstance {
    private final LaserBeamEntity beam;
    private int lifeTime = 0;

    public LaserBeamSoundInstance(LaserBeamEntity beam) {
        super(SoundEvents.GUARDIAN_ATTACK, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
        this.beam = beam;
        this.looping = true;
        this.delay = 0;
        this.volume = 1.8f;
        this.pitch = 0.72f; // Deep, crackling continuous laser beam (loops seamlessly in OpenAL)
        updatePositionToClosestPoint();
    }

    public static void play(LaserBeamEntity beam) {
        var mc = Minecraft.getInstance();
        var sm = mc.getSoundManager();
        int duration = beam.getDurationTicks();

        // Sudden violent slam on ignition for all beams (especially punchy on short beams like Pandemonius)
        if (mc.level != null && !beam.isCoreHidden()) {
            var start = beam.getBeamStart();
            mc.level.playLocalSound(start.x, start.y, start.z,
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE,
                    duration <= 30 ? 1.5f : 1.8f,
                    duration <= 30 ? 1.15f : 0.75f,
                    false);
            if (duration <= 30) {
                mc.level.playLocalSound(start.x, start.y, start.z,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE,
                        1.1f, 0.75f, false);
            }
        }

        if (duration > 20) {
            sm.play(new LaserBeamSoundInstance(beam));
        }
    }

    @Override
    public void tick() {
        this.lifeTime++;

        if (this.beam.isRemoved()) {
            this.stop();
            return;
        }

        int duration = this.beam.getDurationTicks();
        int localAge = this.beam.getAgeTicks() - this.beam.getChargeTicks();

        // Keep full volume all the way through the active beam; fade only in the final 10 ticks
        float maxVolume = 1.8f;
        float fadeOutTicks = Math.min(10.0f, Math.max(4.0f, duration * 0.25f));
        if (localAge >= duration) {
            this.stop();
            return;
        } else if (localAge >= duration - fadeOutTicks) {
            float remaining = duration - localAge;
            this.volume = Math.max(0.01f, maxVolume * (remaining / fadeOutTicks));
        } else {
            this.volume = maxVolume;
        }

        updatePositionToClosestPoint();
    }

    private void updatePositionToClosestPoint() {
        var mc = Minecraft.getInstance();
        var start = this.beam.getBeamStart();
        var end = this.beam.getBeamEnd();
        if (mc.player != null && start.distanceToSqr(end) > 1e-4) {
            var p = mc.player.getEyePosition();
            var seg = end.subtract(start);
            double lenSq = seg.lengthSqr();
            double t = Math.max(0.0, Math.min(1.0, p.subtract(start).dot(seg) / lenSq));
            var closest = start.add(seg.scale(t));
            this.x = closest.x;
            this.y = closest.y;
            this.z = closest.z;
        } else {
            this.x = this.beam.getX();
            this.y = this.beam.getY();
            this.z = this.beam.getZ();
        }
    }
}
