package com.dndmod.dndmod.client.gui.studio;

import com.dndmod.dndmod.DnDMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Клиентские настройки редактора способностей (сохраняются в {@code config/dndmod/studio_settings.json}).
 */
public final class StudioSettings {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static StudioSettings instance = null;

    public boolean autoSave = false;
    public boolean showGrid = true;
    public boolean snapToGrid = false;
    public boolean showWires = true;
    public boolean showBlockSubtitles = true;
    public boolean autoFitOnOpen = true;
    public float fontScale = 1.0f;

    public static synchronized StudioSettings get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    private static Path configPath() {
        return FMLPaths.CONFIGDIR.get().resolve("dndmod").resolve("studio_settings.json");
    }

    private static StudioSettings load() {
        try {
            Path p = configPath();
            if (Files.isRegularFile(p)) {
                String json = Files.readString(p, StandardCharsets.UTF_8);
                StudioSettings s = GSON.fromJson(json, StudioSettings.class);
                if (s != null) {
                    s.fontScale = Math.max(0.9f, Math.min(1.25f, s.fontScale));
                    return s;
                }
            }
        } catch (Throwable t) {
            DnDMod.LOGGER.warn("Failed to load studio_settings.json: {}", t.getMessage());
        }
        return new StudioSettings();
    }

    public static synchronized void save() {
        if (instance == null) return;
        try {
            Path p = configPath();
            Files.createDirectories(p.getParent());
            Files.writeString(p, GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            DnDMod.LOGGER.warn("Failed to save studio_settings.json: {}", t.getMessage());
        }
    }
}
