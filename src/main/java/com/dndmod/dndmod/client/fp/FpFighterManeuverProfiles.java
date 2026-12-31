package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для всех 12 боевых приёмов Воина (Мастер боевых искусств).
 * Характер движения (Punchy! 2.5+ / 2.6, Camera Lock 0.0°):
 * - Резко, но выверено: повышенное демпфирование (zeta 0.64..0.74, r 0.80..1.06, без тремора Варвара).
 * - 11 агрессивно-тактических приёмов + 1 спокойный командный жест (rally, CALM).
 * - Без разделения по типу предмета: attachMainWeapon = true для 10 оружейных приёмов.
 * - Реакция на попадание (микро-хитстоп руки, отдача кисти/клинка, стальные искры) для 7 ударных приёмов,
 *   а также parry (отражение удара) и riposte (контрудар).
 */
public final class FpFighterManeuverProfiles {

    private FpFighterManeuverProfiles() {
    }

    public static void registerAll() {
        // 1. Атака с выпадом (lunging_attack) — AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "lunging_attack", false, true, false,
                0.20F, 1.30F, 0.48F, 0.30F,
                5.6F, 0.68F, 0.96F,
                VfxMotif.LUNGE_PIERCE, 0xC8D8E8, 0xF5D06A,
                ParticleTypes.CRIT, ParticleTypes.CLOUD,
                new ArmSample(0.42F, -0.34F, -0.72F, -50.0F, 6.0F, -14.0F, -8.0F, 0.82F),
                new ArmSample(0.44F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.36F, -0.38F, -0.62F, -42.0F, 28.0F, 0.0F, -4.0F, 0.82F),
                new ArmSample(0.50F, -0.38F, -0.58F, -46.0F, 2.0F, -16.0F, -12.0F, 0.85F),
                new ArmSample(0.52F, -0.42F, -0.58F, -36.0F, -2.0F, -22.0F, -18.0F, 0.82F),
                new ArmSample(0.43F, -0.33F, -0.98F, -66.0F, 20.0F, -6.0F, -6.0F, 0.87F),
                new ArmSample(0.53F, -0.43F, -0.57F, -34.0F, -4.0F, -24.0F, -20.0F, 0.82F),
                new ArmSample(0.42F, -0.34F, -1.01F, -68.0F, 22.0F, -4.0F, -4.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(12.0F, -6.0F, -4.0F),
                new GripSample(-22.0F, 4.0F, 6.0F),
                new GripSample(-24.0F, 6.0F, 8.0F),
                0.006F, 0.008F, 1.8F, 2.0F, 1.5F, 1.5F, 0.0F,
                true, 16.0F, 0.065F, 16.0F
        ));

