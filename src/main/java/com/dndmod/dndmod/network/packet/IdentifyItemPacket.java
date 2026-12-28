package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.item.ItemIdentificationManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S-пакет запроса на изучение/опознавание предмета в слоте (удержание W).
 */
public record IdentifyItemPacket(int containerId, int slotIndex, boolean isPlayerInventorySlot) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "identify_item");
    public static final Type<IdentifyItemPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, IdentifyItemPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, IdentifyItemPacket::containerId,
            ByteBufCodecs.VAR_INT, IdentifyItemPacket::slotIndex,
            ByteBufCodecs.BOOL, IdentifyItemPacket::isPlayerInventorySlot,
            IdentifyItemPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(IdentifyItemPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (packet.isPlayerInventorySlot()) {
                int idx = packet.slotIndex();
                if (idx < 0 || idx >= player.getInventory().getContainerSize()) {
                    return;
                }
                ItemStack stack = player.getInventory().getItem(idx);
                if (!stack.isEmpty() && ItemIdentificationManager.attemptIdentify(player, stack)) {
                    player.getInventory().setChanged();
                    player.inventoryMenu.broadcastChanges();
                    if (player.containerMenu != null && player.containerMenu != player.inventoryMenu) {
                        player.containerMenu.broadcastChanges();
                    }
                }
            } else {
                if (player.containerMenu == null || player.containerMenu.containerId != packet.containerId()) {
                    return;
                }
                int idx = packet.slotIndex();
                if (idx < 0 || idx >= player.containerMenu.slots.size()) {
                    return;
                }
                Slot slot = player.containerMenu.slots.get(idx);
                if (slot == null || slot instanceof ResultSlot || slot instanceof MerchantResultSlot) {
                    return;
                }
                ItemStack stack = slot.getItem();
                if (!stack.isEmpty() && ItemIdentificationManager.attemptIdentify(player, stack)) {
                    slot.setChanged();
                    player.containerMenu.broadcastChanges();
                    player.inventoryMenu.broadcastChanges();
                }
            }
        });
    }
}
