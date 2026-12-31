package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.Phase;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Переиспользуемый профиль анимаций от первого лица для классовых действий и бонусных действий
 * (стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°):
 * - Без разделения по типу предмета в руке (единая выразительная двуручная хореография 3D-рук).
 * - Поддерживает прикрепление реального боевого оружия для атак (attachMainWeapon = true)
 *   с независимым доворотом кисти (itemgrip).
 * - Поддерживает два темперамента: AGGRESSIVE (замах -> удар -> перелёт -> возврат)
 *   и CALM (плавная волна Sine/Cubic, без EXPO/Elastic).
 * - Все ArmSample хранятся в положительном полупространстве правой руки;
 *   FpArmRenderer автоматически зеркалит левую руку через sideSign.
 */
public final class FpClassAbilityProfile {

    public enum VfxMotif {
        RAGE_BURST,
        CLEAVE_ARC,
        FRENZY_CROSS,
        SAVAGE_CLAWS,
        DREAD_WAVE,
        EAGLE_WINGS,
        TOTEM_SPIRAL,
        LUNGE_PIERCE,
        SHOVE_WAVE,
        PRECISION_LINE,
        GOAD_SLASH,
        DISARM_HOOK,
        DISTRACT_FLICK,
        SWEEP_ARC,
        RALLY_BANNER,
        FEINT_CROSS,
        EVASIVE_RING,
        PARRY_CLASH,
        RIPOSTE_COUNTER,
        SECOND_WIND_BREATH,
        ACTION_SURGE_BURST,
        WEAPON_BOND_SEAL,
        WAR_MAGIC_SLASH,
        WILD_SHAPE_BLOOM,
        REVERT_MIST,
        LUNAR_MEND,
        TURN_UNDEAD_HALO,
        PRESERVE_LIFE_BLOOM,
        DAWN_SUNBURST,
        WARDING_FLARE_RING,
        STORM_REBUKE,
        WAR_PRIEST_CLEAVE,
        GUIDED_BEAM,
        WAR_BLESSING_CREST,
        TRICKSTER_VEIL,
        DUPLICITY_MIRROR,
        SHADOW_CLOAK_DRAPE,
        NATURE_CHARM_LEAVES,
        DAMPEN_ELEMENTS_WARD,
        LAY_ON_HANDS_WARMTH,
        SACRED_WEAPON_HALO,
        TURN_UNHOLY_CROSS,
        TURN_FAITHLESS_WREATH,
        ABJURE_ENEMY_BRAND,
        VOW_OF_ENMITY_MARK,
        NATURES_WRATH_VINES,
        DIVINE_SMITE_PILLAR
    }

    private static final float DEG2RAD = (float) (Math.PI / 180.0);
    private static final float RAD2DEG = (float) (180.0 / Math.PI);
    private static final Quaternionf Q_A = new Quaternionf();
    private static final Quaternionf Q_B = new Quaternionf();
    private static final Vector3f EULER_OUT = new Vector3f();

