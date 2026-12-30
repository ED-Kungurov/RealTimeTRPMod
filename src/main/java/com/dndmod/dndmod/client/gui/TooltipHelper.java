package com.dndmod.dndmod.client.gui;

import java.util.HashMap;
import java.util.Map;

public class TooltipHelper {
    private static final Map<String, String> DESCRIPTIONS = new HashMap<>();

    static {
        // Расовые особенности
        DESCRIPTIONS.put("Тёмное зрение", "Вы можете видеть в темноте в радиусе 60 футов при слабом освещении.");
        DESCRIPTIONS.put("Общение с маленькими зверями", "Вы можете общаться и передавать простые идеи маленьким зверям.");
        DESCRIPTIONS.put("Природная иллюзия (будет скоро)", "Вы знаете один фокус иллюзии.");
        DESCRIPTIONS.put("Гномья хитрость", "Преимущество при спасбросках Интеллекта, Мудрости и Харизмы против магии.");
        DESCRIPTIONS.put("Ремесленник (будет скоро)", "Вы умеете создавать простые механические устройства.");
        DESCRIPTIONS.put("Дварфийская устойчивость", "Преимущество при спасбросках от яда и сопротивление урону ядом.");
        DESCRIPTIONS.put("Владение доспехами дварфов", "Вы получаете владение легкими и средними доспехами.");
        DESCRIPTIONS.put("Дварфская выносливость (+1 к макс. ХП за уровень)", "Ваш максимум хитов увеличивается на 1 за каждый уровень.");
        DESCRIPTIONS.put("Оружие дыхания", "Вы можете использовать действие, чтобы выдохнуть разрушительную энергию драконьей стихии.");
        DESCRIPTIONS.put("Сопротивление стихии", "Вы получаете сопротивление к урону вашей драконьей стихии.");
        DESCRIPTIONS.put("Непоколебимая стойкость", "Когда ваши хиты опускаются до 0, вы можете вместо этого остаться с 1 хитом.");
        DESCRIPTIONS.put("Яростные атаки", "При критическом попадании в ближнем бою вы наносите дополнительный кубик урона.");
        DESCRIPTIONS.put("Угрожающий вид (будет скоро)", "Вы владеете навыком Запугивание.");
        DESCRIPTIONS.put("Везучий", "При выпадении 1 на d20 для атаки, проверки или спасброска, вы можете перебросить кубик.");
        DESCRIPTIONS.put("Храбрый (будет скоро)", "Преимущество при спасбросках от испуга.");
        DESCRIPTIONS.put("Проворство полуросликов (будет скоро)", "Вы можете проходить сквозь пространство существ крупнее вас.");
        DESCRIPTIONS.put("Устойчивость коренастых", "Преимущество при спасбросках от яда и сопротивление урону ядом.");
        DESCRIPTIONS.put("Естественная скрытность (будет скоро)", "Вы можете предпринять попытку скрыться за существом крупнее вас.");
        DESCRIPTIONS.put("Наследие фей (будет скоро)", "Преимущество при спасбросках от очарования, вас невозможно усыпить магией.");
        DESCRIPTIONS.put("Универсальность навыков", "Вы получаете владение двумя навыками на ваш выбор.");
        DESCRIPTIONS.put("Инфернальное наследие (будет скоро)", "Вы знаете фокус Послушание и другие заклинания.");
        DESCRIPTIONS.put("Адское сопротивление", "Вы получаете сопротивление к урону огнем.");
        DESCRIPTIONS.put("Фокус (будет скоро)", "Вы знаете один фокус из списка заклинаний волшебника.");
        DESCRIPTIONS.put("Эльфийское оружие (будет скоро)", "Владение длинным мечом, коротким мечом, длинным и коротким луком.");
        DESCRIPTIONS.put("Быстроногий (+17% скорости)", "Ваша базовая скорость перемещения увеличивается.");
        DESCRIPTIONS.put("Маскировка в дикой природе (будет скоро)", "Вы можете скрыться, даже если вы слабо заслонены листвой или дождем.");
        DESCRIPTIONS.put("Дополнительных особенностей нет", "У людей нет уникальных расовых особенностей на первом уровне.");

        // Классовые особенности
        DESCRIPTIONS.put("Дополнительная атака", "Уменьшает время восстановления атаки ровно в два раза, включая лук и арбалет.");
        DESCRIPTIONS.put("Повышение характеристик", "Вы можете увеличить одну характеристику на 2 или две характеристики на 1.");
        DESCRIPTIONS.put("Выбор подкласса", "Вы можете выбрать специализацию (подкласс) для вашего класса.");
        DESCRIPTIONS.put("Боевой стиль", "Вы получаете определенный стиль сражения, дающий постоянные боевые бонусы.");

        // Плут (Rogue) особенности
        DESCRIPTIONS.put("Скрытая атака", "Один раз в ход вы можете нанести доп. урон 1d6 (растет с уровнем) при попадании, если имеете преимущество к атаке или рядом с целью есть агрессивный к ней моб (в пределах 4 блоков), при условии отсутствия у вас помех.");
        DESCRIPTIONS.put("Воровской жаргон", "Разбойники нейтральны к вам, пока вы не атакуете их или не начнется налет (рейд).");
        DESCRIPTIONS.put("Компетентность", "Бонус мастерства удваивается для двух выбранных вами навыков.");
        DESCRIPTIONS.put("Невероятное уклонение", "Раз в 6 секунд позволяет уменьшить входящий урон от атаки моба наполовину.");
        DESCRIPTIONS.put("Увёртливость", "При прохождении спасбросков Ловкости вы не получаете урона в случае успеха, и получаете только половину урона (округленную вверх) в случае провала.");

        // Варвар (Barbarian) особенности
        DESCRIPTIONS.put("Защита без доспехов", "Пока вы не носите доспехов, ваш Класс Доспеха равен 10 + модификатор Ловкости + модификатор Телосложения. Допускается использование щита.");
        DESCRIPTIONS.put("Чувство опасности", "Вы совершаете с преимуществом спасброски Ловкости.");
        DESCRIPTIONS.put("Быстрое передвижение", "Ваша скорость повышается на 33% от базовой, если вы не носите тяжелые доспехи (золотые, железные, алмазные, незеритовые).");
        DESCRIPTIONS.put("Сильный критический удар", "Вы бросаете одну дополнительную кость урона вашего оружия при критическом попадании в ближнем бою.");

        // Следопыт (Ranger) особенности
        DESCRIPTIONS.put("Поступь земли", "Перемещение по труднопроходимой местности не замедляет вас (песок душ, кусты ягод, паутина). Вы можете ходить по рыхлому снегу без кожаных ботинок, не получаете урон от сладких ягод и совершаете спасброски против замедления с преимуществом.");

        // Бард (Bard) особенности
        DESCRIPTIONS.put("Мастер на все руки", "Вы можете добавлять половину бонуса мастерства (округлённую в меньшую сторону) ко всем проверкам навыков, в которых вы не владеете мастерством.");
        DESCRIPTIONS.put("Песнь отдыха", "Во время короткого отдыха вы и дружественные существа в пределах 20 блоков, способные слышать вас и тратящие Кости Хитов, восстанавливаете дополнительно 1d6 ОЗ (1d8 на 9 ур., 1d10 на 13 ур., 1d12 на 17 ур.). Не работает, если вы недееспособны или под действием Тишины.");
        DESCRIPTIONS.put("Источник вдохновения", "Вы восстанавливаете все истраченные кости вдохновения барда после окончания как длинного, так и короткого отдыха.");

        // Друид (Druid) особенности
        DESCRIPTIONS.put("Друидический язык", "Криперы, bogged, хоглины, белые медведи, слаймы и магма кубы полностью пассивны к вам и атакуют только в ответ на ваши удары.");

        // Чемпион (Champion) особенности
        DESCRIPTIONS.put("Улучшенные критические попадания", "Ваши атаки оружием совершают критическое попадание при выпадении «19» или «20» на кости атаки.");
        DESCRIPTIONS.put("Выдающийся атлет", "Вы можете добавлять половину бонуса мастерства (округлённую в большую сторону) ко всем проверкам навыков Силы, Ловкости или Телосложения, в которых не владеете мастерством. Дальность прыжка с разбега увеличивается на 10% * модификатор Силы.");
        DESCRIPTIONS.put("Дополнительный боевой стиль", "Вы можете выбрать второй боевой стиль для сражения.");

        // Мастер боевых искусств (Battle Master) особенности
        DESCRIPTIONS.put("Боевое превосходство", "Вы получаете 4 кости превосходства d8.");
        DESCRIPTIONS.put("Ученик войны", "Умение мастера боевых искусств (будет позже).");
        DESCRIPTIONS.put("Познай своего врага", "Вы получаете преимущество на проверку анализа монстра, а успешный анализ раскрывает сопротивления, иммунитеты и уязвимости цели.");
        DESCRIPTIONS.put("Улучшенное боевое превосходство", "Ваша кость превосходства увеличивается до d10.");

        // Мистический рыцарь (Eldritch Knight) особенности
        DESCRIPTIONS.put("Связь с оружием", "Умение мистического рыцаря (будет позже).");
        DESCRIPTIONS.put("Боевая магия", "Умение мистического рыцаря (будет позже).");
        DESCRIPTIONS.put("Мистический удар", "Умение мистического рыцаря (будет позже).");
        // Коллегия доблести (College of Valor) особенности
        DESCRIPTIONS.put("Дополнительные навыки", "Вы получаете владение средними доспехами и щитами. Владение воинским оружием будет добавлено позже.");
        DESCRIPTIONS.put("Боевое вдохновение", "Вы можете наложить боевое вдохновение на другое существо. Оно может прибавить кость вдохновения (d6/d8/d10) к урону от успешной атаки, либо использовать её для увеличения своего КД против атаки, которая должна по нему попасть.");

        // Коллегия знаний (College of Lore) особенности
        DESCRIPTIONS.put("Острое словцо", "Умение коллегии знаний (будет позже).");
        DESCRIPTIONS.put("Дополнительные тайны магии", "Умение коллегии знаний (будет позже).");

        // Путь берсерка (Path of the Berserker) особенности
        DESCRIPTIONS.put("Бешенство", "Умение пути берсерка (будет позже).");
        DESCRIPTIONS.put("Бездумная ярость", "Умение пути берсерка (будет позже).");
        DESCRIPTIONS.put("Пугающее присутствие", "Умение пути берсерка (будет позже).");

        // Путь тотемного воина (Path of the Totem Warrior) особенности
        DESCRIPTIONS.put("Искатель духов", "Умение пути тотемного воина (будет позже).");
        DESCRIPTIONS.put("Тотемный дух", "Умение пути тотемного воина (будет позже).");
        DESCRIPTIONS.put("Аспект зверя", "Умение пути тотемного воина (будет позже).");
        DESCRIPTIONS.put("Гуляющий с духами", "В книге способностей появляется ритуал «Духовный странник» (аналог Общения с природой). Вне боя и вне Незера духи раскрывают в журнале 3 сведения об округе (угрозы, руды/воду, постройки/поселения) и подсвечивают врагов в пределах 48 блоков на 10 сек.");
        DESCRIPTIONS.put("Духовный странник", "В книге способностей появляется ритуал «Духовный странник» (аналог Общения с природой). Вне боя и вне Незера духи раскрывают в журнале 3 сведения об округе (угрозы, руды/воду, постройки/поселения) и подсвечивают врагов в пределах 48 блоков на 10 сек.");
        DESCRIPTIONS.put("Дух волка", "Пока вы в ярости, ваши союзники совершают рукопашные атаки по врагам в пределах 3 блоков от вас с преимуществом. Требуется ожерелье из волчьей шерсти.");
        DESCRIPTIONS.put("Дух медведя", "В состоянии ярости вы получаете сопротивление всем видам урона, кроме психического. Требуется ожерелье из клыка медведя.");
        DESCRIPTIONS.put("Дух фантома", "Пока вы в ярости и не носите тяжелых доспехов, враги бьют вас в спину с помехой. Также вы можете совершать Рывок как бонусное действие. Требуется ожерелье из мембраны фантома.");
        DESCRIPTIONS.put("Аспект волка", "Вы ходите в присяде (скрытно) со скоростью обычной ходьбы.");
        DESCRIPTIONS.put("Аспект медведя", "Предметы в стаках по 64 стакаются до 85, а в стаках по 16 стакаются до 21. Лимиты стаков 99 и 1 остаются без изменений.");
        DESCRIPTIONS.put("Аспект фантома", "В книге заклинаний появляется способность «Фантомное зрение» (1 бонусное действие), которая работает как подзорная труба и показывает анализ существ при удержании ЛКМ.");

        // Паладин (Paladin) особенности
        DESCRIPTIONS.put("Божественное здоровье", "Вы получаете иммунитет к эффекту иссушения.");
        DESCRIPTIONS.put("Divine Health", "You gain immunity to the wither effect.");
        DESCRIPTIONS.put("Аура защиты", "Если вы или дружественное существо в пределах 10 блоков должны совершить спасбросок, это существо получает бонус к спасброску, равный модификатору вашей Харизмы (минимальный бонус +1). Только если паладин не мертв и не проходит спасброски от смерти.");
        DESCRIPTIONS.put("Aura of Protection", "If you or a friendly creature within 10 blocks make a saving throw, gain a bonus to the saving throw equal to your Charisma modifier (min +1). Only if the paladin is not dead/making death saves.");
        DESCRIPTIONS.put("Неумолимый мститель", "Попадая в спину врага, вы получаете эффект Рывка на 6 секунд.");
        DESCRIPTIONS.put("Relentless Avenger", "When you hit an enemy from behind, you gain the Dash speed effect for 6 seconds.");

        // Клятва преданности (Oath of Devotion) особенности
        DESCRIPTIONS.put("Заклинания клятвы", "Умение клятвы преданности (будет позже).");
        DESCRIPTIONS.put("Божественный канал", "Умение клятвы преданности (будет позже).");
        DESCRIPTIONS.put("Аура преданности", "Умение клятвы преданности (будет позже).");
        DESCRIPTIONS.put("Догматы преданности", "Умение клятвы преданности (будет позже).");

        // Клятва древних (Oath of the Ancients) особенности
        DESCRIPTIONS.put("Догматы древних", "Умение клятвы древних (будет позже).");
        DESCRIPTIONS.put("Аура опеки", "Паладин и дружественные существа в радиусе 5 блоков получают преимущество при спасбросках от заклинаний.");

        // Вор (Thief) особенности
        DESCRIPTIONS.put("Быстрые руки", "Умение вора (будет позже).");
        DESCRIPTIONS.put("Форточник", "Скорость лазанья увеличивается в 2 раза. Расстояние прыжка с разбега увеличивается на процент, равный модификатору Ловкости.");
        DESCRIPTIONS.put("Высокая скрытность", "Умение вора (будет позже).");

        // Убийца (Assassin) особенности
        DESCRIPTIONS.put("Дополнительные владения", "Умение убийцы (будет позже).");
        DESCRIPTIONS.put("Ликвидация", "Первая атака по каждому мобу проходит с преимуществом.");
        DESCRIPTIONS.put("Мастер проникновения", "Умение убийцы (будет позже).");

        // Мистический ловкач (Arcane Trickster) особенности
        DESCRIPTIONS.put("Использование заклинаний", "Позволяет сотворять заклинания, используя ячейки заклинаний.");
        DESCRIPTIONS.put("Улучшенная волшебная рука", "Умение мистического ловкача (будет позже).");
        DESCRIPTIONS.put("Магическая засада", "Умение мистического ловкача (будет позже).");
        // Охотник (Hunter) особенности
        DESCRIPTIONS.put("Сокрушитель орд", "При атаке оружием вы можете совершить дополнительную атаку по другому враждебному существу в пределах 2 блоков от первоначальной цели (один раз в ход).");
        DESCRIPTIONS.put("Убийца великанов", "Если Большое или большее существо в пределах 4 блоков атакует вас, вы можете реакцией совершить ответную атаку.");
        DESCRIPTIONS.put("Убийца колоссов", "Один раз в ход при попадании по существу оружием наносит дополнительные 1к8 урона, если его здоровье ниже максимума.");
        DESCRIPTIONS.put("Защита от мультиатаки", "Если существо попадает по вам атакой, вы получаете бонус +4 к КД против всех последующих атак этого существа на 6 секунд.");
        DESCRIPTIONS.put("Побег от орды", "Атаки против вас в спину (когда атакующий находится сзади вас) совершаются с помехой.");
        DESCRIPTIONS.put("Стальная воля", "Умение охотника (будет позже).");
        // Повелитель зверей (Beast Master) особенности
        DESCRIPTIONS.put("Спутник следопыта", "После каждого долгого отдыха вы призываете прирученного волка или фантома, который сражается на вашей стороне.");
        DESCRIPTIONS.put("Волк-спутник", "Призывает волка в качестве вашего спутника.");
        DESCRIPTIONS.put("Фантом-спутник", "Призывает фантома в качестве вашего спутника, который парит над вами и не горит днем.");
        // Боевые стили
        DESCRIPTIONS.put("Дуэлянт", "При удержании рукопашного оружия в одной руке и отсутствии другого оружия, вы получаете бонус +2 к броскам урона этим оружием.");
        DESCRIPTIONS.put("Защита", "Если существо, которое вы видите, атакует не вас, а другое существо в пределах 5 футов, вы можете реакцией создать помеху его броску атаки (требуется щит).");
        DESCRIPTIONS.put("Оборона", "Пока вы носите доспехи, вы получаете бонус +1 к КД.");
        DESCRIPTIONS.put("Сражение большим оружием", "При выпадении 1 или 2 на кости урона при атаке рукопашным оружием в двух руках (двуручное или полуторное без щита/оружия в левой руке), вы перебрасываете эту кость и используете новый результат.");
        DESCRIPTIONS.put("Сражение двумя оружиями", "Если вы сражаетесь двумя оружиями, вы можете добавить положительный модификатор характеристики к урону от атаки левой рукой.");
        DESCRIPTIONS.put("Стрельба", "Вы получаете бонус +2 к броску атаки при атаке дальнобойным оружием.");

        // Воззвания Колдуна (Warlock Invocations)
        DESCRIPTIONS.put("Дьявольский взгляд", "Вы можете нормально видеть в темноте (дарует темное зрение).");
        DESCRIPTIONS.put("Мистическое копьё", "Дистанция Мистического заряда увеличивается до 150 блоков.");
        DESCRIPTIONS.put("Мощь исчадия", "Вы можете накладывать на себя заклинание Псевдожизнь как заклинание 1-го уровня без ячеек и компонентов.");
        DESCRIPTIONS.put("Мучительный взрыв", "Добавляет модификатор Харизмы к урону Мистического заряда при попадании.");
        DESCRIPTIONS.put("Обманчивое влияние", "Вы получаете владение навыками Обман и Убеждение.");
        DESCRIPTIONS.put("Отталкивающий заряд", "При попадании Мистическим зарядом вы можете оттолкнуть цель на 5 блоков прочь.");
        DESCRIPTIONS.put("Один среди теней", "Находясь во тьме (уровень света <= 7), вы можете стать невидимым. Движение сбрасывает невидимость.");

        // Чародей (Sorcerer) особенности
        DESCRIPTIONS.put("Драконий предок", "Вы выбираете цвет предка-дракона. Это определяет тип урона вашей стихии (Огонь, Холод, Молния, Кислота или Яд).");
        DESCRIPTIONS.put("Dragon Ancestor", "Choose a dragon ancestor. This determines your associated damage type (Fire, Cold, Lightning, Acid, or Poison).");
        DESCRIPTIONS.put("Драконья устойчивость", "Пока вы не носите доспехов, ваш Класс Доспеха равен 13 + модификатор Ловкости. Ваши максимальные хиты увеличиваются на 1 за каждый уровень чародея.");
        DESCRIPTIONS.put("Draconic Resilience", "While not wearing armor, your AC equals 13 + Dex modifier. Your maximum HP increases by 1 for each sorcerer level.");
        DESCRIPTIONS.put("Родство со стихией", "Вы можете потратить 1 единицу чародейства, чтобы получить сопротивление к урону вашей драконьей стихии на 1 час.");
        DESCRIPTIONS.put("Elemental Affinity", "Spend 1 Sorcery Point to gain resistance to your dragon ancestry damage type for 1 hour.");
        DESCRIPTIONS.put("Волна дикой магии", "После сотворения заклинания 1-го уровня или выше есть шанс 5% спровоцировать волну дикой магии, которая вызовет один из 20 случайных случайных эффектов магии.");
        DESCRIPTIONS.put("Wild Magic Surge", "After casting a spell of 1st level or higher, you have a 5% chance to trigger a Wild Magic Surge, creating one of 20 random magical effects.");
        DESCRIPTIONS.put("Поток хаоса", "1 раз за долгий отдых дает преимущество на следующий первый бросок d20 (проверку характеристики, атаку или спасбросок). Использование особенности проверяет возможность вызова Волны дикой магии.");
        DESCRIPTIONS.put("Tides of Chaos", "Gain advantage on your next d20 roll (ability check, attack, or saving throw) once per long rest. Using this feature checks for a Wild Magic Surge.");
        DESCRIPTIONS.put("Метамагия", "Вы получаете способность подстраивать заклинания под свои нужды. На 3-м уровне вы выбираете два варианта метамагии, а на 10-м — ещё один.");
        DESCRIPTIONS.put("Metamagic", "Twist spells to suit your needs. Choose two Metamagic options at 3rd level and one more at 10th level.");
        DESCRIPTIONS.put("Аккуратное заклинание", "1 единица чародейства. Защищает союзников, мирных и нейтральных мобов от спасбросков вашего заклинания.");
        DESCRIPTIONS.put("Careful Spell", "1 Sorcery Point. Protects specified allies and peaceful targets from failing saving throws against your spell.");
        DESCRIPTIONS.put("Далёкое заклинание", "1 единица чародейства. Увеличивает дальность заклинания (если не касание и не на себя) в 2 раза.");
        DESCRIPTIONS.put("Distant Spell", "1 Sorcery Point. Doubles the range of a spell (if not touch or self).");
        DESCRIPTIONS.put("Непреодолимое заклинание", "3 единицы чародейства. Заставляет существ совершать спасбросок от заклинания с помехой.");
        DESCRIPTIONS.put("Heightened Spell", "3 Sorcery Points. Forces target creatures to make their saving throw with disadvantage.");
        DESCRIPTIONS.put("Неуловимое заклинание", "1 единица чародейства. Заклинание накладывается без вербального и соматического компонентов.");
        DESCRIPTIONS.put("Subtle Spell", "1 Sorcery Point. Cast a spell without verbal or somatic components.");
        DESCRIPTIONS.put("Продлённое заклинание", "1 единица чародейства. Удваивает длительность заклинаний с базовым временем действия от 1 минуты.");
        DESCRIPTIONS.put("Extended Spell", "1 Sorcery Point. Doubles the duration of a spell with a duration of 1 minute or longer.");
        DESCRIPTIONS.put("Удвоенное заклинание", "Стоимость равна уровню заклинания (1 для заговорв). Нацеливает одиночное заклинание (без AoE) на 2-ю цель.");
        DESCRIPTIONS.put("Twinned Spell", "Cost equals spell level (1 for cantrips). Targets a second creature for a single-target non-self spell.");
        DESCRIPTIONS.put("Усиленное заклинание", "1 единица чародейства. Перебрасывает наименьшие кости урона в количестве модификатора Харизмы.");
        DESCRIPTIONS.put("Empowered Spell", "1 Sorcery Point. Reroll up to Charisma modifier lowest damage dice.");
        DESCRIPTIONS.put("Ускоренное заклинание", "2 единицы чародейства. Позволяет наложить заклинание со временем 1 действие бонусным действием.");
        DESCRIPTIONS.put("Quickened Spell", "2 Sorcery Points. Cast a 1-action spell as a bonus action.");

        DESCRIPTIONS.put("Devil's Sight", "You can see normally in darkness.");
        DESCRIPTIONS.put("Eldritch Spear", "Eldritch Blast range becomes 150 blocks.");
        DESCRIPTIONS.put("Fiendish Vigor", "You can cast False Life as a 1st level spell at will.");
        DESCRIPTIONS.put("Agonizing Blast", "Add Charisma modifier to Eldritch Blast damage.");
        DESCRIPTIONS.put("Beguiling Influence", "You gain proficiency in Deception and Persuasion.");
        DESCRIPTIONS.put("Repelling Blast", "Push target 5 blocks away on Eldritch Blast hit.");
        DESCRIPTIONS.put("One with Shadows", "While in darkness (light level <= 7), you can become invisible. Movement ends the invisibility.");
    }


