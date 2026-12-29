package com.dndmod.dndmod.crafting;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.ArtisanTool;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.item.ArmorRegistry;
import com.dndmod.dndmod.item.ArmorType;
import com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Единый менеджер проверок инструментов ремесленника (Single Source of Truth):
 * - Инструменты алхимика (Медицина) — зельеварка;
 * - Инструменты каллиграфа (Магия) — стол зачарований;
 * - Инструменты кузнеца (Магия) — наложение зачарований на наковальне;
 * - Инструменты ремонтника (Атлетика для тяжёлой брони/инструментов, Ловкость рук для остальных) — починка на наковальне.
 */
public final class ArtisanCraftManager {

    private static final String KEY_LAST_BREWER = "DndLastBrewer";
    private static final String KEY_PENDING_BREW = "DndPendingBrew";
    private static final String KEY_ANVIL_NONCE = "DndAnvilNonce";
    private static final Map<UUID, BlockPos> OPEN_BREWING_STAND_POS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final ThreadLocal<String> PENDING_ANVIL_NONCE = new ThreadLocal<>();

    private record ArtisanRollResult(
            CharacterData.SkillCheckResult baseResult,
            int toolBonus,
            int finalTotal,
            int natRoll,
            boolean isCritSuccess,
            boolean isCritFail,
            boolean success
    ) {}

    private static final Map<Holder<Potion>, Holder<Potion>> CRIT_POTION_UPGRADES = new LinkedHashMap<>();
    static {
        CRIT_POTION_UPGRADES.put(Potions.HEALING, Potions.STRONG_HEALING);
        CRIT_POTION_UPGRADES.put(Potions.SWIFTNESS, Potions.STRONG_SWIFTNESS);
        CRIT_POTION_UPGRADES.put(Potions.STRENGTH, Potions.STRONG_STRENGTH);
        CRIT_POTION_UPGRADES.put(Potions.LEAPING, Potions.STRONG_LEAPING);
        CRIT_POTION_UPGRADES.put(Potions.POISON, Potions.STRONG_POISON);
        CRIT_POTION_UPGRADES.put(Potions.HARMING, Potions.STRONG_HARMING);
        CRIT_POTION_UPGRADES.put(Potions.REGENERATION, Potions.STRONG_REGENERATION);
        CRIT_POTION_UPGRADES.put(Potions.TURTLE_MASTER, Potions.STRONG_TURTLE_MASTER);
        CRIT_POTION_UPGRADES.put(Potions.NIGHT_VISION, Potions.LONG_NIGHT_VISION);
        CRIT_POTION_UPGRADES.put(Potions.INVISIBILITY, Potions.LONG_INVISIBILITY);
        CRIT_POTION_UPGRADES.put(Potions.FIRE_RESISTANCE, Potions.LONG_FIRE_RESISTANCE);
        CRIT_POTION_UPGRADES.put(Potions.WATER_BREATHING, Potions.LONG_WATER_BREATHING);
        CRIT_POTION_UPGRADES.put(Potions.SLOW_FALLING, Potions.LONG_SLOW_FALLING);
        CRIT_POTION_UPGRADES.put(Potions.WEAKNESS, Potions.LONG_WEAKNESS);
        CRIT_POTION_UPGRADES.put(Potions.SLOWNESS, Potions.LONG_SLOWNESS);
    }

    private ArtisanCraftManager() {}

    // =========================================================================
    // Временный токен Shift-клика наковальни
    // =========================================================================

    public static String tagAnvilShiftNonce(ItemStack stack) {
        String nonce = UUID.randomUUID().toString();
        CustomData cd = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = cd.copyTag();
        tag.putString(KEY_ANVIL_NONCE, nonce);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        PENDING_ANVIL_NONCE.set(nonce);
        return nonce;
    }

    public static String getPendingAnvilNonce() {
        String n = PENDING_ANVIL_NONCE.get();
        return n != null ? n : "";
    }

    public static void clearPendingAnvilNonce() {
        PENDING_ANVIL_NONCE.remove();
    }

    public static String readAnvilShiftNonce(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return "";
        return cd.copyTag().getString(KEY_ANVIL_NONCE);
    }

