// CharacterSheetScreen.java
package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.character.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.List;

/**
 * Экран листа персонажа (Character Sheet).
 * Открывается кнопкой D&D из инвентаря.
 * Показывает: имя, расу/подрасу, класс, таблицу характеристик (значение + модификатор).
 */
public class CharacterSheetScreen extends Screen {

    private static final int SHEET_W = 460;
    private static final int SHEET_H = 240;

    private static final int COL_TITLE = 0x404040;
    private static final int COL_LABEL = 0x808080;
    private static final int COL_VALUE = 0x404040;
    private static final int COL_GREEN = 0x3F7A27;

    private final Screen parent;
    private final XPBar xpBar;

    private enum Tab {
        SKILLS("gui.dndmod.sheet.tab.skills"),
        SAVES("gui.dndmod.sheet.tab.saves"),
        FEATURES("gui.dndmod.sheet.tab.features");

        final String translationKey;
        Tab(String translationKey) { this.translationKey = translationKey; }
    }

    private Tab activeTab = Tab.SKILLS;
    private String hoveredTooltip = null;
    private Button tabSkills;
    private Button tabSaves;
    private Button tabFeatures;

    public CharacterSheetScreen(Screen parent) {
        super(Component.translatable("gui.dndmod.sheet.title"));
        this.parent = parent;
        this.xpBar = new XPBar();
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        boolean inWildShape = mc.player != null && !mc.player.getPersistentData().getString("ActiveWildShape").isEmpty();

        int expected = ClassFeatureRegistry.getExpectedASICount(ClientCharacterData.characterClass, ClientCharacterData.level);
        if (ClientCharacterData.appliedASICount < expected && !inWildShape) {
            Minecraft.getInstance().setScreen(new LevelUpScreen(parent));
            return;
        }

        int cx = this.width / 2;
        int x = cx - SHEET_W / 2;
        int y = (this.height - SHEET_H) / 2;

        boolean canLevelUp = LevelSystem.canLevelUp(ClientCharacterData.level, ClientCharacterData.xp) && !inWildShape;

        int btnY = y + 36;
        tabSkills = Button.builder(Component.translatable("gui.dndmod.sheet.tab.skills"), btn -> { activeTab = Tab.SKILLS; updateTabButtons(); })
                .pos(x + 175, btnY).size(85, 14).build();
        tabSaves = Button.builder(Component.translatable("gui.dndmod.sheet.tab.saves"), btn -> { activeTab = Tab.SAVES; updateTabButtons(); })
                .pos(x + 265, btnY).size(85, 14).build();
        tabFeatures = Button.builder(Component.translatable("gui.dndmod.sheet.tab.features"), btn -> { activeTab = Tab.FEATURES; updateTabButtons(); })
                .pos(x + 355, btnY).size(90, 14).build();

        this.addRenderableWidget(tabSkills);
        this.addRenderableWidget(tabSaves);
        this.addRenderableWidget(tabFeatures);
        updateTabButtons();

        // Кнопка-вопросик для открытия окна обучения (Honkai Star Rail стиль)
        this.addRenderableWidget(Button.builder(
                Component.literal("?"),
                btn -> Minecraft.getInstance().setScreen(new TutorialScreen(this))
        ).pos(x + SHEET_W - 25, y + 8).size(18, 18).build());

        if (canLevelUp) {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("gui.dndmod.sheet.level_up"),
                    btn -> Minecraft.getInstance().setScreen(new LevelUpScreen(this))
            ).pos(x + 45, y + SHEET_H - 25).size(110, 20).build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("gui.dndmod.close"),
                    btn -> this.onClose()
            ).pos(x + 165, y + SHEET_H - 25).size(110, 20).build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("gui.dndmod.progress"),
                    btn -> Minecraft.getInstance().setScreen(new ProgressionRoadmapScreen(this))
            ).pos(x + 285, y + SHEET_H - 25).size(110, 20).build());
        } else {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("gui.dndmod.close"),
                    btn -> this.onClose()
            ).pos(x + 105, y + SHEET_H - 25).size(110, 20).build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("gui.dndmod.progress"),
                    btn -> Minecraft.getInstance().setScreen(new ProgressionRoadmapScreen(this))
            ).pos(x + 225, y + SHEET_H - 25).size(110, 20).build());
        }
    }

    private void updateTabButtons() {
        if (tabSkills != null) tabSkills.active = (activeTab != Tab.SKILLS);
        if (tabSaves != null) tabSaves.active = (activeTab != Tab.SAVES);
        if (tabFeatures != null) tabFeatures.active = (activeTab != Tab.FEATURES);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Пустой
    }

    // БАГФИКС: В английской локализации в листе персонажа отображались русские сокращения характеристик (СИЛ/ЛОВ/ТЕЛ/ИНТ/МУД/ХАР).
    // ПРИЧИНА: Метод getAbilityShorthand возвращал захардкоженные русские строки вместо ключей локализации.
    // РЕШЕНИЕ: Используем единый источник AbilityType.getShortName(), читающий ability.dndmod.<id>.short из lang JSON.
    private String getAbilityShorthand(AbilityType type) {
        return type.getShortName();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.hoveredTooltip = null;
        g.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);

        int cx = this.width / 2;
        int x = cx - SHEET_W / 2;
        int y = (this.height - SHEET_H) / 2;

        GuiRenderHelper.renderVanillaPanel(g, x, y, SHEET_W, SHEET_H);

        // --- Заголовок ---
        drawCenter(g, Component.translatable("gui.dndmod.sheet.title").getString(), cx, y + 8, COL_TITLE);

        // --- Имя ---
        String name = ClientCharacterData.characterName;
        if (name.isEmpty()) name = Component.translatable("gui.dndmod.sheet.nameless").getString();
        drawCenter(g, name, cx, y + 20, COL_VALUE);

        divider(g, x, y + 32, SHEET_W);

        // --- LEFT COLUMN ---
        int leftX = x + 12;
        int leftY = y + 40;

        CharacterSubrace subrace = ClientCharacterData.characterSubrace;
        CharacterClass   cls     = ClientCharacterData.characterClass;

        g.drawString(font, Component.translatable("gui.dndmod.sheet.race", subrace.getDisplayName()), leftX, leftY, COL_LABEL, false);
        leftY += 11;
        g.drawString(font, Component.translatable("gui.dndmod.sheet.class", cls.getDisplayName()), leftX, leftY, COL_LABEL, false);
        leftY += 11;

        String subclassStr = ClientCharacterData.characterSubclass;
        if (subclassStr.isEmpty()) {
            subclassStr = Component.translatable("gui.dndmod.sheet.subclass_unlock", ClassFeatureRegistry.getSubclassUnlockLevel(cls)).getString();
        } else {
            subclassStr = com.dndmod.dndmod.character.SubclassIdentifiers.getDisplayNameString(subclassStr);
        }
        g.drawString(font, Component.translatable("gui.dndmod.sheet.subclass", subclassStr), leftX, leftY, COL_LABEL, false);
        leftY += 11;
        g.drawString(font, Component.translatable("gui.dndmod.sheet.background", ClientCharacterData.characterBackground.getDisplayName()), leftX, leftY, COL_LABEL, false);
        leftY += 11;

        int totalDex = ClientCharacterData.abilityScores.getBase(AbilityType.DEXTERITY) + subrace.getTotalBonus(AbilityType.DEXTERITY, ClientCharacterData.abilityScores.getChosenBonusType());
        int dexMod = AbilityType.modifier(totalDex);
        int finalAC = com.dndmod.dndmod.combat.CombatSystem.calculateAC(Minecraft.getInstance().player, dexMod);
        int profBonus = AbilityScores.getProficiencyBonus(ClientCharacterData.level);

        g.drawString(font, Component.translatable("gui.dndmod.sheet.ac", finalAC), leftX, leftY, COL_LABEL, false);
        leftY += 11;
        g.drawString(font, Component.translatable("gui.dndmod.sheet.prof_bonus", profBonus), leftX, leftY, COL_LABEL, false);
        leftY += 12;

        // Left Column Divider
        g.fill(x + 8, leftY, x + 152, leftY + 1, 0xFF555555);
        g.fill(x + 8, leftY + 1, x + 152, leftY + 2, 0xFFFFFFFF);
        leftY += 7;

        drawCenter(g, Component.translatable("gui.dndmod.sheet.abilities").getString(), x + 80, leftY, COL_TITLE);
        leftY += 12;

        // Headers
        g.drawString(font, Component.translatable("gui.dndmod.sheet.col.stat"), leftX, leftY, COL_LABEL, false);
        g.drawString(font, Component.translatable("gui.dndmod.sheet.col.val"), leftX + 78, leftY, COL_LABEL, false);
        g.drawString(font, Component.translatable("gui.dndmod.sheet.col.mod"), leftX + 115, leftY, COL_LABEL, false);
        leftY += 10;

        g.fill(x + 8, leftY, x + 152, leftY + 1, 0xFF555555);
        leftY += 6;

        AbilityScores scores = ClientCharacterData.abilityScores;
        AbilityType chosenType = scores.getChosenBonusType();

        for (AbilityType type : AbilityType.values()) {
            int total = scores.getBase(type) + subrace.getTotalBonus(type, chosenType);
            int mod = AbilityType.modifier(total);
            String modStr = AbilityType.formatModifier(total);

            g.drawString(font, type.getDisplayName(), leftX, leftY, COL_VALUE, false);
            g.drawString(font, String.valueOf(total), leftX + 83, leftY, COL_VALUE, false);
            g.drawString(font, modStr, leftX + 115, leftY,
                    mod >= 0 ? COL_GREEN : 0xFF5555, false);
            leftY += 12;
        }

        // --- VERTICAL DIVIDER ---
        g.fill(x + 158, y + 36, x + 159, y + 220, 0xFF555555);
        g.fill(x + 159, y + 36, x + 160, y + 220, 0xFFFFFFFF);

        // --- RIGHT COLUMN ---
        int rightX = x + 168;

        if (activeTab == Tab.SKILLS) {
            Skill[] skills = {
                Skill.ATHLETICS, Skill.ACROBATICS, Skill.SLEIGHT_OF_HAND, Skill.STEALTH,
                Skill.HISTORY, Skill.ARCANA, Skill.NATURE, Skill.INVESTIGATION, Skill.RELIGION,
                Skill.PERCEPTION, Skill.SURVIVAL, Skill.MEDICINE, Skill.INSIGHT, Skill.ANIMAL_HANDLING,
                Skill.PERFORMANCE, Skill.INTIMIDATION, Skill.DECEPTION, Skill.PERSUASION
            };
            int startY = y + 54;
            for (int i = 0; i < skills.length; i++) {
                Skill skill = skills[i];
                int mod = ClientCharacterData.getSkillModifier(skill);
                String modStr = mod >= 0 ? "+" + mod : String.valueOf(mod);
                String shorthand = getAbilityShorthand(skill.getAbilityType());
                int color = COL_VALUE;
                String suffix = "";
                if (ClientCharacterData.hasExpertise(skill)) {
                    color = 0xFFFFD700; // Gold
                    suffix = Component.translatable("gui.dndmod.sheet.expertise_tag").getString();
                } else if (ClientCharacterData.hasProficiency(skill)) {
                    color = COL_GREEN;
                }
                String text = skill.getDisplayName() + suffix + " (" + shorthand + ") " + modStr;
                
                int colX = (i < 9) ? rightX : rightX + 144;
                int rowY = startY + (i % 9) * 15;
                
                g.drawString(font, text, colX, rowY, color, false);
            }
        } else if (activeTab == Tab.SAVES) {
            Skill[] saves = {
                Skill.STRENGTH_SAVE, Skill.DEXTERITY_SAVE, Skill.CONSTITUTION_SAVE,
                Skill.INTELLIGENCE_SAVE, Skill.WISDOM_SAVE, Skill.CHARISMA_SAVE
            };
            int startY = y + 54;
            for (int i = 0; i < saves.length; i++) {
                Skill saveSkill = saves[i];
                int mod = ClientCharacterData.getSkillModifier(saveSkill);
                String modStr = mod >= 0 ? "+" + mod : String.valueOf(mod);
                String text = saveSkill.getDisplayName() + " " + modStr;
                
                int rowY = startY + i * 18;
                int color = ClientCharacterData.hasProficiency(saveSkill) ? COL_GREEN : COL_VALUE;
                g.drawString(font, text, rightX, rowY, color, false);
            }
        } else {
            int rightY = y + 54;
            drawCenter(g, Component.translatable("gui.dndmod.sheet.racial_features").getString(), x + 310, rightY, COL_TITLE);
            rightY += 13;

            java.util.List<String> features;
            if (ClientCharacterData.characterRace == CharacterRace.DRAGONBORN) {
                features = new java.util.ArrayList<>();
                DragonAncestry ancestry = DragonAncestry.fromId(ClientCharacterData.dragonAncestry);
                String colorName = ancestry != DragonAncestry.NONE ? ancestry.getDisplayName().toLowerCase() : Component.translatable("gui.dndmod.sheet.not_chosen").getString();
                features.add(Component.translatable("gui.dndmod.sheet.dragon_ancestry", colorName).getString());
                // БАГФИКС: В листе персонажа Драконорождённого Оружие дыхания всё ещё было помечено как «будет позже».
                // ПРИЧИНА: Использовался устаревший ключ gui.dndmod.sheet.breath_soon, хотя способности дыхания по цветам уже реализованы.
                features.add(Component.translatable("racial_feature.dndmod.breath_weapon").getString());

                String dmgName = Component.translatable("gui.dndmod.sheet.none").getString();
                if (ancestry != DragonAncestry.NONE && ancestry.getDamageType() != null) {
                    dmgName = ancestry.getDamageType().getDisplayName().toLowerCase();
                }
                features.add(Component.translatable("gui.dndmod.sheet.resistance_item", dmgName).getString());
            } else {
                features = subrace.getRacialFeatures();
            }

            for (String feat : features) {
                String localizedFeat = CharacterCreationScreen.getLocalizedRacialFeatureName(feat);
                boolean isFuture = localizedFeat.contains("будет") || localizedFeat.contains("coming") || localizedFeat.contains("later");
                int color = isFuture ? 0x808080 : COL_VALUE;
                String text = "• " + localizedFeat;
                int startFeatureY = rightY;
                for (net.minecraft.util.FormattedCharSequence line : font.split(Component.literal(text), 270)) {
                    g.drawString(font, line, rightX, rightY, color, false);
                    rightY += 9;
                }
                int endFeatureY = rightY;

                if (mx >= rightX && mx <= rightX + 270 && my >= startFeatureY && my <= endFeatureY) {
                    String desc = TooltipHelper.getDescription(feat);
                    if (desc != null) {
                        this.hoveredTooltip = desc;
                    }
                }
            }

            java.util.List<String> resistances = new java.util.ArrayList<>();
            if (subrace.getParentRace() == CharacterRace.DWARF || subrace == CharacterSubrace.STOUT_HALFLING) {
                resistances.add(com.dndmod.dndmod.weapon.DamageType.POISON.getDisplayName());
            }
            if (subrace.getParentRace() == CharacterRace.TIEFLING) {
                resistances.add(com.dndmod.dndmod.weapon.DamageType.FIRE.getDisplayName());
            }
            if (ClientCharacterData.characterRace == CharacterRace.DRAGONBORN) {
                DragonAncestry ancestry = DragonAncestry.fromId(ClientCharacterData.dragonAncestry);
                if (ancestry != DragonAncestry.NONE && ancestry.getDamageType() != null) {
                    resistances.add(ancestry.getDamageType().getDisplayName());
                }
            }

            if (!resistances.isEmpty()) {
                rightY += 5;
                g.drawString(font, Component.translatable("gui.dndmod.sheet.resistances"), rightX, rightY, COL_TITLE, false);
                rightY += 10;
                for (String res : resistances) {
                    g.drawString(font, "- " + res, rightX + 6, rightY, COL_VALUE, false);
                    rightY += 9;
                }
            }

            // Классовые особенности
            java.util.List<String> classFeatures = new java.util.ArrayList<>();
            java.util.Set<com.dndmod.dndmod.character.ClassFeatureType> addedTypes = new java.util.HashSet<>();
            for (int l = 1; l <= ClientCharacterData.level; l++) {
                for (ClassFeature f : ClassFeatureRegistry.getFeaturesForLevel(cls, l, ClientCharacterData.characterSubclass)) {
                    if (f.getType() != ClassFeatureType.ABILITY_SCORE_IMPROVEMENT && f.getType() != ClassFeatureType.SUBCLASS_SELECTION) {
                        if (f.getType() == ClassFeatureType.FIGHTING_STYLE) {
                            FightingStyle style = FightingStyle.fromId(ClientCharacterData.fightingStyle);
                            if (style != FightingStyle.NONE) {
                                classFeatures.add(f.getDisplayName() + ": " + style.getDisplayName());
                            } else {
                                classFeatures.add(f.getDisplayName());
                            }
                        } else if (f.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE) {
                            FightingStyle style2 = FightingStyle.fromId(ClientCharacterData.fightingStyle2);
                            if (style2 != FightingStyle.NONE) {
                                classFeatures.add(f.getDisplayName() + ": " + style2.getDisplayName());
                            } else {
                                classFeatures.add(f.getDisplayName());
                            }
                        } else if (f.getType() == ClassFeatureType.HUNTERS_PREY) {
                            String currentOptions = ClientCharacterData.subclassOption;
                            String foundOption = "";
                            if (currentOptions != null && !currentOptions.isEmpty()) {
                                for (String opt : currentOptions.split(",")) {
                                    if (opt.equals("horde_breaker") || opt.equals("giant_slayer") || opt.equals("colossus_slayer")) {
                                        foundOption = opt;
                                        break;
                                    }
                                }
                            }
                            if (!foundOption.isEmpty()) {
                                classFeatures.add(f.getDisplayName() + ": " + Component.translatable("subclass_option.dndmod." + foundOption).getString());
                            } else {
                                classFeatures.add(f.getDisplayName());
                            }
                        } else if (f.getType() == ClassFeatureType.RANGER_COMPANION) {
                            String currentOptions = ClientCharacterData.subclassOption;
                            String foundOption = "";
                            if (currentOptions != null && !currentOptions.isEmpty()) {
                                for (String opt : currentOptions.split(",")) {
                                    if (opt.equals("beast_companion_wolf") || opt.equals("beast_companion_phantom")) {
                                        foundOption = opt;
                                        break;
                                    }
                                }
                            }
                            if (!foundOption.isEmpty()) {
                                classFeatures.add(f.getDisplayName() + ": " + Component.translatable("subclass_option.dndmod." + foundOption).getString());
                            } else {
                                classFeatures.add(f.getDisplayName());
                            }
                        } else if (f.getType() == ClassFeatureType.DEFENSIVE_TACTICS) {
                            String currentOptions = ClientCharacterData.subclassOption;
                            String foundOption = "";
                            if (currentOptions != null && !currentOptions.isEmpty()) {
                                for (String opt : currentOptions.split(",")) {
                                    if (opt.equals("multiattack_defense") || opt.equals("escape_the_horde") || opt.equals("steel_will")) {
                                        foundOption = opt;
                                        break;
                                    }
                                }
                            }
                            if (!foundOption.isEmpty()) {
                                classFeatures.add(f.getDisplayName() + ": " + Component.translatable("subclass_option.dndmod." + foundOption).getString());
                            } else {
                                classFeatures.add(f.getDisplayName());
                            }
                        } else if (f.getType() == ClassFeatureType.ASPECT_OF_THE_BEAST) {
                            String currentOptions = ClientCharacterData.subclassOption;
                            String foundOption = "";
                            if (currentOptions != null && !currentOptions.isEmpty()) {
                                for (String opt : currentOptions.split(",")) {
                                    if (opt.equals("aspect_wolf") || opt.equals("aspect_bear") || opt.equals("aspect_eagle")
                                            || opt.equals("aspect_elk") || opt.equals("aspect_tiger")) {
                                        foundOption = opt;
                                        break;
                                    }
                                }
                            }
                            if (!foundOption.isEmpty()) {
                                classFeatures.add(f.getDisplayName() + ": " + Component.translatable("subclass_option.dndmod." + foundOption).getString());
                            } else {
                                classFeatures.add(f.getDisplayName());
                            }
                        } else if (f.getType() == ClassFeatureType.ELDRITCH_INVOCATIONS) {
                            if (addedTypes.contains(ClassFeatureType.ELDRITCH_INVOCATIONS)) {
                                continue;
                            }
                            addedTypes.add(ClassFeatureType.ELDRITCH_INVOCATIONS);
                            
                            classFeatures.add(f.getDisplayName());
                            if (!ClientCharacterData.eldritchInvocations.isEmpty()) {
                                for (String inv : ClientCharacterData.eldritchInvocations) {
                                    String key = "warlock_invocation.dndmod." + inv;
                                    String displayName = net.minecraft.locale.Language.getInstance().has(key)
                                            ? Component.translatable(key).getString()
                                            : inv;
                                    classFeatures.add("  " + displayName);
                                }
                            }
                        } else {
                            classFeatures.add(f.getDisplayName());
                        }
                    }
                }
            }

            if (!classFeatures.isEmpty()) {
                rightY += 8;
                drawCenter(g, Component.translatable("gui.dndmod.sheet.class_features").getString(), x + 310, rightY, COL_TITLE);
                rightY += 13;
                for (String feat : classFeatures) {
                    String text = "• " + feat;
                    int startFeatureY = rightY;
                    for (net.minecraft.util.FormattedCharSequence line : font.split(Component.literal(text), 270)) {
                        g.drawString(font, line, rightX, rightY, COL_VALUE, false);
                        rightY += 9;
                    }
                    int endFeatureY = rightY;

                    if (mx >= rightX && mx <= rightX + 270 && my >= startFeatureY && my <= endFeatureY) {
                        String desc = TooltipHelper.getDescription(feat);
                        if (desc != null) {
                            this.hoveredTooltip = desc;
                        }
                    }
                }
            }

            if (!com.dndmod.dndmod.client.ClientCharacterData.feats.isEmpty()) {
                rightY += 8;
                drawCenter(g, Component.translatable("gui.dndmod.sheet.feats").getString(), x + 310, rightY, COL_TITLE);
                rightY += 13;
                for (String featId : com.dndmod.dndmod.client.ClientCharacterData.feats) {
                    com.dndmod.dndmod.character.Feat feat = com.dndmod.dndmod.character.Feat.fromId(featId);
                    if (feat == null) continue;

                    String text = "• " + feat.getDisplayName();
                    int startFeatureY = rightY;
                    for (net.minecraft.util.FormattedCharSequence line : font.split(Component.literal(text), 270)) {
                        g.drawString(font, line, rightX, rightY, COL_VALUE, false);
                        rightY += 9;
                    }
                    int endFeatureY = rightY;

                    if (mx >= rightX && mx <= rightX + 270 && my >= startFeatureY && my <= endFeatureY) {
                        this.hoveredTooltip = feat.getDescription();
                    }
                }
            }

            java.util.Set<com.dndmod.dndmod.character.ArtisanTool> effectiveTools = ClientCharacterData.getEffectiveArtisanTools();
            if (!effectiveTools.isEmpty()) {
                rightY += 8;
                drawCenter(g, Component.translatable("gui.dndmod.sheet.artisan_tools").getString(), x + 310, rightY, COL_TITLE);
                rightY += 13;
                for (com.dndmod.dndmod.character.ArtisanTool tool : effectiveTools) {
                    String text = "• " + tool.getDisplayName();
                    int startToolY = rightY;
                    for (net.minecraft.util.FormattedCharSequence line : font.split(Component.literal(text), 270)) {
                        g.drawString(font, line, rightX, rightY, COL_VALUE, false);
                        rightY += 9;
                    }
                    int endToolY = rightY;

                    if (mx >= rightX && mx <= rightX + 270 && my >= startToolY && my <= endToolY) {
                        this.hoveredTooltip = tool.getDescription();
                    }
                }
            }
        }

        // --- XP Bar ---
        xpBar.render(g, x + 140, y + SHEET_H - 45);

        super.render(g, mx, my, pt);

        if (hoveredTooltip != null) {
            g.renderComponentTooltip(font, List.of(Component.literal(hoveredTooltip)), mx, my);
        }
    }

    private void drawCenter(GuiGraphics g, String text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private void divider(GuiGraphics g, int x, int y, int w) {
        g.fill(x + 8, y, x + w - 8, y + 1, 0xFF555555);
        g.fill(x + 8, y + 1, x + w - 8, y + 2, 0xFFFFFFFF);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
