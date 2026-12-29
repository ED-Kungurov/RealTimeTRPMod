package com.dndmod.dndmod.client.dice;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Расчёт позы 3D-куба:
 * - Roll-анимация: имитация медленного броска в невесомости с обрезанным началом — видна только
 *   плавная остановка (quartic ease-out) и лёгкое парение. После остановки лицевая сторона
 *   с результатом всегда повернута строго перпендикулярно к игроку.
 * - Idle-анимация (для комбат-лога и готового пула характеристик): строго перпендикулярная
 *   грань с мягким медленным покачиванием вверх-вниз.
 */
public final class DiceRollAnimation {
    public static final long SETTLE_MS = 720L;
    public static final long CREATION_SETTLE_MS = 1650L;

    public record Pose(Quaternionf rotation, float offsetX, float offsetY, float settleProgress) {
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
        float easedRem = rem * rem * rem * rem; // плавная остановка в невесомости без резкого рывка

        // Детерминированная наклонная ось доворота на основе seed
        float a1 = hashUnit(seed * 31 + 7) * 2.0f - 1.0f;
        float a2 = hashUnit(seed * 53 + 13) * 2.0f - 1.0f;
        float a3 = (hashUnit(seed * 97 + 19) * 2.0f - 1.0f) * 0.55f;
        Vector3f axis = new Vector3f(
                Math.abs(a1) < 0.25f ? 0.68f : a1,
                Math.abs(a2) < 0.25f ? 0.56f : a2,
                a3
        ).normalize();
        float startAngleDeg = 63.0f + hashUnit(seed * 71 + 3) * 15.0f;
        float angleRad = (float) Math.toRadians(startAngleDeg) * easedRem;
        Quaternionf spinOffset = new Quaternionf().fromAxisAngleRad(axis, angleRad);

        float sec = safeElapsed * 0.001f;
        float phase = hashUnit(seed * 41 + 29) * (float) (Math.PI * 2.0);

        // Затухающие к 0 отклонения и покачивание: при полной остановке куб ровно перпендикулярен камере
        float offX = (float) Math.sin(sec * 1.6f + phase * 1.37f) * (radius * 0.045f) * easedRem;
        float offY = (float) Math.sin(sec * 1.55f + phase) * (radius * 0.045f);

        float swayPitch = (float) Math.toRadians(Math.sin(sec * 1.9f + phase) * 3.5) * easedRem;
        float swayYaw = (float) Math.toRadians(Math.cos(sec * 1.45f + phase * 0.8f) * 4.5) * easedRem;
        Quaternionf sway = new Quaternionf().rotateY(swayYaw).rotateX(swayPitch);

        Quaternionf finalRot = new Quaternionf(sway).mul(spinOffset).mul(target);
        return new Pose(finalRot, offX, offY, t);
    }

    public static Pose computeIdlePose(DieType type, int faceValue, long timeMs, float radius, int seed) {
        int clampedVal = type.clampValue(faceValue);
        Quaternionf target = PolyhedralDiceMesh.get(type).getTargetRotationForFace(clampedVal);

        float sec = timeMs * 0.001f;
        float phase = hashUnit(seed * 61 + 11) * (float) (Math.PI * 2.0);

        // Строго перпендикулярная грань и спокойное покачивание вверх-вниз (чуть живее на +15%)
        float offY = (float) Math.sin(sec * 1.45f + phase) * (radius * 0.055f);
        return new Pose(new Quaternionf(target), 0.0f, offY, 1.0f);
    }

    private static float hashUnit(int x) {
        int h = x * 0x27d4eb2d;
        h ^= (h >>> 15);
        h *= 0x85ebca6b;
        h ^= (h >>> 13);
        return ((h & 0x7FFFFFFF) % 10000) / 10000.0f;
    }
}
