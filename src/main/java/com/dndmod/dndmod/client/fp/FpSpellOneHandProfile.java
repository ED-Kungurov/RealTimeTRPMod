package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.spell.MagicSchool;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.Map;

/**
 * Профили одноручных анимаций от первого лица для всех 8 школ магии D&D
 * (используются, когда вторая рука занята не-фокусировкой и НЕ участвует в подготовке и касте).
 * Все позы заданы в каноническом пространстве ПРАВОЙ руки; при свободной ЛЕВОЙ руке
 * FpArmRenderer.renderArm автоматически отражает x, yaw, roll и pronation через sideSign.
 * Стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°.
 */
public final class FpSpellOneHandProfile {

    private static final float RAD2DEG = (float) (180.0 / Math.PI);
    private static final ArmSample ENTRY_LOW = new ArmSample(0.46F, -0.35F, -0.63F, -78.0F, 8.0F, -22.0F, -10.0F, 0.78F);

    public final MagicSchool school;
    public final boolean calmCast;
    public final float prepStartDuration;
    public final float prepLoopDuration;
    public final float castDuration;
    public final float castApexTime;

    public final ArmSample prepArm;
    public final ArmSample windArm;
    public final ArmSample apexArm;
    public final ArmSample overArm;
    public final float loopAmpX, loopAmpY, loopAmpZ, loopRotDeg;

    private static final Map<MagicSchool, FpSpellOneHandProfile> PROFILES = new EnumMap<>(MagicSchool.class);

