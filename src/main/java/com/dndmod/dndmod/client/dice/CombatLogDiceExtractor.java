package com.dndmod.dndmod.client.dice;

import com.dndmod.dndmod.weapon.DiceRollVisual;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Извлекает до 5 кубов (основной d20, отброшенный d20 при преимуществе/помехе,
 * бонусные d4/d6/d8/d10/d12 и броски ХП/урона) из строки комбат-лога для отображения
 * спокойных покачивающихся 3D-кубов прямо внутри CombatLogScreen.
 */
public final class CombatLogDiceExtractor {

    private static final Pattern ADV_PAIR = Pattern.compile("(\\d{1,2})\\s*,\\s*(\\d{1,2})\\s*->\\s*(?:Using|Выбрано)\\s*(\\d{1,2})");
    private static final Pattern LABELED_D20 = Pattern.compile("(?:Бросок атаки|Attack Roll|Spell Attack[^:]*|d20|Бросок|Roll)\\s*[:=]\\s*(\\d{1,2})(?!\\d)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BLESS_BONUS = Pattern.compile("\\+\\s*([1-4])\\s*\\((?:Благословение|Bless)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern INSP_BONUS = Pattern.compile("\\+\\s*(\\d{1,2})\\s*\\((?:Вдохновение барда|Bardic Inspiration)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DARK_LUCK = Pattern.compile("\\+\\s*(\\d{1,2})\\s*\\((?:1d10|Удача Темнейшего[^)]*)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_DIE = Pattern.compile("\\b(?:\\d*)?[dдк](4|6|8|10|12|20)\\s*=\\s*(\\d{1,2})(?!\\d)", Pattern.CASE_INSENSITIVE);
    private static final Pattern INSP_DAMAGE = Pattern.compile("добавил\\s+(\\d{1,2})\\s*\\(1d(6|8|10|12)\\)", Pattern.CASE_INSENSITIVE);

    private CombatLogDiceExtractor() {
    }

    public static List<DiceRollVisual.DieEntry> extract(String formattedEntry) {
        List<DiceRollVisual.DieEntry> result = new ArrayList<>(5);
        if (formattedEntry == null || formattedEntry.isEmpty()) {
            return result;
        }

        // 1. Пара преимущества/помехи
        Matcher mAdv = ADV_PAIR.matcher(formattedEntry);
        if (mAdv.find()) {
            int r1 = parseSafe(mAdv.group(1), 1, 20);
            int r2 = parseSafe(mAdv.group(2), 1, 20);
            int chosen = parseSafe(mAdv.group(3), 1, 20);
            int other = (chosen == r1) ? r2 : r1;
            result.add(new DiceRollVisual.DieEntry(20, chosen, DiceRollVisual.ROLE_PRIMARY));
            result.add(new DiceRollVisual.DieEntry(20, other, DiceRollVisual.ROLE_DISCARDED));
        } else {
            // 2. Одиночный d20 бросок
            Matcher mD20 = LABELED_D20.matcher(formattedEntry);
            if (mD20.find()) {
                int v = parseSafe(mD20.group(1), -1, -1);
                if (v >= 1 && v <= 20) {
                    result.add(new DiceRollVisual.DieEntry(20, v, DiceRollVisual.ROLE_PRIMARY));
                }
            }
        }

        // 3. Явные формулы d4..d20 = X (например, "бросок ХП d10 = 7" или "d20 = 14")
        Matcher mExp = EXPLICIT_DIE.matcher(formattedEntry);
        while (mExp.find() && result.size() < 5) {
            int sides = parseSafe(mExp.group(1), 6, 20);
            int val = parseSafe(mExp.group(2), 1, sides);
            if (sides == 20 && !result.isEmpty() && result.get(0).sides() == 20 && result.get(0).value() == val) {
                continue;
            }
            int role = result.isEmpty() ? DiceRollVisual.ROLE_PRIMARY : DiceRollVisual.ROLE_BONUS;
            result.add(new DiceRollVisual.DieEntry(sides, val, role));
        }

        // 4. Бонусные кубы: Благословение, Вдохновение барда, Удача Темнейшего, Боевое вдохновение
        Matcher mBless = BLESS_BONUS.matcher(formattedEntry);
        if (mBless.find() && result.size() < 5) {
            int v = parseSafe(mBless.group(1), 1, 4);
            result.add(new DiceRollVisual.DieEntry(4, v, DiceRollVisual.ROLE_BONUS));
        }
        Matcher mInsp = INSP_BONUS.matcher(formattedEntry);
        if (mInsp.find() && result.size() < 5) {
            int v = parseSafe(mInsp.group(1), 1, 12);
            int sides = v <= 6 ? 6 : (v <= 8 ? 8 : (v <= 10 ? 10 : 12));
            result.add(new DiceRollVisual.DieEntry(sides, v, DiceRollVisual.ROLE_BONUS));
        }
        Matcher mLuck = DARK_LUCK.matcher(formattedEntry);
        if (mLuck.find() && result.size() < 5) {
            int v = parseSafe(mLuck.group(1), 1, 10);
            result.add(new DiceRollVisual.DieEntry(10, v, DiceRollVisual.ROLE_BONUS));
        }
        Matcher mCombInsp = INSP_DAMAGE.matcher(formattedEntry);
        if (mCombInsp.find() && result.size() < 5) {
            int v = parseSafe(mCombInsp.group(1), 1, 12);
            int sides = parseSafe(mCombInsp.group(2), 6, 12);
            result.add(new DiceRollVisual.DieEntry(sides, Math.min(v, sides), DiceRollVisual.ROLE_BONUS));
        }

        return result;
    }

    private static int parseSafe(String s, int min, int max) {
        try {
            int v = Integer.parseInt(s);
            if (min == -1 && max == -1) return v;
            return Math.max(min, Math.min(max, v));
        } catch (NumberFormatException e) {
            return Math.max(1, min);
        }
    }
}
