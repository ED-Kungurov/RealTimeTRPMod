package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.FpPose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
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
            float dt = DeltaTimeTracker.dt();
            FpAnimationManager.get().updateFrame(
                    player,
                    dt,
                    event.getPartialTick().getGameTimeDeltaPartialTick(false)
            );
            FpLuteController.get().updateFrame(player, dt);
            FpSpellCastController.get().updateFrame(player, dt);
            FpClassAbilityController.get().updateFrame(player, dt);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (com.dndmod.dndmod.client.ClientDarknessRenderer.isPlayerInMagicalDarkness(mc)) {
            event.setCanceled(true);
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || player.isScoping()) {
            return;
        }
        if (!player.getPersistentData().getString("ActiveWildShape").isEmpty()) {
            return;
        }
        // Лютня барда (CALM SLE, видимые 3D-руки, без модификации камеры) перехватывается первой только
        // во время активной игры (ПКМ).
        // ФИКС БАГА (конфликт 3 рук: лютня в покое + подготовка заклинания на раскладках C/Z):
        // Ранее idle-лютня в левой руке или на раскладке 0 перехватывала RenderHandEvent до
        // FpSpellCastController и мешала двуручной подготовке/касту заклинаний.
        if (FpLuteController.get().isActivelyPlaying() && FpLuteController.get().tryRenderHand(event, player)) {
            return;
        }
        // Двуручные анимации подготовки и каста для всех 8 школ магии (без фокусировки или с посохом/жезлом,
        // зеркалирование RIGHT <-> LEFT, камера строго 0.0°).
        if (FpSpellCastController.get().tryRenderHand(event, player)) {
            return;
        }
        // Классовые действия и бонусные действия с учётом PresentationMode, занятости рук
        // (R <-> L зеркалирование, сохранение щита/оружия во второй руке) и Camera Lock 0.0°.
        if (FpClassAbilityController.get().tryRenderHand(event, player)) {
            return;
        }
        if (FpLuteController.get().tryRenderHand(event, player)) {
            return;
        }
        if (player.isUsingItem()) {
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

        event.setCanceled(true);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();

        // Базовое положение плеча/предплечья в пространстве камеры + 6-слойная поза Punchy!
        // Приподнято до (0.50, -0.38, -0.78), чтобы видимая 3D-рука и кулак всегда оставались в кадре.
        FpAnimationManager mgr = FpAnimationManager.get();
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
