package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Клиентский контроллер камеры и чувств для «Животных чувств» (Beast Sense).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientBeastSenseController {

    private static boolean active = false;
    private static int targetEntityId = -1;
    private static boolean targetBlind = false;
    private static boolean targetDeaf = false;
    private static boolean targetDarkvision = false;
    private static boolean cameraOverridden = false;

    private ClientBeastSenseController() {}

    public static void update(int entityId, boolean isActive, boolean blind, boolean deaf, boolean darkvision) {
        active = isActive;
        targetEntityId = entityId;
        targetBlind = blind;
        targetDeaf = deaf;
        targetDarkvision = darkvision;
        if (!isActive) {
            restoreCamera(Minecraft.getInstance());
        }
    }

    public static void reset() {
        active = false;
        targetEntityId = -1;
        targetBlind = false;
        targetDeaf = false;
        targetDarkvision = false;
        restoreCamera(Minecraft.getInstance());
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean isTargetBlind() {
        return active && targetBlind;
    }

    public static boolean isTargetDeaf() {
        return active && targetDeaf;
    }

    public static boolean hasTargetDarkvision() {
        return active && targetDarkvision;
    }

    public static void tick(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            if (active || cameraOverridden) {
                reset();
            }
            return;
        }
        if (active && targetEntityId >= 0) {
            Entity target = mc.level.getEntity(targetEntityId);
            if (target != null && target.isAlive()) {
                if (mc.getCameraEntity() != target) {
                    mc.setCameraEntity(target);
                }
                cameraOverridden = true;
            } else {
                restoreCamera(mc);
            }
        } else if (cameraOverridden) {
            restoreCamera(mc);
        }
    }

    private static void restoreCamera(Minecraft mc) {
        if (cameraOverridden && mc != null && mc.player != null && mc.getCameraEntity() != mc.player) {
            mc.setCameraEntity(mc.player);
        }
        cameraOverridden = false;
    }

    @SubscribeEvent
    public static void onRenderGuiPre(RenderGuiEvent.Pre event) {
        if (!active || !targetBlind) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null || mc.font == null) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        g.fill(0, 0, w, h, 0xFF000000);
        Component msg = Component.translatable("hud.dndmod.beast_sense.blind");
        g.drawString(mc.font, msg, (w - mc.font.width(msg)) / 2, h / 2 - 4, 0xFFAAAAAA, false);
    }
}
