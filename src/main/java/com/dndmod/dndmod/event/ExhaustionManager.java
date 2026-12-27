package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.util.NbtKeys;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Управляет степенями истощения персонажа:
 * - бессонная ночь (не спал и не проходил долгий отдых за ночь) -> +1 истощение;
 * - падение голода до <= 4 -> +1 истощение (однократно до восстановления выше 4);
 * - долгий отдых: если голод после вычета опустился до <= 4, новое истощение не добавляется,
 *   но и существующее истощение не снимается.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class ExhaustionManager {
    public static final int MAX_EXHAUSTION = 6;
    public static final int HUNGER_EXHAUSTION_THRESHOLD = 4;

    public static final String KEY_LAST_RESTED_DAY = "DndLastRestedDay";
    public static final String KEY_LAST_SLEEPLESS_PENALTY_DAY = "DndLastSleeplessPenaltyDay";
    public static final String KEY_SAW_NIGHT_ON_DAY = "DndSawNightOnDay";
    public static final String KEY_HUNGER_EXHAUSTION_ACTIVE = "DndHungerExhaustionActive";

    private static final long TICKS_PER_DAY = 24000L;
    private static final long NIGHT_START_TICK = 13000L;
    private static final long MORNING_END_TICK = 12000L;

    private ExhaustionManager() {}

    /**
     * Добавляет (или вычитает) степени истощения с клампом 0..MAX_EXHAUSTION и синхронизацией клиенту.
     *
     * @return итоговая степень истощения.
     */
    public static int addExhaustion(ServerPlayer player, int delta) {
        int current = player.getPersistentData().getInt(NbtKeys.EXHAUSTION_LEVEL);
        int next = Mth.clamp(current + delta, 0, MAX_EXHAUSTION);
        DamageRelations.setStatusTick(player, NbtKeys.EXHAUSTION_LEVEL, next);
        return next;
    }

    /**
     * Полностью сбрасывает трекеры бессонных ночей и голодного истощения (при создании/сбросе персонажа).
     */
    public static void resetTracking(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        root.remove(KEY_LAST_RESTED_DAY);
        root.remove(KEY_LAST_SLEEPLESS_PENALTY_DAY);
        root.remove(KEY_SAW_NIGHT_ON_DAY);
        root.remove(KEY_HUNGER_EXHAUSTION_ACTIVE);
        DamageRelations.setStatusTick(player, NbtKeys.EXHAUSTION_LEVEL, 0);
    }

    /**
     * Обработка долгого отдыха:
     * - якорит трекер сна на текущую ночь/день (чтобы ночной долгий отдых не дал штраф утром);
     * - при голоде <= 4 помечает голодное истощение активным (без начисления +1) и не снимает текущее истощение;
     * - при голоде > 4 сбрасывает флаг голодного истощения и снимает 1 степень истощения (если она > 0).
     */
    public static void onLongRest(ServerPlayer player, int foodLevelAfterRest) {
        CompoundTag root = player.getPersistentData();
        ServerLevel overworld = player.server.getLevel(Level.OVERWORLD);
        if (overworld != null) {
            long dayTime = overworld.getDayTime();
            long currentDay = dayTime / TICKS_PER_DAY;
            long timeOfDay = Math.floorMod(dayTime, TICKS_PER_DAY);
            // Если долгий отдых завершён ночью, засчитываем отдых за утро следующего дня,
            // чтобы оставшаяся часть той же ночи не вызвала штраф за бессонную ночь.
            long anchorDay = (timeOfDay >= NIGHT_START_TICK) ? (currentDay + 1) : currentDay;
            root.putLong(KEY_LAST_RESTED_DAY, anchorDay);
            root.putLong(KEY_LAST_SLEEPLESS_PENALTY_DAY, anchorDay);
            root.remove(KEY_SAW_NIGHT_ON_DAY);
        }

        int currentExhaustion = root.getInt(NbtKeys.EXHAUSTION_LEVEL);
        if (foodLevelAfterRest <= HUNGER_EXHAUSTION_THRESHOLD) {
            root.putBoolean(KEY_HUNGER_EXHAUSTION_ACTIVE, true);
            if (currentExhaustion > 0) {
                CombatLogManager.logAndSync(
                        "[Истощение] Долгий отдых при голоде ≤ 4: истощение не снято (текущая степень: "
                                + currentExhaustion + ").",
                        player);
            }
        } else {
            root.putBoolean(KEY_HUNGER_EXHAUSTION_ACTIVE, false);
            if (currentExhaustion > 0) {
                int updated = addExhaustion(player, -1);
                CombatLogManager.logAndSync(
                        "[Истощение] Долгий отдых снял 1 степень истощения (текущая степень: "
                                + updated + ").",
                        player);
            }
        }
    }

    @SubscribeEvent
    public static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        if (!serverLevel.dimension().equals(Level.OVERWORLD)) return;

        long newDay = event.getNewTime() / TICKS_PER_DAY;
        for (ServerPlayer player : serverLevel.players()) {
            if (!player.isSleeping()) continue;
            CompoundTag root = player.getPersistentData();
            root.putLong(KEY_LAST_RESTED_DAY, newDay);
            root.putLong(KEY_LAST_SLEEPLESS_PENALTY_DAY, newDay);
            root.remove(KEY_SAW_NIGHT_ON_DAY);
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return;

        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) return;

        tickSleeplessNight(player);
        tickHungerExhaustion(player);
    }

    private static void tickSleeplessNight(ServerPlayer player) {
        ServerLevel overworld = player.server.getLevel(Level.OVERWORLD);
        if (overworld == null) return;

        CompoundTag root = player.getPersistentData();
        long dayTime = overworld.getDayTime();
        long currentDay = dayTime / TICKS_PER_DAY;
        long timeOfDay = Math.floorMod(dayTime, TICKS_PER_DAY);

        // Первичное якорение для новых персонажей или при входе в старый мир.
        if (!root.contains(KEY_LAST_RESTED_DAY) || !root.contains(KEY_LAST_SLEEPLESS_PENALTY_DAY)) {
            root.putLong(KEY_LAST_RESTED_DAY, currentDay);
            root.putLong(KEY_LAST_SLEEPLESS_PENALTY_DAY, currentDay);
            root.remove(KEY_SAW_NIGHT_ON_DAY);
            return;
        }

        long lastRestedDay = root.getLong(KEY_LAST_RESTED_DAY);
        long lastPenaltyDay = root.getLong(KEY_LAST_SLEEPLESS_PENALTY_DAY);

        // Переякорение при откате времени командой (/time set 0).
        // Допуск +1 учитывает ночной долгий отдых, заякоренный на currentDay + 1.
        if (currentDay + 1 < lastRestedDay || currentDay + 1 < lastPenaltyDay) {
            root.putLong(KEY_LAST_RESTED_DAY, currentDay);
            root.putLong(KEY_LAST_SLEEPLESS_PENALTY_DAY, currentDay);
            root.remove(KEY_SAW_NIGHT_ON_DAY);
            return;
        }

        if (timeOfDay >= NIGHT_START_TICK && !player.isSleeping()) {
            root.putLong(KEY_SAW_NIGHT_ON_DAY, currentDay);
            return;
        }

        if (timeOfDay < MORNING_END_TICK && currentDay > lastRestedDay && currentDay > lastPenaltyDay) {
            long sawNightDay = root.contains(KEY_SAW_NIGHT_ON_DAY) ? root.getLong(KEY_SAW_NIGHT_ON_DAY) : -1L;
            root.putLong(KEY_LAST_SLEEPLESS_PENALTY_DAY, currentDay);
            root.remove(KEY_SAW_NIGHT_ON_DAY);

            // Штраф выдаётся только если игрок реально бодрствовал ночью (а не при пропуске времени командой).
            if (sawNightDay >= 0L && currentDay > sawNightDay) {
                int updated = addExhaustion(player, 1);
                CombatLogManager.logAndSync(
                        "[Истощение] Бессонная ночь: получена 1 степень истощения! (текущая степень: "
                                + updated + ").",
                        player);
            }
        }
    }

    private static void tickHungerExhaustion(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        int foodLevel = player.getFoodData().getFoodLevel();
        boolean active = root.getBoolean(KEY_HUNGER_EXHAUSTION_ACTIVE);

        if (foodLevel <= HUNGER_EXHAUSTION_THRESHOLD) {
            if (!active) {
                root.putBoolean(KEY_HUNGER_EXHAUSTION_ACTIVE, true);
                int updated = addExhaustion(player, 1);
                CombatLogManager.logAndSync(
                        "[Истощение] Сильный голод (≤ 4): получена 1 степень истощения! (текущая степень: "
                                + updated + ").",
                        player);
            }
        } else if (active) {
            root.putBoolean(KEY_HUNGER_EXHAUSTION_ACTIVE, false);
        }
    }
}
