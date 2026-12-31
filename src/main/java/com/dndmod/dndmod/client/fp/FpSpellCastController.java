package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.ClientDeathSaveData;
import com.dndmod.dndmod.client.ClientMageHandController;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.ArmSample;
import com.dndmod.dndmod.client.fp.FpSpellSchoolProfile.Phase;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.SecondOrderSpring;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.FeatureSpell;
import com.dndmod.dndmod.spell.MagicSchool;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;

import java.util.Random;

/**
 * Контроллер двуручных анимаций каста и подготовки заклинаний от первого лица для всех 8 школ магии.
 * Стандарт Punchy! 2.5+ / 2.6:
 * - Две видимые 3D-руки игрока (LEFT + RIGHT через FpArmRenderer.renderArm) и светящиеся 3D-эффекты школы.
 * - Бумажный свиток не рисуется поверх рук; фокусировки пока не требуются.
 * - СТРОГО БЕЗ модификации камеры (0.0° Camera Lock, никаких вызовов FpCameraFeedbackHandler).
 * - Подготовка: агрессивный PREP_START -> спокойный органический PREP_LOOP с LoopVariation.
 * - Каст: агрессивный у 6 школ и спокойный у DIVINATION и ILLUSION.
 */
public final class FpSpellCastController {

    private static final FpSpellCastController INSTANCE = new FpSpellCastController();

    public static FpSpellCastController get() {
        return INSTANCE;
    }

    private static final float BLEND_FROM_CURRENT_SEC = 0.075F;
    private static final float PREP_END_SEC = 0.24F;
    private static final ArmSample HIDDEN_LOW = new ArmSample(0.48F, -0.56F, -0.60F, -78.0F, 8.0F, -22.0F, -10.0F, 0.78F);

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
    private float phaseTime = 0.0F;
    private float loopTime = 0.0F;
    private float totalTime = 0.0F;
    private boolean castParticlesSpawned = false;

    // Снимок позы для startFromCurrent без телепортов при смене школы или старте каста
    private final ArmSample currentLeft = new ArmSample();
    private final ArmSample currentRight = new ArmSample();
    private final ArmSample blendStartLeft = new ArmSample();
    private final ArmSample blendStartRight = new ArmSample();
    private final ArmSample targetLeft = new ArmSample();
    private final ArmSample targetRight = new ArmSample();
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
        MagicSchool school = spell.getSchool();
        FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(school);
        snapshotForTransition(phase == Phase.IDLE ? profile.prepLeft : currentLeft,
                phase == Phase.IDLE ? profile.prepRight : currentRight);

        activeSchool = school;
        phase = Phase.CAST;
        phaseTime = 0.0F;
        castParticlesSpawned = false;

