package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.spell.ConcentrationManager;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.util.NbtKeys;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.RollType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Серверный и общий рантайм-менеджер для кастомных JSON-заклинаний:
 * боевые баффы (КД, резисты/уязвимости/иммунитеты, преимущество/помеха),
 * метки (MARK), триггеры при попадании оружием (ON_WEAPON_HIT),
 * реакции (REACTION_TRIGGER), ауры (AURA) и стационарные зоны (PERSISTENT_ZONE).
 */
public final class CustomSpellRuntimeManager {

    public record RollModifier(boolean hasAdvantage, boolean hasDisadvantage) {}

    public static final String KEY_HAS_BUFFS = "HasCustomCombatBuffs";
    public static final String KEY_AC_TICKS = "CustomAcBonusTicks";
    public static final String KEY_AC_VALUE = "CustomAcBonusValue";
    public static final String KEY_RES_ALL = "CustomRes_ALL_Ticks";
    public static final String KEY_VUL_ALL = "CustomVul_ALL_Ticks";
    public static final String KEY_IMM_ALL = "CustomImm_ALL_Ticks";

    public static final List<String> ADVANTAGE_MODES = List.of(
            "ATTACK_ADV", "ATTACK_DISADV", "DEFENSE_DISADV", "DEFENSE_ADV",
            "SAVE_ADV", "SAVE_DISADV", "SKILL_ADV", "SKILL_DISADV"
    );

    private static final EnumMap<DamageType, String> RES_KEYS = new EnumMap<>(DamageType.class);
    private static final EnumMap<DamageType, String> VUL_KEYS = new EnumMap<>(DamageType.class);
    private static final EnumMap<DamageType, String> IMM_KEYS = new EnumMap<>(DamageType.class);
    private static final List<String> ALL_TICK_KEYS = new ArrayList<>();

    static {
        ALL_TICK_KEYS.add(KEY_AC_TICKS);
        ALL_TICK_KEYS.add(KEY_RES_ALL);
        ALL_TICK_KEYS.add(KEY_VUL_ALL);
        ALL_TICK_KEYS.add(KEY_IMM_ALL);
        for (DamageType t : DamageType.values()) {
            String rk = "CustomRes_" + t.name() + "_Ticks";
            String vk = "CustomVul_" + t.name() + "_Ticks";
            String ik = "CustomImm_" + t.name() + "_Ticks";
            RES_KEYS.put(t, rk);
            VUL_KEYS.put(t, vk);
            IMM_KEYS.put(t, ik);
            ALL_TICK_KEYS.add(rk);
            ALL_TICK_KEYS.add(vk);
            ALL_TICK_KEYS.add(ik);
        }
        for (String mode : ADVANTAGE_MODES) {
            ALL_TICK_KEYS.add(advTickKey(mode));
        }
    }

    private static final ThreadLocal<Boolean> IN_CUSTOM_EFFECT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final Map<UUID, List<ActiveMark>> ACTIVE_MARKS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<ActiveWeaponTrigger>> ACTIVE_WEAPON_TRIGGERS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<ActiveReactionTrigger>> ACTIVE_REACTION_TRIGGERS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<ActiveScriptTrigger>> ACTIVE_SCRIPT_TRIGGERS = new ConcurrentHashMap<>();
    private static final List<ActiveZone> ACTIVE_ZONES = new CopyOnWriteArrayList<>();
    private static final Map<UUID, List<ActiveRollBonus>> ACTIVE_ROLL_BONUSES = new ConcurrentHashMap<>();
    private static final List<ActiveScriptZone> ACTIVE_SCRIPT_ZONES = new CopyOnWriteArrayList<>();
    private static final List<ActiveTrackedStatus> ACTIVE_TRACKED_STATUSES = new CopyOnWriteArrayList<>();
    private static int passiveTickCounter = 0;

    private static final class ActiveTrackedStatus {
        final UUID casterUuid;
        final UUID targetUuid;
        final ResourceKey<Level> dimension;
        final String spellId;
        final net.minecraft.resources.ResourceLocation effectId;
        final AbilityType saveStat; // null если повторный спасбросок не нужен
        final int saveDc;
        final boolean breakOnDamage;
        final boolean concentration;
        int remainingTicks;
        int saveAccum;

        ActiveTrackedStatus(UUID casterUuid, UUID targetUuid, ResourceKey<Level> dimension, String spellId,
                            net.minecraft.resources.ResourceLocation effectId, AbilityType saveStat, int saveDc,
                            boolean breakOnDamage, boolean concentration, int remainingTicks) {
            this.casterUuid = casterUuid;
            this.targetUuid = targetUuid;
            this.dimension = dimension;
            this.spellId = spellId;
            this.effectId = effectId;
            this.saveStat = saveStat;
            this.saveDc = saveDc;
            this.breakOnDamage = breakOnDamage;
            this.concentration = concentration;
            this.remainingTicks = Math.max(20, remainingTicks);
        }
    }

    private static final class ActiveRollBonus {
        final UUID casterUuid;
        final String sourceId;
        final String scope; // ALL, ATTACK, SAVE, SKILL, STEALTH, INITIATIVE, ABILITY_STR..ABILITY_CHA
        final int diceCount;
        final int diceSides;
        final int flatBonus;
        final int sign; // +1 or -1
        final boolean consumeOnUse;
        final boolean concentration;
        int remainingTicks;

        ActiveRollBonus(UUID casterUuid, String sourceId, String scope,
                        int diceCount, int diceSides, int flatBonus, int sign,
                        int remainingTicks, boolean consumeOnUse, boolean concentration) {
            this.casterUuid = casterUuid;
            this.sourceId = sourceId;
            this.scope = scope != null ? scope.toUpperCase(Locale.ROOT) : "ALL";
            this.diceCount = Math.max(0, diceCount);
            this.diceSides = Math.max(1, diceSides);
            this.flatBonus = flatBonus;
            this.sign = sign < 0 ? -1 : 1;
            this.remainingTicks = Math.max(20, remainingTicks);
            this.consumeOnUse = consumeOnUse;
            this.concentration = concentration;
        }

        boolean matches(com.dndmod.dndmod.weapon.WeaponManager.RollContext ctx, AbilityType stat,
                        com.dndmod.dndmod.character.Skill skill) {
            return switch (scope) {
                case "ALL" -> true;
                case "ATTACK" -> ctx == com.dndmod.dndmod.weapon.WeaponManager.RollContext.ATTACK;
                case "SAVE" -> ctx == com.dndmod.dndmod.weapon.WeaponManager.RollContext.SAVING_THROW;
                case "SKILL" -> ctx == com.dndmod.dndmod.weapon.WeaponManager.RollContext.SKILL_CHECK
                        || ctx == com.dndmod.dndmod.weapon.WeaponManager.RollContext.STEALTH;
                case "STEALTH" -> ctx == com.dndmod.dndmod.weapon.WeaponManager.RollContext.STEALTH
                        || skill == com.dndmod.dndmod.character.Skill.STEALTH;
                case "INITIATIVE" -> ctx == com.dndmod.dndmod.weapon.WeaponManager.RollContext.INITIATIVE;
                case "ABILITY_STR" -> stat == AbilityType.STRENGTH;
                case "ABILITY_DEX" -> stat == AbilityType.DEXTERITY;
                case "ABILITY_CON" -> stat == AbilityType.CONSTITUTION;
                case "ABILITY_INT" -> stat == AbilityType.INTELLIGENCE;
                case "ABILITY_WIS" -> stat == AbilityType.WISDOM;
                case "ABILITY_CHA" -> stat == AbilityType.CHARISMA;
                default -> false;
            };
        }
    }

    private static final class ActiveScriptZone {
        final UUID casterUuid;
        final ResourceKey<Level> dimension;
        final String spellId;
        final int castLevel;
        final int extraFlatBonus;
        final String shape; // CYLINDER, SPHERE, CUBE
        final double radiusBlocks;
        final double heightBlocks;
        final int intervalTicks;
        final boolean followCaster;
        final boolean concentration;
        final String particleId;
        Vec3 center;
        final List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onEnterBlocks;
        final List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onStayBlocks;
        final List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onExitBlocks;
        final java.util.Set<UUID> insideEntities = java.util.concurrent.ConcurrentHashMap.newKeySet();
        int remainingTicks;
        int checkAccum;
        int stayAccum;
        boolean debugVisualized = false;

