package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OffhandAttackPacket(int targetId) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "offhand_attack");
    public static final Type<OffhandAttackPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, OffhandAttackPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            OffhandAttackPacket::targetId,
            OffhandAttackPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(OffhandAttackPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (com.dndmod.dndmod.effect.ModEffects.isIncapacitated(player)
                        || player.getPersistentData().getBoolean("IsControllingClone")
                        || player.getPersistentData().contains("GaseousFormExpiry")
                        || !player.getPersistentData().getString("ActiveWildShape").isEmpty()) {
                    return;
                }

                ItemStack offhand = player.getOffhandItem();
                if (!com.dndmod.dndmod.weapon.WeaponManager.canAttackWithOffhand(player)) {
                    return;
                }

                int cooldown = player.getPersistentData().getInt("DndLayout2Cooldown");
                if (cooldown > 0) {
                    return;
                }

                int targetId = packet.targetId();
                // ФИКС БАГА: Атака левой рукой в воздух (или по мёртвой/недосягаемой цели) тратила перезарядку бонусного действия.
                // ПРИЧИНА СБОЯ: Сервер всегда выставлял DndLayout2Cooldown = 120 и OffhandCooldown = 120, даже если удар не был совершён.
                if (targetId == -1) {
                    return;
                }
                Entity target = player.level().getEntity(targetId);
                if (!(target instanceof LivingEntity livingTarget) || !target.isAlive()) {
                    return;
                }
                double reach = 4.5;
                if (player.distanceToSqr(livingTarget) > reach * reach) {
                    return;
                }
                boolean hitLanded = false;
                player.getPersistentData().putBoolean("IsOffhandAttack", true);
                player.getPersistentData().putDouble("OffhandAttackScale", 1.0);
                try {
                    hitLanded = livingTarget.hurt(player.damageSources().playerAttack(player), 1.0F);
                } finally {
                    player.getPersistentData().remove("IsOffhandAttack");
                    player.getPersistentData().remove("OffhandAttackScale");
                }
                // ФИКС БАГА: Прочность оружия в левой руке не уменьшалась при попадании.
                // ПРИЧИНА СБОЯ: Прямой вызов livingTarget.hurt(...) обходит ванильный Player.attack() -> postHurtEnemy().
                if (hitLanded) {
                    com.dndmod.dndmod.weapon.WeaponManager.damageOffhandWeapon(player, offhand);
                }

                // Reset layout 2 and offhand cooldowns to 120 (6 seconds)
                player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                player.getPersistentData().putInt("OffhandCooldown", 120);
                player.getPersistentData().putInt("OffhandMaxCooldown", 120);

                // Sync layout cooldowns to client
                int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                int cd1Combat = player.getPersistentData().getInt("DndLayout1CombatCooldown");
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                        new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120, cd1Combat));

                // Sync offhand cooldown to client
                com.dndmod.dndmod.event.ModEvents.syncOffhandCooldown(player, 120, 120);
            }
        });
    }
}
