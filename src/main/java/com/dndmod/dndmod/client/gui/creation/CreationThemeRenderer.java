package com.dndmod.dndmod.client.gui.creation;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Отрисовщик классовых стилей на базе пиксель-арт текстур:
 * - внешняя скруглённая асимметричная рамка 5px (416×286 вокруг окна 390×260, поле 8px под выступы);
 * - предметные кнопки (140×20) с точным 9-slice / 3-part рендером без растяжения пикселей;
 * - родственные спокойные подложки для текстовых блоков (128×96, 9-slice border=12);
 * - расовые 3–4-кадровые декорации.
 *
 * Активированная/выбранная кнопка помечается ярким цветом текста (textSelected), без внешней рамки.
 */
public final class CreationThemeRenderer {

    private static final int FRAME_OFFSET = 13; // 5px рамка + 8px поле под выступающие детали
    private static final int FRAME_TEX_W = 416;
    private static final int FRAME_TEX_H = 286;
    private static final int FRAME_SCISSOR_THICK = 14; // покрывает и 5px рамку, и выступы до 8px

    private static final int BTN_TEX_W = 140;
    private static final int BTN_TEX_H = 20;
    private static final int BTN_CAP_L = 22;
    private static final int BTN_CAP_R = 26;
    private static final int BTN_CAP_T = 4;
    private static final int BTN_CAP_B = 4;

    private static final int PNL_TEX_W = 128;
    private static final int PNL_TEX_H = 96;
    private static final int PNL_BORDER = 12;

    private static final ResourceLocation VANILLA_BTN = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation VANILLA_BTN_DISABLED = ResourceLocation.withDefaultNamespace("widget/button_disabled");

    private CreationThemeRenderer() {
    }

    /**
     * Тайловый blit области текстуры (u, v, srcW, srcH) в прямоугольник (dstX, dstY, dstW, dstH)
     * в масштабе 1:1 без растяжения крайних пикселей (обход GL_CLAMP_TO_EDGE в 1.21.1).
     */
    private static void blitRegionTiled(GuiGraphics g, ResourceLocation tex, int texW, int texH,
                                        int dstX, int dstY, int dstW, int dstH,
                                        int srcU, int srcV, int srcW, int srcH) {
        if (dstW <= 0 || dstH <= 0 || srcW <= 0 || srcH <= 0) return;
        for (int dy = 0; dy < dstH; dy += srcH) {
            int ch = Math.min(srcH, dstH - dy);
            for (int dx = 0; dx < dstW; dx += srcW) {
                int cw = Math.min(srcW, dstW - dx);
                g.blit(tex, dstX + dx, dstY + dy, (float) srcU, (float) srcV, cw, ch, texW, texH);
            }
        }
    }

    /**
     * Универсальный 9-slice рендер текстуры с асимметричными полями left/right/top/bottom.
     */
    private static void drawNineSlice(GuiGraphics g, ResourceLocation tex, int texW, int texH,
                                      int x, int y, int w, int h,
                                      int capL, int capR, int capT, int capB) {
        if (w <= 0 || h <= 0) return;

        int l = Math.min(capL, w / 2);
        int r = Math.min(capR, w - l);
        int t = Math.min(capT, h / 2);
        int b = Math.min(capB, h - t);

        int midDstW = w - l - r;
        int midDstH = h - t - b;
        int midSrcW = texW - capL - capR;
        int midSrcH = texH - capT - capB;

        int srcRightU = texW - r;
        int srcBotV = texH - b;

        // 4 угла (1:1 без растяжения)
        if (l > 0 && t > 0) g.blit(tex, x, y, 0f, 0f, l, t, texW, texH);
        if (r > 0 && t > 0) g.blit(tex, x + w - r, y, (float) srcRightU, 0f, r, t, texW, texH);
        if (l > 0 && b > 0) g.blit(tex, x, y + h - b, 0f, (float) srcBotV, l, b, texW, texH);
        if (r > 0 && b > 0) g.blit(tex, x + w - r, y + h - b, (float) srcRightU, (float) srcBotV, r, b, texW, texH);

        // 4 грани (тайлятся 1:1)
        if (midDstW > 0 && t > 0) blitRegionTiled(g, tex, texW, texH, x + l, y, midDstW, t, capL, 0, midSrcW, t);
        if (midDstW > 0 && b > 0) blitRegionTiled(g, tex, texW, texH, x + l, y + h - b, midDstW, b, capL, srcBotV, midSrcW, b);
        if (l > 0 && midDstH > 0) blitRegionTiled(g, tex, texW, texH, x, y + t, l, midDstH, 0, capT, l, midSrcH);
        if (r > 0 && midDstH > 0) blitRegionTiled(g, tex, texW, texH, x + w - r, y + t, r, midDstH, srcRightU, capT, r, midSrcH);

        // Центр (тайлится 1:1)
        if (midDstW > 0 && midDstH > 0) {
            blitRegionTiled(g, tex, texW, texH, x + l, y + t, midDstW, midDstH, capL, capT, midSrcW, midSrcH);
        }
    }

