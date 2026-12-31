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
    private static final Map<String, String> SPELL_NAME_EN = new LinkedHashMap<>();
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

        for (Map.Entry<String, String> e : SPELL_NAME_RU.entrySet()) {
            SPELL_NAME_EN.put(e.getValue().toLowerCase(Locale.ROOT), toTitleCase(e.getKey()));
        }
    }

    private CombatLogFormatter() {
    }

    /**
     * Серверная санитизация записи без привязки к языку игрока:
     * нормализует переносы строк и убирает пустые/устаревшие отладочные строки.
     */
    public static String sanitizeRaw(String raw) {
        if (raw == null) {
            return "";
        }
        String normalizedNewlines = raw.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalizedNewlines.isEmpty()) {
            return "";
        }
        String[] rawLines = normalizedNewlines.split("\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (isLegacyDebugLine(trimmed)) continue;
            lines.add(trimmed);
        }
        return String.join("\n", lines);
    }

    public static String format(String raw) {
        return format(raw, com.dndmod.dndmod.util.ClientBridge.isRussianLocale());
    }

    // БАГФИКС: Комбат-лог принудительно форматировался на русский язык на сервере и не поддерживал английскую локаль,
    // а в русском варианте проскакивало непереведённое "Using ".
    // ПРИЧИНА: В CombatLogFormatter существовал только русскоязычный конвейер без параметра isRussian,
    // и отсутствовал обратный перевод русских записей в английский.
    // РЕШЕНИЕ: Двунаправленный форматтер format(raw, isRussian), вызываемый на клиенте с учётом текущей локали.
    public static String format(String raw, boolean isRussian) {
        String sanitized = sanitizeRaw(raw);
        if (sanitized.isEmpty()) {
            return "";
        }

        String[] rawLines = sanitized.split("\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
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
        merged = reassemblePlayerAttackBlock(merged, isRussian);

        // Определяем категорию до/после нормализации префиксов.
        String forcedCategory = null;
        String first = merged.get(0);
        Matcher mBracket = SPELL_BRACKET_PREFIX.matcher(first);
        if (mBracket.matches()) {
            String spellName = isRussian
                    ? translateSpellNameToRu(mBracket.group(1))
                    : translateSpellNameToEn(mBracket.group(1));
            merged.set(0, spellName + ": " + mBracket.group(2).trim());
            forcedCategory = isRussian ? "Заклинание" : "Spell";
        } else {
            Matcher mPlain = SPELL_PLAIN_PREFIX.matcher(first);
            if (mPlain.matches()) {
                String spellName = isRussian
                        ? translateSpellNameToRu(mPlain.group(1))
                        : translateSpellNameToEn(mPlain.group(1));
                merged.set(0, spellName + ": " + mPlain.group(2).trim());
                forcedCategory = isRussian ? "Заклинание" : "Spell";
            }
        }

        // Переводим метки, модификаторы, исходы и перечисления типов урона под локаль клиента.
        List<String> translated = new ArrayList<>(merged.size());
        for (String line : merged) {
            translated.add(isRussian ? translateTokensToRu(line) : translateTokensToEn(line));
        }

        // Склеиваем смежные "Бросок урона: ..." + "Тип урона: <type>" (или EN аналог) в одну компактную строку.
        String dmgRollPrefix = isRussian ? "Бросок урона:" : "Damage Roll:";
        String dmgTypePrefix = isRussian ? "Тип урона:" : "Damage Type:";
        List<String> compacted = new ArrayList<>(translated.size());
        for (int i = 0; i < translated.size(); i++) {
            String cur = translated.get(i);
            if (cur.startsWith(dmgRollPrefix) && i + 1 < translated.size() && translated.get(i + 1).startsWith(dmgTypePrefix)) {
                String typePart = translated.get(i + 1).substring(dmgTypePrefix.length()).trim();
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
            String category = forcedCategory != null ? forcedCategory : detectCategory(header, compacted, isRussian);
            header = "[" + category + "] " + header;
        } else if (!isRussian) {
            header = translateBracketedCategoryToEn(header);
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

    private static List<String> reassemblePlayerAttackBlock(List<String> lines, boolean isRussian) {
        if (lines.size() < 2) {
            return lines;
        }
        String first = lines.get(0);
        String second = lines.get(1);
        if (!first.startsWith("Attack Roll:") || (!second.startsWith("Player attacked ") && !second.contains(" attacked "))) {
            return lines;
        }

        String rollPart = first.substring("Attack Roll:".length()).trim();
        String targetHeader;
        if (second.startsWith("Player attacked ")) {
            String target = second.substring("Player attacked ".length()).trim();
            targetHeader = (isRussian ? "Атака по " : "Attack on ") + target;
        } else {
            targetHeader = second;
        }

        List<String> result = new ArrayList<>();
        result.add(targetHeader); // индекс 0 — позже может дополниться исходом

        int idx = 2;
        String attackLine = (isRussian ? "Бросок атаки: " : "Attack Roll: ") + rollPart;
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
                result.set(0, targetHeader + " — " + translateOutcome(maybeOutcome, isRussian));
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

    private static String translateOutcome(String line, boolean isRussian) {
        if (isRussian) {
            return line
                    .replace("Critical Hit!", "Критический удар!")
                    .replace("Critical Miss!", "Критический промах!")
                    .replace("Hit!", "Попадание!")
                    .replace("Miss!", "Промах!");
        }
        return line
                .replace("Критический удар!", "Critical Hit!")
                .replace("Критический промах!", "Critical Miss!")
                .replace("Попадание!", "Hit!")
                .replace("Промах!", "Miss!");
    }

    private static String translateSpellNameToRu(String rawName) {
        String key = rawName.trim().toLowerCase(Locale.ROOT);
        return SPELL_NAME_RU.getOrDefault(key, rawName.trim());
    }

    private static String translateSpellNameToEn(String rawName) {
        String trimmed = rawName.trim();
        String key = trimmed.toLowerCase(Locale.ROOT);
        if (SPELL_NAME_RU.containsKey(key)) {
            return toTitleCase(key);
        }
        return SPELL_NAME_EN.getOrDefault(key, trimmed);
    }

    private static String toTitleCase(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        boolean capNext = true;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == ' ' || c == '-') {
                sb.append(c);
                capNext = true;
            } else if (capNext) {
                sb.append(Character.toUpperCase(c));
                capNext = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String translateBracketedCategoryToEn(String header) {
        return header
                .replaceFirst("^\\[Атака\\]", "[Attack]")
                .replaceFirst("^\\[Заклинание\\]", "[Spell]")
                .replaceFirst("^\\[Приём\\]", "[Maneuver]")
                .replaceFirst("^\\[Умение\\]", "[Ability]")
                .replaceFirst("^\\[Дикая магия\\]", "[Wild Magic]")
                .replaceFirst("^\\[Спасбросок\\]", "[Save]")
                .replaceFirst("^\\[Проверка\\]", "[Check]")
                .replaceFirst("^\\[Ремесло\\]", "[Craft]")
                .replaceFirst("^\\[Паутина\\]", "[Cobweb]")
                .replaceFirst("^\\[Лёд\\]", "[Ice]")
                .replaceFirst("^\\[Распластан\\]", "[Prone]")
                .replaceFirst("^\\[Опутан\\]", "[Restrained]")
                .replaceFirst("^\\[Истощение\\]", "[Exhaustion]")
                .replaceFirst("^\\[Уровень\\]", "[Level Up]")
                .replaceFirst("^\\[Бой\\]", "[Combat]");
    }

    private static String translateTokensToRu(String s) {
        String out = s;

        // Заголовки
        out = out.replace("was hit by Ender Dragon Breath", "попадает под Дыхание Эндер-дракона");
        out = out.replace("was hit by Wither Skull Explosion", "попадает под взрыв Черепа Иссушителя");
        out = out.replace("was hit by Wither Spawn Explosion", "попадает под взрыв призыва Иссушителя");
        out = out.replace("hit End Crystal with projectile", "попадает снарядом по Кристаллу Края");
        out = out.replace("hit End Crystal", "бьёт по Кристаллу Края");
        if (out.startsWith("Player attacked ")) {
            out = "Атака по " + out.substring("Player attacked ".length());
        } else if (out.startsWith("Attack on ")) {
            out = "Атака по " + out.substring("Attack on ".length());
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
        out = out.replace("Disadvantage", "Помеха");
        out = out.replace("Advantage", "Преимущество");

        // Отношения к урону
        out = out.replace("Resistance and Vulnerability Cancelled", "Сопротивление и уязвимость взаимно погашены");
        out = out.replace("Resistance Applied (non-magical)", "Применено сопротивление (×0.5, от немагич.)");
        out = out.replace("Resistance Applied (non-silvered)", "Применено сопротивление (×0.5, от непозолоч.)");
        out = out.replace("Resistance Applied", "Применено сопротивление (×0.5)");
        out = out.replace("Vulnerability Applied", "Применена уязвимость (×2)");
        if (out.equals("Immune (non-magical)")) {
            out = "Иммунитет (×0, от немагич.)";
        } else if (out.equals("Immune (non-silvered)")) {
            out = "Иммунитет (×0, от непозолоч.)";
        } else if (out.equals("Immune")) {
            out = "Иммунитет (×0)";
        }

        // Духовный странник (Commune with Nature) — RU локализация
        out = out.replace("Spirit Walker (Commune with Nature):", "Духовный странник (Общение с природой):");
        out = out.replace("Threats (48 blocks):", "Угрозы (48 блоков):");
        out = out.replace("none sensed", "не обнаружено");
        out = out.replace("nearest:", "ближайшая:");
        out = out.replace("Earth & Water (14 blocks):", "Земля и вода (14 блоков):");
        out = out.replace("nothing notable nearby", "ничего примечательного рядом");
        out = out.replace("Settlements & Dungeons:", "Поселения и подземелья:");
        out = out.replace("quiet wilds", "тихая дикая местность");
        out = out.replace("blocks,", "бл.,");
        out = out.replace(" b,", " бл.,");
        out = out.replace(" b (", " бл. (");
        out = out.replace(" m (", " бл. (");
        out = out.replace("Diamond Ore", "Алмазная руда");
        out = out.replace("Emerald Ore", "Изумрудная руда");
        out = out.replace("Gold Ore", "Золотая руда");
        out = out.replace("Iron Ore", "Железная руда");
        out = out.replace("Water source", "Источник воды");
        out = out.replace("Monster Spawner", "Спавнер монстров");
        out = out.replace("Trial Spawner", "Спавнер испытаний");
        out = out.replace("Chest", "Сундук");
        out = out.replace("Villager", "Житель");
        out = out.replace("Iron Golem", "Железный голем");
        out = out.replace(" (N)", " (С)");
        out = out.replace(" (NE)", " (СВ)");
        out = out.replace(" (E)", " (В)");
        out = out.replace(" (SE)", " (ЮВ)");
        out = out.replace(" (S)", " (Ю)");
        out = out.replace(" (SW)", " (ЮЗ)");
        out = out.replace(" (W)", " (З)");
        out = out.replace(" (NW)", " (СЗ)");
        out = out.replace(" (here)", " (рядом)");

        // БАГФИКС: В русском комбат-логе записи состояний Распластан/Опутан/паутина/лёд/повышение уровня переводились на английский.
        // ПРИЧИНА: Ранее блок RU→EN замен случайно продублировался внутри translateTokensToRu (из-за общего якоря "// Спасброски").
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

        // Проверки навыков (единый многострочный формат из CharacterData.rollSkillCheck и MobStealthManager)
        out = out.replace("Stealth Check", "Проверка Скрытности");
        out = out.replace("Investigation Check", "Проверка Анализа");
        out = out.replace("Perception Check", "Проверка Внимательности");
        out = out.replace("Athletics Check", "Проверка Атлетики");
        out = out.replace("Acrobatics Check", "Проверка Акробатики");
        out = out.replace("Sleight of Hand Check", "Проверка Ловкости рук");
        out = out.replace("Arcana Check", "Проверка Магии");
        out = out.replace("History Check", "Проверка Истории");
        out = out.replace("Nature Check", "Проверка Природы");
        out = out.replace("Religion Check", "Проверка Религии");
        out = out.replace("Medicine Check", "Проверка Медицины");
        out = out.replace("Insight Check", "Проверка Проницательности");
        out = out.replace("Survival Check", "Проверка Выживания");
        out = out.replace("Animal Handling Check", "Проверка Ухода за животными");
        out = out.replace("Deception Check", "Проверка Обмана");
        out = out.replace("Intimidation Check", "Проверка Запугивания");
        out = out.replace("Performance Check", "Проверка Выступления");
        out = out.replace("Persuasion Check", "Проверка Убеждения");
        out = out.replace("Strength Modifier:", "Модификатор Силы:");
        out = out.replace("Dexterity Modifier:", "Модификатор Ловкости:");
        out = out.replace("Constitution Modifier:", "Модификатор Телосложения:");
        out = out.replace("Intelligence Modifier:", "Модификатор Интеллекта:");
        out = out.replace("Wisdom Modifier:", "Модификатор Мудрости:");
        out = out.replace("Charisma Modifier:", "Модификатор Харизмы:");
        out = out.replace("Proficiency Bonus:", "Бонус мастерства:");
        out = out.replace("Remarkable Athlete Bonus:", "Бонус «Выдающийся атлет»:");
        out = out.replace("Jack of All Trades Bonus:", "Бонус «Мастер на все руки»:");
        out = out.replace("Dark One's Own Luck:", "Удача Темнейшего:");
        out = out.replace("New Result:", "Новый итог:");
        out = out.replace("DC:", "СЛ:");
        if (out.equals("Success")) {
            out = "Успех";
        } else if (out.equals("Failure")) {
            out = "Провал";
        }

        // Метки
        out = out.replace("Attack Roll:", "Бросок атаки:");
        out = out.replace("Damage Roll:", "Бросок урона:");
        out = out.replace("Final Damage:", "Итоговый урон:");
        out = out.replace("Applied Damage:", "Нанесённый урон:");
        out = out.replace("Damage Type:", "Тип урона:");
        out = out.replace("Bow Tension:", "Натяжение лука:");
        out = out.replace("Halved by Save:", "Половина после спасброска:");
        out = out.replace("Result:", "Итог:");
        out = out.replace("Total:", "Итого:");
        out = out.replace("Roll:", "Бросок:");
        out = out.replace("Crystal HP:", "ХП кристалла:");
        out = out.replace("Using ", "Выбрано ");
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
        out = out.replace("(STR)", "(СИЛ)");
        out = out.replace("(DEX)", "(ЛОВ)");
        out = out.replace("(CON)", "(ТЕЛ)");
        out = out.replace("(INT)", "(ИНТ)");
        out = out.replace("(WIS)", "(МУД)");
        out = out.replace("(CHA)", "(ХАР)");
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

    private static String translateTokensToEn(String s) {
        String out = s;

        // Заголовки и распространённые русские фразы (длинные — первыми)
        if (out.startsWith("Player attacked ")) {
            out = "Attack on " + out.substring("Player attacked ".length());
        } else if (out.startsWith("Атака по ")) {
            out = "Attack on " + out.substring("Атака по ".length());
        }
        out = out.replace("Атака в диком облике", "Wild Shape Attack");
        out = out.replace("Энтропическая опека: Атака промахнулась! Вы получаете преимущество на следующую атаку по ",
                "Entropic Ward: Attack missed! You gain advantage on your next attack against ");
        out = out.replace("Энтропическая опека: Нападающий получает помеху на атаку.",
                "Entropic Ward: Attacker has disadvantage on the attack.");
        out = out.replace("Энтропическая опека: Преимущество использовано, опека израсходована до следующего отдыха.",
                "Entropic Ward: Advantage spent; ward expended until your next rest.");
        out = out.replace("Энтропическая опека:", "Entropic Ward:");
        out = out.replace("Реакция [Щит]: КД увеличен на +5 на 6 секунд (отражён удар ",
                "Reaction [Shield]: AC increased by +5 for 6 sec (blocked attack from ");
        out = out.replace(" применил реакцию [Щит] (+5 КД).",
                " used Reaction [Shield] (+5 AC).");
        out = out.replace("Реакция: Убийца великанов активирован против ",
                "Reaction: Giant Killer triggered against ");
        out = out.replace("Реакция:", "Reaction:");
        out = out.replace("Невероятное уклонение: урон от ", "Uncanny Dodge: damage from ");
        out = out.replace(" уменьшен в два раза (с ", " halved (from ");
        out = out.replace("Туманное исчезновение: Вы стали невидимым на 12 секунд.",
                "Misty Escape: You became invisible for 12 sec.");
        out = out.replace("Парирование: Потрачена кость превосходства. Урон уменьшен на ",
                "Parry: Spent Superiority Die. Damage reduced by ");
        // БАГФИКС: Логи реакций Барда («Острое словцо» и «Боевое вдохновение (реакция)») оставались на русском при английской локали клиента.
        // ПРИЧИНА СБОЯ: В CombatLogFormatter#translateTokensToEn отсутствовали правила перевода для этих сообщений.
        out = out.replace(" применил Острое словцо. Бросок атаки ",
                " used Cutting Words. Attack roll of ");
        out = out.replace(" уменьшен на ", " reduced by ");
        out = out.replace(" потратил Боевое вдохновение (реакция) и добавил ",
                " spent Combat Inspiration (reaction) and added ");
        out = out.replace(" к КД (КД: ", " to AC (AC: ");
        out = out.replace("Острое словцо", "Cutting Words");
        out = out.replace("Боевое вдохновение", "Combat Inspiration");
        out = out.replace("Вдохновение барда", "Bardic Inspiration");
        // БАГФИКС: Логи умений Волшебника и Чародея (Проекция защиты, Магическое восстановление, Преобразование/Создание ячеек,
        // Родство со стихией, Поток хаоса, Метамагия) оставались на русском при английской локали клиента.
        // ПРИЧИНА СБОЯ: В CombatLogFormatter#translateTokensToEn отсутствовали соответствующие правила перевода.
        out = out.replace("Проекция защиты: Магическая защита ", "Projected Ward: Arcane Ward of ");
        out = out.replace(" поглотила ", " absorbed ");
        out = out.replace(" урона, предназначенного для ", " damage intended for ");
        out = out.replace("(Осталось щита: ", "(Ward remaining: ");
        out = out.replace("Проекция защиты: Вы разделили свою магическую защиту с ", "Projected Ward: You shared your Arcane Ward with ");
        out = out.replace(" разделил с вами свою магическую защиту на 12 секунд.", " shared their Arcane Ward with you for 12 seconds.");
        out = out.replace(" на 12 секунд.", " for 12 seconds.");
        out = out.replace("Магическое восстановление: ", "Arcane Recovery: ");
        out = out.replace(" восстанавливает ячейку ", " recovers a spell slot of level ");
        out = out.replace(" (осталось зарядов: ", " (charges remaining: ");
        out = out.replace("Преобразование ячейки: ", "Convert Slot to Points: ");
        out = out.replace(" пожертвовал ячейку ", " sacrificed a slot of level ");
        out = out.replace(" и получил ", " and gained ");
        out = out.replace(" единиц чародейства (всего единиц: ", " sorcery points (total: ");
        out = out.replace("Создание ячеек: ", "Create Spell Slot: ");
        out = out.replace(" потратил ", " spent ");
        out = out.replace(" единиц чародейства и создал ячейку ", " sorcery points and created a slot of level ");
        out = out.replace(" (всего ячеек этого уровня: ", " (total slots of this level: ");
        out = out.replace(" активирует Родство со стихией: получено сопротивление к ", " activates Elemental Affinity: gained resistance to ");
        out = out.replace(" на 1 час.", " for 1 hour.");
        out = out.replace(" активирует Поток хаоса: преимущество на следующий бросок или спасбросок d20!", " activates Tides of Chaos: advantage on the next d20 roll or saving throw!");
        out = out.replace(" активирует метамагию: ", " activates metamagic: ");
        out = out.replace(" (на 30 секунд).", " (for 30 seconds).");
        out = out.replace(" деактивирует метамагию ", " deactivates metamagic ");
        // БАГФИКС: Логи способностей Плута и Следопыта (Метка охотника, Рывок, Град шипов, Неумолимый мститель)
        // оставались на русском при английской локали клиента.
        // ПРИЧИНА СБОЯ: В CombatLogFormatter#translateTokensToEn отсутствовали правила перевода для этих сообщений.
        out = out.replace("Метка охотника помечает ", "Hunter's Mark marks ");
        out = out.replace(" (бесплатный перезаряд)", " (free recast)");
        out = out.replace(" — +1к6 урона оружием по этой цели", " — +1d6 weapon damage against this target");
        out = out.replace(" совершает рывок бонусным действием!", " takes the Dash bonus action!");
        out = out.replace(" совершает рывок!", " takes the Dash action!");
        out = out.replace("Spell [Hail of Thorns]: Вы наложили Град шипов. Ваша следующая дальнобойная атака вызовет град шипов вокруг цели.",
                "Spell [Hail of Thorns]: You cast Hail of Thorns. Your next ranged attack will unleash a rain of thorns around the target.");
        out = out.replace("Неумолимый мститель: Попадание в спину! Вы получаете эффект Рывка на 6 секунд.",
                "Relentless Avenger: Back attack hit! You gain Dash for 6 seconds.");
        // БАГФИКС: Логи «Один среди теней», «Щит» и «Падение пёрышком» оставались на русском при английской локали клиента.
        // ПРИЧИНА СБОЯ: В CombatLogFormatter#translateTokensToEn отсутствовали правила перевода для этих сообщений.
        out = out.replace("Один среди теней: Вы стали невидимым.",
                "One with Shadows: You became invisible.");
        out = out.replace("Spell Shield: Вы наложили на себя магический щит (+5 к КД на 6 секунд)",
                "Spell [Shield]: You cast a magical shield on yourself (+5 AC for 6 seconds).");
        out = out.replace("Spell [Feather Fall]: Наложено на ",
                "Spell [Feather Fall]: Cast on ");
        out = out.replace(" на 1 минуту.", " for 1 minute.");
        out = out.replace("Щит: Волшебная стрела полностью отражена!",
                "Shield: Magic Missile completely blocked!");
        out = out.replace("Волшебная стрела отражена заклинанием Щит цели ",
                "Magic Missile was blocked by Shield on ");
        out = out.replace("Снаряд Волшебных стрел нанёс ", "Magic Missile dart dealt ");
        out = out.replace("Разрушительный гнев: Автоматически потрачен заряд Божественного канала. Урон заклинания максимизирован до ",
                "Destructive Wrath: Spent Channel Divinity charge. Spell damage maximized to ");
        out = out.replace("Разрушительный гнев: Автоматически потрачен заряд Божественного канала. Урон максимизирован.",
                "Destructive Wrath: Spent Channel Divinity charge. Damage maximized.");
        out = out.replace("Разрушительный гнев:", "Destructive Wrath:");
        out = out.replace("Направленный удар: критический успех, автоматическое попадание. Заряд Божественного канала сохранен.",
                "Guided Strike: Critical success, automatic hit. Channel Divinity charge kept.");
        out = out.replace("Направленный удар: потрачен 1 заряд Божественного канала (критический провал).",
                "Guided Strike: Spent 1 Channel Divinity charge (critical failure).");
        out = out.replace("Направленный удар: атака попала бы и без бонуса. Заряд Божественного канала сохранен.",
                "Guided Strike: Attack would hit without the bonus. Channel Divinity charge kept.");
        out = out.replace("Направленный удар: потрачен 1 заряд Божественного канала. Получено +10 к попаданию!",
                "Guided Strike: Spent 1 Channel Divinity charge. Gained +10 to hit!");
        out = out.replace("Направленный удар: нет зарядов Божественного канала!",
                "Guided Strike: No Channel Divinity charges!");
        out = out.replace("Направленный удар:", "Guided Strike:");
        out = out.replace("Благословение бога войны: критический провал у ",
                "War God's Blessing: Critical failure for ");
        out = out.replace("Благословение бога войны:", "War God's Blessing:");
        out = out.replace("Варвар совершает атаку бешенства!", "Barbarian makes a Frenzy attack!");
        out = out.replace("Бессонная ночь: получена 1 степень истощения!", "Sleepless night: gained 1 level of exhaustion!");
        out = out.replace("Сильный голод (≤ 4): получена 1 степень истощения!", "Severe hunger (≤ 4): gained 1 level of exhaustion!");
        out = out.replace("Долгий отдых при голоде ≤ 4: истощение не снято", "Long rest with hunger ≤ 4: exhaustion was not reduced");
        out = out.replace("Долгий отдых снял 1 степень истощения", "Long rest reduced exhaustion by 1 level");
        out = out.replace("Бешенство закончилось. Вы получили 1 степень истощения!", "Frenzy ended. You gained 1 level of exhaustion!");
        out = out.replace("(текущая степень: ", "(current level: ");
        out = out.replace("(Текущая степень: ", "(Current level: ");
        out = out.replace("Изучение предмета:", "Examining item:");
        out = out.replace("Неопознанный глиняный черепок", "Unidentified Pottery Sherd");
        out = out.replace("Навык: Магия", "Skill: Arcana");
        out = out.replace("Навык: Медицина", "Skill: Medicine");
        out = out.replace("Навык: История", "Skill: History");
        out = out.replace("Навык: Выступление", "Skill: Performance");
        out = out.replace("Навык: Атлетика", "Skill: Athletics");
        out = out.replace("Навык: Ловкость рук", "Skill: Sleight of Hand");
        out = out.replace("Инструмент: Инструменты алхимика", "Tool: Alchemist's Supplies");
        out = out.replace("Инструмент: Инструменты каллиграфа", "Tool: Calligrapher's Supplies");
        out = out.replace("Инструмент: Инструменты кузнеца", "Tool: Smith's Tools");
        out = out.replace("Инструмент: Инструменты ремонтника", "Tool: Tinker's Tools");
        out = out.replace("Инструмент: Инструменты отравителя", "Tool: Poisoner's Kit");
        out = out.replace("[Магическая засада]", "[Magical Ambush]");
        out = out.replace("Мастер проникновения: новая легенда подготовлена (жителей рядом: ",
                "Infiltration Expertise: false identity established (nearby villagers: ");
        out = out.replace("Аура преданности защищает ", "Aura of Devotion protects ");
        out = out.replace(" от очарования.", " from being charmed.");
        out = out.replace("потрачено кусочков изумруда: ", "emerald nuggets spent: ");
        out = out.replace("Малый вызов: открыт призыв предмета ", "Minor Conjuration: unlocked conjuring ");
        out = out.replace("Малый вызов: создан предмет ", "Minor Conjuration: created item ");
        out = out.replace("Малый вызов: призванный предмет рассеялся.", "Minor Conjuration: conjured item vanished.");
        out = out.replace("Безопасное перемещение: обмен местами с ", "Benign Transposition: swapped places with ");
        out = out.replace("Безопасное перемещение: телепортация в свободную точку.", "Benign Transposition: teleported to unoccupied space.");
        out = out.replace("Безопасное перемещение перезаряжено!", "Benign Transposition recharged!");
        out = out.replace("Фокусированный вызов: концентрация на «", "Focused Conjuration: concentration on \"");
        out = out.replace("» не нарушена уроном.", "\" was not broken by damage.");
        out = out.replace("Гипнотический взгляд: ", "Hypnotic Gaze: ");
        out = out.replace(" очарован и обездвижен.", " is charmed and immobilized.");
        out = out.replace(" устоял и защищён до долгого отдыха.", " resisted and is immune until a long rest.");
        out = out.replace(" эффект на ", " effect on ");
        out = out.replace(" прекратился.", " ended.");
        out = out.replace("Инстинктивное очарование: атака ", "Instinctive Charm: attack from ");
        out = out.replace("Инстинктивное очарование: ", "Instinctive Charm: ");
        out = out.replace(" перенаправлена на ", " redirected to ");
        out = out.replace("Собственная иллюзорность: иллюзорная копия приняла удар от ", "Illusory Self: illusory duplicate intercepted the attack from ");
        out = out.replace(" — атака автоматически промахивается!", " — the attack automatically misses!");
        out = out.replace("Собственная иллюзорность: ваша атака рассеяла иллюзорную копию ", "Illusory Self: your attack dissipated the illusory duplicate of ");
        out = out.replace(" (промах)!", " (miss)!");
        out = out.replace("Камень преобразования создан (", "Transmuter's Stone created (");
        out = out.replace("Перевёртыш: Превращение применено на себя без траты ячейки (1/отдых).", "Shapechanger: Polymorph cast on self without expending a spell slot (1/rest).");
        out = out.replace(" добровольно превратился в овцу!", " willingly polymorphed into a sheep!");
        out = out.replace("проверка рассеивания (", "dispel check (");
        out = out.replace("(Улучшенное ограждение)", "(Improved Abjuration)");
        out = out.replace(" Улучшенное ограждение)", " Improved Abjuration)");
        out = out.replace("Бонус инструмента:", "Tool Bonus:");
        out = out.replace("Зельеварка:", "Brewing Stand:");
        out = out.replace("Стол зачарований:", "Enchanting Table:");
        out = out.replace("Наковальня (зачарование):", "Anvil (Enchanting):");
        out = out.replace("Наковальня (починка):", "Anvil (Repair):");
        out = out.replace("Крит. успех!", "Critical Success!");
        out = out.replace("Крит. провал!", "Critical Failure!");
        out = out.replace("Успех!", "Success!");
        out = out.replace("Провал.", "Failure.");
        out = out.replace("Одно из зелий улучшено!", "One potion was upgraded!");
        out = out.replace("Получено дополнительное зелье!", "Bonus potion crafted!");
        out = out.replace("Зелья сварены без потерь.", "Potions brewed without mishap.");
        out = out.replace("Улучшение части зелий сорвалось.", "Upgrade reverted on some potions.");
        out = out.replace("Часть зелий испорчена до безэффектного состава.", "Some potions ruined into a mundane brew.");
        out = out.replace("Весь заряд огненного порошка выгорел.", "All blaze powder charge burned away.");
        out = out.replace("Половина заряда огненного порошка сгорела.", "Half of the blaze powder charge burned away.");
        out = out.replace("Сберечён лазурит.", "Lapis lazuli spared.");
        out = out.replace("Сбережён опыт.", "Experience levels spared.");
        out = out.replace("Зачарование прошло чисто.", "Enchantment inscribed cleanly.");
        out = out.replace("Потеряна прочность предмета.", "Item durability damaged.");
        out = out.replace("Чары не закрепились.", "Enchantment fizzled out.");
        out = out.replace("Потрачено больше уровней опыта.", "Extra experience levels drained.");
        out = out.replace("На предмет легло проклятие!", "A curse clung to the item!");
        out = out.replace("Одна из чар ослаблена на уровень.", "One enchantment weakened by a level.");
        out = out.replace("Магическая отдача нанесла урон и сожгла лазурит.", "Arcane backlash dealt damage and burned lapis.");
        out = out.replace("Одно из новых зачарований усилено!", "One new enchantment boosted!");
        out = out.replace("Наложение чар прошло без потерь.", "Anvil enchanting succeeded cleanly.");
        out = out.replace("Новые чары не наложились.", "New enchantments failed to take hold.");
        out = out.replace("Наложилась только часть чар.", "Only part of the enchantments held.");
        out = out.replace("Наковальня получила дополнительный износ.", "The anvil took extra wear.");
        out = out.replace("Идеальная починка: полная прочность, опыт и цена работы сохранены!", "Masterwork repair: full durability, XP, and work cost preserved!");
        out = out.replace("Починка прошла успешно.", "Repair succeeded cleanly.");
        out = out.replace("Починка вышла неполной.", "Repair was only partial.");
        out = out.replace("Увеличена стоимость последующей работы.", "Prior work penalty increased.");
        out = out.replace("Потрачена дополнительная единица материала.", "An extra unit of repair material was consumed.");
        out = out.replace("Связь с оружием: привязано ", "Weapon Bond: bonded ");
        out = out.replace("Связь с оружием: призвано ", "Weapon Bond: summoned ");
        out = out.replace("Связь с оружием: привязанное оружие не найдено.", "Weapon Bond: bonded weapon not found.");
        out = out.replace("Бездумная ярость приостанавливает эффекты испуга и очарования!", "Mindless Rage suspends frightened and charmed effects!");
        out = out.replace("Ярость закончилась — приостановленные эффекты возвращаются!", "Rage ended — suspended effects return!");
        out = out.replace("Животные чувства: связь установлена с ", "Beast Sense: linked to ");
        out = out.replace("Животные чувства: связь прервана, возврат в тело.", "Beast Sense: link broken, returning to body.");
        out = out.replace("Навык:", "Skill:");
        out = out.replace("Модификатор:", "Modifier:");
        out = out.replace("Бонус мастерства:", "Proficiency Bonus:");
        out = out.replace("Бонус освоенности:", "Familiarity Bonus:");
        out = out.replace("(1к6)", "(1d6)");
        out = out.replace("Итого:", "Total:");
        out = out.replace("(СЛ полного раскрытия: ", "(Full reveal DC: ");
        out = out.replace("Раскрыто новых зачарований:", "Newly revealed enchantments:");
        out = out.replace("(всего известно: ", "(total known: ");
        out = out.replace("Новых зачарований не раскрыто. (Всего известно: ", "No new enchantments revealed. (Total known: ");
        out = out.replace("Предмет опознан!", "Item identified!");
        out = out.replace("Не удалось опознать предмет.", "Failed to identify item.");
        out = out.replace("Воин совершает удар боевой магии!", "Fighter makes a War Magic strike!");
        out = out.replace("Варвар совершает безрассудную атаку!", "Barbarian makes a Reckless Attack!");
        out = out.replace("Проверка Волны дикой магии от Потока хаоса: d20 = ",
                "Wild Magic Surge check from Tides of Chaos: d20 = ");
        // Страховка для уже записанных старых строк проверки скрытности
        out = out.replace("Проверка Скрытности:", "Stealth Check:");
        out = out.replace("+ ЛОВ (", "+ DEX (");
        out = out.replace("+ Бонус мастерства (", "+ Proficiency Bonus (");

        out = out.replace("встал из состояния Распластан (скорость снижена вдвое на 6 сек.).",
                "stood up from Prone (movement speed halved for 6 sec.).");
        out = out.replace("поскользнулся на льду и стал Распластан",
                "slipped on ice and fell Prone");
        out = out.replace("запутался в паутине (Опутан)",
                "got caught in cobwebs (Restrained)");
        out = out.replace("разорвал паутину",
                "tore through the cobwebs");
        out = out.replace("не смог вырваться из пут",
                "failed to break free from restraint");
        out = out.replace("вырвался из пут",
                "broke free from restraint");
        out = out.replace("Спасбросок от паутины", "Cobweb Saving Throw");
        out = out.replace("Спасбросок на льду", "Ice Slip Saving Throw");
        out = out.replace("Попытка вырваться из пут", "Escape Restraint Check");
        out = out.replace("Повышение до ", "Level up to ");
        out = out.replace("ур.: бросок ХП ", "lvl: HP roll ");

        // Спасброски
        out = out.replace("преуспел в спасброске Ловкости (Ловкость:", "succeeded on Dexterity Saving Throw (DEX:");
        out = out.replace("преуспел в спасброске Телосложения (Телосложение:", "succeeded on Constitution Saving Throw (CON:");
        out = out.replace("преуспел в спасброске Мудрости (Мудрость:", "succeeded on Wisdom Saving Throw (WIS:");
        out = out.replace("преуспел в спасброске Силы (Сила:", "succeeded on Strength Saving Throw (STR:");
        out = out.replace("преуспел в спасброске Интеллекта (Интеллект:", "succeeded on Intelligence Saving Throw (INT:");
        out = out.replace("преуспел в спасброске Харизмы (Харизма:", "succeeded on Charisma Saving Throw (CHA:");
        out = out.replace("(Спасбросок Ловкости СЛ ", "(Dexterity Saving Throw DC ");
        out = out.replace("(Спасбросок Телосложения СЛ ", "(Constitution Saving Throw DC ");
        out = out.replace("(Спасбросок Мудрости СЛ ", "(Wisdom Saving Throw DC ");
        out = out.replace("(Спасбросок Силы СЛ ", "(Strength Saving Throw DC ");
        out = out.replace("(Спасбросок Интеллекта СЛ ", "(Intelligence Saving Throw DC ");
        out = out.replace("(Спасбросок Харизмы СЛ ", "(Charisma Saving Throw DC ");
        out = out.replace("Спасбросок Ловкости", "Dexterity Saving Throw");
        out = out.replace("Спасбросок Телосложения", "Constitution Saving Throw");
        out = out.replace("Спасбросок Мудрости", "Wisdom Saving Throw");
        out = out.replace("Спасбросок Силы", "Strength Saving Throw");
        out = out.replace("Спасбросок Интеллекта", "Intelligence Saving Throw");
        out = out.replace("Спасбросок Харизмы", "Charisma Saving Throw");
        out = out.replace("Спасбросок ЛОВ:", "Dex Save:");
        out = out.replace("Спасбросок МУД:", "Wis Save:");
        out = out.replace("Спасбросок ТЕЛ:", "Con Save:");
        out = out.replace("Спасбросок СИЛ:", "Str Save:");
        out = out.replace("Спасбросок", "Saving Throw");
        out = out.replace("(Ловкость:", "(DEX:");
        out = out.replace("(Телосложение:", "(CON:");
        out = out.replace("(Мудрость:", "(WIS:");
        out = out.replace("(Сила:", "(STR:");
        out = out.replace("(Интеллект:", "(INT:");
        out = out.replace("(Харизма:", "(CHA:");
        out = out.replace(" + Ловкость: ", " + DEX: ");

        // Скрытность и общие термины
        out = out.replace("(Скрытность:", "(Stealth:");
        out = out.replace("vs Внимательность:", "vs Perception:");
        out = out.replace("теряет из виду", "loses sight of");
        out = out.replace("замечает", "spots");
        out = out.replace("Resistance Applied (non-silvered)", "Resistance Applied (non-gilded)");
        out = out.replace("Immune (non-silvered)", "Immune (non-gilded)");
        out = out.replace("от непозолоч.", "non-gilded");
        out = out.replace("Короткий отдых", "Short Rest");
        out = out.replace("Долгий отдых", "Long Rest");
        out = out.replace("Песнь отдыха", "Song of Rest");
        out = out.replace("за кость)", "per die)");
        out = out.replace("Костей Хитов на этот отдых не осталось", "No Hit Dice remaining for this rest");
        out = out.replace("Второе дыхание", "Second Wind");
        out = out.replace("Кости хитов", "Hit Dice");
        out = out.replace("кость хитов", "Hit Die");
        out = out.replace("Ярость:", "Rage:");
        out = out.replace("Скрытая атака", "Sneak Attack");
        out = out.replace("Божественная кара", "Divine Smite");
        out = out.replace("Волна дикой магии", "Wild Magic Surge");
        out = out.replace("Поток хаоса", "Tides of Chaos");
        out = out.replace("Оружие дыхания", "Breath Weapon");
        out = out.replace("Божественный канал", "Channel Divinity");
        out = out.replace("кость превосходства", "Superiority Die");
        out = out.replace("Убийца великанов", "Giant Killer");
        out = out.replace("Волшебная стрела", "Magic Missile");
        out = out.replace("Щит:", "Shield:");

        // Исходы
        out = out.replace("Успех (половинный урон, крит. успех)", "Success (Halved) [Critical Success]");
        out = out.replace("Провал (полный урон, крит. провал)", "Failed (Full) [Critical Failure]");
        out = out.replace("Успех (половинный урон)", "Success (Halved)");
        out = out.replace("Провал (полный урон)", "Failed (Full)");
        out = out.replace("Успех! (Получено половину:", "Success! (Half damage taken:");
        out = out.replace("Провал! (Получено:", "Failed! (Damage taken:");
        out = out.replace("Критический удар!", "Critical Hit!");
        out = out.replace("Критический промах!", "Critical Miss!");
        out = out.replace("Попадание!", "Hit!");
        out = out.replace("Промах!", "Miss!");
        out = out.replace("Успех", "Success");
        out = out.replace("Провал", "Failed");
        out = out.replace("Помеха", "Disadvantage");
        out = out.replace("Преимущество", "Advantage");

        // Метки
        out = out.replace("Бросок атаки:", "Attack Roll:");
        out = out.replace("Бросок урона:", "Damage Roll:");
        out = out.replace("Итоговый урон:", "Final Damage:");
        out = out.replace("Нанесённый урон:", "Applied Damage:");
        out = out.replace("Тип урона:", "Damage Type:");
        out = out.replace("Натяжение лука:", "Bow Tension:");
        out = out.replace("Половина после спасброска:", "Halved by Save:");
        out = out.replace("ХП кристалла:", "Crystal HP:");
        out = out.replace("Исходный урон:", "Original Damage:");
        out = out.replace("Получено:", "Taken:");
        out = out.replace("Итог:", "Result:");
        out = out.replace("Итого:", "Total:");
        out = out.replace("Бросок:", "Roll:");
        out = out.replace("Выбрано ", "Using ");
        out = out.replace(", Урон ", ", Damage ");
        if (out.startsWith("Урон:")) {
            out = "Damage:" + out.substring("Урон:".length());
        }

        // Сравнения и стрелки
        out = out.replace(" против КД ", " vs AC ");
        out = out.replace(" vs КД ", " vs AC ");
        out = out.replace(" против СЛ ", " vs DC ");
        out = out.replace(" vs СЛ ", " vs DC ");
        out = out.replace(" против ", " vs ");
        out = out.replace(" -> ", " → ");
        out = out.replace("->", "→");

        // Модификаторы
        out = out.replace("(Str)", "(STR)");
        out = out.replace("(Dex)", "(DEX)");
        out = out.replace("(Con)", "(CON)");
        out = out.replace("(Int)", "(INT)");
        out = out.replace("(Wis)", "(WIS)");
        out = out.replace("(Cha)", "(CHA)");
        out = out.replace("(СИЛ)", "(STR)");
        out = out.replace("(ЛОВ)", "(DEX)");
        out = out.replace("(ТЕЛ)", "(CON)");
        out = out.replace("(ИНТ)", "(INT)");
        out = out.replace("(МУД)", "(WIS)");
        out = out.replace("(ХАР)", "(CHA)");
        out = out.replace("(Маст.)", "(Prof)");
        out = out.replace("(Мод.)", "(Mod)");
        out = out.replace("(Оружие)", "(Weapon Mod)");
        out = out.replace("(Слабость)", "(Weakness)");
        out = out.replace("(Дуэлянт)", "(Duelist)");
        out = out.replace("(Стрельба)", "(Archery)");
        out = out.replace("(Плотность)", "(Density)");
        out = out.replace("(Пронзание)", "(Piercing)");
        out = out.replace("(Двуручное)", "(GWF)");
        out = out.replace("(Свирепая атака)", "(Savage Attack)");
        out = out.replace("(Жестокий крит)", "(Brutal Critical)");
        out = out.replace("(Зелье силы:", "(Strength Potion:");
        out = out.replace("(Метка охотника:", "(Hunter's Mark:");
        out = out.replace("(Убийца колоссов:", "(Colossus Slayer:");
        out = out.replace("(Скрытая атака:", "(Sneak Attack:");
        out = out.replace("(Увеличение:", "(Enlarge:");
        out = out.replace("(Уменьшение:", "(Reduce:");
        out = out.replace("(Зелье лечения)", "(Heal Potion)");

        // Названия типов урона из enum DamageType и русские названия
        out = out.replaceAll("\\bBLUDGEONING\\b", "bludgeoning");
        out = out.replaceAll("\\bSLASHING\\b", "slashing");
        out = out.replaceAll("\\bPIERCING\\b", "piercing");
        out = out.replaceAll("\\bFIRE\\b", "fire");
        out = out.replaceAll("\\bPOISON\\b", "poison");
        out = out.replaceAll("\\bLIGHTNING\\b", "lightning");
        out = out.replaceAll("\\bCOLD\\b", "cold");
        out = out.replaceAll("\\bNECROTIC\\b", "necrotic");
        out = out.replaceAll("\\bFORCE\\b", "force");
        out = out.replaceAll("\\bRADIANT\\b", "radiant");
        out = out.replaceAll("\\bPSYCHIC\\b", "psychic");
        out = out.replaceAll("\\bTHUNDER\\b", "thunder");
        out = out.replaceAll("\\bACID\\b", "acid");
        out = out.replace("дробящий", "bludgeoning");
        out = out.replace("режущий", "slashing");
        out = out.replace("колющий", "piercing");
        out = out.replace("некротического", "necrotic");
        out = out.replace("некротический", "necrotic");
        out = out.replace("электричества", "lightning");
        out = out.replace("электричество", "lightning");
        out = out.replace("психического", "psychic");
        out = out.replace("психический", "psychic");
        out = out.replace("излучением", "radiant");
        out = out.replace("излучение", "radiant");
        out = out.replace("кислоты", "acid");
        out = out.replace("кислота", "acid");
        out = out.replace("холода", "cold");
        out = out.replace("холод", "cold");
        out = out.replace("звука", "thunder");
        out = out.replace("звук", "thunder");
        out = out.replace("огня", "fire");
        out = out.replace("огонь", "fire");
        out = out.replace("яда", "poison");
        out = out.replace("яд", "poison");
        out = out.replace("Силой", "force");
        out = out.replace("силовой", "force");

        // Частые единицы и окончания
        out = out.replace(" временных ОЗ", " temp HP");
        out = out.replace(" ОЗ", " HP");
        out = out.replace(": исцелено ", ": healed ");
        out = out.replace(": предмет починен (+", ": item repaired (+");
        out = out.replace(" прочн.)", " dur.)");
        out = out.replace(" получил ", " took ");
        out = out.replace(" к урону.", " to damage.");
        out = out.replace(" урона)", " damage)");
        out = out.replace(" урона.", " damage.");
        out = out.replace(" урона ", " damage ");
        out = out.replace(" на 1 час.", " for 1 hour.");
        out = out.replace(" на 1 минуту.", " for 1 minute.");
        out = out.replace(" на 12 секунд.", " for 12 sec.");
        out = out.replace(" на 6 секунд", " for 6 sec");
        out = out.replace(" сек)", " sec)");
        out = out.replace(" сек.", " sec.");
        out = out.replace(" блоков.", " blocks.");
        out = out.replace("-го уровня!", " level!");
        out = out.replace(") для ", ") for ");
        out = out.replace(") по ", ") on ");
        out = out.replace(" до ", " to ");

        out = WHO_NUMBER_DECIMAL.matcher(out).replaceAll("$1");
        return out;
    }

    private static String detectCategory(String header, List<String> allLines, boolean isRussian) {
        String h = header.toLowerCase(Locale.ROOT);
        if ((h.contains("дик") && h.contains("маг")) || h.contains("волна дикой магии") || h.contains("wild magic")) {
            return isRussian ? "Дикая магия" : "Wild Magic";
        }
        if (h.contains("парирован") || h.contains("ответный удар") || h.contains("провоцирующ")
                || h.contains("обезоруживающ") || h.contains("толкающ") || h.contains("атака с выпадом")
                || h.contains("атака с финтом") || h.contains("отвлекающ") || h.contains("сметающ")
                || h.contains("боевой приём") || h.contains("боевой прием") || h.contains("кость превосходства")
                || h.contains("parry") || h.contains("superiority die") || h.contains("maneuver")) {
            return isRussian ? "Приём" : "Maneuver";
        }
        if (h.contains("божественный канал") || h.contains("разрушительный гнев") || h.contains("эксперт прорицания")
                || h.contains("естественное восстановление") || h.contains("знамение")
                || h.contains("создание ячеек") || h.contains("энтропическ") || h.contains("мистический удар")
                || h.contains("благословение обманщика") || h.contains("воззвание")
                || h.contains("channel divinity") || h.contains("destructive wrath") || h.contains("entropic ward")
                || h.contains("guided strike") || h.contains("second wind") || h.contains("song of rest")
                || h.contains("острое словцо") || h.contains("cutting words")
                || h.contains("боевое вдохновение") || h.contains("combat inspiration")
                || h.contains("проекция защиты") || h.contains("projected ward")
                || h.contains("магическое восстановление") || h.contains("arcane recovery")
                || h.contains("преобразование ячейки") || h.contains("родство со стихией")
                || h.contains("elemental affinity") || h.contains("поток хаоса")
                || h.contains("tides of chaos") || h.contains("метамаги") || h.contains("metamagic")
                || h.contains("убийца великанов") || h.contains("giant killer")
                || h.contains("невероятное уклонение") || h.contains("совершает рывок") || h.contains("takes the dash")
                || h.contains("один среди теней") || h.contains("one with shadows")
                || h.contains("uncanny dodge") || h.contains("misty escape")
                || h.contains("духовный странник") || h.contains("spirit walker")) {
            return isRussian ? "Умение" : "Ability";
        }
        if (h.contains("ритуал") || h.contains("концентрац") || h.contains("заклинан") || h.contains("снаряд волшебных стрел")
                || h.contains("ritual") || h.contains("concentration") || h.contains("magic missile") || h.contains("spell")) {
            return isRussian ? "Заклинание" : "Spell";
        }
        if (h.startsWith("атака ") || h.startsWith("attack ") || h.contains("попадает под") || h.contains("попадает снарядом")
                || h.contains("бьёт по кристаллу") || h.contains("бросок атаки") || h.contains("attack roll")
                || h.contains("попадание!") || h.contains("промах!") || h.contains("критический удар!")
                || h.contains("hit!") || h.contains("miss!") || h.contains("critical hit!")
                || h.contains("was hit by") || h.contains("hit end crystal")) {
            return isRussian ? "Атака" : "Attack";
        }
        if (h.startsWith("спасбросок") || h.contains("спасбросок ") || h.contains("saving throw") || h.contains(" save:")) {
            return isRussian ? "Спасбросок" : "Save";
        }
        if (h.startsWith("проверка ") || h.contains("скрытност") || h.contains("замечает") || h.contains("теряет из виду")
                || h.contains("stealth") || h.contains("spots") || h.contains("loses sight of") || h.contains("check")) {
            return isRussian ? "Проверка" : "Check";
        }
        if (allLines.size() > 1 && (allLines.get(1).startsWith("Бросок атаки:") || allLines.get(1).startsWith("Attack Roll:"))) {
            return isRussian ? "Атака" : "Attack";
        }
        return isRussian ? "Бой" : "Combat";
    }
}
