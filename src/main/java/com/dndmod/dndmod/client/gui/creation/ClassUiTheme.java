package com.dndmod.dndmod.client.gui.creation;

import com.dndmod.dndmod.character.CharacterClass;
import net.minecraft.resources.ResourceLocation;

/**
 * Визуальные темы интерфейса создания персонажа для каждого класса.
 * Ссылаются на пиксель-арт текстуры предметных кнопок (140×20), родственных
 * текстовых подложек (128×96) и скруглённых асимметричных 5px рамок (416×286).
 * Выбранная кнопка помечается ярким цветом текста (textSelected), без внешней обводки.
 */
public enum ClassUiTheme {
    NEUTRAL(
            "neutral",
            0xFFE6E6F0,
            0xFFFFFFFF, 0xFFFFFFFF, 0xFFA0A0A0, 0xFFFFE066,
            0xFFFFF0C2, 0xFFEAE6DE, 0xFF8BE872
    ),
    WARRIOR(
            "warrior",
            0xFFE8F4FF,
            0xFFE8E2D8, 0xFFE8E2D8, 0xFF9E9890, 0xFFFFD86B,
            0xFFFFE6A0, 0xFFE8DEC8, 0xFF9CC8F0
    ),
    BARBARIAN(
            "barbarian",
            0xFFFF986B,
            0xFFF0DFD6, 0xFFF0DFD6, 0xFF94827A, 0xFFFF8F52,
            0xFFFFC9AD, 0xFFE8CFC2, 0xFFFF7A52
    ),
    PALADIN(
            "paladin",
            0xFFFFF0A8,
            0xFFE8EEF7, 0xFFE8EEF7, 0xFF8E9DB0, 0xFFFFE066,
            0xFFFFE899, 0xFFDCE6F5, 0xFF8FE8C0
    ),
    CLERIC(
            "cleric",
            0xFFFFE9A6,
            0xFFF2EBDC, 0xFFF2EBDC, 0xFFA69B86, 0xFFFFD966,
            0xFFFDE49C, 0xFFECE4D2, 0xFFFFB84D
    ),
    ROGUE(
            "rogue",
            0xFFCFD8EA,
            0xFFDDE2EC, 0xFFDDE2EC, 0xFF7B808E, 0xFF7CE8D8,
            0xFFDDE5F2, 0xFFC2C9D6, 0xFF82E6C8
    ),
    RANGER(
            "ranger",
            0xFFB8F092,
            0xFFE4EDDB, 0xFFE4EDDB, 0xFF86947A, 0xFFA2F072,
            0xFFD8F0B8, 0xFFCBDEC0, 0xFF9CF07A
    ),
    DRUID(
            "druid",
            0xFF9BF070,
            0xFFE8E6D6, 0xFFE8E6D6, 0xFF8E8876, 0xFF98F274,
            0xFFCEF2A4, 0xFFDFD8C4, 0xFF8AE670
    ),
    WIZARD(
            "wizard",
            0xFF8CD0FF,
            0xFFE0ECFF, 0xFFE0ECFF, 0xFF788BAE, 0xFF7CE8FF,
            0xFFF5D87E, 0xFFD0E0FA, 0xFF7ED8FF
    ),
    SORCERER(
            "sorcerer",
            0xFFFF88B8,
            0xFFF6E2EC, 0xFFF6E2EC, 0xFF967A98, 0xFFFFC466,
            0xFFFFA8CC, 0xFFEAD2E6, 0xFFFFC86B
    ),
    WARLOCK(
            "warlock",
            0xFF72FFD0,
            0xFFEBE2F5, 0xFFEBE2F5, 0xFF857494, 0xFF5CF7C8,
            0xFFCCA4FF, 0xFFDCD0EB, 0xFF4BF0BA
    ),
    BARD(
            "bard",
            0xFFFFE28A,
            0xFFFFEED9, 0xFFFFEED9, 0xFFAD868C, 0xFFFFDC66,
            0xFFFFDF8E, 0xFFF2D8DC, 0xFFFFC068
    );

    public final String id;
    public final ResourceLocation buttonTexture;
    public final ResourceLocation panelTexture;
    public final ResourceLocation frameTexture;
    public final int glintColor;
    public final int textNormal;
    public final int textHover;
    public final int textDisabled;
    public final int textSelected;
    public final int panelTitleColor;
    public final int panelBodyColor;
    public final int panelHighlightColor;

    ClassUiTheme(String id, int glintColor,
                 int textNormal, int textHover, int textDisabled, int textSelected,
                 int panelTitleColor, int panelBodyColor, int panelHighlightColor) {
        this.id = id;
        this.buttonTexture = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/btn_" + id + ".png");
        this.panelTexture = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/panel_" + id + ".png");
        this.frameTexture = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/frame_" + id + ".png");
        this.glintColor = glintColor;
        this.textNormal = textNormal;
        this.textHover = textHover;
        this.textDisabled = textDisabled;
        this.textSelected = textSelected;
        this.panelTitleColor = panelTitleColor;
        this.panelBodyColor = panelBodyColor;
        this.panelHighlightColor = panelHighlightColor;
    }

    public static ClassUiTheme forClass(CharacterClass cls) {
        if (cls == null) return NEUTRAL;
        return switch (cls) {
            case WARRIOR -> WARRIOR;
            case BARBARIAN -> BARBARIAN;
            case RANGER -> RANGER;
            case PALADIN -> PALADIN;
            case ROGUE -> ROGUE;
            case SORCERER -> SORCERER;
            case DRUID -> DRUID;
            case WARLOCK -> WARLOCK;
            case WIZARD -> WIZARD;
            case BARD -> BARD;
            case CLERIC -> CLERIC;
        };
    }
}
