package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.FpCameraFeedbackHandler;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Проигрыватель 5-канального клипа Punchy! v2 с плавным входом startFromCurrent,
 * hitstop, зацикливанием, триггером camera_kick и таймлайн-событиями sound_effects.
 */
public final class FpRigClipPlayer {
    private FpRigClip activeClip = null;
    private float elapsed = 0.0F;
    private float prevElapsed = -0.001F;
    private float hitstopRemaining = 0.0F;
    private boolean apexFired = false;
    private boolean finished = false;
    private float sideSign = 1.0F;

    private final FpRigFrame blendSnapshot = new FpRigFrame();
    private final FpRigFrame rawScratch = new FpRigFrame();
    private final FpRigFrame lastEvaluated = new FpRigFrame();
    private float blendElapsed = 0.0F;
    private float blendDuration = 0.0F;

    public void play(FpRigClip clip, float sideSign, LocalPlayer player) {
        if (clip == null) {
            reset();
            return;
        }
        if (clip.startFromCurrent) {
            this.blendSnapshot.copyFrom(this.lastEvaluated);
            this.blendElapsed = 0.0F;
            this.blendDuration = clip.blendInSeconds;
        } else {
            this.blendElapsed = 0.0F;
            this.blendDuration = 0.0F;
        }
        this.activeClip = clip;
        this.sideSign = sideSign;
        this.elapsed = 0.0F;
        this.prevElapsed = -0.001F;
        this.hitstopRemaining = 0.0F;
        this.apexFired = false;
        this.finished = false;

        // Звуки на t == 0.0 проигрываются немедленно, даже если идёт плавный blend-in
        fireSoundEvents(-0.001F, 0.0F, player);
    }

    public boolean isActive() {
        return activeClip != null;
    }

    public boolean isFinished() {
        return finished;
    }

    public String getActiveClipId() {
        return activeClip != null ? activeClip.id : "";
    }

    public void update(float dt, LocalPlayer player) {
        if (activeClip == null || dt <= 0.0F) {
            return;
        }

        if (blendDuration > 0.0F && blendElapsed < blendDuration) {
            blendElapsed = Math.min(blendDuration, blendElapsed + dt);
        }

        float step = dt;
        if (hitstopRemaining > 0.0F) {
            hitstopRemaining = Math.max(0.0F, hitstopRemaining - dt);
            step = dt * 0.15F;
        }

        float nextElapsed = elapsed + step;
        if (activeClip.loop) {
            if (nextElapsed >= activeClip.duration) {
                fireSoundEvents(prevElapsed, activeClip.duration, player);
                float wrapped = nextElapsed % activeClip.duration;
                prevElapsed = -0.001F;
                elapsed = wrapped;
                apexFired = false;
                fireSoundEvents(-0.001F, wrapped, player);
            } else {
                prevElapsed = elapsed;
                elapsed = nextElapsed;
                fireSoundEvents(prevElapsed, elapsed, player);
            }
            checkApexKick();
        } else {
            prevElapsed = elapsed;
            elapsed = Math.min(activeClip.duration, nextElapsed);
            fireSoundEvents(prevElapsed, elapsed, player);
            checkApexKick();
            if (elapsed >= activeClip.duration) {
                finished = true;
            }
        }
    }

    private void checkApexKick() {
        if (activeClip == null || apexFired) {
            return;
        }
        float tNorm = elapsed / activeClip.duration;
        if (tNorm >= activeClip.apexTimeNorm) {
            apexFired = true;
            hitstopRemaining = activeClip.hitstopSeconds;
            if (activeClip.kickPitchDeg != 0.0F || activeClip.kickYawDeg != 0.0F || activeClip.kickRollDeg != 0.0F) {
                FpCameraFeedbackHandler.addKick(
                        activeClip.kickPitchDeg,
                        activeClip.kickYawDeg * sideSign,
                        activeClip.kickRollDeg * sideSign
                );
            }
        }
    }

    private void fireSoundEvents(float fromSec, float toSec, LocalPlayer player) {
        if (activeClip == null || player == null || activeClip.soundEffects.isEmpty()) {
            return;
        }
        for (FpRigClip.SoundTrigger ev : activeClip.soundEffects) {
            if (ev.timeSec() > fromSec && ev.timeSec() <= toSec) {
                BuiltInRegistries.SOUND_EVENT.getOptional(ev.soundId())
                        .ifPresent(sound -> player.playSound(sound, ev.volume(), ev.pitch()));
            }
        }
    }

    public void sampleInto(FpRigFrame out) {
        if (activeClip == null) {
            out.setZero();
            lastEvaluated.setZero();
            return;
        }
        float tNorm = Math.max(0.0F, Math.min(1.0F, elapsed / activeClip.duration));
        activeClip.sample(tNorm, rawScratch);

        if (blendDuration > 0.0001F && blendElapsed < blendDuration) {
            float alpha = FpEasing.EASE_OUT_QUAD.eval(blendElapsed / blendDuration);
            FpRigFrame.slerpInto(blendSnapshot, rawScratch, alpha, out);
        } else {
            out.copyFrom(rawScratch);
        }
        lastEvaluated.copyFrom(out);
    }

    public void clearActive() {
        activeClip = null;
        elapsed = 0.0F;
        prevElapsed = -0.001F;
        hitstopRemaining = 0.0F;
        apexFired = false;
        finished = false;
    }

    public void reset() {
        clearActive();
        blendSnapshot.setZero();
        rawScratch.setZero();
        lastEvaluated.setZero();
        blendElapsed = 0.0F;
        blendDuration = 0.0F;
    }
}
