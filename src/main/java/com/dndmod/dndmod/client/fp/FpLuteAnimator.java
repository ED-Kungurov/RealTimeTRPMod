package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.client.fp.clip.FpRigClip;
import com.dndmod.dndmod.client.fp.clip.FpRigClipPlayer;
import com.dndmod.dndmod.client.fp.clip.FpRigFrame;
import com.dndmod.dndmod.client.fp.data.FpClipLoader;
import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.FpPose;
import com.dndmod.dndmod.client.fp.physics.PendulumPhysics;
import com.dndmod.dndmod.item.LuteItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Контроллер анимаций 3D-лютни от первого лица в стиле Punchy! v2:
 * - В покое (IDLE): спокойное удержание за гриф одной видимой 3D-рукой + мягкий маятник корпуса.
 * - При игре (START -> LOOP -> END): плавный 3-фазный переход (SLERP + startFromCurrent)
 *   в двуручную диагональную позу ниже прицела — левая 3D-рука держит гриф и зажимает лады,
 *   правая 3D-рука плавно перебирает струны в такт перебору LuteItem (6 тиков / 0.30с на ноту).
 * - Поддерживает data-driven JSON в assets/dndmod/fp_animations/lute_play_*.json с hot-reload (F3+T)
 *   и встроенными Java-fallback клипами.
 */
public final class FpLuteAnimator {

    public enum Phase {
        IDLE,
        START,
        LOOP,
        END
    }

    public static final String CLIP_START = "lute_play_start";
    public static final String CLIP_LOOP = "lute_play_loop";
    public static final String CLIP_END = "lute_play_end";

    // Точные локальные якоря модели lute_3d.json (ItemDisplayContext.NONE, масштаб 0.56F)
    private static final float LUTE_SCALE = 0.56F;
    private static final float NECK_MID_X = 0.0F;
    private static final float NECK_MID_Y = (14.5F / 16.0F - 0.5F) * LUTE_SCALE;
    private static final float NECK_MID_Z = (9.0F / 16.0F - 0.5F) * LUTE_SCALE;

    private static final float STRINGS_MID_X = 0.0F;
    private static final float STRINGS_MID_Y = (5.0F / 16.0F - 0.5F) * LUTE_SCALE;
    private static final float STRINGS_MID_Z = (10.5F / 16.0F - 0.5F) * LUTE_SCALE + 0.035F;

    // Эталонная поза удержания за гриф (idle): гриф в кулаке, дека и розетка выше линии TOO LOW
    private static final float IDLE_NECK_X = 0.46F;
    private static final float IDLE_NECK_Y = -0.09F;
    private static final float IDLE_NECK_Z = -0.88F;
    private static final FpPose IDLE_LUTE_ROT = new FpPose(0.0F, 0.0F, 0.0F, 10.0F, -28.0F, 14.0F);

    // Эталонная двуручная поза игры: гриф у левой руки, струны у правой, прицел полностью открыт
    private static final float PLAY_NECK_X = -0.24F;
    private static final float PLAY_NECK_Y = -0.17F;
    private static final float PLAY_NECK_Z = -0.91F;
    private static final FpPose PLAY_LUTE_ROT = new FpPose(0.0F, 0.0F, 0.0F, -18.0F, -12.0F, 72.0F);

    // Смещение опорного канала itemgrip в JSON-клипах (для выделения чистого музыкального покачивания)
    private static final float JSON_PLAY_TX = -0.48F;
    private static final float JSON_PLAY_TY = 0.09F;
    private static final float JSON_PLAY_RX = -28.0F;
    private static final float JSON_PLAY_RY = 16.0F;
    private static final float JSON_PLAY_RZ = 58.0F;

    private static final float ARM_SCALE = 0.78F;
    private static final float DEG2RAD = (float) (Math.PI / 180.0);

    private final FpRigClipPlayer clipPlayer = new FpRigClipPlayer();
    private final FpRigFrame currentFrame = new FpRigFrame();
    private final PendulumPhysics bodyPendulum = new PendulumPhysics(
            PendulumPhysics.Mode.FULL_PENDULUM,
            10.0F, 14.0F, 12.0F,
            0.95F, 2.4F,
            0.18F, 12.0F, 1.0F
    );

    private Phase phase = Phase.IDLE;
    private InteractionHand activeHand = null;
    private float rightHandPlayBlend = 0.0F;
    private float leftHandVisibility = 0.0F;
    private float playPoseBlend = 0.0F;

