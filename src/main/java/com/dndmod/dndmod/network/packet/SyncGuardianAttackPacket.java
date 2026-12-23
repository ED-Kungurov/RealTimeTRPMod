package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncGuardianAttackPacket(int playerId, int targetId, int attackTicks) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_guardian_attack");
    public static final Type<SyncGuardianAttackPacket> TYPE = new Type<>(ID);
    
    public static final StreamCodec<FriendlyByteBuf, SyncGuardianAttackPacket> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeInt(packet.playerId);
                buf.writeInt(packet.targetId);
                buf.writeInt(packet.attackTicks);
            },
            buf -> new SyncGuardianAttackPacket(buf.readInt(), buf.readInt(), buf.readInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncGuardianAttackPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            // ФИКС БАГА: Убрано прямое обращение к клиентскому Minecraft.getInstance() из common-пакета.
            net.minecraft.world.entity.player.Player localPlayer = context.player();
            if (localPlayer != null) {
                net.minecraft.world.entity.Entity p = localPlayer.level().getEntity(packet.playerId());
                if (p != null) {
                    p.getPersistentData().putInt("GuardianAttackTargetId", packet.targetId());
                    p.getPersistentData().putInt("GuardianAttackTicks", packet.attackTicks());
                }
            }
        });
    }
}
