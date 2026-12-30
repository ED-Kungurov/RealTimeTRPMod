package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.character.*;
import com.dndmod.dndmod.network.packet.ApplyASIPacket;
import com.dndmod.dndmod.network.packet.LevelUpPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;





public class LevelUpScreen extends Screen {

    private final int panelW = 240;
    private final int panelH = 200;

    private static final int COL_TITLE = 0x404040;
    private static final int COL_LABEL = 0x404040;
    private static final int COL_VALUE = 0x505050;
    private static final int COL_GREEN = 0x3F7A27;
    private static final int COL_RED   = 0xFF5555;

    private final Screen parentSheet;


    private int[] originalBaseScores = null;
    private final int[] allocatedPoints = new int[AbilityType.COUNT];
    private int remainingPoints = 2;

    private boolean lastHasPendingASI = false;
    private String monsterWarning = "";
    private double scrollAmount = 0.0;
    private int totalHeight = 0;
    private int viewportHeight = 0;

    private Button confirmBtn;
    private Button levelUpBtn;
    private Button backBtn;

    private String selectedSubclass = "";
    private String selectedFightingStyle = "";
    private String selectedSubclassOption = "";
    private String selectedArtisanTool = "";
    private String hoveredTooltip = null;

    private String selectedASISelectionType = "asi";
    private String chosenFeatId = "none";
    private final java.util.List<Skill> selectedNewExpertise = new java.util.ArrayList<>();
    private final java.util.List<Skill> selectedNewSkills = new java.util.ArrayList<>();

    private String selectedSpell1 = "";
    private String selectedSpell2 = "";
    private boolean isChoosingSpell1 = false;
    private boolean isChoosingSpell2 = false;

    private boolean awaitingHpRoll = false;
    private boolean showingHpRollAnim = false;
    private int levelBeforeRoll = -1;
    private int hpRollDieSides = 8;
    private int hpRollValue = 1;
    private int hpRollConMod = 0;
    private long hpRollStartMs = 0L;

    // Встроенный бросок кости хитов прямо в строке изменения ОЗ (сохраняется на сервере за уровнем)
    private boolean awaitingInlineHpRoll = false;
    private long inlineHpRollAnimStartMs = 0L;

    public boolean isAwaitingInlineHpRoll() {
        return awaitingInlineHpRoll;
    }

    public void onInlineHpRollReceived(int value) {
        this.awaitingInlineHpRoll = false;
        this.inlineHpRollAnimStartMs = net.minecraft.Util.getMillis();
        updateButtonsActive();
    }

    private boolean needsInlineHpRoll(boolean pendingASI) {
        return ClientCharacterData.worldGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE
                && !pendingASI
                && (ClientCharacterData.level + 1) >= 2;
    }

    private boolean hasPendingHpRollForNextLevel() {
        int nextLevel = ClientCharacterData.level + 1;
        return ClientCharacterData.pendingHpRollLevel == nextLevel
                && ClientCharacterData.pendingHpRollValue > 0;
    }

    private int getInlineOldHp() {
        int oldConScore = originalBaseScores != null
                ? originalBaseScores[AbilityType.CONSTITUTION.ordinal()]
                : ClientCharacterData.abilityScores.getBase(AbilityType.CONSTITUTION);
        int racialConBonus = ClientCharacterData.characterSubrace.getTotalBonus(
                AbilityType.CONSTITUTION, ClientCharacterData.abilityScores.getChosenBonusType());
        return calculateClientMaxHp(ClientCharacterData.level, oldConScore + racialConBonus);
    }

    public boolean isAwaitingHpRoll() {
        return awaitingHpRoll;
    }

    public int getLevelBeforeRoll() {
        return levelBeforeRoll;
    }

    public void clearAwaitingHpRoll() {
        this.awaitingHpRoll = false;
        this.levelBeforeRoll = -1;
    }

    public void startHpRollAnimation(int dieSides, int rolledValue, int conMod) {
        this.awaitingHpRoll = false;
        this.levelBeforeRoll = -1;
        this.showingHpRollAnim = true;
        this.hpRollDieSides = Math.max(4, dieSides);
        this.hpRollValue = Math.max(1, Math.min(this.hpRollDieSides, rolledValue));
        this.hpRollConMod = conMod;
        this.hpRollStartMs = net.minecraft.Util.getMillis();
    }

    public LevelUpScreen(Screen parentSheet) {
        super(Component.translatable("gui.dndmod.levelup.title"));
        this.parentSheet = parentSheet;
    }

    public Screen getParentSheet() {
        return parentSheet;
    }

    public String getSelectedSubclass() {
        return selectedSubclass;
    }

