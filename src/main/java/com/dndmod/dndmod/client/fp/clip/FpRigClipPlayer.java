package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.math.FpEasing;

/**
 * Проигрыватель 5-канального data-driven клипа с плавным переходом из текущей позы (startFromCurrent).
 */
public final class FpRigClipPlayer {
    private FpRigClip activeClip = null;
    private float elapsed = 0.0F;
    private boolean finished = false;

    private float blendElapsed = 0.0F;
    private float blendDuration = 0.0F;
    private final FpRigFrame blendSnapshot = new FpRigFrame();
    private final FpRigFrame rawFrame = new FpRigFrame();
    private final FpRigFrame lastEvaluated = new FpRigFrame();

    public void play(FpRigClip clip, boolean startFromCurrent) {
        if (clip == null) {
            reset();
            return;
        }
        if (startFromCurrent && clip.startFromCurrent && clip.blendInSeconds > 0.0F) {
            blendSnapshot.copyFrom(lastEvaluated);
            blendElapsed = 0.0F;
            blendDuration = clip.blendInSeconds;
        } else {
            blendElapsed = 0.0F;
            blendDuration = 0.0F;
        }
        this.activeClip = clip;
        this.elapsed = 0.0F;
        this.finished = false;
    }

    public void update(float dt) {
        if (activeClip == null || dt <= 0.0F) {
            return;
        }
        if (blendDuration > 0.0F && blendElapsed < blendDuration) {
            blendElapsed = Math.min(blendDuration, blendElapsed + dt);
        }
        if (activeClip.loop) {
            elapsed += dt;
            if (elapsed >= activeClip.duration) {
                elapsed = elapsed % activeClip.duration;
            }
        } else if (!finished) {
            elapsed += dt;
            if (elapsed >= activeClip.duration) {
                elapsed = activeClip.duration;
                finished = true;
            }
        }
    }

    public void sampleInto(FpRigFrame out) {
        if (activeClip == null) {
            out.setZero();
            out.dualHanded = false;
            out.disablePendulum = false;
            lastEvaluated.copyFrom(out);
            return;
        }
        float tNorm = Math.max(0.0F, Math.min(1.0F, elapsed / activeClip.duration));
        activeClip.sample(tNorm, rawFrame);
        if (blendDuration > 0.0F && blendElapsed < blendDuration) {
            float u = FpEasing.EASE_OUT_QUAD.eval(blendElapsed / blendDuration);
            FpRigFrame.slerpInto(blendSnapshot, rawFrame, u, out);
        } else {
            out.copyFrom(rawFrame);
        }
        lastEvaluated.copyFrom(out);
    }

    public boolean isActive() {
        return activeClip != null;
    }

    public boolean isFinished() {
        return finished;
    }

    public float getProgress() {
        if (activeClip == null) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, elapsed / activeClip.duration));
    }

    public String getActiveClipId() {
        return activeClip == null ? "" : activeClip.id;
    }

    public void reset() {
        activeClip = null;
        elapsed = 0.0F;
        finished = false;
        blendElapsed = 0.0F;
        blendDuration = 0.0F;
        blendSnapshot.setZero();
        rawFrame.setZero();
        lastEvaluated.setZero();
    }
}
