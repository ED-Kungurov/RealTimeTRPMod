package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.item.CoinPurseTooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Отрисовка 6 слотов Кошеля (3×2) в точном стиле ванильного мешка (Bundle).
 * Общая сумма специально не выводится — игрок видит только сами стаки в слотах.
 */
public class ClientCoinPurseTooltip implements ClientTooltipComponent {

    private static final ResourceLocation BACKGROUND_SPRITE =
            ResourceLocation.withDefaultNamespace("container/bundle/background");
    private static final ResourceLocation SLOT_SPRITE =
            ResourceLocation.withDefaultNamespace("container/bundle/slot");

    private static final int COLS = 3;
    private static final int ROWS = 2;
    private static final int BORDER_WIDTH = 1;
    private static final int SLOT_SIZE_X = 18;
    private static final int SLOT_SIZE_Y = 20;
    private static final int MARGIN_Y = 4;

    private final List<ItemStack> slots;

    public ClientCoinPurseTooltip(CoinPurseTooltip tooltip) {
        this.slots = tooltip.slots();
    }

    @Override
    public int getHeight() {
        return backgroundHeight() + MARGIN_Y;
    }

    @Override
    public int getWidth(Font font) {
        return backgroundWidth();
    }

    private int backgroundWidth() {
        return COLS * SLOT_SIZE_X + BORDER_WIDTH * 2;
    }

    private int backgroundHeight() {
        return ROWS * SLOT_SIZE_Y + BORDER_WIDTH * 2;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics guiGraphics) {
        guiGraphics.blitSprite(BACKGROUND_SPRITE, x, y, backgroundWidth(), backgroundHeight());
        for (int idx = 0; idx < COLS * ROWS; idx++) {
            int col = idx % COLS;
            int row = idx / COLS;
            int sx = x + BORDER_WIDTH + col * SLOT_SIZE_X;
            int sy = y + BORDER_WIDTH + row * SLOT_SIZE_Y;
            guiGraphics.blitSprite(SLOT_SPRITE, sx, sy, 0, SLOT_SIZE_X, SLOT_SIZE_Y);
            if (idx < slots.size()) {
                ItemStack stack = slots.get(idx);
                if (stack != null && !stack.isEmpty()) {
                    guiGraphics.renderItem(stack, sx + 1, sy + 1, idx);
                    guiGraphics.renderItemDecorations(font, stack, sx + 1, sy + 1);
                }
            }
        }
    }
}
