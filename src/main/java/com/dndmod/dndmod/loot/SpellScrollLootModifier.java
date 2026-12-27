package com.dndmod.dndmod.loot;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.item.WrittenSpellScrollItem;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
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
 * Глобальный модификатор лута, добавляющий коллекционные свитки заклинаний (ур. 0–5)
 * в ванильные сундуки структур с прогрессией редкости и силы заклинаний.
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
        if (!path.startsWith("chests/")) {
            return generatedLoot;
        }

        LootTier tier = resolveTier(path);
        if (tier == null) {
            return generatedLoot;
        }

        RandomSource random = context.getRandom();
        if (random.nextFloat() > tier.chance()) {
            return generatedLoot;
        }

        int charLevel = 1;
        if (context.hasParam(LootContextParams.THIS_ENTITY) && context.getParam(LootContextParams.THIS_ENTITY) instanceof Player player) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated()) {
                charLevel = Math.max(1, Math.min(10, data.getLevel()));
            }
        }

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

    private static LootTier resolveTier(String path) {
        // Tier 5: эндгейм (Древний город, Город Края, уникальные/зловещие награды испытаний)
        if (path.equals("chests/end_city_treasure") || path.equals("chests/ancient_city")) {
            return new LootTier(0.60f, 1, 2, new int[]{0, 0, 0, 20, 40, 40});
        }
        if (path.equals("chests/trial_chambers/reward_unique")
                || path.equals("chests/trial_chambers/reward_ominous_rare")
                || path.equals("chests/trial_chambers/reward_ominous_unique")) {
            return new LootTier(0.60f, 1, 1, new int[]{0, 0, 0, 20, 40, 40});
        }

        // Tier 4: поздняя игра (Бастион, редкие/зловещие залы испытаний)
        if (path.startsWith("chests/bastion_")
                || path.equals("chests/trial_chambers/reward_rare")
                || path.equals("chests/trial_chambers/reward_ominous")
                || path.equals("chests/trial_chambers/reward_ominous_common")) {
            return new LootTier(0.48f, 1, 1, new int[]{0, 0, 15, 35, 35, 15});
        }

        // Tier 3: середина игры (Библиотека крепости, крепость, адская крепость, особняк, обычные залы испытаний)
        if (path.equals("chests/stronghold_library")) {
            return new LootTier(0.65f, 1, 2, new int[]{0, 15, 35, 35, 15, 0});
        }
        if (path.startsWith("chests/stronghold_")
                || path.equals("chests/nether_bridge")
                || path.equals("chests/woodland_mansion")
                || path.startsWith("chests/trial_chambers/")) {
            return new LootTier(0.40f, 1, 1, new int[]{0, 15, 35, 35, 15, 0});
        }

        // Tier 2: данжи обычного мира
        if (path.equals("chests/simple_dungeon")
                || path.equals("chests/abandoned_mineshaft")
                || path.equals("chests/desert_pyramid")
                || path.equals("chests/jungle_temple")
                || path.equals("chests/buried_treasure")
                || path.equals("chests/pillager_outpost")
                || path.equals("chests/underwater_ruin_big")) {
            return new LootTier(0.32f, 1, 1, new int[]{15, 40, 35, 10, 0, 0});
        }

        // Tier 1: ранние структуры
        if (path.startsWith("chests/village/")
                || path.equals("chests/igloo_chest")
                || path.startsWith("chests/shipwreck_")
                || path.equals("chests/underwater_ruin_small")
                || path.equals("chests/ruined_portal")) {
            return new LootTier(0.22f, 1, 1, new int[]{45, 45, 10, 0, 0, 0});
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

    private static Spell pickRandomSpellOfLevel(int desiredLevel, RandomSource random) {
        List<Spell> exact = collectSpellsOfLevel(desiredLevel);
        if (!exact.isEmpty()) {
            return exact.get(random.nextInt(exact.size()));
        }
        for (int delta = 1; delta <= 5; delta++) {
            if (desiredLevel - delta >= 0) {
                List<Spell> lower = collectSpellsOfLevel(desiredLevel - delta);
                if (!lower.isEmpty()) {
                    return lower.get(random.nextInt(lower.size()));
                }
            }
            if (desiredLevel + delta <= 5) {
                List<Spell> higher = collectSpellsOfLevel(desiredLevel + delta);
                if (!higher.isEmpty()) {
                    return higher.get(random.nextInt(higher.size()));
                }
            }
        }
        return null;
    }

    private static List<Spell> collectSpellsOfLevel(int level) {
        List<Spell> list = new ArrayList<>();
        for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
            if (!WrittenSpellScrollItem.isFeatureSpell(spell) && spell.getLevel() == level) {
                list.add(spell);
            }
        }
        return list;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
