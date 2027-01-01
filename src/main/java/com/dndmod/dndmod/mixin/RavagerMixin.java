package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.MobSpecialMechanicsHandler;
import net.minecraft.world.entity.monster.Ravager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перехватывает рёв Разорителя для применения единого спасброска СИЛ (DC 16)
 * на откидывание и состояние «Распластан» (PRONE).
 */
@Mixin(Ravager.class)
public class RavagerMixin {

    @Inject(method = "roar", at = @At("HEAD"), cancellable = true)
    private void dndmod$onRoar(CallbackInfo ci) {
        Ravager self = (Ravager) (Object) this;
        if (!self.level().isClientSide()) {
            MobSpecialMechanicsHandler.handleRavagerRoar(self);
            ci.cancel();
        }
    }
}
