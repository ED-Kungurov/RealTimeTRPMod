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
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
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
    private static final ArmSample HIDDEN_LOW = new ArmSample(0.46F, -0.56F, -0.62F, -76.0F, 8.0F, -20.0F, -10.0F, 0.80F);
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

    // Буферы режима игры на лютне (для Барда) без аллокаций на каждый кадр
    private boolean usingLuteMode = false;
    private ItemStack activeLuteStack = ItemStack.EMPTY;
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
        refreshLuteMode(player, profile);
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
                if (phaseTime >= PREP_END_SEC) {
                    clearActive();
                    return;
                }
            }
        }

        if (phase == Phase.IDLE || activeProfile == null) {
            return;
        }

        loopAmpSpring.update(dt, targetCycleAmp);
        loopRollSpring.update(dt, targetCycleRollDeg);
        blendElapsed += dt;
        blendSpring.update(dt, 1.0F);

        float pitchTiltRad = player.getXRot() * DEG2RAD;
        float noise = organicNoise(totalTime * (activeProfile.calmStyle ? 0.65F : 1.05F));

        if (usingLuteMode && activeProfile.luteConfig != null && !activeLuteStack.isEmpty()) {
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
                    float u = FpEasing.EASE_IN_OUT_SINE.eval(Mth.clamp(phaseTime / PREP_END_SEC, 0.0F, 1.0F));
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
                FpSpellSchoolProfile.slerpSample(blendStartRight, HIDDEN_LOW, u, targetRight);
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
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return true;
        }

        FpClassAbilityProfile profile = activeProfile;
        float tNorm = switch (phase) {
            case PREP_START -> Mth.clamp(phaseTime / Math.max(0.05F, profile.prepStartDuration), 0.0F, 1.0F);
            case PREP_LOOP -> Mth.clamp(loopTime / Math.max(0.05F, profile.prepLoopDuration), 0.0F, 1.0F);
            case CAST -> Mth.clamp(phaseTime / Math.max(0.05F, profile.castDuration), 0.0F, 1.0F);
            case PREP_END -> Mth.clamp(phaseTime / PREP_END_SEC, 0.0F, 1.0F);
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

        PoseStack ps = event.getPoseStack();
        ps.pushPose();

        if (usingLuteMode && !activeLuteStack.isEmpty()) {
            renderLuteAbilityScene(
                    event, player, ps, profile,
                    procX, procY, swayYaw, swayPitch, vfxIntensity, castSurge, hitFlash, lastHitWasCrit
            );
            ps.popPose();
            return true;
        }

        // Обе видимые 3D-руки игрока со скином и рукавом (Steve / Slim)
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, HumanoidArm.LEFT,
                currentLeft.x - procX, currentLeft.y + procY, currentLeft.z + hitZ * 0.35F,
                currentLeft.pitch + swayPitch + hitPitch * 0.45F, currentLeft.yaw - swayYaw,
                currentLeft.roll, currentLeft.pronation, currentLeft.scale
        );
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, HumanoidArm.RIGHT,
                currentRight.x + procX, currentRight.y + procY, currentRight.z + hitZ,
                currentRight.pitch + swayPitch + hitPitch, currentRight.yaw + swayYaw,
                currentRight.roll, currentRight.pronation, currentRight.scale
        );

        // Для боевых способностей (варвар, приемы воина) рисуем реальное оружие в правой руке с независимым itemgrip
        if (profile.attachMainWeapon) {
            ItemStack actualWeapon = resolveDisplayWeapon(player);
            if (actualWeapon != null && !actualWeapon.isEmpty()) {
                ps.pushPose();
                ps.translate(currentRight.x + procX, currentRight.y + procY, currentRight.z + hitZ);
                ps.mulPose(Axis.YP.rotationDegrees(currentRight.yaw + swayYaw));
                ps.mulPose(Axis.XP.rotationDegrees(currentRight.pitch + swayPitch + hitPitch));
                ps.mulPose(Axis.ZP.rotationDegrees(currentRight.roll));
                ps.mulPose(Axis.YP.rotationDegrees(currentGrip.ry));
                ps.mulPose(Axis.XP.rotationDegrees(currentGrip.rx + hitPitch * 0.55F));
                ps.mulPose(Axis.ZP.rotationDegrees(currentGrip.rz + hitGripRoll));
                ps.translate(FpArmRenderer.HANDHELD_HILT_X, FpArmRenderer.HANDHELD_HILT_Y, FpArmRenderer.HANDHELD_HILT_Z);
                ps.mulPose(Axis.XP.rotationDegrees(62.0F));
                ps.scale(0.88F, 0.88F, 0.88F);
                Minecraft.getInstance().getItemRenderer().renderStatic(
                        player,
                        actualWeapon,
                        ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        false,
                        ps,
                        event.getMultiBufferSource(),
                        player.level(),
                        event.getPackedLight(),
                        OverlayTexture.NO_OVERLAY,
                        player.getId() + ItemDisplayContext.FIRST_PERSON_RIGHT_HAND.ordinal()
                );
                ps.popPose();
            }
        }

        // Лёгкий 3D-VFX (для EAGLE_WINGS строго по краям экрана — прицел свободен)
        float midX = (profile.motif == FpClassAbilityProfile.VfxMotif.EAGLE_WINGS)
                ? procX
                : ((-currentLeft.x + currentRight.x) * 0.5F) + procX;
        float midY = ((currentLeft.y + currentRight.y) * 0.5F) + procY + 0.05F;
        float midZ = ((currentLeft.z + currentRight.z) * 0.5F) - 0.08F;
        FpClassAbilityVfxRenderer.render(
                ps, event.getMultiBufferSource(), profile,
                midX, midY, midZ, totalTime, vfxIntensity, castSurge, hitFlash, lastHitWasCrit
        );

        ps.popPose();
        return true;
    }

    private void renderLuteAbilityScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpClassAbilityProfile profile,
            float procX, float procY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge, float hitFlash, boolean hitCrit) {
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
                player, activeLuteStack, ItemDisplayContext.NONE, false,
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
        FpClassAbilityVfxRenderer.render(
                ps, event.getMultiBufferSource(), profile,
                vfxX, vfxY, vfxZ, totalTime, vfxIntensity, castSurge, hitFlash, hitCrit
        );
    }

    private void refreshLuteMode(LocalPlayer player, FpClassAbilityProfile profile) {
        if (player == null || profile == null || profile.luteConfig == null) {
            usingLuteMode = false;
            activeLuteStack = ItemStack.EMPTY;
            return;
        }
        ItemStack lute = resolveLuteItem(player);
        if (!lute.isEmpty()) {
            usingLuteMode = true;
            activeLuteStack = lute.copy();
        } else {
            usingLuteMode = false;
            activeLuteStack = ItemStack.EMPTY;
        }
    }

    private static ItemStack resolveLuteItem(LocalPlayer player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack off = player.getOffhandItem();
        if (FpSpellLuteProfile.isLuteFocus(off)) {
            return off;
        }
        ItemStack main = player.getMainHandItem();
        if (FpSpellLuteProfile.isLuteFocus(main)) {
            return main;
        }
        int normalSelected = HotbarLayoutManager.loadLayoutSelectedSlot(player, 0);
        if (normalSelected >= 0 && normalSelected < 9) {
            ItemStack selNormal = HotbarLayoutManager.getNormalHotbarItem(player, normalSelected);
            if (FpSpellLuteProfile.isLuteFocus(selNormal)) {
                return selNormal;
            }
        }
        for (int i = 0; i < 9; i++) {
            ItemStack hotbar = HotbarLayoutManager.getNormalHotbarItem(player, i);
            if (FpSpellLuteProfile.isLuteFocus(hotbar)) {
                return hotbar;
            }
        }
        for (int i = 9; i < Math.min(36, player.getInventory().items.size()); i++) {
            ItemStack inv = player.getInventory().items.get(i);
            if (FpSpellLuteProfile.isLuteFocus(inv)) {
                return inv;
            }
        }
        return ItemStack.EMPTY;
    }

    private void enterPrepStart(FpClassAbilityProfile profile) {
        snapshotCurrentAsBlendStart(profile);
        activeProfile = profile;
        refreshLuteMode(Minecraft.getInstance().player, profile);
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

    private void enterPrepEnd() {
        snapshotCurrentAsBlendStart(activeProfile);
        phase = Phase.PREP_END;
        phaseTime = 0.0F;
        blendElapsed = 0.0F;
        blendSpring.reset(0.0F);
    }

    private void clearActive() {
        phase = Phase.IDLE;
        activeProfile = null;
        usingLuteMode = false;
        activeLuteStack = ItemStack.EMPTY;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        continuousLoopTime = 0.0F;
        apexParticlesSpawned = false;
    }

    private void snapshotCurrentAsBlendStart(FpClassAbilityProfile nextProfile) {
        if (phase == Phase.IDLE && nextProfile != null) {
            blendStartLeft.copyFrom(HIDDEN_LOW);
            blendStartRight.copyFrom(HIDDEN_LOW);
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

    private static boolean isUsableCombatWeaponItem(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && !stack.is(ModItems.CLASS_ABILITY.get())
                && !stack.is(ModItems.BATTLE_MANEUVER.get())
                && !stack.is(ModItems.SPELL_SCROLL.get());
    }

    private static ItemStack resolveDisplayWeapon(LocalPlayer player) {
        ItemStack actual = ModEvents.getActualCombatWeapon(player, player.getInventory().getSelected());
        if (isUsableCombatWeaponItem(actual)) {
            return actual;
        }
        ItemStack firstValid = ItemStack.EMPTY;
        for (int i = 0; i < 9; i++) {
            ItemStack candidate = HotbarLayoutManager.getNormalHotbarItem(player, i);
            if (!isUsableCombatWeaponItem(candidate)) {
                continue;
            }
            if (WeaponStatsRegistry.getStats(candidate.getItem()) != null
                    || candidate.getItem() instanceof SwordItem
                    || candidate.getItem() instanceof AxeItem
                    || candidate.getItem() instanceof TridentItem) {
                return candidate;
            }
            if (firstValid.isEmpty()) {
                firstValid = candidate;
            }
        }
        return firstValid;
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
        usingLuteMode = false;
        activeLuteStack = ItemStack.EMPTY;
        currentLute.copyFrom(HIDDEN_LUTE_LOW);
        blendStartLute.copyFrom(HIDDEN_LUTE_LOW);
        targetLute.copyFrom(HIDDEN_LUTE_LOW);
    }
}
