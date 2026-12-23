package com.dndmod.dndmod.character;

import net.minecraft.world.entity.player.Player;

/**
 * Универсальный менеджер временных HP (Temporary Hit Points) для игроков.
 * Реализует правила D&D 5e: временные HP не складываются (выбирается наибольшее значение).
 */
public class TempHpManager {

    /**
     * Возвращает текущее количество временных HP игрока.
     */
    public static float getTempHp(Player player) {
        return player.getAbsorptionAmount();
    }

    /**
     * Устанавливает точное значение временных HP.
     */
    public static void setTempHp(Player player, float amount) {
        player.setAbsorptionAmount(Math.max(0.0f, amount));
    }

    /**
     * Добавляет временные HP по правилам D&D 5e (не суммируются, выбирается максимальное).
     */
    public static void addTempHp(Player player, float amount) {
        float current = player.getAbsorptionAmount();
        if (amount > current) {
            player.setAbsorptionAmount(amount);
        }
    }

    /**
     * Удаляет все временные HP.
     */
    public static void clearTempHp(Player player) {
        player.setAbsorptionAmount(0.0f);
    }
}