    public static String getDescription(String featureName) {
        if (featureName == null) return null;
        String cleanOriginal = featureName.trim();

        // ФИКС БАГА: Отсутствие описаний у боевых стилей, умений, навыков и опций в списках выбора.
        // Причина бага: В списках выбора к именам умений приписывались префиксы типа "✔ ", "● ", "○ ", "★ ", "☆ ", из-за чего точные проверки на равенство в TooltipHelper не срабатывали.
        // Решение: Добавлен рекурсивный цикл очистки от любых подобных префиксов.
        while (true) {
            String prev = cleanOriginal;
            cleanOriginal = cleanOriginal.trim();
            if (cleanOriginal.startsWith("•") || cleanOriginal.startsWith("-") ||
                cleanOriginal.startsWith("✔") || cleanOriginal.startsWith("●") ||
                cleanOriginal.startsWith("○") || cleanOriginal.startsWith("★") ||
                cleanOriginal.startsWith("☆")) {
                cleanOriginal = cleanOriginal.substring(1);
                continue;
            }
            if (prev.equals(cleanOriginal)) {
                break;
            }
        }
        cleanOriginal = cleanOriginal.trim();

        String clean = cleanOriginal;
        if (clean.contains(":")) {
            clean = clean.substring(clean.indexOf(":") + 1).trim();
        }

        String cleanLower = clean.toLowerCase();
        String sub = com.dndmod.dndmod.client.ClientCharacterData.characterSubclass;
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof LevelUpScreen lus) {
            String selected = lus.getSelectedSubclass();
            if (selected != null && !selected.isEmpty()) {
                sub = selected;
            }
        }

