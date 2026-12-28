package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.spell.custom.script.ScriptFormulaEvaluator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.Map;

/**
 * Независимые пользовательские пулы зарядов и перезарядки для созданных способностей.
 * Хранятся в PlayerPersisted ("DndCustomPools") и интегрированы с коротким/долгим отдыхом и /dnd recreate.
 */
public final class CustomAbilityResourceManager {

    public static final String NBT_ROOT = "DndCustomPools";

    private CustomAbilityResourceManager() {}

    public static String resolvePoolKey(String abilityId, SpellDefinition.CustomResourcePoolSpec spec) {
        if (spec != null && spec.poolId != null && !spec.poolId.isBlank()) {
            return "pool:" + sanitizeKey(spec.poolId);
        }
        return "ability:" + sanitizeKey(abilityId != null ? abilityId : "unknown");
    }

    private static String sanitizeKey(String raw) {
        String s = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        return s.isEmpty() ? "default" : s;
    }

    private static CompoundTag getRoot(ServerPlayer player, boolean create) {
        CompoundTag persisted = HotbarLayoutManager.getPersistedData(player);
        if (!persisted.contains(NBT_ROOT, Tag.TAG_COMPOUND)) {
            if (!create) return null;
            CompoundTag created = new CompoundTag();
            persisted.put(NBT_ROOT, created);
            return created;
        }
        return persisted.getCompound(NBT_ROOT);
    }

    public static int computeMaxCharges(CharacterData data, DataDrivenSpell spell,
                                        SpellDefinition.CustomResourcePoolSpec spec) {
        if (spec == null) return 1;
        return Math.max(1, ScriptFormulaEvaluator.evalInt(
                spec.maxExpr,
                data,
                spell.resolveCastingAbility(data),
                spell.getLevel(),
                spell.getLevel(),
                Map.of(),
                1
        ));
    }

    public static boolean canSpendAll(ServerPlayer player, CharacterData data, DataDrivenSpell spell) {
        var pools = spell.getDefinition().customPools;
        if (pools == null || pools.isEmpty() || player.isCreative()) {
            return true;
        }
        CompoundTag root = getRoot(player, true);
        long nowTick = player.level().getGameTime();
        long currentDay = player.level().getDayTime() / 24000L;

        for (SpellDefinition.CustomResourcePoolSpec spec : pools) {
            if (spec == null) continue;
            String key = resolvePoolKey(spell.getId(), spec);
            CompoundTag entry = root.contains(key, Tag.TAG_COMPOUND) ? root.getCompound(key) : new CompoundTag();
            String recharge = spec.recharge != null ? spec.recharge.toUpperCase(Locale.ROOT) : "LONG_REST";
            int spent = entry.getInt("spent");

            if ("PER_DAY".equals(recharge)) {
                long lastDay = entry.contains("lastDay") ? entry.getLong("lastDay") : currentDay;
                if (currentDay != lastDay) {
                    spent = 0;
                    entry.putInt("spent", 0);
                    entry.putLong("lastDay", currentDay);
                    root.put(key, entry);
                }
            }

            if ("COOLDOWN_SEC".equals(recharge)) {
                long readyAt = entry.getLong("readyAtTick");
                if (nowTick < readyAt) {
                    long remainSec = Math.max(1L, (readyAt - nowTick + 19L) / 20L);
                    player.displayClientMessage(Component.translatable("message.dndmod.custom_pool_cooldown", remainSec), true);
                    return false;
                }
            }

            int max = computeMaxCharges(data, spell, spec);
            int cost = Math.max(1, spec.cost);
            if (!"COOLDOWN_SEC".equals(recharge) && max - spent < cost) {
                player.displayClientMessage(Component.translatable("message.dndmod.custom_pool_empty", spell.getName()), true);
                return false;
            }
        }
        return true;
    }

