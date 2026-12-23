package com.dndmod.dndmod.item;

public enum ArmorType {
    NONE("none", "Без доспехов"),
    LIGHT("light", "Легкий доспех"),
    MEDIUM("medium", "Средний доспех"),
    HEAVY("heavy", "Тяжелый доспех"),
    SHIELD("shield", "Щит");

    private final String id;
    private final String displayName;

    ArmorType(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String getId() { return id; }
    public String getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("armor_type.dndmod." + id).getString();
    }
}
