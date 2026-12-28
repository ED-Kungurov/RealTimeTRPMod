package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Процедурный генератор спектральных масок в палитре заклинаний (#8575fc) поверх ванильных спрайтов предметов
 * (для «Малого вызова» школы Вызова — без создания отдельных предметов/текстур).
 */
public final class ConjuredItemTextureRegistry {

    // Градиент оттенков #8575fc (от тёмной тени до светлого блика)
    private static final int DARK_R = 0x2F, DARK_G = 0x24, DARK_B = 0x6B;
    private static final int MID_R  = 0x85, MID_G  = 0x75, MID_B  = 0xFC;
    private static final int LIGHT_R = 0xE3, LIGHT_G = 0xDC, LIGHT_B = 0xFF;

    private static final Map<ResourceLocation, ResourceLocation> CACHE = new ConcurrentHashMap<>();

    private ConjuredItemTextureRegistry() {}

    public static ResourceLocation getConjuredTexture(TextureAtlasSprite sprite) {
        if (sprite == null) return null;
        SpriteContents contents = sprite.contents();
        ResourceLocation spriteName = contents.name();
        ResourceLocation cached = CACHE.get(spriteName);
        if (cached != null) {
            return cached;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return null;

        NativeImage src = contents.getOriginalImage();
        int w = src.getWidth();
        int h = src.getHeight();
        NativeImage out = new NativeImage(w, h, false);

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = src.getPixelRGBA(x, y);
                int a = (abgr >>> 24) & 0xFF;
                if (a == 0) {
                    out.setPixelRGBA(x, y, 0);
                    continue;
                }
                int b = (abgr >>> 16) & 0xFF;
                int g = (abgr >>> 8) & 0xFF;
                int r = abgr & 0xFF;
                float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;

                int nr, ng, nb;
                if (lum < 0.5F) {
                    float t = lum * 2.0F;
                    nr = lerpInt(DARK_R, MID_R, t);
                    ng = lerpInt(DARK_G, MID_G, t);
                    nb = lerpInt(DARK_B, MID_B, t);
                } else {
                    float t = (lum - 0.5F) * 2.0F;
                    nr = lerpInt(MID_R, LIGHT_R, t);
                    ng = lerpInt(MID_G, LIGHT_G, t);
                    nb = lerpInt(MID_B, LIGHT_B, t);
                }
                // Полупрозрачная спектральная дымка с сохранением читаемости формы
                int na = Math.max(1, (int) (a * 0.90F));
                int outColor = (na << 24) | (nb << 16) | (ng << 8) | nr;
                out.setPixelRGBA(x, y, outColor);
            }
        }

        String safeName = (spriteName.getNamespace() + "_" + spriteName.getPath()).replaceAll("[^a-z0-9_]", "_");
        ResourceLocation dynamicId = ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "dynamic/conjured/" + safeName);
        mc.getTextureManager().register(dynamicId, new DynamicTexture(out));
        CACHE.put(spriteName, dynamicId);
        return dynamicId;
    }

    public static synchronized void reset() {
        Minecraft mc = Minecraft.getInstance();
        for (ResourceLocation loc : CACHE.values()) {
            if (mc != null) {
                mc.getTextureManager().release(loc);
            }
        }
        CACHE.clear();
    }

    private static int lerpInt(int a, int b, float t) {
        return Math.max(0, Math.min(255, Math.round(a + (b - a) * t)));
    }
}
