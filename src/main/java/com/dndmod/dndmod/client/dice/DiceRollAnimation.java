package com.dndmod.dndmod.client.dice;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Расчёт позы 3D-куба:
 * - Roll-анимация: кривая затухающей пружины (импульсный вход в невесомости, лёгкий тактильный
 *   перелёт/отдача и масштабный поп), которая плавно и без рывка выходит на строго
 *   перпендикулярную грань с масштабом 1.0 и спокойным вертикальным парением.
 * - Idle-анимация (для комбат-лога и готового пула характеристик): строго перпендикулярная
 *   грань с мягким покачиванием вверх-вниз.
 */
public final class DiceRollAnimation {
    public static final long SETTLE_MS = 720L;
    public static final long CREATION_SETTLE_MS = 1650L;

    public record Pose(Quaternionf rotation, float offsetX, float offsetY, float scale, float settleProgress) {
    }

    private DiceRollAnimation() {
    }

    public static Pose computeRollPose(DieType type, int faceValue, long elapsedMs, float radius, int seed) {
        return computeRollPose(type, faceValue, elapsedMs, SETTLE_MS, radius, seed);
    }

    public static Pose computeRollPose(DieType type, int faceValue, long elapsedMs, long settleMs, float radius, int seed) {
        int clampedVal = type.clampValue(faceValue);
        Quaternionf target = PolyhedralDiceMesh.get(type).getTargetRotationForFace(clampedVal);

        long safeSettle = Math.max(100L, settleMs);
        long safeElapsed = Math.max(0L, elapsedMs);
        float t = Math.min(1.0f, safeElapsed / (float) safeSettle);
        float rem = 1.0f - t;
        float tail = rem * rem;
        float tailCube = 1.0f - t * t * t;

        // Детерминированная наклонная ось доворота на основе seed
        float a1 = hashUnit(seed * 31 + 7) * 2.0f - 1.0f;
        float a2 = hashUnit(seed * 53 + 13) * 2.0f - 1.0f;
        float a3 = (hashUnit(seed * 97 + 19) * 2.0f - 1.0f) * 0.55f;
        Vector3f axis = new Vector3f(
                Math.abs(a1) < 0.25f ? 0.68f : a1,
                Math.abs(a2) < 0.25f ? 0.56f : a2,
                a3
        ).normalize();

        // Пружинная кривая доворота: бодрый импульс в начале, микро-отдача (~-4°) и точная остановка в 0
        float rotCurve = (t >= 1.0f) ? 0.0f
                : (float) (Math.exp(-4.6 * t) * Math.cos(1.38 * Math.PI * t)) * tailCube;
        float startAngleDeg = 28.0f + hashUnit(seed * 71 + 3) * 8.0f;
        float angleRad = (float) Math.toRadians(startAngleDeg) * rotCurve;
        Quaternionf spinOffset = new Quaternionf().fromAxisAngleRad(axis, angleRad);

        // Тактильный импульс масштаба (0.78 -> мягкий пик ~1.05 -> ровно 1.00)
        float scaleCurve = (t >= 1.0f) ? 0.0f
                : (float) (Math.exp(-5.2 * t) * Math.cos(1.55 * Math.PI * t)) * (1.0f - t * t);
        float scale = 1.0f - 0.22f * scaleCurve;

        float sec = safeElapsed * 0.001f;
        float phase = hashUnit(seed * 41 + 29) * (float) (Math.PI * 2.0);

        // Лёгкий диагональный импульс влёта в точку остановки + плавное парение после посадки
        float driftCurve = (t >= 1.0f) ? 0.0f
                : (float) (Math.exp(-5.0 * t) * Math.cos(1.15 * Math.PI * t)) * tail;
        float dirX = hashUnit(seed * 83 + 5) < 0.5f ? -1.0f : 1.0f;
        float idleBlend = Math.min(1.0f, t * 1.4f);

        float offX = dirX * radius * 0.22f * driftCurve;
        float offY = (-radius * 0.34f * driftCurve)
                + (float) Math.sin(sec * 1.55f + phase) * (radius * 0.045f) * idleBlend;

        float swayPitch = (float) Math.toRadians(Math.sin(sec * 1.9f + phase) * 1.5) * tail;
        float swayYaw = (float) Math.toRadians(Math.cos(sec * 1.45f + phase * 0.8f) * 2.0) * tail;
        Quaternionf sway = new Quaternionf().rotateY(swayYaw).rotateX(swayPitch);

        Quaternionf finalRot = new Quaternionf(sway).mul(spinOffset).mul(target);
        return new Pose(finalRot, offX, offY, scale, t);
    }

    public static Pose computeIdlePose(DieType type, int faceValue, long timeMs, float radius, int seed) {
        int clampedVal = type.clampValue(faceValue);
        Quaternionf target = PolyhedralDiceMesh.get(type).getTargetRotationForFace(clampedVal);

        float sec = timeMs * 0.001f;
        float phase = hashUnit(seed * 61 + 11) * (float) (Math.PI * 2.0);

        // Строго перпендикулярная грань и спокойное покачивание вверх-вниз (чуть живее на +15%)
        float offY = (float) Math.sin(sec * 1.45f + phase) * (radius * 0.055f);
        return new Pose(new Quaternionf(target), 0.0f, offY, 1.0f, 1.0f);
    }

    private static float hashUnit(int x) {
        int h = x * 0x27d4eb2d;
        h ^= (h >>> 15);
        h *= 0x85ebca6b;
        h ^= (h >>> 13);
        return ((h & 0x7FFFFFFF) % 10000) / 10000.0f;
    }
}
