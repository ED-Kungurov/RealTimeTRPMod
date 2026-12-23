package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncPlayerGaseousFormPacket(int playerId, boolean active) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_player_gaseous_form");
    public static final Type<SyncPlayerGaseousFormPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncPlayerGaseousFormPacket> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeInt(packet.playerId);
                buf.writeBoolean(packet.active);
            },
            buf -> new SyncPlayerGaseousFormPacket(
                    buf.readInt(),
                    buf.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncPlayerGaseousFormPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            // ФИКС БАГА: Убрано прямое обращение к клиентскому Minecraft.getInstance() из common-пакета.
            Player localPlayer = context.player();
            if (localPlayer != null) {
                net.minecraft.world.entity.Entity entity = localPlayer.level().getEntity(packet.playerId());
                if (entity instanceof Player targetPlayer) {
                    if (packet.active()) {
                        targetPlayer.getPersistentData().putLong("GaseousFormExpiry", 1L);
                        targetPlayer.getPersistentData().putInt("GaseousFormActive", 72000);
                    } else {
                        targetPlayer.getPersistentData().remove("GaseousFormExpiry");
                        targetPlayer.getPersistentData().remove("GaseousFormActive");
                    }
                    targetPlayer.refreshDimensions();
                }
            }
        });
    }
}
