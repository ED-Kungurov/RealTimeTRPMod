package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сервер → Клиент.
 * Синхронизирует текущую концентрацию игрока (заклинание + UUID метки).
 *
 * activeSpell  — ID активного заклинания концентрации ("" = нет)
 * markedUuid   — UUID существа Метки охотника ("" = нет / не применимо)
 * canRecast    — true если цель мертва и можно переметить бесплатно
 */
public record SyncConcentrationPacket(
        String activeSpell,
        String markedUuid,
        boolean canRecast
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "sync_concentration");

    public static final Type<SyncConcentrationPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncConcentrationPacket> CODEC =
            StreamCodec.of(SyncConcentrationPacket::encode, SyncConcentrationPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncConcentrationPacket p) {
        buf.writeUtf(p.activeSpell);
        buf.writeUtf(p.markedUuid);
        buf.writeBoolean(p.canRecast);
    }

    private static SyncConcentrationPacket decode(FriendlyByteBuf buf) {
        return new SyncConcentrationPacket(buf.readUtf(), buf.readUtf(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Обработчик на стороне клиента */
    public static void handle(SyncConcentrationPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
