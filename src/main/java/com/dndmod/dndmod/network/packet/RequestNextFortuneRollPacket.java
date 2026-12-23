package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RequestNextFortuneRollPacket() implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "request_next_fortune_roll");
    public static final Type<RequestNextFortuneRollPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, RequestNextFortuneRollPacket> CODEC = StreamCodec.of(
            (b, p) -> {},
            b -> new RequestNextFortuneRollPacket()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RequestNextFortuneRollPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                com.dndmod.dndmod.event.ModEvents.handleFortuneNextRoll(player);
            }
        });
    }
}
