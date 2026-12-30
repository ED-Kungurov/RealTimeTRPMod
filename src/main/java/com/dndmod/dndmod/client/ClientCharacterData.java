package com.dndmod.dndmod.client;

import com.dndmod.dndmod.character.*;

/**
 * Клиентское хранилище данных персонажа для отображения в GUI.
 * Заполняется через {@link com.dndmod.dndmod.network.packet.SyncCharacterPacket}.
 */
public class ClientCharacterData {

    public static boolean characterCreated = false;
    public static CharacterClass characterClass = CharacterClass.WARRIOR;
    public static CharacterRace  characterRace  = CharacterRace.HUMAN;
    public static CharacterSubrace characterSubrace = CharacterSubrace.HUMAN_DEFAULT;
    public static String characterName = "";
    public static final AbilityScores abilityScores = new AbilityScores();
    public static int xp = 0;
    public static int level = 1;
    public static final java.util.Set<java.util.UUID> successfulAnalyses = new java.util.HashSet<>();
    public static final java.util.Set<java.util.UUID> failedAnalyses = new java.util.HashSet<>();
    public static final java.util.Set<String> knownLoreItems = new java.util.LinkedHashSet<>();
    public static final java.util.Set<String> discoveredConjurationItems = new java.util.LinkedHashSet<>();
    public static final java.util.Set<ArtisanTool> artisanTools = new java.util.LinkedHashSet<>();
    public static CharacterBackground characterBackground = CharacterBackground.SOLDIER;
    public static final java.util.Set<Skill> skillProficiencies = new java.util.HashSet<>();
    public static final java.util.Set<Skill> expertiseSkills = new java.util.HashSet<>();
    public static int appliedASICount = 0;
    public static String characterSubclass = "";
    public static String fightingStyle = "none";
    public static String fightingStyle2 = "none";
    public static String dragonAncestry = "";
    public static String subclassOption = "";
    public static final java.util.Set<String> feats = new java.util.HashSet<>();
    public static final java.util.Set<String> eldritchInvocations = new java.util.HashSet<>();
    public static final java.util.Set<String> chosenMetamagic = new java.util.HashSet<>();
    public static String activeMetamagic = "";
    public static long activeMetamagicExpiryTick = 0;
    public static final java.util.List<String> knownCantrips = new java.util.ArrayList<>();
    public static final java.util.List<String> knownSpells = new java.util.ArrayList<>();
    public static final int[] currentSpellSlots = new int[6];
    public static int classResourceCharges = 0;
    public static int shortRestsTaken = 0;
    public static boolean isSitting = false;
    public static int bardicInspirationDice = 0;
    public static int combatInspirationDice = 0;
    public static String fiendishResilienceType = "";
    
    public static int thirdEyeState = 0;
    public static final java.util.List<Integer> portentRolls = new java.util.ArrayList<>();
    public static final java.util.List<Integer> rolledHpRolls = new java.util.ArrayList<>();
    public static int pendingHpRollLevel = 0;
    public static int pendingHpRollValue = 0;
    public static int worldGenMode = com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET;
    public static boolean isWorldHost = false;
    public static boolean hasPendingRolledPool = false;
    public static final int[] pendingRolledScores = new int[6];
    public static final int[] pendingRolledDiceFlat = new int[24];
    public static final java.util.List<String> reactionPriorityOrder = new java.util.ArrayList<>();
    public static final java.util.Set<String> disabledReactions = new java.util.HashSet<>();
    
    // Разблокированные статьи обучения (D&D)
    public static final java.util.Set<String> unlockedTutorials = new java.util.HashSet<>();
    
    // Explored chunks for Ranger Natural Explorer map
    public static long[] exploredChunks = new long[0];
    public static net.minecraft.nbt.CompoundTag rangerMarkers = new net.minecraft.nbt.CompoundTag();
    public static net.minecraft.nbt.CompoundTag rangerTrees = new net.minecraft.nbt.CompoundTag();

    // ── Concentration (Hunter's Mark etc.) ──────────────────────────────────
    /** ID of the currently active concentration spell, or "" if none. */
    public static String activeConcentrationSpell = "";
    /** UUID string of the Hunter's Mark target entity, or "" if none / N/A. */
    public static String huntersMarkTargetUuid = "";
    /** UUID string of the Heat Metal target entity, or "" if none / N/A. */
    public static String heatMetalTargetUuid = "";
    /** True when the marked target died and the player may re-mark for free. */
    public static boolean huntersMarkCanRecast = false;

    private static final java.util.EnumSet<ClassFeatureType> cachedFeatures = java.util.EnumSet.noneOf(ClassFeatureType.class);
    private static boolean cachedCreatedFlag = false;
    private static CharacterClass cachedFeatureClass = null;
    private static String cachedFeatureSubclass = null;
    private static int cachedFeatureLevel = -1;

    public static int getClassResourceCharges() {
        return classResourceCharges;
    }

    public static void setClassResourceCharges(int val) {
        classResourceCharges = val;
    }

    public static int getMaxClassResource() {
        return CharacterRules.getMaxClassResource(
                characterClass,
                characterSubclass,
                level,
                getAbilityModifier(AbilityType.CHARISMA),
                hasFeat("martial_adept")
        );
    }

    public static int calculateMaxHp() {
        return CharacterRules.calculateMaxHp(
                characterCreated,
                characterClass,
                characterSubclass,
                level,
                getAbilityModifier(AbilityType.CONSTITUTION),
                hasFeature(ClassFeatureType.DRACONIC_RESILIENCE),
                rolledHpRolls
        );
    }

    public static int getCurrentSpellSlots(int slotLevel) {
        if (slotLevel < 1 || slotLevel > 5) return 0;
        return currentSpellSlots[slotLevel];
    }

