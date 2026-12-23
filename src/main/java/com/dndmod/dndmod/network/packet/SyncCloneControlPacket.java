package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер → Клиент.
 * Синхронизирует состояние контроля клона и здоровье физического тела.
 */
public record SyncCloneControlPacket(
        boolean isControlling,
        float bodyHp,
        float bodyMaxHp,
        float bodyAbs
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "sync_clone_control");

    public static final Type<SyncCloneControlPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncCloneControlPacket> CODEC =
            StreamCodec.of(SyncCloneControlPacket::encode, SyncCloneControlPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncCloneControlPacket p) {
        buf.writeBoolean(p.isControlling);
        buf.writeFloat(p.bodyHp);
        buf.writeFloat(p.bodyMaxHp);
        buf.writeFloat(p.bodyAbs);
    }

    private static SyncCloneControlPacket decode(FriendlyByteBuf buf) {
        return new SyncCloneControlPacket(
                buf.readBoolean(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Обработчик на стороне клиента */
    public static void handle(SyncCloneControlPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
