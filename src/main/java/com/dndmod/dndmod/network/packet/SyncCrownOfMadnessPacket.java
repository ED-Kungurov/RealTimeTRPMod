package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncCrownOfMadnessPacket(int entityId, int ticks, String casterUuid) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_crown_of_madness");
    public static final Type<SyncCrownOfMadnessPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncCrownOfMadnessPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SyncCrownOfMadnessPacket::entityId,
            ByteBufCodecs.VAR_INT,
            SyncCrownOfMadnessPacket::ticks,
            ByteBufCodecs.STRING_UTF8,
            SyncCrownOfMadnessPacket::casterUuid,
            SyncCrownOfMadnessPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncCrownOfMadnessPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
