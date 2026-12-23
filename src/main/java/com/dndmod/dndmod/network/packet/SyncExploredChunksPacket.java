package com.dndmod.dndmod.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncExploredChunksPacket(long[] exploredChunks, CompoundTag markersTag, CompoundTag treesTag) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_explored_chunks");
    public static final Type<SyncExploredChunksPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncExploredChunksPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeLongArray(p.exploredChunks());
                b.writeNbt(p.markersTag());
                b.writeNbt(p.treesTag());
            },
            b -> new SyncExploredChunksPacket(b.readLongArray(), b.readNbt(), b.readNbt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncExploredChunksPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
