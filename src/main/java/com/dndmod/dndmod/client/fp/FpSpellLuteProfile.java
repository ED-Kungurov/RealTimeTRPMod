package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.item.LuteItem;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.MagicSchool;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;

/**
 * Профили музыкальных двуручных анимаций от первого лица для всех 8 школ магии D&D с лютней-фокусировкой.
 * Обе видимые 3D-руки игрока ВСЕГДА находятся на лютне (левая — на грифе с лёгким скольжением по ладам,
 * правая — играет/бьёт по струнам) как во время подготовки, так и во время каста.
 * Стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°.
 */
public final class FpSpellLuteProfile {

    // Точные локальные якоря модели lute_3d.json (идентично FpLuteController):
    // струны находятся на грани south (+Z) и после rotateY(180°) всегда направлены ОТ игрока (-Z камеры).
    public static final Vector3f NECK_GRIP_LOCAL = new Vector3f(0.0F, (14.5F - 8.0F) / 16.0F, (9.0F - 8.0F) / 16.0F);
    public static final Vector3f STRINGS_LOCAL = new Vector3f(0.0F, (5.5F - 8.0F) / 16.0F, (10.5F - 8.0F) / 16.0F);
    public static final float IDLE_SCALE = 0.56F;
    public static final float PLAY_SCALE = 0.66F;
    public static final float HANDOFF_END_DURATION = 0.48F;
    private static final float DEG2RAD_F = (float) (Math.PI / 180.0);

    // Повторно используемые буферы для перекладывания грифа лютни (без аллокаций на кадр)
    private static final Vector3f HO_IDLE_ORIGIN = new Vector3f();
    private static final Quaternionf HO_IDLE_ROT = new Quaternionf();
    private static final Vector3f HO_CUR_ORIGIN = new Vector3f();
    private static final Quaternionf HO_CUR_ROT = new Quaternionf();
    private static final Quaternionf HO_MICRO_ROLL = new Quaternionf();
    private static final Matrix4f HO_MAT = new Matrix4f();
    private static final Vector3f HO_NECK_CAM = new Vector3f();
    private static final Vector3f HO_STRINGS_CAM = new Vector3f();
    private static final Vector3f HO_STRINGS_NORM = new Vector3f();
    private static final Vector3f HO_ACROSS = new Vector3f();
    private static final Vector3f HO_ALONG = new Vector3f();
    private static final Vector3f HO_STRUM_TARGET = new Vector3f();
    private static final Vector3f HO_RIGHT_POS = new Vector3f();
    private static final Vector3f HO_NECK_TAKE = new Vector3f();
    private static final Vector3f HO_LEFT_GRIP = new Vector3f();
    private static final Vector3f HO_LEFT_ENTRY = new Vector3f();
    private static final Vector3f HO_LEFT_EXIT = new Vector3f();
    private static final Vector3f HO_RIGHT_EXIT = new Vector3f();
    private static final Vector3f HO_START_ORIGIN = new Vector3f();
    private static final Quaternionf HO_START_ROT = new Quaternionf();

    /**
     * Полный кадр позы лютни + обеих рук без аллокаций на каждый кадр.
     */
    public static final class LuteFrame {
        public float originX, originY, originZ;
        public float bodyYawDeg, bodyRollDeg, bodyPitchDeg;
        public float scale = PLAY_SCALE;

        // Левая рука строго на грифе (небольшой сдвиг по ладам [-0.04..+0.04])
        public float leftFretShift;
        public float leftPitchOff, leftRollOff;

        // Правая рука на струнах (относительно STRINGS_LOCAL)
        public float across, depth, alongNeck;
        public float pitchOff, yawOff, rollOff, pronOff;

        public LuteFrame() {
        }

        public LuteFrame(
                float ox, float oy, float oz,
                float byaw, float broll, float bpitch, float scale,
                float fret, float lPitch, float lRoll,
                float across, float depth, float along,
                float rPitch, float rYaw, float rRoll, float rPron) {
            this.originX = ox;
            this.originY = oy;
            this.originZ = oz;
            this.bodyYawDeg = byaw;
            this.bodyRollDeg = broll;
            this.bodyPitchDeg = bpitch;
            this.scale = scale;
            this.leftFretShift = fret;
            this.leftPitchOff = lPitch;
            this.leftRollOff = lRoll;
            this.across = across;
            this.depth = depth;
            this.alongNeck = along;
            this.pitchOff = rPitch;
            this.yawOff = rYaw;
            this.rollOff = rRoll;
            this.pronOff = rPron;
        }

        public void copyFrom(LuteFrame o) {
            this.originX = o.originX;
            this.originY = o.originY;
            this.originZ = o.originZ;
            this.bodyYawDeg = o.bodyYawDeg;
            this.bodyRollDeg = o.bodyRollDeg;
            this.bodyPitchDeg = o.bodyPitchDeg;
            this.scale = o.scale;
            this.leftFretShift = o.leftFretShift;
            this.leftPitchOff = o.leftPitchOff;
            this.leftRollOff = o.leftRollOff;
            this.across = o.across;
            this.depth = o.depth;
            this.alongNeck = o.alongNeck;
            this.pitchOff = o.pitchOff;
            this.yawOff = o.yawOff;
            this.rollOff = o.rollOff;
            this.pronOff = o.pronOff;
        }
    }

    // Входная нижняя поза для агрессивного PREP_START (поднятие лютни к груди, обе руки смыкаются на инструменте)
    private static final LuteFrame ENTRY_LOW = new LuteFrame(
            0.22F, -0.44F, -0.78F,
            -28.0F, 34.0F, -10.0F, IDLE_SCALE,
            -0.020F, -10.0F, -6.0F,
            0.020F, 0.095F, 0.025F,
            -6.0F, -4.0F, -8.0F, -6.0F
    );

