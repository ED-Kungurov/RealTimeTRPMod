package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.item.LuteItem;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.MagicSchool;
import com.dndmod.dndmod.spell.Spell;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;

/**
 * Профили анимаций от первого лица для всех 8 школ магии D&D с посохом/жезлом-фокусировкой
 * в одной руке и пустой второй рукой (стандарт Punchy! 2.5+ / 2.6, Camera Lock 0.0°):
 * - Все позы заданы в каноническом пространстве ПРАВОЙ руки с фокусировкой (focusArm = RIGHT, freeArm = LEFT).
 * - При держании фокусировки в ЛЕВОЙ руке FpSpellCastController автоматически отражает все позы,
 *   itemgrip и точку VFX по горизонтали (focusSideSign = -1.0F).
 * - Лютня (LuteItem) намеренно исключена — для барда будут отдельные анимации.
 */
public final class FpSpellStaffProfile {

    /**
     * Независимый 4-й канал itemgrip (поворот запястья/наконечника посоха вокруг рукояти).
     */
    public static final class GripSample {
        public float rx, ry, rz;

        public GripSample() {
        }

        public GripSample(float rx, float ry, float rz) {
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
        }

        public void copyFrom(GripSample other) {
            this.rx = other.rx;
            this.ry = other.ry;
            this.rz = other.rz;
        }

        public void set(float rx, float ry, float rz) {
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
        }
    }

    private static final float DEG2RAD = (float) (Math.PI / 180.0);
    private static final float RAD2DEG = (float) (180.0 / Math.PI);

    // Временные кватернионы без аллокаций на каждый кадр
    private static final Quaternionf Q_A = new Quaternionf();
    private static final Quaternionf Q_B = new Quaternionf();
    private static final Vector3f EULER_OUT = new Vector3f();

    // Базовая низкая входная поза для агрессивного PREP_START (всегда выше линии TOO LOW)
    private static final ArmSample ENTRY_FOCUS_LOW = new ArmSample(0.46F, -0.36F, -0.68F, -14.0F, -10.0F, -8.0F, -8.0F, 0.86F);
    private static final GripSample ENTRY_GRIP_LOW = new GripSample(-10.0F, -6.0F, -6.0F);
    private static final ArmSample ENTRY_FREE_LOW = new ArmSample(0.48F, -0.37F, -0.64F, -78.0F, 8.0F, -22.0F, -10.0F, 0.78F);

    public final MagicSchool school;
    public final boolean calmCast;
    public final float prepStartDuration;
    public final float prepLoopDuration;
    public final float castDuration;
    public final float castApexTime;

    // Ключевые позы в пространстве focusArm = RIGHT (pivot фокусировки (0, -0.18, 0.28), как в FpHandRenderHandler)
    public final ArmSample prepFocus, windFocus, apexFocus, overFocus;
    public final GripSample prepGrip, windGrip, apexGrip, overGrip;
    // Позы свободной пустой руки (передаются напрямую в FpArmRenderer.renderArm)
    public final ArmSample prepFree, windFree, apexFree, overFree;

    public final float loopAmpX, loopAmpY, loopAmpZ, loopRotDeg;

    private static final Map<MagicSchool, FpSpellStaffProfile> PROFILES = new EnumMap<>(MagicSchool.class);

