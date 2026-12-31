package com.dndmod.dndmod.economy;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.CoinPurseItem;
import com.dndmod.dndmod.item.ItemIdentificationManager;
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

    /**
     * Раскрывает зачарованные предметы/книги и свитки заклинаний в витрине торговца ещё до покупки.
     * Загадочное рагу, черепки, узоры флагов и пластинки намеренно не затрагиваются.
     */
    private static void revealMerchantOfferResult(MerchantOffer offer) {
        if (offer == null) {
            return;
        }
        ItemStack result = offer.getResult();
        if (result == null || result.isEmpty()) {
            return;
        }
        // БАГФИКС: Ранее зачарованные книги/предметы у библиотекаря и других торговцев помечались
        // опознанными только в MerchantResultSlotMixin.onTake (уже ПОСЛЕ покупки).
        // ПРИЧИНА: Игрок не видел, какие чары покупает, и брал товар вслепую. Раскрываем их
        // при формировании и фильтрации списка сделок (с защитой от повторной перезаписи NBT).
        ItemIdentificationManager.IdentificationType type = ItemIdentificationManager.getType(result);
        if ((ItemIdentificationManager.isEnchantedType(type) || type == ItemIdentificationManager.IdentificationType.SPELL_SCROLL)
                && !ItemIdentificationManager.isIdentified(result)) {
            ItemIdentificationManager.markBoughtItemKnown(result);
        }
    }

    public static VillagerTrades.ItemListing wrapListing(VillagerTrades.ItemListing original) {
        if (original == null) {
            return null;
        }
        return (trader, random) -> {
            MerchantOffer offer = original.getOffer(trader, random);
            if (!isAllowedOffer(offer)) {
                return null;
            }
            revealMerchantOfferResult(offer);
            return offer;
        };
    }

    public static void filterOffersInPlace(MerchantOffers offers) {
        if (offers == null || offers.isEmpty()) {
            return;
        }
        offers.removeIf(offer -> !isAllowedOffer(offer));
        for (MerchantOffer offer : offers) {
            revealMerchantOfferResult(offer);
        }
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
