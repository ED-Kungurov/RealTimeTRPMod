package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.effect.ModEffects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Inject(method = "handleKeybinds", at = @At("HEAD"), cancellable = true)
    private void onHandleKeybinds(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (ModEffects.isIncapacitated(mc.player)) {
            while (mc.options.keyChat.consumeClick()) {
                mc.setScreen(new ChatScreen(""));
            }
            if (mc.screen == null && mc.getOverlay() == null && mc.options.keyCommand.consumeClick()) {
                mc.setScreen(new ChatScreen("/"));
            }
            while (mc.options.keyTogglePerspective.consumeClick()) {
                net.minecraft.client.CameraType cameratype = mc.options.getCameraType();
                mc.options.setCameraType(mc.options.getCameraType().cycle());
                if (cameratype.isFirstPerson() != mc.options.getCameraType().isFirstPerson()) {
                    mc.gameRenderer.checkEntityPostEffect(mc.options.getCameraType().isFirstPerson() ? mc.getCameraEntity() : null);
                }
                mc.levelRenderer.needsUpdate();
            }
            while (mc.options.keySmoothCamera.consumeClick()) {
                mc.options.smoothCamera = !mc.options.smoothCamera;
            }
            mc.options.keyUse.consumeClick();
            mc.options.keyAttack.consumeClick();
            mc.options.keyPickItem.consumeClick();
            mc.options.keyInventory.consumeClick();
            mc.options.keyDrop.consumeClick();
            mc.options.keySwapOffhand.consumeClick();
            for (KeyMapping keyMapping : mc.options.keyHotbarSlots) {
                keyMapping.consumeClick();
            }
            ci.cancel();
        }
    }
}
