package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.SecondOrderSpring;
import com.dndmod.dndmod.item.ModItems;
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

/**
 * Контроллер спокойных (CALM) анимаций лютни барда от первого лица по стандарту Punchy! 2.5+ / 2.6:
 * - Камера строго неподвижна (0.0°, никаких вызовов FpCameraFeedbackHandler).
 * - SLE-машина состояний (IDLE -> START -> LOOP -> END) с плавным startFromCurrent без рывков.
 * - Только мягкие кривые (Sine / Quad / Cubic) + Quaternionf SLERP и пружины BARD_CALM (f=3.0, z=0.80, r=0.20).
 * - В IDLE рука держит лютню за гриф; при игре левая 3D-рука держит гриф, правая 3D-рука перебирает струны;
 *   дека со струнами (+Z модели lute_3d) всегда направлена ОТ игрока (-Z камеры).
 *
 * Багфикс (деревянное покачивание лютни без видимых рук):
 * Ранее анимация лютни жила в ClientModBusEvents#applyForgeHandTransform на голом Mth.sin(ticks * 0.35F),
 * без видимых 3D-рук игрока, без хвата за гриф в простое и без двуручной игры.
 */
public final class FpLuteController {

    private static final FpLuteController INSTANCE = new FpLuteController();

    public static FpLuteController get() {
        return INSTANCE;
    }

    private enum Phase {
        IDLE,
        START,
        LOOP,
        END
    }

    // Точные локальные точки модели lute_3d.json после сдвига ItemRenderer (-0.5, -0.5, -0.5):
    // body_main [4..12, 1..9, 6..10] (струны на грани south = +Z), neck [7..9, 11..18, 8..10].
    private static final Vector3f NECK_GRIP_LOCAL = new Vector3f(0.0F, (14.5F - 8.0F) / 16.0F, (9.0F - 8.0F) / 16.0F);
    private static final Vector3f STRINGS_LOCAL = new Vector3f(0.0F, (5.5F - 8.0F) / 16.0F, (10.5F - 8.0F) / 16.0F);

    private static final float START_DURATION = 0.38F;
    private static final float LOOP_DURATION = 1.20F; // 4 доли × 0.30 с (6 тиков мелодии LuteItem)
    private static final float END_DURATION = 0.36F;

    private static final float IDLE_SCALE = 0.56F;
    private static final float PLAY_SCALE = 0.66F;

    // Пресет пружин BARD_CALM (мягко, пластично, без взрывных рывков и звона)
    private final SecondOrderSpring playBlendSpring = new SecondOrderSpring(3.0F, 0.80F, 0.20F, 0.0F);
    private final SecondOrderSpring swayYawSpring = new SecondOrderSpring(3.0F, 0.82F, 0.18F, 0.0F);
    private final SecondOrderSpring swayPitchSpring = new SecondOrderSpring(3.0F, 0.82F, 0.18F, 0.0F);
    private final SecondOrderSpring landingYSpring = new SecondOrderSpring(3.2F, 0.80F, 0.15F, 0.0F);
    private final SecondOrderSpring landingPitchSpring = new SecondOrderSpring(3.2F, 0.80F, 0.15F, 0.0F);
    private final SecondOrderSpring bodyResonanceSpring = new SecondOrderSpring(2.8F, 0.82F, 0.12F, 0.0F);

    private Phase phase = Phase.IDLE;
    private float phaseTime = 0.0F;
    private float loopTime = 0.0F;
    private InteractionHand playingHand = InteractionHand.MAIN_HAND;

    private boolean initialized = false;
    private float prevYaw = 0.0F;
    private float prevPitch = 0.0F;
    private boolean wasOnGround = true;
    private float lastVy = 0.0F;
    private float walkPhase = 0.0F;
    private float walkAmp = 0.0F;

    private FpLuteController() {
    }

