package com.dndmod.dndmod.weapon;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import java.util.HashMap;
import java.util.Map;

public class WeaponStatsRegistry {
    private static final Map<Item, WeaponProperties> REGISTRY = new HashMap<>();

    static {
        // --- ДЕРЕВЯННОЕ ОРУЖИЕ (минус 4) ---
        register(Items.WOODEN_SWORD, "d10-4", "d8-4", 2.0, WeaponTrait.VERSATILE);
        register(Items.WOODEN_AXE, "d10-4", "d8-4", 1.5, WeaponTrait.VERSATILE);

        // --- КАМЕННОЕ ОРУЖИЕ (минус 2) ---
        register(Items.STONE_SWORD, "d10-2", "d8-2", 2.0, WeaponTrait.VERSATILE);
        register(Items.STONE_AXE, "d10-2", "d8-2", 1.5, WeaponTrait.VERSATILE);

        // --- ЗОЛОТОЕ ОРУЖИЕ (минус 2, действует как посеребрённое) ---
        register(Items.GOLDEN_SWORD, "d10-2", "d8-2", 2.0, WeaponTrait.VERSATILE, WeaponTrait.SILVERED);
        register(Items.GOLDEN_AXE, "d10-2", "d8-2", 1.5, WeaponTrait.VERSATILE, WeaponTrait.SILVERED);

        // --- ЖЕЛЕЗНОЕ ОРУЖИЕ (плюс 0) ---
        register(Items.IRON_SWORD, "d10", "d8", 2.0, WeaponTrait.VERSATILE);
        register(Items.IRON_AXE, "d10", "d8", 1.5, WeaponTrait.VERSATILE);

        // --- АЛМАЗНОЕ ОРУЖИЕ (плюс 2) ---
        register(Items.DIAMOND_SWORD, "d10+2", "d8+2", 2.0, WeaponTrait.VERSATILE);
        register(Items.DIAMOND_AXE, "d10+2", "d8+2", 1.5, WeaponTrait.VERSATILE);

        // --- НЕЗЕРИТОВОЕ ОРУЖИЕ (доп кубик по сравнению с алмазными, оригинальные теги) ---
        register(Items.NETHERITE_SWORD, "2d8+2", null, 2.0, WeaponTrait.TWO_HANDED, WeaponTrait.HEAVY);
        register(Items.NETHERITE_AXE, "2d8+2", null, 1.5, WeaponTrait.TWO_HANDED, WeaponTrait.HEAVY);

        // Короткий железный меч: Урон d6, Light, Finesse
        register(com.dndmod.dndmod.item.ModItems.IRON_SHORT_SWORD.get(), "d6", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);

        // Кинжалы: Урон d4, Light, Finesse
        register(com.dndmod.dndmod.item.ModItems.IRON_DAGGER.get(), "d4", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);
        register(com.dndmod.dndmod.item.ModItems.GOLDEN_DAGGER.get(), "d4-2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE, WeaponTrait.SILVERED);
        register(com.dndmod.dndmod.item.ModItems.DIAMOND_DAGGER.get(), "d4+2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);
        register(com.dndmod.dndmod.item.ModItems.NETHERITE_DAGGER.get(), "2d4+2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);

        // Короткие мечи: Урон d6, Light, Finesse
        register(com.dndmod.dndmod.item.ModItems.GOLDEN_SHORT_SWORD.get(), "d6-2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE, WeaponTrait.SILVERED);
        register(com.dndmod.dndmod.item.ModItems.DIAMOND_SHORT_SWORD.get(), "d6+2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);
        register(com.dndmod.dndmod.item.ModItems.NETHERITE_SHORT_SWORD.get(), "2d6+2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);

        // Двуручный железный меч: Урон 2d6, Two-Handed, Heavy
        register(com.dndmod.dndmod.item.ModItems.IRON_TWO_HANDED_SWORD.get(), "2d6", null, 2.0, WeaponTrait.TWO_HANDED, WeaponTrait.HEAVY);
        register(com.dndmod.dndmod.item.ModItems.GOLDEN_TWO_HANDED_SWORD.get(), "2d6-2", null, 2.0, WeaponTrait.TWO_HANDED, WeaponTrait.HEAVY, WeaponTrait.SILVERED);
        register(com.dndmod.dndmod.item.ModItems.DIAMOND_TWO_HANDED_SWORD.get(), "2d6+2", null, 2.0, WeaponTrait.TWO_HANDED, WeaponTrait.HEAVY);
        register(com.dndmod.dndmod.item.ModItems.NETHERITE_TWO_HANDED_SWORD.get(), "3d6+2", null, 2.0, WeaponTrait.TWO_HANDED, WeaponTrait.HEAVY);

        // Серпы: Урон d4, Light
        register(com.dndmod.dndmod.item.ModItems.IRON_SICKLE.get(), "d4", null, 2.0, WeaponTrait.LIGHT);
        register(com.dndmod.dndmod.item.ModItems.GOLDEN_SICKLE.get(), "d4-2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.SILVERED);
        register(com.dndmod.dndmod.item.ModItems.DIAMOND_SICKLE.get(), "d4+2", null, 2.0, WeaponTrait.LIGHT);
        register(com.dndmod.dndmod.item.ModItems.NETHERITE_SICKLE.get(), "2d4+2", null, 2.0, WeaponTrait.LIGHT);

        // Рапиры: Урон d8, Finesse
        register(com.dndmod.dndmod.item.ModItems.IRON_RAPIER.get(), "d8", null, 2.0, WeaponTrait.FINESSE);
        register(com.dndmod.dndmod.item.ModItems.GOLDEN_RAPIER.get(), "d8-2", null, 2.0, WeaponTrait.FINESSE, WeaponTrait.SILVERED);
        register(com.dndmod.dndmod.item.ModItems.DIAMOND_RAPIER.get(), "d8+2", null, 2.0, WeaponTrait.FINESSE);
        register(com.dndmod.dndmod.item.ModItems.NETHERITE_RAPIER.get(), "2d8+2", null, 2.0, WeaponTrait.FINESSE);

        // Скимитары: Урон d6, Light, Finesse
        register(com.dndmod.dndmod.item.ModItems.IRON_SCIMITAR.get(), "d6", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);
        register(com.dndmod.dndmod.item.ModItems.GOLDEN_SCIMITAR.get(), "d6-2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE, WeaponTrait.SILVERED);
        register(com.dndmod.dndmod.item.ModItems.DIAMOND_SCIMITAR.get(), "d6+2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);
        register(com.dndmod.dndmod.item.ModItems.NETHERITE_SCIMITAR.get(), "2d6+2", null, 2.0, WeaponTrait.LIGHT, WeaponTrait.FINESSE);

        // Дубинка: Урон d4, Light
        register(com.dndmod.dndmod.item.ModItems.CLUB.get(), "d4", null, 2.0, WeaponTrait.LIGHT);

        // Легкий молот: Урон d4, Light
        register(com.dndmod.dndmod.item.ModItems.LIGHT_HAMMER.get(), "d4", null, 2.0, WeaponTrait.LIGHT);

        // Боевой посох: Урон d6, Versatile (Alt: d8)
        register(com.dndmod.dndmod.item.ModItems.QUARTERSTAFF.get(), "d6", "d8", 2.0, WeaponTrait.VERSATILE);

        // Трезубец: Versatile, Thrown (Primary: 3d6 + 2, Alt: 2d6 + 4)
        register(Items.TRIDENT, "3d6+2", "2d6+4", 2.0, WeaponTrait.VERSATILE, WeaponTrait.THROWN);
        // Булава: Урон 2d10, Two-Handed, Heavy
        register(Items.MACE, "2d10", null, 1.5, WeaponTrait.TWO_HANDED, WeaponTrait.HEAVY);
        // Лук: Урон d6, Two-Handed, Finesse
        register(Items.BOW, "d6", null, 2.0, WeaponTrait.TWO_HANDED, WeaponTrait.FINESSE);
        // Арбалет: Урон d8, Two-Handed, Finesse, Loading (без ограничения Extra Attack)
        register(Items.CROSSBOW, "d8", null, 2.0, WeaponTrait.TWO_HANDED, WeaponTrait.FINESSE, WeaponTrait.LOADING);
    }

    private static void register(Item item, String primary, String alt, double cooldownSlowdown, WeaponTrait... traits) {
        REGISTRY.put(item, new WeaponProperties(
                DamageFormula.parse(primary),
                alt != null ? DamageFormula.parse(alt) : null,
                cooldownSlowdown,
                traits
        ));
    }

    private static void register(Item item, String primary, String alt, WeaponTrait... traits) {
        register(item, primary, alt, 2.0, traits);
    }

    public static WeaponProperties getStats(Item item) {
        return REGISTRY.get(item);
    }

    public static boolean isWeapon(Item item) {
        return REGISTRY.containsKey(item);
    }
}
