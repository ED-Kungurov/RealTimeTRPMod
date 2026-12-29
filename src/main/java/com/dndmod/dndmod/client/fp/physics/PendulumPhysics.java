package com.dndmod.dndmod.client.fp.physics;

import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.FpPose;
import net.minecraft.util.Mth;

/**
 * Затухающий физический маятник (Item Physics, Punchy! Standard v2).
 * Для лютни используется в режиме покоя (корпус плавно покачивается на грифе,
 * пока игрок ходит или поворачивает камеру), а во время игры мягко подавляется.
 */
public final class PendulumPhysics {

    public enum Mode {
        NONE,
        FULL_PENDULUM,
        FORWARD_PENDULUM
    }

    private static final float MAX_SUBSTEP = 1.0F / 120.0F;

    private final Mode mode;
    private final float limitUpDeg;
    private final float limitDownDeg;
    private final float limitSideDeg;
    private final float force;
    private final float speed;
    private final float cameraSens;
    private final float motionSens;
    private final float gravity;

    private float angleX = 0.0F; // pitch (°)
    private float velX = 0.0F;
    private float angleZ = 0.0F; // roll (°)
    private float velZ = 0.0F;

    public PendulumPhysics(
            Mode mode,
            float limitUpDeg,
            float limitDownDeg,
            float limitSideDeg,
            float force,
            float speed,
            float cameraSens,
            float motionSens,
            float gravity) {
        this.mode = mode;
        this.limitUpDeg = Math.abs(limitUpDeg);
        this.limitDownDeg = Math.abs(limitDownDeg);
        this.limitSideDeg = Math.abs(limitSideDeg);
        this.force = force;
        this.speed = speed;
        this.cameraSens = cameraSens;
        this.motionSens = motionSens;
        this.gravity = gravity;
    }

    public void update(float dt, float yawVel, float pitchVel, float horizSpeed, float verticalVel, boolean suppressed) {
        if (mode == Mode.NONE || dt <= 0.0F) {
            return;
        }
        if (suppressed) {
            angleX = DeltaTimeTracker.damp(angleX, 0.0F, 10.0F, dt);
            angleZ = DeltaTimeTracker.damp(angleZ, 0.0F, 10.0F, dt);
            velX = DeltaTimeTracker.damp(velX, 0.0F, 12.0F, dt);
            velZ = DeltaTimeTracker.damp(velZ, 0.0F, 12.0F, dt);
            return;
        }

        float stiffness = 28.0F * Math.max(0.2F, speed) * Math.max(0.2F, gravity);
        float damping = 5.4F * Math.max(0.2F, force);

        int steps = Math.max(1, (int) Math.ceil(dt / MAX_SUBSTEP));
        float h = dt / steps;

        float driveX = Mth.clamp(-pitchVel * cameraSens - verticalVel * motionSens, -45.0F, 45.0F);
        float driveZ = (mode == Mode.FULL_PENDULUM)
                ? Mth.clamp(yawVel * cameraSens + horizSpeed * motionSens * 0.35F, -45.0F, 45.0F)
                : 0.0F;

        for (int i = 0; i < steps; i++) {
            float accX = -stiffness * angleX - damping * velX + driveX * 6.0F;
            velX += accX * h;
            angleX += velX * h;

            if (angleX > limitDownDeg) {
                angleX = limitDownDeg;
                velX = Math.min(0.0F, -velX * 0.25F);
            } else if (angleX < -limitUpDeg) {
                angleX = -limitUpDeg;
                velX = Math.max(0.0F, -velX * 0.25F);
            }

            if (mode == Mode.FULL_PENDULUM) {
                float accZ = -stiffness * angleZ - damping * velZ + driveZ * 5.0F;
                velZ += accZ * h;
                angleZ += velZ * h;
                if (angleZ > limitSideDeg) {
                    angleZ = limitSideDeg;
                    velZ = Math.min(0.0F, -velZ * 0.25F);
                } else if (angleZ < -limitSideDeg) {
                    angleZ = -limitSideDeg;
                    velZ = Math.max(0.0F, -velZ * 0.25F);
                }
            }
        }
    }

    public void addImpulse(float pitchImpDegPerSec, float rollImpDegPerSec) {
        if (mode == Mode.NONE) {
            return;
        }
        velX += pitchImpDegPerSec;
        if (mode == Mode.FULL_PENDULUM) {
            velZ += rollImpDegPerSec;
        }
    }

    public float pitchDeg() {
        return angleX;
    }

    public float rollDeg() {
        return angleZ;
    }

    public void applyTo(FpPose target) {
        target.rx += angleX;
        target.rz += angleZ;
    }

    public void reset() {
        angleX = 0.0F;
        velX = 0.0F;
        angleZ = 0.0F;
        velZ = 0.0F;
    }
}
