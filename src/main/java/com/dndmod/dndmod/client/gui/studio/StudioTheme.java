package com.dndmod.dndmod.client.gui.studio;

/**
 * Палитра и константы размеров (в 1:1 физических пикселях) для непиксельного редактора способностей
 * (гибрид Scratch 2 + Unreal Blueprints).
 */
public final class StudioTheme {

    // --- Фоны ---
    public static final int BG_CANVAS = 0xFF0E1117;
    public static final int BG_PANEL = 0xFF151922;
    public static final int BG_TOOLBAR = 0xFF12161F;
    public static final int BG_SURFACE = 0xFF1C2230;
    public static final int BG_INPUT = 0xFF10141D;
    public static final int BG_HOVER = 0xFF242C3D;
    public static final int BG_MODAL = 0xFF171C26;
    public static final int BG_DIM = 0xAA07090E;
    public static final int BG_TRACK_BODY = 0xE6131720;

    // --- Границы (1 физический пиксель) ---
    public static final int BORDER_SUBTLE = 0xFF232A3B;
    public static final int BORDER_DEFAULT = 0xFF303A50;
    public static final int BORDER_ACTIVE = 0xFF38BDF8;
    public static final int BORDER_DANGER = 0xFFEF4444;

    // --- Сетка канваса ---
    public static final int GRID_MINOR = 0xFF171C27;
    public static final int GRID_MAJOR = 0xFF202736;

    // --- Текст ---
    public static final int TEXT_PRIMARY = 0xFFF1F5F9;
    public static final int TEXT_SECONDARY = 0xFFCBD5E1;
    public static final int TEXT_MUTED = 0xFF8392A7;
    public static final int TEXT_ACCENT = 0xFF60A5FA;
    public static final int TEXT_SUCCESS = 0xFF4ADE80;
    public static final int TEXT_WARN = 0xFFFBBF24;
    public static final int TEXT_DANGER = 0xFFF87171;

    // --- Заголовки 3 треков ---
    public static final int TRACK_MECHANICS = 0xFF2563EB;
    public static final int TRACK_SOUND = 0xFF0D9488;
    public static final int TRACK_VFX = 0xFF9333EA;

    // --- Цвета категорий Scratch 2 ---
    public static final int CAT_FLOW = 0xFFD97706;
    public static final int CAT_COMPONENTS = 0xFF0891B2;
    public static final int CAT_TARGET = 0xFF16A34A;
    public static final int CAT_CHECKS = 0xFFEA580C;
    public static final int CAT_EFFECTS = 0xFFE11D48;
    public static final int CAT_SOUND = 0xFF0D9488;
    public static final int CAT_VFX = 0xFF9333EA;
    public static final int CAT_TAGS = 0xFF4F46E5;

    // --- Провода и подсветки перетаскивания ---
    public static final int WIRE_DIRECT = 0xAA64748B;
    public static final int WIRE_SIGNAL = 0xFFF59E0B;
    public static final int DROP_LINE = 0xFF38BDF8;
    public static final int SOCKET_GLOW = 0xFF38BDF8;
    public static final int TRASH_BG = 0xCC7F1D1D;
    public static final int BTN_PRIMARY = 0xFF2563EB;
    public static final int BTN_PRIMARY_HOVER = 0xFF3B82F6;

    // --- Физические размеры интерфейса ---
    public static final int TOP_BAR_H = 44;
    public static final int PALETTE_TAB_H = 34;
    public static final int PALETTE_OPEN_H = 178;
    public static final int DEFAULT_LEFT_W = 264;
    public static final int MIN_LEFT_W = 190;
    public static final int MAX_LEFT_W = 420;

    private StudioTheme() {}

    public static int withAlpha(int argb, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static int darken(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.min(255, Math.round(((argb >>> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((argb >>> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((argb & 0xFF) * factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int brighten(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.min(255, Math.round(((argb >>> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((argb >>> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((argb & 0xFF) * factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
