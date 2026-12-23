package com.dndmod.dndmod.client.gui.vector;

import com.dndmod.dndmod.DnDMod;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.providers.FreeTypeUtil;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FreeType;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Нативный 1:1 системный TrueType-шрифт для непиксельного HiDPI-интерфейса редактора.
 * Кэширует отдельный атлас FreeType под каждый целый размер пикселя (11..30px) с {@code oversample = 1.0f}.
 */
public final class StudioFont {

    // ФИКС БАГА: Текст в редакторе выглядел «мыльным», дрожащим и рваным при любом масштабе.
    // ПРИЧИНА СБОЯ: Ранее создавался единственный атлас 11pt с OVERSAMPLE=4.0 (глифы 44px),
    // который затем уменьшался через PoseStack поверх GL_NEAREST-текстуры FontTexture — GPU отбрасывал
    // пиксели точечной выборкой, съедая тонкие штрихи букв.
    // РЕШЕНИЕ: Кэшируем точный нативный атлас FreeType под каждый целый размер пикселя с oversample=1.0f
    // и округляем координаты отрисовки до целых физических пикселей.

    private static final int MIN_PX = 11;
    private static final int MAX_PX = 30;

    private static final String[] REGULAR_PATHS_WIN = {
            "C:\\Windows\\Fonts\\seguisb.ttf",
            "C:\\Windows\\Fonts\\segoeuib.ttf",
            "C:\\Windows\\Fonts\\arialbd.ttf",
            "C:\\Windows\\Fonts\\segoeui.ttf",
            "C:\\Windows\\Fonts\\arial.ttf"
    };
    private static final String[] BOLD_PATHS_WIN = {
            "C:\\Windows\\Fonts\\segoeuib.ttf",
            "C:\\Windows\\Fonts\\arialbd.ttf",
            "C:\\Windows\\Fonts\\seguisb.ttf"
    };
    private static final String[] REGULAR_PATHS_LINUX = {
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf"
    };
    private static final String[] BOLD_PATHS_LINUX = {
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
    };
    private static final String[] REGULAR_PATHS_MAC = {
            "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
            "/System/Library/Fonts/Supplemental/Arial.ttf",
            "/Library/Fonts/Arial.ttf"
    };
    private static final String[] BOLD_PATHS_MAC = {
            "/System/Library/Fonts/Supplemental/Arial Bold.ttf"
    };

    private record CachedFont(FontSet set, Font font) {}

    private static boolean bytesLoaded = false;
    private static byte[] regularBytes = null;
    private static byte[] boldBytes = null;

    private static final Map<Integer, CachedFont> REGULAR_CACHE = new HashMap<>();
    private static final Map<Integer, CachedFont> BOLD_CACHE = new HashMap<>();

    private StudioFont() {}

