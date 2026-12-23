package com.dndmod.dndmod.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * ФИКС БАГА: Невозможность найти боевые приемы в строке поиска креативного меню.
 * ПРИЧИНА БАГА: Боевые приемы регистрировались как обычные предметы Item без переопределения getName(ItemStack).
 * Поисковый индекс креативного инвентаря строится по имени, возвращаемому методом getName(), из-за чего
 * все приемы индексировались под базовым нелокализованным именем "item.dndmod.battle_maneuver" и не находились по названиям приемов.
 * РЕШЕНИЕ: Переопределен метод getName(ItemStack), возвращающий локализованное название конкретного приема
 * на основе NBT-данных ("ManeuverId").
 */
public class BattleManeuverItem extends Item {
    public BattleManeuverItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        String maneuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
        if (!maneuverId.isEmpty()) {
            com.dndmod.dndmod.spell.Maneuver maneuver = com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(maneuverId);
            if (maneuver instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver dd) {
                return Component.literal(dd.getName());
            }
            return Component.translatable("spell.dndmod." + maneuverId);
        }
        return super.getName(stack);
    }
}
