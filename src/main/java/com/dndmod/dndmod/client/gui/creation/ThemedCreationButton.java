package com.dndmod.dndmod.client.gui.creation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Прямоугольная кнопка экрана создания персонажа с классовым оформлением
 * и расовым анимированным декором. Выбранное состояние помечается цветом текста.
 */
public class ThemedCreationButton extends Button {

    private final CreationUiDecorationManager themeManager;
    private final String stableKey;
    private boolean selected;

    public ThemedCreationButton(String stableKey, int x, int y, int width, int height,
                                Component message, OnPress onPress,
                                CreationUiDecorationManager themeManager) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.stableKey = stableKey;
        this.themeManager = themeManager;
    }

    public ThemedCreationButton setSelected(boolean selected) {
        this.selected = selected;
        return this;
    }

    public String getStableKey() {
        return stableKey;
    }

    @Override
    public void onPress() {
        themeManager.onElementClicked(stableKey, false, getX(), getY(), getWidth(), getHeight());
        super.onPress();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Текущая вкладка сайдбара имеет active=false, но selected=true — не затемняем её как недоступную.
        boolean activeForVisual = this.active || this.selected;
        CreationThemeRenderer.renderButton(
                g, themeManager, stableKey,
                getX(), getY(), getWidth(), getHeight(),
                activeForVisual, this.isHoveredOrFocused(), this.selected
        );

        int baseCol = CreationThemeRenderer.getButtonTextColor(themeManager, this.active, this.isHoveredOrFocused(), this.selected);
        int alpha = Mth.ceil(this.alpha * 255.0F);
        int textColor = (baseCol & 0x00FFFFFF) | (alpha << 24);
        this.renderString(g, Minecraft.getInstance().font, textColor);
    }
}