    public void updateFrame(LocalPlayer player, float dt) {
        if (player == null) {
            return;
        }
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        if (!initialized) {
            prevYaw = yaw;
            prevPitch = pitch;
            wasOnGround = player.onGround();
            lastVy = (float) player.getDeltaMovement().y;
            initialized = true;
        }

        // L3a: Спокойное инерционное отставание рук от поворота мыши (сама камера НЕ меняется!)
        float yawVel = dt > 0.0001F ? Mth.clamp(Mth.wrapDegrees(yaw - prevYaw) / dt, -360.0F, 360.0F) : 0.0F;
        float pitchVel = dt > 0.0001F ? Mth.clamp((pitch - prevPitch) / dt, -360.0F, 360.0F) : 0.0F;
        prevYaw = yaw;
        prevPitch = pitch;
        swayYawSpring.update(dt, -yawVel * 0.011F);
        swayPitchSpring.update(dt, -pitchVel * 0.011F);

        // L2: Мягкая ходьба и амортизация приземления (без отдачи камеры)
        Vec3 vel = player.getDeltaMovement();
        float horizSpeed = Mth.clamp((float) Math.hypot(vel.x, vel.z) / 0.22F, 0.0F, 1.35F);
        boolean onGround = player.onGround();
        walkAmp = DeltaTimeTracker.damp(walkAmp, onGround ? Math.min(1.0F, horizSpeed) : 0.0F, 7.0F, dt);
        float speedMul = player.isSprinting() ? 1.25F : (player.isCrouching() ? 0.72F : 1.0F);
        walkPhase += dt * (2.2F + 5.6F * walkAmp) * speedMul;

        if (!wasOnGround && onGround && lastVy < -0.18F) {
            float impact = Mth.clamp(-lastVy * 1.1F, 0.16F, 0.85F);
            landingYSpring.addImpulse(-impact * 0.75F);
            landingPitchSpring.addImpulse(impact * 16.0F);
        }
        wasOnGround = onGround;
        lastVy = (float) vel.y;
        landingYSpring.update(dt, 0.0F);
        landingPitchSpring.update(dt, 0.0F);

        // SLE-автомат: IDLE -> START -> LOOP -> END (с мягким перезапуском из текущей позы)
        boolean usingLute = player.isUsingItem() && player.getUseItem().is(ModItems.LUTE.get());
        switch (phase) {
            case IDLE -> {
                if (usingLute) {
                    playingHand = player.getUsedItemHand();
                    phase = Phase.START;
                    phaseTime = 0.0F;
                }
            }
            case START -> {
                if (!usingLute) {
                    phase = Phase.END;
                    phaseTime = 0.0F;
                } else {
                    phaseTime += dt;
                    if (phaseTime >= START_DURATION) {
                        phase = Phase.LOOP;
                        phaseTime = 0.0F;
                        loopTime = 0.0F;
                    }
                }
            }
            case LOOP -> {
                loopTime = (loopTime + dt) % LOOP_DURATION;
                if (!usingLute) {
                    phase = Phase.END;
                    phaseTime = 0.0F;
                }
            }
            case END -> {
                if (usingLute) {
                    playingHand = player.getUsedItemHand();
                    phase = Phase.START;
                    phaseTime = 0.0F;
                } else {
                    phaseTime += dt;
                    if (phaseTime >= END_DURATION && playBlendSpring.value() < 0.01F) {
                        phase = Phase.IDLE;
                        phaseTime = 0.0F;
                        loopTime = 0.0F;
                    }
                }
            }
        }

        float blendTarget = (phase == Phase.START || phase == Phase.LOOP) ? 1.0F : 0.0F;
        playBlendSpring.update(dt, blendTarget);

        // Запаздывающий (~0.10 с) отклик корпуса лютни на ритм перебора и шаг
        float delayedLoop = (loopTime - 0.10F + LOOP_DURATION) % LOOP_DURATION;
        float resTarget = (phase == Phase.LOOP || phase == Phase.START)
                ? Mth.sin((delayedLoop / LOOP_DURATION) * Mth.TWO_PI * 2.0F) * 0.65F
                : Mth.sin(walkPhase) * 0.18F * walkAmp;
        bodyResonanceSpring.update(dt, resTarget);
    }