    static {
        // 1. ВОПЛОЩЕНИЕ (EVOCATION) — AGGRESSIVE: чаша ладони -> отвод назад -> взрывной толчок вперёд
        register(new FpSpellOneHandProfile(
                MagicSchool.EVOCATION, false, 0.34F, 2.20F, 0.50F, 0.34F,
                new ArmSample(0.32F, -0.33F, -0.66F, -64.0F, 28.0F, -18.0F, 18.0F, 0.80F),
                new ArmSample(0.40F, -0.35F, -0.52F, -46.0F, 16.0F, -30.0F, 10.0F, 0.80F),
                new ArmSample(0.24F, -0.24F, -0.88F, -88.0F, 46.0F, 4.0F, 34.0F, 0.82F),
                new ArmSample(0.26F, -0.26F, -0.90F, -92.0F, 50.0F, 8.0F, 38.0F, 0.82F),
                0.018F, 0.022F, 0.014F, 4.2F
        ));

        // 2. ВЫЗОВ (CONJURATION) — AGGRESSIVE: высокий круг -> верхний замах внутрь -> широкий разрыв портала наружу
        register(new FpSpellOneHandProfile(
                MagicSchool.CONJURATION, false, 0.34F, 2.30F, 0.52F, 0.34F,
                new ArmSample(0.32F, -0.24F, -0.68F, -70.0F, 30.0F, -24.0F, 22.0F, 0.79F),
                new ArmSample(0.20F, -0.14F, -0.60F, -48.0F, 48.0F, -38.0F, 12.0F, 0.80F),
                new ArmSample(0.50F, -0.28F, -0.84F, -84.0F, 2.0F, 2.0F, 30.0F, 0.82F),
                new ArmSample(0.53F, -0.30F, -0.86F, -88.0F, -2.0F, 4.0F, 32.0F, 0.82F),
                0.024F, 0.024F, 0.014F, 4.8F
        ));

        // 3. ИЛЛЮЗИЯ (ILLUSION) — CALM от начала до конца (строго EASE_IN_OUT_SINE, без EXPO/BACK!)
        register(new FpSpellOneHandProfile(
                MagicSchool.ILLUSION, true, 0.34F, 2.40F, 1.22F, 0.50F,
                new ArmSample(0.32F, -0.28F, -0.68F, -68.0F, 24.0F, -18.0F, -12.0F, 0.79F),
                new ArmSample(0.24F, -0.22F, -0.70F, -61.0F, 36.0F, -24.0F, -18.0F, 0.79F),
                new ArmSample(0.36F, -0.33F, -0.74F, -74.0F, 17.0F, -10.0F, -4.0F, 0.80F),
                new ArmSample(0.36F, -0.29F, -0.71F, -70.0F, 21.0F, -14.0F, -8.0F, 0.80F),
                0.022F, 0.020F, 0.012F, 4.4F
        ));

        // 4. НЕКРОМАНТИЯ (NECROMANCY) — AGGRESSIVE: когтистая кисть вниз -> низкий захват -> резкий рывок вверх
        register(new FpSpellOneHandProfile(
                MagicSchool.NECROMANCY, false, 0.34F, 2.25F, 0.54F, 0.34F,
                new ArmSample(0.34F, -0.38F, -0.66F, -56.0F, 26.0F, -20.0F, -22.0F, 0.80F),
                new ArmSample(0.38F, -0.45F, -0.56F, -78.0F, 36.0F, -32.0F, -34.0F, 0.80F),
                new ArmSample(0.34F, -0.26F, -0.84F, -38.0F, 38.0F, 4.0F, 12.0F, 0.82F),
                new ArmSample(0.36F, -0.28F, -0.86F, -34.0F, 42.0F, 6.0F, 16.0F, 0.82F),
                0.016F, 0.026F, 0.012F, 4.0F
        ));

        // 5. ОГРАЖДЕНИЕ (ABJURATION) — AGGRESSIVE: защитная ладонь -> собранный отвод -> жёсткий толчок щита вперёд
        register(new FpSpellOneHandProfile(
                MagicSchool.ABJURATION, false, 0.34F, 2.20F, 0.50F, 0.34F,
                new ArmSample(0.30F, -0.30F, -0.66F, -66.0F, 26.0F, -16.0F, 18.0F, 0.80F),
                new ArmSample(0.18F, -0.32F, -0.54F, -50.0F, 48.0F, -26.0F, 14.0F, 0.80F),
                new ArmSample(0.24F, -0.24F, -0.88F, -82.0F, 42.0F, 2.0F, 34.0F, 0.82F),
                new ArmSample(0.26F, -0.26F, -0.90F, -84.0F, 46.0F, 4.0F, 36.0F, 0.82F),
                0.012F, 0.018F, 0.010F, 3.0F
        ));

        // 6. ОЧАРОВАНИЕ (ENCHANTMENT) — AGGRESSIVE: манящая кисть -> отвод в сторону -> приказной взмах внутрь
        register(new FpSpellOneHandProfile(
                MagicSchool.ENCHANTMENT, false, 0.34F, 2.15F, 0.50F, 0.34F,
                new ArmSample(0.32F, -0.29F, -0.68F, -66.0F, 26.0F, -20.0F, -8.0F, 0.79F),
                new ArmSample(0.42F, -0.23F, -0.58F, -46.0F, 8.0F, -34.0F, -20.0F, 0.80F),
                new ArmSample(0.18F, -0.21F, -0.84F, -86.0F, 56.0F, 8.0F, 22.0F, 0.82F),
                new ArmSample(0.16F, -0.23F, -0.86F, -88.0F, 60.0F, 10.0F, 26.0F, 0.82F),
                0.022F, 0.020F, 0.014F, 4.6F
        ));

        // 7. ПРЕОБРАЗОВАНИЕ (TRANSMUTATION) — AGGRESSIVE: сжатая щепоть -> закрученный замах -> резкий разворот запястья
        register(new FpSpellOneHandProfile(
                MagicSchool.TRANSMUTATION, false, 0.34F, 2.25F, 0.52F, 0.34F,
                new ArmSample(0.30F, -0.26F, -0.66F, -66.0F, 32.0F, -20.0F, -26.0F, 0.79F),
                new ArmSample(0.18F, -0.17F, -0.60F, -44.0F, 44.0F, -34.0F, -36.0F, 0.80F),
                new ArmSample(0.40F, -0.24F, -0.84F, -88.0F, 10.0F, 14.0F, 30.0F, 0.82F),
                new ArmSample(0.42F, -0.26F, -0.86F, -92.0F, 8.0F, 16.0F, 34.0F, 0.82F),
                0.018F, 0.022F, 0.012F, 4.4F
        ));

        // 8. ПРОРИЦАНИЕ (DIVINATION) — CALM от начала до конца (строго EASE_IN_OUT_SINE, без EXPO/BACK!)
        register(new FpSpellOneHandProfile(
                MagicSchool.DIVINATION, true, 0.34F, 2.40F, 1.24F, 0.50F,
                new ArmSample(0.30F, -0.32F, -0.67F, -64.0F, 32.0F, -14.0F, 26.0F, 0.79F),
                new ArmSample(0.23F, -0.27F, -0.69F, -57.0F, 42.0F, -18.0F, 32.0F, 0.79F),
                new ArmSample(0.34F, -0.22F, -0.73F, -70.0F, 22.0F, -6.0F, 20.0F, 0.80F),
                new ArmSample(0.32F, -0.27F, -0.70F, -66.0F, 26.0F, -10.0F, 24.0F, 0.80F),
                0.016F, 0.018F, 0.010F, 3.2F
        ));
    }

    private static void register(FpSpellOneHandProfile profile) {
        PROFILES.put(profile.school, profile);
    }

    public static FpSpellOneHandProfile get(MagicSchool school) {
        if (school == null) {
            return PROFILES.get(MagicSchool.EVOCATION);
        }
        return PROFILES.getOrDefault(school, PROFILES.get(MagicSchool.EVOCATION));
    }

