package com.dndmod.dndmod.economy;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;

/**
 * Доступ к внутренним полям MerchantMenu без рефлексии для обработки динамической продажи.
 */
public interface IMerchantMenuAccess {
    Merchant dndmod$getTrader();
    void dndmod$refreshSalePreview();
    void dndmod$setClientPreview(ItemStack stack);
}
