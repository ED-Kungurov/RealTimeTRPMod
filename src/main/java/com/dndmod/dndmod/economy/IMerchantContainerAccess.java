package com.dndmod.dndmod.economy;

import net.minecraft.world.item.ItemStack;

/**
 * Прямая запись слота результата MerchantContainer без рекурсивного вызова updateSellItem().
 */
public interface IMerchantContainerAccess {
    void dndmod$setResultStackDirect(ItemStack stack);
}