    // Временные буферы без аллокаций в рендер-цикле
    private final Quaternionf qIdle = new Quaternionf();
    private final Quaternionf qPlay = new Quaternionf();
    private final Quaternionf qOut = new Quaternionf();
    private final Vector3f neckCam = new Vector3f();
    private final Vector3f stringsCam = new Vector3f();
    private final Vector3f stringsOffset = new Vector3f();

    public FpLuteAnimator() {
        registerFallbacks();
    }

    private static void registerFallbacks() {
        FpClipLoader.INSTANCE.registerFallback(new FpRigClip(
                CLIP_START, 0.30F, false, true, true, true, 0.06F, "slerp",
                new FpPose(0.46F, -0.34F, -0.88F, 0.0F, 0.0F, 0.0F),
                List.of(
                        new FpRigClip.Keyframe(0.00F, FpEasing.LINEAR,
                                new FpPose(), new FpPose(),
                                new FpPose(-0.20F, -0.34F, 0.14F, 18.0F, -16.0F, -14.0F), new FpPose()),
                        new FpRigClip.Keyframe(0.24F, FpEasing.EASE_IN_BACK,
                                new FpPose(0.0F, 0.02F, 0.02F, -2.0F, -2.0F, -2.0F),
                                new FpPose(-0.06F, -0.02F, 0.01F, -4.0F, 2.0F, 6.0F),
                                new FpPose(-0.14F, -0.20F, 0.09F, 10.0F, -10.0F, -8.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, -0.10F, 0.05F, -0.05F)),
                        new FpRigClip.Keyframe(0.72F, FpEasing.EASE_OUT_CUBIC,
                                new FpPose(0.0F, 0.04F, 0.0F, 6.0F, -5.0F, -8.0F),
                                new FpPose(-0.50F, 0.11F, 0.0F, -30.0F, 17.0F, 61.0F),
                                new FpPose(0.01F, 0.01F, 0.0F, -1.0F, 1.0F, 1.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.30F, -0.18F, 0.18F)),
                        new FpRigClip.Keyframe(1.00F, FpEasing.EASE_OUT_BACK,
                                new FpPose(0.0F, 0.035F, 0.0F, 6.0F, -4.0F, -6.0F),
                                new FpPose(-0.48F, 0.09F, 0.0F, -28.0F, 16.0F, 58.0F),
                                new FpPose(),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.25F, -0.15F, 0.15F))
                )
        ));