    public final MagicSchool school;
    public final boolean calmCast;
    public final float prepStartDuration;
    public final float prepLoopDuration;
    public final float castDuration;
    public final float castApexTime;

    public final LuteFrame prepBase;
    public final LuteFrame windPose;
    public final LuteFrame apexPose;
    public final LuteFrame overPose;

    public final float loopStrumAmp;
    public final float loopFretAmp;
    public final float loopBodySwayDeg;

    private static final Map<MagicSchool, FpSpellLuteProfile> PROFILES = new EnumMap<>(MagicSchool.class);

    static {
        // 1. ВОПЛОЩЕНИЕ (EVOCATION) — AGGRESSIVE: энергичный бой -> резкий пауэр-аккорд вниз по всем струнам
        register(new FpSpellLuteProfile(
                MagicSchool.EVOCATION, false, 0.34F, 2.00F, 0.50F, 0.34F,
                new LuteFrame(0.06F, -0.33F, -0.69F, -14.0F, 54.0F, 14.0F, PLAY_SCALE,
                        0.000F, 0.0F, 0.0F, 0.010F, 0.044F, 0.000F, 0.0F, 0.0F, 0.0F, 0.0F),
                new LuteFrame(0.07F, -0.30F, -0.65F, -18.0F, 60.0F, 20.0F, PLAY_SCALE,
                        -0.015F, 4.0F, -3.0F, 0.072F, 0.064F, 0.016F, 14.0F, 6.0F, -14.0F, 16.0F),
                new LuteFrame(0.05F, -0.32F, -0.76F, -10.0F, 48.0F, 6.0F, PLAY_SCALE,
                        0.025F, -5.0F, 5.0F, -0.076F, 0.024F, -0.018F, -16.0F, -8.0F, 18.0F, -18.0F),
                new LuteFrame(0.05F, -0.33F, -0.77F, -8.0F, 46.0F, 4.0F, PLAY_SCALE,
                        0.030F, -6.0F, 6.0F, -0.082F, 0.028F, -0.020F, -18.0F, -10.0F, 20.0F, -20.0F),
                1.18F, 0.014F, 1.3F
        ));

        // 2. ВЫЗОВ (CONJURATION) — AGGRESSIVE: восходящее арпеджио -> сметающий подъём вверх + скольжение по ладам
        register(new FpSpellLuteProfile(
                MagicSchool.CONJURATION, false, 0.34F, 2.20F, 0.52F, 0.34F,
                new LuteFrame(0.06F, -0.32F, -0.69F, -12.0F, 64.0F, 14.0F, PLAY_SCALE,
                        -0.005F, 0.0F, 0.0F, -0.020F, 0.044F, -0.004F, 0.0F, 0.0F, 0.0F, 0.0F),
                new LuteFrame(0.08F, -0.35F, -0.66F, -16.0F, 56.0F, 8.0F, PLAY_SCALE,
                        -0.028F, -4.0F, -4.0F, -0.074F, 0.058F, -0.022F, -14.0F, -8.0F, 14.0F, -14.0F),
                new LuteFrame(0.04F, -0.28F, -0.74F, -6.0F, 72.0F, 20.0F, PLAY_SCALE,
                        0.036F, 6.0F, 5.0F, 0.078F, 0.026F, 0.024F, 16.0F, 8.0F, -18.0F, 18.0F),
                new LuteFrame(0.04F, -0.29F, -0.75F, -5.0F, 74.0F, 22.0F, PLAY_SCALE,
                        0.038F, 7.0F, 6.0F, 0.082F, 0.032F, 0.026F, 18.0F, 10.0F, -20.0F, 20.0F),
                1.08F, 0.020F, 1.5F
        ));

        // 3. ИЛЛЮЗИЯ (ILLUSION) — CALM от начала до конца: мягкий перебор и бархатное глиссандо
        register(new FpSpellLuteProfile(
                MagicSchool.ILLUSION, true, 0.34F, 2.40F, 1.22F, 0.50F,
                new LuteFrame(0.06F, -0.33F, -0.69F, -14.0F, 56.0F, 14.0F, PLAY_SCALE,
                        0.000F, 0.0F, 0.0F, 0.000F, 0.044F, 0.000F, 0.0F, 0.0F, 0.0F, 0.0F),
                new LuteFrame(0.05F, -0.31F, -0.70F, -10.0F, 59.0F, 16.0F, PLAY_SCALE,
                        0.012F, 2.0F, 2.0F, 0.044F, 0.038F, 0.014F, 5.0F, 3.0F, -6.0F, 8.0F),
                new LuteFrame(0.07F, -0.30F, -0.72F, -18.0F, 52.0F, 12.0F, PLAY_SCALE,
                        -0.014F, -2.0F, -2.0F, -0.048F, 0.036F, -0.014F, -6.0F, -3.0F, 6.0F, -8.0F),
                new LuteFrame(0.06F, -0.32F, -0.70F, -14.0F, 55.0F, 14.0F, PLAY_SCALE,
                        0.006F, 1.0F, 1.0F, -0.020F, 0.042F, -0.005F, -2.0F, -1.0F, 3.0F, -4.0F),
                0.85F, 0.016F, 1.1F
        ));

        // 4. НЕКРОМАНТИЯ (NECROMANCY) — AGGRESSIVE: низкий густой бас -> диссонирующий рывок вверх
        register(new FpSpellLuteProfile(
                MagicSchool.NECROMANCY, false, 0.34F, 2.25F, 0.54F, 0.34F,
                new LuteFrame(0.07F, -0.35F, -0.70F, -16.0F, 46.0F, 10.0F, PLAY_SCALE,
                        -0.008F, -2.0F, 0.0F, -0.028F, 0.042F, -0.010F, -2.0F, 0.0F, 2.0F, -4.0F),
                new LuteFrame(0.09F, -0.38F, -0.66F, -22.0F, 40.0F, 4.0F, PLAY_SCALE,
                        -0.032F, -6.0F, -4.0F, -0.076F, 0.026F, -0.024F, -16.0F, -6.0F, 14.0F, -18.0F),
                new LuteFrame(0.04F, -0.29F, -0.74F, -8.0F, 54.0F, 18.0F, PLAY_SCALE,
                        0.028F, 5.0F, 5.0F, 0.078F, 0.034F, 0.022F, 18.0F, 8.0F, -18.0F, 18.0F),
                new LuteFrame(0.04F, -0.30F, -0.75F, -6.0F, 56.0F, 20.0F, PLAY_SCALE,
                        0.032F, 6.0F, 6.0F, 0.082F, 0.040F, 0.024F, 20.0F, 10.0F, -20.0F, 20.0F),
                1.00F, 0.018F, 1.4F
        ));

        // 5. ОГРАЖДЕНИЕ (ABJURATION) — AGGRESSIVE: собранный ритм -> чёткий аккорд-щит перед собой
        register(new FpSpellLuteProfile(
                MagicSchool.ABJURATION, false, 0.34F, 2.20F, 0.50F, 0.34F,
                new LuteFrame(0.05F, -0.32F, -0.68F, -12.0F, 68.0F, 14.0F, PLAY_SCALE,
                        0.000F, 0.0F, 0.0F, 0.006F, 0.044F, 0.000F, 0.0F, 0.0F, 0.0F, 0.0F),
                new LuteFrame(0.05F, -0.31F, -0.63F, -16.0F, 64.0F, 10.0F, PLAY_SCALE,
                        -0.010F, 2.0F, -2.0F, 0.058F, 0.062F, 0.008F, 10.0F, 5.0F, -10.0F, 10.0F),
                new LuteFrame(0.04F, -0.30F, -0.78F, -6.0F, 72.0F, 18.0F, PLAY_SCALE,
                        0.018F, -2.0F, 3.0F, -0.062F, 0.022F, -0.008F, -12.0F, -6.0F, 14.0F, -12.0F),
                new LuteFrame(0.04F, -0.31F, -0.79F, -5.0F, 72.0F, 18.0F, PLAY_SCALE,
                        0.020F, -3.0F, 4.0F, -0.066F, 0.026F, -0.010F, -14.0F, -7.0F, 16.0F, -14.0F),
                0.92F, 0.010F, 1.0F
        ));

        // 6. ОЧАРОВАНИЕ (ENCHANTMENT) — AGGRESSIVE: вальсовый перебор -> яркий призывной росчерк аккорда
        register(new FpSpellLuteProfile(
                MagicSchool.ENCHANTMENT, false, 0.34F, 2.15F, 0.50F, 0.34F,
                new LuteFrame(0.06F, -0.32F, -0.69F, -14.0F, 58.0F, 16.0F, PLAY_SCALE,
                        0.004F, 0.0F, 0.0F, 0.012F, 0.044F, 0.004F, 2.0F, 0.0F, -2.0F, 2.0F),
                new LuteFrame(0.09F, -0.30F, -0.66F, -22.0F, 62.0F, 20.0F, PLAY_SCALE,
                        -0.018F, 3.0F, -3.0F, 0.070F, 0.060F, 0.020F, 14.0F, 8.0F, -16.0F, 14.0F),
                new LuteFrame(0.03F, -0.31F, -0.75F, -6.0F, 52.0F, 10.0F, PLAY_SCALE,
                        0.028F, -4.0F, 4.0F, -0.078F, 0.026F, -0.016F, -16.0F, -8.0F, 18.0F, -16.0F),
                new LuteFrame(0.02F, -0.32F, -0.76F, -4.0F, 50.0F, 8.0F, PLAY_SCALE,
                        0.030F, -5.0F, 5.0F, -0.082F, 0.030F, -0.018F, -18.0F, -10.0F, 20.0F, -18.0F),
                1.12F, 0.016F, 1.5F
        ));

        // 7. ПРЕОБРАЗОВАНИЕ (TRANSMUTATION) — AGGRESSIVE: синкопированный щипок -> резкий гармонический разворот
        register(new FpSpellLuteProfile(
                MagicSchool.TRANSMUTATION, false, 0.34F, 2.25F, 0.52F, 0.34F,
                new LuteFrame(0.06F, -0.32F, -0.69F, -14.0F, 52.0F, 14.0F, PLAY_SCALE,
                        0.000F, 0.0F, 0.0F, 0.000F, 0.044F, 0.006F, 0.0F, 0.0F, 0.0F, 0.0F),
                new LuteFrame(0.04F, -0.34F, -0.66F, -10.0F, 46.0F, 8.0F, PLAY_SCALE,
                        -0.026F, -4.0F, -3.0F, -0.066F, 0.024F, -0.018F, -14.0F, -8.0F, 18.0F, -20.0F),
                new LuteFrame(0.08F, -0.29F, -0.74F, -20.0F, 64.0F, 20.0F, PLAY_SCALE,
                        0.030F, 5.0F, 5.0F, 0.072F, 0.028F, 0.024F, 16.0F, 10.0F, -22.0F, 22.0F),
                new LuteFrame(0.08F, -0.30F, -0.75F, -22.0F, 66.0F, 22.0F, PLAY_SCALE,
                        0.034F, 6.0F, 6.0F, 0.076F, 0.034F, 0.026F, 18.0F, 12.0F, -24.0F, 24.0F),
                1.05F, 0.018F, 1.4F
        ));

        // 8. ПРОРИЦАНИЕ (DIVINATION) — CALM от начала до конца: спокойные небесные флажолеты и раскрытие
        register(new FpSpellLuteProfile(
                MagicSchool.DIVINATION, true, 0.34F, 2.40F, 1.24F, 0.50F,
                new LuteFrame(0.06F, -0.32F, -0.69F, -13.0F, 62.0F, 15.0F, PLAY_SCALE,
                        0.000F, 0.0F, 0.0F, 0.000F, 0.044F, 0.000F, 0.0F, 0.0F, 0.0F, 0.0F),
                new LuteFrame(0.05F, -0.30F, -0.70F, -9.0F, 65.0F, 17.0F, PLAY_SCALE,
                        0.010F, 2.0F, 2.0F, 0.038F, 0.038F, 0.012F, 4.0F, 2.0F, -5.0F, 6.0F),
                new LuteFrame(0.06F, -0.29F, -0.73F, -14.0F, 68.0F, 20.0F, PLAY_SCALE,
                        0.018F, 3.0F, 3.0F, -0.040F, 0.052F, 0.016F, -4.0F, -2.0F, 5.0F, -5.0F),
                new LuteFrame(0.06F, -0.31F, -0.71F, -13.0F, 64.0F, 17.0F, PLAY_SCALE,
                        0.008F, 1.0F, 1.0F, -0.016F, 0.048F, 0.006F, -2.0F, -1.0F, 2.0F, -2.0F),
                0.78F, 0.012F, 0.9F
        ));
    }

