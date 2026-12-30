package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер -> Клиент: синхронизация временно размягчённых блоков («Малая алхимия» волшебника).
 */
public record SyncSoftenedBlockPacket(BlockPos pos, boolean active) implements CustomPacketPayload {

    public static final Type<SyncSoftenedBlockPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "sync_softened_block"));

    public static final StreamCodec<FriendlyByteBuf, SyncSoftenedBlockPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SyncSoftenedBlockPacket::pos,
            ByteBufCodecs.BOOL, SyncSoftenedBlockPacket::active,
            SyncSoftenedBlockPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncSoftenedBlockPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