    // =====================================================================
    // ВНЕШНЯЯ РАМКА 5PX (рисуется в (x - 13, y - 13), размер 416×286)
    // =====================================================================
    public static void renderOuterFrame(GuiGraphics g, CreationUiDecorationManager mgr, int x, int y, int w, int h) {
        int fx = x - FRAME_OFFSET;
        int fy = y - FRAME_OFFSET;
        int fw = FRAME_TEX_W;
        int fh = FRAME_TEX_H;

        ClassUiTheme prev = mgr.getPreviousTheme();
        ClassUiTheme curr = mgr.getCurrentTheme();
        float t = mgr.getClassTransitionEased();

        if (!mgr.isTransitioningClass() || t >= 1.0f) {
            if (curr != ClassUiTheme.NEUTRAL) {
                g.blit(curr.frameTexture, fx, fy, 0.0f, 0.0f, fw, fh, fw, fh);
            }
            return;
        }

        if (prev != ClassUiTheme.NEUTRAL) {
            g.blit(prev.frameTexture, fx, fy, 0.0f, 0.0f, fw, fh, fw, fh);
        }

        int halfPerim = fw + fh;
        int dist = Math.round(halfPerim * t);
        if (dist <= 0) return;

        // Верхняя ветвь: (fx, fy) -> вправо -> вниз по правому краю (широкий scissor 14px не режет выступы)
        int topLen = Math.min(fw, dist);
        if (topLen > 0) {
            g.enableScissor(fx, fy, fx + topLen, fy + FRAME_SCISSOR_THICK);
            g.blit(curr.frameTexture, fx, fy, 0.0f, 0.0f, fw, fh, fw, fh);
            g.disableScissor();
        }
        int rightLen = Math.max(0, dist - fw);
        if (rightLen > 0) {
            g.enableScissor(fx + fw - FRAME_SCISSOR_THICK, fy, fx + fw, fy + Math.min(fh, rightLen));
            g.blit(curr.frameTexture, fx, fy, 0.0f, 0.0f, fw, fh, fw, fh);
            g.disableScissor();
        }

        // Левая ветвь: (fx, fy) -> вниз -> вправо по нижнему краю
        int leftLen = Math.min(fh, dist);
        if (leftLen > 0) {
            g.enableScissor(fx, fy, fx + FRAME_SCISSOR_THICK, fy + leftLen);
            g.blit(curr.frameTexture, fx, fy, 0.0f, 0.0f, fw, fh, fw, fh);
            g.disableScissor();
        }
        int bottomLen = Math.max(0, dist - fh);
        if (bottomLen > 0) {
            g.enableScissor(fx, fy + fh - FRAME_SCISSOR_THICK, fx + Math.min(fw, bottomLen), fy + fh);
            g.blit(curr.frameTexture, fx, fy, 0.0f, 0.0f, fw, fh, fw, fh);
            g.disableScissor();
        }

        // 2px светящиеся блики по линии самой 5px рамки (смещены внутрь от 8px поля выступов)
        int glint = curr.glintColor;
        int rx0 = fx + 8;
        int ry0 = fy + 8;
        int rx1 = fx + fw - 8;
        int ry1 = fy + fh - 8;
        if (dist < fw) {
            int gx = Math.max(rx0, Math.min(rx1 - 2, fx + dist - 1));
            g.fill(gx, ry0, gx + 2, ry0 + 5, glint);
        } else if (dist < halfPerim) {
            int gy = Math.max(ry0, Math.min(ry1 - 2, fy + (dist - fw) - 1));
            g.fill(rx1 - 5, gy, rx1, gy + 2, glint);
        }
        if (dist < fh) {
            int gy = Math.max(ry0, Math.min(ry1 - 2, fy + dist - 1));
            g.fill(rx0, gy, rx0 + 5, gy + 2, glint);
        } else if (dist < halfPerim) {
            int gx = Math.max(rx0, Math.min(rx1 - 2, fx + (dist - fh) - 1));
            g.fill(gx, ry1 - 5, gx + 2, ry1, glint);
        }
    }

