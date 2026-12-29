package com.dndmod.dndmod.client;

import com.dndmod.dndmod.economy.VillagerAppraisalEngine;
import net.minecraft.world.item.ItemStack;

/**
 * Хранилище клиентского состояния динамической продажи в окне торговца.
 * Намеренно не импортирует клиентские классы (Minecraft), чтобы безопасно вызываться из общих миксинов.
 */
public final class ClientMerchantSaleState {

    private static int activeContainerId = -1;
    private static ItemStack previewStack = ItemStack.EMPTY;
    private static byte blockReason = VillagerAppraisalEngine.BLOCK_NONE;
    private static int remainingBudgetEn = 0;

    private ClientMerchantSaleState() {
    }

    public static void update(int containerId, ItemStack stack, byte reason, int budgetEn) {
        activeContainerId = containerId;
        previewStack = stack == null ? ItemStack.EMPTY : stack.copy();
        blockReason = reason;
        remainingBudgetEn = budgetEn;
    }

    public static void clear() {
        activeContainerId = -1;
        previewStack = ItemStack.EMPTY;
        blockReason = VillagerAppraisalEngine.BLOCK_NONE;
        remainingBudgetEn = 0;
    }

    public static void clearIfContainer(int containerId) {
        if (activeContainerId == containerId) {
            clear();
        }
    }

    public static ItemStack getPreviewStackCopy() {
        return previewStack.isEmpty() ? ItemStack.EMPTY : previewStack.copy();
    }

    public static boolean shouldShowCrossFor(int containerId) {
        return activeContainerId == containerId && blockReason != VillagerAppraisalEngine.BLOCK_NONE;
    }

    public static byte getBlockReason() {
        return blockReason;
    }

    public static int getRemainingBudgetEn() {
        return remainingBudgetEn;
    }
}
