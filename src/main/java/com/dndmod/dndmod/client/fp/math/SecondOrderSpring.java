package com.dndmod.dndmod.client.fp.math;

/**
 * Демпфированная пружина 2-го порядка с автоматическим sub-stepping
 * для 100% стабильности при любом FPS.
 */
public final class SecondOrderSpring {
    private static final float PI = (float) Math.PI;
    private static final float MAX_SUBSTEP = 1.0F / 120.0F;

    private float xp;
    private float y;
    private float yd;

    private float k1;
    private float k2;
    private float k3;

    public SecondOrderSpring(float f, float zeta, float r, float initialValue) {
        reconfigure(f, zeta, r);
        reset(initialValue);
    }

    public void reconfigure(float f, float zeta, float r) {
        float safeF = Math.max(0.2F, f);
        float safeZeta = Math.max(0.05F, zeta);
        float omega = 2.0F * PI * safeF;
        this.k1 = safeZeta / (PI * safeF);
        this.k2 = 1.0F / (omega * omega);
        this.k3 = (r * safeZeta) / omega;
    }

    public void reset(float value) {
        this.xp = value;
        this.y = value;
        this.yd = 0.0F;
    }

    public void addImpulse(float velocityImpulse) {
        this.yd += velocityImpulse;
    }

    public float update(float dt, float targetX) {
        if (dt <= 0.0F) return y;
        float xd = (targetX - xp) / dt;
        xp = targetX;

        int steps = Math.max(1, (int) Math.ceil(dt / MAX_SUBSTEP));
        float h = dt / steps;
        float k2Stable = Math.max(k2, Math.max(h * h * 0.5F + h * k1 * 0.5F, h * k1));

        for (int i = 0; i < steps; i++) {
            y += h * yd;
            yd += h * (targetX + k3 * xd - y - k1 * yd) / k2Stable;
        }
        return y;
    }

    public float value() {
        return y;
    }

    public float velocity() {
        return yd;
    }
}
