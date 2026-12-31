package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для всех 7 классовых действий и бонусных действий Варвара
 * (5 AGGRESSIVE + 2 CALM, стандарт Punchy! 2.5+ / 2.6, Camera Lock 0.0°):
 * - rage (БД, AGGRESSIVE): сведение кулаков к груди и взрывной рёв в стороны;
 * - reckless_attack (ОД, AGGRESSIVE + оружие): широкий верхнеправый замах и диагональное рассечение;
 * - frenzy (БД, AGGRESSIVE + тремор): высокое перекрестье над бровями и дикий разрыв крестом;
 * - frenzy_attack (БД, AGGRESSIVE + оружие): быстрый нижний замах и яростный апперкот вверх-вкрест;
 * - intimidating_presence (ОД, AGGRESSIVE): тяжёлый подъём и властный толчок вперёд с удержанием;
 * - phantom_eyes (ОД, CALM SLE-цикл): мягкое обрамление по краям обзора (прицел 0% перекрыт);
 * - spirit_walker (Ритуал, CALM): плавное воздевание обеих ладоней к духам природы.
 */
public final class FpBarbarianAbilityProfiles {

    private FpBarbarianAbilityProfiles() {
    }

    public static void registerAll() {
        // 1. Ярость (rage) — Бонусное действие, AGGRESSIVE, Primal Chest Roar
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "rage", false, false, false,
                0.22F, 1.30F, 0.54F, 0.34F,
                6.0F, 0.56F, 1.45F,
                VfxMotif.RAGE_BURST, 0xFF3A1E, 0xFFAE34,
                ParticleTypes.FLAME, ParticleTypes.CRIT,
                new ArmSample(0.46F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -12.0F, 0.84F),
                new ArmSample(0.46F, -0.34F, -0.72F, -54.0F, 14.0F, -10.0F, -12.0F, 0.84F),
                new ArmSample(0.28F, -0.32F, -0.64F, -38.0F, 40.0F, 8.0F, 2.0F, 0.88F),
                new ArmSample(0.28F, -0.32F, -0.64F, -38.0F, 40.0F, 8.0F, 2.0F, 0.88F),
                new ArmSample(0.48F, -0.18F, -0.82F, -64.0F, 2.0F, -24.0F, -26.0F, 0.86F),
                new ArmSample(0.48F, -0.18F, -0.82F, -64.0F, 2.0F, -24.0F, -26.0F, 0.86F),
                new ArmSample(0.50F, -0.20F, -0.80F, -66.0F, 0.0F, -26.0F, -30.0F, 0.86F),
                new ArmSample(0.50F, -0.20F, -0.80F, -66.0F, 0.0F, -26.0F, -30.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(14.0F, 14.0F, 14.0F),
                new GripSample(-22.0F, -16.0F, -20.0F),
                new GripSample(-26.0F, -20.0F, -24.0F),
                0.010F, 0.012F, 3.0F, 3.0F, 2.0F, 2.0F, 0.0025F
        ));

