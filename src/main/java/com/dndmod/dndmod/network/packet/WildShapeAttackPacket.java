package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public record WildShapeAttackPacket(int targetEntityId) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "wild_shape_attack");
    public static final Type<WildShapeAttackPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, WildShapeAttackPacket> CODEC = StreamCodec.of(
            (buf, packet) -> buf.writeInt(packet.targetEntityId),
            buf -> new WildShapeAttackPacket(buf.readInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WildShapeAttackPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Entity target = null;
                if (packet.targetEntityId() != -1) {
                    target = player.level().getEntity(packet.targetEntityId());
                }
                com.dndmod.dndmod.event.ModEvents.handleWildShapeLmbAttack(player, target);
            }
        });
    }
}
