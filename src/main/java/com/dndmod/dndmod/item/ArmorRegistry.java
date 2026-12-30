package com.dndmod.dndmod.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;

import java.util.Locale;

public class ArmorRegistry {

    private static String getArmorMaterialPath(Item item) {
        if (!(item instanceof ArmorItem armor)) {
            return "";
        }
        Holder<ArmorMaterial> material = armor.getMaterial();
        return material.unwrapKey().map(key -> key.location().getPath()).orElse("").toLowerCase(Locale.ROOT);
    }

    public static ArmorType getArmorType(Item item) {
        if (item instanceof net.minecraft.world.item.ShieldItem) {
            return ArmorType.SHIELD;
        }
        String path = getArmorMaterialPath(item);
        if (path.isEmpty()) {
            return ArmorType.NONE;
        }
        if (path.contains("leather")) {
            return ArmorType.LIGHT;
        } else if (path.contains("chain") || path.contains("gold") || path.contains("diamond") || path.contains("turtle")) {
            return ArmorType.MEDIUM;
        } else if (path.contains("iron") || path.contains("netherite")) {
            return ArmorType.HEAVY;
        }
        return ArmorType.NONE;
    }

    /**
     * Возвращает true только для надеваемых частей доспеха (шлем/нагрудник/поножи/ботинки),
     * исключая щиты, элитры, тыквы и ожерелья (NecklaceItem).
     */
    public static boolean isWearableArmor(Item item) {
        if (!(item instanceof ArmorItem)) {
            return false;
        }
        ArmorType type = getArmorType(item);
        return type == ArmorType.LIGHT || type == ArmorType.MEDIUM || type == ArmorType.HEAVY;
    }

    /**
     * Базовый потенциал защиты полного комплекта (B) поверх базовых 10 КД.
     */
    public static double getArmorBasePotential(Item item) {
        String path = getArmorMaterialPath(item);
        if (path.isEmpty()) return 0.0;
        if (path.contains("netherite")) return 9.0;
        if (path.contains("iron")) return 6.0;
        if (path.contains("diamond")) return 5.0;
        if (path.contains("chain") || path.contains("turtle")) return 4.0;
        if (path.contains("gold")) return 3.5;
        if (path.contains("leather")) return 2.0;
        return 0.0;
    }

    /**
     * Целочисленный базовый КД полного комплекта (4/4) этого материала без учёта Ловкости.
     */
    public static int getFullSetBaseAc(Item item) {
        return 10 + (int) Math.floor(getArmorBasePotential(item) + 1e-4);
    }

    public static boolean isArmor(Item item) {
        return getArmorType(item) != ArmorType.NONE;
    }

    public static boolean isProficient(com.dndmod.dndmod.character.CharacterClass cls, ArmorType type) {
        return isProficient(null, cls, type);
    }

    public static boolean isProficient(net.minecraft.world.entity.player.Player player, com.dndmod.dndmod.character.CharacterClass cls, ArmorType type) {
        if (cls == null || type == null || type == ArmorType.NONE) return true;

        boolean classProf = switch (cls) {
            case WARRIOR, PALADIN -> true;
            case BARBARIAN, RANGER, DRUID, CLERIC -> (type == ArmorType.LIGHT || type == ArmorType.MEDIUM || type == ArmorType.SHIELD);
            case BARD, ROGUE, WARLOCK -> (type == ArmorType.LIGHT);
            case SORCERER, WIZARD -> false;
        };

        if (classProf) return true;

        if (player != null) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated()) {
                if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.VALOR_BONUS_PROFICIENCIES)) {
                    if (type == ArmorType.MEDIUM || type == ArmorType.SHIELD) {
                        return true;
                    }
                }
                // Владение тяжелыми доспехами для Доменов бури, войны, жизни и природы жреца
                if (cls == com.dndmod.dndmod.character.CharacterClass.CLERIC 
                        && (com.dndmod.dndmod.character.SubclassIdentifiers.TEMPEST_DOMAIN.equals(data.getCharacterSubclass())
                        || com.dndmod.dndmod.character.SubclassIdentifiers.WAR_DOMAIN.equals(data.getCharacterSubclass())
                        || com.dndmod.dndmod.character.SubclassIdentifiers.LIFE_DOMAIN.equals(data.getCharacterSubclass())
                        || com.dndmod.dndmod.character.SubclassIdentifiers.NATURE_DOMAIN.equals(data.getCharacterSubclass()))) {
                    if (type == ArmorType.HEAVY) {
                        return true;
                    }
                }
                if (type == ArmorType.LIGHT && data.hasFeat("lightly_armored")) {
                    return true;
                }
                // Dwarven Armor Training (Владение доспехами дварфов): Light and Medium Armor
                if (data.getCharacterSubrace() == com.dndmod.dndmod.character.CharacterSubrace.MOUNTAIN_DWARF) {
                    if (type == ArmorType.LIGHT || type == ArmorType.MEDIUM) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    public static boolean wearsNonProficientArmor(net.minecraft.world.entity.player.Player player, com.dndmod.dndmod.character.CharacterClass cls) {
        if (player == null || cls == null) return false;

        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (slot.isArmor()) {
                net.minecraft.world.item.ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    ArmorType type = getArmorType(stack.getItem());
                    if (!isProficient(player, cls, type)) {
                        return true;
                    }
                }
            }
        }

        for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
            net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
            if (!stack.isEmpty()) {
                ArmorType type = getArmorType(stack.getItem());
                if (type == ArmorType.SHIELD && !isProficient(player, cls, type)) {
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean isWearingHeavyArmor(net.minecraft.world.entity.player.Player player) {
        if (player == null) return false;
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (slot.isArmor()) {
                net.minecraft.world.item.ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    if (getArmorType(stack.getItem()) == ArmorType.HEAVY) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Требуемое значение Силы для ношения тяжёлого доспеха без штрафа скорости -10 фт (PHB с. 144).
     * Незерит (латы): 15, Железо (кольчужный доспех): 13.
     */
    public static int getArmorStrengthRequirement(Item item) {
        if (getArmorType(item) != ArmorType.HEAVY) {
            return 0;
        }
        String path = getArmorMaterialPath(item);
        if (path.contains("netherite")) {
            return 15;
        }
        if (path.contains("iron")) {
            return 13;
        }
        return 0;
    }

    public static int getRequiredHeavyArmorStrength(net.minecraft.world.entity.player.Player player) {
        if (player == null) return 0;
        int maxReq = 0;
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (slot.isArmor()) {
                net.minecraft.world.item.ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    maxReq = Math.max(maxReq, getArmorStrengthRequirement(stack.getItem()));
                }
            }
        }
        return maxReq;
    }

    // ФИКС БАГА: Штраф скорости -10 фт за тяжёлую броню ошибочно отменялся при владении тяжёлой бронёй
    // и использовал порог STR <= 15 вместо строгого < req (13 для железа, 15 для незерита).
    // По PHB (с. 144) штраф действует на всех с низкой Силой (кроме Дварфов), даже при владении доспехом.
    public static boolean hasHeavyArmorStrengthPenalty(net.minecraft.world.entity.player.Player player,
                                                       com.dndmod.dndmod.character.CharacterData data) {
        if (player == null || data == null || !data.isCharacterCreated()) {
            return false;
        }
        if (data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.DWARF) {
            return false;
        }
        int requiredStr = getRequiredHeavyArmorStrength(player);
        return requiredStr > 0 && data.getAbilityScore(com.dndmod.dndmod.character.AbilityType.STRENGTH) < requiredStr;
    }
}
