package com.dndmod.dndmod.client.gui;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Общие вспомогательные методы отрисовки ванильных GUI-панелей.
 */
public final class GuiRenderHelper {

    private GuiRenderHelper() {
    }

    public static void renderVanillaPanel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFFC6C6C6);
        g.fill(x, y, x + w - 1, y + 1, 0xFFFFFFFF);
        g.fill(x, y, x + 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 1, y + h - 1, x + w, y + h, 0xFF555555);
        g.fill(x + w - 1, y + 1, x + w, y + h, 0xFF555555);
    }
}
