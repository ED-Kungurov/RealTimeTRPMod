package com.dndmod.dndmod.util;

import net.minecraft.world.item.ItemStack;

/**
 * Делегирует запросы хотбар-анимаций к клиентской реализации через {@link ClientBridge} без рефлексии.
 */
public class ClientLayoutHelper {

    public static int getActiveInteractiveLayout() {
        return ClientBridge.getActiveInteractiveLayout();
    }

    public static boolean isTransitioning() {
        return ClientBridge.isLayoutTransitioning();
    }

    public static int loadSelectedSlot(int layout) {
        return ClientBridge.loadSelectedSlot(layout);
    }

    public static ItemStack getLayout0CachedItem(int slotIndex) {
        return ClientBridge.getLayout0CachedItem(slotIndex);
    }
}
