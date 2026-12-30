package com.dndmod.dndmod.map;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Общие модели данных и компактная сериализация для гибридной карты следопыта
 * (природный top-down ландшафт + иконки структур + пользовательские метки).
 */
public final class RangerMapData {

    public static final int CHUNK_SIZE = 16;
    public static final int CHUNK_AREA = CHUNK_SIZE * CHUNK_SIZE;

    // Категории природных блоков поверхности (0 — не исследовано / пустота)
    public static final byte CAT_UNEXPLORED = 0;
    public static final byte CAT_GRASS_PLAINS = 1;
    public static final byte CAT_GRASS_LUSH = 2;
    public static final byte CAT_GRASS_DRY = 3;
    public static final byte CAT_GRASS_COLD = 4;
    public static final byte CAT_GRASS_SWAMP = 5;
    public static final byte CAT_FOREST_CANOPY = 6;
    public static final byte CAT_CONIFER_CANOPY = 7;
    public static final byte CAT_JUNGLE_CANOPY = 8;
    public static final byte CAT_CHERRY_CANOPY = 9;
    public static final byte CAT_DIRT_PODZOL = 10;
    public static final byte CAT_SAND = 11;
    public static final byte CAT_RED_SAND_TERRACOTTA = 12;
    public static final byte CAT_STONE = 13;
    public static final byte CAT_DEEPSLATE = 14;
    public static final byte CAT_SNOW_ICE = 15;
    public static final byte CAT_WATER_SHALLOW = 16;
    public static final byte CAT_WATER_MEDIUM = 17;
    public static final byte CAT_WATER_DEEP = 18;
    public static final byte CAT_WATER_SWAMP = 19;
    public static final byte CAT_LAVA = 20;
    public static final byte CAT_MYCELIUM = 21;
    public static final byte CAT_NETHER_TERRAIN = 22;
    public static final byte CAT_END_TERRAIN = 23;
    public static final byte CAT_CRIMSON_FOREST = 24;
    public static final byte CAT_WARPED_FOREST = 25;
    public static final byte CAT_SOUL_VALLEY = 26;
    public static final byte CAT_VOID = 27;
    public static final byte CAT_CHORUS = 28;

    public static final int MAX_MARKERS = 64;
    public static final int MAX_MARKER_NAME_LEN = 32;

    private RangerMapData() {
    }

    public static boolean isWater(byte category) {
        return category >= CAT_WATER_SHALLOW && category <= CAT_WATER_SWAMP;
    }

    public static boolean isVoid(byte category) {
        return category == CAT_VOID;
    }

    /**
     * Подземные и мусорные структуры, которые не должны отображаться на карте следопыта.
     */
    public static boolean isHiddenStructureType(String type) {
        if (type == null || type.isEmpty()) {
            return true;
        }
        return "ancient_city".equals(type)
                || "stronghold".equals(type)
                || "trial_chambers".equals(type)
                || "trail_ruins".equals(type);
    }

    /**
     * Снимок природной поверхности одного чанка 16x16.
     * Индекс в массивах: {@code lz * 16 + lx}.
     * Высота кодируется как {@code baseY + (relHeights[i] & 0xFF)}, что даёт точность 1 блок.
     */
    public record ChunkTerrainSnapshot(
            int cx,
            int cz,
            byte biomeCat,
            short baseY,
            byte[] categories,
            byte[] relHeights
    ) {
        public ChunkTerrainSnapshot {
            if (categories == null || categories.length != CHUNK_AREA) {
                throw new IllegalArgumentException("categories must have length " + CHUNK_AREA);
            }
            if (relHeights == null || relHeights.length != CHUNK_AREA) {
                throw new IllegalArgumentException("relHeights must have length " + CHUNK_AREA);
            }
        }

        public byte getCategory(int lx, int lz) {
            return categories[(lz << 4) | lx];
        }

        public int getHeight(int lx, int lz) {
            return baseY + (relHeights[(lz << 4) | lx] & 0xFF);
        }
    }

