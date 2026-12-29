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
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Кошель — аналог мешка (Bundle) с 6 реальными слотами для валюты (до 99 шт. в каждом слоте):
 * обычные изумруды (Items.EMERALD) и кусочки изумруда (ModItems.EMERALD_NUGGET).
 * Общая сумма нигде не выводится — при наведении отображается сетка 3×2 как у мешка.
 */
public class CoinPurseItem extends Item {

    public static final int MAX_SLOTS = 6;
    public static final int MAX_PER_SLOT = 99;

    public static final byte TYPE_EMPTY = 0;
    public static final byte TYPE_EMERALD = 1;
    public static final byte TYPE_NUGGET = 2;

    public static final String KEY_SLOT_TYPES = "PurseSlotTypes";
    public static final String KEY_SLOT_COUNTS = "PurseSlotCounts";
    // Ключи старого формата для плавной миграции существующих кошелей в 6 слотов.
    private static final String LEGACY_KEY_EMERALDS = "PurseEmeralds";
    private static final String LEGACY_KEY_NUGGETS = "PurseNuggets";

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

    private static final class SlotData {
        final byte[] types = new byte[MAX_SLOTS];
        final int[] counts = new int[MAX_SLOTS];
    }

    private static SlotData readSlots(ItemStack purse) {
        SlotData data = new SlotData();
        if (!isPurse(purse)) return data;
        CustomData cd = purse.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return data;
        CompoundTag tag = cd.copyTag();
        if (tag.contains(KEY_SLOT_TYPES, 7) && tag.contains(KEY_SLOT_COUNTS, 11)) {
            byte[] savedTypes = tag.getByteArray(KEY_SLOT_TYPES);
            int[] savedCounts = tag.getIntArray(KEY_SLOT_COUNTS);
            for (int i = 0; i < MAX_SLOTS; i++) {
                byte t = i < savedTypes.length ? savedTypes[i] : TYPE_EMPTY;
                int c = i < savedCounts.length ? savedCounts[i] : 0;
                if ((t == TYPE_EMERALD || t == TYPE_NUGGET) && c > 0) {
                    data.types[i] = t;
                    data.counts[i] = Math.min(MAX_PER_SLOT, c);
                } else {
                    data.types[i] = TYPE_EMPTY;
                    data.counts[i] = 0;
                }
            }
            return data;
        }
        // Миграция со старых счётчиков (PurseEmeralds / PurseNuggets) в 6 слотов по 99.
        int legacyEm = Math.max(0, tag.getInt(LEGACY_KEY_EMERALDS));
        int legacyNug = Math.max(0, tag.getInt(LEGACY_KEY_NUGGETS));
        int idx = 0;
        while (legacyEm > 0 && idx < MAX_SLOTS) {
            int put = Math.min(MAX_PER_SLOT, legacyEm);
            data.types[idx] = TYPE_EMERALD;
            data.counts[idx] = put;
            legacyEm -= put;
            idx++;
        }
        while (legacyNug > 0 && idx < MAX_SLOTS) {
            int put = Math.min(MAX_PER_SLOT, legacyNug);
            data.types[idx] = TYPE_NUGGET;
            data.counts[idx] = put;
            legacyNug -= put;
            idx++;
        }
        return data;
    }

