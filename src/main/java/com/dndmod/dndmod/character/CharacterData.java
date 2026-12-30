package com.dndmod.dndmod.character;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;

/**
 * Хранит все данные персонажа игрока.
 * Расширен: подрасы, характеристики (AbilityScores).
 * Архитектура готова к добавлению уровня, ХП, КД, навыков и т.д.
 */
public class CharacterData {

    private static final String TAG_CREATED  = "characterCreated";
    private static final String TAG_CLASS    = "characterClass";
    private static final String TAG_RACE     = "characterRace";
    private static final String TAG_SUBRACE  = "characterSubrace";
    private static final String TAG_NAME     = "characterName";
    private static final String TAG_ABILITIES = "abilities";
    private static final String TAG_XP        = "xp";
    private static final String TAG_LEVEL     = "level";



    private boolean characterCreated = false;
    private CharacterClass characterClass = CharacterClass.WARRIOR;
    private CharacterRace  characterRace  = CharacterRace.HUMAN;
    private CharacterSubrace characterSubrace = CharacterSubrace.HUMAN_DEFAULT;
    private String characterName = "";
    private final AbilityScores abilityScores = new AbilityScores();
    private int xp = 0;
    private int level = 1;
    private boolean relentlessEnduranceUsed = false;
    private final java.util.Set<java.util.UUID> successfulAnalyses = new java.util.HashSet<>();
    private final java.util.Set<java.util.UUID> failedAnalyses = new java.util.HashSet<>();
    private final java.util.Set<String> knownLoreItems = new java.util.LinkedHashSet<>();
    private final java.util.Set<String> discoveredConjurationItems = new java.util.LinkedHashSet<>();
    private final java.util.Set<ArtisanTool> artisanTools = new java.util.LinkedHashSet<>();
    private CharacterBackground characterBackground = CharacterBackground.SOLDIER;
    private final java.util.Set<Skill> skillProficiencies = new java.util.HashSet<>();
    private final java.util.Set<Skill> expertiseSkills = new java.util.HashSet<>();
    private int appliedASICount = 0;
    private final java.util.List<AbilityType> asiHistory = new java.util.ArrayList<>();
    private String characterSubclass = "";
    private FightingStyle fightingStyle = FightingStyle.NONE;
    private FightingStyle fightingStyle2 = FightingStyle.NONE;
    private String dragonAncestry = "";
    private String subclassOption = "";
    private final java.util.Set<String> feats = new java.util.HashSet<>();
    private final java.util.Set<String> eldritchInvocations = new java.util.HashSet<>();
    private final java.util.Set<String> chosenMetamagic = new java.util.HashSet<>();
    private final java.util.List<String> knownCantrips = new java.util.ArrayList<>();
    private final java.util.List<String> knownSpells = new java.util.ArrayList<>();
    private final int[] currentSpellSlots = new int[6];
    private String fiendishResilienceType = "";
    private int classResourceCharges = 0;
    private int shortRestsTaken = 0;
    private boolean isSitting = false;
    private int bardicInspirationDice = 0;
    private int combatInspirationDice = 0;

    private final java.util.EnumSet<ClassFeatureType> cachedFeatures = java.util.EnumSet.noneOf(ClassFeatureType.class);
    private boolean cachedCreatedFlag = false;
    private CharacterClass cachedFeatureClass = null;
    private String cachedFeatureSubclass = null;
    private int cachedFeatureLevel = -1;

    private final java.util.List<Integer> portentRolls = new java.util.ArrayList<>();
    private final java.util.List<Integer> rolledHpRolls = new java.util.ArrayList<>();
    private int pendingHpRollLevel = 0;
    private int pendingHpRollValue = 0;
    private int thirdEyeState = 0;
    private final java.util.List<String> reactionPriorityOrder = new java.util.ArrayList<>();
    private final java.util.Set<String> disabledReactions = new java.util.HashSet<>();

    public java.util.List<String> getReactionPriorityOrder() {
        return reactionPriorityOrder;
    }

