package com.dndmod.dndmod.client.gui.creation;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Отрисовщик классовых стилей на базе пиксель-арт текстур:
 * - детальная внешняя рамка 5px (400×270 вокруг окна 390×260);
 * - прямоугольные кнопки с фактурной текстурой материала (64×32);
 * - родственные более спокойные подложки для текстовых блоков (64×64);
 * - расовые 3–4-кадровые декорации.
 */
public final class CreationThemeRenderer {

    private static final int FRAME_BORDER = 5;
    private static final int FRAME_TEX_W = 400;
    private static final int FRAME_TEX_H = 270;
    private static final int BTN_TEX_W = 64;
    private static final int BTN_TEX_H = 32;
    private static final int PANEL_TEX_W = 64;
    private static final int PANEL_TEX_H = 64;

    private CreationThemeRenderer() {
    }

    /**
     * Безопасная тайловая отрисовка PNG в GuiGraphics (в 1.21.1 одиночный blit
     * при w > tileW растягивает крайний пиксель из-за GL_CLAMP_TO_EDGE).
     */
    private static void blitTiled(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, int tileW, int tileH) {
        if (w <= 0 || h <= 0) return;
        for (int ty = 0; ty < h; ty += tileH) {
            int ch = Math.min(tileH, h - ty);
            for (int tx = 0; tx < w; tx += tileW) {
                int cw = Math.min(tileW, w - tx);
                g.blit(tex, x + tx, y + ty, 0.0f, 0.0f, cw, ch, tileW, tileH);
            }
        }
    }

    // =====================================================================
    // ВНЕШНЯЯ РАМКА 5PX (рисуется снаружи окна 390×260 в (x - 5, y - 5))
    // =====================================================================
    public static void renderOuterFrame(GuiGraphics g, CreationUiDecorationManager mgr, int x, int y, int w, int h) {
        int fx = x - FRAME_BORDER;
        int fy = y - FRAME_BORDER;
        int fw = w + FRAME_BORDER * 2;
        int fh = h + FRAME_BORDER * 2;

        ClassUiTheme prev = mgr.getPreviousTheme();
        ClassUiTheme curr = mgr.getCurrentTheme();
        float t = mgr.getClassTransitionEased();

        if (!mgr.isTransitioningClass() || t >= 1.0f) {
            drawOuterFrameSingle(g, curr, fx, fy);
            return;
        }

        drawOuterFrameSingle(g, prev, fx, fy);

        int halfPerim = fw + fh;
        int dist = Math.round(halfPerim * t);
        if (dist <= 0) return;

        // Верхняя ветвь: (fx, fy) -> вправо -> вниз по правому краю
        int topLen = Math.min(fw, dist);
        if (topLen > 0) {
            g.enableScissor(fx, fy, fx + topLen, fy + FRAME_BORDER);
            drawOuterFrameSingle(g, curr, fx, fy);
            g.disableScissor();
        }
        int rightLen = Math.max(0, dist - fw);
        if (rightLen > 0) {
            g.enableScissor(fx + fw - FRAME_BORDER, fy, fx + fw, fy + Math.min(fh, rightLen));
            drawOuterFrameSingle(g, curr, fx, fy);
            g.disableScissor();
        }

        // Левая ветвь: (fx, fy) -> вниз -> вправо по нижнему краю
        int leftLen = Math.min(fh, dist);
        if (leftLen > 0) {
            g.enableScissor(fx, fy, fx + FRAME_BORDER, fy + leftLen);
            drawOuterFrameSingle(g, curr, fx, fy);
            g.disableScissor();
        }
        int bottomLen = Math.max(0, dist - fh);
        if (bottomLen > 0) {
            g.enableScissor(fx, fy + fh - FRAME_BORDER, fx + Math.min(fw, bottomLen), fy + fh);
            drawOuterFrameSingle(g, curr, fx, fy);
            g.disableScissor();
        }

        // 5px светящиеся блики на кончиках двух ветвей развёртывания
        int glint = withAlpha(curr.glintColor, 0.85f);
        if (dist < fw) {
            g.fill(fx + dist - 2, fy, Math.min(fx + fw, fx + dist + 2), fy + FRAME_BORDER, glint);
        } else if (dist < halfPerim) {
            int ry = fy + (dist - fw);
            g.fill(fx + fw - FRAME_BORDER, ry - 2, fx + fw, Math.min(fy + fh, ry + 2), glint);
        }
        if (dist < fh) {
            g.fill(fx, fy + dist - 2, fx + FRAME_BORDER, Math.min(fy + fh, fy + dist + 2), glint);
        } else if (dist < halfPerim) {
            int bx = fx + (dist - fh);
            g.fill(bx - 2, fy + fh - FRAME_BORDER, Math.min(fx + fw, bx + 2), fy + fh, glint);
        }
    }

