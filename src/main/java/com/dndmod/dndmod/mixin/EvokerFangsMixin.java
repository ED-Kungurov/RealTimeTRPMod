package com.dndmod.dndmod.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EvokerFangs.class)
public class EvokerFangsMixin {
    @Inject(method = "<init>(Lnet/minecraft/world/level/Level;DDDFILnet/minecraft/world/entity/LivingEntity;)V", at = @At("TAIL"))
    private void onInit(Level level, double x, double y, double z, float yRot, int warmupDelay, LivingEntity owner, CallbackInfo ci) {
        if (owner != null && owner.getPersistentData().getBoolean("IsCircularFangAttack")) {
            ((EvokerFangs) (Object) this).getPersistentData().putBoolean("CircularAttack", true);
        }
    }
}
