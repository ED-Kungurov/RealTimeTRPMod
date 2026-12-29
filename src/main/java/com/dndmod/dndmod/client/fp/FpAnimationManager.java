package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.clip.FpClip;
import com.dndmod.dndmod.client.fp.clip.FpClipLibrary;
import com.dndmod.dndmod.client.fp.clip.FpClipPlayer;
import com.dndmod.dndmod.client.fp.clip.FpPhaseStateMachine;
import com.dndmod.dndmod.client.fp.clip.FpRigFrame;
import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.FpPose;
import com.dndmod.dndmod.client.fp.math.SecondOrderSpring;
import com.dndmod.dndmod.item.LuteItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Единый менеджер 6-слойного процедурного стека анимаций от первого лица (Punchy! Standard):
 * L0. Базовая стойка + пружинная смена хвата скрытой атаки (обратный хват / en-garde рапиры).
 * L1. Асимметричное живое дыхание (кривая Лиссажу).
 * L2. Походка «восьмёркой», наклон при стрейфе, приседание и импульс приземления.
 * L3. Инерция поворота камеры (rotational sway на пружинах 2-го порядка).
 * L4. Активный 4-фазный клип атаки (скрытая атака из нового хвата или лёгкое комбо).
 * L5. Микро-отдача камеры через FpCameraFeedbackHandler в точке апекса клипа.
 */
public final class FpAnimationManager {

    private static final FpAnimationManager INSTANCE = new FpAnimationManager();

    public static FpAnimationManager get() {
        return INSTANCE;
    }

    // Эталонные позы хвата относительно кисти (для правой руки; левая зеркалится через sideSign).
    // Сдвиги tx/ty/tz у *_ITEM обнулены: вращение выполняется строго вокруг реального центра рукояти
    // item/handheld (FpArmRenderer.HANDHELD_HILT_*), чтобы рукоять не отрывалась от видимой 3D-руки.
    private static final FpPose REVERSE_GRIP_ARM = new FpPose(-0.06F, 0.30F, -0.04F, 4.0F, -10.0F, 12.0F);
    private static final FpPose REVERSE_GRIP_ITEM = new FpPose(0.00F, 0.00F, 0.00F, 148.0F, -12.0F, 10.0F);

    private static final FpPose RAPIER_LUNGE_ARM = new FpPose(-0.05F, 0.10F, -0.05F, -10.0F, 12.0F, -8.0F);
    private static final FpPose RAPIER_LUNGE_ITEM = new FpPose(0.00F, 0.00F, 0.00F, -48.0F, 10.0F, -6.0F);

    private static final class HandState {
        final SecondOrderSpring sneakBlend = new SecondOrderSpring(5.4F, 0.56F, 1.4F, 0.0F);
        final FpClipPlayer clipPlayer = new FpClipPlayer();
        final FpPhaseStateMachine luteMachine = new FpPhaseStateMachine();
        int comboIndex = 0;
        float comboTimer = 0.0F;
        boolean wasSwinging = false;
        int lastSwingTime = -1;
        boolean wasLuteSwinging = false;
        int lastLuteSwingTime = -1;
        FpSneakAttackState.SneakWeaponStyle lastStyle = FpSneakAttackState.SneakWeaponStyle.NONE;

        void reset() {
            sneakBlend.reset(0.0F);
            clipPlayer.reset();
            luteMachine.reset();
            comboIndex = 0;
            comboTimer = 0.0F;
            wasSwinging = false;
            lastSwingTime = -1;
            wasLuteSwinging = false;
            lastLuteSwingTime = -1;
            lastStyle = FpSneakAttackState.SneakWeaponStyle.NONE;
        }
    }

    private final HandState mainHand = new HandState();
    private final HandState offHand = new HandState();

