package com.dndmod.dndmod.economy;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.CoinPurseItem;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

import java.util.List;

/**
 * Универсальный фильтр торгов (совместим с ваниллой и любыми модами):
 * оставляет только предложения, где слева есть изумруды или кусочки изумруда (продажа товаров/услуг игроку).
 * Торги вида «товар -> изумруды» (покупка у игрока) полностью удаляются.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class VillagerTradeFilterHandler {

    private VillagerTradeFilterHandler() {
    }

    public static boolean isAllowedOffer(MerchantOffer offer) {
        if (offer == null) {
            return false;
        }
        ItemStack costA = offer.getBaseCostA();
        ItemStack costB = offer.getCostB();
        return CoinPurseItem.isCurrency(costA) || CoinPurseItem.isCurrency(costB);
    }

    public static VillagerTrades.ItemListing wrapListing(VillagerTrades.ItemListing original) {
        if (original == null) {
            return null;
        }
        return (trader, random) -> {
            MerchantOffer offer = original.getOffer(trader, random);
            return isAllowedOffer(offer) ? offer : null;
        };
    }

    public static void filterOffersInPlace(MerchantOffers offers) {
        if (offers == null || offers.isEmpty()) {
            return;
        }
        offers.removeIf(offer -> !isAllowedOffer(offer));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onVillagerTrades(VillagerTradesEvent event) {
        var tradesMap = event.getTrades();
        for (int level : tradesMap.keySet()) {
            List<VillagerTrades.ItemListing> list = tradesMap.get(level);
            if (list == null || list.isEmpty()) continue;
            for (int i = 0; i < list.size(); i++) {
                VillagerTrades.ItemListing orig = list.get(i);
                if (orig != null) {
                    list.set(i, wrapListing(orig));
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWandererTrades(WandererTradesEvent event) {
        wrapListInPlace(event.getGenericTrades());
        wrapListInPlace(event.getRareTrades());
    }

    private static void wrapListInPlace(List<VillagerTrades.ItemListing> list) {
        if (list == null || list.isEmpty()) return;
        for (int i = 0; i < list.size(); i++) {
            VillagerTrades.ItemListing orig = list.get(i);
            if (orig != null) {
                list.set(i, wrapListing(orig));
            }
        }
    }
}