        if (profile.calmCast) {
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

        // В особых режимах (прицел подзорной трубы, форма зверя, Волшебная рука, спасброски от смерти) отключаемся
        if (isBlockedByOtherMode(player)) {
            if (phase != Phase.IDLE) {
                phase = Phase.IDLE;
                activeSchool = null;
            }
            return;
        }

        ItemStack mainStack = player.getMainHandItem();
        Spell heldSpell = resolvePreparedSpell(mainStack);
        MagicSchool heldSchool = (heldSpell != null) ? heldSpell.getSchool() : null;

        // Если во время каста игрок явно взял в руку другой не-заклинательный предмет — сразу отдаём руку обратно
        if (phase == Phase.CAST && !mainStack.isEmpty() && heldSpell == null) {
            phase = Phase.IDLE;
            activeSchool = null;
            return;
        }

        // Автомат состояний SLE
        if (phase == Phase.CAST) {
            FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(activeSchool);
            phaseTime += dt;
            float tNorm = Mth.clamp(phaseTime / profile.castDuration, 0.0F, 1.0F);
            if (!castParticlesSpawned && tNorm >= profile.castApexTime) {
                castParticlesSpawned = true;
                FpSpellVfxRenderer.spawnCastApexParticles(player, activeSchool);
            }
            if (phaseTime >= profile.castDuration) {
                if (heldSchool != null) {
                    if (heldSchool != activeSchool) {
                        enterPrepStart(heldSchool);
                    } else {
                        enterPrepLoop(profile);
                    }
                } else {
                    enterPrepEnd();
                }
            }
        } else if (heldSchool != null) {
            if (phase == Phase.IDLE || phase == Phase.PREP_END || activeSchool != heldSchool) {
                enterPrepStart(heldSchool);
            } else if (phase == Phase.PREP_START) {
                FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(activeSchool);
                phaseTime += dt;
                if (phaseTime >= profile.prepStartDuration) {
                    enterPrepLoop(profile);
                }
            } else if (phase == Phase.PREP_LOOP) {
                FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(activeSchool);
                loopTime += dt * cycleSpeed;
                if (loopTime >= profile.prepLoopDuration) {
                    loopTime -= profile.prepLoopDuration;
                    rollNextLoopCycle();
                }
                phaseTime = loopTime;
            }
        } else {
            // Заклинание убрано из руки (не в касте): если взят реальный предмет — сразу передаём управление ванильному/оружейному рендеру
            if (!mainStack.isEmpty()) {
                phase = Phase.IDLE;
                activeSchool = null;
                return;
            }
            if (phase == Phase.PREP_START || phase == Phase.PREP_LOOP) {
                enterPrepEnd();
            } else if (phase == Phase.PREP_END) {
                phaseTime += dt;
                if (phaseTime >= PREP_END_SEC) {
                    phase = Phase.IDLE;
                    activeSchool = null;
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

        FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(activeSchool);
        float tNorm = switch (phase) {
            case PREP_START -> Mth.clamp(phaseTime / profile.prepStartDuration, 0.0F, 1.0F);
            case PREP_LOOP -> Mth.clamp(loopTime / profile.prepLoopDuration, 0.0F, 1.0F);
            case CAST -> Mth.clamp(phaseTime / profile.castDuration, 0.0F, 1.0F);
            case PREP_END -> Mth.clamp(phaseTime / PREP_END_SEC, 0.0F, 1.0F);
            default -> 0.0F;
        };

        switch (phase) {
            case PREP_START -> profile.samplePrepStart(tNorm, targetLeft, targetRight);
            case PREP_LOOP -> profile.samplePrepLoop(
                    loopTime,
                    loopAmpSpring.value(),
                    loopRollSpring.value(),
                    organicNoise(totalTime * 0.65F),
                    player.getXRot() * ((float) Math.PI / 180.0F),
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

        // Плавный старт из текущей позы (startFromCurrent)
        if (phase == Phase.PREP_END) {
            currentLeft.copyFrom(targetLeft);
            currentRight.copyFrom(targetRight);
        } else if (blendElapsed < BLEND_FROM_CURRENT_SEC) {
            float alpha = FpEasing.EASE_OUT_CUBIC.eval(blendElapsed / BLEND_FROM_CURRENT_SEC);
            FpSpellSchoolProfile.slerpSample(blendStartLeft, targetLeft, alpha, currentLeft);
            FpSpellSchoolProfile.slerpSample(blendStartRight, targetRight, alpha, currentRight);
        } else {
            currentLeft.copyFrom(targetLeft);
            currentRight.copyFrom(targetRight);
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

        // Отменяем обе ванильные руки (свиток не рисуется поверх 3D-ладоней)
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return true;
        }

        FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(activeSchool);
        float tNorm = switch (phase) {
            case PREP_START -> Mth.clamp(phaseTime / profile.prepStartDuration, 0.0F, 1.0F);
            case PREP_LOOP -> Mth.clamp(loopTime / profile.prepLoopDuration, 0.0F, 1.0F);
            case CAST -> Mth.clamp(phaseTime / profile.castDuration, 0.0F, 1.0F);
            case PREP_END -> Mth.clamp(phaseTime / PREP_END_SEC, 0.0F, 1.0F);
            default -> 0.0F;
        };

        // L1 дыхание + L2 ходьба + L3a отставание от мыши (камера строго 0.0°!)
        float breathX = Mth.sin(totalTime * 1.35F) * 0.005F;
        float breathY = Mth.cos(totalTime * 2.15F + 0.45F) * 0.006F;
        float walkX = Mth.cos(walkPhase) * 0.012F * walkAmp;
        float walkY = Math.abs(Mth.sin(walkPhase)) * 0.014F * walkAmp;
        float offY = breathY - walkY + landingYSpring.value();
        float swayYaw = swayYawSpring.value();
        float swayPitch = swayPitchSpring.value() + landingPitchSpring.value();

        PoseStack ps = event.getPoseStack();
        ps.pushPose();

        // 1. Левая видимая 3D-рука игрока
        FpArmRenderer.renderArm(
                ps, event.getMultiBufferSource(), event.getPackedLight(),
                player, HumanoidArm.LEFT,
                currentLeft.x - breathX - walkX,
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
                currentRight.x + breathX + walkX,
                currentRight.y + offY,
                currentRight.z,
                currentRight.pitch + swayPitch,
                currentRight.yaw + swayYaw,
                currentRight.roll,
                currentRight.pronation,
                currentRight.scale
        );

        // 3. Светящиеся 3D-эффекты школы точно между ладонями
        float midX = ((-currentLeft.x + currentRight.x) * 0.5F) + breathX + walkX;
        float midY = ((currentLeft.y + currentRight.y) * 0.5F) + offY + 0.03F;
        float midZ = ((currentLeft.z + currentRight.z) * 0.5F) - 0.06F;
        float vfxIntensity = profile.sampleVfxIntensity(phase, tNorm);
        float castSurge = 0.0F;
        if (phase == Phase.CAST) {
            if (profile.calmCast) {
                castSurge = Mth.sin(tNorm * Mth.PI) * 0.55F;
            } else {
                castSurge = tNorm < 0.34F
                        ? FpEasing.EASE_OUT_EXPO.eval(tNorm / 0.34F)
                        : Math.max(0.0F, 1.0F - FpEasing.EASE_OUT_CUBIC.eval((tNorm - 0.34F) / 0.66F));
            }
        }
        FpSpellVfxRenderer.render(
                ps, event.getMultiBufferSource(), profile,
                midX, midY, midZ,
                totalTime, vfxIntensity, castSurge
        );

        ps.popPose();
        return true;
    }

    private void enterPrepStart(MagicSchool school) {
        snapshotForTransition(phase == Phase.IDLE ? HIDDEN_LOW : currentLeft,
                phase == Phase.IDLE ? HIDDEN_LOW : currentRight);
        activeSchool = school;
        phase = Phase.PREP_START;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        blendSpring.reconfigure(5.4F, 0.58F, 1.30F);
        blendSpring.reset(0.0F);
    }

    private void enterPrepLoop(FpSpellSchoolProfile profile) {
        snapshotForTransition(currentLeft, currentRight);
        phase = Phase.PREP_LOOP;
        loopTime = 0.0F;
        phaseTime = 0.0F;
        blendSpring.reconfigure(2.8F, 0.84F, 0.15F);
        blendSpring.reset(1.0F);
        rollNextLoopCycle();
    }

    private void enterPrepEnd() {
        snapshotForTransition(currentLeft, currentRight);
        phase = Phase.PREP_END;
        phaseTime = 0.0F;
        blendSpring.reconfigure(2.8F, 0.86F, 0.12F);
        blendSpring.reset(1.0F);
    }

    private void snapshotForTransition(ArmSample left, ArmSample right) {
        blendStartLeft.copyFrom(left);
        blendStartRight.copyFrom(right);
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
        initialized = false;
        prevYaw = 0.0F;
        prevPitch = 0.0F;
        wasOnGround = true;
        lastVy = 0.0F;
        walkPhase = 0.0F;
        walkAmp = 0.0F;
    }
}
