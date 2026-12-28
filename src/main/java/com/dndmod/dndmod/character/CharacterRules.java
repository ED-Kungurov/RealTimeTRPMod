package com.dndmod.dndmod.character;

import java.util.Set;

/**
 * Единый источник правил и формул персонажа (ХП, классовые ресурсы, кости превосходства, модификаторы навыков),
 * используемый одновременно сервером ({@link CharacterData}) и клиентом ({@code ClientCharacterData}, {@code LevelUpScreen}).
 */
public final class CharacterRules {

    private CharacterRules() {}

    public static int getHitDieSize(CharacterClass characterClass) {
        if (characterClass == null) return 8;
        return switch (characterClass) {
            case SORCERER, WIZARD -> 6;
            case BARD, DRUID, CLERIC, WARLOCK, ROGUE -> 8;
            case WARRIOR, PALADIN, RANGER -> 10;
            case BARBARIAN -> 12;
        };
    }

    public static int calculateMaxHp(boolean characterCreated, CharacterClass characterClass, String characterSubclass,
                                     int level, int conMod, boolean hasDraconicResilience) {
        return calculateMaxHp(characterCreated, characterClass, characterSubclass, level, conMod, hasDraconicResilience, null);
    }

    /**
     * Вычисляет максимальное здоровье с учётом опциональных бросков кости хитов (режим «Кубы»).
     * На 1-м уровне всегда используется максимум кости хитов + модификатор Телосложения;
     * на уровнях 2..level берётся бросок из rolledHpRolls (либо фиксированное среднее, если броска нет).
     */
    public static int calculateMaxHp(boolean characterCreated, CharacterClass characterClass, String characterSubclass,
                                     int level, int conMod, boolean hasDraconicResilience,
                                     java.util.List<Integer> rolledHpRolls) {
        if (!characterCreated) return 20;

        int lvl1Base = 8;
        int nextLevelBase = 5;
        if (characterClass != null) {
            switch (characterClass) {
                case SORCERER, WIZARD -> {
                    lvl1Base = 6;
                    nextLevelBase = 4;
                }
                case BARD, DRUID, CLERIC, WARLOCK, ROGUE -> {
                    lvl1Base = 8;
                    nextLevelBase = 5;
                }
                case WARRIOR, PALADIN, RANGER -> {
                    lvl1Base = 10;
                    nextLevelBase = 6;
                }
                case BARBARIAN -> {
                    lvl1Base = 12;
                    nextLevelBase = 7;
                }
            }
        }

        int totalHp;
        if (rolledHpRolls != null && !rolledHpRolls.isEmpty()) {
            totalHp = Math.max(1, lvl1Base + conMod);
            for (int lvl = 2; lvl <= level; lvl++) {
                int idx = lvl - 2;
                int dieVal = (idx < rolledHpRolls.size() && rolledHpRolls.get(idx) > 0)
                        ? rolledHpRolls.get(idx)
                        : nextLevelBase;
                totalHp += Math.max(1, dieVal + conMod);
            }
        } else {
            totalHp = (lvl1Base + conMod) + (level - 1) * (nextLevelBase + conMod);
        }
        if (hasDraconicResilience || SubclassIdentifiers.DRACONIC_BLOODLINE.equals(characterSubclass)) {
            totalHp += level;
        }
        return Math.max(1, totalHp);
    }

    public static int getMaxClassResource(CharacterClass characterClass, String characterSubclass,
                                          int level, int chaMod, boolean hasMartialAdept) {
        int baseResource = 0;
        if (characterClass == CharacterClass.BARD) {
            baseResource = Math.max(1, chaMod);
        } else if (characterClass == CharacterClass.BARBARIAN) {
            if (level >= 6) baseResource = 4;
            else if (level >= 3) baseResource = 3;
            else baseResource = 2;
        } else if (characterClass == CharacterClass.DRUID) {
            baseResource = level >= 2 ? 2 : 0;
        } else if (characterClass == CharacterClass.CLERIC) {
            // БАГФИКС: Жрец получал 1 заряд Божественного канала уже на 1-м уровне.
            // ПРИЧИНА: Формула возвращала 1 для всех уровней < 6, хотя по PHB 5e (стр. 58) и ClassFeatureRegistry канал открывается на 2-м уровне.
            baseResource = level >= 6 ? 2 : (level >= 2 ? 1 : 0);
        } else if (characterClass == CharacterClass.SORCERER) {
            if (level == 1) baseResource = 0;
            else if (level == 2) baseResource = 2;
            else baseResource = level;
        } else if (characterClass == CharacterClass.WARRIOR) {
            if (SubclassIdentifiers.BATTLE_MASTER.equals(characterSubclass)) {
                // БАГФИКС: Мастер боевых искусств не получал 5-ю кость превосходства на 7-м уровне.
                // ПРИЧИНА: По PHB 5e (стр. 74) на 7-м уровне запас костей превосходства увеличивается с 4 до 5, а проверка учитывала только level >= 3.
                baseResource = level >= 7 ? 5 : (level >= 3 ? 4 : 0);
            }
        } else if (characterClass == CharacterClass.PALADIN) {
            baseResource = level >= 3 ? 1 : 0;
        } else if (characterClass == CharacterClass.WIZARD) {
            baseResource = (level + 1) / 2;
        }
        return hasMartialAdept ? baseResource + 1 : baseResource;
    }

