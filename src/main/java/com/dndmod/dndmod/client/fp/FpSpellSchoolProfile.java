package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.spell.MagicSchool;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;

/**
 * Профили двуручных анимаций от первого лица и 3D-эффектов для всех 8 школ магии D&D
 * (стандарт Punchy! 2.5+ / 2.6 без фокусировки и без тряски камеры):
 * - Подготовка: первая фаза (PREP_START) агрессивная (EASE_IN_BACK -> EASE_OUT_EXPO -> EASE_OUT_BACK),
 *   затем спокойный органический цикл (PREP_LOOP) с полиритмией и LoopVariation.
 * - Каст: агрессивный от начала до конца у 6 школ (EVOCATION, CONJURATION, NECROMANCY, ABJURATION,
 *   ENCHANTMENT, TRANSMUTATION) и спокойный от начала до конца у ILLUSION и DIVINATION.
 *
 * Все координаты ArmSample хранятся в положительном полупространстве правой руки;
 * при рендере левой руки FpArmRenderer автоматически зеркалит x, yaw, roll и pronation через sideSign.
 */
public final class FpSpellSchoolProfile {

    public enum Phase {
        IDLE,
        PREP_START,
        PREP_LOOP,
        CAST,
        PREP_END
    }

    public enum VfxMotif {
        ORB_BURST,
        PORTAL_RINGS,
        PRISM_VEIL,
        SOUL_SIGIL,
        HEX_WARD,
        HYPNO_RINGS,
        ALCHEMY_OCT,
        ASTROLABE_EYE
    }

    public static final class ArmSample {
        public float x, y, z;
        public float pitch, yaw, roll, pronation;
        public float scale = 0.80F;

        public ArmSample() {
        }

        public ArmSample(float x, float y, float z, float pitch, float yaw, float roll, float pronation, float scale) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.pitch = pitch;
            this.yaw = yaw;
            this.roll = roll;
            this.pronation = pronation;
            this.scale = scale;
        }

        public void copyFrom(ArmSample other) {
            this.x = other.x;
            this.y = other.y;
            this.z = other.z;
            this.pitch = other.pitch;
            this.yaw = other.yaw;
            this.roll = other.roll;
            this.pronation = other.pronation;
            this.scale = other.scale;
        }

