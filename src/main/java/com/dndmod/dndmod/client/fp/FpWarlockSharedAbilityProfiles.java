package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для Колдуна (крайне дёрганный и агрессивный характер)
 * и оставшихся общих/расовых способностей и реакций (dragon_breath_*, protection, shield, feather_fall).
 * Стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°.
 */
final class FpWarlockSharedAbilityProfiles {

    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);

    private FpWarlockSharedAbilityProfiles() {
    }

    static void registerAll() {
        registerWarlockProfiles();
        registerSharedAndRacialProfiles();
    }

    private static void registerWarlockProfiles() {
        // 1. Один среди теней (крайне дёрганный AGGRESSIVE) — спазматический хват теней и рывок вверх
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "one_with_shadows",
                false, false, false,
                0.22F, 1.55F, 0.48F, 0.30F,
                6.8F, 0.50F, 1.65F,
                VfxMotif.WARLOCK_SHADOW_WRAP,
                0x4A1D7A, 0xD92B6B,
                ParticleTypes.SQUID_INK, ParticleTypes.PORTAL,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.38F, -0.66F, -78.0F, 28.0F, -24.0F, 14.0F, 0.80F),
                new ArmSample(0.41F, -0.40F, -0.67F, -80.0F, 8.0F, 26.0F, -18.0F, 0.80F),
                new ArmSample(0.45F, -0.24F, -0.82F, -48.0F, -2.0F, 14.0F, -24.0F, 0.82F),
                new ArmSample(0.46F, -0.25F, -0.85F, -46.0F, -22.0F, -18.0F, 22.0F, 0.82F),
                new ArmSample(0.46F, -0.23F, -0.83F, -46.0F, -4.0F, 16.0F, -26.0F, 0.82F),
                new ArmSample(0.47F, -0.24F, -0.86F, -44.0F, -24.0F, -20.0F, 24.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.018F, 0.015F, 4.4F, 3.6F, 0.0F, 0.0F, 0.015F
        ));

        // 2. Туманное исчезновение (реакция Архифеи, максимально дёрганный AGGRESSIVE)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "misty_escape",
                false, false, false,
                0.20F, 1.50F, 0.44F, 0.28F,
                7.0F, 0.48F, 1.80F,
                VfxMotif.WARLOCK_MISTY_ESCAPE,
                0xC43BFF, 0x3EF0CC,
                ParticleTypes.PORTAL, ParticleTypes.WITCH,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.35F, -0.31F, -0.64F, -52.0F, 26.0F, -24.0F, 16.0F, 0.80F),
                new ArmSample(0.40F, -0.38F, -0.66F, -78.0F, 6.0F, 28.0F, -18.0F, 0.80F),
                new ArmSample(0.51F, -0.36F, -0.78F, -78.0F, -6.0F, 20.0F, -26.0F, 0.82F),
                new ArmSample(0.52F, -0.21F, -0.85F, -42.0F, -30.0F, -24.0F, 26.0F, 0.82F),
                new ArmSample(0.52F, -0.37F, -0.79F, -80.0F, -8.0F, 22.0F, -28.0F, 0.82F),
                new ArmSample(0.53F, -0.20F, -0.86F, -40.0F, -32.0F, -26.0F, 28.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.019F, 0.016F, 4.8F, 3.8F, 0.0F, 0.0F, 0.016F
        ));

        // 3. Энтропическая опека (реакция Великого Древнего, крайне дёрганный AGGRESSIVE)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "entropic_ward",
                false, false, false,
                0.22F, 1.50F, 0.46F, 0.30F,
                6.7F, 0.49F, 1.60F,
                VfxMotif.WARLOCK_ENTROPIC_WARD,
                0x7B2CFF, 0x39E6FF,
                ParticleTypes.ENCHANT, ParticleTypes.WITCH,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.35F, -0.29F, -0.65F, -50.0F, 26.0F, -24.0F, 14.0F, 0.80F),
                new ArmSample(0.50F, -0.39F, -0.67F, -78.0F, -26.0F, 24.0F, -16.0F, 0.80F),
                new ArmSample(0.44F, -0.37F, -0.79F, -82.0F, -6.0F, -26.0F, 28.0F, 0.82F),
                new ArmSample(0.41F, -0.22F, -0.84F, -40.0F, 6.0F, 26.0F, -28.0F, 0.82F),
                new ArmSample(0.45F, -0.38F, -0.80F, -84.0F, -8.0F, -28.0F, 30.0F, 0.82F),
                new ArmSample(0.40F, -0.21F, -0.85F, -38.0F, 8.0F, 28.0F, -30.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.018F, 0.015F, 4.6F, 3.6F, 0.0F, 0.0F, 0.015F
        ));

        // 4. Адское возмездие (реакция, крайне дёрганный AGGRESSIVE)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hellish_rebuke",
                false, false, false,
                0.22F, 1.55F, 0.46F, 0.30F,
                6.6F, 0.52F, 1.55F,
                VfxMotif.WARLOCK_HELLISH_REBUKE,
                0xFF2E2E, 0xFF9F2E,
                ParticleTypes.FLAME, ParticleTypes.CRIT,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.38F, -0.64F, -76.0F, 24.0F, -18.0F, 14.0F, 0.80F),
                new ArmSample(0.49F, -0.40F, -0.65F, -80.0F, -24.0F, 22.0F, -16.0F, 0.80F),
                new ArmSample(0.44F, -0.28F, -0.78F, -50.0F, -2.0F, 12.0F, -22.0F, 0.82F),
                new ArmSample(0.41F, -0.24F, -0.86F, -42.0F, 4.0F, -22.0F, 26.0F, 0.82F),
                new ArmSample(0.45F, -0.27F, -0.79F, -48.0F, -4.0F, 14.0F, -24.0F, 0.82F),
                new ArmSample(0.40F, -0.23F, -0.87F, -40.0F, 6.0F, -24.0F, 28.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.017F, 0.014F, 4.2F, 3.4F, 0.0F, 0.0F, 0.014F
        ));
    }

    private static void registerSharedAndRacialProfiles() {
        // 5. Дыхание дракона (общий для всех 6 dragon_breath_*, AGGRESSIVE)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "dragon_breath",
                false, false, false,
                0.28F, 1.85F, 0.58F, 0.34F,
                5.4F, 0.60F, 1.18F,
                VfxMotif.RACIAL_DRAGON_BREATH,
                0xFF6B2B, 0xFFD966,
                ParticleTypes.FLAME, ParticleTypes.SMOKE,
                new ArmSample(0.39F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.44F, -0.34F, -0.71F, -64.0F, -14.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.35F, -0.39F, -0.62F, -78.0F, 28.0F, -8.0F, 12.0F, 0.80F),
                new ArmSample(0.40F, -0.39F, -0.65F, -78.0F, 0.0F, 8.0F, -12.0F, 0.80F),
                new ArmSample(0.45F, -0.23F, -0.82F, -46.0F, -4.0F, 10.0F, -18.0F, 0.82F),
                new ArmSample(0.50F, -0.23F, -0.86F, -46.0F, -32.0F, -10.0F, 18.0F, 0.82F),
                new ArmSample(0.46F, -0.22F, -0.83F, -44.0F, -6.0F, 12.0F, -20.0F, 0.82F),
                new ArmSample(0.51F, -0.22F, -0.87F, -44.0F, -34.0F, -12.0F, 20.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.014F, 0.012F, 3.0F, 2.5F, 0.0F, 0.0F, 0.004F
        ));

        // 6. Защита союзника (реакция стиля боя, AGGRESSIVE, с оружием/щитом + отдача кисти)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "protection",
                false, true, false,
                0.26F, 1.85F, 0.48F, 0.32F,
                5.6F, 0.64F, 1.00F,
                VfxMotif.SHARED_PROTECTION_WARD,
                0x6BA6FF, 0xE6F0FF,
                ParticleTypes.CRIT, ParticleTypes.END_ROD,
                new ArmSample(0.40F, -0.35F, -0.68F, -63.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.35F, -0.71F, -63.0F, -10.0F, 10.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.37F, -0.65F, -67.0F, 24.0F, -18.0F, -10.0F, 0.80F),
                new ArmSample(0.49F, -0.38F, -0.67F, -69.0F, -20.0F, 18.0F, 14.0F, 0.80F),
                new ArmSample(0.43F, -0.27F, -0.78F, -51.0F, -2.0F, 8.0F, -16.0F, 0.82F),
                new ArmSample(0.40F, -0.25F, -0.82F, -49.0F, 10.0F, -22.0F, -18.0F, 0.82F),
                new ArmSample(0.44F, -0.26F, -0.79F, -50.0F, -4.0F, 10.0F, -18.0F, 0.82F),
                new ArmSample(0.39F, -0.24F, -0.83F, -48.0F, 12.0F, -24.0F, -20.0F, 0.82F),
                ZERO_GRIP,
                new GripSample(-8.0F, -10.0F, 14.0F),
                new GripSample(14.0F, 22.0F, -30.0F),
                new GripSample(15.0F, 24.0F, -32.0F),
                0.011F, 0.009F, 2.4F, 2.0F, 2.4F, 2.4F, 0.0F,
                true, -9.0F, 0.042F, 13.0F
        ));

        // 7. Щит (реакция, AGGRESSIVE + тактильная отдача кисти)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "shield",
                false, false, false,
                0.24F, 1.80F, 0.46F, 0.30F,
                5.8F, 0.62F, 1.05F,
                VfxMotif.SHARED_SHIELD_BARRIER,
                0x5EC8FF, 0xF0FBFF,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                new ArmSample(0.40F, -0.34F, -0.68F, -63.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -63.0F, -12.0F, 12.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.38F, -0.63F, -73.0F, 26.0F, -10.0F, 12.0F, 0.80F),
                new ArmSample(0.41F, -0.38F, -0.66F, -73.0F, 0.0F, 10.0F, -12.0F, 0.80F),
                new ArmSample(0.44F, -0.24F, -0.82F, -49.0F, -2.0F, 8.0F, -18.0F, 0.82F),
                new ArmSample(0.49F, -0.24F, -0.85F, -49.0F, -28.0F, -8.0F, 18.0F, 0.82F),
                new ArmSample(0.45F, -0.23F, -0.83F, -48.0F, -4.0F, 10.0F, -20.0F, 0.82F),
                new ArmSample(0.50F, -0.23F, -0.86F, -48.0F, -30.0F, -10.0F, 20.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.010F, 2.5F, 2.2F, 0.0F, 0.0F, 0.0F,
                true, -8.0F, 0.038F, 12.0F
        ));

        // 8. Падение пёрышком (реакция, CALM — лёгкое плавное раскрытие рук)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "feather_fall",
                true, false, false,
                0.30F, 2.20F, 0.96F, 0.50F,
                2.8F, 0.86F, 0.14F,
                VfxMotif.SHARED_FEATHER_FALL,
                0x8BE8FF, 0xFFFFFF,
                ParticleTypes.CLOUD, ParticleTypes.END_ROD,
                new ArmSample(0.39F, -0.34F, -0.68F, -62.0F, 12.0F, -10.0F, -8.0F, 0.78F),
                new ArmSample(0.44F, -0.34F, -0.71F, -62.0F, -12.0F, 10.0F, 8.0F, 0.78F),
                new ArmSample(0.43F, -0.29F, -0.72F, -57.0F, 7.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.29F, -0.75F, -57.0F, -17.0F, 4.0F, 12.0F, 0.78F),
                new ArmSample(0.48F, -0.23F, -0.77F, -52.0F, 1.0F, 3.0F, -16.0F, 0.80F),
                new ArmSample(0.53F, -0.23F, -0.80F, -52.0F, -23.0F, -3.0F, 16.0F, 0.80F),
                new ArmSample(0.43F, -0.29F, -0.72F, -57.0F, 7.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.29F, -0.75F, -57.0F, -17.0F, 4.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.009F, 2.0F, 1.8F, 0.0F, 0.0F, 0.0F
        ));
    }
}
