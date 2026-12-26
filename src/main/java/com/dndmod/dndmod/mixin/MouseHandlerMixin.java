package com.dndmod.dndmod.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
    private void dndmod$blockMouseDuringCrownOfMadness(double movementTime, CallbackInfo ci) {
        // БАГФИКС: Сильная тряска экрана при действии Короны безумия на игрока.
        // ПРИЧИНА: Ручной ввод мыши каждый кадр боролся с принудительным наведением камеры
        // на 20 TPS в ClientInputHandler. Блокируем поворот от мыши и обнуляем накопленные
        // дельты, чтобы камера плавно следовала за интерполированным углом поворота персонажа.
        if (this.minecraft.player != null && this.minecraft.player.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;
            ci.cancel();
        }
    }
}
