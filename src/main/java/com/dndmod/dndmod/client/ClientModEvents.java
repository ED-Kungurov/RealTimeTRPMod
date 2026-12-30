package com.dndmod.dndmod.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Общее состояние клиента и тонкий фасад делегирования для модулей клиента:
 * - {@link ClientHudRenderer}
 * - {@link ClientInputHandler}
 * - {@link ClientWildShapeRenderer}
 * - {@link ClientWorldRenderHandler}
 * - {@link ClientStatusEffectHandler}
 */
public class ClientModEvents {

    public static boolean isSittingClient = false;
    public static int selectedSpellSlotLevel = 1;
    public static int featherFallOverlayTicks = 0;
    public static int invisibilityOverlayTicks = 0;
    public static int enlargeOverlayTicks = 0;
    public static int reduceOverlayTicks = 0;
    public static int waterWalkOverlayTicks = 0;
    public static int stoneskinOverlayTicks = 0;
    public static int deathWardOverlayTicks = 0;
    public static boolean isPhantomEyesActive = false;
    public static int creeperFuseTicks = 0;

    public static String hoveredSpellId = null;
    public static int creativeHoldWProgress = 0;

    public static int identifyHoldWProgress = 0;
    public static int identifyHoveredContainerId = -1;
    public static int identifyHoveredSlotIndex = -1;
    public static boolean identifyHoveredIsPlayerInv = false;
    public static int identifySendCooldownTicks = 0;
    public static final java.util.Map<String, Long> itemIdCooldowns = new java.util.concurrent.ConcurrentHashMap<>();

    public static void updateItemIdCooldown(String key, long expiryGameTime) {
        if (key == null || key.isEmpty()) {
            return;
        }
        if (expiryGameTime <= 0L) {
            itemIdCooldowns.remove(key);
        } else {
            itemIdCooldowns.put(key, expiryGameTime);
        }
    }

    public static long getItemIdCooldownExpiry(net.minecraft.world.item.ItemStack stack) {
        String key = com.dndmod.dndmod.item.ItemIdentificationManager.getSingleCooldownKey(stack);
        if (key.isEmpty()) {
            return 0L;
        }
        return itemIdCooldowns.getOrDefault(key, 0L);
    }

    public static double transitionStartX = 0;
    public static double transitionStartY = 0;
    public static double transitionStartZ = 0;
    public static double transitionEndX = 0;
    public static double transitionEndY = 0;
    public static double transitionEndZ = 0;
    public static long transitionStartTime = 0;
    public static final long transitionDurationMs = 400; // 0.4 seconds

    public static float soundMultiplier = 1.0f;

    public static void resetSessionState() {
        isSittingClient = false;
        selectedSpellSlotLevel = 1;
        featherFallOverlayTicks = 0;
        invisibilityOverlayTicks = 0;
        enlargeOverlayTicks = 0;
        reduceOverlayTicks = 0;
        waterWalkOverlayTicks = 0;
        stoneskinOverlayTicks = 0;
        deathWardOverlayTicks = 0;
        isPhantomEyesActive = false;
        creeperFuseTicks = 0;
        hoveredSpellId = null;
        creativeHoldWProgress = 0;
        identifyHoldWProgress = 0;
        identifyHoveredContainerId = -1;
        identifyHoveredSlotIndex = -1;
        identifyHoveredIsPlayerInv = false;
        identifySendCooldownTicks = 0;
        itemIdCooldowns.clear();
        com.dndmod.dndmod.client.gui.ClientIdentifyRollOverlay.reset();
        transitionStartTime = 0;
        soundMultiplier = 1.0f;
        ClientStatusEffectHandler.reset();
        ClientWildShapeRenderer.resetEntityCache();
        ClientSpellAoEPreviewRenderer.reset();
        HudResourceAnimator.reset();
        ClientMageHandController.reset();
        ClientMisleadController.reset();
    }

    public static void drawRoman(GuiGraphics guiGraphics, int level, int x, int y, int color) {
        ClientHudRenderer.drawRoman(guiGraphics, level, x, y, color);
    }

    public static void drawSlot(GuiGraphics guiGraphics, int x, int y, boolean isActive, boolean isDimmed) {
        ClientHudRenderer.drawSlot(guiGraphics, x, y, isActive, isDimmed);
    }

    public static Entity getGuardianDummy() {
        return ClientWildShapeRenderer.getGuardianDummy();
    }

    public static void triggerHotbarSwap(int targetLayout) {
        ClientInputHandler.triggerHotbarSwap(targetLayout);
    }

    public static List<Integer> getValidSpellSlotLevels(ItemStack stack) {
        return ClientInputHandler.getValidSpellSlotLevels(stack);
    }

    public static void setSelectedSpellSlotLevel(int level) {
        ClientInputHandler.setSelectedSpellSlotLevel(level);
    }

    public static void validateSelectedSpellSlotLevel() {
        ClientInputHandler.validateSelectedSpellSlotLevel();
    }
}