    // =====================================================================
    // КНОПКИ-ПРЕДМЕТЫ (140×20, 9-slice, горизонтальный переход слева направо)
    // =====================================================================
    public static void renderButton(GuiGraphics g, CreationUiDecorationManager mgr, String stableKey,
                                    int x, int y, int w, int h, boolean active, boolean hovered, boolean selected) {
        ClassUiTheme prev = mgr.getPreviousTheme();
        ClassUiTheme curr = mgr.getCurrentTheme();
        float t = mgr.getClassTransitionEased();

        if (!mgr.isTransitioningClass() || t >= 1.0f) {
            drawButtonSingle(g, curr, x, y, w, h, active, hovered);
        } else {
            int sweepX = Math.round(w * t);
            if (sweepX < w) {
                g.enableScissor(x + sweepX, y, x + w, y + h);
                drawButtonSingle(g, prev, x, y, w, h, active, hovered);
                g.disableScissor();
            }
            if (sweepX > 0) {
                g.enableScissor(x, y, x + sweepX, y + h);
                drawButtonSingle(g, curr, x, y, w, h, active, hovered);
                g.disableScissor();
            }
            int gx1 = Math.max(x, x + sweepX - 1);
            int gx2 = Math.min(x + w, x + sweepX + 1);
            if (gx2 > gx1) {
                g.fill(gx1, y, gx2, y + h, withAlpha(curr.glintColor, 0.72f));
            }
        }

        // Расовая 3–4-кадровая декорация (не на каждой кнопке, детерминированно по сессии)
        CreationUiDecorationManager.DecorAssignment assignment = mgr.getDecoration(stableKey, false, w, h);
        if (assignment != null) {
            float vis = mgr.getDecorVisibility(assignment);
            if (vis > 0.05f) {
                int frameIdx = mgr.getCurrentFrameIndex(stableKey, assignment.sprite.frameCount);
                drawDecorSprite(g, assignment.sprite, frameIdx, x, y, w, h, vis);
            }
        }
    }

    private static void drawButtonSingle(GuiGraphics g, ClassUiTheme theme, int x, int y, int w, int h,
                                         boolean active, boolean hovered) {
        if (theme == ClassUiTheme.NEUTRAL) {
            // Пока класс не выбран — стандартные ванильные кнопки Minecraft без свечения при наведении.
            g.blitSprite(active ? VANILLA_BTN : VANILLA_BTN_DISABLED, x, y, w, h);
            return;
        }

        drawNineSlice(g, theme.buttonTexture, BTN_TEX_W, BTN_TEX_H,
                x, y, w, h, BTN_CAP_L, BTN_CAP_R, BTN_CAP_T, BTN_CAP_B);

        if (w > 2 && h > 2 && !active) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x68101014);
        }
    }

    // =====================================================================
    // РОДСТВЕННЫЕ ПОДЛОЖКИ ДЛЯ ТЕКСТОВЫХ БЛОКОВ (128×96, 9-slice border=12)
    // =====================================================================
    public static void renderTextPanel(GuiGraphics g, CreationUiDecorationManager mgr, String stableKey,
                                       int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;

        mgr.registerVisibleTextPanel(stableKey, x, y, w, h);

        ClassUiTheme prev = mgr.getPreviousTheme();
        ClassUiTheme curr = mgr.getCurrentTheme();
        float t = mgr.getClassTransitionEased();

        if (!mgr.isTransitioningClass() || t >= 1.0f) {
            drawNineSlice(g, curr.panelTexture, PNL_TEX_W, PNL_TEX_H,
                    x, y, w, h, PNL_BORDER, PNL_BORDER, PNL_BORDER, PNL_BORDER);
        } else {
            int sweepX = Math.round(w * t);
            if (sweepX < w) {
                g.enableScissor(x + sweepX, y, x + w, y + h);
                drawNineSlice(g, prev.panelTexture, PNL_TEX_W, PNL_TEX_H,
                        x, y, w, h, PNL_BORDER, PNL_BORDER, PNL_BORDER, PNL_BORDER);
                g.disableScissor();
            }
            if (sweepX > 0) {
                g.enableScissor(x, y, x + sweepX, y + h);
                drawNineSlice(g, curr.panelTexture, PNL_TEX_W, PNL_TEX_H,
                        x, y, w, h, PNL_BORDER, PNL_BORDER, PNL_BORDER, PNL_BORDER);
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
                int frameIdx = mgr.getCurrentFrameIndex(stableKey, assignment.sprite.frameCount);
                drawDecorSprite(g, assignment.sprite, frameIdx, x, y, w, h, vis);
            }
        }
    }

    private static void drawDecorSprite(GuiGraphics g, RaceUiDecorType.DecorSprite sprite, int frameIdx,
                                        int x, int y, int w, int h, float alphaMult) {
        int clampedFrame = Math.max(0, Math.min(sprite.frameCount - 1, frameIdx));
        int drawW = Math.min(sprite.contentW, w + 4);
        int cropLeft = (sprite.contentW - drawW) / 2;
        int ax = sprite.getAnchorX(x, w) + cropLeft;
        int ay = sprite.getAnchorY(y, h);

        float u = (float) (clampedFrame * RaceUiDecorType.CELL_W + sprite.contentX + cropLeft);
        float v = (float) (sprite.rowIndex * RaceUiDecorType.CELL_H + sprite.contentY);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, Math.max(0.0f, Math.min(1.0f, alphaMult)));
        g.blit(sprite.sheetTexture, ax, ay, u, v, drawW, sprite.contentH,
                RaceUiDecorType.SHEET_W, RaceUiDecorType.SHEET_H);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    // =====================================================================
    // ЦВЕТА ТЕКСТА (выбранное состояние помечается textSelected)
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
