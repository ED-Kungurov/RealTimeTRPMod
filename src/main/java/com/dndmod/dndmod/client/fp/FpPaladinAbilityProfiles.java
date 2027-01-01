package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для Паладина (8):
 * - Weapon-Channel (sacred_weapon, divine_punishment): родное handheld-пространство, свет идёт вдоль клинка.
 * - Elevated Oath / Beacon (lay_on_hands, turn_the_unholy, turn_the_faithless, abjure_enemy, vow_of_enmity):
 *   благородная молитвенная/клятвенная пластика с учётом занятости рук (R <-> L зеркалирование).
 * - Grounded Oath of Ancients (natures_wrath): заземлённый рывок лоз снизу вверх.
 */
final class FpPaladinAbilityProfiles {

    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);
    private static final ArmSample OFF_ANCHOR = new ArmSample(0.42F, -0.36F, -0.66F, -64.0F, 14.0F, -10.0F, 6.0F, 0.78F);

    private FpPaladinAbilityProfiles() {
    }

    static void registerAll() {
        // 1. Наложение рук (lay_on_hands) — CALM, MAGIC_ONE_HANDED: тёплая открытая ладонь (оружие/щит не трогаются)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "lay_on_hands", true, false, false,
                0.28F, 2.35F, 0.92F, 0.48F,
                2.7F, 0.86F, 0.14F,
                VfxMotif.LAY_ON_HANDS_WARMTH, 0x62E09C, 0xFFE699,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.70F, -64.0F, 18.0F, -8.0F, 24.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.30F, -0.35F, -0.64F, -58.0F, 22.0F, -12.0F, 28.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.26F, -0.82F, -78.0F, 12.0F, 4.0F, 34.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.28F, -0.28F, -0.78F, -74.0F, 14.0F, 2.0F, 30.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.008F, 0.012F, 2.0F, 2.4F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 2. Священное оружие (sacred_weapon) — AGGRESSIVE, MAGIC_WEAPON_CHANNEL: рыцарский вертикальный салют клинка
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "sacred_weapon", false, true, false,
                0.24F, 2.05F, 0.58F, 0.36F,
                5.4F, 0.62F, 1.18F,
                VfxMotif.SACRED_WEAPON_HALO, 0xFFD966, 0xFFFFFF,
                ParticleTypes.END_ROD, ParticleTypes.WAX_ON,
                new ArmSample(0.34F, -0.34F, -0.66F, -64.0F, 22.0F, -12.0F, 14.0F, 0.80F),
                new ArmSample(0.34F, -0.28F, -0.74F, 16.0F, 16.0F, 6.0F, 4.0F, 0.86F),
                new ArmSample(0.26F, -0.30F, -0.72F, -72.0F, 30.0F, -4.0F, 22.0F, 0.82F),
                new ArmSample(0.36F, -0.34F, -0.68F, 8.0F, 12.0F, 2.0F, 0.0F, 0.86F),
                new ArmSample(0.30F, -0.24F, -0.78F, -80.0F, 24.0F, 6.0F, 18.0F, 0.82F),
                new ArmSample(0.30F, -0.22F, -0.80F, 22.0F, 18.0F, 8.0F, 8.0F, 0.86F),
                new ArmSample(0.32F, -0.26F, -0.76F, -76.0F, 20.0F, 4.0F, 14.0F, 0.80F),
                new ArmSample(0.31F, -0.24F, -0.78F, 18.0F, 16.0F, 6.0F, 6.0F, 0.86F),
                new GripSample(4.0F, 4.0F, 2.0F),
                new GripSample(2.0F, 2.0F, 0.0F),
                new GripSample(10.0F, 6.0F, 4.0F),
                new GripSample(8.0F, 4.0F, 2.0F),
                0.008F, 0.011F, 2.0F, 2.2F, 2.0F, 2.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_WEAPON_CHANNEL
        ));

        // 3. Изгнание нечестивых (turn_the_unholy) — AGGRESSIVE, MAGIC_ONE_HANDED: высокое вознесение святого символа
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "turn_the_unholy", false, false, false,
                0.22F, 1.95F, 0.50F, 0.32F,
                5.8F, 0.58F, 1.32F,
                VfxMotif.TURN_UNHOLY_CROSS, 0xFFF2B2, 0xFFFFFF,
                ParticleTypes.END_ROD, ParticleTypes.FLAME,
                OFF_ANCHOR,
                new ArmSample(0.34F, -0.32F, -0.72F, -68.0F, 14.0F, -6.0F, 16.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.38F, -0.38F, -0.60F, -54.0F, 20.0F, -14.0F, 12.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.28F, -0.22F, -0.86F, -82.0F, 8.0F, 8.0F, 26.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.30F, -0.24F, -0.84F, -80.0F, 10.0F, 6.0F, 22.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 4. Изгнание неверных (turn_the_faithless) — AGGRESSIVE, MAGIC_TWO_HANDED: широкий обережный взмах Древних
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "turn_the_faithless", false, false, false,
                0.24F, 2.10F, 0.56F, 0.34F,
                5.4F, 0.60F, 1.26F,
                VfxMotif.TURN_FAITHLESS_WREATH, 0x5CE08B, 0xF0DF8A,
                ParticleTypes.SPORE_BLOSSOM_AIR, ParticleTypes.END_ROD,
                new ArmSample(0.34F, -0.34F, -0.70F, -64.0F, 18.0F, -10.0F, 14.0F, 0.80F),
                new ArmSample(0.34F, -0.34F, -0.70F, -64.0F, 18.0F, -10.0F, 14.0F, 0.80F),
                new ArmSample(0.24F, -0.36F, -0.60F, -54.0F, 30.0F, -18.0F, 22.0F, 0.82F),
                new ArmSample(0.24F, -0.36F, -0.60F, -54.0F, 30.0F, -18.0F, 22.0F, 0.82F),
                new ArmSample(0.54F, -0.24F, -0.82F, -82.0F, -8.0F, 14.0F, 8.0F, 0.84F),
                new ArmSample(0.54F, -0.24F, -0.82F, -82.0F, -8.0F, 14.0F, 8.0F, 0.84F),
                new ArmSample(0.56F, -0.26F, -0.84F, -84.0F, -10.0F, 16.0F, 6.0F, 0.84F),
                new ArmSample(0.56F, -0.26F, -0.84F, -84.0F, -10.0F, 16.0F, 6.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.014F, 2.8F, 2.8F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 5. Отречение врага (abjure_enemy) — AGGRESSIVE, MAGIC_ONE_HANDED: карающий указывающий выпад
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "abjure_enemy", false, false, false,
                0.20F, 1.85F, 0.46F, 0.30F,
                6.2F, 0.56F, 1.38F,
                VfxMotif.ABJURE_ENEMY_BRAND, 0xD94136, 0xFFB84D,
                ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.72F, -68.0F, 16.0F, -8.0F, 12.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.40F, -0.34F, -0.58F, -54.0F, 24.0F, -16.0F, 16.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.22F, -0.26F, -0.88F, -86.0F, 14.0F, 10.0F, 24.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.28F, -0.90F, -88.0F, 16.0F, 12.0F, 26.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.012F, 2.6F, 2.8F, 0.0F, 0.0F, 0.002F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 6. Клятва вражды (vow_of_enmity) — AGGRESSIVE, MAGIC_ONE_HANDED: удар кулаком по груди и указание цели
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "vow_of_enmity", false, false, false,
                0.20F, 1.90F, 0.48F, 0.34F,
                6.0F, 0.58F, 1.32F,
                VfxMotif.VOW_OF_ENMITY_MARK, 0xE62E3D, 0xFFE066,
                ParticleTypes.CRIT, ParticleTypes.END_ROD,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.70F, -66.0F, 20.0F, -12.0F, 14.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.22F, -0.30F, -0.58F, -56.0F, 34.0F, -20.0F, 22.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.26F, -0.86F, -84.0F, 18.0F, 8.0F, 20.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.26F, -0.28F, -0.84F, -82.0F, 16.0F, 6.0F, 18.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.012F, 2.4F, 2.6F, 0.0F, 0.0F, 0.002F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 7. Гнев природы (natures_wrath) — AGGRESSIVE, MAGIC_TWO_HANDED: заземлённый рывок лоз снизу вверх
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "natures_wrath", false, false, false,
                0.22F, 2.00F, 0.52F, 0.34F,
                5.6F, 0.60F, 1.28F,
                VfxMotif.NATURES_WRATH_VINES, 0x3FD67C, 0xE6FFF0,
                ParticleTypes.SPORE_BLOSSOM_AIR, ParticleTypes.HAPPY_VILLAGER,
                new ArmSample(0.36F, -0.38F, -0.68F, -56.0F, 16.0F, -10.0F, 18.0F, 0.80F),
                new ArmSample(0.36F, -0.38F, -0.68F, -56.0F, 16.0F, -10.0F, 18.0F, 0.80F),
                new ArmSample(0.42F, -0.40F, -0.60F, -48.0F, 12.0F, -14.0F, 24.0F, 0.82F),
                new ArmSample(0.42F, -0.40F, -0.60F, -48.0F, 12.0F, -14.0F, 24.0F, 0.82F),
                new ArmSample(0.30F, -0.22F, -0.82F, -82.0F, 20.0F, 10.0F, 16.0F, 0.84F),
                new ArmSample(0.30F, -0.22F, -0.82F, -82.0F, 20.0F, 10.0F, 16.0F, 0.84F),
                new ArmSample(0.32F, -0.24F, -0.84F, -84.0F, 18.0F, 12.0F, 14.0F, 0.84F),
                new ArmSample(0.32F, -0.24F, -0.84F, -84.0F, 18.0F, 12.0F, 14.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.015F, 2.8F, 3.0F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 8. Божественная кара (divine_punishment) — AGGRESSIVE, MAGIC_WEAPON_CHANNEL: освящённое обрушение сверху
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "divine_punishment", false, true, false,
                0.20F, 1.70F, 0.48F, 0.32F,
                6.2F, 0.54F, 1.44F,
                VfxMotif.DIVINE_SMITE_PILLAR, 0xFFB830, 0xFFFCE0,
                ParticleTypes.FLAME, ParticleTypes.END_ROD,
                new ArmSample(0.38F, -0.34F, -0.66F, -64.0F, 16.0F, -10.0F, 8.0F, 0.80F),
                new ArmSample(0.40F, -0.30F, -0.74F, 14.0F, 8.0F, 2.0F, 4.0F, 0.86F),
                new ArmSample(0.32F, -0.38F, -0.58F, -52.0F, 24.0F, -16.0F, 14.0F, 0.82F),
                new ArmSample(0.46F, -0.20F, -0.60F, 30.0F, -10.0F, -10.0F, -6.0F, 0.86F),
                new ArmSample(0.46F, -0.34F, -0.72F, -76.0F, 4.0F, 6.0F, -2.0F, 0.82F),
                new ArmSample(0.24F, -0.36F, -0.94F, -26.0F, 26.0F, 20.0F, 18.0F, 0.86F),
                new ArmSample(0.48F, -0.36F, -0.70F, -72.0F, 2.0F, 8.0F, -4.0F, 0.80F),
                new ArmSample(0.22F, -0.38F, -0.96F, -30.0F, 30.0F, 24.0F, 22.0F, 0.86F),
                new GripSample(4.0F, 2.0F, 2.0F),
                new GripSample(22.0F, -8.0F, -8.0F),
                new GripSample(-26.0F, 14.0F, 16.0F),
                new GripSample(-30.0F, 18.0F, 20.0F),
                0.012F, 0.014F, 3.0F, 3.2F, 3.0F, 3.0F, 0.002F,
                true, -18.0F, 0.12F, 20.0F,
                null, PresentationMode.MAGIC_WEAPON_CHANNEL
        ));
    }
}
