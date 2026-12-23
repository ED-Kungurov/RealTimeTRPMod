package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер -> Клиент.
 * Запускает воспроизведение пользовательского звука (custom:<id>) через OpenAL с реальной DSP-обработкой.
 */
public record PlayCustomSoundPacket(
        String soundId,
        double x,
        double y,
        double z,
        float volume,
        float pitch,
        boolean relative,
        float muffle,
        int distortDrive
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "play_custom_sound");

    public static final Type<PlayCustomSoundPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, PlayCustomSoundPacket> CODEC =
            StreamCodec.of(PlayCustomSoundPacket::encode, PlayCustomSoundPacket::decode);

    private static void encode(FriendlyByteBuf buf, PlayCustomSoundPacket packet) {
        buf.writeUtf(packet.soundId() != null ? packet.soundId() : "", 64);
        buf.writeDouble(packet.x());
        buf.writeDouble(packet.y());
        buf.writeDouble(packet.z());
        buf.writeFloat(packet.volume());
        buf.writeFloat(packet.pitch());
        buf.writeBoolean(packet.relative());
        buf.writeFloat(packet.muffle());
        buf.writeVarInt(packet.distortDrive());
    }

    private static PlayCustomSoundPacket decode(FriendlyByteBuf buf) {
        return new PlayCustomSoundPacket(
                buf.readUtf(64),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readVarInt()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PlayCustomSoundPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
