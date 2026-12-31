package com.dndmod.dndmod.spell.custom.script;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Универсальный JSON-сериализуемый блок или тег-пилюля для 3-трекового редактора способностей
 * (гибрид Scratch 2 + Unreal Blueprints).
 */
public class ScriptBlock {

    // --- Компоненты (COMPONENTS C-блок + универсальные теги) ---
    public static final String COMPONENTS = "COMPONENTS";
    public static final String TAG_SPELL_SLOT = "TAG_SPELL_SLOT";
    public static final String TAG_CAST_TIME = "TAG_CAST_TIME";
    public static final String TAG_VERBAL = "TAG_VERBAL";
    public static final String TAG_SOMATIC = "TAG_SOMATIC";
    public static final String TAG_CONCENTRATION = "TAG_CONCENTRATION";
    public static final String TAG_RITUAL = "TAG_RITUAL";
    public static final String TAG_REQUIRES_SIGHT = "TAG_REQUIRES_SIGHT";
    public static final String TAG_MATERIAL_OPTIONAL = "TAG_MATERIAL_OPTIONAL";
    public static final String TAG_MATERIAL_CONSUMED = "TAG_MATERIAL_CONSUMED";
    public static final String TAG_RESOURCE = "TAG_RESOURCE";

    // --- Метаданные способности (переиспользуемые теги внутри COMPONENTS) ---
    public static final String TAG_SCHOOL = "TAG_SCHOOL";
    public static final String TAG_AUTO_KNOWN = "TAG_AUTO_KNOWN";
    public static final String TAG_MIN_LEVEL = "TAG_MIN_LEVEL";
    public static final String TAG_CLASS = "TAG_CLASS";
    public static final String TAG_SUBCLASS = "TAG_SUBCLASS";
    public static final String TAG_RACE = "TAG_RACE";
    public static final String TAG_SUBRACE = "TAG_SUBRACE";
    public static final String TAG_DRAGON_ANCESTRY = "TAG_DRAGON_ANCESTRY";
    public static final String TAG_SUBCLASS_OPTION = "TAG_SUBCLASS_OPTION";
    public static final String TAG_CASTING_STAT = "TAG_CASTING_STAT";
    public static final String TAG_CUSTOM_POOL = "TAG_CUSTOM_POOL";
    public static final String TAG_CAST_OPTION = "TAG_CAST_OPTION";
    public static final String TAG_ABILITY_KIND = "TAG_ABILITY_KIND";

    // --- Отдельные блоки ресурсов (трата в COMPONENTS, восстановление в EFF_RESTORE_RESOURCE, проверка в COND_HAS_RESOURCE) ---
    public static final String RES_CHANNEL_DIVINITY = "RES_CHANNEL_DIVINITY";
    public static final String RES_SUPERIORITY_DIE = "RES_SUPERIORITY_DIE";
    public static final String RES_RAGE = "RES_RAGE";
    public static final String RES_WILD_SHAPE = "RES_WILD_SHAPE";
    public static final String RES_SORCERY_POINTS = "RES_SORCERY_POINTS";
    public static final String RES_BARDIC_INSPIRATION = "RES_BARDIC_INSPIRATION";
    public static final String RES_LAY_ON_HANDS = "RES_LAY_ON_HANDS";
    public static final String RES_HP = "RES_HP";
    public static final String RES_HUNGER = "RES_HUNGER";
    public static final String RES_CLASS_GENERIC = "RES_CLASS_GENERIC";

    // --- Функционал и поток выполнения ---
    public static final String FLOW_REPEAT = "FLOW_REPEAT";
    public static final String FLOW_WHILE = "FLOW_WHILE";
    public static final String FLOW_WAIT = "FLOW_WAIT";
    public static final String FLOW_IF = "FLOW_IF";
    public static final String FLOW_IF_ELSE = "FLOW_IF_ELSE";
    public static final String FLOW_ON_EVENT = "FLOW_ON_EVENT";
    public static final String FLOW_ON_RECAST = "FLOW_ON_RECAST";
    public static final String FLOW_ZONE_EVENT = "FLOW_ZONE_EVENT";
    public static final String FLOW_EMIT_SIGNAL = "FLOW_EMIT_SIGNAL";
    public static final String FLOW_ON_SIGNAL = "FLOW_ON_SIGNAL";
    public static final String FLOW_SET_VAR = "FLOW_SET_VAR";

    // --- Проверки (атаки / спасброски / навыки) ---
    public static final String CHECK_SPELL_ATTACK = "CHECK_SPELL_ATTACK";
    public static final String CHECK_SAVING_THROW = "CHECK_SAVING_THROW";
    public static final String CHECK_SKILL = "CHECK_SKILL";

