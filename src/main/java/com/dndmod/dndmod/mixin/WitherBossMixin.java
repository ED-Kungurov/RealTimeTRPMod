package com.dndmod.dndmod.mixin;


import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(WitherBoss.class)
public class WitherBossMixin {

    @ModifyConstant(
        method = "hurt",
        constant = @Constant(intValue = 20)
    )
    private int modifyDestroyBlocksTick(int original) {
        return 5;
    }

    @WrapOperation(
        method = "customServerAiStep",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;")
    )
    private Explosion wrapExplode(Level level, Entity entity, double x, double y, double z, float radius, boolean fire, Level.ExplosionInteraction interaction, Operation<Explosion> original) {
        return original.call(level, entity, x, y, z, 42.0F, fire, interaction);
    }
}