        FpClipLoader.INSTANCE.registerFallback(new FpRigClip(
                CLIP_LOOP, 0.60F, true, true, true, true, 0.06F, "slerp",
                new FpPose(0.46F, -0.34F, -0.88F, 0.0F, 0.0F, 0.0F),
                List.of(
                        new FpRigClip.Keyframe(0.00F, FpEasing.LINEAR,
                                new FpPose(0.0F, 0.035F, 0.0F, 6.0F, -4.0F, -6.0F),
                                new FpPose(-0.48F, 0.09F, 0.0F, -28.0F, 16.0F, 58.0F),
                                new FpPose(), new FpPose(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.20F)),
                        new FpRigClip.Keyframe(0.10F, FpEasing.EASE_IN_BACK,
                                new FpPose(0.01F, 0.050F, 0.01F, 11.0F, -6.0F, -10.0F),
                                new FpPose(-0.48F, 0.096F, 0.0F, -26.5F, 16.0F, 59.5F),
                                new FpPose(-0.025F, -0.008F, 0.0F, -3.0F, 1.0F, -4.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, -0.08F, 0.0F, -0.10F)),
                        new FpRigClip.Keyframe(0.24F, FpEasing.EASE_OUT_EXPO,
                                new FpPose(-0.025F, -0.055F, -0.015F, -14.0F, 8.0F, 14.0F),
                                new FpPose(-0.48F, 0.080F, 0.0F, -29.8F, 16.0F, 56.2F),
                                new FpPose(0.020F, 0.008F, 0.0F, 3.0F, -1.0F, 4.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.35F, 0.0F, 0.16F)),
                        new FpRigClip.Keyframe(0.36F, FpEasing.HOLD_APEX,
                                new FpPose(-0.028F, -0.060F, -0.016F, -16.0F, 9.0F, 16.0F),
                                new FpPose(-0.48F, 0.078F, 0.0F, -30.5F, 16.0F, 55.5F),
                                new FpPose(0.028F, 0.010F, 0.0F, 4.0F, -1.0F, 5.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.30F, 0.0F, 0.20F)),
                        new FpRigClip.Keyframe(0.50F, FpEasing.EASE_IN_OUT_SINE,
                                new FpPose(0.005F, 0.030F, 0.005F, 5.0F, -3.0F, -5.0F),
                                new FpPose(-0.48F, 0.092F, 0.0F, -27.5F, 16.0F, 58.6F),
                                new FpPose(-0.010F, -0.004F, 0.0F, -1.5F, 0.0F, -2.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F)),
                        new FpRigClip.Keyframe(0.62F, FpEasing.EASE_OUT_CUBIC,
                                new FpPose(-0.018F, -0.038F, -0.012F, -10.0F, 6.0F, 10.0F),
                                new FpPose(-0.48F, 0.083F, 0.0F, -29.2F, 16.0F, 56.8F),
                                new FpPose(-0.030F, -0.012F, 0.0F, -4.0F, 1.0F, -5.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.25F, 0.0F, -0.14F)),
                        new FpRigClip.Keyframe(0.76F, FpEasing.EASE_IN_OUT_SINE,
                                new FpPose(0.012F, 0.042F, 0.006F, 8.0F, -5.0F, -8.0F),
                                new FpPose(-0.48F, 0.098F, 0.0F, -26.8F, 16.0F, 59.8F),
                                new FpPose(-0.012F, -0.004F, 0.0F, -2.0F, 0.0F, -2.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.08F, 0.0F, -0.20F)),
                        new FpRigClip.Keyframe(1.00F, FpEasing.EASE_IN_OUT_SINE,
                                new FpPose(0.0F, 0.035F, 0.0F, 6.0F, -4.0F, -6.0F),
                                new FpPose(-0.48F, 0.09F, 0.0F, -28.0F, 16.0F, 58.0F),
                                new FpPose(), new FpPose(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.20F))
                )
        ));

