package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncResistanceEffectTypePacket(String effectType) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_resistance_effect_type");
    public static final Type<SyncResistanceEffectTypePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncResistanceEffectTypePacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            SyncResistanceEffectTypePacket::effectType,
            SyncResistanceEffectTypePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncResistanceEffectTypePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