        public void set(float x, float y, float z, float pitch, float yaw, float roll, float pronation, float scale) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.pitch = pitch;
            this.yaw = yaw;
            this.roll = roll;
            this.pronation = pronation;
            this.scale = scale;
        }
    }

    private static final float DEG2RAD = (float) (Math.PI / 180.0);
    private static final float RAD2DEG = (float) (180.0 / Math.PI);

    // Временные кватернионы без аллокаций на каждый кадр
    private static final Quaternionf Q_A = new Quaternionf();
    private static final Quaternionf Q_B = new Quaternionf();
    private static final Vector3f EULER_OUT = new Vector3f();

    // Базовая низкая входная точка для агрессивного PREP_START (всегда выше TOO LOW!)
    private static final ArmSample ENTRY_LOW = new ArmSample(0.48F, -0.34F, -0.63F, -78.0F, 8.0F, -22.0F, -10.0F, 0.78F);

    public final MagicSchool school;
    public final boolean calmCast;
    public final float prepStartDuration;
    public final float prepLoopDuration;
    public final float castDuration;
    public final float castApexTime;
    public final VfxMotif motif;
    public final int colorPrimaryRgb;
    public final int colorSecondaryRgb;
    public final ParticleOptions apexParticlePrimary;
    public final ParticleOptions apexParticleSecondary;

    // Ключевые позы подготовки (база спокойного цикла) и каста (замах -> апекс -> перелёт -> возврат)
    public final ArmSample prepLeft, prepRight;
    public final ArmSample windLeft, windRight;
    public final ArmSample apexLeft, apexRight;
    public final ArmSample overLeft, overRight;
    // Частотный и амплитудный характер спокойного цикла
    public final float loopAmpX, loopAmpY, loopAmpZ, loopRotDeg;

    private static final Map<MagicSchool, FpSpellSchoolProfile> PROFILES = new EnumMap<>(MagicSchool.class);

    static {
        // 1. ВОПЛОЩЕНИЕ (EVOCATION) — AGGRESSIVE
        register(new FpSpellSchoolProfile(
                MagicSchool.EVOCATION, false, 0.34F, 2.20F, 0.50F, 0.34F,
                VfxMotif.ORB_BURST, 0xFF7A28, 0xFFD466,
                ParticleTypes.FLAME, ParticleTypes.SMALL_FLAME,
                new ArmSample(0.28F, -0.34F, -0.66F, -64.0F, 28.0F, -18.0F, 18.0F, 0.80F),
                new ArmSample(0.28F, -0.34F, -0.66F, -64.0F, 28.0F, -18.0F, 18.0F, 0.80F),
                new ArmSample(0.36F, -0.39F, -0.52F, -46.0F, 16.0F, -30.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.39F, -0.52F, -46.0F, 16.0F, -30.0F, 10.0F, 0.80F),
                new ArmSample(0.24F, -0.26F, -0.88F, -88.0F, 46.0F, 4.0F, 34.0F, 0.82F),
                new ArmSample(0.24F, -0.26F, -0.88F, -88.0F, 46.0F, 4.0F, 34.0F, 0.82F),
                new ArmSample(0.26F, -0.28F, -0.90F, -92.0F, 50.0F, 8.0F, 38.0F, 0.82F),
                new ArmSample(0.26F, -0.28F, -0.90F, -92.0F, 50.0F, 8.0F, 38.0F, 0.82F),
                0.018F, 0.022F, 0.014F, 4.2F
        ));

        // 2. ВЫЗОВ (CONJURATION) — AGGRESSIVE
        register(new FpSpellSchoolProfile(
                MagicSchool.CONJURATION, false, 0.34F, 2.30F, 0.52F, 0.34F,
                VfxMotif.PORTAL_RINGS, 0x6CE0FA, 0x9E8CFF,
                ParticleTypes.PORTAL, ParticleTypes.END_ROD,
                new ArmSample(0.34F, -0.39F, -0.66F, -62.0F, 22.0F, -10.0F, 12.0F, 0.79F),
                new ArmSample(0.30F, -0.24F, -0.68F, -70.0F, 30.0F, -24.0F, 22.0F, 0.79F),
                new ArmSample(0.22F, -0.44F, -0.58F, -76.0F, 42.0F, 6.0F, 18.0F, 0.80F),
                new ArmSample(0.18F, -0.14F, -0.60F, -48.0F, 48.0F, -38.0F, 12.0F, 0.80F),
                new ArmSample(0.50F, -0.32F, -0.82F, -76.0F, -2.0F, 16.0F, 34.0F, 0.82F),
                new ArmSample(0.50F, -0.28F, -0.84F, -84.0F, 2.0F, 2.0F, 30.0F, 0.82F),
                new ArmSample(0.53F, -0.34F, -0.84F, -80.0F, -6.0F, 18.0F, 36.0F, 0.82F),
                new ArmSample(0.53F, -0.30F, -0.86F, -88.0F, -2.0F, 4.0F, 32.0F, 0.82F),
                0.024F, 0.024F, 0.014F, 4.8F
        ));

        // 3. ИЛЛЮЗИЯ (ILLUSION) — CALM от начала до конца
        register(new FpSpellSchoolProfile(
                MagicSchool.ILLUSION, true, 0.34F, 2.40F, 1.22F, 0.50F,
                VfxMotif.PRISM_VEIL, 0xD68CFF, 0x8AD8FF,
                ParticleTypes.ENCHANT, ParticleTypes.END_ROD,
                new ArmSample(0.30F, -0.36F, -0.67F, -62.0F, 26.0F, -14.0F, 20.0F, 0.79F),
                new ArmSample(0.30F, -0.27F, -0.68F, -68.0F, 24.0F, -18.0F, -12.0F, 0.79F),
                new ArmSample(0.23F, -0.33F, -0.69F, -57.0F, 36.0F, -8.0F, 24.0F, 0.79F),
                new ArmSample(0.22F, -0.21F, -0.70F, -61.0F, 36.0F, -24.0F, -18.0F, 0.79F),
                new ArmSample(0.31F, -0.24F, -0.75F, -70.0F, 18.0F, -22.0F, 8.0F, 0.80F),
                new ArmSample(0.34F, -0.33F, -0.75F, -74.0F, 16.0F, -8.0F, -4.0F, 0.80F),
                new ArmSample(0.32F, -0.30F, -0.71F, -66.0F, 22.0F, -18.0F, 14.0F, 0.80F),
                new ArmSample(0.35F, -0.29F, -0.72F, -70.0F, 20.0F, -12.0F, -8.0F, 0.80F),
                0.022F, 0.020F, 0.012F, 4.4F
        ));

        // 4. НЕКРОМАНТИЯ (NECROMANCY) — AGGRESSIVE
        register(new FpSpellSchoolProfile(
                MagicSchool.NECROMANCY, false, 0.34F, 2.25F, 0.54F, 0.34F,
                VfxMotif.SOUL_SIGIL, 0x4AE87A, 0x1E6B42,
                ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL,
                new ArmSample(0.32F, -0.40F, -0.66F, -56.0F, 26.0F, -20.0F, -22.0F, 0.80F),
                new ArmSample(0.32F, -0.40F, -0.66F, -56.0F, 26.0F, -20.0F, -22.0F, 0.80F),
                new ArmSample(0.36F, -0.49F, -0.56F, -78.0F, 36.0F, -32.0F, -34.0F, 0.80F),
                new ArmSample(0.36F, -0.49F, -0.56F, -78.0F, 36.0F, -32.0F, -34.0F, 0.80F),
                new ArmSample(0.32F, -0.28F, -0.84F, -38.0F, 38.0F, 4.0F, 12.0F, 0.82F),
                new ArmSample(0.32F, -0.28F, -0.84F, -38.0F, 38.0F, 4.0F, 12.0F, 0.82F),
                new ArmSample(0.34F, -0.30F, -0.86F, -34.0F, 42.0F, 6.0F, 16.0F, 0.82F),
                new ArmSample(0.34F, -0.30F, -0.86F, -34.0F, 42.0F, 6.0F, 16.0F, 0.82F),
                0.016F, 0.026F, 0.012F, 4.0F
        ));

        // 5. ОГРАЖДЕНИЕ (ABJURATION) — AGGRESSIVE
        register(new FpSpellSchoolProfile(
                MagicSchool.ABJURATION, false, 0.34F, 2.20F, 0.50F, 0.34F,
                VfxMotif.HEX_WARD, 0x6BB8FF, 0xFFF0A8,
                ParticleTypes.GLOW, ParticleTypes.END_ROD,
                new ArmSample(0.24F, -0.36F, -0.64F, -68.0F, 42.0F, -10.0F, 26.0F, 0.80F),
                new ArmSample(0.30F, -0.30F, -0.66F, -66.0F, 26.0F, -16.0F, 18.0F, 0.80F),
                new ArmSample(0.14F, -0.40F, -0.58F, -56.0F, 56.0F, -24.0F, 20.0F, 0.80F),
                new ArmSample(0.18F, -0.32F, -0.54F, -50.0F, 48.0F, -26.0F, 14.0F, 0.80F),
                new ArmSample(0.24F, -0.29F, -0.86F, -82.0F, 54.0F, 6.0F, 36.0F, 0.82F),
                new ArmSample(0.24F, -0.24F, -0.88F, -82.0F, 42.0F, 2.0F, 34.0F, 0.82F),
                new ArmSample(0.26F, -0.30F, -0.88F, -84.0F, 58.0F, 8.0F, 38.0F, 0.82F),
                new ArmSample(0.26F, -0.26F, -0.90F, -84.0F, 46.0F, 4.0F, 36.0F, 0.82F),
                0.012F, 0.018F, 0.010F, 3.0F
        ));

        // 6. ОЧАРОВАНИЕ (ENCHANTMENT) — AGGRESSIVE
        register(new FpSpellSchoolProfile(
                MagicSchool.ENCHANTMENT, false, 0.34F, 2.15F, 0.50F, 0.34F,
                VfxMotif.HYPNO_RINGS, 0xFF7AC6, 0xFFD4EF,
                ParticleTypes.GLOW, ParticleTypes.ENCHANT,
                new ArmSample(0.30F, -0.36F, -0.66F, -64.0F, 24.0F, -12.0F, 18.0F, 0.79F),
                new ArmSample(0.30F, -0.29F, -0.68F, -66.0F, 26.0F, -20.0F, -8.0F, 0.79F),
                new ArmSample(0.24F, -0.38F, -0.58F, -52.0F, 34.0F, -4.0F, 14.0F, 0.80F),
                new ArmSample(0.40F, -0.23F, -0.58F, -46.0F, 8.0F, -34.0F, -20.0F, 0.80F),
                new ArmSample(0.36F, -0.32F, -0.78F, -76.0F, 8.0F, -22.0F, 28.0F, 0.81F),
                new ArmSample(0.16F, -0.21F, -0.84F, -86.0F, 56.0F, 8.0F, 22.0F, 0.82F),
                new ArmSample(0.38F, -0.34F, -0.80F, -78.0F, 6.0F, -24.0F, 30.0F, 0.81F),
                new ArmSample(0.14F, -0.23F, -0.86F, -88.0F, 60.0F, 10.0F, 26.0F, 0.82F),
                0.022F, 0.020F, 0.014F, 4.6F
        ));

        // 7. ПРЕОБРАЗОВАНИЕ (TRANSMUTATION) — AGGRESSIVE
        register(new FpSpellSchoolProfile(
                MagicSchool.TRANSMUTATION, false, 0.34F, 2.25F, 0.52F, 0.34F,
                VfxMotif.ALCHEMY_OCT, 0xFFB833, 0xFFE699,
                ParticleTypes.WAX_ON, ParticleTypes.ELECTRIC_SPARK,
                new ArmSample(0.24F, -0.40F, -0.66F, -64.0F, 34.0F, -10.0F, 28.0F, 0.79F),
                new ArmSample(0.24F, -0.24F, -0.66F, -66.0F, 32.0F, -20.0F, -26.0F, 0.79F),
                new ArmSample(0.16F, -0.46F, -0.60F, -80.0F, 44.0F, 4.0F, 36.0F, 0.80F),
                new ArmSample(0.16F, -0.14F, -0.60F, -44.0F, 44.0F, -34.0F, -36.0F, 0.80F),
                new ArmSample(0.34F, -0.34F, -0.84F, -48.0F, 12.0F, -30.0F, -28.0F, 0.82F),
                new ArmSample(0.34F, -0.24F, -0.84F, -88.0F, 10.0F, 14.0F, 30.0F, 0.82F),
                new ArmSample(0.36F, -0.36F, -0.86F, -44.0F, 10.0F, -34.0F, -32.0F, 0.82F),
                new ArmSample(0.36F, -0.26F, -0.86F, -92.0F, 8.0F, 16.0F, 34.0F, 0.82F),
                0.018F, 0.022F, 0.012F, 4.4F
        ));

        // 8. ПРОРИЦАНИЕ (DIVINATION) — CALM от начала до конца
        register(new FpSpellSchoolProfile(
                MagicSchool.DIVINATION, true, 0.34F, 2.40F, 1.24F, 0.50F,
                VfxMotif.ASTROLABE_EYE, 0xB8E8FF, 0xFFFFFF,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                new ArmSample(0.24F, -0.33F, -0.67F, -64.0F, 32.0F, -14.0F, 26.0F, 0.79F),
                new ArmSample(0.24F, -0.33F, -0.67F, -64.0F, 32.0F, -14.0F, 26.0F, 0.79F),
                new ArmSample(0.18F, -0.28F, -0.69F, -57.0F, 42.0F, -18.0F, 32.0F, 0.79F),
                new ArmSample(0.18F, -0.28F, -0.69F, -57.0F, 42.0F, -18.0F, 32.0F, 0.79F),
                new ArmSample(0.29F, -0.22F, -0.73F, -70.0F, 22.0F, -6.0F, 20.0F, 0.80F),
                new ArmSample(0.29F, -0.22F, -0.73F, -70.0F, 22.0F, -6.0F, 20.0F, 0.80F),
                new ArmSample(0.27F, -0.27F, -0.70F, -66.0F, 26.0F, -10.0F, 24.0F, 0.80F),
                new ArmSample(0.27F, -0.27F, -0.70F, -66.0F, 26.0F, -10.0F, 24.0F, 0.80F),
                0.016F, 0.018F, 0.010F, 3.2F
        ));
    }

    private static void register(FpSpellSchoolProfile profile) {
        PROFILES.put(profile.school, profile);
    }

    public static FpSpellSchoolProfile get(MagicSchool school) {
        if (school == null) {
            return PROFILES.get(MagicSchool.EVOCATION);
        }
        return PROFILES.getOrDefault(school, PROFILES.get(MagicSchool.EVOCATION));
    }

    private FpSpellSchoolProfile(
            MagicSchool school,
            boolean calmCast,
            float prepStartDuration,
            float prepLoopDuration,
            float castDuration,
            float castApexTime,
            VfxMotif motif,
            int colorPrimaryRgb,
            int colorSecondaryRgb,
            ParticleOptions apexParticlePrimary,
            ParticleOptions apexParticleSecondary,
            ArmSample prepLeft, ArmSample prepRight,
            ArmSample windLeft, ArmSample windRight,
            ArmSample apexLeft, ArmSample apexRight,
            ArmSample overLeft, ArmSample overRight,
            float loopAmpX, float loopAmpY, float loopAmpZ, float loopRotDeg) {
        this.school = school;
        this.calmCast = calmCast;
        this.prepStartDuration = prepStartDuration;
        this.prepLoopDuration = prepLoopDuration;
        this.castDuration = castDuration;
        this.castApexTime = castApexTime;
        this.motif = motif;
        this.colorPrimaryRgb = colorPrimaryRgb;
        this.colorSecondaryRgb = colorSecondaryRgb;
        this.apexParticlePrimary = apexParticlePrimary;
        this.apexParticleSecondary = apexParticleSecondary;
        this.prepLeft = prepLeft;
        this.prepRight = prepRight;
        this.windLeft = windLeft;
        this.windRight = windRight;
        this.apexLeft = apexLeft;
        this.apexRight = apexRight;
        this.overLeft = overLeft;
        this.overRight = overRight;
        this.loopAmpX = loopAmpX;
        this.loopAmpY = loopAmpY;
        this.loopAmpZ = loopAmpZ;
        this.loopRotDeg = loopRotDeg;
    }

    /**
     * Подготовка — агрессивный старт (EASE_IN_BACK -> EASE_OUT_EXPO -> EASE_OUT_BACK),
     * выходящий ровно в базовую стойку PREP_LOOP школы без шва.
     */
    public void samplePrepStart(float tNorm, ArmSample outLeft, ArmSample outRight) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        float blend;
        if (t < 0.24F) {
            float u = FpEasing.EASE_IN_BACK.eval(t / 0.24F);
            blend = u * 0.14F;
        } else if (t < 0.66F) {
            float u = FpEasing.EASE_OUT_EXPO.eval((t - 0.24F) / 0.42F);
            blend = Mth.lerp(u, 0.14F, 1.12F);
        } else {
            float u = FpEasing.EASE_OUT_BACK.eval((t - 0.66F) / 0.34F);
            blend = Mth.lerp(u, 1.12F, 1.00F);
        }
        slerpSample(ENTRY_LOW, prepLeft, blend, outLeft);
        slerpSample(ENTRY_LOW, prepRight, blend, outRight);
    }

    /**
     * Подготовка — спокойный органический цикл (CALM) с полиритмией (1.00 / 1.37 / 0.73),
     * 3-гармоническим organicNoise и параметрами LoopVariation против эффекта «GIF».
     */
    public void samplePrepLoop(
            float continuousLoopTime,
            float cycleAmp,
            float cycleRollDeg,
            float organicNoise,
            float pitchTiltRad,
            ArmSample outLeft,
            ArmSample outRight) {
        // БАГФИКС: Скачок фазы на входе и на каждом обороте цикла PREP_LOOP.
        // ПРИЧИНА: Некратные частоты (1.37/0.73) умножались на сбрасываемый loopTime, а в t=0 не было огибающей 0->1.
        float loopFade = FpEasing.EASE_OUT_SINE.eval(Mth.clamp(continuousLoopTime / 0.28F, 0.0F, 1.0F));
        float w = (continuousLoopTime / prepLoopDuration) * Mth.TWO_PI;
        float s1 = Mth.sin(w);
        float s2 = Mth.sin(w * 1.37F + 0.85F);
        float c3 = Mth.cos(w * 0.73F + 1.40F);

        float amp = cycleAmp * loopFade;
        float lX = (s1 * loopAmpX * 0.65F + organicNoise * 0.008F) * amp;
        float lY = (s2 * loopAmpY * 0.75F + c3 * loopAmpY * 0.25F) * amp;
        float lZ = (c3 * loopAmpZ) * amp;
        float rX = (-s1 * loopAmpX * 0.60F - organicNoise * 0.008F) * amp;
        float rY = (Mth.sin(w * 1.37F + 2.05F) * loopAmpY * 0.75F - c3 * loopAmpY * 0.25F) * amp;
        float rZ = (Mth.cos(w * 0.73F + 2.80F) * loopAmpZ) * amp;

        float tiltDeg = Mth.clamp(pitchTiltRad * RAD2DEG * 0.14F, -8.0F, 8.0F) * loopFade;
        outLeft.set(
                prepLeft.x + lX,
                Mth.clamp(prepLeft.y + lY, -0.46F, -0.16F),
                Mth.clamp(prepLeft.z + lZ, -0.82F, -0.52F),
                prepLeft.pitch + s2 * loopRotDeg * loopFade + tiltDeg,
                prepLeft.yaw + s1 * loopRotDeg * 0.8F * loopFade,
                prepLeft.roll + (c3 * loopRotDeg * 0.7F + cycleRollDeg) * loopFade,
                prepLeft.pronation + (s2 * loopRotDeg * 1.2F + organicNoise * 2.5F) * loopFade,
                prepLeft.scale
        );
        outRight.set(
                prepRight.x + rX,
                Mth.clamp(prepRight.y + rY, -0.46F, -0.16F),
                Mth.clamp(prepRight.z + rZ, -0.82F, -0.52F),
                prepRight.pitch - s2 * loopRotDeg * loopFade + tiltDeg,
                prepRight.yaw - s1 * loopRotDeg * 0.8F * loopFade,
                prepRight.roll - (c3 * loopRotDeg * 0.7F + cycleRollDeg) * loopFade,
                prepRight.pronation - (s2 * loopRotDeg * 1.2F + organicNoise * 2.5F) * loopFade,
                prepRight.scale
        );
    }

    /**
     * Каст:
     * - Для 6 агрессивных школ: EASE_IN_BACK -> EASE_OUT_EXPO -> HOLD_APEX -> EASE_IN_OUT_CUBIC.
     * - Для DIVINATION и ILLUSION: строго EASE_IN_OUT_SINE (без EXPO/Elastic/Back!).
     */
    public void sampleCast(float tNorm, ArmSample outLeft, ArmSample outRight) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        if (calmCast) {
            if (t < 0.25F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval(t / 0.25F);
                slerpSample(prepLeft, windLeft, u, outLeft);
                slerpSample(prepRight, windRight, u, outRight);
            } else if (t < 0.50F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.25F) / 0.25F);
                slerpSample(windLeft, apexLeft, u, outLeft);
                slerpSample(windRight, apexRight, u, outRight);
            } else if (t < 0.75F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.25F);
                slerpSample(apexLeft, overLeft, u, outLeft);
                slerpSample(apexRight, overRight, u, outRight);
            } else {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.75F) / 0.25F);
                slerpSample(overLeft, prepLeft, u, outLeft);
                slerpSample(overRight, prepRight, u, outRight);
            }
        } else {
            if (t < 0.20F) {
                float u = FpEasing.EASE_IN_BACK.eval(t / 0.20F);
                slerpSample(prepLeft, windLeft, u, outLeft);
                slerpSample(prepRight, windRight, u, outRight);
            } else if (t < 0.34F) {
                float u = FpEasing.EASE_OUT_EXPO.eval((t - 0.20F) / 0.14F);
                slerpSample(windLeft, apexLeft, u, outLeft);
                slerpSample(windRight, apexRight, u, outRight);
            } else if (t < 0.48F) {
                float u = FpEasing.HOLD_APEX.eval((t - 0.34F) / 0.14F);
                slerpSample(apexLeft, overLeft, u, outLeft);
                slerpSample(apexRight, overRight, u, outRight);
            } else {
                float u = FpEasing.EASE_IN_OUT_CUBIC.eval((t - 0.48F) / 0.52F);
                slerpSample(overLeft, prepLeft, u, outLeft);
                slerpSample(overRight, prepRight, u, outRight);
            }
        }
    }

    /**
     * Интенсивность свечения 3D-эффекта между руками (0..1.8).
     */
    public float sampleVfxIntensity(Phase phase, float tNorm) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        return switch (phase) {
            case IDLE -> 0.0F;
            case PREP_START -> FpEasing.EASE_OUT_EXPO.eval(t) * 0.85F;
            case PREP_LOOP -> 0.82F + 0.12F * Mth.sin(t * Mth.TWO_PI);
            case CAST -> {
                if (calmCast) {
                    if (t < 0.50F) {
                        yield Mth.lerp(FpEasing.EASE_IN_OUT_SINE.eval(t / 0.50F), 0.85F, 1.45F);
                    }
                    yield Mth.lerp(FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.50F), 1.45F, 0.80F);
                }
                if (t < 0.20F) {
                    yield Mth.lerp(t / 0.20F, 0.85F, 1.15F);
                } else if (t < 0.36F) {
                    yield Mth.lerp(FpEasing.EASE_OUT_EXPO.eval((t - 0.20F) / 0.16F), 1.15F, 1.80F);
                } else {
                    yield Mth.lerp(FpEasing.EASE_OUT_CUBIC.eval((t - 0.36F) / 0.64F), 1.80F, 0.80F);
                }
            }
            case PREP_END -> (1.0F - FpEasing.EASE_IN_OUT_SINE.eval(t)) * 0.80F;
        };
    }

    public static void slerpSample(ArmSample a, ArmSample b, float tRaw, ArmSample out) {
        float t = tRaw;
        out.x = a.x + (b.x - a.x) * t;
        out.y = a.y + (b.y - a.y) * t;
        out.z = a.z + (b.z - a.z) * t;
        out.scale = a.scale + (b.scale - a.scale) * t;
        out.pronation = a.pronation + (b.pronation - a.pronation) * t;

        float tc = Mth.clamp(t, 0.0F, 1.0F);
        Q_A.identity().rotationYXZ(a.yaw * DEG2RAD, a.pitch * DEG2RAD, a.roll * DEG2RAD);
        Q_B.identity().rotationYXZ(b.yaw * DEG2RAD, b.pitch * DEG2RAD, b.roll * DEG2RAD);
        if (Q_A.dot(Q_B) < 0.0F) {
            Q_B.mul(-1.0F);
        }
        Q_A.slerp(Q_B, tc);
        Q_A.getEulerAnglesYXZ(EULER_OUT);
        out.yaw = EULER_OUT.y * RAD2DEG;
        out.pitch = EULER_OUT.x * RAD2DEG;
        out.roll = EULER_OUT.z * RAD2DEG;
    }
}
