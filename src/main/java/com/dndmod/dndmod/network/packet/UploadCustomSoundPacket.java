package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.custom.CustomSoundManager;
import com.dndmod.dndmod.util.ModGameRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Клиент -> Сервер.
 * Передаёт чанк пользовательского аудиофайла (.ogg/.wav) для сохранения в config/dndmod/sounds/ и синхронизации.
 * totalChunks == 0 означает удаление звука.
 */
public record UploadCustomSoundPacket(
        String soundId,
        String ext,
        int chunkIndex,
        int totalChunks,
        byte[] chunkData
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "upload_custom_sound");

    public static final Type<UploadCustomSoundPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, UploadCustomSoundPacket> CODEC =
            StreamCodec.of(UploadCustomSoundPacket::encode, UploadCustomSoundPacket::decode);

    private static void encode(FriendlyByteBuf buf, UploadCustomSoundPacket packet) {
        buf.writeUtf(packet.soundId() != null ? packet.soundId() : "", 64);
        buf.writeUtf(packet.ext() != null ? packet.ext() : "", 8);
        buf.writeVarInt(packet.chunkIndex());
        buf.writeVarInt(packet.totalChunks());
        buf.writeByteArray(packet.chunkData() != null ? packet.chunkData() : new byte[0]);
    }

    private static UploadCustomSoundPacket decode(FriendlyByteBuf buf) {
        String id = buf.readUtf(64);
        String ext = buf.readUtf(8);
        int idx = buf.readVarInt();
        int total = buf.readVarInt();
        byte[] data = buf.readByteArray(CustomSoundManager.CHUNK_SIZE);
        return new UploadCustomSoundPacket(id, ext, idx, total, data);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UploadCustomSoundPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!ModGameRules.canEditAbilities(player)) {
                DnDMod.LOGGER.warn("Player {} tried to upload custom sound without editor permission.",
                        player.getGameProfile().getName());
                return;
            }
            CustomSoundManager.acceptUploadChunk(
                    player.getUUID(),
                    packet.soundId(),
                    packet.ext(),
                    packet.chunkIndex(),
                    packet.totalChunks(),
                    packet.chunkData(),
                    player.getServer()
            );
        });
    }
}
