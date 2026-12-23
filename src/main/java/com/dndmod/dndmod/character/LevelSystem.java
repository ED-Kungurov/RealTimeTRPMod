package com.dndmod.dndmod.character;

/**
 * Система уровней D&D.
 * 10 уровней с кумулятивным XP (опыт не сбрасывается при повышении).
 * Повышение уровня — ручное (игрок нажимает кнопку).
 */
public class LevelSystem {

    /** Максимальный уровень */
    public static final int MAX_LEVEL = 10;

    /** Порог XP для каждого уровня (индекс = уровень - 1) */
    private static final int[] XP_THRESHOLDS = {
            0,      // Уровень 1
            300,    // Уровень 2
            900,    // Уровень 3
            2700,   // Уровень 4
            6500,   // Уровень 5
            14000,  // Уровень 6
            23000,  // Уровень 7
            34000,  // Уровень 8
            48000,  // Уровень 9
            64000   // Уровень 10
    };

    /** XP, необходимый для данного уровня */
    public static int getXpForLevel(int level) {
        int idx = Math.max(0, Math.min(level - 1, MAX_LEVEL - 1));
        return XP_THRESHOLDS[idx];
    }

    /** XP, необходимый для следующего уровня. Для макс. уровня — возвращает порог текущего. */
    public static int getXpForNextLevel(int currentLevel) {
        if (currentLevel >= MAX_LEVEL) return XP_THRESHOLDS[MAX_LEVEL - 1];
        return XP_THRESHOLDS[currentLevel]; // currentLevel — это индекс следующего (т.к. уровень 1-индексирован)
    }

    /** Может ли игрок повысить уровень (есть ли достаточно XP для следующего) */
    public static boolean canLevelUp(int currentLevel, int currentXp) {
        if (currentLevel >= MAX_LEVEL) return false;
        return currentXp >= XP_THRESHOLDS[currentLevel]; // следующий уровень = currentLevel+1, порог по индексу currentLevel
    }

    /** Максимальный уровень, доступный при данном XP (для валидации) */
    public static int getMaxLevelForXp(int xp) {
        int level = 1;
        for (int i = 1; i < MAX_LEVEL; i++) {
            if (xp >= XP_THRESHOLDS[i]) level = i + 1;
        }
        return level;
    }

    /** Прогресс до следующего уровня (0.0 - 1.0). Для максимального уровня возвращает 1.0 */
    public static float getProgress(int currentLevel, int currentXp) {
        if (currentLevel >= MAX_LEVEL) return 1.0f;
        int currentThreshold = XP_THRESHOLDS[currentLevel - 1];
        int nextThreshold    = XP_THRESHOLDS[currentLevel];
        int range = nextThreshold - currentThreshold;
        if (range <= 0) return 1.0f;
        return Math.min(1.0f, (float)(currentXp - currentThreshold) / range);
    }
}
