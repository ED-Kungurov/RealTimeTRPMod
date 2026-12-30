package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.spell.MagicSchool;
import com.dndmod.dndmod.spell.custom.script.AbilityScript;
import com.dndmod.dndmod.spell.custom.script.AbilityScriptCompiler;
import com.dndmod.dndmod.weapon.DamageType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * JSON-схема активного заклинания, пригодная для обмена файлами и будущего внутриигрового редактора.
 */
public class SpellDefinition {

    private static final Pattern ID_PATTERN = Pattern.compile("^[a-z0-9_]{2,64}$");
    private static final Set<String> VALID_ABILITY_KINDS = Set.of(
            "SPELL", "CLASS_ABILITY", "RACIAL_ABILITY", "MANEUVER", "PASSIVE_FEATURE"
    );
    private static final Set<String> VALID_RECHARGE_MODES = Set.of(
            "SHORT_REST", "LONG_REST", "PER_DAY", "COOLDOWN_SEC"
    );
    private static final Set<String> VALID_TARGET_MODES = Set.of("SELF", "SINGLE", "MULTI", "POINT", "AOE_SELF", "AOE_POINT");
    private static final Set<String> VALID_RESOLUTION_TYPES = Set.of("AUTO", "SPELL_ATTACK", "SAVING_THROW");
    private static final Set<String> VALID_EXECUTION_MODES = Set.of("INSTANT", "ON_WEAPON_HIT", "REACTION_TRIGGER", "AURA", "PERSISTENT_ZONE");
    private static final Set<String> VALID_REACTION_CONDITIONS = Set.of("ON_MELEE_HIT", "ON_ANY_HIT", "ON_ATTACKED");
    private static final Set<String> VALID_TRIGGERS = Set.of(
            "ON_CAST", "ON_HIT", "ON_SAVE_FAIL", "ON_SAVE_PASS", "ON_WEAPON_HIT", "REACTION_TRIGGER", "AURA_TICK", "ZONE_TICK"
    );
    private static final Set<String> VALID_EFFECT_TYPES = Set.of(
            "DAMAGE", "HEAL", "TEMP_HP", "APPLY_EFFECT", "REMOVE_EFFECT", "TELEPORT", "KNOCKBACK", "PULL", "LIGHT",
            "AC_BONUS", "RESISTANCE", "VULNERABILITY", "IMMUNITY", "MARK", "ADVANTAGE"
    );
    private static final Set<String> VALID_TARGET_SCOPES = Set.of("TARGET", "CASTER");
    private static final Set<String> VALID_ADVANTAGE_MODES = Set.of(
            "ATTACK_ADV", "ATTACK_DISADV", "DEFENSE_DISADV", "DEFENSE_ADV",
            "SAVE_ADV", "SAVE_DISADV", "SKILL_ADV", "SKILL_DISADV"
    );

    public int schemaVersion = 1;
    public String abilityKind = "SPELL"; // SPELL, CLASS_ABILITY, RACIAL_ABILITY, MANEUVER, PASSIVE_FEATURE
    public String id = "";
    public String nameRu = "";
    public String nameEn = "";
    public String descriptionRu = "";
    public String descriptionEn = "";
    public String iconPreset = "";
    public String customIconBase64 = "";
    public String builtinBehavior = "";
    public String pairedParentSpellId = "";
    public java.util.Map<String, int[]> nodePositions = new java.util.LinkedHashMap<>();
    public AbilityScript script = null;
    public List<MaterialEntry> optionalMaterials = new ArrayList<>();
    public List<MaterialEntry> consumedMaterials = new ArrayList<>();
    public List<ResourceCost> resourceCosts = new ArrayList<>();

    public static class MaterialEntry {
        public String itemId = "";
        public int count = 1;
        public boolean consume = false;

        public MaterialEntry() {}

        public MaterialEntry(String itemId, int count, boolean consume) {
            this.itemId = itemId != null ? itemId : "";
            this.count = Math.max(1, count);
            this.consume = consume;
        }
    }

