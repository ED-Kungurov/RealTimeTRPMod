package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.CharacterSubrace;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.spell.AbjureEnemySpell;
import com.dndmod.dndmod.spell.ConcentrationManager;
import com.dndmod.dndmod.spell.MagicSchool;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.script.ScriptExecutionEngine;
import com.dndmod.dndmod.spell.custom.script.ScriptFormulaEvaluator;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.spell.helper.SpellMaterialHelper;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.dndmod.dndmod.util.ClientBridge;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Заклинание, полностью описанное JSON-файлом ({@link SpellDefinition}).
 * Работает внутри единого {@link SpellRegistry} и использует общую боевую математику мода.
 */
public class DataDrivenSpell extends Spell {

    private static final ThreadLocal<Double> CAST_BONUS_AOE_FEET = ThreadLocal.withInitial(() -> 0.0);
    private static final ThreadLocal<Integer> EXTRA_FLAT_BONUS = ThreadLocal.withInitial(() -> 0);

    private final SpellDefinition def;
    private final Set<String> allowedSubclasses;
    private final Set<String> allowedRaces;
    private final Set<String> allowedSubraces;
    private final Set<String> allowedDragonAncestries;
    private final Set<String> allowedSubclassOptions;
    private final boolean healingSpell;
    private final boolean harmfulSpell;

    private static SpellDefinition prepareDefinition(SpellDefinition def) {
        // БАГФИКС: Ранее super(...) в DataDrivenSpell читал def.level/components/range/saveStat ДО вызова def.normalizeDefaults() (который компилирует script).
        // ПРИЧИНА: Порядок инициализации в конструкторе Java не позволял нормализовать def до вызова super(...).
        def.normalizeDefaults();
        return def;
    }

    public DataDrivenSpell(SpellDefinition def) {
        this(prepareDefinition(def), true);
    }

    private DataDrivenSpell(SpellDefinition def, boolean prepared) {
        super(
                def.id,
                nonEmpty(def.nameRu, def.nameEn, def.id),
                parseSchool(def.school),
                Math.max(0, Math.min(5, def.level)),
                def.verbal,
                def.somatic,
                def.material,
                resolveMaterialStack(def),
                Math.max(0, def.emeraldCost),
                def.concentration,
                def.ritual,
                "AUTO".equalsIgnoreCase(def.resolution.type),
                "SAVING_THROW".equalsIgnoreCase(def.resolution.type) ? parseAbility(def.resolution.saveStat) : null,
                Math.max(0.0, def.targeting.rangeFeet),
                findPrimaryDamageType(def),
                parseAllowedClasses(def.allowedClasses)
        );
        this.def = def;
        this.allowedSubclasses = toLowerSet(def.allowedSubclasses);
        this.allowedRaces = toLowerSet(def.allowedRaces);
        this.allowedSubraces = toLowerSet(def.allowedSubraces);
        this.allowedDragonAncestries = toLowerSet(def.allowedDragonAncestries);
        this.allowedSubclassOptions = toLowerSet(def.allowedSubclassOptions);
        this.healingSpell = def.effects.stream().anyMatch(e -> "HEAL".equalsIgnoreCase(e.type));
        this.harmfulSpell = !"AUTO".equalsIgnoreCase(def.resolution.type)
                || getPrimaryDamageType() != null
                || def.effects.stream().anyMatch(e ->
                        "DAMAGE".equalsIgnoreCase(e.type)
                                || "KNOCKBACK".equalsIgnoreCase(e.type)
                                || "PULL".equalsIgnoreCase(e.type));
    }

    private static Set<String> toLowerSet(List<String> list) {
        if (list == null || list.isEmpty()) return Set.of();
        Set<String> out = new HashSet<>();
        for (String s : list) {
            if (s != null && !s.isBlank()) {
                out.add(s.trim().toLowerCase(Locale.ROOT));
            }
        }
        return Set.copyOf(out);
    }

    public SpellDefinition getDefinition() {
        return def;
    }

    public String getAbilityKind() {
        return def.abilityKind != null ? def.abilityKind.toUpperCase(Locale.ROOT) : "SPELL";
    }

    public boolean isClassAbility() {
        return def.isClassAbility();
    }

    public boolean isRacialAbility() {
        return def.isRacialAbility();
    }

    public String getPairedParentSpellId() {
        return def.pairedParentSpellId != null ? def.pairedParentSpellId : "";
    }

    public boolean isSpellSlotRestoreSelector() {
        return def.runtime != null && def.runtime.selectSpellSlotToRestore;
    }

    public int evaluateResourceAmount(SpellDefinition.ResourceCost rc, CharacterData data, int castLevel) {
        if (rc == null) return 1;
        String expr = rc.amountExpr != null ? rc.amountExpr.trim() : "";
        if (expr.isEmpty()) {
            return Math.max(1, rc.amount);
        }
        try {
            return Math.max(1, Integer.parseInt(expr));
        } catch (NumberFormatException ignored) {
            java.util.Map<String, Double> vars = new java.util.HashMap<>();
            vars.put("castLevel", (double) Math.max(1, castLevel));
            vars.put("slotLevel", (double) Math.max(1, castLevel));
            vars.put("baseLevel", (double) Math.max(0, getLevel()));
            vars.put("level", (double) (data != null ? Math.max(1, data.getLevel()) : 1));
            vars.put("prof", (double) (data != null ? data.getProficiencyBonus() : 2));
            return Math.max(1, ScriptFormulaEvaluator.evalInt(
                    expr,
                    data,
                    data != null ? resolveCastingAbility(data) : AbilityType.INTELLIGENCE,
                    data != null ? data.getProficiencyBonus() : 2,
                    Math.max(1, castLevel),
                    vars,
                    Math.max(1, rc.amount)));
        }
    }

    public int getClassResourceCostForLevel(int castLevel) {
        if (def.resourceCosts == null || def.resourceCosts.isEmpty()) return 0;
        int total = 0;
        for (SpellDefinition.ResourceCost rc : def.resourceCosts) {
            if (rc == null || rc.resourceType == null || rc.resourceType.isBlank()) continue;
            String rt = rc.resourceType.toUpperCase(Locale.ROOT);
            if (!"HP".equals(rt) && !"HUNGER".equals(rt) && !"FOOD".equals(rt) && !"LAY_ON_HANDS".equals(rt)) {
                total += evaluateResourceAmount(rc, null, castLevel);
            }
        }
        return total;
    }

    public boolean isPassiveFeature() {
        return def.isPassiveFeature();
    }

    @Override
    public boolean isRequiresSight() {
        return def.requiresSight;
    }

    public boolean isFeatureLike() {
        return def.isFeatureLike();
    }

    public int getMinLevel() {
        return Math.max(1, def.minLevel);
    }

    public Set<String> getAllowedSubclasses() {
        return allowedSubclasses;
    }

    public Set<String> getAllowedRaces() {
        return allowedRaces;
    }

    public Set<String> getAllowedSubraces() {
        return allowedSubraces;
    }

    public Set<String> getAllowedDragonAncestries() {
        return allowedDragonAncestries;
    }

    public Set<String> getAllowedSubclassOptions() {
        return allowedSubclassOptions;
    }

    public String getCastingStat() {
        return def.castingStat != null ? def.castingStat : "AUTO";
    }

    public List<SpellDefinition.CastOptionSpec> getCastOptions() {
        return def.castOptions != null ? def.castOptions : List.of();
    }

    public boolean hasCastOptions() {
        return def.castOptions != null && !def.castOptions.isEmpty();
    }

    public AbilityType resolveCastingAbility(CharacterData data) {
        if (def.castingStat != null && !def.castingStat.isBlank() && !"AUTO".equalsIgnoreCase(def.castingStat)) {
            AbilityType parsed = ScriptFormulaEvaluator.parseAbilityShort(def.castingStat);
            if (parsed != null) return parsed;
        }
        return data != null ? SpellRegistry.getSpellcastingAbility(data.getCharacterClass()) : AbilityType.INTELLIGENCE;
    }

