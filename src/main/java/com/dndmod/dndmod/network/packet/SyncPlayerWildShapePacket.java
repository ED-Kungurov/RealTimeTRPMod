package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncPlayerWildShapePacket(
        int playerId,
        String activeWildShape,
        int wildShapeHp,
        int wildShapeMaxHp,
        int slimeStage,
        int breezeJumpStatus
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_player_wild_shape");
    public static final Type<SyncPlayerWildShapePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncPlayerWildShapePacket> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeInt(packet.playerId);
                buf.writeUtf(packet.activeWildShape);
                buf.writeInt(packet.wildShapeHp);
                buf.writeInt(packet.wildShapeMaxHp);
                buf.writeInt(packet.slimeStage);
                buf.writeInt(packet.breezeJumpStatus);
            },
            buf -> new SyncPlayerWildShapePacket(
                    buf.readInt(),
                    buf.readUtf(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncPlayerWildShapePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            // ФИКС БАГА: Убрано прямое обращение к клиентскому Minecraft.getInstance() из common-пакета.
            net.minecraft.world.entity.player.Player localPlayer = context.player();
            if (localPlayer != null) {
                net.minecraft.world.entity.Entity entity = localPlayer.level().getEntity(packet.playerId());
                if (entity instanceof net.minecraft.world.entity.player.Player targetPlayer) {
                    if (packet.activeWildShape().isEmpty()) {
                        targetPlayer.getPersistentData().remove("ActiveWildShape");
                        targetPlayer.getPersistentData().remove("WildShapeHp");
                        targetPlayer.getPersistentData().remove("WildShapeMaxHp");
                        targetPlayer.getPersistentData().remove("SlimeStage");
                        targetPlayer.getPersistentData().remove("BreezeJumpStatus");
                    } else {
                        targetPlayer.getPersistentData().putString("ActiveWildShape", packet.activeWildShape());
                        targetPlayer.getPersistentData().putInt("WildShapeHp", packet.wildShapeHp());
                        targetPlayer.getPersistentData().putInt("WildShapeMaxHp", packet.wildShapeMaxHp());
                        // ФИКС БАГА: Цвет овцы не синхронизировался для других игроков.
                        // ПРИЧИНА СБОЯ: Пакет SyncPlayerWildShapePacket записывал slimeStage в SlimeStage, из-за чего на клиенте тег PolymorphColor оставался пустым/дефолтным.
                        // РЕШЕНИЕ: Если активная форма — овца ("sheep"), сохраняем переданное значение в PolymorphColor.
                        if ("sheep".equals(packet.activeWildShape())) {
                            targetPlayer.getPersistentData().putInt("PolymorphColor", packet.slimeStage());
                        } else {
                            targetPlayer.getPersistentData().putInt("SlimeStage", packet.slimeStage());
                        }
                        // Фикс зависания/застывания в воздухе из-за рассинхронизации.
                        // Причина бага: сетевой пакет SyncPlayerWildShapePacket с задержкой перезаписывал статус 1 (зарядка) 
                        // на клиенте уже после того, как клиент локально перешел к статусу 2 (полет).
                        // Это вызывало повторную фазу зарядки (зависание в воздухе). Локальный игрок рассчитывает статус сам.
                        if (targetPlayer != localPlayer) {
                            targetPlayer.getPersistentData().putInt("BreezeJumpStatus", packet.breezeJumpStatus());
                        }
                    }
                    targetPlayer.refreshDimensions();
                }
            }
        });
    }
}
