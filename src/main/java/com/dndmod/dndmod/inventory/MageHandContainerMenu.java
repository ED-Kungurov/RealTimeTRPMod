package com.dndmod.dndmod.inventory;

import com.dndmod.dndmod.entity.MageHandEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Меню контейнера, открытого через «Волшебную руку»:
 * показывает содержимое сундука/бочки/шалкера/эндер-сундука и ТОЛЬКО 1 слот самой руки (без инвентаря игрока).
 */
public class MageHandContainerMenu extends AbstractContainerMenu {

    private final Container chestContainer;
    private final Container handSlotContainer;
    @Nullable
    private final MageHandEntity handEntity;
    private final int rows;

    /**
     * Клиентский конструктор, вызываемый IMenuTypeExtension.
     */
    public MageHandContainerMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        this(
                containerId,
                playerInventory.player,
                new SimpleContainer(Mth.clamp(buf.readByte(), 1, 6) * 9),
                new SimpleContainer(1),
                null,
                -1,
                buf.readBoolean(),
                true
        );
    }

    /**
     * Серверный конструктор.
     */
    public MageHandContainerMenu(
            int containerId,
            Player player,
            Container chestContainer,
            Container handSlotContainer,
            @Nullable MageHandEntity handEntity,
            int rows,
            boolean shulkerRules
    ) {
        this(containerId, player, chestContainer, handSlotContainer, handEntity, rows, shulkerRules, false);
    }

    private MageHandContainerMenu(
            int containerId,
            Player player,
            Container chestContainer,
            Container handSlotContainer,
            @Nullable MageHandEntity handEntity,
            int rows,
            boolean shulkerRules,
            boolean clientSide
    ) {
        super(ModMenus.MAGE_HAND_CONTAINER.get(), containerId);
        this.chestContainer = chestContainer;
        this.handSlotContainer = handSlotContainer;
        this.handEntity = handEntity;
        this.rows = rows > 0 ? Mth.clamp(rows, 1, 6) : Mth.clamp(chestContainer.getContainerSize() / 9, 1, 6);

        if (!clientSide) {
            chestContainer.startOpen(player);
        }

        // Слоты открытого контейнера (0 .. rows*9 - 1)
        for (int row = 0; row < this.rows; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIdx = col + row * 9;
                int x = 8 + col * 18;
                int y = 18 + row * 18;
                if (shulkerRules) {
                    this.addSlot(new ShulkerBoxSlot(chestContainer, slotIdx, x, y));
                } else {
                    this.addSlot(new Slot(chestContainer, slotIdx, x, y));
                }
            }
        }

        // Единственный слот «Волшебной руки» строго по центру под сундуком
        this.addSlot(new Slot(handSlotContainer, 0, 80, this.rows * 18 + 32));
    }

    public int getRows() {
        return rows;
    }

    @Override
    public boolean stillValid(Player player) {
        return chestContainer.stillValid(player) && handSlotContainer.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int chestSize = this.rows * 9;

        if (index < chestSize) {
            // Из сундука → в единственный слот руки
            if (!this.moveItemStackTo(stack, chestSize, chestSize + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Из слота руки → обратно в сундук
            if (!this.moveItemStackTo(stack, 0, chestSize, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void removed(Player player) {
        if (!player.level().isClientSide()) {
            ItemStack carried = this.getCarried();
            if (!carried.isEmpty()) {
                // Не телепортируем предмет с курсора в далёкий инвентарь игрока:
                // сначала пробуем положить в слот руки, затем обратно в сундук, иначе бросаем у самой руки.
                ItemStack remaining = carried.copy();
                int chestSize = this.rows * 9;

                Slot handSlot = this.slots.get(chestSize);
                if (handSlot.getItem().isEmpty()) {
                    handSlot.set(remaining.copy());
                    remaining = ItemStack.EMPTY;
                } else if (ItemStack.isSameItemSameComponents(handSlot.getItem(), remaining)) {
                    ItemStack cur = handSlot.getItem().copy();
                    int space = Math.min(cur.getMaxStackSize(), handSlot.getMaxStackSize()) - cur.getCount();
                    if (space > 0) {
                        int move = Math.min(space, remaining.getCount());
                        cur.grow(move);
                        handSlot.set(cur);
                        remaining.shrink(move);
                    }
                }

                if (!remaining.isEmpty()) {
                    this.moveItemStackTo(remaining, 0, chestSize, false);
                }

                if (!remaining.isEmpty()) {
                    double dx = handEntity != null ? handEntity.getX() : player.getX();
                    double dy = handEntity != null ? handEntity.getY() + 0.15 : player.getY() + 0.5;
                    double dz = handEntity != null ? handEntity.getZ() : player.getZ();
                    ItemEntity drop = new ItemEntity(player.level(), dx, dy, dz, remaining);
                    drop.setDefaultPickUpDelay();
                    player.level().addFreshEntity(drop);
                }

                this.setCarried(ItemStack.EMPTY);
            }
            this.chestContainer.stopOpen(player);
        }
        super.removed(player);
    }
}
