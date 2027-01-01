package com.dndmod.dndmod.util;

/**
 * Общие ключи persistentData и NBT, используемые в нескольких подсистемах.
 */
public final class NbtKeys {
    public static final String ACTIVE_CONCENTRATION_SPELL = "ActiveConcentrationSpell";
    public static final String ACTIVE_WILD_SHAPE = "ActiveWildShape";
    public static final String ACTIVE_METAMAGIC = "ActiveMetamagic";
    public static final String PETRIFIED_TICKS = "PetrifiedTicks";

    public static final String DND_ACTIVE_LAYOUT = "DndActiveLayout";
    public static final String DND_HOTBAR_NORMAL = "DndHotbarNormal";
    public static final String DND_HOTBAR_ACTION = "DndHotbarAction";
    public static final String DND_HOTBAR_BONUS = "DndHotbarBonus";
    public static final String DND_LAYOUT1_COOLDOWN = "DndLayout1Cooldown";
    public static final String DND_LAYOUT2_COOLDOWN = "DndLayout2Cooldown";
    public static final String DND_LAYOUT1_COMBAT_COOLDOWN = "DndLayout1CombatCooldown";

    public static final String OFFHAND_COOLDOWN = "OffhandCooldown";
    public static final String OFFHAND_MAX_COOLDOWN = "OffhandMaxCooldown";

    public static final String EXHAUSTION_LEVEL = "ExhaustionLevel";
    public static final String IS_SITTING = "IsSitting";
    public static final String HAS_RESTED_THIS_SITTING = "HasRestedThisSitting";
    public static final String SHORT_REST_COOLDOWN_UNTIL = "ShortRestCooldownUntil";
    public static final String IS_CONTROLLING_CLONE = "IsControllingClone";
    public static final String ACTIVE_TRICKERY_CLONE_UUID = "ActiveTrickeryCloneUuid";

    public static final String IS_SPELL_DAMAGE = "IsSpellDamage";
    public static final String SPELL_PRIMARY_DAMAGE_TYPE = "SpellPrimaryDamageType";
    public static final String SPELL_NAME = "SpellName";
    public static final String LAST_ATTACK_WAS_CRITICAL = "LastAttackWasCritical";

    public static final String SHIELD_SPELL_TICKS = "ShieldSpellTicks";
    public static final String VICIOUS_MOCKERY_TICKS = "ViciousMockeryTicks";
    public static final String RAGE_TICKS = "RageTicks";
    public static final String STONESKIN_TICKS = "StoneskinTicks";
    public static final String BLESS_TICKS = "BlessSpellTicks";
    public static final String EVASIVE_FOOTWORK_TICKS = "EvasiveFootworkTicks";
    public static final String EVASIVE_FOOTWORK_AC_BONUS = "EvasiveFootworkAcBonus";
    public static final String ELEMENTAL_AFFINITY_TICKS = "ElementalAffinityTicks";
    public static final String GASEOUS_FORM_ACTIVE = "GaseousFormActive";
    public static final String GASEOUS_FORM_EXPIRY = "GaseousFormExpiry";

    // Клиентская синхронизация флагов предусловий FP-анимаций (битовая маска, без лишних пакетов)
    public static final String FP_ABILITY_STATE_MASK = "FpAbilityStateMask";
    public static final String WAR_PRIEST_SPENT_CHARGES = "WarPriestSpentCharges";
    public static final int FP_MASK_SECOND_WIND_USED = 1 << 0;
    public static final int FP_MASK_ACTION_SURGE_USED = 1 << 1;
    public static final int FP_MASK_DRAGON_BREATH_USED = 1 << 2;
    public static final int FP_MASK_LAY_ON_HANDS_USED = 1 << 3;
    public static final int FP_MASK_TIDES_OF_CHAOS_USED = 1 << 4;
    public static final int FP_MASK_WAR_MAGIC_READY = 1 << 5;
    public static final int FP_MASK_HAS_WEAPON_BOND = 1 << 6;

    private NbtKeys() {}
}
