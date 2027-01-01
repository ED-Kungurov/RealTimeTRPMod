package com.dndmod.dndmod.item;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.Maneuver;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DnDMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DND_TAB = CREATIVE_MODE_TABS.register("dnd_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("creativeTab.dndmod"))
                    .icon(() -> new ItemStack(ModItems.SPELLBOOK.get()))
                    .displayItems((parameters, output) -> {
                        // 1. Static items
                        output.accept(ModItems.DIAMOND_NUGGET.get());
                        output.accept(ModItems.EMERALD_NUGGET.get());
                        output.accept(ModItems.COIN_PURSE.get());
                        output.accept(ModItems.BRILLIANT_DUST.get());
                        output.accept(ModItems.BEAR_TOOTH.get());
                        output.accept(ModItems.WOLF_WOOL.get());
                        output.accept(ModItems.MAGIC_WAND.get());
                        output.accept(ModItems.PILLAGER_MAGIC_WAND.get());
                        output.accept(ModItems.VILLAGER_MAGIC_WAND.get());
                        output.accept(ModItems.SPELLBOOK.get());
                        output.accept(ModItems.WOLF_WOOL_NECKPLACE.get());
                        output.accept(ModItems.BEAR_TOOTH_NECKPLACE.get());
                        output.accept(ModItems.MEMBRANE_NECKLESS.get());
                        output.accept(ModItems.LUTE.get());
                        output.accept(ModItems.LYRE.get());
                        output.accept(ModItems.FLUTE.get());
                        output.accept(ModItems.IRON_SHORT_SWORD.get());
                        output.accept(ModItems.GOLDEN_SHORT_SWORD.get());
                        output.accept(ModItems.DIAMOND_SHORT_SWORD.get());
                        output.accept(ModItems.NETHERITE_SHORT_SWORD.get());
                        output.accept(ModItems.IRON_DAGGER.get());
                        output.accept(ModItems.GOLDEN_DAGGER.get());
                        output.accept(ModItems.DIAMOND_DAGGER.get());
                        output.accept(ModItems.NETHERITE_DAGGER.get());
                        output.accept(ModItems.IRON_TWO_HANDED_SWORD.get());
                        output.accept(ModItems.GOLDEN_TWO_HANDED_SWORD.get());
                        output.accept(ModItems.DIAMOND_TWO_HANDED_SWORD.get());
                        output.accept(ModItems.NETHERITE_TWO_HANDED_SWORD.get());
                        output.accept(ModItems.IRON_SICKLE.get());
                        output.accept(ModItems.GOLDEN_SICKLE.get());
                        output.accept(ModItems.DIAMOND_SICKLE.get());
                        output.accept(ModItems.NETHERITE_SICKLE.get());
                        output.accept(ModItems.IRON_RAPIER.get());
                        output.accept(ModItems.GOLDEN_RAPIER.get());
                        output.accept(ModItems.DIAMOND_RAPIER.get());
                        output.accept(ModItems.NETHERITE_RAPIER.get());
                        output.accept(ModItems.IRON_SCIMITAR.get());
                        output.accept(ModItems.GOLDEN_SCIMITAR.get());
                        output.accept(ModItems.DIAMOND_SCIMITAR.get());
                        output.accept(ModItems.NETHERITE_SCIMITAR.get());
                        output.accept(ModItems.CLUB.get());
                        output.accept(ModItems.LIGHT_HAMMER.get());
                        output.accept(ModItems.QUARTERSTAFF.get());

                        // 2. Collectible Spell Scrolls (tiers 0..5, sorted by level then id) — идут ДО действий
                        java.util.List<Spell> collectibleSpells = new java.util.ArrayList<>();
                        for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
                            if (!WrittenSpellScrollItem.isFeatureSpell(spell) && spell.getLevel() >= 0 && spell.getLevel() <= 5) {
                                collectibleSpells.add(spell);
                            }
                        }
                        collectibleSpells.sort(java.util.Comparator.comparingInt(Spell::getLevel).thenComparing(Spell::getId));
                        for (Spell spell : collectibleSpells) {
                            ItemStack scroll = WrittenSpellScrollItem.createForSpell(spell);
                            if (!scroll.isEmpty()) {
                                // Свитки в креативном табе помечаются опознанными, чтобы отображалось название заклинания
                                // и работал поиск (в сундуках выживания они по-прежнему требуют проверки Магии).
                                ItemIdentificationManager.markBoughtItemKnown(scroll);
                                output.accept(scroll);
                            }
                        }

                        // 3. Все действия (заклинания, умения классов/рас, боевые приёмы, метамагия),
                        // отсортированные по цветовым группам иконок после свитков.
                        record CreativeActionEntry(int colorBand, int subOrder, String id, ItemStack stack) { }
                        java.util.List<CreativeActionEntry> actions = new java.util.ArrayList<>();

                        for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
                            String id = spell.getId();
                            // Кнопки создания Камня преобразования — внутренние классовые триггеры, не должны лежать в креативе
                            // (сам предмет Камня создаётся способностью с уникальным NBT-эффектом).
                            if (id.startsWith("transmuters_stone_")) {
                                continue;
                            }
                            ItemStack stack = SpellScrollHelper.createSpellItemStack(id);
                            if (!stack.isEmpty()) {
                                boolean isRegularSpell = !WrittenSpellScrollItem.isFeatureSpell(spell);
                                int band = resolveActionColorBand(id, isRegularSpell, false, false);
                                int sub = resolveActionSubOrder(id, isRegularSpell, spell.getLevel());
                                actions.add(new CreativeActionEntry(band, sub, id, stack));
                            }
                        }

                        for (Maneuver maneuver : ManeuverRegistry.getRegisteredManeuvers().values()) {
                            String id = maneuver.getId();
                            ItemStack stack = SpellScrollHelper.createSpellItemStack(id);
                            if (!stack.isEmpty()) {
                                actions.add(new CreativeActionEntry(
                                        resolveActionColorBand(id, false, true, false), 0, id, stack));
                            }
                        }

                        for (com.dndmod.dndmod.spell.MetamagicRegistry.MetamagicInfo metamagic : com.dndmod.dndmod.spell.MetamagicRegistry.getAll()) {
                            String id = metamagic.id();
                            ItemStack stack = SpellScrollHelper.createSpellItemStack(id);
                            if (!stack.isEmpty()) {
                                actions.add(new CreativeActionEntry(
                                        resolveActionColorBand(id, false, false, true), 1, id, stack));
                            }
                        }

                        actions.sort(java.util.Comparator
                                .comparingInt(CreativeActionEntry::colorBand)
                                .thenComparingInt(CreativeActionEntry::subOrder)
                                .thenComparing(CreativeActionEntry::id));
                        for (CreativeActionEntry entry : actions) {
                            output.accept(entry.stack());
                        }
                    })
                    .build()
    );

    /**
     * Цветовые группы иконок для сортировки действий в креативном табе (common-безопасно, без .client. импортов):
     * 0 красный, 1 оранжевый (приёмы), 2 золотой (канал/клятвы), 3 зелёный (друид/формы),
     * 4 голубой (бард), 5 синий (волшебник), 6 фиолетовый (заклинания), 7 пурпурный (чародей/метамагия),
     * 8 розовый (наложение рук), 9 серебристо-стальной (прочие боевые/общие действия).
     */
    private static int resolveActionColorBand(String id, boolean isRegularSpell, boolean isManeuver, boolean isMetamagic) {
        if (isManeuver) {
            return 1;
        }
        if (isMetamagic) {
            return 7;
        }
        if (isRegularSpell) {
            return 6;
        }
        return switch (id) {
            case "rage", "reckless_attack", "frenzy", "frenzy_attack" -> 0;
            case "abjure_enemy", "charm_animals_and_plants", "cloak_of_shadows", "guided_strike",
                 "invoke_duplicity", "natures_wrath", "preserve_life", "radiance_of_the_dawn",
                 "sacred_weapon", "turn_the_faithless", "turn_the_unholy", "turn_undead",
                 "vow_of_enmity", "war_gods_blessing" -> 2;
            case "druid_recovery", "revert_form" -> 3;
            case "bardic_inspiration", "combat_inspiration", "combat_inspiration_ac",
                 "cutting_words", "song_of_rest" -> 4;
            case "arcane_recovery" -> 5;
            case "divine_smite", "spirit_walker", "transmuters_stone" -> 6;
            case "elemental_affinity", "slot_to_sorcery_points", "sorcery_points_to_slot" -> 7;
            case "lay_on_hands" -> 8;
            default -> id.startsWith("wild_shape_") ? 3 : 9;
        };
    }

    private static int resolveActionSubOrder(String id, boolean isRegularSpell, int spellLevel) {
        if (isRegularSpell) {
            return spellLevel;
        }
        if ("druid_recovery".equals(id)) {
            return 0;
        }
        if ("revert_form".equals(id)) {
            return 1;
        }
        if (id.startsWith("wild_shape_")) {
            com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo form =
                    com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(id.substring("wild_shape_".length()));
            return 10 + (form != null ? form.requiredLevel() : 99);
        }
        return "divine_smite".equals(id) || "spirit_walker".equals(id) || "transmuters_stone".equals(id) ? 10 : 0;
    }

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
