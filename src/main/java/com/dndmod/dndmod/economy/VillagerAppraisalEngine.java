package com.dndmod.dndmod.economy;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.item.CoinPurseHandler;
import com.dndmod.dndmod.item.CoinPurseItem;
import com.dndmod.dndmod.item.ItemIdentificationManager;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.item.WrittenSpellScrollItem;
import com.dndmod.dndmod.spell.Spell;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Универсальный движок оценки и выкупа любых предметов жителями (включая предметы и профессии из других модов).
 * Валюта: 1 E (изумруд) = 10 EN (кусочков изумруда).
 * Учитывает: профессию, раскрытые зачарования, нераскрытые свитки/предметы, биом жителя,
 * насыщенность рынка в деревне и мире, а также дневной бюджет монет жителя.
 */
public final class VillagerAppraisalEngine {

    public static final int EN_PER_EMERALD = 10;
    public static final String KEY_SALE_PREVIEW = "DndSalePreview";
    public static final String KEY_SALE_CAN_AFFORD = "DndSaleCanAfford";
    public static final String KEY_SALE_PAYOUT_EN = "DndSalePayoutEn";

    public static final byte BLOCK_NONE = 0;
    public static final byte BLOCK_PRICE_TOO_LOW = 1;
    public static final byte BLOCK_OUT_OF_MONEY = 2;

    // Общие NeoForge-теги c:* для автоматической совместимости с модами.
    private static final TagKey<Item> TAG_C_GEMS_DIAMOND = cTag("gems/diamond");
    private static final TagKey<Item> TAG_C_INGOTS_NETHERITE = cTag("ingots/netherite");
    private static final TagKey<Item> TAG_C_INGOTS_GOLD = cTag("ingots/gold");
    private static final TagKey<Item> TAG_C_INGOTS_IRON = cTag("ingots/iron");
    private static final TagKey<Item> TAG_C_INGOTS_COPPER = cTag("ingots/copper");
    private static final TagKey<Item> TAG_C_GEMS = cTag("gems");
    private static final TagKey<Item> TAG_C_INGOTS = cTag("ingots");
    private static final TagKey<Item> TAG_C_ORES = cTag("ores");
    private static final TagKey<Item> TAG_C_RAW_MATERIALS = cTag("raw_materials");
    private static final TagKey<Item> TAG_C_NUGGETS = cTag("nuggets");
    private static final TagKey<Item> TAG_C_STORAGE_BLOCKS = cTag("storage_blocks");
    private static final TagKey<Item> TAG_C_CROPS = cTag("crops");
    private static final TagKey<Item> TAG_C_FOODS = cTag("foods");
    private static final TagKey<Item> TAG_C_STONES = cTag("stones");
    private static final TagKey<Item> TAG_C_COBBLESTONES = cTag("cobblestones");
    private static final TagKey<Item> TAG_C_SANDS = cTag("sands");
    private static final TagKey<Item> TAG_C_DIRTS = cTag("dirts");
    private static final TagKey<Item> TAG_C_BOOKS = cTag("books");

    private static TagKey<Item> cTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    public record UnitAppraisal(
            double exactUnitEn,
            float profMult,
            float biomeMult,
            float repMult,
            float satMult,
            int revealedEnchants,
            boolean hasUnidentifiedPenalty
    ) {
    }

    public record AppraisalResult(
            boolean hasSellableItems,
            boolean canAfford,
            byte blockReason,
            int payoutEn,
            int consume0,
            int consume1,
            int total0,
            int total1,
            int remainingBudgetEn,
            float profMult,
            float biomeMult,
            float repMult,
            float satMult,
            int revealedEnchants,
            boolean hasUnidentifiedPenalty
    ) {
    }

    private VillagerAppraisalEngine() {
    }

    public static boolean isSalePreview(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBoolean(KEY_SALE_PREVIEW);
    }

    public static Component formatPrice(int totalEn) {
        int safe = Math.max(0, totalEn);
        int e = safe / EN_PER_EMERALD;
        int en = safe % EN_PER_EMERALD;
        if (e > 0 && en > 0) {
            return Component.translatable("gui.dndmod.trade.price_both", e, en);
        }
        if (e > 0) {
            return Component.translatable("gui.dndmod.trade.price_e", e);
        }
        return Component.translatable("gui.dndmod.trade.price_en", en);
    }

