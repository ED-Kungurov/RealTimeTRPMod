package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.economy.EconomyMarketData;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Привязка дневного бюджета монет жителя к ванильному циклу пополнения запасов (restock).
 */
@Mixin(Villager.class)
public abstract class VillagerMixin {

    @Inject(method = "restock", at = @At("TAIL"))
    private void dndmod$resetBudgetOnRestock(CallbackInfo ci) {
        EconomyMarketData.resetBudgetOnRestock((Villager) (Object) this);
    }

    @Inject(method = "needsToRestock", at = @At("RETURN"), cancellable = true)
    private void dndmod$includeBudgetInRestockCheck(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && EconomyMarketData.needsBudgetRestock((Villager) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
