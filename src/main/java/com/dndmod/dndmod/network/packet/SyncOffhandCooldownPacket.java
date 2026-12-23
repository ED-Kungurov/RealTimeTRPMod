package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncOffhandCooldownPacket(int cooldown, int maxCooldown) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_offhand_cooldown");
    public static final Type<SyncOffhandCooldownPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncOffhandCooldownPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SyncOffhandCooldownPacket::cooldown,
            ByteBufCodecs.VAR_INT,
            SyncOffhandCooldownPacket::maxCooldown,
            SyncOffhandCooldownPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncOffhandCooldownPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
