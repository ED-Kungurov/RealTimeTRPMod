package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C-пакет готовности скрытой атаки (Single Source of Truth с сервера) для смены
 * боевого хвата от первого лица (обратный хват для кинжала/короткого меча/скимитара,
 * фехтовальная стойка en-garde для рапиры).
 */
public record SyncSneakAttackReadyPacket(
        boolean mainHandReady,
        boolean offHandReady,
        int targetEntityId
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_sneak_attack_ready");
    public static final Type<SyncSneakAttackReadyPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncSneakAttackReadyPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            SyncSneakAttackReadyPacket::mainHandReady,
            ByteBufCodecs.BOOL,
            SyncSneakAttackReadyPacket::offHandReady,
            ByteBufCodecs.VAR_INT,
            SyncSneakAttackReadyPacket::targetEntityId,
            SyncSneakAttackReadyPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncSneakAttackReadyPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
