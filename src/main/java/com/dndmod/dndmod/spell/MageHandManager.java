package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.entity.MageHandEntity;
import com.dndmod.dndmod.entity.ModEntities;
import com.dndmod.dndmod.network.packet.MageHandControlPacket;
import com.dndmod.dndmod.network.packet.SyncMageHandControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Серверный менеджер заговора «Волшебная рука» (Mage Hand).
 * Управляет призывом, переключением на прямое управление рукой (повторный каст),
 * полётным вводом, подбором/передачей предметов в 1 слот и дистанцией 30 футов (10 блоков).
 */
public final class MageHandManager {

    public static final String NBT_HAND_UUID = "ActiveMageHandUuid";
    public static final String NBT_CONTROLLING = "IsControllingMageHand";
    public static final double MAX_RANGE_BLOCKS = 10.0; // 30 футов
    private static final double FLY_SPEED = 0.22;
    private static final DustParticleOptions SUMMON_DUST =
            new DustParticleOptions(new Vector3f(0.522F, 0.459F, 0.988F), 0.9F); // #8575FC

    private MageHandManager() {
    }

    public static MageHandEntity getActiveHand(ServerPlayer player) {
        if (player == null) return null;
        CompoundTag nbt = player.getPersistentData();
        if (!nbt.hasUUID(NBT_HAND_UUID)) return null;
        UUID uuid = nbt.getUUID(NBT_HAND_UUID);
        Entity ent = player.serverLevel().getEntity(uuid);
        if (ent instanceof MageHandEntity hand && hand.isAlive() && hand.level() == player.level()) {
            return hand;
        }
        return null;
    }

    public static boolean hasActiveHand(ServerPlayer player) {
        return getActiveHand(player) != null;
    }

    public static boolean isControlling(ServerPlayer player) {
        return player != null && player.getPersistentData().getBoolean(NBT_CONTROLLING);
    }

    public static void summonOrToggleControl(ServerPlayer caster, BlockPos targetBlockPos) {
        if (caster == null) return;
        MageHandEntity existing = getActiveHand(caster);
        if (existing != null) {
            toggleControl(caster, existing);
            return;
        }

        // Выбираем точку спавна в пределах 30 футов (10 блоков) и слегка над поверхностью
        Vec3 spawnPos;
        if (targetBlockPos != null) {
            spawnPos = new Vec3(targetBlockPos.getX() + 0.5, targetBlockPos.getY() + 0.45, targetBlockPos.getZ() + 0.5);
        } else {
            Vec3 look = caster.getLookAngle();
            spawnPos = caster.getEyePosition().add(look.scale(2.5));
        }

        Vec3 casterPos = caster.position().add(0, 1.0, 0);
        Vec3 delta = spawnPos.subtract(casterPos);
        if (delta.length() > MAX_RANGE_BLOCKS) {
            spawnPos = casterPos.add(delta.normalize().scale(MAX_RANGE_BLOCKS));
        }

        ServerLevel level = caster.serverLevel();
        MageHandEntity hand = new MageHandEntity(ModEntities.MAGE_HAND.get(), level);
        hand.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        hand.setYRot(caster.getYRot());
        hand.setYHeadRot(caster.getYRot());
        hand.yBodyRot = caster.getYRot();
        hand.yBodyRotO = caster.getYRot();
        hand.setOwnerUuid(caster.getUUID());
        level.addFreshEntity(hand);

        caster.getPersistentData().putUUID(NBT_HAND_UUID, hand.getUUID());
        caster.getPersistentData().putBoolean(NBT_CONTROLLING, false);

        level.sendParticles(SUMMON_DUST, spawnPos.x, spawnPos.y + 0.2, spawnPos.z, 18, 0.25, 0.2, 0.25, 0.04);
        level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.35F);

