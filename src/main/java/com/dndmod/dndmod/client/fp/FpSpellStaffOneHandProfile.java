package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.spell.MagicSchool;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.Map;

/**
 * Профили одноручных анимаций от первого лица для всех 8 школ магии D&D с посохом/жезлом-фокусировкой,
 * когда ВТОРАЯ рука занята (щит, меч, факел, инструмент и т.п.) и НЕ участвует в подготовке и касте.
 * Все позы заданы в каноническом пространстве ПРАВОЙ руки с фокусировкой и автоматически отражаются
 * по горизонтали (focusSide = -1.0F), если фокусировка в ЛЕВОЙ руке.
 * Использует FpSpellStaffProfile.isStaffFocus / writeTipOffsetLocal как единый источник правды.
 * Стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°.
 */
public final class FpSpellStaffOneHandProfile {

    private static final float RAD2DEG = (float) (180.0 / Math.PI);

    private static final ArmSample ENTRY_FOCUS_LOW = new ArmSample(0.48F, -0.36F, -0.68F, -14.0F, -10.0F, -8.0F, -8.0F, 0.86F);
    private static final GripSample ENTRY_GRIP_LOW = new GripSample(-10.0F, -6.0F, -6.0F);

    public final MagicSchool school;
    public final boolean calmCast;
    public final float prepStartDuration;
    public final float prepLoopDuration;
    public final float castDuration;
    public final float castApexTime;

    public final ArmSample prepFocus, windFocus, apexFocus, overFocus;
    public final GripSample prepGrip, windGrip, apexGrip, overGrip;
    public final float loopAmpX, loopAmpY, loopAmpZ, loopRotDeg;

    private static final Map<MagicSchool, FpSpellStaffOneHandProfile> PROFILES = new EnumMap<>(MagicSchool.class);

