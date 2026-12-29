package com.dndmod.dndmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Кошель — аналог мешка (Bundle), но исключительно для валюты:
 * обычных изумрудов (Items.EMERALD) и кусочков изумруда (ModItems.EMERALD_NUGGET).
 * Хранит до 1 000 000 000 единиц каждого типа валюты без переполнения int.
 */
public class CoinPurseItem extends Item {

    public static final String KEY_EMERALDS = "PurseEmeralds";
    public static final String KEY_NUGGETS = "PurseNuggets";
    public static final int MAX_PER_TYPE = 1_000_000_000;
    private static final int MAX_DROPPED_STACKS = 64;

    public CoinPurseItem(Properties properties) {
        super(properties);
    }

    public static boolean isPurse(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof CoinPurseItem;
    }

    public static boolean isEmerald(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(Items.EMERALD);
    }

    public static boolean isEmeraldNugget(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(ModItems.EMERALD_NUGGET.get());
    }

    public static boolean isCurrency(ItemStack stack) {
        return isEmerald(stack) || isEmeraldNugget(stack);
    }

    public static int getEmeralds(ItemStack purse) {
        if (!isPurse(purse)) return 0;
        CustomData cd = purse.get(DataComponents.CUSTOM_DATA);
        return cd == null ? 0 : Math.max(0, cd.copyTag().getInt(KEY_EMERALDS));
    }

    public static int getNuggets(ItemStack purse) {
        if (!isPurse(purse)) return 0;
        CustomData cd = purse.get(DataComponents.CUSTOM_DATA);
        return cd == null ? 0 : Math.max(0, cd.copyTag().getInt(KEY_NUGGETS));
    }

    public static void setCounts(ItemStack purse, int emeralds, int nuggets) {
        if (!isPurse(purse)) return;
        CustomData cd = purse.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = cd != null ? cd.copyTag() : new CompoundTag();
        tag.putInt(KEY_EMERALDS, Math.max(0, Math.min(MAX_PER_TYPE, emeralds)));
        tag.putInt(KEY_NUGGETS, Math.max(0, Math.min(MAX_PER_TYPE, nuggets)));
        purse.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /**
     * Переносит валюту из source в purse, уменьшая source. Возвращает количество добавленных единиц.
     */
    public static int addCurrency(ItemStack purse, ItemStack source) {
        if (!isPurse(purse) || !isCurrency(source)) return 0;
        boolean emerald = isEmerald(source);
        int emeralds = getEmeralds(purse);
        int nuggets = getNuggets(purse);
        int current = emerald ? emeralds : nuggets;
        int space = MAX_PER_TYPE - current;
        if (space <= 0) return 0;
        int toAdd = Math.min(space, source.getCount());
        if (toAdd <= 0) return 0;
        if (emerald) {
            setCounts(purse, emeralds + toAdd, nuggets);
        } else {
            setCounts(purse, emeralds, nuggets + toAdd);
        }
        source.shrink(toAdd);
        return toAdd;
    }

    /**
     * Извлекает до maxCount (не более одного стака) изумрудов или кусочков из кошеля.
     */
    public static ItemStack extractCurrency(ItemStack purse, boolean emerald, int maxCount) {
        if (!isPurse(purse) || maxCount <= 0) return ItemStack.EMPTY;
        int emeralds = getEmeralds(purse);
        int nuggets = getNuggets(purse);
        int available = emerald ? emeralds : nuggets;
        if (available <= 0) return ItemStack.EMPTY;
        Item item = emerald ? Items.EMERALD : ModItems.EMERALD_NUGGET.get();
        int take = Math.min(Math.min(available, maxCount), item.getDefaultMaxStackSize());
        if (take <= 0) return ItemStack.EMPTY;
        if (emerald) {
            setCounts(purse, emeralds - take, nuggets);
        } else {
            setCounts(purse, emeralds, nuggets - take);
        }
        return new ItemStack(item, take);
    }

    /**
     * Извлекает следующий доступный стак (сначала изумруды, затем кусочки).
     */
    public static ItemStack extractNextStack(ItemStack purse) {
        if (!isPurse(purse)) return ItemStack.EMPTY;
        if (getEmeralds(purse) > 0) {
            return extractCurrency(purse, true, Items.EMERALD.getDefaultMaxStackSize());
        }
        if (getNuggets(purse) > 0) {
            return extractCurrency(purse, false, ModItems.EMERALD_NUGGET.get().getDefaultMaxStackSize());
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack purse, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY) {
            return false;
        }
        ItemStack slotStack = slot.getItem();
        if (slotStack.isEmpty()) {
            ItemStack extracted = extractNextStack(purse);
            if (!extracted.isEmpty()) {
                ItemStack remainder = slot.safeInsert(extracted);
                if (!remainder.isEmpty()) {
                    addCurrency(purse, remainder);
                }
                if (remainder.getCount() < extracted.getCount()) {
                    playRemoveSound(player);
                    return true;
                }
            }
            return false;
        }
        if (isCurrency(slotStack) && slot.mayPickup(player)) {
            int inserted = addCurrency(purse, slotStack);
            if (inserted > 0) {
                if (slotStack.isEmpty()) {
                    slot.setByPlayer(ItemStack.EMPTY);
                }
                slot.setChanged();
                playInsertSound(player);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack purse, ItemStack other, Slot slot,
                                            ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
            return false;
        }
        if (other.isEmpty()) {
            ItemStack extracted = extractNextStack(purse);
            if (!extracted.isEmpty()) {
                access.set(extracted);
                playRemoveSound(player);
                return true;
            }
            return false;
        }
        if (isCurrency(other)) {
            int inserted = addCurrency(purse, other);
            if (inserted > 0) {
                playInsertSound(player);
                return true;
            }
        }
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack purse = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            if (player.isShiftKeyDown()) {
                ItemStack extracted = extractNextStack(purse);
                if (!extracted.isEmpty()) {
                    if (!player.getInventory().add(extracted)) {
                        player.drop(extracted, true);
                    }
                    player.inventoryMenu.broadcastChanges();
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS,
                            0.8F, 0.8F + level.getRandom().nextFloat() * 0.4F);
                    return InteractionResultHolder.sidedSuccess(purse, false);
                }
            }
            player.displayClientMessage(
                    Component.translatable("message.dndmod.coin_purse.balance", getEmeralds(purse), getNuggets(purse))
                            .withStyle(ChatFormatting.GREEN),
                    true);
        }
        return InteractionResultHolder.sidedSuccess(purse, level.isClientSide());
    }