    static {
        // 1. ВОПЛОЩЕНИЕ (EVOCATION) — AGGRESSIVE: копьё огня/энергии вперёд + хлёсткий кивок наконечника + толчок свободной рукой
        register(new FpSpellStaffProfile(
                MagicSchool.EVOCATION, false, 0.34F, 2.25F, 0.50F, 0.34F,
                new ArmSample(0.39F, -0.32F, -0.73F, 4.0F, 8.0F, 4.0F, 4.0F, 0.86F),
                new ArmSample(0.47F, -0.28F, -0.59F, 26.0F, -6.0F, -10.0F, -4.0F, 0.86F),
                new ArmSample(0.27F, -0.26F, -0.95F, -22.0F, 28.0F, 22.0F, 18.0F, 0.86F),
                new ArmSample(0.25F, -0.28F, -0.97F, -26.0F, 32.0F, 26.0F, 22.0F, 0.86F),
                new GripSample(5.0F, 4.0F, 4.0F),
                new GripSample(23.0F, -4.0F, -6.0F),
                new GripSample(-23.0F, 18.0F, 20.0F),
                new GripSample(-27.0F, 22.0F, 24.0F),
                new ArmSample(0.30F, -0.34F, -0.66F, -64.0F, 28.0F, -18.0F, 18.0F, 0.80F),
                new ArmSample(0.36F, -0.38F, -0.54F, -48.0F, 18.0F, -28.0F, 10.0F, 0.80F),
                new ArmSample(0.20F, -0.26F, -0.84F, -86.0F, 44.0F, 4.0F, 34.0F, 0.82F),
                new ArmSample(0.18F, -0.28F, -0.86F, -90.0F, 48.0F, 6.0F, 36.0F, 0.82F),
                0.016F, 0.020F, 0.012F, 3.8F
        ));

        // 2. ВЫЗОВ (CONJURATION) — AGGRESSIVE: дуга открытия портала посохом + якорная свободная рука
        register(new FpSpellStaffProfile(
                MagicSchool.CONJURATION, false, 0.34F, 2.30F, 0.52F, 0.34F,
                new ArmSample(0.38F, -0.29F, -0.73F, 6.0F, 10.0F, 2.0F, 6.0F, 0.86F),
                new ArmSample(0.24F, -0.17F, -0.65F, 28.0F, 34.0F, -16.0F, -10.0F, 0.86F),
                new ArmSample(0.54F, -0.23F, -0.89F, -12.0F, -16.0F, 30.0F, 22.0F, 0.86F),
                new ArmSample(0.56F, -0.25F, -0.91F, -16.0F, -20.0F, 32.0F, 24.0F, 0.86F),
                new GripSample(6.0F, 4.0F, 2.0F),
                new GripSample(22.0F, 18.0F, -16.0F),
                new GripSample(-16.0F, -14.0F, 30.0F),
                new GripSample(-20.0F, -18.0F, 34.0F),
                new ArmSample(0.34F, -0.39F, -0.66F, -62.0F, 22.0F, -10.0F, 12.0F, 0.79F),
                new ArmSample(0.24F, -0.43F, -0.60F, -74.0F, 40.0F, 4.0F, 18.0F, 0.80F),
                new ArmSample(0.48F, -0.35F, -0.80F, -74.0F, -2.0F, 14.0F, 32.0F, 0.82F),
                new ArmSample(0.50F, -0.37F, -0.82F, -76.0F, -6.0F, 16.0F, 34.0F, 0.82F),
                0.022F, 0.022F, 0.012F, 4.2F
        ));

        // 3. ИЛЛЮЗИЯ (ILLUSION) — CALM от начала до конца (строго EASE_IN_OUT_SINE, без EXPO/BACK!)
        register(new FpSpellStaffProfile(
                MagicSchool.ILLUSION, true, 0.34F, 2.40F, 1.22F, 0.50F,
                new ArmSample(0.40F, -0.31F, -0.73F, 4.0F, 8.0F, 4.0F, 0.0F, 0.86F),
                new ArmSample(0.33F, -0.25F, -0.75F, 11.0F, 19.0F, -1.0F, -6.0F, 0.86F),
                new ArmSample(0.44F, -0.21F, -0.79F, -2.0F, 1.0F, 11.0F, 8.0F, 0.86F),
                new ArmSample(0.44F, -0.26F, -0.76F, 1.0F, 4.0F, 8.0F, 4.0F, 0.86F),
                new GripSample(2.0F, 2.0F, 2.0F),
                new GripSample(7.0F, 9.0F, -4.0F),
                new GripSample(-4.0F, -4.0F, 9.0F),
                new GripSample(-1.0F, -1.0F, 6.0F),
                new ArmSample(0.31F, -0.35F, -0.67F, -62.0F, 26.0F, -14.0F, 20.0F, 0.79F),
                new ArmSample(0.23F, -0.31F, -0.69F, -57.0F, 36.0F, -8.0F, 24.0F, 0.79F),
                new ArmSample(0.31F, -0.24F, -0.73F, -68.0F, 19.0F, -21.0F, 10.0F, 0.80F),
                new ArmSample(0.33F, -0.29F, -0.70F, -65.0F, 22.0F, -18.0F, 14.0F, 0.80F),
                0.020F, 0.018F, 0.010F, 3.8F
        ));

        // 4. НЕКРОМАНТИЯ (NECROMANCY) — AGGRESSIVE: низкое погружение посоха-косы -> резкий рывок вверх
        register(new FpSpellStaffProfile(
                MagicSchool.NECROMANCY, false, 0.34F, 2.25F, 0.54F, 0.34F,
                new ArmSample(0.40F, -0.36F, -0.72F, -6.0F, 6.0F, 0.0F, -10.0F, 0.86F),
                new ArmSample(0.44F, -0.45F, -0.62F, -28.0F, 18.0F, -14.0F, -22.0F, 0.86F),
                new ArmSample(0.38F, -0.24F, -0.90F, 16.0F, 22.0F, 22.0F, 14.0F, 0.86F),
                new ArmSample(0.40F, -0.26F, -0.92F, 20.0F, 24.0F, 24.0F, 18.0F, 0.86F),
                new GripSample(-4.0F, 2.0F, -2.0F),
                new GripSample(-24.0F, 12.0F, -16.0F),
                new GripSample(20.0F, 16.0F, 18.0F),
                new GripSample(24.0F, 18.0F, 22.0F),
                new ArmSample(0.32F, -0.40F, -0.66F, -56.0F, 26.0F, -20.0F, -22.0F, 0.80F),
                new ArmSample(0.34F, -0.48F, -0.58F, -74.0F, 38.0F, -30.0F, -34.0F, 0.80F),
                new ArmSample(0.30F, -0.29F, -0.82F, -38.0F, 40.0F, 2.0F, 12.0F, 0.82F),
                new ArmSample(0.32F, -0.31F, -0.84F, -34.0F, 42.0F, 4.0F, 14.0F, 0.82F),
                0.015F, 0.024F, 0.010F, 3.6F
        ));

        // 5. ОГРАЖДЕНИЕ (ABJURATION) — AGGRESSIVE: диагональная стойка -> жёсткий толчок барьера вперёд
        register(new FpSpellStaffProfile(
                MagicSchool.ABJURATION, false, 0.34F, 2.20F, 0.50F, 0.34F,
                new ArmSample(0.38F, -0.32F, -0.71F, 2.0F, 12.0F, 6.0F, 8.0F, 0.86F),
                new ArmSample(0.24F, -0.30F, -0.59F, 18.0F, 34.0F, -4.0F, 12.0F, 0.86F),
                new ArmSample(0.32F, -0.24F, -0.93F, -14.0F, 26.0F, 24.0F, 20.0F, 0.86F),
                new ArmSample(0.34F, -0.26F, -0.95F, -16.0F, 28.0F, 26.0F, 22.0F, 0.86F),
                new GripSample(2.0F, 6.0F, 6.0F),
                new GripSample(14.0F, 22.0F, -6.0F),
                new GripSample(-16.0F, 16.0F, 26.0F),
                new GripSample(-18.0F, 18.0F, 28.0F),
                new ArmSample(0.26F, -0.35F, -0.64F, -68.0F, 40.0F, -10.0F, 24.0F, 0.80F),
                new ArmSample(0.14F, -0.38F, -0.58F, -56.0F, 54.0F, -24.0F, 18.0F, 0.80F),
                new ArmSample(0.20F, -0.28F, -0.82F, -82.0F, 52.0F, 6.0F, 34.0F, 0.82F),
                new ArmSample(0.22F, -0.30F, -0.84F, -84.0F, 54.0F, 8.0F, 36.0F, 0.82F),
                0.012F, 0.016F, 0.008F, 2.8F
        ));

        // 6. ОЧАРОВАНИЕ (ENCHANTMENT) — AGGRESSIVE: взвод в сторону -> хлёсткий приказной взмах поперёк экрана
        register(new FpSpellStaffProfile(
                MagicSchool.ENCHANTMENT, false, 0.34F, 2.15F, 0.50F, 0.34F,
                new ArmSample(0.40F, -0.31F, -0.73F, 4.0F, 6.0F, 4.0F, -6.0F, 0.86F),
                new ArmSample(0.50F, -0.25F, -0.63F, 24.0F, -12.0F, -12.0F, -14.0F, 0.86F),
                new ArmSample(0.22F, -0.23F, -0.89F, -16.0F, 36.0F, 30.0F, 22.0F, 0.86F),
                new ArmSample(0.20F, -0.25F, -0.91F, -18.0F, 38.0F, 32.0F, 24.0F, 0.86F),
                new GripSample(4.0F, 4.0F, 2.0F),
                new GripSample(18.0F, -12.0F, -14.0F),
                new GripSample(-20.0F, 26.0F, 28.0F),
                new GripSample(-22.0F, 28.0F, 30.0F),
                new ArmSample(0.30F, -0.36F, -0.66F, -64.0F, 24.0F, -12.0F, 18.0F, 0.79F),
                new ArmSample(0.26F, -0.38F, -0.58F, -52.0F, 34.0F, -4.0F, 14.0F, 0.80F),
                new ArmSample(0.36F, -0.32F, -0.78F, -76.0F, 8.0F, -22.0F, 28.0F, 0.81F),
                new ArmSample(0.38F, -0.34F, -0.80F, -78.0F, 6.0F, -24.0F, 30.0F, 0.81F),
                0.020F, 0.018F, 0.012F, 4.2F
        ));

        // 7. ПРЕОБРАЗОВАНИЕ (TRANSMUTATION) — AGGRESSIVE: сжатие над ладонью -> резкий встречный поворот посоха
        register(new FpSpellStaffProfile(
                MagicSchool.TRANSMUTATION, false, 0.34F, 2.25F, 0.52F, 0.34F,
                new ArmSample(0.39F, -0.30F, -0.72F, 4.0F, 8.0F, 4.0F, -12.0F, 0.86F),
                new ArmSample(0.27F, -0.22F, -0.66F, 26.0F, 24.0F, -14.0F, -24.0F, 0.86F),
                new ArmSample(0.47F, -0.25F, -0.90F, -18.0F, -16.0F, 36.0F, 28.0F, 0.86F),
                new ArmSample(0.49F, -0.27F, -0.92F, -20.0F, -18.0F, 38.0F, 30.0F, 0.86F),
                new GripSample(2.0F, 4.0F, 4.0F),
                new GripSample(20.0F, 16.0F, -18.0F),
                new GripSample(-20.0F, -14.0F, 38.0F),
                new GripSample(-22.0F, -16.0F, 40.0F),
                new ArmSample(0.26F, -0.40F, -0.66F, -64.0F, 34.0F, -10.0F, 28.0F, 0.79F),
                new ArmSample(0.16F, -0.46F, -0.60F, -80.0F, 44.0F, 4.0F, 36.0F, 0.80F),
                new ArmSample(0.34F, -0.34F, -0.82F, -48.0F, 12.0F, -30.0F, -28.0F, 0.82F),
                new ArmSample(0.36F, -0.36F, -0.84F, -44.0F, 10.0F, -34.0F, -32.0F, 0.82F),
                0.016F, 0.020F, 0.010F, 4.0F
        ));

        // 8. ПРОРИЦАНИЕ (DIVINATION) — CALM от начала до конца (строго EASE_IN_OUT_SINE, без EXPO/BACK!)
        register(new FpSpellStaffProfile(
                MagicSchool.DIVINATION, true, 0.34F, 2.40F, 1.24F, 0.50F,
                new ArmSample(0.40F, -0.31F, -0.73F, 4.0F, 8.0F, 4.0F, 4.0F, 0.86F),
                new ArmSample(0.34F, -0.26F, -0.75F, 11.0F, 18.0F, -1.0F, 10.0F, 0.86F),
                new ArmSample(0.43F, -0.21F, -0.79F, -2.0F, 1.0F, 11.0F, 2.0F, 0.86F),
                new ArmSample(0.43F, -0.26F, -0.76F, 1.0F, 4.0F, 8.0F, 4.0F, 0.86F),
                new GripSample(2.0F, 2.0F, 2.0F),
                new GripSample(6.0F, 8.0F, -2.0F),
                new GripSample(-3.0F, -3.0F, 8.0F),
                new GripSample(0.0F, 0.0F, 5.0F),
                new ArmSample(0.28F, -0.33F, -0.67F, -64.0F, 32.0F, -14.0F, 26.0F, 0.79F),
                new ArmSample(0.20F, -0.28F, -0.69F, -58.0F, 42.0F, -18.0F, 32.0F, 0.79F),
                new ArmSample(0.30F, -0.23F, -0.73F, -68.0F, 22.0F, -6.0F, 20.0F, 0.80F),
                new ArmSample(0.30F, -0.28F, -0.70F, -65.0F, 26.0F, -10.0F, 24.0F, 0.80F),
                0.014F, 0.016F, 0.008F, 2.8F
        ));
    }

