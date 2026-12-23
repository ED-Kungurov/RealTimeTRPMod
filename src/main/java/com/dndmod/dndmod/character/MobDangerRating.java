package com.dndmod.dndmod.character;

import net.minecraft.world.entity.EntityType;

import java.util.HashMap;
import java.util.Map;

/**
 * Уровни опасности (Challenge Rating) мобов и расчёт XP.
 */
public class MobDangerRating {

    /** Награда XP по уровню опасности */
    private static final int[] XP_BY_CR = {
            0, // CR 0 (не используется)
            25, // CR 1
            50, // CR 2
            100, // CR 3
            175, // CR 4
            275, // CR 5
            700, // CR 6 (raised from 400)
            2900, // CR 7
            5000, // CR 8
            7200, // CR 9
            10000 // CR 10 (Arch-Evoker)
    };

    /** Карта: тип моба → уровень опасности (CR) */
    private static final Map<EntityType<?>, Integer> DANGER_MAP = new HashMap<>();

    static {
        DANGER_MAP.put(EntityType.ZOMBIE, 2);
        DANGER_MAP.put(EntityType.SKELETON, 3);
        DANGER_MAP.put(EntityType.CREEPER, 4);
        DANGER_MAP.put(EntityType.SPIDER, 2);
        DANGER_MAP.put(EntityType.CAVE_SPIDER, 3);
        DANGER_MAP.put(EntityType.PHANTOM, 2);

        DANGER_MAP.put(EntityType.ENDERMAN, 5);
        DANGER_MAP.put(EntityType.PIGLIN, 4);
        DANGER_MAP.put(EntityType.WOLF, 2);
        DANGER_MAP.put(EntityType.PIGLIN_BRUTE, 6);
        DANGER_MAP.put(EntityType.WITHER_SKELETON, 4);

        DANGER_MAP.put(EntityType.BLAZE, 4);
        DANGER_MAP.put(EntityType.BOGGED, 3);
        DANGER_MAP.put(EntityType.BREEZE, 2);
        DANGER_MAP.put(EntityType.GHAST, 4);
        DANGER_MAP.put(EntityType.GUARDIAN, 4);
        DANGER_MAP.put(EntityType.ELDER_GUARDIAN, 8);
        DANGER_MAP.put(EntityType.IRON_GOLEM, 7);
        DANGER_MAP.put(EntityType.RAVAGER, 7);
        DANGER_MAP.put(EntityType.PILLAGER, 4);
        DANGER_MAP.put(EntityType.VINDICATOR, 6);
        DANGER_MAP.put(EntityType.EVOKER, 7);
        DANGER_MAP.put(EntityType.VEX, 3);
        DANGER_MAP.put(EntityType.WITCH, 5);
        DANGER_MAP.put(EntityType.STRAY, 3);
        DANGER_MAP.put(EntityType.HOGLIN, 3);
        DANGER_MAP.put(EntityType.SHULKER, 5);
        DANGER_MAP.put(EntityType.HUSK, 3);
        DANGER_MAP.put(EntityType.BEE, 2);
        DANGER_MAP.put(EntityType.POLAR_BEAR, 4);
        DANGER_MAP.put(EntityType.PANDA, 3);
        DANGER_MAP.put(EntityType.ZOMBIFIED_PIGLIN, 3);
        DANGER_MAP.put(EntityType.DROWNED, 3);
        DANGER_MAP.put(EntityType.DOLPHIN, 2);
        DANGER_MAP.put(EntityType.FOX, 2);
        DANGER_MAP.put(EntityType.PUFFERFISH, 1);
        DANGER_MAP.put(EntityType.GOAT, 1);
        DANGER_MAP.put(EntityType.LLAMA, 1);
        DANGER_MAP.put(EntityType.TRADER_LLAMA, 1);
        DANGER_MAP.put(EntityType.ZOGLIN, 5);
        DANGER_MAP.put(EntityType.SILVERFISH, 2);
        DANGER_MAP.put(EntityType.ENDERMITE, 2);
        DANGER_MAP.put(EntityType.SLIME, 1);
        DANGER_MAP.put(EntityType.MAGMA_CUBE, 2);
        DANGER_MAP.put(EntityType.WITHER, 9);
        DANGER_MAP.put(EntityType.ENDER_DRAGON, 10);
        DANGER_MAP.put(EntityType.END_CRYSTAL, 2);
    }

    /**
     * CR моба с учетом размера (для Слизней и Магма-кубов).
     */
    public static int getCR(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof net.minecraft.world.entity.monster.MagmaCube magmaCube) {
            int size = magmaCube.getSize();
            if (size >= 4)
                return 4;
            if (size >= 2)
                return 3;
            return 2; // small
        }
        if (entity instanceof net.minecraft.world.entity.monster.Slime slime) {
            int size = slime.getSize();
            if (size >= 4)
                return 3;
            return 1; // medium and small
        }
        return getCR(entity.getType());
    }

    /**
     * Расчёт итоговой награды XP за убийство моба с учетом размера.
     */
    public static int calculateXpReward(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof net.minecraft.world.entity.monster.Slime slime) {
            if (slime.getSize() > 1) {
                return 0;
            }
        }
        int cr = getCR(entity);
        return getBaseXpReward(cr);
    }

    /**
     * CR моба. Возвращает 0, если моб не зарегистрирован.
     */
    public static int getCR(EntityType<?> type) {
        return DANGER_MAP.getOrDefault(type, 0);
    }

    /**
     * Базовая награда XP за данный CR.
     */
    public static int getBaseXpReward(int cr) {
        if (cr <= 0 || cr >= XP_BY_CR.length)
            return 0;
        return XP_BY_CR[cr];
    }

    /**
     * Расчёт итоговой награды XP за убийство моба.
     */
    public static int calculateXpReward(EntityType<?> mobType) {
        int cr = getCR(mobType);
        return getBaseXpReward(cr);
    }

    /**
     * Зарегистрирован ли моб в системе опасности.
     */
    public static boolean hasCR(EntityType<?> type) {
        return DANGER_MAP.containsKey(type);
    }
}
