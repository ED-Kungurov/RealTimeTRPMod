package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.item.ModItems;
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
        if (!entity.isUsingItem() || !entity.getUseItem().is(ModItems.LUTE.get())) {
            return;
        }
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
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

        holdArm.xRot = Mth.lerp(intro, holdArm.xRot, -0.88F + sway);
        holdArm.yRot = Mth.lerp(intro, holdArm.yRot, side * -0.45F);
        holdArm.zRot = Mth.lerp(intro, holdArm.zRot, side * 0.12F);

        strumArm.xRot = Mth.lerp(intro, strumArm.xRot, -0.92F + strumWave * 0.24F);
        strumArm.yRot = Mth.lerp(intro, strumArm.yRot, side * 0.62F);
        strumArm.zRot = Mth.lerp(intro, strumArm.zRot, side * (-0.18F + strumCos * 0.10F));

        model.head.xRot += Mth.sin(ageInTicks * 0.35F) * 0.05F * intro;
        model.head.zRot += Mth.cos(ageInTicks * 0.175F) * 0.04F * intro;
    }
}
