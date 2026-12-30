package com.dndmod.dndmod.spell.custom.script;

import com.dndmod.dndmod.spell.custom.SpellDefinition;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Компилирует метаданные {@link SpellDefinition} из блока {@code COMPONENTS} и первого {@code TAG_TARGET}
 * в {@link AbilityScript}, поддерживая отдельные теги школы, классов, мин. уровня, автоизучения,
 * типа способности и отдельных блоков ресурсов.
 */
public final class AbilityScriptCompiler {

    private AbilityScriptCompiler() {}

    public static void syncMetadataFromScript(SpellDefinition def) {
        if (def == null || def.script == null || def.script.isEmpty()) {
            return;
        }
        List<ScriptBlock> mech = def.script.mechanics;
        if (mech == null) return;

        ScriptBlock comps = findFirstByType(mech, ScriptBlock.COMPONENTS);
        if (comps != null && comps.children != null) {
            def.level = 0;
            def.bonusAction = false;
            def.verbal = false;
            def.somatic = false;
            def.material = false;
            def.concentration = false;
            def.ritual = false;
            def.requiresSight = false;
            def.autoKnown = false;
            def.optionalMaterials.clear();
            def.consumedMaterials.clear();
            def.resourceCosts.clear();
            def.customPools.clear();
            def.castOptions.clear();
            def.castingStat = "AUTO";

            List<String> collectedClasses = new ArrayList<>();
            boolean hasClassTag = false;
            List<String> collectedSubclasses = new ArrayList<>();
            boolean hasSubclassTag = false;
            List<String> collectedRaces = new ArrayList<>();
            boolean hasRaceTag = false;
            List<String> collectedSubraces = new ArrayList<>();
            boolean hasSubraceTag = false;
            List<String> collectedAncestries = new ArrayList<>();
            boolean hasAncestryTag = false;
            List<String> collectedOptions = new ArrayList<>();
            boolean hasOptionTag = false;

            for (ScriptBlock child : comps.children) {
                if (child == null || child.type == null) continue;
                String ctUpper = child.type.toUpperCase(Locale.ROOT);
                if (ScriptBlock.TAG_CUSTOM_POOL.equals(ctUpper)) {
                    def.customPools.add(new SpellDefinition.CustomResourcePoolSpec(
                            child.getStr("poolId", ""),
                            child.getStr("maxExpr", "1"),
                            Math.max(1, child.getInt("cost", 1)),
                            child.getStr("recharge", "LONG_REST"),
                            Math.max(0, child.getInt("cooldownSec", 0))
                    ));
                    continue;
                }
                if (ScriptBlock.isResourceBlockType(ctUpper)) {
                    String res = ScriptBlock.resourceKeyFromBlockType(child);
                    String rawAmt = child.getStr("amount", "1").trim();
                    int amount = 1;
                    try {
                        amount = Math.max(1, Integer.parseInt(rawAmt));
                    } catch (NumberFormatException ignored) {
                        amount = 1;
                    }
                    def.resourceCosts.add(new SpellDefinition.ResourceCost(res, amount, rawAmt));
                    if ("SUPERIORITY_DIE".equals(res) && def.isManeuver() && def.maneuver != null) {
                        def.maneuver.superiorityDieCost = Math.max(0, Math.min(4, amount));
                    }
                    continue;
                }
                switch (ctUpper) {
                    case ScriptBlock.TAG_SPELL_SLOT -> def.level = Math.max(0, Math.min(5, child.getInt("level", 1)));
                    case ScriptBlock.TAG_CAST_TIME -> {
                        String ct = child.getStr("castTime", "ACTION");
                        def.bonusAction = "BONUS_ACTION".equalsIgnoreCase(ct);
                    }
                    case ScriptBlock.TAG_VERBAL -> def.verbal = true;
                    case ScriptBlock.TAG_SOMATIC -> def.somatic = true;
                    case ScriptBlock.TAG_CONCENTRATION -> def.concentration = true;
                    case ScriptBlock.TAG_RITUAL -> def.ritual = true;
                    case ScriptBlock.TAG_REQUIRES_SIGHT -> def.requiresSight = true;
                    case ScriptBlock.TAG_SCHOOL -> {
                        String sch = child.getStr("school", def.school).trim();
                        if (!sch.isEmpty()) def.school = sch.toUpperCase(Locale.ROOT);
                    }
                    case ScriptBlock.TAG_AUTO_KNOWN -> def.autoKnown = true;
                    case ScriptBlock.TAG_MIN_LEVEL -> def.minLevel = Math.max(1, Math.min(10, child.getInt("minLevel", 1)));
                    case ScriptBlock.TAG_CLASS -> {
                        String cls = child.getStr("classId", "").trim().toLowerCase(Locale.ROOT);
                        if (!cls.isEmpty()) {
                            hasClassTag = true;
                            if (!collectedClasses.contains(cls)) collectedClasses.add(cls);
                        }
                    }
                    case ScriptBlock.TAG_SUBCLASS -> {
                        String sc = child.getStr("subclassId", "").trim().toLowerCase(Locale.ROOT);
                        if (!sc.isEmpty()) {
                            hasSubclassTag = true;
                            if (!collectedSubclasses.contains(sc)) collectedSubclasses.add(sc);
                        }
                    }
                    case ScriptBlock.TAG_RACE -> {
                        String r = child.getStr("raceId", "").trim().toLowerCase(Locale.ROOT);
                        if (!r.isEmpty()) {
                            hasRaceTag = true;
                            if (!collectedRaces.contains(r)) collectedRaces.add(r);
                        }
                    }
                    case ScriptBlock.TAG_SUBRACE -> {
                        String sr = child.getStr("subraceId", "").trim().toLowerCase(Locale.ROOT);
                        if (!sr.isEmpty()) {
                            hasSubraceTag = true;
                            if (!collectedSubraces.contains(sr)) collectedSubraces.add(sr);
                        }
                    }
                    case ScriptBlock.TAG_DRAGON_ANCESTRY -> {
                        String da = child.getStr("ancestryId", "").trim().toLowerCase(Locale.ROOT);
                        if (!da.isEmpty()) {
                            hasAncestryTag = true;
                            if (!collectedAncestries.contains(da)) collectedAncestries.add(da);
                        }
                    }
                    case ScriptBlock.TAG_SUBCLASS_OPTION -> {
                        String opt = child.getStr("optionId", "").trim().toLowerCase(Locale.ROOT);
                        if (!opt.isEmpty()) {
                            hasOptionTag = true;
                            if (!collectedOptions.contains(opt)) collectedOptions.add(opt);
                        }
                    }
                    case ScriptBlock.TAG_CASTING_STAT -> {
                        String st = child.getStr("stat", "AUTO").trim().toUpperCase(Locale.ROOT);
                        if (!st.isEmpty()) def.castingStat = st;
                    }
                    case ScriptBlock.TAG_CAST_OPTION -> {
                        String optId = child.getStr("optionId", "").trim();
                        String label = child.getStr("label", optId).trim();
                        if (!optId.isEmpty()) {
                            def.castOptions.add(new SpellDefinition.CastOptionSpec(optId, label));
                        }
                    }
                    case ScriptBlock.TAG_ABILITY_KIND -> {
                        String kind = child.getStr("kind", "SPELL").trim().toUpperCase(Locale.ROOT);
                        if ("SPELL".equals(kind) || "CLASS_ABILITY".equals(kind) || "RACIAL_ABILITY".equals(kind)
                                || "MANEUVER".equals(kind) || "PASSIVE_FEATURE".equals(kind)) {
                            def.abilityKind = kind;
                        }
                    }
                    case ScriptBlock.TAG_MATERIAL_OPTIONAL -> {
                        boolean consume = child.getBool("consume", false);
                        collectMaterialEntries(child, def.optionalMaterials, consume);
                        if (!def.optionalMaterials.isEmpty()) def.material = true;
                    }
                    case ScriptBlock.TAG_MATERIAL_CONSUMED -> {
                        collectMaterialEntries(child, def.consumedMaterials, true);
                        if (!def.consumedMaterials.isEmpty()) def.material = true;
                    }
                }
            }
            if (hasClassTag) {
                def.allowedClasses = collectedClasses;
            }
            if (hasSubclassTag) {
                def.allowedSubclasses = collectedSubclasses;
            }
            if (hasRaceTag) {
                def.allowedRaces = collectedRaces;
            }
            if (hasSubraceTag) {
                def.allowedSubraces = collectedSubraces;
            }
            if (hasAncestryTag) {
                def.allowedDragonAncestries = collectedAncestries;
            }
            if (hasOptionTag) {
                def.allowedSubclassOptions = collectedOptions;
            }
        }

        ScriptBlock firstTarget = findFirstRecursive(mech, ScriptBlock.TAG_TARGET);
        if (firstTarget != null && def.targeting != null) {
            String mode = firstTarget.getStr("mode", "SELECTED").toUpperCase(Locale.ROOT);
            def.targeting.mode = switch (mode) {
                case "POINT" -> "POINT";
                case "SELF", "HELD_ITEM" -> "SELF";
                case "AOE_SELF" -> "AOE_SELF";
                case "AOE_POINT" -> "AOE_POINT";
                default -> "SINGLE";
            };
            def.targeting.rangeFeet = Math.max(0.0, firstTarget.getDouble("rangeFeet", def.targeting.rangeFeet));
            // БАГФИКС: Одиночные и self-заклинания (Magic Missile, Firebolt и др.) получали ложную зону SPHERE 15 фт.
            // ПРИЧИНА: TAG_TARGET по умолчанию хранил aoeShape=SPHERE, а компилятор копировал его в def.targeting независимо от mode.
            boolean isAoeMode = "AOE_SELF".equals(mode) || "AOE_POINT".equals(mode);
            if (isAoeMode) {
                String rawShape = firstTarget.getStr("aoeShape", "SPHERE").trim().toUpperCase(Locale.ROOT);
                def.targeting.aoeShape = rawShape.isEmpty() ? "NONE" : rawShape;
                def.targeting.aoeSizeFeet = "NONE".equals(def.targeting.aoeShape)
                        ? 0.0
                        : Math.max(0.0, firstTarget.getDouble("aoeSizeFeet", def.targeting.aoeSizeFeet));
                def.targeting.aoeWidthFeet = Math.max(0.0, firstTarget.getDouble(
                        "aoeWidthFeet", def.targeting.aoeWidthFeet > 0 ? def.targeting.aoeWidthFeet : 6.0));
                def.targeting.aoeHeightFeet = Math.max(0.0, firstTarget.getDouble(
                        "aoeHeightFeet", def.targeting.aoeHeightFeet > 0 ? def.targeting.aoeHeightFeet : 15.0));
                def.targeting.aoeAngleDeg = Math.max(1.0, Math.min(89.0, firstTarget.getDouble(
                        "aoeAngleDeg", def.targeting.aoeAngleDeg > 0 ? def.targeting.aoeAngleDeg : 30.0)));
            } else {
                def.targeting.aoeShape = "NONE";
                def.targeting.aoeSizeFeet = 0.0;
            }
            def.targeting.maxTargetsExpr = firstTarget.getStr("maxTargets", "").trim();
            def.targeting.maxTargets = Math.max(1, firstTarget.getInt("maxTargets", def.targeting.maxTargets));
            def.targeting.includeCaster = firstTarget.getBool("includeCaster", def.targeting.includeCaster);
            ScriptBlock beh = firstTarget.slots != null ? firstTarget.slots.get("behavior") : null;
            if (beh == null && firstTarget.children != null) {
                for (ScriptBlock c : firstTarget.children) {
                    if (c != null && ScriptBlock.TAG_BEHAVIOR.equalsIgnoreCase(c.type)) {
                        beh = c;
                        break;
                    }
                }
            }
            if (beh != null && ScriptBlock.TAG_BEHAVIOR.equalsIgnoreCase(beh.type)) {
                String b = beh.getStr("behavior", "ALL").toUpperCase(Locale.ROOT);
                def.targeting.targetFilter = switch (b) {
                    case "HOSTILE" -> "ENEMIES";
                    case "ALLY" -> "ALLIES";
                    default -> b;
                };
            }
            // БАГФИКС: После миграции заклинаний на JSON/редактор перестало работать самонаведение по ПКМ в воздухе.
            // ПРИЧИНА: Компилятор скрипта синхронизировал includeCaster из TAG_TARGET, но никогда не обновлял
            // def.targeting.selfTargetableOnAir (по умолчанию false).
            if ("SELF_AND_ALLIES".equalsIgnoreCase(def.targeting.targetFilter)) {
                def.targeting.includeCaster = true;
            }
            if ("SELF".equals(mode) || "HELD_ITEM".equals(mode)) {
                def.targeting.selfTargetableOnAir = true;
            } else if ("SELECTED".equals(mode) || "RAYCAST".equals(mode)) {
                def.targeting.selfTargetableOnAir = def.targeting.includeCaster
                        || "SELF_AND_ALLIES".equalsIgnoreCase(def.targeting.targetFilter);
            } else {
                def.targeting.selfTargetableOnAir = false;
            }
        } else if (def.targeting != null) {
            ScriptBlock firstZone = findFirstRecursive(mech, ScriptBlock.EFF_CREATE_ZONE);
            if (firstZone != null) {
                def.targeting.aoeShape = firstZone.getStr("shape", "CYLINDER").trim().toUpperCase(Locale.ROOT);
                def.targeting.aoeSizeFeet = Math.max(0.0, firstZone.getDouble("radiusFeet", 10.0));
                def.targeting.aoeHeightFeet = Math.max(0.0, firstZone.getDouble("heightFeet", 15.0));
            }
        }

        // Синхронизация resolution (атака / спасбросок) из реальных блоков скрипта для единого источника правды в тултипах и ядре
        if (def.resolution != null) {
            ScriptBlock firstAtk = findFirstRecursive(mech, ScriptBlock.CHECK_SPELL_ATTACK);
            ScriptBlock firstSave = findFirstRecursive(mech, ScriptBlock.CHECK_SAVING_THROW);
            if (firstAtk != null) {
                def.resolution.type = "SPELL_ATTACK";
            } else if (firstSave != null) {
                def.resolution.type = "SAVING_THROW";
                def.resolution.saveStat = firstSave.getStr("saveStat", "DEXTERITY").trim().toUpperCase(Locale.ROOT);
                def.resolution.onSaveSuccess = firstSave.getStr("onSuccess", "HALF_DAMAGE").trim().toUpperCase(Locale.ROOT);
            } else if (def.builtinBehavior == null || def.builtinBehavior.isBlank()) {
                def.resolution.type = "AUTO";
            }
        }

        if (def.runtime != null) {
            def.runtime.hasRecastHandler = false;
            def.runtime.recastFreeSlot = true;
            ScriptBlock recast = findFirstByType(mech, ScriptBlock.FLOW_ON_RECAST);
            if (recast != null) {
                def.runtime.hasRecastHandler = true;
                def.runtime.recastFreeSlot = recast.getBool("freeSlot", true);
            }
            def.runtime.selectSpellSlotToRestore = hasDynamicSlotRestore(mech);
        }

        ScriptBlock firstEvent = findFirstByType(mech, ScriptBlock.FLOW_ON_EVENT);
        if (firstEvent != null && def.runtime != null) {
            String ev = firstEvent.getStr("event", "").toUpperCase(Locale.ROOT);
            if ("WEAPON_HIT".equals(ev) || "MELEE_HIT".equals(ev) || "RANGED_HIT".equals(ev)) {
                def.runtime.executionMode = "ON_WEAPON_HIT";
                def.runtime.weaponMeleeOnly = "MELEE_HIT".equals(ev);
                def.runtime.consumeOnTrigger = firstEvent.getBool("consume", true);
            } else if ("DAMAGE_TAKEN".equals(ev) || "ATTACKED".equals(ev)) {
                def.runtime.executionMode = "REACTION_TRIGGER";
                def.runtime.reactionCondition = "ATTACKED".equals(ev) ? "ON_ATTACKED" : "ON_ANY_HIT";
                def.runtime.consumeOnTrigger = firstEvent.getBool("consume", true);
            }
        }
    }

