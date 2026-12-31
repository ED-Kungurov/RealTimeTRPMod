package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.ClientDeathSaveData;
import com.dndmod.dndmod.client.ClientMageHandController;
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
import org.joml.Vector3f;

import java.util.Random;

/**
 * Контроллер двуручных анимаций каста и подготовки заклинаний от первого лица для всех 8 школ магии.
 * Поддерживает два режима (стандарт Punchy! 2.5+ / 2.6, строго Camera Lock 0.0°):
 * 1. Без фокусировки: две видимые 3D-руки игрока + светящиеся 3D-эффекты школы между ладонями.
 * 2. С посохом/жезлом-фокусировкой в одной руке и пустой второй рукой: рука с фокусировкой + реальный
 *    предмет с каналом itemgrip + свободная 3D-рука + VFX на наконечнике. Полное зеркалирование RIGHT <-> LEFT.
 *    Лютня барда (LuteItem) намеренно исключена.
 */
public final class FpSpellCastController {

    private static final FpSpellCastController INSTANCE = new FpSpellCastController();

    public static FpSpellCastController get() {
        return INSTANCE;
    }

    private static final float DEG2RAD = (float) (Math.PI / 180.0);
    private static final float BLEND_FROM_CURRENT_SEC = 0.075F;
    private static final float PREP_END_SEC = 0.24F;
    private static final ArmSample HIDDEN_LOW = new ArmSample(0.48F, -0.56F, -0.60F, -78.0F, 8.0F, -22.0F, -10.0F, 0.78F);
    private static final ArmSample HIDDEN_FOCUS_LOW = new ArmSample(0.48F, -0.56F, -0.64F, -16.0F, -10.0F, -8.0F, -8.0F, 0.86F);
    private static final GripSample ZERO_GRIP = new GripSample(0.0F, 0.0F, 0.0F);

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
    private boolean activeStaffMode = false;
    private HumanoidArm activeFocusArm = HumanoidArm.RIGHT;
    private ItemStack activeFocusStack = ItemStack.EMPTY;

    private float phaseTime = 0.0F;
    private float loopTime = 0.0F;
    private float totalTime = 0.0F;
    private boolean castParticlesSpawned = false;

    // Снимки поз для startFromCurrent (bare hands: left/right; staff mode: focus=right/free=left канонически)
    private final ArmSample currentLeft = new ArmSample();
    private final ArmSample currentRight = new ArmSample();
    private final ArmSample blendStartLeft = new ArmSample();
    private final ArmSample blendStartRight = new ArmSample();
    private final ArmSample targetLeft = new ArmSample();
    private final ArmSample targetRight = new ArmSample();

    private final GripSample currentGrip = new GripSample();
    private final GripSample blendStartGrip = new GripSample();
    private final GripSample targetGrip = new GripSample();

    private final Matrix4f tipMatrixScratch = new Matrix4f();
    private final Vector3f tipLocalScratch = new Vector3f();
    private final Vector3f tipCamScratch = new Vector3f();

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
        ItemStack selectedHotbar = (player != null) ? player.getInventory().getSelected() : ItemStack.EMPTY;
        StaffResolution res = (player != null) ? resolveStaffFocus(player, selectedHotbar) : StaffResolution.NONE;

        MagicSchool school = spell.getSchool();
        boolean useStaff = res.staffMode;
        boolean switchingMode = (useStaff != activeStaffMode) || (useStaff && res.focusArm != activeFocusArm);

        if (useStaff) {
            FpSpellStaffProfile staffProfile = FpSpellStaffProfile.get(school);
            if (phase == Phase.IDLE || switchingMode) {
                snapshotForTransition(staffProfile.prepFree, staffProfile.prepFocus, staffProfile.prepGrip);
            } else {
                snapshotForTransition(currentLeft, currentRight, currentGrip);
            }
            activeStaffMode = true;
            activeFocusArm = res.focusArm;
            activeFocusStack = res.focusStack.copy();
        } else {
            FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(school);
            if (phase == Phase.IDLE || switchingMode) {
                snapshotForTransition(profile.prepLeft, profile.prepRight, ZERO_GRIP);
            } else {
                snapshotForTransition(currentLeft, currentRight, ZERO_GRIP);
            }
            activeStaffMode = false;
            activeFocusStack = ItemStack.EMPTY;
        }

        activeSchool = school;
        phase = Phase.CAST;
        phaseTime = 0.0F;
        castParticlesSpawned = false;

