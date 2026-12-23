package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;

/**
 * Перечисление всех доступных рас персонажа D&D.
 * В будущем каждая раса получит пассивные способности и бонусы к характеристикам.
 */
public enum CharacterRace {

    HUMAN("human", "Человек", "Универсальная и амбициозная раса, распространённая по всему миру."),
    GNOME("gnome", "Гном", "Маленький, но любопытный народ с природной магической жилкой."),
    DWARF("dwarf", "Дварф", "Крепкий и выносливый горный народ, мастера кузнечного дела."),
    DRAGONBORN("dragonborn", "Драконорождённый", "Гуманоиды с драконьей кровью, наделённые дыханием предков."),
    HALF_ORC("half_orc", "Полуорк", "Потомки орков и людей, сочетающие силу и интеллект."),
    HALFLING("halfling", "Полурослик", "Маленький жизнерадостный народ, известный своей удачей."),
    HALF_ELF("half_elf", "Полуэльф", "Потомки людей и эльфов, вобравшие черты обеих рас."),
    TIEFLING("tiefling", "Тифлинг", "Отмеченные инфернальным наследием, с рогами и хвостом."),
    ELF("elf", "Эльф", "Древний народ, наделённый грацией, мудростью и долголетием.");

    private final String id;
    private final String displayName;
    private final String description;

    CharacterRace(String id, String displayName, String description) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return Component.translatable("race.dndmod." + id).getString();
    }

    public String getDescription() {
        return Component.translatable("race_desc.dndmod." + id).getString();
    }

    public Component getDisplayComponent() {
        return Component.translatable("race.dndmod." + id);
    }

    public static CharacterRace fromId(String id) {
        for (CharacterRace r : values()) {
            if (r.id.equals(id)) return r;
        }
        return HUMAN;
    }
}
