package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.ClientDeathSaveData;
import com.dndmod.dndmod.client.ClientMageHandController;
import com.dndmod.dndmod.client.fp.FpSpellLuteProfile.LuteFrame;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.Phase;
import com.dndmod.dndmod.client.fp.FpSpellStaffProfile.GripSample;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.SecondOrderSpring;
import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.FeatureSpell;
import com.dndmod.dndmod.spell.MagicSchool;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
 * Контроллер двуручных анимаций каста и подготовки заклинаний от первого лица для всех 8 школ магии.
 * Поддерживает пять режимов (стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°):
 * 1. BARE_HANDS — обе руки пустые: две видимые 3D-руки + 3D-VFX школы между ладонями.
 * 2. STAFF — посох/жезл в одной руке + itemgrip + пустая вторая рука + VFX на наконечнике (RIGHT <-> LEFT).
 * 3. STAFF_ONE_HANDED — посох/жезл в одной руке, вторая занята и НЕ участвует + VFX на наконечнике (RIGHT <-> LEFT).
 * 4. LUTE — обе руки всегда на лютне (левая на грифе, правая играет на струнах) + VFX из розетки + частицы NOTE.
 * 5. ONE_HANDED — одна рука занята не-фокусировкой (не участвует), свободная кастует (RIGHT <-> LEFT).
 * Если обе руки заняты не-посохами (NONE) — контроллер не вмешивается и не скрывает предметы.
 */
public final class FpSpellCastController {

    private static final FpSpellCastController INSTANCE = new FpSpellCastController();

    public static FpSpellCastController get() {
        return INSTANCE;
    }

    private enum FocusMode {
        NONE,
        BARE_HANDS,
        STAFF,
        STAFF_ONE_HANDED,
        LUTE,
        ONE_HANDED
    }

