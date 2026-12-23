package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Сетевой пакет для синхронизации активного состояния Огненного/Ледяного щита на клиенте.
 * Необходим для корректного отображения визуальных эффектов (пламени/льда) на моделях
 * игроков и просчета динамического света на стороне клиента.
 */
public record SyncPlayerShieldPacket(int entityId, boolean hasFireShield, boolean hasIceShield) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_player_shield");
    public static final Type<SyncPlayerShieldPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncPlayerShieldPacket> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeInt(packet.entityId);
                buf.writeBoolean(packet.hasFireShield);
                buf.writeBoolean(packet.hasIceShield);
            },
            buf -> new SyncPlayerShieldPacket(
                    buf.readInt(),
                    buf.readBoolean(),
                    buf.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncPlayerShieldPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            // ФИКС БАГА: Убрано прямое обращение к клиентскому Minecraft.getInstance() из common-пакета.
            net.minecraft.world.entity.player.Player localPlayer = context.player();
            if (localPlayer != null) {
                net.minecraft.world.entity.Entity entity = localPlayer.level().getEntity(packet.entityId());
                if (entity instanceof net.minecraft.world.entity.LivingEntity le) {
                    if (packet.hasFireShield()) {
                        le.getPersistentData().putLong("FireShieldExpiry", 1L);
                        le.getPersistentData().putBoolean("dndmod_emits_light", true);
                        le.getPersistentData().putInt("dndmod_light_level", 14);
                    } else {
                        le.getPersistentData().remove("FireShieldExpiry");
                        le.getPersistentData().remove("dndmod_emits_light");
                        le.getPersistentData().remove("dndmod_light_level");
                    }
                    if (packet.hasIceShield()) {
                        le.getPersistentData().putLong("IceShieldExpiry", 1L);
                    } else {
                        le.getPersistentData().remove("IceShieldExpiry");
                    }
                }
            }
        });
    }
}
