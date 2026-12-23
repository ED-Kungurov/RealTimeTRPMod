package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CreeperSwellPacket(int swell) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "creeper_swell");
    public static final Type<CreeperSwellPacket> TYPE = new Type<>(ID);
    
    public static final StreamCodec<FriendlyByteBuf, CreeperSwellPacket> CODEC = StreamCodec.of(
            (buf, packet) -> buf.writeInt(packet.swell),
            buf -> new CreeperSwellPacket(buf.readInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CreeperSwellPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && "creeper".equals(player.getPersistentData().getString("ActiveWildShape"))) {
                int clamped = Math.clamp(packet.swell(), 0, 30);
                player.getPersistentData().putInt("CreeperSwell", clamped);
            }
        });
    }
}
