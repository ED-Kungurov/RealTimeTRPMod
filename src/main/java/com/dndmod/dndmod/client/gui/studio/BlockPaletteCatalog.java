package com.dndmod.dndmod.client.gui.studio;

import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.CharacterSubrace;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.dndmod.dndmod.client.gui.SpellEditorPresets;
import com.dndmod.dndmod.spell.custom.script.ScriptBlock;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Декларативный реестр всех блоков, C-блоков (эффекты, компоненты, материалы, визуал),
 * раздельных боевых баффов, раздельных условий, раздельных ресурсов и метаданных.
 */
public final class BlockPaletteCatalog {

    public enum PaletteCategory {
        FLOW("gui.dndmod.studio.cat.flow", StudioTheme.CAT_FLOW),
        COMPONENTS("gui.dndmod.studio.cat.components", StudioTheme.CAT_COMPONENTS),
        TARGET("gui.dndmod.studio.cat.target", StudioTheme.CAT_TARGET),
        CHECKS("gui.dndmod.studio.cat.checks", StudioTheme.CAT_CHECKS),
        EFFECTS("gui.dndmod.studio.cat.effects", StudioTheme.CAT_EFFECTS),
        SOUND("gui.dndmod.studio.cat.sound", StudioTheme.CAT_SOUND),
        VFX("gui.dndmod.studio.cat.vfx", StudioTheme.CAT_VFX),
        TAGS("gui.dndmod.studio.cat.tags", StudioTheme.CAT_TAGS);

        public final String titleKey;
        public final int color;

        PaletteCategory(String titleKey, int color) {
            this.titleKey = titleKey;
            this.color = color;
        }
    }

    public enum BlockShape {
        C_BLOCK,
        DOUBLE_C_BLOCK,
        STACK,
        PILL,
        HEX_PILL
    }

    public enum ParamKind {
        ENUM,
        BOOL,
        INT,
        DOUBLE,
        EXPR,
        TEXT
    }

    public record ParamDef(String key, String labelKey, ParamKind kind, List<String> enumOptions) {}

    public record SocketDef(String slotKey, String placeholderKey, Set<String> acceptedTypes, boolean allowListWrap) {}

    public record BlockMeta(
            String type,
            PaletteCategory category,
            BlockShape shape,
            String titleKey,
            List<ParamDef> params,
            List<SocketDef> sockets,
            boolean hasSoundPreview,
            Supplier<ScriptBlock> factory
    ) {}

    public record PaletteItem(
            String id,
            PaletteCategory category,
            BlockShape shape,
            String titleKey,
            String subtitleKey,
            String blockType,
            Supplier<ScriptBlock> factory
    ) {}

    private static final List<String> CAST_TIMES = List.of("ACTION", "BONUS_ACTION", "REACTION");
    private static final List<String> SCHOOLS = List.of(
            "ABJURATION", "CONJURATION", "DIVINATION", "ENCHANTMENT",
            "EVOCATION", "ILLUSION", "NECROMANCY", "TRANSMUTATION"
    );
    private static final List<String> CLASSES = List.of(
            "warrior", "wizard", "cleric", "rogue", "ranger", "paladin",
            "bard", "druid", "warlock", "sorcerer", "barbarian"
    );
    private static final List<String> SUBCLASSES = SubclassIdentifiers.ALL_SUBCLASSES;
    private static final List<String> RACES;
    private static final List<String> SUBRACES;
    private static final List<String> DRAGON_ANCESTRIES;
    static {
        List<String> rs = new ArrayList<>();
        for (CharacterRace r : CharacterRace.values()) rs.add(r.getId());
        RACES = List.copyOf(rs);

        List<String> srs = new ArrayList<>();
        for (CharacterSubrace sr : CharacterSubrace.values()) srs.add(sr.getId());
        SUBRACES = List.copyOf(srs);

        List<String> das = new ArrayList<>();
        for (com.dndmod.dndmod.character.DragonAncestry da : com.dndmod.dndmod.character.DragonAncestry.values()) {
            if (da != com.dndmod.dndmod.character.DragonAncestry.NONE) das.add(da.getId());
        }
        DRAGON_ANCESTRIES = List.copyOf(das);
    }
    private static final List<String> SUBCLASS_OPTIONS = List.of(
            "totem_bear", "totem_wolf", "totem_phantom",
            "totem_spirit_bear", "totem_spirit_eagle", "totem_spirit_wolf",
            "aspect_bear", "aspect_eagle", "aspect_wolf", "aspect_elk", "aspect_tiger",
            "beast_companion_wolf", "beast_companion_phantom",
            "horde_breaker", "giant_slayer", "colossus_slayer",
            "white", "bronze", "green", "gold", "red", "brass", "copper", "silver", "blue", "black",
            "fiendish_vigor", "one_with_shadows", "devil_sight", "beguiling_influence",
            "agonizing_blast", "eldritch_spear", "repelling_blast", "armor_of_shadows"
    );
    private static final List<String> CASTING_STATS = List.of(
            "AUTO", "STRENGTH", "DEXTERITY", "CONSTITUTION", "INTELLIGENCE", "WISDOM", "CHARISMA"
    );
    private static final List<String> CHECK_STATS = List.of(
            "DEFAULT", "STRENGTH", "DEXTERITY", "CONSTITUTION", "INTELLIGENCE", "WISDOM", "CHARISMA"
    );
    private static final List<String> RECHARGE_MODES = List.of(
            "SHORT_REST", "LONG_REST", "PER_DAY", "COOLDOWN_SEC"
    );
    private static final List<String> ABILITY_KINDS = List.of(
            "SPELL", "CLASS_ABILITY", "RACIAL_ABILITY", "MANEUVER", "PASSIVE_FEATURE"
    );
    private static final List<String> RESOURCES_LEGACY = List.of(
            "CLASS_RESOURCE", "CHANNEL_DIVINITY", "SUPERIORITY_DIE", "RAGE_CHARGE",
            "WILD_SHAPE", "SORCERY_POINTS", "BARDIC_INSPIRATION", "LAY_ON_HANDS", "HP", "HUNGER"
    );
    private static final List<String> EVENTS = List.of(
            "WEAPON_HIT", "MELEE_HIT", "RANGED_HIT", "DAMAGE_TAKEN", "ATTACKED", "KILL"
    );
    private static final List<String> ZONE_EVENTS = List.of("ON_ENTER", "ON_STAY", "ON_EXIT");
    private static final List<String> ZONE_SHAPES = List.of("CYLINDER", "SPHERE", "CUBE");
    private static final List<String> ROLL_BONUS_SCOPES = List.of(
            "ALL", "ATTACK", "SAVE", "SKILL", "STEALTH", "INITIATIVE",
            "ABILITY_STR", "ABILITY_DEX", "ABILITY_CON", "ABILITY_INT", "ABILITY_WIS", "ABILITY_CHA"
    );
    private static final List<String> ROLL_SIGNS = List.of("BONUS", "PENALTY");
    private static final List<String> SKILL_CHECKS = List.of(
            "ATHLETICS", "ACROBATICS", "SLEIGHT_OF_HAND", "STEALTH",
            "HISTORY", "ARCANA", "NATURE", "INVESTIGATION", "RELIGION",
            "PERCEPTION", "SURVIVAL", "MEDICINE", "INSIGHT", "ANIMAL_HANDLING",
            "PERFORMANCE", "INTIMIDATION", "DECEPTION", "PERSUASION",
            "INITIATIVE", "ABILITY_STR", "ABILITY_DEX", "ABILITY_CON", "ABILITY_INT", "ABILITY_WIS", "ABILITY_CHA"
    );
    private static final List<String> CHECK_WHO = List.of("CASTER", "TARGET");
    private static final List<String> WALL_TYPES = List.of("FIRE", "ICE", "STONE", "FORCE");
    private static final List<String> TERRAIN_TYPES = List.of("WEB", "ENTANGLE", "SPIKE_GROWTH", "ICE");
    private static final List<String> CLOUD_TYPES = List.of("DARKNESS", "FOG_CLOUD");
    private static final List<String> VAR_OPS = List.of("SET", "ADD", "SUB", "MUL");
    private static final List<String> CMP_OPS = List.of("GT", "GTE", "LT", "LTE", "EQ");
    private static final List<String> SAVE_STATS = List.of(
            "STRENGTH", "DEXTERITY", "CONSTITUTION", "INTELLIGENCE", "WISDOM", "CHARISMA"
    );
    private static final List<String> SAVE_STATS_OR_NONE = List.of(
            "NONE", "STRENGTH", "DEXTERITY", "CONSTITUTION", "INTELLIGENCE", "WISDOM", "CHARISMA"
    );
    private static final List<String> AI_COMMANDS = List.of(
            "FLEE", "COMMAND_APPROACH", "COMMAND_HALT", "COMMAND_GROVEL", "COMMAND_DROP",
            "DOMINATE", "COMPELLED_DUEL", "MADNESS"
    );
    private static final List<String> TRANSFORM_FORMS;
    static {
        List<String> tf = new ArrayList<>();
        tf.add("REVERT");
        for (String formId : com.dndmod.dndmod.spell.WildShapeFormRegistry.getAllForms().keySet()) {
            tf.add(formId);
        }
        if (tf.size() == 1) tf.add("sheep");
        TRANSFORM_FORMS = List.copyOf(tf);
    }
    private static final List<String> ON_SAVE = List.of("HALF_DAMAGE", "NONE");
    private static final List<String> DICE_STR = List.of("1", "4", "6", "8", "10", "12", "20", "classDie");
    private static final List<String> HEAL_DICE_STR = List.of("4", "6", "8", "10", "12", "classDie");
    private static final List<String> BUFF_TYPES = List.of("AC_BONUS", "RESISTANCE", "VULNERABILITY", "IMMUNITY", "ADVANTAGE");
    private static final List<String> MOVE_TYPES = List.of("KNOCKBACK", "PULL", "TELEPORT", "TELEPORT_OR_SWAP", "DASH");
    private static final List<String> SPECIAL_MOVES = List.of("SPIDER_CLIMB", "WATER_WALK", "GASEOUS_FORM", "SLOW_FALL");
    private static final List<String> WORLD_ACTIONS = List.of("REPAIR_HAND", "GROW_PLANTS", "DISARM", "PREVENT_HEAL", "CLONE_DECOY", "SOFTEN_BLOCK");
    private static final List<String> ANCHORS = List.of("CASTER", "TARGET", "POINT");
    private static final List<String> VFX_SHAPES = List.of("BURST", "BEAM", "RING", "CONE", "SPIRAL", "COLUMN", "TARGET_HALO");
    private static final List<String> REVERB_ROOMS = List.of("SMALL", "HALL", "CATHEDRAL");
    private static final List<String> GRAD_PALETTES = List.of("FIRE", "ARCANE", "FROST", "NECRO", "HOLY", "POISON");
    private static final List<String> STATUS_PRESETS;
    private static final List<String> SOUND_PRESETS;
    static {
        List<String> st = new ArrayList<>();
        st.add("dndmod:spider_climb");
        st.add("dndmod:water_walk");
        st.add("dndmod:gaseous_form");
        st.add("dndmod:death_ward");
        st.add("dndmod:freedom_of_movement");
        st.add("dndmod:beacon_of_hope");
        st.add("dndmod:faerie_fire");
        st.add("dndmod:sleep");
        st.addAll(SpellEditorPresets.MOB_EFFECT_PRESETS);
        STATUS_PRESETS = List.copyOf(st);

        List<String> snd = new ArrayList<>();
        for (String s : SpellEditorPresets.CAST_SOUND_PRESETS) if (!s.isEmpty() && !snd.contains(s)) snd.add(s);
        for (String s : SpellEditorPresets.IMPACT_SOUND_PRESETS) if (!s.isEmpty() && !snd.contains(s)) snd.add(s);
        SOUND_PRESETS = List.copyOf(snd);
    }
    private static final List<String> TARGET_MODES = List.of("SELECTED", "EVENT_TARGET", "SELF", "RAYCAST", "POINT", "AOE_SELF", "AOE_POINT", "HELD_ITEM");
    private static final List<String> AOE_SHAPES = List.of("NONE", "SPHERE", "CONE", "LINE", "CYLINDER", "CUBE");
    private static final List<String> BEHAVIORS = List.of("HOSTILE", "ALLY", "SELF_AND_ALLIES", "UNDEAD", "LIVING", "PLAYER", "ALL");
    private static final List<String> COND_KINDS = List.of(
            "TARGET_BEHAVIOR", "HAS_ITEM", "HAS_RESOURCE", "HP_BELOW_PCT", "VAR_COMPARE", "IS_SNEAKING", "IS_NIGHT", "IS_CRIT"
    );

