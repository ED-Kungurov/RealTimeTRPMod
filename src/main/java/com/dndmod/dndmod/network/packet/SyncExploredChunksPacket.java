package com.dndmod.dndmod.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Синхронизация данных гибридной карты следопыта (Сервер → Клиент).
 * Поддерживает полную выгрузку при входе/смене измерения и лёгкие дельта-пакеты
 * для новых чанков, структур и пользовательских меток.
 */
public record SyncExploredChunksPacket(
        String dimensionId,
        boolean fullReset,
        boolean replaceMarkers,
        byte[] compressedChunks,
        CompoundTag structuresTag,
        CompoundTag markersTag
) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_explored_chunks");
    public static final Type<SyncExploredChunksPacket> TYPE = new Type<>(ID);

    private static final int MAX_COMPRESSED_BYTES = 512 * 1024;

    public static final StreamCodec<FriendlyByteBuf, SyncExploredChunksPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeUtf(p.dimensionId() != null ? p.dimensionId() : "", 128);
                b.writeBoolean(p.fullReset());
                b.writeBoolean(p.replaceMarkers());
                b.writeByteArray(p.compressedChunks() != null ? p.compressedChunks() : new byte[0]);
                b.writeNbt(p.structuresTag() != null ? p.structuresTag() : new CompoundTag());
                b.writeNbt(p.markersTag() != null ? p.markersTag() : new CompoundTag());
            },
            b -> {
                String dim = b.readUtf(128);
                boolean reset = b.readBoolean();
                boolean repMarkers = b.readBoolean();
                byte[] bytes = b.readByteArray(MAX_COMPRESSED_BYTES);
                CompoundTag structures = b.readNbt();
                CompoundTag markers = b.readNbt();
                return new SyncExploredChunksPacket(
                        dim,
                        reset,
                        repMarkers,
                        bytes,
                        structures != null ? structures : new CompoundTag(),
                        markers != null ? markers : new CompoundTag()
                );
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncExploredChunksPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
