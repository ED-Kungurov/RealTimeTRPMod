package com.dndmod.dndmod.loot;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.item.WrittenSpellScrollItem;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Глобальный модификатор лута, добавляющий коллекционные свитки заклинаний (ур. 0–5):
 * - основной источник: археология (подозрительный песок и гравий);
 * - редкий дополнительный источник: ванильные сундуки структур.
 * Также предоставляет общий метод подбора свитков 0–2 ур. для торговли.
 */
public class SpellScrollLootModifier extends LootModifier {

    public static final MapCodec<SpellScrollLootModifier> CODEC = RecordCodecBuilder.mapCodec(
            inst -> codecStart(inst).apply(inst, SpellScrollLootModifier::new)
    );

    private record LootTier(float chance, int minRolls, int maxRolls, int[] weights) {}

    public SpellScrollLootModifier(LootItemCondition[] conditionsIn) {
        super(conditionsIn);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        ResourceLocation tableId = context.getQueriedLootTableId();
        if (tableId == null) {
            return generatedLoot;
        }
        String path = tableId.getPath();

        if (path.startsWith("archaeology/")) {
            return applyArchaeologyLoot(generatedLoot, context, path);
        }
        if (path.startsWith("chests/")) {
            return applyChestLoot(generatedLoot, context, path);
        }
        return generatedLoot;
    }

    private static ObjectArrayList<ItemStack> applyArchaeologyLoot(ObjectArrayList<ItemStack> generatedLoot,
                                                                   LootContext context,
                                                                   String path) {
        LootTier tier = resolveArchaeologyTier(path);
        if (tier == null) {
            return generatedLoot;
        }

        RandomSource random = context.getRandom();
        // БАГФИКС: Ранее использовалось сравнение `>`, из-за которого при значении 0.0f
        // случайное число 0.0f проходило проверку даже при нулевом шансе.
        // ПРИЧИНА: RandomSource.nextFloat() возвращает [0.0f, 1.0f), поэтому корректная граница — `>=`.
        if (random.nextFloat() >= tier.chance()) {
            return generatedLoot;
        }

        int charLevel = resolveCharacterLevel(context);
        int[] weights = adjustWeightsForLevel(tier.weights(), charLevel);
        int spellLevel = pickWeightedLevel(weights, random);
        Spell picked = pickRandomSpellOfLevel(spellLevel, random);
        if (picked != null) {
            ItemStack scroll = WrittenSpellScrollItem.createForSpell(picked);
            if (!scroll.isEmpty()) {
                // ВАЖНО: В Minecraft 1.21.1 BrushableBlockEntity.unpackLootTable ожидает ровно 1 предмет —
                // все элементы с индексом 1+ отбрасываются с предупреждением в логе.
                // Поэтому при срабатывании шанса мы заменяем выпавший предмет свитком.
                generatedLoot.clear();
                generatedLoot.add(scroll);
            }
        }
        return generatedLoot;
    }

    private static ObjectArrayList<ItemStack> applyChestLoot(ObjectArrayList<ItemStack> generatedLoot,
                                                             LootContext context,
                                                             String path) {
        LootTier tier = resolveChestTier(path);
        if (tier == null) {
            return generatedLoot;
        }

        RandomSource random = context.getRandom();
        // БАГФИКС: Ранее использовалось сравнение `>`, из-за которого при значении 0.0f
        // случайное число 0.0f проходило проверку даже при нулевом шансе.
        // ПРИЧИНА: RandomSource.nextFloat() возвращает [0.0f, 1.0f), поэтому корректная граница — `>=`.
        if (random.nextFloat() >= tier.chance()) {
            return generatedLoot;
        }

        int charLevel = resolveCharacterLevel(context);
        int[] weights = adjustWeightsForLevel(tier.weights(), charLevel);
        int rolls = tier.minRolls() + random.nextInt(Math.max(1, tier.maxRolls() - tier.minRolls() + 1));
        for (int i = 0; i < rolls; i++) {
            int spellLevel = pickWeightedLevel(weights, random);
            Spell picked = pickRandomSpellOfLevel(spellLevel, random);
            if (picked != null) {
                ItemStack scroll = WrittenSpellScrollItem.createForSpell(picked);
                if (!scroll.isEmpty()) {
                    generatedLoot.add(scroll);
                }
            }
        }
        return generatedLoot;
    }

