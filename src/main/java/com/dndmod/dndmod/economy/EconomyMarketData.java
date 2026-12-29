package com.dndmod.dndmod.economy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Хранилище рыночной насыщенности (по деревням и по всему миру) с ежедневным восстановлением спроса,
 * а также вспомогательные методы для дневного бюджета монет конкретного жителя/торговца (в EN, 1 E = 10 EN).
 */
public class EconomyMarketData extends SavedData {

    private static final String DATA_NAME = "dndmod_economy_market";
    private static final String TAG_LAST_DAY = "lastDecayDay";
    private static final String TAG_WORLD_SOLD = "worldSold";
    private static final String TAG_VILLAGE_SOLD = "villageSold";

    public static final String KEY_BUDGET_REMAINING = "DndMerchantBudgetEn";
    public static final String KEY_BUDGET_INIT = "DndMerchantBudgetInit";

    public static final SavedData.Factory<EconomyMarketData> FACTORY =
            new SavedData.Factory<>(EconomyMarketData::new, EconomyMarketData::load);

    private long lastDecayDay = -1L;
    private final Map<String, Integer> worldSold = new HashMap<>();
    private final Map<String, Map<String, Integer>> villageSold = new HashMap<>();

    public EconomyMarketData() {
    }

    public static EconomyMarketData get(MinecraftServer server) {
        EconomyMarketData data = server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
        long currentDay = Math.max(0L, server.overworld().getDayTime() / 24000L);
        data.applyDailyDecayIfNeeded(currentDay);
        return data;
    }

    private void applyDailyDecayIfNeeded(long currentDay) {
        if (lastDecayDay < 0L) {
            lastDecayDay = currentDay;
            setDirty();
            return;
        }
        if (currentDay <= lastDecayDay) {
            return;
        }
        long daysPassed = Math.min(30L, currentDay - lastDecayDay);
        double factor = Math.pow(0.85, daysPassed);
        lastDecayDay = currentDay;

        decayMap(worldSold, factor);
        Iterator<Map.Entry<String, Map<String, Integer>>> vIt = villageSold.entrySet().iterator();
        while (vIt.hasNext()) {
            Map.Entry<String, Map<String, Integer>> entry = vIt.next();
            decayMap(entry.getValue(), factor);
            if (entry.getValue().isEmpty()) {
                vIt.remove();
            }
        }
        setDirty();
    }

