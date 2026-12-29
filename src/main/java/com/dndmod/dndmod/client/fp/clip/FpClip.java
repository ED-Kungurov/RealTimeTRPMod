package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.FpPose;

import java.util.List;

/**
 * Ключевой клип действия от первого лица (замах -> взрывной удар -> апекс -> перелёт -> возврат).
 */
public final class FpClip {
    public record Keyframe(float t, FpPose pose, FpEasing easing) {
    }

    public final String id;
    public final float duration;
    public final float apexTimeNorm;
    public final float kickPitchDeg;
    public final float kickYawDeg;
    public final float kickRollDeg;
    public final float hitstopSeconds;
    public final boolean holdSneakGrip;
    private final List<Keyframe> frames;

    public FpClip(
            String id,
            float duration,
            float apexTimeNorm,
            float kickPitchDeg,
            float kickYawDeg,
            float kickRollDeg,
            float hitstopSeconds,
            boolean holdSneakGrip,
            List<Keyframe> frames) {
        this.id = id;
        this.duration = Math.max(0.05F, duration);
        this.apexTimeNorm = apexTimeNorm;
        this.kickPitchDeg = kickPitchDeg;
        this.kickYawDeg = kickYawDeg;
        this.kickRollDeg = kickRollDeg;
        this.hitstopSeconds = Math.max(0.0F, hitstopSeconds);
        this.holdSneakGrip = holdSneakGrip;
        this.frames = frames;
    }

    public void sample(float tNorm, FpPose out) {
        if (frames.isEmpty()) {
            out.setZero();
            return;
        }
        float t = Math.max(0.0F, Math.min(1.0F, tNorm));
        if (t <= frames.get(0).t) {
            FpPose.lerpInto(frames.get(0).pose, frames.get(0).pose, 0.0F, out);
            return;
        }
        for (int i = 0; i < frames.size() - 1; i++) {
            Keyframe a = frames.get(i);
            Keyframe b = frames.get(i + 1);
            if (t <= b.t) {
                float span = Math.max(0.0001F, b.t - a.t);
                float u = b.easing.eval((t - a.t) / span);
                FpPose.lerpInto(a.pose, b.pose, u, out);
                return;
            }
        }
        FpPose last = frames.get(frames.size() - 1).pose;
        FpPose.lerpInto(last, last, 0.0F, out);
    }
}
