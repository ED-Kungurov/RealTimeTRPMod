package com.dndmod.dndmod.weapon;

/**
 * Общее описание визуального отображения 3D-кубов (слоты HUD, роли кубов, исход броска).
 * Используется и на сервере (при отправке SyncDiceRollPacket), и на клиенте (в рендерере/логах).
 */
public final class DiceRollVisual {
    public static final int SLOT_HUD_PRIMARY = 0;       // Верхний левый угол (атаки, проверки, взлом, удача)
    public static final int SLOT_HUD_SAVING_THROW = 1;  // Нижний правый угол (спасброски)
    public static final int SLOT_INTERFACE_OVERLAY = 2; // По центру над/внутри открытого интерфейса (зельеварка, наковальня, стол чар, опознание)

    public static final int ROLE_PRIMARY = 0;           // Основной выбранный куб
    public static final int ROLE_DISCARDED = 1;         // Отброшенный куб преимущества/помехи (затемнённый)
    public static final int ROLE_BONUS = 2;             // Дополнительный куб (Благословение d4, Вдохновение, Удача Темнейшего d10, d6 и т.п.)

    public static final int OUTCOME_NEUTRAL = 0;
    public static final int OUTCOME_SUCCESS = 1;
    public static final int OUTCOME_FAIL = 2;
    public static final int OUTCOME_CRIT_SUCCESS = 3;
    public static final int OUTCOME_CRIT_FAIL = 4;

    private DiceRollVisual() {
    }

    public record DieEntry(int sides, int value, int role) {
    }
}
