package com.dndmod.dndmod.client.gui.creation;

import com.dndmod.dndmod.character.CharacterSubrace;

import java.util.List;
import java.util.Map;

/**
 * Компактные пиксель-арт декорации для всех 14 подрас (по 3 варианта на подрасу).
 * Каждый спрайт содержит строго 3 или 4 кадра анимации (кадр 0 — покой, 1..3 — клик-анимация).
 */
public final class RaceUiDecorType {

    public enum Anchor {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_RIGHT,
        BOTTOM_LEFT
    }

    public enum ParticleProfile {
        NONE,
        FALL_GENTLE,
        RISE_GENTLE,
        SPARKLE_BURST,
        DRIFT_DIAGONAL
    }

    public static final class DecorSprite {
        public final String id;
        public final Anchor anchor;
        public final int offsetX;
        public final int offsetY;
        public final int[][][] frames; // [frame][y][x] ARGB (0 = transparent)
        public final int width;
        public final int height;
        public final int animDurationMs;
        public final ParticleProfile particleProfile;
        public final int[] particleColors;
        public final int particleCount;

        public DecorSprite(String id, Anchor anchor, int offsetX, int offsetY,
                           String[][] rawFrames, Map<Character, Integer> palette,
                           int animDurationMs, ParticleProfile particleProfile,
                           int[] particleColors, int particleCount) {
            this.id = id;
            this.anchor = anchor;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.animDurationMs = animDurationMs;
            this.particleProfile = particleProfile;
            this.particleColors = particleColors;
            this.particleCount = particleCount;

            int h = rawFrames[0].length;
            int w = rawFrames[0][0].length();
            this.width = w;
            this.height = h;
            this.frames = new int[rawFrames.length][h][w];
            for (int f = 0; f < rawFrames.length; f++) {
                for (int y = 0; y < h; y++) {
                    String row = rawFrames[f][y];
                    for (int x = 0; x < w; x++) {
                        char ch = row.charAt(x);
                        this.frames[f][y][x] = (ch == '.') ? 0 : palette.getOrDefault(ch, 0);
                    }
                }
            }
        }

        public int getAnchorX(int x, int w) {
            return switch (anchor) {
                case TOP_LEFT, BOTTOM_LEFT -> x + offsetX;
                case TOP_RIGHT, BOTTOM_RIGHT -> x + w - width + offsetX;
            };
        }

        public int getAnchorY(int y, int h) {
            return switch (anchor) {
                case TOP_LEFT, TOP_RIGHT -> y + offsetY;
                case BOTTOM_LEFT, BOTTOM_RIGHT -> y + h - height + offsetY;
            };
        }
    }

