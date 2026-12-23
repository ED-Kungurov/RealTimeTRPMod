package com.dndmod.dndmod.client.gui.studio;

import com.dndmod.dndmod.client.gui.vector.StudioFont;
import com.dndmod.dndmod.client.gui.vector.VectorRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/**
 * Непиксельное HiDPI текстовое поле на базе {@link VectorRenderer} и {@link StudioFont}.
 * Не использует ванильный {@code EditBox}.
 */
public class StudioTextInput {

    private String value = "";
    private String placeholder = "";
    private int cursor = 0;
    private int maxLength = 128;
    private boolean focused = false;
    private boolean numericOnly = false;
    private boolean decimalAllowed = false;

    private Consumer<String> onChanged;
    private Runnable onCommit;
    private Runnable onCancel;

    private float rx, ry, rw, rh;
    private float lastFontSize = 12.0f;
    private float scrollX = 0.0f;
    private boolean selectAll = false;

    public StudioTextInput() {}

    public StudioTextInput(String initial, String placeholder, int maxLength) {
        this.value = initial != null ? initial : "";
        this.placeholder = placeholder != null ? placeholder : "";
        this.maxLength = Math.max(1, maxLength);
        this.cursor = this.value.length();
    }

    public StudioTextInput numeric(boolean decimalAllowed) {
        this.numericOnly = true;
        this.decimalAllowed = decimalAllowed;
        return this;
    }

    public StudioTextInput onChanged(Consumer<String> cb) {
        this.onChanged = cb;
        return this;
    }

    public StudioTextInput onCommit(Runnable cb) {
        this.onCommit = cb;
        return this;
    }

