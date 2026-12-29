package com.dndmod.dndmod.client.dice;

import net.minecraft.resources.ResourceLocation;

/**
 * Скин 3D-куба (атлас 8x4 тайлов по 128x128 пикселей и цвета граней).
 * Расширяется новыми скинами для классов без изменения геометрии и анимации.
 */
public record DiceSkin(
        String id,
        ResourceLocation atlasTexture,
        int edgeRgb,
        int bevelHighlightRgb
) {
    public static final DiceSkin DEFAULT_BLUE = new DiceSkin(
            "default_blue",
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/dice/default_blue.png"),
            0x163868,
            0xA8DCFF
    );
}
