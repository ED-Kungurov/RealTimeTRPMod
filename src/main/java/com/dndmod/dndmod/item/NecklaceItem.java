package com.dndmod.dndmod.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.Slot;

public class NecklaceItem extends Item {
    public NecklaceItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.containerMenu != null && player.containerMenu.slots.size() > 48) {
            Slot slot = player.containerMenu.slots.get(48);
            if (slot != null && !slot.hasItem()) {
                if (!level.isClientSide()) {
                    ItemStack toEquip = stack.copy();
                    toEquip.setCount(1);
                    slot.set(toEquip);
                    stack.shrink(1);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.0F);
                } else {
                    ItemStack toEquip = stack.copy();
                    toEquip.setCount(1);
                    slot.set(toEquip);
                    stack.shrink(1);
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            }
        }
        return InteractionResultHolder.pass(stack);
    }
}
