package com.dndmod.dndmod.client.gui.creation;

import com.dndmod.dndmod.character.CharacterSubrace;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Дескрипторы PNG-спрайтшитов декораций для всех 14 подрас (decor_<id>.png, 192×120 RGBA).
 * Декор привязан к фоновому арту подрасы, не имеет тёмных контуров и никогда не пропадает при клике.
 * Строки 0..1 — 2 обязательные уникальные крупные фичи (в единственном экземпляре на вкладку).
 * Строки 2..5 — 4 регулярные средние/крупные фичи.
 */
public final class RaceUiDecorType {

    public static final int SHEET_W = 192;
    public static final int SHEET_H = 120;
    public static final int CELL_W = 48;
    public static final int CELL_H = 20;

    public enum Anchor {
        TOP_WRAP,
        TOP_LAY_LEFT,
        TOP_LAY_RIGHT,
        BOTTOM_HANG_LEFT,
        BOTTOM_HANG_RIGHT,
        BOTTOM_HANG_CENTER,
        BOTTOM_HANG_FULL
    }

    public enum ParticleProfile {
        NONE,
        FALL_GENTLE,
        DRIP_SLOW,
        RISE_GENTLE
    }

    public static final class DecorSprite {
        public final String id;
        public final ResourceLocation sheetTexture;
        public final int rowIndex;
        public final int frameCount;
        public final int contentX;
        public final int contentY;
        public final int contentW;
        public final int contentH;
        public final Anchor anchor;
        public final int offsetX;
        public final int offsetY;
        public final boolean signature;
        public final int animDurationMs;
        public final ParticleProfile particleProfile;
        public final int[] particleColors;
        public final int particleCount;

        public DecorSprite(String id, ResourceLocation sheetTexture, int rowIndex, int frameCount,
                           int contentX, int contentY, int contentW, int contentH,
                           Anchor anchor, int offsetX, int offsetY,
                           boolean signature, int animDurationMs,
                           ParticleProfile particleProfile, int[] particleColors, int particleCount) {
            this.id = id;
            this.sheetTexture = sheetTexture;
            this.rowIndex = rowIndex;
            this.frameCount = frameCount;
            this.contentX = contentX;
            this.contentY = contentY;
            this.contentW = contentW;
            this.contentH = contentH;
            this.anchor = anchor;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.signature = signature;
            this.animDurationMs = animDurationMs;
            this.particleProfile = particleProfile;
            this.particleColors = particleColors;
            this.particleCount = particleCount;
        }

        public int getAnchorX(int x, int w) {
            return switch (anchor) {
                case TOP_WRAP, BOTTOM_HANG_CENTER, BOTTOM_HANG_FULL -> x + (w - contentW) / 2 + offsetX;
                case TOP_LAY_LEFT, BOTTOM_HANG_LEFT -> x + 2 + offsetX;
                case TOP_LAY_RIGHT, BOTTOM_HANG_RIGHT -> x + w - contentW - 2 + offsetX;
            };
        }

        public int getAnchorY(int y, int h) {
            return switch (anchor) {
                case TOP_WRAP, TOP_LAY_LEFT, TOP_LAY_RIGHT -> y - 1 + offsetY;
                case BOTTOM_HANG_LEFT, BOTTOM_HANG_RIGHT, BOTTOM_HANG_CENTER, BOTTOM_HANG_FULL -> y + h - 2 + offsetY;
            };
        }
    }

    private static ResourceLocation sheet(String subraceFileId) {
        return ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/creation/decor_" + subraceFileId + ".png");
    }

    private static DecorSprite sp(String id, ResourceLocation tex, int row, int frames,
                                  int cx, int cy, int cw, int ch,
                                  Anchor anchor, int ox, int oy, boolean sig, int durMs,
                                  ParticleProfile profile, int[] colors, int count) {
        return new DecorSprite(id, tex, row, frames, cx, cy, cw, ch, anchor, ox, oy, sig, durMs, profile, colors, count);
    }

    private static final int[] NO_COLS = {};

