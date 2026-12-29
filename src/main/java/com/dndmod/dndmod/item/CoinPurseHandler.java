package com.dndmod.dndmod.item;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/**
 * Единый обработчик автосбора и интеграции Кошеля:
 * - автоперенос изумрудов и кусочков изумруда при подборе с земли;
 * - перенос из сундуков/контейнеров при Shift+ЛКМ (из AbstractContainerMenuMixin);
 * - возврат/перенос валюты в слоты оплаты торговца и автосбор выручки при Shift-клике по результату торга.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class CoinPurseHandler {

    private CoinPurseHandler() {
    }

    public static boolean hasPurse(Player player) {
        if (player == null) return false;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (CoinPurseItem.isPurse(inv.getItem(i))) {
                return true;
            }
        }
        return false;
    }

    public static int tryInsertIntoPlayerPurse(Player player, ItemStack stack) {
        if (player == null || !CoinPurseItem.isCurrency(stack)) return 0;
        int totalInserted = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack candidate = inv.getItem(i);
            if (CoinPurseItem.isPurse(candidate)) {
                totalInserted += CoinPurseItem.addCurrency(candidate, stack);
            }
        }
        return totalInserted;
    }

    public static int extractFromPlayerPurse(Player player, boolean emerald, int maxCount) {
        if (player == null || maxCount <= 0) return 0;
        int remaining = maxCount;
        int extractedTotal = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack candidate = inv.getItem(i);
            if (!CoinPurseItem.isPurse(candidate)) continue;
            int avail = emerald ? CoinPurseItem.getEmeralds(candidate) : CoinPurseItem.getNuggets(candidate);
            if (avail <= 0) continue;
            int take = Math.min(avail, remaining);
            int curEm = CoinPurseItem.getEmeralds(candidate);
            int curNug = CoinPurseItem.getNuggets(candidate);
            if (emerald) {
                CoinPurseItem.setCounts(candidate, curEm - take, curNug);
            } else {
                CoinPurseItem.setCounts(candidate, curEm, curNug - take);
            }
            extractedTotal += take;
            remaining -= take;
        }
        return extractedTotal;
    }

    @SubscribeEvent
    public static void onItemPickup(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        if (player.level().isClientSide()) return;
        if (event.canPickup().isFalse()) return;

        ItemEntity itemEntity = event.getItemEntity();
        if (itemEntity.hasPickUpDelay()) return;
        if (itemEntity.getTarget() != null && !itemEntity.getTarget().equals(player.getUUID())) return;

        ItemStack stack = itemEntity.getItem();
        if (!CoinPurseItem.isCurrency(stack)) return;

        Item itemType = stack.getItem();
        int inserted = tryInsertIntoPlayerPurse(player, stack);
        if (inserted > 0) {
            player.take(itemEntity, inserted);
            player.awardStat(Stats.ITEM_PICKED_UP.get(itemType), inserted);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS,
                    0.2F, ((player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F);
            player.inventoryMenu.broadcastChanges();
            if (stack.isEmpty()) {
                itemEntity.discard();
                event.setCanPickup(TriState.FALSE);
            }
        }
    }

    public static void returnMerchantPaymentsToPurse(Player player, MerchantMenu menu) {
        if (player == null || player.level().isClientSide() || menu == null || !hasPurse(player)) return;
        boolean changed = false;
        for (int slotIdx = 0; slotIdx <= 1; slotIdx++) {
            Slot slot = menu.getSlot(slotIdx);
            if (slot != null && slot.hasItem() && CoinPurseItem.isCurrency(slot.getItem())) {
                ItemStack st = slot.getItem();
                if (tryInsertIntoPlayerPurse(player, st) > 0) {
                    if (st.isEmpty()) {
                        slot.set(ItemStack.EMPTY);
                    }
                    slot.setChanged();
                    changed = true;
                }
            }
        }
        if (changed) {
            menu.broadcastChanges();
        }
    }

    public static void fillMerchantPaymentFromPurse(ServerPlayer player, MerchantMenu menu, int offerIndex) {
        if (player == null || menu == null || !hasPurse(player)) return;
        if (offerIndex < 0 || offerIndex >= menu.getOffers().size()) return;

        MerchantOffer offer = menu.getOffers().get(offerIndex);
        boolean changed = fillSinglePaymentSlot(player, menu, 0, offer.getItemCostA());
        if (offer.getItemCostB().isPresent()) {
            changed |= fillSinglePaymentSlot(player, menu, 1, offer.getItemCostB().get());
        }
        if (changed) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS,
                    0.7F, 0.9F + player.getRandom().nextFloat() * 0.25F);
            menu.broadcastChanges();
        }
    }

    private static boolean fillSinglePaymentSlot(ServerPlayer player, MerchantMenu menu, int slotIdx, ItemCost cost) {
        Item costItem = cost.item().value();
        boolean emerald;
        if (costItem == Items.EMERALD) {
            emerald = true;
        } else if (costItem == ModItems.EMERALD_NUGGET.get()) {
            emerald = false;
        } else {
            return false;
        }

        Slot paySlot = menu.getSlot(slotIdx);
        ItemStack existing = paySlot.getItem();
        if (!existing.isEmpty() && !cost.test(existing)) {
            return false;
        }

        Item targetItem = emerald ? Items.EMERALD : ModItems.EMERALD_NUGGET.get();
        int maxStack = Math.min(targetItem.getDefaultMaxStackSize(), paySlot.getMaxStackSize());
        int space = maxStack - existing.getCount();
        if (space <= 0) {
            return false;
        }

        int pulled = extractFromPlayerPurse(player, emerald, space);
        if (pulled <= 0) {
            return false;
        }
        if (existing.isEmpty()) {
            paySlot.set(new ItemStack(targetItem, pulled));
        } else {
            existing.grow(pulled);
        }
        paySlot.setChanged();
        return true;
    }
}