    public static void stripAnvilShiftNonce(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return;
        CompoundTag tag = cd.copyTag();
        if (!tag.contains(KEY_ANVIL_NONCE)) return;
        tag.remove(KEY_ANVIL_NONCE);
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    public static ItemStack findAndStripAnvilShiftNonce(ServerPlayer player, String nonce) {
        if (nonce == null || nonce.isEmpty()) return ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty() && nonce.equals(readAnvilShiftNonce(st))) {
                stripAnvilShiftNonce(st);
                return st;
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (!carried.isEmpty() && nonce.equals(readAnvilShiftNonce(carried))) {
            stripAnvilShiftNonce(carried);
            return carried;
        }
        return ItemStack.EMPTY;
    }

    // =========================================================================
    // 1. ЗЕЛЬЕВАРКА — Инструменты алхимика (Медицина)
    // =========================================================================

    public static void recordBrewingStandInteraction(ServerPlayer player, BlockPos pos, BrewingStandBlockEntity bsbe) {
        if (player == null || pos == null || bsbe == null) return;
        bsbe.getPersistentData().putUUID(KEY_LAST_BREWER, player.getUUID());
        bsbe.setChanged();
        OPEN_BREWING_STAND_POS.put(player.getUUID(), pos.immutable());
    }

    public static void onBrewingStandMenuClose(ServerPlayer player) {
        if (player == null) return;
        OPEN_BREWING_STAND_POS.remove(player.getUUID());
    }

    public static void onBrewingStandMenuOpen(ServerPlayer player, net.minecraft.world.inventory.BrewingStandMenu menu) {
        if (player == null || menu == null || player.isCreative()) return;
        BlockPos pos = OPEN_BREWING_STAND_POS.get(player.getUUID());
        if (pos == null) return;
        Level level = player.level();
        if (!(level.getBlockEntity(pos) instanceof BrewingStandBlockEntity bsbe)) return;
        if (!bsbe.getPersistentData().contains(KEY_PENDING_BREW)) return;

        CompoundTag pending = bsbe.getPersistentData().getCompound(KEY_PENDING_BREW).copy();
        bsbe.getPersistentData().remove(KEY_PENDING_BREW);
        bsbe.setChanged();

        var registries = level.registryAccess();
        ItemStack[] beforePotions = new ItemStack[3];
        for (int i = 0; i < 3; i++) {
            String key = "Before" + i;
            beforePotions[i] = pending.contains(key)
                    ? ItemStack.parseOptional(registries, pending.getCompound(key))
                    : ItemStack.EMPTY;
        }
        ItemStack beforeIngredient = pending.contains("Ingredient")
                ? ItemStack.parseOptional(registries, pending.getCompound("Ingredient"))
                : ItemStack.EMPTY;

        NonNullList<ItemStack> liveItems = NonNullList.withSize(5, ItemStack.EMPTY);
        for (int i = 0; i < 5; i++) {
            liveItems.set(i, bsbe.getItem(i));
        }

        resolveBrewingCheck(player, level, pos, bsbe, beforePotions, beforeIngredient, liveItems);
        for (int i = 0; i < 3; i++) {
            bsbe.setItem(i, liveItems.get(i));
        }
        bsbe.setChanged();
        menu.broadcastChanges();
    }

    public static void onBrewingComplete(
            Level level,
            BlockPos pos,
            BrewingStandBlockEntity bsbe,
            ItemStack[] beforePotions,
            ItemStack beforeIngredient,
            NonNullList<ItemStack> items) {
        List<Integer> changedSlots = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            ItemStack after = items.get(i);
            if (!after.isEmpty() && !ItemStack.isSameItemSameComponents(beforePotions[i], after)) {
                changedSlots.add(i);
            }
        }
        if (changedSlots.isEmpty()) {
            return;
        }

        // Если зельеварка сейчас открыта у игрока, выполняем проверку сразу над интерфейсом.
        ServerPlayer activeViewer = findOpenViewer(level, pos);
        if (activeViewer != null) {
            resolveBrewingCheck(activeViewer, level, pos, bsbe, beforePotions, beforeIngredient, items);
            return;
        }

        // Иначе откладываем бросок до момента, когда игрок откроет интерфейс зельеварки.
        var registries = level.registryAccess();
        CompoundTag pending = new CompoundTag();
        for (int i = 0; i < 3; i++) {
            if (!beforePotions[i].isEmpty()) {
                pending.put("Before" + i, beforePotions[i].save(registries));
            }
        }
        if (!beforeIngredient.isEmpty()) {
            pending.put("Ingredient", beforeIngredient.save(registries));
        }
        bsbe.getPersistentData().put(KEY_PENDING_BREW, pending);
        bsbe.setChanged();
    }

    private static ServerPlayer findOpenViewer(Level level, BlockPos pos) {
        for (var p : level.players()) {
            if (p instanceof ServerPlayer sp && !sp.isCreative()
                    && sp.containerMenu instanceof net.minecraft.world.inventory.BrewingStandMenu) {
                BlockPos openPos = OPEN_BREWING_STAND_POS.get(sp.getUUID());
                if (pos.equals(openPos)) {
                    CharacterData data = CharacterCapability.getCharacterData(sp);
                    if (data != null && data.isCharacterCreated()) {
                        return sp;
                    }
                }
            }
        }
        return null;
    }

    private static void resolveBrewingCheck(
            ServerPlayer player,
            Level level,
            BlockPos pos,
            BrewingStandBlockEntity bsbe,
            ItemStack[] beforePotions,
            ItemStack beforeIngredient,
            NonNullList<ItemStack> items) {
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) {
            return;
        }