        ActiveScriptZone(UUID casterUuid, ResourceKey<Level> dimension, String spellId,
                         int castLevel, int extraFlatBonus, String shape, Vec3 center,
                         double radiusBlocks, double heightBlocks, int intervalTicks,
                         boolean followCaster, boolean concentration, String particleId,
                         List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onEnterBlocks,
                         List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onStayBlocks,
                         List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onExitBlocks,
                         int durationTicks) {
            this.casterUuid = casterUuid;
            this.dimension = dimension;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.extraFlatBonus = extraFlatBonus;
            this.shape = shape != null ? shape.toUpperCase(Locale.ROOT) : "CYLINDER";
            this.center = center;
            this.radiusBlocks = Math.max(0.5, radiusBlocks);
            this.heightBlocks = Math.max(1.0, heightBlocks);
            this.intervalTicks = Math.max(5, intervalTicks);
            this.followCaster = followCaster;
            this.concentration = concentration;
            this.particleId = particleId != null ? particleId : "minecraft:enchant";
            this.onEnterBlocks = onEnterBlocks;
            this.onStayBlocks = onStayBlocks;
            this.onExitBlocks = onExitBlocks;
            this.remainingTicks = Math.max(20, durationTicks);
        }

        boolean contains(LivingEntity e) {
            if (e == null || !e.isAlive()) return false;
            double dx = e.getX() - center.x;
            double dy = e.getY() - center.y;
            double dz = e.getZ() - center.z;
            return switch (shape) {
                case "SPHERE" -> dx * dx + dy * dy + dz * dz <= radiusBlocks * radiusBlocks;
                case "CUBE" -> Math.abs(dx) <= radiusBlocks && Math.abs(dz) <= radiusBlocks
                        && dy >= -1.0 && dy <= heightBlocks;
                default -> dx * dx + dz * dz <= radiusBlocks * radiusBlocks
                        && dy >= -1.0 && dy <= heightBlocks;
            };
        }
    }

    private static final class ActiveScriptTrigger {
        final UUID casterUuid;
        final String spellId;
        final int castLevel;
        final int extraFlatBonus;
        final String eventType;
        final boolean consumeOnTrigger;
        final boolean concentration;
        final List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> blocks;
        int remainingTicks;

