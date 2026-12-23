package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CombatLogPacket(String entry) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "combat_log");
    public static final Type<CombatLogPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, CombatLogPacket> CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeUtf(p.entry),
                    buf -> new CombatLogPacket(buf.readUtf())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CombatLogPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
