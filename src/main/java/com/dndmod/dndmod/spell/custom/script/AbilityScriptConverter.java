package com.dndmod.dndmod.spell.custom.script;

import com.dndmod.dndmod.spell.custom.SpellDefinition;

import java.util.List;
import java.util.Locale;

/**
 * Автоматически конвертирует любую существующую {@link SpellDefinition} (включая все 71 мигрированных
 * JSON-заклинаний и приемов) в 3-трековый {@link AbilityScript}, а также предоставляет готовые шаблоны.
 */
public final class AbilityScriptConverter {

    private AbilityScriptConverter() {}

    public static AbilityScript fromLegacyDefinition(SpellDefinition def) {
        AbilityScript script = new AbilityScript();
        if (def == null) return script;
        def.normalizeDefaults();

        // 1. Блок COMPONENTS (включает отдельные блоки метаданных и ресурсов)
        ScriptBlock components = ScriptBlock.of(ScriptBlock.COMPONENTS);
        if (def.isManeuver()) {
            components.addChild(ScriptBlock.of(ScriptBlock.TAG_ABILITY_KIND).param("kind", "MANEUVER"));
            if (def.maneuver.superiorityDieCost > 0) {
                components.addChild(ScriptBlock.of(ScriptBlock.RES_SUPERIORITY_DIE)
                        .param("amount", String.valueOf(def.maneuver.superiorityDieCost)));
            }
        } else {
            if (def.abilityKind != null && !"SPELL".equalsIgnoreCase(def.abilityKind)) {
                components.addChild(ScriptBlock.of(ScriptBlock.TAG_ABILITY_KIND)
                        .param("kind", def.abilityKind.toUpperCase(Locale.ROOT)));
            }
            if (def.level > 0) {
                components.addChild(ScriptBlock.of(ScriptBlock.TAG_SPELL_SLOT)
                        .param("level", String.valueOf(def.level)));
            }
        }

        if (def.resourceCosts != null) {
            for (SpellDefinition.ResourceCost rc : def.resourceCosts) {
                if (rc == null || rc.resourceType == null || rc.resourceType.isBlank()) continue;
                String resType = ScriptBlock.resourceBlockTypeFromKey(rc.resourceType);
                components.addChild(ScriptBlock.of(resType)
                        .param("amount", String.valueOf(Math.max(1, rc.amount))));
            }
        }

        components.addChild(ScriptBlock.of(ScriptBlock.TAG_CAST_TIME)
                .param("castTime", def.bonusAction ? "BONUS_ACTION" : "ACTION"));
        if (def.school != null && !def.school.isBlank()) {
            components.addChild(ScriptBlock.of(ScriptBlock.TAG_SCHOOL).param("school", def.school.toUpperCase(Locale.ROOT)));
        }
        if (def.minLevel > 1) {
            components.addChild(ScriptBlock.of(ScriptBlock.TAG_MIN_LEVEL).param("minLevel", String.valueOf(def.minLevel)));
        }
        if (def.autoKnown) components.addChild(ScriptBlock.of(ScriptBlock.TAG_AUTO_KNOWN));
        if (def.allowedClasses != null) {
            for (String cls : def.allowedClasses) {
                if (cls != null && !cls.isBlank()) {
                    components.addChild(ScriptBlock.of(ScriptBlock.TAG_CLASS).param("classId", cls.toLowerCase(Locale.ROOT)));
                }
            }
        }
        if (def.allowedSubclasses != null) {
            for (String sc : def.allowedSubclasses) {
                if (sc != null && !sc.isBlank()) {
                    components.addChild(ScriptBlock.of(ScriptBlock.TAG_SUBCLASS).param("subclassId", sc.toLowerCase(Locale.ROOT)));
                }
            }
        }
        if (def.allowedRaces != null) {
            for (String r : def.allowedRaces) {
                if (r != null && !r.isBlank()) {
                    components.addChild(ScriptBlock.of(ScriptBlock.TAG_RACE).param("raceId", r.toLowerCase(Locale.ROOT)));
                }
            }
        }
        if (def.allowedSubraces != null) {
            for (String sr : def.allowedSubraces) {
                if (sr != null && !sr.isBlank()) {
                    components.addChild(ScriptBlock.of(ScriptBlock.TAG_SUBRACE).param("subraceId", sr.toLowerCase(Locale.ROOT)));
                }
            }
        }
        if (def.allowedDragonAncestries != null) {
            for (String da : def.allowedDragonAncestries) {
                if (da != null && !da.isBlank()) {
                    components.addChild(ScriptBlock.of(ScriptBlock.TAG_DRAGON_ANCESTRY).param("ancestryId", da.toLowerCase(Locale.ROOT)));
                }
            }
        }
        if (def.allowedSubclassOptions != null) {
            for (String opt : def.allowedSubclassOptions) {
                if (opt != null && !opt.isBlank()) {
                    components.addChild(ScriptBlock.of(ScriptBlock.TAG_SUBCLASS_OPTION).param("optionId", opt.toLowerCase(Locale.ROOT)));
                }
            }
        }
        if (def.castingStat != null && !def.castingStat.isBlank() && !"AUTO".equalsIgnoreCase(def.castingStat)) {
            components.addChild(ScriptBlock.of(ScriptBlock.TAG_CASTING_STAT)
                    .param("stat", def.castingStat.toUpperCase(Locale.ROOT)));
        }
        if (def.customPools != null) {
            for (SpellDefinition.CustomResourcePoolSpec p : def.customPools) {
                if (p == null) continue;
                components.addChild(ScriptBlock.of(ScriptBlock.TAG_CUSTOM_POOL)
                        .param("poolId", p.poolId)
                        .param("maxExpr", p.maxExpr)
                        .param("cost", String.valueOf(p.cost))
                        .param("recharge", p.recharge)
                        .param("cooldownSec", String.valueOf(p.cooldownSeconds)));
            }
        }
        if (def.castOptions != null) {
            for (SpellDefinition.CastOptionSpec opt : def.castOptions) {
                if (opt == null || opt.optionId == null || opt.optionId.isBlank()) continue;
                components.addChild(ScriptBlock.of(ScriptBlock.TAG_CAST_OPTION)
                        .param("optionId", opt.optionId)
                        .param("label", opt.label));
            }
        }
        if (def.verbal) components.addChild(ScriptBlock.of(ScriptBlock.TAG_VERBAL));
        if (def.somatic) components.addChild(ScriptBlock.of(ScriptBlock.TAG_SOMATIC));
        if (def.concentration) components.addChild(ScriptBlock.of(ScriptBlock.TAG_CONCENTRATION));
        if (def.ritual) components.addChild(ScriptBlock.of(ScriptBlock.TAG_RITUAL));
        if (def.requiresSight) components.addChild(ScriptBlock.of(ScriptBlock.TAG_REQUIRES_SIGHT));

        if (def.optionalMaterials != null && !def.optionalMaterials.isEmpty()) {
            components.addChild(buildMaterialTag(ScriptBlock.TAG_MATERIAL_OPTIONAL, def.optionalMaterials));
        } else if (def.material && def.materialItem != null && !def.materialItem.isBlank()) {
            components.addChild(ScriptBlock.of(ScriptBlock.TAG_MATERIAL_OPTIONAL)
                    .param("consume", "false")
                    .addChild(ScriptBlock.of(ScriptBlock.TAG_ITEM)
                            .param("itemId", def.materialItem)
                            .param("count", String.valueOf(Math.max(1, def.materialCount)))));
        }

        if (def.consumedMaterials != null && !def.consumedMaterials.isEmpty()) {
            components.addChild(buildMaterialTag(ScriptBlock.TAG_MATERIAL_CONSUMED, def.consumedMaterials));
        } else if (def.emeraldCost > 0) {
            components.addChild(ScriptBlock.of(ScriptBlock.TAG_MATERIAL_CONSUMED)
                    .addChild(ScriptBlock.of(ScriptBlock.TAG_ITEM)
                            .param("itemId", "minecraft:emerald")
                            .param("count", String.valueOf(def.emeraldCost))));
        }

        script.mechanics.add(components);

        // 2. Встроенное поведение (гибридные мигрированные заклинания)
        if (def.builtinBehavior != null && !def.builtinBehavior.isBlank()) {
            script.mechanics.add(ScriptBlock.of(ScriptBlock.EFF_BUILTIN).param("handler", def.builtinBehavior));
        }

        // 3. Базовый тег цели
        ScriptBlock baseTarget = buildTargetTag(def.targeting);
        boolean hasImpactSound = def.vfx != null && def.vfx.impactSound != null && !def.vfx.impactSound.isBlank();

        // 4. Эффекты ON_CAST
        if (def.effects != null) {
            for (SpellDefinition.EffectSpec eff : def.effects) {
                if (eff != null && "ON_CAST".equalsIgnoreCase(eff.trigger)) {
                    ScriptBlock target = "CASTER".equalsIgnoreCase(eff.targetScope)
                            ? ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "SELF")
                            : baseTarget.deepCopy();
                    script.mechanics.add(convertEffect(eff, def.scaling, target));
                }
            }
        }

