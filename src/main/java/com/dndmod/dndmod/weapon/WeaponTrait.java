package com.dndmod.dndmod.weapon;

public enum WeaponTrait {
    TWO_HANDED("Двуручное", "Оружие может наносить урон только если в левой руке ничего нет."),
    LIGHT("Лёгкое", "Оружием можно пользоваться, если в левой руке находится другой предмет."),
    VERSATILE("Полуторное", "Использует альтернативный урон, если вторая рука занята."),
    FINESSE("Фехтовальное", "Вместо модификатора Силы используется модификатор Ловкости."),
    HEAVY("Тяжёлое", "Гномы и полурослики получают помеху при использовании.");

    private final String displayName;
    private final String description;

    WeaponTrait(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