    public static void deliverCurrency(ServerPlayer player, int totalEn) {
        if (player == null || totalEn <= 0) return;
        int emeralds = totalEn / EN_PER_EMERALD;
        int nuggets = totalEn % EN_PER_EMERALD;
        deliverStacks(player, Items.EMERALD, emeralds);
        deliverStacks(player, ModItems.EMERALD_NUGGET.get(), nuggets);
        player.inventoryMenu.broadcastChanges();
    }

    private static void deliverStacks(ServerPlayer player, Item item, int amount) {
        int remaining = amount;
        int maxStack = item.getDefaultMaxStackSize();
        while (remaining > 0) {
            int batch = Math.min(remaining, maxStack);
            ItemStack stack = new ItemStack(item, batch);
            CoinPurseHandler.tryInsertIntoPlayerPurse(player, stack);
            if (!stack.isEmpty() && !player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            remaining -= batch;
        }
    }

    private static boolean isForbiddenToSell(ItemStack stack) {
        return stack == null || stack.isEmpty()
                || CoinPurseItem.isCurrency(stack)
                || CoinPurseItem.isPurse(stack)
                || stack.is(Items.EMERALD_BLOCK)
                || isSalePreview(stack);
    }

    public static UnitAppraisal computeUnitPriceEn(ServerPlayer player, Merchant merchant,
                                                   ItemStack stack, ServerLevel level, BlockPos pos) {
        if (isForbiddenToSell(stack)) {
            return new UnitAppraisal(0.0, 1.0F, 1.0F, 1.0F, 1.0F, 0, false);
        }

        CharacterData cData = CharacterCapability.getCharacterData(player);
        Set<String> knownLore = cData != null ? cData.getKnownLoreItems() : Set.of();
        ItemIdentificationManager.IdentificationType idType = ItemIdentificationManager.getType(stack);
        boolean hasUnidentifiedPenalty = false;

        int baseEn;
        if (stack.getItem() instanceof WrittenSpellScrollItem) {
            if (!ItemIdentificationManager.isIdentified(stack)) {
                baseEn = 15;
                hasUnidentifiedPenalty = true;
            } else {
                Spell sp = WrittenSpellScrollItem.getStoredSpell(stack);
                int lvl = sp != null ? Math.max(0, Math.min(5, sp.getLevel())) : 0;
                baseEn = switch (lvl) {
                    case 0 -> 20;
                    case 1 -> 45;
                    case 2 -> 90;
                    case 3 -> 160;
                    case 4 -> 260;
                    default -> 400;
                };
            }
        } else if (stack.is(Items.ENCHANTED_BOOK)) {
            baseEn = 10;
            if (ItemIdentificationManager.getRevealedEnchantmentIds(stack).isEmpty()) {
                hasUnidentifiedPenalty = true;
            }
        } else if (idType != ItemIdentificationManager.IdentificationType.NONE
                && !ItemIdentificationManager.isEnchantedType(idType)) {
            int fullBase = switch (idType) {
                case SUSPICIOUS_STEW -> 18;
                case POTTERY_SHERD -> 45;
                case BANNER_PATTERN -> 35;
                case MUSIC_DISC -> 60;
                default -> 12;
            };
            boolean known = ItemIdentificationManager.isKnownTo(stack, knownLore)
                    || ItemIdentificationManager.isIdentified(stack);
            if (known) {
                baseEn = fullBase;
            } else {
                baseEn = Math.max(3, Math.round(fullBase * 0.40F));
                hasUnidentifiedPenalty = true;
            }
        } else {
            baseEn = computeGenericBaseValueEn(stack);
        }

        // Бонус ТОЛЬКО за раскрытые игроком зачарования (нераскрытые дают 0).
        int revealedCount = 0;
        ItemEnchantments enchantments = ItemIdentificationManager.getItemEnchantments(stack);
        if (!enchantments.isEmpty()) {
            for (var entry : enchantments.entrySet()) {
                Holder<Enchantment> holder = entry.getKey();
                if (!ItemIdentificationManager.isEnchantmentRevealed(stack, holder)) {
                    hasUnidentifiedPenalty = true;
                    continue;
                }
                int lvl = Math.max(1, entry.getIntValue());
                revealedCount++;
                if (holder.is(EnchantmentTags.CURSE)) {
                    baseEn = Math.max(1, baseEn - 15);
                } else {
                    baseEn += lvl * 22;
                }
            }
        }

        // Скейл по оставшейся прочности
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            float ratio = Math.max(0.0F, 1.0F - (float) stack.getDamageValue() / (float) stack.getMaxDamage());
            baseEn = Math.max(1, Math.round(baseEn * (0.25F + 0.75F * ratio)));
        }

        float profMult = computeProfessionMultiplier(merchant, stack);
        float biomeMult = computeBiomeMultiplier(merchant, stack);
        float repMult = computeReputationMultiplier(player, merchant);

        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        EconomyMarketData market = EconomyMarketData.get(level.getServer());
        int vSold = market.getVillageSold(level, pos, itemId);
        int wSold = market.getWorldSold(itemId);
        float satMult = (float) (EconomyMarketData.getVillageMultiplier(vSold) * EconomyMarketData.getWorldMultiplier(wSold));

        double exactUnit = Math.max(0.0, baseEn * profMult * biomeMult * repMult * satMult);
        return new UnitAppraisal(exactUnit, profMult, biomeMult, repMult, satMult, revealedCount, hasUnidentifiedPenalty);
    }

