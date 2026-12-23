package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncNextFortuneRollPacket(int roll, int dc, boolean success, int successCount) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_next_fortune_roll");
    public static final Type<SyncNextFortuneRollPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncNextFortuneRollPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeInt(p.roll());
                b.writeInt(p.dc());
                b.writeBoolean(p.success());
                b.writeInt(p.successCount());
            },
            b -> new SyncNextFortuneRollPacket(b.readInt(), b.readInt(), b.readBoolean(), b.readInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncNextFortuneRollPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
