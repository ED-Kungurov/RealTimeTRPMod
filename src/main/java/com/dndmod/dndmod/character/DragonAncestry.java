package com.dndmod.dndmod.character;

import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.network.chat.Component;

public enum DragonAncestry {
    NONE("none", "Нет", null),
    WHITE("white", "Белый", DamageType.COLD),
    BRONZE("bronze", "Бронзовый", DamageType.LIGHTNING),
    GREEN("green", "Зеленый", DamageType.POISON),
    GOLD("gold", "Золотой", DamageType.FIRE),
    RED("red", "Красный", DamageType.FIRE),
    BRASS("brass", "Латунный", DamageType.FIRE),
    COPPER("copper", "Медный", DamageType.ACID),
    SILVER("silver", "Серебряный", DamageType.COLD),
    BLUE("blue", "Синий", DamageType.LIGHTNING),
    BLACK("black", "Чёрный", DamageType.ACID);

    private final String id;
    private final String displayName;
    private final DamageType damageType;

    DragonAncestry(String id, String displayName, DamageType damageType) {
        this.id = id;
        this.displayName = displayName;
        this.damageType = damageType;
    }

    public String getId() { return id; }
    public String getDisplayName() {
        return Component.translatable("dragon_ancestry.dndmod." + id).getString();
    }
    public Component getDisplayComponent() {
        return Component.translatable("dragon_ancestry.dndmod." + id);
    }
    public String getDisplayName(boolean isRu) {
        return getDisplayName();
    }
    public DamageType getDamageType() { return damageType; }

    public org.joml.Vector3f getParticleColor() {
        return switch (this) {
            case WHITE -> new org.joml.Vector3f(0.95f, 0.95f, 1.0f);
            case BRONZE -> new org.joml.Vector3f(0.8f, 0.5f, 0.2f);
            case GREEN -> new org.joml.Vector3f(0.1f, 0.8f, 0.1f);
            case GOLD -> new org.joml.Vector3f(1.0f, 0.84f, 0.0f);
            case RED -> new org.joml.Vector3f(0.9f, 0.1f, 0.1f);
            case BRASS -> new org.joml.Vector3f(0.85f, 0.65f, 0.25f);
            case COPPER -> new org.joml.Vector3f(0.85f, 0.45f, 0.25f);
            case SILVER -> new org.joml.Vector3f(0.8f, 0.85f, 0.9f);
            case BLUE -> new org.joml.Vector3f(0.1f, 0.3f, 0.9f);
            case BLACK -> new org.joml.Vector3f(0.15f, 0.15f, 0.15f);
            case NONE -> new org.joml.Vector3f(0.7f, 0.7f, 0.7f);
        };
    }

    public static DragonAncestry fromId(String id) {
        if (id == null) return NONE;
        for (DragonAncestry a : values()) {
            if (a.id.equals(id)) {
                return a;
            }
        }
        return NONE;
    }
}
