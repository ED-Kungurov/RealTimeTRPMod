package com.dndmod.dndmod.client.map;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.map.RangerMapData;
import com.dndmod.dndmod.map.RangerMapData.ChunkTerrainSnapshot;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * GPU-кеш регион-тайлов (16x16 чанков = 256x256 px) для плавной и быстрой отрисовки карты следопыта.
 * Окрашивает природные блоки в антикварные пергаментные градации, добавляет NW-затенение склонов,
 * топографические изолинии каждые 8 блоков, тушевую береговую линию и мягкий край тумана войны.
 */
public final class RangerMapAtlasCache {

    public static final int REGION_CHUNKS = 16;
    public static final int REGION_PIXELS = REGION_CHUNKS * 16; // 256

    private static final int INK_CONTOUR_RGB = 0x3B2D22;
    private static final int INK_SHORE_RGB = 0x463729;

    private static final Long2ObjectOpenHashMap<RegionTile> REGIONS = new Long2ObjectOpenHashMap<>();

    private RangerMapAtlasCache() {
    }

    public static void markChunkDirty(int cx, int cz) {
        int rx = Math.floorDiv(cx, REGION_CHUNKS);
        int rz = Math.floorDiv(cz, REGION_CHUNKS);
        markRegionDirty(rx, rz);

        // Соседние регионы зависят от границ высот, берегов и края тумана войны
        int localCx = Math.floorMod(cx, REGION_CHUNKS);
        int localCz = Math.floorMod(cz, REGION_CHUNKS);
        if (localCx == 0) markRegionDirty(rx - 1, rz);
        if (localCx == REGION_CHUNKS - 1) markRegionDirty(rx + 1, rz);
        if (localCz == 0) markRegionDirty(rx, rz - 1);
        if (localCz == REGION_CHUNKS - 1) markRegionDirty(rx, rz + 1);
    }

    private static void markRegionDirty(int rx, int rz) {
        RegionTile tile = REGIONS.get(ChunkPos.asLong(rx, rz));
        if (tile != null) {
            tile.dirty = true;
        }
    }

    /**
     * Возвращает готовую текстуру региона (или null, если в регионе нет исследованных чанков).
     */
    public static ResourceLocation getOrBuildRegion(int rx, int rz, boolean smoothOverview) {
        long key = ChunkPos.asLong(rx, rz);
        RegionTile tile = REGIONS.get(key);

        if (tile == null) {
            if (!regionHasAnyExploredChunk(rx, rz)) {
                return null;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
                return null;
            }
            NativeImage image = new NativeImage(NativeImage.Format.RGBA, REGION_PIXELS, REGION_PIXELS, true);
            DynamicTexture texture = new DynamicTexture(image);
            String safePath = "dynamic/ranger_map_" + Math.abs(rx) + (rx < 0 ? "n" : "p")
                    + "_" + Math.abs(rz) + (rz < 0 ? "n" : "p");
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, safePath);
            mc.getTextureManager().register(id, texture);
            tile = new RegionTile(image, texture, id);
            REGIONS.put(key, tile);
        }

        if (tile.dirty) {
            rebuildRegion(tile, rx, rz);
        }

        if (!tile.filterInitialized || tile.lastLinearFilter != smoothOverview) {
            tile.texture.setFilter(smoothOverview, false);
            applyClampToEdge(tile.texture);
            tile.lastLinearFilter = smoothOverview;
            tile.filterInitialized = true;
        }

