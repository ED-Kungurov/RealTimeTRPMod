package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.util.ClientLayoutHelper;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {

    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void onDrop(boolean dropAll, CallbackInfoReturnable<Boolean> cir) {
        int activeLayout = ClientLayoutHelper.getActiveInteractiveLayout();
        if (activeLayout != 0) {
            cir.setReturnValue(false); // Cancel client drop prediction
        }
    }

    @WrapOperation(
        method = "isMovingSlowly()Z",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isCrouching()Z"
        )
    )
    // ФИКС БАГА: Опция "Аспект Волка" (aspect_wolf) не убирала замедление при подкрадывании на клиенте.
    // ПРИЧИНА СБОЯ: LocalPlayerMixin читал серверную capability CharacterCapability.getCharacterData(player), которая не синхронизируется с клиентом напрямую; данные персонажа на клиенте хранятся в ClientCharacterData.
    private boolean wrapIsCrouchingInIsMovingSlowly(LocalPlayer player, Operation<Boolean> original) {
        if (ClientCharacterData.characterCreated && ClientCharacterData.hasSubclassOption("aspect_wolf")) {
            return false;
        }
        return original.call(player);
    }
}
