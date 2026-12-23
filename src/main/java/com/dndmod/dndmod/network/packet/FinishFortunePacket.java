package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FinishFortunePacket() implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "finish_fortune");
    public static final Type<FinishFortunePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, FinishFortunePacket> CODEC = StreamCodec.of(
            (b, p) -> {},
            b -> new FinishFortunePacket()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FinishFortunePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                com.dndmod.dndmod.event.ModEvents.handleFortuneFinish(player);
            }
        });
    }
}
