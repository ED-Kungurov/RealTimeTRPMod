package com.dndmod.dndmod.client.fp;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Переиспользуемый рендерер видимой 3D-руки игрока от первого лица в стиле Punchy!.
 * Поддерживает модели Steve (широкие руки) и Alex (Slim), зеркалится для левой руки
 * и может использоваться для оружия, щитов, свитков, инструментов барда и жестов заклинаний.
 */
public final class FpArmRenderer {

    // Точные координаты центра рукояти (4,4) для модели minecraft:item/handheld в FIRST_PERSON_RIGHT_HAND:
    // translation [1.13/16, 3.2/16, 1.13/16], rotationXYZ [0, -90, 25], scale 0.68.
    public static final float HANDHELD_HILT_X = 0.071F;
    public static final float HANDHELD_HILT_Y = -0.026F;
    public static final float HANDHELD_HILT_Z = -0.012F;

    public static final float DEFAULT_PITCH_DEG = -66.0F;
    public static final float DEFAULT_YAW_DEG = 20.0F;
    public static final float DEFAULT_ROLL_DEG = -14.0F;
    public static final float DEFAULT_SCALE = 0.86F;

    // Точка опоры правой/щипковой руки возле розетки корпуса lute_3d.json
    public static final float LUTE_ANCHOR_X = 0.06F;
    public static final float LUTE_ANCHOR_Y = -0.04F;
    public static final float LUTE_ANCHOR_Z = -0.04F;

    private FpArmRenderer() {
    }

    /**
     * Рендерит 3D-руку, жёстко привязанную к рукояти стандартного оружия item/handheld.
     */
    public static void renderHandheldArm(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            AbstractClientPlayer player,
            HumanoidArm arm,
            float pronationDeg) {
        renderArm(
                poseStack,
                buffer,
                packedLight,
                player,
                arm,
                HANDHELD_HILT_X,
                HANDHELD_HILT_Y,
                HANDHELD_HILT_Z,
                DEFAULT_PITCH_DEG,
                DEFAULT_YAW_DEG,
                DEFAULT_ROLL_DEG,
                pronationDeg,
                DEFAULT_SCALE
        );
    }

    /**
     * Рендерит ведущую 3D-руку барда (щипок/перебор струн над корпусом лютни).
     */
    public static void renderLuteStrumArm(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            AbstractClientPlayer player,
            HumanoidArm arm,
            float pronationDeg) {
        renderArm(
                poseStack,
                buffer,
                packedLight,
                player,
                arm,
                LUTE_ANCHOR_X,
                LUTE_ANCHOR_Y,
                LUTE_ANCHOR_Z,
                -64.0F,
                22.0F,
                -14.0F,
                pronationDeg,
                0.84F
        );
    }

    /**
     * Рендерит вторую 3D-руку барда, поддерживающую гриф лютни (ладонь развёрнута под гриф).
     */
    public static void renderLuteFretArm(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            AbstractClientPlayer player,
            HumanoidArm arm) {
        renderArm(
                poseStack,
                buffer,
                packedLight,
                player,
                arm,
                LUTE_ANCHOR_X,
                LUTE_ANCHOR_Y,
                LUTE_ANCHOR_Z,
                -64.0F,
                22.0F,
                -14.0F,
                28.0F,
                0.84F
        );
    }

    /**
     * Универсальный рендер видимой 3D-руки относительно произвольной точки опоры (anchor) в PoseStack.
     *
     * Багфикс (невидимая рука от 1-го лица):
     * Ранее FpHandRenderHandler использовал трансформы из ванильного renderMapHand
     * (RY(92), RX(45), RZ(-41), T(0.30, -1.08, 0.44)) внутри локальной системы оружия (0.52, -0.50, -0.72).
     * Из-за этого кулак улетал за пределы экрана вниз (NDC y ≈ -3.43), а плечо оказывалось за камерой (z > 0).
     * Теперь рука привязана напрямую к точке рукояти, а дополнительный поворот RY(180°) задаёт
     * правильную анатомическую ориентацию (большой палец вверх, внешний рукав наружу, ладонь к рукояти).
     */
    public static void renderArm(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            AbstractClientPlayer player,
            HumanoidArm arm,
            float anchorX,
            float anchorY,
            float anchorZ,
            float pitchDeg,
            float yawDeg,
            float rollDeg,
            float pronationDeg,
            float scale) {
        if (player == null || player.isInvisible()) {
            return;
        }
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        float centerX = slim ? (5.5F / 16.0F) : (6.0F / 16.0F);
        float fistY = slim ? (11.0F / 16.0F) : (10.5F / 16.0F);
        float sideSign = (arm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;

        poseStack.pushPose();
        poseStack.translate(sideSign * anchorX, anchorY, anchorZ);
        poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * rollDeg));
        // Разворот на 180° вокруг продольной оси руки ставит сторону большого пальца (-Z) вверх (+Y),
        // внешний рукав (-X правой / +X левой) наружу, а ладонь внутрь к рукояти оружия.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F + sideSign * pronationDeg));
        poseStack.scale(scale, scale, scale);
        poseStack.translate(sideSign * centerX, -fistY, 0.0F);

        if (arm == HumanoidArm.RIGHT) {
            playerRenderer.renderRightHand(poseStack, buffer, packedLight, player);
        } else {
            playerRenderer.renderLeftHand(poseStack, buffer, packedLight, player);
        }
        poseStack.popPose();
    }
}
