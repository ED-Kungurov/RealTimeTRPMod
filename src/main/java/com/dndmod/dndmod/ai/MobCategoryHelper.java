package com.dndmod.dndmod.ai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.MobCategory;

/**
 * Вспомогательный класс: определяет агрессивных и нейтральных мобов.
 *
 * Затрагиваемые:
 *   MobCategory.MONSTER              — все агрессивные (зомби, скелеты, криперы...)
 *   NeutralMob (interface)           — волки, пчёлы, пигмены, железные големы,
 *                                      аксолотли, эндермены, панды и т.д.
 *
 * НЕ затрагиваются:
 *   CREATURE (коровы, овцы, кролики...)
 *   AMBIENT  (летучие мыши)
 *   WATER_CREATURE / WATER_AMBIENT
 *   UNDERGROUND_WATER_CREATURE
 *   MISC (стойки для брони и т.п.)
 */
public class MobCategoryHelper {

    private MobCategoryHelper() {}

    /** True если моб агрессивный или нейтральный — для него применяется система стелса. */
    public static boolean isHostileOrNeutral(Mob mob) {
        if (mob instanceof NeutralMob) return true;
        return mob.getType().getCategory() == MobCategory.MONSTER;
    }
}