    private static synchronized void ensureBytesLoaded() {
        if (bytesLoaded) return;
        bytesLoaded = true;
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] regCandidates;
        String[] boldCandidates;
        if (os.contains("win")) {
            regCandidates = REGULAR_PATHS_WIN;
            boldCandidates = BOLD_PATHS_WIN;
        } else if (os.contains("mac")) {
            regCandidates = REGULAR_PATHS_MAC;
            boldCandidates = BOLD_PATHS_MAC;
        } else {
            regCandidates = REGULAR_PATHS_LINUX;
            boldCandidates = BOLD_PATHS_LINUX;
        }
        regularBytes = readFirstExisting(regCandidates);
        boldBytes = readFirstExisting(boldCandidates);
        if (boldBytes == null) {
            boldBytes = regularBytes;
        }
    }

    private static byte[] readFirstExisting(String[] candidates) {
        for (String c : candidates) {
            try {
                Path p = Path.of(c);
                if (Files.isRegularFile(p) && Files.isReadable(p)) {
                    return Files.readAllBytes(p);
                }
            } catch (IOException ignored) {}
        }
        return null;
    }

    private static int clampPx(float sizePx) {
        return Math.max(MIN_PX, Math.min(MAX_PX, Math.round(sizePx)));
    }

    private static float baselineAdjust(int px) {
        return Math.max(0.0f, (px - 11.0f) * 0.55f);
    }

    private static synchronized Font getTrueTypeFont(int px, boolean bold) {
        ensureBytesLoaded();
        byte[] src = bold ? boldBytes : regularBytes;
        if (src == null) return null;

        Map<Integer, CachedFont> cache = bold ? BOLD_CACHE : REGULAR_CACHE;
        CachedFont cached = cache.get(px);
        if (cached != null) {
            return cached.font();
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getTextureManager() == null) return null;

        ByteBuffer buf = null;
        FT_Face face = null;
        boolean providerOwnsFace = false;
        try {
            buf = MemoryUtil.memAlloc(src.length);
            buf.put(src);
            buf.flip();

            TrueTypeGlyphProvider provider;
            synchronized (FreeTypeUtil.LIBRARY_LOCK) {
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    PointerBuffer ptr = stack.mallocPointer(1);
                    FreeTypeUtil.assertError(
                            FreeType.FT_New_Memory_Face(FreeTypeUtil.getLibrary(), buf, 0L, ptr),
                            "StudioFont init"
                    );
                    face = FT_Face.create(ptr.get());
                }
                String format = FreeType.FT_Get_Font_Format(face);
                if (!"TrueType".equals(format)) {
                    throw new IOException("Unsupported font format: " + format);
                }
                provider = new TrueTypeGlyphProvider(buf, face, (float) px, 1.0f, 0.0f, 0.0f, "");
                providerOwnsFace = true;
            }

            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(
                    DnDMod.MOD_ID,
                    "studio_font_" + (bold ? "b_" : "r_") + px
            );
            FontSet set = new FontSet(mc.getTextureManager(), rl);
            set.reload(List.of(new GlyphProvider.Conditional(provider, FontOption.Filter.ALWAYS_PASS)), Set.of());
            Font font = new Font(loc -> set, false);
            cache.put(px, new CachedFont(set, font));
            return font;
        } catch (Throwable t) {
            DnDMod.LOGGER.warn("StudioFont failed to build {}px {} font: {}", px, bold ? "bold" : "regular", t.getMessage());
            if (!providerOwnsFace) {
                if (face != null) {
                    synchronized (FreeTypeUtil.LIBRARY_LOCK) {
                        FreeType.FT_Done_Face(face);
                    }
                }
                if (buf != null) {
                    MemoryUtil.memFree(buf);
                }
            }
            return null;
        }
    }

    public static boolean isUsingTrueType() {
        ensureBytesLoaded();
        return regularBytes != null;
    }

    public static float width(String text, float sizePx, boolean bold) {
        if (text == null || text.isEmpty()) return 0.0f;
        int px = clampPx(sizePx);
        Font ttf = getTrueTypeFont(px, bold);
        if (ttf != null) {
            return (float) ttf.width(text);
        }
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.font != null ? mc.font.width(text) * (sizePx / 9.0f) : 0.0f;
    }

    public static float lineHeight(float sizePx) {
        return Math.round(clampPx(sizePx) * 1.2f);
    }

    public static String trimToWidth(String text, float maxWidthPx, float sizePx, boolean bold) {
        if (text == null || text.isEmpty() || maxWidthPx <= 0.0f) return "";
        if (width(text, sizePx, bold) <= maxWidthPx) return text;
        String ellipsis = "...";
        float ellW = width(ellipsis, sizePx, bold);
        if (ellW >= maxWidthPx) return "";
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (width(text.substring(0, mid), sizePx, bold) + ellW <= maxWidthPx) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, lo) + ellipsis;
    }

    public static void draw(GuiGraphics g, String text, float x, float y, float sizePx, int argb, boolean bold) {
        if (text == null || text.isEmpty()) return;
        int px = clampPx(sizePx);
        Font ttf = getTrueTypeFont(px, bold);
        if (ttf != null) {
            int ix = Math.round(x);
            int iy = Math.round(y + baselineAdjust(px));
            g.drawString(ttf, text, ix, iy, argb, false);
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.font == null) return;
        float scale = sizePx / 9.0f;
        g.pose().pushPose();
        g.pose().translate(Math.round(x), Math.round(y), 0.0f);
        g.pose().scale(scale, scale, 1.0f);
        g.drawString(mc.font, text, 0, 0, argb, false);
        g.pose().popPose();
    }

    public static void drawCentered(GuiGraphics g, String text, float cx, float y, float sizePx, int argb, boolean bold) {
        if (text == null || text.isEmpty()) return;
        float w = width(text, sizePx, bold);
        draw(g, text, Math.round(cx - w * 0.5f), Math.round(y), sizePx, argb, bold);
    }

    public static void drawRightAligned(GuiGraphics g, String text, float rightX, float y, float sizePx, int argb, boolean bold) {
        if (text == null || text.isEmpty()) return;
        float w = width(text, sizePx, bold);
        draw(g, text, Math.round(rightX - w), Math.round(y), sizePx, argb, bold);
    }

    public static synchronized void reset() {
        for (CachedFont cf : REGULAR_CACHE.values()) {
            try { cf.set().close(); } catch (Throwable ignored) {}
        }
        REGULAR_CACHE.clear();
        for (CachedFont cf : BOLD_CACHE.values()) {
            try { cf.set().close(); } catch (Throwable ignored) {}
        }
        BOLD_CACHE.clear();
    }
}
