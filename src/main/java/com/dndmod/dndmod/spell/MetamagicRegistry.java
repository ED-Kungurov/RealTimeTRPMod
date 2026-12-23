package com.dndmod.dndmod.spell;

import java.util.*;

public class MetamagicRegistry {

    public record MetamagicInfo(
        String id,
        String nameRu,
        String nameEn,
        int baseCost,
        String descRu,
        String descEn
    ) {}

    private static final Map<String, MetamagicInfo> METAMAGICS = new LinkedHashMap<>();

    static {
        register(new MetamagicInfo("careful_spell", "Аккуратное заклинание", "Careful Spell", 1,
            "Когда вы накладываете заклинание со спасброском, мирные и нейтральные сущности, а также союзники автоматически преуспевают в нем.",
            "When you cast a spell that forces creatures to make a saving throw, specified allies and peaceful targets automatically succeed."));
        register(new MetamagicInfo("distant_spell", "Далёкое заклинание", "Distant Spell", 1,
            "Дальность заклинания (если не касание и не на себя) увеличивается в 2 раза.",
            "Increases the range of the spell (if not self/touch) by 2x."));
        register(new MetamagicInfo("heightened_spell", "Непреодолимое заклинание", "Heightened Spell", 3,
            "Существа совершают спасбросок от этого заклинания с помехой.",
            "Target creatures roll their saving throw against this spell with disadvantage."));
        register(new MetamagicInfo("subtle_spell", "Неуловимое заклинание", "Subtle Spell", 1,
            "Заклинание накладывается без необходимости вербального или соматического компонентов.",
            "Cast a spell without needing verbal or somatic components."));
        register(new MetamagicInfo("extended_spell", "Продлённое заклинание", "Extended Spell", 1,
            "Длительность эффектов заклинания от 1 минуты увеличивается в 2 раза.",
            "Doubles the duration of a spell effect that lasts 1 minute or longer."));
        register(new MetamagicInfo("twinned_spell", "Удвоенное заклинание", "Twinned Spell", 1,
            "Позволяет нацелить одиночное заклинание (без AoE) на вторую цель в пределах дальности. Стоимость равна уровню заклинания (1 для заговорв).",
            "Targets a second creature within range for a single-target non-self spell. Cost equals spell level (1 for cantrips)."));
        register(new MetamagicInfo("empowered_spell", "Усиленное заклинание", "Empowered Spell", 1,
            "Перебрасывает наименьшие кости урона в количестве модификатора Харизмы (мин. 1) с выбором наибольших значений.",
            "Reroll up to Charisma modifier lowest damage dice, choosing the higher values."));
        register(new MetamagicInfo("quickened_spell", "Ускоренное заклинание", "Quickened Spell", 2,
            "Заклинание со временем '1 действие' накладывается как бонусное действие (вызывает перезарядку хотбара Z).",
            "Cast a 1-action spell as a bonus action (triggers Layout Z cooldown)."));
    }

    private static void register(MetamagicInfo info) {
        METAMAGICS.put(info.id(), info);
    }

    public static MetamagicInfo getInfo(String id) {
        return METAMAGICS.get(id);
    }

    public static Collection<MetamagicInfo> getAll() {
        return METAMAGICS.values();
    }

    public static boolean isMetamagic(String id) {
        return METAMAGICS.containsKey(id);
    }
}