    static {
        // 1. ВОПЛОЩЕНИЕ (EVOCATION) — AGGRESSIVE: компактный отвод -> удар копьём вперёд с хлёстким доворотом кисти
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.EVOCATION, false, 0.34F, 2.25F, 0.50F, 0.34F,
                new ArmSample(0.41F, -0.32F, -0.73F, 4.0F, 8.0F, 4.0F, 4.0F, 0.86F),
                new ArmSample(0.49F, -0.28F, -0.59F, 26.0F, -6.0F, -10.0F, -4.0F, 0.86F),
                new ArmSample(0.31F, -0.26F, -0.95F, -22.0F, 26.0F, 22.0F, 18.0F, 0.86F),
                new ArmSample(0.29F, -0.28F, -0.97F, -26.0F, 30.0F, 26.0F, 22.0F, 0.86F),
                new GripSample(5.0F, 4.0F, 4.0F),
                new GripSample(23.0F, -4.0F, -6.0F),
                new GripSample(-23.0F, 18.0F, 20.0F),
                new GripSample(-27.0F, 22.0F, 24.0F),
                0.016F, 0.020F, 0.012F, 3.8F
        ));

        // 2. ВЫЗОВ (CONJURATION) — AGGRESSIVE: дуга открытия портала на своей стороне (не задевая вторую руку)
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.CONJURATION, false, 0.34F, 2.30F, 0.52F, 0.34F,
                new ArmSample(0.40F, -0.29F, -0.73F, 6.0F, 10.0F, 2.0F, 6.0F, 0.86F),
                new ArmSample(0.28F, -0.17F, -0.65F, 28.0F, 32.0F, -16.0F, -10.0F, 0.86F),
                new ArmSample(0.56F, -0.23F, -0.89F, -12.0F, -16.0F, 30.0F, 22.0F, 0.86F),
                new ArmSample(0.58F, -0.25F, -0.91F, -16.0F, -20.0F, 32.0F, 24.0F, 0.86F),
                new GripSample(6.0F, 4.0F, 2.0F),
                new GripSample(22.0F, 18.0F, -16.0F),
                new GripSample(-16.0F, -14.0F, 30.0F),
                new GripSample(-20.0F, -18.0F, 34.0F),
                0.022F, 0.022F, 0.012F, 4.2F
        ));

        // 3. ИЛЛЮЗИЯ (ILLUSION) — CALM от начала до конца (строго EASE_IN_OUT_SINE, без EXPO/BACK!)
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.ILLUSION, true, 0.34F, 2.40F, 1.22F, 0.50F,
                new ArmSample(0.42F, -0.31F, -0.73F, 4.0F, 8.0F, 4.0F, 0.0F, 0.86F),
                new ArmSample(0.36F, -0.25F, -0.75F, 11.0F, 19.0F, -1.0F, -6.0F, 0.86F),
                new ArmSample(0.46F, -0.21F, -0.79F, -2.0F, 1.0F, 11.0F, 8.0F, 0.86F),
                new ArmSample(0.46F, -0.26F, -0.76F, 1.0F, 4.0F, 8.0F, 4.0F, 0.86F),
                new GripSample(2.0F, 2.0F, 2.0F),
                new GripSample(7.0F, 9.0F, -4.0F),
                new GripSample(-4.0F, -4.0F, 9.0F),
                new GripSample(-1.0F, -1.0F, 6.0F),
                0.020F, 0.018F, 0.010F, 3.8F
        ));

        // 4. НЕКРОМАНТИЯ (NECROMANCY) — AGGRESSIVE: низкое погружение посоха -> резкий рывок вверх
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.NECROMANCY, false, 0.34F, 2.25F, 0.54F, 0.34F,
                new ArmSample(0.42F, -0.36F, -0.72F, -6.0F, 6.0F, 0.0F, -10.0F, 0.86F),
                new ArmSample(0.46F, -0.44F, -0.62F, -28.0F, 18.0F, -14.0F, -22.0F, 0.86F),
                new ArmSample(0.40F, -0.24F, -0.90F, 16.0F, 22.0F, 22.0F, 14.0F, 0.86F),
                new ArmSample(0.42F, -0.26F, -0.92F, 20.0F, 24.0F, 24.0F, 18.0F, 0.86F),
                new GripSample(-4.0F, 2.0F, -2.0F),
                new GripSample(-24.0F, 12.0F, -16.0F),
                new GripSample(20.0F, 16.0F, 18.0F),
                new GripSample(24.0F, 18.0F, 22.0F),
                0.015F, 0.024F, 0.010F, 3.6F
        ));

        // 5. ОГРАЖДЕНИЕ (ABJURATION) — AGGRESSIVE: собранная опора -> жёсткий толчок барьера вперёд
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.ABJURATION, false, 0.34F, 2.20F, 0.50F, 0.34F,
                new ArmSample(0.40F, -0.32F, -0.71F, 2.0F, 12.0F, 6.0F, 8.0F, 0.86F),
                new ArmSample(0.28F, -0.30F, -0.59F, 18.0F, 34.0F, -4.0F, 12.0F, 0.86F),
                new ArmSample(0.35F, -0.24F, -0.93F, -14.0F, 26.0F, 24.0F, 20.0F, 0.86F),
                new ArmSample(0.37F, -0.26F, -0.95F, -16.0F, 28.0F, 26.0F, 22.0F, 0.86F),
                new GripSample(2.0F, 6.0F, 6.0F),
                new GripSample(14.0F, 22.0F, -6.0F),
                new GripSample(-16.0F, 16.0F, 26.0F),
                new GripSample(-18.0F, 18.0F, 28.0F),
                0.012F, 0.016F, 0.008F, 2.8F
        ));

        // 6. ОЧАРОВАНИЕ (ENCHANTMENT) — AGGRESSIVE: взвод в сторону -> приказной взмах (не пересекая вторую руку)
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.ENCHANTMENT, false, 0.34F, 2.15F, 0.50F, 0.34F,
                new ArmSample(0.42F, -0.31F, -0.73F, 4.0F, 6.0F, 4.0F, -6.0F, 0.86F),
                new ArmSample(0.52F, -0.25F, -0.63F, 24.0F, -12.0F, -12.0F, -14.0F, 0.86F),
                new ArmSample(0.26F, -0.23F, -0.89F, -16.0F, 34.0F, 30.0F, 22.0F, 0.86F),
                new ArmSample(0.24F, -0.25F, -0.91F, -18.0F, 36.0F, 32.0F, 24.0F, 0.86F),
                new GripSample(4.0F, 4.0F, 2.0F),
                new GripSample(18.0F, -12.0F, -14.0F),
                new GripSample(-20.0F, 26.0F, 28.0F),
                new GripSample(-22.0F, 28.0F, 30.0F),
                0.020F, 0.018F, 0.012F, 4.2F
        ));

        // 7. ПРЕОБРАЗОВАНИЕ (TRANSMUTATION) — AGGRESSIVE: компактное сжатие -> резкий штопорный поворот посоха
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.TRANSMUTATION, false, 0.34F, 2.25F, 0.52F, 0.34F,
                new ArmSample(0.41F, -0.30F, -0.72F, 4.0F, 8.0F, 4.0F, -12.0F, 0.86F),
                new ArmSample(0.31F, -0.22F, -0.66F, 26.0F, 24.0F, -14.0F, -24.0F, 0.86F),
                new ArmSample(0.50F, -0.25F, -0.90F, -18.0F, -14.0F, 36.0F, 28.0F, 0.86F),
                new ArmSample(0.52F, -0.27F, -0.92F, -20.0F, -16.0F, 38.0F, 30.0F, 0.86F),
                new GripSample(2.0F, 4.0F, 4.0F),
                new GripSample(20.0F, 16.0F, -18.0F),
                new GripSample(-20.0F, -14.0F, 38.0F),
                new GripSample(-22.0F, -16.0F, 40.0F),
                0.016F, 0.020F, 0.010F, 4.0F
        ));

        // 8. ПРОРИЦАНИЕ (DIVINATION) — CALM от начала до конца (строго EASE_IN_OUT_SINE, без EXPO/BACK!)
        register(new FpSpellStaffOneHandProfile(
                MagicSchool.DIVINATION, true, 0.34F, 2.40F, 1.24F, 0.50F,
                new ArmSample(0.42F, -0.31F, -0.73F, 4.0F, 8.0F, 4.0F, 4.0F, 0.86F),
                new ArmSample(0.36F, -0.26F, -0.75F, 11.0F, 18.0F, -1.0F, 10.0F, 0.86F),
                new ArmSample(0.45F, -0.21F, -0.79F, -2.0F, 1.0F, 11.0F, 2.0F, 0.86F),
                new ArmSample(0.45F, -0.26F, -0.76F, 1.0F, 4.0F, 8.0F, 4.0F, 0.86F),
                new GripSample(2.0F, 2.0F, 2.0F),
                new GripSample(6.0F, 8.0F, -2.0F),
                new GripSample(-3.0F, -3.0F, 8.0F),
                new GripSample(0.0F, 0.0F, 5.0F),
                0.014F, 0.016F, 0.008F, 2.8F
        ));
    }

    private static void register(FpSpellStaffOneHandProfile profile) {
        PROFILES.put(profile.school, profile);
    }

    public static FpSpellStaffOneHandProfile get(MagicSchool school) {
        if (school == null) {
            return PROFILES.get(MagicSchool.EVOCATION);
        }
        return PROFILES.getOrDefault(school, PROFILES.get(MagicSchool.EVOCATION));
    }

    private FpSpellStaffOneHandProfile(
            MagicSchool school, boolean calmCast,
            float prepStartDuration, float prepLoopDuration, float castDuration, float castApexTime,
            ArmSample prepFocus, ArmSample windFocus, ArmSample apexFocus, ArmSample overFocus,
            GripSample prepGrip, GripSample windGrip, GripSample apexGrip, GripSample overGrip,
            float loopAmpX, float loopAmpY, float loopAmpZ, float loopRotDeg) {
        this.school = school;
        this.calmCast = calmCast;
        this.prepStartDuration = prepStartDuration;
        this.prepLoopDuration = prepLoopDuration;
        this.castDuration = castDuration;
        this.castApexTime = castApexTime;
        this.prepFocus = prepFocus;
        this.windFocus = windFocus;
        this.apexFocus = apexFocus;
        this.overFocus = overFocus;
        this.prepGrip = prepGrip;
        this.windGrip = windGrip;
        this.apexGrip = apexGrip;
        this.overGrip = overGrip;
        this.loopAmpX = loopAmpX;
        this.loopAmpY = loopAmpY;
        this.loopAmpZ = loopAmpZ;
        this.loopRotDeg = loopRotDeg;
    }

    public void samplePrepStart(float tNorm, ArmSample outFocus, GripSample outGrip) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        float blend;
        if (t < 0.26F) {
            blend = FpEasing.EASE_IN_BACK.eval(t / 0.26F) * 0.14F;
        } else if (t < 0.62F) {
            blend = Mth.lerp(FpEasing.EASE_OUT_EXPO.eval((t - 0.26F) / 0.36F), 0.14F, 1.12F);
        } else {
            blend = Mth.lerp(FpEasing.EASE_OUT_BACK.eval((t - 0.62F) / 0.38F), 1.12F, 1.00F);
        }
        FpSpellSchoolProfile.slerpSample(ENTRY_FOCUS_LOW, prepFocus, blend, outFocus);
        FpSpellStaffProfile.slerpGrip(ENTRY_GRIP_LOW, prepGrip, blend, outGrip);
    }

    public void samplePrepLoop(
            float continuousLoopTime,
            float cycleAmp,
            float cycleRollDeg,
            float organicNoise,
            float pitchTiltRad,
            ArmSample outFocus,
            GripSample outGrip) {
        // БАГФИКС: Скачок фазы на входе и на каждом обороте цикла PREP_LOOP.
        // ПРИЧИНА: Некратные частоты (1.37/0.73) умножались на сбрасываемый loopTime, а в t=0 не было огибающей 0->1.
        float loopFade = FpEasing.EASE_OUT_SINE.eval(Mth.clamp(continuousLoopTime / 0.28F, 0.0F, 1.0F));
        float w = (continuousLoopTime / prepLoopDuration) * Mth.TWO_PI;
        float s1 = Mth.sin(w);
        float s2 = Mth.sin(w * 1.37F + 0.85F);
        float c3 = Mth.cos(w * 0.73F + 1.40F);
        float sLag = Mth.sin(w * 1.37F + 0.25F);

        float posAmp = cycleAmp * loopFade;
        float tiltDeg = Mth.clamp(pitchTiltRad * RAD2DEG * 0.12F, -7.0F, 7.0F) * loopFade;
        outFocus.set(
                prepFocus.x + (-s1 * loopAmpX * 0.55F - organicNoise * 0.006F) * posAmp,
                Mth.clamp(prepFocus.y + (s2 * loopAmpY * 0.70F + c3 * loopAmpY * 0.25F) * posAmp, -0.44F, -0.18F),
                Mth.clamp(prepFocus.z + (c3 * loopAmpZ) * posAmp, -0.84F, -0.58F),
                prepFocus.pitch - s2 * loopRotDeg * 0.75F * loopFade + tiltDeg,
                prepFocus.yaw - s1 * loopRotDeg * 0.60F * loopFade,
                prepFocus.roll - (c3 * loopRotDeg * 0.55F + cycleRollDeg) * loopFade,
                prepFocus.pronation - (s2 * loopRotDeg * 0.90F + organicNoise * 2.0F) * loopFade,
                prepFocus.scale
        );
        outGrip.set(
                prepGrip.rx + sLag * loopRotDeg * 1.05F * loopFade + tiltDeg * 0.5F,
                prepGrip.ry + s1 * loopRotDeg * 0.75F * loopFade,
                prepGrip.rz + (c3 * loopRotDeg * 0.90F + cycleRollDeg * 0.7F) * loopFade
        );
    }

    public void sampleCast(float tNorm, ArmSample outFocus, GripSample outGrip) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        if (calmCast) {
            if (t < 0.25F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval(t / 0.25F);
                FpSpellSchoolProfile.slerpSample(prepFocus, windFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(prepGrip, windGrip, u, outGrip);
            } else if (t < 0.50F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.25F) / 0.25F);
                FpSpellSchoolProfile.slerpSample(windFocus, apexFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(windGrip, apexGrip, u, outGrip);
            } else if (t < 0.75F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.25F);
                FpSpellSchoolProfile.slerpSample(apexFocus, overFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(apexGrip, overGrip, u, outGrip);
            } else {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.75F) / 0.25F);
                FpSpellSchoolProfile.slerpSample(overFocus, prepFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(overGrip, prepGrip, u, outGrip);
            }
        } else {
            if (t < 0.20F) {
                float u = FpEasing.EASE_IN_BACK.eval(t / 0.20F);
                FpSpellSchoolProfile.slerpSample(prepFocus, windFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(prepGrip, windGrip, u, outGrip);
            } else if (t < 0.34F) {
                float u = FpEasing.EASE_OUT_EXPO.eval((t - 0.20F) / 0.14F);
                FpSpellSchoolProfile.slerpSample(windFocus, apexFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(windGrip, apexGrip, u, outGrip);
            } else if (t < 0.48F) {
                float u = FpEasing.HOLD_APEX.eval((t - 0.34F) / 0.14F);
                FpSpellSchoolProfile.slerpSample(apexFocus, overFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(apexGrip, overGrip, u, outGrip);
            } else {
                float u = FpEasing.EASE_IN_OUT_CUBIC.eval((t - 0.48F) / 0.52F);
                FpSpellSchoolProfile.slerpSample(overFocus, prepFocus, u, outFocus);
                FpSpellStaffProfile.slerpGrip(overGrip, prepGrip, u, outGrip);
            }
        }
    }
}
