package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили анимаций от первого лица для Плута и Следопыта
 * (стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°):
 * - Плут (AGGRESSIVE): uncanny_dodge (с оружием + отдача кисти), dash (теневой рывок).
 * - Следопыт (между агрессией и спокойствием — собранный охотник):
 *   giant_slayer (сдержанный контр-удар с оружием), hunters_mark (собранный прицел),
 *   hail_of_thorns (плавное натяжение), lightning_arrow (собранный грозовой взвод).
 */
final class FpRogueRangerAbilityProfiles {

    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);

    private FpRogueRangerAbilityProfiles() {
    }

    static void registerAll() {
        // ==================== ПЛУТ (AGGRESSIVE) ====================

        // 1. Невероятное уклонение (реакция, AGGRESSIVE, с оружием + тактильная отдача)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "uncanny_dodge",
                false, true, false,
                0.24F, 1.70F, 0.46F, 0.30F,
                6.4F, 0.56F, 1.35F,
                VfxMotif.ROGUE_UNCANNY_DODGE,
                0x5A4BB5, 0xD8E4FF,
                ParticleTypes.SMOKE, ParticleTypes.CRIT,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 10.0F, 12.0F, 0.80F),
                new ArmSample(0.35F, -0.32F, -0.65F, -68.0F, 26.0F, -22.0F, -14.0F, 0.80F),
                new ArmSample(0.50F, -0.39F, -0.67F, -74.0F, -24.0F, 28.0F, 18.0F, 0.80F),
                new ArmSample(0.44F, -0.26F, -0.76F, -50.0F, -4.0F, 12.0F, -20.0F, 0.82F),
                new ArmSample(0.40F, -0.22F, -0.82F, -44.0F, 6.0F, -24.0F, -22.0F, 0.82F),
                new ArmSample(0.45F, -0.25F, -0.77F, -48.0F, -6.0F, 14.0F, -22.0F, 0.82F),
                new ArmSample(0.39F, -0.21F, -0.83F, -42.0F, 8.0F, -26.0F, -24.0F, 0.82F),
                ZERO_GRIP,
                new GripSample(-10.0F, -14.0F, 20.0F),
                new GripSample(22.0F, 22.0F, -38.0F),
                new GripSample(24.0F, 24.0F, -40.0F),
                0.014F, 0.012F, 3.2F, 2.8F, 3.0F, 3.2F, 0.0F,
                true, -10.0F, 0.045F, 15.0F
        ));

        // 2. Рывок / Хитрое действие (AGGRESSIVE) — пружинящий теневой выпад вперёд
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "dash",
                false, false, false,
                0.26F, 1.75F, 0.50F, 0.32F,
                6.0F, 0.58F, 1.30F,
                VfxMotif.ROGUE_SHADOW_DASH,
                0x3B4A6B, 0x8CE8FF,
                ParticleTypes.CLOUD, ParticleTypes.CRIT,
                new ArmSample(0.40F, -0.34F, -0.68F, -64.0F, 14.0F, -12.0F, -10.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -64.0F, -12.0F, 10.0F, 12.0F, 0.80F),
                new ArmSample(0.43F, -0.38F, -0.64F, -74.0F, 2.0F, -18.0F, 10.0F, 0.80F),
                new ArmSample(0.42F, -0.40F, -0.66F, -78.0F, 0.0F, 28.0F, -14.0F, 0.80F),
                new ArmSample(0.34F, -0.24F, -0.80F, -50.0F, 30.0F, 8.0F, -18.0F, 0.82F),
                new ArmSample(0.51F, -0.26F, -0.86F, -46.0F, -28.0F, -14.0F, 22.0F, 0.82F),
                new ArmSample(0.33F, -0.23F, -0.81F, -49.0F, 32.0F, 10.0F, -20.0F, 0.82F),
                new ArmSample(0.52F, -0.25F, -0.87F, -44.0F, -30.0F, -16.0F, 24.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.014F, 0.012F, 3.0F, 2.6F, 0.0F, 0.0F, 0.0F
        ));

        // ==================== СЛЕДОПЫТ (СБАЛАНСИРОВАННЫЙ ОХОТНИК) ====================

        // 3. Убийца великанов (реакция, сдержанный AGGRESSIVE, с оружием + тактильная отдача)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "giant_slayer",
                false, true, false,
                0.28F, 1.95F, 0.54F, 0.34F,
                5.0F, 0.68F, 0.85F,
                VfxMotif.RANGER_GIANT_SLAYER,
                0x3FC47E, 0xD9E4EC,
                ParticleTypes.SWEEP_ATTACK, ParticleTypes.CRIT,
                new ArmSample(0.40F, -0.34F, -0.68F, -63.0F, 14.0F, -10.0F, -8.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -63.0F, -12.0F, 10.0F, 10.0F, 0.80F),
                new ArmSample(0.37F, -0.36F, -0.66F, -67.0F, 22.0F, -18.0F, -8.0F, 0.80F),
                new ArmSample(0.48F, -0.40F, -0.67F, -73.0F, -22.0F, 26.0F, 14.0F, 0.80F),
                new ArmSample(0.43F, -0.27F, -0.74F, -53.0F, 4.0F, 2.0F, -14.0F, 0.82F),
                new ArmSample(0.42F, -0.21F, -0.83F, -45.0F, 2.0F, -14.0F, -16.0F, 0.82F),
                new ArmSample(0.44F, -0.26F, -0.75F, -52.0F, 3.0F, 4.0F, -15.0F, 0.82F),
                new ArmSample(0.41F, -0.20F, -0.84F, -44.0F, 3.0F, -16.0F, -18.0F, 0.82F),
                ZERO_GRIP,
                new GripSample(-12.0F, -10.0F, 16.0F),
                new GripSample(20.0F, 16.0F, -28.0F),
                new GripSample(22.0F, 18.0F, -30.0F),
                0.011F, 0.009F, 2.4F, 2.0F, 2.2F, 2.4F, 0.0F,
                true, -12.0F, 0.055F, 16.0F
        ));

        // 4. Метка охотника (собранный CALM — спокойная сосредоточенная фиксация цели)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hunters_mark",
                true, false, false,
                0.30F, 2.15F, 0.96F, 0.50F,
                3.2F, 0.82F, 0.20F,
                VfxMotif.RANGER_HUNTERS_MARK,
                0x45D68E, 0xFFE07A,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                new ArmSample(0.40F, -0.34F, -0.68F, -63.0F, 12.0F, -10.0F, -8.0F, 0.78F),
                new ArmSample(0.45F, -0.34F, -0.71F, -63.0F, -10.0F, 10.0F, 8.0F, 0.78F),
                new ArmSample(0.38F, -0.30F, -0.73F, -58.0F, 16.0F, -5.0F, -12.0F, 0.78F),
                new ArmSample(0.43F, -0.29F, -0.76F, -57.0F, -6.0F, 4.0F, 12.0F, 0.78F),
                new ArmSample(0.36F, -0.26F, -0.78F, -53.0F, 20.0F, 0.0F, -16.0F, 0.80F),
                new ArmSample(0.41F, -0.23F, -0.82F, -51.0F, -2.0F, -2.0F, 16.0F, 0.80F),
                new ArmSample(0.38F, -0.30F, -0.73F, -58.0F, 16.0F, -5.0F, -12.0F, 0.78F),
                new ArmSample(0.43F, -0.29F, -0.76F, -57.0F, -6.0F, 4.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.010F, 0.008F, 1.8F, 1.6F, 0.0F, 0.0F, 0.0F
        ));

        // 5. Град шипов (собранный CALM — плавное натяжение и зачарование стрелы шипами)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hail_of_thorns",
                true, false, false,
                0.32F, 2.15F, 1.02F, 0.50F,
                3.3F, 0.80F, 0.22F,
                VfxMotif.RANGER_HAIL_OF_THORNS,
                0x52C95A, 0xD2C46C,
                ParticleTypes.HAPPY_VILLAGER, ParticleTypes.CRIT,
                new ArmSample(0.40F, -0.34F, -0.68F, -63.0F, 12.0F, -10.0F, -8.0F, 0.78F),
                new ArmSample(0.45F, -0.34F, -0.71F, -63.0F, -10.0F, 10.0F, 8.0F, 0.78F),
                new ArmSample(0.43F, -0.29F, -0.73F, -57.0F, 7.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.30F, -0.74F, -58.0F, -15.0F, 3.0F, 12.0F, 0.78F),
                new ArmSample(0.46F, -0.24F, -0.78F, -51.0F, 1.0F, 2.0F, -16.0F, 0.80F),
                new ArmSample(0.51F, -0.25F, -0.78F, -53.0F, -21.0F, -4.0F, 16.0F, 0.80F),
                new ArmSample(0.43F, -0.29F, -0.73F, -57.0F, 7.0F, -4.0F, -12.0F, 0.78F),
                new ArmSample(0.48F, -0.30F, -0.74F, -58.0F, -15.0F, 3.0F, 12.0F, 0.78F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.009F, 2.0F, 1.8F, 0.0F, 0.0F, 0.0F
        ));

        // 6. Молниевая стрела (сдержанный AGGRESSIVE — чёткий грозовой взвод тетивы)
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "lightning_arrow",
                false, false, false,
                0.28F, 1.95F, 0.56F, 0.34F,
                5.0F, 0.68F, 0.88F,
                VfxMotif.RANGER_LIGHTNING_ARROW,
                0x58D6FF, 0xFFF7D6,
                ParticleTypes.ELECTRIC_SPARK, ParticleTypes.END_ROD,
                new ArmSample(0.40F, -0.34F, -0.68F, -63.0F, 12.0F, -10.0F, -8.0F, 0.80F),
                new ArmSample(0.45F, -0.34F, -0.71F, -63.0F, -10.0F, 10.0F, 10.0F, 0.80F),
                new ArmSample(0.36F, -0.32F, -0.65F, -59.0F, 20.0F, -16.0F, -8.0F, 0.80F),
                new ArmSample(0.49F, -0.38F, -0.66F, -73.0F, -22.0F, 26.0F, 14.0F, 0.80F),
                new ArmSample(0.41F, -0.22F, -0.84F, -47.0F, 4.0F, 4.0F, -14.0F, 0.82F),
                new ArmSample(0.44F, -0.23F, -0.85F, -45.0F, 0.0F, -12.0F, -16.0F, 0.82F),
                new ArmSample(0.42F, -0.21F, -0.85F, -46.0F, 3.0F, 6.0F, -16.0F, 0.82F),
                new ArmSample(0.43F, -0.22F, -0.86F, -44.0F, 1.0F, -14.0F, -18.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.009F, 2.4F, 2.0F, 0.0F, 0.0F, 0.0F
        ));
    }
}
