package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import net.minecraft.world.item.ItemStack;

/**
 * Тонкая клиентская обертка над {@link SpellScrollHelper}.
 */
public class SpellIconHelper {

    public static String extractAbilityId(ItemStack stack) {
        return SpellScrollHelper.extractAbilityId(stack);
    }

    public static ItemStack createSpellItemStack(String spellId) {
        return SpellScrollHelper.createSpellItemStack(spellId);
    }
}