    /**
     * Перехватывает RenderHandEvent для лютни (и подавляет дублирующую вторую руку,
     * пока идёт двуручная игра или выход из неё).
     */
    public boolean tryRenderHand(RenderHandEvent event, LocalPlayer player) {
        if (player == null || player.isScoping()) {
            return false;
        }
        if (!player.getPersistentData().getString("ActiveWildShape").isEmpty()) {
            return false;
        }

        ItemStack stack = event.getItemStack();
        boolean thisIsLute = stack.is(ModItems.LUTE.get());
        boolean twoHandedActive = (phase != Phase.IDLE || playBlendSpring.value() > 0.02F);

        if (twoHandedActive) {
            // Багфикс (дублирование рук во время двуручной игры):
            // В режиме игры обе 3D-руки (левая на грифе, правая на струнах) рисуются в проходе playingHand,
            // поэтому второй проход RenderHandEvent гасится, чтобы не накладывать лишнюю руку/предмет.
            if (event.getHand() != playingHand) {
                event.setCanceled(true);
                return true;
            }
            if (thisIsLute) {
                event.setCanceled(true);
                renderLuteScene(event, player, event.getHand(), stack);
                return true;
            }
            // Игрок сменил слот во время фазы END — мгновенно освобождаем контроллер
            phase = Phase.IDLE;
            phaseTime = 0.0F;
            playBlendSpring.reset(0.0F);
            return false;
        }

        if (thisIsLute) {
            event.setCanceled(true);
            renderLuteScene(event, player, event.getHand(), stack);
            return true;
        }
        return false;
    }

