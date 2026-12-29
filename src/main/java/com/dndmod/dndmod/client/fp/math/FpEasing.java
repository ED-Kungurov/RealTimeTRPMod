package com.dndmod.dndmod.client.fp.math;

import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Полный набор нелинейных кривых Punchy! v2 (30 кривых easings.net + LINEAR, HOLD_APEX,
 * EASE_OUT_BACK_STRONG, EASE_OUT_ELASTIC_SOFT) и сплайн catmullRom.
 */
public enum FpEasing {
    LINEAR {
        @Override public float apply(float t) { return t; }
    },
    HOLD_APEX {
        @Override public float apply(float t) { return Mth.sin(t * (float) Math.PI * 0.5F) * 0.15F + t * 0.85F; }
    },

    // 1. Sine
    EASE_IN_SINE {
        @Override public float apply(float t) { return 1.0F - (float) Math.cos((t * Math.PI) * 0.5); }
    },
    EASE_OUT_SINE {
        @Override public float apply(float t) { return (float) Math.sin((t * Math.PI) * 0.5); }
    },
    EASE_IN_OUT_SINE {
        @Override public float apply(float t) { return -((float) Math.cos(Math.PI * t) - 1.0F) * 0.5F; }
    },

    // 2. Quad
    EASE_IN_QUAD {
        @Override public float apply(float t) { return t * t; }
    },
    EASE_OUT_QUAD {
        @Override public float apply(float t) { return 1.0F - (1.0F - t) * (1.0F - t); }
    },
    EASE_IN_OUT_QUAD {
        @Override public float apply(float t) {
            return t < 0.5F ? 2.0F * t * t : 1.0F - (float) Math.pow(-2.0 * t + 2.0, 2.0) * 0.5F;
        }
    },

