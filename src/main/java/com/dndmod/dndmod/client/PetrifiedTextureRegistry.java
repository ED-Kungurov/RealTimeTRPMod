package com.dndmod.dndmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Реестр для процедурной генерации текстур окаменения разной степени (фазы от 0 до 10).
 * Использует двумерный шум для создания эффекта разрастающихся каменных точек.
 */
public class PetrifiedTextureRegistry {
    private static final ResourceLocation[] PHASES = new ResourceLocation[11];
    private static boolean initialized = false;

    public static synchronized void reset() {
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < PHASES.length; i++) {
            if (PHASES[i] != null && mc != null) {
                mc.getTextureManager().release(PHASES[i]);
            }
            PHASES[i] = null;
        }
        initialized = false;
    }

    public static ResourceLocation getPhaseTexture(int phase) {
        if (phase < 0) phase = 0;
        if (phase > 10) phase = 10;
        
        if (!initialized) {
            initTextures();
        }
        return PHASES[phase];
    }

    private static float lerp(float t, float a, float b) {
        return a + t * (b - a);
    }

    private static float noise(float x, float y, float[][] grid) {
        int w = grid.length;
        int h = grid[0].length;
        
        int x0 = (int) Math.floor(x);
        int x1 = x0 + 1;
        int y0 = (int) Math.floor(y);
        int y1 = y0 + 1;
        
        float tx = x - x0;
        float ty = y - y0;
        
        // Зацикливание координат для бесшовности текстуры
        x0 = (x0 % w + w) % w;
        x1 = (x1 % w + w) % w;
        y0 = (y0 % h + h) % h;
        y1 = (y1 % h + h) % h;
        
        // Smoothstep интерполяция
        float sx = tx * tx * (3 - 2 * tx);
        float sy = ty * ty * (3 - 2 * ty);
        
        float n00 = grid[x0][y0];
        float n10 = grid[x1][y0];
        float n01 = grid[x0][y1];
        float n11 = grid[x1][y1];
        
        float nx0 = lerp(sx, n00, n10);
        float nx1 = lerp(sx, n01, n11);
        
        return lerp(sy, nx0, nx1);
    }

    private static synchronized void initTextures() {
        if (initialized) return;
        
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        
        int gridWidth = 16;
        int gridHeight = 16;
        float[][] noiseGrid = new float[gridWidth][gridHeight];
        float[][] detailGrid = new float[gridWidth][gridHeight];
        java.util.Random random = new java.util.Random(1337); // Фиксированный сид для детерминированных пятен
        
        for (int i = 0; i < gridWidth; i++) {
            for (int j = 0; j < gridHeight; j++) {
                noiseGrid[i][j] = random.nextFloat();
                detailGrid[i][j] = random.nextFloat();
            }
        }

        for (int phase = 0; phase <= 10; phase++) {
            NativeImage image = new NativeImage(64, 64, false);
            // Порог шума уменьшается с ростом фазы (больше пикселей покрываются камнем)
            float threshold = 1.0f - (phase / 10.0f);
            
            for (int x = 0; x < 64; x++) {
                for (int y = 0; y < 64; y++) {
                    // Низкочастотный шум для крупных пятен
                    float n = noise(x * 0.12f, y * 0.12f, noiseGrid);
                    
                    if (phase > 0 && n >= threshold) {
                        // Пиксель превратился в камень!
                        // Высокочастотный шум для мелких каменных деталей
                        float detail = noise(x * 0.4f, y * 0.4f, detailGrid);
                        int gray = 100 + (int)(n * 30) + (int)((detail - 0.5f) * 20);
                        gray = Math.max(70, Math.min(180, gray));
                        
                        int r = gray;
                        int g = gray;
                        int b = gray;
                        int a = 255;
                        
                        // ABGR формат для NativeImage
                        int color = (a << 24) | (b << 16) | (g << 8) | r;
                        image.setPixelRGBA(x, y, color);
                    } else {
                        // Прозрачный пиксель (исходный скин)
                        image.setPixelRGBA(x, y, 0);
                    }
                }
            }
            
            DynamicTexture texture = new DynamicTexture(image);
            ResourceLocation location = ResourceLocation.fromNamespaceAndPath("dndmod", "dynamic/petrified_phase_" + phase);
            mc.getTextureManager().register(location, texture);
            PHASES[phase] = location;
        }
        initialized = true;
    }
}