        if ("дополнительные навыки".equals(cleanLower) || "additional skills".equals(cleanLower) || "bonus proficiencies".equals(cleanLower)) {
            if (com.dndmod.dndmod.character.SubclassIdentifiers.COLLEGE_OF_LORE.equals(sub)) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.lore_bonus_proficiencies").getString();
            } else {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.valor_bonus_proficiencies").getString();
            }
        }
        if ("заклинания клятвы".equals(cleanLower) || "oath spells".equals(cleanLower)) {
            if (com.dndmod.dndmod.character.SubclassIdentifiers.OATH_OF_ANCIENTS.equals(sub)) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.oath_spells_ancients").getString();
            } else {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.oath_spells_devotion").getString();
            }
        }
        if ("божественный канал".equals(cleanLower) || "channel divinity".equals(cleanLower)) {
            if (com.dndmod.dndmod.character.SubclassIdentifiers.OATH_OF_ANCIENTS.equals(sub)) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.channel_divinity_ancients").getString();
            } else if (com.dndmod.dndmod.character.SubclassIdentifiers.OATH_OF_VENGEANCE.equals(sub)) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.channel_divinity_vengeance").getString();
            } else {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.channel_divinity_devotion").getString();
            }
        }
        if ("боевой стиль".equals(cleanLower) || "fighting style".equals(cleanLower)) {
            com.dndmod.dndmod.character.CharacterClass cls = com.dndmod.dndmod.client.ClientCharacterData.characterClass;
            if (cls == com.dndmod.dndmod.character.CharacterClass.WARRIOR) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.fighting_style.warrior").getString();
            } else if (cls == com.dndmod.dndmod.character.CharacterClass.PALADIN) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.fighting_style.paladin").getString();
            } else if (cls == com.dndmod.dndmod.character.CharacterClass.RANGER) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.fighting_style.ranger").getString();
            } else {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.fighting_style").getString();
            }
        }
        if ("дополнительный боевой стиль".equals(cleanLower) || "additional fighting style".equals(cleanLower)) {
            return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.fighting_style.warrior").getString();
        }
        if ("компетентность".equals(cleanLower) || "expertise".equals(cleanLower)) {
            boolean hasSecond = false;
            if (com.dndmod.dndmod.client.ClientCharacterData.expertiseSkills.size() > 2) {
                hasSecond = true;
            } else {
                com.dndmod.dndmod.character.CharacterClass cls = com.dndmod.dndmod.client.ClientCharacterData.characterClass;
                int lvl = com.dndmod.dndmod.client.ClientCharacterData.level;
                if (net.minecraft.client.Minecraft.getInstance().screen instanceof LevelUpScreen) {
                    lvl += 1;
                }
                if (cls == com.dndmod.dndmod.character.CharacterClass.ROGUE && lvl >= 6) {
                    hasSecond = true;
                } else if (cls == com.dndmod.dndmod.character.CharacterClass.BARD && lvl >= 10) {
                    hasSecond = true;
                }
            }
            if (hasSecond) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.expertise_4").getString();
            } else {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod.expertise_2").getString();
            }
        }
        if (cleanLower.startsWith("наследие дракона") || cleanLower.startsWith("dragon ancestry")) {
            return net.minecraft.network.chat.Component.translatable("racial_feature_desc.dndmod.dragon_ancestry").getString();
        }
        if (cleanLower.startsWith("сопротивление") || cleanLower.startsWith("resistance")) {
            String element = "element";
            if (cleanLower.contains("ледяной") || cleanLower.contains("cold") || cleanLower.contains("ледяному")) element = "cold";
            else if (cleanLower.contains("электричество") || cleanLower.contains("lightning") || cleanLower.contains("электричеству")) element = "lightning";
            else if (cleanLower.contains("яд") || cleanLower.contains("poison") || cleanLower.contains("яду")) element = "poison";
            else if (cleanLower.contains("огонь") || cleanLower.contains("fire") || cleanLower.contains("огню")) element = "fire";
            else if (cleanLower.contains("некротический") || cleanLower.contains("necrotic") || cleanLower.contains("некротическому")) element = "necrotic";
            else if (cleanLower.contains("кислота") || cleanLower.contains("acid") || cleanLower.contains("кислоте")) element = "acid";
            return net.minecraft.network.chat.Component.translatable("racial_feature_desc.dndmod.resistance_" + element).getString();
        }
        if (cleanLower.startsWith("оружие дыхания") || cleanLower.startsWith("breath weapon")) {
            return net.minecraft.network.chat.Component.translatable("racial_feature_desc.dndmod.breath_weapon").getString();
        }

        // Try to match ClassFeatureType
        for (com.dndmod.dndmod.character.ClassFeatureType type : com.dndmod.dndmod.character.ClassFeatureType.values()) {
            String ruName = type.getDisplayNameRu();
            String enName = net.minecraft.network.chat.Component.translatable("feature.dndmod." + type.getId()).getString();
            if (cleanOriginal.equalsIgnoreCase(ruName) || cleanOriginal.equalsIgnoreCase(enName) ||
                clean.equalsIgnoreCase(ruName) || clean.equalsIgnoreCase(enName)) {
                return net.minecraft.network.chat.Component.translatable("feature_desc.dndmod." + type.getId()).getString();
            }
        }

        // Try to match FightingStyle
        for (com.dndmod.dndmod.character.FightingStyle style : com.dndmod.dndmod.character.FightingStyle.values()) {
            String ruName = switch (style) {
                case NONE -> "Нет";
                case DUELIST -> "Дуэлянт";
                case PROTECTION -> "Защита";
                case DEFENSE -> "Оборона";
                case GREAT_WEAPON_FIGHTING -> "Сражение большим оружием";
                case TWO_WEAPON_FIGHTING -> "Сражение двумя оружиями";
                case ARCHERY -> "Стрельба";
            };
            String enName = net.minecraft.network.chat.Component.translatable("fighting_style.dndmod." + style.getId()).getString();
            if (clean.equalsIgnoreCase(ruName) || clean.equalsIgnoreCase(enName)) {
                return net.minecraft.network.chat.Component.translatable("fighting_style_desc.dndmod." + style.getId()).getString();
            }
        }

        // Try to match subclass options
        String[] optIds = {"horde_breaker", "giant_slayer", "colossus_slayer", "multiattack_defense", "escape_the_horde", "steel_will", "beast_companion_wolf", "beast_companion_phantom", "totem_spirit_bear", "totem_spirit_eagle", "totem_spirit_wolf", "aspect_bear", "aspect_eagle", "aspect_wolf", "aspect_elk", "aspect_tiger"};
        for (String optId : optIds) {
            String ruName = switch (optId) {
                case "horde_breaker" -> "Сокрушитель орд";
                case "giant_slayer" -> "Убийца великанов";
                case "colossus_slayer" -> "Убийца колоссов";
                case "multiattack_defense" -> "Защита от мультиатаки";
                case "escape_the_horde" -> "Побег от орды";
                case "steel_will" -> "Стальная воля";
                case "beast_companion_wolf" -> "Волк-спутник";
                case "beast_companion_phantom" -> "Фантом-спутник";
                case "totem_spirit_bear" -> "Дух Медведя";
                case "totem_spirit_eagle" -> "Дух Орла";
                case "totem_spirit_wolf" -> "Дух Волка";
                case "aspect_bear" -> "Аспект Медведя";
                case "aspect_eagle" -> "Аспект Орла";
                case "aspect_wolf" -> "Аспект Волка";
                case "aspect_elk" -> "Аспект Лося";
                case "aspect_tiger" -> "Аспект Тигра";
                default -> "";
            };
            String enName = net.minecraft.network.chat.Component.translatable("subclass_option.dndmod." + optId).getString();
            if (clean.equalsIgnoreCase(ruName) || clean.equalsIgnoreCase(enName)) {
                return net.minecraft.network.chat.Component.translatable("subclass_option_desc.dndmod." + optId).getString();
            }
        }

        // Try to match racial features
        String[] racialIds = {"darkvision", "keen_senses", "superior_darkvision", "sunlight_sensitivity", "drow_magic", "drow_weapon_training", "speak_with_small_beasts", "natural_illusionist", "gnome_cunning", "tinker", "dwarven_tool_proficiency", "dwarven_resilience", "dwarven_armor_training", "dwarven_toughness", "dragon_breath", "elemental_resistance", "relentless_endurance", "savage_attacks", "menacing", "lucky", "brave", "halfling_nimbleness", "stout_resilience", "naturally_stealthy", "fey_ancestry", "skill_versatility", "infernal_legacy", "hellish_resistance", "cantrip", "elf_weapon_training", "fleet_of_foot", "mask_of_the_wild", "no_additional_features"};
        for (String rid : racialIds) {
            String ruName = switch (rid) {
                case "darkvision" -> "Тёмное зрение";
                case "keen_senses" -> "Обострённые чувства";
                case "superior_darkvision" -> "Превосходное тёмное зрение";
                case "sunlight_sensitivity" -> "Чувствительность к солнцу";
                case "drow_magic" -> "Магия дроу";
                case "drow_weapon_training" -> "Владение оружием дроу";
                case "speak_with_small_beasts" -> "Общение с маленькими зверями";
                case "natural_illusionist" -> "Природная иллюзия (будет скоро)";
                case "gnome_cunning" -> "Гномья хитрость";
                case "tinker" -> "Ремесленник";
                case "dwarven_tool_proficiency" -> "Владение инструментами (Кузнец)";
                case "dwarven_resilience" -> "Дварфийская устойчивость";
                case "dwarven_armor_training" -> "Владение доспехами дварфов";
                case "dwarven_toughness" -> "Дварфская выносливость (+1 к макс. ХП за уровень)";
                case "dragon_breath" -> "Оружие дыхания";
                case "elemental_resistance" -> "Сопротивление стихии";
                case "relentless_endurance" -> "Непоколебимая стойкость";
                case "savage_attacks" -> "Яростные атаки";
                case "menacing" -> "Угрожающий вид";
                case "lucky" -> "Везучий";
                case "brave" -> "Храбрый";
                case "halfling_nimbleness" -> "Проворство полуросликов";
                case "stout_resilience" -> "Устойчивость коренастых";
                case "naturally_stealthy" -> "Естественная скрытность";
                case "fey_ancestry" -> "Наследие фей";
                case "skill_versatility" -> "Универсальность навыков";
                case "infernal_legacy" -> "Инфернальное наследие";
                case "hellish_resistance" -> "Адское сопротивление";
                case "cantrip" -> "Фокус";
                case "elf_weapon_training" -> "Эльфийское оружие";
                case "fleet_of_foot" -> "Быстроногий (+17% скорости)";
                case "mask_of_the_wild" -> "Маскировка в дикой природе";
                case "no_additional_features" -> "Дополнительных особенностей нет";
                default -> "";
            };
            String enName = net.minecraft.network.chat.Component.translatable("racial_feature.dndmod." + rid).getString();
            if (clean.equalsIgnoreCase(ruName) || clean.equalsIgnoreCase(enName)) {
                return net.minecraft.network.chat.Component.translatable("racial_feature_desc.dndmod." + rid).getString();
            }
        }

        String desc = DESCRIPTIONS.get(clean);
        if (desc != null) {
            return desc;
        }
        return null;
    }
}