    public static class ResourceCost {
        public String resourceType = "CLASS_RESOURCE";
        public int amount = 1;
        public String amountExpr = "";

        public ResourceCost() {}

        public ResourceCost(String resourceType, int amount) {
            this(resourceType, amount, "");
        }

        public ResourceCost(String resourceType, int amount, String amountExpr) {
            this.resourceType = resourceType != null ? resourceType : "CLASS_RESOURCE";
            this.amount = Math.max(1, amount);
            this.amountExpr = amountExpr != null ? amountExpr.trim() : "";
        }
    }

    public String school = "EVOCATION";
    public int level = 1;
    public boolean bonusAction = false;
    public boolean verbal = true;
    public boolean somatic = true;
    public boolean material = false;
    public String materialItem = "";
    public int materialCount = 1;
    public int emeraldCost = 0;
    public boolean concentration = false;
    public boolean ritual = false;
    public boolean requiresSight = false;
    public int durationSeconds = 0;

    public List<String> allowedClasses = new ArrayList<>();
    public List<String> allowedSubclasses = new ArrayList<>();
    public List<String> allowedRaces = new ArrayList<>();
    public List<String> allowedSubraces = new ArrayList<>();
    public List<String> allowedDragonAncestries = new ArrayList<>();
    public List<String> allowedSubclassOptions = new ArrayList<>();
    public String castingStat = "AUTO"; // AUTO или имя AbilityType
    public List<CustomResourcePoolSpec> customPools = new ArrayList<>();
    public List<CastOptionSpec> castOptions = new ArrayList<>();
    public int minLevel = 1;
    public boolean autoKnown = false;

    public static class CastOptionSpec {
        public String optionId = "";
        public String label = "";

        public CastOptionSpec() {}

        public CastOptionSpec(String optionId, String label) {
            this.optionId = optionId != null ? optionId.trim() : "";
            this.label = (label != null && !label.isBlank()) ? label.trim() : this.optionId;
        }
    }

    public RuntimeSpec runtime = new RuntimeSpec();
    public ManeuverSpec maneuver = new ManeuverSpec();
    public TargetingSpec targeting = new TargetingSpec();
    public ResolutionSpec resolution = new ResolutionSpec();
    public ScalingSpec scaling = new ScalingSpec();
    public List<EffectSpec> effects = new ArrayList<>();
    public VfxSpec vfx = new VfxSpec();
    public AoEVisualEffectSpec aoeEffect = new AoEVisualEffectSpec();

    public static class CustomResourcePoolSpec {
        public String poolId = "";
        public String maxExpr = "1";
        public int cost = 1;
        public String recharge = "LONG_REST"; // SHORT_REST, LONG_REST, PER_DAY, COOLDOWN_SEC
        public int cooldownSeconds = 0;

        public CustomResourcePoolSpec() {}

        public CustomResourcePoolSpec(String poolId, String maxExpr, int cost, String recharge, int cooldownSeconds) {
            this.poolId = poolId != null ? poolId : "";
            this.maxExpr = (maxExpr != null && !maxExpr.isBlank()) ? maxExpr : "1";
            this.cost = Math.max(1, cost);
            this.recharge = (recharge != null && !recharge.isBlank()) ? recharge.toUpperCase(Locale.ROOT) : "LONG_REST";
            this.cooldownSeconds = Math.max(0, cooldownSeconds);
        }
    }

    public boolean isManeuver() {
        return "MANEUVER".equalsIgnoreCase(abilityKind);
    }

    public boolean isClassAbility() {
        return "CLASS_ABILITY".equalsIgnoreCase(abilityKind);
    }

    public boolean isRacialAbility() {
        return "RACIAL_ABILITY".equalsIgnoreCase(abilityKind);
    }

    public boolean isPassiveFeature() {
        return "PASSIVE_FEATURE".equalsIgnoreCase(abilityKind);
    }

    public boolean isFeatureLike() {
        return isClassAbility() || isRacialAbility() || isPassiveFeature();
    }

    public static class ManeuverSpec {
        public int superiorityDieCost = 1;
        public boolean addSuperiorityDieToEffect = true;
        public boolean requiresBattleMaster = true;
    }