    // 3. Cubic
    EASE_IN_CUBIC {
        @Override public float apply(float t) { return t * t * t; }
    },
    EASE_OUT_CUBIC {
        @Override public float apply(float t) { return 1.0F - (float) Math.pow(1.0 - t, 3.0); }
    },
    EASE_IN_OUT_CUBIC {
        @Override public float apply(float t) {
            return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0 * t + 2.0, 3.0) * 0.5F;
        }
    },

    // 4. Quart
    EASE_IN_QUART {
        @Override public float apply(float t) { return t * t * t * t; }
    },
    EASE_OUT_QUART {
        @Override public float apply(float t) { return 1.0F - (float) Math.pow(1.0 - t, 4.0); }
    },
    EASE_IN_OUT_QUART {
        @Override public float apply(float t) {
            return t < 0.5F ? 8.0F * t * t * t * t : 1.0F - (float) Math.pow(-2.0 * t + 2.0, 4.0) * 0.5F;
        }
    },

    // 5. Quint
    EASE_IN_QUINT {
        @Override public float apply(float t) { return t * t * t * t * t; }
    },
    EASE_OUT_QUINT {
        @Override public float apply(float t) { return 1.0F - (float) Math.pow(1.0 - t, 5.0); }
    },
    EASE_IN_OUT_QUINT {
        @Override public float apply(float t) {
            return t < 0.5F ? 16.0F * t * t * t * t * t : 1.0F - (float) Math.pow(-2.0 * t + 2.0, 5.0) * 0.5F;
        }
    },

    // 6. Expo
    EASE_IN_EXPO {
        @Override public float apply(float t) { return t <= 0.0F ? 0.0F : (float) Math.pow(2.0, 10.0 * t - 10.0); }
    },
    EASE_OUT_EXPO {
        @Override public float apply(float t) { return t >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * t); }
    },
    EASE_IN_OUT_EXPO {
        @Override public float apply(float t) {
            if (t <= 0.0F) return 0.0F;
            if (t >= 1.0F) return 1.0F;
            return t < 0.5F
                    ? (float) Math.pow(2.0, 20.0 * t - 10.0) * 0.5F
                    : (2.0F - (float) Math.pow(2.0, -20.0 * t + 10.0)) * 0.5F;
        }
    },

    // 7. Circ
    EASE_IN_CIRC {
        @Override public float apply(float t) { return 1.0F - (float) Math.sqrt(Math.max(0.0, 1.0 - t * t)); }
    },
    EASE_OUT_CIRC {
        @Override public float apply(float t) {
            float u = t - 1.0F;
            return (float) Math.sqrt(Math.max(0.0, 1.0 - u * u));
        }
    },
    EASE_IN_OUT_CIRC {
        @Override public float apply(float t) {
            return t < 0.5F
                    ? (1.0F - (float) Math.sqrt(Math.max(0.0, 1.0 - Math.pow(2.0 * t, 2.0)))) * 0.5F
                    : ((float) Math.sqrt(Math.max(0.0, 1.0 - Math.pow(-2.0 * t + 2.0, 2.0))) + 1.0F) * 0.5F;
        }
    },

    // 8. Back
    EASE_IN_BACK {
        @Override public float apply(float t) {
            final float c1 = 1.70158F;
            final float c3 = c1 + 1.0F;
            return c3 * t * t * t - c1 * t * t;
        }
    },
    EASE_OUT_BACK {
        @Override public float apply(float t) {
            final float c1 = 1.70158F;
            final float c3 = c1 + 1.0F;
            float u = t - 1.0F;
            return 1.0F + c3 * u * u * u + c1 * u * u;
        }
    },
    EASE_IN_OUT_BACK {
        @Override public float apply(float t) {
            final float c1 = 1.70158F;
            final float c2 = c1 * 1.525F;
            return t < 0.5F
                    ? ((float) Math.pow(2.0 * t, 2.0) * ((c2 + 1.0F) * 2.0F * t - c2)) * 0.5F
                    : ((float) Math.pow(2.0 * t - 2.0, 2.0) * ((c2 + 1.0F) * (t * 2.0F - 2.0F) + c2) + 2.0F) * 0.5F;
        }
    },
    EASE_OUT_BACK_STRONG {
        @Override public float apply(float t) {
            final float c1 = 2.6F;
            final float c3 = c1 + 1.0F;
            float u = t - 1.0F;
            return 1.0F + c3 * u * u * u + c1 * u * u;
        }
    },

    // 9. Elastic
    EASE_IN_ELASTIC {
        @Override public float apply(float t) {
            if (t <= 0.0F) return 0.0F;
            if (t >= 1.0F) return 1.0F;
            final double c4 = (2.0 * Math.PI) / 3.0;
            return (float) (-Math.pow(2.0, 10.0 * t - 10.0) * Math.sin((t * 10.0 - 10.75) * c4));
        }
    },
    EASE_OUT_ELASTIC {
        @Override public float apply(float t) {
            if (t <= 0.0F) return 0.0F;
            if (t >= 1.0F) return 1.0F;
            final double c4 = (2.0 * Math.PI) / 3.0;
            return (float) (Math.pow(2.0, -10.0 * t) * Math.sin((t * 10.0 - 0.75) * c4) + 1.0);
        }
    },
    EASE_OUT_ELASTIC_SOFT {
        @Override public float apply(float t) {
            if (t <= 0.0F) return 0.0F;
            if (t >= 1.0F) return 1.0F;
            final double c4 = (2.0 * Math.PI) / 3.0;
            return (float) (Math.pow(2.0, -9.0 * t) * Math.sin((t * 10.0 - 0.75) * c4) + 1.0);
        }
    },
    EASE_IN_OUT_ELASTIC {
        @Override public float apply(float t) {
            if (t <= 0.0F) return 0.0F;
            if (t >= 1.0F) return 1.0F;
            final double c5 = (2.0 * Math.PI) / 4.5;
            return t < 0.5F
                    ? (float) (-(Math.pow(2.0, 20.0 * t - 10.0) * Math.sin((20.0 * t - 11.125) * c5)) * 0.5)
                    : (float) ((Math.pow(2.0, -20.0 * t + 10.0) * Math.sin((20.0 * t - 11.125) * c5)) * 0.5 + 1.0);
        }
    },

    // 10. Bounce
    EASE_OUT_BOUNCE {
        @Override public float apply(float t) { return bounceOut(t); }
    },
    EASE_IN_BOUNCE {
        @Override public float apply(float t) { return 1.0F - bounceOut(1.0F - t); }
    },
    EASE_IN_OUT_BOUNCE {
        @Override public float apply(float t) {
            return t < 0.5F
                    ? (1.0F - bounceOut(1.0F - 2.0F * t)) * 0.5F
                    : (1.0F + bounceOut(2.0F * t - 1.0F)) * 0.5F;
        }
    };

    private static float bounceOut(float x) {
        final float n1 = 7.5625F;
        final float d1 = 2.75F;
        if (x < 1.0F / d1) return n1 * x * x;
        if (x < 2.0F / d1) {
            x -= 1.5F / d1;
            return n1 * x * x + 0.75F;
        }
        if (x < 2.5F / d1) {
            x -= 2.25F / d1;
            return n1 * x * x + 0.9375F;
        }
        x -= 2.625F / d1;
        return n1 * x * x + 0.984375F;
    }

    public abstract float apply(float t);

    public float eval(float t) {
        return apply(Mth.clamp(t, 0.0F, 1.0F));
    }

    public static float catmullRom(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        return 0.5F * (
                (2.0F * p1)
                + (-p0 + p2) * t
                + (2.0F * p0 - 5.0F * p1 + 4.0F * p2 - p3) * t2
                + (-p0 + 3.0F * p1 - 3.0F * p2 + p3) * t3
        );
    }

    public static FpEasing fromName(String name) {
        if (name == null || name.isBlank()) {
            return LINEAR;
        }
        try {
            return FpEasing.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return LINEAR;
        }
    }
}
