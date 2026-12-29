package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.item.CoinPurseTooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Динамическая отрисовка слотов Кошеля в стиле ванильного мешка (Bundle):
 * отображаются только реально занятые слоты (до 6). Новая ячейка появляется, когда предыдущий стак заполнен.
 * Общая сумма специально не выводится.
 */
public class ClientCoinPurseTooltip implements ClientTooltipComponent {

    private static final ResourceLocation BACKGROUND_SPRITE =
            ResourceLocation.withDefaultNamespace("container/bundle/background");
    private static final ResourceLocation SLOT_SPRITE =
            ResourceLocation.withDefaultNamespace("container/bundle/slot");

    private static final int BORDER_WIDTH = 1;
    private static final int SLOT_SIZE_X = 18;
    private static final int SLOT_SIZE_Y = 20;
    private static final int MARGIN_Y = 4;

    private final List<ItemStack> slots;

    public ClientCoinPurseTooltip(CoinPurseTooltip tooltip) {
        this.slots = tooltip.slots();
    }

    private int cols() {
        int n = Math.max(1, slots.size());
        if (n <= 3) return n;
        if (n == 4) return 2;
        return 3;
    }

    private int rows() {
        int n = Math.max(1, slots.size());
        int c = cols();
        return (n + c - 1) / c;
    }

    @Override
    public int getHeight() {
        if (slots.isEmpty()) return 0;
        return backgroundHeight() + MARGIN_Y;
    }

    @Override
    public int getWidth(Font font) {
        if (slots.isEmpty()) return 0;
        return backgroundWidth();
    }

    private int backgroundWidth() {
        return cols() * SLOT_SIZE_X + BORDER_WIDTH * 2;
    }

    private int backgroundHeight() {
        return rows() * SLOT_SIZE_Y + BORDER_WIDTH * 2;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics guiGraphics) {
        if (slots.isEmpty()) return;
        int c = cols();
        guiGraphics.blitSprite(BACKGROUND_SPRITE, x, y, backgroundWidth(), backgroundHeight());
        for (int idx = 0; idx < slots.size(); idx++) {
            int col = idx % c;
            int row = idx / c;
            int sx = x + BORDER_WIDTH + col * SLOT_SIZE_X;
            int sy = y + BORDER_WIDTH + row * SLOT_SIZE_Y;
            guiGraphics.blitSprite(SLOT_SPRITE, sx, sy, 0, SLOT_SIZE_X, SLOT_SIZE_Y);
            ItemStack stack = slots.get(idx);
            if (stack != null && !stack.isEmpty()) {
                guiGraphics.renderItem(stack, sx + 1, sy + 1, idx);
                guiGraphics.renderItemDecorations(font, stack, sx + 1, sy + 1);
            }
        }
    }
}
