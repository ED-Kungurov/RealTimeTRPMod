package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для всех 12 боевых приёмов Мастера боевых искусств (Воин).
 * СТРОГО БЕЗ МАГИИ: VfxMotif.NONE у всех 12 приёмов — только реальное оружие в родном handheld-пространстве,
 * живая 3D-рука игрока, физическая динамика Punchy! 2.5+ и точная реакция на попадание.
 */
final class FpFighterManeuverProfiles {

    private FpFighterManeuverProfiles() {
    }

    private static final ArmSample OFF_GUARD_LOW = new ArmSample(0.42F, -0.36F, -0.64F, -64.0F, 16.0F, -12.0F, 6.0F, 0.78F);
    private static final ArmSample OFF_GUARD_WIND = new ArmSample(0.36F, -0.40F, -0.58F, -54.0F, 24.0F, -18.0F, 12.0F, 0.80F);
    private static final ArmSample OFF_GUARD_APEX = new ArmSample(0.48F, -0.34F, -0.68F, -72.0F, 6.0F, 0.0F, 2.0F, 0.80F);
    private static final ArmSample OFF_GUARD_OVER = new ArmSample(0.50F, -0.36F, -0.66F, -70.0F, 2.0F, 4.0F, -2.0F, 0.80F);

    private static void regWeapon(
            String id,
            float prepStart, float prepLoop, float castDur, float apexT,
            float freq, float zeta, float r,
            ParticleOptions particle,
            ArmSample prepR, ArmSample windR, ArmSample apexR, ArmSample overR,
            GripSample prepG, GripSample windG, GripSample apexG, GripSample overG,
            float recoilPitch, float recoilZ, float recoilSnap) {
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                id, false, true, false,
                prepStart, prepLoop, castDur, apexT,
                freq, zeta, r,
                VfxMotif.NONE, 0x000000, 0x000000,
                particle, null,
                OFF_GUARD_LOW, prepR,
                OFF_GUARD_WIND, windR,
                OFF_GUARD_APEX, apexR,
                OFF_GUARD_OVER, overR,
                prepG, windG, apexG, overG,
                0.011F, 0.012F, 2.6F, 2.6F, 2.8F, 2.8F, 0.0F,
                true, recoilPitch, recoilZ, recoilSnap,
                null, PresentationMode.MARTIAL_WEAPON_MAIN
        ));
    }

    static void registerAll() {
        // 1. Атака с выпадом (lunging_attack) — глубокий укол остриём вперёд
        regWeapon("lunging_attack",
                0.18F, 1.70F, 0.42F, 0.30F, 6.2F, 0.55F, 1.42F, ParticleTypes.CRIT,
                new ArmSample(0.36F, -0.32F, -0.74F, 4.0F, 10.0F, 4.0F, 4.0F, 0.86F),
                new ArmSample(0.42F, -0.34F, -0.56F, 6.0F, 4.0F, -2.0F, -4.0F, 0.86F),
                new ArmSample(0.22F, -0.28F, -0.98F, -18.0F, 22.0F, 10.0F, 12.0F, 0.86F),
                new ArmSample(0.20F, -0.30F, -1.00F, -22.0F, 25.0F, 12.0F, 14.0F, 0.86F),
                new GripSample(2.0F, 4.0F, 2.0F),
                new GripSample(8.0F, 2.0F, -4.0F),
                new GripSample(-24.0F, 14.0F, 8.0F),
                new GripSample(-28.0F, 16.0F, 10.0F),
                -15.0F, 0.11F, 16.0F);

        // 2. Толкающая атака (pushing_attack) — силовой толчок плашмя/корпусом оружия
        regWeapon("pushing_attack",
                0.19F, 1.75F, 0.44F, 0.32F, 5.8F, 0.58F, 1.32F, ParticleTypes.CLOUD,
                new ArmSample(0.38F, -0.34F, -0.72F, 6.0F, 12.0F, 16.0F, 6.0F, 0.86F),
                new ArmSample(0.46F, -0.36F, -0.58F, 12.0F, 2.0F, 26.0F, 0.0F, 0.86F),
                new ArmSample(0.24F, -0.30F, -0.96F, -8.0F, 18.0F, 34.0F, 14.0F, 0.86F),
                new ArmSample(0.22F, -0.32F, -0.98F, -12.0F, 22.0F, 38.0F, 18.0F, 0.86F),
                new GripSample(0.0F, 8.0F, 14.0F),
                new GripSample(6.0F, 12.0F, 22.0F),
                new GripSample(-8.0F, 16.0F, 30.0F),
                new GripSample(-10.0F, 18.0F, 34.0F),
                -18.0F, 0.12F, 20.0F);

        // 3. Точная атака (precision_attack) — выверенная фехтовальная игла на уровне глаз
        regWeapon("precision_attack",
                0.18F, 1.90F, 0.38F, 0.30F, 6.4F, 0.60F, 1.30F, ParticleTypes.CRIT,
                new ArmSample(0.32F, -0.30F, -0.76F, 2.0F, 16.0F, 6.0F, 6.0F, 0.86F),
                new ArmSample(0.35F, -0.30F, -0.64F, 4.0F, 12.0F, 4.0F, 2.0F, 0.86F),
                new ArmSample(0.20F, -0.28F, -0.96F, -14.0F, 26.0F, 8.0F, 14.0F, 0.86F),
                new ArmSample(0.18F, -0.29F, -0.98F, -16.0F, 28.0F, 10.0F, 16.0F, 0.86F),
                new GripSample(-2.0F, 6.0F, 4.0F),
                new GripSample(4.0F, 4.0F, 0.0F),
                new GripSample(-20.0F, 14.0F, 6.0F),
                new GripSample(-22.0F, 16.0F, 8.0F),
                -12.0F, 0.09F, 14.0F);

        // 4. Провоцирующая атака (goading_attack) — высокий замах, хлёсткий разрез и дерзкий кистевой флик
        regWeapon("goading_attack",
                0.18F, 1.65F, 0.44F, 0.30F, 6.0F, 0.56F, 1.40F, ParticleTypes.CRIT,
                new ArmSample(0.42F, -0.30F, -0.72F, 10.0F, 4.0F, 2.0F, 4.0F, 0.86F),
                new ArmSample(0.50F, -0.22F, -0.60F, 28.0F, -16.0F, -12.0F, -8.0F, 0.86F),
                new ArmSample(0.24F, -0.34F, -0.92F, -20.0F, 34.0F, 24.0F, 18.0F, 0.86F),
                new ArmSample(0.28F, -0.32F, -0.88F, -12.0F, 26.0F, 28.0F, 22.0F, 0.86F),
                new GripSample(4.0F, 2.0F, 2.0F),
                new GripSample(20.0F, -10.0F, -10.0F),
                new GripSample(-18.0F, 16.0F, 18.0F),
                new GripSample(-12.0F, 20.0F, 28.0F),
                -16.0F, 0.10F, 18.0F);

        // 5. Обезоруживающая атака (disarming_attack) — зацеп снизу внутри и рывок вверх-наружу
        regWeapon("disarming_attack",
                0.18F, 1.70F, 0.44F, 0.31F, 6.2F, 0.56F, 1.38F, ParticleTypes.CRIT,
                new ArmSample(0.36F, -0.34F, -0.72F, -2.0F, 12.0F, -8.0F, 2.0F, 0.86F),
                new ArmSample(0.26F, -0.38F, -0.64F, -14.0F, 22.0F, -20.0F, -10.0F, 0.86F),
                new ArmSample(0.52F, -0.20F, -0.86F, 22.0F, -22.0F, 30.0F, 22.0F, 0.86F),
                new ArmSample(0.54F, -0.22F, -0.88F, 26.0F, -26.0F, 34.0F, 26.0F, 0.86F),
                new GripSample(-4.0F, 4.0F, -6.0F),
                new GripSample(-16.0F, 12.0F, -18.0F),
                new GripSample(18.0F, -16.0F, 32.0F),
                new GripSample(22.0F, -20.0F, 36.0F),
                -15.0F, 0.10F, 22.0F);

        // 6. Отвлекающий удар (distracting_strike) — высокий левый взмах и хлёсткий удар тыльной стороной
        regWeapon("distracting_strike",
                0.17F, 1.65F, 0.42F, 0.29F, 6.3F, 0.55F, 1.42F, ParticleTypes.SWEEP_ATTACK,
                new ArmSample(0.34F, -0.30F, -0.74F, 6.0F, 14.0F, -6.0F, 4.0F, 0.86F),
                new ArmSample(0.24F, -0.24F, -0.66F, 16.0F, 26.0F, 14.0F, 12.0F, 0.86F),
                new ArmSample(0.52F, -0.30F, -0.88F, -12.0F, -24.0F, -24.0F, -16.0F, 0.86F),
                new ArmSample(0.55F, -0.32F, -0.90F, -16.0F, -28.0F, -28.0F, -20.0F, 0.86F),
                new GripSample(2.0F, 6.0F, -4.0F),
                new GripSample(12.0F, 16.0F, 12.0F),
                new GripSample(-14.0F, -22.0F, -22.0F),
                new GripSample(-18.0F, -26.0F, -26.0F),
                -14.0F, 0.09F, 18.0F);

        // 7. Размашистая атака (sweeping_attack) — широкий горизонтальный рассек справа налево
        regWeapon("sweeping_attack",
                0.19F, 1.70F, 0.48F, 0.33F, 5.9F, 0.56F, 1.38F, ParticleTypes.SWEEP_ATTACK,
                new ArmSample(0.44F, -0.34F, -0.72F, 4.0F, -4.0F, -8.0F, -4.0F, 0.86F),
                new ArmSample(0.54F, -0.32F, -0.62F, 8.0F, -28.0F, -26.0F, -14.0F, 0.86F),
                new ArmSample(0.18F, -0.32F, -0.90F, -8.0F, 42.0F, 34.0F, 24.0F, 0.86F),
                new ArmSample(0.15F, -0.34F, -0.92F, -12.0F, 46.0F, 38.0F, 28.0F, 0.86F),
                new GripSample(2.0F, -4.0F, -8.0F),
                new GripSample(8.0F, -20.0F, -22.0F),
                new GripSample(-10.0F, 26.0F, 28.0F),
                new GripSample(-12.0F, 30.0F, 32.0F),
                -16.0F, 0.11F, 20.0F);

        // 8. Сплочение (rally) — CALM, VfxMotif.NONE: сдержанный командирский салют кулаком к груди
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "rally", true, false, false,
                0.22F, 2.10F, 0.78F, 0.44F,
                2.9F, 0.84F, 0.15F,
                VfxMotif.NONE, 0x000000, 0x000000,
                null, null,
                new ArmSample(0.40F, -0.36F, -0.66F, -64.0F, 16.0F, -12.0F, 6.0F, 0.80F),
                new ArmSample(0.36F, -0.34F, -0.68F, -68.0F, 18.0F, -10.0F, 10.0F, 0.82F),
                new ArmSample(0.38F, -0.38F, -0.64F, -62.0F, 18.0F, -12.0F, 8.0F, 0.80F),
                new ArmSample(0.24F, -0.30F, -0.58F, -58.0F, 32.0F, -18.0F, 20.0F, 0.82F),
                new ArmSample(0.42F, -0.34F, -0.68F, -66.0F, 12.0F, -8.0F, 4.0F, 0.80F),
                new ArmSample(0.34F, -0.22F, -0.78F, -82.0F, 12.0F, 8.0F, 6.0F, 0.84F),
                new ArmSample(0.42F, -0.35F, -0.68F, -66.0F, 12.0F, -8.0F, 4.0F, 0.80F),
                new ArmSample(0.36F, -0.24F, -0.76F, -80.0F, 14.0F, 6.0F, 8.0F, 0.84F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.008F, 0.012F, 2.0F, 2.5F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 9. Атака с финтом (feinting_attack) — обманный низкий замах и резкий восходящий разрез
        regWeapon("feinting_attack",
                0.17F, 1.65F, 0.44F, 0.32F, 6.3F, 0.54F, 1.44F, ParticleTypes.CRIT,
                new ArmSample(0.36F, -0.34F, -0.72F, 2.0F, 12.0F, 4.0F, 2.0F, 0.86F),
                new ArmSample(0.26F, -0.40F, -0.64F, -18.0F, 28.0F, -14.0F, -10.0F, 0.86F),
                new ArmSample(0.38F, -0.22F, -0.92F, 8.0F, 14.0F, -22.0F, 16.0F, 0.86F),
                new ArmSample(0.40F, -0.20F, -0.94F, 12.0F, 12.0F, -26.0F, 20.0F, 0.86F),
                new GripSample(0.0F, 4.0F, 2.0F),
                new GripSample(-14.0F, 16.0F, -14.0F),
                new GripSample(-18.0F, 10.0F, -20.0F),
                new GripSample(-22.0F, 8.0F, -24.0F),
                -14.0F, 0.10F, 18.0F);

        // 10. Уклонение на ногах (evasive_footwork) — AGGRESSIVE, VfxMotif.NONE: компактный защитный уклон
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "evasive_footwork", false, false, false,
                0.16F, 1.50F, 0.38F, 0.28F,
                6.4F, 0.58F, 1.35F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CLOUD, null,
                new ArmSample(0.34F, -0.34F, -0.68F, -68.0F, 22.0F, -16.0F, 14.0F, 0.82F),
                new ArmSample(0.34F, -0.32F, -0.70F, -70.0F, 24.0F, -14.0F, 12.0F, 0.82F),
                new ArmSample(0.24F, -0.40F, -0.62F, -58.0F, 34.0F, -24.0F, 22.0F, 0.82F),
                new ArmSample(0.26F, -0.38F, -0.64F, -60.0F, 32.0F, -22.0F, 20.0F, 0.82F),
                new ArmSample(0.46F, -0.30F, -0.74F, -78.0F, 10.0F, 8.0F, -4.0F, 0.82F),
                new ArmSample(0.22F, -0.28F, -0.72F, -76.0F, 30.0F, 16.0F, 16.0F, 0.82F),
                new ArmSample(0.48F, -0.32F, -0.72F, -76.0F, 8.0F, 10.0F, -6.0F, 0.82F),
                new ArmSample(0.24F, -0.30F, -0.70F, -74.0F, 28.0F, 18.0F, 18.0F, 0.82F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(0.0F, 0.0F, 0.0F),
                0.014F, 0.014F, 3.6F, 3.8F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 11. Парирование (parry) — жёсткая диагональная стальная стена поперёк корпуса
        regWeapon("parry",
                0.15F, 1.65F, 0.36F, 0.28F, 6.8F, 0.56F, 1.40F, ParticleTypes.CRIT,
                new ArmSample(0.34F, -0.32F, -0.72F, 8.0F, 16.0F, 18.0F, 6.0F, 0.86F),
                new ArmSample(0.40F, -0.34F, -0.68F, 12.0F, 10.0F, 12.0F, 2.0F, 0.86F),
                new ArmSample(0.24F, -0.28F, -0.82F, 10.0F, 34.0F, 44.0F, 22.0F, 0.86F),
                new ArmSample(0.26F, -0.30F, -0.80F, 8.0F, 30.0F, 40.0F, 18.0F, 0.86F),
                new GripSample(4.0F, 8.0F, 12.0F),
                new GripSample(6.0F, 4.0F, 8.0F),
                new GripSample(8.0F, 18.0F, 24.0F),
                new GripSample(6.0F, 14.0F, 20.0F),
                -20.0F, 0.13F, 24.0F);

        // 12. Ответный удар (riposte) — краткий отвод клинка вбок и молниеносный контрукол
        regWeapon("riposte",
                0.15F, 1.60F, 0.38F, 0.26F, 6.8F, 0.54F, 1.46F, ParticleTypes.CRIT,
                new ArmSample(0.36F, -0.32F, -0.74F, 6.0F, 14.0F, 14.0F, 4.0F, 0.86F),
                new ArmSample(0.32F, -0.30F, -0.66F, 10.0F, 24.0F, 32.0F, 14.0F, 0.86F),
                new ArmSample(0.22F, -0.28F, -0.98F, -16.0F, 22.0F, 10.0F, 12.0F, 0.86F),
                new ArmSample(0.20F, -0.30F, -1.00F, -20.0F, 24.0F, 12.0F, 14.0F, 0.86F),
                new GripSample(2.0F, 6.0F, 10.0F),
                new GripSample(6.0F, 12.0F, 24.0F),
                new GripSample(-22.0F, 14.0F, 8.0F),
                new GripSample(-26.0F, 16.0F, 10.0F),
                -16.0F, 0.11F, 18.0F);
    }
}