    private static final ArmSample ENTRY_LOW = new ArmSample(0.48F, -0.34F, -0.63F, -78.0F, 8.0F, -22.0F, -10.0F, 0.78F);
    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);

    private static final Map<String, FpClassAbilityProfile> REGISTRY = new HashMap<>();

    static {
        FpBarbarianAbilityProfiles.registerAll();
        FpFighterManeuverProfiles.registerAll();
        FpFighterAbilityProfiles.registerAll();
        FpClericDruidAbilityProfiles.registerAll();
        FpPaladinAbilityProfiles.registerAll();
    }

    public final String abilityId;
    public final boolean calmStyle;
    public final boolean attachMainWeapon;
    public final boolean holdLoopWhileActive;
    public final float prepStartDuration;
    public final float prepLoopDuration;
    public final float castDuration;
    public final float castApexTime;
    public final float springFreq;
    public final float springZeta;
    public final float springR;
    public final VfxMotif motif;
    public final int colorPrimaryRgb;
    public final int colorSecondaryRgb;
    public final ParticleOptions apexParticlePrimary;
    public final ParticleOptions apexParticleSecondary;

    public final ArmSample prepLeft;
    public final ArmSample prepRight;
    public final ArmSample windLeft;
    public final ArmSample windRight;
    public final ArmSample apexLeft;
    public final ArmSample apexRight;
    public final ArmSample overLeft;
    public final ArmSample overRight;

    public final GripSample prepGrip;
    public final GripSample windGrip;
    public final GripSample apexGrip;
    public final GripSample overGrip;

    public final float loopAmpX;
    public final float loopAmpY;
    public final float loopRollDeg;
    public final float loopPitchDeg;
    public final float loopGripPitchDeg;
    public final float loopGripRollDeg;
    public final float tremorAmp;

    // Параметры реакции на попадание (строго только руки/оружие/VFX, Camera Lock 0.0°!)
    public final boolean hitReactionEnabled;
    public final float hitRecoilPitchDeg;
    public final float hitRecoilZ;
    public final float hitGripSnapDeg;

    public FpClassAbilityProfile(
            String abilityId,
            boolean calmStyle,
            boolean attachMainWeapon,
            boolean holdLoopWhileActive,
            float prepStartDuration,
            float prepLoopDuration,
            float castDuration,
            float castApexTime,
            float springFreq,
            float springZeta,
            float springR,
            VfxMotif motif,
            int colorPrimaryRgb,
            int colorSecondaryRgb,
            ParticleOptions apexParticlePrimary,
            ParticleOptions apexParticleSecondary,
            ArmSample prepLeft, ArmSample prepRight,
            ArmSample windLeft, ArmSample windRight,
            ArmSample apexLeft, ArmSample apexRight,
            ArmSample overLeft, ArmSample overRight,
            GripSample prepGrip, GripSample windGrip,
            GripSample apexGrip, GripSample overGrip,
            float loopAmpX, float loopAmpY,
            float loopRollDeg, float loopPitchDeg,
            float loopGripPitchDeg, float loopGripRollDeg,
            float tremorAmp) {
        this(abilityId, calmStyle, attachMainWeapon, holdLoopWhileActive,
                prepStartDuration, prepLoopDuration, castDuration, castApexTime,
                springFreq, springZeta, springR, motif, colorPrimaryRgb, colorSecondaryRgb,
                apexParticlePrimary, apexParticleSecondary,
                prepLeft, prepRight, windLeft, windRight, apexLeft, apexRight, overLeft, overRight,
                prepGrip, windGrip, apexGrip, overGrip,
                loopAmpX, loopAmpY, loopRollDeg, loopPitchDeg,
                loopGripPitchDeg, loopGripRollDeg, tremorAmp,
                false, 0.0F, 0.0F, 0.0F);
    }

    public FpClassAbilityProfile(
            String abilityId,
            boolean calmStyle,
            boolean attachMainWeapon,
            boolean holdLoopWhileActive,
            float prepStartDuration,
            float prepLoopDuration,
            float castDuration,
            float castApexTime,
            float springFreq,
            float springZeta,
            float springR,
            VfxMotif motif,
            int colorPrimaryRgb,
            int colorSecondaryRgb,
            ParticleOptions apexParticlePrimary,
            ParticleOptions apexParticleSecondary,
            ArmSample prepLeft, ArmSample prepRight,
            ArmSample windLeft, ArmSample windRight,
            ArmSample apexLeft, ArmSample apexRight,
            ArmSample overLeft, ArmSample overRight,
            GripSample prepGrip, GripSample windGrip,
            GripSample apexGrip, GripSample overGrip,
            float loopAmpX, float loopAmpY,
            float loopRollDeg, float loopPitchDeg,
            float loopGripPitchDeg, float loopGripRollDeg,
            float tremorAmp,
            boolean hitReactionEnabled,
            float hitRecoilPitchDeg,
            float hitRecoilZ,
            float hitGripSnapDeg) {
        this.abilityId = abilityId;
        this.calmStyle = calmStyle;
        this.attachMainWeapon = attachMainWeapon;
        this.holdLoopWhileActive = holdLoopWhileActive;
        this.prepStartDuration = prepStartDuration;
        this.prepLoopDuration = prepLoopDuration;
        this.castDuration = castDuration;
        this.castApexTime = castApexTime;
        this.springFreq = springFreq;
        this.springZeta = springZeta;
        this.springR = springR;
        this.motif = motif;
        this.colorPrimaryRgb = colorPrimaryRgb;
        this.colorSecondaryRgb = colorSecondaryRgb;
        this.apexParticlePrimary = apexParticlePrimary;
        this.apexParticleSecondary = apexParticleSecondary;
        this.prepLeft = prepLeft;
        this.prepRight = prepRight;
        this.windLeft = windLeft;
        this.windRight = windRight;
        this.apexLeft = apexLeft;
        this.apexRight = apexRight;
        this.overLeft = overLeft;
        this.overRight = overRight;
        this.prepGrip = prepGrip;
        this.windGrip = windGrip;
        this.apexGrip = apexGrip;
        this.overGrip = overGrip;
        this.loopAmpX = loopAmpX;
        this.loopAmpY = loopAmpY;
        this.loopRollDeg = loopRollDeg;
        this.loopPitchDeg = loopPitchDeg;
        this.loopGripPitchDeg = loopGripPitchDeg;
        this.loopGripRollDeg = loopGripRollDeg;
        this.tremorAmp = tremorAmp;
        this.hitReactionEnabled = hitReactionEnabled;
        this.hitRecoilPitchDeg = hitRecoilPitchDeg;
        this.hitRecoilZ = hitRecoilZ;
        this.hitGripSnapDeg = hitGripSnapDeg;
    }

    public static void register(FpClassAbilityProfile profile) {
        if (profile != null && profile.abilityId != null && !profile.abilityId.isEmpty()) {
            REGISTRY.put(profile.abilityId, profile);
        }
    }

    private static String normalizeId(String abilityId) {
        if (abilityId != null && abilityId.startsWith("wild_shape_")) {
            return "wild_shape";
        }
        return abilityId;
    }

    public static FpClassAbilityProfile get(String abilityId) {
        String key = normalizeId(abilityId);
        return (key != null) ? REGISTRY.get(key) : null;
    }

    public static boolean hasProfile(String abilityId) {
        String key = normalizeId(abilityId);
        return key != null && REGISTRY.containsKey(key);
    }

    public void samplePrepStart(float tNorm, ArmSample outLeft, ArmSample outRight, GripSample outGrip) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        float u = calmStyle ? FpEasing.EASE_IN_OUT_SINE.eval(t) : FpEasing.EASE_OUT_BACK.eval(t);
        FpSpellSchoolProfile.slerpSample(ENTRY_LOW, prepLeft, u, outLeft);
        FpSpellSchoolProfile.slerpSample(ENTRY_LOW, prepRight, u, outRight);
        slerpGrip(ZERO_GRIP, prepGrip, u, outGrip);
    }

    public void samplePrepLoop(float loopTime, float cycleAmp, float cycleRollDeg, float noise,
                               float pitchTiltRad, ArmSample outLeft, ArmSample outRight, GripSample outGrip) {
        float w = Mth.TWO_PI / Math.max(0.25F, prepLoopDuration);
        // Полиритмия (1.00 / 1.37 / 0.73 / 1.618) против «эффекта GIF»
        float p1 = Mth.sin(loopTime * w);
        float p2 = Mth.sin(loopTime * w * 1.37F + 0.55F);
        float p3 = Mth.cos(loopTime * w * 0.73F + 1.15F);
        float p4 = Mth.sin(loopTime * w * 1.618F + 2.05F);
        float tremor = (tremorAmp > 0.0F)
                ? tremorAmp * (0.6F * Mth.sin(loopTime * 34.0F) + 0.4F * Mth.sin(loopTime * 47.0F))
                : 0.0F;

        float amp = Mth.clamp(cycleAmp, 0.80F, 1.25F);
        float pitchBias = Mth.clamp(pitchTiltRad * 4.5F, -6.0F, 6.0F);

        outLeft.copyFrom(prepLeft);
        outLeft.x += (p2 * loopAmpX * 0.85F + noise * 0.008F) * amp + tremor * 0.5F;
        outLeft.y += (p1 * loopAmpY + noise * 0.010F) * amp + tremor * 0.4F;
        outLeft.pitch += (p3 * loopPitchDeg + noise * 1.8F) * amp + pitchBias;
        outLeft.roll += (p4 * loopRollDeg * 0.9F + cycleRollDeg) * amp;

        outRight.copyFrom(prepRight);
        outRight.x += (p3 * loopAmpX + noise * 0.008F) * amp - tremor * 0.5F;
        outRight.y += (p2 * loopAmpY + noise * 0.010F) * amp + tremor * 0.4F;
        outRight.pitch += (p1 * loopPitchDeg + noise * 1.8F) * amp + pitchBias;
        outRight.roll += (p3 * loopRollDeg - cycleRollDeg) * amp;

        outGrip.copyFrom(prepGrip);
        outGrip.rx += (p4 * loopGripPitchDeg + noise * 1.4F) * amp + pitchBias * 0.6F;
        outGrip.rz += (p2 * loopGripRollDeg - cycleRollDeg * 0.8F) * amp;
    }

    public void sampleCast(float tNorm, ArmSample outLeft, ArmSample outRight, GripSample outGrip) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        if (calmStyle) {
            if (t < 0.25F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval(t / 0.25F);
                FpSpellSchoolProfile.slerpSample(prepLeft, windLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(prepRight, windRight, u, outRight);
                slerpGrip(prepGrip, windGrip, u, outGrip);
            } else if (t < 0.50F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.25F) / 0.25F);
                FpSpellSchoolProfile.slerpSample(windLeft, apexLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(windRight, apexRight, u, outRight);
                slerpGrip(windGrip, apexGrip, u, outGrip);
            } else if (t < 0.75F) {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.25F);
                FpSpellSchoolProfile.slerpSample(apexLeft, overLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(apexRight, overRight, u, outRight);
                slerpGrip(apexGrip, overGrip, u, outGrip);
            } else {
                float u = FpEasing.EASE_IN_OUT_SINE.eval((t - 0.75F) / 0.25F);
                FpSpellSchoolProfile.slerpSample(overLeft, prepLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(overRight, prepRight, u, outRight);
                slerpGrip(overGrip, prepGrip, u, outGrip);
            }
        } else {
            if (t < 0.21F) {
                float u = FpEasing.EASE_IN_BACK.eval(t / 0.21F);
                FpSpellSchoolProfile.slerpSample(prepLeft, windLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(prepRight, windRight, u, outRight);
                slerpGrip(prepGrip, windGrip, u, outGrip);
            } else if (t < 0.35F) {
                float u = FpEasing.EASE_OUT_EXPO.eval((t - 0.21F) / 0.14F);
                FpSpellSchoolProfile.slerpSample(windLeft, apexLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(windRight, apexRight, u, outRight);
                slerpGrip(windGrip, apexGrip, u, outGrip);
            } else if (t < 0.50F) {
                float u = FpEasing.HOLD_APEX.eval((t - 0.35F) / 0.15F);
                FpSpellSchoolProfile.slerpSample(apexLeft, overLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(apexRight, overRight, u, outRight);
                slerpGrip(apexGrip, overGrip, u, outGrip);
            } else {
                float u = FpEasing.EASE_IN_OUT_CUBIC.eval((t - 0.50F) / 0.50F);
                FpSpellSchoolProfile.slerpSample(overLeft, prepLeft, u, outLeft);
                FpSpellSchoolProfile.slerpSample(overRight, prepRight, u, outRight);
                slerpGrip(overGrip, prepGrip, u, outGrip);
            }
        }
    }

    public float sampleVfxIntensity(Phase phase, float tNorm, boolean activeHold) {
        float t = Mth.clamp(tNorm, 0.0F, 1.0F);
        float holdBoost = activeHold ? 1.38F : 1.0F;
        return switch (phase) {
            case IDLE -> 0.0F;
            case PREP_START -> (calmStyle ? FpEasing.EASE_IN_OUT_SINE.eval(t) : FpEasing.EASE_OUT_EXPO.eval(t)) * 0.72F;
            case PREP_LOOP -> (0.58F + 0.14F * Mth.sin(t * Mth.TWO_PI)) * holdBoost;
            case CAST -> {
                if (calmStyle) {
                    if (t < 0.50F) {
                        yield Mth.lerp(FpEasing.EASE_IN_OUT_SINE.eval(t / 0.50F), 0.70F, 1.40F);
                    }
                    yield Mth.lerp(FpEasing.EASE_IN_OUT_SINE.eval((t - 0.50F) / 0.50F), 1.40F, 0.65F);
                }
                if (t < 0.21F) {
                    yield Mth.lerp(t / 0.21F, 0.65F, 1.05F);
                } else if (t < 0.36F) {
                    yield Mth.lerp(FpEasing.EASE_OUT_EXPO.eval((t - 0.21F) / 0.15F), 1.05F, 1.85F);
                } else {
                    yield Mth.lerp(FpEasing.EASE_OUT_CUBIC.eval((t - 0.36F) / 0.64F), 1.85F, 0.65F);
                }
            }
            case PREP_END -> (1.0F - FpEasing.EASE_IN_OUT_SINE.eval(t)) * 0.65F;
        };
    }

    public static void slerpGrip(GripSample a, GripSample b, float tRaw, GripSample out) {
        float tc = Mth.clamp(tRaw, 0.0F, 1.0F);
        Q_A.identity().rotationYXZ(a.ry * DEG2RAD, a.rx * DEG2RAD, a.rz * DEG2RAD);
        Q_B.identity().rotationYXZ(b.ry * DEG2RAD, b.rx * DEG2RAD, b.rz * DEG2RAD);
        if (Q_A.dot(Q_B) < 0.0F) {
            Q_B.mul(-1.0F);
        }
        Q_A.slerp(Q_B, tc);
        Q_A.getEulerAnglesYXZ(EULER_OUT);
        out.ry = EULER_OUT.y * RAD2DEG;
        out.rx = EULER_OUT.x * RAD2DEG;
        out.rz = EULER_OUT.z * RAD2DEG;
    }
}