    private static void decayMap(Map<String, Integer> map, double factor) {
        Iterator<Map.Entry<String, Integer>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Integer> entry = it.next();
            int next = (int) Math.floor(entry.getValue() * factor);
            if (next <= 0) {
                it.remove();
            } else {
                entry.setValue(next);
            }
        }
    }

    public static String getVillageKey(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        int regionX = pos.getX() >> 7; // сектора по 128 блоков ~ одна деревня
        int regionZ = pos.getZ() >> 7;
        return dim + ":" + regionX + "," + regionZ;
    }

    public int getVillageSold(ServerLevel level, BlockPos pos, String itemId) {
        if (itemId == null || itemId.isEmpty()) return 0;
        Map<String, Integer> map = villageSold.get(getVillageKey(level, pos));
        return map == null ? 0 : map.getOrDefault(itemId, 0);
    }

    public int getWorldSold(String itemId) {
        if (itemId == null || itemId.isEmpty()) return 0;
        return worldSold.getOrDefault(itemId, 0);
    }

    public void recordSale(ServerLevel level, BlockPos pos, String itemId, int quantity) {
        if (itemId == null || itemId.isEmpty() || quantity <= 0) return;
        String vKey = getVillageKey(level, pos);
        villageSold.computeIfAbsent(vKey, k -> new HashMap<>())
                .merge(itemId, quantity, Integer::sum);
        worldSold.merge(itemId, quantity, Integer::sum);
        setDirty();
    }

    public static double getVillageMultiplier(int alreadySold) {
        return 0.45 + 0.55 / (1.0 + Math.max(0, alreadySold) / 64.0);
    }

    public static double getWorldMultiplier(int alreadySold) {
        return 0.60 + 0.40 / (1.0 + Math.max(0, alreadySold) / 512.0);
    }

    // ==================== ДНЕВНОЙ БЮДЖЕТ ЖИТЕЛЯ / ТОРГОВЦА ====================

    public static int getMaxBudgetEn(Merchant merchant) {
        if (merchant instanceof Villager villager) {
            int lvl = villager.getVillagerData().getLevel();
            return switch (lvl) {
                case 1 -> 400;   // 40 E
                case 2 -> 800;   // 80 E
                case 3 -> 1400;  // 140 E
                case 4 -> 2200;  // 220 E
                default -> 3500; // 350 E
            };
        }
        return 1200; // 120 E для странствующего торговца / модовых торговцев
    }

    public static int getRemainingBudgetEn(Merchant merchant) {
        int max = getMaxBudgetEn(merchant);
        if (!(merchant instanceof Entity entity)) {
            return max;
        }
        CompoundTag nbt = entity.getPersistentData();
        if (!nbt.getBoolean(KEY_BUDGET_INIT)) {
            nbt.putBoolean(KEY_BUDGET_INIT, true);
            nbt.putInt(KEY_BUDGET_REMAINING, max);
            return max;
        }
        return Math.max(0, Math.min(max, nbt.getInt(KEY_BUDGET_REMAINING)));
    }

    public static void spendBudgetEn(Merchant merchant, int amountEn) {
        if (amountEn <= 0 || !(merchant instanceof Entity entity)) {
            return;
        }
        int current = getRemainingBudgetEn(merchant);
        entity.getPersistentData().putInt(KEY_BUDGET_REMAINING, Math.max(0, current - amountEn));
    }

    public static void resetBudgetOnRestock(Villager villager) {
        if (villager == null) return;
        CompoundTag nbt = villager.getPersistentData();
        nbt.putBoolean(KEY_BUDGET_INIT, true);
        nbt.putInt(KEY_BUDGET_REMAINING, getMaxBudgetEn(villager));
    }

    public static boolean needsBudgetRestock(Villager villager) {
        if (villager == null) return false;
        CompoundTag nbt = villager.getPersistentData();
        return nbt.getBoolean(KEY_BUDGET_INIT) && nbt.getInt(KEY_BUDGET_REMAINING) < getMaxBudgetEn(villager);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong(TAG_LAST_DAY, lastDecayDay);

        CompoundTag wTag = new CompoundTag();
        for (Map.Entry<String, Integer> entry : worldSold.entrySet()) {
            wTag.putInt(entry.getKey(), entry.getValue());
        }
        tag.put(TAG_WORLD_SOLD, wTag);

        CompoundTag vRoot = new CompoundTag();
        for (Map.Entry<String, Map<String, Integer>> vEntry : villageSold.entrySet()) {
            CompoundTag itemsTag = new CompoundTag();
            for (Map.Entry<String, Integer> iEntry : vEntry.getValue().entrySet()) {
                itemsTag.putInt(iEntry.getKey(), iEntry.getValue());
            }
            vRoot.put(vEntry.getKey(), itemsTag);
        }
        tag.put(TAG_VILLAGE_SOLD, vRoot);
        return tag;
    }

    public static EconomyMarketData load(CompoundTag tag, HolderLookup.Provider registries) {
        EconomyMarketData data = new EconomyMarketData();
        data.lastDecayDay = tag.contains(TAG_LAST_DAY) ? tag.getLong(TAG_LAST_DAY) : -1L;

        if (tag.contains(TAG_WORLD_SOLD, CompoundTag.TAG_COMPOUND)) {
            CompoundTag wTag = tag.getCompound(TAG_WORLD_SOLD);
            for (String key : wTag.getAllKeys()) {
                int val = wTag.getInt(key);
                if (val > 0) {
                    data.worldSold.put(key, val);
                }
            }
        }
        if (tag.contains(TAG_VILLAGE_SOLD, CompoundTag.TAG_COMPOUND)) {
            CompoundTag vRoot = tag.getCompound(TAG_VILLAGE_SOLD);
            for (String vKey : vRoot.getAllKeys()) {
                CompoundTag itemsTag = vRoot.getCompound(vKey);
                Map<String, Integer> map = new HashMap<>();
                for (String itemId : itemsTag.getAllKeys()) {
                    int val = itemsTag.getInt(itemId);
                    if (val > 0) {
                        map.put(itemId, val);
                    }
                }
                if (!map.isEmpty()) {
                    data.villageSold.put(vKey, map);
                }
            }
        }
        return data;
    }
}
