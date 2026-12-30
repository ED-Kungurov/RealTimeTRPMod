package com.dndmod.dndmod.client.map;

import com.dndmod.dndmod.client.gui.RangerMapScreen;
import com.dndmod.dndmod.map.RangerMapData;
import com.dndmod.dndmod.map.RangerMapData.ChunkTerrainSnapshot;
import com.dndmod.dndmod.map.RangerMapData.CustomMarker;
import com.dndmod.dndmod.map.RangerMapData.DiscoveredStructure;
import com.dndmod.dndmod.network.packet.SyncExploredChunksPacket;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Клиентское состояние гибридной карты следопыта для текущего измерения.
 * Обеспечивает O(1)-доступ к попиксельным высотам и категориям природного ландшафта.
 */
public final class ClientRangerMapData {

    private static String activeDimension = "";
    private static final Long2ObjectOpenHashMap<ChunkTerrainSnapshot> CHUNKS = new Long2ObjectOpenHashMap<>();
    private static final Map<String, DiscoveredStructure> STRUCTURES = new LinkedHashMap<>();
    private static final List<CustomMarker> MARKERS = new ArrayList<>();

    private ClientRangerMapData() {
    }

    public static void applyPacket(SyncExploredChunksPacket packet) {
        String packetDim = packet.dimensionId() != null ? packet.dimensionId() : "";
        boolean dimensionChanged = !packetDim.isEmpty() && !packetDim.equals(activeDimension);

        if (packet.fullReset() || dimensionChanged) {
            CHUNKS.clear();
            STRUCTURES.clear();
            RangerMapAtlasCache.clear();
            if (dimensionChanged) {
                RangerMapScreen.resetCamera();
            }
            activeDimension = packetDim;
            if (packet.fullReset() || packet.replaceMarkers()) {
                MARKERS.clear();
            }
        }

        List<ChunkTerrainSnapshot> decodedChunks = RangerMapData.decodeChunksCompressed(packet.compressedChunks());
        for (ChunkTerrainSnapshot snap : decodedChunks) {
            long key = ChunkPos.asLong(snap.cx(), snap.cz());
            CHUNKS.put(key, snap);
            RangerMapAtlasCache.markChunkDirty(snap.cx(), snap.cz());
        }

        if (packet.structuresTag() != null && !packet.structuresTag().isEmpty()) {
            boolean isNether = "minecraft:the_nether".equals(activeDimension);
            for (DiscoveredStructure ds : RangerMapData.decodeStructures(packet.structuresTag())) {
                if (RangerMapData.isHiddenStructureType(ds.type())) {
                    continue;
                }
                if (isNether && "generic_structure".equals(ds.type())) {
                    continue;
                }
                STRUCTURES.put(ds.uniqueKey(), ds);
            }
        }

        if (packet.fullReset() || packet.replaceMarkers()) {
            MARKERS.clear();
            MARKERS.addAll(RangerMapData.decodeMarkers(packet.markersTag()));
        }
    }

    public static ChunkTerrainSnapshot getChunk(int cx, int cz) {
        return CHUNKS.get(ChunkPos.asLong(cx, cz));
    }

    public static boolean hasChunk(int cx, int cz) {
        return CHUNKS.containsKey(ChunkPos.asLong(cx, cz));
    }

    public static int getHeightAt(int wx, int wz) {
        ChunkTerrainSnapshot snap = CHUNKS.get(ChunkPos.asLong(wx >> 4, wz >> 4));
        if (snap == null) {
            return Integer.MIN_VALUE;
        }
        int lx = wx & 15;
        int lz = wz & 15;
        byte cat = snap.getCategory(lx, lz);
        if (cat == RangerMapData.CAT_UNEXPLORED || RangerMapData.isVoid(cat)) {
            return Integer.MIN_VALUE;
        }
        return snap.getHeight(lx, lz);
    }

    public static byte getCategoryAt(int wx, int wz) {
        ChunkTerrainSnapshot snap = CHUNKS.get(ChunkPos.asLong(wx >> 4, wz >> 4));
        if (snap == null) {
            return RangerMapData.CAT_UNEXPLORED;
        }
        return snap.getCategory(wx & 15, wz & 15);
    }

    public static byte getBiomeCategoryAtChunk(int cx, int cz) {
        ChunkTerrainSnapshot snap = CHUNKS.get(ChunkPos.asLong(cx, cz));
        return snap != null ? snap.biomeCat() : 15;
    }

    public static Collection<DiscoveredStructure> getStructures() {
        return STRUCTURES.values();
    }

    public static List<CustomMarker> getMarkers() {
        return MARKERS;
    }

    public static String getActiveDimension() {
        return activeDimension;
    }

    public static void clear() {
        activeDimension = "";
        CHUNKS.clear();
        STRUCTURES.clear();
        MARKERS.clear();
        RangerMapAtlasCache.clear();
    }
}
