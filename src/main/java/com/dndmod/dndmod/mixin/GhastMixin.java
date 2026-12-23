package com.dndmod.dndmod.mixin;

import net.minecraft.world.entity.monster.Ghast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Ghast.class)
public class GhastMixin {

    @Inject(method = "setCharging", at = @At("HEAD"), cancellable = true)
    private void onSetCharging(boolean charging, CallbackInfo ci) {
        if (charging) {
            Ghast self = (Ghast) (Object) this;
            if (com.dndmod.dndmod.event.ModEvents.isActionOnCooldown(self) ||
                com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(self)) {
                ci.cancel();
            }
        }
    }
}
