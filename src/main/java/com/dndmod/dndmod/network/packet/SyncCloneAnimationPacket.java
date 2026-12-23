package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер → Клиент.
 * Синхронизирует фазы и скорость анимации движения (limb swing) для клона
 * в момент его спавна, чтобы избежать рывков и запаздывания бега.
 */
public record SyncCloneAnimationPacket(
        int entityId,
        float speed,
        float position
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "sync_clone_animation");

    public static final Type<SyncCloneAnimationPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncCloneAnimationPacket> CODEC =
            StreamCodec.of(SyncCloneAnimationPacket::encode, SyncCloneAnimationPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncCloneAnimationPacket p) {
        buf.writeInt(p.entityId);
        buf.writeFloat(p.speed);
        buf.writeFloat(p.position);
    }

    private static SyncCloneAnimationPacket decode(FriendlyByteBuf buf) {
        return new SyncCloneAnimationPacket(
                buf.readInt(), buf.readFloat(), buf.readFloat()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Обработчик на стороне клиента */
    public static void handle(SyncCloneAnimationPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