        // 2. Безрассудная атака (reckless_attack) — Основное действие, AGGRESSIVE + оружие, Overhead-Right Cleave
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "reckless_attack", false, true, false,
                0.22F, 1.35F, 0.52F, 0.32F,
                5.8F, 0.58F, 1.40F,
                VfxMotif.CLEAVE_ARC, 0xE6392E, 0xFFD06A,
                ParticleTypes.SWEEP_ATTACK, ParticleTypes.CRIT,
                new ArmSample(0.44F, -0.34F, -0.70F, -50.0F, 18.0F, -8.0F, -8.0F, 0.82F),
                new ArmSample(0.44F, -0.32F, -0.74F, -56.0F, 12.0F, -12.0F, -10.0F, 0.86F),
                new ArmSample(0.38F, -0.26F, -0.76F, -62.0F, 26.0F, -2.0F, 0.0F, 0.84F),
                new ArmSample(0.50F, -0.14F, -0.68F, -34.0F, -4.0F, -26.0F, -24.0F, 0.88F),
                new ArmSample(0.54F, -0.38F, -0.68F, -44.0F, -6.0F, -22.0F, -20.0F, 0.82F),
                new ArmSample(0.26F, -0.20F, -0.88F, -70.0F, 36.0F, 12.0F, 14.0F, 0.88F),
                new ArmSample(0.56F, -0.38F, -0.66F, -42.0F, -8.0F, -24.0F, -22.0F, 0.82F),
                new ArmSample(0.22F, -0.22F, -0.90F, -74.0F, 40.0F, 16.0F, 18.0F, 0.88F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(18.0F, -10.0F, -10.0F),
                new GripSample(-24.0F, 20.0F, 28.0F),
                new GripSample(-28.0F, 24.0F, 32.0F),
                0.008F, 0.011F, 2.5F, 2.8F, 2.2F, 2.5F, 0.0F
        ));

        // 3. Бешенство (frenzy) — Бонусное действие, AGGRESSIVE + тремор, High X-Cross Rip
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "frenzy", false, false, false,
                0.20F, 1.05F, 0.58F, 0.36F,
                6.4F, 0.52F, 1.55F,
                VfxMotif.FRENZY_CROSS, 0xD91E2A, 0xFF7B1A,
                ParticleTypes.LAVA, ParticleTypes.ANGRY_VILLAGER,
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 16.0F, -10.0F, -14.0F, 0.85F),
                new ArmSample(0.45F, -0.34F, -0.72F, -52.0F, 16.0F, -10.0F, -14.0F, 0.85F),
                new ArmSample(0.27F, -0.16F, -0.66F, -28.0F, 44.0F, 10.0F, 6.0F, 0.88F),
                new ArmSample(0.27F, -0.16F, -0.66F, -28.0F, 44.0F, 10.0F, 6.0F, 0.88F),
                new ArmSample(0.49F, -0.26F, -0.84F, -62.0F, 2.0F, -28.0F, -30.0F, 0.86F),
                new ArmSample(0.49F, -0.26F, -0.84F, -62.0F, 2.0F, -28.0F, -30.0F, 0.86F),
                new ArmSample(0.51F, -0.28F, -0.82F, -64.0F, 0.0F, -30.0F, -32.0F, 0.86F),
                new ArmSample(0.51F, -0.28F, -0.82F, -64.0F, 0.0F, -30.0F, -32.0F, 0.86F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(18.0F, 14.0F, 18.0F),
                new GripSample(-22.0F, -20.0F, -22.0F),
                new GripSample(-26.0F, -22.0F, -24.0F),
                0.011F, 0.013F, 3.6F, 3.2F, 2.4F, 2.4F, 0.0045F
        ));

        // 4. Атака бешенства (frenzy_attack) — Бонусное действие, AGGRESSIVE + оружие, Savage Uppercut Twin-Slash
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "frenzy_attack", false, true, false,
                0.18F, 1.00F, 0.44F, 0.28F,
                6.6F, 0.54F, 1.50F,
                VfxMotif.SAVAGE_CLAWS, 0xFF2E1F, 0xFF9F29,
                ParticleTypes.ENCHANTED_HIT, ParticleTypes.FLAME,
                new ArmSample(0.46F, -0.35F, -0.73F, -50.0F, 18.0F, -8.0F, -10.0F, 0.82F),
                new ArmSample(0.46F, -0.35F, -0.73F, -58.0F, 12.0F, -12.0F, -12.0F, 0.86F),
                new ArmSample(0.40F, -0.27F, -0.79F, -44.0F, 34.0F, 4.0F, 2.0F, 0.84F),
                new ArmSample(0.56F, -0.42F, -0.65F, -76.0F, -14.0F, -36.0F, -30.0F, 0.86F),
                new ArmSample(0.56F, -0.41F, -0.65F, -66.0F, -2.0F, -24.0F, -20.0F, 0.82F),
                new ArmSample(0.36F, -0.13F, -0.87F, -30.0F, 36.0F, 14.0F, 14.0F, 0.88F),
                new ArmSample(0.58F, -0.43F, -0.63F, -68.0F, -4.0F, -26.0F, -22.0F, 0.82F),
                new ArmSample(0.34F, -0.11F, -0.89F, -26.0F, 38.0F, 16.0F, 16.0F, 0.88F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(-18.0F, -18.0F, -18.0F),
                new GripSample(30.0F, 22.0F, 26.0F),
                new GripSample(34.0F, 24.0F, 28.0F),
                0.010F, 0.011F, 3.2F, 3.0F, 2.6F, 2.4F, 0.0035F
        ));

        // 5. Пугающее присутствие (intimidating_presence) — Основное действие, AGGRESSIVE, Dominant Loom & Forward Thrust
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "intimidating_presence", false, false, false,
                0.24F, 1.45F, 0.62F, 0.38F,
                5.2F, 0.60F, 1.25F,
                VfxMotif.DREAD_WAVE, 0x8E1A32, 0xF29F3D,
                ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SMOKE,
                new ArmSample(0.46F, -0.33F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.46F, -0.33F, -0.72F, -54.0F, 14.0F, -10.0F, -10.0F, 0.83F),
                new ArmSample(0.40F, -0.23F, -0.66F, -40.0F, 26.0F, 0.0F, -2.0F, 0.86F),
                new ArmSample(0.54F, -0.15F, -0.62F, -32.0F, -2.0F, -24.0F, -20.0F, 0.88F),
                new ArmSample(0.40F, -0.35F, -0.80F, -64.0F, 28.0F, 2.0F, 4.0F, 0.84F),
                new ArmSample(0.50F, -0.29F, -0.87F, -64.0F, 6.0F, -16.0F, -22.0F, 0.88F),
                new ArmSample(0.38F, -0.35F, -0.80F, -66.0F, 30.0F, 4.0F, 6.0F, 0.84F),
                new ArmSample(0.51F, -0.30F, -0.88F, -66.0F, 4.0F, -18.0F, -24.0F, 0.88F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(18.0F, -10.0F, -10.0F),
                new GripSample(-22.0F, -12.0F, -14.0F),
                new GripSample(-26.0F, -14.0F, -16.0F),
                0.008F, 0.010F, 2.2F, 2.5F, 1.8F, 1.8F, 0.0F
        ));

        // 6. Призрачный взор (phantom_eyes) — Основное действие (удержание), CALM SLE-цикл, Eagle Sight Outer Frame
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "phantom_eyes", true, false, true,
                0.32F, 1.40F, 0.80F, 0.42F,
                2.8F, 0.86F, 0.15F,
                VfxMotif.EAGLE_WINGS, 0x4FD6F5, 0xE7FAFF,
                ParticleTypes.END_ROD, ParticleTypes.GLOW,
                new ArmSample(0.50F, -0.30F, -0.72F, -48.0F, 6.0F, -16.0F, -14.0F, 0.80F),
                new ArmSample(0.50F, -0.30F, -0.72F, -48.0F, 6.0F, -16.0F, -14.0F, 0.80F),
                new ArmSample(0.54F, -0.24F, -0.77F, -40.0F, -2.0F, -20.0F, -16.0F, 0.80F),
                new ArmSample(0.54F, -0.24F, -0.77F, -40.0F, -2.0F, -20.0F, -16.0F, 0.80F),
                new ArmSample(0.52F, -0.21F, -0.79F, -36.0F, 2.0F, -24.0F, -18.0F, 0.80F),
                new ArmSample(0.52F, -0.21F, -0.79F, -36.0F, 2.0F, -24.0F, -18.0F, 0.80F),
                new ArmSample(0.49F, -0.27F, -0.74F, -44.0F, 8.0F, -18.0F, -15.0F, 0.80F),
                new ArmSample(0.49F, -0.27F, -0.74F, -44.0F, 8.0F, -18.0F, -15.0F, 0.80F),
                new GripSample(5.0F, -4.0F, -5.0F),
                new GripSample(12.0F, -10.0F, -10.0F),
                new GripSample(15.0F, -8.0F, -12.0F),
                new GripSample(8.0F, -3.0F, -7.0F),
                0.014F, 0.022F, 4.0F, 3.8F, 3.5F, 3.2F, 0.0F
        ));

        // 7. Духовный странник (spirit_walker) — Ритуал, CALM, Totemic Spirit Communion Rising Arc
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "spirit_walker", true, false, false,
                0.34F, 1.85F, 1.15F, 0.50F,
                3.2F, 0.88F, 0.10F,
                VfxMotif.TOTEM_SPIRAL, 0x3FD6A5, 0xBFFFE7,
                ParticleTypes.TOTEM_OF_UNDYING, ParticleTypes.HAPPY_VILLAGER,
                new ArmSample(0.46F, -0.34F, -0.73F, -52.0F, 14.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.46F, -0.34F, -0.73F, -52.0F, 14.0F, -10.0F, -10.0F, 0.82F),
                new ArmSample(0.40F, -0.25F, -0.78F, -42.0F, 22.0F, -4.0F, -6.0F, 0.84F),
                new ArmSample(0.40F, -0.25F, -0.78F, -42.0F, 22.0F, -4.0F, -6.0F, 0.84F),
                new ArmSample(0.50F, -0.16F, -0.81F, -32.0F, 2.0F, -24.0F, -20.0F, 0.84F),
                new ArmSample(0.50F, -0.16F, -0.81F, -32.0F, 2.0F, -24.0F, -20.0F, 0.84F),
                new ArmSample(0.48F, -0.26F, -0.77F, -42.0F, 8.0F, -17.0F, -14.0F, 0.83F),
                new ArmSample(0.48F, -0.26F, -0.77F, -42.0F, 8.0F, -17.0F, -14.0F, 0.83F),
                new GripSample(0.0F, 0.0F, 0.0F),
                new GripSample(8.0F, 6.0F, 6.0F),
                new GripSample(16.0F, -10.0F, -12.0F),
                new GripSample(8.0F, -5.0F, -6.0F),
                0.012F, 0.018F, 3.0F, 2.8F, 2.5F, 2.4F, 0.0F
        ));
    }
}
