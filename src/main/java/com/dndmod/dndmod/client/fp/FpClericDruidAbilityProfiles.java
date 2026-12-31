package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Спокойные (CALM, стандарт Punchy! 2.5+ / 2.6, Camera Lock 0.0°) профили анимаций от первого лица
 * для всех активных классовых действий, бонусных действий и реакций Друида (3) и Жреца (13).
 * Все 17+ звериных форм wild_shape_* автоматически используют единый профиль "wild_shape".
 */
public final class FpClericDruidAbilityProfiles {

    private FpClericDruidAbilityProfiles() {
    }

    public static void registerAll() {
        // ==================== ДРУИД (3) ====================

        // 1. Дикий облик (единый профиль для всех wild_shape_*)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "wild_shape", true, false, false,
                0.30F, 1.70F, 0.96F, 0.50F,
                3.0F, 0.88F, 0.10F,
                VfxMotif.WILD_SHAPE_BLOOM, 0x4FD68E, 0xE8C872,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.51F, -0.28F, -0.76F, -44.0F, 4.0F, -16.0F, -12.0F, 0.83F),
                new ArmSample(0.39F, -0.28F, -0.76F, -44.0F, 20.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.42F, -0.21F, -0.81F, -36.0F, 22.0F, 1.0F, -2.0F, 0.83F),
                new ArmSample(0.48F, -0.21F, -0.81F, -36.0F, 2.0F, -21.0F, -16.0F, 0.83F),
                new ArmSample(0.44F, -0.28F, -0.76F, -44.0F, 17.0F, -5.0F, -6.0F, 0.83F),
                new ArmSample(0.46F, -0.28F, -0.76F, -44.0F, 7.0F, -15.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(6.0F, 6.0F, 5.0F),
                new GripSample(12.0F, -8.0F, -9.0F),
                new GripSample(6.0F, -4.0F, -4.0F),
                0.010F, 0.014F, 2.2F, 2.2F, 1.8F, 1.8F, 0.0F
        ));

        // 2. Возврат в человеческий облик (revert_form)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "revert_form", true, false, false,
                0.28F, 1.65F, 0.90F, 0.48F,
                3.0F, 0.89F, 0.08F,
                VfxMotif.REVERT_MIST, 0xA8E0C0, 0xF0F7F4,
                ParticleTypes.CLOUD, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.35F, -0.71F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.35F, -0.71F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.41F, -0.30F, -0.73F, -46.0F, 17.0F, -6.0F, -8.0F, 0.83F),
                new ArmSample(0.49F, -0.30F, -0.73F, -46.0F, 7.0F, -14.0F, -12.0F, 0.83F),
                new ArmSample(0.37F, -0.24F, -0.76F, -40.0F, 23.0F, -1.0F, -4.0F, 0.83F),
                new ArmSample(0.53F, -0.24F, -0.76F, -40.0F, 1.0F, -19.0F, -16.0F, 0.83F),
                new ArmSample(0.41F, -0.30F, -0.73F, -46.0F, 17.0F, -6.0F, -7.0F, 0.83F),
                new ArmSample(0.49F, -0.30F, -0.73F, -46.0F, 7.0F, -14.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(5.0F, -4.0F, -4.0F),
                new GripSample(10.0F, -8.0F, -8.0F),
                new GripSample(5.0F, -4.0F, -4.0F),
                0.009F, 0.013F, 2.0F, 2.0F, 1.6F, 1.6F, 0.0F
        ));

        // 3. Восстановление друида (druid_recovery)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "druid_recovery", true, false, false,
                0.30F, 1.75F, 1.02F, 0.50F,
                2.9F, 0.90F, 0.10F,
                VfxMotif.LUNAR_MEND, 0x9BE7FF, 0x8EF0B8,
                ParticleTypes.GLOW, ParticleTypes.HEART,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.49F, -0.26F, -0.76F, -44.0F, 6.0F, -16.0F, -12.0F, 0.83F),
                new ArmSample(0.41F, -0.26F, -0.76F, -44.0F, 18.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.47F, -0.18F, -0.80F, -36.0F, 1.0F, -22.0F, -18.0F, 0.83F),
                new ArmSample(0.43F, -0.18F, -0.80F, -36.0F, 23.0F, 2.0F, -2.0F, 0.83F),
                new ArmSample(0.46F, -0.26F, -0.76F, -44.0F, 7.0F, -16.0F, -13.0F, 0.83F),
                new ArmSample(0.44F, -0.26F, -0.76F, -44.0F, 17.0F, -4.0F, -6.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(6.0F, 5.0F, 5.0F),
                new GripSample(14.0F, 9.0F, 10.0F),
                new GripSample(7.0F, 4.0F, 5.0F),
                0.010F, 0.015F, 2.4F, 2.4F, 1.8F, 1.8F, 0.0F
        ));

        // ==================== ЖРЕЦ (13) ====================

        // 4. Изгнание нежити (turn_undead)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "turn_undead", true, false, false,
                0.30F, 1.70F, 1.00F, 0.50F,
                3.2F, 0.88F, 0.12F,
                VfxMotif.TURN_UNDEAD_HALO, 0xFFD966, 0xFFF7D6,
                ParticleTypes.END_ROD, ParticleTypes.WAX_ON,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.49F, -0.30F, -0.73F, -48.0F, 4.0F, -14.0F, -12.0F, 0.82F),
                new ArmSample(0.47F, -0.24F, -0.79F, -43.0F, 7.0F, -14.0F, -12.0F, 0.84F),
                new ArmSample(0.53F, -0.27F, -0.71F, -44.0F, -2.0F, -18.0F, -14.0F, 0.82F),
                new ArmSample(0.49F, -0.15F, -0.85F, -34.0F, 3.0F, -17.0F, -14.0F, 0.84F),
                new ArmSample(0.49F, -0.31F, -0.72F, -48.0F, 5.0F, -14.0F, -12.0F, 0.82F),
                new ArmSample(0.47F, -0.25F, -0.79F, -43.0F, 8.0F, -13.0F, -12.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(7.0F, -4.0F, -3.0F),
                new GripSample(14.0F, -7.0F, -6.0F),
                new GripSample(7.0F, -3.0F, -3.0F),
                0.009F, 0.013F, 2.0F, 2.0F, 1.5F, 1.5F, 0.0F
        ));

        // 5. Сохранение жизни (preserve_life)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "preserve_life", true, false, false,
                0.32F, 1.80F, 1.06F, 0.50F,
                2.9F, 0.90F, 0.09F,
                VfxMotif.PRESERVE_LIFE_BLOOM, 0xFFE38A, 0x7CE89F,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.41F, -0.28F, -0.77F, -45.0F, 18.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.49F, -0.28F, -0.77F, -45.0F, 6.0F, -16.0F, -12.0F, 0.83F),
                new ArmSample(0.36F, -0.20F, -0.82F, -38.0F, 25.0F, 3.0F, -2.0F, 0.83F),
                new ArmSample(0.54F, -0.20F, -0.82F, -38.0F, -1.0F, -23.0F, -18.0F, 0.84F),
                new ArmSample(0.41F, -0.27F, -0.77F, -45.0F, 18.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.49F, -0.27F, -0.77F, -45.0F, 6.0F, -16.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(6.0F, -5.0F, -5.0F),
                new GripSample(12.0F, -10.0F, -11.0F),
                new GripSample(6.0F, -5.0F, -5.0F),
                0.010F, 0.014F, 2.2F, 2.2F, 1.6F, 1.6F, 0.0F
        ));

        // 6. Сияние рассвета (radiance_of_the_dawn)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "radiance_of_the_dawn", true, false, false,
                0.32F, 1.75F, 1.04F, 0.50F,
                3.1F, 0.88F, 0.11F,
                VfxMotif.DAWN_SUNBURST, 0xFFBA49, 0xFFF6C2,
                ParticleTypes.FLAME, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.33F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.33F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.42F, -0.23F, -0.77F, -42.0F, 18.0F, -3.0F, -6.0F, 0.83F),
                new ArmSample(0.48F, -0.23F, -0.77F, -42.0F, 6.0F, -17.0F, -13.0F, 0.83F),
                new ArmSample(0.35F, -0.13F, -0.81F, -33.0F, 25.0F, 5.0F, 0.0F, 0.83F),
                new ArmSample(0.55F, -0.13F, -0.81F, -33.0F, -1.0F, -25.0F, -18.0F, 0.84F),
                new ArmSample(0.40F, -0.23F, -0.77F, -43.0F, 18.0F, -3.0F, -6.0F, 0.83F),
                new ArmSample(0.50F, -0.23F, -0.77F, -43.0F, 6.0F, -17.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(8.0F, -5.0F, -6.0F),
                new GripSample(15.0F, -10.0F, -12.0F),
                new GripSample(7.0F, -5.0F, -6.0F),
                0.010F, 0.015F, 2.2F, 2.3F, 1.8F, 1.8F, 0.0F
        ));

        // 7. Защищающая вспышка (warding_flare — Реакция)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "warding_flare", true, false, false,
                0.26F, 1.60F, 0.86F, 0.46F,
                3.5F, 0.86F, 0.14F,
                VfxMotif.WARDING_FLARE_RING, 0xFFF2A6, 0xFFFFFF,
                ParticleTypes.GLOW, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.48F, -0.31F, -0.74F, -48.0F, 8.0F, -13.0F, -11.0F, 0.82F),
                new ArmSample(0.47F, -0.28F, -0.77F, -46.0F, 6.0F, -15.0F, -12.0F, 0.83F),
                new ArmSample(0.50F, -0.28F, -0.75F, -45.0F, 4.0F, -16.0F, -12.0F, 0.82F),
                new ArmSample(0.50F, -0.22F, -0.84F, -39.0F, 0.0F, -20.0F, -16.0F, 0.84F),
                new ArmSample(0.47F, -0.31F, -0.73F, -49.0F, 8.0F, -13.0F, -11.0F, 0.82F),
                new ArmSample(0.47F, -0.28F, -0.78F, -46.0F, 6.0F, -15.0F, -12.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(5.0F, -5.0F, -4.0F),
                new GripSample(11.0F, -10.0F, -9.0F),
                new GripSample(5.0F, -5.0F, -4.0F),
                0.009F, 0.012F, 2.0F, 2.0F, 1.5F, 1.5F, 0.0F
        ));

        // 8. Гнев бури (wrath_of_the_storm — Реакция)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "wrath_of_the_storm", true, false, false,
                0.28F, 1.65F, 0.90F, 0.48F,
                3.4F, 0.86F, 0.15F,
                VfxMotif.STORM_REBUKE, 0x6EC8FF, 0xDCEEFF,
                ParticleTypes.ELECTRIC_SPARK, ParticleTypes.CLOUD,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.43F, -0.32F, -0.70F, -48.0F, 17.0F, -6.0F, -8.0F, 0.82F),
                new ArmSample(0.49F, -0.26F, -0.76F, -44.0F, 5.0F, -18.0F, -14.0F, 0.83F),
                new ArmSample(0.41F, -0.31F, -0.68F, -45.0F, 22.0F, -3.0F, -6.0F, 0.82F),
                new ArmSample(0.53F, -0.17F, -0.82F, -35.0F, -2.0F, -26.0F, -20.0F, 0.84F),
                new ArmSample(0.43F, -0.33F, -0.70F, -49.0F, 17.0F, -7.0F, -8.0F, 0.82F),
                new ArmSample(0.49F, -0.26F, -0.77F, -44.0F, 5.0F, -18.0F, -14.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(7.0F, -6.0F, -7.0F),
                new GripSample(15.0F, -12.0F, -14.0F),
                new GripSample(7.0F, -6.0F, -7.0F),
                0.009F, 0.013F, 2.2F, 2.2F, 1.6F, 1.6F, 0.0F
        ));

        // 9. Атака боевого священника (war_priest_attack — БД + оружие + мягкая реакция на попадание)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "war_priest_attack", true, true, false,
                0.26F, 1.60F, 0.88F, 0.48F,
                3.6F, 0.86F, 0.14F,
                VfxMotif.WAR_PRIEST_CLEAVE, 0xE8D48E, 0xFFF5D4,
                ParticleTypes.CRIT, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.43F, -0.31F, -0.71F, -49.0F, 7.0F, -14.0F, -11.0F, 0.82F),
                new ArmSample(0.48F, -0.28F, -0.76F, -59.0F, 20.0F, -4.0F, -6.0F, 0.85F),
                new ArmSample(0.47F, -0.29F, -0.69F, -46.0F, 2.0F, -18.0F, -14.0F, 0.82F),
                new ArmSample(0.43F, -0.25F, -0.83F, -64.0F, 26.0F, 2.0F, 0.0F, 0.86F),
                new ArmSample(0.46F, -0.32F, -0.71F, -49.0F, 7.0F, -14.0F, -11.0F, 0.82F),
                new ArmSample(0.44F, -0.30F, -0.77F, -59.0F, 20.0F, -4.0F, -6.0F, 0.85F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-6.0F, 6.0F, 7.0F),
                new GripSample(-12.0F, 12.0F, 15.0F),
                new GripSample(-6.0F, 6.0F, 7.0F),
                0.008F, 0.011F, 2.0F, 2.0F, 1.5F, 1.6F, 0.0F,
                true, 13.0F, 0.045F, 16.0F
        ));

        // 10. Направленный удар (guided_strike — + оружие + мягкая реакция на попадание)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "guided_strike", true, true, false,
                0.26F, 1.65F, 0.88F, 0.48F,
                3.5F, 0.87F, 0.12F,
                VfxMotif.GUIDED_BEAM, 0xFFE699, 0xFFFFFF,
                ParticleTypes.ENCHANTED_HIT, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.33F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.33F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.49F, -0.28F, -0.75F, -48.0F, 5.0F, -14.0F, -11.0F, 0.82F),
                new ArmSample(0.47F, -0.29F, -0.79F, -59.0F, 16.0F, -9.0F, -9.0F, 0.85F),
                new ArmSample(0.52F, -0.24F, -0.77F, -45.0F, 0.0F, -18.0F, -14.0F, 0.82F),
                new ArmSample(0.46F, -0.27F, -0.88F, -64.0F, 18.0F, -8.0F, -8.0F, 0.86F),
                new ArmSample(0.48F, -0.29F, -0.74F, -49.0F, 6.0F, -14.0F, -11.0F, 0.82F),
                new ArmSample(0.46F, -0.30F, -0.80F, -59.0F, 16.0F, -9.0F, -9.0F, 0.85F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-8.0F, 2.0F, 1.0F),
                new GripSample(-16.0F, 3.0F, 2.0F),
                new GripSample(-8.0F, 1.0F, 1.0F),
                0.007F, 0.010F, 1.8F, 1.8F, 1.4F, 1.4F, 0.0F,
                true, 12.0F, 0.042F, 14.0F
        ));

        // 11. Благословение бога войны (war_gods_blessing — Реакция/Действие)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "war_gods_blessing", true, false, false,
                0.28F, 1.70F, 0.94F, 0.48F,
                3.2F, 0.88F, 0.12F,
                VfxMotif.WAR_BLESSING_CREST, 0xFFCC4D, 0xFFF3C4,
                ParticleTypes.WAX_ON, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.50F, -0.29F, -0.72F, -47.0F, 4.0F, -16.0F, -12.0F, 0.82F),
                new ArmSample(0.48F, -0.26F, -0.78F, -45.0F, 7.0F, -15.0F, -12.0F, 0.83F),
                new ArmSample(0.54F, -0.25F, -0.70F, -43.0F, -2.0F, -21.0F, -16.0F, 0.82F),
                new ArmSample(0.51F, -0.18F, -0.83F, -38.0F, 1.0F, -20.0F, -15.0F, 0.84F),
                new ArmSample(0.49F, -0.30F, -0.72F, -48.0F, 5.0F, -15.0F, -12.0F, 0.82F),
                new ArmSample(0.48F, -0.26F, -0.78F, -45.0F, 7.0F, -15.0F, -12.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(6.0F, -4.0F, -4.0F),
                new GripSample(12.0F, -8.0F, -8.0F),
                new GripSample(6.0F, -4.0F, -4.0F),
                0.009F, 0.013F, 2.0F, 2.0F, 1.5F, 1.5F, 0.0F
        ));

        // 12. Благословение обманщика (blessing_of_the_trickster)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "blessing_of_the_trickster", true, false, false,
                0.28F, 1.70F, 0.96F, 0.50F,
                3.2F, 0.87F, 0.13F,
                VfxMotif.TRICKSTER_VEIL, 0xB882F5, 0xE8D8FF,
                ParticleTypes.PORTAL, ParticleTypes.GLOW,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.49F, -0.26F, -0.78F, -44.0F, 2.0F, -19.0F, -14.0F, 0.83F),
                new ArmSample(0.49F, -0.27F, -0.77F, -46.0F, 4.0F, -18.0F, -13.0F, 0.83F),
                new ArmSample(0.53F, -0.19F, -0.84F, -36.0F, -6.0F, -26.0F, -18.0F, 0.83F),
                new ArmSample(0.53F, -0.21F, -0.82F, -40.0F, -3.0F, -25.0F, -18.0F, 0.84F),
                new ArmSample(0.49F, -0.27F, -0.78F, -44.0F, 3.0F, -18.0F, -14.0F, 0.83F),
                new ArmSample(0.49F, -0.28F, -0.77F, -46.0F, 5.0F, -17.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(5.0F, -7.0F, -7.0F),
                new GripSample(10.0F, -14.0F, -14.0F),
                new GripSample(5.0F, -7.0F, -7.0F),
                0.010F, 0.014F, 2.3F, 2.2F, 1.8F, 1.8F, 0.0F
        ));

        // 13. Вызов двойника (invoke_duplicity)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "invoke_duplicity", true, false, false,
                0.30F, 1.75F, 1.00F, 0.50F,
                3.0F, 0.89F, 0.10F,
                VfxMotif.DUPLICITY_MIRROR, 0x9C7CFF, 0xD6C8FF,
                ParticleTypes.PORTAL, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.40F, -0.30F, -0.78F, -47.0F, 19.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.50F, -0.30F, -0.78F, -47.0F, 5.0F, -16.0F, -13.0F, 0.83F),
                new ArmSample(0.34F, -0.25F, -0.83F, -41.0F, 26.0F, 1.0F, -2.0F, 0.83F),
                new ArmSample(0.56F, -0.25F, -0.83F, -41.0F, -2.0F, -21.0F, -16.0F, 0.84F),
                new ArmSample(0.40F, -0.30F, -0.78F, -47.0F, 19.0F, -5.0F, -6.0F, 0.83F),
                new ArmSample(0.50F, -0.30F, -0.78F, -47.0F, 5.0F, -15.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(4.0F, -5.0F, -5.0F),
                new GripSample(9.0F, -11.0F, -10.0F),
                new GripSample(4.0F, -5.0F, -5.0F),
                0.010F, 0.013F, 2.2F, 2.1F, 1.6F, 1.6F, 0.0F
        ));

        // 14. Плащ теней (cloak_of_shadows)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "cloak_of_shadows", true, false, false,
                0.30F, 1.75F, 0.98F, 0.50F,
                2.9F, 0.90F, 0.08F,
                VfxMotif.SHADOW_CLOAK_DRAPE, 0x5E4FA2, 0xA89CE0,
                ParticleTypes.SQUID_INK, ParticleTypes.SMOKE,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.49F, -0.30F, -0.70F, -46.0F, 5.0F, -16.0F, -12.0F, 0.82F),
                new ArmSample(0.41F, -0.30F, -0.70F, -46.0F, 19.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.54F, -0.26F, -0.67F, -39.0F, -2.0F, -22.0F, -16.0F, 0.82F),
                new ArmSample(0.36F, -0.26F, -0.67F, -39.0F, 26.0F, 2.0F, -2.0F, 0.83F),
                new ArmSample(0.49F, -0.30F, -0.70F, -46.0F, 5.0F, -16.0F, -12.0F, 0.82F),
                new ArmSample(0.41F, -0.30F, -0.70F, -46.0F, 19.0F, -4.0F, -6.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(5.0F, 6.0F, 5.0F),
                new GripSample(11.0F, 12.0F, 10.0F),
                new GripSample(5.0F, 6.0F, 5.0F),
                0.009F, 0.012F, 1.8F, 1.9F, 1.5F, 1.5F, 0.0F
        ));

        // 15. Очарование животных и растений (charm_animals_and_plants)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "charm_animals_and_plants", true, false, false,
                0.32F, 1.80F, 1.08F, 0.50F,
                2.9F, 0.90F, 0.08F,
                VfxMotif.NATURE_CHARM_LEAVES, 0x62D980, 0xD8F8BA,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.HEART,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.40F, -0.29F, -0.78F, -47.0F, 17.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.50F, -0.29F, -0.78F, -47.0F, 7.0F, -16.0F, -13.0F, 0.83F),
                new ArmSample(0.35F, -0.24F, -0.83F, -42.0F, 23.0F, 3.0F, -2.0F, 0.83F),
                new ArmSample(0.55F, -0.24F, -0.83F, -42.0F, 1.0F, -23.0F, -18.0F, 0.83F),
                new ArmSample(0.40F, -0.29F, -0.78F, -47.0F, 17.0F, -4.0F, -6.0F, 0.83F),
                new ArmSample(0.50F, -0.29F, -0.78F, -47.0F, 7.0F, -16.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(5.0F, -4.0F, -5.0F),
                new GripSample(9.0F, -9.0F, -11.0F),
                new GripSample(4.0F, -4.0F, -5.0F),
                0.010F, 0.014F, 2.1F, 2.1F, 1.6F, 1.6F, 0.0F
        ));

        // 16. Сдерживание стихий (dampen_elements — Реакция)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "dampen_elements", true, false, false,
                0.26F, 1.60F, 0.88F, 0.46F,
                3.3F, 0.88F, 0.11F,
                VfxMotif.DAMPEN_ELEMENTS_WARD, 0x76D6B8, 0xE2FFF5,
                ParticleTypes.ENCHANT, ParticleTypes.GLOW,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.48F, -0.28F, -0.76F, -45.0F, 6.0F, -17.0F, -13.0F, 0.83F),
                new ArmSample(0.42F, -0.28F, -0.76F, -45.0F, 18.0F, -3.0F, -6.0F, 0.83F),
                new ArmSample(0.51F, -0.21F, -0.81F, -38.0F, 0.0F, -24.0F, -18.0F, 0.83F),
                new ArmSample(0.39F, -0.21F, -0.81F, -38.0F, 24.0F, 4.0F, -2.0F, 0.84F),
                new ArmSample(0.48F, -0.28F, -0.76F, -45.0F, 6.0F, -17.0F, -13.0F, 0.83F),
                new ArmSample(0.42F, -0.28F, -0.76F, -45.0F, 18.0F, -3.0F, -6.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(6.0F, 5.0F, 6.0F),
                new GripSample(12.0F, 10.0F, 12.0F),
                new GripSample(6.0F, 5.0F, 6.0F),
                0.009F, 0.012F, 2.0F, 2.0F, 1.5F, 1.5F, 0.0F
        ));
    }
}
