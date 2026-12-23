package com.dndmod.dndmod.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * ФИКС БАГА: Невозможность найти метамагические способности в строке поиска креативного меню.
 * ПРИЧИНА БАГА: Метамагия регистрировалась как обычные предметы Item без переопределения getName(ItemStack).
 * Поисковый индекс креативного инвентаря строится по имени, возвращаемому методом getName(), из-за чего
 * все способности индексировались под базовым нелокализованным именем "item.dndmod.metamagic_ability" и не находились по названиям.
 * РЕШЕНИЕ: Переопределен метод getName(ItemStack), возвращающий локализованное название конкретной метамагии
 * на основе NBT-данных ("AbilityId").
 */
public class MetamagicAbilityItem extends Item {
    public MetamagicAbilityItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
        if (!abilityId.isEmpty()) {
            return Component.translatable("spell.dndmod." + abilityId);
        }
        return super.getName(stack);
    }
}
