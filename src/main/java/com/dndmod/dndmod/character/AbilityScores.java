package com.dndmod.dndmod.character;

import net.minecraft.nbt.CompoundTag;

/**
 * Хранит базовые значения характеристик (8–15) и выбор бонуса игрока.
 * Расовые бонусы НЕ хранятся здесь — они определяются подрасой.
 * Подготовлен для расширения: уровень, бонус мастерства, КД, ХП и т.д.
 */
public class AbilityScores {

    /** Очков для распределения поверх базового 8 */
    public static final int POINTS_TO_DISTRIBUTE = 24;
    public static final int MIN_SCORE = 8;
    public static final int MAX_SCORE = 15;

    private final int[] baseScores = new int[AbilityType.COUNT];
    /** ID характеристики, выбранной для бонуса +1 (только для Полуэльф). Пустая строка если нет. */
    private String chosenBonusAbility = "";

    public AbilityScores() {
        for (int i = 0; i < AbilityType.COUNT; i++) {
            baseScores[i] = MIN_SCORE;
        }
    }

    // -------------------------------------------------------------------------
    // Базовые значения (8–15)
    // -------------------------------------------------------------------------

    public int getBase(AbilityType type) {
        return baseScores[type.ordinal()];
    }

    public void setBase(AbilityType type, int value) {
        baseScores[type.ordinal()] = value;
    }

    public int[] getBaseArray() {
        return baseScores.clone();
    }

    public void setBaseArray(int[] values) {
        for (int i = 0; i < Math.min(values.length, AbilityType.COUNT); i++) {
            baseScores[i] = values[i];
        }
    }

    // -------------------------------------------------------------------------
    // Очки для распределения
    // -------------------------------------------------------------------------

    public int getSpentPoints() {
        int spent = 0;
        for (int s : baseScores) spent += (s - MIN_SCORE);
        return spent;
    }

    public int getRemainingPoints() {
        return POINTS_TO_DISTRIBUTE - getSpentPoints();
    }

    // -------------------------------------------------------------------------
    // Выбор бонуса (для Полуэльф)
    // -------------------------------------------------------------------------

    public String getChosenBonusAbility() {
        return chosenBonusAbility;
    }

    public void setChosenBonusAbility(String abilityId) {
        this.chosenBonusAbility = abilityId != null ? abilityId : "";
    }

    public AbilityType getChosenBonusType() {
        java.util.Set<AbilityType> set = getChosenBonusTypes();
        return set.isEmpty() ? null : set.iterator().next();
    }

    public java.util.Set<AbilityType> getChosenBonusTypes() {
        java.util.Set<AbilityType> out = new java.util.LinkedHashSet<>();
        if (chosenBonusAbility == null || chosenBonusAbility.isEmpty()) {
            return out;
        }
        for (String part : chosenBonusAbility.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                out.add(AbilityType.fromId(trimmed));
            }
        }
        return out;
    }

    public void setChosenBonusTypes(java.util.Collection<AbilityType> types) {
        if (types == null || types.isEmpty()) {
            this.chosenBonusAbility = "";
            return;
        }
        java.util.Set<String> ids = new java.util.LinkedHashSet<>();
        for (AbilityType t : types) {
            if (t != null) {
                ids.add(t.getId());
            }
        }
        this.chosenBonusAbility = String.join(",", ids);
    }

    // -------------------------------------------------------------------------
    // Финальные значения (base + расовый бонус)
    // -------------------------------------------------------------------------

    /**
     * Итоговое значение характеристики = базовое + расовый бонус подрасы.
     */
    public int getFinalScore(AbilityType type, CharacterSubrace subrace) {
        return getBase(type) + subrace.getTotalBonus(type, getChosenBonusTypes());
    }

    /**
     * Модификатор D&D для финального значения.
     */
    public int getModifier(AbilityType type, CharacterSubrace subrace) {
        return AbilityType.modifier(getFinalScore(type, subrace));
    }

    // -------------------------------------------------------------------------
    // Будущие производные статы (заглушки)
    // -------------------------------------------------------------------------

    /**
     * Бонус мастерства зависит от уровня персонажа.
     * Уровень 1-4: +2, 5-8: +3, 9-12: +4, 13-16: +5, 17-20: +6
     */
    public static int getProficiencyBonus(int level) {
        return 2 + (level - 1) / 4;
    }

    // -------------------------------------------------------------------------
    // Сериализация NBT
    // -------------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        for (AbilityType t : AbilityType.values()) {
            tag.putInt(t.getId(), baseScores[t.ordinal()]);
        }
        tag.putString("chosenBonus", chosenBonusAbility);
        return tag;
    }

    public void load(CompoundTag tag) {
        for (AbilityType t : AbilityType.values()) {
            if (tag.contains(t.getId())) {
                baseScores[t.ordinal()] = tag.getInt(t.getId());
            }
        }
        chosenBonusAbility = tag.getString("chosenBonus");
    }

    public void copyFrom(AbilityScores other) {
        System.arraycopy(other.baseScores, 0, this.baseScores, 0, AbilityType.COUNT);
        this.chosenBonusAbility = other.chosenBonusAbility;
    }
}
