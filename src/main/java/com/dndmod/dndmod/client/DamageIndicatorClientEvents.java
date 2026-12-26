package com.dndmod.dndmod.client;

import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Клиентские события для чисел урона.
 * Рендерим как 2D HUD-оверлей ПОВЕРХ health bar.
 */
public class DamageIndicatorClientEvents {

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            DamageIndicatorRenderer.tick();
            if (mc.player.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
                if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)) {
                    mc.screen.onClose();
                }
            }
        }
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        DamageIndicatorRenderer.captureProjectionMatrix(event);
    }

    /**
     * Рендерим числа урона поверх GUI — после слоя хотбара.
     * Используем RenderGuiLayerEvent.Post чтобы рисовать поверх всех
     * стандартных элементов интерфейса.
     */
    @SubscribeEvent
    public void onRenderGuiPost(RenderGuiLayerEvent.Post event) {
        // Рисуем после хотбара чтобы быть поверх основного HUD
        if (event.getName().equals(VanillaGuiLayers.HOTBAR)) {
            DamageIndicatorRenderer.renderHud(event.getGuiGraphics());
        }
    }
}