        caster.displayClientMessage(Component.translatable("message.dndmod.mage_hand.summoned"), true);
    }

    private static void toggleControl(ServerPlayer caster, MageHandEntity hand) {
        if (isControlling(caster)) {
            stopControl(caster);
            caster.displayClientMessage(Component.translatable("message.dndmod.mage_hand.returned"), true);
        } else {
            caster.getPersistentData().putBoolean(NBT_CONTROLLING, true);
            hand.setControlled(true);
            PacketDistributor.sendToPlayer(caster, new SyncMageHandControlPacket(hand.getId(), true));
            caster.displayClientMessage(Component.translatable("message.dndmod.mage_hand.controlling"), true);
        }
    }

    public static void handleControlInput(ServerPlayer caster, MageHandControlPacket packet) {
        if (!isControlling(caster)) return;
        MageHandEntity hand = getActiveHand(caster);
        if (hand == null) {
            stopControl(caster);
            return;
        }

        if (packet.action() == MageHandControlPacket.ACTION_EXIT) {
            stopControl(caster);
            caster.displayClientMessage(Component.translatable("message.dndmod.mage_hand.returned"), true);
            return;
        }

        // Обновляем ориентацию руки от камеры управляющего игрока
        float yaw = packet.yRot();
        float pitch = Mth.clamp(packet.xRot(), -65.0F, 65.0F);
        hand.setYRot(yaw);
        hand.setXRot(pitch);
        hand.setYHeadRot(yaw);
        hand.yBodyRot = yaw;
        hand.yBodyRotO = yaw;

        // Вектор полёта WASD + Пробел/Shift
        float fwd = Mth.clamp(packet.forward(), -1.0F, 1.0F);
        float str = Mth.clamp(packet.strafe(), -1.0F, 1.0F);
        float up = Mth.clamp(packet.upDown(), -1.0F, 1.0F);

        double yawRad = Math.toRadians(yaw);
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);

        double vx = (str * cos - fwd * sin) * FLY_SPEED;
        double vz = (fwd * cos + str * sin) * FLY_SPEED;
        double vy = up * FLY_SPEED;

        hand.setMovingDownByControl(up < -0.1F);
        hand.setDeltaMovement(vx, vy, vz);

        // Мягкое ограничение радиуса 30 футов (10 блоков) от заклинателя
        Vec3 nextPos = hand.position().add(vx, vy, vz);
        Vec3 anchor = caster.position().add(0, 1.0, 0);
        Vec3 fromAnchor = nextPos.subtract(anchor);
        if (fromAnchor.lengthSqr() > MAX_RANGE_BLOCKS * MAX_RANGE_BLOCKS) {
            Vec3 clamped = anchor.add(fromAnchor.normalize().scale(MAX_RANGE_BLOCKS));
            hand.setDeltaMovement(clamped.subtract(hand.position()));
        }

        if (packet.action() == MageHandControlPacket.ACTION_USE) {
            performHandInteract(caster, hand);
        } else if (packet.action() == MageHandControlPacket.ACTION_DROP) {
            hand.dropHeldItem(true);
        }
    }

    private static void performHandInteract(ServerPlayer caster, MageHandEntity hand) {
        ServerLevel level = caster.serverLevel();
        ItemStack held = hand.getHeldItem();
        Vec3 eye = hand.getEyePosition();
        Vec3 look = hand.getLookAngle();
        double reach = 2.8;

        // 1. Подбор ближайшего ItemEntity, если слот руки пуст
        if (held.isEmpty()) {
            AABB searchBox = new AABB(eye, eye.add(look.scale(reach))).inflate(0.85);
            List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, searchBox,
                    e -> e.isAlive() && !e.getItem().isEmpty());
            items.sort(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
            if (!items.isEmpty()) {
                ItemEntity target = items.get(0);
                hand.setHeldItem(target.getItem().copy());
                target.discard();
                level.playSound(null, hand.getX(), hand.getY(), hand.getZ(),
                        SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 1.3F);
                return;
            }
        }

        // 2. Передача предмета владельцу, если рука смотрит на него
        if (!held.isEmpty() && caster.distanceToSqr(hand) <= (reach + 0.6) * (reach + 0.6)) {
            Vec3 toOwner = caster.getEyePosition().subtract(eye).normalize();
            if (toOwner.dot(look) > 0.65) {
                ItemStack copy = held.copy();
                if (!caster.getInventory().add(copy)) {
                    caster.drop(copy, false);
                }
                hand.setHeldItem(ItemStack.EMPTY);
                level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                        SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 1.0F);
                return;
            }
        }

        // 3. Взаимодействие с блоками (сундуки/контейнеры, двери, рычаги, кнопки, люки)
        BlockHitResult hit = level.clip(new ClipContext(
                eye, eye.add(look.scale(reach)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, hand
        ));
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos bp = hit.getBlockPos();
            BlockEntity be = level.getBlockEntity(bp);
            if (be instanceof Container container) {
                if (held.isEmpty()) {
                    for (int i = 0; i < container.getContainerSize(); i++) {
                        ItemStack s = container.getItem(i);
                        if (!s.isEmpty()) {
                            hand.setHeldItem(s.copy());
                            container.setItem(i, ItemStack.EMPTY);
                            container.setChanged();
                            level.playSound(null, bp, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.45F, 1.25F);
                            return;
                        }
                    }
                } else {
                    for (int i = 0; i < container.getContainerSize(); i++) {
                        ItemStack s = container.getItem(i);
                        if (s.isEmpty()) {
                            container.setItem(i, held.copy());
                            container.setChanged();
                            hand.setHeldItem(ItemStack.EMPTY);
                            level.playSound(null, bp, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.45F, 1.25F);
                            return;
                        }
                    }
                }
            }

            BlockState state = level.getBlockState(bp);
            InteractionResult res = state.useWithoutItem(level, caster, hit);
            if (res.consumesAction()) {
                return;
            }
        }

        // 4. Если целились в воздух / неинтерактивный блок и держим предмет — аккуратно отпускаем его
        if (!held.isEmpty()) {
            hand.dropHeldItem(true);
        }
    }

    public static void tickServer(ServerPlayer player) {
        if (player == null) return;
        CompoundTag nbt = player.getPersistentData();
        boolean hasUuid = nbt.hasUUID(NBT_HAND_UUID);
        if (!hasUuid) {
            if (nbt.getBoolean(NBT_CONTROLLING)) {
                stopControl(player);
            }
            return;
        }

        MageHandEntity hand = getActiveHand(player);
        if (hand == null) {
            nbt.remove(NBT_HAND_UUID);
            if (nbt.getBoolean(NBT_CONTROLLING)) {
                stopControl(player);
            }
            player.displayClientMessage(Component.translatable("message.dndmod.mage_hand.vanished"), true);
            return;
        }

        // Дистанция поддержания заклинания: 30 футов (+ небольшой запас против дёрганья)
        if (hand.distanceToSqr(player) > (MAX_RANGE_BLOCKS + 1.5) * (MAX_RANGE_BLOCKS + 1.5)) {
            dismissHand(player);
            player.displayClientMessage(Component.translatable("message.dndmod.mage_hand.vanished"), true);
            return;
        }

        if (isControlling(player)) {
            if (player.getPersistentData().getBoolean("IsInDeathSaves") || ModEffects.isIncapacitated(player)) {
                stopControl(player);
                return;
            }
            // Удерживаем реальное тело игрока на месте во время управления рукой
            Vec3 vel = player.getDeltaMovement();
            player.setDeltaMovement(0.0, vel.y, 0.0);
        }
    }

    public static void stopControl(ServerPlayer player) {
        if (player == null) return;
        player.getPersistentData().putBoolean(NBT_CONTROLLING, false);
        MageHandEntity hand = getActiveHand(player);
        if (hand != null) {
            hand.setControlled(false);
        }
        PacketDistributor.sendToPlayer(player, new SyncMageHandControlPacket(-1, false));
    }

    public static void dismissHand(ServerPlayer player) {
        if (player == null) return;
        stopControl(player);
        MageHandEntity hand = getActiveHand(player);
        player.getPersistentData().remove(NBT_HAND_UUID);
        if (hand != null) {
            hand.dropHeldItem(false);
            hand.discard();
        }
    }

    public static void onHandRemoved(ServerPlayer owner, MageHandEntity hand) {
        if (owner == null || hand == null) return;
        CompoundTag nbt = owner.getPersistentData();
        if (nbt.hasUUID(NBT_HAND_UUID) && nbt.getUUID(NBT_HAND_UUID).equals(hand.getUUID())) {
            nbt.remove(NBT_HAND_UUID);
            if (nbt.getBoolean(NBT_CONTROLLING)) {
                nbt.putBoolean(NBT_CONTROLLING, false);
                PacketDistributor.sendToPlayer(owner, new SyncMageHandControlPacket(-1, false));
            }
            owner.displayClientMessage(Component.translatable("message.dndmod.mage_hand.vanished"), true);
        }
    }
}
