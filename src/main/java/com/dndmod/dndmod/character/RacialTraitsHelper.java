package com.dndmod.dndmod.character;

import com.dndmod.dndmod.capability.CharacterCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/**
 * Единый источник правды (Single Source of Truth) для расовых и подрасовых способностей:
 * Храбрый (полурослик), Наследие фей (эльф/полуэльф), Естественная скрытность (легконогий полурослик),
 * Маскировка в дикой местности (лесной эльф), Чувствительность к солнцу (дроу),
 * а также врождённой магии Тифлинга и Дроу.
 */
public final class RacialTraitsHelper {

    public static final String KEY_INFERNAL_REBUKE_USED = "InfernalRebukeUsed";
    public static final String KEY_INFERNAL_DARKNESS_USED = "InfernalDarknessUsed";
    public static final String KEY_DROW_FAERIE_FIRE_USED = "DrowFaerieFireUsed";
    public static final String KEY_DROW_DARKNESS_USED = "DrowDarknessUsed";

    private static final String[] ALL_INNATE_USED_KEYS = {
            KEY_INFERNAL_REBUKE_USED,
            KEY_INFERNAL_DARKNESS_USED,
            KEY_DROW_FAERIE_FIRE_USED,
            KEY_DROW_DARKNESS_USED
    };

    private RacialTraitsHelper() {}

    public static boolean hasBrave(@Nullable Player player) {
        if (player == null) return false;
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.getCharacterRace() == CharacterRace.HALFLING;
    }

    public static boolean hasFeyAncestry(@Nullable Player player) {
        if (player == null) return false;
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) return false;
        CharacterRace race = data.getCharacterRace();
        return race == CharacterRace.ELF || race == CharacterRace.HALF_ELF;
    }

    public static boolean hasSunlightSensitivity(@Nullable Player player) {
        if (player == null) return false;
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.getCharacterSubrace() == CharacterSubrace.DROW;
    }

    public static boolean hasNaturalStealth(@Nullable Player player) {
        if (player == null) return false;
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.getCharacterSubrace() == CharacterSubrace.LIGHTFOOT_HALFLING;
    }

    public static boolean hasMaskOfTheWild(@Nullable Player player) {
        if (player == null) return false;
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.getCharacterSubrace() == CharacterSubrace.WOOD_ELF;
    }

    /**
     * Проверяет, находится ли сущность под прямым дневным солнечным светом.
     */
    public static boolean isInDirectSunlight(@Nullable LivingEntity entity) {
        if (entity == null || entity.level() == null) return false;
        if (!entity.level().dimensionType().hasSkyLight()) return false;
        if (!entity.level().isDay()) return false;
        if (entity.level().isRaining() || entity.level().isThundering()) return false;
        BlockPos eyePos = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
        return entity.level().canSeeSky(eyePos);
    }

    /**
     * Проверяет, действует ли на дроу Чувствительность к солнцу (он сам или цель под прямым солнцем).
     */
    public static boolean isDrowAffectedBySunlight(@Nullable Player drow, @Nullable LivingEntity target) {
        if (!hasSunlightSensitivity(drow)) return false;
        return isInDirectSunlight(drow) || (target != null && isInDirectSunlight(target));
    }

    /**
     * Возвращает true, если заклинание открывается персонажу через врождённую расовую магию
     * (Дьявольское наследие Тифлинга или Магия дроу).
     */
    public static boolean isRacialInnateSpell(@Nullable CharacterSubrace subrace, int level, @Nullable String spellId) {
        if (subrace == null || spellId == null || spellId.isEmpty() || level <= 0) {
            return false;
        }
        if (subrace == CharacterSubrace.TIEFLING_DEFAULT) {
            return (level >= 3 && "hellish_rebuke".equals(spellId))
                    || (level >= 5 && "darkness".equals(spellId));
        }
        if (subrace == CharacterSubrace.DROW) {
            return (level >= 1 && "dancing_lights".equals(spellId))
                    || (level >= 3 && "faerie_fire".equals(spellId))
                    || (level >= 5 && "darkness".equals(spellId));
        }
        return false;
    }

    public static boolean isRacialInnateLimitedPerLongRest(@Nullable CharacterSubrace subrace, @Nullable String spellId) {
        return !getRacialInnateUsedKey(subrace, spellId).isEmpty();
    }

    /**
     * Уровень ячейки, на котором накладывается бесплатное расовое заклинание.
     */
    public static int getRacialInnateCastLevel(@Nullable CharacterSubrace subrace, @Nullable String spellId) {
        if (subrace == CharacterSubrace.TIEFLING_DEFAULT) {
            if ("hellish_rebuke".equals(spellId)) return 2;
            if ("darkness".equals(spellId)) return 2;
        }
        if (subrace == CharacterSubrace.DROW) {
            if ("dancing_lights".equals(spellId)) return 0;
            if ("faerie_fire".equals(spellId)) return 1;
            if ("darkness".equals(spellId)) return 2;
        }
        return 0;
    }

    /**
     * NBT-ключ отметки «уже применено до долгого отдыха» для расового заклинания ("" для заговора без лимита).
     */
    public static String getRacialInnateUsedKey(@Nullable CharacterSubrace subrace, @Nullable String spellId) {
        if (subrace == CharacterSubrace.TIEFLING_DEFAULT) {
            if ("hellish_rebuke".equals(spellId)) return KEY_INFERNAL_REBUKE_USED;
            if ("darkness".equals(spellId)) return KEY_INFERNAL_DARKNESS_USED;
        }
        if (subrace == CharacterSubrace.DROW) {
            if ("faerie_fire".equals(spellId)) return KEY_DROW_FAERIE_FIRE_USED;
            if ("darkness".equals(spellId)) return KEY_DROW_DARKNESS_USED;
        }
        return "";
    }

    public static void clearRacialInnateCooldowns(@Nullable Player player) {
        if (player == null) return;
        CompoundTag root = player.getPersistentData();
        for (String key : ALL_INNATE_USED_KEYS) {
            root.remove(key);
        }
    }
}
