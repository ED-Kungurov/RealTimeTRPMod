package com.dndmod.dndmod.client.gui.blueprint;

import com.dndmod.dndmod.spell.custom.SpellDefinition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Модель графа Blueprint-нод и связей для визуального отображения {@link SpellDefinition}.
 */
public final class BlueprintNode {

    public enum Kind {
        EVENT,
        TARGETING,
        RESOLUTION,
        BUILTIN,
        EFFECT,
        SCALING,
        VFX
    }

    public record Wire(String fromNodeId, boolean altPin, String toNodeId, int color) {}

    public record Graph(List<BlueprintNode> nodes, Map<String, BlueprintNode> byId, List<Wire> wires) {}

    public final String id;
    public final Kind kind;
    public final String title;
    public final int headerColor;
    public int x;
    public int y;
    public final int w;
    public final int h;
    public final int effectIndex;
    public final List<String> lines;
    public final boolean hasExecIn;
    public final boolean hasExecOut;
    public final boolean hasAltOut;

    private BlueprintNode(String id, Kind kind, String title, int headerColor,
                          int x, int y, int w, int h, int effectIndex, List<String> lines,
                          boolean hasExecIn, boolean hasExecOut, boolean hasAltOut) {
        this.id = id;
        this.kind = kind;
        this.title = title;
        this.headerColor = headerColor;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.effectIndex = effectIndex;
        this.lines = lines;
        this.hasExecIn = hasExecIn;
        this.hasExecOut = hasExecOut;
        this.hasAltOut = hasAltOut;
    }

    public int getExecInX() {
        return x;
    }

    public int getExecInY() {
        return y + 26;
    }

    public int getExecOutX() {
        return x + w;
    }

    public int getExecOutY(boolean altPin) {
        return altPin && hasAltOut ? (y + 39) : (y + 26);
    }

