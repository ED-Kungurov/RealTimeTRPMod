package com.dndmod.dndmod.economy;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.item.ItemIdentificationManager;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.item.WrittenSpellScrollItem;
import com.dndmod.dndmod.loot.SpellScrollLootModifier;
import com.dndmod.dndmod.spell.Spell;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

/**
 * Регистрирует торги коллекционными свитками заклинаний 0–2 уровней:
 * - Библиотекарь (предпочитает заклинания Волшебника);
 * - Священник (предпочитает заклинания Жреца);
 * - Странствующий торговец (любой класс).
 * События выполняются с приоритетом NORMAL, ДО фильтра VillagerTradeFilterHandler (LOWEST).
 * Цены строго выше максимальной цены выкупа VillagerAppraisalEngine (ур. 0 ~4E, ур. 1 ~9E, ур. 2 ~18E).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class SpellScrollTradeHandler {

    private static final Set<CharacterClass> WIZARD_ONLY = Set.of(CharacterClass.WIZARD);
    private static final Set<CharacterClass> CLERIC_ONLY = Set.of(CharacterClass.CLERIC);
    private static final float SCROLL_PRICE_MULTIPLIER = 0.05F;

    private static final ThreadLocal<Boolean> COLLECTING_EXISTING = ThreadLocal.withInitial(() -> false);

    private SpellScrollTradeHandler() {
    }

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        VillagerProfession profession = event.getType();
        var trades = event.getTrades();

        if (profession == VillagerProfession.LIBRARIAN) {
            trades.get(1).add(new SpellScrollListing(0, WIZARD_ONLY, 6, 9, Items.PAPER, 3, 2, SCROLL_PRICE_MULTIPLIER));
            trades.get(1).add(new SpellScrollListing(1, WIZARD_ONLY, 12, 18, Items.BOOK, 3, 2, SCROLL_PRICE_MULTIPLIER));
            trades.get(2).add(new SpellScrollListing(1, WIZARD_ONLY, 12, 18, Items.BOOK, 3, 5, SCROLL_PRICE_MULTIPLIER));
            trades.get(3).add(new SpellScrollListing(2, WIZARD_ONLY, 24, 34, Items.BOOK, 3, 10, SCROLL_PRICE_MULTIPLIER));
            trades.get(4).add(new SpellScrollListing(2, WIZARD_ONLY, 24, 34, Items.BOOK, 3, 15, SCROLL_PRICE_MULTIPLIER));
        } else if (profession == VillagerProfession.CLERIC) {
            trades.get(1).add(new SpellScrollListing(0, CLERIC_ONLY, 6, 9, null, 3, 2, SCROLL_PRICE_MULTIPLIER));
            trades.get(2).add(new SpellScrollListing(1, CLERIC_ONLY, 12, 18, null, 3, 5, SCROLL_PRICE_MULTIPLIER));
            trades.get(3).add(new SpellScrollListing(2, CLERIC_ONLY, 24, 34, null, 3, 10, SCROLL_PRICE_MULTIPLIER));
        } else if (profession == VillagerProfession.SHEPHERD) {
            // Продажа лиры пастухом на 2-м уровне (Подмастерье): цена строго выше выкупа, изумруды слева.
            trades.get(2).add((trader, random) -> {
                int price = 12 + random.nextInt(5); // 12..16 изумрудов
                return new MerchantOffer(
                        new ItemCost(Items.EMERALD, price),
                        new ItemStack(ModItems.LYRE.get()),
                        3,
                        10,
                        SCROLL_PRICE_MULTIPLIER
                );
            });
        }
    }

    @SubscribeEvent
    public static void onWandererTrades(WandererTradesEvent event) {
        List<VillagerTrades.ItemListing> generic = event.getGenericTrades();
        generic.add(new SpellScrollListing(0, null, 8, 12, null, 2, 2, SCROLL_PRICE_MULTIPLIER));
        generic.add(new SpellScrollListing(1, null, 15, 22, null, 2, 4, SCROLL_PRICE_MULTIPLIER));

        List<VillagerTrades.ItemListing> rare = event.getRareTrades();
        rare.add(new SpellScrollListing(2, null, 28, 38, null, 2, 8, SCROLL_PRICE_MULTIPLIER));
    }

    private static final class SpellScrollListing implements VillagerTrades.ItemListing {
        private final int spellLevel;
        @Nullable
        private final Set<CharacterClass> preferredClasses;
        private final int minEmeralds;
        private final int maxEmeralds;
        @Nullable
        private final Item secondaryItem;
        private final int maxUses;
        private final int villagerXp;
        private final float priceMultiplier;

        private SpellScrollListing(int spellLevel,
                                   @Nullable Set<CharacterClass> preferredClasses,
                                   int minEmeralds,
                                   int maxEmeralds,
                                   @Nullable Item secondaryItem,
                                   int maxUses,
                                   int villagerXp,
                                   float priceMultiplier) {
            this.spellLevel = spellLevel;
            this.preferredClasses = preferredClasses;
            this.minEmeralds = minEmeralds;
            this.maxEmeralds = maxEmeralds;
            this.secondaryItem = secondaryItem;
            this.maxUses = maxUses;
            this.villagerXp = villagerXp;
            this.priceMultiplier = priceMultiplier;
        }

        @Nullable
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            Set<String> alreadyOfferedIds = collectExistingScrollIds(trader);
            Spell spell = SpellScrollLootModifier.pickTradeSpellOfLevel(spellLevel, preferredClasses, alreadyOfferedIds, random);
            if (spell == null) {
                return null;
            }

            ItemStack scroll = WrittenSpellScrollItem.createForSpell(spell);
            if (scroll.isEmpty()) {
                return null;
            }
            // Помечаем свиток опознанным заранее, чтобы игрок видел название и описание заклинания в меню торговли.
            ItemIdentificationManager.markBoughtItemKnown(scroll);

            int emeralds = minEmeralds + random.nextInt(Math.max(1, maxEmeralds - minEmeralds + 1));
            ItemCost costA = new ItemCost(Items.EMERALD, emeralds);
            Optional<ItemCost> costB = (secondaryItem != null)
                    ? Optional.of(new ItemCost(secondaryItem, 1))
                    : Optional.empty();

            return new MerchantOffer(costA, costB, scroll, maxUses, villagerXp, priceMultiplier);
        }

        private static Set<String> collectExistingScrollIds(Entity trader) {
            Set<String> ids = new HashSet<>();
            if (!(trader instanceof Merchant merchant) || COLLECTING_EXISTING.get()) {
                return ids;
            }
            COLLECTING_EXISTING.set(true);
            try {
                for (MerchantOffer existing : merchant.getOffers()) {
                    if (existing == null) {
                        continue;
                    }
                    ItemStack result = existing.getResult();
                    if (WrittenSpellScrollItem.isCollectibleScroll(result)) {
                        String id = WrittenSpellScrollItem.getStoredSpellId(result);
                        if (!id.isEmpty()) {
                            ids.add(id);
                        }
                    }
                }
            } finally {
                COLLECTING_EXISTING.set(false);
            }
            return ids;
        }
    }
}