    // --- Эффекты ---
    public static final String EFF_DAMAGE = "EFF_DAMAGE";
    public static final String EFF_HEAL = "EFF_HEAL";
    public static final String EFF_TEMP_HP = "EFF_TEMP_HP";
    public static final String EFF_APPLY_STATUS = "EFF_APPLY_STATUS";
    public static final String EFF_REMOVE_STATUS = "EFF_REMOVE_STATUS";
    public static final String EFF_COMBAT_BUFF = "EFF_COMBAT_BUFF";
    public static final String EFF_AC_BONUS = "EFF_AC_BONUS";
    public static final String EFF_RESISTANCE = "EFF_RESISTANCE";
    public static final String EFF_VULNERABILITY = "EFF_VULNERABILITY";
    public static final String EFF_IMMUNITY = "EFF_IMMUNITY";
    public static final String EFF_ADVANTAGE = "EFF_ADVANTAGE";
    public static final String EFF_SCALE = "EFF_SCALE";
    public static final String EFF_SPECIAL_MOVEMENT = "EFF_SPECIAL_MOVEMENT";
    public static final String EFF_WORLD_UTILITY = "EFF_WORLD_UTILITY";
    public static final String EFF_MARK = "EFF_MARK";
    public static final String EFF_MOVE = "EFF_MOVE";
    public static final String EFF_SPAWN_MOB = "EFF_SPAWN_MOB";
    public static final String EFF_TRANSFORM = "EFF_TRANSFORM";
    public static final String EFF_HP_POOL_AFFECT = "EFF_HP_POOL_AFFECT";
    public static final String EFF_CONTROL_AI = "EFF_CONTROL_AI";
    public static final String EFF_RESTORE_RESOURCE = "EFF_RESTORE_RESOURCE";
    public static final String EFF_LIGHT = "EFF_LIGHT";
    public static final String EFF_ROLL_BONUS = "EFF_ROLL_BONUS";
    public static final String EFF_CREATE_ZONE = "EFF_CREATE_ZONE";
    public static final String EFF_WALL = "EFF_WALL";
    public static final String EFF_DIFFICULT_TERRAIN = "EFF_DIFFICULT_TERRAIN";
    public static final String EFF_DARKNESS_FOG = "EFF_DARKNESS_FOG";
    public static final String EFF_SILENCE_ZONE = "EFF_SILENCE_ZONE";
    public static final String EFF_FLIGHT = "EFF_FLIGHT";
    public static final String EFF_DISPEL_MAGIC = "EFF_DISPEL_MAGIC";
    public static final String EFF_REVIVIFY = "EFF_REVIVIFY";
    public static final String EFF_WEAPON_BOND = "EFF_WEAPON_BOND";
    public static final String EFF_BEAST_SENSE = "EFF_BEAST_SENSE";
    public static final String EFF_CONJURE_ITEM = "EFF_CONJURE_ITEM";
    public static final String EFF_HYPNOTIC_GAZE = "EFF_HYPNOTIC_GAZE";
    public static final String EFF_REDIRECT_ATTACK = "EFF_REDIRECT_ATTACK";
    public static final String EFF_ILLUSORY_SELF = "EFF_ILLUSORY_SELF";
    public static final String EFF_TRANSMUTERS_STONE = "EFF_TRANSMUTERS_STONE";
    public static final String EFF_SOUND_LURE = "EFF_SOUND_LURE";
    public static final String EFF_BUILTIN = "EFF_BUILTIN";

    // --- Звук и Визуал ---
    public static final String SFX_PLAY = "SFX_PLAY";
    public static final String VFX_EMIT = "VFX_EMIT";

    // --- Модификаторы звуковых эффектов (вкладываются внутрь SFX_PLAY) ---
    public static final String SFX_FX_ECHO = "SFX_FX_ECHO";
    public static final String SFX_FX_REVERB = "SFX_FX_REVERB";
    public static final String SFX_FX_MUFFLE = "SFX_FX_MUFFLE";
    public static final String SFX_FX_DISTORT = "SFX_FX_DISTORT";
    public static final String SFX_FX_FLANGER = "SFX_FX_FLANGER";
    public static final String SFX_FX_PITCH_SHIFT = "SFX_FX_PITCH_SHIFT";

    // --- Модификаторы визуальных эффектов (вкладываются внутрь VFX_EMIT) ---
    public static final String VFX_FX_COLOR_GRADIENT = "VFX_FX_COLOR_GRADIENT";
    public static final String VFX_FX_ORBIT = "VFX_FX_ORBIT";
    public static final String VFX_FX_PULSE = "VFX_FX_PULSE";
    public static final String VFX_FX_TRAIL = "VFX_FX_TRAIL";
    public static final String VFX_FX_GRAVITY = "VFX_FX_GRAVITY";

