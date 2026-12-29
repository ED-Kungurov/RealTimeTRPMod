package com.dndmod.dndmod.client.dice;

import com.dndmod.dndmod.weapon.DiceRollVisual;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Извлекает все кубы из записи комбат-лога (атаки/проверки d20, пары преимущества/помехи,
 * кубы урона вида [5, 3] (2d6), кости хитов короткого отдыха 2d10 [7, 4],
 * бонусные кубы Благословения, Вдохновения барда, Боевого вдохновения, Удачи Темнейшего,
 * Hunter's Mark / Colossus Slayer / Sneak Attack / Enlarge / Reduce / Strength Potion / броска ХП)
 * для отображения компактных покачивающихся 3D-кубов прямо внутри CombatLogScreen.
 */
public final class CombatLogDiceExtractor {

    private static final int MAX_DICE = 24;

    private static final Pattern ADV_PAIR = Pattern.compile("(\\d{1,2})\\s*,\\s*(\\d{1,2})\\s*->\\s*(?:Using|Выбрано)\\s*(\\d{1,2})");
    private static final Pattern MOB_ADV_PAIR = Pattern.compile("(\\d{1,2})\\s*\\((?:Преимущество|Помеха|Advantage|Disadvantage)\\s*:\\s*(\\d{1,2})\\s*,\\s*(\\d{1,2})\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LABELED_D20 = Pattern.compile("(?:Бросок атаки|Attack Roll|Spell Attack[^:]*|Спасбросок[^:]*|Save[^:]*|d20|Бросок|Roll)\\s*[:=]\\s*(\\d{1,2})(?!\\d)", Pattern.CASE_INSENSITIVE);

    // [5, 3] (2d6), [7] (1d8), [5, 3] (2d6, Дикий атакующий: ...)
    private static final Pattern BRACKET_THEN_FORMULA = Pattern.compile("\\[(\\d+(?:\\s*,\\s*\\d+)*)\\]\\s*\\(\\s*\\d*[dдк](4|6|8|10|12|20)\\b", Pattern.CASE_INSENSITIVE);
    // 2d10 [7, 4] (Короткий отдых: Кости хитов)
    private static final Pattern FORMULA_THEN_BRACKET = Pattern.compile("\\b\\d+[dдк](4|6|8|10|12|20)\\s*\\[(\\d+(?:\\s*,\\s*\\d+)*)\\]", Pattern.CASE_INSENSITIVE);

    private static final Pattern BLESS_BONUS = Pattern.compile("\\+\\s*([1-4])\\s*\\((?:Благословение|Bless)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern INSP_BONUS = Pattern.compile("\\+\\s*(\\d{1,2})\\s*\\((?:Вдохновение барда|Bardic Inspiration)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DARK_LUCK = Pattern.compile("\\+\\s*(\\d{1,2})\\s*\\((?:1d10|Удача Темнейшего[^)]*)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern INSP_DAMAGE = Pattern.compile("добавил\\s+(\\d{1,2})\\s*\\(1d(6|8|10|12)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SONG_OF_REST = Pattern.compile("(?:Песнь отдыха|Song of Rest)\\s*\\(1[dдк](6|8|10|12)\\)\\s*:\\s*\\+(\\d{1,2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern INLINE_EXTRA_DIE = Pattern.compile("[+\\-]\\s*(\\d{1,3})\\s*\\([^()]*?(\\d{1,2})[dдк](4|6|8|10|12)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_DIE = Pattern.compile("\\b(?:\\d*)?[dдк](4|6|8|10|12|20)\\s*=\\s*(\\d{1,2})(?!\\d)", Pattern.CASE_INSENSITIVE);

    private CombatLogDiceExtractor() {
    }

    public static List<DiceRollVisual.DieEntry> extract(String formattedEntry) {
        List<DiceRollVisual.DieEntry> result = new ArrayList<>(8);
        if (formattedEntry == null || formattedEntry.isEmpty()) {
            return result;
        }

        // 1. D20: преимущество/помеха (игрок или моб) либо одиночный бросок
        Matcher mAdv = ADV_PAIR.matcher(formattedEntry);
        if (mAdv.find()) {
            int r1 = parseSafe(mAdv.group(1), 1, 20);
            int r2 = parseSafe(mAdv.group(2), 1, 20);
            int chosen = parseSafe(mAdv.group(3), 1, 20);
            int other = (chosen == r1) ? r2 : r1;
            result.add(new DiceRollVisual.DieEntry(20, chosen, DiceRollVisual.ROLE_PRIMARY));
            result.add(new DiceRollVisual.DieEntry(20, other, DiceRollVisual.ROLE_DISCARDED));
        } else {
            Matcher mMobAdv = MOB_ADV_PAIR.matcher(formattedEntry);
            if (mMobAdv.find()) {
                int chosen = parseSafe(mMobAdv.group(1), 1, 20);
                int r1 = parseSafe(mMobAdv.group(2), 1, 20);
                int r2 = parseSafe(mMobAdv.group(3), 1, 20);
                int other = (chosen == r1) ? r2 : r1;
                result.add(new DiceRollVisual.DieEntry(20, chosen, DiceRollVisual.ROLE_PRIMARY));
                result.add(new DiceRollVisual.DieEntry(20, other, DiceRollVisual.ROLE_DISCARDED));
            } else {
                Matcher mD20 = LABELED_D20.matcher(formattedEntry);
                if (mD20.find()) {
                    int v = parseSafe(mD20.group(1), -1, -1);
                    if (v >= 1 && v <= 20) {
                        result.add(new DiceRollVisual.DieEntry(20, v, DiceRollVisual.ROLE_PRIMARY));
                    }
                }
            }
        }

        // 2. Все индивидуальные кубы урона вида [5, 3] (2d6)
        Matcher mBr = BRACKET_THEN_FORMULA.matcher(formattedEntry);
        while (mBr.find() && result.size() < MAX_DICE) {
            int sides = parseSafe(mBr.group(2), 4, 20);
            addBracketValues(result, mBr.group(1), sides, DiceRollVisual.ROLE_PRIMARY);
        }

        // 3. Кости хитов короткого отдыха: 2d10 [7, 4]
        Matcher mFb = FORMULA_THEN_BRACKET.matcher(formattedEntry);
        while (mFb.find() && result.size() < MAX_DICE) {
            int sides = parseSafe(mFb.group(1), 4, 20);
            addBracketValues(result, mFb.group(2), sides, DiceRollVisual.ROLE_PRIMARY);
        }

        // 4. Специальные бонусные кубы (Благословение, Вдохновение, Удача Темнейшего, Песнь отдыха)
        Matcher mBless = BLESS_BONUS.matcher(formattedEntry);
        if (mBless.find() && result.size() < MAX_DICE) {
            result.add(new DiceRollVisual.DieEntry(4, parseSafe(mBless.group(1), 1, 4), DiceRollVisual.ROLE_BONUS));
        }
        Matcher mInsp = INSP_BONUS.matcher(formattedEntry);
        if (mInsp.find() && result.size() < MAX_DICE) {
            int v = parseSafe(mInsp.group(1), 1, 12);
            int sides = v <= 6 ? 6 : (v <= 8 ? 8 : (v <= 10 ? 10 : 12));
            result.add(new DiceRollVisual.DieEntry(sides, v, DiceRollVisual.ROLE_BONUS));
        }
        Matcher mLuck = DARK_LUCK.matcher(formattedEntry);
        if (mLuck.find() && result.size() < MAX_DICE) {
            result.add(new DiceRollVisual.DieEntry(10, parseSafe(mLuck.group(1), 1, 10), DiceRollVisual.ROLE_BONUS));
        }
        Matcher mCombInsp = INSP_DAMAGE.matcher(formattedEntry);
        if (mCombInsp.find() && result.size() < MAX_DICE) {
            int sides = parseSafe(mCombInsp.group(2), 6, 12);
            int v = parseSafe(mCombInsp.group(1), 1, sides);
            result.add(new DiceRollVisual.DieEntry(sides, v, DiceRollVisual.ROLE_BONUS));
        }
        Matcher mSong = SONG_OF_REST.matcher(formattedEntry);
        if (mSong.find() && result.size() < MAX_DICE) {
            int sides = parseSafe(mSong.group(1), 6, 12);
            int v = parseSafe(mSong.group(2), 1, sides);
            result.add(new DiceRollVisual.DieEntry(sides, v, DiceRollVisual.ROLE_BONUS));
        }

        // 5. Доп. кубы урона из модификаторов: + 5 (Hunter's Mark: 1d6), + 4 (Colossus Slayer: 1d8), + 9 (Sneak Attack: 2d6) и т.д.
        Matcher mExtra = INLINE_EXTRA_DIE.matcher(formattedEntry);
        while (mExtra.find() && result.size() < MAX_DICE) {
            String fullMatch = mExtra.group(0);
            if (fullMatch.contains("Удача Темнейшего") || fullMatch.contains("1d10)")) {
                continue; // Уже добавлено выше
            }
            int sum = parseSafe(mExtra.group(1), 1, 200);
            int count = parseSafe(mExtra.group(2), 1, 8);
            int sides = parseSafe(mExtra.group(3), 4, 12);
            addPartitionedDice(result, sum, count, sides, DiceRollVisual.ROLE_BONUS);
        }

        // 6. Явные формулы d4..d20 = X (например, "бросок ХП d10 = 7" или "d20 = 14")
        Matcher mExp = EXPLICIT_DIE.matcher(formattedEntry);
        while (mExp.find() && result.size() < MAX_DICE) {
            int sides = parseSafe(mExp.group(1), 4, 20);
            int val = parseSafe(mExp.group(2), 1, sides);
            if (sides == 20 && !result.isEmpty() && result.get(0).sides() == 20 && result.get(0).value() == val) {
                continue;
            }
            int role = result.isEmpty() ? DiceRollVisual.ROLE_PRIMARY : DiceRollVisual.ROLE_BONUS;
            result.add(new DiceRollVisual.DieEntry(sides, val, role));
        }

        return result;
    }

    private static void addBracketValues(List<DiceRollVisual.DieEntry> out, String csv, int sides, int role) {
        String[] parts = csv.split(",");
        for (String part : parts) {
            if (out.size() >= MAX_DICE) return;
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            int v = parseSafe(trimmed, 1, sides);
            out.add(new DiceRollVisual.DieEntry(sides, v, role));
        }
    }

    private static void addPartitionedDice(List<DiceRollVisual.DieEntry> out, int sum, int count, int sides, int role) {
        int clampedCount = Math.max(1, Math.min(count, 8));
        if (clampedCount == 1) {
            out.add(new DiceRollVisual.DieEntry(sides, Math.max(1, Math.min(sides, sum)), role));
            return;
        }
        int remaining = Math.max(clampedCount, Math.min(clampedCount * sides, sum));
        for (int i = 0; i < clampedCount && out.size() < MAX_DICE; i++) {
            int leftAfter = clampedCount - 1 - i;
            int maxHere = Math.min(sides, remaining - leftAfter);
            int avg = Math.round(remaining / (float) (clampedCount - i));
            int val = Math.max(1, Math.min(maxHere, avg));
            out.add(new DiceRollVisual.DieEntry(sides, val, role));
            remaining -= val;
        }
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
