package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для Плута и Следопыта (6):
 * - Немагические (uncanny_dodge, dash, giant_slayer): строго VfxMotif.NONE, только живая физическая пластика.
 * - hunters_mark: сдержанный одноручный жест выслеживания (MAGIC_ONE_HANDED, сохраняет оружие/лук в другой руке).
 * - hail_of_thorns, lightning_arrow: луковая/стрелковая стойка (MARTIAL_RANGED_BOW, VFX на кончике лука).
 */
final class FpRogueRangerAbilityProfiles {

    private FpRogueRangerAbilityProfiles() {
    }

    static void registerAll() {
        // 1. Невероятное уклонение (uncanny_dodge) — AGGRESSIVE, VfxMotif.NONE: резкий боковой нырок/уклон
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "uncanny_dodge", false, false, false,
                0.14F, 1.55F, 0.36F, 0.26F,
                6.8F, 0.54F, 1.44F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CLOUD, null,
                new ArmSample(0.38F, -0.34F, -0.68F, -68.0F, 18.0F, -14.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.32F, -0.70F, -70.0F, 22.0F, -12.0F, 12.0F, 0.80F),
                new ArmSample(0.26F, -0.40F, -0.60F, -56.0F, 34.0F, -24.0F, 20.0F, 0.80F),
                new ArmSample(0.28F, -0.38F, -0.62F, -58.0F, 30.0F, -22.0F, 18.0F, 0.80F),
                new ArmSample(0.50F, -0.28F, -0.74F, -82.0F, 2.0F, 14.0F, -8.0F, 0.82F),
                new ArmSample(0.20F, -0.30F, -0.76F, -76.0F, 34.0F, 20.0F, 20.0F, 0.82F),
                new ArmSample(0.52F, -0.30F, -0.72F, -80.0F, 0.0F, 16.0F, -10.0F, 0.82F),
                new ArmSample(0.22F, -0.32F, -0.74F, -74.0F, 32.0F, 22.0F, 22.0F, 0.82F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.013F, 0.015F, 3.8F, 4.0F, 0.0F, 0.0F, 0.0F,
                true, -12.0F, 0.08F, 14.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 2. Рывок (dash) — AGGRESSIVE, VfxMotif.NONE: спринтерский гребок руками без магии
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "dash", false, false, false,
                0.14F, 1.40F, 0.38F, 0.28F,
                6.6F, 0.56F, 1.42F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CLOUD, null,
                new ArmSample(0.40F, -0.36F, -0.66F, -64.0F, 14.0F, -10.0F, 6.0F, 0.80F),
                new ArmSample(0.40F, -0.32F, -0.72F, -74.0F, 16.0F, -10.0F, 8.0F, 0.80F),
                new ArmSample(0.34F, -0.40F, -0.54F, -50.0F, 24.0F, -18.0F, 14.0F, 0.82F),
                new ArmSample(0.32F, -0.30F, -0.68F, -72.0F, 22.0F, -14.0F, 12.0F, 0.82F),
                new ArmSample(0.48F, -0.26F, -0.84F, -88.0F, 4.0F, 8.0F, -4.0F, 0.82F),
                new ArmSample(0.44F, -0.40F, -0.56F, -52.0F, 10.0F, -12.0F, 6.0F, 0.82F),
                new ArmSample(0.50F, -0.28F, -0.86F, -90.0F, 2.0F, 10.0F, -6.0F, 0.82F),
                new ArmSample(0.46F, -0.42F, -0.54F, -50.0F, 8.0F, -14.0F, 8.0F, 0.82F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.016F, 0.018F, 4.0F, 4.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 3. Убийца великанов (giant_slayer) — AGGRESSIVE, VfxMotif.NONE: контратакующий восходящий подрез
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "giant_slayer", false, true, false,
                0.16F, 1.65F, 0.44F, 0.30F,
                6.4F, 0.54F, 1.44F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CRIT, null,
                new ArmSample(0.40F, -0.36F, -0.64F, -62.0F, 16.0F, -12.0F, 8.0F, 0.80F),
                new ArmSample(0.40F, -0.34F, -0.74F, -2.0F, 8.0F, -4.0F, 2.0F, 0.86F),
                new ArmSample(0.34F, -0.42F, -0.58F, -52.0F, 26.0F, -18.0F, 14.0F, 0.80F),
                new ArmSample(0.46F, -0.42F, -0.62F, -20.0F, -18.0F, -18.0F, -12.0F, 0.86F),
                new ArmSample(0.48F, -0.32F, -0.70F, -76.0F, 4.0F, 4.0F, -2.0F, 0.80F),
                new ArmSample(0.22F, -0.20F, -0.94F, 24.0F, 30.0F, 24.0F, 20.0F, 0.86F),
                new ArmSample(0.50F, -0.34F, -0.68F, -72.0F, 0.0F, 8.0F, -4.0F, 0.80F),
                new ArmSample(0.20F, -0.18F, -0.96F, 28.0F, 34.0F, 28.0F, 24.0F, 0.86F),
                new GripSample(-2.0F, 2.0F, -4.0F),
                new GripSample(-16.0F, -12.0F, -14.0F),
                new GripSample(22.0F, 14.0F, 18.0F),
                new GripSample(26.0F, 18.0F, 22.0F),
                0.012F, 0.014F, 3.2F, 3.4F, 3.2F, 3.2F, 0.0F,
                true, -17.0F, 0.11F, 20.0F,
                null, PresentationMode.MARTIAL_WEAPON_MAIN
        ));

        // 4. Метка охотника (hunters_mark) — CALM, MAGIC_ONE_HANDED: сдержанный жест прицела (вторая рука свободна/с луком)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hunters_mark", true, false, false,
                0.22F, 2.15F, 0.62F, 0.42F,
                3.0F, 0.84F, 0.18F,
                VfxMotif.RANGER_HUNTERS_MARK, 0x55D882, 0xC4F7D0,
                ParticleTypes.SPORE_BLOSSOM_AIR, null,
                new ArmSample(0.42F, -0.38F, -0.64F, -64.0F, 14.0F, -10.0F, 6.0F, 0.78F),
                new ArmSample(0.32F, -0.30F, -0.72F, -74.0F, 18.0F, -8.0F, 12.0F, 0.82F),
                new ArmSample(0.42F, -0.38F, -0.64F, -64.0F, 14.0F, -10.0F, 6.0F, 0.78F),
                new ArmSample(0.36F, -0.26F, -0.68F, -78.0F, 12.0F, -4.0F, 16.0F, 0.82F),
                new ArmSample(0.42F, -0.38F, -0.64F, -64.0F, 14.0F, -10.0F, 6.0F, 0.78F),
                new ArmSample(0.24F, -0.28F, -0.84F, -86.0F, 22.0F, 6.0F, 8.0F, 0.82F),
                new ArmSample(0.42F, -0.38F, -0.64F, -64.0F, 14.0F, -10.0F, 6.0F, 0.78F),
                new ArmSample(0.28F, -0.30F, -0.80F, -82.0F, 18.0F, 2.0F, 8.0F, 0.82F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.008F, 0.011F, 1.8F, 2.2F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 5. Град шипов (hail_of_thorns) — AGGRESSIVE, MARTIAL_RANGED_BOW: натяжение лука и спуск шипастой стрелы
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hail_of_thorns", false, true, false,
                0.20F, 1.80F, 0.44F, 0.34F,
                5.8F, 0.58F, 1.32F,
                VfxMotif.RANGER_HAIL_OF_THORNS, 0x46B856, 0xC2F2B0,
                ParticleTypes.SPORE_BLOSSOM_AIR, ParticleTypes.CRIT,
                new ArmSample(0.26F, -0.30F, -0.68F, -72.0F, 28.0F, -14.0F, 14.0F, 0.80F),
                new ArmSample(0.34F, -0.30F, -0.76F, 2.0F, 14.0F, 8.0F, 2.0F, 0.86F),
                new ArmSample(0.22F, -0.28F, -0.52F, -62.0F, 36.0F, -22.0F, 20.0F, 0.82F),
                new ArmSample(0.32F, -0.28F, -0.82F, 4.0F, 18.0F, 10.0F, 4.0F, 0.86F),
                new ArmSample(0.40F, -0.28F, -0.56F, -68.0F, 14.0F, -4.0F, 6.0F, 0.82F),
                new ArmSample(0.38F, -0.26F, -0.74F, 10.0F, 10.0F, 4.0F, -4.0F, 0.86F),
                new ArmSample(0.42F, -0.30F, -0.58F, -66.0F, 12.0F, -2.0F, 4.0F, 0.80F),
                new ArmSample(0.38F, -0.28F, -0.74F, 8.0F, 12.0F, 6.0F, -2.0F, 0.86F),
                new GripSample(0.0F, 6.0F, 4.0F),
                new GripSample(2.0F, 10.0F, 6.0F),
                new GripSample(12.0F, 4.0F, -2.0F),
                new GripSample(8.0F, 6.0F, 0.0F),
                0.008F, 0.010F, 1.8F, 2.0F, 1.8F, 1.6F, 0.0F,
                true, -10.0F, 0.08F, 10.0F,
                null, PresentationMode.MARTIAL_RANGED_BOW
        ));

