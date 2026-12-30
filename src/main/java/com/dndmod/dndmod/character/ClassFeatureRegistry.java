package com.dndmod.dndmod.character;

import java.util.*;

public class ClassFeatureRegistry {
        private static final Map<CharacterClass, Map<Integer, List<ClassFeature>>> FEATURES = new HashMap<>();
        private static final Map<String, Map<Integer, List<ClassFeature>>> SUBCLASS_FEATURES = new HashMap<>();

        static {
                Map<Integer, List<ClassFeature>> championMap = new HashMap<>();
                championMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.IMPROVED_CRITICAL_HITS,
                                                Collections.emptyList()));
                championMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.REMARKABLE_ATHLETE, Collections.emptyList()));
                championMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.ADDITIONAL_FIGHTING_STYLE,
                                                Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.CHAMPION, championMap);

                Map<Integer, List<ClassFeature>> battleMasterMap = new HashMap<>();
                battleMasterMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.COMBAT_SUPERIORITY, Collections.emptyList()));
                battleMasterMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.STUDENT_OF_WAR, Collections.emptyList()));
                battleMasterMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.KNOW_YOUR_ENEMY, Collections.emptyList()));
                battleMasterMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.IMPROVED_COMBAT_SUPERIORITY,
                                                Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.BATTLE_MASTER, battleMasterMap);

                Map<Integer, List<ClassFeature>> eldritchKnightMap = new HashMap<>();
                eldritchKnightMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.SPELLCASTING, Collections.emptyList()));
                eldritchKnightMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.WEAPON_BOND, Collections.emptyList()));
                eldritchKnightMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.WAR_MAGIC, Collections.emptyList()));
                eldritchKnightMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.ELDRITCH_STRIKE, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.ELDRITCH_KNIGHT, eldritchKnightMap);

                Map<Integer, List<ClassFeature>> valorMap = new HashMap<>();
                valorMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.VALOR_BONUS_PROFICIENCIES,
                                                Collections.emptyList()));
                valorMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.COMBAT_INSPIRATION, Collections.emptyList()));
                valorMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.EXTRA_ATTACK, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.COLLEGE_OF_VALOR, valorMap);

                Map<Integer, List<ClassFeature>> loreMap = new HashMap<>();
                loreMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.LORE_BONUS_PROFICIENCIES,
                                                Collections.emptyList()));
                loreMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.CUTTING_WORDS, Collections.emptyList()));
                loreMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.ADDITIONAL_MAGICAL_SECRETS,
                                                Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.COLLEGE_OF_LORE, loreMap);

                Map<Integer, List<ClassFeature>> berserkerMap = new HashMap<>();
                berserkerMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.FRENZY, Collections.emptyList()));
                berserkerMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.MINDLESS_RAGE, Collections.emptyList()));
                berserkerMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.INTIMIDATING_PRESENCE,
                                                Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.BERSERKER, berserkerMap);

                Map<Integer, List<ClassFeature>> totemMap = new HashMap<>();
                totemMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.SPIRIT_SEEKER, Collections.emptyList()));
                totemMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.TOTEM_SPIRIT, Collections.emptyList()));
                totemMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.ASPECT_OF_THE_BEAST,
                                                Collections.emptyList()));
                totemMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.SPIRIT_WALKER, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.TOTEM_WARRIOR, totemMap);

                Map<Integer, List<ClassFeature>> devotionMap = new HashMap<>();
                devotionMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.OATH_SPELLS, Collections.emptyList()));
                devotionMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.CHANNEL_DIVINITY, Collections.emptyList()));
                // Фикс: Удалены Догматы веры из дерева прокачки паладина.
                // Причина бага: Паладин должен иметь на 3 уровне подкласса только две особенности (заклинания клятвы и божественный канал).
                // Решение: Удалены TENETS_OF_DEVOTION.
                devotionMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.AURA_OF_DEVOTION, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.OATH_OF_DEVOTION, devotionMap);

                Map<Integer, List<ClassFeature>> ancientsMap = new HashMap<>();
                ancientsMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.OATH_SPELLS, Collections.emptyList()));
                ancientsMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.CHANNEL_DIVINITY, Collections.emptyList()));
                // Фикс: Удалены Догматы древних из дерева прокачки паладина.
                // Причина бага: Паладин должен иметь на 3 уровне подкласса только две особенности (заклинания клятвы и божественный канал).
                // Решение: Удалены TENETS_OF_THE_ANCIENTS.
                ancientsMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.AURA_OF_WARDING, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.OATH_OF_ANCIENTS, ancientsMap);

                Map<Integer, List<ClassFeature>> vengeanceMap = new HashMap<>();
                vengeanceMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.OATH_SPELLS, Collections.emptyList()));
                vengeanceMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.CHANNEL_DIVINITY, Collections.emptyList()));
                vengeanceMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.RELENTLESS_AVENGER, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.OATH_OF_VENGEANCE, vengeanceMap);

                Map<Integer, List<ClassFeature>> thiefMap = new HashMap<>();
                thiefMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.FAST_HANDS, Collections.emptyList()));
                thiefMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.SECOND_STORY_WORK, Collections.emptyList()));
                thiefMap.computeIfAbsent(9, k -> new ArrayList<>())
                                .add(new ClassFeature(9, ClassFeatureType.SUPREME_SNEAK, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.THIEF, thiefMap);

                Map<Integer, List<ClassFeature>> assassinMap = new HashMap<>();
                assassinMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.BONUS_PROFICIENCIES,
                                                Collections.emptyList()));
                assassinMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.ASSASSINATE, Collections.emptyList()));
                assassinMap.computeIfAbsent(9, k -> new ArrayList<>())
                                .add(new ClassFeature(9, ClassFeatureType.INFILTRATION_EXPERTISE,
                                                Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.ASSASSIN, assassinMap);

                Map<Integer, List<ClassFeature>> arcaneTricksterMap = new HashMap<>();
                arcaneTricksterMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.SPELLCASTING, Collections.emptyList()));
                arcaneTricksterMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.MAGE_HAND_LEGERDEMAIN,
                                                Collections.emptyList()));
                arcaneTricksterMap.computeIfAbsent(9, k -> new ArrayList<>())
                                .add(new ClassFeature(9, ClassFeatureType.MAGICAL_AMBUSH, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.ARCANE_TRICKSTER, arcaneTricksterMap);

                Map<Integer, List<ClassFeature>> hunterMap = new HashMap<>();
                hunterMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.HUNTERS_PREY, Collections.emptyList()));
                hunterMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.DEFENSIVE_TACTICS, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.HUNTER, hunterMap);

                Map<Integer, List<ClassFeature>> beastMasterMap = new HashMap<>();
                beastMasterMap.computeIfAbsent(3, k -> new ArrayList<>())
                                .add(new ClassFeature(3, ClassFeatureType.RANGER_COMPANION, Collections.emptyList()));
                beastMasterMap.computeIfAbsent(7, k -> new ArrayList<>())
                                .add(new ClassFeature(7, ClassFeatureType.EXCEPTIONAL_TRAINING,
                                                Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.BEAST_MASTER, beastMasterMap);

                Map<Integer, List<ClassFeature>> archfeyMap = new HashMap<>();
                archfeyMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.MISTY_ESCAPE, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.ARCHFEY_PATRON, archfeyMap);

                Map<Integer, List<ClassFeature>> fiendMap = new HashMap<>();
                fiendMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.DARK_ONES_BLESSING, Collections.emptyList()));
                fiendMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.DARK_ONES_OWN_LUCK, Collections.emptyList()));
                fiendMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.FIENDISH_RESILIENCE,
                                                Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.FIEND_PATRON, fiendMap);

                Map<Integer, List<ClassFeature>> greatOldOneMap = new HashMap<>();
                greatOldOneMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.ENTROPIC_WARD, Collections.emptyList()));
                greatOldOneMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.THOUGHT_SHIELD, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.GREAT_OLD_ONE_PATRON, greatOldOneMap);

                Map<Integer, List<ClassFeature>> draconicBloodlineMap = new HashMap<>();
                draconicBloodlineMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.DRAGON_ANCESTOR, Collections.emptyList()));
                draconicBloodlineMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.DRACONIC_RESILIENCE, Collections.emptyList()));
                draconicBloodlineMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.ELEMENTAL_AFFINITY, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.DRACONIC_BLOODLINE, draconicBloodlineMap);

                Map<Integer, List<ClassFeature>> wildMagicMap = new HashMap<>();
                wildMagicMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.WILD_MAGIC_SURGE, Collections.emptyList()));
                wildMagicMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.TIDES_OF_CHAOS, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.WILD_MAGIC, wildMagicMap);

                Map<Integer, List<ClassFeature>> circleOfLandMap = new HashMap<>();
                circleOfLandMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.NATURAL_RECOVERY, Collections.emptyList()));
                circleOfLandMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.LANDS_STRIDE, Collections.emptyList()));
                circleOfLandMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.NATURES_WARD, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.CIRCLE_OF_LAND, circleOfLandMap);

                Map<Integer, List<ClassFeature>> circleOfMoonMap = new HashMap<>();
                circleOfMoonMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.COMBAT_WILD_SHAPE, Collections.emptyList()));
                // Фикс: Добавлены независимые формы дикого облика на соответствующих уровнях.
                // Причина бага: Особые облики круга Луны должны отображаться на своем уровне как самостоятельные блоки, а не как ветки выбора.
                // Решение: Зарегистрированы особенности MOON_WILD_SHAPE_LVL2, MOON_WILD_SHAPE_LVL4, MOON_WILD_SHAPE_LVL6.
                circleOfMoonMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.MOON_WILD_SHAPE_LVL2, Collections.emptyList()));
                circleOfMoonMap.computeIfAbsent(4, k -> new ArrayList<>())
                                .add(new ClassFeature(4, ClassFeatureType.MOON_WILD_SHAPE_LVL4, Collections.emptyList()));
                circleOfMoonMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.PRIMAL_STRIKE, Collections.emptyList()));
                circleOfMoonMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.MOON_WILD_SHAPE_LVL6, Collections.emptyList()));
                circleOfMoonMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.ELEMENTAL_WILD_SHAPE, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.CIRCLE_OF_MOON, circleOfMoonMap);

                // Особенности подкласса Жреца "Домен бури" (Tempest Domain)
                Map<Integer, List<ClassFeature>> tempestDomainMap = new HashMap<>();
                tempestDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.WRATH_OF_THE_STORM, Collections.emptyList()));
                tempestDomainMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.DESTRUCTIVE_WRATH, Collections.emptyList()));
                tempestDomainMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.THUNDERBOLT_STRIKE, Collections.emptyList()));
                tempestDomainMap.computeIfAbsent(8, k -> new ArrayList<>())
                                .add(new ClassFeature(8, ClassFeatureType.DIVINE_STRIKE_TEMPEST, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.TEMPEST_DOMAIN, tempestDomainMap);

                // Особенности подкласса Жреца "Домен войны" (War Domain)
                Map<Integer, List<ClassFeature>> warDomainMap = new HashMap<>();
                warDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.WAR_CLERIC_PROFICIENCIES, Collections.emptyList()));
                warDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.WAR_PRIEST, Collections.emptyList()));
                warDomainMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.GUIDED_STRIKE, Collections.emptyList()));
                warDomainMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.WAR_GODS_BLESSING, Collections.emptyList()));
                warDomainMap.computeIfAbsent(8, k -> new ArrayList<>())
                                .add(new ClassFeature(8, ClassFeatureType.DIVINE_STRIKE_WAR, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.WAR_DOMAIN, warDomainMap);

                // Особенности подкласса Жреца "Домен жизни" (Life Domain)
                Map<Integer, List<ClassFeature>> lifeDomainMap = new HashMap<>();
                lifeDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.LIFE_CLERIC_PROFICIENCIES, Collections.emptyList()));
                lifeDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.DISCIPLE_OF_LIFE, Collections.emptyList()));
                lifeDomainMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.PRESERVE_LIFE, Collections.emptyList()));
                lifeDomainMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.BLESSED_HEALER, Collections.emptyList()));
                lifeDomainMap.computeIfAbsent(8, k -> new ArrayList<>())
                                .add(new ClassFeature(8, ClassFeatureType.DIVINE_STRIKE_LIFE, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.LIFE_DOMAIN, lifeDomainMap);

                // Особенности подкласса Жреца "Домен знания" (Knowledge Domain)
                Map<Integer, List<ClassFeature>> knowledgeDomainMap = new HashMap<>();
                knowledgeDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.BLESSING_OF_KNOWLEDGE, Collections.emptyList()));
                knowledgeDomainMap.computeIfAbsent(8, k -> new ArrayList<>())
                                .add(new ClassFeature(8, ClassFeatureType.POTENT_CANTRIP, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.KNOWLEDGE_DOMAIN, knowledgeDomainMap);

                // Особенности подкласса Жреца "Домен обмана" (Trickery Domain)
                Map<Integer, List<ClassFeature>> trickeryDomainMap = new HashMap<>();
                trickeryDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.BLESSING_OF_THE_TRICKSTER, Collections.emptyList()));
                trickeryDomainMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.INVOKE_DUPLICITY, Collections.emptyList()));
                trickeryDomainMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.CLOAK_OF_SHADOWS, Collections.emptyList()));
                trickeryDomainMap.computeIfAbsent(8, k -> new ArrayList<>())
                                .add(new ClassFeature(8, ClassFeatureType.DIVINE_STRIKE_TRICKERY, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.TRICKERY_DOMAIN, trickeryDomainMap);

                // Особенности подкласса Жреца "Домен природы" (Nature Domain)
                Map<Integer, List<ClassFeature>> natureDomainMap = new HashMap<>();
                natureDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.NATURE_CLERIC_PROFICIENCIES, Collections.emptyList()));
                natureDomainMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.CHARM_ANIMALS_AND_PLANTS, Collections.emptyList()));
                natureDomainMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.DAMPEN_ELEMENTS, Collections.emptyList()));
                natureDomainMap.computeIfAbsent(8, k -> new ArrayList<>())
                                .add(new ClassFeature(8, ClassFeatureType.DIVINE_STRIKE_NATURE, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.NATURE_DOMAIN, natureDomainMap);

                // Особенности подкласса Жреца "Домен света" (Light Domain)
                Map<Integer, List<ClassFeature>> lightDomainMap = new HashMap<>();
                lightDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.LIGHT_CLERIC_BONUS_CANTRIP, Collections.emptyList()));
                lightDomainMap.computeIfAbsent(1, k -> new ArrayList<>())
                                .add(new ClassFeature(1, ClassFeatureType.WARDING_FLARE, Collections.emptyList()));
                lightDomainMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.RADIANCE_OF_THE_DAWN, Collections.emptyList()));
                lightDomainMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.IMPROVED_WARDING_FLARE, Collections.emptyList()));
                lightDomainMap.computeIfAbsent(8, k -> new ArrayList<>())
                                .add(new ClassFeature(8, ClassFeatureType.POTENT_CANTRIP, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.LIGHT_DOMAIN, lightDomainMap);

                // Особенности подкласса Волшебника "Школа Воплощения" (School of Evocation)
                Map<Integer, List<ClassFeature>> evocationSchoolMap = new HashMap<>();
                evocationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.EVOCATION_SAVANT, Collections.emptyList()));
                evocationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.SCULPT_SPELLS, Collections.emptyList()));
                evocationSchoolMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.POTENT_CANTRIP_WIZARD, Collections.emptyList()));
                evocationSchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.EMPOWERED_EVOCATION, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_EVOCATION, evocationSchoolMap);

                // Особенности подкласса Волшебника "Школа Некромантии" (School of Necromancy)
                Map<Integer, List<ClassFeature>> necromancySchoolMap = new HashMap<>();
                necromancySchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.NECROMANCY_SAVANT, Collections.emptyList()));
                necromancySchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.GRIM_HARVEST, Collections.emptyList()));
                necromancySchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.INURED_TO_UNDEAD, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_NECROMANCY, necromancySchoolMap);

                // Особенности подкласса Волшебника "Школа Ограждения" (School of Abjuration)
                Map<Integer, List<ClassFeature>> abjurationSchoolMap = new HashMap<>();
                abjurationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.ABJURATION_SAVANT, Collections.emptyList()));
                abjurationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.ARCANE_WARD, Collections.emptyList()));
                abjurationSchoolMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.PROJECTED_WARD, Collections.emptyList()));
                abjurationSchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.IMPROVED_ABJURATION, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_ABJURATION, abjurationSchoolMap);

                // Особенности подкласса Волшебника "Школа Прорицания" (School of Divination)
                Map<Integer, List<ClassFeature>> divinationSchoolMap = new HashMap<>();
                divinationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.DIVINATION_SAVANT, Collections.emptyList()));
                divinationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.PORTENT, Collections.emptyList()));
                divinationSchoolMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.EXPERT_DIVINATION, Collections.emptyList()));
                divinationSchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.THIRD_EYE, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_DIVINATION, divinationSchoolMap);

                // Особенности подкласса Волшебника "Школа Вызова" (School of Conjuration)
                Map<Integer, List<ClassFeature>> conjurationSchoolMap = new HashMap<>();
                conjurationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.CONJURATION_SAVANT, Collections.emptyList()));
                conjurationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.MINOR_CONJURATION, Collections.emptyList()));
                conjurationSchoolMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.BENIGN_TRANSPOSITION, Collections.emptyList()));
                conjurationSchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.FOCUSED_CONJURATION, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_CONJURATION, conjurationSchoolMap);

                // Особенности подкласса Волшебника "Школа Очарования" (School of Enchantment)
                Map<Integer, List<ClassFeature>> enchantmentSchoolMap = new HashMap<>();
                enchantmentSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.ENCHANTMENT_SAVANT, Collections.emptyList()));
                enchantmentSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.HYPNOTIC_GAZE, Collections.emptyList()));
                enchantmentSchoolMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.INSTINCTIVE_CHARM, Collections.emptyList()));
                enchantmentSchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.SPLIT_ENCHANTMENT, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_ENCHANTMENT, enchantmentSchoolMap);

                // Особенности подкласса Волшебника "Школа Иллюзии" (School of Illusion)
                Map<Integer, List<ClassFeature>> illusionSchoolMap = new HashMap<>();
                illusionSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.ILLUSION_SAVANT, Collections.emptyList()));
                illusionSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.IMPROVED_MINOR_ILLUSION, Collections.emptyList()));
                illusionSchoolMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.MALLEABLE_ILLUSIONS, Collections.emptyList()));
                illusionSchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.ILLUSORY_SELF, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_ILLUSION, illusionSchoolMap);

                // Особенности подкласса Волшебника "Школа Преобразования" (School of Transmutation)
                Map<Integer, List<ClassFeature>> transmutationSchoolMap = new HashMap<>();
                transmutationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.TRANSMUTATION_SAVANT, Collections.emptyList()));
                transmutationSchoolMap.computeIfAbsent(2, k -> new ArrayList<>())
                                .add(new ClassFeature(2, ClassFeatureType.MINOR_ALCHEMY, Collections.emptyList()));
                transmutationSchoolMap.computeIfAbsent(6, k -> new ArrayList<>())
                                .add(new ClassFeature(6, ClassFeatureType.TRANSMUTERS_STONE, Collections.emptyList()));
                transmutationSchoolMap.computeIfAbsent(10, k -> new ArrayList<>())
                                .add(new ClassFeature(10, ClassFeatureType.SHAPECHANGER, Collections.emptyList()));
                SUBCLASS_FEATURES.put(SubclassIdentifiers.SCHOOL_OF_TRANSMUTATION, transmutationSchoolMap);
        }

        static {
                for (CharacterClass cls : CharacterClass.values()) {
                        Map<Integer, List<ClassFeature>> levelMap = new HashMap<>();

                        // 1. Ability Score Improvement (ASI)
                        int[] asiLevels;
                        if (cls == CharacterClass.WARRIOR) {
                                asiLevels = new int[] { 4, 6, 8 };
                        } else if (cls == CharacterClass.ROGUE) {
                                asiLevels = new int[] { 4, 8, 10 };
                        } else {
                                asiLevels = new int[] { 4, 8 };
                        }

                        for (int lvl : asiLevels) {
                                levelMap.computeIfAbsent(lvl, k -> new ArrayList<>())
                                                .add(new ClassFeature(lvl, ClassFeatureType.ABILITY_SCORE_IMPROVEMENT,
                                                                Collections.emptyList()));
                        }

                        // 2. Subclass Selection
                        int subclassLevel = getSubclassUnlockLevel(cls);
                        List<String> subclasses = getSubclassesForClass(cls);
                        levelMap.computeIfAbsent(subclassLevel, k -> new ArrayList<>())
                                        .add(new ClassFeature(subclassLevel, ClassFeatureType.SUBCLASS_SELECTION,
                                                        subclasses));

                        // 2b. Использование заклинаний (разделено на отдельные пункты для компактности листа персонажа)
                        if (cls == CharacterClass.WIZARD || cls == CharacterClass.SORCERER ||
                            cls == CharacterClass.CLERIC || cls == CharacterClass.DRUID ||
                            cls == CharacterClass.BARD) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.SPELLCASTING,
                                                                Collections.emptyList()));
                        }
                        if (cls == CharacterClass.WARLOCK) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.PACT_MAGIC,
                                                                Collections.emptyList()));
                        }
                        if (cls == CharacterClass.PALADIN || cls == CharacterClass.RANGER) {
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.SPELLCASTING,
                                                                Collections.emptyList()));
                        }
                        if (AbilityAccessManager.hasRitualCasting(cls)) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.RITUAL_CASTING,
                                                                Collections.emptyList()));
                        }
                        if (cls == CharacterClass.WIZARD || cls == CharacterClass.SORCERER ||
                            cls == CharacterClass.CLERIC || cls == CharacterClass.DRUID ||
                            cls == CharacterClass.BARD || cls == CharacterClass.WARLOCK) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.SPELLCASTING_FOCUS,
                                                                Collections.emptyList()));
                        }
                        if (cls == CharacterClass.PALADIN) {
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.SPELLCASTING_FOCUS,
                                                                Collections.emptyList()));
                        }

                        // Fighting Style for Warrior at level 1
                        if (cls == CharacterClass.WARRIOR) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.FIGHTING_STYLE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.SECOND_WIND,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.ACTION_SURGE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(9, k -> new ArrayList<>())
                                                .add(new ClassFeature(9, ClassFeatureType.INDOMITABLE,
                                                                Collections.emptyList()));
                        }

                        if (cls == CharacterClass.PALADIN) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.LAY_ON_HANDS,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.DIVINE_SMITE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(3, k -> new ArrayList<>())
                                                .add(new ClassFeature(3, ClassFeatureType.DIVINE_HEALTH,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(6, k -> new ArrayList<>())
                                                .add(new ClassFeature(6, ClassFeatureType.AURA_OF_PROTECTION,
                                                                Collections.emptyList()));
                        }

                        if (cls == CharacterClass.SORCERER) {
                                levelMap.computeIfAbsent(3, k -> new ArrayList<>())
                                                .add(new ClassFeature(3, ClassFeatureType.METAMAGIC,
                                                                Collections.emptyList()));
                        }

                        // Fighting Style for Paladin and Ranger at level 2
                        if (cls == CharacterClass.PALADIN || cls == CharacterClass.RANGER) {
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.FIGHTING_STYLE,
                                                                Collections.emptyList()));
                        }

                        // 3. Extra Attack (Level 5 for Warrior, Barbarian, Paladin, Ranger)
                        if (cls == CharacterClass.WARRIOR || cls == CharacterClass.BARBARIAN
                                        || cls == CharacterClass.PALADIN || cls == CharacterClass.RANGER) {
                                levelMap.computeIfAbsent(5, k -> new ArrayList<>())
                                                .add(new ClassFeature(5, ClassFeatureType.EXTRA_ATTACK,
                                                                Collections.emptyList()));
                        }

                        // 4. Rogue features (Sneak Attack, Thieves' Cant, Expertise, Uncanny Dodge,
                        // Evasion)
                        if (cls == CharacterClass.ROGUE) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.SNEAK_ATTACK,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.THIEVES_CANT,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.EXPERTISE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.CUNNING_ACTION,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(3, k -> new ArrayList<>())
                                                .add(new ClassFeature(3, ClassFeatureType.SNEAK_ATTACK_2D6,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(5, k -> new ArrayList<>())
                                                .add(new ClassFeature(5, ClassFeatureType.UNCANNY_DODGE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(5, k -> new ArrayList<>())
                                                .add(new ClassFeature(5, ClassFeatureType.SNEAK_ATTACK_3D6,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(6, k -> new ArrayList<>())
                                                .add(new ClassFeature(6, ClassFeatureType.EXPERTISE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(7, k -> new ArrayList<>())
                                                .add(new ClassFeature(7, ClassFeatureType.EVASION,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(7, k -> new ArrayList<>())
                                                .add(new ClassFeature(7, ClassFeatureType.SNEAK_ATTACK_4D6,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(9, k -> new ArrayList<>())
                                                .add(new ClassFeature(9, ClassFeatureType.SNEAK_ATTACK_5D6,
                                                                Collections.emptyList()));
                        }

                        // Bard features
                        if (cls == CharacterClass.BARD) {
                                // ДОБАВЛЕНИЕ ФИТЧИ: Вдохновение барда на первом уровне.
                                // Причина: Ранее Вдохновение барда отсутствовало на дорожной карте прогресса класса на 1 уровне.
                                // Решение: Зарегистрировано умение BARDIC_INSPIRATION.
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.BARDIC_INSPIRATION,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.JACK_OF_ALL_TRADES,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.SONG_OF_REST,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(3, k -> new ArrayList<>())
                                                .add(new ClassFeature(3, ClassFeatureType.EXPERTISE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(5, k -> new ArrayList<>())
                                                .add(new ClassFeature(5, ClassFeatureType.FONT_OF_INSPIRATION,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(10, k -> new ArrayList<>())
                                                .add(new ClassFeature(10, ClassFeatureType.EXPERTISE,
                                                                Collections.emptyList()));
                        }

                        // Druid features
                        if (cls == CharacterClass.DRUID) {
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.WILD_SHAPE_LVL2,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(4, k -> new ArrayList<>())
                                                .add(new ClassFeature(4, ClassFeatureType.WILD_SHAPE_LVL4,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(6, k -> new ArrayList<>())
                                                .add(new ClassFeature(6, ClassFeatureType.WILD_SHAPE_LVL6,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(8, k -> new ArrayList<>())
                                                .add(new ClassFeature(8, ClassFeatureType.WILD_SHAPE_LVL8,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(10, k -> new ArrayList<>())
                                                .add(new ClassFeature(10, ClassFeatureType.WILD_SHAPE_LVL10,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.DRUIDIC,
                                                                Collections.emptyList()));
                        }
                        
                        if (cls == CharacterClass.WIZARD) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.ARCANE_RECOVERY,
                                                                Collections.emptyList()));
                        }

                        if (cls == CharacterClass.SORCERER) {
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.FONT_OF_MAGIC_CONVERT,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.FONT_OF_MAGIC_CREATE,
                                                                Collections.emptyList()));
                        }

                        // Фикс отсутствия умений жреца в реестре.
                        // Причина бага: Особенности жреца (Божественный канал и Уничтожение нежити) не были добавлены в дерево прокачки.
                        // Решение: Регистрируем CHANNEL_DIVINITY и TURN_UNDEAD на 2-м уровне жреца, а DESTROY_UNDEAD на 5-м уровне.
                        if (cls == CharacterClass.CLERIC) {
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.CHANNEL_DIVINITY,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.TURN_UNDEAD,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(5, k -> new ArrayList<>())
                                                .add(new ClassFeature(5, ClassFeatureType.DESTROY_UNDEAD,
                                                                Collections.emptyList()));
                                // ДОБАВЛЕНИЕ ФИТЧИ: Улучшение Уничтожения нежити (CR 3) на 8 уровне жреца.
                                // Причина: Ранее улучшение Уничтожения нежити до CR 3 на 8 уровне отсутствовало на дорожной карте.
                                // Решение: Добавлена регистрация DESTROY_UNDEAD_CR3 на 8 уровне.
                                levelMap.computeIfAbsent(8, k -> new ArrayList<>())
                                                .add(new ClassFeature(8, ClassFeatureType.DESTROY_UNDEAD_CR3,
                                                                Collections.emptyList()));
                        }

                        // 5. Barbarian features (Unarmored Defense, Danger Sense, Fast Movement, Brutal
                        // Critical)
                        if (cls == CharacterClass.BARBARIAN) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.UNARMORED_DEFENSE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.DANGER_SENSE,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.RECKLESS_ATTACK,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(5, k -> new ArrayList<>())
                                                .add(new ClassFeature(5, ClassFeatureType.FAST_MOVEMENT,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(9, k -> new ArrayList<>())
                                                .add(new ClassFeature(9, ClassFeatureType.BRUTAL_CRITICAL,
                                                                Collections.emptyList()));
                        }

                        // 6. Ranger features (Natural Explorer, Land's Stride)
                        if (cls == CharacterClass.RANGER) {
                                levelMap.computeIfAbsent(1, k -> new ArrayList<>())
                                                .add(new ClassFeature(1, ClassFeatureType.NATURAL_EXPLORER,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(8, k -> new ArrayList<>())
                                                .add(new ClassFeature(8, ClassFeatureType.LANDS_STRIDE,
                                                                Collections.emptyList()));
                        }

                        // 7. Warlock features (Eldritch Invocations)
                        if (cls == CharacterClass.WARLOCK) {
                                levelMap.computeIfAbsent(2, k -> new ArrayList<>())
                                                .add(new ClassFeature(2, ClassFeatureType.ELDRITCH_INVOCATIONS,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(5, k -> new ArrayList<>())
                                                .add(new ClassFeature(5, ClassFeatureType.ELDRITCH_INVOCATIONS,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(7, k -> new ArrayList<>())
                                                .add(new ClassFeature(7, ClassFeatureType.ELDRITCH_INVOCATIONS,
                                                                Collections.emptyList()));
                                levelMap.computeIfAbsent(9, k -> new ArrayList<>())
                                                .add(new ClassFeature(9, ClassFeatureType.ELDRITCH_INVOCATIONS,
                                                                Collections.emptyList()));
                        }

                        FEATURES.put(cls, levelMap);
                }
        }

        public static List<String> getSubclassesForClass(CharacterClass cls) {
                return switch (cls) {
                        case BARD -> List.of(SubclassIdentifiers.COLLEGE_OF_VALOR, SubclassIdentifiers.COLLEGE_OF_LORE);
                        case BARBARIAN -> List.of(SubclassIdentifiers.BERSERKER, SubclassIdentifiers.TOTEM_WARRIOR);
                        case WARRIOR -> List.of(SubclassIdentifiers.BATTLE_MASTER, SubclassIdentifiers.ELDRITCH_KNIGHT, SubclassIdentifiers.CHAMPION);
                        case WIZARD -> List.of(
                                        SubclassIdentifiers.SCHOOL_OF_EVOCATION, SubclassIdentifiers.SCHOOL_OF_CONJURATION, SubclassIdentifiers.SCHOOL_OF_ILLUSION, SubclassIdentifiers.SCHOOL_OF_NECROMANCY,
                                        SubclassIdentifiers.SCHOOL_OF_ABJURATION, SubclassIdentifiers.SCHOOL_OF_ENCHANTMENT, SubclassIdentifiers.SCHOOL_OF_TRANSMUTATION,
                                        SubclassIdentifiers.SCHOOL_OF_DIVINATION);
                        case DRUID -> List.of(SubclassIdentifiers.CIRCLE_OF_LAND, SubclassIdentifiers.CIRCLE_OF_MOON);
                        case CLERIC -> List.of(
                                        SubclassIdentifiers.TEMPEST_DOMAIN, SubclassIdentifiers.WAR_DOMAIN, SubclassIdentifiers.LIFE_DOMAIN, SubclassIdentifiers.KNOWLEDGE_DOMAIN,
                                        SubclassIdentifiers.TRICKERY_DOMAIN, SubclassIdentifiers.NATURE_DOMAIN, SubclassIdentifiers.LIGHT_DOMAIN);
                        case WARLOCK -> List.of(SubclassIdentifiers.ARCHFEY_PATRON, SubclassIdentifiers.FIEND_PATRON, SubclassIdentifiers.GREAT_OLD_ONE_PATRON);
                        case PALADIN -> List.of(SubclassIdentifiers.OATH_OF_DEVOTION, SubclassIdentifiers.OATH_OF_ANCIENTS, SubclassIdentifiers.OATH_OF_VENGEANCE);
                        case ROGUE -> List.of(SubclassIdentifiers.THIEF, SubclassIdentifiers.ASSASSIN, SubclassIdentifiers.ARCANE_TRICKSTER);
                        case RANGER -> List.of(SubclassIdentifiers.HUNTER, SubclassIdentifiers.BEAST_MASTER);
                        case SORCERER -> List.of(SubclassIdentifiers.DRACONIC_BLOODLINE, SubclassIdentifiers.WILD_MAGIC);
                };
        }

        public static int getSubclassUnlockLevel(CharacterClass cls) {
                return switch (cls) {
                        case CLERIC, WARLOCK, SORCERER -> 1;
                        case DRUID, WIZARD -> 2;
                        default -> 3; // BARD, BARBARIAN, WARRIOR, PALADIN, ROGUE, RANGER -> 3
                };
        }

        /**
         * Возвращает список особенностей класса для заданного уровня.
         */
        public static List<ClassFeature> getFeaturesForLevel(CharacterClass cls, int level) {
                Map<Integer, List<ClassFeature>> classMap = FEATURES.get(cls);
                if (classMap == null)
                        return Collections.emptyList();
                return classMap.getOrDefault(level, Collections.emptyList());
        }

        public static List<ClassFeature> getFeaturesForLevel(CharacterClass cls, int level, String subclass) {
                List<ClassFeature> list = new ArrayList<>(getFeaturesForLevel(cls, level));
                if (subclass != null && !subclass.isEmpty()) {
                        Map<Integer, List<ClassFeature>> subMap = SUBCLASS_FEATURES.get(subclass);
                        if (subMap != null) {
                                List<ClassFeature> subFeatures = subMap.get(level);
                                if (subFeatures != null) {
                                        list.addAll(subFeatures);
                                }
                        }
                }
                return list;
        }

        // ФИКС БАГА: Просадка FPS на экране ProgressionRoadmapScreen.
        // Причина бага: Использование рефлексии в цикле рендеринга для доступа к приватной мапе SUBCLASS_FEATURES приводило к сильному падению производительности.
        // Решение: Добавлен этот прямой публичный метод получения особенностей подкласса.
        public static List<ClassFeature> getSubclassFeaturesForLevel(String subclass, int level) {
                if (subclass != null && !subclass.isEmpty()) {
                        Map<Integer, List<ClassFeature>> subMap = SUBCLASS_FEATURES.get(subclass);
                        if (subMap != null) {
                                List<ClassFeature> subFeatures = subMap.get(level);
                                if (subFeatures != null) {
                                        return subFeatures;
                                }
                        }
                }
                return Collections.emptyList();
        }

        /**
         * Подсчитывает суммарное количество Ability Score Improvements (ASI),
         * которое персонаж данного класса должен получить к заданному уровню.
         */
        public static int getExpectedASICount(CharacterClass cls, int level) {
                int count = 0;
                for (int l = 1; l <= level; l++) {
                        for (ClassFeature f : getFeaturesForLevel(cls, l)) {
                                if (f.getType() == ClassFeatureType.ABILITY_SCORE_IMPROVEMENT) {
                                        count++;
                                }
                        }
                }
                return count;
        }

        /**
         * Возвращает особенность выбора подкласса для заданного уровня, если она
         * существует.
         */
        public static ClassFeature getSubclassSelectionFeature(CharacterClass cls, int level) {
                for (ClassFeature f : getFeaturesForLevel(cls, level)) {
                        if (f.getType() == ClassFeatureType.SUBCLASS_SELECTION) {
                                return f;
                        }
                }
                return null;
        }

        public static int getExpectedExpertiseCount(CharacterClass cls, int level) {
                int count = 0;
                if (cls == CharacterClass.ROGUE) {
                        if (level >= 1)
                                count += 2;
                        if (level >= 6)
                                count += 2;
                }
                if (cls == CharacterClass.BARD) {
                        if (level >= 3)
                                count += 2;
                        if (level >= 10)
                                count += 2;
                }
                return count;
        }
}
