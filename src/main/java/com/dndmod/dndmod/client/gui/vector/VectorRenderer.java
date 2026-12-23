package com.dndmod.dndmod.client.gui.vector;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * HiDPI векторный рендерер в 1:1 физических пикселях фреймбуфера.
 * Плоские блоки без теней и светлых обводок, привязка прямоугольников и сетки к целым пикселям,
 * адаптивная тесселяция кривых Безье (строгий CCW) и векторные иконки.
 */
public final class VectorRenderer {

    private static final int CORNER_FILL_SEGMENTS = 6;
    private static final int CORNER_BORDER_SEGMENTS = 5;
    private static final int CIRCLE_SEGMENTS = 24;

    private VectorRenderer() {}

    public static double guiScale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) return 1.0;
        return Math.max(1.0, mc.getWindow().getGuiScale());
    }

    public static int physWidth() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) return 1;
        return Math.max(1, mc.getWindow().getWidth());
    }

    public static int physHeight() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) return 1;
        return Math.max(1, mc.getWindow().getHeight());
    }

    public static float toPhys(double guiCoord) {
        return (float) (guiCoord * guiScale());
    }

    public static double toGui(double physCoord) {
        return physCoord / guiScale();
    }

    public static void beginPhysical(GuiGraphics g) {
        g.pose().pushPose();
        float inv = (float) (1.0 / guiScale());
        g.pose().scale(inv, inv, 1.0f);
    }

    public static void endPhysical(GuiGraphics g) {
        g.pose().popPose();
    }

    public static void enablePhysicalScissor(GuiGraphics g, int x1, int y1, int x2, int y2) {
        g.flush();
        int pw = physWidth();
        int ph = physHeight();
        int cx1 = Math.max(0, Math.min(pw, x1));
        int cy1 = Math.max(0, Math.min(ph, y1));
        int cx2 = Math.max(0, Math.min(pw, x2));
        int cy2 = Math.max(0, Math.min(ph, y2));
        RenderSystem.enableScissor(cx1, ph - cy2, Math.max(0, cx2 - cx1), Math.max(0, cy2 - cy1));
    }

    public static void disablePhysicalScissor(GuiGraphics g) {
        g.flush();
        RenderSystem.disableScissor();
    }

    // ==================== БАЗОВЫЕ ПРИМИТИВЫ ====================

    public static void fillRect(GuiGraphics g, float x, float y, float w, float h, int argb) {
        if (w <= 0.0f || h <= 0.0f || alpha(argb) == 0) return;
        float ix = Math.round(x);
        float iy = Math.round(y);
        float iw = Math.round(x + w) - ix;
        float ih = Math.round(y + h) - iy;
        if (iw <= 0.0f || ih <= 0.0f) return;
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        quad(vc, mat, ix, iy, ix, iy + ih, ix + iw, iy + ih, ix + iw, iy, argb);
    }

    public static void fillGradientV(GuiGraphics g, float x, float y, float w, float h, int topArgb, int bottomArgb) {
        if (w <= 0.0f || h <= 0.0f) return;
        if (alpha(topArgb) == 0 && alpha(bottomArgb) == 0) return;
        float ix = Math.round(x);
        float iy = Math.round(y);
        float iw = Math.round(x + w) - ix;
        float ih = Math.round(y + h) - iy;
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        int ta = alpha(topArgb), tr = red(topArgb), tg = green(topArgb), tb = blue(topArgb);
        int ba = alpha(bottomArgb), br = red(bottomArgb), bg = green(bottomArgb), bb = blue(bottomArgb);
        vc.addVertex(mat, ix, iy, 0.0f).setColor(tr, tg, tb, ta);
        vc.addVertex(mat, ix, iy + ih, 0.0f).setColor(br, bg, bb, ba);
        vc.addVertex(mat, ix + iw, iy + ih, 0.0f).setColor(br, bg, bb, ba);
        vc.addVertex(mat, ix + iw, iy, 0.0f).setColor(tr, tg, tb, ta);
    }

    public static void fillRoundedRect(GuiGraphics g, float x, float y, float w, float h, float radius, int argb) {
        if (w <= 0.0f || h <= 0.0f || alpha(argb) == 0) return;
        float ix = Math.round(x);
        float iy = Math.round(y);
        float iw = Math.round(x + w) - ix;
        float ih = Math.round(y + h) - iy;
        float r = Math.max(0.0f, Math.min(Math.round(radius), Math.min(iw, ih) * 0.5f));
        if (r < 1.0f) {
            fillRect(g, ix, iy, iw, ih, argb);
            return;
        }
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        fillRoundedCorners(vc, mat, ix, iy, iw, ih, r, r, argb);
    }

    public static void fillTopRoundedRect(GuiGraphics g, float x, float y, float w, float h, float radius, int argb) {
        if (w <= 0.0f || h <= 0.0f || alpha(argb) == 0) return;
        float ix = Math.round(x);
        float iy = Math.round(y);
        float iw = Math.round(x + w) - ix;
        float ih = Math.round(y + h) - iy;
        float r = Math.max(0.0f, Math.min(Math.round(radius), Math.min(iw * 0.5f, ih)));
        if (r < 1.0f) {
            fillRect(g, ix, iy, iw, ih, argb);
            return;
        }
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        fillRoundedCorners(vc, mat, ix, iy, iw, ih, r, 0.0f, argb);
    }

    private static void fillRoundedCorners(VertexConsumer vc, Matrix4f mat, float x, float y, float w, float h,
                                           float rTop, float rBot, int argb) {
        float prevY = y;
        float prevInset = rTop;
        if (rTop >= 1.0f) {
            for (int i = 1; i <= CORNER_FILL_SEGMENTS; i++) {
                double ang = Math.PI * 0.5 * (i / (double) CORNER_FILL_SEGMENTS);
                float curY = y + rTop - (float) Math.cos(ang) * rTop;
                float curInset = rTop - (float) Math.sin(ang) * rTop;
                quad(vc, mat,
                        x + prevInset, prevY,
                        x + curInset, curY,
                        x + w - curInset, curY,
                        x + w - prevInset, prevY,
                        argb);
                prevY = curY;
                prevInset = curInset;
            }
        }
        float midBottom = y + h - rBot;
        if (midBottom > y + rTop) {
            quad(vc, mat, x, y + rTop, x, midBottom, x + w, midBottom, x + w, y + rTop, argb);
        }
        if (rBot >= 1.0f) {
            prevY = midBottom;
            prevInset = 0.0f;
            for (int i = 1; i <= CORNER_FILL_SEGMENTS; i++) {
                double ang = Math.PI * 0.5 * (i / (double) CORNER_FILL_SEGMENTS);
                float curY = midBottom + (float) Math.sin(ang) * rBot;
                float curInset = rBot - (float) Math.cos(ang) * rBot;
                quad(vc, mat,
                        x + prevInset, prevY,
                        x + curInset, curY,
                        x + w - curInset, curY,
                        x + w - prevInset, prevY,
                        argb);
                prevY = curY;
                prevInset = curInset;
            }
        }
    }

    public static void drawRoundedBorder(GuiGraphics g, float x, float y, float w, float h,
                                         float radius, float thicknessPx, int argb) {
        if (w <= 0.0f || h <= 0.0f || thicknessPx <= 0.0f || alpha(argb) == 0) return;
        float ix = Math.round(x);
        float iy = Math.round(y);
        float iw = Math.round(x + w) - ix;
        float ih = Math.round(y + h) - iy;
        float r = Math.max(0.0f, Math.min(Math.round(radius), Math.min(iw, ih) * 0.5f));
        if (r < 1.0f) {
            float t = Math.max(1.0f, Math.round(thicknessPx));
            fillRect(g, ix, iy, iw, t, argb);
            fillRect(g, ix, iy + ih - t, iw, t, argb);
            fillRect(g, ix, iy + t, t, Math.max(0.0f, ih - t * 2.0f), argb);
            fillRect(g, ix + iw - t, iy + t, t, Math.max(0.0f, ih - t * 2.0f), argb);
            return;
        }
        float[] px = new float[(CORNER_BORDER_SEGMENTS + 1) * 4];
        float[] py = new float[px.length];
        int n = 0;
        n = appendCornerArc(px, py, n, ix + iw - r, iy + r, r, -Math.PI * 0.5, 0.0);
        n = appendCornerArc(px, py, n, ix + iw - r, iy + ih - r, r, 0.0, Math.PI * 0.5);
        n = appendCornerArc(px, py, n, ix + r, iy + ih - r, r, Math.PI * 0.5, Math.PI);
        n = appendCornerArc(px, py, n, ix + r, iy + r, r, Math.PI, Math.PI * 1.5);
        drawClosedLoopStrip(g, px, py, n, thicknessPx, argb);
    }

    private static int appendCornerArc(float[] px, float[] py, int idx, float cx, float cy, float r, double startAng, double endAng) {
        for (int i = 0; i <= CORNER_BORDER_SEGMENTS; i++) {
            double ang = startAng + (endAng - startAng) * (i / (double) CORNER_BORDER_SEGMENTS);
            px[idx] = cx + (float) Math.cos(ang) * r;
            py[idx] = cy + (float) Math.sin(ang) * r;
            idx++;
        }
        return idx;
    }

    private static void drawClosedLoopStrip(GuiGraphics g, float[] px, float[] py, int count, float thicknessPx, int argb) {
        float half = thicknessPx * 0.5f;
        float[] ox = new float[count];
        float[] oy = new float[count];
        float[] ix = new float[count];
        float[] iy = new float[count];

        for (int i = 0; i < count; i++) {
            int prev = (i - 1 + count) % count;
            int next = (i + 1) % count;
            float dx1 = px[i] - px[prev];
            float dy1 = py[i] - py[prev];
            float len1 = (float) Math.hypot(dx1, dy1);
            float dx2 = px[next] - px[i];
            float dy2 = py[next] - py[i];
            float len2 = (float) Math.hypot(dx2, dy2);

            float nx1 = len1 > 1e-4f ? dy1 / len1 : 0.0f;
            float ny1 = len1 > 1e-4f ? -dx1 / len1 : 0.0f;
            float nx2 = len2 > 1e-4f ? dy2 / len2 : nx1;
            float ny2 = len2 > 1e-4f ? -dx2 / len2 : ny1;

            float nx = nx1 + nx2;
            float ny = ny1 + ny2;
            float nlen = (float) Math.hypot(nx, ny);
            if (nlen < 1e-4f) {
                nx = nx1;
                ny = ny1;
            } else {
                nx /= nlen;
                ny /= nlen;
                float dot = nx * nx1 + ny * ny1;
                float miter = dot > 0.35f ? (1.0f / dot) : 1.0f;
                nx *= miter;
                ny *= miter;
            }

            ox[i] = px[i] + nx * half;
            oy[i] = py[i] + ny * half;
            ix[i] = px[i] - nx * half;
            iy[i] = py[i] - ny * half;
        }

        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            quad(vc, mat, ox[i], oy[i], ix[i], iy[i], ix[next], iy[next], ox[next], oy[next], argb);
        }
    }

    public static void fillCircle(GuiGraphics g, float cx, float cy, float r, int argb) {
        if (r <= 0.0f || alpha(argb) == 0) return;
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        int slices = Math.max(8, Math.min(CIRCLE_SEGMENTS, Math.round(r * 1.4f)));
        float prevY = cy - r;
        float prevHalf = 0.0f;
        for (int i = 1; i <= slices; i++) {
            double ang = -Math.PI * 0.5 + Math.PI * (i / (double) slices);
            float curY = cy + (float) Math.sin(ang) * r;
            float curHalf = (float) Math.cos(ang) * r;
            quad(vc, mat, cx - prevHalf, prevY, cx - curHalf, curY, cx + curHalf, curY, cx + prevHalf, prevY, argb);
            prevY = curY;
            prevHalf = curHalf;
        }
        int clear = argb & 0x00FFFFFF;
        float outerR = r + 1.0f;
        for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
            double a0 = (Math.PI * 2.0 * i) / CIRCLE_SEGMENTS;
            double a1 = (Math.PI * 2.0 * (i + 1)) / CIRCLE_SEGMENTS;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            quadGrad(vc, mat,
                    cx + c0 * outerR, cy + s0 * outerR, clear,
                    cx + c1 * outerR, cy + s1 * outerR, clear,
                    cx + c1 * r, cy + s1 * r, argb,
                    cx + c0 * r, cy + s0 * r, argb);
        }
    }

    public static void drawCircleOutline(GuiGraphics g, float cx, float cy, float r, float thicknessPx, int argb) {
        if (r <= 0.0f || thicknessPx <= 0.0f || alpha(argb) == 0) return;
        float[] px = new float[CIRCLE_SEGMENTS];
        float[] py = new float[CIRCLE_SEGMENTS];
        for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
            double ang = (Math.PI * 2.0 * i) / CIRCLE_SEGMENTS;
            px[i] = cx + (float) Math.cos(ang) * r;
            py[i] = cy + (float) Math.sin(ang) * r;
        }
        drawClosedLoopStrip(g, px, py, CIRCLE_SEGMENTS, thicknessPx, argb);
    }

    public static void drawLine(GuiGraphics g, float x1, float y1, float x2, float y2, float thicknessPx, int argb) {
        if (thicknessPx <= 0.0f || alpha(argb) == 0) return;
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-4f) return;

        float nx = dy / len;
        float ny = -dx / len;
        float half = thicknessPx * 0.5f;
        float feather = 1.25f;
        int clear = argb & 0x00FFFFFF;

        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());

        float x1t = x1 + nx * half, y1t = y1 + ny * half;
        float x1b = x1 - nx * half, y1b = y1 - ny * half;
        float x2t = x2 + nx * half, y2t = y2 + ny * half;
        float x2b = x2 - nx * half, y2b = y2 - ny * half;

        quadGrad(vc, mat,
                x1t + nx * feather, y1t + ny * feather, clear,
                x1t, y1t, argb,
                x2t, y2t, argb,
                x2t + nx * feather, y2t + ny * feather, clear);
        quad(vc, mat, x1t, y1t, x1b, y1b, x2b, y2b, x2t, y2t, argb);
        quadGrad(vc, mat,
                x1b, y1b, argb,
                x1b - nx * feather, y1b - ny * feather, clear,
                x2b - nx * feather, y2b - ny * feather, clear,
                x2b, y2b, argb);
    }

    /**
     * Адаптивная тесселяция кривой Безье с 3-ленточным сглаживанием (строгий CCW).
     */
    public static void drawSmoothBezier(GuiGraphics g, float x0, float y0, float cx1, float cy1,
                                        float cx2, float cy2, float x3, float y3, float coreThicknessPx, int argb) {
        if (coreThicknessPx <= 0.0f || alpha(argb) == 0) return;
        float approxLen = (float) (Math.hypot(cx1 - x0, cy1 - y0)
                + Math.hypot(cx2 - cx1, cy2 - cy1)
                + Math.hypot(x3 - cx2, y3 - cy2));
        int segs = Math.max(18, Math.min(72, Math.round(approxLen / 6.0f)));

        float[] px = new float[segs + 1];
        float[] py = new float[segs + 1];
        for (int i = 0; i <= segs; i++) {
            float t = i / (float) segs;
            float u = 1.0f - t;
            float b0 = u * u * u;
            float b1 = 3.0f * u * u * t;
            float b2 = 3.0f * u * t * t;
            float b3 = t * t * t;
            px[i] = b0 * x0 + b1 * cx1 + b2 * cx2 + b3 * x3;
            py[i] = b0 * y0 + b1 * cy1 + b2 * cy2 + b3 * y3;
        }

        float half = coreThicknessPx * 0.5f;
        float feather = 1.25f;
        int clear = argb & 0x00FFFFFF;

        float[] nx = new float[segs + 1];
        float[] ny = new float[segs + 1];
        for (int i = 0; i <= segs; i++) {
            float dx = i == 0 ? (px[1] - px[0]) : (i == segs ? (px[i] - px[i - 1]) : (px[i + 1] - px[i - 1]));
            float dy = i == 0 ? (py[1] - py[0]) : (i == segs ? (py[i] - py[i - 1]) : (py[i + 1] - py[i - 1]));
            float len = (float) Math.hypot(dx, dy);
            if (len < 1e-4f) {
                nx[i] = 0.0f;
                ny[i] = -1.0f;
            } else {
                nx[i] = dy / len;
                ny[i] = -dx / len;
            }
        }

        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        for (int i = 0; i < segs; i++) {
            float c0tx = px[i] + nx[i] * half, c0ty = py[i] + ny[i] * half;
            float c0bx = px[i] - nx[i] * half, c0by = py[i] - ny[i] * half;
            float c1tx = px[i + 1] + nx[i + 1] * half, c1ty = py[i + 1] + ny[i + 1] * half;
            float c1bx = px[i + 1] - nx[i + 1] * half, c1by = py[i + 1] - ny[i + 1] * half;

            float f0tx = px[i] + nx[i] * (half + feather), f0ty = py[i] + ny[i] * (half + feather);
            float f0bx = px[i] - nx[i] * (half + feather), f0by = py[i] - ny[i] * (half + feather);
            float f1tx = px[i + 1] + nx[i + 1] * (half + feather), f1ty = py[i + 1] + ny[i + 1] * (half + feather);
            float f1bx = px[i + 1] - nx[i + 1] * (half + feather), f1by = py[i + 1] - ny[i + 1] * (half + feather);

            quadGrad(vc, mat, f0tx, f0ty, clear, c0tx, c0ty, argb, c1tx, c1ty, argb, f1tx, f1ty, clear);
            quad(vc, mat, c0tx, c0ty, c0bx, c0by, c1bx, c1by, c1tx, c1ty, argb);
            quadGrad(vc, mat, c0bx, c0by, argb, f0bx, f0by, clear, f1bx, f1by, clear, c1bx, c1by, argb);
        }
    }

    /**
     * Сетка 1px с привязкой шага и смещения к целым физическим пикселям экрана.
     */
    public static void drawSubtleGrid(GuiGraphics g, float x, float y, float w, float h,
                                      float panX, float panY, float zoom, float minorStep,
                                      int minorArgb, int majorArgb) {
        int step = Math.max(12, Math.round(minorStep * zoom));
        int ox = Math.round(panX);
        int oy = Math.round(panY);
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(w);
        int ih = Math.round(h);

        int startOffsetX = ((ox % step) + step) % step;
        for (int gx = ix + startOffsetX; gx < ix + iw; gx += step) {
            int worldIdx = Math.round((gx - ix - ox) / (float) step);
            boolean isMajor = Math.abs(worldIdx) % 4 == 0;
            fillRect(g, gx, iy, 1.0f, ih, isMajor ? majorArgb : minorArgb);
        }
        int startOffsetY = ((oy % step) + step) % step;
        for (int gy = iy + startOffsetY; gy < iy + ih; gy += step) {
            int worldIdx = Math.round((gy - iy - oy) / (float) step);
            boolean isMajor = Math.abs(worldIdx) % 4 == 0;
            fillRect(g, ix, gy, iw, 1.0f, isMajor ? majorArgb : minorArgb);
        }
    }

    // ==================== SCRATCH ПЛОСКИЕ ФОРМЫ БЕЗ ТЕНЕЙ И ОБВОДОК ====================

    public static void drawScratchStackBlock(GuiGraphics g, float x, float y, float w, float h,
                                             float radius, int fillArgb) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(x + w) - ix;
        int ih = Math.round(y + h) - iy;
        fillRoundedRect(g, ix, iy, iw, ih, Math.min(radius, 2.0f), fillArgb);
        int tabX = ix + Math.min(18, Math.round(iw * 0.14f));
        int tabW = Math.min(26, Math.round(iw * 0.22f));
        if (tabW >= 10) {
            fillRect(g, tabX, iy + ih, tabW, 3.0f, fillArgb);
        }
    }

    public static void drawScratchCBlock(GuiGraphics g, float x, float y, float w,
                                         float headerH, float bodyH, float footerH,
                                         float spineW, float radius, int fillArgb) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(x + w) - ix;
        int hh = Math.round(headerH);
        int bh = Math.round(bodyH);
        int fh = Math.round(footerH);
        int sw = Math.round(spineW);
        float r = Math.min(radius, 2.0f);

        fillRoundedRect(g, ix, iy, iw, hh, r, fillArgb);
        fillRect(g, ix, iy + hh, sw, bh, fillArgb);
        fillRoundedRect(g, ix, iy + hh + bh, iw, fh, r, fillArgb);

        int tabX = ix + Math.min(18, Math.round(iw * 0.14f));
        int tabW = Math.min(26, Math.round(iw * 0.22f));
        if (tabW >= 10) {
            fillRect(g, tabX, iy + hh + bh + fh, tabW, 3.0f, fillArgb);
        }
    }

    public static void drawScratchPill(GuiGraphics g, float x, float y, float w, float h, int fillArgb) {
        fillRoundedRect(g, Math.round(x), Math.round(y), Math.round(w), Math.round(h), 2.0f, fillArgb);
    }

    public static void drawScratchChip(GuiGraphics g, float x, float y, float w, float h, int fillArgb, int borderArgb) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(x + w) - ix;
        int ih = Math.round(y + h) - iy;
        fillRect(g, ix, iy, iw, ih, fillArgb);
        if (alpha(borderArgb) != 0) {
            drawRoundedBorder(g, ix, iy, iw, ih, 0.0f, 1.0f, borderArgb);
        }
    }

    public static void drawScratchHexPill(GuiGraphics g, float x, float y, float w, float h, int fillArgb) {
        if (w <= 0.0f || h <= 0.0f || alpha(fillArgb) == 0) return;
        float ix = Math.round(x);
        float iy = Math.round(y);
        float iw = Math.round(w);
        float ih = Math.round(h);
        float tip = Math.min(10.0f, Math.min(ih * 0.45f, iw * 0.22f));
        float my = iy + ih * 0.5f;
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        quad(vc, mat, ix, my, ix + tip, iy + ih, ix + tip, iy + ih, ix + tip, iy, fillArgb);
        quad(vc, mat, ix + tip, iy, ix + tip, iy + ih, ix + iw - tip, iy + ih, ix + iw - tip, iy, fillArgb);
        quad(vc, mat, ix + iw - tip, iy, ix + iw - tip, iy + ih, ix + iw, my, ix + iw, my, fillArgb);
    }

    // ==================== ВЕКТОРНЫЕ ИКОНКИ ====================

    public static void drawIconSidebar(GuiGraphics g, float cx, float cy, float size, int argb) {
        float hw = size * 0.5f;
        float bh = Math.max(1.5f, Math.round(size * 0.14f));
        fillRect(g, cx - hw, cy - size * 0.34f, size, bh, argb);
        fillRect(g, cx - hw, cy - bh * 0.5f, size, bh, argb);
        fillRect(g, cx - hw, cy + size * 0.34f - bh, size, bh, argb);
    }

    public static void drawIconUndo(GuiGraphics g, float cx, float cy, float size, int argb) {
        float r = size * 0.4f;
        drawLine(g, cx + r, cy, cx - r, cy, 1.8f, argb);
        drawLine(g, cx - r, cy, cx - r * 0.15f, cy - r * 0.72f, 1.8f, argb);
        drawLine(g, cx - r, cy, cx - r * 0.15f, cy + r * 0.72f, 1.8f, argb);
    }

    public static void drawIconRedo(GuiGraphics g, float cx, float cy, float size, int argb) {
        float r = size * 0.4f;
        drawLine(g, cx - r, cy, cx + r, cy, 1.8f, argb);
        drawLine(g, cx + r, cy, cx + r * 0.15f, cy - r * 0.72f, 1.8f, argb);
        drawLine(g, cx + r, cy, cx + r * 0.15f, cy + r * 0.72f, 1.8f, argb);
    }

    public static void drawIconArrowRight(GuiGraphics g, float cx, float cy, float size, int argb) {
        float r = size * 0.42f;
        drawLine(g, cx - r, cy, cx + r, cy, 1.6f, argb);
        drawLine(g, cx + r, cy, cx + r * 0.2f, cy - r * 0.65f, 1.6f, argb);
        drawLine(g, cx + r, cy, cx + r * 0.2f, cy + r * 0.65f, 1.6f, argb);
    }

    public static void drawIconPlay(GuiGraphics g, float cx, float cy, float size, int argb) {
        float r = size * 0.42f;
        Matrix4f mat = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        quad(vc, mat, cx - r * 0.7f, cy - r, cx - r * 0.7f, cy + r, cx + r * 0.9f, cy, cx + r * 0.9f, cy, argb);
    }

    public static void drawIconChevron(GuiGraphics g, float cx, float cy, float size, boolean down, int argb) {
        float hw = size * 0.36f;
        float hh = size * 0.22f;
        if (down) {
            drawLine(g, cx - hw, cy - hh, cx, cy + hh, 1.8f, argb);
            drawLine(g, cx, cy + hh, cx + hw, cy - hh, 1.8f, argb);
        } else {
            drawLine(g, cx - hw, cy + hh, cx, cy - hh, 1.8f, argb);
            drawLine(g, cx, cy - hh, cx + hw, cy + hh, 1.8f, argb);
        }
    }

    public static void drawIconClose(GuiGraphics g, float cx, float cy, float size, int argb) {
        float r = size * 0.36f;
        drawLine(g, cx - r, cy - r, cx + r, cy + r, 1.8f, argb);
        drawLine(g, cx - r, cy + r, cx + r, cy - r, 1.8f, argb);
    }

    public static void drawIconGear(GuiGraphics g, float cx, float cy, float size, int argb) {
        float r = size * 0.34f;
        drawCircleOutline(g, cx, cy, r, 1.8f, argb);
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0 * i) / 6.0;
            float x1 = cx + (float) Math.cos(ang) * (r + 0.5f);
            float y1 = cy + (float) Math.sin(ang) * (r + 0.5f);
            float x2 = cx + (float) Math.cos(ang) * (r + size * 0.2f);
            float y2 = cy + (float) Math.sin(ang) * (r + size * 0.2f);
            drawLine(g, x1, y1, x2, y2, 1.8f, argb);
        }
    }

    // ==================== ЦВЕТА И ВЕРШИНЫ ====================

    private static void quad(VertexConsumer vc, Matrix4f mat,
                             float x1, float y1, float x2, float y2,
                             float x3, float y3, float x4, float y4, int argb) {
        int a = alpha(argb), r = red(argb), gr = green(argb), b = blue(argb);
        vc.addVertex(mat, x1, y1, 0.0f).setColor(r, gr, b, a);
        vc.addVertex(mat, x2, y2, 0.0f).setColor(r, gr, b, a);
        vc.addVertex(mat, x3, y3, 0.0f).setColor(r, gr, b, a);
        vc.addVertex(mat, x4, y4, 0.0f).setColor(r, gr, b, a);
    }

    private static void quadGrad(VertexConsumer vc, Matrix4f mat,
                                 float x1, float y1, int c1,
                                 float x2, float y2, int c2,
                                 float x3, float y3, int c3,
                                 float x4, float y4, int c4) {
        vc.addVertex(mat, x1, y1, 0.0f).setColor(red(c1), green(c1), blue(c1), alpha(c1));
        vc.addVertex(mat, x2, y2, 0.0f).setColor(red(c2), green(c2), blue(c2), alpha(c2));
        vc.addVertex(mat, x3, y3, 0.0f).setColor(red(c3), green(c3), blue(c3), alpha(c3));
        vc.addVertex(mat, x4, y4, 0.0f).setColor(red(c4), green(c4), blue(c4), alpha(c4));
    }

    private static int alpha(int argb) { return (argb >>> 24) & 0xFF; }
    private static int red(int argb) { return (argb >>> 16) & 0xFF; }
    private static int green(int argb) { return (argb >>> 8) & 0xFF; }
    private static int blue(int argb) { return argb & 0xFF; }
}
