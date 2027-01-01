package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для умений Варвара (7):
 * - 5 чисто физических (rage, reckless_attack, frenzy, frenzy_attack, intimidating_presence):
 *   СТРОГО VfxMotif.NONE (никаких парящих 3D-колец и сфер!), только тяжёлая телесная/оружейная пластика.
 * - 2 тотемно-духовных (phantom_eyes, spirit_walker): сдержанный природно-призрачный акцент (CALM).
 */
final class FpBarbarianAbilityProfiles {

    private FpBarbarianAbilityProfiles() {
    }

    static void registerAll() {
        // 1. Ярость (rage) — AGGRESSIVE, VfxMotif.NONE: сжатие кулаков к груди и дикий рывок-рёв в стороны
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "rage", false, false, false,
                0.20F, 1.45F, 0.48F, 0.30F,
                6.2F, 0.54F, 1.45F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.SMOKE, ParticleTypes.FLAME,
                new ArmSample(0.40F, -0.34F, -0.66F, -64.0F, 18.0F, -14.0F, 10.0F, 0.84F),
                new ArmSample(0.40F, -0.34F, -0.66F, -64.0F, 18.0F, -14.0F, 10.0F, 0.84F),
                new ArmSample(0.24F, -0.38F, -0.52F, -48.0F, 36.0F, -26.0F, 24.0F, 0.84F),
                new ArmSample(0.24F, -0.38F, -0.52F, -48.0F, 36.0F, -26.0F, 24.0F, 0.84F),
                new ArmSample(0.56F, -0.26F, -0.78F, -84.0F, -10.0F, 16.0F, -12.0F, 0.86F),
                new ArmSample(0.56F, -0.26F, -0.78F, -84.0F, -10.0F, 16.0F, -12.0F, 0.86F),
                new ArmSample(0.58F, -0.28F, -0.80F, -86.0F, -14.0F, 20.0F, -14.0F, 0.86F),
                new ArmSample(0.58F, -0.28F, -0.80F, -86.0F, -14.0F, 20.0F, -14.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.015F, 0.018F, 4.2F, 4.8F, 0.0F, 0.0F, 0.005F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 2. Безрассудная атака (reckless_attack) — VfxMotif.NONE: сокрушительный занос оружия над головой и обрушение
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "reckless_attack", false, true, false,
                0.20F, 1.55F, 0.50F, 0.34F,
                6.0F, 0.52F, 1.48F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CRIT, null,
                new ArmSample(0.42F, -0.36F, -0.64F, -62.0F, 16.0F, -12.0F, 8.0F, 0.80F),
                new ArmSample(0.42F, -0.30F, -0.72F, 12.0F, 4.0F, -4.0F, 2.0F, 0.86F),
                new ArmSample(0.34F, -0.40F, -0.56F, -50.0F, 26.0F, -18.0F, 14.0F, 0.82F),
                new ArmSample(0.46F, -0.18F, -0.56F, 34.0F, -8.0F, -12.0F, -8.0F, 0.86F),
                new ArmSample(0.48F, -0.34F, -0.70F, -76.0F, 4.0F, 4.0F, -4.0F, 0.82F),
                new ArmSample(0.24F, -0.40F, -0.96F, -32.0F, 22.0F, 14.0F, 18.0F, 0.86F),
                new ArmSample(0.50F, -0.36F, -0.68F, -72.0F, 0.0F, 8.0F, -6.0F, 0.82F),
                new ArmSample(0.22F, -0.42F, -0.98F, -36.0F, 26.0F, 18.0F, 22.0F, 0.86F),
                new GripSample(4.0F, 2.0F, 0.0F),
                new GripSample(24.0F, -6.0F, -8.0F),
                new GripSample(-30.0F, 12.0F, 14.0F),
                new GripSample(-34.0F, 16.0F, 18.0F),
                0.014F, 0.016F, 3.8F, 4.0F, 3.8F, 3.8F, 0.003F,
                true, -20.0F, 0.13F, 22.0F,
                null, PresentationMode.MARTIAL_WEAPON_MAIN
        ));

