package com.dndmod.dndmod.client.fp.math;

import net.minecraft.util.Mth;

/**
 * Нелинейные кривые Punchy! для фаз замаха, взрывного удара, апекса и упругого возврата.
 */
public enum FpEasing {
    LINEAR {
        @Override public float apply(float t) { return t; }
    },
    EASE_IN_QUAD {
        @Override public float apply(float t) { return t * t; }
    },
    EASE_OUT_QUAD {
        @Override public float apply(float t) { return 1.0F - (1.0F - t) * (1.0F - t); }
    },
    EASE_IN_OUT_CUBIC {
        @Override public float apply(float t) {
            return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 3.0F) * 0.5F;
        }
    },
    EASE_OUT_EXPO {
        @Override public float apply(float t) {
            return t >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0F, -10.0F * t);
        }
    },
    EASE_IN_EXPO {
        @Override public float apply(float t) {
            return t <= 0.0F ? 0.0F : (float) Math.pow(2.0F, 10.0F * t - 10.0F);
        }
    },
    EASE_IN_BACK {
        @Override public float apply(float t) {
            float c1 = 1.70158F;
            float c3 = c1 + 1.0F;
            return c3 * t * t * t - c1 * t * t;
        }
    },
    EASE_OUT_BACK {
        @Override public float apply(float t) {
            float c1 = 1.70158F;
            float c3 = c1 + 1.0F;
            float u = t - 1.0F;
            return 1.0F + c3 * u * u * u + c1 * u * u;
        }
    },
    HOLD_APEX {
        @Override public float apply(float t) {
            return Mth.sin(t * (float) Math.PI * 0.5F) * 0.15F + t * 0.85F;
        }
    };

    public abstract float apply(float t);

    public float eval(float t) {
        return apply(Mth.clamp(t, 0.0F, 1.0F));
    }
}
