package com.dndmod.dndmod.client.fp.math;

import net.minecraft.client.Minecraft;

/**
 * Стабильный FPS-независимый трекер времени для 1-го лица (Punchy! Standard).
 */
public final class DeltaTimeTracker {
    private static long lastNanoTime = -1L;
    private static float cachedDt = 1.0F / 60.0F;
    private static float elapsedSeconds = 0.0F;

    private DeltaTimeTracker() {
    }

    public static void beginFrame() {
        long now = System.nanoTime();
        if (lastNanoTime < 0L) {
            lastNanoTime = now;
            cachedDt = 1.0F / 60.0F;
            return;
        }
        float rawDt = (now - lastNanoTime) * 1.0e-9F;
        lastNanoTime = now;

        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            cachedDt = 0.0F;
            return;
        }
        cachedDt = Math.max(0.0001F, Math.min(rawDt, 0.05F));
        elapsedSeconds += cachedDt;
    }

    public static float dt() {
        return cachedDt;
    }

    public static float elapsed() {
        return elapsedSeconds;
    }

    public static void reset() {
        lastNanoTime = -1L;
        cachedDt = 1.0F / 60.0F;
        elapsedSeconds = 0.0F;
    }

    public static float damp(float current, float target, float lambda, float dt) {
        if (dt <= 0.0F) return current;
        float alpha = 1.0F - (float) Math.exp(-lambda * dt);
        return current + (target - current) * alpha;
    }
}
