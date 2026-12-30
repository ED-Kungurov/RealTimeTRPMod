package com.dndmod.dndmod.map;

import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.map.RangerMapData.ChunkTerrainSnapshot;
import com.dndmod.dndmod.map.RangerMapData.CustomMarker;
import com.dndmod.dndmod.map.RangerMapData.DiscoveredStructure;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Постоянное хранилище карты следопыта с автоматическим разделением по измерениям (SavedData на ServerLevel).
 * Хранит сжатые снимки природного ландшафта, открытые структуры и пользовательские метки каждого игрока.
 */
public class RangerMapSavedData extends SavedData {

    private static final String DATA_NAME = "dndmod_ranger_map";
    private static final String TAG_PLAYERS = "players";
    private static final String TAG_UUID = "uuid";
    private static final String TAG_CHUNKS_ZIP = "chunksZip";
    private static final String TAG_STRUCTURES = "structures";
    private static final String TAG_MARKERS = "markers";
    private static final String TAG_LEGACY_MIGRATED = "legacyMigrated";

    public static final SavedData.Factory<RangerMapSavedData> FACTORY =
            new SavedData.Factory<>(RangerMapSavedData::new, RangerMapSavedData::load);

    private final Map<UUID, PlayerMapState> players = new HashMap<>();

    public RangerMapSavedData() {
    }

    public static RangerMapSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public PlayerMapState getState(UUID playerId) {
        return players.computeIfAbsent(playerId, id -> new PlayerMapState());
    }

