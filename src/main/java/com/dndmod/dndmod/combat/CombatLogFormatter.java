package com.dndmod.dndmod.combat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Единый нормализатор записей журнала боя (Single Source of Truth).
 * Приводит все разнородные сообщения (русские, английские, многострочные с отладочными заголовками,
 * "Spell [X]:", "Attack Roll:\n...", "Damage Type:\nSLASHING") к одному формату:
 *   [Категория] Заголовок
 *     • Деталь 1
 *     • Деталь 2
 */
public final class CombatLogFormatter {

    private static final Pattern SPELL_BRACKET_PREFIX = Pattern.compile("^Spell\\s*\\[([^\\]]+)]\\s*:\\s*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SPELL_PLAIN_PREFIX = Pattern.compile("^Spell\\s+([A-Za-z][A-Za-z\\s'\\-]*?)\\s*:\\s*(.*)$");
    private static final Pattern WHO_NUMBER_DECIMAL = Pattern.compile("(\\d+)\\.0(?!\\d)");
    private static final Pattern BULLET_PREFIX = Pattern.compile("^[•\\-*]\\s+");

    private static final Map<String, String> SPELL_NAME_RU = new LinkedHashMap<>();
    static {
        SPELL_NAME_RU.put("beacon of hope", "Маяк надежды");
        SPELL_NAME_RU.put("bless", "Благословение");
        SPELL_NAME_RU.put("burning hands", "Огненные ладони");
        SPELL_NAME_RU.put("cone of cold", "Конус холода");
        SPELL_NAME_RU.put("crown of madness", "Корона безумия");
        SPELL_NAME_RU.put("crusader's mantle", "Мантия крестоносца");
        SPELL_NAME_RU.put("cure wounds", "Лечение ран");
        SPELL_NAME_RU.put("death ward", "Защита от смерти");
        SPELL_NAME_RU.put("enlarge", "Увеличение");
        SPELL_NAME_RU.put("false life", "Псевдожизнь");
        SPELL_NAME_RU.put("far step", "Далёкий шаг");
        SPELL_NAME_RU.put("feather fall", "Пёрышко");
        SPELL_NAME_RU.put("fire shield", "Огненный щит");
        SPELL_NAME_RU.put("fireball", "Огненный шар");
        SPELL_NAME_RU.put("freedom of movement", "Свобода перемещения");
        SPELL_NAME_RU.put("gaseous form", "Газообразная форма");
        SPELL_NAME_RU.put("greater invisibility", "Высшая невидимость");
        SPELL_NAME_RU.put("hail of thorns", "Град шипов");
        SPELL_NAME_RU.put("healing word", "Целебное слово");
        SPELL_NAME_RU.put("heat metal", "Раскалённый металл");
        SPELL_NAME_RU.put("ice shield", "Ледяной щит");
        SPELL_NAME_RU.put("ice storm", "Град");
        SPELL_NAME_RU.put("invisibility", "Невидимость");
        SPELL_NAME_RU.put("jump", "Прыжок");
        SPELL_NAME_RU.put("lightning arrow", "Молниевая стрела");
        SPELL_NAME_RU.put("lightning bolt", "Молния");
        SPELL_NAME_RU.put("longstrider", "Скороход");
        SPELL_NAME_RU.put("mass cure wounds", "Массовое лечение ран");
        SPELL_NAME_RU.put("misty step", "Туманный шаг");
        SPELL_NAME_RU.put("moonbeam", "Лунный луч");
        SPELL_NAME_RU.put("poison spray", "Брызги яда");
        SPELL_NAME_RU.put("radiance of the dawn", "Сияние рассвета");
        SPELL_NAME_RU.put("reduce", "Уменьшение");
        SPELL_NAME_RU.put("sacred flame", "Священное пламя");
        SPELL_NAME_RU.put("shatter", "Дребезги");
        SPELL_NAME_RU.put("shield", "Щит");
        SPELL_NAME_RU.put("spider climb", "Паучьи лапы");
        SPELL_NAME_RU.put("spirit guardians", "Духовные стражи");
        SPELL_NAME_RU.put("stoneskin", "Каменная кожа");
        SPELL_NAME_RU.put("thunderous smite", "Громовая кара");
        SPELL_NAME_RU.put("thunderwave", "Волна грома");
        SPELL_NAME_RU.put("vicious mockery", "Злая насмешка");
        SPELL_NAME_RU.put("water breathing", "Подводное дыхание");
        SPELL_NAME_RU.put("water walk", "Хождение по воде");
    }

    private CombatLogFormatter() {
    }

    public static String format(String raw) {
        if (raw == null) {
            return "";
        }
        String normalizedNewlines = raw.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalizedNewlines.isEmpty()) {
            return "";
        }

        // БАГФИКС: Записи журнала боя имели десятки несовместимых форматов (смесь русского и английского,
        // отладочные строки Weapon Traits/Race Size, пустые строки и оторванные заголовки "Damage Roll:\n...").
        // ПРИЧИНА: Более 400 вызовов CombatLogManager.logAndSync собирали строки вручную в каждом файле.
        // РЕШЕНИЕ: Единый конвейер нормализации прямо внутри CombatLogManager.logAndSync.
        String[] rawLines = normalizedNewlines.split("\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (isLegacyDebugLine(trimmed)) continue;
            lines.add(trimmed);
        }
        if (lines.isEmpty()) {
            return "";
        }

        // Склеиваем строки-заголовки, заканчивающиеся на двоеточие, со следующей строкой.
        List<String> merged = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            String cur = lines.get(i);
            if (cur.endsWith(":") && i + 1 < lines.size()) {
                merged.add(cur + " " + lines.get(i + 1));
                i++;
            } else {
                merged.add(cur);
            }
        }

        // Пересобираем старый шаблон атаки игрока:
        //   Attack Roll: ...
        //   Player attacked <target>
        //   + ... vs AC ...
        //   Hit!/Miss!/Critical Hit!
        merged = reassemblePlayerAttackBlock(merged);

        // Определяем категорию до/после нормализации префиксов.
        String forcedCategory = null;
        String first = merged.get(0);
        Matcher mBracket = SPELL_BRACKET_PREFIX.matcher(first);
        if (mBracket.matches()) {
            String ruName = translateSpellName(mBracket.group(1));
            merged.set(0, ruName + ": " + mBracket.group(2).trim());
            forcedCategory = "Заклинание";
        } else {
            Matcher mPlain = SPELL_PLAIN_PREFIX.matcher(first);
            if (mPlain.matches()) {
                String ruName = translateSpellName(mPlain.group(1));
                merged.set(0, ruName + ": " + mPlain.group(2).trim());
                forcedCategory = "Заклинание";
            }
        }

        // Переводим англоязычные метки, модификаторы, исходы и перечисления типов урона.
        List<String> translated = new ArrayList<>(merged.size());
        for (String line : merged) {
            translated.add(translateTokens(line));
        }

        // Склеиваем смежные "Бросок урона: ..." + "Тип урона: <type>" в одну компактную строку.
        List<String> compacted = new ArrayList<>(translated.size());
        for (int i = 0; i < translated.size(); i++) {
            String cur = translated.get(i);
            if (cur.startsWith("Бросок урона:") && i + 1 < translated.size() && translated.get(i + 1).startsWith("Тип урона:")) {
                String typePart = translated.get(i + 1).substring("Тип урона:".length()).trim();
                if (!typePart.isEmpty() && !cur.toLowerCase(Locale.ROOT).contains(typePart.toLowerCase(Locale.ROOT))) {
                    cur = cur + " (" + typePart + ")";
                }
                compacted.add(cur);
                i++;
            } else {
                compacted.add(cur);
            }
        }

        String header = compacted.get(0);
        if (!header.startsWith("[")) {
            String category = forcedCategory != null ? forcedCategory : detectCategory(header, compacted);
            header = "[" + category + "] " + header;
        }

        StringBuilder out = new StringBuilder(header);
        for (int i = 1; i < compacted.size(); i++) {
            String detail = BULLET_PREFIX.matcher(compacted.get(i)).replaceFirst("").trim();
            if (!detail.isEmpty()) {
                out.append("\n  • ").append(detail);
            }
        }
        return out.toString();
    }

    private static boolean isLegacyDebugLine(String line) {
        return line.startsWith("Weapon Traits:")
                || line.startsWith("Race Size:")
                || line.startsWith("Heavy Penalty Applied:");
    }

    private static List<String> reassemblePlayerAttackBlock(List<String> lines) {
        if (lines.size() < 2) {
            return lines;
        }
        String first = lines.get(0);
        String second = lines.get(1);
        if (!first.startsWith("Attack Roll:") || (!second.startsWith("Player attacked ") && !second.contains(" attacked "))) {
            return lines;
        }

        String rollPart = first.substring("Attack Roll:".length()).trim();
        String targetHeader = second.startsWith("Player attacked ")
                ? "Атака по " + second.substring("Player attacked ".length()).trim()
                : second;

        List<String> result = new ArrayList<>();
        result.add(targetHeader); // индекс 0 — позже может дополниться исходом

        int idx = 2;
        String attackLine = "Бросок атаки: " + rollPart;
        if (idx < lines.size()) {
            String maybeMods = lines.get(idx);
            if (maybeMods.startsWith("+") || maybeMods.startsWith("-") || maybeMods.startsWith("=") || maybeMods.contains("vs AC")) {
                attackLine = attackLine + " " + maybeMods;
                idx++;
            }
        }
        result.add(attackLine);

        if (idx < lines.size()) {
            String maybeOutcome = lines.get(idx);
            if (isOutcomeLine(maybeOutcome)) {
                result.set(0, targetHeader + " — " + translateOutcome(maybeOutcome));
                idx++;
            }
        }

        for (int i = idx; i < lines.size(); i++) {
            result.add(lines.get(i));
        }
        return result;
    }

    private static boolean isOutcomeLine(String line) {
        return line.equals("Hit!")
                || line.equals("Miss!")
                || line.equals("Critical Hit!")
                || line.equals("Critical Miss!")
                || line.startsWith("Hit! (")
                || line.startsWith("Промах!");
    }

    private static String translateOutcome(String line) {
        return line
                .replace("Critical Hit!", "Критический удар!")
                .replace("Critical Miss!", "Критический промах!")
                .replace("Hit!", "Попадание!")
                .replace("Miss!", "Промах!");
    }

    private static String translateSpellName(String rawName) {
        String key = rawName.trim().toLowerCase(Locale.ROOT);
        return SPELL_NAME_RU.getOrDefault(key, rawName.trim());
    }

    private static String translateTokens(String s) {
        String out = s;

        // Заголовки
        out = out.replace("was hit by Ender Dragon Breath", "попадает под Дыхание Эндер-дракона");
        out = out.replace("was hit by Wither Skull Explosion", "попадает под взрыв Черепа Иссушителя");
        out = out.replace("was hit by Wither Spawn Explosion", "попадает под взрыв призыва Иссушителя");
        out = out.replace("hit End Crystal with projectile", "попадает снарядом по Кристаллу Края");
        out = out.replace("hit End Crystal", "бьёт по Кристаллу Края");
        if (out.startsWith("Player attacked ")) {
            out = "Атака по " + out.substring("Player attacked ".length());
        }

        // Исходы
        out = out.replace("Success (Halved) [Critical Success]", "Успех (половинный урон, крит. успех)");
        out = out.replace("Failed (Full) [Critical Failure]", "Провал (полный урон, крит. провал)");
        out = out.replace("Success (Halved)", "Успех (половинный урон)");
        out = out.replace("Failed (Full)", "Провал (полный урон)");
        out = out.replace("Critical Hit!", "Критический удар!");
        out = out.replace("Critical Miss!", "Критический промах!");
        out = out.replace("Hit!", "Попадание!");
        out = out.replace("Miss!", "Промах!");

        // Отношения к урону
        out = out.replace("Resistance and Vulnerability Cancelled", "Сопротивление и уязвимость взаимно погашены");
        out = out.replace("Resistance Applied", "Применено сопротивление (×0.5)");
        out = out.replace("Vulnerability Applied", "Применена уязвимость (×2)");
        if (out.equals("Immune")) {
            out = "Иммунитет (×0)";
        }

        // Спасброски
        out = out.replace("Dexterity Saving Throw", "Спасбросок Ловкости");
        out = out.replace("Wisdom Saving Throw", "Спасбросок Мудрости");
        out = out.replace("Constitution Saving Throw", "Спасбросок Телосложения");
        out = out.replace("Strength Saving Throw", "Спасбросок Силы");
        out = out.replace("Intelligence Saving Throw", "Спасбросок Интеллекта");
        out = out.replace("Charisma Saving Throw", "Спасбросок Харизмы");
        out = out.replace("Saving Throw", "Спасбросок");
        out = out.replace("Dex Save:", "Спасбросок ЛОВ:");
        out = out.replace("Wis Save:", "Спасбросок МУД:");
        out = out.replace("Con Save:", "Спасбросок ТЕЛ:");
        out = out.replace("Str Save:", "Спасбросок СИЛ:");

        // Метки
        out = out.replace("Attack Roll:", "Бросок атаки:");
        out = out.replace("Damage Roll:", "Бросок урона:");
        out = out.replace("Final Damage:", "Итоговый урон:");
        out = out.replace("Applied Damage:", "Нанесённый урон:");
        out = out.replace("Damage Type:", "Тип урона:");
        out = out.replace("Bow Tension:", "Натяжение лука:");
        out = out.replace("Halved by Save:", "Половина после спасброска:");
        out = out.replace("Result:", "Итог:");
        out = out.replace("Crystal HP:", "ХП кристалла:");
        if (out.startsWith("Damage:")) {
            out = "Урон:" + out.substring("Damage:".length());
        }

        // Сравнения и стрелки
        out = out.replace("vs AC ", "против КД ");
        out = out.replace("vs DC ", "против СЛ ");
        out = out.replace(" vs ", " против ");
        out = out.replace(" -> ", " → ");
        out = out.replace("->", "→");

        // Модификаторы
        out = out.replace("(Str)", "(СИЛ)");
        out = out.replace("(Dex)", "(ЛОВ)");
        out = out.replace("(Con)", "(ТЕЛ)");
        out = out.replace("(Int)", "(ИНТ)");
        out = out.replace("(Wis)", "(МУД)");
        out = out.replace("(Cha)", "(ХАР)");
        out = out.replace("(Prof)", "(Маст.)");
        out = out.replace("(Mod)", "(Мод.)");
        out = out.replace("(Weapon Mod)", "(Оружие)");
        out = out.replace("(Weakness)", "(Слабость)");
        out = out.replace("(Duelist)", "(Дуэлянт)");
        out = out.replace("(Archery)", "(Стрельба)");
        out = out.replace("(Density)", "(Плотность)");
        out = out.replace("(Piercing)", "(Пронзание)");
        out = out.replace("(GWF)", "(Двуручное)");
        out = out.replace("(Savage Attack)", "(Свирепая атака)");
        out = out.replace("(Brutal Critical)", "(Жестокий крит)");
        out = out.replace("(Strength Potion:", "(Зелье силы:");
        out = out.replace("(Hunter's Mark:", "(Метка охотника:");
        out = out.replace("(Colossus Slayer:", "(Убийца колоссов:");
        out = out.replace("(Sneak Attack:", "(Скрытая атака:");
        out = out.replace("(Enlarge:", "(Увеличение:");
        out = out.replace("(Reduce:", "(Уменьшение:");
        out = out.replace("(Heal Potion)", "(Зелье лечения)");

        // Названия типов урона из enum DamageType
        out = out.replaceAll("\\bBLUDGEONING\\b", "дробящий");
        out = out.replaceAll("\\bSLASHING\\b", "режущий");
        out = out.replaceAll("\\bPIERCING\\b", "колющий");
        out = out.replaceAll("\\bFIRE\\b", "огонь");
        out = out.replaceAll("\\bPOISON\\b", "яд");
        out = out.replaceAll("\\bLIGHTNING\\b", "электричество");
        out = out.replaceAll("\\bCOLD\\b", "холод");
        out = out.replaceAll("\\bNECROTIC\\b", "некротический");
        out = out.replaceAll("\\bFORCE\\b", "силовой");
        out = out.replaceAll("\\bRADIANT\\b", "излучение");
        out = out.replaceAll("\\bPSYCHIC\\b", "психический");
        out = out.replaceAll("\\bTHUNDER\\b", "звук");
        out = out.replaceAll("\\bACID\\b", "кислота");

        // Убираем лишний ".0" у целых чисел (например, "25.0" -> "25")
        out = WHO_NUMBER_DECIMAL.matcher(out).replaceAll("$1");
        return out;
    }

    private static String detectCategory(String header, List<String> allLines) {
        String h = header.toLowerCase(Locale.ROOT);
        if (h.contains("дик") && h.contains("маг") || h.contains("волна дикой магии")) {
            return "Дикая магия";
        }
        if (h.contains("парирован") || h.contains("ответный удар") || h.contains("провоцирующ")
                || h.contains("обезоруживающ") || h.contains("толкающ") || h.contains("атака с выпадом")
                || h.contains("атака с финтом") || h.contains("отвлекающ") || h.contains("сметающ")
                || h.contains("боевой приём") || h.contains("боевой прием") || h.contains("кость превосходства")) {
            return "Приём";
        }
        if (h.contains("божественный канал") || h.contains("разрушительный гнев") || h.contains("эксперт прорицания")
                || h.contains("естественное восстановление") || h.contains("знамение")
                || h.contains("создание ячеек") || h.contains("энтропическ") || h.contains("мистический удар")
                || h.contains("благословение обманщика") || h.contains("воззвание")) {
            return "Умение";
        }
        if (h.contains("ритуал") || h.contains("концентрац") || h.contains("заклинан") || h.contains("снаряд волшебных стрел")) {
            return "Заклинание";
        }
        if (h.startsWith("атака ") || h.contains("попадает под") || h.contains("попадает снарядом")
                || h.contains("бьёт по кристаллу") || h.contains("бросок атаки") || h.contains("попадание!")
                || h.contains("промах!") || h.contains("критический удар!")) {
            return "Атака";
        }
        if (h.startsWith("спасбросок") || h.contains("спасбросок ")) {
            return "Спасбросок";
        }
        if (h.startsWith("проверка ") || h.contains("скрытност") || h.contains("замечает") || h.contains("теряет из виду")) {
            return "Проверка";
        }
        if (allLines.size() > 1 && allLines.get(1).startsWith("Бросок атаки:")) {
            return "Атака";
        }
        return "Бой";
    }
}