    private static final float DEG2RAD = (float) (Math.PI / 180.0);
    private static final float BLEND_FROM_CURRENT_SEC = 0.075F;
    private static final float PREP_END_SEC = 0.24F;
    private static final float LUTE_PREP_END_SEC = FpSpellLuteProfile.HANDOFF_END_DURATION;
    private static final ArmSample HIDDEN_LOW = new ArmSample(0.48F, -0.56F, -0.60F, -78.0F, 8.0F, -22.0F, -10.0F, 0.78F);
    private static final ArmSample HIDDEN_FOCUS_LOW = new ArmSample(0.48F, -0.56F, -0.64F, -16.0F, -10.0F, -8.0F, -8.0F, 0.86F);
    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);
    private static final LuteFrame HIDDEN_LUTE_LOW = new LuteFrame(
            0.22F, -0.56F, -0.82F, -28.0F, 30.0F, -12.0F, FpSpellLuteProfile.IDLE_SCALE,
            -0.020F, -10.0F, -6.0F, 0.020F, 0.095F, 0.025F, -6.0F, -4.0F, -8.0F, -6.0F
    );

    // Пружины процедурных слоёв L2/L3a + адаптивная пружина перехода (AGGRESSIVE vs CALM)
    private final SecondOrderSpring blendSpring = new SecondOrderSpring(5.4F, 0.58F, 1.30F, 1.0F);
    private final SecondOrderSpring swayYawSpring = new SecondOrderSpring(3.0F, 0.82F, 0.18F, 0.0F);
    private final SecondOrderSpring swayPitchSpring = new SecondOrderSpring(3.0F, 0.82F, 0.18F, 0.0F);
    private final SecondOrderSpring landingYSpring = new SecondOrderSpring(3.2F, 0.80F, 0.15F, 0.0F);
    private final SecondOrderSpring landingPitchSpring = new SecondOrderSpring(3.2F, 0.80F, 0.15F, 0.0F);

    // LoopVariation: сглаженные цели на каждый оборот цикла PREP_LOOP
    private final Random loopRng = new Random();
    private final SecondOrderSpring loopAmpSpring = new SecondOrderSpring(1.4F, 0.90F, 0.0F, 1.0F);
    private final SecondOrderSpring loopRollSpring = new SecondOrderSpring(1.4F, 0.90F, 0.0F, 0.0F);
    private float targetCycleAmp = 1.0F;
    private float targetCycleRollDeg = 0.0F;
    private float cycleSpeed = 1.0F;

    private Phase phase = Phase.IDLE;
    private MagicSchool activeSchool = null;
    private FocusMode activeMode = FocusMode.NONE;
    private HumanoidArm activeFocusArm = HumanoidArm.RIGHT;
    private ItemStack activeFocusStack = ItemStack.EMPTY;

    private float phaseTime = 0.0F;
    private float loopTime = 0.0F;
    // Монотонное время цикла PREP_LOOP (не обнуляется по модулю loopDur), чтобы полиритмы не скакали
    private float continuousLoopTime = 0.0F;
    private float totalTime = 0.0F;
    private boolean castParticlesSpawned = false;

    // Снимки поз для startFromCurrent без аллокаций
    private final ArmSample currentLeft = new ArmSample();
    private final ArmSample currentRight = new ArmSample();
    private final ArmSample blendStartLeft = new ArmSample();
    private final ArmSample blendStartRight = new ArmSample();
    private final ArmSample targetLeft = new ArmSample();
    private final ArmSample targetRight = new ArmSample();

    private final GripSample currentGrip = new GripSample();
    private final GripSample blendStartGrip = new GripSample();
    private final GripSample targetGrip = new GripSample();

    private final LuteFrame currentLute = new LuteFrame();
    private final LuteFrame blendStartLute = new LuteFrame();
    private final LuteFrame targetLute = new LuteFrame();
    private boolean luteReturnToIdleOnEnd = false;

    // Временные матрицы и векторы для расчёта наконечника посоха и якорей лютни без аллокаций
    private final Matrix4f matrixScratch = new Matrix4f();
    private final Quaternionf luteRotScratch = new Quaternionf();
    private final Vector3f vecA = new Vector3f();
    private final Vector3f vecB = new Vector3f();
    private final Vector3f vecC = new Vector3f();
    private final Vector3f vecD = new Vector3f();
    private final Vector3f vecE = new Vector3f();

    private float blendElapsed = 1.0F;

    private boolean initialized = false;
    private float prevYaw = 0.0F;
    private float prevPitch = 0.0F;
    private boolean wasOnGround = true;
    private float lastVy = 0.0F;
    private float walkPhase = 0.0F;
    private float walkAmp = 0.0F;

    private FpSpellCastController() {
    }

    public boolean isActive() {
        return phase != Phase.IDLE && activeSchool != null;
    }

    public void triggerCast(Spell spell) {
        if (!isEligibleSpell(spell)) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        // БАГФИКС: Анимация каста заклинания запускалась даже при нехватке ячеек, активном КД,
        // Ярости, немоте или невладении надетым доспехом.
        // ПРИЧИНА: Отсутствовала единая клиентская проверка FpAbilityPreconditionChecker перед CAST.
        if (!FpAbilityPreconditionChecker.canTriggerSpellCast(player, spell)) {
            return;
        }
        ItemStack selectedHotbar = (player != null) ? player.getInventory().getSelected() : ItemStack.EMPTY;
        FocusResolution res = (player != null) ? resolveFocus(player, selectedHotbar) : FocusResolution.BARE;
        if (res.mode == FocusMode.NONE) {
            return;
        }

        MagicSchool school = spell.getSchool();
        boolean switchingMode = (res.mode != activeMode)
                || (usesMirroredArm(res.mode) && res.focusArm != activeFocusArm);

        if (res.mode == FocusMode.LUTE) {
            FpSpellLuteProfile lp = FpSpellLuteProfile.get(school);
            if (phase == Phase.IDLE || switchingMode) {
                snapshotLute(lp.prepBase);
            } else {
                snapshotLute(currentLute);
            }
            activeMode = FocusMode.LUTE;
            activeFocusArm = res.focusArm;
            activeFocusStack = res.focusStack.copy();
        } else if (res.mode == FocusMode.STAFF) {
            FpSpellStaffProfile sp = FpSpellStaffProfile.get(school);
            if (phase == Phase.IDLE || switchingMode) {
                snapshotArms(sp.prepFree, sp.prepFocus, sp.prepGrip);
            } else {
                snapshotArms(currentLeft, currentRight, currentGrip);
            }
            activeMode = FocusMode.STAFF;
            activeFocusArm = res.focusArm;
            activeFocusStack = res.focusStack.copy();
        } else if (res.mode == FocusMode.STAFF_ONE_HANDED) {
            FpSpellStaffOneHandProfile sop = FpSpellStaffOneHandProfile.get(school);
            if (phase == Phase.IDLE || switchingMode) {
                snapshotArms(HIDDEN_LOW, sop.prepFocus, sop.prepGrip);
            } else {
                snapshotArms(HIDDEN_LOW, currentRight, currentGrip);
            }
            activeMode = FocusMode.STAFF_ONE_HANDED;
            activeFocusArm = res.focusArm;
            activeFocusStack = res.focusStack.copy();
        } else if (res.mode == FocusMode.ONE_HANDED) {
            FpSpellOneHandProfile op = FpSpellOneHandProfile.get(school);
            if (phase == Phase.IDLE || switchingMode) {
                snapshotArms(HIDDEN_LOW, op.prepArm, ZERO_GRIP);
            } else {
                snapshotArms(HIDDEN_LOW, currentRight, ZERO_GRIP);
            }
            activeMode = FocusMode.ONE_HANDED;
            activeFocusArm = res.focusArm;
            activeFocusStack = ItemStack.EMPTY;
        } else {
            FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(school);
            if (phase == Phase.IDLE || switchingMode) {
                snapshotArms(profile.prepLeft, profile.prepRight, ZERO_GRIP);
            } else {
                snapshotArms(currentLeft, currentRight, ZERO_GRIP);
            }
            activeMode = FocusMode.BARE_HANDS;
            activeFocusStack = ItemStack.EMPTY;
        }

        activeSchool = school;
        phase = Phase.CAST;
        phaseTime = 0.0F;
        castParticlesSpawned = false;

        boolean calmCast = isCalmCast(school, activeMode);
        if (calmCast) {
            blendSpring.reconfigure(2.8F, 0.85F, 0.15F);
        } else {
            blendSpring.reconfigure(5.5F, 0.56F, 1.35F);
        }
        blendSpring.reset(0.0F);
    }

    public void updateFrame(LocalPlayer player, float dtRaw) {
        if (player == null) {
            reset();
            return;
        }
        float dt = Mth.clamp(dtRaw, 0.001F, 0.05F);
        totalTime += dt;

        if (!initialized) {
            prevYaw = player.getYRot();
            prevPitch = player.getXRot();
            wasOnGround = player.onGround();
            lastVy = (float) player.getDeltaMovement().y;
            currentLeft.copyFrom(HIDDEN_LOW);
            currentRight.copyFrom(HIDDEN_LOW);
            currentGrip.copyFrom(ZERO_GRIP);
            currentLute.copyFrom(HIDDEN_LUTE_LOW);
            initialized = true;
        }

        // Обновление процедурных слоёв L2 (ходьба/приземление) и L3a (отставание рук от поворота взгляда)
        float dYaw = Mth.wrapDegrees(player.getYRot() - prevYaw);
        float dPitch = player.getXRot() - prevPitch;
        prevYaw = player.getYRot();
        prevPitch = player.getXRot();
        swayYawSpring.update(dt, Mth.clamp(-dYaw * 0.45F, -7.0F, 7.0F));
        swayPitchSpring.update(dt, Mth.clamp(-dPitch * 0.45F, -6.0F, 6.0F));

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

        if (isBlockedByOtherMode(player)) {
            if (phase != Phase.IDLE) {
                clearActive();
            }
            return;
        }

        // ФИКС БАГА (не срабатывала подготовка и обрывался каст заклинаний на раскладках C/Z):
        // ПРИЧИНА СБОЯ: PlayerMixin.onGetItemBySlot(EquipmentSlot.MAINHAND) при activeLayout != 0 перенаправляет
        // player.getMainHandItem() на предмет из раскладки 0 (например, посох, лютню или пустой слот), поэтому
        // ранее resolvePreparedSpell(player.getMainHandItem()) не видел свитки заклинаний на хотбарах C и Z.
        // РЕШЕНИЕ: Выбранное заклинание всегда читается из активного слота хотбара player.getInventory().getSelected().
        ItemStack selectedHotbar = player.getInventory().getSelected();
        Spell heldSpell = resolvePreparedSpell(selectedHotbar);
        // БАГФИКС: Анимация подготовки заклинания запускалась/удерживалась при невыполненных условиях активации.
        // ПРИЧИНА: Проверялся только тип предмета в слоте, без ресурсов, КД, Ярости, немоты и брони.
        if (heldSpell != null && !FpAbilityPreconditionChecker.canPrepareSpell(player, heldSpell)) {
            heldSpell = null;
        }
        MagicSchool heldSchool = (heldSpell != null) ? heldSpell.getSchool() : null;
        FocusResolution res = resolveFocus(player, selectedHotbar);

        if (res.mode == FocusMode.NONE) {
            if (phase != Phase.IDLE) {
                clearActive();
            }
            return;
        }

        if (phase == Phase.CAST && !selectedHotbar.isEmpty() && heldSpell == null) {
            clearActive();
            return;
        }

        boolean modeChanged = (res.mode != activeMode)
                || (usesMirroredArm(res.mode) && res.focusArm != activeFocusArm);

        if (phase == Phase.CAST) {
            float castDur = getCastDuration(activeSchool, activeMode);
            float castApex = getCastApexTime(activeSchool, activeMode);
            phaseTime += dt;
            float tNorm = Mth.clamp(phaseTime / castDur, 0.0F, 1.0F);
            if (!castParticlesSpawned && tNorm >= castApex) {
                castParticlesSpawned = true;
                FpSpellVfxRenderer.spawnCastApexParticles(player, activeSchool, activeMode == FocusMode.LUTE);
            }
            if (phaseTime >= castDur) {
                if (heldSchool != null) {
                    if (heldSchool != activeSchool || modeChanged) {
                        enterPrepStart(heldSchool, res);
                    } else {
                        enterPrepLoop(heldSchool, activeMode);
                    }
                } else {
                    enterPrepEnd();
                }
            }
        } else if (heldSchool != null) {
            if (phase == Phase.IDLE || phase == Phase.PREP_END || activeSchool != heldSchool || modeChanged) {
                enterPrepStart(heldSchool, res);
            } else if (phase == Phase.PREP_START) {
                float startDur = getPrepStartDuration(activeSchool, activeMode);
                if (hasFocusItem(activeMode)) {
                    activeFocusStack = res.focusStack.copy();
                }
                phaseTime += dt;
                if (phaseTime >= startDur) {
                    enterPrepLoop(activeSchool, activeMode);
                }
            } else if (phase == Phase.PREP_LOOP) {
                float loopDur = getPrepLoopDuration(activeSchool, activeMode);
                if (hasFocusItem(activeMode)) {
                    activeFocusStack = res.focusStack.copy();
                }
                // БАГФИКС: Скачок/перезапуск позы в PREP_LOOP каждые ~1.5-2.4 с при обнулении loopTime.
                // ПРИЧИНА: Некратные полиритмические частоты (1.37, 0.73) умножались на обнуляемый loopTime,
                // из-за чего фаза скачком сбрасывалась на 90-135°. Передаём в профили монотонный continuousLoopTime.
                float step = dt * cycleSpeed;
                loopTime += step;
                continuousLoopTime += step;
                if (loopTime >= loopDur) {
                    loopTime -= loopDur;
                    rollNextLoopCycle();
                }
                phaseTime = loopTime;
            }
        } else {
            // БАГФИКС: При отмене подготовки заклинания с лютней (переключение C/Z обратно на лютню)
            // анимация мгновенно обрывалась через clearActive() без фазы PREP_END и перекладывания грифа.
            // ПРИЧИНА: Любой непустой selectedHotbar воспринимался как смена оружия, даже если это сама лютня.
            boolean returningToLute = (activeMode == FocusMode.LUTE && FpSpellLuteProfile.isLuteFocus(selectedHotbar));
            if (!selectedHotbar.isEmpty() && !returningToLute) {
                clearActive();
                return;
            }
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

        if (phase == Phase.IDLE || activeSchool == null) {
            return;
        }

        loopAmpSpring.update(dt, targetCycleAmp);
        loopRollSpring.update(dt, targetCycleRollDeg);
        blendElapsed += dt;
        blendSpring.update(dt, 1.0F);

        float pitchTiltRad = player.getXRot() * DEG2RAD;
        float noise = organicNoise(totalTime * 0.65F);

        if (activeMode == FocusMode.LUTE) {
            FpSpellLuteProfile lp = FpSpellLuteProfile.get(activeSchool);
            float tNorm = phaseNorm(lp.prepStartDuration, lp.prepLoopDuration, lp.castDuration);
            switch (phase) {
                case PREP_START -> lp.samplePrepStart(tNorm, targetLute);
                case PREP_LOOP -> lp.samplePrepLoop(continuousLoopTime, loopAmpSpring.value(), loopRollSpring.value(), noise, pitchTiltRad, targetLute);
                case CAST -> lp.sampleCast(tNorm, targetLute);
                case PREP_END -> FpSpellLuteProfile.lerpFrame(blendStartLute, HIDDEN_LUTE_LOW, FpEasing.EASE_IN_OUT_SINE.eval(tNorm), targetLute);
                default -> { }
            }
            if (phase != Phase.PREP_END && blendElapsed < BLEND_FROM_CURRENT_SEC) {
                float alpha = FpEasing.EASE_OUT_CUBIC.eval(blendElapsed / BLEND_FROM_CURRENT_SEC);
                FpSpellLuteProfile.lerpFrame(blendStartLute, targetLute, alpha, currentLute);
            } else {
                currentLute.copyFrom(targetLute);
            }
        } else if (activeMode == FocusMode.STAFF) {
            FpSpellStaffProfile sp = FpSpellStaffProfile.get(activeSchool);
            float tNorm = phaseNorm(sp.prepStartDuration, sp.prepLoopDuration, sp.castDuration);
            switch (phase) {
                case PREP_START -> sp.samplePrepStart(tNorm, targetRight, targetGrip, targetLeft);
                case PREP_LOOP -> sp.samplePrepLoop(continuousLoopTime, loopAmpSpring.value(), loopRollSpring.value(), noise, pitchTiltRad, targetRight, targetGrip, targetLeft);
                case CAST -> sp.sampleCast(tNorm, targetRight, targetGrip, targetLeft);
                case PREP_END -> {
                    float u = FpEasing.EASE_IN_OUT_SINE.eval(tNorm);
                    FpSpellSchoolProfile.slerpSample(blendStartLeft, HIDDEN_LOW, u, targetLeft);
                    FpSpellSchoolProfile.slerpSample(blendStartRight, HIDDEN_FOCUS_LOW, u, targetRight);
                    FpSpellStaffProfile.slerpGrip(blendStartGrip, ZERO_GRIP, u, targetGrip);
                }
                default -> { }
            }
            blendCurrentArms();
        } else if (activeMode == FocusMode.STAFF_ONE_HANDED) {
            FpSpellStaffOneHandProfile sop = FpSpellStaffOneHandProfile.get(activeSchool);
            float tNorm = phaseNorm(sop.prepStartDuration, sop.prepLoopDuration, sop.castDuration);
            targetLeft.copyFrom(HIDDEN_LOW);
            switch (phase) {
                case PREP_START -> sop.samplePrepStart(tNorm, targetRight, targetGrip);
                case PREP_LOOP -> sop.samplePrepLoop(continuousLoopTime, loopAmpSpring.value(), loopRollSpring.value(), noise, pitchTiltRad, targetRight, targetGrip);
                case CAST -> sop.sampleCast(tNorm, targetRight, targetGrip);
                case PREP_END -> {
                    float u = FpEasing.EASE_IN_OUT_SINE.eval(tNorm);
                    FpSpellSchoolProfile.slerpSample(blendStartRight, HIDDEN_FOCUS_LOW, u, targetRight);
                    FpSpellStaffProfile.slerpGrip(blendStartGrip, ZERO_GRIP, u, targetGrip);
                }
                default -> { }
            }
            blendCurrentArms();
        } else if (activeMode == FocusMode.ONE_HANDED) {
            FpSpellOneHandProfile op = FpSpellOneHandProfile.get(activeSchool);
            float tNorm = phaseNorm(op.prepStartDuration, op.prepLoopDuration, op.castDuration);
            targetGrip.copyFrom(ZERO_GRIP);
            targetLeft.copyFrom(HIDDEN_LOW);
            switch (phase) {
                case PREP_START -> op.samplePrepStart(tNorm, targetRight);
                case PREP_LOOP -> op.samplePrepLoop(continuousLoopTime, loopAmpSpring.value(), loopRollSpring.value(), noise, pitchTiltRad, targetRight);
                case CAST -> op.sampleCast(tNorm, targetRight);
                case PREP_END -> FpSpellSchoolProfile.slerpSample(blendStartRight, HIDDEN_LOW, FpEasing.EASE_IN_OUT_SINE.eval(tNorm), targetRight);
                default -> { }
            }
            blendCurrentArms();
        } else {
            FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(activeSchool);
            float tNorm = phaseNorm(profile.prepStartDuration, profile.prepLoopDuration, profile.castDuration);
            targetGrip.copyFrom(ZERO_GRIP);
            switch (phase) {
                case PREP_START -> profile.samplePrepStart(tNorm, targetLeft, targetRight);
                case PREP_LOOP -> profile.samplePrepLoop(continuousLoopTime, loopAmpSpring.value(), loopRollSpring.value(), noise, pitchTiltRad, targetLeft, targetRight);
                case CAST -> profile.sampleCast(tNorm, targetLeft, targetRight);
                case PREP_END -> {
                    float u = FpEasing.EASE_IN_OUT_SINE.eval(tNorm);
                    FpSpellSchoolProfile.slerpSample(blendStartLeft, HIDDEN_LOW, u, targetLeft);
                    FpSpellSchoolProfile.slerpSample(blendStartRight, HIDDEN_LOW, u, targetRight);
                }
                default -> { }
            }
            blendCurrentArms();
        }
    }

    private void blendCurrentArms() {
        if (phase != Phase.PREP_END && blendElapsed < BLEND_FROM_CURRENT_SEC) {
            float alpha = FpEasing.EASE_OUT_CUBIC.eval(blendElapsed / BLEND_FROM_CURRENT_SEC);
            FpSpellSchoolProfile.slerpSample(blendStartLeft, targetLeft, alpha, currentLeft);
            FpSpellSchoolProfile.slerpSample(blendStartRight, targetRight, alpha, currentRight);
            FpSpellStaffProfile.slerpGrip(blendStartGrip, targetGrip, alpha, currentGrip);
        } else {
            currentLeft.copyFrom(targetLeft);
            currentRight.copyFrom(targetRight);
            currentGrip.copyFrom(targetGrip);
        }
    }

    public boolean tryRenderHand(RenderHandEvent event, LocalPlayer player) {
        if (player == null || phase == Phase.IDLE || activeSchool == null || activeMode == FocusMode.NONE) {
            return false;
        }
        if (isBlockedByOtherMode(player)) {
            return false;
        }
        if (player.isUsingItem() && phase != Phase.CAST) {
            return false;
        }

        FpSpellSchoolProfile schoolProfile = FpSpellSchoolProfile.get(activeSchool);
        float tNorm = phaseNorm(
                getPrepStartDuration(activeSchool, activeMode),
                getPrepLoopDuration(activeSchool, activeMode),
                getCastDuration(activeSchool, activeMode)
        );

        // L1 дыхание + L2 ходьба + L3a отставание от мыши (камера строго 0.0°!)
        float breathX = Mth.sin(totalTime * 1.35F) * 0.005F;
        float breathY = Mth.cos(totalTime * 2.15F + 0.45F) * 0.006F;
        float walkX = Mth.cos(walkPhase) * 0.012F * walkAmp;
        float walkY = Math.abs(Mth.sin(walkPhase)) * 0.014F * walkAmp;
        float procX = breathX + walkX;
        float offY = breathY - walkY + landingYSpring.value();
        float swayYaw = swayYawSpring.value();
        float swayPitch = swayPitchSpring.value() + landingPitchSpring.value();

        float vfxIntensity = schoolProfile.sampleVfxIntensity(phase, tNorm);
        float castSurge = 0.0F;
        if (phase == Phase.CAST) {
            if (isCalmCast(activeSchool, activeMode)) {
                castSurge = Mth.sin(tNorm * Mth.PI) * 0.55F;
            } else {
                castSurge = tNorm < 0.34F
                        ? FpEasing.EASE_OUT_EXPO.eval(tNorm / 0.34F)
                        : Math.max(0.0F, 1.0F - FpEasing.EASE_OUT_CUBIC.eval((tNorm - 0.34F) / 0.66F));
            }
        }

        PoseStack ps = event.getPoseStack();

        // Одноручный режим с посохом/жезлом: занятая вторая рука не участвует и рендерится штатно
        if (activeMode == FocusMode.STAFF_ONE_HANDED) {
            if (activeFocusStack.isEmpty()) {
                return false;
            }
            InteractionHand focusHand = (activeFocusArm == player.getMainArm())
                    ? InteractionHand.MAIN_HAND
                    : InteractionHand.OFF_HAND;
            if (event.getHand() != focusHand) {
                return false;
            }
            event.setCanceled(true);
            ps.pushPose();
            renderStaffFocusArmAndVfx(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
            ps.popPose();
            return true;
        }

        // Одноручный режим: занятая рука НЕ трогается и рендерится ванильно / FpHandRenderHandler!
        if (activeMode == FocusMode.ONE_HANDED) {
            InteractionHand castHand = (activeFocusArm == player.getMainArm())
                    ? InteractionHand.MAIN_HAND
                    : InteractionHand.OFF_HAND;
            if (castHand == InteractionHand.MAIN_HAND) {
                if (event.getHand() != InteractionHand.MAIN_HAND) {
                    return false;
                }
                event.setCanceled(true);
                ps.pushPose();
                renderOneHandedScene(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
                ps.popPose();
                return true;
            } else {
                // ФИКС ВАНИЛЬНОГО ПОВЕДЕНИЯ: ItemInHandRenderer не вызывает RenderHandEvent для пустой OFF_HAND.
                // Поэтому рисуем свободную левую/правую кастующую руку в проходе MAIN_HAND и возвращаем false
                // БЕЗ отмены event, чтобы занятая основная рука (меч/щит/факел/инструмент) отрендерилась штатно.
                if (event.getHand() == InteractionHand.MAIN_HAND) {
                    ps.pushPose();
                    renderOneHandedScene(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
                    ps.popPose();
                }
                return false;
            }
        }

        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return true;
        }

        ps.pushPose();

        if (activeMode == FocusMode.LUTE && !activeFocusStack.isEmpty()) {
            renderLuteFocusScene(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
        } else if (activeMode == FocusMode.STAFF && !activeFocusStack.isEmpty()) {
            renderStaffFocusScene(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
        } else {
            renderBareHandsScene(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
        }

        ps.popPose();
        return true;
    }

    private void renderOneHandedScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpSpellSchoolProfile schoolProfile,
            float procX, float offY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge) {
        // Простое горизонтальное отражение: castArm = RIGHT (+1) или LEFT (-1).
        float castSide = (activeFocusArm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, activeFocusArm,
                currentRight.x + castSide * procX, currentRight.y + offY, currentRight.z,
                currentRight.pitch + swayPitch, currentRight.yaw + castSide * swayYaw,
                currentRight.roll, currentRight.pronation, currentRight.scale
        );

        float vfxX = castSide * (currentRight.x - 0.08F) + procX;
        float vfxY = currentRight.y + offY + 0.06F;
        float vfxZ = currentRight.z - 0.10F;
        FpSpellVfxRenderer.render(
                ps, event.getMultiBufferSource(), schoolProfile,
                vfxX, vfxY, vfxZ, totalTime, vfxIntensity, castSurge
        );
    }

    private void renderBareHandsScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpSpellSchoolProfile schoolProfile,
            float procX, float offY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge) {
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, HumanoidArm.LEFT,
                currentLeft.x - procX, currentLeft.y + offY, currentLeft.z,
                currentLeft.pitch + swayPitch, currentLeft.yaw - swayYaw,
                currentLeft.roll, currentLeft.pronation, currentLeft.scale
        );
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, HumanoidArm.RIGHT,
                currentRight.x + procX, currentRight.y + offY, currentRight.z,
                currentRight.pitch + swayPitch, currentRight.yaw + swayYaw,
                currentRight.roll, currentRight.pronation, currentRight.scale
        );

        float midX = ((-currentLeft.x + currentRight.x) * 0.5F) + procX;
        float midY = ((currentLeft.y + currentRight.y) * 0.5F) + offY + 0.03F;
        float midZ = ((currentLeft.z + currentRight.z) * 0.5F) - 0.06F;
        FpSpellVfxRenderer.render(
                ps, event.getMultiBufferSource(), schoolProfile,
                midX, midY, midZ, totalTime, vfxIntensity, castSurge
        );
    }

    private void renderStaffFocusScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpSpellSchoolProfile schoolProfile,
            float procX, float offY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge) {
        float focusSide = (activeFocusArm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        HumanoidArm freeArm = activeFocusArm.getOpposite();

        renderStaffFocusArmAndVfx(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);

        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, freeArm,
                currentLeft.x - focusSide * procX, currentLeft.y + offY, currentLeft.z,
                currentLeft.pitch + swayPitch, currentLeft.yaw - focusSide * swayYaw,
                currentLeft.roll, currentLeft.pronation, currentLeft.scale
        );
    }

    private void renderStaffFocusArmAndVfx(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpSpellSchoolProfile schoolProfile,
            float procX, float offY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge) {
        // Простое горизонтальное отражение: focusArm = RIGHT (+1) или LEFT (-1)
        float focusSide = (activeFocusArm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;

        float fx = currentRight.x + focusSide * procX;
        float fy = currentRight.y + offY;
        float fz = currentRight.z;
        float fPitch = currentRight.pitch + swayPitch;
        float fYaw = currentRight.yaw + focusSide * swayYaw;
        float fRoll = currentRight.roll;

        ps.pushPose();
        ps.translate(focusSide * fx, fy, fz);
        ps.translate(0.0F, -0.18F, 0.28F);
        ps.mulPose(Axis.YP.rotationDegrees(focusSide * fYaw));
        ps.mulPose(Axis.XP.rotationDegrees(fPitch));
        ps.mulPose(Axis.ZP.rotationDegrees(focusSide * fRoll));
        ps.translate(0.0F, 0.18F, -0.28F);

        FpArmRenderer.renderHandheldArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, activeFocusArm, currentRight.pronation
        );

        ps.pushPose();
        ps.translate(focusSide * FpArmRenderer.HANDHELD_HILT_X, FpArmRenderer.HANDHELD_HILT_Y, FpArmRenderer.HANDHELD_HILT_Z);
        ps.mulPose(Axis.YP.rotationDegrees(focusSide * currentGrip.ry));
        ps.mulPose(Axis.XP.rotationDegrees(currentGrip.rx));
        ps.mulPose(Axis.ZP.rotationDegrees(focusSide * currentGrip.rz));
        ps.translate(-focusSide * FpArmRenderer.HANDHELD_HILT_X, -FpArmRenderer.HANDHELD_HILT_Y, -FpArmRenderer.HANDHELD_HILT_Z);

        ItemDisplayContext ctx = (activeFocusArm == HumanoidArm.RIGHT)
                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        Minecraft.getInstance().getItemRenderer().renderStatic(
                player, activeFocusStack, ctx, activeFocusArm == HumanoidArm.LEFT,
                ps, event.getMultiBufferSource(), player.level(),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY,
                player.getId() + ctx.ordinal()
        );
        ps.popPose();
        ps.popPose();

        matrixScratch.identity()
                .translate(focusSide * fx, fy, fz)
                .translate(0.0F, -0.18F, 0.28F)
                .rotateY(focusSide * fYaw * DEG2RAD)
                .rotateX(fPitch * DEG2RAD)
                .rotateZ(focusSide * fRoll * DEG2RAD)
                .translate(0.0F, 0.18F, -0.28F)
                .translate(focusSide * FpArmRenderer.HANDHELD_HILT_X, FpArmRenderer.HANDHELD_HILT_Y, FpArmRenderer.HANDHELD_HILT_Z)
                .rotateY(focusSide * currentGrip.ry * DEG2RAD)
                .rotateX(currentGrip.rx * DEG2RAD)
                .rotateZ(focusSide * currentGrip.rz * DEG2RAD)
                .translate(-focusSide * FpArmRenderer.HANDHELD_HILT_X, -FpArmRenderer.HANDHELD_HILT_Y, -FpArmRenderer.HANDHELD_HILT_Z);

        FpSpellStaffProfile.writeTipOffsetLocal(activeFocusStack, vecA);
        vecB.set(focusSide * vecA.x, vecA.y, vecA.z);
        matrixScratch.transformPosition(vecB);

        FpSpellVfxRenderer.render(
                ps, event.getMultiBufferSource(), schoolProfile,
                vecB.x, vecB.y, vecB.z, totalTime, vfxIntensity, castSurge
        );
    }

    private void renderLuteFocusScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpSpellSchoolProfile schoolProfile,
            float procX, float offY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge) {
        // БАГФИКС: При отмене подготовки заклинания с лютней обе руки оставались на струнах и уходили вниз.
        // ПРИЧИНА: PREP_END не использовал общий CALM-переход перекладывания грифа из рук в руки.
        if (phase == Phase.PREP_END) {
            float u = Mth.clamp(phaseTime / getPrepEndDuration(), 0.0F, 1.0F);
            float equipDrop = event.getEquipProgress() * -0.42F;
            FpSpellLuteProfile.renderLuteNeckHandoffFromFrame(
                    ps, event.getMultiBufferSource(), event.getPackedLight(),
                    player, activeFocusStack, activeFocusArm,
                    blendStartLute, swayYaw, swayPitch,
                    u, luteReturnToIdleOnEnd,
                    procX, offY, swayPitch * 0.45F, 0.0F, equipDrop, vecA
            );
            float fade = 1.0F - u;
            if (vfxIntensity * fade > 0.01F) {
                FpSpellVfxRenderer.render(
                        ps, event.getMultiBufferSource(), schoolProfile,
                        vecA.x, vecA.y, vecA.z, totalTime, vfxIntensity * fade, castSurge
                );
            }
            return;
        }

        // Лёгкий демпфированный сдвиг (0.20F), чтобы лютня не болталась отдельно от рук во время игры
        float ox = currentLute.originX + procX * 0.20F;
        float oy = currentLute.originY + offY * 0.20F;
        float oz = currentLute.originZ;
        float scale = currentLute.scale;

        luteRotScratch.identity()
                .rotateY((currentLute.bodyYawDeg + swayYaw * 0.18F) * DEG2RAD)
                .rotateZ(currentLute.bodyRollDeg * DEG2RAD)
                .rotateX((currentLute.bodyPitchDeg + swayPitch * 0.18F) * DEG2RAD)
                .rotateY(180.0F * DEG2RAD);

        // 1. Отрисовка 3D-лютни через ItemDisplayContext.NONE (чистые координаты lute_3d.json)
        ps.pushPose();
        ps.translate(ox, oy, oz);
        ps.mulPose(luteRotScratch);
        ps.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                player, activeFocusStack, ItemDisplayContext.NONE, false,
                ps, event.getMultiBufferSource(), player.level(),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY,
                player.getId()
        );
        ps.popPose();

        // 2. Живые якоря на самой модели лютни (обе руки жёстко привязаны к корпусу!)
        matrixScratch.identity().translation(ox, oy, oz).rotate(luteRotScratch).scale(scale);
        Vector3f neckCam = matrixScratch.transformPosition(vecA.set(FpSpellLuteProfile.NECK_GRIP_LOCAL));
        Vector3f stringsCam = matrixScratch.transformPosition(vecB.set(FpSpellLuteProfile.STRINGS_LOCAL));
        Vector3f stringsNorm = luteRotScratch.transform(vecC.set(0.0F, 0.0F, 1.0F)).normalize();
        Vector3f acrossStrings = luteRotScratch.transform(vecD.set(1.0F, 0.0F, 0.0F)).normalize();
        Vector3f alongNeckDir = luteRotScratch.transform(vecE.set(0.0F, 1.0F, 0.0F)).normalize();

        // 3. Левая рука строго на грифе (небольшой сдвиг по ладам вдоль оси грифа)
        float leftX = neckCam.x + alongNeckDir.x * currentLute.leftFretShift;
        float leftY = neckCam.y + alongNeckDir.y * currentLute.leftFretShift;
        float leftZ = neckCam.z + alongNeckDir.z * currentLute.leftFretShift;
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(), player,
                HumanoidArm.LEFT, -leftX, leftY, leftZ,
                -52.0F + currentLute.leftPitchOff, 28.0F,
                -10.0F + currentLute.leftRollOff, -35.0F, 0.80F
        );

        // 4. Правая рука играет/бьёт по струнам (идентично системе координат FpLuteController)
        float strumX = stringsCam.x + currentLute.depth * stringsNorm.x + currentLute.across * acrossStrings.x + currentLute.alongNeck * alongNeckDir.x + 0.03F;
        float strumY = stringsCam.y + currentLute.depth * stringsNorm.y + currentLute.across * acrossStrings.y + currentLute.alongNeck * alongNeckDir.y + 0.015F + Math.abs(currentLute.across) * 0.14F;
        float strumZ = stringsCam.z + currentLute.depth * stringsNorm.z + currentLute.across * acrossStrings.z + currentLute.alongNeck * alongNeckDir.z;
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(), player,
                HumanoidArm.RIGHT, strumX, strumY, strumZ,
                -58.0F + currentLute.pitchOff, 36.0F + currentLute.yawOff,
                16.0F + currentLute.rollOff, 20.0F + currentLute.pronOff, 0.80F
        );

        // 5. Светящийся 3D-эффект школы прямо перед розеткой лютни
        float vfxX = stringsCam.x + stringsNorm.x * 0.14F;
        float vfxY = stringsCam.y + stringsNorm.y * 0.14F;
        float vfxZ = stringsCam.z + stringsNorm.z * 0.14F;
        FpSpellVfxRenderer.render(
                ps, event.getMultiBufferSource(), schoolProfile,
                vfxX, vfxY, vfxZ, totalTime, vfxIntensity, castSurge
        );
    }

    private void enterPrepStart(MagicSchool school, FocusResolution res) {
        if (res.mode == FocusMode.LUTE) {
            snapshotLute(phase == Phase.IDLE || activeMode != FocusMode.LUTE ? HIDDEN_LUTE_LOW : currentLute);
        } else if (res.mode == FocusMode.STAFF || res.mode == FocusMode.STAFF_ONE_HANDED) {
            snapshotArms(
                    phase == Phase.IDLE || activeMode == FocusMode.LUTE ? HIDDEN_LOW : currentLeft,
                    phase == Phase.IDLE || activeMode == FocusMode.LUTE ? HIDDEN_FOCUS_LOW : currentRight,
                    phase == Phase.IDLE || activeMode == FocusMode.LUTE ? ZERO_GRIP : currentGrip
            );
        } else {
            snapshotArms(
                    phase == Phase.IDLE || activeMode == FocusMode.LUTE ? HIDDEN_LOW : currentLeft,
                    phase == Phase.IDLE || activeMode == FocusMode.LUTE ? HIDDEN_LOW : currentRight,
                    ZERO_GRIP
            );
        }
        activeSchool = school;
        activeMode = res.mode;
        activeFocusArm = res.focusArm;
        activeFocusStack = hasFocusItem(res.mode) ? res.focusStack.copy() : ItemStack.EMPTY;

        phase = Phase.PREP_START;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        continuousLoopTime = 0.0F;
        blendSpring.reconfigure(5.4F, 0.58F, 1.30F);
        blendSpring.reset(0.0F);
    }

    private void enterPrepLoop(MagicSchool school, FocusMode mode) {
        if (mode == FocusMode.LUTE) {
            snapshotLute(currentLute);
        } else {
            snapshotArms(currentLeft, currentRight, currentGrip);
        }
        activeSchool = school;
        activeMode = mode;
        phase = Phase.PREP_LOOP;
        loopTime = 0.0F;
        continuousLoopTime = 0.0F;
        phaseTime = 0.0F;
        blendSpring.reconfigure(2.8F, 0.84F, 0.15F);
        blendSpring.reset(1.0F);
        rollNextLoopCycle();
    }

    private float getPrepEndDuration() {
        return (activeMode == FocusMode.LUTE && !activeFocusStack.isEmpty())
                ? LUTE_PREP_END_SEC
                : PREP_END_SEC;
    }

    private void enterPrepEnd() {
        luteReturnToIdleOnEnd = false;
        if (activeMode == FocusMode.LUTE) {
            snapshotLute(currentLute);
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                int activeLayout = HotbarLayoutManager.getActiveLayout(player);
                ItemStack selectedHotbar = player.getInventory().getSelected();
                ItemStack physicalMain = (activeLayout != 0) ? player.getMainHandItem() : selectedHotbar;
                ItemStack physicalOff = player.getOffhandItem();
                luteReturnToIdleOnEnd = FpSpellLuteProfile.isLuteFocus(physicalMain)
                        || FpSpellLuteProfile.isLuteFocus(physicalOff);
            }
        } else {
            snapshotArms(currentLeft, currentRight, currentGrip);
        }
        phase = Phase.PREP_END;
        phaseTime = 0.0F;
        blendSpring.reconfigure(2.8F, 0.86F, 0.12F);
        blendSpring.reset(1.0F);
    }

    private void snapshotArms(ArmSample left, ArmSample right, GripSample grip) {
        blendStartLeft.copyFrom(left);
        blendStartRight.copyFrom(right);
        blendStartGrip.copyFrom(grip);
        blendElapsed = 0.0F;
    }

    private void snapshotLute(LuteFrame lute) {
        blendStartLute.copyFrom(lute);
        blendElapsed = 0.0F;
    }

    private void clearActive() {
        phase = Phase.IDLE;
        activeSchool = null;
        activeMode = FocusMode.NONE;
        activeFocusStack = ItemStack.EMPTY;
        luteReturnToIdleOnEnd = false;
    }

    private float phaseNorm(float startDur, float loopDur, float castDur) {
        return switch (phase) {
            case PREP_START -> Mth.clamp(phaseTime / startDur, 0.0F, 1.0F);
            case PREP_LOOP -> Mth.clamp(loopTime / loopDur, 0.0F, 1.0F);
            case CAST -> Mth.clamp(phaseTime / castDur, 0.0F, 1.0F);
            case PREP_END -> Mth.clamp(phaseTime / getPrepEndDuration(), 0.0F, 1.0F);
            default -> 0.0F;
        };
    }

    private static boolean hasFocusItem(FocusMode mode) {
        return mode == FocusMode.STAFF || mode == FocusMode.STAFF_ONE_HANDED || mode == FocusMode.LUTE;
    }

    private static boolean usesMirroredArm(FocusMode mode) {
        return mode == FocusMode.STAFF || mode == FocusMode.STAFF_ONE_HANDED || mode == FocusMode.ONE_HANDED;
    }

    private static boolean isCalmCast(MagicSchool school, FocusMode mode) {
        return switch (mode) {
            case LUTE -> FpSpellLuteProfile.get(school).calmCast;
            case STAFF -> FpSpellStaffProfile.get(school).calmCast;
            case STAFF_ONE_HANDED -> FpSpellStaffOneHandProfile.get(school).calmCast;
            case ONE_HANDED -> FpSpellOneHandProfile.get(school).calmCast;
            default -> FpSpellSchoolProfile.get(school).calmCast;
        };
    }

    private static float getPrepStartDuration(MagicSchool school, FocusMode mode) {
        return switch (mode) {
            case LUTE -> FpSpellLuteProfile.get(school).prepStartDuration;
            case STAFF -> FpSpellStaffProfile.get(school).prepStartDuration;
            case STAFF_ONE_HANDED -> FpSpellStaffOneHandProfile.get(school).prepStartDuration;
            case ONE_HANDED -> FpSpellOneHandProfile.get(school).prepStartDuration;
            default -> FpSpellSchoolProfile.get(school).prepStartDuration;
        };
    }

    private static float getPrepLoopDuration(MagicSchool school, FocusMode mode) {
        return switch (mode) {
            case LUTE -> FpSpellLuteProfile.get(school).prepLoopDuration;
            case STAFF -> FpSpellStaffProfile.get(school).prepLoopDuration;
            case STAFF_ONE_HANDED -> FpSpellStaffOneHandProfile.get(school).prepLoopDuration;
            case ONE_HANDED -> FpSpellOneHandProfile.get(school).prepLoopDuration;
            default -> FpSpellSchoolProfile.get(school).prepLoopDuration;
        };
    }

    private static float getCastDuration(MagicSchool school, FocusMode mode) {
        return switch (mode) {
            case LUTE -> FpSpellLuteProfile.get(school).castDuration;
            case STAFF -> FpSpellStaffProfile.get(school).castDuration;
            case STAFF_ONE_HANDED -> FpSpellStaffOneHandProfile.get(school).castDuration;
            case ONE_HANDED -> FpSpellOneHandProfile.get(school).castDuration;
            default -> FpSpellSchoolProfile.get(school).castDuration;
        };
    }

    private static float getCastApexTime(MagicSchool school, FocusMode mode) {
        return switch (mode) {
            case LUTE -> FpSpellLuteProfile.get(school).castApexTime;
            case STAFF -> FpSpellStaffProfile.get(school).castApexTime;
            case STAFF_ONE_HANDED -> FpSpellStaffOneHandProfile.get(school).castApexTime;
            case ONE_HANDED -> FpSpellOneHandProfile.get(school).castApexTime;
            default -> FpSpellSchoolProfile.get(school).castApexTime;
        };
    }

    private void rollNextLoopCycle() {
        cycleSpeed = 0.92F + loopRng.nextFloat() * 0.16F;
        targetCycleAmp = 0.86F + loopRng.nextFloat() * 0.28F;
        targetCycleRollDeg = -2.4F + loopRng.nextFloat() * 4.8F;
    }

    private static float organicNoise(float x) {
        return 0.55F * Mth.sin(x)
                + 0.30F * Mth.sin(2.31F * x + 1.1F)
                + 0.15F * Mth.sin(3.73F * x + 2.4F);
    }

    private record FocusResolution(FocusMode mode, HumanoidArm focusArm, ItemStack focusStack) {
        static final FocusResolution NONE = new FocusResolution(FocusMode.NONE, HumanoidArm.RIGHT, ItemStack.EMPTY);
        static final FocusResolution BARE = new FocusResolution(FocusMode.BARE_HANDS, HumanoidArm.RIGHT, ItemStack.EMPTY);
    }

    /**
     * Определяет режим по физическим предметам в обеих руках (учитывая раскладки C/Z):
     * 1. обе пустые -> BARE_HANDS
     * 2. посох/жезл + пустая -> STAFF (зеркалируется RIGHT <-> LEFT)
     * 3. лютня + пустая -> LUTE (обе руки всегда на лютне)
     * 4. посох/жезл + занятая вторая рука -> STAFF_ONE_HANDED (только рука с фокусировкой, RIGHT <-> LEFT)
     * 5. не-фокусировка + пустая -> ONE_HANDED (кастует только свободная рука, RIGHT <-> LEFT)
     * 6. обе заняты не-посохами -> NONE (не вмешиваемся в рендер экипированных предметов)
     */
    private static FocusResolution resolveFocus(LocalPlayer player, ItemStack selectedHotbar) {
        int activeLayout = HotbarLayoutManager.getActiveLayout(player);
        ItemStack physicalMain = (activeLayout != 0)
                ? player.getMainHandItem()
                : (isHotbarSpellItem(selectedHotbar) ? ItemStack.EMPTY : selectedHotbar);
        ItemStack physicalOff = player.getOffhandItem();

        boolean rightIsMain = (player.getMainArm() == HumanoidArm.RIGHT);
        ItemStack rightItem = rightIsMain ? physicalMain : physicalOff;
        ItemStack leftItem = rightIsMain ? physicalOff : physicalMain;

        if (rightItem.isEmpty() && leftItem.isEmpty()) {
            return FocusResolution.BARE;
        }
        boolean rightStaff = FpSpellStaffProfile.isStaffFocus(rightItem);
        boolean leftStaff = FpSpellStaffProfile.isStaffFocus(leftItem);
        if (rightStaff && leftItem.isEmpty()) {
            return new FocusResolution(FocusMode.STAFF, HumanoidArm.RIGHT, rightItem);
        }
        if (leftStaff && rightItem.isEmpty()) {
            return new FocusResolution(FocusMode.STAFF, HumanoidArm.LEFT, leftItem);
        }
        if (FpSpellLuteProfile.isLuteFocus(rightItem) && leftItem.isEmpty()) {
            return new FocusResolution(FocusMode.LUTE, HumanoidArm.RIGHT, rightItem);
        }
        if (FpSpellLuteProfile.isLuteFocus(leftItem) && rightItem.isEmpty()) {
            return new FocusResolution(FocusMode.LUTE, HumanoidArm.LEFT, leftItem);
        }
        if (rightStaff && leftStaff) {
            HumanoidArm mainArm = player.getMainArm();
            return new FocusResolution(FocusMode.STAFF_ONE_HANDED, mainArm, mainArm == HumanoidArm.RIGHT ? rightItem : leftItem);
        }
        if (rightStaff) {
            return new FocusResolution(FocusMode.STAFF_ONE_HANDED, HumanoidArm.RIGHT, rightItem);
        }
        if (leftStaff) {
            return new FocusResolution(FocusMode.STAFF_ONE_HANDED, HumanoidArm.LEFT, leftItem);
        }
        if (rightItem.isEmpty()) {
            return new FocusResolution(FocusMode.ONE_HANDED, HumanoidArm.RIGHT, ItemStack.EMPTY);
        }
        if (leftItem.isEmpty()) {
            return new FocusResolution(FocusMode.ONE_HANDED, HumanoidArm.LEFT, ItemStack.EMPTY);
        }
        return FocusResolution.NONE;
    }

    private static boolean isBlockedByOtherMode(LocalPlayer player) {
        return player.isScoping()
                || player.isInvisible()
                || ClientMageHandController.isActive()
                || ClientDeathSaveData.active
                || !player.getPersistentData().getString("ActiveWildShape").isEmpty();
    }

    private static boolean isHotbarSpellItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(ModItems.SPELL_SCROLL.get())
                || stack.is(ModItems.FIREBALL_SCROLL.get())
                || stack.is(ModItems.MAGIC_MISSILE_SCROLL.get())
                || stack.is(ModItems.MISTY_STEP_SCROLL.get())
                || stack.is(ModItems.FIREBOLT_SCROLL.get())
                || stack.is(ModItems.SCORCHING_RAY_SCROLL.get());
    }

    private static Spell resolvePreparedSpell(ItemStack stack) {
        if (!isHotbarSpellItem(stack)) {
            return null;
        }
        String id = SpellScrollHelper.extractAbilityId(stack);
        if (id.isEmpty()) {
            return null;
        }
        Spell spell = SpellRegistry.getSpell(id);
        return isEligibleSpell(spell) ? spell : null;
    }

    private static boolean isEligibleSpell(Spell spell) {
        if (spell == null || spell.getSchool() == null) {
            return false;
        }
        if (spell instanceof FeatureSpell) {
            return false;
        }
        // БАГФИКС: Классовые способности Жреца и Друида (turn_undead, preserve_life, druid_recovery и др.)
        // наследуют Spell напрямую, из-за чего FpSpellCastController перехватывал их как школьные заклинания
        // с разделением по фокусировке вместо FpClassAbilityController.
        // ПРИЧИНА: Проверялись только FeatureSpell и DataDrivenSpell.isFeatureLike(), без учёта FpClassAbilityProfile.
        if (FpClassAbilityProfile.hasProfile(spell.getId())) {
            return false;
        }
        return !(spell instanceof DataDrivenSpell dd && dd.isFeatureLike());
    }

    public void reset() {
        clearActive();
        activeFocusArm = HumanoidArm.RIGHT;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        continuousLoopTime = 0.0F;
        totalTime = 0.0F;
        castParticlesSpawned = false;
        blendElapsed = 1.0F;
        targetCycleAmp = 1.0F;
        targetCycleRollDeg = 0.0F;
        cycleSpeed = 1.0F;
        blendSpring.reset(1.0F);
        swayYawSpring.reset(0.0F);
        swayPitchSpring.reset(0.0F);
        landingYSpring.reset(0.0F);
        landingPitchSpring.reset(0.0F);
        loopAmpSpring.reset(1.0F);
        loopRollSpring.reset(0.0F);
        currentLeft.copyFrom(HIDDEN_LOW);
        currentRight.copyFrom(HIDDEN_LOW);
        currentGrip.copyFrom(ZERO_GRIP);
        currentLute.copyFrom(HIDDEN_LUTE_LOW);
        initialized = false;
        prevYaw = 0.0F;
        prevPitch = 0.0F;
        wasOnGround = true;
        lastVy = 0.0F;
        walkPhase = 0.0F;
        walkAmp = 0.0F;
    }
}
