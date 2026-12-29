package com.dndmod.dndmod.item;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Данные тултипа Кошеля для отрисовки сетки из 6 слотов в стиле ванильного мешка (Bundle).
 */
public record CoinPurseTooltip(List<ItemStack> slots) implements TooltipComponent {
}
