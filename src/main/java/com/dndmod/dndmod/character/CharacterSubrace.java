package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Перечисление всех подрас с фиксированными расовыми бонусами к характеристикам.
 * Для рас без подрас создана одна запись с тем же именем.
 * Полуэльф имеет выбор игрока (+1 к любой характеристике кроме ХАР).
 * Человек получает +1 ко всем характеристикам.
 */
public enum CharacterSubrace {

    // Гном (INT +2)
    FOREST_GNOME("forest_gnome", "Лесной гном", CharacterRace.GNOME,
            new int[]{0, 1, 0, 2, 0, 0}, false, Set.of()),
    ROCK_GNOME("rock_gnome", "Скальный гном", CharacterRace.GNOME,
            new int[]{0, 0, 1, 2, 0, 0}, false, Set.of()),

    // Дварф (CON +2)
    MOUNTAIN_DWARF("mountain_dwarf", "Горный дварф", CharacterRace.DWARF,
            new int[]{2, 0, 2, 0, 0, 0}, false, Set.of()),
    HILL_DWARF("hill_dwarf", "Холмовой дварф", CharacterRace.DWARF,
            new int[]{0, 0, 2, 0, 1, 0}, false, Set.of()),

    // Драконорождённый (STR +2, CHA +1) — без подрасы
    DRAGONBORN_DEFAULT("dragonborn", "Драконорождённый", CharacterRace.DRAGONBORN,
            new int[]{2, 0, 0, 0, 0, 1}, false, Set.of()),

    // Полуорк (STR +2, CON +1) — без подрасы
    HALF_ORC_DEFAULT("half_orc", "Полуорк", CharacterRace.HALF_ORC,
            new int[]{2, 0, 1, 0, 0, 0}, false, Set.of()),

    // Полурослик (DEX +2)
    STOUT_HALFLING("stout_halfling", "Коренастый полурослик", CharacterRace.HALFLING,
            new int[]{0, 2, 1, 0, 0, 0}, false, Set.of()),
    LIGHTFOOT_HALFLING("lightfoot_halfling", "Легконогий полурослик", CharacterRace.HALFLING,
            new int[]{0, 2, 0, 0, 0, 1}, false, Set.of()),

    // Полуэльф (CHA +2, игрок выбирает +1 к любой кроме CHA)
    HALF_ELF_DEFAULT("half_elf", "Полуэльф", CharacterRace.HALF_ELF,
            new int[]{0, 0, 0, 0, 0, 2}, true, Set.of(AbilityType.CHARISMA)),

    // Тифлинг (CHA +2, INT +1) — без подрасы
    TIEFLING_DEFAULT("tiefling", "Тифлинг", CharacterRace.TIEFLING,
            new int[]{0, 0, 0, 1, 0, 2}, false, Set.of()),

    // Человек (ALL +1) — без подрасы
    HUMAN_DEFAULT("human", "Человек", CharacterRace.HUMAN,
            new int[]{1, 1, 1, 1, 1, 1}, false, Set.of()),

    // Эльф (DEX +2)
    HIGH_ELF("high_elf", "Высший эльф", CharacterRace.ELF,
            new int[]{0, 2, 0, 1, 0, 0}, false, Set.of()),
    WOOD_ELF("wood_elf", "Лесной эльф", CharacterRace.ELF,
            new int[]{0, 2, 0, 0, 1, 0}, false, Set.of()),
    DROW("drow", "Дроу (Тёмный эльф)", CharacterRace.ELF,
            new int[]{0, 2, 0, 0, 0, 1}, false, Set.of());

    private final String id;
    private final String displayName;
    private final CharacterRace parentRace;
    private final int[] fixedBonuses; // [STR, DEX, CON, INT, WIS, CHA]
    private final boolean hasPlayerChoice; // true для Полуэльф
    private final Set<AbilityType> choiceExclusions; // какие характеристики нельзя выбрать

    CharacterSubrace(String id, String displayName, CharacterRace parentRace,
                     int[] fixedBonuses, boolean hasPlayerChoice,
                     Set<AbilityType> choiceExclusions) {
        this.id = id;
        this.displayName = displayName;
        this.parentRace = parentRace;
        this.fixedBonuses = fixedBonuses;
        this.hasPlayerChoice = hasPlayerChoice;
        this.choiceExclusions = choiceExclusions;
    }