    private static void register(FpSpellLuteProfile profile) {
        PROFILES.put(profile.school, profile);
    }

    public static FpSpellLuteProfile get(MagicSchool school) {
        if (school == null) {
            return PROFILES.get(MagicSchool.EVOCATION);
        }
        return PROFILES.getOrDefault(school, PROFILES.get(MagicSchool.EVOCATION));
    }

    public static boolean isLuteFocus(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.getItem() instanceof LuteItem || stack.is(ModItems.LUTE.get());
    }

    private FpSpellLuteProfile(
            MagicSchool school, boolean calmCast,
            float prepStartDuration, float prepLoopDuration, float castDuration, float castApexTime,
            LuteFrame prepBase, LuteFrame windPose, LuteFrame apexPose, LuteFrame overPose,
            float loopStrumAmp, float loopFretAmp, float loopBodySwayDeg) {
        this.school = school;
        this.calmCast = calmCast;
        this.prepStartDuration = prepStartDuration;
        this.prepLoopDuration = prepLoopDuration;
        this.castDuration = castDuration;
        this.castApexTime = castApexTime;
        this.prepBase = prepBase;
        this.windPose = windPose;
        this.apexPose = apexPose;
        this.overPose = overPose;
        this.loopStrumAmp = loopStrumAmp;
        this.loopFretAmp = loopFretAmp;
        this.loopBodySwayDeg = loopBodySwayDeg;
    }

