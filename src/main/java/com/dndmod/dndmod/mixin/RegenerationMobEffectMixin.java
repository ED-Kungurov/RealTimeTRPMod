package com.dndmod.dndmod.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.effect.RegenerationMobEffect")
public class RegenerationMobEffectMixin {

    @Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
    private void onApplyEffectTick(LivingEntity entity, int amplifier, CallbackInfoReturnable<Boolean> cir) {
        if (entity.getHealth() < entity.getMaxHealth()) {
            float amount = 3.0F * (amplifier + 1);
            entity.heal(amount);
        }
        cir.setReturnValue(true);
    }

    @Inject(method = "shouldApplyEffectTickThisTick", at = @At("HEAD"), cancellable = true)
    private void onShouldApplyEffectTickThisTick(int duration, int amplifier, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(duration % 120 == 0);
    }
}
