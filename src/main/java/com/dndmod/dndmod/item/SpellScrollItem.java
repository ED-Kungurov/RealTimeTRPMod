package com.dndmod.dndmod.item;

import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * ФИКС БАГА: Невозможность найти свитки заклинаний (включая Терновый кнут) в строке поиска креативного меню.
 * ПРИЧИНА БАГА: Свитки заклинаний регистрировались как обычные предметы Item без переопределения getName(ItemStack).
 * Поисковый индекс креативного инвентаря строится по имени, возвращаемому методом getName(), из-за чего
 * все свитки индексировались под базовым нелокализованным именем "item.dndmod.spell_scroll" и не находились по названиям заклинаний.
 * РЕШЕНИЕ: Переопределен метод getName(ItemStack), возвращающий форматированное локализованное название свитка
 * с именем конкретного заклинания на основе NBT-данных ("SpellId").
 */
public class SpellScrollItem extends Item {
    public SpellScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        String spellId = (customData != null) ? customData.copyTag().getString("SpellId") : "";
        if (!spellId.isEmpty()) {
            Spell spell = SpellRegistry.getSpell(spellId);
            if (spell != null) {
                // Убрано слово «Свиток» / «Scroll of» из названий предметов заклинаний на хотбаре.
                if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell) {
                    return Component.literal(spell.getName());
                }
                return Component.translatable("spell.dndmod." + spellId);
            }
        }
        return super.getName(stack);
    }
}
