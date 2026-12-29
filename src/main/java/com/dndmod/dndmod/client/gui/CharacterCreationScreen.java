package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.character.*;
import com.dndmod.dndmod.network.packet.CharacterCreationPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.client.gui.creation.CreationThemeRenderer;
import com.dndmod.dndmod.client.gui.creation.CreationUiDecorationManager;
import com.dndmod.dndmod.client.gui.creation.ThemedCreationButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Многоступенчатый экран создания персонажа D&D.
 * Шаги: Раса → (Подраса, если есть) → Класс → Характеристики+Имя.
 * Боковая навигация, ванильный стиль Minecraft.
 */
public class CharacterCreationScreen extends Screen {

    // --- Идентификаторы шагов ---
    private static final int STEP_RACE         = 0;
    private static final int STEP_SUBRACE      = 1;
    private static final int STEP_CLASS        = 2;
    private static final int STEP_SUBCLASS     = 6;
    private static final int STEP_CLASS_SKILLS  = 3;
    private static final int STEP_BACKGROUND   = 4;
    private static final int STEP_ABILITIES    = 5;
    private static final int STEP_FIGHTING_STYLE = 7;
    private static final int STEP_EXPERTISE      = 8;
    private static final int STEP_DRAGON_ANCESTRY = 9;
    private static final int STEP_SPELLS          = 10;
    private static final int STEP_ARTISAN_TOOL    = 11;

    private SpellSlotSelectionWidget creationCantripWidget = null;
    private SpellSlotSelectionWidget creationSpellWidget = null;

    // --- Цвета (ванильные, динамические) ---
    private int COL_TITLE   = 0x404040;
    private int COL_LABEL   = 0x404040;
    private int COL_DARK    = 0x808080;
    private int COL_GREEN   = 0x3F7A27;
    private int COL_SIDEBAR = 0x808080;
    private static final int COL_RED    = 0xFF5555;

    // --- Геометрия ---
    private static final int SIDEBAR_W = 84;
    private static final int MAIN_W    = 306;
    private static final int TOTAL_W   = SIDEBAR_W + MAIN_W;
    private static final int TOTAL_H   = 260;

    // --- Состояние ---
    private int currentStep = STEP_RACE;

    private CharacterRace        selectedRace       = CharacterRace.HUMAN;
    private CharacterSubrace     selectedSubrace    = CharacterSubrace.HUMAN_DEFAULT;
    private CharacterBackground  selectedBackground = CharacterBackground.SOLDIER;
    private ArtisanTool          selectedArtisanTool = null;
    private CharacterClass       selectedClass      = CharacterClass.WARRIOR;
    private String               selectedSubclass   = "";
    private FightingStyle        selectedFightingStyle = FightingStyle.DUELIST;
    private DragonAncestry       selectedDragonAncestry = DragonAncestry.WHITE;
    private final java.util.List<Skill> selectedClassSkills = new java.util.ArrayList<>();
    private final java.util.List<Skill> selectedExpertiseSkills = new java.util.ArrayList<>();
    private final java.util.List<Skill> selectedHalfElfSkills = new java.util.ArrayList<>();
    private final java.util.List<Skill> selectedKnowledgeDomainSkills = new java.util.ArrayList<>();
    private CharacterClass lastClassForSpells = null;
    private String lastSubclassForSpells = null;

    private double scrollAmount = 0.0;
    private int totalSkillsHeight = 0;

    private static class RenderedWidget {
        final boolean isHeader;
        final String headerText;
        final Button button;
        final int originalY;

        RenderedWidget(String headerText, int originalY) {
            this.isHeader = true;
            this.headerText = headerText;
            this.button = null;
            this.originalY = originalY;
        }

        RenderedWidget(Button button, int originalY) {
            this.isHeader = false;
            this.headerText = null;
            this.button = button;
            this.originalY = originalY;
        }
    }
    private final java.util.List<RenderedWidget> skillWidgets = new java.util.ArrayList<>();

    private final int[] baseScores = new int[AbilityType.COUNT];
    private final java.util.LinkedHashSet<AbilityType> chosenBonusTypes = new java.util.LinkedHashSet<>();
    private int localPreviewGenMode = com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA;
    private final int[] assignedPoolIdx = new int[]{-1, -1, -1, -1, -1, -1};
    private int selectedPoolIdx = -1;
    private boolean wasPoolReady = false;
    private boolean diceRollConfirmed = false;
    private final boolean[] packRolled = new boolean[6];
    private final long[] packRollStartMs = new long[6];
    private int pendingPackToTrigger = -1;
    private int lastInspectedPoolIdx = 0;

    private boolean areAllPacksRolled() {
        for (boolean r : packRolled) {
            if (!r) return false;
        }
        return true;
    }

    private String  pendingName = "";
    private String  warningText = "";
    private String hoveredTooltip = null;
    private final CreationUiDecorationManager themeManager = new CreationUiDecorationManager();

    // --- Позиции ---
    private int totalX, totalY, mainX, mainY;

    private static final net.minecraft.resources.ResourceLocation ROCK_GNOME_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/rock_gnome_background.png");
    private static final net.minecraft.resources.ResourceLocation FOREST_GNOME_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/forest_gnome_background.png");
    private static final net.minecraft.resources.ResourceLocation MOUNTAIN_DWARF_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/mountain_dwarf_background.png");
    private static final net.minecraft.resources.ResourceLocation HILL_DWARF_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/hill_dwarf_background.png");
    private static final net.minecraft.resources.ResourceLocation DRAGONBORN_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/dragonborn_background.png");
    private static final net.minecraft.resources.ResourceLocation HALF_ORC_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/half_orc_background.png");
    private static final net.minecraft.resources.ResourceLocation STOUT_HALFLING_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/stout_halfling_background.png");
    private static final net.minecraft.resources.ResourceLocation LIGHTFOOT_HALFLING_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/lightfoot_halfling_background.png");
    private static final net.minecraft.resources.ResourceLocation HALF_ELF_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/half_elf_background.png");
    private static final net.minecraft.resources.ResourceLocation HIGH_ELF_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/high_elf_background.png");
    private static final net.minecraft.resources.ResourceLocation WOOD_ELF_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/wood_elf_background.png");
    private static final net.minecraft.resources.ResourceLocation DROW_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/drow_background.png");
    private static final net.minecraft.resources.ResourceLocation HUMAN_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/human_background.png");
    private static final net.minecraft.resources.ResourceLocation TIEFLING_BG =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/tiefling_background.png");

    private net.minecraft.resources.ResourceLocation currentBg = null;
    private net.minecraft.resources.ResourceLocation previousBg = null;
    private float currentBgProgress = 0.0f;
    private float previousBgProgress = 0.0f;
    private CharacterSubrace lastSubrace = null;

    private static class ScreenColors {
        final int title;
        final int label;
        final int dark;
        final int green;
        final int sidebar;

        ScreenColors(int title, int label, int dark, int green, int sidebar) {
            this.title = title;
            this.label = label;
            this.dark = dark;
            this.green = green;
            this.sidebar = sidebar;
        }
    }

    private static final ScreenColors VANILLA_COLORS = new ScreenColors(0x404040, 0x404040, 0x808080, 0x3F7A27, 0x808080);
    private static final ScreenColors GNOME_COLORS = new ScreenColors(0xFFC58AE6, 0xFFD7B4F3, 0xFFB281CD, 0xFF9B59B6, 0xFFB281CD);
    private static final ScreenColors HUMAN_COLORS = new ScreenColors(0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF);
    private static final ScreenColors TIEFLING_COLORS = new ScreenColors(0xFF000000, 0xFF000000, 0xFF000000, 0xFF000000, 0xFF8B0000);
    private static final ScreenColors FOREST_GNOME_COLORS = new ScreenColors(0xFFF6F2D8, 0xFFECE8C8, 0xFFDFE8C4, 0xFF9DF08A, 0xFFEFD9A8);
    private static final ScreenColors DRAGONBORN_COLORS = new ScreenColors(0xFFFFE6B8, 0xFFF7D8A0, 0xFFE8C89B, 0xFFFF9B42, 0xFFE8C07D);
    private static final ScreenColors MOUNTAIN_DWARF_COLORS = new ScreenColors(0xFF141E2B, 0xFF192433, 0xFF1F2D3E, 0xFF1D6B3C, 0xFFE6EEF7);
    private static final ScreenColors HILL_DWARF_COLORS = new ScreenColors(0xFF1A140F, 0xFF211912, 0xFF2B2118, 0xFF2E6B24, 0xFFF5E6C8);
    private static final ScreenColors HALF_ORC_COLORS = new ScreenColors(0xFFFFEBD2, 0xFFF5DEC0, 0xFFF0D4B0, 0xFFFF7A59, 0xFFF2D4B0);
    private static final ScreenColors STOUT_HALFLING_COLORS = new ScreenColors(0xFF1E2614, 0xFF222B18, 0xFF26331A, 0xFF246B1E, 0xFFFFF7D6);
    private static final ScreenColors LIGHTFOOT_HALFLING_COLORS = new ScreenColors(0xFF1D2418, 0xFF222A1B, 0xFF273120, 0xFF216927, 0xFFF7ECCD);
    private static final ScreenColors HALF_ELF_COLORS = new ScreenColors(0xFFFFEDD1, 0xFFF7E5C8, 0xFFEAD7BA, 0xFF8CE6A8, 0xFFEFE4CE);
    private static final ScreenColors HIGH_ELF_COLORS = new ScreenColors(0xFF162436, 0xFF1B2B40, 0xFF21344D, 0xFF1A6B4A, 0xFF182233);
    private static final ScreenColors WOOD_ELF_COLORS = new ScreenColors(0xFF14241A, 0xFF182B1E, 0xFF1F3626, 0xFF1E6E30, 0xFFF2E6C9);
    private static final ScreenColors DROW_COLORS = new ScreenColors(0xFFF0E4FF, 0xFFE2D0FA, 0xFFCBB8EB, 0xFF75F0D2, 0xFFD9C2FF);

    private ScreenColors getColorsForBg(net.minecraft.resources.ResourceLocation bg) {
        if (bg == ROCK_GNOME_BG) return GNOME_COLORS;
        if (bg == FOREST_GNOME_BG) return FOREST_GNOME_COLORS;
        if (bg == MOUNTAIN_DWARF_BG) return MOUNTAIN_DWARF_COLORS;
        if (bg == HILL_DWARF_BG) return HILL_DWARF_COLORS;
        if (bg == DRAGONBORN_BG) return DRAGONBORN_COLORS;
        if (bg == HALF_ORC_BG) return HALF_ORC_COLORS;
        if (bg == STOUT_HALFLING_BG) return STOUT_HALFLING_COLORS;
        if (bg == LIGHTFOOT_HALFLING_BG) return LIGHTFOOT_HALFLING_COLORS;
        if (bg == HALF_ELF_BG) return HALF_ELF_COLORS;
        if (bg == HIGH_ELF_BG) return HIGH_ELF_COLORS;
        if (bg == WOOD_ELF_BG) return WOOD_ELF_COLORS;
        if (bg == DROW_BG) return DROW_COLORS;
        if (bg == HUMAN_BG) return HUMAN_COLORS;
        if (bg == TIEFLING_BG) return TIEFLING_COLORS;
        return VANILLA_COLORS;
    }

    private net.minecraft.resources.ResourceLocation getBackgroundArtForSubrace(CharacterSubrace sub) {
        if (sub == null) return null;
        return switch (sub) {
            case FOREST_GNOME -> FOREST_GNOME_BG;
            case ROCK_GNOME -> ROCK_GNOME_BG;
            case MOUNTAIN_DWARF -> MOUNTAIN_DWARF_BG;
            case HILL_DWARF -> HILL_DWARF_BG;
            case DRAGONBORN_DEFAULT -> DRAGONBORN_BG;
            case HALF_ORC_DEFAULT -> HALF_ORC_BG;
            case STOUT_HALFLING -> STOUT_HALFLING_BG;
            case LIGHTFOOT_HALFLING -> LIGHTFOOT_HALFLING_BG;
            case HALF_ELF_DEFAULT -> HALF_ELF_BG;
            case TIEFLING_DEFAULT -> TIEFLING_BG;
            case HUMAN_DEFAULT -> HUMAN_BG;
            case HIGH_ELF -> HIGH_ELF_BG;
            case WOOD_ELF -> WOOD_ELF_BG;
            case DROW -> DROW_BG;
        };
    }

    public CharacterCreationScreen() {
        super(Component.translatable("gui.dndmod.character_creation_title"));
        for (int i = 0; i < AbilityType.COUNT; i++) baseScores[i] = AbilityScores.MIN_SCORE;
        java.util.Arrays.fill(assignedPoolIdx, -1);
        selectedPoolIdx = -1;
        wasPoolReady = ClientCharacterData.hasPendingRolledPool;
        if (ClientCharacterData.worldGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE) {
            localPreviewGenMode = com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE;
        }
    }

    private int getEffectiveGenMode() {
        if (ClientCharacterData.worldGenMode != com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET) {
            return ClientCharacterData.worldGenMode;
        }
        if (ClientCharacterData.isWorldHost) {
            return localPreviewGenMode;
        }
        return com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET;
    }

