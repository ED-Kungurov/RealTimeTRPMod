package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.inventory.MageHandContainerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Экран контейнера для «Волшебной руки»:
 * отображает открытый сундук/бочку/шалкер и только 1 слот самой руки (без инвентаря игрока).
 */
public class MageHandContainerScreen extends AbstractContainerScreen<MageHandContainerMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Component HAND_LABEL = Component.translatable("entity.dndmod.mage_hand");

    private final int containerRows;

    public MageHandContainerScreen(MageHandContainerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.containerRows = menu.getRows();
        this.imageWidth = 176;
        this.imageHeight = this.containerRows * 18 + 60;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = this.containerRows * 18 + 20;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        int chestBottom = this.containerRows * 18 + 17;

        // Шапка + ряды контейнера
        guiGraphics.blit(CONTAINER_BACKGROUND, x, y, 0, 0, this.imageWidth, chestBottom);

        // Компактная нижняя панель (36px) из чистого серого среза generic_54.png (v=126..137)
        for (int i = 0; i < 3; i++) {
            guiGraphics.blit(CONTAINER_BACKGROUND, x, y + chestBottom + i * 12, 0, 126, this.imageWidth, 12);
        }

        // Нижняя рамка контейнера (7px)
        guiGraphics.blit(CONTAINER_BACKGROUND, x, y + chestBottom + 36, 0, 215, this.imageWidth, 7);

        // Единственный слот Волшебной руки по центру (18×18)
        guiGraphics.blit(CONTAINER_BACKGROUND, x + 79, y + this.containerRows * 18 + 31, 7, 17, 18, 18);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        guiGraphics.drawString(this.font, HAND_LABEL, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }
}