    @Override
    public void onDestroyed(ItemEntity itemEntity) {
        ItemStack purse = itemEntity.getItem();
        int emeralds = getEmeralds(purse);
        int nuggets = getNuggets(purse);
        if (emeralds <= 0 && nuggets <= 0) {
            return;
        }
        List<ItemStack> drops = new ArrayList<>();
        int stacksAdded = 0;
        int emMax = Items.EMERALD.getDefaultMaxStackSize();
        while (emeralds > 0 && stacksAdded < MAX_DROPPED_STACKS) {
            int count = Math.min(emeralds, emMax);
            drops.add(new ItemStack(Items.EMERALD, count));
            emeralds -= count;
            stacksAdded++;
        }
        int nugMax = ModItems.EMERALD_NUGGET.get().getDefaultMaxStackSize();
        while (nuggets > 0 && stacksAdded < MAX_DROPPED_STACKS) {
            int count = Math.min(nuggets, nugMax);
            drops.add(new ItemStack(ModItems.EMERALD_NUGGET.get(), count));
            nuggets -= count;
            stacksAdded++;
        }
        if (!drops.isEmpty()) {
            ItemUtils.onContainerDestroyed(itemEntity, drops);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.dndmod.coin_purse.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.dndmod.coin_purse.emeralds", getEmeralds(stack))
                .withStyle(ChatFormatting.GREEN));
        tooltipComponents.add(Component.translatable("tooltip.dndmod.coin_purse.nuggets", getNuggets(stack))
                .withStyle(ChatFormatting.DARK_GREEN));
        tooltipComponents.add(Component.translatable("tooltip.dndmod.coin_purse.hint")
                .withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static void playRemoveSound(Player player) {
        player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
    }

    private static void playInsertSound(Player player) {
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
    }
}
