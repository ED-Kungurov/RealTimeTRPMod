package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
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
        
        String code = Minecraft.getInstance().getLanguageManager().getSelected();
        boolean isRussian = code.equals("ru_ru");

        if (stack.is(ModItems.BRILLIANT_DUST.get())) {
            if (isRussian) {
                tooltip.add(Component.literal("Стоимость: 100 и.").withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.literal("Cost: 100 e").withStyle(ChatFormatting.GOLD));
            }
        } else if (stack.is(Items.EMERALD)) {
            if (isRussian) {
                tooltip.add(Component.literal("Стоимость: 1 и.").withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.literal("Cost: 1 e").withStyle(ChatFormatting.GOLD));
            }
        } else if (stack.is(Items.DIAMOND)) {
            if (isRussian) {
                tooltip.add(Component.literal("Стоимость: 10 и.").withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.literal("Cost: 10 e").withStyle(ChatFormatting.GOLD));
            }
        } else if (stack.is(Items.AMETHYST_SHARD)) {
            if (isRussian) {
                tooltip.add(Component.literal("Стоимость: 1 ик.").withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.literal("Cost: 1 en").withStyle(ChatFormatting.GOLD));
            }
        }
    }
}
