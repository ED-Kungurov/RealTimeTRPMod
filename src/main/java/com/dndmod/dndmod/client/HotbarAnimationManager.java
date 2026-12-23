package com.dndmod.dndmod.client;

import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public class HotbarAnimationManager {
    public static int currentLayout = 0; // 0 = default, 1 = Action, 2 = Bonus Action
    public static int targetLayout = 0;
    
    private static boolean transitioning = false;
    private static long transitionStartTime = 0;
    private static final long DURATION = 200; // 200 ms
    private static final float MAX_OFFSET = 30.0f; // pixels to slide down
    
    private static final List<ItemStack> cachedItems = new ArrayList<>(9);
    public static final List<ItemStack> layout0Cache = new ArrayList<>(9);
    private static final int[] selectedSlots = new int[3];
    
    static {
        for (int i = 0; i < 9; i++) {
            cachedItems.add(ItemStack.EMPTY);
            layout0Cache.add(ItemStack.EMPTY);
        }
    }

    public static int getActiveInteractiveLayout() {
        return transitioning ? targetLayout : currentLayout;
    }

    public static boolean isTransitioning() {
        return transitioning;
    }

    public static void saveSelectedSlot(int layout, int slot) {
        if (layout >= 0 && layout < 3) {
            selectedSlots[layout] = slot;
        }
    }

    public static int loadSelectedSlot(int layout) {
        if (layout >= 0 && layout < 3) {
            return selectedSlots[layout];
        }
        return 0;
    }

    public static void updateLayout0Cache(net.minecraft.world.entity.player.Player player) {
        if (currentLayout == 0 && targetLayout == 0 && !transitioning) {
            for (int i = 0; i < 9; i++) {
                layout0Cache.set(i, player.getInventory().items.get(i).copy());
            }
        }
    }

    public static ItemStack getLayout0CachedItem(int index) {
        if (index >= 0 && index < 9) {
            return layout0Cache.get(index);
        }
        return ItemStack.EMPTY;
    }
    
    public static void startTransition(int newLayout, List<ItemStack> currentHotbar) {
        if (newLayout == currentLayout && !transitioning) return;
        
        targetLayout = newLayout;
        transitioning = true;
        transitionStartTime = System.currentTimeMillis();
        
        // Cache current items
        for (int i = 0; i < 9; i++) {
            cachedItems.set(i, currentHotbar.get(i).copy());
        }
    }
    
    public static float getYOffset() {
        if (!transitioning) return 0.0f;
        
        long elapsed = System.currentTimeMillis() - transitionStartTime;
        if (elapsed >= DURATION) {
            transitioning = false;
            currentLayout = targetLayout;
            return 0.0f;
        }
        
        long half = DURATION / 2;
        if (elapsed < half) {
            // Phase 1: Slide down
            float progress = (float) elapsed / half;
            return MAX_OFFSET * progress;
        } else {
            // Phase 2: Slide up
            float progress = (float) (elapsed - half) / half;
            return MAX_OFFSET * (1.0f - progress);
        }
    }
    
    public static boolean isPhase1() {
        if (!transitioning) return false;
        long elapsed = System.currentTimeMillis() - transitionStartTime;
        return elapsed < (DURATION / 2);
    }
    
    public static ItemStack getCachedItem(int index) {
        if (index >= 0 && index < 9) {
            return cachedItems.get(index);
        }
        return ItemStack.EMPTY;
    }
    
    public static int getRenderedLayout() {
        if (!transitioning) return currentLayout;
        long elapsed = System.currentTimeMillis() - transitionStartTime;
        return elapsed < (DURATION / 2) ? currentLayout : targetLayout;
    }

    public static void reset() {
        currentLayout = 0;
        targetLayout = 0;
        transitioning = false;
        transitionStartTime = 0;
        for (int i = 0; i < 9; i++) {
            cachedItems.set(i, ItemStack.EMPTY);
            layout0Cache.set(i, ItemStack.EMPTY);
        }
        java.util.Arrays.fill(selectedSlots, 0);
    }

    public static float[] getShaderColor() {
        int layout = getRenderedLayout();
        if (layout == 1) {
            // Action color: #a87938
            return new float[]{168f / 255f, 121f / 255f, 56f / 255f};
        } else if (layout == 2) {
            // Bonus Action color: #3f38a8
            return new float[]{63f / 255f, 56f / 255f, 168f / 255f};
        } else {
            // Default
            return new float[]{1.0f, 1.0f, 1.0f};
        }
    }
}