    private static void collectMaterialEntries(ScriptBlock materialTag, List<SpellDefinition.MaterialEntry> out, boolean consume) {
        boolean foundAny = false;
        // 1. Новые C-блоковые контейнеры: предметы лежат прямо внутри children
        if (materialTag.children != null && !materialTag.children.isEmpty()) {
            for (ScriptBlock child : materialTag.children) {
                if (child == null) continue;
                if (ScriptBlock.TAG_LIST.equalsIgnoreCase(child.type) && child.children != null) {
                    for (ScriptBlock inner : child.children) {
                        if (inner != null && ScriptBlock.TAG_ITEM.equalsIgnoreCase(inner.type)) {
                            addItemEntry(inner, out, consume);
                            foundAny = true;
                        }
                    }
                } else if (ScriptBlock.TAG_ITEM.equalsIgnoreCase(child.type)) {
                    addItemEntry(child, out, consume);
                    foundAny = true;
                }
            }
        }
        // 2. Обратная совместимость со старыми slots["item"]
        ScriptBlock itemSlot = materialTag.slots != null ? materialTag.slots.get("item") : null;
        if (itemSlot != null) {
            if (ScriptBlock.TAG_LIST.equalsIgnoreCase(itemSlot.type) && itemSlot.children != null) {
                for (ScriptBlock child : itemSlot.children) {
                    if (child != null && ScriptBlock.TAG_ITEM.equalsIgnoreCase(child.type)) {
                        addItemEntry(child, out, consume);
                        foundAny = true;
                    }
                }
            } else if (ScriptBlock.TAG_ITEM.equalsIgnoreCase(itemSlot.type)) {
                addItemEntry(itemSlot, out, consume);
                foundAny = true;
            }
        }
        if (!foundAny) {
            String fallbackId = materialTag.getStr("itemId", "");
            if (!fallbackId.isBlank()) {
                out.add(new SpellDefinition.MaterialEntry(fallbackId.trim(), Math.max(1, materialTag.getInt("count", 1)), consume));
            }
        }
    }