    // =====================================================================
    // 1. HUMAN (мельница, мука, пшеница, шестерёнка)
    // =====================================================================
    private static final ResourceLocation TEX_HUMAN = sheet("human");
    private static final List<DecorSprite> HUMAN_DECORS = List.of(
            sp("hu_flour_piles", TEX_HUMAN, 0, 4, 0, 1, 44, 6, Anchor.TOP_WRAP, 0, -2, true, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFAF5E8, 0xFFE6D8BE}, 6),
            sp("hu_wheat", TEX_HUMAN, 1, 4, 1, 1, 32, 6, Anchor.TOP_LAY_RIGHT, 0, -2, true, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFF5D46E, 0xFFD9A638}, 5),
            sp("hu_sack_dust", TEX_HUMAN, 2, 4, 0, 0, 16, 11, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFAF5E8, 0xFFE6D8BE}, 4),
            sp("hu_flour_mound", TEX_HUMAN, 3, 4, 0, 1, 21, 5, Anchor.TOP_LAY_LEFT, 0, -1, false, 380,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFAF5E8, 0xFFC4B292}, 4),
            sp("hu_gear", TEX_HUMAN, 4, 4, 2, 0, 11, 11, Anchor.BOTTOM_HANG_RIGHT, 0, -2, false, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("hu_sheaf", TEX_HUMAN, 5, 4, 1, 0, 22, 9, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFF5D46E, 0xFFD9A638}, 4)
    );

    // =====================================================================
    // 2. ROCK GNOME (аметистовая пещера, паутина, цепь, балка) — NONE частиц!
    // =====================================================================
    private static final ResourceLocation TEX_ROCK_GNOME = sheet("rock_gnome");
    private static final List<DecorSprite> ROCK_GNOME_DECORS = List.of(
            sp("rg_amethyst_hang", TEX_ROCK_GNOME, 0, 4, 1, 0, 27, 12, Anchor.BOTTOM_HANG_RIGHT, 0, 0, true, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("rg_amethyst_seam", TEX_ROCK_GNOME, 1, 4, 1, 0, 38, 6, Anchor.TOP_WRAP, 0, -2, true, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("rg_cobweb", TEX_ROCK_GNOME, 2, 4, 0, 0, 19, 12, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("rg_chain", TEX_ROCK_GNOME, 3, 4, 2, 0, 9, 13, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("rg_shards", TEX_ROCK_GNOME, 4, 4, 0, 0, 19, 6, Anchor.TOP_LAY_LEFT, 0, -1, false, 420,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("rg_beam", TEX_ROCK_GNOME, 5, 4, 0, 0, 24, 9, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 420,
                    ParticleProfile.NONE, NO_COLS, 0)
    );

    // =====================================================================
    // 3. TIEFLING (кровавая река, кости дракона, алый пепел)
    // =====================================================================
    private static final ResourceLocation TEX_TIEFLING = sheet("tiefling");
    private static final List<DecorSprite> TIEFLING_DECORS = List.of(
            sp("tf_blood_drips", TEX_TIEFLING, 0, 4, 0, 0, 40, 13, Anchor.BOTTOM_HANG_FULL, 0, 0, true, 480,
                    ParticleProfile.DRIP_SLOW, new int[]{0xFFE84242, 0xFFA61E24}, 3),
            sp("tf_dragon_ribs", TEX_TIEFLING, 1, 4, 1, 0, 33, 6, Anchor.TOP_LAY_RIGHT, 0, -2, true, 420,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("tf_ash_left", TEX_TIEFLING, 2, 4, 0, 1, 21, 5, Anchor.TOP_LAY_LEFT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF6E4C4C, 0xFF422C2C}, 4),
            sp("tf_blood_left", TEX_TIEFLING, 3, 4, 1, 0, 16, 11, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 460,
                    ParticleProfile.DRIP_SLOW, new int[]{0xFFE84242, 0xFFA61E24}, 2),
            sp("tf_bone_shard", TEX_TIEFLING, 4, 4, 2, 0, 14, 10, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 400,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("tf_ash_top", TEX_TIEFLING, 5, 4, 1, 1, 27, 5, Anchor.TOP_WRAP, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFA61E24, 0xFF6E4C4C}, 4)
    );

    // =====================================================================
    // 4. FOREST GNOME (мох, красные грибочки, латунный фонарик, папоротник)
    // =====================================================================
    private static final ResourceLocation TEX_FOREST_GNOME = sheet("forest_gnome");
    private static final List<DecorSprite> FOREST_GNOME_DECORS = List.of(
            sp("fg_moss_mush", TEX_FOREST_GNOME, 0, 4, 0, 0, 43, 8, Anchor.TOP_WRAP, 0, -3, true, 460,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE875, 0xFFFFF6BA}, 5),
            sp("fg_lantern", TEX_FOREST_GNOME, 1, 4, 3, 0, 11, 12, Anchor.BOTTOM_HANG_RIGHT, 0, 0, true, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("fg_fern", TEX_FOREST_GNOME, 2, 4, 2, 0, 18, 11, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF85C758, 0xFF4F8C36}, 4),
            sp("fg_moss_firefly", TEX_FOREST_GNOME, 3, 4, 0, 0, 21, 6, Anchor.TOP_LAY_LEFT, 0, -1, false, 420,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE875, 0xFF85C758}, 4),
            sp("fg_leaf_garland", TEX_FOREST_GNOME, 4, 4, 1, 0, 24, 8, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF85C758, 0xFF4F8C36}, 4),
            sp("fg_cap_right", TEX_FOREST_GNOME, 5, 4, 1, 0, 16, 7, Anchor.TOP_LAY_RIGHT, 0, -2, false, 420,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE875, 0xFFD94C3D}, 3)
    );

    // =====================================================================
    // 5. DRAGONBORN (лава, пепел с углями, бронзовая чешуя, базальт)
    // =====================================================================
    private static final ResourceLocation TEX_DRAGONBORN = sheet("dragonborn");
    private static final List<DecorSprite> DRAGONBORN_DECORS = List.of(
            sp("db_lava_full", TEX_DRAGONBORN, 0, 4, 0, 0, 38, 12, Anchor.BOTTOM_HANG_FULL, 0, 0, true, 480,
                    ParticleProfile.DRIP_SLOW, new int[]{0xFFFFE066, 0xFFF57C20}, 3),
            sp("db_ash_embers", TEX_DRAGONBORN, 1, 4, 1, 2, 40, 5, Anchor.TOP_WRAP, 0, -2, true, 440,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFFFFE066, 0xFFF57C20}, 5),
            sp("db_bronze_band", TEX_DRAGONBORN, 2, 4, 0, 0, 24, 6, Anchor.TOP_LAY_LEFT, 0, -1, false, 420,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("db_basalt", TEX_DRAGONBORN, 3, 4, 1, 0, 18, 11, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 420,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("db_hot_ash", TEX_DRAGONBORN, 4, 4, 1, 1, 19, 5, Anchor.TOP_LAY_RIGHT, 0, -1, false, 400,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFFF57C20, 0xFF5C524D}, 4),
            sp("db_lava_left", TEX_DRAGONBORN, 5, 4, 1, 0, 14, 11, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 460,
                    ParticleProfile.DRIP_SLOW, new int[]{0xFFFFE066, 0xFFF57C20}, 2)
    );

    // =====================================================================
    // 6. MOUNTAIN DWARF (снежный нанос, сосульки, иней)
    // =====================================================================
    private static final ResourceLocation TEX_MOUNTAIN_DWARF = sheet("mountain_dwarf");
    private static final List<DecorSprite> MOUNTAIN_DWARF_DECORS = List.of(
            sp("md_snow_drift", TEX_MOUNTAIN_DWARF, 0, 4, 0, 2, 45, 6, Anchor.TOP_WRAP, 0, -2, true, 440,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFFFFFF, 0xFFD8E8F5}, 6),
            sp("md_icicles_full", TEX_MOUNTAIN_DWARF, 1, 4, 0, 0, 40, 12, Anchor.BOTTOM_HANG_FULL, 0, 0, true, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("md_snow_left", TEX_MOUNTAIN_DWARF, 2, 4, 0, 1, 23, 5, Anchor.TOP_LAY_LEFT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFFFFFF, 0xFFD8E8F5}, 4),
            sp("md_icicles_right", TEX_MOUNTAIN_DWARF, 3, 4, 3, 0, 13, 11, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 420,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("md_frost", TEX_MOUNTAIN_DWARF, 4, 4, 1, 2, 18, 4, Anchor.TOP_LAY_RIGHT, 0, -1, false, 380,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFE6F6FF, 0xFFFFFFFF}, 3),
            sp("md_fringe", TEX_MOUNTAIN_DWARF, 5, 4, 0, 0, 19, 10, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFFFFFF, 0xFFD8E8F5}, 4)
    );

    // =====================================================================
    // 7. HILL DWARF (медный карниз, крылечный фонарь, хвоя, хмель)
    // =====================================================================
    private static final ResourceLocation TEX_HILL_DWARF = sheet("hill_dwarf");
    private static final List<DecorSprite> HILL_DWARF_DECORS = List.of(
            sp("hd_copper_eave", TEX_HILL_DWARF, 0, 4, 0, 0, 42, 6, Anchor.TOP_WRAP, 0, -1, true, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("hd_lantern", TEX_HILL_DWARF, 1, 4, 3, 0, 11, 12, Anchor.BOTTOM_HANG_LEFT, 0, 0, true, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("hd_pine_twig", TEX_HILL_DWARF, 2, 4, 2, 0, 20, 6, Anchor.TOP_LAY_RIGHT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF8FC95A, 0xFF568A34}, 4),
            sp("hd_hops", TEX_HILL_DWARF, 3, 4, 2, 0, 18, 10, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF8FC95A, 0xFF568A34}, 4),
            sp("hd_patina", TEX_HILL_DWARF, 4, 4, 1, 0, 18, 5, Anchor.TOP_LAY_LEFT, 0, -1, false, 380,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("hd_needles", TEX_HILL_DWARF, 5, 4, 2, 0, 20, 9, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF8FC95A, 0xFF568A34}, 4)
    );

    // =====================================================================
    // 8. HALF-ORC (рваный багровый стяг, верёвка, ленты, пыль каньона)
    // =====================================================================
    private static final ResourceLocation TEX_HALF_ORC = sheet("half_orc");
    private static final List<DecorSprite> HALF_ORC_DECORS = List.of(
            sp("ho_flag", TEX_HALF_ORC, 0, 4, 2, 0, 30, 12, Anchor.BOTTOM_HANG_RIGHT, 0, 0, true, 480,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("ho_rope_top", TEX_HALF_ORC, 1, 4, 1, 2, 40, 6, Anchor.TOP_WRAP, 0, -1, true, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("ho_ribbons", TEX_HALF_ORC, 2, 4, 2, 0, 16, 11, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("ho_dust_left", TEX_HALF_ORC, 3, 4, 1, 1, 21, 5, Anchor.TOP_LAY_LEFT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFD99A5C, 0xFFA66B38}, 4),
            sp("ho_rope_loop", TEX_HALF_ORC, 4, 4, 2, 0, 22, 10, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("ho_sand", TEX_HALF_ORC, 5, 4, 0, 2, 19, 4, Anchor.TOP_LAY_RIGHT, 0, -1, false, 380,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFD99A5C, 0xFFA66B38}, 3)
    );

    // =====================================================================
    // 9. STOUT HALFLING (цветы, яблочный плющ, клевер, трава)
    // =====================================================================
    private static final ResourceLocation TEX_STOUT_HALFLING = sheet("stout_halfling");
    private static final List<DecorSprite> STOUT_HALFLING_DECORS = List.of(
            sp("sh_flowers", TEX_STOUT_HALFLING, 0, 4, 0, 1, 39, 6, Anchor.TOP_WRAP, 0, -2, true, 440,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFE84A4A, 0xFFFFDE54, 0xFF54A8F0}, 5),
            sp("sh_apple_ivy", TEX_STOUT_HALFLING, 1, 4, 1, 0, 21, 11, Anchor.BOTTOM_HANG_LEFT, 0, 0, true, 440,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF7CC94F, 0xFF4C9430}, 4),
            sp("sh_clover", TEX_STOUT_HALFLING, 2, 4, 1, 0, 19, 5, Anchor.TOP_LAY_RIGHT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFFF9E6, 0xFFFFDE54}, 3),
            sp("sh_fern", TEX_STOUT_HALFLING, 3, 4, 1, 0, 18, 10, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF7CC94F, 0xFF4C9430}, 4),
            sp("sh_moss_dot", TEX_STOUT_HALFLING, 4, 4, 1, 1, 17, 4, Anchor.TOP_LAY_LEFT, 0, -1, false, 380,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFE84A4A, 0xFFFFDE54}, 3),
            sp("sh_grass", TEX_STOUT_HALFLING, 5, 4, 2, 0, 19, 9, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF7CC94F, 0xFF4C9430}, 3)
    );

    // =====================================================================
    // 10. LIGHTFOOT HALFLING (тент повозки, дорожный фонарик, полевые цветы)
    // =====================================================================
    private static final ResourceLocation TEX_LIGHTFOOT_HALFLING = sheet("lightfoot_halfling");
    private static final List<DecorSprite> LIGHTFOOT_HALFLING_DECORS = List.of(
            sp("lh_canvas", TEX_LIGHTFOOT_HALFLING, 0, 4, 1, 0, 40, 8, Anchor.BOTTOM_HANG_FULL, 0, 0, true, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("lh_lantern", TEX_LIGHTFOOT_HALFLING, 1, 4, 3, 0, 11, 12, Anchor.BOTTOM_HANG_LEFT, 0, 0, true, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("lh_meadow", TEX_LIGHTFOOT_HALFLING, 2, 4, 1, 0, 35, 6, Anchor.TOP_WRAP, 0, -1, false, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFFE05C, 0xFF6CB4F5}, 4),
            sp("lh_dust", TEX_LIGHTFOOT_HALFLING, 3, 4, 2, 0, 19, 6, Anchor.TOP_LAY_RIGHT, 0, -1, false, 380,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFE6CC91, 0xFFBD9F68}, 4),
            sp("lh_curtain", TEX_LIGHTFOOT_HALFLING, 4, 4, 2, 0, 17, 10, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("lh_tuft", TEX_LIGHTFOOT_HALFLING, 5, 4, 1, 0, 15, 6, Anchor.TOP_LAY_LEFT, 0, -1, false, 380,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFFFFFFF, 0xFFFFE05C}, 3)
    );

    // =====================================================================
    // 11. HALF-ELF (плющ башни, серебристые листья, портовый фонарь)
    // =====================================================================
    private static final ResourceLocation TEX_HALF_ELF = sheet("half_elf");
    private static final List<DecorSprite> HALF_ELF_DECORS = List.of(
            sp("he_ivy_top", TEX_HALF_ELF, 0, 4, 0, 1, 43, 6, Anchor.TOP_WRAP, 0, -1, true, 440,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF5FA36C, 0xFF3B7349}, 5),
            sp("he_ivy_silver", TEX_HALF_ELF, 1, 4, 2, 0, 20, 11, Anchor.BOTTOM_HANG_RIGHT, 0, 0, true, 440,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFE2F0FC, 0xFF96BDD9}, 5),
            sp("he_lantern", TEX_HALF_ELF, 2, 4, 3, 0, 11, 12, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("he_silver_leaves", TEX_HALF_ELF, 3, 4, 3, 1, 19, 4, Anchor.TOP_LAY_RIGHT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFFE2F0FC, 0xFF96BDD9}, 4),
            sp("he_fringe", TEX_HALF_ELF, 4, 4, 1, 0, 22, 10, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 420,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF5FA36C, 0xFF3B7349}, 4),
            sp("he_ivy_left", TEX_HALF_ELF, 5, 4, 0, 1, 19, 5, Anchor.TOP_LAY_LEFT, 0, -1, false, 380,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF5FA36C, 0xFFE2F0FC}, 3)
    );

    // =====================================================================
    // 12. HIGH ELF (водопад, золотая лента, белая гирлянда, кипарис)
    // =====================================================================
    private static final ResourceLocation TEX_HIGH_ELF = sheet("high_elf");
    private static final List<DecorSprite> HIGH_ELF_DECORS = List.of(
            sp("hi_waterfall", TEX_HIGH_ELF, 0, 4, 0, 0, 40, 13, Anchor.BOTTOM_HANG_FULL, 0, 0, true, 480,
                    ParticleProfile.DRIP_SLOW, new int[]{0xFFEEF9FF, 0xFF8CD4F5}, 3),
            sp("hi_gold_band", TEX_HIGH_ELF, 1, 4, 0, 0, 42, 6, Anchor.TOP_WRAP, 0, -1, true, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("hi_swag", TEX_HIGH_ELF, 2, 4, 1, 0, 22, 9, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 440,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("hi_cypress", TEX_HIGH_ELF, 3, 4, 2, 1, 19, 4, Anchor.TOP_LAY_RIGHT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF5FA352, 0xFFFFF0A6}, 4),
            sp("hi_drops", TEX_HIGH_ELF, 4, 4, 1, 0, 16, 12, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 460,
                    ParticleProfile.DRIP_SLOW, new int[]{0xFFEEF9FF, 0xFF8CD4F5}, 2),
            sp("hi_scroll", TEX_HIGH_ELF, 5, 4, 1, 0, 18, 4, Anchor.TOP_LAY_LEFT, 0, -1, false, 400,
                    ParticleProfile.NONE, NO_COLS, 0)
    );

    // =====================================================================
    // 13. WOOD ELF (длинная лиана поверх кнопки, верёвка помоста, плети, мох)
    // =====================================================================
    private static final ResourceLocation TEX_WOOD_ELF = sheet("wood_elf");
    private static final List<DecorSprite> WOOD_ELF_DECORS = List.of(
            sp("we_wrap_vine", TEX_WOOD_ELF, 0, 4, 0, 0, 46, 9, Anchor.TOP_WRAP, 0, -1, true, 460,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF96E06B, 0xFF4FA342}, 5),
            sp("we_rope", TEX_WOOD_ELF, 1, 4, 2, 0, 21, 12, Anchor.BOTTOM_HANG_LEFT, 0, 0, true, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("we_vines_right", TEX_WOOD_ELF, 2, 4, 2, 0, 22, 13, Anchor.BOTTOM_HANG_RIGHT, 0, 0, false, 440,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF96E06B, 0xFF4FA342}, 4),
            sp("we_leaves", TEX_WOOD_ELF, 3, 4, 2, 1, 22, 5, Anchor.TOP_LAY_RIGHT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF96E06B, 0xFF4FA342}, 4),
            sp("we_curtain", TEX_WOOD_ELF, 4, 4, 0, 0, 28, 10, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 440,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF96E06B, 0xFF2B6625}, 4),
            sp("we_moss", TEX_WOOD_ELF, 5, 4, 0, 1, 19, 4, Anchor.TOP_LAY_LEFT, 0, -1, false, 400,
                    ParticleProfile.FALL_GENTLE, new int[]{0xFF96E06B, 0xFFD6F5A3}, 3)
    );

    // =====================================================================
    // 14. DROW (мицелий и грибы, паутина-кружево, светящиеся капли, кристаллы)
    // =====================================================================
    private static final ResourceLocation TEX_DROW = sheet("drow");
    private static final List<DecorSprite> DROW_DECORS = List.of(
            sp("dr_mycelium", TEX_DROW, 0, 4, 1, 1, 41, 6, Anchor.TOP_WRAP, 0, -2, true, 460,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFF8CFFED, 0xFFE2B3FF}, 5),
            sp("dr_web_lace", TEX_DROW, 1, 4, 2, 0, 27, 12, Anchor.BOTTOM_HANG_RIGHT, 0, 0, true, 460,
                    ParticleProfile.NONE, NO_COLS, 0),
            sp("dr_river_drips", TEX_DROW, 2, 4, 1, 0, 18, 12, Anchor.BOTTOM_HANG_LEFT, 0, 0, false, 460,
                    ParticleProfile.DRIP_SLOW, new int[]{0xFFE2B3FF, 0xFF8CFFED}, 2),
            sp("dr_mini_mush", TEX_DROW, 3, 4, 1, 0, 19, 6, Anchor.TOP_LAY_LEFT, 0, -1, false, 420,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFF8CFFED, 0xFF38C9B8}, 4),
            sp("dr_tendrils", TEX_DROW, 4, 4, 2, 0, 22, 10, Anchor.BOTTOM_HANG_CENTER, 0, 0, false, 440,
                    ParticleProfile.RISE_GENTLE, new int[]{0xFFE2B3FF, 0xFF8CFFED}, 4),
            sp("dr_crystals", TEX_DROW, 5, 4, 1, 0, 19, 5, Anchor.TOP_LAY_RIGHT, 0, -1, false, 420,
                    ParticleProfile.NONE, NO_COLS, 0)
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

    public static List<DecorSprite> getSignatureSprites(CharacterSubrace subrace) {
        List<DecorSprite> all = forSubrace(subrace);
        if (all.size() < 2) return all;
        return all.subList(0, 2);
    }

    public static List<DecorSprite> getRegularSprites(CharacterSubrace subrace) {
        List<DecorSprite> all = forSubrace(subrace);
        if (all.size() <= 2) return List.of();
        return all.subList(2, all.size());
    }
}
