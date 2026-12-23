package com.dndmod.dndmod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {

    @WrapOperation(
        method = "onHitEntity",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z")
    )
    private boolean wrapOnHitEntityHurt(Entity entity, DamageSource source, float amount, Operation<Boolean> original) {
        boolean realResult = original.call(entity, source, amount);
        if (!realResult && ((AbstractArrow) (Object) this).getPierceLevel() > 0) {
            return true;
        }
        return realResult;
    }
}
