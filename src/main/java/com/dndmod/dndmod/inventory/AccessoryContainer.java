package com.dndmod.dndmod.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.NonNullList;
import com.dndmod.dndmod.event.ModEvents;

public class AccessoryContainer implements Container {
    private final Player player;
    private final NonNullList<ItemStack> stacks = NonNullList.withSize(4, ItemStack.EMPTY);

    public AccessoryContainer(Player player) {
        this.player = player;
        this.load();
    }

    private void load() {
        CompoundTag persist = ModEvents.getPersistedData(player);
        if (persist.contains("DndAccessories", 9)) {
            ListTag list = persist.getList("DndAccessories", 10);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag itemTag = list.getCompound(i);
                int slot = itemTag.getInt("Slot");
                if (slot >= 0 && slot < 4) {
                    stacks.set(slot, ItemStack.parseOptional(player.registryAccess(), itemTag.getCompound("Item")));
                }
            }
        }
    }

    public void save() {
        CompoundTag persist = ModEvents.getPersistedData(player);
        ListTag list = new ListTag();
        for (int i = 0; i < 4; i++) {
            ItemStack stack = stacks.get(i);
            if (!stack.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                itemTag.put("Item", stack.save(player.registryAccess()));
                list.add(itemTag);
            }
        }
        persist.put("DndAccessories", list);
    }

    @Override
    public int getContainerSize() { return 4; }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return stacks.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(stacks, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack result = ContainerHelper.takeItem(stacks, slot);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        stacks.set(slot, stack);
        setChanged();
    }

    @Override
    public void setChanged() {
        this.save();
    }

    @Override
    public boolean stillValid(Player player) { return true; }

    @Override
    public void clearContent() {
        stacks.clear();
        setChanged();
    }
}
