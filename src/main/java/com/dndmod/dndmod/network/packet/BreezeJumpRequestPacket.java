package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Пакет запроса прыжка Бриза (от клиента к серверу).
 * Фикс двойного прыжка Бриза.
 * Причина бага: ванильный прыжок запускался на клиенте до того, как срабатывало обнуление скорости.
 * Решение: перехватываем ввод прыжка на клиенте, полностью отключаем ванильный прыжок и отправляем этот пакет на сервер.
 */
public record BreezeJumpRequestPacket() implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "breeze_jump_request");
    public static final Type<BreezeJumpRequestPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, BreezeJumpRequestPacket> CODEC = StreamCodec.of(
            (buf, packet) -> {},
            buf -> new BreezeJumpRequestPacket()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BreezeJumpRequestPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) {
                String activeForm = sp.getPersistentData().getString("ActiveWildShape");
                if ("breeze".equals(activeForm)) {
                    int status = sp.getPersistentData().getInt("BreezeJumpStatus");
                    // БАГФИКС: Запрещаем старт зарядки прыжка Бриза на сервере, если игрок не на земле.
                    // ПРИЧИНА: Клиент или задержка пакета могли инициировать зарядку прыжка в воздухе.
                    if (status == 0 && sp.onGround()) {
                        sp.getPersistentData().putInt("BreezeJumpStatus", 1);
                        sp.getPersistentData().putInt("BreezeJumpCharge", 10);
                        sp.hurtMarked = true;

                        // Синхронизируем статус полета с клиентом (для отслеживающих игроков)
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                                new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                                        sp.getId(),
                                        "breeze",
                                        sp.getPersistentData().getInt("WildShapeHp"),
                                        sp.getPersistentData().getInt("WildShapeMaxHp"),
                                        0,
                                        1
                                )
                        );

                        // Воспроизводим звук запуска
                        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                                net.minecraft.sounds.SoundEvents.BREEZE_CHARGE, net.minecraft.sounds.SoundSource.PLAYERS, 1.5f, 1.0f);
                    }
                }
            }
        });
    }
}
