package com.dndmod.dndmod.client.dice;

import net.minecraft.resources.ResourceLocation;

/**
 * Скин 3D-куба (атлас 8x4 тайлов по 128x128 пикселей, опциональный оверлей золотых цифр для успехов,
 * опциональный фиксированный в экранных координатах космический фон и цвета граней).
 * Классический {@link #DEFAULT_BLUE} сохранён в коде для будущего использования;
 * активным по умолчанию выбран {@link #COSMIC_GOLD}.
 */
public record DiceSkin(
        String id,
        ResourceLocation atlasTexture,
        ResourceLocation goldDigitsTexture,
        ResourceLocation cosmicBackdropTexture,
        int edgeRgb,
        int bevelHighlightRgb
) {
    public DiceSkin(String id, ResourceLocation atlasTexture, ResourceLocation goldDigitsTexture,
                    int edgeRgb, int bevelHighlightRgb) {
        this(id, atlasTexture, goldDigitsTexture, null, edgeRgb, bevelHighlightRgb);
    }

    public boolean isCosmic() {
        return cosmicBackdropTexture != null;
    }

    public static final DiceSkin DEFAULT_BLUE = new DiceSkin(
            "default_blue",
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/dice/default_blue.png"),
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/dice/default_blue_gold_digits.png"),
            null,
            0x163868,
            0xA8DCFF
    );

    public static final DiceSkin COSMIC_GOLD = new DiceSkin(
            "cosmic_gold",
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/dice/cosmic_gold_digits.png"),
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/dice/default_blue_gold_digits.png"),
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/dice/cosmic_space.png"),
            0xC9962C,
            0xFFE388
    );

    private static DiceSkin activeSkin = COSMIC_GOLD;

    public static DiceSkin activeSkin() {
        return activeSkin;
    }

    public static void setActiveSkin(DiceSkin skin) {
        activeSkin = skin != null ? skin : COSMIC_GOLD;
    }
}
