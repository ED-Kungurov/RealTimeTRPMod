package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.PresentationMode;
import com.dndmod.dndmod.client.fp.FpClassAbilityProfile.VfxMotif;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Профили FP-анимаций для Колдуна, расового дыхания и общих реакций (8):
 * - Колдун (4 — Asymmetric Pact / Shadow): рваная асимметричная пактовая пластика.
 * - dragon_breath: BREATH_STANCE (низкое обрамление челюсти/груди, прицел и конус дыхания открыты).
 * - protection: чисто физический перехват щитом Воина/Паладина (MARTIAL_PHYSICAL_BARE, VfxMotif.NONE).
 * - shield / feather_fall: чёткий одноручный барьер и мягкая левитация.
 */
final class FpWarlockSharedAbilityProfiles {

    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);
    private static final ArmSample OFF_ANCHOR = new ArmSample(0.42F, -0.37F, -0.66F, -62.0F, 14.0F, -10.0F, 6.0F, 0.78F);

    private FpWarlockSharedAbilityProfiles() {
    }

    static void registerAll() {
        // ==================== КОЛДУН (4 — Asymmetric Pact / Shadow) ====================

        // 1. Единство с тенями (one_with_shadows) — CALM, MAGIC_TWO_HANDED: асимметричное обёртывание тенью
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "one_with_shadows", true, false, false,
                0.30F, 2.50F, 1.00F, 0.50F,
                2.5F, 0.86F, 0.14F,
                VfxMotif.WARLOCK_SHADOW_WRAP, 0x4B3D80, 0x9C8CD8,
                ParticleTypes.SMOKE, ParticleTypes.PORTAL,
                new ArmSample(0.40F, -0.36F, -0.68F, -60.0F, 16.0F, -10.0F, 10.0F, 0.80F),
                new ArmSample(0.30F, -0.28F, -0.72F, -68.0F, 24.0F, -12.0F, 18.0F, 0.80F),
                new ArmSample(0.46F, -0.34F, -0.66F, -62.0F, 8.0F, -6.0F, 6.0F, 0.80F),
                new ArmSample(0.46F, -0.26F, -0.68F, -70.0F, 4.0F, -14.0F, 8.0F, 0.82F),
                new ArmSample(0.24F, -0.36F, -0.76F, -60.0F, 30.0F, 12.0F, 22.0F, 0.82F),
                new ArmSample(0.22F, -0.30F, -0.78F, -68.0F, 34.0F, 18.0F, 26.0F, 0.82F),
                new ArmSample(0.28F, -0.34F, -0.74F, -62.0F, 24.0F, 8.0F, 18.0F, 0.80F),
                new ArmSample(0.26F, -0.28F, -0.76F, -66.0F, 28.0F, 14.0F, 22.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.014F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));

        // 2. Туманный побег (misty_escape) — AGGRESSIVE, MAGIC_ONE_HANDED: резкий рывок тумана тыльной стороной
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "misty_escape", false, false, false,
                0.14F, 1.65F, 0.40F, 0.27F,
                6.6F, 0.52F, 1.46F,
                VfxMotif.WARLOCK_MISTY_ESCAPE, 0x68D8B8, 0xD8FFF5,
                ParticleTypes.CLOUD, ParticleTypes.PORTAL,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.30F, -0.72F, -68.0F, 20.0F, -10.0F, 14.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.22F, -0.34F, -0.60F, -54.0F, 34.0F, -22.0F, 24.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.52F, -0.24F, -0.84F, -84.0F, -8.0F, 22.0F, -10.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.54F, -0.26F, -0.82F, -82.0F, -10.0F, 24.0F, -12.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.013F, 0.014F, 3.2F, 3.4F, 0.0F, 0.0F, 0.003F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 3. Энтропийный оберег (entropic_ward) — AGGRESSIVE, MAGIC_ONE_HANDED: вывернутый искажающий скрут ладони
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "entropic_ward", false, false, false,
                0.15F, 1.60F, 0.40F, 0.28F,
                6.5F, 0.52F, 1.44F,
                VfxMotif.WARLOCK_ENTROPIC_WARD, 0x8A4BFF, 0xE0C2FF,
                ParticleTypes.PORTAL, ParticleTypes.WITCH,
                OFF_ANCHOR,
                new ArmSample(0.34F, -0.32F, -0.72F, -66.0F, 18.0F, -8.0F, 12.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.46F, -0.28F, -0.60F, -78.0F, 6.0F, -24.0F, -12.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.22F, -0.26F, -0.86F, -82.0F, 30.0F, 28.0F, 26.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.28F, -0.84F, -80.0F, 28.0F, 24.0F, 22.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.013F, 0.015F, 3.4F, 3.6F, 0.0F, 0.0F, 0.004F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 4. Адское возмездие (hellish_rebuke) — AGGRESSIVE, MAGIC_ONE_HANDED: ядовитый рваный обвиняющий выпад
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "hellish_rebuke", false, false, false,
                0.15F, 1.45F, 0.44F, 0.28F,
                6.8F, 0.50F, 1.52F,
                VfxMotif.WARLOCK_HELLISH_REBUKE, 0xFF4220, 0xFFC857,
                ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.72F, -68.0F, 18.0F, -10.0F, 12.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.42F, -0.36F, -0.56F, -52.0F, 22.0F, -20.0F, 16.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.20F, -0.26F, -0.92F, -86.0F, 16.0F, 14.0F, 26.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.22F, -0.28F, -0.94F, -88.0F, 18.0F, 16.0F, 28.0F, 0.84F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.015F, 0.016F, 4.2F, 4.4F, 0.0F, 0.0F, 0.006F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // ==================== РАСОВЫЕ И ОБЩИЕ УМЕНИЯ / РЕАКЦИИ (4) ====================

        // 5. Дыхание дракона (dragon_breath) — AGGRESSIVE, BREATH_STANCE: низкое обрамление, центр полностью открыт
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "dragon_breath", false, false, false,
                0.20F, 1.75F, 0.56F, 0.30F,
                5.8F, 0.56F, 1.38F,
                VfxMotif.RACIAL_DRAGON_BREATH, 0xFF7A28, 0xFFE07D,
                ParticleTypes.FLAME, ParticleTypes.SMOKE,
                new ArmSample(0.50F, -0.38F, -0.66F, -62.0F, 4.0F, 6.0F, 2.0F, 0.80F),
                new ArmSample(0.50F, -0.38F, -0.66F, -62.0F, 4.0F, 6.0F, 2.0F, 0.80F),
                new ArmSample(0.42F, -0.40F, -0.58F, -54.0F, 12.0F, -4.0F, 8.0F, 0.80F),
                new ArmSample(0.42F, -0.40F, -0.58F, -54.0F, 12.0F, -4.0F, 8.0F, 0.80F),
                new ArmSample(0.58F, -0.32F, -0.78F, -78.0F, -10.0F, 14.0F, -8.0F, 0.82F),
                new ArmSample(0.58F, -0.32F, -0.78F, -78.0F, -10.0F, 14.0F, -8.0F, 0.82F),
                new ArmSample(0.60F, -0.34F, -0.80F, -80.0F, -12.0F, 16.0F, -10.0F, 0.82F),
                new ArmSample(0.60F, -0.34F, -0.80F, -80.0F, -12.0F, 16.0F, -10.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.012F, 0.012F, 2.6F, 2.8F, 0.0F, 0.0F, 0.003F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.BREATH_STANCE
        ));

        // 6. Защита (protection) — AGGRESSIVE, MARTIAL_PHYSICAL_BARE, VfxMotif.NONE: физический перехват щитом без магии
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "protection", false, false, false,
                0.15F, 1.75F, 0.40F, 0.28F,
                6.4F, 0.56F, 1.38F,
                VfxMotif.NONE, 0x000000, 0x000000,
                ParticleTypes.CRIT, null,
                new ArmSample(0.36F, -0.34F, -0.68F, -64.0F, 18.0F, -12.0F, 8.0F, 0.82F),
                new ArmSample(0.34F, -0.32F, -0.70F, -66.0F, 20.0F, -10.0F, 10.0F, 0.82F),
                new ArmSample(0.30F, -0.38F, -0.60F, -56.0F, 26.0F, -18.0F, 14.0F, 0.82F),
                new ArmSample(0.28F, -0.36F, -0.62F, -58.0F, 28.0F, -16.0F, 16.0F, 0.82F),
                new ArmSample(0.24F, -0.26F, -0.84F, -82.0F, 30.0F, 18.0F, 18.0F, 0.84F),
                new ArmSample(0.22F, -0.28F, -0.82F, -80.0F, 32.0F, 20.0F, 20.0F, 0.84F),
                new ArmSample(0.26F, -0.28F, -0.82F, -80.0F, 28.0F, 16.0F, 16.0F, 0.82F),
                new ArmSample(0.24F, -0.30F, -0.80F, -78.0F, 30.0F, 18.0F, 18.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.012F, 2.4F, 2.6F, 0.0F, 0.0F, 0.0F,
                true, -14.0F, 0.09F, 14.0F,
                null, PresentationMode.MARTIAL_PHYSICAL_BARE
        ));

        // 7. Щит (shield) — AGGRESSIVE, MAGIC_ONE_HANDED: молниеносный кристальный барьер одной рукой
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "shield", false, false, false,
                0.14F, 1.70F, 0.38F, 0.26F,
                6.6F, 0.56F, 1.40F,
                VfxMotif.SHARED_SHIELD_BARRIER, 0x66C8FF, 0xE8F8FF,
                ParticleTypes.END_ROD, ParticleTypes.ENCHANT,
                OFF_ANCHOR,
                new ArmSample(0.32F, -0.32F, -0.72F, -68.0F, 18.0F, -8.0F, 16.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.28F, -0.36F, -0.58F, -56.0F, 26.0F, -16.0F, 22.0F, 0.82F),
                OFF_ANCHOR,
                new ArmSample(0.24F, -0.24F, -0.88F, -84.0F, 16.0F, 12.0F, 28.0F, 0.84F),
                OFF_ANCHOR,
                new ArmSample(0.26F, -0.26F, -0.86F, -82.0F, 14.0F, 10.0F, 24.0F, 0.82F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.009F, 0.011F, 2.0F, 2.2F, 0.0F, 0.0F, 0.0F,
                true, -10.0F, 0.07F, 12.0F,
                null, PresentationMode.MAGIC_ONE_HANDED
        ));

        // 8. Падение пёрышком (feather_fall) — CALM, MAGIC_TWO_HANDED: мягкое поддерживающее раскрытие ладоней
        FpClassAbilityProfile.register(new FpClassAbilityProfile(
                "feather_fall", true, false, false,
                0.24F, 2.40F, 0.90F, 0.48F,
                2.5F, 0.88F, 0.12F,
                VfxMotif.SHARED_FEATHER_FALL, 0xC4F0FF, 0xFFFFFF,
                ParticleTypes.CLOUD, ParticleTypes.END_ROD,
                new ArmSample(0.36F, -0.36F, -0.70F, -60.0F, 14.0F, -8.0F, 22.0F, 0.80F),
                new ArmSample(0.36F, -0.36F, -0.70F, -60.0F, 14.0F, -8.0F, 22.0F, 0.80F),
                new ArmSample(0.38F, -0.40F, -0.68F, -56.0F, 12.0F, -10.0F, 26.0F, 0.80F),
                new ArmSample(0.38F, -0.40F, -0.68F, -56.0F, 12.0F, -10.0F, 26.0F, 0.80F),
                new ArmSample(0.46F, -0.24F, -0.76F, -74.0F, 4.0F, 8.0F, 28.0F, 0.82F),
                new ArmSample(0.46F, -0.24F, -0.76F, -74.0F, 4.0F, 8.0F, 28.0F, 0.82F),
                new ArmSample(0.44F, -0.26F, -0.74F, -70.0F, 6.0F, 6.0F, 24.0F, 0.80F),
                new ArmSample(0.44F, -0.26F, -0.74F, -70.0F, 6.0F, 6.0F, 24.0F, 0.80F),
                ZERO_GRIP, ZERO_GRIP, ZERO_GRIP, ZERO_GRIP,
                0.011F, 0.016F, 2.2F, 2.6F, 0.0F, 0.0F, 0.0F,
                false, 0.0F, 0.0F, 0.0F,
                null, PresentationMode.MAGIC_TWO_HANDED
        ));
    }
}
