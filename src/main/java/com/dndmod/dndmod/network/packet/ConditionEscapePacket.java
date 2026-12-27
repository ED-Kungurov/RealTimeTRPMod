package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S-пакет нажатия пробела для выхода из состояния «Опутан» (Действие + спасбросок СИЛ/ЛОВ)
 * или подъёма из состояния «Распластан» (проверка скорости > 0 + штраф скорости на 6 сек.).
 */
public record ConditionEscapePacket(byte action) implements CustomPacketPayload {

    public static final byte ACTION_ESCAPE_RESTRAINED = 1;
    public static final byte ACTION_STAND_UP = 2;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "condition_escape");
    public static final Type<ConditionEscapePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, ConditionEscapePacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            ConditionEscapePacket::action,
            ConditionEscapePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConditionEscapePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) {
                return;
            }
            if (packet.action() == ACTION_ESCAPE_RESTRAINED) {
                com.dndmod.dndmod.event.ConditionHandler.handleEscapeRestrained(sp);
            } else if (packet.action() == ACTION_STAND_UP) {
                com.dndmod.dndmod.event.ConditionHandler.handleStandUpFromProne(sp);
            }
        });
    }
}
