package com.dndmod.dndmod.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import java.util.Locale;

public enum MagicSchool {
    EVOCATION("Воплощение"),
    CONJURATION("Вызов"),
    ILLUSION("Иллюзия"),
    NECROMANCY("Некромантия"),
    ABJURATION("Ограждение"),
    ENCHANTMENT("Очарование"),
    TRANSMUTATION("Преобразование"),
    DIVINATION("Прорицание");

    private final String displayNameRu;

    MagicSchool(String displayNameRu) {
        this.displayNameRu = displayNameRu;
    }

    public String getId() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String getDisplayName() {
        return Component.translatable("magic_school.dndmod." + getId()).getString();
    }

    public MutableComponent getDisplayComponent() {
        return Component.translatable("magic_school.dndmod." + getId());
    }

    public String getDisplayNameRu() {
        return getDisplayName();
    }
}
