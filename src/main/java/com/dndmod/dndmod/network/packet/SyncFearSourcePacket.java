package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C-пакет синхронизации источника страха для игрока в состоянии «Испуган».
 */
public record SyncFearSourcePacket(int sourceEntityId, double x, double y, double z, boolean active)
        implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_fear_source");
    public static final Type<SyncFearSourcePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncFearSourcePacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.sourceEntityId);
                b.writeDouble(p.x);
                b.writeDouble(p.y);
                b.writeDouble(p.z);
                b.writeBoolean(p.active);
            },
            b -> new SyncFearSourcePacket(
                    b.readVarInt(),
                    b.readDouble(),
                    b.readDouble(),
                    b.readDouble(),
                    b.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncFearSourcePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