    // Общие процедурные пружины L2/L3 (LIGHT профиль для фехтовального оружия)
    private final SecondOrderSpring swayYawSpring = new SecondOrderSpring(6.0F, 0.65F, 1.4F, 0.0F);
    private final SecondOrderSpring swayPitchSpring = new SecondOrderSpring(6.0F, 0.65F, 1.4F, 0.0F);
    private final SecondOrderSpring landingYSpring = new SecondOrderSpring(5.8F, 0.52F, 0.5F, 0.0F);
    private final SecondOrderSpring landingPitchSpring = new SecondOrderSpring(5.8F, 0.52F, 0.5F, 0.0F);
    private final SecondOrderSpring strafeRollSpring = new SecondOrderSpring(5.2F, 0.62F, 0.8F, 0.0F);

    private boolean initialized = false;
    private float prevYaw = 0.0F;
    private float prevPitch = 0.0F;
    private boolean wasOnGround = true;
    private float lastVy = 0.0F;
    private float walkPhase = 0.0F;
    private float walkAmp = 0.0F;
    private int swingSeed = 1;

    private final FpPose scratchClip = new FpPose();
    private final FpPose scratchCommon = new FpPose();
    private final FpRigFrame scratchLuteFrame = new FpRigFrame();
    private float camBonePitch = 0.0F;
    private float camBoneYaw = 0.0F;
    private float camBoneRoll = 0.0F;

    private FpAnimationManager() {
    }

    private HandState stateFor(InteractionHand hand) {
        return (hand == InteractionHand.MAIN_HAND) ? mainHand : offHand;
    }

    public void updateFrame(LocalPlayer player, float dt, float partialTick) {
        if (player == null) return;
        float yaw = player.getYRot();
        float pitch = player.getXRot();

        if (!initialized) {
            prevYaw = yaw;
            prevPitch = pitch;
            wasOnGround = player.onGround();
            lastVy = (float) player.getDeltaMovement().y;
            initialized = true;
        }

        // L3: Инерция поворота мыши
        float yawVel = dt > 0.0001F ? Mth.clamp(Mth.wrapDegrees(yaw - prevYaw) / dt, -360.0F, 360.0F) : 0.0F;
        float pitchVel = dt > 0.0001F ? Mth.clamp((pitch - prevPitch) / dt, -360.0F, 360.0F) : 0.0F;
        prevYaw = yaw;
        prevPitch = pitch;
        swayYawSpring.update(dt, -yawVel * 0.015F);
        swayPitchSpring.update(dt, -pitchVel * 0.015F);

        // L2: Ходьба, стрейф и импульс приземления
        Vec3 vel = player.getDeltaMovement();
        float horizSpeed = Mth.clamp((float) Math.hypot(vel.x, vel.z) / 0.22F, 0.0F, 1.5F);
        boolean onGround = player.onGround();
        float targetWalkAmp = onGround ? Math.min(1.0F, horizSpeed) : 0.0F;
        walkAmp = DeltaTimeTracker.damp(walkAmp, targetWalkAmp, 9.0F, dt);
        float speedMul = player.isSprinting() ? 1.35F : (player.isCrouching() ? 0.72F : 1.0F);
        walkPhase += dt * (2.6F + 6.8F * walkAmp) * speedMul;

        float yawRad = yaw * Mth.DEG_TO_RAD;
        float rightX = Mth.cos(yawRad);
        float rightZ = Mth.sin(yawRad);
        float strafe = (float) (vel.x * rightX + vel.z * rightZ);
        strafeRollSpring.update(dt, Mth.clamp(-strafe * 22.0F, -6.0F, 6.0F));

        if (!wasOnGround && onGround && lastVy < -0.18F) {
            float impact = Mth.clamp(-lastVy * 1.5F, 0.22F, 1.25F);
            landingYSpring.addImpulse(-impact * 1.4F);
            landingPitchSpring.addImpulse(impact * 32.0F);
            if (impact > 0.70F) {
                FpCameraFeedbackHandler.addKick(impact * 1.1F, 0.0F, ((swingSeed++ & 1) == 0 ? 1.0F : -1.0F) * impact * 0.55F);
            }
        }
        wasOnGround = onGround;
        lastVy = (float) vel.y;
        landingYSpring.update(dt, 0.0F);
        landingPitchSpring.update(dt, 0.0F);

        // Обновляем обе руки и накапливаем поворот кости camera от активных 5-канальных клипов
        camBonePitch = 0.0F;
        camBoneYaw = 0.0F;
        camBoneRoll = 0.0F;
        updateHand(player, InteractionHand.MAIN_HAND, dt);
        updateHand(player, InteractionHand.OFF_HAND, dt);
        FpCameraFeedbackHandler.setCameraBoneOffset(camBonePitch, camBoneYaw, camBoneRoll);
    }