    private static void drawOuterFrameSingle(GuiGraphics g, ClassUiTheme theme, int fx, int fy) {
        g.blit(theme.frameTexture, fx, fy, 0.0f, 0.0f, FRAME_TEX_W, FRAME_TEX_H, FRAME_TEX_W, FRAME_TEX_H);
    }

    // =====================================================================
    // КНОПКИ (фактурная текстура класса; активная кнопка — цвет текста!)
    // =====================================================================
    public static void renderButton(GuiGraphics g, CreationUiDecorationManager mgr, String stableKey,
                                    int x, int y, int w, int h, boolean active, boolean hovered, boolean selected) {
        ClassUiTheme prev = mgr.getPreviousTheme();
        ClassUiTheme curr = mgr.getCurrentTheme();
        float t = mgr.getClassTransitionEased();

        if (!mgr.isTransitioningClass() || t >= 1.0f) {
            drawButtonSingle(g, curr, x, y, w, h, active, hovered, selected);
        } else {
            int sweepX = Math.round(w * t);
            if (sweepX < w) {
                g.enableScissor(x + sweepX, y, x + w, y + h);
                drawButtonSingle(g, prev, x, y, w, h, active, hovered, selected);
                g.disableScissor();
            }
            if (sweepX > 0) {
                g.enableScissor(x, y, x + sweepX, y + h);
                drawButtonSingle(g, curr, x, y, w, h, active, hovered, selected);
                g.disableScissor();
            }
            int gx1 = Math.max(x, x + sweepX - 1);
            int gx2 = Math.min(x + w, x + sweepX + 1);
            if (gx2 > gx1) {
                g.fill(gx1, y, gx2, y + h, withAlpha(curr.glintColor, 0.72f));
            }
        }

        // Расовая 3–4-кадровая декорация (Этап 2 укрупнит и добавит гарантированные главные декоры)
        CreationUiDecorationManager.DecorAssignment assignment = mgr.getDecoration(stableKey, false, w, h);
        if (assignment != null) {
            float vis = mgr.getDecorVisibility(assignment);
            if (vis > 0.05f) {
                int frameIdx = mgr.getCurrentFrameIndex(stableKey, assignment.sprite.frames.length);
                drawDecorSprite(g, assignment.sprite, frameIdx, x, y, w, h, vis);
            }
        }
    }

