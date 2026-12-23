package com.dndmod.dndmod.item;

import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.network.packet.SyncHotbarsPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;

public class SpellbookItem extends Item {
    public SpellbookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            // Get layout 1 (Action) and layout 2 (Bonus) items
            List<ItemStack> layout1 = ModEvents.getLayoutItems(sp, 1);
            List<ItemStack> layout2 = ModEvents.getLayoutItems(sp, 2);
            // Sync to client
            PacketDistributor.sendToPlayer(sp, new SyncHotbarsPacket(layout1, layout2));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
