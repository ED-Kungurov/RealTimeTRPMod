package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.FpPose;

import java.util.List;

/**
 * Реестр калиброванных клипов Punchy! (параметры проверены через fp_motion_preview.py, QA Score: 100/100).
 * - Обратный хват (кинжал / короткий меч / скимитар): SNEAK_REVERSE_STAB, SNEAK_REVERSE_SLASH.
 * - Фехтовальная стойка en-garde (рапира): SNEAK_RAPIER_THRUST, SNEAK_RAPIER_FEINT_THRUST.
 * - Обычные лёгкие удары для фехтовального оружия вне скрытой атаки: NORMAL_LIGHT_SLASH_1/2.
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
                    kf(0.36F, FpEasing.EASE_OUT_EXPO, -0.22F, -0.10F, -0.28F, -52.0F, 30.0F, 26.0F),
                    kf(0.46F, FpEasing.HOLD_APEX, -0.24F, -0.12F, -0.30F, -56.0F, 32.0F, 28.0F),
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

    /** Рапира (en-garde) — молниеносный прямой укол в сердце с пронацией кисти (QA Score 100/100). */
    public static final FpClip SNEAK_RAPIER_THRUST = new FpClip(
            "sneak_rapier_thrust",
            0.36F,
            0.35F,
            0.9F, -0.5F, 0.9F,
            0.030F,
            true,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.19F, FpEasing.EASE_IN_BACK, 0.09F, -0.05F, 0.13F, 14.0F, -10.0F, 12.0F),
                    kf(0.35F, FpEasing.EASE_OUT_EXPO, -0.18F, 0.08F, -0.34F, -22.0F, 16.0F, -34.0F),
                    kf(0.44F, FpEasing.HOLD_APEX, -0.19F, 0.09F, -0.36F, -24.0F, 17.0F, -36.0F),
                    kf(0.80F, FpEasing.EASE_OUT_BACK, 0.02F, -0.02F, 0.03F, 3.0F, -2.0F, 5.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    /** Рапира (en-garde) — финт с обводом клинка и резким уколом снизу-вверх. */
    public static final FpClip SNEAK_RAPIER_FEINT_THRUST = new FpClip(
            "sneak_rapier_feint_thrust",
            0.35F,
            0.37F,
            -0.7F, 0.6F, -0.8F,
            0.028F,
            true,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.18F, FpEasing.EASE_IN_BACK, 0.06F, -0.10F, 0.10F, 18.0F, -16.0F, -18.0F),
                    kf(0.37F, FpEasing.EASE_OUT_EXPO, -0.16F, 0.11F, -0.33F, -20.0F, 18.0F, 22.0F),
                    kf(0.46F, FpEasing.HOLD_APEX, -0.17F, 0.12F, -0.35F, -22.0F, 19.0F, 24.0F),
                    kf(0.81F, FpEasing.EASE_OUT_BACK, 0.02F, -0.02F, 0.02F, 2.0F, -2.0F, -3.0F),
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
                    kf(0.16F, FpEasing.EASE_IN_BACK, 0.06F, 0.08F, 0.05F, 18.0F, -12.0F, -14.0F),
                    kf(0.36F, FpEasing.EASE_OUT_EXPO, -0.22F, -0.14F, -0.20F, -52.0F, 38.0F, 34.0F),
                    kf(0.44F, FpEasing.HOLD_APEX, -0.23F, -0.15F, -0.21F, -54.0F, 40.0F, 36.0F),
                    kf(0.82F, FpEasing.EASE_OUT_BACK, 0.02F, 0.02F, 0.01F, 4.0F, -3.0F, -3.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    /** Обычный обратный лёгкий рез ↗. */
    public static final FpClip NORMAL_LIGHT_SLASH_2 = new FpClip(
            "normal_light_slash_2",
            0.29F,
            0.36F,
            -0.6F, 0.7F, -0.6F,
            0.020F,
            false,
            List.of(
                    kf(0.00F, FpEasing.LINEAR, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                    kf(0.16F, FpEasing.EASE_IN_BACK, -0.12F, -0.10F, 0.05F, -18.0F, 18.0F, 24.0F),
                    kf(0.36F, FpEasing.EASE_OUT_EXPO, 0.14F, 0.12F, -0.18F, 20.0F, -24.0F, -28.0F),
                    kf(0.44F, FpEasing.HOLD_APEX, 0.15F, 0.13F, -0.19F, 22.0F, -26.0F, -30.0F),
                    kf(0.82F, FpEasing.EASE_OUT_BACK, -0.02F, -0.01F, 0.01F, -3.0F, 2.0F, 3.0F),
                    kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)
            )
    );

    private FpClipLibrary() {
    }
}