    private static final Set<String> ALL_CONDITION_TYPES = Set.of(
            ScriptBlock.TAG_CONDITION,
            ScriptBlock.COND_TARGET_BEHAVIOR,
            ScriptBlock.COND_HAS_ITEM,
            ScriptBlock.COND_HAS_RESOURCE,
            ScriptBlock.COND_HP_BELOW,
            ScriptBlock.COND_VAR_COMPARE,
            ScriptBlock.COND_IS_SNEAKING,
            ScriptBlock.COND_IS_NIGHT,
            ScriptBlock.COND_IS_CRIT,
            ScriptBlock.COND_CHOSEN_OPTION,
            ScriptBlock.COND_TARGET_CAN_PERCEIVE
    );

    private static final Set<String> ALL_RESOURCE_AND_SLOT_TYPES = Set.of(
            ScriptBlock.TAG_SPELL_SLOT,
            ScriptBlock.TAG_RESOURCE,
            ScriptBlock.TAG_CUSTOM_POOL,
            ScriptBlock.RES_CHANNEL_DIVINITY,
            ScriptBlock.RES_SUPERIORITY_DIE,
            ScriptBlock.RES_RAGE,
            ScriptBlock.RES_WILD_SHAPE,
            ScriptBlock.RES_SORCERY_POINTS,
            ScriptBlock.RES_BARDIC_INSPIRATION,
            ScriptBlock.RES_LAY_ON_HANDS,
            ScriptBlock.RES_HP,
            ScriptBlock.RES_HUNGER,
            ScriptBlock.RES_CLASS_GENERIC
    );

    private static final Set<String> COMPONENT_TAGS = Set.of(
            ScriptBlock.TAG_SPELL_SLOT,
            ScriptBlock.TAG_CAST_TIME,
            ScriptBlock.TAG_VERBAL,
            ScriptBlock.TAG_SOMATIC,
            ScriptBlock.TAG_CONCENTRATION,
            ScriptBlock.TAG_RITUAL,
            ScriptBlock.TAG_REQUIRES_SIGHT,
            ScriptBlock.TAG_MATERIAL_OPTIONAL,
            ScriptBlock.TAG_MATERIAL_CONSUMED,
            ScriptBlock.TAG_SCHOOL,
            ScriptBlock.TAG_AUTO_KNOWN,
            ScriptBlock.TAG_MIN_LEVEL,
            ScriptBlock.TAG_CLASS,
            ScriptBlock.TAG_SUBCLASS,
            ScriptBlock.TAG_RACE,
            ScriptBlock.TAG_SUBRACE,
            ScriptBlock.TAG_DRAGON_ANCESTRY,
            ScriptBlock.TAG_SUBCLASS_OPTION,
            ScriptBlock.TAG_CASTING_STAT,
            ScriptBlock.TAG_CUSTOM_POOL,
            ScriptBlock.TAG_CAST_OPTION,
            ScriptBlock.TAG_ABILITY_KIND,
            ScriptBlock.TAG_RESOURCE,
            ScriptBlock.RES_CHANNEL_DIVINITY,
            ScriptBlock.RES_SUPERIORITY_DIE,
            ScriptBlock.RES_RAGE,
            ScriptBlock.RES_WILD_SHAPE,
            ScriptBlock.RES_SORCERY_POINTS,
            ScriptBlock.RES_BARDIC_INSPIRATION,
            ScriptBlock.RES_LAY_ON_HANDS,
            ScriptBlock.RES_HP,
            ScriptBlock.RES_HUNGER,
            ScriptBlock.RES_CLASS_GENERIC
    );

    private static final Set<String> EFFECT_CONTAINER_TYPES = Set.of(
            ScriptBlock.EFF_DAMAGE,
            ScriptBlock.EFF_HEAL,
            ScriptBlock.EFF_TEMP_HP,
            ScriptBlock.EFF_APPLY_STATUS,
            ScriptBlock.EFF_REMOVE_STATUS,
            ScriptBlock.EFF_COMBAT_BUFF,
            ScriptBlock.EFF_AC_BONUS,
            ScriptBlock.EFF_RESISTANCE,
            ScriptBlock.EFF_VULNERABILITY,
            ScriptBlock.EFF_IMMUNITY,
            ScriptBlock.EFF_ADVANTAGE,
            ScriptBlock.EFF_SCALE,
            ScriptBlock.EFF_SPECIAL_MOVEMENT,
            ScriptBlock.EFF_WORLD_UTILITY,
            ScriptBlock.EFF_MARK,
            ScriptBlock.EFF_MOVE,
            ScriptBlock.EFF_SPAWN_MOB,
            ScriptBlock.EFF_TRANSFORM,
            ScriptBlock.EFF_CONTROL_AI,
            ScriptBlock.EFF_RESTORE_RESOURCE,
            ScriptBlock.EFF_LIGHT,
            ScriptBlock.EFF_ROLL_BONUS,
            ScriptBlock.EFF_WALL,
            ScriptBlock.EFF_DIFFICULT_TERRAIN,
            ScriptBlock.EFF_DARKNESS_FOG,
            ScriptBlock.EFF_SILENCE_ZONE,
            ScriptBlock.EFF_FLIGHT,
            ScriptBlock.EFF_DISPEL_MAGIC,
            ScriptBlock.EFF_REVIVIFY,
            ScriptBlock.EFF_WEAPON_BOND,
            ScriptBlock.EFF_BEAST_SENSE,
            ScriptBlock.EFF_CONJURE_ITEM,
            ScriptBlock.EFF_HYPNOTIC_GAZE,
            ScriptBlock.EFF_REDIRECT_ATTACK,
            ScriptBlock.EFF_ILLUSORY_SELF,
            ScriptBlock.EFF_TRANSMUTERS_STONE,
            ScriptBlock.EFF_SOUND_LURE
    );

    private static final Map<String, BlockMeta> METAS = new LinkedHashMap<>();
    private static final Map<PaletteCategory, List<PaletteItem>> PALETTES = new EnumMap<>(PaletteCategory.class);

    static {
        // --- Components & Metadata ---
        reg(new BlockMeta(ScriptBlock.COMPONENTS, PaletteCategory.COMPONENTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.components",
                List.of(), List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.COMPONENTS)));

        reg(new BlockMeta(ScriptBlock.TAG_SPELL_SLOT, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_spell_slot",
                List.of(pExpr("level", "gui.dndmod.studio.p.level")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_SPELL_SLOT).param("level", "1")));

        reg(new BlockMeta(ScriptBlock.TAG_CAST_TIME, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_cast_time",
                List.of(pEnum("castTime", "gui.dndmod.studio.p.cast_time", CAST_TIMES)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_CAST_TIME).param("castTime", "ACTION")));

        reg(new BlockMeta(ScriptBlock.TAG_SCHOOL, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_school",
                List.of(pEnum("school", "gui.dndmod.studio.p.school", SCHOOLS)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_SCHOOL).param("school", "EVOCATION")));

        reg(new BlockMeta(ScriptBlock.TAG_CLASS, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_class",
                List.of(pEnum("classId", "gui.dndmod.studio.p.class", CLASSES)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_CLASS).param("classId", "wizard")));

        reg(new BlockMeta(ScriptBlock.TAG_SUBCLASS, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_subclass",
                List.of(pEnum("subclassId", "gui.dndmod.studio.p.subclass", SUBCLASSES)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_SUBCLASS).param("subclassId", SubclassIdentifiers.BATTLE_MASTER)));

        reg(new BlockMeta(ScriptBlock.TAG_RACE, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_race",
                List.of(pEnum("raceId", "gui.dndmod.studio.p.race", RACES)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_RACE).param("raceId", "dragonborn")));

        reg(new BlockMeta(ScriptBlock.TAG_SUBRACE, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_subrace",
                List.of(pEnum("subraceId", "gui.dndmod.studio.p.subrace", SUBRACES)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_SUBRACE).param("subraceId", "high_elf")));

        reg(new BlockMeta(ScriptBlock.TAG_DRAGON_ANCESTRY, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_dragon_ancestry",
                List.of(pEnum("ancestryId", "gui.dndmod.studio.p.dragon_ancestry", DRAGON_ANCESTRIES)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_DRAGON_ANCESTRY).param("ancestryId", "red")));

        reg(new BlockMeta(ScriptBlock.TAG_SUBCLASS_OPTION, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_subclass_option",
                List.of(pEnum("optionId", "gui.dndmod.studio.p.option", SUBCLASS_OPTIONS)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_SUBCLASS_OPTION).param("optionId", "totem_bear")));

        reg(new BlockMeta(ScriptBlock.TAG_CASTING_STAT, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_casting_stat",
                List.of(pEnum("stat", "gui.dndmod.studio.p.stat", CASTING_STATS)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_CASTING_STAT).param("stat", "CONSTITUTION")));

        reg(new BlockMeta(ScriptBlock.TAG_CUSTOM_POOL, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_custom_pool",
                List.of(
                        pText("poolId", "gui.dndmod.studio.p.pool"),
                        pExpr("maxExpr", "gui.dndmod.studio.p.max_expr"),
                        pInt("cost", "gui.dndmod.studio.p.cost"),
                        pEnum("recharge", "gui.dndmod.studio.p.recharge", RECHARGE_MODES),
                        pInt("cooldownSec", "gui.dndmod.studio.p.cd_sec")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_CUSTOM_POOL)
                        .param("poolId", "").param("maxExpr", "max(1, conMod)")
                        .param("cost", "1").param("recharge", "LONG_REST").param("cooldownSec", "30")));

        reg(new BlockMeta(ScriptBlock.TAG_CAST_OPTION, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_cast_option",
                List.of(
                        pText("optionId", "gui.dndmod.studio.p.option"),
                        pText("label", "gui.dndmod.studio.p.label")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_CAST_OPTION)
                        .param("optionId", "FIRE").param("label", "Огонь")));

        reg(new BlockMeta(ScriptBlock.TAG_MIN_LEVEL, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_min_level",
                List.of(pInt("minLevel", "gui.dndmod.studio.p.level")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_MIN_LEVEL).param("minLevel", "1")));

        reg(new BlockMeta(ScriptBlock.TAG_ABILITY_KIND, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_ability_kind",
                List.of(pEnum("kind", "gui.dndmod.studio.p.kind", ABILITY_KINDS)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_ABILITY_KIND).param("kind", "SPELL")));