    public static Graph buildGraph(SpellDefinition def) {
        def.normalizeDefaults();
        List<BlueprintNode> nodes = new ArrayList<>();
        Map<String, BlueprintNode> byId = new LinkedHashMap<>();
        List<Wire> wires = new ArrayList<>();

        // 1. Event / Trigger Node
        String execMode = def.runtime.executionMode.toUpperCase(Locale.ROOT);
        List<String> eventLines = new ArrayList<>();
        eventLines.add(def.isManeuver() ? "Kind: MANEUVER" : "Kind: SPELL L" + def.level);
        eventLines.add("Mode: " + execMode);
        eventLines.add(def.bonusAction ? "Time: Bonus Action" : "Time: Action");
        if (def.concentration) eventLines.add("Concentration (" + def.durationSeconds + "s)");
        addNode(nodes, byId, def, "event", Kind.EVENT,
                "Event: " + execMode, BlueprintTheme.HDR_EVENT,
                20, 24, 152, eventLines, false, true, false);

        // 2. Targeting Node
        List<String> targetLines = new ArrayList<>();
        targetLines.add("Mode: " + def.targeting.mode + " (" + (int) def.targeting.rangeFeet + "ft)");
        if (!"NONE".equalsIgnoreCase(def.targeting.aoeShape)) {
            targetLines.add("AoE: " + def.targeting.aoeShape + " " + (int) def.targeting.aoeSizeFeet + "ft");
        }
        targetLines.add("Filter: " + def.targeting.targetFilter + " x" + def.targeting.maxTargets);
        addNode(nodes, byId, def, "targeting", Kind.TARGETING,
                "Targeting", BlueprintTheme.HDR_TARGET,
                204, 24, 152, targetLines, true, true, false);
        wires.add(new Wire("event", false, "targeting", BlueprintTheme.WIRE_EXEC));

        // 3. Resolution Node
        List<String> resLines = new ArrayList<>();
        resLines.add("Check: " + def.resolution.type);
        if ("SAVING_THROW".equalsIgnoreCase(def.resolution.type)) {
            resLines.add("Save: " + def.resolution.saveStat + " / " + def.resolution.onSaveSuccess);
        } else if (def.resolution.projectiles > 1) {
            resLines.add("Projectiles: x" + def.resolution.projectiles);
        }
        addNode(nodes, byId, def, "resolution", Kind.RESOLUTION,
                "Resolution", BlueprintTheme.HDR_RESOLVE,
                388, 24, 154, resLines, true, true, "SAVING_THROW".equalsIgnoreCase(def.resolution.type));
        wires.add(new Wire("targeting", false, "resolution", BlueprintTheme.WIRE_EXEC));

        // 4. Optional Built-in Behavior Node
        boolean hasBuiltin = def.builtinBehavior != null && !def.builtinBehavior.isBlank();
        if (hasBuiltin) {
            List<String> builtinLines = List.of(
                    "Handler: " + def.builtinBehavior,
                    "Native mechanics active"
            );
            addNode(nodes, byId, def, "builtin", Kind.BUILTIN,
                    "Built-in Logic", BlueprintTheme.HDR_BUILTIN,
                    204, 134, 152, builtinLines, true, false, false);
            wires.add(new Wire("event", false, "builtin", BlueprintTheme.WIRE_BUILTIN));
        }

        // 5. VFX & Sound Node
        List<String> vfxLines = new ArrayList<>();
        vfxLines.add("Shape: " + def.vfx.shape + " x" + def.vfx.particleCount);
        vfxLines.add(shortId(def.vfx.particleId));
        if (def.vfx.castSound != null && !def.vfx.castSound.isEmpty()) {
            vfxLines.add("SFX: " + shortId(def.vfx.castSound));
        }
        addNode(nodes, byId, def, "vfx", Kind.VFX,
                "VFX & Audio", BlueprintTheme.HDR_VFX,
                20, 148, 152, vfxLines, true, false, false);
        wires.add(new Wire("event", false, "vfx", BlueprintTheme.WIRE_VFX));

        // 6. Scaling Node
        List<String> scaleLines = new ArrayList<>();
        scaleLines.add("+Dmg Dice: " + def.scaling.upcastBonusDamageDice + "  +Heal: " + def.scaling.upcastBonusHealDice);
        scaleLines.add("+Targets: " + def.targeting.upcastExtraTargets + "  +Proj: " + def.resolution.upcastExtraProjectiles);
        if (def.level == 0 && def.scaling.cantripScalingAllDamage) {
            scaleLines.add("Cantrip auto-tiering");
        }
        addNode(nodes, byId, def, "scaling", Kind.SCALING,
                "Upcast & Scaling", BlueprintTheme.HDR_SCALING,
                20, 248, 152, scaleLines, true, false, false);
        wires.add(new Wire("event", false, "scaling", BlueprintTheme.WIRE_SCALING));

        // 7. Effect Nodes
        int effectY = 20;
        for (int i = 0; i < def.effects.size(); i++) {
            SpellDefinition.EffectSpec eff = def.effects.get(i);
            String nodeId = "effect_" + i;
            String effType = eff.type != null ? eff.type.toUpperCase(Locale.ROOT) : "DAMAGE";
            String trig = eff.trigger != null ? eff.trigger.toUpperCase(Locale.ROOT) : "ON_HIT";
            int hdrColor = headerColorForEffect(effType);

            List<String> lines = summarizeEffectLines(eff, effType, trig);
            addNode(nodes, byId, def, nodeId, Kind.EFFECT,
                    "#" + (i + 1) + " " + effType, hdrColor,
                    574, effectY, 162, lines, true, false, false);
            effectY += 80;

            if ("ON_CAST".equals(trig)) {
                wires.add(new Wire("event", false, nodeId, BlueprintTheme.WIRE_EXEC));
            } else if ("ON_SAVE_PASS".equals(trig) && byId.get("resolution").hasAltOut) {
                wires.add(new Wire("resolution", true, nodeId, BlueprintTheme.WIRE_PASS));
            } else {
                wires.add(new Wire("resolution", false, nodeId, BlueprintTheme.WIRE_EXEC));
            }
        }

        return new Graph(nodes, byId, wires);
    }