    public static class RuntimeSpec {
        public String executionMode = "INSTANT"; // INSTANT, ON_WEAPON_HIT, REACTION_TRIGGER, AURA, PERSISTENT_ZONE
        public boolean weaponMeleeOnly = true;
        public boolean consumeOnTrigger = true;
        public String reactionCondition = "ON_MELEE_HIT"; // ON_MELEE_HIT, ON_ANY_HIT, ON_ATTACKED
        public int reactionCooldownTicks = 20;
        public int tickIntervalTicks = 20;
        public boolean hasRecastHandler = false;
        public boolean recastFreeSlot = true;
        public boolean selectSpellSlotToRestore = false;
    }

    public static class ScalingSpec {
        public int upcastBonusDamageDice = 0;
        public int upcastBonusHealDice = 0;
        public int upcastBonusDurationSeconds = 0;
        public double upcastBonusAoeFeet = 0.0;
        public double upcastBonusRangeFeet = 0.0;
        public int upcastBonusAc = 0;
        public boolean cantripScalingAllDamage = false;
    }

    public static class TargetingSpec {
        public String mode = "SINGLE"; // SELF, SINGLE, MULTI, POINT, AOE_SELF, AOE_POINT
        public double rangeFeet = 60.0;
        public String aoeShape = "NONE"; // NONE, SPHERE, CONE, LINE, CYLINDER, CUBE
        public double aoeSizeFeet = 15.0;
        public double aoeWidthFeet = 6.0;
        public double aoeHeightFeet = 15.0;
        public double aoeAngleDeg = 30.0;
        public int maxTargets = 1;
        public String maxTargetsExpr = "";
        public int upcastExtraTargets = 0;
        public boolean selfTargetableOnAir = false;
        public boolean includeCaster = false;
        public String targetFilter = "ALL"; // ALL, ENEMIES, ALLIES, SELF_AND_ALLIES, UNDEAD, LIVING
    }

    public static class ResolutionSpec {
        public String type = "SPELL_ATTACK"; // AUTO, SPELL_ATTACK, SAVING_THROW
        public String saveStat = "DEXTERITY";
        public String onSaveSuccess = "HALF_DAMAGE"; // NONE, HALF_DAMAGE, HALF_DAMAGE_NO_STATUS
        public boolean disadvantageAgainstUndeadFiend = false;
        public int projectiles = 1;
        public int upcastExtraProjectiles = 0;
    }

    public static class EffectSpec {
        public String trigger = "ON_HIT"; // ON_CAST, ON_HIT, ON_SAVE_FAIL, ON_SAVE_PASS
        public String type = "DAMAGE"; // DAMAGE, HEAL, TEMP_HP, APPLY_EFFECT, REMOVE_EFFECT, TELEPORT, KNOCKBACK, PULL, LIGHT
        public int diceCount = 1;
        public int diceSides = 6;
        public int flatBonus = 0;
        public boolean addSpellMod = false;
        public boolean addProficiency = false;
        public int upcastDiceCount = 0;
        public int upcastFlatBonus = 0;
        public boolean cantripScaling = false;
        public String damageType = "FIRE";
        public double lifestealRatio = 0.0;
        public String effectId = "";
        public int durationTicks = 200;
        public int amplifier = 0;
        public boolean ambient = false;
        public boolean showParticles = true;
        public double strength = 1.0;
        public double verticalBoost = 0.2;
        public boolean removeAllHarmful = false;
        public String targetScope = "TARGET"; // TARGET, CASTER
        public String advantageMode = "ATTACK_ADV"; // ATTACK_ADV, ATTACK_DISADV, DEFENSE_DISADV, DEFENSE_ADV, SAVE_ADV, SAVE_DISADV
        public boolean consumeOnUse = false;
    }

