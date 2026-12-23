package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncSavingThrowPacket(int leftValue, int rightValue, boolean success) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_saving_throw");
    public static final Type<SyncSavingThrowPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncSavingThrowPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SyncSavingThrowPacket::leftValue,
            ByteBufCodecs.VAR_INT,
            SyncSavingThrowPacket::rightValue,
            ByteBufCodecs.BOOL,
            SyncSavingThrowPacket::success,
            SyncSavingThrowPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncSavingThrowPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
