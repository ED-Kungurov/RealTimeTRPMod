package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.weapon.WeaponProperties;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import com.dndmod.dndmod.weapon.WeaponTrait;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/**
 * Подключает отображение характеристик оружия в подсказках предметов (tooltips) в инвентаре.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class WeaponTooltipHandler {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().isEmpty()) return;

        ItemStack stack = event.getItemStack();
        // БАГФИКС: Строка «Тип урона» в тултипе оружия выдавала скрытые стихийные чары (Огонь, Молния, Яд, Излучение).
        // ПРИЧИНА: WeaponTooltipHandler вызывал боевой DamageType.getItemDamageType без фильтрации по раскрытым чарам.
        DamageType damageType = DamageType.getRevealedItemDamageType(stack);
        WeaponProperties properties = WeaponStatsRegistry.getStats(stack.getItem());
        List<Component> tooltip = event.getToolTip();

        if (properties != null) {
            // Пустая строка для отделения от стандартного описания
            tooltip.add(Component.empty());

            // Заголовок D&D характеристик
            tooltip.add(Component.translatable("tooltip.dndmod.weapon_properties_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

            com.dndmod.dndmod.item.WeaponRegistry.WeaponCategory cat = com.dndmod.dndmod.item.WeaponRegistry.getWeaponCategory(stack.getItem());
            if (cat != com.dndmod.dndmod.item.WeaponRegistry.WeaponCategory.NONE) {
                String catKey = cat == com.dndmod.dndmod.item.WeaponRegistry.WeaponCategory.SIMPLE ? 
                        "tooltip.dndmod.weapon_category.simple" : "tooltip.dndmod.weapon_category.martial";
                tooltip.add(Component.translatable("tooltip.dndmod.weapon_category").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(catKey).withStyle(ChatFormatting.WHITE)));
            }

            // Вывод урона
            if (properties.hasTrait(WeaponTrait.VERSATILE) && properties.getAlternativeDamage() != null) {
                tooltip.add(Component.translatable("tooltip.dndmod.primary_damage").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(properties.getPrimaryDamage().getRawFormula()).withStyle(ChatFormatting.WHITE)));
                tooltip.add(Component.translatable("tooltip.dndmod.alternative_damage").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(properties.getAlternativeDamage().getRawFormula()).withStyle(ChatFormatting.WHITE)));
            } else {
                tooltip.add(Component.translatable("tooltip.dndmod.damage").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(properties.getPrimaryDamage().getRawFormula()).withStyle(ChatFormatting.WHITE)));
            }

            // Вывод типа урона
            tooltip.add(Component.translatable("tooltip.dndmod.damage_type_label").withStyle(ChatFormatting.GRAY)
                     .append(Component.translatable(damageType.getTranslationKey()).withStyle(ChatFormatting.WHITE)));

            // Вывод особенностей
            // ФИКС БАГА: Свойства оружия в тултипе выводились на русском языке даже на английском клиенте.
            // ПРИЧИНА СБОЯ: Формирование строки через StringBuilder и trait.getDisplayName() + Component.literal(...)
            // вместо переводимых компонентов Component.translatable(...).
            if (!properties.getTraits().isEmpty()) {
                net.minecraft.network.chat.MutableComponent traitsLine = Component.translatable("tooltip.dndmod.traits")
                        .withStyle(ChatFormatting.GRAY);
                int count = 0;
                for (WeaponTrait trait : properties.getTraits()) {
                    if (count > 0) {
                        traitsLine.append(Component.literal(", ").withStyle(ChatFormatting.GREEN));
                    }
                    traitsLine.append(trait.getDisplayNameComponent().withStyle(ChatFormatting.GREEN));
                    count++;
                }
                tooltip.add(traitsLine);
            }
        } else if (DamageType.canDealDamage(stack)) {
            // Generic item that can deal damage, but not a registered weapon
            tooltip.add(Component.translatable("tooltip.dndmod.damage_type_generic", Component.translatable(damageType.getTranslationKey())).withStyle(ChatFormatting.GRAY));
        }
    }
}
