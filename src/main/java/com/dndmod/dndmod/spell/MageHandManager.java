package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.entity.MageHandEntity;
import com.dndmod.dndmod.entity.ModEntities;
import com.dndmod.dndmod.event.MinigameEventHandler;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.event.WorldInteractionHandler;
import com.dndmod.dndmod.inventory.MageHandContainerMenu;
import com.dndmod.dndmod.network.packet.MageHandControlPacket;
import com.dndmod.dndmod.network.packet.SyncMageHandControlPacket;
import com.dndmod.dndmod.world.TrialChamberDoorLockData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Серверный менеджер заговора «Волшебная рука» (Mage Hand).
 * При призыве сразу переносит игрока в управление рукой (дальность управления 30 блоков).
 * Выход обратно в тело: двойной Shift или переключение слота на C → клик по заклинанию.
 */
public final class MageHandManager {

    public static final String NBT_HAND_UUID = "ActiveMageHandUuid";
    public static final String NBT_CONTROLLING = "IsControllingMageHand";
    public static final double SUMMON_RANGE_BLOCKS = 10.0; // 30 футов (дистанция призыва)
    public static final double MAX_RANGE_BLOCKS = 30.0;    // 30 блоков (дальность управления рукой)
    private static final double FLY_SPEED = 0.24;
    private static final DustParticleOptions SUMMON_DUST =
            new DustParticleOptions(new Vector3f(0.522F, 0.459F, 0.988F), 0.9F); // #8575FC

    private MageHandManager() {
    }

    public static MageHandEntity getActiveHand(ServerPlayer player) {
        if (player == null) return null;
        CompoundTag nbt = player.getPersistentData();
        ServerLevel level = player.serverLevel();
        if (nbt.hasUUID(NBT_HAND_UUID)) {
            UUID uuid = nbt.getUUID(NBT_HAND_UUID);
            Entity ent = level.getEntity(uuid);
            if (ent instanceof MageHandEntity hand && hand.isAlive() && hand.level() == level) {
                return hand;
            }
        }
        // ФИКС БАГА: После перезахода в мир getEntity(uuid) мог вернуть null до полной загрузки чанка,
        // из-за чего NBT_HAND_UUID удалялся и повторный каст спавнил вторую руку.
        // РЕШЕНИЕ: Ищем живую руку владельца среди загруженных сущностей, перепривязываем UUID и убираем дубликаты.
        UUID ownerUuid = player.getUUID();
        MageHandEntity found = null;
        for (Entity ent : level.getAllEntities()) {
            if (ent instanceof MageHandEntity h && h.isAlive()
                    && h.getOwnerUuid().map(ownerUuid::equals).orElse(false)) {
                if (found == null) {
                    found = h;
                } else {
                    h.dropHeldItem(false);
                    h.discard();
                }
            }
        }
        if (found != null) {
            nbt.putUUID(NBT_HAND_UUID, found.getUUID());
            return found;
        }
        return null;
    }

    public static boolean hasActiveHand(ServerPlayer player) {
        return getActiveHand(player) != null;
    }

    public static boolean isControlling(ServerPlayer player) {
        return player != null && player.getPersistentData().getBoolean(NBT_CONTROLLING);
    }

    public static boolean hasLegerdemain(ServerPlayer player) {
        if (player == null) return false;
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.hasFeature(ClassFeatureType.MAGE_HAND_LEGERDEMAIN);
    }

