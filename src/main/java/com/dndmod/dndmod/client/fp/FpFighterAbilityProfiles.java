package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для оставшихся 4 активных классовых действий Воина
 * (стандарт Punchy! 2.5+ / 2.6, резко но выверено, без тремора и строго Camera Lock 0.0°):
 * - second_wind (БД, CALM): собранный стабилизирующий вдох и выдох восстановления сил;
 * - action_surge (ОД, AGGRESSIVE): чёткий взрывной импульс готовности к дополнительному действию;
 * - weapon_bond (БД, AGGRESSIVE + оружие): начертание рунической печати и перехват привязанного клинка;
 * - war_magic_attack (БД, AGGRESSIVE + оружие + hit-reaction): передача остаточного импульса заговора в клинок и выверенный разрез.
 */
public final class FpFighterAbilityProfiles {

    private FpFighterAbilityProfiles() {
    }

    public static void registerAll() {
        // 1. Второе дыхание (second_wind) — Воин 1 ур., БД, CALM
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "second_wind", true, false, false,
                0.30F, 1.70F, 0.94F, 0.48F,
                3.3F, 0.88F, 0.12F,
                VfxMotif.SECOND_WIND_BREATH, 0x4FD68E, 0xF2E59B,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.50F, -0.27F, -0.70F, -43.0F, 5.0F, -15.0F, -12.0F, 0.83F),
                new ArmSample(0.40F, -0.27F, -0.70F, -43.0F, 19.0F, -5.0F, -7.0F, 0.84F),
                new ArmSample(0.41F, -0.22F, -0.78F, -37.0F, 20.0F, -3.0F, -6.0F, 0.83F),
                new ArmSample(0.49F, -0.22F, -0.78F, -37.0F, 4.0F, -17.0F, -14.0F, 0.84F),
                new ArmSample(0.43F, -0.28F, -0.75F, -45.0F, 16.0F, -6.0F, -8.0F, 0.83F),
                new ArmSample(0.47F, -0.28F, -0.75F, -45.0F, 8.0F, -14.0F, -12.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(6.0F, 5.0F, 4.0F),
                new GripSample(12.0F, -6.0F, -6.0F),
                new GripSample(6.0F, -3.0F, -3.0F),
                0.010F, 0.015F, 2.4F, 2.4F, 1.8F, 1.8F, 0.0F,
                false, 0.0F, 0.0F, 0.0F
        ));

        // 2. Всплеск действий (action_surge) — Воин 2 ур., AGGRESSIVE
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "action_surge", false, false, false,
                0.19F, 1.25F, 0.50F, 0.31F,
                5.7F, 0.68F, 0.96F,
                VfxMotif.ACTION_SURGE_BURST, 0xDCE6F2, 0xFFD166,
                ParticleTypes.CRIT, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.71F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.45F, -0.34F, -0.71F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.54F, -0.26F, -0.63F, -40.0F, -2.0F, -22.0F, -18.0F, 0.84F),
                new ArmSample(0.36F, -0.26F, -0.63F, -40.0F, 28.0F, 2.0F, 0.0F, 0.86F),
                new ArmSample(0.37F, -0.30F, -0.85F, -68.0F, 28.0F, 8.0F, 8.0F, 0.84F),
                new ArmSample(0.53F, -0.30F, -0.85F, -68.0F, -2.0F, -28.0F, -22.0F, 0.86F),
                new ArmSample(0.35F, -0.31F, -0.86F, -70.0F, 30.0F, 10.0F, 10.0F, 0.84F),
                new ArmSample(0.55F, -0.31F, -0.86F, -70.0F, -4.0F, -30.0F, -24.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(12.0F, 10.0F, 10.0F),
                new GripSample(-18.0F, -14.0F, -20.0F),
                new GripSample(-20.0F, -16.0F, -22.0F),
                0.007F, 0.009F, 2.0F, 2.1F, 1.6F, 1.6F, 0.0F,
                false, 0.0F, 0.0F, 0.0F
        ));

        // 3. Связь с оружием (weapon_bond) — Мистический рыцарь 3 ур., БД, AGGRESSIVE + оружие
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "weapon_bond", false, true, false,
                0.20F, 1.35F, 0.52F, 0.32F,
                5.5F, 0.70F, 0.92F,
                VfxMotif.WEAPON_BOND_SEAL, 0x5CC8FF, 0xE6F4FF,
                ParticleTypes.ENCHANT, ParticleTypes.PORTAL,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.45F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.39F, -0.30F, -0.82F, -44.0F, 30.0F, 2.0F, -2.0F, 0.84F),
                new ArmSample(0.51F, -0.25F, -0.80F, -40.0F, 2.0F, -28.0F, -20.0F, 0.86F),
                new ArmSample(0.50F, -0.26F, -0.86F, -62.0F, -2.0F, -26.0F, -18.0F, 0.84F),
                new ArmSample(0.51F, -0.33F, -0.65F, -64.0F, 18.0F, 0.0F, 2.0F, 0.86F),
                new ArmSample(0.51F, -0.25F, -0.87F, -64.0F, -4.0F, -28.0F, -20.0F, 0.84F),
                new ArmSample(0.50F, -0.34F, -0.64F, -66.0F, 20.0F, 2.0F, 4.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(16.0F, -12.0F, -20.0F),
                new GripSample(-14.0F, 10.0F, 20.0F),
                new GripSample(-16.0F, 12.0F, 22.0F),
                0.006F, 0.008F, 1.8F, 1.9F, 1.6F, 1.8F, 0.0F,
                false, 0.0F, 0.0F, 0.0F
        ));

        // 4. Удар боевой магии (war_magic_attack) — Мистический рыцарь 7 ур., БД, AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "war_magic_attack", false, true, false,
                0.19F, 1.25F, 0.48F, 0.30F,
                5.8F, 0.66F, 1.02F,
                VfxMotif.WAR_MAGIC_SLASH, 0x70B8FF, 0xFFE38A,
                ParticleTypes.ENCHANTED_HIT, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.45F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.53F, -0.25F, -0.82F, -46.0F, -10.0F, -26.0F, -18.0F, 0.84F),
                new ArmSample(0.52F, -0.21F, -0.66F, -38.0F, 0.0F, -24.0F, -18.0F, 0.86F),
                new ArmSample(0.38F, -0.32F, -0.64F, -42.0F, 26.0F, 2.0F, 0.0F, 0.83F),
                new ArmSample(0.40F, -0.31F, -0.88F, -68.0F, 30.0F, 8.0F, 8.0F, 0.87F),
                new ArmSample(0.37F, -0.33F, -0.63F, -40.0F, 28.0F, 4.0F, 2.0F, 0.83F),
                new ArmSample(0.39F, -0.32F, -0.89F, -70.0F, 32.0F, 10.0F, 10.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(14.0F, -10.0F, -12.0F),
                new GripSample(-18.0F, 16.0F, 22.0F),
                new GripSample(-20.0F, 18.0F, 24.0F),
                0.007F, 0.009F, 2.0F, 2.1F, 1.8F, 1.8F, 0.0F,
                true, 17.0F, 0.060F, 22.0F
        ));
    }
}
