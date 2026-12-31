package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.LuteAnimConfig;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellLuteProfile.LuteFrame;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для всех классовых способностей, реакций и Песни отдыха Барда
 * (стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°):
 * - bardic_inspiration (CALM, лютня + fallback руки): тёплый вдохновляющий перебор и раскрытие аккорда.
 * - combat_inspiration (AGGRESSIVE, лютня + fallback руки): героический пауэр-аккорд вниз (Коллегия Доблести).
 * - cutting_words (AGGRESSIVE, лютня + fallback руки): резкий диссонирующий скрежет вверх (реакция).
 * - combat_inspiration_ac (AGGRESSIVE, оружие/руки, без лютни): чёткий защитный отвод Доблести (реакция).
 * - song_of_rest (CALM, лютня + fallback руки): колыбельный перебор на коротком отдыхе.
 */
final class FpBardAbilityProfiles {

    private static final float PLAY_SCALE = FpSpellLuteProfile.PLAY_SCALE;
    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);

    private FpBardAbilityProfiles() {
    }

    static void registerAll() {
        // 1. Вдохновение барда (CALM, лютня + fallback руки) — светлый восходящий мажорный аккорд
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "bardic_inspiration",
                true, false, false,
                0.34F, 2.20F, 1.16F, 0.50F,
                2.8F, 0.85F, 0.15F,
                VfxMotif.BARD_INSPIRATION_CHORD,
                0xFFD86B, 0xD79EFF,
                ParticleTypes.NOTE, ParticleTypes.END_ROD,
                // Fallback руками (если лютни нет): мягкий дирижирующий жест
                new ArmSample(0.36F, -0.34F, -0.68F, -62.0F, 16.0F, -10.0F, -10.0F, 0.78F),
                new ArmSample(0.42F, -0.34F, -0.68F, -60.0F, -14.0F, 10.0F, 10.0F, 0.78F),
                new ArmSample(0.39F, -0.30F, -0.71F, -57.0F, 12.0F, -6.0F, -14.0F, 0.78F),
                new ArmSample(0.45F, -0.29F, -0.72F, -55.0F, -10.0F, 4.0F, 14.0F, 0.78F),
                new ArmSample(0.42F, -0.24F, -0.76F, -50.0F, 8.0F, -2.0F, -20.0F, 0.80F),
                new ArmSample(0.48F, -0.22F, -0.78F, -48.0F, -6.0F, -2.0F, 20.0F, 0.80F),
                new ArmSample(0.39F, -0.29F, -0.72F, -56.0F, 12.0F, -6.0F, -14.0F, 0.78F),
                new ArmSample(0.45F, -0.28F, -0.73F, -54.0F, -10.0F, 4.0F, 14.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.010F, 2.2F, 2.0F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                new LuteAnimConfig(
                        new LuteFrame(0.06F, -0.33F, -0.69F, -14.0F, 58.0F, 14.0F, PLAY_SCALE,
                                0.000F, 0.0F, 0.0F, 0.008F, 0.044F, 0.000F, 0.0F, 0.0F, 0.0F, 0.0F),
                        new LuteFrame(0.05F, -0.31F, -0.70F, -10.0F, 61.0F, 16.0F, PLAY_SCALE,
                                0.010F, 2.0F, 2.0F, 0.040F, 0.040F, 0.012F, 5.0F, 3.0F, -6.0F, 6.0F),
                        new LuteFrame(0.05F, -0.28F, -0.73F, -8.0F, 64.0F, 19.0F, PLAY_SCALE,
                                0.020F, 4.0F, 4.0F, -0.056F, 0.036F, -0.010F, -7.0F, -4.0F, 9.0F, -9.0F),
                        new LuteFrame(0.06F, -0.30F, -0.71F, -11.0F, 61.0F, 16.0F, PLAY_SCALE,
                                0.010F, 2.0F, 2.0F, -0.024F, 0.042F, -0.004F, -3.0F, -2.0F, 4.0F, -4.0F),
                        0.92F, 0.015F, 1.0F
                )
        ));

        // 2. Боевое вдохновение (AGGRESSIVE, лютня + fallback руки) — героический пауэр-аккорд вниз
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "combat_inspiration",
                false, false, false,
                0.30F, 1.90F, 0.56F, 0.34F,
                5.5F, 0.60F, 1.15F,
                VfxMotif.BARD_VALOR_FANFARE,
                0xFFB338, 0xFF4F4F,
                ParticleTypes.NOTE, ParticleTypes.CRIT,
                // Fallback руками: боевой клич и рубящий жест вперёд
                new ArmSample(0.38F, -0.35F, -0.68F, -64.0F, 14.0F, -12.0F, -8.0F, 0.80F),
                new ArmSample(0.43F, -0.34F, -0.68F, -62.0F, -12.0F, 12.0F, 12.0F, 0.80F),
                new ArmSample(0.35F, -0.27F, -0.64F, -52.0F, 22.0F, -4.0F, -18.0F, 0.80F),
                new ArmSample(0.49F, -0.20F, -0.64F, -44.0F, -22.0F, -6.0F, 22.0F, 0.80F),
                new ArmSample(0.42F, -0.32F, -0.78F, -72.0F, 4.0F, -20.0F, -10.0F, 0.82F),
                new ArmSample(0.40F, -0.36F, -0.82F, -82.0F, 4.0F, 32.0F, -18.0F, 0.82F),
                new ArmSample(0.43F, -0.33F, -0.79F, -74.0F, 2.0F, -22.0F, -12.0F, 0.82F),
                new ArmSample(0.39F, -0.37F, -0.83F, -84.0F, 6.0F, 34.0F, -20.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.014F, 0.012F, 3.0F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                new LuteAnimConfig(
                        new LuteFrame(0.06F, -0.33F, -0.69F, -14.0F, 56.0F, 14.0F, PLAY_SCALE,
                                0.000F, 0.0F, 0.0F, 0.012F, 0.044F, 0.000F, 0.0F, 0.0F, 0.0F, 0.0F),
                        new LuteFrame(0.08F, -0.29F, -0.64F, -20.0F, 64.0F, 22.0F, PLAY_SCALE,
                                -0.018F, 5.0F, -4.0F, 0.078F, 0.066F, 0.020F, 16.0F, 7.0F, -16.0F, 18.0F),
                        new LuteFrame(0.04F, -0.33F, -0.77F, -8.0F, 46.0F, 4.0F, PLAY_SCALE,
                                0.030F, -6.0F, 6.0F, -0.084F, 0.022F, -0.020F, -20.0F, -10.0F, 22.0F, -20.0F),
                        new LuteFrame(0.04F, -0.34F, -0.78F, -6.0F, 44.0F, 2.0F, PLAY_SCALE,
                                0.034F, -7.0F, 7.0F, -0.088F, 0.026F, -0.022F, -22.0F, -12.0F, 24.0F, -22.0F),
                        1.22F, 0.016F, 1.5F
                )
        ));

        // 3. Острое словцо (реакция, AGGRESSIVE, лютня + fallback руки) — резкий диссонирующий скрежет вверх
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "cutting_words",
                false, false, false,
                0.28F, 1.90F, 0.48F, 0.30F,
                6.2F, 0.56F, 1.30F,
                VfxMotif.BARD_CUTTING_DISCORD,
                0xA84BFF, 0xFF47B8,
                ParticleTypes.NOTE, ParticleTypes.WITCH,
                // Fallback руками: резкий насмешливый щелчок/взмах вверх
                new ArmSample(0.38F, -0.35F, -0.68F, -64.0F, 14.0F, -12.0F, -8.0F, 0.80F),
                new ArmSample(0.43F, -0.34F, -0.68F, -62.0F, -12.0F, 10.0F, 10.0F, 0.80F),
                new ArmSample(0.35F, -0.38F, -0.64F, -72.0F, 20.0F, -18.0F, 8.0F, 0.80F),
                new ArmSample(0.47F, -0.40F, -0.64F, -76.0F, -18.0F, 24.0F, -14.0F, 0.80F),
                new ArmSample(0.41F, -0.26F, -0.78F, -48.0F, 4.0F, 4.0F, -22.0F, 0.82F),
                new ArmSample(0.41F, -0.20F, -0.80F, -40.0F, 4.0F, -14.0F, 26.0F, 0.82F),
                new ArmSample(0.42F, -0.25F, -0.79F, -46.0F, 2.0F, 6.0F, -24.0F, 0.82F),
                new ArmSample(0.40F, -0.19F, -0.81F, -38.0F, 6.0F, -16.0F, 28.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.015F, 0.012F, 3.4F, 2.8F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                new LuteAnimConfig(
                        new LuteFrame(0.06F, -0.33F, -0.69F, -14.0F, 52.0F, 12.0F, PLAY_SCALE,
                                -0.004F, 0.0F, 0.0F, -0.018F, 0.044F, -0.006F, 0.0F, 0.0F, 0.0F, 0.0F),
                        new LuteFrame(0.09F, -0.39F, -0.65F, -22.0F, 40.0F, 4.0F, PLAY_SCALE,
                                -0.032F, -6.0F, -4.0F, -0.080F, 0.028F, -0.024F, -18.0F, -8.0F, 16.0F, -20.0F),
                        new LuteFrame(0.04F, -0.26F, -0.75F, -6.0F, 66.0F, 22.0F, PLAY_SCALE,
                                0.034F, 6.0F, 6.0F, 0.084F, 0.026F, 0.026F, 20.0F, 10.0F, -22.0F, 22.0F),
                        new LuteFrame(0.03F, -0.27F, -0.76F, -5.0F, 68.0F, 24.0F, PLAY_SCALE,
                                0.036F, 7.0F, 7.0F, 0.088F, 0.032F, 0.028F, 22.0F, 12.0F, -24.0F, 24.0F),
                        1.15F, 0.020F, 1.8F
                )
        ));

        // 4. Боевое вдохновение — защита КД (реакция, AGGRESSIVE, без лютни, с оружием в руке)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "combat_inspiration_ac",
                false, true, false,
                0.28F, 1.80F, 0.48F, 0.30F,
                6.0F, 0.62F, 1.15F,
                VfxMotif.BARD_VALOR_AEGIS,
                0xFFD452, 0xFFF7D6,
                ParticleTypes.END_ROD, ParticleTypes.NOTE,
                new ArmSample(0.40F, -0.35F, -0.68F, -62.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.46F, -0.35F, -0.70F, -62.0F, -10.0F, 8.0F, 12.0F, 0.80F),
                new ArmSample(0.36F, -0.37F, -0.66F, -66.0F, 22.0F, -20.0F, -14.0F, 0.80F),
                new ArmSample(0.50F, -0.38F, -0.66F, -68.0F, -22.0F, 20.0F, 18.0F, 0.80F),
                new ArmSample(0.42F, -0.26F, -0.78F, -46.0F, -6.0F, 10.0F, -18.0F, 0.82F),
                new ArmSample(0.40F, -0.24F, -0.80F, -44.0F, 12.0F, -26.0F, -20.0F, 0.82F),
                new ArmSample(0.43F, -0.25F, -0.79F, -45.0F, -7.0F, 12.0F, -19.0F, 0.82F),
                new ArmSample(0.39F, -0.23F, -0.81F, -43.0F, 14.0F, -28.0F, -22.0F, 0.82F),
                ZERO_GRIP,
                new GripSample(-8.0F, -14.0F, 16.0F),
                new GripSample(14.0F, 26.0F, -36.0F),
                new GripSample(15.0F, 28.0F, -38.0F),
                0.012F, 0.010F, 2.4F, 2.0F, 2.5F, 2.5F, 0.0F,
                true, -10.0F, 0.045F, 14.0F,
                null
        ));

        // 5. Песнь отдыха (CALM, лютня + fallback руки) — плавный колыбельный перебор
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "song_of_rest",
                true, false, false,
                0.38F, 2.50F, 1.30F, 0.50F,
                2.6F, 0.88F, 0.10F,
                VfxMotif.BARD_REST_LULLABY,
                0x5CE1B8, 0xFFE39A,
                ParticleTypes.NOTE, ParticleTypes.HAPPY_VILLAGER,
                // Fallback руками: мягкое укачивающее раскрытие ладоней
                new ArmSample(0.36F, -0.34F, -0.68F, -62.0F, 14.0F, -10.0F, -10.0F, 0.78F),
                new ArmSample(0.42F, -0.34F, -0.68F, -60.0F, -14.0F, 10.0F, 10.0F, 0.78F),
                new ArmSample(0.39F, -0.30F, -0.71F, -58.0F, 10.0F, -6.0F, -13.0F, 0.78F),
                new ArmSample(0.45F, -0.30F, -0.71F, -56.0F, -10.0F, 6.0F, 13.0F, 0.78F),
                new ArmSample(0.42F, -0.25F, -0.75F, -53.0F, 6.0F, -2.0F, -17.0F, 0.80F),
                new ArmSample(0.47F, -0.25F, -0.75F, -51.0F, -6.0F, 2.0F, 17.0F, 0.80F),
                new ArmSample(0.39F, -0.30F, -0.71F, -58.0F, 10.0F, -6.0F, -13.0F, 0.78F),
                new ArmSample(0.45F, -0.30F, -0.71F, -56.0F, -10.0F, 6.0F, 13.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.008F, 1.8F, 1.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                new LuteAnimConfig(
                        new LuteFrame(0.06F, -0.33F, -0.70F, -13.0F, 60.0F, 15.0F, PLAY_SCALE,
                                0.000F, 0.0F, 0.0F, 0.000F, 0.044F, 0.000F, 0.0F, 0.0F, 0.0F, 0.0F),
                        new LuteFrame(0.05F, -0.31F, -0.71F, -9.0F, 63.0F, 17.0F, PLAY_SCALE,
                                0.008F, 2.0F, 2.0F, 0.036F, 0.038F, 0.010F, 4.0F, 2.0F, -5.0F, 5.0F),
                        new LuteFrame(0.07F, -0.30F, -0.73F, -16.0F, 56.0F, 13.0F, PLAY_SCALE,
                                -0.012F, -2.0F, -2.0F, -0.042F, 0.038F, -0.010F, -5.0F, -2.0F, 5.0F, -6.0F),
                        new LuteFrame(0.06F, -0.31F, -0.71F, -13.0F, 59.0F, 15.0F, PLAY_SCALE,
                                0.004F, 1.0F, 1.0F, -0.016F, 0.042F, -0.004F, -2.0F, -1.0F, 2.0F, -3.0F),
                        0.76F, 0.012F, 0.85F
                )
        ));
    }
}