        // 6. Стрела молнии (lightning_arrow) — AGGRESSIVE, MARTIAL_RANGED_BOW: грозовой натяг и хлёсткий спуск
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "lightning_arrow", false, true, false,
                0.20F, 1.65F, 0.44F, 0.34F,
                6.2F, 0.55F, 1.40F,
                VfxMotif.RANGER_LIGHTNING_ARROW, 0x5EC8FF, 0xE8F8FF,
                ParticleTypes.ELECTRIC_SPARK, ParticleTypes.CRIT,
                new ArmSample(0.26F, -0.30F, -0.68F, -72.0F, 28.0F, -14.0F, 14.0F, 0.80F),
                new ArmSample(0.34F, -0.30F, -0.76F, 2.0F, 14.0F, 8.0F, 2.0F, 0.86F),
                new ArmSample(0.20F, -0.26F, -0.50F, -60.0F, 38.0F, -24.0F, 22.0F, 0.82F),
                new ArmSample(0.30F, -0.27F, -0.84F, 5.0F, 20.0F, 12.0F, 4.0F, 0.86F),
                new ArmSample(0.42F, -0.26F, -0.54F, -66.0F, 12.0F, -2.0F, 4.0F, 0.82F),
                new ArmSample(0.39F, -0.24F, -0.72F, 14.0F, 8.0F, 2.0F, -6.0F, 0.86F),
                new ArmSample(0.44F, -0.28F, -0.56F, -64.0F, 10.0F, 0.0F, 2.0F, 0.80F),
                new ArmSample(0.38F, -0.26F, -0.74F, 10.0F, 10.0F, 4.0F, -4.0F, 0.86F),
                new GripSample(0.0F, 6.0F, 4.0F),
                new GripSample(3.0F, 12.0F, 8.0F),
                new GripSample(16.0F, 2.0F, -4.0F),
                new GripSample(10.0F, 4.0F, -2.0F),
                0.009F, 0.011F, 2.2F, 2.2F, 2.2F, 2.0F, 0.003F,
                true, -12.0F, 0.09F, 12.0F,
                null, PresentationMode.MARTIAL_RANGED_BOW
        ));
    }
}
