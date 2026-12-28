package com.dndmod.dndmod.client.gui.creation;

import com.dndmod.dndmod.character.CharacterClass;
import net.minecraft.resources.ResourceLocation;

/**
 * Визуальные темы интерфейса создания персонажа для каждого класса.
 * Хранят ссылки на пиксель-арт текстуры кнопок (64×32), подложек текста (64×64),
 * детальных 5px рамок (400×270) и цвета текста (включая цвет активной/выбранной кнопки).
 */
public enum ClassUiTheme {
    NEUTRAL(
            "neutral",
            FrameStyle.VANILLA_STONE,
            ButtonStyle.CLASSIC,
            0xFF555555, 0xFFA8A8A8, 0xFFFFFFFF,
            0xFF6E6E74, 0xFF85858D, 0xFF47474C,
            0xFFA6A6AE, 0xFF3E3E44, 0xFF28282C, 0xFFC8C8D0,
            0xB81E1E22, 0xFF7A7A82, 0xFFB8B8C2, 0xFFE6E6F0,
            0xFFE8E8EC, 0xFFFFFFFF, 0xFFA0A0A8, 0xFFFFE36E,
            0xFFFFE36E, 0xFFE8E8EC, 0xFF7EE070
    ),
    WARRIOR(
            "warrior",
            FrameStyle.STEEL_RIVETS,
            ButtonStyle.SHIELD_PLATE,
            0xFF45505C, 0xFFA4B0BC, 0xFFDCE6F0,
            0xFF5A6774, 0xFF708090, 0xFF3D454D,
            0xFFB8C7D6, 0xFF343E48, 0xFF222A32, 0xFFDCE6F0,
            0xCC1C2229, 0xFF8B99A8, 0xFFDCE6F0, 0xFFE8F4FF,
            0xFFE6EEF5, 0xFFFFFFFF, 0xFF8E9BA8, 0xFFFFE36E,
            0xFFFFE36E, 0xFFC8D6E4, 0xFFFFD07A
    ),
    BARBARIAN(
            "barbarian",
            FrameStyle.CHIPPED_IRON,
            ButtonStyle.CHIPPED_IRON,
            0xFF241E1C, 0xFF524743, 0xFF8F3828,
            0xFF4C413D, 0xFF635048, 0xFF302A28,
            0xFF7A6A64, 0xFF261F1D, 0xFF1A1412, 0xFF993B2A,
            0xD4201816, 0xFF614C46, 0xFF993B2A, 0xFFFF986B,
            0xFFEAD6CE, 0xFFFFDFD0, 0xFF8A7A74, 0xFFFF9A42,
            0xFFFF9A42, 0xFFE6CFC5, 0xFFFF7A52
    ),
    PALADIN(
            "paladin",
            FrameStyle.GILDED_CRUSADER,
            ButtonStyle.GILDED_CRUSADER,
            0xFF7A632A, 0xFFE0C068, 0xFFB4C6D8,
            0xFF2E4366, 0xFF3D5885, 0xFF253042,
            0xFFDFC476, 0xFF1C2940, 0xFF141E2E, 0xFFF0D47E,
            0xCE172133, 0xFFC8A955, 0xFFF2DC94, 0xFFFFF0A8,
            0xFFECF2FA, 0xFFFFFFFF, 0xFF8896AA, 0xFFFFE880,
            0xFFFFE880, 0xFFDCE6F4, 0xFF8FE8C0
    ),
    CLERIC(
            "cleric",
            FrameStyle.TEMPLE_STONE,
            ButtonStyle.TEMPLE_STONE,
            0xFF7D6630, 0xFFD8BC70, 0xFFEBE2CC,
            0xFF665A48, 0xFF7E7059, 0xFF423C33,
            0xFFE6D9BA, 0xFF3B3328, 0xFF28221A, 0xFFE0BE63,
            0xD0241E17, 0xFFC8AA5C, 0xFFF2DF9E, 0xFFFFE9A6,
            0xFFF4ECDA, 0xFFFFFFFF, 0xFFA29682, 0xFFFFE070,
            0xFFFFE070, 0xFFEAE2CE, 0xFFFFD970
    ),
    ROGUE(
            "rogue",
            FrameStyle.STITCHED_LEATHER,
            ButtonStyle.STITCHED_LEATHER,
            0xFF1D1F25, 0xFF4E5260, 0xFF9EA6B8,
            0xFF2F323B, 0xFF424652, 0xFF22242A,
            0xFF696E80, 0xFF1B1D22, 0xFF111216, 0xFFB8C0D0,
            0xD615161B, 0xFF565B6B, 0xFFA6AFC2, 0xFFCFD8EA,
            0xFFD6DCE6, 0xFFFFFFFF, 0xFF747886, 0xFF82F2FF,
            0xFF82F2FF, 0xFFC0C7D6, 0xFF88D8C8
    ),
    RANGER(
            "ranger",
            FrameStyle.WOODLAND_TIMBER,
            ButtonStyle.WOODLAND_TIMBER,
            0xFF3B2C1D, 0xFF6E5034, 0xFF689452,
            0xFF3F5734, 0xFF506E41, 0xFF2E3B28,
            0xFF84A868, 0xFF283620, 0xFF1C2617, 0xFFB88450,
            0xD0192317, 0xFF6E8A58, 0xFFC4925A, 0xFFB8F092,
            0xFFE4F0DA, 0xFFFFFFFF, 0xFF7B8E72, 0xFF98F77E,
            0xFF98F77E, 0xFFC8DCC0, 0xFF9CF07A
    ),
    DRUID(
            "druid",
            FrameStyle.MOSSY_BARK,
            ButtonStyle.MOSSY_BARK,
            0xFF2E2216, 0xFF63482E, 0xFF5FA348,
            0xFF4A3826, 0xFF5E4832, 0xFF30261C,
            0xFF7EA65E, 0xFF291E14, 0xFF1B140D, 0xFF6BB852,
            0xD01E1911, 0xFF6E8F4E, 0xFF8CC462, 0xFF9BF070,
            0xFFEAEAD6, 0xFFFFFFFF, 0xFF8A806E, 0xFF9EFA78,
            0xFF9EFA78, 0xFFDFD8C2, 0xFF8AE670
    ),
    WIZARD(
            "wizard",
            FrameStyle.ARCANE_TOME,
            ButtonStyle.ARCANE_TOME,
            0xFF213461, 0xFF476EC2, 0xFFE0BF62,
            0xFF253C6E, 0xFF335294, 0xFF1E2942,
            0xFF7AA4F0, 0xFF182647, 0xFF101930, 0xFFE0BF62,
            0xD4131C34, 0xFF557CD0, 0xFFE6C66A, 0xFF8CD0FF,
            0xFFE2ECFC, 0xFFFFF6D6, 0xFF7286AA, 0xFFFFDE6E,
            0xFFFFDE6E, 0xFFD0E0FA, 0xFF7ED8FF
    ),
    SORCERER(
            "sorcerer",
            FrameStyle.RUNIC_OBSIDIAN,
            ButtonStyle.RUNIC_OBSIDIAN,
            0xFF2A1430, 0xFF6A2B70, 0xFFDC5490,
            0xFF47204A, 0xFF612B66, 0xFF2D1930,
            0xFFCC6498, 0xFF261029, 0xFF180A1A, 0xFFF2B85E,
            0xD41D1124, 0xFF9B3E78, 0xFFF078AE, 0xFFFF88B8,
            0xFFF2E0EE, 0xFFFFF4DC, 0xFF8C7290, 0xFFFFA6D6,
            0xFFFFA6D6, 0xFFE8D0E6, 0xFFFFC86B
    ),
    WARLOCK(
            "warlock",
            FrameStyle.ELDRITCH_PACT,
            ButtonStyle.ELDRITCH_PACT,
            0xFF1B1226, 0xFF6B35AB, 0xFF45D9A8,
            0xFF2D1E40, 0xFF402B5C, 0xFF1F162B,
            0xFF9C66E0, 0xFF191024, 0xFF100A18, 0xFF45D9A8,
            0xD8150E1F, 0xFF7940BD, 0xFF45D9A8, 0xFF72FFD0,
            0xFFE4DCF6, 0xFFC2FFEE, 0xFF75668C, 0xFF66FFD2,
            0xFF66FFD2, 0xFFD6C8EE, 0xFF4BF0BA
    ),
    BARD(
            "bard",
            FrameStyle.VELVET_FILIGREE,
            ButtonStyle.VELVET_FILIGREE,
            0xFF4F131E, 0xFFA62A40, 0xFFE6BE60,
            0xFF731E2E, 0xFF91263A, 0xFF451922,
            0xFFC95A6E, 0xFF401019, 0xFF290A10, 0xFFE8C266,
            0xD2261018, 0xFFD4AE55, 0xFFF2D47E, 0xFFFFE28A,
            0xFFF8E8E0, 0xFFFFFFFF, 0xFFA27C84, 0xFFFFE278,
            0xFFFFE278, 0xFFF2D8DC, 0xFFFFC068
    );

