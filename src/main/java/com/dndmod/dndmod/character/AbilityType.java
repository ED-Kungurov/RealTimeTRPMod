package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;

/**
 * Шесть основных характеристик D&D 5e.
 * Порядок (ordinal) используется как индекс в массивах.
 */
public enum AbilityType {

    STRENGTH("str", "Сила"),
    DEXTERITY("dex", "Ловкость"),
    CONSTITUTION("con", "Телосложение"),
    INTELLIGENCE("int", "Интеллект"),
    WISDOM("wis", "Мудрость"),
    CHARISMA("cha", "Харизма");

    public static final int COUNT = 6;

    private final String id;
    private final String displayName;

    AbilityType(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String getId() { return id; }
    public String getDisplayName() {
        return Component.translatable("ability.dndmod." + id).getString();
    }
    public Component getDisplayComponent() {
        return Component.translatable("ability.dndmod." + id);
    }
    public String getShortName() {
        return Component.translatable("ability.dndmod." + id + ".short").getString();
    }
    public Component getShortComponent() {
        return Component.translatable("ability.dndmod." + id + ".short");
    }

    /**
     * Вычисляет модификатор D&D: (score - 10) / 2 (округление вниз).
     */
    public static int modifier(int score) {
        return Math.floorDiv(score - 10, 2);
    }

    /**
     * Форматирует модификатор для отображения: "+2", "0", "-1".
     */
    public static String formatModifier(int score) {
        int mod = modifier(score);
        return mod >= 0 ? "+" + mod : String.valueOf(mod);
    }

    public static AbilityType fromId(String id) {
        for (AbilityType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }
}