        reg(simplePill(ScriptBlock.TAG_AUTO_KNOWN, PaletteCategory.COMPONENTS, "gui.dndmod.studio.blk.tag_auto_known"));
        reg(simplePill(ScriptBlock.TAG_VERBAL, PaletteCategory.COMPONENTS, "gui.dndmod.studio.blk.tag_verbal"));
        reg(simplePill(ScriptBlock.TAG_SOMATIC, PaletteCategory.COMPONENTS, "gui.dndmod.studio.blk.tag_somatic"));
        reg(simplePill(ScriptBlock.TAG_CONCENTRATION, PaletteCategory.COMPONENTS, "gui.dndmod.studio.blk.tag_concentration"));
        reg(simplePill(ScriptBlock.TAG_RITUAL, PaletteCategory.COMPONENTS, "gui.dndmod.studio.blk.tag_ritual"));
        reg(simplePill(ScriptBlock.TAG_REQUIRES_SIGHT, PaletteCategory.COMPONENTS, "gui.dndmod.studio.blk.tag_requires_sight"));

        // Материалы — C-блоковые контейнеры в стиле Components
        reg(new BlockMeta(ScriptBlock.TAG_MATERIAL_OPTIONAL, PaletteCategory.COMPONENTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.tag_material_optional",
                List.of(pBool("consume", "gui.dndmod.studio.p.consume")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_MATERIAL_OPTIONAL).param("consume", "false")));

