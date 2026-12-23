package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncArcaneWardPacket(
        int playerId,
        int arcaneWardHp,
        int arcaneWardMaxHp
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_arcane_ward");
    public static final Type<SyncArcaneWardPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncArcaneWardPacket> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeInt(packet.playerId);
                buf.writeInt(packet.arcaneWardHp);
                buf.writeInt(packet.arcaneWardMaxHp);
            },
            buf -> new SyncArcaneWardPacket(
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncArcaneWardPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            // ФИКС БАГА: Убрано прямое обращение к клиентскому Minecraft.getInstance() из common-пакета (краш на выделенном сервере).
            net.minecraft.world.entity.player.Player localPlayer = context.player();
            if (localPlayer != null) {
                net.minecraft.world.entity.Entity entity = localPlayer.level().getEntity(packet.playerId());
                if (entity instanceof net.minecraft.world.entity.player.Player targetPlayer) {
                    if (packet.arcaneWardMaxHp() <= 0) {
                        targetPlayer.getPersistentData().remove("ArcaneWardHp");
                        targetPlayer.getPersistentData().remove("ArcaneWardMaxHp");
                    } else {
                        targetPlayer.getPersistentData().putInt("ArcaneWardHp", packet.arcaneWardHp());
                        targetPlayer.getPersistentData().putInt("ArcaneWardMaxHp", packet.arcaneWardMaxHp());
                    }
                }
            }
        });
    }
}
