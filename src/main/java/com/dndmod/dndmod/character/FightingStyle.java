package com.dndmod.dndmod.character;

public enum FightingStyle {
    NONE("none", "Нет", false),
    DUELIST("duelist", "Дуэлянт", true),
    PROTECTION("protection", "Защита", true),
    DEFENSE("defense", "Оборона", true),
    GREAT_WEAPON_FIGHTING("great_weapon_fighting", "Сражение большим оружием", true),
    TWO_WEAPON_FIGHTING("two_weapon_fighting", "Сражение двумя оружиями", true),
    ARCHERY("archery", "Стрельба", true);

    private final String id;
    private final String displayName;
    private final boolean active;

    FightingStyle(String id, String displayName, boolean active) {
        this.id = id;
        this.displayName = displayName;
        this.active = active;
    }

    public String getId() { return id; }
    public String getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("fighting_style.dndmod." + id).getString();
    }
    public boolean isActive() { return active; }

    public static FightingStyle fromId(String id) {
        if (id == null) return NONE;
        for (FightingStyle style : values()) {
            if (style.id.equals(id)) {
                return style;
            }
        }
        return NONE;
    }

    public static java.util.List<FightingStyle> getAvailableStyles(CharacterClass cls) {
        java.util.List<FightingStyle> list = new java.util.ArrayList<>();
        if (cls == CharacterClass.WARRIOR) {
            list.add(DUELIST);
            list.add(PROTECTION);
            list.add(DEFENSE);
            list.add(GREAT_WEAPON_FIGHTING);
            list.add(TWO_WEAPON_FIGHTING);
            list.add(ARCHERY);
        } else if (cls == CharacterClass.PALADIN) {
            list.add(DUELIST);
            list.add(PROTECTION);
            list.add(DEFENSE);
            list.add(GREAT_WEAPON_FIGHTING);
        } else if (cls == CharacterClass.RANGER) {
            list.add(DUELIST);
            list.add(DEFENSE);
            list.add(TWO_WEAPON_FIGHTING);
            list.add(ARCHERY);
        }
        return list;
    }
}
