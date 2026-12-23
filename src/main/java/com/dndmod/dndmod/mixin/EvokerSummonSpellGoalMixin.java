package com.dndmod.dndmod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "net.minecraft.world.entity.monster.Evoker$EvokerSummonSpellGoal")
public class EvokerSummonSpellGoalMixin {

    @WrapOperation(
        method = "canUse",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I")
    )
    private int wrapVexChanceRoll(RandomSource random, int bound, Operation<Integer> original) {
        // В ванилле EvokerSummonSpellGoal.canUse проверяет (super.canUse() && random.nextInt(8) + 1 > count).
        // Возврат 2 превращает условие в детерминированное (count < 3) без дублирования super.canUse().
        return 2;
    }

    @ModifyConstant(method = "performSpellCasting", constant = @Constant(intValue = 3))
    private int modifyVexCount(int original) {
        return 5; // Spawn 5 vexes instead of 3
    }
}