        reg(new BlockMeta(ScriptBlock.TAG_MATERIAL_CONSUMED, PaletteCategory.COMPONENTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.tag_material_consumed",
                List.of(),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_MATERIAL_CONSUMED)));

        // Отдельные блоки ресурсов
        regResource(ScriptBlock.RES_CHANNEL_DIVINITY, "gui.dndmod.studio.blk.res_channel_divinity");
        regResource(ScriptBlock.RES_SUPERIORITY_DIE, "gui.dndmod.studio.blk.res_superiority_die");
        regResource(ScriptBlock.RES_RAGE, "gui.dndmod.studio.blk.res_rage");
        regResource(ScriptBlock.RES_WILD_SHAPE, "gui.dndmod.studio.blk.res_wild_shape");
        regResource(ScriptBlock.RES_SORCERY_POINTS, "gui.dndmod.studio.blk.res_sorcery_points");
        regResource(ScriptBlock.RES_BARDIC_INSPIRATION, "gui.dndmod.studio.blk.res_bardic_inspiration");
        regResource(ScriptBlock.RES_LAY_ON_HANDS, "gui.dndmod.studio.blk.res_lay_on_hands");
        regResource(ScriptBlock.RES_HP, "gui.dndmod.studio.blk.res_hp");
        regResource(ScriptBlock.RES_HUNGER, "gui.dndmod.studio.blk.res_hunger");
        regResource(ScriptBlock.RES_CLASS_GENERIC, "gui.dndmod.studio.blk.res_class_generic");

        // Legacy fallback
        reg(new BlockMeta(ScriptBlock.TAG_RESOURCE, PaletteCategory.COMPONENTS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_resource",
                List.of(
                        pEnum("resource", "gui.dndmod.studio.p.resource", RESOURCES_LEGACY),
                        pExpr("amount", "gui.dndmod.studio.p.amount")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_RESOURCE).param("resource", "CHANNEL_DIVINITY").param("amount", "1")));

        // --- Flow ---
        reg(new BlockMeta(ScriptBlock.FLOW_REPEAT, PaletteCategory.FLOW, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.flow_repeat",
                List.of(pExpr("count", "gui.dndmod.studio.p.count")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_REPEAT).param("count", "3")));

        reg(new BlockMeta(ScriptBlock.FLOW_WHILE, PaletteCategory.FLOW, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.flow_while",
                List.of(pInt("maxIter", "gui.dndmod.studio.p.max_iter")),
                List.of(new SocketDef("condition", "gui.dndmod.studio.sock.condition", ALL_CONDITION_TYPES, false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_WHILE).param("maxIter", "10")));

        reg(new BlockMeta(ScriptBlock.FLOW_WAIT, PaletteCategory.FLOW, BlockShape.STACK,
                "gui.dndmod.studio.blk.flow_wait",
                List.of(pExpr("seconds", "gui.dndmod.studio.p.seconds")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_WAIT).param("seconds", "1.0")));

        // Одиночный If (без Else)
        reg(new BlockMeta(ScriptBlock.FLOW_IF, PaletteCategory.FLOW, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.flow_if",
                List.of(),
                List.of(new SocketDef("condition", "gui.dndmod.studio.sock.condition", ALL_CONDITION_TYPES, false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_IF)));

        // Двойной If / Else
        reg(new BlockMeta(ScriptBlock.FLOW_IF_ELSE, PaletteCategory.FLOW, BlockShape.DOUBLE_C_BLOCK,
                "gui.dndmod.studio.blk.flow_if_else",
                List.of(),
                List.of(new SocketDef("condition", "gui.dndmod.studio.sock.condition", ALL_CONDITION_TYPES, false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_IF_ELSE)));

        reg(new BlockMeta(ScriptBlock.FLOW_ON_EVENT, PaletteCategory.FLOW, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.flow_on_event",
                List.of(
                        pEnum("event", "gui.dndmod.studio.p.event", EVENTS),
                        pInt("duration", "gui.dndmod.studio.p.duration"),
                        pBool("consume", "gui.dndmod.studio.p.consume")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_ON_EVENT)
                        .param("event", "WEAPON_HIT").param("duration", "60").param("consume", "true")));

        reg(new BlockMeta(ScriptBlock.FLOW_ON_RECAST, PaletteCategory.FLOW, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.flow_on_recast",
                List.of(
                        pBool("freeSlot", "gui.dndmod.studio.p.free_slot"),
                        pBool("moveZone", "gui.dndmod.studio.p.move_zone")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_ON_RECAST)
                        .param("freeSlot", "true").param("moveZone", "false")));

        reg(new BlockMeta(ScriptBlock.FLOW_ZONE_EVENT, PaletteCategory.FLOW, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.flow_zone_event",
                List.of(pEnum("event", "gui.dndmod.studio.p.event", ZONE_EVENTS)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_ZONE_EVENT).param("event", "ON_ENTER")));

        reg(new BlockMeta(ScriptBlock.FLOW_EMIT_SIGNAL, PaletteCategory.FLOW, BlockShape.STACK,
                "gui.dndmod.studio.blk.flow_emit_signal",
                List.of(pText("signal", "gui.dndmod.studio.p.signal")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_EMIT_SIGNAL).param("signal", "hit")));

        reg(new BlockMeta(ScriptBlock.FLOW_ON_SIGNAL, PaletteCategory.FLOW, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.flow_on_signal",
                List.of(pText("signal", "gui.dndmod.studio.p.signal")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_ON_SIGNAL).param("signal", "hit")));

        reg(new BlockMeta(ScriptBlock.FLOW_SET_VAR, PaletteCategory.FLOW, BlockShape.STACK,
                "gui.dndmod.studio.blk.flow_set_var",
                List.of(
                        pText("varName", "gui.dndmod.studio.p.var"),
                        pEnum("op", "gui.dndmod.studio.p.op", VAR_OPS),
                        pExpr("value", "gui.dndmod.studio.p.value")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.FLOW_SET_VAR).param("varName", "x").param("op", "SET").param("value", "1")));

        // --- Checks & Separate Hex Conditions ---
        reg(new BlockMeta(ScriptBlock.CHECK_SPELL_ATTACK, PaletteCategory.CHECKS, BlockShape.DOUBLE_C_BLOCK,
                "gui.dndmod.studio.blk.check_spell_attack",
                List.of(pEnum("stat", "gui.dndmod.studio.p.stat", CHECK_STATS)),
                List.of(new SocketDef("target", "gui.dndmod.studio.sock.target",
                        Set.of(ScriptBlock.TAG_TARGET), false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.CHECK_SPELL_ATTACK)
                        .param("stat", "DEFAULT")
                        .slot("target", ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "SELECTED").param("rangeFeet", "60"))));

        reg(new BlockMeta(ScriptBlock.CHECK_SAVING_THROW, PaletteCategory.CHECKS, BlockShape.DOUBLE_C_BLOCK,
                "gui.dndmod.studio.blk.check_saving_throw",
                List.of(
                        pEnum("saveStat", "gui.dndmod.studio.p.save", SAVE_STATS),
                        pEnum("dcStat", "gui.dndmod.studio.p.dc_stat", CHECK_STATS),
                        pEnum("onSuccess", "gui.dndmod.studio.p.on_save", ON_SAVE),
                        pBool("disadvUndeadFiend", "gui.dndmod.studio.p.disadv_undead")
                ),
                List.of(new SocketDef("target", "gui.dndmod.studio.sock.target",
                        Set.of(ScriptBlock.TAG_TARGET), false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.CHECK_SAVING_THROW)
                        .param("saveStat", "DEXTERITY").param("dcStat", "DEFAULT").param("onSuccess", "HALF_DAMAGE").param("disadvUndeadFiend", "false")
                        .slot("target", ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "SELECTED").param("rangeFeet", "60"))));

        reg(new BlockMeta(ScriptBlock.CHECK_SKILL, PaletteCategory.CHECKS, BlockShape.DOUBLE_C_BLOCK,
                "gui.dndmod.studio.blk.check_skill",
                List.of(
                        pEnum("skill", "gui.dndmod.studio.p.skill", SKILL_CHECKS),
                        pExpr("dcExpr", "gui.dndmod.studio.p.dc"),
                        pEnum("who", "gui.dndmod.studio.p.who", CHECK_WHO)
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.CHECK_SKILL)
                        .param("skill", "ATHLETICS").param("dcExpr", "12").param("who", "CASTER")));

        reg(new BlockMeta(ScriptBlock.COND_TARGET_BEHAVIOR, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_target_behavior",
                List.of(pEnum("behavior", "gui.dndmod.studio.p.behavior", BEHAVIORS)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.COND_TARGET_BEHAVIOR).param("behavior", "HOSTILE")));

        reg(new BlockMeta(ScriptBlock.COND_HAS_ITEM, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_has_item",
                List.of(),
                List.of(new SocketDef("item", "gui.dndmod.studio.sock.item", Set.of(ScriptBlock.TAG_ITEM, ScriptBlock.TAG_LIST), true)),
                false,
                () -> ScriptBlock.of(ScriptBlock.COND_HAS_ITEM)));

        reg(new BlockMeta(ScriptBlock.COND_HAS_RESOURCE, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_has_resource",
                List.of(),
                List.of(new SocketDef("resource", "gui.dndmod.studio.sock.resource", ALL_RESOURCE_AND_SLOT_TYPES, false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.COND_HAS_RESOURCE)));

        reg(new BlockMeta(ScriptBlock.COND_HP_BELOW, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_hp_below",
                List.of(pDouble("value", "gui.dndmod.studio.p.percent")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.COND_HP_BELOW).param("value", "50")));

        reg(new BlockMeta(ScriptBlock.COND_VAR_COMPARE, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_var_compare",
                List.of(
                        pText("varName", "gui.dndmod.studio.p.var"),
                        pEnum("op", "gui.dndmod.studio.p.op", CMP_OPS),
                        pDouble("value", "gui.dndmod.studio.p.value")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.COND_VAR_COMPARE).param("varName", "x").param("op", "GT").param("value", "0")));

        reg(new BlockMeta(ScriptBlock.COND_IS_SNEAKING, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_is_sneaking",
                List.of(), List.of(), false, () -> ScriptBlock.of(ScriptBlock.COND_IS_SNEAKING)));

        reg(new BlockMeta(ScriptBlock.COND_IS_NIGHT, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_is_night",
                List.of(), List.of(), false, () -> ScriptBlock.of(ScriptBlock.COND_IS_NIGHT)));

        reg(new BlockMeta(ScriptBlock.COND_IS_CRIT, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_is_crit",
                List.of(), List.of(), false, () -> ScriptBlock.of(ScriptBlock.COND_IS_CRIT)));

        reg(new BlockMeta(ScriptBlock.COND_CHOSEN_OPTION, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_chosen_option",
                List.of(pText("optionId", "gui.dndmod.studio.p.option")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.COND_CHOSEN_OPTION).param("optionId", "FIRE")));

        reg(new BlockMeta(ScriptBlock.COND_TARGET_CAN_PERCEIVE, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.cond_target_can_perceive",
                List.of(pEnum("senseMode", "gui.dndmod.studio.p.sense_mode", List.of("SEE_OR_HEAR", "SEE", "HEAR"))),
                List.of(new SocketDef("target", "gui.dndmod.studio.sock.target", Set.of(ScriptBlock.TAG_TARGET), false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.COND_TARGET_CAN_PERCEIVE).param("senseMode", "SEE_OR_HEAR")));

        // Legacy generic condition fallback
        reg(new BlockMeta(ScriptBlock.TAG_CONDITION, PaletteCategory.CHECKS, BlockShape.HEX_PILL,
                "gui.dndmod.studio.blk.tag_condition",
                List.of(
                        pEnum("kind", "gui.dndmod.studio.p.kind", COND_KINDS),
                        pText("varName", "gui.dndmod.studio.p.var"),
                        pEnum("op", "gui.dndmod.studio.p.op", CMP_OPS),
                        pDouble("value", "gui.dndmod.studio.p.value")
                ),
                List.of(
                        new SocketDef("behavior", "gui.dndmod.studio.sock.behavior", Set.of(ScriptBlock.TAG_BEHAVIOR), false),
                        new SocketDef("item", "gui.dndmod.studio.sock.item", Set.of(ScriptBlock.TAG_ITEM, ScriptBlock.TAG_LIST), true),
                        new SocketDef("resource", "gui.dndmod.studio.sock.resource", ALL_RESOURCE_AND_SLOT_TYPES, false)
                ),
                false,
                () -> ScriptBlock.of(ScriptBlock.TAG_CONDITION)
                        .param("kind", "TARGET_BEHAVIOR").param("varName", "x").param("op", "GT").param("value", "50")));

        // --- Effects (ВСЕ В СТИЛЕ C-BLOCK КАК COMPONENTS) ---
        reg(new BlockMeta(ScriptBlock.EFF_DAMAGE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_damage",
                List.of(
                        pExpr("dice", "gui.dndmod.studio.p.dice"),
                        pEnum("sides", "gui.dndmod.studio.p.sides", DICE_STR),
                        pExpr("flat", "gui.dndmod.studio.p.flat"),
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES),
                        pInt("upcastDice", "gui.dndmod.studio.p.upcast"),
                        pBool("addSpellMod", "gui.dndmod.studio.p.mod"),
                        pBool("cantripScale", "gui.dndmod.studio.p.cantrip"),
                        pDouble("lifesteal", "gui.dndmod.studio.p.lifesteal")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_DAMAGE)
                        .param("dice", "2").param("sides", "8").param("flat", "0")
                        .param("damageType", "FIRE").param("upcastDice", "1")
                        .param("addSpellMod", "false").param("cantripScale", "false").param("lifesteal", "0.0")));

        reg(new BlockMeta(ScriptBlock.EFF_HEAL, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_heal",
                List.of(
                        pExpr("dice", "gui.dndmod.studio.p.dice"),
                        pEnum("sides", "gui.dndmod.studio.p.sides", HEAL_DICE_STR),
                        pExpr("flat", "gui.dndmod.studio.p.flat"),
                        pInt("upcastDice", "gui.dndmod.studio.p.upcast"),
                        pBool("addSpellMod", "gui.dndmod.studio.p.mod")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_HEAL)
                        .param("dice", "1").param("sides", "8").param("flat", "0")
                        .param("upcastDice", "1").param("addSpellMod", "true")));

        reg(new BlockMeta(ScriptBlock.EFF_TEMP_HP, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_temp_hp",
                List.of(
                        pExpr("dice", "gui.dndmod.studio.p.dice"),
                        pEnum("sides", "gui.dndmod.studio.p.sides", HEAL_DICE_STR),
                        pExpr("flat", "gui.dndmod.studio.p.flat"),
                        pInt("upcastDice", "gui.dndmod.studio.p.upcast")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_TEMP_HP)
                        .param("dice", "1").param("sides", "4").param("flat", "4").param("upcastDice", "0")));

        reg(new BlockMeta(ScriptBlock.EFF_APPLY_STATUS, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_apply_status",
                List.of(
                        pEnum("effectId", "gui.dndmod.studio.p.effect", STATUS_PRESETS),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pInt("amplifier", "gui.dndmod.studio.p.amp"),
                        pBool("showIcon", "gui.dndmod.studio.p.show_icon"),
                        pEnum("saveEndOfTurn", "gui.dndmod.studio.p.save_end", SAVE_STATS_OR_NONE),
                        pBool("breakOnDamage", "gui.dndmod.studio.p.break_dmg"),
                        pBool("breakOnAction", "gui.dndmod.studio.p.break_on_action")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_APPLY_STATUS)
                        .param("effectId", "minecraft:slowness").param("seconds", "10")
                        .param("amplifier", "0").param("showIcon", "true")
                        .param("saveEndOfTurn", "NONE").param("breakOnDamage", "false")
                        .param("breakOnAction", "false")));

        reg(new BlockMeta(ScriptBlock.EFF_REMOVE_STATUS, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_remove_status",
                List.of(
                        pBool("removeAllHarmful", "gui.dndmod.studio.p.all_harmful"),
                        pText("effectId", "gui.dndmod.studio.p.effect")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_REMOVE_STATUS)
                        .param("removeAllHarmful", "true").param("effectId", "")));

        // 5 раздельных боевых баффов (каждый свой C-блок)
        reg(new BlockMeta(ScriptBlock.EFF_AC_BONUS, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_ac_bonus",
                List.of(
                        pExpr("value", "gui.dndmod.studio.p.value"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_AC_BONUS).param("value", "2").param("seconds", "10")));

        reg(new BlockMeta(ScriptBlock.EFF_RESISTANCE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_resistance",
                List.of(
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES_WITH_ALL),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_RESISTANCE).param("damageType", "FIRE").param("seconds", "60")));

        reg(new BlockMeta(ScriptBlock.EFF_VULNERABILITY, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_vulnerability",
                List.of(
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES_WITH_ALL),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_VULNERABILITY).param("damageType", "FIRE").param("seconds", "20")));

        reg(new BlockMeta(ScriptBlock.EFF_IMMUNITY, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_immunity",
                List.of(
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES_WITH_ALL),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_IMMUNITY).param("damageType", "POISON").param("seconds", "60")));

        reg(new BlockMeta(ScriptBlock.EFF_ADVANTAGE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_advantage",
                List.of(
                        pEnum("advantageMode", "gui.dndmod.studio.p.adv", SpellEditorPresets.ADVANTAGE_MODES),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pBool("consumeOnUse", "gui.dndmod.studio.p.consume")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_ADVANTAGE)
                        .param("advantageMode", "ATTACK_ADV").param("seconds", "10").param("consumeOnUse", "false")));

        // Новые утилитарные эффекты (убирают built-in logic!)
        reg(new BlockMeta(ScriptBlock.EFF_SCALE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_scale",
                List.of(
                        pDouble("scale", "gui.dndmod.studio.p.scale"),
                        pDouble("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_SCALE).param("scale", "1.5").param("seconds", "60")));

        reg(new BlockMeta(ScriptBlock.EFF_SPECIAL_MOVEMENT, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_special_movement",
                List.of(
                        pEnum("mode", "gui.dndmod.studio.p.move", SPECIAL_MOVES),
                        pDouble("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_SPECIAL_MOVEMENT).param("mode", "SPIDER_CLIMB").param("seconds", "60")));

        reg(new BlockMeta(ScriptBlock.EFF_WORLD_UTILITY, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_world_utility",
                List.of(
                        pEnum("action", "gui.dndmod.studio.p.action", WORLD_ACTIONS),
                        pDouble("seconds", "gui.dndmod.studio.p.seconds"),
                        pInt("amount", "gui.dndmod.studio.p.amount")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_WORLD_UTILITY)
                        .param("action", "REPAIR_HAND").param("seconds", "10").param("amount", "25")));

        // Legacy generic combat buff fallback
        reg(new BlockMeta(ScriptBlock.EFF_COMBAT_BUFF, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_combat_buff",
                List.of(
                        pEnum("buffType", "gui.dndmod.studio.p.buff", BUFF_TYPES),
                        pInt("value", "gui.dndmod.studio.p.value"),
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES_WITH_ALL),
                        pEnum("advantageMode", "gui.dndmod.studio.p.adv", SpellEditorPresets.ADVANTAGE_MODES),
                        pDouble("seconds", "gui.dndmod.studio.p.seconds"),
                        pBool("consumeOnUse", "gui.dndmod.studio.p.consume")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_COMBAT_BUFF)
                        .param("buffType", "AC_BONUS").param("value", "2").param("damageType", "ALL")
                        .param("advantageMode", "ATTACK_ADV").param("seconds", "10").param("consumeOnUse", "false")));

        reg(new BlockMeta(ScriptBlock.EFF_MARK, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_mark",
                List.of(
                        pInt("dice", "gui.dndmod.studio.p.dice"),
                        pEnum("sides", "gui.dndmod.studio.p.sides", HEAL_DICE_STR),
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES),
                        pDouble("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_MARK)
                        .param("dice", "1").param("sides", "6").param("damageType", "FORCE").param("seconds", "60")));

        reg(new BlockMeta(ScriptBlock.EFF_MOVE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_move",
                List.of(
                        pEnum("moveType", "gui.dndmod.studio.p.move", MOVE_TYPES),
                        pDouble("strength", "gui.dndmod.studio.p.strength"),
                        pDouble("vertical", "gui.dndmod.studio.p.vertical")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_MOVE)
                        .param("moveType", "KNOCKBACK").param("strength", "1.2").param("vertical", "0.25")));

        reg(new BlockMeta(ScriptBlock.EFF_SPAWN_MOB, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_spawn_mob",
                List.of(
                        pText("entityId", "gui.dndmod.studio.p.entity"),
                        pExpr("count", "gui.dndmod.studio.p.count"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pExpr("maxHp", "gui.dndmod.studio.p.max_hp"),
                        pExpr("ac", "gui.dndmod.studio.p.ac"),
                        pExpr("attackDmg", "gui.dndmod.studio.p.atk_dmg"),
                        pDouble("speed", "gui.dndmod.studio.p.speed"),
                        pDouble("scale", "gui.dndmod.studio.p.scale")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_SPAWN_MOB)
                        .param("entityId", "minecraft:wolf").param("count", "1").param("seconds", "60")
                        .param("maxHp", "0").param("ac", "0").param("attackDmg", "0")
                        .param("speed", "0").param("scale", "1.0")
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_BEHAVIOR).param("behavior", "ALLY"))));

        reg(new BlockMeta(ScriptBlock.EFF_TRANSFORM, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_transform",
                List.of(
                        pEnum("formId", "gui.dndmod.studio.p.form", TRANSFORM_FORMS),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pExpr("hpOverride", "gui.dndmod.studio.p.hp_override")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_TRANSFORM)
                        .param("formId", "sheep").param("seconds", "60").param("hpOverride", "0")));

        reg(new BlockMeta(ScriptBlock.EFF_HP_POOL_AFFECT, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_hp_pool_affect",
                List.of(
                        pExpr("dice", "gui.dndmod.studio.p.dice"),
                        pEnum("sides", "gui.dndmod.studio.p.sides", DICE_STR),
                        pExpr("flat", "gui.dndmod.studio.p.flat"),
                        pExpr("radiusFeet", "gui.dndmod.studio.p.radius"),
                        pExpr("maxHpEach", "gui.dndmod.studio.p.max_each")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_HP_POOL_AFFECT)
                        .param("dice", "5").param("sides", "8").param("flat", "0")
                        .param("radiusFeet", "20").param("maxHpEach", "0")));

        reg(new BlockMeta(ScriptBlock.EFF_CONTROL_AI, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_control_ai",
                List.of(
                        pEnum("command", "gui.dndmod.studio.p.action", AI_COMMANDS),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pBool("breakOnDamage", "gui.dndmod.studio.p.break_dmg")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_CONTROL_AI)
                        .param("command", "FLEE").param("seconds", "60").param("breakOnDamage", "true")));

        reg(new BlockMeta(ScriptBlock.EFF_RESTORE_RESOURCE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_restore_resource",
                List.of(),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_RESTORE_RESOURCE)
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_SPELL_SLOT).param("level", "1"))));

        reg(new BlockMeta(ScriptBlock.EFF_LIGHT, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_light",
                List.of(pExpr("seconds", "gui.dndmod.studio.p.seconds")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_LIGHT).param("seconds", "10")));

        reg(new BlockMeta(ScriptBlock.EFF_ROLL_BONUS, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_roll_bonus",
                List.of(
                        pEnum("scope", "gui.dndmod.studio.p.scope", ROLL_BONUS_SCOPES),
                        pEnum("sign", "gui.dndmod.studio.p.sign", ROLL_SIGNS),
                        pExpr("dice", "gui.dndmod.studio.p.dice"),
                        pEnum("sides", "gui.dndmod.studio.p.sides", DICE_STR),
                        pExpr("flat", "gui.dndmod.studio.p.flat"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pBool("consumeOnUse", "gui.dndmod.studio.p.consume")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_ROLL_BONUS)
                        .param("scope", "ATTACK").param("sign", "BONUS")
                        .param("dice", "1").param("sides", "4").param("flat", "0")
                        .param("seconds", "60").param("consumeOnUse", "false")));

        reg(new BlockMeta(ScriptBlock.EFF_CREATE_ZONE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_create_zone",
                List.of(
                        pEnum("shape", "gui.dndmod.studio.p.shape", ZONE_SHAPES),
                        pExpr("radiusFeet", "gui.dndmod.studio.p.radius"),
                        pExpr("heightFeet", "gui.dndmod.studio.p.height_ft"),
                        pExpr("tickSec", "gui.dndmod.studio.p.tick_sec"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pBool("followCaster", "gui.dndmod.studio.p.follow")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_CREATE_ZONE)
                        .param("shape", "CYLINDER").param("radiusFeet", "10").param("heightFeet", "15")
                        .param("tickSec", "1.0").param("seconds", "30").param("followCaster", "false")));

        reg(new BlockMeta(ScriptBlock.EFF_WALL, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_wall",
                List.of(
                        pEnum("wallType", "gui.dndmod.studio.p.wall_type", WALL_TYPES),
                        pExpr("length", "gui.dndmod.studio.p.length"),
                        pExpr("height", "gui.dndmod.studio.p.height"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pExpr("dice", "gui.dndmod.studio.p.dice"),
                        pEnum("sides", "gui.dndmod.studio.p.sides", DICE_STR),
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES)
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_WALL)
                        .param("wallType", "FIRE").param("length", "9").param("height", "3")
                        .param("seconds", "30").param("dice", "3").param("sides", "8").param("damageType", "FIRE")));

        reg(new BlockMeta(ScriptBlock.EFF_DIFFICULT_TERRAIN, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_difficult_terrain",
                List.of(
                        pEnum("terrainType", "gui.dndmod.studio.p.terrain_type", TERRAIN_TYPES),
                        pExpr("radiusFeet", "gui.dndmod.studio.p.radius"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pExpr("moveDice", "gui.dndmod.studio.p.dice"),
                        pEnum("moveSides", "gui.dndmod.studio.p.sides", DICE_STR),
                        pEnum("damageType", "gui.dndmod.studio.p.dmg_type", SpellEditorPresets.DAMAGE_TYPES)
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_DIFFICULT_TERRAIN)
                        .param("terrainType", "WEB").param("radiusFeet", "15").param("seconds", "60")
                        .param("moveDice", "2").param("moveSides", "4").param("damageType", "PIERCING")));

        reg(new BlockMeta(ScriptBlock.EFF_DARKNESS_FOG, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_darkness_fog",
                List.of(
                        pEnum("cloudType", "gui.dndmod.studio.p.cloud_type", CLOUD_TYPES),
                        pExpr("radiusFeet", "gui.dndmod.studio.p.radius"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_DARKNESS_FOG)
                        .param("cloudType", "DARKNESS").param("radiusFeet", "15").param("seconds", "60")));

        reg(new BlockMeta(ScriptBlock.EFF_SILENCE_ZONE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_silence_zone",
                List.of(
                        pExpr("radiusFeet", "gui.dndmod.studio.p.radius"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_SILENCE_ZONE)
                        .param("radiusFeet", "20").param("seconds", "60")));

        reg(new BlockMeta(ScriptBlock.EFF_FLIGHT, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_flight",
                List.of(
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pExpr("speed", "gui.dndmod.studio.p.speed")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_FLIGHT)
                        .param("seconds", "60").param("speed", "0.06")));

        reg(new BlockMeta(ScriptBlock.EFF_DISPEL_MAGIC, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_dispel_magic",
                List.of(
                        pExpr("powerLevel", "gui.dndmod.studio.p.power_lvl"),
                        pExpr("radiusFeet", "gui.dndmod.studio.p.radius")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_DISPEL_MAGIC)
                        .param("powerLevel", "3").param("radiusFeet", "10")));

        reg(new BlockMeta(ScriptBlock.EFF_REVIVIFY, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_revivify",
                List.of(pExpr("healHp", "gui.dndmod.studio.p.heal_hp")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_REVIVIFY).param("healHp", "1")));

        reg(new BlockMeta(ScriptBlock.EFF_WEAPON_BOND, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_weapon_bond",
                List.of(pEnum("mode", "gui.dndmod.studio.p.bond_mode", List.of("AUTO", "BIND_ONLY", "SUMMON_ONLY"))),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_WEAPON_BOND).param("mode", "AUTO")));

        reg(new BlockMeta(ScriptBlock.EFF_CONJURE_ITEM, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_conjure_item",
                List.of(
                        pText("itemId", "gui.dndmod.studio.p.item"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pExpr("lightLevel", "gui.dndmod.studio.p.light_level"),
                        pBool("vanishOnDrop", "gui.dndmod.studio.p.vanish_on_drop"),
                        pBool("spectralTint", "gui.dndmod.studio.p.spectral_tint")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_CONJURE_ITEM)
                        .param("itemId", "minecraft:flint_and_steel")
                        .param("seconds", "60")
                        .param("lightLevel", "6")
                        .param("vanishOnDrop", "true")
                        .param("spectralTint", "true")));

        reg(new BlockMeta(ScriptBlock.EFF_HYPNOTIC_GAZE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_hypnotic_gaze",
                List.of(
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pExpr("maxDistBlocks", "gui.dndmod.studio.p.max_dist")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_HYPNOTIC_GAZE)
                        .param("seconds", "12")
                        .param("maxDistBlocks", "5")));

        reg(new BlockMeta(ScriptBlock.EFF_REDIRECT_ATTACK, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_redirect_attack",
                List.of(pExpr("maxRangeBlocks", "gui.dndmod.studio.p.max_dist")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_REDIRECT_ATTACK)
                        .param("maxRangeBlocks", "15")));

        reg(new BlockMeta(ScriptBlock.EFF_ILLUSORY_SELF, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_illusory_self",
                List.of(),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_ILLUSORY_SELF)));

        reg(new BlockMeta(ScriptBlock.EFF_TRANSMUTERS_STONE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_transmuters_stone",
                List.of(pEnum("benefit", "gui.dndmod.studio.p.stone_benefit",
                        List.of("DARKVISION", "SPEED", "CON_SAVE", "RESISTANCE"))),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_TRANSMUTERS_STONE)
                        .param("benefit", "DARKVISION")));

        reg(new BlockMeta(ScriptBlock.EFF_SOUND_LURE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_sound_lure",
                List.of(
                        pText("entityId", "gui.dndmod.studio.p.entity"),
                        pExpr("radiusFeet", "gui.dndmod.studio.p.radius"),
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pDouble("pulseSeconds", "gui.dndmod.studio.p.pulse_sec"),
                        pEnum("soundId", "gui.dndmod.studio.p.sound", SOUND_PRESETS),
                        pInt("maxActive", "gui.dndmod.studio.p.max_active"),
                        pBool("stationary", "gui.dndmod.studio.p.stationary"),
                        pBool("requiresHearing", "gui.dndmod.studio.p.req_hearing")
                ),
                List.of(), true,
                () -> ScriptBlock.of(ScriptBlock.EFF_SOUND_LURE)
                        .param("entityId", "minecraft:cat")
                        .param("radiusFeet", "48")
                        .param("seconds", "60")
                        .param("pulseSeconds", "2.5")
                        .param("soundId", "minecraft:entity.cat.ambient")
                        .param("maxActive", "1")
                        .param("stationary", "true")
                        .param("requiresHearing", "true")));

        reg(new BlockMeta(ScriptBlock.EFF_BEAST_SENSE, PaletteCategory.EFFECTS, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.eff_beast_sense",
                List.of(
                        pExpr("seconds", "gui.dndmod.studio.p.seconds"),
                        pEnum("targetFilter", "gui.dndmod.studio.p.beast_filter",
                                List.of("WILLING_BEAST_OR_DRUID", "ANY_ALLY", "ANY_CREATURE")),
                        pBool("blindDeafenCaster", "gui.dndmod.studio.p.blind_deafen_caster"),
                        pBool("mirrorSenses", "gui.dndmod.studio.p.mirror_senses")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_BEAST_SENSE)
                        .param("seconds", "3600")
                        .param("targetFilter", "WILLING_BEAST_OR_DRUID")
                        .param("blindDeafenCaster", "true")
                        .param("mirrorSenses", "true")));

        // Fallback metadata only (not shown in palette)
        reg(new BlockMeta(ScriptBlock.EFF_BUILTIN, PaletteCategory.EFFECTS, BlockShape.STACK,
                "gui.dndmod.studio.blk.eff_builtin",
                List.of(pText("handler", "gui.dndmod.studio.p.handler")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.EFF_BUILTIN).param("handler", "")));

        // --- Sound (C-BLOCK + 6 модульных аудио-эффектов!) ---
        reg(new BlockMeta(ScriptBlock.SFX_PLAY, PaletteCategory.SOUND, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.sfx_play",
                List.of(
                        pEnum("soundId", "gui.dndmod.studio.p.sound", SOUND_PRESETS),
                        pDouble("volume", "gui.dndmod.studio.p.volume"),
                        pDouble("pitch", "gui.dndmod.studio.p.pitch"),
                        pEnum("anchor", "gui.dndmod.studio.p.anchor", ANCHORS)
                ),
                List.of(),
                true,
                () -> ScriptBlock.of(ScriptBlock.SFX_PLAY)
                        .param("soundId", "minecraft:entity.evoker.cast_spell")
                        .param("volume", "1.0").param("pitch", "1.0").param("anchor", "CASTER")));

        reg(new BlockMeta(ScriptBlock.SFX_FX_ECHO, PaletteCategory.SOUND, BlockShape.PILL,
                "gui.dndmod.studio.blk.sfx_fx_echo",
                List.of(
                        pInt("count", "gui.dndmod.studio.p.count"),
                        pDouble("delay", "gui.dndmod.studio.p.echo_delay"),
                        pDouble("decay", "gui.dndmod.studio.p.decay")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.SFX_FX_ECHO).param("count", "2").param("delay", "0.25").param("decay", "0.65")));

        reg(new BlockMeta(ScriptBlock.SFX_FX_REVERB, PaletteCategory.SOUND, BlockShape.PILL,
                "gui.dndmod.studio.blk.sfx_fx_reverb",
                List.of(
                        pEnum("room", "gui.dndmod.studio.p.room", REVERB_ROOMS),
                        pDouble("wet", "gui.dndmod.studio.p.wet")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.SFX_FX_REVERB).param("room", "HALL").param("wet", "0.5")));

        reg(new BlockMeta(ScriptBlock.SFX_FX_MUFFLE, PaletteCategory.SOUND, BlockShape.PILL,
                "gui.dndmod.studio.blk.sfx_fx_muffle",
                List.of(pDouble("amount", "gui.dndmod.studio.p.amount")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.SFX_FX_MUFFLE).param("amount", "0.5")));

        reg(new BlockMeta(ScriptBlock.SFX_FX_DISTORT, PaletteCategory.SOUND, BlockShape.PILL,
                "gui.dndmod.studio.blk.sfx_fx_distort",
                List.of(pInt("drive", "gui.dndmod.studio.p.drive")),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.SFX_FX_DISTORT).param("drive", "2")));

        reg(new BlockMeta(ScriptBlock.SFX_FX_FLANGER, PaletteCategory.SOUND, BlockShape.PILL,
                "gui.dndmod.studio.blk.sfx_fx_flanger",
                List.of(
                        pDouble("depth", "gui.dndmod.studio.p.depth"),
                        pInt("steps", "gui.dndmod.studio.p.steps")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.SFX_FX_FLANGER).param("depth", "0.15").param("steps", "4")));

        reg(new BlockMeta(ScriptBlock.SFX_FX_PITCH_SHIFT, PaletteCategory.SOUND, BlockShape.PILL,
                "gui.dndmod.studio.blk.sfx_fx_pitch_shift",
                List.of(
                        pDouble("pitchStart", "gui.dndmod.studio.p.pitch"),
                        pDouble("pitchEnd", "gui.dndmod.studio.p.pitch_end"),
                        pInt("steps", "gui.dndmod.studio.p.steps")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.SFX_FX_PITCH_SHIFT).param("pitchStart", "1.2").param("pitchEnd", "0.7").param("steps", "3")));

        // --- VFX (C-BLOCK + 5 модульных визуальных эффектов!) ---
        reg(new BlockMeta(ScriptBlock.VFX_EMIT, PaletteCategory.VFX, BlockShape.C_BLOCK,
                "gui.dndmod.studio.blk.vfx_emit",
                List.of(
                        pEnum("shape", "gui.dndmod.studio.p.shape", VFX_SHAPES),
                        pInt("count", "gui.dndmod.studio.p.count"),
                        pDouble("spread", "gui.dndmod.studio.p.spread"),
                        pDouble("speed", "gui.dndmod.studio.p.speed"),
                        pDouble("radius", "gui.dndmod.studio.p.radius"),
                        pEnum("anchor", "gui.dndmod.studio.p.anchor", ANCHORS)
                ),
                List.of(),
                false,
                () -> ScriptBlock.of(ScriptBlock.VFX_EMIT)
                        .param("shape", "BURST").param("count", "20").param("spread", "0.4")
                        .param("speed", "0.05").param("radius", "2.5").param("anchor", "TARGET")
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_PARTICLE).param("particleId", "minecraft:flame"))));

        reg(new BlockMeta(ScriptBlock.VFX_FX_COLOR_GRADIENT, PaletteCategory.VFX, BlockShape.PILL,
                "gui.dndmod.studio.blk.vfx_fx_gradient",
                List.of(pEnum("palette", "gui.dndmod.studio.p.palette", GRAD_PALETTES)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.VFX_FX_COLOR_GRADIENT).param("palette", "FIRE")));

        reg(new BlockMeta(ScriptBlock.VFX_FX_ORBIT, PaletteCategory.VFX, BlockShape.PILL,
                "gui.dndmod.studio.blk.vfx_fx_orbit",
                List.of(
                        pInt("turns", "gui.dndmod.studio.p.turns"),
                        pDouble("height", "gui.dndmod.studio.p.height"),
                        pInt("waves", "gui.dndmod.studio.p.waves")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.VFX_FX_ORBIT).param("turns", "2").param("height", "2.2").param("waves", "3")));

        reg(new BlockMeta(ScriptBlock.VFX_FX_PULSE, PaletteCategory.VFX, BlockShape.PILL,
                "gui.dndmod.studio.blk.vfx_fx_pulse",
                List.of(
                        pInt("waves", "gui.dndmod.studio.p.waves"),
                        pDouble("delay", "gui.dndmod.studio.p.echo_delay"),
                        pDouble("expand", "gui.dndmod.studio.p.expand")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.VFX_FX_PULSE).param("waves", "3").param("delay", "0.25").param("expand", "0.8")));

        reg(new BlockMeta(ScriptBlock.VFX_FX_TRAIL, PaletteCategory.VFX, BlockShape.PILL,
                "gui.dndmod.studio.blk.vfx_fx_trail",
                List.of(
                        pInt("length", "gui.dndmod.studio.p.length"),
                        pInt("density", "gui.dndmod.studio.p.density")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.VFX_FX_TRAIL).param("length", "6").param("density", "12")));

        reg(new BlockMeta(ScriptBlock.VFX_FX_GRAVITY, PaletteCategory.VFX, BlockShape.PILL,
                "gui.dndmod.studio.blk.vfx_fx_gravity",
                List.of(
                        pDouble("lift", "gui.dndmod.studio.p.lift"),
                        pDouble("spread", "gui.dndmod.studio.p.spread")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.VFX_FX_GRAVITY).param("lift", "0.12").param("spread", "0.4")));

        // --- Universal Tags ---
        reg(new BlockMeta(ScriptBlock.TAG_TARGET, PaletteCategory.TARGET, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_target",
                List.of(
                        pEnum("mode", "gui.dndmod.studio.p.mode", TARGET_MODES),
                        pExpr("rangeFeet", "gui.dndmod.studio.p.range"),
                        pEnum("aoeShape", "gui.dndmod.studio.p.shape", AOE_SHAPES),
                        pExpr("aoeSizeFeet", "gui.dndmod.studio.p.size"),
                        pExpr("aoeWidthFeet", "gui.dndmod.studio.p.width"),
                        pExpr("aoeHeightFeet", "gui.dndmod.studio.p.height"),
                        pDouble("aoeAngleDeg", "gui.dndmod.studio.p.angle"),
                        pExpr("maxTargets", "gui.dndmod.studio.p.max"),
                        pBool("includeCaster", "gui.dndmod.studio.p.self")
                ),
                List.of(new SocketDef("behavior", "gui.dndmod.studio.sock.behavior",
                        Set.of(ScriptBlock.TAG_BEHAVIOR), false)),
                false,
                () -> ScriptBlock.of(ScriptBlock.TAG_TARGET)
                        .param("mode", "SELECTED").param("rangeFeet", "60")
                        .param("aoeShape", "NONE").param("aoeSizeFeet", "0")
                        .param("aoeWidthFeet", "6").param("aoeHeightFeet", "15").param("aoeAngleDeg", "30")
                        .param("maxTargets", "1").param("includeCaster", "false")));

        reg(new BlockMeta(ScriptBlock.TAG_BEHAVIOR, PaletteCategory.TAGS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_behavior",
                List.of(pEnum("behavior", "gui.dndmod.studio.p.behavior", BEHAVIORS)),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_BEHAVIOR).param("behavior", "HOSTILE")));

        reg(new BlockMeta(ScriptBlock.TAG_ITEM, PaletteCategory.TAGS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_item",
                List.of(
                        pText("itemId", "gui.dndmod.studio.p.item"),
                        pInt("count", "gui.dndmod.studio.p.count")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_ITEM).param("itemId", "minecraft:diamond").param("count", "1")));

        reg(new BlockMeta(ScriptBlock.TAG_PARTICLE, PaletteCategory.VFX, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_particle",
                List.of(
                        pEnum("particleId", "gui.dndmod.studio.p.particle", SpellEditorPresets.PARTICLE_PRESETS),
                        pDouble("dustR", "gui.dndmod.studio.p.r"),
                        pDouble("dustG", "gui.dndmod.studio.p.g"),
                        pDouble("dustB", "gui.dndmod.studio.p.b"),
                        pDouble("dustScale", "gui.dndmod.studio.p.scale")
                ),
                List.of(), false,
                () -> ScriptBlock.of(ScriptBlock.TAG_PARTICLE)
                        .param("particleId", "minecraft:flame")
                        .param("dustR", "1.0").param("dustG", "0.4").param("dustB", "0.1").param("dustScale", "1.0")));

        reg(new BlockMeta(ScriptBlock.TAG_LIST, PaletteCategory.TAGS, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_list",
                List.of(), List.of(), false, () -> ScriptBlock.of(ScriptBlock.TAG_LIST)));

        buildPalettes();
    }

    private static void regResource(String type, String titleKey) {
        reg(new BlockMeta(type, PaletteCategory.COMPONENTS, BlockShape.PILL,
                titleKey,
                List.of(pExpr("amount", "gui.dndmod.studio.p.amount")),
                List.of(), false,
                () -> ScriptBlock.of(type).param("amount", "1")));
    }

    private static void buildPalettes() {
        for (PaletteCategory c : PaletteCategory.values()) {
            PALETTES.put(c, new ArrayList<>());
        }

        // FLOW (включая И If, И If/Else!)
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_REPEAT, "gui.dndmod.studio.blk.flow_repeat", "C");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_WHILE, "gui.dndmod.studio.blk.flow_while", "C");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_WAIT, "gui.dndmod.studio.blk.flow_wait", "1.0s");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_IF, "gui.dndmod.studio.blk.flow_if", "if");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_IF_ELSE, "gui.dndmod.studio.blk.flow_if_else", "if/else");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_ON_EVENT, "gui.dndmod.studio.blk.flow_on_event", "event");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_ON_RECAST, "gui.dndmod.studio.blk.flow_on_recast", "recast");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_ZONE_EVENT, "gui.dndmod.studio.blk.flow_zone_event", "zoneEv");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_EMIT_SIGNAL, "gui.dndmod.studio.blk.flow_emit_signal", "->");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_ON_SIGNAL, "gui.dndmod.studio.blk.flow_on_signal", "<-");
        addItem(PaletteCategory.FLOW, ScriptBlock.FLOW_SET_VAR, "gui.dndmod.studio.blk.flow_set_var", "x=1");

        // COMPONENTS + МЕТАДАННЫЕ + ВСЕ ОТДЕЛЬНЫЕ РЕСУРСЫ
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.COMPONENTS, "gui.dndmod.studio.blk.components", "C");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_SPELL_SLOT, "gui.dndmod.studio.blk.tag_spell_slot", "L1-5");
        addPreset(PaletteCategory.COMPONENTS, "cast_action", BlockShape.PILL, "gui.dndmod.studio.blk.tag_cast_time", "ACTION", ScriptBlock.TAG_CAST_TIME,
                () -> ScriptBlock.of(ScriptBlock.TAG_CAST_TIME).param("castTime", "ACTION"));
        addPreset(PaletteCategory.COMPONENTS, "cast_bonus", BlockShape.PILL, "gui.dndmod.studio.blk.tag_cast_time", "BONUS", ScriptBlock.TAG_CAST_TIME,
                () -> ScriptBlock.of(ScriptBlock.TAG_CAST_TIME).param("castTime", "BONUS_ACTION"));
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_SCHOOL, "gui.dndmod.studio.blk.tag_school", "school");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_CLASS, "gui.dndmod.studio.blk.tag_class", "class");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_SUBCLASS, "gui.dndmod.studio.blk.tag_subclass", "sub");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_RACE, "gui.dndmod.studio.blk.tag_race", "race");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_SUBRACE, "gui.dndmod.studio.blk.tag_subrace", "subR");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_DRAGON_ANCESTRY, "gui.dndmod.studio.blk.tag_dragon_ancestry", "drgn");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_SUBCLASS_OPTION, "gui.dndmod.studio.blk.tag_subclass_option", "opt");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_CASTING_STAT, "gui.dndmod.studio.blk.tag_casting_stat", "stat");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_CUSTOM_POOL, "gui.dndmod.studio.blk.tag_custom_pool", "pool");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_CAST_OPTION, "gui.dndmod.studio.blk.tag_cast_option", "opt");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_MIN_LEVEL, "gui.dndmod.studio.blk.tag_min_level", "minLv");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_AUTO_KNOWN, "gui.dndmod.studio.blk.tag_auto_known", "auto");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_ABILITY_KIND, "gui.dndmod.studio.blk.tag_ability_kind", "kind");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_VERBAL, "gui.dndmod.studio.blk.tag_verbal", "V");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_SOMATIC, "gui.dndmod.studio.blk.tag_somatic", "S");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_CONCENTRATION, "gui.dndmod.studio.blk.tag_concentration", "C");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_RITUAL, "gui.dndmod.studio.blk.tag_ritual", "R");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_REQUIRES_SIGHT, "gui.dndmod.studio.blk.tag_requires_sight", "eye");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_MATERIAL_OPTIONAL, "gui.dndmod.studio.blk.tag_material_optional", "M");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.TAG_MATERIAL_CONSUMED, "gui.dndmod.studio.blk.tag_material_consumed", "M*");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_CHANNEL_DIVINITY, "gui.dndmod.studio.blk.res_channel_divinity", "CD");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_SUPERIORITY_DIE, "gui.dndmod.studio.blk.res_superiority_die", "d8");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_RAGE, "gui.dndmod.studio.blk.res_rage", "rage");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_WILD_SHAPE, "gui.dndmod.studio.blk.res_wild_shape", "wild");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_SORCERY_POINTS, "gui.dndmod.studio.blk.res_sorcery_points", "SP");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_BARDIC_INSPIRATION, "gui.dndmod.studio.blk.res_bardic_inspiration", "BI");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_LAY_ON_HANDS, "gui.dndmod.studio.blk.res_lay_on_hands", "LoH");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_HP, "gui.dndmod.studio.blk.res_hp", "HP");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_HUNGER, "gui.dndmod.studio.blk.res_hunger", "food");
        addItem(PaletteCategory.COMPONENTS, ScriptBlock.RES_CLASS_GENERIC, "gui.dndmod.studio.blk.res_class_generic", "res");

        // TARGET
        addTargetPreset("tgt_selected", "SELECTED", "60", false);
        addTargetPreset("tgt_event", "EVENT_TARGET", "0", false);
        addTargetPreset("tgt_self", "SELF", "0", true);
        addTargetPreset("tgt_raycast", "RAYCAST", "90", false);
        addTargetPreset("tgt_point", "POINT", "60", false);
        addTargetPreset("tgt_aoe_self", "AOE_SELF", "0", false);
        addTargetPreset("tgt_aoe_point", "AOE_POINT", "90", false);
        addTargetPreset("tgt_held", "HELD_ITEM", "0", true);

        // CHECKS + 8 ОТДЕЛЬНЫХ ГЕКС-УСЛОВИЙ
        addItem(PaletteCategory.CHECKS, ScriptBlock.CHECK_SPELL_ATTACK, "gui.dndmod.studio.blk.check_spell_attack", "d20");
        addItem(PaletteCategory.CHECKS, ScriptBlock.CHECK_SAVING_THROW, "gui.dndmod.studio.blk.check_saving_throw", "DC");
        addItem(PaletteCategory.CHECKS, ScriptBlock.CHECK_SKILL, "gui.dndmod.studio.blk.check_skill", "skill");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_TARGET_BEHAVIOR, "gui.dndmod.studio.blk.cond_target_behavior", "tag?");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_HAS_ITEM, "gui.dndmod.studio.blk.cond_has_item", "item?");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_HAS_RESOURCE, "gui.dndmod.studio.blk.cond_has_resource", "res?");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_HP_BELOW, "gui.dndmod.studio.blk.cond_hp_below", "HP<%");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_VAR_COMPARE, "gui.dndmod.studio.blk.cond_var_compare", "x>0");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_IS_SNEAKING, "gui.dndmod.studio.blk.cond_is_sneaking", "shift?");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_IS_NIGHT, "gui.dndmod.studio.blk.cond_is_night", "night?");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_IS_CRIT, "gui.dndmod.studio.blk.cond_is_crit", "crit?");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_CHOSEN_OPTION, "gui.dndmod.studio.blk.cond_chosen_option", "opt?");
        addItem(PaletteCategory.CHECKS, ScriptBlock.COND_TARGET_CAN_PERCEIVE, "gui.dndmod.studio.blk.cond_target_can_perceive", "see?");

        // EFFECTS (БЕЗ COMBAT_BUFF И БЕЗ BUILTIN — ВСЁ РАЗДЕЛЬНО!)
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_DAMAGE, "gui.dndmod.studio.blk.eff_damage", "HP-");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_HEAL, "gui.dndmod.studio.blk.eff_heal", "HP+");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_TEMP_HP, "gui.dndmod.studio.blk.eff_temp_hp", "THP");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_APPLY_STATUS, "gui.dndmod.studio.blk.eff_apply_status", "fx+");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_REMOVE_STATUS, "gui.dndmod.studio.blk.eff_remove_status", "fx-");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_AC_BONUS, "gui.dndmod.studio.blk.eff_ac_bonus", "+AC");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_RESISTANCE, "gui.dndmod.studio.blk.eff_resistance", "x0.5");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_VULNERABILITY, "gui.dndmod.studio.blk.eff_vulnerability", "x2");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_IMMUNITY, "gui.dndmod.studio.blk.eff_immunity", "x0");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_ADVANTAGE, "gui.dndmod.studio.blk.eff_advantage", "adv");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_SCALE, "gui.dndmod.studio.blk.eff_scale", "size");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_WORLD_UTILITY, "gui.dndmod.studio.blk.eff_world_utility", "util");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_MARK, "gui.dndmod.studio.blk.eff_mark", "mark");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_MOVE, "gui.dndmod.studio.blk.eff_move", "push");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_SPAWN_MOB, "gui.dndmod.studio.blk.eff_spawn_mob", "mob");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_TRANSFORM, "gui.dndmod.studio.blk.eff_transform", "form");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_HP_POOL_AFFECT, "gui.dndmod.studio.blk.eff_hp_pool_affect", "poolHP");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_CONTROL_AI, "gui.dndmod.studio.blk.eff_control_ai", "AI");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_RESTORE_RESOURCE, "gui.dndmod.studio.blk.eff_restore_resource", "+res");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_LIGHT, "gui.dndmod.studio.blk.eff_light", "lux");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_ROLL_BONUS, "gui.dndmod.studio.blk.eff_roll_bonus", "+1d4");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_CREATE_ZONE, "gui.dndmod.studio.blk.eff_create_zone", "zone");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_WALL, "gui.dndmod.studio.blk.eff_wall", "wall");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_DIFFICULT_TERRAIN, "gui.dndmod.studio.blk.eff_difficult_terrain", "web");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_DARKNESS_FOG, "gui.dndmod.studio.blk.eff_darkness_fog", "fog");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_SILENCE_ZONE, "gui.dndmod.studio.blk.eff_silence_zone", "mute");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_FLIGHT, "gui.dndmod.studio.blk.eff_flight", "fly");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_DISPEL_MAGIC, "gui.dndmod.studio.blk.eff_dispel_magic", "dispel");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_REVIVIFY, "gui.dndmod.studio.blk.eff_revivify", "revive");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_WEAPON_BOND, "gui.dndmod.studio.blk.eff_weapon_bond", "bond");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_BEAST_SENSE, "gui.dndmod.studio.blk.eff_beast_sense", "sense");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_CONJURE_ITEM, "gui.dndmod.studio.blk.eff_conjure_item", "item");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_HYPNOTIC_GAZE, "gui.dndmod.studio.blk.eff_hypnotic_gaze", "gaze");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_REDIRECT_ATTACK, "gui.dndmod.studio.blk.eff_redirect_attack", "redir");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_ILLUSORY_SELF, "gui.dndmod.studio.blk.eff_illusory_self", "ill");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_TRANSMUTERS_STONE, "gui.dndmod.studio.blk.eff_transmuters_stone", "stone");
        addItem(PaletteCategory.EFFECTS, ScriptBlock.EFF_SOUND_LURE, "gui.dndmod.studio.blk.eff_sound_lure", "lure");

        // SOUND
        addItem(PaletteCategory.SOUND, ScriptBlock.SFX_PLAY, "gui.dndmod.studio.blk.sfx_play", "sfx");
        addItem(PaletteCategory.SOUND, ScriptBlock.SFX_FX_ECHO, "gui.dndmod.studio.blk.sfx_fx_echo", "echo");
        addItem(PaletteCategory.SOUND, ScriptBlock.SFX_FX_REVERB, "gui.dndmod.studio.blk.sfx_fx_reverb", "rev");
        addItem(PaletteCategory.SOUND, ScriptBlock.SFX_FX_MUFFLE, "gui.dndmod.studio.blk.sfx_fx_muffle", "lpf");
        addItem(PaletteCategory.SOUND, ScriptBlock.SFX_FX_DISTORT, "gui.dndmod.studio.blk.sfx_fx_distort", "dist");
        addItem(PaletteCategory.SOUND, ScriptBlock.SFX_FX_FLANGER, "gui.dndmod.studio.blk.sfx_fx_flanger", "flg");
        addItem(PaletteCategory.SOUND, ScriptBlock.SFX_FX_PITCH_SHIFT, "gui.dndmod.studio.blk.sfx_fx_pitch_shift", "pitch");
        addItem(PaletteCategory.SOUND, ScriptBlock.FLOW_WAIT, "gui.dndmod.studio.blk.flow_wait", "0.5s");
        addItem(PaletteCategory.SOUND, ScriptBlock.FLOW_REPEAT, "gui.dndmod.studio.blk.flow_repeat", "C");
        addItem(PaletteCategory.SOUND, ScriptBlock.FLOW_ON_SIGNAL, "gui.dndmod.studio.blk.flow_on_signal", "<-");

        // VFX
        addItem(PaletteCategory.VFX, ScriptBlock.VFX_EMIT, "gui.dndmod.studio.blk.vfx_emit", "vfx");
        addItem(PaletteCategory.VFX, ScriptBlock.TAG_PARTICLE, "gui.dndmod.studio.blk.tag_particle", "pt");
        addItem(PaletteCategory.VFX, ScriptBlock.VFX_FX_COLOR_GRADIENT, "gui.dndmod.studio.blk.vfx_fx_gradient", "grad");
        addItem(PaletteCategory.VFX, ScriptBlock.VFX_FX_ORBIT, "gui.dndmod.studio.blk.vfx_fx_orbit", "orbit");
        addItem(PaletteCategory.VFX, ScriptBlock.VFX_FX_PULSE, "gui.dndmod.studio.blk.vfx_fx_pulse", "pulse");
        addItem(PaletteCategory.VFX, ScriptBlock.VFX_FX_TRAIL, "gui.dndmod.studio.blk.vfx_fx_trail", "trail");
        addItem(PaletteCategory.VFX, ScriptBlock.VFX_FX_GRAVITY, "gui.dndmod.studio.blk.vfx_fx_gravity", "grav");
        addItem(PaletteCategory.VFX, ScriptBlock.TAG_LIST, "gui.dndmod.studio.blk.tag_list", "[ ]");
        addItem(PaletteCategory.VFX, ScriptBlock.FLOW_WAIT, "gui.dndmod.studio.blk.flow_wait", "0.5s");
        addItem(PaletteCategory.VFX, ScriptBlock.FLOW_REPEAT, "gui.dndmod.studio.blk.flow_repeat", "C");
        addItem(PaletteCategory.VFX, ScriptBlock.FLOW_ON_SIGNAL, "gui.dndmod.studio.blk.flow_on_signal", "<-");

        // TAGS (переиспользуемые теги и ресурсы для Restore Resource / Conditions / Materials)
        addPreset(PaletteCategory.TAGS, "beh_hostile", BlockShape.PILL, "gui.dndmod.studio.blk.tag_behavior", "HOSTILE", ScriptBlock.TAG_BEHAVIOR,
                () -> ScriptBlock.of(ScriptBlock.TAG_BEHAVIOR).param("behavior", "HOSTILE"));
        addPreset(PaletteCategory.TAGS, "beh_ally", BlockShape.PILL, "gui.dndmod.studio.blk.tag_behavior", "ALLY", ScriptBlock.TAG_BEHAVIOR,
                () -> ScriptBlock.of(ScriptBlock.TAG_BEHAVIOR).param("behavior", "ALLY"));
        addPreset(PaletteCategory.TAGS, "beh_undead", BlockShape.PILL, "gui.dndmod.studio.blk.tag_behavior", "UNDEAD", ScriptBlock.TAG_BEHAVIOR,
                () -> ScriptBlock.of(ScriptBlock.TAG_BEHAVIOR).param("behavior", "UNDEAD"));
        addItem(PaletteCategory.TAGS, ScriptBlock.TAG_ITEM, "gui.dndmod.studio.blk.tag_item", "item");
        addItem(PaletteCategory.TAGS, ScriptBlock.TAG_PARTICLE, "gui.dndmod.studio.blk.tag_particle", "pt");
        addItem(PaletteCategory.TAGS, ScriptBlock.TAG_LIST, "gui.dndmod.studio.blk.tag_list", "[ ]");
        addItem(PaletteCategory.TAGS, ScriptBlock.TAG_SPELL_SLOT, "gui.dndmod.studio.blk.tag_spell_slot", "L1-5");
        addItem(PaletteCategory.TAGS, ScriptBlock.TAG_CUSTOM_POOL, "gui.dndmod.studio.blk.tag_custom_pool", "pool");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_CHANNEL_DIVINITY, "gui.dndmod.studio.blk.res_channel_divinity", "CD");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_SUPERIORITY_DIE, "gui.dndmod.studio.blk.res_superiority_die", "d8");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_RAGE, "gui.dndmod.studio.blk.res_rage", "rage");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_WILD_SHAPE, "gui.dndmod.studio.blk.res_wild_shape", "wild");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_SORCERY_POINTS, "gui.dndmod.studio.blk.res_sorcery_points", "SP");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_BARDIC_INSPIRATION, "gui.dndmod.studio.blk.res_bardic_inspiration", "BI");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_LAY_ON_HANDS, "gui.dndmod.studio.blk.res_lay_on_hands", "LoH");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_HP, "gui.dndmod.studio.blk.res_hp", "HP");
        addItem(PaletteCategory.TAGS, ScriptBlock.RES_HUNGER, "gui.dndmod.studio.blk.res_hunger", "food");
    }

    private static void addItem(PaletteCategory cat, String type, String titleKey, String subtitle) {
        BlockMeta meta = METAS.get(type);
        if (meta == null) return;
        PALETTES.get(cat).add(new PaletteItem(type.toLowerCase(Locale.ROOT), cat, meta.shape(), titleKey, subtitle, type, meta.factory()));
    }

    private static void addPreset(PaletteCategory cat, String id, BlockShape shape, String titleKey,
                                  String subtitle, String blockType, Supplier<ScriptBlock> factory) {
        PALETTES.get(cat).add(new PaletteItem(id, cat, shape, titleKey, subtitle, blockType, factory));
    }

    private static void addTargetPreset(String id, String mode, String rangeFeet, boolean includeCaster) {
        boolean isAoe = "AOE_SELF".equals(mode) || "AOE_POINT".equals(mode);
        PALETTES.get(PaletteCategory.TARGET).add(new PaletteItem(
                id, PaletteCategory.TARGET, BlockShape.PILL,
                "gui.dndmod.studio.blk.tag_target", mode, ScriptBlock.TAG_TARGET,
                () -> ScriptBlock.of(ScriptBlock.TAG_TARGET)
                        .param("mode", mode)
                        .param("rangeFeet", rangeFeet)
                        .param("aoeShape", isAoe ? "SPHERE" : "NONE")
                        .param("aoeSizeFeet", isAoe ? "15" : "0")
                        .param("aoeWidthFeet", "6")
                        .param("aoeHeightFeet", "15")
                        .param("aoeAngleDeg", "30")
                        .param("maxTargets", "1")
                        .param("includeCaster", String.valueOf(includeCaster))
        ));
    }

    private static void reg(BlockMeta meta) {
        METAS.put(meta.type(), meta);
    }

    private static BlockMeta simplePill(String type, PaletteCategory cat, String titleKey) {
        return new BlockMeta(type, cat, BlockShape.PILL, titleKey, List.of(), List.of(), false, () -> ScriptBlock.of(type));
    }

    private static ParamDef pEnum(String key, String labelKey, List<String> opts) {
        return new ParamDef(key, labelKey, ParamKind.ENUM, opts);
    }

    private static ParamDef pBool(String key, String labelKey) {
        return new ParamDef(key, labelKey, ParamKind.BOOL, List.of());
    }

    private static ParamDef pInt(String key, String labelKey) {
        return new ParamDef(key, labelKey, ParamKind.INT, List.of());
    }

    private static ParamDef pDouble(String key, String labelKey) {
        return new ParamDef(key, labelKey, ParamKind.DOUBLE, List.of());
    }

    private static ParamDef pExpr(String key, String labelKey) {
        return new ParamDef(key, labelKey, ParamKind.EXPR, List.of());
    }

    private static ParamDef pText(String key, String labelKey) {
        return new ParamDef(key, labelKey, ParamKind.TEXT, List.of());
    }

    public static BlockMeta getMeta(String type) {
        if (type == null) return null;
        return METAS.get(type.toUpperCase(Locale.ROOT));
    }

    public static List<PaletteItem> getPaletteForCategory(PaletteCategory cat) {
        return PALETTES.getOrDefault(cat, List.of());
    }

    public static boolean isPillType(String type) {
        BlockMeta m = getMeta(type);
        return m != null && (m.shape() == BlockShape.PILL || m.shape() == BlockShape.HEX_PILL);
    }

    public static boolean isTagContainerBlock(String type) {
        if (type == null) return false;
        String u = type.toUpperCase(Locale.ROOT);
        return ScriptBlock.COMPONENTS.equals(u)
                || ScriptBlock.TAG_MATERIAL_OPTIONAL.equals(u)
                || ScriptBlock.TAG_MATERIAL_CONSUMED.equals(u)
                || ScriptBlock.SFX_PLAY.equals(u)
                || ScriptBlock.VFX_EMIT.equals(u)
                || EFFECT_CONTAINER_TYPES.contains(u);
    }

    public static boolean canInsertInComponents(String type) {
        return type != null && COMPONENT_TAGS.contains(type.toUpperCase(Locale.ROOT));
    }

    public static boolean canDropIntoContainer(String containerType, String childType) {
        if (containerType == null || childType == null) return false;
        String c = containerType.toUpperCase(Locale.ROOT);
        String ch = childType.toUpperCase(Locale.ROOT);
        if (ScriptBlock.COMPONENTS.equals(c)) {
            return COMPONENT_TAGS.contains(ch);
        }
        if (ScriptBlock.TAG_MATERIAL_OPTIONAL.equals(c) || ScriptBlock.TAG_MATERIAL_CONSUMED.equals(c)) {
            return ScriptBlock.TAG_ITEM.equals(ch) || ScriptBlock.TAG_LIST.equals(ch);
        }
        if (ScriptBlock.SFX_PLAY.equals(c)) {
            return ScriptBlock.isAudioFxType(ch);
        }
        if (ScriptBlock.VFX_EMIT.equals(c)) {
            return ScriptBlock.TAG_PARTICLE.equals(ch) || ScriptBlock.TAG_LIST.equals(ch) || ScriptBlock.isVisualFxType(ch);
        }
        if (ScriptBlock.EFF_SPAWN_MOB.equals(c)) {
            return ScriptBlock.TAG_BEHAVIOR.equals(ch) || ScriptBlock.TAG_TARGET.equals(ch);
        }
        if (ScriptBlock.EFF_RESTORE_RESOURCE.equals(c)) {
            return ALL_RESOURCE_AND_SLOT_TYPES.contains(ch) || ScriptBlock.TAG_TARGET.equals(ch);
        }
        if (ScriptBlock.EFF_CREATE_ZONE.equals(c)) {
            return ScriptBlock.FLOW_ZONE_EVENT.equals(ch) || !isPillType(ch);
        }
        if (EFFECT_CONTAINER_TYPES.contains(c)) {
            return ScriptBlock.TAG_TARGET.equals(ch);
        }
        return false;
    }

    public static int colorForType(String type) {
        BlockMeta m = getMeta(type);
        return m != null ? m.category().color : StudioTheme.CAT_TAGS;
    }

    private BlockPaletteCatalog() {}
}