    public static boolean isAudioFxType(String type) {
        if (type == null) return false;
        return switch (type.toUpperCase(java.util.Locale.ROOT)) {
            case SFX_FX_ECHO, SFX_FX_REVERB, SFX_FX_MUFFLE,
                 SFX_FX_DISTORT, SFX_FX_FLANGER, SFX_FX_PITCH_SHIFT -> true;
            default -> false;
        };
    }

    public static boolean isVisualFxType(String type) {
        if (type == null) return false;
        return switch (type.toUpperCase(java.util.Locale.ROOT)) {
            case VFX_FX_COLOR_GRADIENT, VFX_FX_ORBIT, VFX_FX_PULSE,
                 VFX_FX_TRAIL, VFX_FX_GRAVITY -> true;
            default -> false;
        };
    }

    // --- Универсальные переиспользуемые теги и значения ---
    public static final String TAG_TARGET = "TAG_TARGET";
    public static final String TAG_BEHAVIOR = "TAG_BEHAVIOR";
    public static final String TAG_ITEM = "TAG_ITEM";
    public static final String TAG_PARTICLE = "TAG_PARTICLE";
    public static final String TAG_LIST = "TAG_LIST";
    public static final String TAG_CONDITION = "TAG_CONDITION";

    // --- Отдельные гексагональные условия ---
    public static final String COND_TARGET_BEHAVIOR = "COND_TARGET_BEHAVIOR";
    public static final String COND_HAS_ITEM = "COND_HAS_ITEM";
    public static final String COND_HAS_RESOURCE = "COND_HAS_RESOURCE";
    public static final String COND_HP_BELOW = "COND_HP_BELOW";
    public static final String COND_VAR_COMPARE = "COND_VAR_COMPARE";
    public static final String COND_IS_SNEAKING = "COND_IS_SNEAKING";
    public static final String COND_IS_NIGHT = "COND_IS_NIGHT";
    public static final String COND_IS_CRIT = "COND_IS_CRIT";
    public static final String COND_CHOSEN_OPTION = "COND_CHOSEN_OPTION";
    public static final String COND_TARGET_CAN_PERCEIVE = "COND_TARGET_CAN_PERCEIVE";

    public static boolean isResourceBlockType(String type) {
        if (type == null) return false;
        return switch (type.toUpperCase(java.util.Locale.ROOT)) {
            case TAG_RESOURCE, TAG_CUSTOM_POOL, RES_CHANNEL_DIVINITY, RES_SUPERIORITY_DIE, RES_RAGE,
                 RES_WILD_SHAPE, RES_SORCERY_POINTS, RES_BARDIC_INSPIRATION,
                 RES_LAY_ON_HANDS, RES_HP, RES_HUNGER, RES_CLASS_GENERIC -> true;
            default -> false;
        };
    }

    public static String resourceKeyFromBlockType(ScriptBlock b) {
        if (b == null || b.type == null) return "CLASS_RESOURCE";
        return switch (b.type.toUpperCase(java.util.Locale.ROOT)) {
            case TAG_CUSTOM_POOL -> "CUSTOM_POOL";
            case RES_CHANNEL_DIVINITY -> "CHANNEL_DIVINITY";
            case RES_SUPERIORITY_DIE -> "SUPERIORITY_DIE";
            case RES_RAGE -> "RAGE_CHARGE";
            case RES_WILD_SHAPE -> "WILD_SHAPE";
            case RES_SORCERY_POINTS -> "SORCERY_POINTS";
            case RES_BARDIC_INSPIRATION -> "BARDIC_INSPIRATION";
            case RES_LAY_ON_HANDS -> "LAY_ON_HANDS";
            case RES_HP -> "HP";
            case RES_HUNGER -> "HUNGER";
            case RES_CLASS_GENERIC -> "CLASS_RESOURCE";
            default -> b.getStr("resource", "CLASS_RESOURCE").toUpperCase(java.util.Locale.ROOT);
        };
    }

    public static String resourceBlockTypeFromKey(String key) {
        if (key == null) return RES_CLASS_GENERIC;
        return switch (key.toUpperCase(java.util.Locale.ROOT)) {
            case "CHANNEL_DIVINITY" -> RES_CHANNEL_DIVINITY;
            case "SUPERIORITY_DIE" -> RES_SUPERIORITY_DIE;
            case "RAGE_CHARGE", "RAGE" -> RES_RAGE;
            case "WILD_SHAPE" -> RES_WILD_SHAPE;
            case "SORCERY_POINTS" -> RES_SORCERY_POINTS;
            case "BARDIC_INSPIRATION" -> RES_BARDIC_INSPIRATION;
            case "LAY_ON_HANDS" -> RES_LAY_ON_HANDS;
            case "HP" -> RES_HP;
            case "HUNGER", "FOOD" -> RES_HUNGER;
            default -> RES_CLASS_GENERIC;
        };
    }

