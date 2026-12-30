package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер → Клиент: синхронизация бесшовного режима «Фальшивый двойник» (Mislead).
 * Когда controllingInvisible = true, реальный игрок остаётся видимым бегущим двойником,
 * а камера и ввод игрока переключаются на невидимую сущность TrickeryCloneEntity.
 */
public record SyncMisleadBodyPacket(
        int bodyEntityId,
        boolean activeSeamless,
        boolean controllingInvisible,
        float decoyForward,
        float decoyStrafe,
        boolean decoyJumping,
        boolean decoySprinting,
        boolean decoySneaking
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_mislead_body");
    public static final Type<SyncMisleadBodyPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncMisleadBodyPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeInt(p.bodyEntityId());
                b.writeBoolean(p.activeSeamless());
                b.writeBoolean(p.controllingInvisible());
                b.writeFloat(p.decoyForward());
                b.writeFloat(p.decoyStrafe());
                b.writeBoolean(p.decoyJumping());
                b.writeBoolean(p.decoySprinting());
                b.writeBoolean(p.decoySneaking());
            },
            b -> new SyncMisleadBodyPacket(
                    b.readInt(),
                    b.readBoolean(),
                    b.readBoolean(),
                    b.readFloat(),
                    b.readFloat(),
                    b.readBoolean(),
                    b.readBoolean(),
                    b.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncMisleadBodyPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
