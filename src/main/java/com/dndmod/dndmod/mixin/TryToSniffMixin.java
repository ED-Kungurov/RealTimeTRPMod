package com.dndmod.dndmod.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.entity.ai.behavior.warden.TryToSniff")
public class TryToSniffMixin {

    @Inject(method = "create()Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;", at = @At("HEAD"), cancellable = true)
    private static void onCreate(CallbackInfoReturnable<net.minecraft.world.entity.ai.behavior.BehaviorControl<LivingEntity>> cir) {
        // БАГФИКС: Игра вылетала при загрузке AI-активностей Вардена из-за неверной попытки инъекции в метод checkExtraStartConditions класса TryToSniff.
        // ПРИЧИНА СБОЯ: Класс TryToSniff не наследует Behavior, а является утилитарным фабричным классовым контейнером для статического метода create().
        // РЕШЕНИЕ: Перехватываем вызов фабричного метода create() и возвращаем заглушку Behavior, которая всегда возвращает false при проверке условий старта.
        cir.setReturnValue(new net.minecraft.world.entity.ai.behavior.Behavior<LivingEntity>(com.google.common.collect.ImmutableMap.of()) {
            @Override
            protected boolean checkExtraStartConditions(ServerLevel level, LivingEntity owner) {
                return false;
            }
        });
    }
}
