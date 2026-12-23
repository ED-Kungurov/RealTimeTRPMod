package com.dndmod.dndmod.client.gui.blueprint;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Визуальная палитра и 1px-примитивы в стиле Unreal Engine 5 Blueprints
 * без толстых «пиксельных» рамок.
 */
public final class BlueprintTheme {

    public static final int BG_CANVAS = 0xFF111318;
    public static final int BG_PANEL = 0xFF161920;
    public static final int BG_TOOLBAR = 0xFF13161B;
    public static final int BG_SURFACE = 0xFF1E222B;
    public static final int BG_SURFACE_HOVER = 0xFF282E3A;
    public static final int BG_INPUT = 0xFF0E1015;
    public static final int BG_NODE = 0xEE1A1D24;
    public static final int BG_NODE_SELECTED = 0xF5212631;

    public static final int BORDER_HAIRLINE = 0xFF2A303D;
    public static final int BORDER_SUBTLE = 0xFF1E222C;
    public static final int GRID_MINOR = 0xFF181B22;
    public static final int GRID_MAJOR = 0xFF222731;

    public static final int ACCENT_BLUE = 0xFF3B82F6;
    public static final int ACCENT_BLUE_HOVER = 0xFF4F92FF;
    public static final int ACCENT_SELECT = 0xFF5CA4FF;

    public static final int TEXT_PRIMARY = 0xFFE6EAF2;
    public static final int TEXT_SECONDARY = 0xFFB8C0D0;
    public static final int TEXT_MUTED = 0xFF7D8699;

    public static final int HDR_EVENT = 0xFFA63434;
    public static final int HDR_TARGET = 0xFF235C9C;
    public static final int HDR_RESOLVE = 0xFF6B36B8;
    public static final int HDR_BUILTIN = 0xFF5244AD;
    public static final int HDR_DAMAGE = 0xFFB8541A;
    public static final int HDR_HEAL = 0xFF147862;
    public static final int HDR_BUFF = 0xFFA87D18;
    public static final int HDR_SCALING = 0xFF1D704D;
    public static final int HDR_VFX = 0xFF0E748C;

    public static final int WIRE_EXEC = 0xFFE8EDF5;
    public static final int WIRE_PASS = 0xFF5AD29A;
    public static final int WIRE_VFX = 0xFF38BDF8;
    public static final int WIRE_SCALING = 0xFF34D399;
    public static final int WIRE_BUILTIN = 0xFFA78BFA;

    private BlueprintTheme() {}

    public static void drawHairlineBox(GuiGraphics g, int x, int y, int w, int h, int bgColor, int borderColor) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + h, bgColor);
        drawHairlineOutline(g, x, y, w, h, borderColor);
    }

    public static void drawHairlineOutline(GuiGraphics g, int x, int y, int w, int h, int borderColor) {
        if (w <= 1 || h <= 1) return;
        g.fill(x, y, x + w, y + 1, borderColor);
        g.fill(x, y + h - 1, x + w, y + h, borderColor);
        g.fill(x, y + 1, x + 1, y + h - 1, borderColor);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);
    }

    public static void drawGrid(GuiGraphics g, int x, int y, int w, int h, double panX, double panY, double zoom) {
        g.fill(x, y, x + w, y + h, BG_CANVAS);
        double minor = Math.max(8.0, 16.0 * zoom);
        double major = minor * 5.0;

        double oxMinor = ((panX % minor) + minor) % minor;
        double oyMinor = ((panY % minor) + minor) % minor;
        for (double gx = x + oxMinor; gx < x + w; gx += minor) {
            int ix = (int) Math.round(gx);
            g.fill(ix, y, ix + 1, y + h, GRID_MINOR);
        }
        for (double gy = y + oyMinor; gy < y + h; gy += minor) {
            int iy = (int) Math.round(gy);
            g.fill(x, iy, x + w, iy + 1, GRID_MINOR);
        }

        double oxMajor = ((panX % major) + major) % major;
        double oyMajor = ((panY % major) + major) % major;
        for (double gx = x + oxMajor; gx < x + w; gx += major) {
            int ix = (int) Math.round(gx);
            g.fill(ix, y, ix + 1, y + h, GRID_MAJOR);
        }
        for (double gy = y + oyMajor; gy < y + h; gy += major) {
            int iy = (int) Math.round(gy);
            g.fill(x, iy, x + w, iy + 1, GRID_MAJOR);
        }
    }

    public static void drawBezierWire(GuiGraphics g, float x1, float y1, float x2, float y2, int color) {
        float tangent = Math.max(28.0f, Math.abs(x2 - x1) * 0.45f);
        float cx1 = x1 + tangent;
        float cy1 = y1;
        float cx2 = x2 - tangent;
        float cy2 = y2;

        final int segments = 26;
        int prevX = Math.round(x1);
        int prevY = Math.round(y1);
        for (int i = 1; i <= segments; i++) {
            float t = (float) i / segments;
            float u = 1.0f - t;
            float u2 = u * u;
            float t2 = t * t;
            float bx = (u2 * u) * x1 + 3.0f * u2 * t * cx1 + 3.0f * u * t2 * cx2 + (t2 * t) * x2;
            float by = (u2 * u) * y1 + 3.0f * u2 * t * cy1 + 3.0f * u * t2 * cy2 + (t2 * t) * y2;
            int nx = Math.round(bx);
            int ny = Math.round(by);
            drawThinLine(g, prevX, prevY, nx, ny, color);
            prevX = nx;
            prevY = ny;
        }
    }

    private static void drawThinLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;

        int cx = x0;
        int cy = y0;
        int guard = 0;
        while (guard++ < 4096) {
            g.fill(cx, cy, cx + 1, cy + 1, color);
            if (cx == x1 && cy == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                cx += sx;
            }
            if (e2 < dx) {
                err += dx;
                cy += sy;
            }
        }
    }

    public static void drawExecPin(GuiGraphics g, int cx, int cy, int color) {
        // Изящный треугольный exec-пин в духе Blueprints
        g.fill(cx - 2, cy - 3, cx + 1, cy + 4, color);
        g.fill(cx + 1, cy - 2, cx + 3, cy + 3, color);
        g.fill(cx + 3, cy - 1, cx + 4, cy + 2, color);
    }

    public static void drawDataPin(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 2, cx + 3, cy + 3, color);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, BG_NODE);
        g.fill(cx, cy, cx + 1, cy + 1, color);
    }
}