    private static void register(FpSpellStaffProfile profile) {
        PROFILES.put(profile.school, profile);
    }

    public static FpSpellStaffProfile get(MagicSchool school) {
        if (school == null) {
            return PROFILES.get(MagicSchool.EVOCATION);
        }
        return PROFILES.getOrDefault(school, PROFILES.get(MagicSchool.EVOCATION));
    }

    /**
     * Проверяет, относится ли предмет к посохам/жезлам-фокусировкам (лютня барда намеренно исключена).
     */
    public static boolean isStaffFocus(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof LuteItem || stack.is(ModItems.LUTE.get())) {
            return false;
        }
        if (stack.is(ModItems.QUARTERSTAFF.get())
                || stack.is(ModItems.MAGIC_WAND.get())
                || stack.is(ModItems.PILLAGER_MAGIC_WAND.get())
                || stack.is(ModItems.VILLAGER_MAGIC_WAND.get())) {
            return true;
        }
        return Spell.isSpellcastingFocus(stack);
    }

    /**
     * Локальное смещение наконечника посоха/жезла относительно рукояти в пространстве focusArm = RIGHT.
     * Для левой руки ось X зеркалится через focusSideSign.
     */
    public static void writeTipOffsetLocal(ItemStack stack, Vector3f out) {
        if (stack != null && stack.is(ModItems.QUARTERSTAFF.get())) {
            // Длинный боевой посох (scale 1.36 в quarterstaff.json)
            out.set(0.07F, 0.38F, -0.32F);
        } else {
            // Жезлы / палочки
            out.set(0.07F, 0.25F, -0.21F);
        }
    }

    private FpSpellStaffProfile(
            MagicSchool school, boolean calmCast,
            float prepStartDuration, float prepLoopDuration, float castDuration, float castApexTime,
            ArmSample prepFocus, ArmSample windFocus, ArmSample apexFocus, ArmSample overFocus,
            GripSample prepGrip, GripSample windGrip, GripSample apexGrip, GripSample overGrip,
            ArmSample prepFree, ArmSample windFree, ArmSample apexFree, ArmSample overFree,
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
        this.prepFree = prepFree;
        this.windFree = windFree;
        this.apexFree = apexFree;
        this.overFree = overFree;
        this.loopAmpX = loopAmpX;
        this.loopAmpY = loopAmpY;
        this.loopAmpZ = loopAmpZ;
        this.loopRotDeg = loopRotDeg;
    }

    public void samplePrepStart(float tNorm, ArmSample outFocus, GripSample outGrip, ArmSample outFree) {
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
        slerpGrip(ENTRY_GRIP_LOW, prepGrip, blend, outGrip);
        FpSpellSchoolProfile.slerpSample(ENTRY_FREE_LOW, prepFree, blend, outFree);
    }

    public void samplePrepLoop(
            float continuousLoopTime,
            float cycleAmp,
            float cycleRollDeg,
            float organicNoise,
            float pitchTiltRad,
            ArmSample outFocus,
            GripSample outGrip,
            ArmSample outFree) {
        // БАГФИКС: Скачок фазы на входе и на каждом обороте цикла PREP_LOOP.
        // ПРИЧИНА: Некратные частоты (1.37/0.73) умножались на сбрасываемый loopTime, а в t=0 не было огибающей 0->1.
        float loopFade = FpEasing.EASE_OUT_SINE.eval(Mth.clamp(continuousLoopTime / 0.28F, 0.0F, 1.0F));
        float w = (continuousLoopTime / prepLoopDuration) * Mth.TWO_PI;
        float s1 = Mth.sin(w);
        float s2 = Mth.sin(w * 1.37F + 0.85F);
        float c3 = Mth.cos(w * 0.73F + 1.40F);
        float sLag = Mth.sin(w * 1.37F + 0.25F); // запаздывание кисти itemgrip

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
        outFree.set(
                prepFree.x + (s1 * loopAmpX * 0.70F + organicNoise * 0.008F) * posAmp,
                Mth.clamp(prepFree.y + (Mth.sin(w * 1.37F + 2.05F) * loopAmpY * 0.75F - c3 * loopAmpY * 0.25F) * posAmp, -0.46F, -0.18F),
                Mth.clamp(prepFree.z + (c3 * loopAmpZ) * posAmp, -0.82F, -0.52F),
                prepFree.pitch + s2 * loopRotDeg * loopFade + tiltDeg,
                prepFree.yaw + s1 * loopRotDeg * 0.80F * loopFade,
                prepFree.roll + (c3 * loopRotDeg * 0.70F + cycleRollDeg) * loopFade,
                prepFree.pronation + (s2 * loopRotDeg * 1.10F + organicNoise * 2.2F) * loopFade,
                prepFree.scale
        );
    }

    public void sampleCast(float tNorm, ArmSample outFocus, GripSample outGrip, ArmSample outFree) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        if (calmCast) {
            if (t < 0.25F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval(t / 0.25F);
                interpStage(prepFocus, windFocus, prepGrip, windGrip, prepFree, windFree, u, outFocus, outGrip, outFree);
            } else if (t < 0.50F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.25F) / 0.25F);
                interpStage(windFocus, apexFocus, windGrip, apexGrip, windFree, apexFree, u, outFocus, outGrip, outFree);
            } else if (t < 0.75F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.25F);
                interpStage(apexFocus, overFocus, apexGrip, overGrip, apexFree, overFree, u, outFocus, outGrip, outFree);
            } else {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.75F) / 0.25F);
                interpStage(overFocus, prepFocus, overGrip, prepGrip, overFree, prepFree, u, outFocus, outGrip, outFree);
            }
        } else {
            if (t < 0.20F) {
                float u = FpEasing.EASE_IN_BACK.eval(t / 0.20F);
                interpStage(prepFocus, windFocus, prepGrip, windGrip, prepFree, windFree, u, outFocus, outGrip, outFree);
            } else if (t < 0.34F) {
                float u = FpEasing.EASE_OUT_EXPO.eval((t - 0.20F) / 0.14F);
                interpStage(windFocus, apexFocus, windGrip, apexGrip, windFree, apexFree, u, outFocus, outGrip, outFree);
            } else if (t < 0.48F) {
                float u = FpEasing.HOLD_APEX.eval((t - 0.34F) / 0.14F);
                interpStage(apexFocus, overFocus, apexGrip, overGrip, apexFree, overFree, u, outFocus, outGrip, outFree);
            } else {
                float u = FpEasing.EASE_IN_OUT_CUBIC.eval((t - 0.48F) / 0.52F);
                interpStage(overFocus, prepFocus, overGrip, prepGrip, overFree, prepFree, u, outFocus, outGrip, outFree);
            }
        }
    }

    private static void interpStage(
            ArmSample fA, ArmSample fB, GripSample gA, GripSample gB, ArmSample lA, ArmSample lB,
            float u, ArmSample outF, GripSample outG, ArmSample outL) {
        FpSpellSchoolProfile.slerpSample(fA, fB, u, outF);
        slerpGrip(gA, gB, u, outG);
        FpSpellSchoolProfile.slerpSample(lA, lB, u, outL);
    }

    public static void slerpGrip(GripSample a, GripSample b, float tRaw, GripSample out) {
        float tc = Mth.clamp(tRaw, 0.0F, 1.0F);
        Q_A.identity().rotationYXZ(a.ry * DEG2RAD, a.rx * DEG2RAD, a.rz * DEG2RAD);
        Q_B.identity().rotationYXZ(b.ry * DEG2RAD, b.rx * DEG2RAD, b.rz * DEG2RAD);
        if (Q_A.dot(Q_B) < 0.0F) {
            Q_B.mul(-1.0F);
        }
        Q_A.slerp(Q_B, tc);
        Q_A.getEulerAnglesYXZ(EULER_OUT);
        out.ry = EULER_OUT.y * RAD2DEG;
        out.rx = EULER_OUT.x * RAD2DEG;
        out.rz = EULER_OUT.z * RAD2DEG;
    }
}