        // 5. Основной поток выполнения по executionMode
        String execMode = def.runtime != null && def.runtime.executionMode != null
                ? def.runtime.executionMode.toUpperCase(Locale.ROOT)
                : "INSTANT";

        switch (execMode) {
            case "ON_WEAPON_HIT" -> {
                String ev = (def.runtime != null && def.runtime.weaponMeleeOnly) ? "MELEE_HIT" : "WEAPON_HIT";
                int dur = def.durationSeconds > 0 ? def.durationSeconds : 60;
                ScriptBlock onEvent = ScriptBlock.of(ScriptBlock.FLOW_ON_EVENT)
                        .param("event", ev)
                        .param("duration", String.valueOf(dur))
                        .param("consume", String.valueOf(def.runtime == null || def.runtime.consumeOnTrigger));
                ScriptBlock evTarget = ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "EVENT_TARGET");
                addEffectsMatching(onEvent.children, def, evTarget, "ON_WEAPON_HIT", "ON_HIT");
                if (hasImpactSound) {
                    onEvent.addChild(ScriptBlock.of(ScriptBlock.FLOW_EMIT_SIGNAL).param("signal", "impact"));
                }
                script.mechanics.add(onEvent);
            }
            case "REACTION_TRIGGER" -> {
                String cond = def.runtime != null && def.runtime.reactionCondition != null
                        ? def.runtime.reactionCondition.toUpperCase(Locale.ROOT)
                        : "ON_MELEE_HIT";
                String ev = "ON_ATTACKED".equals(cond) ? "ATTACKED" : "DAMAGE_TAKEN";
                int dur = def.durationSeconds > 0 ? def.durationSeconds : 6;
                ScriptBlock onEvent = ScriptBlock.of(ScriptBlock.FLOW_ON_EVENT)
                        .param("event", ev)
                        .param("duration", String.valueOf(dur))
                        .param("consume", String.valueOf(def.runtime == null || def.runtime.consumeOnTrigger));
                ScriptBlock evTarget = ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "EVENT_TARGET");
                addEffectsMatching(onEvent.children, def, evTarget, "REACTION_TRIGGER", "ON_HIT");
                if (hasImpactSound) {
                    onEvent.addChild(ScriptBlock.of(ScriptBlock.FLOW_EMIT_SIGNAL).param("signal", "impact"));
                }
                script.mechanics.add(onEvent);
            }
            case "AURA", "PERSISTENT_ZONE" -> {
                int intervalTicks = def.runtime != null ? Math.max(5, def.runtime.tickIntervalTicks) : 20;
                double intervalSec = intervalTicks / 20.0;
                int durSec = def.durationSeconds > 0 ? def.durationSeconds : 10;
                int count = Math.max(1, Math.min(60, (int) Math.ceil(durSec / Math.max(0.25, intervalSec))));
                ScriptBlock repeat = ScriptBlock.of(ScriptBlock.FLOW_REPEAT).param("count", String.valueOf(count));
                String trig = "AURA".equals(execMode) ? "AURA_TICK" : "ZONE_TICK";
                ScriptBlock zoneTarget = baseTarget.deepCopy();
                if ("AURA".equals(execMode)) {
                    zoneTarget.param("mode", "AOE_SELF");
                }
                addEffectsMatching(repeat.children, def, zoneTarget, trig, "ON_HIT");
                repeat.addChild(ScriptBlock.of(ScriptBlock.FLOW_WAIT).param("seconds", String.valueOf(intervalSec)));
                script.mechanics.add(repeat);
            }
            default -> {
                List<ScriptBlock> flowDest = script.mechanics;
                if (def.resolution != null && def.resolution.projectiles > 1) {
                    ScriptBlock repeat = ScriptBlock.of(ScriptBlock.FLOW_REPEAT)
                            .param("count", String.valueOf(def.resolution.projectiles));
                    script.mechanics.add(repeat);
                    flowDest = repeat.children;
                }
                String resType = def.resolution != null && def.resolution.type != null
                        ? def.resolution.type.toUpperCase(Locale.ROOT)
                        : "AUTO";
                if ("SPELL_ATTACK".equals(resType)) {
                    ScriptBlock atk = ScriptBlock.of(ScriptBlock.CHECK_SPELL_ATTACK)
                            .slot("target", baseTarget.deepCopy());
                    ScriptBlock hitTarget = ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "EVENT_TARGET");
                    addEffectsMatching(atk.children, def, hitTarget, "ON_HIT");
                    if (hasImpactSound) {
                        atk.addChild(ScriptBlock.of(ScriptBlock.FLOW_EMIT_SIGNAL).param("signal", "impact"));
                    }
                    flowDest.add(atk);
                } else if ("SAVING_THROW".equals(resType)) {
                    ScriptBlock save = ScriptBlock.of(ScriptBlock.CHECK_SAVING_THROW)
                            .param("saveStat", def.resolution.saveStat != null ? def.resolution.saveStat : "DEXTERITY")
                            .param("onSuccess", def.resolution.onSaveSuccess != null ? def.resolution.onSaveSuccess : "HALF_DAMAGE")
                            .param("disadvUndeadFiend", String.valueOf(def.resolution.disadvantageAgainstUndeadFiend))
                            .slot("target", baseTarget.deepCopy());
                    ScriptBlock evTarget = ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "EVENT_TARGET");
                    addEffectsMatching(save.children, def, evTarget, "ON_SAVE_FAIL", "ON_HIT");
                    if (hasImpactSound) {
                        save.addChild(ScriptBlock.of(ScriptBlock.FLOW_EMIT_SIGNAL).param("signal", "impact"));
                    }
                    addEffectsMatching(save.elseChildren, def, evTarget, "ON_SAVE_PASS");
                    flowDest.add(save);
                } else {
                    addEffectsMatching(flowDest, def, baseTarget.deepCopy(), "ON_HIT");
                    if (hasImpactSound && def.effects != null && !def.effects.isEmpty()) {
                        flowDest.add(ScriptBlock.of(ScriptBlock.FLOW_EMIT_SIGNAL).param("signal", "impact"));
                    }
                }
            }
        }

        // 6. Звуковая дорожка
        if (def.vfx != null && def.vfx.castSound != null && !def.vfx.castSound.isBlank()) {
            script.sound.add(ScriptBlock.of(ScriptBlock.SFX_PLAY)
                    .param("soundId", def.vfx.castSound)
                    .param("volume", String.valueOf(def.vfx.castVolume))
                    .param("pitch", String.valueOf(def.vfx.castPitch))
                    .param("pitchEnd", String.valueOf(def.vfx.castPitch))
                    .param("echoCount", "0")
                    .param("echoDelay", "0.2")
                    .param("anchor", "CASTER"));
        }
        if (hasImpactSound) {
            script.sound.add(ScriptBlock.of(ScriptBlock.FLOW_ON_SIGNAL)
                    .param("signal", "impact")
                    .addChild(ScriptBlock.of(ScriptBlock.SFX_PLAY)
                            .param("soundId", def.vfx.impactSound)
                            .param("volume", String.valueOf(def.vfx.impactVolume))
                            .param("pitch", String.valueOf(def.vfx.impactPitch))
                            .param("pitchEnd", String.valueOf(def.vfx.impactPitch))
                            .param("echoCount", "0")
                            .param("echoDelay", "0.2")
                            .param("anchor", "TARGET")));
        }

        // 7. Визуальная дорожка
        if (def.vfx != null && def.vfx.shape != null && !"NONE".equalsIgnoreCase(def.vfx.shape)) {
            ScriptBlock particle = ScriptBlock.of(ScriptBlock.TAG_PARTICLE)
                    .param("particleId", def.vfx.particleId != null && !def.vfx.particleId.isBlank() ? def.vfx.particleId : "minecraft:enchant")
                    .param("dustR", String.valueOf(def.vfx.dustR))
                    .param("dustG", String.valueOf(def.vfx.dustG))
                    .param("dustB", String.valueOf(def.vfx.dustB))
                    .param("dustScale", String.valueOf(def.vfx.dustScale));
            script.vfx.add(ScriptBlock.of(ScriptBlock.VFX_EMIT)
                    .param("shape", def.vfx.shape)
                    .param("count", String.valueOf(def.vfx.particleCount))
                    .param("spread", String.valueOf(def.vfx.spread))
                    .param("speed", String.valueOf(def.vfx.speed))
                    .param("radius", String.valueOf(Math.max(1.0, def.targeting.aoeSizeFeet * 0.3)))
                    .param("anchor", "TARGET")
                    .addChild(particle));
        }

        script.normalizeDefaults();
        return script;
    }

    private static ScriptBlock buildMaterialTag(String type, List<SpellDefinition.MaterialEntry> entries) {
        ScriptBlock tag = ScriptBlock.of(type);
        if (ScriptBlock.TAG_MATERIAL_OPTIONAL.equals(type)) {
            boolean anyConsume = entries.stream().anyMatch(e -> e != null && e.consume);
            tag.param("consume", String.valueOf(anyConsume));
        }
        for (SpellDefinition.MaterialEntry e : entries) {
            if (e == null || e.itemId == null || e.itemId.isBlank()) continue;
            tag.addChild(ScriptBlock.of(ScriptBlock.TAG_ITEM)
                    .param("itemId", e.itemId)
                    .param("count", String.valueOf(Math.max(1, e.count))));
        }
        return tag;
    }

    private static ScriptBlock buildTargetTag(SpellDefinition.TargetingSpec t) {
        String mode = "SELECTED";
        if (t != null && t.mode != null) {
            mode = switch (t.mode.toUpperCase(Locale.ROOT)) {
                case "SELF" -> "SELF";
                case "POINT" -> "POINT";
                case "AOE_SELF" -> "AOE_SELF";
                case "AOE_POINT" -> "AOE_POINT";
                default -> "SELECTED";
            };
        }
        boolean isAoe = "AOE_SELF".equals(mode) || "AOE_POINT".equals(mode);
        ScriptBlock target = ScriptBlock.of(ScriptBlock.TAG_TARGET)
                .param("mode", mode)
                .param("rangeFeet", String.valueOf(t != null ? t.rangeFeet : 60.0))
                .param("aoeShape", isAoe && t != null && t.aoeShape != null ? t.aoeShape : "NONE")
                .param("aoeSizeFeet", String.valueOf(isAoe && t != null ? t.aoeSizeFeet : 0.0))
                .param("aoeWidthFeet", String.valueOf(t != null && t.aoeWidthFeet > 0 ? t.aoeWidthFeet : 6.0))
                .param("aoeHeightFeet", String.valueOf(t != null && t.aoeHeightFeet > 0 ? t.aoeHeightFeet : 15.0))
                .param("aoeAngleDeg", String.valueOf(t != null && t.aoeAngleDeg > 0 ? t.aoeAngleDeg : 30.0))
                .param("maxTargets", String.valueOf(t != null ? t.maxTargets : 1))
                .param("includeCaster", String.valueOf(t != null && t.includeCaster));

        if (t != null && t.targetFilter != null && !t.targetFilter.isBlank() && !"ALL".equalsIgnoreCase(t.targetFilter)) {
            String behavior = switch (t.targetFilter.toUpperCase(Locale.ROOT)) {
                case "ENEMIES" -> "HOSTILE";
                case "ALLIES" -> "ALLY";
                default -> t.targetFilter.toUpperCase(Locale.ROOT);
            };
            target.slot("behavior", ScriptBlock.of(ScriptBlock.TAG_BEHAVIOR).param("behavior", behavior));
        }
        return target;
    }

    private static void addEffectsMatching(List<ScriptBlock> dest, SpellDefinition def, ScriptBlock defaultTarget, String... triggers) {
        if (def.effects == null) return;
        for (SpellDefinition.EffectSpec eff : def.effects) {
            if (eff == null || eff.type == null) continue;
            String et = eff.trigger != null ? eff.trigger.toUpperCase(Locale.ROOT) : "ON_HIT";
            boolean matched = false;
            for (String t : triggers) {
                if (t.equalsIgnoreCase(et)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) continue;
            ScriptBlock target = "CASTER".equalsIgnoreCase(eff.targetScope)
                    ? ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "SELF")
                    : defaultTarget.deepCopy();
            dest.add(convertEffect(eff, def.scaling, target));
        }
    }

    private static ScriptBlock convertEffect(SpellDefinition.EffectSpec eff, SpellDefinition.ScalingSpec scaling, ScriptBlock target) {
        String type = eff.type.toUpperCase(Locale.ROOT);
        int durSec = Math.max(1, eff.durationTicks > 0 ? Math.round(eff.durationTicks / 20.0f) : 10);
        return switch (type) {
            case "DAMAGE" -> ScriptBlock.of(ScriptBlock.EFF_DAMAGE)
                    .param("dice", String.valueOf(eff.diceCount))
                    .param("sides", String.valueOf(eff.diceSides))
                    .param("flat", String.valueOf(eff.flatBonus))
                    .param("damageType", eff.damageType != null && !eff.damageType.isBlank() ? eff.damageType : "FORCE")
                    .param("upcastDice", String.valueOf(eff.upcastDiceCount + (scaling != null ? scaling.upcastBonusDamageDice : 0)))
                    .param("addSpellMod", String.valueOf(eff.addSpellMod))
                    .param("addProf", String.valueOf(eff.addProficiency))
                    .param("cantripScale", String.valueOf(eff.cantripScaling || (scaling != null && scaling.cantripScalingAllDamage)))
                    .param("lifesteal", String.valueOf(eff.lifestealRatio))
                    .addChild(target);
            case "HEAL" -> ScriptBlock.of(ScriptBlock.EFF_HEAL)
                    .param("dice", String.valueOf(eff.diceCount))
                    .param("sides", String.valueOf(eff.diceSides))
                    .param("flat", String.valueOf(eff.flatBonus))
                    .param("upcastDice", String.valueOf(eff.upcastDiceCount + (scaling != null ? scaling.upcastBonusHealDice : 0)))
                    .param("addSpellMod", String.valueOf(eff.addSpellMod))
                    .addChild(target);
            case "TEMP_HP" -> ScriptBlock.of(ScriptBlock.EFF_TEMP_HP)
                    .param("dice", String.valueOf(eff.diceCount))
                    .param("sides", String.valueOf(eff.diceSides))
                    .param("flat", String.valueOf(eff.flatBonus))
                    .param("upcastDice", String.valueOf(eff.upcastDiceCount))
                    .addChild(target);
            case "APPLY_EFFECT" -> ScriptBlock.of(ScriptBlock.EFF_APPLY_STATUS)
                    .param("effectId", eff.effectId != null ? eff.effectId : "")
                    .param("seconds", String.valueOf(durSec))
                    .param("amplifier", String.valueOf(eff.amplifier))
                    .addChild(target);
            case "REMOVE_EFFECT" -> ScriptBlock.of(ScriptBlock.EFF_REMOVE_STATUS)
                    .param("effectId", eff.effectId != null ? eff.effectId : "")
                    .param("removeAllHarmful", String.valueOf(eff.removeAllHarmful))
                    .addChild(target);
            case "AC_BONUS" -> ScriptBlock.of(ScriptBlock.EFF_AC_BONUS)
                    .param("value", String.valueOf(Math.max(1, eff.flatBonus > 0 ? eff.flatBonus : 2)))
                    .param("seconds", String.valueOf(durSec))
                    .addChild(target);
            case "RESISTANCE" -> ScriptBlock.of(ScriptBlock.EFF_RESISTANCE)
                    .param("damageType", eff.damageType != null && !eff.damageType.isBlank() ? eff.damageType : "ALL")
                    .param("seconds", String.valueOf(durSec))
                    .addChild(target);
            case "VULNERABILITY" -> ScriptBlock.of(ScriptBlock.EFF_VULNERABILITY)
                    .param("damageType", eff.damageType != null && !eff.damageType.isBlank() ? eff.damageType : "ALL")
                    .param("seconds", String.valueOf(durSec))
                    .addChild(target);
            case "IMMUNITY" -> ScriptBlock.of(ScriptBlock.EFF_IMMUNITY)
                    .param("damageType", eff.damageType != null && !eff.damageType.isBlank() ? eff.damageType : "ALL")
                    .param("seconds", String.valueOf(durSec))
                    .addChild(target);
            case "ADVANTAGE" -> ScriptBlock.of(ScriptBlock.EFF_ADVANTAGE)
                    .param("advantageMode", eff.advantageMode != null ? eff.advantageMode : "ATTACK_ADV")
                    .param("seconds", String.valueOf(durSec))
                    .param("consumeOnUse", String.valueOf(eff.consumeOnUse))
                    .addChild(target);
            case "MARK" -> ScriptBlock.of(ScriptBlock.EFF_MARK)
                    .param("dice", String.valueOf(eff.diceCount))
                    .param("sides", String.valueOf(eff.diceSides))
                    .param("damageType", eff.damageType != null && !eff.damageType.isBlank() ? eff.damageType : "FORCE")
                    .param("seconds", String.valueOf(durSec))
                    .addChild(target);
            case "TELEPORT", "KNOCKBACK", "PULL" -> ScriptBlock.of(ScriptBlock.EFF_MOVE)
                    .param("moveType", type)
                    .param("strength", String.valueOf(eff.strength))
                    .param("vertical", String.valueOf(eff.verticalBoost))
                    .addChild(target);
            case "LIGHT" -> ScriptBlock.of(ScriptBlock.EFF_LIGHT)
                    .param("seconds", String.valueOf(durSec))
                    .addChild(target);
            default -> ScriptBlock.of(ScriptBlock.EFF_DAMAGE)
                    .param("dice", "1").param("sides", "6").param("damageType", "FORCE")
                    .addChild(target);
        };
    }

    /**
     * Пример 1 пользователя: заклинание 2-го уровня, бьет моба раз в 2 секунды, 5 раз,
     * с массивом фокусируемых материалов и обязательным расходуемым материалом.
     */
    public static AbilityScript createPeriodicPulseExample() {
        AbilityScript script = new AbilityScript();

        ScriptBlock comps = ScriptBlock.of(ScriptBlock.COMPONENTS)
                .addChild(ScriptBlock.of(ScriptBlock.TAG_SPELL_SLOT).param("level", "2"))
                .addChild(ScriptBlock.of(ScriptBlock.TAG_CAST_TIME).param("castTime", "ACTION"))
                .addChild(ScriptBlock.of(ScriptBlock.TAG_SCHOOL).param("school", "EVOCATION"))
                .addChild(ScriptBlock.of(ScriptBlock.TAG_VERBAL))
                .addChild(ScriptBlock.of(ScriptBlock.TAG_MATERIAL_OPTIONAL).param("consume", "false")
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_ITEM).param("itemId", "minecraft:amethyst_shard").param("count", "1"))
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_ITEM).param("itemId", "minecraft:redstone").param("count", "1")))
                .addChild(ScriptBlock.of(ScriptBlock.TAG_MATERIAL_CONSUMED)
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_ITEM).param("itemId", "minecraft:gold_nugget").param("count", "1")));

        ScriptBlock target = ScriptBlock.of(ScriptBlock.TAG_TARGET)
                .param("mode", "SELECTED")
                .param("rangeFeet", "60")
                .slot("behavior", ScriptBlock.of(ScriptBlock.TAG_BEHAVIOR).param("behavior", "HOSTILE"));

        ScriptBlock loop = ScriptBlock.of(ScriptBlock.FLOW_REPEAT)
                .param("count", "5")
                .addChild(ScriptBlock.of(ScriptBlock.EFF_DAMAGE)
                        .param("dice", "1").param("sides", "8").param("flat", "0")
                        .param("damageType", "LIGHTNING").param("upcastDice", "1")
                        .addChild(target))
                .addChild(ScriptBlock.of(ScriptBlock.FLOW_WAIT).param("seconds", "2.0"));

        script.mechanics.add(comps);
        script.mechanics.add(loop);

        script.sound.add(ScriptBlock.of(ScriptBlock.SFX_PLAY)
                .param("soundId", "minecraft:entity.evoker.cast_spell")
                .param("volume", "1.0").param("pitch", "1.1").param("pitchEnd", "0.8")
                .param("echoCount", "2").param("echoDelay", "0.35").param("anchor", "CASTER"));

        script.vfx.add(ScriptBlock.of(ScriptBlock.VFX_EMIT)
                .param("shape", "SPIRAL").param("count", "24").param("spread", "0.3").param("speed", "0.05")
                .param("radius", "1.8").param("anchor", "TARGET")
                .addChild(ScriptBlock.of(ScriptBlock.TAG_PARTICLE).param("particleId", "minecraft:electric_spark")));

        script.normalizeDefaults();
        return script;
    }

    /**
     * Пример 2 пользователя: кара (бонусное действие, 2 ячейка) — при попадании оружием
     * ждет 0.5 сек, наносит урон и отправляет мидпоинт-сигнал на дорожки Звука и Визуала.
     */
    public static AbilityScript createDelayedSmiteExample() {
        AbilityScript script = new AbilityScript();

        ScriptBlock comps = ScriptBlock.of(ScriptBlock.COMPONENTS)
                .addChild(ScriptBlock.of(ScriptBlock.TAG_SPELL_SLOT).param("level", "2"))
                .addChild(ScriptBlock.of(ScriptBlock.TAG_CAST_TIME).param("castTime", "BONUS_ACTION"))
                .addChild(ScriptBlock.of(ScriptBlock.TAG_VERBAL));

        ScriptBlock onHit = ScriptBlock.of(ScriptBlock.FLOW_ON_EVENT)
                .param("event", "WEAPON_HIT")
                .param("duration", "60")
                .param("consume", "true")
                .addChild(ScriptBlock.of(ScriptBlock.FLOW_EMIT_SIGNAL).param("signal", "smite_hit"))
                .addChild(ScriptBlock.of(ScriptBlock.FLOW_WAIT).param("seconds", "0.5"))
                .addChild(ScriptBlock.of(ScriptBlock.EFF_DAMAGE)
                        .param("dice", "3").param("sides", "8").param("flat", "0")
                        .param("damageType", "RADIANT").param("upcastDice", "1")
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_TARGET).param("mode", "EVENT_TARGET")));

        script.mechanics.add(comps);
        script.mechanics.add(onHit);

        script.sound.add(ScriptBlock.of(ScriptBlock.SFX_PLAY)
                .param("soundId", "minecraft:block.bell.resonate")
                .param("volume", "0.9").param("pitch", "1.3").param("pitchEnd", "1.3")
                .param("echoCount", "0").param("echoDelay", "0.2").param("anchor", "CASTER"));
        script.sound.add(ScriptBlock.of(ScriptBlock.FLOW_ON_SIGNAL)
                .param("signal", "smite_hit")
                .addChild(ScriptBlock.of(ScriptBlock.FLOW_WAIT).param("seconds", "0.5"))
                .addChild(ScriptBlock.of(ScriptBlock.SFX_PLAY)
                        .param("soundId", "minecraft:entity.lightning_bolt.thunder")
                        .param("volume", "0.85").param("pitch", "1.2").param("pitchEnd", "0.9")
                        .param("echoCount", "1").param("echoDelay", "0.25").param("anchor", "TARGET")));

        script.vfx.add(ScriptBlock.of(ScriptBlock.FLOW_ON_SIGNAL)
                .param("signal", "smite_hit")
                .addChild(ScriptBlock.of(ScriptBlock.FLOW_WAIT).param("seconds", "0.5"))
                .addChild(ScriptBlock.of(ScriptBlock.VFX_EMIT)
                        .param("shape", "BURST").param("count", "32").param("spread", "0.6").param("speed", "0.12")
                        .param("radius", "2.0").param("anchor", "TARGET")
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_PARTICLE).param("particleId", "minecraft:end_rod"))
                        .addChild(ScriptBlock.of(ScriptBlock.TAG_PARTICLE).param("particleId", "minecraft:flame"))));

        script.normalizeDefaults();
        return script;
    }
}
