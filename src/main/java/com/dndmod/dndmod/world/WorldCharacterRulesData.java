package com.dndmod.dndmod.world;

import com.dndmod.dndmod.network.packet.SyncWorldRulesPacket;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Мировое хранилище правил генерации персонажей (выбор хоста на весь мир):
 * - MODE_UNSET (0): хост ещё не зафиксировал режим;
 * - MODE_QUOTA (1): стандартное распределение 24 очков (квота) + фиксированное среднее ХП на уровень;
 * - MODE_DICE  (2): бросок 4к6 (отброс наименьшего) × 6 при создании + бросок кости хитов на каждом уровне >= 2.
 *
 * Как только хост/OP выбирает один из режимов, он сохраняется на весь мир и остальные игроки обязаны использовать его же.
 */
public class WorldCharacterRulesData extends SavedData {

    public static final int MODE_UNSET = 0;
    public static final int MODE_QUOTA = 1;
    public static final int MODE_DICE = 2;

    private static final String DATA_NAME = "dndmod_world_character_rules";
    private static final String TAG_MODE = "generationMode";
    private static final String TAG_ROLLS = "pendingCreationRolls";
    private static final String TAG_DICE_FLAT = "pendingCreationDiceFlat";

    public static final SavedData.Factory<WorldCharacterRulesData> FACTORY =
            new SavedData.Factory<>(WorldCharacterRulesData::new, WorldCharacterRulesData::load);

    private int generationMode = MODE_UNSET;
    private final Map<UUID, int[]> pendingCreationRolls = new HashMap<>();
    private final Map<UUID, int[]> pendingCreationDiceFlat = new HashMap<>();

    public WorldCharacterRulesData() {
    }

    public static WorldCharacterRulesData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static boolean isHostOrOp(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        MinecraftServer server = player.getServer();
        return server != null && (server.isSingleplayerOwner(player.getGameProfile()) || player.hasPermissions(2));
    }

    public int getGenerationMode() {
        return generationMode;
    }

    public boolean isDiceMode() {
        return generationMode == MODE_DICE;
    }

    public boolean isQuotaMode() {
        return generationMode == MODE_QUOTA;
    }

    public boolean isLocked() {
        return generationMode != MODE_UNSET;
    }

    public boolean tryLockMode(ServerPlayer actor, int targetMode) {
        if (generationMode != MODE_UNSET) {
            return false;
        }
        if (!isHostOrOp(actor)) {
            return false;
        }
        if (targetMode != MODE_QUOTA && targetMode != MODE_DICE) {
            return false;
        }
        generationMode = targetMode;
        setDirty();
        syncToAll(actor.getServer());
        return true;
    }

    /**
     * Разблокирует выбор способа генерации характеристик (квота / кубы) для хоста/OP,
     * например при пересоздании персонажа через /dnd recreate.
     */
    public boolean unlockModeForHost(ServerPlayer actor) {
        if (!isHostOrOp(actor)) {
            return false;
        }
        if (generationMode != MODE_UNSET) {
            generationMode = MODE_UNSET;
            setDirty();
        }
        syncToAll(actor.getServer());
        return true;
    }

    /**
     * Возвращает уже сохранённый пул 6 бросков игрока или генерирует новый (4к6 с отбрасыванием наименьшего × 6).
     * Хранение на сервере предотвращает переброс перезаходом или повторным открытием экрана.
     */
    public int[] getOrGenerateCreationRolls(UUID playerId) {
        int[] existing = pendingCreationRolls.get(playerId);
        if (existing != null && existing.length == 6) {
            return existing.clone();
        }
        int[] sums = new int[6];
        int[] flat = new int[24];
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 6; i++) {
            int[] d = new int[]{
                    rng.nextInt(1, 7),
                    rng.nextInt(1, 7),
                    rng.nextInt(1, 7),
                    rng.nextInt(1, 7)
            };
            Arrays.sort(d);
            // Сортируем по убыванию: d[0], d[1], d[2] — учитываются, d[3] — отброшенный минимум
            int a = d[3], b = d[2], c = d[1], dropped = d[0];
            flat[i * 4] = a;
            flat[i * 4 + 1] = b;
            flat[i * 4 + 2] = c;
            flat[i * 4 + 3] = dropped;
            sums[i] = a + b + c;
        }
        pendingCreationRolls.put(playerId, sums);
        pendingCreationDiceFlat.put(playerId, flat);
        setDirty();
        return sums.clone();
    }

    public int[] getPendingCreationRolls(UUID playerId) {
        int[] arr = pendingCreationRolls.get(playerId);
        return arr != null ? arr.clone() : null;
    }

    public int[] getPendingCreationDiceFlat(UUID playerId) {
        int[] arr = pendingCreationDiceFlat.get(playerId);
        return arr != null ? arr.clone() : null;
    }

    public void clearPendingRolls(UUID playerId) {
        boolean removed = pendingCreationRolls.remove(playerId) != null;
        removed |= pendingCreationDiceFlat.remove(playerId) != null;
        if (removed) {
            setDirty();
        }
    }

    public static void syncToPlayer(ServerPlayer player) {
        if (player == null || player.getServer() == null) {
            return;
        }
        WorldCharacterRulesData data = get(player.getServer());
        int[] scores = data.pendingCreationRolls.get(player.getUUID());
        int[] flat = data.pendingCreationDiceFlat.get(player.getUUID());
        boolean hasPool = scores != null && scores.length == 6 && flat != null && flat.length == 24;
        PacketDistributor.sendToPlayer(player, new SyncWorldRulesPacket(
                data.generationMode,
                isHostOrOp(player),
                hasPool,
                hasPool ? scores.clone() : new int[0],
                hasPool ? flat.clone() : new int[0]
        ));
    }

    public static void syncToAll(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            syncToPlayer(sp);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(TAG_MODE, generationMode);
        CompoundTag rollsTag = new CompoundTag();
        for (Map.Entry<UUID, int[]> entry : pendingCreationRolls.entrySet()) {
            rollsTag.putIntArray(entry.getKey().toString(), entry.getValue());
        }
        tag.put(TAG_ROLLS, rollsTag);
        CompoundTag flatTag = new CompoundTag();
        for (Map.Entry<UUID, int[]> entry : pendingCreationDiceFlat.entrySet()) {
            flatTag.putIntArray(entry.getKey().toString(), entry.getValue());
        }
        tag.put(TAG_DICE_FLAT, flatTag);
        return tag;
    }

    public static WorldCharacterRulesData load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldCharacterRulesData data = new WorldCharacterRulesData();
        int mode = tag.getInt(TAG_MODE);
        data.generationMode = (mode == MODE_QUOTA || mode == MODE_DICE) ? mode : MODE_UNSET;
        if (tag.contains(TAG_ROLLS, CompoundTag.TAG_COMPOUND)) {
            CompoundTag rollsTag = tag.getCompound(TAG_ROLLS);
            for (String key : rollsTag.getAllKeys()) {
                try {
                    UUID uuid = UUID.fromString(key);
                    int[] arr = rollsTag.getIntArray(key);
                    if (arr.length == 6) {
                        data.pendingCreationRolls.put(uuid, arr);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        if (tag.contains(TAG_DICE_FLAT, CompoundTag.TAG_COMPOUND)) {
            CompoundTag flatTag = tag.getCompound(TAG_DICE_FLAT);
            for (String key : flatTag.getAllKeys()) {
                try {
                    UUID uuid = UUID.fromString(key);
                    int[] arr = flatTag.getIntArray(key);
                    if (arr.length == 24) {
                        data.pendingCreationDiceFlat.put(uuid, arr);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return data;
    }
}