    public StudioTextInput onCancel(Runnable cb) {
        this.onCancel = cb;
        return this;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String newValue) {
        String s = newValue != null ? newValue : "";
        if (s.length() > maxLength) s = s.substring(0, maxLength);
        this.value = s;
        this.cursor = Math.min(this.cursor, s.length());
        this.selectAll = false;
    }

    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder != null ? placeholder : "";
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
        if (!focused) {
            this.selectAll = false;
        }
    }

    public boolean isFocused() {
        return focused;
    }

    public void focusEnd() {
        this.focused = true;
        this.cursor = this.value.length();
        this.selectAll = false;
    }

    public void selectAllAndFocus() {
        this.focused = true;
        this.cursor = this.value.length();
        this.selectAll = !this.value.isEmpty();
    }

    public boolean contains(double pmx, double pmy) {
        return pmx >= rx && pmx <= rx + rw && pmy >= ry && pmy <= ry + rh;
    }

    public void render(GuiGraphics g, float x, float y, float w, float h, float fontSizePx) {
        this.rx = x;
        this.ry = y;
        this.rw = w;
        this.rh = h;
        this.lastFontSize = fontSizePx;

        int border = focused ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT;
        VectorRenderer.fillRoundedRect(g, x, y, w, h, 5.0f, StudioTheme.BG_INPUT);
        VectorRenderer.drawRoundedBorder(g, x, y, w, h, 5.0f, 1.0f, border);

        float padX = 7.0f;
        float innerW = Math.max(8.0f, w - padX * 2.0f);
        float textY = y + (h - StudioFont.lineHeight(fontSizePx)) * 0.5f + 1.0f;

        String beforeCursor = value.substring(0, Math.min(cursor, value.length()));
        float cursorPx = StudioFont.width(beforeCursor, fontSizePx, false);
        if (cursorPx - scrollX > innerW - 2.0f) {
            scrollX = cursorPx - innerW + 2.0f;
        } else if (cursorPx - scrollX < 0.0f) {
            scrollX = Math.max(0.0f, cursorPx);
        }
        float totalW = StudioFont.width(value, fontSizePx, false);
        if (totalW <= innerW) {
            scrollX = 0.0f;
        }

        VectorRenderer.enablePhysicalScissor(g,
                Math.round(x + padX - 1.0f),
                Math.round(y + 1.0f),
                Math.round(x + w - padX + 1.0f),
                Math.round(y + h - 1.0f));

        if (value.isEmpty() && !focused) {
            if (!placeholder.isEmpty()) {
                StudioFont.draw(g, placeholder, x + padX, textY, fontSizePx, StudioTheme.TEXT_MUTED, false);
            }
        } else {
            if (selectAll && !value.isEmpty() && focused) {
                float selW = Math.min(innerW, totalW);
                VectorRenderer.fillRect(g, x + padX - scrollX, y + 4.0f, selW, h - 8.0f,
                        StudioTheme.withAlpha(StudioTheme.BORDER_ACTIVE, 90));
            }
            StudioFont.draw(g, value, x + padX - scrollX, textY, fontSizePx, StudioTheme.TEXT_PRIMARY, false);
            if (focused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
                float cx = x + padX + cursorPx - scrollX;
                VectorRenderer.fillRect(g, cx, y + 5.0f, 1.0f, h - 10.0f, StudioTheme.TEXT_PRIMARY);
            }
        }

        VectorRenderer.disablePhysicalScissor(g);
    }

    public boolean mouseClicked(double pmx, double pmy, int btn) {
        if (contains(pmx, pmy) && btn == 0) {
            focused = true;
            selectAll = false;
            float relX = (float) (pmx - (rx + 7.0f) + scrollX);
            int best = value.length();
            float prevW = 0.0f;
            for (int i = 1; i <= value.length(); i++) {
                float w = StudioFont.width(value.substring(0, i), lastFontSize, false);
                if (relX < (prevW + w) * 0.5f) {
                    best = i - 1;
                    break;
                }
                prevW = w;
            }
            cursor = Math.max(0, Math.min(value.length(), best));
            return true;
        }
        focused = false;
        selectAll = false;
        return false;
    }

    public boolean charTyped(char c) {
        if (!focused) return false;
        if (!isCharAllowed(c)) return false;
        if (selectAll) {
            value = "";
            cursor = 0;
            selectAll = false;
        }
        if (value.length() >= maxLength) return true;
        value = value.substring(0, cursor) + c + value.substring(cursor);
        cursor++;
        if (onChanged != null) onChanged.accept(value);
        return true;
    }

    public boolean keyPressed(int keyCode, int modifiers) {
        if (!focused) return false;
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;

        if (ctrl && keyCode == GLFW.GLFW_KEY_A) {
            selectAll = !value.isEmpty();
            cursor = value.length();
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_C) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.keyboardHandler != null) {
                mc.keyboardHandler.setClipboard(value);
            }
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_V) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.keyboardHandler != null) {
                String clip = mc.keyboardHandler.getClipboard();
                if (clip != null && !clip.isEmpty()) {
                    if (selectAll) {
                        value = "";
                        cursor = 0;
                        selectAll = false;
                    }
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < clip.length(); i++) {
                        char ch = clip.charAt(i);
                        if (isCharAllowed(ch) && value.length() + sb.length() < maxLength) {
                            sb.append(ch);
                        }
                    }
                    if (!sb.isEmpty()) {
                        value = value.substring(0, cursor) + sb + value.substring(cursor);
                        cursor += sb.length();
                        if (onChanged != null) onChanged.accept(value);
                    }
                }
            }
            return true;
        }

        switch (keyCode) {
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (selectAll) {
                    value = "";
                    cursor = 0;
                    selectAll = false;
                    if (onChanged != null) onChanged.accept(value);
                } else if (cursor > 0) {
                    value = value.substring(0, cursor - 1) + value.substring(cursor);
                    cursor--;
                    if (onChanged != null) onChanged.accept(value);
                }
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (selectAll) {
                    value = "";
                    cursor = 0;
                    selectAll = false;
                    if (onChanged != null) onChanged.accept(value);
                } else if (cursor < value.length()) {
                    value = value.substring(0, cursor) + value.substring(cursor + 1);
                    if (onChanged != null) onChanged.accept(value);
                }
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                selectAll = false;
                if (cursor > 0) cursor--;
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                selectAll = false;
                if (cursor < value.length()) cursor++;
                return true;
            }
            case GLFW.GLFW_KEY_HOME -> {
                selectAll = false;
                cursor = 0;
                return true;
            }
            case GLFW.GLFW_KEY_END -> {
                selectAll = false;
                cursor = value.length();
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                focused = false;
                selectAll = false;
                if (onCommit != null) onCommit.run();
                return true;
            }
            case GLFW.GLFW_KEY_ESCAPE -> {
                focused = false;
                selectAll = false;
                if (onCancel != null) onCancel.run();
                return true;
            }
        }
        return true;
    }

    private boolean isCharAllowed(char c) {
        if (c < 32 || c == 127) return false;
        if (numericOnly) {
            if (c >= '0' && c <= '9') return true;
            if (c == '-') return cursor == 0 && !value.contains("-");
            if (decimalAllowed && (c == '.' || c == ',')) {
                return !value.contains(".") && !value.contains(",");
            }
            return false;
        }
        return true;
    }
}
