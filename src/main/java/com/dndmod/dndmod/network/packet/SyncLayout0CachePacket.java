package com.dndmod.dndmod.network.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.ArrayList;
import java.util.List;

public record SyncLayout0CachePacket(List<ItemStack> items) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_layout0_cache");
    public static final Type<SyncLayout0CachePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncLayout0CachePacket> CODEC = StreamCodec.of(
            SyncLayout0CachePacket::encode,
            SyncLayout0CachePacket::decode
    );

    private static void encode(RegistryFriendlyByteBuf buf, SyncLayout0CachePacket p) {
        buf.writeInt(p.items.size());
        for (ItemStack stack : p.items) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
        }
    }

    private static SyncLayout0CachePacket decode(RegistryFriendlyByteBuf buf) {
        int size = buf.readInt();
        List<ItemStack> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
        }
        return new SyncLayout0CachePacket(list);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncLayout0CachePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
