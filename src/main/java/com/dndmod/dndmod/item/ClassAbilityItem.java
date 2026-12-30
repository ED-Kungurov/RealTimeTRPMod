package com.dndmod.dndmod.item;

import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * ФИКС БАГА: Невозможность найти классовые способности в строке поиска креативного меню.
 * ПРИЧИНА БАГА: Способности классов регистрировались как обычные предметы Item без переопределения getName(ItemStack).
 * Поисковый индекс креативного инвентаря строится по имени, возвращаемому методом getName(), из-за чего
 * все способности индексировались под базовым нелокализованным именем "item.dndmod.class_ability" и не находились по названиям.
 * РЕШЕНИЕ: Переопределен метод getName(ItemStack), возвращающий локализованное название конкретной способности
 * на основе NBT-данных ("AbilityId" / "SpellId").
 */
public class ClassAbilityItem extends Item {
    public ClassAbilityItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
        if (abilityId.isEmpty() && customData != null) {
            abilityId = customData.copyTag().getString("SpellId");
        }
        if (!abilityId.isEmpty()) {
            Spell spell = SpellRegistry.getSpell(abilityId);
            if (spell != null) {
                // ФИКС БАГА: Для data-driven способностей (например, dragon_breath_*) без ключа в lang-файлах
                // справа снизу и в инвентаре отображался сырой системный ключ "spell.dndmod.dragon_breath_fire_cone".
                // РЕШЕНИЕ: Используем перевод, если ключ есть в текущем языке, иначе fallback на spell.getName().
                String langKey = "spell.dndmod." + abilityId;
                if (net.minecraft.locale.Language.getInstance().has(langKey)) {
                    return Component.translatable(langKey);
                }
                return Component.literal(spell.getName());
            }
        }
        return super.getName(stack);
    }
}