    private static int resolveCharacterLevel(LootContext context) {
        int charLevel = 1;
        if (context.hasParam(LootContextParams.THIS_ENTITY) && context.getParam(LootContextParams.THIS_ENTITY) instanceof Player player) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated()) {
                charLevel = Math.max(1, Math.min(10, data.getLevel()));
            }
        }
        return charLevel;
    }

    private static LootTier resolveArchaeologyTier(String path) {
        // Подозрительный гравий (руины троп, редкий пул)
        if (path.equals("archaeology/trail_ruins_rare")) {
            return new LootTier(0.55f, 1, 1, new int[]{0, 5, 15, 30, 30, 20});
        }
        // Подозрительный песок (пустынная пирамида)
        if (path.equals("archaeology/desert_pyramid")) {
            return new LootTier(0.45f, 1, 1, new int[]{5, 20, 30, 25, 15, 5});
        }
        // Подозрительный гравий (холодные подводные руины)
        if (path.equals("archaeology/ocean_ruin_cold")) {
            return new LootTier(0.42f, 1, 1, new int[]{10, 30, 30, 20, 10, 0});
        }
        // Подозрительный песок (тёплые подводные руины)
        if (path.equals("archaeology/ocean_ruin_warm")) {
            return new LootTier(0.40f, 1, 1, new int[]{15, 35, 30, 15, 5, 0});
        }
        // Подозрительный песок (пустынный колодец)
        if (path.equals("archaeology/desert_well")) {
            return new LootTier(0.38f, 1, 1, new int[]{25, 40, 25, 10, 0, 0});
        }
        // Подозрительный гравий (руины троп, основной массив блоков)
        if (path.equals("archaeology/trail_ruins_common")) {
            return new LootTier(0.34f, 1, 1, new int[]{15, 30, 30, 18, 7, 0});
        }
        // Резервный профиль для любых модовых таблиц archaeology/*
        return new LootTier(0.38f, 1, 1, new int[]{15, 30, 25, 18, 9, 3});
    }

    private static LootTier resolveChestTier(String path) {
        // Tier 5: эндгейм (Древний город, Город Края, уникальные/зловещие награды испытаний) — редко
        if (path.equals("chests/end_city_treasure") || path.equals("chests/ancient_city")
                || path.equals("chests/trial_chambers/reward_unique")
                || path.equals("chests/trial_chambers/reward_ominous_rare")
                || path.equals("chests/trial_chambers/reward_ominous_unique")) {
            return new LootTier(0.16f, 1, 1, new int[]{0, 0, 0, 20, 40, 40});
        }

        // Tier 4: поздняя игра (Бастион, редкие/зловещие залы испытаний) — редко
        if (path.startsWith("chests/bastion_")
                || path.equals("chests/trial_chambers/reward_rare")
                || path.equals("chests/trial_chambers/reward_ominous")
                || path.equals("chests/trial_chambers/reward_ominous_common")) {
            return new LootTier(0.12f, 1, 1, new int[]{0, 0, 15, 35, 35, 15});
        }

        // Tier 3: середина игры (Библиотека крепости — чуть чаще прочих сундуков тира)
        if (path.equals("chests/stronghold_library")) {
            return new LootTier(0.15f, 1, 1, new int[]{0, 15, 35, 35, 15, 0});
        }
        if (path.startsWith("chests/stronghold_")
                || path.equals("chests/nether_bridge")
                || path.equals("chests/woodland_mansion")
                || path.startsWith("chests/trial_chambers/")) {
            return new LootTier(0.10f, 1, 1, new int[]{0, 15, 35, 35, 15, 0});
        }

        // Tier 2: данжи обычного мира — редко
        if (path.equals("chests/simple_dungeon")
                || path.equals("chests/abandoned_mineshaft")
                || path.equals("chests/desert_pyramid")
                || path.equals("chests/jungle_temple")
                || path.equals("chests/buried_treasure")
                || path.equals("chests/pillager_outpost")
                || path.equals("chests/underwater_ruin_big")) {
            return new LootTier(0.07f, 1, 1, new int[]{15, 40, 35, 10, 0, 0});
        }

        // Tier 1: ранние структуры — очень редко
        if (path.startsWith("chests/village/")
                || path.equals("chests/igloo_chest")
                || path.startsWith("chests/shipwreck_")
                || path.equals("chests/underwater_ruin_small")
                || path.equals("chests/ruined_portal")) {
            return new LootTier(0.04f, 1, 1, new int[]{45, 45, 10, 0, 0, 0});
        }

        return null;
    }

    private static int[] adjustWeightsForLevel(int[] base, int charLevel) {
        int[] adjusted = new int[6];
        for (int lvl = 0; lvl < 6; lvl++) {
            if (base[lvl] <= 0) {
                adjusted[lvl] = 0;
                continue;
            }
            // Мягко повышаем вес более сильных свитков по мере роста уровня персонажа (1..10).
            double factor = 1.0 + ((charLevel - 1) / 9.0) * (lvl * 0.25);
            adjusted[lvl] = Math.max(1, (int) Math.round(base[lvl] * factor));
        }
        return adjusted;
    }

    private static int pickWeightedLevel(int[] weights, RandomSource random) {
        int total = 0;
        for (int w : weights) {
            total += w;
        }
        if (total <= 0) {
            return 0;
        }
        int roll = random.nextInt(total);
        int acc = 0;
        for (int lvl = 0; lvl < weights.length; lvl++) {
            acc += weights[lvl];
            if (roll < acc) {
                return lvl;
            }
        }
        return 0;
    }

    /**
     * Подбирает случайное заклинание строго указанного уровня для торговли (без перехода на другие уровни).
     * Приоритет: (1) предпочтительные классы без дублей -> (2) предпочтительные классы с дублями ->
     * (3) любые классы без дублей -> (4) любые классы с дублями.
     */
    @Nullable
    public static Spell pickTradeSpellOfLevel(int exactLevel,
                                                @Nullable Set<CharacterClass> preferredClasses,
                                                @Nullable Set<String> excludedIds,
                                                RandomSource random) {
        boolean hasPreferred = preferredClasses != null && !preferredClasses.isEmpty();
        boolean hasExcluded = excludedIds != null && !excludedIds.isEmpty();

        if (hasPreferred) {
            if (hasExcluded) {
                List<Spell> preferredUnique = collectSpellsOfLevel(exactLevel, preferredClasses, excludedIds);
                if (!preferredUnique.isEmpty()) {
                    return preferredUnique.get(random.nextInt(preferredUnique.size()));
                }
            }
            List<Spell> preferredAny = collectSpellsOfLevel(exactLevel, preferredClasses, null);
            if (!preferredAny.isEmpty()) {
                return preferredAny.get(random.nextInt(preferredAny.size()));
            }
        }

        if (hasExcluded) {
            List<Spell> anyUnique = collectSpellsOfLevel(exactLevel, null, excludedIds);
            if (!anyUnique.isEmpty()) {
                return anyUnique.get(random.nextInt(anyUnique.size()));
            }
        }

        List<Spell> any = collectSpellsOfLevel(exactLevel, null, null);
        if (!any.isEmpty()) {
            return any.get(random.nextInt(any.size()));
        }
        return null;
    }

    private static Spell pickRandomSpellOfLevel(int desiredLevel, RandomSource random) {
        List<Spell> exact = collectSpellsOfLevel(desiredLevel, null, null);
        if (!exact.isEmpty()) {
            return exact.get(random.nextInt(exact.size()));
        }
        for (int delta = 1; delta <= 5; delta++) {
            if (desiredLevel - delta >= 0) {
                List<Spell> lower = collectSpellsOfLevel(desiredLevel - delta, null, null);
                if (!lower.isEmpty()) {
                    return lower.get(random.nextInt(lower.size()));
                }
            }
            if (desiredLevel + delta <= 5) {
                List<Spell> higher = collectSpellsOfLevel(desiredLevel + delta, null, null);
                if (!higher.isEmpty()) {
                    return higher.get(random.nextInt(higher.size()));
                }
            }
        }
        return null;
    }

    private static List<Spell> collectSpellsOfLevel(int level,
                                                    @Nullable Set<CharacterClass> preferredClasses,
                                                    @Nullable Set<String> excludedIds) {
        List<Spell> list = new ArrayList<>();
        boolean filterClasses = preferredClasses != null && !preferredClasses.isEmpty();
        boolean filterExcluded = excludedIds != null && !excludedIds.isEmpty();
        for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
            if (WrittenSpellScrollItem.isFeatureSpell(spell) || spell.getLevel() != level) {
                continue;
            }
            if (filterExcluded && excludedIds.contains(spell.getId())) {
                continue;
            }
            if (filterClasses) {
                Set<CharacterClass> allowed = spell.getAllowedClasses();
                if (allowed == null || allowed.isEmpty()) {
                    continue;
                }
                boolean matches = false;
                for (CharacterClass cls : preferredClasses) {
                    if (allowed.contains(cls)) {
                        matches = true;
                        break;
                    }
                }
                if (!matches) {
                    continue;
                }
            }
            list.add(spell);
        }
        return list;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