    private static void drawButtonSingle(GuiGraphics g, ClassUiTheme theme, int x, int y, int w, int h,
                                         boolean active, boolean hovered, boolean selected) {
        // Внешний тёмный контур строго по размеру (x, y, w, h)
        g.fill(x, y, x + w, y + h, theme.btnBorder);
        if (w > 2 && h > 2) {
            blitTiled(g, theme.btnTexture, x + 1, y + 1, w - 2, h - 2, BTN_TEX_W, BTN_TEX_H);

            // Мягкий объёмный скос поверх фактуры материала
            g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x48FFFFFF);
            g.fill(x + 1, y + 1, x + 2, y + h - 2, 0x30FFFFFF);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x62000000);
            g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, 0x4A000000);

            // Ненавязчивые классовые угловые детали внутри кнопки
            drawButtonDetails(g, theme, x, y, w, h);

            // Состояния без цветной внешней рамки выделения: selected выделяется цветом текста + лёгким бликом
            if (hovered && active) {
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x24FFFFFF);
            } else if (selected) {
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x16FFFFFF);
            } else if (!active) {
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x62000000);
            }
        }
    }

    private static void drawButtonDetails(GuiGraphics g, ClassUiTheme theme, int x, int y, int w, int h) {
        if (w < 26 || h < 14) return;
        int d = withAlpha(theme.btnDetail, 0.78f);
        switch (theme.buttonStyle) {
            case SHIELD_PLATE -> {
                // Стальные уголки щита и гребень
                g.fill(x + 1, y + 1, x + 4, y + 2, d);
                g.fill(x + 1, y + 1, x + 2, y + 4, d);
                g.fill(x + w - 4, y + 1, x + w - 1, y + 2, d);
                g.fill(x + w - 2, y + 1, x + w - 1, y + 4, d);
                g.fill(x + w / 2 - 2, y + 1, x + w / 2 + 2, y + 2, d);
            }
            case CHIPPED_IRON -> {
                // Ремни по краям и пара сколов на кромке варвара
                g.fill(x + 2, y + 1, x + 3, y + h - 1, d);
                g.fill(x + w - 3, y + 1, x + w - 2, y + h - 1, d);
                if (w > 40) {
                    g.fill(x + w / 3, y, x + w / 3 + 2, y + 1, 0xCC120D0C);
                    g.fill(x + (w * 2) / 3, y + h - 1, x + (w * 2) / 3 + 2, y + h, 0xCC120D0C);
                }
            }
            case GILDED_CRUSADER, ARCANE_TOME, VELVET_FILIGREE -> {
                // Золотые уголки
                g.fill(x + 1, y + 1, x + 4, y + 2, d);
                g.fill(x + 1, y + 1, x + 2, y + 4, d);
                g.fill(x + w - 4, y + 1, x + w - 1, y + 2, d);
                g.fill(x + w - 2, y + 1, x + w - 1, y + 4, d);
                g.fill(x + 1, y + h - 2, x + 4, y + h - 1, d);
                g.fill(x + w - 4, y + h - 2, x + w - 1, y + h - 1, d);
            }
            case RUNIC_OBSIDIAN, ELDRITCH_PACT -> {
                g.fill(x + 2, y + 4, x + 3, y + h - 4, d);
                g.fill(x + w - 3, y + 4, x + w - 2, y + h - 4, d);
            }
            case STITCHED_LEATHER -> {
                g.fill(x + 3, y + 2, x + 5, y + 3, d);
                g.fill(x + w - 5, y + 2, x + w - 3, y + 3, d);
                g.fill(x + 3, y + h - 3, x + 5, y + h - 2, d);
                g.fill(x + w - 5, y + h - 3, x + w - 3, y + h - 2, d);
            }
            default -> {
                // CLASSIC, TEMPLE_STONE, WOODLAND_TIMBER, MOSSY_BARK — чистая фактура текстуры
            }
        }
    }

    // =====================================================================
    // ПОДЛОЖКИ ДЛЯ ТЕКСТОВЫХ БЛОКОВ (родственный материал, спокойнее кнопок)
    // =====================================================================
    public static void renderTextPanel(GuiGraphics g, CreationUiDecorationManager mgr, String stableKey,
                                       int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;

        mgr.registerVisibleTextPanel(stableKey, x, y, w, h);

        ClassUiTheme prev = mgr.getPreviousTheme();
        ClassUiTheme curr = mgr.getCurrentTheme();
        float t = mgr.getClassTransitionEased();

        if (!mgr.isTransitioningClass() || t >= 1.0f) {
            drawTextPanelSingle(g, curr, x, y, w, h);
        } else {
            int sweepX = Math.round(w * t);
            if (sweepX < w) {
                g.enableScissor(x + sweepX, y, x + w, y + h);
                drawTextPanelSingle(g, prev, x, y, w, h);
                g.disableScissor();
            }
            if (sweepX > 0) {
                g.enableScissor(x, y, x + sweepX, y + h);
                drawTextPanelSingle(g, curr, x, y, w, h);
                g.disableScissor();
            }
            int gx1 = Math.max(x, x + sweepX - 1);
            int gx2 = Math.min(x + w, x + sweepX + 1);
            if (gx2 > gx1) {
                g.fill(gx1, y, gx2, y + h, withAlpha(curr.glintColor, 0.55f));
            }
        }

        CreationUiDecorationManager.DecorAssignment assignment = mgr.getDecoration(stableKey, true, w, h);
        if (assignment != null) {
            float vis = mgr.getDecorVisibility(assignment);
            if (vis > 0.05f) {
                int frameIdx = mgr.getCurrentFrameIndex(stableKey, assignment.sprite.frames.length);
                drawDecorSprite(g, assignment.sprite, frameIdx, x, y, w, h, vis);
            }
        }
    }

    private static void drawTextPanelSingle(GuiGraphics g, ClassUiTheme theme, int x, int y, int w, int h) {
        if (w > 2 && h > 2) {
            blitTiled(g, theme.panelTexture, x + 1, y + 1, w - 2, h - 2, PANEL_TEX_W, PANEL_TEX_H);
        }
        // Тонкая классовая окантовка с угловыми акцентами (отличается от объёмных кнопок)
        g.fill(x, y, x + w, y + 1, theme.panelBorder);
        g.fill(x, y + h - 1, x + w, y + h, theme.panelBorder);
        g.fill(x, y, x + 1, y + h, theme.panelBorder);
        g.fill(x + w - 1, y, x + w, y + h, theme.panelBorder);

        if (w >= 10 && h >= 10) {
            // Мягкая внутренняя тень по периметру, чтобы панель выглядела «утопленной» под текст
            g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x3A000000);
            g.fill(x + 1, y + 1, x + 2, y + h - 1, 0x26000000);

            int c = theme.panelCorner;
            g.fill(x, y, x + 2, y + 1, c);
            g.fill(x, y, x + 1, y + 2, c);
            g.fill(x + w - 2, y, x + w, y + 1, c);
            g.fill(x + w - 1, y, x + w, y + 2, c);
            g.fill(x, y + h - 1, x + 2, y + h, c);
            g.fill(x, y + h - 2, x + 1, y + h, c);
            g.fill(x + w - 2, y + h - 1, x + w, y + h, c);
            g.fill(x + w - 1, y + h - 2, x + w, y + h, c);

            if (theme.frameStyle == ClassUiTheme.FrameStyle.CHIPPED_IRON && w > 40) {
                g.fill(x + w / 3, y, x + w / 3 + 2, y + 1, 0xCC120D0C);
                g.fill(x + (w * 2) / 3, y + h - 1, x + (w * 2) / 3 + 2, y + h, 0xCC120D0C);
            }
        }
    }

    private static void drawDecorSprite(GuiGraphics g, RaceUiDecorType.DecorSprite sprite, int frameIdx,
                                        int x, int y, int w, int h, float alphaMult) {
        int ax = sprite.getAnchorX(x, w);
        int ay = sprite.getAnchorY(y, h);
        int[][] frame = sprite.frames[Math.max(0, Math.min(sprite.frames.length - 1, frameIdx))];
        for (int py = 0; py < frame.length; py++) {
            int[] row = frame[py];
            for (int px = 0; px < row.length; px++) {
                int argb = row[px];
                if (argb == 0) continue;
                int finalCol = withAlpha(argb, alphaMult);
                if (((finalCol >>> 24) & 0xFF) <= 12) continue;
                g.fill(ax + px, ay + py, ax + px + 1, ay + py + 1, finalCol);
            }
        }
    }

    // =====================================================================
    // ЦВЕТА ТЕКСТА (выбранная кнопка помечается цветом текста!)
    // =====================================================================
    public static int getButtonTextColor(CreationUiDecorationManager mgr, boolean active, boolean hovered, boolean selected) {
        ClassUiTheme prev = mgr.getPreviousTheme();
        ClassUiTheme curr = mgr.getCurrentTheme();
        int cPrev = selected ? prev.textSelected : (!active ? prev.textDisabled : (hovered ? prev.textHover : prev.textNormal));
        int cCurr = selected ? curr.textSelected : (!active ? curr.textDisabled : (hovered ? curr.textHover : curr.textNormal));
        return blendColor(cPrev, cCurr, mgr.getClassTransitionEased());
    }

    public static int getPanelTitleColor(CreationUiDecorationManager mgr) {
        return blendColor(mgr.getPreviousTheme().panelTitleColor, mgr.getCurrentTheme().panelTitleColor, mgr.getClassTransitionEased());
    }

    public static int getPanelBodyColor(CreationUiDecorationManager mgr) {
        return blendColor(mgr.getPreviousTheme().panelBodyColor, mgr.getCurrentTheme().panelBodyColor, mgr.getClassTransitionEased());
    }

    public static int getPanelHighlightColor(CreationUiDecorationManager mgr) {
        return blendColor(mgr.getPreviousTheme().panelHighlightColor, mgr.getCurrentTheme().panelHighlightColor, mgr.getClassTransitionEased());
    }

    private static int withAlpha(int argb, float mult) {
        int a = (argb >>> 24) & 0xFF;
        if (a == 0) a = 0xFF;
        int na = Math.max(0, Math.min(255, (int) (a * mult)));
        return (na << 24) | (argb & 0x00FFFFFF);
    }

    public static int blendColor(int start, int end, float p) {
        if (p <= 0.0f) return start;
        if (p >= 1.0f) return end;
        int aS = (start >>> 24) & 0xFF; if (aS == 0) aS = 0xFF;
        int rS = (start >>> 16) & 0xFF;
        int gS = (start >>> 8) & 0xFF;
        int bS = start & 0xFF;
        int aE = (end >>> 24) & 0xFF; if (aE == 0) aE = 0xFF;
        int rE = (end >>> 16) & 0xFF;
        int gE = (end >>> 8) & 0xFF;
        int bE = end & 0xFF;
        int a = aS + (int) ((aE - aS) * p);
        int r = rS + (int) ((rE - rS) * p);
        int g = gS + (int) ((gE - gS) * p);
        int b = bS + (int) ((bE - bS) * p);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
