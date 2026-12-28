package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;

/**
 * Полезные в Minecraft инструменты ремесленника (D&D 5e).
 * Используются для проверок характеристик на зельеварке, столе зачарований и наковальне.
 */
public enum ArtisanTool {
    ALCHEMISTS_SUPPLIES("alchemists_supplies"),
    CALLIGRAPHERS_SUPPLIES("calligraphers_supplies"),
    SMITHS_TOOLS("smiths_tools"),
    TINKERS_TOOLS("tinkers_tools");

    private final String id;

    ArtisanTool(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return Component.translatable("artisan_tool.dndmod." + id).getString();
    }

    public Component getDisplayComponent() {
        return Component.translatable("artisan_tool.dndmod." + id);
    }

    public String getDescription() {
        return Component.translatable("artisan_tool_desc.dndmod." + id).getString();
    }

    public Component getDescriptionComponent() {
        return Component.translatable("artisan_tool_desc.dndmod." + id);
    }

    public static ArtisanTool fromId(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (ArtisanTool tool : values()) {
            if (tool.id.equals(id)) {
                return tool;
            }
        }
        return null;
    }
}