    /**
     * Обнаруженная структура (одна иконка на всю структуру по {@code startChunkKey}).
     */
    public record DiscoveredStructure(String type, int x, int z, long startChunkKey) {
        public String uniqueKey() {
            return type + ":" + startChunkKey;
        }
    }

    /**
     * Пользовательская метка на карте.
     */
    public record CustomMarker(int x, int z, String name) {
    }

    /**
     * Сжимает коллекцию снимков чанков через zlib (deflate) для компактного хранения в NBT и сети.
     */
    public static byte[] encodeChunksCompressed(Collection<ChunkTerrainSnapshot> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return new byte[0];
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream(Math.max(128, chunks.size() * 96));
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(baos, deflater))) {
            out.writeInt(chunks.size());
            for (ChunkTerrainSnapshot snap : chunks) {
                out.writeInt(snap.cx());
                out.writeInt(snap.cz());
                out.writeByte(snap.biomeCat());
                out.writeShort(snap.baseY());
                out.write(snap.categories());
                out.write(snap.relHeights());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to compress ranger map chunk snapshots", e);
        } finally {
            deflater.end();
        }
        return baos.toByteArray();
    }

    /**
     * Распаковывает коллекцию снимков чанков из zlib-потока.
     */
    public static List<ChunkTerrainSnapshot> decodeChunksCompressed(byte[] data) {
        if (data == null || data.length == 0) {
            return List.of();
        }
        List<ChunkTerrainSnapshot> result = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(data)))) {
            int count = in.readInt();
            if (count < 0 || count > 200_000) {
                return List.of();
            }
            for (int i = 0; i < count; i++) {
                int cx = in.readInt();
                int cz = in.readInt();
                byte biomeCat = in.readByte();
                short baseY = in.readShort();
                byte[] categories = new byte[CHUNK_AREA];
                byte[] relHeights = new byte[CHUNK_AREA];
                in.readFully(categories);
                in.readFully(relHeights);
                result.add(new ChunkTerrainSnapshot(cx, cz, biomeCat, baseY, categories, relHeights));
            }
        } catch (IOException e) {
            return List.of();
        }
        return result;
    }

    public static CompoundTag encodeStructures(Collection<DiscoveredStructure> structures) {
        CompoundTag root = new CompoundTag();
        ListTag list = new ListTag();
        if (structures != null) {
            for (DiscoveredStructure s : structures) {
                CompoundTag tag = new CompoundTag();
                tag.putString("type", s.type());
                tag.putInt("x", s.x());
                tag.putInt("z", s.z());
                tag.putLong("key", s.startChunkKey());
                list.add(tag);
            }
        }
        root.put("list", list);
        return root;
    }

    public static List<DiscoveredStructure> decodeStructures(CompoundTag root) {
        List<DiscoveredStructure> result = new ArrayList<>();
        if (root == null || !root.contains("list", Tag.TAG_LIST)) {
            return result;
        }
        ListTag list = root.getList("list", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            String type = tag.getString("type");
            if (type.isEmpty()) {
                continue;
            }
            result.add(new DiscoveredStructure(type, tag.getInt("x"), tag.getInt("z"), tag.getLong("key")));
        }
        return result;
    }

    public static CompoundTag encodeMarkers(Collection<CustomMarker> markers) {
        CompoundTag root = new CompoundTag();
        ListTag list = new ListTag();
        if (markers != null) {
            for (CustomMarker m : markers) {
                CompoundTag tag = new CompoundTag();
                tag.putInt("x", m.x());
                tag.putInt("z", m.z());
                tag.putString("name", m.name() != null ? m.name() : "");
                list.add(tag);
            }
        }
        root.put("list", list);
        return root;
    }

    public static List<CustomMarker> decodeMarkers(CompoundTag root) {
        List<CustomMarker> result = new ArrayList<>();
        if (root == null || !root.contains("list", Tag.TAG_LIST)) {
            return result;
        }
        ListTag list = root.getList("list", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            String name = tag.getString("name");
            result.add(new CustomMarker(tag.getInt("x"), tag.getInt("z"), name));
        }
        return result;
    }
}
