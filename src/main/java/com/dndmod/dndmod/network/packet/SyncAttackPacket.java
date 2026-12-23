package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncAttackPacket() implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_attack");
    public static final Type<SyncAttackPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncAttackPacket> CODEC = StreamCodec.unit(new SyncAttackPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncAttackPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                // Фикс перезарядки дополнительной атаки для приемов и кары паладина.
                // Причина бага: обычные атаки привязывались к общему Layout 1 кулдауну.
                // Решение: проверяем боевой кулдаун DndLayout1CombatCooldown и вызываем упрощенный метод applyMeleeSlowdown.
                int combatCd = player.getPersistentData().getInt("DndLayout1CombatCooldown");
                if (combatCd > 0) {
                    return;
                }
                com.dndmod.dndmod.event.ModEvents.applyMeleeSlowdown(player);
            }
        });
    }
}
