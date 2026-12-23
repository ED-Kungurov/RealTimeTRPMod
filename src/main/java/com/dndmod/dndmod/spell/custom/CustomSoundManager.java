package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.network.packet.SyncCustomSoundPacket;
import com.dndmod.dndmod.network.packet.UploadCustomSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Общий (server-safe) менеджер пользовательских аудиофайлов (.ogg / .wav).
 * Хранит звуки глобально в config/dndmod/sounds/ и синхронизирует их чанками по 24 КБ,
 * чтобы обходить ограничения размера пакетов NeoForge без раздувания JSON способностей.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class CustomSoundManager {

    public static final String CUSTOM_PREFIX = "custom:";
    public static final int MAX_SOUND_BYTES = 1_048_576; // 1 МБ
    public static final int CHUNK_SIZE = 24_576; // 24 КБ
    public static final int MAX_CHUNKS = (MAX_SOUND_BYTES + CHUNK_SIZE - 1) / CHUNK_SIZE;

    private static final int MAX_ACTIVE_BUFFERS = 16;
    private static final long BUFFER_TIMEOUT_MS = 30_000L;
    private static final Pattern SAFE_ID = Pattern.compile("^[a-z0-9_]{2,48}$");

    public record SoundEntry(String id, String ext, byte[] data, int contentHash) {}

    private static final class ChunkBuffer {
        final String ext;
        final int totalChunks;
        final byte[][] parts;
        int received;
        final long createdAtMs;

        ChunkBuffer(String ext, int totalChunks) {
            this.ext = ext;
            this.totalChunks = totalChunks;
            this.parts = new byte[totalChunks][];
            this.received = 0;
            this.createdAtMs = System.currentTimeMillis();
        }

        boolean addChunk(int index, byte[] data) {
            if (index < 0 || index >= totalChunks) {
                return false;
            }
            if (parts[index] == null) {
                received++;
            }
            parts[index] = data;
            return received == totalChunks;
        }

        byte[] assemble() {
            int totalLen = 0;
            for (byte[] p : parts) {
                if (p == null) return null;
                totalLen += p.length;
                if (totalLen > MAX_SOUND_BYTES) return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(totalLen);
            for (byte[] p : parts) {
                out.write(p, 0, p.length);
            }
            return out.toByteArray();
        }
    }

    private static final Map<String, SoundEntry> SOUNDS = new LinkedHashMap<>();
    private static final Map<String, ChunkBuffer> UPLOAD_BUFFERS = new LinkedHashMap<>();
    private static final Map<String, ChunkBuffer> SYNC_BUFFERS = new LinkedHashMap<>();

    private CustomSoundManager() {}

    public static Path getGlobalSoundsDir() {
        return FMLPaths.CONFIGDIR.get().resolve(DnDMod.MOD_ID).resolve("sounds");
    }

    public static boolean isCustomSoundId(String soundId) {
        return soundId != null && soundId.trim().toLowerCase(Locale.ROOT).startsWith(CUSTOM_PREFIX);
    }

    public static String stripPrefix(String soundId) {
        if (soundId == null) return "";
        String s = soundId.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith(CUSTOM_PREFIX)) {
            return s.substring(CUSTOM_PREFIX.length());
        }
        return s;
    }

    public static String toSoundId(String rawId) {
        return CUSTOM_PREFIX + sanitizeId(rawId);
    }

    public static String sanitizeId(String raw) {
        if (raw == null || raw.isBlank()) {
            return "snd_custom";
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith(CUSTOM_PREFIX)) {
            s = s.substring(CUSTOM_PREFIX.length());
        }
        if (s.endsWith(".ogg") || s.endsWith(".wav")) {
            s = s.substring(0, s.length() - 4);
        }
        s = s.replaceAll("[^a-z0-9_]", "_");
        s = s.replaceAll("_+", "_");
        s = s.replaceAll("^_+|_+$", "");
        if (s.length() < 2) {
            s = "snd_" + (s.isEmpty() ? "custom" : s);
        }
        if (s.length() > 48) {
            s = s.substring(0, 48).replaceAll("_+$", "");
            if (s.length() < 2) {
                s = "snd_custom";
            }
        }
        return s;
    }

    public static String detectFormatFromMagic(byte[] data) {
        if (data == null || data.length < 12) {
            return null;
        }
        // Ogg container magic: "OggS"
        if (data[0] == 'O' && data[1] == 'g' && data[2] == 'g' && data[3] == 'S') {
            return "ogg";
        }
        // WAV/RIFF magic: "RIFF"...."WAVE"
        if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'A' && data[10] == 'V' && data[11] == 'E') {
            return "wav";
        }
        return null;
    }

    public static String validateAudio(String id, byte[] data) {
        if (id == null || !SAFE_ID.matcher(id).matches()) {
            return "format";
        }
        if (data == null || data.length < 12) {
            return "format";
        }
        if (data.length > MAX_SOUND_BYTES) {
            return "too_large";
        }
        if (detectFormatFromMagic(data) == null) {
            return "format";
        }
        return null;
    }

    public static synchronized void loadGlobalFromDisk() {
        SOUNDS.clear();
        Path dir = getGlobalSoundsDir();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> files = Files.list(dir)) {
                List<Path> audioFiles = files
                        .filter(Files::isRegularFile)
                        .filter(p -> {
                            String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                            return name.endsWith(".ogg") || name.endsWith(".wav");
                        })
                        .sorted()
                        .toList();
                for (Path file : audioFiles) {
                    try {
                        long size = Files.size(file);
                        if (size < 12 || size > MAX_SOUND_BYTES) {
                            DnDMod.LOGGER.warn("Skipping custom sound '{}' (invalid size: {} bytes)", file.getFileName(), size);
                            continue;
                        }
                        byte[] bytes = Files.readAllBytes(file);
                        String ext = detectFormatFromMagic(bytes);
                        if (ext == null) {
                            DnDMod.LOGGER.warn("Skipping custom sound '{}' (invalid magic header)", file.getFileName());
                            continue;
                        }
                        String id = sanitizeId(file.getFileName().toString());
                        SOUNDS.put(id, new SoundEntry(id, ext, bytes, Arrays.hashCode(bytes)));
                    } catch (IOException e) {
                        DnDMod.LOGGER.error("Failed to read custom sound file: {}", file, e);
                    }
                }
            }
            DnDMod.LOGGER.info("Loaded {} custom sound(s) from {}.", SOUNDS.size(), dir);
        } catch (IOException e) {
            DnDMod.LOGGER.error("Failed to initialize global sounds directory: {}", dir, e);
        }
    }

    /**
     * Очистка памяти на клиенте перед подключением к удалённому серверу,
     * чтобы не смешивать локальные звуки с набором сервера.
     */
    public static synchronized void clearInMemory() {
        SOUNDS.clear();
        SYNC_BUFFERS.clear();
    }

    public static synchronized void putClientCache(String rawId, String ext, byte[] data) {
        String id = sanitizeId(rawId);
        String detected = detectFormatFromMagic(data);
        if (detected == null || validateAudio(id, data) != null) {
            return;
        }
        String finalExt = (ext != null && !ext.isBlank()) ? ext.toLowerCase(Locale.ROOT) : detected;
        if (!"ogg".equals(finalExt) && !"wav".equals(finalExt)) {
            finalExt = detected;
        }
        byte[] copy = data.clone();
        SOUNDS.put(id, new SoundEntry(id, finalExt, copy, Arrays.hashCode(copy)));
    }

    public static synchronized SoundEntry saveCustomSound(String rawId, byte[] data, MinecraftServer server) {
        String id = sanitizeId(rawId);
        String err = validateAudio(id, data);
        if (err != null) {
            DnDMod.LOGGER.warn("Rejected invalid custom sound '{}': {}", id, err);
            return null;
        }
        String ext = detectFormatFromMagic(data);
        Path dir = getGlobalSoundsDir();
        try {
            Files.createDirectories(dir);
            String otherExt = "ogg".equals(ext) ? "wav" : "ogg";
            Files.deleteIfExists(dir.resolve(id + "." + otherExt));
            Files.write(dir.resolve(id + "." + ext), data);
            byte[] copy = data.clone();
            SoundEntry entry = new SoundEntry(id, ext, copy, Arrays.hashCode(copy));
            SOUNDS.put(id, entry);
            if (server != null) {
                broadcastSoundToAll(entry);
            }
            DnDMod.LOGGER.info("Saved custom sound '{}' ({}, {} bytes).", id, ext, copy.length);
            return entry;
        } catch (IOException e) {
            DnDMod.LOGGER.error("Failed to save custom sound '{}'", id, e);
            return null;
        }
    }

    public static synchronized boolean deleteCustomSound(String rawId, MinecraftServer server) {
        String id = sanitizeId(rawId);
        if (id.isEmpty()) return false;
        SoundEntry removed = SOUNDS.remove(id);
        Path dir = getGlobalSoundsDir();
        boolean deleted = removed != null;
        try {
            deleted |= Files.deleteIfExists(dir.resolve(id + ".ogg"));
            deleted |= Files.deleteIfExists(dir.resolve(id + ".wav"));
        } catch (IOException e) {
            DnDMod.LOGGER.error("Failed to delete custom sound '{}'", id, e);
        }
        if (server != null) {
            PacketDistributor.sendToAllPlayers(new SyncCustomSoundPacket(id, "", 0, 0, new byte[0]));
        }
        return deleted;
    }

    public static synchronized void acceptUploadChunk(UUID playerUuid, String rawId, String ext,
                                                      int chunkIndex, int totalChunks, byte[] chunkData,
                                                      MinecraftServer server) {
        pruneExpiredBuffers(UPLOAD_BUFFERS);
        String id = sanitizeId(rawId);
        if (totalChunks == 0) {
            deleteCustomSound(id, server);
            return;
        }
        if (totalChunks < 1 || totalChunks > MAX_CHUNKS || chunkIndex < 0 || chunkIndex >= totalChunks
                || chunkData == null || chunkData.length > CHUNK_SIZE) {
            DnDMod.LOGGER.warn("Rejected malformed audio upload chunk for '{}' from {} ({}/{}, len={})",
                    id, playerUuid, chunkIndex, totalChunks, chunkData == null ? -1 : chunkData.length);
            return;
        }
        if (totalChunks == 1) {
            saveCustomSound(id, chunkData, server);
            return;
        }
        String key = (playerUuid != null ? playerUuid.toString() : "local") + ":" + id;
        ChunkBuffer buf = UPLOAD_BUFFERS.get(key);
        if (buf == null || buf.totalChunks != totalChunks) {
            if (UPLOAD_BUFFERS.size() >= MAX_ACTIVE_BUFFERS) {
                evictOldest(UPLOAD_BUFFERS);
            }
            buf = new ChunkBuffer(ext, totalChunks);
            UPLOAD_BUFFERS.put(key, buf);
        }
        if (buf.addChunk(chunkIndex, chunkData.clone())) {
            UPLOAD_BUFFERS.remove(key);
            byte[] assembled = buf.assemble();
            if (assembled != null) {
                saveCustomSound(id, assembled, server);
            }
        }
    }

    /**
     * Принимает чанк S2C-синхронизации на клиенте.
     * Возвращает bare id, когда звук полностью собран или удалён (для инвалидации OpenAL-кэша), иначе null.
     */
    public static synchronized String acceptSyncedChunk(String rawId, String ext,
                                                        int chunkIndex, int totalChunks, byte[] chunkData) {
        pruneExpiredBuffers(SYNC_BUFFERS);
        String id = sanitizeId(rawId);
        if (totalChunks == 0) {
            SOUNDS.remove(id);
            SYNC_BUFFERS.remove(id);
            return id;
        }
        if (totalChunks < 1 || totalChunks > MAX_CHUNKS || chunkIndex < 0 || chunkIndex >= totalChunks
                || chunkData == null || chunkData.length > CHUNK_SIZE) {
            return null;
        }
        if (totalChunks == 1) {
            if (validateAudio(id, chunkData) != null) {
                return null;
            }
            String detected = detectFormatFromMagic(chunkData);
            byte[] copy = chunkData.clone();
            SOUNDS.put(id, new SoundEntry(id, detected, copy, Arrays.hashCode(copy)));
            return id;
        }
        ChunkBuffer buf = SYNC_BUFFERS.get(id);
        if (buf == null || buf.totalChunks != totalChunks) {
            if (SYNC_BUFFERS.size() >= MAX_ACTIVE_BUFFERS) {
                evictOldest(SYNC_BUFFERS);
            }
            buf = new ChunkBuffer(ext, totalChunks);
            SYNC_BUFFERS.put(id, buf);
        }
        if (buf.addChunk(chunkIndex, chunkData.clone())) {
            SYNC_BUFFERS.remove(id);
            byte[] assembled = buf.assemble();
            if (assembled != null && validateAudio(id, assembled) == null) {
                String detected = detectFormatFromMagic(assembled);
                SOUNDS.put(id, new SoundEntry(id, detected, assembled, Arrays.hashCode(assembled)));
                return id;
            }
        }
        return null;
    }

    public static synchronized void syncAllToPlayer(ServerPlayer player) {
        if (player == null) return;
        for (SoundEntry entry : SOUNDS.values()) {
            sendEntryToPlayer(player, entry);
        }
    }

    public static void sendUploadToServer(String rawId, String ext, byte[] data) {
        String id = sanitizeId(rawId);
        if (data == null || data.length == 0 || data.length > MAX_SOUND_BYTES) {
            return;
        }
        int totalChunks = (data.length + CHUNK_SIZE - 1) / CHUNK_SIZE;
        for (int i = 0; i < totalChunks; i++) {
            int start = i * CHUNK_SIZE;
            int end = Math.min(data.length, start + CHUNK_SIZE);
            byte[] chunk = Arrays.copyOfRange(data, start, end);
            PacketDistributor.sendToServer(new UploadCustomSoundPacket(id, ext != null ? ext : "", i, totalChunks, chunk));
        }
    }

    public static synchronized SoundEntry getSound(String soundIdOrBare) {
        String key = stripPrefix(soundIdOrBare);
        return key.isEmpty() ? null : SOUNDS.get(key);
    }

    public static synchronized List<String> getSortedSoundIds() {
        List<String> list = new ArrayList<>(SOUNDS.size());
        for (String id : SOUNDS.keySet()) {
            list.add(CUSTOM_PREFIX + id);
        }
        Collections.sort(list);
        return list;
    }

    private static void broadcastSoundToAll(SoundEntry entry) {
        int totalChunks = (entry.data.length + CHUNK_SIZE - 1) / CHUNK_SIZE;
        for (int i = 0; i < totalChunks; i++) {
            int start = i * CHUNK_SIZE;
            int end = Math.min(entry.data.length, start + CHUNK_SIZE);
            byte[] chunk = Arrays.copyOfRange(entry.data, start, end);
            PacketDistributor.sendToAllPlayers(new SyncCustomSoundPacket(entry.id, entry.ext, i, totalChunks, chunk));
        }
    }

    private static void sendEntryToPlayer(ServerPlayer player, SoundEntry entry) {
        int totalChunks = (entry.data.length + CHUNK_SIZE - 1) / CHUNK_SIZE;
        for (int i = 0; i < totalChunks; i++) {
            int start = i * CHUNK_SIZE;
            int end = Math.min(entry.data.length, start + CHUNK_SIZE);
            byte[] chunk = Arrays.copyOfRange(entry.data, start, end);
            PacketDistributor.sendToPlayer(player, new SyncCustomSoundPacket(entry.id, entry.ext, i, totalChunks, chunk));
        }
    }

    private static void pruneExpiredBuffers(Map<String, ChunkBuffer> map) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, ChunkBuffer>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().createdAtMs > BUFFER_TIMEOUT_MS) {
                it.remove();
            }
        }
    }

    private static void evictOldest(Map<String, ChunkBuffer> map) {
        Iterator<String> it = map.keySet().iterator();
        if (it.hasNext()) {
            it.next();
            it.remove();
        }
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        loadGlobalFromDisk();
    }
}
