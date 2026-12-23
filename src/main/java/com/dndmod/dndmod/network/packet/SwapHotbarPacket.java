package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SwapHotbarPacket(int targetLayout) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "swap_hotbar");
    public static final Type<SwapHotbarPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SwapHotbarPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SwapHotbarPacket::targetLayout,
            SwapHotbarPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SwapHotbarPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                ModEvents.swapHotbarLayout(player, packet.targetLayout());
            }
        });
    }
}
