package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для умений Воина (4):
 * - Немагические (second_wind, action_surge): строго VfxMotif.NONE, только живая пластика 3D-рук и дыхание/рывок.
 * - Мистический рыцарь (weapon_bond, war_magic_attack): MAGIC_WEAPON_CHANNEL в родном handheld-пространстве
 *   (свечение/символ привязаны прямо к клинку).
 */
final class FpFighterAbilityProfiles {

    private FpFighterAbilityProfiles() {
    }

    static void registerAll() {
        // 1. Второе дыхание (second_wind) — CALM, VfxMotif.NONE: собранный вдох-выдох к груди, без магии
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "second_wind", true, false, false,
                0.24F, 2.20F, 0.85F, 0.46F,
                2.8F, 0.84F, 0.15F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CLOUD, null,
                new ArmSample(0.32F, -0.34F, -0.66F, -64.0F, 22.0F, -14.0F, 12.0F, 0.82F),
                new ArmSample(0.30F, -0.32F, -0.64F, -66.0F, 24.0F, -16.0F, 16.0F, 0.82F),
                new ArmSample(0.24F, -0.36F, -0.58F, -56.0F, 30.0F, -20.0F, 22.0F, 0.82F),
                new ArmSample(0.22F, -0.35F, -0.56F, -58.0F, 32.0F, -22.0F, 24.0F, 0.82F),
                new ArmSample(0.38F, -0.26F, -0.72F, -72.0F, 12.0F, -6.0F, 4.0F, 0.82F),
                new ArmSample(0.36F, -0.26F, -0.70F, -72.0F, 14.0F, -8.0F, 6.0F, 0.82F),
                new ArmSample(0.42F, -0.28F, -0.74F, -68.0F, 10.0F, -4.0F, 2.0F, 0.82F),
                new ArmSample(0.40F, -0.28F, -0.72F, -68.0F, 12.0F, -6.0F, 4.0F, 0.82F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.008F, 0.015F, 2.2F, 3.0F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 2. Всплеск действий (action_surge) — AGGRESSIVE, VfxMotif.NONE: взрывной рывок плеч и сжатие кулаков
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "action_surge", false, false, false,
                0.16F, 1.50F, 0.42F, 0.30F,
                6.2F, 0.55F, 1.45F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.POOF, null,
                new ArmSample(0.40F, -0.34F, -0.66F, -68.0F, 18.0F, -12.0F, 8.0F, 0.82F),
                new ArmSample(0.40F, -0.34F, -0.66F, -68.0F, 18.0F, -12.0F, 8.0F, 0.82F),
                new ArmSample(0.24F, -0.38F, -0.52F, -50.0F, 34.0F, -24.0F, 22.0F, 0.82F),
                new ArmSample(0.24F, -0.38F, -0.52F, -50.0F, 34.0F, -24.0F, 22.0F, 0.82F),
                new ArmSample(0.52F, -0.26F, -0.78F, -84.0F, -6.0F, 12.0F, -8.0F, 0.84F),
                new ArmSample(0.52F, -0.26F, -0.78F, -84.0F, -6.0F, 12.0F, -8.0F, 0.84F),
                new ArmSample(0.55F, -0.28F, -0.80F, -86.0F, -10.0F, 16.0F, -10.0F, 0.84F),
                new ArmSample(0.55F, -0.28F, -0.80F, -86.0F, -10.0F, 16.0F, -10.0F, 0.84F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.014F, 0.016F, 4.0F, 4.5F, 0.0F, 0.0F, 0.002F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 3. Связь с оружием (weapon_bond) — AGGRESSIVE, MAGIC_WEAPON_CHANNEL (рукоять-к-лезвию, печать на клинке)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "weapon_bond", false, true, false,
                0.22F, 1.90F, 0.52F, 0.36F,
                5.4F, 0.60F, 1.25F,
                VfxMotif.WEAPON_BOND_SEAL, 0x55AAFF, 0xD8EEFF,
                ParticleTypes.ENCHANT, ParticleTypes.END_ROD,
                new ArmSample(0.32F, -0.34F, -0.66F, -62.0F, 22.0F, -14.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.32F, -0.74F, 6.0F, 14.0F, 10.0F, 4.0F, 0.86F),
                new ArmSample(0.24F, -0.26F, -0.76F, -78.0F, 32.0F, 4.0F, 22.0F, 0.82F),
                new ArmSample(0.42F, -0.28F, -0.64F, 16.0F, 4.0F, 2.0F, -4.0F, 0.86F),
                new ArmSample(0.30F, -0.30F, -0.72F, -70.0F, 24.0F, 10.0F, 16.0F, 0.82F),
                new ArmSample(0.28F, -0.28F, -0.84F, -10.0F, 24.0F, 18.0F, 16.0F, 0.86F),
                new ArmSample(0.34F, -0.32F, -0.70F, -66.0F, 18.0F, 4.0F, 8.0F, 0.80F),
                new ArmSample(0.26F, -0.30F, -0.86F, -14.0F, 28.0F, 22.0F, 18.0F, 0.86F),
                new GripSample(4.0F, 4.0F, 6.0F),
                new GripSample(12.0F, -6.0F, -4.0F),
                new GripSample(-14.0F, 10.0F, 12.0F),
                new GripSample(-18.0F, 12.0F, 16.0F),
                0.010F, 0.012F, 2.8F, 2.6F, 2.5F, 2.8F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_WEAPON_CHANNEL
        ));

        // 4. Удар боевой магии (war_magic_attack) — AGGRESSIVE, MAGIC_WEAPON_CHANNEL (дуга клинка с чародейским следом)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "war_magic_attack", false, true, false,
                0.18F, 1.60F, 0.44F, 0.31F,
                6.0F, 0.56F, 1.38F,
                VfxMotif.WAR_MAGIC_SLASH, 0x66CCFF, 0xE8F6FF,
                ParticleTypes.CRIT, ParticleTypes.ENCHANTED_HIT,
                new ArmSample(0.38F, -0.36F, -0.64F, -62.0F, 18.0F, -12.0F, 8.0F, 0.78F),
                new ArmSample(0.40F, -0.32F, -0.74F, 8.0F, 6.0F, 2.0F, 4.0F, 0.86F),
                new ArmSample(0.32F, -0.38F, -0.58F, -54.0F, 26.0F, -18.0F, 14.0F, 0.80F),
                new ArmSample(0.50F, -0.24F, -0.60F, 24.0F, -14.0F, -14.0F, -8.0F, 0.86F),
                new ArmSample(0.46F, -0.32F, -0.70F, -76.0F, 6.0F, 4.0F, 0.0F, 0.80F),
                new ArmSample(0.22F, -0.32F, -0.94F, -22.0F, 34.0F, 24.0F, 20.0F, 0.86F),
                new ArmSample(0.48F, -0.34F, -0.68F, -72.0F, 2.0F, 8.0F, -4.0F, 0.80F),
                new ArmSample(0.19F, -0.35F, -0.96F, -28.0F, 40.0F, 28.0F, 24.0F, 0.86F),
                new GripSample(2.0F, 2.0F, 0.0F),
                new GripSample(18.0F, -10.0F, -10.0F),
                new GripSample(-22.0F, 16.0F, 18.0F),
                new GripSample(-26.0F, 20.0F, 22.0F),
                0.012F, 0.014F, 3.2F, 3.2F, 3.2F, 3.5F, 0.0F,
                true, -16.0F, 0.10F, 18.0F,
                null, PresentationMode.MAGIC_WEAPON_CHANNEL
        ));
    }
}
