package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.weapon.DamageType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Кураторские пресеты списков и опций для клиентского редактора заклинаний.
 */
public final class SpellEditorPresets {

    public static final List<String> ABILITY_KINDS = List.of("SPELL", "MANEUVER");

    public static final List<String> ICON_PRESETS = List.of(
            "", "firebolt", "magic_missile", "chill_touch", "eldritch_blast", "cone_of_cold",
            "dancing_lights", "death_ward", "enlarge", "fire_shield", "greater_invisibility",
            "invisibility", "jump", "light", "lightning_arrow", "lightning_bolt", "mending",
            "mislead", "moonbeam", "polymorph", "reduce", "sacred_flame", "shield",
            "spider_climb", "stoneskin", "divine_punishment",
            "poison_spray", "thorn_whip", "vicious_mockery", "burning_hands", "cure_wounds",
            "feather_fall", "hunters_mark", "ice_knife", "thunderwave", "crown_of_madness",
            "far_step", "ice_storm", "shatter", "druidcraft", "bless",
            "healing_word", "false_life", "longstrider", "heat_metal", "vampiric_touch",
            "water_walk", "water_breathing", "gaseous_form", "blight", "hail_of_thorns",
            "spirit_guardians", "mass_cure_wounds", "thunderous_smite", "freedom_of_movement", "beacon_of_hope",
            "minor_illusion"
    );

    public static final List<String> EXECUTION_MODES = List.of(
            "INSTANT", "ON_WEAPON_HIT", "REACTION_TRIGGER", "AURA", "PERSISTENT_ZONE"
    );

    public static final List<String> REACTION_CONDITIONS = List.of(
            "ON_MELEE_HIT", "ON_ANY_HIT", "ON_ATTACKED"
    );

    public static final List<String> TARGET_MODES = List.of(
            "SELF", "SINGLE", "MULTI", "AOE_SELF", "AOE_POINT"
    );

    public static final List<String> AOE_SHAPES = List.of(
            "NONE", "SPHERE", "CONE", "LINE", "CYLINDER"
    );

    public static final List<String> TARGET_FILTERS = List.of(
            "ALL", "ENEMIES", "ALLIES", "SELF_AND_ALLIES", "UNDEAD", "LIVING"
    );

    public static final List<String> RESOLUTION_TYPES = List.of(
            "AUTO", "SPELL_ATTACK", "SAVING_THROW"
    );

    public static final List<String> ON_SAVE_OPTIONS = List.of(
            "NONE", "HALF_DAMAGE", "HALF_DAMAGE_NO_STATUS"
    );

    public static final List<String> TRIGGERS = List.of(
            "ON_CAST", "ON_HIT", "ON_SAVE_FAIL", "ON_SAVE_PASS",
            "ON_WEAPON_HIT", "REACTION_TRIGGER", "AURA_TICK", "ZONE_TICK"
    );

    public static final List<String> EFFECT_TYPES = List.of(
            "DAMAGE", "HEAL", "TEMP_HP", "APPLY_EFFECT", "REMOVE_EFFECT",
            "TELEPORT", "KNOCKBACK", "PULL", "LIGHT",
            "AC_BONUS", "RESISTANCE", "VULNERABILITY", "IMMUNITY", "MARK", "ADVANTAGE"
    );

    public static final List<String> TARGET_SCOPES = List.of("TARGET", "CASTER");

    public static final List<String> ADVANTAGE_MODES = List.of(
            "ATTACK_ADV", "ATTACK_DISADV", "DEFENSE_DISADV", "DEFENSE_ADV",
            "SAVE_ADV", "SAVE_DISADV", "SKILL_ADV", "SKILL_DISADV"
    );

    public static final List<Integer> DICE_SIDES = List.of(1, 4, 6, 8, 10, 12, 20, 100);

    public static final List<String> DAMAGE_TYPES;
    public static final List<String> DAMAGE_TYPES_WITH_ALL;

    static {
        List<String> dt = new ArrayList<>();
        List<String> dtAll = new ArrayList<>();
        dtAll.add("ALL");
        for (DamageType type : DamageType.values()) {
            dt.add(type.name());
            dtAll.add(type.name());
        }
        DAMAGE_TYPES = Collections.unmodifiableList(dt);
        DAMAGE_TYPES_WITH_ALL = Collections.unmodifiableList(dtAll);
    }

    public static final List<String> MOB_EFFECT_PRESETS = List.of(
            "minecraft:slowness", "minecraft:weakness", "minecraft:poison", "minecraft:wither",
            "minecraft:glowing", "minecraft:blindness", "minecraft:invisibility", "minecraft:speed",
            "minecraft:regeneration", "minecraft:absorption", "minecraft:strength", "minecraft:levitation",
            "dndmod:paralyzed", "dndmod:frightened", "dndmod:charmed", "dndmod:silenced", "dndmod:restrained",
            "dndmod:prone", "dndmod:stunned", "dndmod:unconscious", "dndmod:incapacitated", "dndmod:exhaustion"
    );

    public static final List<String> VFX_SHAPES = List.of(
            "NONE", "BURST", "BEAM", "CONE", "RING", "COLUMN", "TARGET_HALO"
    );

    public static final List<String> PARTICLE_PRESETS = List.of(
            "minecraft:enchant", "minecraft:flame", "minecraft:soul_fire_flame", "minecraft:snowflake",
            "minecraft:electric_spark", "minecraft:end_rod", "minecraft:crit", "minecraft:enchanted_hit",
            "minecraft:witch", "minecraft:dragon_breath", "minecraft:heart", "minecraft:explosion",
            "minecraft:smoke", "minecraft:dust"
    );

    public static final List<String> CAST_SOUND_PRESETS = List.of(
            "",
            "minecraft:entity.evoker.cast_spell",
            "minecraft:entity.illusioner.cast_spell",
            "minecraft:entity.blaze.shoot",
            "minecraft:entity.lightning_bolt.thunder",
            "minecraft:entity.elder_guardian.curse",
            "minecraft:block.beacon.activate",
            "minecraft:item.trident.thunder",
            "minecraft:entity.cat.ambient",
            "minecraft:entity.cat.purreow"
    );

    public static final List<String> IMPACT_SOUND_PRESETS = List.of(
            "",
            "minecraft:entity.amethyst_block.chime",
            "minecraft:entity.generic.explode",
            "minecraft:entity.lightning_bolt.impact",
            "minecraft:entity.player.attack.crit",
            "minecraft:entity.arrow.hit_player",
            "minecraft:block.glass.break",
            "minecraft:entity.experience_orb.pickup"
    );

    private SpellEditorPresets() {}
}
