package com.dndmod.dndmod.weapon;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * ФИКС БАГА: Свойства оружия (Properties) в тултипе всегда отображались на русском языке
 * («Двуручное, Тяжёлое») даже при выбранном английском языке клиента.
 * ПРИЧИНА СБОЯ: WeaponTrait хранил захардкоженные русские строки вместо существующих
 * ключей локализации weapon_trait.dndmod.* и weapon_trait_desc.dndmod.*.
 */
public enum WeaponTrait {
    TWO_HANDED("two_handed"),
    LIGHT("light"),
    VERSATILE("versatile"),
    FINESSE("finesse"),
    HEAVY("heavy"),
    THROWN("thrown"),
    REACH("reach"),
    LOADING("loading"),
    SILVERED("silvered");

    private final String id;

    WeaponTrait(String id) {
        this.id = id;
    }

    public String getTranslationKey() {
        return "weapon_trait.dndmod." + this.id;
    }

    public String getDescriptionKey() {
        return "weapon_trait_desc.dndmod." + this.id;
    }

    public MutableComponent getDisplayNameComponent() {
        return Component.translatable(getTranslationKey());
    }

    public MutableComponent getDescriptionComponent() {
        return Component.translatable(getDescriptionKey());
    }

    public String getDisplayName() {
        return getDisplayNameComponent().getString();
    }

    public String getDescription() {
        return getDescriptionComponent().getString();
    }
}