        ActiveScriptTrigger(UUID casterUuid, String spellId, int castLevel, int extraFlatBonus,
                            String eventType, boolean consumeOnTrigger, boolean concentration,
                            List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> blocks, int remainingTicks) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.extraFlatBonus = extraFlatBonus;
            this.eventType = eventType;
            this.consumeOnTrigger = consumeOnTrigger;
            this.concentration = concentration;
            this.blocks = blocks;
            this.remainingTicks = remainingTicks;
        }
    }

    private static final class ActiveMark {
        final UUID casterUuid;
        final UUID targetUuid;
        final String spellId;
        final int castLevel;
        final SpellDefinition.EffectSpec effectSpec;
        final boolean concentration;
        int remainingTicks;

        ActiveMark(UUID casterUuid, UUID targetUuid, String spellId, int castLevel,
                   SpellDefinition.EffectSpec effectSpec, boolean concentration, int remainingTicks) {
            this.casterUuid = casterUuid;
            this.targetUuid = targetUuid;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.effectSpec = effectSpec;
            this.concentration = concentration;
            this.remainingTicks = remainingTicks;
        }
    }

    private static final class ActiveWeaponTrigger {
        final UUID casterUuid;
        final String spellId;
        final int castLevel;
        final boolean meleeOnly;
        final boolean consumeOnTrigger;
        final boolean concentration;
        int remainingTicks;

        ActiveWeaponTrigger(UUID casterUuid, String spellId, int castLevel, boolean meleeOnly,
                            boolean consumeOnTrigger, boolean concentration, int remainingTicks) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.meleeOnly = meleeOnly;
            this.consumeOnTrigger = consumeOnTrigger;
            this.concentration = concentration;
            this.remainingTicks = remainingTicks;
        }
    }

    private static final class ActiveReactionTrigger {
        final UUID casterUuid;
        final String spellId;
        final int castLevel;
        final String condition;
        final boolean consumeOnTrigger;
        final int cooldownTicks;
        final boolean concentration;
        int currentCooldown;
        int remainingTicks;

        ActiveReactionTrigger(UUID casterUuid, String spellId, int castLevel, String condition,
                              boolean consumeOnTrigger, int cooldownTicks, boolean concentration, int remainingTicks) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.condition = condition;
            this.consumeOnTrigger = consumeOnTrigger;
            this.cooldownTicks = cooldownTicks;
            this.concentration = concentration;
            this.remainingTicks = remainingTicks;
        }
    }

    private static final class ActiveZone {
        final UUID casterUuid;
        final ResourceKey<Level> dimension;
        final String spellId;
        final int castLevel;
        final boolean followCaster;
        final boolean concentration;
        Vec3 center;
        final double radiusBlocks;
        final double heightBlocks;
        final int intervalTicks;
        int remainingTicks;
        int tickAccumulator;

        ActiveZone(UUID casterUuid, ResourceKey<Level> dimension, String spellId, int castLevel,
                   boolean followCaster, boolean concentration, Vec3 center,
                   double radiusBlocks, double heightBlocks, int intervalTicks, int remainingTicks) {
            this.casterUuid = casterUuid;
            this.dimension = dimension;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.followCaster = followCaster;
            this.concentration = concentration;
            this.center = center;
            this.radiusBlocks = radiusBlocks;
            this.heightBlocks = heightBlocks;
            this.intervalTicks = Math.max(5, intervalTicks);
            this.remainingTicks = remainingTicks;
        }
    }

    private CustomSpellRuntimeManager() {}

    public static String advTickKey(String mode) {
        return "CustomAdv_" + mode + "_Ticks";
    }

    public static String advConsumeKey(String mode) {
        return "CustomAdv_" + mode + "_Consume";
    }

    // ==================== БОЕВЫЕ БАФФЫ (КД, РЕЗИСТЫ, УЯЗВИМОСТИ, ИММУНИТЕТЫ, ПРЕИМУЩЕСТВО) ====================

    public static void applyAcBonus(LivingEntity target, int bonus, int durationTicks) {
        if (target == null || bonus <= 0 || durationTicks <= 0) return;
        CompoundTag nbt = target.getPersistentData();
        int curTicks = nbt.getInt(KEY_AC_TICKS);
        int curVal = curTicks > 0 ? nbt.getInt(KEY_AC_VALUE) : 0;
        nbt.putBoolean(KEY_HAS_BUFFS, true);
        DamageRelations.setStatusTick(target, KEY_AC_VALUE, Math.max(curVal, bonus));
        DamageRelations.setStatusTick(target, KEY_AC_TICKS, Math.max(curTicks, durationTicks));
    }

    public static void applyDamageRelationBuff(LivingEntity target, String kind, String damageTypeStr, int durationTicks) {
        if (target == null || durationTicks <= 0) return;
        String key;
        if (damageTypeStr == null || damageTypeStr.isBlank() || "ALL".equalsIgnoreCase(damageTypeStr)) {
            key = "Custom" + kind + "_ALL_Ticks";
        } else {
            DamageType dt;
            try {
                dt = DamageType.valueOf(damageTypeStr.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return;
            }
            key = "Custom" + kind + "_" + dt.name() + "_Ticks";
        }
        CompoundTag nbt = target.getPersistentData();
        nbt.putBoolean(KEY_HAS_BUFFS, true);
        DamageRelations.setStatusTick(target, key, Math.max(nbt.getInt(key), durationTicks));
    }

    public static void applyAdvantageBuff(LivingEntity target, String mode, int durationTicks, boolean consumeOnUse) {
        if (target == null || durationTicks <= 0) return;
        String normalized = mode != null ? mode.toUpperCase(Locale.ROOT) : "ATTACK_ADV";
        if (!ADVANTAGE_MODES.contains(normalized)) return;
        CompoundTag nbt = target.getPersistentData();
        String tickKey = advTickKey(normalized);
        nbt.putBoolean(KEY_HAS_BUFFS, true);
        nbt.putBoolean(advConsumeKey(normalized), consumeOnUse);
        DamageRelations.setStatusTick(target, tickKey, Math.max(nbt.getInt(tickKey), durationTicks));
    }

    public static boolean hasCustomImmunity(LivingEntity entity, DamageType type) {
        if (entity == null) return false;
        CompoundTag nbt = entity.getPersistentData();
        if (nbt.getInt(KEY_IMM_ALL) > 0) return true;
        if (type == null) return false;
        String key = IMM_KEYS.get(type);
        return key != null && nbt.getInt(key) > 0;
    }

    public static boolean hasCustomResistance(LivingEntity entity, DamageType type) {
        if (entity == null) return false;
        CompoundTag nbt = entity.getPersistentData();
        if (nbt.getInt(KEY_RES_ALL) > 0) return true;
        if (type == null) return false;
        String key = RES_KEYS.get(type);
        return key != null && nbt.getInt(key) > 0;
    }

    public static boolean hasCustomVulnerability(LivingEntity entity, DamageType type) {
        if (entity == null) return false;
        CompoundTag nbt = entity.getPersistentData();
        if (nbt.getInt(KEY_VUL_ALL) > 0) return true;
        if (type == null) return false;
        String key = VUL_KEYS.get(type);
        return key != null && nbt.getInt(key) > 0;
    }

    public static RollModifier consumeAttackRollModifiers(LivingEntity attacker, LivingEntity target) {
        boolean approxRanged = attacker != null && target != null && attacker.distanceTo(target) > 3.0f;
        return consumeAttackRollModifiers(attacker, target, approxRanged);
    }

    // БАГФИКС: Атака по цели в состоянии «Распластан» определяла «ближняя/дальняя» только по дистанции 3 блока,
    // из-за чего выстрел из лука/арбалета в упор получал преимущество вместо помехи, а длинное ближнее оружие (достижимость/хлыст) — помеху.
    // ПРИЧИНА: Отсутствовал явный флаг isRanged.
    // РЕШЕНИЕ: Добавлена перегрузка с явным boolean isRanged (для старых вызовов оставлена совместимая обёртка).
    public static RollModifier consumeAttackRollModifiers(LivingEntity attacker, LivingEntity target, boolean isRanged) {
        boolean adv = false;
        boolean disadv = false;
        if (attacker != null) {
            if (checkAndConsumeAdvFlag(attacker, "ATTACK_ADV")) adv = true;
            if (checkAndConsumeAdvFlag(attacker, "ATTACK_DISADV")) disadv = true;
            // D&D-состояния атакующего (включая Отравлен — помеха на броски атаки по PHB)
            if (attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.PRONE)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.STUNNED)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.SLEEP)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)
                    || attacker.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
                disadv = true;
            }
            if (attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED)
                    && com.dndmod.dndmod.event.ConditionHandler.isFearSourceActiveFor(attacker)) {
                disadv = true;
            }
            if (attacker instanceof net.minecraft.world.entity.player.Player atkPlayer
                    && com.dndmod.dndmod.character.RacialTraitsHelper.isDrowAffectedBySunlight(atkPlayer, target)) {
                disadv = true;
            }
            // Compelled Duel: помеха при атаке любых существ, кроме дуэлянта.
            if (target != null && attacker.getPersistentData().hasUUID("DndCompelledDuelCaster")) {
                UUID duelist = attacker.getPersistentData().getUUID("DndCompelledDuelCaster");
                if (!duelist.equals(target.getUUID())) {
                    disadv = true;
                }
            }
        }
        if (target != null) {
            if (checkAndConsumeAdvFlag(target, "DEFENSE_ADV")) adv = true;
            if (checkAndConsumeAdvFlag(target, "DEFENSE_DISADV")) disadv = true;
            // D&D-состояния цели
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.STUNNED)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.SLEEP)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)) {
                adv = true;
            }
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.FAERIE_FIRE)
                    && (attacker == null || com.dndmod.dndmod.effect.ModEffects.canSee(attacker))) {
                adv = true;
            }
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PRONE)) {
                if (!isRanged) {
                    adv = true;
                } else {
                    disadv = true;
                }
            }
        }
        return new RollModifier(adv, disadv);
    }

    /**
     * Read-only вариант consumeAttackRollModifiers: проверяет преимущества/помехи от состояний
     * и кастомных флагов БЕЗ их расхода (используется для определения боевой стойки скрытой атаки).
     */
    public static RollModifier peekAttackRollModifiers(LivingEntity attacker, LivingEntity target, boolean isRanged) {
        boolean adv = false;
        boolean disadv = false;
        if (attacker != null) {
            if (hasActiveFlag(attacker, "ATTACK_ADV")) adv = true;
            if (hasActiveFlag(attacker, "ATTACK_DISADV")) disadv = true;
            if (attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.PRONE)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.STUNNED)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.SLEEP)
                    || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)
                    || attacker.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
                disadv = true;
            }
            if (attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED)
                    && com.dndmod.dndmod.event.ConditionHandler.isFearSourceActiveFor(attacker)) {
                disadv = true;
            }
            if (attacker instanceof net.minecraft.world.entity.player.Player atkPlayer
                    && com.dndmod.dndmod.character.RacialTraitsHelper.isDrowAffectedBySunlight(atkPlayer, target)) {
                disadv = true;
            }
            if (target != null && attacker.getPersistentData().hasUUID("DndCompelledDuelCaster")) {
                UUID duelist = attacker.getPersistentData().getUUID("DndCompelledDuelCaster");
                if (!duelist.equals(target.getUUID())) {
                    disadv = true;
                }
            }
        }
        if (target != null) {
            if (hasActiveFlag(target, "DEFENSE_ADV")) adv = true;
            if (hasActiveFlag(target, "DEFENSE_DISADV")) disadv = true;
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.STUNNED)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.SLEEP)
                    || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)) {
                adv = true;
            }
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.FAERIE_FIRE)
                    && (attacker == null || com.dndmod.dndmod.effect.ModEffects.canSee(attacker))) {
                adv = true;
            }
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PRONE)) {
                if (!isRanged) {
                    adv = true;
                } else {
                    disadv = true;
                }
            }
        }
        return new RollModifier(adv, disadv);
    }

    private static boolean hasActiveFlag(LivingEntity entity, String mode) {
        return entity != null && entity.getPersistentData().getInt(advTickKey(mode)) > 0;
    }

    public static RollType applyCustomAttackRollModifiers(LivingEntity attacker, LivingEntity target, RollType current) {
        RollModifier mod = consumeAttackRollModifiers(attacker, target);
        return combineRollType(current, mod.hasAdvantage(), mod.hasDisadvantage());
    }

    public static RollType applyCustomAttackRollModifiers(LivingEntity attacker, LivingEntity target, RollType current, boolean isRanged) {
        RollModifier mod = consumeAttackRollModifiers(attacker, target, isRanged);
        return combineRollType(current, mod.hasAdvantage(), mod.hasDisadvantage());
    }

    public static RollType applyCustomSaveModifiers(LivingEntity target, RollType current) {
        if (target == null) return current != null ? current : RollType.NORMAL;
        boolean adv = checkAndConsumeAdvFlag(target, "SAVE_ADV");
        boolean disadv = checkAndConsumeAdvFlag(target, "SAVE_DISADV");
        return combineRollType(current, adv, disadv);
    }

    public static RollType applyCustomSkillModifiers(LivingEntity target, com.dndmod.dndmod.character.Skill skill, RollType current) {
        if (target == null) return current != null ? current : RollType.NORMAL;
        boolean adv = checkAndConsumeAdvFlag(target, "SKILL_ADV");
        boolean disadv = checkAndConsumeAdvFlag(target, "SKILL_DISADV");
        return combineRollType(current, adv, disadv);
    }

    public static void applyRollBonus(LivingEntity target, ServerPlayer caster, String sourceId,
                                      String scope, int diceCount, int diceSides, int flatBonus,
                                      int sign, int durationTicks, boolean consumeOnUse, boolean concentration) {
        if (target == null || durationTicks <= 0) return;
        List<ActiveRollBonus> list = ACTIVE_ROLL_BONUSES.computeIfAbsent(target.getUUID(), k -> new CopyOnWriteArrayList<>());
        list.removeIf(b -> sourceId != null && sourceId.equals(b.sourceId) && b.scope.equalsIgnoreCase(scope));
        list.add(new ActiveRollBonus(
                caster != null ? caster.getUUID() : target.getUUID(),
                sourceId != null ? sourceId : "custom",
                scope, diceCount, diceSides, flatBonus, sign, durationTicks, consumeOnUse, concentration
        ));
    }

    public static int consumeRollBonuses(LivingEntity entity, com.dndmod.dndmod.weapon.WeaponManager.RollContext context,
                                         AbilityType stat, com.dndmod.dndmod.character.Skill skill) {
        if (entity == null) return 0;
        List<ActiveRollBonus> list = ACTIVE_ROLL_BONUSES.get(entity.getUUID());
        if (list == null || list.isEmpty()) return 0;
        int total = 0;
        for (ActiveRollBonus b : new ArrayList<>(list)) {
            if (!b.matches(context, stat, skill)) continue;
            int val = b.flatBonus;
            for (int i = 0; i < b.diceCount; i++) {
                val += com.dndmod.dndmod.weapon.WeaponManager.roll(b.diceSides);
            }
            total += val * b.sign;
            if (b.consumeOnUse) {
                list.remove(b);
            }
        }
        if (list.isEmpty()) {
            ACTIVE_ROLL_BONUSES.remove(entity.getUUID(), list);
        }
        return total;
    }

    public static void registerTrackedStatus(ServerPlayer caster, LivingEntity target, String spellId,
                                             net.minecraft.resources.ResourceLocation effectId,
                                             AbilityType saveStat, int saveDc, boolean breakOnDamage,
                                             boolean concentration, int durationTicks) {
        if (target == null || effectId == null || (!breakOnDamage && saveStat == null)) return;
        ACTIVE_TRACKED_STATUSES.removeIf(s -> target.getUUID().equals(s.targetUuid) && effectId.equals(s.effectId));
        ACTIVE_TRACKED_STATUSES.add(new ActiveTrackedStatus(
                caster != null ? caster.getUUID() : null,
                target.getUUID(),
                target.level().dimension(),
                spellId != null ? spellId : "custom",
                effectId,
                saveStat,
                saveDc,
                breakOnDamage,
                concentration,
                durationTicks
        ));
    }

    public static void onEntityDamaged(LivingEntity victim) {
        if (victim == null || victim.level().isClientSide()) return;
        UUID victimUuid = victim.getUUID();
        for (ActiveTrackedStatus s : new ArrayList<>(ACTIVE_TRACKED_STATUSES)) {
            if (!victimUuid.equals(s.targetUuid) || !s.breakOnDamage) continue;
            var optHolder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(s.effectId);
            if (optHolder.isPresent() && victim.hasEffect(optHolder.get())) {
                victim.removeEffect(optHolder.get());
            }
            ACTIVE_TRACKED_STATUSES.remove(s);
        }
        CustomWorldMagicManager.onEntityDamaged(victim);
    }

    public static void clearCustomBuffsOnEntity(LivingEntity entity) {
        if (entity == null) return;
        CompoundTag nbt = entity.getPersistentData();
        for (String key : ALL_TICK_KEYS) {
            if (nbt.getInt(key) > 0) {
                DamageRelations.setStatusTick(entity, key, 0);
            }
            if (key.startsWith("CustomAdv_") && key.endsWith("_Ticks")) {
                String mode = key.substring("CustomAdv_".length(), key.length() - "_Ticks".length());
                nbt.remove(advConsumeKey(mode));
            }
        }
        DamageRelations.setStatusTick(entity, KEY_AC_VALUE, 0);
        nbt.remove(KEY_HAS_BUFFS);
        ACTIVE_ROLL_BONUSES.remove(entity.getUUID());
    }

    public static void registerScriptZone(ServerPlayer caster, DataDrivenSpell spell, int castLevel, int extraFlatBonus,
                                          String shape, Vec3 center, double radiusBlocks, double heightBlocks,
                                          int intervalTicks, boolean followCaster, String particleId,
                                          List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onEnter,
                                          List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onStay,
                                          List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> onExit,
                                          int durationTicks) {
        if (caster == null || spell == null || center == null) return;
        ACTIVE_SCRIPT_ZONES.removeIf(z -> z.casterUuid.equals(caster.getUUID()) && z.spellId.equals(spell.getId()));
        ACTIVE_SCRIPT_ZONES.add(new ActiveScriptZone(
                caster.getUUID(), caster.level().dimension(), spell.getId(),
                castLevel, extraFlatBonus, shape, center, radiusBlocks, heightBlocks,
                intervalTicks, followCaster, spell.isRequiresConcentration(), particleId,
                onEnter, onStay, onExit, durationTicks
        ));
    }

    public static boolean moveScriptZone(UUID casterUuid, String spellId, Vec3 newCenter) {
        if (casterUuid == null || spellId == null || newCenter == null) return false;
        boolean moved = false;
        for (ActiveScriptZone z : ACTIVE_SCRIPT_ZONES) {
            if (casterUuid.equals(z.casterUuid) && spellId.equals(z.spellId)) {
                z.center = newCenter;
                moved = true;
            }
        }
        return moved;
    }

    public static int dispelZonesNear(net.minecraft.server.level.ServerLevel level, Vec3 point, double radiusBlocks) {
        if (level == null || point == null) return 0;
        int removed = 0;
        for (ActiveZone z : new ArrayList<>(ACTIVE_ZONES)) {
            if (z.dimension.equals(level.dimension()) && z.center.distanceTo(point) <= radiusBlocks + z.radiusBlocks) {
                ACTIVE_ZONES.remove(z);
                removed++;
            }
        }
        for (ActiveScriptZone z : new ArrayList<>(ACTIVE_SCRIPT_ZONES)) {
            if (z.dimension.equals(level.dimension()) && z.center.distanceTo(point) <= radiusBlocks + z.radiusBlocks) {
                ACTIVE_SCRIPT_ZONES.remove(z);
                removed++;
            }
        }
        return removed;
    }

    public static RollType combineRollType(RollType current, boolean addAdv, boolean addDisadv) {
        boolean netAdv = (current == RollType.ADVANTAGE) || addAdv;
        boolean netDis = (current == RollType.DISADVANTAGE) || addDisadv;
        if (netAdv && netDis) return RollType.NORMAL;
        if (netAdv) return RollType.ADVANTAGE;
        if (netDis) return RollType.DISADVANTAGE;
        return RollType.NORMAL;
    }

    private static boolean checkAndConsumeAdvFlag(LivingEntity entity, String mode) {
        CompoundTag nbt = entity.getPersistentData();
        String tickKey = advTickKey(mode);
        if (nbt.getInt(tickKey) <= 0) {
            return false;
        }
        String consumeKey = advConsumeKey(mode);
        if (nbt.getBoolean(consumeKey) && !entity.level().isClientSide()) {
            nbt.remove(consumeKey);
            DamageRelations.setStatusTick(entity, tickKey, 0);
        }
        return true;
    }

    public static void tickEntityBuffs(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide()) return;
        CompoundTag nbt = entity.getPersistentData();
        if (!nbt.getBoolean(KEY_HAS_BUFFS)) return;

        boolean anyRemaining = false;
        for (String key : ALL_TICK_KEYS) {
            int val = nbt.getInt(key);
            if (val > 0) {
                int next = val - 1;
                if (next <= 0) {
                    DamageRelations.setStatusTick(entity, key, 0);
                    if (KEY_AC_TICKS.equals(key)) {
                        DamageRelations.setStatusTick(entity, KEY_AC_VALUE, 0);
                    }
                    if (key.startsWith("CustomAdv_") && key.endsWith("_Ticks")) {
                        String mode = key.substring("CustomAdv_".length(), key.length() - "_Ticks".length());
                        nbt.remove(advConsumeKey(mode));
                    }
                } else {
                    nbt.putInt(key, next);
                    anyRemaining = true;
                }
            }
        }
        if (!anyRemaining) {
            nbt.remove(KEY_HAS_BUFFS);
        }
    }

    // ==================== РЕГИСТРАЦИЯ И ВЫПОЛНЕНИЕ ТРИГГЕРОВ / МЕТОК / ЗОН ====================

    public static void registerMark(ServerPlayer caster, LivingEntity target, DataDrivenSpell spell,
                                    int castLevel, SpellDefinition.EffectSpec eff, int durationTicks) {
        if (caster == null || target == null || spell == null || eff == null) return;
        List<ActiveMark> list = ACTIVE_MARKS.computeIfAbsent(caster.getUUID(), k -> new CopyOnWriteArrayList<>());
        list.removeIf(m -> m.spellId.equals(spell.getId()));
        list.add(new ActiveMark(
                caster.getUUID(),
                target.getUUID(),
                spell.getId(),
                castLevel,
                eff,
                spell.isRequiresConcentration(),
                Math.max(20, durationTicks)
        ));
    }

    public static void registerWeaponTrigger(ServerPlayer caster, DataDrivenSpell spell, int castLevel, int durationTicks) {
        if (caster == null || spell == null) return;
        SpellDefinition.RuntimeSpec rt = spell.getDefinition().runtime;
        List<ActiveWeaponTrigger> list = ACTIVE_WEAPON_TRIGGERS.computeIfAbsent(caster.getUUID(), k -> new CopyOnWriteArrayList<>());
        list.removeIf(t -> t.spellId.equals(spell.getId()));
        list.add(new ActiveWeaponTrigger(
                caster.getUUID(),
                spell.getId(),
                castLevel,
                rt.weaponMeleeOnly,
                rt.consumeOnTrigger,
                spell.isRequiresConcentration(),
                Math.max(20, durationTicks)
        ));
    }

    public static void registerReactionTrigger(ServerPlayer caster, DataDrivenSpell spell, int castLevel, int durationTicks) {
        if (caster == null || spell == null) return;
        SpellDefinition.RuntimeSpec rt = spell.getDefinition().runtime;
        List<ActiveReactionTrigger> list = ACTIVE_REACTION_TRIGGERS.computeIfAbsent(caster.getUUID(), k -> new CopyOnWriteArrayList<>());
        list.removeIf(t -> t.spellId.equals(spell.getId()));
        list.add(new ActiveReactionTrigger(
                caster.getUUID(),
                spell.getId(),
                castLevel,
                rt.reactionCondition != null ? rt.reactionCondition.toUpperCase(Locale.ROOT) : "ON_MELEE_HIT",
                rt.consumeOnTrigger,
                Math.max(0, rt.reactionCooldownTicks),
                spell.isRequiresConcentration(),
                Math.max(20, durationTicks)
        ));
    }

    public static boolean hasActiveScriptTrigger(UUID casterUuid, String spellId, String eventType) {
        if (casterUuid == null || spellId == null) return false;
        List<ActiveScriptTrigger> list = ACTIVE_SCRIPT_TRIGGERS.get(casterUuid);
        if (list == null || list.isEmpty()) return false;
        String ev = eventType != null ? eventType.toUpperCase(Locale.ROOT) : "WEAPON_HIT";
        for (ActiveScriptTrigger tr : list) {
            if (spellId.equals(tr.spellId) && ev.equalsIgnoreCase(tr.eventType)) {
                return true;
            }
        }
        return false;
    }

    public static void registerScriptTrigger(ServerPlayer caster, DataDrivenSpell spell, int castLevel, int extraFlatBonus,
                                             String eventType, int durationTicks, boolean consumeOnTrigger,
                                             List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> blocks) {
        if (caster == null || spell == null || blocks == null || blocks.isEmpty()) return;
        String ev = eventType != null ? eventType.toUpperCase(Locale.ROOT) : "WEAPON_HIT";
        List<ActiveScriptTrigger> list = ACTIVE_SCRIPT_TRIGGERS.computeIfAbsent(caster.getUUID(), k -> new CopyOnWriteArrayList<>());
        List<com.dndmod.dndmod.spell.custom.script.ScriptBlock> copied = new ArrayList<>();
        for (com.dndmod.dndmod.spell.custom.script.ScriptBlock b : blocks) {
            if (b != null) copied.add(b.deepCopy());
        }
        list.removeIf(t -> t.spellId.equals(spell.getId()) && t.eventType.equals(ev));
        list.add(new ActiveScriptTrigger(
                caster.getUUID(),
                spell.getId(),
                castLevel,
                extraFlatBonus,
                ev,
                consumeOnTrigger,
                spell.isRequiresConcentration(),
                copied,
                Math.max(20, durationTicks)
        ));
    }

    public static void registerZone(ServerPlayer caster, DataDrivenSpell spell, int castLevel,
                                    boolean followCaster, Vec3 center, double radiusBlocks,
                                    double heightBlocks, int intervalTicks, int durationTicks) {
        if (caster == null || spell == null || center == null) return;
        ACTIVE_ZONES.removeIf(z -> z.casterUuid.equals(caster.getUUID()) && z.spellId.equals(spell.getId()));
        ACTIVE_ZONES.add(new ActiveZone(
                caster.getUUID(),
                caster.level().dimension(),
                spell.getId(),
                castLevel,
                followCaster,
                spell.isRequiresConcentration(),
                center,
                Math.max(0.5, radiusBlocks),
                Math.max(1.0, heightBlocks),
                intervalTicks,
                Math.max(20, durationTicks)
        ));
    }

    public static void triggerMarksOnHit(ServerPlayer caster, LivingEntity target, boolean isCritical) {
        if (caster == null || target == null || !target.isAlive() || IN_CUSTOM_EFFECT.get()) return;
        IN_CUSTOM_EFFECT.set(Boolean.TRUE);
        try {
            triggerMarksInternal(caster, target, isCritical);
        } finally {
            IN_CUSTOM_EFFECT.set(Boolean.FALSE);
        }
    }

    private static void triggerMarksInternal(ServerPlayer caster, LivingEntity target, boolean isCritical) {
        List<ActiveMark> marks = ACTIVE_MARKS.get(caster.getUUID());
        if (marks == null || marks.isEmpty()) return;

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;
        AbilityType spellStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int spellMod = data.getAbilityModifier(spellStat);
        int profBonus = data.getProficiencyBonus();

        for (ActiveMark mark : marks) {
            if (!mark.targetUuid.equals(target.getUUID()) || !target.isAlive()) continue;
            DataDrivenSpell customSpell = resolveCustomSpell(mark.spellId);
            if (customSpell == null) continue;

            int dmg = customSpell.rollEffectValue(caster, data, mark.effectSpec, spellMod, profBonus, mark.castLevel, isCritical);
            if (dmg > 0) {
                DamageType dmgType = DataDrivenSpell.parseDamageTypeOrDefault(mark.effectSpec.damageType, DamageType.FORCE);
                SpellCombatHelper.applySpellDamage(caster, target, customSpell, dmgType, dmg, isCritical);
                CombatLogManager.logAndSync(
                        customSpell.getName() + " (метка): " + dmg + " (" + dmgType.name() + ") по " + target.getName().getString(),
                        caster
                );
            }
        }
    }

    public static void onPlayerWeaponHit(ServerPlayer caster, LivingEntity target, boolean isRangedAttack, boolean isCritical) {
        if (caster == null || target == null || !target.isAlive() || IN_CUSTOM_EFFECT.get()) return;
        IN_CUSTOM_EFFECT.set(Boolean.TRUE);
        try {
            triggerMarksInternal(caster, target, isCritical);

            List<ActiveWeaponTrigger> triggers = ACTIVE_WEAPON_TRIGGERS.get(caster.getUUID());
            if (triggers != null && !triggers.isEmpty()) {
                for (ActiveWeaponTrigger trigger : new ArrayList<>(triggers)) {
                    if (trigger.meleeOnly && isRangedAttack) continue;
                    DataDrivenSpell customSpell = resolveCustomSpell(trigger.spellId);
                    if (customSpell != null) {
                        customSpell.executeTriggeredStrike(caster, target, trigger.castLevel, isCritical);
                    }
                    if (trigger.consumeOnTrigger) {
                        triggers.remove(trigger);
                        terminateConcentrationIfMatching(caster, trigger.concentration, trigger.spellId);
                    }
                }
                if (triggers.isEmpty()) {
                    ACTIVE_WEAPON_TRIGGERS.remove(caster.getUUID(), triggers);
                }
            }

            dispatchScriptEvent(caster, target, isRangedAttack ? "RANGED_HIT" : "MELEE_HIT", isCritical);
            dispatchScriptEvent(caster, target, "WEAPON_HIT", isCritical);
        } finally {
            IN_CUSTOM_EFFECT.set(Boolean.FALSE);
        }
    }

    public static void onEntityKilled(ServerPlayer killer, LivingEntity victim) {
        if (killer == null || victim == null || IN_CUSTOM_EFFECT.get()) return;
        IN_CUSTOM_EFFECT.set(Boolean.TRUE);
        try {
            dispatchScriptEvent(killer, victim, "KILL", false);
        } finally {
            IN_CUSTOM_EFFECT.set(Boolean.FALSE);
        }
    }

    private static void dispatchScriptEvent(ServerPlayer caster, LivingEntity eventTarget, String eventType, boolean isCritical) {
        List<ActiveScriptTrigger> list = ACTIVE_SCRIPT_TRIGGERS.get(caster.getUUID());
        if (list == null || list.isEmpty()) return;
        for (ActiveScriptTrigger tr : new ArrayList<>(list)) {
            if (!tr.eventType.equalsIgnoreCase(eventType)) continue;
            DataDrivenSpell customSpell = resolveCustomSpell(tr.spellId);
            if (customSpell != null) {
                com.dndmod.dndmod.spell.custom.script.ScriptExecutionEngine.executeEventTrigger(
                        customSpell, caster, eventTarget, tr.castLevel, tr.extraFlatBonus, isCritical, tr.blocks
                );
            }
            if (tr.consumeOnTrigger) {
                list.remove(tr);
                terminateConcentrationIfMatching(caster, tr.concentration, tr.spellId);
            }
        }
        if (list.isEmpty()) {
            ACTIVE_SCRIPT_TRIGGERS.remove(caster.getUUID(), list);
        }
    }

    public static void onPlayerAttacked(ServerPlayer defender, LivingEntity attacker, boolean isMelee) {
        processReactionEvent(defender, attacker, isMelee, true);
    }

    public static void onPlayerDamaged(ServerPlayer defender, LivingEntity attacker, boolean isMelee) {
        processReactionEvent(defender, attacker, isMelee, false);
    }

    /**
     * Запускает конкретную кастомную реакцию (REACTION_TRIGGER) из ReactionManager,
     * соблюдая приоритет и общий 6-секундный кулдаун ресурса реакции.
     */
    public static boolean tryTriggerCustomReaction(ServerPlayer defender, LivingEntity attacker,
                                                   String spellId, boolean isMelee, boolean preAttack) {
        if (defender == null || attacker == null || spellId == null || !defender.isAlive() || IN_CUSTOM_EFFECT.get()) {
            return false;
        }
        IN_CUSTOM_EFFECT.set(Boolean.TRUE);
        try {
            List<ActiveReactionTrigger> triggers = ACTIVE_REACTION_TRIGGERS.get(defender.getUUID());
            if (triggers != null && !triggers.isEmpty()) {
                for (ActiveReactionTrigger trigger : new ArrayList<>(triggers)) {
                    if (!spellId.equals(trigger.spellId) || trigger.currentCooldown > 0) continue;
                    boolean matches = preAttack
                            ? "ON_ATTACKED".equals(trigger.condition)
                            : ("ON_ANY_HIT".equals(trigger.condition) || ("ON_MELEE_HIT".equals(trigger.condition) && isMelee));
                    if (!matches) continue;
                    DataDrivenSpell customSpell = resolveCustomSpell(trigger.spellId);
                    if (customSpell != null) {
                        customSpell.executeTriggeredReaction(defender, attacker, trigger.castLevel);
                    }
                    trigger.currentCooldown = trigger.cooldownTicks;
                    if (trigger.consumeOnTrigger) {
                        triggers.remove(trigger);
                        terminateConcentrationIfMatching(defender, trigger.concentration, trigger.spellId);
                    }
                    return true;
                }
            }

            DataDrivenSpell customSpell = resolveCustomSpell(spellId);
            if (customSpell != null && customSpell.getDefinition() != null
                    && customSpell.getDefinition().runtime != null
                    && "REACTION_TRIGGER".equalsIgnoreCase(customSpell.getDefinition().runtime.executionMode)) {
                SpellDefinition.RuntimeSpec rt = customSpell.getDefinition().runtime;
                String cond = rt != null && rt.reactionCondition != null
                        ? rt.reactionCondition.toUpperCase(Locale.ROOT) : "ON_MELEE_HIT";
                boolean matches = preAttack
                        ? "ON_ATTACKED".equals(cond)
                        : ("ON_ANY_HIT".equals(cond) || ("ON_MELEE_HIT".equals(cond) && isMelee));
                if (!matches) return false;

                CharacterData data = CharacterCapability.getCharacterData(defender);
                if (data == null || !data.isCharacterCreated()) return false;
                int castLevel = Math.max(0, customSpell.getLevel());
                if (castLevel > 0) {
                    int spentLevel = com.dndmod.dndmod.combat.ReactionManager.consumeLowestSpellSlot(defender, data, castLevel);
                    if (spentLevel <= 0) return false;
                    castLevel = spentLevel;
                }
                customSpell.executeTriggeredReaction(defender, attacker, castLevel);
                if (com.dndmod.dndmod.character.WizardSchoolMechanicsManager.consumeReactionAbortedNoTarget()) {
                    return false;
                }
                return true;
            }
            return false;
        } finally {
            IN_CUSTOM_EFFECT.set(Boolean.FALSE);
        }
    }

    /**
     * Запускает кастомную реакцию фазы «после броска атаки» (ON_HIT_ROLL, например «Собственная иллюзорность»).
     * Возвращает true, если атака автоматически промахнулась и ресурс реакции был израсходован.
     */
    public static boolean tryTriggerCustomHitRollReaction(ServerPlayer defender, LivingEntity attacker, String spellId) {
        if (defender == null || attacker == null || spellId == null || !defender.isAlive() || IN_CUSTOM_EFFECT.get()) {
            return false;
        }
        IN_CUSTOM_EFFECT.set(Boolean.TRUE);
        try {
            DataDrivenSpell customSpell = resolveCustomSpell(spellId);
            if (customSpell == null || customSpell.getDefinition() == null
                    || customSpell.getDefinition().runtime == null
                    || !"REACTION_TRIGGER".equalsIgnoreCase(customSpell.getDefinition().runtime.executionMode)) {
                return false;
            }
            SpellDefinition.RuntimeSpec rt = customSpell.getDefinition().runtime;
            String cond = rt.reactionCondition != null ? rt.reactionCondition.toUpperCase(Locale.ROOT) : "";
            if (!"ON_HIT_ROLL".equals(cond)) {
                return false;
            }
            CharacterData data = CharacterCapability.getCharacterData(defender);
            if (data == null || !data.isCharacterCreated()) {
                return false;
            }
            if (!CustomAbilityResourceManager.canSpendAll(defender, data, customSpell)) {
                return false;
            }
            int castLevel = Math.max(0, customSpell.getLevel());
            if (castLevel > 0) {
                int spentLevel = com.dndmod.dndmod.combat.ReactionManager.consumeLowestSpellSlot(defender, data, castLevel);
                if (spentLevel <= 0) return false;
                castLevel = spentLevel;
            }
            customSpell.executeTriggeredReaction(defender, attacker, castLevel);
            if (com.dndmod.dndmod.character.WizardSchoolMechanicsManager.consumeIllusorySelfForcedMiss()) {
                CustomAbilityResourceManager.spendAll(defender, data, customSpell);
                return true;
            }
            return false;
        } finally {
            IN_CUSTOM_EFFECT.set(Boolean.FALSE);
        }
    }

    private static void processReactionEvent(ServerPlayer defender, LivingEntity attacker, boolean isMelee, boolean preAttack) {
        if (defender == null || attacker == null || !defender.isAlive() || IN_CUSTOM_EFFECT.get()) return;
        IN_CUSTOM_EFFECT.set(Boolean.TRUE);
        try {
            List<ActiveReactionTrigger> triggers = ACTIVE_REACTION_TRIGGERS.get(defender.getUUID());
            if (triggers != null && !triggers.isEmpty()
                    && com.dndmod.dndmod.combat.ReactionManager.canTakeReaction(defender)) {
                for (ActiveReactionTrigger trigger : new ArrayList<>(triggers)) {
                    if (trigger.currentCooldown > 0) continue;
                    boolean matches = preAttack
                            ? "ON_ATTACKED".equals(trigger.condition)
                            : ("ON_ANY_HIT".equals(trigger.condition) || ("ON_MELEE_HIT".equals(trigger.condition) && isMelee));
                    if (!matches) continue;

                    DataDrivenSpell customSpell = resolveCustomSpell(trigger.spellId);
                    if (customSpell != null) {
                        customSpell.executeTriggeredReaction(defender, attacker, trigger.castLevel);
                    }
                    trigger.currentCooldown = trigger.cooldownTicks;
                    com.dndmod.dndmod.combat.ReactionManager.consumeReaction(defender, trigger.spellId);
                    if (trigger.consumeOnTrigger) {
                        triggers.remove(trigger);
                        terminateConcentrationIfMatching(defender, trigger.concentration, trigger.spellId);
                    }
                    break;
                }
                if (triggers.isEmpty()) {
                    ACTIVE_REACTION_TRIGGERS.remove(defender.getUUID(), triggers);
                }
            }
            dispatchScriptEvent(defender, attacker, preAttack ? "ATTACKED" : "DAMAGE_TAKEN", false);
        } finally {
            IN_CUSTOM_EFFECT.set(Boolean.FALSE);
        }
    }

    public static void tickServer(MinecraftServer server) {
        if (server == null) return;

        // 0. Пассивные пользовательские способности (раз в 20 тиков)
        if (++passiveTickCounter >= 20) {
            passiveTickCounter = 0;
            List<DataDrivenSpell> passives = CustomSpellManager.getPassiveFeatures();
            if (!passives.isEmpty()) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    CharacterData data = CharacterCapability.getCharacterData(player);
                    if (data == null || !data.isCharacterCreated()) continue;
                    for (DataDrivenSpell dd : passives) {
                        if (dd.isEligibleFor(
                                data.getCharacterClass(), data.getCharacterSubclass(), data.getLevel(),
                                data.getCharacterRace(), data.getCharacterSubrace(),
                                data.getSubclassOption(), data.getDragonAncestry(),
                                data.getEldritchInvocations())) {
                            com.dndmod.dndmod.spell.custom.script.ScriptExecutionEngine.executePassiveTick(dd, player);
                        }
                    }
                }
            }
        }

        // 1. Таймеры меток
        for (Iterator<Map.Entry<UUID, List<ActiveMark>>> it = ACTIVE_MARKS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<ActiveMark>> entry = it.next();
            ServerPlayer caster = server.getPlayerList().getPlayer(entry.getKey());
            List<ActiveMark> list = entry.getValue();
            if (caster == null || !caster.isAlive()) {
                it.remove();
                continue;
            }
            for (ActiveMark mark : new ArrayList<>(list)) {
                if (mark.concentration && !mark.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
                    list.remove(mark);
                    continue;
                }
                if (--mark.remainingTicks <= 0) {
                    list.remove(mark);
                    terminateConcentrationIfMatching(caster, mark.concentration, mark.spellId);
                }
            }
            if (list.isEmpty()) it.remove();
        }

        // 2. Таймеры оружейных триггеров
        for (Iterator<Map.Entry<UUID, List<ActiveWeaponTrigger>>> it = ACTIVE_WEAPON_TRIGGERS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<ActiveWeaponTrigger>> entry = it.next();
            ServerPlayer caster = server.getPlayerList().getPlayer(entry.getKey());
            List<ActiveWeaponTrigger> list = entry.getValue();
            if (caster == null || !caster.isAlive()) {
                it.remove();
                continue;
            }
            for (ActiveWeaponTrigger tr : new ArrayList<>(list)) {
                if (tr.concentration && !tr.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
                    list.remove(tr);
                    continue;
                }
                if (--tr.remainingTicks <= 0) {
                    list.remove(tr);
                    terminateConcentrationIfMatching(caster, tr.concentration, tr.spellId);
                }
            }
            if (list.isEmpty()) it.remove();
        }

        // 3. Таймеры и перезарядка реакций
        for (Iterator<Map.Entry<UUID, List<ActiveReactionTrigger>>> it = ACTIVE_REACTION_TRIGGERS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<ActiveReactionTrigger>> entry = it.next();
            ServerPlayer caster = server.getPlayerList().getPlayer(entry.getKey());
            List<ActiveReactionTrigger> list = entry.getValue();
            if (caster == null || !caster.isAlive()) {
                it.remove();
                continue;
            }
            for (ActiveReactionTrigger tr : new ArrayList<>(list)) {
                if (tr.concentration && !tr.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
                    list.remove(tr);
                    continue;
                }
                if (tr.currentCooldown > 0) tr.currentCooldown--;
                if (--tr.remainingTicks <= 0) {
                    list.remove(tr);
                    terminateConcentrationIfMatching(caster, tr.concentration, tr.spellId);
                }
            }
            if (list.isEmpty()) it.remove();
        }

        // 3b. Таймеры скрипт-триггеров
        for (Iterator<Map.Entry<UUID, List<ActiveScriptTrigger>>> it = ACTIVE_SCRIPT_TRIGGERS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<ActiveScriptTrigger>> entry = it.next();
            ServerPlayer caster = server.getPlayerList().getPlayer(entry.getKey());
            List<ActiveScriptTrigger> list = entry.getValue();
            if (caster == null || !caster.isAlive()) {
                it.remove();
                continue;
            }
            for (ActiveScriptTrigger tr : new ArrayList<>(list)) {
                if (tr.concentration && !tr.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
                    list.remove(tr);
                    continue;
                }
                if (--tr.remainingTicks <= 0) {
                    list.remove(tr);
                    terminateConcentrationIfMatching(caster, tr.concentration, tr.spellId);
                }
            }
            if (list.isEmpty()) it.remove();
        }

        // 4. Активные ауры и стационарные зоны
        if (!ACTIVE_ZONES.isEmpty()) {
            IN_CUSTOM_EFFECT.set(Boolean.TRUE);
            try {
                for (ActiveZone zone : new ArrayList<>(ACTIVE_ZONES)) {
                    ServerPlayer caster = server.getPlayerList().getPlayer(zone.casterUuid);
                    if (caster == null || !caster.isAlive() || !caster.level().dimension().equals(zone.dimension)) {
                        ACTIVE_ZONES.remove(zone);
                        continue;
                    }
                    if (zone.concentration && !zone.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
                        ACTIVE_ZONES.remove(zone);
                        continue;
                    }
                    if (zone.followCaster) {
                        zone.center = caster.position();
                    }
                    zone.remainingTicks--;
                    if (zone.remainingTicks <= 0) {
                        ACTIVE_ZONES.remove(zone);
                        terminateConcentrationIfMatching(caster, zone.concentration, zone.spellId);
                        continue;
                    }
                    zone.tickAccumulator++;
                    if (zone.tickAccumulator >= zone.intervalTicks) {
                        zone.tickAccumulator = 0;
                        DataDrivenSpell customSpell = resolveCustomSpell(zone.spellId);
                        if (customSpell != null) {
                            customSpell.executeZonePulse(caster, zone.center, zone.radiusBlocks, zone.heightBlocks, zone.castLevel, zone.followCaster);
                        }
                    }
                }
            } finally {
                IN_CUSTOM_EFFECT.set(Boolean.FALSE);
            }
        }

        // 5. Модификаторы бросков (кубы и плоские бонусы)
        for (Iterator<Map.Entry<UUID, List<ActiveRollBonus>>> it = ACTIVE_ROLL_BONUSES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<ActiveRollBonus>> entry = it.next();
            List<ActiveRollBonus> list = entry.getValue();
            for (ActiveRollBonus b : new ArrayList<>(list)) {
                if (b.concentration) {
                    ServerPlayer caster = server.getPlayerList().getPlayer(b.casterUuid);
                    if (caster == null || !b.sourceId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
                        list.remove(b);
                        continue;
                    }
                }
                if (--b.remainingTicks <= 0) {
                    list.remove(b);
                }
            }
            if (list.isEmpty()) it.remove();
        }

        // 6. Полноценные скриптовые пространственные зоны (ON_ENTER / ON_STAY / ON_EXIT)
        if (!ACTIVE_SCRIPT_ZONES.isEmpty()) {
            IN_CUSTOM_EFFECT.set(Boolean.TRUE);
            try {
                for (ActiveScriptZone z : new ArrayList<>(ACTIVE_SCRIPT_ZONES)) {
                    ServerPlayer caster = server.getPlayerList().getPlayer(z.casterUuid);
                    if (caster == null || !caster.isAlive() || !caster.level().dimension().equals(z.dimension)) {
                        ACTIVE_SCRIPT_ZONES.remove(z);
                        continue;
                    }
                    if (z.concentration && !z.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
                        ACTIVE_SCRIPT_ZONES.remove(z);
                        continue;
                    }
                    if (z.followCaster) {
                        z.center = caster.position();
                    }
                    if (--z.remainingTicks <= 0) {
                        ACTIVE_SCRIPT_ZONES.remove(z);
                        terminateConcentrationIfMatching(caster, z.concentration, z.spellId);
                        continue;
                    }
                    DataDrivenSpell dd = resolveCustomSpell(z.spellId);
                    if (dd == null) continue;
                    net.minecraft.server.level.ServerLevel lvl = server.getLevel(z.dimension);
                    if (lvl == null) continue;

                    net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                            z.center.x - z.radiusBlocks - 1.0, z.center.y - 2.0, z.center.z - z.radiusBlocks - 1.0,
                            z.center.x + z.radiusBlocks + 1.0, z.center.y + z.heightBlocks + 1.0, z.center.z + z.radiusBlocks + 1.0
                    );

                    z.checkAccum++;
                    if (z.checkAccum >= 5) {
                        z.checkAccum = 0;
                        java.util.Set<UUID> nowInside = new java.util.HashSet<>();
                        com.dndmod.dndmod.spell.Spell.AoEShape zShape = switch (z.shape) {
                            case "SPHERE" -> com.dndmod.dndmod.spell.Spell.AoEShape.SPHERE;
                            case "CUBE" -> com.dndmod.dndmod.spell.Spell.AoEShape.CUBE;
                            default -> com.dndmod.dndmod.spell.Spell.AoEShape.CYLINDER;
                        };
                        double zSize = (zShape == com.dndmod.dndmod.spell.Spell.AoEShape.CUBE) ? (z.radiusBlocks * 2.0) : z.radiusBlocks;
                        boolean doDebug = !z.debugVisualized;
                        z.debugVisualized = true;
                        java.util.Set<net.minecraft.core.BlockPos> zoneBlocks = com.dndmod.dndmod.spell.AoEGeometryHelper.calculateArea(
                                lvl, zShape, z.center, Vec3.ZERO, zSize, 2.0, z.heightBlocks, 30.0, doDebug);
                        java.util.List<LivingEntity> insideList = com.dndmod.dndmod.spell.AoEGeometryHelper.findAffectedEntities(lvl, zoneBlocks, null);
                        for (LivingEntity e : insideList) {
                            if (e != null && e.isAlive()) {
                                nowInside.add(e.getUUID());
                                if (z.insideEntities.add(e.getUUID()) && z.onEnterBlocks != null && !z.onEnterBlocks.isEmpty()) {
                                    com.dndmod.dndmod.spell.custom.script.ScriptExecutionEngine.executeZoneEvent(
                                            dd, caster, e, z.center, z.castLevel, z.extraFlatBonus, z.onEnterBlocks);
                                }
                            }
                        }
                        for (UUID prevUuid : new ArrayList<>(z.insideEntities)) {
                            if (!nowInside.contains(prevUuid)) {
                                z.insideEntities.remove(prevUuid);
                                if (z.onExitBlocks != null && !z.onExitBlocks.isEmpty()) {
                                    net.minecraft.world.entity.Entity exited = lvl.getEntity(prevUuid);
                                    if (exited instanceof LivingEntity le && le.isAlive()) {
                                        com.dndmod.dndmod.spell.custom.script.ScriptExecutionEngine.executeZoneEvent(
                                                dd, caster, le, z.center, z.castLevel, z.extraFlatBonus, z.onExitBlocks);
                                    }
                                }
                            }
                        }
                    }

                    z.stayAccum++;
                    if (z.stayAccum >= z.intervalTicks) {
                        z.stayAccum = 0;
                        net.minecraft.core.particles.ParticleOptions zonePt = net.minecraft.core.particles.ParticleTypes.ENCHANT;
                        if (z.particleId != null && !z.particleId.isEmpty()) {
                            var prl = net.minecraft.resources.ResourceLocation.tryParse(z.particleId);
                            if (prl != null) {
                                var pType = net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getOptional(prl).orElse(null);
                                if (pType instanceof net.minecraft.core.particles.SimpleParticleType spt) {
                                    zonePt = spt;
                                }
                            }
                        }
                        for (int i = 0; i < 16; i++) {
                            double ang = (2.0 * Math.PI * i) / 16.0;
                            lvl.sendParticles(zonePt,
                                    z.center.x + Math.cos(ang) * z.radiusBlocks, z.center.y + 0.3, z.center.z + Math.sin(ang) * z.radiusBlocks,
                                    1, 0, 0.03, 0, 0.01);
                        }
                        if (z.onStayBlocks != null && !z.onStayBlocks.isEmpty()) {
                            for (UUID inUuid : new ArrayList<>(z.insideEntities)) {
                                net.minecraft.world.entity.Entity ent = lvl.getEntity(inUuid);
                                if (ent instanceof LivingEntity le && le.isAlive()) {
                                    com.dndmod.dndmod.spell.custom.script.ScriptExecutionEngine.executeZoneEvent(
                                            dd, caster, le, z.center, z.castLevel, z.extraFlatBonus, z.onStayBlocks);
                                }
                            }
                        }
                    }
                }
            } finally {
                IN_CUSTOM_EFFECT.set(Boolean.FALSE);
            }
        }

        // 6b. Отслеживаемые статусы (повторный спасбросок в конце хода каждые 120 тиков / снятие при уроне)
        for (ActiveTrackedStatus s : new ArrayList<>(ACTIVE_TRACKED_STATUSES)) {
            ServerPlayer caster = s.casterUuid != null ? server.getPlayerList().getPlayer(s.casterUuid) : null;
            if (s.concentration && (caster == null || !s.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL)))) {
                ACTIVE_TRACKED_STATUSES.remove(s);
                net.minecraft.server.level.ServerLevel concLvl = server.getLevel(s.dimension);
                if (concLvl != null && concLvl.getEntity(s.targetUuid) instanceof LivingEntity le) {
                    net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(s.effectId).ifPresent(le::removeEffect);
                }
                continue;
            }
            if (--s.remainingTicks <= 0) {
                ACTIVE_TRACKED_STATUSES.remove(s);
                continue;
            }
            net.minecraft.server.level.ServerLevel lvl = server.getLevel(s.dimension);
            if (lvl == null) continue;
            net.minecraft.world.entity.Entity ent = lvl.getEntity(s.targetUuid);
            if (!(ent instanceof LivingEntity target) || !target.isAlive()) {
                ACTIVE_TRACKED_STATUSES.remove(s);
                continue;
            }
            var optHolder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(s.effectId);
            if (optHolder.isEmpty() || !target.hasEffect(optHolder.get())) {
                ACTIVE_TRACKED_STATUSES.remove(s);
                continue;
            }
            if (s.saveStat != null && ++s.saveAccum >= 120) {
                s.saveAccum = 0;
                SpellCombatHelper.SavingThrowOutcome outcome = SpellCombatHelper.performSavingThrow(
                        caster, target, s.saveStat, null, s.saveDc, false, s.spellId + " (конец хода)");
                if (outcome.succeeded()) {
                    target.removeEffect(optHolder.get());
                    ACTIVE_TRACKED_STATUSES.remove(s);
                }
            }
        }

        // 7. Временные стены, трудная местность, тьма/тишина, полёт, AI-контроль и превращения
        CustomWorldMagicManager.tickServer(server);
    }

    private static DataDrivenSpell resolveCustomSpell(String id) {
        if (id == null) return null;
        Spell s = SpellRegistry.getSpell(id);
        if (s instanceof DataDrivenSpell dd) return dd;
        if (ManeuverRegistry.getManeuver(id) instanceof DataDrivenManeuver dm) return dm.getDelegate();
        return null;
    }

    private static void terminateConcentrationIfMatching(ServerPlayer caster, boolean spellConcentrated, String spellId) {
        if (spellConcentrated && caster != null
                && spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
            ConcentrationManager.terminateConcentration(caster);
        }
    }

    public static void onConcentrationEnd(ServerPlayer caster, String spellId) {
        if (caster == null || spellId == null) return;
        UUID uuid = caster.getUUID();
        List<ActiveMark> marks = ACTIVE_MARKS.get(uuid);
        if (marks != null) marks.removeIf(m -> m.concentration && spellId.equals(m.spellId));
        List<ActiveWeaponTrigger> wt = ACTIVE_WEAPON_TRIGGERS.get(uuid);
        if (wt != null) wt.removeIf(t -> t.concentration && spellId.equals(t.spellId));
        List<ActiveReactionTrigger> rt = ACTIVE_REACTION_TRIGGERS.get(uuid);
        if (rt != null) rt.removeIf(r -> r.concentration && spellId.equals(r.spellId));
        List<ActiveScriptTrigger> st = ACTIVE_SCRIPT_TRIGGERS.get(uuid);
        if (st != null) st.removeIf(s -> s.concentration && spellId.equals(s.spellId));
        ACTIVE_ZONES.removeIf(z -> z.casterUuid.equals(uuid) && z.concentration && spellId.equals(z.spellId));
        ACTIVE_SCRIPT_ZONES.removeIf(z -> z.casterUuid.equals(uuid) && z.concentration && spellId.equals(z.spellId));
        for (List<ActiveRollBonus> bl : ACTIVE_ROLL_BONUSES.values()) {
            bl.removeIf(b -> b.concentration && uuid.equals(b.casterUuid) && spellId.equals(b.sourceId));
        }
        MinecraftServer server = caster.getServer();
        for (ActiveTrackedStatus s : new ArrayList<>(ACTIVE_TRACKED_STATUSES)) {
            if (s.concentration && uuid.equals(s.casterUuid) && spellId.equals(s.spellId)) {
                ACTIVE_TRACKED_STATUSES.remove(s);
                if (server != null) {
                    net.minecraft.server.level.ServerLevel lvl = server.getLevel(s.dimension);
                    if (lvl != null && lvl.getEntity(s.targetUuid) instanceof LivingEntity le) {
                        net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(s.effectId).ifPresent(le::removeEffect);
                    }
                }
            }
        }
        CustomWorldMagicManager.onConcentrationEnd(caster, spellId);
    }

    public static void onEntityDeath(LivingEntity entity) {
        if (entity == null) return;
        UUID deadUuid = entity.getUUID();
        ACTIVE_ROLL_BONUSES.remove(deadUuid);
        ACTIVE_TRACKED_STATUSES.removeIf(s -> deadUuid.equals(s.targetUuid));
        for (List<ActiveMark> list : ACTIVE_MARKS.values()) {
            list.removeIf(m -> deadUuid.equals(m.targetUuid));
        }
        if (entity instanceof ServerPlayer) {
            clearForPlayer(deadUuid);
        }
    }

    public static void clearForPlayer(UUID playerUuid) {
        if (playerUuid == null) return;
        ACTIVE_MARKS.remove(playerUuid);
        ACTIVE_WEAPON_TRIGGERS.remove(playerUuid);
        ACTIVE_REACTION_TRIGGERS.remove(playerUuid);
        ACTIVE_SCRIPT_TRIGGERS.remove(playerUuid);
        ACTIVE_ROLL_BONUSES.remove(playerUuid);
        ACTIVE_ZONES.removeIf(z -> playerUuid.equals(z.casterUuid));
        ACTIVE_SCRIPT_ZONES.removeIf(z -> playerUuid.equals(z.casterUuid));
        ACTIVE_TRACKED_STATUSES.removeIf(s -> playerUuid.equals(s.casterUuid) || playerUuid.equals(s.targetUuid));
    }

    public static void clearAll() {
        ACTIVE_MARKS.clear();
        ACTIVE_WEAPON_TRIGGERS.clear();
        ACTIVE_REACTION_TRIGGERS.clear();
        ACTIVE_SCRIPT_TRIGGERS.clear();
        ACTIVE_ROLL_BONUSES.clear();
        ACTIVE_ZONES.clear();
        ACTIVE_SCRIPT_ZONES.clear();
        ACTIVE_TRACKED_STATUSES.clear();
    }
}