    private java.util.List<Skill> getEligibleLoreSkills() {
        java.util.List<Skill> list = new java.util.ArrayList<>();
        for (Skill s : Skill.values()) {
            if (s.isSavingThrow()) continue;
            if (!ClientCharacterData.hasProficiency(s)) {
                list.add(s);
            }
        }
        list.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));
        return list;
    }

    private java.util.List<Skill> getEligibleTigerSkills() {
        java.util.List<Skill> pool = java.util.List.of(Skill.ACROBATICS, Skill.ATHLETICS, Skill.SURVIVAL, Skill.STEALTH);
        java.util.List<Skill> list = new java.util.ArrayList<>();
        for (Skill s : pool) {
            if (!ClientCharacterData.hasProficiency(s)) {
                list.add(s);
            }
        }
        list.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));
        return list;
    }

    private java.util.List<com.dndmod.dndmod.spell.Spell> getAvailableMagicalSecretsSpells() {
        java.util.List<com.dndmod.dndmod.spell.Spell> list = new java.util.ArrayList<>();
        for (com.dndmod.dndmod.spell.Spell spell : com.dndmod.dndmod.spell.SpellRegistry.getRegisteredSpells().values()) {
            if (spell instanceof com.dndmod.dndmod.spell.FeatureSpell) continue;
            if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd
                    && (dd.isFeatureLike() || dd.isPassiveFeature() || !dd.getPairedParentSpellId().isEmpty())) {
                continue;
            }
            if (spell.getLevel() < 0 || spell.getLevel() > 3) continue;
            var allowed = spell.getAllowedClasses();
            if (allowed == null || allowed.isEmpty()) continue;
            if (allowed.size() == 1 && allowed.contains(CharacterClass.PALADIN)) continue;
            if (spell.getLevel() == 0 && ClientCharacterData.knownCantrips.contains(spell.getId())) continue;
            if (spell.getLevel() > 0 && ClientCharacterData.knownSpells.contains(spell.getId())) continue;
            list.add(spell);
        }
        list.sort(java.util.Comparator.comparingInt(com.dndmod.dndmod.spell.Spell::getLevel)
                .thenComparing(com.dndmod.dndmod.spell.Spell::getName));
        return list;
    }

    private java.util.List<Skill> getEligibleExpertiseSkills() {
        java.util.List<Skill> list = new java.util.ArrayList<>();
        for (Skill s : Skill.values()) {
            if (s.isSavingThrow()) continue;
            if (ClientCharacterData.hasProficiency(s) && !ClientCharacterData.hasExpertise(s)) {
                list.add(s);
            }
        }
        list.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));
        return list;
    }

    private java.util.List<com.dndmod.dndmod.spell.Spell> getAvailableWizardSpells(int targetLevel) {
        java.util.List<com.dndmod.dndmod.spell.Spell> list = new java.util.ArrayList<>();
        int maxSelectableSpellLevel = 0;
        int[] slots = com.dndmod.dndmod.character.CharacterData.getMaxSpellSlots(com.dndmod.dndmod.character.CharacterClass.WIZARD, ClientCharacterData.characterSubclass, targetLevel);
        for (int i = 1; i <= 5; i++) {
            if (slots[i] > 0) {
                maxSelectableSpellLevel = i;
            }
        }
        for (com.dndmod.dndmod.spell.Spell spell : com.dndmod.dndmod.spell.SpellRegistry.getRegisteredSpells().values()) {
            if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd
                    && !dd.getPairedParentSpellId().isEmpty()) {
                continue;
            }
            if (spell.getAllowedClasses() != null && spell.getAllowedClasses().contains(com.dndmod.dndmod.character.CharacterClass.WIZARD)) {
                if (spell.getLevel() <= maxSelectableSpellLevel) {
                    list.add(spell);
                }
            }
        }
        return list;
    }

    private java.util.List<String> getAvailableFeats() {
        java.util.List<String> list = new java.util.ArrayList<>();
        boolean hasLightArmor = com.dndmod.dndmod.item.ArmorRegistry.isProficient(
        Minecraft.getInstance().player,
        ClientCharacterData.characterClass,
        com.dndmod.dndmod.item.ArmorType.LIGHT
        );
        if (!hasLightArmor && !ClientCharacterData.hasFeat("lightly_armored")) {
            list.add("lightly_armored");
        }
        if (!ClientCharacterData.hasFeat("savage_attacker")) {
            list.add("savage_attacker");
        }
        if (!ClientCharacterData.hasFeat("tavern_brawler")) {
            list.add("tavern_brawler");
        }
        if (!ClientCharacterData.hasFeat("tough")) {
            list.add("tough");
        }
        return list;
    }

    private int getPointsForFeat(String featId) {
        if (featId.equals("lightly_armored") || featId.equals("tavern_brawler")) {
            return 1;
        }
        return 0;
    }

    private void resetASISelection(String type) {
        selectedASISelectionType = type;
        originalBaseScores = ClientCharacterData.abilityScores.getBaseArray().clone();
        Arrays.fill(allocatedPoints, 0);
        if (type.equals("feat")) {
            java.util.List<String> avail = getAvailableFeats();
            chosenFeatId = avail.isEmpty() ? "none" : avail.get(0);
            remainingPoints = getPointsForFeat(chosenFeatId);
        } else {
            remainingPoints = 2;
            chosenFeatId = "none";
        }
        updateButtonsActive();
    }

    private void initASI() {
        if (originalBaseScores == null) {
            originalBaseScores = ClientCharacterData.abilityScores.getBaseArray().clone();
            Arrays.fill(allocatedPoints, 0);

            selectedASISelectionType = "asi";
            chosenFeatId = "none";
            remainingPoints = 2;
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        int expected = ClassFeatureRegistry.getExpectedASICount(ClientCharacterData.characterClass, ClientCharacterData.level);
        boolean hasPending = ClientCharacterData.appliedASICount < expected;
        return !hasPending;
    }

    @Override
    protected void init() {
        this.clearWidgets();

        if (selectedFightingStyle.isEmpty()) {
            boolean nextLevelHasAdditionalStyle = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1, ClientCharacterData.characterSubclass)
            .stream().anyMatch(f -> f.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE);
            if (nextLevelHasAdditionalStyle) {
                selectedFightingStyle = ClientCharacterData.fightingStyle2;
            } else {
                selectedFightingStyle = ClientCharacterData.fightingStyle;
            }
        }

        if (selectedSubclassOption.isEmpty()) {
            String currentOptions = ClientCharacterData.subclassOption;
            int targetL = lastHasPendingASI ? ClientCharacterData.level : (ClientCharacterData.level + 1);
            if (ClientCharacterData.characterClass == CharacterClass.RANGER) {
                java.util.List<String> lvlOptions = java.util.Collections.emptyList();
                if (SubclassIdentifiers.HUNTER.equals(ClientCharacterData.characterSubclass)) {
                    lvlOptions = targetL == 3 ?
                    java.util.List.of("horde_breaker", "giant_slayer", "colossus_slayer") :
                    (targetL == 7 ? java.util.List.of("multiattack_defense", "escape_the_horde", "steel_will") : java.util.Collections.emptyList());
                } else if (SubclassIdentifiers.BEAST_MASTER.equals(ClientCharacterData.characterSubclass)) {
                    if (targetL == 3) {
                        lvlOptions = java.util.List.of("beast_companion_wolf", "beast_companion_phantom");
                    }
                }

                String found = "";
                if (currentOptions != null && !currentOptions.isEmpty()) {
                    java.util.List<String> currentList = java.util.Arrays.asList(currentOptions.split(","));
                    for (String opt : lvlOptions) {
                        if (currentList.contains(opt)) {
                            found = opt;
                            break;
                        }
                    }
                }
                selectedSubclassOption = found;
            } else {
                selectedSubclassOption = currentOptions;
            }
        }

        int expected = ClassFeatureRegistry.getExpectedASICount(ClientCharacterData.characterClass, ClientCharacterData.level);
        boolean hasPending = ClientCharacterData.appliedASICount < expected;
        lastHasPendingASI = hasPending;

        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;
        int y = cy - panelH / 2;

        boolean showASITable = hasPending;
        if (!hasPending) {
            boolean nextLevelHasASI = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1)
            .stream().anyMatch(f -> f.getType() == ClassFeatureType.ABILITY_SCORE_IMPROVEMENT);
            if (nextLevelHasASI) {
                showASITable = true;
            }
        }

        if (showASITable) {
            initASI();
        } else {
            originalBaseScores = null;
            Arrays.fill(allocatedPoints, 0);
            remainingPoints = 0;
            selectedASISelectionType = "asi";
            chosenFeatId = "none";
        }

        if (hasPending) {
            confirmBtn = Button.builder(Component.translatable("gui.dndmod.levelup.confirm"), btn -> {
                if (remainingPoints == 0 && originalBaseScores != null) {
                    int[] newBase = new int[AbilityType.COUNT];
                    for (int i = 0; i < AbilityType.COUNT; i++) {
                        newBase[i] = originalBaseScores[i] + allocatedPoints[i];
                    }
                    java.util.List<String> expertiseIds = new java.util.ArrayList<>();
                    for (Skill s : selectedNewExpertise) {
                        expertiseIds.add(s.getId());
                    }
                    PacketDistributor.sendToServer(new ApplyASIPacket(newBase, selectedFightingStyle, chosenFeatId, expertiseIds));

                    selectedNewExpertise.clear();
                    originalBaseScores = null;
                    if (parentSheet != null) {
                        Minecraft.getInstance().setScreen(parentSheet);
                    } else {
                        this.onClose();
                    }
                }
            }).pos(cx - 60, y + panelH - 46).size(120, 20).build();
            this.addRenderableWidget(confirmBtn);
            updateButtonsActive();
        } else {
            levelUpBtn = Button.builder(Component.translatable("gui.dndmod.levelup.button"), btn -> {
                double px = Minecraft.getInstance().player.getX();
                double py = Minecraft.getInstance().player.getY();
                double pz = Minecraft.getInstance().player.getZ();
                net.minecraft.world.phys.AABB checkArea = new net.minecraft.world.phys.AABB(px - 8.0, py - 5.0, pz - 8.0, px + 8.0, py + 5.0, pz + 8.0);
                java.util.List<net.minecraft.world.entity.monster.Monster> monsters = Minecraft.getInstance().level.getEntitiesOfClass(
                net.minecraft.world.entity.monster.Monster.class,
                checkArea,
                (m) -> m.isPreventingPlayerRest(Minecraft.getInstance().player)
                );
                if (!monsters.isEmpty()) {
                    Minecraft.getInstance().player.displayClientMessage(Component.translatable("gui.dndmod.levelup.monsters_nearby"), true);
                    this.onClose();
                    return;
                }
                monsterWarning = "";

                int[] newBase;
                if (originalBaseScores != null) {
                    newBase = new int[AbilityType.COUNT];
                    for (int i = 0; i < AbilityType.COUNT; i++) {
                        newBase[i] = originalBaseScores[i] + allocatedPoints[i];
                    }
                } else {
                    newBase = new int[0];
                }
                java.util.List<String> expertiseIds = new java.util.ArrayList<>();
                for (Skill s : selectedNewExpertise) {
                    expertiseIds.add(s.getId());
                }
                java.util.List<String> chosenSkillIds = new java.util.ArrayList<>();
                for (Skill s : selectedNewSkills) {
                    chosenSkillIds.add(s.getId());
                }
                java.util.List<String> chosenSpells = new java.util.ArrayList<>();
                String subForSend = selectedSubclass.isEmpty() ? ClientCharacterData.characterSubclass : selectedSubclass;
                boolean isLoreSecretsSend = (ClientCharacterData.characterClass == CharacterClass.BARD
                        && (ClientCharacterData.level + 1) == 6
                        && SubclassIdentifiers.COLLEGE_OF_LORE.equals(subForSend));
                if (ClientCharacterData.characterClass == com.dndmod.dndmod.character.CharacterClass.WIZARD || isLoreSecretsSend) {
                    if (!selectedSpell1.isEmpty()) {
                        chosenSpells.add(selectedSpell1);
                    }
                    if (!selectedSpell2.isEmpty()) {
                        chosenSpells.add(selectedSpell2);
                    }
                }
                boolean expectsDiceHpRoll = needsInlineHpRoll(lastHasPendingASI) && !hasPendingHpRollForNextLevel();
                PacketDistributor.sendToServer(new LevelUpPacket(
                        newBase, selectedSubclass, selectedFightingStyle, chosenFeatId, expertiseIds, chosenSkillIds,
                        selectedSubclassOption, chosenSpells, java.util.Collections.emptyList(), "none", "none",
                        java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList(),
                        selectedArtisanTool
                ));

                selectedNewExpertise.clear();
                selectedNewSkills.clear();
                selectedSubclass = "";
                selectedSubclassOption = "";
                selectedArtisanTool = "";
                selectedFightingStyle = "";
                selectedSpell1 = "";
                selectedSpell2 = "";
                isChoosingSpell1 = false;
                isChoosingSpell2 = false;
                originalBaseScores = null;
                if (expectsDiceHpRoll) {
                    // Ждём SyncCharacterPacket с результатом броска кости хитов, чтобы показать 3D-анимацию куба
                    levelBeforeRoll = ClientCharacterData.level;
                    awaitingHpRoll = true;
                    if (levelUpBtn != null) levelUpBtn.active = false;
                    if (backBtn != null) backBtn.active = false;
                } else {
                    this.onClose();
                }
            }).pos(cx - 70, y + panelH - 46).size(140, 20).build();
            this.addRenderableWidget(levelUpBtn);

            backBtn = Button.builder(Component.translatable("gui.dndmod.levelup.back"), btn -> {
                if (parentSheet != null) {
                    Minecraft.getInstance().setScreen(parentSheet);
                } else {
                    this.onClose();
                }
            }).pos(cx - 45, y + panelH - 24).size(90, 20).build();
            this.addRenderableWidget(backBtn);

            this.addRenderableWidget(Button.builder(
            Component.translatable("gui.dndmod.progress"),
            btn -> Minecraft.getInstance().setScreen(new ProgressionRoadmapScreen(this))
            ).pos(cx + panelW / 2 + 5, y + 10).size(75, 20).build());

            updateButtonsActive();

            // Автоматически пробрасываем куб ХП один раз при открытии окна (после отмены результат уже сохранён на сервере)
            if (needsInlineHpRoll(hasPending) && !hasPendingHpRollForNextLevel() && !awaitingInlineHpRoll) {
                awaitingInlineHpRoll = true;
                PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.RollLevelUpHpPacket());
            }
        }
    }

    private int calculateClientMaxHp(int targetLevel, int conScore) {
        if (!ClientCharacterData.characterCreated) return 20;
        int baseHp = CharacterRules.calculateMaxHp(
        true,
        ClientCharacterData.characterClass,
        ClientCharacterData.characterSubclass,
        targetLevel,
        AbilityType.modifier(conScore),
        ClientCharacterData.hasFeature(ClassFeatureType.DRACONIC_RESILIENCE),
        ClientCharacterData.rolledHpRolls
        );
        if (ClientCharacterData.characterSubrace == CharacterSubrace.HILL_DWARF) {
            baseHp += targetLevel;
        }
        return Math.max(1, baseHp);
    }

    private List<String> getFeaturesList(boolean pendingASI, int conScore) {
        List<String> list = new ArrayList<>();
        int targetLevel = pendingASI ? ClientCharacterData.level : (ClientCharacterData.level + 1);


        int oldLevel = pendingASI ? ClientCharacterData.level : ClientCharacterData.level;
        int oldConScore = originalBaseScores != null
        ? originalBaseScores[AbilityType.CONSTITUTION.ordinal()]
        : ClientCharacterData.abilityScores.getBase(AbilityType.CONSTITUTION);
        int racialConBonus = ClientCharacterData.characterSubrace.getTotalBonus(AbilityType.CONSTITUTION, ClientCharacterData.abilityScores.getChosenBonusType());

        int oldHp = calculateClientMaxHp(oldLevel, oldConScore + racialConBonus);
        int newHp = calculateClientMaxHp(targetLevel, conScore);

        if (ClientCharacterData.worldGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE
                && !pendingASI && targetLevel >= 2) {
            int hitDie = CharacterRules.getHitDieSize(ClientCharacterData.characterClass);
            if (ClientCharacterData.pendingHpRollLevel == targetLevel && ClientCharacterData.pendingHpRollValue > 0) {
                int rolled = ClientCharacterData.pendingHpRollValue;
                int gained = Math.max(1, rolled + AbilityType.modifier(conScore));
                list.add(Component.translatable("gui.dndmod.levelup.hp_rolled_preview",
                        oldHp, oldHp + gained, rolled, AbilityType.formatModifier(conScore)).getString());
            } else {
                list.add(Component.translatable("gui.dndmod.levelup.hp_roll_preview",
                        oldHp, hitDie, AbilityType.formatModifier(conScore)).getString());
            }
        } else if (newHp > oldHp || !pendingASI) {
            list.add(Component.translatable("gui.dndmod.levelup.max_hp", newHp, oldHp).getString());
        }


        int prevLvl = targetLevel - 1;
        if (prevLvl >= 1) {
            int prevProf = AbilityScores.getProficiencyBonus(prevLvl);
            int currProf = AbilityScores.getProficiencyBonus(targetLevel);
            if (currProf > prevProf) {
                list.add(Component.translatable("gui.dndmod.levelup.prof_bonus", currProf, prevProf).getString());
            }
        }


        String sub = ClientCharacterData.characterSubclass.isEmpty() ? selectedSubclass : ClientCharacterData.characterSubclass;


        int[] currentMaxSlots = com.dndmod.dndmod.character.CharacterData.getMaxSpellSlots(ClientCharacterData.characterClass, sub, targetLevel);
        int[] prevMaxSlots = (targetLevel > 1)
        ? com.dndmod.dndmod.character.CharacterData.getMaxSpellSlots(ClientCharacterData.characterClass, sub, targetLevel - 1)
        : new int[6];

        for (int slotLevel = 1; slotLevel <= 5; slotLevel++) {
            int curr = currentMaxSlots[slotLevel];
            int prev = prevMaxSlots[slotLevel];
            if (curr != prev) {
                if (prev == 0) {
                    list.add(Component.translatable("gui.dndmod.levelup.spell_slots", slotLevel, curr).getString());
                } else {
                    list.add(Component.translatable("gui.dndmod.levelup.spell_slots_change", slotLevel, curr, prev).getString());
                }
            }
        }


        int chaIdx = AbilityType.CHARISMA.ordinal();
        int currentChaBase = (originalBaseScores != null) ? originalBaseScores[chaIdx] + allocatedPoints[chaIdx] : ClientCharacterData.abilityScores.getBase(AbilityType.CHARISMA);
        int racialChaBonus = ClientCharacterData.characterSubrace.getTotalBonus(AbilityType.CHARISMA, ClientCharacterData.abilityScores.getChosenBonusType());
        int finalChaScore = currentChaBase + racialChaBonus;
        int chaMod = AbilityType.modifier(finalChaScore);

        int oldChaBase = originalBaseScores != null
        ? originalBaseScores[chaIdx]
        : ClientCharacterData.abilityScores.getBase(AbilityType.CHARISMA);
        int oldChaScore = oldChaBase + racialChaBonus;
        int oldChaMod = AbilityType.modifier(oldChaScore);

        String resourceKey = switch (ClientCharacterData.characterClass) {
            case BARBARIAN -> "gui.dndmod.resource.rage";
            case DRUID -> "gui.dndmod.resource.wild_shape";
            case CLERIC -> "gui.dndmod.resource.channel_divinity";
            case SORCERER -> "gui.dndmod.resource.sorcery_points";
            case WARRIOR -> SubclassIdentifiers.BATTLE_MASTER.equals(sub) ? "gui.dndmod.resource.superiority_dice" : null;
            default -> null;
        };

        if (resourceKey != null) {
            String resourceName = Component.translatable(resourceKey).getString();
            int oldResource = calculateMaxClassResource(ClientCharacterData.characterClass, ClientCharacterData.level, oldChaMod, ClientCharacterData.characterSubclass);
            int newResource = calculateMaxClassResource(ClientCharacterData.characterClass, targetLevel, chaMod, sub);
            if (newResource != oldResource) {
                if (oldResource == 0) {
                    list.add(Component.translatable("gui.dndmod.levelup.resource_new", resourceName, newResource).getString());
                } else {
                    list.add(Component.translatable("gui.dndmod.levelup.resource_change", resourceName, newResource, oldResource).getString());
                }
            }
        }

        for (ClassFeature f : ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, targetLevel, sub)) {
            list.add(f.getDisplayName());
        }

        if (ClientCharacterData.characterClass == CharacterClass.DRUID) {
            for (com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo form : com.dndmod.dndmod.spell.WildShapeFormRegistry.getAllForms().values()) {
                if (form.requiredLevel() == targetLevel) {
                    list.add(Component.translatable("gui.dndmod.levelup.new_shape", form.getDisplayName()).getString());
                }
            }
        }

        return list;
    }

    private int calculateMaxClassResource(CharacterClass cls, int lvl, int charismaMod, String subclass) {
        return CharacterRules.getMaxClassResource(cls, subclass, lvl, charismaMod, ClientCharacterData.hasFeat("martial_adept"));
    }

    private void updateButtonsActive() {
        int expected = ClassFeatureRegistry.getExpectedASICount(ClientCharacterData.characterClass, ClientCharacterData.level);
        boolean hasPending = ClientCharacterData.appliedASICount < expected;

        int targetLevelForExpertise = hasPending ? ClientCharacterData.level : (ClientCharacterData.level + 1);
        int expectedExpertise = ClassFeatureRegistry.getExpectedExpertiseCount(ClientCharacterData.characterClass, targetLevelForExpertise);
        int neededExpertise = expectedExpertise - ClientCharacterData.expertiseSkills.size();
        boolean expertiseComplete = true;
        if (neededExpertise > 0) {
            if (selectedNewExpertise.size() != neededExpertise) {
                expertiseComplete = false;
            }
        }

        String finalSub = selectedSubclass.isEmpty() ? ClientCharacterData.characterSubclass : selectedSubclass;
        boolean needsLoreSkills = (ClientCharacterData.characterClass == CharacterClass.BARD && targetLevelForExpertise == 3 && SubclassIdentifiers.COLLEGE_OF_LORE.equals(finalSub));
        boolean needsTigerSkills = (ClientCharacterData.characterClass == CharacterClass.BARBARIAN
                && targetLevelForExpertise == 6
                && SubclassIdentifiers.TOTEM_WARRIOR.equals(finalSub)
                && "aspect_tiger".equals(selectedSubclassOption));
        boolean loreSkillsComplete = true;
        if (needsLoreSkills) {
            java.util.List<Skill> eligibleLoreSkills = getEligibleLoreSkills();
            int expectedCount = Math.min(3, eligibleLoreSkills.size());
            if (selectedNewSkills.size() != expectedCount) {
                loreSkillsComplete = false;
            }
        } else if (needsTigerSkills) {
            java.util.List<Skill> eligibleTigerSkills = getEligibleTigerSkills();
            int expectedCount = Math.min(2, eligibleTigerSkills.size());
            if (selectedNewSkills.size() != expectedCount) {
                loreSkillsComplete = false;
            }
        }

        if (hasPending) {
            if (confirmBtn != null) {
                boolean active = (remainingPoints == 0) && expertiseComplete && loreSkillsComplete;
                if (selectedASISelectionType.equals("feat") && chosenFeatId.equals("none")) {
                    active = false;
                }
                confirmBtn.active = active;
            }
        } else {
            if (levelUpBtn != null) {
                boolean nextLevelHasASI = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1)
                .stream().anyMatch(f -> f.getType() == ClassFeatureType.ABILITY_SCORE_IMPROVEMENT);
                ClassFeature subclassFeature = ClassFeatureRegistry.getSubclassSelectionFeature(ClientCharacterData.characterClass, ClientCharacterData.level + 1);
                boolean nextLevelHasSubclass = (subclassFeature != null && ClientCharacterData.characterSubclass.isEmpty());
                boolean nextLevelHasFightingStyle = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1)
                .stream().anyMatch(f -> f.getType() == ClassFeatureType.FIGHTING_STYLE);
                boolean nextLevelHasAdditionalStyle = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1, ClientCharacterData.characterSubclass)
                .stream().anyMatch(f -> f.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE);
                boolean needsStyleSelection = (nextLevelHasFightingStyle && (ClientCharacterData.fightingStyle.equals("none") || ClientCharacterData.fightingStyle.isEmpty()))
                || (nextLevelHasAdditionalStyle && (ClientCharacterData.fightingStyle2.equals("none") || ClientCharacterData.fightingStyle2.isEmpty()));

                int targetLvl = lastHasPendingASI ? ClientCharacterData.level : (ClientCharacterData.level + 1);
                boolean nextLevelHasSubclassOption = (ClientCharacterData.characterClass == CharacterClass.RANGER &&
                ((SubclassIdentifiers.HUNTER.equals(finalSub) && (targetLvl == 3 || targetLvl == 7)) ||
                (SubclassIdentifiers.BEAST_MASTER.equals(finalSub) && targetLvl == 3)))
                || (ClientCharacterData.characterClass == CharacterClass.BARBARIAN
                && SubclassIdentifiers.TOTEM_WARRIOR.equals(finalSub) && targetLvl == 6);
                boolean needsSubclassOptionSelection = nextLevelHasSubclassOption && (selectedSubclassOption.isEmpty() || selectedSubclassOption.equals("none"));

                boolean nextLevelHasArtisanTool = (targetLvl == 3
                        && ClientCharacterData.characterClass == CharacterClass.WARRIOR
                        && SubclassIdentifiers.BATTLE_MASTER.equals(finalSub));
                boolean hasUnownedArtisanTool = false;
                if (nextLevelHasArtisanTool) {
                    for (ArtisanTool t : ArtisanTool.selectableValues()) {
                        if (!ClientCharacterData.hasArtisanTool(t)) {
                            hasUnownedArtisanTool = true;
                            break;
                        }
                    }
                }
                boolean needsArtisanToolSelection = nextLevelHasArtisanTool && hasUnownedArtisanTool
                        && (selectedArtisanTool.isEmpty() || ClientCharacterData.hasArtisanTool(ArtisanTool.fromId(selectedArtisanTool)));

                boolean active = expertiseComplete && loreSkillsComplete;
                // ФИКС БАГА: Ранее needsSubclassOptionSelection вычислялся, но не блокировал кнопку подтверждения,
                // из-за чего следопыт мог повысить уровень без выбора опции Охотника / Повелителя зверей.
                if (needsSubclassOptionSelection) {
                    active = false;
                }
                if (needsArtisanToolSelection) {
                    active = false;
                }
                if (nextLevelHasASI) {
                    if (remainingPoints > 0) {
                        active = false;
                    }
                    if (selectedASISelectionType.equals("feat") && chosenFeatId.equals("none")) {
                        active = false;
                    }
                }
                if (nextLevelHasSubclass && selectedSubclass.isEmpty()) {
                    active = false;
                }
                if (needsStyleSelection && (selectedFightingStyle.isEmpty() || selectedFightingStyle.equals("none"))) {
                    active = false;
                }
                boolean spellsComplete = true;
                boolean isLoreSecrets = (ClientCharacterData.characterClass == CharacterClass.BARD
                        && targetLvl == 6
                        && SubclassIdentifiers.COLLEGE_OF_LORE.equals(finalSub));
                if (ClientCharacterData.characterClass == CharacterClass.WIZARD || isLoreSecrets) {
                    java.util.List<com.dndmod.dndmod.spell.Spell> availableSpells = isLoreSecrets
                            ? getAvailableMagicalSecretsSpells()
                            : getAvailableWizardSpells(targetLvl);
                    int neededSpells = Math.min(2, availableSpells.size());
                    if (neededSpells == 1) {
                        if (selectedSpell1.isEmpty()) {
                            spellsComplete = false;
                        }
                    } else if (neededSpells >= 2) {
                        if (selectedSpell1.isEmpty() || selectedSpell2.isEmpty() || selectedSpell1.equals(selectedSpell2)) {
                            spellsComplete = false;
                        }
                    }
                }
                if (!spellsComplete) {
                    active = false;
                }
                if (needsInlineHpRoll(lastHasPendingASI) && !hasPendingHpRollForNextLevel()) {
                    active = false;
                }

                levelUpBtn.active = active;
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, totalHeight - viewportHeight);
        this.scrollAmount = Math.max(0.0, Math.min(this.scrollAmount - scrollY * 10, (double) maxScroll));
        return true;
    }

    private static final class LayoutMetrics {
        int featuresTitleY;
        List<String> features;
        int[] featureYOffsets;
        boolean hasInlineHpRow = false;
        int targetLevel;
        ClassFeature subclassFeature;
        boolean needsSubclassSelection;
        int subclassTitleY = -1;
        int[] subclassRowYOffsets = new int[0];
        String finalSubClass;
        boolean nextLevelHasSubclassOption;
        int subclassOptionTitleY = -1;
        int[] subclassOptionRowYOffsets = new int[0];
        java.util.List<String> subOptionIds = java.util.Collections.emptyList();
        java.util.List<String> subOptionNames = java.util.Collections.emptyList();
        boolean nextLevelHasArtisanTool;
        int artisanToolTitleY = -1;
        int[] artisanToolRowYOffsets = new int[0];
        boolean nextLevelHasAdditionalStyle;
        boolean canChangeStyle;
        int fightingStyleTitleY = -1;
        int[] fightingStyleRowYOffsets = new int[0];
        java.util.List<FightingStyle> styleOptions = new java.util.ArrayList<>();
        java.util.List<Skill> eligibleSkills;
        int neededExpertiseCount;
        boolean showExpertiseSelection;
        int expertiseTitleY = -1;
        int[] expertiseRowYOffsets = new int[0];
        boolean showLoreSkillSelection;
        boolean isTigerSkillSelection;
        int requiredExtraSkillCount;
        java.util.List<Skill> eligibleLoreSkills;
        int loreSkillsTitleY = -1;
        int[] loreSkillsRowYOffsets = new int[0];
        boolean showASITable;
        int asiTitleY = -1;
        int asiTypeSelectorY = -1;
        int featListTitleY = -1;
        int[] featRowYOffsets = new int[0];
        java.util.List<String> availableFeats = new java.util.ArrayList<>();
        int[] asiRowYOffsets = new int[AbilityType.COUNT];
        boolean showSpellSelection;
        int spellSelectionTitleY = -1;
        int spell1BtnY = -1;
        int spell2BtnY = -1;
        int spellListStartY = -1;
        java.util.List<com.dndmod.dndmod.spell.Spell> availableWizardSpells = new java.util.ArrayList<>();
        int neededSpells = 0;
        int totalHeight;
    }

    private LayoutMetrics computeLayout(boolean hasPending, int finalConScore) {
        LayoutMetrics m = new LayoutMetrics();
        int currentY = 0;

        currentY += 4;
        m.featuresTitleY = currentY;
        currentY += 12;

        m.features = getFeaturesList(hasPending, finalConScore);
        m.featureYOffsets = new int[m.features.size()];
        m.hasInlineHpRow = needsInlineHpRoll(hasPending) && !m.features.isEmpty();
        if (m.features.isEmpty()) {
            currentY += 12;
        } else {
            for (int i = 0; i < m.features.size(); i++) {
                m.featureYOffsets[i] = currentY;
                currentY += (i == 0 && m.hasInlineHpRow) ? 20 : 11;
            }
        }

        currentY += 10;

        m.targetLevel = hasPending ? ClientCharacterData.level : (ClientCharacterData.level + 1);
        m.subclassFeature = ClassFeatureRegistry.getSubclassSelectionFeature(ClientCharacterData.characterClass, m.targetLevel);
        m.needsSubclassSelection = (m.subclassFeature != null && ClientCharacterData.characterSubclass.isEmpty());

        if (m.needsSubclassSelection) {
            m.subclassTitleY = currentY;
            currentY += 14;
            List<String> options = m.subclassFeature.getData();
            m.subclassRowYOffsets = new int[options.size()];
            for (int i = 0; i < options.size(); i++) {
                m.subclassRowYOffsets[i] = currentY;
                currentY += 22;
            }
            currentY += 10;
        }

        m.finalSubClass = selectedSubclass.isEmpty() ? ClientCharacterData.characterSubclass : selectedSubclass;
        m.nextLevelHasSubclassOption = (ClientCharacterData.characterClass == CharacterClass.RANGER &&
        ((SubclassIdentifiers.HUNTER.equals(m.finalSubClass) && (m.targetLevel == 3 || m.targetLevel == 7)) ||
        (SubclassIdentifiers.BEAST_MASTER.equals(m.finalSubClass) && m.targetLevel == 3)))
        || (ClientCharacterData.characterClass == CharacterClass.BARBARIAN
        && SubclassIdentifiers.TOTEM_WARRIOR.equals(m.finalSubClass) && m.targetLevel == 6);

        if (SubclassIdentifiers.HUNTER.equals(m.finalSubClass)) {
            m.subOptionIds = m.targetLevel == 3 ?
            java.util.List.of("horde_breaker", "giant_slayer", "colossus_slayer") :
            java.util.List.of("multiattack_defense", "escape_the_horde", "steel_will");
        } else if (SubclassIdentifiers.BEAST_MASTER.equals(m.finalSubClass) && m.targetLevel == 3) {
            m.subOptionIds = java.util.List.of("beast_companion_wolf", "beast_companion_phantom");
        } else if (SubclassIdentifiers.TOTEM_WARRIOR.equals(m.finalSubClass) && m.targetLevel == 6) {
            m.subOptionIds = java.util.List.of("aspect_wolf", "aspect_bear", "aspect_eagle", "aspect_elk", "aspect_tiger");
        }

        if (!m.subOptionIds.isEmpty()) {
            java.util.List<String> localizedNames = new java.util.ArrayList<>(m.subOptionIds.size());
            for (String optId : m.subOptionIds) {
                localizedNames.add(Component.translatable("subclass_option.dndmod." + optId).getString());
            }
            m.subOptionNames = localizedNames;
        }

        if (m.nextLevelHasSubclassOption) {
            m.subclassOptionTitleY = currentY;
            currentY += 14;
            m.subclassOptionRowYOffsets = new int[m.subOptionIds.size()];
            for (int i = 0; i < m.subOptionIds.size(); i++) {
                m.subclassOptionRowYOffsets[i] = currentY;
                currentY += 22;
            }
            currentY += 10;
        }

        m.nextLevelHasArtisanTool = (m.targetLevel == 3
                && ClientCharacterData.characterClass == CharacterClass.WARRIOR
                && SubclassIdentifiers.BATTLE_MASTER.equals(m.finalSubClass));
        if (m.nextLevelHasArtisanTool) {
            m.artisanToolTitleY = currentY;
            currentY += 14;
            ArtisanTool[] tools = ArtisanTool.selectableValues();
            m.artisanToolRowYOffsets = new int[tools.length];
            for (int i = 0; i < tools.length; i++) {
                m.artisanToolRowYOffsets[i] = currentY;
                currentY += 22;
            }
            currentY += 10;
        }

        boolean nextLevelHasASI = false;
        if (!hasPending) {
            nextLevelHasASI = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1)
            .stream().anyMatch(f -> f.getType() == ClassFeatureType.ABILITY_SCORE_IMPROVEMENT);
        }
        m.showASITable = hasPending || nextLevelHasASI;

        boolean nextLevelHasFightingStyle = false;
        if (!hasPending) {
            nextLevelHasFightingStyle = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1)
            .stream().anyMatch(f -> f.getType() == ClassFeatureType.FIGHTING_STYLE);
            m.nextLevelHasAdditionalStyle = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, ClientCharacterData.level + 1, ClientCharacterData.characterSubclass)
            .stream().anyMatch(f -> f.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE);
        }

        boolean isFightingStyleClass = (ClientCharacterData.characterClass == CharacterClass.WARRIOR ||
        ClientCharacterData.characterClass == CharacterClass.PALADIN ||
        ClientCharacterData.characterClass == CharacterClass.RANGER);

        m.canChangeStyle = isFightingStyleClass && (m.showASITable || nextLevelHasFightingStyle || m.nextLevelHasAdditionalStyle);
        if (m.canChangeStyle) {
            m.styleOptions.addAll(FightingStyle.getAvailableStyles(ClientCharacterData.characterClass));
            m.fightingStyleTitleY = currentY;
            currentY += 14;
            m.fightingStyleRowYOffsets = new int[m.styleOptions.size()];
            for (int i = 0; i < m.styleOptions.size(); i++) {
                m.fightingStyleRowYOffsets[i] = currentY;
                currentY += 22;
            }
            currentY += 10;
        }

        m.eligibleSkills = getEligibleExpertiseSkills();
        int expectedExpertise = ClassFeatureRegistry.getExpectedExpertiseCount(ClientCharacterData.characterClass, m.targetLevel);
        m.neededExpertiseCount = expectedExpertise - ClientCharacterData.expertiseSkills.size();
        m.showExpertiseSelection = (m.neededExpertiseCount > 0 && !m.eligibleSkills.isEmpty());

        if (m.showExpertiseSelection) {
            m.expertiseTitleY = currentY;
            currentY += 14;
            m.expertiseRowYOffsets = new int[m.eligibleSkills.size()];
            for (int i = 0; i < m.eligibleSkills.size(); i++) {
                m.expertiseRowYOffsets[i] = currentY;
                currentY += 22;
            }
            currentY += 10;
        }

        String finalSub = selectedSubclass.isEmpty() ? ClientCharacterData.characterSubclass : selectedSubclass;
        boolean loreSkillsMode = (ClientCharacterData.characterClass == CharacterClass.BARD && m.targetLevel == 3 && SubclassIdentifiers.COLLEGE_OF_LORE.equals(finalSub));
        boolean tigerSkillsMode = (ClientCharacterData.characterClass == CharacterClass.BARBARIAN
                && m.targetLevel == 6
                && SubclassIdentifiers.TOTEM_WARRIOR.equals(finalSub)
                && "aspect_tiger".equals(selectedSubclassOption));
        m.isTigerSkillSelection = tigerSkillsMode;
        m.showLoreSkillSelection = loreSkillsMode || tigerSkillsMode;
        m.eligibleLoreSkills = tigerSkillsMode ? getEligibleTigerSkills() : getEligibleLoreSkills();
        m.requiredExtraSkillCount = tigerSkillsMode ? Math.min(2, m.eligibleLoreSkills.size()) : Math.min(3, m.eligibleLoreSkills.size());
        if (m.showLoreSkillSelection && !m.eligibleLoreSkills.isEmpty()) {
            m.loreSkillsTitleY = currentY;
            currentY += 14;
            m.loreSkillsRowYOffsets = new int[m.eligibleLoreSkills.size()];
            for (int i = 0; i < m.eligibleLoreSkills.size(); i++) {
                m.loreSkillsRowYOffsets[i] = currentY;
                currentY += 22;
            }
            currentY += 10;
        }

        if (m.showASITable) {
            m.asiTitleY = currentY;
            currentY += 14;

            m.availableFeats.addAll(getAvailableFeats());
            if (!m.availableFeats.isEmpty()) {
                m.asiTypeSelectorY = currentY;
                currentY += 24;
            } else {
                selectedASISelectionType = "asi";
                chosenFeatId = "none";
            }

            if (selectedASISelectionType.equals("feat")) {
                m.featListTitleY = currentY;
                currentY += 14;
                m.featRowYOffsets = new int[m.availableFeats.size()];
                for (int i = 0; i < m.availableFeats.size(); i++) {
                    m.featRowYOffsets[i] = currentY;
                    currentY += 22;
                }
                currentY += 10;
            }

            for (int i = 0; i < AbilityType.COUNT; i++) {
                m.asiRowYOffsets[i] = currentY;
                currentY += 20;
            }
        }

        boolean isLoreSecretsLayout = !hasPending
                && ClientCharacterData.characterClass == CharacterClass.BARD
                && m.targetLevel == 6
                && SubclassIdentifiers.COLLEGE_OF_LORE.equals(finalSub);
        m.showSpellSelection = (!hasPending && ClientCharacterData.characterClass == com.dndmod.dndmod.character.CharacterClass.WIZARD)
                || isLoreSecretsLayout;
        if (m.showSpellSelection) {
            m.availableWizardSpells = isLoreSecretsLayout
                    ? getAvailableMagicalSecretsSpells()
                    : getAvailableWizardSpells(m.targetLevel);
            m.neededSpells = Math.min(2, m.availableWizardSpells.size());
            if (m.neededSpells > 0) {
                m.spellSelectionTitleY = currentY;
                currentY += 14;

                m.spell1BtnY = currentY;
                currentY += 22;

                if (isChoosingSpell1) {
                    m.spellListStartY = currentY;
                    currentY += m.availableWizardSpells.size() * 20 + 10;
                }

                if (m.neededSpells >= 2) {
                    m.spell2BtnY = currentY;
                    currentY += 22;

                    if (isChoosingSpell2) {
                        m.spellListStartY = currentY;
                        currentY += m.availableWizardSpells.size() * 20 + 10;
                    }
                }
                currentY += 10;
            }
        }

        currentY += 4;
        m.totalHeight = currentY;
        return m;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (showingHpRollAnim) {
            if ((net.minecraft.Util.getMillis() - hpRollStartMs) >= 500L) {
                showingHpRollAnim = false;
                this.onClose();
            }
            return true;
        }
        if (awaitingHpRoll) {
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;
        int y = cy - panelH / 2;

        int innerTop = y + 36;
        int innerBottom = y + panelH - 52;

        if (mouseX >= x + 10 && mouseX <= x + panelW - 10 && mouseY >= innerTop && mouseY <= innerBottom) {
            int conIdx = AbilityType.CONSTITUTION.ordinal();
            int currentConBase = (originalBaseScores != null) ? originalBaseScores[conIdx] + allocatedPoints[conIdx] : ClientCharacterData.abilityScores.getBase(AbilityType.CONSTITUTION);
            int racialConBonus = ClientCharacterData.characterSubrace.getTotalBonus(AbilityType.CONSTITUTION, ClientCharacterData.abilityScores.getChosenBonusType());
            int finalConScore = currentConBase + racialConBonus;

            LayoutMetrics m = computeLayout(lastHasPendingASI, finalConScore);

            if (m.hasInlineHpRow && !hasPendingHpRollForNextLevel() && !awaitingInlineHpRoll) {
                int oldHp = getInlineOldHp();
                int hitDie = CharacterRules.getHitDieSize(ClientCharacterData.characterClass);
                String prefix = "• " + Component.translatable("gui.dndmod.levelup.hp_inline_prefix", oldHp).getString();
                String btnLabel = Component.translatable("gui.dndmod.levelup.roll_hp", hitDie).getString();
                int btnX = x + 25 + font.width(prefix);
                int btnY = innerTop + m.featureYOffsets[0] - (int) scrollAmount + 1;
                int btnW = font.width(btnLabel) + 10;
                int btnH = 16;
                if (mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= btnY && mouseY <= btnY + btnH) {
                    awaitingInlineHpRoll = true;
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.RollLevelUpHpPacket());
                    return true;
                }
            }

            if (m.needsSubclassSelection && m.subclassFeature != null) {
                List<String> options = m.subclassFeature.getData();
                for (int i = 0; i < options.size(); i++) {
                    String scName = options.get(i);
                    int screenRowY = m.subclassRowYOffsets[i] + innerTop - (int) scrollAmount;
                    if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY && mouseY <= screenRowY + 18) {
                        selectedSubclass = scName;
                        selectedNewSkills.clear();
                        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                        updateButtonsActive();
                        return true;
                    }
                }
            }

            if (m.nextLevelHasSubclassOption) {
                for (int i = 0; i < m.subOptionIds.size(); i++) {
                    String id = m.subOptionIds.get(i);
                    int screenRowY = m.subclassOptionRowYOffsets[i] + innerTop - (int) scrollAmount;
                    if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY && mouseY <= screenRowY + 18) {
                        if (!id.equals(selectedSubclassOption)) {
                            selectedSubclassOption = id;
                            if (!"aspect_tiger".equals(id)) {
                                selectedNewSkills.clear();
                            }
                        }
                        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                        updateButtonsActive();
                        return true;
                    }
                }
            }

            if (m.nextLevelHasArtisanTool) {
                ArtisanTool[] tools = ArtisanTool.selectableValues();
                for (int i = 0; i < tools.length; i++) {
                    ArtisanTool tool = tools[i];
                    int screenRowY = m.artisanToolRowYOffsets[i] + innerTop - (int) scrollAmount;
                    if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY && mouseY <= screenRowY + 18) {
                        if (!ClientCharacterData.hasArtisanTool(tool)) {
                            selectedArtisanTool = tool.getId();
                            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                            updateButtonsActive();
                        }
                        return true;
                    }
                }
            }

            if (m.canChangeStyle) {
                boolean isAdditional = m.nextLevelHasAdditionalStyle && (ClientCharacterData.fightingStyle2.equals("none") || ClientCharacterData.fightingStyle2.isEmpty());
                for (int i = 0; i < m.styleOptions.size(); i++) {
                    FightingStyle style = m.styleOptions.get(i);
                    int screenRowY = m.fightingStyleRowYOffsets[i] + innerTop - (int) scrollAmount;
                    if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY && mouseY <= screenRowY + 18) {
                        boolean isCurrentStyle = isAdditional && style.getId().equals(ClientCharacterData.fightingStyle);
                        if (style.isActive() && !isCurrentStyle) {
                            selectedFightingStyle = style.getId();
                            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                            updateButtonsActive();
                            return true;
                        }
                    }
                }
            }

            if (m.showExpertiseSelection) {
                for (int i = 0; i < m.eligibleSkills.size(); i++) {
                    Skill skill = m.eligibleSkills.get(i);
                    int screenRowY = m.expertiseRowYOffsets[i] + innerTop - (int) scrollAmount;
                    if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY && mouseY <= screenRowY + 18) {
                        if (selectedNewExpertise.contains(skill)) {
                            selectedNewExpertise.remove(skill);
                        } else if (selectedNewExpertise.size() < m.neededExpertiseCount) {
                            selectedNewExpertise.add(skill);
                        }
                        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                        updateButtonsActive();
                        return true;
                    }
                }
            }

            if (m.showLoreSkillSelection && !m.eligibleLoreSkills.isEmpty()) {
                for (int i = 0; i < m.eligibleLoreSkills.size(); i++) {
                    Skill skill = m.eligibleLoreSkills.get(i);
                    int screenRowY = m.loreSkillsRowYOffsets[i] + innerTop - (int) scrollAmount;
                    if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY && mouseY <= screenRowY + 18) {
                        if (selectedNewSkills.contains(skill)) {
                            selectedNewSkills.remove(skill);
                        } else if (selectedNewSkills.size() < m.requiredExtraSkillCount) {
                            selectedNewSkills.add(skill);
                        }
                        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                        updateButtonsActive();
                        return true;
                    }
                }
            }

            if (m.showASITable) {
                if (m.asiTypeSelectorY != -1) {
                    int renderSelY = innerTop + m.asiTypeSelectorY - (int) scrollAmount;
                    boolean asiHovered = mouseX >= x + 25 && mouseX <= cx - 5 && mouseY >= renderSelY && mouseY <= renderSelY + 18;
                    boolean featHovered = mouseX >= cx + 5 && mouseX <= x + panelW - 25 && mouseY >= renderSelY && mouseY <= renderSelY + 18;

                    if (asiHovered) {
                        resetASISelection("asi");
                        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                        return true;
                    }
                    if (featHovered) {
                        resetASISelection("feat");
                        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                        return true;
                    }
                }

                if (selectedASISelectionType.equals("feat") && m.featListTitleY != -1) {
                    for (int i = 0; i < m.availableFeats.size(); i++) {
                        String featId = m.availableFeats.get(i);
                        int renderRowY = innerTop + m.featRowYOffsets[i] - (int) scrollAmount;
                        if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= renderRowY && mouseY <= renderRowY + 18) {
                            chosenFeatId = featId;
                            originalBaseScores = ClientCharacterData.abilityScores.getBaseArray().clone();
                            Arrays.fill(allocatedPoints, 0);
                            remainingPoints = getPointsForFeat(featId);

                            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                            updateButtonsActive();
                            return true;
                        }
                    }
                }

                int tableX = x + 15;
                for (int i = 0; i < AbilityType.COUNT; i++) {
                    AbilityType type = AbilityType.values()[i];
                    int screenRowY = m.asiRowYOffsets[i] + innerTop - (int) scrollAmount;

                    int minusX = tableX + 90;
                    int minusY = screenRowY + 2;

                    int plusX = tableX + 130;
                    int plusY = screenRowY + 2;

                    int currentBase = (originalBaseScores != null) ? originalBaseScores[i] + allocatedPoints[i] : ClientCharacterData.abilityScores.getBase(type);
                    int racialBonus = ClientCharacterData.characterSubrace.getTotalBonus(type, ClientCharacterData.abilityScores.getChosenBonusType());
                    int finalScore = currentBase + racialBonus;

                    boolean isPlusAllowed = false;
                    if (selectedASISelectionType.equals("asi")) {
                        isPlusAllowed = true;
                    } else if (selectedASISelectionType.equals("feat")) {
                        if (chosenFeatId.equals("lightly_armored")) {
                            isPlusAllowed = (type == AbilityType.STRENGTH || type == AbilityType.DEXTERITY);
                        } else if (chosenFeatId.equals("tavern_brawler")) {
                            isPlusAllowed = (type == AbilityType.STRENGTH || type == AbilityType.CONSTITUTION);
                        }
                    }

                    if (mouseX >= minusX && mouseX <= minusX + 14 && mouseY >= minusY && mouseY <= minusY + 14) {
                        if (allocatedPoints[i] > 0) {
                            allocatedPoints[i]--;
                            remainingPoints++;
                            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                            updateButtonsActive();
                            return true;
                        }
                    }

                    if (mouseX >= plusX && mouseX <= plusX + 14 && mouseY >= plusY && mouseY <= plusY + 14) {
                        if (remainingPoints > 0 && finalScore < 20 && isPlusAllowed) {
                            allocatedPoints[i]++;
                            remainingPoints--;
                            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                            updateButtonsActive();
                            return true;
                        }
                    }
                }
            }

            if (m.showSpellSelection && m.neededSpells > 0) {
                int screenRowY1 = m.spell1BtnY + innerTop - (int) scrollAmount;
                if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY1 && mouseY <= screenRowY1 + 18) {
                    isChoosingSpell1 = !isChoosingSpell1;
                    isChoosingSpell2 = false;
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    updateButtonsActive();
                    return true;
                }

                if (isChoosingSpell1) {
                    int listY = m.spell1BtnY + 22;
                    for (int i = 0; i < m.availableWizardSpells.size(); i++) {
                        com.dndmod.dndmod.spell.Spell spell = m.availableWizardSpells.get(i);
                        int screenItemY = listY + innerTop - (int) scrollAmount;
                        listY += 20;
                        if (mouseX >= x + 35 && mouseX <= x + panelW - 35 && mouseY >= screenItemY && mouseY <= screenItemY + 18) {
                            selectedSpell1 = spell.getId();
                            isChoosingSpell1 = false;
                            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                            updateButtonsActive();
                            return true;
                        }
                    }
                }

                if (m.neededSpells >= 2) {
                    int screenRowY2 = m.spell2BtnY + innerTop - (int) scrollAmount;
                    if (mouseX >= x + 25 && mouseX <= x + panelW - 25 && mouseY >= screenRowY2 && mouseY <= screenRowY2 + 18) {
                        isChoosingSpell2 = !isChoosingSpell2;
                        isChoosingSpell1 = false;
                        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                        updateButtonsActive();
                        return true;
                    }

                    if (isChoosingSpell2) {
                        int listY = m.spell2BtnY + 22;
                        for (int i = 0; i < m.availableWizardSpells.size(); i++) {
                            com.dndmod.dndmod.spell.Spell spell = m.availableWizardSpells.get(i);
                            int screenItemY = listY + innerTop - (int) scrollAmount;
                            listY += 20;
                            if (mouseX >= x + 35 && mouseX <= x + panelW - 35 && mouseY >= screenItemY && mouseY <= screenItemY + 18) {
                                selectedSpell2 = spell.getId();
                                isChoosingSpell2 = false;
                                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                                updateButtonsActive();
                                return true;
                            }
                        }
                    }
                }
            }
        }

        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {

    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (showingHpRollAnim) {
            long elapsed = net.minecraft.Util.getMillis() - hpRollStartMs;
            if (elapsed >= 1850L) {
                showingHpRollAnim = false;
                this.onClose();
                return;
            }
            g.fillGradient(0, 0, this.width, this.height, 0xCC090D16, 0xDD090D16);
            int cxHp = this.width / 2;
            int cyHp = this.height / 2;
            com.dndmod.dndmod.client.dice.DieType dieType =
                    com.dndmod.dndmod.client.dice.DieType.fromSides(hpRollDieSides);
            float radius = 30.0f;
            int rim = 0;
            com.dndmod.dndmod.client.dice.DiceRollAnimation.Pose pose =
                    com.dndmod.dndmod.client.dice.DiceRollAnimation.computeRollPose(
                            dieType, hpRollValue, elapsed, radius, 700 + hpRollDieSides * 19 + hpRollValue);
            com.dndmod.dndmod.client.dice.Dice3DRenderer.renderDie(
                    g, dieType, hpRollValue,
                    cxHp + pose.offsetX(), cyHp + pose.offsetY() - 6.0f,
                    radius * pose.scale(), pose.rotation(), 1.0f, 1.0f, rim,
                    com.dndmod.dndmod.client.dice.DiceSkin.activeSkin()
            );
            if (elapsed >= 720L) {
                int gained = Math.max(1, hpRollValue + hpRollConMod);
                g.drawCenteredString(font, "+" + gained + " HP", cxHp, cyHp + 36, 0x7CE38B);
            }
            return;
        }
        this.hoveredTooltip = null;
        int expected = ClassFeatureRegistry.getExpectedASICount(ClientCharacterData.characterClass, ClientCharacterData.level);
        boolean hasPending = ClientCharacterData.appliedASICount < expected;
        if (hasPending != lastHasPendingASI) {
            lastHasPendingASI = hasPending;
            this.init();
        }

        g.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);

        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;
        int y = cy - panelH / 2;

        GuiRenderHelper.renderVanillaPanel(g, x, y, panelW, panelH);


        // ФИКС БАГА: Экран повышения уровня смешивал английские переводы и захардкоженные русские строки.
        // ПРИЧИНА СБОЯ: Заголовки, кнопки, подписи характеристик и списков были написаны литералами на русском вместо Component.translatable.
        if (hasPending) {
            drawCenter(g, Component.translatable("gui.dndmod.levelup.asi_title").getString(), cx, y + 10, COL_TITLE);
            int remCol = remainingPoints == 0 ? COL_GREEN : COL_RED;
            drawCenter(g, Component.translatable("gui.dndmod.levelup.points_left", remainingPoints).getString(), cx, y + 22, remCol);
        } else {
            drawCenter(g, Component.translatable("gui.dndmod.levelup.title").getString(), cx, y + 10, COL_TITLE);
            int nextLevel = ClientCharacterData.level + 1;
            boolean nextLevelHasASI = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, nextLevel)
            .stream().anyMatch(f -> f.getType() == ClassFeatureType.ABILITY_SCORE_IMPROVEMENT);
            if (nextLevelHasASI) {
                int remCol = remainingPoints == 0 ? COL_GREEN : COL_RED;
                drawCenter(g, Component.translatable("gui.dndmod.levelup.subtitle_asi", ClientCharacterData.level, nextLevel, remainingPoints).getString(), cx, y + 22, remCol);
            } else {
                drawCenter(g, Component.translatable("gui.dndmod.levelup.subtitle", ClientCharacterData.level, nextLevel).getString(), cx, y + 22, COL_GREEN);
            }
        }

        int innerTop = y + 36;
        int innerBottom = y + panelH - 52;
        this.viewportHeight = innerBottom - innerTop;

        int conIdx = AbilityType.CONSTITUTION.ordinal();
        int currentConBase = (originalBaseScores != null) ? originalBaseScores[conIdx] + allocatedPoints[conIdx] : ClientCharacterData.abilityScores.getBase(AbilityType.CONSTITUTION);
        int racialConBonus = ClientCharacterData.characterSubrace.getTotalBonus(AbilityType.CONSTITUTION, ClientCharacterData.abilityScores.getChosenBonusType());
        int finalConScore = currentConBase + racialConBonus;

        LayoutMetrics m = computeLayout(hasPending, finalConScore);
        this.totalHeight = m.totalHeight;


        int maxScroll = Math.max(0, totalHeight - viewportHeight);
        scrollAmount = Math.max(0.0, Math.min(scrollAmount, (double) maxScroll));


        g.enableScissor(x + 10, innerTop, x + panelW - 10, innerBottom);


        int renderFeaturesTitleY = innerTop + m.featuresTitleY - (int) scrollAmount;
        if (renderFeaturesTitleY >= innerTop - 12 && renderFeaturesTitleY <= innerBottom) {
            g.drawString(font, Component.translatable(hasPending ? "gui.dndmod.levelup.features_this" : "gui.dndmod.levelup.features_new"), x + 15, renderFeaturesTitleY, COL_TITLE, false);
        }

        if (m.features.isEmpty()) {
            int renderEmptyY = innerTop + m.featuresTitleY + 12 - (int) scrollAmount;
            if (renderEmptyY >= innerTop - 12 && renderEmptyY <= innerBottom) {
                g.drawString(font, Component.translatable("gui.dndmod.levelup.no_features"), x + 25, renderEmptyY, 0x808080, false);
            }
        } else {
            for (int i = 0; i < m.features.size(); i++) {
                int renderFeatureY = innerTop + m.featureYOffsets[i] - (int) scrollAmount;
                if (i == 0 && m.hasInlineHpRow) {
                    if (renderFeatureY >= innerTop - 20 && renderFeatureY <= innerBottom) {
                        int oldHp = getInlineOldHp();
                        int hitDie = CharacterRules.getHitDieSize(ClientCharacterData.characterClass);
                        int conMod = AbilityType.modifier(finalConScore);
                        String modStr = AbilityType.formatModifier(finalConScore);
                        if (!hasPendingHpRollForNextLevel()) {
                            String prefix = "• " + Component.translatable("gui.dndmod.levelup.hp_inline_prefix", oldHp).getString();
                            g.drawString(font, prefix, x + 25, renderFeatureY + 5, COL_VALUE, false);
                            int afterPrefixX = x + 25 + font.width(prefix);
                            if (awaitingInlineHpRoll) {
                                String rollingTxt = "d" + hitDie + "... " + modStr;
                                g.drawString(font, rollingTxt, afterPrefixX, renderFeatureY + 5, COL_VALUE, false);
                            } else {
                                String btnLabel = Component.translatable("gui.dndmod.levelup.roll_hp", hitDie).getString();
                                int btnY = renderFeatureY + 1;
                                int btnW = font.width(btnLabel) + 10;
                                int btnH = 16;
                                boolean btnHovered = mx >= afterPrefixX && mx <= afterPrefixX + btnW
                                        && my >= btnY && my <= btnY + btnH
                                        && my >= innerTop && my <= innerBottom;
                                drawScrollableButton(g, afterPrefixX, btnY, btnW, btnH, btnLabel, true, btnHovered);
                                g.drawString(font, " " + modStr, afterPrefixX + btnW, renderFeatureY + 5, COL_VALUE, false);
                            }
                        } else {
                            int rolled = ClientCharacterData.pendingHpRollValue;
                            int gained = Math.max(1, rolled + conMod);
                            String text = "• " + Component.translatable("gui.dndmod.levelup.hp_inline_rolled", oldHp, oldHp + gained).getString();
                            g.drawString(font, text, x + 25, renderFeatureY + 5, COL_GREEN, false);
                            int dieCx = x + 25 + font.width(text) + 12;
                            int dieCy = renderFeatureY + 9;
                            com.dndmod.dndmod.client.dice.DieType dieType =
                                    com.dndmod.dndmod.client.dice.DieType.fromSides(hitDie);
                            long elapsed = inlineHpRollAnimStartMs > 0L
                                    ? (net.minecraft.Util.getMillis() - inlineHpRollAnimStartMs)
                                    : (2000L + (net.minecraft.Util.getMillis() % 60000L));
                            float radius = 7.5f;
                            com.dndmod.dndmod.client.dice.DiceRollAnimation.Pose pose =
                                    com.dndmod.dndmod.client.dice.DiceRollAnimation.computeRollPose(
                                            dieType, rolled, elapsed, radius, 910 + hitDie * 17 + rolled);
                            com.dndmod.dndmod.client.dice.Dice3DRenderer.renderDie(
                                    g, dieType, rolled,
                                    dieCx + pose.offsetX(), dieCy + pose.offsetY(),
                                    radius * pose.scale(), pose.rotation(), 1.0f, 1.0f, 0,
                                    com.dndmod.dndmod.client.dice.DiceSkin.activeSkin()
                            );
                            g.drawString(font, "(" + modStr + ")", dieCx + 12, renderFeatureY + 5, COL_VALUE, false);
                        }
                    }
                    continue;
                }
                if (renderFeatureY >= innerTop - 11 && renderFeatureY <= innerBottom) {
                    String feat = m.features.get(i);
                    g.drawString(font, "• " + feat, x + 25, renderFeatureY, COL_VALUE, false);

                    int textW = font.width("• " + feat);
                    int tx = x + 25;
                    int ty = renderFeatureY;
                    if (mx >= tx && mx <= tx + textW && my >= ty && my <= ty + 9) {
                        String desc = TooltipHelper.getDescription(feat);
                        if (desc != null) {
                            this.hoveredTooltip = desc;
                        }
                    }
                }
            }
        }


        if (m.needsSubclassSelection && m.subclassFeature != null) {
            int renderSubclassTitleY = innerTop + m.subclassTitleY - (int) scrollAmount;
            if (renderSubclassTitleY >= innerTop - 14 && renderSubclassTitleY <= innerBottom) {
                g.drawString(font, Component.translatable("gui.dndmod.levelup.choose_subclass"), x + 15, renderSubclassTitleY, COL_TITLE, false);
            }

            List<String> options = m.subclassFeature.getData();
            for (int i = 0; i < options.size(); i++) {
                String scName = options.get(i);
                int renderRowY = innerTop + m.subclassRowYOffsets[i] - (int) scrollAmount;

                if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                    boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderRowY && my <= renderRowY + 18;

                    drawScrollableButton(g, x + 25, renderRowY, panelW - 50, 18,
                    (scName.equals(selectedSubclass) ? "● " : "○ ") + SubclassIdentifiers.getDisplayNameString(scName), true, isHovered);
                }
            }
        }


        if (m.nextLevelHasSubclassOption) {
            int renderTitleY = innerTop + m.subclassOptionTitleY - (int) scrollAmount;
            if (renderTitleY >= innerTop - 14 && renderTitleY <= innerBottom) {
                Component titleText = (ClientCharacterData.characterClass == CharacterClass.BARBARIAN
                        && SubclassIdentifiers.TOTEM_WARRIOR.equals(m.finalSubClass))
                        ? Component.translatable("gui.dndmod.levelup.choose_aspect_of_the_beast")
                        : (m.targetLevel == 3
                                ? Component.translatable("gui.dndmod.levelup.choose_hunters_prey")
                                : Component.translatable("gui.dndmod.levelup.choose_defensive_tactics"));
                g.drawString(font, titleText, x + 15, renderTitleY, COL_TITLE, false);
            }

            for (int i = 0; i < m.subOptionIds.size(); i++) {
                String id = m.subOptionIds.get(i);
                String displayName = m.subOptionNames.get(i);
                int renderRowY = innerTop + m.subclassOptionRowYOffsets[i] - (int) scrollAmount;

                if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                    boolean isSelected = id.equals(selectedSubclassOption);
                    boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderRowY && my <= renderRowY + 18;

                    drawScrollableButton(g, x + 25, renderRowY, panelW - 50, 18,
                    (isSelected ? "● " : "○ ") + displayName, true, isHovered);

                    if (isHovered) {
                        String desc = TooltipHelper.getDescription(displayName);
                        if (desc != null) {
                            this.hoveredTooltip = desc;
                        }
                    }
                }
            }
        }

        if (m.nextLevelHasArtisanTool) {
            int renderTitleY = innerTop + m.artisanToolTitleY - (int) scrollAmount;
            if (renderTitleY >= innerTop - 14 && renderTitleY <= innerBottom) {
                g.drawString(font, Component.translatable("gui.dndmod.levelup.choose_artisan_tool"), x + 15, renderTitleY, COL_TITLE, false);
            }

            ArtisanTool[] tools = ArtisanTool.selectableValues();
            for (int i = 0; i < tools.length; i++) {
                ArtisanTool tool = tools[i];
                int renderRowY = innerTop + m.artisanToolRowYOffsets[i] - (int) scrollAmount;
                if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                    boolean owned = ClientCharacterData.hasArtisanTool(tool);
                    boolean isSelected = !owned && tool.getId().equals(selectedArtisanTool);
                    boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderRowY && my <= renderRowY + 18;
                    String label = owned
                            ? tool.getDisplayName() + " " + Component.translatable("gui.dndmod.levelup.already_known").getString()
                            : (isSelected ? "● " : "○ ") + tool.getDisplayName();

                    drawScrollableButton(g, x + 25, renderRowY, panelW - 50, 18, label, !owned, isHovered && !owned);

                    if (isHovered) {
                        this.hoveredTooltip = tool.getDescription();
                    }
                }
            }
        }


        if (m.canChangeStyle) {
            int renderStyleTitleY = innerTop + m.fightingStyleTitleY - (int) scrollAmount;

            boolean isAdditionalLevel = ClassFeatureRegistry.getFeaturesForLevel(ClientCharacterData.characterClass, m.targetLevel, ClientCharacterData.characterSubclass)
            .stream().anyMatch(f -> f.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE);
            boolean isAdditional = isAdditionalLevel && (ClientCharacterData.fightingStyle2.equals("none") || ClientCharacterData.fightingStyle2.isEmpty());

            if (renderStyleTitleY >= innerTop - 14 && renderStyleTitleY <= innerBottom) {
                Component title;
                if (isAdditional) {
                    title = Component.translatable("gui.dndmod.levelup.choose_additional_style");
                } else if (ClientCharacterData.fightingStyle.equals("none") || ClientCharacterData.fightingStyle.isEmpty()) {
                    title = Component.translatable("gui.dndmod.levelup.choose_style");
                } else {
                    title = Component.translatable("gui.dndmod.levelup.change_style");
                }
                g.drawString(font, title, x + 15, renderStyleTitleY, COL_TITLE, false);
            }

            for (int i = 0; i < m.styleOptions.size(); i++) {
                FightingStyle style = m.styleOptions.get(i);
                int renderRowY = innerTop + m.fightingStyleRowYOffsets[i] - (int) scrollAmount;

                if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                    boolean isSelected = style.getId().equals(selectedFightingStyle);
                    boolean isCurrentStyle = isAdditional && style.getId().equals(ClientCharacterData.fightingStyle);
                    boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderRowY && my <= renderRowY + 18;

                    String label = (isCurrentStyle ? "✔ " : (isSelected ? "● " : "○ ")) + style.getDisplayName();
                    drawScrollableButton(g, x + 25, renderRowY, panelW - 50, 18,
                    label, style.isActive() && !isCurrentStyle, isHovered && !isCurrentStyle);

                    if (isHovered && !isCurrentStyle) {
                        String desc = TooltipHelper.getDescription(style.getDisplayName());
                        if (desc != null) {
                            this.hoveredTooltip = desc;
                        }
                    }
                }
            }
        }


        if (m.showExpertiseSelection) {
            int renderExpTitleY = innerTop + m.expertiseTitleY - (int) scrollAmount;
            if (renderExpTitleY >= innerTop - 14 && renderExpTitleY <= innerBottom) {
                int leftToSelect = m.neededExpertiseCount - selectedNewExpertise.size();
                g.drawString(font, Component.translatable("gui.dndmod.levelup.choose_expertise", leftToSelect), x + 15, renderExpTitleY, COL_TITLE, false);
            }

            for (int i = 0; i < m.eligibleSkills.size(); i++) {
                Skill skill = m.eligibleSkills.get(i);
                int renderRowY = innerTop + m.expertiseRowYOffsets[i] - (int) scrollAmount;

                if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                    boolean isSelected = selectedNewExpertise.contains(skill);
                    boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderRowY && my <= renderRowY + 18;

                    drawScrollableButton(g, x + 25, renderRowY, panelW - 50, 18,
                    (isSelected ? "★ " : "☆ ") + skill.getDisplayName(), true, isHovered);
                }
            }
        }


        if (m.showLoreSkillSelection && !m.eligibleLoreSkills.isEmpty()) {
            int renderLoreTitleY = innerTop + m.loreSkillsTitleY - (int) scrollAmount;
            if (renderLoreTitleY >= innerTop - 14 && renderLoreTitleY <= innerBottom) {
                int leftToSelect = m.requiredExtraSkillCount - selectedNewSkills.size();
                Component loreTitle = m.isTigerSkillSelection
                        ? Component.translatable("gui.dndmod.levelup.choose_tiger_skills", leftToSelect)
                        : Component.translatable("gui.dndmod.levelup.choose_skills", leftToSelect);
                g.drawString(font, loreTitle, x + 15, renderLoreTitleY, COL_TITLE, false);
            }

            for (int i = 0; i < m.eligibleLoreSkills.size(); i++) {
                Skill skill = m.eligibleLoreSkills.get(i);
                int renderRowY = innerTop + m.loreSkillsRowYOffsets[i] - (int) scrollAmount;

                if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                    boolean isSelected = selectedNewSkills.contains(skill);
                    boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderRowY && my <= renderRowY + 18;

                    drawScrollableButton(g, x + 25, renderRowY, panelW - 50, 18,
                    (isSelected ? "★ " : "☆ ") + skill.getDisplayName(), true, isHovered);
                }
            }
        }


        if (m.showASITable) {
            initASI();
            int renderAsiTitleY = innerTop + m.asiTitleY - (int) scrollAmount;
            if (renderAsiTitleY >= innerTop - 14 && renderAsiTitleY <= innerBottom) {
                g.drawString(font, Component.translatable("gui.dndmod.levelup.asi_section"), x + 15, renderAsiTitleY, COL_TITLE, false);
            }

            if (m.asiTypeSelectorY != -1) {
                int renderSelY = innerTop + m.asiTypeSelectorY - (int) scrollAmount;
                if (renderSelY >= innerTop - 20 && renderSelY <= innerBottom) {
                    boolean asiSel = selectedASISelectionType.equals("asi");
                    boolean featSel = selectedASISelectionType.equals("feat");

                    boolean asiHovered = mx >= x + 25 && mx <= cx - 5 && my >= renderSelY && my <= renderSelY + 18;
                    boolean featHovered = mx >= cx + 5 && mx <= x + panelW - 25 && my >= renderSelY && my <= renderSelY + 18;

                    drawScrollableButton(g, x + 25, renderSelY, cx - x - 30, 18,
                    (asiSel ? "● " : "○ ") + Component.translatable("gui.dndmod.levelup.asi_option").getString(), true, asiHovered);
                    drawScrollableButton(g, cx + 5, renderSelY, x + panelW - cx - 30, 18,
                    (featSel ? "● " : "○ ") + Component.translatable("gui.dndmod.levelup.feat_option").getString(), true, featHovered);
                }
            }

            if (selectedASISelectionType.equals("feat") && m.featListTitleY != -1) {
                int renderFeatTitleY = innerTop + m.featListTitleY - (int) scrollAmount;
                if (renderFeatTitleY >= innerTop - 14 && renderFeatTitleY <= innerBottom) {
                    g.drawString(font, Component.translatable("gui.dndmod.levelup.choose_feat"), x + 15, renderFeatTitleY, COL_TITLE, false);
                }

                for (int i = 0; i < m.availableFeats.size(); i++) {
                    String featId = m.availableFeats.get(i);
                    com.dndmod.dndmod.character.Feat feat = com.dndmod.dndmod.character.Feat.fromId(featId);
                    if (feat == null) continue;

                    int renderRowY = innerTop + m.featRowYOffsets[i] - (int) scrollAmount;
                    if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                        boolean isSelected = featId.equals(chosenFeatId);
                        boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderRowY && my <= renderRowY + 18;

                        drawScrollableButton(g, x + 25, renderRowY, panelW - 50, 18,
                        (isSelected ? "● " : "○ ") + feat.getDisplayName(), true, isHovered);

                        if (isHovered) {
                            this.hoveredTooltip = feat.getDescription();
                        }
                    }
                }
            }

            int tableX = x + 15;
            for (int i = 0; i < AbilityType.COUNT; i++) {
                AbilityType type = AbilityType.values()[i];
                int renderRowY = innerTop + m.asiRowYOffsets[i] - (int) scrollAmount;

                if (renderRowY >= innerTop - 20 && renderRowY <= innerBottom) {
                    int currentBase = originalBaseScores[i] + allocatedPoints[i];
                    int racialBonus = ClientCharacterData.characterSubrace.getTotalBonus(type, ClientCharacterData.abilityScores.getChosenBonusType());
                    int finalScore = currentBase + racialBonus;
                    String modStr = AbilityType.formatModifier(finalScore);


                    g.drawString(font, type.getDisplayName(), tableX, renderRowY + 4, COL_LABEL, false);


                    int minusX = tableX + 90;
                    int minusY = renderRowY + 2;
                    boolean minusActive = (allocatedPoints[i] > 0);
                    boolean minusHovered = mx >= minusX && mx <= minusX + 14 && my >= minusY && my <= minusY + 14;
                    drawScrollableButton(g, minusX, minusY, 14, 14, "-", minusActive, minusHovered);


                    drawCenter(g, String.valueOf(finalScore), tableX + 115, renderRowY + 4, COL_LABEL);


                    int plusX = tableX + 130;
                    int plusY = renderRowY + 2;
                    boolean isPlusAllowed = false;
                    if (selectedASISelectionType.equals("asi")) {
                        isPlusAllowed = true;
                    } else if (selectedASISelectionType.equals("feat")) {
                        if (chosenFeatId.equals("lightly_armored")) {
                            isPlusAllowed = (type == AbilityType.STRENGTH || type == AbilityType.DEXTERITY);
                        } else if (chosenFeatId.equals("tavern_brawler")) {
                            isPlusAllowed = (type == AbilityType.STRENGTH || type == AbilityType.CONSTITUTION);
                        }
                    }
                    boolean plusActive = (remainingPoints > 0 && finalScore < 20 && isPlusAllowed);
                    boolean plusHovered = mx >= plusX && mx <= plusX + 14 && my >= plusY && my <= plusY + 14;
                    drawScrollableButton(g, plusX, plusY, 14, 14, "+", plusActive, plusHovered);


                    g.drawString(font, "(" + modStr + ")", tableX + 155, renderRowY + 4, COL_LABEL, false);
                }
            }
        }
        if (m.showSpellSelection && m.neededSpells > 0) {
            int renderTitleY = innerTop + m.spellSelectionTitleY - (int) scrollAmount;
            if (renderTitleY >= innerTop - 14 && renderTitleY <= innerBottom) {
                String title = (ClientCharacterData.characterClass == CharacterClass.BARD && m.targetLevel == 6)
                        ? Component.translatable("gui.dndmod.levelup.choose_magical_secrets", m.neededSpells).getString()
                        : Component.translatable("gui.dndmod.levelup.select_spells", m.neededSpells).getString();
                g.drawString(font, title, x + 15, renderTitleY, COL_TITLE, false);
            }


            int renderSpell1BtnY = innerTop + m.spell1BtnY - (int) scrollAmount;
            if (renderSpell1BtnY >= innerTop - 20 && renderSpell1BtnY <= innerBottom) {
                boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderSpell1BtnY && my <= renderSpell1BtnY + 18;
                String displayName = selectedSpell1.isEmpty() ? Component.translatable("gui.dndmod.levelup.choose_spell_1").getString() :
                (com.dndmod.dndmod.spell.SpellRegistry.getSpell(selectedSpell1) != null ? com.dndmod.dndmod.spell.SpellRegistry.getSpell(selectedSpell1).getName() : selectedSpell1);
                drawScrollableButton(g, x + 25, renderSpell1BtnY, panelW - 50, 18, displayName, true, isHovered);
            }


            if (isChoosingSpell1) {
                int listY = m.spellListStartY;
                for (int i = 0; i < m.availableWizardSpells.size(); i++) {
                    com.dndmod.dndmod.spell.Spell spell = m.availableWizardSpells.get(i);
                    int renderItemY = innerTop + listY - (int) scrollAmount;
                    listY += 20;

                    if (renderItemY >= innerTop - 20 && renderItemY <= innerBottom) {
                        boolean isHovered = mx >= x + 35 && mx <= x + panelW - 35 && my >= renderItemY && my <= renderItemY + 18;
                        drawScrollableButton(g, x + 35, renderItemY, panelW - 70, 18, spell.getName(), true, isHovered);
                    }
                }
            }

            if (m.neededSpells >= 2) {

                int renderSpell2BtnY = innerTop + m.spell2BtnY - (int) scrollAmount;
                if (renderSpell2BtnY >= innerTop - 20 && renderSpell2BtnY <= innerBottom) {
                    boolean isHovered = mx >= x + 25 && mx <= x + panelW - 25 && my >= renderSpell2BtnY && my <= renderSpell2BtnY + 18;
                    String displayName = selectedSpell2.isEmpty() ? Component.translatable("gui.dndmod.levelup.choose_spell_2").getString() :
                    (com.dndmod.dndmod.spell.SpellRegistry.getSpell(selectedSpell2) != null ? com.dndmod.dndmod.spell.SpellRegistry.getSpell(selectedSpell2).getName() : selectedSpell2);
                    drawScrollableButton(g, x + 25, renderSpell2BtnY, panelW - 50, 18, displayName, true, isHovered);
                }


                if (isChoosingSpell2) {
                    int listY = m.spellListStartY;
                    for (int i = 0; i < m.availableWizardSpells.size(); i++) {
                        com.dndmod.dndmod.spell.Spell spell = m.availableWizardSpells.get(i);
                        int renderItemY = innerTop + listY - (int) scrollAmount;
                        listY += 20;

                        if (renderItemY >= innerTop - 20 && renderItemY <= innerBottom) {
                            boolean isHovered = mx >= x + 35 && mx <= x + panelW - 35 && my >= renderItemY && my <= renderItemY + 18;
                            drawScrollableButton(g, x + 35, renderItemY, panelW - 70, 18, spell.getName(), true, isHovered);
                        }
                    }
                }
            }
        }

        g.disableScissor();


        if (totalHeight > viewportHeight) {
            int trackX = x + panelW - 8;
            int trackY = innerTop;

            g.fill(trackX, trackY, trackX + 4, trackY + viewportHeight, 0xFF1E1E1E);

            int thumbHeight = Math.max(10, (int) ((double) viewportHeight * viewportHeight / totalHeight));
            int maxScrollVal = totalHeight - viewportHeight;
            int thumbY = trackY + (int) ((double) (viewportHeight - thumbHeight) * scrollAmount / maxScrollVal);

            g.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xFF8B8B8B);
        }

        if (!monsterWarning.isEmpty()) {
            drawCenter(g, monsterWarning, cx, y + panelH - 62, COL_RED);
        }

        super.render(g, mx, my, pt);

        if (hoveredTooltip != null) {
            g.renderComponentTooltip(font, List.of(Component.literal(hoveredTooltip)), mx, my);
        }
    }

    private void drawCenter(GuiGraphics g, String text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private void drawScrollableButton(GuiGraphics g, int x, int y, int w, int h, String text, boolean active, boolean hovered) {
        int bgColor = active ? (hovered ? 0xFFD0D0D0 : 0xFFB0B0B0) : 0xFF808080;
        int textColor = active ? 0x000000 : 0x555555;

        g.fill(x, y, x + w, y + h, bgColor);

        g.fill(x, y, x + w, y + 1, 0xFFFFFFFF);
        g.fill(x, y, x + 1, y + h, 0xFFFFFFFF);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF555555);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF555555);

        g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, textColor, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

