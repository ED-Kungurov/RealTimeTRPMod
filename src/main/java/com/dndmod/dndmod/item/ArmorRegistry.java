package com.dndmod.dndmod.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;

public class ArmorRegistry {

    public static ArmorType getArmorType(Item item) {
        if (item instanceof net.minecraft.world.item.ShieldItem) {
            return ArmorType.SHIELD;
        }
        if (item instanceof ArmorItem armor) {
            Holder<ArmorMaterial> material = armor.getMaterial();
            String path = material.unwrapKey().map(key -> key.location().getPath()).orElse("").toLowerCase();
            if (path.contains("leather")) {
                return ArmorType.LIGHT;
            } else if (path.contains("chain")) {
                return ArmorType.MEDIUM;
            } else if (path.contains("iron")) {
                return ArmorType.HEAVY;
            } else if (path.contains("gold")) {
                return ArmorType.MEDIUM;
            } else if (path.contains("diamond")) {
                return ArmorType.MEDIUM;
            } else if (path.contains("netherite")) {
                return ArmorType.HEAVY;
            }
        }
        return ArmorType.NONE;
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
}
