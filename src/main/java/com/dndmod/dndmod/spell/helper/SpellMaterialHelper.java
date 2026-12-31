package com.dndmod.dndmod.spell.helper;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;

import java.util.ArrayList;
import java.util.List;

/**
 * Проверка наличия и списание материальных компонентов (предмет / изумруды) для заклинаний,
 * включая вложенные предметы в мешочках (Bundle) и неактивных хотбарах.
 */
public final class SpellMaterialHelper {

    private SpellMaterialHelper() {}

    public static boolean hasRequiredMaterials(Player player, ItemStack requiredMaterialItem, int emeraldCost) {
        if (player == null || player.isCreative()) return true;

        if (requiredMaterialItem != null && !requiredMaterialItem.isEmpty()) {
            if (countMatchingItems(player, requiredMaterialItem) < requiredMaterialItem.getCount()) {
                return false;
            }
        }
        if (emeraldCost > 0) {
            if (countMatchingItems(player, new ItemStack(Items.EMERALD)) < emeraldCost) {
                return false;
            }
        }
        return true;
    }

    public static void consumeMaterials(Player player, ItemStack requiredMaterialItem, int emeraldCost) {
        if (player == null || player.isCreative()) return;

        if (requiredMaterialItem != null && !requiredMaterialItem.isEmpty()) {
            consumeMatchingItems(player, requiredMaterialItem, requiredMaterialItem.getCount());
        }
        if (emeraldCost > 0) {
            consumeMatchingItems(player, new ItemStack(Items.EMERALD), emeraldCost);
        }
    }

    private static boolean matchesMaterial(ItemStack candidate, ItemStack template) {
        if (candidate.isEmpty() || template.isEmpty()) return false;
        if (candidate.is(template.getItem())) return true;
        // Любой цвет овечьей шерсти подходит в качестве компонента «кусок овечьей шерсти».
        return template.is(ItemTags.WOOL) && candidate.is(ItemTags.WOOL);
    }

    public static int countMatchingItems(Player player, ItemStack template) {
        int found = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (!invStack.isEmpty() && matchesMaterial(invStack, template)) {
                found += invStack.getCount();
            }
        }
        return found;
    }

    public static void consumeMatchingItems(Player player, ItemStack template, int amount) {
        int left = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (!invStack.isEmpty() && matchesMaterial(invStack, template)) {
                int take = Math.min(left, invStack.getCount());
                invStack.shrink(take);
                left -= take;
            }
        }
    }

    public static int countMatchingItemsDeep(Player player, ItemStack template) {
        if (player == null || template == null || template.isEmpty()) return 0;
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (invStack.isEmpty()) continue;
            if (matchesMaterial(invStack, template)) {
                count += invStack.getCount();
            } else {
                count += countInBundle(invStack, template);
            }
        }

        int activeLayout = ModEvents.getActiveLayout(player);
        CompoundTag tag = ModEvents.getPersistedData(player);
        for (int layout = 0; layout <= 2; layout++) {
            if (layout == activeLayout) continue;
            String key = layoutKey(layout);
            if (!tag.contains(key, Tag.TAG_LIST)) continue;
            ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag itemTag = list.getCompound(i);
                if (!itemTag.contains("Item", Tag.TAG_COMPOUND)) continue;
                ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), itemTag.getCompound("Item"));
                if (stackInLayout.isEmpty()) continue;
                if (matchesMaterial(stackInLayout, template)) {
                    count += stackInLayout.getCount();
                } else {
                    count += countInBundle(stackInLayout, template);
                }
            }
        }
        return count;
    }

    public static void consumeMatchingItemsDeep(Player player, ItemStack template, int amount) {
        if (player == null || template == null || template.isEmpty() || amount <= 0) return;
        int toRemove = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && toRemove > 0; i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (invStack.isEmpty()) continue;
            if (matchesMaterial(invStack, template)) {
                int take = Math.min(toRemove, invStack.getCount());
                invStack.shrink(take);
                toRemove -= take;
            } else {
                toRemove = consumeFromBundle(invStack, template, toRemove);
            }
        }

        if (toRemove <= 0) return;
        int activeLayout = ModEvents.getActiveLayout(player);
        CompoundTag tag = ModEvents.getPersistedData(player);
        for (int layout = 0; layout <= 2 && toRemove > 0; layout++) {
            if (layout == activeLayout) continue;
            String key = layoutKey(layout);
            if (!tag.contains(key, Tag.TAG_LIST)) continue;
            ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
            boolean changed = false;
            for (int i = 0; i < list.size() && toRemove > 0; i++) {
                CompoundTag itemTag = list.getCompound(i);
                if (!itemTag.contains("Item", Tag.TAG_COMPOUND)) continue;
                ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), itemTag.getCompound("Item"));
                if (stackInLayout.isEmpty()) continue;
                if (matchesMaterial(stackInLayout, template)) {
                    int take = Math.min(toRemove, stackInLayout.getCount());
                    stackInLayout.shrink(take);
                    toRemove -= take;
                    if (stackInLayout.isEmpty()) {
                        itemTag.remove("Item");
                    } else {
                        Tag savedTag = stackInLayout.saveOptional(player.registryAccess());
                        if (savedTag instanceof CompoundTag newCTag) {
                            itemTag.put("Item", newCTag);
                        }
                    }
                    changed = true;
                } else {
                    int prev = toRemove;
                    toRemove = consumeFromBundle(stackInLayout, template, toRemove);
                    if (toRemove != prev) {
                        Tag savedTag = stackInLayout.saveOptional(player.registryAccess());
                        if (savedTag instanceof CompoundTag newCTag) {
                            itemTag.put("Item", newCTag);
                        }
                        changed = true;
                    }
                }
            }
            if (changed) {
                tag.put(key, list);
            }
        }
    }

    private static String layoutKey(int layout) {
        return switch (layout) {
            case 1 -> "DndHotbarAction";
            case 2 -> "DndHotbarBonus";
            default -> "DndHotbarNormal";
        };
    }

    private static int countInBundle(ItemStack bundleStack, ItemStack template) {
        BundleContents bundle = bundleStack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle == null) return 0;
        int count = 0;
        for (ItemStack inner : bundle.items()) {
            if (!inner.isEmpty() && matchesMaterial(inner, template)) {
                count += inner.getCount();
            }
        }
        return count;
    }

    private static int consumeFromBundle(ItemStack bundleStack, ItemStack template, int toRemove) {
        BundleContents bundle = bundleStack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle == null || toRemove <= 0) return toRemove;
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack inner : bundle.items()) {
            items.add(inner.copy());
        }
        boolean changed = false;
        for (ItemStack inner : items) {
            if (toRemove <= 0) break;
            if (!inner.isEmpty() && matchesMaterial(inner, template)) {
                int take = Math.min(toRemove, inner.getCount());
                inner.shrink(take);
                toRemove -= take;
                changed = true;
            }
        }
        if (changed) {
            items.removeIf(ItemStack::isEmpty);
            bundleStack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
        }
        return toRemove;
    }
}
