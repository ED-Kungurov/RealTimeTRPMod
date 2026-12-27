package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ValueTooltipHandler {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().isEmpty()) return;

        ItemStack stack = event.getItemStack();
        List<Component> tooltip = event.getToolTip();

        // БАГФИКС: Тултипы стоимости использовали ручную ветку if (isRussian) с Component.literal.
        // ПРИЧИНА: Отсутствовали ключи в lang JSON. РЕШЕНИЕ: Перевод через Component.translatable.
        if (stack.is(ModItems.BRILLIANT_DUST.get())) {
            tooltip.add(Component.translatable("tooltip.dndmod.value.brilliant_dust").withStyle(ChatFormatting.GOLD));
        } else if (stack.is(Items.EMERALD)) {
            tooltip.add(Component.translatable("tooltip.dndmod.value.emerald").withStyle(ChatFormatting.GOLD));
        } else if (stack.is(Items.DIAMOND)) {
            tooltip.add(Component.translatable("tooltip.dndmod.value.diamond").withStyle(ChatFormatting.GOLD));
        } else if (stack.is(Items.AMETHYST_SHARD)) {
            tooltip.add(Component.translatable("tooltip.dndmod.value.amethyst").withStyle(ChatFormatting.GOLD));
        }
    }
}
