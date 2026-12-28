package com.dndmod.dndmod.client.gui.creation;

import com.dndmod.dndmod.character.CharacterSubrace;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Реестр крупных пиксель-арт декораций для всех 14 подрас на основе PNG спрайт-листов
 * (textures/gui/creation/decor_&lt;subrace&gt;.png, размер 112×68, 4 кадра по 28px).
 *
 * Для каждой подрасы:
 * - ряды 0..2 (y=0, 12, 24, высота 12px): 3 обычных увеличенных декора;
 * - ряды 3..4 (y=36, 52, высота 16px): 2 обязательных уникальных (фирменных) декора,
 *   появляющихся на вкладке в единичном экземпляре.
 *
 * Во всех 4 кадрах объект остаётся полностью видимым (никакого пропадания при нажатии).
 */
public final class RaceUiDecorType {

    public static final int SHEET_W = 112;
    public static final int SHEET_H = 68;
    public static final int CELL_W = 28;
    public static final int REG_H = 12;
    public static final int SIG_H = 16;
    public static final int FRAME_COUNT = 4;

    public enum Anchor {
        TOP_LEFT,
        TOP_CENTER,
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
        public final ResourceLocation sheetTexture;
        public final int rowY;
        public final int cellW;
        public final int cellH;
        public final int frameCount;
        public final Anchor anchor;
        public final int offsetX;
        public final int offsetY;
        public final int visualOffsetX; // центр реального силуэта для частиц
        public final int visualOffsetY;
        public final boolean signature;
        public final int animDurationMs;
        public final ParticleProfile particleProfile;
        public final int[] particleColors;
        public final int particleCount;

        public DecorSprite(String id, String sheetId, int row, Anchor anchor,
                           int offsetX, int offsetY, int lpad, int rpad, int tpad, int bpad,
                           boolean signature, int animDurationMs,
                           ParticleProfile particleProfile, int[] particleColors, int particleCount) {
            this.id = id;
            this.sheetTexture = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/decor_" + sheetId + ".png");
            this.rowY = switch (row) {
                case 0 -> 0;
                case 1 -> 12;
                case 2 -> 24;
                case 3 -> 36;
                default -> 52;
            };
            this.cellW = CELL_W;
            this.cellH = (row >= 3) ? SIG_H : REG_H;
            this.frameCount = FRAME_COUNT;
            this.anchor = anchor;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.visualOffsetX = (lpad + (CELL_W - rpad)) / 2;
            this.visualOffsetY = (tpad + (this.cellH - bpad)) / 2;
            this.signature = signature;
            this.animDurationMs = animDurationMs;
            this.particleProfile = particleProfile;
            this.particleColors = particleColors;
            this.particleCount = particleCount;
        }

        public int getAnchorX(int x, int w) {
            return switch (anchor) {
                case TOP_LEFT, BOTTOM_LEFT -> x + offsetX;
                case TOP_CENTER -> x + (w - cellW) / 2 + offsetX;
                case TOP_RIGHT, BOTTOM_RIGHT -> x + w - cellW + offsetX;
            };
        }

        public int getAnchorY(int y, int h) {
            return switch (anchor) {
                case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> y + offsetY;
                case BOTTOM_LEFT, BOTTOM_RIGHT -> y + h - cellH + offsetY;
            };
        }

        public int getParticleCenterX(int x, int w) {
            return getAnchorX(x, w) + visualOffsetX;
        }

        public int getParticleCenterY(int y, int h) {
            return getAnchorY(y, h) + visualOffsetY;
        }
    }

    private static DecorSprite reg(String id, String sheet, int row, Anchor anchor,
                                   int ox, int oy, int l, int r, int t, int b,
                                   int durMs, ParticleProfile pp, int[] colors, int count) {
        return new DecorSprite(id, sheet, row, anchor, ox, oy, l, r, t, b, false, durMs, pp, colors, count);
    }

    private static DecorSprite sig(String id, String sheet, int row, Anchor anchor,
                                   int ox, int oy, int l, int r, int t, int b,
                                   int durMs, ParticleProfile pp, int[] colors, int count) {
        return new DecorSprite(id, sheet, row, anchor, ox, oy, l, r, t, b, true, durMs, pp, colors, count);
    }

