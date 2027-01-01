package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C-пакет синхронизации визуального состояния опутывания паутиной (вариант текстуры на ногах)
 * и позы «лёжа» (Pose.SWIMMING) для состояния «Распластан».
 */
public record SyncConditionVisualPacket(
        int entityId,
        boolean cobwebRestrained,
        byte cobwebVariant,
        boolean pronePose,
        boolean fangsRestrained)
        implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_condition_visual");
    public static final Type<SyncConditionVisualPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncConditionVisualPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SyncConditionVisualPacket::entityId,
            ByteBufCodecs.BOOL,
            SyncConditionVisualPacket::cobwebRestrained,
            ByteBufCodecs.BYTE,
            SyncConditionVisualPacket::cobwebVariant,
            ByteBufCodecs.BOOL,
            SyncConditionVisualPacket::pronePose,
            ByteBufCodecs.BOOL,
            SyncConditionVisualPacket::fangsRestrained,
            SyncConditionVisualPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncConditionVisualPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
