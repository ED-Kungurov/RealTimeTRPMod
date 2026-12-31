package com.dndmod.dndmod.character;

import com.dndmod.dndmod.spell.FeatureSpell;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class SpellSelectionRules {

    // БАГФИКС: DruidRecoverySpell и DivinePunishmentSpell наследуют Spell напрямую и отсутствовали в FEATURE_SPELL_IDS.
    // ПРИЧИНА: Из-за этого они считались обычными заклинаниями 1-го уровня вместо классовых умений и могли попадать в свитки/пулы.
    private static final Set<String> FEATURE_SPELL_IDS = Set.of(
        "rage", "reckless_attack", "frenzy", "frenzy_attack", "phantom_eyes",
        "second_wind", "action_surge", "war_magic_attack",
        "bardic_inspiration", "combat_inspiration",
        "cutting_words", "dash", "indomitable", "eldritch_strike", "uncanny_dodge",
        "rally", "feinting_attack", "dragon_breath", "lay_on_hands", "sacred_weapon",
        "turn_the_unholy", "natures_wrath", "turn_the_faithless", "abjure_enemy",
        "vow_of_enmity", "one_with_shadows", "turn_undead",
        "war_priest_attack", "guided_strike", "war_gods_blessing", "preserve_life", "radiance_of_the_dawn",
        "invoke_duplicity", "blessing_of_the_trickster", "cloak_of_shadows", "charm_animals_and_plants", "arcane_recovery",
        "slot_to_sorcery_points", "sorcery_points_to_slot", "projected_ward",
        "druid_recovery", "divine_punishment"
    );

    /**
     * Maximum known cantrips quota for a class/subclass at a given level.
     */
    public static int getKnownCantripsQuota(CharacterClass cls, String subclass, int level) {
        if (cls == null || level <= 0) return 0;

        if (cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass)) {
            if (level < 3) return 0;
            if (level < 10) return 2;
            return 3;
        }
        if (cls == CharacterClass.ROGUE && SubclassIdentifiers.ARCANE_TRICKSTER.equals(subclass)) {
            if (level < 3) return 0;
            if (level < 10) return 3;
            return 4;
        }
        if (cls == CharacterClass.BARD || cls == CharacterClass.DRUID || cls == CharacterClass.WARLOCK) {
            int base = 2;
            if (level <= 3) base = 2;
            else if (level <= 9) base = 3;
            else base = 4;
            if (cls == CharacterClass.DRUID && SubclassIdentifiers.CIRCLE_OF_LAND.equals(subclass) && level >= 2) {
                base += 1;
            }
            return base;
        }
        if (cls == CharacterClass.CLERIC || cls == CharacterClass.WIZARD) {
            if (level <= 3) return 3;
            if (level <= 9) return 4;
            return 5;
        }
        if (cls == CharacterClass.SORCERER) {
            if (level <= 3) return 4;
            if (level <= 9) return 5;
            return 6;
        }
        return 0;
    }

    /**
     * Maximum known 1st+ level spells quota for a class/subclass at a given level.
     * Returns -1 if the class has NO known spells limit (Group 1: Cleric, Druid, Paladin, Wizard).
     */
    public static int getKnownSpellsQuota(CharacterClass cls, String subclass, int level) {
        if (cls == null || level <= 0) return 0;

        // Group 1: Full class spellbook available up to max slot level
        if (cls == CharacterClass.CLERIC || cls == CharacterClass.DRUID || cls == CharacterClass.PALADIN) {
            return -1;
        }

        if (cls == CharacterClass.WIZARD) {
            return 6 + (level - 1) * 2;
        }

        if (cls == CharacterClass.BARD) {
            if (level == 10) return 14;
            return level + 3;
        }
        if (cls == CharacterClass.WARLOCK) {
            if (level == 10) return 10;
            return level + 1;
        }
        if (cls == CharacterClass.SORCERER) {
            return level + 1;
        }
        if (cls == CharacterClass.RANGER) {
            if (level < 2) return 0;
            if (level == 2) return 2;
            if (level <= 4) return 3;
            if (level <= 6) return 4;
            if (level <= 8) return 5;
            return 6;
        }
        if (cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass)) {
            if (level < 3) return 0;
            if (level == 3) return 3;
            if (level <= 6) return 4;
            if (level == 7) return 5;
            if (level <= 9) return 6;
            return 7;
        }
        if (cls == CharacterClass.ROGUE && SubclassIdentifiers.ARCANE_TRICKSTER.equals(subclass)) {
            if (level < 3) return 0;
            if (level == 3) return 3;
            if (level <= 6) return 4;
            if (level == 7) return 5;
            if (level <= 9) return 6;
            return 7;
        }
        return 0;
    }

    /**
     * Checks if a spell is a cantrip (magical level 0 spell).
     */
    public static boolean isCantrip(Spell spell) {
        if (spell == null || spell.getLevel() != 0) return false;
        if (spell instanceof FeatureSpell) return false;
        if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd && dd.isFeatureLike()) return false;
        return !FEATURE_SPELL_IDS.contains(spell.getId());
    }

    /**
     * Checks if a spell is a class feature or non-magical active ability.
     */
    public static boolean isClassFeatureOrAbility(Spell spell) {
        if (spell == null) return false;
        if (spell instanceof FeatureSpell) return true;
        if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd && dd.isFeatureLike()) return true;
        return FEATURE_SPELL_IDS.contains(spell.getId());
    }

    /**
     * Returns all cantrips eligible for a class/subclass.
     */
    public static List<Spell> getEligibleCantrips(CharacterClass cls, String subclass) {
        List<Spell> list = new ArrayList<>();
        if (cls == null) return list;

        boolean isEldritchKnight = (cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass));
        boolean isArcaneTrickster = (cls == CharacterClass.ROGUE && SubclassIdentifiers.ARCANE_TRICKSTER.equals(subclass));
        CharacterClass poolClass = (isEldritchKnight || isArcaneTrickster) ? CharacterClass.WIZARD : cls;

        for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
            if (isCantrip(spell)) {
                if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd) {
                    if (dd.isAutoKnown()) continue;
                    if (!dd.getAllowedSubclasses().isEmpty() && (subclass == null || !dd.getAllowedSubclasses().contains(subclass))) {
                        continue;
                    }
                }
                if (spell.getAllowedClasses() != null && spell.getAllowedClasses().contains(poolClass)) {
                    list.add(spell);
                }
            }
        }
        list.sort((a, b) -> a.getName().compareTo(b.getName()));
        return list;
    }

    /**
     * Returns all 1st+ level spells eligible for a class/subclass up to maxSlotLevel.
     */
    public static List<Spell> getEligibleSpells(CharacterClass cls, String subclass, int maxSlotLevel) {
        List<Spell> list = new ArrayList<>();
        if (cls == null || maxSlotLevel <= 0) return list;

        boolean isEldritchKnight = (cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass));
        boolean isArcaneTrickster = (cls == CharacterClass.ROGUE && SubclassIdentifiers.ARCANE_TRICKSTER.equals(subclass));
        CharacterClass poolClass = (isEldritchKnight || isArcaneTrickster) ? CharacterClass.WIZARD : cls;

        for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
            int spellLvl = spell.getLevel();
            if (spellLvl > 0 && spellLvl <= maxSlotLevel && !isClassFeatureOrAbility(spell)) {
                if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd) {
                    if (dd.isAutoKnown()) continue;
                    if (!dd.getAllowedSubclasses().isEmpty() && (subclass == null || !dd.getAllowedSubclasses().contains(subclass))) {
                        continue;
                    }
                }
                if (spell.getAllowedClasses() != null && spell.getAllowedClasses().contains(poolClass)) {
                    list.add(spell);
                }
            }
        }
        list.sort((a, b) -> {
            if (a.getLevel() != b.getLevel()) {
                return Integer.compare(a.getLevel(), b.getLevel());
            }
            return a.getName().compareTo(b.getName());
        });
        return list;
    }
}
