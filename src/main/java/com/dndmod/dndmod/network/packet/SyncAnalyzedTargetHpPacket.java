package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncAnalyzedTargetHpPacket(int entityId, float currentHp, float maxHp, float tempHp) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_analyzed_target_hp");
    public static final Type<SyncAnalyzedTargetHpPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncAnalyzedTargetHpPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SyncAnalyzedTargetHpPacket::entityId,
            ByteBufCodecs.FLOAT,
            SyncAnalyzedTargetHpPacket::currentHp,
            ByteBufCodecs.FLOAT,
            SyncAnalyzedTargetHpPacket::maxHp,
            ByteBufCodecs.FLOAT,
            SyncAnalyzedTargetHpPacket::tempHp,
            SyncAnalyzedTargetHpPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncAnalyzedTargetHpPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
