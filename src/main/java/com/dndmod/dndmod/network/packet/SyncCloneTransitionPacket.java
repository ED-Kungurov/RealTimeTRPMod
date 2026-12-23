package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер → Клиент.
 * Запускает плавную анимацию перемещения камеры при переключении сознания.
 */
public record SyncCloneTransitionPacket(
        double startX,
        double startY,
        double startZ,
        double endX,
        double endY,
        double endZ,
        float endYaw,
        float endPitch
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "sync_clone_transition");

    public static final Type<SyncCloneTransitionPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncCloneTransitionPacket> CODEC =
            StreamCodec.of(SyncCloneTransitionPacket::encode, SyncCloneTransitionPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncCloneTransitionPacket p) {
        buf.writeDouble(p.startX);
        buf.writeDouble(p.startY);
        buf.writeDouble(p.startZ);
        buf.writeDouble(p.endX);
        buf.writeDouble(p.endY);
        buf.writeDouble(p.endZ);
        buf.writeFloat(p.endYaw);
        buf.writeFloat(p.endPitch);
    }

    private static SyncCloneTransitionPacket decode(FriendlyByteBuf buf) {
        return new SyncCloneTransitionPacket(
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Обработчик на стороне клиента */
    public static void handle(SyncCloneTransitionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