    private void updateHand(LocalPlayer player, InteractionHand hand, float dt) {
        HandState st = stateFor(hand);
        ItemStack stack = player.getItemInHand(hand);
        HumanoidArm arm = (hand == InteractionHand.MAIN_HAND)
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        float sideSign = (arm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        boolean isThisHandSwinging = player.swinging && player.swingingArm == hand;

        // Ветка 3-фазной анимации 3D-лютни барда (Start -> Loop -> End + lute_swing)
        if (stack.getItem() instanceof LuteItem) {
            boolean isPlaying = player.isUsingItem() && player.getUsedItemHand() == hand;
            st.luteMachine.updateSustained(
                    isPlaying,
                    "lute_play_start",
                    "lute_play_loop",
                    "lute_play_end",
                    sideSign,
                    dt,
                    player
            );
            boolean newLuteSwing = !isPlaying && isThisHandSwinging
                    && (!st.wasLuteSwinging || player.swingTime < st.lastLuteSwingTime);
            if (newLuteSwing) {
                st.luteMachine.triggerAction("lute_swing", sideSign, player);
            }
            st.wasLuteSwinging = isThisHandSwinging;
            st.lastLuteSwingTime = isThisHandSwinging ? player.swingTime : -1;

            if (st.luteMachine.isActive()) {
                st.luteMachine.sampleInto(scratchLuteFrame);
                camBonePitch += scratchLuteFrame.camera.rx;
                camBoneYaw += scratchLuteFrame.camera.ry * sideSign;
                camBoneRoll += scratchLuteFrame.camera.rz * sideSign;
            }
            st.sneakBlend.update(dt, 0.0F);
            st.clipPlayer.update(dt);
            return;
        } else if (st.luteMachine.isActive()) {
            st.luteMachine.reset();
            st.wasLuteSwinging = false;
            st.lastLuteSwingTime = -1;
        }

        FpSneakAttackState.SneakWeaponStyle style = FpSneakAttackState.resolveStyle(stack);
        if (style != FpSneakAttackState.SneakWeaponStyle.NONE) {
            st.lastStyle = style;
        }

        boolean holdDuringStrike = st.clipPlayer.isHoldingSneakGrip();
        boolean sneakReady = (style != FpSneakAttackState.SneakWeaponStyle.NONE)
                && FpSneakAttackState.isSneakStanceActive(player, hand, stack);
        float targetBlend = (sneakReady || holdDuringStrike) ? 1.0F : 0.0F;
        st.sneakBlend.update(dt, targetBlend);

        if (st.comboTimer > 0.0F) {
            st.comboTimer -= dt;
            if (st.comboTimer <= 0.0F) {
                st.comboIndex = 0;
            }
        }

        // Багфикс (пропуск клипа при быстрых повторных ударах):
        // Ранее проверялось только isThisHandSwinging && !st.wasSwinging. При серии кликов раньше
        // окончания 6-тикового ванильного взмаха player.swinging остаётся true, а player.swingTime
        // сбрасывается к 0, из-за чего новый клип атаки не запускался.
        boolean newSwing = isThisHandSwinging && (!st.wasSwinging || player.swingTime < st.lastSwingTime);
        if (newSwing && style != FpSneakAttackState.SneakWeaponStyle.NONE) {
            boolean useSneakStrike = sneakReady || st.sneakBlend.value() > 0.35F;
            FpClip chosen = pickClip(style, useSneakStrike, st.comboIndex);
            float jitter = (((swingSeed++ * 73) % 7) - 3) * 0.9F; // ±2.7° микро-вариация
            st.clipPlayer.play(chosen, sideSign, jitter);
            st.comboIndex = (st.comboIndex + 1) % 2;
            st.comboTimer = 1.1F;
        }
        st.wasSwinging = isThisHandSwinging;
        st.lastSwingTime = isThisHandSwinging ? player.swingTime : -1;
        st.clipPlayer.update(dt);
    }

    private static FpClip pickClip(FpSneakAttackState.SneakWeaponStyle style, boolean sneakStrike, int comboIdx) {
        if (sneakStrike) {
            if (style == FpSneakAttackState.SneakWeaponStyle.RAPIER_LUNGE) {
                return (comboIdx == 0) ? FpClipLibrary.SNEAK_RAPIER_THRUST : FpClipLibrary.SNEAK_RAPIER_FEINT_THRUST;
            }
            return (comboIdx == 0) ? FpClipLibrary.SNEAK_REVERSE_STAB : FpClipLibrary.SNEAK_REVERSE_SLASH;
        }
        return (comboIdx == 0) ? FpClipLibrary.NORMAL_LIGHT_SLASH_1 : FpClipLibrary.NORMAL_LIGHT_SLASH_2;
    }

    public boolean isSneakGripVisible(InteractionHand hand) {
        HandState st = stateFor(hand);
        return st.sneakBlend.value() > 0.02F || st.clipPlayer.isActive();
    }

    /**
     * Итоговая поза видимой 3D-руки (L0 + L1 + L2 + L3 + L4).
     */
    public void sampleArmPoseInto(InteractionHand hand, ItemStack stack, FpPose out) {
        out.setZero();
        HandState st = stateFor(hand);
        FpSneakAttackState.SneakWeaponStyle style = FpSneakAttackState.resolveStyle(stack);
        if (style == FpSneakAttackState.SneakWeaponStyle.NONE) {
            style = st.lastStyle;
        }
        float blend = Mth.clamp(st.sneakBlend.value(), -0.15F, 1.18F);

        // L0: стойка скрытой атаки (обратный хват или en-garde)
        if (style == FpSneakAttackState.SneakWeaponStyle.RAPIER_LUNGE) {
            out.addWeighted(RAPIER_LUNGE_ARM, blend);
        } else if (style == FpSneakAttackState.SneakWeaponStyle.REVERSE_GRIP) {
            out.addWeighted(REVERSE_GRIP_ARM, blend);
        }

        // L1 + L2 + L3: живое дыхание, ходьба, приземление и инерция камеры
        sampleProceduralCommon(scratchCommon, Math.max(0.0F, Math.min(1.0F, blend)));
        out.addWeighted(scratchCommon, 1.0F);

        // L4: активный 4-фазный клип атаки
        if (st.clipPlayer.isActive()) {
            st.clipPlayer.sampleInto(scratchClip);
            out.addWeighted(scratchClip, 1.0F);
        }
    }

    /**
     * Поворот и сдвиг самого клинка в кисти (переворот в обратный хват / выпрямление рапиры).
     */
    public void sampleItemGripPoseInto(InteractionHand hand, ItemStack stack, FpPose out) {
        out.setZero();
        HandState st = stateFor(hand);
        FpSneakAttackState.SneakWeaponStyle style = FpSneakAttackState.resolveStyle(stack);
        if (style == FpSneakAttackState.SneakWeaponStyle.NONE) {
            style = st.lastStyle;
        }
        float blend = Mth.clamp(st.sneakBlend.value(), -0.12F, 1.15F);
        if (style == FpSneakAttackState.SneakWeaponStyle.RAPIER_LUNGE) {
            out.addWeighted(RAPIER_LUNGE_ITEM, blend);
        } else if (style == FpSneakAttackState.SneakWeaponStyle.REVERSE_GRIP) {
            out.addWeighted(REVERSE_GRIP_ITEM, blend);
        }
    }

    /**
     * Угол пронации предплечья вокруг продольной оси для естественного положения запястья
     * при обратном хвате (-28°) и фехтовальной стойке en-garde (+12°).
     */
    public float sampleArmPronationDeg(InteractionHand hand, ItemStack stack) {
        HandState st = stateFor(hand);
        FpSneakAttackState.SneakWeaponStyle style = FpSneakAttackState.resolveStyle(stack);
        if (style == FpSneakAttackState.SneakWeaponStyle.NONE) {
            style = st.lastStyle;
        }
        float blend = Mth.clamp(st.sneakBlend.value(), 0.0F, 1.0F);
        if (style == FpSneakAttackState.SneakWeaponStyle.REVERSE_GRIP) {
            return -28.0F * blend;
        }
        if (style == FpSneakAttackState.SneakWeaponStyle.RAPIER_LUNGE) {
            return 12.0F * blend;
        }
        return 0.0F;
    }

    private void sampleProceduralCommon(FpPose out, float sneakTension) {
        out.setZero();
        float t = DeltaTimeTracker.elapsed();
        float freq = 1.0F + 0.35F * sneakTension;

        // L1: Асимметричная петля Лиссажу (живое дыхание, чуть более собранное в готовности к удару)
        out.tx += Mth.sin(t * 1.35F * freq) * 0.006F;
        out.ty += Mth.cos(t * 2.70F * freq + 0.45F) * 0.008F;
        out.rz += Mth.sin(t * 1.35F * freq - 0.6F) * 0.9F;

        // L2: Ходьба «восьмёркой», стрейф, приземление
        out.tx += Mth.sin(walkPhase) * 0.020F * walkAmp;
        out.ty += -Math.abs(Mth.cos(walkPhase)) * 0.024F * walkAmp + landingYSpring.value();
        out.rx += landingPitchSpring.value();
        out.rz += Mth.sin(walkPhase - 0.4F) * 1.8F * walkAmp + strafeRollSpring.value();

        // L3: Инерция поворота мыши
        float swayY = Mth.clamp(swayYawSpring.value(), -5.5F, 5.5F);
        float swayP = Mth.clamp(swayPitchSpring.value(), -5.5F, 5.5F);
        out.tx += swayY * 0.0042F;
        out.ty += swayP * 0.0038F;
        out.ry += swayY * 0.75F;
        out.rx += swayP * 0.65F;
    }

    /**
     * Семплирует полный 5-канальный кадр для лютни барда:
     * фазы Start / Loop / End / Action + живые слои дыхания, ходьбы, приземления и инерции мыши.
     */
    public void sampleLuteFrameInto(InteractionHand hand, FpRigFrame out) {
        HandState st = stateFor(hand);
        st.luteMachine.sampleInto(out);
        boolean active = st.luteMachine.isActive();
        FpPhaseStateMachine.Phase phase = st.luteMachine.getPhase();

        sampleProceduralCommon(scratchCommon, active ? 0.4F : 0.0F);
        float procWeight = (phase == FpPhaseStateMachine.Phase.LOOP || phase == FpPhaseStateMachine.Phase.START)
                ? 0.55F : 1.0F;
        out.mainArm.addWeighted(scratchCommon, procWeight);

        if (active && out.dualHanded) {
            out.offArm.addWeighted(scratchCommon, procWeight * 0.45F);
        }

        // Лёгкий процедурный резонанс корпуса (аналог Molang) во время игры в LOOP
        if (phase == FpPhaseStateMachine.Phase.LOOP) {
            float t = DeltaTimeTracker.elapsed();
            out.mainItemGrip.ty += Mth.cos(t * 10.5F) * 0.0035F;
            out.mainItemGrip.rz += Mth.sin(t * 5.25F) * 0.8F;
        }
    }

    public boolean isLuteDualHandedActive(InteractionHand hand) {
        return stateFor(hand).luteMachine.isActive();
    }

    public void reset() {
        mainHand.reset();
        offHand.reset();
        swayYawSpring.reset(0.0F);
        swayPitchSpring.reset(0.0F);
        landingYSpring.reset(0.0F);
        landingPitchSpring.reset(0.0F);
        strafeRollSpring.reset(0.0F);
        initialized = false;
        prevYaw = 0.0F;
        prevPitch = 0.0F;
        wasOnGround = true;
        lastVy = 0.0F;
        walkPhase = 0.0F;
        walkAmp = 0.0F;
        camBonePitch = 0.0F;
        camBoneYaw = 0.0F;
        camBoneRoll = 0.0F;
        FpCameraFeedbackHandler.reset();
        FpSneakAttackState.reset();
        DeltaTimeTracker.reset();
    }
}