        boolean calmCast = useStaff ? FpSpellStaffProfile.get(school).calmCast : FpSpellSchoolProfile.get(school).calmCast;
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
                phase = Phase.IDLE;
                activeSchool = null;
                activeStaffMode = false;
                activeFocusStack = ItemStack.EMPTY;
            }
            return;
        }

        // ФИКС БАГА (не срабатывала подготовка и обрывался каст заклинаний на раскладках C/Z):
        // ПРИЧИНА СБОЯ: PlayerMixin.onGetItemBySlot(EquipmentSlot.MAINHAND) при activeLayout != 0 перенаправляет
        // player.getMainHandItem() на предмет из раскладки 0 (например, посох или пустой слот), поэтому
        // ранее resolvePreparedSpell(player.getMainHandItem()) не видел свитки заклинаний на хотбарах C и Z.
        // РЕШЕНИЕ: Выбранное заклинание всегда читается из активного слота хотбара player.getInventory().getSelected().
        ItemStack selectedHotbar = player.getInventory().getSelected();
        Spell heldSpell = resolvePreparedSpell(selectedHotbar);
        MagicSchool heldSchool = (heldSpell != null) ? heldSpell.getSchool() : null;
        StaffResolution res = resolveStaffFocus(player, selectedHotbar);

        // Если во время каста игрок явно переключился на не-заклинательный предмет — сразу освобождаем руку
        if (phase == Phase.CAST && !selectedHotbar.isEmpty() && heldSpell == null) {
            phase = Phase.IDLE;
            activeSchool = null;
            activeStaffMode = false;
            activeFocusStack = ItemStack.EMPTY;
            return;
        }

        // Обновление режима фокусировки и зеркалирования в реальном времени (при PREP_START/PREP_LOOP)
        if (phase == Phase.CAST) {
            float castDur = activeStaffMode
                    ? FpSpellStaffProfile.get(activeSchool).castDuration
                    : FpSpellSchoolProfile.get(activeSchool).castDuration;
            float castApex = activeStaffMode
                    ? FpSpellStaffProfile.get(activeSchool).castApexTime
                    : FpSpellSchoolProfile.get(activeSchool).castApexTime;
            phaseTime += dt;
            float tNorm = Mth.clamp(phaseTime / castDur, 0.0F, 1.0F);
            if (!castParticlesSpawned && tNorm >= castApex) {
                castParticlesSpawned = true;
                FpSpellVfxRenderer.spawnCastApexParticles(player, activeSchool);
            }
            if (phaseTime >= castDur) {
                if (heldSchool != null) {
                    if (heldSchool != activeSchool || res.staffMode != activeStaffMode || (res.staffMode && res.focusArm != activeFocusArm)) {
                        enterPrepStart(heldSchool, res);
                    } else {
                        enterPrepLoop(heldSchool, activeStaffMode);
                    }
                } else {
                    enterPrepEnd();
                }
            }
        } else if (heldSchool != null) {
            boolean modeChanged = (res.staffMode != activeStaffMode) || (res.staffMode && res.focusArm != activeFocusArm);
            if (phase == Phase.IDLE || phase == Phase.PREP_END || activeSchool != heldSchool || modeChanged) {
                enterPrepStart(heldSchool, res);
            } else if (phase == Phase.PREP_START) {
                float startDur = activeStaffMode
                        ? FpSpellStaffProfile.get(activeSchool).prepStartDuration
                        : FpSpellSchoolProfile.get(activeSchool).prepStartDuration;
                if (activeStaffMode) {
                    activeFocusStack = res.focusStack.copy();
                }
                phaseTime += dt;
                if (phaseTime >= startDur) {
                    enterPrepLoop(activeSchool, activeStaffMode);
                }
            } else if (phase == Phase.PREP_LOOP) {
                float loopDur = activeStaffMode
                        ? FpSpellStaffProfile.get(activeSchool).prepLoopDuration
                        : FpSpellSchoolProfile.get(activeSchool).prepLoopDuration;
                if (activeStaffMode) {
                    activeFocusStack = res.focusStack.copy();
                }
                loopTime += dt * cycleSpeed;
                if (loopTime >= loopDur) {
                    loopTime -= loopDur;
                    rollNextLoopCycle();
                }
                phaseTime = loopTime;
            }
        } else {
            if (!selectedHotbar.isEmpty()) {
                phase = Phase.IDLE;
                activeSchool = null;
                activeStaffMode = false;
                activeFocusStack = ItemStack.EMPTY;
                return;
            }
            if (phase == Phase.PREP_START || phase == Phase.PREP_LOOP) {
                enterPrepEnd();
            } else if (phase == Phase.PREP_END) {
                phaseTime += dt;
                if (phaseTime >= PREP_END_SEC) {
                    phase = Phase.IDLE;
                    activeSchool = null;
                    activeStaffMode = false;
                    activeFocusStack = ItemStack.EMPTY;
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
        if (activeStaffMode) {
            FpSpellStaffProfile sp = FpSpellStaffProfile.get(activeSchool);
            float tNorm = switch (phase) {
                case PREP_START -> Mth.clamp(phaseTime / sp.prepStartDuration, 0.0F, 1.0F);
                case PREP_LOOP -> Mth.clamp(loopTime / sp.prepLoopDuration, 0.0F, 1.0F);
                case CAST -> Mth.clamp(phaseTime / sp.castDuration, 0.0F, 1.0F);
                case PREP_END -> Mth.clamp(phaseTime / PREP_END_SEC, 0.0F, 1.0F);
                default -> 0.0F;
            };
            switch (phase) {
                case PREP_START -> sp.samplePrepStart(tNorm, targetRight, targetGrip, targetLeft);
                case PREP_LOOP -> sp.samplePrepLoop(
                        loopTime,
                        loopAmpSpring.value(),
                        loopRollSpring.value(),
                        organicNoise(totalTime * 0.65F),
                        pitchTiltRad,
                        targetRight, targetGrip, targetLeft
                );
                case CAST -> sp.sampleCast(tNorm, targetRight, targetGrip, targetLeft);
                case PREP_END -> {
                    float u = FpEasing.EASE_IN_OUT_SINE.eval(tNorm);
                    FpSpellSchoolProfile.slerpSample(blendStartLeft, HIDDEN_LOW, u, targetLeft);
                    FpSpellSchoolProfile.slerpSample(blendStartRight, HIDDEN_FOCUS_LOW, u, targetRight);
                    FpSpellStaffProfile.slerpGrip(blendStartGrip, ZERO_GRIP, u, targetGrip);
                }
                default -> {
                }
            }
        } else {
            FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(activeSchool);
            float tNorm = switch (phase) {
                case PREP_START -> Mth.clamp(phaseTime / profile.prepStartDuration, 0.0F, 1.0F);
                case PREP_LOOP -> Mth.clamp(loopTime / profile.prepLoopDuration, 0.0F, 1.0F);
                case CAST -> Mth.clamp(phaseTime / profile.castDuration, 0.0F, 1.0F);
                case PREP_END -> Mth.clamp(phaseTime / PREP_END_SEC, 0.0F, 1.0F);
                default -> 0.0F;
            };
            targetGrip.copyFrom(ZERO_GRIP);
            switch (phase) {
                case PREP_START -> profile.samplePrepStart(tNorm, targetLeft, targetRight);
                case PREP_LOOP -> profile.samplePrepLoop(
                        loopTime,
                        loopAmpSpring.value(),
                        loopRollSpring.value(),
                        organicNoise(totalTime * 0.65F),
                        pitchTiltRad,
                        targetLeft, targetRight
                );
                case CAST -> profile.sampleCast(tNorm, targetLeft, targetRight);
                case PREP_END -> {
                    float u = FpEasing.EASE_IN_OUT_SINE.eval(tNorm);
                    FpSpellSchoolProfile.slerpSample(blendStartLeft, HIDDEN_LOW, u, targetLeft);
                    FpSpellSchoolProfile.slerpSample(blendStartRight, HIDDEN_LOW, u, targetRight);
                }
                default -> {
                }
            }
        }

        // Плавный старт из текущей позы (startFromCurrent)
        if (phase == Phase.PREP_END) {
            currentLeft.copyFrom(targetLeft);
            currentRight.copyFrom(targetRight);
            currentGrip.copyFrom(targetGrip);
        } else if (blendElapsed < BLEND_FROM_CURRENT_SEC) {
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
        if (player == null || phase == Phase.IDLE || activeSchool == null) {
            return false;
        }
        if (isBlockedByOtherMode(player)) {
            return false;
        }
        if (player.isUsingItem() && phase != Phase.CAST) {
            return false;
        }

        // Отменяем обе ванильные руки (бумажный свиток не рисуется поверх рук; обе руки рисуются в MAIN_HAND)
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return true;
        }

        FpSpellSchoolProfile schoolProfile = FpSpellSchoolProfile.get(activeSchool);
        float dur = switch (phase) {
            case PREP_START -> activeStaffMode ? FpSpellStaffProfile.get(activeSchool).prepStartDuration : schoolProfile.prepStartDuration;
            case PREP_LOOP -> activeStaffMode ? FpSpellStaffProfile.get(activeSchool).prepLoopDuration : schoolProfile.prepLoopDuration;
            case CAST -> activeStaffMode ? FpSpellStaffProfile.get(activeSchool).castDuration : schoolProfile.castDuration;
            case PREP_END -> PREP_END_SEC;
            default -> 1.0F;
        };
        float tNorm = Mth.clamp((phase == Phase.PREP_LOOP ? loopTime : phaseTime) / dur, 0.0F, 1.0F);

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
            if (schoolProfile.calmCast) {
                castSurge = Mth.sin(tNorm * Mth.PI) * 0.55F;
            } else {
                castSurge = tNorm < 0.34F
                        ? FpEasing.EASE_OUT_EXPO.eval(tNorm / 0.34F)
                        : Math.max(0.0F, 1.0F - FpEasing.EASE_OUT_CUBIC.eval((tNorm - 0.34F) / 0.66F));
            }
        }

        PoseStack ps = event.getPoseStack();
        ps.pushPose();

        if (activeStaffMode && !activeFocusStack.isEmpty()) {
            renderStaffFocusScene(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
        } else {
            renderBareHandsScene(event, player, ps, schoolProfile, procX, offY, swayYaw, swayPitch, vfxIntensity, castSurge);
        }

        ps.popPose();
        return true;
    }

    private void renderBareHandsScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpSpellSchoolProfile schoolProfile,
            float procX, float offY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge) {
        // 1. Левая видимая 3D-рука игрока
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, HumanoidArm.LEFT,
                currentLeft.x - procX,
                currentLeft.y + offY,
                currentLeft.z,
                currentLeft.pitch + swayPitch,
                currentLeft.yaw - swayYaw,
                currentLeft.roll,
                currentLeft.pronation,
                currentLeft.scale
        );

        // 2. Правая видимая 3D-рука игрока
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, HumanoidArm.RIGHT,
                currentRight.x + procX,
                currentRight.y + offY,
                currentRight.z,
                currentRight.pitch + swayPitch,
                currentRight.yaw + swayYaw,
                currentRight.roll,
                currentRight.pronation,
                currentRight.scale
        );

        // 3. Светящиеся 3D-эффекты школы точно между ладонями
        float midX = ((-currentLeft.x + currentRight.x) * 0.5F) + procX;
        float midY = ((currentLeft.y + currentRight.y) * 0.5F) + offY + 0.03F;
        float midZ = ((currentLeft.z + currentRight.z) * 0.5F) - 0.06F;
        FpSpellVfxRenderer.render(
                ps, event.getMultiBufferSource(), schoolProfile,
                midX, midY, midZ,
                totalTime, vfxIntensity, castSurge
        );
    }

    private void renderStaffFocusScene(
            RenderHandEvent event, LocalPlayer player, PoseStack ps,
            FpSpellSchoolProfile schoolProfile,
            float procX, float offY, float swayYaw, float swayPitch,
            float vfxIntensity, float castSurge) {
        // Простое горизонтальное отражение: focusArm = RIGHT (+1) или LEFT (-1)
        float focusSide = (activeFocusArm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        HumanoidArm freeArm = activeFocusArm.getOpposite();

        float fx = currentRight.x + focusSide * procX;
        float fy = currentRight.y + offY;
        float fz = currentRight.z;
        float fPitch = currentRight.pitch + swayPitch;
        float fYaw = currentRight.yaw + focusSide * swayYaw;
        float fRoll = currentRight.roll;

        // 1. Рука с фокусировкой (тот же pivot (0, -0.18, 0.28), что и в FpHandRenderHandler)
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

        // 2. Посох/жезл с независимым каналом itemgrip вокруг центра рукояти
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
                player,
                activeFocusStack,
                ctx,
                activeFocusArm == HumanoidArm.LEFT,
                ps,
                event.getMultiBufferSource(),
                player.level(),
                event.getPackedLight(),
                OverlayTexture.NO_OVERLAY,
                player.getId() + ctx.ordinal()
        );
        ps.popPose();
        ps.popPose();

        // 3. Свободная пустая рука (FpArmRenderer сам зеркалит ось X, yaw, roll и pronation по freeArm)
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, freeArm,
                currentLeft.x - focusSide * procX,
                currentLeft.y + offY,
                currentLeft.z,
                currentLeft.pitch + swayPitch,
                currentLeft.yaw - focusSide * swayYaw,
                currentLeft.roll,
                currentLeft.pronation,
                currentLeft.scale
        );

        // 4. Вычисляем точную позицию наконечника посоха/жезла в camera-space и рендерим 3D-эффект школы на нём
        tipMatrixScratch.identity()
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

        FpSpellStaffProfile.writeTipOffsetLocal(activeFocusStack, tipLocalScratch);
        tipCamScratch.set(focusSide * tipLocalScratch.x, tipLocalScratch.y, tipLocalScratch.z);
        tipMatrixScratch.transformPosition(tipCamScratch);

        FpSpellVfxRenderer.render(
                ps, event.getMultiBufferSource(), schoolProfile,
                tipCamScratch.x, tipCamScratch.y, tipCamScratch.z,
                totalTime, vfxIntensity, castSurge
        );
    }

    private void enterPrepStart(MagicSchool school, StaffResolution res) {
        if (phase == Phase.IDLE) {
            if (res.staffMode) {
                snapshotForTransition(HIDDEN_LOW, HIDDEN_FOCUS_LOW, ZERO_GRIP);
            } else {
                snapshotForTransition(HIDDEN_LOW, HIDDEN_LOW, ZERO_GRIP);
            }
        } else {
            snapshotForTransition(currentLeft, currentRight, currentGrip);
        }
        activeSchool = school;
        activeStaffMode = res.staffMode;
        activeFocusArm = res.staffMode ? res.focusArm : HumanoidArm.RIGHT;
        activeFocusStack = res.staffMode ? res.focusStack.copy() : ItemStack.EMPTY;

        phase = Phase.PREP_START;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        blendSpring.reconfigure(5.4F, 0.58F, 1.30F);
        blendSpring.reset(0.0F);
    }

    private void enterPrepLoop(MagicSchool school, boolean staffMode) {
        snapshotForTransition(currentLeft, currentRight, currentGrip);
        activeSchool = school;
        activeStaffMode = staffMode;
        phase = Phase.PREP_LOOP;
        loopTime = 0.0F;
        phaseTime = 0.0F;
        blendSpring.reconfigure(2.8F, 0.84F, 0.15F);
        blendSpring.reset(1.0F);
        rollNextLoopCycle();
    }

    private void enterPrepEnd() {
        snapshotForTransition(currentLeft, currentRight, currentGrip);
        phase = Phase.PREP_END;
        phaseTime = 0.0F;
        blendSpring.reconfigure(2.8F, 0.86F, 0.12F);
        blendSpring.reset(1.0F);
    }

    private void snapshotForTransition(ArmSample left, ArmSample right, GripSample grip) {
        blendStartLeft.copyFrom(left);
        blendStartRight.copyFrom(right);
        blendStartGrip.copyFrom(grip);
        blendElapsed = 0.0F;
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

    private record StaffResolution(boolean staffMode, HumanoidArm focusArm, ItemStack focusStack) {
        static final StaffResolution NONE = new StaffResolution(false, HumanoidArm.RIGHT, ItemStack.EMPTY);
    }

    /**
     * Определяет, держит ли игрок посох/жезл-фокусировку (не лютню) ровно в одной руке при пустой второй.
     * На раскладках C/Z (activeLayout != 0) основной предмет берётся из раскладки 0 через player.getMainHandItem().
     */
    private static StaffResolution resolveStaffFocus(LocalPlayer player, ItemStack selectedHotbar) {
        int activeLayout = HotbarLayoutManager.getActiveLayout(player);
        ItemStack physicalMain = (activeLayout != 0)
                ? player.getMainHandItem()
                : (isHotbarSpellItem(selectedHotbar) ? ItemStack.EMPTY : selectedHotbar);
        ItemStack physicalOff = player.getOffhandItem();

        boolean rightIsMain = (player.getMainArm() == HumanoidArm.RIGHT);
        ItemStack rightItem = rightIsMain ? physicalMain : physicalOff;
        ItemStack leftItem = rightIsMain ? physicalOff : physicalMain;

        if (FpSpellStaffProfile.isStaffFocus(rightItem) && leftItem.isEmpty()) {
            return new StaffResolution(true, HumanoidArm.RIGHT, rightItem);
        }
        if (FpSpellStaffProfile.isStaffFocus(leftItem) && rightItem.isEmpty()) {
            return new StaffResolution(true, HumanoidArm.LEFT, leftItem);
        }
        return StaffResolution.NONE;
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
        return !(spell instanceof DataDrivenSpell dd && dd.isFeatureLike());
    }

    public void reset() {
        phase = Phase.IDLE;
        activeSchool = null;
        activeStaffMode = false;
        activeFocusArm = HumanoidArm.RIGHT;
        activeFocusStack = ItemStack.EMPTY;
        phaseTime = 0.0F;
        loopTime = 0.0F;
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
        initialized = false;
        prevYaw = 0.0F;
        prevPitch = 0.0F;
        wasOnGround = true;
        lastVy = 0.0F;
        walkPhase = 0.0F;
        walkAmp = 0.0F;
    }
}
