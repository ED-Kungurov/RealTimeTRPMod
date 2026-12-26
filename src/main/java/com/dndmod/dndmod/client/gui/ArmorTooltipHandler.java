package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.ArmorRegistry;
import com.dndmod.dndmod.item.ArmorType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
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
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        Item item = stack.getItem();
        ArmorType type = ArmorRegistry.getArmorType(item);
        if (type == ArmorType.NONE) return;

        List<Component> tooltip = event.getToolTip();
        tooltip.add(Component.empty());
        tooltip.add(Component.translatable("tooltip.dndmod.armor_properties_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

        if (type == ArmorType.SHIELD) {
            tooltip.add(Component.translatable("tooltip.dndmod.armor_type").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(type.getDisplayName()).withStyle(ChatFormatting.WHITE)));
            tooltip.add(Component.translatable("tooltip.dndmod.shield_ac_bonus").withStyle(ChatFormatting.AQUA));
            return;
        }

        if (!ArmorRegistry.isWearableArmor(item) || !(item instanceof ArmorItem armorItem)) {
            return;
        }

        String typeKey = switch (type) {
            case LIGHT -> "light";
            case MEDIUM -> "medium";
            case HEAVY -> "heavy";
            default -> "light";
        };

        tooltip.add(Component.translatable("tooltip.dndmod.armor_type_with_dex." + typeKey, type.getDisplayName())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.dndmod.armor_full_set." + typeKey, ArmorRegistry.getFullSetBaseAc(item))
                .withStyle(ChatFormatting.AQUA));

        EquipmentSlot slot = armorItem.getEquipmentSlot();
        String slotKey = switch (slot) {
            case HEAD -> "tooltip.dndmod.armor_slot_head";
            case CHEST -> "tooltip.dndmod.armor_slot_chest";
            case LEGS -> "tooltip.dndmod.armor_slot_legs";
            case FEET -> "tooltip.dndmod.armor_slot_feet";
            default -> null;
        };
        if (slotKey != null) {
            tooltip.add(Component.translatable(slotKey).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
