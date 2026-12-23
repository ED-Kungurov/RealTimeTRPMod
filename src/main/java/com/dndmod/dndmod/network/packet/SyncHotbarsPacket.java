package com.dndmod.dndmod.network.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.ArrayList;
import java.util.List;

public record SyncHotbarsPacket(List<ItemStack> layout1Items, List<ItemStack> layout2Items) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_hotbars");
    public static final Type<SyncHotbarsPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncHotbarsPacket> CODEC = StreamCodec.of(
            SyncHotbarsPacket::encode,
            SyncHotbarsPacket::decode
    );

    private static void encode(RegistryFriendlyByteBuf buf, SyncHotbarsPacket p) {
        buf.writeInt(p.layout1Items.size());
        for (ItemStack stack : p.layout1Items) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
        }
        buf.writeInt(p.layout2Items.size());
        for (ItemStack stack : p.layout2Items) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
        }
    }

    private static SyncHotbarsPacket decode(RegistryFriendlyByteBuf buf) {
        int size1 = buf.readInt();
        List<ItemStack> list1 = new ArrayList<>(size1);
        for (int i = 0; i < size1; i++) {
            list1.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
        }
        int size2 = buf.readInt();
        List<ItemStack> list2 = new ArrayList<>(size2);
        for (int i = 0; i < size2; i++) {
            list2.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
        }
        return new SyncHotbarsPacket(list1, list2);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncHotbarsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
