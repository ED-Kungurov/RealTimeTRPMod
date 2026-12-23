package com.dndmod.dndmod.item;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, DnDMod.MOD_ID);

    public static final DeferredHolder<Item, UnifiedArmorItem> LEATHER_ARMOR = ITEMS.register("leather_armor",
            () -> new UnifiedArmorItem(ArmorMaterials.LEATHER, new Item.Properties().durability(80)));

    public static final DeferredHolder<Item, UnifiedArmorItem> CHAINMAIL_ARMOR = ITEMS.register("chainmail_armor",
            () -> new UnifiedArmorItem(ArmorMaterials.CHAIN, new Item.Properties().durability(240)));

    public static final DeferredHolder<Item, UnifiedArmorItem> IRON_ARMOR = ITEMS.register("iron_armor",
            () -> new UnifiedArmorItem(ArmorMaterials.IRON, new Item.Properties().durability(240)));

    public static final DeferredHolder<Item, UnifiedArmorItem> GOLDEN_ARMOR = ITEMS.register("golden_armor",
            () -> new UnifiedArmorItem(ArmorMaterials.GOLD, new Item.Properties().durability(112)));

    public static final DeferredHolder<Item, UnifiedArmorItem> DIAMOND_ARMOR = ITEMS.register("diamond_armor",
            () -> new UnifiedArmorItem(ArmorMaterials.DIAMOND, new Item.Properties().durability(528)));

    public static final DeferredHolder<Item, UnifiedArmorItem> NETHERITE_ARMOR = ITEMS.register("netherite_armor",
            () -> new UnifiedArmorItem(ArmorMaterials.NETHERITE, new Item.Properties().durability(592).fireResistant()));

    public static final DeferredHolder<Item, SpellScrollItem> SPELL_SCROLL = ITEMS.register("spell_scroll",
            () -> new SpellScrollItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> FIREBALL_SCROLL = ITEMS.register("fireball_scroll",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> FIREBOLT_SCROLL = ITEMS.register("firebolt_scroll",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> MAGIC_MISSILE_SCROLL = ITEMS.register("magic_missile_scroll",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> MISTY_STEP_SCROLL = ITEMS.register("misty_step_scroll",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> SCORCHING_RAY_SCROLL = ITEMS.register("scorching_ray_scroll",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> MAGIC_WAND = ITEMS.register("magic_wand",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> PILLAGER_MAGIC_WAND = ITEMS.register("pillager_magic_wand",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> VILLAGER_MAGIC_WAND = ITEMS.register("villager_magic_wand",
            () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> IRON_SHORT_SWORD = ITEMS.register("iron_short_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.IRON, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.IRON, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> IRON_TWO_HANDED_SWORD = ITEMS.register("iron_two_handed_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.IRON, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.IRON, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> IRON_DAGGER = ITEMS.register("iron_dagger",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.IRON, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.IRON, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> GOLDEN_DAGGER = ITEMS.register("golden_dagger",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.GOLD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.GOLD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> DIAMOND_DAGGER = ITEMS.register("diamond_dagger",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> NETHERITE_DAGGER = ITEMS.register("netherite_dagger",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE, new Item.Properties().fireResistant()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.NETHERITE, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> GOLDEN_SHORT_SWORD = ITEMS.register("golden_short_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.GOLD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.GOLD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> DIAMOND_SHORT_SWORD = ITEMS.register("diamond_short_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> NETHERITE_SHORT_SWORD = ITEMS.register("netherite_short_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE, new Item.Properties().fireResistant()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.NETHERITE, 3, -2.4F)))
    );
 
    public static final DeferredHolder<Item, Item> GOLDEN_TWO_HANDED_SWORD = ITEMS.register("golden_two_handed_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.GOLD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.GOLD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> DIAMOND_TWO_HANDED_SWORD = ITEMS.register("diamond_two_handed_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> NETHERITE_TWO_HANDED_SWORD = ITEMS.register("netherite_two_handed_sword",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE, new Item.Properties().fireResistant()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.NETHERITE, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> IRON_SICKLE = ITEMS.register("iron_sickle",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.IRON, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.IRON, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> GOLDEN_SICKLE = ITEMS.register("golden_sickle",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.GOLD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.GOLD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> DIAMOND_SICKLE = ITEMS.register("diamond_sickle",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> NETHERITE_SICKLE = ITEMS.register("netherite_sickle",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE, new Item.Properties().fireResistant()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.NETHERITE, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> IRON_RAPIER = ITEMS.register("iron_rapier",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.IRON, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.IRON, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> GOLDEN_RAPIER = ITEMS.register("golden_rapier",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.GOLD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.GOLD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> DIAMOND_RAPIER = ITEMS.register("diamond_rapier",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> NETHERITE_RAPIER = ITEMS.register("netherite_rapier",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE, new Item.Properties().fireResistant()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.NETHERITE, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> IRON_SCIMITAR = ITEMS.register("iron_scimitar",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.IRON, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.IRON, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> GOLDEN_SCIMITAR = ITEMS.register("golden_scimitar",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.GOLD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.GOLD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> DIAMOND_SCIMITAR = ITEMS.register("diamond_scimitar",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> NETHERITE_SCIMITAR = ITEMS.register("netherite_scimitar",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE, new Item.Properties().fireResistant()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.NETHERITE, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> CLUB = ITEMS.register("club",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.WOOD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.WOOD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> LIGHT_HAMMER = ITEMS.register("light_hammer",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.STONE, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.STONE, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> QUARTERSTAFF = ITEMS.register("quarterstaff",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.WOOD, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.WOOD, 3, -2.4F)))
    );

    public static final DeferredHolder<Item, Item> DIAMOND_NUGGET = ITEMS.register("diamond_nugget",
            () -> new Item(new Item.Properties())
    );

    public static final DeferredHolder<Item, Item> EMERALD_NUGGET = ITEMS.register("emerald_nugget",
            () -> new Item(new Item.Properties().stacksTo(99))
    );

    public static final DeferredHolder<Item, Item> BRILLIANT_DUST = ITEMS.register("brilliant_dust",
            () -> new Item(new Item.Properties())
    );

    public static final DeferredHolder<Item, SpellbookItem> SPELLBOOK = ITEMS.register("spellbook",
            () -> new SpellbookItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, net.minecraft.world.item.BlockItem> ICE_BARRIER = ITEMS.register("ice_barrier",
            () -> new net.minecraft.world.item.BlockItem(com.dndmod.dndmod.block.ModBlocks.ICE_BARRIER.get(), new Item.Properties())
    );

    public static final DeferredHolder<Item, BattleManeuverItem> BATTLE_MANEUVER = ITEMS.register("battle_maneuver",
            () -> new BattleManeuverItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, ClassAbilityItem> CLASS_ABILITY = ITEMS.register("class_ability",
            () -> new ClassAbilityItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, MetamagicAbilityItem> METAMAGIC_ABILITY = ITEMS.register("metamagic_ability",
            () -> new MetamagicAbilityItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> BEAR_TOOTH = ITEMS.register("bear_tooth",
            () -> new Item(new Item.Properties())
    );

    public static final DeferredHolder<Item, Item> WOLF_WOOL = ITEMS.register("wolf_wool",
            () -> new Item(new Item.Properties())
    );

    public static final DeferredHolder<Item, Item> WOLF_WOOL_NECKPLACE = ITEMS.register("wolf_wool_neckplace",
            () -> new NecklaceItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> BEAR_TOOTH_NECKPLACE = ITEMS.register("bear_tooth_neckplace",
            () -> new NecklaceItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, Item> MEMBRANE_NECKLESS = ITEMS.register("membrane_neckless",
            () -> new NecklaceItem(new Item.Properties().stacksTo(1))
    );

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
