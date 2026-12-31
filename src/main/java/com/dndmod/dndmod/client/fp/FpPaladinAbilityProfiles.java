package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для всех 8 активных умений Паладина
 * (стандарт Punchy! 2.5+ / 2.6, Camera Lock 0.0°):
 * - 6 неатакующих действий (CALM, единое благородное семейство клятв с вариациями углов и сильно разными 3D-эффектами):
 *   lay_on_hands, sacred_weapon, turn_the_unholy, turn_the_faithless, abjure_enemy, vow_of_enmity.
 * - 2 атакующих действия (спокойное собранное начало -> решительный удар, AGGRESSIVE без тремора):
 *   natures_wrath (лозы Клятвы Древних) и divine_punishment (Божественная кара с оружием и реакцией на попадание).
 */
public final class FpPaladinAbilityProfiles {

    private FpPaladinAbilityProfiles() {
    }

    public static void registerAll() {
        // 1. Наложение рук (lay_on_hands) — CALM
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "lay_on_hands", true, false, false,
                0.30F, 1.75F, 1.00F, 0.50F,
                2.9F, 0.90F, 0.08F,
                VfxMotif.LAY_ON_HANDS_WARMTH, 0x62E09C, 0xFFE699,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.42F, -0.29F, -0.79F, -46.0F, 17.0F, -5.0F, -7.0F, 0.83F),
                new ArmSample(0.48F, -0.29F, -0.79F, -46.0F, 7.0F, -15.0F, -13.0F, 0.83F),
                new ArmSample(0.38F, -0.24F, -0.86F, -40.0F, 22.0F, 0.0F, -3.0F, 0.83F),
                new ArmSample(0.52F, -0.24F, -0.86F, -40.0F, 2.0F, -20.0F, -16.0F, 0.84F),
                new ArmSample(0.42F, -0.29F, -0.79F, -46.0F, 17.0F, -5.0F, -7.0F, 0.83F),
                new ArmSample(0.48F, -0.29F, -0.79F, -46.0F, 7.0F, -15.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(5.0F, -4.0F, -4.0F),
                new GripSample(10.0F, -8.0F, -8.0F),
                new GripSample(5.0F, -4.0F, -4.0F),
                0.009F, 0.013F, 2.0F, 2.0F, 1.5F, 1.5F, 0.0F
        ));

        // 2. Священное оружие (sacred_weapon) — CALM + оружие
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "sacred_weapon", true, true, false,
                0.30F, 1.75F, 1.02F, 0.50F,
                3.0F, 0.89F, 0.10F,
                VfxMotif.SACRED_WEAPON_HALO, 0xFFD966, 0xFFFFFF,
                ParticleTypes.GLOW, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.51F, -0.28F, -0.77F, -46.0F, 2.0F, -17.0F, -13.0F, 0.83F),
                new ArmSample(0.46F, -0.26F, -0.77F, -46.0F, 10.0F, -13.0F, -11.0F, 0.85F),
                new ArmSample(0.57F, -0.21F, -0.81F, -40.0F, -6.0F, -23.0F, -18.0F, 0.83F),
                new ArmSample(0.47F, -0.18F, -0.81F, -39.0F, 6.0F, -17.0F, -14.0F, 0.86F),
                new ArmSample(0.51F, -0.28F, -0.77F, -46.0F, 3.0F, -16.0F, -13.0F, 0.83F),
                new ArmSample(0.46F, -0.26F, -0.77F, -47.0F, 10.0F, -13.0F, -11.0F, 0.85F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(7.0F, -3.0F, -3.0F),
                new GripSample(14.0F, -7.0F, -6.0F),
                new GripSample(7.0F, -3.0F, -3.0F),
                0.009F, 0.012F, 1.9F, 1.9F, 1.5F, 1.5F, 0.0F
        ));

        // 3. Изгнание нечестивых (turn_the_unholy, Клятва Преданности) — CALM
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "turn_the_unholy", true, false, false,
                0.30F, 1.70F, 0.98F, 0.50F,
                3.2F, 0.88F, 0.11F,
                VfxMotif.TURN_UNHOLY_CROSS, 0xFFF2B2, 0xFFFFFF,
                ParticleTypes.END_ROD, ParticleTypes.WAX_ON,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.49F, -0.30F, -0.73F, -48.0F, 5.0F, -15.0F, -12.0F, 0.82F),
                new ArmSample(0.48F, -0.25F, -0.78F, -43.0F, 7.0F, -14.0F, -12.0F, 0.83F),
                new ArmSample(0.53F, -0.26F, -0.72F, -44.0F, -2.0F, -19.0F, -15.0F, 0.82F),
                new ArmSample(0.51F, -0.16F, -0.83F, -35.0F, 2.0F, -18.0F, -14.0F, 0.84F),
                new ArmSample(0.49F, -0.30F, -0.73F, -48.0F, 5.0F, -14.0F, -12.0F, 0.82F),
                new ArmSample(0.48F, -0.25F, -0.78F, -44.0F, 7.0F, -14.0F, -12.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(7.0F, -4.0F, -3.0F),
                new GripSample(14.0F, -8.0F, -7.0F),
                new GripSample(7.0F, -4.0F, -3.0F),
                0.009F, 0.013F, 2.0F, 2.0F, 1.5F, 1.5F, 0.0F
        ));

        // 4. Изгнание неверных (turn_the_faithless, Клятва Древних) — CALM
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "turn_the_faithless", true, false, false,
                0.30F, 1.75F, 1.02F, 0.50F,
                3.0F, 0.89F, 0.10F,
                VfxMotif.TURN_FAITHLESS_WREATH, 0x5CE08B, 0xF0DF8A,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.GLOW,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.42F, -0.27F, -0.77F, -45.0F, 17.0F, -5.0F, -7.0F, 0.83F),
                new ArmSample(0.49F, -0.26F, -0.78F, -44.0F, 6.0F, -16.0F, -12.0F, 0.83F),
                new ArmSample(0.39F, -0.20F, -0.81F, -38.0F, 22.0F, 0.0F, -4.0F, 0.83F),
                new ArmSample(0.54F, -0.18F, -0.82F, -36.0F, 0.0F, -21.0F, -16.0F, 0.84F),
                new ArmSample(0.42F, -0.27F, -0.77F, -45.0F, 17.0F, -5.0F, -7.0F, 0.83F),
                new ArmSample(0.49F, -0.26F, -0.77F, -44.0F, 6.0F, -15.0F, -12.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(6.0F, -5.0F, -5.0F),
                new GripSample(13.0F, -9.0F, -9.0F),
                new GripSample(6.0F, -4.0F, -4.0F),
                0.009F, 0.013F, 2.0F, 2.0F, 1.5F, 1.5F, 0.0F
        ));

        // 5. Порицание врага (abjure_enemy, Клятва Мести) — CALM
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "abjure_enemy", true, false, false,
                0.28F, 1.65F, 0.94F, 0.48F,
                3.4F, 0.87F, 0.13F,
                VfxMotif.ABJURE_ENEMY_BRAND, 0xD94136, 0xFFB84D,
                ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.48F, -0.31F, -0.71F, -48.0F, 6.0F, -14.0F, -12.0F, 0.82F),
                new ArmSample(0.47F, -0.28F, -0.79F, -57.0F, 9.0F, -13.0F, -11.0F, 0.83F),
                new ArmSample(0.51F, -0.28F, -0.70F, -44.0F, 0.0F, -18.0F, -14.0F, 0.82F),
                new ArmSample(0.49F, -0.22F, -0.87F, -62.0F, 6.0F, -16.0F, -13.0F, 0.84F),
                new ArmSample(0.48F, -0.31F, -0.71F, -48.0F, 6.0F, -14.0F, -12.0F, 0.82F),
                new ArmSample(0.47F, -0.28F, -0.79F, -57.0F, 9.0F, -13.0F, -11.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-7.0F, -3.0F, -2.0F),
                new GripSample(-14.0F, -6.0F, -5.0F),
                new GripSample(-7.0F, -3.0F, -2.0F),
                0.008F, 0.011F, 1.8F, 1.9F, 1.4F, 1.4F, 0.0F
        ));

        // 6. Обет вражды (vow_of_enmity, Клятва Мести, БД) — CALM
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "vow_of_enmity", true, false, false,
                0.26F, 1.60F, 0.86F, 0.46F,
                3.5F, 0.87F, 0.13F,
                VfxMotif.VOW_OF_ENMITY_MARK, 0xE62E3D, 0xFFE066,
                ParticleTypes.FLAME, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.50F, -0.30F, -0.71F, -47.0F, 4.0F, -16.0F, -12.0F, 0.82F),
                new ArmSample(0.47F, -0.27F, -0.78F, -55.0F, 8.0F, -14.0F, -12.0F, 0.83F),
                new ArmSample(0.54F, -0.26F, -0.70F, -42.0F, -3.0F, -21.0F, -16.0F, 0.82F),
                new ArmSample(0.48F, -0.20F, -0.84F, -58.0F, 4.0F, -18.0F, -14.0F, 0.84F),
                new ArmSample(0.49F, -0.30F, -0.71F, -47.0F, 5.0F, -15.0F, -12.0F, 0.82F),
                new ArmSample(0.46F, -0.27F, -0.78F, -55.0F, 8.0F, -14.0F, -12.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-5.0F, -4.0F, -4.0F),
                new GripSample(-10.0F, -8.0F, -8.0F),
                new GripSample(-5.0F, -4.0F, -4.0F),
                0.008F, 0.011F, 1.8F, 1.9F, 1.4F, 1.4F, 0.0F
        ));

        // 7. Гнев природы (natures_wrath, Клятва Древних) — спокойное начало -> резкий выпуск лоз
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "natures_wrath", false, false, false,
                0.22F, 1.40F, 0.60F, 0.36F,
                5.3F, 0.70F, 0.92F,
                VfxMotif.NATURES_WRATH_VINES, 0x3FD67C, 0xE6FFF0,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.84F),
                new ArmSample(0.51F, -0.26F, -0.68F, -40.0F, 0.0F, -20.0F, -15.0F, 0.83F),
                new ArmSample(0.39F, -0.26F, -0.68F, -40.0F, 24.0F, 0.0F, -4.0F, 0.85F),
                new ArmSample(0.37F, -0.29F, -0.89F, -66.0F, 28.0F, 6.0F, 6.0F, 0.84F),
                new ArmSample(0.53F, -0.29F, -0.89F, -66.0F, -4.0F, -26.0F, -20.0F, 0.86F),
                new ArmSample(0.35F, -0.30F, -0.90F, -68.0F, 30.0F, 8.0F, 8.0F, 0.84F),
                new ArmSample(0.55F, -0.30F, -0.90F, -68.0F, -6.0F, -28.0F, -22.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(10.0F, 8.0F, 8.0F),
                new GripSample(-18.0F, -14.0F, -18.0F),
                new GripSample(-20.0F, -16.0F, -20.0F),
                0.007F, 0.009F, 2.0F, 2.0F, 1.6F, 1.6F, 0.0F
        ));

        // 8. Божественная кара (divine_punishment) — спокойный высокий замах освящения -> сокрушительный удар + реакция на попадание
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "divine_punishment", false, true, false,
                0.22F, 1.40F, 0.58F, 0.36F,
                5.6F, 0.68F, 0.96F,
                VfxMotif.DIVINE_SMITE_PILLAR, 0xFFB830, 0xFFFCE0,
                ParticleTypes.END_ROD, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.41F, -0.24F, -0.75F, -40.0F, 24.0F, 0.0F, -4.0F, 0.84F),
                new ArmSample(0.50F, -0.16F, -0.69F, -32.0F, 2.0F, -24.0F, -18.0F, 0.86F),
                new ArmSample(0.51F, -0.37F, -0.66F, -42.0F, -2.0F, -20.0F, -16.0F, 0.83F),
                new ArmSample(0.43F, -0.32F, -0.89F, -72.0F, 30.0F, 10.0F, 10.0F, 0.87F),
                new ArmSample(0.52F, -0.38F, -0.65F, -40.0F, -4.0F, -22.0F, -18.0F, 0.83F),
                new ArmSample(0.42F, -0.33F, -0.90F, -74.0F, 32.0F, 12.0F, 12.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(20.0F, -10.0F, -12.0F),
                new GripSample(-24.0F, 16.0F, 24.0F),
                new GripSample(-26.0F, 18.0F, 26.0F),
                0.007F, 0.009F, 2.0F, 2.1F, 1.6F, 1.8F, 0.0F,
                true, 19.0F, 0.065F, 24.0F
        ));
    }
}
