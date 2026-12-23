package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;

public enum Skill {
    // Сила
    STRENGTH_SAVE("saving_throw_strength", "Спасбросок Силы", "Strength Saving Throw", AbilityType.STRENGTH, true),
    ATHLETICS("athletics", "Атлетика", "Athletics", AbilityType.STRENGTH, false),

    // Ловкость
    DEXTERITY_SAVE("saving_throw_dexterity", "Спасбросок Ловкости", "Dexterity Saving Throw", AbilityType.DEXTERITY, true),
    ACROBATICS("acrobatics", "Акробатика", "Acrobatics", AbilityType.DEXTERITY, false),
    SLEIGHT_OF_HAND("sleight_of_hand", "Ловкость рук", "Sleight of Hand", AbilityType.DEXTERITY, false),
    STEALTH("stealth", "Скрытность", "Stealth", AbilityType.DEXTERITY, false),

    // Телосложение
    CONSTITUTION_SAVE("saving_throw_constitution", "Спасбросок Телосложения", "Constitution Saving Throw", AbilityType.CONSTITUTION, true),

    // Интеллект
    INTELLIGENCE_SAVE("saving_throw_intelligence", "Спасбросок Интеллекта", "Intelligence Saving Throw", AbilityType.INTELLIGENCE, true),
    HISTORY("history", "История", "History", AbilityType.INTELLIGENCE, false),
    ARCANA("arcana", "Магия", "Arcana", AbilityType.INTELLIGENCE, false),
    NATURE("nature", "Природа", "Nature", AbilityType.INTELLIGENCE, false),
    INVESTIGATION("investigation", "Анализ", "Investigation", AbilityType.INTELLIGENCE, false),
    RELIGION("religion", "Религия", "Religion", AbilityType.INTELLIGENCE, false),

    // Мудрость
    WISDOM_SAVE("saving_throw_wisdom", "Спасбросок Мудрости", "Wisdom Saving Throw", AbilityType.WISDOM, true),
    PERCEPTION("perception", "Восприятие", "Perception", AbilityType.WISDOM, false),
    SURVIVAL("survival", "Выживание", "Survival", AbilityType.WISDOM, false),
    MEDICINE("medicine", "Медицина", "Medicine", AbilityType.WISDOM, false),
    INSIGHT("insight", "Проницательность", "Insight", AbilityType.WISDOM, false),
    ANIMAL_HANDLING("animal_handling", "Уход за животными", "Animal Handling", AbilityType.WISDOM, false),

    // Харизма
    CHARISMA_SAVE("saving_throw_charisma", "Спасбросок Харизмы", "Charisma Saving Throw", AbilityType.CHARISMA, true),
    PERFORMANCE("performance", "Выступление", "Performance", AbilityType.CHARISMA, false),
    INTIMIDATION("intimidation", "Запугивание", "Intimidation", AbilityType.CHARISMA, false),
    DECEPTION("deception", "Обман", "Deception", AbilityType.CHARISMA, false),
    PERSUASION("persuasion", "Убеждение", "Persuasion", AbilityType.CHARISMA, false);

    private final String id;
    private final String displayName;
    private final String englishName;
    private final AbilityType abilityType;
    private final boolean isSavingThrow;

    Skill(String id, String displayName, String englishName, AbilityType abilityType, boolean isSavingThrow) {
        this.id = id;
        this.displayName = displayName;
        this.englishName = englishName;
        this.abilityType = abilityType;
        this.isSavingThrow = isSavingThrow;
    }

    public String getId() { return id; }
    public String getDisplayName() {
        return Component.translatable("skill.dndmod." + id).getString();
    }
    public Component getDisplayComponent() {
        return Component.translatable("skill.dndmod." + id);
    }
    public String getEnglishName() { return englishName; }
    public AbilityType getAbilityType() { return abilityType; }
    public boolean isSavingThrow() { return isSavingThrow; }

    public static Skill fromId(String id) {
        for (Skill s : values()) {
            if (s.id.equals(id)) return s;
        }
        return null;
    }
}
