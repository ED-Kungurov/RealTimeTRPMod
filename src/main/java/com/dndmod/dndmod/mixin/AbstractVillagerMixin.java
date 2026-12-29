package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.economy.VillagerTradeFilterHandler;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Фильтрация всех торгов жителей и странствующих торговцев (включая старых жителей и модовых):
 * оставляются только сделки, где слева присутствуют изумруды или кусочки изумруда.
 */
@Mixin(AbstractVillager.class)
public abstract class AbstractVillagerMixin {

    @Inject(method = "getOffers", at = @At("RETURN"))
    private void dndmod$filterReturnedOffers(CallbackInfoReturnable<MerchantOffers> cir) {
        VillagerTradeFilterHandler.filterOffersInPlace(cir.getReturnValue());
    }

    @ModifyVariable(method = "addOffersFromItemListings", at = @At("HEAD"), argsOnly = true)
    private VillagerTrades.ItemListing[] dndmod$wrapNewTradeListings(VillagerTrades.ItemListing[] original) {
        if (original == null || original.length == 0) {
            return original;
        }
        VillagerTrades.ItemListing[] wrapped = new VillagerTrades.ItemListing[original.length];
        for (int i = 0; i < original.length; i++) {
            wrapped[i] = VillagerTradeFilterHandler.wrapListing(original[i]);
        }
        return wrapped;
    }
}
