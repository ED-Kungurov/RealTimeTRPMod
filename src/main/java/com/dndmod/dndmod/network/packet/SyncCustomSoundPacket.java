package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.custom.CustomSoundManager;
import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер -> Клиент.
 * Синхронизирует пользовательские аудиофайлы (.ogg/.wav) чанками по 24 КБ.
 * totalChunks == 0 означает удаление звука на клиенте.
 */
public record SyncCustomSoundPacket(
        String soundId,
        String ext,
        int chunkIndex,
        int totalChunks,
        byte[] chunkData
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "sync_custom_sound");

    public static final Type<SyncCustomSoundPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncCustomSoundPacket> CODEC =
            StreamCodec.of(SyncCustomSoundPacket::encode, SyncCustomSoundPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncCustomSoundPacket packet) {
        buf.writeUtf(packet.soundId() != null ? packet.soundId() : "", 64);
        buf.writeUtf(packet.ext() != null ? packet.ext() : "", 8);
        buf.writeVarInt(packet.chunkIndex());
        buf.writeVarInt(packet.totalChunks());
        buf.writeByteArray(packet.chunkData() != null ? packet.chunkData() : new byte[0]);
    }

    private static SyncCustomSoundPacket decode(FriendlyByteBuf buf) {
        String id = buf.readUtf(64);
        String ext = buf.readUtf(8);
        int idx = buf.readVarInt();
        int total = buf.readVarInt();
        byte[] data = buf.readByteArray(CustomSoundManager.CHUNK_SIZE);
        return new SyncCustomSoundPacket(id, ext, idx, total, data);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncCustomSoundPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
