package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class EnchantmentTooltipHandler {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().isEmpty())
            return;

        ItemStack stack = event.getItemStack();
        List<Component> tooltip = event.getToolTip();

        if (stack.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) {
            ItemEnchantments storedEnchants = stack
                    .get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);
            addBookEnchants(stack, storedEnchants, tooltip);
        } else {
            ItemEnchantments enchants = stack.getEnchantments();
            addNormalItemEnchants(stack, enchants, tooltip);
        }
    }

    private static void addBookEnchants(ItemStack stack, ItemEnchantments enchants, List<Component> tooltip) {
        if (enchants == null || enchants.isEmpty())
            return;
        for (Holder<Enchantment> holder : enchants.keySet()) {
            // БАГФИКС: Кастомные описания зачарований на книгах раскрывали нераскрытые чары в обход системы опознавания.
            // ПРИЧИНА: Обработчик читал все записи из STORED_ENCHANTMENTS без проверки ItemIdentificationManager.isEnchantmentRevealed.
            if (!com.dndmod.dndmod.item.ItemIdentificationManager.isEnchantmentRevealed(stack, holder)) {
                continue;
            }
            int level = enchants.getLevel(holder);
            if (holder.is(Enchantments.BANE_OF_ARTHROPODS)) {
                tooltip.add(Component.translatable("enchantment.dndmod.description.bane_of_arthropods." + level)
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else if (holder.is(Enchantments.BREACH)) {
                tooltip.add(Component.translatable("enchantment.dndmod.description.breach." + level)
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else if (holder.is(Enchantments.CHANNELING)) {
                tooltip.add(Component.translatable("enchantment.dndmod.description.channeling." + level)
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else if (holder.is(Enchantments.DENSITY)) {
                tooltip.add(Component.translatable("enchantment.dndmod.description.density." + level)
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else if (holder.is(Enchantments.FIRE_ASPECT)) {
                tooltip.add(Component.translatable("enchantment.dndmod.description.fire_aspect." + level)
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else if (holder.is(Enchantments.FLAME)) {
                tooltip.add(Component.translatable("enchantment.dndmod.description.flame." + level)
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else if (holder.is(Enchantments.FORTUNE)) {
                int tooltipLevel = Math.min(level, 3);
                if (tooltipLevel >= 1) {
                    tooltip.add(Component.translatable("enchantment.dndmod.description.fortune." + tooltipLevel)
                            .withStyle(ChatFormatting.DARK_GREEN));
                }
            } else if (holder.is(Enchantments.IMPALING)) {
                int tooltipLevel = Math.min(level, 5);
                if (tooltipLevel >= 1) {
                    tooltip.add(Component.translatable("enchantment.dndmod.description.impaling." + tooltipLevel)
                            .withStyle(ChatFormatting.DARK_GREEN));
                }
            } else if (holder.is(Enchantments.PIERCING)) {
                int tooltipLevel = Math.min(level, 4);
                if (tooltipLevel >= 1) {
                    tooltip.add(Component.translatable("enchantment.dndmod.description.piercing." + tooltipLevel)
                            .withStyle(ChatFormatting.DARK_GREEN));
                }
            } else if (holder.is(Enchantments.POWER)) {
                int tooltipLevel = Math.min(level, 5);
                if (tooltipLevel >= 1) {
                    tooltip.add(Component.translatable("enchantment.dndmod.description.power." + tooltipLevel)
                            .withStyle(ChatFormatting.DARK_GREEN));
                }
            } else if (holder.is(Enchantments.QUICK_CHARGE)) {
                int tooltipLevel = Math.min(level, 3);
                if (tooltipLevel >= 1) {
                    tooltip.add(Component.translatable("enchantment.dndmod.description.quick_charge." + tooltipLevel)
                            .withStyle(ChatFormatting.DARK_GREEN));
                }
            } else if (holder.is(Enchantments.SHARPNESS)) {
                int tooltipLevel = Math.min(level, 5);
                if (tooltipLevel >= 1) {
                    tooltip.add(Component.translatable("enchantment.dndmod.description.sharpness." + tooltipLevel)
                            .withStyle(ChatFormatting.DARK_GREEN));
                }
            } else if (holder.is(Enchantments.SMITE)) {
                int tooltipLevel = Math.min(level, 5);
                if (tooltipLevel >= 1) {
                    tooltip.add(Component.translatable("enchantment.dndmod.description.smite." + tooltipLevel)
                            .withStyle(ChatFormatting.DARK_GREEN));
                }
            }
        }
    }

    private static void addNormalItemEnchants(ItemStack stack, ItemEnchantments enchants, List<Component> tooltip) {
        if (enchants == null || enchants.isEmpty())
            return;
        boolean hasPoison = false;
        boolean hasLightning = false;
        boolean hasFire = false;
        boolean hasRadiant = false;

        for (Holder<Enchantment> holder : enchants.keySet()) {
            // БАГФИКС: Подсказки стихийного урона раскрывали нераскрытые чары на оружии.
            // ПРИЧИНА: Обработчик перебирал все чары предмета без проверки ItemIdentificationManager.isEnchantmentRevealed.
            if (!com.dndmod.dndmod.item.ItemIdentificationManager.isEnchantmentRevealed(stack, holder)) {
                continue;
            }
            if (holder.is(Enchantments.BANE_OF_ARTHROPODS)) {
                hasPoison = true;
            } else if (holder.is(Enchantments.CHANNELING)) {
                hasLightning = true;
            } else if (holder.is(Enchantments.FIRE_ASPECT) || holder.is(Enchantments.FLAME)) {
                hasFire = true;
            } else if (holder.is(Enchantments.SMITE)) {
                hasRadiant = true;
            }
        }

        if (hasPoison) {
            tooltip.add(Component
                    .translatable("tooltip.dndmod.damage_type", Component.translatable("damage_type.dndmod.poison"))
                    .withStyle(ChatFormatting.GOLD));
        }
        if (hasLightning) {
            tooltip.add(Component
                    .translatable("tooltip.dndmod.damage_type", Component.translatable("damage_type.dndmod.lightning"))
                    .withStyle(ChatFormatting.GOLD));
        }
        if (hasFire) {
            tooltip.add(Component
                    .translatable("tooltip.dndmod.damage_type", Component.translatable("damage_type.dndmod.fire"))
                    .withStyle(ChatFormatting.GOLD));
        }
        if (hasRadiant) {
            tooltip.add(Component
                    .translatable("tooltip.dndmod.damage_type", Component.translatable("damage_type.dndmod.radiant"))
                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
