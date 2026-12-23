package com.dndmod.dndmod.spell.custom.script;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.dndmod.dndmod.spell.SpellRegistry;

import java.util.Locale;
import java.util.Map;

/**
 * Безопасный рекурсивный вычислитель математических выражений для скриптов способностей.
 * Не использует ScriptEngine или reflection; поддерживает переменные уровня, апкаста,
 * модификаторов характеристик, бонуса мастерства, кости класса и пользовательских переменных.
 */
public final class ScriptFormulaEvaluator {

    private static final int MAX_DEPTH = 32;

    private ScriptFormulaEvaluator() {}

    public static double eval(String expr, CharacterData data, AbilityType castingStat,
                              int castLevel, int baseLevel, Map<String, Double> vars, double fallback) {
        if (expr == null) return fallback;
        String trimmed = expr.trim().replace(',', '.');
        if (trimmed.isEmpty()) return fallback;
        // Быстрый путь для простых числовых литералов
        try {
            double v = Double.parseDouble(trimmed);
            return Double.isFinite(v) ? v : fallback;
        } catch (NumberFormatException ignored) {
        }
        try {
            Parser p = new Parser(trimmed, data, castingStat, castLevel, baseLevel, vars);
            double res = p.parseExpression();
            p.skipWs();
            if (!p.isEnd()) return fallback;
            return Double.isFinite(res) ? res : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    public static int evalInt(String expr, CharacterData data, AbilityType castingStat,
                              int castLevel, int baseLevel, Map<String, Double> vars, int fallback) {
        double d = eval(expr, data, castingStat, castLevel, baseLevel, vars, fallback);
        return Double.isFinite(d) ? (int) Math.round(d) : fallback;
    }

    /**
     * Упрощённое вычисление числа целей на стороне клиента/таргетинга, где нет полного CharacterData.
     */
    public static int evalStaticTargets(String expr, int characterLevel, int castLevel, int baseLevel, int fallback) {
        if (expr == null) return fallback;
        String trimmed = expr.trim().replace(',', '.');
        if (trimmed.isEmpty()) return fallback;
        try {
            double v = Double.parseDouble(trimmed);
            return Double.isFinite(v) ? (int) Math.round(v) : fallback;
        } catch (NumberFormatException ignored) {
        }
        try {
            int charLvl = Math.max(1, characterLevel);
            int slotLvl = Math.max(0, castLevel);
            int bLvl = Math.max(0, baseLevel);
            Map<String, Double> env = Map.of(
                    "characterlevel", (double) charLvl,
                    "charlevel", (double) charLvl,
                    "level", (double) charLvl,
                    "castlevel", (double) slotLvl,
                    "slotlevel", (double) slotLvl,
                    "baselevel", (double) bLvl,
                    "slotdiff", (double) Math.max(0, slotLvl - bLvl),
                    "upcast", (double) Math.max(0, slotLvl - bLvl),
                    "profbonus", (double) (2 + (charLvl - 1) / 4),
                    "prof", (double) (2 + (charLvl - 1) / 4)
            );
            Parser p = new Parser(trimmed, null, null, slotLvl, bLvl, env);
            double res = p.parseExpression();
            p.skipWs();
            if (!p.isEnd()) return fallback;
            return Double.isFinite(res) ? (int) Math.round(res) : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    public static boolean referencesScaling(String expr) {
        if (expr == null || expr.isBlank()) return false;
        String low = expr.toLowerCase(Locale.ROOT);
        return low.contains("slotdiff") || low.contains("upcast")
                || low.contains("castlevel") || low.contains("slotlevel")
                || low.contains("characterlevel") || low.contains("charlevel");
    }

    public static int resolveClassDie(CharacterData data) {
        if (data == null) return 6;
        int lvl = Math.max(1, data.getLevel());
        CharacterClass cls = data.getCharacterClass();
        if (cls == CharacterClass.BARD) {
            return lvl >= 10 ? 10 : (lvl >= 5 ? 8 : 6);
        }
        if ((cls == CharacterClass.WARRIOR && SubclassIdentifiers.BATTLE_MASTER.equals(data.getCharacterSubclass()))
                || data.hasFeat("martial_adept")) {
            return lvl >= 10 ? 10 : 8;
        }
        return lvl >= 9 ? 10 : (lvl >= 5 ? 8 : 6);
    }

    public static AbilityType parseAbilityShort(String raw) {
        if (raw == null) return null;
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "STR", "STRENGTH" -> AbilityType.STRENGTH;
            case "DEX", "DEXTERITY" -> AbilityType.DEXTERITY;
            case "CON", "CONSTITUTION" -> AbilityType.CONSTITUTION;
            case "INT", "INTELLIGENCE" -> AbilityType.INTELLIGENCE;
            case "WIS", "WISDOM" -> AbilityType.WISDOM;
            case "CHA", "CHARISMA" -> AbilityType.CHARISMA;
            default -> null;
        };
    }

    private static final class Parser {
        private final String s;
        private final CharacterData data;
        private final AbilityType castingStat;
        private final int castLevel;
        private final int baseLevel;
        private final Map<String, Double> vars;
        private int pos = 0;
        private int depth = 0;

        Parser(String s, CharacterData data, AbilityType castingStat,
               int castLevel, int baseLevel, Map<String, Double> vars) {
            this.s = s;
            this.data = data;
            this.castingStat = castingStat;
            this.castLevel = castLevel;
            this.baseLevel = baseLevel;
            this.vars = vars;
        }

        boolean isEnd() {
            return pos >= s.length();
        }

        void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        double parseExpression() {
            if (++depth > MAX_DEPTH) throw new IllegalStateException("max depth");
            try {
                double left = parseTerm();
                while (true) {
                    skipWs();
                    if (isEnd()) break;
                    char c = s.charAt(pos);
                    if (c == '+') {
                        pos++;
                        left += parseTerm();
                    } else if (c == '-') {
                        pos++;
                        left -= parseTerm();
                    } else {
                        break;
                    }
                }
                return left;
            } finally {
                depth--;
            }
        }

        private double parseTerm() {
            double left = parseUnary();
            while (true) {
                skipWs();
                if (isEnd()) break;
                char c = s.charAt(pos);
                if (c == '*') {
                    pos++;
                    left *= parseUnary();
                } else if (c == '/') {
                    pos++;
                    double rhs = parseUnary();
                    left = Math.abs(rhs) < 1e-9 ? 0.0 : left / rhs;
                } else if (c == '%') {
                    pos++;
                    double rhs = parseUnary();
                    left = Math.abs(rhs) < 1e-9 ? 0.0 : left % rhs;
                } else {
                    break;
                }
            }
            return left;
        }

        private double parseUnary() {
            skipWs();
            if (!isEnd()) {
                char c = s.charAt(pos);
                if (c == '+') {
                    pos++;
                    return parseUnary();
                }
                if (c == '-') {
                    pos++;
                    return -parseUnary();
                }
            }
            return parsePrimary();
        }

        private double parsePrimary() {
            skipWs();
            if (isEnd()) throw new IllegalStateException("unexpected end");
            char c = s.charAt(pos);
            if (c == '(') {
                pos++;
                double val = parseExpression();
                skipWs();
                if (!isEnd() && s.charAt(pos) == ')') {
                    pos++;
                }
                return val;
            }
            if (Character.isDigit(c) || c == '.') {
                int start = pos;
                while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) {
                    pos++;
                }
                return Double.parseDouble(s.substring(start, pos));
            }
            if (Character.isLetter(c) || c == '_') {
                String ident = readIdent();
                skipWs();
                if (!isEnd() && s.charAt(pos) == '(') {
                    return parseCall(ident);
                }
                return resolveVariable(ident);
            }
            throw new IllegalStateException("unexpected char: " + c);
        }

        private String readIdent() {
            int start = pos;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (Character.isLetterOrDigit(c) || c == '_') pos++;
                else break;
            }
            return s.substring(start, pos);
        }

        private double parseCall(String name) {
            pos++; // skip '('
            String fn = name.toLowerCase(Locale.ROOT);
            if ("abilitymod".equals(fn)) {
                skipWs();
                String statRaw = readIdent();
                skipWs();
                if (!isEnd() && s.charAt(pos) == ')') pos++;
                AbilityType at = parseAbilityShort(statRaw);
                return (data != null && at != null) ? data.getAbilityModifier(at) : 0.0;
            }
            if ("var".equals(fn)) {
                skipWs();
                String varName = readIdent();
                skipWs();
                if (!isEnd() && s.charAt(pos) == ')') pos++;
                return lookupCustomVar(varName);
            }
            double a = parseExpression();
            skipWs();
            if (!isEnd() && s.charAt(pos) == ')') {
                pos++;
                return switch (fn) {
                    case "floor" -> Math.floor(a);
                    case "ceil" -> Math.ceil(a);
                    case "round" -> Math.round(a);
                    case "abs" -> Math.abs(a);
                    default -> a;
                };
            }
            double b = 0.0;
            if (!isEnd() && s.charAt(pos) == ',') {
                pos++;
                b = parseExpression();
                skipWs();
            }
            if (!isEnd() && s.charAt(pos) == ')') {
                pos++;
                return switch (fn) {
                    case "max" -> Math.max(a, b);
                    case "min" -> Math.min(a, b);
                    default -> a;
                };
            }
            double c = 0.0;
            if (!isEnd() && s.charAt(pos) == ',') {
                pos++;
                c = parseExpression();
                skipWs();
            }
            if (!isEnd() && s.charAt(pos) == ')') {
                pos++;
            }
            if ("clamp".equals(fn)) {
                return Math.max(b, Math.min(c, a));
            }
            return a;
        }

        private double lookupCustomVar(String name) {
            if (vars == null || name == null) return 0.0;
            Double direct = vars.get(name);
            if (direct != null) return direct;
            String low = name.toLowerCase(Locale.ROOT);
            for (Map.Entry<String, Double> e : vars.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase(low) && e.getValue() != null) {
                    return e.getValue();
                }
            }
            return 0.0;
        }

        private double resolveVariable(String ident) {
            String low = ident.toLowerCase(Locale.ROOT);
            if (vars != null && vars.containsKey(ident)) {
                return vars.get(ident);
            }
            return switch (low) {
                case "characterlevel", "charlevel", "level" -> data != null ? data.getLevel() : lookupCustomVar(low);
                case "castlevel", "slotlevel" -> castLevel;
                case "baselevel" -> baseLevel;
                case "slotdiff", "upcast" -> Math.max(0, castLevel - baseLevel);
                case "profbonus", "prof" -> data != null ? data.getProficiencyBonus() : lookupCustomVar(low);
                case "classdie" -> resolveClassDie(data);
                case "spellmod" -> {
                    if (data == null) yield 0.0;
                    AbilityType stat = castingStat != null
                            ? castingStat
                            : SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
                    yield data.getAbilityModifier(stat);
                }
                case "strmod" -> data != null ? data.getAbilityModifier(AbilityType.STRENGTH) : 0.0;
                case "dexmod" -> data != null ? data.getAbilityModifier(AbilityType.DEXTERITY) : 0.0;
                case "conmod" -> data != null ? data.getAbilityModifier(AbilityType.CONSTITUTION) : 0.0;
                case "intmod" -> data != null ? data.getAbilityModifier(AbilityType.INTELLIGENCE) : 0.0;
                case "wismod" -> data != null ? data.getAbilityModifier(AbilityType.WISDOM) : 0.0;
                case "chamod" -> data != null ? data.getAbilityModifier(AbilityType.CHARISMA) : 0.0;
                case "str" -> data != null ? data.getAbilityScore(AbilityType.STRENGTH) : 10.0;
                case "dex" -> data != null ? data.getAbilityScore(AbilityType.DEXTERITY) : 10.0;
                case "con" -> data != null ? data.getAbilityScore(AbilityType.CONSTITUTION) : 10.0;
                case "int" -> data != null ? data.getAbilityScore(AbilityType.INTELLIGENCE) : 10.0;
                case "wis" -> data != null ? data.getAbilityScore(AbilityType.WISDOM) : 10.0;
                case "cha" -> data != null ? data.getAbilityScore(AbilityType.CHARISMA) : 10.0;
                default -> lookupCustomVar(ident);
            };
        }
    }
}