    public static int getSuperiorityDieSize(CharacterClass characterClass, String characterSubclass, int level) {
        if (characterClass == CharacterClass.WARRIOR && SubclassIdentifiers.BATTLE_MASTER.equals(characterSubclass)) {
            if (level >= 10) return 10;
            if (level >= 3) return 8;
        }
        return 0;
    }

    public static int getNextSuperiorityDieSize(int subclassDieSize, int classResourceCharges, boolean hasMartialAdept) {
        if (hasMartialAdept) {
            if (subclassDieSize > 0) {
                return (classResourceCharges == 1) ? 6 : subclassDieSize;
            }
            return 6;
        }
        return subclassDieSize;
    }

    public static boolean hasProficiency(CharacterClass characterClass, boolean hasBeguilingInfluence,
                                         Set<Skill> skillProficiencies, Skill skill) {
        if (characterClass == CharacterClass.WARLOCK && hasBeguilingInfluence
                && (skill == Skill.DECEPTION || skill == Skill.PERSUASION)) {
            return true;
        }
        return skillProficiencies != null && skillProficiencies.contains(skill);
    }

    public static int getSkillModifier(int abilityMod, int profBonus, boolean isProficient,
                                       boolean isExpertise, boolean hasRemarkableAthlete,
                                       boolean hasJackOfAllTrades, AbilityType skillAbility) {
        int bonus = isProficient ? profBonus : 0;
        if (isExpertise) {
            bonus *= 2;
        }
        if (!isProficient) {
            if (hasRemarkableAthlete
                    && (skillAbility == AbilityType.STRENGTH
                        || skillAbility == AbilityType.DEXTERITY
                        || skillAbility == AbilityType.CONSTITUTION)) {
                bonus = (profBonus + 1) / 2;
            } else if (hasJackOfAllTrades) {
                bonus = profBonus / 2;
            }
        }
        return abilityMod + bonus;
    }

    /**
     * Расовые владения инструментами ремесленника (Single Source of Truth):
     * - Дварфы: инструменты кузнеца.
     * - Скальные гномы: инструменты ремонтника.
     */
    public static Set<ArtisanTool> getRacialArtisanTools(CharacterRace race, CharacterSubrace subrace) {
        java.util.EnumSet<ArtisanTool> tools = java.util.EnumSet.noneOf(ArtisanTool.class);
        if (race == CharacterRace.DWARF) {
            tools.add(ArtisanTool.SMITHS_TOOLS);
        }
        if (subrace == CharacterSubrace.ROCK_GNOME) {
            tools.add(ArtisanTool.TINKERS_TOOLS);
        }
        return tools;
    }

    /**
     * Автоматические владения инструментами (расовые + классовые/подклассовые).
     * - Плут (Убийца, 3 ур.): Инструменты отравителя (Poisoner's Kit).
     */
    public static Set<ArtisanTool> getAutomaticArtisanTools(CharacterRace race, CharacterSubrace subrace,
                                                            CharacterClass cls, String subclass, int level) {
        java.util.EnumSet<ArtisanTool> tools = java.util.EnumSet.copyOf(getRacialArtisanTools(race, subrace));
        if (cls == CharacterClass.ROGUE && SubclassIdentifiers.ASSASSIN.equals(subclass) && level >= 3) {
            tools.add(ArtisanTool.POISONERS_KIT);
        }
        return tools;
    }

    public static Set<ArtisanTool> getEffectiveArtisanTools(CharacterRace race, CharacterSubrace subrace,
                                                            java.util.Collection<ArtisanTool> chosen) {
        return getEffectiveArtisanTools(race, subrace, null, "", 0, chosen);
    }

    public static Set<ArtisanTool> getEffectiveArtisanTools(CharacterRace race, CharacterSubrace subrace,
                                                            CharacterClass cls, String subclass, int level,
                                                            java.util.Collection<ArtisanTool> chosen) {
        java.util.Set<ArtisanTool> effective = new java.util.LinkedHashSet<>(
                getAutomaticArtisanTools(race, subrace, cls, subclass, level));
        if (chosen != null) {
            effective.addAll(chosen);
        }
        return effective;
    }

    public static boolean hasArtisanTool(CharacterRace race, CharacterSubrace subrace,
                                         java.util.Collection<ArtisanTool> chosen, ArtisanTool tool) {
        return hasArtisanTool(race, subrace, null, "", 0, chosen, tool);
    }

    public static boolean hasArtisanTool(CharacterRace race, CharacterSubrace subrace,
                                         CharacterClass cls, String subclass, int level,
                                         java.util.Collection<ArtisanTool> chosen, ArtisanTool tool) {
        if (tool == null) return false;
        if (getAutomaticArtisanTools(race, subrace, cls, subclass, level).contains(tool)) return true;
        return chosen != null && chosen.contains(tool);
    }
}
