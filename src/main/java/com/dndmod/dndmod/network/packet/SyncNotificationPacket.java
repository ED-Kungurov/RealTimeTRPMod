package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncNotificationPacket(String text, String iconId) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_notification");
    public static final Type<SyncNotificationPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncNotificationPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeUtf(p.text());
                b.writeUtf(p.iconId());
            },
            b -> new SyncNotificationPacket(b.readUtf(), b.readUtf())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncNotificationPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
