package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncAttackRollPacket(int leftValue, int rightValue, boolean hit) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_attack_roll");
    public static final Type<SyncAttackRollPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncAttackRollPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SyncAttackRollPacket::leftValue,
            ByteBufCodecs.VAR_INT,
            SyncAttackRollPacket::rightValue,
            ByteBufCodecs.BOOL,
            SyncAttackRollPacket::hit,
            SyncAttackRollPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncAttackRollPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
