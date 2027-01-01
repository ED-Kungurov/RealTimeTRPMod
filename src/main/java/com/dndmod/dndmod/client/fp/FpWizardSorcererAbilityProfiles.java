package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для Волшебника и Чародея (14):
 * - Волшебник (9 — Scholarly Geometry): выверенные академические линии, раскрытая книга, барьерные проекции.
 * - Чародей (5 — Visceral Forge / Chaos): внутреннее сжатие, взрывное выкование ячейки, дикий всплеск хаоса.
 * Поддерживают R <-> L зеркалирование и сохраняют занятую вторую руку нетронутой.
 */
final class FpWizardSorcererAbilityProfiles {

    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);
    private static final ArmSample OFF_ANCHOR = new ArmSample(0.42F, -0.37F, -0.66F, -62.0F, 14.0F, -10.0F, 6.0F, 0.78F);

    private FpWizardSorcererAbilityProfiles() {
    }

    static void registerAll() {
        // ==================== ВОЛШЕБНИК (9 — Scholarly Geometry) ====================

        // 1. Магическое восстановление (arcane_recovery) — CALM, MAGIC_TWO_HANDED: книга в левой, геометрический чертёж в правой
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "arcane_recovery", true, false, false,
                0.30F, 2.50F, 1.05F, 0.50F,
                2.6F, 0.86F, 0.14F,
                VfxMotif.WIZARD_ARCANE_RECOVERY, 0x6CA8FF, 0xDCEEFF,
                ParticleTypes.ENCHANT, ParticleTypes.END_ROD,
                new ArmSample(0.32F, -0.38F, -0.70F, -58.0F, 22.0F, -12.0F, 28.0F, 0.80F),
                new ArmSample(0.34F, -0.30F, -0.72F, -68.0F, 16.0F, -8.0F, 10.0F, 0.82F),
                new ArmSample(0.34F, -0.38F, -0.68F, -58.0F, 20.0F, -10.0F, 28.0F, 0.80F),
                new ArmSample(0.24F, -0.26F, -0.76F, -74.0F, 28.0F, -12.0F, 16.0F, 0.82F),
                new ArmSample(0.32F, -0.36F, -0.72F, -60.0F, 22.0F, -10.0F, 30.0F, 0.80F),
                new ArmSample(0.42F, -0.22F, -0.78F, -78.0F, 6.0F, 8.0F, 8.0F, 0.82F),
                new ArmSample(0.32F, -0.37F, -0.70F, -59.0F, 22.0F, -11.0F, 28.0F, 0.80F),
                new ArmSample(0.36F, -0.26F, -0.74F, -72.0F, 14.0F, 0.0F, 12.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.009F, 0.012F, 2.0F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 2. Проецируемый оберег (projected_ward) — AGGRESSIVE, MAGIC_ONE_HANDED: быстрая плоская проекция щита
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "projected_ward", false, false, false,
                0.15F, 1.75F, 0.40F, 0.28F,
                6.4F, 0.58F, 1.36F,
                VfxMotif.WIZARD_PROJECTED_WARD, 0x55B8FF, 0xE0F4FF,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.72F, -68.0F, 18.0F, -8.0F, 18.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.28F, -0.34F, -0.58F, -56.0F, 26.0F, -16.0F, 22.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.26F, -0.26F, -0.88F, -84.0F, 14.0F, 10.0F, 28.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.28F, -0.28F, -0.86F, -82.0F, 12.0F, 8.0F, 24.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.009F, 0.011F, 2.0F, 2.2F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 3. Малый вызов (minor_conjuration) — CALM, MAGIC_TWO_HANDED: тонкое плетение материи между пальцами
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "minor_conjuration", true, false, false,
                0.28F, 2.40F, 0.96F, 0.50F,
                2.7F, 0.85F, 0.15F,
                VfxMotif.WIZARD_CONJURATION_LOOM, 0x7E8CFF, 0xE4E8FF,
                ParticleTypes.ENCHANT, ParticleTypes.PORTAL,
                new ArmSample(0.30F, -0.34F, -0.72F, -64.0F, 24.0F, -10.0F, 22.0F, 0.80F),
                new ArmSample(0.30F, -0.30F, -0.72F, -68.0F, 24.0F, -10.0F, 20.0F, 0.80F),
                new ArmSample(0.38F, -0.36F, -0.70F, -60.0F, 14.0F, -6.0F, 18.0F, 0.80F),
                new ArmSample(0.38F, -0.28F, -0.70F, -70.0F, 14.0F, -6.0F, 16.0F, 0.80F),
                new ArmSample(0.24F, -0.30F, -0.78F, -70.0F, 28.0F, 6.0F, 28.0F, 0.82F),
                new ArmSample(0.24F, -0.26F, -0.78F, -74.0F, 28.0F, 6.0F, 26.0F, 0.82F),
                new ArmSample(0.28F, -0.32F, -0.74F, -66.0F, 24.0F, 2.0F, 24.0F, 0.80F),
                new ArmSample(0.28F, -0.28F, -0.74F, -70.0F, 24.0F, 2.0F, 22.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.2F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 4. Доброжелательная перестановка (benign_transposition) — CALM, MAGIC_ONE_HANDED: щелчок-сворачивание пространства
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "benign_transposition", true, false, false,
                0.24F, 2.20F, 0.84F, 0.48F,
                2.8F, 0.84F, 0.16F,
                VfxMotif.WIZARD_SPATIAL_FOLD, 0x60D8FF, 0xE2FAFF,
                ParticleTypes.PORTAL, ParticleTypes.END_ROD,
                OFF_ANCHOR,
                new ArmSample(0.34F, -0.32F, -0.72F, -66.0F, 18.0F, -10.0F, 16.0F, 0.80F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.30F, -0.70F, -64.0F, 30.0F, -18.0F, 26.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.46F, -0.26F, -0.80F, -78.0F, 2.0F, 16.0F, 4.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.42F, -0.28F, -0.78F, -74.0F, 6.0F, 12.0F, 8.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.2F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 5. Гипнотический взгляд (hypnotic_gaze) — CALM, MAGIC_ONE_HANDED: медленное маятниковое начертание
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hypnotic_gaze", true, false, false,
                0.28F, 2.60F, 1.04F, 0.50F,
                2.4F, 0.88F, 0.12F,
                VfxMotif.WIZARD_HYPNOTIC_SPIRAL, 0xC074FF, 0xF2DCFF,
                ParticleTypes.WITCH, ParticleTypes.END_ROD,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.28F, -0.74F, -70.0F, 20.0F, -8.0F, 16.0F, 0.80F),
                OFF_ANCHOR,
                new ArmSample(0.22F, -0.26F, -0.76F, -72.0F, 30.0F, -14.0F, 24.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.46F, -0.26F, -0.76F, -72.0F, 4.0F, 12.0F, 8.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.36F, -0.28F, -0.74F, -70.0F, 16.0F, 0.0F, 14.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.012F, 2.6F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 6. Инстинктивное очарование (instinctive_charm) — AGGRESSIVE, MAGIC_ONE_HANDED: быстрый боковой взмах-отвод
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "instinctive_charm", false, false, false,
                0.15F, 1.75F, 0.40F, 0.28F,
                6.3F, 0.58F, 1.34F,
                VfxMotif.WIZARD_CHARM_DEFLECT, 0xE882D8, 0xFFE0F8,
                ParticleTypes.HEART, ParticleTypes.END_ROD,
                OFF_ANCHOR,
                new ArmSample(0.34F, -0.32F, -0.72F, -66.0F, 18.0F, -10.0F, 14.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.34F, -0.64F, -58.0F, 30.0F, -18.0F, 24.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.50F, -0.26F, -0.82F, -80.0F, -4.0F, 18.0F, 6.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.52F, -0.28F, -0.80F, -78.0F, -6.0F, 20.0F, 4.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.4F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 7. Собственная иллюзорность (illusory_self) — AGGRESSIVE, MAGIC_ONE_HANDED: молниеносный зеркальный отблеск
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "illusory_self", false, false, false,
                0.14F, 1.70F, 0.38F, 0.26F,
                6.5F, 0.56F, 1.38F,
                VfxMotif.WIZARD_ILLUSORY_MIRROR, 0x9E88FF, 0xECE6FF,
                ParticleTypes.PORTAL, ParticleTypes.CLOUD,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.72F, -68.0F, 20.0F, -10.0F, 16.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.22F, -0.34F, -0.62F, -58.0F, 32.0F, -18.0F, 24.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.48F, -0.24F, -0.84F, -82.0F, -2.0F, 16.0F, 8.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.50F, -0.26F, -0.82F, -80.0F, -4.0F, 18.0F, 6.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.012F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 8. Малая алхимия (minor_alchemy) — CALM, MAGIC_TWO_HANDED: размеренный круговой поворот ладоней
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "minor_alchemy", true, false, false,
                0.28F, 2.45F, 0.98F, 0.50F,
                2.6F, 0.86F, 0.14F,
                VfxMotif.WIZARD_ALCHEMICAL_CIRCLE, 0xE6B84C, 0xFFF3C4,
                ParticleTypes.ENCHANT, ParticleTypes.WAX_ON,
                new ArmSample(0.32F, -0.36F, -0.72F, -62.0F, 22.0F, -10.0F, 24.0F, 0.80F),
                new ArmSample(0.32F, -0.30F, -0.72F, -68.0F, 22.0F, -10.0F, 18.0F, 0.80F),
                new ArmSample(0.40F, -0.30F, -0.72F, -66.0F, 14.0F, -4.0F, 14.0F, 0.80F),
                new ArmSample(0.40F, -0.36F, -0.72F, -62.0F, 14.0F, -4.0F, 26.0F, 0.80F),
                new ArmSample(0.28F, -0.28F, -0.76F, -72.0F, 26.0F, 6.0F, 22.0F, 0.82F),
                new ArmSample(0.28F, -0.34F, -0.76F, -66.0F, 26.0F, 6.0F, 28.0F, 0.82F),
                new ArmSample(0.32F, -0.34F, -0.74F, -64.0F, 22.0F, 0.0F, 24.0F, 0.80F),
                new ArmSample(0.32F, -0.32F, -0.74F, -66.0F, 22.0F, 0.0F, 20.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.013F, 2.2F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 9. Камень преобразователя (transmuters_stone) — CALM, MAGIC_TWO_HANDED: торжественное удержание камня
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "transmuters_stone", true, false, false,
                0.30F, 2.40F, 0.96F, 0.50F,
                2.6F, 0.86F, 0.14F,
                VfxMotif.WIZARD_PHILOSOPHER_STONE, 0x52E0B8, 0xFFF0B3,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                new ArmSample(0.28F, -0.34F, -0.72F, -64.0F, 26.0F, -10.0F, 28.0F, 0.80F),
                new ArmSample(0.28F, -0.34F, -0.72F, -64.0F, 26.0F, -10.0F, 28.0F, 0.80F),
                new ArmSample(0.30F, -0.37F, -0.68F, -60.0F, 24.0F, -12.0F, 30.0F, 0.80F),
                new ArmSample(0.30F, -0.37F, -0.68F, -60.0F, 24.0F, -12.0F, 30.0F, 0.80F),
                new ArmSample(0.26F, -0.24F, -0.80F, -76.0F, 26.0F, 6.0F, 32.0F, 0.84F),
                new ArmSample(0.26F, -0.24F, -0.80F, -76.0F, 26.0F, 6.0F, 32.0F, 0.84F),
                new ArmSample(0.28F, -0.28F, -0.76F, -72.0F, 24.0F, 4.0F, 28.0F, 0.82F),
                new ArmSample(0.28F, -0.28F, -0.76F, -72.0F, 24.0F, 4.0F, 28.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.008F, 0.012F, 1.8F, 2.2F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // ==================== ЧАРОДЕЙ (5 — Visceral Crush / Forge / Chaos) ====================

        // 10. Ячейка -> Очки чародейства (slot_to_sorcery_points) — AGGRESSIVE, MAGIC_TWO_HANDED: резкое сжатие внутрь
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "slot_to_sorcery_points", false, false, false,
                0.20F, 1.75F, 0.46F, 0.32F,
                6.2F, 0.54F, 1.44F,
                VfxMotif.SORCERER_SLOT_CRUSH, 0xFF5E7E, 0xFFD6E0,
                ParticleTypes.FLAME, ParticleTypes.ENCHANT,
                new ArmSample(0.46F, -0.32F, -0.70F, -66.0F, 6.0F, -8.0F, 6.0F, 0.80F),
                new ArmSample(0.46F, -0.32F, -0.70F, -66.0F, 6.0F, -8.0F, 6.0F, 0.80F),
                new ArmSample(0.56F, -0.28F, -0.62F, -60.0F, -10.0F, 10.0F, -6.0F, 0.82F),
                new ArmSample(0.56F, -0.28F, -0.62F, -60.0F, -10.0F, 10.0F, -6.0F, 0.82F),
                new ArmSample(0.18F, -0.30F, -0.82F, -80.0F, 36.0F, -22.0F, 26.0F, 0.84F),
                new ArmSample(0.18F, -0.30F, -0.82F, -80.0F, 36.0F, -22.0F, 26.0F, 0.84F),
                new ArmSample(0.20F, -0.32F, -0.84F, -82.0F, 38.0F, -24.0F, 28.0F, 0.84F),
                new ArmSample(0.20F, -0.32F, -0.84F, -82.0F, 38.0F, -24.0F, 28.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.013F, 0.015F, 3.2F, 3.4F, 0.0F, 0.0F, 0.002F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 11. Очки чародейства -> Ячейка (sorcery_points_to_slot) — AGGRESSIVE, MAGIC_TWO_HANDED: ковка-взрыв наружу
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "sorcery_points_to_slot", false, false, false,
                0.20F, 1.75F, 0.48F, 0.32F,
                6.2F, 0.54F, 1.44F,
                VfxMotif.SORCERER_SLOT_FORGE, 0x7A7CFF, 0xFFE299,
                ParticleTypes.END_ROD, ParticleTypes.FLAME,
                new ArmSample(0.28F, -0.34F, -0.70F, -64.0F, 26.0F, -14.0F, 18.0F, 0.80F),
                new ArmSample(0.28F, -0.34F, -0.70F, -64.0F, 26.0F, -14.0F, 18.0F, 0.80F),
                new ArmSample(0.18F, -0.36F, -0.58F, -52.0F, 38.0F, -26.0F, 28.0F, 0.82F),
                new ArmSample(0.18F, -0.36F, -0.58F, -52.0F, 38.0F, -26.0F, 28.0F, 0.82F),
                new ArmSample(0.52F, -0.24F, -0.84F, -84.0F, -6.0F, 16.0F, -4.0F, 0.84F),
                new ArmSample(0.52F, -0.24F, -0.84F, -84.0F, -6.0F, 16.0F, -4.0F, 0.84F),
                new ArmSample(0.55F, -0.26F, -0.86F, -86.0F, -10.0F, 18.0F, -8.0F, 0.84F),
                new ArmSample(0.55F, -0.26F, -0.86F, -86.0F, -10.0F, 18.0F, -8.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.013F, 0.015F, 3.2F, 3.4F, 0.0F, 0.0F, 0.002F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 12. Метамагия (metamagic) — AGGRESSIVE, MAGIC_ONE_HANDED: хлёсткий твист переплетения чар
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "metamagic", false, false, false,
                0.16F, 1.70F, 0.42F, 0.28F,
                6.4F, 0.56F, 1.38F,
                VfxMotif.SORCERER_METAMAGIC_TWIST, 0xC66BFF, 0xFFE6FF,
                ParticleTypes.WITCH, ParticleTypes.END_ROD,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.72F, -68.0F, 20.0F, -10.0F, 14.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.36F, -0.60F, -56.0F, 32.0F, -22.0F, 26.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.42F, -0.22F, -0.84F, -84.0F, 6.0F, 24.0F, 2.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.44F, -0.24F, -0.82F, -82.0F, 4.0F, 26.0F, 0.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.014F, 3.0F, 3.2F, 0.0F, 0.0F, 0.002F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 13. Волны хаоса (tides_of_chaos) — AGGRESSIVE, MAGIC_TWO_HANDED: рваный асимметричный выброс дикой магии
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "tides_of_chaos", false, false, false,
                0.18F, 1.45F, 0.46F, 0.30F,
                6.6F, 0.50F, 1.50F,
                VfxMotif.SORCERER_CHAOS_SURGE, 0xFF4FD8, 0x54F0FF,
                ParticleTypes.PORTAL, ParticleTypes.ELECTRIC_SPARK,
                new ArmSample(0.38F, -0.36F, -0.68F, -62.0F, 16.0F, -12.0F, 12.0F, 0.80F),
                new ArmSample(0.32F, -0.28F, -0.72F, -72.0F, 22.0F, -6.0F, 18.0F, 0.82F),
                new ArmSample(0.24F, -0.38F, -0.56F, -50.0F, 32.0F, -22.0F, 24.0F, 0.82F),
                new ArmSample(0.44F, -0.24F, -0.60F, -78.0F, 4.0F, -16.0F, -6.0F, 0.82F),
                new ArmSample(0.54F, -0.24F, -0.82F, -84.0F, -8.0F, 20.0F, -8.0F, 0.84F),
                new ArmSample(0.22F, -0.32F, -0.88F, -80.0F, 30.0F, 24.0F, 22.0F, 0.84F),
                new ArmSample(0.56F, -0.26F, -0.84F, -86.0F, -12.0F, 22.0F, -10.0F, 0.84F),
                new ArmSample(0.20F, -0.34F, -0.90F, -82.0F, 34.0F, 28.0F, 26.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.016F, 0.018F, 4.4F, 4.8F, 0.0F, 0.0F, 0.005F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 14. Стихийное родство (elemental_affinity) — AGGRESSIVE, MAGIC_TWO_HANDED: драконий роспуск когтей
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "elemental_affinity", false, false, false,
                0.20F, 1.70F, 0.48F, 0.32F,
                6.0F, 0.54F, 1.42F,
                VfxMotif.SORCERER_DRAGON_AFFINITY, 0xFF7B33, 0xFFE680,
                ParticleTypes.FLAME, ParticleTypes.SMALL_FLAME,
                new ArmSample(0.36F, -0.34F, -0.68F, -64.0F, 18.0F, -12.0F, 14.0F, 0.82F),
                new ArmSample(0.36F, -0.34F, -0.68F, -64.0F, 18.0F, -12.0F, 14.0F, 0.82F),
                new ArmSample(0.22F, -0.38F, -0.54F, -50.0F, 34.0F, -24.0F, 26.0F, 0.82F),
                new ArmSample(0.22F, -0.38F, -0.54F, -50.0F, 34.0F, -24.0F, 26.0F, 0.82F),
                new ArmSample(0.54F, -0.24F, -0.84F, -84.0F, -8.0F, 16.0F, -8.0F, 0.84F),
                new ArmSample(0.54F, -0.24F, -0.84F, -84.0F, -8.0F, 16.0F, -8.0F, 0.84F),
                new ArmSample(0.56F, -0.26F, -0.86F, -86.0F, -10.0F, 18.0F, -10.0F, 0.84F),
                new ArmSample(0.56F, -0.26F, -0.86F, -86.0F, -10.0F, 18.0F, -10.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.014F, 0.016F, 3.6F, 3.8F, 0.0F, 0.0F, 0.003F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));
    }
}
