package com.dndmod.dndmod.client.gui.blueprint;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Плоские 1px-компоненты в стиле современного десктопного редактора без ванильных каменных кнопок.
 */
public final class FlatWidgets {

    private FlatWidgets() {}

    public static final class FlatButton extends AbstractWidget {
        private final Runnable onPress;
        private final boolean primary;
        private boolean selected;

        public FlatButton(int x, int y, int width, int height, Component message, Runnable onPress) {
            this(x, y, width, height, message, onPress, false);
        }

        public FlatButton(int x, int y, int width, int height, Component message, Runnable onPress, boolean primary) {
            super(x, y, width, height, message);
            this.onPress = onPress;
            this.primary = primary;
        }

        public void setSelectedStyle(boolean selected) {
            this.selected = selected;
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            if (this.active && this.visible && onPress != null) {
                onPress.run();
            }
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int bg;
            int border;
            int textColor;

            if (!this.active) {
                bg = 0xFF14171D;
                border = BlueprintTheme.BORDER_SUBTLE;
                textColor = BlueprintTheme.TEXT_MUTED;
            } else if (primary) {
                bg = this.isHoveredOrFocused() ? BlueprintTheme.ACCENT_BLUE_HOVER : BlueprintTheme.ACCENT_BLUE;
                border = BlueprintTheme.ACCENT_SELECT;
                textColor = 0xFFFFFFFF;
            } else if (selected) {
                bg = 0xFF212B3D;
                border = BlueprintTheme.ACCENT_BLUE;
                textColor = 0xFFFFFFFF;
            } else {
                bg = this.isHoveredOrFocused() ? BlueprintTheme.BG_SURFACE_HOVER : BlueprintTheme.BG_SURFACE;
                border = this.isHoveredOrFocused() ? 0xFF3A4254 : BlueprintTheme.BORDER_HAIRLINE;
                textColor = BlueprintTheme.TEXT_PRIMARY;
            }

            BlueprintTheme.drawHairlineBox(g, getX(), getY(), getWidth(), getHeight(), bg, border);
            Font font = Minecraft.getInstance().font;
            String raw = getMessage().getString();
            String clipped = font.plainSubstrByWidth(raw, Math.max(8, getWidth() - 6));
            int tx = getX() + (getWidth() - font.width(clipped)) / 2;
            int ty = getY() + (getHeight() - 8) / 2;
            g.drawString(font, clipped, tx, ty, textColor, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }

    public static final class FlatEditBox extends EditBox {
        private final int outerH;
        private int outerY;

        public FlatEditBox(Font font, int x, int y, int width, int height, Component message) {
            super(font, x + 4, y + Math.max(2, (height - 8) / 2), Math.max(12, width - 8), Math.max(10, height - Math.max(2, (height - 8) / 2)), message);
            this.outerY = y;
            this.outerH = height;
            setBordered(false);
            setTextColor(BlueprintTheme.TEXT_PRIMARY);
            setTextColorUneditable(BlueprintTheme.TEXT_MUTED);
        }

        public void setOuterY(int y) {
            this.outerY = y;
            int padTop = Math.max(2, (outerH - 8) / 2);
            super.setY(y + padTop);
        }

        @Override
        public void setY(int y) {
            setOuterY(y);
        }

        @Override
        public boolean isMouseOver(double mx, double my) {
            return this.visible && mx >= (getX() - 4) && mx < (getX() - 4 + getWidth() + 8)
                    && my >= outerY && my < (outerY + outerH);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!this.visible) return false;
            if (mx >= (getX() - 4) && mx < (getX() - 4 + getWidth() + 8) && my >= outerY && my < (outerY + outerH)) {
                return super.mouseClicked(Math.max(getX(), Math.min(mx, getX() + getWidth() - 1)),
                        Math.max(getY(), Math.min(my, getY() + getHeight() - 1)), button);
            }
            return super.mouseClicked(mx, my, button);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (!isVisible()) return;
            int border = isFocused() ? BlueprintTheme.ACCENT_BLUE : BlueprintTheme.BORDER_HAIRLINE;
            BlueprintTheme.drawHairlineBox(g, getX() - 4, outerY, getWidth() + 8, outerH, BlueprintTheme.BG_INPUT, border);
            super.renderWidget(g, mx, my, pt);
        }
    }

    public static FlatEditBox textBox(Font font, int x, int y, int w, int h, Component label, String value, int maxLen, Consumer<String> onChange) {
        FlatEditBox box = new FlatEditBox(font, x, y, w, h, label);
        box.setMaxLength(maxLen);
        box.setValue(value != null ? value : "");
        box.setResponder(onChange);
        return box;
    }
}