    public static void summonOrToggleControl(ServerPlayer caster, BlockPos targetBlockPos) {
        if (caster == null) return;
        MageHandEntity existing = getActiveHand(caster);
        if (existing != null) {
            // ФИКС БАГА: Повторный/двойной клик при спавне мог выкинуть игрока обратно из руки через toggleControl.
            // РЕШЕНИЕ: Вызов заклинания всегда переносит управление в существующую руку; выход — только двойной Shift или раскладка C.
            startControl(caster, existing);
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
        if (delta.length() > SUMMON_RANGE_BLOCKS) {
            spawnPos = casterPos.add(delta.normalize().scale(SUMMON_RANGE_BLOCKS));
        }

        ServerLevel level = caster.serverLevel();
        MageHandEntity hand = new MageHandEntity(ModEntities.MAGE_HAND.get(), level);
        hand.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        hand.setYRot(caster.getYRot());
        hand.setXRot(caster.getXRot());
        hand.setYHeadRot(caster.getYRot());
        hand.yBodyRot = caster.getYRot();
        hand.yBodyRotO = caster.getYRot();
        hand.setOwnerUuid(caster.getUUID());
        boolean legerdemain = hasLegerdemain(caster);
        if (legerdemain) {
            hand.setLegerdemainInvisible(true);
            hand.setInvisible(true);
        }
        level.addFreshEntity(hand);

        caster.getPersistentData().putUUID(NBT_HAND_UUID, hand.getUUID());

        if (!legerdemain) {
            level.sendParticles(SUMMON_DUST, spawnPos.x, spawnPos.y + 0.2, spawnPos.z, 18, 0.25, 0.2, 0.25, 0.04);
            level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.35F);
        }

        // Вместо текстовых подсказок на экране открываем статью в Гайде
        ModEvents.unlockTutorial(caster, "mage_hand", true);

        // На момент спавна сразу переносим игрока в управление рукой
        startControl(caster, hand);
    }