    public static class VfxSpec {
        public String shape = "BURST"; // NONE, BEAM, BURST, CONE, RING, COLUMN, TARGET_HALO
        public String particleId = "minecraft:enchant";
        public int particleCount = 16;
        public double spread = 0.35;
        public double speed = 0.05;
        public float dustR = 0.4f;
        public float dustG = 0.7f;
        public float dustB = 1.0f;
        public float dustScale = 1.0f;
        public String castSound = "minecraft:entity.evoker.cast_spell";
        public float castVolume = 1.0f;
        public float castPitch = 1.0f;
        public String impactSound = "";
        public float impactVolume = 1.0f;
        public float impactPitch = 1.0f;
    }

    /**
     * Настройки послойного визуального и боевого эффекта области (AoE) для AoEGeometryHelper.
     */
    public static class AoEVisualEffectSpec {
        public boolean enabled = false;
        public String blockId = "dndmod:fire_wave";
        public String spreadMode = "CENTER_OUT";   // CENTER_OUT, OUTSIDE_IN, INSTANT, BOTTOM_UP
        public String dissolveMode = "CENTER_OUT"; // CENTER_OUT, OUTSIDE_IN, INSTANT
        public double expandDurationSec = 0.6;
        public double dissolveDelaySec = 0.35;
        public double dissolveDurationSec = 0.55;
        public boolean damageLayerByLayer = true;
        public boolean hollowShellOnly = false;
        public double blockDensity = 1.0;
        public boolean onlyInAir = true;
        public String trailParticleId = "minecraft:flame";
        public int particlesPerLayer = 10;
        public String colorHex = "#FF7A18";
    }

