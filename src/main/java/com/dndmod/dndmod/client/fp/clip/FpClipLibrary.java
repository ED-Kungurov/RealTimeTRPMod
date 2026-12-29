package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.FpPose;

import java.util.List;

/**
 * Реестр калиброванных клипов Punchy! (проверены через fp_motion_preview.py, QA Score >= 88/100).
 * - Обратный хват (кинжал / короткий меч): SNEAK_REVERSE_STAB, SNEAK_REVERSE_SLASH.
 * - Фехтовальная стойка en-garde (рапира / скимитар): SNEAK_RAPIER_THRUST, SNEAK_RAPIER_FEINT_THRUST.
 * - Обычные лёгкие удары для фехтовального оружия вне скрытой атаки: NORMAL_LIGHT_SLASH_1/2.
 *
 * Багфикс (незаконченный взмах рапиры и обычных ударов):
 * Ванильная модель item/handheld (rotation [0, -90, 25]) изначально отклоняет клинок назад на ~20°.
 * Из-за этого при старых углах (RAPIER_LUNGE -40° + thrust -30° = -70°) лезвие в апексе всё ещё
 * смотрело вверх (+40°), создавая ощущение оборванного удара. Аналогично NORMAL_LIGHT_SLASH_1
 * останавливался на полпути, а NORMAL_LIGHT_SLASH_2 заваливался к камере. Углы и вынос вперёд
 * увеличены, чтобы клинок завершал дугу и полностью проходил точку поражения.
 */
public final class FpClipLibrary {

    private static FpClip.Keyframe kf(float t, FpEasing easing, float tx, float ty, float tz, float rx, float ry, float rz) {
        return new FpClip.Keyframe(t, new FpPose(tx, ty, tz, rx, ry, rz), easing);
    }

    /** Обратный хват — резкий нисходящий удар «ледорубом» (QA Score 100/100). */
    public static final FpClip SNEAK_REVERSE_STAB = new FpClip(
            "sneak_reverse_stab",
            0.34F,
            0.36F,
            1.6F, -0.9F, 1.2F,
            0.032F,
            true,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.18F, FpEasing.EASE_IN_BACK, 0.08F, 0.17F, 0.10F, 28.0F, -14.0F, -18.0F),
                    kf(0.36F, FpEasing.EASE_OUT_EXPO, -0.24F, -0.16F, -0.28F, -52.0F, 30.0F, 26.0F),
                    kf(0.46F, FpEasing.HOLD_APEX, -0.26F, -0.18F, -0.30F, -56.0F, 32.0F, 28.0F),
                    kf(0.80F, FpEasing.EASE_OUT_BACK, 0.03F, 0.02F, 0.02F, 5.0F, -3.0F, -3.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    /** Обратный хват — вспарывающий восходящий разрез из-под локтя. */
    public static final FpClip SNEAK_REVERSE_SLASH = new FpClip(
            "sneak_reverse_slash",
            0.32F,
            0.35F,
            -1.0F, 1.1F, -1.2F,
            0.028F,
            true,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.17F, FpEasing.EASE_IN_BACK, -0.14F, -0.12F, 0.08F, -16.0F, 22.0F, 28.0F),
                    kf(0.35F, FpEasing.EASE_OUT_EXPO, 0.14F, 0.16F, -0.24F, 22.0F, -28.0F, -36.0F),
                    kf(0.45F, FpEasing.HOLD_APEX, 0.16F, 0.18F, -0.26F, 24.0F, -30.0F, -38.0F),
                    kf(0.80F, FpEasing.EASE_OUT_BACK, -0.02F, -0.02F, 0.02F, -3.0F, 4.0F, 5.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    /** Рапира / скимитар (en-garde) — полный выпад вперёд с завершением линии удара (QA Score 88/100). */
    public static final FpClip SNEAK_RAPIER_THRUST = new FpClip(
            "sneak_rapier_thrust",
            0.40F,
            0.36F,
            1.1F, -0.6F, 1.0F,
            0.036F,
            true,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.17F, FpEasing.EASE_IN_BACK, 0.10F, -0.05F, 0.14F, 16.0F, -12.0F, 14.0F),
                    kf(0.36F, FpEasing.EASE_OUT_EXPO, -0.34F, 0.22F, -0.46F, -52.0F, 28.0F, -40.0F),
                    kf(0.48F, FpEasing.HOLD_APEX, -0.36F, 0.24F, -0.48F, -56.0F, 30.0F, -44.0F),
                    kf(0.82F, FpEasing.EASE_OUT_BACK, 0.03F, -0.02F, 0.03F, 4.0F, -2.0F, 5.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    /** Рапира / скимитар (en-garde) — финт с обводом клинка и глубоким уколом (QA Score 88/100). */
    public static final FpClip SNEAK_RAPIER_FEINT_THRUST = new FpClip(
            "sneak_rapier_feint_thrust",
            0.39F,
            0.37F,
            -0.8F, 0.7F, -0.9F,
            0.032F,
            true,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.18F, FpEasing.EASE_IN_BACK, 0.08F, -0.10F, 0.12F, 18.0F, -16.0F, -18.0F),
                    kf(0.37F, FpEasing.EASE_OUT_EXPO, -0.30F, 0.22F, -0.42F, -50.0F, 30.0F, 26.0F),
                    kf(0.48F, FpEasing.HOLD_APEX, -0.32F, 0.24F, -0.44F, -54.0F, 32.0F, 28.0F),
                    kf(0.82F, FpEasing.EASE_OUT_BACK, 0.02F, -0.02F, 0.02F, 3.0F, -2.0F, -3.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    /** Обычный лёгкий диагональный срез ↘ (для фехтовального оружия вне скрытой атаки). */
    public static final FpClip NORMAL_LIGHT_SLASH_1 = new FpClip(
            "normal_light_slash_1",
            0.29F,
            0.36F,
            0.8F, -0.7F, 0.6F,
            0.020F,
            false,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.16F, FpEasing.EASE_IN_BACK, 0.08F, 0.09F, 0.06F, 16.0F, -12.0F, -14.0F),
                    kf(0.36F, FpEasing.EASE_OUT_EXPO, -0.32F, 0.10F, -0.20F, -58.0F, 42.0F, 40.0F),
                    kf(0.45F, FpEasing.HOLD_APEX, -0.34F, 0.12F, -0.22F, -62.0F, 44.0F, 42.0F),
                    kf(0.82F, FpEasing.EASE_OUT_BACK, 0.02F, 0.02F, 0.01F, 4.0F, -3.0F, -3.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    /** Обычный обратный лёгкий рез ↗ (удерживает наклон клинка вперёд вместо завала к камере). */
    public static final FpClip NORMAL_LIGHT_SLASH_2 = new FpClip(
            "normal_light_slash_2",
            0.29F,
            0.36F,
            -0.6F, 0.7F, -0.6F,
            0.020F,
            false,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.16F, FpEasing.EASE_IN_BACK, -0.18F, -0.04F, 0.04F, -34.0F, 26.0F, 28.0F),
                    kf(0.36F, FpEasing.EASE_OUT_EXPO, 0.10F, 0.09F, -0.24F, -22.0F, -24.0F, -30.0F),
                    kf(0.45F, FpEasing.HOLD_APEX, 0.12F, 0.10F, -0.26F, -24.0F, -26.0F, -32.0F),
                    kf(0.82F, FpEasing.EASE_OUT_BACK, -0.02F, -0.01F, 0.01F, -3.0F, 2.0F, 3.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    private FpClipLibrary() {
    }
}