    private static float computeReputationMultiplier(ServerPlayer player, Merchant merchant) {
        if (!(merchant instanceof Villager villager) || player == null) {
            return 1.0F;
        }
        int rep = villager.getPlayerReputation(player);
        float mult = (rep < 0)
                ? Math.max(0.50F, 1.0F + rep * 0.005F)
                : Math.min(1.30F, 1.0F + rep * 0.003F);
        var heroEffect = player.getEffect(net.minecraft.world.effect.MobEffects.HERO_OF_THE_VILLAGE);
        if (heroEffect != null) {
            mult = Math.min(1.50F, mult + 0.10F + 0.05F * heroEffect.getAmplifier());
        }
        return mult;
    }

    private static int computeGenericBaseValueEn(ItemStack stack) {
        Item item = stack.getItem();
        int val;
        if (stack.is(TAG_C_INGOTS_NETHERITE) || stack.is(Items.NETHERITE_SCRAP)) {
            val = 140;
        } else if (stack.is(TAG_C_GEMS_DIAMOND)) {
            val = 95;
        } else if (stack.is(TAG_C_STORAGE_BLOCKS)) {
            val = 45;
        } else if (stack.is(TAG_C_INGOTS_GOLD)) {
            val = 28;
        } else if (stack.is(TAG_C_INGOTS_IRON)) {
            val = 14;
        } else if (stack.is(TAG_C_INGOTS_COPPER)) {
            val = 8;
        } else if (stack.is(TAG_C_GEMS)) {
            val = 32;
        } else if (stack.is(TAG_C_INGOTS)) {
            val = 16;
        } else if (stack.is(TAG_C_ORES)) {
            val = 18;
        } else if (stack.is(TAG_C_RAW_MATERIALS)) {
            val = 9;
        } else if (stack.is(TAG_C_NUGGETS)) {
            val = 3;
        } else if (item instanceof TieredItem || item instanceof ArmorItem
                || item instanceof BowItem || item instanceof CrossbowItem
                || item instanceof TridentItem || item instanceof MaceItem || item instanceof ShieldItem) {
            val = 22;
        } else if (stack.has(DataComponents.POTION_CONTENTS) && !stack.is(Items.GLASS_BOTTLE)) {
            val = 18;
        } else if (stack.is(ItemTags.BOOKSHELF_BOOKS) || stack.is(TAG_C_BOOKS) || stack.is(Items.BOOK) || stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK)) {
            val = 12;
        } else if (stack.is(TAG_C_CROPS) || stack.is(TAG_C_FOODS) || stack.has(DataComponents.FOOD)) {
            val = 4;
        } else if (stack.is(ItemTags.LOGS) || stack.is(ItemTags.PLANKS)) {
            val = 2;
        } else if (stack.is(TAG_C_STONES) || stack.is(TAG_C_COBBLESTONES)
                || stack.is(TAG_C_SANDS) || stack.is(TAG_C_DIRTS)) {
            val = 1;
        } else {
            val = 4;
        }

