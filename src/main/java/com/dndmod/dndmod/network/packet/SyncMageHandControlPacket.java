package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер → Клиент: переключение режима управления «Волшебной рукой».
 */
public record SyncMageHandControlPacket(int handEntityId, boolean controlling) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_mage_hand_control");
    public static final Type<SyncMageHandControlPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncMageHandControlPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeInt(p.handEntityId());
                b.writeBoolean(p.controlling());
            },
            b -> new SyncMageHandControlPacket(b.readInt(), b.readBoolean())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncMageHandControlPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
