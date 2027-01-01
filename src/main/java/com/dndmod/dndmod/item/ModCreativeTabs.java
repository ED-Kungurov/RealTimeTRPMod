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

                        // 2. Dynamic Spells/Features (scrolls/class abilities)
                        for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
                            // Кнопки создания Камня преобразования — внутренние классовые триггеры, не должны лежать в креативе
                            // (сам предмет Камня создаётся способностью с уникальным NBT-эффектом).
                            if (spell.getId().startsWith("transmuters_stone_")) {
                                continue;
                            }
                            ItemStack stack = SpellScrollHelper.createSpellItemStack(spell.getId());
                            if (!stack.isEmpty()) {
                                output.accept(stack);
                            }
                        }

                        // 3. Dynamic Maneuvers
                        for (Maneuver maneuver : ManeuverRegistry.getRegisteredManeuvers().values()) {
                            ItemStack stack = SpellScrollHelper.createSpellItemStack(maneuver.getId());
                            if (!stack.isEmpty()) {
                                output.accept(stack);
                            }
                        }

                        // 4. Dynamic Metamagics
                        for (com.dndmod.dndmod.spell.MetamagicRegistry.MetamagicInfo metamagic : com.dndmod.dndmod.spell.MetamagicRegistry.getAll()) {
                            ItemStack stack = SpellScrollHelper.createSpellItemStack(metamagic.id());
                            if (!stack.isEmpty()) {
                                output.accept(stack);
                            }
                        }

                        // 5. Collectible Spell Scrolls (tiers 0..5, sorted by level then id)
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
                    })
                    .build()
    );

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