        Rarity rarity = stack.getRarity();
        if (rarity == Rarity.UNCOMMON) {
            val = Math.max(val, 30);
        } else if (rarity == Rarity.RARE) {
            val = Math.max(val, 90);
        } else if (rarity == Rarity.EPIC) {
            val = Math.max(val, 220);
        }
        return val;
    }

    private static float computeProfessionMultiplier(Merchant merchant, ItemStack stack) {
        if (merchant instanceof Villager villager) {
            VillagerProfession prof = villager.getVillagerData().getProfession();
            if (matchesProfession(prof, stack)) {
                return 1.35F;
            }
            if (matchesAnyOfferItem(merchant, stack)) {
                return 1.20F;
            }
            return 0.65F;
        }
        if (merchant instanceof WanderingTrader) {
            if (stack.getRarity() != Rarity.COMMON
                    || stack.is(TAG_C_GEMS)
                    || stack.getItem() instanceof WrittenSpellScrollItem
                    || ItemIdentificationManager.isLoreKnowledgeType(ItemIdentificationManager.getType(stack))) {
                return 1.20F;
            }
            return 0.90F;
        }
        // Любые модовые торговцы: динамически проверяем предметы из их собственных сделок.
        return matchesAnyOfferItem(merchant, stack) ? 1.20F : 0.85F;
    }

    private static boolean matchesAnyOfferItem(Merchant merchant, ItemStack stack) {
        if (merchant == null) return false;
        Item target = stack.getItem();
        for (MerchantOffer offer : merchant.getOffers()) {
            if (offer == null) continue;
            if (offer.getResult().is(target)
                    || offer.getBaseCostA().is(target)
                    || offer.getCostB().is(target)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesProfession(VillagerProfession prof, ItemStack stack) {
        Item item = stack.getItem();
        if (prof == VillagerProfession.LIBRARIAN) {
            return item instanceof WrittenSpellScrollItem
                    || stack.is(Items.BOOK) || stack.is(Items.PAPER) || stack.is(Items.ENCHANTED_BOOK)
                    || stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK) || stack.is(Items.BOOKSHELF) || stack.is(ItemTags.BOOKSHELF_BOOKS) || stack.is(TAG_C_BOOKS);
        }
        if (prof == VillagerProfession.WEAPONSMITH || prof == VillagerProfession.ARMORER || prof == VillagerProfession.TOOLSMITH) {
            return item instanceof TieredItem || item instanceof ArmorItem
                    || item instanceof ShieldItem || item instanceof TridentItem || item instanceof MaceItem
                    || stack.is(TAG_C_INGOTS) || stack.is(TAG_C_ORES) || stack.is(TAG_C_RAW_MATERIALS);
        }
        if (prof == VillagerProfession.FARMER) {
            return stack.is(TAG_C_CROPS) || stack.is(TAG_C_FOODS) || stack.has(DataComponents.FOOD)
                    || stack.is(ItemTags.VILLAGER_PLANTABLE_SEEDS);
        }
        if (prof == VillagerProfession.FISHERMAN) {
            return stack.is(ItemTags.FISHES) || stack.is(Items.FISHING_ROD) || stack.is(Items.STRING);
        }
        if (prof == VillagerProfession.FLETCHER) {
            return item instanceof BowItem || item instanceof CrossbowItem
                    || stack.is(ItemTags.ARROWS) || stack.is(Items.FEATHER) || stack.is(Items.FLINT) || stack.is(Items.STICK);
        }
        if (prof == VillagerProfession.CLERIC) {
            return stack.has(DataComponents.POTION_CONTENTS)
                    || stack.is(Items.ROTTEN_FLESH) || stack.is(Items.REDSTONE) || stack.is(Items.LAPIS_LAZULI)
                    || stack.is(Items.GLOWSTONE_DUST) || stack.is(Items.ENDER_PEARL) || stack.is(Items.BLAZE_POWDER);
        }
        if (prof == VillagerProfession.MASON) {
            return stack.is(TAG_C_STONES) || stack.is(TAG_C_COBBLESTONES)
                    || stack.is(Items.CLAY_BALL) || stack.is(Items.BRICK) || stack.is(Items.QUARTZ)
                    || ItemIdentificationManager.getType(stack) == ItemIdentificationManager.IdentificationType.POTTERY_SHERD;
        }
        if (prof == VillagerProfession.LEATHERWORKER) {
            return stack.is(Items.LEATHER) || stack.is(Items.RABBIT_HIDE) || item instanceof ArmorItem;
        }
        if (prof == VillagerProfession.SHEPHERD) {
            return stack.is(ItemTags.WOOL) || stack.is(ItemTags.WOOL_CARPETS) || stack.is(Items.STRING)
                    || ItemIdentificationManager.getType(stack) == ItemIdentificationManager.IdentificationType.BANNER_PATTERN;
        }
        if (prof == VillagerProfession.BUTCHER) {
            return stack.is(ItemTags.MEAT) || stack.is(Items.LEATHER);
        }
        if (prof == VillagerProfession.CARTOGRAPHER) {
            return stack.is(Items.PAPER) || stack.is(Items.MAP) || stack.is(Items.FILLED_MAP)
                    || stack.is(Items.COMPASS) || stack.is(Items.SPYGLASS);
        }
        return false;
    }

    private static float computeBiomeMultiplier(Merchant merchant, ItemStack stack) {
        if (!(merchant instanceof Villager villager)) {
            return 1.0F;
        }
        VillagerType type = villager.getVillagerData().getType();
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        if (type == VillagerType.DESERT) {
            if (stack.is(TAG_C_SANDS) || stack.is(Items.CACTUS)) return 0.85F;
            if (path.contains("ice") || path.contains("snow") || stack.is(ItemTags.LOGS)) return 1.25F;
        } else if (type == VillagerType.SNOW) {
            if (path.contains("ice") || path.contains("snow")) return 0.85F;
            if (stack.is(TAG_C_CROPS) || stack.is(Items.MELON_SLICE) || stack.is(Items.CACTUS)) return 1.25F;
        } else if (type == VillagerType.JUNGLE) {
            if (stack.is(Items.BAMBOO) || stack.is(Items.COCOA_BEANS) || stack.is(Items.MELON_SLICE)) return 0.85F;
            if (path.contains("ice") || path.contains("snow") || stack.is(TAG_C_INGOTS_IRON)) return 1.25F;
        } else if (type == VillagerType.SAVANNA) {
            if (path.contains("acacia") || stack.is(Items.TERRACOTTA)) return 0.85F;
            if (path.contains("spruce") || stack.is(ItemTags.FISHES)) return 1.25F;
        } else if (type == VillagerType.SWAMP) {
            if (stack.is(Items.SLIME_BALL) || stack.is(Items.CLAY_BALL) || stack.is(Items.LILY_PAD)) return 0.85F;
            if (stack.is(Items.QUARTZ) || stack.is(TAG_C_SANDS)) return 1.25F;
        } else if (type == VillagerType.TAIGA) {
            if (path.contains("spruce") || stack.is(Items.SWEET_BERRIES)) return 0.85F;
            if (stack.is(Items.COCOA_BEANS) || stack.is(Items.CACTUS) || stack.is(TAG_C_SANDS)) return 1.25F;
        } else if (type == VillagerType.PLAINS) {
            if (stack.is(Items.WHEAT) || stack.is(Items.HAY_BLOCK)) return 0.85F;
            if (stack.is(Items.PRISMARINE_SHARD) || stack.is(Items.BAMBOO)) return 1.20F;
        }
        return 1.0F;
    }

    public static AppraisalResult appraise(ServerPlayer player, Merchant merchant, ItemStack slot0, ItemStack slot1) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = (merchant instanceof Entity e) ? e.blockPosition() : player.blockPosition();
        int budget = EconomyMarketData.getRemainingBudgetEn(merchant);

        UnitAppraisal u0 = computeUnitPriceEn(player, merchant, slot0, level, pos);
        UnitAppraisal u1 = computeUnitPriceEn(player, merchant, slot1, level, pos);
        boolean sellable0 = u0.exactUnitEn() > 0.0;
        boolean sellable1 = u1.exactUnitEn() > 0.0;
        if (!sellable0 && !sellable1) {
            return new AppraisalResult(false, false, BLOCK_NONE, 0, 0, 0, 0, 0, budget, 1.0F, 1.0F, 1.0F, 1.0F, 0, false);
        }

        int total0 = sellable0 ? slot0.getCount() : 0;
        int total1 = sellable1 ? slot1.getCount() : 0;
        double raw0 = sellable0 ? u0.exactUnitEn() * total0 : 0.0;
        double raw1 = sellable1 ? u1.exactUnitEn() * total1 : 0.0;
        double rawTotal = raw0 + raw1;

        UnitAppraisal main = sellable0 ? u0 : u1;
        float profMult = (sellable0 && sellable1) ? Math.max(u0.profMult(), u1.profMult()) : main.profMult();
        float biomeMult = (sellable0 && sellable1) ? Math.max(u0.biomeMult(), u1.biomeMult()) : main.biomeMult();
        float repMult = main.repMult();
        float satMult = (sellable0 && sellable1) ? Math.min(u0.satMult(), u1.satMult()) : main.satMult();
        int revealed = (sellable0 ? u0.revealedEnchants() : 0) + (sellable1 ? u1.revealedEnchants() : 0);
        boolean unid = u0.hasUnidentifiedPenalty() || u1.hasUnidentifiedPenalty();

        // Если после всех метрик итоговая стоимость меньше 1 EN — житель ничего не даёт и ставится красный крест.
        if (Math.floor(rawTotal + 1e-6) < 1.0) {
            return new AppraisalResult(true, false, BLOCK_PRICE_TOO_LOW, 0, 0, 0, total0, total1,
                    budget, profMult, biomeMult, repMult, satMult, revealed, unid);
        }

        int consume0 = 0;
        int consume1 = 0;
        double val0 = 0.0;
        double val1 = 0.0;

        if (sellable0 && budget > 0) {
            if (Math.floor(raw0 + 1e-6) <= budget) {
                consume0 = total0;
                val0 = raw0;
            } else {
                consume0 = Math.min(total0, (int) Math.floor((budget + 1e-6) / u0.exactUnitEn()));
                val0 = consume0 * u0.exactUnitEn();
            }
        }
        double budgetLeft = Math.max(0.0, budget - val0);
        if (sellable1 && budgetLeft > 0.0) {
            if (Math.floor(raw1 + 1e-6) <= budgetLeft) {
                consume1 = total1;
                val1 = raw1;
            } else {
                consume1 = Math.min(total1, (int) Math.floor((budgetLeft + 1e-6) / u1.exactUnitEn()));
                val1 = consume1 * u1.exactUnitEn();
            }
        }

        int payout = Math.min(budget, (int) Math.floor(val0 + val1 + 1e-6));
        if (payout < 1 || (consume0 == 0 && consume1 == 0)) {
            return new AppraisalResult(true, false, BLOCK_OUT_OF_MONEY, 0, 0, 0, total0, total1,
                    budget, profMult, biomeMult, repMult, satMult, revealed, unid);
        }

        return new AppraisalResult(true, true, BLOCK_NONE, payout, consume0, consume1, total0, total1,
                budget, profMult, biomeMult, repMult, satMult, revealed, unid);
    }

    public static ItemStack createSalePreviewStack(AppraisalResult res) {
        Item icon = (res.canAfford() && res.payoutEn() >= EN_PER_EMERALD)
                ? Items.EMERALD
                : ModItems.EMERALD_NUGGET.get();
        int iconCount = 1;
        if (res.canAfford()) {
            iconCount = res.payoutEn() >= EN_PER_EMERALD
                    ? res.payoutEn() / EN_PER_EMERALD
                    : res.payoutEn();
            iconCount = Math.max(1, Math.min(99, iconCount));
        }

        ItemStack stack = new ItemStack(icon, iconCount);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(KEY_SALE_PREVIEW, true);
        tag.putBoolean(KEY_SALE_CAN_AFFORD, res.canAfford());
        tag.putInt(KEY_SALE_PAYOUT_EN, res.payoutEn());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        if (res.canAfford()) {
            stack.set(DataComponents.ITEM_NAME,
                    Component.translatable("gui.dndmod.trade.sell_for", formatPrice(res.payoutEn()))
                            .withStyle(ChatFormatting.GREEN));
        } else {
            stack.set(DataComponents.ITEM_NAME,
                    Component.translatable("gui.dndmod.trade.cannot_afford")
                            .withStyle(ChatFormatting.RED));
        }

        List<Component> lore = new ArrayList<>();
        if (res.canAfford() && (res.consume0() < res.total0() || res.consume1() < res.total1())) {
            int selling = res.consume0() + res.consume1();
            int total = res.total0() + res.total1();
            lore.add(Component.translatable("gui.dndmod.trade.partial_buy", selling, total)
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (res.profMult() > 1.05F) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_prof_match", Math.round(res.profMult() * 100))
                    .withStyle(ChatFormatting.GREEN));
        } else if (res.profMult() < 0.95F) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_prof_other", Math.round(res.profMult() * 100))
                    .withStyle(ChatFormatting.RED));
        }
        if (res.biomeMult() > 1.05F) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_biome_bonus", Math.round(res.biomeMult() * 100))
                    .withStyle(ChatFormatting.AQUA));
        } else if (res.biomeMult() < 0.95F) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_biome_penalty", Math.round(res.biomeMult() * 100))
                    .withStyle(ChatFormatting.GOLD));
        }
        if (res.repMult() > 1.02F) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_rep_good", Math.round(res.repMult() * 100))
                    .withStyle(ChatFormatting.GREEN));
        } else if (res.repMult() < 0.98F) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_rep_bad", Math.round(res.repMult() * 100))
                    .withStyle(ChatFormatting.RED));
        }
        if (res.revealedEnchants() > 0) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_enchants", res.revealedEnchants())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (res.hasUnidentifiedPenalty()) {
            lore.add(Component.translatable("gui.dndmod.trade.factor_unidentified")
                    .withStyle(ChatFormatting.GRAY));
        }
        lore.add(Component.translatable("gui.dndmod.trade.factor_demand", Math.round(res.satMult() * 100))
                .withStyle(ChatFormatting.GRAY));
        lore.add(Component.translatable("gui.dndmod.trade.budget_left", formatPrice(res.remainingBudgetEn()))
                .withStyle(res.remainingBudgetEn() > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));

        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    public static boolean executeSale(ServerPlayer player, MerchantMenu menu, Merchant merchant, Runnable refreshPreview) {
        if (player == null || menu == null || merchant == null) return false;
        Slot slot0 = menu.getSlot(0);
        Slot slot1 = menu.getSlot(1);
        ItemStack s0 = slot0.getItem();
        ItemStack s1 = slot1.getItem();

        AppraisalResult res = appraise(player, merchant, s0, s1);
        if (!res.canAfford() || res.payoutEn() <= 0) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.9F, 1.0F);
            if (refreshPreview != null) {
                refreshPreview.run();
            }
            menu.broadcastChanges();
            return false;
        }

        ServerLevel level = player.serverLevel();
        BlockPos pos = (merchant instanceof Entity e) ? e.blockPosition() : player.blockPosition();
        EconomyMarketData market = EconomyMarketData.get(level.getServer());

        if (res.consume0() > 0 && !s0.isEmpty()) {
            String id0 = BuiltInRegistries.ITEM.getKey(s0.getItem()).toString();
            market.recordSale(level, pos, id0, res.consume0());
            s0.shrink(res.consume0());
            if (s0.isEmpty()) {
                slot0.set(ItemStack.EMPTY);
            }
            slot0.setChanged();
        }
        if (res.consume1() > 0 && !s1.isEmpty()) {
            String id1 = BuiltInRegistries.ITEM.getKey(s1.getItem()).toString();
            market.recordSale(level, pos, id1, res.consume1());
            s1.shrink(res.consume1());
            if (s1.isEmpty()) {
                slot1.set(ItemStack.EMPTY);
            }
            slot1.setChanged();
        }

        EconomyMarketData.spendBudgetEn(merchant, res.payoutEn());
        if (merchant instanceof Villager villager && merchant instanceof IVillagerEconomyAccess access) {
            int xpGain = Math.max(1, Math.min(25, (int) Math.round(res.payoutEn() / 5.0)));
            access.dndmod$rewardDynamicSaleXp(player, xpGain);
            player.sendMerchantOffers(
                    menu.containerId,
                    villager.getOffers(),
                    villager.getVillagerData().getLevel(),
                    villager.getVillagerXp(),
                    villager.showProgressBar(),
                    villager.canRestock()
            );
        }
        deliverCurrency(player, res.payoutEn());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                merchant.getNotifyTradeSound(), SoundSource.NEUTRAL, 0.9F, 1.0F);

        if (refreshPreview != null) {
            refreshPreview.run();
        }
        menu.broadcastChanges();
        return true;
    }
}