    private static void startControl(ServerPlayer caster, MageHandEntity hand) {
        caster.getPersistentData().putBoolean(NBT_CONTROLLING, true);
        // ФИКС БАГА: Тело игрока продолжало спринтовать, идти и прыгать по инерции при входе в управление рукой.
        // ПРИЧИНА: LivingEntity.aiStep() использует поля xxa/zza/jumping, которые не обнуляются через input.
        caster.xxa = 0.0F;
        caster.zza = 0.0F;
        caster.setJumping(false);
        caster.setSprinting(false);
        Vec3 vel = caster.getDeltaMovement();
        caster.setDeltaMovement(0.0, vel.y, 0.0);
        hand.setControlled(true);
        PacketDistributor.sendToPlayer(caster, new SyncMageHandControlPacket(hand.getId(), true));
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

        // Мягкое ограничение радиуса 30 блоков от заклинателя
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

    /**
     * Обёртка над контейнером для открытия через «Волшебную руку» на дистанции до 30 блоков:
     * сохраняет анимацию крышки, звуки и лут, но проверяет валидность относительно позиции руки,
     * а не игрока (иначе ванильный ChestMenu.stillValid закрывает окно дальше 8 блоков).
     */
    private static final class MageHandRemoteContainer implements Container {
        private final Container delegate;
        private final ServerLevel level;
        private final BlockPos blockPos;
        private final Entity entityTarget;
        private final EnderChestBlockEntity enderChestBe;

        MageHandRemoteContainer(Container delegate, ServerLevel level, BlockPos blockPos,
                                Entity entityTarget, EnderChestBlockEntity enderChestBe) {
            this.delegate = delegate;
            this.level = level;
            this.blockPos = blockPos;
            this.entityTarget = entityTarget;
            this.enderChestBe = enderChestBe;
        }

        private Vec3 targetCenter() {
            if (entityTarget != null) {
                return entityTarget.position();
            }
            return Vec3.atCenterOf(blockPos);
        }

        @Override public int getContainerSize() { return delegate.getContainerSize(); }
        @Override public boolean isEmpty() { return delegate.isEmpty(); }
        @Override public ItemStack getItem(int slot) { return delegate.getItem(slot); }
        @Override public ItemStack removeItem(int slot, int amount) { return delegate.removeItem(slot, amount); }
        @Override public ItemStack removeItemNoUpdate(int slot) { return delegate.removeItemNoUpdate(slot); }
        @Override public void setItem(int slot, ItemStack stack) { delegate.setItem(slot, stack); }
        @Override public int getMaxStackSize() { return delegate.getMaxStackSize(); }
        @Override public void setChanged() { delegate.setChanged(); }
        @Override public void clearContent() { delegate.clearContent(); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return delegate.canPlaceItem(slot, stack); }

        private void setVisualOpen(boolean open) {
            if (entityTarget != null || blockPos == null) {
                return;
            }
            // ФИКС БАГА: Анимация крышки сундука инвертировалась (закрыта при открытии рукой и открывалась при выходе).
            // ПРИЧИНА СБОЯ: Ванильные startOpen()/stopOpen() используют ContainerOpenersCounter, который через 5 тиков
            // проверяет наличие игроков в 5 блоках с ванильным ChestMenu и принудительно сбрасывает крышку.
            // РЕШЕНИЕ: Напрямую отправляем blockEvent(1, 1/0), меняем состояние BarrelBlock.OPEN и играем звуки.
            BlockState state = level.getBlockState(blockPos);
            BlockEntity be = level.getBlockEntity(blockPos);
            if (enderChestBe != null) {
                level.blockEvent(blockPos, state.getBlock(), 1, open ? 1 : 0);
                level.playSound(null, blockPos,
                        open ? SoundEvents.ENDER_CHEST_OPEN : SoundEvents.ENDER_CHEST_CLOSE,
                        SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
                return;
            }
            if (be instanceof ChestBlockEntity) {
                level.blockEvent(blockPos, state.getBlock(), 1, open ? 1 : 0);
                if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                    BlockPos otherPos = blockPos.relative(ChestBlock.getConnectedDirection(state));
                    BlockState otherState = level.getBlockState(otherPos);
                    if (otherState.getBlock() == state.getBlock()) {
                        level.blockEvent(otherPos, otherState.getBlock(), 1, open ? 1 : 0);
                    }
                }
                level.playSound(null, blockPos,
                        open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE,
                        SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
                return;
            }
            if (be instanceof ShulkerBoxBlockEntity) {
                level.blockEvent(blockPos, state.getBlock(), 1, open ? 1 : 0);
                level.playSound(null, blockPos,
                        open ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.SHULKER_BOX_CLOSE,
                        SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
                return;
            }
            if (be instanceof BarrelBlockEntity && state.hasProperty(BarrelBlock.OPEN)) {
                level.setBlock(blockPos, state.setValue(BarrelBlock.OPEN, open), 3);
                level.playSound(null, blockPos,
                        open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE,
                        SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
            }
        }

        @Override
        public void startOpen(Player player) {
            setVisualOpen(true);
        }

        @Override
        public void stopOpen(Player player) {
            setVisualOpen(false);
        }

        @Override
        public boolean stillValid(Player player) {
            if (!(player instanceof ServerPlayer sp) || !MageHandManager.isControlling(sp)) {
                return false;
            }
            MageHandEntity hand = MageHandManager.getActiveHand(sp);
            if (hand == null || !hand.isAlive()) {
                return false;
            }
            if (entityTarget != null) {
                return entityTarget.isAlive() && hand.distanceToSqr(targetCenter()) <= 4.5 * 4.5;
            }
            if (blockPos == null || level.getBlockEntity(blockPos) == null) {
                return false;
            }
            return hand.distanceToSqr(targetCenter()) <= 4.5 * 4.5;
        }
    }

    /**
     * Обёртка над единственным слотом «Волшебной руки», напрямую синхронизируемая с EntityData (HELD_ITEM).
     */
    private static final class MageHandSlotContainer implements Container {
        private final MageHandEntity hand;

        MageHandSlotContainer(MageHandEntity hand) {
            this.hand = hand;
        }

        @Override public int getContainerSize() { return 1; }
        @Override public boolean isEmpty() { return hand.getHeldItem().isEmpty(); }
        @Override public ItemStack getItem(int slot) { return slot == 0 ? hand.getHeldItem().copy() : ItemStack.EMPTY; }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            if (slot != 0 || amount <= 0) return ItemStack.EMPTY;
            ItemStack current = hand.getHeldItem().copy();
            if (current.isEmpty()) return ItemStack.EMPTY;
            ItemStack taken = current.split(amount);
            hand.setHeldItem(current);
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (slot != 0) return ItemStack.EMPTY;
            ItemStack current = hand.getHeldItem().copy();
            hand.setHeldItem(ItemStack.EMPTY);
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot == 0) {
                hand.setHeldItem(stack != null ? stack : ItemStack.EMPTY);
            }
        }

        @Override public void setChanged() {}
        @Override public void clearContent() { hand.setHeldItem(ItemStack.EMPTY); }

        @Override
        public boolean stillValid(Player player) {
            if (!(player instanceof ServerPlayer sp) || !MageHandManager.isControlling(sp)) {
                return false;
            }
            MageHandEntity active = MageHandManager.getActiveHand(sp);
            return active != null && active.isAlive() && active.getId() == hand.getId();
        }
    }

    private static void openMageHandContainerMenu(
            ServerPlayer caster,
            MageHandEntity hand,
            Container remoteContainer,
            Component title,
            int rows,
            boolean shulkerRules
    ) {
        Container handSlot = new MageHandSlotContainer(hand);
        caster.openMenu(
                new SimpleMenuProvider(
                        (id, playerInv, p) -> new MageHandContainerMenu(
                                id, p, remoteContainer, handSlot, hand, rows, shulkerRules
                        ),
                        title
                ),
                buf -> {
                    buf.writeByte(rows);
                    buf.writeBoolean(shulkerRules);
                }
        );
    }

    public static boolean openRemoteBlockContainer(ServerPlayer caster, MageHandEntity hand, BlockPos bp) {
        if (caster == null || hand == null || bp == null) return false;
        ServerLevel level = caster.serverLevel();
        BlockState state = level.getBlockState(bp);
        BlockEntity be = level.getBlockEntity(bp);

        if (state.getBlock() instanceof EnderChestBlock && be instanceof EnderChestBlockEntity enderBe) {
            var inv = caster.getEnderChestInventory();
            Container remote = new MageHandRemoteContainer(inv, level, bp, null, enderBe);
            openMageHandContainerMenu(caster, hand, remote, Component.translatable("container.enderchest"), 3, false);
            return true;
        }

        if (state.getBlock() instanceof ChestBlock chestBlock && be instanceof ChestBlockEntity chestBe) {
            Container real = ChestBlock.getContainer(chestBlock, state, level, bp, false);
            if (real == null) {
                return false; // Сундук заблокирован сверху
            }
            chestBe.unpackLootTable(caster);
            if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos otherPos = bp.relative(ChestBlock.getConnectedDirection(state));
                if (level.getBlockEntity(otherPos) instanceof ChestBlockEntity otherBe) {
                    otherBe.unpackLootTable(caster);
                }
            }
            int size = real.getContainerSize();
            int rows = size >= 54 ? 6 : 3;
            Component title = size >= 54
                    ? Component.translatable("container.chestDouble")
                    : chestBe.getDisplayName();
            Container remote = new MageHandRemoteContainer(real, level, bp, null, null);
            openMageHandContainerMenu(caster, hand, remote, title, rows, false);
            WorldInteractionHandler.applyChestInteractionPenalty(caster, Vec3.atCenterOf(bp), 2);
            return true;
        }

        if (be instanceof ShulkerBoxBlockEntity shulkerBe) {
            shulkerBe.unpackLootTable(caster);
            Container remote = new MageHandRemoteContainer(shulkerBe, level, bp, null, null);
            openMageHandContainerMenu(caster, hand, remote, shulkerBe.getDisplayName(), 3, true);
            WorldInteractionHandler.applyChestInteractionPenalty(caster, Vec3.atCenterOf(bp), 2);
            return true;
        }

        if (be instanceof BarrelBlockEntity barrelBe) {
            barrelBe.unpackLootTable(caster);
            Container remote = new MageHandRemoteContainer(barrelBe, level, bp, null, null);
            openMageHandContainerMenu(caster, hand, remote, barrelBe.getDisplayName(), 3, false);
            WorldInteractionHandler.applyChestInteractionPenalty(caster, Vec3.atCenterOf(bp), 2);
            return true;
        }

        if (be instanceof Container container && (container.getContainerSize() == 27 || container.getContainerSize() == 54)) {
            Component title = Component.translatable("container.chest");
            if (be instanceof RandomizableContainerBlockEntity rc) {
                rc.unpackLootTable(caster);
                title = rc.getDisplayName();
            }
            int rows = container.getContainerSize() >= 54 ? 6 : 3;
            Container remote = new MageHandRemoteContainer(container, level, bp, null, null);
            openMageHandContainerMenu(caster, hand, remote, title, rows, false);
            if (state.getBlock() instanceof ChestBlock || state.getBlock() instanceof BarrelBlock || state.getBlock() instanceof ShulkerBoxBlock) {
                WorldInteractionHandler.applyChestInteractionPenalty(caster, Vec3.atCenterOf(bp), 2);
            }
            return true;
        }

        return false;
    }

    public static boolean openRemoteMinecartContainer(ServerPlayer caster, MageHandEntity hand, AbstractMinecartContainer minecart) {
        if (caster == null || hand == null || minecart == null || !minecart.isAlive()) return false;
        ServerLevel level = caster.serverLevel();
        minecart.unpackChestVehicleLootTable(caster);
        Container remote = new MageHandRemoteContainer(minecart, level, null, minecart, null);
        openMageHandContainerMenu(caster, hand, remote, minecart.getDisplayName(), 3, false);
        WorldInteractionHandler.applyChestInteractionPenalty(caster, minecart.position(), 2);
        return true;
    }

    private static void performHandInteract(ServerPlayer caster, MageHandEntity hand) {
        ServerLevel level = caster.serverLevel();
        ItemStack held = hand.getHeldItem();
        Vec3 eye = hand.getEyePosition();
        Vec3 look = hand.getLookAngle();
        double reach = 2.8;
        boolean canLockpick = hand.isLegerdemainInvisible() || hasLegerdemain(caster);

        // 1. Передача предмета владельцу, если рука смотрит на него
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

        // 2. Взаимодействие с вагонеткой-сундуком (взлом крюком для Мистического ловкача или открытие)
        Vec3 endVec = eye.add(look.scale(reach));
        AABB cartSearch = hand.getBoundingBox().expandTowards(look.scale(reach)).inflate(0.5);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level, hand, eye, endVec, cartSearch,
                e -> e instanceof AbstractMinecartContainer && e.isAlive()
        );
        if (entityHit != null && entityHit.getEntity() instanceof AbstractMinecartContainer minecart) {
            if (minecart.getLootTable() != null && !minecart.getPersistentData().getBoolean("DndChestUnlocked")) {
                int dc = MinigameEventHandler.getChestLockDC(level, minecart.blockPosition(), minecart.getLootTable());
                if (dc > 0) {
                    if (canLockpick && held.is(Items.TRIPWIRE_HOOK)) {
                        ModEvents.unlockTutorial(caster, "lockpicking", true);
                        MinigameEventHandler.startLockpickProcess(caster, null, minecart.getId(), dc, false, true);
                    } else {
                        level.playSound(null, minecart.blockPosition(), SoundEvents.CHEST_LOCKED,
                                SoundSource.BLOCKS, 0.6F, 1.2F);
                        caster.displayClientMessage(Component.translatable("message.dndmod.chest_locked")
                                .withStyle(ChatFormatting.RED), true);
                    }
                    return;
                }
            }
            if (openRemoteMinecartContainer(caster, hand, minecart)) {
                return;
            }
        }

        // 3. Взаимодействие с блоками (запертые медные двери, сундуки/контейнеры, двери, рычаги, кнопки, люки)
        BlockHitResult hit = level.clip(new ClipContext(
                eye, endVec,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, hand
        ));
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos bp = hit.getBlockPos();
            BlockState state = level.getBlockState(bp);

            // 3a. Запертые медные двери в камерах испытаний
            int doorDc = TrialChamberDoorLockData.getLockedTrialChamberDoorDC(level, bp, state);
            if (doorDc > 0) {
                BlockPos basePos = TrialChamberDoorLockData.normalizeDoorPos(state, bp);
                if (canLockpick && held.is(Items.TRIPWIRE_HOOK)) {
                    ModEvents.unlockTutorial(caster, "lockpicking", true);
                    MinigameEventHandler.startLockpickProcess(caster, basePos, -1, doorDc, true, true);
                } else {
                    level.playSound(null, basePos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.6F, 1.2F);
                    caster.displayClientMessage(Component.translatable("message.dndmod.door_locked")
                            .withStyle(ChatFormatting.RED), true);
                }
                return;
            }

            // 3b. Сундуки, бочки, шалкеры, эндер-сундуки (проверка замка перед открытием)
            BlockEntity be = level.getBlockEntity(bp);
            if (be instanceof Container || state.getBlock() instanceof EnderChestBlock) {
                if (be instanceof RandomizableContainerBlockEntity rc) {
                    RandomizableContainerBlockEntity lockedContainer = rc;
                    BlockEntity lockedBe = be;
                    if (state.hasProperty(ChestBlock.TYPE)) {
                        ChestType chestType = state.getValue(ChestBlock.TYPE);
                        if (chestType != ChestType.SINGLE) {
                            Direction connectedDir = ChestBlock.getConnectedDirection(state);
                            BlockPos otherPos = bp.relative(connectedDir);
                            BlockEntity otherBe = level.getBlockEntity(otherPos);
                            if (otherBe instanceof RandomizableContainerBlockEntity otherRc
                                    && rc.getLootTable() == null && otherRc.getLootTable() != null) {
                                lockedContainer = otherRc;
                                lockedBe = otherBe;
                            }
                        }
                    }

                    if (lockedContainer.getLootTable() != null
                            && !lockedBe.getPersistentData().getBoolean("DndChestUnlocked")) {
                        int dc = MinigameEventHandler.getChestLockDC(level, lockedBe.getBlockPos(), lockedContainer.getLootTable());
                        if (dc > 0) {
                            if (canLockpick && held.is(Items.TRIPWIRE_HOOK)) {
                                ModEvents.unlockTutorial(caster, "lockpicking", true);
                                MinigameEventHandler.startLockpickProcess(caster, lockedBe.getBlockPos(), -1, dc, false, true);
                            } else {
                                level.playSound(null, lockedBe.getBlockPos(), SoundEvents.CHEST_LOCKED,
                                        SoundSource.BLOCKS, 0.6F, 1.2F);
                                caster.displayClientMessage(Component.translatable("message.dndmod.chest_locked")
                                        .withStyle(ChatFormatting.RED), true);
                            }
                            return;
                        }
                    }
                }

                if (openRemoteBlockContainer(caster, hand, bp)) {
                    return;
                }
            }

            // 3c. Прочие интерактивные блоки (незапертые двери, рычаги, кнопки, люки)
            InteractionResult res = state.useWithoutItem(level, caster, hit);
            if (res.consumesAction()) {
                return;
            }
        }

