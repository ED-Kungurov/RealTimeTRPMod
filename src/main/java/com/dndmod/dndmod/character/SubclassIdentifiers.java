package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;

/**
 * Канонические строковые идентификаторы подклассов и их локализация через lang-ключи subclass.dndmod.<id>.
 * Замена русских названий на ASCII-ключи устраняет привязку сохранений и проверок к конкретному языку UI.
 */
public class SubclassIdentifiers {
    // Чародей (Sorcerer)
    public static final String WILD_MAGIC = "wild_magic";
    public static final String DRACONIC_BLOODLINE = "draconic_bloodline";

    // Жрец (Cleric)
    public static final String LIFE_DOMAIN = "life_domain";
    public static final String LIGHT_DOMAIN = "light_domain";
    public static final String TEMPEST_DOMAIN = "tempest_domain";
    public static final String WAR_DOMAIN = "war_domain";
    public static final String KNOWLEDGE_DOMAIN = "knowledge_domain";
    public static final String TRICKERY_DOMAIN = "trickery_domain";
    public static final String NATURE_DOMAIN = "nature_domain";
    public static final String DEATH_DOMAIN = "death_domain";

    // Друид (Druid)
    public static final String CIRCLE_OF_LAND = "circle_of_land";
    public static final String CIRCLE_OF_MOON = "circle_of_moon";

    // Паладин (Paladin)
    public static final String OATH_OF_DEVOTION = "oath_of_devotion";
    public static final String OATH_OF_ANCIENTS = "oath_of_ancients";
    public static final String OATH_OF_VENGEANCE = "oath_of_vengeance";

    // Колдун (Warlock)
    public static final String FIEND_PATRON = "fiend_patron";
    public static final String ARCHFEY_PATRON = "archfey_patron";
    public static final String GREAT_OLD_ONE_PATRON = "great_old_one_patron";

    // Воин (Fighter)
    public static final String CHAMPION = "champion";
    public static final String ELDRITCH_KNIGHT = "eldritch_knight";
    public static final String BATTLE_MASTER = "battle_master";

    // Бард (Bard)
    public static final String COLLEGE_OF_VALOR = "college_of_valor";
    public static final String COLLEGE_OF_LORE = "college_of_lore";

    // Варвар (Barbarian)
    public static final String BERSERKER = "berserker";
    public static final String TOTEM_WARRIOR = "totem_warrior";

    // Плут (Rogue)
    public static final String THIEF = "thief";
    public static final String ASSASSIN = "assassin";
    public static final String ARCANE_TRICKSTER = "arcane_trickster";

    // Следопыт (Ranger)
    public static final String HUNTER = "hunter";
    public static final String BEAST_MASTER = "beast_master";

    // Волшебник (Wizard)
    public static final String SCHOOL_OF_ABJURATION = "school_of_abjuration";
    public static final String SCHOOL_OF_CONJURATION = "school_of_conjuration";
    public static final String SCHOOL_OF_DIVINATION = "school_of_divination";
    public static final String SCHOOL_OF_ENCHANTMENT = "school_of_enchantment";
    public static final String SCHOOL_OF_EVOCATION = "school_of_evocation";
    public static final String SCHOOL_OF_ILLUSION = "school_of_illusion";
    public static final String SCHOOL_OF_NECROMANCY = "school_of_necromancy";
    public static final String SCHOOL_OF_TRANSMUTATION = "school_of_transmutation";

    /**
     * Единый канонический список всех подклассов для валидации JSON и выпадающих списков редактора.
     */
    public static final java.util.List<String> ALL_SUBCLASSES = java.util.List.of(
            WILD_MAGIC, DRACONIC_BLOODLINE,
            LIFE_DOMAIN, LIGHT_DOMAIN, TEMPEST_DOMAIN, WAR_DOMAIN,
            KNOWLEDGE_DOMAIN, TRICKERY_DOMAIN, NATURE_DOMAIN, DEATH_DOMAIN,
            CIRCLE_OF_LAND, CIRCLE_OF_MOON,
            OATH_OF_DEVOTION, OATH_OF_ANCIENTS, OATH_OF_VENGEANCE,
            FIEND_PATRON, ARCHFEY_PATRON, GREAT_OLD_ONE_PATRON,
            CHAMPION, ELDRITCH_KNIGHT, BATTLE_MASTER,
            COLLEGE_OF_VALOR, COLLEGE_OF_LORE,
            BERSERKER, TOTEM_WARRIOR,
            THIEF, ASSASSIN, ARCANE_TRICKSTER,
            HUNTER, BEAST_MASTER,
            SCHOOL_OF_ABJURATION, SCHOOL_OF_CONJURATION, SCHOOL_OF_DIVINATION, SCHOOL_OF_ENCHANTMENT,
            SCHOOL_OF_EVOCATION, SCHOOL_OF_ILLUSION, SCHOOL_OF_NECROMANCY, SCHOOL_OF_TRANSMUTATION
    );

    public static Component getDisplayName(String id) {
        if (id == null || id.isEmpty()) {
            return Component.empty();
        }
        return Component.translatable("subclass.dndmod." + id);
    }

    public static String getDisplayNameString(String id) {
        if (id == null || id.isEmpty()) {
            return "";
        }
        return Component.translatable("subclass.dndmod." + id).getString();
    }
}
