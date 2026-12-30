package com.dndmod.dndmod.client;

import java.util.Arrays;

public class ClientDeathSaveData {
    // Единый источник правды для таймингов спасбросков от смерти под 3D-кубы (720 мс посадка + ~1.0 с чтение результата)
    public static final int ROLL_INTERVAL_TICKS = 34;
    public static final long REVEAL_MS = 660L;

    public static boolean active = false;
    public static int[] rolls = new int[0];
    public static int successes = 0;
    public static int failures = 0;

    // Отслеживание эффектов близости к смерти при раскрытии провальных бросков
    public static int revealedFailures = 0;
    public static long failImpactMs = 0L;
    public static int failImpactSeverity = 0;
    public static long lastHeartbeatMs = 0L;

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
            if (failImpactMs > 0L) {
                failImpactMs += delta;
            }
            if (lastHeartbeatMs > 0L) {
                lastHeartbeatMs += delta;
            }
        }
        lastFrameMs = nowMs;
    }

    public static void reset() {
        active = false;
        rolls = new int[0];
        successes = 0;
        failures = 0;
        revealedFailures = 0;
        failImpactMs = 0L;
        failImpactSeverity = 0;
        lastHeartbeatMs = 0L;
        Arrays.fill(animationTicks, 9999);
        Arrays.fill(rollStartMs, 0L);
        lastFrameMs = 0L;
        lastSentRollCount = 0;
    }
}
