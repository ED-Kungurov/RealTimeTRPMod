package com.dndmod.dndmod.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class TutorialToast implements Toast {
    private final Component title;
    private final Component description;
    private final ItemStack icon;
    private long firstRenderTime = -1L;

    public TutorialToast(Component title, Component description, ItemStack icon) {
        this.title = title;
        this.description = description;
        this.icon = icon;
    }

    @Override
    public Toast.Visibility render(GuiGraphics g, ToastComponent tc, long time) {
        if (this.firstRenderTime == -1L) {
            this.firstRenderTime = time;
        }

        int w = this.width();
        int h = this.height();

        // 1. Отрисовка ванильного фона подсказки
        g.blitSprite(ResourceLocation.withDefaultNamespace("toast/recipe"), 0, 0, w, h);

        Font font = tc.getMinecraft().font;

        // 2. Отрисовка иконки слева
        g.renderFakeItem(this.icon, 8, 8);

        // 3. Заголовок (фиолетовый цвет в стиле ванильного рецепта)
        g.drawString(font, this.title, 29, 6, 0xFF500050, false);

        // 4. Подзаголовок (темно-серый цвет в стиле ванильного рецепта)
        g.drawString(font, this.description, 29, 17, 0xFF303030, false);

        // Показываем тост в течение 5 секунд
        return time - this.firstRenderTime >= 5000L ? Toast.Visibility.HIDE : Toast.Visibility.SHOW;
    }

    @Override
    public int width() {
        return 160;
    }

    @Override
    public int height() {
        return 32;
    }
}
