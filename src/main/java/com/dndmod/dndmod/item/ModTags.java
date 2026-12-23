package com.dndmod.dndmod.item;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Теги предметов мода D&D.
 */
public final class ModTags {

    private ModTags() {
    }

    public static final class Items {
        public static final TagKey<Item> NECKLACES = TagKey.create(
                Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "necklaces")
        );

        private Items() {
        }
    }
}
