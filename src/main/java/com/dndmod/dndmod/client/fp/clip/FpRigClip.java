package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.FpPose;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;

/**
 * Пятиканальный data-driven клип Punchy! v2 с поддержкой SLERP, catmullrom,
 * startFromCurrent, dual_handed и таймлайн-событий sound_effects.
 */
public final class FpRigClip {
    public record Keyframe(
            float t,
            FpEasing easing,
            FpPose armPose,
            FpPose itemGripPose,
            FpPose offArmPose,
            FpPose offItemGripPose,
            FpPose cameraPose) {
    }

    public record SoundTrigger(float timeSec, ResourceLocation soundId, float volume, float pitch) {
    }

    public final String id;
    public final float duration;
    public final boolean loop;
    public final boolean dualHanded;
    public final boolean startFromCurrent;
    public final boolean disablePendulum;
    public final float blendInSeconds;
    public final float apexTimeNorm;
    public final float hitstopSeconds;
    public final float kickPitchDeg;
    public final float kickYawDeg;
    public final float kickRollDeg;
    public final String lerpMode;
    public final List<Keyframe> frames;
    public final List<SoundTrigger> soundEffects;

    public FpRigClip(
            String id,
            float duration,
            boolean loop,
            boolean dualHanded,
            boolean startFromCurrent,
            boolean disablePendulum,
            float blendInSeconds,
            float apexTimeNorm,
            float hitstopSeconds,
            float kickPitchDeg,
            float kickYawDeg,
            float kickRollDeg,
            String lerpMode,
            List<Keyframe> frames,
            List<SoundTrigger> soundEffects) {
        this.id = id;
        this.duration = Math.max(0.05F, duration);
        this.loop = loop;
        this.dualHanded = dualHanded;
        this.startFromCurrent = startFromCurrent;
        this.disablePendulum = disablePendulum;
        this.blendInSeconds = Math.max(0.0F, blendInSeconds);
        this.apexTimeNorm = Math.max(0.0F, Math.min(1.0F, apexTimeNorm));
        this.hitstopSeconds = Math.max(0.0F, hitstopSeconds);
        this.kickPitchDeg = kickPitchDeg;
        this.kickYawDeg = kickYawDeg;
        this.kickRollDeg = kickRollDeg;
        this.lerpMode = (lerpMode == null || lerpMode.isBlank()) ? "slerp" : lerpMode.trim().toLowerCase(Locale.ROOT);
        this.frames = frames;
        this.soundEffects = soundEffects == null ? List.of() : soundEffects;
    }

    public void sample(float tNorm, FpRigFrame out) {
        out.dualHanded = this.dualHanded;
        out.startFromCurrent = this.startFromCurrent;
        out.disablePendulum = this.disablePendulum;
        out.blendInSeconds = this.blendInSeconds;

        if (frames.isEmpty()) {
            out.setZero();
            out.dualHanded = this.dualHanded;
            out.startFromCurrent = this.startFromCurrent;
            out.disablePendulum = this.disablePendulum;
            out.blendInSeconds = this.blendInSeconds;
            return;
        }

        float t = Math.max(0.0F, Math.min(1.0F, tNorm));
        if (t <= frames.get(0).t) {
            copyFrame(frames.get(0), out);
            return;
        }
        int lastIdx = frames.size() - 1;
        for (int i = 0; i < lastIdx; i++) {
            Keyframe a = frames.get(i);
            Keyframe b = frames.get(i + 1);
            if (t <= b.t) {
                float span = Math.max(0.0001F, b.t - a.t);
                float u = b.easing.eval((t - a.t) / span);
                if ("linear".equals(lerpMode)) {
                    FpPose.lerpInto(a.armPose, b.armPose, u, out.mainArm);
                    FpPose.lerpInto(a.itemGripPose, b.itemGripPose, u, out.mainItemGrip);
                    FpPose.lerpInto(a.offArmPose, b.offArmPose, u, out.offArm);
                    FpPose.lerpInto(a.offItemGripPose, b.offItemGripPose, u, out.offItemGrip);
                    FpPose.lerpInto(a.cameraPose, b.cameraPose, u, out.camera);
                } else if ("catmullrom".equals(lerpMode)) {
                    Keyframe p0 = frames.get(Math.max(0, i - 1));
                    Keyframe p3 = frames.get(Math.min(lastIdx, i + 2));
                    sampleCatmullSlerp(p0.armPose, a.armPose, b.armPose, p3.armPose, u, out.mainArm);
                    sampleCatmullSlerp(p0.itemGripPose, a.itemGripPose, b.itemGripPose, p3.itemGripPose, u, out.mainItemGrip);
                    sampleCatmullSlerp(p0.offArmPose, a.offArmPose, b.offArmPose, p3.offArmPose, u, out.offArm);
                    sampleCatmullSlerp(p0.offItemGripPose, a.offItemGripPose, b.offItemGripPose, p3.offItemGripPose, u, out.offItemGrip);
                    sampleCatmullSlerp(p0.cameraPose, a.cameraPose, b.cameraPose, p3.cameraPose, u, out.camera);
                } else {
                    FpPose.slerpInto(a.armPose, b.armPose, u, out.mainArm);
                    FpPose.slerpInto(a.itemGripPose, b.itemGripPose, u, out.mainItemGrip);
                    FpPose.slerpInto(a.offArmPose, b.offArmPose, u, out.offArm);
                    FpPose.slerpInto(a.offItemGripPose, b.offItemGripPose, u, out.offItemGrip);
                    FpPose.slerpInto(a.cameraPose, b.cameraPose, u, out.camera);
                }
                return;
            }
        }
        copyFrame(frames.get(lastIdx), out);
    }

    private static void sampleCatmullSlerp(FpPose p0, FpPose a, FpPose b, FpPose p3, float u, FpPose out) {
        FpPose.slerpInto(a, b, u, out);
        out.tx = FpEasing.catmullRom(p0.tx, a.tx, b.tx, p3.tx, u);
        out.ty = FpEasing.catmullRom(p0.ty, a.ty, b.ty, p3.ty, u);
        out.tz = FpEasing.catmullRom(p0.tz, a.tz, b.tz, p3.tz, u);
    }

    private static void copyFrame(Keyframe kf, FpRigFrame out) {
        out.mainArm.copyFrom(kf.armPose);
        out.mainItemGrip.copyFrom(kf.itemGripPose);
        out.offArm.copyFrom(kf.offArmPose);
        out.offItemGrip.copyFrom(kf.offItemGripPose);
        out.camera.copyFrom(kf.cameraPose);
    }
}