    public String getId() { return id; }
    public String getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("subrace.dndmod." + id).getString();
    }
    public CharacterRace getParentRace() { return parentRace; }
    public boolean hasPlayerChoice() { return hasPlayerChoice; }
    public int getPlayerChoiceCount() { return hasPlayerChoice ? 2 : 0; }
    public Set<AbilityType> getChoiceExclusions() { return choiceExclusions; }

    /**
     * Фиксированный расовый бонус к данной характеристике.
     */
    public int getFixedBonus(AbilityType type) {
        return fixedBonuses[type.ordinal()];
    }

    /**
     * Полный расовый бонус (фиксированный + выбор игрока).
     * @param chosenAbility характеристика, выбранная игроком для +1 (только для Полуэльф)
     */
    public int getTotalBonus(AbilityType type, AbilityType chosenAbility) {
        return getTotalBonus(type, chosenAbility != null ? java.util.List.of(chosenAbility) : java.util.List.of());
    }

    /**
     * Полный расовый бонус с поддержкой выбора двух характеристик у Полуэльфа (+1 к двум разным, кроме ХАР).
     */
    public int getTotalBonus(AbilityType type, java.util.Collection<AbilityType> chosenAbilities) {
        int bonus = fixedBonuses[type.ordinal()];
        if (hasPlayerChoice && chosenAbilities != null && chosenAbilities.contains(type) && canChoose(type)) {
            bonus += 1;
        }
        return bonus;
    }

    /**
     * Фиксированные владения навыками от расы/подрасы (не тратят классовые слоты навыков).
     */
    public Set<Skill> getFixedRacialSkills() {
        return switch (this) {
            case HALF_ORC_DEFAULT -> Set.of(Skill.INTIMIDATION);
            case HIGH_ELF, WOOD_ELF, DROW -> Set.of(Skill.PERCEPTION);
            default -> Set.of();
        };
    }

    /**
     * Может ли игрок выбрать данную характеристику для бонуса +1.
     */
    public boolean canChoose(AbilityType type) {
        return hasPlayerChoice && !choiceExclusions.contains(type);
    }

    /**
     * Описание расовых бонусов для отображения.
     */
    public String getBonusDescription(boolean isRu) {
        if (this == HUMAN_DEFAULT) {
            return Component.translatable("subrace_bonus.dndmod.human_default").getString();
        }
        StringBuilder sb = new StringBuilder();
        for (AbilityType t : AbilityType.values()) {
            int b = fixedBonuses[t.ordinal()];
            if (b > 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(t.getDisplayName()).append(" +").append(b);
            }
        }
        if (hasPlayerChoice) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(Component.translatable("subrace_bonus.dndmod.chosen").getString());
        }
        return sb.toString();
    }

    // -------------------------------------------------------------------------
    // Поиск подрас
    // -------------------------------------------------------------------------

    /**
     * Все подрасы для данной расы.
     */
    public static List<CharacterSubrace> getSubracesFor(CharacterRace race) {
        List<CharacterSubrace> result = new ArrayList<>();
        for (CharacterSubrace sr : values()) {
            if (sr.parentRace == race) result.add(sr);
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Имеет ли раса более одной подрасы.
     */
    public static boolean raceHasSubraces(CharacterRace race) {
        return getSubracesFor(race).size() > 1;
    }

    /**
     * Подраса по умолчанию (первая для расы).
     */
    public static CharacterSubrace getDefaultFor(CharacterRace race) {
        return getSubracesFor(race).get(0);
    }

    public java.util.List<String> getRacialFeatures() {
        switch (this) {
            case FOREST_GNOME:
                return java.util.List.of("Тёмное зрение", "Общение с маленькими зверями", "Природная иллюзия (будет скоро)", "Гномья хитрость");
            case ROCK_GNOME:
                return java.util.List.of("Тёмное зрение", "Ремесленник", "Гномья хитрость");
            case MOUNTAIN_DWARF:
                return java.util.List.of("Тёмное зрение", "Дварфийская устойчивость", "Владение доспехами дварфов", "Владение инструментами (Кузнец)");
            case HILL_DWARF:
                return java.util.List.of("Тёмное зрение", "Дварфийская устойчивость", "Дварфская выносливость (+1 к макс. ХП за уровень)", "Владение инструментами (Кузнец)");
            case DRAGONBORN_DEFAULT:
                return java.util.List.of("Оружие дыхания", "Сопротивление стихии");
            case HALF_ORC_DEFAULT:
                return java.util.List.of("Тёмное зрение", "Непоколебимая стойкость", "Яростные атаки", "Угрожающий вид");
            case STOUT_HALFLING:
                return java.util.List.of("Везучий", "Храбрый", "Проворство полуросликов", "Устойчивость коренастых");
            case LIGHTFOOT_HALFLING:
                return java.util.List.of("Везучий", "Храбрый", "Проворство полуросликов", "Естественная скрытность");
            case HALF_ELF_DEFAULT:
                return java.util.List.of("Тёмное зрение", "Наследие фей", "Универсальность навыков");
            case TIEFLING_DEFAULT:
                return java.util.List.of("Тёмное зрение", "Инфернальное наследие", "Адское сопротивление");
            case HIGH_ELF:
                // БАГФИКС: Устаревшие пометки «(будет скоро)» для уже реализованных Фокуса и Эльфийского оружия,
                // а также отсутствие Эльфийского оружия в отображаемом списке Лесного эльфа.
                // ПРИЧИНА: Список особенностей не обновили после реализации выбора заговора в CharacterCreationPacket и владений в WeaponRegistry.
                return java.util.List.of("Тёмное зрение", "Обострённые чувства", "Наследие фей", "Фокус", "Эльфийское оружие");
            case WOOD_ELF:
                return java.util.List.of("Тёмное зрение", "Обострённые чувства", "Наследие фей", "Быстроногий (+17% скорости)", "Эльфийское оружие", "Маскировка в дикой природе");
            case DROW:
                return java.util.List.of(
                        "Превосходное тёмное зрение",
                        "Обострённые чувства",
                        "Наследие фей",
                        "Чувствительность к солнцу",
                        "Магия дроу",
                        "Владение оружием дроу"
                );
            case HUMAN_DEFAULT:
            default:
                return java.util.List.of("Дополнительных особенностей нет");
        }
    }

    public boolean hasDarkvision() {
        switch (this) {
            case FOREST_GNOME:
            case ROCK_GNOME:
            case MOUNTAIN_DWARF:
            case HILL_DWARF:
            case HALF_ORC_DEFAULT:
            case HALF_ELF_DEFAULT:
            case TIEFLING_DEFAULT:
            case HIGH_ELF:
            case WOOD_ELF:
            case DROW:
                return true;
            default:
                return false;
        }
    }

    public boolean hasSuperiorDarkvision() {
        return this == DROW;
    }

    public static CharacterSubrace fromId(String id) {
        for (CharacterSubrace sr : values()) {
            if (sr.id.equals(id)) return sr;
        }
        return HUMAN_DEFAULT;
    }
}