    // Обычные (3 шт.) и уникальные фирменные (2 шт.) декорации для всех 14 подрас.
    // offsetY рассчитывается по точным замерам прозрачных отступов (bpad/tpad), чтобы каждый
    // верхний спрайт плотно лежал на кромке кнопки без "парения" в воздухе.

    private static final List<DecorSprite> HUMAN_REG = List.of(
            reg("hu_flour_mound", "human", 0, Anchor.TOP_LEFT, -1, -7, 1, 12, 2, 2, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFFFBF6EA, 0xFFE6D8BC}, 7),
            reg("hu_wheat", "human", 1, Anchor.TOP_RIGHT, 8, -8, 6, 10, 0, 1, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFFEAB844, 0xFFFAE084}, 6),
            reg("hu_flour_sack", "human", 2, Anchor.BOTTOM_RIGHT, 13, 2, 2, 15, 1, 1, 400, ParticleProfile.FALL_GENTLE, new int[]{0xFFFBF6EA, 0xFFE6D8BC}, 6)
    );
    private static final List<DecorSprite> HUMAN_SIG = List.of(
            sig("hu_three_flours", "human", 3, Anchor.TOP_CENTER, 0, -12, 1, 1, 4, 2, 460, ParticleProfile.FALL_GENTLE, new int[]{0xFFFBF6EA, 0xFFE6D8BC}, 10),
            sig("hu_wheat_sheaf", "human", 4, Anchor.TOP_RIGHT, 1, -11, 2, 3, 4, 3, 440, ParticleProfile.FALL_GENTLE, new int[]{0xFFEAB844, 0xFFFAE084}, 8)
    );

    private static final List<DecorSprite> ROCK_GNOME_REG = List.of(
            reg("rg_cluster", "rock_gnome", 0, Anchor.TOP_RIGHT, 9, -8, 3, 11, 1, 1, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF2D8FF, 0xFFC472FF}, 7),
            reg("rg_shards", "rock_gnome", 1, Anchor.TOP_LEFT, -2, -8, 2, 14, 2, 1, 420, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF2D8FF, 0xFF8E3BD1}, 6),
            reg("rg_gear", "rock_gnome", 2, Anchor.BOTTOM_RIGHT, 10, 3, 2, 11, 1, 0, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF2BD6B, 0xFFC472FF}, 6)
    );
    private static final List<DecorSprite> ROCK_GNOME_SIG = List.of(
            sig("rg_geode", "rock_gnome", 3, Anchor.TOP_RIGHT, 1, -12, 2, 2, 1, 1, 460, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF2D8FF, 0xFFC472FF, 0xFF8E3BD1}, 9),
            sig("rg_twin_gears", "rock_gnome", 4, Anchor.TOP_LEFT, -2, -11, 2, 4, 2, 1, 460, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF2BD6B, 0xFFF2D8FF}, 8)
    );

    private static final List<DecorSprite> HALF_ORC_REG = List.of(
            reg("ho_flag_r", "half_orc", 0, Anchor.TOP_RIGHT, 10, -9, 2, 12, 0, 0, 460, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFBD332B, 0xFFE86050}, 4),
            reg("ho_flag_l", "half_orc", 1, Anchor.TOP_LEFT, -1, -9, 2, 12, 0, 0, 460, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFBD332B, 0xFFE86050}, 4),
            reg("ho_spike", "half_orc", 2, Anchor.TOP_RIGHT, 11, -8, 3, 13, 1, 2, 420, ParticleProfile.NONE, new int[]{}, 0)
    );
    private static final List<DecorSprite> HALF_ORC_SIG = List.of(
            sig("ho_war_flag", "half_orc", 3, Anchor.TOP_RIGHT, 2, -12, 2, 3, 1, 0, 480, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFBD332B, 0xFFE86050}, 5),
            sig("ho_spike_banner", "half_orc", 4, Anchor.TOP_LEFT, -1, -10, 2, 2, 1, 1, 460, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFBD332B, 0xFFC4CCD6}, 4)
    );

    private static final List<DecorSprite> FOREST_GNOME_REG = List.of(
            reg("fg_shroom", "forest_gnome", 0, Anchor.TOP_LEFT, -1, -9, 1, 13, 1, 0, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFEB75, 0xFF8ED668}, 6),
            reg("fg_moss", "forest_gnome", 1, Anchor.TOP_RIGHT, 11, -8, 1, 13, 1, 1, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFEB75, 0xFFFAF0DC}, 6),
            reg("fg_fern", "forest_gnome", 2, Anchor.BOTTOM_RIGHT, 11, 2, 2, 12, 5, 1, 400, ParticleProfile.FALL_GENTLE, new int[]{0xFF8ED668, 0xFF5AA342}, 5)
    );
    private static final List<DecorSprite> FOREST_GNOME_SIG = List.of(
            sig("fg_shroom_family", "forest_gnome", 3, Anchor.TOP_CENTER, 0, -13, 1, 1, 1, 0, 460, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFEB75, 0xFF8ED668}, 8),
            sig("fg_lantern_branch", "forest_gnome", 4, Anchor.TOP_RIGHT, 4, -9, 1, 6, 2, 2, 460, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFEB75, 0xFFD99E42}, 7)
    );

    private static final List<DecorSprite> DRAGONBORN_REG = List.of(
            reg("db_lava", "dragonborn", 0, Anchor.BOTTOM_RIGHT, 10, 2, 1, 11, 3, 1, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFAD38, 0xFFE84E22}, 7),
            reg("db_scale", "dragonborn", 1, Anchor.TOP_LEFT, -2, -7, 2, 13, 1, 2, 400, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF2C46E, 0xFFCC8E40}, 6),
            reg("db_embers", "dragonborn", 2, Anchor.TOP_RIGHT, 11, -8, 2, 13, 2, 1, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFAD38, 0xFFE84E22}, 6)
    );
    private static final List<DecorSprite> DRAGONBORN_SIG = List.of(
            sig("db_basalt_ridge", "dragonborn", 3, Anchor.TOP_CENTER, 0, -12, 1, 1, 6, 1, 460, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFAD38, 0xFFE84E22}, 9),
            sig("db_crest", "dragonborn", 4, Anchor.TOP_LEFT, -3, -10, 4, 5, 1, 2, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF2C46E, 0xFFFFAD38}, 8)
    );

    private static final List<DecorSprite> MOUNTAIN_DWARF_REG = List.of(
            reg("md_snow", "mountain_dwarf", 0, Anchor.TOP_LEFT, -1, -7, 1, 11, 2, 2, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFFF4F9FF, 0xFFC4DCF0}, 7),
            reg("md_icicles", "mountain_dwarf", 1, Anchor.TOP_RIGHT, 10, -2, 1, 12, 1, 1, 400, ParticleProfile.FALL_GENTLE, new int[]{0xFFF4F9FF, 0xFF8FE6FF}, 6),
            reg("md_rune", "mountain_dwarf", 2, Anchor.TOP_RIGHT, 12, -8, 2, 14, 1, 1, 420, ParticleProfile.SPARKLE_BURST, new int[]{0xFF8FE6FF, 0xFFF4F9FF}, 5)
    );
    private static final List<DecorSprite> MOUNTAIN_DWARF_SIG = List.of(
            sig("md_snowdrift", "mountain_dwarf", 3, Anchor.TOP_CENTER, 0, -8, 1, 1, 3, 0, 460, ParticleProfile.FALL_GENTLE, new int[]{0xFFF4F9FF, 0xFFC4DCF0}, 9),
            sig("md_rune_slab", "mountain_dwarf", 4, Anchor.TOP_LEFT, -2, -12, 3, 3, 2, 1, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFF8FE6FF, 0xFFF4F9FF}, 7)
    );

    private static final List<DecorSprite> HILL_DWARF_REG = List.of(
            reg("hd_copper", "hill_dwarf", 0, Anchor.TOP_LEFT, -1, -6, 1, 13, 2, 2, 400, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFFE070, 0xFF5CA88C}, 5),
            reg("hd_barley", "hill_dwarf", 1, Anchor.TOP_RIGHT, 11, -7, 2, 13, 3, 3, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFFE8BE54, 0xFFFFE070}, 6),
            reg("hd_barrel", "hill_dwarf", 2, Anchor.BOTTOM_RIGHT, 12, 2, 3, 14, 1, 1, 400, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE070, 0xFFCC7C3E}, 5)
    );
    private static final List<DecorSprite> HILL_DWARF_SIG = List.of(
            sig("hd_eave_lantern", "hill_dwarf", 3, Anchor.TOP_CENTER, 0, -8, 1, 1, 3, 1, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE070, 0xFFF0B468}, 7),
            sig("hd_hops_garland", "hill_dwarf", 4, Anchor.TOP_RIGHT, 1, -11, 2, 2, 4, 3, 440, ParticleProfile.FALL_GENTLE, new int[]{0xFFE8BE54, 0xFF7FB04C}, 7)
    );

    private static final List<DecorSprite> STOUT_HALFLING_REG = List.of(
            reg("sh_flowers", "stout_halfling", 0, Anchor.TOP_LEFT, -2, -8, 2, 12, 2, 1, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFFE84C4C, 0xFFFFDF5A, 0xFF5AA8E8}, 6),
            reg("sh_clover", "stout_halfling", 1, Anchor.TOP_RIGHT, 13, -9, 3, 15, 2, 0, 400, ParticleProfile.FALL_GENTLE, new int[]{0xFF8CDE68, 0xFF58A83E}, 5),
            reg("sh_chimney", "stout_halfling", 2, Anchor.TOP_RIGHT, 12, -9, 3, 14, 1, 0, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFF4F0E8, 0xFFDAD4C8}, 5)
    );
    private static final List<DecorSprite> STOUT_HALFLING_SIG = List.of(
            sig("sh_flowerbox", "stout_halfling", 3, Anchor.TOP_CENTER, 0, -12, 2, 2, 4, 1, 460, ParticleProfile.FALL_GENTLE, new int[]{0xFFE84C4C, 0xFFFFDF5A, 0xFF5AA8E8}, 8),
            sig("sh_apple_basket", "stout_halfling", 4, Anchor.TOP_LEFT, -3, -12, 4, 6, 4, 1, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFE84C4C, 0xFFFFDF5A}, 6)
    );

    private static final List<DecorSprite> LIGHTFOOT_HALFLING_REG = List.of(
            reg("lh_feather", "lightfoot_halfling", 0, Anchor.TOP_RIGHT, 12, -8, 2, 14, 1, 1, 440, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFFAF4E6, 0xFFC8A268}, 5),
            reg("lh_lantern", "lightfoot_halfling", 1, Anchor.TOP_LEFT, -2, -3, 3, 15, 1, 1, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFDE66, 0xFFFAF4E6}, 5),
            reg("lh_clover", "lightfoot_halfling", 2, Anchor.BOTTOM_RIGHT, 13, 2, 2, 15, 3, 2, 400, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFF62B84A, 0xFFFFDE66}, 5)
    );
    private static final List<DecorSprite> LIGHTFOOT_HALFLING_SIG = List.of(
            sig("lh_wheel_lantern", "lightfoot_halfling", 3, Anchor.TOP_LEFT, -2, -13, 3, 4, 3, 0, 460, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFDE66, 0xFFC8A268}, 7),
            sig("lh_feather_pair", "lightfoot_halfling", 4, Anchor.TOP_CENTER, 0, -9, 2, 4, 4, 4, 440, ParticleProfile.DRIFT_DIAGONAL, new int[]{0xFFFAF4E6, 0xFFC8A268}, 7)
    );

    private static final List<DecorSprite> HALF_ELF_REG = List.of(
            reg("he_ivy", "half_elf", 0, Anchor.TOP_LEFT, -1, -3, 1, 12, 2, 0, 440, ParticleProfile.FALL_GENTLE, new int[]{0xFF6EB882, 0xFFDBE8F5}, 6),
            reg("he_silver_leaf", "half_elf", 1, Anchor.TOP_RIGHT, 12, -8, 3, 14, 1, 1, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFFDBE8F5, 0xFF8EC0E8}, 6),
            reg("he_star", "half_elf", 2, Anchor.BOTTOM_RIGHT, 12, 2, 3, 14, 1, 0, 420, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFFDF8E, 0xFFDBE8F5}, 6)
    );
    private static final List<DecorSprite> HALF_ELF_SIG = List.of(
            sig("he_ivy_branch", "half_elf", 3, Anchor.TOP_CENTER, 0, -9, 1, 1, 3, 4, 460, ParticleProfile.FALL_GENTLE, new int[]{0xFF6EB882, 0xFFDBE8F5}, 8),
            sig("he_crescent", "half_elf", 4, Anchor.TOP_RIGHT, 5, -12, 5, 6, 2, 1, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFDBE8F5, 0xFFFFDF8E}, 7)
    );

    private static final List<DecorSprite> HIGH_ELF_REG = List.of(
            reg("hi_star", "high_elf", 0, Anchor.TOP_RIGHT, 11, -9, 2, 13, 1, 0, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFF0C858, 0xFF6ED0F5}, 7),
            reg("hi_scroll", "high_elf", 1, Anchor.TOP_LEFT, -1, -7, 1, 12, 2, 2, 420, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFFFFFF, 0xFFF0C858}, 5),
            reg("hi_crystal", "high_elf", 2, Anchor.BOTTOM_RIGHT, 13, 2, 4, 15, 2, 1, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFF6ED0F5, 0xFFFFFFFF}, 6)
    );
    private static final List<DecorSprite> HIGH_ELF_SIG = List.of(
            sig("hi_crown", "high_elf", 3, Anchor.TOP_CENTER, 0, -10, 2, 2, 3, 3, 460, ParticleProfile.RISE_GENTLE, new int[]{0xFFF0C858, 0xFFFFFFFF}, 8),
            sig("hi_arch", "high_elf", 4, Anchor.TOP_RIGHT, 1, -12, 2, 2, 3, 1, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFF6ED0F5, 0xFFF0C858}, 7)
    );

    private static final List<DecorSprite> WOOD_ELF_REG = List.of(
            reg("we_vine", "wood_elf", 0, Anchor.TOP_LEFT, -1, -2, 1, 13, 1, 0, 440, ParticleProfile.FALL_GENTLE, new int[]{0xFF96E878, 0xFF4CA848}, 6),
            reg("we_leaves", "wood_elf", 1, Anchor.TOP_RIGHT, 10, -7, 2, 12, 2, 2, 420, ParticleProfile.FALL_GENTLE, new int[]{0xFF96E878, 0xFF4CA848}, 6),
            reg("we_moss", "wood_elf", 2, Anchor.BOTTOM_RIGHT, 10, 2, 1, 12, 4, 1, 400, ParticleProfile.RISE_GENTLE, new int[]{0xFF96E878, 0xFFFFE070}, 5)
    );
    private static final List<DecorSprite> WOOD_ELF_SIG = List.of(
            sig("we_garland", "wood_elf", 3, Anchor.TOP_CENTER, 0, -8, 1, 0, 3, 5, 460, ParticleProfile.FALL_GENTLE, new int[]{0xFF96E878, 0xFF4CA848}, 8),
            sig("we_acorn_branch", "wood_elf", 4, Anchor.TOP_LEFT, -2, -10, 2, 3, 3, 2, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE070, 0xFF96E878}, 7)
    );

    private static final List<DecorSprite> TIEFLING_REG = List.of(
            reg("tf_horn", "tiefling", 0, Anchor.TOP_LEFT, -2, -8, 3, 14, 1, 1, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFFF6B3A, 0xFFCC2828}, 6),
            reg("tf_crack", "tiefling", 1, Anchor.BOTTOM_RIGHT, 10, 2, 1, 12, 3, 1, 420, ParticleProfile.RISE_GENTLE, new int[]{0xFFFFD064, 0xFFFF6B3A}, 7),
            reg("tf_rune", "tiefling", 2, Anchor.TOP_RIGHT, 13, -8, 4, 15, 1, 1, 420, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFF6B3A, 0xFFFFD064}, 6)
    );
    private static final List<DecorSprite> TIEFLING_SIG = List.of(
            sig("tf_horn_pair", "tiefling", 3, Anchor.TOP_CENTER, 0, -11, 1, 2, 3, 2, 460, ParticleProfile.RISE_GENTLE, new int[]{0xFFFF6B3A, 0xFFFFD064}, 9),
            sig("tf_infernal_seal", "tiefling", 4, Anchor.TOP_RIGHT, 4, -12, 6, 5, 2, 1, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFFF6B3A, 0xFFCC2828}, 8)
    );

    private static final List<DecorSprite> DROW_REG = List.of(
            reg("dr_shroom", "drow", 0, Anchor.TOP_LEFT, -3, -8, 4, 13, 2, 1, 460, ParticleProfile.RISE_GENTLE, new int[]{0xFF42E6D0, 0xFFB468FF}, 7),
            reg("dr_web", "drow", 1, Anchor.TOP_RIGHT, 10, -2, 2, 12, 1, 0, 440, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF0E6FF, 0xFFB468FF}, 5),
            reg("dr_crystal", "drow", 2, Anchor.BOTTOM_RIGHT, 13, 2, 4, 15, 2, 1, 440, ParticleProfile.RISE_GENTLE, new int[]{0xFFB468FF, 0xFF42E6D0}, 6)
    );
    private static final List<DecorSprite> DROW_SIG = List.of(
            sig("dr_shroom_cluster", "drow", 3, Anchor.TOP_LEFT, -1, -13, 1, 1, 3, 0, 480, ParticleProfile.RISE_GENTLE, new int[]{0xFF42E6D0, 0xFFB468FF}, 9),
            sig("dr_web_crystal", "drow", 4, Anchor.TOP_RIGHT, 0, -11, 2, 1, 2, 1, 460, ParticleProfile.SPARKLE_BURST, new int[]{0xFFF0E6FF, 0xFF42E6D0}, 7)
    );

    private RaceUiDecorType() {
    }

    public static List<DecorSprite> forSubraceRegular(CharacterSubrace subrace) {
        if (subrace == null) return List.of();
        return switch (subrace) {
            case HUMAN_DEFAULT -> HUMAN_REG;
            case ROCK_GNOME -> ROCK_GNOME_REG;
            case HALF_ORC_DEFAULT -> HALF_ORC_REG;
            case FOREST_GNOME -> FOREST_GNOME_REG;
            case DRAGONBORN_DEFAULT -> DRAGONBORN_REG;
            case MOUNTAIN_DWARF -> MOUNTAIN_DWARF_REG;
            case HILL_DWARF -> HILL_DWARF_REG;
            case STOUT_HALFLING -> STOUT_HALFLING_REG;
            case LIGHTFOOT_HALFLING -> LIGHTFOOT_HALFLING_REG;
            case HALF_ELF_DEFAULT -> HALF_ELF_REG;
            case HIGH_ELF -> HIGH_ELF_REG;
            case WOOD_ELF -> WOOD_ELF_REG;
            case TIEFLING_DEFAULT -> TIEFLING_REG;
            case DROW -> DROW_REG;
        };
    }

    public static List<DecorSprite> forSubraceSignature(CharacterSubrace subrace) {
        if (subrace == null) return List.of();
        return switch (subrace) {
            case HUMAN_DEFAULT -> HUMAN_SIG;
            case ROCK_GNOME -> ROCK_GNOME_SIG;
            case HALF_ORC_DEFAULT -> HALF_ORC_SIG;
            case FOREST_GNOME -> FOREST_GNOME_SIG;
            case DRAGONBORN_DEFAULT -> DRAGONBORN_SIG;
            case MOUNTAIN_DWARF -> MOUNTAIN_DWARF_SIG;
            case HILL_DWARF -> HILL_DWARF_SIG;
            case STOUT_HALFLING -> STOUT_HALFLING_SIG;
            case LIGHTFOOT_HALFLING -> LIGHTFOOT_HALFLING_SIG;
            case HALF_ELF_DEFAULT -> HALF_ELF_SIG;
            case HIGH_ELF -> HIGH_ELF_SIG;
            case WOOD_ELF -> WOOD_ELF_SIG;
            case TIEFLING_DEFAULT -> TIEFLING_SIG;
            case DROW -> DROW_SIG;
        };
    }
}
