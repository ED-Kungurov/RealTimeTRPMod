package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Пакет: сервер → клиент.
 * Переключает камеру игрока на существо под действием «Животных чувств» (Beast Sense)
 * и синхронизирует его особые чувства (слепота, глухота, тёмное зрение).
 */
public record SyncBeastSensePacket(
        int targetEntityId,
        boolean active,
        boolean targetBlind,
        boolean targetDeaf,
        boolean targetDarkvision
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_beast_sense");
    public static final Type<SyncBeastSensePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncBeastSensePacket> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.targetEntityId);
                buf.writeBoolean(p.active);
                buf.writeBoolean(p.targetBlind);
                buf.writeBoolean(p.targetDeaf);
                buf.writeBoolean(p.targetDarkvision);
            },
            buf -> new SyncBeastSensePacket(
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncBeastSensePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
