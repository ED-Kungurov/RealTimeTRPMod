package com.dndmod.dndmod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {

    @Inject(method = "renderItemHotbar", at = @At("HEAD"))
    private void onRenderItemHotbarHead(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        guiGraphics.pose().pushPose();
        // Применяем Y-смещение для плавной анимации sliding
        guiGraphics.pose().translate(0.0F, com.dndmod.dndmod.client.HotbarAnimationManager.getYOffset(), 0.0F);

        // Применяем кастомный цвет шейдера для фона хотбара
        float[] color = com.dndmod.dndmod.client.HotbarAnimationManager.getShaderColor();
        RenderSystem.setShaderColor(color[0], color[1], color[2], 1.0F);
    }

    @Inject(
        method = "renderItemHotbar",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableBlend()V", ordinal = 0)
    )
    private void onBeforeItemRender(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        // Сбрасываем цвет шейдера перед рендером иконок предметов
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Inject(method = "renderItemHotbar", at = @At("TAIL"))
    private void onRenderItemHotbarTail(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        guiGraphics.pose().popPose();
    }

    @WrapOperation(
        method = "renderItemHotbar",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;")
    )
    private Object wrapGetHotbarItem(NonNullList<ItemStack> list, int index, Operation<Object> original) {
        if (com.dndmod.dndmod.client.HotbarAnimationManager.isPhase1()) {
            return com.dndmod.dndmod.client.HotbarAnimationManager.getCachedItem(index);
        }
        return original.call(list, index);
    }

    @WrapOperation(
        method = "renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;")
    )
    private net.minecraft.network.chat.Component wrapSelectedItemHoverName(ItemStack stack, Operation<net.minecraft.network.chat.Component> original) {
        if (com.dndmod.dndmod.item.ItemIdentificationManager.isHiddenPotterySherd(
                stack, com.dndmod.dndmod.client.ClientCharacterData.knownLoreItems)) {
            return net.minecraft.network.chat.Component.translatable("item.dndmod.unknown_pottery_sherd");
        }
        return original.call(stack);
    }
}
