package com.dndmod.dndmod.spell.helper;

import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.FeatureSpell;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.spell.MetamagicRegistry;
import com.dndmod.dndmod.spell.SpellRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Set;

/**
 * Общий серверно-клиентский хелпер для извлечения ID способностей и создания ItemStack свитков/умений.
 */
public final class SpellScrollHelper {

    private static final Set<String> CLASS_ABILITY_IDS = Set.of(
            "bardic_inspiration",
            "combat_inspiration",
            "lay_on_hands",
            "sacred_weapon",
            "turn_the_unholy",
            // Фикс отображения иконки Изгнания нежити в хотбаре.
            "turn_undead",
            "natures_wrath",
            "turn_the_faithless",
            "abjure_enemy",
            "vow_of_enmity",
            "guided_strike",
            "war_gods_blessing",
            "war_priest_attack",
            "one_with_shadows",
            "dragon_breath",
            "druid_recovery",
            "radiance_of_the_dawn",
            "arcane_recovery",
            "projected_ward",
            "slot_to_sorcery_points",
            "sorcery_points_to_slot",
            "invoke_duplicity",
            "cloak_of_shadows",
            "preserve_life",
            // ФИКС БАГА: BlessingOfTheTricksterSpell и CharmAnimalsAndPlantsSpell наследуют Spell (а не FeatureSpell),
            // из-за чего без записи в CLASS_ABILITY_IDS создавались как SPELL_SCROLL вместо CLASS_ABILITY и не получали иконки.
            "blessing_of_the_trickster",
            "charm_animals_and_plants"
    );

    private SpellScrollHelper() {}

    public static String extractAbilityId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        if (stack.is(ModItems.FIREBALL_SCROLL.get())) return "fireball";
        if (stack.is(ModItems.MAGIC_MISSILE_SCROLL.get())) return "magic_missile";
        if (stack.is(ModItems.MISTY_STEP_SCROLL.get())) return "misty_step";
        if (stack.is(ModItems.FIREBOLT_SCROLL.get())) return "firebolt";
        if (stack.is(ModItems.SCORCHING_RAY_SCROLL.get())) return "scorching_ray";

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            if (tag.contains("ManeuverId")) return tag.getString("ManeuverId");
            if (tag.contains("AbilityId")) return tag.getString("AbilityId");
            if (tag.contains("SpellId")) return tag.getString("SpellId");
        }
        return "";
    }

    public static ItemStack createSpellItemStack(String spellId) {
        if (spellId == null || spellId.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return switch (spellId) {
            case "fireball" -> new ItemStack(ModItems.FIREBALL_SCROLL.get());
            case "magic_missile" -> new ItemStack(ModItems.MAGIC_MISSILE_SCROLL.get());
            case "misty_step" -> new ItemStack(ModItems.MISTY_STEP_SCROLL.get());
            case "firebolt" -> new ItemStack(ModItems.FIREBOLT_SCROLL.get());
            case "scorching_ray" -> new ItemStack(ModItems.SCORCHING_RAY_SCROLL.get());
            default -> createTaggedStack(spellId);
        };
    }

    private static ItemStack createTaggedStack(String spellId) {
        if (ManeuverRegistry.getManeuver(spellId) != null) {
            return makeTagged(ModItems.BATTLE_MANEUVER.get(), "ManeuverId", spellId);
        }
        if (MetamagicRegistry.isMetamagic(spellId)) {
            return makeTagged(ModItems.METAMAGIC_ABILITY.get(), "AbilityId", spellId);
        }
        if (SpellRegistry.getSpell(spellId) instanceof FeatureSpell
                || (SpellRegistry.getSpell(spellId) instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd && dd.isFeatureLike())
                || CLASS_ABILITY_IDS.contains(spellId)) {
            return makeTagged(ModItems.CLASS_ABILITY.get(), "AbilityId", spellId);
        }
        return makeTagged(ModItems.SPELL_SCROLL.get(), "SpellId", spellId);
    }

    private static ItemStack makeTagged(net.minecraft.world.item.Item item, String key, String value) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString(key, value);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }
}
