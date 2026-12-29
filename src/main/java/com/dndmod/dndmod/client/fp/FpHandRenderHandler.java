package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.FpPose;
import com.dndmod.dndmod.item.LuteItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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
        if (player == null || player.isScoping()) {
            return;
        }
        if (!player.getPersistentData().getString("ActiveWildShape").isEmpty()) {
            return;
        }

        InteractionHand hand = event.getHand();
        ItemStack stack = event.getItemStack();
        FpAnimationManager mgr = FpAnimationManager.get();

        // Подавляем пустую основную руку во время двуручной игры на лютне из левого слота
        if (mgr.lute().shouldSuppressEmptyMainHand(player, hand, stack)) {
            event.setCanceled(true);
            return;
        }

        // 3D-лютня барда (Punchy! v2): спокойное удержание за гриф в покое и двуручная игра при ПКМ
        if (stack.getItem() instanceof LuteItem) {
            HumanoidArm arm = (hand == InteractionHand.MAIN_HAND)
                    ? player.getMainArm()
                    : player.getMainArm().getOpposite();
            float equipDrop = event.getEquipProgress() * -0.45F;
            mgr.sampleCalmProceduralInto(ARM_POSE);
            event.setCanceled(true);
            mgr.lute().render(
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight(),
                    player,
                    hand,
                    arm,
                    stack,
                    equipDrop,
                    ARM_POSE
            );
            return;
        }

        if (player.isUsingItem()) {
            return;
        }
        if (!ClientCharacterData.characterCreated || !ClientCharacterData.hasFeature(ClassFeatureType.SNEAK_ATTACK)) {
            return;
        }
        if (FpSneakAttackState.resolveStyle(stack) == FpSneakAttackState.SneakWeaponStyle.NONE) {
            return;
        }

        HumanoidArm arm = (hand == InteractionHand.MAIN_HAND)
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        float sideSign = (arm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;

        event.setCanceled(true);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();

        // Базовое положение плеча/предплечья в пространстве камеры + 6-слойная поза Punchy!
        // Приподнято до (0.50, -0.38, -0.78), чтобы видимая 3D-рука и кулак всегда оставались в кадре.
        mgr.sampleArmPoseInto(hand, stack, ARM_POSE);
        float equipDrop = event.getEquipProgress() * -0.55F;

        poseStack.translate(sideSign * 0.50F, -0.38F + equipDrop, -0.78F);
        ARM_POSE.applyTo(poseStack, sideSign, 0.0F, -0.18F, 0.28F);

        // 1. Видимая 3D-рука игрока со скином и рукавом (Steve / Slim Alex), жёстко привязанная к рукояти
        float pronationDeg = mgr.sampleArmPronationDeg(hand, stack);
        FpArmRenderer.renderHandheldArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, arm, pronationDeg);

        // 2. Оружие вращается строго вокруг реального центра рукояти item/handheld (фикс отрыва
        // рукояти от кулака при перевороте в обратный хват и в фехтовальную стойку en-garde).
        poseStack.pushPose();
        mgr.sampleItemGripPoseInto(hand, stack, ITEM_GRIP_POSE);
        ITEM_GRIP_POSE.applyTo(
                poseStack, sideSign,
                FpArmRenderer.HANDHELD_HILT_X,
                FpArmRenderer.HANDHELD_HILT_Y,
                FpArmRenderer.HANDHELD_HILT_Z
        );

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