        FpClipLoader.INSTANCE.registerFallback(new FpRigClip(
                CLIP_END, 0.32F, false, true, true, false, 0.06F, "slerp",
                new FpPose(0.46F, -0.34F, -0.88F, 0.0F, 0.0F, 0.0F),
                List.of(
                        new FpRigClip.Keyframe(0.00F, FpEasing.LINEAR,
                                new FpPose(0.0F, 0.035F, 0.0F, 6.0F, -4.0F, -6.0F),
                                new FpPose(-0.48F, 0.09F, 0.0F, -28.0F, 16.0F, 58.0F),
                                new FpPose(), new FpPose(0.0F, 0.0F, 0.0F, 0.20F, -0.10F, 0.10F)),
                        new FpRigClip.Keyframe(0.22F, FpEasing.EASE_IN_BACK,
                                new FpPose(0.01F, 0.05F, 0.01F, 9.0F, -5.0F, -8.0F),
                                new FpPose(-0.36F, 0.075F, 0.01F, -21.0F, 12.0F, 42.0F),
                                new FpPose(-0.08F, -0.14F, 0.06F, 8.0F, -7.0F, -6.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, 0.10F, -0.05F, 0.05F)),
                        new FpRigClip.Keyframe(0.72F, FpEasing.EASE_OUT_BACK,
                                new FpPose(0.0F, -0.01F, 0.0F, -2.0F, 1.0F, 2.0F),
                                new FpPose(0.02F, -0.01F, 0.0F, 2.0F, -1.5F, -3.0F),
                                new FpPose(-0.18F, -0.32F, 0.13F, 16.0F, -14.0F, -12.0F),
                                new FpPose(0.0F, 0.0F, 0.0F, -0.05F, 0.0F, 0.0F)),
                        new FpRigClip.Keyframe(1.00F, FpEasing.EASE_IN_OUT_CUBIC,
                                new FpPose(), new FpPose(),
                                new FpPose(-0.20F, -0.36F, 0.15F, 18.0F, -16.0F, -14.0F), new FpPose())
                )
        ));
    }

    public void update(
            LocalPlayer player,
            float dt,
            float yawVel,
            float pitchVel,
            float horizSpeed,
            float verticalVel,
            float landingImpact) {
        if (player == null) {
            reset();
            return;
        }

        boolean mainIsLute = player.getMainHandItem().getItem() instanceof LuteItem;
        boolean offIsLute = player.getOffhandItem().getItem() instanceof LuteItem;
        boolean anyLute = mainIsLute || offIsLute;
        boolean usingLute = player.isUsingItem() && player.getUseItem().getItem() instanceof LuteItem;
        InteractionHand usingHand = usingLute ? player.getUsedItemHand() : null;

        // Багфикс (залипший наклон камеры / зависшая поза при смене слота посреди игры):
        // Если игрок переключил слот с лютни во время START/LOOP/END, сразу сбрасываем фазу и кость camera.
        if (!anyLute || (activeHand != null && !(player.getItemInHand(activeHand).getItem() instanceof LuteItem))) {
            if (phase != Phase.IDLE) {
                reset();
            } else {
                bodyPendulum.update(dt, yawVel, pitchVel, horizSpeed, verticalVel, true);
            }
            return;
        }

        if (usingHand != null) {
            activeHand = usingHand;
        } else if (activeHand == null) {
            activeHand = mainIsLute ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        }

        switch (phase) {
            case IDLE -> {
                if (usingLute) {
                    phase = Phase.START;
                    clipPlayer.play(FpClipLoader.INSTANCE.get(CLIP_START), true);
                }
            }
            case START -> {
                if (!usingLute) {
                    phase = Phase.END;
                    clipPlayer.play(FpClipLoader.INSTANCE.get(CLIP_END), true);
                } else if (clipPlayer.isFinished()) {
                    phase = Phase.LOOP;
                    clipPlayer.play(FpClipLoader.INSTANCE.get(CLIP_LOOP), true);
                }
            }
            case LOOP -> {
                if (!usingLute) {
                    phase = Phase.END;
                    clipPlayer.play(FpClipLoader.INSTANCE.get(CLIP_END), true);
                }
            }
            case END -> {
                if (usingLute) {
                    phase = Phase.START;
                    clipPlayer.play(FpClipLoader.INSTANCE.get(CLIP_START), true);
                } else if (clipPlayer.isFinished()) {
                    phase = Phase.IDLE;
                    clipPlayer.reset();
                    FpCameraFeedbackHandler.setClipCameraPose(0.0F, 0.0F, 0.0F);
                }
            }
        }

        if (phase != Phase.IDLE) {
            clipPlayer.update(dt);
            clipPlayer.sampleInto(currentFrame);
            float p = clipPlayer.getProgress();
            float targetRightPlay = switch (phase) {
                case START -> FpEasing.EASE_IN_OUT_CUBIC.eval((p - 0.25F) / 0.70F);
                case LOOP -> 1.0F;
                case END -> 1.0F - FpEasing.EASE_IN_OUT_CUBIC.eval((p - 0.05F) / 0.70F);
                default -> 0.0F;
            };
            float targetLeftVis = switch (phase) {
                case START -> FpEasing.EASE_OUT_CUBIC.eval(p / 0.75F);
                case LOOP -> 1.0F;
                case END -> 1.0F - FpEasing.EASE_IN_OUT_CUBIC.eval(p / 0.80F);
                default -> 0.0F;
            };
            rightHandPlayBlend = DeltaTimeTracker.damp(rightHandPlayBlend, targetRightPlay, 18.0F, dt);
            leftHandVisibility = DeltaTimeTracker.damp(leftHandVisibility, targetLeftVis, 18.0F, dt);
            playPoseBlend = Mth.clamp(-currentFrame.mainItemGrip.tx / (-JSON_PLAY_TX), 0.0F, 1.15F);
            FpCameraFeedbackHandler.setClipCameraPose(
                    currentFrame.camera.rx,
                    currentFrame.camera.ry,
                    currentFrame.camera.rz
            );
        } else {
            currentFrame.setZero();
            rightHandPlayBlend = DeltaTimeTracker.damp(rightHandPlayBlend, 0.0F, 16.0F, dt);
            leftHandVisibility = DeltaTimeTracker.damp(leftHandVisibility, 0.0F, 16.0F, dt);
            playPoseBlend = DeltaTimeTracker.damp(playPoseBlend, 0.0F, 16.0F, dt);
        }

        if (landingImpact > 0.01F && phase == Phase.IDLE) {
            bodyPendulum.addImpulse(landingImpact * 48.0F, landingImpact * 14.0F);
        }
        boolean suppressPendulum = (phase != Phase.IDLE) && currentFrame.disablePendulum;
        bodyPendulum.update(dt, yawVel, pitchVel, horizSpeed, verticalVel, suppressPendulum);
    }

    /**
     * Подавляет рендер пустой основной руки во время двуручной игры на лютне из левого слота,
     * чтобы не появлялась третья «призрачная» рука.
     */
    public boolean shouldSuppressEmptyMainHand(LocalPlayer player, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || !stack.isEmpty() || player == null) {
            return false;
        }
        return phase != Phase.IDLE
                && activeHand == InteractionHand.OFF_HAND
                && player.getOffhandItem().getItem() instanceof LuteItem;
    }

    /**
     * Рендерит 3D-лютню и видимые 3D-руки игрока:
     * - В IDLE: 1 рука держит гриф, корпус мягко покачивается маятником.
     * - В START/LOOP/END: левая рука держит гриф (и двигается по ладам), правая перебирает струны.
     *
     * Руки рендерятся в пространстве камеры по преобразованным мировым координатам точек грифа и струн
     * (transformPosition), поэтому оба предплечья всегда естественно входят из нижних углов экрана,
     * а кулаки математически точно приварены к грифу и струнам без зазора.
     */
    public void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            LocalPlayer player,
            InteractionHand hand,
            HumanoidArm arm,
            ItemStack stack,
            float equipDrop,
            FpPose calmProcedural) {

        boolean isActiveController = (activeHand == null || activeHand == hand);
        boolean showPlayingPose = isActiveController && (phase != Phase.IDLE || playPoseBlend > 0.01F);

        float idleSign = (arm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        float clampedBlend = Mth.clamp(playPoseBlend, 0.0F, 1.0F);
        float swayY = showPlayingPose ? (currentFrame.mainItemGrip.ty - JSON_PLAY_TY * playPoseBlend) : 0.0F;
        float swayZ = showPlayingPose ? currentFrame.mainItemGrip.tz : 0.0F;
        float swayRx = showPlayingPose ? (currentFrame.mainItemGrip.rx - JSON_PLAY_RX * playPoseBlend) : 0.0F;
        float swayRy = showPlayingPose ? (currentFrame.mainItemGrip.ry - JSON_PLAY_RY * playPoseBlend) : 0.0F;
        float swayRz = showPlayingPose ? (currentFrame.mainItemGrip.rz - JSON_PLAY_RZ * playPoseBlend) : 0.0F;

        float calmMul = showPlayingPose ? (0.35F + 0.30F * (1.0F - clampedBlend)) : 0.65F;
        float procX = calmProcedural.tx * calmMul;
        float procY = calmProcedural.ty * calmMul;
        float procRz = calmProcedural.rz * calmMul;

        // Позиция грифа в пространстве камеры
        float neckX = Mth.lerp(playPoseBlend, idleSign * IDLE_NECK_X, PLAY_NECK_X) + procX;
        float neckY = Mth.lerp(playPoseBlend, IDLE_NECK_Y, PLAY_NECK_Y) + equipDrop + swayY + procY;
        float neckZ = Mth.lerp(playPoseBlend, IDLE_NECK_Z, PLAY_NECK_Z) + swayZ;

        // Сферическая интерполяция ориентации лютни (SLERP без gimbal lock)
        qIdle.identity().rotationYXZ(
                IDLE_LUTE_ROT.ry * idleSign * DEG2RAD,
                (IDLE_LUTE_ROT.rx + bodyPendulum.pitchDeg()) * DEG2RAD,
                (IDLE_LUTE_ROT.rz + bodyPendulum.rollDeg()) * idleSign * DEG2RAD
        );
        qPlay.identity().rotationYXZ(
                (PLAY_LUTE_ROT.ry + swayRy) * DEG2RAD,
                (PLAY_LUTE_ROT.rx + swayRx) * DEG2RAD,
                (PLAY_LUTE_ROT.rz + swayRz + procRz) * DEG2RAD
        );
        if (qIdle.dot(qPlay) < 0.0F) {
            qPlay.set(-qPlay.x, -qPlay.y, -qPlay.z, -qPlay.w);
        }
        qOut.set(qIdle).slerp(qPlay, clampedBlend);

        // 1. Рендерим саму 3D-лютню, вращая её строго вокруг точки хвата грифа (NECK_MID)
        poseStack.pushPose();
        poseStack.translate(neckX, neckY, neckZ);
        poseStack.mulPose(qOut);
        poseStack.translate(-NECK_MID_X, -NECK_MID_Y, -NECK_MID_Z);

        // Вычисляем точные координаты грифа и струн в локальном пространстве камеры через qOut
        neckCam.set(neckX, neckY, neckZ);
        stringsOffset.set(STRINGS_MID_X - NECK_MID_X, STRINGS_MID_Y - NECK_MID_Y, STRINGS_MID_Z - NECK_MID_Z);
        qOut.transform(stringsOffset);
        stringsCam.set(neckX + stringsOffset.x, neckY + stringsOffset.y, neckZ + stringsOffset.z);

        poseStack.pushPose();
        poseStack.scale(LUTE_SCALE, LUTE_SCALE, LUTE_SCALE);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                player,
                stack,
                ItemDisplayContext.NONE,
                false,
                poseStack,
                buffer,
                player.level(),
                packedLight,
                OverlayTexture.NO_OVERLAY,
                player.getId() + 77
        );
        poseStack.popPose();
        poseStack.popPose();

        // 2. Видимые 3D-руки в пространстве камеры (естественный вход предплечий из нижних углов экрана)
        if (!showPlayingPose) {
            // IDLE: одна рука держит лютню за гриф
            float idlePron = -10.0F;
            FpArmRenderer.renderArm(
                    poseStack, buffer, packedLight, player, arm,
                    idleSign * neckCam.x, neckCam.y, neckCam.z,
                    -64.0F, 18.0F, -12.0F, idlePron, ARM_SCALE
            );
            return;
        }

        // PLAYING: левая рука держит гриф и сдвигается по ладам
        boolean canShowLeftArm = (hand == InteractionHand.OFF_HAND) || player.getOffhandItem().isEmpty();
        if (leftHandVisibility > 0.02F && canShowLeftArm) {
            FpPose off = currentFrame.offArm;
            float lx = neckCam.x + off.tx * leftHandVisibility;
            float ly = neckCam.y + off.ty * leftHandVisibility;
            float lz = neckCam.z + off.tz * leftHandVisibility;
            // FpArmRenderer.renderArm умножает anchorX на sideSign (-1 для LEFT), поэтому передаём -lx
            FpArmRenderer.renderArm(
                    poseStack, buffer, packedLight, player, HumanoidArm.LEFT,
                    -lx, ly, lz,
                    -62.0F + off.rx * 0.45F,
                    26.0F + off.ry * 0.45F,
                    -18.0F + off.rz * 0.45F,
                    28.0F,
                    ARM_SCALE
            );
        }

        // PLAYING: правая рука плавно переходит с грифа на струны и спокойно перебирает аккорды
        // (при лютне в левом слоте и занятой правой руке не рисуем третью лишнюю руку)
        boolean canShowRightArm = (hand == InteractionHand.MAIN_HAND) || player.getMainHandItem().isEmpty();
        if (canShowRightArm) {
            float rb = rightHandPlayBlend;
            FpPose main = currentFrame.mainArm;
            float rx = Mth.lerp(rb, neckCam.x, stringsCam.x) + main.tx * rb;
            float ry = Mth.lerp(rb, neckCam.y, stringsCam.y) + main.ty * rb;
            float rz = Mth.lerp(rb, neckCam.z, stringsCam.z) + main.tz * rb;
            float armPitch = -64.0F + main.rx * 0.55F * rb;
            float armYaw = Mth.lerp(rb, 18.0F, 30.0F) + main.ry * 0.40F * rb;
            float armRoll = Mth.lerp(rb, -12.0F, -14.0F) + main.rz * 0.55F * rb;
            float armPron = Mth.lerp(rb, -10.0F, 12.0F);
            FpArmRenderer.renderArm(
                    poseStack, buffer, packedLight, player, HumanoidArm.RIGHT,
                    rx, ry, rz,
                    armPitch, armYaw, armRoll, armPron, ARM_SCALE
            );
        }
    }

    public void reset() {
        phase = Phase.IDLE;
        activeHand = null;
        rightHandPlayBlend = 0.0F;
        leftHandVisibility = 0.0F;
        playPoseBlend = 0.0F;
        clipPlayer.reset();
        currentFrame.setZero();
        bodyPendulum.reset();
        FpCameraFeedbackHandler.setClipCameraPose(0.0F, 0.0F, 0.0F);
    }
}