    private void renderLuteScene(RenderHandEvent event, LocalPlayer player, InteractionHand hand, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack poseStack = event.getPoseStack();

        HumanoidArm holdArm = (hand == InteractionHand.MAIN_HAND)
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        float idleSide = (holdArm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;

        float play = Mth.clamp(playBlendSpring.value(), 0.0F, 1.0F);
        float playEase = FpEasing.EASE_IN_OUT_SINE.eval(play);
        float equipDrop = event.getEquipProgress() * -0.42F;

        // L1: Спокойное асимметричное дыхание + L2: походка + L3a: мягкая инерция поворота мыши
        float t = DeltaTimeTracker.elapsed();
        float procScale = 1.0F - 0.50F * playEase;
        float breatheX = Mth.sin(t * 1.15F) * 0.005F * procScale;
        float breatheY = Mth.cos(t * 2.30F + 0.45F) * 0.007F * procScale;
        float walkX = Mth.sin(walkPhase) * 0.014F * walkAmp * procScale;
        float walkY = -Math.abs(Mth.cos(walkPhase)) * 0.016F * walkAmp * procScale;
        float swayY = Mth.clamp(swayYawSpring.value(), -3.5F, 3.5F) * procScale;
        float swayP = Mth.clamp(swayPitchSpring.value(), -3.5F, 3.5F) * procScale;

        float procX = breatheX + walkX + swayY * 0.004F;
        float procY = breatheY + walkY + landingYSpring.value() * procScale + swayP * 0.003F;
        float procPitch = landingPitchSpring.value() * procScale + swayP * 0.45F;
        float procRoll = (Mth.sin(t * 1.15F - 0.6F) * 0.8F + Mth.sin(walkPhase - 0.4F) * 1.2F * walkAmp) * procScale;

        // Спокойный 4-дольный перебор в фазе LOOP (только мягкие кривые Sine)
        float strumWave = computeCalmStrumWave(loopTime) * playEase;
        float fretSlide = computeFretSlide(loopTime) * playEase;
        float res = bodyResonanceSpring.value() * playEase;
        float resRoll = res * 3.5F;
        float resPitch = Mth.sin((loopTime / LOOP_DURATION) * Mth.TWO_PI) * 2.2F * playEase;
        float resYaw = res * 1.8F;
        float bodyLift = Math.abs(res) * 0.012F;

        // 1. Ориентация и позиция лютни (дека со струнами +Z всегда направлена ОТ игрока, -Z камеры!)
        float deg2rad = (float) (Math.PI / 180.0);
        Vector3f idleNeckPos = new Vector3f(idleSide * 0.46F + procX, -0.18F + equipDrop + procY, -0.82F);
        Quaternionf qIdle = new Quaternionf()
                .rotateY(idleSide * 160.0F * deg2rad)
                .rotateX((-18.0F + procPitch) * deg2rad)
                .rotateZ((idleSide * 10.0F + procRoll) * deg2rad);
        Vector3f idleOrigin = new Vector3f(NECK_GRIP_LOCAL).mul(-IDLE_SCALE);
        qIdle.transform(idleOrigin).add(idleNeckPos);

        Vector3f playOrigin = new Vector3f(0.06F + procX * 0.5F, -0.34F + equipDrop * 0.35F + procY * 0.5F + bodyLift, -0.70F);
        Quaternionf qPlay = new Quaternionf()
                .rotateY((-14.0F + resYaw) * deg2rad)
                .rotateZ((58.0F + resRoll) * deg2rad)
                .rotateX((14.0F + resPitch) * deg2rad)
                .rotateY(180.0F * deg2rad);

        if (qIdle.dot(qPlay) < 0.0F) {
            qPlay.mul(-1.0F);
        }
        Quaternionf curRot = new Quaternionf(qIdle).slerp(qPlay, playEase);
        Vector3f curOrigin = new Vector3f(idleOrigin).lerp(playOrigin, playEase);
        float curScale = Mth.lerp(playEase, IDLE_SCALE, PLAY_SCALE);

        // Отрисовка 3D-лютни через ItemDisplayContext.NONE (чистые координаты lute_3d.json без двойного поворота)
        poseStack.pushPose();
        poseStack.translate(curOrigin.x, curOrigin.y, curOrigin.z);
        poseStack.mulPose(curRot);
        poseStack.scale(curScale, curScale, curScale);
        mc.getItemRenderer().renderStatic(
                player,
                stack,
                ItemDisplayContext.NONE,
                false,
                poseStack,
                event.getMultiBufferSource(),
                player.level(),
                event.getPackedLight(),
                OverlayTexture.NO_OVERLAY,
                player.getId()
        );
        poseStack.popPose();

        // 2. Живые мировые якоря на самой модели лютни (ноль отрыва рук от грифа и струн!)
        Matrix4f luteMat = new Matrix4f().translation(curOrigin).rotate(curRot).scale(curScale);
        Vector3f neckCam = luteMat.transformPosition(
                new Vector3f(NECK_GRIP_LOCAL.x, NECK_GRIP_LOCAL.y + fretSlide, NECK_GRIP_LOCAL.z)
        );
        Vector3f stringsCam = luteMat.transformPosition(new Vector3f(STRINGS_LOCAL));
        Vector3f stringsNorm = curRot.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
        Vector3f acrossStrings = curRot.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();

        Vector3f strumTarget = new Vector3f(stringsCam)
                .fma(0.045F, stringsNorm)
                .fma(strumWave * 0.055F, acrossStrings)
                .add(0.03F, 0.015F + Math.abs(strumWave) * 0.015F, 0.0F);

        float armEase = FpEasing.EASE_IN_OUT_CUBIC.eval(play);
        float light = event.getPackedLight();

        // 3. Видимые 3D-руки игрока (в IDLE — хват за гриф; при игре — левая на грифе, правая перебирает струны)
        if (holdArm == HumanoidArm.RIGHT) {
            // Правая рука: с грифа переносится по мягкой дуге над корпусом на струны
            Vector3f rightPos = new Vector3f(neckCam).lerp(strumTarget, armEase);
            float clearance = Mth.sin(playEase * Mth.PI);
            rightPos.fma(clearance * 0.09F, stringsNorm);
            rightPos.y += clearance * 0.04F;

            float rPitch = Mth.lerp(armEase, -58.0F, -58.0F + strumWave * 6.0F);
            float rYaw = Mth.lerp(armEase, 22.0F, 36.0F);
            float rRoll = Mth.lerp(armEase, -10.0F, 16.0F - strumWave * 8.0F);
            float rPron = Mth.lerp(armEase, 8.0F, 20.0F + strumWave * 12.0F);
            float rScale = Mth.lerp(armEase, 0.82F, 0.80F);
            FpArmRenderer.renderArm(
                    poseStack, event.getMultiBufferSource(), (int) light, player,
                    HumanoidArm.RIGHT, rightPos.x, rightPos.y, rightPos.z,
                    rPitch, rYaw, rRoll, rPron, rScale
            );

            // Левая рука: плавно поднимается снизу-слева и охватывает гриф
            if (play > 0.01F) {
                Vector3f leftEntry = new Vector3f(neckCam.x - 0.14F, neckCam.y - 0.34F, neckCam.z + 0.10F);
                Vector3f leftPos = new Vector3f(leftEntry).lerp(neckCam, armEase);
                FpArmRenderer.renderArm(
                        poseStack, event.getMultiBufferSource(), (int) light, player,
                        HumanoidArm.LEFT, -leftPos.x, leftPos.y, leftPos.z,
                        -52.0F + fretSlide * 60.0F, 28.0F, -10.0F, -35.0F, 0.80F
                );
            }
        } else {
            // Лютня в левой руке: левая всегда остаётся на грифе
            float lPitch = Mth.lerp(armEase, -58.0F, -52.0F + fretSlide * 60.0F);
            float lYaw = Mth.lerp(armEase, 22.0F, 28.0F);
            float lRoll = Mth.lerp(armEase, -10.0F, -10.0F);
            float lPron = Mth.lerp(armEase, 8.0F, -35.0F);
            float lScale = Mth.lerp(armEase, 0.82F, 0.80F);
            FpArmRenderer.renderArm(
                    poseStack, event.getMultiBufferSource(), (int) light, player,
                    HumanoidArm.LEFT, -neckCam.x, neckCam.y, neckCam.z,
                    lPitch, lYaw, lRoll, lPron, lScale
            );

            // Правая рука: плавно поднимается снизу-справа и перебирает струны
            if (play > 0.01F) {
                Vector3f rightEntry = new Vector3f(strumTarget.x + 0.16F, strumTarget.y - 0.34F, strumTarget.z + 0.10F);
                Vector3f rightPos = new Vector3f(rightEntry).lerp(strumTarget, armEase);
                FpArmRenderer.renderArm(
                        poseStack, event.getMultiBufferSource(), (int) light, player,
                        HumanoidArm.RIGHT, rightPos.x, rightPos.y, rightPos.z,
                        -58.0F + strumWave * 6.0F, 36.0F, 16.0F - strumWave * 8.0F, 20.0F + strumWave * 12.0F, 0.80F
                );
            }
        }
    }

    /**
     * Спокойный 4-дольный рисунок перебора (Sine-интерполяция без рывков).
     */
    private static float computeCalmStrumWave(float time) {
        float beatDur = LOOP_DURATION / 4.0F;
        float b = Mth.clamp(time / beatDur, 0.0F, 3.9999F);
        int idx = (int) b;
        float u = FpEasing.EASE_IN_OUT_SINE.eval(b - idx);
        return switch (idx) {
            case 0 -> Mth.lerp(u, 1.0F, -1.0F);      // мягкий штрих вниз
            case 1 -> Mth.lerp(u, -1.0F, 1.0F);      // лёгкий возврат вверх
            case 2 -> Mth.lerp(u, 1.0F, -1.15F);     // глубокий тёплый аккорд вниз
            default -> Mth.lerp(u, -1.15F, 1.0F);    // нежный перебор вверх
        };
    }

    private static float computeFretSlide(float time) {
        float phaseNorm = (time / LOOP_DURATION) * Mth.TWO_PI;
        return Mth.sin(phaseNorm) * 0.045F;
    }

    public void reset() {
        phase = Phase.IDLE;
        phaseTime = 0.0F;
        loopTime = 0.0F;
        playingHand = InteractionHand.MAIN_HAND;
        playBlendSpring.reset(0.0F);
        swayYawSpring.reset(0.0F);
        swayPitchSpring.reset(0.0F);
        landingYSpring.reset(0.0F);
        landingPitchSpring.reset(0.0F);
        bodyResonanceSpring.reset(0.0F);
        initialized = false;
        prevYaw = 0.0F;
        prevPitch = 0.0F;
        wasOnGround = true;
        lastVy = 0.0F;
        walkPhase = 0.0F;
        walkAmp = 0.0F;
    }
}