    private static void addNode(List<BlueprintNode> nodes, Map<String, BlueprintNode> byId,
                                SpellDefinition def, String id, Kind kind, String title, int headerColor,
                                int defX, int defY, int w, List<String> lines,
                                boolean hasExecIn, boolean hasExecOut, boolean hasAltOut) {
        int x = defX;
        int y = defY;
        if (def.nodePositions != null && def.nodePositions.containsKey(id)) {
            int[] pos = def.nodePositions.get(id);
            if (pos != null && pos.length >= 2) {
                x = pos[0];
                y = pos[1];
            }
        }
        int effIdx = id.startsWith("effect_") ? Integer.parseInt(id.substring("effect_".length())) : -1;
        int h = Math.max(54, 24 + lines.size() * 12 + 6);
        BlueprintNode node = new BlueprintNode(id, kind, title, headerColor, x, y, w, h, effIdx, lines, hasExecIn, hasExecOut, hasAltOut);
        nodes.add(node);
        byId.put(id, node);
    }

    private static int headerColorForEffect(String effType) {
        return switch (effType) {
            case "DAMAGE", "MARK", "VULNERABILITY" -> BlueprintTheme.HDR_DAMAGE;
            case "HEAL", "TEMP_HP", "REMOVE_EFFECT" -> BlueprintTheme.HDR_HEAL;
            default -> BlueprintTheme.HDR_BUFF;
        };
    }

    private static List<String> summarizeEffectLines(SpellDefinition.EffectSpec eff, String effType, String trig) {
        List<String> list = new ArrayList<>();
        list.add("Trigger: " + trig + " -> " + eff.targetScope);
        switch (effType) {
            case "DAMAGE", "MARK" -> list.add(eff.diceCount + "d" + eff.diceSides
                    + (eff.flatBonus != 0 ? (eff.flatBonus > 0 ? "+" + eff.flatBonus : "" + eff.flatBonus) : "")
                    + " " + (eff.damageType != null ? eff.damageType : "FORCE"));
            case "HEAL", "TEMP_HP" -> list.add(eff.diceCount + "d" + eff.diceSides
                    + (eff.addSpellMod ? "+Mod" : "")
                    + (eff.flatBonus != 0 ? "+" + eff.flatBonus : ""));
            case "AC_BONUS" -> list.add("+" + eff.flatBonus + " AC (" + Math.max(1, eff.durationTicks / 20) + "s)");
            case "RESISTANCE", "VULNERABILITY", "IMMUNITY" ->
                    list.add((eff.damageType != null && !eff.damageType.isEmpty() ? eff.damageType : "ALL")
                            + " (" + Math.max(1, eff.durationTicks / 20) + "s)");
            case "ADVANTAGE" -> list.add(eff.advantageMode + (eff.consumeOnUse ? " [1x]" : ""));
            case "APPLY_EFFECT" -> list.add(shortId(eff.effectId) + " (" + Math.max(1, eff.durationTicks / 20) + "s)");
            case "REMOVE_EFFECT" -> list.add(eff.removeAllHarmful ? "Remove All Harmful" : shortId(eff.effectId));
            case "KNOCKBACK", "PULL" -> list.add(String.format(Locale.ROOT, "Force %.1f / Y %.1f", eff.strength, eff.verticalBoost));
            default -> list.add(effType);
        }
        return list;
    }

    private static String shortId(String rl) {
        if (rl == null || rl.isEmpty()) return "-";
        int colon = rl.indexOf(':');
        return colon >= 0 ? rl.substring(colon + 1) : rl;
    }
}
