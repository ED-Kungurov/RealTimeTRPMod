package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;
import java.util.Set;

/**
 * Перечисление всех доступных классов персонажа D&D.
 * Хранит структуру данных класса: спасброски, доступные навыки и количество выбираемых навыков.
 */
public enum CharacterClass {

    WARRIOR("warrior", "Воин", "Мастер боя, владеющий любым оружием и доспехами.",
            Set.of(Skill.STRENGTH_SAVE, Skill.CONSTITUTION_SAVE),
            Set.of(Skill.ACROBATICS, Skill.ATHLETICS, Skill.PERCEPTION, Skill.SURVIVAL, Skill.INTIMIDATION, Skill.HISTORY, Skill.INSIGHT, Skill.ANIMAL_HANDLING),
            2),

    BARBARIAN("barbarian", "Варвар", "Первобытный воин, черпающий силу из ярости.",
            Set.of(Skill.STRENGTH_SAVE, Skill.CONSTITUTION_SAVE),
            Set.of(Skill.ATHLETICS, Skill.PERCEPTION, Skill.SURVIVAL, Skill.INTIMIDATION, Skill.NATURE, Skill.ANIMAL_HANDLING),
            2),

    RANGER("ranger", "Следопыт", "Охотник и исследователь дикой природы.",
            Set.of(Skill.STRENGTH_SAVE, Skill.DEXTERITY_SAVE),
            Set.of(Skill.ATHLETICS, Skill.PERCEPTION, Skill.SURVIVAL, Skill.NATURE, Skill.INSIGHT, Skill.INVESTIGATION, Skill.STEALTH, Skill.ANIMAL_HANDLING),
            3),

    PALADIN("paladin", "Паладин", "Священный воин, наделённый божественной силой.",
            Set.of(Skill.WISDOM_SAVE, Skill.CHARISMA_SAVE),
            Set.of(Skill.ATHLETICS, Skill.INTIMIDATION, Skill.MEDICINE, Skill.INSIGHT, Skill.RELIGION, Skill.PERSUASION),
            2),

    ROGUE("rogue", "Плут", "Ловкий мастер скрытности и хитрости.",
            Set.of(Skill.DEXTERITY_SAVE, Skill.INTELLIGENCE_SAVE),
            Set.of(Skill.ACROBATICS, Skill.ATHLETICS, Skill.PERCEPTION, Skill.PERFORMANCE, Skill.INTIMIDATION, Skill.SLEIGHT_OF_HAND, Skill.DECEPTION, Skill.INSIGHT, Skill.INVESTIGATION, Skill.STEALTH, Skill.PERSUASION),
            4),

    SORCERER("sorcerer", "Чародей", "Маг, черпающий силу из врождённого дара.",
            Set.of(Skill.CONSTITUTION_SAVE, Skill.CHARISMA_SAVE),
            Set.of(Skill.INTIMIDATION, Skill.ARCANA, Skill.DECEPTION, Skill.INSIGHT, Skill.RELIGION, Skill.PERSUASION),
            2),

    DRUID("druid", "Друид", "Хранитель природы, повелевающий стихиями.",
            Set.of(Skill.INTELLIGENCE_SAVE, Skill.WISDOM_SAVE),
            Set.of(Skill.PERCEPTION, Skill.SURVIVAL, Skill.ARCANA, Skill.MEDICINE, Skill.ANIMAL_HANDLING, Skill.NATURE, Skill.INSIGHT, Skill.RELIGION),
            2),

    WARLOCK("warlock", "Колдун", "Заключивший сделку с потусторонними силами.",
            Set.of(Skill.WISDOM_SAVE, Skill.CHARISMA_SAVE),
            Set.of(Skill.INTIMIDATION, Skill.HISTORY, Skill.ARCANA, Skill.DECEPTION, Skill.NATURE, Skill.INVESTIGATION, Skill.RELIGION),
            2),

    WIZARD("wizard", "Волшебник", "Учёный маг, постигший тайны арканы.",
            Set.of(Skill.INTELLIGENCE_SAVE, Skill.WISDOM_SAVE),
            Set.of(Skill.HISTORY, Skill.ARCANA, Skill.MEDICINE, Skill.INSIGHT, Skill.INVESTIGATION, Skill.RELIGION),
            2),

    BARD("bard", "Бард", "Виртуоз, чья магия рождается из искусства.",
            Set.of(Skill.DEXTERITY_SAVE, Skill.CHARISMA_SAVE),
            null, // Initialized in constructor
            3),

    CLERIC("cleric", "Жрец", "Служитель божества, несущий его волю в мир.",
            Set.of(Skill.WISDOM_SAVE, Skill.CHARISMA_SAVE),
            Set.of(Skill.HISTORY, Skill.MEDICINE, Skill.INSIGHT, Skill.RELIGION, Skill.PERSUASION),
            2);

    public static final Set<Skill> ALL_STANDARD_SKILLS = Set.of(
        Skill.ATHLETICS, Skill.ACROBATICS, Skill.SLEIGHT_OF_HAND, Skill.STEALTH,
        Skill.HISTORY, Skill.ARCANA, Skill.NATURE, Skill.INVESTIGATION, Skill.RELIGION,
        Skill.PERCEPTION, Skill.SURVIVAL, Skill.MEDICINE, Skill.INSIGHT, Skill.ANIMAL_HANDLING,
        Skill.PERFORMANCE, Skill.INTIMIDATION, Skill.DECEPTION, Skill.PERSUASION
    );

    private final String id;
    private final String displayName;
    private final String description;
    private final Set<Skill> savingThrows;
    private final Set<Skill> classSkills;
    private final int skillChoiceCount;

    CharacterClass(String id, String displayName, String description,
                   Set<Skill> savingThrows, Set<Skill> classSkills, int skillChoiceCount) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.savingThrows = savingThrows;
        this.classSkills = classSkills;
        this.skillChoiceCount = skillChoiceCount;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return Component.translatable("class.dndmod." + id).getString();
    }

    public String getDescription() {
        return Component.translatable("class_desc.dndmod." + id).getString();
    }

    public Component getDisplayComponent() {
        return Component.translatable("class.dndmod." + id);
    }

    public Set<Skill> getSavingThrows() {
        return savingThrows;
    }

    public Set<Skill> getClassSkills() {
        return (classSkills != null) ? classSkills : ALL_STANDARD_SKILLS;
    }

    public int getSkillChoiceCount() {
        return skillChoiceCount;
    }

    public Set<Skill> getFixedSkills() {
        return Set.of();
    }

    public java.util.List<Skill> getSkillChoices() {
        return java.util.List.of();
    }

    public static CharacterClass fromId(String id) {
        for (CharacterClass c : values()) {
            if (c.id.equals(id)) return c;
        }
        return WARRIOR;
    }
}