        // 3. Бешенство (frenzy) — AGGRESSIVE, VfxMotif.NONE: неистовое перекрестие кулаков и резкий срыв в стойку
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "frenzy", false, false, false,
                0.18F, 1.35F, 0.44F, 0.28F,
                6.6F, 0.50F, 1.52F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.LARGE_SMOKE, ParticleTypes.SMALL_FLAME,
                new ArmSample(0.36F, -0.34F, -0.64F, -62.0F, 22.0F, -18.0F, 14.0F, 0.84F),
                new ArmSample(0.36F, -0.34F, -0.64F, -62.0F, 22.0F, -18.0F, 14.0F, 0.84F),
                new ArmSample(0.18F, -0.36F, -0.50F, -44.0F, 40.0F, -30.0F, 28.0F, 0.84F),
                new ArmSample(0.18F, -0.36F, -0.50F, -44.0F, 40.0F, -30.0F, 28.0F, 0.84F),
                new ArmSample(0.58F, -0.24F, -0.78F, -88.0F, -14.0F, 22.0F, -16.0F, 0.86F),
                new ArmSample(0.58F, -0.24F, -0.78F, -88.0F, -14.0F, 22.0F, -16.0F, 0.86F),
                new ArmSample(0.60F, -0.26F, -0.80F, -90.0F, -18.0F, 26.0F, -18.0F, 0.86F),
                new ArmSample(0.60F, -0.26F, -0.80F, -90.0F, -18.0F, 26.0F, -18.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.018F, 0.020F, 5.2F, 5.6F, 0.0F, 0.0F, 0.009F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 4. Атака бешенства (frenzy_attack) — VfxMotif.NONE: яростная рваная диагональная рубка
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "frenzy_attack", false, true, false,
                0.16F, 1.40F, 0.42F, 0.29F,
                6.5F, 0.52F, 1.48F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CRIT, ParticleTypes.SWEEP_ATTACK,
                new ArmSample(0.42F, -0.36F, -0.62F, -60.0F, 16.0F, -14.0F, 10.0F, 0.80F),
                new ArmSample(0.44F, -0.32F, -0.72F, 8.0F, 2.0F, -6.0F, 0.0F, 0.86F),
                new ArmSample(0.32F, -0.38F, -0.54F, -48.0F, 28.0F, -20.0F, 16.0F, 0.82F),
                new ArmSample(0.52F, -0.24F, -0.58F, 20.0F, -24.0F, -18.0F, -12.0F, 0.86F),
                new ArmSample(0.48F, -0.34F, -0.70F, -78.0F, 2.0F, 6.0F, -4.0F, 0.82F),
                new ArmSample(0.20F, -0.34F, -0.95F, -24.0F, 38.0F, 30.0F, 22.0F, 0.86F),
                new ArmSample(0.50F, -0.36F, -0.68F, -74.0F, -2.0F, 10.0F, -6.0F, 0.82F),
                new ArmSample(0.18F, -0.36F, -0.97F, -28.0F, 42.0F, 34.0F, 26.0F, 0.86F),
                new GripSample(4.0F, 0.0F, -2.0F),
                new GripSample(18.0F, -14.0F, -14.0F),
                new GripSample(-26.0F, 18.0F, 24.0F),
                new GripSample(-30.0F, 22.0F, 28.0F),
                0.016F, 0.018F, 4.6F, 4.8F, 4.2F, 4.4F, 0.006F,
                true, -18.0F, 0.12F, 22.0F,
                null, PresentationMode.MARTIAL_WEAPON_MAIN
        ));

        // 5. Пугающее присутствие (intimidating_presence) — VfxMotif.NONE: тяжёлая широкая подавляющая стойка
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "intimidating_presence", false, false, false,
                0.24F, 2.00F, 0.62F, 0.36F,
                5.2F, 0.62F, 1.20F,
                VfxMotif.NONE, 0x000000, 0x000000,
                null, null,
                new ArmSample(0.46F, -0.32F, -0.68F, -66.0F, 12.0F, -8.0F, 6.0F, 0.84F),
                new ArmSample(0.46F, -0.32F, -0.68F, -66.0F, 12.0F, -8.0F, 6.0F, 0.84F),
                new ArmSample(0.38F, -0.36F, -0.58F, -54.0F, 20.0F, -16.0F, 12.0F, 0.84F),
                new ArmSample(0.38F, -0.36F, -0.58F, -54.0F, 20.0F, -16.0F, 12.0F, 0.84F),
                new ArmSample(0.56F, -0.24F, -0.82F, -82.0F, -4.0F, 10.0F, -8.0F, 0.86F),
                new ArmSample(0.56F, -0.24F, -0.82F, -82.0F, -4.0F, 10.0F, -8.0F, 0.86F),
                new ArmSample(0.58F, -0.26F, -0.84F, -84.0F, -6.0F, 12.0F, -10.0F, 0.86F),
                new ArmSample(0.58F, -0.26F, -0.84F, -84.0F, -6.0F, 12.0F, -10.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.012F, 0.014F, 3.0F, 3.2F, 0.0F, 0.0F, 0.004F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 6. Глаза орла (phantom_eyes) — CALM, периферийное обрамление висков (прицел полностью открыт)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "phantom_eyes", true, false, true,
                0.30F, 2.50F, 0.90F, 0.48F,
                2.8F, 0.86F, 0.14F,
                VfxMotif.EAGLE_WINGS, 0xD8B468, 0xFFF0C4,
                ParticleTypes.SOUL, null,
                new ArmSample(0.52F, -0.28F, -0.68F, -72.0F, -4.0F, 8.0F, -6.0F, 0.78F),
                new ArmSample(0.52F, -0.28F, -0.68F, -72.0F, -4.0F, 8.0F, -6.0F, 0.78F),
                new ArmSample(0.56F, -0.24F, -0.64F, -76.0F, -8.0F, 12.0F, -10.0F, 0.78F),
                new ArmSample(0.56F, -0.24F, -0.64F, -76.0F, -8.0F, 12.0F, -10.0F, 0.78F),
                new ArmSample(0.58F, -0.20F, -0.60F, -80.0F, -12.0F, 18.0F, -12.0F, 0.80F),
                new ArmSample(0.58F, -0.20F, -0.60F, -80.0F, -12.0F, 18.0F, -12.0F, 0.80F),
                new ArmSample(0.54F, -0.24F, -0.64F, -76.0F, -8.0F, 14.0F, -8.0F, 0.78F),
                new ArmSample(0.54F, -0.24F, -0.64F, -76.0F, -8.0F, 14.0F, -8.0F, 0.78F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.010F, 0.016F, 2.6F, 2.8F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 7. Духовный странник (spirit_walker) — CALM, низкая заземлённая тотемная стойка
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "spirit_walker", true, false, false,
                0.32F, 2.60F, 1.05F, 0.50F,
                2.6F, 0.86F, 0.14F,
                VfxMotif.TOTEM_SPIRAL, 0x6EE0C2, 0xD4FFF2,
                ParticleTypes.SOUL, ParticleTypes.CAMPFIRE_COSY_SMOKE,
                new ArmSample(0.38F, -0.36F, -0.70F, -60.0F, 16.0F, -10.0F, 10.0F, 0.80F),
                new ArmSample(0.38F, -0.36F, -0.70F, -60.0F, 16.0F, -10.0F, 10.0F, 0.80F),
                new ArmSample(0.46F, -0.32F, -0.66F, -66.0F, 8.0F, -2.0F, 4.0F, 0.80F),
                new ArmSample(0.30F, -0.38F, -0.72F, -54.0F, 22.0F, -14.0F, 14.0F, 0.80F),
                new ArmSample(0.32F, -0.28F, -0.76F, -72.0F, 20.0F, 6.0F, 16.0F, 0.82F),
                new ArmSample(0.44F, -0.28F, -0.76F, -72.0F, 10.0F, 2.0F, 8.0F, 0.82F),
                new ArmSample(0.38F, -0.32F, -0.74F, -66.0F, 14.0F, -2.0F, 10.0F, 0.80F),
                new ArmSample(0.38F, -0.32F, -0.74F, -66.0F, 14.0F, -2.0F, 10.0F, 0.80F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.014F, 0.018F, 3.0F, 3.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));
    }
}
