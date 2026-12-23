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

    public static double transitionStartX = 0;
    public static double transitionStartY = 0;
    public static double transitionStartZ = 0;
    public static double transitionEndX = 0;
    public static double transitionEndY = 0;
    public static double transitionEndZ = 0;
    public static long transitionStartTime = 0;
    public static final long transitionDurationMs = 400; // 0.4 seconds

    public static float soundMultiplier = 1.0f;

    public static final ResourceLocation CLOAK_ICON = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/empty_slot_cloak.png");
    public static final ResourceLocation GLOVES_ICON = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/empty_slot_gloves.png");
    public static final ResourceLocation MEDALLION_ICON = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/empty_slot_medallion.png");
    public static final ResourceLocation RING_ICON = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/empty_slot_ring.png");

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
        transitionStartTime = 0;
        soundMultiplier = 1.0f;
        ClientStatusEffectHandler.reset();
        ClientWildShapeRenderer.resetEntityCache();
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
