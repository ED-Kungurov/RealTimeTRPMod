package com.dndmod.dndmod.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(method = "isBodyVisible", at = @At("HEAD"), cancellable = true)
    private void onIsBodyVisible(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity.getPersistentData().contains("GaseousFormExpiry")) {
            cir.setReturnValue(false); // Force bodyVisible = false to trigger translucent spectator rendering
        }
    }

    @WrapWithCondition(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"
        )
    )
    private boolean shouldRenderLayer(RenderLayer<?, ?> layer, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                      Entity entity, float limbSwing, float limbSwingAmount, float partialTick,
                                      float ageInTicks, float netHeadYaw, float headPitch) {
        // ФИКС БАГА: Броня и предметы в руках оставались видимыми, когда игрок находился под эффектом невидимости.
        // ПРИЧИНА СБОЯ: Ванильный рендерер LivingEntityRenderer отрисовывает все зарегистрированные слои (RenderLayer) без проверки флага невидимости для самих слоев.
        // РЕШЕНИЕ: Если сущность имеет эффект INVISIBILITY, пропускаем рендер слоев через @WrapWithCondition.
        return !(entity instanceof LivingEntity le && le.hasEffect(MobEffects.INVISIBILITY));
    }
}