        List<Integer> changedSlots = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            ItemStack after = items.get(i);
            if (!after.isEmpty() && !ItemStack.isSameItemSameComponents(beforePotions[i], after)) {
                changedSlots.add(i);
            }
        }
        if (changedSlots.isEmpty()) {
            return;
        }

        boolean isUpgrade = isUpgradeIngredient(beforeIngredient);
        if (!isUpgrade) {
            for (int idx : changedSlots) {
                if (!isBasicOrEmptyPotion(beforePotions[idx])) {
                    isUpgrade = true;
                    break;
                }
            }
        }
        boolean isBaseBrew = beforeIngredient.is(Items.NETHER_WART)
                && changedSlots.stream().allMatch(i -> isWaterPotion(beforePotions[i]));

        int dc = isUpgrade ? 14 : (isBaseBrew ? 10 : 12);
        boolean isPoisonBrew = changedSlots.stream().anyMatch(i -> isPoisonOrHarmingPotion(items.get(i)));
        ArtisanTool tool;
        if (isPoisonBrew) {
            // При варке яда/мгновенного урона приоритет у инструментов отравителя, без двойного сложения БМ с алхимиком.
            if (data.hasArtisanTool(ArtisanTool.POISONERS_KIT)) {
                tool = ArtisanTool.POISONERS_KIT;
            } else if (data.hasArtisanTool(ArtisanTool.ALCHEMISTS_SUPPLIES)) {
                tool = ArtisanTool.ALCHEMISTS_SUPPLIES;
            } else {
                tool = ArtisanTool.POISONERS_KIT;
            }
        } else {
            tool = ArtisanTool.ALCHEMISTS_SUPPLIES;
        }
        Skill skill = Skill.MEDICINE;
        boolean hasTool = data.hasArtisanTool(tool);
        ArtisanRollResult roll = rollArtisanCheck(player, data, skill, tool, dc);
        RandomSource rng = player.getRandom();
        BrewingStandFuelAccess fuelAccess = (bsbe instanceof BrewingStandFuelAccess access) ? access : null;

        String outcomeKey;
        String outcomeRu;

        if (roll.isCritSuccess()) {
            boolean tryUpgrade = rng.nextBoolean();
            boolean upgraded = tryUpgrade && tryUpgradeOnePotion(items, changedSlots);
            if (upgraded) {
                outcomeKey = "brew_crit_upgrade";
                outcomeRu = "Одно из зелий улучшено!";
            } else {
                duplicateOnePotion(level, pos, player, items, changedSlots);
                outcomeKey = "brew_crit_extra";
                outcomeRu = "Получено дополнительное зелье!";
            }
        } else if (roll.success()) {
            outcomeKey = "brew_success";
            outcomeRu = "Зелья сварены без потерь.";
        } else if (roll.isCritFail()) {
            if (isUpgrade) {
                revertSomePotions(beforePotions, items, changedSlots, Math.max(1, (changedSlots.size() + 1) / 2));
            } else {
                ruinSomePotions(items, changedSlots, Math.max(1, changedSlots.size() - 1), rng);
            }
            if (fuelAccess != null && fuelAccess.dnd$getFuel() > 0) {
                fuelAccess.dnd$setFuel(0);
            }
            outcomeKey = "brew_fail_crit";
            outcomeRu = isUpgrade
                    ? "Улучшение части зелий сорвалось. Весь заряд огненного порошка выгорел."
                    : "Часть зелий испорчена до безэффектного состава. Весь заряд огненного порошка выгорел.";
        } else {
            List<String> mishaps = new ArrayList<>();
            if (isUpgrade) {
                mishaps.add("REVERT_UPGRADE");
            }
            mishaps.add("MUNDANE_RUIN");
            int currentFuel = (fuelAccess != null) ? fuelAccess.dnd$getFuel() : 0;
            if (currentFuel > 0) {
                mishaps.add("FUEL_ALL");
            }
            if (currentFuel >= 2) {
                mishaps.add("FUEL_PARTIAL");
            }
            String chosen = mishaps.get(rng.nextInt(mishaps.size()));
            switch (chosen) {
                case "REVERT_UPGRADE" -> {
                    int count = Math.max(1, (changedSlots.size() + 1) / 2);
                    revertSomePotions(beforePotions, items, changedSlots, count);
                    outcomeKey = "brew_fail_unchanged";
                    outcomeRu = "Улучшение части зелий сорвалось.";
                }
                case "MUNDANE_RUIN" -> {
                    int ruinCount = (changedSlots.size() >= 3) ? (1 + rng.nextInt(2)) : 1;
                    ruinSomePotions(items, changedSlots, ruinCount, rng);
                    outcomeKey = "brew_fail_mundane";
                    outcomeRu = "Часть зелий испорчена до безэффектного состава.";
                }
                case "FUEL_ALL" -> {
                    if (fuelAccess != null) fuelAccess.dnd$setFuel(0);
                    outcomeKey = "brew_fail_fuel_all";
                    outcomeRu = "Весь заряд огненного порошка выгорел.";
                }
                default -> {
                    if (fuelAccess != null) {
                        fuelAccess.dnd$setFuel(currentFuel - Math.max(1, currentFuel / 2));
                    }
                    outcomeKey = "brew_fail_fuel_part";
                    outcomeRu = "Половина заряда огненного порошка сгорела.";
                }
            }
        }

        bsbe.setChanged();
        String itemLabel = items.get(changedSlots.get(0)).getHoverName().getString();
        notifyAndLog(player, skill, tool, hasTool, roll, dc, outcomeKey, "Зельеварка", itemLabel, outcomeRu);
    }

    private static ServerPlayer findBrewer(Level level, BlockPos pos, BrewingStandBlockEntity bsbe) {
        if (bsbe.getPersistentData().hasUUID(KEY_LAST_BREWER)) {
            UUID uuid = bsbe.getPersistentData().getUUID(KEY_LAST_BREWER);
            if (level.getPlayerByUUID(uuid) instanceof ServerPlayer sp) {
                return sp;
            }
        }
        ServerPlayer nearest = null;
        double bestDistSq = 16.0 * 16.0;
        for (var p : level.players()) {
            if (p instanceof ServerPlayer sp && !sp.isCreative()) {
                double dSq = sp.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                if (dSq <= bestDistSq) {
                    CharacterData data = CharacterCapability.getCharacterData(sp);
                    if (data != null && data.isCharacterCreated()) {
                        bestDistSq = dSq;
                        nearest = sp;
                    }
                }
            }
        }
        return nearest;
    }

    private static boolean isUpgradeIngredient(ItemStack ing) {
        return ing.is(Items.REDSTONE)
                || ing.is(Items.GLOWSTONE_DUST)
                || ing.is(Items.GUNPOWDER)
                || ing.is(Items.DRAGON_BREATH)
                || ing.is(Items.FERMENTED_SPIDER_EYE);
    }

    private static boolean isPoisonOrHarmingPotion(ItemStack stack) {
        PotionContents pc = stack.get(DataComponents.POTION_CONTENTS);
        if (pc == null || pc.potion().isEmpty()) return false;
        Holder<Potion> potion = pc.potion().get();
        return potion.equals(Potions.POISON)
                || potion.equals(Potions.LONG_POISON)
                || potion.equals(Potions.STRONG_POISON)
                || potion.equals(Potions.HARMING)
                || potion.equals(Potions.STRONG_HARMING);
    }

    private static boolean isWaterPotion(ItemStack stack) {
        PotionContents pc = stack.get(DataComponents.POTION_CONTENTS);
        return pc != null && pc.is(Potions.WATER);
    }

    private static boolean isBasicOrEmptyPotion(ItemStack stack) {
        if (stack.isEmpty()) return true;
        PotionContents pc = stack.get(DataComponents.POTION_CONTENTS);
        if (pc == null) return true;
        return pc.is(Potions.WATER) || pc.is(Potions.AWKWARD) || pc.is(Potions.MUNDANE) || pc.is(Potions.THICK);
    }

    private static boolean tryUpgradeOnePotion(NonNullList<ItemStack> items, List<Integer> changedSlots) {
        for (int idx : changedSlots) {
            ItemStack st = items.get(idx);
            PotionContents pc = st.get(DataComponents.POTION_CONTENTS);
            if (pc == null || pc.potion().isEmpty()) continue;
            Holder<Potion> upgraded = CRIT_POTION_UPGRADES.get(pc.potion().get());
            if (upgraded != null) {
                st.set(DataComponents.POTION_CONTENTS, new PotionContents(upgraded));
                return true;
            }
        }
        return false;
    }

    private static void duplicateOnePotion(Level level, BlockPos pos, ServerPlayer player,
                                           NonNullList<ItemStack> items, List<Integer> changedSlots) {
        ItemStack copy = items.get(changedSlots.get(0)).copy();
        copy.setCount(1);
        for (int i = 0; i < 3; i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, copy);
                return;
            }
        }
        if (!player.getInventory().add(copy)) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, copy);
        }
    }

    private static void revertSomePotions(ItemStack[] beforePotions, NonNullList<ItemStack> items,
                                          List<Integer> changedSlots, int count) {
        int reverted = 0;
        for (int idx : changedSlots) {
            if (reverted >= count) break;
            if (!beforePotions[idx].isEmpty()) {
                items.set(idx, beforePotions[idx].copy());
                reverted++;
            }
        }
    }

    private static void ruinSomePotions(NonNullList<ItemStack> items, List<Integer> changedSlots,
                                        int count, RandomSource rng) {
        int ruined = 0;
        for (int idx : changedSlots) {
            if (ruined >= count) break;
            ItemStack st = items.get(idx);
            Holder<Potion> dud = rng.nextBoolean() ? Potions.MUNDANE : Potions.THICK;
            st.set(DataComponents.POTION_CONTENTS, new PotionContents(dud));
            ruined++;
        }
    }

    // =========================================================================
    // 2. СТОЛ ЗАЧАРОВАНИЙ — Инструменты каллиграфа (Магия)
    // =========================================================================

    public static void onEnchantTableComplete(
            ServerPlayer player,
            Container enchantSlots,
            int slotIndex,
            int tierCost,
            ItemStack beforeItem,
            int beforeLapisCount,
            int beforeXpLevel) {
        if (player.isCreative()) {
            return;
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) {
            return;
        }

        ItemStack result = enchantSlots.getItem(0);
        if (result.isEmpty()) {
            return;
        }

        int dc = 10 + slotIndex * 3;
        ArtisanTool tool = ArtisanTool.CALLIGRAPHERS_SUPPLIES;
        Skill skill = Skill.ARCANA;
        boolean hasTool = data.hasArtisanTool(tool);
        ArtisanRollResult roll = rollArtisanCheck(player, data, skill, tool, dc);
        RandomSource rng = player.getRandom();

        String outcomeKey;
        String outcomeRu;

        if (roll.isCritSuccess()) {
            if (rng.nextBoolean()) {
                int refund = slotIndex + 1;
                ItemStack lapis = enchantSlots.getItem(1);
                if (lapis.isEmpty()) {
                    enchantSlots.setItem(1, new ItemStack(Items.LAPIS_LAZULI, refund));
                } else if (lapis.is(Items.LAPIS_LAZULI)) {
                    lapis.grow(refund);
                } else if (!player.getInventory().add(new ItemStack(Items.LAPIS_LAZULI, refund))) {
                    player.drop(new ItemStack(Items.LAPIS_LAZULI, refund), false);
                }
                outcomeKey = "enchant_crit_lapis";
                outcomeRu = "Сберечён лазурит.";
            } else {
                player.giveExperienceLevels(slotIndex + 1);
                outcomeKey = "enchant_crit_xp";
                outcomeRu = "Сбережён опыт.";
            }
        } else if (roll.success()) {
            outcomeKey = "enchant_success";
            outcomeRu = "Зачарование прошло чисто.";
        } else if (roll.isCritFail()) {
            addRandomCurse(player, result, rng);
            if (result.isDamageableItem() && rng.nextBoolean()) {
                damageItemFraction(result, 0.20, rng);
                outcomeRu = "На предмет легло проклятие! Потеряна прочность предмета.";
            } else {
                player.giveExperienceLevels(-(1 + slotIndex));
                outcomeRu = "На предмет легло проклятие! Потрачено больше уровней опыта.";
            }
            outcomeKey = "enchant_fail_crit";
        } else {
            List<String> mishaps = new ArrayList<>();
            if (result.isDamageableItem()) mishaps.add("DURABILITY");
            mishaps.add("FIZZLE");
            mishaps.add("EXTRA_XP");
            mishaps.add("CURSE");
            if (hasEnchantAboveLevelOne(result)) mishaps.add("WEAKEN_RUNE");
            mishaps.add("ARCANE_BACKLASH");

            String chosen = mishaps.get(rng.nextInt(mishaps.size()));
            switch (chosen) {
                case "DURABILITY" -> {
                    damageItemFraction(result, 0.15 + rng.nextDouble() * 0.15, rng);
                    outcomeKey = "enchant_fail_durability";
                    outcomeRu = "Потеряна прочность предмета.";
                }
                case "FIZZLE" -> {
                    enchantSlots.setItem(0, beforeItem.copy());
                    result = enchantSlots.getItem(0);
                    outcomeKey = "enchant_fail_fizzle";
                    outcomeRu = "Чары не закрепились.";
                }
                case "EXTRA_XP" -> {
                    player.giveExperienceLevels(-(1 + slotIndex));
                    outcomeKey = "enchant_fail_xp";
                    outcomeRu = "Потрачено больше уровней опыта.";
                }
                case "CURSE" -> {
                    addRandomCurse(player, result, rng);
                    outcomeKey = "enchant_fail_curse";
                    outcomeRu = "На предмет легло проклятие!";
                }
                case "WEAKEN_RUNE" -> {
                    weakenHighestEnchant(result);
                    outcomeKey = "enchant_fail_weaken";
                    outcomeRu = "Одна из чар ослаблена на уровень.";
                }
                default -> {
                    int dmg = WeaponManager.roll(4);
                    player.hurt(player.damageSources().magic(), dmg);
                    ItemStack lapis = enchantSlots.getItem(1);
                    if (!lapis.isEmpty() && lapis.is(Items.LAPIS_LAZULI)) {
                        lapis.shrink(1);
                    }
                    outcomeKey = "enchant_fail_backlash";
                    outcomeRu = "Магическая отдача нанесла урон и сожгла лазурит.";
                }
            }
        }

        enchantSlots.setChanged();
        notifyAndLog(player, skill, tool, hasTool, roll, dc, outcomeKey, "Стол зачарований",
                result.getHoverName().getString(), outcomeRu);
    }

    // =========================================================================
    // 3. НАКОВАЛЬНЯ — Кузнец (Магия, чары) / Ремонтник (Атлетика/Ловкость рук, починка)
    // =========================================================================

    public static void onAnvilComplete(
            ServerPlayer player,
            ItemStack leftBefore,
            ItemStack rightBefore,
            ItemStack targetStack,
            int xpCostBefore,
            int repairMatCostBefore,
            Container inputSlots,
            ContainerLevelAccess access) {
        if (player.isCreative() || targetStack.isEmpty() || rightBefore.isEmpty()) {
            return;
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) {
            return;
        }

        int newOrUpgradedCount = countNewOrUpgradedEnchantments(leftBefore, targetStack);
        boolean addedOrUpgradedEnchants = newOrUpgradedCount > 0;
        boolean repairedDurability = leftBefore.isDamageableItem()
                && leftBefore.getDamageValue() > 0
                && targetStack.getDamageValue() < leftBefore.getDamageValue();

        if (addedOrUpgradedEnchants) {
            handleAnvilEnchanting(player, data, leftBefore, targetStack, xpCostBefore, newOrUpgradedCount, access);
        } else if (repairedDurability) {
            handleAnvilRepairing(player, data, leftBefore, targetStack, xpCostBefore, repairMatCostBefore, inputSlots, access);
        }
    }

    private static void handleAnvilEnchanting(
            ServerPlayer player,
            CharacterData data,
            ItemStack leftBefore,
            ItemStack targetStack,
            int xpCostBefore,
            int newOrUpgradedCount,
            ContainerLevelAccess access) {
        int dc = Math.min(18, 10 + 2 * newOrUpgradedCount + Math.min(4, Math.max(0, xpCostBefore) / 5));
        ArtisanTool tool = ArtisanTool.SMITHS_TOOLS;
        Skill skill = Skill.ARCANA;
        boolean hasTool = data.hasArtisanTool(tool);
        ArtisanRollResult roll = rollArtisanCheck(player, data, skill, tool, dc);
        RandomSource rng = player.getRandom();

        String outcomeKey;
        String outcomeRu;

        if (roll.isCritSuccess()) {
            boolean boosted = rng.nextBoolean() && tryBoostOneNewEnchantment(leftBefore, targetStack);
            if (boosted) {
                outcomeKey = "smith_crit_boost";
                outcomeRu = "Одно из новых зачарований усилено!";
            } else {
                if (xpCostBefore > 0) {
                    player.giveExperienceLevels(xpCostBefore);
                }
                outcomeKey = "smith_crit_xp";
                outcomeRu = "Сбережён опыт.";
            }
        } else if (roll.success()) {
            outcomeKey = "smith_success";
            outcomeRu = "Наложение чар прошло без потерь.";
        } else if (roll.isCritFail()) {
            addRandomCurse(player, targetStack, rng);
            if (canApplyPartialEnchantFail(leftBefore, targetStack)) {
                applyPartialEnchantFail(leftBefore, targetStack);
                outcomeRu = "На предмет легло проклятие! Наложилась только часть чар.";
            } else {
                player.giveExperienceLevels(-Math.max(1, xpCostBefore / 2));
                outcomeRu = "На предмет легло проклятие! Потрачено больше уровней опыта.";
            }
            outcomeKey = "smith_fail_crit";
        } else {
            List<String> mishaps = new ArrayList<>();
            mishaps.add("NO_ENCHANTS");
            if (canApplyPartialEnchantFail(leftBefore, targetStack)) mishaps.add("PARTIAL_ENCHANTS");
            mishaps.add("CURSE");
            mishaps.add("EXTRA_XP");
            if (targetStack.isDamageableItem()) mishaps.add("DURABILITY");
            mishaps.add("ANVIL_WEAR");

            String chosen = mishaps.get(rng.nextInt(mishaps.size()));
            switch (chosen) {
                case "NO_ENCHANTS" -> {
                    copyEnchantments(leftBefore, targetStack);
                    outcomeKey = "smith_fail_none";
                    outcomeRu = "Новые чары не наложились.";
                }
                case "PARTIAL_ENCHANTS" -> {
                    applyPartialEnchantFail(leftBefore, targetStack);
                    outcomeKey = "smith_fail_partial";
                    outcomeRu = "Наложилась только часть чар.";
                }
                case "CURSE" -> {
                    addRandomCurse(player, targetStack, rng);
                    outcomeKey = "smith_fail_curse";
                    outcomeRu = "На предмет легло проклятие!";
                }
                case "EXTRA_XP" -> {
                    player.giveExperienceLevels(-Math.max(1, xpCostBefore / 2));
                    outcomeKey = "smith_fail_xp";
                    outcomeRu = "Потрачено больше уровней опыта.";
                }
                case "DURABILITY" -> {
                    damageItemFraction(targetStack, 0.15 + rng.nextDouble() * 0.10, rng);
                    outcomeKey = "smith_fail_durability";
                    outcomeRu = "Потеряна прочность предмета.";
                }
                default -> {
                    damageAnvilBlock(access);
                    outcomeKey = "smith_fail_anvil";
                    outcomeRu = "Наковальня получила дополнительный износ.";
                }
            }
        }

        notifyAndLog(player, skill, tool, hasTool, roll, dc, outcomeKey, "Наковальня (зачарование)",
                targetStack.getHoverName().getString(), outcomeRu);
    }

    private static void handleAnvilRepairing(
            ServerPlayer player,
            CharacterData data,
            ItemStack leftBefore,
            ItemStack targetStack,
            int xpCostBefore,
            int repairMatCostBefore,
            Container inputSlots,
            ContainerLevelAccess access) {
        boolean heavyOrTool = ArmorRegistry.getArmorType(leftBefore.getItem()) == ArmorType.HEAVY
                || leftBefore.getItem() instanceof DiggerItem;
        Skill skill = heavyOrTool ? Skill.ATHLETICS : Skill.SLEIGHT_OF_HAND;
        ArtisanTool tool = ArtisanTool.TINKERS_TOOLS;
        int restored = Math.max(1, leftBefore.getDamageValue() - targetStack.getDamageValue());
        int dc = (restored * 2 >= leftBefore.getMaxDamage()) ? 13 : 11;
        boolean hasTool = data.hasArtisanTool(tool);
        ArtisanRollResult roll = rollArtisanCheck(player, data, skill, tool, dc);
        RandomSource rng = player.getRandom();

        String outcomeKey;
        String outcomeRu;

        if (roll.isCritSuccess()) {
            targetStack.setDamageValue(0);
            if (xpCostBefore > 0) {
                player.giveExperienceLevels(xpCostBefore);
            }
            int prevCost = leftBefore.getOrDefault(DataComponents.REPAIR_COST, 0);
            targetStack.set(DataComponents.REPAIR_COST, prevCost);
            outcomeKey = "tinker_crit";
            outcomeRu = "Идеальная починка: полная прочность, опыт и цена работы сохранены!";
        } else if (roll.success()) {
            outcomeKey = "tinker_success";
            outcomeRu = "Починка прошла успешно.";
        } else if (roll.isCritFail()) {
            reduceRestoredDurability(leftBefore, targetStack, restored, 0.70);
            player.giveExperienceLevels(-Math.max(1, xpCostBefore));
            outcomeKey = "tinker_fail_crit";
            outcomeRu = "Починка вышла неполной. Потрачено больше уровней опыта.";
        } else {
            List<String> mishaps = new ArrayList<>();
            mishaps.add("PARTIAL_REPAIR");
            mishaps.add("EXTRA_XP");
            mishaps.add("HIGHER_WORK_COST");
            mishaps.add("ANVIL_WEAR");
            if (repairMatCostBefore > 0 && !inputSlots.getItem(1).isEmpty()) {
                mishaps.add("EXTRA_MATERIAL");
            }
            String chosen = mishaps.get(rng.nextInt(mishaps.size()));
            switch (chosen) {
                case "PARTIAL_REPAIR" -> {
                    reduceRestoredDurability(leftBefore, targetStack, restored, 0.50 + rng.nextDouble() * 0.25);
                    outcomeKey = "tinker_fail_durability";
                    outcomeRu = "Починка вышла неполной.";
                }
                case "EXTRA_XP" -> {
                    player.giveExperienceLevels(-Math.max(1, xpCostBefore));
                    outcomeKey = "tinker_fail_xp";
                    outcomeRu = "Потрачено больше уровней опыта.";
                }
                case "HIGHER_WORK_COST" -> {
                    int currentPenalty = targetStack.getOrDefault(DataComponents.REPAIR_COST, 0);
                    targetStack.set(DataComponents.REPAIR_COST, currentPenalty + 2);
                    outcomeKey = "tinker_fail_work_cost";
                    outcomeRu = "Увеличена стоимость последующей работы.";
                }
                case "EXTRA_MATERIAL" -> {
                    ItemStack mat = inputSlots.getItem(1);
                    if (!mat.isEmpty()) {
                        mat.shrink(1);
                        inputSlots.setChanged();
                    }
                    outcomeKey = "tinker_fail_material";
                    outcomeRu = "Потрачена дополнительная единица материала.";
                }
                default -> {
                    damageAnvilBlock(access);
                    outcomeKey = "tinker_fail_anvil";
                    outcomeRu = "Наковальня получила дополнительный износ.";
                }
            }
        }

        notifyAndLog(player, skill, tool, hasTool, roll, dc, outcomeKey, "Наковальня (починка)",
                targetStack.getHoverName().getString(), outcomeRu);
    }

    // =========================================================================
    // Вспомогательные методы чар, прочности и наковальни
    // =========================================================================

    private static DataComponentType<ItemEnchantments> getEnchantComponentType(ItemStack stack) {
        return stack.is(Items.ENCHANTED_BOOK) ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
    }

    private static ItemEnchantments getEnchants(ItemStack stack) {
        return stack.getOrDefault(getEnchantComponentType(stack), ItemEnchantments.EMPTY);
    }

    private static void copyEnchantments(ItemStack from, ItemStack to) {
        ItemEnchantments src = getEnchants(from);
        to.set(getEnchantComponentType(to), src);
    }

    private static int countNewOrUpgradedEnchantments(ItemStack before, ItemStack after) {
        ItemEnchantments oldMap = getEnchants(before);
        ItemEnchantments newMap = getEnchants(after);
        int count = 0;
        for (var entry : newMap.entrySet()) {
            Holder<Enchantment> ench = entry.getKey();
            int afterLvl = entry.getIntValue();
            int beforeLvl = oldMap.getLevel(ench);
            if (afterLvl > beforeLvl) {
                count++;
            }
        }
        return count;
    }

    private static boolean hasEnchantAboveLevelOne(ItemStack stack) {
        for (var entry : getEnchants(stack).entrySet()) {
            if (entry.getIntValue() > 1) return true;
        }
        return false;
    }

    private static void weakenHighestEnchant(ItemStack stack) {
        DataComponentType<ItemEnchantments> type = getEnchantComponentType(stack);
        ItemEnchantments current = stack.getOrDefault(type, ItemEnchantments.EMPTY);
        Holder<Enchantment> best = null;
        int bestLvl = 1;
        for (var entry : current.entrySet()) {
            if (entry.getIntValue() > bestLvl) {
                bestLvl = entry.getIntValue();
                best = entry.getKey();
            }
        }
        if (best != null) {
            ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(current);
            mut.set(best, bestLvl - 1);
            stack.set(type, mut.toImmutable());
        }
    }

    private static boolean canApplyPartialEnchantFail(ItemStack before, ItemStack after) {
        int newCount = countNewOrUpgradedEnchantments(before, after);
        if (newCount >= 2) return true;
        ItemEnchantments oldMap = getEnchants(before);
        for (var entry : getEnchants(after).entrySet()) {
            if (entry.getIntValue() > oldMap.getLevel(entry.getKey()) && entry.getIntValue() > 1) {
                return true;
            }
        }
        return false;
    }

    private static void applyPartialEnchantFail(ItemStack before, ItemStack after) {
        DataComponentType<ItemEnchantments> type = getEnchantComponentType(after);
        ItemEnchantments oldMap = getEnchants(before);
        ItemEnchantments current = after.getOrDefault(type, ItemEnchantments.EMPTY);
        List<Holder<Enchantment>> changed = new ArrayList<>();
        for (var entry : current.entrySet()) {
            if (entry.getIntValue() > oldMap.getLevel(entry.getKey())) {
                changed.add(entry.getKey());
            }
        }
        ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(current);
        if (changed.size() >= 2) {
            int toRevert = Math.max(1, changed.size() / 2);
            for (int i = changed.size() - 1; i >= 0 && toRevert > 0; i--, toRevert--) {
                Holder<Enchantment> h = changed.get(i);
                int prevLvl = oldMap.getLevel(h);
                mut.set(h, prevLvl); // 0 removes the enchantment
            }
        } else if (changed.size() == 1) {
            Holder<Enchantment> h = changed.get(0);
            int curLvl = current.getLevel(h);
            if (curLvl > 1) {
                mut.set(h, curLvl - 1);
            }
        }
        after.set(type, mut.toImmutable());
    }

    private static boolean tryBoostOneNewEnchantment(ItemStack before, ItemStack after) {
        DataComponentType<ItemEnchantments> type = getEnchantComponentType(after);
        ItemEnchantments oldMap = getEnchants(before);
        ItemEnchantments current = after.getOrDefault(type, ItemEnchantments.EMPTY);
        for (var entry : current.entrySet()) {
            Holder<Enchantment> h = entry.getKey();
            int curLvl = entry.getIntValue();
            if (curLvl > oldMap.getLevel(h) && curLvl < h.value().getMaxLevel()) {
                ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(current);
                mut.set(h, curLvl + 1);
                after.set(type, mut.toImmutable());
                return true;
            }
        }
        return false;
    }

    private static void addRandomCurse(ServerPlayer player, ItemStack stack, RandomSource rng) {
        var reg = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        boolean isArmor = ArmorRegistry.isWearableArmor(stack.getItem());
        Holder<Enchantment> curse = (isArmor && rng.nextBoolean())
                ? reg.getHolderOrThrow(Enchantments.BINDING_CURSE)
                : reg.getHolderOrThrow(Enchantments.VANISHING_CURSE);
        DataComponentType<ItemEnchantments> type = getEnchantComponentType(stack);
        ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(stack.getOrDefault(type, ItemEnchantments.EMPTY));
        mut.set(curse, 1);
        stack.set(type, mut.toImmutable());
    }

    private static void damageItemFraction(ItemStack stack, double fraction, RandomSource rng) {
        if (!stack.isDamageableItem()) return;
        int loss = Math.max(1, (int) Math.round(stack.getMaxDamage() * fraction));
        int nextDamage = Math.min(stack.getMaxDamage() - 1, stack.getDamageValue() + loss);
        stack.setDamageValue(nextDamage);
    }

    private static void reduceRestoredDurability(ItemStack leftBefore, ItemStack targetStack, int restored, double penaltyFraction) {
        int loss = Math.max(1, (int) Math.round(restored * penaltyFraction));
        int nextDamage = Math.min(leftBefore.getDamageValue(), targetStack.getDamageValue() + loss);
        targetStack.setDamageValue(nextDamage);
    }

    private static void damageAnvilBlock(ContainerLevelAccess access) {
        access.execute((level, pos) -> {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof AnvilBlock) {
                BlockState damaged = AnvilBlock.damage(state);
                if (damaged == null) {
                    level.removeBlock(pos, false);
                    level.levelEvent(1029, pos, 0);
                } else {
                    level.setBlock(pos, damaged, 2);
                    level.levelEvent(1030, pos, 0);
                }
            }
        });
    }

    // =========================================================================
    // Бросок, уведомление на экране и журнал боя
    // =========================================================================

    private static ArtisanRollResult rollArtisanCheck(
            ServerPlayer player, CharacterData data, Skill skill, ArtisanTool tool, int dc) {
        CharacterData.SkillCheckResult base = data.rollSkillCheckDetailed(
                skill, dc, player, RollType.NORMAL, 0, null, false);
        int toolBonus = data.hasArtisanTool(tool) ? data.getProficiencyBonus() : 0;
        int finalTotal = base.total() + toolBonus;
        int natRoll = base.rollResult().getRawD20Roll();
        boolean isCritSuccess = (natRoll == 20);
        boolean isCritFail = (natRoll == 1);
        boolean success = isCritSuccess || (!isCritFail && finalTotal >= dc);
        return new ArtisanRollResult(base, toolBonus, finalTotal, natRoll, isCritSuccess, isCritFail, success);
    }

    private static void notifyAndLog(
            ServerPlayer player,
            Skill skill,
            ArtisanTool tool,
            boolean hasTool,
            ArtisanRollResult roll,
            int dc,
            String outcomeKey,
            String stationRu,
            String itemLabel,
            String outcomeRu) {
        D20RollResult rr = roll.baseResult().rollResult();
        int visualOutcome = roll.isCritSuccess()
                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_SUCCESS
                : (roll.isCritFail()
                        ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_FAIL
                        : (roll.success()
                                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS
                                : com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_FAIL));
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncDiceRollPacket(
                com.dndmod.dndmod.weapon.DiceRollVisual.SLOT_INTERFACE_OVERLAY,
                visualOutcome,
                true,
                rr.toVisualDice()));

        if (roll.isCritSuccess()) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.3F);
        } else if (roll.success()) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.15F);
        } else {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.75F, 0.9F);
        }

        String skillRu = switch (skill) {
            case MEDICINE -> "Медицина";
            case ARCANA -> "Магия";
            case ATHLETICS -> "Атлетика";
            case SLEIGHT_OF_HAND -> "Ловкость рук";
            default -> skill.getEnglishName();
        };
        String toolRu = switch (tool) {
            case ALCHEMISTS_SUPPLIES -> "Инструменты алхимика";
            case CALLIGRAPHERS_SUPPLIES -> "Инструменты каллиграфа";
            case SMITHS_TOOLS -> "Инструменты кузнеца";
            case TINKERS_TOOLS -> "Инструменты ремонтника";
            case POISONERS_KIT -> "Инструменты отравителя";
        };
        String verdictRu = roll.isCritSuccess() ? "Крит. успех!"
                : (roll.isCritFail() ? "Крит. провал!" : (roll.success() ? "Успех!" : "Провал."));

        StringBuilder log = new StringBuilder();
        log.append("[Ремесло] ").append(stationRu).append(": ").append(itemLabel).append('\n');
        log.append("Навык: ").append(skillRu).append('\n');
        if (hasTool) {
            log.append("Инструмент: ").append(toolRu).append('\n');
        }
        log.append("d20: ").append(rr.getFormattedRolls()).append('\n');
        log.append("Модификатор: ").append(formatSigned(roll.baseResult().abilityMod())).append('\n');
        if (roll.baseResult().profBonus() != 0) {
            log.append("Бонус мастерства: ").append(formatSigned(roll.baseResult().profBonus())).append('\n');
        }
        if (roll.toolBonus() != 0) {
            log.append("Бонус инструмента: ").append(formatSigned(roll.toolBonus())).append('\n');
        }
        log.append("Итого: ").append(roll.finalTotal()).append(" против СЛ ").append(dc).append('\n');
        log.append(verdictRu).append(' ').append(outcomeRu);
        CombatLogManager.logAndSync(log.toString(), player);
    }

    private static String formatSigned(int v) {
        return v >= 0 ? ("+" + v) : String.valueOf(v);
    }
}