        // 2. Толкающая атака (pushing_attack) — AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "pushing_attack", false, true, false,
                0.20F, 1.32F, 0.50F, 0.32F,
                5.2F, 0.70F, 0.90F,
                VfxMotif.SHOVE_WAVE, 0xD2D6DC, 0xE8B954,
                ParticleTypes.POOF, ParticleTypes.CRIT,
                new ArmSample(0.44F, -0.35F, -0.71F, -54.0F, 14.0F, -10.0F, -10.0F, 0.84F),
                new ArmSample(0.44F, -0.35F, -0.71F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.36F, -0.37F, -0.59F, -40.0F, 32.0F, 10.0F, -2.0F, 0.84F),
                new ArmSample(0.52F, -0.37F, -0.59F, -40.0F, -4.0F, -30.0F, -18.0F, 0.86F),
                new ArmSample(0.41F, -0.36F, -0.90F, -68.0F, 6.0F, -26.0F, -22.0F, 0.85F),
                new ArmSample(0.47F, -0.36F, -0.90F, -68.0F, 22.0F, 6.0F, 8.0F, 0.87F),
                new ArmSample(0.42F, -0.37F, -0.92F, -70.0F, 4.0F, -28.0F, -24.0F, 0.85F),
                new ArmSample(0.46F, -0.37F, -0.92F, -70.0F, 24.0F, 8.0F, 10.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(8.0F, -16.0F, -26.0F),
                new GripSample(-12.0F, 10.0F, 24.0F),
                new GripSample(-14.0F, 12.0F, 26.0F),
                0.006F, 0.008F, 1.8F, 2.0F, 1.4F, 1.6F, 0.0F,
                true, 20.0F, 0.075F, -22.0F
        ));

        // 3. Точная атака (precision_attack) — AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "precision_attack", false, true, false,
                0.19F, 1.40F, 0.44F, 0.30F,
                5.8F, 0.74F, 0.80F,
                VfxMotif.PRECISION_LINE, 0xE6F0FA, 0xFFE38A,
                ParticleTypes.ENCHANTED_HIT, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.32F, -0.73F, -50.0F, 8.0F, -14.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.32F, -0.73F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.41F, -0.34F, -0.69F, -44.0F, 16.0F, -8.0F, -6.0F, 0.82F),
                new ArmSample(0.41F, -0.24F, -0.64F, -48.0F, 10.0F, -14.0F, -12.0F, 0.85F),
                new ArmSample(0.49F, -0.36F, -0.65F, -40.0F, -2.0F, -20.0F, -16.0F, 0.82F),
                new ArmSample(0.43F, -0.30F, -0.95F, -64.0F, 18.0F, -8.0F, -6.0F, 0.86F),
                new ArmSample(0.50F, -0.37F, -0.64F, -39.0F, -3.0F, -21.0F, -17.0F, 0.82F),
                new ArmSample(0.42F, -0.31F, -0.96F, -65.0F, 19.0F, -7.0F, -5.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(10.0F, -4.0F, -2.0F),
                new GripSample(-18.0F, 3.0F, 2.0F),
                new GripSample(-19.0F, 4.0F, 3.0F),
                0.004F, 0.006F, 1.2F, 1.5F, 1.0F, 1.0F, 0.0F,
                true, 13.0F, 0.050F, 12.0F
        ));

        // 4. Провоцирующая атака (goading_attack) — AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "goading_attack", false, true, false,
                0.20F, 1.25F, 0.50F, 0.31F,
                5.5F, 0.66F, 1.02F,
                VfxMotif.GOAD_SLASH, 0xD9C2A3, 0xFF9E3D,
                ParticleTypes.CRIT, ParticleTypes.FLAME,
                new ArmSample(0.45F, -0.33F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.45F, -0.33F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.43F, -0.37F, -0.68F, -46.0F, 18.0F, -6.0F, -8.0F, 0.83F),
                new ArmSample(0.35F, -0.21F, -0.67F, -36.0F, 28.0F, 8.0F, 2.0F, 0.86F),
                new ArmSample(0.39F, -0.25F, -0.84F, -64.0F, 28.0F, 6.0F, 6.0F, 0.84F),
                new ArmSample(0.54F, -0.29F, -0.87F, -64.0F, -6.0F, -30.0F, -24.0F, 0.86F),
                new ArmSample(0.38F, -0.23F, -0.86F, -66.0F, 30.0F, 8.0F, 8.0F, 0.84F),
                new ArmSample(0.56F, -0.30F, -0.88F, -66.0F, -8.0F, -32.0F, -26.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(14.0F, 10.0F, 14.0F),
                new GripSample(-14.0F, -18.0F, -22.0F),
                new GripSample(-16.0F, -20.0F, -24.0F),
                0.007F, 0.009F, 2.2F, 2.2F, 1.8F, 1.8F, 0.0F,
                true, 17.0F, 0.058F, -20.0F
        ));

        // 5. Обезоруживающая атака (disarming_attack) — AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "disarming_attack", false, true, false,
                0.20F, 1.30F, 0.49F, 0.31F,
                5.7F, 0.67F, 1.00F,
                VfxMotif.DISARM_HOOK, 0xC0D0DE, 0xFFD97D,
                ParticleTypes.ENCHANTED_HIT, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.35F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.45F, -0.35F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.42F, -0.39F, -0.69F, -48.0F, 22.0F, -2.0F, -6.0F, 0.83F),
                new ArmSample(0.54F, -0.43F, -0.65F, -72.0F, 2.0F, -34.0F, -26.0F, 0.86F),
                new ArmSample(0.50F, -0.33F, -0.79F, -60.0F, 0.0F, -20.0F, -16.0F, 0.84F),
                new ArmSample(0.47F, -0.27F, -0.86F, -36.0F, 24.0F, 12.0F, 14.0F, 0.87F),
                new ArmSample(0.51F, -0.32F, -0.80F, -62.0F, -2.0F, -22.0F, -18.0F, 0.84F),
                new ArmSample(0.46F, -0.26F, -0.87F, -33.0F, 26.0F, 15.0F, 16.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-14.0F, -10.0F, -20.0F),
                new GripSample(22.0F, 14.0F, 30.0F),
                new GripSample(25.0F, 16.0F, 34.0F),
                0.006F, 0.008F, 1.9F, 2.0F, 1.8F, 2.0F, 0.0F,
                true, 18.0F, 0.055F, 26.0F
        ));

        // 6. Отвлекающий удар (distracting_strike) — AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "distracting_strike", false, true, false,
                0.19F, 1.25F, 0.46F, 0.30F,
                5.9F, 0.65F, 1.05F,
                VfxMotif.DISTRACT_FLICK, 0xD8E2EC, 0xA8E0FF,
                ParticleTypes.GLOW, ParticleTypes.CRIT,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.45F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.51F, -0.22F, -0.90F, -68.0F, -6.0F, -28.0F, -20.0F, 0.85F),
                new ArmSample(0.51F, -0.28F, -0.63F, -42.0F, 4.0F, -18.0F, -14.0F, 0.86F),
                new ArmSample(0.39F, -0.38F, -0.66F, -44.0F, 24.0F, 0.0F, -4.0F, 0.83F),
                new ArmSample(0.33F, -0.30F, -0.89F, -66.0F, 32.0F, 12.0F, 10.0F, 0.86F),
                new ArmSample(0.38F, -0.39F, -0.65F, -42.0F, 26.0F, 2.0F, -2.0F, 0.83F),
                new ArmSample(0.31F, -0.31F, -0.90F, -68.0F, 34.0F, 14.0F, 12.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(10.0F, -8.0F, -10.0F),
                new GripSample(-16.0F, 18.0F, 24.0F),
                new GripSample(-18.0F, 20.0F, 26.0F),
                0.006F, 0.008F, 2.0F, 2.0F, 1.8F, 1.8F, 0.0F,
                true, 15.0F, 0.052F, 20.0F
        ));

        // 7. Широкая атака (sweeping_attack) — AGGRESSIVE + оружие + hit-reaction
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "sweeping_attack", false, true, false,
                0.20F, 1.35F, 0.54F, 0.33F,
                5.1F, 0.69F, 0.94F,
                VfxMotif.SWEEP_ARC, 0xD4DCE6, 0xF5B74B,
                ParticleTypes.SWEEP_ATTACK, ParticleTypes.CRIT,
                new ArmSample(0.44F, -0.35F, -0.72F, -52.0F, 14.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.44F, -0.35F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.38F, -0.36F, -0.74F, -56.0F, 28.0F, 2.0F, -2.0F, 0.83F),
                new ArmSample(0.56F, -0.31F, -0.64F, -48.0F, -10.0F, -34.0F, -26.0F, 0.86F),
                new ArmSample(0.54F, -0.39F, -0.66F, -42.0F, -4.0F, -24.0F, -20.0F, 0.83F),
                new ArmSample(0.26F, -0.32F, -0.86F, -60.0F, 42.0F, 16.0F, 16.0F, 0.87F),
                new ArmSample(0.55F, -0.40F, -0.65F, -41.0F, -6.0F, -26.0F, -22.0F, 0.83F),
                new ArmSample(0.23F, -0.33F, -0.87F, -61.0F, 45.0F, 19.0F, 18.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(4.0F, -18.0F, -26.0F),
                new GripSample(-8.0F, 22.0F, 30.0F),
                new GripSample(-9.0F, 25.0F, 33.0F),
                0.007F, 0.009F, 2.1F, 2.0F, 1.8F, 2.0F, 0.0F,
                true, 16.0F, 0.056F, 24.0F
        ));

        // 8. Сплочение (rally) — Бонусное действие, CALM, командное приветствие без оружия
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "rally", true, false, false,
                0.30F, 1.65F, 0.96F, 0.48F,
                3.4F, 0.88F, 0.12F,
                VfxMotif.RALLY_BANNER, 0xF5C542, 0xFFF4C2,
                ParticleTypes.WAX_ON, ParticleTypes.END_ROD,
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.45F, -0.34F, -0.73F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.51F, -0.26F, -0.77F, -41.0F, 4.0F, -16.0F, -12.0F, 0.83F),
                new ArmSample(0.39F, -0.26F, -0.77F, -41.0F, 20.0F, -4.0F, -6.0F, 0.84F),
                new ArmSample(0.42F, -0.19F, -0.79F, -37.0F, 20.0F, -1.0F, -4.0F, 0.83F),
                new ArmSample(0.48F, -0.18F, -0.81F, -34.0F, 2.0F, -20.0F, -16.0F, 0.84F),
                new ArmSample(0.44F, -0.27F, -0.76F, -45.0F, 16.0F, -6.0F, -7.0F, 0.83F),
                new ArmSample(0.46F, -0.26F, -0.77F, -43.0F, 7.0F, -15.0F, -13.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(8.0F, 6.0F, 5.0F),
                new GripSample(14.0F, -8.0F, -9.0F),
                new GripSample(7.0F, -4.0F, -4.0F),
                0.011F, 0.016F, 2.6F, 2.5F, 2.0F, 2.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F
        ));

        // 9. Атака с финтом (feinting_attack) — Бонусное действие, AGGRESSIVE + оружие
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "feinting_attack", false, true, false,
                0.19F, 1.25F, 0.50F, 0.32F,
                5.8F, 0.64F, 1.06F,
                VfxMotif.FEINT_CROSS, 0xCEDAE6, 0xFFCE54,
                ParticleTypes.SWEEP_ATTACK, ParticleTypes.ENCHANTED_HIT,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.45F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.41F, -0.28F, -0.78F, -60.0F, 22.0F, -2.0F, -4.0F, 0.83F),
                new ArmSample(0.34F, -0.41F, -0.67F, -68.0F, 30.0F, 8.0F, 6.0F, 0.86F),
                new ArmSample(0.51F, -0.38F, -0.66F, -44.0F, 0.0F, -20.0F, -16.0F, 0.83F),
                new ArmSample(0.52F, -0.20F, -0.88F, -40.0F, -4.0F, -30.0F, -22.0F, 0.87F),
                new ArmSample(0.52F, -0.39F, -0.65F, -42.0F, -2.0F, -22.0F, -18.0F, 0.83F),
                new ArmSample(0.54F, -0.19F, -0.89F, -38.0F, -6.0F, -32.0F, -24.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-12.0F, 14.0F, 16.0F),
                new GripSample(18.0F, -16.0F, -22.0F),
                new GripSample(20.0F, -18.0F, -24.0F),
                0.007F, 0.009F, 2.2F, 2.1F, 1.9F, 2.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F
        ));

        // 10. Активное уклонение (evasive_footwork) — Бонусное действие, AGGRESSIVE (собранная стойка без тряски камеры)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "evasive_footwork", false, false, false,
                0.20F, 1.35F, 0.48F, 0.30F,
                5.4F, 0.72F, 0.88F,
                VfxMotif.EVASIVE_RING, 0xA8C8E8, 0xFFFFFF,
                ParticleTypes.CLOUD, ParticleTypes.ENCHANT,
                new ArmSample(0.46F, -0.35F, -0.71F, -54.0F, 14.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.46F, -0.35F, -0.71F, -54.0F, 14.0F, -10.0F, -10.0F, 0.84F),
                new ArmSample(0.38F, -0.43F, -0.63F, -66.0F, 28.0F, 4.0F, -2.0F, 0.83F),
                new ArmSample(0.54F, -0.43F, -0.63F, -66.0F, 0.0F, -24.0F, -18.0F, 0.84F),
                new ArmSample(0.52F, -0.24F, -0.82F, -36.0F, 2.0F, -24.0F, -18.0F, 0.83F),
                new ArmSample(0.40F, -0.24F, -0.82F, -36.0F, 26.0F, 4.0F, 2.0F, 0.85F),
                new ArmSample(0.53F, -0.23F, -0.83F, -34.0F, 0.0F, -26.0F, -20.0F, 0.83F),
                new ArmSample(0.39F, -0.23F, -0.83F, -34.0F, 28.0F, 6.0F, 4.0F, 0.85F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-8.0F, -10.0F, -10.0F),
                new GripSample(14.0F, 10.0F, 14.0F),
                new GripSample(16.0F, 12.0F, 16.0F),
                0.008F, 0.010F, 2.4F, 2.2F, 1.6F, 1.6F, 0.0F,
                false, 0.0F, 0.0F, 0.0F
        ));

        // 11. Парирование (parry) — Реакция, AGGRESSIVE + оружие + hit-reaction (жёсткий блок сталью)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "parry", false, true, false,
                0.16F, 1.20F, 0.42F, 0.28F,
                6.0F, 0.72F, 0.92F,
                VfxMotif.PARRY_CLASH, 0xDCE8F4, 0xFFF2B2,
                ParticleTypes.CRIT, ParticleTypes.END_ROD,
                new ArmSample(0.44F, -0.34F, -0.71F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.44F, -0.34F, -0.71F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.40F, -0.37F, -0.67F, -48.0F, 20.0F, -2.0F, -4.0F, 0.83F),
                new ArmSample(0.50F, -0.40F, -0.65F, -64.0F, 2.0F, -24.0F, -20.0F, 0.85F),
                new ArmSample(0.47F, -0.28F, -0.80F, -40.0F, 0.0F, -26.0F, -20.0F, 0.84F),
                new ArmSample(0.45F, -0.26F, -0.83F, -36.0F, 28.0F, 12.0F, 12.0F, 0.87F),
                new ArmSample(0.48F, -0.27F, -0.81F, -38.0F, -2.0F, -28.0F, -22.0F, 0.84F),
                new ArmSample(0.44F, -0.25F, -0.84F, -34.0F, 30.0F, 14.0F, 14.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-8.0F, -10.0F, -18.0F),
                new GripSample(16.0F, 16.0F, 28.0F),
                new GripSample(18.0F, 18.0F, 30.0F),
                0.005F, 0.007F, 1.5F, 1.6F, 1.4F, 1.6F, 0.0F,
                true, 19.0F, 0.068F, -24.0F
        ));

        // 12. Ответный удар (riposte) — Реакция, AGGRESSIVE + оружие + hit-reaction (отвод + молниеносный контрудар)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "riposte", false, true, false,
                0.17F, 1.22F, 0.45F, 0.30F,
                6.0F, 0.65F, 1.04F,
                VfxMotif.RIPOSTE_COUNTER, 0xE2ECF5, 0xFFD166,
                ParticleTypes.ENCHANTED_HIT, ParticleTypes.CRIT,
                new ArmSample(0.44F, -0.34F, -0.72F, -52.0F, 12.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.44F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.85F),
                new ArmSample(0.48F, -0.26F, -0.76F, -40.0F, 2.0F, -24.0F, -18.0F, 0.84F),
                new ArmSample(0.38F, -0.21F, -0.66F, -36.0F, 28.0F, 12.0F, 8.0F, 0.86F),
                new ArmSample(0.36F, -0.40F, -0.62F, -38.0F, 28.0F, 2.0F, 0.0F, 0.83F),
                new ArmSample(0.35F, -0.29F, -0.96F, -66.0F, 24.0F, -16.0F, -12.0F, 0.87F),
                new ArmSample(0.35F, -0.41F, -0.61F, -36.0F, 30.0F, 4.0F, 2.0F, 0.83F),
                new ArmSample(0.34F, -0.30F, -0.98F, -68.0F, 26.0F, -18.0F, -14.0F, 0.87F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(16.0F, 16.0F, 24.0F),
                new GripSample(-22.0F, 8.0F, -8.0F),
                new GripSample(-24.0F, 10.0F, -10.0F),
                0.006F, 0.008F, 1.8F, 1.9F, 1.6F, 1.6F, 0.0F,
                true, 18.0F, 0.062F, 20.0F
        ));
    }
}
