package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.FpPose;

import java.util.List;

/**
 * Data-driven 5-канальный клип (загружается из assets/<ns>/fp_animations/*.json через FpClipLoader).
 * Поддерживает SLERP для вращений, catmullrom / lerp для позиций и метаданные dual_handed / pendulum.
 */
public final class FpRigClip {
    public record Keyframe(
            float t,
            FpEasing easing,
            FpPose armPose,
            FpPose itemGripPose,
            FpPose offArmPose,
            FpPose cameraPose) {
    }

    public final String id;
    public final float duration;
    public final boolean loop;
    public final boolean dualHanded;
    public final boolean startFromCurrent;
    public final boolean disablePendulum;
    public final float blendInSeconds;
    public final String lerpMode;
    public final FpPose basePose;
    private final List<Keyframe> frames;

    public FpRigClip(
            String id,
            float duration,
            boolean loop,
            boolean dualHanded,
            boolean startFromCurrent,
            boolean disablePendulum,
            float blendInSeconds,
            String lerpMode,
            FpPose basePose,
            List<Keyframe> frames) {
        this.id = id;
        this.duration = Math.max(0.05F, duration);
        this.loop = loop;
        this.dualHanded = dualHanded;
        this.startFromCurrent = startFromCurrent;
        this.disablePendulum = disablePendulum;
        this.blendInSeconds = Math.max(0.0F, blendInSeconds);
        this.lerpMode = (lerpMode == null || lerpMode.isEmpty()) ? "slerp" : lerpMode.toLowerCase(java.util.Locale.ROOT);
        this.basePose = (basePose == null) ? new FpPose() : basePose.copy();
        this.frames = frames;
    }

    public void sample(float tNorm, FpRigFrame out) {
        out.dualHanded = this.dualHanded;
        out.startFromCurrent = this.startFromCurrent;
        out.disablePendulum = this.disablePendulum;
        out.blendInSeconds = this.blendInSeconds;
        out.offItemGrip.setZero();

        if (frames == null || frames.isEmpty()) {
            out.setZero();
            return;
        }
        float t = Math.max(0.0F, Math.min(1.0F, tNorm));
        if (t <= frames.get(0).t || frames.size() == 1) {
            copyFrame(frames.get(0), out);
            return;
        }
        int lastIdx = frames.size() - 1;
        if (t >= frames.get(lastIdx).t) {
            copyFrame(frames.get(lastIdx), out);
            return;
        }

        for (int i = 0; i < lastIdx; i++) {
            Keyframe a = frames.get(i);
            Keyframe b = frames.get(i + 1);
            if (t <= b.t) {
                float span = Math.max(0.0001F, b.t - a.t);
                float e = b.easing.eval((t - a.t) / span);
                Keyframe prev = frames.get(Math.max(0, i - 1));
                Keyframe next = frames.get(Math.min(lastIdx, i + 2));

                interpChannel(prev.armPose, a.armPose, b.armPose, next.armPose, e, lerpMode, out.mainArm);
                interpChannel(prev.itemGripPose, a.itemGripPose, b.itemGripPose, next.itemGripPose, e, lerpMode, out.mainItemGrip);
                interpChannel(prev.offArmPose, a.offArmPose, b.offArmPose, next.offArmPose, e, lerpMode, out.offArm);
                // Кость camera — малые углы, достаточно гладкого lerp
                FpPose.lerpInto(a.cameraPose, b.cameraPose, e, out.camera);
                return;
            }
        }
        copyFrame(frames.get(lastIdx), out);
    }

    private static void copyFrame(Keyframe kf, FpRigFrame out) {
        out.mainArm.copyFrom(kf.armPose);
        out.mainItemGrip.copyFrom(kf.itemGripPose);
        out.offArm.copyFrom(kf.offArmPose);
        out.camera.copyFrom(kf.cameraPose);
    }

    private static void interpChannel(FpPose pm, FpPose p0, FpPose p1, FpPose pn, float e, String mode, FpPose out) {
        if ("euler".equals(mode)) {
            FpPose.lerpInto(p0, p1, e, out);
            return;
        }
        FpPose.slerpInto(p0, p1, e, out);
        if ("catmullrom".equals(mode)) {
            out.tx = FpEasing.catmullRom(pm.tx, p0.tx, p1.tx, pn.tx, e);
            out.ty = FpEasing.catmullRom(pm.ty, p0.ty, p1.ty, pn.ty, e);
            out.tz = FpEasing.catmullRom(pm.tz, p0.tz, p1.tz, pn.tz, e);
        }
    }
}