        return tile.id;
    }

    private static boolean regionHasAnyExploredChunk(int rx, int rz) {
        int startCx = rx * REGION_CHUNKS;
        int startCz = rz * REGION_CHUNKS;
        for (int cz = startCz; cz < startCz + REGION_CHUNKS; cz++) {
            for (int cx = startCx; cx < startCx + REGION_CHUNKS; cx++) {
                if (ClientRangerMapData.hasChunk(cx, cz)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void rebuildRegion(RegionTile tile, int rx, int rz) {
        NativeImage img = tile.image;
        img.fillRect(0, 0, REGION_PIXELS, REGION_PIXELS, 0x00000000);

        int startCx = rx * REGION_CHUNKS;
        int startCz = rz * REGION_CHUNKS;

        for (int rcz = 0; rcz < REGION_CHUNKS; rcz++) {
            int cz = startCz + rcz;
            for (int rcx = 0; rcx < REGION_CHUNKS; rcx++) {
                int cx = startCx + rcx;
                ChunkTerrainSnapshot snap = ClientRangerMapData.getChunk(cx, cz);
                if (snap == null) {
                    continue;
                }

                boolean expN = ClientRangerMapData.hasChunk(cx, cz - 1);
                boolean expS = ClientRangerMapData.hasChunk(cx, cz + 1);
                boolean expW = ClientRangerMapData.hasChunk(cx - 1, cz);
                boolean expE = ClientRangerMapData.hasChunk(cx + 1, cz);

                int basePxX = rcx << 4;
                int basePxZ = rcz << 4;
                int chunkWorldX = cx << 4;
                int chunkWorldZ = cz << 4;

                for (int lz = 0; lz < 16; lz++) {
                    int wz = chunkWorldZ + lz;
                    for (int lx = 0; lx < 16; lx++) {
                        byte cat = snap.getCategory(lx, lz);
                        if (cat == RangerMapData.CAT_UNEXPLORED) {
                            continue;
                        }
                        int wx = chunkWorldX + lx;
                        int y = snap.getHeight(lx, lz);

                        int baseRgb = getAntiqueBaseColor(cat);
                        int r = (baseRgb >> 16) & 0xFF;
                        int g = (baseRgb >> 8) & 0xFF;
                        int b = baseRgb & 0xFF;

                        // Лёгкое детерминированное зерно бумаги (±4)
                        int grain = (((wx * 73856093) ^ (wz * 19349663)) & 7) - 4;
                        r = clampByte(r + grain);
                        g = clampByte(g + grain);
                        b = clampByte(b + (grain / 2));

                        int yN = ClientRangerMapData.getHeightAt(wx, wz - 1);
                        int yW = ClientRangerMapData.getHeightAt(wx - 1, wz);
                        byte catN = ClientRangerMapData.getCategoryAt(wx, wz - 1);
                        byte catS = ClientRangerMapData.getCategoryAt(wx, wz + 1);
                        byte catW = ClientRangerMapData.getCategoryAt(wx - 1, wz);
                        byte catE = ClientRangerMapData.getCategoryAt(wx + 1, wz);

                        if (RangerMapData.isVoid(cat)) {
                            // Исследованная пустота (воид): плоский чернильный индиго без рельефа и изолиний
                            int vGrain = (((wx * 73856093) ^ (wz * 19349663)) & 3) - 1;
                            r = clampByte(r + vGrain);
                            g = clampByte(g + vGrain);
                            b = clampByte(b + vGrain);
                        } else if (RangerMapData.isWater(cat)) {
                            // Вода плоская, но с лёгкой тенью от северного/западного берега
                            boolean bankN = catN != RangerMapData.CAT_UNEXPLORED && !RangerMapData.isWater(catN) && !RangerMapData.isVoid(catN);
                            boolean bankW = catW != RangerMapData.CAT_UNEXPLORED && !RangerMapData.isWater(catW) && !RangerMapData.isVoid(catW);
                            if (bankN || bankW) {
                                r = clampByte((int) (r * 0.90f));
                                g = clampByte((int) (g * 0.90f));
                                b = clampByte((int) (b * 0.92f));
                            }
                        } else {
                            // NW hillshade (освещение склонов в стиле Xaero; пустоту воида в расчёте не учитываем)
                            int dhN = (yN != Integer.MIN_VALUE) ? (y - yN) : 0;
                            int dhW = (yW != Integer.MIN_VALUE) ? (y - yW) : 0;
                            int slope = Math.max(-5, Math.min(5, dhN + dhW));
                            float slopeFactor = Math.max(0.68f, Math.min(1.24f, 1.0f + slope * 0.058f));

                            // Мягкая высотная градация (вершины чуть светлее, низины глубже)
                            float altFactor = Math.max(0.90f, Math.min(1.12f, 1.0f + (y - 68) * 0.0014f));
                            float totalFactor = slopeFactor * altFactor;

                            r = clampByte(Math.round(r * totalFactor));
                            g = clampByte(Math.round(g * totalFactor));
                            b = clampByte(Math.round(b * totalFactor));

                            // Топографические изолинии каждые 8 блоков + резкие обрывы >= 3 блока
                            int band = Math.floorDiv(y, 8);
                            boolean contourN = yN != Integer.MIN_VALUE && !RangerMapData.isWater(catN)
                                    && (band > Math.floorDiv(yN, 8) || (y - yN) >= 3);
                            boolean contourW = yW != Integer.MIN_VALUE && !RangerMapData.isWater(catW)
                                    && (band > Math.floorDiv(yW, 8) || (y - yW) >= 3);
                            if (contourN || contourW) {
                                float inkMix = isCanopy(cat) ? 0.14f : 0.22f;
                                r = mixChannel(r, (INK_CONTOUR_RGB >> 16) & 0xFF, inkMix);
                                g = mixChannel(g, (INK_CONTOUR_RGB >> 8) & 0xFF, inkMix);
                                b = mixChannel(b, INK_CONTOUR_RGB & 0xFF, inkMix);
                            }

                            // Картографическая береговая линия / край острова на стыке суши с водой или воидом
                            if (RangerMapData.isWater(catN) || RangerMapData.isWater(catS)
                                    || RangerMapData.isWater(catW) || RangerMapData.isWater(catE)
                                    || RangerMapData.isVoid(catN) || RangerMapData.isVoid(catS)
                                    || RangerMapData.isVoid(catW) || RangerMapData.isVoid(catE)) {
                                r = mixChannel(r, (INK_SHORE_RGB >> 16) & 0xFF, 0.30f);
                                g = mixChannel(g, (INK_SHORE_RGB >> 8) & 0xFF, 0.30f);
                                b = mixChannel(b, INK_SHORE_RGB & 0xFF, 0.30f);
                            }
                        }

                        // Мягкий пергаментный край у границы с неисследованными чанками
                        int edgeDist = 3;
                        if (!expW) edgeDist = Math.min(edgeDist, lx);
                        if (!expE) edgeDist = Math.min(edgeDist, 15 - lx);
                        if (!expN) edgeDist = Math.min(edgeDist, lz);
                        if (!expS) edgeDist = Math.min(edgeDist, 15 - lz);
                        int alpha = (edgeDist == 0) ? 130 : (edgeDist == 1) ? 205 : 255;

                        // ВАЖНО: NativeImage.setPixelRGBA в Minecraft 1.21.1 принимает формат ABGR!
                        img.setPixelRGBA(basePxX + lx, basePxZ + lz, toAbgr(alpha, r, g, b));
                    }
                }
            }
        }

        tile.texture.upload();
        // БАГФИКС ПОЛОСОК НА КАРТЕ: На границах 256-блочных регионов появлялись заметные полосы при масштабировании.
        // ПРИЧИНА: DynamicTexture по умолчанию использует режим GL_REPEAT, из-за чего при линейной фильтрации
        // крайние пиксели 0 и 255 региона смешивались с противоположной стороной той же текстуры.
        // РЕШЕНИЕ: Принудительно задаём GL_CLAMP_TO_EDGE по обеим осям S и T после загрузки и смены фильтра.
        applyClampToEdge(tile.texture);
        tile.dirty = false;
    }

    private static void applyClampToEdge(DynamicTexture texture) {
        texture.bind();
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    private static boolean isCanopy(byte cat) {
        return cat == RangerMapData.CAT_FOREST_CANOPY
                || cat == RangerMapData.CAT_CONIFER_CANOPY
                || cat == RangerMapData.CAT_JUNGLE_CANOPY
                || cat == RangerMapData.CAT_CHERRY_CANOPY;
    }

    /**
     * Антикварная пергаментная палитра (согласована с mapplains.png #D8C097 и mapfog_of_war.png #BEA884).
     */
    public static int getAntiqueBaseColor(byte cat) {
        return switch (cat) {
            case RangerMapData.CAT_GRASS_PLAINS -> 0xC9B98A;
            case RangerMapData.CAT_GRASS_LUSH -> 0xB4AE7C;
            case RangerMapData.CAT_GRASS_DRY -> 0xCEB67E;
            case RangerMapData.CAT_GRASS_COLD -> 0xB5B48E;
            case RangerMapData.CAT_GRASS_SWAMP -> 0x96946E;
            case RangerMapData.CAT_FOREST_CANOPY -> 0x8A9868;
            case RangerMapData.CAT_CONIFER_CANOPY -> 0x6E7E5B;
            case RangerMapData.CAT_JUNGLE_CANOPY -> 0x778E5B;
            case RangerMapData.CAT_CHERRY_CANOPY -> 0xCCA39B;
            case RangerMapData.CAT_DIRT_PODZOL -> 0xA68963;
            case RangerMapData.CAT_SAND -> 0xDFC896;
            case RangerMapData.CAT_RED_SAND_TERRACOTTA -> 0xBE8459;
            case RangerMapData.CAT_STONE -> 0x9C9383;
            case RangerMapData.CAT_DEEPSLATE -> 0x6E6860;
            case RangerMapData.CAT_SNOW_ICE -> 0xECE4D2;
            case RangerMapData.CAT_WATER_SHALLOW -> 0xA7B7B2;
            case RangerMapData.CAT_WATER_MEDIUM -> 0x849FA4;
            case RangerMapData.CAT_WATER_DEEP -> 0x67828C;
            case RangerMapData.CAT_WATER_SWAMP -> 0x7F927C;
            case RangerMapData.CAT_LAVA -> 0xC66D45;
            case RangerMapData.CAT_MYCELIUM -> 0xA38C96;
            case RangerMapData.CAT_NETHER_TERRAIN -> 0x9E685C;
            case RangerMapData.CAT_END_TERRAIN -> 0xD5CCA8;
            case RangerMapData.CAT_CRIMSON_FOREST -> 0x8C434A;
            case RangerMapData.CAT_WARPED_FOREST -> 0x59867C;
            case RangerMapData.CAT_SOUL_VALLEY -> 0x6E5D50;
            case RangerMapData.CAT_VOID -> 0x292430;
            case RangerMapData.CAT_CHORUS -> 0x8E699A;
            default -> 0xC9B98A;
        };
    }

    private static int clampByte(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static int mixChannel(int base, int target, float amount) {
        return clampByte(Math.round(base * (1.0f - amount) + target * amount));
    }

    private static int toAbgr(int a, int r, int g, int b) {
        return ((a & 0xFF) << 24) | ((b & 0xFF) << 16) | ((g & 0xFF) << 8) | (r & 0xFF);
    }

    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (RegionTile tile : REGIONS.values()) {
            if (mc != null) {
                mc.getTextureManager().release(tile.id);
            }
        }
        REGIONS.clear();
    }

    private static final class RegionTile {
        final NativeImage image;
        final DynamicTexture texture;
        final ResourceLocation id;
        boolean dirty = true;
        boolean lastLinearFilter = false;
        boolean filterInitialized = false;

        RegionTile(NativeImage image, DynamicTexture texture, ResourceLocation id) {
            this.image = image;
            this.texture = texture;
            this.id = id;
        }
    }
}