    public enum FrameStyle {
        VANILLA_STONE,
        STEEL_RIVETS,
        CHIPPED_IRON,
        GILDED_CRUSADER,
        TEMPLE_STONE,
        STITCHED_LEATHER,
        WOODLAND_TIMBER,
        MOSSY_BARK,
        ARCANE_TOME,
        RUNIC_OBSIDIAN,
        ELDRITCH_PACT,
        VELVET_FILIGREE
    }

    public enum ButtonStyle {
        CLASSIC,
        SHIELD_PLATE,
        CHIPPED_IRON,
        GILDED_CRUSADER,
        TEMPLE_STONE,
        STITCHED_LEATHER,
        WOODLAND_TIMBER,
        MOSSY_BARK,
        ARCANE_TOME,
        RUNIC_OBSIDIAN,
        ELDRITCH_PACT,
        VELVET_FILIGREE
    }

    public final String id;
    public final ResourceLocation btnTexture;
    public final ResourceLocation panelTexture;
    public final ResourceLocation frameTexture;
    public final FrameStyle frameStyle;
    public final ButtonStyle buttonStyle;
    public final int frameOuter;
    public final int frameInner;
    public final int frameAccent;
    public final int btnFill;
    public final int btnFillHover;
    public final int btnFillDisabled;
    public final int btnTopHighlight;
    public final int btnBottomShade;
    public final int btnBorder;
    public final int btnDetail;
    public final int panelBg;
    public final int panelBorder;
    public final int panelCorner;
    public final int glintColor;
    public final int textNormal;
    public final int textHover;
    public final int textDisabled;
    public final int textSelected;
    public final int panelTitleColor;
    public final int panelBodyColor;
    public final int panelHighlightColor;

