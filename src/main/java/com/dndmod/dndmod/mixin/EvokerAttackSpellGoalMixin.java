package com.dndmod.dndmod.mixin;

import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.entity.monster.Evoker$EvokerAttackSpellGoal")
public class EvokerAttackSpellGoalMixin {
    
    @Shadow(aliases = "this$0")
    @Final
    private Evoker this$0;

    @Inject(method = "performSpellCasting", at = @At("HEAD"))
    private void onPerformSpellCastingHead(CallbackInfo ci) {
        LivingEntity target = this$0.getTarget();
        if (target != null && this$0.distanceToSqr(target) < 9.0) {
            this$0.getPersistentData().putBoolean("IsCircularFangAttack", true);
        } else {
            this$0.getPersistentData().putBoolean("IsCircularFangAttack", false);
        }
    }

    @Inject(method = "performSpellCasting", at = @At("TAIL"))
    private void onPerformSpellCastingTail(CallbackInfo ci) {
        this$0.getPersistentData().remove("IsCircularFangAttack");
    }
}
