package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncActiveMetamagicPacket(String activeMetamagic, long expiryTick) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_active_metamagic");
    public static final Type<SyncActiveMetamagicPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncActiveMetamagicPacket> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeUtf(packet.activeMetamagic);
                buf.writeLong(packet.expiryTick);
            },
            buf -> new SyncActiveMetamagicPacket(buf.readUtf(), buf.readLong())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncActiveMetamagicPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.setActiveMetamagic(packet.activeMetamagic(), packet.expiryTick()));
    }
}
