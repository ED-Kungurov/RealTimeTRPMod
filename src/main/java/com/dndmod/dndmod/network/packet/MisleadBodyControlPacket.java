package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.entity.TrickeryCloneEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Клиент → Сервер: управление невидимым телом в бесшовном режиме «Фальшивого двойника» (Mislead).
 */
public record MisleadBodyControlPacket(
        float forward,
        float strafe,
        boolean jumping,
        boolean sprinting,
        boolean sneaking,
        float yRot,
        float xRot
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "mislead_body_control");
    public static final Type<MisleadBodyControlPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, MisleadBodyControlPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeFloat(p.forward());
                b.writeFloat(p.strafe());
                b.writeBoolean(p.jumping());
                b.writeBoolean(p.sprinting());
                b.writeBoolean(p.sneaking());
                b.writeFloat(p.yRot());
                b.writeFloat(p.xRot());
            },
            b -> new MisleadBodyControlPacket(
                    b.readFloat(),
                    b.readFloat(),
                    b.readBoolean(),
                    b.readBoolean(),
                    b.readBoolean(),
                    b.readFloat(),
                    b.readFloat()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MisleadBodyControlPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                TrickeryCloneEntity.handleMisleadBodyControl(player, packet);
            }
        });
    }
}