    public static boolean isConditionBlockType(String type) {
        if (type == null) return false;
        return switch (type.toUpperCase(java.util.Locale.ROOT)) {
            case TAG_CONDITION, COND_TARGET_BEHAVIOR, COND_HAS_ITEM, COND_HAS_RESOURCE,
                 COND_HP_BELOW, COND_VAR_COMPARE, COND_IS_SNEAKING, COND_IS_NIGHT, COND_IS_CRIT,
                 COND_CHOSEN_OPTION, COND_TARGET_CAN_PERCEIVE -> true;
            default -> false;
        };
    }

    public String uid = "";
    public String type = "";
    public Map<String, String> params = new LinkedHashMap<>();
    public Map<String, ScriptBlock> slots = new LinkedHashMap<>();
    public List<ScriptBlock> children = new ArrayList<>();
    public List<ScriptBlock> elseChildren = new ArrayList<>();

    public ScriptBlock() {}

    public static ScriptBlock of(String type) {
        ScriptBlock b = new ScriptBlock();
        b.uid = shortUid();
        b.type = type != null ? type : "";
        return b;
    }

    private static String shortUid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    public ScriptBlock param(String key, String value) {
        if (params == null) params = new LinkedHashMap<>();
        params.put(key, value != null ? value : "");
        return this;
    }

    public ScriptBlock slot(String key, ScriptBlock block) {
        if (slots == null) slots = new LinkedHashMap<>();
        if (block == null) {
            slots.remove(key);
        } else {
            slots.put(key, block);
        }
        return this;
    }

    public ScriptBlock addChild(ScriptBlock block) {
        if (children == null) children = new ArrayList<>();
        if (block != null) children.add(block);
        return this;
    }

    public ScriptBlock addElseChild(ScriptBlock block) {
        if (elseChildren == null) elseChildren = new ArrayList<>();
        if (block != null) elseChildren.add(block);
        return this;
    }

    public String getStr(String key, String def) {
        if (params == null) return def;
        String val = params.get(key);
        return val != null ? val : def;
    }

    public int getInt(String key, int def) {
        String s = getStr(key, null);
        if (s == null || s.isBlank()) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            try {
                return (int) Math.round(Double.parseDouble(s.trim()));
            } catch (NumberFormatException e2) {
                return def;
            }
        }
    }

    public double getDouble(String key, double def) {
        String s = getStr(key, null);
        if (s == null || s.isBlank()) return def;
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public boolean getBool(String key, boolean def) {
        String s = getStr(key, null);
        if (s == null || s.isBlank()) return def;
        return "true".equalsIgnoreCase(s.trim()) || "1".equals(s.trim());
    }

    public void normalizeDefaults() {
        if (uid == null || uid.isBlank()) uid = shortUid();
        if (type == null) type = "";
        if (params == null) params = new LinkedHashMap<>();
        if (slots == null) slots = new LinkedHashMap<>();
        if (children == null) children = new ArrayList<>();
        if (elseChildren == null) elseChildren = new ArrayList<>();
        for (ScriptBlock sb : slots.values()) {
            if (sb != null) sb.normalizeDefaults();
        }
        for (ScriptBlock c : children) {
            if (c != null) c.normalizeDefaults();
        }
        for (ScriptBlock c : elseChildren) {
            if (c != null) c.normalizeDefaults();
        }
    }

    public ScriptBlock deepCopy() {
        ScriptBlock copy = new ScriptBlock();
        copy.uid = this.uid;
        copy.type = this.type;
        if (this.params != null) {
            copy.params = new LinkedHashMap<>(this.params);
        }
        if (this.slots != null) {
            copy.slots = new LinkedHashMap<>();
            for (Map.Entry<String, ScriptBlock> entry : this.slots.entrySet()) {
                if (entry.getValue() != null) {
                    copy.slots.put(entry.getKey(), entry.getValue().deepCopy());
                }
            }
        }
        if (this.children != null) {
            copy.children = new ArrayList<>(this.children.size());
            for (ScriptBlock c : this.children) {
                if (c != null) copy.children.add(c.deepCopy());
            }
        }
        if (this.elseChildren != null) {
            copy.elseChildren = new ArrayList<>(this.elseChildren.size());
            for (ScriptBlock c : this.elseChildren) {
                if (c != null) copy.elseChildren.add(c.deepCopy());
            }
        }
        return copy;
    }
}
