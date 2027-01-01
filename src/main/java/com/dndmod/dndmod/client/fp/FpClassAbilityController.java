package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.ClientDeathSaveData;
import com.dndmod.dndmod.client.ClientMageHandController;
import com.dndmod.dndmod.client.ClientModEvents;
import com.dndmod.dndmod.client.fp.FpSpellLuteProfile.LuteFrame;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.Phase;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.SecondOrderSpring;
import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Random;

/**
 * Единый контроллер анимаций от первого лица для классовых действий и бонусных действий
 * (Варвар, затем Воин, Плут, Паладин и остальные классы).
 * Стандарт Punchy! 2.5+ / 2.6: видимые 3D-руки, SLE Start -> Loop -> End, startFromCurrent,
 * LoopVariation, строго Camera Lock 0.0° и без разделения по типу предмета/фокусировки.
 */
public final class FpClassAbilityController {

    private static final FpClassAbilityController INSTANCE = new FpClassAbilityController();

    public static FpClassAbilityController get() {
        return INSTANCE;
    }

    private static final float DEG2RAD = (float) (Math.PI / 180.0);
    private static final float BLEND_FROM_CURRENT_SEC = 0.070F;
    private static final float PREP_END_SEC = 0.22F;
    private static final float LUTE_PREP_END_SEC = FpSpellLuteProfile.HANDOFF_END_DURATION;
    private static final ArmSample HIDDEN_LOW = new ArmSample(0.46F, -0.56F, -0.62F, -76.0F, 8.0F, -20.0F, -10.0F, 0.80F);
    private static final ArmSample HIDDEN_HANDHELD_LOW = new ArmSample(0.48F, -0.58F, -0.66F, -24.0F, -12.0F, -10.0F, -8.0F, 0.86F);
    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);
    private static final LuteFrame HIDDEN_LUTE_LOW = new LuteFrame(
            0.22F, -0.58F, -0.78F,
            -28.0F, 34.0F, -10.0F, FpSpellLuteProfile.IDLE_SCALE,
            -0.020F, -10.0F, -6.0F,
            0.020F, 0.095F, 0.025F,
            -6.0F, -4.0F, -8.0F, -6.0F
    );

    private final SecondOrderSpring blendSpring = new SecondOrderSpring(5.8F, 0.56F, 1.35F, 1.0F);
    private final SecondOrderSpring swayYawSpring = new SecondOrderSpring(3.0F, 0.82F, 0.18F, 0.0F);
    private final SecondOrderSpring swayPitchSpring = new SecondOrderSpring(3.0F, 0.82F, 0.18F, 0.0F);
    private final SecondOrderSpring landingYSpring = new SecondOrderSpring(3.2F, 0.80F, 0.15F, 0.0F);
    private final SecondOrderSpring landingPitchSpring = new SecondOrderSpring(3.2F, 0.80F, 0.15F, 0.0F);

    // Пружины и таймеры реакции на попадание (СТРОГО только руки/оружие/VFX, камера неподвижна 0.0°!)
    private final SecondOrderSpring hitRecoilPitchSpring = new SecondOrderSpring(8.5F, 0.58F, 1.15F, 0.0F);
    private final SecondOrderSpring hitRecoilZSpring = new SecondOrderSpring(9.0F, 0.62F, 1.00F, 0.0F);
    private final SecondOrderSpring hitGripRollSpring = new SecondOrderSpring(9.5F, 0.55F, 1.25F, 0.0F);
    private float hitstopTimer = 0.0F;
    private float hitFlashTimer = 0.0F;
    private boolean lastHitWasCrit = false;

    private final Random loopRng = new Random();
    private final SecondOrderSpring loopAmpSpring = new SecondOrderSpring(1.4F, 0.90F, 0.0F, 1.0F);
    private final SecondOrderSpring loopRollSpring = new SecondOrderSpring(1.4F, 0.90F, 0.0F, 0.0F);
    private float targetCycleAmp = 1.0F;
    private float targetCycleRollDeg = 0.0F;
    private float cycleSpeed = 1.0F;

    private Phase phase = Phase.IDLE;
    private FpClassAbilityProfile activeProfile = null;
    private float phaseTime = 0.0F;
    private float loopTime = 0.0F;
    // Монотонное время цикла PREP_LOOP (не обнуляется по модулю prepLoopDuration)
    private float continuousLoopTime = 0.0F;
    private float totalTime = 0.0F;
    private float blendElapsed = 1.0F;
    private boolean apexParticlesSpawned = false;

    private final ArmSample currentLeft = new ArmSample();
    private final ArmSample currentRight = new ArmSample();
    private final ArmSample blendStartLeft = new ArmSample();
    private final ArmSample blendStartRight = new ArmSample();
    private final ArmSample targetLeft = new ArmSample();
    private final ArmSample targetRight = new ArmSample();

    private final GripSample currentGrip = new GripSample();
    private final GripSample blendStartGrip = new GripSample();
    private final GripSample targetGrip = new GripSample();

    // Разрешённый режим презентации и занятости рук (R <-> L зеркалирование)
    private record ResolvedPresentation(
            FpClassAbilityProfile.PresentationMode mode,
            HumanoidArm primaryArm,
            boolean renderSecondaryArm,
            boolean renderAnyHands,
            ItemStack primaryStack) {
        static final ResolvedPresentation SKIP = new ResolvedPresentation(
                FpClassAbilityProfile.PresentationMode.MAGIC_TWO_HANDED,
                HumanoidArm.RIGHT, false, false, ItemStack.EMPTY);
    }

    private FpClassAbilityProfile.PresentationMode activeMode = FpClassAbilityProfile.PresentationMode.MAGIC_TWO_HANDED;
    private HumanoidArm activePrimaryArm = HumanoidArm.RIGHT;
    private boolean activeRenderSecondaryArm = true;
    private boolean activeRenderAnyHands = true;
    private ItemStack activePrimaryStack = ItemStack.EMPTY;
    private boolean luteReturnToIdleOnEnd = false;
    private final LuteFrame currentLute = new LuteFrame();
    private final LuteFrame blendStartLute = new LuteFrame();
    private final LuteFrame targetLute = new LuteFrame();
    private final Quaternionf luteRotScratch = new Quaternionf();
    private final Matrix4f matrixScratch = new Matrix4f();
    private final Vector3f vecA = new Vector3f();
    private final Vector3f vecB = new Vector3f();
    private final Vector3f vecC = new Vector3f();
    private final Vector3f vecD = new Vector3f();
    private final Vector3f vecE = new Vector3f();

    private boolean initialized = false;
    private boolean wasInWildShape = false;
    private float prevYaw = 0.0F;
    private float prevPitch = 0.0F;
    private boolean wasOnGround = true;
    private float lastVy = 0.0F;
    private float walkPhase = 0.0F;
    private float walkAmp = 0.0F;

    private FpClassAbilityController() {
    }

    public boolean isActive() {
        return phase != Phase.IDLE && activeProfile != null;
    }

    public void triggerAbility(Spell spell) {
        if (spell != null) {
            triggerAbility(spell.getId());
        }
    }

    public void triggerAbility(String abilityId) {
        LocalPlayer player = Minecraft.getInstance().player;
        // БАГФИКС: Анимация применения запускалась даже при нехватке ресурсов/КД/оружия/состояния.
        // ПРИЧИНА: Отсутствовала единая клиентская проверка FpAbilityPreconditionChecker перед запуском CAST.
        if (!FpAbilityPreconditionChecker.canTriggerClassAbility(player, abilityId)) {
            return;
        }
        FpClassAbilityProfile profile = FpClassAbilityProfile.get(abilityId);
        if (profile == null) {
            return;
        }
        startCastInternal(profile, player);
    }

    /**
     * Запускает анимацию уже подтверждённой сервером реакции/способности (например, через SyncLayoutCooldownsPacket)
     * без повторной проверки клиентского кулдауна, который мог уже обнулиться/выставиться этим же пакетом.
     */
    public void triggerServerConfirmedAbility(String abilityId) {
        FpClassAbilityProfile profile = FpClassAbilityProfile.get(abilityId);
        if (profile == null) {
            return;
        }
        startCastInternal(profile, Minecraft.getInstance().player);
    }

    private void startCastInternal(FpClassAbilityProfile profile, LocalPlayer player) {
        snapshotCurrentAsBlendStart(profile);
        activeProfile = profile;
        ItemStack selected = (player != null) ? player.getInventory().getSelected() : ItemStack.EMPTY;
        applyPresentation(resolvePresentation(player, profile, selected));
        phase = Phase.CAST;
        phaseTime = 0.0F;
        apexParticlesSpawned = false;
        blendElapsed = 0.0F;
        hitstopTimer = 0.0F;
        hitFlashTimer = 0.0F;
        lastHitWasCrit = false;
        blendSpring.reset(0.0F);
        configureSpringForProfile(profile);
    }

    /**
     * Запускает тактильную реакцию на попадание (микро-хитстоп руки, отдача кисти/оружия и стальные искры).
     * Строго БЕЗ тряски камеры (Camera Lock 0.0°)!
     */
    public void onAttackHitFeedback(boolean hit, boolean crit) {
        if (!hit || activeProfile == null || !activeProfile.hitReactionEnabled) {
            return;
        }
        if (phase != Phase.CAST || phaseTime > activeProfile.castDuration * 0.88F) {
            return;
        }
        float mult = crit ? 1.35F : 1.0F;
        hitstopTimer = crit ? 0.055F : 0.036F;
        hitFlashTimer = crit ? 0.24F : 0.17F;
        lastHitWasCrit = crit;
        hitRecoilPitchSpring.addImpulse(activeProfile.hitRecoilPitchDeg * mult);
        hitRecoilZSpring.addImpulse(activeProfile.hitRecoilZ * mult);
        hitGripRollSpring.addImpulse(activeProfile.hitGripSnapDeg * mult);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            FpClassAbilityVfxRenderer.spawnHitImpactParticles(player, activeProfile, crit);
        }
    }

    public void updateFrame(LocalPlayer player, float dt) {
        if (player == null || dt <= 0.0F) {
            return;
        }
        dt = Math.min(dt, 0.05F);
        totalTime += dt;

        // Чтение поворота мыши только для инерции рук — саму камеру НЕ трогаем (Camera Lock 0.0°)!
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        if (!initialized) {
            initialized = true;
            prevYaw = yaw;
            prevPitch = pitch;
            wasOnGround = player.onGround();
            lastVy = (float) player.getDeltaMovement().y;
            currentLeft.copyFrom(HIDDEN_LOW);
            currentRight.copyFrom(HIDDEN_LOW);
            currentGrip.copyFrom(ZERO_GRIP);
            currentLute.copyFrom(HIDDEN_LUTE_LOW);
        }
        float dYaw = Mth.wrapDegrees(yaw - prevYaw);
        float dPitch = pitch - prevPitch;
        prevYaw = yaw;
        prevPitch = pitch;
        swayYawSpring.addImpulse(Mth.clamp(-dYaw * 0.20F, -10.0F, 10.0F));
        swayPitchSpring.addImpulse(Mth.clamp(-dPitch * 0.16F, -8.0F, 8.0F));
        swayYawSpring.update(dt, 0.0F);
        swayPitchSpring.update(dt, 0.0F);

        Vec3 vel = player.getDeltaMovement();
        float horizSpeed = (float) Math.hypot(vel.x, vel.z);
        boolean moving = player.onGround() && horizSpeed > 0.025F;
        float targetWalkAmp = moving ? Mth.clamp(horizSpeed * 4.5F, 0.0F, 1.0F) : 0.0F;
        walkAmp += (targetWalkAmp - walkAmp) * Math.min(1.0F, dt * 8.0F);
        if (moving) {
            walkPhase += dt * (player.isSprinting() ? 10.5F : 7.8F);
        }
        boolean onGround = player.onGround();
        if (onGround && !wasOnGround && lastVy < -0.18F) {
            float impact = Mth.clamp(-lastVy * 1.4F, 0.0F, 1.0F);
            landingYSpring.addImpulse(-0.14F * impact);
            landingPitchSpring.addImpulse(-16.0F * impact);
        }
        wasOnGround = onGround;
        lastVy = (float) vel.y;
        landingYSpring.update(dt, 0.0F);
        landingPitchSpring.update(dt, 0.0F);
        hitRecoilPitchSpring.update(dt, 0.0F);
        hitRecoilZSpring.update(dt, 0.0F);
        hitGripRollSpring.update(dt, 0.0F);
        hitFlashTimer = Math.max(0.0F, hitFlashTimer - dt);

        boolean inWildShape = !player.getPersistentData().getString("ActiveWildShape").isEmpty();
        if (wasInWildShape && !inWildShape) {
            wasInWildShape = false;
            if (isBlockedByOtherMode(player)) {
                clearActive();
                return;
            }
            triggerServerConfirmedAbility("revert_form");
        } else {
            wasInWildShape = inWildShape;
        }

        if (isBlockedByOtherMode(player)) {
            if (phase != Phase.IDLE) {
                clearActive();
            }
            return;
        }

        ItemStack selectedHotbar = player.getInventory().getSelected();
        String heldAbilityId = resolveHeldAbilityId(selectedHotbar);
        // БАГФИКС: Анимация подготовки запускалась при невыполненных условиях активации.
        // ПРИЧИНА: Проверялось только наличие профиля, без проверки ресурсов, КД, оружия и состояния.
        FpClassAbilityProfile heldProfile = (heldAbilityId != null
                && FpAbilityPreconditionChecker.canPrepareClassAbility(player, heldAbilityId))
                ? FpClassAbilityProfile.get(heldAbilityId)
                : null;
        if (heldProfile != null && resolvePresentation(player, heldProfile, selectedHotbar) == ResolvedPresentation.SKIP) {
            heldProfile = null;
        }

        if (phase == Phase.CAST && activeProfile != null) {
            if (hitstopTimer > 0.0F) {
                hitstopTimer = Math.max(0.0F, hitstopTimer - dt);
                phaseTime += dt * 0.12F;
            } else {
                phaseTime += dt;
            }
            float tNorm = Mth.clamp(phaseTime / Math.max(0.05F, activeProfile.castDuration), 0.0F, 1.0F);
            if (!apexParticlesSpawned && tNorm >= activeProfile.castApexTime) {
                apexParticlesSpawned = true;
                FpClassAbilityVfxRenderer.spawnApexParticles(player, activeProfile);
            }
            if (phaseTime >= activeProfile.castDuration) {
                if (heldProfile == activeProfile) {
                    enterPrepLoop(activeProfile);
                } else if (heldProfile != null) {
                    enterPrepStart(heldProfile);
                } else {
                    enterPrepEnd();
                }
            }
        } else if (heldProfile != null) {
            if (phase == Phase.IDLE || phase == Phase.PREP_END || activeProfile != heldProfile) {
                enterPrepStart(heldProfile);
            } else if (phase == Phase.PREP_START) {
                phaseTime += dt;
                if (phaseTime >= activeProfile.prepStartDuration) {
                    enterPrepLoop(activeProfile);
                }
            } else if (phase == Phase.PREP_LOOP) {
                // БАГФИКС: Разрыв/перезапуск цикла PREP_LOOP на стыке оборотов у классовых способностей.
                // ПРИЧИНА: Некратные полиритмические частоты (1.37/0.73/1.618) и тремор (34/47) считались от
                // сбрасываемого по модулю loopTime. Накапливаем непрерывный continuousLoopTime без сброса.
                float step = dt * cycleSpeed;
                loopTime += step;
                continuousLoopTime += step;
                if (loopTime >= activeProfile.prepLoopDuration) {
                    loopTime -= activeProfile.prepLoopDuration;
                    rollNextLoopCycle(activeProfile);
                }
                phaseTime = loopTime;
            }
        } else {
            if (phase == Phase.PREP_START || phase == Phase.PREP_LOOP) {
                enterPrepEnd();
            } else if (phase == Phase.PREP_END) {
                phaseTime += dt;
                if (phaseTime >= getPrepEndDuration()) {
                    clearActive();
                    return;
                }
            }
        }

        if (phase == Phase.IDLE || activeProfile == null) {
            return;
        }

        // Динамически обновляем режим презентации и занятость рук (щит/посох/лютня/оружие)
        if (phase != Phase.PREP_END) {
            ResolvedPresentation pres = resolvePresentation(player, activeProfile, selectedHotbar);
            if (pres == ResolvedPresentation.SKIP && phase != Phase.CAST) {
                enterPrepEnd();
            } else if (pres != ResolvedPresentation.SKIP) {
                applyPresentation(pres);
            }
        }

        loopAmpSpring.update(dt, targetCycleAmp);
        loopRollSpring.update(dt, targetCycleRollDeg);
        blendElapsed += dt;
        blendSpring.update(dt, 1.0F);

        float pitchTiltRad = player.getXRot() * DEG2RAD;
        float noise = organicNoise(totalTime * (activeProfile.calmStyle ? 0.65F : 1.05F));

        boolean usingLute = activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_LUTE
                && activeProfile.luteConfig != null
                && !activePrimaryStack.isEmpty();
        if (usingLute) {
            switch (phase) {
                case PREP_START -> activeProfile.luteConfig.samplePrepStart(
                        Mth.clamp(phaseTime / Math.max(0.05F, activeProfile.prepStartDuration), 0.0F, 1.0F),
                        activeProfile.calmStyle, targetLute);
                case PREP_LOOP -> activeProfile.luteConfig.samplePrepLoop(
                        continuousLoopTime, activeProfile.prepLoopDuration,
                        loopAmpSpring.value(), loopRollSpring.value(), noise, pitchTiltRad, targetLute);
                case CAST -> activeProfile.luteConfig.sampleCast(
                        Mth.clamp(phaseTime / Math.max(0.05F, activeProfile.castDuration), 0.0F, 1.0F),
                        activeProfile.calmStyle, targetLute);
                case PREP_END -> {
                    float u = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp(phaseTime / getPrepEndDuration(), 0.0F, 1.0F));
                    FpSpellLuteProfile.lerpFrame(blendStartLute, HIDDEN_LUTE_LOW, u, targetLute);
                }
                default -> { }
            }
            // БАГФИКС: Двойное сглаживание PREP_END и перелёт (overshoot) пружины при входе в PREP_LOOP.
            // ПРИЧИНА: PREP_END уже интерполирует от blendStartLute к HIDDEN_LUTE_LOW, а затем повторно
            // смешивался с blendStartLute через blendSpring; для PREP_LOOP нужен монотонный EASE_OUT_CUBIC.
            if (phase == Phase.PREP_END) {
                currentLute.copyFrom(targetLute);
            } else if (blendElapsed < BLEND_FROM_CURRENT_SEC) {
                float blendU = (phase == Phase.PREP_LOOP)
                        ? FpEasing.EASE_OUT_CUBIC.eval(blendElapsed / BLEND_FROM_CURRENT_SEC)
                        : Mth.clamp(blendSpring.value(), 0.0F, 1.25F);
                FpSpellLuteProfile.lerpFrame(blendStartLute, targetLute, blendU, currentLute);
            } else {
                currentLute.copyFrom(targetLute);
            }
            return;
        }

        switch (phase) {
            case PREP_START -> activeProfile.samplePrepStart(
                    Mth.clamp(phaseTime / Math.max(0.05F, activeProfile.prepStartDuration), 0.0F, 1.0F),
                    targetLeft, targetRight, targetGrip);
            case PREP_LOOP -> activeProfile.samplePrepLoop(
                    continuousLoopTime, loopAmpSpring.value(), loopRollSpring.value(), noise, pitchTiltRad,
                    targetLeft, targetRight, targetGrip);
            case CAST -> activeProfile.sampleCast(
                    Mth.clamp(phaseTime / Math.max(0.05F, activeProfile.castDuration), 0.0F, 1.0F),
                    targetLeft, targetRight, targetGrip);
            case PREP_END -> {
                float u = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp(phaseTime / PREP_END_SEC, 0.0F, 1.0F));
                FpSpellSchoolProfile.slerpSample(blendStartLeft, HIDDEN_LOW, u, targetLeft);
                FpSpellSchoolProfile.slerpSample(
                        blendStartRight,
                        activeProfile.usesHandheldPrimarySpace() ? HIDDEN_HANDHELD_LOW : HIDDEN_LOW,
                        u, targetRight);
                FpClassAbilityProfile.slerpGrip(blendStartGrip, ZERO_GRIP, u, targetGrip);
            }
            default -> { }
        }

        // БАГФИКС: Двойное сглаживание PREP_END и перелёт пружины при входе в PREP_LOOP.
        // ПРИЧИНА: target* в PREP_END уже идёт от blendStart*, повторный slerp с blendSpring давал рывок.
        if (phase == Phase.PREP_END) {
            currentLeft.copyFrom(targetLeft);
            currentRight.copyFrom(targetRight);
            currentGrip.copyFrom(targetGrip);
        } else if (blendElapsed < BLEND_FROM_CURRENT_SEC) {
            float blendU = (phase == Phase.PREP_LOOP)
                    ? FpEasing.EASE_OUT_CUBIC.eval(blendElapsed / BLEND_FROM_CURRENT_SEC)
                    : Mth.clamp(blendSpring.value(), 0.0F, 1.25F);
            FpSpellSchoolProfile.slerpSample(blendStartLeft, targetLeft, blendU, currentLeft);
            FpSpellSchoolProfile.slerpSample(blendStartRight, targetRight, blendU, currentRight);
            FpClassAbilityProfile.slerpGrip(blendStartGrip, targetGrip, blendU, currentGrip);
        } else {
            currentLeft.copyFrom(targetLeft);
            currentRight.copyFrom(targetRight);
            currentGrip.copyFrom(targetGrip);
        }
    }

    public boolean tryRenderHand(RenderHandEvent event, LocalPlayer player) {
        if (!isActive() || player == null || isBlockedByOtherMode(player)) {
            return false;
        }

        FpClassAbilityProfile profile = activeProfile;
        float tNorm = switch (phase) {
            case PREP_START -> Mth.clamp(phaseTime / Math.max(0.05F, profile.prepStartDuration), 0.0F, 1.0F);
            case PREP_LOOP -> Mth.clamp(loopTime / Math.max(0.05F, profile.prepLoopDuration), 0.0F, 1.0F);
            case CAST -> Mth.clamp(phaseTime / Math.max(0.05F, profile.castDuration), 0.0F, 1.0F);
            case PREP_END -> Mth.clamp(phaseTime / getPrepEndDuration(), 0.0F, 1.0F);
            default -> 0.0F;
        };

        boolean activeHold = profile.holdLoopWhileActive && ClientModEvents.isPhantomEyesActive;
        float vfxIntensity = profile.sampleVfxIntensity(phase, tNorm, activeHold);
        float castSurge = 0.0F;
        if (phase == Phase.CAST) {
            if (tNorm < profile.castApexTime) {
                castSurge = FpEasing.EASE_OUT_EXPO.eval(tNorm / Math.max(0.05F, profile.castApexTime));
            } else {
                castSurge = 1.0F - FpEasing.EASE_OUT_CUBIC.eval((tNorm - profile.castApexTime) / Math.max(0.05F, 1.0F - profile.castApexTime));
            }
        }

        float procX = Mth.cos(walkPhase) * 0.015F * walkAmp;
        float procY = Math.abs(Mth.sin(walkPhase)) * 0.018F * walkAmp
                + Mth.sin(totalTime * 1.45F) * 0.005F
                + landingYSpring.value();
        float swayYaw = swayYawSpring.value();
        float swayPitch = swayPitchSpring.value() + landingPitchSpring.value();
        float hitPitch = hitRecoilPitchSpring.value();
        float hitZ = hitRecoilZSpring.value();
        float hitGripRoll = hitGripRollSpring.value();
        float hitFlash = Mth.clamp(hitFlashTimer / 0.18F, 0.0F, 1.35F);

        // БАГФИКС: Ранее tryRenderHand принудительно отменял ОБЕ руки, наклонял оружие на Axis.XP(62°)
        // и подменял реальное оружие предметами из других слотов хотбара.
        // ПРИЧИНА: Отсутствовали режимы PresentationMode и R <-> L зеркалирование по занятости рук.
        PoseStack ps = event.getPoseStack();

        // 1. Руки заняты ванильными предметами (например, BREATH_STANCE с двумя предметами) — рисуем только VFX
        if (!activeRenderAnyHands) {
            if (event.getHand() == InteractionHand.MAIN_HAND && profile.isVfxEnabled()) {
                ps.pushPose();
                FpClassAbilityVfxRenderer.render(
                        ps, event.getMultiBufferSource(), profile,
                        procX, -0.34F + procY, -0.70F, totalTime, vfxIntensity, castSurge, hitFlash, lastHitWasCrit
                );
                ps.popPose();
            }
            return false;
        }

        // 2. Двуручная анимация (лютня или обе видимые 3D-руки)
        if (activeRenderSecondaryArm) {
            event.setCanceled(true);
            if (event.getHand() != InteractionHand.MAIN_HAND) {
                return true;
            }
            ps.pushPose();
            if (activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_LUTE
                    && profile.luteConfig != null && !activePrimaryStack.isEmpty()) {
                renderLuteAbilityScene(
                        event, player, ps, profile,
                        procX, procY, swayYaw, swayPitch, vfxIntensity, castSurge, hitFlash, lastHitWasCrit
                );
            } else {
                renderHandsScene(
                        event, player, ps, profile, true,
                        procX, procY, swayYaw, swayPitch, hitPitch, hitZ, hitGripRoll,
                        vfxIntensity, castSurge, hitFlash, lastHitWasCrit
                );
            }
            ps.popPose();
            return true;
        }

        // 3. Одноручная анимация: занятая вторая рука остаётся нетронутой!
        InteractionHand primaryHand = (activePrimaryArm == player.getMainArm())
                ? InteractionHand.MAIN_HAND
                : InteractionHand.OFF_HAND;
        if (primaryHand == InteractionHand.MAIN_HAND) {
            if (event.getHand() != InteractionHand.MAIN_HAND) {
                return false;
            }
            event.setCanceled(true);
            ps.pushPose();
            renderHandsScene(
                    event, player, ps, profile, false,
                    procX, procY, swayYaw, swayPitch, hitPitch, hitZ, hitGripRoll,
                    vfxIntensity, castSurge, hitFlash, lastHitWasCrit
            );
            ps.popPose();
            return true;
        }

        if (!activePrimaryStack.isEmpty()) {
            if (event.getHand() != InteractionHand.OFF_HAND) {
                return false;
            }
            event.setCanceled(true);
            ps.pushPose();
            renderHandsScene(
                    event, player, ps, profile, false,
                    procX, procY, swayYaw, swayPitch, hitPitch, hitZ, hitGripRoll,
                    vfxIntensity, castSurge, hitFlash, lastHitWasCrit
            );
            ps.popPose();
            return true;
        }

        // Пустая OFF_HAND не получает RenderHandEvent в ванили: рисуем её в проходе MAIN_HAND без отмены события
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            ps.pushPose();
            renderHandsScene(
                    event, player, ps, profile, false,
                    procX, procY, swayYaw, swayPitch, hitPitch, hitZ, hitGripRoll,
                    vfxIntensity, castSurge, hitFlash, lastHitWasCrit
            );
            ps.popPose();
        }
        return false;
    }

    private void renderHandsScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpClassAbilityProfile profile, boolean withSecondaryArm,
            float procX, float procY, float swayYaw, float swayPitch,
            float hitPitch, float hitZ, float hitGripRoll,
            float vfxIntensity, float castSurge, float hitFlash, boolean hitCrit) {
        float primarySide = (activePrimaryArm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        boolean holdsItem = !activePrimaryStack.isEmpty() && (
                activeMode == FpClassAbilityProfile.PresentationMode.MARTIAL_WEAPON_MAIN
                        || activeMode == FpClassAbilityProfile.PresentationMode.MARTIAL_RANGED_BOW
                        || activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_WEAPON_CHANNEL
                        || activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_STAFF_FOCUS
        );

        // БАГФИКС: Оружие в renderHeldItemWithArm уже получает DEFAULT_PITCH_DEG (-66°) внутри renderHandheldArm.
        // ПРИЧИНА: Без поправки пространства профили в bare-space при адаптации к оружию/посоху клевали вниз на -120°,
        // а оружейные профили без предмета задирались вверх. Конвертируем pitch только при смене пространства.
        float spacePitchOffset = 0.0F;
        if (holdsItem && !profile.usesHandheldPrimarySpace()) {
            spacePitchOffset = 66.0F;
        } else if (!holdsItem && profile.usesHandheldPrimarySpace()) {
            spacePitchOffset = -66.0F;
        }

        float px = currentRight.x + primarySide * procX;
        float py = currentRight.y + procY;
        float pz = currentRight.z + hitZ;
        float pPitch = currentRight.pitch + swayPitch + hitPitch + spacePitchOffset;
        float pYaw = currentRight.yaw + primarySide * swayYaw;
        float pRoll = currentRight.roll;
        float gRx = currentGrip.rx + hitPitch * 0.55F;
        float gRy = currentGrip.ry;
        float gRz = currentGrip.rz + hitGripRoll;

        if (holdsItem) {
            FpArmRenderer.renderHeldItemWithArm(
                    ps, event.getMultiBufferSource(), event.getPackedLight(),
                    player, activePrimaryArm, activePrimaryStack,
                    px, py, pz, pPitch, pYaw, pRoll, currentRight.pronation,
                    gRx, gRy, gRz
            );
        } else {
            FpArmRenderer.renderArm(
                    ps, event.getMultiBufferSource(), event.getPackedLight(),
                    player, activePrimaryArm,
                    px, py, pz, pPitch, pYaw, pRoll, currentRight.pronation, currentRight.scale
            );
        }

        if (withSecondaryArm) {
            HumanoidArm secondaryArm = activePrimaryArm.getOpposite();
            FpArmRenderer.renderArm(
                    ps, event.getMultiBufferSource(), event.getPackedLight(),
                    player, secondaryArm,
                    currentLeft.x - primarySide * procX, currentLeft.y + procY, currentLeft.z + hitZ * 0.35F,
                    currentLeft.pitch + swayPitch + hitPitch * 0.45F, currentLeft.yaw - primarySide * swayYaw,
                    currentLeft.roll, currentLeft.pronation, currentLeft.scale
            );
        }

        if (!profile.isVfxEnabled()) {
            return;
        }

        float vfxX;
        float vfxY;
        float vfxZ;
        if (holdsItem && (activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_STAFF_FOCUS
                || activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_WEAPON_CHANNEL
                || activeMode == FpClassAbilityProfile.PresentationMode.MARTIAL_RANGED_BOW)) {
            if (activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_STAFF_FOCUS) {
                FpSpellStaffProfile.writeTipOffsetLocal(activePrimaryStack, vecA);
            } else if (activeMode == FpClassAbilityProfile.PresentationMode.MARTIAL_RANGED_BOW) {
                vecA.set(0.02F, 0.08F, -0.28F);
            } else {
                vecA.set(0.07F, 0.28F, -0.24F);
            }
            FpArmRenderer.computeHeldTipPosition(
                    matrixScratch, activePrimaryArm,
                    px, py, pz, pPitch, pYaw, pRoll, gRx, gRy, gRz,
                    vecA.x, vecA.y, vecA.z, vecB
            );
            vfxX = vecB.x;
            vfxY = vecB.y;
            vfxZ = vecB.z;
        } else if (activeMode == FpClassAbilityProfile.PresentationMode.BREATH_STANCE) {
            vfxX = procX;
            vfxY = -0.34F + procY;
            vfxZ = -0.70F;
        } else if (!withSecondaryArm) {
            vfxX = primarySide * (px - 0.06F);
            vfxY = py + 0.05F;
            vfxZ = pz - 0.08F;
        } else if (profile.motif == FpClassAbilityProfile.VfxMotif.EAGLE_WINGS) {
            vfxX = procX;
            vfxY = ((currentLeft.y + currentRight.y) * 0.5F) + procY + 0.05F;
            vfxZ = ((currentLeft.z + currentRight.z) * 0.5F) - 0.08F;
        } else {
            vfxX = primarySide * ((-currentLeft.x + currentRight.x) * 0.5F) + procX;
            vfxY = ((currentLeft.y + currentRight.y) * 0.5F) + procY + 0.05F;
            vfxZ = ((currentLeft.z + currentRight.z) * 0.5F) - 0.08F;
        }

        FpClassAbilityVfxRenderer.render(
                ps, event.getMultiBufferSource(), profile,
                vfxX, vfxY, vfxZ, totalTime, vfxIntensity, castSurge, hitFlash, hitCrit
        );
    }

    private void renderLuteAbilityScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpClassAbilityProfile profile,
            float procX, float procY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge, float hitFlash, boolean hitCrit) {
        // БАГФИКС: При отмене подготовки действия барда с лютней (например, Вдохновения барда)
        // инструмент раньше просто опускался в HIDDEN_LUTE_LOW с приклеенными к струнам руками и прыгал в IDLE.
        // ПРИЧИНА: Отсутствовал переход перекладывания грифа из рук в руки в фазе PREP_END.
        if (phase == Phase.PREP_END) {
            float u = Mth.clamp(phaseTime / getPrepEndDuration(), 0.0F, 1.0F);
            float equipDrop = event.getEquipProgress() * -0.42F;
            FpSpellLuteProfile.renderLuteNeckHandoffFromFrame(
                    ps, event.getMultiBufferSource(), event.getPackedLight(),
                    player, activePrimaryStack, activePrimaryArm,
                    blendStartLute, swayYaw, swayPitch,
                    u, luteReturnToIdleOnEnd,
                    procX, procY, swayPitch * 0.45F, 0.0F, equipDrop, vecA
            );
            float fade = 1.0F - u;
            if (profile.isVfxEnabled() && vfxIntensity * fade > 0.01F) {
                FpClassAbilityVfxRenderer.render(
                        ps, event.getMultiBufferSource(), profile,
                        vecA.x, vecA.y, vecA.z, totalTime, vfxIntensity * fade, castSurge, hitFlash, hitCrit
                );
            }
            return;
        }

        // Лёгкий демпфированный сдвиг (0.20F), чтобы лютня оставалась собранной в руках во время игры
        float ox = currentLute.originX + procX * 0.20F;
        float oy = currentLute.originY + procY * 0.20F;
        float oz = currentLute.originZ;
        float scale = currentLute.scale;

        luteRotScratch.identity()
                .rotateY((currentLute.bodyYawDeg + swayYaw * 0.18F) * DEG2RAD)
                .rotateZ(currentLute.bodyRollDeg * DEG2RAD)
                .rotateX((currentLute.bodyPitchDeg + swayPitch * 0.18F) * DEG2RAD)
                .rotateY(180.0F * DEG2RAD);

        ps.pushPose();
        ps.translate(ox, oy, oz);
        ps.mulPose(luteRotScratch);
        ps.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                player, activePrimaryStack, ItemDisplayContext.NONE, false,
                ps, event.getMultiBufferSource(), player.level(),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY,
                player.getId()
        );
        ps.popPose();

        // Якоря на самой модели lute_3d.json — обе 3D-руки жёстко привязаны к инструменту
        matrixScratch.identity().translation(ox, oy, oz).rotate(luteRotScratch).scale(scale);
        Vector3f neckCam = matrixScratch.transformPosition(vecA.set(FpSpellLuteProfile.NECK_GRIP_LOCAL));
        Vector3f stringsCam = matrixScratch.transformPosition(vecB.set(FpSpellLuteProfile.STRINGS_LOCAL));
        Vector3f stringsNorm = luteRotScratch.transform(vecC.set(0.0F, 0.0F, 1.0F)).normalize();
        Vector3f acrossStrings = luteRotScratch.transform(vecD.set(1.0F, 0.0F, 0.0F)).normalize();
        Vector3f alongNeckDir = luteRotScratch.transform(vecE.set(0.0F, 1.0F, 0.0F)).normalize();

        float leftX = neckCam.x + alongNeckDir.x * currentLute.leftFretShift;
        float leftY = neckCam.y + alongNeckDir.y * currentLute.leftFretShift;
        float leftZ = neckCam.z + alongNeckDir.z * currentLute.leftFretShift;
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(), player,
                HumanoidArm.LEFT, -leftX, leftY, leftZ,
                -52.0F + currentLute.leftPitchOff, 28.0F,
                -10.0F + currentLute.leftRollOff, -35.0F, 0.80F
        );

        float strumX = stringsCam.x + currentLute.depth * stringsNorm.x + currentLute.across * acrossStrings.x + currentLute.alongNeck * alongNeckDir.x + 0.03F;
        float strumY = stringsCam.y + currentLute.depth * stringsNorm.y + currentLute.across * acrossStrings.y + currentLute.alongNeck * alongNeckDir.y + 0.015F + Math.abs(currentLute.across) * 0.14F;
        float strumZ = stringsCam.z + currentLute.depth * stringsNorm.z + currentLute.across * acrossStrings.z + currentLute.alongNeck * alongNeckDir.z;
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(), player,
                HumanoidArm.RIGHT, strumX, strumY, strumZ,
                -58.0F + currentLute.pitchOff, 36.0F + currentLute.yawOff,
                16.0F + currentLute.rollOff, 20.0F + currentLute.pronOff, 0.80F
        );

        float vfxX = stringsCam.x + stringsNorm.x * 0.14F;
        float vfxY = stringsCam.y + stringsNorm.y * 0.14F;
        float vfxZ = stringsCam.z + stringsNorm.z * 0.14F;
        if (profile.isVfxEnabled()) {
            FpClassAbilityVfxRenderer.render(
                    ps, event.getMultiBufferSource(), profile,
                    vfxX, vfxY, vfxZ, totalTime, vfxIntensity, castSurge, hitFlash, hitCrit
            );
        }
    }

    private void applyPresentation(ResolvedPresentation pres) {
        activeMode = pres.mode;
        activePrimaryArm = pres.primaryArm;
        activeRenderSecondaryArm = pres.renderSecondaryArm;
        activeRenderAnyHands = pres.renderAnyHands;
        activePrimaryStack = pres.primaryStack.isEmpty() ? ItemStack.EMPTY : pres.primaryStack.copy();
    }

    private static boolean isAbilityTokenItem(ItemStack s) {
        return s != null && (s.is(ModItems.CLASS_ABILITY.get())
                || s.is(ModItems.BATTLE_MANEUVER.get())
                || s.is(ModItems.SPELL_SCROLL.get()));
    }

    private static ResolvedPresentation resolvePresentation(
            LocalPlayer player, FpClassAbilityProfile profile, ItemStack selectedHotbar) {
        if (player == null || profile == null) {
            return ResolvedPresentation.SKIP;
        }
        int activeLayout = HotbarLayoutManager.getActiveLayout(player);
        ItemStack physicalMain = (activeLayout != 0)
                ? player.getMainHandItem()
                : (isAbilityTokenItem(selectedHotbar) ? ItemStack.EMPTY : selectedHotbar);
        ItemStack physicalOff = player.getOffhandItem();

        HumanoidArm mainArm = player.getMainArm();
        HumanoidArm offArm = mainArm.getOpposite();
        boolean mainEmpty = physicalMain.isEmpty();
        boolean offEmpty = physicalOff.isEmpty();

        return switch (profile.presentationMode) {
            case MARTIAL_WEAPON_MAIN -> {
                if (FpAbilityPreconditionChecker.isRealCombatWeapon(physicalMain)) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_WEAPON_MAIN, mainArm, offEmpty, true, physicalMain);
                }
                if (FpAbilityPreconditionChecker.isRealCombatWeapon(physicalOff)) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_WEAPON_MAIN, offArm, mainEmpty, true, physicalOff);
                }
                yield resolveBarePhysical(mainArm, offArm, physicalMain, physicalOff);
            }
            case MARTIAL_RANGED_BOW -> {
                if (FpAbilityPreconditionChecker.isRangedWeapon(physicalMain)) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_RANGED_BOW, mainArm, offEmpty, true, physicalMain);
                }
                if (FpAbilityPreconditionChecker.isRangedWeapon(physicalOff)) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_RANGED_BOW, offArm, mainEmpty, true, physicalOff);
                }
                yield ResolvedPresentation.SKIP;
            }
            case MARTIAL_PHYSICAL_BARE -> resolveBarePhysical(mainArm, offArm, physicalMain, physicalOff);
            case MAGIC_WEAPON_CHANNEL -> {
                if (FpAbilityPreconditionChecker.isRealCombatWeapon(physicalMain)) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_WEAPON_CHANNEL, mainArm, offEmpty, true, physicalMain);
                }
                if (FpAbilityPreconditionChecker.isRealCombatWeapon(physicalOff)) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_WEAPON_CHANNEL, offArm, mainEmpty, true, physicalOff);
                }
                yield resolveMagicalAdaptive(profile, mainArm, offArm, physicalMain, physicalOff);
            }
            case MAGIC_LUTE -> {
                if (profile.luteConfig != null) {
                    if (FpSpellLuteProfile.isLuteFocus(physicalMain) && offEmpty) {
                        yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_LUTE, mainArm, true, true, physicalMain);
                    }
                    if (FpSpellLuteProfile.isLuteFocus(physicalOff) && mainEmpty) {
                        yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_LUTE, offArm, true, true, physicalOff);
                    }
                    if (FpSpellLuteProfile.isLuteFocus(physicalMain)) {
                        yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_LUTE, mainArm, true, true, physicalMain);
                    }
                    if (FpSpellLuteProfile.isLuteFocus(physicalOff)) {
                        yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_LUTE, offArm, true, true, physicalOff);
                    }
                }
                yield resolveMagicalAdaptive(profile, mainArm, offArm, physicalMain, physicalOff);
            }
            case MAGIC_STAFF_FOCUS, MAGIC_ONE_HANDED, MAGIC_TWO_HANDED ->
                    resolveMagicalAdaptive(profile, mainArm, offArm, physicalMain, physicalOff);
            case BREATH_STANCE -> {
                if (mainEmpty && offEmpty) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.BREATH_STANCE, mainArm, true, true, ItemStack.EMPTY);
                }
                if (mainEmpty) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.BREATH_STANCE, mainArm, false, true, ItemStack.EMPTY);
                }
                if (offEmpty) {
                    yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.BREATH_STANCE, offArm, false, true, ItemStack.EMPTY);
                }
                yield new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.BREATH_STANCE, mainArm, false, false, ItemStack.EMPTY);
            }
        };
    }

    private static ResolvedPresentation resolveBarePhysical(
            HumanoidArm mainArm, HumanoidArm offArm, ItemStack physicalMain, ItemStack physicalOff) {
        boolean mainEmpty = physicalMain.isEmpty();
        boolean offEmpty = physicalOff.isEmpty();
        if (mainEmpty && offEmpty) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_PHYSICAL_BARE, mainArm, true, true, ItemStack.EMPTY);
        }
        if (!mainEmpty && offEmpty) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_PHYSICAL_BARE, offArm, false, true, ItemStack.EMPTY);
        }
        if (mainEmpty) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_PHYSICAL_BARE, mainArm, false, true, ItemStack.EMPTY);
        }
        if (FpAbilityPreconditionChecker.isRealCombatWeapon(physicalMain)) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MARTIAL_WEAPON_MAIN, mainArm, false, true, physicalMain);
        }
        return ResolvedPresentation.SKIP;
    }

    private static ResolvedPresentation resolveMagicalAdaptive(
            FpClassAbilityProfile profile,
            HumanoidArm mainArm, HumanoidArm offArm,
            ItemStack physicalMain, ItemStack physicalOff) {
        boolean mainEmpty = physicalMain.isEmpty();
        boolean offEmpty = physicalOff.isEmpty();
        if (profile.luteConfig != null) {
            if (FpSpellLuteProfile.isLuteFocus(physicalMain)) {
                return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_LUTE, mainArm, true, true, physicalMain);
            }
            if (FpSpellLuteProfile.isLuteFocus(physicalOff)) {
                return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_LUTE, offArm, true, true, physicalOff);
            }
        }
        if (FpSpellStaffProfile.isStaffFocus(physicalMain)) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_STAFF_FOCUS, mainArm, offEmpty, true, physicalMain);
        }
        if (FpSpellStaffProfile.isStaffFocus(physicalOff)) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_STAFF_FOCUS, offArm, mainEmpty, true, physicalOff);
        }
        if (mainEmpty && offEmpty) {
            boolean oneHanded = (profile.presentationMode == FpClassAbilityProfile.PresentationMode.MAGIC_ONE_HANDED);
            return new ResolvedPresentation(
                    oneHanded ? FpClassAbilityProfile.PresentationMode.MAGIC_ONE_HANDED : FpClassAbilityProfile.PresentationMode.MAGIC_TWO_HANDED,
                    mainArm, !oneHanded, true, ItemStack.EMPTY
            );
        }
        if (mainEmpty) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_ONE_HANDED, mainArm, false, true, ItemStack.EMPTY);
        }
        if (offEmpty) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_ONE_HANDED, offArm, false, true, ItemStack.EMPTY);
        }
        if (FpAbilityPreconditionChecker.isRealCombatWeapon(physicalMain)) {
            return new ResolvedPresentation(FpClassAbilityProfile.PresentationMode.MAGIC_WEAPON_CHANNEL, mainArm, false, true, physicalMain);
        }
        return ResolvedPresentation.SKIP;
    }

    private void enterPrepStart(FpClassAbilityProfile profile) {
        snapshotCurrentAsBlendStart(profile);
        activeProfile = profile;
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack selected = (player != null) ? player.getInventory().getSelected() : ItemStack.EMPTY;
        applyPresentation(resolvePresentation(player, profile, selected));
        phase = Phase.PREP_START;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        continuousLoopTime = 0.0F;
        blendElapsed = 0.0F;
        blendSpring.reset(0.0F);
        configureSpringForProfile(profile);
        rollNextLoopCycle(profile);
    }

    private void enterPrepLoop(FpClassAbilityProfile profile) {
        // БАГФИКС: Рывок позы на стыке PREP_START -> PREP_LOOP у классовых способностей.
        // ПРИЧИНА: enterPrepLoop не сохранял снимок текущей позы (startFromCurrent) и не сбрасывал blendElapsed.
        snapshotCurrentAsBlendStart(profile);
        activeProfile = profile;
        phase = Phase.PREP_LOOP;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        continuousLoopTime = 0.0F;
        blendElapsed = 0.0F;
        blendSpring.reconfigure(2.8F, 0.84F, 0.15F);
        blendSpring.reset(1.0F);
        rollNextLoopCycle(profile);
    }

    private float getPrepEndDuration() {
        return (activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_LUTE && !activePrimaryStack.isEmpty())
                ? LUTE_PREP_END_SEC
                : PREP_END_SEC;
    }

    private void enterPrepEnd() {
        snapshotCurrentAsBlendStart(activeProfile);
        luteReturnToIdleOnEnd = false;
        if (activeMode == FpClassAbilityProfile.PresentationMode.MAGIC_LUTE && !activePrimaryStack.isEmpty()) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                int activeLayout = HotbarLayoutManager.getActiveLayout(player);
                ItemStack selectedHotbar = player.getInventory().getSelected();
                ItemStack physicalMain = (activeLayout != 0)
                        ? player.getMainHandItem()
                        : (isAbilityTokenItem(selectedHotbar) ? ItemStack.EMPTY : selectedHotbar);
                ItemStack physicalOff = player.getOffhandItem();
                luteReturnToIdleOnEnd = FpSpellLuteProfile.isLuteFocus(physicalMain)
                        || FpSpellLuteProfile.isLuteFocus(physicalOff);
            }
        }
        phase = Phase.PREP_END;
        phaseTime = 0.0F;
        blendElapsed = 0.0F;
        blendSpring.reset(0.0F);
    }

    private void clearActive() {
        phase = Phase.IDLE;
        activeProfile = null;
        activeMode = FpClassAbilityProfile.PresentationMode.MAGIC_TWO_HANDED;
        activePrimaryArm = HumanoidArm.RIGHT;
        activeRenderSecondaryArm = true;
        activeRenderAnyHands = true;
        activePrimaryStack = ItemStack.EMPTY;
        luteReturnToIdleOnEnd = false;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        continuousLoopTime = 0.0F;
        apexParticlesSpawned = false;
    }

    private void snapshotCurrentAsBlendStart(FpClassAbilityProfile nextProfile) {
        if (phase == Phase.IDLE && nextProfile != null) {
            blendStartLeft.copyFrom(HIDDEN_LOW);
            blendStartRight.copyFrom(nextProfile.usesHandheldPrimarySpace() ? HIDDEN_HANDHELD_LOW : HIDDEN_LOW);
            blendStartGrip.copyFrom(ZERO_GRIP);
            blendStartLute.copyFrom(HIDDEN_LUTE_LOW);
        } else {
            blendStartLeft.copyFrom(currentLeft);
            blendStartRight.copyFrom(currentRight);
            blendStartGrip.copyFrom(currentGrip);
            blendStartLute.copyFrom(currentLute);
        }
    }

    private void configureSpringForProfile(FpClassAbilityProfile profile) {
        blendSpring.reconfigure(profile.springFreq, profile.springZeta, profile.springR);
    }

    private void rollNextLoopCycle(FpClassAbilityProfile profile) {
        // Для барда с лютней держим стабильный темп BPM (±2%) и варьируем лишь амплитуду/крен
        float jitter = (profile.luteConfig != null) ? 0.02F : (profile.calmStyle ? 0.14F : 0.10F);
        cycleSpeed = 1.0F + (loopRng.nextFloat() * 2.0F - 1.0F) * jitter;
        targetCycleAmp = 1.0F + (loopRng.nextFloat() * 2.0F - 1.0F) * (profile.calmStyle ? 0.16F : 0.12F);
        targetCycleRollDeg = (loopRng.nextFloat() * 2.0F - 1.0F) * (profile.calmStyle ? 2.8F : 3.2F);
    }

    private static float organicNoise(float x) {
        return 0.55F * Mth.sin(x)
                + 0.30F * Mth.sin(2.31F * x + 1.1F)
                + 0.15F * Mth.sin(3.73F * x + 2.4F);
    }

    private static String resolveHeldAbilityId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        // SPELL_SCROLL допускается только если для его ID зарегистрирован профиль классового действия (например, divine_punishment).
        // Обычные заклинания возвращают null и остаются в FpSpellCastController.
        if (!stack.is(ModItems.CLASS_ABILITY.get())
                && !stack.is(ModItems.BATTLE_MANEUVER.get())
                && !stack.is(ModItems.SPELL_SCROLL.get())) {
            return null;
        }
        String id = SpellScrollHelper.extractAbilityId(stack);
        return FpClassAbilityProfile.hasProfile(id) ? id : null;
    }

    private static boolean isBlockedByOtherMode(LocalPlayer player) {
        return player.isScoping()
                || player.isInvisible()
                || ClientMageHandController.isActive()
                || ClientDeathSaveData.active
                || !player.getPersistentData().getString("ActiveWildShape").isEmpty();
    }

    public void reset() {
        clearActive();
        totalTime = 0.0F;
        blendElapsed = 1.0F;
        targetCycleAmp = 1.0F;
        targetCycleRollDeg = 0.0F;
        cycleSpeed = 1.0F;
        walkPhase = 0.0F;
        walkAmp = 0.0F;
        initialized = false;
        wasInWildShape = false;
        blendSpring.reset(1.0F);
        swayYawSpring.reset(0.0F);
        swayPitchSpring.reset(0.0F);
        landingYSpring.reset(0.0F);
        landingPitchSpring.reset(0.0F);
        hitRecoilPitchSpring.reset(0.0F);
        hitRecoilZSpring.reset(0.0F);
        hitGripRollSpring.reset(0.0F);
        hitstopTimer = 0.0F;
        hitFlashTimer = 0.0F;
        lastHitWasCrit = false;
        loopAmpSpring.reset(1.0F);
        loopRollSpring.reset(0.0F);
        activeMode = FpClassAbilityProfile.PresentationMode.MAGIC_TWO_HANDED;
        activePrimaryArm = HumanoidArm.RIGHT;
        activeRenderSecondaryArm = true;
        activeRenderAnyHands = true;
        activePrimaryStack = ItemStack.EMPTY;
        currentLute.copyFrom(HIDDEN_LUTE_LOW);
        blendStartLute.copyFrom(HIDDEN_LUTE_LOW);
        targetLute.copyFrom(HIDDEN_LUTE_LOW);
    }
}
