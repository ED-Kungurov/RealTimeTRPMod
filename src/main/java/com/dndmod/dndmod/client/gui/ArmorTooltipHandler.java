package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.ArmorRegistry;
import com.dndmod.dndmod.item.ArmorType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ArmorTooltipHandler {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().isEmpty()) return;

        ItemStack stack = event.getItemStack();
        ArmorType type = ArmorRegistry.getArmorType(stack.getItem());
        List<Component> tooltip = event.getToolTip();

        if (type != ArmorType.NONE) {
            tooltip.add(Component.empty());
            tooltip.add(Component.translatable("tooltip.dndmod.armor_properties_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("tooltip.dndmod.armor_type").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(type.getDisplayName()).withStyle(ChatFormatting.WHITE)));
        }
    }
}
