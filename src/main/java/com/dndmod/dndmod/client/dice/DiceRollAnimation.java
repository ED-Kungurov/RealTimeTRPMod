package com.dndmod.dndmod.client.dice;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Расчёт позы 3D-куба:
 * - Roll-анимация: имитация медленного броска в невесомости с обрезанным началом — видна только
 *   плавная остановка (quartic ease-out ~0.72с) и лёгкое парение в пространстве.
 * - Idle-анимация (для комбат-лога и готового пула характеристик): спокойное покачивание вверх-вниз.
 */
public final class DiceRollAnimation {
    public static final long SETTLE_MS = 720L;

    public record Pose(Quaternionf rotation, float offsetX, float offsetY, float settleProgress) {
    }

    private DiceRollAnimation() {
    }

    public static Pose computeRollPose(DieType type, int faceValue, long elapsedMs, float radius, int seed) {
        int clampedVal = type.clampValue(faceValue);
        Quaternionf target = PolyhedralDiceMesh.get(type).getTargetRotationForFace(clampedVal);

        long safeElapsed = Math.max(0L, elapsedMs);
        float t = Math.min(1.0f, safeElapsed / (float) SETTLE_MS);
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
        float startAngleDeg = 105.0f + hashUnit(seed * 71 + 3) * 25.0f;
        float angleRad = (float) Math.toRadians(startAngleDeg) * easedRem;
        Quaternionf spinOffset = new Quaternionf().fromAxisAngleRad(axis, angleRad);

        float sec = safeElapsed * 0.001f;
        float phase = hashUnit(seed * 41 + 29) * (float) (Math.PI * 2.0);

        float offX = (float) Math.sin(sec * 1.6f + phase * 1.37f) * (radius * 0.045f);
        float offY = (float) Math.sin(sec * 2.5f + phase) * (radius * 0.085f);

        float swayPitch = (float) Math.toRadians(Math.sin(sec * 1.9f + phase) * 5.5);
        float swayYaw = (float) Math.toRadians(Math.cos(sec * 1.45f + phase * 0.8f) * 7.5);
        Quaternionf sway = new Quaternionf().rotateY(swayYaw).rotateX(swayPitch);

        Quaternionf finalRot = new Quaternionf(sway).mul(spinOffset).mul(target);
        return new Pose(finalRot, offX, offY, t);
    }

    public static Pose computeIdlePose(DieType type, int faceValue, long timeMs, float radius, int seed) {
        int clampedVal = type.clampValue(faceValue);
        Quaternionf target = PolyhedralDiceMesh.get(type).getTargetRotationForFace(clampedVal);

        float sec = timeMs * 0.001f;
        float phase = hashUnit(seed * 61 + 11) * (float) (Math.PI * 2.0);

        float offY = (float) Math.sin(sec * 2.2f + phase) * (radius * 0.11f);
        float pitch = (float) Math.toRadians(6.0 + Math.sin(sec * 1.4 + phase) * 3.5);
        float yaw = (float) Math.toRadians(8.0 + Math.cos(sec * 1.1 + phase) * 5.0);
        Quaternionf idleTilt = new Quaternionf().rotateY(yaw).rotateX(pitch);

        Quaternionf finalRot = new Quaternionf(idleTilt).mul(target);
        return new Pose(finalRot, 0.0f, offY, 1.0f);
    }

    private static float hashUnit(int x) {
        int h = x * 0x27d4eb2d;
        h ^= (h >>> 15);
        h *= 0x85ebca6b;
        h ^= (h >>> 13);
        return ((h & 0x7FFFFFFF) % 10000) / 10000.0f;
    }
}
