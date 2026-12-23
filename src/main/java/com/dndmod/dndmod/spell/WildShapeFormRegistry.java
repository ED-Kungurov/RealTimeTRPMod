package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.world.entity.EntityType;

import java.util.HashMap;
import java.util.Map;

/**
 * Реестр звериных форм «Дикого облика» (Wild Shape) Друида.
 * Хранит характеристики, ХП формы, КД, пассивные свойства и типы атак.
 */
public class WildShapeFormRegistry {

    public record FormInfo(
            String id,
            String nameRu,
            String nameEn,
            EntityType<?> entityType,
            int requiredLevel,
            int str,
            int dex,
            int con,
            int armorClass,
            int maxHp,
            double speedMultiplier,
            DamageType attackDamageType,
            int attackDiceCount,
            int attackDiceSides,
            boolean isRangedAttack,
            boolean hasWaterBreathing,
            boolean hasFireImmunity,
            boolean hasWallClimbing,
            boolean hasFlight,
            boolean hasDarkvision,
            boolean hasFallImmunity
    ) {
        public String getDisplayName() {
            return net.minecraft.network.chat.Component.translatable("wild_shape_form.dndmod." + id).getString();
        }
    }

    private static final Map<String, FormInfo> FORMS = new HashMap<>();

    static {
        // Уровень 2
        register(new FormInfo("armadillo", "Облик Броненосца", "Armadillo Shape", EntityType.ARMADILLO, 2, 4, 7, 6, 15, 8, 0.6, null, 0, 0, false, false, false, false, false, false, false));
        register(new FormInfo("cat", "Облик Кошки", "Cat Shape", EntityType.CAT, 2, 7, 16, 4, 13, 4, 0.7, DamageType.SLASHING, 1, 4, false, false, false, false, false, false, true));
        register(new FormInfo("goat", "Облик Козы", "Goat Shape", EntityType.GOAT, 2, 8, 7, 6, 10, 13, 0.75, DamageType.BLUDGEONING, 1, 6, false, false, false, false, false, false, false));
        register(new FormInfo("parrot", "Облик Попугая", "Parrot Shape", EntityType.PARROT, 2, 3, 15, 8, 12, 6, 0.5, null, 0, 0, false, false, false, false, true, false, true));

        // Уровень 4
        register(new FormInfo("dolphin", "Облик Дельфина", "Dolphin Shape", EntityType.DOLPHIN, 4, 9, 14, 8, 10, 10, 0.1, DamageType.BLUDGEONING, 1, 4, false, true, false, false, false, false, false));
        register(new FormInfo("spider", "Облик Паука", "Spider Shape", EntityType.SPIDER, 4, 6, 12, 10, 8, 12, 0.75, DamageType.PIERCING, 1, 6, false, false, false, true, false, true, false));
        register(new FormInfo("allay", "Облик Тихони", "Allay Shape", EntityType.ALLAY, 4, 6, 10, 5, 12, 8, 0.5, null, 0, 0, false, false, false, false, true, false, true));
        register(new FormInfo("slime", "Облик Слизня", "Slime Shape", EntityType.SLIME, 4, 14, 3, 16, 6, 16, 0.4, DamageType.ACID, 0, 0, false, false, false, false, false, false, false));

        // Уровень 6
        register(new FormInfo("wolf", "Облик Волка", "Wolf Shape", EntityType.WOLF, 6, 10, 10, 7, 10, 18, 0.8, DamageType.PIERCING, 2, 4, false, false, false, false, false, true, false));
        register(new FormInfo("guardian", "Облик Стража", "Guardian Shape", EntityType.GUARDIAN, 6, 7, 12, 10, 15, 30, 0.1, DamageType.LIGHTNING, 2, 8, true, true, false, false, false, false, false));
        register(new FormInfo("strider", "Облик Страйдера", "Strider Shape", EntityType.STRIDER, 6, 14, 13, 14, 12, 20, 0.75, DamageType.BLUDGEONING, 1, 4, false, false, true, false, false, false, false));
        register(new FormInfo("polar_bear", "Облик Белого Медведя", "Polar Bear Shape", EntityType.POLAR_BEAR, 6, 20, 10, 16, 12, 30, 0.7, DamageType.SLASHING, 2, 6, false, false, false, false, false, false, false));

        // Уровень 8
        register(new FormInfo("hoglin", "Облик Хоглина", "Hoglin Shape", EntityType.HOGLIN, 8, 12, 8, 10, 10, 40, 0.75, DamageType.PIERCING, 1, 10, false, false, false, false, false, false, false));
        register(new FormInfo("creeper", "Облик Крипера", "Creeper Shape", EntityType.CREEPER, 8, 2, 12, 10, 12, 20, 0.65, DamageType.FIRE, 8, 6, false, false, false, false, false, false, false));

        // Уровень 10
        register(new FormInfo("ravager", "Облик Разорителя", "Ravager Shape", EntityType.RAVAGER, 10, 20, 7, 16, 14, 59, 0.7, DamageType.PIERCING, 7, 10, false, false, false, false, false, false, false));
        register(new FormInfo("blaze", "Облик Ифрита", "Blaze Shape", EntityType.BLAZE, 10, 6, 15, 6, 12, 22, 0.5, DamageType.FIRE, 3, 6, true, false, true, false, true, false, false));
        register(new FormInfo("breeze", "Облик Бриза", "Breeze Shape", EntityType.BREEZE, 10, 16, 20, 14, 15, 35, 0.8, null, 0, 0, true, false, false, false, false, false, true));
        register(new FormInfo("sheep", "Облик Овцы", "Sheep Shape", EntityType.SHEEP, 99, 8, 10, 10, 10, 8, 0.5, null, 0, 0, false, false, false, false, false, false, false));
    }

    private static void register(FormInfo info) {
        FORMS.put(info.id(), info);
    }

    public static FormInfo getForm(String id) {
        return FORMS.get(id);
    }

    public static Map<String, FormInfo> getAllForms() {
        return FORMS;
    }

    public static boolean isWildShape(String id) {
        return id != null && (id.startsWith("wild_shape_") || FORMS.containsKey(id));
    }
}
