package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.item.LuteItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public class HumanoidModelMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void onSetupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (entity.getPose() == Pose.SITTING) {
            model.riding = true;
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void onSetupAnimTail(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        applyDwarfProportions(entity, model);

        // БАГФИКС (свёрнутая набок голова после игры на лютне от 3-го лица):
        // Ванильный HumanoidModel.setupAnim пересчитывает head.xRot и head.yRot каждый кадр, но НИКОГДА
        // не сбрасывает head.zRot. Из-за прежнего `model.head.zRot += ...` наклон накапливался бесконечно
        // и навсегда сворачивал голову игрока на плечо даже после окончания игры на лютне.
        model.head.zRot = 0.0F;
        model.hat.zRot = 0.0F;

        if (!entity.isUsingItem() || !(entity.getUseItem().getItem() instanceof LuteItem instrument)) {
            return;
        }
        float useTicks = entity.getTicksUsingItem() + (ageInTicks - entity.tickCount);
        float intro = Mth.clamp(useTicks / 6.0F, 0.0F, 1.0F);
        intro = 1.0F - (1.0F - intro) * (1.0F - intro);

        HumanoidArm mainArm = entity.getMainArm();
        HumanoidArm holdSide = (entity.getUsedItemHand() == InteractionHand.MAIN_HAND) ? mainArm : mainArm.getOpposite();
        boolean holdingRight = (holdSide == HumanoidArm.RIGHT);
        ModelPart holdArm = holdingRight ? model.rightArm : model.leftArm;
        ModelPart strumArm = holdingRight ? model.leftArm : model.rightArm;
        float side = holdingRight ? 1.0F : -1.0F;

        float sway = Mth.sin(ageInTicks * 0.35F) * 0.05F;
        float strumWave = Mth.sin(ageInTicks * 0.95F);
        float strumCos = Mth.cos(ageInTicks * 0.95F);

        switch (instrument.getInstrumentKind()) {
            case LYRE -> {
                holdArm.xRot = Mth.lerp(intro, holdArm.xRot, -1.08F + sway * 0.30F);
                holdArm.yRot = Mth.lerp(intro, holdArm.yRot, side * -0.28F);
                holdArm.zRot = Mth.lerp(intro, holdArm.zRot, side * 0.08F);

                strumArm.xRot = Mth.lerp(intro, strumArm.xRot, -1.16F + strumWave * 0.14F);
                strumArm.yRot = Mth.lerp(intro, strumArm.yRot, side * (0.42F + strumCos * 0.08F));
                strumArm.zRot = Mth.lerp(intro, strumArm.zRot, side * (-0.12F + strumCos * 0.06F));

                model.head.xRot += Mth.sin(ageInTicks * 0.32F) * 0.03F * intro;
                model.head.zRot = Mth.cos(ageInTicks * 0.16F) * 0.035F * intro;
            }
            case FLUTE -> {
                holdArm.xRot = Mth.lerp(intro, holdArm.xRot, -1.42F + sway * 0.15F);
                holdArm.yRot = Mth.lerp(intro, holdArm.yRot, side * -0.32F);
                holdArm.zRot = Mth.lerp(intro, holdArm.zRot, side * 0.14F);

                strumArm.xRot = Mth.lerp(intro, strumArm.xRot, -1.40F + strumWave * 0.04F);
                strumArm.yRot = Mth.lerp(intro, strumArm.yRot, side * (0.44F + strumCos * 0.03F));
                strumArm.zRot = Mth.lerp(intro, strumArm.zRot, side * -0.18F);

                model.head.xRot += Mth.sin(ageInTicks * 0.28F) * 0.025F * intro;
                model.head.zRot = Mth.cos(ageInTicks * 0.18F) * 0.03F * intro;
            }
            default -> {
                holdArm.xRot = Mth.lerp(intro, holdArm.xRot, -0.92F + sway * 0.35F);
                holdArm.yRot = Mth.lerp(intro, holdArm.yRot, side * -0.42F);
                holdArm.zRot = Mth.lerp(intro, holdArm.zRot, side * 0.10F);

                strumArm.xRot = Mth.lerp(intro, strumArm.xRot, -1.04F + strumWave * 0.18F);
                strumArm.yRot = Mth.lerp(intro, strumArm.yRot, side * (0.58F + strumCos * 0.08F));
                strumArm.zRot = Mth.lerp(intro, strumArm.zRot, side * (-0.16F + strumCos * 0.08F));

                model.head.xRot += Mth.sin(ageInTicks * 0.35F) * 0.035F * intro;
                model.head.zRot = Mth.cos(ageInTicks * 0.175F) * 0.04F * intro;
            }
        }
        // Синхронизируем слой волос/шляпы и рукава сразу после правки головы и рук в @At("TAIL")
        model.hat.copyFrom(model.head);
        if (model instanceof net.minecraft.client.model.PlayerModel<?> pm) {
            pm.leftSleeve.copyFrom(pm.leftArm);
            pm.rightSleeve.copyFrom(pm.rightArm);
        }
    }

    // БАГФИКС 1: У дварфа вытягивалась голова при взгляде вверх/вниз.
    // ПРИЧИНА: Ранее в PlayerRendererMixin применялся неравномерный poseStack.scale(1.38, 1.0, 1.30) ко всей модели, что искажало повернутую по X голову (shear).
    // БАГФИКС 2: У дварфа полностью пропадали ноги (модель парили над тенью).
    // ПРИЧИНА: HumanoidModel.setupAnim не сбрасывает leftLeg.x/rightLeg.x (в отличие от рук), поэтому относительный сдвиг `+= 0.45F` / `-= 0.45F` накапливался каждый кадр (60+ раз в сек.) и уводил ноги далеко за экран.
    // РЕШЕНИЕ: Перед применением пропорций всегда сбрасываем xScale/yScale/zScale в 1.0 и восстанавливаем X из getInitialPose().x (корректно для Steve ±5.0, Alex ±4.5, ног ±1.9 и мобов), а для дварфа задаём абсолютное смещение от initialPose.x.
    private static void applyDwarfProportions(LivingEntity entity, HumanoidModel<?> model) {
        resetPartScale(model.head);
        resetPartScale(model.hat);
        resetPartScale(model.body);
        resetPartScaleAndX(model.leftArm);
        resetPartScaleAndX(model.rightArm);
        resetPartScaleAndX(model.leftLeg);
        resetPartScaleAndX(model.rightLeg);
        if (model instanceof net.minecraft.client.model.PlayerModel<?> pmReset) {
            resetPartScale(pmReset.jacket);
            resetPartScaleAndX(pmReset.leftSleeve);
            resetPartScaleAndX(pmReset.rightSleeve);
            resetPartScaleAndX(pmReset.leftPants);
            resetPartScaleAndX(pmReset.rightPants);
        }

        if (!(entity instanceof net.minecraft.world.entity.player.Player player)) {
            return;
        }
        var scaleAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        var racialMod = scaleAttr != null ? scaleAttr.getModifier(com.dndmod.dndmod.event.ModEvents.RACIAL_SCALE_MOD_ID) : null;
        boolean isDwarf = racialMod != null && Math.abs(racialMod.amount() - (-0.18)) < 0.01;
        if (!isDwarf && player.isLocalPlayer()
                && com.dndmod.dndmod.client.ClientCharacterData.characterCreated
                && com.dndmod.dndmod.client.ClientCharacterData.characterRace == com.dndmod.dndmod.character.CharacterRace.DWARF) {
            isDwarf = true;
        }
        if (!isDwarf) {
            return;
        }

        // Голова и шляпа — строго равномерный масштаб (куб не деформируется при наклоне камеры)
        model.head.xScale = model.head.yScale = model.head.zScale = 1.12F;
        model.hat.xScale = model.hat.yScale = model.hat.zScale = 1.12F;

        // Торс шире и плотнее в локальных координатах
        model.body.xScale = 1.30F;
        model.body.yScale = 1.0F;
        model.body.zScale = 1.24F;

        // Руки шире и раздвинуты по плечам абсолютно от initialPose.x, чтобы не врезались в широкий торс
        model.leftArm.xScale = 1.20F;
        model.leftArm.yScale = 1.0F;
        model.leftArm.zScale = 1.20F;
        model.leftArm.x = model.leftArm.getInitialPose().x + 1.55F;

        model.rightArm.xScale = 1.20F;
        model.rightArm.yScale = 1.0F;
        model.rightArm.zScale = 1.20F;
        model.rightArm.x = model.rightArm.getInitialPose().x - 1.55F;

        // Ноги плотнее и слегка разнесены абсолютно от initialPose.x (без накопления между кадрами)
        model.leftLeg.xScale = 1.24F;
        model.leftLeg.yScale = 1.0F;
        model.leftLeg.zScale = 1.22F;
        model.leftLeg.x = model.leftLeg.getInitialPose().x + 0.45F;

        model.rightLeg.xScale = 1.24F;
        model.rightLeg.yScale = 1.0F;
        model.rightLeg.zScale = 1.22F;
        model.rightLeg.x = model.rightLeg.getInitialPose().x - 0.45F;

        if (model instanceof net.minecraft.client.model.PlayerModel<?> pm) {
            pm.hat.copyFrom(pm.head);
            pm.jacket.copyFrom(pm.body);
            pm.leftSleeve.copyFrom(pm.leftArm);
            pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftPants.copyFrom(pm.leftLeg);
            pm.rightPants.copyFrom(pm.rightLeg);
        }
    }

    private static void resetPartScale(ModelPart part) {
        part.xScale = 1.0F;
        part.yScale = 1.0F;
        part.zScale = 1.0F;
    }

    private static void resetPartScaleAndX(ModelPart part) {
        resetPartScale(part);
        part.x = part.getInitialPose().x;
    }
}