    public void normalizeDefaults() {
        if (allowedClasses == null) allowedClasses = new ArrayList<>();
        if (allowedSubclasses == null) allowedSubclasses = new ArrayList<>();
        if (allowedRaces == null) allowedRaces = new ArrayList<>();
        if (allowedSubraces == null) allowedSubraces = new ArrayList<>();
        if (allowedDragonAncestries == null) allowedDragonAncestries = new ArrayList<>();
        if (allowedSubclassOptions == null) allowedSubclassOptions = new ArrayList<>();
        if (castingStat == null || castingStat.isBlank()) castingStat = "AUTO";
        if (customPools == null) customPools = new ArrayList<>();
        if (castOptions == null) castOptions = new ArrayList<>();
        for (CustomResourcePoolSpec p : customPools) {
            if (p == null) continue;
            if (p.poolId == null) p.poolId = "";
            if (p.maxExpr == null || p.maxExpr.isBlank()) p.maxExpr = "1";
            p.cost = Math.max(1, p.cost);
            if (p.recharge == null || p.recharge.isBlank()) p.recharge = "LONG_REST";
            p.recharge = p.recharge.toUpperCase(Locale.ROOT);
            p.cooldownSeconds = Math.max(0, p.cooldownSeconds);
        }
        if (abilityKind == null || abilityKind.isBlank()) abilityKind = "SPELL";
        if (customIconBase64 == null) customIconBase64 = "";
        if (builtinBehavior == null) builtinBehavior = "";
        if (nodePositions == null) nodePositions = new java.util.LinkedHashMap<>();
        if (optionalMaterials == null) optionalMaterials = new ArrayList<>();
        if (consumedMaterials == null) consumedMaterials = new ArrayList<>();
        if (resourceCosts == null) resourceCosts = new ArrayList<>();
        if (runtime == null) runtime = new RuntimeSpec();
        if (maneuver == null) maneuver = new ManeuverSpec();
        maneuver.superiorityDieCost = Math.max(0, Math.min(4, maneuver.superiorityDieCost));
        if (targeting == null) targeting = new TargetingSpec();
        if (resolution == null) resolution = new ResolutionSpec();
        if (scaling == null) scaling = new ScalingSpec();
        if (effects == null) effects = new ArrayList<>();
        if (vfx == null) vfx = new VfxSpec();
        if (aoeEffect == null) aoeEffect = new AoEVisualEffectSpec();
        if (aoeEffect.blockId == null) aoeEffect.blockId = "dndmod:fire_wave";
        if (aoeEffect.spreadMode == null || aoeEffect.spreadMode.isBlank()) aoeEffect.spreadMode = "CENTER_OUT";
        if (aoeEffect.dissolveMode == null || aoeEffect.dissolveMode.isBlank()) aoeEffect.dissolveMode = "CENTER_OUT";
        aoeEffect.expandDurationSec = Math.max(0.05, Math.min(5.0, aoeEffect.expandDurationSec));
        aoeEffect.dissolveDelaySec = Math.max(0.0, Math.min(5.0, aoeEffect.dissolveDelaySec));
        aoeEffect.dissolveDurationSec = Math.max(0.05, Math.min(5.0, aoeEffect.dissolveDurationSec));
        aoeEffect.blockDensity = Math.max(0.1, Math.min(1.0, aoeEffect.blockDensity));
        aoeEffect.particlesPerLayer = Math.max(0, Math.min(60, aoeEffect.particlesPerLayer));
        if (aoeEffect.trailParticleId == null) aoeEffect.trailParticleId = "minecraft:flame";
        if (aoeEffect.colorHex == null || aoeEffect.colorHex.isBlank()) aoeEffect.colorHex = "#FF7A18";
        if (school == null) school = "EVOCATION";
        if (runtime.executionMode == null || runtime.executionMode.isBlank()) runtime.executionMode = "INSTANT";
        if (runtime.reactionCondition == null || runtime.reactionCondition.isBlank()) runtime.reactionCondition = "ON_MELEE_HIT";
        runtime.tickIntervalTicks = Math.max(5, runtime.tickIntervalTicks);
        runtime.reactionCooldownTicks = Math.max(0, runtime.reactionCooldownTicks);
        if (targeting.mode == null) targeting.mode = "SINGLE";
        if (targeting.maxTargetsExpr == null) targeting.maxTargetsExpr = "";
        if (targeting.aoeShape == null) targeting.aoeShape = "NONE";
        if (targeting.aoeWidthFeet <= 0.0) targeting.aoeWidthFeet = 6.0;
        if (targeting.aoeHeightFeet <= 0.0) targeting.aoeHeightFeet = 15.0;
        if (targeting.aoeAngleDeg <= 0.0) targeting.aoeAngleDeg = 30.0;
        if (targeting.targetFilter == null) targeting.targetFilter = "ALL";
        if (resolution.type == null) resolution.type = "AUTO";
        if (resolution.saveStat == null) resolution.saveStat = "DEXTERITY";
        if (resolution.onSaveSuccess == null) resolution.onSaveSuccess = "HALF_DAMAGE";
        for (EffectSpec eff : effects) {
            if (eff == null) continue;
            if (eff.trigger == null || eff.trigger.isBlank()) eff.trigger = "ON_HIT";
            if (eff.targetScope == null || eff.targetScope.isBlank()) eff.targetScope = "TARGET";
            if (eff.advantageMode == null || eff.advantageMode.isBlank()) eff.advantageMode = "ATTACK_ADV";
        }
        if (script != null && !script.isEmpty()) {
            script.normalizeDefaults();
            AbilityScriptCompiler.syncMetadataFromScript(this);
        }
    }