    public void onWorldRulesSynced() {
        if (ClientCharacterData.worldGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE) {
            localPreviewGenMode = com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE;
        } else if (ClientCharacterData.worldGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA) {
            localPreviewGenMode = com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA;
        }
        if (!ClientCharacterData.hasPendingRolledPool) {
            java.util.Arrays.fill(assignedPoolIdx, -1);
            selectedPoolIdx = -1;
            diceRollConfirmed = false;
            java.util.Arrays.fill(packRolled, false);
            java.util.Arrays.fill(packRollStartMs, 0L);
            // Не сбрасываем pendingPackToTrigger, пока не пришёл пул от сервера (кроме явного переключения в квоту)
            if (ClientCharacterData.worldGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA) {
                pendingPackToTrigger = -1;
            }
        } else if (pendingPackToTrigger >= 0 && pendingPackToTrigger < 6) {
            // Запускаем медленную 3D-анимацию именно той пачки 4к6, которую нажал игрок с первого клика
            packRolled[pendingPackToTrigger] = true;
            packRollStartMs[pendingPackToTrigger] = net.minecraft.Util.getMillis();
            pendingPackToTrigger = -1;
        }
        wasPoolReady = ClientCharacterData.hasPendingRolledPool;
        if (currentStep == STEP_ABILITIES) {
            buildWidgets();
        }
    }

    private boolean areAllDiceAssigned() {
        for (int i = 0; i < AbilityType.COUNT; i++) {
            if (assignedPoolIdx[i] < 0) return false;
        }
        return true;
    }

    private int getAssignedAbilityForPool(int poolIdx) {
        for (int i = 0; i < AbilityType.COUNT; i++) {
            if (assignedPoolIdx[i] == poolIdx) return i;
        }
        return -1;
    }

