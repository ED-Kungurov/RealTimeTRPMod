package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.item.ArmorRegistry;
import com.dndmod.dndmod.item.ArmorType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public class CombatSystem {

    /**
     * Вычисляет Класс Брони (AC) для игрока по ванильной 4-слотовой броне и модификатору Ловкости.
     */
    public static int calculateAC(Player player, int dexMod) {
        if (player == null) return 10;

        String activeShape = player.getPersistentData().getString("ActiveWildShape");
        if (!activeShape.isEmpty()) {
            com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo info = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(activeShape);
            if (info != null) {
                int baseFormAc = info.armorClass();
                if ("armadillo".equals(activeShape) && player.getPersistentData().getBoolean("ArmadilloHunkered")) {
                    baseFormAc += 5;
                }
                return baseFormAc;
            }
        }

        Item head = player.getItemBySlot(EquipmentSlot.HEAD).getItem();
        Item chest = player.getItemBySlot(EquipmentSlot.CHEST).getItem();
        Item legs = player.getItemBySlot(EquipmentSlot.LEGS).getItem();
        Item feet = player.getItemBySlot(EquipmentSlot.FEET).getItem();
        Item offhand = player.getOffhandItem().getItem();

        boolean hasHead = ArmorRegistry.isWearableArmor(head);
        boolean hasChest = ArmorRegistry.isWearableArmor(chest);
        boolean hasLegs = ArmorRegistry.isWearableArmor(legs);
        boolean hasFeet = ArmorRegistry.isWearableArmor(feet);
        boolean hasArmor = hasHead || hasChest || hasLegs || hasFeet;

        ArmorType headType = hasHead ? ArmorRegistry.getArmorType(head) : ArmorType.NONE;
        ArmorType chestType = hasChest ? ArmorRegistry.getArmorType(chest) : ArmorType.NONE;
        ArmorType legsType = hasLegs ? ArmorRegistry.getArmorType(legs) : ArmorType.NONE;
        ArmorType feetType = hasFeet ? ArmorRegistry.getArmorType(feet) : ArmorType.NONE;

        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);

        boolean hasDraconicResilience = data != null && data.isCharacterCreated() &&
                (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DRACONIC_RESILIENCE)
                        || com.dndmod.dndmod.character.SubclassIdentifiers.DRACONIC_BLOODLINE.equals(data.getCharacterSubclass()));
        boolean hasUnarmoredDefense = data != null && data.isCharacterCreated() &&
                data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.UNARMORED_DEFENSE);

        int baseAC;
        if (!hasArmor) {
            int draconicAC = hasDraconicResilience ? 13 + dexMod : 10 + dexMod;
            int barbAC = hasUnarmoredDefense
                    ? 10 + dexMod + data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION)
                    : 10 + dexMod;
            baseAC = Math.max(draconicAC, barbAC);
        } else {
            double bHead = hasHead ? ArmorRegistry.getArmorBasePotential(head) : 0.0;
            double bChest = hasChest ? ArmorRegistry.getArmorBasePotential(chest) : 0.0;
            double bLegs = hasLegs ? ArmorRegistry.getArmorBasePotential(legs) : 0.0;
            double bFeet = hasFeet ? ArmorRegistry.getArmorBasePotential(feet) : 0.0;

            // Вклад корпуса с геометрической синергией пары Нагрудник + Поножи
            double bCore = 0.27 * bChest + 0.23 * bLegs + 0.20 * Math.sqrt(bChest * bLegs);
            double bExt = 0.17 * bHead + 0.13 * bFeet;
            int armorBonus = (int) Math.floor(bCore + bExt + 1e-4);

            int dexBonus;
            if (dexMod < 0) {
                dexBonus = (chestType == ArmorType.HEAVY && legsType == ArmorType.HEAVY) ? 0 : dexMod;
            } else {
                int maxDex;
                if (chestType == ArmorType.HEAVY || legsType == ArmorType.HEAVY) {
                    maxDex = 0;
                } else if (chestType == ArmorType.MEDIUM || legsType == ArmorType.MEDIUM) {
                    maxDex = 2;
                } else {
                    maxDex = 99;
                    if (headType == ArmorType.MEDIUM || feetType == ArmorType.MEDIUM) {
                        maxDex = Math.min(maxDex, 3);
                    }
                }
                int heavyExtCount = (headType == ArmorType.HEAVY ? 1 : 0) + (feetType == ArmorType.HEAVY ? 1 : 0);
                maxDex = Math.max(0, maxDex - heavyExtCount);
                dexBonus = Math.min(dexMod, maxDex);
            }

            baseAC = 10 + armorBonus + dexBonus;
        }

        // Щит даёт +2 AC к итоговому значению
        if (offhand == Items.SHIELD) {
            baseAC += 2;
        }

        // Shield Spell adds +5 AC
        if (player.getPersistentData().getInt("ShieldSpellTicks") > 0) {
            baseAC += 5;
        }

        // Wild Magic Surge +2 AC bonus
        if (player.getPersistentData().getInt("WildMagicAcBonusTicks") > 0) {
            baseAC += 2;
        }

        // Evasive Footwork adds superiority die roll to AC
        if (player.getPersistentData().getInt("EvasiveFootworkTicks") > 0) {
            baseAC += player.getPersistentData().getInt("EvasiveFootworkAcBonus");
        }

        // Custom data-driven AC bonus buff
        if (player.getPersistentData().getInt(com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.KEY_AC_TICKS) > 0) {
            baseAC += player.getPersistentData().getInt(com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.KEY_AC_VALUE);
        }

        // Боевой стиль «Оборона» (+1 AC): только при полном корпусе (Нагрудник И Поножи — доспех)
        if (hasChest && hasLegs) {
            if (data != null && data.isCharacterCreated() && data.hasFightingStyle(com.dndmod.dndmod.character.FightingStyle.DEFENSE)) {
                baseAC += 1;
            }
        }

        // Resistance effect: +1 AC, and +1 for every second level after that
        if (player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)) {
            int amp = player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE).getAmplifier();
            baseAC += 1 + (amp / 2);
        }

        return baseAC;
    }
}