    /**
     * Подготовка — агрессивный старт (EASE_IN_BACK -> EASE_OUT_EXPO -> EASE_OUT_BACK),
     * лютня энергично встаёт в игровую стойку, обе руки садятся на гриф и струны.
     */
    public void samplePrepStart(float tNorm, LuteFrame out) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        float blend;
        if (t < 0.26F) {
            blend = FpEasing.EASE_IN_BACK.eval(t / 0.26F) * 0.14F;
        } else if (t < 0.62F) {
            blend = Mth.lerp(FpEasing.EASE_OUT_EXPO.eval((t - 0.26F) / 0.36F), 0.14F, 1.12F);
        } else {
            blend = Mth.lerp(FpEasing.EASE_OUT_BACK.eval((t - 0.62F) / 0.38F), 1.12F, 1.00F);
        }
        lerpFrame(ENTRY_LOW, prepBase, blend, out);
    }

    /**
     * Подготовка — спокойная цикличная игра на лютне (CALM) с 4-дольным эллиптическим перебором,
     * полиритмическим сдвигом левой руки по ладам, синхронным микро-откликом корпуса и LoopVariation.
     */
    public void samplePrepLoop(
            float continuousLoopTime,
            float cycleAmp,
            float cycleRollDeg,
            float organicNoise,
            float pitchTiltRad,
            LuteFrame out) {
        // БАГФИКС: Скачок фазы на входе и на каждом обороте цикла PREP_LOOP для лютни.
        // ПРИЧИНА: Полиритмические волны грифа и корпуса (1.37/0.73) считались от обнуляемого loopTime,
        // а в t=0 не было плавной огибающей входа 0->1.
        float dur = Math.max(0.40F, prepLoopDuration);
        float beatDur = dur / 4.0F;
        float beatCycleTime = continuousLoopTime % dur;
        float b = Mth.clamp(beatCycleTime / beatDur, 0.0F, 3.9999F);
        int idx = (int) b;
        float bf = b - idx;
        float arc = Mth.sin(bf * Mth.PI);
        float loopFade = FpEasing.EASE_OUT_SINE.eval(Mth.clamp(continuousLoopTime / 0.28F, 0.0F, 1.0F));
        float w = (continuousLoopTime / dur) * Mth.TWO_PI;
        float fretWave = Mth.sin(w * 1.37F + 0.55F) * loopFretAmp * cycleAmp * loopFade;
        float tiltDeg = Mth.clamp(pitchTiltRad * (180.0F / (float) Math.PI) * 0.06F, -4.0F, 4.0F) * loopFade;

        float across, depth, alongNeck, pitchOff, yawOff, rollOff, pronOff, pressure;
        switch (idx) {
            case 0 -> {
                float u = FpEasing.EASE_IN_OUT_SINE.eval(bf);
                float uLag = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp(bf * 1.15F - 0.12F, 0.0F, 1.0F));
                across = Mth.lerp(u, 0.056F, -0.058F);
                depth = 0.044F - arc * 0.014F;
                alongNeck = Mth.lerp(u, 0.010F, -0.006F);
                pitchOff = Mth.lerp(u, 5.5F, -5.5F);
                yawOff = Mth.lerp(u, 3.0F, -3.5F);
                rollOff = Mth.lerp(uLag, -9.0F, 9.0F);
                pronOff = Mth.lerp(uLag, 14.0F, -10.0F);
                pressure = arc * 0.80F;
            }
            case 1 -> {
                float u = FpEasing.EASE_IN_OUT_QUAD.eval(bf);
                float uLag = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp(bf * 1.15F - 0.12F, 0.0F, 1.0F));
                across = Mth.lerp(u, -0.058F, 0.038F);
                depth = 0.044F + arc * 0.022F;
                alongNeck = Mth.lerp(u, -0.006F, 0.014F);
                pitchOff = Mth.lerp(u, -5.5F, 4.0F);
                yawOff = Mth.lerp(u, -3.5F, 2.5F);
                rollOff = Mth.lerp(uLag, 9.0F, -7.0F);
                pronOff = Mth.lerp(uLag, -10.0F, 9.0F);
                pressure = -arc * 0.20F;
            }
            case 2 -> {
                float u = FpEasing.EASE_IN_OUT_CUBIC.eval(bf);
                float uLag = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp(bf * 1.15F - 0.12F, 0.0F, 1.0F));
                across = Mth.lerp(u, 0.038F, -0.064F);
                depth = 0.044F - arc * 0.015F;
                alongNeck = Mth.lerp(u, 0.014F, -0.016F);
                pitchOff = Mth.lerp(u, 4.0F, -6.5F);
                yawOff = Mth.lerp(u, 2.5F, -4.0F);
                rollOff = Mth.lerp(uLag, -7.0F, 11.0F);
                pronOff = Mth.lerp(uLag, 9.0F, -12.0F);
                pressure = arc * 0.95F;
            }
            default -> {
                float u = FpEasing.EASE_IN_OUT_SINE.eval(bf);
                float uLag = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp(bf * 1.15F - 0.12F, 0.0F, 1.0F));
                float doubleWave = Mth.sin(bf * Mth.TWO_PI);
                across = Mth.lerp(u, -0.064F, 0.056F);
                depth = 0.044F - doubleWave * 0.008F;
                alongNeck = Mth.lerp(u, -0.016F, 0.010F);
                pitchOff = Mth.lerp(u, -6.5F, 5.5F);
                yawOff = Mth.lerp(u, -4.0F, 3.0F);
                rollOff = Mth.lerp(uLag, 11.0F, -9.0F);
                pronOff = Mth.lerp(uLag, -12.0F, 14.0F);
                pressure = Math.max(0.0F, doubleWave) * 0.35F;
            }
        }

        float amp = loopStrumAmp * cycleAmp * loopFade;
        float bodyPulse = pressure * loopBodySwayDeg * loopFade;
        out.originX = prepBase.originX + organicNoise * 0.004F * loopFade;
        out.originY = prepBase.originY + (Mth.cos(w * 0.73F + 1.1F) * 0.006F * cycleAmp - pressure * 0.003F) * loopFade;
        out.originZ = prepBase.originZ;
        out.bodyYawDeg = prepBase.bodyYawDeg + bodyPulse * 0.35F;
        out.bodyRollDeg = prepBase.bodyRollDeg + bodyPulse * 0.65F + cycleRollDeg * 0.35F * loopFade;
        out.bodyPitchDeg = prepBase.bodyPitchDeg + bodyPulse * 0.45F + tiltDeg;
        out.scale = prepBase.scale;

        out.leftFretShift = Mth.clamp(prepBase.leftFretShift + fretWave, -0.04F, 0.04F);
        out.leftPitchOff = prepBase.leftPitchOff + bodyPulse * 1.1F;
        out.leftRollOff = prepBase.leftRollOff + bodyPulse * 0.8F;

        out.across = prepBase.across + across * amp;
        out.depth = Mth.lerp(loopFade, prepBase.depth, depth);
        out.alongNeck = prepBase.alongNeck + alongNeck * amp;
        out.pitchOff = prepBase.pitchOff + pitchOff * amp;
        out.yawOff = prepBase.yawOff + yawOff * amp;
        out.rollOff = prepBase.rollOff + rollOff * amp;
        out.pronOff = prepBase.pronOff + pronOff * amp;
    }

    /**
     * Каст:
     * - 6 агрессивных школ: EASE_IN_BACK -> EASE_OUT_EXPO -> HOLD_APEX -> EASE_IN_OUT_CUBIC.
     * - DIVINATION и ILLUSION: строго EASE_IN_OUT_SINE (без EXPO/Back/Elastic!).
     */
    public void sampleCast(float tNorm, LuteFrame out) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        if (calmCast) {
            if (t < 0.25F) {
                lerpFrame(prepBase, windPose, FpEasing.EASE_IN_OUT_SINE.eval(t / 0.25F), out);
            } else if (t < 0.50F) {
                lerpFrame(windPose, apexPose, FpEasing.EASE_IN_OUT_SINE.eval((t - 0.25F) / 0.25F), out);
            } else if (t < 0.75F) {
                lerpFrame(apexPose, overPose, FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.25F), out);
            } else {
                lerpFrame(overPose, prepBase, FpEasing.EASE_IN_OUT_SINE.eval((t - 0.75F) / 0.25F), out);
            }
        } else {
            if (t < 0.20F) {
                lerpFrame(prepBase, windPose, FpEasing.EASE_IN_BACK.eval(t / 0.20F), out);
            } else if (t < 0.34F) {
                lerpFrame(windPose, apexPose, FpEasing.EASE_OUT_EXPO.eval((t - 0.20F) / 0.14F), out);
            } else if (t < 0.48F) {
                lerpFrame(apexPose, overPose, FpEasing.HOLD_APEX.eval((t - 0.34F) / 0.14F), out);
            } else {
                lerpFrame(overPose, prepBase, FpEasing.EASE_IN_OUT_CUBIC.eval((t - 0.48F) / 0.52F), out);
            }
        }
    }

    public static void lerpFrame(LuteFrame a, LuteFrame b, float t, LuteFrame out) {
        out.originX = Mth.lerp(t, a.originX, b.originX);
        out.originY = Mth.lerp(t, a.originY, b.originY);
        out.originZ = Mth.lerp(t, a.originZ, b.originZ);
        out.bodyYawDeg = Mth.lerp(t, a.bodyYawDeg, b.bodyYawDeg);
        out.bodyRollDeg = Mth.lerp(t, a.bodyRollDeg, b.bodyRollDeg);
        out.bodyPitchDeg = Mth.lerp(t, a.bodyPitchDeg, b.bodyPitchDeg);
        out.scale = Mth.lerp(t, a.scale, b.scale);

        out.leftFretShift = Mth.lerp(t, a.leftFretShift, b.leftFretShift);
        out.leftPitchOff = Mth.lerp(t, a.leftPitchOff, b.leftPitchOff);
        out.leftRollOff = Mth.lerp(t, a.leftRollOff, b.leftRollOff);

        out.across = Mth.lerp(t, a.across, b.across);
        out.depth = Mth.lerp(t, a.depth, b.depth);
        out.alongNeck = Mth.lerp(t, a.alongNeck, b.alongNeck);
        out.pitchOff = Mth.lerp(t, a.pitchOff, b.pitchOff);
        out.yawOff = Mth.lerp(t, a.yawOff, b.yawOff);
        out.rollOff = Mth.lerp(t, a.rollOff, b.rollOff);
        out.pronOff = Mth.lerp(t, a.pronOff, b.pronOff);
    }

    /**
     * Единый источник истины для IDLE-позы лютни (удержание за гриф одной рукой).
     * Используется и в FpLuteController, и в переходе перекладывания грифа из рук в руки,
     * чтобы исключить шов на стыке END -> IDLE.
     */
    public static void computeIdlePose(
            HumanoidArm holdArm,
            float procX, float procY, float procPitch, float procRoll, float equipDrop,
            Vector3f outOrigin, Quaternionf outRot) {
        float idleSide = (holdArm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        outRot.identity()
                .rotateY(idleSide * 160.0F * DEG2RAD_F)
                .rotateX((-18.0F + procPitch) * DEG2RAD_F)
                .rotateZ((idleSide * 10.0F + procRoll) * DEG2RAD_F);
        outOrigin.set(NECK_GRIP_LOCAL).mul(-IDLE_SCALE);
        outRot.transform(outOrigin).add(idleSide * 0.46F + procX, -0.18F + equipDrop + procY, -0.82F);
    }

    /**
     * Прогресс поворота и переноса корпуса лютни во время перекладывания грифа (u ∈ [0..1]).
     * Корпус начинает двигаться с u = 0.30, когда принимающая рука уже почти взялась за гриф.
     */
    public static float evalHandoffBodyProgress(float u) {
        return FpEasing.EASE_IN_OUT_CUBIC.eval(Mth.clamp((u - 0.30F) / 0.70F, 0.0F, 1.0F));
    }

    /**
     * Перегрузка перекладывания грифа из снимка LuteFrame (для FpClassAbilityController и FpSpellCastController).
     */
    public static void renderLuteNeckHandoffFromFrame(
            PoseStack ps, MultiBufferSource buffers, int packedLight,
            LocalPlayer player, ItemStack luteStack, HumanoidArm holdArm,
            LuteFrame startFrame, float swayYaw, float swayPitch,
            float progress, boolean returnToIdlePose,
            float procX, float procY, float procPitch, float procRoll, float equipDrop,
            Vector3f outVfxOrigin) {
        HO_START_ORIGIN.set(
                startFrame.originX + procX * 0.20F,
                startFrame.originY + procY * 0.20F,
                startFrame.originZ
        );
        HO_START_ROT.identity()
                .rotateY((startFrame.bodyYawDeg + swayYaw * 0.18F) * DEG2RAD_F)
                .rotateZ(startFrame.bodyRollDeg * DEG2RAD_F)
                .rotateX((startFrame.bodyPitchDeg + swayPitch * 0.18F) * DEG2RAD_F)
                .rotateY(180.0F * DEG2RAD_F);
        renderLuteNeckHandoff(
                ps, buffers, packedLight, player, luteStack, holdArm,
                HO_START_ORIGIN, HO_START_ROT, startFrame.scale,
                startFrame.leftFretShift, startFrame.leftPitchOff, startFrame.leftRollOff,
                startFrame.across, startFrame.depth, startFrame.alongNeck,
                startFrame.pitchOff, startFrame.yawOff, startFrame.rollOff, startFrame.pronOff,
                1.0F, progress, returnToIdlePose,
                procX, procY, procPitch, procRoll, equipDrop, outVfxOrigin
        );
    }

    /**
     * Единый CALM-рендерер 3-этапного перекладывания грифа лютни из рук в руки (Camera Lock 0.0°):
     * - Этап 1 (0.00..0.38): правая рука сходит со струн и по дуге перехватывает гриф чуть ниже левой;
     *   левая в это время жёстко удерживает инструмент, чтобы он не парил в воздухе.
     * - Этап 2 (0.32..0.54): короткий тактильный перенос веса на принимающую руку.
     * - Этап 3 (0.42..1.00): отдающая рука плавно отходит вниз-влево, а лютня через SLERP возвращается
     *   в точную IDLE-позу (computeIdlePose) с нулевым швом при завершении перехода.
     */
    public static void renderLuteNeckHandoff(
            PoseStack ps, MultiBufferSource buffers, int packedLight,
            LocalPlayer player, ItemStack luteStack, HumanoidArm holdArm,
            Vector3f startOrigin, Quaternionf startRot, float startScale,
            float startLeftFretShift, float startLeftPitchOff, float startLeftRollOff,
            float startAcross, float startDepth, float startAlongNeck,
            float startRPitchOff, float startRYawOff, float startRRollOff, float startRPronOff,
            float startPlayWeight, float progress, boolean returnToIdlePose,
            float procX, float procY, float procPitch, float procRoll, float equipDrop,
            Vector3f outVfxOrigin) {
        float u = Mth.clamp(progress, 0.0F, 1.0F);
        computeIdlePose(holdArm, procX, procY, procPitch, procRoll, equipDrop, HO_IDLE_ORIGIN, HO_IDLE_ROT);
        // Кратчайшая дуга кватерниона, чтобы лютня не провернулась на ~300° при перекладывании.
        if (startRot.dot(HO_IDLE_ROT) < 0.0F) {
            HO_IDLE_ROT.mul(-1.0F);
        }

        float bodyU = evalHandoffBodyProgress(u);
        float exchangeWave = Mth.sin(Mth.clamp((u - 0.32F) / 0.22F, 0.0F, 1.0F) * Mth.PI);
        float hideDrop = returnToIdlePose
                ? 0.0F
                : -0.34F * FpEasing.EASE_IN_QUAD.eval(Mth.clamp((u - 0.56F) / 0.44F, 0.0F, 1.0F));

        HO_CUR_ORIGIN.set(startOrigin).lerp(HO_IDLE_ORIGIN, bodyU);
        HO_CUR_ORIGIN.y += -0.012F * exchangeWave + hideDrop;
        HO_CUR_ROT.set(startRot).slerp(HO_IDLE_ROT, bodyU);
        if (holdArm == HumanoidArm.RIGHT && exchangeWave > 0.0001F) {
            HO_MICRO_ROLL.identity().rotateZ(exchangeWave * 1.8F * DEG2RAD_F);
            HO_CUR_ROT.mul(HO_MICRO_ROLL);
        }
        float curScale = Mth.lerp(bodyU, startScale, IDLE_SCALE);

        ps.pushPose();
        ps.translate(HO_CUR_ORIGIN.x, HO_CUR_ORIGIN.y, HO_CUR_ORIGIN.z);
        ps.mulPose(HO_CUR_ROT);
        ps.scale(curScale, curScale, curScale);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                player, luteStack, ItemDisplayContext.NONE, false,
                ps, buffers, player.level(), packedLight,
                OverlayTexture.NO_OVERLAY, player.getId()
        );
        ps.popPose();

        HO_MAT.identity().translation(HO_CUR_ORIGIN).rotate(HO_CUR_ROT).scale(curScale);
        HO_MAT.transformPosition(HO_NECK_CAM.set(NECK_GRIP_LOCAL));
        HO_MAT.transformPosition(HO_STRINGS_CAM.set(STRINGS_LOCAL));
        HO_CUR_ROT.transform(HO_STRINGS_NORM.set(0.0F, 0.0F, 1.0F)).normalize();
        HO_CUR_ROT.transform(HO_ACROSS.set(1.0F, 0.0F, 0.0F)).normalize();
        HO_CUR_ROT.transform(HO_ALONG.set(0.0F, 1.0F, 0.0F)).normalize();

        if (outVfxOrigin != null) {
            outVfxOrigin.set(HO_STRINGS_CAM).fma(0.14F, HO_STRINGS_NORM);
        }

        HO_STRUM_TARGET.set(HO_STRINGS_CAM)
                .fma(startDepth, HO_STRINGS_NORM)
                .fma(startAcross, HO_ACROSS)
                .fma(startAlongNeck, HO_ALONG)
                .add(0.03F, 0.015F + Math.abs(startAcross) * 0.14F, 0.0F);

        float playArmW = FpEasing.EASE_IN_OUT_CUBIC.eval(Mth.clamp(startPlayWeight, 0.0F, 1.0F));

        if (holdArm == HumanoidArm.RIGHT) {
            float reachU = FpEasing.EASE_IN_OUT_CUBIC.eval(Mth.clamp(u / 0.38F, 0.0F, 1.0F));
            float slideToGripU = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp((u - 0.42F) / 0.26F, 0.0F, 1.0F));
            float leftExitU = FpEasing.EASE_IN_OUT_CUBIC.eval(Mth.clamp((u - 0.42F) / 0.38F, 0.0F, 1.0F));

            // Правая рука: по мягкой дуге над декой переходит со струн на гриф чуть ниже левой кисти,
            // а после отпускания левой доезжает точно в NECK_GRIP_LOCAL.
            HO_RIGHT_POS.set(HO_NECK_CAM).lerp(HO_STRUM_TARGET, playArmW);
            HO_NECK_TAKE.set(HO_NECK_CAM).fma(-0.045F * (1.0F - slideToGripU), HO_ALONG);
            HO_RIGHT_POS.lerp(HO_NECK_TAKE, reachU);
            float clearance = Mth.sin(reachU * Mth.PI) * playArmW;
            HO_RIGHT_POS.fma(clearance * 0.085F, HO_STRINGS_NORM);
            HO_RIGHT_POS.y += clearance * 0.042F;

            float rStartPitch = Mth.lerp(playArmW, -58.0F, -58.0F + startRPitchOff);
            float rStartYaw = Mth.lerp(playArmW, 22.0F, 36.0F + startRYawOff);
            float rStartRoll = Mth.lerp(playArmW, -10.0F, 16.0F + startRRollOff);
            float rStartPron = Mth.lerp(playArmW, 8.0F, 20.0F + startRPronOff);
            float rStartScale = Mth.lerp(playArmW, 0.82F, 0.80F);

            FpArmRenderer.renderArm(
                    ps, buffers, packedLight, player, HumanoidArm.RIGHT,
                    HO_RIGHT_POS.x, HO_RIGHT_POS.y, HO_RIGHT_POS.z,
                    Mth.lerp(reachU, rStartPitch, -58.0F),
                    Mth.lerp(reachU, rStartYaw, 22.0F),
                    Mth.lerp(reachU, rStartRoll, -10.0F),
                    Mth.lerp(reachU, rStartPron, 8.0F),
                    Mth.lerp(reachU, rStartScale, 0.82F)
            );

            // Левая рука: жёстко удерживает гриф до u=0.42, затем мягко отпускает и уходит вниз-влево.
            if (leftExitU < 0.99F) {
                float fretShift = Mth.lerp(reachU, startLeftFretShift, 0.025F);
                HO_LEFT_GRIP.set(HO_NECK_CAM).fma(fretShift, HO_ALONG);
                if (playArmW < 0.99F) {
                    HO_LEFT_ENTRY.set(HO_NECK_CAM.x - 0.14F, HO_NECK_CAM.y - 0.34F, HO_NECK_CAM.z + 0.10F);
                    HO_LEFT_ENTRY.lerp(HO_LEFT_GRIP, playArmW);
                    HO_LEFT_GRIP.set(HO_LEFT_ENTRY);
                }

                float lPitch = -52.0F + startLeftPitchOff;
                float lYaw = 28.0F;
                float lRoll = -10.0F + startLeftRollOff;
                float lPron = -35.0F;

                if (leftExitU > 0.001F) {
                    HO_LEFT_EXIT.set(HO_NECK_CAM.x - 0.20F, HO_NECK_CAM.y - 0.36F, HO_NECK_CAM.z + 0.14F);
                    HO_LEFT_GRIP.lerp(HO_LEFT_EXIT, leftExitU);
                    float exitArc = Mth.sin(leftExitU * Mth.PI);
                    HO_LEFT_GRIP.fma(exitArc * 0.055F, HO_STRINGS_NORM);
                    HO_LEFT_GRIP.fma(-exitArc * 0.045F, HO_ACROSS);
                    lPitch = Mth.lerp(leftExitU, lPitch, -68.0F);
                    lYaw = Mth.lerp(leftExitU, lYaw, 18.0F);
                    lRoll = Mth.lerp(leftExitU, lRoll, -24.0F);
                    lPron = Mth.lerp(leftExitU, lPron, -12.0F);
                }

                // FpArmRenderer.renderArm инвертирует знак X для LEFT через sideSign = -1.
                FpArmRenderer.renderArm(
                        ps, buffers, packedLight, player, HumanoidArm.LEFT,
                        -HO_LEFT_GRIP.x, HO_LEFT_GRIP.y, HO_LEFT_GRIP.z,
                        lPitch, lYaw, lRoll, lPron, 0.80F
                );
            }
        } else {
            // Лютня в левой руке: левая уже держит гриф, плавно возвращается в IDLE-хват.
            float lStartPitch = Mth.lerp(playArmW, -58.0F, -52.0F + startLeftPitchOff);
            float lStartYaw = Mth.lerp(playArmW, 22.0F, 28.0F);
            float lStartRoll = Mth.lerp(playArmW, -10.0F, -10.0F + startLeftRollOff);
            float lStartPron = Mth.lerp(playArmW, 8.0F, -35.0F);
            float lStartScale = Mth.lerp(playArmW, 0.82F, 0.80F);

            FpArmRenderer.renderArm(
                    ps, buffers, packedLight, player, HumanoidArm.LEFT,
                    -HO_NECK_CAM.x, HO_NECK_CAM.y, HO_NECK_CAM.z,
                    Mth.lerp(bodyU, lStartPitch, -58.0F),
                    Mth.lerp(bodyU, lStartYaw, 22.0F),
                    Mth.lerp(bodyU, lStartRoll, -10.0F),
                    Mth.lerp(bodyU, lStartPron, 8.0F),
                    Mth.lerp(bodyU, lStartScale, 0.82F)
            );

            // Правая рука плавно снимается со струн и уходит вниз-вправо.
            float rightExitU = FpEasing.EASE_IN_OUT_CUBIC.eval(Mth.clamp(u / 0.55F, 0.0F, 1.0F));
            if (rightExitU < 0.99F) {
                HO_RIGHT_EXIT.set(HO_STRUM_TARGET.x + 0.20F, HO_STRUM_TARGET.y - 0.36F, HO_STRUM_TARGET.z + 0.14F);
                if (playArmW < 0.99F) {
                    HO_RIGHT_POS.set(HO_RIGHT_EXIT).lerp(HO_STRUM_TARGET, playArmW);
                } else {
                    HO_RIGHT_POS.set(HO_STRUM_TARGET);
                }
                HO_RIGHT_POS.lerp(HO_RIGHT_EXIT, rightExitU);
                float exitArc = Mth.sin(rightExitU * Mth.PI);
                HO_RIGHT_POS.fma(exitArc * 0.06F, HO_STRINGS_NORM);

                FpArmRenderer.renderArm(
                        ps, buffers, packedLight, player, HumanoidArm.RIGHT,
                        HO_RIGHT_POS.x, HO_RIGHT_POS.y, HO_RIGHT_POS.z,
                        Mth.lerp(rightExitU, -58.0F + startRPitchOff, -68.0F),
                        Mth.lerp(rightExitU, 36.0F + startRYawOff, 18.0F),
                        Mth.lerp(rightExitU, 16.0F + startRRollOff, -24.0F),
                        Mth.lerp(rightExitU, 20.0F + startRPronOff, -12.0F),
                        0.80F
                );
            }
        }
    }
}