    public static void setCurrentSpellSlots(int slotLevel, int val) {
        if (slotLevel >= 1 && slotLevel <= 5) {
            currentSpellSlots[slotLevel] = val;
        }
    }

    public static int getMaxSpellSlots(int slotLevel) {
        if (slotLevel < 1 || slotLevel > 5) return 0;
        return com.dndmod.dndmod.character.CharacterData.getMaxSpellSlots(characterClass, characterSubclass, level)[slotLevel];
    }

    public static boolean hasFeat(String featId) {
        return feats.contains(featId);
    }

    public static boolean hasSubclassOption(String option) {
        if (subclassOption == null || subclassOption.isEmpty()) return false;
        return java.util.Arrays.asList(subclassOption.split(",")).contains(option);
    }

    public static boolean hasFightingStyle(FightingStyle style) {
        return FightingStyle.fromId(fightingStyle) == style || FightingStyle.fromId(fightingStyle2) == style;
    }

    public static boolean hasProficiency(Skill skill) {
        return CharacterRules.hasProficiency(characterClass, eldritchInvocations.contains("beguiling_influence"), skillProficiencies, skill);
    }

    public static boolean hasExpertise(Skill skill) {
        return expertiseSkills.contains(skill);
    }

    public static boolean hasArtisanTool(ArtisanTool tool) {
        return CharacterRules.hasArtisanTool(characterRace, characterSubrace, characterClass, characterSubclass, level, artisanTools, tool);
    }

    public static java.util.Set<ArtisanTool> getEffectiveArtisanTools() {
        return CharacterRules.getEffectiveArtisanTools(characterRace, characterSubrace, characterClass, characterSubclass, level, artisanTools);
    }

    public static int getSuperiorityDieSize() {
        return CharacterRules.getSuperiorityDieSize(characterClass, characterSubclass, level);
    }

    public static int getNextSuperiorityDieSize() {
        return CharacterRules.getNextSuperiorityDieSize(getSuperiorityDieSize(), classResourceCharges, hasFeat("martial_adept"));
    }

    public static int getBardicInspirationDieSize() {
        if (characterClass == CharacterClass.BARD) {
            if (level >= 10) return 10;
            if (level >= 5) return 8;
            if (level >= 1) return 6;
        }
        return 0;
    }

    public static boolean hasFeature(ClassFeatureType featureType) {
        if (!characterCreated || featureType == null) return false;
        if (cachedCreatedFlag != characterCreated
                || cachedFeatureClass != characterClass
                || cachedFeatureLevel != level
                || !java.util.Objects.equals(cachedFeatureSubclass, characterSubclass)) {
            cachedFeatures.clear();
            for (int l = 1; l <= level; l++) {
                for (ClassFeature f : ClassFeatureRegistry.getFeaturesForLevel(characterClass, l, characterSubclass)) {
                    cachedFeatures.add(f.getType());
                }
            }
            cachedCreatedFlag = characterCreated;
            cachedFeatureClass = characterClass;
            cachedFeatureSubclass = characterSubclass;
            cachedFeatureLevel = level;
        }
        return cachedFeatures.contains(featureType);
    }

    public static int getAbilityModifier(AbilityType type) {
        return AbilityType.modifier(abilityScores.getFinalScore(type, characterSubrace));
    }

    public static int getSkillModifier(Skill skill) {
        return CharacterRules.getSkillModifier(
                getAbilityModifier(skill.getAbilityType()),
                AbilityScores.getProficiencyBonus(level),
                hasProficiency(skill),
                hasExpertise(skill),
                hasFeature(ClassFeatureType.REMARKABLE_ATHLETE),
                hasFeature(ClassFeatureType.JACK_OF_ALL_TRADES),
                skill.getAbilityType()
        );
    }

    public static void reset() {
        characterCreated = false;
        characterClass = CharacterClass.WARRIOR;
        characterRace = CharacterRace.HUMAN;
        characterSubrace = CharacterSubrace.HUMAN_DEFAULT;
        characterName = "";
        for (AbilityType type : AbilityType.values()) {
            abilityScores.setBase(type, 10);
        }
        xp = 0;
        level = 1;
        successfulAnalyses.clear();
        failedAnalyses.clear();
        knownLoreItems.clear();
        discoveredConjurationItems.clear();
        artisanTools.clear();
        characterBackground = CharacterBackground.SOLDIER;
        skillProficiencies.clear();
        expertiseSkills.clear();
        appliedASICount = 0;
        characterSubclass = "";
        fightingStyle = "none";
        fightingStyle2 = "none";
        dragonAncestry = "";
        subclassOption = "";
        feats.clear();
        eldritchInvocations.clear();
        chosenMetamagic.clear();
        activeMetamagic = "";
        activeMetamagicExpiryTick = 0;
        knownCantrips.clear();
        knownSpells.clear();
        java.util.Arrays.fill(currentSpellSlots, 0);
        classResourceCharges = 0;
        shortRestsTaken = 0;
        isSitting = false;
        bardicInspirationDice = 0;
        combatInspirationDice = 0;
        fiendishResilienceType = "";
        thirdEyeState = 0;
        portentRolls.clear();
        reactionPriorityOrder.clear();
        disabledReactions.clear();
        unlockedTutorials.clear();
        exploredChunks = new long[0];
        rangerMarkers = new net.minecraft.nbt.CompoundTag();
        rangerTrees = new net.minecraft.nbt.CompoundTag();
        activeConcentrationSpell = "";
        huntersMarkTargetUuid = "";
        heatMetalTargetUuid = "";
        huntersMarkCanRecast = false;
        ClientBeastSenseController.reset();
    }

    private ClientCharacterData() {}
}
