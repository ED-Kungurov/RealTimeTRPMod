package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.spell.MageHandManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Клиент → Сервер: полётное управление и действия «Волшебной руки».
 */
public record MageHandControlPacket(
        float forward,
        float strafe,
        float upDown,
        float yRot,
        float xRot,
        byte action
) implements CustomPacketPayload {
    public static final byte ACTION_NONE = 0;
    public static final byte ACTION_USE = 1;
    public static final byte ACTION_DROP = 2;
    public static final byte ACTION_EXIT = 3;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "mage_hand_control");
    public static final Type<MageHandControlPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, MageHandControlPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeFloat(p.forward());
                b.writeFloat(p.strafe());
                b.writeFloat(p.upDown());
                b.writeFloat(p.yRot());
                b.writeFloat(p.xRot());
                b.writeByte(p.action());
            },
            b -> new MageHandControlPacket(
                    b.readFloat(), b.readFloat(), b.readFloat(),
                    b.readFloat(), b.readFloat(), b.readByte()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MageHandControlPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                MageHandManager.handleControlInput(player, packet);
            }
        });
    }
}
