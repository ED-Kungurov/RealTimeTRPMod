package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.FpCameraFeedbackHandler;
import com.dndmod.dndmod.client.fp.math.FpPose;

/**
 * Проигрыватель активного клипа одной руки (триггер camera kick в точке апекса, hitstop, микро-вариация).
 */
public final class FpClipPlayer {
    private FpClip activeClip = null;
    private float elapsed = 0.0F;
    private float hitstopRemaining = 0.0F;
    private boolean apexFired = false;
    private float angleJitterDeg = 0.0F;
    private float sideSign = 1.0F;

    public void play(FpClip clip, float sideSign, float angleJitterDeg) {
        this.activeClip = clip;
        this.elapsed = 0.0F;
        this.hitstopRemaining = 0.0F;
        this.apexFired = false;
        this.sideSign = sideSign;
        this.angleJitterDeg = angleJitterDeg;
    }

    public boolean isActive() {
        return activeClip != null;
    }

    public boolean isHoldingSneakGrip() {
        return activeClip != null && activeClip.holdSneakGrip;
    }

    public void update(float dt) {
        if (activeClip == null || dt <= 0.0F) {
            return;
        }
        if (hitstopRemaining > 0.0F) {
            hitstopRemaining = Math.max(0.0F, hitstopRemaining - dt);
            elapsed += dt * 0.15F;
        } else {
            elapsed += dt;
        }

        float tNorm = elapsed / activeClip.duration;
        if (!apexFired && tNorm >= activeClip.apexTimeNorm) {
            apexFired = true;
            hitstopRemaining = activeClip.hitstopSeconds;
            FpCameraFeedbackHandler.addKick(
                    activeClip.kickPitchDeg,
                    activeClip.kickYawDeg * sideSign,
                    activeClip.kickRollDeg * sideSign
            );
        }

        if (tNorm >= 1.0F) {
            activeClip = null;
            elapsed = 0.0F;
            hitstopRemaining = 0.0F;
            apexFired = false;
        }
    }

    public void sampleInto(FpPose out) {
        if (activeClip == null) {
            out.setZero();
            return;
        }
        float tNorm = Math.max(0.0F, Math.min(1.0F, elapsed / activeClip.duration));
        activeClip.sample(tNorm, out);
        // Микро-вариация угла ±3°, чтобы удары никогда не выглядели как «робо-повтор»
        float envelope = (float) Math.sin(tNorm * Math.PI);
        out.rz += angleJitterDeg * envelope;
    }

    public void reset() {
        activeClip = null;
        elapsed = 0.0F;
        hitstopRemaining = 0.0F;
        apexFired = false;
        angleJitterDeg = 0.0F;
    }
}