    public List<String> validate() {
        normalizeDefaults();
        List<String> errors = new ArrayList<>();

        if (id == null || !ID_PATTERN.matcher(id).matches()) {
            errors.add("Invalid spell id (expected lowercase a-z0-9_, 2..64 chars): " + id);
        }
        if (customIconBase64 != null && customIconBase64.length() > 32768) {
            errors.add("Custom icon PNG is too large (max 32768 Base64 chars)");
        }
        if (!VALID_ABILITY_KINDS.contains(abilityKind.toUpperCase(Locale.ROOT))) {
            errors.add("Invalid abilityKind (expected SPELL, CLASS_ABILITY, RACIAL_ABILITY, MANEUVER, PASSIVE_FEATURE): " + abilityKind);
        }
        if (!"AUTO".equalsIgnoreCase(castingStat)) {
            try {
                AbilityType.valueOf(castingStat.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                errors.add("Invalid castingStat: " + castingStat);
            }
        }
        for (String rId : allowedRaces) {
            boolean matched = false;
            for (com.dndmod.dndmod.character.CharacterRace r : com.dndmod.dndmod.character.CharacterRace.values()) {
                if (r.getId().equalsIgnoreCase(rId) || r.name().equalsIgnoreCase(rId)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                errors.add("Unknown race in allowedRaces: " + rId);
            }
        }
        for (String srId : allowedSubraces) {
            boolean matched = false;
            for (com.dndmod.dndmod.character.CharacterSubrace sr : com.dndmod.dndmod.character.CharacterSubrace.values()) {
                if (sr.getId().equalsIgnoreCase(srId) || sr.name().equalsIgnoreCase(srId)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                errors.add("Unknown subrace in allowedSubraces: " + srId);
            }
        }
        for (String daId : allowedDragonAncestries) {
            boolean matched = false;
            for (com.dndmod.dndmod.character.DragonAncestry da : com.dndmod.dndmod.character.DragonAncestry.values()) {
                if (da != com.dndmod.dndmod.character.DragonAncestry.NONE
                        && (da.getId().equalsIgnoreCase(daId) || da.name().equalsIgnoreCase(daId))) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                errors.add("Unknown dragon ancestry in allowedDragonAncestries: " + daId);
            }
        }
        for (int i = 0; i < customPools.size(); i++) {
            CustomResourcePoolSpec p = customPools.get(i);
            if (p == null) continue;
            if (!VALID_RECHARGE_MODES.contains(p.recharge.toUpperCase(Locale.ROOT))) {
                errors.add("Invalid recharge mode on customPool #" + i + ": " + p.recharge);
            }
            if (p.cost < 1) {
                errors.add("Invalid cost on customPool #" + i + ": " + p.cost);
            }
        }
        if (maneuver.superiorityDieCost < 0 || maneuver.superiorityDieCost > 4) {
            errors.add("Invalid maneuver.superiorityDieCost (expected 0..4): " + maneuver.superiorityDieCost);
        }
        if (level < 0 || level > 5) {
            errors.add("Invalid spell level (expected 0..5): " + level);
        }
        if (minLevel < 1 || minLevel > 10) {
            errors.add("Invalid minLevel (expected 1..10): " + minLevel);
        }
        try {
            MagicSchool.valueOf(school.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add("Unknown school: " + school);
        }

        String execUpper = runtime.executionMode.toUpperCase(Locale.ROOT);
        if (!VALID_EXECUTION_MODES.contains(execUpper)) {
            errors.add("Invalid runtime.executionMode: " + runtime.executionMode);
        }
        String reactUpper = runtime.reactionCondition.toUpperCase(Locale.ROOT);
        if (!VALID_REACTION_CONDITIONS.contains(reactUpper)) {
            errors.add("Invalid runtime.reactionCondition: " + runtime.reactionCondition);
        }

        String modeUpper = targeting.mode.toUpperCase(Locale.ROOT);
        if (!VALID_TARGET_MODES.contains(modeUpper)) {
            errors.add("Invalid targeting.mode: " + targeting.mode);
        }
        if (targeting.aoeShape != null && !targeting.aoeShape.isEmpty()) {
            try {
                com.dndmod.dndmod.spell.Spell.AoEShape.valueOf(targeting.aoeShape.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                errors.add("Invalid targeting.aoeShape: " + targeting.aoeShape);
            }
        }

        String resUpper = resolution.type.toUpperCase(Locale.ROOT);
        if (!VALID_RESOLUTION_TYPES.contains(resUpper)) {
            errors.add("Invalid resolution.type: " + resolution.type);
        }
        if ("SAVING_THROW".equals(resUpper)) {
            try {
                AbilityType.valueOf(resolution.saveStat.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                errors.add("Invalid resolution.saveStat: " + resolution.saveStat);
            }
        }

        for (String clsId : allowedClasses) {
            boolean matched = false;
            for (CharacterClass c : CharacterClass.values()) {
                if (c.getId().equalsIgnoreCase(clsId) || c.name().equalsIgnoreCase(clsId)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                errors.add("Unknown character class in allowedClasses: " + clsId);
            }
        }

        for (int i = 0; i < effects.size(); i++) {
            EffectSpec eff = effects.get(i);
            if (eff == null || eff.type == null) {
                errors.add("Effect #" + i + " has null type");
                continue;
            }
            String triggerUpper = eff.trigger != null ? eff.trigger.toUpperCase(Locale.ROOT) : "ON_HIT";
            if (!VALID_TRIGGERS.contains(triggerUpper)) {
                errors.add("Invalid effect #" + i + " trigger: " + eff.trigger);
            }
            String scopeUpper = eff.targetScope != null ? eff.targetScope.toUpperCase(Locale.ROOT) : "TARGET";
            if (!VALID_TARGET_SCOPES.contains(scopeUpper)) {
                errors.add("Invalid effect #" + i + " targetScope: " + eff.targetScope);
            }
            String effType = eff.type.toUpperCase(Locale.ROOT);
            if (!VALID_EFFECT_TYPES.contains(effType)) {
                errors.add("Invalid effect #" + i + " type: " + eff.type);
            }
            if ("ADVANTAGE".equals(effType)) {
                String advUpper = eff.advantageMode != null ? eff.advantageMode.toUpperCase(Locale.ROOT) : "ATTACK_ADV";
                if (!VALID_ADVANTAGE_MODES.contains(advUpper)) {
                    errors.add("Invalid advantageMode on effect #" + i + ": " + eff.advantageMode);
                }
            }
            boolean checksDamageType = "DAMAGE".equals(effType) || "MARK".equals(effType)
                    || (("RESISTANCE".equals(effType) || "VULNERABILITY".equals(effType) || "IMMUNITY".equals(effType))
                    && eff.damageType != null && !eff.damageType.isEmpty() && !"ALL".equalsIgnoreCase(eff.damageType));
            if (checksDamageType && eff.damageType != null && !eff.damageType.isEmpty()) {
                try {
                    DamageType.valueOf(eff.damageType.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    errors.add("Invalid damageType on effect #" + i + ": " + eff.damageType);
                }
            }
        }

        return errors;
    }

    /**
     * Пример готового заклинания для быстрой проверки редактора и JSON-движка.
     */
    public static SpellDefinition createExampleArcaneBolt() {
        SpellDefinition def = new SpellDefinition();
        def.id = "arcane_bolt_example";
        def.nameRu = "Магическая стрела (Пример)";
        def.nameEn = "Arcane Bolt (Example)";
        def.descriptionRu = "Выпускает сгусток силовой энергии (2d8 урона силой, +1d8 за уровень ячейки выше 1-го).";
        def.descriptionEn = "Fires a bolt of pure force energy (2d8 force damage, +1d8 per slot level above 1st).";
        def.iconPreset = "magic_missile";
        def.school = "EVOCATION";
        def.level = 1;
        def.bonusAction = false;
        def.verbal = true;
        def.somatic = true;
        def.material = false;
        def.allowedClasses = new ArrayList<>(List.of("wizard", "sorcerer", "warlock", "bard", "cleric"));

        def.targeting.mode = "SINGLE";
        def.targeting.rangeFeet = 90.0;
        def.targeting.maxTargets = 1;

        def.resolution.type = "SPELL_ATTACK";
        def.resolution.projectiles = 1;

        EffectSpec dmg = new EffectSpec();
        dmg.trigger = "ON_HIT";
        dmg.type = "DAMAGE";
        dmg.diceCount = 2;
        dmg.diceSides = 8;
        dmg.upcastDiceCount = 1;
        dmg.damageType = "FORCE";
        def.effects.add(dmg);

        def.vfx.shape = "BEAM";
        def.vfx.particleId = "minecraft:end_rod";
        def.vfx.particleCount = 14;
        def.vfx.spread = 0.2;
        def.vfx.speed = 0.04;
        def.vfx.castSound = "minecraft:entity.illusioner.cast_spell";
        def.vfx.impactSound = "minecraft:entity.amethyst_block.chime";
        return def;
    }
}
