package com.dndmod.dndmod.mixin;

import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * БАГФИКС: Исправление проблемы с исчезновением обычных (однократных) и долгих (зацикленных) звуков.
 * ПРИЧИНА СБОЯ: В SoundEngine есть две перегрузки calculateVolume. Перегрузка calculateVolume(SoundInstance)
 * вызывается для обновления зацикленных звуков в тике, а calculateVolume(float, SoundSource) вызывается 
 * при первичном запуске всех звуков (включая обычные однократные). Старый миксин перехватывал только
 * версию для SoundInstance, из-за чего обычные звуки продолжали звучать на полной громкости.
 * РЕШЕНИЕ: Инжектируемся в базовый метод calculateVolume(float, SoundSource), который вызывается
 * в обоих случаях, гарантируя корректное приглушение как обычных однократных звуков, так и долгих зацикленных.
 */
@Mixin(SoundEngine.class)
public class SoundEngineMixin {
    @Shadow private boolean loaded;
    @Shadow private com.mojang.blaze3d.audio.Listener listener;
    @Shadow private net.minecraft.client.sounds.SoundEngineExecutor executor;

    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void onCalculateVolume(float volumeMultiplier, SoundSource source, CallbackInfoReturnable<Float> cir) {
        if (source != SoundSource.MUSIC) {
            float mult = com.dndmod.dndmod.client.ClientModEvents.soundMultiplier;
            cir.setReturnValue(cir.getReturnValue() * mult);
        }
    }

    /**
     * БАГФИКС: Исправление проблемы, когда игрок при управлении клоном не слышит звуки от своего оригинального тела.
     * ПРИЧИНА СБОЯ: SoundEngine.updateSource каждый кадр обновляет координаты слушателя (Listener) на координаты камеры (которая находится на клоне).
     * РЕШЕНИЕ: Перехватываем updateSource и, если игрок управляет клоном, устанавливаем координаты слушателя на координаты оригинального тела игрока (TrickeryCloneEntity).
     */
    @Inject(method = "updateSource(Lnet/minecraft/client/Camera;)V", at = @At("HEAD"), cancellable = true)
    private void onUpdateSource(net.minecraft.client.Camera renderInfo, CallbackInfo ci) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && mc.level != null && mc.player.getPersistentData().getBoolean("IsControllingClone")) {
            com.dndmod.dndmod.entity.TrickeryCloneEntity originalBody = null;
            for (net.minecraft.world.entity.Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof com.dndmod.dndmod.entity.TrickeryCloneEntity clone) {
                    if (clone.getOwnerUuid().map(uuid -> uuid.equals(mc.player.getUUID())).orElse(false)) {
                        originalBody = clone;
                        break;
                    }
                }
            }
            if (originalBody != null && this.loaded && renderInfo.isInitialized()) {
                com.mojang.blaze3d.audio.ListenerTransform listenertransform = new com.mojang.blaze3d.audio.ListenerTransform(
                    new net.minecraft.world.phys.Vec3(originalBody.getX(), originalBody.getY() + 1.62, originalBody.getZ()),
                    new net.minecraft.world.phys.Vec3(renderInfo.getLookVector()),
                    new net.minecraft.world.phys.Vec3(renderInfo.getUpVector())
                );
                this.executor.execute(() -> this.listener.setTransform(listenertransform));
                ci.cancel();
            }
        }
    }
}
