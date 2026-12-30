package com.dndmod.dndmod.character;

public enum ClassFeatureType {
    ABILITY_SCORE_IMPROVEMENT("ability_score_improvement", "Повышение характеристик"),
    SUBCLASS_SELECTION("subclass_selection", "Выбор подкласса"),
    EXTRA_ATTACK("extra_attack", "Дополнительная атака"),
    FIGHTING_STYLE("fighting_style", "Боевой стиль"),
    SNEAK_ATTACK("sneak_attack", "Скрытая атака"),
    THIEVES_CANT("thieves_cant", "Воровской жаргон"),
    EXPERTISE("expertise", "Компетентность"),
    UNCANNY_DODGE("uncanny_dodge", "Невероятное уклонение"),
    EVASION("evasion", "Увёртливость"),
    UNARMORED_DEFENSE("unarmored_defense", "Защита без доспехов"),
    DANGER_SENSE("danger_sense", "Чувство опасности"),
    FAST_MOVEMENT("fast_movement", "Быстрое передвижение"),
    BRUTAL_CRITICAL("brutal_critical", "Сильный критический удар"),
    LANDS_STRIDE("lands_stride", "Поступь земли"),
    JACK_OF_ALL_TRADES("jack_of_all_trades", "Мастер на все руки"),
    DRUIDIC("druidic", "Друидический язык"),
    IMPROVED_CRITICAL_HITS("improved_critical_hits", "Улучшенные критические попадания"),
    REMARKABLE_ATHLETE("remarkable_athlete", "Выдающийся атлет"),
    ADDITIONAL_FIGHTING_STYLE("additional_fighting_style", "Дополнительный боевой стиль"),
    COMBAT_SUPERIORITY("combat_superiority", "Боевое превосходство"),
    STUDENT_OF_WAR("student_of_war", "Ученик войны"),
    KNOW_YOUR_ENEMY("know_your_enemy", "Познай своего врага"),
    IMPROVED_COMBAT_SUPERIORITY("improved_combat_superiority", "Улучшенное боевое превосходство"),
    SPELLCASTING("spellcasting", "Использование заклинаний"),
    PACT_MAGIC("pact_magic", "Магия договора"),
    RITUAL_CASTING("ritual_casting", "Ритуальное колдовство"),
    SPELLCASTING_FOCUS("spellcasting_focus", "Фокусировка заклинаний"),
    WEAPON_BOND("weapon_bond", "Связь с оружием"),
    WAR_MAGIC("war_magic", "Боевая магия"),
    ELDRITCH_STRIKE("eldritch_strike", "Мистический удар"),
    VALOR_BONUS_PROFICIENCIES("valor_bonus_proficiencies", "Дополнительные навыки"),
    COMBAT_INSPIRATION("combat_inspiration", "Боевое вдохновение"),
    LORE_BONUS_PROFICIENCIES("lore_bonus_proficiencies", "Дополнительные навыки"),
    CUTTING_WORDS("cutting_words", "Острое словцо"),
    ADDITIONAL_MAGICAL_SECRETS("additional_magical_secrets", "Дополнительные тайны магии"),
    FRENZY("frenzy", "Бешенство"),
    MINDLESS_RAGE("mindless_rage", "Бездумная ярость"),
    INTIMIDATING_PRESENCE("intimidating_presence", "Пугающее присутствие"),
    SPIRIT_SEEKER("spirit_seeker", "Искатель духов"),
    TOTEM_SPIRIT("totem_spirit", "Тотемный дух"),
    ASPECT_OF_THE_BEAST("aspect_of_the_beast", "Аспект зверя"),
    SPIRIT_WALKER("spirit_walker", "Гуляющий с духами"),
    OATH_SPELLS("oath_spells", "Заклинания клятвы"),
    CHANNEL_DIVINITY("channel_divinity", "Божественный канал"),
    AURA_OF_DEVOTION("aura_of_devotion", "Аура преданности"),
    TENETS_OF_DEVOTION("tenets_of_devotion", "Догматы преданности"),
    TENETS_OF_THE_ANCIENTS("tenets_of_the_ancients", "Догматы древних"),
    AURA_OF_WARDING("aura_of_warding", "Аура опеки"),
    FAST_HANDS("fast_hands", "Быстрые руки"),
    SECOND_STORY_WORK("second_story_work", "Форточник"),
    SUPREME_SNEAK("supreme_sneak", "Высокая скрытность"),
    BONUS_PROFICIENCIES("bonus_proficiencies", "Дополнительные владения"),
    ASSASSINATE("assassinate", "Ликвидация"),
    INFILTRATION_EXPERTISE("infiltration_expertise", "Мастер проникновения"),
    MAGE_HAND_LEGERDEMAIN("mage_hand_legerdemain", "Улучшенная волшебная рука"),
    MAGICAL_AMBUSH("magical_ambush", "Магическая засада"),
    HUNTERS_PREY("hunters_prey", "Добыча охотника"),
    DEFENSIVE_TACTICS("defensive_tactics", "Оборонительная тактика"),
    RANGER_COMPANION("ranger_companion", "Спутник следопыта"),
    EXCEPTIONAL_TRAINING("exceptional_training", "Исключительная дрессировка"),
    SONG_OF_REST("song_of_rest", "Песнь отдыха"),
    FONT_OF_INSPIRATION("font_of_inspiration", "Источник вдохновения"),
    RECKLESS_ATTACK("reckless_attack", "Безрассудная атака"),
    SECOND_WIND("second_wind", "Второе дыхание"),
    ACTION_SURGE("action_surge", "Всплеск действий"),
    INDOMITABLE("indomitable", "Упорный"),
    ELDRITCH_INVOCATIONS("eldritch_invocations", "Таинственные воззвания"),
    MISTY_ESCAPE("misty_escape", "Туманное исчезновение"),
    DARK_ONES_BLESSING("dark_ones_blessing", "Благословение Темнейшего"),
    DARK_ONES_OWN_LUCK("dark_ones_own_luck", "Удача Темнейшего"),
    FIENDISH_RESILIENCE("fiendish_resilience", "Устойчивость исчадия"),
    ENTROPIC_WARD("entropic_ward", "Энтропическая опека"),
    THOUGHT_SHIELD("thought_shield", "Ментальный щит"),
    LAY_ON_HANDS("lay_on_hands", "Наложение рук"),
    DIVINE_HEALTH("divine_health", "Божественное здоровье"),
    AURA_OF_PROTECTION("aura_of_protection", "Аура защиты"),
    NATURAL_EXPLORER("natural_explorer", "Исследователь природы"),
    RELENTLESS_AVENGER("relentless_avenger", "Неумолимый мститель"),
    DRAGON_ANCESTOR("dragon_ancestor", "Драконий предок"),
    DRACONIC_RESILIENCE("draconic_resilience", "Драконья устойчивость"),
    ELEMENTAL_AFFINITY("elemental_affinity", "Родство со стихией"),
    WILD_MAGIC_SURGE("wild_magic_surge", "Волна дикой магии"),
    TIDES_OF_CHAOS("tides_of_chaos", "Поток хаоса"),
    METAMAGIC("metamagic", "Метамагия"),
    NATURAL_RECOVERY("natural_recovery", "Естественное восстановление"),
    NATURES_WARD("natures_ward", "Покровительство природы"),
    COMBAT_WILD_SHAPE("combat_wild_shape", "Боевой дикий облик"),
    PRIMAL_STRIKE("primal_strike", "Природный удар"),
    ELEMENTAL_WILD_SHAPE("elemental_wild_shape", "Стихийный дикий облик"),
    // Реализация особенности жреца: Божественный канал: Изгнание нежити и Уничтожение нежити.
    // Причина: Ранее в моде не были добавлены типы данных особенностей для класса Жрец.
    // Решение: Регистрируем типы умений TURN_UNDEAD и DESTROY_UNDEAD.
    TURN_UNDEAD("turn_undead", "Изгнание нежити"),
    DESTROY_UNDEAD("destroy_undead", "Уничтожение нежити"),
    // Добавление пассивных особенностей для подкласса Жреца "Домен бури" (Tempest Domain)
    WRATH_OF_THE_STORM("wrath_of_the_storm", "Гнев бури"),
    DESTRUCTIVE_WRATH("destructive_wrath", "Божественный канал: Разрушительный гнев"),
    THUNDERBOLT_STRIKE("thunderbolt_strike", "Удар грома"),
    DIVINE_STRIKE_TEMPEST("divine_strike_tempest", "Божественный удар"),
    WAR_CLERIC_PROFICIENCIES("war_cleric_proficiencies", "Дополнительные владения"),
    WAR_PRIEST("war_priest", "Боевой священник"),
    GUIDED_STRIKE("guided_strike", "Божественный канал: Направленный удар"),
    WAR_GODS_BLESSING("war_gods_blessing", "Божественный канал: Благословение бога войны"),
    DIVINE_STRIKE_WAR("divine_strike_war", "Божественный удар"),
    LIFE_CLERIC_PROFICIENCIES("life_cleric_proficiencies", "Дополнительные владения домена жизни"),
    DISCIPLE_OF_LIFE("disciple_of_life", "Поборник жизни"),
    PRESERVE_LIFE("preserve_life", "Божественный канал: Сохранение жизни"),
    BLESSED_HEALER("blessed_healer", "Благословенный целитель"),
    DIVINE_STRIKE_LIFE("divine_strike_life", "Божественный удар"),
    BLESSING_OF_KNOWLEDGE("blessing_of_knowledge", "Благословение знаний"),
    POTENT_CANTRIP("potent_cantrip", "Могущественное колдовство"),
    INVOKE_DUPLICITY("invoke_duplicity", "Божественный канал: Двуличность"),
    BLESSING_OF_THE_TRICKSTER("blessing_of_the_trickster", "Благословение обманщика"),
    CLOAK_OF_SHADOWS("cloak_of_shadows", "Божественный канал: Плащ теней"),
    DIVINE_STRIKE_TRICKERY("divine_strike_trickery", "Божественный удар"),
    NATURE_CLERIC_PROFICIENCIES("nature_cleric_proficiencies", "Дополнительные владения домена природы"),
    CHARM_ANIMALS_AND_PLANTS("charm_animals_and_plants", "Божественный канал: Очарование животных и растений"),
    DAMPEN_ELEMENTS("dampen_elements", "Сдерживание стихий"),
    DIVINE_STRIKE_NATURE("divine_strike_nature", "Божественный удар"),
    LIGHT_CLERIC_BONUS_CANTRIP("light_cleric_bonus_cantrip", "Дополнительный заговор домена света"),
    WARDING_FLARE("warding_flare", "Защищающая вспышка"),
    RADIANCE_OF_THE_DAWN("radiance_of_the_dawn", "Божественный канал: Сияние рассвета"),
    IMPROVED_WARDING_FLARE("improved_warding_flare", "Улучшенная защищающая вспышка"),
    ARCANE_RECOVERY("arcane_recovery", "Магическое восстановление"),
    FONT_OF_MAGIC_CONVERT("slot_to_sorcery_points", "Преобразование ячейки"),
    FONT_OF_MAGIC_CREATE("sorcery_points_to_slot", "Создание ячеек"),
    SCULPT_SPELLS("sculpt_spells", "Построение заклинаний"),
    POTENT_CANTRIP_WIZARD("potent_cantrip_wizard", "Мощный заговор"),
    EMPOWERED_EVOCATION("empowered_evocation", "Усиленное воплощение"),
    GRIM_HARVEST("grim_harvest", "Мрачная жатва"),
    INURED_TO_UNDEAD("inured_to_undead", "Единение с не-жизнью"),
    ARCANE_WARD("arcane_ward", "Магическая защита"),
    PROJECTED_WARD("projected_ward", "Проекция защиты"),
    PORTENT("portent", "Знамение"),
    EXPERT_DIVINATION("expert_divination", "Эксперт прорицания"),
    THIRD_EYE("third_eye", "Третий глаз"),
    CUNNING_ACTION("cunning_action", "Хитрое действие"),
    DIVINE_SMITE("divine_smite", "Божественная кара"),
    WILD_SHAPE_LVL2("wild_shape_lvl2", "Дикий облик: Лесные формы"),
    WILD_SHAPE_LVL4("wild_shape_lvl4", "Дикий облик: Водные и ползающие формы"),
    WILD_SHAPE_LVL6("wild_shape_lvl6", "Дикий облик: Хищники и стражи"),
    WILD_SHAPE_LVL8("wild_shape_lvl8", "Дикий облик: Наземные формы глубин"),
    WILD_SHAPE_LVL10("wild_shape_lvl10", "Дикий облик: Вершина превращений"),
    SNEAK_ATTACK_2D6("sneak_attack_2d6", "Скрытая атака 2к6"),
    SNEAK_ATTACK_3D6("sneak_attack_3d6", "Скрытая атака 3к6"),
    SNEAK_ATTACK_4D6("sneak_attack_4d6", "Скрытая атака 4к6"),
    SNEAK_ATTACK_5D6("sneak_attack_5d6", "Скрытая атака 5к6"),
    