    // =====================================================================
    // ЧЕЛОВЕК — мука и зёрна с мельницы (падают частицами, сама горка остаётся)
    // =====================================================================
    private static final Map<Character, Integer> PAL_FLOUR = Map.of(
            'W', 0xFFF9F4E8, 'C', 0xFFE8DCC2, 'S', 0xFFC7B89A, 'G', 0xFFE6B84C, 'B', 0xFFB8862E
    );
    private static final List<DecorSprite> HUMAN_DECORS = List.of(
            new DecorSprite("flour_pile", Anchor.TOP_LEFT, -1, -2, new String[][]{
                    {"..WW...", ".WWWW..", "WWCWCW.", "SCWCCCS", "......."},
                    {"..WW...", ".WWCW..", "WWCWCW.", "SCWCCCS", "..C..W."},
                    {"..WW...", ".WWWW..", "WWCWCW.", "SCWCCCS", ".W..C.."}
            }, PAL_FLOUR, 380, ParticleProfile.FALL_GENTLE, new int[]{0xFFF9F4E8, 0xFFE8DCC2}, 6),
            new DecorSprite("wheat_grains", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {"...GG.", "..GBG.", ".G.BG.", "G..B..", "......"},
                    {"...GG.", "..GBGG", ".G.B..", "G..B.G", "......"},
                    {"...GG.", "..GBG.", ".G.BG.", "G..BG.", "..G..."}
            }, PAL_FLOUR, 400, ParticleProfile.FALL_GENTLE, new int[]{0xFFE6B84C, 0xFFF2D47E}, 5),
            new DecorSprite("flour_dusting", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..WW..", ".WCCW.", "SWWWCS", "......"},
                    {".W.WW.", "WCCCCW", "SWWWCS", "..W..."},
                    {"..WW..", ".WCCW.", "SWWWCS", ".C..W."}
            }, PAL_FLOUR, 360, ParticleProfile.FALL_GENTLE, new int[]{0xFFF9F4E8, 0xFFE2D4B8}, 5)
    );

    // =====================================================================
    // СКАЛЬНЫЙ / ГЛУБИННЫЙ ГНОМ — аметисты и шестерёнка
    // =====================================================================
    private static final Map<Character, Integer> PAL_AMETHYST = Map.of(
            'L', 0xFFF0D4FF, 'P', 0xFFB86AF0, 'D', 0xFF6B2A9E, 'K', 0xFF3E185C,
            'C', 0xFFC98A42, 'B', 0xFF8A5624
    );
    private static final List<DecorSprite> ROCK_GNOME_DECORS = List.of(
            new DecorSprite("amethyst_cluster", Anchor.TOP_RIGHT, 2, -2, new String[][]{
                    {"...P...", "..LPL..", ".P.PP.P", "PPLPDPP", "KDDKDDK"},
                    {"...L...", "..LLL..", ".L.PP.P", "PPLPDPP", "KDDKDDK"},
                    {"...P...", "..LPL..", ".P.PL.L", "PPLPPLL", "KDDKDDK"},
                    {"...P...", "..LPL..", ".L.PP.P", "PPDPDPP", "KDDKDDK"}
            }, PAL_AMETHYST, 420, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF0D4FF, 0xFFC070FF}, 6),
            new DecorSprite("amethyst_shard", Anchor.TOP_LEFT, -2, -2, new String[][]{
                    {".L..", "LP.P", "PDPD", "KDK."},
                    {".L..", "LL.P", "PLPD", "KDK."},
                    {".P..", "LP.L", "PDPP", "KDK."},
                    {".L..", "LP.P", "PLPD", "KDK."}
            }, PAL_AMETHYST, 380, ParticleProfile.SPARKLE_BURST, new int[]{0xFFE6B8FF, 0xFF9C4BE0}, 5),
            new DecorSprite("gnome_gear_crystal", Anchor.BOTTOM_RIGHT, 2, 1, new String[][]{
                    {".C.C..P", "CCBCCLP", "C.C.CPK", ".C.C.K."},
                    {"C...C.L", ".CBCCLP", "CC.CCPK", "C...CK."},
                    {".C.C..P", "CCBCCPP", "C.C.CLK", ".C.C.K."},
                    {"C...C.P", ".CBCCLP", "CC.CCPK", "C...CK."}
            }, PAL_AMETHYST, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF0D4FF, 0xFFE6AC58}, 5)
    );

    // =====================================================================
    // ПОЛУОРК — рваные багровые флаги (4 кадра развевания при клике)
    // =====================================================================
    private static final Map<Character, Integer> PAL_ORC = Map.of(
            'R', 0xFFB8322A, 'D', 0xFF7D1E19, 'H', 0xFFE0584A, 'W', 0xFF6B5038,
            'I', 0xFF8C9098, 'K', 0xFF2B2220
    );
    private static final List<DecorSprite> HALF_ORC_DECORS = List.of(
            new DecorSprite("orc_flag_right", Anchor.TOP_RIGHT, 2, -4, new String[][]{
                    {"W.RR...", "WHRRR..", "WDRRRD.", "W.R.D..", "W......", "K......"},
                    {"W..RRR.", "WHRRRR.", "WDR.RD.", "W..R...", "W......", "K......"},
                    {"W.RRRR.", "WDRRRR.", "WHR..R.", "W..D...", "W......", "K......"},
                    {"W.RR...", "WHRRD..", "WDRRR..", "W.R.R..", "W......", "K......"}
            }, PAL_ORC, 440, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFB8322A, 0xFF8A7A70}, 4),
            new DecorSprite("orc_flag_left", Anchor.TOP_LEFT, -2, -4, new String[][]{
                    {"...RR.W", "..HRRRW", ".DRRRDW", "..D.R.W", "......W", "......K"},
                    {".RRR..W", "HRRRRDW", ".DR.R.W", "...R..W", "......W", "......K"},
                    {".RRRR.W", ".RRHRDW", "R..R..W", "...D..W", "......W", "......K"},
                    {"...RR.W", "..DRRHW", "..RRRDW", "..R.R.W", "......W", "......K"}
            }, PAL_ORC, 440, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFB8322A, 0xFFD96452}, 4),
            new DecorSprite("orc_ribbon", Anchor.TOP_RIGHT, 1, -3, new String[][]{
                    {"I.RR..", "IRDRR.", ".K.R..", ".K...."},
                    {"I..RR.", "IRHRRR", ".K..R.", ".K...."},
                    {"I.RRR.", "IDRR..", ".K.D..", ".K...."},
                    {"I.RR..", "IRDRR.", ".K.D..", ".K...."}
            }, PAL_ORC, 400, ParticleProfile.NONE, new int[]{}, 0)
    );

    // =====================================================================
    // ЛЕСНОЙ ГНОМ — грибочки, светлячки, папоротник
    // =====================================================================
    private static final Map<Character, Integer> PAL_FGNOME = Map.of(
            'R', 0xFFC94238, 'W', 0xFFF7EBD6, 'S', 0xFFC4B08C, 'G', 0xFF5FA348,
            'D', 0xFF366328, 'Y', 0xFFFFE678
    );
    private static final List<DecorSprite> FOREST_GNOME_DECORS = List.of(
            new DecorSprite("fg_mushroom", Anchor.TOP_LEFT, -1, -2, new String[][]{
                    {".RWR..", "RRWRR.", ".RS...", ".SS...", "DGGD.."},
                    {".RWR..", "RRWRRY", ".RS...", ".SS...", "DGGD.."},
                    {".RWR.Y", "RRWRR.", ".RS...", ".SS...", "DGGD.."},
                    {".RWR..", "RRWRR.", ".RS..Y", ".SS...", "DGGD.."}
            }, PAL_FGNOME, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE678, 0xFF9EE682}, 5),
            new DecorSprite("fg_moss_firefly", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {"...Y..", ".GGD..", "DGGGD.", "......"},
                    {"..Y...", ".GGD.Y", "DGGGD.", "......"},
                    {"....Y.", ".GGD..", "DGGGD.", "......"},
                    {".Y....", ".GGD..", "DGGGD.", "......"}
            }, PAL_FGNOME, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE678, 0xFFFFF8C2}, 5),
            new DecorSprite("fg_fern", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..G.G", ".G.G.", "DDGG.", "...D."},
                    {".G.G.", "G.G..", "DDGG.", "...D."},
                    {"...GG", ".GG..", "DDGG.", "...D."},
                    {"..G.G", ".G.G.", "DDGG.", "...D."}
            }, PAL_FGNOME, 380, ParticleProfile.FALL_GENTLE, new int[]{0xFF72C956, 0xFF5FA348}, 4)
    );

    // =====================================================================
    // ДРАКОНОРОЖДЁННЫЙ — лавовая трещина, бронзовая чешуя, пепел
    // =====================================================================
    private static final Map<Character, Integer> PAL_DRAGON = Map.of(
            'L', 0xFFFFA834, 'F', 0xFFE65424, 'K', 0xFF2B2220, 'B', 0xFFC48A42,
            'D', 0xFF7A4E22, 'A', 0xFF78706C
    );
    private static final List<DecorSprite> DRAGONBORN_DECORS = List.of(
            new DecorSprite("db_lava_crack", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..K.K.", ".KFLK.", "KFLK..", "..K..."},
                    {"..K.L.", ".KLFL.", "KFLK..", "..K..."},
                    {"..L.K.", ".KFLK.", "KLFL..", "..K..."},
                    {"..K.K.", ".KLFL.", "KFFK..", "..K..."}
            }, PAL_DRAGON, 400, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFA834, 0xFFE65424}, 6),
            new DecorSprite("db_scale", Anchor.TOP_LEFT, -1, -2, new String[][]{
                    {".BBB.", "BDBDB", ".DDD.", "..D.."},
                    {".BLB.", "BDBDB", ".DDD.", "..D.."},
                    {".BBB.", "BDBLB", ".DDD.", "..D.."},
                    {".BBB.", "BLBDB", ".DDD.", "..D.."}
            }, PAL_DRAGON, 380, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFFD06E, 0xFFC48A42}, 5),
            new DecorSprite("db_ash", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {".A.F..", "AAKAA.", ".KKK.."},
                    {".F.L..", "AAKAA.", ".KKK.."},
                    {"..L.A.", "AAKAA.", ".KKK.."},
                    {".A.A..", "AAKFA.", ".KKK.."}
            }, PAL_DRAGON, 380, ParticleProfile.RISE_GENTLE, new int[]{0xFFFF9234, 0xFF9A8E88}, 5)
    );

    // =====================================================================
    // ГОРНЫЙ ДВАРФ — снег, сосульки, руна
    // =====================================================================
    // БАГФИКС: В кадрах 2 и 3 спрайта md_rune использовался символ 'L', отсутствовавший в PAL_MDWARF,
    // из-за чего блик руны становился прозрачным. Добавлен цвет яркого ледяного блика 'L'.
    private static final Map<Character, Integer> PAL_MDWARF = Map.of(
            'W', 0xFFF2F7FC, 'C', 0xFFC4D8EB, 'I', 0xFF7EB4E0, 'S', 0xFF6B7785,
            'R', 0xFF9AE0FF, 'L', 0xFFFFFFFF
    );
    private static final List<DecorSprite> MOUNTAIN_DWARF_DECORS = List.of(
            new DecorSprite("md_snow_cap", Anchor.TOP_LEFT, -1, -2, new String[][]{
                    {".WWWWW.", "WWCWWCW", "C.C..C."},
                    {".WWWWW.", "WWCWWCW", ".W.C..C"},
                    {".WWWWW.", "WWCWWCW", "C..W.C."}
            }, PAL_MDWARF, 380, ParticleProfile.FALL_GENTLE, new int[]{0xFFF2F7FC, 0xFFC4D8EB}, 6),
            new DecorSprite("md_icicles", Anchor.BOTTOM_LEFT, 1, 2, new String[][]{
                    {"CWCCWC", ".I..C.", ".I..I.", "....I."},
                    {"CWCCWC", ".C..I.", ".I..C.", "....I."},
                    {"CWCCWC", ".I..C.", ".W..I.", "....W."}
            }, PAL_MDWARF, 360, ParticleProfile.FALL_GENTLE, new int[]{0xFFE8F4FF, 0xFF9AE0FF}, 5),
            new DecorSprite("md_rune", Anchor.TOP_RIGHT, 1, -1, new String[][]{
                    {".SS.", "SRRS", "S.RS", ".SS."},
                    {".SS.", "SLLS", "S.RS", ".SS."},
                    {".SS.", "SRRS", "S.LS", ".SS."}
            }, PAL_MDWARF, 380, ParticleProfile.SPARKLE_BURST, new int[]{0xFF9AE0FF, 0xFFF2F7FC}, 4)
    );

    // =====================================================================
    // ХОЛМОВОЙ ДВАРФ — медь, хмель/ячмень, искра очага
    // =====================================================================
    private static final Map<Character, Integer> PAL_HDWARF = Map.of(
            'C', 0xFFC47A42, 'O', 0xFF5CA388, 'G', 0xFFE6BE5A, 'H', 0xFF8FB052, 'Y', 0xFFFFD86E
    );
    private static final List<DecorSprite> HILL_DWARF_DECORS = List.of(
            new DecorSprite("hd_copper_trim", Anchor.TOP_LEFT, -1, -1, new String[][]{
                    {"OCCCO", "C.O.C", "O...O"},
                    {"OCCCO", "C.Y.C", "O...O"},
                    {"OYYCO", "C.O.C", "O...O"}
            }, PAL_HDWARF, 360, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFFD86E, 0xFF72C9A8}, 4),
            new DecorSprite("hd_barley", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {"..GG.", ".HG..", "GH...", "H...."},
                    {"...GG", ".HG..", "GH...", "H...."},
                    {"..GG.", ".GH..", "HG...", "H...."}
            }, PAL_HDWARF, 380, ParticleProfile.FALL_GENTLE, new int[]{0xFFE6BE5A, 0xFFFFE28C}, 5),
            new DecorSprite("hd_hearth_spark", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..Y..", ".GCG.", "..C.."},
                    {".YGY.", ".GCG.", "..C.."},
                    {"..G..", "YCGY.", "..C.."}
            }, PAL_HDWARF, 360, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFD86E, 0xFFC47A42}, 5)
    );

    // =====================================================================
    // КОРЕНАСТЫЙ ПОЛУРОСЛИК — цветы, клевер, дымок очага
    // =====================================================================
    private static final Map<Character, Integer> PAL_SHALF = Map.of(
            'R', 0xFFE65454, 'Y', 0xFFFFDE5A, 'G', 0xFF5FA842, 'D', 0xFF3A7028,
            'W', 0xFFEFECE6, 'S', 0xFFC4C0B8
    );
    private static final List<DecorSprite> STOUT_HALFLING_DECORS = List.of(
            new DecorSprite("sh_flowers", Anchor.TOP_LEFT, -1, -2, new String[][]{
                    {".R.Y.", "RGRGY", ".DG..", "..D.."},
                    {"..RY.", "RGRGY", ".DG..", "..D.."},
                    {".R..Y", "RGRG.", ".DG..", "..D.."}
            }, PAL_SHALF, 380, ParticleProfile.FALL_GENTLE, new int[]{0xFFE65454, 0xFFFFDE5A}, 5),
            new DecorSprite("sh_clover", Anchor.TOP_RIGHT, 1, -1, new String[][]{
                    {".G.G.", "GGGGG", "..D..", ".D..."},
                    {"G...G", "GGGGG", "..D..", ".D..."},
                    {".G.G.", "GDGGD", "..D..", ".D..."}
            }, PAL_SHALF, 360, ParticleProfile.FALL_GENTLE, new int[]{0xFF7AD058, 0xFF5FA842}, 4),
            new DecorSprite("sh_smoke", Anchor.TOP_RIGHT, 0, -4, new String[][]{
                    {"..W..", ".S.W.", "..W.."},
                    {".W...", "..SW.", ".W..."},
                    {"...W.", ".WS..", "..W.."}
            }, PAL_SHALF, 400, ParticleProfile.RISE_GENTLE, new int[]{0xFFEFECE6, 0xFFC4C0B8}, 4)
    );

    // =====================================================================
    // ЛЕГКОНОГИЙ ПОЛУРОСЛИК — перо путника, клевер, фонарик
    // =====================================================================
    private static final Map<Character, Integer> PAL_LHALF = Map.of(
            'W', 0xFFF7F2E6, 'T', 0xFFC8A670, 'G', 0xFF68B84E, 'D', 0xFF3E782C,
            'Y', 0xFFFFDE6E, 'I', 0xFF544A42
    );
    private static final List<DecorSprite> LIGHTFOOT_HALFLING_DECORS = List.of(
            new DecorSprite("lh_feather", Anchor.TOP_RIGHT, 2, -3, new String[][]{
                    {"...WW", "..WTW", ".WT..", "W...."},
                    {"..WW.", ".WTW.", ".WT..", "W...."},
                    {"....W", "..WWW", ".WT..", "W...."},
                    {"...WW", "..WTW", ".WT..", "W...."}
            }, PAL_LHALF, 420, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFF7F2E6, 0xFFE6CFA0}, 4),
            new DecorSprite("lh_lantern", Anchor.TOP_LEFT, -1, -1, new String[][]{
                    {".I.", "IYI", "IWI", ".I."},
                    {".I.", "IWI", "IYI", ".I."},
                    {"I..", "IYI", "IWI", ".I."},
                    {".I.", "IWI", "IWI", ".I."}
            }, PAL_LHALF, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFDE6E, 0xFFFFF4C2}, 4),
            new DecorSprite("lh_clover", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {".G.G.", "GGGGG", "..D.."},
                    {"G.G.G", ".GGG.", "..D.."},
                    {".G.G.", "GGGGG", "..D.."},
                    {".G.G.", "GDDGG", "..D.."}
            }, PAL_LHALF, 380, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFF82D662, 0xFFE6D48A}, 4)
    );

    // =====================================================================
    // ПОЛУЭЛЬФ — плющ, серебристый лист, звёздный блик
    // =====================================================================
    private static final Map<Character, Integer> PAL_HELF = Map.of(
            'G', 0xFF427A54, 'D', 0xFF284F36, 'S', 0xFFD8E6F2, 'B', 0xFF9AC0DE, 'Y', 0xFFFFDF94
    );
    private static final List<DecorSprite> HALF_ELF_DECORS = List.of(
            new DecorSprite("he_ivy", Anchor.TOP_LEFT, -1, -1, new String[][]{
                    {"GGDGG", ".G.D.", "..G..", "..D.."},
                    {"GGDGG", ".G.G.", "...G.", "..D.."},
                    {"GGDGG", "G..D.", "..G..", ".D..."},
                    {"GGDGG", ".G.D.", "..G..", "..D.."}
            }, PAL_HELF, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFF5EA876, 0xFFD8E6F2}, 5),
            new DecorSprite("he_silver_leaf", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {"..SS.", ".SBSS", ".BS..", "B...."},
                    {"...SS", ".SBSS", ".BS..", "B...."},
                    {".SS..", "SBS..", ".BS..", "B...."},
                    {"..SS.", ".SBSS", ".BS..", "B...."}
            }, PAL_HELF, 400, ParticleProfile.FALL_GENTLE, new int[]{0xFFD8E6F2, 0xFF9AC0DE}, 5),
            new DecorSprite("he_star_glint", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..Y..", ".YSY.", "..Y.."},
                    {"..S..", ".SYS.", "..S.."},
                    {"..Y..", "YSSSY", "..Y.."},
                    {"..Y..", ".YSY.", "..Y.."}
            }, PAL_HELF, 380, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFFDF94, 0xFFD8E6F2}, 5)
    );

    // =====================================================================
    // ВЫСШИЙ ЭЛЬФ — золотая звезда, мраморный завиток, хрусталь
    // =====================================================================
    private static final Map<Character, Integer> PAL_HIELF = Map.of(
            'G', 0xFFF0C85E, 'W', 0xFFFFFFFF, 'A', 0xFF7AD2F5, 'M', 0xFFDCE4EE
    );
    private static final List<DecorSprite> HIGH_ELF_DECORS = List.of(
            new DecorSprite("hi_star", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {"..G..", ".GWG.", "GWWWG", ".GWG.", "..G.."},
                    {"..W..", ".GWG.", "WWGWW", ".GWG.", "..W.."},
                    {"..G..", ".AAA.", "GAWAG", ".AAA.", "..G.."},
                    {"..G..", ".GWG.", "GWWWG", ".GWG.", "..G.."}
            }, PAL_HIELF, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFF0C85E, 0xFF7AD2F5}, 6),
            new DecorSprite("hi_scroll", Anchor.TOP_LEFT, -1, -1, new String[][]{
                    {"GGMMM", "G.M.W", "M...."},
                    {"WWMMM", "G.G.W", "M...."},
                    {"GGMMM", "G.A.W", "M...."},
                    {"GGMMM", "G.M.W", "M...."}
            }, PAL_HIELF, 380, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFFFFFF, 0xFFF0C85E}, 4),
            new DecorSprite("hi_crystal", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..A..", ".AWA.", "AWWWA", ".AAA."},
                    {"..W..", ".AWA.", "AAAAW", ".AAA."},
                    {"..A..", ".WWA.", "AWWWA", ".AWA."},
                    {"..A..", ".AWA.", "AWWWA", ".AAA."}
            }, PAL_HIELF, 400, ParticleProfile.RISE_GENTLE, new int[]{0xFF7AD2F5, 0xFFFFFFFF}, 5)
    );

    // =====================================================================
    // ЛЕСНОЙ ЭЛЬФ — лиана, изумрудные листья, мох
    // =====================================================================
    private static final Map<Character, Integer> PAL_WELF = Map.of(
            'G', 0xFF56B056, 'L', 0xFF9EE682, 'D', 0xFF2E6B32, 'B', 0xFF6B5038
    );
    private static final List<DecorSprite> WOOD_ELF_DECORS = List.of(
            new DecorSprite("we_vine", Anchor.TOP_LEFT, -1, -1, new String[][]{
                    {"DGG..", ".LD..", ".G...", ".D...", ".L..."},
                    {"DGG..", ".LD..", "..G..", ".D...", "..L.."},
                    {"DGG..", ".LD..", "G....", ".D...", "L...."},
                    {"DGG..", ".LD..", ".G...", ".D...", ".L..."}
            }, PAL_WELF, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFF9EE682, 0xFF56B056}, 5),
            new DecorSprite("we_leaves", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {".LL..", "LGG.G", ".D.GD", "..B.."},
                    {"..LL.", "LGG.G", ".D.GD", "..B.."},
                    {".L.L.", "GG.GG", ".D.D.", "..B.."},
                    {".LL..", "LGG.G", ".D.GD", "..B.."}
            }, PAL_WELF, 400, ParticleProfile.FALL_GENTLE, new int[]{0xFF9EE682, 0xFF56B056}, 6),
            new DecorSprite("we_moss", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {".L.G.", "GGLGG", "DDGDD"},
                    {"L..G.", "GGLLG", "DDGDD"},
                    {".G.L.", "GLGGG", "DDGDD"},
                    {".L.G.", "GGLGG", "DDGDD"}
            }, PAL_WELF, 380, ParticleProfile.RISE_GENTLE, new int[]{0xFF9EE682, 0xFFD9F7A8}, 4)
    );

    // =====================================================================
    // ТИФЛИНГ — базальтовый рог, алая трещина, инфернальная руна
    // =====================================================================
    private static final Map<Character, Integer> PAL_TIEFLING = Map.of(
            'K', 0xFF21181A, 'D', 0xFF423034, 'R', 0xFFCC2828, 'F', 0xFFFF6B3D, 'Y', 0xFFFFC85E
    );
    private static final List<DecorSprite> TIEFLING_DECORS = List.of(
            new DecorSprite("tf_horn", Anchor.TOP_LEFT, -1, -3, new String[][]{
                    {"K....", "KD...", ".DK..", ".DDK.", "..R.."},
                    {"K....", "KD...", ".DR..", ".DDK.", "..F.."},
                    {"K....", "KD...", ".DK..", ".DRK.", "..Y.."},
                    {"K....", "KD...", ".DK..", ".DDK.", "..R.."}
            }, PAL_TIEFLING, 400, ParticleProfile.RISE_GENTLE, new int[]{0xFFFF6B3D, 0xFFCC2828}, 5),
            new DecorSprite("tf_crack", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..R.K.", ".KFRK.", "KRRK.."},
                    {"..F.K.", ".KYFK.", "KRFK.."},
                    {"..R.F.", ".KFRK.", "KFYK.."},
                    {"..R.K.", ".KFRK.", "KRRK.."}
            }, PAL_TIEFLING, 380, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFC85E, 0xFFFF4224}, 6),
            new DecorSprite("tf_rune", Anchor.TOP_RIGHT, 1, -2, new String[][]{
                    {".R.", "RKR", ".R.", "R.R"},
                    {".F.", "FKF", ".F.", "R.R"},
                    {".Y.", "RFR", ".Y.", "F.F"},
                    {".R.", "RKR", ".R.", "R.R"}
            }, PAL_TIEFLING, 400, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFF6B3D, 0xFFFFC85E}, 5)
    );

    // =====================================================================
    // ДРОУ — биолюминесцентный гриб, паутинка, рунный кристалл
    // =====================================================================
    private static final Map<Character, Integer> PAL_DROW = Map.of(
            'T', 0xFF45E6D0, 'P', 0xFFB068FF, 'D', 0xFF4A2875, 'W', 0xFFE6DCFF, 'S', 0xFF6B5B85
    );
    private static final List<DecorSprite> DROW_DECORS = List.of(
            new DecorSprite("dr_shroom", Anchor.TOP_LEFT, -1, -2, new String[][]{
                    {".PTP.", "TPTPT", "..D..", ".TDD."},
                    {".WTW.", "TPTPT", "..T..", ".TDD."},
                    {".PTP.", "WTPTW", "..D..", ".WDD."},
                    {".PTP.", "TPTPT", "..T..", ".TDD."}
            }, PAL_DROW, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFF45E6D0, 0xFFB068FF}, 6),
            new DecorSprite("dr_web", Anchor.TOP_RIGHT, 1, -1, new String[][]{
                    {"SSSSS", "...SS", "..S.S", ".S..S", "S...."},
                    {"SSPSS", "...SS", "..P.S", ".S..S", "P...."},
                    {"SSTSS", "...SS", "..T.S", ".S..S", "T...."},
                    {"SSSSS", "...SP", "..S.S", ".P..S", "S...."}
            }, PAL_DROW, 420, ParticleProfile.SPARKLE_BURST, new int[]{0xFFE6DCFF, 0xFFB068FF}, 4),
            new DecorSprite("dr_crystal", Anchor.BOTTOM_RIGHT, 1, 1, new String[][]{
                    {"..P..", ".PWP.", "PDTPD", ".DDD."},
                    {"..T..", ".TWT.", "PDTPD", ".DDD."},
                    {"..W..", ".PWP.", "PTWTD", ".DDD."},
                    {"..P..", ".PWP.", "PDTPD", ".DDD."}
            }, PAL_DROW, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFB068FF, 0xFF45E6D0}, 5)
    );

    private RaceUiDecorType() {
    }

    public static List<DecorSprite> forSubrace(CharacterSubrace subrace) {
        if (subrace == null) return List.of();
        return switch (subrace) {
            case HUMAN_DEFAULT -> HUMAN_DECORS;
            case ROCK_GNOME -> ROCK_GNOME_DECORS;
            case HALF_ORC_DEFAULT -> HALF_ORC_DECORS;
            case FOREST_GNOME -> FOREST_GNOME_DECORS;
            case DRAGONBORN_DEFAULT -> DRAGONBORN_DECORS;
            case MOUNTAIN_DWARF -> MOUNTAIN_DWARF_DECORS;
            case HILL_DWARF -> HILL_DWARF_DECORS;
            case STOUT_HALFLING -> STOUT_HALFLING_DECORS;
            case LIGHTFOOT_HALFLING -> LIGHTFOOT_HALFLING_DECORS;
            case HALF_ELF_DEFAULT -> HALF_ELF_DECORS;
            case HIGH_ELF -> HIGH_ELF_DECORS;
            case WOOD_ELF -> WOOD_ELF_DECORS;
            case TIEFLING_DEFAULT -> TIEFLING_DECORS;
            case DROW -> DROW_DECORS;
        };
    }
}