    /**
     * Единая проверка требований: уровень, класс, подкласс, раса, подраса и опции подкласса/наследия/воззвания.
     */
    public boolean isEligibleFor(CharacterClass cls, String subclass, int level,
                                 CharacterRace race, CharacterSubrace subrace,
                                 String subclassOption, String dragonAncestry,
                                 Collection<String> eldritchInvocations) {
        if (level < getMinLevel()) {
            return false;
        }
        if (getAllowedClasses() != null && !getAllowedClasses().isEmpty()) {
            if (cls == null || !getAllowedClasses().contains(cls)) {
                return false;
            }
        }
        if (!allowedSubclasses.isEmpty()) {
            if (subclass == null || !allowedSubclasses.contains(subclass.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (!allowedRaces.isEmpty()) {
            if (race == null || !allowedRaces.contains(race.getId().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (!allowedSubraces.isEmpty()) {
            if (subrace == null || !allowedSubraces.contains(subrace.getId().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (!allowedDragonAncestries.isEmpty()) {
            if (dragonAncestry == null || !allowedDragonAncestries.contains(dragonAncestry.trim().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (!allowedSubclassOptions.isEmpty()) {
            boolean matchedOpt = false;
            if (subclassOption != null && !subclassOption.isBlank()) {
                for (String part : subclassOption.split(",")) {
                    if (allowedSubclassOptions.contains(part.trim().toLowerCase(Locale.ROOT))) {
                        matchedOpt = true;
                        break;
                    }
                }
            }
            if (!matchedOpt && dragonAncestry != null && !dragonAncestry.isBlank()) {
                if (allowedSubclassOptions.contains(dragonAncestry.trim().toLowerCase(Locale.ROOT))) {
                    matchedOpt = true;
                }
            }
            if (!matchedOpt && eldritchInvocations != null) {
                for (String inv : eldritchInvocations) {
                    if (inv != null && allowedSubclassOptions.contains(inv.trim().toLowerCase(Locale.ROOT))) {
                        matchedOpt = true;
                        break;
                    }
                }
            }
            if (!matchedOpt) {
                return false;
            }
        }
        return true;
    }

    public boolean isAutoKnown() {
        return def.autoKnown;
    }

    public boolean supportsRecast() {
        return def.runtime != null && def.runtime.hasRecastHandler;
    }

    public boolean isRecastFreeSlot() {
        return def.runtime == null || def.runtime.recastFreeSlot;
    }

    public boolean hasBuiltinBehavior() {
        return def.builtinBehavior != null && !def.builtinBehavior.isBlank();
    }

    private Spell resolveBuiltin() {
        return hasBuiltinBehavior() ? SpellRegistry.getBuiltinSpell(def.builtinBehavior) : null;
    }

    @Override
    public String getName() {
        boolean ru = ClientBridge.isRussianLocale();
        String primary = ru ? def.nameRu : def.nameEn;
        String fallback = ru ? def.nameEn : def.nameRu;
        if (primary != null && !primary.isEmpty()) return primary;
        if (fallback != null && !fallback.isEmpty()) return fallback;
        return getId();
    }

    @Override
    public String getDescription() {
        boolean ru = ClientBridge.isRussianLocale();
        String primary = ru ? def.descriptionRu : def.descriptionEn;
        String fallback = ru ? def.descriptionEn : def.descriptionRu;
        if (primary != null && !primary.isEmpty()) return primary;
        return fallback != null ? fallback : "";
    }

    @Override
    public String getIconPreset() {
        return def.iconPreset != null ? def.iconPreset : "";
    }

    @Override
    public boolean isBonusAction() {
        return def.bonusAction;
    }

    @Override
    public boolean isHealingSpell() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty()) {
            return builtin.isHealingSpell();
        }
        return healingSpell;
    }

    @Override
    public boolean isHarmful() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty()) {
            return builtin.isHarmful();
        }
        return harmfulSpell;
    }

    @Override
    public AoEShape getAoEShape() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty() && (def.script == null || def.script.isEmpty())) {
            return builtin.getAoEShape();
        }
        if (def.targeting == null
                || (!"AOE_SELF".equalsIgnoreCase(def.targeting.mode) && !"AOE_POINT".equalsIgnoreCase(def.targeting.mode))) {
            return AoEShape.NONE;
        }
        try {
            return AoEShape.valueOf(def.targeting.aoeShape.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return AoEShape.NONE;
        }
    }

    @Override
    public double getAoESizeFeet() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty() && (def.script == null || def.script.isEmpty())) {
            return builtin.getAoESizeFeet();
        }
        if (def.targeting == null
                || (!"AOE_SELF".equalsIgnoreCase(def.targeting.mode) && !"AOE_POINT".equalsIgnoreCase(def.targeting.mode))) {
            return 0.0;
        }
        return Math.max(0.0, def.targeting.aoeSizeFeet + CAST_BONUS_AOE_FEET.get());
    }

    @Override
    public double getAoEHeightFeet() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty() && (def.script == null || def.script.isEmpty())) {
            return builtin.getAoEHeightFeet();
        }
        return Math.max(0.0, def.targeting != null ? def.targeting.aoeHeightFeet : 0.0);
    }

    @Override
    public double getAoEWidthFeet() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty() && (def.script == null || def.script.isEmpty())) {
            return builtin.getAoEWidthFeet();
        }
        return Math.max(0.0, def.targeting != null && def.targeting.aoeWidthFeet > 0 ? def.targeting.aoeWidthFeet : 6.0);
    }

    @Override
    public double getAoEAngleDeg() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty() && (def.script == null || def.script.isEmpty())) {
            return builtin.getAoEAngleDeg();
        }
        return Math.max(1.0, Math.min(89.0, def.targeting != null && def.targeting.aoeAngleDeg > 0 ? def.targeting.aoeAngleDeg : 30.0));
    }

    @Override
    public TargetingMode getTargetingMode(int casterLevel) {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty()) {
            return builtin.getTargetingMode(casterLevel);
        }
        String mode = def.targeting.mode.toUpperCase(Locale.ROOT);
        if ("MULTI".equals(mode)) return TargetingMode.MULTI;
        if ("SINGLE".equals(mode)) {
            if (def.targeting.upcastExtraTargets > 0
                    || def.targeting.maxTargets > 1
                    || ScriptFormulaEvaluator.referencesScaling(def.targeting.maxTargetsExpr)) {
                return TargetingMode.MULTI;
            }
            return TargetingMode.SINGLE;
        }
        return TargetingMode.NONE;
    }

    @Override
    public int getMaxTargets(int castLevel, int casterLevel) {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty()) {
            return builtin.getMaxTargets(castLevel, casterLevel);
        }
        if (def.targeting.maxTargetsExpr != null && !def.targeting.maxTargetsExpr.isBlank()) {
            int evaluated = ScriptFormulaEvaluator.evalStaticTargets(
                    def.targeting.maxTargetsExpr, casterLevel, castLevel, getLevel(), def.targeting.maxTargets);
            int extra = Math.max(0, castLevel - getLevel()) * Math.max(0, def.targeting.upcastExtraTargets);
            return Math.max(1, evaluated + extra);
        }
        int extra = Math.max(0, castLevel - getLevel()) * Math.max(0, def.targeting.upcastExtraTargets);
        return Math.max(1, def.targeting.maxTargets + extra);
    }

    @Override
    public boolean isSelfTargetableOnAirRightClick() {
        Spell builtin = resolveBuiltin();
        if (builtin != null && def.effects.isEmpty() && (def.script == null || def.script.isEmpty())) {
            return builtin.isSelfTargetableOnAirRightClick();
        }
        // БАГФИКС: JSON-заклинания с includeCaster=true или фильтром SELF_AND_ALLIES не могли выбираться
        // на самого кастера по ПКМ в воздухе, если в корневом targeting не было флага selfTargetableOnAir.
        // ПРИЧИНА: Старая логика проверяла исключительно def.targeting.selfTargetableOnAir (по умолчанию false).
        if (def.targeting == null) {
            return false;
        }
        if (def.targeting.selfTargetableOnAir) {
            return true;
        }
        String mode = def.targeting.mode != null ? def.targeting.mode.toUpperCase(Locale.ROOT) : "";
        if ("SELF".equals(mode)) {
            return true;
        }
        if ("SINGLE".equals(mode) || "MULTI".equals(mode)) {
            return def.targeting.includeCaster || "SELF_AND_ALLIES".equalsIgnoreCase(def.targeting.targetFilter);
        }
        return false;
    }

    void castWithFlatBonus(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel, int extraFlatBonus) {
        EXTRA_FLAT_BONUS.set(extraFlatBonus);
        try {
            cast(caster, targets, targetBlockPos, castLevel);
        } finally {
            EXTRA_FLAT_BONUS.remove();
        }
    }

    void executeTriggeredStrikeWithBonus(ServerPlayer caster, LivingEntity target, int castLevel, boolean isCritical, int extraFlatBonus) {
        EXTRA_FLAT_BONUS.set(extraFlatBonus);
        try {
            executeTriggeredStrike(caster, target, castLevel, isCritical);
        } finally {
            EXTRA_FLAT_BONUS.remove();
        }
    }

    @Override
    public void onConcentrationEnd(ServerPlayer caster) {
        caster.getPersistentData().remove("CustomConcLevel_" + getId());
        CustomSpellRuntimeManager.onConcentrationEnd(caster, getId());
        CustomWorldMagicManager.onConcentrationEnd(caster, getId());
        Spell builtin = resolveBuiltin();
        if (builtin != null) {
            builtin.onConcentrationEnd(caster);
        }
    }

    @Override
    public boolean canCast(net.minecraft.world.entity.player.Player player, CharacterData data) {
        if (!super.canCast(player, data)) {
            return false;
        }
        if (player.isCreative()) {
            return true;
        }
        boolean hasFocus = Spell.hasSpellcastingFocus(player);
        if (!hasFocus && def.optionalMaterials != null) {
            for (SpellDefinition.MaterialEntry entry : def.optionalMaterials) {
                if (entry == null || entry.itemId == null || entry.itemId.isBlank()) continue;
                ItemStack req = resolveItemEntry(entry);
                if (!req.isEmpty() && SpellMaterialHelper.countMatchingItemsDeep(player, req) < req.getCount()) {
                    player.displayClientMessage(Component.translatable("message.dndmod.missing_material", req.getHoverName()), true);
                    return false;
                }
            }
        }
        if (def.consumedMaterials != null) {
            for (SpellDefinition.MaterialEntry entry : def.consumedMaterials) {
                if (entry == null || entry.itemId == null || entry.itemId.isBlank()) continue;
                ItemStack req = resolveItemEntry(entry);
                if (!req.isEmpty() && SpellMaterialHelper.countMatchingItemsDeep(player, req) < req.getCount()) {
                    player.displayClientMessage(Component.translatable("message.dndmod.missing_material", req.getHoverName()), true);
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public void consumeMaterials(net.minecraft.world.entity.player.Player player) {
        super.consumeMaterials(player);
        if (player.isCreative()) {
            return;
        }
        boolean hasFocus = Spell.hasSpellcastingFocus(player);
        if (!hasFocus && def.optionalMaterials != null) {
            for (SpellDefinition.MaterialEntry entry : def.optionalMaterials) {
                if (entry == null || !entry.consume || entry.itemId == null || entry.itemId.isBlank()) continue;
                ItemStack req = resolveItemEntry(entry);
                if (!req.isEmpty()) {
                    SpellMaterialHelper.consumeMatchingItemsDeep(player, req, req.getCount());
                }
            }
        }
        if (def.consumedMaterials != null) {
            for (SpellDefinition.MaterialEntry entry : def.consumedMaterials) {
                if (entry == null || entry.itemId == null || entry.itemId.isBlank()) continue;
                ItemStack req = resolveItemEntry(entry);
                if (!req.isEmpty()) {
                    SpellMaterialHelper.consumeMatchingItemsDeep(player, req, req.getCount());
                }
            }
        }
    }

    public boolean hasCustomResourceCosts() {
        return (def.resourceCosts != null && !def.resourceCosts.isEmpty())
                || (def.customPools != null && !def.customPools.isEmpty());
    }

    public boolean hasRequiredResources(ServerPlayer player, CharacterData data) {
        return hasRequiredResources(player, data, Math.max(1, getLevel()));
    }

    public boolean hasRequiredResources(ServerPlayer player, CharacterData data, int castLevel) {
        if (isSpellSlotRestoreSelector()) {
            if (castLevel < 1 || castLevel > 5) {
                player.displayClientMessage(Component.translatable("message.dndmod.spell_slots_full"), true);
                return false;
            }
            if (data.getCurrentSpellSlots(castLevel) >= data.getMaxSpellSlots(castLevel)) {
                player.displayClientMessage(Component.translatable("message.dndmod.spell_slots_full"), true);
                return false;
            }
        }
        if (!hasCustomResourceCosts() || player.isCreative()) return true;
        if (!CustomAbilityResourceManager.canSpendAll(player, data, this)) {
            return false;
        }
        int classResourceTotal = 0;
        for (SpellDefinition.ResourceCost rc : def.resourceCosts) {
            if (rc == null || rc.resourceType == null || rc.resourceType.isBlank()) continue;
            String rt = rc.resourceType.toUpperCase(Locale.ROOT);
            int amt = evaluateResourceAmount(rc, data, castLevel);
            switch (rt) {
                case "HP" -> {
                    if (player.getHealth() <= amt) {
                        player.displayClientMessage(Component.translatable("message.dndmod.not_enough_hp_cost", amt), true);
                        return false;
                    }
                }
                case "HUNGER", "FOOD" -> {
                    if (player.getFoodData().getFoodLevel() < amt) {
                        player.displayClientMessage(Component.translatable("message.dndmod.not_enough_hunger", amt), true);
                        return false;
                    }
                }
                case "LAY_ON_HANDS" -> {
                    if (com.dndmod.dndmod.event.ModEvents.getPersistedData(player).getBoolean("LayOnHandsUsed")) {
                        player.displayClientMessage(Component.translatable("message.dndmod.lay_on_hands_used"), true);
                        return false;
                    }
                }
                default -> classResourceTotal += amt;
            }
        }
        if (classResourceTotal > 0 && data.getClassResourceCharges() < classResourceTotal) {
            player.displayClientMessage(Component.translatable("message.dndmod.not_enough_resource", classResourceTotal), true);
            return false;
        }
        return true;
    }

    public void consumeCustomResources(ServerPlayer player, CharacterData data) {
        consumeCustomResources(player, data, Math.max(1, getLevel()));
    }

    public void consumeCustomResources(ServerPlayer player, CharacterData data, int castLevel) {
        if (!hasCustomResourceCosts() || player.isCreative()) return;
        CustomAbilityResourceManager.spendAll(player, data, this);
        if (def.resourceCosts == null) return;
        for (SpellDefinition.ResourceCost rc : def.resourceCosts) {
            if (rc == null || rc.resourceType == null || rc.resourceType.isBlank()) continue;
            String rt = rc.resourceType.toUpperCase(Locale.ROOT);
            int amt = evaluateResourceAmount(rc, data, castLevel);
            switch (rt) {
                case "HP" -> player.setHealth(Math.max(1.0f, player.getHealth() - amt));
                case "HUNGER", "FOOD" -> player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - amt));
                case "LAY_ON_HANDS" -> com.dndmod.dndmod.event.ModEvents.getPersistedData(player).putBoolean("LayOnHandsUsed", true);
                default -> data.setClassResourceCharges(data.getClassResourceCharges() - amt);
            }
        }
    }

    private static ItemStack resolveItemEntry(SpellDefinition.MaterialEntry entry) {
        ResourceLocation rl = ResourceLocation.tryParse(entry.itemId.trim());
        if (rl == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, Math.max(1, entry.count));
    }

    public void teleportCasterPublic(ServerPlayer caster, Vec3 targetPoint) {
        teleportCaster(caster, targetPoint);
    }

    public void pushTargetPublic(Vec3 origin, LivingEntity target, double strength, double verticalBoost, boolean pull) {
        pushTarget(origin, target, strength, verticalBoost, pull);
    }

    public void spawnTempLightCloudPublic(ServerPlayer caster, Vec3 pos, int durationTicks) {
        spawnTempLightCloud(caster, pos, durationTicks);
    }

    public static AbilityType parseAbilityPublic(String s) {
        return parseAbility(s);
    }

    public static DamageType parseDamageTypePublic(String s, DamageType fallback) {
        return parseDamageTypeOrDefault(s, fallback);
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (def.script != null && !def.script.isEmpty()) {
            ScriptExecutionEngine.executeCast(this, caster, targets, targetBlockPos, castLevel, EXTRA_FLAT_BONUS.get());
            return;
        }
        Spell builtin = resolveBuiltin();
        if (builtin != null) {
            builtin.cast(caster, targets, targetBlockPos, castLevel);
            if (def.effects.isEmpty()) {
                return;
            }
        }

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        if (builtin == null && isRequiresConcentration()) {
            ConcentrationManager.startConcentration(caster, this);
        }

        AbilityType spellStat = resolveCastingAbility(data);
        int spellMod = data.getAbilityModifier(spellStat);
        int profBonus = data.getProficiencyBonus();
        int dc = 8 + spellMod + profBonus;
        int upcastSteps = Math.max(0, castLevel - getLevel());
        double effectiveRangeBlocks = Math.max(0.0, feetToBlocks(def.targeting.rangeFeet + upcastSteps * Math.max(0.0, def.scaling.upcastBonusRangeFeet)));
        double bonusAoeFeet = upcastSteps * Math.max(0.0, def.scaling.upcastBonusAoeFeet);

        Vec3 castOrigin = caster.getEyePosition();
        Vec3 castPoint = resolveCastPoint(caster, targets, targetBlockPos, effectiveRangeBlocks);
        String execMode = def.runtime.executionMode != null ? def.runtime.executionMode.toUpperCase(Locale.ROOT) : "INSTANT";

        // Эффекты фазы ON_CAST (телепорт, свет, мгновенные селф-эффекты)
        executeEffectsForPhase("ON_CAST", caster, caster, data, spellMod, profBonus, castLevel, false, 1.0, castPoint);

        switch (execMode) {
            case "ON_WEAPON_HIT" -> {
                playSound(caster, caster.position(), def.vfx.castSound, def.vfx.castVolume, def.vfx.castPitch);
                spawnCastVfx(caster, castOrigin, castOrigin, caster);
                int durTicks = resolveDurationTicks(0, castLevel, 1200);
                CustomSpellRuntimeManager.registerWeaponTrigger(caster, this, castLevel, durTicks);
                CombatLogManager.logAndSync(getName() + " заряжено для удара оружием (" + (durTicks / 20) + " сек).", caster);
                return;
            }
            case "REACTION_TRIGGER" -> {
                playSound(caster, caster.position(), def.vfx.castSound, def.vfx.castVolume, def.vfx.castPitch);
                spawnCastVfx(caster, castOrigin, castOrigin, caster);
                int durTicks = resolveDurationTicks(0, castLevel, 120);
                CustomSpellRuntimeManager.registerReactionTrigger(caster, this, castLevel, durTicks);
                CombatLogManager.logAndSync(getName() + " готово как реакция (" + (durTicks / 20) + " сек).", caster);
                return;
            }
            case "AURA", "PERSISTENT_ZONE" -> {
                boolean followCaster = "AURA".equals(execMode);
                Vec3 zoneCenter = followCaster ? caster.position() : castPoint;
                playSound(caster, zoneCenter, def.vfx.castSound, def.vfx.castVolume, def.vfx.castPitch);
                int durTicks = resolveDurationTicks(0, castLevel, 200);
                double baseAoeFeet = def.targeting.aoeSizeFeet > 0 ? def.targeting.aoeSizeFeet : 15.0;
                double radiusBlocks = Math.max(0.5, feetToBlocks(baseAoeFeet + bonusAoeFeet));
                double heightBlocks = Math.max(1.0, feetToBlocks(def.targeting.aoeHeightFeet > 0 ? def.targeting.aoeHeightFeet : 15.0));
                int intervalTicks = Math.max(5, def.runtime.tickIntervalTicks);
                CustomSpellRuntimeManager.registerZone(caster, this, castLevel, followCaster, zoneCenter, radiusBlocks, heightBlocks, intervalTicks, durTicks);
                executeZonePulse(caster, zoneCenter, radiusBlocks, heightBlocks, castLevel, followCaster);
                CombatLogManager.logAndSync(getName() + " (" + (followCaster ? "аура" : "зона") + ") активировано на " + (durTicks / 20) + " сек.", caster);
                return;
            }
        }

        List<LivingEntity> resolvedTargets;
        CAST_BONUS_AOE_FEET.set(bonusAoeFeet);
        try {
            resolvedTargets = resolveTargets(caster, targets, castPoint, effectiveRangeBlocks);
        } finally {
            CAST_BONUS_AOE_FEET.remove();
        }

        playSound(caster, caster.position(), def.vfx.castSound, def.vfx.castVolume, def.vfx.castPitch);

        if (resolvedTargets.isEmpty()) {
            CAST_BONUS_AOE_FEET.set(bonusAoeFeet);
            try {
                spawnCastVfx(caster, castOrigin, castPoint, null);
            } finally {
                CAST_BONUS_AOE_FEET.remove();
            }
            CombatLogManager.logAndSync("Заклинание [" + getName() + "] сотворено.", caster);
            return;
        }

        int extraProjectiles = upcastSteps * Math.max(0, def.resolution.upcastExtraProjectiles);
        int projectileCount = Math.max(1, def.resolution.projectiles + extraProjectiles);
        String resType = def.resolution.type.toUpperCase(Locale.ROOT);

        for (int p = 0; p < projectileCount; p++) {
            List<LivingEntity> iterationTargets = resolvedTargets;
            if (projectileCount > 1 && "SINGLE".equalsIgnoreCase(def.targeting.mode) && !resolvedTargets.isEmpty()) {
                iterationTargets = List.of(resolvedTargets.get(0));
            }

            for (LivingEntity target : iterationTargets) {
                if (target == null || !target.isAlive()) continue;

                CAST_BONUS_AOE_FEET.set(bonusAoeFeet);
                try {
                    spawnCastVfx(caster, castOrigin, target.getEyePosition(), target);
                } finally {
                    CAST_BONUS_AOE_FEET.remove();
                }

                if ("SPELL_ATTACK".equals(resType)) {
                    SpellCombatHelper.SpellAttackOutcome outcome = SpellCombatHelper.performSpellAttack(
                            caster, data, target, getName(), RollType.NORMAL, spellStat);
                    if (outcome.hit()) {
                        playSound(caster, target.position(), def.vfx.impactSound, def.vfx.impactVolume, def.vfx.impactPitch);
                        executeEffectsForPhase("ON_HIT", caster, target, data, spellMod, profBonus, castLevel, outcome.critical(), 1.0, castPoint);
                        if (target != caster && isHarmful()) {
                            CustomSpellRuntimeManager.triggerMarksOnHit(caster, target, outcome.critical());
                        }
                    }
                } else if ("SAVING_THROW".equals(resType)) {
                    resolveSavingThrowOnTarget(caster, target, data, spellMod, profBonus, dc, castLevel, castPoint, "ON_HIT");
                } else {
                    playSound(caster, target.position(), def.vfx.impactSound, def.vfx.impactVolume, def.vfx.impactPitch);
                    executeEffectsForPhase("ON_HIT", caster, target, data, spellMod, profBonus, castLevel, false, 1.0, castPoint);
                }
            }
        }
    }

    private void resolveSavingThrowOnTarget(ServerPlayer caster, LivingEntity target, CharacterData data,
                                            int spellMod, int profBonus, int dc, int castLevel,
                                            Vec3 castPoint, String fallbackTrigger) {
        boolean forceDisadv = def.resolution.disadvantageAgainstUndeadFiend && AbjureEnemySpell.isFiendOrUndead(target);
        SpellCombatHelper.SavingThrowOutcome saveOutcome = SpellCombatHelper.performSavingThrow(
                caster, target, getSavingThrowStat(), getPrimaryDamageType(), dc, forceDisadv, getName());
        if (!saveOutcome.succeeded()) {
            playSound(caster, target.position(), def.vfx.impactSound, def.vfx.impactVolume, def.vfx.impactPitch);
            executeEffectsForPhase("ON_SAVE_FAIL", caster, target, data, spellMod, profBonus, castLevel, false, 1.0, castPoint);
            if (hasNoEffectsForTrigger("ON_SAVE_FAIL") && fallbackTrigger != null) {
                executeEffectsForPhase(fallbackTrigger, caster, target, data, spellMod, profBonus, castLevel, false, 1.0, castPoint);
            }
        } else {
            executeSavingThrowSuccessEffects(caster, target, data, spellMod, profBonus, castLevel, saveOutcome, castPoint, fallbackTrigger);
        }
    }

    void executeTriggeredStrike(ServerPlayer caster, LivingEntity target, int castLevel, boolean isCritical) {
        if (caster == null || target == null || !target.isAlive()) return;
        // ФИКС БАГА: Маневры и кары, переведённые на 3-трековый script (с пустым effects),
        // не срабатывали при попадании оружием.
        // ПРИЧИНА СБОЯ: executeTriggeredStrike обращался только к legacy-списку def.effects и игнорировал def.script.
        if (def.script != null && !def.script.isEmpty()) {
            com.dndmod.dndmod.spell.custom.script.ScriptBlock onEv = null;
            if (def.script.mechanics != null) {
                for (com.dndmod.dndmod.spell.custom.script.ScriptBlock b : def.script.mechanics) {
                    if (b != null && com.dndmod.dndmod.spell.custom.script.ScriptBlock.FLOW_ON_EVENT.equalsIgnoreCase(b.type)) {
                        onEv = b;
                        break;
                    }
                }
            }
            if (onEv != null && onEv.children != null && !onEv.children.isEmpty()) {
                ScriptExecutionEngine.executeEventTrigger(this, caster, target, castLevel, EXTRA_FLAT_BONUS.get(), isCritical, onEv.children);
            } else {
                ScriptExecutionEngine.executeCast(this, caster, List.of(target), null, castLevel, EXTRA_FLAT_BONUS.get());
            }
            return;
        }
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellStat = resolveCastingAbility(data);
        int spellMod = data.getAbilityModifier(spellStat);
        int profBonus = data.getProficiencyBonus();
        int dc = 8 + spellMod + profBonus;
        Vec3 point = target.position();

        playSound(caster, point, def.vfx.impactSound, def.vfx.impactVolume, def.vfx.impactPitch);
        spawnCastVfx(caster, caster.getEyePosition(), target.getEyePosition(), target);

        executeEffectsForPhase("ON_WEAPON_HIT", caster, target, data, spellMod, profBonus, castLevel, isCritical, 1.0, point);
        if ("SAVING_THROW".equalsIgnoreCase(def.resolution.type)
                && (!hasNoEffectsForTrigger("ON_SAVE_FAIL") || !hasNoEffectsForTrigger("ON_SAVE_PASS"))) {
            resolveSavingThrowOnTarget(caster, target, data, spellMod, profBonus, dc, castLevel, point, null);
        }
    }

    void executeTriggeredReaction(ServerPlayer defender, LivingEntity attacker, int castLevel) {
        if (defender == null || attacker == null || !defender.isAlive()) return;
        CharacterData data = CharacterCapability.getCharacterData(defender);
        if (data == null) return;

        AbilityType spellStat = resolveCastingAbility(data);
        int spellMod = data.getAbilityModifier(spellStat);
        int profBonus = data.getProficiencyBonus();
        int dc = 8 + spellMod + profBonus;
        Vec3 point = attacker.position();

        playSound(defender, point, def.vfx.impactSound, def.vfx.impactVolume, def.vfx.impactPitch);
        spawnCastVfx(defender, defender.getEyePosition(), attacker.getEyePosition(), attacker);

        executeEffectsForPhase("REACTION_TRIGGER", defender, attacker, data, spellMod, profBonus, castLevel, false, 1.0, point);
        if ("SAVING_THROW".equalsIgnoreCase(def.resolution.type)
                && (!hasNoEffectsForTrigger("ON_SAVE_FAIL") || !hasNoEffectsForTrigger("ON_SAVE_PASS"))) {
            resolveSavingThrowOnTarget(defender, attacker, data, spellMod, profBonus, dc, castLevel, point, null);
        }
    }

    void executeZonePulse(ServerPlayer caster, Vec3 center, double radiusBlocks, double heightBlocks, int castLevel, boolean isAura) {
        if (caster == null || !caster.isAlive() || center == null) return;
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellStat = resolveCastingAbility(data);
        int spellMod = data.getAbilityModifier(spellStat);
        int profBonus = data.getProficiencyBonus();
        int dc = 8 + spellMod + profBonus;
        int upcastSteps = Math.max(0, castLevel - getLevel());

        CAST_BONUS_AOE_FEET.set(upcastSteps * Math.max(0.0, def.scaling.upcastBonusAoeFeet));
        try {
            spawnCastVfx(caster, center, center, null);
        } finally {
            CAST_BONUS_AOE_FEET.remove();
        }

        boolean cylinder = "CYLINDER".equalsIgnoreCase(def.targeting.aoeShape);
        double yHalf = cylinder ? heightBlocks : radiusBlocks;
        AABB box = new AABB(
                center.x - radiusBlocks, center.y - yHalf, center.z - radiusBlocks,
                center.x + radiusBlocks, center.y + yHalf, center.z + radiusBlocks
        );

        List<LivingEntity> candidates = caster.level().getEntitiesOfClass(LivingEntity.class, box);
        String primaryTrigger = isAura ? "AURA_TICK" : "ZONE_TICK";
        String resType = def.resolution.type != null ? def.resolution.type.toUpperCase(Locale.ROOT) : "AUTO";
        double rSq = radiusBlocks * radiusBlocks;

        for (LivingEntity target : candidates) {
            if (target == null || !target.isAlive()) continue;
            double dx = target.getX() - center.x;
            double dz = target.getZ() - center.z;
            if (cylinder) {
                if (dx * dx + dz * dz > rSq || Math.abs(target.getY() - center.y) > heightBlocks) continue;
            } else {
                double dy = target.getY() - center.y;
                if (dx * dx + dy * dy + dz * dz > rSq) continue;
            }
            boolean isSelf = target.getUUID().equals(caster.getUUID());
            if (isSelf && !def.targeting.includeCaster && !"SELF".equalsIgnoreCase(def.targeting.mode)
                    && !"SELF_AND_ALLIES".equalsIgnoreCase(def.targeting.targetFilter)) {
                continue;
            }
            if (!matchesTargetFilter(caster, target, def.targeting.targetFilter)) continue;

            if ("SAVING_THROW".equals(resType)) {
                resolveSavingThrowOnTarget(caster, target, data, spellMod, profBonus, dc, castLevel, center, primaryTrigger);
            } else {
                playSound(caster, target.position(), def.vfx.impactSound, def.vfx.impactVolume, def.vfx.impactPitch);
                executeEffectsForPhase(primaryTrigger, caster, target, data, spellMod, profBonus, castLevel, false, 1.0, center);
                if (hasNoEffectsForTrigger(primaryTrigger)) {
                    executeEffectsForPhase("ON_HIT", caster, target, data, spellMod, profBonus, castLevel, false, 1.0, center);
                }
            }
        }
    }

    private int resolveDurationTicks(int effectDurationTicks, int castLevel, int defaultTicks) {
        int baseTicks = effectDurationTicks > 0
                ? effectDurationTicks
                : (def.durationSeconds > 0 ? def.durationSeconds * 20 : defaultTicks);
        int upcastSteps = Math.max(0, castLevel - getLevel());
        int extraTicks = upcastSteps * Math.max(0, def.scaling.upcastBonusDurationSeconds) * 20;
        return Math.max(1, baseTicks + extraTicks);
    }

    private Vec3 resolveCastPoint(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, double rangeBlocks) {
        if (targetBlockPos != null) {
            return Vec3.atCenterOf(targetBlockPos);
        }
        if (targets != null && !targets.isEmpty()) {
            return targets.get(0).getEyePosition();
        }
        if (rangeBlocks <= 0.0) {
            return caster.getEyePosition();
        }
        HitResult hit = SpellRaycastHelper.findTarget(caster, rangeBlocks);
        return hit != null ? hit.getLocation() : caster.getEyePosition().add(caster.getLookAngle().scale(rangeBlocks));
    }

    private List<LivingEntity> resolveTargets(ServerPlayer caster, List<LivingEntity> providedTargets, Vec3 castPoint, double rangeBlocks) {
        String mode = def.targeting.mode.toUpperCase(Locale.ROOT);
        List<LivingEntity> raw = new ArrayList<>();

        switch (mode) {
            case "SELF" -> raw.add(caster);
            case "SINGLE" -> {
                if (providedTargets != null && !providedTargets.isEmpty()) {
                    raw.add(providedTargets.get(0));
                } else {
                    double effRange = rangeBlocks <= 0.0 ? 5.0 : rangeBlocks;
                    HitResult hit = SpellRaycastHelper.findTarget(caster, effRange);
                    if (hit instanceof net.minecraft.world.phys.EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
                        raw.add(living);
                    } else if (def.targeting.selfTargetableOnAir) {
                        raw.add(caster);
                    }
                }
            }
            case "MULTI" -> {
                if (providedTargets != null && !providedTargets.isEmpty()) {
                    raw.addAll(providedTargets);
                } else {
                    if (rangeBlocks > 0.0) {
                        HitResult hit = SpellRaycastHelper.findTarget(caster, rangeBlocks);
                        if (hit instanceof net.minecraft.world.phys.EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
                            raw.add(living);
                        }
                    }
                    if (raw.isEmpty() && def.targeting.selfTargetableOnAir) {
                        raw.add(caster);
                    }
                }
            }
            case "AOE_SELF" -> raw.addAll(getAoETargets(caster, caster.getEyePosition(), caster.getLookAngle()));
            case "AOE_POINT" -> raw.addAll(getAoETargets(caster, castPoint, caster.getLookAngle()));
        }

        List<LivingEntity> filtered = new ArrayList<>();
        Set<LivingEntity> seen = new HashSet<>();
        boolean allowSelf = def.targeting.includeCaster
                || def.targeting.selfTargetableOnAir
                || "SELF".equals(mode)
                || "SELF_AND_ALLIES".equalsIgnoreCase(def.targeting.targetFilter);
        for (LivingEntity target : raw) {
            if (target == null || !target.isAlive() || !seen.add(target)) continue;
            boolean isSelf = target.getUUID().equals(caster.getUUID());
            if (isSelf && !allowSelf) {
                continue;
            }
            // БАГФИКС: Заклинания с фильтром ALLIES и включённым includeCaster/selfTargetableOnAir
            // отсекали самого кастера, потому что matchesTargetFilter("ALLIES") исключает себя.
            if (isSelf && allowSelf) {
                filtered.add(target);
                continue;
            }
            if (matchesTargetFilter(caster, target, def.targeting.targetFilter)) {
                filtered.add(target);
            }
        }
        return filtered;
    }

    private boolean matchesTargetFilter(ServerPlayer caster, LivingEntity target, String filter) {
        String f = filter != null ? filter.toUpperCase(Locale.ROOT) : "ALL";
        return switch (f) {
            case "ENEMIES" -> !isAlly(caster, target);
            case "ALLIES" -> isAlly(caster, target) && !target.getUUID().equals(caster.getUUID());
            case "SELF_AND_ALLIES" -> target.getUUID().equals(caster.getUUID()) || isAlly(caster, target);
            case "UNDEAD" -> target.getType().is(EntityTypeTags.UNDEAD);
            case "LIVING" -> !target.getType().is(EntityTypeTags.UNDEAD);
            default -> true;
        };
    }

    private boolean isAlly(ServerPlayer caster, LivingEntity target) {
        if (target.getUUID().equals(caster.getUUID())) return true;
        if (target instanceof ServerPlayer) {
            return caster.getTeam() == null ? false : caster.isAlliedTo(target);
        }
        if (target instanceof OwnableEntity ownable && caster.getUUID().equals(ownable.getOwnerUUID())) {
            return true;
        }
        return !(target instanceof Enemy);
    }

    private boolean hasNoEffectsForTrigger(String trigger) {
        for (SpellDefinition.EffectSpec eff : def.effects) {
            if (eff != null && trigger.equalsIgnoreCase(eff.trigger)) {
                return false;
            }
        }
        return true;
    }

    private void executeSavingThrowSuccessEffects(ServerPlayer caster, LivingEntity target, CharacterData data,
                                                  int spellMod, int profBonus, int castLevel,
                                                  SpellCombatHelper.SavingThrowOutcome saveOutcome, Vec3 castPoint,
                                                  String fallbackTrigger) {
        String onSuccess = def.resolution.onSaveSuccess != null ? def.resolution.onSaveSuccess.toUpperCase(Locale.ROOT) : "NONE";
        if ("HALF_DAMAGE".equals(onSuccess) || "HALF_DAMAGE_NO_STATUS".equals(onSuccess)) {
            for (SpellDefinition.EffectSpec eff : def.effects) {
                if (eff == null) continue;
                boolean matchesFailTrigger = "ON_SAVE_FAIL".equalsIgnoreCase(eff.trigger)
                        || (fallbackTrigger != null && fallbackTrigger.equalsIgnoreCase(eff.trigger) && hasNoEffectsForTrigger("ON_SAVE_FAIL"));
                if (matchesFailTrigger && "DAMAGE".equalsIgnoreCase(eff.type)) {
                    int baseDmg = rollEffectValue(caster, data, eff, spellMod, profBonus, castLevel, false);
                    int finalDmg = SpellCombatHelper.computeSaveDamage(baseDmg, saveOutcome, onSuccess);
                    if (finalDmg > 0) {
                        DamageType dmgType = parseDamageTypeOrDefault(eff.damageType, DamageType.FORCE);
                        SpellCombatHelper.applySpellDamage(caster, target, this, dmgType, finalDmg, false);
                        if (eff.lifestealRatio > 0.0) {
                            int heal = Math.max(1, (int) Math.floor(finalDmg * eff.lifestealRatio));
                            Spell.healTarget(caster, caster, heal, this, castLevel);
                        }
                    }
                }
            }
        }
        executeEffectsForPhase("ON_SAVE_PASS", caster, target, data, spellMod, profBonus, castLevel, false, 1.0, castPoint);
    }

    private void executeEffectsForPhase(String phase, ServerPlayer caster, LivingEntity target, CharacterData data,
                                        int spellMod, int profBonus, int castLevel, boolean isCritical,
                                        double multiplier, Vec3 castPoint) {
        int upcastSteps = Math.max(0, castLevel - getLevel());
        for (SpellDefinition.EffectSpec eff : def.effects) {
            if (eff == null || eff.type == null) continue;
            String trigger = eff.trigger != null ? eff.trigger.toUpperCase(Locale.ROOT) : "ON_HIT";
            if (!phase.equals(trigger)) continue;

            LivingEntity effTarget = "CASTER".equalsIgnoreCase(eff.targetScope) ? caster : target;
            if (effTarget == null) continue;

            String type = eff.type.toUpperCase(Locale.ROOT);
            switch (type) {
                case "DAMAGE" -> {
                    int raw = rollEffectValue(caster, data, eff, spellMod, profBonus, castLevel, isCritical);
                    int dmg = (int) Math.max(0, Math.round(raw * multiplier));
                    if (dmg > 0) {
                        DamageType dmgType = parseDamageTypeOrDefault(eff.damageType, DamageType.FORCE);
                        SpellCombatHelper.applySpellDamage(caster, effTarget, this, dmgType, dmg, isCritical);
                        CombatLogManager.logAndSync(
                                getName() + ": " + dmg + " (" + dmgType.name() + ") по " + effTarget.getName().getString(),
                                caster);
                        if (eff.lifestealRatio > 0.0) {
                            int heal = Math.max(1, (int) Math.floor(dmg * eff.lifestealRatio));
                            Spell.healTarget(caster, caster, heal, this, castLevel);
                        }
                    }
                }
                case "HEAL" -> {
                    int amount = rollEffectValue(caster, data, eff, spellMod, profBonus, castLevel, false);
                    if (amount > 0) {
                        int healed = Spell.healTarget(caster, effTarget, amount, this, castLevel);
                        CombatLogManager.logAndSync(
                                getName() + ": исцелено " + healed + " ОЗ (" + effTarget.getName().getString() + ")",
                                caster);
                    }
                }
                case "TEMP_HP" -> {
                    int tempHp = rollEffectValue(caster, data, eff, spellMod, profBonus, castLevel, false);
                    if (tempHp > 0 && effTarget.getAbsorptionAmount() < tempHp) {
                        effTarget.setAbsorptionAmount((float) tempHp);
                        CombatLogManager.logAndSync(
                                getName() + ": " + tempHp + " временных ОЗ (" + effTarget.getName().getString() + ")",
                                caster);
                    }
                }
                case "APPLY_EFFECT" -> applyMobEffect(effTarget, eff, castLevel);
                case "REMOVE_EFFECT" -> removeMobEffect(effTarget, eff);
                case "TELEPORT" -> teleportCaster(caster, castPoint);
                case "KNOCKBACK" -> pushTarget(caster.position(), effTarget, eff.strength, eff.verticalBoost, false);
                case "PULL" -> pushTarget(caster.position(), effTarget, eff.strength, eff.verticalBoost, true);
                case "LIGHT" -> spawnTempLightCloud(caster, effTarget.position(), resolveDurationTicks(eff.durationTicks, castLevel, 120));
                case "AC_BONUS" -> {
                    int bonus = Math.max(1, rollEffectValue(caster, data, eff, spellMod, profBonus, castLevel, false)
                            + upcastSteps * Math.max(0, def.scaling.upcastBonusAc));
                    int dur = resolveDurationTicks(eff.durationTicks, castLevel, 120);
                    CustomSpellRuntimeManager.applyAcBonus(effTarget, bonus, dur);
                    CombatLogManager.logAndSync(
                            getName() + ": +" + bonus + " КД для " + effTarget.getName().getString() + " (" + (dur / 20) + " сек)",
                            caster);
                }
                case "RESISTANCE" -> {
                    int dur = resolveDurationTicks(eff.durationTicks, castLevel, 200);
                    CustomSpellRuntimeManager.applyDamageRelationBuff(effTarget, "Res", eff.damageType, dur);
                    CombatLogManager.logAndSync(
                            getName() + ": сопротивление (" + (eff.damageType != null && !eff.damageType.isEmpty() ? eff.damageType : "ALL") + ") для " + effTarget.getName().getString(),
                            caster);
                }
                case "VULNERABILITY" -> {
                    int dur = resolveDurationTicks(eff.durationTicks, castLevel, 200);
                    CustomSpellRuntimeManager.applyDamageRelationBuff(effTarget, "Vul", eff.damageType, dur);
                    CombatLogManager.logAndSync(
                            getName() + ": уязвимость (" + (eff.damageType != null && !eff.damageType.isEmpty() ? eff.damageType : "ALL") + ") для " + effTarget.getName().getString(),
                            caster);
                }
                case "IMMUNITY" -> {
                    int dur = resolveDurationTicks(eff.durationTicks, castLevel, 200);
                    CustomSpellRuntimeManager.applyDamageRelationBuff(effTarget, "Imm", eff.damageType, dur);
                    CombatLogManager.logAndSync(
                            getName() + ": иммунитет (" + (eff.damageType != null && !eff.damageType.isEmpty() ? eff.damageType : "ALL") + ") для " + effTarget.getName().getString(),
                            caster);
                }
                case "MARK" -> {
                    int dur = resolveDurationTicks(eff.durationTicks, castLevel, 1200);
                    CustomSpellRuntimeManager.registerMark(caster, effTarget, this, castLevel, eff, dur);
                    CombatLogManager.logAndSync(
                            getName() + ": метка наложена на " + effTarget.getName().getString() + " (" + (dur / 20) + " сек)",
                            caster);
                }
                case "ADVANTAGE" -> {
                    int dur = resolveDurationTicks(eff.durationTicks, castLevel, 200);
                    CustomSpellRuntimeManager.applyAdvantageBuff(effTarget, eff.advantageMode, dur, eff.consumeOnUse);
                    CombatLogManager.logAndSync(
                            getName() + ": модификатор бросков (" + eff.advantageMode + ") для " + effTarget.getName().getString(),
                            caster);
                }
            }
        }
    }

    int rollEffectValue(ServerPlayer caster, CharacterData data, SpellDefinition.EffectSpec eff,
                        int spellMod, int profBonus, int castLevel, boolean isCritical) {
        String effType = eff.type != null ? eff.type.toUpperCase(Locale.ROOT) : "DAMAGE";
        int upcastSteps = Math.max(0, castLevel - getLevel());
        int bonusUpcastDice = 0;
        if ("DAMAGE".equals(effType) || "MARK".equals(effType)) {
            bonusUpcastDice = Math.max(0, def.scaling.upcastBonusDamageDice);
        } else if ("HEAL".equals(effType) || "TEMP_HP".equals(effType)) {
            bonusUpcastDice = Math.max(0, def.scaling.upcastBonusHealDice);
        }

        int diceCount = Math.max(0, eff.diceCount + upcastSteps * (eff.upcastDiceCount + bonusUpcastDice));
        if (getLevel() == 0 && (eff.cantripScaling || (def.scaling.cantripScalingAllDamage && "DAMAGE".equals(effType)))) {
            int playerLvl = data.getLevel();
            int extraCantripDice = playerLvl >= 17 ? 3 : (playerLvl >= 11 ? 2 : (playerLvl >= 5 ? 1 : 0));
            diceCount += extraCantripDice;
        }
        if (isCritical && ("DAMAGE".equals(effType) || "MARK".equals(effType))) {
            diceCount *= 2;
        }

        int total = 0;
        int sides = Math.max(1, eff.diceSides);
        for (int i = 0; i < diceCount; i++) {
            total += WeaponManager.roll(sides);
        }
        total += eff.flatBonus + upcastSteps * eff.upcastFlatBonus + EXTRA_FLAT_BONUS.get();
        if (eff.addSpellMod) {
            total += spellMod;
        }
        if (eff.addProficiency) {
            total += profBonus;
        }
        if ("DAMAGE".equals(effType) || "MARK".equals(effType)) {
            total = this.modifyCantripDamageIfNeeded(caster, total);
            total = Spell.modifyDamageWithEmpoweredEvocation(caster, this, total);
        }
        return Math.max(0, total);
    }

    private void applyMobEffect(LivingEntity target, SpellDefinition.EffectSpec eff, int castLevel) {
        if (eff.effectId == null || eff.effectId.isEmpty()) return;
        ResourceLocation rl = ResourceLocation.tryParse(eff.effectId);
        if (rl == null) return;
        Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(rl);
        if (holder.isPresent()) {
            int dur = resolveDurationTicks(eff.durationTicks, castLevel, 200);
            target.addEffect(new MobEffectInstance(
                    holder.get(),
                    Math.max(1, dur),
                    Math.max(0, eff.amplifier),
                    eff.ambient,
                    eff.showParticles,
                    true
            ));
        }
    }

    private void removeMobEffect(LivingEntity target, SpellDefinition.EffectSpec eff) {
        if (eff.removeAllHarmful) {
            List<Holder<MobEffect>> toRemove = new ArrayList<>();
            for (MobEffectInstance inst : target.getActiveEffects()) {
                if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    toRemove.add(inst.getEffect());
                }
            }
            for (Holder<MobEffect> h : toRemove) {
                target.removeEffect(h);
            }
            return;
        }
        if (eff.effectId != null && !eff.effectId.isEmpty()) {
            ResourceLocation rl = ResourceLocation.tryParse(eff.effectId);
            if (rl != null) {
                BuiltInRegistries.MOB_EFFECT.getHolder(rl).ifPresent(target::removeEffect);
            }
        }
    }

    private void teleportCaster(ServerPlayer caster, Vec3 targetPoint) {
        double rangeBlocks = Math.max(2.0, getSpellRange(caster, this));
        HitResult hit = SpellRaycastHelper.findTarget(caster, rangeBlocks);
        Vec3 dest = targetPoint != null ? targetPoint : caster.position();
        if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos safePos = bhr.getBlockPos().relative(bhr.getDirection());
            if (!caster.level().getBlockState(safePos).isSuffocating(caster.level(), safePos)) {
                dest = new Vec3(safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5);
            }
        } else if (hit != null && hit.getType() == HitResult.Type.ENTITY) {
            dest = hit.getLocation();
        } else if (hit != null) {
            dest = hit.getLocation();
        }
        BlockPos feetPos = BlockPos.containing(dest);
        if (!caster.level().getBlockState(feetPos).isAir()
                && caster.level().getBlockState(feetPos).blocksMotion()
                && caster.level().getBlockState(feetPos.above()).isAir()) {
            dest = new Vec3(dest.x, feetPos.getY() + 1.0, dest.z);
        }
        caster.teleportTo(caster.serverLevel(), dest.x, dest.y, dest.z, caster.getYRot(), caster.getXRot());
        caster.resetFallDistance();
    }

    private void pushTarget(Vec3 origin, LivingEntity target, double strength, double verticalBoost, boolean pull) {
        Vec3 diff = pull ? origin.subtract(target.position()) : target.position().subtract(origin);
        Vec3 horiz = new Vec3(diff.x, 0.0, diff.z);
        if (horiz.lengthSqr() < 1.0E-4) return;
        Vec3 impulse = horiz.normalize().scale(Math.max(0.1, strength));
        target.push(impulse.x, verticalBoost, impulse.z);
        target.hurtMarked = true;
    }

    private void spawnTempLightCloud(ServerPlayer caster, Vec3 pos, int durationTicks) {
        AreaEffectCloud cloud = new AreaEffectCloud(caster.level(), pos.x, pos.y, pos.z);
        cloud.setRadius(0.0f);
        cloud.setCustomName(Component.literal("dndmod:radiance_light"));
        cloud.setCustomNameVisible(false);
        cloud.setDuration(Math.max(20, durationTicks > 0 ? durationTicks : 120));
        cloud.setWaitTime(0);
        cloud.getPersistentData().putBoolean("dndmod_radiance_light", true);
        cloud.getPersistentData().putInt("dndmod_radiance_light_tick", cloud.getDuration());
        caster.level().addFreshEntity(cloud);
    }

    private void spawnCastVfx(ServerPlayer caster, Vec3 origin, Vec3 targetPoint, LivingEntity target) {
        if (def.vfx == null || "NONE".equalsIgnoreCase(def.vfx.shape)) return;
        ServerLevel level = caster.serverLevel();
        ParticleOptions particle = resolveParticle();
        String shape = def.vfx.shape != null ? def.vfx.shape.toUpperCase(Locale.ROOT) : "BURST";
        int count = Math.max(1, Math.min(200, def.vfx.particleCount));

        switch (shape) {
            case "BEAM" -> SpellCombatHelper.spawnParticleBeam(caster, origin.add(0, -0.2, 0), targetPoint, particle, Math.max(1, count / 4));
            case "TARGET_HALO", "COLUMN" -> {
                if (target != null) {
                    SpellCombatHelper.spawnImpactParticles(caster, target, particle, count, def.vfx.spread, def.vfx.speed);
                } else {
                    level.sendParticles(particle, targetPoint.x, targetPoint.y, targetPoint.z, count, def.vfx.spread, def.vfx.spread, def.vfx.spread, def.vfx.speed);
                }
            }
            case "CONE" -> {
                Vec3 dir = caster.getLookAngle();
                for (int i = 0; i < count; i++) {
                    double dx = dir.x + (caster.getRandom().nextDouble() - 0.5) * 0.35;
                    double dy = dir.y + (caster.getRandom().nextDouble() - 0.5) * 0.35;
                    double dz = dir.z + (caster.getRandom().nextDouble() - 0.5) * 0.35;
                    Vec3 v = new Vec3(dx, dy, dz).normalize().scale(0.2 + def.vfx.speed);
                    level.sendParticles(particle, origin.x, origin.y - 0.2, origin.z, 1, v.x, v.y, v.z, 0.05);
                }
            }
            case "RING" -> {
                double radius = Math.max(1.0, feetToBlocks(getAoESizeFeet()));
                for (int i = 0; i < count; i++) {
                    double angle = (2.0 * Math.PI * i) / count;
                    double px = targetPoint.x + Math.cos(angle) * radius;
                    double pz = targetPoint.z + Math.sin(angle) * radius;
                    level.sendParticles(particle, px, targetPoint.y + 0.3, pz, 1, 0.0, 0.05, 0.0, 0.01);
                }
            }
            default -> level.sendParticles(particle, targetPoint.x, targetPoint.y, targetPoint.z, count, def.vfx.spread, def.vfx.spread, def.vfx.spread, def.vfx.speed);
        }
    }

    private ParticleOptions resolveParticle() {
        String pid = def.vfx.particleId != null ? def.vfx.particleId.trim() : "minecraft:enchant";
        if ("minecraft:dust".equalsIgnoreCase(pid)) {
            return new DustParticleOptions(new Vector3f(def.vfx.dustR, def.vfx.dustG, def.vfx.dustB), Math.max(0.1f, def.vfx.dustScale));
        }
        ResourceLocation rl = ResourceLocation.tryParse(pid);
        if (rl != null) {
            Optional<ParticleType<?>> pt = BuiltInRegistries.PARTICLE_TYPE.getOptional(rl);
            if (pt.isPresent() && pt.get() instanceof SimpleParticleType simple) {
                return simple;
            }
        }
        return ParticleTypes.ENCHANT;
    }

    private void playSound(ServerPlayer caster, Vec3 pos, String soundId, float vol, float pitch) {
        if (soundId == null || soundId.isEmpty()) return;
        ResourceLocation rl = ResourceLocation.tryParse(soundId);
        SoundEvent sound = rl != null ? BuiltInRegistries.SOUND_EVENT.getOptional(rl).orElse(SoundEvents.EVOKER_CAST_SPELL) : SoundEvents.EVOKER_CAST_SPELL;
        caster.level().playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, Math.max(0.1f, vol), Math.max(0.2f, pitch));
    }

    private static String nonEmpty(String a, String b, String fallback) {
        if (a != null && !a.isEmpty()) return a;
        if (b != null && !b.isEmpty()) return b;
        return fallback;
    }

    private static MagicSchool parseSchool(String s) {
        if (s == null) return MagicSchool.EVOCATION;
        try {
            return MagicSchool.valueOf(s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return MagicSchool.EVOCATION;
        }
    }

    private static AbilityType parseAbility(String s) {
        if (s == null) return AbilityType.DEXTERITY;
        try {
            return AbilityType.valueOf(s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return AbilityType.DEXTERITY;
        }
    }

    private static DamageType findPrimaryDamageType(SpellDefinition def) {
        if (def.effects == null) return null;
        for (SpellDefinition.EffectSpec eff : def.effects) {
            if (eff != null && "DAMAGE".equalsIgnoreCase(eff.type) && eff.damageType != null && !eff.damageType.isEmpty()) {
                return parseDamageTypeOrDefault(eff.damageType, null);
            }
        }
        return null;
    }

    static DamageType parseDamageTypeOrDefault(String s, DamageType fallback) {
        if (s == null || s.isEmpty()) return fallback;
        try {
            return DamageType.valueOf(s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static ItemStack resolveMaterialStack(SpellDefinition def) {
        if (!def.material || def.materialItem == null || def.materialItem.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ResourceLocation rl = ResourceLocation.tryParse(def.materialItem);
        if (rl == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, Math.max(1, def.materialCount));
    }

    static Set<CharacterClass> parseAllowedClasses(List<String> classIds) {
        if (classIds == null || classIds.isEmpty()) {
            return Collections.emptySet();
        }
        EnumSet<CharacterClass> set = EnumSet.noneOf(CharacterClass.class);
        for (String id : classIds) {
            if (id == null) continue;
            for (CharacterClass c : CharacterClass.values()) {
                if (c.getId().equalsIgnoreCase(id) || c.name().equalsIgnoreCase(id)) {
                    set.add(c);
                    break;
                }
            }
        }
        return Collections.unmodifiableSet(set);
    }
}
