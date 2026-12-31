package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для Волшебника и Чародея
 * (стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°):
 * - Волшебник (9 профилей -> 16 действий/реакций): строго спокойный академический характер (CALM).
 * - Чародей (5 профилей -> 12 действий/метамагий): агрессивный стихийный характер (AGGRESSIVE).
 */
final class FpWizardSorcererAbilityProfiles {

    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);

    private FpWizardSorcererAbilityProfiles() {
    }

    static void registerAll() {
        registerWizardCalmProfiles();
        registerSorcererAggressiveProfiles();
    }

    private static void registerWizardCalmProfiles() {
        // 1. Магическое восстановление (CALM) — собранное поднятие и концентрация ячеек
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "arcane_recovery",
                true, false, false,
                0.34F, 2.30F, 1.20F, 0.50F,
                2.7F, 0.88F, 0.10F,
                VfxMotif.WIZARD_ARCANE_RECOVERY,
                0x6CE3FF, 0xB89EFF,
                ParticleTypes.ENCHANT, ParticleTypes.END_ROD,
                new ArmSample(0.39F, -0.34F, -0.68F, -62.0F, 14.0F, -10.0F, -10.0F, 0.78F),
                new ArmSample(0.45F, -0.34F, -0.72F, -62.0F, -10.0F, 8.0F, 10.0F, 0.78F),
                new ArmSample(0.37F, -0.29F, -0.71F, -56.0F, 18.0F, -5.0F, -14.0F, 0.78F),
                new ArmSample(0.43F, -0.29F, -0.75F, -56.0F, -6.0F, 3.0F, 14.0F, 0.78F),
                new ArmSample(0.35F, -0.23F, -0.75F, -50.0F, 22.0F, 0.0F, -18.0F, 0.80F),
                new ArmSample(0.41F, -0.23F, -0.79F, -50.0F, -2.0F, -2.0F, 18.0F, 0.80F),
                new ArmSample(0.37F, -0.29F, -0.71F, -56.0F, 18.0F, -5.0F, -14.0F, 0.78F),
                new ArmSample(0.43F, -0.29F, -0.75F, -56.0F, -6.0F, 3.0F, 14.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.008F, 1.8F, 1.6F, 0.0F, 0.0F, 0.0F
        ));

        // 2. Проекция защиты (реакция, CALM) — выверенная проекция шестигранного щита вперёд
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "projected_ward",
                true, false, false,
                0.28F, 2.00F, 0.96F, 0.50F,
                3.0F, 0.86F, 0.12F,
                VfxMotif.WIZARD_PROJECTED_WARD,
                0x60C8FF, 0xE6F7FF,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                new ArmSample(0.40F, -0.35F, -0.68F, -64.0F, 14.0F, -10.0F, -8.0F, 0.78F),
                new ArmSample(0.46F, -0.35F, -0.71F, -64.0F, -10.0F, 8.0F, 8.0F, 0.78F),
                new ArmSample(0.37F, -0.31F, -0.74F, -59.0F, 9.0F, -6.0F, -12.0F, 0.78F),
                new ArmSample(0.49F, -0.31F, -0.77F, -59.0F, -15.0F, 4.0F, 12.0F, 0.78F),
                new ArmSample(0.34F, -0.27F, -0.82F, -54.0F, 3.0F, -2.0F, -16.0F, 0.80F),
                new ArmSample(0.52F, -0.27F, -0.85F, -54.0F, -21.0F, 0.0F, 16.0F, 0.80F),
                new ArmSample(0.37F, -0.31F, -0.74F, -59.0F, 9.0F, -6.0F, -12.0F, 0.78F),
                new ArmSample(0.49F, -0.31F, -0.77F, -59.0F, -15.0F, 4.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.009F, 0.008F, 1.6F, 1.5F, 0.0F, 0.0F, 0.0F
        ));

        // 3. Малый вызов (общий для всех 5 minor_conjuration_*, CALM) — плавное вычерчивание контура
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "minor_conjuration",
                true, false, false,
                0.32F, 2.20F, 1.15F, 0.50F,
                2.8F, 0.87F, 0.12F,
                VfxMotif.WIZARD_CONJURATION_LOOM,
                0x80F0FF, 0xFFE38A,
                ParticleTypes.ENCHANT, ParticleTypes.END_ROD,
                new ArmSample(0.39F, -0.34F, -0.69F, -62.0F, 12.0F, -10.0F, -8.0F, 0.78F),
                new ArmSample(0.44F, -0.34F, -0.73F, -62.0F, -10.0F, 10.0F, 8.0F, 0.78F),
                new ArmSample(0.43F, -0.31F, -0.73F, -58.0F, 8.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.29F, -0.77F, -56.0F, -14.0F, 3.0F, 12.0F, 0.78F),
                new ArmSample(0.47F, -0.27F, -0.78F, -54.0F, 4.0F, 2.0F, -16.0F, 0.80F),
                new ArmSample(0.52F, -0.24F, -0.82F, -51.0F, -19.0F, -4.0F, 16.0F, 0.80F),
                new ArmSample(0.43F, -0.31F, -0.73F, -58.0F, 8.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.29F, -0.77F, -56.0F, -14.0F, 3.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.009F, 2.0F, 1.8F, 0.0F, 0.0F, 0.0F
        ));

        // 4. Безопасное перемещение (CALM) — спокойное разведение плоскостей пространства
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "benign_transposition",
                true, false, false,
                0.30F, 2.10F, 1.05F, 0.50F,
                2.9F, 0.86F, 0.14F,
                VfxMotif.WIZARD_SPATIAL_FOLD,
                0x9E7BFF, 0x62E6FF,
                ParticleTypes.PORTAL, ParticleTypes.END_ROD,
                new ArmSample(0.38F, -0.34F, -0.68F, -64.0F, 12.0F, -8.0F, -8.0F, 0.78F),
                new ArmSample(0.43F, -0.34F, -0.72F, -64.0F, -10.0F, 8.0F, 8.0F, 0.78F),
                new ArmSample(0.44F, -0.31F, -0.73F, -61.0F, 4.0F, -2.0F, -12.0F, 0.78F),
                new ArmSample(0.49F, -0.31F, -0.77F, -61.0F, -18.0F, 2.0F, 12.0F, 0.78F),
                new ArmSample(0.50F, -0.27F, -0.79F, -57.0F, -4.0F, 3.0F, -16.0F, 0.80F),
                new ArmSample(0.55F, -0.27F, -0.83F, -57.0F, -26.0F, -3.0F, 16.0F, 0.80F),
                new ArmSample(0.44F, -0.31F, -0.73F, -61.0F, 4.0F, -2.0F, -12.0F, 0.78F),
                new ArmSample(0.49F, -0.31F, -0.77F, -61.0F, -18.0F, 2.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.008F, 1.8F, 1.5F, 0.0F, 0.0F, 0.0F
        ));

        // 5. Гипнотический взгляд (CALM) — плавное завораживающее переплетение ладоней
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hypnotic_gaze",
                true, false, false,
                0.34F, 2.40F, 1.18F, 0.50F,
                2.6F, 0.89F, 0.09F,
                VfxMotif.WIZARD_HYPNOTIC_SPIRAL,
                0xD08BFF, 0xFF9CD8,
                ParticleTypes.ENCHANT, ParticleTypes.WITCH,
                new ArmSample(0.40F, -0.34F, -0.68F, -62.0F, 10.0F, -10.0F, -8.0F, 0.78F),
                new ArmSample(0.45F, -0.34F, -0.71F, -62.0F, -10.0F, 10.0F, 8.0F, 0.78F),
                new ArmSample(0.44F, -0.28F, -0.72F, -56.0F, 16.0F, -4.0F, -13.0F, 0.78F),
                new ArmSample(0.49F, -0.30F, -0.75F, -58.0F, -4.0F, 4.0F, 13.0F, 0.78F),
                new ArmSample(0.48F, -0.23F, -0.77F, -51.0F, 22.0F, 2.0F, -18.0F, 0.80F),
                new ArmSample(0.53F, -0.26F, -0.80F, -54.0F, 2.0F, -3.0F, 18.0F, 0.80F),
                new ArmSample(0.44F, -0.28F, -0.72F, -56.0F, 16.0F, -4.0F, -13.0F, 0.78F),
                new ArmSample(0.49F, -0.30F, -0.75F, -58.0F, -4.0F, 4.0F, 13.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.010F, 2.2F, 2.0F, 0.0F, 0.0F, 0.0F
        ));

        // 6. Инстинктивное очарование (реакция, CALM) — мягкий отвод угрозы в сторону
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "instinctive_charm",
                true, false, false,
                0.28F, 2.00F, 0.92F, 0.50F,
                3.0F, 0.85F, 0.14F,
                VfxMotif.WIZARD_CHARM_DEFLECT,
                0xFF9EE8, 0xC89EFF,
                ParticleTypes.ENCHANT, ParticleTypes.END_ROD,
                new ArmSample(0.39F, -0.35F, -0.68F, -63.0F, 12.0F, -8.0F, -8.0F, 0.78F),
                new ArmSample(0.45F, -0.35F, -0.71F, -63.0F, -10.0F, 8.0F, 8.0F, 0.78F),
                new ArmSample(0.41F, -0.32F, -0.71F, -60.0F, 8.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.50F, -0.30F, -0.75F, -57.0F, -18.0F, 1.0F, 12.0F, 0.78F),
                new ArmSample(0.44F, -0.29F, -0.74F, -57.0F, 3.0F, 0.0F, -16.0F, 0.80F),
                new ArmSample(0.56F, -0.25F, -0.80F, -52.0F, -25.0F, -6.0F, 16.0F, 0.80F),
                new ArmSample(0.41F, -0.32F, -0.71F, -60.0F, 8.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.50F, -0.30F, -0.75F, -57.0F, -18.0F, 1.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.008F, 1.8F, 1.6F, 0.0F, 0.0F, 0.0F
        ));

        // 7. Собственная иллюзорность (реакция, CALM) — безмятежное раскрытие фантомного зеркала
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "illusory_self",
                true, false, false,
                0.28F, 2.00F, 0.92F, 0.50F,
                2.9F, 0.87F, 0.12F,
                VfxMotif.WIZARD_ILLUSORY_MIRROR,
                0xC7D4FF, 0xA88FFF,
                ParticleTypes.END_ROD, ParticleTypes.PORTAL,
                new ArmSample(0.39F, -0.34F, -0.68F, -62.0F, 10.0F, -8.0F, -8.0F, 0.78F),
                new ArmSample(0.44F, -0.34F, -0.72F, -62.0F, -10.0F, 8.0F, 8.0F, 0.78F),
                new ArmSample(0.43F, -0.28F, -0.72F, -55.0F, 5.0F, -2.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.28F, -0.76F, -55.0F, -15.0F, 2.0F, 12.0F, 0.78F),
                new ArmSample(0.48F, -0.22F, -0.76F, -49.0F, 0.0F, 3.0F, -16.0F, 0.80F),
                new ArmSample(0.53F, -0.22F, -0.80F, -49.0F, -20.0F, -3.0F, 16.0F, 0.80F),
                new ArmSample(0.43F, -0.28F, -0.72F, -55.0F, 5.0F, -2.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.28F, -0.76F, -55.0F, -15.0F, 2.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.008F, 1.7F, 1.5F, 0.0F, 0.0F, 0.0F
        ));

        // 8. Малая алхимия (CALM) — неспешный поворот алхимического круга
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "minor_alchemy",
                true, false, false,
                0.34F, 2.40F, 1.22F, 0.50F,
                2.6F, 0.90F, 0.08F,
                VfxMotif.WIZARD_ALCHEMICAL_CIRCLE,
                0x6EEBBE, 0xF5D26B,
                ParticleTypes.ENCHANT, ParticleTypes.HAPPY_VILLAGER,
                new ArmSample(0.39F, -0.35F, -0.68F, -63.0F, 12.0F, -9.0F, -8.0F, 0.78F),
                new ArmSample(0.45F, -0.35F, -0.71F, -63.0F, -12.0F, 9.0F, 8.0F, 0.78F),
                new ArmSample(0.42F, -0.32F, -0.73F, -59.0F, 8.0F, -2.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.32F, -0.76F, -59.0F, -16.0F, 2.0F, 12.0F, 0.78F),
                new ArmSample(0.45F, -0.28F, -0.78F, -55.0F, 4.0F, 5.0F, -16.0F, 0.80F),
                new ArmSample(0.51F, -0.28F, -0.81F, -55.0F, -20.0F, -5.0F, 16.0F, 0.80F),
                new ArmSample(0.42F, -0.32F, -0.73F, -59.0F, 8.0F, -2.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.32F, -0.76F, -59.0F, -16.0F, 2.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.008F, 1.8F, 1.5F, 0.0F, 0.0F, 0.0F
        ));

        // 9. Камень преобразователя (общий для 4 transmuters_stone_*, CALM) — бережное возвышение камня
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "transmuters_stone",
                true, false, false,
                0.34F, 2.30F, 1.16F, 0.50F,
                2.7F, 0.89F, 0.09F,
                VfxMotif.WIZARD_PHILOSOPHER_STONE,
                0x5EF2B8, 0xFFD96B,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                new ArmSample(0.39F, -0.34F, -0.68F, -62.0F, 14.0F, -10.0F, -8.0F, 0.78F),
                new ArmSample(0.44F, -0.34F, -0.71F, -62.0F, -14.0F, 10.0F, 8.0F, 0.78F),
                new ArmSample(0.37F, -0.28F, -0.72F, -56.0F, 17.0F, -6.0F, -12.0F, 0.78F),
                new ArmSample(0.42F, -0.28F, -0.75F, -56.0F, -11.0F, 6.0F, 12.0F, 0.78F),
                new ArmSample(0.36F, -0.22F, -0.77F, -50.0F, 20.0F, -2.0F, -16.0F, 0.80F),
                new ArmSample(0.41F, -0.22F, -0.80F, -50.0F, -8.0F, 2.0F, 16.0F, 0.80F),
                new ArmSample(0.37F, -0.28F, -0.72F, -56.0F, 17.0F, -6.0F, -12.0F, 0.78F),
                new ArmSample(0.42F, -0.28F, -0.75F, -56.0F, -11.0F, 6.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.009F, 0.008F, 1.6F, 1.5F, 0.0F, 0.0F, 0.0F
        ));
    }

    private static void registerSorcererAggressiveProfiles() {
        // 1. Преобразование ячейки в очки (AGGRESSIVE) — резкое сжатие и раскол ячейки внутрь
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "slot_to_sorcery_points",
                false, false, false,
                0.28F, 1.80F, 0.54F, 0.34F,
                5.8F, 0.58F, 1.25F,
                VfxMotif.SORCERER_SLOT_CRUSH,
                0xC14AFF, 0xFF5AE8,
                ParticleTypes.PORTAL, ParticleTypes.WITCH,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -14.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.51F, -0.26F, -0.68F, -52.0F, -4.0F, 6.0F, -20.0F, 0.80F),
                new ArmSample(0.56F, -0.26F, -0.68F, -52.0F, -32.0F, -6.0F, 20.0F, 0.80F),
                new ArmSample(0.35F, -0.32F, -0.82F, -78.0F, 36.0F, -14.0F, 18.0F, 0.82F),
                new ArmSample(0.40F, -0.32F, -0.85F, -78.0F, 8.0F, 14.0F, -18.0F, 0.82F),
                new ArmSample(0.34F, -0.33F, -0.83F, -80.0F, 38.0F, -16.0F, 20.0F, 0.82F),
                new ArmSample(0.39F, -0.33F, -0.86F, -80.0F, 10.0F, 16.0F, -20.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.014F, 0.012F, 3.0F, 2.6F, 0.0F, 0.0F, 0.004F
        ));

        // 2. Создание ячейки из очков (AGGRESSIVE) — взрывное раскрытие и ковка ячейки наружу
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "sorcery_points_to_slot",
                false, false, false,
                0.28F, 1.80F, 0.56F, 0.34F,
                5.6F, 0.60F, 1.20F,
                VfxMotif.SORCERER_SLOT_FORGE,
                0xFF6B3D, 0xFFE36B,
                ParticleTypes.FLAME, ParticleTypes.END_ROD,
                new ArmSample(0.39F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.44F, -0.34F, -0.71F, -64.0F, -14.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.34F, -0.40F, -0.64F, -78.0F, 28.0F, -6.0F, 14.0F, 0.80F),
                new ArmSample(0.39F, -0.40F, -0.67F, -78.0F, 0.0F, 6.0F, -14.0F, 0.80F),
                new ArmSample(0.51F, -0.21F, -0.82F, -46.0F, -8.0F, 12.0F, -24.0F, 0.82F),
                new ArmSample(0.56F, -0.21F, -0.85F, -46.0F, -36.0F, -12.0F, 24.0F, 0.82F),
                new ArmSample(0.52F, -0.20F, -0.83F, -44.0F, -10.0F, 14.0F, -26.0F, 0.82F),
                new ArmSample(0.57F, -0.20F, -0.86F, -44.0F, -38.0F, -14.0F, 26.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.015F, 0.012F, 3.2F, 2.8F, 0.0F, 0.0F, 0.004F
        ));

        // 3. Метамагия (общий для всех 8 опций MetamagicRegistry, AGGRESSIVE) — хлесткий встречный поворот магии
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "metamagic",
                false, false, false,
                0.26F, 1.75F, 0.48F, 0.32F,
                6.4F, 0.56F, 1.35F,
                VfxMotif.SORCERER_METAMAGIC_TWIST,
                0xC75CFF, 0x62E6FF,
                ParticleTypes.WITCH, ParticleTypes.CRIT,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.35F, -0.28F, -0.66F, -54.0F, 26.0F, 8.0F, -18.0F, 0.80F),
                new ArmSample(0.50F, -0.39F, -0.67F, -74.0F, -24.0F, -10.0F, 18.0F, 0.80F),
                new ArmSample(0.42F, -0.38F, -0.78F, -80.0F, -2.0F, -20.0F, 26.0F, 0.82F),
                new ArmSample(0.43F, -0.21F, -0.83F, -42.0F, 4.0F, 22.0F, -26.0F, 0.82F),
                new ArmSample(0.43F, -0.39F, -0.79F, -82.0F, -3.0F, -22.0F, 28.0F, 0.82F),
                new ArmSample(0.42F, -0.20F, -0.84F, -40.0F, 5.0F, 24.0F, -28.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.015F, 0.013F, 3.6F, 3.0F, 0.0F, 0.0F, 0.005F
        ));

        // 4. Поток хаоса (AGGRESSIVE + лёгкая нестабильная дрожь в PREP_LOOP)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "tides_of_chaos",
                false, false, false,
                0.26F, 1.70F, 0.52F, 0.32F,
                6.2F, 0.54F, 1.40F,
                VfxMotif.SORCERER_CHAOS_SURGE,
                0xFF47C8, 0x7A5CFF,
                ParticleTypes.ENCHANT, ParticleTypes.WITCH,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.43F, -0.39F, -0.64F, -74.0F, 28.0F, 2.0F, 16.0F, 0.80F),
                new ArmSample(0.43F, -0.41F, -0.66F, -80.0F, -28.0F, -8.0F, -18.0F, 0.80F),
                new ArmSample(0.31F, -0.24F, -0.80F, -50.0F, -6.0F, -16.0F, 22.0F, 0.82F),
                new ArmSample(0.54F, -0.18F, -0.85F, -40.0F, 8.0F, 18.0F, -24.0F, 0.82F),
                new ArmSample(0.30F, -0.23F, -0.81F, -48.0F, -8.0F, -18.0F, 24.0F, 0.82F),
                new ArmSample(0.55F, -0.17F, -0.86F, -38.0F, 10.0F, 20.0F, -26.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.017F, 0.014F, 4.0F, 3.2F, 0.0F, 0.0F, 0.008F
        ));

        // 5. Родство со стихией (AGGRESSIVE) — свирепое драконье раскрытие крыльев и вспышка
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "elemental_affinity",
                false, false, false,
                0.28F, 1.85F, 0.58F, 0.34F,
                5.5F, 0.62F, 1.15F,
                VfxMotif.SORCERER_DRAGON_AFFINITY,
                0xFF5A2E, 0xFFD04A,
                ParticleTypes.FLAME, ParticleTypes.CRIT,
                new ArmSample(0.39F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.44F, -0.34F, -0.71F, -64.0F, -14.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.34F, -0.37F, -0.63F, -78.0F, 30.0F, -6.0F, 14.0F, 0.80F),
                new ArmSample(0.39F, -0.37F, -0.66F, -78.0F, 2.0F, 6.0F, -14.0F, 0.80F),
                new ArmSample(0.45F, -0.23F, -0.82F, -50.0F, -2.0F, 8.0F, -18.0F, 0.82F),
                new ArmSample(0.50F, -0.23F, -0.85F, -50.0F, -30.0F, -8.0F, 18.0F, 0.82F),
                new ArmSample(0.46F, -0.22F, -0.83F, -48.0F, -4.0F, 10.0F, -20.0F, 0.82F),
                new ArmSample(0.51F, -0.22F, -0.86F, -48.0F, -32.0F, -10.0F, 20.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.014F, 0.012F, 3.0F, 2.5F, 0.0F, 0.0F, 0.004F
        ));
    }
}