    public void setReactionPriorityOrder(java.util.Collection<String> order) {
        this.reactionPriorityOrder.clear();
        if (order != null) {
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String id : order) {
                if (id != null && !id.isEmpty() && seen.add(id)) {
                    this.reactionPriorityOrder.add(id);
                }
            }
        }
    }

    public java.util.Set<String> getDisabledReactions() {
        return disabledReactions;
    }

    public void setDisabledReactions(java.util.Collection<String> disabled) {
        this.disabledReactions.clear();
        if (disabled != null) {
            for (String id : disabled) {
                if (id != null && !id.isEmpty()) {
                    this.disabledReactions.add(id);
                }
            }
        }
    }

    public boolean isReactionEnabled(String reactionId) {
        return reactionId != null && !disabledReactions.contains(reactionId);
    }

    public java.util.List<Integer> getPortentRolls() {
        return portentRolls;
    }

    public void setPortentRolls(java.util.List<Integer> rolls) {
        this.portentRolls.clear();
        if (rolls != null) {
            this.portentRolls.addAll(rolls);
        }
    }

    public int getThirdEyeState() {
        return thirdEyeState;
    }

    public void setThirdEyeState(int state) {
        this.thirdEyeState = state;
    }

    public int checkAndApplyPortent(net.minecraft.world.entity.player.Player player, int rawRoll, int modifier, int dc, boolean isCritFailure) {
        return checkAndApplyPortent(player, rawRoll, modifier, dc, isCritFailure, true);
    }

    public int checkAndApplyPortent(net.minecraft.world.entity.player.Player player, int rawRoll, int modifier, int dc, boolean isCritFailure, boolean allowNatCritAuto) {
        if (portentRolls.isEmpty()) return -1;
        if (!hasFeature(ClassFeatureType.PORTENT)) return -1;

        int selectedPortent = -1;
        int selectedIndex = -1;

        for (int i = 0; i < portentRolls.size(); i++) {
            int pRoll = portentRolls.get(i);
            // На обычных спасбросках (allowNatCritAuto = false) натур. 20/1 не дают авто-успеха/провала (PHB 5e).
            boolean wouldSucceed = allowNatCritAuto
                    ? ((pRoll == 20) || (pRoll != 1 && (pRoll + modifier >= dc)))
                    : (pRoll + modifier >= dc);
            if (wouldSucceed) {
                if (selectedPortent == -1 || pRoll < selectedPortent) {
                    selectedPortent = pRoll;
                    selectedIndex = i;
                }
            }
        }

        if (selectedIndex != -1) {
            portentRolls.remove(selectedIndex);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                String logMsg = "Знамение: Израсходовано прорицание d20 = " + selectedPortent + ", заменившее провальный бросок d20 = " + rawRoll + "!";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, sp);
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(this));
            }
            return selectedPortent;
        }

        return -1;
    }

    public boolean hasFightingStyle(FightingStyle style) {
        return this.fightingStyle == style || this.fightingStyle2 == style;
    }

    public java.util.Set<String> getFeats() { return feats; }
    public boolean hasFeat(String featId) { return feats.contains(featId); }
    public void addFeat(String featId) { feats.add(featId); }

    public java.util.Set<String> getEldritchInvocations() { return eldritchInvocations; }
    public boolean hasEldritchInvocation(String id) { return eldritchInvocations.contains(id); }
    public java.util.Set<String> getChosenMetamagic() { return chosenMetamagic; }
    public boolean hasMetamagic(String id) { return chosenMetamagic.contains(id); }

    public String getFiendishResilienceType() { return fiendishResilienceType; }
    public void setFiendishResilienceType(String v) { this.fiendishResilienceType = (v != null) ? v : ""; }

    public java.util.Set<Skill> getExpertiseSkills() { return expertiseSkills; }
    public boolean hasExpertise(Skill skill) { return expertiseSkills.contains(skill); }

    public String getCharacterSubclass() { return characterSubclass; }
    public void setCharacterSubclass(String v) { this.characterSubclass = (v != null) ? v : ""; }

    public FightingStyle getFightingStyle() { return fightingStyle; }
    public void setFightingStyle(FightingStyle v) { this.fightingStyle = (v != null) ? v : FightingStyle.NONE; }

    public FightingStyle getFightingStyle2() { return fightingStyle2; }
    public void setFightingStyle2(FightingStyle v) { this.fightingStyle2 = (v != null) ? v : FightingStyle.NONE; }

    public String getDragonAncestry() { return dragonAncestry; }
    public void setDragonAncestry(String v) { this.dragonAncestry = (v != null) ? v : ""; }

    public String getSubclassOption() { return subclassOption; }
    public void setSubclassOption(String v) {
        if (v == null || v.equals("none")) return;
        if (v.isEmpty()) {
            this.subclassOption = "";
            return;
        }

        java.util.List<String> list = new java.util.ArrayList<>();
        if (this.subclassOption != null && !this.subclassOption.isEmpty()) {
            list.addAll(java.util.Arrays.asList(this.subclassOption.split(",")));
        }

        for (String part : v.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty() && !list.contains(trimmed)) {
                list.add(trimmed);
            }
        }
        this.subclassOption = String.join(",", list);
    }
    public void replaceSubclassOption(String v) {
        this.subclassOption = (v != null && !"none".equals(v)) ? v : "";
    }

    public boolean hasSubclassOption(String option) {
        if (this.subclassOption == null || this.subclassOption.isEmpty()) return false;
        return java.util.Arrays.asList(this.subclassOption.split(",")).contains(option);
    }

    public java.util.Set<java.util.UUID> getSuccessfulAnalyses() {
        return successfulAnalyses;
    }

    public java.util.Set<java.util.UUID> getFailedAnalyses() {
        return failedAnalyses;
    }

    public void clearAnalysisLog() {
        successfulAnalyses.clear();
        failedAnalyses.clear();
    }

    public java.util.Set<String> getKnownLoreItems() {
        return knownLoreItems;
    }

    public boolean knowsLoreItem(String itemId) {
        return itemId != null && knownLoreItems.contains(itemId);
    }

    public void addKnownLoreItem(String itemId) {
        if (itemId != null && !itemId.isEmpty()) {
            knownLoreItems.add(itemId);
        }
    }

    public java.util.Set<String> getDiscoveredConjurationItems() {
        return discoveredConjurationItems;
    }

    public boolean hasDiscoveredConjurationItem(String itemId) {
        return itemId != null && discoveredConjurationItems.contains(itemId);
    }

    public boolean markConjurationItemDiscovered(String itemId) {
        if (itemId != null && !itemId.isEmpty()) {
            return discoveredConjurationItems.add(itemId);
        }
        return false;
    }

    public java.util.Set<ArtisanTool> getArtisanTools() {
        return artisanTools;
    }

    public void addArtisanTool(ArtisanTool tool) {
        if (tool != null) {
            artisanTools.add(tool);
        }
    }

    public boolean hasArtisanTool(ArtisanTool tool) {
        return CharacterRules.hasArtisanTool(characterRace, characterSubrace, characterClass, characterSubclass, level, artisanTools, tool);
    }

    public java.util.Set<ArtisanTool> getEffectiveArtisanTools() {
        return CharacterRules.getEffectiveArtisanTools(characterRace, characterSubrace, characterClass, characterSubclass, level, artisanTools);
    }

    // -------------------------------------------------------------------------
    // Геттеры и сеттеры
    // -------------------------------------------------------------------------

    public boolean isCharacterCreated() { return characterCreated; }
    public void setCharacterCreated(boolean v) { this.characterCreated = v; }

    public CharacterClass getCharacterClass() { return characterClass; }
    public void setCharacterClass(CharacterClass v) { this.characterClass = v; }

    public CharacterRace getCharacterRace() { return characterRace; }
    public void setCharacterRace(CharacterRace v) { this.characterRace = v; }

    public CharacterSubrace getCharacterSubrace() { return characterSubrace; }
    public void setCharacterSubrace(CharacterSubrace v) { this.characterSubrace = v; }

    public String getCharacterName() { return characterName; }
    public void setCharacterName(String v) { this.characterName = v; }

    public AbilityScores getAbilityScores() { return abilityScores; }

    public int getXp() { return xp; }
    public void setXp(int v) { this.xp = Math.max(0, v); }
    public void addXp(int amount) { this.xp = Math.max(0, this.xp + amount); }

    public java.util.List<Integer> getRolledHpRolls() { return rolledHpRolls; }

    public int getPendingHpRollLevel() { return pendingHpRollLevel; }
    public int getPendingHpRollValue() { return pendingHpRollValue; }

    public void setPendingHpRoll(int targetLevel, int value) {
        this.pendingHpRollLevel = Math.max(0, targetLevel);
        this.pendingHpRollValue = Math.max(0, value);
    }

    public void clearPendingHpRoll() {
        this.pendingHpRollLevel = 0;
        this.pendingHpRollValue = 0;
    }

    public void recordRolledHpForLevel(int targetLevel, int rolledDieValue) {
        if (targetLevel < 2) return;
        int idx = targetLevel - 2;
        while (rolledHpRolls.size() <= idx) {
            rolledHpRolls.add(0);
        }
        rolledHpRolls.set(idx, Math.max(1, rolledDieValue));
    }

    public int getLevel() { return level; }
    public void setLevel(int v) {
        int oldLevel = this.level;
        this.level = Math.max(1, Math.min(LevelSystem.MAX_LEVEL, v));
        if (this.level < oldLevel) {
            revertASIToMatchLevel();
            while (rolledHpRolls.size() > Math.max(0, this.level - 1)) {
                rolledHpRolls.remove(rolledHpRolls.size() - 1);
            }
        }
    }

    public void revertASIToMatchLevel() {
        int expected = ClassFeatureRegistry.getExpectedASICount(characterClass, level);
        while (getAppliedASICount() > expected && !asiHistory.isEmpty()) {
            if (asiHistory.size() >= 2) {
                AbilityType t1 = asiHistory.remove(asiHistory.size() - 1);
                AbilityType t2 = asiHistory.remove(asiHistory.size() - 1);
                abilityScores.setBase(t1, abilityScores.getBase(t1) - 1);
                abilityScores.setBase(t2, abilityScores.getBase(t2) - 1);
            } else {
                asiHistory.clear();
            }
        }
        this.appliedASICount = asiHistory.size() / 2;
    }
    
    public int getAppliedASICount() { return appliedASICount; }
    public void setAppliedASICount(int v) { this.appliedASICount = v; }
    public java.util.List<AbilityType> getAsiHistory() { return asiHistory; }

    // -------------------------------------------------------------------------
    // Производные статы (заглушки для будущего расширения)
    // -------------------------------------------------------------------------

    /** Финальное значение характеристики (base + расовый бонус). */
    public int getAbilityScore(AbilityType type) {
        return abilityScores.getFinalScore(type, characterSubrace);
    }

    /** Модификатор характеристики. */
    public int getAbilityModifier(AbilityType type) {
        return abilityScores.getModifier(type, characterSubrace);
    }

    /**
     * Вычисляет максимальное здоровье игрока на основе класса, уровня и модификатора Телосложения.
     */
    public int calculateMaxHp() {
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

    // -------------------------------------------------------------------------
    public boolean isRelentlessEnduranceUsed() {
        return relentlessEnduranceUsed;
    }

    public void setRelentlessEnduranceUsed(boolean relentlessEnduranceUsed) {
        this.relentlessEnduranceUsed = relentlessEnduranceUsed;
    }

    public CharacterBackground getCharacterBackground() { return characterBackground; }
    public void setCharacterBackground(CharacterBackground bg) { this.characterBackground = bg; }

    public java.util.Set<Skill> getSkillProficiencies() { return skillProficiencies; }

    public boolean hasProficiency(Skill skill) {
        return CharacterRules.hasProficiency(characterClass, hasEldritchInvocation("beguiling_influence"), skillProficiencies, skill);
    }

    public boolean hasFeature(ClassFeatureType featureType) {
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

    public int getProficiencyBonus() {
        return AbilityScores.getProficiencyBonus(level);
    }

    public int getSkillModifier(Skill skill) {
        boolean isProficient = hasProficiency(skill);
        return CharacterRules.getSkillModifier(
                getAbilityModifier(skill.getAbilityType()),
                getProficiencyBonus(),
                isProficient,
                hasExpertise(skill),
                hasFeature(ClassFeatureType.REMARKABLE_ATHLETE),
                hasFeature(ClassFeatureType.JACK_OF_ALL_TRADES),
                skill.getAbilityType()
        );
    }

    public record SkillCheckResult(
            int total,
            int d20Roll,
            int abilityMod,
            int profBonus,
            int extraBonus,
            boolean critSuccess,
            boolean critFailure,
            boolean success,
            com.dndmod.dndmod.weapon.D20RollResult rollResult
    ) {}

    public boolean rollSkillCheck(Skill skill, int dc, net.minecraft.server.level.ServerPlayer player) {
        return rollSkillCheck(skill, dc, player, com.dndmod.dndmod.weapon.RollType.NORMAL);
    }

    public boolean rollSkillCheck(Skill skill, int dc, net.minecraft.server.level.ServerPlayer player, com.dndmod.dndmod.weapon.RollType customRollType) {
        return rollSkillCheckDetailed(skill, dc, player, customRollType, 0, null, true, false).success();
    }

    public boolean rollSkillCheck(Skill skill, int dc, net.minecraft.server.level.ServerPlayer player, boolean grantProficiency) {
        return rollSkillCheckDetailed(skill, dc, player, com.dndmod.dndmod.weapon.RollType.NORMAL, 0, null, true, grantProficiency).success();
    }

    public SkillCheckResult rollSkillCheckDetailed(
            Skill skill,
            int dc,
            net.minecraft.server.level.ServerPlayer player,
            com.dndmod.dndmod.weapon.RollType customRollType,
            int extraBonusDieSides,
            String extraBonusLabel,
            boolean logToCombatLog) {
        return rollSkillCheckDetailed(skill, dc, player, customRollType, extraBonusDieSides, extraBonusLabel, logToCombatLog, false);
    }

    public SkillCheckResult rollSkillCheckDetailed(
            Skill skill,
            int dc,
            net.minecraft.server.level.ServerPlayer player,
            com.dndmod.dndmod.weapon.RollType customRollType,
            int extraBonusDieSides,
            String extraBonusLabel,
            boolean logToCombatLog,
            boolean grantProficiency) {
        // БАГФИКС: Ранее помеха от невладения броней применялась только при rollType == NORMAL (не компенсируя преимущество),
        // и отсутствовали помеха на Скрытность от тяжелой брони и помеха на проверки характеристик от Отравления.
        // ПРИЧИНА: Проверки rollType выполнялись последовательно через if (rollType == NORMAL) без раздельного учета преимуществ и помех.
        boolean hasAdv = (customRollType == com.dndmod.dndmod.weapon.RollType.ADVANTAGE);
        boolean hasDisadv = (customRollType == com.dndmod.dndmod.weapon.RollType.DISADVANTAGE);

        if (com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(player, getCharacterClass()) &&
            (skill.getAbilityType() == AbilityType.STRENGTH || skill.getAbilityType() == AbilityType.DEXTERITY)) {
            hasDisadv = true;
        }

        if (skill == Skill.STEALTH && com.dndmod.dndmod.item.ArmorRegistry.isWearingHeavyArmor(player)) {
            hasDisadv = true;
        }

        if (player.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
            hasDisadv = true;
        }

        if (skill == Skill.STEALTH && player.getPersistentData().getBoolean("HasBlessingOfTheTrickster")) {
            long expiry = player.getPersistentData().getLong("BlessingOfTheTricksterExpiry");
            if (player.level().getGameTime() <= expiry) {
                hasAdv = true;
            } else {
                player.getPersistentData().remove("HasBlessingOfTheTrickster");
                player.getPersistentData().remove("BlessingOfTheTricksterExpiry");
                player.getPersistentData().remove("BlessingOfTheTricksterCaster");
            }
        }

        if (player.getPersistentData().getInt("ExhaustionLevel") >= 1) {
            hasDisadv = true;
        }

        if (player.hasEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED)
                && com.dndmod.dndmod.event.ConditionHandler.isFearSourceActiveFor(player)) {
            hasDisadv = true;
        }

        if (skill == Skill.PERCEPTION && RacialTraitsHelper.isDrowAffectedBySunlight(player, null)) {
            hasDisadv = true;
        }

        // Аспект Медведя (Тотемный воин, 6 ур.): преимущество на проверки Атлетики (толкать, тянуть, поднимать, ломать).
        if (skill == Skill.ATHLETICS && hasSubclassOption("aspect_bear")) {
            hasAdv = true;
        }

        // Высокая скрытность (Вор, 9 ур.): преимущество на проверки Ловкости (Скрытность).
        if (skill == Skill.STEALTH && hasFeature(ClassFeatureType.SUPREME_SNEAK)) {
            hasAdv = true;
        }

        com.dndmod.dndmod.weapon.RollType rollType = (hasAdv && hasDisadv)
                ? com.dndmod.dndmod.weapon.RollType.NORMAL
                : (hasAdv ? com.dndmod.dndmod.weapon.RollType.ADVANTAGE
                : (hasDisadv ? com.dndmod.dndmod.weapon.RollType.DISADVANTAGE
                : com.dndmod.dndmod.weapon.RollType.NORMAL));

        rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomSkillModifiers(player, skill, rollType);

        com.dndmod.dndmod.weapon.D20RollResult rollResult = com.dndmod.dndmod.weapon.WeaponManager.rollD20(
                player,
                rollType,
                getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING,
                0,
                com.dndmod.dndmod.weapon.WeaponManager.RollContext.SKILL_CHECK,
                false,
                skill.getAbilityType(),
                skill
        );

        int roll = rollResult.getFinalRoll();
        int abilityMod = getAbilityModifier(skill.getAbilityType());
        boolean isProficient = hasProficiency(skill);
        int profBonus = isProficient ? getProficiencyBonus() : 0;
        if (hasExpertise(skill)) {
            profBonus *= 2;
        }
        boolean hasJackOfAllTrades = false;
        boolean hasRemarkableAthlete = false;
        if (!isProficient) {
            if (grantProficiency) {
                // Улучшенное ограждение (и аналоги): полный бонус мастерства заменяет половинный (Мастер на все руки / Выдающийся атлет).
                profBonus = getProficiencyBonus();
            } else {
                AbilityType ability = skill.getAbilityType();
                if (hasFeature(ClassFeatureType.REMARKABLE_ATHLETE) &&
                        (ability == AbilityType.STRENGTH || ability == AbilityType.DEXTERITY || ability == AbilityType.CONSTITUTION)) {
                    profBonus = (getProficiencyBonus() + 1) / 2;
                    hasRemarkableAthlete = true;
                } else if (hasFeature(ClassFeatureType.JACK_OF_ALL_TRADES)) {
                    profBonus = getProficiencyBonus() / 2;
                    hasJackOfAllTrades = true;
                }
            }
        }
        int extraBonus = extraBonusDieSides > 0 ? com.dndmod.dndmod.weapon.WeaponManager.roll(extraBonusDieSides) : 0;
        int total = roll + abilityMod + profBonus + extraBonus;
        boolean resourceSpent = false;

        boolean success;
        if (rollResult.isCritSuccess()) {
            success = true;
        } else if (rollResult.isCritFailure()) {
            success = false;
        } else {
            success = (total >= dc);
        }

        if (!success && hasFeature(ClassFeatureType.PORTENT) && !portentRolls.isEmpty()) {
            int newRoll = checkAndApplyPortent(player, roll, abilityMod + profBonus + extraBonus, dc, rollResult.isCritFailure());
            if (newRoll != -1) {
                roll = newRoll;
                total = roll + abilityMod + profBonus + extraBonus;
                success = true;
                rollResult = rollResult.withPortentRoll(newRoll);
                resourceSpent = true;
            }
        }

        int darkOnesLuckBonus = 0;
        int darkOnesLuckPrevTotal = 0;
        if (!success && !rollResult.isCritSuccess() && getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK && SubclassIdentifiers.FIEND_PATRON.equals(getCharacterSubclass()) && getLevel() >= 6) {
            if (!player.getPersistentData().getBoolean("DarkOnesOwnLuckUsed")) {
                player.getPersistentData().putBoolean("DarkOnesOwnLuckUsed", true);
                darkOnesLuckBonus = com.dndmod.dndmod.weapon.WeaponManager.roll(10);
                darkOnesLuckPrevTotal = total;
                total += darkOnesLuckBonus;
                success = (total >= dc);
                resourceSpent = true;
            }
        }

        if (logToCombatLog) {
            // Build English display names for abilities
            String abilityName = switch (skill.getAbilityType()) {
                case STRENGTH -> "Strength";
                case DEXTERITY -> "Dexterity";
                case CONSTITUTION -> "Constitution";
                case INTELLIGENCE -> "Intelligence";
                case WISDOM -> "Wisdom";
                case CHARISMA -> "Charisma";
            };

            StringBuilder sb = new StringBuilder();
            sb.append(skill.getEnglishName()).append(" Check\n");
            sb.append("d20: ").append(rollResult.getFormattedRolls()).append("\n");
            sb.append(abilityName).append(" Modifier: ").append(abilityMod >= 0 ? "+" + abilityMod : String.valueOf(abilityMod)).append("\n");
            if (isProficient) {
                sb.append("Proficiency Bonus: +").append(profBonus).append("\n");
            } else if (hasRemarkableAthlete) {
                sb.append("Remarkable Athlete Bonus: +").append(profBonus).append("\n");
            } else if (hasJackOfAllTrades) {
                sb.append("Jack of All Trades Bonus: +").append(profBonus).append("\n");
            }
            if (extraBonus > 0 && extraBonusLabel != null && !extraBonusLabel.isEmpty()) {
                sb.append(extraBonusLabel).append(": +").append(extraBonus).append(" (1d").append(extraBonusDieSides).append(")\n");
            }
            if (darkOnesLuckBonus > 0) {
                sb.append("Result: ").append(darkOnesLuckPrevTotal).append("\n");
                sb.append("Dark One's Own Luck: +").append(darkOnesLuckBonus).append(" (1d10)\n");
                sb.append("New Result: ").append(total).append("\n");
            } else {
                sb.append("Result: ").append(total).append("\n");
            }
            sb.append("DC: ").append(dc).append("\n");
            sb.append(success ? "Success" : "Failure");

            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sb.toString(), player);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(this));
        } else if (resourceSpent) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(this));
        }

        return new SkillCheckResult(
                total,
                roll,
                abilityMod,
                profBonus,
                extraBonus,
                rollResult.isCritSuccess(),
                rollResult.isCritFailure(),
                success,
                rollResult
        );
    }

    // -------------------------------------------------------------------------
    // Сериализация / десериализация (NBT)
    // -------------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(TAG_CREATED, characterCreated);
        tag.putString("dragonAncestry", dragonAncestry);
        tag.putString("subclassOption", subclassOption);
        tag.putString(TAG_CLASS, characterClass.getId());
        tag.putString(TAG_RACE, characterRace.getId());
        tag.putString(TAG_SUBRACE, characterSubrace.getId());
        tag.putString(TAG_NAME, characterName);
        tag.put(TAG_ABILITIES, abilityScores.save());
        tag.putInt(TAG_XP, xp);
        tag.putInt(TAG_LEVEL, level);
        tag.putBoolean("relentlessEnduranceUsed", relentlessEnduranceUsed);
        tag.putInt("appliedASICount", appliedASICount);

        net.minecraft.nbt.ListTag historyList = new net.minecraft.nbt.ListTag();
        for (AbilityType t : asiHistory) {
            historyList.add(net.minecraft.nbt.StringTag.valueOf(t.getId()));
        }
        tag.put("asiHistory", historyList);

        net.minecraft.nbt.ListTag successTag = new net.minecraft.nbt.ListTag();
        for (java.util.UUID uuid : successfulAnalyses) {
            successTag.add(net.minecraft.nbt.StringTag.valueOf(uuid.toString()));
        }
        tag.put("successAnalyses", successTag);

        net.minecraft.nbt.ListTag failTag = new net.minecraft.nbt.ListTag();
        for (java.util.UUID uuid : failedAnalyses) {
            failTag.add(net.minecraft.nbt.StringTag.valueOf(uuid.toString()));
        }
        tag.put("failAnalyses", failTag);

        net.minecraft.nbt.ListTag loreTag = new net.minecraft.nbt.ListTag();
        for (String itemId : knownLoreItems) {
            loreTag.add(net.minecraft.nbt.StringTag.valueOf(itemId));
        }
        tag.put("knownLoreItems", loreTag);

        net.minecraft.nbt.ListTag conjTag = new net.minecraft.nbt.ListTag();
        for (String itemId : discoveredConjurationItems) {
            conjTag.add(net.minecraft.nbt.StringTag.valueOf(itemId));
        }
        tag.put("discoveredConjurationItems", conjTag);

        net.minecraft.nbt.ListTag artisanToolTag = new net.minecraft.nbt.ListTag();
        for (ArtisanTool tool : artisanTools) {
            artisanToolTag.add(net.minecraft.nbt.StringTag.valueOf(tool.getId()));
        }
        tag.put("artisanTools", artisanToolTag);

        tag.putString("background", characterBackground.getId());
        net.minecraft.nbt.ListTag skillList = new net.minecraft.nbt.ListTag();
        for (Skill s : skillProficiencies) {
            skillList.add(net.minecraft.nbt.StringTag.valueOf(s.getId()));
        }
        tag.put("skillProficiencies", skillList);

        net.minecraft.nbt.ListTag expertiseList = new net.minecraft.nbt.ListTag();
        for (Skill s : expertiseSkills) {
            expertiseList.add(net.minecraft.nbt.StringTag.valueOf(s.getId()));
        }
        tag.put("expertiseSkills", expertiseList);

        tag.putString("characterSubclass", characterSubclass);
        tag.putString("fightingStyle", fightingStyle.getId());
        tag.putString("fightingStyle2", fightingStyle2.getId());

        net.minecraft.nbt.ListTag featsList = new net.minecraft.nbt.ListTag();
        for (String f : feats) {
            featsList.add(net.minecraft.nbt.StringTag.valueOf(f));
        }
        tag.put("feats", featsList);

        net.minecraft.nbt.ListTag invocationsList = new net.minecraft.nbt.ListTag();
        for (String inv : eldritchInvocations) {
            invocationsList.add(net.minecraft.nbt.StringTag.valueOf(inv));
        }
        tag.put("eldritchInvocations", invocationsList);

        net.minecraft.nbt.ListTag metamagicList = new net.minecraft.nbt.ListTag();
        for (String meta : chosenMetamagic) {
            metamagicList.add(net.minecraft.nbt.StringTag.valueOf(meta));
        }
        tag.put("chosenMetamagic", metamagicList);

        net.minecraft.nbt.ListTag cantripsList = new net.minecraft.nbt.ListTag();
        for (String c : knownCantrips) {
            cantripsList.add(net.minecraft.nbt.StringTag.valueOf(c));
        }
        tag.put("knownCantrips", cantripsList);

        net.minecraft.nbt.ListTag knownSpellsList = new net.minecraft.nbt.ListTag();
        for (String s : knownSpells) {
            knownSpellsList.add(net.minecraft.nbt.StringTag.valueOf(s));
        }
        tag.put("knownSpells", knownSpellsList);

        tag.putIntArray("currentSpellSlots", currentSpellSlots);
        tag.putInt("classResourceCharges", classResourceCharges);
        tag.putInt("shortRestsTaken", shortRestsTaken);
        tag.putBoolean("isSitting", isSitting);
        tag.putInt("bardicInspirationDice", bardicInspirationDice);
        tag.putInt("combatInspirationDice", combatInspirationDice);
        tag.putString("fiendishResilienceType", fiendishResilienceType);

        net.minecraft.nbt.ListTag portentList = new net.minecraft.nbt.ListTag();
        for (int r : portentRolls) {
            portentList.add(net.minecraft.nbt.IntTag.valueOf(r));
        }
        tag.put("portentRolls", portentList);
        tag.putInt("thirdEyeState", thirdEyeState);

        net.minecraft.nbt.ListTag reactionOrderList = new net.minecraft.nbt.ListTag();
        for (String id : reactionPriorityOrder) {
            reactionOrderList.add(net.minecraft.nbt.StringTag.valueOf(id));
        }
        tag.put("reactionPriorityOrder", reactionOrderList);

        net.minecraft.nbt.ListTag disabledReactionsList = new net.minecraft.nbt.ListTag();
        for (String id : disabledReactions) {
            disabledReactionsList.add(net.minecraft.nbt.StringTag.valueOf(id));
        }
        tag.put("disabledReactions", disabledReactionsList);

        int[] hpArr = new int[rolledHpRolls.size()];
        for (int i = 0; i < hpArr.length; i++) {
            hpArr[i] = rolledHpRolls.get(i);
        }
        tag.putIntArray("rolledHpRolls", hpArr);
        tag.putInt("pendingHpRollLevel", pendingHpRollLevel);
        tag.putInt("pendingHpRollValue", pendingHpRollValue);

        return tag;
    }

    public void load(CompoundTag tag) {
        characterCreated = tag.getBoolean(TAG_CREATED);
        dragonAncestry = tag.getString("dragonAncestry");
        subclassOption = tag.getString("subclassOption");
        characterClass   = CharacterClass.fromId(tag.getString(TAG_CLASS));
        characterRace    = CharacterRace.fromId(tag.getString(TAG_RACE));
        if (tag.contains(TAG_SUBRACE)) {
            characterSubrace = CharacterSubrace.fromId(tag.getString(TAG_SUBRACE));
        } else {
            characterSubrace = CharacterSubrace.getDefaultFor(characterRace);
        }
        characterName = tag.getString(TAG_NAME);
        if (tag.contains(TAG_ABILITIES)) {
            abilityScores.load(tag.getCompound(TAG_ABILITIES));
        }
        xp = tag.getInt(TAG_XP);
        level = tag.contains(TAG_LEVEL) ? Math.max(1, tag.getInt(TAG_LEVEL)) : 1;
        relentlessEnduranceUsed = tag.getBoolean("relentlessEnduranceUsed");
        appliedASICount = tag.getInt("appliedASICount");
        fiendishResilienceType = tag.getString("fiendishResilienceType");

        asiHistory.clear();
        if (tag.contains("asiHistory", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag historyList = tag.getList("asiHistory", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < historyList.size(); i++) {
                AbilityType t = AbilityType.fromId(historyList.getString(i));
                if (t != null) {
                    asiHistory.add(t);
                }
            }
        }

        successfulAnalyses.clear();
        if (tag.contains("successAnalyses", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag successList = tag.getList("successAnalyses", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < successList.size(); i++) {
                try { successfulAnalyses.add(java.util.UUID.fromString(successList.getString(i))); } catch (Exception e) {}
            }
        }

        failedAnalyses.clear();
        if (tag.contains("failAnalyses", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag failList = tag.getList("failAnalyses", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < failList.size(); i++) {
                try { failedAnalyses.add(java.util.UUID.fromString(failList.getString(i))); } catch (Exception e) {}
            }
        }

        knownLoreItems.clear();
        if (tag.contains("knownLoreItems", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag loreList = tag.getList("knownLoreItems", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < loreList.size(); i++) {
                String id = loreList.getString(i);
                if (!id.isEmpty()) {
                    knownLoreItems.add(id);
                }
            }
        }

        discoveredConjurationItems.clear();
        if (tag.contains("discoveredConjurationItems", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag conjList = tag.getList("discoveredConjurationItems", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < conjList.size(); i++) {
                String id = conjList.getString(i);
                if (!id.isEmpty()) {
                    discoveredConjurationItems.add(id);
                }
            }
        }

        artisanTools.clear();
        if (tag.contains("artisanTools", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag toolList = tag.getList("artisanTools", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < toolList.size(); i++) {
                ArtisanTool tool = ArtisanTool.fromId(toolList.getString(i));
                if (tool != null) {
                    artisanTools.add(tool);
                }
            }
        }

        if (tag.contains("background")) {
            characterBackground = CharacterBackground.fromId(tag.getString("background"));
        } else {
            characterBackground = CharacterBackground.SOLDIER;
        }
        skillProficiencies.clear();
        if (tag.contains("skillProficiencies", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag skillList = tag.getList("skillProficiencies", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < skillList.size(); i++) {
                Skill s = Skill.fromId(skillList.getString(i));
                if (s != null) {
                    skillProficiencies.add(s);
                }
            }
        }
        this.characterSubclass = tag.getString("characterSubclass");
        this.fightingStyle = tag.contains("fightingStyle") ? FightingStyle.fromId(tag.getString("fightingStyle")) : FightingStyle.NONE;
        this.fightingStyle2 = tag.contains("fightingStyle2") ? FightingStyle.fromId(tag.getString("fightingStyle2")) : FightingStyle.NONE;

        expertiseSkills.clear();
        if (tag.contains("expertiseSkills", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag expertiseList = tag.getList("expertiseSkills", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < expertiseList.size(); i++) {
                Skill s = Skill.fromId(expertiseList.getString(i));
                if (s != null) {
                    expertiseSkills.add(s);
                }
            }
        }

        feats.clear();
        if (tag.contains("feats", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag featsList = tag.getList("feats", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < featsList.size(); i++) {
                feats.add(featsList.getString(i));
            }
        }

        eldritchInvocations.clear();
        if (tag.contains("eldritchInvocations", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag invocationsList = tag.getList("eldritchInvocations", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < invocationsList.size(); i++) {
                eldritchInvocations.add(invocationsList.getString(i));
            }
        }

        chosenMetamagic.clear();
        if (tag.contains("chosenMetamagic", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag metamagicList = tag.getList("chosenMetamagic", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < metamagicList.size(); i++) {
                chosenMetamagic.add(metamagicList.getString(i));
            }
        }

        knownCantrips.clear();
        if (tag.contains("knownCantrips", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag cantripsList = tag.getList("knownCantrips", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < cantripsList.size(); i++) {
                knownCantrips.add(cantripsList.getString(i));
            }
        }

        knownSpells.clear();
        if (tag.contains("knownSpells", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag knownSpellsList = tag.getList("knownSpells", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < knownSpellsList.size(); i++) {
                knownSpells.add(knownSpellsList.getString(i));
            }
        }

        if (tag.contains("currentSpellSlots")) {
            int[] loaded = tag.getIntArray("currentSpellSlots");
            if (loaded.length == 6) {
                System.arraycopy(loaded, 0, currentSpellSlots, 0, 6);
            } else {
                restoreAllSpellSlots();
            }
        } else {
            restoreAllSpellSlots();
        }

        if (tag.contains("classResourceCharges")) {
            classResourceCharges = tag.getInt("classResourceCharges");
        } else {
            restoreClassResourceCharges();
        }

        if (tag.contains("shortRestsTaken")) {
            shortRestsTaken = tag.getInt("shortRestsTaken");
        } else {
            shortRestsTaken = 0;
        }

        if (tag.contains("isSitting")) {
            isSitting = tag.getBoolean("isSitting");
        } else {
            isSitting = false;
        }

        if (tag.contains("bardicInspirationDice")) {
            bardicInspirationDice = tag.getInt("bardicInspirationDice");
        } else {
            bardicInspirationDice = 0;
        }

        if (tag.contains("combatInspirationDice")) {
            combatInspirationDice = tag.getInt("combatInspirationDice");
        } else {
            combatInspirationDice = 0;
        }

        rolledHpRolls.clear();
        if (tag.contains("rolledHpRolls", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            for (int r : tag.getIntArray("rolledHpRolls")) {
                rolledHpRolls.add(r);
            }
        }
        pendingHpRollLevel = tag.getInt("pendingHpRollLevel");
        pendingHpRollValue = tag.getInt("pendingHpRollValue");

        portentRolls.clear();
        if (tag.contains("portentRolls", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag list = tag.getList("portentRolls", net.minecraft.nbt.Tag.TAG_INT);
            for (int i = 0; i < list.size(); i++) {
                portentRolls.add(list.getInt(i));
            }
        }
        thirdEyeState = tag.getInt("thirdEyeState");

        reactionPriorityOrder.clear();
        if (tag.contains("reactionPriorityOrder", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag list = tag.getList("reactionPriorityOrder", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                String id = list.getString(i);
                if (!id.isEmpty() && !reactionPriorityOrder.contains(id)) {
                    reactionPriorityOrder.add(id);
                }
            }
        }

        disabledReactions.clear();
        if (tag.contains("disabledReactions", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag list = tag.getList("disabledReactions", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                String id = list.getString(i);
                if (!id.isEmpty()) {
                    disabledReactions.add(id);
                }
            }
        }
    }

    public void setSitting(boolean val) {
        this.isSitting = val;
    }

    public int getBardicInspirationDice() {
        return bardicInspirationDice;
    }

    public void setBardicInspirationDice(int val) {
        this.bardicInspirationDice = val;
    }

    public int getCombatInspirationDice() {
        return combatInspirationDice;
    }

    public void setCombatInspirationDice(int val) {
        this.combatInspirationDice = val;
    }

    public void copyFrom(CharacterData other) {
        this.characterCreated = other.characterCreated;
        this.dragonAncestry = other.dragonAncestry;
        this.subclassOption = other.subclassOption;
        this.characterClass = other.characterClass;
        this.characterRace = other.characterRace;
        this.characterSubrace = other.characterSubrace;
        this.characterName = other.characterName;
        this.abilityScores.copyFrom(other.abilityScores);
        this.xp = other.xp;
        this.level = other.level;
        this.relentlessEnduranceUsed = other.relentlessEnduranceUsed;
        this.appliedASICount = other.appliedASICount;
        this.asiHistory.clear();
        this.asiHistory.addAll(other.asiHistory);
        this.successfulAnalyses.clear();
        this.successfulAnalyses.addAll(other.successfulAnalyses);
        this.failedAnalyses.clear();
        this.failedAnalyses.addAll(other.failedAnalyses);
        this.knownLoreItems.clear();
        this.knownLoreItems.addAll(other.knownLoreItems);
        this.discoveredConjurationItems.clear();
        this.discoveredConjurationItems.addAll(other.discoveredConjurationItems);
        this.artisanTools.clear();
        this.artisanTools.addAll(other.artisanTools);
        this.characterBackground = other.characterBackground;
        this.skillProficiencies.clear();
        this.skillProficiencies.addAll(other.skillProficiencies);
        this.characterSubclass = other.characterSubclass;
        this.fightingStyle = other.fightingStyle;
        this.fightingStyle2 = other.fightingStyle2;
        this.expertiseSkills.clear();
        this.expertiseSkills.addAll(other.expertiseSkills);
        this.feats.clear();
        this.feats.addAll(other.feats);
        this.eldritchInvocations.clear();
        this.eldritchInvocations.addAll(other.eldritchInvocations);
        this.chosenMetamagic.clear();
        this.chosenMetamagic.addAll(other.chosenMetamagic);
        this.knownCantrips.clear();
        this.knownCantrips.addAll(other.knownCantrips);
        this.knownSpells.clear();
        this.knownSpells.addAll(other.knownSpells);
        System.arraycopy(other.currentSpellSlots, 0, this.currentSpellSlots, 0, 6);
        this.classResourceCharges = other.classResourceCharges;
        this.shortRestsTaken = other.shortRestsTaken;
        this.isSitting = other.isSitting;
        this.bardicInspirationDice = other.bardicInspirationDice;
        this.combatInspirationDice = other.combatInspirationDice;
        // ФИКС БАГА: При перерождении/копировании CharacterData терялись fiendishResilienceType, portentRolls и thirdEyeState.
        // ПРИЧИНА СБОЯ: Эти 3 поля сохранялись в NBT, но были забыты в copyFrom().
        this.fiendishResilienceType = other.fiendishResilienceType;
        this.portentRolls.clear();
        this.portentRolls.addAll(other.portentRolls);
        this.rolledHpRolls.clear();
        this.rolledHpRolls.addAll(other.rolledHpRolls);
        this.pendingHpRollLevel = other.pendingHpRollLevel;
        this.pendingHpRollValue = other.pendingHpRollValue;
        this.thirdEyeState = other.thirdEyeState;
        this.reactionPriorityOrder.clear();
        this.reactionPriorityOrder.addAll(other.reactionPriorityOrder);
        this.disabledReactions.clear();
        this.disabledReactions.addAll(other.disabledReactions);
    }

    /**
     * Полный сброс данных персонажа для /dnd recreate и повторного создания.
     * ФИКС БАГА: Старый /dnd recreate не сбрасывал xp, fightingStyle2, portentRolls, thirdEyeState,
     * fiendishResilienceType, заряды ресурсов, вдохновения и счетчики отдыха, оставляя мусор от прошлого персонажа.
     */
    public void resetForRecreate() {
        this.characterCreated = false;
        this.characterClass = CharacterClass.WARRIOR;
        this.characterRace = CharacterRace.HUMAN;
        this.characterSubrace = CharacterSubrace.HUMAN_DEFAULT;
        this.characterName = "";
        this.characterBackground = CharacterBackground.SOLDIER;
        this.xp = 0;
        this.level = 1;
        this.characterSubclass = "";
        this.fightingStyle = FightingStyle.NONE;
        this.fightingStyle2 = FightingStyle.NONE;
        this.dragonAncestry = "";
        this.subclassOption = "";
        this.fiendishResilienceType = "";
        this.appliedASICount = 0;
        this.asiHistory.clear();
        this.feats.clear();
        this.expertiseSkills.clear();
        this.skillProficiencies.clear();
        this.eldritchInvocations.clear();
        this.chosenMetamagic.clear();
        this.knownCantrips.clear();
        this.knownSpells.clear();
        this.portentRolls.clear();
        this.rolledHpRolls.clear();
        this.pendingHpRollLevel = 0;
        this.pendingHpRollValue = 0;
        this.thirdEyeState = 0;
        this.reactionPriorityOrder.clear();
        this.disabledReactions.clear();
        this.classResourceCharges = 0;
        this.bardicInspirationDice = 0;
        this.combatInspirationDice = 0;
        this.shortRestsTaken = 0;
        this.isSitting = false;
        this.relentlessEnduranceUsed = false;
        this.successfulAnalyses.clear();
        this.failedAnalyses.clear();
        this.knownLoreItems.clear();
        this.discoveredConjurationItems.clear();
        this.artisanTools.clear();
        java.util.Arrays.fill(this.currentSpellSlots, 0);
    }

    public boolean isSitting() {
        return isSitting;
    }

    public int getShortRestsTaken() {
        return shortRestsTaken;
    }

    public void setShortRestsTaken(int val) {
        this.shortRestsTaken = val;
    }

    public int getClassResourceCharges() {
        return classResourceCharges;
    }

    public void setClassResourceCharges(int val) {
        int max = getMaxClassResource();
        this.classResourceCharges = Math.max(0, Math.min(val, max));
    }

    public void setClassResourceChargesUncapped(int val) {
        this.classResourceCharges = Math.max(0, val);
    }

    public boolean spendClassResource(int amount) {
        if (this.classResourceCharges >= amount) {
            this.classResourceCharges -= amount;
            return true;
        }
        return false;
    }

    public void restoreClassResourceCharges() {
        this.classResourceCharges = getMaxClassResource();
    }

    public int getMaxClassResource() {
        return CharacterRules.getMaxClassResource(
                characterClass,
                characterSubclass,
                level,
                getAbilityModifier(AbilityType.CHARISMA),
                hasFeat("martial_adept")
        );
    }

    public int getSuperiorityDieSize() {
        return CharacterRules.getSuperiorityDieSize(characterClass, characterSubclass, level);
    }

    public int getNextSuperiorityDieSize() {
        return CharacterRules.getNextSuperiorityDieSize(getSuperiorityDieSize(), classResourceCharges, hasFeat("martial_adept"));
    }

    public int[] getCurrentSpellSlots() {
        return currentSpellSlots;
    }

    public int getCurrentSpellSlots(int slotLevel) {
        if (slotLevel < 1 || slotLevel > 5) return 0;
        return currentSpellSlots[slotLevel];
    }

    public void setCurrentSpellSlots(int slotLevel, int val) {
        if (slotLevel >= 1 && slotLevel <= 5) {
            int max = getMaxSpellSlots(slotLevel);
            currentSpellSlots[slotLevel] = Math.max(0, Math.min(val, max));
        }
    }

    public void setCurrentSpellSlotsUncapped(int slotLevel, int val) {
        if (slotLevel >= 1 && slotLevel <= 5) {
            currentSpellSlots[slotLevel] = Math.max(0, val);
        }
    }

    public int getMaxSpellSlots(int slotLevel) {
        if (slotLevel < 1 || slotLevel > 5) return 0;
        return getMaxSpellSlotsArray()[slotLevel];
    }

    public int[] getMaxSpellSlotsArray() {
        return getMaxSpellSlots(characterClass, characterSubclass, level);
    }

    public void restoreAllSpellSlots() {
        int[] max = getMaxSpellSlotsArray();
        System.arraycopy(max, 1, currentSpellSlots, 1, 5);
        restoreClassResourceCharges();
    }

    public static int[] getMaxSpellSlots(CharacterClass cls, int lvl) {
        return getMaxSpellSlots(cls, "", lvl);
    }

    public static int[] getMaxSpellSlots(CharacterClass cls, String subclass, int lvl) {
        if (cls == CharacterClass.BARD || cls == CharacterClass.WIZARD || 
            cls == CharacterClass.DRUID || cls == CharacterClass.CLERIC || 
            cls == CharacterClass.SORCERER) {
            return switch (lvl) {
                case 1 -> new int[]{0, 2, 0, 0, 0, 0};
                case 2 -> new int[]{0, 3, 0, 0, 0, 0};
                case 3 -> new int[]{0, 4, 2, 0, 0, 0};
                case 4 -> new int[]{0, 4, 3, 0, 0, 0};
                case 5 -> new int[]{0, 4, 3, 2, 0, 0};
                case 6 -> new int[]{0, 4, 3, 3, 0, 0};
                case 7 -> new int[]{0, 4, 3, 3, 1, 0};
                case 8 -> new int[]{0, 4, 3, 3, 2, 0};
                case 9 -> new int[]{0, 4, 3, 3, 3, 1};
                case 10 -> new int[]{0, 4, 3, 3, 3, 2};
                default -> {
                    if (lvl > 10) {
                        yield new int[]{0, 4, 3, 3, 3, 2};
                    }
                    yield new int[]{0, 0, 0, 0, 0, 0};
                }
            };
        }
        if (cls == CharacterClass.PALADIN || cls == CharacterClass.RANGER) {
            return switch (lvl) {
                case 1 -> new int[]{0, 0, 0, 0, 0, 0};
                case 2 -> new int[]{0, 2, 0, 0, 0, 0};
                case 3 -> new int[]{0, 3, 0, 0, 0, 0};
                case 4 -> new int[]{0, 3, 0, 0, 0, 0};
                case 5 -> new int[]{0, 4, 2, 0, 0, 0};
                case 6 -> new int[]{0, 4, 2, 0, 0, 0};
                case 7 -> new int[]{0, 4, 3, 0, 0, 0};
                case 8 -> new int[]{0, 4, 3, 0, 0, 0};
                case 9 -> new int[]{0, 4, 3, 2, 0, 0};
                case 10 -> new int[]{0, 4, 3, 2, 0, 0};
                default -> {
                    if (lvl > 10) {
                        yield new int[]{0, 4, 3, 2, 0, 0};
                    }
                    yield new int[]{0, 0, 0, 0, 0, 0};
                }
            };
        }
        if (cls == CharacterClass.WARLOCK) {
            return switch (lvl) {
                case 1 -> new int[]{0, 1, 0, 0, 0, 0};
                case 2 -> new int[]{0, 2, 0, 0, 0, 0};
                case 3 -> new int[]{0, 0, 2, 0, 0, 0};
                case 4 -> new int[]{0, 0, 2, 0, 0, 0};
                case 5 -> new int[]{0, 0, 0, 2, 0, 0};
                case 6 -> new int[]{0, 0, 0, 2, 0, 0};
                case 7 -> new int[]{0, 0, 0, 0, 2, 0};
                case 8 -> new int[]{0, 0, 0, 0, 2, 0};
                case 9 -> new int[]{0, 0, 0, 0, 0, 2};
                case 10 -> new int[]{0, 0, 0, 0, 0, 2};
                default -> {
                    if (lvl > 10) {
                        yield new int[]{0, 0, 0, 0, 0, 2};
                    }
                    yield new int[]{0, 0, 0, 0, 0, 0};
                }
            };
        }
        if ((cls == CharacterClass.WARRIOR && SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subclass)) ||
            (cls == CharacterClass.ROGUE && SubclassIdentifiers.ARCANE_TRICKSTER.equals(subclass))) {
            return switch (lvl) {
                case 1 -> new int[]{0, 0, 0, 0, 0, 0};
                case 2 -> new int[]{0, 0, 0, 0, 0, 0};
                case 3 -> new int[]{0, 2, 0, 0, 0, 0};
                case 4 -> new int[]{0, 3, 0, 0, 0, 0};
                case 5 -> new int[]{0, 3, 0, 0, 0, 0};
                case 6 -> new int[]{0, 3, 0, 0, 0, 0};
                case 7 -> new int[]{0, 4, 2, 0, 0, 0};
                case 8 -> new int[]{0, 4, 2, 0, 0, 0};
                case 9 -> new int[]{0, 4, 2, 0, 0, 0};
                case 10 -> new int[]{0, 4, 3, 0, 0, 0};
                default -> {
                    if (lvl > 10) {
                        yield new int[]{0, 4, 3, 0, 0, 0};
                    }
                    yield new int[]{0, 0, 0, 0, 0, 0};
                }
            };
        }
        return new int[]{0, 0, 0, 0, 0, 0};
    }

    public java.util.List<String> getKnownCantrips() { return knownCantrips; }
    public java.util.List<String> getKnownSpells() { return knownSpells; }
    public void setKnownCantrips(java.util.Collection<String> cantrips) {
        this.knownCantrips.clear();
        if (cantrips != null) this.knownCantrips.addAll(cantrips);
    }
    public void setKnownSpells(java.util.Collection<String> spells) {
        this.knownSpells.clear();
        if (spells != null) this.knownSpells.addAll(spells);
    }

}