    ClassUiTheme(String id, FrameStyle frameStyle, ButtonStyle buttonStyle,
                 int frameOuter, int frameInner, int frameAccent,
                 int btnFill, int btnFillHover, int btnFillDisabled,
                 int btnTopHighlight, int btnBottomShade, int btnBorder, int btnDetail,
                 int panelBg, int panelBorder, int panelCorner, int glintColor,
                 int textNormal, int textHover, int textDisabled, int textSelected,
                 int panelTitleColor, int panelBodyColor, int panelHighlightColor) {
        this.id = id;
        this.btnTexture = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/btn_" + id + ".png");
        this.panelTexture = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/panel_" + id + ".png");
        this.frameTexture = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/frame_" + id + ".png");
        this.frameStyle = frameStyle;
        this.buttonStyle = buttonStyle;
        this.frameOuter = frameOuter;
        this.frameInner = frameInner;
        this.frameAccent = frameAccent;
        this.btnFill = btnFill;
        this.btnFillHover = btnFillHover;
        this.btnFillDisabled = btnFillDisabled;
        this.btnTopHighlight = btnTopHighlight;
        this.btnBottomShade = btnBottomShade;
        this.btnBorder = btnBorder;
        this.btnDetail = btnDetail;
        this.panelBg = panelBg;
        this.panelBorder = panelBorder;
        this.panelCorner = panelCorner;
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
