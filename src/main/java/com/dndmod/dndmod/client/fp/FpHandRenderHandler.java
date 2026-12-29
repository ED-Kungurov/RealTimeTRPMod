package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.FpPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Рендерер видимых 3D-рук игрока и фехтовального оружия плута в стиле Punchy!.
 * Подменяет ванильный рендер только для плута с подходящим оружием (кинжал, короткий меч,
 * скимитар, рапира), не затрагивая ItemInHandRendererMixin (трезубец остаётся нетронутым).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class FpHandRenderHandler {

    private static final FpPose ARM_POSE = new FpPose();
    private static final FpPose ITEM_GRIP_POSE = new FpPose();

    private FpHandRenderHandler() {
    }

    @SubscribeEvent
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        DeltaTimeTracker.beginFrame();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            FpAnimationManager.get().updateFrame(
                    player,
                    DeltaTimeTracker.dt(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false)
            );
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isScoping() || player.isUsingItem()) {
            return;
        }
        if (!player.getPersistentData().getString("ActiveWildShape").isEmpty()) {
            return;
        }
        if (!ClientCharacterData.characterCreated || !ClientCharacterData.hasFeature(ClassFeatureType.SNEAK_ATTACK)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (FpSneakAttackState.resolveStyle(stack) == FpSneakAttackState.SneakWeaponStyle.NONE) {
            return;
        }

        InteractionHand hand = event.getHand();
        HumanoidArm arm = (hand == InteractionHand.MAIN_HAND)
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        float sideSign = (arm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;

        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        event.setCanceled(true);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();

        // Базовое положение плеча/предплечья в пространстве камеры + 6-слойная поза Punchy!
        FpAnimationManager mgr = FpAnimationManager.get();
        mgr.sampleArmPoseInto(hand, stack, ARM_POSE);
        float equipDrop = event.getEquipProgress() * -0.55F;

        poseStack.translate(sideSign * 0.52F, -0.50F + equipDrop, -0.72F);
        ARM_POSE.applyTo(poseStack, sideSign, 0.0F, -0.18F, 0.28F);

        // 1. Видимая 3D-рука игрока со скином и рукавом (Steve / Slim Alex)
        if (!player.isInvisible()) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * 92.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -41.0F));
            poseStack.translate(sideSign * 0.30F, -1.08F, 0.44F);
            if (arm == HumanoidArm.RIGHT) {
                playerRenderer.renderRightHand(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player);
            } else {
                playerRenderer.renderLeftHand(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player);
            }
            poseStack.popPose();
        }

        // 2. Оружие жёстко привязано к кисти; переворот в обратный хват / en-garde идёт вокруг рукояти
        poseStack.pushPose();
        mgr.sampleItemGripPoseInto(hand, stack, ITEM_GRIP_POSE);
        ITEM_GRIP_POSE.applyTo(poseStack, sideSign, 0.0F, -0.06F, 0.02F);

        ItemDisplayContext ctx = (arm == HumanoidArm.RIGHT)
                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;

        mc.getItemRenderer().renderStatic(
                player,
                stack,
                ctx,
                arm == HumanoidArm.LEFT,
                poseStack,
                event.getMultiBufferSource(),
                player.level(),
                event.getPackedLight(),
                OverlayTexture.NO_OVERLAY,
                player.getId() + ctx.ordinal()
        );
        poseStack.popPose();

        poseStack.popPose();
    }
}