    private static void addItemEntry(ScriptBlock itemBlock, List<SpellDefinition.MaterialEntry> out, boolean consume) {
        String id = itemBlock.getStr("itemId", "").trim();
        if (id.isEmpty()) return;
        out.add(new SpellDefinition.MaterialEntry(id, Math.max(1, itemBlock.getInt("count", 1)), consume));
    }

    private static ScriptBlock findFirstByType(List<ScriptBlock> list, String type) {
        if (list == null) return null;
        for (ScriptBlock b : list) {
            if (b != null && type.equalsIgnoreCase(b.type)) {
                return b;
            }
        }
        return null;
    }

    private static boolean hasDynamicSlotRestore(List<ScriptBlock> list) {
        if (list == null) return false;
        for (ScriptBlock b : list) {
            if (b == null) continue;
            if (ScriptBlock.EFF_RESTORE_RESOURCE.equalsIgnoreCase(b.type) && b.children != null) {
                for (ScriptBlock c : b.children) {
                    if (c != null && ScriptBlock.TAG_SPELL_SLOT.equalsIgnoreCase(c.type)) {
                        String lvlExpr = c.getStr("level", "").toLowerCase(Locale.ROOT);
                        if (lvlExpr.contains("castlevel")) {
                            return true;
                        }
                    }
                }
            }
            if (hasDynamicSlotRestore(b.children) || hasDynamicSlotRestore(b.elseChildren)) {
                return true;
            }
        }
        return false;
    }

    private static ScriptBlock findFirstRecursive(List<ScriptBlock> list, String type) {
        if (list == null) return null;
        for (ScriptBlock b : list) {
            if (b == null) continue;
            if (type.equalsIgnoreCase(b.type)) return b;
            if (b.slots != null) {
                for (ScriptBlock s : b.slots.values()) {
                    if (s != null && type.equalsIgnoreCase(s.type)) return s;
                }
            }
            ScriptBlock found = findFirstRecursive(b.children, type);
            if (found != null) return found;
            found = findFirstRecursive(b.elseChildren, type);
            if (found != null) return found;
        }
        return null;
    }
}
