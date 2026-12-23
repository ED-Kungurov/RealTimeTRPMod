package com.dndmod.dndmod.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;

public class UnifiedArmorItem extends ArmorItem {
    public UnifiedArmorItem(Holder<ArmorMaterial> material, Item.Properties properties) {
        super(material, Type.CHESTPLATE, properties);
    }
}
