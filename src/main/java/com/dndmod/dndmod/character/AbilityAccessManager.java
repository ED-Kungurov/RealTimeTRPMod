package com.dndmod.dndmod.character;

import com.dndmod.dndmod.spell.Maneuver;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.spell.MetamagicRegistry;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenManeuver;

import java.util.Collection;

/**
 * Единый менеджер проверки доступа персонажа к заклинаниям, способностям и метамагии.
 * Устраняет хардкод и дублирование проверок между GUI (SpellbookScreen), сетевыми пакетами (CastSpellPacket) и экраном прокачки (LevelUpScreen).
 */
public class AbilityAccessManager {

    public static boolean isAbilityAvailable(CharacterData data, String abilityId) {
        if (data == null || !data.isCharacterCreated()) {
            return false;
        }
        return isAbilityAvailable(
                data.getCharacterClass(),
                data.getCharacterSubclass(),
                data.getLevel(),
                abilityId,
                data.getKnownSpells(),
                data.getKnownCantrips(),
                data.getChosenMetamagic(),
                data.getEldritchInvocations(),
                data.getCharacterRace(),
                data.getCharacterSubrace(),
                data.getSubclassOption(),
                data.getDragonAncestry(),
                data.getDiscoveredConjurationItems()
        );
    }

    public static boolean isAbilityKnown(CharacterData data, String abilityId) {
        if (data == null || !data.isCharacterCreated()) {
            return false;
        }
        return isAbilityKnown(
                data.getCharacterClass(),
                data.getCharacterSubclass(),
                data.getLevel(),
                abilityId,
                data.getKnownSpells(),
                data.getKnownCantrips(),
                data.getChosenMetamagic(),
                data.getEldritchInvocations(),
                data.getCharacterRace(),
                data.getCharacterSubrace(),
                data.getSubclassOption(),
                data.getDragonAncestry(),
                data.getDiscoveredConjurationItems()
        );
    }

    /**
     * Проверяет, доступно ли умение/заклинание/метамагия для данного персонажа (обратно совместимая перегрузка).
     */
    public static boolean isAbilityAvailable(CharacterClass cls, String subclass, int level, String abilityId,
                                            Collection<String> knownSpells, Collection<String> knownCantrips,
                                            Collection<String> chosenMetamagic, Collection<String> eldritchInvocations,
                                            CharacterRace race) {
        return isAbilityAvailable(cls, subclass, level, abilityId, knownSpells, knownCantrips,
                chosenMetamagic, eldritchInvocations, race, null, "", "");
    }

    /**
     * Полная проверка доступности способности с учётом подрасы, опции подкласса и драконьего наследия.
     */
    public static boolean isAbilityAvailable(CharacterClass cls, String subclass, int level, String abilityId,
                                            Collection<String> knownSpells, Collection<String> knownCantrips,
                                            Collection<String> chosenMetamagic, Collection<String> eldritchInvocations,
                                            CharacterRace race, CharacterSubrace subrace,
                                            String subclassOption, String dragonAncestry) {
        return isAbilityAvailable(cls, subclass, level, abilityId, knownSpells, knownCantrips,
                chosenMetamagic, eldritchInvocations, race, subrace, subclassOption, dragonAncestry, null);
    }

