package com.dndmod.dndmod.character;

import com.dndmod.dndmod.item.ArmorRegistry;
import com.dndmod.dndmod.item.ArmorType;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Единая серверная валидация и применение ASI / черт (Feats) / компетентности (Expertise)
 * для пакетов {@link com.dndmod.dndmod.network.packet.ApplyASIPacket} и {@link com.dndmod.dndmod.network.packet.LevelUpPacket}.
 */
public final class LevelUpValidator {

    private LevelUpValidator() {
    }

    public static boolean validateAndApplyASI(
            ServerPlayer sp,
            CharacterData data,
            int[] newBase,
            String chosenFeat,
            Collection<String> chosenExpertise,
            int expertiseTargetLevel
    ) {
        if (sp == null || data == null || newBase == null || newBase.length != AbilityType.COUNT) {
            return false;
        }

        int[] currentBase = data.getAbilityScores().getBaseArray();
        int totalDiff = 0;
        for (int i = 0; i < AbilityType.COUNT; i++) {
            AbilityType type = AbilityType.values()[i];
            int diff = newBase[i] - currentBase[i];
            if (diff < 0) {
                return false;
            }
            if (diff > 0) {
                int racialBonus = data.getCharacterSubrace().getTotalBonus(type, data.getAbilityScores().getChosenBonusType());
                if (newBase[i] + racialBonus > 20) {
                    return false;
                }
            }
            totalDiff += diff;
        }

        boolean hasFeatChoice = chosenFeat != null && !chosenFeat.isEmpty() && !"none".equals(chosenFeat);
        int expectedDiff = 2;
        if (hasFeatChoice) {
            expectedDiff = ("lightly_armored".equals(chosenFeat) || "tavern_brawler".equals(chosenFeat)) ? 1 : 0;
        }
        if (totalDiff != expectedDiff) {
            return false;
        }

        if (hasFeatChoice && !isFeatChoiceValid(sp, data, chosenFeat, currentBase, newBase)) {
            return false;
        }

        applyExpertise(data, chosenExpertise, expertiseTargetLevel);

        List<AbilityType> increased = new ArrayList<>();
        for (int i = 0; i < AbilityType.COUNT; i++) {
            AbilityType type = AbilityType.values()[i];
            int diff = newBase[i] - currentBase[i];
            for (int d = 0; d < diff; d++) {
                increased.add(type);
            }
        }
        data.getAsiHistory().addAll(increased);
        data.getAbilityScores().setBaseArray(newBase);
        data.setAppliedASICount(data.getAppliedASICount() + 1);

        if (hasFeatChoice) {
            data.addFeat(chosenFeat);
        }
        return true;
    }

    public static void applyExpertise(CharacterData data, Collection<String> chosenExpertise, int targetLevel) {
        if (data == null || chosenExpertise == null || chosenExpertise.isEmpty()) {
            return;
        }
        int expectedExpertise = ClassFeatureRegistry.getExpectedExpertiseCount(data.getCharacterClass(), targetLevel);
        int needed = expectedExpertise - data.getExpertiseSkills().size();
        if (needed <= 0 || chosenExpertise.size() > needed) {
            return;
        }
        for (String sId : chosenExpertise) {
            Skill skill = Skill.fromId(sId);
            if (skill != null && data.hasProficiency(skill) && !skill.isSavingThrow() && !data.hasExpertise(skill)) {
                data.getExpertiseSkills().add(skill);
            }
        }
    }

    private static boolean isFeatChoiceValid(ServerPlayer sp, CharacterData data, String featId, int[] currentBase, int[] newBase) {
        if (data.hasFeat(featId)) {
            return false;
        }
        return switch (featId) {
            case "lightly_armored" -> {
                if (ArmorRegistry.isProficient(sp, data.getCharacterClass(), ArmorType.LIGHT)) {
                    yield false;
                }
                AbilityType increased = findSingleIncreasedAbility(currentBase, newBase);
                yield increased == AbilityType.STRENGTH || increased == AbilityType.DEXTERITY;
            }
            case "tavern_brawler" -> {
                AbilityType increased = findSingleIncreasedAbility(currentBase, newBase);
                yield increased == AbilityType.STRENGTH || increased == AbilityType.CONSTITUTION;
            }
            case "savage_attacker", "tough", "martial_adept" -> true;
            default -> false;
        };
    }

    private static AbilityType findSingleIncreasedAbility(int[] currentBase, int[] newBase) {
        for (int i = 0; i < AbilityType.COUNT; i++) {
            if (newBase[i] > currentBase[i]) {
                return AbilityType.values()[i];
            }
        }
        return null;
    }
}