    public static void spendAll(ServerPlayer player, CharacterData data, DataDrivenSpell spell) {
        var pools = spell.getDefinition().customPools;
        if (pools == null || pools.isEmpty() || player.isCreative()) {
            return;
        }
        CompoundTag root = getRoot(player, true);
        long nowTick = player.level().getGameTime();
        long currentDay = player.level().getDayTime() / 24000L;

        for (SpellDefinition.CustomResourcePoolSpec spec : pools) {
            if (spec == null) continue;
            String key = resolvePoolKey(spell.getId(), spec);
            CompoundTag entry = root.contains(key, Tag.TAG_COMPOUND) ? root.getCompound(key) : new CompoundTag();
            String recharge = spec.recharge != null ? spec.recharge.toUpperCase(Locale.ROOT) : "LONG_REST";
            int max = computeMaxCharges(data, spell, spec);
            int cost = Math.max(1, spec.cost);

            if ("PER_DAY".equals(recharge)) {
                long lastDay = entry.contains("lastDay") ? entry.getLong("lastDay") : currentDay;
                if (currentDay != lastDay) {
                    entry.putInt("spent", 0);
                }
                entry.putLong("lastDay", currentDay);
            }

            entry.putString("recharge", recharge);
            if ("COOLDOWN_SEC".equals(recharge)) {
                long cdTicks = Math.max(1L, spec.cooldownSeconds) * 20L;
                entry.putLong("readyAtTick", nowTick + cdTicks);
                CombatLogManager.logAndSync(
                        spell.getName() + ": перезарядка " + Math.max(1, spec.cooldownSeconds) + " сек.",
                        player
                );
            } else {
                int newSpent = Math.min(max, entry.getInt("spent") + cost);
                entry.putInt("spent", newSpent);
                CombatLogManager.logAndSync(
                        spell.getName() + ": заряды " + (max - newSpent) + "/" + max,
                        player
                );
            }
            root.put(key, entry);
        }
    }

    public static boolean restorePool(ServerPlayer player, String poolKeyOrId, int amount) {
        if (player == null || amount <= 0) return false;
        CompoundTag root = getRoot(player, false);
        if (root == null) return false;
        String clean = sanitizeKey(poolKeyOrId != null ? poolKeyOrId : "");
        boolean restoredAny = false;
        for (String key : root.getAllKeys()) {
            if (key.equals("pool:" + clean) || key.equals("ability:" + clean) || key.equals(poolKeyOrId)) {
                CompoundTag entry = root.getCompound(key);
                int prevSpent = entry.getInt("spent");
                long prevReady = entry.getLong("readyAtTick");
                int newSpent = Math.max(0, prevSpent - amount);
                if (newSpent != prevSpent || prevReady != 0L) {
                    entry.putInt("spent", newSpent);
                    entry.putLong("readyAtTick", 0L);
                    root.put(key, entry);
                    restoredAny = true;
                }
            }
        }
        return restoredAny;
    }

    public static void onShortRest(ServerPlayer player) {
        CompoundTag root = getRoot(player, false);
        if (root == null) return;
        for (String key : root.getAllKeys()) {
            CompoundTag entry = root.getCompound(key);
            if ("SHORT_REST".equalsIgnoreCase(entry.getString("recharge"))) {
                entry.putInt("spent", 0);
                root.put(key, entry);
            }
        }
    }

    public static void onLongRest(ServerPlayer player) {
        CompoundTag root = getRoot(player, false);
        if (root == null) return;
        for (String key : root.getAllKeys()) {
            CompoundTag entry = root.getCompound(key);
            String r = entry.getString("recharge").toUpperCase(Locale.ROOT);
            if (r.isEmpty() || "SHORT_REST".equals(r) || "LONG_REST".equals(r) || "PER_DAY".equals(r)) {
                entry.putInt("spent", 0);
                entry.putLong("readyAtTick", 0L);
                root.put(key, entry);
            }
        }
    }

    public static void clearAll(ServerPlayer player) {
        if (player == null) return;
        HotbarLayoutManager.getPersistedData(player).remove(NBT_ROOT);
    }
}
