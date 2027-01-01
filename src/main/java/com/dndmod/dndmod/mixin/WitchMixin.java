package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.MobSpecialMechanicsHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Позволяет Ведьме бросать особые D&D-зелья: немоту (против кастеров),
 * очарование и сон (против ближников).
 */
@Mixin(Witch.class)
public class WitchMixin {

    @Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
    private void dndmod$onPerformRangedAttack(LivingEntity target, float velocity, CallbackInfo ci) {
        Witch self = (Witch) (Object) this;
        if (!self.level().isClientSide() && MobSpecialMechanicsHandler.tryThrowSpecialWitchPotion(self, target)) {
            ci.cancel();
        }
    }
}