    private int getFirstUnassignedPoolIdx() {
        for (int p = 0; p < 6; p++) {
            if (getAssignedAbilityForPool(p) < 0) return p;
        }
        return -1;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen()    { return false; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (currentStep == STEP_SPELLS) {
            if (creationCantripWidget != null && creationCantripWidget.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if (creationSpellWidget != null && creationSpellWidget.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        if (currentStep == STEP_CLASS_SKILLS) {
            // БАГФИКС: Скрытые за пределами scissor-области кнопки прокрученного списка навыков
            // могли перехватывать клики мыши выше/ниже видимого окна (особенно по зоне заголовка и нижней панели).
            // РЕШЕНИЕ: Перед передачей клика в super.mouseClicked явно выключаем visible у кнопок вне вьюпорта.
            int innerTop = mainY + 30;
            int innerBottom = mainY + TOTAL_H - 35;
            boolean insideViewport = (mouseX >= mainX + 5 && mouseX <= mainX + MAIN_W - 5
                    && mouseY >= innerTop && mouseY <= innerBottom);
            for (RenderedWidget rw : skillWidgets) {
                if (!rw.isHeader && rw.button != null) {
                    int by = rw.button.getY();
                    int bh = rw.button.getHeight();
                    rw.button.visible = insideViewport && (by + bh > innerTop) && (by < innerBottom);
                }
            }
        }
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (!handled && button == 0) {
            themeManager.handleTextPanelClick(mouseX, mouseY);
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (currentStep == STEP_SPELLS) {
            if (creationCantripWidget != null && creationCantripWidget.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
            if (creationSpellWidget != null && creationSpellWidget.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
        }
        if (currentStep == STEP_CLASS_SKILLS) {
            int innerTop = mainY + 30;
            int innerBottom = mainY + TOTAL_H - 35;
            int viewportHeight = innerBottom - innerTop;
            int maxScroll = Math.max(0, totalSkillsHeight - viewportHeight);
            this.scrollAmount = Math.max(0.0, Math.min(this.scrollAmount - scrollY * 10, (double) maxScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // =====================================================================
    // Видимые шаги (зависят от того, есть ли подрасы)
    // =====================================================================

    private List<Integer> getVisibleSteps() {
        List<Integer> steps = new ArrayList<>();
        steps.add(STEP_RACE);
        if (CharacterSubrace.raceHasSubraces(selectedRace)) {
            steps.add(STEP_SUBRACE);
        }
        steps.add(STEP_CLASS);
        if (ClassFeatureRegistry.getSubclassSelectionFeature(selectedClass, 1) != null) {
            steps.add(STEP_SUBCLASS);
        }
        if (selectedRace == CharacterRace.DRAGONBORN) {
            steps.add(STEP_DRAGON_ANCESTRY);
        }
        if (selectedClass == CharacterClass.WARRIOR) {
            steps.add(STEP_FIGHTING_STYLE);
        }
        steps.add(STEP_BACKGROUND);
        if (selectedBackground.grantsArtisanToolChoice()) {
            steps.add(STEP_ARTISAN_TOOL);
        }
        steps.add(STEP_CLASS_SKILLS);
        if (selectedClass == CharacterClass.ROGUE) {
            steps.add(STEP_EXPERTISE);
        }
        if (com.dndmod.dndmod.character.SpellSelectionRules.getKnownCantripsQuota(selectedClass, selectedSubclass, 1) > 0 ||
            com.dndmod.dndmod.character.SpellSelectionRules.getKnownSpellsQuota(selectedClass, selectedSubclass, 1) > 0) {
            steps.add(STEP_SPELLS);
        }
        steps.add(STEP_ABILITIES);
        return steps;
    }

    private String getStepName(int step) {
        String key = switch (step) {
            case STEP_RACE            -> "gui.dndmod.creation.step.race";
            case STEP_SUBRACE         -> "gui.dndmod.creation.step.subrace";
            case STEP_CLASS           -> "gui.dndmod.creation.step.class";
            case STEP_SUBCLASS        -> "gui.dndmod.creation.step.subclass";
            case STEP_FIGHTING_STYLE  -> "gui.dndmod.creation.step.fighting_style";
            case STEP_CLASS_SKILLS    -> "gui.dndmod.creation.step.class_skills";
            case STEP_BACKGROUND      -> "gui.dndmod.creation.step.background";
            case STEP_ARTISAN_TOOL    -> "gui.dndmod.creation.step.artisan_tool";
            case STEP_ABILITIES       -> "gui.dndmod.creation.step.abilities";
            case STEP_EXPERTISE       -> "gui.dndmod.creation.step.expertise";
            case STEP_DRAGON_ANCESTRY -> "gui.dndmod.creation.step.dragon_ancestry";
            case STEP_SPELLS          -> "gui.dndmod.creation.step.spells";
            default -> "";
        };
        return key.isEmpty() ? "" : Component.translatable(key).getString();
    }

    private String getSidebarTabLabel(int step, int idx, int currentIdx) {
        if (idx <= currentIdx) {
            String chosen = switch (step) {
                case STEP_RACE            -> selectedRace.getDisplayName();
                case STEP_SUBRACE         -> selectedSubrace.getDisplayName();
                case STEP_CLASS           -> selectedClass.getDisplayName();
                case STEP_SUBCLASS        -> !selectedSubclass.isEmpty()
                        ? com.dndmod.dndmod.character.SubclassIdentifiers.getDisplayNameString(selectedSubclass)
                        : "";
                case STEP_FIGHTING_STYLE  -> selectedFightingStyle.getDisplayName();
                case STEP_BACKGROUND      -> selectedBackground.getDisplayName();
                case STEP_ARTISAN_TOOL    -> selectedArtisanTool != null ? selectedArtisanTool.getDisplayName() : "";
                case STEP_DRAGON_ANCESTRY -> selectedDragonAncestry.getDisplayName();
                default -> "";
            };
            if (!chosen.isEmpty()) {
                return chosen;
            }
        }
        return getStepName(step);
    }

    // =====================================================================
    // INIT
    // =====================================================================

    @Override
    protected void init() {
        totalX = (this.width - TOTAL_W) / 2;
        totalY = (this.height - TOTAL_H) / 2;
        mainX  = totalX + SIDEBAR_W;
        mainY  = totalY;
        buildWidgets();
    }

    private ThemedCreationButton createThemedButton(String stableKey, Component label, int x, int y, int w, int h, Button.OnPress onPress) {
        return new ThemedCreationButton(stableKey, x, y, w, h, label, onPress, themeManager);
    }

    private void buildWidgets() {
        // Сохраняем имя перед пересозданием (поле убрано)
        this.clearWidgets();

        List<Integer> visible = getVisibleSteps();
        int currentIdx = visible.indexOf(currentStep);
        if (currentIdx < 0) { currentStep = STEP_RACE; currentIdx = 0; }

        int visibleCount = visible.size();
        int startY = totalY + 8;
        int availableH = TOTAL_H - 16;
        int rowH = Math.min(24, visibleCount > 0 ? availableH / visibleCount : 24);

        // --- Боковые вкладки (одиночный выбор отображается прямо внутри кнопки) ---
        for (int i = 0; i < visible.size(); i++) {
            final int step = visible.get(i);
            final int idx  = i;
            boolean canGo = (idx < currentIdx);

            ThemedCreationButton tab = createThemedButton(
                    "tab_" + step,
                    Component.literal(getSidebarTabLabel(step, i, currentIdx)),
                    totalX + 3, startY + i * rowH, SIDEBAR_W - 6, 20,
                    btn -> {
                        if (idx < visible.indexOf(currentStep)) {
                            warningText = "";
                            currentStep = step;
                            buildWidgets();
                        }
                    }
            ).setSelected(idx == currentIdx);
            tab.active = canGo;
            this.addRenderableWidget(tab);
        }

        // Reset scroll when step changes
        if (currentStep != STEP_CLASS_SKILLS) {
            scrollAmount = 0.0;
        }

        // --- Контент шага ---
        switch (currentStep) {
            case STEP_RACE         -> buildRaceStep();
            case STEP_SUBRACE      -> buildSubraceStep();
            case STEP_CLASS        -> buildClassStep();
            case STEP_SUBCLASS     -> buildSubclassStep();
            case STEP_FIGHTING_STYLE -> buildFightingStyleStep();
            case STEP_CLASS_SKILLS -> buildClassSkillsStep();
            case STEP_BACKGROUND   -> buildBackgroundStep();
            case STEP_ARTISAN_TOOL -> buildArtisanToolStep();
            case STEP_ABILITIES    -> buildAbilitiesStep();
            case STEP_EXPERTISE    -> buildExpertiseStep();
            case STEP_DRAGON_ANCESTRY -> buildDragonAncestryStep();
            case STEP_SPELLS       -> buildSpellsStep();
        }

        // --- Далее / Создать ---
        boolean isLast = (currentIdx == visible.size() - 1);
        Component nextLabel = Component.translatable(isLast ? "gui.dndmod.create_character" : "gui.dndmod.next");
        Button next = createThemedButton(
                "next",
                nextLabel,
                mainX + MAIN_W - 110, mainY + TOTAL_H - 26, 105, 20,
                btn -> onNext()
        );
        this.addRenderableWidget(next);

        if (currentStep == STEP_CLASS) {
            Button progressBtn = createThemedButton(
                    "progress",
                    Component.translatable("gui.dndmod.progress"),
                    mainX + 10, mainY + TOTAL_H - 26, 80, 20,
                    btn -> {
                        CharacterClass oldClass = ClientCharacterData.characterClass;
                        CharacterSubrace oldSub = ClientCharacterData.characterSubrace;
                        String oldSubclass = ClientCharacterData.characterSubclass;

                        ClientCharacterData.characterClass = selectedClass;
                        ClientCharacterData.characterSubrace = selectedSubrace;
                        ClientCharacterData.characterSubclass = selectedSubclass;

                        Minecraft.getInstance().setScreen(new ProgressionRoadmapScreen(this) {
                            @Override
                            public void onClose() {
                                ClientCharacterData.characterClass = oldClass;
                                ClientCharacterData.characterSubrace = oldSub;
                                ClientCharacterData.characterSubclass = oldSubclass;
                                super.onClose();
                            }
                        });
                    }
            );
            progressBtn.active = (selectedClass != null);
            this.addRenderableWidget(progressBtn);
        }

        // Регистрируем основные кнопки текущей вкладки для 2 обязательных уникальных расовых фич.
        List<String> mainButtonKeys = new ArrayList<>();
        for (var child : this.children()) {
            if (child instanceof ThemedCreationButton tcb) {
                String k = tcb.getStableKey();
                if (!k.startsWith("tab_") && tcb.getWidth() >= 34 && tcb.getHeight() >= 16) {
                    mainButtonKeys.add(k);
                }
            }
        }
        themeManager.registerTabButtons(currentStep, mainButtonKeys);
    }

    // =====================================================================
    // ШАГ 1 — РАСА
    // =====================================================================

    private void buildRaceStep() {
        CharacterRace[] races = CharacterRace.values();
        int cols = 3, cardW = 90, cardH = 20, gapX = 4, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 26;

        for (int i = 0; i < races.length; i++) {
            final CharacterRace race = races[i];
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            this.addRenderableWidget(createThemedButton(
                    "race_" + race.getId(),
                    Component.literal(race.getDisplayName()),
                    bx, by, cardW, cardH,
                    btn -> {
                        selectedRace = race;
                        selectedSubrace = CharacterSubrace.getDefaultFor(race);
                        if (selectedArtisanTool != null && CharacterRules.getRacialArtisanTools(selectedRace, selectedSubrace).contains(selectedArtisanTool)) {
                            selectedArtisanTool = null;
                        }
                        chosenBonusTypes.clear();
                        warningText = "";
                        selectedHalfElfSkills.clear();
                        selectedClassSkills.removeAll(selectedSubrace.getFixedRacialSkills());
                        buildWidgets();
                    }
            ).setSelected(race == selectedRace));
        }
    }

    // =====================================================================
    // ШАГ 2 — ПОДРАСА
    // =====================================================================

    private void buildSubraceStep() {
        List<CharacterSubrace> subs = CharacterSubrace.getSubracesFor(selectedRace);
        int cols = 2, cardW = 130, cardH = 20, gapX = 6, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 26;

        for (int i = 0; i < subs.size(); i++) {
            final CharacterSubrace sub = subs.get(i);
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            this.addRenderableWidget(createThemedButton(
                    "subrace_" + sub.getId(),
                    Component.literal(sub.getDisplayName()),
                    bx, by, cardW, cardH,
                    btn -> {
                        selectedSubrace = sub;
                        if (selectedArtisanTool != null && CharacterRules.getRacialArtisanTools(selectedRace, selectedSubrace).contains(selectedArtisanTool)) {
                            selectedArtisanTool = null;
                        }
                        chosenBonusTypes.clear();
                        warningText = "";
                        selectedClassSkills.removeAll(selectedSubrace.getFixedRacialSkills());
                        selectedHalfElfSkills.removeAll(selectedSubrace.getFixedRacialSkills());
                        buildWidgets();
                    }
            ).setSelected(sub == selectedSubrace));
        }
    }

    // =====================================================================
    // ВЫБОР ПРЕДЫСТОРИИ
    // =====================================================================

    private void buildBackgroundStep() {
        CharacterBackground[] bgs = CharacterBackground.values();
        int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 26;

        for (int i = 0; i < bgs.length; i++) {
            final CharacterBackground bg = bgs[i];
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            this.addRenderableWidget(createThemedButton(
                    "bg_" + bg.name(),
                    Component.literal(bg.getDisplayName()),
                    bx, by, cardW, cardH,
                    btn -> {
                        selectedBackground = bg;
                        if (!bg.grantsArtisanToolChoice()) {
                            selectedArtisanTool = null;
                        }
                        selectedClassSkills.remove(bg.getSkill1());
                        selectedClassSkills.remove(bg.getSkill2());
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(bg == selectedBackground));
        }
    }

    // =====================================================================
    // ВЫБОР ИНСТРУМЕНТА РЕМЕСЛЕННИКА
    // =====================================================================

    private void buildArtisanToolStep() {
        ArtisanTool[] tools = ArtisanTool.selectableValues();
        java.util.Set<ArtisanTool> racialTools = CharacterRules.getRacialArtisanTools(selectedRace, selectedSubrace);
        if (selectedArtisanTool != null && racialTools.contains(selectedArtisanTool)) {
            selectedArtisanTool = null;
        }
        int cols = 2, cardW = 140, cardH = 22, gapX = 10, gapY = 6;
        int gridX = mainX + 10, gridY = mainY + 42;

        for (int i = 0; i < tools.length; i++) {
            final ArtisanTool tool = tools[i];
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);
            boolean fromRace = racialTools.contains(tool);
            Component label = fromRace
                    ? tool.getDisplayComponent().copy().append(Component.translatable("gui.dndmod.creation.tag.race"))
                    : tool.getDisplayComponent();

            Button b = this.addRenderableWidget(createThemedButton(
                    "artisan_tool_" + tool.getId(),
                    label,
                    bx, by, cardW, cardH,
                    btn -> {
                        if (!fromRace) {
                            selectedArtisanTool = tool;
                            warningText = "";
                            buildWidgets();
                        }
                    }
            ).setSelected(tool == selectedArtisanTool));
            b.active = !fromRace;
        }
    }

    // =====================================================================
    // ШАГ 3 — КЛАСС
    // =====================================================================

    private void buildClassStep() {
        CharacterClass[] classes = CharacterClass.values();
        int cols = 3, cardW = 90, cardH = 20, gapX = 4, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 26;

        for (int i = 0; i < classes.length; i++) {
            final CharacterClass cls = classes[i];
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            this.addRenderableWidget(createThemedButton(
                    "class_" + cls.getId(),
                    Component.literal(cls.getDisplayName()),
                    bx, by, cardW, cardH,
                    btn -> {
                        themeManager.unlockClassTheme();
                        if (selectedClass != cls) {
                            selectedClass = cls;
                            selectedClassSkills.clear();
                            selectedHalfElfSkills.clear();
                            selectedKnowledgeDomainSkills.clear();
                            selectedSubclass = "";
                            creationCantripWidget = null;
                            creationSpellWidget = null;
                        }
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(cls == selectedClass));
        }
    }

    // =====================================================================
    // ВЫБОР ПОДКЛАССА
    // =====================================================================

    private void buildSubclassStep() {
        ClassFeature feature = ClassFeatureRegistry.getSubclassSelectionFeature(selectedClass, 1);
        if (feature == null) {
            currentStep = STEP_BACKGROUND;
            buildWidgets();
            return;
        }
        List<String> options = feature.getData();
        int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 26;

        for (int i = 0; i < options.size(); i++) {
            final String sc = options.get(i);
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            this.addRenderableWidget(createThemedButton(
                    "subclass_" + sc,
                    com.dndmod.dndmod.character.SubclassIdentifiers.getDisplayName(sc),
                    bx, by, cardW, cardH,
                    btn -> {
                        if (!sc.equals(selectedSubclass)) {
                            selectedSubclass = sc;
                            selectedKnowledgeDomainSkills.clear();
                            creationCantripWidget = null;
                            creationSpellWidget = null;
                        }
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(sc.equals(selectedSubclass)));
        }

        if (selectedClass == CharacterClass.SORCERER && com.dndmod.dndmod.character.SubclassIdentifiers.DRACONIC_BLOODLINE.equals(selectedSubclass)) {
            java.util.List<DragonAncestry> ancOptions = new java.util.ArrayList<>();
            for (DragonAncestry a : DragonAncestry.values()) {
                if (a != DragonAncestry.NONE) ancOptions.add(a);
            }
            int ancGridY = gridY + 35;
            for (int i = 0; i < ancOptions.size(); i++) {
                final DragonAncestry a = ancOptions.get(i);
                int bx = gridX + (i % cols) * (cardW + gapX);
                int by = ancGridY + (i / cols) * (cardH + gapY);

                String damageTypeName = a.getDamageType().getDisplayName();
                String label = a.getDisplayName() + " (" + damageTypeName + ")";

                Button btn = createThemedButton(
                        "dragon_" + a.name(),
                        Component.literal(label),
                        bx, by, cardW, cardH,
                        btnClick -> {
                            selectedDragonAncestry = a;
                            warningText = "";
                            buildWidgets();
                        }
                ).setSelected(a == selectedDragonAncestry);

                this.addRenderableWidget(btn);
            }
        }
    }

    // =====================================================================
    // ВЫБОР БОЕВОГО СТИЛЯ
    // =====================================================================

    private void buildFightingStyleStep() {
        java.util.List<FightingStyle> options = FightingStyle.getAvailableStyles(selectedClass);

        int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 26;

        for (int i = 0; i < options.size(); i++) {
            final FightingStyle style = options.get(i);
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            ThemedCreationButton btn = createThemedButton(
                    "style_" + style.name(),
                    Component.literal(style.getDisplayName()),
                    bx, by, cardW, cardH,
                    btnClick -> {
                        selectedFightingStyle = style;
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(style == selectedFightingStyle);

            btn.active = style.isActive();
            this.addRenderableWidget(btn);
        }
    }

    private void buildDragonAncestryStep() {
        java.util.List<DragonAncestry> options = new java.util.ArrayList<>();
        for (DragonAncestry a : DragonAncestry.values()) {
            if (a != DragonAncestry.NONE) {
                options.add(a);
            }
        }

        int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 26;

        for (int i = 0; i < options.size(); i++) {
            final DragonAncestry a = options.get(i);
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            String damageTypeName = a.getDamageType().getDisplayName();
            String label = a.getDisplayName() + " (" + damageTypeName + ")";

            Button btn = createThemedButton(
                    "dragon_" + a.name(),
                    Component.literal(label),
                    bx, by, cardW, cardH,
                    btnClick -> {
                        selectedDragonAncestry = a;
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(a == selectedDragonAncestry);

            this.addRenderableWidget(btn);
        }
    }

    // =====================================================================
    // ШАГ 3.5 — НАВЫКИ КЛАССА
    // =====================================================================

    private void buildClassSkillsStep() {
        skillWidgets.clear();

        int currentY = 0;

        // 1. Class Skills Header
        String classHeader = Component.translatable("gui.dndmod.creation.class_skills_header", selectedClassSkills.size(), selectedClass.getSkillChoiceCount()).getString();
        if (selectedClass == CharacterClass.BARD && selectedSubrace == CharacterSubrace.HALF_ELF_DEFAULT) {
            classHeader = Component.translatable("gui.dndmod.creation.bard_he_skills_header", selectedClassSkills.size()).getString();
        }
        skillWidgets.add(new RenderedWidget(classHeader, currentY));
        currentY += 14;

        // Get class skills
        java.util.List<Skill> classSkills = new java.util.ArrayList<>();
        if (selectedClass == CharacterClass.BARD) {
            classSkills.addAll(CharacterClass.ALL_STANDARD_SKILLS);
        } else {
            classSkills.addAll(selectedClass.getClassSkills());
        }
        classSkills.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));

        int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
        int gridX = mainX + 10;

        for (int i = 0; i < classSkills.size(); i += 2) {
            for (int col = 0; col < 2; col++) {
                int idx = i + col;
                if (idx >= classSkills.size()) break;
                Skill skill = classSkills.get(idx);

                boolean isBgSkill = (skill == selectedBackground.getSkill1() || skill == selectedBackground.getSkill2());
                boolean isRacialSkill = selectedSubrace.getFixedRacialSkills().contains(skill);
                boolean isSelected = selectedClassSkills.contains(skill);
                boolean isOtherSelected = selectedHalfElfSkills.contains(skill);

                String label;
                if (isBgSkill) {
                    label = skill.getDisplayName() + Component.translatable("gui.dndmod.creation.tag.bg").getString();
                } else if (isRacialSkill) {
                    label = skill.getDisplayName() + Component.translatable("gui.dndmod.creation.tag.race").getString();
                } else if (isOtherSelected) {
                    label = skill.getDisplayName() + Component.translatable("gui.dndmod.creation.tag.chosen").getString();
                } else {
                    label = (isSelected ? "● " : "○ ") + skill.getDisplayName();
                }

                int bx = gridX + col * (cardW + gapX);
                ThemedCreationButton btn = createThemedButton(
                        "skill_cls_" + skill.name(),
                        Component.literal(label),
                        bx, 0, cardW, cardH,
                        btnClick -> {
                            if (selectedClassSkills.contains(skill)) {
                                selectedClassSkills.remove(skill);
                            } else {
                                int maxClassSkills = selectedClass.getSkillChoiceCount();
                                if (selectedClass == CharacterClass.BARD && selectedSubrace == CharacterSubrace.HALF_ELF_DEFAULT) {
                                    maxClassSkills += 2;
                                }
                                if (selectedClassSkills.size() < maxClassSkills) {
                                    selectedClassSkills.add(skill);
                                }
                            }
                            buildWidgets();
                        }
                ).setSelected(isSelected);

                btn.active = !isBgSkill && !isRacialSkill && !isOtherSelected;
                this.addWidget(btn);
                skillWidgets.add(new RenderedWidget(btn, currentY));
            }
            currentY += cardH + gapY;
        }

        // 2. Universal Skills (Half-Elf)
        if (selectedSubrace == CharacterSubrace.HALF_ELF_DEFAULT && selectedClass != CharacterClass.BARD) {
            currentY += 5; // spacing
            String elfHeader = Component.translatable("gui.dndmod.creation.half_elf_header", selectedHalfElfSkills.size()).getString();
            skillWidgets.add(new RenderedWidget(elfHeader, currentY));
            currentY += 14;

            java.util.List<Skill> halfElfSkills = new java.util.ArrayList<>();
            java.util.List<Skill> classSkillsInElf = new java.util.ArrayList<>();

            for (Skill s : CharacterClass.ALL_STANDARD_SKILLS) {
                if (classSkills.contains(s)) {
                    classSkillsInElf.add(s);
                } else {
                    halfElfSkills.add(s);
                }
            }
            halfElfSkills.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));
            classSkillsInElf.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));

            java.util.List<Skill> combinedElf = new java.util.ArrayList<>();
            combinedElf.addAll(halfElfSkills);
            combinedElf.addAll(classSkillsInElf);

            for (int i = 0; i < combinedElf.size(); i += 2) {
                for (int col = 0; col < 2; col++) {
                    int idx = i + col;
                    if (idx >= combinedElf.size()) break;
                    Skill skill = combinedElf.get(idx);

                    boolean isBgSkill = (skill == selectedBackground.getSkill1() || skill == selectedBackground.getSkill2());
                    boolean isRacialSkill = selectedSubrace.getFixedRacialSkills().contains(skill);
                    boolean isSelected = selectedHalfElfSkills.contains(skill);
                    boolean isOtherSelected = selectedClassSkills.contains(skill);

                    String label;
                    if (isBgSkill) {
                        label = skill.getDisplayName() + Component.translatable("gui.dndmod.creation.tag.bg").getString();
                    } else if (isRacialSkill) {
                        label = skill.getDisplayName() + Component.translatable("gui.dndmod.creation.tag.race").getString();
                    } else if (isOtherSelected) {
                        label = skill.getDisplayName() + Component.translatable("gui.dndmod.creation.tag.chosen").getString();
                    } else {
                        label = (isSelected ? "● " : "○ ") + skill.getDisplayName();
                    }

                    int bx = gridX + col * (cardW + gapX);
                    ThemedCreationButton btn = createThemedButton(
                            "skill_he_" + skill.name(),
                            Component.literal(label),
                            bx, 0, cardW, cardH,
                            btnClick -> {
                                if (selectedHalfElfSkills.contains(skill)) {
                                    selectedHalfElfSkills.remove(skill);
                                } else if (selectedHalfElfSkills.size() < 2) {
                                    selectedHalfElfSkills.add(skill);
                                }
                                buildWidgets();
                            }
                    ).setSelected(isSelected);

                    btn.active = !isBgSkill && !isRacialSkill && !isOtherSelected;
                    this.addWidget(btn);
                    skillWidgets.add(new RenderedWidget(btn, currentY));
                }
                currentY += cardH + gapY;
            }
        }

        if (selectedClass == CharacterClass.CLERIC && com.dndmod.dndmod.character.SubclassIdentifiers.KNOWLEDGE_DOMAIN.equals(selectedSubclass)) {
            currentY += 5; // spacing
            String knowledgeHeader = Component.translatable("gui.dndmod.creation.knowledge_header", selectedKnowledgeDomainSkills.size()).getString();
            skillWidgets.add(new RenderedWidget(knowledgeHeader, currentY));
            currentY += 14;

            java.util.List<Skill> eligibleOptions = new java.util.ArrayList<>(java.util.List.of(
                Skill.HISTORY, Skill.ARCANA, Skill.NATURE, Skill.RELIGION
            ));
            eligibleOptions.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));

            for (int i = 0; i < eligibleOptions.size(); i += 2) {
                for (int col = 0; col < 2; col++) {
                    int idx = i + col;
                    if (idx >= eligibleOptions.size()) break;
                    Skill skill = eligibleOptions.get(idx);

                    boolean isBgSkill = (skill == selectedBackground.getSkill1() || skill == selectedBackground.getSkill2());
                    boolean isClassSkill = selectedClassSkills.contains(skill);
                    boolean isSelected = selectedKnowledgeDomainSkills.contains(skill);

                    String label;
                    if (isSelected) {
                        label = "● " + skill.getDisplayName();
                    } else {
                        label = "○ " + skill.getDisplayName();
                    }
                    if (isBgSkill) {
                        label += Component.translatable("gui.dndmod.creation.tag.bg").getString();
                    } else if (isClassSkill) {
                        label += Component.translatable("gui.dndmod.creation.tag.class").getString();
                    }

                    int bx = gridX + col * (cardW + gapX);
                    ThemedCreationButton btn = createThemedButton(
                            "skill_kn_" + skill.name(),
                            Component.literal(label),
                            bx, 0, cardW, cardH,
                            btnClick -> {
                                if (selectedKnowledgeDomainSkills.contains(skill)) {
                                    selectedKnowledgeDomainSkills.remove(skill);
                                } else if (selectedKnowledgeDomainSkills.size() < 2) {
                                    selectedKnowledgeDomainSkills.add(skill);
                                }
                                buildWidgets();
                            }
                    ).setSelected(isSelected);

                    btn.active = true;
                    this.addWidget(btn);
                    skillWidgets.add(new RenderedWidget(btn, currentY));
                }
                currentY += cardH + gapY;
            }
        }

        this.totalSkillsHeight = currentY;
    }

    private List<Skill> getEligibleExpertiseSkills() {
        List<Skill> list = new ArrayList<>();
        list.add(selectedBackground.getSkill1());
        list.add(selectedBackground.getSkill2());
        list.addAll(selectedClass.getFixedSkills());
        for (Skill s : selectedClassSkills) {
            if (!list.contains(s)) {
                list.add(s);
            }
        }
        for (Skill s : selectedHalfElfSkills) {
            if (!list.contains(s)) {
                list.add(s);
            }
        }
        list.removeIf(Skill::isSavingThrow);
        return list;
    }

    private void buildExpertiseStep() {
        java.util.List<Skill> skills = getEligibleExpertiseSkills();
        skills.sort((a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));

        int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
        int gridX = mainX + 10, gridY = mainY + 30;

        for (int i = 0; i < skills.size(); i++) {
            final Skill skill = skills.get(i);
            int bx = gridX + (i % cols) * (cardW + gapX);
            int by = gridY + (i / cols) * (cardH + gapY);

            boolean isSelected = selectedExpertiseSkills.contains(skill);
            String label = (isSelected ? "★ " : "☆ ") + skill.getDisplayName();

            ThemedCreationButton btn = createThemedButton(
                    "exp_" + skill.name(),
                    Component.literal(label),
                    bx, by, cardW, cardH,
                    btnClick -> {
                        if (selectedExpertiseSkills.contains(skill)) {
                            selectedExpertiseSkills.remove(skill);
                        } else if (selectedExpertiseSkills.size() < 2) {
                            selectedExpertiseSkills.add(skill);
                        }
                        buildWidgets();
                    }
            ).setSelected(isSelected);

            this.addRenderableWidget(btn);
        }
    }

    // =====================================================================
    // ШАГ 4 — ХАРАКТЕРИСТИКИ + ИМЯ
    // =====================================================================

    private void buildAbilitiesStep() {
        AbilityType[] types = AbilityType.values();
        int tableX = mainX + 10;
        int mode = getEffectiveGenMode();
        boolean hostCanChoose = (ClientCharacterData.worldGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET
                && ClientCharacterData.isWorldHost);

        if (hostCanChoose) {
            ThemedCreationButton quotaBtn = createThemedButton(
                    "mode_quota",
                    Component.translatable("gui.dndmod.creation.mode.quota"),
                    mainX + 10, mainY + 20, 138, 16,
                    btn -> {
                        localPreviewGenMode = com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA;
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(localPreviewGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA);
            quotaBtn.active = (localPreviewGenMode != com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA);
            this.addRenderableWidget(quotaBtn);

            ThemedCreationButton diceBtn = createThemedButton(
                    "mode_dice",
                    Component.translatable("gui.dndmod.creation.mode.dice"),
                    mainX + 158, mainY + 20, 138, 16,
                    btn -> {
                        localPreviewGenMode = com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE;
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(localPreviewGenMode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE);
            diceBtn.active = (localPreviewGenMode != com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE);
            this.addRenderableWidget(diceBtn);
        }

        if (mode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET) {
            return;
        }

        if (mode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA) {
            int tableY = mainY + 50;
            int rowH = 22;

            for (int i = 0; i < types.length; i++) {
                final AbilityType type = types[i];
                final int idx = i;
                int ry = tableY + i * rowH;

                this.addRenderableWidget(createThemedButton(
                        "stat_minus_" + i,
                        Component.literal("-"),
                        tableX + 88, ry, 18, 16,
                        btn -> {
                            if (baseScores[idx] > AbilityScores.MIN_SCORE) {
                                baseScores[idx]--;
                                warningText = "";
                                buildWidgets();
                            }
                        }
                ));

                this.addRenderableWidget(createThemedButton(
                        "stat_plus_" + i,
                        Component.literal("+"),
                        tableX + 128, ry, 18, 16,
                        btn -> {
                            if (baseScores[idx] < AbilityScores.MAX_SCORE && getRemainingPoints() > 0) {
                                baseScores[idx]++;
                                warningText = "";
                                buildWidgets();
                            }
                        }
                ));

                if (selectedSubrace.hasPlayerChoice() && selectedSubrace.canChoose(type)) {
                    boolean chosen = chosenBonusTypes.contains(type);
                    this.addRenderableWidget(createThemedButton(
                            "stat_bonus_" + i,
                            Component.literal(chosen ? "\u25CF" : "\u25CB"),
                            tableX + 158, ry, 16, 16,
                            btn -> {
                                if (chosenBonusTypes.contains(type)) {
                                    chosenBonusTypes.remove(type);
                                } else if (chosenBonusTypes.size() < selectedSubrace.getPlayerChoiceCount()) {
                                    chosenBonusTypes.add(type);
                                }
                                warningText = "";
                                buildWidgets();
                            }
                    ).setSelected(chosen));
                }
            }
            return;
        }

        // MODE_DICE: 4к6 (отбрасывается наименьший) × 6 — отдельный бросок каждой пачки + кнопка «Подтвердить»
        if (!diceRollConfirmed) {
            int gridStartX = mainX + 12;
            int gridStartY = mainY + 42;
            int cellW = 138;
            int cellH = 48;
            int gapX = 6;
            int gapY = 5;
            for (int p = 0; p < 6; p++) {
                if (packRolled[p]) continue;
                final int packIdx = p;
                int col = p % 2;
                int row = p / 2;
                int bx = gridStartX + col * (cellW + gapX) + (cellW - 104) / 2;
                int by = gridStartY + row * (cellH + gapY) + (cellH - 20) / 2;
                this.addRenderableWidget(createThemedButton(
                        "dice_pack_" + p,
                        Component.translatable("gui.dndmod.creation.roll_pack_btn"),
                        bx, by, 104, 20,
                        btn -> {
                            warningText = "";
                            if (!ClientCharacterData.hasPendingRolledPool) {
                                pendingPackToTrigger = packIdx;
                                PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.WorldRulesActionPacket(
                                        com.dndmod.dndmod.network.packet.WorldRulesActionPacket.ACTION_ROLL_CREATION_DICE,
                                        com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE));
                            } else {
                                packRolled[packIdx] = true;
                                packRollStartMs[packIdx] = net.minecraft.Util.getMillis();
                                buildWidgets();
                            }
                        }
                ));
            }
            ThemedCreationButton confirmDiceBtn = createThemedButton(
                    "dice_confirm",
                    Component.translatable("gui.dndmod.creation.confirm_dice"),
                    mainX + (MAIN_W - 120) / 2, mainY + 202, 120, 20,
                    btn -> {
                        if (ClientCharacterData.hasPendingRolledPool && areAllPacksRolled()) {
                            diceRollConfirmed = true;
                            warningText = "";
                            buildWidgets();
                        }
                    }
            );
            confirmDiceBtn.active = ClientCharacterData.hasPendingRolledPool && areAllPacksRolled();
            this.addRenderableWidget(confirmDiceBtn);
            return;
        }

        // Ряд из 6 выпавших значений
        int poolY = mainY + 42;
        int pillW = 34;
        int pillGap = 4;
        for (int p = 0; p < 6; p++) {
            final int poolIdx = p;
            int val = ClientCharacterData.pendingRolledScores[p];
            boolean assigned = getAssignedAbilityForPool(p) >= 0;
            boolean selected = (selectedPoolIdx == p);
            String label = selected ? ("[" + val + "]") : String.valueOf(val);
            ThemedCreationButton pillBtn = createThemedButton(
                    "dice_pool_" + p,
                    Component.literal(label),
                    mainX + 10 + p * (pillW + pillGap), poolY, pillW, 16,
                    btn -> {
                        selectedPoolIdx = (selectedPoolIdx == poolIdx) ? -1 : poolIdx;
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(selected);
            pillBtn.active = !assigned || selected;
            this.addRenderableWidget(pillBtn);
        }

        this.addRenderableWidget(createThemedButton(
                "dice_reset",
                Component.translatable("gui.dndmod.creation.reset_dice"),
                mainX + MAIN_W - 60, poolY, 50, 16,
                btn -> {
                    java.util.Arrays.fill(assignedPoolIdx, -1);
                    selectedPoolIdx = -1;
                    warningText = "";
                    buildWidgets();
                }
        ));

        int tableY = mainY + 72;
        int rowH = 22;
        for (int i = 0; i < types.length; i++) {
            final AbilityType type = types[i];
            final int idx = i;
            int ry = tableY + i * rowH;
            int assignedP = assignedPoolIdx[idx];
            String slotLabel = assignedP >= 0
                    ? String.valueOf(ClientCharacterData.pendingRolledScores[assignedP])
                    : "—";

            this.addRenderableWidget(createThemedButton(
                    "dice_slot_" + i,
                    Component.literal(slotLabel),
                    tableX + 94, ry, 46, 16,
                    btn -> {
                        if (selectedPoolIdx >= 0) {
                            int prevOwner = getAssignedAbilityForPool(selectedPoolIdx);
                            if (prevOwner >= 0) {
                                assignedPoolIdx[prevOwner] = -1;
                            }
                            assignedPoolIdx[idx] = selectedPoolIdx;
                            baseScores[idx] = ClientCharacterData.pendingRolledScores[selectedPoolIdx];
                            selectedPoolIdx = getFirstUnassignedPoolIdx();
                        } else if (assignedPoolIdx[idx] >= 0) {
                            int freed = assignedPoolIdx[idx];
                            assignedPoolIdx[idx] = -1;
                            selectedPoolIdx = freed;
                        } else {
                            int nextFree = getFirstUnassignedPoolIdx();
                            if (nextFree >= 0) {
                                assignedPoolIdx[idx] = nextFree;
                                baseScores[idx] = ClientCharacterData.pendingRolledScores[nextFree];
                                selectedPoolIdx = getFirstUnassignedPoolIdx();
                            }
                        }
                        warningText = "";
                        buildWidgets();
                    }
            ).setSelected(assignedP >= 0));

            if (selectedSubrace.hasPlayerChoice() && selectedSubrace.canChoose(type)) {
                boolean chosen = chosenBonusTypes.contains(type);
                this.addRenderableWidget(createThemedButton(
                        "stat_bonus_" + i,
                        Component.literal(chosen ? "\u25CF" : "\u25CB"),
                        tableX + 158, ry, 16, 16,
                        btn -> {
                            if (chosenBonusTypes.contains(type)) {
                                chosenBonusTypes.remove(type);
                            } else if (chosenBonusTypes.size() < selectedSubrace.getPlayerChoiceCount()) {
                                chosenBonusTypes.add(type);
                            }
                            warningText = "";
                            buildWidgets();
                        }
                ).setSelected(chosen));
            }
        }
    }

    private int getRemainingPoints() {
        int spent = 0;
        for (int s : baseScores) spent += (s - AbilityScores.MIN_SCORE);
        return AbilityScores.POINTS_TO_DISTRIBUTE - spent;
    }

    // =====================================================================
    // НАВИГАЦИЯ
    // =====================================================================

    private void onNext() {
        List<Integer> visible = getVisibleSteps();
        int idx = visible.indexOf(currentStep);

        if (currentStep == STEP_CLASS_SKILLS) {
            int expectedClassSkills = selectedClass.getSkillChoiceCount();
            if (selectedClass == CharacterClass.BARD && selectedSubrace == CharacterSubrace.HALF_ELF_DEFAULT) {
                expectedClassSkills += 2;
            }
            if (selectedClassSkills.size() != expectedClassSkills) {
                warningText = Component.translatable("gui.dndmod.creation.warn.class_skills", expectedClassSkills).getString();
                return;
            }
            if (selectedClass != CharacterClass.BARD && selectedSubrace == CharacterSubrace.HALF_ELF_DEFAULT) {
                if (selectedHalfElfSkills.size() != 2) {
                    warningText = Component.translatable("gui.dndmod.creation.warn.half_elf_skills").getString();
                    return;
                }
            }
            if (selectedClass == CharacterClass.CLERIC && com.dndmod.dndmod.character.SubclassIdentifiers.KNOWLEDGE_DOMAIN.equals(selectedSubclass)) {
                if (selectedKnowledgeDomainSkills.size() != 2) {
                    warningText = Component.translatable("gui.dndmod.creation.warn.knowledge_skills").getString();
                    return;
                }
            }
        }

        if (currentStep == STEP_EXPERTISE) {
            if (selectedExpertiseSkills.size() != 2) {
                warningText = Component.translatable("gui.dndmod.creation.warn.expertise").getString();
                return;
            }
        }

        if (currentStep == STEP_SUBCLASS) {
            if (selectedSubclass.isEmpty()) {
                warningText = Component.translatable("gui.dndmod.creation.warn.subclass").getString();
                return;
            }
        }

        if (currentStep == STEP_ARTISAN_TOOL) {
            if (selectedArtisanTool == null) {
                warningText = Component.translatable("gui.dndmod.creation.warn.artisan_tool").getString();
                return;
            }
        }

        if (idx == visible.size() - 1) {
            // Последний шаг — проверки и создание
            int mode = getEffectiveGenMode();
            if (mode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET) {
                warningText = Component.translatable("gui.dndmod.creation.waiting_host").getString();
                return;
            }
            if (mode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE) {
                if (!ClientCharacterData.hasPendingRolledPool || !areAllDiceAssigned()) {
                    warningText = Component.translatable("gui.dndmod.creation.warn.assign_all_dice").getString();
                    return;
                }
                for (int i = 0; i < AbilityType.COUNT; i++) {
                    baseScores[i] = ClientCharacterData.pendingRolledScores[assignedPoolIdx[i]];
                }
            } else {
                if (getRemainingPoints() != 0) {
                    warningText = Component.translatable("gui.dndmod.creation.warn.points", AbilityScores.POINTS_TO_DISTRIBUTE).getString();
                    return;
                }
            }
            if (selectedSubrace.hasPlayerChoice() && chosenBonusTypes.size() < selectedSubrace.getPlayerChoiceCount()) {
                warningText = Component.translatable("gui.dndmod.creation.warn.bonus_ability").getString();
                return;
            }
            confirm();
        } else {
            if (currentStep == STEP_CLASS) {
                themeManager.unlockClassTheme();
            }
            warningText = "";
            currentStep = visible.get(idx + 1);
            buildWidgets();
            String activeTabKey = "tab_" + currentStep;
            for (var child : this.children()) {
                if (child instanceof ThemedCreationButton tcb && activeTabKey.equals(tcb.getStableKey())) {
                    themeManager.triggerSidebarStepReminder(activeTabKey, tcb.getX(), tcb.getY(), tcb.getWidth(), tcb.getHeight());
                    break;
                }
            }
        }
    }

    
    private void buildSpellsStep() {
        if (selectedClass != lastClassForSpells || !java.util.Objects.equals(selectedSubclass, lastSubclassForSpells)) {
            creationCantripWidget = null;
            creationSpellWidget = null;
            lastClassForSpells = selectedClass;
            lastSubclassForSpells = selectedSubclass;
        }

        int startY = mainY + 36;
        int cantripQuota = com.dndmod.dndmod.character.SpellSelectionRules.getKnownCantripsQuota(selectedClass, selectedSubclass, 1);
        int spellQuota = com.dndmod.dndmod.character.SpellSelectionRules.getKnownSpellsQuota(selectedClass, selectedSubclass, 1);

        if (cantripQuota > 0) {
            if (creationCantripWidget == null) {
                java.util.List<com.dndmod.dndmod.spell.Spell> pool = com.dndmod.dndmod.character.SpellSelectionRules.getEligibleCantrips(selectedClass, selectedSubclass);
                creationCantripWidget = new SpellSlotSelectionWidget(net.minecraft.network.chat.Component.translatable("gui.dndmod.known_cantrips").getString(), pool, java.util.Collections.emptyList(), cantripQuota, false);
            }
            creationCantripWidget.setPosition(mainX + 15, startY, MAIN_W - 30);
            startY += creationCantripWidget.getHeight() + 10;
        } else {
            creationCantripWidget = null;
        }

        if (spellQuota > 0) {
            if (creationSpellWidget == null) {
                java.util.List<com.dndmod.dndmod.spell.Spell> pool = com.dndmod.dndmod.character.SpellSelectionRules.getEligibleSpells(selectedClass, selectedSubclass, 1);
                creationSpellWidget = new SpellSlotSelectionWidget(net.minecraft.network.chat.Component.translatable("gui.dndmod.known_spells").getString(), pool, java.util.Collections.emptyList(), spellQuota, false);
            }
            creationSpellWidget.setPosition(mainX + 15, startY, MAIN_W - 30);
        } else {
            creationSpellWidget = null;
        }
    }

private void confirm() {
        int expectedClassSkills = selectedClass.getSkillChoiceCount();
        if (selectedClass == CharacterClass.BARD && selectedSubrace == CharacterSubrace.HALF_ELF_DEFAULT) {
            expectedClassSkills += 2;
        }
        if (selectedClassSkills.size() != expectedClassSkills) {
            warningText = Component.translatable("gui.dndmod.creation.warn.skills", expectedClassSkills).getString();
            return;
        }
        if (selectedClass != CharacterClass.BARD && selectedSubrace == CharacterSubrace.HALF_ELF_DEFAULT) {
            if (selectedHalfElfSkills.size() != 2) {
                warningText = Component.translatable("gui.dndmod.creation.warn.half_elf_skills").getString();
                return;
            }
        }

        if (selectedClass == CharacterClass.CLERIC && com.dndmod.dndmod.character.SubclassIdentifiers.KNOWLEDGE_DOMAIN.equals(selectedSubclass)) {
            if (selectedKnowledgeDomainSkills.size() != 2) {
                warningText = Component.translatable("gui.dndmod.creation.warn.knowledge_skills").getString();
                return;
            }
        }

        if (selectedClass == CharacterClass.ROGUE && selectedExpertiseSkills.size() != 2) {
            warningText = Component.translatable("gui.dndmod.creation.warn.expertise").getString();
            return;
        }

        int cantripQuota = com.dndmod.dndmod.character.SpellSelectionRules.getKnownCantripsQuota(selectedClass, selectedSubclass, 1);
        int cantripsPoolSize = com.dndmod.dndmod.character.SpellSelectionRules.getEligibleCantrips(selectedClass, selectedSubclass).size();
        int expectedCantrips = Math.min(cantripQuota, cantripsPoolSize);
        if (expectedCantrips > 0 && (creationCantripWidget == null || creationCantripWidget.getSelectedIds().size() != expectedCantrips)) {
            warningText = Component.translatable("gui.dndmod.creation.warn.cantrips", expectedCantrips).getString();
            return;
        }

        int spellQuota = com.dndmod.dndmod.character.SpellSelectionRules.getKnownSpellsQuota(selectedClass, selectedSubclass, 1);
        int spellsPoolSize = com.dndmod.dndmod.character.SpellSelectionRules.getEligibleSpells(selectedClass, selectedSubclass, 1).size();
        int expectedSpells = Math.min(spellQuota, spellsPoolSize);
        if (expectedSpells > 0 && (creationSpellWidget == null || creationSpellWidget.getSelectedIds().size() != expectedSpells)) {
            warningText = Component.translatable("gui.dndmod.creation.warn.spells", expectedSpells).getString();
            return;
        }

        String name = net.minecraft.client.Minecraft.getInstance().player.getName().getString();

        String chosenId = chosenBonusTypes.stream().map(AbilityType::getId).collect(java.util.stream.Collectors.joining(","));
        java.util.List<String> skillIds = new java.util.ArrayList<>();
        for (Skill s : selectedClassSkills) {
            skillIds.add(s.getId());
        }
        for (Skill s : selectedHalfElfSkills) {
            skillIds.add(s.getId());
        }

        java.util.List<String> expertiseIds = new java.util.ArrayList<>();
        for (Skill s : selectedExpertiseSkills) {
            expertiseIds.add(s.getId());
        }

        if (selectedClass == CharacterClass.CLERIC && com.dndmod.dndmod.character.SubclassIdentifiers.KNOWLEDGE_DOMAIN.equals(selectedSubclass)) {
            for (Skill s : selectedKnowledgeDomainSkills) {
                if (!skillIds.contains(s.getId())) {
                    skillIds.add(s.getId());
                }
                if (!expertiseIds.contains(s.getId())) {
                    expertiseIds.add(s.getId());
                }
            }
        }

        String styleId = (selectedClass == CharacterClass.WARRIOR) ? selectedFightingStyle.getId() : "none";
        String ancestryId = (selectedRace == CharacterRace.DRAGONBORN || (selectedClass == CharacterClass.SORCERER && com.dndmod.dndmod.character.SubclassIdentifiers.DRACONIC_BLOODLINE.equals(selectedSubclass))) ? selectedDragonAncestry.getId() : "";

        java.util.List<String> creationCantrips = creationCantripWidget != null ? creationCantripWidget.getSelectedIds() : java.util.Collections.emptyList();
        java.util.List<String> creationSpells = creationSpellWidget != null ? creationSpellWidget.getSelectedIds() : java.util.Collections.emptyList();

        CharacterCreationPacket packet = new CharacterCreationPacket(
                selectedClass.getId(),
                selectedRace.getId(),
                selectedSubrace.getId(),
                selectedBackground.getId(),
                name,
                baseScores.clone(),
                chosenId,
                skillIds,
                selectedSubclass,
                styleId,
                expertiseIds,
                ancestryId,
                creationCantrips,
                creationSpells,
                getEffectiveGenMode(),
                (selectedBackground.grantsArtisanToolChoice() && selectedArtisanTool != null) ? selectedArtisanTool.getId() : ""
        );
        PacketDistributor.sendToServer(packet);
        this.onClose();
    }

    // =====================================================================
    // РЕНДЕР
    // =====================================================================

    private boolean hasBackgroundArt(CharacterSubrace sub) {
        // Фикс бага рассинхронизации фонов и анимации шторки перехода: раньше список подрас с артами
        // был продублирован вручную здесь и в getBackgroundArtForSubrace(), из-за чего при добавлении
        // новых фонов переходы между подрасами срабатывали некорректно (Single Source of Truth).
        return getBackgroundArtForSubrace(sub) != null;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Пустой — рисуем один раз в render()
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.hoveredTooltip = null;
        themeManager.beginFrame(selectedSubrace, selectedClass);

        // 1. Затемнение
        g.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);

        // Transition logic checking if both previous and current subraces have background arts
        net.minecraft.resources.ResourceLocation targetBg = getBackgroundArtForSubrace(selectedSubrace);
        if (lastSubrace != selectedSubrace) {
            boolean hadArtBefore = hasBackgroundArt(lastSubrace);
            boolean hasArtNow = hasBackgroundArt(selectedSubrace);

            if (hadArtBefore && hasArtNow) {
                // Instantly swap the background!
                previousBg = currentBg;
                previousBgProgress = 1.0f; // Keep static underneath
                currentBg = targetBg;
                currentBgProgress = 0.0f; // Slide new one on top
            } else if (hadArtBefore && !hasArtNow) {
                // Switching from art to no art: run reverse animation!
                previousBg = currentBg;
                previousBgProgress = currentBgProgress;
                currentBg = null;
                currentBgProgress = 0.0f;
            } else if (!hadArtBefore && hasArtNow) {
                // Switching from no art to art: run entrance animation!
                previousBg = null;
                previousBgProgress = 0.0f;
                currentBg = targetBg;
                currentBgProgress = 0.0f;
            }
            lastSubrace = selectedSubrace;
        }

        // Smooth progress updates
        if (currentBg != null) {
            if (currentBgProgress < 1.0f) {
                currentBgProgress = Math.min(1.0f, currentBgProgress + 0.015f);
            }
            if (currentBgProgress == 1.0f) {
                previousBg = null;
                previousBgProgress = 0.0f;
            }
        }
        if (previousBg != null && currentBg == null) {
            if (previousBgProgress > 0.0f) {
                previousBgProgress = Math.max(0.0f, previousBgProgress - 0.015f);
            }
            if (previousBgProgress == 0.0f) {
                previousBg = null;
            }
        }

        // Color blending
        if (currentBg != null) {
            ScreenColors from = getColorsForBg(previousBg);
            ScreenColors to = getColorsForBg(currentBg);
            float ease = easeInOutCubic(currentBgProgress);
            COL_TITLE = blendColor(from.title, to.title, ease);
            COL_LABEL = blendColor(from.label, to.label, ease);
            COL_DARK  = blendColor(from.dark, to.dark, ease);
            COL_GREEN = blendColor(from.green, to.green, ease);
            COL_SIDEBAR = blendColor(from.sidebar, to.sidebar, ease);
        } else if (previousBg != null) {
            ScreenColors from = VANILLA_COLORS;
            ScreenColors to = getColorsForBg(previousBg);
            float ease = easeInOutCubic(previousBgProgress);
            COL_TITLE = blendColor(from.title, to.title, ease);
            COL_LABEL = blendColor(from.label, to.label, ease);
            COL_DARK  = blendColor(from.dark, to.dark, ease);
            COL_GREEN = blendColor(from.green, to.green, ease);
            COL_SIDEBAR = blendColor(from.sidebar, to.sidebar, ease);
        } else {
            COL_TITLE = 0x404040;
            COL_LABEL = 0x404040;
            COL_DARK  = 0x808080;
            COL_GREEN = 0x3F7A27;
            COL_SIDEBAR = 0x808080;
        }

        // Draw backgrounds and vanilla panels
        float easeCurr = currentBg != null ? easeInOutCubic(currentBgProgress) : 0.0f;
        float easePrev = previousBg != null ? easeInOutCubic(previousBgProgress) : 0.0f;

        int dyCurr = (int) (TOTAL_H * easeCurr);
        int dyPrev = (int) (TOTAL_H * easePrev);

        if (currentBg != null) {
            // Draw previous bg underneath if it exists, otherwise draw vanilla panels in the background
            if (previousBg != null) {
                g.blit(previousBg, totalX, totalY, 0.0f, 0.0f, TOTAL_W, TOTAL_H, TOTAL_W, TOTAL_H);
            } else {
                GuiRenderHelper.renderVanillaPanel(g, totalX, totalY, SIDEBAR_W, TOTAL_H);
                GuiRenderHelper.renderVanillaPanel(g, mainX, mainY, MAIN_W, TOTAL_H);
            }

            // Draw current bg as a vertical wipe rising over the base layer
            if (dyCurr > 0) {
                int y_boundary = totalY + dyCurr;
                g.enableScissor(totalX, totalY, totalX + TOTAL_W, y_boundary);
                g.blit(currentBg, totalX, totalY, 0.0f, 0.0f, TOTAL_W, TOTAL_H, TOTAL_W, TOTAL_H);
                g.disableScissor();

                // Draw transition line
                if (dyCurr < TOTAL_H) {
                    drawTransitionLine(g, y_boundary);
                }
            }
        } else if (previousBg != null) {
            // No current bg: we are fading out previousBg to vanilla panels
            GuiRenderHelper.renderVanillaPanel(g, totalX, totalY, SIDEBAR_W, TOTAL_H);
            GuiRenderHelper.renderVanillaPanel(g, mainX, mainY, MAIN_W, TOTAL_H);

            if (dyPrev > 0) {
                int y_boundary = totalY + dyPrev;
                g.enableScissor(totalX, totalY, totalX + TOTAL_W, y_boundary);
                g.blit(previousBg, totalX, totalY, 0.0f, 0.0f, TOTAL_W, TOTAL_H, TOTAL_W, TOTAL_H);
                g.disableScissor();

                // Draw transition line
                if (dyPrev < TOTAL_H) {
                    drawTransitionLine(g, y_boundary);
                }
            }
        } else {
            // No background arts at all: just draw standard vanilla panels
            GuiRenderHelper.renderVanillaPanel(g, totalX, totalY, SIDEBAR_W, TOTAL_H);
            GuiRenderHelper.renderVanillaPanel(g, mainX, mainY, MAIN_W, TOTAL_H);
        }

        // 2.5 Внешняя рамка 2px вокруг всего окна создания персонажа (в стиле класса)
        CreationThemeRenderer.renderOuterFrame(g, themeManager, totalX, totalY, TOTAL_W, TOTAL_H);

        // 3. Боковая панель — подписи
        renderSidebarLabels(g);

        // 4. Контент
        renderStepContent(g, mx, my, pt);

        // 5. Предупреждение
        if (!warningText.isEmpty()) {
            drawCenter(g, warningText, mainX + MAIN_W / 2, mainY + TOTAL_H - 42, COL_RED);
        }

        // 6. Виджеты
        super.render(g, mx, my, pt);

        // 6.5 Частицы расовых декораций поверх кнопок и подложек
        themeManager.renderParticles(g);

        // 7. Отрисовка всплывающей подсказки
        if (hoveredTooltip != null) {
            g.renderComponentTooltip(font, List.of(Component.literal(hoveredTooltip)), mx, my);
        }
    }

    private void renderSidebarLabels(GuiGraphics g) {
        List<Integer> visible = getVisibleSteps();
        int curIdx = visible.indexOf(currentStep);

        int visibleCount = visible.size();
        int startY = totalY + 8;
        int availableH = TOTAL_H - 16;
        int rowH = Math.min(24, visibleCount > 0 ? availableH / visibleCount : 24);

        // Текст под кнопками сайдбара убран: одиночный выбор показывается прямо в кнопке.
        if (curIdx >= 0 && curIdx < visibleCount) {
            int ty = startY + curIdx * rowH;
            g.fill(totalX + 2, ty - 1, totalX + SIDEBAR_W - 2, ty + 21, 0x22000000);
        }
    }

    private void renderStepTitle(GuiGraphics g, String title, int cx) {
        int tw = Math.min(MAIN_W - 20, font.width(title) + 18);
        int tx = cx - tw / 2;
        int ty = mainY + 5;
        CreationThemeRenderer.renderTextPanel(g, themeManager, "title_step_" + currentStep, tx, ty, tw, 15);
        drawCenter(g, title, cx, ty + 4, CreationThemeRenderer.getPanelTitleColor(themeManager));
    }

    private List<String> getDisplayedRacialFeatures(CharacterSubrace sub) {
        if (sub == CharacterSubrace.DRAGONBORN_DEFAULT) {
            List<String> features = new ArrayList<>();
            String colorName = selectedDragonAncestry.getDisplayName().toLowerCase();
            features.add(Component.translatable("gui.dndmod.sheet.dragon_ancestry", colorName).getString());
            features.add(Component.translatable("racial_feature.dndmod.dragon_breath").getString());

            String dmgName = Component.translatable("gui.dndmod.sheet.none").getString();
            if (selectedDragonAncestry.getDamageType() != null) {
                dmgName = selectedDragonAncestry.getDamageType().getDisplayName().toLowerCase();
            }
            features.add(Component.translatable("gui.dndmod.sheet.resistance_item", dmgName).getString());
            return features;
        }
        return sub.getRacialFeatures();
    }

    private void renderStepContent(GuiGraphics g, int mx, int my, float pt) {
        int cx = mainX + MAIN_W / 2;
        int panelTitleCol = CreationThemeRenderer.getPanelTitleColor(themeManager);
        int panelBodyCol = CreationThemeRenderer.getPanelBodyColor(themeManager);
        int panelHiCol = CreationThemeRenderer.getPanelHighlightColor(themeManager);

        switch (currentStep) {
            case STEP_RACE -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.race").getString(), cx);
                // БАГФИКС: При длинном описании расы (3+ строки) фиксированное смещение mainY + 125
                // приводило к наложению текста описания на строку бонусов характеристик и особенностей.
                // РЕШЕНИЕ: Вычисляем detailsY динамически по числу строк описания и оборачиваем блок единой подложкой.
                int descY = mainY + 26 + 3 * 23 + 8;
                var descLines = font.split(Component.literal(selectedRace.getDescription()), 200);
                int detailsY = Math.max(mainY + 125, descY + descLines.size() * 10 + 4);
                String bonus = selectedSubrace.getBonusDescription(true);
                int featureCount = getDisplayedRacialFeatures(selectedSubrace).size();
                int blockBottom = detailsY + (bonus.isEmpty() ? 0 : 12) + 12 + featureCount * 12;
                int panelTop = descY - 5;
                int panelH = Math.min(mainY + TOTAL_H - 32, blockBottom + 4) - panelTop;
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_race_info", mainX + 14, panelTop, MAIN_W - 28, panelH);

                renderWrapped(g, selectedRace.getDescription(), cx, descY, 200, panelBodyCol);
                
                renderRaceDetailsBottom(g, selectedSubrace, cx, detailsY, mx, my);
            }
            case STEP_SUBRACE -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.subrace").getString(), cx);
                List<CharacterSubrace> subs = CharacterSubrace.getSubracesFor(selectedRace);
                
                // БАГФИКС: При добавлении 3-й подрасы эльфа (Дроу) список подрас занимает 2 строки,
                // из-за чего фиксированное смещение mainY + 60 перекрывало вторую строку карточек.
                // РЕШЕНИЕ: Динамически вычисляем Y описания по числу строк подрас.
                int subRows = (subs.size() + 1) / 2;
                int detailsY = mainY + 26 + subRows * 23 + 11;
                String bonus = selectedSubrace.getBonusDescription(true);
                int featureCount = getDisplayedRacialFeatures(selectedSubrace).size();
                int blockH = (bonus.isEmpty() ? 0 : 12) + 12 + featureCount * 12 + 8;
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_subrace_info", mainX + 14, detailsY - 4, MAIN_W - 28, Math.min(blockH, mainY + TOTAL_H - 32 - (detailsY - 4)));
                renderRaceDetailsBottom(g, selectedSubrace, cx, detailsY, mx, my);
            }
            case STEP_BACKGROUND -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.background").getString(), cx);
                int descY = mainY + 192;
                String skill1 = selectedBackground.getSkill1().getDisplayName();
                String skill2 = selectedBackground.getSkill2().getDisplayName();
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_bg_skills", mainX + 18, descY - 4, MAIN_W - 36, 30);
                drawCenter(g, Component.translatable("gui.dndmod.creation.bg_skills").getString(), cx, descY, panelTitleCol);
                drawCenter(g, skill1 + ", " + skill2, cx, descY + 12, panelBodyCol);
            }
            case STEP_ARTISAN_TOOL -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.artisan_tool").getString(), cx);
                int descY = mainY + 118;
                String descText = selectedArtisanTool != null
                        ? selectedArtisanTool.getDescription()
                        : Component.translatable("gui.dndmod.creation.choose.artisan_tool_hint").getString();
                var descLines = font.split(Component.literal(descText), MAIN_W - 36);
                int panelH = Math.max(46, descLines.size() * 10 + 24);
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_artisan_tool", mainX + 14, descY - 6, MAIN_W - 28, panelH);
                if (selectedArtisanTool != null) {
                    drawCenter(g, selectedArtisanTool.getDisplayName(), cx, descY, panelTitleCol);
                    renderWrapped(g, descText, cx, descY + 14, MAIN_W - 36, panelBodyCol);
                } else {
                    renderWrapped(g, descText, cx, descY + 6, MAIN_W - 36, panelBodyCol);
                }
            }
            case STEP_CLASS -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.class").getString(), cx);
                int descY = mainY + 26 + 4 * 23 + 8;
                var descLines = font.split(Component.literal(selectedClass.getDescription()), MAIN_W - 30);
                int featuresY = descY + descLines.size() * 10 + 6;
                List<ClassFeature> features = ClassFeatureRegistry.getFeaturesForLevel(selectedClass, 1);
                int panelBottom = features.isEmpty()
                        ? descY + descLines.size() * 10 + 4
                        : featuresY + 12 + features.size() * 12 + 3;
                int panelTop = descY - 5;
                int panelH = Math.min(mainY + TOTAL_H - 32, panelBottom) - panelTop;
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_class_info", mainX + 10, panelTop, MAIN_W - 20, panelH);

                renderWrapped(g, selectedClass.getDescription(), cx, descY, MAIN_W - 30, panelBodyCol);

                if (!features.isEmpty()) {
                    drawCenter(g, Component.translatable("gui.dndmod.creation.features_lvl1").getString(), cx, featuresY, panelTitleCol);
                    int itemY = featuresY + 12;
                    for (ClassFeature feature : features) {
                        String displayName = feature.getDisplayName();
                        String text = "• " + displayName;
                        int textWidth = font.width(text);
                        int minX = cx - textWidth / 2;
                        int maxX = cx + textWidth / 2;
                        int minY = itemY;
                        int maxY = itemY + 9;

                        boolean hovered = (mx >= minX && mx <= maxX && my >= minY && my <= maxY);
                        int color = hovered ? panelHiCol : panelBodyCol;

                        drawCenter(g, text, cx, itemY, color);

                        if (hovered) {
                            String desc = TooltipHelper.getDescription(displayName);
                            if (desc != null) {
                                this.hoveredTooltip = desc;
                            }
                        }
                        itemY += 12;
                    }
                }
            }
            case STEP_SUBCLASS -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.subclass").getString(), cx);
                if (selectedClass == CharacterClass.SORCERER && com.dndmod.dndmod.character.SubclassIdentifiers.DRACONIC_BLOODLINE.equals(selectedSubclass)) {
                    String ancLabel = Component.translatable("gui.dndmod.creation.dragon_ancestor").getString();
                    int lw = Math.min(MAIN_W - 20, font.width(ancLabel) + 12);
                    CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_dragon_label", mainX + 8, mainY + 26 + 21, lw, 13);
                    drawStringShadowed(g, ancLabel, mainX + 12, mainY + 26 + 23, panelTitleCol);
                }
            }
            case STEP_FIGHTING_STYLE -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.fighting_style").getString(), cx);
                java.util.List<FightingStyle> options = FightingStyle.getAvailableStyles(selectedClass);

                int descY = mainY + 120;
                String styleDesc = TooltipHelper.getDescription(selectedFightingStyle.getDisplayName());
                int descLines = styleDesc != null ? font.split(Component.literal(styleDesc), MAIN_W - 30).size() : 1;
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_style_desc", mainX + 10, descY - 5, MAIN_W - 20, 12 + descLines * 10 + 8);
                drawCenter(g, Component.translatable("gui.dndmod.creation.style_description").getString(), cx, descY, panelTitleCol);
                renderWrapped(g, styleDesc, cx, descY + 12, MAIN_W - 30, panelBodyCol);

                int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
                int gridX = mainX + 10, gridY = mainY + 26;
                for (int i = 0; i < options.size(); i++) {
                    FightingStyle style = options.get(i);
                    int bx = gridX + (i % cols) * (cardW + gapX);
                    int by = gridY + (i / cols) * (cardH + gapY);
                    if (mx >= bx && mx <= bx + cardW && my >= by && my <= by + cardH) {
                        String desc = TooltipHelper.getDescription(style.getDisplayName());
                        if (desc != null) {
                            this.hoveredTooltip = desc;
                        }
                    }
                }
            }
            case STEP_CLASS_SKILLS -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.skills").getString(), cx);

                int innerTop = mainY + 30;
                int innerBottom = mainY + TOTAL_H - 35;
                int viewportHeight = innerBottom - innerTop;

                // Scissor test
                g.enableScissor(mainX + 5, innerTop, mainX + MAIN_W - 5, innerBottom);

                int headerIdx = 0;
                for (RenderedWidget rw : skillWidgets) {
                    int drawY = innerTop + rw.originalY - (int) scrollAmount;
                    if (rw.isHeader) {
                        if (drawY >= innerTop - 13 && drawY <= innerBottom) {
                            CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_skill_hdr_" + headerIdx, mainX + 8, drawY, MAIN_W - 22, 12);
                            drawStringShadowed(g, rw.headerText, mainX + 12, drawY + 2, panelTitleCol);
                        }
                        headerIdx++;
                    } else {
                        Button btn = rw.button;
                        btn.setY(drawY);
                        boolean visible = (drawY + btn.getHeight() > innerTop && drawY < innerBottom);
                        btn.visible = visible;
                        if (visible) {
                            btn.render(g, mx, my, pt);
                        }
                    }
                }

                g.disableScissor();

                // Draw scrollbar if content exceeds viewport
                if (totalSkillsHeight > viewportHeight) {
                    int trackX = mainX + MAIN_W - 8;
                    int trackY = innerTop;
                    
                    // Draw track
                    g.fill(trackX, trackY, trackX + 4, trackY + viewportHeight, 0xFF1E1E1E);
                    
                    // Draw thumb
                    int thumbHeight = Math.max(10, (int) ((double) viewportHeight * viewportHeight / totalSkillsHeight));
                    int maxScroll = totalSkillsHeight - viewportHeight;
                    int thumbY = trackY + (int) ((double) (viewportHeight - thumbHeight) * scrollAmount / maxScroll);
                    
                    g.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xFF8B8B8B);
                }
            }
            case STEP_ABILITIES -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.abilities_dist").getString(), cx);
                renderAbilityTable(g, mx, my);
            }
            case STEP_EXPERTISE -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.expertise").getString(), cx);
            }
            case STEP_SPELLS -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.spells").getString(), cx);
                String[] tooltipHolder = new String[1];
                if (creationCantripWidget != null) {
                    creationCantripWidget.render(g, mx, my, pt, tooltipHolder);
                }
                if (creationSpellWidget != null) {
                    creationSpellWidget.render(g, mx, my, pt, tooltipHolder);
                }
                if (tooltipHolder[0] != null) {
                    this.hoveredTooltip = tooltipHolder[0];
                }
            }
            case STEP_DRAGON_ANCESTRY -> {
                renderStepTitle(g, Component.translatable("gui.dndmod.creation.choose.dragon_ancestry").getString(), cx);
                java.util.List<DragonAncestry> options = new java.util.ArrayList<>();
                for (DragonAncestry a : DragonAncestry.values()) {
                    if (a != DragonAncestry.NONE) options.add(a);
                }

                int descY = mainY + 140;
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_dragon_dmg", mainX + 40, descY - 4, MAIN_W - 80, 30);
                drawCenter(g, Component.translatable("gui.dndmod.creation.damage_type").getString(), cx, descY, panelTitleCol);
                String dmgLabel = selectedDragonAncestry.getDamageType() != null
                        ? selectedDragonAncestry.getDamageType().getDisplayName()
                        : Component.translatable("gui.dndmod.hud.none").getString();
                drawCenter(g, dmgLabel, cx, descY + 12, panelHiCol);

                int cols = 2, cardW = 140, cardH = 20, gapX = 10, gapY = 3;
                int gridX = mainX + 10, gridY = mainY + 26;
                for (int i = 0; i < options.size(); i++) {
                    DragonAncestry a = options.get(i);
                    int bx = gridX + (i % cols) * (cardW + gapX);
                    int by = gridY + (i / cols) * (cardH + gapY);
                    if (mx >= bx && mx <= bx + cardW && my >= by && my <= by + cardH) {
                        String trans = a.getDamageType() != null
                                ? a.getDamageType().getDisplayName()
                                : Component.translatable("gui.dndmod.hud.none").getString();
                        this.hoveredTooltip = Component.translatable("gui.dndmod.creation.dragon_grant_tooltip", trans).getString();
                    }
                }
            }
        }
    }

    private void renderAbilityTable(GuiGraphics g, int mx, int my) {
        int tableX = mainX + 10;
        int mode = getEffectiveGenMode();
        boolean isLocked = (ClientCharacterData.worldGenMode != com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET);
        int panelTitleCol = CreationThemeRenderer.getPanelTitleColor(themeManager);
        int panelBodyCol = CreationThemeRenderer.getPanelBodyColor(themeManager);
        int panelHiCol = CreationThemeRenderer.getPanelHighlightColor(themeManager);

        if (isLocked) {
            String lockKey = (mode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE)
                    ? "gui.dndmod.creation.mode_locked_dice"
                    : "gui.dndmod.creation.mode_locked_quota";
            String lockText = Component.translatable(lockKey).getString();
            int lw = Math.min(MAIN_W - 20, font.width(lockText) + 14);
            CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_mode_lock", mainX + MAIN_W / 2 - lw / 2, mainY + 20, lw, 13);
            drawCenter(g, lockText, mainX + MAIN_W / 2, mainY + 22, panelHiCol);
        }

        if (mode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_UNSET) {
            String wait = Component.translatable("gui.dndmod.creation.waiting_host").getString();
            var lines = font.split(Component.literal(wait), MAIN_W - 28);
            CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_abilities_table", mainX + 10, mainY + 88, MAIN_W - 20, lines.size() * 11 + 14);
            int wy = mainY + 95;
            for (net.minecraft.util.FormattedCharSequence line : lines) {
                g.drawCenteredString(font, line, mainX + MAIN_W / 2, wy, panelBodyCol);
                wy += 11;
            }
            return;
        }

        if (mode == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA) {
            int tableY = mainY + 50;
            int rowH = 22;
            CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_abilities_table", mainX + 6, mainY + 35, MAIN_W - 12, 16 + AbilityType.COUNT * rowH + 2);

            int rem = getRemainingPoints();
            int remCol = rem == 0 ? panelHiCol : (rem < 0 ? COL_RED : panelTitleCol);
            String remText = Component.translatable("gui.dndmod.creation.points", rem, AbilityScores.POINTS_TO_DISTRIBUTE).getString();
            drawStringShadowed(g, remText, mainX + MAIN_W - font.width(remText) - 10, mainY + 38, remCol);

            for (int i = 0; i < AbilityType.COUNT; i++) {
                AbilityType type = AbilityType.values()[i];
                int ry = tableY + i * rowH;
                int base = baseScores[i];
                int racialBonus = selectedSubrace.getTotalBonus(type, chosenBonusTypes);
                int total = base + racialBonus;

                drawStringShadowed(g, type.getDisplayName(), tableX, ry + 4, panelBodyCol);
                drawCenter(g, String.valueOf(base), tableX + 116, ry + 4, panelTitleCol);

                if (selectedSubrace.hasPlayerChoice()) {
                    int fixed = selectedSubrace.getFixedBonus(type);
                    if (fixed > 0) {
                        drawStringShadowed(g, "+" + fixed, tableX + 152, ry + 4, panelHiCol);
                    }
                } else if (racialBonus > 0) {
                    drawStringShadowed(g, "+" + racialBonus, tableX + 152, ry + 4, panelHiCol);
                }

                String modStr = AbilityType.formatModifier(total);
                drawStringShadowed(g, total + " (" + modStr + ")", tableX + 195, ry + 4, panelBodyCol);
            }
            return;
        }

        // MODE_DICE: этап бросков (6 отдельных пачек 4к6 + кнопка «Подтвердить»)
        if (!diceRollConfirmed) {
            int gridStartX = mainX + 12;
            int gridStartY = mainY + 42;
            int cellW = 138;
            int cellH = 48;
            int gapX = 6;
            int gapY = 5;
            long nowMs = net.minecraft.Util.getMillis();
            // Проход 1: рисуем все фоновые подложки ячеек до любых 3D-кубов (без вмешательства blend-состояния)
            for (int p = 0; p < 6; p++) {
                int col = p % 2;
                int row = p / 2;
                int cx0 = gridStartX + col * (cellW + gapX);
                int cy0 = gridStartY + row * (cellH + gapY);
                CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_dice_pack_" + p, cx0, cy0, cellW, cellH);
            }
            // Проход 2: рисуем 3D-кубы 4к6 и суммы для уже брошенных пачек
            for (int p = 0; p < 6; p++) {
                if (!packRolled[p] || !ClientCharacterData.hasPendingRolledPool) continue;
                int col = p % 2;
                int row = p / 2;
                int cx0 = gridStartX + col * (cellW + gapX);
                int cy0 = gridStartY + row * (cellH + gapY);
                long elapsed = Math.max(0L, nowMs - packRollStartMs[p]);
                int cxCenter = cx0 + cellW / 2;
                int cyCenter = cy0 + 18;
                for (int k = 0; k < 4; k++) {
                    int val = ClientCharacterData.pendingRolledDiceFlat[p * 4 + k];
                    boolean dropped = (k == 3);
                    float dx = (k - 1.5f) * 23.0f;
                    float radius = dropped ? 7.6f : 8.6f;
                    boolean showDropDim = dropped && elapsed >= 1350L;
                    float dim = showDropDim ? 0.45f : 1.0f;
                    float dieAlpha = showDropDim ? 0.65f : 1.0f;
                    long dieElapsed = Math.max(0L, elapsed - k * 100L);
                    com.dndmod.dndmod.client.dice.DiceRollAnimation.Pose pose =
                            com.dndmod.dndmod.client.dice.DiceRollAnimation.computeRollPose(
                                    com.dndmod.dndmod.client.dice.DieType.D6, val, dieElapsed,
                                    com.dndmod.dndmod.client.dice.DiceRollAnimation.CREATION_SETTLE_MS,
                                    radius, 900 + p * 41 + k * 13);
                    com.dndmod.dndmod.client.dice.Dice3DRenderer.renderDie(
                            g, com.dndmod.dndmod.client.dice.DieType.D6, val,
                            cxCenter + dx + pose.offsetX(), cyCenter + pose.offsetY(),
                            radius * pose.scale(), pose.rotation(), dieAlpha, dim, 0,
                            com.dndmod.dndmod.client.dice.DiceSkin.DEFAULT_BLUE
                    );
                }
                if (elapsed >= 1350L) {
                    String sumStr = String.valueOf(ClientCharacterData.pendingRolledScores[p]);
                    drawCenter(g, sumStr, cxCenter, cy0 + 34, panelHiCol);
                }
            }
            return;
        }

        int tableY = mainY + 72;
        int rowH = 22;
        CreationThemeRenderer.renderTextPanel(g, themeManager, "panel_abilities_table", mainX + 6, mainY + 57, MAIN_W - 12, 16 + AbilityType.COUNT * rowH + 2);

        // Подсказка и тултип с разбивкой 4к6 при наведении на число сверху
        drawCenter(g, Component.translatable("gui.dndmod.creation.dice_hint").getString(), mainX + MAIN_W / 2, mainY + 60, panelTitleCol);
        int poolY = mainY + 42;
        int pillW = 34;
        int pillGap = 4;
        for (int p = 0; p < 6; p++) {
            int px = mainX + 10 + p * (pillW + pillGap);
            if (mx >= px && mx <= px + pillW && my >= poolY && my <= poolY + 16) {
                lastInspectedPoolIdx = p;
                int a = ClientCharacterData.pendingRolledDiceFlat[p * 4];
                int b = ClientCharacterData.pendingRolledDiceFlat[p * 4 + 1];
                int c = ClientCharacterData.pendingRolledDiceFlat[p * 4 + 2];
                int dropped = ClientCharacterData.pendingRolledDiceFlat[p * 4 + 3];
                int sum = ClientCharacterData.pendingRolledScores[p];
                this.hoveredTooltip = Component.translatable("gui.dndmod.creation.dice_breakdown", a, b, c, dropped, sum).getString();
            }
        }
        if (selectedPoolIdx >= 0 && selectedPoolIdx < 6) {
            lastInspectedPoolIdx = selectedPoolIdx;
        }
        if (lastInspectedPoolIdx >= 0 && lastInspectedPoolIdx < 6) {
            // Спокойные строго перпендикулярные покачивающиеся 3D-кубы 4к6 для выбранного/наведённого значения характеристик
            long nowMs = net.minecraft.Util.getMillis();
            int baseX = mainX + MAIN_W - 60;
            int baseY = tableY + AbilityType.COUNT * rowH + 14;
            for (int k = 0; k < 4; k++) {
                int val = ClientCharacterData.pendingRolledDiceFlat[lastInspectedPoolIdx * 4 + k];
                boolean dropped = (k == 3);
                float radius = dropped ? 5.6f : 6.6f;
                float dim = dropped ? 0.45f : 1.0f;
                float dieAlpha = dropped ? 0.65f : 1.0f;
                com.dndmod.dndmod.client.dice.DiceRollAnimation.Pose pose =
                        com.dndmod.dndmod.client.dice.DiceRollAnimation.computeIdlePose(
                                com.dndmod.dndmod.client.dice.DieType.D6, val, nowMs, radius, 1200 + lastInspectedPoolIdx * 17 + k * 7);
                com.dndmod.dndmod.client.dice.Dice3DRenderer.renderDie(
                        g, com.dndmod.dndmod.client.dice.DieType.D6, val,
                        baseX + k * 15.0f, baseY + pose.offsetY(),
                        radius, pose.rotation(), dieAlpha, dim, 0,
                        com.dndmod.dndmod.client.dice.DiceSkin.DEFAULT_BLUE
                );
            }
        }

        for (int i = 0; i < AbilityType.COUNT; i++) {
            AbilityType type = AbilityType.values()[i];
            int ry = tableY + i * rowH;
            int assignedP = assignedPoolIdx[i];
            int racialBonus = selectedSubrace.getTotalBonus(type, chosenBonusTypes);

            drawStringShadowed(g, type.getDisplayName(), tableX, ry + 4, panelBodyCol);

            if (selectedSubrace.hasPlayerChoice()) {
                int fixed = selectedSubrace.getFixedBonus(type);
                if (fixed > 0) {
                    drawStringShadowed(g, "+" + fixed, tableX + 152, ry + 4, panelHiCol);
                }
            } else if (racialBonus > 0) {
                drawStringShadowed(g, "+" + racialBonus, tableX + 152, ry + 4, panelHiCol);
            }

            if (assignedP >= 0) {
                int base = ClientCharacterData.pendingRolledScores[assignedP];
                int total = base + racialBonus;
                String modStr = AbilityType.formatModifier(total);
                drawStringShadowed(g, total + " (" + modStr + ")", tableX + 195, ry + 4, panelBodyCol);
            } else {
                drawStringShadowed(g, "—", tableX + 195, ry + 4, panelTitleCol);
            }
        }
    }

    // =====================================================================
    // ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ
    // =====================================================================

    private void renderRaceDetailsBottom(GuiGraphics g, CharacterSubrace sub, int cx, int startY, int mx, int my) {
        int panelTitleCol = CreationThemeRenderer.getPanelTitleColor(themeManager);
        int panelBodyCol = CreationThemeRenderer.getPanelBodyColor(themeManager);
        int panelHiCol = CreationThemeRenderer.getPanelHighlightColor(themeManager);

        String bonus = sub.getBonusDescription(true);
        if (!bonus.isEmpty()) {
            drawCenter(g, Component.translatable("gui.dndmod.creation.abilities_prefix", bonus).getString(), cx, startY, panelTitleCol);
            startY += 12;
        }
        
        drawCenter(g, Component.translatable("gui.dndmod.creation.features").getString(), cx, startY, panelTitleCol);
        startY += 12;
        
        List<String> features = getDisplayedRacialFeatures(sub);
        for (String feat : features) {
            String localizedName = getLocalizedRacialFeatureName(feat);
            String text = "• " + localizedName;
            
            int textW = font.width(text);
            int tx = cx - textW / 2;
            int ty = startY;
            boolean hovered = (mx >= tx && mx <= tx + textW && my >= ty && my <= ty + 9);
            int color = hovered ? panelHiCol : panelBodyCol;
            
            drawCenter(g, text, cx, startY, color);
            
            if (hovered) {
                String desc = TooltipHelper.getDescription(feat);
                if (desc != null) {
                    this.hoveredTooltip = desc;
                }
            }
            startY += 12;
        }
    }

    private void drawStringShadowed(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(font, text, x, y, color, false);
    }

    private void drawStringShadowed(GuiGraphics g, net.minecraft.util.FormattedCharSequence text, int x, int y, int color) {
        g.drawString(font, text, x, y, color, false);
    }

    private void drawTransitionLine(GuiGraphics g, int y_boundary) {
        int y1 = Math.max(totalY, y_boundary - 6);
        int y2 = Math.min(totalY + TOTAL_H, y_boundary + 6);
        g.fill(totalX, y1, totalX + TOTAL_W, y2, 0x1A888888);

        int y3 = Math.max(totalY, y_boundary - 3);
        int y4 = Math.min(totalY + TOTAL_H, y_boundary + 3);
        g.fill(totalX, y3, totalX + TOTAL_W, y4, 0x33AAAAAA);

        int y5 = Math.max(totalY, y_boundary - 1);
        int y6 = Math.min(totalY + TOTAL_H, y_boundary + 1);
        g.fill(totalX, y5, totalX + TOTAL_W, y6, 0x77DDDDDD);
    }

    /** Рисует текст по центру БЕЗ тени */
    private void drawCenter(GuiGraphics g, String text, int cx, int y, int color) {
        drawStringShadowed(g, text, cx - font.width(text) / 2, y, color);
    }

    /** Рисует текст с переносом, по центру, без тени */
    private void renderWrapped(GuiGraphics g, String text, int cx, int y, int maxW, int color) {
        var lines = font.split(Component.literal(text), maxW);
        int ly = y;
        for (var line : lines) {
            drawStringShadowed(g, line, cx - font.width(line) / 2, ly, color);
            ly += 10;
        }
    }

    /** Индекс элемента в массиве */
    private int indexOf(Object[] arr, Object target) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == target) return i;
        return -1;
    }

    private int blendColor(int colorStart, int colorEnd, float progress) {
        int rS = (colorStart >> 16) & 0xFF;
        int gS = (colorStart >> 8) & 0xFF;
        int bS = colorStart & 0xFF;
        int aS = (colorStart >> 24) & 0xFF;
        if (aS == 0) aS = 0xFF;

        int rE = (colorEnd >> 16) & 0xFF;
        int gE = (colorEnd >> 8) & 0xFF;
        int bE = colorEnd & 0xFF;
        int aE = (colorEnd >> 24) & 0xFF;
        if (aE == 0) aE = 0xFF;

        int r = rS + (int)((rE - rS) * progress);
        int g = gS + (int)((gE - gS) * progress);
        int b = bS + (int)((bE - bS) * progress);
        int a = aS + (int)((aE - aS) * progress);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static String getLocalizedRacialFeatureName(String featRu) {
        String rid = switch (featRu) {
            case "Тёмное зрение" -> "darkvision";
            case "Обострённые чувства" -> "keen_senses";
            case "Общение с маленькими зверями" -> "speak_with_small_beasts";
            case "Природная иллюзия (будет скоро)" -> "natural_illusionist";
            case "Гномья хитрость" -> "gnome_cunning";
            case "Ремесленник", "Ремесленник (будет скоро)" -> "tinker";
            case "Владение инструментами (Кузнец)" -> "dwarven_tool_proficiency";
            case "Дварфийская устойчивость" -> "dwarven_resilience";
            case "Владение доспехами дварфов" -> "dwarven_armor_training";
            case "Дварфская выносливость (+1 к макс. ХП за уровень)" -> "dwarven_toughness";
            case "Оружие дыхания" -> "dragon_breath";
            case "Сопротивление стихии" -> "elemental_resistance";
            case "Непоколебимая стойкость" -> "relentless_endurance";
            case "Яростные атаки" -> "savage_attacks";
            case "Угрожающий вид" -> "menacing";
            case "Везучий" -> "lucky";
            case "Храбрый" -> "brave";
            case "Проворство полуросликов" -> "halfling_nimbleness";
            case "Устойчивость коренастых" -> "stout_resilience";
            case "Естественная скрытность" -> "naturally_stealthy";
            case "Наследие фей" -> "fey_ancestry";
            case "Универсальность навыков" -> "skill_versatility";
            case "Инфернальное наследие" -> "infernal_legacy";
            case "Адское сопротивление" -> "hellish_resistance";
            case "Фокус" -> "cantrip";
            case "Эльфийское оружие" -> "elf_weapon_training";
            case "Превосходное тёмное зрение" -> "superior_darkvision";
            case "Чувствительность к солнцу" -> "sunlight_sensitivity";
            case "Магия дроу" -> "drow_magic";
            case "Владение оружием дроу" -> "drow_weapon_training";
            case "Быстроногий (+17% скорости)" -> "fleet_of_foot";
            case "Маскировка в дикой природе" -> "mask_of_the_wild";
            case "Дополнительных особенностей нет" -> "no_additional_features";
            default -> null;
        };
        if (rid != null) {
            return net.minecraft.network.chat.Component.translatable("racial_feature.dndmod." + rid).getString();
        }
        return featRu;
    }

    private float easeInOutCubic(float x) {
        return x < 0.5f ? 4.0f * x * x * x : 1.0f - (float) Math.pow(-2.0f * x + 2.0f, 3.0f) / 2.0f;
    }
}