    private FpSpellOneHandProfile(
            MagicSchool school, boolean calmCast,
            float prepStartDuration, float prepLoopDuration, float castDuration, float castApexTime,
            ArmSample prepArm, ArmSample windArm, ArmSample apexArm, ArmSample overArm,
            float loopAmpX, float loopAmpY, float loopAmpZ, float loopRotDeg) {
        this.school = school;
        this.calmCast = calmCast;
        this.prepStartDuration = prepStartDuration;
        this.prepLoopDuration = prepLoopDuration;
        this.castDuration = castDuration;
        this.castApexTime = castApexTime;
        this.prepArm = prepArm;
        this.windArm = windArm;
        this.apexArm = apexArm;
        this.overArm = overArm;
        this.loopAmpX = loopAmpX;
        this.loopAmpY = loopAmpY;
        this.loopAmpZ = loopAmpZ;
        this.loopRotDeg = loopRotDeg;
    }

    public void samplePrepStart(float tNorm, ArmSample outArm) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        float blend;
        if (t < 0.26F) {
            blend = FpEasing.EASE_IN_BACK.eval(t / 0.26F) * 0.14F;
        } else if (t < 0.62F) {
            blend = Mth.lerp(FpEasing.EASE_OUT_EXPO.eval((t - 0.26F) / 0.36F), 0.14F, 1.12F);
        } else {
            blend = Mth.lerp(FpEasing.EASE_OUT_BACK.eval((t - 0.62F) / 0.38F), 1.12F, 1.00F);
        }
        FpSpellSchoolProfile.slerpSample(ENTRY_LOW, prepArm, blend, outArm);
    }

    public void samplePrepLoop(
            float continuousLoopTime,
            float cycleAmp,
            float cycleRollDeg,
            float organicNoise,
            float pitchTiltRad,
            ArmSample outArm) {
        // БАГФИКС: Скачок фазы на входе и на каждом обороте цикла PREP_LOOP.
        // ПРИЧИНА: Некратные частоты (1.37/0.73) умножались на сбрасываемый loopTime, а в t=0 не было огибающей 0->1.
        float loopFade = FpEasing.EASE_OUT_SINE.eval(Mth.clamp(continuousLoopTime / 0.28F, 0.0F, 1.0F));
        float w = (continuousLoopTime / prepLoopDuration) * Mth.TWO_PI;
        float s1 = Mth.sin(w);
        float s2 = Mth.sin(w * 1.37F + 0.85F);
        float c3 = Mth.cos(w * 0.73F + 1.40F);

        float posAmp = cycleAmp * loopFade;
        float tiltDeg = Mth.clamp(pitchTiltRad * RAD2DEG * 0.14F, -8.0F, 8.0F) * loopFade;
        outArm.set(
                prepArm.x + (-s1 * loopAmpX * 0.60F - organicNoise * 0.008F) * posAmp,
                Mth.clamp(prepArm.y + (Mth.sin(w * 1.37F + 2.05F) * loopAmpY * 0.75F - c3 * loopAmpY * 0.25F) * posAmp, -0.45F, -0.16F),
                Mth.clamp(prepArm.z + (c3 * loopAmpZ) * posAmp, -0.82F, -0.52F),
                prepArm.pitch - s2 * loopRotDeg * loopFade + tiltDeg,
                prepArm.yaw - s1 * loopRotDeg * 0.80F * loopFade,
                prepArm.roll - (c3 * loopRotDeg * 0.70F + cycleRollDeg) * loopFade,
                prepArm.pronation - (s2 * loopRotDeg * 1.20F + organicNoise * 2.5F) * loopFade,
                prepArm.scale
        );
    }

    public void sampleCast(float tNorm, ArmSample outArm) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        if (calmCast) {
            if (t < 0.25F) {
                FpSpellSchoolProfile.slerpSample(prepArm, windArm, FpEasing.EASE_IN_OUT_SINE.eval(t / 0.25F), outArm);
            } else if (t < 0.50F) {
                FpSpellSchoolProfile.slerpSample(windArm, apexArm, FpEasing.EASE_IN_OUT_SINE.eval((t - 0.25F) / 0.25F), outArm);
            } else if (t < 0.75F) {
                FpSpellSchoolProfile.slerpSample(apexArm, overArm, FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.25F), outArm);
            } else {
                FpSpellSchoolProfile.slerpSample(overArm, prepArm, FpEasing.EASE_IN_OUT_SINE.eval((t - 0.75F) / 0.25F), outArm);
            }
        } else {
            if (t < 0.20F) {
                FpSpellSchoolProfile.slerpSample(prepArm, windArm, FpEasing.EASE_IN_BACK.eval(t / 0.20F), outArm);
            } else if (t < 0.34F) {
                FpSpellSchoolProfile.slerpSample(windArm, apexArm, FpEasing.EASE_OUT_EXPO.eval((t - 0.20F) / 0.14F), outArm);
            } else if (t < 0.48F) {
                FpSpellSchoolProfile.slerpSample(apexArm, overArm, FpEasing.HOLD_APEX.eval((t - 0.34F) / 0.14F), outArm);
            } else {
                FpSpellSchoolProfile.slerpSample(overArm, prepArm, FpEasing.EASE_IN_OUT_CUBIC.eval((t - 0.48F) / 0.52F), outArm);
            }
        }
    }
}
