package com.dndmod.dndmod.client;

import java.util.Arrays;

public class ClientDeathSaveData {
    public static boolean active = false;
    public static int[] rolls = new int[0];
    public static int successes = 0;
    public static int failures = 0;

    // Tracks elapsed ticks for each of the 5 possible saving throw roll animations
    public static final int[] animationTicks = new int[5];
    // Высокоточное время старта каждого броска (мс) для плавных 60+ FPS и непрерывного покачивания после остановки
    public static final long[] rollStartMs = new long[5];
    private static long lastFrameMs = 0L;
    public static int lastSentRollCount = 0;

    static {
        Arrays.fill(animationTicks, 9999);
        Arrays.fill(rollStartMs, 0L);
    }

    /**
     * Сдвигает время старта бросков на длительность паузы в одиночной игре,
     * чтобы после выхода из меню паузы анимация продолжилась ровно с того же кадра.
     */
    public static void shiftStartTimesForPause(long nowMs, boolean paused) {
        if (lastFrameMs > 0L && paused) {
            long delta = Math.max(0L, nowMs - lastFrameMs);
            for (int i = 0; i < rollStartMs.length; i++) {
                if (rollStartMs[i] > 0L) {
                    rollStartMs[i] += delta;
                }
            }
        }
        lastFrameMs = nowMs;
    }

    public static void reset() {
        active = false;
        rolls = new int[0];
        successes = 0;
        failures = 0;
        Arrays.fill(animationTicks, 9999);
        Arrays.fill(rollStartMs, 0L);
        lastFrameMs = 0L;
        lastSentRollCount = 0;
    }
}