    /**
     * Однократный перенос старых меток (и догружаемых старых чанков) из PlayerPersisted в Overworld SavedData.
     */
    public void migrateLegacyIfNeeded(ServerPlayer player) {
        PlayerMapState state = getState(player.getUUID());
        if (state.legacyMigrated) {
            return;
        }
        if (player.serverLevel().dimension() != Level.OVERWORLD) {
            state.legacyMigrated = true;
            setDirty();
            return;
        }

        CompoundTag pTag = HotbarLayoutManager.getPersistedData(player);
        boolean changed = false;

        if (pTag.contains("RangerMarkers", Tag.TAG_COMPOUND)) {
            List<CustomMarker> oldMarkers = RangerMapData.decodeMarkers(pTag.getCompound("RangerMarkers"));
            if (!oldMarkers.isEmpty()) {
                for (CustomMarker m : oldMarkers) {
                    if (state.markers.size() < RangerMapData.MAX_MARKERS) {
                        state.markers.add(m);
                        changed = true;
                    }
                }
            }
        }

        if (pTag.contains("ExploredChunks", Tag.TAG_LONG_ARRAY)) {
            ServerLevel level = player.serverLevel();
            long[] oldChunks = pTag.getLongArray("ExploredChunks");
            for (long packed : oldChunks) {
                int cx = (int) ((packed >> 40) & 0xFFFFFFL);
                if ((cx & 0x800000) != 0) cx |= 0xFF000000;
                int cz = (int) ((packed >> 16) & 0xFFFFFFL);
                if ((cz & 0x800000) != 0) cz |= 0xFF000000;
                long key = ChunkPos.asLong(cx, cz);
                if (!state.chunks.containsKey(key) && level.hasChunk(cx, cz)) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk != null) {
                        state.chunks.put(key, RangerMapTerrainSampler.sampleChunk(level, chunk));
                        for (DiscoveredStructure ds : RangerMapTerrainSampler.scanStructuresInChunk(level, chunk, player)) {
                            state.structures.putIfAbsent(ds.uniqueKey(), ds);
                        }
                        changed = true;
                    }
                }
            }
        }

        state.legacyMigrated = true;
        if (changed || !players.isEmpty()) {
            setDirty();
        }
    }

    /**
     * Исследует область 5x5 чанков вокруг игрока. Не подгружает выгруженные чанки с диска.
     */
    public ExploreDelta exploreAround(ServerPlayer player, int centerCx, int centerCz) {
        ServerLevel level = player.serverLevel();
        PlayerMapState state = getState(player.getUUID());
        List<ChunkTerrainSnapshot> newChunks = new ArrayList<>();
        List<DiscoveredStructure> newStructures = new ArrayList<>();
        boolean dirty = false;

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int cx = centerCx + dx;
                int cz = centerCz + dz;
                long key = ChunkPos.asLong(cx, cz);

                // БАГФИКС: Старый updateExploredChunk вызывал getHeight/getBlockState напрямую и мог синхронно подгружать
                // незагруженные чанки, вызывая фризы сервера при быстром передвижении.
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }

                if (!state.chunks.containsKey(key)) {
                    ChunkTerrainSnapshot snap = RangerMapTerrainSampler.sampleChunk(level, chunk);
                    state.chunks.put(key, snap);
                    newChunks.add(snap);
                    dirty = true;
                }

                // Структуры проверяем для загруженных чанков 5x5 (включая детализацию зданий деревни)
                for (DiscoveredStructure ds : RangerMapTerrainSampler.scanStructuresInChunk(level, chunk, player)) {
                    if (RangerMapData.isHiddenStructureType(ds.type())) {
                        continue;
                    }
                    if (state.structures.putIfAbsent(ds.uniqueKey(), ds) == null) {
                        newStructures.add(ds);
                        dirty = true;
                    }
                }
            }
        }

        if (dirty) {
            setDirty();
        }
        return new ExploreDelta(newChunks, newStructures);
    }

    public boolean addMarker(UUID playerId, int x, int z, String rawName) {
        PlayerMapState state = getState(playerId);
        if (state.markers.size() >= RangerMapData.MAX_MARKERS) {
            return false;
        }
        String safeName = rawName != null ? rawName.trim() : "";
        if (safeName.isEmpty()) {
            return false;
        }
        if (safeName.length() > RangerMapData.MAX_MARKER_NAME_LEN) {
            safeName = safeName.substring(0, RangerMapData.MAX_MARKER_NAME_LEN);
        }
        state.markers.add(new CustomMarker(x, z, safeName));
        setDirty();
        return true;
    }

    public boolean deleteMarkerNear(UUID playerId, int x, int z, double maxRadiusBlocks) {
        PlayerMapState state = getState(playerId);
        double maxDistSq = maxRadiusBlocks * maxRadiusBlocks;
        boolean removed = state.markers.removeIf(m -> {
            double dx = m.x() - x;
            double dz = m.z() - z;
            return dx * dx + dz * dz <= maxDistSq;
        });
        if (removed) {
            setDirty();
        }
        return removed;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag playersList = new ListTag();
        for (Map.Entry<UUID, PlayerMapState> entry : players.entrySet()) {
            PlayerMapState state = entry.getValue();
            CompoundTag pTag = new CompoundTag();
            pTag.putUUID(TAG_UUID, entry.getKey());
            pTag.putBoolean(TAG_LEGACY_MIGRATED, state.legacyMigrated);
            if (!state.chunks.isEmpty()) {
                pTag.putByteArray(TAG_CHUNKS_ZIP, RangerMapData.encodeChunksCompressed(state.chunks.values()));
            }
            if (!state.structures.isEmpty()) {
                pTag.put(TAG_STRUCTURES, RangerMapData.encodeStructures(state.structures.values()));
            }
            if (!state.markers.isEmpty()) {
                pTag.put(TAG_MARKERS, RangerMapData.encodeMarkers(state.markers));
            }
            playersList.add(pTag);
        }
        tag.put(TAG_PLAYERS, playersList);
        return tag;
    }

    public static RangerMapSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        RangerMapSavedData data = new RangerMapSavedData();
        if (!tag.contains(TAG_PLAYERS, Tag.TAG_LIST)) {
            return data;
        }
        ListTag playersList = tag.getList(TAG_PLAYERS, Tag.TAG_COMPOUND);
        for (int i = 0; i < playersList.size(); i++) {
            CompoundTag pTag = playersList.getCompound(i);
            if (!pTag.hasUUID(TAG_UUID)) {
                continue;
            }
            UUID uuid = pTag.getUUID(TAG_UUID);
            PlayerMapState state = new PlayerMapState();
            state.legacyMigrated = pTag.getBoolean(TAG_LEGACY_MIGRATED);

            if (pTag.contains(TAG_CHUNKS_ZIP, Tag.TAG_BYTE_ARRAY)) {
                for (ChunkTerrainSnapshot snap : RangerMapData.decodeChunksCompressed(pTag.getByteArray(TAG_CHUNKS_ZIP))) {
                    state.chunks.put(ChunkPos.asLong(snap.cx(), snap.cz()), snap);
                }
            }
            if (pTag.contains(TAG_STRUCTURES, Tag.TAG_COMPOUND)) {
                for (DiscoveredStructure ds : RangerMapData.decodeStructures(pTag.getCompound(TAG_STRUCTURES))) {
                    if (RangerMapData.isHiddenStructureType(ds.type())) {
                        continue;
                    }
                    state.structures.put(ds.uniqueKey(), ds);
                }
            }
            if (pTag.contains(TAG_MARKERS, Tag.TAG_COMPOUND)) {
                state.markers.addAll(RangerMapData.decodeMarkers(pTag.getCompound(TAG_MARKERS)));
            }
            data.players.put(uuid, state);
        }
        return data;
    }

    public record ExploreDelta(List<ChunkTerrainSnapshot> newChunks, List<DiscoveredStructure> newStructures) {
        public boolean isEmpty() {
            return newChunks.isEmpty() && newStructures.isEmpty();
        }
    }

    public static final class PlayerMapState {
        public final Map<Long, ChunkTerrainSnapshot> chunks = new LinkedHashMap<>();
        public final Map<String, DiscoveredStructure> structures = new LinkedHashMap<>();
        public final List<CustomMarker> markers = new ArrayList<>();
        public boolean legacyMigrated = false;
    }
}