        // 4. Подбор ближайшего ItemEntity, если слот руки пуст
        if (held.isEmpty()) {
            AABB searchBox = new AABB(eye, endVec).inflate(0.85);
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

        // 5. Если целились в воздух / неинтерактивный блок и держим предмет — бросаем его вперёд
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
            // Даём 40 тиков после входа в мир на прогрузку чанков с ранее призванной рукой
            if (player.tickCount < 40) {
                return;
            }
            nbt.remove(NBT_HAND_UUID);
            if (nbt.getBoolean(NBT_CONTROLLING)) {
                stopControl(player);
            }
            return;
        }

        // Дистанция поддержания заклинания: 30 блоков (+ небольшой запас против дёрганья)
        if (hand.distanceToSqr(player) > (MAX_RANGE_BLOCKS + 1.5) * (MAX_RANGE_BLOCKS + 1.5)) {
            dismissHand(player);
            return;
        }

        if (isControlling(player)) {
            if (player.getPersistentData().getBoolean("IsInDeathSaves") || ModEffects.isIncapacitated(player)) {
                stopControl(player);
                return;
            }
            // Удерживаем реальное тело игрока на месте во время управления рукой
            player.xxa = 0.0F;
            player.zza = 0.0F;
            player.setJumping(false);
            player.setSprinting(false);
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
        }
    }
}