    // ДОБАВЛЕНИЕ ФИТЧИ: Вдохновение барда на первом уровне и улучшение Уничтожения нежити на 8 уровне.
    // Причина: Ранее эти особенности отсутствовали в дереве прогресса классов на дорожной карте.
    // Решение: Добавлены типы особенностей BARDIC_INSPIRATION и DESTROY_UNDEAD_CR3.
    BARDIC_INSPIRATION("bardic_inspiration", "Вдохновение барда"),
    DESTROY_UNDEAD_CR3("destroy_undead_cr3", "Уничтожение нежити (CR 3)"),
    
    // ДОБАВЛЕНИЕ ФИТЧИ: Особые формы Дикого облика друида Круга Луны на их соответствующих уровнях.
    // Причина: Формы друида Круга Луны (попугай, слизень, белый медведь) должны отображаться как самостоятельные блоки на дорожной карте.
    // Решение: Добавлены типы особенностей MOON_WILD_SHAPE_LVL2, MOON_WILD_SHAPE_LVL4, MOON_WILD_SHAPE_LVL6.
    MOON_WILD_SHAPE_LVL2("moon_wild_shape_lvl2", "Облик Попугая"),
    MOON_WILD_SHAPE_LVL4("moon_wild_shape_lvl4", "Облик Слизня"),
    // Волшебник: специализации школ (Savant) — 50% скидка на переписывание свитков своей школы (25 вместо 50 кусочков изумруда за ур.)
    ABJURATION_SAVANT("abjuration_savant", "Мастер ограждения"),
    CONJURATION_SAVANT("conjuration_savant", "Мастер созидания"),
    DIVINATION_SAVANT("divination_savant", "Мастер прорицания"),
    ENCHANTMENT_SAVANT("enchantment_savant", "Мастер очарования"),
    EVOCATION_SAVANT("evocation_savant", "Мастер воплощения"),
    ILLUSION_SAVANT("illusion_savant", "Мастер иллюзии"),
    NECROMANCY_SAVANT("necromancy_savant", "Мастер некромантии"),
    TRANSMUTATION_SAVANT("transmutation_savant", "Мастер преобразования"),
    // Волшебник: Школа Вызова
    MINOR_CONJURATION("minor_conjuration", "Малый вызов"),
    BENIGN_TRANSPOSITION("benign_transposition", "Безопасное перемещение"),
    FOCUSED_CONJURATION("focused_conjuration", "Фокусированный вызов"),
    // Волшебник: Школа Очарования
    HYPNOTIC_GAZE("hypnotic_gaze", "Гипнотический взгляд"),
    INSTINCTIVE_CHARM("instinctive_charm", "Инстинктивное очарование"),
    SPLIT_ENCHANTMENT("split_enchantment", "Усиленное очарование"),
    // Волшебник: Школа Ограждения
    IMPROVED_ABJURATION("improved_abjuration", "Улучшенное ограждение"),
    // Волшебник: Школа Иллюзии
    IMPROVED_MINOR_ILLUSION("improved_minor_illusion", "Улучшенная малая иллюзия"),
    MALLEABLE_ILLUSIONS("malleable_illusions", "Пластичные иллюзии"),
    ILLUSORY_SELF("illusory_self", "Собственная иллюзорность"),
    // Волшебник: Школа Преобразования
    MINOR_ALCHEMY("minor_alchemy", "Малая алхимия"),
    TRANSMUTERS_STONE("transmuters_stone", "Камень преобразования"),
    SHAPECHANGER("shapechanger", "Перевёртыш"),
    MOON_WILD_SHAPE_LVL6("moon_wild_shape_lvl6", "Облик Белого Медведя");

    private final String id;
    private final String displayName;

    ClassFeatureType(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        String key = "feature.dndmod." + id;
        String translation = net.minecraft.locale.Language.getInstance().getOrDefault(key);
        if (translation != null && !translation.equals(key)) {
            return translation;
        }
        return displayName;
    }

    public String getDisplayNameRu() {
        return displayName;
    }
}