    public static boolean isAbilityAvailable(CharacterClass cls, String subclass, int level, String abilityId,
                                            Collection<String> knownSpells, Collection<String> knownCantrips,
                                            Collection<String> chosenMetamagic, Collection<String> eldritchInvocations,
                                            CharacterRace race, CharacterSubrace subrace,
                                            String subclassOption, String dragonAncestry,
                                            Collection<String> discoveredConjurationItems) {
        if (cls == null || abilityId == null || abilityId.isEmpty()) {
            return false;
        }
        // Малый вызов: каждый предмет открывается только после того, как игрок хоть раз держал обычную версию в инвентаре.
        String requiredConjItem = WizardSchoolMechanicsManager.getRequiredVanillaItemForMinorConjuration(abilityId);
        if (requiredConjItem != null
                && (discoveredConjurationItems == null || !discoveredConjurationItems.contains(requiredConjItem))) {
            return false;
        }

        // 1. Метамагия: доступна Чародею на 3+ уровне (или если добавлена в chosenMetamagic)
        if (MetamagicRegistry.isMetamagic(abilityId)) {
            return (cls == CharacterClass.SORCERER && level >= 3)
                    || (chosenMetamagic != null && chosenMetamagic.contains(abilityId));
        }

        // 2. Ограничение расового дыхания дракона
        if ("dragon_breath".equals(abilityId) && race != CharacterRace.DRAGONBORN) {
            return false;
        }

        // 3. Специфические классовые и подклассовые активные особенности
        if ("druid_recovery".equals(abilityId)) {
            return cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_MOON.equals(subclass) && level >= 2;
        }
        if ("second_wind".equals(abilityId)) {
            return cls == CharacterClass.WARRIOR && level >= 1;
        }
        if ("action_surge".equals(abilityId)) {
            return cls == CharacterClass.WARRIOR && level >= 2;
        }
        if ("indomitable".equals(abilityId)) {
            return cls == CharacterClass.WARRIOR && level >= 9;
        }
        if ("eldritch_strike".equals(abilityId)) {
            return cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass) && level >= 10;
        }
        if ("uncanny_dodge".equals(abilityId)) {
            return cls == CharacterClass.ROGUE && level >= 5;
        }
        if ("cutting_words".equals(abilityId)) {
            return cls == CharacterClass.BARD && SubclassIdentifiers.COLLEGE_OF_LORE.equals(subclass) && level >= 3;
        }
        if ("tides_of_chaos".equals(abilityId)) {
            return cls == CharacterClass.SORCERER && SubclassIdentifiers.WILD_MAGIC.equals(subclass) && level >= 1;
        }
        if ("elemental_affinity".equals(abilityId)) {
            return cls == CharacterClass.SORCERER && SubclassIdentifiers.DRACONIC_BLOODLINE.equals(subclass) && level >= 6;
        }
        if ("frenzy".equals(abilityId)) {
            return cls == CharacterClass.BARBARIAN && SubclassIdentifiers.BERSERKER.equals(subclass) && level >= 3;
        }
        if ("phantom_eyes".equals(abilityId)) {
            // БАГФИКС: Ранее «Призрачный взор» (phantom_eyes) выдавался всем варварам с 6-го уровня.
            // ПРИЧИНА СБОЯ: В проверке отсутствовало условие подкласса TOTEM_WARRIOR и опции aspect_eagle.
            return cls == CharacterClass.BARBARIAN
                    && SubclassIdentifiers.TOTEM_WARRIOR.equals(subclass)
                    && level >= 6
                    && hasSubclassOptionStr(subclassOption, "aspect_eagle");
        }
        if ("beast_sense".equals(abilityId)
                && cls == CharacterClass.BARBARIAN
                && SubclassIdentifiers.TOTEM_WARRIOR.equals(subclass)
                && level >= 3) {
            return true;
        }
        if ("spirit_walker".equals(abilityId)) {
            return cls == CharacterClass.BARBARIAN
                    && SubclassIdentifiers.TOTEM_WARRIOR.equals(subclass)
                    && level >= 10;
        }
        if ("war_magic_attack".equals(abilityId)) {
            return cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass) && level >= 7;
        }
        if ("sacred_weapon".equals(abilityId) || "turn_the_unholy".equals(abilityId)) {
            return cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_DEVOTION.equals(subclass) && level >= 3;
        }
        if ("natures_wrath".equals(abilityId) || "turn_the_faithless".equals(abilityId)) {
            return cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_ANCIENTS.equals(subclass) && level >= 3;
        }
        if ("abjure_enemy".equals(abilityId) || "vow_of_enmity".equals(abilityId)) {
            return cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_VENGEANCE.equals(subclass) && level >= 3;
        }

        if ("war_priest_attack".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.WAR_DOMAIN.equals(subclass) && level >= 1;
        }
        if ("guided_strike".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.WAR_DOMAIN.equals(subclass) && level >= 2;
        }
        if ("preserve_life".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.LIFE_DOMAIN.equals(subclass) && level >= 2;
        }
        if ("blessing_of_the_trickster".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.TRICKERY_DOMAIN.equals(subclass) && level >= 1;
        }
        if ("invoke_duplicity".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.TRICKERY_DOMAIN.equals(subclass) && level >= 2;
        }
        if ("cloak_of_shadows".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.TRICKERY_DOMAIN.equals(subclass) && level >= 6;
        }
        if ("projected_ward".equals(abilityId)) {
            return cls == CharacterClass.WIZARD && SubclassIdentifiers.SCHOOL_OF_ABJURATION.equals(subclass) && level >= 6;
        }
        if ("war_gods_blessing".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.WAR_DOMAIN.equals(subclass) && level >= 6;
        }
        if ("nature_cleric_proficiencies".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.NATURE_DOMAIN.equals(subclass) && level >= 1;
        }
        if ("charm_animals_and_plants".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.NATURE_DOMAIN.equals(subclass) && level >= 2;
        }
        if ("radiance_of_the_dawn".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && SubclassIdentifiers.LIGHT_DOMAIN.equals(subclass) && level >= 2;
        }
        if ("arcane_recovery".equals(abilityId)) {
            return cls == CharacterClass.WIZARD && level >= 1;
        }
        if ("slot_to_sorcery_points".equals(abilityId) || "sorcery_points_to_slot".equals(abilityId)) {
            return cls == CharacterClass.SORCERER && level >= 2;
        }

        // Фикс доступа к заклинанию Изгнание нежити для жреца.
        // Причина бага: из-за отсутствия проверки в AbilityAccessManager жрец не мог получить доступ к turn_undead.
        // Решение: Разрешаем доступ к "turn_undead" для класса CLERIC начиная со 2-го уровня.
        if ("turn_undead".equals(abilityId)) {
            return cls == CharacterClass.CLERIC && level >= 2;
        }

        // Wild Shape & Revert Form
        if ("wild_shape".equals(abilityId) || "revert_form".equals(abilityId)) {
            return cls == CharacterClass.DRUID && level >= 2;
        }
        if (com.dndmod.dndmod.spell.WildShapeFormRegistry.isWildShape(abilityId)) {
            String formId = abilityId.replace("wild_shape_", "");
            com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo info = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(formId);
            if (info != null) {
                if (cls != CharacterClass.DRUID || level < info.requiredLevel()) {
                    return false;
                }
                boolean isMoonOnly = "parrot".equals(formId) || "slime".equals(formId) || "polar_bear".equals(formId) || "breeze".equals(formId) || "blaze".equals(formId);
                if (isMoonOnly && !SubclassIdentifiers.CIRCLE_OF_MOON.equals(subclass)) {
                    return false;
                }
                return true;
            }
        }

        // 4. Проверка боевого приёма или базового заклинания из реестра
        Spell spell = SpellRegistry.getSpell(abilityId);
        if (spell == null) {
            Maneuver maneuver = ManeuverRegistry.getManeuver(abilityId);
            if (maneuver != null) {
                return isManeuverAvailable(cls, subclass, level, abilityId, knownSpells, maneuver,
                        race, subrace, subclassOption, dragonAncestry, eldritchInvocations);
            }
            return false;
        }

        // Data-driven способности (CLASS_ABILITY, RACIAL_ABILITY, PASSIVE_FEATURE, SPELL) проверяем через единый метод isEligibleFor
        if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddPre) {
            boolean eligible = ddPre.isEligibleFor(cls, subclass, level, race, subrace, subclassOption, dragonAncestry, eldritchInvocations);
            if (!eligible) {
                return false;
            }
            if (ddPre.isFeatureLike() || ddPre.isAutoKnown()) {
                return true;
            }
        }

        if ("mage_hand".equals(abilityId) && cls == CharacterClass.ROGUE
                && SubclassIdentifiers.ARCANE_TRICKSTER.equals(subclass) && level >= 3) {
            return true;
        }
        if ("false_life".equals(abilityId) && cls == CharacterClass.WARLOCK && eldritchInvocations != null && eldritchInvocations.contains("fiendish_vigor")) {
            return true;
        }
        if ("one_with_shadows".equals(abilityId) && cls == CharacterClass.WARLOCK && eldritchInvocations != null && eldritchInvocations.contains("one_with_shadows")) {
            return true;
        }

        // Проверяем соответствие класса (с учетом особенностей подклассов вроде Мистического рыцаря)
        boolean allowedByClass = (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell)
                || (spell.getAllowedClasses() != null && spell.getAllowedClasses().contains(cls));
        if (!allowedByClass) {
            if ((cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass)) ||
                (cls == CharacterClass.ROGUE && SubclassIdentifiers.ARCANE_TRICKSTER.equals(subclass))) {
                if (level >= 3 && spell.getAllowedClasses() != null && spell.getAllowedClasses().contains(CharacterClass.WIZARD)) {
                    allowedByClass = true;
                }
            }
            if (spell.getId().equals("thunderwave") && cls == CharacterClass.CLERIC && SubclassIdentifiers.TEMPEST_DOMAIN.equals(subclass)) {
                allowedByClass = true;
            }
            if (spell.getId().equals("invisibility") && cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) {
                allowedByClass = true;
            }
            if (spell.getId().equals("spider_climb") && cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) {
                allowedByClass = true;
            }
            if (spell.getId().equals("scorching_ray")) {
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.LIGHT_DOMAIN.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.WARLOCK && SubclassIdentifiers.FIEND_PATRON.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("lightning_bolt") && cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) {
                allowedByClass = true;
            }
            if (spell.getId().equals("spirit_guardians") && cls == CharacterClass.CLERIC && SubclassIdentifiers.WAR_DOMAIN.equals(subclass)) {
                allowedByClass = true;
            }
            if (spell.getId().equals("greater_invisibility")) {
                if (cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.WARLOCK && SubclassIdentifiers.ARCHFEY_PATRON.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("stoneskin")) {
                if (cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.WAR_DOMAIN.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_ANCIENTS.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("moonbeam")) {
                if (cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_ANCIENTS.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("beacon_of_hope")) {
                if (cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_DEVOTION.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("crusaders_mantle")) {
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.WAR_DOMAIN.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("water_breathing")) {
                if (cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("vampiric_touch")) {
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.DEATH_DOMAIN.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("gaseous_form")) {
                if (cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("ice_storm")) {
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.TEMPEST_DOMAIN.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_ANCIENTS.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("cone_of_cold") && cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) {
                allowedByClass = true;
            }
            if (spell.getId().equals("false_life") && cls == CharacterClass.WARLOCK && eldritchInvocations != null && eldritchInvocations.contains("fiendish_vigor")) {
                allowedByClass = true;
            }
            if (spell.getId().equals("one_with_shadows") && cls == CharacterClass.WARLOCK && eldritchInvocations != null && eldritchInvocations.contains("one_with_shadows")) {
                allowedByClass = true;
            }

            // ФИКС БАГА: Жрецы домена обмана не получали доступ к Превращению (Polymorph).
            // ПРИЧИНА СБОЯ: В AbilityAccessManager отсутствовало правило, разрешающее CLERIC с TRICKERY_DOMAIN выбирать polymorph.
            // Также Перевёртыш (Школа Преобразования, 10 ур.) автоматически даёт доступ к polymorph.
            if (spell.getId().equals("polymorph")) {
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.TRICKERY_DOMAIN.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.WIZARD && SubclassIdentifiers.SCHOOL_OF_TRANSMUTATION.equals(subclass) && level >= 10) {
                    return true;
                }
            }

            // ФИКС БАГА: Друиды круга земли и жрецы домена смерти не получали доступ к Усыханию (Blight).
            // ПРИЧИНА СБОЯ: В AbilityAccessManager отсутствовало правило, разрешающее DRUID (CIRCLE_OF_LAND) и CLERIC (DEATH_DOMAIN) выбирать blight.
            if (spell.getId().equals("blight")) {
                if (cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.DEATH_DOMAIN.equals(subclass)) allowedByClass = true;
            }

            // ФИКС ДОСТУПА К ЗАКЛИНАНИЯМ: Огненный и Ледяной щит доступны колдунам с покровителем Исчадие.
            // ПРИЧИНА СБОЯ: По умолчанию заклинания прописаны только для волшебника, колдунам нужен доступ через подкласс FIEND_PATRON.
            if (spell.getId().equals("fire_shield") || spell.getId().equals("ice_shield")) {
                if (cls == CharacterClass.WARLOCK && SubclassIdentifiers.FIEND_PATRON.equals(subclass)) allowedByClass = true;
            }
            if (spell.getId().equals("freedom_of_movement")) {
                if (cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.PALADIN && SubclassIdentifiers.OATH_OF_DEVOTION.equals(subclass)) allowedByClass = true;
                if (cls == CharacterClass.CLERIC && SubclassIdentifiers.WAR_DOMAIN.equals(subclass)) allowedByClass = true;
            }
        }

        if (!allowedByClass) {
            if (RacialTraitsHelper.isRacialInnateSpell(subrace, level, abilityId)) {
                return true;
            }
            // Дополнительные тайны магии (Коллегия знаний барда, 6 ур.): любые изученные заклинания до 3-го уровня.
            if (cls == CharacterClass.BARD && SubclassIdentifiers.COLLEGE_OF_LORE.equals(subclass) && level >= 6 && spell.getLevel() <= 3) {
                boolean isKnownSecret = SpellSelectionRules.isCantrip(spell)
                        ? (knownCantrips != null && knownCantrips.contains(spell.getId()))
                        : (knownSpells != null && knownSpells.contains(spell.getId()));
                if (isKnownSecret) {
                    return true;
                }
            }
            return false;
        }

        // 5. Проверка изученности (Known Spells / Known Cantrips)
        if (RacialTraitsHelper.isRacialInnateSpell(subrace, level, abilityId)) {
            return true;
        }
        boolean isAbilityGroup = spell instanceof com.dndmod.dndmod.spell.FeatureSpell;
        if (SpellSelectionRules.isCantrip(spell)) {
            if ("light".equals(spell.getId()) && cls == CharacterClass.CLERIC && SubclassIdentifiers.LIGHT_DOMAIN.equals(subclass)) {
                return true;
            }
            int cantripQuota = SpellSelectionRules.getKnownCantripsQuota(cls, subclass, level);
            if (cantripQuota == 0) {
                return false;
            }
            if (cantripQuota > 0 && (knownCantrips == null || !knownCantrips.contains(spell.getId()))) {
                return false;
            }
        } else if (spell.getLevel() > 0 && !isAbilityGroup) {
            int knownQuota = SpellSelectionRules.getKnownSpellsQuota(cls, subclass, level);
            if (knownQuota == 0) {
                return false;
            }
            if (knownQuota > 0 && (knownSpells == null || !knownSpells.contains(spell.getId()))) {
                return false;
            }
        }

        return true;
    }

    /**
     * Проверяет, изучена/получена ли способность (обратно совместимая перегрузка).
     */
    public static boolean isAbilityKnown(CharacterClass cls, String subclass, int level, String abilityId,
                                         Collection<String> knownSpells, Collection<String> knownCantrips,
                                         Collection<String> chosenMetamagic, Collection<String> eldritchInvocations,
                                         CharacterRace race) {
        return isAbilityKnown(cls, subclass, level, abilityId, knownSpells, knownCantrips,
                chosenMetamagic, eldritchInvocations, race, null, "", "");
    }

    /**
     * Полная проверка изученности/получения способности перед применением (CastSpellPacket).
     */
    public static boolean isAbilityKnown(CharacterClass cls, String subclass, int level, String abilityId,
                                         Collection<String> knownSpells, Collection<String> knownCantrips,
                                         Collection<String> chosenMetamagic, Collection<String> eldritchInvocations,
                                         CharacterRace race, CharacterSubrace subrace,
                                         String subclassOption, String dragonAncestry) {
        return isAbilityKnown(cls, subclass, level, abilityId, knownSpells, knownCantrips,
                chosenMetamagic, eldritchInvocations, race, subrace, subclassOption, dragonAncestry, null);
    }

    public static boolean isAbilityKnown(CharacterClass cls, String subclass, int level, String abilityId,
                                         Collection<String> knownSpells, Collection<String> knownCantrips,
                                         Collection<String> chosenMetamagic, Collection<String> eldritchInvocations,
                                         CharacterRace race, CharacterSubrace subrace,
                                         String subclassOption, String dragonAncestry,
                                         Collection<String> discoveredConjurationItems) {
        if (abilityId == null || abilityId.isEmpty()) {
            return false;
        }
        // Малый вызов: запрещаем применение ещё не открытого предмета даже при прямом вызове пакета.
        String requiredConjItem = WizardSchoolMechanicsManager.getRequiredVanillaItemForMinorConjuration(abilityId);
        if (requiredConjItem != null
                && (discoveredConjurationItems == null || !discoveredConjurationItems.contains(requiredConjItem))) {
            return false;
        }

        // 1. Расовые ограничения
        if ("dragon_breath".equals(abilityId) && race != CharacterRace.DRAGONBORN) {
            return false;
        }

        // 2. Метамагия (единое правило с isAbilityAvailable)
        if (MetamagicRegistry.isMetamagic(abilityId)) {
            return (cls == CharacterClass.SORCERER && level >= 3)
                    || (chosenMetamagic != null && chosenMetamagic.contains(abilityId));
        }

        // 3. Eldritch Invocations
        if ("false_life".equals(abilityId) && eldritchInvocations != null && eldritchInvocations.contains("fiendish_vigor")) {
            return true;
        }
        if ("one_with_shadows".equals(abilityId) && eldritchInvocations != null && eldritchInvocations.contains("one_with_shadows")) {
            return true;
        }

        // 4. Заклинания/умения из реестра
        Spell spell = SpellRegistry.getSpell(abilityId);
        if (spell == null) {
            Maneuver maneuver = ManeuverRegistry.getManeuver(abilityId);
            if (maneuver != null) {
                return isManeuverAvailable(cls, subclass, level, abilityId, knownSpells, maneuver,
                        race, subrace, subclassOption, dragonAncestry, eldritchInvocations);
            }
            return false;
        }

        // FeatureSpell — проверяем доступность конкретной классовой/подклассовой способности через единый источник истины
        if (spell instanceof com.dndmod.dndmod.spell.FeatureSpell) {
            return isAbilityAvailable(cls, subclass, level, abilityId,
                    knownSpells, knownCantrips, chosenMetamagic, eldritchInvocations,
                    race, subrace, subclassOption, dragonAncestry);
        }

        if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddSpell
                && !ddSpell.getPairedParentSpellId().isEmpty()) {
            return isAbilityKnown(cls, subclass, level, ddSpell.getPairedParentSpellId(),
                    knownSpells, knownCantrips, chosenMetamagic, eldritchInvocations,
                    race, subrace, subclassOption, dragonAncestry);
        }

        if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddSpell
                && (ddSpell.isFeatureLike() || ddSpell.isAutoKnown())) {
            return ddSpell.isEligibleFor(cls, subclass, level, race, subrace, subclassOption, dragonAncestry, eldritchInvocations);
        }

        // Врождённые заклинания расы/подрасы (Дьявольское наследие, Магия дроу)
        if (RacialTraitsHelper.isRacialInnateSpell(subrace, level, abilityId)) {
            return true;
        }

        // Искатель духов (Тотемный воин, 3 ур.): ритуальное «Животные чувства».
        if ("beast_sense".equals(abilityId)
                && cls == CharacterClass.BARBARIAN
                && SubclassIdentifiers.TOTEM_WARRIOR.equals(subclass)
                && level >= 3) {
            return true;
        }
        if ("spirit_walker".equals(abilityId)) {
            return cls == CharacterClass.BARBARIAN
                    && SubclassIdentifiers.TOTEM_WARRIOR.equals(subclass)
                    && level >= 10;
        }

        // Перевёртыш (Школа Преобразования, 10 ур.): «Превращение» всегда в книге заклинаний.
        if ("polymorph".equals(abilityId)
                && cls == CharacterClass.WIZARD
                && SubclassIdentifiers.SCHOOL_OF_TRANSMUTATION.equals(subclass)
                && level >= 10) {
            return true;
        }

        // Для обычных заклинаний и заговоров проверяем, что они изучены и квота > 0 (или -1 для подготавливающих классов)
        if (SpellSelectionRules.isCantrip(spell)) {
            if ("light".equals(spell.getId()) && cls == CharacterClass.CLERIC && SubclassIdentifiers.LIGHT_DOMAIN.equals(subclass)) {
                return true;
            }
            int cantripQuota = SpellSelectionRules.getKnownCantripsQuota(cls, subclass, level);
            if (cantripQuota == 0) {
                return false;
            }
            if (cantripQuota > 0) {
                return knownCantrips != null && knownCantrips.contains(spell.getId());
            }
        } else if (spell.getLevel() > 0) {
            int knownQuota = SpellSelectionRules.getKnownSpellsQuota(cls, subclass, level);
            if (knownQuota == 0) {
                return false;
            }
            if (knownQuota > 0) {
                return knownSpells != null && knownSpells.contains(spell.getId());
            }
        }

        return true;
    }

    private static boolean hasSubclassOptionStr(String options, String target) {
        if (options == null || options.isEmpty() || target == null || target.isEmpty()) {
            return false;
        }
        for (String s : options.split(",")) {
            if (target.equals(s.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Проверяет, обладает ли класс/персонаж умением «Ритуальное колдовство» (PHB 5e).
     * Доступно только Барду, Жрецу, Друиду и Волшебнику.
     */
    public static boolean hasRitualCasting(CharacterClass cls) {
        return cls == CharacterClass.BARD
                || cls == CharacterClass.CLERIC
                || cls == CharacterClass.DRUID
                || cls == CharacterClass.WIZARD;
    }

    public static boolean hasRitualCasting(CharacterData data) {
        return data != null && data.isCharacterCreated() && hasRitualCasting(data.getCharacterClass());
    }

    private static boolean isManeuverAvailable(CharacterClass cls, String subclass, int level, String abilityId,
                                               Collection<String> knownSpells, Maneuver maneuver,
                                               CharacterRace race, CharacterSubrace subrace,
                                               String subclassOption, String dragonAncestry,
                                               Collection<String> eldritchInvocations) {
        if (maneuver instanceof DataDrivenManeuver dd) {
            if (level < dd.getMinLevel()) {
                return false;
            }
            if (dd.isRequiresBattleMaster()) {
                return (cls == CharacterClass.WARRIOR && SubclassIdentifiers.BATTLE_MASTER.equals(subclass)
                        && level >= Math.max(3, dd.getMinLevel()))
                        || (knownSpells != null && knownSpells.contains(abilityId));
            }
            return dd.isEligibleFor(cls, subclass, level, race, subrace, subclassOption, dragonAncestry, eldritchInvocations);
        }
        return (cls == CharacterClass.WARRIOR && SubclassIdentifiers.BATTLE_MASTER.equals(subclass) && level >= 3)
                || (knownSpells != null && knownSpells.contains(abilityId));
    }
}
