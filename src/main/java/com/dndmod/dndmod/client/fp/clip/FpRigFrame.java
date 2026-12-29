package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.math.FpPose;

/**
 * Пятиканальный кадр рига Punchy! v2:
 * camera -> mainArm / offArm -> mainItemGrip / offItemGrip.
 */
public final class FpRigFrame {
    public final FpPose camera = new FpPose();
    public final FpPose mainArm = new FpPose();
    public final FpPose mainItemGrip = new FpPose();
    public final FpPose offArm = new FpPose();
    public final FpPose offItemGrip = new FpPose();

    public boolean dualHanded = false;
    public boolean startFromCurrent = true;
    public boolean disablePendulum = false;
    public float blendInSeconds = 0.06F;

    public FpRigFrame setZero() {
        camera.setZero();
        mainArm.setZero();
        mainItemGrip.setZero();
        offArm.setZero();
        offItemGrip.setZero();
        dualHanded = false;
        startFromCurrent = true;
        disablePendulum = false;
        blendInSeconds = 0.06F;
        return this;
    }

    public FpRigFrame copyFrom(FpRigFrame o) {
        camera.copyFrom(o.camera);
        mainArm.copyFrom(o.mainArm);
        mainItemGrip.copyFrom(o.mainItemGrip);
        offArm.copyFrom(o.offArm);
        offItemGrip.copyFrom(o.offItemGrip);
        dualHanded = o.dualHanded;
        startFromCurrent = o.startFromCurrent;
        disablePendulum = o.disablePendulum;
        blendInSeconds = o.blendInSeconds;
        return this;
    }

    public static void slerpInto(FpRigFrame a, FpRigFrame b, float t, FpRigFrame out) {
        FpPose.slerpInto(a.camera, b.camera, t, out.camera);
        FpPose.slerpInto(a.mainArm, b.mainArm, t, out.mainArm);
        FpPose.slerpInto(a.mainItemGrip, b.mainItemGrip, t, out.mainItemGrip);
        FpPose.slerpInto(a.offArm, b.offArm, t, out.offArm);
        FpPose.slerpInto(a.offItemGrip, b.offItemGrip, t, out.offItemGrip);
        out.dualHanded = b.dualHanded;
        out.startFromCurrent = b.startFromCurrent;
        out.disablePendulum = b.disablePendulum;
        out.blendInSeconds = b.blendInSeconds;
    }
}