    private static void compactSlots(SlotData data) {
        byte[] newTypes = new byte[MAX_SLOTS];
        int[] newCounts = new int[MAX_SLOTS];
        int out = 0;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if ((data.types[i] == TYPE_EMERALD || data.types[i] == TYPE_NUGGET) && data.counts[i] > 0) {
                newTypes[out] = data.types[i];
                newCounts[out] = Math.min(MAX_PER_SLOT, data.counts[i]);
                out++;
            }
        }
        System.arraycopy(newTypes, 0, data.types, 0, MAX_SLOTS);
        System.arraycopy(newCounts, 0, data.counts, 0, MAX_SLOTS);
    }

    private static void writeSlots(ItemStack purse, SlotData data) {
        if (!isPurse(purse)) return;
        compactSlots(data);
        CustomData cd = purse.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = cd != null ? cd.copyTag() : new CompoundTag();
        tag.remove(LEGACY_KEY_EMERALDS);
        tag.remove(LEGACY_KEY_NUGGETS);
        tag.putByteArray(KEY_SLOT_TYPES, data.types.clone());
        tag.putIntArray(KEY_SLOT_COUNTS, data.counts.clone());
        purse.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static List<ItemStack> getSlotStacks(ItemStack purse) {
        SlotData data = readSlots(purse);
        List<ItemStack> result = new ArrayList<>(MAX_SLOTS);
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (data.types[i] == TYPE_EMERALD && data.counts[i] > 0) {
                result.add(new ItemStack(Items.EMERALD, data.counts[i]));
            } else if (data.types[i] == TYPE_NUGGET && data.counts[i] > 0) {
                result.add(new ItemStack(ModItems.EMERALD_NUGGET.get(), data.counts[i]));
            } else {
                result.add(ItemStack.EMPTY);
            }
        }
        return result;
    }

    /** Возвращает только заполненные слоты (0..6), чтобы в тултипе не показывались лишние пустые ячейки. */
    public static List<ItemStack> getNonEmptySlotStacks(ItemStack purse) {
        List<ItemStack> filled = new ArrayList<>(MAX_SLOTS);
        for (ItemStack st : getSlotStacks(purse)) {
            if (!st.isEmpty()) {
                filled.add(st);
            }
        }
        return filled;
    }

    /** Внутренний серверный подсчёт изумрудов (игроку напрямую не показывается). */
    public static int getEmeralds(ItemStack purse) {
        SlotData data = readSlots(purse);
        int sum = 0;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (data.types[i] == TYPE_EMERALD) {
                sum += data.counts[i];
            }
        }
        return sum;
    }

    /** Внутренний серверный подсчёт кусочков изумруда (игроку напрямую не показывается). */
    public static int getNuggets(ItemStack purse) {
        SlotData data = readSlots(purse);
        int sum = 0;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (data.types[i] == TYPE_NUGGET) {
                sum += data.counts[i];
            }
        }
        return sum;
    }

    /**
     * Добавляет валюту из source в 6 слотов кошеля (сначала добивает неполные стаки того же типа, затем пустые слоты).
     * Возвращает фактически помещённое количество.
     */
    public static int addCurrency(ItemStack purse, ItemStack source) {
        if (!isPurse(purse) || !isCurrency(source)) return 0;
        byte targetType = isEmerald(source) ? TYPE_EMERALD : TYPE_NUGGET;
        SlotData data = readSlots(purse);
        int remaining = source.getCount();
        int inserted = 0;

        for (int i = 0; i < MAX_SLOTS && remaining > 0; i++) {
            if (data.types[i] == targetType && data.counts[i] < MAX_PER_SLOT) {
                int space = MAX_PER_SLOT - data.counts[i];
                int add = Math.min(space, remaining);
                data.counts[i] += add;
                remaining -= add;
                inserted += add;
            }
        }
        for (int i = 0; i < MAX_SLOTS && remaining > 0; i++) {
            if (data.types[i] == TYPE_EMPTY || data.counts[i] <= 0) {
                int add = Math.min(MAX_PER_SLOT, remaining);
                data.types[i] = targetType;
                data.counts[i] = add;
                remaining -= add;
                inserted += add;
            }
        }

        if (inserted > 0) {
            source.shrink(inserted);
            writeSlots(purse, data);
        }
        return inserted;
    }

    /**
     * Извлекает до maxCount (может брать сразу из нескольких слотов) и возвращает точное количество.
     */
    public static int extractCurrencyRaw(ItemStack purse, boolean emerald, int maxCount) {
        if (!isPurse(purse) || maxCount <= 0) return 0;
        byte targetType = emerald ? TYPE_EMERALD : TYPE_NUGGET;
        SlotData data = readSlots(purse);
        int remaining = maxCount;
        int takenTotal = 0;

        // Сначала забираем из неполных стаков (снизу вверх по размеру), чтобы полные стаки 99 оставались аккуратными.
        for (int pass = 0; pass < 2 && remaining > 0; pass++) {
            for (int i = MAX_SLOTS - 1; i >= 0 && remaining > 0; i--) {
                if (data.types[i] != targetType || data.counts[i] <= 0) continue;
                boolean isPartial = data.counts[i] < MAX_PER_SLOT;
                if ((pass == 0 && !isPartial) || (pass == 1 && isPartial)) continue;
                int take = Math.min(data.counts[i], remaining);
                data.counts[i] -= take;
                if (data.counts[i] <= 0) {
                    data.types[i] = TYPE_EMPTY;
                    data.counts[i] = 0;
                }
                remaining -= take;
                takenTotal += take;
            }
        }

        if (takenTotal > 0) {
            writeSlots(purse, data);
        }
        return takenTotal;
    }

    /**
     * Извлекает до одного стака (максимум 99 шт.) указанного типа валюты.
     */
    public static ItemStack extractCurrency(ItemStack purse, boolean emerald, int maxCount) {
        if (!isPurse(purse) || maxCount <= 0) return ItemStack.EMPTY;
        int clamped = Math.min(maxCount, MAX_PER_SLOT);
        int taken = extractCurrencyRaw(purse, emerald, clamped);
        if (taken <= 0) return ItemStack.EMPTY;
        return new ItemStack(emerald ? Items.EMERALD : ModItems.EMERALD_NUGGET.get(), taken);
    }

    /**
     * Извлекает последний непустой слот целиком (LIFO, как у ванильного мешка).
     */
    public static ItemStack extractNextStack(ItemStack purse) {
        if (!isPurse(purse)) return ItemStack.EMPTY;
        SlotData data = readSlots(purse);
        for (int i = MAX_SLOTS - 1; i >= 0; i--) {
            if ((data.types[i] == TYPE_EMERALD || data.types[i] == TYPE_NUGGET) && data.counts[i] > 0) {
                Item item = data.types[i] == TYPE_EMERALD ? Items.EMERALD : ModItems.EMERALD_NUGGET.get();
                int count = data.counts[i];
                data.types[i] = TYPE_EMPTY;
                data.counts[i] = 0;
                writeSlots(purse, data);
                return new ItemStack(item, count);
            }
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
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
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
                return InteractionResultHolder.pass(purse);
            }
            return InteractionResultHolder.sidedSuccess(purse, true);
        }
        return InteractionResultHolder.pass(purse);
    }

    @Override
    public void onDestroyed(ItemEntity itemEntity) {
        List<ItemStack> drops = new ArrayList<>();
        for (ItemStack stack : getSlotStacks(itemEntity.getItem())) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        if (!drops.isEmpty()) {
            ItemUtils.onContainerDestroyed(itemEntity, drops);
        }
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        List<ItemStack> filled = getNonEmptySlotStacks(stack);
        if (filled.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CoinPurseTooltip(filled));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.dndmod.coin_purse.desc")
                .withStyle(ChatFormatting.GRAY));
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
