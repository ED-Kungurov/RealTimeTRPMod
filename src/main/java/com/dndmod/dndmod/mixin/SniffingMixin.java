package com.dndmod.dndmod.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.entity.ai.behavior.warden.Sniffing")
public class SniffingMixin {

    @Inject(method = "start(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/warden/Warden;J)V", at = @At("HEAD"), cancellable = true)
    private void onStart(ServerLevel level, Warden owner, long gameTime, CallbackInfo ci) {
        // БАГФИКС: Игра могла вылетать из-за попытки инъекции в метод checkExtraStartConditions, который не переопределен в классе Sniffing.
        // ПРИЧИНА СБОЯ: Попытка заинжектиться в метод родительского класса Behavior без переопределения приводила к ошибке поиска цели.
        // РЕШЕНИЕ: Инжектимся в действительно переопределенные методы start и canStillUse. Метод start отменяем, чтобы не воспроизводился звук нюха.
        ci.cancel();
    }

    @Inject(method = "canStillUse(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/warden/Warden;J)Z", at = @At("HEAD"), cancellable = true)
    private void onCanStillUse(ServerLevel level, Warden owner, long gameTime, CallbackInfoReturnable<Boolean> cir) {
        // БАГФИКС: Игра могла вылетать из-за попытки инъекции в метод checkExtraStartConditions, который не переопределен в классе Sniffing.
        // РЕШЕНИЕ: Принудительно заставляем canStillUse возвращать false, завершая выполнение поведения нюха при первой же проверке.
        cir.setReturnValue(false);
    }
}
