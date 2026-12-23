package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.item.ModItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public class CombatSystem {

    /**
     * Вычисляет Класс Брони (AC) для игрока на основе надетой экипировки и модификатора Ловкости.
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

        Item chest = player.getItemBySlot(EquipmentSlot.CHEST).getItem();
        Item offhand = player.getOffhandItem().getItem();

        int baseAC;

        boolean hasArmor = chest != Items.AIR && (chest instanceof net.minecraft.world.item.ArmorItem ||
                           chest == ModItems.LEATHER_ARMOR.get() ||
                           chest == ModItems.CHAINMAIL_ARMOR.get() ||
                           chest == ModItems.IRON_ARMOR.get() ||
                           chest == ModItems.GOLDEN_ARMOR.get() ||
                           chest == ModItems.DIAMOND_ARMOR.get() ||
                           chest == ModItems.NETHERITE_ARMOR.get());

        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);

        boolean hasDraconicResilience = data != null && data.isCharacterCreated() &&
            (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DRACONIC_RESILIENCE) || com.dndmod.dndmod.character.SubclassIdentifiers.DRACONIC_BLOODLINE.equals(data.getCharacterSubclass()));
        boolean hasUnarmoredDefense = data != null && data.isCharacterCreated() &&
            data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.UNARMORED_DEFENSE);

        if (!hasArmor) {
            int draconicAC = hasDraconicResilience ? 13 + dexMod : 10 + dexMod;
            int barbAC = hasUnarmoredDefense ? 10 + dexMod + data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION) : 10 + dexMod;
            baseAC = Math.max(draconicAC, barbAC);
        } else if (chest == ModItems.LEATHER_ARMOR.get()) {
            // Кожаная броня: 11 + полный модификатор Ловкости
            baseAC = 11 + dexMod;
        } else if (chest == ModItems.CHAINMAIL_ARMOR.get()) {
            // Кольчуга: 13 + модификатор Ловкости (макс +2)
            baseAC = 13 + Math.min(2, dexMod);
        } else if (chest == ModItems.GOLDEN_ARMOR.get()) {
            // Золотая броня (Medium): 13 + модификатор Ловкости (макс +2)
            baseAC = 13 + Math.min(2, dexMod);
        } else if (chest == ModItems.IRON_ARMOR.get()) {
            // Железная броня: 14 (без модификатора Ловкости)
            baseAC = 14;
        } else if (chest == ModItems.DIAMOND_ARMOR.get()) {
            // Алмазная броня: 15 + модификатор Ловкости (макс +2)
            baseAC = 15 + Math.min(2, dexMod);
        } else if (chest == ModItems.NETHERITE_ARMOR.get()) {
            // Незеритовая броня: 19 (без модификатора Ловкости)
            baseAC = 19;
        } else {
            // Без брони или совместимый (старый) предмет: 10 + модификатор Ловкости
            baseAC = 10 + dexMod;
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

        // Defense Fighting Style: +1 AC if wearing armor
        if (hasArmor && chest instanceof net.minecraft.world.item.ArmorItem) {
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
