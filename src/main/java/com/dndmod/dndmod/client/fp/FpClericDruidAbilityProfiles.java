package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для Друида и Жреца (16):
 * - Друид (5): низкие заземлённые природные/лунные жесты и туман.
 * - Жрец Света/Жизни/Бури (5): вознесённые молитвенные/маяковые жесты и молниеносный отпор.
 * - Жрец Войны (3): weapon-channel в родном handheld-пространстве (клинок/оружие).
 * - Жрец Обмана (3): асимметричная вуаль/зеркало/теневой покров.
 */
final class FpClericDruidAbilityProfiles {

    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);
    private static final ArmSample OFF_LOW = new ArmSample(0.42F, -0.37F, -0.66F, -62.0F, 14.0F, -10.0F, 6.0F, 0.78F);

    private FpClericDruidAbilityProfiles() {
    }

    static void registerAll() {
        // ==================== ДРУИД (5 — Grounded Nature / Primal Mist) ====================

        // 1. Дикий облик (wild_shape) — AGGRESSIVE, MAGIC_TWO_HANDED: низкое сжатие и звериное раскрытие
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "wild_shape", false, false, false,
                0.24F, 2.00F, 0.56F, 0.34F,
                5.6F, 0.58F, 1.32F,
                VfxMotif.WILD_SHAPE_BLOOM, 0x4FD68E, 0xE8C872,
                ParticleTypes.SPORE_BLOSSOM_AIR, ParticleTypes.HAPPY_VILLAGER,
                new ArmSample(0.36F, -0.38F, -0.68F, -56.0F, 20.0F, -14.0F, 16.0F, 0.80F),
                new ArmSample(0.36F, -0.38F, -0.68F, -56.0F, 20.0F, -14.0F, 16.0F, 0.80F),
                new ArmSample(0.22F, -0.40F, -0.56F, -46.0F, 34.0F, -24.0F, 26.0F, 0.82F),
                new ArmSample(0.22F, -0.40F, -0.56F, -46.0F, 34.0F, -24.0F, 26.0F, 0.82F),
                new ArmSample(0.54F, -0.26F, -0.82F, -82.0F, -10.0F, 18.0F, -6.0F, 0.84F),
                new ArmSample(0.54F, -0.26F, -0.82F, -82.0F, -10.0F, 18.0F, -6.0F, 0.84F),
                new ArmSample(0.56F, -0.28F, -0.84F, -84.0F, -12.0F, 20.0F, -8.0F, 0.84F),
                new ArmSample(0.56F, -0.28F, -0.84F, -84.0F, -12.0F, 20.0F, -8.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.016F, 3.0F, 3.2F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 2. Возврат в облик (revert_form) — CALM, MAGIC_TWO_HANDED: мягкое раскручивание в туман
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "revert_form", true, false, false,
                0.28F, 2.30F, 0.90F, 0.48F,
                2.6F, 0.86F, 0.14F,
                VfxMotif.REVERT_MIST, 0xA8E0C0, 0xF0F7F4,
                ParticleTypes.CLOUD, ParticleTypes.SPORE_BLOSSOM_AIR,
                new ArmSample(0.32F, -0.36F, -0.68F, -60.0F, 22.0F, -14.0F, 18.0F, 0.80F),
                new ArmSample(0.32F, -0.36F, -0.68F, -60.0F, 22.0F, -14.0F, 18.0F, 0.80F),
                new ArmSample(0.26F, -0.38F, -0.64F, -56.0F, 26.0F, -16.0F, 20.0F, 0.80F),
                new ArmSample(0.26F, -0.38F, -0.64F, -56.0F, 26.0F, -16.0F, 20.0F, 0.80F),
                new ArmSample(0.46F, -0.30F, -0.76F, -72.0F, 6.0F, 4.0F, 6.0F, 0.82F),
                new ArmSample(0.46F, -0.30F, -0.76F, -72.0F, 6.0F, 4.0F, 6.0F, 0.82F),
                new ArmSample(0.44F, -0.32F, -0.74F, -70.0F, 8.0F, 2.0F, 8.0F, 0.80F),
                new ArmSample(0.44F, -0.32F, -0.74F, -70.0F, 8.0F, 2.0F, 8.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.014F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 3. Природное восстановление (druid_recovery) — CALM, MAGIC_TWO_HANDED: лунная заземлённая медитация
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "druid_recovery", true, false, false,
                0.32F, 2.50F, 1.05F, 0.50F,
                2.5F, 0.88F, 0.12F,
                VfxMotif.LUNAR_MEND, 0x9BE7FF, 0x8EF0B8,
                ParticleTypes.END_ROD, ParticleTypes.SPORE_BLOSSOM_AIR,
                new ArmSample(0.36F, -0.38F, -0.70F, -58.0F, 18.0F, -10.0F, 22.0F, 0.80F),
                new ArmSample(0.36F, -0.38F, -0.70F, -58.0F, 18.0F, -10.0F, 22.0F, 0.80F),
                new ArmSample(0.42F, -0.36F, -0.68F, -62.0F, 12.0F, -4.0F, 28.0F, 0.80F),
                new ArmSample(0.42F, -0.36F, -0.68F, -62.0F, 12.0F, -4.0F, 28.0F, 0.80F),
                new ArmSample(0.30F, -0.26F, -0.76F, -72.0F, 22.0F, 8.0F, 24.0F, 0.82F),
                new ArmSample(0.30F, -0.26F, -0.76F, -72.0F, 22.0F, 8.0F, 24.0F, 0.82F),
                new ArmSample(0.32F, -0.30F, -0.74F, -68.0F, 20.0F, 4.0F, 22.0F, 0.80F),
                new ArmSample(0.32F, -0.30F, -0.74F, -68.0F, 20.0F, 4.0F, 22.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.015F, 2.2F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 4. Очарование животных и растений (charm_animals_and_plants) — CALM, MAGIC_ONE_HANDED: низкая раскрытая ладонь
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "charm_animals_and_plants", true, false, false,
                0.28F, 2.40F, 0.96F, 0.50F,
                2.7F, 0.86F, 0.14F,
                VfxMotif.NATURE_CHARM_LEAVES, 0x62D980, 0xD8F8BA,
                ParticleTypes.SPORE_BLOSSOM_AIR, ParticleTypes.HAPPY_VILLAGER,
                OFF_LOW,
                new ArmSample(0.34F, -0.38F, -0.70F, -58.0F, 16.0F, -8.0F, 26.0F, 0.80F),
                OFF_LOW,
                new ArmSample(0.38F, -0.36F, -0.66F, -60.0F, 12.0F, -4.0F, 28.0F, 0.80F),
                OFF_LOW,
                new ArmSample(0.28F, -0.32F, -0.82F, -70.0F, 18.0F, 6.0F, 34.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.30F, -0.34F, -0.78F, -66.0F, 16.0F, 4.0F, 30.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.013F, 2.2F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 5. Погашение стихий (dampen_elements) — AGGRESSIVE, MAGIC_ONE_HANDED: быстрый боковой отвод стихии ладонью
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "dampen_elements", false, false, false,
                0.16F, 1.75F, 0.40F, 0.28F,
                6.2F, 0.58F, 1.32F,
                VfxMotif.DAMPEN_ELEMENTS_WARD, 0x76D6B8, 0xE2FFF5,
                ParticleTypes.CLOUD, ParticleTypes.END_ROD,
                OFF_LOW,
                new ArmSample(0.34F, -0.34F, -0.70F, -64.0F, 18.0F, -10.0F, 18.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.24F, -0.36F, -0.62F, -58.0F, 30.0F, -18.0F, 24.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.48F, -0.28F, -0.82F, -78.0F, -4.0F, 18.0F, 10.0F, 0.84F),
                OFF_LOW,
                new ArmSample(0.50F, -0.30F, -0.80F, -76.0F, -6.0F, 20.0F, 8.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.012F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // ==================== ЖРЕЦ СВЕТА / ЖИЗНИ / БУРИ (5 — Elevated Prayer / Beacon) ====================

        // 6. Изгнание нежити (turn_undead) — AGGRESSIVE, MAGIC_ONE_HANDED: высокое вознесение реликвии
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "turn_undead", false, false, false,
                0.22F, 1.95F, 0.50F, 0.32F,
                5.8F, 0.58F, 1.32F,
                VfxMotif.TURN_UNDEAD_HALO, 0xFFD966, 0xFFF7D6,
                ParticleTypes.END_ROD, ParticleTypes.FLAME,
                OFF_LOW,
                new ArmSample(0.34F, -0.32F, -0.72F, -68.0F, 16.0F, -6.0F, 16.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.38F, -0.38F, -0.60F, -54.0F, 22.0F, -14.0F, 14.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.28F, -0.20F, -0.86F, -84.0F, 10.0F, 10.0F, 26.0F, 0.84F),
                OFF_LOW,
                new ArmSample(0.30F, -0.22F, -0.84F, -82.0F, 12.0F, 8.0F, 22.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.2F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 7. Сохранение жизни (preserve_life) — CALM, MAGIC_TWO_HANDED: благословляющая чаша двумя ладонями
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "preserve_life", true, false, false,
                0.30F, 2.40F, 1.00F, 0.50F,
                2.6F, 0.86F, 0.14F,
                VfxMotif.PRESERVE_LIFE_BLOOM, 0xFFE38A, 0x7CE89F,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD,
                new ArmSample(0.32F, -0.32F, -0.72F, -64.0F, 22.0F, -10.0F, 26.0F, 0.80F),
                new ArmSample(0.32F, -0.32F, -0.72F, -64.0F, 22.0F, -10.0F, 26.0F, 0.80F),
                new ArmSample(0.28F, -0.36F, -0.66F, -58.0F, 26.0F, -14.0F, 30.0F, 0.80F),
                new ArmSample(0.28F, -0.36F, -0.66F, -58.0F, 26.0F, -14.0F, 30.0F, 0.80F),
                new ArmSample(0.38F, -0.22F, -0.80F, -78.0F, 12.0F, 6.0F, 24.0F, 0.84F),
                new ArmSample(0.38F, -0.22F, -0.80F, -78.0F, 12.0F, 6.0F, 24.0F, 0.84F),
                new ArmSample(0.40F, -0.24F, -0.78F, -74.0F, 14.0F, 4.0F, 22.0F, 0.82F),
                new ArmSample(0.40F, -0.24F, -0.78F, -74.0F, 14.0F, 4.0F, 22.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.009F, 0.014F, 2.0F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 8. Сияние рассвета (radiance_of_the_dawn) — AGGRESSIVE, MAGIC_TWO_HANDED: сбор у лба и солнечный взрыв вширь
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "radiance_of_the_dawn", false, false, false,
                0.22F, 1.85F, 0.52F, 0.34F,
                5.9F, 0.56F, 1.38F,
                VfxMotif.DAWN_SUNBURST, 0xFFBA49, 0xFFF6C2,
                ParticleTypes.FLAME, ParticleTypes.END_ROD,
                new ArmSample(0.34F, -0.30F, -0.70F, -68.0F, 20.0F, -10.0F, 14.0F, 0.80F),
                new ArmSample(0.34F, -0.30F, -0.70F, -68.0F, 20.0F, -10.0F, 14.0F, 0.80F),
                new ArmSample(0.22F, -0.26F, -0.58F, -62.0F, 34.0F, -20.0F, 24.0F, 0.82F),
                new ArmSample(0.22F, -0.26F, -0.58F, -62.0F, 34.0F, -20.0F, 24.0F, 0.82F),
                new ArmSample(0.54F, -0.20F, -0.82F, -84.0F, -10.0F, 16.0F, 4.0F, 0.84F),
                new ArmSample(0.54F, -0.20F, -0.82F, -84.0F, -10.0F, 16.0F, 4.0F, 0.84F),
                new ArmSample(0.56F, -0.22F, -0.84F, -86.0F, -12.0F, 18.0F, 2.0F, 0.84F),
                new ArmSample(0.56F, -0.22F, -0.84F, -86.0F, -12.0F, 18.0F, 2.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.014F, 2.8F, 3.0F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 9. Оберегающая вспышка (warding_flare) — AGGRESSIVE, MAGIC_ONE_HANDED: молниеносная вспышка ладонью
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "warding_flare", false, false, false,
                0.14F, 1.70F, 0.38F, 0.26F,
                6.6F, 0.56F, 1.40F,
                VfxMotif.WARDING_FLARE_RING, 0xFFF2A6, 0xFFFFFF,
                ParticleTypes.FLASH, ParticleTypes.END_ROD,
                OFF_LOW,
                new ArmSample(0.32F, -0.32F, -0.70F, -68.0F, 18.0F, -10.0F, 16.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.38F, -0.36F, -0.56F, -54.0F, 24.0F, -16.0F, 20.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.24F, -0.24F, -0.86F, -86.0F, 10.0F, 8.0F, 28.0F, 0.84F),
                OFF_LOW,
                new ArmSample(0.26F, -0.26F, -0.88F, -88.0F, 12.0F, 10.0F, 30.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 10. Гнев бури (wrath_of_the_storm) — AGGRESSIVE, MAGIC_ONE_HANDED: рваный громовой щелчок-отпор
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "wrath_of_the_storm", false, false, false,
                0.15F, 1.60F, 0.40F, 0.27F,
                6.5F, 0.54F, 1.44F,
                VfxMotif.STORM_REBUKE, 0x6EC8FF, 0xDCEEFF,
                ParticleTypes.ELECTRIC_SPARK, ParticleTypes.CLOUD,
                OFF_LOW,
                new ArmSample(0.34F, -0.32F, -0.72F, -66.0F, 16.0F, -8.0F, 12.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.46F, -0.24F, -0.60F, -78.0F, 4.0F, -16.0F, -6.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.22F, -0.30F, -0.88F, -84.0F, 24.0F, 18.0F, 22.0F, 0.84F),
                OFF_LOW,
                new ArmSample(0.20F, -0.32F, -0.90F, -86.0F, 28.0F, 22.0F, 24.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.013F, 0.014F, 3.2F, 3.4F, 0.0F, 0.0F, 0.004F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // ==================== ЖРЕЦ ВОЙНЫ (3 — Weapon-Channel & War Crest) ====================

        // 11. Боевой жрец (war_priest_attack) — AGGRESSIVE, MAGIC_WEAPON_CHANNEL: тяжёлый крестоносный удар
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "war_priest_attack", false, true, false,
                0.18F, 1.65F, 0.44F, 0.30F,
                6.2F, 0.55F, 1.40F,
                VfxMotif.WAR_PRIEST_CLEAVE, 0xE8D48E, 0xFFF5D4,
                ParticleTypes.CRIT, ParticleTypes.END_ROD,
                OFF_LOW,
                new ArmSample(0.40F, -0.32F, -0.74F, 10.0F, 6.0F, 2.0F, 4.0F, 0.86F),
                new ArmSample(0.34F, -0.38F, -0.58F, -52.0F, 24.0F, -16.0F, 14.0F, 0.80F),
                new ArmSample(0.48F, -0.22F, -0.60F, 28.0F, -10.0F, -12.0F, -8.0F, 0.86F),
                new ArmSample(0.46F, -0.34F, -0.70F, -76.0F, 4.0F, 4.0F, -2.0F, 0.80F),
                new ArmSample(0.24F, -0.36F, -0.94F, -24.0F, 28.0F, 22.0F, 18.0F, 0.86F),
                new ArmSample(0.48F, -0.36F, -0.68F, -72.0F, 2.0F, 8.0F, -4.0F, 0.80F),
                new ArmSample(0.22F, -0.38F, -0.96F, -28.0F, 32.0F, 26.0F, 22.0F, 0.86F),
                new GripSample(2.0F, 2.0F, 2.0F),
                new GripSample(20.0F, -8.0F, -8.0F),
                new GripSample(-24.0F, 14.0F, 16.0F),
                new GripSample(-28.0F, 18.0F, 20.0F),
                0.011F, 0.013F, 2.8F, 3.0F, 2.8F, 2.8F, 0.0F,
                true, -16.0F, 0.11F, 18.0F,
                null, PresentationMode.MAGIC_WEAPON_CHANNEL
        ));

        // 12. Направленный удар (guided_strike) — AGGRESSIVE, MAGIC_WEAPON_CHANNEL: точный выверенный выпад светом
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "guided_strike", false, true, false,
                0.18F, 1.80F, 0.40F, 0.30F,
                6.4F, 0.58F, 1.34F,
                VfxMotif.GUIDED_BEAM, 0xFFE699, 0xFFFFFF,
                ParticleTypes.END_ROD, ParticleTypes.CRIT,
                OFF_LOW,
                new ArmSample(0.32F, -0.30F, -0.76F, 4.0F, 16.0F, 6.0F, 6.0F, 0.86F),
                new ArmSample(0.32F, -0.34F, -0.66F, -62.0F, 24.0F, -10.0F, 14.0F, 0.80F),
                new ArmSample(0.36F, -0.30F, -0.64F, 6.0F, 12.0F, 4.0F, 2.0F, 0.86F),
                new ArmSample(0.42F, -0.32F, -0.72F, -72.0F, 10.0F, 2.0F, 6.0F, 0.80F),
                new ArmSample(0.20F, -0.28F, -0.96F, -14.0F, 24.0F, 8.0F, 14.0F, 0.86F),
                new ArmSample(0.44F, -0.34F, -0.70F, -70.0F, 8.0F, 4.0F, 4.0F, 0.80F),
                new ArmSample(0.18F, -0.29F, -0.98F, -18.0F, 26.0F, 10.0F, 16.0F, 0.86F),
                new GripSample(0.0F, 6.0F, 4.0F),
                new GripSample(6.0F, 4.0F, 0.0F),
                new GripSample(-20.0F, 14.0F, 8.0F),
                new GripSample(-22.0F, 16.0F, 10.0F),
                0.009F, 0.011F, 2.2F, 2.4F, 2.2F, 2.2F, 0.0F,
                true, -14.0F, 0.10F, 16.0F,
                null, PresentationMode.MAGIC_WEAPON_CHANNEL
        ));

        // 13. Благословение бога войны (war_gods_blessing) — AGGRESSIVE, MAGIC_ONE_HANDED: чёткий боевой салют
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "war_gods_blessing", false, false, false,
                0.18F, 1.85F, 0.44F, 0.30F,
                5.9F, 0.58F, 1.32F,
                VfxMotif.WAR_BLESSING_CREST, 0xFFCC4D, 0xFFF3C4,
                ParticleTypes.END_ROD, ParticleTypes.CRIT,
                OFF_LOW,
                new ArmSample(0.34F, -0.32F, -0.70F, -66.0F, 18.0F, -10.0F, 14.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.24F, -0.30F, -0.58F, -54.0F, 32.0F, -20.0F, 20.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.30F, -0.20F, -0.82F, -84.0F, 14.0F, 8.0F, 14.0F, 0.84F),
                OFF_LOW,
                new ArmSample(0.32F, -0.22F, -0.80F, -82.0F, 12.0F, 6.0F, 12.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.4F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // ==================== ЖРЕЦ ОБМАНА (3 — Asymmetric Veil / Shadow) ====================

        // 14. Благословение плута (blessing_of_the_trickster) — CALM, MAGIC_ONE_HANDED: лукавый росчерк кистью
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "blessing_of_the_trickster", true, false, false,
                0.24F, 2.25F, 0.86F, 0.48F,
                2.8F, 0.84F, 0.16F,
                VfxMotif.TRICKSTER_VEIL, 0xB882F5, 0xE8D8FF,
                ParticleTypes.PORTAL, ParticleTypes.END_ROD,
                OFF_LOW,
                new ArmSample(0.34F, -0.32F, -0.70F, -64.0F, 18.0F, -10.0F, 14.0F, 0.80F),
                OFF_LOW,
                new ArmSample(0.28F, -0.30F, -0.68F, -60.0F, 28.0F, -18.0F, 24.0F, 0.80F),
                OFF_LOW,
                new ArmSample(0.44F, -0.26F, -0.78F, -74.0F, 4.0F, 14.0F, 6.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.40F, -0.28F, -0.76F, -70.0F, 8.0F, 10.0F, 10.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.013F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 15. Вызов двойника (invoke_duplicity) — CALM, MAGIC_TWO_HANDED: асимметричное «отделение отражения»
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "invoke_duplicity", true, false, false,
                0.28F, 2.40F, 1.02F, 0.50F,
                2.7F, 0.85F, 0.15F,
                VfxMotif.DUPLICITY_MIRROR, 0x9C7CFF, 0xD6C8FF,
                ParticleTypes.PORTAL, ParticleTypes.WITCH,
                new ArmSample(0.32F, -0.38F, -0.68F, -60.0F, 18.0F, -10.0F, 12.0F, 0.80F),
                new ArmSample(0.28F, -0.30F, -0.72F, -68.0F, 26.0F, -12.0F, 18.0F, 0.82F),
                new ArmSample(0.36F, -0.38F, -0.66F, -58.0F, 14.0F, -8.0F, 10.0F, 0.80F),
                new ArmSample(0.24F, -0.28F, -0.74F, -70.0F, 30.0F, -16.0F, 22.0F, 0.82F),
                new ArmSample(0.34F, -0.34F, -0.72F, -64.0F, 16.0F, -4.0F, 12.0F, 0.80F),
                new ArmSample(0.52F, -0.24F, -0.80F, -78.0F, -4.0F, 14.0F, 4.0F, 0.82F),
                new ArmSample(0.34F, -0.36F, -0.70F, -62.0F, 16.0F, -6.0F, 12.0F, 0.80F),
                new ArmSample(0.48F, -0.26F, -0.78F, -74.0F, 0.0F, 10.0F, 8.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.014F, 2.6F, 2.8F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 16. Плащ теней (cloak_of_shadows) — CALM, MAGIC_ONE_HANDED: диагональное укрытие вуалью тени
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "cloak_of_shadows", true, false, false,
                0.26F, 2.35F, 0.94F, 0.48F,
                2.7F, 0.86F, 0.14F,
                VfxMotif.SHADOW_CLOAK_DRAPE, 0x5E4FA2, 0xA89CE0,
                ParticleTypes.SMOKE, ParticleTypes.PORTAL,
                OFF_LOW,
                new ArmSample(0.44F, -0.26F, -0.68F, -70.0F, 8.0F, -8.0F, 10.0F, 0.80F),
                OFF_LOW,
                new ArmSample(0.48F, -0.24F, -0.64F, -72.0F, 2.0F, -14.0F, 6.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.22F, -0.34F, -0.78F, -62.0F, 34.0F, 20.0F, 24.0F, 0.82F),
                OFF_LOW,
                new ArmSample(0.26F, -0.32F, -0.74F, -64.0F, 28.0F, 14.0F, 20.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.013F, 2.2F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));
    }
}
